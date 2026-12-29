package app.cookies.browser.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import androidx.swiperefreshlayout.widget.CircularProgressDrawable
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import androidx.compose.animation.core.animate

/**
 * Pull down at the top of a page to reload it, as in Chrome.
 *
 * - It starts only when the page itself lets go of the gesture at its top: a box scrolled by the
 *   page, a map, a carousel or a page that keeps pulls for itself (CSS overscroll-behavior) keeps
 *   the gesture. Before, a quick swipe up inside such a box could reload the page you were reading.
 * - A shorter pull does it: 100 dp of finger travel (it used to take 240 dp, a third of the
 *   screen). The arrow fills as you pull, the phone ticks when the pull is far enough (and again if
 *   you go back under), and letting go there reloads.
 * - Two fingers (zooming) or a sideways move never pull.
 * - While the page reloads the spinner stays, until the page is on its way (see [finishRefresh]).
 */
class PullRefreshLayout(context: Context) : FrameLayout(context) {

    /** What the layout needs to know about the page it holds. */
    interface Page {
        /** The page is scrolled to its very top. */
        fun atTop(): Boolean
        /** The page keeps pulls for itself, or the touch is in a box it scrolls that isn't at its top. */
        fun refusesPull(): Boolean
        /**
         * When a finger last pulled the page past its top (uptime ms), or -1 when this phone's WebView
         * doesn't report that (then where the page is scrolled to decides).
         */
        fun lastTopOverscrollAt(): Long
    }

    var page: Page? = null
    var onRefresh: (() -> Unit)? = null
    var buzz: (Buzz) -> Unit = {}
    var pullEnabled = true
    var reduceMotion = false

    private val density = resources.displayMetrics.density
    private val slop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val sizePx = (40 * density).toInt()
    /** How far the circle travels before letting go reloads. */
    internal val triggerPx = 60 * density
    private val maxPx = 112 * density
    /** Where the circle rests while the page reloads. */
    private val restPx = 56 * density
    private val dragRate = 0.6f

    private val ring = CircularProgressDrawable(context).apply {
        setStyle(CircularProgressDrawable.DEFAULT)
        arrowEnabled = true
        strokeCap = Paint.Cap.ROUND
    }
    private val indicator = Indicator(context, ring, sizePx).apply {
        visibility = View.INVISIBLE
        elevation = 6 * density
    }

    init {
        // The circle is added once and always kept last, above the page.
        addView(indicator, LayoutParams(sizePx, sizePx).apply { gravity = android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL })
        clipChildren = true
    }

    /** Keeps the circle above a page added later. */
    override fun onViewAdded(child: View) {
        super.onViewAdded(child)
        if (child !== indicator && indexOfChild(indicator) != childCount - 1) indicator.bringToFront()
    }

    fun setColors(background: Int, foreground: Int) {
        indicator.fill = background
        ring.setColorSchemeColors(foreground)
        indicator.invalidate()
    }

    // ------------------------------------------------------------------ state

    /** Where the circle is (px from the top; 0 = hidden above the page). */
    internal var offset = 0f
        private set
    /** A pull is in progress (this layout has the finger). */
    var pulling = false
        private set
    /** Letting go now reloads. */
    var armed = false
        private set
    /** The spinner is up while the page reloads. */
    var refreshing = false
        private set
    private var refreshStartedAt = 0L
    private var animator: ValueAnimator? = null

    // ------------------------------------------------------------------ touch

    private var downX = 0f
    private var downY = 0f
    private var downAt = 0L
    private var startedAtTop = false
    private var decided = false
    private var pullStartY = 0f

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        val p = page
        if (!pullEnabled || p == null || refreshing) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                animator?.cancel()
                if (offset > 0f && !refreshing) setOffset(0f)
                downX = ev.x; downY = ev.y; downAt = ev.eventTime
                decided = false
                pulling = false
                startedAtTop = p.atTop() && !p.refusesPull()
            }
            MotionEvent.ACTION_POINTER_DOWN -> decided = true // two fingers: zooming
            MotionEvent.ACTION_MOVE -> if (!decided) {
                val dx = ev.x - downX
                val dy = ev.y - downY
                if (!startedAtTop || !p.atTop()) {
                    if (abs(dx) > slop || abs(dy) > slop) decided = true
                } else if (dy < -slop || (abs(dx) > slop && abs(dx) * 1.2f >= dy)) {
                    decided = true // up or sideways: the page's
                } else if (dy > slop) {
                    val over = p.lastTopOverscrollAt()
                    when {
                        p.refusesPull() -> decided = true
                        // The page let go of the pull at its top (or this WebView can't tell us): ours.
                        over < 0 || over >= downAt -> { decided = true; startPull(downY) }
                        // Still the page's (a box it scrolls, a map, a slider): wait a little, then leave it.
                        dy > slop * 6 -> decided = true
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> decided = false
        }
        return pulling
    }

    /**
     * WebView asks its parents not to take its touches while the page scrolls. Like Android's own
     * pull-to-refresh, this layout decides by itself (see [onInterceptTouchEvent]), so it doesn't
     * pass that on: it would stop the pull from ever starting.
     */
    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {}

    /** The pull counts from [fromY]: where the finger went down, so the distance doesn't depend on the phone's touch slop. */
    private fun startPull(fromY: Float) {
        pulling = true
        armed = false
        pullStartY = fromY
        animator?.cancel()
        // The last one may still be fading away: it took this one with it, in the middle of the pull.
        indicator.animate().cancel()
        ring.stop()
        ring.arrowEnabled = true
        ring.alpha = 255
        indicator.visibility = View.VISIBLE
        indicator.scaleX = 1f; indicator.scaleY = 1f; indicator.alpha = 1f
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!pulling) return super.onTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> pullTo(ev.y - pullStartY)
            MotionEvent.ACTION_POINTER_DOWN -> { pulling = false; settle() } // a second finger: not a pull after all
            MotionEvent.ACTION_UP -> {
                pulling = false
                if (armed) startRefresh() else settle()
            }
            MotionEvent.ACTION_CANCEL -> { pulling = false; settle() }
        }
        return true
    }

    /** Where the circle goes for [raw] px of finger travel: with the finger at first, then ever slower. */
    internal fun offsetFor(raw: Float): Float {
        val d = max(0f, raw) * dragRate
        if (d <= triggerPx) return d
        val room = maxPx - triggerPx
        return triggerPx + room * (1f - exp(-(d - triggerPx) / room))
    }

    private fun pullTo(raw: Float) {
        val o = offsetFor(raw)
        setOffset(o)
        val nowArmed = o >= triggerPx
        if (nowArmed != armed) {
            armed = nowArmed
            buzz(if (armed) Buzz.THRESHOLD else Buzz.THRESHOLD_BACK)
            if (armed && !reduceMotion) bump()
        }
    }

    private fun setOffset(o: Float) {
        offset = o
        val progress = min(1f, o / triggerPx)
        indicator.translationY = o - sizePx - 2 * density
        indicator.visibility = if (o > 0f || refreshing) View.VISIBLE else View.INVISIBLE
        if (!refreshing) {
            ring.alpha = (90 + 165 * progress).toInt()
            ring.setStartEndTrim(0f, 0.8f * progress)
            ring.arrowScale = progress
            ring.progressRotation = (-0.25f + 0.4f * progress + 0.6f * max(0f, (o - triggerPx) / (maxPx - triggerPx))) * 0.5f
        }
        indicator.invalidate()
    }

    /** A small swell when the pull becomes far enough. */
    private fun bump() {
        indicator.animate().cancel()
        indicator.scaleX = 1.12f; indicator.scaleY = 1.12f
        indicator.animate().scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(OvershootInterpolator(3f)).start()
    }

    /** Back up out of sight. */
    private fun settle() {
        armed = false
        animateOffset(0f, 220) { indicator.visibility = View.INVISIBLE }
    }

    private fun startRefresh() {
        armed = false
        refreshing = true
        refreshStartedAt = SystemClock.uptimeMillis()
        buzz(Buzz.CONFIRM)
        ring.arrowEnabled = false
        ring.alpha = 255
        ring.start()
        animateOffset(restPx, 260, OvershootInterpolator(1.2f))
        sawLoading = false
        onRefresh?.invoke()
        // Never leave the spinner up for good if the page doesn't say it's done.
        postDelayed(failSafe, MAX_SPIN_MS)
        postDelayed(noStart, NO_START_MS)
    }

    private val failSafe = Runnable { finishRefresh(force = true) }
    /** The page never started loading again (nothing to reload): the spinner goes. */
    private val noStart = Runnable { if (!sawLoading) finishRefresh(force = true) }
    private var sawLoading = false

    /**
     * The page's loading state, as it changes: the spinner goes once the reload has started and the
     * page is well on its way (or done), as in Chrome.
     */
    fun onPageState(loading: Boolean, progress: Float) {
        if (!refreshing) return
        if (loading) sawLoading = true
        if (sawLoading && (!loading || progress >= 0.6f)) finishRefresh()
    }

    /**
     * The page is on its way again: the spinner goes (after showing for at least a moment, so a
     * quick reload still reads as one).
     */
    fun finishRefresh(force: Boolean = false) {
        if (!refreshing) return
        val shown = SystemClock.uptimeMillis() - refreshStartedAt
        if (!force && shown < MIN_SPIN_MS) {
            removeCallbacks(finishLater)
            postDelayed(finishLater, MIN_SPIN_MS - shown)
            return
        }
        removeCallbacks(failSafe)
        removeCallbacks(finishLater)
        removeCallbacks(noStart)
        refreshing = false
        indicator.animate().cancel()
        indicator.animate().scaleX(0f).scaleY(0f).alpha(0f).setDuration(if (reduceMotion) 90 else 200)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                // On a busy phone it may still be on its way down to its place: it came back there, and stayed on the page for good.
                animator?.cancel()
                ring.stop()
                indicator.visibility = View.INVISIBLE
                indicator.scaleX = 1f; indicator.scaleY = 1f; indicator.alpha = 1f
                setOffset(0f)
            }.start()
    }

    private val finishLater = Runnable { finishRefresh() }

    private fun animateOffset(to: Float, ms: Long, interp: android.animation.TimeInterpolator = DecelerateInterpolator(), end: (() -> Unit)? = null) {
        animator?.cancel()
        val from = offset
        if (reduceMotion || from == to) { setOffset(to); end?.invoke(); return }
        animator = ValueAnimator.ofFloat(from, to).apply {
            duration = ms
            interpolator = interp
            addUpdateListener { setOffset(it.animatedValue as Float) }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) { cancelled = true }
                override fun onAnimationEnd(animation: Animator) { if (!cancelled) end?.invoke() }
            })
            start()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator?.cancel()
        indicator.animate().cancel()
        indicator.scaleX = 1f; indicator.scaleY = 1f; indicator.alpha = 1f
        removeCallbacks(failSafe)
        removeCallbacks(finishLater)
        removeCallbacks(noStart)
        ring.stop()
        // Off the screen for a moment (another tab): it isn't found half way down, or half faded, afterwards.
        refreshing = false
        pulling = false
        armed = false
        setOffset(0f)
    }

    /** The circle: a raised disc with the arrow or the spinner in it. */
    private class Indicator(context: Context, private val ring: CircularProgressDrawable, size: Int) : View(context) {
        var fill: Int = 0xFFFFFFFF.toInt()
            set(value) { field = value; paint.color = value }
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill }

        init {
            ring.callback = this
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) { outline.setOval(0, 0, view.width, view.height) }
            }
            minimumWidth = size; minimumHeight = size
        }

        override fun verifyDrawable(who: Drawable): Boolean = who === ring || super.verifyDrawable(who)

        override fun onDraw(canvas: Canvas) {
            val r = width / 2f
            canvas.drawCircle(r, height / 2f, r, paint)
            val inset = (width * 0.16f).toInt()
            ring.setBounds(inset, inset, width - inset, height - inset)
            ring.draw(canvas)
        }
    }

    companion object {
        const val MIN_SPIN_MS = 450L
        const val MAX_SPIN_MS = 10_000L
        const val NO_START_MS = 2_500L
    }
}
