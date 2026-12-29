package app.cookies.browser.downloads

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock

/**
 * Keeps the phone and its Wi-Fi at work while files are on their way, for the services of uploads and downloads.
 *
 * With the screen off, a phone sleeps between two pieces of a file, and its Wi-Fi only listens a few times a second: a
 * transfer then goes at a fraction of its speed. Held for a minute at a time, so that nothing stays awake by mistake.
 */
internal class StayAwake(private val context: Context, private val name: String) {
    private val phone: PowerManager.WakeLock? by lazy {
        runCatching { context.getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, name).apply { setReferenceCounted(false) } }.getOrNull()
    }

    /** From Android 14 on the phone sees to this by itself (what was asked for here means something else there). */
    private val wifi: WifiManager.WifiLock? by lazy {
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT >= 34) null
        else runCatching { context.applicationContext.getSystemService(WifiManager::class.java).createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, name).apply { setReferenceCounted(false) } }.getOrNull()
    }

    val holding: Boolean get() = phone?.isHeld == true

    private var saidAt = 0L

    /** To be said again within a minute; every second is fine too. */
    fun hold() {
        val now = SystemClock.elapsedRealtime()
        if (holding && now - saidAt < HOLD_MS / 3) return
        saidAt = now
        runCatching { phone?.acquire(HOLD_MS) }
        runCatching { wifi?.takeIf { !it.isHeld }?.acquire() }
    }

    fun letGo() {
        runCatching { phone?.takeIf { it.isHeld }?.release() }
        runCatching { wifi?.takeIf { it.isHeld }?.release() }
    }

    private companion object { const val HOLD_MS = 60_000L }
}
