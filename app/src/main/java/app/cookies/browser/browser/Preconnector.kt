package app.cookies.browser.browser

/**
 * Opens the connection to a site (address lookup, TCP and TLS) a moment before the page is asked
 * for, as Chrome does: to your search engine when you start typing, to the site a link leads to the
 * moment your finger touches it. On mobile networks that's a few hundred milliseconds less wait.
 * Nothing is sent to the site but the connection itself: no address, no cookies.
 *
 * Never with Tor on (connections must go through Tor), never to a site Shields blocks, never to the
 * page's own site (already connected), and only once a minute per site, six per page at most.
 */
class Preconnector(
    /** Opens the connection, in the given private or normal profile. */
    private val connect: (origin: String, private: Boolean) -> Unit,
    private val torOn: () -> Boolean,
    /** Whether Shields blocks this host as a page (ad and tracker domains). */
    private val blocked: (host: String) -> Boolean,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val recent = LinkedHashMap<String, Long>()
    private var pageKey = ""
    private var forPage = 0

    /** Returns true if a connection was opened to [url]'s site. [fromPage]: the page the link is on. */
    @Synchronized fun warm(url: String, private: Boolean, fromPage: String? = null): Boolean {
        if (torOn()) return false
        val origin = originOf(url) ?: return false
        val host = origin.substringAfter("://").substringBefore(':')
        if (!canWarm(host)) return false
        if (fromPage != null) {
            if (originOf(fromPage) == origin) return false
            if (fromPage != pageKey) { pageKey = fromPage; forPage = 0 }
            if (forPage >= 6) return false
        }
        val t = now()
        val key = (if (private) "p:" else "") + origin
        recent[key]?.let { if (t - it < 60_000) return false }
        if (blocked(host)) return false
        recent[key] = t
        while (recent.size > 64) recent.remove(recent.keys.first())
        if (fromPage != null) forPage++
        runCatching { connect(origin, private) }
        return true
    }

    companion object {
        fun originOf(url: String): String? {
            val u = runCatching { java.net.URI(url.trim()) }.getOrNull() ?: return null
            val scheme = u.scheme?.lowercase() ?: return null
            if (scheme != "https" && scheme != "http") return null
            val host = u.host?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
            val port = if (u.port > 0 && !(scheme == "https" && u.port == 443) && !(scheme == "http" && u.port == 80)) ":${u.port}" else ""
            return "$scheme://$host$port"
        }

        internal fun canWarm(host: String) = !UrlUtils.isOnion(host) && !isLocal(host)

        private val localV4 = Regex("""^(?:(?:0|10|127)\.|169\.254\.|192\.168\.|172\.(?:1[6-9]|2\d|3[01])\.)""")
        private fun isLocal(host: String): Boolean {
            val h = host.trimEnd('.')
            return h.isEmpty() || ':' in h || h.startsWith('[') || '.' !in h ||
                h.endsWith(".local") || h.endsWith(".localhost") || localV4.containsMatchIn(h)
        }
    }
}
