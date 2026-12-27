package app.cookies.browser.downloads

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.TrafficStats
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.cookies.browser.CookiesApp

/**
 * Keeps an upload going when you leave Cookies or the screen goes off.
 *
 * Android holds back an app nobody is looking at, and stops it altogether after a few seconds: a big file sent from a web page
 * crawled, or stood still until you came back. After you've picked files for a page, Cookies looks at how much it's sending. While
 * that's an upload, it runs as a service with a notification, as downloads do. What is sent, and where to, isn't looked at.
 */
class UploadKeeper(
    private val context: Context,
    /** Everything this app has sent and received so far, in bytes (tests replace these). */
    private val sent: () -> Long = { TrafficStats.getUidTxBytes(Process.myUid()) },
    private val received: () -> Long = { TrafficStats.getUidRxBytes(Process.myUid()) },
    private val start: (Context) -> Unit = { UploadService.ensureRunning(it) },
) {
    private val main = Handler(Looper.getMainLooper())
    /** Files are on their way. */
    var active = false
        private set
    /** The tab the files were picked for: its page stays, whatever else needs memory. */
    var tabId = -1L
        private set
    /** Sent since the upload began, and how fast now (bytes, and bytes a second). */
    var total = 0L
        private set
    var speed = 0L
        private set

    private var watchUntil = 0L
    private var lastAt = 0L
    private var lastSent = 0L
    private var lastReceived = 0L
    private var busy = 0
    private var quietFor = 0L

    /** Files were picked for the page in [tab]. */
    fun picked(tab: Long) {
        tabId = tab
        watchUntil = SystemClock.elapsedRealtime() + WATCH_MS
        if (lastAt == 0L) { note(); main.postDelayed(look, EVERY_MS) }
    }

    private fun note() { lastAt = SystemClock.elapsedRealtime(); lastSent = sent(); lastReceived = received() }

    private val look: Runnable = object : Runnable {
        override fun run() {
            val passed = (SystemClock.elapsedRealtime() - lastAt).coerceAtLeast(1)
            val up = sent() - lastSent
            val down = received() - lastReceived
            note()
            // (Receiving much sends a little too: a playing video isn't an upload.)
            if (up * 1000 / passed >= LEAST && up * 4 > down) {
                quietFor = 0; busy++; total += up; speed = up * 1000 / passed
                if (!active && busy >= 2) { active = true; start(context) }
            } else {
                quietFor += passed; busy = 0; speed = 0
                if (quietFor >= QUIET_MS) { active = false; total = 0 }
            }
            if (active) watchUntil = maxOf(watchUntil, lastAt + QUIET_MS * 2)
            if (active || lastAt < watchUntil) main.postDelayed(this, EVERY_MS) else { lastAt = 0L; busy = 0; quietFor = 0; tabId = -1L }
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
    }
}

/** What Android shows, and keeps Cookies awake for, while [UploadKeeper] sees an upload. */
class UploadService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var awake: PowerManager.WakeLock? = null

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
        main.removeCallbacks(tick); main.post(tick)
        return START_NOT_STICKY
    }

    private val tick: Runnable = object : Runnable {
        override fun run() {
            val uploads = CookiesApp.instance.uploads
            if (!uploads.active) { finish(); return }
            // With the screen off the phone would doze between two pieces of the file.
            val lock = awake ?: runCatching {
                getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "cookies:upload").apply { setReferenceCounted(false) }
            }.getOrNull().also { awake = it }
            runCatching { lock?.acquire(60_000L) }
            runCatching { Notifications.update(this@UploadService, Notifications.uploading(this@UploadService, uploads), Notifications.UPLOAD_ID) }
            main.postDelayed(this, 2_000L)
        }
    }

    private fun finish() {
        main.removeCallbacks(tick)
        runCatching { awake?.takeIf { it.isHeld }?.release() }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Android 15 caps background data-sync time. */
    override fun onTimeout(startId: Int, fgsType: Int) = finish()

    override fun onDestroy() {
        main.removeCallbacks(tick)
        runCatching { awake?.takeIf { it.isHeld }?.release() }
        super.onDestroy()
    }

    companion object {
        fun ensureRunning(context: Context) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, UploadService::class.java)) }
                .onFailure { android.util.Log.w("CookiesUploads", "No upload service", it) }
        }
    }
}
