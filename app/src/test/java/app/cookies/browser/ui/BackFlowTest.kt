package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.webkit.JavaScriptReplyProxy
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
import java.time.Duration

/** Back, through the real activity: the page it opens is told where you were, unless it was kept as it was. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class BackFlowTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    private class Reply : JavaScriptReplyProxy() {
        val sent = ArrayList<String>()
        override fun postMessage(message: String) { sent += message }
        override fun postMessage(message: ByteArray) {}
        override fun executeJavaScript(script: String, callback: androidx.webkit.WebViewOutcomeReceiver<String, androidx.webkit.JavaScriptExecutionException>?) {}
    }

    private fun idle(seconds: Int = 1) {
        compose.mainClock.autoAdvance = false
        repeat(seconds * 4) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250)); compose.mainClock.advanceTimeBy(250) }
        compose.waitForIdle()
    }

    @Test fun backTellsARebuiltPageWhereYouWere() {
        val s = ActivityScenario.launch(MainActivity::class.java)
        idle()
        var c: BrowserController? = null
        s.onActivity { a -> c = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        val ctl = c!!
        s.onActivity { ctl.submit("https://news.example/list") }
        idle(2)
        val tab = ctl.current!!
        s.onActivity { ctl.load(tab, "https://news.example/story/1") }
        idle(2)
        tab.scrollMemory.remember("https://news.example/list", 4200)
        // Robolectric's WebView doesn't keep history by itself: the two visits are put in by hand.
        s.onActivity {
            val shadow = shadowOf(tab.webView!!)
            shadow.pushEntryToHistory("https://news.example/list")
            shadow.pushEntryToHistory("https://news.example/story/1")
        }
        var handled = false
        s.onActivity { handled = ctl.handleBack() }
        idle()
        assertTrue(handled)
        // The list page, rebuilt, says hello: it's told where you were.
        val rebuilt = Reply()
        s.onActivity { ctl.onPageHello(tab, "https://news.example/list", false, rebuilt) }
        assertEquals(listOf("scrollto:4200"), rebuilt.sent)
        // Forward, then Back again, this time the page was kept as it was: nothing to do.
        s.onActivity { ctl.goForward() }
        idle()
        s.onActivity { ctl.handleBack() }
        idle()
        val kept = Reply()
        s.onActivity { ctl.onPageHello(tab, "https://news.example/list", true, kept) }
        assertTrue(kept.sent.isEmpty())
        s.close()
    }
}
