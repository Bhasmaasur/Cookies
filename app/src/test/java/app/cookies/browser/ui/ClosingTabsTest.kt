package app.cookies.browser.ui

import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.view.View
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.Sheet
import app.cookies.browser.browser.BrowserTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** Closing tabs in every way there is, bringing them back, and what gives way when another app opens a link. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class ClosingTabsTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()

    private fun idle(seconds: Int = 1) {
        compose.mainClock.autoAdvance = false
        repeat(seconds * 4) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250)); compose.mainClock.advanceTimeBy(250) }
        compose.waitForIdle()
    }

    private fun with(test: (ActivityScenario<MainActivity>, BrowserController) -> Unit) {
        val s = ActivityScenario.launch(MainActivity::class.java)
        idle()
        var c: BrowserController? = null
        s.onActivity { a -> c = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        test(s, c!!)
        s.close()
    }

    /** A tab that hasn't been opened since Cookies started: it has no page yet. */
    private fun BrowserController.sleeping(id: Long, name: String) =
        BrowserTab(id, "https://$name.example/", name.uppercase()).also { tabs.add(it) }

    @Test fun aGroupTakesTheWindowsOverItsTabsAlong() = with { s, ctl ->
        s.onActivity {
            ctl.load(ctl.current!!, "https://a.example/")
            ctl.sleeping(900, "b")
            ctl.groupTabs(listOf(ctl.current!!))
            ctl.openOver("https://sign-in.example/")
        }
        assertEquals(1, ctl.windows.size)
        s.onActivity { ctl.closeGroup(ctl.groups.single(), undoable = true) }
        idle()
        assertTrue("a window nobody can see went on running", ctl.windows.isEmpty())
        assertEquals(900L, ctl.currentId)
    }

    @Test fun closingSeveralDoesNotOpenTheOnesInBetween() = with { s, ctl ->
        var b: BrowserTab? = null
        s.onActivity {
            ctl.load(ctl.current!!, "https://a.example/")
            b = ctl.sleeping(900, "b"); ctl.sleeping(901, "c")
            ctl.closeTabs(listOf(ctl.current!!, b!!))
        }
        idle()
        assertEquals("https://b.example/", b!!.pendingUrl)
        assertEquals(901L, ctl.currentId)
        s.onActivity { ctl.message!!.action!!.invoke() }
        assertEquals(listOf("https://a.example/", "https://b.example/", "https://c.example/"), ctl.tabs.map { it.url })
        assertTrue("they sleep until you go to them", ctl.tabs.take(2).all { it.webView == null })
        assertEquals("B", ctl.tabs[1].title)
        assertEquals("the tab you were on stays in front", 901L, ctl.currentId)
    }

    @Test fun undoBringsAClosedTabBackWhereItWas() = with { s, ctl ->
        s.onActivity { ctl.load(ctl.current!!, "https://a.example/"); ctl.sleeping(900, "b"); ctl.sleeping(901, "c") }
        val a = ctl.currentId
        s.onActivity { ctl.sheet = Sheet.Tabs; ctl.closeTab(ctl.tabs[1], undoable = true); ctl.message!!.action!!.invoke() }
        assertEquals(listOf("https://a.example/", "https://b.example/", "https://c.example/"), ctl.tabs.map { it.url })
        assertEquals("closed behind the page you're on, it comes back behind it", a, ctl.currentId)
        // The one in front comes back in front.
        s.onActivity { ctl.closeTab(ctl.current!!, undoable = true) }
        assertFalse(ctl.currentId == a)
        s.onActivity { ctl.message!!.action!!.invoke() }
        assertEquals("https://a.example/", ctl.current!!.url)
        assertNotNull(ctl.current!!.webView)
    }

    @Test fun aLinkFromAnotherAppIsNotHiddenBehindWhatWasOpen() = with { s, ctl ->
        s.onActivity {
            ctl.editingAddress = true
            ctl.handleIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://from-elsewhere.example/")))
        }
        idle()
        assertFalse("the keyboard and the address box lay over the page", ctl.editingAddress)
        assertEquals("https://from-elsewhere.example/", ctl.current!!.url)
        // With a video over the whole screen.
        var left = false
        s.onActivity { a ->
            ctl.enterFullscreen(View(a)) { left = true }
            ctl.handleIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://another.example/")))
        }
        idle()
        assertNull("the video stayed on top of the new page", ctl.fullscreenView)
        assertTrue("its page knows", left)
    }

    @Test fun aPictureInsideItsAddressCanBeSaved() = with { s, ctl ->
        shadowOf(android.webkit.MimeTypeMap.getSingleton()).addExtensionMimeTypeMapping("png", "image/png")
        s.onActivity { ctl.settings.askBeforeDownload = true; ctl.downloadImage("data:image/png;base64,iVBORw0KGgo=", "https://a.example/") }
        val asked = ctl.sheet as Sheet.DownloadPrompt
        assertEquals("image.png", asked.fileName)
        assertEquals("image/png", asked.mime)
        s.onActivity { ctl.downloadImage("https://a.example/cat.jpg", "https://a.example/") }
        assertEquals("https://a.example/", (ctl.sheet as Sheet.DownloadPrompt).referer)
    }
}
