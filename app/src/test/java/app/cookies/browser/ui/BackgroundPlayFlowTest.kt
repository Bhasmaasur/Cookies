package app.cookies.browser.ui

import android.content.pm.PackageManager
import android.os.Looper
import android.view.View
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ActivityScenario
import androidx.webkit.JavaScriptReplyProxy
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.browser.CookiesWebView
import app.cookies.browser.media.MediaPlaybackService
import app.cookies.browser.media.NowPlaying
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * Background play, through the real app. In 1.16.1 a video froze and went silent the moment you left
 * the app or the floating window opened: WebView's engine suspends a page's video once it hears its
 * window has gone. Now, while something plays, it keeps hearing the window is there; and the floating
 * window no longer shrinks the page (which made YouTube rebuild its player), it zooms onto the video.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class BackgroundPlayFlowTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    private class Reply : JavaScriptReplyProxy() {
        val sent = ArrayList<String>()
        override fun postMessage(message: String) { sent += message }
        override fun postMessage(message: ByteArray) {}
        override fun executeJavaScript(script: String, callback: androidx.webkit.WebViewOutcomeReceiver<String, androidx.webkit.JavaScriptExecutionException>?) {}
    }

    private fun idle(ms: Long = 1000) {
        compose.mainClock.autoAdvance = false
        repeat((ms / 250).toInt()) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250)); compose.mainClock.advanceTimeBy(250) }
        compose.waitForIdle()
    }

    private fun report(state: Int, audible: Int = 1) = JSONObject(
        """{"t":"mp","s":$state,"ti":"A video","d":1300,"p":60,"v":1,"w":1280,"h":720,"a":$audible,"n":0,"b":0,"u":"","r":"https://m.youtube.com/watch?v=x","x":0,"rt":1}""",
    )

    private fun start(): Triple<ActivityScenario<MainActivity>, BrowserController, CookiesWebView> {
        val s = ActivityScenario.launch(MainActivity::class.java)
        idle()
        var c: BrowserController? = null
        s.onActivity { a -> c = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        val ctl = c!!
        s.onActivity { ctl.load(ctl.current!!, "https://m.youtube.com/watch?v=x") }
        idle(2000)
        return Triple(s, ctl, ctl.current!!.webView as CookiesWebView)
    }

    private fun play(ctl: BrowserController, wv: CookiesWebView, state: Int, audible: Int = 1, sent: MutableList<String> = ArrayList()) {
        val tab = ctl.current!!
        ctl.onMediaReport(tab, NowPlaying.from(report(state, audible), tab.id, true, "m.youtube.com", 0)!!, wv) { sent += it; true }
    }

    @Test fun aPlayingPageKeepsItsWindowWhenYouLeave() {
        val (s, ctl, wv) = start()
        s.onActivity { play(ctl, wv, 1) }
        assertTrue(wv.keepPlaying)
        // Home, or the screen off: Android says the window went; WebView isn't told.
        wv.windowVisibility(View.GONE)
        assertEquals(View.GONE, wv.realWindowVisibility)
        assertEquals(View.VISIBLE, wv.toldWindowVisibility)
        // Paused from the notification: still kept a while, for Play from the lock screen...
        s.onActivity { play(ctl, wv, 0) }
        assertTrue(wv.keepPlaying)
        idle(MediaPlaybackService.PAUSED_KEEP_MS + 1000)
        // ...then let go: now WebView hears the window has gone, and rests the page.
        assertFalse(wv.keepPlaying)
        assertEquals(View.GONE, wv.toldWindowVisibility)
        // Play from the notification while away: back "on screen" so it can play.
        s.onActivity { play(ctl, wv, 1) }
        assertEquals(View.VISIBLE, wv.toldWindowVisibility)
        // Back in the app: as normal.
        wv.windowVisibility(View.VISIBLE)
        assertEquals(View.VISIBLE, wv.toldWindowVisibility)
        s.close()
    }

    /** Most sites send a big file in pieces and the page asks for each next one: rested in the background, it all but stopped. */
    @Test fun aPageThatUploadsStaysAwakeBehindAnotherTab() {
        val (s, ctl, wv) = start()
        val tab = ctl.current!!
        s.onActivity { ctl.app.uploads.picked(tab.id) }
        assertTrue(wv.keepPlaying)
        s.onActivity { ctl.openNewTab() }
        idle()
        assertTrue("another tab is in front", ctl.current !== tab)
        assertFalse("paused", shadowOf(wv).wasOnPauseCalled())
        // Leaving the app doesn't rest it either.
        s.onActivity { ctl.onPause() }
        assertFalse(shadowOf(wv).wasOnPauseCalled())
        s.onActivity { ctl.onResume() }
        // Nothing was sent: after a while it rests, as every tab behind another does.
        idle(app.cookies.browser.downloads.UploadKeeper.READY_MS + 3_000)
        assertFalse(tab.keptForFiles)
        assertFalse(wv.keepPlaying)
        assertTrue(shadowOf(wv).wasOnPauseCalled())
        s.close()
    }

    @Test fun aTabWithNothingToSendRests() {
        val (s, ctl, wv) = start()
        s.onActivity { ctl.openNewTab() }
        idle()
        assertTrue(shadowOf(wv).wasOnPauseCalled())
        s.close()
    }

    @Test fun onlyAudibleMediaIsKeptUntilThePageCloses() {
        val (s, ctl, wv) = start()
        s.onActivity { play(ctl, wv, 1, audible = 0) }
        assertFalse("a muted preview", wv.keepPlaying)
        wv.windowVisibility(View.GONE)
        assertEquals(View.GONE, wv.toldWindowVisibility)
        wv.windowVisibility(View.VISIBLE)
        s.onActivity { play(ctl, wv, 1) }
        assertTrue(wv.keepPlaying)
        s.onActivity { play(ctl, wv, 1, audible = 0) }
        assertFalse(wv.keepPlaying)
        s.onActivity { play(ctl, wv, 1) }
        assertTrue(wv.keepPlaying)
        // Leaving the page lets go.
        s.onActivity { ctl.mediaGone(ctl.current!!) }
        assertFalse(wv.keepPlaying)
        s.close()
    }

    @Test fun theFloatingWindowKeepsThePageSizeAndZoomsOntoTheVideo() {
        val (s, ctl, wv) = start()
        shadowOf(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>().packageManager)
            .setSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE, true)
        val reply = Reply()
        s.onActivity { ctl.current!!.pageReply = reply; play(ctl, wv, 1) }
        val frame = wv.parent as View
        val size = IntSize(frame.width, frame.height)
        assertTrue(size.width > 0 && size.height > 0)
        // Leaving with the video playing: the page's size is kept and it's asked where the video is.
        s.onActivity { ctl.onPause() }
        assertEquals(size, ctl.pipPageSize)
        assertEquals("mc:rect", reply.sent.last())
        // It answers in CSS pixels (a 400-px-wide page here), turned into the page's own pixels.
        val f = frame.width / 400.0
        s.onActivity { ctl.onVideoRect(ctl.current!!, 0.0, 48.0, 400.0, 225.0, 400.0) }
        assertEquals(android.graphics.Rect(0, (48 * f).toInt(), frame.width, ((48 + 225) * f).toInt()), ctl.pipVideoRect)
        s.onActivity { ctl.onPipChanged(true) }
        idle()
        assertTrue(ctl.inPip)
        assertEquals("the page isn't laid out again for the small window", size, IntSize(frame.width, frame.height))
        assertTrue("zoomed onto the video", frame.clipBounds != null)
        // Back to full size: all as before.
        s.onActivity { ctl.onPipChanged(false); ctl.onResume() }
        idle()
        assertNull(ctl.pipPageSize)
        assertNull(ctl.pipVideoRect)
        assertNull("back to normal", frame.clipBounds)
        assertEquals(1f, frame.scaleX)
        s.close()
    }

    @Test fun zoomFitsTheVideoInTheWindow() {
        val page = IntSize(1080, 2000)
        val rect = android.graphics.Rect(0, 120, 1080, 728) // a 16:9 player under a header
        val z = PipZoom.transform(page, rect, IntSize(540, 304), null)!!
        assertEquals(0.5f, z.scale, 0.01f)
        assertEquals(0f, z.dx, 0.5f)
        assertEquals(-60f, z.dy, 0.5f)
        assertEquals(rect, z.clip)
        // A narrower window: the whole video, centred, never cut.
        val tall = PipZoom.transform(page, rect, IntSize(300, 300), null)!!
        assertEquals(300f / 1080, tall.scale, 0.001f)
        assertTrue(tall.dy > -120 * tall.scale)
        // Not known yet: the top of the page across its width, at the video's shape.
        val guess = PipZoom.transform(page, null, IntSize(540, 304), null)!!
        assertEquals(android.graphics.Rect(0, 0, 1080, 607), guess.clip)
        assertNull("not in the window: no zoom", PipZoom.transform(null, rect, IntSize(540, 304), null))
        assertNotNull(PipZoom.transform(page, rect, IntSize(540, 304), null))
    }
}
