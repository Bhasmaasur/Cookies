package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertIsSelected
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
import app.cookies.browser.ui.theme.browserColors
import app.cookies.browser.ui.theme.Accent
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
    @get:Rule val compose = createEmptyComposeRule()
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
            "Accounts & passwords" to "Passwords", "Security" to "Extra protection",
            "Privacy & Tor" to "Browse through Tor", "Shields" to "Block ads & trackers",
            "Downloads" to "Confirm before downloading", "Library & backup" to "Export settings & bookmarks",
            "About Cookies" to "Check for updates",
        )
        for ((label, item) in folders) {
            compose.onNodeWithText(item).assertDoesNotExist()
            enter(label)
            compose.onNodeWithText(item).assertExists()
            compose.onNodeWithText("Background play").assertDoesNotExist()
            if (label == "Search") compose.onNodeWithText("Connect to sites early").assertExists()
            if (label == "Privacy & Tor") compose.onNodeWithText("Clear browsing data now").assertExists()
            scenario.onActivity { assertTrue(ctl.handleBack()) }
            repeat(60) { frame() }
            assertEquals(Screen.SETTINGS, ctl.topScreen)
        }
    }

    @Test fun accessibleAccentAndBackgroundChoicesAreIndependent() {
        open()
        scenario.onActivity { ctl.settings.themeMode = ThemeMode.LIGHT }
        enter("Customize")
        compose.onNodeWithText("Quotes").assertExists()
        assertEquals(20, Accent.entries.map { it.key }.distinct().size)
        assertEquals(20, Accent.entries.map { it.color }.distinct().size)
        for (accent in Accent.entries) {
            compose.onNodeWithContentDescription(accent.label).assertExists()
            val a = accent.color.luminance()
            val b = onAccentFor(accent.color).luminance()
            assertTrue(accent.label, (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f) >= 4.5f)
        }
        compose.onNodeWithContentDescription("Cobalt").performClick()
        repeat(45) { frame() }
        compose.onNodeWithContentDescription("Cobalt").assertIsSelected()
        assertEquals("cobalt", ctl.settings.accent)
        scenario.saveScreen("accent-colours")
        for (tone in BackgroundTone.entries) {
            compose.onNodeWithContentDescription(tone.label + " background").assertExists()
        }
        compose.onNodeWithContentDescription("Lavender background").performClick()
        repeat(45) { frame() }
        compose.onNodeWithContentDescription("Lavender background").assertIsSelected()
        compose.onNodeWithContentDescription("Cobalt").assertIsSelected()
        assertEquals(BackgroundTone.LAVENDER, ctl.settings.backgroundTone)
        scenario.saveScreen("background-colours")
        compose.onNodeWithContentDescription("Default background").performClick()
        repeat(30) { frame() }
        assertEquals(BackgroundTone.DEFAULT, ctl.settings.backgroundTone)
        assertEquals("cobalt", ctl.settings.accent)
    }

    @Test fun backgroundsAdaptToEachThemeAndKeepTextReadable() {
        val accent = Accent.COBALT
        for ((dark, night) in listOf(false to false, true to false, true to true)) {
            val colors = BackgroundTone.entries.map { browserColors(dark, night, accent, it) }
            assertEquals(10, colors.map { it.background }.distinct().size)
            for (c in colors.drop(1)) {
                assertEquals(accent.color, c.accent)
                for (fg in listOf(c.text, c.textSecondary)) {
                    for (bg in listOf(c.background, c.surface, c.sheet, c.raised)) {
                        val a = fg.luminance()
                        val b = bg.luminance()
                        assertTrue((maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f) >= 4.5f)
                    }
                }
            }
            val photo = browserColors(dark, night, accent, BackgroundTone.MINT, Accent.ROSE.color, Accent.IRIS.color)
            assertEquals(Accent.ROSE.color, photo.accent)
            assertEquals(colors[BackgroundTone.MINT.ordinal].background, photo.background)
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
