package app.cookies.browser.ui

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.webkit.WebView
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.webkit.JavaScriptReplyProxy
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.browser.CookiesWebViewClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** YouTube's video, slid down with a finger to have it alone on the screen, and back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VideoSlideTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var ctl: BrowserController
    private lateinit var wv: WebView
    private val told = ArrayList<String>()
    private var t = 0L
    private val url = "https://m.youtube.com/watch?v=aqz-KE-bpKQ"
    private val slide get() = ctl.videoSlide

    private fun idle(ms: Long = 1000) {
        compose.mainClock.autoAdvance = false
        repeat((ms / 50).toInt().coerceAtLeast(1)) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50)); compose.mainClock.advanceTimeBy(50) }
    }

    private fun ui(ms: Long = 200, block: () -> Unit) { scenario.onActivity { block() }; idle(ms) }

    private fun start() {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        scenario = ActivityScenario.launch(MainActivity::class.java)
        idle()
        scenario.onActivity { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        ui { ctl.load(ctl.current!!, url) }
        ui(1000) {
            val tab = ctl.current!!
            wv = tab.webView!!
            (shadowOf(wv).webViewClient as CookiesWebViewClient).run { onPageStarted(wv, url, null); onPageCommitVisible(wv, url); onPageFinished(wv, url) }
            tab.pageReply = object : JavaScriptReplyProxy() {
                override fun postMessage(message: String) { told += message }
                override fun postMessage(message: ByteArray) {}
                override fun executeJavaScript(script: String, callback: androidx.webkit.WebViewOutcomeReceiver<String, androidx.webkit.JavaScriptExecutionException>?) {}
            }
        }
        ui(50) { fit() }
        assertTrue("the page is on the screen", wv.width > 0 && wv.height > 0)
        player()
    }

    /** The tests' WebView doesn't take a size of its own. */
    private fun fit() { (wv.parent as? View)?.let { wv.right = it.width; wv.bottom = it.height } }

    /** A player 400 × 225 under a header of 48, on a page 400 wide. */
    private fun player(h: Float = 225f, at: String = wv.url!!) = ui(50) { fit(); slide.playerAt(wv, at, 0f, 48f, 400f, h, 400f, null) }

    private fun touch(what: Int, x: Float, y: Float): Boolean {
        var took = false
        scenario.onActivity {
            fit()
            if (what == MotionEvent.ACTION_DOWN) t = SystemClock.uptimeMillis()
            val e = MotionEvent.obtain(t, SystemClock.uptimeMillis(), what, x, y, 0)
            took = wv.dispatchTouchEvent(e); e.recycle()
        }
        return took
    }

    /** From [y] by [by], slowly enough not to be a flick, unless [quick]. */
    private fun drag(x: Float, y: Float, by: Float, sideways: Float = 0f, quick: Boolean = false, up: Boolean = true) {
        touch(MotionEvent.ACTION_DOWN, x, y)
        val n = 20
        for (i in 1..n) { idle(if (quick) 5 else 50); touch(MotionEvent.ACTION_MOVE, x + sideways * i / n, y + by * i / n) }
        if (!quick) { repeat(4) { idle(100); touch(MotionEvent.ACTION_MOVE, x + sideways, y + by) } }
        if (up) touch(MotionEvent.ACTION_UP, x + sideways, y + by)
    }

    private val moved get() = (wv.parent as View).translationY
    private fun picture(name: String) = scenario.saveScreen(name)

    @After fun close() { runCatching { scenario.close() } }

    @Test fun theVideoFollowsTheFingerAndRestsInTheMiddle() {
        start()
        val f = wv.width / 400f
        drag(200f, 100f * f, 400f, up = false)
        assertTrue("it moves with the finger: ${slide.offset}", slide.offset in 300f..400f)
        assertEquals(slide.offset, moved, 0.5f)
        assertFalse("not until it's let go", slide.alone)
        picture("slide-held")
        touch(MotionEvent.ACTION_UP, 200f, 100f * f + 400f); idle(1500)
        assertTrue(slide.alone)
        assertTrue("the page knows", told.last { it.startsWith("vs:") } == "vs:1")
        assertEquals(slide.travel, moved, 0.5f)
        val place = slide.place!!
        scenario.onActivity { assertEquals("in the middle of the screen", it.window.decorView.height / 2f, (place.top + place.bottom) / 2f + moved, 1.5f) }
        ui(1500) { fit(); slide.playerAt(wv, url, 0f, 48f, 400f, 225f, 400f, intArrayOf(0xFFCC4400.toInt(), 0xFFDD8800.toInt(), 0xFF22AA66.toInt(), 0xFF2266CC.toInt(), 0xFF8833CC.toInt(), 0xFFCC2266.toInt())) }
        picture("slide-alone")
        // Up again: back where it was, and nothing of it is left.
        drag(200f, 100f * f, -500f); idle(2500)
        assertFalse(slide.alone); assertEquals(0f, moved, 0f); assertNull(slide.place)
        // (A real clock counts this down, not the tests'.)
        for (i in 1..40) { if (!slide.steady) break; Thread.sleep(100); idle(50) }
        assertFalse("the bars are back to normal", slide.steady)
        assertEquals("vs:0", told.last { it.startsWith("vs:") })
        picture("slide-back")
    }

    @Test fun aShortPullGoesBackAndAFlickDoesIt() {
        start()
        val y = 100f * wv.width / 400f
        drag(200f, y, 90f); idle(1500)
        assertFalse(slide.alone); assertEquals(0f, moved, 0f)
        drag(200f, y, 240f, quick = true); idle(1500)
        assertTrue(slide.alone)
        // Back: the video goes to its place first, the page stays.
        ui(1500) { assertTrue(ctl.handleBack()) }
        assertFalse(slide.alone); assertEquals(0f, moved, 0f); assertEquals(url, ctl.current!!.url)
    }

    @Test fun everythingElseIsThePages() {
        start()
        val f = wv.width / 400f
        drag(200f, 100f * f, -200f); assertEquals("up scrolls", 0f, slide.offset, 0f)
        drag(200f, 100f * f, 60f, sideways = 300f); assertEquals("sideways seeks", 0f, slide.offset, 0f)
        drag(200f, 400f * f, 300f); assertEquals("below the video", 0f, slide.offset, 0f)
        ui { slide.playerAt(wv, url, 0f, 0f, 0f, 0f, 0f, null) }
        drag(200f, 100f * f, 300f); assertEquals("no player, or something over it", 0f, slide.offset, 0f)
        player(at = "https://m.youtube.com/watch?v=another")
        drag(200f, 100f * f, 300f); assertEquals("another page's player", 0f, slide.offset, 0f)
    }

    @Test fun anotherPageOrTheRealFullScreenEndsItAtOnce() {
        start()
        val y = 100f * wv.width / 400f
        val frame = wv.parent as View
        drag(200f, y, 400f); idle(1500); assertTrue(slide.alone)
        ui { ctl.newTab() }
        assertFalse(slide.alone); assertEquals(0f, frame.translationY, 0f); assertNull(slide.place)
        ui(600) { ctl.selectTab(ctl.tabs.first { it.webView === wv }) }
        player(); drag(200f, y, 400f); idle(1500); assertTrue(slide.alone)
        ui { ctl.enterFullscreen(View(ctl.activity)) { } }
        assertFalse(slide.alone); assertEquals(0f, moved, 0f)
        ui { ctl.exitFullscreen(fromPage = false) }
    }

    @Test fun theNextVideoGoesToTheMiddleToo() {
        start()
        drag(200f, 100f * wv.width / 400f, 400f); idle(1500)
        val before = slide.travel
        player(h = 300f); idle(1500)
        // (On a busy computer its frames can come later than the tests' clock says.)
        var frames = 0
        val clock = object : android.view.Choreographer.FrameCallback { override fun doFrame(now: Long) { frames++; android.view.Choreographer.getInstance().postFrameCallbackDelayed(this, 16) } }
        ui(50) { android.view.Choreographer.getInstance().postFrameCallback(clock) }
        for (i in 1..80) { if (kotlin.math.abs(moved - slide.travel) < 0.5f) break; Thread.sleep(50); idle(100) }
        ui(50) { android.view.Choreographer.getInstance().removeFrameCallback(clock) }
        assertTrue(slide.travel < before); assertEquals("after $frames frames", slide.travel, moved, 0.5f)
        ui(1500) { slide.playerAt(wv, url, 0f, 0f, 0f, 0f, 0f, null) }
        assertFalse("no video, no black screen", slide.alone); assertEquals(0f, moved, 0f)
    }
}
