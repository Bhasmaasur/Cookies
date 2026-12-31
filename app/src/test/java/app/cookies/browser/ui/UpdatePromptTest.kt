package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.CookiesApp
import app.cookies.browser.MainActivity
import app.cookies.browser.Screen
import app.cookies.browser.Sheet
import app.cookies.browser.data.Settings
import app.cookies.browser.updates.Release
import app.cookies.browser.updates.UpdateState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** Simulate a fresh release response locally. Never request a real APK during a UI test. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h880dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UpdatePromptTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var ctl: BrowserController

    @After fun close() { if (::scenario.isInitialized) scenario.close() }

    private fun settle() {
        repeat(30) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            compose.mainClock.advanceTimeBy(50)
        }
    }

    private fun launch(enabled: Boolean = true, loading: (BrowserController) -> Unit = {}) {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        val app = RuntimeEnvironment.getApplication() as CookiesApp
        app.settings.checkAppUpdates = enabled
        app.settings.lastAppCheck = System.currentTimeMillis()
        app.settings.cachedUpdate = Release(
            "999.0.0", "https://github.com/Bhasmaasur/Cookies/releases/download/v999.0.0/Cookies-999.0.0.apk",
            120_000_000L, "sha256:" + "a".repeat(64),
        ).cache()
        compose.mainClock.autoAdvance = false
        scenario = ActivityScenario.launch(MainActivity::class.java)
        scenario.onActivity { a ->
            ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController
            loading(ctl)
        }
        settle()
    }

    @Test fun offerOpensByItselfAndLaterSurvivesReopeningWithoutStartingADownload() {
        launch()
        compose.onNodeWithText("Update available").assertExists()
        compose.onNodeWithText("Update").assertExists()
        compose.onNodeWithTag("logo").assertExists()
        compose.onNodeWithText("Later").performClick()
        settle()
        compose.onNodeWithText("Update available").assertDoesNotExist()
        assertTrue(ctl.app.updater.state is UpdateState.Available)
        assertEquals("999.0.0", Settings(ctl.app).deferredUpdateVersion)
        scenario.onActivity { ctl.open(Screen.ABOUT) }
        settle()
        compose.onNodeWithText("Check for updates").performClick()
        settle()
        compose.onNodeWithText("Update available").assertExists()
        compose.onNodeWithText("Later").performClick()
        scenario.onActivity { ctl.closeScreen() }
        settle()
        compose.onNodeWithText("Update available").assertDoesNotExist()
    }

    @Test fun optOutPrivateTabTorAndOverlaysDeferTheOfferUntilNormalBrowsing() {
        launch(enabled = false)
        compose.onNodeWithText("Update available").assertDoesNotExist()
        val normal = requireNotNull(ctl.current)
        scenario.onActivity {
            ctl.newTab(private = true)
            ctl.settings.checkAppUpdates = true
        }
        settle()
        compose.onNodeWithText("Update available").assertDoesNotExist()
        scenario.onActivity {
            ctl.settings.useTor = true
            ctl.selectTab(normal)
        }
        settle()
        compose.onNodeWithText("Update available").assertDoesNotExist()
        scenario.onActivity {
            ctl.settings.useTor = false
            ctl.sheet = Sheet.Menu
        }
        settle()
        compose.onNodeWithText("Update available").assertDoesNotExist()
        scenario.onActivity { ctl.sheet = null }
        settle()
        compose.onNodeWithText("Update available").assertExists()
    }
}
