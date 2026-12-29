package app.cookies.browser.downloads

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.TrafficStats
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.cookies.browser.CookiesApp

/**
 * Keeps an upload going, at full speed, when you leave Cookies, open another tab or the screen goes off.
 *
 * Android holds back an app nobody is looking at, and stops it altogether after a few seconds: a big file sent from a web page
 * crawled, or stood still until you came back. After you've picked files for a page, Cookies looks at how much it's sending. While
 * that's an upload, it runs as a service with a notification, as downloads do. What is sent, and where to, isn't looked at.
 *
 * The page needs to stay awake as well: most sites send a big file in pieces, and the page itself has to ask for each next one.
 * See [holds] and BrowserController.keepForFiles.
 */
class UploadKeeper(
    private val context: Context,
    /** Everything this app has sent and received so far, in bytes (tests replace these). */
    private val sent: () -> Long = { TrafficStats.getUidTxBytes(Process.myUid()) },
    private val received: () -> Long = { TrafficStats.getUidRxBytes(Process.myUid()) },
    private val start: (Context) -> Unit = { UploadService.ensureRunning(it) },
    /** Whether the service is up. */
    private val serving: () -> Boolean = { UploadService.up },
) {
    private val main = Handler(Looper.getMainLooper())
    /** Files are on their way. */
    var active = false
        private set
    /** Sent since the upload began, and how fast now (bytes, and bytes a second). */
    var total = 0L
        private set
    var speed = 0L
        private set

    /** The tabs files were picked for, and when: which of them is sending can't be seen from here. */
    private val pages = LinkedHashMap<Long, Long>()
    /** Told when another page is held on to, or no longer (see [holds]). */
    var onChange: () -> Unit = {}
    private var held = emptySet<Long>()

    private var watchUntil = 0L
    private var lastAt = 0L
    private var lastSent = 0L
    private var lastReceived = 0L
    private var busy = 0
    private var quietFor = 0L

    /** The page in [tab] is sending files or getting ready to: it stays, and stays awake, whatever is on the screen. */
    fun holds(tab: Long): Boolean = tab in held

    /** Files were picked for the page in [tab]. */
    fun picked(tab: Long) {
        pages[tab] = SystemClock.elapsedRealtime()
        watchUntil = SystemClock.elapsedRealtime() + WATCH_MS
        if (lastAt == 0L) { note(); main.postDelayed(look, EVERY_MS) }
        tell()
    }

    /**
     * Cookies is about to leave the screen. Android lets the service start until then, and no later: what's being sent
     * is looked at now, not at the next turn.
     */
    fun leaving() {
        if (lastAt == 0L) return
        if (active) { if (!serving()) ask(); return }
        val passed = SystemClock.elapsedRealtime() - lastAt
        if (passed < 200) { if (busy > 0) begin() } else if (sending(passed)) begin()
    }

    private fun note() { lastAt = SystemClock.elapsedRealtime(); lastSent = sent(); lastReceived = received() }

    /** (Receiving much sends a little too: a playing video isn't an upload.) */
    private fun sending(passed: Long): Boolean {
        val up = sent() - lastSent
        return up * 1000 / passed.coerceAtLeast(1) >= LEAST && up * 4 > received() - lastReceived
    }

    private fun begin() { active = true; ask(); tell() }

    private var askedAt = 0L
    private fun ask() { askedAt = SystemClock.elapsedRealtime(); start(context) }

    private fun tell() {
        val now = SystemClock.elapsedRealtime()
        // Until something is sent, a page gets a while: many read a file through, or ask the site for a place, before they begin.
        val next = pages.filterValues { active || now - it < READY_MS }.keys.toSet()
        if (next == held) return
        held = next
        onChange()
    }

    private val look: Runnable = object : Runnable {
        override fun run() {
            val passed = (SystemClock.elapsedRealtime() - lastAt).coerceAtLeast(1)
            val sends = sending(passed)
            val up = sent() - lastSent
            note()
            if (sends) {
                quietFor = 0; busy++; total += up; speed = up * 1000 / passed
                // Android refuses the service to an app that's out of sight. It's asked again until it's there: you may be back.
                if (!active && busy >= 2) begin() else if (active && !serving() && lastAt - askedAt >= ASK_AGAIN_MS) ask()
            } else {
                quietFor += passed; busy = 0; speed = 0
                if (quietFor >= QUIET_MS) {
                    if (active) pages.clear()
                    active = false; total = 0
                }
            }
            if (active) watchUntil = maxOf(watchUntil, lastAt + QUIET_MS * 2)
            if (active || lastAt < watchUntil) main.postDelayed(this, EVERY_MS) else { lastAt = 0L; busy = 0; quietFor = 0; pages.clear() }
            tell()
        }
    }

    companion object {
        private const val EVERY_MS = 1_500L
        /** Slower than this isn't an upload worth a notification. */
        private const val LEAST = 16 * 1024L
        /** Between two files, or while the site takes one in, a page can be quiet for a while. */
        const val QUIET_MS = 25_000L
        /** How long after picking files the page may take to begin. */
        private const val WATCH_MS = 10 * 60_000L
        private const val ASK_AGAIN_MS = 10_000L
        /** How long after picking files their page is kept awake before anything is sent. */
        const val READY_MS = 2 * 60_000L
    }
}

/** What Android shows, and keeps Cookies awake for, while [UploadKeeper] sees an upload. */
class UploadService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private val awake by lazy { StayAwake(this, "cookies:upload") }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val uploads = CookiesApp.instance.uploads
        // Refused (see DownloadService): the upload goes on while Cookies is open.
        val started = runCatching {
            ServiceCompat.startForeground(this, Notifications.UPLOAD_ID, Notifications.uploading(this, uploads), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        }
        if (started.isFailure) {
            android.util.Log.w("CookiesUploads", "Foreground service refused", started.exceptionOrNull())
            stopSelf(startId)
            return START_NOT_STICKY
        }
        up = true
        main.removeCallbacks(tick); main.post(tick)
        return START_NOT_STICKY
    }

    private val tick: Runnable = object : Runnable {
        override fun run() {
            val uploads = CookiesApp.instance.uploads
            if (!uploads.active) { finish(); return }
            // With the screen off the phone would doze between two pieces of the file.
            awake.hold()
            runCatching { Notifications.update(this@UploadService, Notifications.uploading(this@UploadService, uploads), Notifications.UPLOAD_ID) }
            main.postDelayed(this, 2_000L)
        }
    }

    private fun finish() {
        up = false
        main.removeCallbacks(tick)
        awake.letGo()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Android 15 caps background data-sync time. */
    override fun onTimeout(startId: Int, fgsType: Int) = finish()

    override fun onDestroy() {
        up = false
        main.removeCallbacks(tick)
        awake.letGo()
        super.onDestroy()
    }

    companion object {
        /** It's running, with its notification. */
        @Volatile var up = false
            private set

        fun ensureRunning(context: Context) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, UploadService::class.java)) }
                .onFailure { android.util.Log.w("CookiesUploads", "No upload service", it) }
        }
    }
}
