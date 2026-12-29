package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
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
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** The star in the address bar: one tap bookmarks the page, another removes it, touch and hold renames it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BookmarkStarTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    private fun idle(seconds: Int = 1) {
        compose.mainClock.autoAdvance = false
        repeat(seconds * 4) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250)); compose.mainClock.advanceTimeBy(250) }
        compose.waitForIdle()
    }

    @Test fun starBookmarksInOneTap() {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        val s = ActivityScenario.launch(MainActivity::class.java)
        idle()
        var c: BrowserController? = null
        s.onActivity { a -> c = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        val ctl = c!!
        s.onActivity { ctl.bookmarks.items.clear(); ctl.load(ctl.current!!, "https://news.example/story") }
        idle(2)
        val url = ctl.current!!.url
        compose.onNodeWithContentDescription("Bookmark").performClick()
        idle()
        assertTrue(ctl.bookmarks.isBookmarked(url))
        assertEquals("Bookmarked", ctl.message?.text)
        assertEquals("Edit", ctl.message?.actionLabel)
        // Filled now; tapping again removes it, with Undo.
        compose.onNodeWithContentDescription("Bookmarked").performClick()
        idle()
        assertFalse(ctl.bookmarks.isBookmarked(url))
        s.onActivity { ctl.message!!.action!!.invoke() }
        idle()
        assertTrue(ctl.bookmarks.isBookmarked(url))
        // Touch and hold: rename it. (The dialog itself isn't waited on: Robolectric never sees a
        // dialog holding a text field go idle, the stock Material one included.)
        compose.onNodeWithContentDescription("Bookmarked").performTouchInput { longClick() }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
        assertEquals(url, ctl.editingBookmark?.url)
        s.onActivity { ctl.editingBookmark = null }
        s.close()
    }
}
