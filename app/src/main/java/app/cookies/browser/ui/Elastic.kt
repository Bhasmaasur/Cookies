package app.cookies.browser.ui

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Velocity
import app.cookies.browser.ui.theme.Cookies
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * How everything that scrolls in Cookies behaves at its ends: pulled past one, it stretches like
 * rubber, held at that edge, ever harder the further you pull, and springs back when you let go. A
 * fling that runs into an end bounces off it.
 *
 * Android has a stretch of its own, but only since Android 12, and Compose uses it only where there's
 * more than fits on the screen: the home page, a short list or an empty screen sat there like a
 * picture. This one is the same everywhere. It takes what the scrolling didn't use, so Android's
 * own never adds to it.
 */
internal class Elastic(
    private val vertical: Boolean,
    /** Stretches when pulled past its start (top or left). Off in bottom sheets: pulling there closes them. */
    private val atStart: Boolean,
    private val scope: CoroutineScope,
) : NestedScrollConnection {
    /** The size of the area along its scrolling direction, px. */
    var extent = 0

    /** How far it's stretched, px: above 0 held at its start (pulled down or right), below 0 at its end. */
    var stretch by mutableFloatStateOf(0f)
        private set

    /**
     * A finger is what's keeping it stretched. Otherwise it's on its way back by itself, and that
     * never holds up anything: scroll the other way meanwhile, and the page goes at once.
     */
    internal var held = false
        private set
    private var speed = 0f
    private var bounce: Job? = null
    private var letGo: Job? = null
    private var touched = false

    private val limit: Float get() = extent * MOST

    /** What's shown for a pull of [raw] px of finger travel, and back. */
    internal fun shown(raw: Float): Float = if (limit <= 0f) 0f else raw.sign * limit * (1f - exp(-GRIP * abs(raw) / limit))
    internal fun raw(shown: Float): Float = if (limit <= 0f) 0f else -shown.sign * limit / GRIP * ln(1f - (abs(shown) / limit).coerceAtMost(0.999f))

    private fun Offset.along() = if (vertical) y else x
    private fun Velocity.along() = if (vertical) y else x
    private fun offset(v: Float) = if (vertical) Offset(0f, v) else Offset(v, 0f)
    private fun velocity(v: Float) = if (vertical) Velocity(0f, v) else Velocity(v, 0f)
    private fun allowed(delta: Float) = delta < 0f || atStart

    /** The finger goes back: the stretch it made gives way before anything scrolls. */
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val d = available.along()
        if (source != NestedScrollSource.UserInput || !held || d == 0f || d.sign == stretch.sign) return Offset.Zero
        val from = raw(stretch)
        val to = from + d
        if (to.sign == from.sign) { stretch = shown(to); return offset(d) }
        stretch = 0f; held = false
        return offset(-from)
    }

    /** What the scrolling left over: nothing more to show that way. */
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        val d = available.along()
        if (d == 0f || limit <= 0f || !allowed(d)) return Offset.Zero
        if (source != NestedScrollSource.UserInput) {
            // The last bit of a fling that just hit the end: on into the stretch without a pause.
            // (How fast it was going follows in onPostFling.)
            if (!held && !touched && bounce?.isActive != true) { stretch = shown(d * 0.3f); springBack(0f) }
            return Offset.Zero
        }
        held = true; speed = 0f
        stretch = shown(raw(stretch) + d)
        // A mouse wheel or a keyboard never "lets go".
        if (!touched) letGoSoon(120)
        return offset(d)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!held) return Velocity.Zero
        val v = available.along()
        springBack(0f)
        // Flung back the way it came: the page goes too. Flung further out: there's nowhere to go.
        return if (stretch != 0f && v.sign == stretch.sign) velocity(v) else Velocity.Zero
    }

    /** A fling ran into the end with this much speed left. */
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        val v = available.along()
        if (abs(v) < 50f || limit <= 0f || !allowed(v)) return Velocity.Zero
        if (!held) springBack((v * 0.2f).coerceIn(-extent * BOUNCE, extent * BOUNCE))
        return velocity(v)
    }

    /** A finger went down or the last one went up. */
    fun touch(down: Boolean) {
        touched = down
        // Normally the scrolling says when it ends (see onPreFling); a touch Android took away may not.
        if (down) letGo?.cancel() else if (held) letGoSoon(60)
    }

    private fun letGoSoon(ms: Long) {
        letGo?.cancel()
        letGo = scope.launch { delay(ms); if (!touched && held) springBack(0f) }
    }

    /** Back to rest on a spring, starting at [v] px/s; taken over at once by a finger that pulls again. */
    private fun springBack(v: Float) {
        held = false
        speed = v
        if (bounce?.isActive == true) return // already on its way: it goes on with the new speed
        bounce = scope.launch {
            var last = 0L
            while (!held && (abs(stretch) > 0.5f || abs(speed) > 20f)) withFrameNanos { t ->
                // The first frame moves too: a stop of even one is seen as a hitch.
                var left = if (last == 0L) 0.008f else ((t - last) / 1e9f).coerceIn(0f, 0.05f)
                last = t
                var x = stretch
                while (left > 0f && !held) {
                    val dt = minOf(left, 0.002f)
                    speed += (-STIFF * x - DAMP * speed) * dt
                    x += speed * dt
                    left -= dt
                }
                if (!held) stretch = x.coerceIn(-limit, limit)
            }
            if (!held) { stretch = 0f; speed = 0f }
        }
    }

    companion object {
        /** The most it ever stretches, as a part of its size. */
        const val MOST = 0.09f
        /** How closely the far end follows the finger at first. */
        const val GRIP = 0.55f
        /** The most speed a fling brings into the stretch, sizes per second: about 3% of stretch. */
        const val BOUNCE = 1.15f
        /** The spring: back within a third of a second, a touch past rest. */
        private const val STIFF = 300f
        private const val DAMP = 25f
    }
}

/**
 * Makes what follows (verticalScroll, a lazy list…) elastic at its ends, see [Elastic]. Put it before
 * the scrolling modifier, or on the list itself. Off with Reduce motion.
 */
@Composable
fun Modifier.elastic(vertical: Boolean = true, atStart: Boolean = true): Modifier {
    if (Cookies.reduceMotion) return this
    val scope = rememberCoroutineScope()
    val e = remember(vertical, atStart) { Elastic(vertical, atStart, scope) }
    return this
        .onSizeChanged { e.extent = if (vertical) it.height else it.width }
        .pointerInput(e) {
            // Only watches; the touch goes on as if nothing were here.
            awaitPointerEventScope {
                var down = false
                while (true) {
                    val now = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
                    if (now != down) { down = now; e.touch(now) }
                }
            }
        }
        .drawWithContent {
            // Stretched, it's cut off where it ends; at rest nothing is cut that wasn't (shadows at the sides).
            if (e.stretch == 0f) drawContent()
            else if (vertical) clipRect(left = -size.width, right = size.width * 2) { this@drawWithContent.drawContent() }
            else clipRect(top = -size.height, bottom = size.height * 2) { this@drawWithContent.drawContent() }
        }
        .nestedScroll(e)
        .graphicsLayer {
            val s = e.stretch
            if (s != 0f && e.extent > 0) {
                // Drawn once and stretched as a picture, as Android does it: text drawn anew at every
                // step of the way trembles, and costs frames just when things move fastest.
                compositingStrategy = CompositingStrategy.Offscreen
                val k = 1f + abs(s) / e.extent
                val held = if (s > 0f) 0f else 1f
                if (vertical) { scaleY = k; transformOrigin = TransformOrigin(0.5f, held) }
                else { scaleX = k; transformOrigin = TransformOrigin(held, 0.5f) }
            }
        }
}

/** [elastic] for something that doesn't scroll at all: an empty list's note. */
@Composable
fun Modifier.elasticArea(): Modifier =
    if (Cookies.reduceMotion) this else elastic().scrollable(rememberScrollableState { 0f }, Orientation.Vertical)
