package app.cookies.browser.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.staticCompositionLocalOf

/** The kinds of haptic feedback Cookies gives, named by what happened rather than by how it feels. */
enum class Buzz {
    /** A button, a row, an icon. */
    TAP,
    /** Something small changed under your finger (a step, a choice in a list). */
    TICK,
    TOGGLE_ON,
    TOGGLE_OFF,
    LONG_PRESS,
    /** Something was done: a tab closed, a reload started, a file saved, text copied. */
    CONFIRM,
    /** Something couldn't be done. */
    REJECT,
    /** A gesture went far enough to count (pull to refresh, swipe to close): let go now and it happens. */
    THRESHOLD,
    /** …and back under it again: letting go now does nothing. */
    THRESHOLD_BACK,
    /** A tab was picked up to be moved. */
    DRAG_START,
    /** One step of a slider. */
    SEGMENT,
}

object HapticMap {
    /**
     * The Android feedback for [kind]. Newer Android versions have a feedback made for each of these
     * (toggles and gesture thresholds since Android 14, confirm and reject since 11); older ones get
     * the nearest one they have, so every kind is felt everywhere.
     */
    fun constant(kind: Buzz, sdk: Int = Build.VERSION.SDK_INT): Int = when (kind) {
        Buzz.TAP -> HapticFeedbackConstants.VIRTUAL_KEY
        Buzz.TICK -> HapticFeedbackConstants.CLOCK_TICK
        Buzz.TOGGLE_ON -> if (sdk >= 34) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.VIRTUAL_KEY
        Buzz.TOGGLE_OFF -> if (sdk >= 34) HapticFeedbackConstants.TOGGLE_OFF else HapticFeedbackConstants.CLOCK_TICK
        Buzz.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
        Buzz.CONFIRM -> if (sdk >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
        Buzz.REJECT -> if (sdk >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
        Buzz.THRESHOLD -> if (sdk >= 34) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE else HapticFeedbackConstants.VIRTUAL_KEY
        Buzz.THRESHOLD_BACK -> if (sdk >= 34) HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE else HapticFeedbackConstants.CLOCK_TICK
        Buzz.DRAG_START -> if (sdk >= 34) HapticFeedbackConstants.DRAG_START else HapticFeedbackConstants.LONG_PRESS
        Buzz.SEGMENT -> if (sdk >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK
    }
}

/**
 * Gives haptic feedback through the app's window, when Customize → Haptic feedback is on. It goes
 * through Android's own haptics, so it also follows the phone's "Touch feedback" setting.
 */
class Buzzer(private val view: () -> View?, private val enabled: () -> Boolean) {
    fun buzz(kind: Buzz) {
        if (!enabled()) return
        heard?.invoke(kind)
        runCatching { view()?.performHapticFeedback(HapticMap.constant(kind)) }
    }

    companion object {
        /** Tests listen here for the feedback the app gave. */
        @VisibleForTesting @Volatile var heard: ((Buzz) -> Unit)? = null

        val Off = Buzzer({ null }, { false })
    }
}

/** The app's [Buzzer], for anything drawn inside it. */
val LocalBuzzer = staticCompositionLocalOf { Buzzer.Off }
