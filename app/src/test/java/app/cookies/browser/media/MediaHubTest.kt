package app.cookies.browser.media

import androidx.test.core.app.ApplicationProvider
import app.cookies.browser.data.BackgroundPlay
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Background play: what's playing, its controls, and when its notification (service) is up. */
@RunWith(RobolectricTestRunner::class)
class MediaHubTest {
    private var clock = 1_000L
    private var mode = BackgroundPlay.VIDEO
    private val sent = ArrayList<String>()
    private val calls = ArrayList<String>()

    private val hub = MediaHub(ApplicationProvider.getApplicationContext(), { mode }, { clock }).also { h ->
        h.service = object : MediaHub.Service {
            var on = false
            override val running get() = on
            override fun start() { calls += "start"; on = true }
            override fun update() { calls += "update" }
            override fun stop() { calls += "stop"; on = false }
        }
    }

    private fun report(json: String, tab: Long = 1, main: Boolean = true) =
        NowPlaying.from(JSONObject(json), tab, main, "videos.example", clock)!!

    private val playing = """{"t":"mp","s":1,"ti":"Song","ar":"Artist","art":"https://videos.example/a.jpg","d":200,"p":10,"v":1,"w":1920,"h":1080,"a":1,"n":0,"b":1,"u":"https://cdn.example/v.mp4","r":"https://videos.example/w","x":0,"rt":1}"""

    @Test fun readsWhatThePageReports() {
        val n = report(playing)
        assertTrue(n.playing && n.video && n.audible && n.hasPrevious && !n.hasNext && !n.protected)
        assertEquals("Song", n.title); assertEquals("Artist", n.artist)
        assertEquals("https://cdn.example/v.mp4", n.source)
        assertEquals(1920 to 1080, n.aspect())
        clock += 5_000
        assertEquals(15.0, n.positionAt(clock), 0.01)
        assertEquals(10.0, n.copy(playing = false).positionAt(clock), 0.01)
        assertNull(NowPlaying.from(JSONObject("""{"t":"media"}"""), 1, true, "x", 0))
        // A panorama or a phone-shaped video: the floating window stays within Android's limits.
        assertEquals(239 to 100, n.copy(width = 4000, height = 1000).aspect())
        assertEquals(100 to 239, n.copy(width = 400, height = 2000).aspect())
        assertEquals(16 to 9, n.copy(width = 0).aspect())
        // Bad numbers from a page don't get through.
        val odd = report("""{"t":"mp","s":1,"d":"x","p":-5,"rt":0,"art":"javascript:alert(1)"}""")
        assertFalse(odd.hasDuration); assertEquals(0.0, odd.position, 0.0); assertEquals(1f, odd.rate); assertEquals("", odd.artwork)
    }

    @Test fun startsWhilePlayingOnScreenAndStopsWhenItEnds() {
        hub.report(report(playing)) { sent += it; true }
        assertTrue("not before the app is on screen", calls.isEmpty())
        hub.appVisible = true
        assertEquals(listOf("start"), calls)
        hub.report(report(playing.replace("\"s\":1", "\"s\":0"))) { sent += it; true }
        assertEquals("paused: the notification stays, with Play", "update", calls.last())
        hub.report(report(playing.replace("\"s\":1", "\"s\":2"))) { true }
        assertEquals("ended", "stop", calls.last())
    }

    @Test fun mutedMediaAndOffGetNoNotification() {
        hub.appVisible = true
        hub.report(report(playing.replace("\"a\":1", "\"a\":0"))) { true }
        assertTrue(calls.isEmpty())
        mode = BackgroundPlay.OFF
        hub.report(report(playing)) { true }
        assertTrue(calls.isEmpty())
        mode = BackgroundPlay.AUDIO
        hub.refresh()
        assertEquals(listOf("start"), calls)
        mode = BackgroundPlay.OFF
        hub.refresh()
        assertEquals("stop", calls.last())
    }

    @Test fun controlsGoToTheFrameThatPlays() {
        hub.report(report(playing)) { sent += it; true }
        hub.pause()
        assertEquals("mc:pause", sent.last())
        assertFalse("shown as paused at once", hub.now!!.playing)
        hub.playPause()
        assertEquals("mc:play", sent.last())
        hub.seekBy(-10); assertEquals("mc:seek:-10", sent.last())
        hub.seekTo(42.5); assertEquals("mc:to:42.50", sent.last())
        hub.command("next"); assertEquals("mc:next", sent.last())
    }

    @Test fun somethingPlayingElsewhereKeepsTheControls() {
        hub.report(report(playing, tab = 1)) { sent += "tab1:$it"; true }
        // Another tab pausing (or loading a silent preview) doesn't take over.
        hub.report(report(playing.replace("\"s\":1", "\"s\":0"), tab = 2)) { sent += "tab2:$it"; true }
        assertEquals(1L, hub.now!!.tabId)
        // A video in another tab that starts playing does.
        hub.report(report(playing, tab = 2)) { sent += "tab2:$it"; true }
        hub.pause()
        assertEquals("tab2:mc:pause", sent.last())
        // A frame inside a page is a player of its own.
        hub.report(report(playing, tab = 2, main = false)) { sent += "frame:$it"; true }
        hub.play()
        assertEquals("frame:mc:play", sent.last())
    }

    @Test fun closingTheTabEndsIt() {
        hub.appVisible = true
        hub.report(report(playing, tab = 3)) { true }
        hub.forget(9)
        assertTrue(hub.now != null)
        hub.forget(3)
        assertNull(hub.now)
        assertEquals("stop", calls.last())
        assertFalse("nothing to send to", hub.command("play"))
    }
}
