package app.cookies.browser.browser

import android.annotation.SuppressLint
import android.content.Context
import android.view.ContextThemeWrapper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import app.cookies.browser.BrowserController
import app.cookies.browser.R
import app.cookies.browser.data.PasswordStore
import app.cookies.browser.media.MediaCandidate
import app.cookies.browser.media.NowPlaying
import app.cookies.browser.media.MediaDetector
import app.cookies.browser.media.MediaKind
import org.json.JSONObject

object WebViewFactory {
    private var mobileUa: String? = null
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    /** One background thread for generic-hiding lookups, so pages never wait on the main thread. */
    private val cosmeticWorker: java.util.concurrent.ExecutorService = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "cookies-cosmetic").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 }
    }

    private fun org.json.JSONArray?.toStrings(): List<String> {
        if (this == null) return emptyList()
        val n = minOf(length(), 5000)
        val out = ArrayList<String>(n)
        for (i in 0 until n) optString(i).takeIf { it.isNotEmpty() }?.let { out.add(it) }
        return out
    }

    private val talksBack: Boolean get() = WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)

    fun userAgent(context: Context, desktop: Boolean): String {
        val base = mobileUa ?: WebSettings.getDefaultUserAgent(context).also { mobileUa = it }
        return if (desktop) UrlUtils.desktopUserAgent(base) else UrlUtils.cleanUserAgent(base)
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun create(context: Context, tab: BrowserTab, controller: BrowserController): WebView? {
        tab.painted = false
        tab.openUrl = ""
        tab.goingTo = null
        val settings = controller.settings
        val dark = controller.webDark()
        tab.webDark = dark
        val themed = ContextThemeWrapper(context, if (dark) R.style.Cookies_WebDark else R.style.Cookies_WebLight)
        val wv = CookiesWebView(themed)
        wv.secret = { tab.isPrivate || controller.safety.isProtected(tab.pageHost) }
        wv.guarded = { controller.safety.isProtected(tab.pageHost) }
        wv.onCovered = { controller.showMessage("Another app is drawing over this page, so touches are stopped here. Close it (a screen filter or floating button) to go on") }
        if (tab.isPrivate) {
            // Its own cookie jar and storage, apart from normal tabs. Must be set before anything else.
            val isolated = runCatching {
                WebViewCompat.setProfile(wv, controller.privateProfileName)
                WebViewCompat.getProfile(wv).name == controller.privateProfileName
            }.getOrDefault(false)
            if (!isolated) {
                runCatching { wv.destroy() }
                controller.showMessage("Private browsing is unavailable. Update Android System WebView.")
                return null
            }
            controller.privateDataPending = true
            runCatching { WebViewCompat.getProfile(wv).cookieManager }.getOrNull()?.let { jar -> controller.privateSession.open(app.cookies.browser.downloads.WebCookies { jar }) }
        }
        // Pages in the tab you're using get the phone's full attention; hidden ones give it up.
        wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)
        wv.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            setGeolocationEnabled(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(true)
            // Chrome's rule instead (muted video may autoplay, sound needs a tap): see PageScripts.
            mediaPlaybackRequiresUserGesture = false
            loadWithOverviewMode = true
            useWideViewPort = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            saveFormData = false
            textZoom = settings.textZoom
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
            runCatching { WebSettingsCompat.setSafeBrowsingEnabled(wv.settings, true) }
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            runCatching { WebSettingsCompat.setAlgorithmicDarkeningAllowed(wv.settings, settings.darkenPages) }
        }
        // Back and Forward show the page exactly as you left it (where you were, what you'd typed, the
        // video's position), as in Chrome, instead of building it again from the start.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.BACK_FORWARD_CACHE)) runCatching { keepPagesForBack(context, wv.settings) }
        keepQuiet(wv.settings)
        allowPasskeys(wv.settings, settings.passkeys)
        guardProfile(wv, tab)
        loadOnlyWhatIsOpened(wv.settings)
        CookieManager.getInstance().setAcceptCookie(true)
        val thirdParty = controller.thirdPartyCookies(tab.pageHost)
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, thirdParty)
        tab.thirdPartyCookiesFor = wv to thirdParty

        wv.webViewClient = CookiesWebViewClient(tab, controller)
        wv.webChromeClient = CookiesChromeClient(tab, controller)
        wv.setDownloadListener { url, ua, contentDisposition, mime, length ->
            controller.onDownloadRequested(tab, url, ua, contentDisposition, mime, length)
        }
        // Cookies handles link and image holds. Avoid a second, stronger native long-press pulse.
        wv.isHapticFeedbackEnabled = false
        wv.setOnLongClickListener { controller.onLongPress(tab, wv) }
        // Only noted, never consumed: the page gets every touch as before.
        wv.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> { tab.touchDownAt = ev.eventTime; tab.touchX = ev.x; tab.touchY = ev.y }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> tab.touchUpAt = ev.eventTime
            }
            false
        }
        (wv as? CookiesWebView)?.let { v ->
            v.offersHide = { controller.tools.canPick(tab) && controller.tools.picking == null }
            v.onHide = { then -> controller.tools.startPicking(atFinger = true, then = then) }
        }
        (wv as? CookiesWebView)?.let { v -> v.slides = { ev -> !tab.showingHome && controller.current === tab && controller.videoSlide.onTouch(v, ev) } }
        wv.setFindListener { active, count, _ -> controller.onFindResult(tab, active, count) }
        wv.setOnScrollChangeListener { _, _, y, _, oldY -> controller.onPageScrolled(tab, y, y - oldY) }

        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            // Some WebView builds say they support a feature and then throw when it's used: never fatal.
            runCatching { WebViewCompat.addWebMessageListener(wv, controller.shields.bridgeName, setOf("*")) { _, message, origin, isMainFrame, reply ->
                val data = message.data ?: return@addWebMessageListener
                if (data.startsWith("{\"t\":\"g\"")) {
                    // Classes and ids the page reported: read them and look up their hiding rules off
                    // the main thread (a big page can report thousands at once).
                    if (!isMainFrame) return@addWebMessageListener
                    val host = origin.host?.lowercase() ?: tab.pageHost
                    cosmeticWorker.execute {
                        val css = runCatching {
                            val o = JSONObject(data)
                            controller.shields.genericCssFor(host, o.optJSONArray("c").toStrings(), o.optJSONArray("i").toStrings())
                        }.getOrDefault("")
                        if (css.isNotEmpty()) mainHandler.post {
                            if (tab.webView === wv) runCatching { reply.postMessage("css:$css") }
                        }
                    }
                    return@addWebMessageListener
                }
                if (data.startsWith(app.cookies.browser.downloads.PageDownloads.PIECE)) {
                    if (isMainFrame && tab.webView === wv) controller.app.pageDownloads.onPiece(tab.id, data)
                    return@addWebMessageListener
                }
                val obj = runCatching { JSONObject(data) }.getOrNull() ?: return@addWebMessageListener
                when (obj.optString("t")) {
                    // The password manager's messages (any frame; the origin is WebView's, not the page's).
                    "pwf", "pwb", "pwu", "pws", "pwok", "pwstay", "pwgo" ->
                        if (tab.webView === wv) controller.passwords.onMessage(tab, wv, origin.toString(), obj, reply)
                    // The page is ready to fetch files for downloads (top frame only).
                    "hi" -> if (isMainFrame && tab.webView === wv) controller.onPageHello(tab, obj.optString("u"), obj.optInt("r") == 1, reply)
                    // A finger touched a link to another site: its connection opens before the tap ends.
                    "pc" -> if (isMainFrame && tab.webView === wv) {
                        val u = obj.optString("u")
                        if (u.startsWith("http")) tab.touchedLink = u to android.os.SystemClock.uptimeMillis()
                        if (!tab.isPrivate && settings.predictConnections) controller.preconnector.warm(u, false, fromPage = tab.url)
                    }
                    // How far down the page you are (top frame), for Back when the page is rebuilt.
                    "sy" -> if (isMainFrame && tab.webView === wv) tab.scrollMemory.remember(obj.optString("u"), obj.optInt("y"))
                    "dlh", "dlc", "dle", "dlx" -> if (isMainFrame && tab.webView === wv) controller.app.pageDownloads.onMessage(tab.id, obj)
                    // Touch and hold found a picture the WebView couldn't see (any frame).
                    "press" -> controller.onPagePress(tab, obj.optString("s"), obj.optString("h").takeIf { it.startsWith("http") })
                    "css" -> if (!isMainFrame) {
                        val host = origin.host?.lowercase().orEmpty()
                        if (tab.shieldsActive && host.isNotEmpty()) {
                            controller.shields.siteCss(host).let { if (it.isNotEmpty()) reply.postMessage("css:$it") }
                            controller.shields.siteProcedural(host).let { if (it.isNotEmpty()) reply.postMessage("proc:$it") }
                        }
                    } else {
                        val host = obj.optString("h")
                        val css = controller.shields.siteCss(host) + controller.shields.highGenericCss(host)
                        if (css.isNotEmpty()) reply.postMessage("css:$css")
                        val proc = controller.shields.siteProcedural(host)
                        if (proc.isNotEmpty()) reply.postMessage("proc:$proc")
                        // Scriptlets registered before the page loaded have already run; this catches
                        // the rest (the script itself makes sure it only runs once per page).
                        val sl = controller.shields.siteScriptlets(host)
                        if (sl.isNotEmpty()) wv.evaluateJavascript(sl, null)
                    }
                    "view" -> {
                        val v = obj.optJSONObject("v")
                        val seen = v?.let {
                            val u = it.optString("u")
                            OnScreen(if (u.startsWith("http")) u else "", it.optString("k"), it.optInt("p") == 1,
                                obj.optString("r").takeIf { r -> r.startsWith("http") })
                        }
                        if (isMainFrame) tab.onScreen = seen else tab.onScreenInFrame = seen
                    }
                    "aw" -> if (isMainFrame && tab.webView === wv) controller.onAdWall(tab, obj.optString("k") == "page", obj.optInt("n"))
                    // Something of the page's own at the bottom of the screen: the bar mustn't lie on it.
                    "bb" -> if (isMainFrame && tab.webView === wv) controller.onPageBottom(tab, obj.optInt("v") == 1)
                    "tu" -> {
                        tab.innerScrolledDown = obj.optInt("v") == 1
                        if (isMainFrame) tab.pageKeepsPull = obj.optInt("o") == 1
                    }
                    "form" -> {
                        val action = obj.optString("a")
                        if (action.startsWith("http")) {
                            // Which page sent it is WebView's to say, not the page's: a form repeated for a
                            // download must never claim to come from another site.
                            val sender = obj.optString("r").takeIf { r ->
                                r.startsWith("http") && PasswordStore.normalizeOrigin(r) == PasswordStore.normalizeOrigin(origin.toString())
                            }
                            val post = PostedForm(action, obj.optString("b"), sender, android.os.SystemClock.elapsedRealtime())
                            tab.lastPost = post
                            // Only a download that follows the form at once needs it.
                            mainHandler.postDelayed({ if (tab.lastPost === post) tab.lastPost = null }, 120_000)
                        }
                    }
                    "mp" -> {
                        val np = NowPlaying.from(obj, tab.id, isMainFrame, UrlUtils.displayHost(tab.url), android.os.SystemClock.elapsedRealtime())
                            ?: return@addWebMessageListener
                        val seen = OnScreen(np.source, if (np.video) "video" else "audio", np.playing, np.pageUrl.takeIf { it.startsWith("http") })
                        if (isMainFrame) tab.onScreen = seen else tab.onScreenInFrame = seen
                        if (tab.webView === wv) controller.onMediaReport(tab, np, wv) { m -> tab.webView === wv && runCatching { reply.postMessage(m) }.isSuccess }
                    }
                    // YouTube's player, for sliding the video down (see VideoSlide).
                    "vs" -> if (isMainFrame && tab.webView === wv) {
                        fun n(k: String) = obj.optDouble(k, 0.0).toFloat()
                        val colours = obj.optJSONArray("c")?.takeIf { it.length() == 6 }?.let { a -> IntArray(6) { a.optInt(it) or 0xFF000000.toInt() } }
                        controller.videoSlide.playerAt(wv, wv.url.orEmpty(), n("x"), n("y"), n("w"), n("h"), n("vw"), colours)
                        if (obj.optInt("d") == 1) controller.videoSlide.fingerOnPlayer(wv)
                    }
                    "mr" -> if (isMainFrame && tab.webView === wv) controller.onVideoRect(
                        tab, obj.optDouble("x"), obj.optDouble("y"), obj.optDouble("w"), obj.optDouble("h"), obj.optDouble("vw"),
                    )
                    "media" -> {
                        val url = obj.optString("u")
                        // "hls" and "dash": a player's playlist, known by what the server said it is.
                        val k = obj.optString("k")
                        if (k == "dash") MediaDetector.noteDash(url)
                        val kind = when (k) { "audio" -> MediaKind.AUDIO; "hls", "dash" -> MediaKind.STREAM; else -> MediaKind.VIDEO }
                        val detected = if (k == "hls" || k == "dash") kind else MediaDetector.classify(url) ?: if (url.startsWith("http")) kind else null
                        if (detected != null) {
                            val title = tab.title.ifBlank { obj.optString("ti") }
                            val ref = obj.optString("r").takeIf { it.startsWith("http") }
                            tab.addMedia(MediaCandidate(url, detected, title, tab.url, ref))
                        }
                    }
                }
            } }.onFailure { android.util.Log.w("CookiesWebView", "No message bridge on this WebView", it) }
        }
        applyPageScript(wv, tab, controller)
        applyDesktop(context, wv, tab)
        return wv
    }

    /** What Android's web engine would tell sites about the app around it, and advertisers about you. */
    @Suppress("DEPRECATION")
    private fun keepQuiet(s: WebSettings) {
        // "Attribution reporting": the phone itself noting which ad you saw before you bought something.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ATTRIBUTION_REGISTRATION_BEHAVIOR))
            runCatching { WebSettingsCompat.setAttributionRegistrationBehavior(s, WebSettingsCompat.ATTRIBUTION_BEHAVIOR_DISABLED) }
        // Players may ask Google whether this is a real phone. They needn't be told which app you use.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEBVIEW_MEDIA_INTEGRITY_API_STATUS)) runCatching {
            WebSettingsCompat.setWebViewMediaIntegrityApiStatus(s, androidx.webkit.WebViewMediaIntegrityApiStatusConfig
                .Builder(androidx.webkit.WebViewMediaIntegrityApiStatusConfig.WEBVIEW_MEDIA_INTEGRITY_API_ENABLED_WITHOUT_APP_IDENTITY).build())
        }
    }

    /** Whether the web engine has been started since the app was: only then is there anything of it to put away. */
    @Volatile var engineStarted = false

    /**
     * Loads the web engine, which is big, beside the main thread instead of on it; [fully] also does the part that only the
     * main thread can, in small steps. [then] runs on the main thread once that's done, or if it can't be done ahead.
     */
    fun loadAhead(context: Context, fully: Boolean, then: () -> Unit = {}) {
        EngineFiles.begun = true
        if (!fully || android.os.Build.VERSION.SDK_INT >= 35 || engineStarted) { startUp(context, fully, then); return }
        // Loaded first. Then its files are made sure of and it's started, with nothing in between.
        startUp(context, false) { EngineFiles.giveBack(context); startUp(context, true, then) }
    }

    private fun startUp(context: Context, fully: Boolean, then: () -> Unit) {
        val over = java.util.concurrent.atomic.AtomicBoolean()
        fun finish() { if (over.compareAndSet(false, true)) mainHandler.post { then() } }
        val beside = java.util.concurrent.Executor { work ->
            kotlin.concurrent.thread(name = "cookies-web") { runCatching { work.run() }.onFailure { finish() }; if (!fully) finish() }
        }
        runCatching {
            WebViewCompat.startUpWebView(
                context.applicationContext, androidx.webkit.WebViewStartUpConfig.Builder(beside).setShouldRunUiThreadStartUpTasks(fully).build(),
                object : androidx.webkit.WebViewOutcomeReceiver<androidx.webkit.WebViewStartUpResult, androidx.webkit.WebViewStartupException> {
                    override fun onResult(result: androidx.webkit.WebViewStartUpResult) = finish()
                    override fun onError(error: androidx.webkit.WebViewStartupException) = finish()
                },
            )
        }.onFailure { finish() }
    }

    private val guarded = HashSet<String>()

    /**
     * Once for normal tabs and once for each set of private ones. A site's service worker keeps running behind its pages,
     * and what it asks for doesn't pass by their WebView: without this, trackers and dangerous sites got through that way.
     */
    /** Whether this phone's WebView can pass a website's question for a passkey on to the password manager. */
    val passkeysPossible: Boolean by lazy { runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.WEB_AUTHENTICATION) }.getOrDefault(false) }

    /**
     * Lets websites ask for a passkey, for their own address only: WebView tells the password manager which site is open. The
     * password manager decides whether it answers this browser. Google's only answers those on its own list.
     */
    fun allowPasskeys(s: WebSettings, on: Boolean) {
        if (passkeysPossible) runCatching {
            WebSettingsCompat.setWebAuthenticationSupport(s, if (on) WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_FOR_BROWSER else WebSettingsCompat.WEB_AUTHENTICATION_SUPPORT_NONE)
        }.onFailure { android.util.Log.w("CookiesWebView", "No passkeys on this WebView", it) }
    }

    private fun guardProfile(wv: WebView, tab: BrowserTab) {
        val profile = runCatching { WebViewCompat.getProfile(wv) }.getOrNull()
        if (!guarded.add(profile?.name.orEmpty())) return
        // The wish not to be sold goes along with everything a page asks for, as far as this WebView can do that.
        if (profile != null && WebViewFeature.isFeatureSupported(WebViewFeature.CUSTOM_REQUEST_HEADERS)) runCatching {
            RequestFields.forPage(app.cookies.browser.CookiesApp.instance.settings.globalPrivacyControl).forEach { (name, value) ->
                profile.addCustomHeader(androidx.webkit.CustomHeader(name, value, setOf("*")))
            }
        }.onFailure { android.util.Log.w("CookiesWebView", "No headers of our own on this WebView", it) }
        runCatching {
            val workers = profile?.serviceWorkerController ?: if (tab.isPrivate) return else android.webkit.ServiceWorkerController.getInstance()
            workers.setServiceWorkerClient(object : android.webkit.ServiceWorkerClient() {
                override fun shouldInterceptRequest(request: android.webkit.WebResourceRequest): android.webkit.WebResourceResponse? =
                    app.cookies.browser.CookiesApp.instance.shields.answerWorker(request)
            })
        }.onFailure { android.util.Log.w("CookiesWebView", "Service workers aren't watched on this WebView", it) }
    }

    /** Deletes everything the site at [url] stored: its cookies, databases, caches and workers. */
    fun forgetSite(url: String) {
        val host = UrlUtils.host(url)
        if (host.isEmpty()) return
        val storage = android.webkit.WebStorage.getInstance()
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DELETE_BROWSING_DATA) &&
            runCatching { androidx.webkit.WebStorageCompat.deleteBrowsingDataForSite(storage, UrlUtils.site(host)) { } }.isSuccess) return
        val jar = CookieManager.getInstance()
        for (gone in expired(jar.getCookie(url).orEmpty(), host)) runCatching { jar.setCookie(url, gone) }
        jar.flush()
        runCatching { storage.deleteOrigin(url.substringBefore("://") + "://" + host) }
    }

    /** The WebView profile private tabs use. */
    const val PRIVATE_PROFILE = "cookies-private"

    /**
     * Deletes everything private tabs stored: cookies and site data at once, then the profile itself
     * once its pages are gone (a profile still in use can't be deleted; then it's cleared next launch).
     */
    fun wipePrivateProfile(main: android.os.Handler, name: String, quiet: Boolean = false) {
        if (runCatching { !WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE) }.getOrDefault(true)) return
        runCatching {
            val store = androidx.webkit.ProfileStore.getInstance()
            val profile = store.getProfile(name) ?: return
            runCatching { profile.cookieManager.removeAllCookies(null); profile.cookieManager.flush() }
            runCatching { profile.webStorage.deleteAllData() }
            // Destroying a WebView takes a moment; try deleting the profile a little later.
            main.postDelayed({ runCatching { store.deleteProfile(name) } }, if (quiet) 0L else 1500L)
        }.onFailure { android.util.Log.w("CookiesPrivate", "Couldn't clear private data", it) }
    }

    /** Retry cleanup from a previous process without ever reusing one of its profiles. */
    fun clearOldProfiles(active: String) {
        runCatching {
            val store = androidx.webkit.ProfileStore.getInstance()
            store.allProfileNames.toList().filter {
                it != active && (it == PRIVATE_PROFILE || it.startsWith(PRIVATE_PROFILE + "-"))
            }.forEach { name -> runCatching { store.deleteProfile(name) } }
        }
    }

    /** The cookies [wv]'s pages use: a private tab's are kept apart. */
    fun cookiesOf(wv: WebView, tab: BrowserTab): CookieManager? =
        if (!tab.isPrivate) CookieManager.getInstance() else runCatching { WebViewCompat.getProfile(wv).cookieManager }.getOrNull()

    /** Deletes the cookies the site at [url] gets, and only those. */
    fun forgetCookies(wv: WebView, tab: BrowserTab, url: String) {
        val jar = cookiesOf(wv, tab) ?: return
        for (gone in expired(jar.getCookie(url).orEmpty(), UrlUtils.host(url))) runCatching { jar.setCookie(url, gone) }
        jar.flush()
    }

    /**
     * Ends the sign-in at [url]'s site: deletes its session cookies, the ones meant to go when the browser
     * closes. WebView keeps those on the phone, even after a restart, so closing your bank's tab didn't sign
     * you out. Cookies with a date of their own (that this phone is known to the bank) stay.
     */
    fun endSession(url: String) {
        if (runCatching { !WebViewFeature.isFeatureSupported(WebViewFeature.GET_COOKIE_INFO) }.getOrDefault(true)) return
        runCatching {
            val jar = CookieManager.getInstance()
            for (gone in ofSession(androidx.webkit.CookieManagerCompat.getCookieInfo(jar, url))) jar.setCookie(url, gone)
            jar.flush()
        }
    }

    /** What to set to delete the session cookies among [cookies] ("a=1; domain=.x.com; path=/; secure"). */
    internal fun ofSession(cookies: List<String>): List<String> = cookies.flatMap { c ->
        val parts = c.split(';').map { it.trim() }
        val name = parts[0].substringBefore('=').trim()
        fun attribute(n: String) = parts.drop(1).firstOrNull { it.substringBefore('=').trim().equals(n, true) }?.substringAfter('=', "")?.trim()
        if (name.isEmpty() || attribute("expires") != null || attribute("max-age") != null) emptyList()
        else {
            val gone = "$name=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=${attribute("path")?.ifEmpty { "/" } ?: "/"}; Secure"
            val domain = attribute("domain").orEmpty()
            // Without its dot it can be the one host's own cookie, which only goes when no domain is named.
            when { domain.isEmpty() -> listOf(gone); domain.startsWith('.') -> listOf("$gone; Domain=$domain"); else -> listOf(gone, "$gone; Domain=$domain") }
        }
    }

    /** What to set to delete every cookie in [cookies] ("a=1; b=2"), as [host] gets them. */
    internal fun expired(cookies: String, host: String): List<String> {
        val names = cookies.split(';').map { it.substringBefore('=').trim() }.filter { it.isNotEmpty() }
        // A cookie is only replaced by one with the same domain, which getCookie doesn't tell: each it could have.
        val domains = listOf("", "; Domain=$host", "; Domain=${UrlUtils.site(host)}").distinct()
        return names.flatMap { n -> domains.map { "$n=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/; Secure$it" } }
    }

    private var mobileHints: UserAgentMetadata? = null

    /**
     * A site can ask for its links to be opened unseen, before you tap one ("prerender"). Never here: once you tap such a link,
     * the web engine closes the whole app if a page's scripts are changed or a load is stopped in that moment, and Cookies does
     * both as a page opens (see [prepareSite]). The unseen page's messages also came in as if from the one you were reading.
     */
    @androidx.annotation.OptIn(markerClass = [WebSettingsCompat.ExperimentalSpeculativeLoading::class])
    private fun loadOnlyWhatIsOpened(s: WebSettings) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.SPECULATIVE_LOADING))
            runCatching { WebSettingsCompat.setSpeculativeLoadingStatus(s, WebSettingsCompat.SPECULATIVE_LOADING_DISABLED) }
    }

    private fun keepPagesForBack(context: Context, s: android.webkit.WebSettings) {
        WebSettingsCompat.setBackForwardCacheEnabled(s, true)
        if (supportsCacheSettings()) runCatching { backForwardCacheSettings(context, s) }
    }

    // WebKit 1.18 exposes this documented feature but omits it from the lint StringDef.
    // https://developer.android.com/reference/androidx/webkit/WebViewFeature#BACK_FORWARD_CACHE_SETTINGS
    @SuppressLint("WrongConstant")
    private fun supportsCacheSettings() =
        WebViewFeature.isFeatureSupported(WebViewFeature.BACK_FORWARD_CACHE_SETTINGS)

    /**
     * Pages you leave stay ready for Back for [BACK_KEEP_SECONDS]: Chrome's 10 minutes were too short
     * for watching a video and coming back to the list you found it in, which then loaded again from
     * the top. Phones short of memory keep fewer pages (Android reclaims them under pressure anyway).
     */
    @androidx.annotation.OptIn(markerClass = [WebSettingsCompat.ExperimentalBackForwardCacheSettings::class])
    private fun backForwardCacheSettings(context: Context, s: android.webkit.WebSettings) {
        val c = WebSettingsCompat.getBackForwardCacheSettings(s)
        val lowRam = runCatching { context.getSystemService(android.app.ActivityManager::class.java).isLowRamDevice }.getOrDefault(false)
        c.maxPagesInCache = if (lowRam) 3 else 6
        c.timeoutSeconds = BACK_KEEP_SECONDS
    }

    /** How long a page you left is kept as it was, for Back: an hour. */
    const val BACK_KEEP_SECONDS = 3600L

    /** The brands pages are told (client hints), for downloads to say the same; empty until a tab exists. */
    fun brands(): List<Pair<String, String>> =
        mobileHints?.brandVersionList?.map { it.brand to it.majorVersion }.orEmpty()

    /**
     * The brands a page sees in navigator.userAgentData and the Sec-CH-UA header, without the
     * "Android WebView" one: sign-in pages (Google's above all) turn away embedded WebViews, which
     * they recognise by it. What's left is what Chromium itself sends.
     */
    internal fun browserBrands(m: UserAgentMetadata): UserAgentMetadata {
        val kept = m.brandVersionList.filterNot { it.brand.contains("WebView", ignoreCase = true) }
        if (kept.size == m.brandVersionList.size) return m
        val chromium = m.brandVersionList.firstOrNull { it.brand == "Chromium" }
            ?: m.brandVersionList.firstOrNull { it.brand.contains("WebView", ignoreCase = true) }
                ?.let { UserAgentMetadata.BrandVersion.Builder(it).setBrand("Chromium").build() }
        val list = if (kept.any { it.brand == "Chromium" } || chromium == null) kept else kept + chromium
        return UserAgentMetadata.Builder(m).setBrandVersionList(list).build()
    }

    /**
     * Sets a WebView up as a desktop or a phone browser. Desktop means a Windows Chrome user agent,
     * client hints that say "not mobile, Windows" (many sites check those, not the user agent), and a
     * start-of-page script that widens the page's viewport to 1280 px, so sites lay out their full
     * desktop design instead of squeezing the mobile one. The page is then zoomed out to fit.
     */
    fun applyDesktop(context: Context, wv: WebView, tab: BrowserTab) {
        val desktop = tab.desktopMode
        wv.settings.userAgentString = userAgent(context, desktop)
        wv.settings.useWideViewPort = true
        wv.settings.loadWithOverviewMode = true
        if (WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) {
            runCatching {
                val current = WebSettingsCompat.getUserAgentMetadata(wv.settings)
                if (mobileHints == null && current.isMobile) mobileHints = browserBrands(current)
                val base = mobileHints ?: browserBrands(current)
                val hints = if (desktop) {
                    UserAgentMetadata.Builder(base)
                        .setMobile(false).setPlatform("Windows").setPlatformVersion("10.0.0")
                        .setModel("").setArchitecture("x86").setBitness(64).setWow64(false)
                        .build()
                } else base
                WebSettingsCompat.setUserAgentMetadata(wv.settings, hints)
            }
        }
        tab.desktopScript?.remove()
        tab.desktopScript = null
        if (desktop && WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            tab.desktopScript = runCatching { WebViewCompat.addDocumentStartJavaScript(wv, DESKTOP_SCRIPT, setOf("*")) }.getOrNull()
        }
    }

    /**
     * Registers the site's uBO scriptlets to run at the very start of its pages, before the page's
     * own scripts, for the origin about to be opened. Called just before each navigation.
     */
    fun prepareSite(wv: WebView, tab: BrowserTab, controller: BrowserController, url: String) {
        val uri = runCatching { android.net.Uri.parse(url) }.getOrNull() ?: return
        val scheme = uri.scheme?.lowercase() ?: return
        if (scheme != "https" && scheme != "http") return
        val host = uri.host?.lowercase() ?: return
        val scripts = !controller.settings.scriptsBlocked(host)
        if (wv.settings.javaScriptEnabled != scripts) wv.settings.javaScriptEnabled = scripts
        // A protected site: the page script is told before its page starts.
        if (controller.shields.noteProtected(host)) applyPageScript(wv, tab, controller)
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        if (tab.framesOf != host) { tab.framesOf = host; dropFrameScripts(tab) }
        val origin = "$scheme://$host" + if (uri.port > 0) ":${uri.port}" else ""
        val key = origin + "#" + controller.shields.scriptVersion + if (controller.shields.isQuiet(host)) "q" else ""
        if (tab.siteScripts.containsKey(key)) return
        // Only one set per site: an older one (from before a switch or the lists changed) ran first and
        // kept the new one from running, so Shields turned off for a site still ran its scriptlets.
        tab.siteScripts.keys.filter { it.startsWith("$origin#") }.forEach { tab.siteScripts.remove(it)?.remove() }
        val js = controller.shields.siteScriptlets(host, url = url)
        if (js.isEmpty()) return
        val handler = runCatching { WebViewCompat.addDocumentStartJavaScript(wv, js, setOf(origin)) }.getOrNull() ?: return
        tab.siteScripts[key] = handler
        while (tab.siteScripts.size > 24) {
            val first = tab.siteScripts.keys.first()
            tab.siteScripts.remove(first)?.remove()
        }
    }

    /**
     * The same for a frame of another site in the page (a video player, mostly: where the pop-ups and the
     * "turn off your ad blocker" of streaming sites live). Called on the network thread when the frame is asked for;
     * it isn't answered before its scripts are in place, or a quarter of a second has gone by.
     */
    fun prepareFrame(wv: WebView, tab: BrowserTab, controller: BrowserController, url: android.net.Uri, topHost: String) {
        val host = url.host?.lowercase() ?: return
        if (host == topHost || !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        val origin = "${url.scheme}://$host" + if (url.port > 0) ":${url.port}" else ""
        if (tab.framesReady.size > 60 || !tab.framesReady.add("$origin#${controller.shields.scriptVersion}")) return
        val js = controller.shields.siteScriptlets(host, topHost, url.toString())
        if (js.isEmpty()) return
        val done = java.util.concurrent.CountDownLatch(1)
        mainHandler.post {
            runCatching {
                if (tab.webView !== wv) return@runCatching
                // Back brought another site's page: what was there for the last one's frames goes.
                if (tab.framesOf != topHost) { tab.framesOf = topHost; dropFrameScripts(tab) }
                tab.frameScripts.add(WebViewCompat.addDocumentStartJavaScript(wv, js, setOf(origin)))
            }
            done.countDown()
        }
        runCatching { done.await(FRAME_WAIT_MS, java.util.concurrent.TimeUnit.MILLISECONDS) }
    }
    private const val FRAME_WAIT_MS = 250L

    private fun dropFrameScripts(tab: BrowserTab) {
        tab.frameScripts.forEach { runCatching { it.remove() } }
        tab.frameScripts.clear()
        tab.framesReady.clear()
    }

    /** For WebView builds without start-of-page scripts: widen the page as early as we can. */
    fun injectDesktopLate(wv: WebView, tab: BrowserTab) {
        if (!tab.desktopMode || WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        wv.evaluateJavascript(DESKTOP_SCRIPT, null)
    }

    private const val DESKTOP_SCRIPT = """(function(){
  var W='width=1280';
  function fix(m){ if(m&&m.getAttribute&&(m.getAttribute('name')||'').toLowerCase()==='viewport'&&m.getAttribute('content')!==W){ m.setAttribute('content',W); } }
  function all(){ var ms=document.getElementsByTagName('meta'); for(var i=0;i<ms.length;i++) fix(ms[i]); }
  try {
    new MutationObserver(function(rs){ rs.forEach(function(r){
      if(r.type==='attributes') fix(r.target);
      r.addedNodes&&r.addedNodes.forEach(function(n){ if(n.tagName==='META') fix(n); else if(n.getElementsByTagName) { var ms=n.getElementsByTagName('meta'); for(var i=0;i<ms.length;i++) fix(ms[i]); } });
    }); }).observe(document,{childList:true,subtree:true,attributes:true,attributeFilter:['content','name']});
  } catch(e) {}
  all();
  try { Object.defineProperty(Navigator.prototype,'platform',{get:function(){return 'Win32';},configurable:true}); } catch(e) {}
  try { Object.defineProperty(Navigator.prototype,'maxTouchPoints',{get:function(){return 0;},configurable:true}); } catch(e) {}
})();"""

    /** (Re)installs the start-of-page script when Shields' lists or switches change. */
    fun applyPageScript(wv: WebView, tab: BrowserTab, controller: BrowserController) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        val version = controller.shields.scriptVersion
        if (tab.scriptVersion == version) return
        runCatching { tab.scriptHandler?.remove() }
        tab.scriptHandler = runCatching {
            WebViewCompat.addDocumentStartJavaScript(wv, controller.shields.documentStartScript(talksBack), setOf("*"))
        }.getOrNull()
        tab.scriptVersion = version
    }

    /** For WebView builds without start-of-page scripts: run it as early as we can instead. */
    fun injectLate(wv: WebView, controller: BrowserController) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        wv.evaluateJavascript(controller.shields.documentStartScript(talksBack), null)
    }
}
