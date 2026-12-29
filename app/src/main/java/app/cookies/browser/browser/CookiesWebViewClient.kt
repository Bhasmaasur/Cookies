package app.cookies.browser.browser

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import app.cookies.browser.BrowserController
import app.cookies.browser.media.MediaCandidate
import app.cookies.browser.media.MediaDetector
import app.cookies.browser.security.Borders
import app.cookies.browser.shields.ResourceType
import java.io.ByteArrayInputStream
import java.net.URISyntaxException

class CookiesWebViewClient(
    private val tab: BrowserTab,
    private val controller: BrowserController,
) : WebViewClient() {
    private val main = Handler(Looper.getMainLooper())

    // Pages like ad-block tests fire hundreds of blocked requests a second. Counting each one on
    // the main thread redrew the toolbar hundreds of times and could freeze the app, so blocks are
    // added up and shown at most four times a second.
    private val pendingBlocked = java.util.concurrent.atomic.AtomicInteger()
    private val flushBlocked = Runnable {
        val n = pendingBlocked.getAndSet(0)
        if (n > 0) { tab.blocked += n; shields.onBlocked(n) }
    }
    private fun noteBlocked(host: String) {
        // (A page that makes up a new name for every request doesn't fill the phone with them.)
        if (tab.blockedFrom.size < 400) tab.blockedFrom.merge(app.cookies.browser.shields.Domains.registrable(host.lowercase()), 1, Int::plus)
        if (pendingBlocked.getAndIncrement() == 0) main.postDelayed(flushBlocked, 250)
    }
    private val shields get() = controller.shields
    private val settings get() = controller.settings

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val uri = request.url
        if (request.isForMainFrame && tab.popupCheck != null && !controller.checkPopup(tab, uri.toString())) return true
        if (request.isForMainFrame && !request.isRedirect && (uri.scheme == "https" || uri.scheme == "http") &&
            controller.blocksRedirect(tab, view, uri.toString(), request.hasGesture())) return true
        if (request.isForMainFrame && (uri.scheme == "https" || uri.scheme == "http") && request.method.equals("GET", true)) {
            // A page sending you into your own network by itself (a router's settings), or a tracker's link.
            if (!request.hasGesture() && !request.isRedirect && shields.blocksHome(uri.host.orEmpty(), tab.pageHost)) {
                controller.showMessage("${tab.pageHost.removePrefix("www.")} tried to open something on your own network. Cookies stopped it")
                return true
            }
            if (controller.opensCleaned(tab, uri.toString())) return true
        }
        // An address that imitates your bank's: asked about before anything of it loads.
        if (request.isForMainFrame && controller.safety.stops(tab, uri.toString())) return true
        if (request.isForMainFrame && (uri.scheme == "https" || uri.scheme == "http")) {
            WebViewFactory.prepareSite(view, tab, controller, uri.toString())
            if (!request.isRedirect && request.method.equals("GET", true)) tab.navStart = uri.toString() to android.os.SystemClock.elapsedRealtime()
        }
        return when (uri.scheme?.lowercase()) {
            "http" -> {
                if (!request.isForMainFrame) return false
                val url = uri.toString()
                val host = uri.host ?: ""
                if (controller.upgrades(tab, url)) {
                    // A site redirecting us from https back to http has no working HTTPS.
                    if (request.isRedirect && tab.upgradedFrom != null && UrlUtils.host(tab.upgradedFrom!!) == host) {
                        controller.safety.noSecureWay(tab, url, badCertificate = false, bySite = true)
                        return true
                    }
                    tab.upgradedFrom = url
                    val https = UrlUtils.upgrade(url)
                    view.loadUrl(https)
                    controller.watchUpgrade(tab, https)
                    shields.onUpgrade()
                    true
                } else false
            }
            "https", "about", "data", "blob", "javascript" -> false
            "intent" -> { handleIntentScheme(uri.toString(), request.hasGesture()); true }
            "file", "content" -> true // pages may never open local files
            else -> {
                Borders.outgoing(Intent(Intent.ACTION_VIEW, uri), controller.app.packageName)?.let { controller.openExternal(it, request.hasGesture()) }
                true
            }
        }
    }

    private fun handleIntentScheme(url: String, gesture: Boolean) {
        val intent = try { Intent.parseUri(url, Intent.URI_INTENT_SCHEME) } catch (e: URISyntaxException) { return }
        val fallback = intent.getStringExtra("browser_fallback_url")
            ?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
        // Pages may only reach apps through a browsable intent with no hard-coded target.
        val allowed = Borders.outgoing(intent, controller.app.packageName)
        if (allowed == null) fallback?.let { controller.load(tab, it) }
        else controller.openExternal(allowed, gesture, fallback, tab)
    }

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        if (tab.popupCheck != null && !controller.checkPopup(tab, url)) return
        // Reached without asking first (a form, a script): stopped before it's drawn.
        if (tab.error?.warning == null && controller.safety.stops(tab, url)) { view.stopLoading(); return }
        val host = UrlUtils.host(url)
        // Back or Forward to a site with another choice about scripts than the one you were on: opened again the right way.
        if (url.startsWith("http") && view.settings.javaScriptEnabled == settings.scriptsBlocked(host)) {
            view.settings.javaScriptEnabled = !settings.scriptsBlocked(host)
            main.post { if (tab.webView === view) view.reload() }
        }
        val cameFrom = tab.pageHost
        // Counted and collected anew for every page. Its address says nothing about that: one opened from the
        // address bar or a bookmark was already set as the tab's, and kept the last page's numbers and videos.
        tab.blocked = 0
        tab.blockedFrom.clear()
        tab.readable = false
        tab.media.clear()
        tab.innerScrolledDown = false
        tab.pageKeepsPull = false
        tab.sniffedImages.clear()
        tab.onScreen = null
        tab.onScreenInFrame = null
        // A new page: whatever the last one played has stopped with it.
        controller.mediaGone(tab)
        // WebView starts a page once the site has answered (it reports the address after redirects):
        // an address moved to HTTPS that got this far works.
        if (host == tab.upgradeWaitingFor && url.startsWith("https://")) controller.upgradeAnswered(tab)
        tab.url = url
        tab.pageHost = host
        tab.shieldsActive = shields.isOn(host)
        tab.loading = true
        tab.settingOff = false
        if (!tab.retrying) tab.error = null
        tab.favicon = favicon
        if (url.startsWith("https://") && tab.upgradedFrom != null && UrlUtils.host(tab.upgradedFrom!!) != host) tab.upgradedFrom = null
        controller.onPageStarted(tab, cameFrom)
    }

    override fun onReceivedHttpAuthRequest(view: WebView, handler: android.webkit.HttpAuthHandler, host: String, realm: String) {
        if (tab.webView !== view) { handler.cancel(); return }
        controller.passwords.onHttpAuth(tab, view, handler, host, realm)
    }

    override fun onPageCommitVisible(view: WebView, url: String) {
        if (url != "about:blank") tab.painted = true
        // The new page is being drawn: an address moved to HTTPS has answered.
        if (UrlUtils.host(url) == tab.upgradeWaitingFor) controller.upgradeAnswered(tab)
    }

    override fun onPageFinished(view: WebView, url: String) {
        if (tab.webView === view && tab.retrying && !tab.failedSinceLoad) {
            // Tried again by itself, and this time it loaded.
            tab.retrying = false
            tab.error = null
        }
        if (tab.webView === view && tab.error == null && url.startsWith("http")) {
            controller.onPageLoaded(tab, url)
            controller.tools.look(tab)
            controller.accounts.onPage(tab, view, url)
            if (settings.blockAnnoyances && PublicInstagram.applies(url) && shields.isOn(UrlUtils.host(url))) {
                view.evaluateJavascript(PublicInstagram.SCRIPT, null)
            }
        }
        tab.loading = false
        tab.settingOff = false
        tab.progress = 1f
        tab.canGoBack = view.canGoBack()
        tab.canGoForward = view.canGoForward()
        if (!view.title.isNullOrBlank()) tab.title = view.title!!
        // The steps of signing in (five or six pages for "Continue with Google") aren't places you'd
        // go back to: opening one again later only fails.
        // Nor is a single picture you held in the Grabber for a closer look.
        if (tab.error == null && !tab.isPrivate && !UrlUtils.isSignInStep(url) && tab.returnToGrabber == null)
            controller.history.record(controller.safety.remembered(url), controller.safety.rememberedTitle(url, tab.title))
        if (tab.webView === view) controller.passwords.onPageFinished(tab, view)
        checkRefusal(view, url)
        // Reddit's own page saying it turned you away (its browser check looks like any other page,
        // and may come with the same error code, so only the words count).
        if (tab.webView === view && tab.error == null && UrlUtils.isReddit(url)) view.evaluateJavascript(REDDIT_REFUSED) {
            if (it == "true" && tab.webView === view && UrlUtils.isReddit(tab.url)) controller.onRedditRefused(tab)
        }
    }

    override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
        val moved = url != tab.url
        tab.url = url
        tab.canGoBack = view.canGoBack()
        tab.canGoForward = view.canGoForward()
        // (An app of a site that shows another article without loading a page: asked again.)
        if (moved) { tab.readable = false; if (!tab.loading) main.postDelayed({ if (tab.url == url && tab.webView === view) controller.tools.look(tab) }, 1_500) }
        // Web apps (Proton, Tuta) move from their sign-in to the inbox without loading a new page.
        if (moved && !tab.loading && tab.webView === view && tab.error == null) controller.accounts.onPage(tab, view, url)
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
        if (!request.isForMainFrame) return
        pageFailed(view, request.url, error.description?.toString() ?: "")
    }

    override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
        if (request.isForMainFrame && tab.webView === view) tab.refusal = request.url.toString() to response.statusCode
    }

    /** The site answered with an error and nothing to show for it: WebView puts up a grey page of its own then, without a word to the app. */
    private fun checkRefusal(view: WebView, url: String) {
        val (at, code) = tab.refusal ?: return
        tab.refusal = null
        if (tab.webView !== view || tab.error != null || UrlUtils.host(at) != UrlUtils.host(url)) return
        view.evaluateJavascript("location.href.indexOf('chrome-error:')===0") { grey ->
            if (grey != "true" || tab.webView !== view || tab.error != null || tab.url != url) return@evaluateJavascript
            val (title, detail) = NetErrors.refusal(code)
            tab.failedSinceLoad = true
            tab.error = PageError(title, detail, url)
        }
    }

    /** The page itself (not one of its files) failed to load, with WebView's [desc] ("net::ERR_…"). */
    internal fun pageFailed(view: WebView, failedUri: Uri, desc: String) {
        val failed = failedUri.toString()
        val kind = NetErrors.kindOf(desc)
        // A load that was replaced by another (a second tap, a redirect, a download) didn't fail:
        // showing an error page for it covered the page that did load.
        if (kind == NetErrors.Kind.IGNORE) return
        // Cookies already says what's wrong with it.
        if (tab.error?.warning != null && UrlUtils.host(tab.error!!.url) == failedUri.host) return
        tab.failedSinceLoad = true
        tab.retrying = false
        val original = tab.upgradedFrom
        if (original != null && UrlUtils.host(original) == failedUri.host && failed.startsWith("https://")) {
            controller.upgradeAnswered(tab)
            tab.upgradedFrom = null
            // Nothing answers on the encrypted side (and the phone is online, the name exists): ask before going without.
            if (controller.isOnline() && NetErrors.noEncryption(desc)) {
                controller.safety.noSecureWay(tab, original, badCertificate = false)
                return
            }
        }
        val offline = !controller.isOnline()
        val auto = !settings.useTor && controller.autoReload.onFailed(tab.id, failed, kind)
        val (title, detail) = when {
            settings.useTor && (desc.contains("SOCKS") || desc.contains("PROXY") || desc.contains("TUNNEL")) ->
                "Can't reach this site through Tor" to "The site may be offline, or the address may be wrong. Onion addresses change when a site moves."
            offline && auto -> "You're offline" to "This page opens by itself as soon as your phone is connected again."
            desc.contains("NAME_NOT_RESOLVED") || desc.contains("INTERNET_DISCONNECTED") ->
                "Can't reach this page" to "Check your connection, or the address may be mistyped."
            desc.contains("TIMED_OUT") -> "This page took too long" to "The site isn't answering right now."
            desc.contains("CONNECTION_REFUSED") -> "The site refused to connect" to "It may be down or blocking this connection."
            kind == NetErrors.Kind.BLIP -> "The connection dropped" to "Your phone's connection changed while the page was loading."
            else -> "This page didn't load" to desc.removePrefix("net::").replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
        }
        tab.error = PageError(title, detail, failed, autoRetry = auto, offline = offline && auto)
    }

    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
        handler.cancel() // Never proceed over a broken certificate.
        val original = tab.upgradedFrom
        if (original != null && UrlUtils.host(original) == UrlUtils.host(error.url)) {
            controller.safety.noSecureWay(tab, original, badCertificate = true)
            return
        }
        if (error.url == tab.url || UrlUtils.host(error.url) == tab.pageHost) {
            val name = UrlUtils.displayHost(error.url)
            val why = when {
                error.hasError(SslError.SSL_UNTRUSTED) -> "its certificate comes from someone your phone doesn\u2019t trust. Someone may be getting in between you and the site, " +
                    "which happens on hostile Wi-Fi. Try mobile data or another network"
                error.hasError(SslError.SSL_IDMISMATCH) -> "the certificate belongs to another site. This may not be $name at all"
                error.hasError(SslError.SSL_EXPIRED) || error.hasError(SslError.SSL_NOTYETVALID) || error.hasError(SslError.SSL_DATE_INVALID) ->
                    "its certificate is out of date. Check that your phone\u2019s date is right; if it is, the site has to fix this"
                else -> "there\u2019s something wrong with its certificate"
            }
            tab.error = PageError(
                "Connection not private", "Cookies stopped before anything was sent to $name: $why.",
                error.url, warning = SiteWarning(SiteWarning.Kind.CERTIFICATE, retry = true),
            )
        }
    }

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        if (request.isForMainFrame) {
            val u = request.url
            val h = u.host ?: return null
            if (u.scheme?.startsWith("http") != true) return null
            // A form or a script sending you to your bank without encryption: never leaves the phone.
            if (u.scheme == "http" && controller.safety.mustBeSecure(h))
                return WebResourceResponse("text/html", "utf-8", ByteArrayInputStream(blockedPage(h, "must open over an encrypted connection, and this address isn\u2019t.", "").toByteArray()))
            if (!shields.readyForNavigation()) {
                return WebResourceResponse("text/html", "utf-8", ByteArrayInputStream(blockedPage(h,
                    "could not be checked because the local protection list isn’t ready.",
                    "Wait a moment and reload. If this continues, restart Cookies.").toByteArray()))
            }
            // Known scam, phishing and malware pages don't open at all.
            if (shields.blocksPage(u.toString(), h)) {
                noteBlocked(h)
                return WebResourceResponse("text/html", "utf-8", ByteArrayInputStream(blockedPage(h,
                    "is on a list of known phishing, scam and malware sites. Pages like this steal passwords, cards and codes, or install harmful apps.",
                    "If you\u2019re certain it\u2019s a mistake: go back, tap the shield and turn Shields off for this site.").toByteArray()))
            }
            return null
        }
        val url = request.url.toString()
        if (!url.startsWith("http")) return null
        val host = request.url.host ?: return null
        val pageHost = tab.pageHost
        tab.upgradeWaitingFor?.let { waiting ->
            // A file asked for by the new page (it sends its own address as the Referer): the site answered over HTTPS.
            val ref = request.requestHeaders.entries.firstOrNull { it.key.equals("Referer", true) }?.value
            if (ref != null && UrlUtils.host(ref) == waiting) main.post { controller.upgradeAnswered(tab) }
        }

        if (tab.shieldsActive && shields.blocksHome(host, pageHost)) {
            noteBlocked(host)
            return app.cookies.browser.shields.Stealth.response(request, url)
        }
        if (tab.shieldsActive && (shields.isThreat(host) || shields.shouldBlock(url, host, pageHost, request.requestHeaders["Accept"], method = request.method))) {
            noteBlocked(host)
            val redirect = shields.redirectFor(url, host, pageHost, request.requestHeaders["Accept"])
            return app.cookies.browser.shields.Stealth.response(request, url, redirect, quiet = shields.isQuiet(pageHost))
        }
        // What a bank's page shows is no business of the Grabber's.
        if (controller.safety.isProtected(pageHost)) return null
        if (tab.shieldsActive && request.requestHeaders["Accept"]?.startsWith("text/html") == true) WebViewFactory.prepareFrame(view, tab, controller, request.url, pageHost)
        val kind = MediaDetector.classify(url)
        if (kind != null) {
            val ref = request.requestHeaders.entries.firstOrNull { it.key.equals("Referer", true) }?.value
            main.post { tab.addMedia(MediaCandidate(url, kind, tab.title, tab.url, ref?.takeIf { it.startsWith("http") })) }
        } else if (ResourceType.infer(url, request.requestHeaders["Accept"]) == ResourceType.IMAGE) {
            main.post { tab.addImage(url) }
        }
        return null
    }

    override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
        // Handled right here, on the main thread: the dead view must leave the screen before the
        // next frame draws it (posting this for later could still draw it once).
        val crashed = runCatching { detail.didCrash() }.getOrDefault(true)
        runCatching { controller.onRendererGone(tab, view, crashed) }
            .onFailure { (view.parent as? android.view.ViewGroup)?.removeView(view) }
        return true
    }

    private fun blockedPage(host: String, why: String, otherwise: String): String {
        val safe = host.replace(Regex("[^a-zA-Z0-9.-]"), "")
        return """<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><title>Blocked</title>
<style>body{font-family:sans-serif;margin:0;padding:48px 28px;background:#111;color:#eee;line-height:1.5}h1{font-weight:500;font-size:24px}
p{color:#aaa}b{color:#fff}button{margin-top:18px;padding:12px 22px;border-radius:24px;border:1px solid #444;background:#222;color:#fff;font-size:15px}</style></head>
<body><svg width="72" height="72" viewBox="26 26 56 56" xmlns="http://www.w3.org/2000/svg"><rect x="26" y="26" width="56" height="56" rx="17" fill="#000" stroke="#333" stroke-width="1"/><path fill="#fff" fill-rule="evenodd" d="M76.04,54.00 L76.03,54.58 L76.01,55.15 L75.97,55.73 L75.92,56.30 L75.85,56.88 L75.77,57.45 L75.67,58.02 L75.56,58.58 L75.43,59.15 L75.29,59.70 L75.13,60.26 L74.96,60.81 L74.78,61.36 L74.58,61.90 L74.36,62.43 L74.14,62.97 L73.89,63.49 L73.64,64.01 L73.37,64.52 L73.09,65.02 L72.79,65.52 L72.49,66.00 L72.17,66.48 L71.83,66.96 L71.49,67.42 L71.13,67.87 L70.76,68.31 L70.38,68.75 L69.99,69.17 L69.59,69.59 L69.17,69.99 L68.75,70.38 L68.31,70.76 L67.87,71.13 L67.42,71.49 L66.96,71.83 L66.48,72.17 L66.00,72.49 L65.52,72.79 L65.02,73.09 L64.52,73.37 L64.01,73.64 L63.49,73.89 L62.97,74.14 L62.43,74.36 L61.90,74.58 L61.36,74.78 L60.81,74.96 L60.26,75.13 L59.70,75.29 L59.15,75.43 L58.58,75.56 L58.02,75.67 L57.45,75.77 L56.88,75.85 L56.30,75.92 L55.73,75.97 L55.15,76.01 L54.58,76.03 L54.00,76.04 L53.42,76.03 L52.85,76.01 L52.27,75.97 L51.70,75.92 L51.12,75.85 L50.55,75.77 L49.98,75.67 L49.42,75.56 L48.85,75.43 L48.30,75.29 L47.74,75.13 L47.19,74.96 L46.64,74.78 L46.10,74.58 L45.57,74.36 L45.03,74.14 L44.51,73.89 L43.99,73.64 L43.48,73.37 L42.98,73.09 L42.48,72.79 L42.00,72.49 L41.52,72.17 L41.04,71.83 L40.58,71.49 L40.13,71.13 L39.69,70.76 L39.25,70.38 L38.83,69.99 L38.41,69.59 L38.01,69.17 L37.62,68.75 L37.24,68.31 L36.87,67.87 L36.51,67.42 L36.17,66.96 L35.83,66.48 L35.51,66.00 L35.21,65.52 L34.91,65.02 L34.63,64.52 L34.36,64.01 L34.11,63.49 L33.86,62.97 L33.64,62.43 L33.42,61.90 L33.22,61.36 L33.04,60.81 L32.87,60.26 L32.71,59.70 L32.57,59.15 L32.44,58.58 L32.33,58.02 L32.23,57.45 L32.15,56.88 L32.08,56.30 L32.03,55.73 L31.99,55.15 L31.97,54.58 L31.96,54.00 L31.97,53.42 L31.99,52.85 L32.03,52.27 L32.08,51.70 L32.15,51.12 L32.23,50.55 L32.33,49.98 L32.44,49.42 L32.57,48.85 L32.71,48.30 L32.87,47.74 L33.04,47.19 L33.22,46.64 L33.42,46.10 L33.64,45.57 L33.86,45.03 L34.11,44.51 L34.36,43.99 L34.63,43.48 L34.91,42.98 L35.21,42.48 L35.51,42.00 L35.83,41.52 L36.17,41.04 L36.51,40.58 L36.87,40.13 L37.24,39.69 L37.62,39.25 L38.01,38.83 L38.41,38.41 L38.83,38.01 L39.25,37.62 L39.69,37.24 L40.13,36.87 L40.58,36.51 L41.04,36.17 L41.52,35.83 L42.00,35.51 L42.48,35.21 L42.98,34.91 L43.48,34.63 L43.99,34.36 L44.51,34.11 L45.03,33.86 L45.57,33.64 L46.10,33.42 L46.64,33.22 L47.19,33.04 L47.74,32.87 L48.30,32.71 L48.85,32.57 L49.42,32.44 L49.98,32.33 L50.55,32.23 L51.12,32.15 L51.70,32.08 L52.27,32.03 L52.85,31.99 L53.42,31.97 L54.00,31.96 L54.58,31.97 L55.15,31.99 L55.73,32.03 L56.30,32.08 L56.81,32.64 L57.25,33.45 L57.70,34.03 L58.15,34.48 L58.60,34.83 L59.06,35.12 L59.52,35.35 L60.00,35.53 L60.49,35.67 L61.00,35.75 L61.54,35.79 L62.12,35.77 L62.74,35.67 L63.45,35.46 L63.79,35.97 L63.86,36.92 L64.00,37.69 L64.17,38.33 L64.37,38.90 L64.60,39.41 L64.84,39.88 L65.09,40.31 L65.36,40.70 L65.64,41.08 L65.93,41.42 L66.25,41.75 L66.58,42.07 L66.92,42.36 L67.30,42.64 L67.69,42.91 L68.12,43.16 L68.59,43.40 L69.10,43.63 L69.67,43.83 L70.31,44.00 L71.08,44.14 L72.03,44.21 L72.54,44.55 L72.33,45.26 L72.23,45.88 L72.21,46.46 L72.25,47.00 L72.33,47.51 L72.47,48.00 L72.65,48.48 L72.88,48.94 L73.17,49.40 L73.52,49.85 L73.97,50.30 L74.55,50.75 L75.36,51.19 L75.92,51.70 L75.97,52.27 L76.01,52.85 L76.03,53.42 Z M41.51,44.55 A3.044,3.044 0 1,0 47.60,44.55 A3.044,3.044 0 1,0 41.51,44.55 Z M54.63,41.40 A2.519,2.519 0 1,0 59.67,41.40 A2.519,2.519 0 1,0 54.63,41.40 Z M38.26,59.25 A3.149,3.149 0 1,0 44.55,59.25 A3.149,3.149 0 1,0 38.26,59.25 Z M54.84,61.35 A3.359,3.359 0 1,0 61.56,61.35 A3.359,3.359 0 1,0 54.84,61.35 Z M64.08,55.05 A2.519,2.519 0 1,0 69.11,55.05 A2.519,2.519 0 1,0 64.08,55.05 Z M49.59,52.95 A2.309,2.309 0 1,0 54.21,52.95 A2.309,2.309 0 1,0 49.59,52.95 Z M48.23,68.69 A2.624,2.624 0 1,0 53.48,68.69 A2.624,2.624 0 1,0 48.23,68.69 Z"/></svg><h1>Cookies stopped this page</h1><p><b>$safe</b> $why</p>
<p>$otherwise</p>
<button onclick="history.back()">Go back</button></body></html>"""
    }


    internal companion object {
        const val REDDIT_REFUSED = "(function(){var t=document.body?document.body.innerText:'';" +
            "return t.length<1500&&/blocked (by network security|due to a network policy)/i.test(t);})()"
    }
}
