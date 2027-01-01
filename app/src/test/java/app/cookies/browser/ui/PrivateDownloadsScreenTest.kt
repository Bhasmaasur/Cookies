package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.Sheet
import app.cookies.browser.downloads.DownloadItem
import app.cookies.browser.downloads.DownloadStatus
import app.cookies.browser.downloads.PrivateSession
import app.cookies.browser.ui.theme.CookiesTheme
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** The Downloads page names a private tab's download only in front of that private tab. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class PrivateDownloadsScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun item(id: Long, name: String, session: PrivateSession?) =
        DownloadItem(id, "https://a.example/$name", name, false, 0, null, null, false, session).apply { status = DownloadStatus.PAUSED }

    private fun page(named: Boolean) {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        val items = listOf(item(1, "diary.pdf", PrivateSession(OkHttpClient())), item(2, "book.pdf", null))
        compose.setContent {
            CookiesTheme(dark = true, reduceMotion = true) { Box { DownloadsContent(items, DownloadActions({}, {}, {}, {}, {}, { _, _ -> }), {}, {}, {}, { named }) } }
        }
        compose.waitForIdle()
    }

    private fun count(text: String) = compose.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().size

    @Test fun elsewhereItIsNotNamed() {
        page(named = false)
        compose.onNodeWithText("book.pdf", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Private download", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("From private tabs", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(0, count("diary.pdf"))
    }

    @Test fun inThePrivateTabItIs() {
        page(named = true)
        compose.onNodeWithText("diary.pdf", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(0, count("Private download"))
    }
}

/** What a tab starts carries on as that tab's visitor. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class PrivateDownloadsStartTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun whatAPrivateTabStartsBelongsToIt() {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            lateinit var ctl: BrowserController
            s.onActivity { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3))
            s.onActivity {
                ctl.settings.askBeforeDownload = true
                val normal = ctl.newTab()
                ctl.onDownloadRequested(normal, "https://a.example/book.pdf", null, null, "application/pdf", 10)
                assertNull((ctl.sheet as Sheet.DownloadPrompt).session)
                val secret = ctl.newTab(private = true)
                ctl.onDownloadRequested(secret, "https://a.example/diary.pdf", null, null, "application/pdf", 10)
                val session = (ctl.sheet as Sheet.DownloadPrompt).session
                assertSame(ctl.sessionOf(secret), session)
                ctl.onDownloadRequested(secret, "data:application/pdf;base64,JVBERi0=", null, null, null, 10)
                assertSame(session, (ctl.sheet as Sheet.DownloadPrompt).session)
                // The next private tabs are someone else.
                ctl.sheet = null
                ctl.privateDataPending = true
                ctl.closeTab(secret)
                assertNotSame(session, ctl.sessionOf(ctl.newTab(private = true)))
            }
        }
    }
}
