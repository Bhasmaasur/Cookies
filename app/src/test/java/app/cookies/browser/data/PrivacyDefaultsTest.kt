package app.cookies.browser.data

import android.app.Application
import app.cookies.browser.browser.SearchEngine
import app.cookies.browser.shields.Topic
import app.cookies.browser.ui.AddressRow
import app.cookies.browser.ui.addressRows
import app.cookies.browser.ui.emphasized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PrivacyDefaultsTest {
    @Test fun freshSettingsEnableDailyChecksAndPreserveOptOuts() {
        val context: Application = RuntimeEnvironment.getApplication()
        val first = Settings(context)
        assertTrue(first.showQuotes && first.searchSuggestions && first.predictConnections)
        assertTrue(first.checkAppUpdates)
        assertFalse(first.showStats)
        first.checkAppUpdates = false
        first.showQuotes = false
        first.searchSuggestions = false
        first.predictConnections = false
        val reopened = Settings(context)
        assertFalse(reopened.checkAppUpdates || reopened.showQuotes || reopened.searchSuggestions || reopened.predictConnections)
    }

    /** What a new phone starts with; the rest is in the tests of each part. */
    @Test fun freshSettingsAreTheOwnersOwn() {
        val s = Settings(RuntimeEnvironment.getApplication())
        assertEquals(SearchEngine.BRAVE, s.searchEngine)
        assertEquals(32, s.connectionsPerDownload)
        assertEquals(5, s.parallelDownloads)
        assertTrue("the address at the top, five buttons at the bottom", s.splitToolbar && s.addressAtTop)
        assertFalse(s.actionsAtTop || s.toolbarOnTop || s.showNavButtons || s.serifHeadings || s.darkenWebsites || s.reduceMotion || s.clearOnExit)
        assertEquals(ThemeMode.SYSTEM, s.themeMode)
        assertEquals("caramel", s.accent)
        assertTrue(s.liquidGlass && s.haptics && s.pullToRefresh && s.hideBarOnScroll && s.restoreTabs && s.blockAds && s.blockAnnoyances && s.passAdWalls)
    }

    /** Every setting a backup carries, as the owner's own phone has it. */
    @Test fun aNewPhoneStartsWithTheOwnersSettings() {
        val s = Settings(RuntimeEnvironment.getApplication())
        val on = "block_ads cosmetic fingerprint_guard block_popups gpc pw_offer_save pw_fill passkeys grab_combine toolbar_split pull_to_refresh " +
            "hide_bar_on_scroll liquid_glass_v3 block_annoyances reader_serif haptics restore_tabs pass_ad_walls"
        val off = "grab_reversed clear_on_exit offer_account_emails background_picked_dark toolbar_top nav_buttons serif_headings_v2 show_stats " +
            "match_photo_colors darken_websites downloads_wifi_only reduce_motion"
        val expected = on.split(' ').associateWith<String, Any> { true } + off.split(' ').associateWith { false } + mapOf(
            "search_engine" to "BRAVE", "search_row" to "YOUTUBE", "grab_sort" to "BEST", "grab_columns" to 3, "connections_v2" to 32, "parallel_downloads" to 5,
            "theme_mode" to "SYSTEM", "background_tone" to "DEFAULT", "accent" to "caramel", "greeting_name" to "", "home_shortcuts" to "BOOKMARKS_FIRST",
            "text_zoom" to 100, "own_lists" to "", "own_rules" to "", "hidden_names" to "", "download_speed_limit" to 0, "game_best" to 0,
            "reader_size" to 100, "reader_paper" to "APP", "translate_to" to "", "filter_topics" to Topic.START,
        )
        val now = s.exportJson().let { o -> o.keys().asSequence().associateWith { o.get(it) } }
        assertEquals(expected.toSortedMap(), now.toSortedMap())
        // These, and the list for the phone's own language or country.
        for ((phone, own) in mapOf("en-US" to emptySet<String>(), "hi-IN" to setOf("in"), "de-DE" to setOf("de"))) {
            val lists = Topic.on(s.topics, listOf(Locale.forLanguageTag(phone))).map { it.id }
            assertEquals(phone, setOf("app-banners", "chat", "newsletter", "social") + own, lists.toSet())
        }
        assertTrue("a backup with it can be read again", s.importJson(s.exportJson()) == expected.size)
    }

    /** Up to 2.5.1 nothing was written down for what nobody had touched. An update must not change it under anyone's hands. */
    @Test fun whoeverHadCookiesKeepsWhatTheyHad() {
        val context: Application = RuntimeEnvironment.getApplication()
        // What a first look at 2.5.1 leaves behind, and no more.
        Settings.open(context).edit().putBoolean("app_icon_sunflower", true).putString("app_icon", "Sky").commit()
        repeat(2) { time ->
            val s = Settings(context)
            assertEquals("start ${time + 1}", ThemeMode.NIGHT, s.themeMode)
            assertEquals(listOf(SearchEngine.BRAVE, SearchEngine.GOOGLE, SearchEngine.YOUTUBE, SearchEngine.DUCKDUCKGO), s.searchRow)
            assertFalse(s.passkeys)
            assertTrue(s.offerAccountEmails)
            assertTrue(s.topics.isEmpty())
            assertEquals(listOf("app-banners", "in"), Topic.on(s.topics, listOf(Locale.forLanguageTag("en-IN"))).map { it.id })
        }
        Settings(context).apply { themeMode = ThemeMode.SYSTEM; passkeys = true }
        Settings(context).let { assertTrue("a change of theirs stays", it.themeMode == ThemeMode.SYSTEM && it.passkeys) }
    }

    @Test fun whatSomeoneChoseBeforeTheUpdateStays() {
        val context: Application = RuntimeEnvironment.getApplication()
        Settings.open(context).edit().putString("theme_mode", "LIGHT").putString("search_row", "").putBoolean("passkeys", true)
            .putBoolean("offer_account_emails", false).putString("filter_topics", "ai|1,app-banners|0").commit()
        val s = Settings(context)
        assertEquals(ThemeMode.LIGHT, s.themeMode)
        assertTrue(s.searchRow.isEmpty())
        assertTrue(s.passkeys && !s.offerAccountEmails)
        assertEquals(mapOf("ai" to true, "app-banners" to false), s.topics)
    }

    @Test fun aNewPhoneStaysOnItsStartOnceItIsInUse() {
        val context: Application = RuntimeEnvironment.getApplication()
        Settings(context).apply { statBlocked = 12; filtersUpdatedAt = 5; sessionJson = "{}" }
        Settings.open(context).edit().putString("app_icon", "Sky").commit()
        Settings(context).let {
            assertEquals(ThemeMode.SYSTEM, it.themeMode)
            assertEquals(listOf(SearchEngine.YOUTUBE), it.searchRow)
            assertTrue(it.passkeys && !it.offerAccountEmails && it.topics.getValue("chat"))
            it.setTopic("chat", false)
        }
        Settings(context).let { assertTrue(!it.topics.getValue("chat") && it.topics.getValue("social") && it.topics.getValue("newsletter")) }
    }

    @Test fun backgroundRestoresWithoutChangingTheAccentAndAcceptsOlderBackups() {
        val context: Application = RuntimeEnvironment.getApplication()
        val settings = Settings(context)
        assertEquals(BackgroundTone.DEFAULT, settings.backgroundTone)
        settings.accent = "cobalt"
        settings.backgroundTone = BackgroundTone.LAVENDER
        val reopened = Settings(context)
        assertEquals(BackgroundTone.LAVENDER, reopened.backgroundTone)
        val backup = reopened.exportJson()
        reopened.backgroundTone = BackgroundTone.DEFAULT
        reopened.importJson(backup)
        assertEquals(BackgroundTone.LAVENDER, reopened.backgroundTone)
        assertEquals("cobalt", reopened.accent)
        assertEquals(0, reopened.importJson(JSONObject().put("background_tone", "unsupported")))
        reopened.importJson(JSONObject().put("accent", "sage"))
        assertEquals(BackgroundTone.LAVENDER, reopened.backgroundTone)
        assertEquals("sage", reopened.accent)
    }

    @Test fun customColoursSurviveRestartAndBackupAndRejectMalformedCodes() {
        val context: Application = RuntimeEnvironment.getApplication()
        val settings = Settings(context)
        settings.accent = "#1ABcEF"
        settings.backgroundName = "#000000"
        val reopened = Settings(context)
        assertEquals("#1ABCEF", ColourCode.format(ColourCode.accent(reopened.accent)))
        assertEquals(0xFF000000.toInt(), reopened.customBackground)
        val backup = reopened.exportJson()
        reopened.backgroundTone = BackgroundTone.DEFAULT
        reopened.accent = "white"
        reopened.importJson(backup)
        assertEquals("#1ABcEF", reopened.accent)
        assertEquals("#000000", reopened.backgroundName)
        for (bad in listOf("#FFFF", "#FF00FF00", "#+000FF", "11AAFF", "#ZZZZZZ", "", "unknown")) {
            assertEquals(0, reopened.importJson(JSONObject().put("accent", bad).put("background_tone", bad)))
        }
        assertEquals("#1ABcEF", reopened.accent)
        assertEquals("#000000", reopened.backgroundName)
        assertEquals(2, reopened.importJson(JSONObject().put("accent", "cobalt").put("background_tone", "LAVENDER")))
        assertEquals(0xFF4759CD.toInt(), ColourCode.accent(reopened.accent))
        assertEquals(BackgroundTone.LAVENDER, reopened.backgroundTone)
    }

    @Test fun backupsCannotSwitchOffBuiltInPlayback() {
        val context: Application = RuntimeEnvironment.getApplication()
        val prefs = Settings.open(context)
        prefs.edit().putString("background_play", "OFF").apply()
        val settings = Settings(context)
        assertFalse(prefs.contains("background_play"))
        assertEquals(0, settings.importJson(JSONObject().put("background_play", "OFF")))
        assertFalse(settings.exportJson().has("background_play"))
    }

    @Test fun perDeviceChoicesAreNotImported() {
        val settings = Settings(RuntimeEnvironment.getApplication())
        settings.checkAppUpdates = false
        settings.searchSuggestions = false
        settings.predictConnections = false
        settings.showQuotes = false
        val backup = JSONObject().put("search_suggestions", true).put("check_app_updates", true)
            .put("predict_connections", true).put("ask_before_download", false)
            .put("show_quotes", true).put("https_upgrade", false).put("block_3p_cookies", false)
        assertEquals(0, settings.importJson(backup))
        assertFalse(settings.checkAppUpdates || settings.searchSuggestions || settings.predictConnections || settings.showQuotes)
        assertTrue(settings.askBeforeDownload && settings.httpsUpgrade && settings.blockThirdPartyCookies)
        assertFalse(settings.exportJson().has("check_app_updates"))
    }

    @Test fun automaticUpdateChoicesAndTimersStayOnThisDevice() {
        val context: Application = RuntimeEnvironment.getApplication()
        val settings = Settings(context)
        settings.cachedUpdate = "local"
        settings.lastAppAttempt = 42L
        settings.lastAppCheck = 103L
        settings.deferredUpdateVersion = "1.26.0"
        settings.deferredUpdateAt = 104L
        val backup = settings.exportJson()
        for (key in listOf("cached_update", "last_app_attempt", "last_app_check", "deferred_update_version", "deferred_update_at")) {
            assertFalse(backup.has(key))
            assertEquals(0, settings.importJson(JSONObject().put(key, "changed")))
        }
        val reopened = Settings(context)
        assertEquals("1.26.0", reopened.deferredUpdateVersion)
        assertEquals(104L, reopened.deferredUpdateAt)
    }

    @Test fun privateEditorShowsOnlyWhatWasTyped() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        try {
            val history = HistoryStore(RuntimeEnvironment.getApplication(), scope)
            val engine = SearchEngine.DUCKDUCKGO
            history.record(engine.searchUrl("garden plants"), "Garden plants")
            history.record("https://garden.example/", "Garden")
            fun rows(q: String) = addressRows(q, engine, history, listOf("garden light"), true, true, showHistory = true)
            assertTrue(rows("").isEmpty())
            assertEquals(AddressRow.Kind.TYPED, rows("garden").single().kind)
            assertEquals("garden", rows("garden").single().value)
            assertEquals(AddressRow.Kind.ADDRESS, rows("garden.example").single().kind)
        } finally { scope.cancel() }
    }

    @Test fun searchShowsNoHistoryUnlessAskedTo() {
        assertFalse(Settings(RuntimeEnvironment.getApplication()).searchHistory)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        try {
            val history = HistoryStore(RuntimeEnvironment.getApplication(), scope)
            val engine = SearchEngine.DUCKDUCKGO
            history.record(engine.searchUrl("garden plants"), "Garden plants")
            history.record("https://garden.example/", "Garden")
            fun rows(q: String, mine: Boolean) = addressRows(q, engine, history, listOf("garden light"), true, false, showHistory = mine)
            assertTrue("nothing typed, nothing shown", rows("", false).isEmpty())
            assertEquals("only what the search engine says", listOf("garden light"), rows("gar", false).map { it.title })
            assertEquals(setOf(AddressRow.Kind.RECENT, AddressRow.Kind.SITE), rows("", true).map { it.kind }.toSet())
            assertTrue(rows("gar", true).any { it.kind == AddressRow.Kind.RECENT })
        } finally { scope.cancel() }
    }

    @Test fun unicodeLowercaseExpansionDoesNotChangeTheDisplayedWord() {
        assertEquals("İ", emphasized("İ", "İ").text)
    }
}
