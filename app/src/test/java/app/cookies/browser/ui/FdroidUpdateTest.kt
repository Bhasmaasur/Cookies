package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.BuildConfig
import app.cookies.browser.CookiesApp
import app.cookies.browser.MainActivity
import app.cookies.browser.Screen
import app.cookies.browser.updates.EngineState
import app.cookies.browser.updates.Release
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** The updater is opt-in when built with -Pfdroid. Skipped in the ordinary build. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h880dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FdroidUpdateTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    private var scenario: ActivityScenario<MainActivity>? = null
    private lateinit var ctl: BrowserController

    @Before fun onlyInFdroidBuilds() = assumeTrue(BuildConfig.FDROID_BUILD)
    @After fun close() { scenario?.close() }

    private fun settle() {
        repeat(30) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            compose.mainClock.advanceTimeBy(50)
        }
    }

    @Test fun nothingIsOfferedUntilTheReaderAgreesToLeaveFdroidsChecks() {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        val app = RuntimeEnvironment.getApplication() as CookiesApp
        assertFalse("Daily checks start off", app.settings.checkAppUpdates)
        app.settings.lastAppCheck = System.currentTimeMillis()
        app.settings.cachedUpdate = Release(
            "99.0.0", "https://github.com/Bhasmaasur/Cookies/releases/download/v99.0.0/Cookies-99.0.0.apk",
            120_000_000L, "sha256:" + "a".repeat(64),
        ).cache()
        compose.mainClock.autoAdvance = false
        scenario = ActivityScenario.launch(MainActivity::class.java).also {
            it.onActivity { a ->
                ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController
            }
        }
        settle()
        compose.onNodeWithText("Update available").assertDoesNotExist()

        scenario!!.onActivity { ctl.open(Screen.ABOUT) }
        settle()
        compose.onNodeWithText("Check for updates").performClick()
        settle()
        compose.onNodeWithText("Check outside F-Droid?").assertExists()
        compose.onNodeWithText("No").performClick()
        settle()
        compose.onNodeWithText("Check outside F-Droid?").assertDoesNotExist()
        compose.onNodeWithText("Update available").assertDoesNotExist()

        compose.onNodeWithText("Check for updates").performClick()
        settle()
        compose.onNodeWithText("Check GitHub").performClick()
        settle()
        compose.onNodeWithText("Update available").assertExists()
        assertFalse("One check doesn't turn on daily checks", app.settings.checkAppUpdates)
    }

    @Test fun newerEnginesNeedAYesToo() {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        val app = RuntimeEnvironment.getApplication() as CookiesApp
        assertFalse("Looking for engines starts off", app.settings.checkEngine)
        compose.mainClock.autoAdvance = false
        scenario = ActivityScenario.launch(MainActivity::class.java).also {
            it.onActivity { a ->
                ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController
            }
        }
        settle()
        scenario!!.onActivity { ctl.open(Screen.DOWNLOAD_SETTINGS) }
        settle()
        for (row in listOf("Check", "Tell me about new versions")) {
            compose.onNodeWithText(row).performScrollTo().performClick()
            settle()
            compose.onNodeWithText("Look outside F-Droid?").assertExists()
            compose.onNodeWithText("No").performClick()
            settle()
            compose.onNodeWithText("Look outside F-Droid?").assertDoesNotExist()
        }
        assertFalse(app.settings.checkEngine)
        assertEquals("Nobody said yes, so nothing was looked up", EngineState.Idle, app.engineUpdater.state)
        compose.onNodeWithText("Tell me about new versions").performClick()
        settle()
        compose.onNodeWithText("Check GitHub").performClick()
        settle()
        assertTrue(app.settings.checkEngine)
    }
}
