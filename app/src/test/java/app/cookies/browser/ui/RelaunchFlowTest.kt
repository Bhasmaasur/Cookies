package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/**
 * The reported crash: open a site, let it run, close the app, reopen it, close that site's tab,
 * then tap + for a new tab. Drives the real activity and the real tab switcher.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class RelaunchFlowTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    private fun controllerOf(s: ActivityScenario<MainActivity>): BrowserController {
        var c: BrowserController? = null
        s.onActivity { a -> c = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        return c!!
    }

    // The home page's cookie "breathes" forever, so Compose's clock is stepped by hand.
    private fun idle(seconds: Long = 1) {
        compose.mainClock.autoAdvance = false
        repeat(seconds.toInt().coerceAtLeast(1) * 4) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250))
            compose.mainClock.advanceTimeBy(250)
        }
        compose.waitForIdle()
    }

    private fun closeOnlyTabAndTapPlus(s: ActivityScenario<MainActivity>) {
        val c = controllerOf(s)
        assertEquals(1, c.tabs.size)
        assertTrue("restored tab should be the site", !c.tabs[0].showingHome)
        s.onActivity { c.openTabSwitcher() }
        idle()
        compose.onAllNodesWithContentDescription("Close tab")[0].performClick()
        idle()
        assertEquals(0, c.tabs.size)
        compose.onNodeWithContentDescription("New tab").performClick()
        idle(3)
        assertEquals(1, c.tabs.size)
        assertTrue(c.tabs[0].showingHome)
    }

    @Test fun swipedAwayThenReopened() {
        compose.mainClock.autoAdvance = false
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        val first = ActivityScenario.launch(MainActivity::class.java)
        idle()
        first.onActivity { controllerOf(first).submit("example.com") }
        idle(20) // "let it run a while"
        first.moveToState(Lifecycle.State.CREATED)
        idle(5)
        first.close() // the activity is destroyed, the process lives on
        idle(2)
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        val second = ActivityScenario.launch(MainActivity::class.java)
        idle(3)
        closeOnlyTabAndTapPlus(second)
        second.close()
    }

    /**
     * Every way the browser screen's layout can change under a restored page: glass on and off,
     * toolbar top and bottom, page to home to no tab and back, menus and find in page.
     */
    @Test fun layoutChangesAfterReopeningOnAPage() {
        compose.mainClock.autoAdvance = false
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        val first = ActivityScenario.launch(MainActivity::class.java)
        idle()
        first.onActivity { controllerOf(first).submit("example.com") }
        idle(5)
        first.moveToState(Lifecycle.State.CREATED)
        first.close()
        idle()
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        val s = ActivityScenario.launch(MainActivity::class.java)
        idle(2)
        val c = controllerOf(s)
        for (glass in listOf(true, false, true)) for (top in listOf(true, false, true)) {
            s.onActivity { c.settings.liquidGlass = glass; c.settings.splitToolbar = false; c.settings.toolbarOnTop = top }
            idle()
            s.onActivity { c.showHome() }; idle()
            s.onActivity { c.submit("example.org") }; idle()
            s.onActivity { c.sheet = app.cookies.browser.Sheet.Menu }; idle()
            s.onActivity { c.sheet = null; c.openFind() }; idle()
            s.onActivity { c.closeFind(); c.openTabSwitcher() }; idle()
            s.onActivity { c.closeTab(c.tabs.first()) }; idle()
            s.onActivity { c.openNewTab(); c.sheet = null }; idle()
            s.onActivity { c.submit("example.net") }; idle()
            s.onActivity { c.editingAddress = true }; idle()
            s.onActivity { c.editingAddress = false }; idle()
        }
        assertEquals(1, c.tabs.size)
        s.close()
    }

    /** A page's picture report opens the menu only during a real touch and hold, once per press. */
    @Test fun pagePressOpensThePictureMenuOnlyDuringAHold() {
        compose.mainClock.autoAdvance = false
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        val s = ActivityScenario.launch(MainActivity::class.java)
        idle()
        val c = controllerOf(s)
        s.onActivity { c.submit("example.com") }
        idle(2)
        val tab = c.current!!
        val img = "https://cdn.britannica.com/42/93542-050/Chariot-Festival-Puri.jpg"
        s.onActivity {
            // No touch at all (a page making it up): ignored.
            c.onPagePress(tab, img, null)
            assertEquals(null, c.sheet)
            // A quick tap, not a hold: ignored.
            val now = android.os.SystemClock.uptimeMillis()
            tab.touchDownAt = now - 120; tab.touchUpAt = now - 20
            c.onPagePress(tab, img, null)
            assertEquals(null, c.sheet)
            // A touch and hold: the picture menu opens.
            tab.touchDownAt = now - 900; tab.touchUpAt = 0
            c.onPagePress(tab, img, "https://www.britannica.com/topic/Rath-Yatra")
            val sheet = c.sheet as app.cookies.browser.Sheet.Link
            assertEquals(img, sheet.imageUrl)
            assertEquals("https://www.britannica.com/topic/Rath-Yatra", sheet.linkUrl)
            // A second report for the same press doesn't open another menu or change it.
            c.onPagePress(tab, "https://example.com/other.jpg", null)
            assertEquals(img, (c.sheet as app.cookies.browser.Sheet.Link).imageUrl)
            // Only pictures: other kinds of address are refused.
            c.sheet = null
            tab.touchDownAt = now - 800
            c.onPagePress(tab, "javascript:alert(1)", null)
            assertEquals(null, c.sheet)
        }
        idle()
        s.close()
    }

    @Test fun backgroundedThenReopened() {
        compose.mainClock.autoAdvance = false
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        val s = ActivityScenario.launch(MainActivity::class.java)
        idle()
        s.onActivity { controllerOf(s).submit("example.com") }
        idle(20)
        s.moveToState(Lifecycle.State.CREATED) // home button
        s.onActivity { a -> a.onTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) }
        idle(60)
        s.moveToState(Lifecycle.State.RESUMED)
        idle(3)
        closeOnlyTabAndTapPlus(s)
        s.close()
    }
}
