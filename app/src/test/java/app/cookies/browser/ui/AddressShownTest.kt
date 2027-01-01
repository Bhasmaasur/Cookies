package app.cookies.browser.ui

import android.net.Uri
import android.os.Looper
import android.webkit.WebResourceRequest
import android.webkit.WebView
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.browser.BrowserTab
import app.cookies.browser.browser.CookiesWebViewClient
import org.junit.After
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

/** The address bar names the page that's open. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class AddressShownTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var ctl: BrowserController

    private fun idle(ms: Long = 600) {
        compose.mainClock.autoAdvance = false
        repeat((ms / 100).toInt().coerceAtLeast(1)) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)); compose.mainClock.advanceTimeBy(100) }
    }
    private fun ui(ms: Long = 600, block: () -> Unit) { scenario.onActivity { block() }; idle(ms) }
    private fun client(wv: WebView) = shadowOf(wv).webViewClient as CookiesWebViewClient
    private fun last(tab: BrowserTab) = shadowOf(tab.webView!!).lastLoadedUrl

    /** What WebView tells the app when a page opens. */
    private fun opens(tab: BrowserTab, url: String) = ui {
        val wv = tab.webView!!
        client(wv).onPageStarted(wv, url, null); client(wv).doUpdateVisitedHistory(wv, url, false)
        client(wv).onPageCommitVisible(wv, url); client(wv).onPageFinished(wv, url)
    }

    private fun start(url: String): BrowserTab {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        scenario = ActivityScenario.launch(MainActivity::class.java)
        idle()
        scenario.onActivity { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        ctl.history.clear()
        // (A phone that has just been switched on: the first two seconds count as "right after a blocked pop-up".)
        idle(3_000)
        ui { ctl.submit(url) }
        return ctl.current!!
    }

    @After fun close() { runCatching { scenario.close() } }

    private fun link(url: String, redirect: Boolean = false) = object : WebResourceRequest {
        override fun getUrl(): Uri = Uri.parse(url)
        override fun isForMainFrame() = true
        override fun isRedirect() = redirect
        override fun hasGesture() = true
        override fun getMethod() = "GET"
        override fun getRequestHeaders() = emptyMap<String, String>()
    }

    private fun bar(text: String) = compose.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun padlock() = compose.onAllNodesWithContentDescription("Secure connection", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun thePadlockComesWithThePage() {
        val tab = start("https://news.example/")
        assertEquals("what was typed", "https://news.example/", tab.shownUrl)
        assertTrue(bar("news.example"))
        assertFalse("nothing is open yet", padlock())
        opens(tab, "https://news.example/")
        assertTrue(tab.arrived)
        assertTrue(padlock())
    }

    @Test fun aLinkNamesItsSiteOnceItIsOpen() {
        val tab = start("https://news.example/")
        opens(tab, "https://news.example/")
        val wv = tab.webView!!
        ui { assertTrue(client(wv).shouldOverrideUrlLoading(wv, link("https://other.example/story?fbclid=1"))) }
        assertEquals("on its way, without the code", "https://other.example/story", last(tab))
        assertTrue(bar("news.example")); assertFalse(bar("other.example"))
        assertEquals("news.example", tab.pageHost)
        idle(16_000)
        assertTrue("however long it takes", bar("news.example")); assertFalse(bar("other.example"))
        opens(tab, "https://other.example/story")
        assertTrue(bar("other.example")); assertTrue(padlock())
        assertEquals("https://other.example/story", tab.url)
    }

    @Test fun anAddressThatNeverOpensLeavesNothing() {
        val tab = start("https://news.example/")
        opens(tab, "https://news.example/")
        val wv = tab.webView!!
        // A link the app changes, a plain one, and one that's sent on.
        for ((first, then) in listOf("https://other.example/a?fbclid=1" to "https://other.example/a", "https://other.example/b" to "https://other.example/b", "https://other.example/c" to "https://third.example/d")) {
            ui { if (!client(wv).shouldOverrideUrlLoading(wv, link(first)) && then != first) client(wv).shouldOverrideUrlLoading(wv, link(then, redirect = true)) }
            ui { client(wv).onPageFinished(wv, then) }
            assertEquals("https://news.example/", tab.url); assertEquals("https://news.example/", tab.shownUrl)
            assertEquals("news.example", tab.pageHost)
            assertTrue(bar("news.example")); assertTrue("the page that's open is as it was", padlock())
            assertTrue("not a page you were on", ctl.history.all().none { "other.example" in it.url || "third.example" in it.url })
        }
    }

    @Test fun whatYouTypeShowsAtOnceWithoutAPadlock() {
        val tab = start("https://news.example/")
        opens(tab, "https://news.example/")
        val wv = tab.webView!!
        ui { ctl.submit("https://other.example/") }
        assertTrue(bar("other.example")); assertFalse(padlock())
        // The page that's open may change its own address meanwhile, or finish.
        ui { client(wv).doUpdateVisitedHistory(wv, "https://news.example/#part", false) }
        assertFalse(padlock() && bar("other.example"))
        ui { client(wv).onPageFinished(wv, "https://other.example/") }
        assertTrue("it never opened", bar("news.example")); assertTrue(padlock())
        ui { ctl.submit("https://other.example/") }
        // The page sends the tab elsewhere first.
        ui { client(wv).shouldOverrideUrlLoading(wv, link("https://third.example/")) }
        assertTrue(bar("news.example")); assertFalse(bar("third.example"))
        opens(tab, "https://third.example/")
        assertTrue(bar("third.example")); assertTrue(padlock())
    }

    @Test fun aFileIsSavedFromThePageItIsOn() {
        val tab = start("https://news.example/")
        opens(tab, "https://news.example/")
        val wv = tab.webView!!
        ui { client(wv).shouldOverrideUrlLoading(wv, link("https://files.example/report.pdf?fbclid=1")) }
        ui { ctl.onDownloadRequested(tab, "https://files.example/report.pdf", null, null, "application/pdf", 10) }
        val prompt = ctl.sheet as app.cookies.browser.Sheet.DownloadPrompt
        assertEquals("https://news.example/", prompt.referer)
        ui { ctl.sheet = null }
        assertTrue(bar("news.example")); assertTrue(padlock())
        // One you typed: the page you were on isn't told to its site.
        ui { ctl.submit("https://files.example/other.pdf") }
        ui { ctl.onDownloadRequested(tab, "https://files.example/other.pdf", null, null, "application/pdf", 10) }
        assertEquals("https://files.example/other.pdf", (ctl.sheet as app.cookies.browser.Sheet.DownloadPrompt).referer)
        ui { ctl.sheet = null }
        assertTrue(bar("news.example")); assertTrue(padlock())
    }
}
