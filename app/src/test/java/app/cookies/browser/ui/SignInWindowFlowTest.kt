package app.cookies.browser.ui

import android.graphics.Insets
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsAnimation
import android.webkit.WebView
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.core.app.ActivityScenario
import androidx.webkit.JavaScriptReplyProxy
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.Screen
import app.cookies.browser.Sheet
import app.cookies.browser.browser.BrowserTab
import app.cookies.browser.browser.CookiesWebViewClient
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** "Continue with Google" on claude.ai and the like: a window over the page, and a page that holds still. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SignInWindowFlowTest {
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

    private fun idle(ms: Long = 1000, step: Long = 250) {
        compose.mainClock.autoAdvance = false
        var left = ms
        while (left > 0) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(step)); compose.mainClock.advanceTimeBy(step); left -= step }
    }

    private fun ui(ms: Long = 1000, block: () -> Unit) { scenario.onActivity { block() }; idle(ms) }

    private fun start(url: String = "https://claude.ai/login"): BrowserTab {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        scenario = ActivityScenario.launch(MainActivity::class.java)
        idle()
        scenario.onActivity { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        ctl.accounts.stillAsking = { _, then -> then(false) }
        ctl.accounts.store.items.toList().forEach { ctl.accounts.store.remove(it.id) }
        ui { ctl.load(ctl.current!!, url) }
        val tab = ctl.current!!
        page(tab, url)
        return tab
    }

    @After fun close() { runCatching { scenario.close() } }

    private fun client(wv: WebView) = shadowOf(wv).webViewClient as CookiesWebViewClient

    private fun page(tab: BrowserTab, url: String, ms: Long = 1000) = ui(ms) {
        val wv = tab.webView!!
        client(wv).onPageStarted(wv, url, null)
        tab.webView?.let { client(it).onPageCommitVisible(it, url); client(it).onPageFinished(it, url) }
    }

    /** The page calls window.open(): [dialog] with a size of its own. Returns the new window. */
    private fun open(from: BrowserTab, url: String, dialog: Boolean = true): WebView {
        var got: WebView? = null
        scenario.onActivity {
            val wv = from.webView!!
            val msg = Message.obtain(Handler(Looper.getMainLooper()))
            msg.obj = wv.WebViewTransport()
            assertTrue(shadowOf(wv).webChromeClient!!.onCreateWindow(wv, dialog, true, msg))
            got = (msg.obj as WebView.WebViewTransport).webView
            val w = got!!
            client(w).onPageStarted(w, url, null)
        }
        idle()
        return got!!
    }

    private fun closedByPage(wv: WebView) = ui { shadowOf(wv).webChromeClient!!.onCloseWindow(wv) }

    private val google = "https://accounts.google.com/v3/signin/identifier?client_id=1&redirect_uri=storagerelay"

    @Test fun signingInWithGoogleOpensOverThePage() {
        val tab = start()
        val before = ctl.tabs.size
        scenario.onActivity { it.findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0).dispatchApplyWindowInsets(insets(0)) }
        val wv = open(tab, google)
        // Nothing about the tabs changed: same tab, no new one, no group and no bar for it.
        assertSame(tab, ctl.current)
        assertEquals(before, ctl.tabs.size)
        assertTrue(ctl.groups.isEmpty())
        assertFalse(ctl.groupBarShowing)
        assertFalse("the page that asked keeps running", shadowOf(tab.webView!!).wasOnPauseCalled())
        val w = ctl.window!!
        assertSame(wv, w.webView)
        assertSame(w, ctl.front)
        // Whose page it is, and who opened it.
        compose.onNodeWithText("accounts.google.com").assertExists()
        compose.onNodeWithText("Opened by claude.ai").assertExists()
        // Covered until it has drawn something; then the page.
        compose.onNodeWithContentDescription("Loading").assertExists()
        picture("signin-window-opening")
        page(w, google)
        compose.onNodeWithContentDescription("Loading").assertDoesNotExist()
        assertNotNull("on screen", wv.parent)
        picture("signin-window")
        // Signed in: the window closes itself, and the page is there as it was.
        closedByPage(wv)
        assertNull(ctl.window)
        assertSame(tab, ctl.current)
        assertEquals(before, ctl.tabs.size)
        assertFalse(shadowOf(tab.webView!!).wasOnPauseCalled())
        assertTrue("let go of", shadowOf(wv).wasDestroyCalled())
        compose.onNodeWithText("Opened by claude.ai").assertDoesNotExist()
        picture("signin-window-closed")
    }

    @Test fun leavingIt() {
        val tab = start()
        var wv = open(tab, google)
        compose.onNodeWithContentDescription("Close this window").performClick(); idle()
        assertNull(ctl.window); assertSame(tab, ctl.current); assertTrue(shadowOf(wv).wasDestroyCalled())
        // Back: first to the window's own last step, then out of it, never out of the page behind.
        wv = open(tab, google)
        scenario.onActivity { shadowOf(wv).pushEntryToHistory("https://accounts.google.com/a"); shadowOf(wv).pushEntryToHistory("https://accounts.google.com/b") }
        ui { assertTrue(ctl.handleBack()) }
        assertNotNull("one step back", ctl.window)
        repeat(4) { if (ctl.window != null) ui { ctl.handleBack() } }
        assertNull(ctl.window); assertSame(tab, ctl.current); assertFalse(tab.showingHome)
        // Pulled down by its top.
        open(tab, google)
        compose.onNodeWithText("accounts.google.com").performTouchInput { swipeDown(startY = centerY, endY = centerY + 900f, durationMillis = 250) }
        idle()
        assertNull("pulled away", ctl.window)
        // Its tab closed: it goes with it.
        wv = open(tab, google)
        ui { ctl.closeTab(tab) }
        assertTrue(ctl.windows.isEmpty()); assertTrue(shadowOf(wv).wasDestroyCalled())
    }

    @Test fun itCanBecomeATab() {
        val tab = start()
        val wv = open(tab, google)
        page(ctl.window!!, google)
        compose.onNodeWithContentDescription("Open as a tab").performClick(); idle()
        assertNull(ctl.window)
        assertSame(wv, ctl.current!!.webView)
        assertEquals(ctl.tabs.indexOf(tab) + 1, ctl.tabs.indexOf(ctl.current))
        assertNotNull("its page moved with it", wv.parent)
        assertFalse(shadowOf(wv).wasDestroyCalled())
        ui { ctl.closeTab(ctl.current!!) }
        assertSame("back to the page that opened it", tab, ctl.current)
    }

    @Test fun whichWindowsAreTabs() {
        val tab = start()
        // A sign-in opened without a size: a window all the same.
        val w = open(tab, google, dialog = false)
        assertSame(w, ctl.window?.webView)
        // Its own windows ("Learn more") go in front of it, or to a tab when they're pages.
        val second = open(ctl.window!!, "https://accounts.google.com/help/small")
        assertSame(second, ctl.window!!.webView)
        ui { ctl.closeTab(ctl.window!!) }
        assertSame(w, ctl.window!!.webView)
        ui { ctl.closeTab(ctl.window!!) }
        // A page of the site's own opens as a tab, in a group with it, as before.
        val page = open(tab, "https://claude.ai/share/1", dialog = false)
        assertNull(ctl.window)
        assertSame(page, ctl.current!!.webView)
        assertEquals(tab.groupId, ctl.current!!.groupId)
        assertNotNull(tab.groupId)
        // An ad's window is still stopped, whatever its size.
        ui { ctl.selectTab(tab) }
        val n = ctl.tabs.size
        open(tab, "https://ads.example.net/win")
        assertNull(ctl.window); assertEquals(n, ctl.tabs.size)
    }

    @Test fun anotherTabHidesItAndComingBackShowsIt() {
        val tab = start()
        val wv = open(tab, google)
        ui { ctl.newTab("https://mail.example/") }
        assertNull(ctl.window)
        assertTrue(shadowOf(wv).wasOnPauseCalled())
        assertFalse(shadowOf(wv).wasDestroyCalled())
        ui { ctl.selectTab(tab) }
        assertSame(wv, ctl.window!!.webView)
        assertNotNull(wv.parent)
        // The password manager, opened from it, is in front; closing that returns to it.
        ui { ctl.open(Screen.PASSWORDS) }
        assertNull(ctl.window)
        ui { ctl.handleBack() }
        assertSame(wv, ctl.window!!.webView)
    }

    @Test fun yourAddressIsOfferedInItAndTheQuestionsWait() {
        val tab = start()
        ui { ctl.accounts.store.add(app.cookies.browser.accounts.AccountProvider.GOOGLE, "sam@gmail.com"); ctl.settings.offerAccountEmails = true }
        val wv = open(tab, google)
        val w = ctl.window!!
        page(w, google)
        val reply = Reply()
        fun say(o: JSONObject) = scenario.onActivity { ctl.passwords.onMessage(w, wv, "https://accounts.google.com", o, reply) }
        say(JSONObject().put("t", "pwf").put("k", "user").put("m", 0))
        scenario.onActivity { ctl.passwords.fillEmail("sam@gmail.com") }
        assertEquals("sam@gmail.com", JSONObject(reply.sent.last().removePrefix("pwfill:")).getString("u"))
        // Another address and its password are typed, and it closes itself: signed in.
        say(JSONObject().put("t", "pwu").put("u", "alex@gmail.com"))
        say(JSONObject().put("t", "pws").put("u", "alex@gmail.com").put("p", "correct horse"))
        ui(0) { tab.loading = true }
        closedByPage(wv)
        assertNull("not while claude.ai is still signing you in", ctl.sheet)
        assertNull(ctl.message)
        ui(2000) { tab.loading = false }
        assertTrue("then the password", ctl.sheet is Sheet.SavePassword)
        assertNull("and only that", ctl.message)
        ui(2000) { ctl.sheet = null }
        assertEquals("Add alex@gmail.com to your accounts in Cookies?", ctl.message?.text)
    }

    @Test fun closingItHalfWayIsNotSigningIn() {
        val tab = start()
        val wv = open(tab, google)
        val w = ctl.window!!
        page(w, google)
        scenario.onActivity {
            ctl.passwords.onMessage(w, wv, "https://accounts.google.com", JSONObject().put("t", "pwu").put("u", "alex@gmail.com"), Reply())
        }
        compose.onNodeWithContentDescription("Close this window").performClick(); idle(3000)
        assertNull(ctl.message)
        assertNull(ctl.sheet)
    }

    @Test fun signInStepsStayOutOfHistory() {
        val tab = start()
        ui { ctl.history.clear() }
        page(tab, "https://auth.openai.com/log-in/password")
        page(tab, "https://chatgpt.com/api/auth/callback/openai?client_id=1&response_type=code")
        page(tab, "https://chatgpt.com/")
        assertEquals(listOf("https://chatgpt.com/"), ctl.history.all().map { it.url })
    }

    // ------------------------------------------------------------- holding still

    /** Heights the page was laid out at while [change] plays out, a frame at a time. */
    private fun heights(wv: WebView, frames: Int = 40, change: (Int) -> Unit): List<Int> {
        val seen = ArrayList<Int>()
        // (Robolectric's WebView has no size of its own: the view it fills is the page's size.)
        fun now() = (wv.parent as View).height
        seen += now()
        repeat(frames) { i ->
            scenario.onActivity { change(i) }
            idle(16, 16)
            if (now() != seen.last()) seen += now()
        }
        return seen
    }

    @Test fun thePageIsLaidOutOnceWhenTheAddressBarMoves() {
        val tab = start()
        for (grouped in listOf(false, true)) for (top in listOf(true, false)) for (glass in listOf(true, false)) for (floats in listOf(true, false)) {
            ui { ctl.settings.splitToolbar = false; ctl.settings.toolbarOnTop = top; ctl.settings.liquidGlass = glass; tab.barFloats = floats }
            if (grouped && tab.groupId == null) ui { ctl.groupTabs(listOf(tab, ctl.newTab("https://b.example/", select = false))) }
            if (grouped) assertTrue(ctl.groupBarShowing)
            idle(2000)
            val wv = tab.webView!!
            val hide = heights(wv) { if (it == 0) tab.barHidden = true }
            // A bar that floats over the end of the page takes nothing from it, so there the page isn't laid out again at all.
            val sizes = if (floats && !top) 1 else 2
            assertEquals("hiding (top=$top glass=$glass grouped=$grouped floats=$floats): $hide", sizes, hide.size)
            if (sizes == 2) assertTrue(hide.last() > hide.first())
            val show = heights(wv) { if (it == 0) tab.barHidden = false }
            assertEquals("showing (top=$top glass=$glass grouped=$grouped floats=$floats): $show", sizes, show.size)
            assertEquals(hide.first(), show.last())
        }
    }

    private fun insets(ime: Int) = WindowInsets.Builder()
        .setInsets(WindowInsets.Type.statusBars(), Insets.of(0, 48, 0, 0)).setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, 40))
        .setInsets(WindowInsets.Type.ime(), Insets.of(0, 0, 0, ime)).setVisible(WindowInsets.Type.ime(), ime > 0).build()

    /** The keyboard slides to [to] from [from], as Android reports it. */
    private fun keyboard(root: View, wv: WebView, from: Int, to: Int): List<Int> {
        val anim = WindowInsetsAnimation(WindowInsets.Type.ime(), null, 250)
        val seen = heights(wv) { i ->
            when {
                i == 0 -> {
                    root.dispatchWindowInsetsAnimationPrepare(anim)
                    root.dispatchApplyWindowInsets(insets(to))
                    root.dispatchWindowInsetsAnimationStart(anim, WindowInsetsAnimation.Bounds(Insets.NONE, Insets.of(0, 0, 0, maxOf(from, to))))
                }
                i in 1..16 -> {
                    anim.fraction = i / 16f
                    root.dispatchWindowInsetsAnimationProgress(insets(from + (to - from) * i / 16), listOf(anim))
                }
                i == 17 -> root.dispatchWindowInsetsAnimationEnd(anim)
            }
        }
        return seen
    }

    @Test fun thePageMakesRoomForTheKeyboardInOneStep() {
        val tab = start("https://chatgpt.com/")
        var root: View? = null
        scenario.onActivity { root = it.findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0) }
        for (top in listOf(true, false)) {
            ui { ctl.settings.splitToolbar = false; ctl.settings.toolbarOnTop = top; root!!.dispatchApplyWindowInsets(insets(0)) }
            idle(1500)
            val wv = tab.webView!!
            val up = keyboard(root!!, wv, 0, 600)
            assertEquals("opening (top=$top): $up", 2, up.size)
            assertTrue(up.last() < up.first())
            val down = keyboard(root!!, wv, 600, 0)
            assertEquals("closing (top=$top): $down", 2, down.size)
            assertEquals(up.first(), down.last())
        }
        // Over a window: it makes room, the page behind doesn't move.
        val w = open(tab, google)
        page(ctl.window!!, google)
        val behind = (tab.webView!!.parent as View).height
        val up = keyboard(root!!, w, 0, 600)
        assertEquals("in the window: $up", 2, up.size)
        assertEquals(behind, (tab.webView!!.parent as View).height)
    }

    private fun picture(name: String) = scenario.onActivity { a ->
        val v = a.window.decorView
        val node = android.graphics.RenderNode("p").apply { setPosition(0, 0, v.width, v.height) }
        v.draw(node.beginRecording()); node.endRecording()
        val reader = android.media.ImageReader.newInstance(v.width, v.height, android.graphics.PixelFormat.RGBA_8888, 1,
            android.hardware.HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or android.hardware.HardwareBuffer.USAGE_GPU_COLOR_OUTPUT)
        val r = android.graphics.HardwareRenderer()
        r.setSurface(reader.surface); r.setContentRoot(node)
        r.createRenderRequest().setWaitForPresent(true).syncAndDraw()
        reader.acquireNextImage()?.use { image ->
            val p = image.planes[0]
            val bmp = android.graphics.Bitmap.createBitmap(p.rowStride / p.pixelStride, v.height, android.graphics.Bitmap.Config.ARGB_8888)
            bmp.copyPixelsFromBuffer(p.buffer)
            java.io.File("build/pictures").mkdirs()
            java.io.FileOutputStream("build/pictures/$name.png").use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        r.destroy(); reader.close()
    }
}
