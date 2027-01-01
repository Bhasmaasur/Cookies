package app.cookies.browser.ui

import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.MainActivity
import app.cookies.browser.Screen
import app.cookies.browser.Sheet
import app.cookies.browser.browser.BrowserTab
import app.cookies.browser.browser.PageError
import app.cookies.browser.reader.Article
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** The parts that came with 2.4.0, as you meet them: the menu's grid, the reading view, filters, closed tabs, the game. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp")
class NewPartsTest {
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

    @Test fun theMenuHasThePagesToolsInAGrid() = with { s, ctl ->
        s.onActivity { ctl.sheet = Sheet.Menu }
        idle()
        compose.onNodeWithText("Settings").assertExists()
        assertTrue("nothing to read on the home page", compose.onAllNodesWithText("Reader").fetchSemanticsNodes().isEmpty())
        s.onActivity { ctl.sheet = null; ctl.load(ctl.current!!, "https://paper.example/story") }
        idle()
        s.onActivity { ctl.sheet = Sheet.Menu }
        idle()
        for (t in listOf("Reader", "Translate", "Find in page", "Desktop site", "Grabber", "Hide a part", "Save as PDF", "Add to phone")) compose.onNodeWithText(t).assertIsDisplayed()
        // Everything is on one screen: no scrolling to get to the last of it.
        for (t in listOf("New tab", "History", "Downloads", "Settings")) compose.onNodeWithText(t).assertIsDisplayed()
        compose.onNodeWithText("Translate").performClick()
        idle()
        assertEquals(Sheet.Translate, ctl.sheet)
        compose.onNodeWithText("Translate this page").assertIsDisplayed()
        compose.onNodeWithText("Change").performClick()
        idle()
        assertTrue(compose.onAllNodesWithText("Hindi").fetchSemanticsNodes().isNotEmpty())
        s.onActivity { ctl.sheet = null; ctl.tools.translate("hi") }
        idle()
        assertTrue(ctl.current!!.url, ctl.current!!.url.startsWith("https://paper-example.translate.goog/story?_x_tr_sl=auto&_x_tr_tl=hi"))
        assertEquals("hi", ctl.settings.translateTo)
        s.onActivity { ctl.tools.showOriginal() }
        assertEquals("https://paper.example/story", ctl.current!!.url)
    }

    private val article = Article.parse(
        """{"title":"How bread rises","by":"A. Baker","site":"Paper","lang":"en","dir":"","b":[{"t":"p","s":[["Yeast eats sugar, ",0],["slowly",2],[".",0]]},{"t":"h2","s":[["The dough",0]]},""" +
            """{"t":"li","d":1,"n":1,"s":[["Knead it",0]]},{"t":"q","s":[["Patience, said the baker.",0]]},{"t":"pre","s":[["500 g flour",0]]},{"t":"tab","r":[["Flour","Water"],["500","350"]]},{"t":"p","s":[["More on ",0],["ovens",0,"https://paper.example/ovens"]]}]}""",
        "https://paper.example/story",
    )!!

    @Test fun theReadingViewShowsTheArticleAndNothingElse() = with { s, ctl ->
        s.onActivity { ctl.load(ctl.current!!, "https://paper.example/story"); ctl.tools.show(article) }
        idle()
        for (t in listOf("How bread rises", "Yeast eats sugar, slowly.", "The dough", "Knead it", "Patience, said the baker.", "500 g flour", "350", "Listen")) compose.onNodeWithText(t).assertExists()
        compose.onNodeWithText("A. Baker \u00b7 1 minute").assertIsDisplayed()
        compose.onNodeWithContentDescription("Text and paper").performClick()
        idle()
        compose.onNodeWithText("Sepia").assertIsDisplayed()
        s.onActivity { ctl.settings.readerPaper = "BLACK"; ctl.settings.readerSerif = false; ctl.settings.readerSize = 160 }
        idle()
        compose.onNodeWithText("Done").performClick()
        idle()
        compose.onNodeWithText("How bread rises").assertIsDisplayed()
        s.onActivity { assertTrue(ctl.handleBack()) }
        idle()
        assertNull(ctl.topScreen)
        assertNull("the article is let go", ctl.tools.article)
    }

    @Test fun filtersAreSwitchedAndRulesCount() = with { s, ctl ->
        s.onActivity { ctl.open(Screen.SHIELD_SETTINGS) }
        idle()
        // Five folders, each with a page of its own; what's in them isn't on the first page.
        val holds = mapOf(
            "Ad & tracker blocking" to "Block ads & trackers", "Pop-up & banner blocking" to "Block pop-ups", "Hide distractions" to "YouTube Shorts",
            "Privacy protection" to "Upgrade to HTTPS", "Your rules & lists" to "Add a filter list",
        )
        val icons = ShieldFolder.entries.map { it.icon.name } + app.cookies.browser.ui.icons.Icons.Rounded.Layers.name
        assertEquals("every folder has an icon of its own", icons.size, icons.toSet().size)
        assertEquals("and a colour of its own", 5, ShieldFolder.entries.map { it.color }.toSet().size)
        for ((folder, row) in holds) {
            compose.onNodeWithText(row).assertDoesNotExist()
            compose.onNodeWithText(folder).performScrollTo().performClick()
            idle()
            assertEquals(folder, app.cookies.browser.ui.ShieldFolder.of(ctl.topScreen!!)!!.title)
            compose.onNodeWithText(row).assertIsDisplayed()
            for (other in holds.keys - folder) compose.onNodeWithText(other).assertDoesNotExist()
            s.onActivity { assertTrue(ctl.handleBack()) }
            idle()
            assertEquals(Screen.SHIELD_SETTINGS, ctl.topScreen)
        }
        // The languages are in the folder against ads, under a heading of their own.
        compose.onNodeWithText("Block Ads by Languages").assertDoesNotExist()
        compose.onNodeWithText("Ad & tracker blocking").performScrollTo().performClick()
        idle()
        compose.onNodeWithText("Block Ads by Languages").performScrollTo().assertIsDisplayed()
        assertTrue("a new phone starts with every language", "ar" in ctl.shields.topics().map { it.id })
        compose.onNodeWithText("Arabic").performScrollTo().performClick()
        idle()
        assertFalse("ar" in ctl.shields.topics().map { it.id })
        s.onActivity { ctl.closeScreen() }
        idle()
        compose.onNodeWithText("Hide distractions").performScrollTo().performClick()
        idle()
        assertFalse("yt-shorts" in ctl.shields.topics().map { it.id })
        compose.onNodeWithText("YouTube Shorts").performClick()
        idle()
        assertTrue("yt-shorts" in ctl.shields.topics().map { it.id })
        assertTrue("on from the beginning", "app-banners" in ctl.shields.topics().map { it.id })
        s.onActivity { ctl.closeScreen() }
        idle()
        compose.onNodeWithText("2 of 4 on").assertExists()
        compose.onNodeWithText("Your rules & lists").performScrollTo().performClick()
        idle()
        compose.onNodeWithText("Hidden by you").performClick()
        idle()
        assertEquals(Screen.HIDDEN, ctl.topScreen)
        compose.onNodeWithText("Nothing yet").assertIsDisplayed()
        s.onActivity { ctl.closeScreen() }
        idle()
        compose.onNodeWithText("Add a filter list").assertExists("back in the folder you came from")
        // What you hid counts at once, on that site and nowhere else, and can be taken back.
        s.onActivity { ctl.shields.hideOn("www.paper.example", "div.promo") }
        assertTrue(ctl.shields.siteCss("m.paper.example").contains("div.promo"))
        assertFalse(ctl.shields.siteCss("other.example").contains("div.promo"))
        assertEquals(listOf("paper.example##div.promo"), ctl.shields.hiddenOn("paper.example").map { it.rule })
        // Switched off it stays on the list, and nothing waits for the big lists to be read again.
        val part = ctl.shields.hiddenOn("paper.example").single()
        s.onActivity { ctl.shields.setHidden(part, false) }
        assertFalse(ctl.shields.siteCss("paper.example").contains("div.promo"))
        assertEquals(listOf(false), ctl.shields.hiddenOn("paper.example").map { it.on })
        s.onActivity { ctl.shields.setHidden(part, true); ctl.settings.hideAdLeftovers = false }
        assertTrue("your own choice, whatever is chosen for ads", ctl.shields.siteCss("paper.example").contains("div.promo"))
        s.onActivity { ctl.settings.hideAdLeftovers = true; ctl.shields.showAgainOn("paper.example", "div.promo") }
        assertFalse(ctl.shields.siteCss("paper.example").contains("div.promo"))
        s.onActivity { ctl.shields.setOwnRules("||tracker.example^\n@@||fine.example^") }
        assertTrue(ctl.shields.shouldBlock("https://tracker.example/a.js", "tracker.example", "paper.example", "*/*", wait = false))
        assertFalse(ctl.shields.shouldBlock("https://fine.example/ads.js", "fine.example", "paper.example", "*/*", wait = false))
        s.onActivity { ctl.shields.setOwnRules(""); ctl.settings.setTopic("yt-shorts", false) }
    }

    /** What you hid before the app was opened again: taken off the list, it's back at once. (The lists had it built in.) */
    @Test fun whatWasHiddenLongAgoComesBackToo() = with { s, ctl ->
        s.onActivity { ctl.settings.ownRules = "paper.example##div.promo" }
        val again = app.cookies.browser.shields.ShieldsManager(androidx.test.core.app.ApplicationProvider.getApplicationContext(), ctl.settings, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default), okhttp3.OkHttpClient())
        again.reload()
        for (i in 1..600) { if (again.ruleCount > 50_000) break; Thread.sleep(100); shadowOf(Looper.getMainLooper()).idle() }
        assertTrue("the lists are read", again.ruleCount > 50_000)
        assertTrue(again.siteCss("paper.example").contains("div.promo"))
        s.onActivity { again.dropHidden(again.hiddenOn("paper.example").single()) }
        assertFalse(again.siteCss("paper.example").contains("div.promo"))
    }

    @Test fun hidingAPartLeavesThePageFree() = with { s, ctl ->
        s.onActivity { ctl.load(ctl.current!!, "https://paper.example/") }
        idle()
        s.onActivity { ctl.current!!.error = null; ctl.tools.startPicking() }
        idle(2)
        compose.onNodeWithText("Tap what to hide").assertIsDisplayed()
        // One small bar, and none of the app's own.
        val bar = compose.onNodeWithText("Tap what to hide").fetchSemanticsNode().boundsInRoot
        assertTrue("$bar", bar.height < 120)
        compose.onNodeWithContentDescription("Tabs", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Stop hiding").performClick()
        idle()
        assertNull(ctl.tools.picking)
        compose.onNodeWithText("Tap what to hide").assertDoesNotExist()
        // From a picture or a link that's held.
        s.onActivity { ctl.sheet = Sheet.Link("https://paper.example/ad", null, ctl.current!!.id) }
        idle()
        compose.onNodeWithText("Hide on this site").performScrollTo().performClick()
        idle(2)
        assertTrue(ctl.tools.picking === ctl.current)
        s.onActivity { assertTrue(ctl.handleBack()) }
        idle()
        assertNull(ctl.tools.picking)
    }

    @Test fun textThatIsMarkedCanBeHidden() = with { s, ctl ->
        s.onActivity { ctl.load(ctl.current!!, "https://paper.example/") }
        idle()
        s.onActivity { a ->
            ctl.current!!.error = null
            val offers = ctl.tools.canPick(ctl.current)
            assertTrue(offers)
            val web = app.cookies.browser.browser.CookiesWebView(a).apply { offersHide = { offers } }
            var hid = 0; var went = 0; var own = 0
            web.onHide = { then -> hid++; then() }
            a.setContentView(web)
            val menu = { edit: Boolean -> object : android.view.ActionMode.Callback {
                override fun onCreateActionMode(m: android.view.ActionMode, menu: android.view.Menu) = true
                override fun onPrepareActionMode(m: android.view.ActionMode, menu: android.view.Menu): Boolean { menu.clear(); if (edit) menu.add(android.R.string.cut); menu.add(android.R.string.copy); return true }
                override fun onActionItemClicked(m: android.view.ActionMode, item: android.view.MenuItem): Boolean { own++; return true }
                override fun onDestroyActionMode(m: android.view.ActionMode) { went++ }
            } }
            val mode = web.startActionMode(menu(false), android.view.ActionMode.TYPE_PRIMARY)!!
            val names = (0 until mode.menu.size()).map { mode.menu.getItem(it) }
            assertEquals(listOf("Copy", "Hide"), names.map { it.title.toString() })
            mode.menu.performIdentifierAction(names[1].itemId, 0)
            assertEquals(1, hid); assertEquals(0, own); assertEquals(1, went)
            val writing = web.startActionMode(menu(true), android.view.ActionMode.TYPE_PRIMARY)!!
            assertEquals("not where you write", listOf("Cut", "Copy"), (0 until writing.menu.size()).map { writing.menu.getItem(it).title.toString() })
        }
    }

    @Test fun closedTabsComeBack() = with { s, ctl ->
        s.onActivity {
            ctl.load(ctl.current!!, "https://a.example/")
            ctl.tabs.add(BrowserTab(900, "https://b.example/", "The B page"))
            ctl.closeTab(ctl.tabs.last(), undoable = true)
        }
        assertEquals(listOf("https://b.example/"), ctl.closedPages.map { it.url })
        s.onActivity { ctl.sheet = Sheet.ClosedTabs }
        idle()
        compose.onNodeWithText("The B page").performClick()
        idle()
        assertEquals("https://b.example/", ctl.current!!.let { it.pendingUrl ?: it.url })
        assertTrue(ctl.closedPages.isEmpty())
        // From tab to tab along the address bar.
        s.onActivity { assertFalse("the last one", ctl.toNeighbour(true)); assertTrue(ctl.toNeighbour(false)) }
        assertEquals("https://a.example/", ctl.current!!.url)
    }

    /** YouTube's lists have a row of buttons at the bottom, its videos don't: the page stops above the bar only where there's something. */
    @Test fun thePageRunsOnOnceItsOwnButtonsAreGone() = with { s, ctl ->
        val told = ArrayList<String>()
        s.onActivity {
            val tab = ctl.current!!
            ctl.load(tab, "https://m.youtube.example/")
            tab.error = null
            tab.pageReply = object : androidx.webkit.JavaScriptReplyProxy() {
                override fun postMessage(message: String) { told += message }
                override fun postMessage(message: ByteArray) {}
                override fun executeJavaScript(script: String, callback: androidx.webkit.WebViewOutcomeReceiver<String, androidx.webkit.JavaScriptExecutionException>?) {}
            }
            tab.url = "https://m.youtube.example/"; ctl.onPageStarted(tab)
            assertTrue(tab.barFloats)
            ctl.onPageBottom(tab, true); assertFalse(tab.barFloats)
            tab.url = "https://m.youtube.example/watch?v=1"
            ctl.onPageBottom(tab, false); assertTrue(tab.barFloats)
        }
        idle()
        assertTrue("the page is told where the bar is: $told", told.last().removePrefix("bar:").toFloat() in 0.03f..0.4f)
        s.onActivity {
            val tab = ctl.current!!
            // Next time each starts out as it was last seen.
            tab.url = "https://m.youtube.example/"; ctl.onPageStarted(tab); assertFalse(tab.barFloats)
            tab.url = "https://m.youtube.example/watch?v=2"; ctl.onPageStarted(tab); assertTrue(tab.barFloats)
        }
    }

    @Test fun withoutInternetThereIsAGame() = with { s, ctl ->
        s.onActivity {
            ctl.load(ctl.current!!, "https://paper.example/")
            ctl.current!!.error = PageError("You're offline", "This page opens by itself as soon as your phone is connected again.", "https://paper.example/", autoRetry = true, offline = true)
        }
        idle()
        compose.onNodeWithText("Play while you wait").performClick()
        idle()
        assertEquals(Screen.GAME, ctl.topScreen)
        compose.onNodeWithText("Cookie Roll").assertIsDisplayed()
        // The page came while you played: it says so and leaves you your game.
        s.onActivity { ctl.current!!.error = null; ctl.current!!.loading = false }
        idle()
        assertEquals(Screen.GAME, ctl.topScreen)
        compose.onNodeWithText("Back online. Open page").performClick()
        idle()
        assertNull(ctl.topScreen)
        // Only there: with internet there's no way to it.
        s.onActivity { ctl.open(Screen.ABOUT) }
        idle()
        compose.onNodeWithText("Licences").assertIsDisplayed()
        compose.onNodeWithText("Cookie Roll").assertDoesNotExist()
    }

    @Test fun downloadsCanWait() = with { s, ctl ->
        s.onActivity { ctl.requestDownload(Sheet.DownloadPrompt("https://paper.example/book.pdf", "book.pdf", 5_000_000, "application/pdf", null, null, false)) }
        idle()
        compose.onNodeWithText("On Wi-Fi").assertExists()
        compose.onNodeWithText("In an hour").performScrollTo().performClick()
        idle()
        compose.onNodeWithText("Download later").performClick()
        idle()
        val item = ctl.downloads.items.first { it.fileName == "book.pdf" }
        assertEquals(app.cookies.browser.downloads.Waits.LATER, item.waits)
        s.onActivity { ctl.open(Screen.DOWNLOADS) }
        idle()
        compose.onNodeWithText("Starts at " + clockTime(item.startAt)).assertIsDisplayed()
        s.onActivity { ctl.downloads.remove(item.id, false); ctl.open(Screen.DOWNLOAD_SETTINGS) }
        idle()
        compose.onNodeWithText("Speed limit").performScrollTo().performClick()
        idle()
        compose.onNodeWithText("1 MB a second").performClick()
        idle()
        assertEquals(1024, ctl.settings.downloadSpeedLimit)
        s.onActivity { ctl.settings.downloadSpeedLimit = 0 }
    }
}
