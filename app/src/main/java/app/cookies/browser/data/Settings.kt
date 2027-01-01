package app.cookies.browser.data

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import app.cookies.browser.BuildConfig
import app.cookies.browser.browser.SearchEngine
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.shields.Topic
import org.json.JSONArray
import org.json.JSONObject
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark"), NIGHT("Night") }

/** Decode the adaptive backgrounds in 1.23 settings and backups. No longer offered as presets. */
enum class BackgroundTone(val label: String, val light: Long, val dark: Long, val night: Long) {
    DEFAULT("Default", 0xFFF2F2F7, 0xFF1C1C1E, 0xFF000000),
    SLATE("Slate", 0xFFE3E8EF, 0xFF242C38, 0xFF0B111B),
    BLUE("Blue", 0xFFDBEBFF, 0xFF152E4B, 0xFF04152C),
    LAVENDER("Lavender", 0xFFEBE2FF, 0xFF34264B, 0xFF180C2A),
    ROSE("Rose", 0xFFFFE1EC, 0xFF472439, 0xFF260C18),
    PEACH("Peach", 0xFFFFE3D4, 0xFF44291F, 0xFF241108),
    SAND("Sand", 0xFFFFF0CC, 0xFF3B321D, 0xFF211804),
    LEAF("Leaf", 0xFFE5F2D5, 0xFF29391F, 0xFF111F08),
    MINT("Mint", 0xFFD5F3E6, 0xFF17392E, 0xFF051F16),
    AQUA("Aqua", 0xFFD6F2F5, 0xFF15353F, 0xFF031B22);

    fun argb(isDark: Boolean, isNight: Boolean) = when {
        isNight -> night
        isDark -> dark
        else -> light
    }
}

enum class HomeShortcuts(val label: String) { BOOKMARKS_FIRST("Bookmarks, then most visited"), FREQUENT("Most visited"), OFF("Hidden") }

/** App settings, persisted and observable from Compose. Exportable ones go into backups. */
class Settings(context: Context) {
    private val prefs = open(context)

    init {
        keepEarlierStart()
        // Playback is built in. Retire the old preference on upgrade, including an old Off choice.
        if (prefs.contains("background_play")) prefs.edit().remove("background_play").apply()
    }

    /**
     * What Cookies starts with changed after 2.5.1. A setting nobody touched isn't written down, so whoever already had Cookies
     * would be given the new start as well. For them, what they've had until now is written down, once. Where Cookies was never
     * opened nothing is written down at all: that's how the two are told apart.
     */
    private fun keepEarlierStart() {
        if (prefs.contains(START)) return
        val edit = prefs.edit().putInt(START, 2)
        if (prefs.all.isNotEmpty()) for ((key, was) in EARLIER_START) {
            if (prefs.contains(key)) continue
            if (was is Boolean) edit.putBoolean(key, was) else edit.putString(key, was as String)
        }
        edit.apply()
    }

    companion object {
        /** The settings file. */
        const val FILE = "cookies_settings"
        /** Which start this phone has had: none is written down up to 2.5.1. */
        private const val START = "start"
        /** What the settings that start differently since then started with. */
        private val EARLIER_START = mapOf(
            "theme_mode" to ThemeMode.NIGHT.name,
            "search_row" to "BRAVE,GOOGLE,YOUTUBE,DUCKDUCKGO",
            "passkeys" to false,
            "offer_account_emails" to true,
            "filter_topics" to "",
        )
        /** How long a site you signed in to with another site's account keeps third-party cookies. */
        const val SIGN_IN_DAYS = 30

        fun open(context: Context): android.content.SharedPreferences {
            return context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        }
    }

    private class Entry(val get: () -> Any, val set: (Any?) -> Boolean)
    private val exportable = LinkedHashMap<String, Entry>()

    private inner class Pref<T : Any>(
        private val key: String,
        default: T,
        read: (String, T) -> T,
        private val write: (String, T) -> Unit,
        export: Boolean,
        fromJson: (Any?) -> T?,
    ) : ReadWriteProperty<Any?, T> {
        private val state = mutableStateOf(read(key, default))

        init {
            if (export) exportable[key] = Entry({ state.value }) { raw ->
                val v = fromJson(raw)
                if (v != null) { state.value = v; write(key, v); true } else false
            }
        }

        override fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
            state.value = value
            write(key, value)
        }
    }

    private fun bool(key: String, d: Boolean, export: Boolean = true) =
        Pref(key, d, prefs::getBoolean, { k, v -> prefs.edit().putBoolean(k, v).apply() }, export) { it as? Boolean }

    private fun int(key: String, d: Int, range: IntRange, export: Boolean = true) =
        Pref(key, d, { k, dv -> prefs.getInt(k, dv).coerceIn(range) }, { k, v -> prefs.edit().putInt(k, v).apply() }, export) {
            (it as? Number)?.toInt()?.takeIf { v -> v in range }
        }

    private fun long(key: String, d: Long, export: Boolean = false) =
        Pref(key, d, prefs::getLong, { k, v -> prefs.edit().putLong(k, v).apply() }, export) { (it as? Number)?.toLong() }

    private fun string(key: String, d: String, export: Boolean = true, allowed: Set<String>? = null, maxLen: Int = 200, valid: (String) -> Boolean = { true }) =
        Pref(key, d, { k, dv -> prefs.getString(k, dv) ?: dv }, { k, v -> prefs.edit().putString(k, v).apply() }, export) {
            (it as? String)?.takeIf { v -> v.length <= maxLen && (allowed == null || v in allowed) && valid(v) }
        }

    // Per-device choices. Only use the defaults when no choice is saved on this phone.
    // F-Droid asks for update checks outside its own app to be opt-in, so its build starts with them off.
    var checkAppUpdates by bool("check_app_updates", !BuildConfig.FDROID_BUILD && !BuildConfig.PLAY_BUILD, export = false)
    var lastAppCheck by long("last_app_check", 0L)
    var appCheckRetryAfter by long("app_check_retry_after", 0L)
    var lastAppAttempt by long("last_app_attempt", 0L)
    /** Look for a newer download engine when "Download from a link" opens. Opt-in for F-Droid, as above. */
    var checkEngine by bool("check_engine", !BuildConfig.FDROID_BUILD && !BuildConfig.PLAY_BUILD, export = false)
    var lastEngineCheck by long("last_engine_check", 0L)
    var cachedUpdate by string("cached_update", "", export = false)
    var deferredUpdateVersion by string("deferred_update_version", "", export = false)
    var deferredUpdateAt by long("deferred_update_at", 0L)
    var predictConnections by bool("predict_connections", true, export = false)

    // Search
    private var searchEngineName by string("search_engine", SearchEngine.BRAVE.name, allowed = SearchEngine.choices.map { it.name }.toSet())
    var searchEngine: SearchEngine
        get() = SearchEngine.choices.firstOrNull { it.name == searchEngineName } ?: SearchEngine.BRAVE
        set(v) { searchEngineName = v.name }
    private var searchRowNames by string("search_row", SearchEngine.YOUTUBE.name, valid = { v -> v.all { it in 'A'..'Z' || it == ',' } })
    /** The engines above the keyboard, each for one search (see ui/SearchRow). With none, there's no row. */
    var searchRow: List<SearchEngine>
        get() = searchRowNames.split(',').let { on -> SearchEngine.inRow.filter { it.name in on } }
        set(v) { searchRowNames = v.joinToString(",") { it.name } }
    /** Suggestions from the chosen search engine while typing in the address bar. */
    var searchSuggestions by bool("search_suggestions", true, export = false)
    /** Your past searches and visited sites under the address bar. Off unless you ask for it. */
    var searchHistory by bool("search_shows_history", false, export = false)

    // Grabber: how its list is laid out
    var grabSort by string("grab_sort", "BEST", maxLen = 20)
    var grabReversed by bool("grab_reversed", false)
    var grabColumns by int("grab_columns", 3, 2..4)
    var grabCombine by bool("grab_combine", true)

    // Shields
    var blockAds by bool("block_ads", true)
    /** Send all traffic through Tor (and open .onion sites). Not part of backups: it's a per-phone choice. */
    var useTor by bool("use_tor", false, export = false)
    var hideAdLeftovers by bool("cosmetic", true)
    var httpsUpgrade by bool("https_upgrade", true, export = false)
    var blockThirdPartyCookies by bool("block_3p_cookies", true, export = false)
    var fingerprintGuard by bool("fingerprint_guard", true)
    var blockPopups by bool("block_popups", true)
    var globalPrivacyControl by bool("gpc", true)
    /** The built-in password manager: offer to save passwords typed into sign-in and sign-up forms. */
    var savePasswords by bool("pw_offer_save", true)
    /** Offer saved passwords (and strong new ones) above the keyboard in sign-in forms. */
    var fillPasswords by bool("pw_fill", true)
    /** Ask for the fingerprint, face or screen lock before filling a saved password (a phone without one isn't asked). */
    var authBeforeFill by bool("pw_auth_fill", true, export = false)
    /** Websites may ask for a passkey (see WebViewFactory.allowPasskeys). */
    var passkeys by bool("passkeys", true)
    var filtersUpdatedAt by long("filters_updated_at", 0L)

    // Security. The protection of banks and other important sites, and the warning about their fake copies, are always
    // on (see security/SafetyGuard): whoever holds the phone for a minute, or talks you into it, can't switch them off.
    // None of this in backups: a backup file from elsewhere must not change it either.
    /** Ask for the fingerprint, face or screen lock when you open Cookies. */
    var appLock by bool("app_lock", false, export = false)
    /** Said once: what the extra protection is. */
    var protectionExplained by bool("protection_explained", false, export = false)

    // Sites you gave the extra protection to, or took it from: "site|1" or "site|0".
    private val siteProt = mutableStateOf(readProtection(prefs.getStringSet("site_protection", emptySet())!!))
    val siteProtection: Map<String, Boolean> get() = siteProt.value
    private fun readProtection(raw: Set<String>) = raw.filter { '|' in it }.associate { it.substringBefore('|') to it.endsWith("|1") }

    /** [on] null: whatever Cookies does by itself. */
    fun setSiteProtection(site: String, on: Boolean?) {
        val next = if (on == null) siteProt.value - site else siteProt.value + (site to on)
        siteProt.value = next
        prefs.edit().putStringSet("site_protection", next.map { (k, v) -> "$k|${if (v) 1 else 0}" }.toSet()).apply()
    }

    // Sites without encryption you chose to open anyway: "host|until".
    private val plainHosts = mutableStateOf(prefs.getStringSet("http_allowed", emptySet())!!.toSet())

    fun httpAllowed(host: String, now: Long = System.currentTimeMillis()): Boolean =
        plainHosts.value.any { it.substringBefore('|') == host && (it.substringAfter('|').toLongOrNull() ?: 0L) > now }

    fun allowHttp(host: String, now: Long = System.currentTimeMillis()) {
        val next = plainHosts.value.filter { it.substringBefore('|') != host && (it.substringAfter('|').toLongOrNull() ?: 0L) > now }.toSet() +
            "$host|${now + app.cookies.browser.security.SafetyGuard.PLAIN_DAYS * 86_400_000L}"
        plainHosts.value = next
        prefs.edit().putStringSet("http_allowed", next).apply()
    }

    fun forgetHttpAllowed() {
        plainHosts.value = emptySet()
        prefs.edit().remove("http_allowed").apply()
    }

    // Privacy
    var clearOnExit by bool("clear_on_exit", false)
    /** Offer your accounts' addresses above the keyboard in sites' sign-in and sign-up forms. */
    var offerAccountEmails by bool("offer_account_emails", false)

    // Downloads
    // As fast as it goes from the start. The engine takes fewer connections for a small file, and for a server
    // that doesn't want so many (see DownloadEngine).
    var connectionsPerDownload by int("connections_v2", 32, 1..32)
    var parallelDownloads by int("parallel_downloads", 5, 1..5)
    var askBeforeDownload by bool("ask_before_download", true, export = false)
    /** What was last picked in "Download from a link", to start from there next time. 0 lines is the best quality. */
    var linkAudio by bool("link_audio", false, export = false)
    var linkLines by int("link_lines", 0, 0..4320, export = false)
    var linkFormat by string("link_format", "mp3", export = false, allowed = setOf("mp3", "m4a", "opus", "wav"))
    var linkBitrate by int("link_bitrate", 320, 0..320, export = false)

    // Look & feel
    private var themeName by string("theme_mode", ThemeMode.SYSTEM.name, allowed = ThemeMode.entries.map { it.name }.toSet())
    var themeMode: ThemeMode
        get() = ThemeMode.entries.firstOrNull { it.name == themeName } ?: ThemeMode.SYSTEM
        set(v) { themeName = v.name }
    /** The page's colour: the look's, or one the person mixed. Night has none of it: it's black (see ui/theme, [app.cookies.browser.ui.theme.worn]). */
    var backgroundName by string("background_tone", BackgroundTone.DEFAULT.name, valid = ColourCode::validBackground)
    /** Whether that was picked with a dark theme on: then Light wears a light shade of it. */
    var backgroundPickedDark by bool("background_picked_dark", false)
    var backgroundTone: BackgroundTone
        get() = BackgroundTone.entries.firstOrNull { it.name == backgroundName } ?: BackgroundTone.DEFAULT
        set(v) { backgroundName = v.name }
    val customBackground: Int? get() = ColourCode.parse(backgroundName)
    var accent by string("accent", ColourCode.DEFAULT_ACCENT, valid = ColourCode::validAccent)

    /** Colours the person mixed, or took from their photo. */
    class OwnColours internal constructor(internal val accent: String, internal val background: String, internal val pickedDark: Boolean, internal val photo: Boolean)

    /** What there is of those; null while the app wears nothing but its icon's look. */
    val ownColours: OwnColours? get() = OwnColours(accent, backgroundName, backgroundPickedDark, matchPhotoColors)
        .takeUnless { it.accent == ColourCode.DEFAULT_ACCENT && it.background == BackgroundTone.DEFAULT.name && !it.photo }

    /** Puts [own] colours on, or with none, leaves every colour to the look of the app icon. */
    fun wear(own: OwnColours?) {
        accent = own?.accent ?: ColourCode.DEFAULT_ACCENT
        backgroundName = own?.background ?: BackgroundTone.DEFAULT.name
        backgroundPickedDark = own?.pickedDark ?: false
        matchPhotoColors = own?.photo ?: false
    }

    var toolbarOnTop by bool("toolbar_top", false)
    /** The address at the top and five buttons at the bottom; off, [toolbarOnTop] decides. */
    var splitToolbar by bool("toolbar_split", true)
    val addressAtTop get() = splitToolbar || toolbarOnTop
    val actionsAtTop get() = !splitToolbar && toolbarOnTop
    var showNavButtons by bool("nav_buttons", false)
    /** Pull down at the top of a page to reload it. */
    var pullToRefresh by bool("pull_to_refresh", true)
    var hideBarOnScroll by bool("hide_bar_on_scroll", true)
    // A new key: the redesign starts with its own typeface, and the book type is there for who wants it.
    var serifHeadings by bool("serif_headings_v2", false)
    var greetingName by string("greeting_name", "", maxLen = 30)
    private var shortcutsName by string("home_shortcuts", HomeShortcuts.BOOKMARKS_FIRST.name, allowed = HomeShortcuts.entries.map { it.name }.toSet())
    var homeShortcuts: HomeShortcuts
        get() = HomeShortcuts.entries.firstOrNull { it.name == shortcutsName } ?: HomeShortcuts.BOOKMARKS_FIRST
        set(v) { shortcutsName = v.name }
    var showStats by bool("show_stats", false)
    var showQuotes by bool("show_quotes", true, export = false)
    // A new key, so the glass that 1.9.1 switched off comes back on now that the crash is fixed.
    var liquidGlass by bool("liquid_glass_v3", true)
    /** Bumped whenever the home photo changes, so screens reload it. 0 = no photo. */
    var homePhotoVersion by long("home_photo_version", 0L)
    /** Colours taken from the home photo (ARGB), and whether the app uses them. */
    var photoAccent by int("photo_accent", 0, Int.MIN_VALUE..Int.MAX_VALUE, export = false)
    var photoTint by int("photo_tint", 0, Int.MIN_VALUE..Int.MAX_VALUE, export = false)
    var matchPhotoColors by bool("match_photo_colors", false)
    var textZoom by int("text_zoom", 100, 70..200)
    var darkenWebsites by bool("darken_websites", false)
    /** uBO's Cookie Notices and Annoyances lists. */
    var blockAnnoyances by bool("block_annoyances", true)
    /** The lists added or taken off, "id|1,id|0" (see shields/Topics); those not named do as they start. */
    private var topicsSaid by string("filter_topics", Topic.START, maxLen = 2_000, valid = { v -> v.all { it in 'a'..'z' || it in '0'..'9' || it in "-|," } })
    val topics: Map<String, Boolean> get() = topicsSaid.split(',').filter { '|' in it }.associate { it.substringBefore('|') to it.endsWith("|1") }
    fun setTopic(id: String, on: Boolean) { topicsSaid = (topics + (id to on)).entries.joinToString(",") { "${it.key}|${if (it.value) 1 else 0}" } }
    /** Lists added by their address, one to a line (see [app.cookies.browser.shields.OwnList]). */
    var ownLists by string("own_lists", "", maxLen = 12_000)
    /** Your own filter rules, and what you had hidden on pages, one to a line. */
    var ownRules by string("own_rules", "", maxLen = 200_000)
    /** What the parts you hid were or said, so the list of them can be read (see shields/OwnRules). */
    var hiddenNames by string("hidden_names", "", maxLen = 100_000)
    /** Downloads wait while the phone is on mobile data. */
    var downloadsOnWifi by bool("downloads_wifi_only", false)
    /** The most KB a second for all downloads together; 0 for as fast as it goes (see downloads/Pace). */
    var downloadSpeedLimit by int("download_speed_limit", 0, 0..51_200)
    /** The most points in the game for when there's no internet (see ui/GameScreen). */
    var gameBest by int("game_best", 0, 0..10_000_000)
    // The reading view: how large its words are, in which typeface and on what (see ui/ReaderScreen).
    var readerSize by int("reader_size", 100, 80..180)
    var readerSerif by bool("reader_serif", true)
    var readerPaper by string("reader_paper", "APP", maxLen = 10)
    /** The language pages were last translated into; empty until then. */
    var translateTo by string("translate_to", "", maxLen = 10, valid = { v -> v.isEmpty() || v in app.cookies.browser.Translate.LANGUAGES })
    /** Night makes everything dark, websites included. */
    val darkenPages: Boolean get() = darkenWebsites || themeMode == ThemeMode.NIGHT
    var reduceMotion by bool("reduce_motion", false)
    var haptics by bool("haptics", true)
    var restoreTabs by bool("restore_tabs", true)

    // Totals shown on the home page (kept out of backups)
    var statBlocked by long("stat_blocked", 0L)
    var statUpgrades by long("stat_upgrades", 0L)
    var statPopups by long("stat_popups", 0L)

    // Sites where the person turned Shields down
    private val offHosts = mutableStateOf(prefs.getStringSet("shields_off", emptySet())!!.toSet())
    val shieldsOffHosts: Set<String> get() = offHosts.value

    fun setShields(host: String, on: Boolean) {
        val h = host.removePrefix("www.").lowercase()
        if (h.isEmpty()) return
        val next = if (on) offHosts.value - h else offHosts.value + h
        offHosts.value = next
        prefs.edit().putStringSet("shields_off", next).apply()
    }

    fun shieldsOn(host: String): Boolean = blockAds && host.removePrefix("www.").lowercase() !in offHosts.value

    // What you chose for one site with the shield (kept out of backups): no scripts, and nothing kept once it's closed.
    private val scriptless = mutableStateOf(prefs.getStringSet("sites_no_scripts", emptySet())!!.toSet())
    private val forgotten = mutableStateOf(prefs.getStringSet("sites_forgotten", emptySet())!!.toSet())

    fun scriptsBlocked(host: String): Boolean = scriptless.value.isNotEmpty() && host.removePrefix("www.").lowercase() in scriptless.value
    fun setScriptsBlocked(host: String, on: Boolean) {
        val h = host.removePrefix("www.").lowercase()
        if (h.isEmpty()) return
        scriptless.value = if (on) scriptless.value + h else scriptless.value - h
        prefs.edit().putStringSet("sites_no_scripts", scriptless.value).apply()
    }

    /** [site] is the whole site (example.co.uk), as its cookies are shared between its parts. */
    fun forgetsOnClose(site: String): Boolean = site in forgotten.value
    fun setForgetsOnClose(site: String, on: Boolean) {
        if (site.isEmpty()) return
        forgotten.value = if (on) forgotten.value + site else forgotten.value - site
        prefs.edit().putStringSet("sites_forgotten", forgotten.value).apply()
    }

    /** Close walls that ask to turn off the ad blocker, and hide it from the sites that show them. */
    var passAdWalls by bool("pass_ad_walls", true)

    // Sites that check for ad blockers (kept out of backups; cleared with browsing data)
    private val adWalls = mutableStateOf(prefs.getStringSet("ad_wall_sites", emptySet())!!.toSet())
    val adWallSites: Set<String> get() = adWalls.value

    fun setAdWallSite(site: String, on: Boolean) {
        if (site.isEmpty()) return
        val next = if (on) (adWalls.value + site).let { if (it.size > 400) it.drop(it.size - 400).toSet() else it } else adWalls.value - site
        adWalls.value = next
        prefs.edit().putStringSet("ad_wall_sites", next).apply()
    }

    fun forgetAdWalls() {
        adWalls.value = emptySet()
        prefs.edit().remove("ad_wall_sites").apply()
    }

    // Sites you signed in to with another site's account: "site|until" (kept out of backups)
    private val signIns = mutableStateOf(prefs.getStringSet("signin_sites", emptySet())!!.toSet())

    fun signedInWithProvider(host: String, now: Long = System.currentTimeMillis()): Boolean {
        if (host.isEmpty()) return false
        val site = UrlUtils.site(host.lowercase())
        return signIns.value.any { it.substringBefore('|') == site && (it.substringAfter('|').toLongOrNull() ?: 0L) > now }
    }

    /** Returns true if [host]'s site wasn't remembered yet (so its pages need the new cookie policy). */
    fun rememberSignIn(host: String, now: Long = System.currentTimeMillis()): Boolean {
        val site = UrlUtils.site(host.lowercase())
        if (site.isEmpty()) return false
        val wasNew = !signedInWithProvider(site, now)
        val next = signIns.value.filter { it.substringBefore('|') != site && (it.substringAfter('|').toLongOrNull() ?: 0L) > now }.toSet() +
            "$site|${now + SIGN_IN_DAYS * 86_400_000L}"
        signIns.value = next
        prefs.edit().putStringSet("signin_sites", next).apply()
        return wasNew
    }

    fun forgetSignIns() {
        signIns.value = emptySet()
        prefs.edit().remove("signin_sites").apply()
    }

    // Session (kept out of backups)
    var sessionJson by string("session", "", export = false, maxLen = Int.MAX_VALUE)
    /** The WhatsApp statuses folder the person gave Cookies access to (a document tree address). */
    var statusFolder by string("status_folder", "", export = false, maxLen = 2000)

    // ------------------------------------------------------------- backups

    fun exportJson(): JSONObject = JSONObject().apply { exportable.forEach { (k, e) -> put(k, e.get()) } }

    fun exportShieldsOff(): JSONArray = JSONArray(offHosts.value.sorted())

    /** Applies known, valid values; ignores everything else. Returns how many were applied. */
    fun importJson(o: JSONObject): Int {
        var n = 0
        val keys = o.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (exportable[k]?.set?.invoke(o.opt(k)) == true) n++
        }
        return n
    }

    fun importShieldsOff(arr: JSONArray): Int {
        val hosts = (0 until arr.length()).mapNotNull { arr.optString(it).trim().lowercase().takeIf { h -> h.matches(Regex("^[a-z0-9.-]{1,253}$")) } }
        val next = offHosts.value + hosts
        offHosts.value = next
        prefs.edit().putStringSet("shields_off", next).apply()
        return hosts.size
    }
}
