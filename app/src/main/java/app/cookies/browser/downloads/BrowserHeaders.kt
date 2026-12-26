package app.cookies.browser.downloads

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import java.util.Locale

/**
 * The headers Chrome sends when you tap a link to a file. A download that arrives without them
 * (no Accept, no languages, no client hints, no Sec-Fetch) looks like a script, and sites that
 * guard their files against scripts refuse it, sometimes with codes of their own such as 517.
 */
object BrowserHeaders {
    /** Chrome's Accept for opening a link. */
    const val NAVIGATE_ACCEPT =
        "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,image/apng,*/*;q=0.8,application/signed-exchange;v=b3;q=0.7"

    private val PLAIN_PICTURE = Regex("^[^?#]*\\.(jpe?g|png|gif)(?:[?#].*)?$", RegexOption.IGNORE_CASE)

    /**
     * Whether [url] names a JPG, PNG or GIF. Many shops answer such an address with a WEBP or AVIF made from it when
     * told those are welcome: saved, that's a second-hand copy which not every app opens. So they aren't mentioned.
     */
    fun isPlainPicture(url: String): Boolean = PLAIN_PICTURE.matches(url)

    /** What to accept for saving [url]. */
    fun accept(url: String): String = if (isPlainPicture(url)) NAVIGATE_ACCEPT.replace("image/avif,image/webp,", "") else NAVIGATE_ACCEPT

    /** The phone's languages as Chrome lists them: "en-IN,en;q=0.9,hi;q=0.8". */
    fun acceptLanguage(locales: List<Locale>): String {
        val tags = LinkedHashSet<String>()
        for (l in locales) {
            val tag = l.toLanguageTag().takeIf { it.isNotBlank() && it != "und" } ?: continue
            tags.add(tag)
            l.language.takeIf { it.isNotBlank() }?.let { tags.add(it) }
        }
        if (tags.isEmpty()) tags.add("en-US").also { tags.add("en") }
        return tags.take(8).mapIndexed { i, t -> if (i == 0) t else "$t;q=${"%.1f".format(Locale.ROOT, maxOf(0.1, 1.0 - i * 0.1))}" }
            .joinToString(",")
    }

    /** sec-ch-ua and friends, from the brands the browser's pages see. */
    fun clientHints(brands: List<Pair<String, String>>, mobile: Boolean, platform: String): Map<String, String> {
        if (brands.isEmpty()) return emptyMap()
        return mapOf(
            "sec-ch-ua" to brands.joinToString(", ") { (b, v) -> "\"${b.replace("\"", "")}\";v=\"${v.replace("\"", "")}\"" },
            "sec-ch-ua-mobile" to if (mobile) "?1" else "?0",
            "sec-ch-ua-platform" to "\"${platform.replace("\"", "")}\"",
        )
    }

    /** Brands for a user agent when the browser's own list isn't known: Chromium of the same version. */
    fun brandsFromUserAgent(userAgent: String): List<Pair<String, String>> {
        val major = Regex("Chrome/(\\d+)").find(userAgent)?.groupValues?.get(1) ?: return emptyList()
        return listOf("Chromium" to major, "Not_A Brand" to "24")
    }

    /**
     * Everything a tapped link to a file carries, besides cookies (WebViewCookieJar) and the user
     * agent. [stream]: pieces of a video stream, which the page fetches itself rather than opens.
     */
    fun forDownload(userAgent: String, locales: List<Locale>, brands: List<Pair<String, String>>, stream: Boolean, url: String = ""): Map<String, String> {
        val desktop = "Windows NT" in userAgent || "Macintosh" in userAgent || "X11;" in userAgent
        val hints = clientHints(brands.ifEmpty { brandsFromUserAgent(userAgent) }, !desktop, if (desktop) "Windows" else "Android")
        return buildMap {
            put("Accept", if (stream) "*/*" else accept(url))
            put("Accept-Language", acceptLanguage(locales))
            putAll(hints)
            if (stream) {
                put("Sec-Fetch-Dest", "empty"); put("Sec-Fetch-Mode", "cors")
            } else {
                put("Upgrade-Insecure-Requests", "1")
                put("Sec-Fetch-Dest", "document"); put("Sec-Fetch-Mode", "navigate"); put("Sec-Fetch-User", "?1")
            }
        }
    }

    /** How the page that linked to [target] relates to it, as Sec-Fetch-Site says it. */
    fun site(referer: String?, target: HttpUrl): String {
        val from = referer?.toHttpUrlOrNull() ?: return "none"
        if (from.scheme == target.scheme && from.host == target.host && from.port == target.port) return "same-origin"
        val a = from.topPrivateDomain() ?: from.host
        val b = target.topPrivateDomain() ?: target.host
        return if (a == b && from.scheme == target.scheme) "same-site" else "cross-site"
    }

    /** Sets Sec-Fetch-Site for every hop of a redirect, as Chrome does (a file server elsewhere is "cross-site"). */
    object SiteInterceptor : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val req = chain.request()
            if (req.header("Sec-Fetch-Mode") == null) return chain.proceed(req)
            return chain.proceed(req.newBuilder().header("Sec-Fetch-Site", site(req.header("Referer"), req.url)).build())
        }
    }
}
