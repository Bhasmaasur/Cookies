package app.cookies.browser.ui

import android.graphics.Bitmap
import android.os.Looper
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.Sheet
import app.cookies.browser.data.ThemeMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import kotlin.math.abs

/** A tab held and dragged in the tab view, with a finger: what it does, and how it looks on the way. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h880dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabDragTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var ctl: BrowserController

    private fun idle(ms: Int = 1000) {
        compose.mainClock.autoAdvance = false
        repeat(ms / 50) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50)); compose.mainClock.advanceTimeBy(50) }
    }

    private fun ui(block: () -> Unit) { scenario.onActivity { block() }; idle() }

    private fun start(theme: ThemeMode, vararg sites: String) {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        scenario = ActivityScenario.launch(MainActivity::class.java)
        idle()
        scenario.onActivity { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        ui {
            ctl.settings.themeMode = theme
            sites.forEachIndexed { i, site -> if (i == 0) ctl.load(ctl.current!!, "https://$site/") else ctl.newTab("https://$site/", select = false) }
        }
        ui { ctl.sheet = Sheet.Tabs }
    }

    @After fun close() { runCatching { scenario.close() } }

    /** Where the name of a card stands. (The address bar, behind the cards, has it too: at the top.) */
    private fun name(text: String): Rect = compose.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }.maxBy { it.top }
    /** The middle of a card's page: above its name. */
    private fun page(text: String) = name(text).center - Offset(0f, 125.dots)
    private val Int.dots get() = this * 2f

    private fun down(p: Offset) { compose.onRoot().performTouchInput { down(p) } }
    private fun wait(ms: Int) { repeat(ms / 50) { compose.onRoot().performTouchInput { advanceEventTime(50) }; idle(50) } }
    private fun up() { compose.onRoot().performTouchInput { up() }; idle() }
    /** As a finger goes: in small steps, the first ones smallest. With fewer [steps] it's quicker: past an edge before the card there moves. */
    private fun slide(from: Offset, to: Offset, steps: Int = 20) {
        for (step in listOf(0.01f, 0.02f, 0.04f) + (1..steps).map { it.toFloat() / steps }) { compose.onRoot().performTouchInput { moveTo(from + (to - from) * step) }; idle(50) }
    }

    private fun look(save: String? = null): Bitmap {
        lateinit var b: Bitmap
        scenario.onActivity { b = it.picture(shadows = true) }
        if (save != null) {
            java.io.File("build/pictures").mkdirs()
            java.io.FileOutputStream("build/pictures/$save.png").use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return b
    }

    private fun shade(b: Bitmap, x: Int, y: Int): Int = b.getPixel(x, y).let { (it shr 16 and 255) + (it shr 8 and 255) + (it and 255) }

    /** Left of a name, from outside its card to just before its icon. */
    private fun beside(text: String): IntRange = name(text).let { (it.center.x - 118.dots).toInt().coerceAtLeast(1)..(it.left - 34.dots).toInt() }

    private fun noBoxRoundTheName(theme: ThemeMode) {
        start(theme)
        val rest = look()
        val from = page("New tab")
        val at = name("New tab").center.y.toInt()
        // Dragged to where nothing else is: the page has its shadow, and that fades away softly behind the name.
        down(from); wait(700); slide(from, from + Offset(60.dots, 300.dots)); wait(500)
        val dragged = look("tab-dragged-${theme.name.lowercase()}")
        val now = name("New tab")
        assertTrue("it came along", now.center.y > at + 250.dots)
        fun change(x: Int, y: Int) = shade(dragged, x, y) - shade(rest, x, y)
        val rows = (now.center.y - 12.dots).toInt()..(now.center.y + 40.dots).toInt()
        val across = rows.maxOf { y -> beside("New tab").maxOf { x -> abs(change(x, y) - change(x - 1, y)) } }
        val along = beside("New tab").maxOf { x -> rows.maxOf { y -> abs(change(x, y) - change(x, y - 1)) } }
        assertTrue("there's an edge beside the name: $across across, $along down", maxOf(across, along) <= 9)
        up()
        assertEquals("nothing to drop it on: it's back", at.toFloat(), name("New tab").center.y, 2f)
    }

    @Test fun noBoxRoundTheNameInLight() = noBoxRoundTheName(ThemeMode.LIGHT)
    @Test fun noBoxRoundTheNameInDark() = noBoxRoundTheName(ThemeMode.DARK)

    @Test fun thePageHasAShadowWhileItIsHeld() {
        start(ThemeMode.LIGHT)
        val rest = look()
        val from = page("New tab")
        down(from); wait(700); slide(from, from + Offset(60.dots, 300.dots)); wait(500)
        val dragged = look()
        val x = (name("New tab").center.x - 108.dots).toInt() // just beside the page
        val y = (name("New tab").center.y - 60.dots).toInt()
        assertTrue("${shade(rest, x, y)} ${shade(dragged, x, y)}", shade(dragged, x, y) < shade(rest, x, y) - 6)
        up()
    }

    @Test fun heldOverAnotherItGroupsThem() {
        start(ThemeMode.LIGHT, "a.example", "b.example", "c.example")
        val (a, b, c) = ctl.tabs.toList()
        val from = page("c.example"); val onto = page("a.example")
        down(from); wait(700); slide(from, onto, steps = 5); wait(700)
        look("tab-over-another")
        up()
        assertNotNull(a.groupId)
        assertEquals(a.groupId, c.groupId)
        assertEquals("the other one stays as it was", null, b.groupId)
    }

    @Test fun theFirstOverTheSecond() {
        start(ThemeMode.LIGHT, "a.example", "b.example", "c.example")
        val from = page("a.example")
        down(from); wait(700); slide(from, page("b.example") - Offset(60.dots, -40.dots), steps = 5); look("first-over-second-at-once"); wait(600); look("first-over-second-lit")
        up()
    }

    private fun heldStill(jitter: Boolean) {
        start(ThemeMode.LIGHT, "a.example", "b.example", "c.example")
        val first = ctl.current
        val from = page("b.example")
        down(from); wait(700); if (jitter) { compose.onRoot().performTouchInput { moveTo(from + Offset(1f, 1f)) }; idle(50) }
        up()
        val options = compose.onAllNodesWithText("Close tab", useUnmergedTree = true).fetchSemanticsNodes().size
        assertEquals("options $options", "true true", "${ctl.current == first} ${ctl.sheet == Sheet.Tabs}")
    }
    @Test fun theFirstHeldStill() = heldStill(false)
    @Test fun theFirstHeldWithAFingersJitter() = heldStill(true)

    @Test fun overAnEdgeItMovesThere() {
        start(ThemeMode.LIGHT, "a.example", "b.example", "c.example")
        val (a, b, c) = ctl.tabs.toList()
        val from = page("c.example")
        // The top edge of the first card.
        down(from); wait(700); slide(from, page("a.example") - Offset(0f, 92.dots)); wait(400)
        up()
        assertEquals(listOf(c, a, b), ctl.tabs.toList())
        assertEquals(null, c.groupId)
    }

    @Test fun swipedAwayItCloses() {
        start(ThemeMode.LIGHT, "a.example", "b.example", "c.example")
        val (a, b, c) = ctl.tabs.toList()
        val from = page("b.example")
        down(from); for (i in 1..10) { compose.onRoot().performTouchInput { moveTo(from - Offset(14.dots * i, 0f)) }; idle(50) }
        up()
        assertEquals(listOf(a, c), ctl.tabs.toList())
        assertEquals(2, compose.onAllNodesWithContentDescription("Close tab").fetchSemanticsNodes().size)
    }

    @Test fun aTapStillOpensItFromItsPageAndItsName() {
        start(ThemeMode.LIGHT, "a.example", "b.example")
        val (a, b) = ctl.tabs.toList()
        down(page("b.example")); up()
        assertEquals(b, ctl.current)
        assertEquals(null, ctl.sheet)
        ui { ctl.sheet = Sheet.Tabs }
        down(name("a.example").center); up()
        assertEquals(a, ctl.current)
        assertEquals(null, ctl.sheet)
    }
}
