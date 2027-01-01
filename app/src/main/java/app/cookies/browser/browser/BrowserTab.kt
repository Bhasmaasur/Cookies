package app.cookies.browser.browser

import android.graphics.Bitmap
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.webkit.ScriptHandler
import app.cookies.browser.media.MediaCandidate

data class PageError(
    val title: String,
    val detail: String,
    val url: String,
    val canRetry: Boolean = true,
    /** The page is waiting for Tor: it opens by itself once Tor connects. */
    val waitingForTor: Boolean = false,
    val actionLabel: String = "Try again",
    /** Cookies will load the page again by itself (the connection dropped or changed, as phones' do). */
    val autoRetry: Boolean = false,
    /** The phone has no connection: the page loads again as soon as it's back. */
    val offline: Boolean = false,
    /** Another way to what you wanted: its button's label and the address it opens. */
    val instead: Pair<String, String>? = null,
    /** Cookies stopped before the page opened, and says why (see security/SafetyGuard). */
    val warning: SiteWarning? = null,
)

/** Why a page didn't open, and what can be done: go back, open the [real] site, or, if [proceed] says so, open it after all. */
class SiteWarning(val kind: Kind, val real: String? = null, val proceed: String? = null, val retry: Boolean = false) {
    enum class Kind { INSECURE, CERTIFICATE, LOOKALIKE }
}

/** Tabs that belong together: a page and the windows it opened, or tabs you grouped yourself. */
class TabGroup(val id: Long, name: String, color: Int) {
    var name by mutableStateOf(name)
    /** One of the tab switcher's group colours (see groupColor). */
    var color by mutableIntStateOf(color)
}

class BrowserTab(
    val id: Long,
    initialUrl: String = "",
    initialTitle: String = "",
    /** A private tab: its own cookies and storage (wiped when the last private tab closes), no history, not restored. */
    val isPrivate: Boolean = false,
) {
    var url by mutableStateOf(initialUrl)
    var title by mutableStateOf(initialTitle)
    var progress by mutableFloatStateOf(0f)
    var loading by mutableStateOf(false)
    /** The address bar slid away while scrolling down the page (it comes back on scrolling up). */
    var barHidden by mutableStateOf(false)
    /** The page runs on under the bar at the bottom of the screen. Not when it keeps something of its own down there (see [app.cookies.browser.BrowserController.onPageBottom]). */
    var barFloats by mutableStateOf(true)
    internal var scrollRun = 0
    internal var barToggledAt = 0L
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var showingHome by mutableStateOf(initialUrl.isEmpty())
    var blocked by mutableIntStateOf(0)
    /** Whose requests those were, and how many each: filled on the network thread. */
    val blockedFrom = java.util.concurrent.ConcurrentHashMap<String, Int>()
    /** The page is an article: the address bar offers the reading view. */
    var readable by mutableStateOf(false)
    var favicon by mutableStateOf<Bitmap?>(null)
    var desktopMode by mutableStateOf(false)
    var error by mutableStateOf<PageError?>(null)
    /** Cookies is loading the failed page again by itself: the error page stays up, saying so, until it works. */
    var retrying by mutableStateOf(false)
    /** The page being tried again failed again (its error came in before it finished). */
    internal var failedSinceLoad = false
    val media = mutableStateListOf<MediaCandidate>()
    /** The last form the page sent by POST: some download buttons only answer a POST, never a plain link. */
    @Volatile var lastPost: PostedForm? = null
    /** The touch started in a box the page scrolls itself that isn't at its top (pull to refresh waits). */
    @Volatile var innerScrolledDown = false
    /** The page keeps pulls at its top for itself (CSS overscroll-behavior): no pull to refresh, as in Chrome. */
    @Volatile var pageKeepsPull = false
    /** Pictures the page fetched, caught on the network (lazy-loaded and CSS images included). */
    val sniffedImages = mutableStateListOf<String>()
    /** What the page shows on screen now, for Save media: from the page itself, and from a player frame inside it. */
    /** When Reddit's browser check last turned this tab away and Cookies tried once more by itself. */
    internal var redditTriedAt = 0L
    /** The site this tab was opened again on because it asked to turn off the ad blocker: once per visit. */
    internal var wallReloadedFor: String? = null
    /** Its page process is kept important while it plays with sound (see onMediaReport). */
    internal var keptForMedia = false
    /** The same while it's sending files, or fetching one for a download (see BrowserController.keepForFiles). */
    internal var keptForFiles = false
    /** Its page isn't put to rest when it's out of sight. */
    internal val staysAwake: Boolean get() = keptForMedia || keptForFiles
    /** Lets go of background play a few minutes after a pause (see onMediaReport). */
    internal var mediaExpiry: Runnable? = null
    var onScreen by mutableStateOf<OnScreen?>(null)
    var onScreenInFrame by mutableStateOf<OnScreen?>(null)

    /** Read on WebView's network thread. */
    @Volatile var pageHost: String = UrlUtils.host(initialUrl)
    @Volatile var shieldsActive: Boolean = true

    /** Scripts for other sites' frames in this tab's page (see WebViewFactory.prepareFrame): whose page, for which, and to take them off again. */
    internal var framesOf = ""
    internal val framesReady: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()
    internal val frameScripts = ArrayList<ScriptHandler>()

    var webView by mutableStateOf<WebView?>(null)
    var pendingUrl: String? = initialUrl.ifEmpty { null }
    /**
     * The page's back/forward history, kept when its WebView was let go to save memory (or its page
     * process was stopped), so the tab comes back where it was when you return to it.
     */
    var savedState: android.os.Bundle? = null
    /** When the tab was last shown (uptime ms); the longest-unused tabs are the first to be put to sleep. */
    var lastUsed = 0L
    /** When a finger last went down on and came up from the page (uptime ms): a page's own long-press report is only believed during a real touch and hold. */
    var touchDownAt = 0L
    var touchUpAt = 0L
    /** Where on the page that was, in its pixels. */
    var touchX = 0f
    var touchY = 0f
    /** Opened by a page's script (window.open), like a sign-in pop-up: it may talk back to its opener. */
    var openedAsWindow = false
    /** You've looked at it: one opened in the background waits for you, and isn't put to sleep for the next one. */
    internal var seen = false
    /**
     * For a window over a page (see BrowserController.windows): the screen it opened over, when Cookies
     * opened it from one (adding an account in Settings). It shows over that screen and no other.
     */
    var overScreen: app.cookies.browser.Screen? = null
    /** Cookies opened this window, to sign in to one of your accounts; no site asked for it. */
    var forAccount = false
    /** Something of its first page has been drawn (until then the app's own colour shows, not blank white). */
    var painted by mutableStateOf(false)
    /** On its way to an address it was given, before the site has answered. */
    var settingOff by mutableStateOf(false)
    /**
     * The address of the page that's open in [webView], as WebView itself reports it once a page is there. Empty before the
     * first one. [url] can be ahead of it: where the tab is going, while the page before is still on the screen.
     */
    var openUrl by mutableStateOf("")
    /** You asked for the address the tab is going to (typed, a bookmark), not the page that's open. */
    var goingByYou by mutableStateOf(false)
    /** The address the tab is going to, until a page opens (see [CookiesWebViewClient.onPageStarted]). */
    internal var goingTo: String? = null
    /**
     * The address to show for what's on the screen: of the page that's open, until another has really opened in its place.
     * Where you're going yourself shows at once, as what you typed, without a word about its connection (see [arrived]).
     */
    val shownUrl: String
        get() = error?.url ?: if (openUrl.isEmpty() || goingByYou && settingOff) url else openUrl
    /** The page at [shownUrl] is the one that's open, so its connection can be spoken of (the padlock). */
    val arrived: Boolean get() = error == null && openUrl.isNotEmpty() && shownUrl == openUrl
    /**
     * The third-party cookie setting last given to [webView]. Only a real change is passed on: WebView
     * drops the pages it keeps for Back whenever a setting is set, even to the same value.
     */
    var thirdPartyCookiesFor: Pair<android.webkit.WebView, Boolean>? = null
    /** Where you were on the pages of this tab (by address), for Back when a page has to be rebuilt. */
    val scrollMemory = ScrollMemory()
    /** How to reach the page now open (its top frame), for downloads through the page. */
    @Volatile var pageReply: androidx.webkit.JavaScriptReplyProxy? = null
    /** The last link this tab followed (before any redirect), and when: a download it leads to keeps it. */
    @Volatile var navStart: Pair<String, Long>? = null
    /** The touch whose long press already opened a menu, so one press never opens two. */
    var pressHandledFor = -1L
    /** When the page's process last went away, and how often in a row, to tell a crash loop from a one-off. */
    internal var rendererGoneAt = 0L
    internal var rendererGoneCount = 0
    /** Whether this tab's WebView was made with a dark theme (it can't change after creation). */
    var webDark = false
    var scriptHandler: ScriptHandler? = null
    var scriptVersion = -1
    var desktopScript: ScriptHandler? = null
    /** uBO scriptlets registered per site origin, oldest first. */
    val siteScripts = LinkedHashMap<String, ScriptHandler>()
    var upgradedFrom: String? = null
    /**
     * Set while an address Cookies moved to HTTPS hasn't answered yet (its host). Cleared on the
     * network thread as soon as the page asks for its first file: the site answered over HTTPS.
     */
    @Volatile var upgradeWaitingFor: String? = null
    /**
     * The last link a finger went down on in this tab's page (its site), and when (uptime ms). A
     * picture inside a link reports the picture's address to WebView, not the link's, so the page
     * script tells the app which link it was.
     */
    @Volatile var touchedLink: Pair<String, Long>? = null
    /** The page's address and the number the site answered with, when that was an error (404, 429, 503…). */
    var refusal: Pair<String, Int>? = null
    /** The last link that was opened without its tracking codes, and when: a site that insists on them gets them. */
    var cleanedLink: Pair<String, Long>? = null
    val httpOnlyHosts = HashSet<String>()
    var openedByApp = false
    var openerId: Long? = null
    /** Opened by touching and holding something in the Grabber: Back from it returns to that Grabber. */
    var returnToGrabber: app.cookies.browser.GrabSession? = null
    /**
     * Set while a window a page opened is being checked: the tab isn't shown until its first address
     * is known and passes (see BrowserController.checkPopup).
     */
    var popupCheck: PopupCheck? = null
    /** When a pop-up from this tab was last blocked: a jump to another site right then is part of the same trick. */
    var lastPopupBlockedAt = 0L
    var groupId by mutableStateOf<Long?>(null)
    /** A small picture of the page for the tab switcher, taken when you leave the tab. */
    var thumbnail by mutableStateOf<Bitmap?>(null)

    val displayTitle: String
        get() = when {
            showingHome -> if (isPrivate) "Private tab" else "New tab"
            title.isNotBlank() -> title
            else -> UrlUtils.displayHost(url).ifEmpty { url }
        }

    fun addImage(url: String) {
        if (sniffedImages.size >= 400 || url in sniffedImages) return
        sniffedImages.add(url)
    }

    fun addMedia(candidate: MediaCandidate) {
        // Pieces of a stream aren't media of their own, and a minute of video would fill the list with them.
        if (app.cookies.browser.grabber.GrabStreams.isPieceAddress(candidate.url)) return
        if (media.size >= 60 || media.any { it.url == candidate.url }) return
        media.add(candidate)
    }
}

/**
 * The thing the user is looking at: [kind] is video, audio or image. [url] is empty when a player
 * plays from memory (a blob), so the file must be found among what the page fetched.
 */
data class OnScreen(val url: String, val kind: String, val playing: Boolean, val referer: String?)

/** A POST form the page submitted: where to, the fields (URL-encoded), the page that sent it, and when. */
data class PostedForm(val action: String, val body: String, val referer: String?, val at: Long)

/** A window opened from [openerId] by a tap; [linkUrl] is the link that was tapped, null when it wasn't a link. */
class PopupCheck(val openerId: Long, val openerHost: String, val linkUrl: String?, /** Asked for with a size of its own: a small window, not a tab. */ val dialog: Boolean = false)
