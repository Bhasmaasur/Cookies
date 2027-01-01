package app.cookies.browser.ui

import android.os.Looper
import android.webkit.WebView
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.webkit.JavaScriptReplyProxy
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.Sheet
import app.cookies.browser.accounts.AccountProvider
import app.cookies.browser.browser.BrowserTab
import app.cookies.browser.browser.CookiesWebViewClient
import org.json.JSONObject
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

/**
 * Accounts through the real app: the home page's button, adding an account (its own sign-in page
 * opens, and the sign-in is noticed), signing in to a service elsewhere (offered once), and your
 * addresses offered in other sites' sign-in forms.
 */
@RunWith(RobolectricTestRunner::class)
// Robolectric's real graphics: without them, taps inside a sheet's window don't land (as in PasswordFlowTest).
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class AccountFlowTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    private class Reply : JavaScriptReplyProxy() {
        val sent = ArrayList<String>()
        override fun postMessage(message: String) { sent += message }
        override fun postMessage(message: ByteArray) {}
        override fun executeJavaScript(script: String, callback: androidx.webkit.WebViewOutcomeReceiver<String, androidx.webkit.JavaScriptExecutionException>?) {}
    }

    private lateinit var s: ActivityScenario<MainActivity>
    private lateinit var ctl: BrowserController
    /** What the page check answers: the page still asks for a password. */
    private var asking = false

    private fun idle(ms: Long = 1000) {
        compose.mainClock.autoAdvance = false
        var left = ms
        while (left > 0) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250)); compose.mainClock.advanceTimeBy(250); left -= 250 }
        compose.waitForIdle()
    }

    private fun start() {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        s = ActivityScenario.launch(MainActivity::class.java)
        idle()
        s.onActivity { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        ctl.accounts.stillAsking = { _, then -> then(asking) }
        // Each test starts with no accounts.
        ctl.accounts.store.items.toList().forEach { ctl.accounts.store.remove(it.id) }
    }

    private fun client(wv: WebView) = shadowOf(wv).webViewClient as CookiesWebViewClient

    /** The tab's page finishes loading [url]. */
    private fun page(tab: BrowserTab, url: String) = s.onActivity {
        val wv = tab.webView!!
        client(wv).onPageStarted(wv, url, null)
        client(wv).onPageFinished(wv, url)
    }

    /** The page script reports something typed or focused in a form (as from [origin]). */
    private fun say(tab: BrowserTab, origin: String, obj: JSONObject, reply: Reply = Reply()) =
        s.onActivity { ctl.passwords.onMessage(tab, tab.webView, origin, obj, reply) }

    @Test fun aSignedInGoogleAccountShowsItsPhoto() {
        start()
        val photo = "https://lh3.googleusercontent.com/a/ACg8oc_x=s96-c"
        var asked = 0; val loaded = java.util.Collections.synchronizedList(ArrayList<String>())
        s.onActivity {
            ctl.accounts.askGoogle = { then -> asked++; then("""["gaia.l.a.r",[["gaia.l.a",1,"Asha Rao","Asha.Rao@gmail.com","$photo"],["gaia.l.a",1,"B","b@gmail.com",""]]]""") }
            ctl.accounts.load = { _, src -> loaded += src; android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888) }
            ctl.accounts.store.add(AccountProvider.GOOGLE, "asharao@gmail.com", signedIn = true)
            ctl.accounts.store.add(AccountProvider.GOOGLE, "b@gmail.com", signedIn = true)
            ctl.accounts.store.add(AccountProvider.GOOGLE, "notsignedin@gmail.com")
            ctl.accounts.findPictures()
        }
        // The picture is written beside the main thread.
        repeat(40) { if (ctl.accounts.store.items.first().photo == null) { Thread.sleep(50); idle(250) } }
        val (a, b, c) = ctl.accounts.store.items
        assertEquals(listOf(photo), loaded.toList())
        assertNotNull("its photo is there", a.photo); assertNotNull(ctl.accounts.photoOf(a))
        assertNull("this one has none", b.photo); assertNull(c.photo)
        s.onActivity { ctl.accounts.findPictures() }
        assertEquals("and that's that for today", 1, asked)
        // Initials by choice stay initials, whatever Google has.
        s.onActivity { ctl.accounts.removePhoto(a.id); ctl.accounts.findPictures() }
        idle()
        assertNull(ctl.accounts.store.get(a.id)!!.photo); assertEquals(1, asked)
    }

    @Test fun theHomePageHasTheAccountButton() {
        start()
        compose.onNodeWithContentDescription("Accounts").assertExists().performClick()
        idle(1000)
        assertEquals(Sheet.Accounts, ctl.sheet)
        compose.onNodeWithText("Add your accounts").assertExists()
        for (p in AccountProvider.entries) compose.onNodeWithText(if (p == AccountProvider.OTHER) "Other" else p.label).assertExists()
        // Nothing to suggest yet, so nothing to switch off.
        compose.onNodeWithText("Suggest my email").assertDoesNotExist()
        s.close()
    }

    @Test fun theSheetWithAccounts() {
        start()
        s.onActivity {
            ctl.accounts.store.add(AccountProvider.GOOGLE, "sam@gmail.com", "Sam Lee")
            ctl.sheet = Sheet.Accounts
        }
        idle(1000)
        for (t in listOf("Sam Lee", "sam@gmail.com", "Sign in", "Inbox", "Manage", "Suggest my email")) compose.onNodeWithText(t).assertExists()
        val was = ctl.settings.offerAccountEmails
        compose.onNodeWithText("Suggest my email").performClick()
        idle()
        assertEquals(!was, ctl.settings.offerAccountEmails)
        ctl.settings.offerAccountEmails = was
        // The plus: the services, any other address with its form, and the way back.
        compose.onNodeWithContentDescription("Add an account").performClick()
        idle(1000)
        assertEquals(Sheet.AddAccount(), ctl.sheet)
        compose.onNodeWithText("Other").performClick()
        idle(1000)
        compose.onNodeWithText("Add").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Email").performTextInput("sam@work.example")
        idle()
        compose.onNodeWithText("Add").assertIsEnabled()
        compose.onNodeWithContentDescription("Back").performClick()
        idle(1000)
        compose.onNodeWithText("Proton").assertExists()
        compose.onNodeWithContentDescription("Back").performClick()
        idle(1000)
        assertEquals(Sheet.Accounts, ctl.sheet)
        s.close()
    }

    @Test fun pickingAServiceInTheSheet() {
        start()
        s.onActivity { ctl.sheet = Sheet.Accounts }
        idle()
        compose.onNodeWithText("Proton").performClick()
        idle()
        assertEquals(Sheet.AddAccount(AccountProvider.PROTON), ctl.sheet)
        compose.onNodeWithText("Sign in to Proton").assertExists()
        // Typing an address from another service moves the choice there.
        compose.onAllNodes(androidx.compose.ui.test.hasSetTextAction())[0].performTextInput("sam@gmail.com")
        idle()
        compose.onNodeWithText("Sign in to Google").assertExists().performClick()
        idle()
        assertEquals("the sign-in page opened", AccountProvider.GOOGLE.signInUrl, shadowOf(ctl.window!!.webView!!).lastLoadedUrl)
        assertEquals("sam@gmail.com", ctl.accounts.store.items.single().email)
        s.close()
    }

    @Test fun addingAnAccountOpensItsSignInAndNoticesWhenDone() {
        start()
        val before = ctl.tabs.size
        s.onActivity { ctl.accounts.add(AccountProvider.GOOGLE, "Sam@Gmail.com", "Sam Lee") }
        idle()
        assertEquals("over the page, not in a tab", before, ctl.tabs.size)
        val tab = ctl.window!!
        assertEquals(AccountProvider.GOOGLE.signInUrl, shadowOf(tab.webView!!).lastLoadedUrl)
        assertNull("no sheet left over the sign-in page", ctl.sheet)
        val a = ctl.accounts.store.find(AccountProvider.GOOGLE, "sam@gmail.com")!!
        assertFalse(a.signedIn)
        // Google's sign-in steps, then a wrong password: still on a page asking for one.
        page(tab, "https://accounts.google.com/v3/signin/identifier?continue=x")
        page(tab, "https://accounts.google.com/v3/signin/challenge/pwd")
        asking = true
        page(tab, "https://myaccount.google.com/?pli=1")
        assertFalse("not while it still asks for a password", ctl.accounts.store.get(a.id)!!.signedIn)
        // The right password: Google's account page.
        page(tab, "https://accounts.google.com/v3/signin/challenge/pwd")
        asking = false
        page(tab, "https://myaccount.google.com/?pli=1")
        assertTrue(ctl.accounts.store.get(a.id)!!.signedIn)
        assertEquals("Signed in to Google as sam@gmail.com", ctl.message?.text)
        idle(1500)
        assertNull("done with: it closed", ctl.window)
        // The home page's button now shows the account.
        s.onActivity { ctl.openNewTab() }
        idle(800)
        compose.onNodeWithContentDescription("Accounts").assertExists()
        s.close()
    }

    @Test fun anAddressLeftOutIsTakenFromTheSignIn() {
        start()
        // From Settings: the window opens over it, and Settings is there when it's done.
        s.onActivity { ctl.open(app.cookies.browser.Screen.SETTINGS); ctl.accounts.add(AccountProvider.PROTON, "") }
        idle()
        val tab = ctl.window!!
        page(tab, "https://account.proton.me/login")
        say(tab, "https://account.proton.me", JSONObject().put("t", "pwu").put("u", "eric.norbert"))
        page(tab, "https://mail.proton.me/u/0/inbox")
        val a = ctl.accounts.store.items.single()
        assertEquals("eric.norbert@proton.me", a.email)
        assertTrue(a.signedIn)
        idle(1500)
        assertNull(ctl.window)
        assertEquals(app.cookies.browser.Screen.SETTINGS, ctl.topScreen)
        s.close()
    }

    @Test fun signingInElsewhereOffersToAddTheAccountOnce() {
        start()
        // "Sign in with Google" on a shop: Google's page in a pop-up tab, then back to the shop.
        s.onActivity { ctl.openNewTab() }
        idle()
        val tab = ctl.current!!
        s.onActivity { ctl.load(tab, "https://accounts.google.com/signin/oauth/identifier?client_id=1") }
        page(tab, "https://accounts.google.com/signin/oauth/identifier?client_id=1")
        say(tab, "https://accounts.google.com", JSONObject().put("t", "pwu").put("u", "alex@gmail.com"))
        page(tab, "https://shop.example/auth/callback?code=1")
        idle(1500)
        val m = ctl.message
        assertEquals("Add alex@gmail.com to your accounts in Cookies?", m?.text)
        s.onActivity { m!!.action!!.invoke() }
        val a = ctl.accounts.store.find(AccountProvider.GOOGLE, "alex@gmail.com")
        assertNotNull(a)
        assertTrue(a!!.signedIn)
        // Next time it's already there: no question.
        s.onActivity { ctl.showMessage("-") }
        page(tab, "https://accounts.google.com/signin/oauth/identifier?client_id=2")
        say(tab, "https://accounts.google.com", JSONObject().put("t", "pwu").put("u", "alex@gmail.com"))
        page(tab, "https://other.example/cb")
        idle(1500)
        assertEquals("-", ctl.message?.text)
        s.close()
    }

    @Test fun leavingASignInPageIsNotSigningIn() {
        start()
        s.onActivity { ctl.openNewTab() }
        idle()
        val tab = ctl.current!!
        s.onActivity { ctl.load(tab, "https://accounts.google.com/ServiceLogin") }
        page(tab, "https://accounts.google.com/ServiceLogin")
        s.onActivity { ctl.submit("https://www.google.com/search?q=weather") }
        s.onActivity { ctl.showMessage("-") }
        page(tab, "https://www.google.com/search?q=weather")
        assertEquals("-", ctl.message?.text)
        assertTrue(ctl.accounts.store.items.isEmpty())
        s.close()
    }

    @Test fun yourAddressesAreOfferedInSignInForms() {
        start()
        s.onActivity {
            ctl.accounts.store.add(AccountProvider.GOOGLE, "sam@gmail.com")
            ctl.accounts.store.add(AccountProvider.OTHER, "sam@company.example")
            ctl.openNewTab()
        }
        idle()
        val tab = ctl.current!!
        s.onActivity { ctl.load(tab, "https://shop.example/login") }
        // Only for who asked for it.
        say(tab, "https://shop.example", JSONObject().put("t", "pwf").put("k", "user").put("m", 0))
        assertNull(ctl.passwords.offer)
        ctl.settings.offerAccountEmails = true
        val reply = Reply()
        say(tab, "https://shop.example", JSONObject().put("t", "pwf").put("k", "user").put("m", 0), reply)
        val offer = ctl.passwords.offer
        assertNotNull("the bar shows with no saved password for the site", offer)
        assertEquals(listOf("sam@gmail.com", "sam@company.example"), offer!!.accounts.map { it.email })
        s.onActivity { ctl.passwords.fillEmail("sam@gmail.com") }
        val sent = JSONObject(reply.sent.last().removePrefix("pwfill:"))
        assertEquals("sam@gmail.com", sent.getString("u"))
        assertEquals("only the address", "", sent.getString("p"))
        // Not for a password box, not when turned off, not with Tor.
        say(tab, "https://shop.example", JSONObject().put("t", "pwf").put("k", "pass").put("m", 0))
        assertNull(ctl.passwords.offer)
        ctl.settings.offerAccountEmails = false
        say(tab, "https://shop.example", JSONObject().put("t", "pwf").put("k", "user").put("m", 0))
        assertNull(ctl.passwords.offer)
        ctl.settings.offerAccountEmails = true
        s.close()
    }

    @Test fun clearingSiteDataSignsEveryAccountOut() {
        start()
        s.onActivity { ctl.accounts.store.add(AccountProvider.MICROSOFT, "sam@outlook.com", signedIn = true) }
        s.onActivity { ctl.clearBrowsingData(includeHistory = false) }
        assertFalse(ctl.accounts.store.items.single().signedIn)
        s.close()
    }
}
