package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.CookiesApp
import app.cookies.browser.MainActivity
import app.cookies.browser.Screen
import app.cookies.browser.Sheet
import app.cookies.browser.downloads.DownloadItem
import app.cookies.browser.downloads.DownloadStatus
import app.cookies.browser.updates.PlayUpdates
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.testing.FakeAppUpdateManager
import com.google.android.play.core.install.model.AppUpdateType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** Google's own stand-in for Google Play. Nothing here reaches a store. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h880dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayUpdatePromptTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var ctl: BrowserController
    private lateinit var play: FakeAppUpdateManager

    private val newer = 9_999

    @Before fun standIn() {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        compose.mainClock.autoAdvance = false
        play = FakeAppUpdateManager(RuntimeEnvironment.getApplication())
        PlayUpdates.manager = { play }
    }

    @After fun close() {
        if (::scenario.isInitialized) scenario.close()
        PlayUpdates.manager = AppUpdateManagerFactory::create
    }

    private fun settle(ms: Long = 3_000) {
        repeat((ms / 50).toInt()) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            compose.mainClock.advanceTimeBy(50)
        }
    }

    private fun launch(before: (CookiesApp) -> Unit = {}) {
        before(RuntimeEnvironment.getApplication() as CookiesApp)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        scenario.onActivity { a ->
            ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController
        }
        settle()
    }

    private fun reopen() {
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        settle(500)
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        settle()
    }

    private fun message() = ctl.message?.text

    private fun accept() {
        play.setUpdateAvailable(newer, AppUpdateType.FLEXIBLE)
        launch()
        assertTrue("Google's popup is asked for", play.isConfirmationDialogVisible)
        play.userAcceptsUpdate()
        settle(1_000)
    }

    @Test fun withNothingNewerNobodyIsAsked() {
        play.setUpdateNotAvailable()
        launch()
        assertFalse(play.isConfirmationDialogVisible)
        compose.onNodeWithText("Update ready").assertDoesNotExist()
        assertNull(message())
    }

    @Test fun anUpdateIsOfferedFetchedWhileBrowsingAndGoesInOnlyAfterAYes() {
        accept()
        assertEquals(AppUpdateType.FLEXIBLE, play.typeForUpdateInProgress)
        assertEquals("Downloading the update. You can go on browsing.", message())
        play.downloadStarts()
        settle(6_000)
        compose.onNodeWithText("Update ready").assertDoesNotExist()
        play.downloadCompletes()
        settle()
        compose.onNodeWithText("Update ready").assertExists()
        compose.onNodeWithText("Cookies restarts to finish it. Your tabs come back.").assertExists()
        compose.onNodeWithTag("logo").assertExists()
        assertFalse("Cookies never restarts by itself", play.isInstallSplashScreenVisible)
        compose.onNodeWithText("Restart").performClick()
        settle(500)
        assertTrue(play.isInstallSplashScreenVisible)
    }

    @Test fun noThanksHoldsForADay() {
        play.setUpdateAvailable(newer, AppUpdateType.FLEXIBLE)
        launch()
        assertTrue(play.isConfirmationDialogVisible)
        play.userRejectsUpdate()
        assertFalse(play.isConfirmationDialogVisible)
        reopen()
        assertFalse("Not asked again straight away", play.isConfirmationDialogVisible)
        ctl.settings.deferredUpdateAt = System.currentTimeMillis() - Duration.ofHours(25).toMillis()
        reopen()
        assertTrue("A day later", play.isConfirmationDialogVisible)
    }

    @Test fun aStillNewerVersionIsAskedAboutAtOnce() {
        play.setUpdateAvailable(newer, AppUpdateType.FLEXIBLE)
        launch()
        play.userRejectsUpdate()
        play.setUpdateAvailable(newer + 1, AppUpdateType.FLEXIBLE)
        reopen()
        assertTrue(play.isConfirmationDialogVisible)
    }

    @Test fun laterKeepsTheDownloadedUpdateForAnotherDay() {
        accept()
        play.downloadStarts()
        play.downloadCompletes()
        settle(4_000)
        compose.onNodeWithText("Later").performClick()
        settle(500)
        compose.onNodeWithText("Update ready").assertDoesNotExist()
        reopen()
        compose.onNodeWithText("Update ready").assertDoesNotExist()
        ctl.settings.deferredUpdateAt = System.currentTimeMillis() - Duration.ofHours(25).toMillis()
        settle()
        compose.onNodeWithText("Update ready").assertExists()
        assertFalse(play.isInstallSplashScreenVisible)
    }

    @Test fun aDownloadThatFinishedWhileCookiesWasAwayIsPickedUp() {
        play.setUpdateAvailable(newer, AppUpdateType.FLEXIBLE)
        // Accepted and fetched before this start of Cookies: only Google Play remembers.
        launch()
        play.userAcceptsUpdate()
        play.downloadStarts()
        settle(500)
        scenario.close()
        play.downloadCompletes()
        launch()
        compose.onNodeWithText("Update ready").assertExists()
    }

    @Test fun aFailedDownloadIsSaidOnceAndChangesNothing() {
        accept()
        play.downloadStarts()
        play.downloadFails()
        // (Once the message about the download has gone.)
        for (i in 1..100) if (ctl.message?.actionLabel == null) settle(50)
        assertEquals("The update didn\u2019t work out", message())
        assertEquals("Google Play", ctl.message?.actionLabel)
        settle(6_000)
        assertNull(message())
        compose.onNodeWithText("Update ready").assertDoesNotExist()
        assertFalse(play.isInstallSplashScreenVisible)
    }

    @Test fun aCancelledDownloadGoesQuietly() {
        accept()
        play.downloadStarts()
        play.userCancelsDownload()
        settle(6_000)
        assertNull(message())
        compose.onNodeWithText("Update ready").assertDoesNotExist()
        assertFalse(play.isConfirmationDialogVisible)
    }

    @Test fun privateTabsAndTorKeepGooglePlayOut() {
        play.setUpdateAvailable(newer, AppUpdateType.FLEXIBLE)
        launch { it.settings.useTor = true }
        assertFalse("Not over Tor", play.isConfirmationDialogVisible)
        val normal = requireNotNull(ctl.current)
        scenario.onActivity { ctl.newTab(private = true); ctl.settings.useTor = false }
        settle()
        assertFalse("Not over a private tab", play.isConfirmationDialogVisible)
        scenario.onActivity { ctl.selectTab(normal) }
        settle()
        assertTrue(play.isConfirmationDialogVisible)
    }

    @Test fun theQuestionWaitsForAQuietMoment() {
        play.setUpdateAvailable(newer, AppUpdateType.FLEXIBLE)
        launch { it.settings.useTor = true }
        scenario.onActivity { ctl.sheet = Sheet.Menu; ctl.settings.useTor = false }
        settle()
        assertFalse("Not over the menu", play.isConfirmationDialogVisible)
        scenario.onActivity { ctl.sheet = null; ctl.open(Screen.SETTINGS) }
        settle()
        assertFalse("Not over a screen", play.isConfirmationDialogVisible)
        scenario.onActivity { ctl.closeScreen(); ctl.editingAddress = true }
        settle()
        assertFalse("Not while typing", play.isConfirmationDialogVisible)
        scenario.onActivity { ctl.editingAddress = false }
        settle()
        assertTrue(play.isConfirmationDialogVisible)
    }

    @Test fun aRestartWaitsForDownloadsAndSaysWhatCloses() {
        accept()
        val file = DownloadItem(1L, "https://example.com/big.zip", "big.zip", false, 0L, null, null, false).apply { status = DownloadStatus.RUNNING }
        scenario.onActivity {
            val normal = ctl.current!!
            ctl.newTab(private = true)
            ctl.selectTab(normal)
            ctl.downloads.items.add(file)
        }
        play.downloadStarts()
        play.downloadCompletes()
        settle(8_000)
        compose.onNodeWithText("Update ready").assertDoesNotExist()
        scenario.onActivity { file.status = DownloadStatus.COMPLETED }
        settle(8_000)
        compose.onNodeWithText("Update ready").assertExists()
        compose.onNodeWithText("Cookies restarts to finish it. Your tabs come back, private ones don\u2019t.").assertExists()
    }

    @Test fun someoneWhoDoesntReopenTabsIsToldTheyClose() {
        accept()
        scenario.onActivity { ctl.settings.restoreTabs = false }
        play.downloadStarts()
        play.downloadCompletes()
        settle(5_000)
        compose.onNodeWithText("Cookies restarts to finish it. Your open tabs will be closed.").assertExists()
    }

    @Test fun withoutGooglePlayNothingHappens() {
        PlayUpdates.manager = AppUpdateManagerFactory::create
        launch()
        settle(6_000)
        assertNull(message())
        compose.onNodeWithText("Update ready").assertDoesNotExist()
        assertEquals("", ctl.settings.deferredUpdateVersion)
    }
}
