package app.cookies.browser.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.os.SystemClock
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.staticCompositionLocalOf

/** Interaction events. Every event requests the same soft pulse. */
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

internal object HapticMap {
    // Prefer silence over a heavy fallback on phones without the delicate tick.
    fun softTick(sdk: Int = Build.VERSION.SDK_INT): Int =
        if (sdk >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK
}

/** One output for gesture handlers, controls and Compose's automatic long-press feedback. */
class Buzzer(
    private val enabled: () -> Boolean,
    private val deliver: (Int) -> Unit,
    private val uptime: () -> Long = SystemClock::uptimeMillis,
) : HapticFeedback {
    private var lastPulse: Long? = null

    fun buzz(kind: Buzz) {
        if (!enabled()) return
        heard?.invoke(kind)
        pulse()
    }

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        if (enabled()) pulse()
    }

    // A single gesture can trigger a button, a system long press, and a tab action in one frame.
    @Synchronized
    private fun pulse() {
        val now = uptime()
        val last = lastPulse
        if (last != null && now - last in 0L until 100L) return
        lastPulse = now
        runCatching { deliver(HapticMap.softTick()) }
    }

    companion object {
        /** Lets UI tests observe intent independently of physical pulse coalescing. */
        @VisibleForTesting @Volatile var heard: ((Buzz) -> Unit)? = null

        val Off = Buzzer({ false }, {})
    }
}

/** The app's [Buzzer], for anything drawn inside it. */
val LocalBuzzer = staticCompositionLocalOf { Buzzer.Off }
