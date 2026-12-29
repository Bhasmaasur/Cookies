package app.cookies.browser.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Looper
import android.webkit.WebResourceRequest
import android.webkit.WebView
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.browser.BrowserTab
import app.cookies.browser.browser.CookiesWebViewClient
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
import org.robolectric.shadows.ShadowNetworkCapabilities
import org.robolectric.shadows.ShadowWebView
import java.time.Duration

/**
 * Pages that don't load: through the real activity, controller and page client. A dropped or
 * changed connection is tried again by itself; a load replaced by another isn't an error; an
 * http:// site whose HTTPS never answers opens over http after 3 seconds.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class LoadingRecoveryTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    private lateinit var s: ActivityScenario<MainActivity>
    private lateinit var ctl: BrowserController

    private fun idle(ms: Long = 1000) {
        compose.mainClock.autoAdvance = false
        var left = ms
        while (left > 0) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50)); compose.mainClock.advanceTimeBy(50); left -= 50 }
    }

    private val cm get() = ApplicationProvider.getApplicationContext<Context>().getSystemService(ConnectivityManager::class.java)

    private fun setOnline(on: Boolean) {
        val shadow = shadowOf(cm)
        shadow.setDefaultNetworkActive(on)
        if (on) {
            shadow.setActiveNetworkInfo(org.robolectric.shadows.ShadowNetworkInfo.newInstance(
                android.net.NetworkInfo.DetailedState.CONNECTED, ConnectivityManager.TYPE_WIFI, 0, true, android.net.NetworkInfo.State.CONNECTED))
            val caps = ShadowNetworkCapabilities.newInstance()
            shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            shadow.setNetworkCapabilities(cm.activeNetwork, caps)
        } else shadow.setActiveNetworkInfo(null)
    }

    private fun open(url: String): Pair<BrowserTab, WebView> {
        s = ActivityScenario.launch(MainActivity::class.java)
        idle()
        s.onActivity { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        setOnline(true)
        s.onActivity { ctl.submit(url) }
        idle()
        val tab = ctl.current!!
        return tab to tab.webView!!
    }

    private fun client(wv: WebView) = shadowOf(wv).webViewClient as CookiesWebViewClient

    /** Robolectric's WebView only remembers the last address it was given: a marker shows nothing loaded since. */
    private fun mark(wv: WebView) = s.onActivity { wv.loadUrl(MARK) }
    private fun lastLoaded(wv: WebView): String? = shadowOf(wv).lastLoadedUrl

    private companion object { const val MARK = "about:blank" }

    /** The address bar sets the tab's address before the page is there: the numbers must start again all the same. */
    @Test fun everyPageIsCountedFromTheStart() {
        val (tab, wv) = open("https://news.example/a")
        s.onActivity { client(wv).onPageStarted(wv, "https://news.example/a", null); tab.blocked = 40; tab.blockedFrom["ads.example"] = 40; tab.readable = true; ctl.submit("https://other.example/") }
        idle()
        s.onActivity { client(tab.webView!!).onPageStarted(tab.webView!!, "https://other.example/", null) }
        assertEquals(0, tab.blocked)
        assertTrue(tab.blockedFrom.isEmpty())
        assertFalse(tab.readable)
    }

    @Test fun aDroppedConnectionIsTriedAgainByItself() {
        val (tab, wv) = open("https://news.example/a")
        assertTrue("online in the test", ctl.isOnline())
        s.onActivity { client(wv).pageFailed(wv, Uri.parse("https://news.example/a"), "net::ERR_NETWORK_CHANGED") }
        val err = tab.error
        assertNotNull(err)
        assertTrue("says it will try again", err!!.autoRetry)
        mark(wv)
        idle(600)
        assertEquals("tried again by itself", "https://news.example/a", lastLoaded(wv))
        assertTrue("the error page stays, saying so", tab.retrying && tab.error != null)
        compose.onNodeWithText("Trying again\u2026").assertExists()
        // This time it loads.
        s.onActivity {
            client(wv).onPageStarted(wv, "https://news.example/a", null)
            client(wv).onPageFinished(wv, "https://news.example/a")
        }
        assertNull(tab.error)
        assertFalse(tab.retrying)
        // Nothing left to try again.
        mark(wv)
        idle(40_000)
        assertEquals(MARK, lastLoaded(wv))
        s.close()
    }

    @Test fun offlineWaitsForTheConnectionThenLoads() {
        val (tab, wv) = open("https://news.example/b")
        setOnline(false)
        s.onActivity { client(wv).pageFailed(wv, Uri.parse("https://news.example/b"), "net::ERR_INTERNET_DISCONNECTED") }
        assertEquals("You're offline", tab.error?.title)
        assertTrue(tab.error!!.offline)
        idle(300)
        compose.onNodeWithText("Waiting for a connection").assertExists()
        mark(wv)
        idle(40_000)
        assertEquals("nothing while offline", MARK, lastLoaded(wv))
        // The connection comes back: Android tells the app, and the page loads.
        setOnline(true)
        s.onActivity { shadowOf(cm).networkCallbacks.forEach { it.onAvailable(cm.activeNetwork!!) } }
        idle(1_000)
        assertEquals("https://news.example/b", lastLoaded(wv))
        s.close()
    }

    @Test fun aLoadReplacedByAnotherIsNotAnError() {
        val (tab, wv) = open("https://news.example/c")
        s.onActivity { client(wv).pageFailed(wv, Uri.parse("https://news.example/c"), "net::ERR_ABORTED") }
        assertNull(tab.error)
        s.close()
    }

    @Test fun aRealErrorWaitsForYou() {
        val (tab, wv) = open("https://news.example/d")
        s.onActivity { client(wv).pageFailed(wv, Uri.parse("https://news.example/d"), "net::ERR_CERT_AUTHORITY_INVALID") }
        assertFalse(tab.error!!.autoRetry)
        mark(wv)
        idle(40_000)
        assertEquals(MARK, lastLoaded(wv))
        s.close()
    }

    @Test fun anotherAddressCancelsTheRetry() {
        val (tab, wv) = open("https://news.example/e")
        s.onActivity { client(wv).pageFailed(wv, Uri.parse("https://news.example/e"), "net::ERR_CONNECTION_RESET") }
        s.onActivity { ctl.load(tab, "https://other.example/") }
        mark(wv)
        idle(40_000)
        assertEquals("no reload of the old address", MARK, lastLoaded(wv))
        s.close()
    }

    @Test fun httpsThatNeverAnswersAsksBeforeGoingWithout() {
        val (tab, wv) = open("http://old.example/page")
        ctl.safety.answersSecurely = { false }
        assertEquals("tried over HTTPS first", "https://old.example/page", lastLoaded(wv))
        idle(3_500)
        assertEquals("not opened without encryption by itself", "https://old.example/page", lastLoaded(wv))
        assertNotNull(tab.error?.warning)
        s.onActivity { ctl.safety.answer(tab, app.cookies.browser.security.SafetyGuard.Answer.PROCEED) }
        assertEquals("the plain address, once you said so", "http://old.example/page", lastLoaded(wv))
        assertTrue("old.example" in tab.httpOnlyHosts)
        s.close()
    }

    @Test fun httpsThatNeverAnswersAlsoAfterAnotherPage() {
        val (tab, wv) = open("https://news.example/start")
        // The first page loads fully: the progress bar is at 100%.
        s.onActivity {
            client(wv).onPageStarted(wv, "https://news.example/start", null)
            client(wv).onPageFinished(wv, "https://news.example/start")
        }
        assertEquals(1f, tab.progress)
        ctl.safety.answersSecurely = { false }
        s.onActivity { ctl.load(tab, "http://old2.example/page") }
        assertEquals("https://old2.example/page", lastLoaded(wv))
        idle(3_500)
        assertNotNull(tab.error?.warning)
        assertEquals("old2.example", tab.pageHost)
        s.close()
    }

    @Test fun httpsThatAnswersStays() {
        val (_, wv) = open("http://fine.example/page")
        assertEquals("https://fine.example/page", lastLoaded(wv))
        // The page asks for its first picture: the site answered over HTTPS.
        val req = object : WebResourceRequest {
            override fun getUrl() = Uri.parse("https://cdn.fine.example/logo.png")
            override fun isForMainFrame() = false
            override fun isRedirect() = false
            override fun hasGesture() = false
            override fun getMethod() = "GET"
            override fun getRequestHeaders() = mapOf("Referer" to "https://fine.example/page", "Accept" to "image/avif,image/webp,*/*")
        }
        s.onActivity { client(wv).shouldInterceptRequest(wv, req) }
        idle(4_000)
        assertEquals("https://fine.example/page", lastLoaded(wv))
        s.close()
    }

    @Test fun aTappedPictureLinkCountsAsItsLink() {
        val (tab, wv) = open("https://news.example/f")
        // WebView names the picture's address (a CDN) for a picture inside a link…
        shadowOf(wv).setHitTestResult(ShadowWebView.createHitTestResult(WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE, "https://cdn.pics.example/t.jpg"))
        assertEquals("cdn.pics.example", ctl.tappedLinkSite(tab, wv))
        // …the page script says which link the finger was on.
        tab.touchedLink = "https://story.example" to android.os.SystemClock.uptimeMillis()
        assertEquals("story.example", ctl.tappedLinkSite(tab, wv))
        // A plain link is WebView's own answer.
        shadowOf(wv).setHitTestResult(ShadowWebView.createHitTestResult(WebView.HitTestResult.SRC_ANCHOR_TYPE, "https://plain.example/x"))
        assertEquals("plain.example", ctl.tappedLinkSite(tab, wv))
        s.close()
    }
}
