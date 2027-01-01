package app.cookies.browser.downloads

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/** What the jar needs from the browser's cookie store (Android's CookieManager in the app). */
interface CookieStore {
    /** The Cookie header the browser would send to [url], or null. */
    fun get(url: String): String?
    /** Stores one Set-Cookie value for [url]. */
    fun set(url: String, setCookie: String)
    /** The same cookies as [get], each as its site set it ("a=1; domain=.x.com; path=/; secure"); null when this phone's WebView can't tell. */
    fun whole(url: String): List<String>? = null
}

/** A WebView's own store: the normal one, or a private tab's. */
class WebCookies(private val jar: () -> android.webkit.CookieManager) : CookieStore {
    override fun get(url: String): String? = jar().getCookie(url)
    override fun set(url: String, setCookie: String) = jar().setCookie(url, setCookie)
    override fun whole(url: String): List<String>? = runCatching {
        if (!androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.GET_COOKIE_INFO)) null
        else androidx.webkit.CookieManagerCompat.getCookieInfo(jar(), url)
    }.getOrNull()
}

/**
 * Downloads and link checks use the browser's own cookies, the way the browser itself would:
 * each server in a redirect chain gets its own (a download that hops from the site to its file server
 * no longer carries the site's cookies there), and cookies set on the way (many download links set
 * one on the redirect and need it on the next hop) go back into the browser.
 */
class WebViewCookieJar(private val store: CookieStore) : CookieJar {

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val header = runCatching { store.get(url.toString()) }.getOrNull()?.takeIf { it.isNotBlank() } ?: return emptyList()
        return parse(header, url)
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        for (c in cookies) runCatching { store.set(url.toString(), c.toString()) }
    }

    companion object {
        /** "a=1; b=two" → cookies for [url]. Pairs OkHttp won't carry (odd characters) are skipped. */
        fun parse(header: String, url: HttpUrl): List<Cookie> = header.split(';').mapNotNull { part ->
            val p = part.trim()
            if (p.isEmpty()) return@mapNotNull null
            val name = p.substringBefore('=').trim()
            val value = if ('=' in p) p.substringAfter('=').trim() else ""
            if (name.isEmpty()) return@mapNotNull null
            runCatching { Cookie.Builder().name(name).value(value).hostOnlyDomain(url.host).path("/").build() }.getOrNull()
        }
    }
}
