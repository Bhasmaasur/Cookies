package app.cookies.browser.downloads

import android.os.Looper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** An upload is seen by what Cookies sends after files were picked, on whatever site, and kept going until it's over. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class UploadKeeperTest {
    private var sent = 0L
    private var received = 0L
    private var started = 0
    private val keeper = UploadKeeper(RuntimeEnvironment.getApplication(), { sent }, { received }, { started++ })

    /** [seconds] in which the phone sends [up] and receives [down] bytes a second. */
    private fun pass(seconds: Int, up: Long = 0, down: Long = 0) = repeat(seconds * 2) {
        sent += up / 2; received += down / 2
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
    }

    @Test fun aBigFileKeepsCookiesAwakeUntilItsSent() {
        keeper.picked(7)
        pass(6, up = 1_000_000, down = 20_000)
        assertTrue(keeper.active); assertEquals(1, started); assertEquals(7, keeper.tabId)
        assertTrue("${keeper.total}", keeper.total in 4_000_000..6_000_000); assertTrue("${keeper.speed}", keeper.speed in 700_000..1_300_000)
        // The site takes the first file in, then the next one goes.
        pass(15); assertTrue("between two files", keeper.active)
        pass(6, up = 300_000); assertTrue(keeper.active); assertEquals("one notification", 1, started)
        pass(40); assertFalse("it's over", keeper.active)
    }

    @Test fun nothingWithoutPickedFilesOrForSomethingSmall() {
        pass(20, up = 2_000_000); assertFalse(keeper.active)
        keeper.picked(1)
        pass(1, up = 200_000); pass(20); assertFalse("a photo is gone in a moment", keeper.active)
        pass(20, up = 60_000, down = 3_000_000); assertFalse("a film playing", keeper.active)
        assertEquals(0, started)
    }

    @Test fun itStopsLookingWhenThePageNeverSends() {
        keeper.picked(1); pass(11 * 60)
        pass(20, up = 1_000_000); assertFalse(keeper.active)
        keeper.picked(2); pass(6, up = 1_000_000); assertTrue("until files are picked again", keeper.active)
    }
}
