package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.webkit.JavaScriptReplyProxy
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.Screen
import app.cookies.browser.Sheet
import app.cookies.browser.browser.BrowserTab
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
 * The password manager end to end, through the real activity: what pages report, the "Save
 * password?" sheet, filling, updating, "never", pop-up sign-ins, and the Passwords screen.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class PasswordFlowTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    /** For each test here, whichever runs first. */
    @org.junit.Before fun noShaders() { com.kyant.backdrop.runtimeShadersDisabledForTests = true }

    private class Reply : JavaScriptReplyProxy() {
        val sent = ArrayList<String>()
        override fun postMessage(message: String) { sent += message }
        override fun postMessage(message: ByteArray) {}
        override fun executeJavaScript(script: String, callback: androidx.webkit.WebViewOutcomeReceiver<String, androidx.webkit.JavaScriptExecutionException>?) {}
    }

    private fun controllerOf(s: ActivityScenario<MainActivity>): BrowserController {
        var c: BrowserController? = null
        s.onActivity { a -> c = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        return c!!
    }

    private fun idle(seconds: Long = 1) {
        compose.mainClock.autoAdvance = false
        repeat(seconds.toInt().coerceAtLeast(1) * 4) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250))
            compose.mainClock.advanceTimeBy(250)
        }
        compose.waitForIdle()
    }

    /** Saves what's on screen, drawn the way a phone does, for a person to look at (build/password-shots). */
    private fun shot(s: ActivityScenario<MainActivity>, name: String) {
        s.onActivity { a ->
            runCatching {
                val v = a.window.decorView
                val w = v.width.coerceAtLeast(1); val h = v.height.coerceAtLeast(1)
                // Every window: the activity's, then sheets and dialogs on top of it.
                val wmg = Class.forName("android.view.WindowManagerGlobal")
                val global = wmg.getMethod("getInstance").invoke(null)
                @Suppress("UNCHECKED_CAST")
                val roots = (wmg.getDeclaredField("mViews").apply { isAccessible = true }.get(global) as List<android.view.View>)
                    .filter { it.isShown && it.width > 0 }
                val node = android.graphics.RenderNode("shot").apply { setPosition(0, 0, w, h) }
                val canvas = node.beginRecording()
                for (r in roots.ifEmpty { listOf(v) }) {
                    val at = IntArray(2).also { r.getLocationOnScreen(it) }
                    canvas.save(); canvas.translate(at[0].toFloat(), at[1].toFloat()); r.draw(canvas); canvas.restore()
                }
                node.endRecording()
                val reader = android.media.ImageReader.newInstance(w, h, android.graphics.PixelFormat.RGBA_8888, 1,
                    android.hardware.HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or android.hardware.HardwareBuffer.USAGE_GPU_COLOR_OUTPUT)
                val renderer = android.graphics.HardwareRenderer()
                renderer.setSurface(reader.surface); renderer.setContentRoot(node)
                renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
                reader.acquireNextImage()?.use { image ->
                    val plane = image.planes[0]
                    val bmp = android.graphics.Bitmap.createBitmap(plane.rowStride / plane.pixelStride, h, android.graphics.Bitmap.Config.ARGB_8888)
                    bmp.copyPixelsFromBuffer(plane.buffer)
                    java.io.File("build/password-shots").mkdirs()
                    java.io.FileOutputStream("build/password-shots/$name.png").use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                }
                renderer.destroy(); reader.close()
            }.onFailure { println("shot $name failed: $it") }
        }
    }

    private fun msg(c: BrowserController, s: ActivityScenario<MainActivity>, tab: BrowserTab, origin: String, json: String, reply: Reply = Reply()) {
        s.onActivity { c.passwords.onMessage(tab, null, origin, JSONObject(json), reply) }
        idle()
    }

    private fun launchFlat(): ActivityScenario<MainActivity> {
        // Robolectric's renderer can't run the glass shader; the screenshots use the flat look.
        androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSharedPreferences(app.cookies.browser.data.Settings.FILE, 0).edit().putBoolean("liquid_glass_v3", false).commit()
        return ActivityScenario.launch(MainActivity::class.java)
    }

    @Test fun signInSaveFillUpdateAndNever() {
        val s = launchFlat()
        idle()
        val c = controllerOf(s)
        s.onActivity { c.submit("https://example.com/login") }
        idle(2)
        val tab = c.current!!
        val store = c.passwords.store
        assertEquals(0, store.count)

        // Nothing saved and not a sign-up: nothing to offer.
        msg(c, s, tab, "https://example.com", """{"t":"pwf","k":"pass","m":0}""")
        assertNull(c.passwords.offer)

        // A sign-in went through: "Save password?".
        msg(c, s, tab, "https://example.com", """{"t":"pws","u":"ana@example.com","p":"hunter2!","n":0}""")
        assertNull("no prompt before it worked", c.sheet)
        msg(c, s, tab, "https://example.com", """{"t":"pwok"}""")
        val sheet = c.sheet as Sheet.SavePassword
        assertEquals("https://example.com", sheet.origin)
        assertEquals("ana@example.com", sheet.username)
        assertFalse(sheet.update)
        compose.onNodeWithText("Save password?").assertExists()
        idle(1)
        shot(s, "save-sheet")
        compose.onNodeWithText("Save").performClick()
        idle()
        assertNull(c.sheet)
        assertEquals(1, store.count)
        assertEquals("hunter2!", store.find("https://example.com", "ana@example.com")!!.password)

        // Next time: offered above the keyboard, and filled on a tap.
        val reply = Reply()
        msg(c, s, tab, "https://example.com", """{"t":"pwf","k":"user","m":0}""", reply)
        val offer = c.passwords.offer
        assertNotNull(offer)
        assertEquals(listOf("ana@example.com"), offer!!.matches.map { it.login.username })
        s.onActivity { c.passwords.fill(offer.matches[0].login) }
        idle()
        assertEquals(1, reply.sent.size)
        val filled = JSONObject(reply.sent[0].removePrefix("pwfill:"))
        assertEquals("ana@example.com", filled.getString("u"))
        assertEquals("hunter2!", filled.getString("p"))
        assertEquals(1, store.logins.single().timesUsed)
        assertNull(c.passwords.offer)

        // Signing in with the same password again asks nothing.
        msg(c, s, tab, "https://example.com", """{"t":"pws","u":"ana@example.com","p":"hunter2!","n":0}""")
        msg(c, s, tab, "https://example.com", """{"t":"pwok"}""")
        assertNull(c.sheet)

        // A changed password: "Update password?". The change-password form has no username field,
        // so the account is found from the current password.
        msg(c, s, tab, "https://example.com", """{"t":"pws","u":"","p":"Brand-New.Pass7","n":1,"o":"hunter2!"}""")
        msg(c, s, tab, "https://example.com", """{"t":"pwok"}""")
        val update = c.sheet as Sheet.SavePassword
        assertTrue(update.update)
        assertEquals("ana@example.com", update.username)
        compose.onNodeWithText("Update").performClick()
        idle()
        assertEquals(1, store.count)
        assertEquals("Brand-New.Pass7", store.logins.single().password)

        // A wrong password (the form stayed) then giving up: nothing offered.
        msg(c, s, tab, "https://example.com", """{"t":"pws","u":"ben","p":"wrong","n":0}""")
        msg(c, s, tab, "https://example.com", """{"t":"pwstay"}""")
        assertNull(c.sheet)

        // "Never here".
        msg(c, s, tab, "https://forum.example.org", """{"t":"pws","u":"cy","p":"pw-1","n":0}""")
        msg(c, s, tab, "https://forum.example.org", """{"t":"pwok"}""")
        compose.onNodeWithText("Never here").performClick()
        idle()
        assertTrue(store.isNever("https://forum.example.org"))
        msg(c, s, tab, "https://forum.example.org", """{"t":"pws","u":"cy","p":"pw-2","n":0}""")
        msg(c, s, tab, "https://forum.example.org", """{"t":"pwok"}""")
        assertNull(c.sheet)
        assertEquals(1, store.count)

        // A sign-up form gets "Suggest strong password", which fills a generated one.
        val signUp = Reply()
        msg(c, s, tab, "https://shop.example.net", """{"t":"pwf","k":"new","m":20}""", signUp)
        assertEquals("new", c.passwords.offer?.kind)
        s.onActivity { c.passwords.suggestStrong() }
        idle()
        val gen = JSONObject(signUp.sent.single().removePrefix("pwgen:")).getString("p")
        assertEquals(15, gen.length)
        s.onActivity { c.sheet = null }
        idle()
        s.close()
    }

    @Test fun signInPopupThatClosesItselfOffersToSave() {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        val s = ActivityScenario.launch(MainActivity::class.java)
        idle()
        val c = controllerOf(s)
        s.onActivity { c.submit("https://example.com/") }
        idle(2)
        s.onActivity { c.newTab("https://idp.example.org/login") }
        idle(2)
        val popup = c.current!!
        msg(c, s, popup, "https://idp.example.org", """{"t":"pws","u":"dee","p":"idp-pass","n":0}""")
        s.onActivity { c.closeTab(popup) }
        idle()
        val sheet = c.sheet as Sheet.SavePassword
        assertEquals("https://idp.example.org", sheet.origin)
        // …but not when the pop-up was closed on a wrong password.
        s.onActivity { c.sheet = null; c.newTab("https://idp.example.org/login") }
        idle(2)
        val again = c.current!!
        msg(c, s, again, "https://idp.example.org", """{"t":"pws","u":"dee","p":"wrong","n":0}""")
        msg(c, s, again, "https://idp.example.org", """{"t":"pwstay"}""")
        s.onActivity { c.closeTab(again) }
        idle()
        assertNull(c.sheet)
        s.close()
    }

    @Test fun passwordsScreenListsAndOpensSavedPasswords() {
        val s = launchFlat()
        idle()
        val c = controllerOf(s)
        s.onActivity {
            c.passwords.store.save("https://accounts.example.com", "ana@example.com", "hunter2!")
            c.passwords.store.save("https://github.com", "octo", "gh-pass")
            c.openPasswords() // no screen lock on this test phone: opens straight away
        }
        idle(2)
        assertTrue(Screen.PASSWORDS in c.screens)
        compose.onNodeWithText("2 saved").assertExists()
        compose.onNodeWithText("accounts.example.com").assertExists()
        compose.onNodeWithText("octo").performClick()
        idle()
        // The password stays hidden until asked for.
        assertEquals(0, compose.onAllNodesWithText("gh-pass").fetchSemanticsNodes().size)
        compose.onNodeWithText("Done").performClick()
        idle()
        // Leaving the app closes the screen, so it's never left open behind the screen lock.
        s.onActivity { c.onPause() }
        idle()
        assertFalse(Screen.PASSWORDS in c.screens)
        s.close()
    }
}
