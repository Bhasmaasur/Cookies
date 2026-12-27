package app.cookies.browser.media

import android.graphics.PointF
import android.graphics.RectF
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * YouTube's video, slid down, as in YouTube's own app: it follows the finger with the page under it, everything around it goes
 * dark, and let go, it rests upright in the middle of a black screen. Slid up, it goes back to its place the same way.
 *
 * YouTube's page has a pull of its own for this: the video jumps to full screen, blinks white and turns the phone's picture
 * sideways. Here the whole page moves (nothing in it is laid out again, so the video never stops or blinks), and what isn't
 * video is covered by black (see VideoSlideCover). The page only says where its player is (see PageScripts).
 */
class VideoSlide(private val scope: CoroutineScope, private val host: Host) {
    interface Host {
        /** The slide may start: nothing lies over the page, and it isn't the floating window. */
        fun maySlide(): Boolean
        /** The screen's height, in pixels. */
        fun screenHeight(): Int
        /** The video has the screen to itself ([alone]), or gives it back. */
        fun videoAlone(alone: Boolean)
        /** To the page: "vs:1" the video is alone, "vs:0" it isn't. */
        fun tell(message: String)
        fun reduceMotion(): Boolean
    }

    /** How far the page is moved down, in pixels. */
    var offset by mutableFloatStateOf(0f)
        private set
    /** How far it is with the video in the middle of the screen. */
    var travel by mutableFloatStateOf(1f)
        private set
    /** Where the video is, on the screen, before it's moved. */
    var place by mutableStateOf<RectF?>(null)
        private set
    /** The video is (or is about to be) alone on the screen. */
    var alone by mutableStateOf(false)
        private set
    /** The phone's own bars come and go: until that's over, everything keeps the size it had with them. */
    var steady by mutableStateOf(false)
        private set
    var dragging by mutableStateOf(false)
        private set
    /** Colours at the video's top edge and at its bottom one (three each), for the light around it. */
    var glow by mutableStateOf<IntArray?>(null)
        private set
    /** Where the page's top edge is, on the screen, before it's moved. */
    var pageTop by mutableFloatStateOf(0f)
        private set
    /** 0: in its place; 1: in the middle. */
    val part: Float get() = (offset / travel).coerceIn(0f, 1f)

    private var web: WebView? = null
    /** What moves: the page's frame on the screen, also when the page has just been taken out of it. */
    private var moves: View? = null
    private var settling: Job? = null

    // ------------------------------------------------------------------ the page

    /** Where a page's player was when it last said so, in CSS pixels. */
    private class Player(val web: WebView, val url: String, val x: Float, val y: Float, val w: Float, val h: Float, val pageWidth: Float)
    private var player: Player? = null

    /** The page put its player [x], [y], [w] × [h] (CSS pixels, on a page [pageWidth] wide); [w] 0: there's none, or something lies on it. */
    fun playerAt(wv: WebView, url: String, x: Float, y: Float, w: Float, h: Float, pageWidth: Float, colours: IntArray?) {
        if (listOf(x, y, w, h, pageWidth).any { !it.isFinite() } || pageWidth <= 0f || w <= 0f || h <= 0f) {
            if (player?.web === wv) player = null
            if (!taken) armed = false
            if (web === wv && alone && !dragging) up()
            return
        }
        player = Player(wv, url, x, y, w, h, pageWidth)
        if (alone && web === wv) {
            glow = colours ?: glow
            // The next video can have another shape: it goes to the middle again.
            val was = travel
            if (!dragging && measure(wv) && abs(travel - was) > 1.5f) settle(travel, 0f)
        }
    }

    /** Works out where the video is and how far the middle is. */
    private fun measure(wv: WebView): Boolean {
        val p = player?.takeIf { it.web === wv } ?: return false
        if (wv.width <= 0) return false
        val f = wv.width / p.pageWidth
        val at = IntArray(2)
        wv.getLocationInWindow(at)
        val moved = frame(wv).translationY
        val left = at[0] + p.x * f; val top = at[1] - moved + p.y * f
        val middle = (host.screenHeight() - p.h * f) / 2f - top
        if (middle <= 0f) return false
        pageTop = at[1] - moved
        place = RectF(left, top, left + p.w * f, top + p.h * f)
        travel = middle
        return true
    }

    /** On the page, in the WebView's pixels: a spot of the player with nothing to press. */
    fun quietSpot(wv: WebView): PointF? = player?.takeIf { it.web === wv && web === wv }?.let { val f = wv.width / it.pageWidth; PointF((it.x + it.w * 0.07f) * f, (it.y + it.h * 0.4f) * f) }

    private fun frame(wv: WebView): View = wv.parent as? ViewGroup ?: wv

    // ------------------------------------------------------------------ the finger

    private var downX = 0f
    private var downY = 0f
    private var from = 0f
    private var startOffset = 0f
    private var armed = false
    private var taken = false
    private var decided = false
    private var speed: VelocityTracker? = null

    /** Every touch on the page passes here first; true: it's the slide's, and the page must not have it. */
    fun onTouch(wv: WebView, ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                begin(ev)
                armed = if (alone) web === wv else onPlayer(wv, ev)
            }
            MotionEvent.ACTION_POINTER_DOWN -> { decided = true; if (taken) { let(ev); return true } }
            MotionEvent.ACTION_MOVE -> {
                if (taken) { follow(ev); return true }
                if (armed && !decided) {
                    val dx = ev.rawX - downX; val dy = ev.rawY - downY
                    val slop = ViewConfiguration.get(wv.context).scaledTouchSlop
                    if (abs(dx) <= slop && abs(dy) <= slop) return false
                    decided = true
                    // Sideways moves are the player's (seeking); up, with the video in its place, scrolls the page.
                    if (abs(dy) <= abs(dx) * 1.2f || !alone && (dy < 0 || !take(wv))) return false
                    grab(ev, dy)
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val was = taken
                if (was) let(ev) else { speed?.recycle(); speed = null }
                armed = false; taken = false
                return was
            }
        }
        return false
    }

    /** The same, for a touch on the black around the video. True: it's a slide by now. */
    fun onBlack(ev: MotionEvent): Boolean = web?.let { onTouch(it, ev) } == true

    private fun begin(ev: MotionEvent) {
        downX = ev.rawX; downY = ev.rawY; decided = false; taken = false
        speed?.recycle(); speed = VelocityTracker.obtain().also { note(it, ev) }
    }

    /** The page can be moving under the finger: only the place on the screen counts. */
    private fun note(v: VelocityTracker, ev: MotionEvent) {
        val e = MotionEvent.obtain(ev); e.setLocation(ev.rawX, ev.rawY); v.addMovement(e); e.recycle()
    }

    private fun onPlayer(wv: WebView, ev: MotionEvent): Boolean {
        val p = player?.takeIf { it.web === wv && wv.width > 0 && it.url == wv.url } ?: return false
        val f = wv.width / p.pageWidth
        return ev.x in p.x * f..(p.x + p.w) * f && ev.y in p.y * f..(p.y + p.h) * f
    }

    /** The page says that the finger is on its player, before the finger has moved. */
    fun fingerOnPlayer(wv: WebView) { if (!decided && speed != null && !alone) armed = player?.web === wv }

    private fun take(wv: WebView): Boolean {
        if (!host.maySlide()) return false
        settling?.cancel()
        if (web !== wv) { end(); web = wv; moves = frame(wv) }
        if (!measure(wv)) { if (offset == 0f) { web = null; moves = null }; return false }
        glow = null
        return true
    }

    private fun grab(ev: MotionEvent, dy: Float) {
        taken = true; dragging = true; steady = true
        settling?.cancel()
        startOffset = offset
        from = ev.rawY
        speed?.let { note(it, ev) }
        if (dy < 0) host.videoAlone(false)
    }

    private fun follow(ev: MotionEvent) {
        speed?.let { note(it, ev) }
        move(startOffset + ev.rawY - from)
    }

    /** Past the middle the video holds back, as anything pulled past its end does. */
    private fun move(to: Float) {
        val o = when {
            to <= 0f -> 0f
            to <= travel -> to
            else -> travel + (to - travel) * 0.3f
        }
        offset = o
        moves?.translationY = o
    }

    private fun let(ev: MotionEvent) {
        val v = speed?.run { computeCurrentVelocity(1000); yVelocity } ?: 0f
        speed?.recycle(); speed = null
        taken = false; dragging = false; armed = false
        val fast = 500f * (web?.resources?.displayMetrics?.density ?: 1f)
        val goes = when {
            ev.actionMasked == MotionEvent.ACTION_CANCEL -> alone
            v > fast -> true
            v < -fast -> false
            alone -> part > 0.75f
            else -> part > 0.25f
        }
        if (goes) down(v) else up(v)
    }

    // ------------------------------------------------------------------ where it comes to rest

    private fun down(v: Float = 0f) {
        if (!alone) { alone = true; host.tell("vs:1") }
        host.videoAlone(true)
        settle(travel, v)
    }

    /** Back to its place. */
    fun up(v: Float = 0f) {
        if (web == null) return
        if (alone) { alone = false; host.tell("vs:0") }
        host.videoAlone(false)
        settle(0f, v)
    }

    private fun settle(to: Float, v: Float) {
        settling?.cancel()
        settling = scope.launch {
            animate(offset, to, v, if (host.reduceMotion()) tween(120) else spring(dampingRatio = 0.92f, stiffness = 260f, visibilityThreshold = 0.5f)) { o, _ -> rest(o) }
            rest(to)
            if (to == 0f) forget()
        }
    }

    private fun rest(o: Float) {
        offset = o.coerceAtLeast(0f)
        moves?.translationY = offset
    }

    /** At once, without moving there: another page, another tab, the real full screen, a turned phone. */
    fun end() {
        if (web == null) return
        settling?.cancel()
        dragging = false; taken = false; armed = false
        rest(0f)
        if (alone) { alone = false; host.tell("vs:0") }
        host.videoAlone(false)
        forget()
    }

    private fun forget() {
        web = null; moves = null; place = null; glow = null
        settling = scope.launch { delay(700L); steady = false }
    }

    /** The slide has this page's touches, or may be about to: pulling it down doesn't reload it. */
    fun holds(wv: WebView): Boolean = armed && player?.web === wv || web === wv && (dragging || alone)

    /** Whether it's this page that's moved. */
    fun hasPage(wv: WebView): Boolean = web === wv

    /** After something else set where the page's frame is. */
    fun keep(wv: WebView) { if (web === wv) moves?.translationY = Snapshot.withoutReadObservation { offset } }
}
