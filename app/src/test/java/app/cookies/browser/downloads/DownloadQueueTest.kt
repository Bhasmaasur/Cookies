package app.cookies.browser.downloads

import android.os.Looper
import app.cookies.browser.CookiesApp
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration
import java.util.concurrent.TimeUnit

/** The queue behind the Downloads page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DownloadQueueTest {
    private fun pass(seconds: Double, until: () -> Boolean = { false }) {
        val end = System.nanoTime() + (seconds * 1e9).toLong()
        while (System.nanoTime() < end && !until()) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20)); Thread.sleep(20) }
    }

    /** The connection that pausing cut ended after the download had already been told to go on, and counted as a failure. */
    @Test fun pausedAndResumedAtOnceItGoesOn() {
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = MockResponse().setHeader("Content-Type", "application/zip")
                .setBody(Buffer().write(ByteArray(400_000))).throttleBody(2_000, 100, TimeUnit.MILLISECONDS)
        }
        server.start()
        val app = RuntimeEnvironment.getApplication() as CookiesApp
        // (Robolectric's phone isn't on any network.)
        val online = object : NetworkWatch { override val online = true; override val metered = false; override fun onChange(changed: () -> Unit) {} }
        val queue = DownloadRepository(app, app.settings, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default), okhttp3.OkHttpClient(), app.site, online)
        try {
            val item = queue.enqueue(server.url("/big.zip").toString(), "big.zip")
            pass(20.0) { item.downloadedBytes > 0 }
            assertEquals("${item.error}", DownloadStatus.RUNNING, item.status)
            repeat(3) {
                queue.pause(item.id)
                assertEquals(DownloadStatus.PAUSED, item.status)
                queue.resume(item.id)
                pass(1.5)
                assertNull(item.error)
                assertTrue("${item.status}", item.status == DownloadStatus.RUNNING || item.status == DownloadStatus.QUEUED)
            }
            queue.pause(item.id)
            pass(1.0)
            assertEquals("paused, it stays so", DownloadStatus.PAUSED, item.status)
            assertNull(item.error)
            queue.remove(item.id, deleteFile = false)
        } finally { server.shutdown() }
    }
}
