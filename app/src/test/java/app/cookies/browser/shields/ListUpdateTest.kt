package app.cookies.browser.shields

import androidx.test.core.app.ApplicationProvider
import app.cookies.browser.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import android.os.Looper
import org.robolectric.Shadows.shadowOf
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean

/**
 * List updates cost little and never get in the way: an unchanged list is a "304 Not Modified" of a
 * few hundred bytes (no download, no rebuild), and automatic updates wait while pages load.
 * A local server stands in for the lists' hosts.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ListUpdateTest {
    private lateinit var server: MockWebServer
    private val asked = Collections.synchronizedList(ArrayList<Pair<Long, RecordedRequest>>())
    private val busy = AtomicBoolean(false)

    @Before fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                asked.add(System.currentTimeMillis() to request)
                val name = request.requestUrl!!.pathSegments.last()
                val etag = "\"v1-$name\""
                if (request.getHeader("If-None-Match") == etag) return MockResponse().setResponseCode(304)
                val body = File("src/main/assets/filters/$name").readBytes()
                return MockResponse().setHeader("ETag", etag).setHeader("Last-Modified", "Mon, 21 Dec 2026 08:00:00 GMT")
                    .setBody(Buffer().write(body))
            }
        }
        server.start()
    }

    @After fun tearDown() = server.shutdown()

    /**
     * Runs [block] off the main thread while this (Robolectric's main) thread keeps running what the
     * update hands to the main thread; blocking here instead would wait forever.
     */
    private fun <T> inBackground(block: suspend () -> T): T {
        val job = CoroutineScope(Dispatchers.IO).async { block() }
        val deadline = System.currentTimeMillis() + 180_000
        while (!job.isCompleted) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
            check(System.currentTimeMillis() < deadline) { "update took too long" }
        }
        return runBlocking { job.await() }
    }

    private fun shields(): ShieldsManager {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        // Every list address goes to the local server, under the list's own file name.
        val all = ShieldsManager.LISTS + ShieldsManager.ANNOYANCE_LISTS
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            val name = all.first { it.second == req.url.toString() }.first
            chain.proceed(req.newBuilder().url(server.url("/$name")).build())
        }.build()
        return ShieldsManager(ctx, Settings(ctx), CoroutineScope(SupervisorJob() + Dispatchers.IO), http).also { it.pagesBusy = { busy.get() } }
    }

    @Test fun unchangedListsCostAlmostNothing() {
        val s = shields()
        assertTrue(inBackground { s.update() })
        val first = asked.size
        assertTrue(first > 0)
        assertTrue(asked.none { it.second.getHeader("If-None-Match") != null })
        val version = s.scriptVersion
        asked.clear()
        assertTrue(inBackground { s.update() })
        assertEquals(first, asked.size)
        assertTrue("each list asked only whether it changed", asked.all { it.second.getHeader("If-None-Match")?.startsWith("\"v1-") == true })
        assertEquals("nothing changed, so nothing was rebuilt", version, s.scriptVersion)
    }

    @Test fun automaticUpdatesWaitWhilePagesLoad() {
        val s = shields()
        busy.set(true)
        val started = System.currentTimeMillis()
        val release = Thread { Thread.sleep(2_500); busy.set(false) }.apply { start() }
        assertTrue(inBackground { s.update(quietly = true) })
        release.join()
        assertTrue(asked.isNotEmpty())
        assertTrue("no list was fetched while a page loaded", asked.first().first - started >= 2_000)
    }
}
