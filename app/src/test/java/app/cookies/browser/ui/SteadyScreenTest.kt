package app.cookies.browser.ui

import android.graphics.Bitmap
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.Sheet
import app.cookies.browser.browser.BrowserTab
import app.cookies.browser.ui.theme.CookiesTheme
import org.junit.Assert.assertEquals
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

private val ACCENT = Color(0xFFBE354D)

/** Small moving parts, looked at while they move. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class SteadyPartsTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun picture(): Bitmap { lateinit var b: Bitmap; rule.runOnUiThread { b = rule.activity.picture() }; return b }

    /** How far along the coloured line reaches (0 to 1), or null when it isn't there. Everything else is white. */
    private fun lineEnd(): Float? {
        val b = picture()
        val y = 1
        val w = rule.activity.window.decorView.width
        val last = (0 until w).lastOrNull { x -> b.getPixel(x, y) != android.graphics.Color.WHITE } ?: return null
        return (last + 1f) / w
    }

    @Test fun theLineOfANewPageNeverRunsBackwards() {
        val tab = BrowserTab(1).apply { showingHome = false }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CookiesTheme(dark = false, accent = ACCENT, serifHeadings = true, reduceMotion = false) {
                Box(Modifier.fillMaxSize().background(Color.White)) { ProgressLine(tab, Modifier.align(Alignment.TopStart)) }
            }
        }
        fun load(): List<Float> {
            val seen = ArrayList<Float>()
            fun watch(frames: Int) = repeat(frames) { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle(); lineEnd()?.let(seen::add) }
            rule.runOnUiThread { tab.progress = 0.1f; tab.loading = true }
            watch(12)
            rule.runOnUiThread { tab.progress = 0.6f }
            watch(20)
            rule.runOnUiThread { tab.progress = 1f; tab.loading = false }
            watch(70)
            return seen
        }
        for (page in 1..2) {
            val seen = load()
            assertTrue("page $page starts at the start: ${seen.take(6)}", seen.first() < 0.15f)
            assertTrue("page $page only goes forward: $seen", seen.zipWithNext().all { (a, b) -> b >= a - 0.005f })
            assertEquals("and gets there", 1f, seen.last(), 0.01f)
            assertNull("then it's gone", lineEnd())
        }
    }

    @Test fun theShieldFillsFromTheBottom() {
        var colour by mutableStateOf(Color.Red)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CookiesTheme(dark = false, accent = ACCENT, serifHeadings = true, reduceMotion = false) {
                Box(Modifier.fillMaxSize().background(Color.White)) { Box(Modifier.align(Alignment.TopStart)) { ShieldIcon(true, 0, colour) } }
            }
        }
        rule.mainClock.advanceTimeBy(100)
        rule.runOnUiThread { colour = Color.Blue }
        // The shield is in the middle of 30 dp; down its middle line: how many dots of each colour, and which is on top.
        fun dots(): String {
            val b = picture()
            val d = rule.activity.resources.displayMetrics.density
            return (0 until (30 * d).toInt()).map { y -> b.getPixel((15 * d).toInt(), y) }.joinToString("") {
                val r = android.graphics.Color.red(it); val g = android.graphics.Color.green(it); val bl = android.graphics.Color.blue(it)
                if (g > 90) "" else if (r > bl) "r" else "b"
            }
        }
        val seen = (1..60).map { rule.mainClock.advanceTimeByFrame(); rule.waitForIdle(); dots() }
        assertTrue("half way there's old colour above the new: $seen", seen.any { Regex("r{3,}b{3,}").matches(it) })
        assertTrue("never the other way round: $seen", seen.none { Regex(".*b+r+.*").matches(it) })
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue(dots(), Regex("b+").matches(dots()))
    }
}

/** Parts of the app that used to be there one moment and gone, or somewhere else, the next. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp")
class SteadyScreenTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    private fun idle(ms: Long = 1000) {
        compose.mainClock.autoAdvance = false
        repeat((ms / 50).toInt()) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50)); compose.mainClock.advanceTimeBy(50) }
        compose.waitForIdle()
    }

    private fun with(test: (ActivityScenario<MainActivity>, BrowserController) -> Unit) {
        val s = ActivityScenario.launch(MainActivity::class.java)
        idle()
        var c: BrowserController? = null
        s.onActivity { a -> c = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        test(s, c!!)
        s.close()
    }

    private fun shown(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    @Test fun aSheetSlidesAwayAfterAButtonInItAndIsntPressedTwice() = with { s, ctl ->
        s.onActivity { ctl.requestDownload(Sheet.DownloadPrompt("https://paper.example/book.pdf", "book.pdf", 5_000_000, "application/pdf", null, null, false)) }
        idle()
        compose.onNodeWithText("In an hour").performClick()
        idle()
        compose.onNodeWithText("Download later").performClick()
        idle(50)
        assertNull(ctl.sheet)
        assertEquals(1, ctl.downloads.items.count { it.fileName == "book.pdf" })
        assertTrue("on its way down, not gone", shown("Download later"))
        compose.onNodeWithText("Download later").performClick()
        idle()
        assertEquals("pressed once more on its way out", 1, ctl.downloads.items.count { it.fileName.startsWith("book") })
        assertTrue("then it's gone", !shown("Download later"))
        // And another one comes as it always did.
        s.onActivity { ctl.requestDownload(Sheet.DownloadPrompt("https://paper.example/two.pdf", "two.pdf", 5_000_000, "application/pdf", null, null, false)) }
        idle()
        compose.onNodeWithText("two.pdf").assertIsDisplayed()
        // Asked for again while it slides away: it comes back up, and works.
        val two = ctl.sheet
        s.onActivity { ctl.sheet = null }
        idle(100)
        s.onActivity { ctl.sheet = two }
        idle()
        compose.onNodeWithText("two.pdf").assertIsDisplayed()
        // One takes the other's place in the same moment.
        s.onActivity { ctl.sheet = null; ctl.sheet = Sheet.Translate }
        idle()
        assertTrue(!shown("two.pdf"))
        s.onActivity { ctl.sheet = null; ctl.downloads.items.toList().forEach { ctl.downloads.remove(it.id, false) } }
        idle()
    }

    /** A tap beside the sheet, or Back, while it's already on its way out: it doesn't stay behind, unseen, and take every touch. */
    @Test fun closedTwiceItsStillGone() = with { s, ctl ->
        s.onActivity { ctl.sheet = Sheet.Translate }
        idle()
        assertTrue(shown("Translate this page"))
        s.onActivity { ctl.sheet = null }
        idle(50)
        // (The sheet is a window of its own, and Back goes to that.)
        s.onActivity { (org.robolectric.shadows.ShadowDialog.getLatestDialog() as androidx.activity.ComponentDialog).onBackPressedDispatcher.onBackPressed() }
        idle()
        assertTrue(!shown("Translate this page"))
        s.onActivity { ctl.sheet = Sheet.Translate }
        idle()
        assertTrue("and can come back", shown("Translate this page"))
    }

    /** A router at home says "wrong" within a few milliseconds: it was turned away, as the first question was still on its way out. */
    @Test fun aWrongPasswordIsAskedForAgainHoweverFast() = with { s, ctl ->
        fun ask() = s.onActivity {
            val handler = android.webkit.HttpAuthHandler::class.java.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
            ctl.passwords.onHttpAuth(ctl.current!!, ctl.current!!.webView!!, handler, "router.example", "Router")
        }
        s.onActivity { ctl.load(ctl.current!!, "https://router.example/") }
        idle()
        ask()
        idle()
        assertTrue(!(ctl.sheet as Sheet.HttpAuth).failed)
        compose.onAllNodes(androidx.compose.ui.test.hasSetTextAction())[0].performTextInput("admin")
        idle(100)
        compose.onNodeWithText("Sign in").performClick()
        ask()
        idle()
        assertTrue("${ctl.sheet}", (ctl.sheet as? Sheet.HttpAuth)?.failed == true)
        compose.onNodeWithText("That username or password didn't work. Try again.").assertIsDisplayed()
        s.onActivity { ctl.sheet = null }
        idle()
    }

    @Test fun theTabsOpenWhereYouAre() = with { s, ctl ->
        s.onActivity { for (i in 1..24) ctl.newTab("https://site$i.example/") }
        idle()
        assertEquals("https://site24.example/", ctl.current!!.url)
        s.onActivity { ctl.openTabSwitcher() }
        idle()
        assertTrue("the tab you came from", shown("site24.example"))
        assertTrue(!shown("site1.example"))
        s.onActivity { ctl.sheet = null; ctl.selectTab(ctl.tabs.first { it.url == "https://site1.example/" }) }
        idle()
        s.onActivity { ctl.openTabSwitcher() }
        idle()
        assertTrue(shown("site1.example"))
        assertTrue(!shown("site24.example"))
    }
}
