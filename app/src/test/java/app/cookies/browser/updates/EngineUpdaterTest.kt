package app.cookies.browser.updates

import app.cookies.browser.downloads.Engine
import app.cookies.browser.downloads.EngineStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Collections
import java.util.concurrent.Executors

/** The whole way of a new engine, with yt-dlp's real release 2026.12.12 (the file in the app) served from this computer. */
@OptIn(ExperimentalCoroutinesApi::class)
class EngineUpdaterTest {
    @get:Rule val folder = TemporaryFolder()
    private val main = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val server = MockWebServer()
    private val asked = Collections.synchronizedList(ArrayList<String>())
    private val genuine = File("src/main/res/raw/ytdlp").readBytes()

    private var regular = "2026.12.12"
    private var early = "2026.12.22.232701"
    private var engineFile = genuine
    private var sums = EnginePolicyChecks.sample("regular.sums")
    private var signature = EnginePolicyChecks.sample("regular.sig")
    private var code = 200
    private var cdn = "https://release-assets.githubusercontent.com/f/"

    private val store by lazy { EngineStore(folder.root, "2026.06.09") { "own engine".byteInputStream() }.also { it.prepare() } }
    private val running get() = File(folder.root, "yt-dlp/yt-dlp").readBytes()
    private var starts = true
    private val host = object : EngineHost {
        override val current: Engine get() = store.engine
        override suspend fun candidate() = store.emptyCandidate()
        override suspend fun tryCandidate(version: String) { check(starts) }
        override suspend fun switch(version: String, early: Boolean) = store.useCandidate(version, early)
        override suspend fun discard() { store.candidate.delete() }
    }
    private val updater by lazy {
        EngineUpdater(CoroutineScope(SupervisorJob() + main), OkHttpClient(), host) { url ->
            server.url("/").toString() + url.removePrefix("https://")
        }
    }

    @Before fun open() {
        kotlinx.coroutines.Dispatchers.setMain(main)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path!!.drop(1)
                asked += request.method + " " + path
                if (request.headers.names().any { it.equals("Cookie", true) }) return MockResponse().setResponseCode(500)
                if (code != 200) return MockResponse().setResponseCode(code)
                return when {
                    path == "github.com/yt-dlp/yt-dlp/releases/latest" -> to("https://github.com/yt-dlp/yt-dlp/releases/tag/$regular")
                    path == "github.com/yt-dlp/yt-dlp-nightly-builds/releases/latest" -> to("https://github.com/yt-dlp/yt-dlp-nightly-builds/releases/tag/$early")
                    path.startsWith("github.com/yt-dlp/") && "/releases/download/" in path -> to(cdn + path.substringAfterLast('/'))
                    path.endsWith("/f/yt-dlp") -> MockResponse().setBody(Buffer().write(engineFile))
                    path.endsWith("/f/SHA2-256SUMS") -> MockResponse().setBody(Buffer().write(sums))
                    path.endsWith("/f/SHA2-256SUMS.sig") -> MockResponse().setBody(Buffer().write(signature))
                    else -> MockResponse().setResponseCode(404)
                }
            }
            private fun to(url: String) = MockResponse().setResponseCode(302).setHeader("Location", url)
        }
        server.start()
    }

    @After fun close() {
        server.shutdown()
        kotlinx.coroutines.Dispatchers.resetMain()
        main.close()
    }

    private fun settled(): EngineState {
        val end = System.currentTimeMillis() + 20_000
        while (System.currentTimeMillis() < end) { Thread.sleep(20); if (!updater.state.busy) return updater.state }
        throw AssertionError("still ${updater.state}")
    }
    private fun look(early: Boolean = false, quietly: Boolean = false): EngineState { updater.look(early, quietly); return settled() }
    private fun update(done: () -> Unit = {}): EngineState { updater.update(done); return settled() }

    private fun nothingChanged(state: EngineState, message: String) {
        assertTrue("$state", state is EngineState.Problem && message in state.message)
        assertEquals("own engine", String(running))
        assertEquals(Engine("2026.06.09", false), store.engine)
        Thread.sleep(50)
        assertFalse("nothing is left behind", store.candidate.exists())
    }

    @Test fun aNewerEngineIsFoundCheckedAndUsed() {
        assertEquals(EngineState.Available(EngineRelease(EnginePolicy.REGULAR, "2026.12.12")), look())
        assertEquals("only looked, nothing downloaded", listOf("HEAD github.com/yt-dlp/yt-dlp/releases/latest"), asked.toList())
        var again = 0
        assertEquals(EngineState.Updated(Engine("2026.12.12", true)), update { again++ })
        assertEquals(1, again)
        assertTrue(genuine.contentEquals(running))
        assertEquals(EngineState.Newest(false), look())
    }

    @Test fun earlyVersionsOnlyWhenAskedAndWhenThereIsNoNewerRegularOne() {
        assertEquals("2026.12.12", (look(early = true) as EngineState.Available).release.version)
        regular = "2026.06.09"
        assertEquals(EngineState.Newest(false), look())
        val found = look(early = true) as EngineState.Available
        assertTrue(found.release.early)
        assertEquals("2026.12.22 (early)", found.release.label)
        early = "2026.06.09"
        assertEquals(EngineState.Newest(true), look(early = true))
    }

    @Test fun aChangedFileListOrSignatureIsRefused() {
        val list = sums; val sig = signature
        look(); sums = list.clone().also { it[0] = (it[0].toInt() xor 1).toByte() }
        nothingChanged(update(), "isn’t signed by its makers")
        assertFalse("the engine itself isn't even fetched", asked.any { it.endsWith("/f/yt-dlp") })
        sums = list; signature = sig.clone().also { it[300] = (it[300].toInt() xor 1).toByte() }
        look(); nothingChanged(update(), "isn’t signed by its makers")
        signature = sig; engineFile = genuine.clone().also { it[1_000_000] = (it[1_000_000].toInt() xor 1).toByte() }
        look(); nothingChanged(update(), "Nothing has changed")
        engineFile = genuine.copyOf(1_000_000)
        look(); nothingChanged(update(), "Nothing has changed")
    }

    @Test fun anOldReleaseCannotPassForANewOne() {
        regular = "2027.03.01" // everything served is genuine, but it's 2026.12.12
        look()
        nothingChanged(update(), "isn’t the version it should be")
    }

    @Test fun tooBigOrFromElsewhereOrBrokenHere() {
        look(); engineFile = ByteArray(EnginePolicy.MAX_BYTES.toInt() + 1)
        nothingChanged(update(), "Nothing has changed")
        engineFile = genuine; cdn = "https://files.example.com/f/"
        look(); nothingChanged(update(), "Nothing has changed")
        cdn = "https://release-assets.githubusercontent.com/f/"; starts = false
        look(); nothingChanged(update(), "doesn’t start on this phone")
    }

    @Test fun troubleIsOnlyMentionedWhenSomebodyAsked() {
        code = 429
        assertEquals(EngineState.Problem("GitHub is busy. Please try again later."), look())
        updater.reset()
        assertEquals(EngineState.Idle, look(quietly = true))
        code = 500
        assertTrue(look() is EngineState.Problem)
        assertNull("no engine", asked.firstOrNull { "download" in it })
    }
}
