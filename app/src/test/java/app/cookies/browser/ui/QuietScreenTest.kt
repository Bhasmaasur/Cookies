package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * On a page full of trackers the browser's own UI settles: no animation keeps asking for frames.
 * (WebView draws in the app's window, so a UI redrawing every frame redraws the page every frame.)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class QuietScreenTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    private fun advance(ms: Long) {
        compose.mainClock.autoAdvance = false
        var left = ms
        while (left > 0) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)); compose.mainClock.advanceTimeBy(100); left -= 100 }
    }

    private fun framesWanted(): Int = runBlocking {
        Recomposer.runningRecomposers.value.count { it.state.first() == Recomposer.State.PendingWork }
    }

    @Test fun trackerHeavyPageLetsTheScreenRest() {
        val s = ActivityScenario.launch(MainActivity::class.java)
        advance(1000)
        var c: BrowserController? = null
        s.onActivity { a -> c = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        val ctl = c!!
        s.onActivity { ctl.submit("https://news.example/") }
        advance(2000)
        s.onActivity { ctl.current!!.loading = false; ctl.current!!.progress = 1f; ctl.current!!.blocked = 40 }
        advance(3000)
        // Settling: the shield fills, glows and breathes a few times, then rests.
        advance(12_000)
        assertEquals("the UI still wants frames on a page full of trackers", 0, framesWanted())
        s.onActivity { ctl.current!!.blocked = 80 }
        advance(12_000)
        assertEquals(0, framesWanted())
        s.close()
    }

    /** The glow behind the cookie went on for as long as the home page was open, and the whole screen was drawn again for it, all the time. */
    @Test fun theCookiesGlowComesToRest() {
        val seen = generateSequence(0L) { it + 8 }.map(::glowAt).takeWhile { it != null }.map { it!! }.toList()
        assertTrue("it breathes for a few seconds", seen.size * 8 in 8_000..15_000)
        assertTrue(seen.all { it in 0.19f..0.43f })
        // A screen that shows 120 pictures a second has far fewer to draw.
        val drawn = seen.zipWithNext().count { (a, b) -> a != b }
        assertTrue("$drawn", drawn < seen.size / 5)
        assertTrue("without a jump", seen.zipWithNext().all { (a, b) -> kotlin.math.abs(a - b) < 0.011f })
        assertEquals("where it stays", 0.30f, seen.last(), 0.011f)
    }
}
