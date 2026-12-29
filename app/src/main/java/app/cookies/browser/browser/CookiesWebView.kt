package app.cookies.browser.browser

import android.content.Context
import android.os.SystemClock
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.webkit.WebView

/**
 * Cookies' WebView. It notes when the page is pulled past its top by a finger: WebView reports
 * that only when nothing on the page used the movement (no box scrolled by it, no map panned, no
 * slider moved, no page that asked to keep it). Pull to refresh starts only then, as in Chrome.
 */
class CookiesWebView(context: Context) : WebView(context.also { EngineFiles.giveBack(it) }) {
    init { WebViewFactory.engineStarted = true }

    /** The keyboard must not learn from what's typed here (a protected site, a private tab). */
    var secret: () -> Boolean = { false }
    /** Touches that come through another app's window are dropped (a protected site). */
    var guarded: () -> Boolean = { false }
    var onCovered: () -> Unit = {}
    private var coveredToldAt = 0L

    override fun onCreateInputConnection(outAttrs: android.view.inputmethod.EditorInfo): android.view.inputmethod.InputConnection? {
        val c = super.onCreateInputConnection(outAttrs)
        if (secret()) outAttrs.imeOptions = outAttrs.imeOptions or android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        return c
    }

    /**
     * Before Android 12 another app could lay a see-through window over a bank's page and have you tap what
     * you don't see. (From Android 12 on, Cookies has such windows hidden: see SafetyGuard.nothingOnTop.)
     */
    override fun onFilterTouchEventForSecurity(event: android.view.MotionEvent): Boolean {
        if (event.flags and android.view.MotionEvent.FLAG_WINDOW_IS_OBSCURED != 0 && guarded()) {
            val now = SystemClock.uptimeMillis()
            if (now - coveredToldAt > 5_000 || coveredToldAt == 0L) { coveredToldAt = now; onCovered() }
            return false
        }
        return super.onFilterTouchEventForSecurity(event)
    }

    /** The slide of YouTube's video (see VideoSlide) sees every touch first, and keeps the ones it answers with true. */
    var slides: ((android.view.MotionEvent) -> Boolean)? = null
    private var slid = false

    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        if (ev.actionMasked == android.view.MotionEvent.ACTION_DOWN) slid = false
        if (slides?.invoke(ev) == true && !slid) {
            slid = true
            // The page had the beginning of this touch: for it, it's over.
            val over = android.view.MotionEvent.obtain(ev).apply { action = android.view.MotionEvent.ACTION_CANCEL }
            super.dispatchTouchEvent(over)
            over.recycle()
        }
        return slid || super.dispatchTouchEvent(ev)
    }

    /** "Hide" beside "Copy", when text is marked on a page: whether it's offered here, and what it does (then the marking goes). */
    var offersHide: () -> Boolean = { false }
    var onHide: (then: () -> Unit) -> Unit = { it() }

    override fun startActionMode(callback: ActionMode.Callback, type: Int): ActionMode? = super.startActionMode(WithHide(callback), type)

    private inner class WithHide(private val own: ActionMode.Callback) : ActionMode.Callback2() {
        /** Only beside Copy, and not in a box you write in. WebView fills the menu anew each time. */
        private fun add(menu: Menu): Boolean {
            if (menu.findItem(HIDE) != null || !offersHide()) return false
            val names = (0 until menu.size()).map { menu.getItem(it).title?.toString() }
            if (context.getString(android.R.string.copy) !in names || context.getString(android.R.string.cut) in names) return false
            menu.add(Menu.NONE, HIDE, Menu.CATEGORY_SECONDARY, "Hide").setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
            return true
        }

        override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean = own.onCreateActionMode(mode, menu).also { if (it) add(menu) }
        override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean { val changed = own.onPrepareActionMode(mode, menu); return add(menu) || changed }
        override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
            if (item.itemId != HIDE) return own.onActionItemClicked(mode, item)
            onHide { mode.finish() }
            return true
        }
        override fun onDestroyActionMode(mode: ActionMode) = own.onDestroyActionMode(mode)
        override fun onGetContentRect(mode: ActionMode, view: android.view.View, outRect: android.graphics.Rect) =
            (own as? ActionMode.Callback2)?.onGetContentRect(mode, view, outRect) ?: super.onGetContentRect(mode, view, outRect)
    }

    /** When a finger last pulled the page past its top (uptime ms). */
    @Volatile var lastTopOverscrollAt = 0L
        private set

    override fun overScrollBy(
        deltaX: Int, deltaY: Int, scrollX: Int, scrollY: Int, scrollRangeX: Int, scrollRangeY: Int,
        maxOverScrollX: Int, maxOverScrollY: Int, isTouchEvent: Boolean,
    ): Boolean {
        if (deltaX != 0 || deltaY != 0) reportsOverscroll = true
        if (deltaY < 0 && scrollY <= 0) lastTopOverscrollAt = SystemClock.uptimeMillis()
        return super.overScrollBy(deltaX, deltaY, scrollX, scrollY, scrollRangeX, scrollRangeY, maxOverScrollX, maxOverScrollY, isTouchEvent)
    }

    /**
     * Background play: while this page plays with sound (and for a few minutes after a pause), WebView
     * is told its window is still on screen when you leave Cookies, lock the phone or open the floating
     * window. Told the truth, WebView's engine suspends a page's video (frozen picture, no sound) the
     * moment its window goes, whatever the page's own script thinks; the page-level visibility in the
     * page script couldn't help with that. The same while the page is sending files. Set by BrowserController.keepAwake.
     */
    var keepPlaying = false
        set(v) {
            if (field == v) return
            field = v
            // Off again while out of sight: WebView now hears that the window went, and rests the page.
            // On again while out of sight (Play from the notification): back "on screen" so it can play.
            if (realWindowVisibility != VISIBLE) tell(if (v) VISIBLE else realWindowVisibility)
        }

    /** What Android last said about this view's window. */
    var realWindowVisibility = VISIBLE
        private set

    /** What WebView was last told about its window (for tests). */
    internal var toldWindowVisibility = VISIBLE
        private set

    override fun onWindowVisibilityChanged(visibility: Int) {
        realWindowVisibility = visibility
        if (keepPlaying && visibility != VISIBLE) return
        tell(visibility)
    }

    private fun tell(visibility: Int) {
        toldWindowVisibility = visibility
        super.onWindowVisibilityChanged(visibility)
    }

    /** Test hook: Android says the window's visibility changed. */
    internal fun windowVisibility(visibility: Int) = onWindowVisibilityChanged(visibility)

    /** Test hook: the page was pulled past its top now. */
    internal fun notePulledPastTop(at: Long = SystemClock.uptimeMillis()) {
        reportsOverscroll = true
        lastTopOverscrollAt = at
    }

    companion object {
        private const val HIDE = 0x00c00c1e
        /**
         * Whether this phone's WebView reports pulls past the edge at all (set by the first one). Until
         * it has, pull to refresh goes by where the page is scrolled to, as before.
         */
        @Volatile var reportsOverscroll = false
    }
}
