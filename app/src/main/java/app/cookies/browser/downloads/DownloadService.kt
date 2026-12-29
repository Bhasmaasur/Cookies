package app.cookies.browser.downloads

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.cookies.browser.CookiesApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Keeps downloads alive while the app is in the background, with a progress notification. */
class DownloadService : Service() {
    private val scope = MainScope()
    private var loop: Job? = null
    private val awake by lazy { StayAwake(this, "cookies:download") }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val repo = CookiesApp.instance.downloads
        // Android can refuse a foreground service (Android 15 caps data-sync time per day, and some
        // phones refuse it from the background). Unhandled, that refusal crashed the whole app; now the
        // downloads simply carry on while the app is open.
        val started = runCatching {
            ServiceCompat.startForeground(
                this, Notifications.PROGRESS_ID, Notifications.progress(this, repo.items),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        }
        if (started.isFailure) {
            android.util.Log.w("CookiesDownloads", "Foreground service refused", started.exceptionOrNull())
            loop?.cancel(); loop = null
            stopSelf(startId)
            return START_NOT_STICKY
        }
        up = true
        if (loop?.isActive != true) {
            loop = scope.launch {
                while (true) {
                    awake.hold()
                    delay(1000)
                    if (!repo.hasActive()) {
                        awake.letGo()
                        ServiceCompat.stopForeground(this@DownloadService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        stopSelf()
                        loop = null
                        break
                    }
                    runCatching { Notifications.update(this@DownloadService, Notifications.progress(this@DownloadService, repo.items)) }
                }
            }
        }
        return START_NOT_STICKY
    }

    /** Android 15 caps background data-sync time; pause cleanly instead of being killed. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        runCatching { CookiesApp.instance.downloads.pauseAll() }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        up = false
        scope.cancel()
        awake.letGo()
        super.onDestroy()
    }

    companion object {
        /** It's running, with its notification. */
        @Volatile var up = false
            private set

        fun ensureRunning(context: Context) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, DownloadService::class.java)) }
        }
    }
}

class DownloadActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_PAUSE_ALL) CookiesApp.instance.downloads.pauseAll()
    }

    companion object { const val ACTION_PAUSE_ALL = "app.cookies.browser.PAUSE_ALL" }
}
