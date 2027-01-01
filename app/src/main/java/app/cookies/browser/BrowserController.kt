package app.cookies.browser

import android.Manifest
import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.print.PrintAttributes
import android.print.PrintManager
import android.app.UiModeManager
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import app.cookies.browser.browser.BrowserTab
import app.cookies.browser.browser.Preconnector
import app.cookies.browser.browser.AutoReload
import app.cookies.browser.accounts.AccountAssistant
import app.cookies.browser.ui.CookieIcon
import app.cookies.browser.ui.Buzz
import app.cookies.browser.ui.Buzzer
import app.cookies.browser.ui.MenuDrag
import app.cookies.browser.ui.launchTheme
import app.cookies.browser.downloads.DownloadItem
import app.cookies.browser.downloads.PageDownloads
import app.cookies.browser.downloads.PageFetchException
import app.cookies.browser.security.SafetyGuard
import app.cookies.browser.passwords.PasswordAssistant
import app.cookies.browser.browser.PopupCheck
import app.cookies.browser.browser.OnScreen
import app.cookies.browser.browser.TabGroup
import app.cookies.browser.browser.PageError
import app.cookies.browser.browser.FilePicker
import app.cookies.browser.browser.RequestFields
import app.cookies.browser.media.VideoSlide
import app.cookies.browser.browser.SearchEngine
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.browser.WebViewFactory
import app.cookies.browser.browser.SearchSuggest
import app.cookies.browser.data.CrashLog
import app.cookies.browser.data.Backup
import app.cookies.browser.data.BookmarkCodec
import app.cookies.browser.data.ThemeMode
import app.cookies.browser.downloads.ContentDisposition
import app.cookies.browser.grabber.GrabBest
import app.cookies.browser.grabber.GrabChoice
import app.cookies.browser.grabber.GrabChoices
import app.cookies.browser.grabber.GrabFacts
import app.cookies.browser.grabber.GrabGroup
import app.cookies.browser.grabber.GrabGroups
import app.cookies.browser.grabber.GrabItem
import app.cookies.browser.grabber.GrabKind
import app.cookies.browser.grabber.GrabRoute
import app.cookies.browser.grabber.GrabScript
import app.cookies.browser.grabber.GrabView
import app.cookies.browser.grabber.Grabber
import app.cookies.browser.grabber.LookAlikes
import app.cookies.browser.grabber.PictureLook
import app.cookies.browser.grabber.StreamInfo
import app.cookies.browser.downloads.MediaStoreSaver
import app.cookies.browser.downloads.DownloadRepository
import app.cookies.browser.downloads.LinkFormats
import app.cookies.browser.downloads.LinkInspector
import app.cookies.browser.downloads.LinkKind
import app.cookies.browser.downloads.PageFile
import app.cookies.browser.downloads.PrivateSession
import app.cookies.browser.downloads.Start
import app.cookies.browser.ui.isPlainFileLink
import app.cookies.browser.ui.linkPrompt
import app.cookies.browser.media.MediaCandidate
import app.cookies.browser.media.NowPlaying
import app.cookies.browser.browser.CookiesWebView
import app.cookies.browser.media.MediaPlaybackService
import androidx.lifecycle.coroutineScope
import app.cookies.browser.media.MediaDetector
import app.cookies.browser.media.MediaKind
import app.cookies.browser.tor.TorState
import app.cookies.browser.downloads.SiteEngine
import app.cookies.browser.downloads.SiteInfo
import app.cookies.browser.downloads.SiteOptions
import app.cookies.browser.security.Borders
import androidx.compose.ui.graphics.asImageBitmap
import app.cookies.browser.data.HomePhoto
import app.cookies.browser.shields.ResourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import app.cookies.browser.ui.PageLight
import java.io.File

enum class Screen {
    DOWNLOADS, SETTINGS, HISTORY, BOOKMARKS, GRABBER, CUSTOMIZE, PASSWORDS,
    SEARCH_SETTINGS, ACCOUNT_SETTINGS, PRIVACY_SETTINGS, SHIELD_SETTINGS, DOWNLOAD_SETTINGS, LIBRARY_SETTINGS, ABOUT,
    ACCENT_MIXER, BACKGROUND_MIXER, APP_ICONS, READER, HIDDEN, GAME,
    /** The folders of Shields (see ui/ShieldFolders). */
    SHIELD_ADS, SHIELD_BOXES, SHIELD_DISTRACTIONS, SHIELD_PRIVACY, SHIELD_OWN,
}

/** The buttons at the bottom that offer more when they're held. (The menu's own opens the menu.) */
enum class NavButton { HOME, BOOKMARKS, SEARCH, TABS }

sealed interface Sheet {
    data object Tabs : Sheet
    data object Shields : Sheet
    data object Menu : Sheet
    /** What one of the buttons at the bottom offers when it's held (see ui/QuickMenu). */
    data class Quick(val button: NavButton) : Sheet
    data object AddDownload : Sheet
    data object Translate : Sheet
    /** The tabs you closed since Cookies started. */
    data object ClosedTabs : Sheet
    data class Link(val linkUrl: String?, val imageUrl: String?, val tabId: Long) : Sheet
    data class DownloadPrompt(
        val url: String,
        val fileName: String,
        val size: Long,
        val mime: String?,
        val referer: String?,
        val userAgent: String?,
        val isStream: Boolean,
        /** URL-encoded form fields when the file only comes as the answer to a POST. */
        val postBody: String? = null,
        /** The link that was tapped, when [url] is where it redirected (see DownloadItem.fallbackUrl). */
        val fallbackUrl: String? = null,
        /** For a file the page built (blob:): the tab whose page has it. */
        val pageTabId: Long? = null,
        val singleRequest: Boolean = false,
        /** The private tabs it comes from: their cookies, and nothing written down. */
        val session: PrivateSession? = null,
    ) : Sheet {
        /** An Android app to install, not a file to look at. */
        val isApp: Boolean get() = mime == "application/vnd.android.package-archive" ||
            listOf(fileName, url.substringBefore('?').substringBefore('#')).any { n -> n.substringAfterLast('.', "").lowercase() in setOf("apk", "apks", "xapk", "apkm", "aab") }
    }
    /** "Save password?" after a sign-in or sign-up went through ([update]: a different one is saved). */
    data class SavePassword(val origin: String, val username: String, val password: String, val update: Boolean) : Sheet
    /** The accounts added to Cookies. */
    data object Accounts : Sheet
    /** Adding an account, with a service already chosen or not. */
    data class AddAccount(val provider: app.cookies.browser.accounts.AccountProvider? = null) : Sheet
    /** One account: its inbox, account page, sign-in, picture and removal. */
    data class Account(val id: String) : Sheet
    /** A site asking for a username and password itself (HTTP authentication). */
    class HttpAuth(
        val tabId: Long,
        val origin: String,
        val realm: String,
        val handler: android.webkit.HttpAuthHandler,
        val username: String,
        val password: String,
        /** The last answer was turned down. */
        val failed: Boolean,
    ) : Sheet
}

enum class GrabSort(val label: String) {
    BEST("Best"), QUALITY("Resolution"), SIZE("File size"), PAGE("Page order"), NAME("Name");

    /** What the two directions are called. */
    val down: String get() = when (this) { BEST -> "Best first"; QUALITY -> "Largest first"; SIZE -> "Biggest first"; PAGE -> "Top first"; NAME -> "A to Z" }
    val up: String get() = when (this) { BEST -> "Best last"; QUALITY -> "Smallest first"; SIZE -> "Smallest first"; PAGE -> "Bottom first"; NAME -> "Z to A" }
}

enum class GrabFilter(val label: String) { ALL("All"), VIDEO("Video"), AUDIO("Audio"), IMAGES("Pictures"), FILES("Files") }

/** One Grabber scan of one page, with the person's filters and selection. */
class GrabSession(val tabId: Long, val pageUrl: String, val pageTitle: String, /** When it looks at a private tab. */ val session: PrivateSession? = null) {
    val items = mutableStateListOf<GrabItem>()
    var scanning by mutableStateOf(true)
    val selected = mutableStateMapOf<String, Boolean>()
    val sizes = mutableStateMapOf<String, Long>()
    val dims = mutableStateMapOf<String, Pair<Int, Int>>()
    /** Stream sizes here are estimates (bitrate × length). */
    val estimated = mutableStateMapOf<String, Boolean>()
    /** A picture to show for media that has no poster of its own. */
    var preview by mutableStateOf<String?>(null)
    var filter by mutableStateOf(GrabFilter.ALL)
    /** What "Filter and sort" narrows the list to. */
    var view by mutableStateOf(GrabView())
    var sort by mutableStateOf(GrabSort.BEST)
    /** The other way round. */
    var reversed by mutableStateOf(false)
    /** Pictures in a row. */
    var columns by mutableStateOf(3)
    var search by mutableStateOf("")
    var searchOpen by mutableStateOf(false)
    var selectedOnly: Boolean
        get() = view.selectedOnly
        set(v) { if (v != view.selectedOnly) view = view.copy(selectedOnly = v) }
    var scanGeneration = 0
    val imageDigests = mutableStateMapOf<String, String>()
    private val chosen = mutableStateMapOf<String, String>()

    /** What the streams' own playlists say (see GrabStreams). */
    val streams = mutableStateMapOf<String, StreamInfo>()
    /** The page or frame that asked for a file, when it wasn't the page itself: video hosts check it. */
    private val referers = HashMap<String, String>()

    /** An original is asked for plainly: its site has nothing to do with the page that showed a copy of it. */
    fun refererOf(url: String): String? =
        if (url in originals.value) null else (referers[url] ?: pageUrl).takeIf { it.startsWith("http") }
    fun noteReferer(url: String, referer: String) { referers[url] = referer }

    // Asked for with every picture that comes into view: looked up, not searched for.
    private val originals = androidx.compose.runtime.derivedStateOf { items.filter { it.original }.mapTo(HashSet()) { it.url } }
    private val shownSizes = androidx.compose.runtime.derivedStateOf {
        HashMap<String, Pair<Int, Int>>().also { m -> items.forEach { if (it.width > 0 && it.height > 0) m.putIfAbsent(it.url, it.width to it.height) } }
    }

    // ---- what the pictures look like (see LookAlikes)

    /** Show pictures and videos that look the same as one. */
    var combine by mutableStateOf(true)
    val lookAlikes = LookAlikes()
    /** Address to family, for everything that has a look-alike here. */
    var twins by mutableStateOf<Map<String, String>>(emptyMap())
    /** What each picture looks like, by the address it's shown from. Set once all are read, so the order changes once. */
    var looks by mutableStateOf<Map<String, PictureLook>>(emptyMap())
    /** How many pictures are still to be compared; 0 when done. */
    var comparing by mutableStateOf(0)
    /** Originals that turned out not to be there. */
    val gone = mutableStateMapOf<String, Boolean>()

    /** The address a picture is shown from: an original is shown by the copy the page has. */
    fun shownFrom(item: GrabItem): String = if (item.original) item.poster else item.url
    fun measured(item: GrabItem): Boolean = !item.original || dims[item.url] != null || sizes[item.url] != null

    fun groups() = GrabGroups.group(
        app.cookies.browser.grabber.GrabOriginals.worthwhile(items, gone.keys), sizes, dims, imageDigests, streams, estimated, if (combine) twins else emptyMap(),
    )

    /** Pixels of [item], or of the copy it's shown by while it hasn't been measured. */
    fun sizeOf(item: GrabItem): Pair<Int, Int>? =
        (if (item.original) dims[item.url] else null) ?: (if (item.width > 0 && item.height > 0) item.width to item.height else dims[item.url])
            ?: if (item.original) dims[item.poster] ?: shownSizes.value[item.poster] else null

    private fun isSmall(g: GrabGroup): Boolean {
        // The copy on the page says whether it's an icon; an original's size isn't known.
        val seen = g.variants.filterNot { it.original }.ifEmpty { g.variants }
        return seen.all { v -> val d = dims[v.url]; Grabber.isSmall(if (d == null) v else v.copy(width = d.first, height = d.second), sizes[v.url]) }
    }

    /** Any copy will do: only one of them is looked at. */
    fun lookOf(g: GrabGroup): PictureLook? = looks[shownFrom(choice(g).item)] ?: g.variants.firstNotNullOfOrNull { looks[it.url] }

    fun facts(g: GrabGroup): GrabFacts {
        val c = choice(g)
        val d = sizeOf(c.item)
        val lines = (c.rank / 100_000L).toInt()
        val film = g.kind == GrabKind.VIDEO || g.kind == GrabKind.STREAM
        return GrabFacts(
            g.kind, g.variants.mapNotNullTo(LinkedHashSet()) { v -> GrabChoices.formatOf(v).takeIf { it.isNotEmpty() && it != "Stream" && it != "DASH" } },
            width = d?.first ?: if (film) lines * 16 / 9 else 0, height = d?.second ?: if (film) lines else 0,
            hue = lookOf(g)?.hue, versions = g.choices.size, small = isSmall(g), selected = isSelected(g),
            unmeasured = !measured(c.item) && c.item.width == 0,
        )
    }

    /** How much an item stands out among those of its kind (see GrabBest). */
    fun score(g: GrabGroup): Double {
        val c = choice(g)
        return when (g.kind) {
            GrabKind.IMAGE -> {
                val d = sizeOf(c.item)
                GrabBest.score(GrabBest.Picture(
                    d?.first ?: 0, d?.second ?: 0, original = g.variants.any { it.original }, look = lookOf(g),
                    furniture = g.variants.any { it.isPagePreview }, small = isSmall(g),
                ))
            }
            // Of two equally sharp videos the longer one: the short ones are adverts and previews.
            GrabKind.VIDEO, GrabKind.STREAM -> c.rank.toDouble() + (streams[c.item.url]?.seconds ?: 0.0).coerceAtMost(3_600.0)
            else -> c.rank.toDouble()
        }
    }
    private fun sorted(list: List<GrabGroup>) = list.map { it to score(it) }.sortedByDescending { it.second }.map { it.first }

    /** [list] the way it's shown. */
    fun ordered(list: List<GrabGroup>): List<GrabGroup> {
        val down = when (sort) {
            GrabSort.PAGE -> list
            GrabSort.BEST -> sorted(list)
            GrabSort.SIZE -> list.sortedByDescending { choice(it).bytes }
            GrabSort.NAME -> list.sortedBy { Grabber.fileName(pick(it), pageTitle, 0).lowercase() }
            GrabSort.QUALITY -> list.map { g -> g to choice(g).let { c -> if (g.kind == GrabKind.IMAGE) sizeOf(c.item)?.let { it.first.toLong() * it.second } ?: 0L else c.rank } }
                .sortedWith(compareByDescending<Pair<GrabGroup, Long>> { it.second }.thenByDescending { choice(it.first).bytes }).map { it.first }
        }
        return if (reversed) down.asReversed() else down
    }
    fun isSelected(g: GrabGroup) = g.sources.any { selected[it] == true }

    /** The quality to download: the one picked, or the best. */
    fun choice(g: GrabGroup): GrabChoice = g.choice(chosen[g.key] ?: g.sources.firstNotNullOfOrNull { chosen[it] })
    fun pick(g: GrabGroup): GrabItem = choice(g).item
    fun select(g: GrabGroup, on: Boolean) {
        // Picked by hand from here on.
        best = 0
        g.sources.forEach { selected.remove(it) }
        if (on) selected[pick(g).url] = true
        if (selected.isEmpty()) selectedOnly = false
    }

    /** Remembers which quality of [g] to download; null goes back to the best. */
    fun setChoice(g: GrabGroup, id: String?) {
        chosen.remove(g.key)
        g.sources.forEach { chosen.remove(it) }
        if (id == null) return
        chosen[g.key] = id
        // Under its address too: the group's name can change when a playlist brings more files together.
        chosen[GrabChoices.addressOf(id)] = id
    }
    fun choose(g: GrabGroup, item: GrabItem?) {
        setChoice(g, item?.url)
        select(g, true)
    }

    /** How many of the best are selected; 0 when it isn't the best that are. */
    var best by mutableStateOf(0)

    /** What "Select best" chooses from: a page's documents aren't better or worse than each other. */
    fun rated(groups: List<GrabGroup>) = groups.filter { it.kind != GrabKind.FILE }

    /**
     * Selects the [count] best of [groups], each in its best quality, and nothing else: the few that stand out
     * unless a number is given (see GrabBest).
     */
    fun pickBest(groups: List<GrabGroup>, count: Int = 0) {
        val kinds = rated(groups).groupBy { g -> when (g.kind) { GrabKind.VIDEO, GrabKind.STREAM -> 0; GrabKind.AUDIO -> 2; else -> 1 } }.toSortedMap().values.map(::sorted)
        val n = if (count > 0) count else kinds.sumOf { GrabBest.share(it.size) }
        val picks = GrabBest.interleave(kinds).take(n)
        selected.clear()
        picks.forEach { choose(it, null) }
        best = picks.size
    }
    fun selectedChoices(groups: List<GrabGroup> = groups()): List<GrabChoice> = groups.filter(::isSelected).map(::choice).distinctBy { it.id }
    fun selectedItems(groups: List<GrabGroup> = groups()) = selectedChoices(groups).map { it.item }.distinctBy { it.url }
    fun clearSelection() { selected.clear(); best = 0; selectedOnly = false }
    fun reviewSelected() {
        search = ""
        searchOpen = false
        filter = GrabFilter.ALL
        view = GrabView(hideSmall = view.hideSmall, selectedOnly = true)
    }

    fun replaceResults(results: List<GrabItem>) {
        val old = groups().filter(::isSelected)
        val keys = old.mapTo(HashSet()) { it.key }
        val sources = old.flatMapTo(HashSet()) { it.sources }
        items.clear()
        items.addAll(results)
        val current = groups()
        val live = results.mapTo(HashSet()) { it.url }
        chosen.keys.filter { k -> chosen[k]?.let(GrabChoices::addressOf) !in live }.forEach { chosen.remove(it) }
        selected.clear()
        val picked = best
        current.filter { it.key in keys || it.sources.any(sources::contains) }.forEach { select(it, true) }
        best = picked
        if (selected.isEmpty()) selectedOnly = false
    }

    /** How far down the list you were, for coming back from a preview. */
    val scroll = androidx.compose.foundation.lazy.grid.LazyGridState()
}

/** How many pictures are compared with each other at most. */
private const val MAX_LOOKS = 400

/** How long the Grabber waits for streams' playlists before showing what it has. */
private const val GRAB_SETTLE_MS = 3_500L

/** How many group colours there are; see TabSwitcher. */
const val GROUP_COLORS = 6

class UiMessage(val text: String, val actionLabel: String? = null, val action: (() -> Unit)? = null) {
    val id = System.nanoTime()
}

/** Holds the browser's state and does what the UI asks. Lives as long as the activity. */
class BrowserController(internal val activity: ComponentActivity) {
    internal var updateDialogOpen by mutableStateOf(false)
    val app = CookiesApp.instance
    val settings = app.settings
    val shields = app.shields
    val downloads = app.downloads
    val history = app.history
    val tor = app.tor
    /** Sliding YouTube's video down to have it alone on the screen, as in YouTube's own app. */
    val videoSlide = VideoSlide(
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + androidx.compose.ui.platform.AndroidUiDispatcher.Main),
        object : VideoSlide.Host {
            override fun maySlide() = videoMaySlide()
            override fun screenHeight() = activity.window.decorView.height
            override fun videoAlone(alone: Boolean) = showVideoAlone(alone)
            override fun tell(message: String) { runCatching { current?.pageReply?.postMessage(message) } }
            override fun reduceMotion() = settings.reduceMotion
        },
    )

    /** The built-in password manager, as it works in pages. */
    val passwords = PasswordAssistant(this, app.passwords)
    /** Accounts added to Cookies, and noticing sign-ins to their services (see AccountAssistant). */
    val accounts = AccountAssistant(this, app.accounts)

    val tabs = mutableStateListOf<BrowserTab>()
    val groups = mutableStateListOf<TabGroup>()
    /** The group the tab switcher shows opened, if any. */
    var switcherGroupId by mutableStateOf<Long?>(null)
    private var nextGroupId = 1L
    var currentId by mutableLongStateOf(-1L)
        private set
    val current: BrowserTab? get() = tabs.firstOrNull { it.id == currentId }

    // ---------------------------------------------------------------- windows

    /**
     * Small windows a site opened over its page ("Continue with Google" and other sign-ins, payment
     * and sharing windows), or Cookies did to sign in to an account. Each belongs to a tab and is
     * shown over it (see ui/SiteWindow.kt): the page that asked stays where it is, running, and is
     * there again the moment the window is done. As tabs they threw you from page to page, and left a
     * tab group behind.
     */
    val windows = mutableStateListOf<BrowserTab>()

    /** The tab a window is over (a window may have opened another). */
    private fun tabUnder(w: BrowserTab): Long? {
        var id = w.openerId
        repeat(8) { id = windows.firstOrNull { it.id == id }?.openerId ?: return id }
        return id
    }

    /** The window in front, if any. */
    val window: BrowserTab?
        get() = windows.lastOrNull { w -> tabUnder(w) == currentId && (topScreen == null || topScreen == w.overScreen) }

    /** The page you're using: the window in front, or the tab. */
    val front: BrowserTab? get() = window ?: current

    private fun findPage(id: Long): BrowserTab? = tabs.firstOrNull { it.id == id } ?: windows.firstOrNull { it.id == id }

    /** Opens [url] in a window of its own over whatever is on screen. */
    fun openOver(url: String): BrowserTab {
        val w = BrowserTab(nextTabId++, url).apply { openerId = currentId; overScreen = topScreen; forAccount = true; lastUsed = SystemClock.uptimeMillis() }
        windows.add(w)
        load(w, url)
        return w
    }

    /** The window in front becomes an ordinary tab, next to the one it was over. */
    fun windowToTab() {
        val w = window ?: return
        val under = tabs.indexOfFirst { it.id == tabUnder(w) }
        windows.remove(w)
        w.overScreen = null
        tabs.add(if (under < 0) tabs.size else under + 1, w)
        closeAllScreens()
        selectTab(w)
    }

    /** Takes a window away; its page goes once it has slid out of sight. */
    private fun dropWindow(w: BrowserTab) {
        windows.filter { it.openerId == w.id }.forEach { dropWindow(it) }
        if (!windows.remove(w)) return
        w.webView?.stopLoading()
        // The page below it is one like the others again.
        main.postDelayed({ destroyWebView(w); enforceLiveLimit() }, 450)
        front?.webView?.requestFocus()
    }

    private val waiting = ArrayList<() -> Unit>()
    private var calmLooks = 0
    private var looks = 0
    private val lookForCalm = object : Runnable {
        override fun run() {
            if (waiting.isEmpty()) return
            looks++
            val busy = window != null || sheet != null || editingAddress || message != null
            // A page that never quite finishes loading isn't waited for longer than 8 seconds.
            calmLooks = if (busy || (current?.loading == true && looks < 32)) 0 else calmLooks + 1
            if (calmLooks >= 3 || looks > 480) {
                looks = 0
                calmLooks = 0
                waiting.removeAt(0)()
            }
            if (waiting.isNotEmpty()) main.postDelayed(this, 250)
        }
    }

    /**
     * Runs [then] once the page in front has settled: no window or sheet over it, no message showing,
     * and not loading. One at a time: a sign-in is often followed by two questions (save the password?
     * add the account?), which used to come up together, on top of the page still signing you in.
     */
    fun whenCalm(first: Boolean = false, then: () -> Unit) {
        if (waiting.isEmpty()) { looks = 0; calmLooks = 0 }
        if (first) waiting.add(0, then) else waiting.add(then)
        main.removeCallbacks(lookForCalm)
        main.postDelayed(lookForCalm, 250)
    }

    /** Screens stacked over the browser; empty means the browser itself is showing. */
    /** What can be done with the page: reading it, translating it, hiding something on it. */
    val tools by lazy { PageTools(this) }
    val screens = mutableStateListOf<Screen>()
    val topScreen: Screen? get() = screens.lastOrNull()
    /** Whether it's day in the offline game: the phone's own clock has to be readable over it. Null while it isn't open. */
    var gameIsLight by mutableStateOf<Boolean?>(null)
    var navForward by mutableStateOf(true)
        private set
    var grab by mutableStateOf<GrabSession?>(null)
        private set
    var importPreview by mutableStateOf<Backup.Parsed?>(null)
    val bookmarks = app.bookmarks
    var sheet by mutableStateOf<Sheet?>(null)
    var editingAddress by mutableStateOf(false)

    /** Banking and other important sites, fake copies of them, and the lock on Cookies (see SafetyGuard). */
    val safety: SafetyGuard = SafetyGuard(this)
    var fullscreenView by mutableStateOf<View?>(null)
        private set
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    var message by mutableStateOf<UiMessage?>(null)
        private set

    private var nextTabId = 1L
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    /** The tab whose page asked for files. */
    private var filesFor = -1L
    private var askedNotifications = false
    private val main = Handler(Looper.getMainLooper())

    // ------------------------------------------------------------ connection drops

    /** Loads pages that failed because the connection dropped or changed again by themselves (see AutoReload). */
    val autoReload = AutoReload(
        post = { delay, task -> main.postDelayed(task, delay) },
        cancel = { main.removeCallbacks(it) },
        online = { isOnline() },
    ).also { ar ->
        ar.reload = { id, url ->
            val t = tabs.firstOrNull { it.id == id }
            // Only while the error page for that address is still up: anything else means you moved on.
            if (t != null && t.error?.url == url && t.error?.autoRetry == true) load(t, url, auto = true)
        }
    }

    /** Whether the phone has a connection that reaches the internet (true when Android can't say). */
    fun isOnline(): Boolean = runCatching {
        val cm = activity.getSystemService(android.net.ConnectivityManager::class.java) ?: return true
        val n = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(n) ?: return false
        caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(true)

    private val networkWatch = object : android.net.ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: android.net.Network) { main.post { autoReload.onOnline() } }
    }
    private val watchingNetwork = runCatching {
        activity.getSystemService(android.net.ConnectivityManager::class.java)?.registerDefaultNetworkCallback(networkWatch) != null
    }.getOrDefault(false)

    // ------------------------------------------------------------ HTTPS that doesn't answer

    private val upgradeWatch = HashMap<Long, Runnable>()

    /**
     * Cookies moved an http:// address to HTTPS. If the site doesn't answer over HTTPS within
     * [UPGRADE_WAIT_MS] it most likely has none (many such sites drop the connection silently, so
     * the page used to hang for a minute or more): then you're asked whether to open it without.
     */
    fun watchUpgrade(tab: BrowserTab, httpsUrl: String) {
        upgradeWatch.remove(tab.id)?.let(main::removeCallbacks)
        val original = tab.upgradedFrom ?: return
        val host = UrlUtils.host(httpsUrl)
        if (host.isEmpty() || settings.useTor || UrlUtils.isOnion(host)) { tab.upgradeWaitingFor = null; return }
        tab.upgradeWaitingFor = host
        val task = Runnable {
            upgradeWatch.remove(tab.id)
            if (tab.upgradeWaitingFor != host || tab.upgradedFrom != original || findPage(tab.id) == null) return@Runnable
            // (Any answer from the site cleared upgradeWaitingFor above. The progress bar can't tell:
            // it still shows the page before until the new one starts.)
            // Slow, or no HTTPS at all? If its encrypted port answers, it's only slow: go on waiting.
            app.appScope.launch {
                val slow = safety.answersSecurely(host)
                if (tab.upgradeWaitingFor != host || tab.upgradedFrom != original || findPage(tab.id) == null) return@launch
                tab.upgradeWaitingFor = null
                if (slow) return@launch
                runCatching { tab.webView?.stopLoading() }
                safety.noSecureWay(tab, original, badCertificate = false)
            }
        }
        upgradeWatch[tab.id] = task
        main.postDelayed(task, UPGRADE_WAIT_MS)
    }

    /** The site answered over HTTPS (or failed outright): nothing to wait for. */
    fun upgradeAnswered(tab: BrowserTab) {
        tab.upgradeWaitingFor = null
        upgradeWatch.remove(tab.id)?.let(main::removeCallbacks)
    }

    /** A page finished loading without an error. */
    fun onPageLoaded(tab: BrowserTab, url: String) {
        if (UrlUtils.host(url) == tab.upgradeWaitingFor) upgradeAnswered(tab)
        autoReload.forget(tab.id)
    }

    private val fileLauncher = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val files = Borders.picked(FilePicker.answer(result.resultCode, result.data), activity.packageName)
        if (files != null && fileCallback != null) app.uploads.picked(filesFor)
        fileCallback?.onReceiveValue(files)
        fileCallback = null
    }
    private val photoLauncher = activity.registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) setHomePhoto(uri)
    }
    private var photoForAccount: String? = null
    private val accountPhotoLauncher = activity.registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val id = photoForAccount
        photoForAccount = null
        if (uri != null && id != null) accounts.setPhoto(id, uri)
    }

    /** Picks a picture from the gallery for an account's avatar. */
    fun pickAccountPhoto(id: String) {
        photoForAccount = id
        runCatching { accountPhotoLauncher.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            .onFailure { photoForAccount = null; showMessage("No photo picker on this phone") }
    }

    /** The home background photo, loaded once and shared by the home page and Customize. */
    var homePhoto by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
        private set

    fun pickHomePhoto() {
        runCatching { photoLauncher.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            .onFailure { showMessage("No photo picker on this phone") }
    }

    private fun setHomePhoto(uri: android.net.Uri) {
        app.appScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val colors = HomePhoto.import(activity, uri)
                    colors to HomePhoto.load(activity)?.asImageBitmap()
                }
            }
            result.onSuccess { (colors, bmp) ->
                settings.photoAccent = colors.accent
                settings.photoTint = colors.tint
                settings.matchPhotoColors = true
                settings.homePhotoVersion = System.currentTimeMillis()
                homePhoto = bmp
                showMessage("Background set. Colours now match your photo.")
            }.onFailure { showMessage("Couldn't use that picture") }
        }
    }

    fun removeHomePhoto() {
        HomePhoto.remove(activity)
        settings.homePhotoVersion = 0L
        settings.photoAccent = 0
        settings.photoTint = 0
        homePhoto = null
    }

    private fun loadHomePhoto() {
        if (settings.homePhotoVersion == 0L) return
        app.appScope.launch {
            homePhoto = withContext(Dispatchers.IO) { runCatching { HomePhoto.load(activity)?.asImageBitmap() }.getOrNull() }
        }
    }

    private val notificationLauncher = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    private var pendingExport: String? = null
    private val exportLauncher = activity.registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        writeExport(uri, "Backup saved")
    }
    private val exportHtmlLauncher = activity.registerForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        writeExport(uri, "Bookmarks exported")
    }
    private val rulesOut = activity.registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri -> writeExport(uri, "Saved") }
    private val rulesIn = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) readText(uri) { text ->
            val n = shields.addOwnRules(text)
            showMessage(when (n) { 0 -> "Nothing new in that file"; 1 -> "1 rule added"; else -> "$n rules added" })
        }
    }
    private val importLauncher = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) readText(uri) { text ->
            runCatching { Backup.parse(text) }
                .onSuccess { importPreview = it }
                .onFailure { showMessage(it.message ?: "Couldn't read that file") }
        }
    }
    private val passwordImportLauncher = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) readText(uri) { text ->
            runCatching { passwords.store.importCsv(text) }
                .onSuccess { r ->
                    showMessage(
                        when {
                            r.added + r.updated == 0 -> "No new passwords in that file"
                            r.updated == 0 -> "Imported ${r.added} password${if (r.added == 1) "" else "s"}"
                            else -> "Imported ${r.added}, updated ${r.updated}"
                        },
                    )
                }
                .onFailure { showMessage(it.message ?: "Couldn't read that file") }
        }
    }
    private val passwordExportLauncher = activity.registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        writeExport(uri, "Passwords exported. Delete the file once you've imported it")
    }

    // ------------------------------------------------------------ passwords

    private var authOkUntil = 0L

    /**
     * Runs [then] after the fingerprint, face or screen lock (once every two minutes at most). With no
     * screen lock set, there is nothing to ask, so it just runs.
     */
    fun withDeviceAuth(title: String, then: () -> Unit) {
        if (SystemClock.elapsedRealtime() < authOkUntil || !hasScreenLock()) { then(); return }
        askScreenLock(title, then)
    }

    /** Whether the phone has a PIN, pattern or password (a fingerprint or face always comes with one). */
    fun hasScreenLock(): Boolean = activity.getSystemService(android.app.KeyguardManager::class.java)?.isDeviceSecure == true

    /** Asks for the fingerprint, face or screen lock now, however lately it was given. */
    internal fun askScreenLock(title: String, then: () -> Unit) {
        runCatching {
            val b = android.hardware.biometrics.BiometricPrompt.Builder(activity).setTitle(title)
                .setSubtitle("Use your fingerprint, face or screen lock")
            if (Build.VERSION.SDK_INT >= 30) {
                b.setAllowedAuthenticators(
                    android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                )
            } else @Suppress("DEPRECATION") b.setDeviceCredentialAllowed(true)
            b.build().authenticate(android.os.CancellationSignal(), activity.mainExecutor,
                object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult) {
                        authOkUntil = SystemClock.elapsedRealtime() + 120_000
                        then()
                    }
                })
        }.onFailure { showMessage("Couldn't ask for your screen lock") }
    }

    /** The password manager, behind the screen lock. */
    fun openPasswords() {
        sheet = null
        withDeviceAuth("Open your passwords") { open(Screen.PASSWORDS); updateSecureWindow() }
    }

    fun importPasswords() {
        runCatching { passwordImportLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/octet-stream", "*/*")) }
            .onFailure { showMessage("No app on this phone can pick a file") }
    }

    /** Writes every saved password, readable, to a file you choose (after the screen lock). */
    fun exportPasswords() {
        authOkUntil = 0L // always ask again for this one
        withDeviceAuth("Export your passwords") {
            pendingExport = passwords.store.exportCsv()
            runCatching { passwordExportLauncher.launch("Cookies passwords.csv") }
                .onFailure { pendingExport = null; showMessage("No app on this phone can save a file") }
        }
    }

    private val importHtmlLauncher = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) readText(uri) { text ->
            val found = BookmarkCodec.fromHtml(text)
            if (found.isEmpty()) showMessage("No bookmarks found in that file")
            else showMessage("Imported ${bookmarks.merge(found)} new bookmarks")
        }
    }

    // ------------------------------------------------------- WhatsApp statuses

    /** One status photo or video in WhatsApp's statuses folder. */
    data class StatusFile(val uri: Uri, val name: String, val mime: String, val modified: Long) {
        val isVideo get() = mime.startsWith("video/")
    }

    val statuses = mutableStateListOf<StatusFile>()
    var statusesLoaded by mutableStateOf(false); private set

    private val statusFolderLauncher = activity.registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree == null) return@registerForActivityResult
        runCatching { activity.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        settings.statusFolder = tree.toString()
        loadStatuses()
    }

    /**
     * Statuses you've viewed are kept by WhatsApp in Android/media/com.whatsapp/WhatsApp/Media/.Statuses.
     * Android lets an app read that folder only after you pick it once, so this opens the picker there.
     */
    fun pickStatusFolder() {
        val start = android.provider.DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents", "primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses",
        )
        runCatching { statusFolderLauncher.launch(start) }.onFailure { showMessage("No folder picker on this phone") }
    }

    fun hasStatusFolder(): Boolean {
        val saved = settings.statusFolder.ifEmpty { return false }
        return activity.contentResolver.persistedUriPermissions.any { it.uri.toString() == saved && it.isReadPermission }
    }

    fun loadStatuses() {
        val tree = settings.statusFolder.ifEmpty { return }.let(Uri::parse)
        app.appScope.launch {
            val found = withContext(Dispatchers.IO) {
                runCatching {
                    val children = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(
                        tree, android.provider.DocumentsContract.getTreeDocumentId(tree),
                    )
                    val cols = arrayOf(
                        android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE,
                        android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                    )
                    val list = ArrayList<StatusFile>()
                    activity.contentResolver.query(children, cols, null, null, null)?.use { c ->
                        while (c.moveToNext()) {
                            val mime = c.getString(2) ?: continue
                            if (!mime.startsWith("image/") && !mime.startsWith("video/")) continue
                            val uri = android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0))
                            list.add(StatusFile(uri, c.getString(1) ?: "status", mime, c.getLong(3)))
                        }
                    }
                    list.sortedByDescending { it.modified }
                }.getOrNull()
            }
            statuses.clear()
            if (found == null) { settings.statusFolder = ""; showMessage("Couldn't open that folder. Pick WhatsApp's .Statuses folder.") }
            else statuses.addAll(found)
            statusesLoaded = true
        }
    }

    fun saveStatuses(files: List<StatusFile>) {
        if (files.isEmpty()) return
        app.appScope.launch {
            val saved = withContext(Dispatchers.IO) {
                files.count { f ->
                    runCatching {
                        val input = activity.contentResolver.openInputStream(f.uri) ?: return@runCatching false
                        MediaStoreSaver.saveStream(activity, input, "Status_" + f.name, f.mime)
                        true
                    }.getOrDefault(false)
                }
            }
            showMessage(
                when {
                    saved == 0 -> "Couldn't save that"
                    saved == 1 -> "Saved to Downloads/${MediaStoreSaver.FOLDER}"
                    else -> "Saved $saved statuses to Downloads/${MediaStoreSaver.FOLDER}"
                },
            )
        }
    }

    // ------------------------------------------------------------------ links

    private val linkInspector: LinkInspector by lazy { LinkInspector(app.webHttp) }

    /** Looks at links as you, or as the visitor of a private tab. */
    fun inspectorFor(session: PrivateSession?): LinkInspector = session?.links ?: linkInspector

    /** The same for pictures and what the Grabber finds. */
    fun picturesFor(session: PrivateSession?): app.cookies.browser.grabber.GrabNet = session?.pictures ?: app.grabNet

    /** A magnet link goes to the torrent app on this phone; Cookies itself doesn't share files over BitTorrent. */
    fun openMagnet(link: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { activity.startActivity(intent) }
        catch (e: ActivityNotFoundException) { showMessage("Install a torrent app (like LibreTorrent) to open magnet links") }
    }

    // ---------------------------------------------------------------- screens

    fun open(target: Screen) {
        sheet = null
        editingAddress = false
        navForward = true
        screens.remove(target)
        screens.add(target)
        updateSecureWindow()
    }

    fun closeScreen() {
        if (screens.isEmpty()) return
        navForward = false
        if (screens.removeAt(screens.lastIndex) == Screen.READER) tools.leaveReader()
        updateSecureWindow()
    }

    fun closeAllScreens() {
        navForward = false
        if (screens.remove(Screen.READER)) tools.leaveReader()
        screens.clear()
        updateSecureWindow()
    }

    // ------------------------------------------------------------------ tabs

    fun newTab(url: String? = null, select: Boolean = true, fromApp: Boolean = false, private: Boolean = false): BrowserTab {
        val tab = BrowserTab(nextTabId++, url ?: "", isPrivate = private)
        tab.openedByApp = fromApp
        tab.lastUsed = SystemClock.uptimeMillis()
        tabs.add(tab)
        if (select) selectTab(tab)
        // Out of sight it loads right away, if there's room for one more page; otherwise once you go to it.
        else if (url != null && roomForOneMore()) ensureWebView(tab)
        return tab
    }

    // ---------------------------------------------------------- private tabs

    /**
     * Private tabs need WebView's separate profiles (Android System WebView 123 or newer): without
     * them, a "private" tab would share cookies with every other tab, so the option isn't offered.
     */
    val privateTabsSupported: Boolean by lazy {
        runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE) }.getOrDefault(false)
    }

    /** A new private tab: no history, its own cookies and site data, all wiped when the last one closes. */
    fun openPrivateTab(): BrowserTab? {
        if (!privateTabsSupported) { showMessage("Private tabs need a newer Android System WebView. Update it from the Play Store."); return null }
        buzz(Buzz.CONFIRM)
        val tab = newTab(private = true)
        introTabId = tab.id
        return tab
    }

    /** Once no private tab is left, everything they stored is deleted. */
    private fun afterTabsClosed() {
        if (tabs.any { it.isPrivate } || !privateDataPending) return
        privateDataPending = false
        val finished = privateProfileName
        privateProfileName = freshProfileName()
        privateSession.close()
        privateSession = freshSession()
        WebViewFactory.wipePrivateProfile(main, finished)
        shields.forgetPrivateQuietSites()
        showMessage("Private tabs closed. Clearing site data.")
    }
    internal var privateDataPending = false
    private fun freshProfileName() = WebViewFactory.PRIVATE_PROFILE + "-" + java.util.UUID.randomUUID()
    internal var privateProfileName = freshProfileName()
        private set
    private fun freshSession() = PrivateSession(app.http) { !settings.useTor }
    /** What the private tabs' downloads and links use instead of your sign-ins. */
    internal var privateSession = freshSession()
        private set

    /** For what's started from [tab]: null for a normal one. */
    fun sessionOf(tab: BrowserTab?): PrivateSession? = if (tab?.isPrivate == true) privateSession else null

    /** Screenshots, the recent-apps preview and other apps' windows: what's on screen decides (see SafetyGuard). */
    internal fun updateSecureWindow() = safety.apply(resumed)

    /** Whether an http:// address is tried over HTTPS first: the switch, except where it must be encrypted anyway. */
    fun upgrades(tab: BrowserTab, url: String): Boolean {
        val host = UrlUtils.host(url)
        return (settings.httpsUpgrade || safety.mustBeSecure(host)) && UrlUtils.canUpgrade(url) && !safety.mayBePlain(tab, host)
    }

    /** The switch in the site's sheet: give this site the extra protection, or not. */
    fun setProtectionForCurrentSite(on: Boolean) {
        val tab = current ?: return
        safety.sites.set(tab.pageHost, on)
        updateSecureWindow()
        val wv = tab.webView ?: return
        WebViewFactory.prepareSite(wv, tab, this, tab.url)
        WebViewFactory.applyPageScript(wv, tab, this)
        wv.reload()
    }

    /** A protected site's tab closed: its sign-in ends with it, unless another tab still has the site open. */
    private fun signOutOf(tab: BrowserTab) {
        if (tab.isPrivate || tab.showingHome || tab.error != null || !safety.isProtected(tab.pageHost)) return
        val site = UrlUtils.site(tab.pageHost)
        if ((tabs + windows).any { it !== tab && UrlUtils.site(it.pageHost) == site }) return
        WebViewFactory.endSession(tab.url)
    }

    /** A site you asked to be forgotten (the shield): with its last tab go its cookies and everything it stored. */
    private fun forgetClosed(tab: BrowserTab) {
        if (tab.isPrivate || tab.showingHome) return
        val site = UrlUtils.site(tab.pageHost)
        if (!settings.forgetsOnClose(site)) return
        val url = tab.url
        // Once the page is really gone: it could still write something.
        mainHandler.postDelayed({ if ((tabs + windows).none { UrlUtils.site(it.pageHost) == site }) WebViewFactory.forgetSite(url) }, 700)
    }

    /** The switch in the site's sheet: no scripts on this site. */
    fun setScriptsForCurrentSite(blocked: Boolean) {
        val tab = current ?: return
        settings.setScriptsBlocked(tab.pageHost, blocked)
        val wv = tab.webView ?: return
        WebViewFactory.prepareSite(wv, tab, this, tab.url)
        wv.reload()
    }

    /** The tab whose home page plays the opening animation once; set when the person opens a new tab. */
    var introTabId by mutableLongStateOf(-1L)

    /** The page a new tab opens over, small and so out of focus, while the new one grows in front of it. Null from the home page. */
    internal var introOver: app.cookies.browser.ui.PageStill? = null

    /** A new tab the person asked for (the + buttons and the menu): a firm tap, then the home page grows in. */
    fun openNewTab(group: TabGroup? = null): BrowserTab {
        buzz(Buzz.CONFIRM)
        introOver = if (settings.reduceMotion) null else pageLight.still()
        val tab = if (group != null) newTabInGroup(group) else newTab()
        introTabId = tab.id
        return tab
    }

    /** The app's haptic feedback (Customize → Haptic feedback); see ui/Haptics.kt. */
    val buzzer = Buzzer(
        enabled = { settings.haptics },
        deliver = { effect -> activity.window?.decorView?.performHapticFeedback(effect) },
    )

    fun buzz(kind: Buzz) = buzzer.buzz(kind)

    /** Sliding from the ⋮ button into its menu. */
    val menuDrag = MenuDrag(::buzz)
    /** The finger that holds one of the other buttons at the bottom, and where that button is on the screen. */
    val quickDrag = MenuDrag(::buzz)
    var quickAnchor by mutableStateOf(androidx.compose.ui.geometry.Rect.Zero)

    /** Whether there's text to paste. Asked without reading it, so the phone doesn't say Cookies did. */
    fun canPaste(): Boolean = runCatching {
        activity.getSystemService(ClipboardManager::class.java).primaryClipDescription?.let { it.hasMimeType("text/*") } == true
    }.getOrDefault(false)

    /** Opens the address you copied, or searches for the words. */
    fun pasteAndGo() {
        val clip = runCatching { activity.getSystemService(ClipboardManager::class.java).primaryClip }.getOrNull()
        val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(activity)?.toString()?.trim().orEmpty()
        if (text.isEmpty()) { showMessage("There\u2019s nothing to paste"); return }
        // A message with a link in it: the link.
        submit(if (text.any(Char::isWhitespace)) UrlUtils.firstUrlIn(text) ?: text.replace(Regex("\\s+"), " ").take(500) else text)
    }

    /** Back to the start of the page. */
    fun toTop() {
        val tab = current ?: return
        val wv = tab.webView ?: return
        tab.barHidden = false
        // The page's own way first, which glides; a page that scrolls a box inside itself is moved by its script.
        wv.evaluateJavascript(
            "(function(){var s={top:0,behavior:'smooth'};window.scrollTo(s);var e=document.elementFromPoint(innerWidth/2,innerHeight/2);" +
                "for(;e&&e!==document.body;e=e.parentElement)if(e.scrollTop>0&&e.scrollHeight>e.clientHeight+1)e.scrollTo(s);})()", null,
        )
    }
    /** The colours of the open page, for the glass around it (see PageLight). */
    val pageLight = PageLight()

    fun selectTab(tab: BrowserTab) {
        if (currentId != tab.id) {
            // A link from another app while a video fills the screen: the video stayed on top of the page it opened.
            if (fullscreenView != null) exitFullscreen(fromPage = false)
            videoSlide.end()
            closeFind()
            passwords.dismissOffer()
            current?.let {
                captureThumbnail(it)
                // Audible media can continue while you look at another tab.
                // So can an upload: paused, its page wouldn't send the next piece of the file.
                if (!it.staysAwake) it.webView?.onPause()
                windows.forEach { w -> if (tabUnder(w) == it.id) w.webView?.onPause() }
            }
        }
        currentId = tab.id
        tab.seen = true
        tab.lastUsed = SystemClock.uptimeMillis()
        if (resumed) autoReload.shownTab = tab.id
        editingAddress = false
        if (!tab.showingHome || tab.pendingUrl != null) ensureWebView(tab)
        tab.webView?.onResume()
        windows.forEach { w -> if (tabUnder(w) == tab.id) w.webView?.onResume() }
        updateSecureWindow()
        // Pages left in the background hold memory: past a handful, the longest-unused ones sleep
        // (their history is kept) and wake when you return to them, as Chrome does.
        main.post { enforceLiveLimit() }
    }

    // ------------------------------------------------------------ memory

    /** Whether the activity is in front: a page that lost its process is only reloaded then. */
    internal var resumed by mutableStateOf(false)
        private set

    /**
     * A tab playing audio or video keeps its page, even in the background; so does one with a window over it, and
     * the one that opened the tab you're on (a sign-in reports back to the page that opened it, which must still be there).
     */
    private fun isBusy(t: BrowserTab) = app.uploads.holds(t.id) || app.pageDownloads.holds(t.id) || t.onScreen?.playing == true || t.onScreenInFrame?.playing == true ||
        current?.takeIf { it.openedAsWindow }?.openerId == t.id || windows.any { tabUnder(it) == t.id }

    /**
     * The pages out of sight that may go to sleep, the longest unused first. Last come those that opened a tab which is still
     * awake: it may have something to tell them. Once they never slept at all, and as many sites open every link in a
     * new tab, each page you came by stayed awake, until the phone had no memory left and Android closed Cookies.
     */
    private fun canSleep(): List<BrowserTab> {
        val openers = tabs.mapNotNullTo(HashSet()) { t -> t.openerId?.takeIf { t.openedAsWindow && t.webView != null } }
        return tabs.filter { it.webView != null && it.id != currentId && !isBusy(it) }.sortedWith(compareBy({ it.id in openers }, { it.lastUsed }))
    }

    /** How many pages may stay awake out of sight now. Asked each time: since Android 14 an app in front isn't told that memory runs short. */
    private fun roomForPages(): Int {
        val m = activity.getSystemService(android.app.ActivityManager::class.java)
        val now = android.app.ActivityManager.MemoryInfo()
        if (m == null || runCatching { m.getMemoryInfo(now) }.isFailure) return MAX_BACKGROUND_PAGES
        return pagesFor(now.availMem, now.threshold, now.totalMem, now.lowMemory, m.isLowRamDevice)
    }

    /** Before a page is opened out of sight: room is made by one you've looked at already, never by one you haven't. */
    private fun roomForOneMore(): Boolean {
        val room = roomForPages()
        val out = canSleep()
        if (out.size < room) return true
        val seen = out.filter { it.seen }
        if (out.size - seen.size >= room) return false
        seen.take(out.size - room + 1).forEach { discard(it) }
        return true
    }

    internal fun enforceLiveLimit() {
        val out = canSleep()
        if (out.isNotEmpty()) out.take((out.size - roomForPages()).coerceAtLeast(0)).forEach { discard(it) }
        // A window over a tab you left long ago keeps two pages awake, its own and the one below.
        windows.filter { tabUnder(it) != currentId && tabUnder(it) != null }.dropLast(MAX_WINDOWS_AWAY).forEach { dropWindow(it) }
        tabs.filter { it.thumbnail != null && it.id != currentId }.sortedByDescending { it.lastUsed }.drop(MAX_PICTURES).forEach { it.thumbnail = null }
        CrashLog.note(activity, tabs.size, (tabs + windows).count { it.webView != null })
    }

    /**
     * Lets go of a background tab's WebView to free memory, keeping its address and back/forward
     * history; [ensureWebView] brings it back when the tab is shown again.
     */
    private fun discard(tab: BrowserTab) {
        val wv = tab.webView ?: return
        if (tab.id == currentId) return
        val url = runCatching { wv.url }.getOrNull()?.takeIf { it.startsWith("http") } ?: tab.url
        val state = android.os.Bundle()
        val saved = runCatching { wv.saveState(state) != null }.getOrDefault(false)
        destroyWebView(tab)
        tab.loading = false
        tab.savedState = if (saved && !state.isEmpty) state else null
        tab.pendingUrl = if (tab.showingHome || tab.error != null) null else url.takeIf { it.isNotBlank() }
    }

    /** The system is short of memory: background pages go to sleep first. */
    @Suppress("DEPRECATION")
    fun trimMemory(level: Int) {
        val runningLow = level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL
        val severe = runningLow || level >= android.content.ComponentCallbacks2.TRIM_MEMORY_MODERATE
        if (!severe && level < android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) return
        // Gone to the background: the two most recent background pages stay; when memory is really
        // short, every background page sleeps (the tab you were on always stays).
        val keep = if (severe) 0 else 2
        canSleep().dropLast(keep).forEach { discard(it) }
        releaseSpare()
        if (severe) tabs.forEach { if (it.id != currentId) it.thumbnail = null }
    }

    // ------------------------------------------------------ search suggestions

    private val suggestClient by lazy {
        app.http.newBuilder().callTimeout(3, java.util.concurrent.TimeUnit.SECONDS).build()
    }

    /** Whether the search engine is asked as you type: not when off, in private tabs or on Tor. */
    val suggestionsOn: Boolean
        get() = settings.searchSuggestions && !settings.useTor && current?.isPrivate != true && settings.searchEngine.suggest != null

    /** Answers from the last few minutes of typing: deleting a letter brings the list back at once. */
    @Volatile private var suggestionsGeneration = 0L
    private val suggested = java.util.Collections.synchronizedMap(object : LinkedHashMap<String, List<String>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, List<String>>) = size > 120
    })

    /** What [fetchSuggestions] would answer, when it's known already. */
    fun knownSuggestions(query: String): List<String>? =
        if (!suggestionsOn || !SearchSuggest.worthAsking(query)) emptyList() else settings.searchEngine.suggestUrl(query)?.let { suggested[it] }

    /** The search engine's suggestions for [query]; empty when off, private or on Tor, null when it didn't answer. */
    suspend fun fetchSuggestions(query: String): List<String>? {
        if (!suggestionsOn || !SearchSuggest.worthAsking(query)) return emptyList()
        val generation = suggestionsGeneration
        val url = settings.searchEngine.suggestUrl(query) ?: return emptyList()
        suggested[url]?.let { return it }
        val ua = WebViewFactory.userAgent(activity, false)
        return withContext(Dispatchers.IO) {
            runCatching {
                val req = okhttp3.Request.Builder().url(url).header("User-Agent", ua).header("Accept", "application/json, */*").build()
                suggestClient.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) null
                    else SearchSuggest.parse(r.peekBody(64 * 1024).string(), limit = 10).also { answer ->
                        synchronized(suggested) { if (suggestionsGeneration == generation) suggested[url] = answer }
                    }
                }
            }.getOrNull()
        }
    }

    // ------------------------------------------------------------------ speed

    private val warmed = java.util.Collections.synchronizedSet(LinkedHashSet<String>())
    private var spare: WebView? = null

    /**
     * Looks up a site's address ahead of time. Android keeps the answer, so WebView skips that step
     * when the page loads. Never with Tor on: the lookup would go outside Tor.
     */
    fun warmAddress(url: String) {
        if (!predictionAllowed()) return
        val host = UrlUtils.host(url)
        if (!Preconnector.canWarm(host) || !warmed.add(host)) return
        synchronized(warmed) { if (warmed.size > 64) warmed.remove(warmed.first()) }
        app.appScope.launch(Dispatchers.IO) {
            if (predictionAllowed()) runCatching { java.net.InetAddress.getAllByName(host) }
        }
    }

    /**
     * Called once the app has drawn its first frame and is idle: starts the web engine and its page
     * process in the background, so the first page you open doesn't wait for them.
     */
    fun warmUp() {
        warmAddress(settings.searchEngine.searchUrl("a"))
        WebViewFactory.loadAhead(activity, fully = true) { if (!activity.isDestroyed) engineLoaded() }
    }

    private fun engineLoaded() {
        WebViewFactory.engineStarted = true
        profileFor(false) // its QUIC hints, before the first page

        // A private tab left over from a crash or a closed app: its data goes before anything else.
        if (privateTabsSupported) WebViewFactory.clearOldProfiles(privateProfileName)
        if (spare != null || tabs.any { it.webView != null }) return
        spare = runCatching {
            WebView(activity).apply {
                // Every WebView must say it handled its page process going away, or Android ends the
                // whole app. The warm-up view had no client for that, so when the system reclaimed the
                // page process (common in the background), Cookies crashed.
                webViewClient = object : android.webkit.WebViewClient() {
                    override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                        if (spare === view) spare = null
                        (view.parent as? ViewGroup)?.removeView(view)
                        main.post { runCatching { view.destroy() } }
                        return true
                    }
                }
                loadUrl("about:blank")
            }
        }.getOrNull()
    }

    /** The warm-up view is only there to start the engine; drop it once a real page exists. */
    internal fun releaseSpare() {
        val s = spare ?: return
        spare = null
        main.postDelayed({ runCatching { s.destroy() } }, 1500)
    }

    fun ensureWebView(tab: BrowserTab): WebView? {
        tab.webView?.let { WebViewFactory.applyPageScript(it, tab, this); return it }
        val pending = tab.pendingUrl
        val state = tab.savedState
        tab.pendingUrl = null
        tab.savedState = null
        if (state != null && restore(tab, state, pending)) return tab.webView
        if (pending != null) load(tab, pending)
        return tab.webView
    }

    /** Brings back a tab that was put to sleep, with its back/forward history. False if that can't be done. */
    private fun restore(tab: BrowserTab, state: android.os.Bundle, url: String?): Boolean {
        val host = url?.let { UrlUtils.host(it) }.orEmpty()
        // Tor not ready, or an onion page with Tor off: load() shows the right waiting page instead.
        if (settings.useTor && tor.state != TorState.ON) return false
        if (!settings.useTor && UrlUtils.isOnion(host)) return false
        val wv = WebViewFactory.create(activity, tab, this) ?: return false
        tab.webView = wv
        releaseSpare()
        tab.showingHome = false
        tab.error = null
        if (url != null) {
            tab.url = url
            tab.pageHost = host
            tab.shieldsActive = shields.isOn(host)
            WebViewFactory.prepareSite(wv, tab, this, url)
        }
        val ok = runCatching { wv.restoreState(state) != null }.getOrDefault(false)
        if (!ok) { destroyWebView(tab); return false }
        return true
    }

    /** [byPage]: the page that's open sends the tab there, not you. Until the next page opens, everything still says where you are. */
    fun load(tab: BrowserTab, rawUrl: String, auto: Boolean = false, byPage: Boolean = false) {
        var url = rawUrl
        // A new address (not Cookies trying a failed page again): nothing to retry any more.
        if (!auto) autoReload.forget(tab.id)
        upgradeAnswered(tab)
        val host = UrlUtils.host(url)
        if (!settings.useTor && UrlUtils.isOnion(host)) {
            showWaiting(
                tab, url, PageError(
                    "This is an onion site",
                    "Onion sites only open through Tor. Turn on Tor and Cookies will connect, then open this page. " +
                        "While Tor is on, every tab and download goes through Tor.",
                    url, waitingForTor = true, actionLabel = "Turn on Tor",
                ),
            )
            return
        }
        if (settings.useTor && tor.state != TorState.ON) {
            showWaiting(
                tab, url, PageError(
                    "Connecting to Tor\u2026",
                    "This page opens as soon as Tor is connected. The first connection can take a minute.",
                    url, canRetry = tor.state == TorState.FAILED, waitingForTor = true,
                ),
            )
            return
        }
        tab.upgradedFrom = null
        // A link from another app or the address bar can carry trackers' codes too.
        if (!auto && shields.isOn(host) && !safety.isProtected(host)) url = shields.links.instead(url, "")
        if (safety.stops(tab, url)) return
        if (upgrades(tab, url)) {
            tab.upgradedFrom = url
            url = UrlUtils.upgrade(url)
            shields.onUpgrade()
        }
        // The page that was open before you went to the home page doesn't come up again on the way to the next one.
        val fromHome = tab.showingHome
        if (fromHome) tab.painted = false
        tab.showingHome = false
        // Trying a failed page again by itself, the error page stays up (saying so) until it loads:
        // clearing it showed WebView's own grey error page in between.
        tab.retrying = auto && tab.error != null
        tab.failedSinceLoad = false
        if (!tab.retrying) tab.error = null
        tab.savedState = null
        val stays = byPage && !fromHome && tab.webView != null && tab.openUrl.isNotEmpty()
        tab.goingByYou = !stays
        if (stays) { tab.url = tab.openUrl; tab.pageHost = UrlUtils.host(tab.openUrl) } else { tab.url = url; tab.pageHost = UrlUtils.host(url) }
        tab.shieldsActive = shields.isOn(tab.pageHost)
        val wv = tab.webView ?: WebViewFactory.create(activity, tab, this)?.also { tab.webView = it; releaseSpare() }
        if (wv == null) {
            tab.retrying = false
            tab.upgradedFrom = null
            showWaiting(tab, url, PageError(
                "Private tab unavailable",
                "Android System WebView couldn’t separate this tab from normal browsing. No page was opened. Update WebView and try again.",
                url,
            ))
            return
        }
        WebViewFactory.applyPageScript(wv, tab, this)
        val headers = RequestFields.forPage(settings.globalPrivacyControl && shields.isOn(UrlUtils.host(url)))
        WebViewFactory.prepareSite(wv, tab, this, url)
        tab.goingTo = url
        wv.loadUrl(url, headers)
        tab.settingOff = true
        if (tab.upgradedFrom != null) watchUpgrade(tab, url)
    }

    /** The address [tab] was going to never became a page (the answer was a file, or nothing at all): it's on the page before, still. */
    internal fun stayedOn(tab: BrowserTab) {
        tab.goingTo = null
        tab.settingOff = false
        if (tab.openUrl.isEmpty() || tab.openUrl == tab.url || tab.showingHome || tab.error != null) return
        tab.url = tab.openUrl
        tab.pageHost = UrlUtils.host(tab.openUrl)
        tab.shieldsActive = shields.isOn(tab.pageHost)
        updateSecureWindow()
    }

    private fun showWaiting(tab: BrowserTab, url: String, error: PageError) {
        tab.showingHome = false
        tab.settingOff = false
        tab.url = url
        tab.pageHost = UrlUtils.host(url)
        tab.loading = false
        tab.error = error
    }

    /** Turns Tor on or off for the whole browser. */
    fun setTor(on: Boolean) {
        tor.setEnabled(on)
        onSettingsChanged()
        if (on && tor.state == TorState.STARTING) showMessage("Connecting to Tor\u2026")
    }

    private fun onTorChanged(state: TorState) {
        onSettingsChanged()
        when (state) {
            TorState.ON -> {
                showMessage("Connected to Tor. Onion sites will open.")
                (tabs + windows).filter { it.error?.waitingForTor == true }.forEach { t -> t.error?.let { load(t, it.url) } }
            }
            TorState.FAILED -> showMessage(tor.problem ?: "Tor couldn't connect", "Retry") { tor.retry() }
            TorState.OFF -> {
                showMessage("Tor is off. Pages now connect directly.")
                (tabs + windows).filter { it.error?.waitingForTor == true && !UrlUtils.isOnion(it.pageHost) }.forEach { t -> t.error?.let { load(t, it.url) } }
            }
            TorState.STARTING -> {}
        }
    }

    /**
     * Opens [url], which a page in [tab] is going to, without the codes that say who tapped the link, and straight at
     * its goal when it leads through a tracker (see LinkGuard). False when there's nothing to change.
     */
    fun opensCleaned(tab: BrowserTab, url: String): Boolean {
        val host = UrlUtils.host(url)
        if (!shields.isOn(host) || tab.pageHost.isNotEmpty() && !shields.isOn(tab.pageHost) || safety.isProtected(host)) return false
        val to = shields.links.instead(url, tab.pageHost)
        if (to == url) return false
        // The site put it back in: it won't open without.
        val last = tab.cleanedLink
        if (last != null && UrlUtils.host(last.first) == host && SystemClock.uptimeMillis() - last.second < 5_000) return false
        tab.cleanedLink = url to SystemClock.uptimeMillis()
        load(tab, to, byPage = true)
        return true
    }

    /** What the person typed in the address bar. */
    fun submit(text: String) = openTyped(text, UrlUtils.fromInput(text, settings.searchEngine), isSearch = false)

    /** Searches with [engine] this one time; the engine you chose stays as it is. */
    fun searchOnce(text: String, engine: SearchEngine) {
        val words = UrlUtils.wordsIn(text) ?: return
        openTyped(words, engine.searchUrl(words), isSearch = true)
    }

    private fun openTyped(text: String, url: String, isSearch: Boolean) {
        if (url.isEmpty()) return
        editingAddress = false
        closeFind()
        closeAllScreens()
        val tab = current ?: newTab()
        accounts.onTyped(tab)
        load(tab, url)
        // "example.com" typed without http(s): tried over HTTPS first, and if the site has no working
        // HTTPS, over plain http (as Chrome does), instead of ending on an error page.
        val typed = text.trim()
        if (!isSearch && tab.error == null && tab.webView != null && url.startsWith("https://") && !typed.contains("://") && UrlUtils.canUpgrade("http://$typed")) {
            tab.upgradedFrom = "http://$typed"
            watchUpgrade(tab, url)
        }
    }

    /** [byPage]: the page closed itself (a sign-in window that's done), not you. */
    fun closeTab(tab: BrowserTab, undoable: Boolean = false, byPage: Boolean = false) {
        // A window you close half way isn't a sign-in that worked.
        leave(tab, done = byPage || tab !in windows)
        if (tab.popupCheck != null) { tab.popupCheck = null; dropPopupView(tab); return }
        if (tab in windows) { dropWindow(tab); return }
        windows.filter { tabUnder(it) == tab.id }.forEach { dropWindow(it) }
        val idx = tabs.indexOf(tab)
        if (idx < 0) return
        val wasCurrent = tab.id == currentId
        // A private tab can't be brought back: that would be a record of it.
        val closed = if (undoable && !tab.showingHome && !tab.isPrivate) Closed(tab, idx) else null
        val reopenGroup = group(tab.groupId)
        if (!byPage) noteClosed(listOf(tab))
        signOutOf(tab)
        tabs.removeAt(idx)
        destroyWebView(tab)
        forgetClosed(tab)
        dropEmptyGroups()
        // Closing the last tab really closes it. In the tab switcher, it stays empty until you open a
        // tab or leave it (then a fresh home tab opens); anywhere else a fresh home tab opens at once.
        if (tabs.isEmpty()) { if (sheet == Sheet.Tabs) currentId = -1L else newTab() }
        else if (wasCurrent) {
            val opener = tab.openerId?.let { id -> tabs.firstOrNull { it.id == id } }
            // Closing a tab of a group stays in the group while it has others: the next one, or the
            // one before (a tab opened from another of the group's tabs goes back to that one).
            val inGroup = reopenGroup?.let { g ->
                opener?.takeIf { it.groupId == g.id } ?: tabs.drop(idx).firstOrNull { it.groupId == g.id }
                    ?: tabs.take(idx).lastOrNull { it.groupId == g.id }
            }
            selectTab(inGroup ?: opener ?: tabs[minOf(idx, tabs.lastIndex)])
        }
        updateSecureWindow()
        if (closed != null) showMessage("Tab closed", "Undo") {
            // Back where it was, in its group (which comes back too if this was its last tab).
            if (reopenGroup != null && groups.none { it.id == reopenGroup.id }) groups.add(reopenGroup)
            val t = reopen(closed)
            closedPages.removeAll { it.url == closed.url }
            // The tab you're on stays in front when the closed one was behind it.
            if (wasCurrent || current == null) selectTab(t)
        }
        else afterTabsClosed()
    }

    /** A tab you closed: its address and title, to open it again. Kept until Cookies closes, never for a private tab. */
    data class ClosedPage(val url: String, val title: String, val at: Long)
    val closedPages = mutableStateListOf<ClosedPage>()

    private fun noteClosed(members: List<BrowserTab>) {
        for (t in members) {
            if (t.isPrivate || t.showingHome || !t.url.startsWith("http") || t.error?.warning != null || safety.isProtected(t.pageHost) || settings.forgetsOnClose(UrlUtils.site(t.pageHost))) continue
            closedPages.removeAll { it.url == t.url }
            closedPages.add(0, ClosedPage(t.url, t.title.ifBlank { UrlUtils.displayHost(t.url) }, System.currentTimeMillis()))
        }
        while (closedPages.size > 30) closedPages.removeAt(closedPages.lastIndex)
    }

    fun reopenClosed(page: ClosedPage) {
        closedPages.remove(page)
        sheet = null
        closeAllScreens()
        openInNewTab(page.url, select = true)
    }

    /** To the tab beside the one you're on: a finger that slides along the address bar. False at either end. */
    fun toNeighbour(forward: Boolean): Boolean {
        val i = tabs.indexOfFirst { it.id == currentId }
        val to = tabs.getOrNull(if (forward) i + 1 else i - 1)
        if (i < 0 || to == null) return false
        selectTab(to)
        return true
    }

    /** What [tab] was in the middle of ends with it, however it's closed. */
    private fun leave(tab: BrowserTab, done: Boolean) {
        autoReload.forget(tab.id)
        upgradeAnswered(tab)
        app.pageDownloads.pageGone(tab.id)
        tab.pageReply = null
        accounts.onTabClosed(tab, done) // before the passwords: it reads what was typed in the tab
        passwords.onTabClosed(tab, done, wasWindow = tab in windows)
    }

    /**
     * Closes several tabs at once, with the windows over them. One by one, each next one was selected, and started
     * loading, just before it was closed too. What follows (which tab is next) is up to the caller.
     */
    private fun closeTogether(members: List<BrowserTab>) {
        noteClosed(members)
        members.forEach { leave(it, done = false) }
        windows.filter { w -> members.any { it.id == tabUnder(w) } }.forEach { dropWindow(it) }
        tabs.removeAll(members.toSet())
        members.forEach { signOutOf(it); destroyWebView(it); forgetClosed(it) }
    }

    /** A closed tab as it was, for Undo: its title and picture, and the pages Back leads to. */
    private inner class Closed(tab: BrowserTab, val at: Int) {
        val url = if (tab.showingHome) "" else tab.url
        val title = tab.title
        val group = tab.groupId
        val desktop = tab.desktopMode
        val picture = tab.thumbnail
        /** Nothing of a site you're signed out of, or that's forgotten, when its tab closes. */
        private val keeps = !tab.showingHome && tab.error == null && !safety.isProtected(tab.pageHost) && !settings.forgetsOnClose(UrlUtils.site(tab.pageHost))
        val pages: android.os.Bundle? = if (!keeps) null else tab.savedState ?: tab.webView?.let { wv ->
            android.os.Bundle().takeIf { b -> runCatching { wv.saveState(b) != null }.getOrDefault(false) && !b.isEmpty }
        }
    }

    /** Puts a closed tab back where it was. It sleeps until you go to it: ten tabs brought back don't all load at once. */
    private fun reopen(c: Closed): BrowserTab {
        val t = BrowserTab(nextTabId++, c.url, c.title).apply {
            desktopMode = c.desktop; thumbnail = c.picture; savedState = c.pages; lastUsed = SystemClock.uptimeMillis()
            groupId = c.group?.takeIf { id -> groups.any { it.id == id } }
        }
        tabs.add(c.at.coerceAtMost(tabs.size), t)
        return t
    }

    fun closeAllTabs() {
        closeFind()
        closeTogether(tabs.toList())
        windows.toList().forEach { dropWindow(it) }
        groups.clear()
        newTab()
        sheet = null
        afterTabsClosed()
    }

    private fun destroyWebView(tab: BrowserTab) {
        mediaGone(tab)
        tab.webView?.let { wv ->
            (wv.parent as? ViewGroup)?.removeView(wv)
            runCatching { wv.setFindListener(null); wv.stopLoading(); wv.onPause() }
            // Destroyed a moment later, once the screen has let go of it: destroying a page that is
            // still on screen or still starting up could freeze the app.
            main.post { runCatching { wv.destroy() } }
        }
        tab.webView = null
        tab.openUrl = ""
        tab.goingTo = null
        tab.scriptHandler = null
        tab.scriptVersion = -1
        // They belonged to that view: the next one gets its sites' scripts anew.
        tab.siteScripts.clear()
        tab.frameScripts.clear()
        tab.framesReady.clear()
    }

    fun showHome(target: BrowserTab? = current) {
        val tab = target ?: return
        tab.webView?.stopLoading()
        // The page behind the home page stops playing.
        if (app.media.now?.tabId == tab.id) { app.media.pause(); mediaGone(tab) }
        tab.showingHome = true
        tab.error = null
        tab.loading = false
        tab.settingOff = false
    }

    // ------------------------------------------------------------ navigation

    /** Returns false when the app itself should go to the background. */
    fun handleBack(): Boolean {
        if (safety.locked) return false
        if (fullscreenView != null) { exitFullscreen(fromPage = false); return true }
        if (videoSlide.alone) { videoSlide.up(); return true }
        if (tools.picking != null) { tools.stopPicking(); return true }
        if (findOpen) { closeFind(); return true }
        if (editingAddress) { editingAddress = false; return true }
        if (sheet != null) { sheet = null; return true }
        // A warning isn't a page: Back leaves it for the page it came from.
        if (window?.error?.warning != null) { safety.leave(window!!); return true }
        window?.let { w ->
            // Back in a sign-in goes to its last step (another email address), then closes it.
            val v = w.webView
            // (The blank page a window starts as isn't a step.)
            val step = v?.takeIf { it.canGoBack() }?.let { x -> runCatching { x.copyBackForwardList().let { l -> l.getItemAtIndex(l.currentIndex - 1)?.url } }.getOrNull() }
            if (v != null && step != null && step != "about:blank") { w.error = null; v.goBack() } else closeTab(w)
            return true
        }
        if (screens.isNotEmpty()) { closeScreen(); return true }
        val tab = current ?: return false
        if (tab.error?.warning != null && !tab.showingHome) { safety.leave(tab); return true }
        val wv = tab.webView
        if (!tab.showingHome && wv != null && wv.canGoBack()) {
            tab.error = null
            rememberWhereFor(tab, wv, -1)
            wv.goBack()
            return true
        }
        if (tab.returnToGrabber != null) { backToGrabber(tab); return true }
        if (!tab.showingHome) {
            return when {
                tab.openerId != null -> { closeTab(tab); true }
                tab.openedByApp -> { closeTab(tab); false }
                else -> { showHome(tab); true }
            }
        }
        return false
    }

    fun goForward() {
        val tab = current ?: return
        tab.webView?.let { if (it.canGoForward()) { rememberWhereFor(tab, it, 1); it.goForward() } }
    }

    /** Before Back ([step] -1) or Forward (1): the page it opens gets your place on it back, if it's rebuilt. */
    private fun rememberWhereFor(tab: BrowserTab, wv: WebView, step: Int) {
        val list = runCatching { wv.copyBackForwardList() }.getOrNull() ?: return
        tab.scrollMemory.goingTo(list.getItemAtIndex(list.currentIndex + step)?.url)
    }

    /**
     * A page's top frame said hello: at its start, or [kept] when Back brought it back as it was.
     * After Back or Forward rebuilt a page, it's told where you were (see ScrollMemory).
     */
    fun onPageHello(tab: BrowserTab, url: String, kept: Boolean, reply: androidx.webkit.JavaScriptReplyProxy) {
        tab.pageReply = reply
        tab.scrollMemory.onHello(url, kept)?.let { y -> runCatching { reply.postMessage("scrollto:$y") } }
    }

    fun reloadOrStop() {
        val tab = current ?: return
        val wv = tab.webView ?: return
        if (tab.loading) wv.stopLoading()
        else retry(tab)
    }

    fun retry(tab: BrowserTab) {
        val err = tab.error
        if (err?.waitingForTor == true) {
            when {
                !settings.useTor -> setTor(true)
                tor.state == TorState.FAILED -> tor.retry()
            }
            return
        }
        tab.error = null
        autoReload.forget(tab.id)
        if (tab.webView == null || err != null) load(tab, err?.url ?: tab.url) else tab.webView?.reload()
    }

    fun toggleDesktop() {
        val tab = current ?: return
        tab.desktopMode = !tab.desktopMode
        tab.webView?.let {
            WebViewFactory.applyDesktop(activity, it, tab)
            // A fresh load, not a reload: a reload can reuse the phone page from the cache, and
            // a mobile address (m.example.com) would keep sending the phone layout.
            val url = it.url ?: tab.url
            it.clearCache(false)
            it.stopLoading()
            val target = if (tab.desktopMode) UrlUtils.desktopUrl(url) else url
            WebViewFactory.prepareSite(it, tab, this, target)
            it.loadUrl(target)
        }
    }

    fun share(url: String = current?.url ?: "") {
        if (url.isBlank()) return
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
        runCatching { activity.startActivity(Intent.createChooser(send, null)) }
            .onFailure { showMessage("No app could open the share sheet") }
    }

    fun copy(text: String) {
        val cm = activity.getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("Link", text))
        buzz(Buzz.CONFIRM)
        if (Build.VERSION.SDK_INT < 33) showMessage("Copied")
    }

    /** Copies a password: marked sensitive, so Android doesn't show it in its clipboard preview. */
    fun copySecret(text: String, label: String = "Password") {
        val cm = activity.getSystemService(ClipboardManager::class.java)
        val clip = ClipData.newPlainText(label, text)
        clip.description.extras = android.os.PersistableBundle().apply {
            putBoolean(if (Build.VERSION.SDK_INT >= 33) android.content.ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE", true)
        }
        cm.setPrimaryClip(clip)
        secretCopiedAt = SystemClock.elapsedRealtime()
        main.removeCallbacks(forgetSecret)
        main.postDelayed(forgetSecret, SECRET_COPY_MS)
        buzz(Buzz.CONFIRM)
        showMessage("$label copied")
    }

    private var secretCopiedAt = 0L
    private val forgetSecret = Runnable { forgetCopiedSecret() }

    /**
     * Takes a copied password off the clipboard after a minute, where any app you open could paste it.
     * Android only tells the app in front what's on the clipboard: if you're elsewhere by then, it goes
     * when you're back, and never something else you've copied since.
     */
    internal fun forgetCopiedSecret() {
        if (secretCopiedAt == 0L || SystemClock.elapsedRealtime() - secretCopiedAt < SECRET_COPY_MS || !activity.hasWindowFocus()) return
        secretCopiedAt = 0L
        runCatching {
            val cm = activity.getSystemService(ClipboardManager::class.java)
            val d = cm.primaryClipDescription ?: return
            val key = if (Build.VERSION.SDK_INT >= 33) android.content.ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE"
            if (d.extras?.getBoolean(key) == true) cm.clearPrimaryClip()
        }
    }

    // ---------------------------------------------------------------- shields

    fun setShieldsForCurrentSite(on: Boolean) {
        val tab = current ?: return
        settings.setShields(tab.pageHost, on)
        tab.shieldsActive = shields.isOn(tab.pageHost)
        shields.invalidate()
        refreshWebViews()
        tab.webView?.let { WebViewFactory.prepareSite(it, tab, this, tab.url); it.reload() }
    }

    /**
     * The page asked to turn off the ad blocker: a wall over it, already closed by the page script
     * ([times] so far), or [wholePage]: nothing else on it. From now on the site's checks find nothing.
     * When that needs a fresh start (it's the whole page, or the wall keeps coming back) the page opens
     * again, once per visit; if it still refuses, you're offered to allow its ads.
     */
    fun onAdWall(tab: BrowserTab, wholePage: Boolean, times: Int) {
        val wv = tab.webView ?: return
        if (!settings.passAdWalls || !shields.isOn(tab.pageHost)) return
        val site = UrlUtils.site(tab.pageHost)
        val known = shields.isQuiet(tab.pageHost)
        if (!known) shields.setQuiet(tab.pageHost, true, remember = !tab.isPrivate)
        when {
            (wholePage || times >= 3) && tab.wallReloadedFor != site -> {
                tab.wallReloadedFor = site
                // Sites that send you to a page of their own ("/adblock-detected"): back to the one you opened.
                val before = if (!wholePage || !Regex("ad-?_?block", RegexOption.IGNORE_CASE).containsMatchIn(tab.url)) null
                else runCatching { wv.copyBackForwardList().let { it.getItemAtIndex(it.currentIndex - 1)?.url } }.getOrNull()
                    ?.takeIf { UrlUtils.sameSite(UrlUtils.host(it), tab.pageHost) }
                if (before != null) load(tab, before, auto = true)
                else { WebViewFactory.prepareSite(wv, tab, this, tab.url); wv.reload() }
                if (tab.id == currentId) showMessage("This site checks for ad blockers. Opening it again with yours out of sight")
            }
            wholePage -> if (tab.id == currentId) showMessage("This site won't open while its ads are blocked", "Allow ads here") { if (tab.id == currentId) setShieldsForCurrentSite(false) }
            times == 1 && !known && tab.id == currentId -> showMessage("Closed a request to turn off your ad blocker")
        }
    }

    /**
     * Reddit answered "You've been blocked by network security". What its check stored about a
     * signed-out visit keeps the answer the same, so that goes and the page opens once more, by
     * itself; if Reddit still refuses, a search gets another way to the same posts.
     */
    fun onRedditRefused(tab: BrowserTab) {
        val wv = tab.webView ?: return
        val url = UrlUtils.withoutRedditCheck(tab.url)
        val now = SystemClock.elapsedRealtime()
        val signedIn = WebViewFactory.cookiesOf(wv, tab)?.getCookie(url).orEmpty().split(';').any { it.trim().startsWith("reddit_session=") }
        if (!signedIn && (tab.redditTriedAt == 0L || now - tab.redditTriedAt > 10 * 60_000)) {
            tab.redditTriedAt = now
            WebViewFactory.forgetCookies(wv, tab, url)
            load(tab, url)
            return
        }
        val webView = Regex("Chrome/(\\d+)").find(WebViewFactory.userAgent(activity, false))?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val why = when {
            settings.useTor -> "Reddit turns away most visits through Tor."
            webView in 1 until OLD_WEBVIEW -> "Reddit often refuses old browsers, and this phone's Android System WebView (version $webView) is one. Update it from the Play Store."
            signedIn -> "Reddit often does this to VPNs and shared connections. Try Wi-Fi instead of mobile data, or the other way round."
            else -> "Reddit often does this to VPNs, shared connections and visitors who aren't signed in."
        }
        val query = UrlUtils.redditQuery(url)
        if (query == null) {
            if (tab.id == currentId) showMessage("Reddit blocked this visit. $why")
            return
        }
        val engine = settings.searchEngine.takeIf { !it.deep } ?: SearchEngine.DUCKDUCKGO
        tab.error = PageError(
            "Reddit blocked this search", "$why You can search the same posts with ${engine.label}.", url,
            instead = "Search with ${engine.label}" to engine.searchUrl("$query site:reddit.com"),
        )
    }

    /** The other way an error page offers. */
    fun openInstead(tab: BrowserTab) {
        tab.error?.instead?.let { load(tab, it.second) }
    }

    /** The switch in Shields: keep blocking out of [tab]'s site's sight, or not. */
    fun setQuietForCurrentSite(on: Boolean) {
        val tab = current ?: return
        val wv = tab.webView ?: return
        shields.setQuiet(tab.pageHost, on, remember = !tab.isPrivate)
        WebViewFactory.prepareSite(wv, tab, this, tab.url)
        wv.reload()
    }

    /** Call after any Shields or look setting changes. */
    fun onSettingsChanged() {
        shields.invalidate()
        refreshWebViews()
    }

    /** Websites may ask for passkeys, or not. A page finds that out as it opens, so the one in front is opened again. */
    fun setPasskeys(on: Boolean) {
        settings.passkeys = on
        (tabs + windows).forEach { t -> t.webView?.let { WebViewFactory.allowPasskeys(it.settings, on) } }
        current?.takeIf { !it.showingHome && it.error == null }?.webView?.reload()
    }

    /** Web pages show dark when the app is dark or "Darken websites" is on, whatever the app theme. */
    fun webDark(): Boolean = settings.darkenWebsites || when (settings.themeMode) {
        ThemeMode.DARK, ThemeMode.NIGHT -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> (activity.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
    }

    /** A WebView's light or dark theme is fixed when it's made, so tabs made for the other one are rebuilt. */
    private fun rebuildForTheme() {
        val dark = webDark()
        for (t in tabs.toList()) {
            val wv = t.webView ?: continue
            if (t.webDark == dark) continue
            val url = wv.url?.takeIf { it.isNotBlank() && !t.showingHome && t.error == null }
            // The back/forward history comes along to the rebuilt page.
            val state = android.os.Bundle()
            val saved = url != null && runCatching { wv.saveState(state) != null }.getOrDefault(false)
            destroyWebView(t)
            if (url != null) {
                t.pendingUrl = url
                t.savedState = if (saved && !state.isEmpty) state else null
                if (t === current) ensureWebView(t)
            }
        }
    }

    /**
     * Third-party cookies are blocked, as in Brave, except where they're needed: on sites with Shields
     * down, and on sites you've signed in to with another site's account. "Sign in with Google /
     * Microsoft / Apple…" and Firebase sign-ins keep their session in the provider's frame on the
     * site, which can't work without them. Firefox makes the same exception, for 30 days.
     */
    fun thirdPartyCookies(host: String): Boolean =
        !settings.blockThirdPartyCookies || !shields.isOn(host) || settings.signedInWithProvider(host)

    fun applyCookiePolicy(tab: BrowserTab) {
        val wv = tab.webView ?: return
        val want = thirdPartyCookies(tab.pageHost)
        val last = tab.thirdPartyCookiesFor
        if (last != null && last.first === wv && last.second == want) return // unchanged: the pages kept for Back stay
        runCatching { CookieManager.getInstance().setAcceptThirdPartyCookies(wv, want) }
        tab.thirdPartyCookiesFor = wv to want
    }

    /** A sign-in page from another site was opened, as a pop-up or in the tab: remember the site that asked. */
    private fun noteSignIn(tab: BrowserTab, cameFrom: String) {
        val url = tab.url
        if (tab.isPrivate || !UrlUtils.isSignInUrl(url)) return
        val host = UrlUtils.host(url)
        val site = if (tab.openedAsWindow && tab.openerId != null) findPage(tab.openerId!!)?.pageHost.orEmpty() else cameFrom
        if (site.isEmpty() || UrlUtils.sameSite(site, host)) return
        if (settings.rememberSignIn(site)) tabs.filter { UrlUtils.sameSite(it.pageHost, site) }.forEach { applyCookiePolicy(it) }
    }

    fun refreshWebViews() {
        rebuildForTheme()
        for (t in tabs + windows) {
            t.shieldsActive = shields.isOn(t.pageHost)
            val wv = t.webView ?: continue
            WebViewFactory.applyPageScript(wv, t, this)
            applyCookiePolicy(t)
            // Only real changes: WebView drops the pages it keeps for Back whenever a setting is set,
            // even to the same value, and this runs each time Shields' rules finish loading.
            if (wv.settings.textZoom != settings.textZoom) wv.settings.textZoom = settings.textZoom
            if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                runCatching {
                    if (WebSettingsCompat.isAlgorithmicDarkeningAllowed(wv.settings) != settings.darkenPages)
                        WebSettingsCompat.setAlgorithmicDarkeningAllowed(wv.settings, settings.darkenPages)
                }
            }
        }
    }

    fun clearBrowsingData(includeHistory: Boolean = true) {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        settings.forgetSignIns()
        settings.forgetHttpAllowed()
        shields.forgetQuietSites()
        accounts.onSiteDataCleared()
        tabs.forEach { applyCookiePolicy(it) }
        WebStorage.getInstance().deleteAllData()
        WebViewDatabase.getInstance(activity).clearHttpAuthUsernamePassword()
        val anyView = tabs.firstNotNullOfOrNull { it.webView }
        if (anyView != null) anyView.clearCache(true) else WebView(activity).apply { clearCache(true); destroy() }
        tabs.forEach { it.webView?.clearHistory() }
        if (includeHistory) {
            synchronized(suggested) { suggestionsGeneration++; suggested.clear() }
            warmed.clear()
            settings.sessionJson = ""
            history.clear()
        }
    }

    // -------------------------------------------------------- page callbacks

    /**
     * Chrome-style address bar: after a deliberate scroll down (about 28 dp) it slides away, and a
     * scroll up of the same size, or reaching the top, brings it back. Right after it moves, the page
     * resizes and reports a scroll of its own, so changes are held off for a moment.
     */
    fun onPageScrolled(tab: BrowserTab, y: Int, dy: Int) {
        if (!settings.hideBarOnScroll || tab.showingHome) { if (tab.barHidden) tab.barHidden = false; return }
        if (y <= 0) { if (tab.barHidden) { tab.barHidden = false; tab.barToggledAt = SystemClock.uptimeMillis() }; tab.scrollRun = 0; return }
        if (SystemClock.uptimeMillis() - tab.barToggledAt < 350 || dy == 0) return
        // On a page only a little taller than the screen, hiding the bar makes the page fit, which
        // scrolls it back to the top, which brings the bar back, and so on: the page shook up and
        // down. The bar only hides when the page has plenty of room to scroll without it.
        val density = activity.resources.displayMetrics.density
        if (dy > 0 && !tab.barHidden) {
            val wv = tab.webView ?: return
            @Suppress("DEPRECATION") val pageHeight = wv.contentHeight * wv.scale
            if (pageHeight - wv.height < 220 * density) return
        }
        tab.scrollRun = if ((dy > 0) == (tab.scrollRun > 0)) tab.scrollRun + dy else dy
        val threshold = (28 * density).toInt()
        val hide = when {
            tab.scrollRun > threshold -> true
            tab.scrollRun < -threshold -> false
            else -> return
        }
        if (hide != tab.barHidden) {
            tab.barHidden = hide
            tab.barToggledAt = SystemClock.uptimeMillis()
            tab.scrollRun = 0
        }
    }

    /** Pages that keep something at the bottom, as last seen, by site and kind of page: the next one starts out that way. */
    private val bottoms = object : LinkedHashMap<String, Boolean>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>) = size > 400
    }

    /** "m.youtube.com/watch": a site's lists can have a bar of their own where its videos have none. */
    private fun kindOf(tab: BrowserTab) = tab.pageHost + "/" + (runCatching { Uri.parse(tab.url).pathSegments.firstOrNull() }.getOrNull() ?: "")

    /**
     * What the page script found at the bottom of the screen: [keeps] is a bar of the page's own or an open window, or that
     * the page doesn't scroll. Then the page stops above the app's bar, so all of it can be reached; once that's gone, it
     * runs on to the edge of the screen again.
     */
    fun onPageBottom(tab: BrowserTab, keeps: Boolean) {
        tab.barFloats = !keeps
        if (!tab.isPrivate && tab.pageHost.isNotEmpty()) { bottoms[tab.pageHost] = keeps; bottoms[kindOf(tab)] = keeps }
        if (!keeps) tellBar(tab)
    }

    /** How much of the page's height the bar at the bottom lies on: the page moves its small floating things out of the way. */
    var barPart = 0f
        set(value) { if (field != value) { field = value; current?.let(::tellBar) } }

    private fun tellBar(tab: BrowserTab) { runCatching { tab.pageReply?.postMessage("bar:" + String.format(java.util.Locale.ROOT, "%.4f", if (tab === current) barPart else 0f)) } }

    fun onPageStarted(tab: BrowserTab, cameFrom: String = "") {
        val kept = bottoms[kindOf(tab)] ?: if (cameFrom != tab.pageHost) bottoms[tab.pageHost] ?: false else null
        if (kept != null) tab.barFloats = !kept
        // Left the site that asked to turn off the ad blocker: a next visit may open it again once more.
        if (tab.wallReloadedFor != null && tab.wallReloadedFor != UrlUtils.site(tab.pageHost)) tab.wallReloadedFor = null
        passwords.onPageStarted(tab)
        // A new page: the old one can't send files any more. (Its connection is replaced when the new
        // page says hello, which can come before this.)
        app.pageDownloads.pageGone(tab.id)
        noteSignIn(tab, cameFrom)
        applyCookiePolicy(tab)
        tab.barHidden = false
        updateSecureWindow()
        if (tab.id == front?.id && !settings.protectionExplained && safety.isProtected(tab.pageHost)) {
            settings.protectionExplained = true
            showMessage("Extra protection is on for this site", "About it") { open(Screen.PRIVACY_SETTINGS) }
        }
        if (tab.id == currentId && findOpen) { findIndex = 0; findCount = 0 }
        // Loaded, a page shows how much memory it takes.
        main.post { enforceLiveLimit() }
        tab.webView?.let { WebViewFactory.injectLate(it, this); WebViewFactory.injectDesktopLate(it, tab) }
    }

    /**
     * A page's process went away: Android reclaims it when memory runs short (very often while the app
     * is in the background), or it crashed. Like Chrome, the page simply loads again: at once for the
     * tab you're looking at, otherwise when you return to it. Only a page that keeps crashing gets an
     * error page. Before, every open tab showed "This page stopped working" and had to be reloaded by hand.
     * Called on the main thread, from the WebView's own callback; the view is never touched again.
     */
    fun onRendererGone(tab: BrowserTab, view: WebView, crashed: Boolean) {
        if (tab.webView === view) mediaGone(tab)
        if (tab.webView !== view) {
            // A view this tab no longer uses (or a pop-up still being checked): just let it go.
            (view.parent as? ViewGroup)?.removeView(view)
            main.post { runCatching { view.destroy() } }
            tab.popupCheck = null
            return
        }
        if (tab.popupCheck != null) { tab.popupCheck = null; destroyWebView(tab); return }
        if (tab in windows) {
            // What it had to tell the page that opened it is lost with it: start over from that page.
            windows.remove(tab)
            destroyWebView(tab)
            showMessage("That window stopped working. Please try again.")
            return
        }
        val url = tab.url
        val wasHome = tab.showingHome
        if (fullscreenView != null && tab.id == currentId) exitFullscreen(fromPage = true)
        if (tab.id == currentId) closeFind()
        destroyWebView(tab)
        tab.loading = false
        if (wasHome || !url.startsWith("http")) return
        val now = SystemClock.uptimeMillis()
        tab.rendererGoneCount = if (now - tab.rendererGoneAt < 60_000) tab.rendererGoneCount + 1 else 1
        tab.rendererGoneAt = now
        if ((crashed && tab.rendererGoneCount >= 3) || tab.rendererGoneCount >= 5) {
            tab.pendingUrl = null
            tab.error = PageError("This page keeps crashing", "Cookies stopped reloading it. Try again, or open it in Desktop site mode.", url)
            return
        }
        tab.error = null
        tab.pendingUrl = url
        if (tab.id == currentId && resumed) main.post {
            if (tab.webView == null && tab.id == currentId && tabs.contains(tab)) ensureWebView(tab)
        }
    }

    /** Windows whose address isn't known yet (see [checkPopup]). */
    private val undecided = ArrayList<BrowserTab>()

    /** [dialog]: the page gave the window a size, so it's meant as a small window over the page, not a tab. */
    fun openWindow(opener: BrowserTab, userGesture: Boolean, msg: Message, dialog: Boolean = false): Boolean {
        if (!userGesture && settings.blockPopups) {
            shields.onPopupBlocked()
            opener.lastPopupBlockedAt = SystemClock.uptimeMillis()
            showMessage("Pop-up blocked")
            return false
        }
        val tab = BrowserTab(nextTabId++, isPrivate = opener.isPrivate).apply { openerId = opener.id; showingHome = false; lastUsed = SystemClock.uptimeMillis(); openedAsWindow = true }
        if (settings.blockPopups) {
            // Ad scripts open their pop-ups from any tap on the page, so a tap alone isn't enough: the
            // window waits, unseen, until its address is known (checkPopup decides).
            val link = tappedLinkSite(opener, opener.webView)?.let { "https://$it/" }
            tab.popupCheck = PopupCheck(opener.id, opener.pageHost, link, dialog)
            // Each one waiting has a page already: only a few at a time.
            undecided.removeAll { it.popupCheck == null }
            if (undecided.size >= MAX_UNDECIDED) rejectPopup(undecided.removeAt(0), null)
            val wv = WebViewFactory.create(activity, tab, this) ?: return false
            tab.webView = wv
            undecided.add(tab)
            (msg.obj as WebView.WebViewTransport).webView = wv
            msg.sendToTarget()
            // A window that never goes anywhere (ad scripts write into a blank one) is dropped. A sign-in
            // opens blank too, and gets its address from the site's server: on a slow connection that
            // took longer than the 4 seconds it had, and the button seemed to do nothing.
            mainHandler.postDelayed({ if (tab.popupCheck != null) rejectPopup(tab, null) }, if (dialog) 15_000 else 4_000)
            return true
        }
        val wv = WebViewFactory.create(activity, tab, this) ?: return false
        tab.webView = wv
        (msg.obj as WebView.WebViewTransport).webView = wv
        msg.sendToTarget()
        showOpened(tab, opener, dialog)
        return true
    }

    /** Shows a window [opener]'s page opened: over the page, or as a tab in its group. */
    private fun showOpened(tab: BrowserTab, opener: BrowserTab, dialog: Boolean) {
        if (dialog) {
            if (findOpen) closeFind()
            tab.overScreen = opener.overScreen
            windows.add(tab)
            tab.webView?.onResume()
            return
        }
        // A window a site opens joins its opener in a tab group, so the two stay together.
        val beside = if (opener in windows) tabs.firstOrNull { it.id == tabUnder(opener) } else opener
        if (beside != null) tab.groupId = beside.groupId?.takeIf { id -> groups.any { it.id == id } } ?: newGroup(listOf(beside)).id
        val lastInGroup = tabs.indexOfLast { it.groupId != null && it.groupId == tab.groupId }
        tabs.add(maxOf(tabs.indexOf(beside), lastInGroup) + 1, tab)
        selectTab(tab)
    }

    val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    /**
     * Called with the first address of a window a page opened. It opens as a tab when the person
     * tapped a link to that site, or it stays on the opener's site; and never when uBO's lists mark
     * it as an ad pop-up. Otherwise it's blocked, with a button to open it anyway.
     * Returns false when the window was blocked.
     */
    fun checkPopup(tab: BrowserTab, url: String): Boolean {
        val check = tab.popupCheck ?: return true
        if (!url.startsWith("http")) return true // about:blank first: wait for the real address
        val host = UrlUtils.host(url)
        val adPopup = shields.blocksPopup(url, host, check.openerHost)
        val fromLink = check.linkUrl != null && UrlUtils.sameSite(UrlUtils.host(check.linkUrl), host)
        val sameSite = UrlUtils.sameSite(check.openerHost, host)
        // "Sign in with Google / Apple / Microsoft / Facebook…" opens the provider's page in a pop-up
        // that reports back to the site. Blocking it (it's on another site) broke those buttons.
        val signIn = UrlUtils.isSignInUrl(url)
        if (!adPopup && (fromLink || sameSite || signIn)) {
            tab.popupCheck = null
            val opener = findPage(check.openerId)
            if (opener == null) { rejectPopup(tab, null); return false }
            // A sign-in asked for without a size is one all the same (a link you tapped to a sign-in
            // page is a page like any other).
            showOpened(tab, opener, check.dialog || (UrlUtils.isSignInStep(url) && !fromLink))
            return true
        }
        rejectPopup(tab, if (adPopup) null else url)
        return false
    }

    /** A window's WebView may be in the middle of a callback: stop it now, destroy it just after. */
    private fun dropPopupView(tab: BrowserTab) {
        tab.webView?.stopLoading()
        mainHandler.post { destroyWebView(tab) }
    }

    /** Drops a checked window; [url] (when it may be wanted) can still be opened from the message. */
    fun rejectPopup(tab: BrowserTab, url: String?) {
        val check = tab.popupCheck ?: return
        tab.popupCheck = null
        dropPopupView(tab)
        shields.onPopupBlocked()
        findPage(check.openerId)?.lastPopupBlockedAt = SystemClock.uptimeMillis()
        if (url != null) showMessage("Pop-up blocked", "Open") { openInNewTab(url, true) }
        else showMessage("Pop-up blocked")
    }

    /**
     * Whether to stop a page sending this tab to another site: ad scripts do it on a tap anywhere
     * (often together with a pop-up), or by themselves to an ad address.
     */
    fun blocksRedirect(tab: BrowserTab, view: WebView, url: String, gesture: Boolean): Boolean {
        if (!settings.blockPopups || !shields.isOn(tab.pageHost)) return false
        val host = UrlUtils.host(url)
        if (host.isEmpty() || tab.pageHost.isEmpty() || UrlUtils.sameSite(host, tab.pageHost)) return false
        // Going to sign in, or coming back from it, is never an ad redirect.
        if (UrlUtils.isSignInUrl(url) || UrlUtils.isSignInUrl(tab.url)) return false
        if (gesture && tappedLinkSite(tab, view)?.let { UrlUtils.sameSite(it, host) } == true) return false
        val withPopup = SystemClock.uptimeMillis() - tab.lastPopupBlockedAt < 2_000
        // Only an ad server's own address counts. A path rule (/ads/, -banner-, /track/) is meant for
        // the files pages load; matched against a whole page it also stopped ordinary articles that a
        // site's script sent you on to, which then never loaded.
        val adAddress = shields.blocksPopup(url, host, tab.pageHost) || shields.blocksAdHost(url, host, tab.pageHost)
        if (!(withPopup || adAddress)) return false
        shields.onPopupBlocked()
        if (adAddress) showMessage("Blocked a redirect to an ad")
        else showMessage("Redirect blocked", "Open") { load(tab, url, byPage = true) }
        return true
    }

    /**
     * The site of the link your finger was just on in [tab]'s page, or null. WebView's own answer
     * names a picture's address when the link is a picture (thumbnails, logos, cards), so the page
     * script's report of the link itself is used when it's fresh.
     */
    internal fun tappedLinkSite(tab: BrowserTab, view: WebView?): String? {
        val hit = runCatching { view?.hitTestResult }.getOrNull()
        if (hit != null && hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE) hit.extra?.takeIf { it.startsWith("http") }?.let { return UrlUtils.host(it) }
        val touched = tab.touchedLink
        if (touched != null && SystemClock.uptimeMillis() - touched.second < TOUCHED_LINK_MS) return UrlUtils.host(touched.first)
        if (hit != null && hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) hit.extra?.takeIf { it.startsWith("http") }?.let { return UrlUtils.host(it) }
        return null
    }

    fun openExternal(intent: Intent, fromGesture: Boolean, fallbackUrl: String? = null, tab: BrowserTab? = current) {
        val launch = {
            try {
                activity.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: ActivityNotFoundException) {
                if (fallbackUrl != null && tab != null) load(tab, fallbackUrl, byPage = true) else showMessage("No app on this phone can open that link")
            } catch (e: SecurityException) {
                showMessage("That app can't be opened from here")
            }
        }
        if (!fromGesture) {
            // Pages can't bounce you into another app without a tap.
            if (fallbackUrl != null && tab != null) load(tab, fallbackUrl, byPage = true)
            return
        }
        val scheme = intent.data?.scheme ?: "link"
        val what = when (scheme) {
            "tel" -> "Call ${intent.data?.schemeSpecificPart}?"
            "mailto" -> "Write an email?"
            "sms", "smsto" -> "Send a text?"
            else -> "Open this in another app?"
        }
        showMessage(what, "Open") { launch() }
    }

    fun enterFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) {
        if (fullscreenView != null) { callback.onCustomViewHidden(); return }
        videoSlide.end()
        fullscreenView = view
        fullscreenCallback = callback
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        // Like Chrome: the screen stays on, and a wide video turns the screen sideways (an upright
        // one, like a Short or a Reel, stays upright).
        runCatching { activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
        val wv = current?.webView
        if (wv == null) rotateForVideo(view, 0, 0)
        else runCatching {
            wv.evaluateJavascript(VIDEO_SIZE_JS) { r ->
                val dims = r?.trim('"')?.split('x')?.mapNotNull { it.toIntOrNull() }.orEmpty()
                rotateForVideo(view, dims.getOrElse(0) { 0 }, dims.getOrElse(1) { 0 })
            }
        }.onFailure { rotateForVideo(view, 0, 0) }
    }

    /** Nothing but the page is on the screen, and that's upright. */
    internal fun videoMaySlide(): Boolean {
        val tab = current ?: return false
        val v = activity.window.decorView
        return !tab.showingHome && tab.error == null && !inPip && fullscreenView == null && window == null && sheet == null && topScreen == null &&
            !editingAddress && !findOpen && v.height > v.width
    }

    /** The black around a video that's slid down: it slides from there too, and a tap brings up the player's buttons (or takes them away). */
    internal fun touchOnBlack(ev: android.view.MotionEvent) {
        val slid = videoSlide.onBlack(ev)
        when (ev.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> blackTouched = ev.rawX to ev.rawY
            android.view.MotionEvent.ACTION_UP -> blackTouched?.let { (x, y) ->
                val slop = android.view.ViewConfiguration.get(activity).scaledTouchSlop
                val held = ev.eventTime - ev.downTime
                if (!slid && videoSlide.alone && held < 400 && kotlin.math.hypot(ev.rawX - x, ev.rawY - y) < slop) tapVideo()
                blackTouched = null
            }
        }
    }
    private var blackTouched: Pair<Float, Float>? = null

    /** A tap near the video's left edge, where the player has no button. */
    private fun tapVideo() {
        val wv = current?.webView ?: return
        val at = videoSlide.quietSpot(wv) ?: return
        val now = SystemClock.uptimeMillis()
        listOf(android.view.MotionEvent.ACTION_DOWN to now, android.view.MotionEvent.ACTION_UP to now + 40).forEach { (what, t) ->
            val e = android.view.MotionEvent.obtain(now, t, what, at.x, at.y, 0).apply { source = android.view.InputDevice.SOURCE_TOUCHSCREEN }
            wv.dispatchTouchEvent(e); e.recycle()
        }
    }

    private fun showVideoAlone(alone: Boolean) {
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
            if (alone) {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            } else show(WindowInsetsCompat.Type.systemBars())
        }
        val on = android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        runCatching { if (alone) activity.window.addFlags(on) else activity.window.clearFlags(on) }
    }

    private fun rotateForVideo(view: View, w: Int, h: Int) {
        if (fullscreenView !== view) return
        // Unknown size (a player inside another site's frame): almost always a wide video.
        if (w > 0 && h > w) return
        runCatching { activity.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE }
    }

    fun exitFullscreen(fromPage: Boolean = true) {
        val cb = fullscreenCallback
        fullscreenView = null
        fullscreenCallback = null
        if (!fromPage) runCatching { cb?.onCustomViewHidden() }
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).show(WindowInsetsCompat.Type.systemBars())
        runCatching {
            activity.window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // ------------------------------------------------------------ find in page

    var findOpen by mutableStateOf(false)
        private set
    var findQuery by mutableStateOf("")
        private set
    /** Which match is highlighted (1-based; 0 when none) and how many there are. */
    var findIndex by mutableStateOf(0)
        private set
    var findCount by mutableStateOf(0)
        private set

    fun openFind() {
        val tab = current
        if (tab == null || tab.showingHome || tab.webView == null) { showMessage("Open a page first"); return }
        sheet = null
        editingAddress = false
        findOpen = true
        if (findQuery.isNotEmpty()) find(findQuery)
    }

    fun find(query: String) {
        findQuery = query
        val wv = current?.webView ?: return
        if (query.isEmpty()) {
            runCatching { wv.clearMatches() }
            findIndex = 0; findCount = 0
        } else runCatching { wv.findAllAsync(query) }
    }

    fun findNext(forward: Boolean) {
        if (findQuery.isEmpty()) return
        runCatching { current?.webView?.findNext(forward) }
    }

    fun closeFind() {
        if (!findOpen) return
        findOpen = false
        runCatching { current?.webView?.clearMatches() }
        findIndex = 0; findCount = 0
    }

    internal fun onFindResult(tab: BrowserTab, active: Int, count: Int) {
        if (tab.id != currentId || !findOpen) return
        findCount = count
        findIndex = if (count == 0) 0 else active + 1
    }

    fun chooseFiles(tab: BrowserTab, callback: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams): Boolean {
        fileCallback?.onReceiveValue(null)
        fileCallback = callback
        filesFor = tab.id
        try {
            val several = params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
            // (A folder, or a place to save to, on newer WebViews: those requests are theirs.)
            val files = several || params.mode == WebChromeClient.FileChooserParams.MODE_OPEN
            fileLauncher.launch(if (files) FilePicker.request(params.acceptTypes, several) else params.createIntent())
        } catch (e: ActivityNotFoundException) {
            fileCallback = null
            callback.onReceiveValue(null)
            showMessage("No file picker available")
        }
        return true
    }

    fun onLongPress(tab: BrowserTab, wv: WebView): Boolean {
        val hit = wv.hitTestResult
        // The page already reported a picture for this very touch (see onPagePress): keep that menu.
        if (tab.pressHandledFor == tab.touchDownAt && (sheet as? Sheet.Link)?.tabId == tab.id) return true
        when (hit.type) {
            WebView.HitTestResult.SRC_ANCHOR_TYPE -> {
                buzz(Buzz.LONG_PRESS)
                tab.pressHandledFor = tab.touchDownAt
                sheet = Sheet.Link(hit.extra, null, tab.id)
                return true
            }
            WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                buzz(Buzz.LONG_PRESS)
                tab.pressHandledFor = tab.touchDownAt
                val image = hit.extra
                val msg = Handler(Looper.getMainLooper()) { m ->
                    sheet = Sheet.Link(m.data.getString("url"), image ?: m.data.getString("src"), tab.id)
                    true
                }.obtainMessage()
                wv.requestFocusNodeHref(msg)
                return true
            }
            WebView.HitTestResult.IMAGE_TYPE -> {
                if (hit.extra.isNullOrBlank()) return false
                buzz(Buzz.LONG_PRESS)
                tab.pressHandledFor = tab.touchDownAt
                sheet = Sheet.Link(null, hit.extra, tab.id)
                return true
            }
        }
        return false
    }

    /**
     * A page reported a picture under a touch and hold that WebView itself couldn't see (under a
     * layer, a CSS background, or on a page that blocks the menu). Believed only during a real touch
     * and hold on this tab, and only once per touch.
     */
    fun onPagePress(tab: BrowserTab, src: String, href: String?) {
        if (!(src.startsWith("http://") || src.startsWith("https://") || src.startsWith("data:image/"))) return
        if (tab.id != currentId || tab.webView == null) return
        val down = tab.touchDownAt
        val now = SystemClock.uptimeMillis()
        if (down <= 0L || now - down > 6_000) return
        val held = (if (tab.touchUpAt >= down) tab.touchUpAt else now) - down
        if (held < 300) return
        val open = sheet as? Sheet.Link
        if (tab.pressHandledFor == down) {
            // The WebView already opened a link menu for this touch: add the picture to it.
            if (open != null && open.tabId == tab.id && open.imageUrl == null) sheet = open.copy(imageUrl = src)
            return
        }
        if (sheet != null || editingAddress) return
        tab.pressHandledFor = down
        buzz(Buzz.LONG_PRESS)
        sheet = Sheet.Link(href, src, tab.id)
    }

    fun openInNewTab(url: String, select: Boolean) {
        val opener = current
        // A link from a private tab opens in a private tab.
        val tab = newTab(url, select = select, private = opener?.isPrivate == true)
        tab.openerId = opener?.id
        // A link from a tab in a group opens in that group, beside its other tabs.
        group(opener?.groupId)?.let { g -> moveToGroup(tab, g) }
        if (!select) showMessage(group(tab.groupId)?.let { "Opened in \u201c${it.name}\u201d" } ?: "Opened in a new tab", "Switch") { selectTab(tab) }
    }

    // ------------------------------------------------------------- downloads

    /**
     * Downloads through the page that offers the file: for sites that refuse the app's own request
     * (and answer with codes like 403 or 517), and for files a page built itself (blob: addresses).
     */
    private val fetchThroughPage: suspend (DownloadItem, String, java.io.File, (Long, Long) -> Unit) ->
        PageDownloads.Result = { item, url, out, progress ->
        val found = withContext(Dispatchers.Main) { pageFor(item, url) }
            ?: throw PageFetchException("Open the page that offers this file in Cookies, then retry")
        val (tab, reply) = found
        app.pageDownloads.fetch(
            { message -> tab.pageReply === reply && runCatching { reply.postMessage(message) }.isSuccess },
            tab.id, url, item.postBody?.takeIf { url == item.url }, out, progress,
        )
    }

    private fun originOf(url: String): String? = runCatching {
        val u = android.net.Uri.parse(url.removePrefix("blob:"))
        if (u.scheme != "https" && u.scheme != "http") null else "${u.scheme}://${u.host?.lowercase()}" + (if (u.port > 0) ":${u.port}" else "")
    }.getOrNull()

    /**
     * The open page to fetch [url] through: the tab it came from, else one showing the same site
     * (where the browser sends its cookies along), the tab in front first.
     */
    private fun pageFor(item: DownloadItem, url: String): Pair<BrowserTab, androidx.webkit.JavaScriptReplyProxy>? {
        fun fits(tab: BrowserTab) = sessionOf(tab) === item.session
        item.pageTabId?.let { id -> tabs.firstOrNull { it.id == id && fits(it) }?.let { t -> t.pageReply?.let { return t to it } } }
        if (url.startsWith("blob:")) return null // only the page that made it can read it
        val origin = originOf(url) ?: return null
        // (A private tab's file through a private tab, and a normal one never through those.)
        val open = tabs.filter { it.pageReply != null && !it.showingHome && fits(it) }.sortedByDescending { it.id == currentId }
        val tab = open.firstOrNull { originOf(it.url) == origin }
            ?: item.referer?.let { ref -> open.firstOrNull { originOf(it.url) == originOf(ref) } }
            ?: return null
        return tab.pageReply?.let { tab to it }
    }

    fun onDownloadRequested(tab: BrowserTab, url: String, ua: String?, contentDisposition: String?, mime: String?, length: Long) {
        // (In a window of its own, the page before is the one that opened it.)
        val page = if (tab.goingTo != null && !tab.goingByYou && tab.openUrl.isNotEmpty()) tab.openUrl else tab.url
        if (tab.popupCheck == null && tab.goingTo != null) stayedOn(tab)
        tab.settingOff = false
        // A window opened only to hand over a file: the file is what was wanted, the window isn't.
        tab.popupCheck?.let { check ->
            tab.popupCheck = null
            dropPopupView(tab)
            val opener = findPage(check.openerId) ?: return
            tab.navStart?.let { opener.navStart = it } // the window's link is the one that led to the file
            return onDownloadRequested(opener, url, ua, contentDisposition, mime, length)
        }
        if (url.startsWith("data:")) {
            // The whole file is in the address. It used to be saved without a word, so any page could put files
            // on the phone by itself, an app to install among them.
            requestDownload(inAddress(url, ContentDisposition.fileName(contentDisposition), "download", mime, tab.url).copy(session = sessionOf(tab)))
            return
        }
        if (url.startsWith("blob:")) {
            // A file the page built itself: only that page can read it, so it fetches it for us.
            if (tab.pageReply == null) { showMessage("This page's file can't be saved: reload the page and try again"); return }
            val blobName = ContentDisposition.fileName(contentDisposition) ?: URLUtil.guessFileName(url, contentDisposition, mime)
            requestDownload(Sheet.DownloadPrompt(url, blobName, length, mime, tab.url.takeIf { it.startsWith("http") }, ua, false, pageTabId = tab.id, session = sessionOf(tab)))
            return
        }
        val name = ContentDisposition.fileName(contentDisposition) ?: URLUtil.guessFileName(url, contentDisposition, mime)
        // A "Download" button that sends a form: asking for the same address again without the form
        // gets "405 Method not allowed", so the download repeats the POST the page just made.
        val post = tab.lastPost?.takeIf {
            android.os.SystemClock.elapsedRealtime() - it.at < 120_000 && it.action.substringBefore('#') == url.substringBefore('#')
        }
        // WebView hands over the address the tapped link redirected to, after using it once itself.
        // File servers often make those work only once, so the download keeps the tapped link too.
        val tapped = tab.navStart?.takeIf { (link, at) ->
            post == null && link != url && android.os.SystemClock.elapsedRealtime() - at < 60_000
        }?.first
        val prompt = Sheet.DownloadPrompt(
            url, name, length, mime, post?.referer ?: page.takeIf { it.startsWith("http") }, ua,
            MediaDetector.classify(url, mime) == MediaKind.STREAM, post?.body, fallbackUrl = tapped, session = sessionOf(tab),
        )
        // A tab opened only to start a download has nothing to show: close it.
        if (tab.openerId != null && (tab.webView?.copyBackForwardList()?.size ?: 0) == 0) closeTab(tab)
        requestDownload(prompt)
    }

    /** What to ask about a file that's wholly in its address (data:), as small pictures often are. Without a [name] it's called [plainly]. */
    private fun inAddress(url: String, name: String?, plainly: String, mime: String?, page: String?): Sheet.DownloadPrompt {
        val type = url.substring(5).substringBefore(',').substringBefore(';').ifBlank { mime ?: "application/octet-stream" }.lowercase()
        val ending = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(type) ?: "bin"
        return Sheet.DownloadPrompt(url, name ?: "$plainly.$ending",
            if (";base64," in url.take(200)) (url.length - url.indexOf(',') - 1) * 3L / 4 else -1, type, page?.takeIf { it.startsWith("http") }, null, false)
    }

    /** "Download image", from touching and holding one on [page]. */
    fun downloadImage(image: String, page: String?, session: PrivateSession? = null) = requestDownload(
        if (image.startsWith("data:")) inAddress(image, null, "image", null, page).copy(session = session)
        else Sheet.DownloadPrompt(image, URLUtil.guessFileName(image, null, null), -1, null, page, null, false, session = session),
    )

    /**
     * Every download a person starts comes through here: with "Confirm before downloading" on, it
     * opens the confirm sheet (where the file can be renamed); with it off, it starts straight away.
     */
    fun requestDownload(prompt: Sheet.DownloadPrompt) {
        // An app from a website is always asked about: fake banking apps come this way.
        if (settings.askBeforeDownload || prompt.isApp) sheet = prompt
        else startDownload(prompt.url, prompt.fileName, prompt.isStream, prompt.referer, prompt.userAgent, prompt.mime, false, prompt.postBody,
            fallbackUrl = prompt.fallbackUrl, singleRequest = prompt.singleRequest, pageTabId = prompt.pageTabId, session = prompt.session)
    }

    fun startDownload(
        url: String, fileName: String, isStream: Boolean, referer: String?, userAgent: String?, mime: String?, nameLocked: Boolean,
        postBody: String? = null, fallbackUrl: String? = null, singleRequest: Boolean = false, pageTabId: Long? = null,
        start: Start = Start.NOW, session: PrivateSession? = null,
    ) {
        if (url.startsWith("data:")) {
            saveDataUrl(url, mime, fileName)
            buzz(Buzz.CONFIRM)
            sheet = null
            return
        }
        askNotificationPermission()
        val ua = userAgent ?: WebViewFactory.userAgent(activity, false)
        prepareDownloads()
        if (isStream && MediaDetector.isDash(url)) {
            // A DASH stream: the download engine fetches its pieces and joins the picture and the sound.
            downloads.enqueueSite(url, fileName.substringBeforeLast('.').ifBlank { "video" }, "v:best", null, -1,
                SiteOptions(referer = referer.orEmpty(), userAgent = ua), ownName = true, start = start, session = session)
            buzz(Buzz.CONFIRM)
            sheet = null
            return
        }
        val item = downloads.enqueue(url, fileName, isStream, referer, ua, mime, nameLocked, postBody, fallbackUrl, singleRequest, pageTabId, start, session)
        buzz(Buzz.CONFIRM)
        sheet = null
    }

    /**
     * Queues [links], each for what it turns out to be: a file as it is, a page as the video on it, in the quality [spec].
     * Apps aren't among them: those are asked about one by one.
     */
    fun downloadMany(links: List<String>, spec: String, options: SiteOptions, session: PrivateSession? = null) {
        askNotificationPermission()
        prepareDownloads()
        buzz(Buzz.CONFIRM)
        sheet = null
        showMessage("Adding ${links.size} downloads")
        app.appScope.launch(Dispatchers.Main) {
            var apps = 0
            for (link in links) {
                val address = link.toHttpUrlOrNull() ?: continue
                val file = if (isPlainFileLink(link)) LinkFormats.name(address).let { PageFile(link, it, LinkFormats.kind(it)) }
                    else when (val kind = runCatching { inspectorFor(session).inspect(link, DownloadRepository.DEFAULT_UA) }.getOrNull()) {
                        is LinkKind.File -> kind.file
                        else -> null
                    }
                if (file == null) {
                    downloads.enqueueSite(link, UrlUtils.displayHost(link).ifEmpty { "video" }, spec, null, -1, options, session = session)
                    continue
                }
                val p = linkPrompt(file)
                if (p.isApp) { apps++; continue }
                downloads.enqueue(p.url, p.fileName, p.isStream, p.referer, p.userAgent ?: WebViewFactory.userAgent(activity, false), p.mime, false, null, p.fallbackUrl, p.singleRequest, session = session)
            }
            if (apps > 0) showMessage(if (apps == 1) "One of them is an app: add that link by itself" else "$apps of them are apps: add those one by one")
        }
    }

    fun saveAsGif(url: String, title: String, session: PrivateSession? = null) {
        askNotificationPermission()
        buzz(Buzz.CONFIRM)
        downloads.enqueueSite(url, title, SiteEngine.GIF, null, -1, session = session)
        sheet = null
    }

    /**
     * Queues a page link for yt-dlp in the quality [spec]: the one video, or [items] of a playlist. [info] is
     * what the page said, when that's known already; without it the page is read when the download starts, and it's
     * called [title] until then.
     */
    fun queueLink(url: String, info: SiteInfo?, spec: String, options: SiteOptions, items: IntRange? = null, title: String? = null, session: PrivateSession? = null) {
        askNotificationPermission()
        buzz(Buzz.CONFIRM)
        val list = info?.takeIf { it.isPlaylist }?.entries.orEmpty().let { all ->
            if (items == null) all else all.filterIndexed { i, _ -> i + 1 in items }
        }
        if (list.isNotEmpty()) list.forEach { downloads.enqueueSite(it.url, it.title, spec, it.thumbnail, -1, options, session = session) }
        else {
            val lines = spec.substringAfter(':').toIntOrNull() ?: 0
            // Trimmed or cut, it's smaller than the whole video by an amount nobody knows yet.
            val estimate = if (spec.startsWith("v:") && !options.trims && options.skip.isEmpty()) info?.sizes?.get(lines) ?: -1 else -1
            downloads.enqueueSite(url, info?.title ?: title ?: UrlUtils.displayHost(url).ifEmpty { "video" }, spec, info?.thumbnail, estimate, options, session = session)
        }
        sheet = null
        val n = maxOf(1, list.size)
        showMessage(if (n == 1) "Added to Downloads" else "$n added to Downloads", "View") { open(Screen.DOWNLOADS) }
    }

    /** The one file Save media offers: the video, audio or picture the user is looking at now. */
    data class SaveTarget(val url: String, val kind: String, val referer: String?, val isStream: Boolean, val fileName: String)

    fun saveTarget(tab: BrowserTab): SaveTarget? {
        if (tab.showingHome) return null
        val top = tab.onScreen
        val frame = tab.onScreenInFrame
        val order = listOfNotNull(top?.takeIf { it.playing }, frame?.takeIf { it.playing }, top, frame).distinct()
        for (v in order) resolveOnScreen(tab, v)?.let { return it }
        // Nothing found on screen (a player the page hides from scripts): the newest video it fetched.
        return newestSniffed(tab, audio = false)?.let { targetFor(tab, it) }
    }

    private fun resolveOnScreen(tab: BrowserTab, v: OnScreen): SaveTarget? {
        val audio = v.kind == "audio"
        if (v.kind == "image") {
            if (v.url.isEmpty()) return null
            return SaveTarget(v.url, "image", tab.url.takeIf { it.startsWith("http") }, false,
                URLUtil.guessFileName(v.url, null, null))
        }
        if (v.url.isNotEmpty()) {
            val known = tab.media.firstOrNull { it.url == v.url }
            val kind = MediaDetector.classify(v.url) ?: if (audio) MediaKind.AUDIO else MediaKind.VIDEO
            val m = known ?: MediaCandidate(v.url, kind, tab.title, tab.url, v.referer ?: tab.url.takeIf { it.startsWith("http") })
            return targetFor(tab, m)
        }
        // Played from memory: the file is what the page fetched for it.
        return newestSniffed(tab, audio)?.let { targetFor(tab, it) }
    }

    /** The newest video (or audio) the page fetched. For a stream, the first playlist of the newest burst: the main one. */
    private fun newestSniffed(tab: BrowserTab, audio: Boolean): MediaCandidate? {
        val list = tab.media.toList()
        val streams = list.filter { it.kind == MediaKind.STREAM }
        val files = list.filter { if (audio) it.kind == MediaKind.AUDIO else it.kind == MediaKind.VIDEO }
        val lastStream = streams.lastOrNull()
        val lastFile = files.lastOrNull()
        if (lastStream != null && (lastFile == null || lastStream.at >= lastFile.at || audio)) {
            streams.lastOrNull { it.url.contains("master", true) && lastStream.at - it.at < 8000 }?.let { return it }
            var first: MediaCandidate = lastStream
            for (s in streams.asReversed()) { if (first.at - s.at <= 4000) first = s else break }
            return first
        }
        return lastFile ?: if (audio) null else lastStream
    }

    private fun targetFor(tab: BrowserTab, m: MediaCandidate) = SaveTarget(
        m.url, if (m.kind == MediaKind.AUDIO) "audio" else "video",
        m.referer ?: m.pageUrl.takeIf { it.startsWith("http") }, m.kind == MediaKind.STREAM, m.fileName,
    )

    /** Save media: offer just the thing on screen, with its name to check. */
    fun saveOnScreen(tab: BrowserTab) {
        val t = saveTarget(tab) ?: run { showMessage("Play the video first, then tap Save media"); return }
        sheet = Sheet.DownloadPrompt(t.url, t.fileName, -1, null, t.referer, null, t.isStream, session = sessionOf(tab))
    }

    fun saveMedia(m: MediaCandidate) {
        startDownload(m.url, m.fileName, m.kind == MediaKind.STREAM, m.referer ?: m.pageUrl.takeIf { it.startsWith("http") }, null, null, false, session = sessionOf(front))
    }

    private fun saveDataUrl(url: String, mime: String?, fileName: String) {
        val comma = url.indexOf(',')
        if (comma < 0) return
        val meta = url.substring(5, comma)
        val isBase64 = meta.endsWith(";base64")
        val type = meta.substringBefore(';').ifBlank { mime ?: "application/octet-stream" }
        val name = ContentDisposition.sanitize(fileName) ?: "download"
        app.appScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val bytes = if (isBase64) Base64.decode(url.substring(comma + 1), Base64.DEFAULT)
                else Uri.decode(url.substring(comma + 1)).toByteArray()
                val tmp = File.createTempFile("data-", null, activity.cacheDir)
                tmp.writeBytes(bytes)
                MediaStoreSaver.save(activity, tmp, name, type)
            }
            withContext(Dispatchers.Main) {
                showMessage(if (result.isSuccess) "Saved $name to Downloads" else "Couldn't save that file")
            }
        }
    }

    private fun askNotificationPermission() {
        if (askedNotifications || Build.VERSION.SDK_INT < 33) return
        askedNotifications = true
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun openDownload(intent: Intent?) {
        if (intent == null) return
        try { activity.startActivity(intent) } catch (e: ActivityNotFoundException) { showMessage("No app on this phone opens this kind of file") }
    }

    // --------------------------------------------------------------- grabber

    fun openGrabber(filter: GrabFilter = GrabFilter.ALL) {
        val tab = current
        if (tab == null || tab.showingHome) { showMessage("Open a page first, then grab from it"); return }
        val session = GrabSession(tab.id, tab.url, tab.title, sessionOf(tab))
        session.filter = filter
        GrabSort.entries.firstOrNull { it.name == settings.grabSort }?.let { session.sort = it }
        session.reversed = settings.grabReversed
        session.columns = settings.grabColumns
        session.combine = settings.grabCombine
        grab = session
        open(Screen.GRABBER)
        scan(session)
    }

    fun rescanGrabber() { grab?.let { scan(it) } }

    /** How the list is laid out stays as you left it; what it's narrowed to is for this page only. */
    fun rememberGrabber(session: GrabSession) {
        settings.grabSort = session.sort.name
        settings.grabReversed = session.reversed
        settings.grabColumns = session.columns
        settings.grabCombine = session.combine
    }

    /** Reuse Grabber's live DOM and image observations only for this exact, visible ordinary page.
     * A page can navigate while WebView is scanning. Recheck its identity before returning anything. */
    internal suspend fun gifLinksForPage(url: String): List<String> {
        val tab = current ?: return emptyList()
        val target = url.toHttpUrlOrNull() ?: return emptyList()
        val view = tab.webView
        fun matches() = current === tab && tab.webView === view && !tab.isPrivate && !tab.showingHome &&
            tab.error == null && !settings.useTor && !safety.locked && tab.url.toHttpUrlOrNull() == target &&
            (view == null || view.url?.toHttpUrlOrNull() == target)
        if (!matches()) return emptyList()
        val result = if (view == null) null else kotlinx.coroutines.withTimeoutOrNull(1200L) {
            kotlinx.coroutines.suspendCancellableCoroutine<String?> { pending ->
                view.evaluateJavascript(GrabScript.SCAN) { raw ->
                    if (pending.isActive) pending.resumeWith(Result.success(raw))
                }
            }
        }
        if (!matches()) return emptyList()
        val urls = tab.sniffedImages.toList() + tab.media.map { it.url }.filter { SiteEngine.xAnimation(it) }
        return withContext(Dispatchers.Default) {
            val json = runCatching { JSONTokener(result ?: "null").nextValue() as? String }.getOrNull() ?: "[]"
            val images = Grabber.parseScan(json).filter { it.kind == GrabKind.IMAGE || SiteEngine.xAnimation(it.url) }
            images.map { it.url } + urls
        }.takeIf { matches() }.orEmpty()
    }

    /**
     * Touch and hold in the Grabber: the picture, video or file opens in a tab of its own to look at
     * or play. Back from it closes that tab and returns to the Grabber as you left it (what you'd
     * picked, the formats you chose), not to a new tab's home page.
     */
    fun previewFromGrabber(url: String) {
        val session = grab ?: return openUrl(url, newTab = true)
        val from = tabs.firstOrNull { it.id == session.tabId } ?: current
        val tab = newTab(url, private = from?.isPrivate == true)
        tab.openerId = from?.id
        tab.returnToGrabber = session
        closeAllScreens()
    }

    /** Back from a Grabber preview: the preview closes and the Grabber it came from is shown again. */
    private fun backToGrabber(tab: BrowserTab) {
        val session = tab.returnToGrabber ?: return
        tab.returnToGrabber = null
        closeTab(tab)
        tabs.firstOrNull { it.id == session.tabId }?.let { selectTab(it) }
        grab = session
        open(Screen.GRABBER)
    }

    private fun scan(session: GrabSession) {
        val tab = tabs.firstOrNull { it.id == session.tabId }
        session.scanning = true
        val generation = ++session.scanGeneration
        val finish = finish@{ scanned: List<GrabItem> ->
            if (generation != session.scanGeneration) return@finish
            val seen = tab?.media?.toList().orEmpty()
            seen.forEach { m -> m.referer?.let { session.noteReferer(m.url, it) } }
            val merged = Grabber.merge(scanned, seen, tab?.sniffedImages?.toList() ?: emptyList())
            session.preview = Grabber.pagePreview(scanned) ?: session.preview
            session.replaceResults(merged)
            // Streams first: their playlists say which of the other files are the same video. Usually a moment;
            // a slow server doesn't hold up the rest, and what it says is taken in when it comes.
            val reading = learn(session, generation)
            app.appScope.launch {
                kotlinx.coroutines.withTimeoutOrNull(GRAB_SETTLE_MS) { reading.join() }
                if (generation != session.scanGeneration) return@launch
                session.scanning = false
                compareLooks(session, generation)
            }
        }
        val wv = tab?.webView
        if (wv == null) { finish(emptyList()); return }
        wv.evaluateJavascript(GrabScript.SCAN) { result ->
            val json = runCatching { JSONTokener(result ?: "null").nextValue() as? String }.getOrNull() ?: "[]"
            finish(Grabber.parseScan(json))
        }
    }

    /** Reads the playlists of the streams found and weighs the media files the page fetched (see GrabGroups.group). */
    private fun learn(session: GrabSession, generation: Int): kotlinx.coroutines.Job {
        val ua = grabAgent(session)
        val items = session.items.toList()
        return app.appScope.launch {
            items.filter { it.kind == GrabKind.STREAM && it.url !in session.streams }.take(40).forEach { item ->
                launch {
                    val info = picturesFor(session.session).stream(item.url, session.refererOf(item.url), ua) ?: return@launch
                    if (generation == session.scanGeneration) session.streams[item.url] = info
                }
            }
            items.filter { it.isMedia && it.kind != GrabKind.STREAM && it.fromNetwork && it.url !in session.sizes }.take(60).forEach { item ->
                launch {
                    val bytes = picturesFor(session.session).size(item.url, session.refererOf(item.url), ua) ?: -1L
                    if (generation == session.scanGeneration) session.sizes[item.url] = bytes
                }
            }
        }
    }

    /**
     * Looks at every picture and video found, and puts those that look the same together. The pictures are the ones the
     * page shows anyway, in the size it shows them; they're compared on the phone.
     */
    private suspend fun compareLooks(session: GrabSession, generation: Int) {
        val ua = grabAgent(session)
        fun over() = generation != session.scanGeneration || grab !== session
        val groups = session.groups()
        val pictures = groups.filter { it.kind == GrabKind.IMAGE }.map { g -> (g.variants.filterNot { it.original }.minByOrNull { v -> session.sizeOf(v)?.let { it.first * it.second } ?: Int.MAX_VALUE } ?: g.best) }
            .filter { !it.original && it.extension != "svg" && !(it.width in 1..79 && it.height in 1..79) }.distinctBy { it.url }.take(MAX_LOOKS)
        val films = groups.filter { it.kind == GrabKind.VIDEO || it.kind == GrabKind.STREAM }.takeIf { it.size > 1 }.orEmpty().map { it.best }.take(24)
        if (pictures.size + films.size == 0) return
        val metered = runCatching { activity.getSystemService(android.net.ConnectivityManager::class.java).isActiveNetworkMetered }.getOrDefault(true)
        val budget = if (metered) 30_000_000L else 120_000_000L
        val spent = java.util.concurrent.atomic.AtomicLong()
        val left = java.util.concurrent.atomic.AtomicInteger(pictures.size + films.size)
        val looks = java.util.concurrent.ConcurrentHashMap<String, PictureLook>(session.looks)
        val sizes = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, Int>>()
        var published = session.twins
        fun publish() {
            if (over()) return
            session.comparing = left.get()
            val now = session.lookAlikes.families()
            if (now != published) { session.twins = now; published = now }
        }
        session.comparing = left.get()
        val gate = kotlinx.coroutines.sync.Semaphore(4)
        val work = app.appScope.launch(Dispatchers.Default) {
            for (item in pictures) launch {
                gate.withPermit {
                    if (over() || spent.get() > budget) return@withPermit
                    val look = looks[item.url] ?: picturesFor(session.session).look(item.url, session.refererOf(item.url), ua)
                    picturesFor(session.session).cachedSize(item.url)?.let { if (it > 0) spent.addAndGet(it) }
                    picturesFor(session.session).cachedDims(item.url)?.let { sizes[item.url] = it }
                    if (look != null) { looks[item.url] = look; session.lookAlikes.add(item.url, look) }
                }
                left.decrementAndGet()
            }
            for (item in films) launch {
                gate.withPermit {
                    if (over() || session.lookAlikes.knows(item.url)) return@withPermit
                    val look = picturesFor(session.session).mediaLook(item, session.refererOf(item.url), ua) ?: return@withPermit
                    val seconds = session.streams[item.url]?.seconds?.takeIf { it > 0 } ?: picturesFor(session.session).cachedLength(item.url)
                    session.lookAlikes.add(item.url, look, seconds, video = true)
                }
                left.decrementAndGet()
            }
        }
        // A few times a second is plenty: every change rebuilds the list.
        while (work.isActive) { kotlinx.coroutines.delay(400); if (over()) { work.cancel(); break }; publish() }
        if (over()) return
        session.dims.putAll(sizes.filterKeys { it !in session.dims })
        session.looks = looks.toMap()
        publish()
        session.comparing = 0
    }

    /** The tab's own user agent (desktop mode included): the site's cookies may be tied to it. */
    private fun grabAgent(session: GrabSession): String =
        tabs.firstOrNull { it.id == session.tabId }?.webView?.settings?.userAgentString ?: WebViewFactory.userAgent(activity, false)

    /** Downloads say what the browser's pages say, and can fall back on the page (see fetchThroughPage). */
    private fun prepareDownloads() {
        downloads.browserBrands = WebViewFactory.brands()
        downloads.pageFetcher = fetchThroughPage
    }

    /** Downloads everything selected in the Grabber, each in the quality picked for it (the best, unless changed). */
    fun downloadGrabbed(session: GrabSession) {
        val chosen = session.selectedChoices()
        if (chosen.isEmpty()) { buzz(Buzz.REJECT); return }
        // An app from a website is asked about, one at a time: it stays selected until then.
        val (apps, files) = chosen.partition { grabPrompt(session, it, 0).isApp }
        saveGrabs(session, files)
        session.clearSelection()
        if (files.isNotEmpty()) { buzz(Buzz.CONFIRM); grabQueued(files.size) }
        apps.firstOrNull()?.let { sheet = grabPrompt(session, it, 0) }
        if (apps.size > 1) showMessage("Apps are downloaded one at a time")
    }

    /** Downloads one thing from the Grabber in the quality [choice]. */
    fun downloadFromGrabber(session: GrabSession, choice: GrabChoice) {
        val prompt = grabPrompt(session, choice, 0)
        if (prompt.isApp) { sheet = prompt; return }
        saveGrabs(session, listOf(choice))
        buzz(Buzz.CONFIRM)
        grabQueued(1)
    }

    /**
     * Originals are on servers nobody has asked yet: some are gone, some only answer their own site's visitors.
     * Those are saved in the size the page shows instead.
     */
    private fun saveGrabs(session: GrabSession, files: List<GrabChoice>) {
        val gate = kotlinx.coroutines.sync.Semaphore(4)
        files.forEachIndexed { i, c ->
            val index = if (files.size > 1) i + 1 else 0
            if (session.measured(c.item)) saveGrab(session, c, index)
            else app.appScope.launch {
                val item = gate.withPermit { biggest(session, c.item) }
                saveGrab(session, if (item.url == c.url) c.copy(bytes = picturesFor(session.session).cachedSize(c.url) ?: -1L)
                    else GrabChoice(item.url, c.label, "", item.url, item, bytes = picturesFor(session.session).cachedSize(item.url) ?: session.sizes[item.url] ?: -1L), index)
            }
        }
    }

    /** [original], or the next best there is of it: one its site hands out, and no smaller than the copy on the page. */
    private suspend fun biggest(session: GrabSession, original: GrabItem): GrabItem {
        val copy = session.items.firstOrNull { it.url == original.poster } ?: GrabItem(original.poster, GrabKind.IMAGE, label = original.label)
        val shown = session.sizeOf(copy)?.let { it.first.toLong() * it.second } ?: 0L
        val others = session.items.filter { it.original && it.poster == original.poster && it.url != original.url && it.url !in session.gone }
        for (o in listOf(original) + others) {
            if (!picturesFor(session.session).measure(o.url, null, grabAgent(session))) { session.gone[o.url] = true; continue }
            val d = picturesFor(session.session).cachedDims(o.url)
            if (d != null) session.dims[o.url] = d
            if (d == null || d.first.toLong() * d.second >= shown) return o
        }
        return copy
    }

    private fun grabQueued(n: Int) = showMessage(if (n == 1) "Download started" else "$n downloads started", "View") { open(Screen.DOWNLOADS) }

    private fun grabPrompt(session: GrabSession, c: GrabChoice, index: Int) = Sheet.DownloadPrompt(
        c.url, Grabber.fileName(c.item, session.pageTitle, index), c.bytes, null, session.refererOf(c.item.url), grabAgent(session), c.route == GrabRoute.STREAM, session = session.session,
        // A button like "EPUB, 545 KB" on a "/dl/…" address: one plain request, nothing fetched before it.
        singleRequest = c.item.byLabel,
    )

    private fun saveGrab(session: GrabSession, c: GrabChoice, index: Int) {
        askNotificationPermission()
        prepareDownloads()
        val p = grabPrompt(session, c, index)
        if (c.route != GrabRoute.ENGINE) {
            downloads.enqueue(p.url, p.fileName, p.isStream, p.referer, p.userAgent, null, false, singleRequest = p.singleRequest, session = session.session)
            return
        }
        val poster = c.item.poster.ifEmpty { session.preview.orEmpty() }.takeIf { it.startsWith("http") }
        downloads.enqueueSite(
            c.url, p.fileName.substringBeforeLast('.', p.fileName), c.spec ?: "v:best", poster, c.bytes,
            SiteOptions(referer = p.referer.orEmpty(), userAgent = p.userAgent.orEmpty()), ownName = true, session = session.session,
        )
    }

    // ------------------------------------------------------------- bookmarks

    /** The bookmark being renamed from the address bar's star (touch and hold, or Edit after adding). */
    var editingBookmark by mutableStateOf<app.cookies.browser.data.Bookmark?>(null)

    /** [feedback]: the haptic; the star in the address bar gives its own. */
    fun toggleBookmark(feedback: Boolean = true) {
        val tab = current ?: return
        if (tab.showingHome) return
        val added = bookmarks.toggle(tab.url, tab.title)
        if (feedback) buzz(if (added) Buzz.TOGGLE_ON else Buzz.TOGGLE_OFF)
        if (added) showMessage("Bookmarked", "Edit") { editingBookmark = bookmarks.find(tab.url) }
        else showMessage("Bookmark removed", "Undo") { bookmarks.add(tab.url, tab.title) }
    }

    /** Touch and hold the star: rename the page's bookmark, adding it first if it isn't one yet. */
    fun editBookmarkHere() {
        val tab = current ?: return
        if (tab.showingHome) return
        editingBookmark = bookmarks.find(tab.url) ?: bookmarks.add(tab.url, tab.title)
    }

    fun openUrl(url: String, newTab: Boolean = false) {
        closeAllScreens()
        if (newTab) newTab(url) else load(current ?: newTab(), url)
    }

    // ---------------------------------------------------------------- backups

    private fun stamp() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun exportBackup(includeHistory: Boolean) {
        pendingExport = Backup.build(
            settings, bookmarks.items.toList(), if (includeHistory) history.all() else null, BuildConfig.VERSION_NAME,
            accounts = accounts.store.exportJson(),
        )
        runCatching { exportLauncher.launch("cookies-backup-${stamp()}.json") }.onFailure { showMessage("No file picker available") }
    }

    /** What you hid and your own rules, as text that uBlock Origin reads too. */
    fun saveOwnRules() {
        pendingExport = "! Hidden with Cookies, ${stamp()}\n" + settings.ownRules + "\n"
        runCatching { rulesOut.launch("cookies-hidden-${stamp()}.txt") }.onFailure { showMessage("No file picker available") }
    }

    fun addOwnRules() {
        runCatching { rulesIn.launch(arrayOf("text/plain", "text/*", "application/octet-stream")) }.onFailure { showMessage("No file picker available") }
    }

    fun importBackup() {
        runCatching { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
            .onFailure { showMessage("No file picker available") }
    }

    fun exportBookmarksHtml() {
        pendingExport = BookmarkCodec.toHtml(bookmarks.items.toList())
        runCatching { exportHtmlLauncher.launch("cookies-bookmarks-${stamp()}.html") }.onFailure { showMessage("No file picker available") }
    }

    fun importBookmarksHtml() {
        runCatching { importHtmlLauncher.launch(arrayOf("text/html", "text/plain", "application/octet-stream")) }
            .onFailure { showMessage("No file picker available") }
    }

    fun applyImport(p: Backup.Parsed, settingsToo: Boolean, bookmarksToo: Boolean, historyToo: Boolean) {
        val done = mutableListOf<String>()
        if (settingsToo) {
            p.settings?.let { done += "${settings.importJson(it)} settings" }
            p.shieldsOff?.let { settings.importShieldsOff(it) }
            val arr = p.accounts
            if (arr != null) {
                val added: Int = accounts.store.importJson(arr)
                if (added > 0) done += "$added accounts"
            }
            applyThemeMode()
            onSettingsChanged()
        }
        if (bookmarksToo && p.bookmarks.isNotEmpty()) done += "${bookmarks.merge(p.bookmarks)} new bookmarks"
        if (historyToo && p.history.isNotEmpty()) done += "${history.merge(p.history)} history entries"
        importPreview = null
        showMessage(if (done.isEmpty()) "Nothing to import" else "Imported " + done.joinToString(", "))
    }

    private fun writeExport(uri: Uri?, done: String) {
        val text = pendingExport
        pendingExport = null
        if (uri == null || text == null) return
        app.appScope.launch(Dispatchers.IO) {
            val ok = runCatching { activity.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }.isSuccess
            withContext(Dispatchers.Main) { showMessage(if (ok) done else "Couldn't save the file") }
        }
    }

    private fun readText(uri: Uri, then: (String) -> Unit) {
        app.appScope.launch(Dispatchers.IO) {
            val text = runCatching {
                activity.contentResolver.openInputStream(uri)!!.use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val chunk = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(chunk)
                        if (n < 0) break
                        out.write(chunk, 0, n)
                        require(out.size() <= Backup.MAX_BYTES) { "That file is too large" }
                    }
                    out.toString("UTF-8")
                }
            }
            withContext(Dispatchers.Main) {
                text.onSuccess(then).onFailure { showMessage(it.message ?: "Couldn't read that file") }
            }
        }
    }

    // ------------------------------------------------------------ look & feel

    /** On Android 12+, also tells the system, so web pages get the same light or dark preference. */
    /** How the app looked a moment ago, over how it looks now, while it fades. */
    var curtain by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)

    /**
     * Changes the app's colours ([change]) behind a picture of how it looked, which then fades: the whole screen turns at
     * once, bars, cards, glass and all, instead of each part in its own time.
     */
    fun dissolve(change: () -> Unit) {
        val view = activity.window.decorView
        val secure = activity.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE != 0
        if (settings.reduceMotion || secure || !resumed || view.width <= 0 || view.height <= 0) { change(); return }
        var done = false
        fun go(picture: android.graphics.Bitmap?) {
            if (done) return
            done = true
            curtain = picture?.asImageBitmap()
            change()
        }
        val picture = runCatching { android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888) }.getOrNull()
        if (picture == null) { go(null); return }
        // A phone that's slow to hand over the picture doesn't hold the change up.
        mainHandler.postDelayed({ go(null) }, 120)
        runCatching { android.view.PixelCopy.request(activity.window, picture, { got -> go(picture.takeIf { got == android.view.PixelCopy.SUCCESS }) }, mainHandler) }.onFailure { go(null) }
    }

    fun applyThemeMode() {
        rebuildForTheme()
        if (Build.VERSION.SDK_INT < 31) return
        val mode = when (settings.themeMode) {
            ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
            ThemeMode.DARK, ThemeMode.NIGHT -> UiModeManager.MODE_NIGHT_YES
            ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
        }
        runCatching { activity.getSystemService(UiModeManager::class.java).setApplicationNightMode(mode) }
        applyLaunchScreen()
    }

    /**
     * The launch screen is drawn by the system before Cookies starts; tell it the theme, and the icon's look, for next time.
     * Android drops the call without a word for an activity it doesn't know yet, so MainActivity makes it again once the
     * window is up: whatever was stored before, the next start has the right colour.
     */
    internal fun applyLaunchScreen(icon: CookieIcon = CookieIcon.active(activity)) {
        if (Build.VERSION.SDK_INT >= 31) runCatching {
            activity.splashScreen.setSplashScreenTheme(launchTheme(activity, settings.themeMode, icon))
        }
    }

    fun savePdf() {
        val tab = current ?: return
        val wv = tab.webView ?: return
        val name = tab.title.ifBlank { UrlUtils.displayHost(tab.url) }.ifBlank { "Cookies page" }
        runCatching {
            activity.getSystemService(PrintManager::class.java)
                .print(name, wv.createPrintDocumentAdapter(name), PrintAttributes.Builder().build())
        }.onFailure { showMessage("Printing isn't available on this phone") }
    }

    // --------------------------------------------------------------- messages

    fun showMessage(text: String, actionLabel: String? = null, action: (() -> Unit)? = null) {
        message = UiMessage(text, actionLabel, action)
    }

    fun dismissMessage(id: Long) { if (message?.id == id) message = null }

    // ---------------------------------------------------------------- intents

    fun handleIntent(intent: Intent?) {
        intent ?: return
        if (intent.getBooleanExtra(MainActivity.EXTRA_OPEN_DOWNLOADS, false)) {
            sheet = null
            open(Screen.DOWNLOADS)
            return
        }
        val playingTab = intent.getLongExtra(MainActivity.EXTRA_OPEN_TAB, -1L)
        if (playingTab >= 0) {
            intent.removeExtra(MainActivity.EXTRA_OPEN_TAB)
            tabs.firstOrNull { it.id == playingTab }?.let { t -> closeAllScreens(); sheet = null; selectTab(t) }
            return
        }
        // Whatever was open over the browser, half-typed words included, makes way for what another app asked for.
        fun makeWay() { closeAllScreens(); sheet = null; editingAddress = false }
        when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString?.let { url ->
                if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
                    makeWay()
                    reuseBlankOrNewTab(url, fromApp = true)
                }
            }
            Intent.ACTION_WEB_SEARCH -> intent.getStringExtra(SearchManager.QUERY)?.let { q ->
                makeWay()
                reuseBlankOrNewTab(UrlUtils.fromInput(q, settings.searchEngine), fromApp = true)
            }
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
                val url = UrlUtils.firstUrlIn(text)
                makeWay()
                when {
                    url == null -> reuseBlankOrNewTab(settings.searchEngine.searchUrl(text.take(500)), fromApp = true)
                    // Another app asked: never without your say, whatever "Confirm before downloading" is set to.
                    looksLikeFile(url) -> sheet = Sheet.DownloadPrompt(
                        url, URLUtil.guessFileName(url, null, null), -1, null, null, null,
                        MediaDetector.classify(url) == MediaKind.STREAM,
                    )
                    else -> reuseBlankOrNewTab(url, fromApp = true)
                }
            }
        }
    }

    private fun reuseBlankOrNewTab(url: String, fromApp: Boolean) {
        val cur = current
        if (cur != null && cur.showingHome && cur.webView == null && !cur.isPrivate) {
            cur.openedByApp = fromApp
            load(cur, url)
        } else newTab(url, fromApp = fromApp)
    }

    private val fileExtensions = setOf(
        "zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "apk", "apks", "xapk", "pdf", "epub", "mobi",
        "mp4", "mkv", "webm", "mov", "avi", "mp3", "m4a", "flac", "wav", "ogg", "m3u8", "iso", "img", "bin",
        "exe", "msi", "dmg", "deb", "docx", "xlsx", "pptx", "doc", "xls", "ppt", "csv", "torrent",
    )

    private fun looksLikeFile(url: String) = ResourceType.extensionOf(url) in fileExtensions

    // ------------------------------------------------------------- tab groups

    fun group(id: Long?): TabGroup? = id?.let { g -> groups.firstOrNull { it.id == g } }
    fun tabsIn(group: TabGroup): List<BrowserTab> = tabs.filter { it.groupId == group.id }

    /** Starts a group holding [members], named after the first one's site. */
    fun newGroup(members: List<BrowserTab>, name: String? = null): TabGroup {
        val first = members.firstOrNull()
        val label = name ?: first?.let { if (it.showingHome) null else UrlUtils.displayHost(it.url).ifEmpty { null } } ?: "Group ${groups.size + 1}"
        val id = nextGroupId++
        val g = TabGroup(id, label, ((id - 1) % GROUP_COLORS).toInt())
        groups.add(g)
        members.forEach { it.groupId = g.id }
        dropEmptyGroups()
        return g
    }

    fun moveToGroup(tab: BrowserTab, group: TabGroup) {
        tab.groupId = group.id
        // Keep a group's tabs next to each other in the tab order.
        tabs.remove(tab)
        val last = tabs.indexOfLast { it.groupId == group.id }
        tabs.add(if (last >= 0) last + 1 else tabs.size, tab)
        dropEmptyGroups()
    }

    /** Moves [tab] to position [to] in the tab order (drag and drop in the tab switcher). */
    fun moveTab(tab: BrowserTab, to: Int): Boolean {
        val from = tabs.indexOf(tab)
        if (from < 0 || to < 0 || to >= tabs.size || from == to) return false
        tabs.removeAt(from)
        tabs.add(to, tab)
        return true
    }

    /** Moves an ungrouped [tab] to just before or just after a group's tabs, past the group card. */
    fun moveTabPastGroup(tab: BrowserTab, group: TabGroup): Boolean {
        val from = tabs.indexOf(tab)
        val first = tabs.indexOfFirst { it.groupId == group.id }
        val last = tabs.indexOfLast { it.groupId == group.id }
        if (from < 0 || first < 0) return false
        tabs.removeAt(from)
        if (from < first) tabs.add(last, tab) else tabs.add(first, tab)
        return true
    }

    fun removeFromGroup(tab: BrowserTab) { tab.groupId = null; dropEmptyGroups() }

    fun ungroup(group: TabGroup) { tabsIn(group).forEach { it.groupId = null }; groups.remove(group) }

    fun closeGroup(group: TabGroup, undoable: Boolean = false) {
        val members = tabsIn(group)
        val at = members.minOfOrNull { tabs.indexOf(it) }?.coerceAtLeast(0) ?: 0
        val closed = if (undoable && members.none { it.isPrivate }) members.mapIndexed { i, t -> Closed(t, at + i) } else emptyList()
        val wasCurrent = members.any { it.id == currentId }
        groups.remove(group)
        closeTogether(members)
        dropEmptyGroups()
        if (tabs.isEmpty()) { if (sheet == Sheet.Tabs) currentId = -1L else newTab() }
        else if (wasCurrent) selectTab(tabs[minOf(at, tabs.lastIndex)])
        updateSecureWindow()
        afterTabsClosed()
        if (closed.isNotEmpty()) {
            val n = members.size
            showMessage(if (n == 1) "Group closed" else "Group of $n tabs closed", "Undo") {
                // The whole group comes back, with its name and colour, where it was.
                val g = TabGroup(nextGroupId++, group.name, group.color)
                groups.add(g)
                val restored = closed.map { c -> reopen(c).also { it.groupId = g.id } }
                if (current == null) selectTab(restored.first())
            }
        }
    }

    fun renameGroup(group: TabGroup, name: String) { if (name.isNotBlank()) group.name = name.trim().take(40) }

    fun setGroupColor(group: TabGroup, color: Int) { group.color = ((color % GROUP_COLORS) + GROUP_COLORS) % GROUP_COLORS }

    /** A group to name right away (made from the tab switcher): its page opens with the name dialog. */
    var namingGroupId by mutableStateOf<Long?>(null)

    /** The tabs' groups and order as they are now, and a way to put them back (for Undo). */
    private fun groupsSnapshot(): () -> Unit {
        val order = tabs.toList()
        val ids = order.associate { it.id to it.groupId }
        val gs = groups.toList()
        return {
            groups.clear(); groups.addAll(gs)
            val alive = tabs.toSet()
            val kept = order.filter { it in alive }
            tabs.removeAll(kept.toSet()); tabs.addAll(0, kept)
            kept.forEach { it.groupId = ids[it.id] }
            dropEmptyGroups()
        }
    }

    /**
     * A tab dropped on another tab in the tab switcher: the two make a group (or the tab joins the
     * other's group), the dropped one just after the other.
     */
    fun groupTogether(dragged: BrowserTab, onto: BrowserTab): TabGroup? {
        if (dragged.id == onto.id) return null
        val undo = groupsSnapshot()
        val g = group(onto.groupId) ?: newGroup(listOf(onto))
        dragged.groupId = g.id
        tabs.remove(dragged)
        tabs.add(tabs.indexOf(onto) + 1, dragged)
        dropEmptyGroups()
        buzz(Buzz.CONFIRM)
        showMessage("Grouped in \u201c${g.name}\u201d", "Undo", undo)
        return g
    }

    /** A tab dropped on a group card: it joins the group. */
    fun dropIntoGroup(tab: BrowserTab, group: TabGroup) {
        if (tab.groupId == group.id) return
        val undo = groupsSnapshot()
        moveToGroup(tab, group)
        buzz(Buzz.CONFIRM)
        showMessage("Added to \u201c${group.name}\u201d", "Undo", undo)
    }

    /** Selected tabs in the tab switcher, made into one new group where the first of them is. */
    fun groupTabs(members: List<BrowserTab>): TabGroup? {
        if (members.isEmpty()) return null
        val undo = groupsSnapshot()
        val ordered = tabs.filter { it in members }
        val at = tabs.indexOf(ordered.first())
        tabs.removeAll(ordered.toSet())
        tabs.addAll(at.coerceAtMost(tabs.size), ordered)
        val g = newGroup(ordered)
        buzz(Buzz.CONFIRM)
        showMessage(if (ordered.size == 1) "Group made" else "${ordered.size} tabs grouped", "Undo", undo)
        return g
    }

    /** Adds [members] to [group], after its tabs. */
    fun addToGroup(members: List<BrowserTab>, group: TabGroup) {
        tabs.filter { it in members && it.groupId != group.id }.forEach { moveToGroup(it, group) }
    }

    /** Closes the tabs selected in the tab switcher, with Undo (back where they were, in their groups). */
    fun closeTabs(members: List<BrowserTab>) {
        if (members.isEmpty()) return
        if (members.size == 1) { closeTab(members.first(), undoable = true); return }
        val going = tabs.filter { it in members }
        val back = tabs.withIndex().filter { it.value in going && !it.value.showingHome && !it.value.isPrivate }.map { (i, t) -> Closed(t, i) }
        val keptGroups = groups.filter { g -> going.any { it.groupId == g.id } }
        val at = tabs.indexOfFirst { it.id == currentId }
        val wasCurrent = going.any { it.id == currentId }
        closeTogether(going)
        dropEmptyGroups()
        if (tabs.isEmpty()) { if (sheet == Sheet.Tabs) currentId = -1L else newTab() }
        else if (wasCurrent) selectTab(tabs[at.coerceIn(0, tabs.lastIndex)])
        updateSecureWindow()
        afterTabsClosed()
        if (back.isEmpty()) return
        showMessage("${going.size} tabs closed", "Undo") {
            keptGroups.forEach { g -> if (groups.none { it.id == g.id }) groups.add(g) }
            val restored = back.map(::reopen)
            dropEmptyGroups()
            if (current == null) selectTab(restored.first())
        }
    }

    /** A new tab inside [group], opened and selected. */
    fun newTabInGroup(group: TabGroup): BrowserTab {
        val tab = newTab()
        moveToGroup(tab, group)
        return tab
    }

    private fun dropEmptyGroups() {
        groups.removeAll { g -> tabs.none { it.groupId == g.id } }
    }

    /** Takes a small picture of a tab's page for the tab switcher. */
    fun captureThumbnail(tab: BrowserTab) {
        // A protected page isn't pictured, not even for the tab switcher.
        if (tab.isPrivate || tab.showingHome || safety.isProtected(tab.pageHost)) { tab.thumbnail = null; return }
        // Leaving the tab switcher: this page was pictured as that opened, and hasn't been in sight since.
        if (sheet == Sheet.Tabs && tab.thumbnail != null) return
        val wv = tab.webView ?: return
        if (wv.width <= 0 || wv.height <= 0 || !wv.isAttachedToWindow) return
        val h = minOf(wv.height, (wv.width * 1.25f).toInt())
        if (tab.id == currentId && resumed && pageLight.inSight && copyFromScreen(tab, wv, h)) return
        runCatching {
            val scale = 360f / wv.width
            val bmp = android.graphics.Bitmap.createBitmap((wv.width * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), android.graphics.Bitmap.Config.RGB_565)
            val canvas = android.graphics.Canvas(bmp)
            canvas.scale(scale, scale)
            canvas.translate(-wv.scrollX.toFloat(), -wv.scrollY.toFloat())
            wv.draw(canvas)
            tab.thumbnail = bmp
        }
    }

    /**
     * The page as it is on the screen, copied by the graphics chip. Having the page draw itself once more, without that chip,
     * took a heavy one a tenth of a second, in which the button for the tabs seemed to do nothing.
     */
    private fun copyFromScreen(tab: BrowserTab, wv: WebView, h: Int): Boolean = runCatching {
        val at = IntArray(2).also(wv::getLocationInWindow)
        val small = minOf(0.5f, PICTURE_WIDE / wv.width)
        val picture = android.graphics.Bitmap.createBitmap((wv.width * small).toInt().coerceAtLeast(1), (h * small).toInt().coerceAtLeast(1), android.graphics.Bitmap.Config.RGB_565)
        android.view.PixelCopy.request(activity.window, android.graphics.Rect(at[0], at[1], at[0] + wv.width, at[1] + h), picture, { got ->
            if (got == android.view.PixelCopy.SUCCESS && tab.webView === wv) tab.thumbnail = picture
        }, mainHandler)
    }.isSuccess

    /** The group bar is at the bottom of the screen: the open tab is in a group (see GroupStrip). */
    val groupBarShowing: Boolean
        get() = current?.let { group(it.groupId) } != null && !editingAddress && !findOpen && !inPip

    fun openTabSwitcher(groupId: Long? = null) {
        current?.let { captureThumbnail(it) }
        switcherGroupId = groupId
        editingAddress = false
        sheet = Sheet.Tabs
    }

    // ---------------------------------------------------------------- session

    fun saveSession() {
        if (settings.clearOnExit) { settings.sessionJson = ""; return }
        val arr = JSONArray()
        // Private tabs are never written down.
        val kept = tabs.filter { !it.isPrivate }
        kept.forEach { t ->
            arr.put(JSONObject().put("u", if (t.showingHome) "" else safety.remembered(t.url)).put("t", safety.rememberedTitle(t.url, t.title)).apply { t.groupId?.let { put("g", it) } })
        }
        val gs = JSONArray()
        groups.filter { g -> kept.any { it.groupId == g.id } }.forEach { gs.put(JSONObject().put("id", it.id).put("n", it.name).put("c", it.color)) }
        settings.sessionJson = JSONObject().put("tabs", arr).put("groups", gs).put("cur", kept.indexOfFirst { it.id == currentId }).toString()
    }

    fun restoreSession() {
        if (settings.clearOnExit) settings.sessionJson = ""
        if (!settings.restoreTabs || settings.clearOnExit) { newTab(); return }
        runCatching {
            val o = JSONObject(settings.sessionJson)
            val gs = o.optJSONArray("groups")
            if (gs != null) for (i in 0 until gs.length()) {
                val g = gs.getJSONObject(i)
                val id = g.optLong("id")
                if (id > 0) { groups.add(TabGroup(id, g.optString("n").ifBlank { "Group" }, g.optInt("c"))); nextGroupId = maxOf(nextGroupId, id + 1) }
            }
            val arr = o.getJSONArray("tabs")
            for (i in 0 until arr.length()) {
                val t = arr.getJSONObject(i)
                tabs.add(BrowserTab(nextTabId++, t.optString("u"), t.optString("t")).apply {
                    groupId = t.optLong("g", 0L).takeIf { g -> g > 0 && groups.any { it.id == g } }
                })
            }
            dropEmptyGroups()
            tabs.getOrNull(o.optInt("cur", 0))?.let { selectTab(it) }
        }
        if (tabs.isEmpty()) newTab()
        if (current == null) selectTab(tabs.last())
    }

    // ---------------------------------------------------------- media & background play

    /** Cookies is in Android's floating window: only the page's video shows. */
    var inPip by mutableStateOf(false)
        private set

    fun onStart() { app.quotes.onStart(); app.media.appVisible = true; safety.onStart() }

    fun onStop() { app.media.appVisible = false; safety.onStop() }

    /** A page (or a frame in it) reported its media; [send] reaches that frame. */
    fun onMediaReport(tab: BrowserTab, np: NowPlaying, wv: WebView, send: (String) -> Boolean) {
        app.media.report(np, send)
        val on = np.audible && !np.ended
        tab.mediaExpiry?.let(main::removeCallbacks)
        tab.mediaExpiry = null
        when {
            !on -> keepForMedia(tab, false)
            np.playing -> keepForMedia(tab, true)
            // Paused: kept a while, for Play from the notification or the lock screen, then let go.
            tab.keptForMedia -> tab.mediaExpiry = Runnable { tab.mediaExpiry = null; keepForMedia(tab, false) }
                .also { main.postDelayed(it, MediaPlaybackService.PAUSED_KEEP_MS) }
        }
    }

    /**
     * Background play for [tab]'s page: its window stays "on screen" for WebView when you leave the app
     * (see CookiesWebView.keepPlaying), and its page process is kept as important as the app, so
     * Android doesn't stop it once you've left.
     */
    private fun keepForMedia(tab: BrowserTab, keep: Boolean) {
        if (keep == tab.keptForMedia && (tab.webView as? CookiesWebView)?.keepPlaying == tab.staysAwake) return
        tab.keptForMedia = keep
        keepAwake(tab)
    }

    private fun keepAwake(tab: BrowserTab) {
        val wv = tab.webView ?: return
        (wv as? CookiesWebView)?.keepPlaying = tab.staysAwake
        runCatching { wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, !tab.staysAwake) }
    }

    /**
     * The same for pages that are sending your files (see UploadKeeper), or fetching one for you (see PageDownloads). A big file goes in pieces, and the page itself asks
     * for each next one: rested, as pages out of sight are, it did so once a second or once a minute, and with its process
     * put to sleep by Android not at all. That made an upload crawl as soon as you looked at another tab or another app.
     */
    private fun keepForFiles() {
        for (tab in tabs + windows) {
            val keep = app.uploads.holds(tab.id) || app.pageDownloads.holds(tab.id)
            if (keep == tab.keptForFiles) continue
            tab.keptForFiles = keep
            if (keep) { keepAwake(tab); continue }
            if (tab.keptForMedia) continue
            (tab.webView as? CookiesWebView)?.keepPlaying = false
            // Just left, the page in front is held on to a while longer (see keepWhileAway); the others rest now, as they would have.
            if (!resumed && (tab.id == currentId || tab === window)) continue
            runCatching { tab.webView?.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true) }
            if (tab.id != currentId && tab in tabs) tab.webView?.onPause()
        }
    }

    private val letGoOfPage: Runnable = Runnable { if (app.uploads.active) keepWhileAway(true) else setKept(false) }

    /**
     * Going to your mail for a sign-in code, to a password app or to a chat to copy something, and
     * back: Android stopped the page's process as soon as Cookies was out of sight, so you came back
     * to a page loading from the start, the code box and everything typed gone. For the first ten
     * minutes the page in front is held on to as firmly as Cookies itself.
     */
    private fun keepWhileAway(away: Boolean) {
        main.removeCallbacks(letGoOfPage)
        setKept(away)
        if (away) main.postDelayed(letGoOfPage, AWAY_KEEP_MS)
    }

    private fun setKept(keep: Boolean) {
        // Letting go: every page, as you may have come back to another tab.
        for (t in if (keep) listOfNotNull(current, window) else tabs + windows) if (!t.staysAwake)
            runCatching { t.webView?.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, !keep) }
    }

    /** The page that played went (left, closed, its process gone): nothing to keep playing. */
    fun mediaGone(tab: BrowserTab) {
        app.media.forget(tab.id)
        tab.mediaExpiry?.let(main::removeCallbacks)
        tab.mediaExpiry = null
        keepForMedia(tab, false)
    }

    /** Let Android show the current audible video in a floating window where supported. */
    private fun pipWanted(): Boolean {
        val n = app.media.now ?: return false
        val tab = current ?: return false
        return n.playing && n.video && n.audible &&
            n.tabId == tab.id && !tab.showingHome && activity.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    private fun pipParams(): android.app.PictureInPictureParams {
        val n = app.media.now
        val (w, h) = n?.aspect() ?: (16 to 9)
        fun act(icon: Int, title: String, action: String) = android.app.RemoteAction(
            android.graphics.drawable.Icon.createWithResource(activity, icon), title, title,
            MediaPlaybackService.pending(activity, action),
        )
        val playing = n?.playing == true
        val b = android.app.PictureInPictureParams.Builder()
            .setAspectRatio(android.util.Rational(w, h))
            .setActions(listOf(
                act(android.R.drawable.ic_media_rew, "Back 10 seconds", MediaPlaybackService.ACTION_BACK),
                if (playing) act(android.R.drawable.ic_media_pause, "Pause", MediaPlaybackService.ACTION_PLAY_PAUSE)
                else act(android.R.drawable.ic_media_play, "Play", MediaPlaybackService.ACTION_PLAY_PAUSE),
                act(android.R.drawable.ic_media_ff, "Forward 10 seconds", MediaPlaybackService.ACTION_FORWARD),
            ))
        if (Build.VERSION.SDK_INT >= 31) b.setAutoEnterEnabled(pipWanted())
        return b.build()
    }

    private var pipKey: Any? = null

    /** Keeps Android's floating-window settings in step with what's playing. */
    fun updatePipParams() {
        val n = app.media.now
        val key = listOf(pipWanted(), n?.playing, n?.aspect())
        if (key == pipKey) return
        pipKey = key
        runCatching { activity.setPictureInPictureParams(pipParams()) }
    }

    fun onUserLeaveHint() {
        if (Build.VERSION.SDK_INT < 31 && pipWanted()) {
            getReadyForPip()
            runCatching { activity.enterPictureInPictureMode(pipParams()) }
        }
    }

    /**
     * The page's size when the floating window opened: it keeps it there, so the page isn't laid out
     * again for a window a few centimetres wide (YouTube rebuilt its player for it, and the video
     * stalled); the window shows the video part of it, zoomed (see BrowserScreen's WebPage).
     */
    var pipPageSize by mutableStateOf<androidx.compose.ui.unit.IntSize?>(null)
        private set

    /** Where the video is on the page, in the page's pixels, for the floating window; null: not known yet. */
    var pipVideoRect by mutableStateOf<android.graphics.Rect?>(null)
        private set

    /** Just before the floating window: the page's size is kept and the page says where its video is. */
    private fun getReadyForPip() {
        val size = pageViewSize(current) ?: return
        pipPageSize = androidx.compose.ui.unit.IntSize(size.first, size.second)
        runCatching { current?.pageReply?.postMessage("mc:rect") }
    }

    /** The page's frame on screen (the WebView fills it), in pixels. */
    private fun pageViewSize(tab: BrowserTab?): Pair<Int, Int>? {
        val wv = tab?.webView ?: return null
        val frame = wv.parent as? View
        val w = frame?.width?.takeIf { it > 0 } ?: wv.width
        val h = frame?.height?.takeIf { it > 0 } ?: wv.height
        return if (w > 0 && h > 0) w to h else null
    }

    /** The page's answer to "mc:rect", in CSS pixels; turned into the page's own pixels. */
    fun onVideoRect(tab: BrowserTab, x: Double, y: Double, w: Double, h: Double, viewportCss: Double) {
        if (tab.id != currentId || viewportCss <= 0 || w <= 1 || h <= 1 || !x.isFinite() || !y.isFinite()) return
        val (pw, ph) = pageViewSize(tab) ?: return
        val f = pw / viewportCss
        pipVideoRect = android.graphics.Rect((x * f).toInt(), (y * f).toInt(), ((x + w) * f).toInt(), ((y + h) * f).toInt())
            .takeIf { it.intersect(0, 0, pw, ph) && it.width() > 0 && it.height() > 0 }
    }

    fun onPipChanged(pip: Boolean) {
        videoSlide.end()
        inPip = pip
        if (pip) {
            sheet = null
            editingAddress = false
            closeFind()
            closeAllScreens()
            // Android 12 and later open the window by themselves (onPause got it ready); the page is
            // asked again now in case its answer came too early.
            if (pipPageSize == null) getReadyForPip() else runCatching { current?.pageReply?.postMessage("mc:rect") }
        } else {
            pipPageSize = null
            pipVideoRect = null
            // Back to full size comes with onResume. Closing the window (swiped away, or its X)
            // doesn't: what it showed stops then, as in Chrome.
            main.postDelayed({ if (!resumed && !inPip) app.media.pause() }, 700)
        }
    }

    fun onPause() {
        resumed = false
        // Android 12 and later open the floating window right after this: the page keeps its size.
        if (pipWanted() && !inPip) getReadyForPip()
        autoReload.shownTab = null
        // Saved passwords stay behind the screen lock: leaving the app closes them.
        screens.remove(Screen.PASSWORDS)
        updateSecureWindow()
        app.uploads.leaving()
        // A tab in the background that's playing (background play) keeps playing, and one that's uploading goes on with that.
        tabs.forEach { if (it.id != currentId && !it.staysAwake) it.webView?.onPause() }
        keepWhileAway(true)
        saveSession()
        shields.flush()
        // Not yet started, the engine would be started here, all at once, while you're leaving (and on some phones it can't be).
        if (WebViewFactory.engineStarted) CookieManager.getInstance().flush()
    }

    private val accountPhotos = Runnable { if (resumed && activity.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) accounts.findPictures() }

    fun onResume() {
        resumed = true
        if (!inPip) { pipPageSize = null; pipVideoRect = null }
        autoReload.shownTab = currentId.takeIf { it >= 0 }
        keepWhileAway(false)
        window?.webView?.onResume()
        current?.let { tab ->
            // Its page process was reclaimed while the app was away: load it again now.
            if (tab.webView == null && !tab.showingHome && (tab.pendingUrl != null || tab.savedState != null)) ensureWebView(tab)
            tab.webView?.onResume()
        }
        updateSecureWindow()
        if (front?.isPrivate == false && !safety.locked) {
            app.quotes.showIfPending(settings.showQuotes)
        }
        // Once the app has settled: a signed-in Google account that still shows its initials gets its photo.
        main.removeCallbacks(accountPhotos)
        main.postDelayed(accountPhotos, 4_000)
    }

    init {
        // The floating window follows what's playing, in which tab, and whether that tab is shown.
        activity.lifecycle.coroutineScope.launch {
            androidx.compose.runtime.snapshotFlow { Triple(app.media.now, currentId, current?.showingHome) }.collect { updatePipParams() }
        }
        tor.onChange = ::onTorChanged
        app.uploads.onChange = ::keepForFiles
        app.pageDownloads.onChange = ::keepForFiles
        loadHomePhoto()
        // List updates wait while pages load.
        shields.pagesBusy = { runCatching { tabs.any { it.loading } }.getOrDefault(false) }
    }

    private fun predictionAllowed() = settings.predictConnections && !settings.useTor && front?.isPrivate == false

    /** Connections opened ahead of time (see Preconnector). */
    val preconnector = Preconnector(
        connect = { origin, private -> main.post { openConnection(origin, private) } },
        torOn = { !predictionAllowed() },
        blocked = { host -> shields.shouldBlock("https://$host/", host, current?.pageHost.orEmpty(), null, wait = false) || shields.blocksPage("https://$host/", host) },
    )

    @androidx.annotation.OptIn(markerClass = [androidx.webkit.Profile.ExperimentalPreconnect::class])
    private fun openConnection(origin: String, private: Boolean) {
        if (private || !predictionAllowed()) return
        val profile = profileFor(false)
        if (profile != null && WebViewFeature.isFeatureSupported(WebViewFeature.PRECONNECT)) runCatching { profile.preconnect(origin) }
        else warmAddress(origin) // older WebView: the address lookup, at least
    }

    private fun profileFor(private: Boolean): androidx.webkit.Profile? = runCatching {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return null
        androidx.webkit.ProfileStore.getInstance().getOrCreateProfile(if (private) privateProfileName else androidx.webkit.Profile.DEFAULT_PROFILE_NAME)
            .also { if (!private) quicHints(it) }
    }.getOrNull()

    private var quicHinted = false

    /**
     * Google's sites (search, YouTube and its pictures) all answer over QUIC (HTTP/3). Said up front,
     * the first connection to them uses it at once, one round trip instead of two or three, rather
     * than after a first visit over TCP has told WebView so. Never through Tor, which can't carry it.
     */
    @androidx.annotation.OptIn(markerClass = [androidx.webkit.Profile.ExperimentalAddQuicHints::class])
    private fun quicHints(p: androidx.webkit.Profile) {
        if (quicHinted || settings.useTor || !WebViewFeature.isFeatureSupported(WebViewFeature.ADD_QUIC_HINTS_V1)) return
        quicHinted = true
        runCatching {
            p.addQuicHints(setOf(
                "www.google.com", "www.youtube.com", "m.youtube.com", "i.ytimg.com", "www.gstatic.com",
                "fonts.gstatic.com", "fonts.googleapis.com", "lh3.googleusercontent.com", "yt3.ggpht.com",
            ))
        }
    }

    /**
     * The address bar opened: you're about to search or open a site. The connection to the search
     * engine opens now, and the page process starts if Android had stopped it, so neither waits
     * for you to finish typing.
     */
    @androidx.annotation.OptIn(markerClass = [androidx.webkit.Profile.ExperimentalWarmUpRendererProcess::class])
    fun onAddressEditorOpened() {
        val private = current?.isPrivate == true
        if (private) return
        preconnector.warm(settings.searchEngine.searchUrl("a"), false)
        // And the one suggestions come over, so the first letter already gets an answer.
        if (suggestionsOn && predictionAllowed()) settings.searchEngine.suggest?.toHttpUrlOrNull()?.resolve("/")?.let { origin ->
            app.appScope.launch(Dispatchers.IO) {
                runCatching { suggestClient.newCall(okhttp3.Request.Builder().url(origin).head().header("User-Agent", WebViewFactory.userAgent(activity, false)).build()).execute().close() }
            }
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WARM_UP_RENDERER_PROCESS)) runCatching { profileFor(private)?.warmUpRendererProcess() }
    }

    fun onDestroy(finishing: Boolean) {
        if (tor.onChange == ::onTorChanged) tor.onChange = null
        if (app.uploads.onChange == ::keepForFiles) app.uploads.onChange = {}
        if (app.pageDownloads.onChange == ::keepForFiles) app.pageDownloads.onChange = {}
        if (watchingNetwork) runCatching { activity.getSystemService(android.net.ConnectivityManager::class.java)?.unregisterNetworkCallback(networkWatch) }
        upgradeWatch.values.forEach(main::removeCallbacks); upgradeWatch.clear()
        shields.pagesBusy = { false }
        if (downloads.pageFetcher === fetchThroughPage) downloads.pageFetcher = null
        tabs.forEach { app.pageDownloads.pageGone(it.id) }
        if (finishing && settings.clearOnExit) clearBrowsingData(includeHistory = true)
        val hadPrivate = tabs.any { it.isPrivate }
        main.removeCallbacks(letGoOfPage)
        main.removeCallbacks(lookForCalm)
        (tabs + windows).forEach { destroyWebView(it) }
        runCatching { spare?.destroy() }; spare = null
        // (Their downloads may go on: see PrivateSession.)
        if (hadPrivate) { privateSession.close(); WebViewFactory.wipePrivateProfile(main, privateProfileName, quiet = true) }
    }

    companion object {
        /** Android System WebView before this is over a year old (it's from September 2025). */
        const val OLD_WEBVIEW = 140

        /** How long a copied password stays on the clipboard. */
        const val SECRET_COPY_MS = 60_000L

        /** How long the page in front is kept from being stopped after you leave Cookies. */
        const val AWAY_KEEP_MS = 10 * 60_000L

        /** How many pages may stay loaded in background tabs before the longest-unused ones sleep. */
        const val MAX_BACKGROUND_PAGES = 5

        /** Windows over tabs that aren't in front: the newest ones stay. */
        private const val MAX_WINDOWS_AWAY = 2
        private const val MAX_UNDECIDED = 3

        /** Pictures of pages for the tab switcher: how many are kept, and how wide each is at most, in pixels. */
        private const val MAX_PICTURES = 40
        private const val PICTURE_WIDE = 540f

        /**
         * How many pages may stay awake out of sight on a phone with [free] of [all] its memory left (in bytes), which starts to
         * close apps at [least].
         */
        internal fun pagesFor(free: Long, least: Long, all: Long, low: Boolean, small: Boolean): Int = when {
            all <= 0L -> MAX_BACKGROUND_PAGES // it doesn't say
            low || free - least < 100L shl 20 -> 0
            small || free - least < 350L shl 20 -> 2
            else -> MAX_BACKGROUND_PAGES
        }

        /** How long an address moved to HTTPS may take to answer before the plain address is tried (Chrome: 3 s). */
        const val UPGRADE_WAIT_MS = 3_000L

        /** How long after a finger touched a link a window or a jump to another site counts as that link's. */
        const val TOUCHED_LINK_MS = 5_000L

        /** "1280x720" for the video being shown full screen (or playing), or "" when it can't be seen. */
        private const val VIDEO_SIZE_JS = """(function(){try{var f=document.fullscreenElement||document.webkitFullscreenElement;
var v=f&&(f.tagName==='VIDEO'?f:(f.querySelector&&f.querySelector('video')));
if(!v){var vs=document.querySelectorAll('video');for(var i=0;i<vs.length;i++){if(!vs[i].paused){v=vs[i];break;}}}
return v&&v.videoWidth?(v.videoWidth+'x'+v.videoHeight):'';}catch(e){return '';}})()"""
    }
}
