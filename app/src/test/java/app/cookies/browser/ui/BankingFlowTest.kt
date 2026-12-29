package app.cookies.browser.ui

import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.view.MotionEvent
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.webkit.WebView
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.webkit.JavaScriptReplyProxy
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.Screen
import app.cookies.browser.Sheet
import app.cookies.browser.browser.BrowserTab
import app.cookies.browser.browser.CookiesWebView
import app.cookies.browser.browser.CookiesWebViewClient
import app.cookies.browser.browser.SiteWarning
import org.json.JSONObject
import org.junit.After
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
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** Banking in Cookies, attacked: fake copies, networks that get in between, other apps, and what's left on the phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BankingFlowTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var ctl: BrowserController

    private class Reply : JavaScriptReplyProxy() {
        val sent = ArrayList<String>()
        override fun postMessage(message: String) { sent += message }
        override fun postMessage(message: ByteArray) {}
        override fun executeJavaScript(script: String, callback: androidx.webkit.WebViewOutcomeReceiver<String, androidx.webkit.JavaScriptExecutionException>?) {}
    }

    private fun idle(ms: Long = 1000) {
        compose.mainClock.autoAdvance = false
        repeat((ms / 250).toInt().coerceAtLeast(1)) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250)); compose.mainClock.advanceTimeBy(250) }
    }

    private fun ui(ms: Long = 1000, block: (MainActivity) -> Unit) { scenario.onActivity { block(it) }; idle(ms) }

    private fun start() {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        scenario = ActivityScenario.launch(MainActivity::class.java)
        idle()
        scenario.onActivity { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        ctl.passwords.store.logins.forEach { ctl.passwords.store.delete(it.id) }
        ctl.settings.siteProtection.keys.forEach { ctl.settings.setSiteProtection(it, null) }
        ctl.settings.forgetHttpAllowed()
        ctl.settings.protectionExplained = true
        ctl.history.clear()
        ctl.safety.answersSecurely = { false }
        idle()
    }

    @After fun close() { runCatching { scenario.close() } }

    private fun client(wv: WebView) = shadowOf(wv).webViewClient as CookiesWebViewClient
    private fun lastLoaded(tab: BrowserTab): String? = tab.webView?.let { shadowOf(it).lastLoadedUrl }

    private fun page(tab: BrowserTab, url: String) = ui {
        val wv = tab.webView!!
        client(wv).onPageStarted(wv, url, null); client(wv).onPageCommitVisible(wv, url); client(wv).onPageFinished(wv, url)
    }

    private fun visit(url: String): BrowserTab { ui { ctl.load(ctl.current!!, url) }; page(ctl.current!!, url); return ctl.current!! }

    private fun secret(): Boolean { var f = 0; scenario.onActivity { f = it.window.attributes.flags }; return f and WindowManager.LayoutParams.FLAG_SECURE != 0 }

    // ------------------------------------------------------------ what a bank's firewall sees

    /** 2.2.0 first sent "X-Requested-With" without a value: SBI, HDFC NetBanking, Kotak and others answered "Request Rejected". */
    @Test fun aBankIsAskedNothingItsFirewallTurnsAway() {
        start()
        for (gpc in listOf(true, false)) for (url in listOf("https://www.onlinesbi.sbi/", "https://netbanking.hdfcbank.com/netbanking/", "https://news.example/")) {
            ctl.settings.globalPrivacyControl = gpc
            val tab = visit(url)
            val sent = shadowOf(tab.webView!!).lastAdditionalHttpHeaders.orEmpty()
            assertTrue("nothing without a value: $sent", sent.values.none { it.isBlank() })
            assertTrue("$sent", sent.keys.none { it.equals("X-Requested-With", true) })
            assertEquals(if (gpc) "1" else null, sent["Sec-GPC"])
            assertNull(tab.error)
        }
    }

    // ------------------------------------------------------------ fake copies

    @Test fun aFakeBankIsStoppedBeforeAnythingLoads() {
        start()
        val tab = visit("https://news.example/")
        ui { ctl.load(tab, "https://hdfcbank-kyc-update.com/login") }
        assertEquals(SiteWarning.Kind.LOOKALIKE, tab.error?.warning?.kind)
        assertEquals("nothing of it was asked for", "https://news.example/", lastLoaded(tab))
        compose.onNodeWithText("This may not be HDFC Bank").assertExists()
        picture("warning-fake")
        // Back: to the page you were on, not one further.
        ui { assertTrue(ctl.handleBack()) }
        assertNull(tab.error); assertEquals("https://news.example/", tab.url)
        // The way to the real one.
        ui { ctl.load(tab, "https://hdfcbank-kyc-update.com/login") }
        compose.onNodeWithText("Go to hdfc.bank.in").performClick(); idle()
        assertEquals("https://hdfc.bank.in/", lastLoaded(tab))
        // Your word counts, until Cookies closes.
        ui { ctl.load(tab, "https://hdfcbank-kyc-update.com/login") }
        compose.onNodeWithText("Open it anyway").performScrollTo().performClick(); idle()
        assertNull(tab.error); assertEquals("https://hdfcbank-kyc-update.com/login", lastLoaded(tab))
    }

    @Test fun aFakeBankReachedFromAPageIsStoppedToo() {
        start()
        val tab = visit("https://news.example/")
        val wv = tab.webView!!
        var stopped = false
        ui { stopped = client(wv).shouldOverrideUrlLoading(wv, request("https://paypal.com.signin.example/")) }
        assertTrue(stopped)
        assertEquals("paypal.com.signin.example", tab.pageHost)
        assertNotNull(tab.error?.warning)
        ui { ctl.handleBack() }
        // By a form or a script, which don't ask first.
        ui { client(wv).onPageStarted(wv, "https://paypa1.com/", null) }
        assertEquals(SiteWarning.Kind.LOOKALIKE, tab.error?.warning?.kind)
    }

    @Test fun aCopyOfASiteYouHaveAPasswordFor() {
        start()
        ui { ctl.passwords.store.save("https://www.marketplace.example", "me", "secret-1") }
        val tab = visit("https://news.example/")
        ui { ctl.load(tab, "https://rnarketplace.example/") }
        assertEquals("https://marketplace.example/", tab.error?.warning?.real)
        ui { ctl.load(tab, "https://www.marketplace.example/") }
        assertNull(tab.error)
    }

    @Test fun knownScamPagesDontOpen() {
        start()
        val bad = "example-phish." + "test"
        val tab = visit("https://news.example/")
        val listed = app.cookies.browser.CookiesApp.instance.assets.open("filters/threats.txt").bufferedReader().useLines { l -> l.first { it.startsWith("||") } }.removePrefix("||").removeSuffix("^")
        fun answer(url: String): String? { var r: String? = null; val t = Thread { r = client(tab.webView!!).shouldInterceptRequest(tab.webView!!, request(url))?.data?.bufferedReader()?.readText() }; t.start(); t.join(); return r }
        val page = answer("https://$listed/login")
        assertTrue("Expected the local protection page, entries=${ctl.shields.threatCount}: $page", page?.contains("phishing, scam and malware") == true)
        assertNull(answer("https://$bad/"))
        // Also with ad blocking off.
        ui { ctl.settings.blockAds = false }
        assertNotNull(answer("https://$listed/login"))
        ui { ctl.settings.blockAds = true }
        // Your bank over plain http never leaves the phone, however it was asked for.
        assertTrue(answer("http://www.hdfc.bank.in/pay")!!.contains("encrypted connection"))
    }

    // ------------------------------------------------- networks that get in between

    @Test fun aBankNeverOpensWithoutEncryption() {
        start()
        // Someone on the Wi-Fi keeps the encrypted side from answering.
        val tab = ctl.current!!
        ui { ctl.settings.httpsUpgrade = false; ctl.load(tab, "http://www.hdfcbank.com/") }
        assertEquals("tried encrypted, whatever the switch says", "https://www.hdfcbank.com/", lastLoaded(tab))
        ui(5000) { }
        assertEquals("Can\u2019t connect securely", tab.error?.title)
        assertNull("no way to open it anyway", tab.error!!.warning!!.proceed)
        assertEquals("https://www.hdfcbank.com/", lastLoaded(tab))
        picture("warning-insecure-bank")
        ui { ctl.settings.httpsUpgrade = true }
    }

    @Test fun aBadCertificateIsNotAWayAroundEncryption() {
        start()
        val tab = ctl.current!!
        ui { ctl.load(tab, "http://shop.example/") }
        val wv = tab.webView!!
        val handler = org.robolectric.shadow.api.Shadow.newInstanceOf(android.webkit.SslErrorHandler::class.java)
        ui { client(wv).onReceivedSslError(wv, handler, android.net.http.SslError(android.net.http.SslError.SSL_UNTRUSTED, android.net.http.SslCertificate("CN=shop.example", "CN=someone", "20260101000000", "20270101000000"), "https://shop.example/")) }
        assertEquals("it used to open http://shop.example/ at once", "https://shop.example/", lastLoaded(tab))
        assertEquals(SiteWarning.Kind.CERTIFICATE, tab.error?.warning?.kind)
        assertEquals("Open it anyway", tab.error!!.warning!!.proceed)
        // It opened encrypted before: then something is wrong here and now, and there's no way round it.
        ui { ctl.history.record("https://shop.example/", "Shop"); ctl.load(tab, "http://shop.example/") }
        ui { client(wv).onReceivedSslError(wv, handler, android.net.http.SslError(android.net.http.SslError.SSL_UNTRUSTED, android.net.http.SslCertificate("CN=shop.example", "CN=someone", "20260101000000", "20270101000000"), "https://shop.example/")) }
        assertNull(tab.error!!.warning!!.proceed)
    }

    @Test fun aSiteWithoutEncryptionOpensOnYourWord() {
        start()
        val tab = visit("https://news.example/")
        ui { ctl.load(tab, "http://old.example/page") }
        ui(5000) { }
        assertEquals("This site isn\u2019t secure", tab.error?.title)
        compose.onNodeWithText("Open it anyway").performScrollTo().performClick(); idle()
        assertEquals("http://old.example/page", lastLoaded(tab))
        page(tab, "http://old.example/page")
        compose.onNodeWithText("Not secure").assertExists()
        // Not asked again for a while; and typing a password there gets a warning first.
        ui { ctl.load(tab, "http://old.example/two") }
        assertEquals("http://old.example/two", lastLoaded(tab))
        ui { ctl.passwords.onMessage(tab, tab.webView, "http://old.example", JSONObject().put("t", "pwf").put("k", "pass").put("m", 0), Reply()) }
        assertTrue(ctl.passwords.offer!!.unsafe)
    }

    @Test fun aSlowSiteIsWaitedForNotGivenUpOn() {
        start()
        ctl.safety.answersSecurely = { true }
        val tab = ctl.current!!
        ui { ctl.load(tab, "http://slow.example/") }
        ui(6000) { }
        assertNull(tab.error)
        assertEquals("https://slow.example/", lastLoaded(tab))
    }

    // ----------------------------------------------- out of sight, nothing left behind

    @Test fun nothingOfTheBankStaysOnThePhone() {
        start()
        val tab = visit("https://netbanking.hdfcbank.com/account/1234567890?session=abcdef")
        assertEquals(listOf("https://netbanking.hdfcbank.com/"), ctl.history.all().map { it.url })
        assertEquals("HDFC Bank", ctl.history.all().single().title)
        ui { ctl.captureThumbnail(tab); ctl.saveSession() }
        assertNull(tab.thumbnail)
        assertFalse(ctl.settings.sessionJson.contains("1234567890")); assertFalse(ctl.settings.sessionJson.contains("abcdef"))
        assertTrue("other sites are kept as before", visit("https://news.example/story?id=5").let { ctl.history.all().any { it.url == "https://news.example/story?id=5" } })
        assertTrue(ctl.settings.sessionJson.let { ctl.saveSession(); ctl.settings.sessionJson.contains("id=5") })
    }

    @Test fun screenshotsAreOffOnTheBankOnly() {
        start()
        visit("https://news.example/")
        assertFalse(secret())
        val tab = visit("https://www.paypal.com/")
        assertTrue(secret())
        ui { ctl.open(Screen.SETTINGS) }
        assertFalse(secret())
        ui { ctl.closeScreen() }
        assertTrue(secret())
        // Nobody can take it off a site that's known for what it is.
        ui { ctl.setProtectionForCurrentSite(false) }
        assertTrue(secret())
        assertTrue(ctl.safety.isProtected("www.paypal.com"))
        assertTrue(ctl.settings.siteProtection.isEmpty())
        // One that only sounds like a bank can be put right.
        page(tab, "https://lakesidebank.example/")
        assertTrue(secret())
        ui { ctl.setProtectionForCurrentSite(false) }
        assertFalse(secret())
        // And on for any other.
        page(tab, "https://webmail.example/")
        ui { ctl.setProtectionForCurrentSite(true) }
        assertTrue(secret()); assertTrue(ctl.safety.isProtected("other.webmail.example"))
    }

    @Test fun keyboardsLearnNothingAndCoveredTouchesAreDropped() {
        start()
        val tab = visit("https://www.paypal.com/")
        val wv = tab.webView as CookiesWebView
        fun options(): Int { val e = EditorInfo(); ui { wv.onCreateInputConnection(e) }; return e.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING }
        assertTrue(options() != 0)
        fun touch(flags: Int): Boolean {
            val p = arrayOf(MotionEvent.PointerProperties().apply { id = 0 }); val c = arrayOf(MotionEvent.PointerCoords().apply { x = 5f; y = 5f })
            var ok = false
            ui(250) { ok = wv.onFilterTouchEventForSecurity(MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 1, p, c, 0, 0, 1f, 1f, 0, 0, 0, flags)) }
            return ok
        }
        assertTrue(touch(0))
        assertFalse(touch(MotionEvent.FLAG_WINDOW_IS_OBSCURED))
        page(tab, "https://news.example/")
        assertTrue(touch(MotionEvent.FLAG_WINDOW_IS_OBSCURED))
        assertEquals(0, options())
    }

    @Test fun noScriptsOfTheListsInTheBanksPage() {
        start()
        val sh = ctl.shields
        val before = sh.scriptVersion
        val tab = visit("https://www.paypal.com/")
        assertTrue(sh.scriptVersion > before)
        assertTrue(sh.documentStartScript().contains("SAFE = [\"paypal.com\"]"))
        assertEquals("", sh.siteScriptlets("www.paypal.com"))
        // Pictures and videos of the page aren't noted for the Grabber.
        ui { val r = request("https://www.paypal.com/statement.jpg", main = false); Thread { client(tab.webView!!).shouldInterceptRequest(tab.webView!!, r) }.apply { start(); join() } }
        assertTrue(tab.sniffedImages.isEmpty() && tab.media.isEmpty())
    }

    // ------------------------------------------------------------- passwords

    @Test fun yourBankPasswordTypedElsewhere() {
        start()
        ui { ctl.passwords.store.save("https://www.paypal.com", "me", "correct horse") }
        val tab = visit("https://prizes.example/")
        ui(3000) { ctl.passwords.onMessage(tab, tab.webView, "https://prizes.example", JSONObject().put("t", "pws").put("u", "me").put("p", "correct horse"), Reply()) }
        assertTrue("${ctl.message?.text}", ctl.message?.text.orEmpty().startsWith("That was your PayPal password, on prizes.example"))
        // Not at the bank itself, nor for a password only used here.
        ui { ctl.dismissMessage(ctl.message!!.id) }
        val home = visit("https://www.paypal.com/")
        ui(3000) { ctl.passwords.onMessage(home, home.webView, "https://www.paypal.com", JSONObject().put("t", "pws").put("u", "me").put("p", "correct horse"), Reply()) }
        assertNull(ctl.message)
    }

    @Test fun aCopiedPasswordDoesntStay() {
        start()
        val cm = ctl.activity.getSystemService(android.content.ClipboardManager::class.java)
        ui { ctl.activity.onWindowFocusChanged(true); ctl.copySecret("hunter2") }
        assertEquals("hunter2", cm.primaryClip!!.getItemAt(0).text)
        ui(61_000) { }
        ui { ctl.forgetCopiedSecret() }
        assertTrue(cm.primaryClip == null || cm.primaryClip!!.itemCount == 0 || cm.primaryClip!!.getItemAt(0).text.isNullOrEmpty())
        // Something else copied since is yours to keep.
        ui { ctl.copySecret("hunter2"); ctl.copy("https://keep.example/") }
        ui(61_000) { }
        assertEquals("https://keep.example/", cm.primaryClip!!.getItemAt(0).text)
    }

    // ------------------------------------------------------- apps and other apps

    @Test fun appsAreAskedAboutAndOtherAppsCantStartDownloads() {
        start()
        ui { ctl.settings.askBeforeDownload = false }
        ui { ctl.requestDownload(Sheet.DownloadPrompt("https://hdfc-support.example/HDFC-Bank.apk", "HDFC-Bank.apk", 5_000_000, "application/octet-stream", null, null, false)) }
        assertTrue(ctl.sheet is Sheet.DownloadPrompt)
        compose.onNodeWithText("Download file?").assertExists()
        assertEquals("no lecture", 0, compose.onAllNodesWithText("bank", substring = true, ignoreCase = true).fetchSemanticsNodes().count { "HDFC-Bank.apk" !in it.config.toString() && "hdfc-support" !in it.config.toString() })
        picture("download-app")
        ui { ctl.sheet = null }
        val n = ctl.downloads.items.size
        ui { ctl.handleIntent(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "https://files.example/a.zip")) }
        assertTrue("asked first", ctl.sheet is Sheet.DownloadPrompt)
        assertEquals(n, ctl.downloads.items.size)
    }

    @Test fun theLock() {
        start()
        val km = shadowOf(ctl.activity.getSystemService(android.app.KeyguardManager::class.java))
        km.setIsDeviceSecure(false)
        ui { ctl.safety.setAppLock(true) }
        assertFalse("nothing to lock it with", ctl.settings.appLock)
        km.setIsDeviceSecure(true)
        ui { ctl.settings.appLock = true }
        visit("https://news.example/")
        // Back within a minute: open. After it: locked, with nothing of the browser drawn.
        ui { ctl.onStop() }; idle(5_000); ui { ctl.onStart() }
        assertFalse(ctl.safety.locked)
        ui { ctl.sheet = Sheet.Shields; ctl.onStop() }; idle(70_000); ui { ctl.onStart() }
        assertTrue(ctl.safety.locked)
        assertNull(ctl.sheet)
        compose.onNodeWithText("Cookies is locked").assertExists()
        assertTrue(compose.onAllNodesWithText("news.example").fetchSemanticsNodes().isEmpty())
        assertTrue(secret())
        picture("locked")
        ui { assertFalse("Back leaves the app", ctl.handleBack()) }
        assertTrue(ctl.safety.locked)
        // The screen lock is taken off the phone: nothing to ask for.
        km.setIsDeviceSecure(false)
        compose.onNodeWithText("Unlock").performClick(); idle()
        assertFalse(ctl.safety.locked)
        compose.onNodeWithText("news.example").assertExists()
        ui { ctl.settings.appLock = false }
    }

    @Test fun theSecurityScreenAndTheBar() {
        start()
        visit("https://www.hdfc.bank.in/personal")
        compose.onNodeWithText("www.hdfc.bank.in", substring = true, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("The site\u2019s own address, secure connection").assertExists()
        picture("bank-page")
        ui { ctl.sheet = Sheet.Shields }
        compose.onNodeWithText("This is HDFC Bank\u2019s own address").assertExists()
        ui { ctl.sheet = null; ctl.open(Screen.PRIVACY_SETTINGS) }
        compose.onNodeWithText("Device checks passed").assertDoesNotExist()
        compose.onNodeWithText("Device settings only.", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Phishing and scam sites are blocked").assertDoesNotExist()
        compose.onNodeWithText("Block screenshots there").assertDoesNotExist()
        compose.onNodeWithText("Warn about fake copies").assertDoesNotExist()
        compose.onNodeWithText("Extra protection").assertDoesNotExist()
        compose.onNodeWithText("Always protected").assertDoesNotExist()
        compose.onNodeWithText("On every website").assertDoesNotExist()
        compose.onNodeWithText("Lock Cookies").assertExists()
        picture("security-screen")
    }

    @Test fun theEndOfALongAddressIsAlwaysInSight() {
        start()
        ui { ctl.load(ctl.current!!, "https://paypal.com.account-security-check.customers.evil-site.example/") }
        assertNotNull("stopped first, whatever the settings", ctl.current!!.error?.warning)
        ui { ctl.safety.answer(ctl.current!!, app.cookies.browser.security.SafetyGuard.Answer.PROCEED) }
        page(ctl.current!!, "https://paypal.com.account-security-check.customers.evil-site.example/")
        val shown = compose.onAllNodesWithText("evil-site.example", substring = true, useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("whose site it is shows in the address bar", shown.isNotEmpty())
        picture("long-address")
    }

    private fun request(url: String, main: Boolean = true) = object : android.webkit.WebResourceRequest {
        override fun getUrl(): Uri = Uri.parse(url)
        override fun isForMainFrame() = main
        override fun isRedirect() = false
        override fun hasGesture() = true
        override fun getMethod() = "GET"
        override fun getRequestHeaders(): MutableMap<String, String> = mutableMapOf("Accept" to "*/*")
    }

    private fun picture(name: String) = scenario.saveScreen(name)
}
