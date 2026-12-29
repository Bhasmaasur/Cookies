package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.font.FontWeight
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.browser.SearchEngine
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

/** Searching from the address bar, through the real app: what's listed, in which order, and what taps do. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h880dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AddressSearchTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var ctl: BrowserController

    private fun idle(ms: Int = 1000) {
        compose.mainClock.autoAdvance = false
        repeat(ms / 50) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50)); compose.mainClock.advanceTimeBy(50) }
    }
    private fun ui(block: () -> Unit) { scenario.onActivity { block() }; idle() }
    @After fun close() { runCatching { scenario.close() } }

    private fun start(top: Boolean = true) {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        scenario = ActivityScenario.launch(MainActivity::class.java)
        idle()
        scenario.onActivity { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        ui {
            ctl.settings.searchHistory = true // Off unless asked for (see PrivacyDefaultsTest).
            ctl.settings.searchSuggestions = true // Tests below provide their own suggestion results.
            ctl.settings.searchEngine = SearchEngine.DUCKDUCKGO; ctl.settings.splitToolbar = false; ctl.settings.toolbarOnTop = top
            // Searched for, oldest first, with different engines; and pages that aren't searches.
            for (q in listOf("chess live", "weather mumbai", "Chess Live", "music")) { ctl.history.record(SearchEngine.DUCKDUCKGO.searchUrl(q), "$q at DuckDuckGo"); Thread.sleep(2) }
            ctl.history.record("https://www.google.co.in/search?q=explain+gravity&hl=en", "explain gravity - Google Search"); Thread.sleep(2)
            ctl.history.record("https://github.com/features", "GitHub features"); Thread.sleep(2)
            ctl.history.record("https://news.example/chess", "A chess story")
        }
    }

    /** What the engine "answers" for [q]. */
    @Suppress("UNCHECKED_CAST")
    private fun answer(q: String, vararg words: String) {
        val known = BrowserController::class.java.getDeclaredField("suggested").apply { isAccessible = true }.get(ctl) as MutableMap<String, List<String>>
        known[ctl.settings.searchEngine.suggestUrl(q)!!] = words.toList()
    }

    private fun box() = compose.onNode(hasSetTextAction())
    private fun type(t: String) { box().performTextReplacement(t); idle(400) }
    private fun y(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center.y
    private fun shown(text: String) = compose.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun latestSearchesFirstThenWhatFollowsYourTyping() {
        start()
        ui { ctl.editingAddress = true }
        // Nothing typed: searches, latest first, each once; then sites.
        val order = listOf("explain gravity", "music", "Chess Live", "weather mumbai", "A chess story", "GitHub features").map(::y)
        assertEquals("in this order, under the box", order.sorted(), order)
        assertTrue("the box is on top", box().fetchSemanticsNode().boundsInRoot.center.y < order.first())
        assertFalse("each once", shown("chess live"))
        picture("search-empty")

        answer("explain", "explain movie in hindi", "explain gravity", "explain how a rainbow is formed")
        type("explain")
        assertTrue(y("explain gravity") < y("explain movie in hindi") && y("explain movie in hindi") < y("explain how a rainbow is formed"))
        assertEquals("yours, not twice", 1, compose.onAllNodesWithText("explain gravity", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertFalse("other searches are gone", shown("music"))
        assertFalse("no line that only repeats what you typed", shown("Search with DuckDuckGo"))
        picture("search-typing")

        // The next letters, before the engine has answered: the list stays, no blink.
        type("explain x")
        assertTrue(shown("explain movie in hindi"))
        // Deleting brings back what was there.
        type("explain"); assertTrue(shown("explain how a rainbow is formed"))
        // Emptied: the latest searches again.
        compose.onNodeWithContentDescription("Clear").performClick(); idle(400)
        assertTrue(shown("music") && !shown("explain movie in hindi"))
    }

    @Test fun theArrowFillsTheBoxAndATapSearches() {
        start()
        answer("explain", "explain how github works")
        answer("explain how github works ", "explain how github works in hindi")
        ui { ctl.editingAddress = true }
        type("explain")
        compose.onNodeWithContentDescription("Put \u201cexplain how github works\u201d in the box").performClick(); idle(400)
        assertTrue("still there to go on typing", ctl.editingAddress)
        assertTrue("ready for the next word", shown("explain how github works "))
        compose.onNodeWithText("explain how github works in hindi").performClick(); idle()
        assertFalse(ctl.editingAddress)
        assertEquals(SearchEngine.DUCKDUCKGO.searchUrl("explain how github works in hindi"), shadowOf(ctl.current!!.webView).lastLoadedUrl)
    }

    @Test fun addressesAndSitesYouKnow() {
        start()
        ui { ctl.editingAddress = true }
        answer("git", "github", "gitlab")
        type("git")
        assertTrue("a site named that way comes first", y("GitHub features") < y("github"))
        type("example.org")
        assertTrue("an address opens", shown("https://example.org"))
        // On a page: its address is in the box, and your searches are there until you type.
        ui { ctl.submit("https://a.example/page") }
        ui { ctl.editingAddress = true }
        assertTrue(shown("https://a.example/page") && shown("music"))
    }

    @Test fun withoutAnAnswerWhatYouTypedIsThere() {
        start()
        ui { ctl.settings.searchSuggestions = false; ctl.editingAddress = true }
        type("some words")
        assertTrue(shown("Search with DuckDuckGo"))
        compose.onNodeWithText("Search with DuckDuckGo").performClick(); idle()
        assertEquals(SearchEngine.DUCKDUCKGO.searchUrl("some words"), shadowOf(ctl.current!!.webView).lastLoadedUrl)
    }

    @Test fun holdOneToForgetIt() {
        start()
        ui { ctl.editingAddress = true }
        compose.onNodeWithText("Chess Live").performTouchInput { longClick() }; idle()
        compose.onNodeWithText("Remove this from your history?").assertExists()
        compose.onNodeWithText("Remove").performClick(); idle()
        assertFalse(shown("Chess Live"))
        assertTrue("both times it was searched for", ctl.history.all().none { "chess+live" in it.url.lowercase() })
        assertTrue(ctl.history.all().any { it.url == "https://news.example/chess" })
        compose.onNodeWithContentDescription("Back").performClick(); idle()
        assertFalse(ctl.editingAddress)
    }

    @Test fun atTheBottomTheBestLineIsNextToTheBox() {
        start(top = false)
        ui { ctl.editingAddress = true }
        val order = listOf("weather mumbai", "Chess Live", "music", "explain gravity").map(::y)
        assertEquals(order.sorted(), order)
        assertTrue(box().fetchSemanticsNode().boundsInRoot.center.y > order.last())
        picture("search-bottom")
    }

    @Test fun whatTheEnginesResultsPagesSay() {
        for (e in SearchEngine.entries) assertEquals(e.name, "a b&c", SearchEngine.queryOf(e.searchUrl("a b&c")))
        assertEquals("hey", SearchEngine.queryOf("https://search.brave.com/search?q=hey&source=web"))
        assertNull(SearchEngine.queryOf("https://www.google.com/maps?q=delhi"))
        assertNull(SearchEngine.queryOf("https://shop.example/search?q=shoes"))
        assertNull(SearchEngine.queryOf("https://duckduckgo.com/"))
    }

    @Test fun boldIsWhatYouHaventTyped() {
        fun bold(title: String, typed: String) = emphasized(title, typed).let { a -> assertEquals(title, a.text); a.spanStyles.filter { it.item.fontWeight == FontWeight.Bold }.joinToString("|") { a.text.substring(it.start, it.end) }.split('|').filter { it.isNotEmpty() } }
        assertEquals(listOf("pital"), bold("explain hospital", "explain hos"))
        assertEquals(listOf("the", "t", "ed"), bold("the host explained", "explain hos"))
        assertEquals(listOf("in", "tamil"), bold("Explain github in tamil", "explain how github"))
        assertEquals(emptyList<String>(), bold("explain", "explain "))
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
