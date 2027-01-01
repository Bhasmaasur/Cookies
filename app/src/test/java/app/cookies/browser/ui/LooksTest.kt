package app.cookies.browser.ui

import android.app.Application
import android.util.TypedValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import app.cookies.browser.data.BackgroundTone
import app.cookies.browser.data.ColourCode
import app.cookies.browser.data.ThemeMode
import app.cookies.browser.ui.theme.CookiesColors
import app.cookies.browser.ui.theme.Scene
import app.cookies.browser.ui.theme.accentOf
import app.cookies.browser.ui.theme.browserColors
import app.cookies.browser.ui.theme.contrast
import app.cookies.browser.ui.theme.lookTile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Every icon's look: its own, easy to read in every theme, and a scene that can be drawn on any screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LooksTest {
    private val themes = listOf(false to false, true to false, true to true)
    private fun colours(icon: CookieIcon, dark: Boolean, night: Boolean): CookiesColors =
        browserColors(dark, night, accentOf(ColourCode.DEFAULT_ACCENT, icon.look, dark), BackgroundTone.DEFAULT, look = icon.look)

    @Test fun everyIconHasALookOfItsOwn() {
        assertNull("the first icon wears the app's own colours", CookieIcon.Classic.look)
        val looks = CookieIcon.entries.filter { it != CookieIcon.Classic }.associateWith { it.look }
        looks.forEach { (icon, look) -> assertNotNull(icon.name, look) }
        assertEquals("no two are the same", looks.size, looks.values.map { Triple(it!!.accent, it.second, it.scene) }.toSet().size)
        assertTrue(looks.values.none { it!!.scene == Scene.NONE })
        assertEquals("every scene belongs to some icon", Scene.entries.toSet() - Scene.NONE, looks.values.map { it!!.scene }.toSet())
    }

    @Test fun everyLookIsEasyToReadInEveryTheme() {
        for (icon in CookieIcon.entries) for ((dark, night) in themes) {
            val c = colours(icon, dark, night)
            val at = "${icon.name}, dark $dark, night $night"
            assertEquals(at, dark, c.isDark)
            for (ground in listOf(c.background, c.surface, c.raised, c.sheet)) {
                for (word in listOf(c.text, c.textSecondary, c.textTertiary, c.accentStrong, c.danger)) assertTrue("$at: $word on $ground", contrast(word, ground) >= 4.45f)
                assertTrue("$at: a switch shows on $ground", contrast(c.mark, ground) >= 1.6f)
            }
            assertTrue("$at: the words on a button", contrast(c.onMark, c.mark) >= 3f)
            assertTrue("$at: the words on the accent", contrast(c.onAccent, c.accent) >= 3f)
            val second = c.second
            if (icon == CookieIcon.Classic) assertNull(second) else for (kind in 0..5) assertTrue("$at: tile $kind", contrast(lookTile(c.accent, second!!, kind), Color.White) >= 2.7f)
            if (night) assertEquals("$at: Night stays black", Color.Black, c.background)
            else if (icon != CookieIcon.Classic) assertNotEquals("$at: has its own ground", colours(CookieIcon.Classic, dark, false).background, c.background)
        }
    }

    @Test fun ownColoursGoBeforeALook() {
        val look = requireNotNull(CookieIcon.Ocean.look)
        val mixed = browserColors(false, false, accentOf("#AA2200", look, false), BackgroundTone.DEFAULT, look = look)
        assertEquals(Color(0xFFAA2200), mixed.accent)
        assertNull("the tiles go back to their usual colours beside another accent", mixed.second)
        assertEquals("the pages keep the look", colours(CookieIcon.Ocean, false, false).background, mixed.background)
        assertEquals(Color(0xFFFFEEDD), browserColors(false, false, look.accent, BackgroundTone.DEFAULT, customBackground = Color(0xFFFFEEDD), look = look).background)
        assertEquals(Color.Red, browserColors(false, false, look.accent, BackgroundTone.DEFAULT, photoAccent = Color.Red, photoTint = Color.Blue, look = look).accent)
    }

    @Test fun everySceneCanBeDrawnOnAnyScreen() {
        // A phone, one on its side, a tablet, a tab's small preview, and a sliver.
        val screens = listOf(Triple(1080f, 2400f, 2.75f), Triple(2400f, 1080f, 2.75f), Triple(2560f, 1600f, 2f), Triple(420f, 560f, 2.75f), Triple(30f, 4f, 3f))
        for (scene in Scene.entries) for ((w, h, density) in screens) for (dark in listOf(false, true)) {
            val layers = ScenePainter(w, h, density, Color(0xFFE23D68), Color(0xFFFF9DB4), dark).paint(scene)
            if (h > 100f) assertEquals("$scene on $w x $h", scene == Scene.NONE, layers.all { it.path.isEmpty })
            assertTrue("$scene stays light to draw: ${layers.size}", layers.size <= 90)
            for (layer in layers) {
                val b = layer.path.getBounds()
                assertTrue("$scene on $w x $h: $b", listOf(b.left, b.top, b.right, b.bottom).all { it.isFinite() && abs(it) < 20_000f })
                assertTrue("$scene is faint", layer.color.alpha <= 0.95f)
            }
        }
    }

    /** The logo's look is a sky: with the sun by day, and at night with stars. (It has no moon: the Earth is on the page, or the cookie.) */
    @Test fun theLogosSkyIsAnotherOneAtNight() {
        val look = requireNotNull(CookieIcon.STANDARD.look)
        assertEquals(Scene.SKY, look.scene)
        fun sky(dark: Boolean) = ScenePainter(1080f, 2400f, 2.75f, look.accent(dark), look.second, dark).paint(Scene.SKY)
        assertNotEquals(sky(false).map { it.path.getBounds() }, sky(true).map { it.path.getBounds() })
        val sun = sky(false).filter { it.color.copy(alpha = 1f) == Color.White }.map { it.path.getBounds() }.filter { abs(it.width - it.height) < 1f }.minBy { it.width }
        assertTrue("clear of the address bar at the top: $sun", sun.top > 2400f * 0.14f && sun.right < 1080f)
    }

    /** One shape for the logo wherever it's plain: in the status bar, in the settings and on the page for a blocked site. */
    @Test fun thePlainLogoIsTheSameEverywhere() {
        val drawing = java.io.File("src/main/res/drawable/cookies_notification.xml").readText()
        assertEquals("run tools/icons/interface.py", Regex("pathData=\"([^\"]+)\"").find(drawing)!!.groupValues[1], app.cookies.browser.ui.icons.LOGO_PATH)
        assertTrue("its bite, and five holes", app.cookies.browser.ui.icons.LOGO_PATH.count { it == 'M' } == 6)
    }

    /** The launch screen is drawn by the system from styles that tools/icons/splash.py writes. */
    @Test fun theLaunchScreenHasTheColourOfTheFirstPage() {
        val context = RuntimeEnvironment.getApplication()
        for (icon in CookieIcon.entries) if (icon.look != null) for ((theme, dark) in listOf("Light" to false, "Dark" to true, "System" to false)) {
            val style = context.resources.getIdentifier("Cookies.Splash.$theme.${icon.name}", "style", context.packageName)
            assertNotEquals("${icon.name} $theme", 0, style)
            val value = TypedValue()
            assertTrue(context.resources.newTheme().apply { applyStyle(style, true) }.resolveAttribute(android.R.attr.windowSplashScreenBackground, value, true))
            val page = colours(icon, dark, false).background.toArgb()
            for (shift in listOf(0, 8, 16)) assertTrue("${icon.name} $theme: run tools/icons/splash.py", abs((value.data shr shift and 0xFF) - (page shr shift and 0xFF)) <= 1)
        }
    }

    /** What Android is told to show while Cookies starts: black only in the Night theme, and never a style that isn't there. */
    @Test fun onlyNightStartsBlack() {
        val context = RuntimeEnvironment.getApplication()
        for (icon in CookieIcon.entries) for (mode in ThemeMode.entries) {
            val style = launchTheme(context, mode, icon)
            val at = "${icon.name} $mode"
            val theme = context.resources.newTheme().apply { applyStyle(style, true) }
            val value = TypedValue()
            assertTrue(theme.resolveAttribute(android.R.attr.windowSplashScreenBackground, value, true))
            assertEquals(at, mode == ThemeMode.NIGHT, value.data == android.graphics.Color.BLACK)
            val window = TypedValue()
            assertTrue(theme.resolveAttribute(android.R.attr.windowBackground, window, true))
            assertEquals("$at: the window behind it has the same colour", value.data, window.data)
            assertEquals("$at: a light page starts light", mode == ThemeMode.LIGHT || mode == ThemeMode.SYSTEM, Color(value.data).luminance() > 0.5f)
            val clock = TypedValue()
            theme.resolveAttribute(android.R.attr.windowLightStatusBar, clock, true)
            assertEquals("$at: the clock can be read", mode == ThemeMode.LIGHT || mode == ThemeMode.SYSTEM, clock.data != 0)
        }
    }

    /** Android may still have this name from 2.1.0 and before, while the theme is Light. It must lead nowhere. */
    @Test fun theOldNightNameIsGone() {
        val context = RuntimeEnvironment.getApplication()
        assertEquals(0, context.resources.getIdentifier("Cookies.Splash.Night", "style", context.packageName))
    }
}
