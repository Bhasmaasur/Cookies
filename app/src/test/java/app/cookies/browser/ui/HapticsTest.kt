package app.cookies.browser.ui

import android.os.Looper
import android.view.HapticFeedbackConstants
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** Haptic feedback across the app: buttons, switches, copying; and none when it's turned off. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class HapticsTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val heard = java.util.Collections.synchronizedList(ArrayList<Buzz>())

    @Before fun listen() { Buzzer.heard = { heard += it } }
    @After fun stop() { Buzzer.heard = null }

    private fun idle(ms: Long = 1000) {
        compose.mainClock.autoAdvance = false
        var left = ms
        while (left > 0) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50)); compose.mainClock.advanceTimeBy(50); left -= 50 }
    }

    @Test fun eachKindHasAFeedbackOnEveryAndroid() {
        for (sdk in listOf(26, 29, 30, 33, 34, 36)) for (k in Buzz.entries) {
            val c = HapticMap.constant(k, sdk)
            assertTrue("$k on $sdk", c >= 0)
        }
        assertEquals(HapticFeedbackConstants.TOGGLE_ON, HapticMap.constant(Buzz.TOGGLE_ON, 34))
        assertEquals(HapticFeedbackConstants.VIRTUAL_KEY, HapticMap.constant(Buzz.TOGGLE_ON, 33))
        assertEquals(HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE, HapticMap.constant(Buzz.THRESHOLD, 34))
        assertEquals(HapticFeedbackConstants.CONFIRM, HapticMap.constant(Buzz.CONFIRM, 30))
        assertEquals(HapticFeedbackConstants.VIRTUAL_KEY, HapticMap.constant(Buzz.CONFIRM, 29))
    }

    @Test fun buttonsAndCopiesAreFeltThroughTheApp() {
        val s = ActivityScenario.launch(MainActivity::class.java)
        idle()
        var c: BrowserController? = null
        s.onActivity { a -> c = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        val ctl = c!!
        heard.clear()
        compose.onNodeWithContentDescription("Menu").performClick()
        idle(500)
        assertEquals("the menu button", listOf(Buzz.TAP), heard.toList())
        s.onActivity { ctl.sheet = null }
        idle(500)
        heard.clear()
        s.onActivity { ctl.copy("https://example.com/") }
        assertEquals(listOf(Buzz.CONFIRM), heard.toList())
        // Turned off in Customize: nothing at all.
        s.onActivity { ctl.settings.haptics = false }
        heard.clear()
        compose.onNodeWithContentDescription("Menu").performClick()
        idle(500)
        s.onActivity { ctl.copy("https://example.com/") }
        assertTrue(heard.isEmpty())
        s.close()
    }
}
