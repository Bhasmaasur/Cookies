package app.cookies.browser.data

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowActivityManager.ApplicationExitInfoBuilder

/** When the phone itself ends Cookies, the next start says why. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class ClosedByPhoneTest {
    private val app = ApplicationProvider.getApplicationContext<Context>()
    private val phone = app.getSystemService(ActivityManager::class.java)
    private var at = System.currentTimeMillis() + 60_000

    private fun ended(reason: Int, inFront: Boolean = true, process: String = app.packageName, status: Int = 0) {
        at += 1_000
        shadowOf(phone).addApplicationExitInfo(
            ApplicationExitInfoBuilder.newBuilder().setProcessName(process).setReason(reason).setStatus(status).setTimestamp(at).setPss(900L * 1024)
                // What the web engine leaves there, over anything of the app's.
                .setProcessStateSummary("159.0.8154.107\u0000\uFFFD4".toByteArray())
                .setImportance(if (inFront) ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND else ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED).build(),
        )
    }

    private fun told() = CrashLog.closedByPhone(app, "9.9")

    @Test fun saysWhyAndOnlyOnce() {
        assertNull(told())
        ended(ApplicationExitInfo.REASON_LOW_MEMORY)
        val report = told()!!
        assertTrue(report, report.startsWith("Cookies 9.9 was closed by the phone on ") && "Reason: The phone ran out of memory" in report && "Memory in use: 900 MB" in report)
        assertNull("told already", told())
        ended(ApplicationExitInfo.REASON_CRASH_NATIVE, status = 11)
        assertTrue("signal 11" in told()!!)
        ended(ApplicationExitInfo.REASON_ANR)
        assertTrue("answer in time" in told()!!)
    }

    @Test fun saysHowMuchWasOpenInItsOwnWords() {
        CrashLog.note(app, 3, 2)
        ended(ApplicationExitInfo.REASON_CRASH_NATIVE, status = 5)
        val report = told()!!
        assertTrue(report, "\nOpen: 3 tabs, 2 pages awake\n" in report && "159.0.8154.107\u0000" !in report)
    }

    @Test fun keepsQuietAboutTheOrdinaryEnds() {
        // Out of sight, apps are closed all the time; you swiped it away; its own crash has a report already.
        ended(ApplicationExitInfo.REASON_LOW_MEMORY, inFront = false)
        assertNull(told())
        for (r in listOf(ApplicationExitInfo.REASON_USER_REQUESTED, ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_EXIT_SELF)) { ended(r); assertNull(told()) }
        // A page's process isn't the app.
        ended(ApplicationExitInfo.REASON_LOW_MEMORY, process = app.packageName + ":page")
        assertNull(told())
        // One before the last start isn't news.
        ended(ApplicationExitInfo.REASON_LOW_MEMORY); ended(ApplicationExitInfo.REASON_USER_REQUESTED)
        assertNull(told())
        assertEquals(0, app.filesDir.listFiles().orEmpty().size)
    }
}
