package app.cookies.browser.downloads

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** A download that was cut short leaves nothing of a sign-in on the phone, and loses nothing of what it had. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LeftoversTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun whatASignInLeftGoesAndTheVideoStays() {
        val older = File(context.getExternalFilesDir(null), "site/12/known.json")
        val video = File(older.parentFile, "Title.f137.mp4.part")
        val answer = File(context.noBackupFilesDir, "site-answers/13.json")
        val cookies = File(context.cacheDir, "site-cookies-1.txt")
        for (f in listOf(older, video, answer, cookies)) { f.parentFile!!.mkdirs(); f.writeText("x") }
        val engine = SiteEngine(context) { null }
        engine.tidyUp()
        for (f in listOf(older, answer, cookies)) assertFalse(f.path, f.exists())
        assertTrue("what was downloaded already stays", video.exists())
        // Only at the start: what's made later is in use.
        answer.writeText("x"); engine.tidyUp()
        assertTrue(answer.exists())
    }
}
