package app.cookies.browser.security

import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.data.Settings
import java.util.concurrent.ConcurrentHashMap

/**
 * Which sites get the extra protection: banks, payment, investing, tax and password services Cookies
 * knows or recognises (see [SafeSites.isImportant]), the ones you add, and not the ones you take out.
 */
class ProtectedSites(private val settings: Settings) {
    private val guesses = ConcurrentHashMap<String, Boolean>()

    /** Any thread; asked for every page. */
    fun isProtected(host: String): Boolean {
        if (!settings.protectImportant || host.isEmpty()) return false
        val h = host.lowercase()
        if (settings.siteProtection.isNotEmpty()) settings.siteProtection[UrlUtils.site(h)]?.let { return it }
        if (guesses.size > 500) guesses.clear()
        return guesses.getOrPut(h) { SafeSites.isImportant(h) }
    }

    fun set(host: String, on: Boolean) {
        val site = UrlUtils.site(host.lowercase())
        if (site.isEmpty()) return
        // Back to what Cookies would do by itself: nothing to remember.
        settings.setSiteProtection(site, on.takeIf { it != SafeSites.isImportant(site) })
    }
}
