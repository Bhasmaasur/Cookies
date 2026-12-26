package app.cookies.browser.grabber

import java.net.URI
import java.net.URLDecoder
import java.util.Base64
import java.util.Locale

/**
 * Search engines and many sites don't show a picture itself but a small copy made by a server of theirs, and
 * the address of that copy says which picture it was made from. Reading it gives the original in full size.
 * Nothing is asked of anyone: it's all in the address.
 */
object GrabOriginals {
    // The Grabber groups again with every size it learns: an address is read once.
    private val memo = object : LinkedHashMap<String, String>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > 3000
    }

    /** The original behind [url], or null when the address doesn't name one. */
    fun of(url: String): String? {
        synchronized(memo) { memo[url]?.let { return it.ifEmpty { null } } }
        val full = read(url)
        synchronized(memo) { memo[url] = full.orEmpty() }
        return full
    }

    private fun read(url: String): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        val path = uri.rawPath.orEmpty()
        val found = when {
            // Brave Search, and every other site that uses imgproxy: /signature/rs:fit:500:0/g:ce/aHR0cHM6Ly9…
            IMGPROXY.containsMatchIn(path) -> imgproxy(path)
            host == "external-content.duckduckgo.com" || host.endsWith("proxy.duckduckgo.com") -> param(uri, "u")
            host == "wsrv.nl" || host == "images.weserv.nl" -> param(uri, "url")?.let { if (it.startsWith("http")) it else "https://" + it.removePrefix("ssl:").removePrefix("//") }
            host.matches(Regex("i[0-3]\\.wp\\.com")) -> path.trimStart('/').takeIf { '.' in it.substringBefore('/') && '/' in it }?.let { "https://$it" }
            path.endsWith("/_next/image") || path.endsWith("/_vercel/image") || path == "/_image" -> (param(uri, "url") ?: param(uri, "href"))?.let { join(uri, it) }
            "/cdn-cgi/image/" in path -> path.substringAfter("/cdn-cgi/image/").substringAfter('/', "").takeIf { it.isNotEmpty() }?.let { join(uri, if (it.startsWith("http")) decode(it) else "/$it") }
            // Cloudinary and Substack: /image/fetch/w_600,c_limit/https%3A%2F%2F…
            "/image/fetch/" in path -> path.indexOf("http", path.indexOf("/image/fetch/") + 13).takeIf { it > 0 }?.let { decode(path.substring(it)) }
            else -> null
        } ?: return null
        val clean = found.trim()
        if (isPreview(clean)) return null
        return clean.takeIf { it != url && it.length <= 4_000 && WEB.matches(it) && runCatching { URI(it).host != null }.getOrDefault(false) }
    }

    /** DuckDuckGo passes on Bing's own small copy: that's no original either. */
    private fun isPreview(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        return (host.endsWith(".bing.net") || host.endsWith("bing.com")) && uri.rawPath.orEmpty().startsWith("/th") || host.startsWith("encrypted-tbn") && host.endsWith(".gstatic.com")
    }

    private val WEB = Regex("https?://[^\\s/\"<>\\\\]+/[^\\s\"<>\\\\]*", RegexOption.IGNORE_CASE)
    private val IMGPROXY = Regex("^/[A-Za-z0-9_-]{6,}/(?:[a-z_]{1,24}:[^/]*/)+[A-Za-z0-9+/_=.%:@-]+$")

    private fun imgproxy(path: String): String? {
        val rest = path.trimStart('/').split('/').drop(1).dropWhile { Regex("^[a-z_]{1,24}:.*").matches(it) && !it.startsWith("http") }
        if (rest.isEmpty()) return null
        if (rest[0] == "plain") return decode(rest.drop(1).joinToString("/")).substringBeforeLast('@').takeIf { it.isNotEmpty() }
        // The address in base64, cut into pieces of sixteen.
        val code = rest.joinToString("").substringBefore('.')
        return runCatching { String(Base64.getUrlDecoder().decode(code.trimEnd('=').replace('+', '-').replace('/', '_')), Charsets.UTF_8) }.getOrNull()
    }

    private fun param(uri: URI, name: String): String? =
        uri.rawQuery?.split('&')?.firstOrNull { it.startsWith("$name=") }?.substringAfter('=')?.let(::decode)?.takeIf { it.isNotBlank() }

    private fun decode(s: String): String = runCatching { URLDecoder.decode(s.replace("+", "%2B"), "UTF-8") }.getOrDefault(s)

    private fun join(base: URI, ref: String): String? = runCatching { base.resolve(ref.replace(" ", "%20")).toString() }.getOrNull()

    /**
     * [items] with the originals of the small copies among them. Each is shown by its copy: a site's own server isn't
     * contacted for an original until you open or download it.
     */
    fun added(items: List<GrabItem>): List<GrabItem> {
        val there = items.mapTo(HashSet()) { Grabber.key(it.url) }
        val out = ArrayList<GrabItem>(items.size + 16)
        for (item in items) {
            out += item
            val full = (if (item.kind == GrabKind.IMAGE && !item.original) of(item.url) else null) ?: continue
            if (there.add(Grabber.key(full))) out += GrabItem(full, GrabKind.IMAGE, label = item.label, poster = item.url, original = true)
        }
        return out
    }
}
