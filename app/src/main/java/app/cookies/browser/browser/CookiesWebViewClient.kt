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
            if (tab.webView === view) {
                tab.goingTo = uri.toString()
                // The page goes somewhere itself: what you had asked for before isn't where this leads.
                if (!request.isRedirect) tab.goingByYou = false
            }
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
                    if (tab.webView === view) tab.goingTo = https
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
        if (allowed == null) fallback?.let { controller.load(tab, it, byPage = true) }
        else controller.openExternal(allowed, gesture, fallback, tab)
    }

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        if (tab.webView === view) { tab.openUrl = url; tab.goingTo = null; tab.goingByYou = false }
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
        // WebView also says so of an address that never became a page (the answer was a file, or nothing at all): the page
        // before is still open, and nothing that's noted of a page counts for that address.
        if (tab.webView === view && tab.goingTo != null && tab.openUrl.isNotEmpty() && url != tab.openUrl) {
            if (UrlUtils.sameAddress(url, tab.goingTo!!)) controller.stayedOn(tab)
            tab.settingOff = false
            tab.loading = false
            tab.progress = 1f
            return
        }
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
        // (The page before may finish while the tab is already on its way to the next one.)
        if (tab.goingTo == null || tab.openUrl.isEmpty()) tab.settingOff = false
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
        if (tab.webView === view) {
            tab.openUrl = url
            // (A page can change its own address while the tab is already on its way to another one.)
            if (tab.goingTo?.let { UrlUtils.sameAddress(it, url) } == true) tab.goingTo = null
        }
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
        if (error.url == tab.url || UrlUtils.host(error.url) == tab.pageHost || tab.goingTo?.let { UrlUtils.sameAddress(it, error.url) } == true) {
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
<body><svg width="72" height="72" viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg"><defs><linearGradient id="s" x1=".2" y1="0" x2=".8" y2="1"><stop stop-color="#cdeeff"/><stop offset=".5" stop-color="#8ccbf5"/><stop offset="1" stop-color="#4c9ae0"/></linearGradient></defs><rect width="24" height="24" rx="6.4" fill="url(#s)"/><path fill="#fff" fill-rule="evenodd" transform="translate(3.4 3.5) scale(.716)" d="${app.cookies.browser.ui.icons.LOGO_PATH}"/></svg><h1>Cookies stopped this page</h1><p><b>$safe</b> $why</p>
<p>$otherwise</p>
<button onclick="history.back()">Go back</button></body></html>"""
    }


    internal companion object {
        const val REDDIT_REFUSED = "(function(){var t=document.body?document.body.innerText:'';" +
            "return t.length<1500&&/blocked (by network security|due to a network policy)/i.test(t);})()"
    }
}
