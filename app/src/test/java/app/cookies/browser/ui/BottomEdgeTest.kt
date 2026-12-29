package app.cookies.browser.ui

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * At the bottom of the screen a web page reaches the edge under Android's gesture line (no strip
 * over it, no empty band), and stops above the three navigation buttons.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class BottomEdgeTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    private fun idle(ms: Long = 1000) {
        compose.mainClock.autoAdvance = false
        var left = ms
        while (left > 0) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)); compose.mainClock.advanceTimeBy(100); left -= 100 }
    }

    @Test fun theRuleItself() {
        assertTrue("gesture line only", pageRunsUnderGestureLine(onHome = false, navigationBottom = 48, tappableBottom = 0))
        assertFalse("three buttons", pageRunsUnderGestureLine(onHome = false, navigationBottom = 144, tappableBottom = 144))
        assertFalse("the home page keeps its layout", pageRunsUnderGestureLine(onHome = true, navigationBottom = 48, tappableBottom = 0))
        assertFalse("no navigation area at all", pageRunsUnderGestureLine(onHome = false, navigationBottom = 0, tappableBottom = 0))
    }

    private fun pageBottomGap(glass: Boolean, nav: Int, tappable: Int): Int {
        // The look is read when the screen is first drawn, so set it before the activity opens.
        androidx.test.core.app.ApplicationProvider.getApplicationContext<app.cookies.browser.CookiesApp>().settings.let { it.liquidGlass = glass; it.toolbarOnTop = true; it.splitToolbar = false }
        val s = ActivityScenario.launch(MainActivity::class.java)
        idle()
        var c: BrowserController? = null
        s.onActivity { a -> c = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        val ctl = c!!
        assertEquals("the look under test", glass, ctl.settings.liquidGlass)
        // Android's bars, given before the page opens as a phone does: status at the top; at the bottom a gesture line (nothing tappable) or buttons.
        s.onActivity { a ->
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 24, 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, nav))
                .setInsets(WindowInsetsCompat.Type.tappableElement(), Insets.of(0, 24, 0, tappable))
                .setInsets(WindowInsetsCompat.Type.systemGestures(), Insets.of(0, 24, 0, nav))
                .build()
            fun send(v: View) { ViewCompat.dispatchApplyWindowInsets(v, insets); if (v is ViewGroup) for (i in 0 until v.childCount) send(v.getChildAt(i)) }
            send(a.window.decorView)
        }
        idle()
        s.onActivity { ctl.submit("https://duckduckgo.com/?q=hey+bro") }
        idle(2000)
        var gap = -1
        s.onActivity { a ->
            val root = a.window.decorView
            // The frame the page fills (Robolectric's stand-in WebView doesn't size itself).
            val page = ctl.current!!.webView!!.parent as View
            val at = IntArray(2).also { page.getLocationInWindow(it) }
            gap = root.height - (at[1] + page.height)
        }
        s.close()
        return gap
    }

    @Test fun gestureLinePageReachesTheEdge() {
        assertEquals("glass look", 0, pageBottomGap(glass = true, nav = 48, tappable = 0))
        assertEquals("plain look", 0, pageBottomGap(glass = false, nav = 48, tappable = 0))
    }

    @Test fun threeButtonsPageStopsAboveThem() {
        assertEquals("glass look", 48, pageBottomGap(glass = true, nav = 48, tappable = 48))
        assertEquals("plain look", 48, pageBottomGap(glass = false, nav = 48, tappable = 48))
    }
}
