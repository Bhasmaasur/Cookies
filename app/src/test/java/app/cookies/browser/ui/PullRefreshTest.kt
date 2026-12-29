package app.cookies.browser.ui

import android.app.Activity
import android.content.Context
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration

/**
 * Pull to refresh, with real touch events: it starts only when the page lets go of the pull at its
 * top, takes a reasonable pull, ticks at the point of no return, and leaves sideways moves, zooming
 * and pages that keep the gesture alone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class PullRefreshTest {
    /** Stands in for the WebView: takes every touch, as WebView does. */
    private class FakePage(context: Context) : View(context) {
        val got = ArrayList<Int>()
        override fun onTouchEvent(event: MotionEvent): Boolean { got += event.actionMasked; return true }
    }

    private lateinit var layout: PullRefreshLayout
    private lateinit var child: FakePage
    private var atTop = true
    private var refuses = false
    /** When the page last let go of a pull at its top; -1: this WebView doesn't say. */
    private var overscrollAt: () -> Long = { -1L }
    private var refreshes = 0
    private val buzzes = ArrayList<Buzz>()
    private var density = 1f
    private var t = 0L

    @Before fun setUp() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        density = activity.resources.displayMetrics.density
        layout = PullRefreshLayout(activity)
        child = FakePage(activity)
        layout.addView(child, 0, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        layout.page = object : PullRefreshLayout.Page {
            override fun atTop() = atTop
            override fun refusesPull() = refuses
            override fun lastTopOverscrollAt() = overscrollAt()
        }
        layout.onRefresh = { refreshes++ }
        layout.buzz = { buzzes += it }
        activity.setContentView(layout)
        idle(100)
        t = SystemClock.uptimeMillis()
    }

    private fun idle(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    private var downTime = 0L
    private fun ev(action: Int, x: Float, y: Float): Boolean {
        t += 16
        if (action == MotionEvent.ACTION_DOWN) downTime = t
        val e = MotionEvent.obtain(downTime, t, action, x, y, 0)
        return layout.dispatchTouchEvent(e).also { e.recycle() }
    }

    /** A finger down at (200, 100), moved by ([dx], [dy]) dp in [steps] steps; [release] lifts it. */
    private fun drag(dx: Float, dy: Float, steps: Int = 12, release: Boolean = true) {
        ev(MotionEvent.ACTION_DOWN, 200f, 100f)
        for (i in 1..steps) ev(MotionEvent.ACTION_MOVE, 200f + dx * density * i / steps, 100f + dy * density * i / steps)
        if (release) ev(MotionEvent.ACTION_UP, 200f + dx * density, 100f + dy * density)
    }

    @Test fun aPullAtTheTopReloads() {
        overscrollAt = { downTime } // the page let go of it at its top
        drag(0f, 130f)
        assertEquals(1, refreshes)
        assertTrue(layout.refreshing)
        assertEquals("a tick at the point of no return, then the reload", listOf(Buzz.THRESHOLD, Buzz.CONFIRM), buzzes)
        assertTrue("the page was told the touch was taken from it", MotionEvent.ACTION_CANCEL in child.got)
        // The spinner stays until the reload is under way, then goes.
        layout.onPageState(loading = false, progress = 1f)
        assertTrue("not before the page starts loading again", layout.refreshing)
        layout.onPageState(loading = true, progress = 0.1f)
        assertTrue(layout.refreshing)
        layout.onPageState(loading = true, progress = 0.7f)
        idle(PullRefreshLayout.MIN_SPIN_MS + 300)
        assertFalse(layout.refreshing)
    }

    /** Animations take their time, as on a phone. (Otherwise they're over at once here.) Every test starts without this. */
    private fun slowly() { ShadowChoreographer.setPaused(true); ShadowChoreographer.setFrameDelay(Duration.ofMillis(16)) }
    private fun frames(ms: Long) = repeat((ms / 16).toInt()) { idle(16) }
    private fun circle() = (0 until layout.childCount).map(layout::getChildAt).first { it !== child }

    /** The phone had its hands full with the page: not a frame drawn until the reload was nearly over. */
    @Test fun theCircleDoesntComeBackOnABusyPhone() {
        slowly()
        overscrollAt = { downTime }
        drag(0f, 130f)
        layout.onPageState(loading = true, progress = 0.1f)
        idle(PullRefreshLayout.MIN_SPIN_MS)
        layout.onPageState(loading = false, progress = 1f)
        frames(600)
        assertEquals(View.INVISIBLE, circle().visibility)
        assertEquals(0f, layout.offset)
    }

    /** Pulled again while the last circle was still shrinking away: it kept fading, and the pull was thrown back to the top half way. */
    @Test fun aPullRightAfterAnotherIsWhole() {
        slowly()
        overscrollAt = { downTime }
        val circle = circle()
        drag(0f, 130f)
        layout.onPageState(loading = true, progress = 0.1f)
        frames(PullRefreshLayout.MIN_SPIN_MS + 50)
        layout.onPageState(loading = false, progress = 1f)
        assertFalse(layout.refreshing)
        frames(60)
        assertTrue("on its way out", circle.alpha < 1f)
        t = SystemClock.uptimeMillis()
        drag(0f, 50f, release = false)
        val at = layout.offset
        assertTrue(at > 0f)
        frames(400)
        assertEquals("the finger holds it there", at, layout.offset)
        assertEquals(1f, circle.alpha)
        assertEquals(1f, circle.scaleX)
        assertEquals(View.VISIBLE, circle.visibility)
    }

    @Test fun anotherTabInTheMiddleOfAPullLeavesNothingBehind() {
        overscrollAt = { downTime }
        drag(0f, 80f, release = false)
        val parent = layout.parent as ViewGroup
        parent.removeView(layout); parent.addView(layout)
        idle(50)
        assertEquals(0f, layout.offset)
        assertFalse(layout.pulling || layout.armed)
    }

    @Test fun aSensiblePullIsEnough() {
        // 100 dp of finger travel; it used to take 240 dp (a third of the screen).
        assertTrue(layout.offsetFor(101 * density) >= layout.triggerPx)
        assertTrue(layout.offsetFor(95 * density) < layout.triggerPx)
        overscrollAt = { downTime }
        drag(0f, 112f)
        assertEquals(1, refreshes)
    }

    @Test fun aShortPullDoesNothing() {
        overscrollAt = { downTime }
        drag(0f, 70f)
        assertEquals(0, refreshes)
        assertFalse(Buzz.CONFIRM in buzzes)
        idle(400)
        assertEquals("the circle goes back up", 0f, layout.offset)
    }

    @Test fun goingBackUnderTheLineCancels() {
        overscrollAt = { downTime }
        drag(0f, 140f, release = false)
        for (i in 1..10) ev(MotionEvent.ACTION_MOVE, 200f, 100f + (140f - 12f * i) * density)
        ev(MotionEvent.ACTION_UP, 200f, 100f + 20f * density)
        assertEquals(0, refreshes)
        assertEquals(listOf(Buzz.THRESHOLD, Buzz.THRESHOLD_BACK), buzzes)
    }

    @Test fun aPageThatKeepsTheGestureKeepsIt() {
        // A box on the page scrolled with the finger (or a map moved): WebView never reports the page
        // being pulled past its top during this touch.
        overscrollAt = { 0L }
        drag(0f, 200f)
        assertEquals(0, refreshes)
        assertFalse(layout.pulling)
        assertFalse("the page had every move", MotionEvent.ACTION_CANCEL in child.got)
        assertTrue(child.got.count { it == MotionEvent.ACTION_MOVE } >= 12)
    }

    @Test fun withAWebViewThatDoesntSayWhereThePageIsDecides() {
        overscrollAt = { -1L }
        drag(0f, 130f)
        assertEquals(1, refreshes)
    }

    @Test fun notAtTheTopNoPull() {
        overscrollAt = { downTime }
        atTop = false
        drag(0f, 200f)
        assertEquals(0, refreshes)
    }

    @Test fun pagesThatKeepPullsForThemselves() {
        overscrollAt = { downTime }
        refuses = true // overscroll-behavior: none, or an inner box that isn't at its top
        drag(0f, 200f)
        assertEquals(0, refreshes)
    }

    @Test fun sidewaysIsNeverAPull() {
        overscrollAt = { downTime }
        drag(120f, 60f)
        assertEquals(0, refreshes)
    }

    @Test fun twoFingersAreZoomingNotPulling() {
        overscrollAt = { downTime }
        ev(MotionEvent.ACTION_DOWN, 200f, 100f)
        val props = arrayOf(MotionEvent.PointerProperties().apply { id = 0 }, MotionEvent.PointerProperties().apply { id = 1 })
        val coords = arrayOf(MotionEvent.PointerCoords().apply { x = 200f; y = 100f }, MotionEvent.PointerCoords().apply { x = 250f; y = 300f })
        t += 16
        val second = MotionEvent.obtain(downTime, t, MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2, props, coords, 0, 0, 1f, 1f, 0, 0, 0, 0)
        layout.dispatchTouchEvent(second); second.recycle()
        for (i in 1..12) ev(MotionEvent.ACTION_MOVE, 200f, 100f + 15f * density * i)
        ev(MotionEvent.ACTION_UP, 200f, 280f * density)
        assertEquals(0, refreshes)
    }

    @Test fun offWhenTurnedOff() {
        overscrollAt = { downTime }
        layout.pullEnabled = false
        drag(0f, 200f)
        assertEquals(0, refreshes)
    }

    @Test fun theSpinnerNeverStaysForGood() {
        overscrollAt = { downTime }
        drag(0f, 130f)
        assertTrue(layout.refreshing)
        // The page never starts loading again.
        idle(PullRefreshLayout.NO_START_MS + 500)
        assertFalse(layout.refreshing)
    }
}
