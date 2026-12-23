package app.cookies.browser.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import app.cookies.browser.ui.theme.CookiesTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The shared pieces every screen is made of give the right feedback. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HapticComponentsTest {
    @get:Rule val compose = createComposeRule()
    private val heard = java.util.Collections.synchronizedList(ArrayList<Buzz>())
    private var on = true

    @Before fun listen() { Buzzer.heard = { heard += it } }
    @After fun stop() { Buzzer.heard = null }

    private fun show() = compose.setContent {
        CookiesTheme(dark = false) {
            CompositionLocalProvider(LocalBuzzer provides remember { Buzzer({ null }, { on }) }) {
                Column {
                    var checked by remember { mutableStateOf(false) }
                    SwitchRow("Switch me", null, checked, { checked = it })
                    RoundIconButton(Icons.Rounded.Close, "Close it", {})
                    Text("A row", Modifier.tap(scaleTo = ROW_PRESS, onLongClick = {}) {})
                    Text("A choice", Modifier.tap(buzz = Buzz.TICK) {})
                }
            }
        }
    }

    @Test fun eachPieceGivesItsKind() {
        show()
        compose.onNodeWithText("Switch me").performClick()
        compose.onNodeWithText("Switch me").performClick()
        compose.onNodeWithContentDescription("Close it").performClick()
        compose.onNodeWithText("A row").performClick()
        compose.onNodeWithText("A row").performTouchInput { longClick() }
        compose.onNodeWithText("A choice").performClick()
        compose.waitForIdle()
        assertEquals(
            listOf(Buzz.TOGGLE_ON, Buzz.TOGGLE_OFF, Buzz.TAP, Buzz.TAP, Buzz.LONG_PRESS, Buzz.TICK),
            heard.toList(),
        )
    }

    @Test fun nothingWhenTurnedOff() {
        on = false
        show()
        compose.onNodeWithText("Switch me").performClick()
        compose.onNodeWithContentDescription("Close it").performClick()
        compose.waitForIdle()
        assertEquals(emptyList<Buzz>(), heard.toList())
    }
}
