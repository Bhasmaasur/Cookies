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
            host.matches(WORDPRESS_PROXY) -> path.trimStart('/').takeIf { '.' in it.substringBefore('/') && '/' in it }?.let { "https://$it" }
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
        val rest = path.trimStart('/').split('/').drop(1).dropWhile { IMGPROXY_OPTION.matches(it) && !it.startsWith("http") }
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

    // ------------------------------------------------------------------ without the size limit

    private val SHOPIFY = Regex("_(?:\\d{1,4}x\\d{0,4}|x\\d{1,4})(?:_crop_[a-z]+)?(?:@[23]x)?(?=\\.[a-z]{3,4}$)", RegexOption.IGNORE_CASE)
    private val AMAZON = Regex("\\._[^/]+_(?=\\.[a-z]{3,4}$)", RegexOption.IGNORE_CASE)
    private val MAGENTO = Regex("/cache/(?:\\d+/[a-z_]+/(?:\\d*x\\d*/)?)?[0-9a-f]{32}/")
    private val WORDPRESS = Regex("-\\d{2,4}x\\d{2,4}(?=\\.(?:jpe?g|png|webp|gif)$)", RegexOption.IGNORE_CASE)
    private val WIDTHS = setOf("w", "width", "sw", "wid", "imwidth", "maxwidth", "max-w")
    private val SIZING = WIDTHS + setOf("h", "height", "sh", "sm", "hei", "aio", "tr", "fit", "crop", "optimize", "quality", "q", "auto", "format", "fm", "dpr", "pad_color")
    /** An address that vouches for every part of itself: changed, it opens nothing. */
    private val SIGNED = setOf("s", "sig", "sign", "signature", "hash", "token", "hmac", "policy", "expires", "oh", "x-amz-signature", "x-goog-signature")
    private val whole = object : LinkedHashMap<String, String>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > 3000
    }

    /**
     * Shops keep the picture as it was uploaded and make smaller ones on request: "…/saree.jpg?width=460". This is the
     * address without that request, or null when [url] doesn't ask for a size. Whether the picture is really there shows
     * when it's opened (see BrowserController.saveGrabs); if not, the one that was asked for is still known.
     */
    fun whole(url: String): String? {
        synchronized(whole) { whole[url]?.let { return it.ifEmpty { null } } }
        val full = runCatching { unsized(url) }.getOrNull()?.takeIf { it != url }
        synchronized(whole) { whole[url] = full.orEmpty() }
        return full
    }

    private fun unsized(url: String): String? {
        if (!url.startsWith("http", ignoreCase = true)) return null
        val host = url.substringAfter("://").substringBefore('/').substringBefore('?').lowercase(Locale.ROOT)
        val bare = url.substringBefore('#')
        var path = bare.substringBefore('?')
        val query = bare.substringAfter('?', "").split('&').filter { it.isNotEmpty() }
        val names = query.mapTo(HashSet()) { it.substringBefore('=').lowercase(Locale.ROOT) }
        if (names.any { it in SIGNED }) return null
        val imageKit = host.endsWith("imagekit.io")
        if (imageKit) path = path.replace(IMAGEKIT_SIZE, "")
        path = when {
            host == "cdn.shopify.com" || "/cdn/shop/" in path -> path.replace(SHOPIFY, "")
            host.endsWith("media-amazon.com") || host.endsWith("ssl-images-amazon.com") -> path.replace(AMAZON, "")
            "/cache/" in path -> path.replace(MAGENTO, "/")
            "/wp-content/uploads/" in path -> path.replace(WORDPRESS, "")
            else -> path
        }
        // Only where a size is asked for: "q" or "format" alone may well mean something else.
        val sized = query.any { it.substringBefore('=').lowercase(Locale.ROOT) in WIDTHS && it.substringAfter('=', "").toIntOrNull() != null } ||
            query.any { it.startsWith("tr=") && IMAGEKIT_ASKS.containsMatchIn(it.substringAfter('=')) }
        val left = if (sized) query.filterNot { it.substringBefore('=').lowercase(Locale.ROOT) in SIZING } else query
        return path + (if (left.isEmpty()) "" else "?" + left.joinToString("&"))
    }

    /** The fullest address known for the picture at [url]: what every small copy of it has in common. */
    fun fullest(url: String): String = (of(url) ?: url).let { whole(it) ?: it }

    /**
     * [items] with the originals of the small copies among them. Each is shown by its copy: a site's own server isn't
     * contacted for an original until you open or download it.
     */
    fun added(items: List<GrabItem>): List<GrabItem> {
        val there = items.mapTo(HashSet()) { Grabber.key(it.url) }
        val out = ArrayList<GrabItem>(items.size + 16)
        for (item in items) {
            out += item
            if (item.kind != GrabKind.IMAGE) continue
            val shown = if (item.original) item.poster else item.url
            val named = if (item.original) item.url else of(item.url)
            // At least as big as the smaller one the page named, if it said how big that is.
            whole(named ?: item.url)?.let { u ->
                if (there.add(Grabber.key(u))) out += GrabItem(u, GrabKind.IMAGE, if (item.original) item.width else 0, if (item.original) item.height else 0, label = item.label, poster = shown, original = true)
            }
            if (!item.original && named != null && there.add(Grabber.key(named))) out += GrabItem(named, GrabKind.IMAGE, label = item.label, poster = item.url, original = true)
        }
        return out
    }

    /** [items] without what isn't there ([gone]), and without shrunken originals while the whole one may be had. */
    fun worthwhile(items: List<GrabItem>, gone: Set<String>): List<GrabItem> {
        if (items.none { it.original }) return if (gone.isEmpty()) items else items.filter { it.url !in gone }
        val there = items.mapNotNullTo(HashSet()) { i -> i.url.takeIf { i.original && it !in gone } }
        return items.filter { it.url !in gone && !(it.original && whole(it.url)?.let { w -> w in there } == true) }
    }

    // Patterns, made once: these functions run for every address on a page.
    private val WORDPRESS_PROXY = Regex("i[0-3]\\.wp\\.com")
    private val IMGPROXY_OPTION = Regex("^[a-z_]{1,24}:.*")
    private val IMAGEKIT_SIZE = Regex("/tr:[^/]+")
    private val IMAGEKIT_ASKS = Regex("(?:^|,|:)[wh]-\\d")
}
