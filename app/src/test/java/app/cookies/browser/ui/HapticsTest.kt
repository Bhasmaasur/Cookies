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
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    private val heard = java.util.Collections.synchronizedList(ArrayList<Buzz>())

    @Before fun listen() { Buzzer.heard = { heard += it } }
    @After fun stop() { Buzzer.heard = null }

    private fun idle(ms: Long = 1000) {
        compose.mainClock.autoAdvance = false
        var left = ms
        while (left > 0) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50)); compose.mainClock.advanceTimeBy(50); left -= 50 }
    }

    @Test fun everyEventUsesTheSameSoftPulse() {
        for (sdk in listOf(29, 30, 31, 32, 33)) {
            assertEquals(HapticFeedbackConstants.CLOCK_TICK, HapticMap.softTick(sdk))
        }
        for (sdk in listOf(34, 35, 36, 37)) {
            assertEquals(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK, HapticMap.softTick(sdk))
        }
        var ms = 0L
        val output = mutableListOf<Int>()
        val buzzer = Buzzer({ true }, { output.add(it) }, { ms })
        for (kind in Buzz.entries) {
            buzzer.buzz(kind)
            ms += 150
        }
        assertEquals(List(Buzz.entries.size) { HapticFeedbackConstants.SEGMENT_FREQUENT_TICK }, output)
    }

    @Test fun tabAndSystemFeedbackDoNotStack() {
        val output = mutableListOf<Int>()
        var on = true
        var ms = 0L
        val buzzer = Buzzer({ on }, { output.add(it) }, { ms })
        buzzer.buzz(Buzz.TAP)
        buzzer.buzz(Buzz.CONFIRM)
        ms += 30
        buzzer.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        ms += 30
        buzzer.buzz(Buzz.DRAG_START)
        assertEquals(1, output.size)
        ms += 40
        buzzer.buzz(Buzz.TOGGLE_OFF)
        assertEquals(2, output.size)
        assertEquals(output[0], output[1])
        on = false
        ms += 200
        buzzer.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        buzzer.buzz(Buzz.REJECT)
        assertEquals(2, output.size)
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
