package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.Screen
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** The game on its screen: it says how it's played, rolls once you touch it, and ends when nobody jumps. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class GameScreenTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    private fun idle(ms: Long, step: Long = 16) {
        compose.mainClock.autoAdvance = false
        var left = ms
        while (left > 0) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(step)); compose.mainClock.advanceTimeBy(step); left -= step }
    }

    @Test fun itIsPlayed() {
        val s = ActivityScenario.launch(MainActivity::class.java)
        idle(1000, 100)
        var ctl: BrowserController? = null
        s.onActivity { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController; ctl!!.open(Screen.GAME) }
        idle(1000, 100)
        compose.onNodeWithText("Stay down when birds fly high").assertExists()
        val best = ctl!!.settings.gameBest
        val screen = compose.onNodeWithContentDescription("Cookie Roll. Tap to jump")
        screen.performTouchInput { down(center) }
        idle(100)
        compose.onNodeWithText("Stay down when birds fly high").assertDoesNotExist()
        screen.performTouchInput { up() }
        idle(8_000)
        compose.onNodeWithText("Tap to roll again").assertExists()
        assertTrue(ctl!!.settings.gameBest > best)
        s.close()
    }
}
