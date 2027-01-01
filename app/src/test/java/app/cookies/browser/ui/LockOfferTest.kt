package app.cookies.browser.ui

import android.app.KeyguardManager
import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** The lock is offered once, and only where there's something to lock with. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class LockOfferTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var ctl: BrowserController

    private fun idle(ms: Long = 600) {
        compose.mainClock.autoAdvance = false
        repeat((ms / 100).toInt().coerceAtLeast(1)) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)); compose.mainClock.advanceTimeBy(100) }
    }
    private fun ui(ms: Long = 600, block: () -> Unit) { scenario.onActivity { block() }; idle(ms) }

    private fun start(secured: Boolean) {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        shadowOf(ApplicationProvider.getApplicationContext<Context>().getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(secured)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        scenario.onActivity { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        idle(4_000)
    }

    @After fun close() { runCatching { ctl.settings.lockOffered = false; ctl.settings.appLock = false; scenario.close() } }

    @Test fun offeredOnceThenNeverAgain() {
        start(secured = true)
        compose.onNodeWithText("Lock Cookies?").assertExists()
        compose.onNodeWithText("Not now").performClick(); idle()
        compose.onNodeWithText("Lock Cookies?").assertDoesNotExist()
        assertTrue(ctl.settings.lockOffered); assertFalse(ctl.settings.appLock)
        scenario.recreate()
        scenario.onActivity { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        idle(4_000)
        compose.onNodeWithText("Lock Cookies?").assertDoesNotExist()
    }

    @Test fun notOverAPageNorWithoutAScreenLock() {
        start(secured = false)
        compose.onNodeWithText("Lock Cookies?").assertDoesNotExist()
        assertFalse("it can still be offered later", ctl.settings.lockOffered)
        shadowOf(ctl.activity.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)
        ui { ctl.submit("https://news.example/") }; idle(4_000)
        compose.onNodeWithText("Lock Cookies?").assertDoesNotExist()
        ui { ctl.showHome() }; idle(4_000)
        compose.onNodeWithText("Lock Cookies?").assertExists()
        // The phone's own question comes next: nothing is locked before it's answered.
        compose.onNodeWithText("Lock it").performClick(); idle()
        assertTrue(ctl.settings.lockOffered); assertFalse(ctl.settings.appLock)
    }

    @Test fun whoHasItOnIsntAsked() {
        start(secured = false)
        ui { ctl.settings.appLock = true }
        shadowOf(ctl.activity.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)
        idle(4_000)
        compose.onNodeWithText("Lock Cookies?").assertDoesNotExist()
    }
}
