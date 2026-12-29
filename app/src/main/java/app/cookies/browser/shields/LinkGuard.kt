package app.cookies.browser.shields

import app.cookies.browser.browser.UrlUtils
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder

/**
 * Where a link really goes. Links between sites carry codes that say who tapped them (fbclid, gclid, igshid…), or lead
 * through a tracker that notes you passed before it sends you on. The codes are taken off, and the stop is skipped.
 *
 * What to take off and which stops to skip come from the lists Brave publishes for this (github.com/brave/adblock-lists,
 * MPL-2.0): assets/filters/brave-query-filter.json and brave-debounce.json.
 */
class LinkGuard(queryFilter: String, debounce: String) {

    // Which addresses a rule is for, as in "*://*.example.com/path*".
    internal class Pattern(text: String) {
        private val scheme = text.substringBefore("://")
        private val host = text.substringAfter("://").substringBefore('/').lowercase()
        private val path = Regex(
            ("/" + text.substringAfter("://").substringAfter('/', "")).split('*').joinToString(".*") { Regex.escape(it) },
            RegexOption.DOT_MATCHES_ALL,
        )

        fun matches(url: String): Boolean {
            val s = url.substringBefore("://", "").lowercase()
            if (s != "https" && s != "http" || scheme != "*" && scheme != s) return false
            val rest = url.substringAfter("://")
            val end = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }.let { if (it < 0) rest.length else it }
            val h = rest.substring(0, end).substringAfterLast('@').substringBefore(':').lowercase()
            val right = when {
                host == "*" -> true
                host.startsWith("*.") -> h == host.substring(2) || h.endsWith(host.substring(1))
                else -> h == host
            }
            return right && path.matches(rest.substring(end).substringBefore('#').let { if (it.startsWith("/")) it else "/$it" })
        }
    }

    private class Codes(val on: List<Pattern>, val off: List<Pattern>, val names: Set<String>)
    private class Stop(val on: List<Pattern>, val off: List<Pattern>, val steps: List<String>, val param: String, val scheme: String?, val template: String?)

    private val codes: List<Codes> = read(queryFilter) { o -> Codes(o.patterns("include"), o.patterns("exclude"), o.getJSONArray("params").strings().toSet()) }
    private val stops: List<Stop> = read(debounce) { o ->
        if (o.getString("param").startsWith("brave_testing") || "brave.software" in o.optString("include")) null
        else Stop(
            o.patterns("include"), o.patterns("exclude"), o.getString("action").split(','), o.getString("param"),
            o.optString("prepend_scheme").ifEmpty { null }, o.optString("redirect_url_template").ifEmpty { null },
        )
    }

    /** [url] without the codes that only say who you are; the same text when there are none. */
    fun clean(url: String): String {
        val q = url.indexOf('?')
        val hash = url.indexOf('#').let { if (it < 0) url.length else it }
        if (q < 0 || q > hash || url.length > MAX) return url
        val names = HashSet<String>()
        for (c in codes) if (c.on.any { it.matches(url) } && c.off.none { it.matches(url) }) names += c.names
        val parts = url.substring(q + 1, hash).split('&')
        val kept = parts.filter { it.substringBefore('=') !in names }
        if (kept.size == parts.size) return url
        return url.substring(0, q) + (if (kept.isEmpty()) "" else "?" + kept.joinToString("&")) + url.substring(hash)
    }

    /** Where the tracker at [url] would send you, or null when it isn't one, or doesn't say. */
    fun skip(url: String): String? {
        if (url.length > MAX) return null
        val from = url.toHttpUrlOrNull() ?: return null
        for (s in stops) {
            if (s.on.none { it.matches(url) } || s.off.any { it.matches(url) }) continue
            val to = runCatching { destination(s, url, from) }.getOrNull() ?: continue
            val there = to.toHttpUrlOrNull() ?: continue
            // To another site only, and never with a name and password in the address.
            if (there.username.isNotEmpty() || there.password.isNotEmpty() || UrlUtils.sameSite(from.host, there.host)) continue
            return to
        }
        return null
    }

    private fun destination(s: Stop, url: String, from: okhttp3.HttpUrl): String? {
        var value = when (s.steps.last()) {
            "redirect" -> from.queryParameter(s.param)
            "regex-path" -> Regex(s.param).find(from.encodedPath)?.groupValues?.drop(1)?.takeIf { it.isNotEmpty() }?.joinToString("")
                ?.let { got -> URLDecoder.decode(got.replace("+", "%2B"), "UTF-8") + if ('?' !in got && from.encodedQuery != null && "ampproject" in from.host) "?" + from.encodedQuery else "" }
            "regex-path-template" -> {
                val m = Regex(s.param).find(from.encodedPath) ?: return null
                var t = s.template ?: return null
                m.groupValues.forEachIndexed { i, g -> if (i > 0) t = t.replace("$$i", g) }
                t
            }
            else -> null
        } ?: return null
        if ("base64" in s.steps) value = String(java.util.Base64.getDecoder().decode(value.replace('-', '+').replace('_', '/').let { it + "=".repeat((4 - it.length % 4) % 4) }))
        if (value.startsWith("https://", true) || value.startsWith("http://", true)) return value
        return s.scheme?.let { "$it://$value" }
    }

    /**
     * Where to go instead of [url] on the way from [from] (the host of the page with the link, empty when it was typed,
     * pasted or sent by another app). The same text when there's nothing to change. Within one site nothing is: those
     * codes are its own, and some sites count on them.
     */
    fun instead(url: String, from: String): String {
        val host = UrlUtils.host(url)
        if (host.isEmpty() || UrlUtils.isSignInUrl(url)) return url
        // The filter lists' own rules name the very pages that only pass you on, so these count within a site too.
        val passed = passOn(url)
        if (from.isNotEmpty() && UrlUtils.sameSite(from, UrlUtils.host(passed))) return passed
        var now = passed
        // A tracker can lead to another one.
        for (i in 0 until 4) now = skip(now) ?: break
        return clean(now)
    }

    /** The filter lists' `$urlskip` rules for an address (see [FilterEngine.skipsFor]). */
    var rules: (url: String, host: String) -> List<String> = { _, _ -> emptyList() }

    /** Follows the `$urlskip` rules from [url]: link shorteners and "you're leaving this site" pages that say where they lead. */
    private fun passOn(url: String): String {
        if (url.length > MAX) return url
        var now = url
        for (i in 0 until 4) {
            val to = rules(now, UrlUtils.host(now)).firstNotNullOfOrNull { follow(it, now) } ?: break
            if (to == now) break
            now = to
        }
        return now
    }

    companion object {
        /**
         * Where [steps] lead from [url], uBlock Origin's way: "?to" is that part of the address, "&1" the first part's name, "#"
         * what's behind it, "/…/" what the expression's first group finds; "-base64" and the like read what was found so far.
         * Null when a step finds nothing, or what's found isn't an address.
         */
        fun follow(steps: String, url: String): String? = runCatching {
            var now = url
            for (step in steps.split(' ').filter { it.isNotEmpty() }) now = when {
                step == "#" -> now.substringAfter('#', "")
                step[0] == '&' -> now.toHttpUrlOrNull()?.let { u -> u.queryParameterName(step.drop(1).toInt() - 1) } ?: return null
                step[0] == '?' -> now.toHttpUrlOrNull()?.queryParameter(step.drop(1))?.replace(" ", "%20") ?: return null
                step == "+https" -> "https://" + now.replaceFirst(Regex("^https?://"), "")
                step == "-base64" || step == "-safebase64" -> unpacked(now)
                step == "-uricomponent" -> URLDecoder.decode(now.replace("+", "%2B"), "UTF-8")
                step == "-blocked" -> now
                step[0] == '/' && step.length > 2 -> Regex(step.substring(1, step.length - 1)).find(now)?.groupValues?.getOrNull(1) ?: return null
                else -> return null
            }
            val there = now.toHttpUrlOrNull() ?: return null
            now.takeIf { there.username.isEmpty() && there.password.isEmpty() }
        }.getOrNull()

        private fun unpacked(text: String): String =
            String(java.util.Base64.getDecoder().decode(text.replace('-', '+').replace('_', '/').trimEnd('=').let { it + "=".repeat((4 - it.length % 4) % 4) }))


        private const val MAX = 16_384

        private fun <T : Any> read(text: String, one: (JSONObject) -> T?): List<T> = runCatching {
            val a = JSONArray(text)
            (0 until a.length()).mapNotNull { i -> runCatching { one(a.getJSONObject(i)) }.getOrNull() }
        }.getOrDefault(emptyList())

        private fun JSONArray.strings() = (0 until length()).map { getString(it) }
        private fun JSONObject.patterns(name: String) = optJSONArray(name)?.strings().orEmpty().map { Pattern(it) }

        fun open(context: android.content.Context): LinkGuard {
            fun text(name: String) = runCatching { context.assets.open("filters/$name").bufferedReader().use { it.readText() } }.getOrDefault("[]")
            return LinkGuard(text("brave-query-filter.json"), text("brave-debounce.json"))
        }
    }
}
