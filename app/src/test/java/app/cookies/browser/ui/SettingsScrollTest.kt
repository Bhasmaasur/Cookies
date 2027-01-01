package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.click
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.Screen
import app.cookies.browser.data.ThemeMode
import app.cookies.browser.data.BackgroundTone
import app.cookies.browser.ui.theme.accentOf
import app.cookies.browser.ui.theme.browserColors
import app.cookies.browser.data.ColourCode
import app.cookies.browser.ui.theme.onAccentFor
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** Settings, flicked up and down as fast as a thumb can: every flick moves it, and nothing jumps. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h880dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsScrollTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var ctl: BrowserController

    @After fun close() { runCatching { scenario.close() } }

    private fun frame(ms: Long = 16) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)); compose.mainClock.advanceTimeBy(ms) }

    private fun open() {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.mainClock.autoAdvance = false
        repeat(60) { frame() }
        scenario.onActivity { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController; ctl.open(Screen.SETTINGS) }
        repeat(90) { frame() }
    }

    /** Where a row is (px from the top; far above or below the screen too) and how tall. */
    private fun row(text: String = "Quotes") = compose.onNodeWithText(text).fetchSemanticsNode().let { it.positionInRoot.y to it.boundsInRoot.height }

    /** A thumb's flick: [px] in five moves of 8 ms. */
    private fun flick(px: Float) {
        val y = if (px > 0) 600f else 1200f
        compose.onRoot().performTouchInput { down(Offset(400f, y)) }
        repeat(5) { compose.onRoot().performTouchInput { moveBy(Offset(0f, px / 5), delayMillis = 8) }; frame(8) }
        compose.onRoot().performTouchInput { up() }
    }

    /** The row's place over the next [frames] frames. */
    private fun follow(frames: Int) = List(frames) { frame(); row().first }

    private fun enter(label: String) {
        compose.onNodeWithText(label).performClick()
        repeat(60) { frame() }
    }

    @Test fun foldersOpenOnlyTheirOwnSettingsAndReturnToTheList() {
        open()
        scenario.saveScreen("settings-folders")
        val folders = mapOf(
            "Search" to "Search suggestions", "Customize" to "Quotes",
            "Accounts & passwords" to "Passwords", "Privacy & security" to "Lock Cookies",
            "Shields" to "Ad & tracker blocking",
            "Downloads" to "Confirm before downloading", "Library & backup" to "Export settings & bookmarks",
            "About Cookies" to "Check for updates",
        )
        for ((label, item) in folders) {
            compose.onNodeWithText(item).assertDoesNotExist()
            enter(label)
            compose.onNodeWithText(item).assertExists()
            compose.onNodeWithText("Background play").assertDoesNotExist()
            if (label == "Search") compose.onNodeWithText("Connect to sites early").assertExists()
            if (label == "Search") compose.onNodeWithText("Show history in search").assertExists()
            if (label == "Privacy & security") for (t in listOf("Clear browsing data now", "Browse through Tor")) compose.onNodeWithText(t).assertExists()
            scenario.onActivity { assertTrue(ctl.handleBack()) }
            repeat(60) { frame() }
            assertEquals(Screen.SETTINGS, ctl.topScreen)
        }
    }

    @Test fun theIconsAreInAFolderOfTheirOwn() {
        open()
        enter("Customize")
        compose.onNodeWithContentDescription("Holi").assertDoesNotExist()
        scenario.saveScreen("customize-icon-folder")
        enter("App icon")
        assertEquals(Screen.APP_ICONS, ctl.topScreen)
        assertEquals("every icon is on a shelf, once", CookieIcon.entries.toSet(), iconShelves.flatMap { it.second }.also { assertEquals(it.size, it.toSet().size) }.toSet())
        scenario.saveScreen("app-icons")
        // Shelf after shelf comes up as the page is scrolled.
        val unseen = (CookieIcon.entries.map { it.label } + iconShelves.map { it.first }).toMutableSet()
        for (turn in 1..24) {
            unseen.removeAll { name -> compose.onAllNodesWithContentDescription(name).fetchSemanticsNodes().isNotEmpty() || compose.onAllNodesWithText(name).fetchSemanticsNodes().isNotEmpty() }
            if (unseen.isEmpty()) break
            flick(-420f)
            repeat(70) { frame() }
        }
        assertEquals("every icon can be reached", emptySet<String>(), unseen)
        scenario.saveScreen("app-icons-end")
        scenario.onActivity { assertTrue(ctl.handleBack()) }
        repeat(60) { frame() }
        assertEquals(Screen.CUSTOMIZE, ctl.topScreen)
    }

    private fun ground(): Int {
        var colour = 0
        scenario.onActivity { colour = (it.window.decorView.background as android.graphics.drawable.ColorDrawable).color }
        return colour
    }

    private fun grounds(icon: CookieIcon) = browserColors(false, false, accentOf("caramel", icon.look, false), BackgroundTone.DEFAULT, look = icon.look).background.toArgb()

    @Test fun anIconDressesTheWholeAppAndOwnColoursCanBeHadBack() {
        open()
        scenario.onActivity { ctl.settings.themeMode = ThemeMode.LIGHT }
        repeat(10) { frame() }
        assertEquals("the logo's own look", grounds(CookieIcon.Sky), ground())
        enter("Customize")
        enter("App icon")
        fun choose(icon: CookieIcon) { compose.onNodeWithContentDescription(icon.label).performClick(); repeat(60) { frame() } }
        choose(CookieIcon.Donut)
        assertEquals(grounds(CookieIcon.Donut), ground())
        assertTrue(compose.onAllNodesWithText("Keep my colours").fetchSemanticsNodes().isEmpty())
        scenario.saveScreen("look-donut-icons")
        // Colours someone mixed make way for the next look, and come back on request.
        scenario.onActivity { ctl.settings.accent = "#118822"; ctl.settings.backgroundName = "#E0F0FF" }
        repeat(20) { frame() }
        assertEquals(0xFFE0F0FF.toInt(), ground())
        choose(CookieIcon.Macaron)
        assertEquals(grounds(CookieIcon.Macaron), ground())
        assertEquals("caramel", ctl.settings.accent)
        assertEquals("DEFAULT", ctl.settings.backgroundName)
        enter("Keep my colours")
        assertEquals(0xFFE0F0FF.toInt(), ground())
        assertEquals("#118822", ctl.settings.accent)
        scenario.onActivity { assertEquals(CookieIcon.Macaron, CookieIcon.active(it)) }
        // The same icon once more puts its look back on.
        choose(CookieIcon.Macaron)
        assertEquals(grounds(CookieIcon.Macaron), ground())
        scenario.onActivity { assertTrue(ctl.handleBack()) }
        repeat(60) { frame() }
        scenario.saveScreen("look-macaron-customize")
        for (icon in listOf(CookieIcon.Ocean, CookieIcon.Halloween, CookieIcon.Classic)) {
            scenario.onActivity { it.chooseIcon(icon) }
            repeat(30) { frame() }
            assertEquals(icon.label, grounds(icon), ground())
        }
    }

    private fun typeColour(code: String) {
        compose.onNodeWithContentDescription("Hex colour").performTextReplacement(code)
        repeat(10) { frame() }
    }

    @Test fun mixerEditsAreIndependentAndCancelDiscardsTheDraft() {
        open()
        scenario.onActivity { ctl.settings.themeMode = ThemeMode.LIGHT }
        enter("Customize")
        compose.onNodeWithContentDescription("Cobalt").assertDoesNotExist()
        compose.onNodeWithContentDescription("Lavender background").assertDoesNotExist()
        enter("Accent colour")
        typeColour("zz12")
        compose.onNodeWithText("Apply").assertIsNotEnabled()
        typeColour("#7550d8")
        assertEquals("caramel", ctl.settings.accent)
        enter("Apply")
        assertEquals("#7550D8", ctl.settings.accent)
        enter("Background colour")
        typeColour("F3E8FF")
        enter("Apply")
        assertEquals("#F3E8FF", ctl.settings.backgroundName)
        assertEquals("#7550D8", ctl.settings.accent)
        scenario.saveScreen("custom-colours")
        enter("Accent colour")
        typeColour("F59D19")
        enter("Cancel")
        assertEquals("#7550D8", ctl.settings.accent)
        enter("Background colour")
        enter("Default")
        enter("Apply")
        assertEquals("DEFAULT", ctl.settings.backgroundName)
        assertEquals("#7550D8", ctl.settings.accent)
    }

    @Test fun dragShadeAndPickHueEvenStartingFromBlack() {
        open()
        scenario.onActivity { ctl.settings.themeMode = ThemeMode.NIGHT }
        repeat(60) { frame() }
        enter("Customize")
        compose.onNodeWithText("Always black in Night").assertExists()
        scenario.onActivity { ctl.handleBack(); ctl.settings.themeMode = ThemeMode.LIGHT; ctl.settings.backgroundName = "#000000" }
        repeat(60) { frame() }
        enter("Customize")
        enter("Background colour")
        compose.onNodeWithContentDescription("Hue").performTouchInput {
            click(Offset(width * 0.73f, height * 0.5f))
        }
        repeat(10) { frame() }
        compose.onNodeWithContentDescription("Saturation and brightness").performTouchInput {
            down(Offset(width * 0.2f, height * 0.7f))
            moveTo(Offset(width * 0.72f, height * 0.15f), delayMillis = 50)
            up()
        }
        repeat(20) { frame() }
        scenario.saveScreen("colour-mixer")
        enter("Apply")
        val picked = Color(requireNotNull(ctl.settings.customBackground))
        assertTrue(picked.blue in 0.82f..0.88f && picked.green in 0.20f..0.28f && picked.red in 0.40f..0.55f)
        assertEquals("caramel", ctl.settings.accent)
        enter("Accent colour")
        typeColour("FF0000")
        scenario.onActivity { assertTrue(ctl.handleBack()) }
        repeat(60) { frame() }
        assertEquals("caramel", ctl.settings.accent)
        assertEquals(picked.toArgb(), ctl.settings.customBackground)
    }

    @Test fun mixedFillsStayExactEvenWhenAccentAndBackgroundAreIdentical() {
        for (argb in listOf(0xFF000000, 0xFFFFFFFF, 0xFF777777, 0xFF757575, 0xFF157D9B, 0xFFFFDD00, 0xFFAA00F0)) {
            val chosen = Color(argb)
            for (dark in listOf(false, true)) {
                val c = browserColors(dark, false, chosen, BackgroundTone.DEFAULT, customBackground = chosen)
                assertEquals(chosen, c.background)
                assertEquals(chosen, c.accent)
                assertEquals(onAccentFor(chosen), c.onAccent)
                assertEquals(c.isDark, c.onAccent == Color.White)
                for (fg in listOf(c.text, c.textSecondary, c.textTertiary, c.accentStrong)) {
                    for (bg in listOf(c.background, c.surface, c.sheet, c.raised)) {
                        val a = fg.luminance()
                        val b = bg.luminance()
                        assertTrue("foreground $fg on $bg", (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f) >= 4.5f)
                    }
                }
            }
        }
    }

    @Test fun olderBackgroundsStayAdaptiveAndThePhotoKeepsItsAccent() {
        val accent = Color(ColourCode.accent("cobalt"))
        for ((dark, night) in listOf(false to false, true to false, true to true)) {
            for (tone in BackgroundTone.entries) {
                val c = browserColors(dark, night, accent, tone)
                assertEquals(Color(tone.argb(dark, night)), c.background)
                assertEquals(accent, c.accent)
            }
            val photo = browserColors(dark, night, accent, BackgroundTone.DEFAULT, Color.Red, Color.Cyan, Color.Blue)
            assertEquals(Color.Red, photo.accent)
            assertEquals(if (night) Color.Black else Color.Blue, photo.background)
        }
    }

    @Test fun everyFlickMovesItAndNothingJumps() {
        open()
        enter("Customize")
        val top = row().first
        repeat(3) { flick(-900f); follow(50) }
        val bottom = row().first
        assertTrue("got to the end: $top -> $bottom", bottom < top - 1500f)

        // Flicked back at every moment of the bounce off the end: the page always goes along.
        for (wait in listOf(1, 3, 6, 10, 14, 18, 22, 30)) {
            repeat(2) { flick(-900f); follow(50) }
            flick(-900f); follow(wait)
            flick(700f)
            val at = row().first
            val then = follow(12)
            assertTrue("after $wait frames it stuck at $at: $then", then.last() > at + 400f || then.last() > top - 2f)
            assertTrue("and never back: $at $then", then.zipWithNext().all { (a, b) -> b >= a - 1f } || then.last() > top - 60f)
            // It isn't left stretched in the middle of the page.
            follow(60)
            repeat(3) { flick(-900f); follow(60) }
            assertEquals("the end is where it was", bottom, row().first, 1f)
        }
    }

    @Test fun theEndGivesALittleWithoutAPause() {
        open()
        enter("Customize")
        repeat(2) { flick(-900f); follow(50) }
        // All the way up in one go, into the top.
        flick(900f); flick(900f)
        val path = follow(90)
        val rest = path.last()
        val hit = path.indexOfFirst { it >= rest - 0.5f }
        assertTrue("reached the top while still moving: $path", hit in 1..70)
        val after = path.drop(hit)
        val most = after.max() - rest
        assertTrue("a small bounce, not a lurch: $most", most in 8f..110f)
        assertTrue("without standing still first: $after", after[1] > after[0] + 0.5f || after[0] > rest + 0.5f)
        assertTrue("back at rest: $after", after.takeLast(20).all { kotlin.math.abs(it - rest) < 1f })
        assertTrue("within half a second", after.indexOfLast { kotlin.math.abs(it - rest) > 1.5f } < 32)
    }
}
