package app.cookies.browser.media

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import app.cookies.browser.data.BackgroundPlay

/**
 * The one piece of media Cookies is playing, whichever tab or frame it's in: what the media
 * notification, the lock screen and the floating window show, and where their buttons go
 * (the page's own player, through its script). It also decides when background play's
 * notification (a foreground service, so Android lets it play on) is up.
 */
class MediaHub(
    private val context: Context,
    private val mode: () -> BackgroundPlay,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
) {
    var now by mutableStateOf<NowPlaying?>(null)
        private set
    private var sender: ((String) -> Boolean)? = null

    /** Starts, updates and stops the notification's service (replaced in tests). */
    interface Service {
        val running: Boolean
        fun start()
        fun update()
        fun stop()
    }

    internal var service: Service = object : Service {
        override val running get() = MediaPlaybackService.instance != null
        override fun start() {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, MediaPlaybackService::class.java)) }
        }
        override fun update() { MediaPlaybackService.instance?.update() }
        override fun stop() { MediaPlaybackService.instance?.finish() }
    }

    /**
     * Cookies' window is on screen. Android only lets the service start then (or from its own
     * notification), so it starts as playback starts, before you leave the app.
     */
    var appVisible = false
        set(v) { field = v; refresh() }

    /** A page reported its media; [send] reaches the frame it's in. */
    fun report(np: NowPlaying, send: (String) -> Boolean) {
        val cur = now
        // Something else that's playing keeps the controls; a pause or silence elsewhere doesn't take them.
        val elsewhere = cur != null && (cur.tabId != np.tabId || cur.mainFrame != np.mainFrame)
        if (elsewhere && cur!!.playing && !np.playing) return
        now = np
        sender = send
        refresh()
    }

    /** The tab closed, left the page, or its page process went away. */
    fun forget(tabId: Long) {
        if (now?.tabId != tabId) return
        now = null
        sender = null
        refresh()
    }

    /** Sends a control ("play", "pause", "seek:-10", "to:42.5", "next", "prev"…) to the frame that plays. */
    fun command(c: String): Boolean = sender?.let { s -> runCatching { s("mc:$c") }.getOrDefault(false) } == true

    fun play() {
        if (command("play")) now = now?.let { it.copy(playing = true, at = clock(), position = it.positionAt(clock())) }
        refresh()
    }

    fun pause() {
        if (command("pause")) now = now?.let { it.copy(playing = false, position = it.positionAt(clock()), at = clock()) }
        refresh()
    }

    fun playPause() { if (now?.playing == true) pause() else play() }
    fun seekBy(seconds: Int) = command("seek:$seconds")
    fun seekTo(seconds: Double) = command("to:${"%.2f".format(java.util.Locale.US, seconds.coerceAtLeast(0.0))}")

    /** The notification belongs up: background play is on and something with sound is playing (or just paused). */
    val wantsService: Boolean
        get() {
            val n = now ?: return false
            return mode() != BackgroundPlay.OFF && n.audible && !n.ended
        }

    fun refresh() {
        val s = service
        when {
            wantsService && s.running -> s.update()
            wantsService && now?.playing == true && appVisible -> s.start()
            !wantsService && s.running -> s.stop()
        }
    }
}
