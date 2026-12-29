package app.cookies.browser.shields

import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

/**
 * What a blocked request gets back. Normally it fails as a network error, as in Brave and uBlock
 * Origin, so the page (and ad-block tests) see it as blocked, unless a rule in the lists names a
 * harmless stand-in for it (uBO's `redirect=`).
 *
 * Failed requests are also how sites notice an ad blocker. On a site known to check (see
 * [ShieldsManager.isQuiet]) blocked requests therefore look as if they worked: a script that does
 * nothing or the stand-in it's known for ([StandIns]), a blank picture, an empty answer the page may
 * read. Nothing is fetched from the ad network either way.
 */
object Stealth {
    private val GIF = byteArrayOf(
        0x47, 0x49, 0x46, 0x38, 0x39, 0x61, 0x01, 0x00, 0x01, 0x00, 0x80.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00,
        0x00, 0x00, 0x00, 0x21, 0xF9.toByte(), 0x04, 0x01, 0x00, 0x00, 0x00, 0x00, 0x2C, 0x00, 0x00, 0x00, 0x00,
        0x01, 0x00, 0x01, 0x00, 0x00, 0x02, 0x02, 0x44, 0x01, 0x00, 0x3B,
    )
    private const val JS = "application/javascript"
    private const val BLANK_PAGE = "<!DOCTYPE html><html><head></head><body></body></html>"

    /** A stand-in: its content type and bytes. */
    internal class Stand(val mime: String, val body: ByteArray)
    private fun js(code: String) = Stand(JS, code.toByteArray())

    /** uBO's redirect resources, by the names its rules use. Null: unknown, or "none" (just block it). */
    internal fun resource(name: String): Stand? {
        val n = name.lowercase()
        return when {
            n == "none" -> null
            n.startsWith("googlesyndication") -> js(StandIns.ADSBYGOOGLE)
            n.startsWith("googletagservices") -> js(StandIns.GPT)
            n.startsWith("google-analytics") || n.startsWith("googletagmanager") -> js(StandIns.ANALYTICS)
            n.startsWith("google-ima") -> js(StandIns.IMA)
            n.startsWith("fuckadblock") || n.startsWith("nofab") -> js(StandIns.NO_DETECTOR)
            n.startsWith("prebid-ads") || n.startsWith("adthrive_abd") || n.startsWith("nitropay_ads") -> js(StandIns.BAIT_FLAGS)
            n.startsWith("amazon_apstag") || n.startsWith("amazon-apstag") -> js(StandIns.APSTAG)
            n.startsWith("fingerprint") -> js(StandIns.FINGERPRINT)
            n == "doubleclick_instream_ad_status.js" -> js("window.google_ad_status=1;")
            n.startsWith("popads") -> js("(function(){try{delete window.PopAds;delete window.popns;Object.defineProperty(window,'PopAds',{value:{}});Object.defineProperty(window,'popns',{value:{}})}catch(e){}})();")
            n.endsWith(".gif") || n.endsWith(".png") -> Stand("image/gif", GIF)
            n == "noopframe" || n == "noop.html" -> Stand("text/html", BLANK_PAGE.toByteArray())
            n == "noop.css" -> Stand("text/css", ByteArray(0))
            n == "noop.json" || n == "noopjson" -> Stand("application/json", "{}".toByteArray())
            n.contains("vmap") -> Stand("application/xml", "<vmap:VMAP xmlns:vmap=\"http://www.iab.net/videosuite/vmap\" version=\"1.0\"></vmap:VMAP>".toByteArray())
            n.contains("vast") -> Stand("application/xml", "<VAST version=\"${if (n.contains("2")) "2.0" else "3.0"}\"></VAST>".toByteArray())
            n.contains("mp3") -> Stand("audio/mpeg", ByteArray(0))
            n.contains("mp4") -> Stand("video/mp4", ByteArray(0))
            n == "nooptext" || n == "noop.txt" || n == "empty" -> Stand("text/plain", ByteArray(0))
            n.endsWith(".js") || n.startsWith("noopjs") -> js(StandIns.NOOP)
            else -> null
        }
    }

    private val DETECTOR_FILE = Regex("(fuck|block|sniff)-?adblock(\\.min)?\\.js")

    /** The stand-in for a well-known ad script, by its address. */
    private fun surrogate(url: String): Stand? {
        val u = url.substringBefore('?').lowercase()
        val file = u.substringAfterLast('/')
        return when {
            file == "adsbygoogle.js" || u.contains("googlesyndication.com/pagead/js/") -> js(StandIns.ADSBYGOOGLE)
            file == "gpt.js" || u.contains("googletagservices.com/tag/js/") || u.contains("/pubads_impl") -> js(StandIns.GPT)
            file == "analytics.js" || file == "ga.js" || u.contains("googletagmanager.com/gtag/js") || u.contains("googletagmanager.com/gtm.js") -> js(StandIns.ANALYTICS)
            u.contains("imasdk.googleapis.com/js/sdkloader/") -> js(StandIns.IMA)
            u.contains("amazon-adsystem.com/") && file == "apstag.js" -> js(StandIns.APSTAG)
            DETECTOR_FILE.matches(file) -> js(StandIns.NO_DETECTOR)
            BAIT_FILE.matches(file) -> js(StandIns.BAIT_FLAGS)
            else -> null
        }
    }

    /** Files that exist only to be blocked: "ads.js", "adframe.js", "prebid-ads.js"… */
    private val BAIT_FILE = Regex("(ads?|advert(isement|ising|s)?|ad-?frame|ad-?server|prebid-?ads?|show-?ads?|banner-?ads?|dfp|pop-?ads?)([-_.]?\\d*)(\\.min)?\\.js")

    /** What a blocked [url] is answered with on a site that checks for ad blockers; null: it still fails. */
    internal fun quietAnswer(url: String, type: Int): Stand? = when (type) {
        ResourceType.IMAGE -> Stand("image/gif", GIF)
        ResourceType.STYLESHEET -> Stand("text/css", ByteArray(0))
        ResourceType.SUBDOCUMENT -> Stand("text/html", BLANK_PAGE.toByteArray())
        ResourceType.MEDIA, ResourceType.FONT -> null
        else -> surrogate(url) ?: js(StandIns.NOOP)
    }

    /**
     * The reply to a request Shields blocked: the stand-in the lists name for it ([redirect]), one
     * that looks as if it worked on a [quiet] site, else a network error.
     */
    fun response(request: WebResourceRequest, url: String, redirect: String? = null, quiet: Boolean = false): WebResourceResponse {
        fun header(name: String) = request.requestHeaders?.entries?.firstOrNull { it.key.equals(name, true) }?.value
        val stand = redirect?.let { resource(it) }
            ?: if (quiet) quietAnswer(url, ResourceType.infer(url, header("Accept")))
            else if (header("Sec-Fetch-Dest").equals("script", true)) surrogate(url) else null
        if (stand == null) return WebResourceResponse("text/plain", "utf-8", FailingStream)
        val headers = HashMap<String, String>()
        val origin = header("Origin")
        if (origin != null && origin != "null") {
            headers["Access-Control-Allow-Origin"] = origin
            headers["Access-Control-Allow-Credentials"] = "true"
        } else headers["Access-Control-Allow-Origin"] = "*"
        header("Access-Control-Request-Headers")?.let { headers["Access-Control-Allow-Headers"] = it }
        header("Access-Control-Request-Method")?.let { headers["Access-Control-Allow-Methods"] = it }
        headers["Cache-Control"] = "no-store"
        return WebResourceResponse(stand.mime, "utf-8", 200, "OK", headers, ByteArrayInputStream(stand.body))
    }

    /**
     * WebView checks a reply's size before it sends anything to the page; failing there makes the
     * request end in a network error (the page sees it fail), instead of an empty success.
     */
    private object FailingStream : java.io.InputStream() {
        override fun available(): Int = throw java.io.IOException("Blocked by Cookies Shields")
        override fun read(): Int = throw java.io.IOException("Blocked by Cookies Shields")
        override fun read(b: ByteArray, off: Int, len: Int): Int = throw java.io.IOException("Blocked by Cookies Shields")
    }
}
