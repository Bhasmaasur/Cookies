package app.cookies.browser.ui

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.snapshots.ObserverHandle
import androidx.compose.runtime.snapshots.Snapshot
import org.junit.rules.ExternalResource

/**
 * Compose's test rule first waits until nothing is about to change. What the app reads in the background as it starts can
 * change something before there is a screen to take note of it, and then the rule waited its full minute and gave up, now and then.
 * Goes before that rule, and takes note.
 */
class Noticed : ExternalResource() {
    private var watch: ObserverHandle? = null

    override fun before() {
        val main = Handler(Looper.getMainLooper())
        watch = Snapshot.registerGlobalWriteObserver { main.post { Snapshot.sendApplyNotifications() } }
        Snapshot.sendApplyNotifications()
    }

    override fun after() { watch?.dispose() }
}
