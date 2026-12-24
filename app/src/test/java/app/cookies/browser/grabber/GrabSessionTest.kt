package app.cookies.browser.grabber

import android.app.Application
import app.cookies.browser.GrabSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Exercise the selection model independently of the activity and its Compose test clock. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class GrabSessionTest {
    @Test fun grabberKeepsOnePickAcrossRankingChangesAndRescans() {
        val s = GrabSession(1L, "https://site.test", "Page")
        val a = GrabItem("https://site.test/clip.mp4", GrabKind.VIDEO)
        val b = GrabItem("https://site.test/clip.webm", GrabKind.VIDEO)
        s.replaceResults(listOf(a,b))
        s.pickBest(s.groups())
        assertEquals(listOf(a), s.selectedItems())
        s.sizes[b.url] = 20000L
        assertEquals(listOf(b), s.selectedItems())
        s.choose(s.groups().single(), a)
        s.replaceResults(listOf(b,a))
        assertEquals(listOf(a), s.selectedItems())
        s.pickBest(s.groups())
        assertEquals(listOf(b), s.selectedItems())
        s.replaceResults(emptyList())
        assertTrue(s.selectedItems().isEmpty())
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
    }
}
