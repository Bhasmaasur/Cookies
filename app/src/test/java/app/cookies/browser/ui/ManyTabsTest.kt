package app.cookies.browser.ui

import android.app.ActivityManager
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.Sheet
import app.cookies.browser.browser.BrowserTab
import app.cookies.browser.browser.CookiesWebViewClient
import org.junit.After
import org.junit.Assert.assertEquals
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
import kotlin.random.Random

/** Many tabs and windows at once: however they were opened, only a handful of pages is awake. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h800dp")
class ManyTabsTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var ctl: BrowserController

    private fun idle(ms: Long = 1000, step: Long = 250) {
        compose.mainClock.autoAdvance = false
        var left = ms
        while (left > 0) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(step)); compose.mainClock.advanceTimeBy(step); left -= step }
    }

    private fun ui(ms: Long = 250, block: () -> Unit) { scenario.onActivity { block() }; idle(ms) }

    private fun start() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        idle()
        scenario.onActivity { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
        ui { ctl.load(ctl.current!!, "https://start.example/") }
        arrived(ctl.current!!)
    }

    @After fun close() { runCatching { scenario.close() } }

    private fun client(wv: WebView) = shadowOf(wv).webViewClient as CookiesWebViewClient

    private fun arrived(tab: BrowserTab, url: String = tab.url) {
        val wv = tab.webView ?: return
        client(wv).onPageStarted(wv, url, null)
        tab.webView?.let { client(it).onPageCommitVisible(it, url); client(it).onPageFinished(it, url) }
    }

    /** The page calls window.open(), or has a link that opens in a new tab. */
    private fun window(from: BrowserTab, url: String, dialog: Boolean) {
        val wv = from.webView ?: return
        val msg = Message.obtain(Handler(Looper.getMainLooper()))
        msg.obj = wv.WebViewTransport()
        if (!shadowOf(wv).webChromeClient!!.onCreateWindow(wv, dialog, true, msg)) return
        val w = (msg.obj as WebView.WebViewTransport).webView!!
        client(w).onPageStarted(w, url, null)
    }

    private val awake get() = (ctl.tabs + ctl.windows).count { it.webView != null }

    /** [free] MB left on a phone of 8 GB that starts to close apps at 200. */
    private fun memory(free: Long, low: Boolean = false) = shadowOf(ctl.activity.getSystemService(ActivityManager::class.java)).setMemoryInfo(
        ActivityManager.MemoryInfo().apply { availMem = free shl 20; threshold = 200L shl 20; totalMem = 8L shl 30; lowMemory = low },
    )

    @Test fun linksOpenedInTheBackground() {
        start()
        repeat(30) { i -> ui { ctl.openInNewTab("https://page$i.example/", select = false) } }
        assertEquals(31, ctl.tabs.size)
        assertEquals("every page stayed awake, until the phone had no memory left", 1 + BrowserController.MAX_BACKGROUND_PAGES, awake)
        // The first ones are there already: that's where you'll start reading. The others come once you go to them.
        assertTrue(ctl.tabs.take(6).all { it.webView != null })
        val last = ctl.tabs.last()
        assertEquals("https://page29.example/", last.pendingUrl)
        assertEquals("page29.example", last.displayTitle)
        ui { ctl.selectTab(last) }
        assertNotNull(last.webView)
        assertEquals("https://page29.example/", last.url)
        assertTrue("$awake", awake <= 1 + BrowserController.MAX_BACKGROUND_PAGES)
    }

    @Test fun aPageYouHaveSeenMakesRoomForOneYouHaveNot() {
        start()
        repeat(6) { i -> ui { ctl.openInNewTab("https://seen$i.example/", select = true) } }
        val seen = ctl.tabs.toList()
        ui { ctl.openInNewTab("https://new.example/", select = false) }
        assertNotNull(ctl.tabs.last().webView)
        assertNull("the longest unused one sleeps", seen[1].webView)
        assertEquals("and is there again when you go to it", "https://seen0.example/", seen[1].pendingUrl)
        assertEquals(1 + BrowserController.MAX_BACKGROUND_PAGES, awake)
    }

    @Test fun linksThatOpenNewTabs() {
        start()
        repeat(30) { i -> ui { window(ctl.current!!, "https://start.example/$i", false) } }
        assertEquals(31, ctl.tabs.size)
        assertEquals("each page that opened another stayed awake for good", 2 + BrowserController.MAX_BACKGROUND_PAGES, awake)
        val opener = ctl.tabs.first { it.id == ctl.current!!.openerId }
        assertNotNull("the page that opened this one", opener.webView)
        // Not even then: a payment tells the shop it's done.
        memory(free = 210, low = true)
        ui { ctl.trimMemory(80); ctl.enforceLiveLimit() }
        assertNotNull(opener.webView)
        assertEquals(2, awake)
    }

    @Test fun fewerPagesOnAPhoneShortOfMemory() {
        start()
        repeat(5) { i -> ui { ctl.openInNewTab("https://page$i.example/", select = false) } }
        assertEquals(6, awake)
        memory(free = 2_000)
        ui { ctl.enforceLiveLimit() }
        assertEquals("plenty left", 6, awake)
        memory(free = 450)
        ui { arrived(ctl.current!!) }
        assertEquals("nobody tells an app in front, it has to look", 3, awake)
        memory(free = 250)
        ui { ctl.openInNewTab("https://one-more.example/", select = false) }
        assertNull("it waits for you", ctl.tabs.last().webView)
        ui { ctl.selectTab(ctl.tabs.last()) }
        assertEquals("the one you're on is always there", listOf(ctl.current), ctl.tabs.filter { it.webView != null })
    }

    @Test fun howManyPages() {
        fun pages(free: Long, low: Boolean = false, small: Boolean = false) = BrowserController.pagesFor(free shl 20, 200L shl 20, 4L shl 30, low, small)
        assertEquals(listOf(5, 5, 2, 0, 0), listOf(3_000L, 600L, 500L, 290L, 100L).map { pages(it) })
        assertEquals(0, pages(3_000, low = true))
        assertEquals(2, pages(3_000, small = true))
        assertEquals("a phone that doesn't say", 5, BrowserController.pagesFor(0, 0, 0, low = false, small = false))
    }

    @Test fun windowsThatNeverSayWhereTheyGo() {
        start()
        val made = ArrayList<WebView>()
        repeat(12) { ui(16) {
            val wv = ctl.current!!.webView!!
            val msg = Message.obtain(Handler(Looper.getMainLooper())).apply { obj = wv.WebViewTransport() }
            assertTrue(shadowOf(wv).webChromeClient!!.onCreateWindow(wv, true, true, msg))
            made += (msg.obj as WebView.WebViewTransport).webView!!
        } }
        idle(100, 20)
        assertTrue("each had a page of its own for fifteen seconds", made.count { !shadowOf(it).wasDestroyCalled() } <= 3)
        assertEquals(1, ctl.tabs.size)
    }

    @Test fun picturesOfPagesAreNotKeptForever() {
        start()
        ui { repeat(60) { i -> ctl.tabs.add(BrowserTab(1_000L + i, "https://p$i.example/", "P").apply { lastUsed = i.toLong(); thumbnail = Bitmap.createBitmap(4, 4, Bitmap.Config.RGB_565) }) } }
        ui { ctl.enforceLiveLimit() }
        val kept = ctl.tabs.filter { it.thumbnail != null }
        assertEquals(40, kept.size)
        assertTrue("the newest", kept.all { it.lastUsed >= 20 })
    }

    private val gone = object : RenderProcessGoneDetail() { override fun didCrash() = false; override fun rendererPriorityAtExit() = 0 }

    @Test fun anythingInAnyOrder() {
        for (seed in 1L..3L) {
            start()
            val r = Random(seed)
            val done = ArrayList<String>()
            fun any() = ctl.tabs.randomOrNull(r)
            try {
                repeat(220) { n ->
                    val what = r.nextInt(26)
                    done += "$what"
                    ui(if (r.nextInt(3) == 0) 16 else 120) {
                        when (what) {
                            0, 1, 2 -> ctl.openInNewTab("https://s${r.nextInt(9)}.example/$n", select = false)
                            3 -> ctl.openInNewTab("https://s${r.nextInt(9)}.example/$n", select = true)
                            4, 5 -> ctl.front?.let { window(it, "https://${it.pageHost.ifEmpty { "a.example" }}/$n", false) }
                            6 -> ctl.front?.let { window(it, "https://accounts.google.com/v3/signin/identifier?n=$n", true) }
                            7 -> ctl.front?.let { window(it, "https://elsewhere$n.example/", r.nextBoolean()) }
                            8 -> ctl.window?.webView?.let { shadowOf(it).webChromeClient!!.onCloseWindow(it) }
                            9 -> any()?.let { ctl.closeTab(it, undoable = r.nextBoolean()) }
                            10 -> ctl.message?.action?.invoke()
                            11, 12 -> any()?.let { ctl.selectTab(it) }
                            13 -> ctl.toNeighbour(r.nextBoolean())
                            14, 15 -> ctl.openTabSwitcher()
                            16 -> { ctl.sheet = null; ctl.switcherGroupId = null }
                            17 -> { val a = any(); val b = any(); if (a != null && b != null && !a.isPrivate) ctl.groupTogether(a, b) }
                            18 -> ctl.groups.randomOrNull(r)?.let { g -> when (r.nextInt(4)) { 0 -> ctl.closeGroup(g, undoable = true); 1 -> ctl.ungroup(g); 2 -> ctl.switcherGroupId = g.id; else -> ctl.newTabInGroup(g) } }
                            19 -> ctl.openNewTab()
                            20 -> (ctl.tabs + ctl.windows).mapNotNull { it.webView }.forEach { client(it).onRenderProcessGone(it, gone) }
                            21 -> ctl.trimMemory(if (r.nextBoolean()) 80 else 40)
                            22 -> ctl.showHome()
                            23 -> ctl.handleBack()
                            24 -> (ctl.tabs + ctl.windows).randomOrNull(r)?.let { t -> arrived(t) }
                            25 -> ctl.closeTabs(ctl.tabs.filter { r.nextInt(4) == 0 })
                        }
                    }
                    // The tab in front, the one that opened it, those below a window, and out of sight no more than there's room for.
                    // (A window that closes takes half a second to slide away.)
                    if (n % 20 == 19) {
                        idle(600, 100)
                        val pages = ctl.tabs.count { it.webView != null }
                        val below = ctl.tabs.count { t -> t.webView != null && ctl.windows.any { it.openerId == t.id } }
                        assertTrue("$n: $pages pages awake, $below of them below a window", pages <= 2 + below + BrowserController.MAX_BACKGROUND_PAGES && below <= 3)
                    }
                }
            } catch (e: Throwable) {
                println("SEED $seed after ${done.takeLast(12)}"); throw e
            }
            scenario.close()
        }
    }
}
