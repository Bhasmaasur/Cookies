package app.cookies.browser.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.cookies.browser.ui.theme.Cookies
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Which side of the Earth is in front: [lat] and [lon] are the place in the middle. */
internal class Turn(start: Place = homeSide()) {
    var lat by mutableFloatStateOf(start.lat)
        private set
    var lon by mutableFloatStateOf(start.lon)
        private set
    private var gliding: Job? = null

    /** A finger went [way] px over an Earth of radius [r]: what's under it goes along. */
    fun move(way: Offset, r: Float) {
        val degrees = (180 / PI).toFloat() / r.coerceAtLeast(1f)
        // Near a pole the circles round it are small, and it takes more of a turn to go as far.
        lon = wrapped(lon - way.x * degrees / cos(lat * PI.toFloat() / 180f).coerceAtLeast(0.45f))
        lat = (lat + way.y * degrees).coerceIn(-85f, 85f)
    }

    fun stop() { gliding?.cancel(); gliding = null }

    /** Let go at [speed] px a second, it turns on for a moment and comes to rest. */
    fun glide(scope: CoroutineScope, speed: Offset, r: Float) {
        val fast = speed.getDistance()
        if (!fast.isFinite() || fast < r * 0.3f) return
        val way = speed / fast
        gliding = scope.launch {
            var gone = 0f
            AnimationState(0f, fast.coerceAtMost(r * 10f)).animateDecay(exponentialDecay(frictionMultiplier = 0.55f, absVelocityThreshold = r * 0.04f)) {
                move(way * (value - gone), r)
                gone = value
            }
        }
    }
}

/**
 * The Earth on the home page. A finger turns it. It's all in one colour, the one of the look in use, and day and night are
 * where they are on the real one: [now] is asked once a minute, while it's on the screen.
 *
 * It stands still until it's touched. (See [breath]: what moved on the home page all the time kept the phone busy and warm.)
 */
@Composable
internal fun Globe(
    size: Dp,
    modifier: Modifier = Modifier,
    turn: Turn = remember { Turn() },
    /** Off where it's only a picture of the home page. */
    turns: Boolean = true,
    /** Over a photo there's a shadow in place of the glow. */
    onPhoto: Boolean = false,
    /** Degrees it still has to go while the page opens. */
    swing: () -> Float = { 0f },
    now: () -> Long = System::currentTimeMillis,
) {
    val c = Cookies.colors
    val context = LocalContext.current
    val still = Cookies.reduceMotion
    val painter = remember(c.mark, c.isDark) { GlobePainter(Earth.of(context), c.mark, c.isDark) }
    val time = minuteByMinute(now)
    val glow = breath(!onPhoto)
    val warm = c.accent
    Box(modifier.size(size).semantics { contentDescription = "Earth, with day and night as they are now"; role = Role.Image }) {
        // On its own, so the Earth isn't drawn again for it.
        Spacer(Modifier.fillMaxSize().graphicsLayer().drawBehind {
            val r = this.size.minDimension / 2
            val g = glow.floatValue
            if (g > 0f) drawCircle(Brush.radialGradient(0.55f to warm.copy(alpha = g * 1.25f), 1f to Color.Transparent, center = center, radius = r * 1.5f), radius = r * 1.5f)
            if (onPhoto || !c.isDark) {
                val low = center + Offset(0f, r * 0.09f)
                drawCircle(Brush.radialGradient(0.80f to painter.shade.copy(alpha = if (onPhoto) 0.42f else 0.30f), 1f to Color.Transparent, center = low, radius = r * 1.17f), radius = r * 1.17f, center = low)
            }
        })
        Spacer(Modifier.fillMaxSize().graphicsLayer().then(if (turns) Modifier.turnedByAFinger(turn, still) else Modifier).drawBehind {
            drawIntoCanvas { painter.paint(it.nativeCanvas, center.x, center.y, this.size.minDimension / 2, turn.lat, turn.lon + swing(), sunAt(time.longValue)) }
        })
    }
}

/** The time, looked at again as each minute begins. Not while Cookies is out of sight, and at once when it's back. */
@Composable
private fun minuteByMinute(now: () -> Long): LongState {
    val owner = LocalLifecycleOwner.current
    val time = remember(now) { mutableLongStateOf(now()) }
    LaunchedEffect(owner, now) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                time.longValue = now()
                delay((60_000L - time.longValue % 60_000L).coerceAtLeast(1_000L))
            }
        }
    }
    return time
}

/** Only the round Earth itself takes the finger. Beside it the page scrolls as ever. */
private fun Modifier.turnedByAFinger(turn: Turn, still: Boolean) = pointerInput(turn, still) {
    coroutineScope {
        awaitEachGesture {
            val down = awaitFirstDown()
            val r = size.width / 2f
            if (hypot(down.position.x - r, down.position.y - size.height / 2f) > r) return@awaitEachGesture
            turn.stop()
            val speed = VelocityTracker().apply { addPointerInputChange(down) }
            val moved = awaitTouchSlopOrCancellation(down.id) { change, over ->
                change.consume()
                speed.addPointerInputChange(change)
                turn.move(over, r)
            } ?: return@awaitEachGesture
            val letGo = drag(moved.id) {
                speed.addPointerInputChange(it)
                turn.move(it.positionChange(), r)
                it.consume()
            }
            if (letGo && !still) turn.glide(this@coroutineScope, speed.calculateVelocity().let { Offset(it.x, it.y) }, r)
        }
    }
}

/** [colour] as light as [lightness] says (0 black, 1 white), with [much] of its colour, or as much of it as a screen can show. */
internal fun tone(colour: Color, lightness: Float, much: Float): Color {
    val (_, a, b) = colour.convert(ColorSpaces.Oklab)
    val depth = hypot(a, b)
    var k = if (depth < 0.004f) 0f else depth.coerceAtMost(0.17f) * much / depth
    repeat(40) {
        val shown = Color(lightness, a * k, b * k, 1f, ColorSpaces.Oklab).convert(ColorSpaces.Srgb)
        val (l2, a2, b2) = shown.convert(ColorSpaces.Oklab)
        if (hypot(hypot(l2 - lightness, a2 - a * k), b2 - b * k) < 0.012f) return shown
        k *= 0.93f
    }
    return Color(lightness, 0f, 0f, 1f, ColorSpaces.Oklab).convert(ColorSpaces.Srgb)
}

private fun smooth(from: Float, to: Float, v: Float): Float {
    val t = ((v - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun sine(degrees: Float) = sin(degrees * PI.toFloat() / 180f)

/**
 * Draws the Earth in shades of [mark]: the sea as a ball with its day, its dusk and its night, and the land as dots that lie
 * on it and go round with it. By day the land is nearly white. At night it's just to be seen, and the cities are lit.
 *
 * It's light to draw while it turns: the ball is a small picture made larger (nothing on it is sharp but its edge), and dots
 * of one size and colour are painted in one go.
 */
internal class GlobePainter(private val earth: Earth, mark: Color, dark: Boolean) {
    /** The colour of its shadow. */
    val shade = tone(mark, 0.28f, 0.6f)

    // The sea and the air above its edge, from midnight (0) over the edge of the day to noon ([STEPS] - 1).
    private val sea = FloatArray(STEPS * 3)
    private val air = FloatArray(STEPS * 3)
    private val edge = FloatArray(FINE * FINE)
    private val across = FloatArray(FINE * FINE)
    private val up = FloatArray(FINE * FINE)
    private val near = FloatArray(FINE * FINE)
    private val pixels = IntArray(FINE * FINE)

    // The land: three kinds of dots (see Earth.lights), each in LEVELS from night to day.
    private val inks = IntArray(3 * LEVELS)
    private val sizes = FloatArray(3 * LEVELS)
    private val look = ByteArray(earth.size)
    private var litBy: Place? = null
    private val kind = ShortArray(earth.size)
    private val counts = IntArray(3 * LEVELS * DEPTHS + 1)
    private val at = FloatArray(earth.size * 2)
    private val points = FloatArray(earth.size * 2)

    private val ball = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val place = Matrix()

    init {
        val night = tone(mark, if (dark) 0.235f else 0.30f, 0.45f)
        // A light colour, such as a yellow, keeps its light: darker it would be another colour. Only so far that the land stands out.
        val own = mark.convert(ColorSpaces.Oklab).red.coerceIn(0.58f, 0.67f)
        val dusk = tone(mark, own, 0.95f)
        val noon = tone(mark, own + 0.11f, 0.95f)
        val sky = tone(mark, 0.93f, 0.5f)
        for (i in 0 until STEPS) {
            val height = i * 2f / (STEPS - 1) - 1f // the sine of how high the sun stands
            val day = smooth(sine(-9f), sine(9f), height)
            val high = Math.pow(height.coerceAtLeast(0f).toDouble(), 0.8).toFloat()
            val haze = 0.55f * (0.18f + 0.82f * day)
            for (part in 0..2) {
                fun of(c: Color) = when (part) { 0 -> c.red; 1 -> c.green; else -> c.blue } * 255f
                val lit = of(dusk) + (of(noon) - of(dusk)) * high
                val water = of(night) + (lit - of(night)) * day
                sea[i * 3 + part] = water
                air[i * 3 + part] = water + (of(sky) - water) * haze
            }
        }
        for (j in 0 until FINE) for (i in 0 until FINE) {
            val n = j * FINE + i
            val px = ((i + 0.5f) * 2f / FINE - 1f) * ROOM
            val py = (1f - (j + 0.5f) * 2f / FINE) * ROOM
            val far = hypot(px, py)
            // What lies outside goes on as at the edge: the picture is cut to a circle when it's drawn.
            val k = if (far > 1f) 1f / far else 1f
            across[n] = px * k; up[n] = py * k; near[n] = sqrt((1f - far * far).coerceAtLeast(0f))
            edge[n] = smooth(0.80f, 1f, far)
        }
        val landByDay = tone(mark, 0.985f, 0.10f)
        val landAtNight = tone(mark, if (dark) 0.43f else 0.47f, 0.6f)
        val city = tone(mark, 0.97f, 0.35f)
        for (level in 0 until LEVELS) {
            val day = level / (LEVELS - 1f)
            val land = lerp(landAtNight, landByDay, day)
            val lamps = (1f - day / 0.6f).coerceIn(0f, 1f)
            for (light in 0..2) {
                inks[light * LEVELS + level] = lerp(land, city, lamps * light / 2f).toArgb()
                sizes[light * LEVELS + level] = (0.60f + 0.20f * day).let { it + (0.84f - it) * lamps * light / 2f }
            }
        }
    }

    /** Draws it round ([cx], [cy]) with the radius [r]: the place [lat], [lon] in the middle, lit by a sun that's overhead at [sun]. */
    fun paint(canvas: Canvas, cx: Float, cy: Float, r: Float, lat: Float, lon: Float, sun: Place) {
        if (r < 1f) return
        val sinLon = sine(lon); val cosLon = sine(lon + 90f)
        val sinLat = sine(lat); val cosLat = sine(lat + 90f)
        val sx = sine(sun.lat + 90f) * sine(sun.lon); val sy = sine(sun.lat); val sz = sine(sun.lat + 90f) * sine(sun.lon + 90f)
        if (sun != litBy) {
            for (i in 0 until earth.size) {
                val day = smooth(sine(-8f), sine(5f), earth.x[i] * sx + earth.y[i] * sy + earth.z[i] * sz)
                look[i] = (earth.lights[i] * LEVELS + (day * (LEVELS - 1)).roundToInt()).toByte()
            }
            litBy = sun
        }

        // The ball. The sun, as seen from here: to the right, up, and towards us.
        val away = sinLon * sx + cosLon * sz
        val right = cosLon * sx - sinLon * sz
        val above = cosLat * sy - sinLat * away
        val toUs = sinLat * sy + cosLat * away
        for (n in pixels.indices) {
            val height = across[n] * right + up[n] * above + near[n] * toUs
            val i = ((height + 1f) * 0.5f * (STEPS - 1) + 0.5f).toInt().coerceIn(0, STEPS - 1) * 3
            val e = edge[n]
            val red = sea[i] + (air[i] - sea[i]) * e
            val green = sea[i + 1] + (air[i + 1] - sea[i + 1]) * e
            val blue = sea[i + 2] + (air[i + 2] - sea[i + 2]) * e
            pixels[n] = (0xFF shl 24) or ((red + 0.5f).toInt() shl 16) or ((green + 0.5f).toInt() shl 8) or (blue + 0.5f).toInt()
        }
        // A new one each time: the graphics chip may still be at work with the last.
        val picture = Bitmap.createBitmap(pixels, FINE, FINE, Bitmap.Config.ARGB_8888)
        val whole = r * 2f * ROOM / FINE
        place.setScale(whole, whole)
        place.postTranslate(cx - r * ROOM, cy - r * ROOM)
        ball.shader = BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(place) }
        canvas.drawCircle(cx, cy, r, ball)

        // The land on this side of it, sorted by how it looks.
        counts.fill(0)
        for (i in 0 until earth.size) {
            val x = earth.x[i]; val y = earth.y[i]; val z = earth.z[i]
            val back = sinLon * x + cosLon * z
            val front = sinLat * y + cosLat * back
            if (front < 0.04f) { kind[i] = -1; continue }
            at[i * 2] = cx + (cosLon * x - sinLon * z) * r * 0.99f
            at[i * 2 + 1] = cy - (cosLat * y - sinLat * back) * r * 0.99f
            val k = look[i] * DEPTHS + (front / DEEP * DEPTHS).toInt().coerceAtMost(DEPTHS - 1)
            kind[i] = k.toShort()
            counts[k + 1]++
        }
        for (k in 1 until counts.size) counts[k] += counts[k - 1]
        val last = counts[counts.size - 1]
        // Each goes to the end of its kind, so that counts[k] ends up where kind k ends.
        for (i in 0 until earth.size) {
            val k = kind[i].toInt()
            if (k < 0) continue
            val to = counts[k]++
            points[to * 2] = at[i * 2]; points[to * 2 + 1] = at[i * 2 + 1]
        }
        var from = 0
        val apart = earth.apart * r
        for (k in 0 until counts.size - 1) {
            val to = counts[k]
            if (to > from) {
                // Towards the edge they're seen at a slant: smaller and fainter.
                val front = ((k % DEPTHS) + 0.5f) / DEPTHS * DEEP
                val ink = inks[k / DEPTHS]
                dot.color = (ink and 0xFFFFFF) or ((255 * (0.25f + front * 2.2f).coerceAtMost(1f)).roundToInt() shl 24)
                dot.strokeWidth = apart * sizes[k / DEPTHS] * (0.55f + 0.45f * (front / DEEP))
                canvas.drawPoints(points, from * 2, (to - from) * 2, dot)
                from = to
            }
            if (from == last) break
        }
    }

    private companion object {
        /** The ball's picture: so many pixels across, with a little room round it. */
        const val FINE = 96
        const val ROOM = 1.04f
        const val STEPS = 512
        const val LEVELS = 6
        const val DEPTHS = 6
        /** From here on a dot is seen from above, as good as. */
        const val DEEP = 0.625f
    }
}
