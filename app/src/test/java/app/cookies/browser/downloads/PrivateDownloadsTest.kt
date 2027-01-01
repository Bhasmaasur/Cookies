package app.cookies.browser.downloads

import android.app.Notification
import android.os.Looper
import app.cookies.browser.CookiesApp
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.Duration
import java.util.Collections
import java.util.concurrent.TimeUnit

/** What a private tab downloads is kept apart from your sign-ins and from the normal list. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PrivateDownloadsTest {
    private class Jar(val cookies: HashMap<String, String> = HashMap()) : CookieStore {
        override fun get(url: String) = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }.ifEmpty { null }
        override fun set(url: String, setCookie: String) { cookies[setCookie.substringBefore('=')] = setCookie.substringAfter('=').substringBefore(';') }
    }

    private val app get() = RuntimeEnvironment.getApplication() as CookiesApp
    private val online = object : NetworkWatch { override val online = true; override val metered = false; override fun onChange(changed: () -> Unit) {} }
    private fun queue(client: OkHttpClient) = DownloadRepository(app, app.settings,
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default), client, app.site, online)
    private fun pass(seconds: Double, until: () -> Boolean = { false }) {
        val end = System.nanoTime() + (seconds * 1e9).toLong()
        while (System.nanoTime() < end && !until()) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20)); Thread.sleep(20) }
    }
    private val parts get() = File(app.getExternalFilesDir(null), "partial")

    @Test fun aPrivateDownloadHasItsOwnCookiesAndIsNotWrittenDown() {
        val sent = Collections.synchronizedList(ArrayList<Pair<String, String?>>())
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                sent += request.path!!.substringBefore('?') to request.getHeader("Cookie")
                return MockResponse().setHeader("Content-Type", "application/zip").setBody(Buffer().write(ByteArray(400_000))).throttleBody(2_000, 100, TimeUnit.MILLISECONDS)
            }
        }
        server.start()
        val you = Jar(hashMapOf("who" to "you")); val guest = Jar(hashMapOf("who" to "guest"))
        val q = queue(OkHttpClient.Builder().cookieJar(WebViewCookieJar(you)).build())
        val tabs = PrivateSession(OkHttpClient()).apply { open(guest) }
        val url = server.url("/diary.zip").toString()
        try {
            val secret = q.enqueue(url, "diary.zip", session = tabs)
            val normal = q.enqueue(url, "diary.zip")
            assertNotSame("the same file for you and for the private tab are two", secret, normal)
            assertSame("asked for again in the private tab", secret, q.enqueue(url, "diary.zip", session = tabs))
            pass(20.0) { secret.downloadedBytes > 0 && normal.downloadedBytes > 0 }
            assertEquals("${secret.error}", DownloadStatus.RUNNING, secret.status)
            assertEquals(setOf("who=you", "who=guest"), sent.map { it.second }.toSet())
            assertTrue(File(parts, "private/${secret.id}.part").exists())
            assertFalse(File(parts, "${secret.id}.part").exists())

            // The private tabs are closed, and their cookies wiped: it goes on as the same visitor, never as you.
            tabs.close(); guest.cookies.clear()
            q.pause(secret.id); pass(0.5); sent.clear()
            q.resume(secret.id)
            pass(20.0) { sent.isNotEmpty() && secret.status == DownloadStatus.RUNNING }
            assertTrue("${sent.toList()}", sent.any { it.second == "who=guest" })

            pass(1.0)
            val list = File(app.filesDir, "downloads.json").readText()
            assertTrue(list, normal.id.toString() in list)
            assertFalse("only the normal one is written down", secret.id.toString() in list)

            // Cookies was closed and starts again: nothing of it is left.
            q.pause(normal.id); q.pause(secret.id); pass(1.0)
            File(parts, "private").mkdirs(); File(parts, "private/x.part").writeText("x")
            val next = queue(OkHttpClient())
            assertEquals(listOf(normal.id), next.items.map { it.id })
            assertFalse(File(parts, "private").exists())
            q.remove(normal.id, false); q.remove(secret.id, false)
        } finally { server.shutdown() }
    }

    @Test fun theCookiesItUsedAreAllItKeeps() {
        val guest = Jar(hashMapOf("a" to "1"))
        val tabs = PrivateSession(OkHttpClient())
        assertNull("no private page was opened yet", tabs.get("https://files.example/x"))
        tabs.open(guest)
        assertEquals("a=1", tabs.get("https://files.example/x"))
        tabs.set("https://files.example/x", "b=2; Path=/")
        assertEquals("what a server sets goes to the private tabs", "2", guest.cookies["b"])
        tabs.get("https://files.example/x")
        tabs.close()
        assertEquals(setOf("a=1", "b=2"), tabs.get("https://files.example/other")!!.split("; ").toSet())
        assertNull("another server", tabs.get("https://elsewhere.example/"))
        assertNull("never without encryption", tabs.get("http://files.example/x"))
        tabs.set("https://files.example/", "b=3; Path=/"); tabs.set("https://files.example/", "c=4; Path=/")
        assertEquals(setOf("a=1", "b=3", "c=4"), tabs.get("https://files.example/other")!!.split("; ").toSet())
        assertEquals("nothing more in what's wiped", "2", guest.cookies["b"])
    }

    @Test fun theNotificationDoesNotNameIt() {
        val secret = DownloadItem(1, "https://a.example/diary.pdf", "diary.pdf", false, 0, null, null, false, PrivateSession(OkHttpClient()))
        val normal = DownloadItem(2, "https://a.example/book.pdf", "book.pdf", false, 0, null, null, false)
        for (i in listOf(secret, normal)) i.status = DownloadStatus.RUNNING
        fun title(i: DownloadItem) = Notifications.progress(app, listOf(i)).extras.getCharSequence(Notification.EXTRA_TITLE).toString()
        assertEquals("Private download", title(secret))
        assertEquals("book.pdf", title(normal))
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val shade = shadowOf(app.getSystemService(android.app.NotificationManager::class.java))
        for (i in listOf(secret, normal)) { i.contentUri = "content://media/external/downloads/${i.id}"; i.error = "diary.pdf is gone"; Notifications.completed(app, i) }
        fun said() = shade.allNotifications.map { it.extras.getCharSequence(Notification.EXTRA_TITLE).toString() + " " + it.extras.getCharSequence(Notification.EXTRA_TEXT) }
        assertTrue("${said()}", said().any { it.startsWith("book.pdf") } && said().any { it.startsWith("Private download") })
        Notifications.failed(app, secret)
        assertTrue("${said()}", said().none { "diary" in it })
    }
}
