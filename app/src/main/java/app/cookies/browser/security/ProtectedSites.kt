package app.cookies.browser.security

import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.data.Settings
import java.util.concurrent.ConcurrentHashMap

/**
 * Which sites get the extra protection: banks, payment, investing, tax and password services Cookies
 * knows, always; those it only recognises by their address, unless you say it's mistaken; and the ones you add.
 */
class ProtectedSites(private val settings: Settings) {
    private val guesses = ConcurrentHashMap<String, Boolean>()

    /** Any thread; asked for every page. */
    fun isProtected(host: String): Boolean {
        if (host.isEmpty()) return false
        val h = host.lowercase()
        if (isCertain(h)) return true
        if (settings.siteProtection.isNotEmpty()) settings.siteProtection[UrlUtils.site(h)]?.let { return it }
        if (guesses.size > 500) guesses.clear()
        return guesses.getOrPut(h) { SafeSites.isImportant(h) }
    }

    /** Known for what it is, not guessed from its address: nothing switches the protection off there. */
    fun isCertain(host: String): Boolean = SafeSites.hasCheckedEnding(host) || SafeSites.knownAt(host) != null

    fun set(host: String, on: Boolean) {
        val site = UrlUtils.site(host.lowercase())
        if (site.isEmpty()) return
        // Back to what Cookies would do by itself: nothing to remember.
        settings.setSiteProtection(site, on.takeIf { !isCertain(site) && it != SafeSites.isImportant(site) })
    }
}
