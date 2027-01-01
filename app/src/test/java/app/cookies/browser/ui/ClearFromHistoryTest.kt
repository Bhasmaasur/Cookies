package app.cookies.browser.ui

import android.os.Bundle
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.Screen
import app.cookies.browser.browser.BrowserTab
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

/** The bin in History, through the real app: the list of pages, or everything browsing leaves behind. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClearFromHistoryTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var ctl: BrowserController
    private val jar get() = CookieManager.getInstance()
    private val site = "https://shop.example/"

    private fun idle() {
        compose.mainClock.autoAdvance = false
        repeat(4) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250)); compose.mainClock.advanceTimeBy(250) }
    }
    private fun ui(block: (MainActivity) -> Unit) { scenario.onActivity { block(it) }; idle() }
    @After fun close() { runCatching { scenario.close() } }

    private fun start() {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        scenario = ActivityScenario.launch(MainActivity::class.java)
        idle()
        ui { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        ui {
            ctl.load(ctl.current!!, site)
            ctl.history.record(site, "The shop"); ctl.history.record("https://news.example/", "The news")
            ctl.bookmarks.add(site, "My shop")
            jar.setCookie(site, "session=me")
            ctl.open(Screen.HISTORY)
        }
    }

    private fun bin() { compose.onNodeWithContentDescription("Clear browsing data").performClick(); idle() }
    private fun tap(text: String) { compose.onNodeWithText(text).performClick(); idle() }
    private fun signedIn() = "session=me" in jar.getCookie(site).orEmpty()

    @Test fun historyOnlyTakesTheListAndNothingElse() {
        start()
        val address = ctl.current!!.url
        bin()
        compose.onNodeWithText("History only").assertIsSelected()
        compose.onNodeWithText("Everything").assertIsNotSelected()
        tap("Clear")
        assertTrue(ctl.history.isEmpty())
        compose.onNodeWithText("No history yet").assertExists()
        assertTrue("still signed in", signedIn())
        assertEquals(listOf("My shop"), ctl.bookmarks.items.map { it.title })
        assertEquals(address, ctl.current!!.url)
    }

    @Test fun everythingWaitsForClearAndSaysThatItSignsYouOut() {
        start()
        bin()
        tap("Everything")
        compose.onNodeWithText("Everything").assertIsSelected()
        compose.onNodeWithText("You'll be signed out of sites", substring = true).assertExists()
        assertTrue("choosing it clears nothing yet", signedIn() && !ctl.history.isEmpty())
        tap("Cancel")
        assertTrue("nor does Cancel", signedIn() && !ctl.history.isEmpty())
        // The next time it starts on the smaller one again.
        bin()
        compose.onNodeWithText("History only").assertIsSelected()
        tap("Everything"); tap("Clear")
        assertFalse("signed out", signedIn())
        assertTrue(ctl.history.isEmpty())
        assertEquals("Browsing data cleared", ctl.message?.text)
        assertEquals("bookmarks stay", listOf("My shop"), ctl.bookmarks.items.map { it.title })
        assertEquals("the tab stays", 1, ctl.tabs.size)
        assertEquals("on its page", site, ctl.current!!.url)
    }

    @Test fun everythingIsInReachWithoutAnyHistory() {
        start()
        ui { ctl.history.clear() }
        bin()
        compose.onNodeWithText("History only").assertIsNotEnabled().assertIsNotSelected()
        compose.onNodeWithText("Everything").assertIsEnabled().assertIsSelected()
        tap("Clear")
        assertFalse(signedIn())
        compose.onAllNodesWithText("Everything").fetchSemanticsNodes().let { assertTrue("the question is gone", it.isEmpty()) }
    }

    /** What the button in Settings left behind: the files of normal tabs when a private one came first, closed tabs, and Back in a tab that sleeps. */
    @Test fun nothingOfBrowsingIsLeftBehind() {
        start()
        val normal = ctl.current!!.webView!!
        lateinit var private: WebView
        val asleep = BrowserTab(900, "https://asleep.example/", "Asleep").apply { savedState = Bundle().apply { putString("pages", "back") } }
        ui { a ->
            private = WebView(a)
            ctl.tabs.add(0, BrowserTab(901, "https://secret.example/", "Secret", isPrivate = true).apply { webView = private })
            ctl.tabs.add(asleep)
            ctl.closedPages.add(BrowserController.ClosedPage("https://closed.example/", "Closed", 1L))
        }
        bin(); tap("Everything"); tap("Clear")
        assertTrue("the cache of normal tabs", shadowOf(normal).wasClearCacheCalled())
        assertFalse("private tabs have their own", shadowOf(private).wasClearCacheCalled())
        assertTrue(ctl.closedPages.isEmpty())
        assertNull(asleep.savedState)
        assertEquals("it still opens on its page", "https://asleep.example/", asleep.pendingUrl)
    }
}
