package app.cookies.browser.ui

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Looper
import android.webkit.CookieManager
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.browser.SearchEngine
import org.junit.After
import org.junit.Assert.assertEquals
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

/** Reddit turning a visit away, through the real app; and the name and picture Cookies has in Recents. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RedditFlowTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>

    private fun idle() {
        compose.mainClock.autoAdvance = false
        repeat(4) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250)); compose.mainClock.advanceTimeBy(250) }
    }

    private fun start(): BrowserController {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        scenario = ActivityScenario.launch(MainActivity::class.java)
        idle()
        var c: BrowserController? = null
        scenario.onActivity { a -> c = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        return c!!
    }

    private fun ui(block: () -> Unit) { scenario.onActivity { block() }; idle() }
    @After fun close() { runCatching { scenario.close() } }

    @Test fun aRefusedSearchIsTriedOnceMoreThenOffersAnotherWay() {
        val ctl = start()
        val jar = CookieManager.getInstance()
        ui { ctl.load(ctl.current!!, "https://www.reddit.com/search/?q=best+phone") }
        val tab = ctl.current!!
        val wv = tab.webView!!
        val search = "https://www.reddit.com/search/?q=best+phone"
        assertEquals(search, shadowOf(wv).lastLoadedUrl)
        jar.setCookie("https://www.reddit.com/", "loid=flagged")
        jar.setCookie("https://news.example/", "keep=1")
        // Refused on the address Reddit's check left behind: once more from the start, without its cookies.
        ui { tab.url = "$search&solution=1&js_challenge=1&token=t"; ctl.onRedditRefused(tab) }
        assertEquals(search.replace("+", "%20"), shadowOf(wv).lastLoadedUrl!!.replace("+", "%20"))
        // (Robolectric's cookie jar never deletes one: what's set for that is checked here.)
        val gone = app.cookies.browser.browser.WebViewFactory.expired("loid=flagged; edgebucket=x=y", "www.reddit.com")
        assertEquals(6, gone.size)
        assertTrue(gone.all { "=; Max-Age=0;" in it })
        assertEquals(setOf("loid", "edgebucket"), gone.map { it.substringBefore('=') }.toSet())
        assertTrue(gone.any { it.startsWith("loid=") && it.endsWith("; Domain=reddit.com") })
        assertEquals("other sites keep theirs", "keep=1", jar.getCookie("https://news.example/"))
        assertNull(tab.error)
        // Refused again: no more reloading, a way to the same posts instead.
        ui { ctl.onRedditRefused(tab) }
        assertNotNull(tab.error)
        compose.onNodeWithText("Reddit blocked this search").assertExists()
        compose.onNodeWithText("Try again").assertExists()
        picture("reddit-refused")
        compose.onNodeWithText("Search with Brave Search").performClick()
        idle()
        assertEquals(SearchEngine.BRAVE.searchUrl("best phone site:reddit.com"), shadowOf(wv).lastLoadedUrl)
        assertNull(tab.error)
    }

    /** Reddit was a search engine until 1.16.4: whoever had picked it searches with the engine Cookies starts with, and the picker works. */
    @Test fun whoeverSearchedWithRedditGetsTheUsualEngine() {
        val prefs = app.cookies.browser.CookiesApp.instance.settings.let { s ->
            s.javaClass.getDeclaredField("prefs").apply { isAccessible = true }.get(s) as android.content.SharedPreferences
        }
        prefs.edit().putString("search_engine", "REDDIT").commit()
        val again = app.cookies.browser.data.Settings(app.cookies.browser.CookiesApp.instance)
        assertEquals(SearchEngine.BRAVE, again.searchEngine)
        assertTrue(SearchEngine.entries.none { it.label == "Reddit" })
    }

    @Test fun signedInVisitsKeepTheirCookiesAndPagesOnlySayWhy() {
        val ctl = start()
        val jar = CookieManager.getInstance()
        ui { ctl.load(ctl.current!!, "https://www.reddit.com/r/Android/") }
        val tab = ctl.current!!
        jar.setCookie("https://www.reddit.com/", "reddit_session=me")
        ui { ctl.onRedditRefused(tab) }
        assertTrue("reddit_session" in jar.getCookie("https://www.reddit.com/").orEmpty())
        assertNull("Reddit's own page stays, with its ticket button", tab.error)
        assertTrue(ctl.message!!.text.startsWith("Reddit blocked this visit."))
    }

    @Test fun recentsShowsTheNameAndTheCookie() {
        start()
        scenario.onActivity { a ->
            val d = android.app.Activity::class.java.getDeclaredField("mTaskDescription").apply { isAccessible = true }.get(a) as android.app.ActivityManager.TaskDescription
            assertEquals("Cookies", d.label)
            @Suppress("DEPRECATION") val icon: Bitmap = d.icon
            assertTrue(icon.width >= 96)
            val corner = icon.getPixel(0, 0)
            assertEquals("the icon fills its square", 255, Color.alpha(corner))
            // The white cookie, off its centre chip, on the blue sky.
            val across = (0 until icon.width).map { icon.getPixel(it, icon.height * 7 / 10) }
            val cookie = across.maxOf { minOf(Color.red(it), Color.green(it), Color.blue(it)) }
            assertTrue("the cookie ($cookie)", cookie > 225)
            val sky = across[1].let { Color.blue(it) - Color.red(it) }
            assertTrue("the sky ($sky)", sky > 50)
            java.io.File("build/pictures").mkdirs()
            java.io.FileOutputStream("build/pictures/recents-icon.png").use { icon.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun historyIsClearedWithABin() {
        val ctl = start()
        ui { ctl.history.record("https://a.example/", "A page"); ctl.open(app.cookies.browser.Screen.HISTORY) }
        compose.onNodeWithContentDescription("Clear browsing data").assertExists()
        picture("history")
    }

    /** What it looks like, for a person to look at: build/pictures/<name>.png. */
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
                val bmp = Bitmap.createBitmap(p.rowStride / p.pixelStride, v.height, Bitmap.Config.ARGB_8888)
                bmp.copyPixelsFromBuffer(p.buffer)
                java.io.File("build/pictures").mkdirs()
                java.io.FileOutputStream("build/pictures/$name.png").use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            r.destroy(); reader.close()
        }
}
