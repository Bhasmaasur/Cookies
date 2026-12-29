package app.cookies.browser.ui

import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import androidx.compose.runtime.snapshots.ObserverHandle
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.AndroidUiDispatcher
import org.junit.rules.ExternalResource
import kotlin.coroutines.ContinuationInterceptor

/**
 * Compose's test rule first waits until nothing is about to change. What the app reads in the background as it starts can
 * change something before there is a screen to take note of it, and then the rule waited its full minute and gave up, now and then.
 * Goes before that rule, and takes note.
 */
class Noticed : ExternalResource() {
    private var watch: ObserverHandle? = null

    override fun before() {
        wake()
        val main = Handler(Looper.getMainLooper())
        watch = Snapshot.registerGlobalWriteObserver { main.post { Snapshot.sendApplyNotifications() } }
        Snapshot.sendApplyNotifications()
    }

    override fun after() { watch?.dispose() }

    /**
     * Between two tests the main thread's waiting work is thrown away. Compose's dispatcher, which lives on, could still count on
     * being called for some of it: then it never asked again, and nothing that moves by it moved in the tests after that.
     */
    private fun wake() {
        val ui = AndroidUiDispatcher.Main[ContinuationInterceptor]!!
        fun part(name: String) = ui.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(ui)
        if (part("scheduledTrampolineDispatch") == true || part("scheduledFrameDispatch") == true) (part("dispatchCallback") as Choreographer.FrameCallback).doFrame(System.nanoTime())
    }
}
