package app.cookies.browser.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pages that fail because the phone's connection dropped or changed load again by themselves. */
class AutoReloadTest {
    private var now = 0L
    private val queue = mutableListOf<Pair<Long, Runnable>>()
    private var online = true
    private val reloads = mutableListOf<Pair<Long, String>>()

    private val ar = AutoReload(
        post = { d, t -> queue.add((now + d) to t) },
        cancel = { t -> queue.removeAll { it.second === t } },
        online = { online },
    ).also { it.reload = { id, url -> reloads.add(id to url) } }

    /** Moves the clock on, running what's due in order. */
    private fun advance(ms: Long) {
        val until = now + ms
        while (true) {
            val next = queue.filter { it.first <= until }.minByOrNull { it.first } ?: break
            queue.remove(next)
            now = next.first
            next.second.run()
        }
        now = until
    }

    @Test fun errorKinds() {
        assertEquals(NetErrors.Kind.IGNORE, NetErrors.kindOf("net::ERR_ABORTED"))
        assertEquals(NetErrors.Kind.BLIP, NetErrors.kindOf("net::ERR_NETWORK_CHANGED"))
        assertEquals(NetErrors.Kind.BLIP, NetErrors.kindOf("net::ERR_CONNECTION_RESET"))
        assertEquals(NetErrors.Kind.BLIP, NetErrors.kindOf("net::ERR_QUIC_PROTOCOL_ERROR"))
        assertEquals(NetErrors.Kind.RETRY, NetErrors.kindOf("net::ERR_INTERNET_DISCONNECTED"))
        assertEquals(NetErrors.Kind.RETRY, NetErrors.kindOf("net::ERR_NAME_NOT_RESOLVED"))
        assertEquals(NetErrors.Kind.RETRY, NetErrors.kindOf("net::ERR_TIMED_OUT"))
        assertEquals(NetErrors.Kind.RETRY, NetErrors.kindOf("net::ERR_CONNECTION_REFUSED"))
        assertEquals(NetErrors.Kind.FINAL, NetErrors.kindOf("net::ERR_CERT_DATE_INVALID"))
        assertEquals(NetErrors.Kind.FINAL, NetErrors.kindOf("net::ERR_SSL_PROTOCOL_ERROR"))
        assertEquals(NetErrors.Kind.FINAL, NetErrors.kindOf("net::ERR_UNKNOWN_URL_SCHEME"))
        assertEquals(NetErrors.Kind.FINAL, NetErrors.kindOf("net::ERR_TOO_MANY_REDIRECTS"))
        assertEquals(NetErrors.Kind.FINAL, NetErrors.kindOf(""))
        assertEquals(NetErrors.Kind.FINAL, NetErrors.kindOf(null))
    }

    @Test fun aChangeOfNetworkIsTriedAgainAtOnce() {
        ar.shownTab = 1
        assertTrue(ar.onFailed(1, "https://a.example/", NetErrors.Kind.BLIP))
        advance(AutoReload.BLIP_DELAY_MS)
        assertEquals(listOf(1L to "https://a.example/"), reloads)
    }

    @Test fun itBacksOffThenStops() {
        ar.shownTab = 1
        val url = "https://a.example/"
        val times = mutableListOf<Long>()
        ar.reload = { id, u -> times.add(now); reloads.add(id to u) }
        assertTrue(ar.onFailed(1, url, NetErrors.Kind.RETRY))
        repeat(10) {
            advance(60_000)
            // Each try fails again.
            if (reloads.size > it) ar.onFailed(1, url, NetErrors.Kind.RETRY)
        }
        assertEquals("tries", AutoReload.MAX_TRIES, reloads.size)
        // 1 s, then 4 s, 12 s and 30 s after each failure.
        val gaps = times.zipWithNext { a, b -> b - a }
        assertEquals(1_000L, times[0])
        assertTrue("backs off: $gaps", gaps.zipWithNext().all { (a, b) -> b >= a })
        assertFalse("gives up", ar.onFailed(1, url, NetErrors.Kind.RETRY))
        assertFalse(ar.isWaiting(1))
    }

    @Test fun offlineWaitsForTheConnection() {
        ar.shownTab = 1
        online = false
        assertTrue(ar.onFailed(1, "https://a.example/", NetErrors.Kind.RETRY))
        advance(120_000)
        assertTrue("nothing while offline", reloads.isEmpty())
        online = true
        ar.onOnline()
        advance(AutoReload.ONLINE_DELAY_MS)
        assertEquals(1, reloads.size)
    }

    @Test fun aTabInTheBackgroundWaitsUntilItIsShown() {
        ar.shownTab = 2
        assertTrue(ar.onFailed(1, "https://a.example/", NetErrors.Kind.RETRY))
        advance(60_000)
        assertTrue(reloads.isEmpty())
        ar.shownTab = 1
        advance(AutoReload.ONLINE_DELAY_MS)
        assertEquals(listOf(1L to "https://a.example/"), reloads)
    }

    @Test fun movingOnCancels() {
        ar.shownTab = 1
        assertTrue(ar.onFailed(1, "https://a.example/", NetErrors.Kind.BLIP))
        ar.forget(1)
        advance(60_000)
        assertTrue(reloads.isEmpty())
    }

    @Test fun realErrorsAndNonPagesAreLeftAlone() {
        ar.shownTab = 1
        assertFalse(ar.onFailed(1, "https://a.example/", NetErrors.Kind.FINAL))
        assertFalse(ar.onFailed(1, "https://a.example/", NetErrors.Kind.IGNORE))
        assertFalse(ar.onFailed(1, "file:///sdcard/x.html", NetErrors.Kind.RETRY))
        advance(60_000)
        assertTrue(reloads.isEmpty())
    }

    @Test fun backOnlineGivesOneMoreTryAfterGivingUp() {
        ar.shownTab = 1
        val url = "https://a.example/"
        ar.onFailed(1, url, NetErrors.Kind.RETRY)
        repeat(10) { advance(60_000); if (reloads.size > it) ar.onFailed(1, url, NetErrors.Kind.RETRY) }
        val before = reloads.size
        ar.onOnline()
        advance(AutoReload.ONLINE_DELAY_MS)
        assertEquals(before + 1, reloads.size)
    }
}
