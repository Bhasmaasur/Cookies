package app.cookies.browser.security

import app.cookies.browser.browser.UrlUtils

/**
 * This phone and the network at home: the router, printers, cameras, and apps that listen on the phone itself. A web page
 * has no business there. Some look anyway: to break into a router with its factory password, to see what you have, or to
 * hand your name to an app on the same phone.
 */
object HomeNet {
    private val v4 = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")

    fun isHome(host: String): Boolean {
        val h = host.lowercase().trimEnd('.').removePrefix("[").removeSuffix("]")
        if (h.isEmpty()) return false
        if (h == "localhost" || listOf(".localhost", ".local", ".lan", ".internal", ".home.arpa", ".home").any { h.endsWith(it) }) return true
        val m = v4.find(h.removePrefix("::ffff:"))
        if (m != null) {
            val (a, b) = m.destructured.let { it.component1().toInt() to it.component2().toInt() }
            return a == 0 || a == 127 || a == 10 || a == 192 && b == 168 || a == 172 && b in 16..31 || a == 169 && b == 254 || a == 100 && b in 64..127
        }
        if (':' in h) return h == "::" || h == "::1" || h.startsWith("fc") || h.startsWith("fd") || Regex("^fe[89ab]").containsMatchIn(h) || h.startsWith("::ffff:")
        return false
    }

    /** Whether [pageHost]'s page may ask for something from [host]. [trusted]: sites whose service needs it (a hardware wallet, an ID card reader). */
    fun allows(pageHost: String, host: String, trusted: Set<String> = emptySet()): Boolean {
        if (!isHome(host) || pageHost.isEmpty() || isHome(pageHost)) return true
        val site = UrlUtils.site(pageHost)
        return site in trusted || pageHost in trusted
    }

    /** The sites in Brave's list for this (assets/filters/brave-localhost.txt, MPL-2.0). */
    fun trusted(text: String): Set<String> = text.lineSequence().map { it.substringBefore('#').trim().lowercase() }.filter { it.isNotEmpty() }.toHashSet()
}
