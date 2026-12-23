package app.cookies.browser.security

import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.cookies.browser.BrowserController
import app.cookies.browser.Screen
import app.cookies.browser.Sheet
import app.cookies.browser.browser.BrowserTab
import app.cookies.browser.browser.PageError
import app.cookies.browser.browser.SiteWarning
import app.cookies.browser.browser.UrlUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Keeps banking and other important sites safe in Cookies: only over a connection nobody can read or
 * change, never on a fake copy of the site without a warning, with nothing of the page left behind on
 * the phone or showing to other apps. Also the lock on Cookies itself.
 */
class SafetyGuard(private val controller: BrowserController) {
    private val settings get() = controller.settings
    private val activity get() = controller.activity
    val sites get() = controller.shields.protectedSites

    fun isProtected(host: String): Boolean = sites.isProtected(host)

    /** You chose "Open anyway" for these, until Cookies closes. */
    private val trustedForNow = HashSet<String>()

    // ------------------------------------------------------------ fake sites

    /**
     * Called before a page opens: true when it must not (yet), because its address imitates a bank's, a
     * payment service's or a site you have a password for. The page's place shows the warning.
     */
    fun stops(tab: BrowserTab, url: String): Boolean {
        if (!settings.warnLookalikes || !url.startsWith("http")) return false
        val host = UrlUtils.host(url)
        if (host.isEmpty() || UrlUtils.site(host) in trustedForNow) return false
        val fake = SafeSites.lookalike(host)
        val real = fake?.realDomain ?: SafeSites.looksLikeOneOf(host, controller.passwords.store.logins.map { it.host }) ?: return false
        val name = fake?.real ?: real
        show(
            tab, PageError(
                "This may not be $name",
                (if (fake != null) "$name\u2019s own address is $real. This one is different: " else "You have a password saved for $real. This address only looks like it: ") +
                    "fake sites copy a real one to take your password, card or codes. Don\u2019t type any of them here.",
                url, warning = SiteWarning(SiteWarning.Kind.LOOKALIKE, real = "https://$real/", proceed = "Open it anyway"),
            ),
        )
        return true
    }

    // ------------------------------------------------- connections others can read

    /** Whether [host] must open encrypted or not at all. */
    fun mustBeSecure(host: String): Boolean = isProtected(host)

    /** Whether [host]'s pages may open without encryption, because you said so (see [SiteWarning.Kind.INSECURE]). */
    fun mayBePlain(tab: BrowserTab, host: String): Boolean = !mustBeSecure(host) && (host in tab.httpOnlyHosts || settings.httpAllowed(host))

    /** Whether a server answers on [host]'s encrypted port at all (tests replace this). */
    internal var answersSecurely: suspend (String) -> Boolean = { host ->
        withContext(Dispatchers.IO) {
            runCatching { java.net.Socket().use { it.connect(java.net.InetSocketAddress(host, 443), 5_000) }; true }.getOrDefault(false)
        }
    }

    /**
     * [plainUrl] (http://) didn't open over HTTPS. It used to open without encryption, silently: on a
     * shared or hostile Wi-Fi, anyone could bring that about and then read and change the page. Now you're
     * asked; and never for a protected site, or one that has worked encrypted before.
     */
    fun noSecureWay(tab: BrowserTab, plainUrl: String, badCertificate: Boolean, /** The site itself sent you to its plain address. */ bySite: Boolean = false) {
        val host = UrlUtils.host(plainUrl)
        val name = UrlUtils.displayHost(plainUrl)
        val before = !bySite && controller.history.openedSecurely(host)
        val strict = mustBeSecure(host) || before
        val detail = when {
            mustBeSecure(host) -> "$name must open over an encrypted connection, and that didn\u2019t work here. " +
                "Someone on this network may be getting in between. Try again on mobile data or another Wi-Fi."
            before -> "$name opened encrypted before, but not now. Someone on this network may be getting in between, or the site has a problem. " +
                "Try again on mobile data or another Wi-Fi."
            badCertificate -> "$name can\u2019t prove that it\u2019s the real site. You can open it without encryption, but others on the network " +
                "could see and change everything on it. Don\u2019t type passwords or card numbers there."
            else -> "$name has no encrypted connection. Others on the network could see and change everything on it. " +
                "Don\u2019t type passwords or card numbers there."
        }
        show(
            tab, PageError(
                if (strict) "Can\u2019t connect securely" else "This site isn\u2019t secure", detail, plainUrl,
                warning = SiteWarning(if (badCertificate) SiteWarning.Kind.CERTIFICATE else SiteWarning.Kind.INSECURE, proceed = if (strict) null else "Open it anyway", retry = strict),
            ),
        )
    }

    private fun show(tab: BrowserTab, error: PageError) {
        controller.upgradeAnswered(tab)
        tab.upgradedFrom = null
        tab.retrying = false
        tab.loading = false
        tab.showingHome = false
        tab.url = error.url
        tab.pageHost = UrlUtils.host(error.url)
        tab.error = error
        controller.updateSecureWindow()
    }

    /** What you tapped on a warning. */
    enum class Answer { BACK, REAL, RETRY, PROCEED }

    fun answer(tab: BrowserTab, a: Answer) {
        val e = tab.error ?: return
        val w = e.warning ?: return
        val host = UrlUtils.host(e.url)
        when (a) {
            Answer.BACK -> leave(tab)
            Answer.REAL -> w.real?.let { controller.load(tab, it) }
            Answer.RETRY -> { tab.error = null; controller.load(tab, e.url) }
            Answer.PROCEED -> {
                if (w.proceed == null) return
                if (w.kind == SiteWarning.Kind.LOOKALIKE) trustedForNow.add(UrlUtils.site(host))
                else { tab.httpOnlyHosts.add(host); if (!tab.isPrivate) settings.allowHttp(host) }
                tab.error = null
                controller.load(tab, e.url)
            }
        }
    }

    /** Away from a warning: to the page it came from, which is still there, or out of the tab. */
    fun leave(tab: BrowserTab) {
        val warned = tab.error?.url?.let(UrlUtils::host).orEmpty()
        val wv = tab.webView
        val at = wv?.url?.takeIf { it.startsWith("http") && UrlUtils.host(it) != warned }
        tab.error = null
        when {
            at != null -> { tab.url = at; tab.pageHost = UrlUtils.host(at); tab.title = wv.title.orEmpty() }
            wv != null && wv.canGoBack() -> wv.goBack()
            tab in controller.windows || tab.openerId != null -> controller.closeTab(tab)
            else -> controller.showHome(tab)
        }
        controller.updateSecureWindow()
    }

    // --------------------------------------------------------- nothing left behind

    /** What the history and the saved tabs keep of [url]: a protected site's start page, never the page itself (addresses can carry account numbers and sessions). */
    fun remembered(url: String): String {
        val u = Uri.parse(url)
        val host = UrlUtils.host(url)
        return if (isProtected(host)) "${u.scheme}://$host/" else url
    }

    fun rememberedTitle(url: String, title: String): String {
        val host = UrlUtils.host(url)
        return if (isProtected(host)) SafeSites.knownAt(host)?.name ?: UrlUtils.displayHost(url) else title
    }

    // ----------------------------------------------------------- out of others' sight

    /** The page in front is a protected one. */
    val protectedInFront: Boolean get() = controller.front?.let { !it.showingHome && isProtected(UrlUtils.host(it.url)) } == true && controller.topScreen == null

    private val passwordsShowing get() = Screen.PASSWORDS in controller.screens || controller.sheet is Sheet.SavePassword

    /** No screenshots, screen recording or picture in the recent apps. */
    val screenSecret: Boolean
        get() = controller.front?.isPrivate == true || passwordsShowing || locked || (protectedInFront && settings.blockScreenshots)

    /** Other apps' windows may not lie over Cookies (Android 12 and later): a fake keypad over a bank's page can't. */
    val nothingOnTop: Boolean get() = protectedInFront || passwordsShowing || locked

    private var applied: Triple<Boolean, Boolean, Boolean>? = null

    fun apply(resumed: Boolean) {
        val w = activity.window
        // Before Android 13 the picture in the recent apps can only be kept out by taking no pictures at all.
        val hide = settings.appLock || protectedInFront
        val secret = screenSecret || (hide && !resumed && Build.VERSION.SDK_INT < 33)
        // Asked at every page and tab: only a change is passed on (each one has Android lay the window out again).
        val now = Triple(secret, hide, nothingOnTop)
        if (now == applied) return
        applied = now
        runCatching {
            if (secret) w.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else w.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        if (Build.VERSION.SDK_INT >= 33) runCatching { activity.setRecentsScreenshotEnabled(!hide) }
        if (Build.VERSION.SDK_INT >= 31) runCatching { w.setHideOverlayWindows(now.third) }
    }

    // --------------------------------------------------------------------- lock

    /** Cookies waits for your fingerprint, face or screen lock. */
    var locked by mutableStateOf(settings.appLock && controller.hasScreenLock())
        private set
    private var leftAt = 0L

    fun onStop() { leftAt = SystemClock.elapsedRealtime() }

    /** Counts up when the lock screen should ask by itself: once each time you come to it. */
    var asks by mutableStateOf(0)
        private set

    fun onStart() {
        if (locked) { asks++; return }
        if (!settings.appLock || leftAt == 0L) return
        if (SystemClock.elapsedRealtime() - leftAt > LOCK_AFTER_MS && controller.hasScreenLock()) {
            // Nothing half open waits on top of the lock (sheets are windows of their own).
            controller.sheet = null
            controller.editingAddress = false
            locked = true
            controller.updateSecureWindow()
        }
    }

    fun unlock() {
        if (!locked) return
        // The screen lock was taken off the phone since: there's nothing to ask for.
        if (!controller.hasScreenLock()) { opened(); return }
        controller.askScreenLock("Unlock Cookies") { opened() }
    }

    private fun opened() { locked = false; controller.updateSecureWindow() }

    /** Turning the lock on or off, after the same question. */
    fun setAppLock(on: Boolean) {
        if (on && !controller.hasScreenLock()) { controller.showMessage("Set a screen lock on your phone first (Settings \u203a Security)"); return }
        val go = { settings.appLock = on; controller.updateSecureWindow() }
        if (controller.hasScreenLock()) controller.askScreenLock(if (on) "Lock Cookies" else "Turn off the lock") { go() } else go()
    }

    companion object {
        /** Away for less than this (a code from a message, a share sheet) and Cookies is still open when you're back. */
        const val LOCK_AFTER_MS = 60_000L
        /** How long "Open it anyway" counts for a site without encryption. */
        const val PLAIN_DAYS = 15
    }
}
