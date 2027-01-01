package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.Screen
import app.cookies.browser.Sheet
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

/** Sliding from ⋮ onto something in the menu and letting go, through the real app; and the home page's stretch. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h880dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MenuDragFlowTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var ctl: BrowserController
    private val felt = mutableListOf<Buzz>()

    private fun idle(ms: Int = 1000) {
        compose.mainClock.autoAdvance = false
        repeat(ms / 50) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50)); compose.mainClock.advanceTimeBy(50) }
    }

    private fun start(top: Boolean = true, page: Boolean = false) {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        scenario = ActivityScenario.launch(MainActivity::class.java)
        idle()
        scenario.onActivity { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        ui { ctl.settings.splitToolbar = false; ctl.settings.toolbarOnTop = top; if (page) ctl.load(ctl.current!!, "https://a.example/") }
        Buzzer.heard = { felt += it }
    }

    private fun ui(block: () -> Unit) { scenario.onActivity { block() }; idle() }
    @After fun close() { Buzzer.heard = null; runCatching { scenario.close() } }

    // The finger, in the window's coordinates.
    private val menuAt get() = compose.onNodeWithContentDescription("Menu").fetchSemanticsNode().boundsInRoot.center
    private fun at(text: String) = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.center
    /** On the home page there's nothing to share. */
    private fun grey() = compose.onNodeWithContentDescription("Share").fetchSemanticsNode().boundsInRoot.center
    private fun down(p: Offset) { compose.onRoot().performTouchInput { down(p) } }
    private fun to(p: Offset) { compose.onRoot().performTouchInput { moveTo(p) }; idle(100) }
    private fun up() { compose.onRoot().performTouchInput { up() }; idle() }
    private val hovering get() = ctl.menuDrag.hovered != null

    @Test fun splitLayoutPutsFiveActionsBelowTheAddressAndOpensSearch() {
        start(top = false)
        ui { ctl.settings.splitToolbar = true }
        fun button(name: String) = compose.onNodeWithContentDescription(name)
        fun pos(name: String) = button(name).fetchSemanticsNode().boundsInRoot.center
        val home = pos("Home")
        val search = pos("Search")
        val book = pos("Bookmarks")
        val tabs = at("1")
        assertTrue(at("Search or enter address").y < home.y)
        assertTrue(home.x < book.x && book.x < search.x && search.x < tabs.x && tabs.x < menuAt.x)
        assertEquals(home.y, menuAt.y, 2f)
        button("Search").performClick()
        idle()
        assertTrue(ctl.editingAddress)
        ui { ctl.editingAddress = false }
        button("Bookmarks").performClick()
        idle()
        assertEquals(Screen.BOOKMARKS, ctl.topScreen)
    }

    private fun button(name: String) = compose.onNodeWithContentDescription(name).fetchSemanticsNode().boundsInRoot.center
    private fun hold(p: Offset) { down(p); repeat(8) { compose.onRoot().performTouchInput { advanceEventTime(60) }; idle(60) }; idle(400) }

    @Test fun everyButtonAtTheBottomOffersMoreWhenHeld() {
        start(top = false)
        ui { ctl.settings.splitToolbar = true }
        val home = button("Home"); val book = button("Bookmarks"); val search = button("Search")
        // Held, then slid onto something and let go: done in one movement.
        hold(book)
        assertEquals(Sheet.Quick(app.cookies.browser.NavButton.BOOKMARKS), ctl.sheet)
        assertTrue(Buzz.LONG_PRESS in felt)
        assertTrue("above the button", at("History").y < book.y - 60f)
        to(at("History"))
        assertNotNull(ctl.quickDrag.hovered)
        up()
        assertEquals(listOf(Screen.HISTORY), ctl.screens.toList())
        assertNull(ctl.sheet)
        ui { ctl.closeAllScreens() }
        // Held and let go: it stays, to tap in.
        hold(home); up()
        assertEquals(Sheet.Quick(app.cookies.browser.NavButton.HOME), ctl.sheet)
        assertTrue("nothing to scroll on the home page", compose.onAllNodes(androidx.compose.ui.test.hasText("Top of the page")).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithText("Home in a new tab").performClick(); idle()
        assertEquals(2, ctl.tabs.size)
        assertNull(ctl.sheet)
        // The tabs.
        val tabs = at("2")
        hold(tabs); picture("held-tabs"); to(at("Close this tab")); up()
        assertEquals(1, ctl.tabs.size)
        // Let go beside it, and Back: closed, nothing done.
        hold(search); to(at("Search settings")); to(Offset(search.x, 200f)); up()
        assertNull(ctl.sheet); assertTrue(ctl.screens.isEmpty())
        hold(search); up(); assertEquals(Sheet.Quick(app.cookies.browser.NavButton.SEARCH), ctl.sheet)
        // A plain tap still does what it did, and so does a swipe across the bar.
        ui { ctl.sheet = null }
        compose.onNodeWithContentDescription("Search").performClick(); idle(); assertTrue(ctl.editingAddress); ui { ctl.editingAddress = false }
        down(home); to(home + Offset(200f, 0f)); up(); assertNull(ctl.sheet)
    }

    @Test fun pastingAnAddressOrWords() {
        start(top = false)
        ui { ctl.settings.splitToolbar = true }
        fun copy(text: String) = ui { ctl.activity.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("", text)) }
        copy("Look: https://a.example/story?id=1 nice")
        hold(button("Search")); up()
        compose.onNodeWithText("Paste and go").performClick(); idle()
        assertEquals("https://a.example/story?id=1", ctl.current!!.url)
        copy("best  chai\nin delhi")
        ui { ctl.pasteAndGo() }
        assertTrue(ctl.current!!.url, "best+chai+in+delhi" in ctl.current!!.url)
    }

    @Test fun slideOntoAnItemAndLetGo() {
        start()
        down(menuAt)
        idle(50)
        assertNull("a finger just resting opens nothing yet", ctl.sheet)
        to(menuAt + Offset(0f, 40f))
        assertEquals("sliding off it opens the menu, with the finger still down", Sheet.Menu, ctl.sheet)
        assertTrue(ctl.menuDrag.active)
        idle(500)
        felt.clear()
        // Down the list: each item lights up with a tick, lines and greyed-out items don't.
        to(at("New tab")); assertTrue(hovering)
        val first = ctl.menuDrag.hovered
        to(at("History")); assertTrue(hovering && ctl.menuDrag.hovered !== first)
        idle(400)
        picture("menu-slide")
        assertEquals("a tick for each", listOf(Buzz.TICK, Buzz.TICK), felt)
        to(grey()); assertFalse("greyed out on the home page", hovering)
        to(at("Settings")); assertTrue("the last one is reached without scrolling", hovering)
        to(at("History"))
        assertTrue("nothing happens until the finger lifts", ctl.screens.isEmpty())
        up()
        assertEquals(listOf(Screen.HISTORY), ctl.screens.toList())
        assertNull("the menu is gone", ctl.sheet)
        assertFalse(ctl.menuDrag.active || hovering)
    }

    @Test fun lettingGoOutsideClosesIt() {
        start()
        val m = menuAt
        down(m); to(m + Offset(0f, 60f)); idle(500)
        to(at("Bookmarks")); assertTrue(hovering)
        to(Offset(60f, at("Bookmarks").y)); assertFalse(hovering)
        assertEquals("still open while the finger is down", Sheet.Menu, ctl.sheet)
        up()
        assertNull(ctl.sheet)
        assertTrue(ctl.screens.isEmpty())
    }

    @Test fun lettingGoOnSomethingGreyedOutLeavesItOpen() {
        start()
        val m = menuAt
        down(m); to(m + Offset(0f, 60f)); idle(500)
        to(grey()); up()
        assertEquals(Sheet.Menu, ctl.sheet)
        compose.onNodeWithText("Downloads").performClick(); idle()
        assertEquals("and works by tapping, as ever", listOf(Screen.DOWNLOADS), ctl.screens.toList())
    }

    @Test fun holdingOpensItAndATapStillDoes() {
        start()
        down(menuAt)
        repeat(8) { compose.onRoot().performTouchInput { advanceEventTime(60) }; idle(60) }
        assertEquals("held: it opens by itself", Sheet.Menu, ctl.sheet)
        assertTrue(Buzz.LONG_PRESS in felt)
        up()
        assertEquals("let go without moving: it stays, nothing picked", Sheet.Menu, ctl.sheet)
        assertTrue(ctl.screens.isEmpty())
        ui { ctl.handleBack(); ctl.sheet = null }
        compose.onNodeWithContentDescription("Menu").performClick(); idle()
        assertEquals(Sheet.Menu, ctl.sheet)
        assertFalse(ctl.menuDrag.active)
        // What screen readers press.
        assertNotNull(compose.onNodeWithContentDescription("Menu").fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick)
            ?: compose.onNodeWithContentDescription("Menu").fetchSemanticsNode().parent?.config?.getOrNull(SemanticsActions.OnClick))
    }

    @Test fun upwardsFromAToolbarAtTheBottomOnAPage() {
        start(top = false, page = true)
        val m = menuAt
        assertTrue(m.y > 1500f)
        down(m); to(m - Offset(0f, 60f)); idle(500)
        assertEquals(Sheet.Menu, ctl.sheet)
        to(at("Settings")); assertTrue(hovering)
        to(at("Desktop site")); assertTrue("not greyed out on a page", hovering)
        up()
        assertTrue(ctl.current!!.desktopMode)
        assertNull(ctl.sheet)
    }

    @Test @Config(qualifiers = "w400dp-h480dp-xhdpi")
    fun aMenuTallerThanTheScreenMovesAlong() {
        start()
        val m = menuAt
        down(m); to(m + Offset(0f, 100f)); idle(400)
        val bottom = compose.onRoot().fetchSemanticsNode().boundsInRoot.bottom
        val before = at("Downloads").y
        to(Offset(m.x - 100f, bottom / 2)); to(Offset(m.x - 100f, bottom - 30f))
        idle(2000)
        assertTrue("it moved up under the finger", compose.onNodeWithText("Settings").fetchSemanticsNode().boundsInRoot.let { it.height > 0 && it.bottom <= bottom })
        assertTrue(before > 0)
        to(at("Settings")); up()
        assertEquals(listOf(Screen.SETTINGS), ctl.screens.toList())
    }

    @Test fun theHomePageStretches() {
        start()
        ui { ctl.settings.showStats = true }
        val stats = { compose.onNodeWithText("upgraded\nto HTTPS").fetchSemanticsNode().boundsInRoot }
        val rest = stats()
        // Beside the Earth: on it, the finger would turn that.
        down(Offset(100f, 700f))
        repeat(10) { compose.onRoot().performTouchInput { moveBy(Offset(0f, 45f)) }; idle(50) }
        val pulled = stats()
        assertTrue("$rest -> $pulled", pulled.top > rest.top + 30f)
        picture("home-stretched")
        up()
        assertEquals(rest.top, stats().top, 1f)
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
