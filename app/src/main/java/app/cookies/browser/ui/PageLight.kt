package app.cookies.browser.ui

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.cookies.browser.ui.theme.Cookies
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.delay
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import app.cookies.browser.data.BackgroundTone
import app.cookies.browser.ui.theme.towards
import app.cookies.browser.ui.theme.browserColors
import app.cookies.browser.ui.theme.LocalCookies
import androidx.compose.ui.graphics.Color
import kotlin.coroutines.resume
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.boundsInWindow
import android.view.Window
import android.view.PixelCopy
import android.os.Looper
import android.os.Handler
import android.graphics.Rect
import android.app.Activity
import kotlin.math.roundToInt

/**
 * The light a web page throws on the bars around it. A live page can't be drawn through a glass layer
 * (WebView skipped frames and left pages blank when it was), and laying the page under the bars would put
 * its own buttons where they can't be tapped. So the page stays between the bars, and the bars show a
 * blurred reflection of its edges: a picture of a few dozen pixels, taken as it scrolls. Colours flow into
 * the glass as if the page went on beneath it.
 *
 * The picture is copied from what the phone has just drawn ([PixelCopy]), away from the thread that scrolls,
 * so WebView draws nothing twice and never waits. It's never kept or saved.
 */
@Stable
class PageLight {
    /** The colours along the page's first line, and its last lines, tiny; null until there's something to show. */
    var top by mutableStateOf<ImageBitmap?>(null); private set
    var bottom by mutableStateOf<ImageBitmap?>(null); private set
    /** All of the page, small: what a menu over it sees through its glass. */
    var whole by mutableStateOf<ImageBitmap?>(null); private set

    /**
     * Whether the page is light where a bar meets it. The bar's glass and type follow: dark type over a white
     * page, white type over a dark one, whatever theme the app has. Null until the page has been seen.
     */
    var topIsLight by mutableStateOf<Boolean?>(null); private set
    var bottomIsLight by mutableStateOf<Boolean?>(null); private set

    /** Where the page is on the screen. */
    internal var at: LayoutCoordinates? = null

    private var until = 0L
    /** How long a picture takes to arrive, in milliseconds, evened out. */
    private var takes = 8f

    /** The page moved, or changed: look again for a moment. */
    fun stir() { until = SystemClock.uptimeMillis() + 500L; owed = true }

    /** It moved since the last picture: one more is due, however long that takes. */
    private var owed = false

    fun forget() { top = null; bottom = null; whole = null; topIsLight = null; bottomIsLight = null }

    /** Looks at the page in [window] as it moves, and a few times after it stopped. [strip]: how much of its end shows under the bar, in pixels. */
    internal suspend fun follow(window: Window, strip: Int) {
        stir()
        var later = 0
        var waited = 0L
        while (true) {
            if (SystemClock.uptimeMillis() < until || owed) {
                later = 0; waited = 0L; owed = false
                look(window, strip)
                delay(pause(takes))
            } else {
                delay(80L); waited += 80L
                if (later < LATER.size && waited >= LATER[later]) { look(window, strip); later++; waited = 0L }
            }
        }
    }

    private suspend fun look(window: Window, strip: Int) {
        val page = at?.takeIf { it.isAttached }?.boundsInWindow() ?: return
        val from = Rect(page.left.roundToInt().coerceAtLeast(0), page.top.roundToInt().coerceAtLeast(0), page.right.roundToInt(), page.bottom.roundToInt())
        if (from.width() < SMALLER * STRIP_W || from.height() < strip * 2) return
        val began = SystemClock.uptimeMillis()
        val copy = copy(window, from) ?: return
        takes = takes * 0.7f + (SystemClock.uptimeMillis() - began) * 0.3f
        val seen = withContext(Dispatchers.Default) {
            val px = IntArray(copy.width * copy.height).also { copy.getPixels(it, 0, copy.width, 0, 0, copy.width, copy.height) }
            val all = Pixels(px, copy.width, copy.height)
            val line = (8 * copy.height / from.height().coerceAtLeast(1)).coerceAtLeast(2)
            all.shrunk(0, line, TONES, 1).calmed(0.6f) to all.shrunk(copy.height - (strip * copy.height / from.height()).coerceAtLeast(STRIP_H), copy.height, STRIP_W, STRIP_H)
        }
        val (first, last) = seen
        if (first differs top) top = first.picture()
        if (last differs bottom) bottom = last.picture()
        topIsLight = isLight(first.brightness(), topIsLight)
        bottomIsLight = isLight(last.brightness(), bottomIsLight)
        whole = copy.asImageBitmap()
    }

    /** What's on the screen [from] here to there, small. Null where the phone doesn't allow it. */
    private suspend fun copy(window: Window, from: Rect): Bitmap? = suspendCancellableCoroutine { waiting ->
        runCatching {
            val small = Bitmap.createBitmap(from.width() / SMALLER, (from.height() / SMALLER).coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            PixelCopy.request(window, from, small, { result -> if (waiting.isActive) waiting.resume(small.takeIf { result == PixelCopy.SUCCESS }) }, main)
        }.onFailure { if (waiting.isActive) waiting.resume(null) }
    }

    private val main = Handler(Looper.getMainLooper())

    companion object {
        const val STRIP_W = 40
        const val STRIP_H = 10
        private const val TONES = 8
        /** The copy has this many times fewer pixels each way. */
        private const val SMALLER = 7
        /** How long after the page last moved to look again: pictures and ads arrive late. */
        private val LATER = longArrayOf(500L, 1_500L, 4_000L)

        /** Light or dark, from a [brightness] of 0 to 1: a page in between keeps what it [was], so the bar doesn't flicker as you scroll. */
        internal fun isLight(brightness: Float, was: Boolean?): Boolean = when (was) {
            null -> brightness > 0.5f
            true -> brightness > 0.40f
            false -> brightness > 0.60f
        }

        /** How long to wait after a picture that [took] so many ms: a slow phone takes fewer. */
        internal fun pause(took: Float): Long = (took * 4f).roundToInt().toLong().coerceIn(50L, 1_000L)
    }
}

/** A picture as plain numbers, to work out its colours away from the screen. */
internal class Pixels(val argb: IntArray, val width: Int, val height: Int) {
    /** Lines [from] to [to] in [w] by [h] fields, each the mean of what's in it. */
    fun shrunk(from: Int, to: Int, w: Int, h: Int): Pixels {
        val lines = (to - from).coerceAtLeast(1)
        return Pixels(IntArray(w * h) { i ->
            val x0 = i % w * width / w; val x1 = ((i % w + 1) * width / w).coerceIn(x0 + 1, width)
            val y0 = (from + i / w * lines / h).coerceIn(0, height - 1); val y1 = (from + (i / w + 1) * lines / h).coerceIn(y0 + 1, height)
            var r = 0; var g = 0; var b = 0
            for (y in y0 until y1) for (x in x0 until x1) { val p = argb[y * width + x]; r += p shr 16 and 255; g += p shr 8 and 255; b += p and 255 }
            val n = (x1 - x0) * (y1 - y0)
            (255 shl 24) or (r / n shl 16) or (g / n shl 8) or b / n
        }, w, h)
    }

    /** Every field [much] closer to the mean of them all: behind the clock, a row of photos becomes one quiet colour with a hint of each. */
    fun calmed(much: Float): Pixels {
        fun of(shift: Int): (Int) -> Int = { it shr shift and 255 }
        val means = listOf(16, 8, 0).map { shift -> argb.sumOf(of(shift)).toFloat() / argb.size }
        fun field(p: Int, i: Int, shift: Int) = (of(shift)(p) + (means[i] - of(shift)(p)) * much).roundToInt().coerceIn(0, 255) shl shift
        return Pixels(IntArray(argb.size) { (255 shl 24) or field(argb[it], 0, 16) or field(argb[it], 1, 8) or field(argb[it], 2, 0) }, width, height)
    }

    /** From 0, black, to 1, white. */
    fun brightness(): Float =
        argb.fold(0f) { sum, p -> sum + (0.299f * (p shr 16 and 255) + 0.587f * (p shr 8 and 255) + 0.114f * (p and 255)) } / (argb.size * 255f)

    fun picture(): ImageBitmap = Bitmap.createBitmap(argb, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()

    infix fun differs(old: ImageBitmap?): Boolean {
        if (old == null || old.width != width || old.height != height) return true
        return !argb.contentEquals(IntArray(argb.size).also { old.readPixels(it) })
    }
}

/**
 * Keeps [light] in step with a [page] (null: nothing to follow) while it's [clear] of anything drawn over it in the same
 * window; meanwhile the last picture stays.
 */
@Composable
internal fun FollowPage(light: PageLight, page: Any?, clear: Boolean, strip: Int) {
    val window = (LocalView.current.context as? Activity)?.window
    LaunchedEffect(page) { light.forget() }
    LaunchedEffect(page, clear, window) { if (page != null && clear && window != null) light.follow(window, strip) }
}

/**
 * A bar's ground. Below the page it's the page's last lines, mirrored, as if the page ran on under the bar; above it,
 * the colour of its first line, carried up behind the clock. It starts exactly where the page ends, without a seam.
 */
@Composable
fun Modifier.pageLight(light: PageLight, atTop: Boolean): Modifier {
    val c = Cookies.colors
    val wash = if (c.isDark) Color.Black else Color.White
    return this.drawBehind {
        drawRect(c.background)
        if (atTop) {
            val p = light.top ?: return@drawBehind
            stretch(p)
            drawRect(Brush.verticalGradient(listOf(wash.copy(alpha = 0.32f), wash.copy(alpha = 0f))))
        } else {
            val p = light.bottom ?: return@drawBehind
            scale(1f, -1f) { stretch(p) }
            drawRect(Brush.verticalGradient(0f to wash.copy(alpha = 0f), 0.35f to wash.copy(alpha = 0.16f), 1f to wash.copy(alpha = 0.5f)))
        }
    }
}

/** What's in a bar beside the page takes the page's side: light glass and dark type over a light page, and the other way round. */
@Composable
internal fun OnPage(isLight: Boolean?, content: @Composable () -> Unit) {
    val own = Cookies.colors
    val other = remember(own) { browserColors(dark = !own.isDark, night = false, accent = own.look?.takeIf { own.second != null }?.accent(!own.isDark) ?: own.accent, backgroundTone = BackgroundTone.DEFAULT, look = own.look) }
    val turned by animateFloatAsState(if (isLight == null || isLight != own.isDark) 0f else 1f, tween(if (Cookies.reduceMotion) 0 else 240), label = "onPage")
    CompositionLocalProvider(LocalCookies provides (if (turned == 0f) own else if (turned == 1f) other else own.towards(other, turned)), content = content)
}

private fun DrawScope.stretch(p: ImageBitmap) =
    drawImage(p, dstOffset = IntOffset.Zero, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.High)

/** What a menu's glass sees over a web page: the page's own small picture, where the page is. */
internal class PageBackdrop(private val light: PageLight, private val ground: androidx.compose.ui.graphics.Color) : Backdrop {
    override val isCoordinatesDependent = true
    override fun DrawScope.drawBackdrop(density: Density, coordinates: LayoutCoordinates?, layerBlock: (GraphicsLayerScope.() -> Unit)?) {
        drawRect(ground)
        val p = light.whole ?: return
        val page = light.at?.takeIf { it.isAttached } ?: return
        val here = coordinates?.takeIf { it.isAttached }?.positionInWindow() ?: Offset.Zero
        val from = page.positionInWindow() - here
        translate(from.x, from.y) { drawImage(p, dstSize = page.size, filterQuality = FilterQuality.High) }
    }
}
