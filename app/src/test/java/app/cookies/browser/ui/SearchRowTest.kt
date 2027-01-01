package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyChild
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.browser.SearchEngine
import app.cookies.browser.browser.UrlUtils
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

/** The search engines above the keyboard, through the real app: when they're there, what a tap does, and the gear. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h880dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SearchRowTest {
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

    private fun start(before: () -> Unit = {}) {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        scenario = ActivityScenario.launch(MainActivity::class.java)
        idle()
        scenario.onActivity { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        ui {
            ctl.settings.searchSuggestions = false
            ctl.settings.searchRow = listOf(SearchEngine.BRAVE, SearchEngine.GOOGLE, SearchEngine.YOUTUBE, SearchEngine.DUCKDUCKGO)
            before(); ctl.editingAddress = true
        }
    }

    private fun type(t: String) { compose.onNode(hasSetTextAction()).performTextReplacement(t); idle(600) }
    private fun icon(e: SearchEngine) = compose.onNodeWithContentDescription("Search once with ${e.label}")
    private fun there(what: String) = compose.onAllNodesWithContentDescription(what).fetchSemanticsNodes().isNotEmpty()
    private fun there(e: SearchEngine) = there("Search once with ${e.label}")
    private val opened get() = shadowOf(ctl.current!!.webView).lastLoadedUrl

    @Test fun aTapSearchesThereOnceAndTheUsualEngineStays() {
        start()
        assertFalse("nothing typed, nothing to search for", there(SearchEngine.GOOGLE) || there("Choose search icons"))
        type("lofi  music ")
        val first = listOf(SearchEngine.BRAVE, SearchEngine.GOOGLE, SearchEngine.YOUTUBE, SearchEngine.DUCKDUCKGO)
        for (e in SearchEngine.entries) assertEquals(e.label, e in first, there(e))
        val at = first.map { icon(it).fetchSemanticsNode().boundsInRoot }
        assertEquals("in this order", at.map { it.left }.sorted(), at.map { it.left })
        assertTrue("big enough for a finger", at.all { it.width >= 96f && it.height >= 96f }) // 48 dp at 2x
        assertEquals(Role.Button, icon(SearchEngine.YOUTUBE).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role))
        picture("search-row")

        icon(SearchEngine.YOUTUBE).performClick(); idle()
        assertFalse(ctl.editingAddress)
        assertEquals("https://www.youtube.com/results?search_query=lofi+music", opened)
        assertEquals("only this once", SearchEngine.BRAVE, ctl.settings.searchEngine)
        // The next search is with the usual one again.
        ui { ctl.submit("jazz") }
        assertEquals(SearchEngine.BRAVE.searchUrl("jazz"), opened)
        // Emptied, the row goes.
        ui { ctl.editingAddress = true }
        assertFalse("the page's own address isn't a search", there(SearchEngine.GOOGLE))
        type("x"); assertTrue(there(SearchEngine.GOOGLE))
        compose.onNodeWithContentDescription("Clear").performClick(); idle(600)
        assertFalse(there(SearchEngine.GOOGLE))
    }

    @Test fun aNewPhoneStartsWithYouTubeAndTheGear() {
        start { app.cookies.browser.data.Settings.open(ctl.app).edit().remove("search_row").commit(); ctl.settings.searchRow = app.cookies.browser.data.Settings(ctl.app).searchRow }
        type("lofi")
        for (e in SearchEngine.entries) assertEquals(e.label, e == SearchEngine.YOUTUBE, there(e))
        assertTrue("the others are a tap away", there("Choose search icons"))
        picture("search-row-new")
    }

    @Test fun anAddressIsThereToBeOpened() {
        start()
        type("https://bank.example/reset?token=secret"); assertFalse(there(SearchEngine.GOOGLE))
        type("example.com/page"); assertFalse(there(SearchEngine.GOOGLE))
        // Could be either: Go opens it, an icon searches for it.
        type("node.js"); assertTrue(there(SearchEngine.GOOGLE))
        icon(SearchEngine.GOOGLE).performClick(); idle()
        assertEquals(SearchEngine.GOOGLE.searchUrl("node.js"), opened)
        assertNull("not taken for an address that has to fall back to http", ctl.current!!.upgradedFrom)
    }

    @Test fun inAPrivateTabItStaysThere() {
        start { ctl.newTab(private = true) }
        type("quiet words")
        icon(SearchEngine.DUCKDUCKGO).performClick(); idle()
        assertTrue(ctl.current!!.isPrivate)
        // (There's no WebView with separate profiles here, so the page itself stays shut.)
        assertEquals(SearchEngine.DUCKDUCKGO.searchUrl("quiet words"), ctl.current!!.url)
        assertTrue("no ordinary tab opened it", ctl.tabs.none { !it.isPrivate && "quiet" in it.url })
        assertTrue(ctl.history.searches().none { it.query == "quiet words" })
    }

    @Test fun withTorOnNothingOpensBeforeItIsConnected() {
        start { ctl.settings.useTor = true }
        type("onions")
        icon(SearchEngine.GOOGLE).performClick(); idle()
        assertTrue(ctl.current!!.error?.waitingForTor == true)
        assertEquals(SearchEngine.GOOGLE.searchUrl("onions"), ctl.current!!.error?.url)
        assertFalse(ctl.current!!.webView?.let { shadowOf(it).lastLoadedUrl }.orEmpty().contains("google"))
        ui { ctl.settings.useTor = false }
    }

    @Test fun theGearChoosesWhichOnesShow() {
        start()
        type("cats")
        compose.onNodeWithContentDescription("Choose search icons").performClick(); idle()
        assertEquals(1, compose.onAllNodesWithText("Icons above the keyboard").fetchSemanticsNodes().size)
        compose.onNodeWithText("Ecosia").performClick(); idle(400)
        compose.onNodeWithText("Google").performClick(); idle(400)
        assertEquals(listOf(SearchEngine.BRAVE, SearchEngine.YOUTUBE, SearchEngine.DUCKDUCKGO, SearchEngine.ECOSIA), ctl.settings.searchRow)
        assertTrue("what you typed is still there", there(SearchEngine.ECOSIA) && !there(SearchEngine.GOOGLE))
        // It's kept, and a backup can carry it.
        assertEquals(ctl.settings.searchRow, app.cookies.browser.data.Settings(androidx.test.core.app.ApplicationProvider.getApplicationContext()).searchRow)
        ui { ctl.settings.searchRow = emptyList() }
        assertFalse("none chosen, no row", there("Choose search icons"))
    }

    @Test @Config(sdk = [34], qualifiers = "w320dp-h480dp-xhdpi")
    fun allOfThemOnASmallPhone() {
        start { ctl.settings.searchRow = SearchEngine.entries; ctl.settings.splitToolbar = false; ctl.settings.toolbarOnTop = false }
        type("cats")
        picture("search-row-small")
        val box = compose.onNode(hasSetTextAction()).fetchSemanticsNode().boundsInRoot
        assertTrue("above the box when that's at the bottom", icon(SearchEngine.BRAVE).fetchSemanticsNode().boundsInRoot.bottom <= box.top)
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange) and hasAnyChild(hasContentDescription("Search once with Google")))
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(4000f, 0f) }
        idle()
        picture("search-row-small-end")
        icon(SearchEngine.MARGINALIA).performClick(); idle()
        assertEquals(SearchEngine.MARGINALIA.searchUrl("cats"), opened)
    }

    @Test @Config(sdk = [34], qualifiers = "w800dp-h360dp-land-xhdpi")
    fun besideTheBoxOnAPhoneOnItsSide() {
        start()
        type("cats")
        picture("search-row-side")
        val box = compose.onNode(hasSetTextAction()).fetchSemanticsNode().boundsInRoot
        for (e in ctl.settings.searchRow) icon(e).fetchSemanticsNode().boundsInRoot.let { assertTrue(e.label, it.left >= box.right && it.center.y in box.top..box.bottom && it.right <= 1600f) }
        icon(SearchEngine.YOUTUBE).performClick(); idle()
        assertEquals(SearchEngine.YOUTUBE.searchUrl("cats"), opened)
    }

    @Test fun youTubeIsForOneSearchNotForEveryOne() {
        assertFalse(SearchEngine.YOUTUBE in SearchEngine.choices)
        assertEquals("all but YouTube", SearchEngine.entries.size - 1, SearchEngine.choices.size)
        assertEquals(SearchEngine.entries.toSet(), SearchEngine.inRow.toSet())
        assertEquals("music", SearchEngine.queryOf("https://m.youtube.com/results?search_query=music&sp=mAEA"))
        assertNull(SearchEngine.queryOf("https://m.youtube.com/watch?v=abc"))
        assertNull(SearchEngine.queryOf("https://m.duckduckgo.com/?q=x"))
        // A results page's own address, pasted, is an address.
        start()
        type("https://www.youtube.com/results?search_query=music")
        assertTrue(compose.onAllNodesWithText("Search with Brave Search", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }

    @Test fun whatThereIsToSearchFor() {
        for (a in listOf("", "  ", "https://a.example", "http://a.example/x y", "about:blank", "file:///x", "a.example/", "a.example?x=1", "localhost:8000/x", "intent://x")) assertNull(a, UrlUtils.wordsIn(a))
        for ((a, w) in mapOf(" two  words " to "two words", "node.js" to "node.js", "and/or" to "and/or", "c#" to "c#", "why?" to "why?", "what is http://" to "what is http://")) assertEquals(w, UrlUtils.wordsIn(a))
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
