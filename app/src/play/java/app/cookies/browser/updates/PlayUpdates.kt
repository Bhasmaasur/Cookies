package app.cookies.browser.updates

import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

internal sealed interface StoreUpdate {
    /** Nothing newer, or Google Play isn't there to say so. */
    data object None : StoreUpdate
    /** A newer version is out. Google Play's answer is good for asking once. */
    class Offered(val info: AppUpdateInfo) : StoreUpdate
    /** Someone said yes, and it's on its way. */
    data object Coming : StoreUpdate
    /** It's on the phone, and goes in when Cookies restarts. */
    data object Ready : StoreUpdate
}

/**
 * Updates of the Google Play edition. The Google Play app looks for them, asks with its own popup, downloads and installs:
 * Cookies only says when. What's going on is remembered by Google Play, so a new one of these finds it again.
 */
internal class PlayUpdates(private val play: AppUpdateManager) {
    var state by mutableStateOf<StoreUpdate>(StoreUpdate.None)
        private set
    /** The newer version's number, as far as Google Play has told. */
    var code = 0
        private set
    /** What to say about it in passing. Stays until it has been [told]. */
    var news by mutableStateOf<News?>(null)
        private set

    enum class News { STARTED, FAILED }

    private var looking = false
    private var asked = false
    private val listener = InstallStateUpdatedListener { now -> heard(now.installStatus()) }

    fun start() = play.registerListener(listener)
    fun stop() = play.unregisterListener(listener)

    /** Without Google Play, its account or a connection there's no answer, and what was known stands. */
    fun look() {
        if (looking) return
        looking = true
        play.appUpdateInfo.addOnCompleteListener { task ->
            looking = false
            if (!task.isSuccessful) return@addOnCompleteListener
            val info = task.result
            code = info.availableVersionCode()
            state = when (info.installStatus()) {
                InstallStatus.DOWNLOADED -> StoreUpdate.Ready
                InstallStatus.PENDING, InstallStatus.DOWNLOADING, InstallStatus.INSTALLING -> StoreUpdate.Coming
                else -> if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE))
                    StoreUpdate.Offered(info) else StoreUpdate.None
            }
        }
    }

    private fun heard(status: Int) {
        when (status) {
            InstallStatus.PENDING, InstallStatus.DOWNLOADING, InstallStatus.INSTALLING -> {
                state = StoreUpdate.Coming
                if (asked) news = News.STARTED
                asked = false
            }
            InstallStatus.DOWNLOADED -> { state = StoreUpdate.Ready; news = null }
            InstallStatus.FAILED -> { state = StoreUpdate.None; news = News.FAILED }
            InstallStatus.CANCELED, InstallStatus.INSTALLED -> { state = StoreUpdate.None; news = null }
        }
    }

    /** Google Play's own popup. The download it starts leaves Cookies free to use. */
    fun ask(answer: ActivityResultLauncher<IntentSenderRequest>) {
        val offer = state as? StoreUpdate.Offered ?: return
        state = StoreUpdate.None
        asked = true
        runCatching { play.startUpdateFlowForResult(offer.info, answer, AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()) }
    }

    /** Closes Cookies and opens the new version. Only ever after a yes. */
    fun restart() {
        play.completeUpdate().addOnFailureListener { news = News.FAILED }
    }

    fun told() { news = null }

    companion object {
        /** Google's own. Tests put its stand-in here. */
        @VisibleForTesting var manager: (Context) -> AppUpdateManager = AppUpdateManagerFactory::create

        /** For someone who keeps Cookies open all day. Otherwise it looks whenever Cookies comes to the front. */
        const val LOOK_AGAIN_MS = 3_600_000L
    }
}
