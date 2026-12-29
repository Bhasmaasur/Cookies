package app.cookies.browser.downloads

import android.os.Looper
import app.cookies.browser.CookiesApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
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
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/** Downloads that wait: for Wi-Fi, for a connection, for their time. And the speed limit, and many links at once. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = CookiesApp::class)
class DownloadWaitsTest {
    private class Net(override var online: Boolean = true, override var metered: Boolean = false) : NetworkWatch {
        private var tell: () -> Unit = {}
        override fun onChange(changed: () -> Unit) { tell = changed }
        fun now(online: Boolean, metered: Boolean = false) { this.online = online; this.metered = metered; tell() }
    }

    private fun pass(seconds: Double, until: () -> Boolean = { false }) {
        val end = System.nanoTime() + (seconds * 1e9).toLong()
        while (System.nanoTime() < end && !until()) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20)); Thread.sleep(20) }
    }

    private fun queue(net: Net, slow: Boolean = false, test: (DownloadRepository, MockWebServer) -> Unit) {
        val app = RuntimeEnvironment.getApplication() as CookiesApp
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = MockResponse().setHeader("Content-Type", "application/zip")
                .setBody(Buffer().write(ByteArray(300_000))).apply { if (slow) throttleBody(3_000, 100, TimeUnit.MILLISECONDS) }
        }
        server.start()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try { test(DownloadRepository(app, app.settings, scope, OkHttpClient(), app.site, net), server) }
        finally { app.settings.downloadsOnWifi = false; app.settings.downloadSpeedLimit = 0; scope.cancel(); server.shutdown() }
    }

    @Test fun onMobileDataItWaitsForWiFi() = queue(Net(metered = true), slow = true) { q, server ->
        val app = RuntimeEnvironment.getApplication() as CookiesApp
        app.settings.downloadsOnWifi = true
        val a = q.enqueue(server.url("/a.zip").toString(), "a.zip")
        val b = q.enqueue(server.url("/b.zip").toString(), "b.zip")
        pass(0.5)
        assertEquals(DownloadStatus.QUEUED to Waits.WIFI, a.status to a.waits)
        assertEquals("nothing was asked for", 0, server.requestCount)
        // "Download now" is for one, not for all.
        q.startNow(a.id)
        pass(20.0) { a.downloadedBytes > 0 }
        assertEquals(DownloadStatus.RUNNING, a.status)
        assertEquals(DownloadStatus.QUEUED to Waits.WIFI, b.status to b.waits)
        listOf(a, b).forEach { q.remove(it.id, false) }
    }

    @Test fun leavingWiFiStopsItAndComingBackGoesOn() {
        val net = Net()
        queue(net, slow = true) { q, server ->
            (RuntimeEnvironment.getApplication() as CookiesApp).settings.downloadsOnWifi = true
            val a = q.enqueue(server.url("/a.zip").toString(), "a.zip")
            pass(20.0) { a.downloadedBytes > 0 }
            net.now(online = true, metered = true)
            pass(1.0)
            assertEquals(DownloadStatus.QUEUED to Waits.WIFI, a.status to a.waits)
            assertNull(a.error)
            net.now(online = true)
            pass(20.0) { a.status == DownloadStatus.RUNNING }
            assertEquals(DownloadStatus.RUNNING to null, a.status to a.waits)
            q.remove(a.id, false)
        }
    }

    @Test fun withoutAConnectionItGoesOnByItself() {
        val net = Net(online = false)
        queue(net, slow = true) { q, server ->
            val a = q.enqueue(server.url("/a.zip").toString(), "a.zip")
            pass(0.5)
            assertEquals(DownloadStatus.QUEUED to Waits.NETWORK, a.status to a.waits)
            net.now(online = true)
            pass(20.0) { a.downloadedBytes > 0 }
            assertEquals(DownloadStatus.RUNNING, a.status)
            // Lost on the way: it isn't a failure, and what's there stays.
            net.online = false
            server.shutdown()
            pass(90.0) { a.status != DownloadStatus.RUNNING }
            assertEquals("${a.error}", DownloadStatus.QUEUED to Waits.NETWORK, a.status to a.waits)
            assertNull(a.error)
            q.remove(a.id, false)
        }
    }

    /** While Android tells that the network is lost, it can still name it when asked: its word counts, not the answer. */
    @Test fun aLostNetworkIsLost() {
        val cm = RuntimeEnvironment.getApplication().getSystemService(android.net.ConnectivityManager::class.java)
        shadowOf(cm).setActiveNetworkInfo(org.robolectric.shadows.ShadowNetworkInfo.newInstance(
            android.net.NetworkInfo.DetailedState.CONNECTED, android.net.ConnectivityManager.TYPE_WIFI, 0, true, android.net.NetworkInfo.State.CONNECTED))
        val wifi = org.robolectric.shadows.ShadowNetworkCapabilities.newInstance()
        shadowOf(wifi).addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
        shadowOf(wifi).addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        shadowOf(cm).setNetworkCapabilities(cm.activeNetwork, wifi)
        val before = shadowOf(cm).networkCallbacks.toSet()
        var told = 0
        val phone = PhoneNetwork(RuntimeEnvironment.getApplication()).apply { onChange { told++ } }
        val mine = shadowOf(cm).networkCallbacks.toSet() - before
        assertEquals(true to false, phone.online to phone.metered)
        mine.forEach { it.onLost(cm.activeNetwork!!) }
        assertEquals(false, phone.online)
        mine.forEach { it.onCapabilitiesChanged(cm.activeNetwork!!, wifi) }
        assertEquals(true, phone.online)
        assertTrue(told >= 2)
    }

    @Test fun atItsTime() = queue(Net(), slow = true) { q, server ->
        val a = q.enqueue(server.url("/a.zip").toString(), "a.zip", start = Start(System.currentTimeMillis() + 1_500))
        pass(0.6)
        assertEquals(DownloadStatus.QUEUED to Waits.LATER, a.status to a.waits)
        assertEquals(0, server.requestCount)
        // (The test's clock for waiting runs faster than the one on the wall: asked again until it's time.)
        pass(20.0) { q.wake(); a.downloadedBytes > 0 }
        assertEquals(DownloadStatus.RUNNING, a.status)
        q.remove(a.id, false)
    }

    /**
     * One job for all that waits asked for any network as soon as one download waited for its time. On mobile data Android then
     * started it for the one that waits for Wi-Fi, it had nothing to do, asked again, and so on, every second.
     */
    @Test fun waitingForWiFiAndForTheirTimeAreAskedForApart() {
        val app = RuntimeEnvironment.getApplication() as CookiesApp
        val jobs = app.getSystemService(android.app.job.JobScheduler::class.java)
        fun waiting(id: Long, w: Waits, at: Long = 0) = DownloadItem(id, "https://a.example/$id.zip", "$id.zip", false, 0L, null, null, false).apply { waits = w; startAt = at }
        val now = 1_000_000L
        val wifi = waiting(1, Waits.WIFI)
        val later = waiting(2, Waits.LATER, now + 3_600_000)
        DownloadWaiter.plan(app, listOf(wifi, later), now)
        @Suppress("DEPRECATION") fun net(id: Int) = jobs.getPendingJob(id)?.networkType
        assertEquals(android.app.job.JobInfo.NETWORK_TYPE_UNMETERED, net(DownloadWaiter.WIFI_ID))
        assertEquals(android.app.job.JobInfo.NETWORK_TYPE_ANY, net(DownloadWaiter.ID))
        assertEquals(3_600_000L, jobs.getPendingJob(DownloadWaiter.ID)!!.minLatencyMillis)
        // A job that's running isn't planned again, nor called off: Android would stop it, and the download with it.
        DownloadWaiter.atWork += DownloadWaiter.ID
        try {
            DownloadWaiter.plan(app, emptyList(), now)
            assertNull(jobs.getPendingJob(DownloadWaiter.WIFI_ID))
            assertTrue(jobs.getPendingJob(DownloadWaiter.ID) != null)
        } finally { DownloadWaiter.atWork -= DownloadWaiter.ID }
        DownloadWaiter.plan(app, emptyList(), now)
        assertNull(jobs.getPendingJob(DownloadWaiter.ID))
    }

    @Test fun theNextTimeTheClockShowsIt() {
        val noon = ZonedDateTime.parse("2026-12-29T12:00:00+05:30[Asia/Kolkata]")
        fun at(hour: Int) = java.time.Instant.ofEpochMilli(Start.nextAt(hour, noon).at).atZone(noon.zone).toLocalDateTime().toString()
        assertEquals("2026-12-30T01:00", at(1))
        assertEquals("2026-12-29T19:00", at(19))
        assertEquals("2026-12-30T12:00", at(12))
    }

    @Test fun aSpeedLimitHoldsForAllTogether() = runBlocking {
        val pace = Pace().apply { most = 200_000 }
        val from = System.nanoTime()
        kotlinx.coroutines.coroutineScope { repeat(4) { launchOn(pace) } }
        val took = (System.nanoTime() - from) / 1e9
        // 4 × 50 KB at 200 KB a second: about a second, less what the first moment allows.
        assertTrue("$took s", took in 0.6..2.5)
        val free = System.nanoTime()
        Pace().took(100_000_000)
        assertTrue("without a limit nobody waits", System.nanoTime() - free < 50_000_000)
    }

    private fun CoroutineScope.launchOn(pace: Pace) { this.launch(Dispatchers.Default) { repeat(10) { pace.took(5_000) } } }

    @Test fun manyLinksAtOnce() {
        assertEquals(listOf("https://a.example/1.zip", "http://b.example/2.pdf"), ManyLinks.read("1) https://a.example/1.zip,\n2) http://b.example/2.pdf. and https://a.example/1.zip"))
        assertEquals("one link is one link", emptyList<String>(), ManyLinks.read("see https://a.example/1.zip"))
        assertEquals(emptyList<String>(), ManyLinks.read("nothing here"))
        assertEquals(listOf("https://a.example/p08.jpg", "https://a.example/p09.jpg", "https://a.example/p10.jpg"), ManyLinks.read("https://a.example/p[08-10].jpg"))
        assertEquals("not a hundred thousand", emptyList<String>(), ManyLinks.read("https://a.example/p[1-99999].jpg"))
        assertEquals(ManyLinks.MOST, ManyLinks.read((1..300).joinToString("\n") { "https://a.example/$it.zip" }).size)
    }
}
