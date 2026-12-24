package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.Screen
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.GrabSession
import app.cookies.browser.grabber.GrabItem
import app.cookies.browser.grabber.GrabKind
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** The group bar at the bottom, Back from a Grabber preview, the menu, and sites that check for ad blockers. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GroupBarFlowTest {
    @get:Rule val compose = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>

    private fun idle(seconds: Int = 1) {
        compose.mainClock.autoAdvance = false
        repeat(seconds * 4) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250)); compose.mainClock.advanceTimeBy(250) }
    }

    private fun start(): BrowserController {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        scenario = ActivityScenario.launch(MainActivity::class.java)
        idle()
        var c: BrowserController? = null
        scenario.onActivity { a -> c = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        return c!!
    }

    private fun ui(block: () -> Unit) { scenario.onActivity { block() }; idle() }
    @After fun close() { runCatching { scenario.close() } }

    private fun grouped(ctl: BrowserController): List<app.cookies.browser.browser.BrowserTab> {
        ui {
            ctl.current!!.let { ctl.load(it, "https://a.example/") }
            listOf("b", "c", "other").forEach { n -> ctl.newTab("https://$n.example/", select = false) }
        }
        val tabs = ctl.tabs.toList()
        ui { ctl.groupTabs(tabs.take(3)) }
        return tabs
    }

    @Test fun switchCloseAndAddFromTheBar() {
        val ctl = start()
        compose.onAllNodesWithContentDescription("New tab in this group").fetchSemanticsNodes().let { assertTrue("no group, no bar", it.isEmpty()) }
        val (a, b, c, other) = grouped(ctl)
        val g = ctl.group(a.groupId)!!
        assertTrue(ctl.groupBarShowing)
        picture("group-bar")

        // Tap another tab's icon.
        compose.onNodeWithContentDescription("New tab in this group").assertExists()
        ui { ctl.selectTab(b) }
        assertSame(b, ctl.current)
        // × closes the open one and stays in the group, though another tab is its neighbour too.
        compose.onAllNodesWithContentDescription("Close this tab", useUnmergedTree = true).fetchSemanticsNodes().let { assertEquals("only the open tab has it", 1, it.size) }
        ui { ctl.selectTab(c) }
        compose.onNodeWithContentDescription("Close this tab", useUnmergedTree = true).performClick()
        idle()
        assertFalse(c in ctl.tabs)
        assertSame("the group's last tab closed: the one before it, not the tab outside", b, ctl.current)
        // Undo: back in its place in the group.
        val undo = ctl.message!!
        ui { undo.action!!.invoke() }
        assertEquals(listOf("https://a.example/", "https://b.example/", "https://c.example/"), ctl.tabsIn(g).map { it.pendingUrl ?: it.url })
        assertEquals(other, ctl.tabs.last())
        // + adds one to the group and opens it.
        compose.onNodeWithContentDescription("New tab in this group").performClick()
        idle()
        assertEquals(4, ctl.tabsIn(g).size)
        assertEquals(g.id, ctl.current!!.groupId)
        assertTrue("the bar stays on the new tab's page", ctl.groupBarShowing)
        // A tab outside the group: no bar.
        ui { ctl.selectTab(other) }
        assertFalse(ctl.groupBarShowing)
    }

    @Test fun theArrowOpensTheGroupInTheSwitcher() {
        val ctl = start()
        val a = grouped(ctl).first()
        val g = ctl.group(a.groupId)!!
        compose.onNodeWithContentDescription("Show the group \u201c${g.name}\u201d").performClick()
        idle()
        assertEquals(app.cookies.browser.Sheet.Tabs, ctl.sheet)
        assertTrue("its tabs are listed", compose.onAllNodesWithText("b.example", substring = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun theBarIsThereWithEveryToolbar() {
        val ctl = start()
        grouped(ctl)
        for (top in listOf(true, false)) for (glass in listOf(true, false)) {
            ui { ctl.settings.toolbarOnTop = top; ctl.settings.liquidGlass = glass }
            compose.onNodeWithContentDescription("New tab in this group").assertExists()
            picture("group-bar-${if (top) "top" else "bottom"}-${if (glass) "glass" else "solid"}")
            val bar = compose.onNodeWithContentDescription("New tab in this group").fetchSemanticsNode().boundsInRoot
            assertTrue("at the bottom of the screen (top=$top glass=$glass): $bar", bar.top > 1600 * 0.8f)
        }
    }

    // ---- Grabber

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
    }


    @Test fun grabberSelectBestOnlyMarksMatchingItemsAndReviewShowsAllPicks() {
        val ctl = start()
        ui { ctl.load(ctl.current!!, "https://films.example/") }
        ui { ctl.openGrabber() }
        val s = ctl.grab!!
        val base = "https://films.example/"
        val items = listOf("River-480p.mp4", "River-1080p.mp4", "River-1080p.mp4?sig=two", "Hill-720p.mp4").map {
            GrabItem(base + it, GrabKind.VIDEO)
        }
        ui {
            s.scanning = false
            items.forEachIndexed { i, v -> s.sizes[v.url] = listOf(5L, 20L, 20L, 10L)[i] * 1000000 }
            s.replaceResults(items)
            s.searchOpen = true
            s.search = "river"
        }
        compose.onNodeWithText("Select best").performClick()
        idle()
        assertEquals(1, s.selectedItems().size)
        assertTrue(s.selectedItems().single().url.contains("1080p"))
        compose.onNodeWithContentDescription("Close search").performClick()
        idle()
        compose.onNodeWithText("Select best").performClick()
        idle()
        assertEquals(2, s.selectedItems().size)
        picture("grabber")
        compose.onNodeWithText("2 selected").performClick()
        idle()
        assertTrue(s.selectedOnly)
        assertEquals("", s.search)
        assertEquals(2, s.selectedItems().size)
    }

    @Test fun backFromAPreviewReturnsToTheGrabber() {
        val ctl = start()
        ui { ctl.load(ctl.current!!, "https://films.example/") }
        val page = ctl.current!!
        ui { ctl.openGrabber() }
        val session = ctl.grab!!
        ui {
            session.scanning = false
            session.items.clear()
            session.items.add(GrabItem("https://films.example/one.mp4", GrabKind.VIDEO, label = "First film"))
            session.items.add(GrabItem("https://films.example/two.mp4", GrabKind.VIDEO, label = "Second film"))
            session.selected["https://films.example/two.mp4"] = true
        }
        compose.onAllNodesWithText("one", substring = true)[0].performTouchInput { longClick() }
        idle()
        assertEquals("the film plays in its own tab", "https://films.example/one.mp4", ctl.current!!.let { it.pendingUrl ?: it.url })
        assertTrue(ctl.screens.isEmpty())
        assertEquals(2, ctl.tabs.size)
        var handled = false
        ui { handled = ctl.handleBack() }
        assertTrue(handled)
        assertEquals("back in the Grabber", listOf(Screen.GRABBER), ctl.screens.toList())
        assertSame("the same list, with what was picked", session, ctl.grab)
        assertEquals(setOf("https://films.example/two.mp4"), session.selected.filterValues { it }.keys)
        assertSame(page, ctl.current)
        assertEquals("the preview's tab is gone", listOf(page), ctl.tabs.toList())
        // Back once more leaves the Grabber for the page, not a new tab.
        ui { ctl.handleBack() }
        assertTrue(ctl.screens.isEmpty())
        assertSame(page, ctl.current)
    }

    @Test fun theMenuHasNoAccounts() {
        val ctl = start()
        ui { ctl.load(ctl.current!!, "https://a.example/") }
        compose.onAllNodesWithContentDescription("Menu")[0].performClick()
        idle()
        compose.onNodeWithText("Settings").assertExists()
        assertTrue(compose.onAllNodesWithText("Accounts").fetchSemanticsNodes().isEmpty())
    }

    // ---- Sites that check for ad blockers

    @Test fun aWallIsRememberedAndOpensTheSiteAgainOnce() {
        val ctl = start()
        ui { ctl.load(ctl.current!!, "https://www.news.example/story") }
        val tab = ctl.current!!
        ui { ctl.onPageStarted(tab) }
        assertEquals("www.news.example", tab.pageHost)
        val shields = ctl.shields
        assertFalse(shields.isQuiet("www.news.example"))
        assertTrue(shields.siteScriptlets("www.news.example").let { "canRunAds" !in it })

        // The first one is closed on the page: nothing reloads.
        ui { ctl.onAdWall(tab, wholePage = false, times = 1) }
        assertTrue(shields.isQuiet("www.news.example"))
        assertTrue("the whole site", shields.isQuiet("cdn.news.example"))
        assertFalse(shields.isQuiet("news.other"))
        assertFalse(shields.isQuiet("example"))
        assertTrue("canRunAds" in shields.siteScriptlets("www.news.example"))
        assertEquals("", shields.genericCssFor("www.news.example", listOf("ad-banner"), emptyList()))
        assertNull(tab.wallReloadedFor)
        assertEquals("Closed a request to turn off your ad blocker", ctl.message!!.text)

        // It keeps coming back: once more from the start, and only once.
        ui { ctl.onAdWall(tab, wholePage = false, times = 3) }
        assertEquals(UrlUtils.site("www.news.example"), tab.wallReloadedFor)
        val reloads = shadowOf(tab.webView).reloadInvocations
        assertTrue(reloads >= 1)
        ui { ctl.onAdWall(tab, wholePage = false, times = 4) }
        assertEquals(reloads, shadowOf(tab.webView).reloadInvocations)
        // Nothing but the request even so: your choice, one tap away.
        ui { ctl.onAdWall(tab, wholePage = true, times = 0) }
        assertEquals("Allow ads here", ctl.message!!.actionLabel)
        val allow = ctl.message!!.action!!
        ui { allow() }
        assertFalse(shields.isOn("www.news.example"))
        assertFalse("nothing left to hide once its ads are allowed", "canRunAds" in shields.siteScriptlets("www.news.example"))
    }

    @Test fun privateTabsLeaveNoTraceAndClearingForgets() {
        val ctl = start()
        // (Robolectric's WebView has no private tabs: this is what one does.)
        ui { ctl.shields.setQuiet("www.secret.example", true, remember = false) }
        assertTrue(ctl.shields.isQuiet("secret.example"))
        assertEquals("not written down", emptySet<String>(), ctl.settings.adWallSites)
        ui { ctl.shields.setQuiet("news.example", true) }
        assertEquals(setOf("news.example"), ctl.settings.adWallSites)
        ui { ctl.shields.forgetQuietSites() }
        assertFalse(ctl.shields.isQuiet("news.example"))
        assertFalse(ctl.shields.isQuiet("secret.example"))
        // Off in Settings: nothing is treated specially, whatever was remembered.
        ui { ctl.shields.setQuiet("news.example", true); ctl.settings.passAdWalls = false }
        assertFalse(ctl.shields.isQuiet("news.example"))
    }

    @Test fun theSwitchInShields() {
        val ctl = start()
        ui { ctl.load(ctl.current!!, "https://www.news.example/story") }
        ui { ctl.onPageStarted(ctl.current!!); ctl.setQuietForCurrentSite(true) }
        assertTrue(ctl.shields.isQuiet("www.news.example"))
        ui { ctl.setQuietForCurrentSite(false) }
        assertFalse(ctl.shields.isQuiet("www.news.example"))
        assertNotNull(ctl.current)
    }

    /** What it looks like, for a person to look at: build/pictures/<name>.png. */
    private fun picture(name: String) = scenario.onActivity { a ->
        val v = a.window.decorView
        val node = android.graphics.RenderNode("p").apply { setPosition(0, 0, v.width, v.height) }
        v.draw(node.beginRecording()); node.endRecording()
        val reader = android.media.ImageReader.newInstance(v.width, v.height, android.graphics.PixelFormat.RGBA_8888, 1,
            android.hardware.HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or android.hardware.HardwareBuffer.USAGE_GPU_COLOR_OUTPUT)
        val r = android.graphics.HardwareRenderer()
        r.setSurface(reader.surface); r.setContentRoot(node)
        r.createRenderRequest().setWaitForPresent(true).syncAndDraw()
        reader.acquireNextImage()?.use { image ->
            val p = image.planes[0]
            val bmp = android.graphics.Bitmap.createBitmap(p.rowStride / p.pixelStride, v.height, android.graphics.Bitmap.Config.ARGB_8888)
            bmp.copyPixelsFromBuffer(p.buffer)
            java.io.File("build/pictures").mkdirs()
            java.io.FileOutputStream("build/pictures/$name.png").use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
        r.destroy(); reader.close()
    }
}
