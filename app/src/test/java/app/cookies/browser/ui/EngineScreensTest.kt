package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.runtime.MutableState
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.CookiesApp
import app.cookies.browser.MainActivity
import app.cookies.browser.Screen
import app.cookies.browser.downloads.DownloadStatus
import app.cookies.browser.updates.EnginePolicy
import app.cookies.browser.updates.EngineRelease
import app.cookies.browser.updates.EngineState
import app.cookies.browser.updates.EngineUpdater
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** The video engine in Settings, and the offer under a download that it couldn't read. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h880dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EngineScreensTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    private var scenario: ActivityScenario<MainActivity>? = null
    private lateinit var ctl: BrowserController
    private val app get() = RuntimeEnvironment.getApplication() as CookiesApp

    @After fun close() { scenario?.close() }

    private fun settle() {
        repeat(30) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            compose.mainClock.advanceTimeBy(50)
        }
    }

    private fun start(screen: Screen) {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        compose.mainClock.autoAdvance = false
        scenario = ActivityScenario.launch(MainActivity::class.java).also {
            it.onActivity { a ->
                ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController
            }
        }
        settle()
        scenario!!.onActivity { ctl.open(screen) }
        settle()
    }

    @Suppress("UNCHECKED_CAST")
    private fun found(state: EngineState) {
        (EngineUpdater::class.java.getDeclaredField("state\$delegate").apply { isAccessible = true }.get(app.engineUpdater) as MutableState<EngineState>).value = state
        settle()
    }

    @Test fun settingsShowTheEngineAndANewerOne() {
        start(Screen.DOWNLOAD_SETTINGS)
        compose.onNodeWithText("Engine 2026.12.12").performScrollTo().assertExists()
        compose.onNodeWithText("Came with Cookies").assertExists()
        compose.onNodeWithText("Check").assertExists()
        compose.onNodeWithText("Go back to the built-in engine").assertDoesNotExist()
        scenario!!.saveScreen("engine-settings")
        found(EngineState.Available(EngineRelease(EnginePolicy.REGULAR, "2027.01.10")))
        compose.onNodeWithText("Version 2027.01.10 is out · about 3 MB").assertExists()
        compose.onNodeWithText("Update").assertExists()
        scenario!!.saveScreen("engine-newer")
    }

    @Test fun aFailedVideoOffersANewerEngine() {
        val item = app.downloads.enqueueSite("https://www.youtube.com/watch?v=abc", "A video", "v:best", null, -1L)
        start(Screen.DOWNLOADS)
        // Stopped first: this computer has no engine to run, and its own failure would come in between.
        scenario!!.onActivity { app.downloads.pause(item.id) }
        repeat(10) { Thread.sleep(50); shadowOf(Looper.getMainLooper()).idle() }
        scenario!!.onActivity { item.error = "Requested format is not available"; item.engineMayHelp = true; item.status = DownloadStatus.FAILED }
        settle()
        compose.onNodeWithText("Look for a newer engine").assertExists()
        found(EngineState.Available(EngineRelease(EnginePolicy.EARLY, "2027.01.10.1234")))
        compose.onNodeWithText("Update engine and try again").assertExists()
        scenario!!.saveScreen("engine-failed-download")
        found(EngineState.Newest(early = true))
        compose.onNodeWithText("Update engine and try again").assertDoesNotExist()
        // A private video isn't the engine's fault.
        scenario!!.onActivity { item.engineMayHelp = false }
        settle()
        compose.onNodeWithText("You have the newest engine. The site may have changed only just now, so try again tomorrow.").assertDoesNotExist()
    }
}
