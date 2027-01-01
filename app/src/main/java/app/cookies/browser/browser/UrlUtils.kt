package app.cookies.browser.browser

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URLEncoder

/**
 * Search engines for the address bar. [deep] ones find what everyday engines miss; they're listed
 * apart in the picker, each with a line on what it's for.
 */
enum class SearchEngine(
    val label: String,
    val template: String,
    val home: String,
    val about: String = "",
    val deep: Boolean = false,
    /** Where this engine's own search suggestions come from (OpenSearch JSON); null when it has none. */
    val suggest: String? = null,
    /** False for one that only finds its own things (YouTube): for a single search, not to search with every time. */
    val usual: Boolean = true,
) {
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s", "duckduckgo.com", suggest = "https://duckduckgo.com/ac/?q=%s&type=list"),
    BRAVE("Brave Search", "https://search.brave.com/search?q=%s", "search.brave.com", suggest = "https://search.brave.com/api/suggest?q=%s"),
    STARTPAGE("Startpage", "https://www.startpage.com/do/search?q=%s", "startpage.com", suggest = "https://www.startpage.com/osuggestions?q=%s"),
    ECOSIA("Ecosia", "https://www.ecosia.org/search?q=%s", "ecosia.org", suggest = "https://ac.ecosia.org/autocomplete?q=%s&type=list"),
    GOOGLE("Google", "https://www.google.com/search?q=%s", "google.com", suggest = "https://www.google.com/complete/search?client=firefox&q=%s"),
    BING("Bing", "https://www.bing.com/search?q=%s", "bing.com", suggest = "https://www.bing.com/osjson.aspx?query=%s"),
    YANDEX("Yandex", "https://yandex.com/search/?text=%s", "yandex.com", suggest = "https://suggest.yandex.com/suggest-ff.cgi?part=%s"),
    YOUTUBE("YouTube", "https://www.youtube.com/results?search_query=%s", "youtube.com", usual = false),
    AHMIA("Ahmia", "https://ahmia.fi/search/?q=%s", "ahmia.fi",
        "Onion sites on the Tor network. Opening them needs Tor", deep = true),
    ARCHIVE("Internet Archive", "https://archive.org/search?query=%s", "archive.org",
        "Old and removed pages, books, films and software", deep = true),
    MARGINALIA("Marginalia", "https://marginalia-search.com/search?query=%s", "marginalia-search.com",
        "Small personal sites the big engines bury", deep = true);

    fun searchUrl(query: String): String = template.replace("%s", URLEncoder.encode(query, "UTF-8"))

    fun suggestUrl(query: String): String? = suggest?.replace("%s", URLEncoder.encode(query, "UTF-8"))

    private val base = template.substringBefore('?').toHttpUrlOrNull()!!
    private val param = template.substringAfter('?').substringBefore('=')

    private fun read(u: okhttp3.HttpUrl): String? {
        val host = u.host.removePrefix("www.").let { if (this == YOUTUBE) it.removePrefix("m.") else it }
        val mine = base.host.removePrefix("www.")
        // Google answers from your country's address (google.co.in).
        if (host != mine && !(this == GOOGLE && host.startsWith("google."))) return null
        if (u.encodedPath.trimEnd('/') != base.encodedPath.trimEnd('/')) return null
        return u.queryParameter(param)?.trim()?.takeIf { it.isNotEmpty() }
    }

    companion object {
        /** Those you can search with every time, in the order they're offered. */
        val choices: List<SearchEngine> = entries.filter { it.usual }

        /** All of them, in the order they have in the row above the keyboard (see ui/SearchRow). */
        val inRow: List<SearchEngine> = listOf(BRAVE, GOOGLE, YOUTUBE, DUCKDUCKGO).let { first -> first + entries.filter { it !in first } }

        /** What was searched for, when [url] is a results page of any of these engines. */
        fun queryOf(url: String): String? {
            if ('?' !in url) return null
            val u = url.toHttpUrlOrNull() ?: return null
            return entries.firstNotNullOfOrNull { it.read(u) }
        }
    }
}

/**
 * Search suggestions as you type, from the search engine you chose (never a different one), the
 * way Chrome and Brave offer them. Not in private tabs, not with Tor on, and not for addresses.
 */
object SearchSuggest {
    /** Reads OpenSearch suggestions (["query", ["one", "two"]]) and DuckDuckGo's [{"phrase": …}] form. */
    fun parse(body: String, limit: Int = 6): List<String> {
        val root = runCatching { org.json.JSONTokener(body.trim()).nextValue() }.getOrNull() ?: return emptyList()
        val out = LinkedHashSet<String>()
        when (root) {
            is org.json.JSONArray -> {
                val second = root.optJSONArray(1)
                if (second != null) {
                    for (i in 0 until second.length()) second.optString(i).trim().takeIf { it.isNotEmpty() }?.let { out.add(it) }
                } else {
                    for (i in 0 until root.length()) {
                        root.optJSONObject(i)?.optString("phrase")?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
                    }
                }
            }
            is org.json.JSONObject -> root.optJSONArray("suggestions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val v = arr.optJSONObject(i)?.optString("text") ?: arr.optString(i)
                    v?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add(it) }
                }
            }
        }
        return out.take(limit)
    }

    private val bareAddress = Regex("^([a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}(:\\d+)?(/.*)?$")
    private val longNumber = Regex("(\\d[ -]?){8,}")
    private val mailAddress = Regex("\\S+@\\S+")

    /** True when the text is worth sending as a search, not an address or something private-looking. */
    fun worthAsking(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty() || t.length > 120) return false
        if (t.contains("://") || t.startsWith("about:", true)) return false
        if (!t.contains(' ') && bareAddress.matches(t)) return false
        // Pasted or typed in the wrong place: a card, account or phone number, an email address, something
        // that looks like a password. What you search for goes to the search engine; this doesn't, as you type.
        if (longNumber.containsMatchIn(t) || mailAddress.containsMatchIn(t)) return false
        if (!t.contains(' ') && t.length >= 8 && t.any { it.isDigit() } && t.any { it.isLetter() } && t.any { !it.isLetterOrDigit() && it !in "-'._+#&" }) return false
        return true
    }
}

object UrlUtils {
    private val spaces = Regex("\\s+")
    private val bareIp = Regex("^(\\d{1,3}\\.){3}\\d{1,3}$")
    private val schemeRe = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")
    private val hostLike = Regex("^(localhost|\\[[0-9a-fA-F:]+]|(\\d{1,3}\\.){3}\\d{1,3}|([a-zA-Z0-9-]+\\.)+[a-zA-Z][a-zA-Z0-9-]{1,62})(:\\d{1,5})?([/?#].*)?$")

    /** Turns what the person typed into a URL to load: an address, or a search. */
    fun fromInput(input: String, engine: SearchEngine): String {
        val text = input.trim()
        if (text.isEmpty()) return ""
        if (text.startsWith("http://", true) || text.startsWith("https://", true)) {
            return if (text.toHttpUrlOrNull() != null) text else engine.searchUrl(text)
        }
        if (text.startsWith("about:", true)) return text
        if (!text.contains(' ') && hostLike.matches(text)) {
            // Onion addresses are already end-to-end encrypted by Tor, and most have no HTTPS.
            val host = text.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':')
            // Home routers, phones on the same Wi-Fi and dev servers rarely have HTTPS: like Chrome,
            // local names and bare IP addresses open over http.
            val local = host.equals("localhost", true) || text.startsWith("[") ||
                bareIp.matches(host) ||
                listOf(".local", ".lan", ".home.arpa", ".internal", ".localhost").any { host.endsWith(it, true) }
            return if (isOnion(host) || local) "http://$text" else "https://$text"
        }
        // Other schemes (javascript:, file:, intent: …) typed into the bar are searched, never run.
        if (schemeRe.containsMatchIn(text) && !text.contains(' ') && text.contains("://")) return engine.searchUrl(text)
        return engine.searchUrl(text)
    }

    /**
     * What the engines above the keyboard would search for: the words in the box, or null when it holds a whole
     * address (one with "https://" or a page after the site's name), which is there to be opened and may say more
     * than you'd tell a search engine. A bare name stays: "node.js" could be either.
     */
    fun wordsIn(input: String): String? {
        val text = input.trim()
        if (text.isEmpty() || text.startsWith("http://", true) || text.startsWith("https://", true) || text.startsWith("about:", true)) return null
        if (!text.contains(' ') && (text.contains("://") || (text.any { it in "/?#" } && hostLike.matches(text)))) return null
        return text.replace(spaces, " ")
    }

    fun host(url: String): String = url.toHttpUrlOrNull()?.host ?: ""

    /** The site a host belongs to (example.co.uk for www.example.co.uk). */
    fun site(host: String): String {
        val h = host.lowercase().trimEnd('.')
        val known = runCatching { "https://$h/".toHttpUrlOrNull()?.topPrivateDomain() }.getOrNull()
        // A shared ending newer than OkHttp's list ("bank.in", under which every Indian bank has its
        // address): without it all of them counted as one site, and one bank's password was offered at another.
        val ending = newerEnding(h) ?: return known ?: h.removePrefix("www.")
        if (known != null && known.count { it == '.' } > ending.count { it == '.' }) return known
        val rest = h.removeSuffix(ending).trimEnd('.')
        return if (rest.isEmpty()) h else rest.substringAfterLast('.') + "." + ending
    }

    /** Endings added to the Public Suffix List (publicsuffix.org) since the copy inside OkHttp was made. */
    private val newerEndings: Set<String> by lazy {
        runCatching {
            UrlUtils::class.java.getResourceAsStream("/cookies/suffixes.txt")!!.bufferedReader().useLines { l -> l.filter { it.isNotBlank() }.toHashSet() }
        }.getOrDefault(setOf("bank.in", "fin.in"))
    }

    private fun newerEnding(h: String): String? {
        var e = h
        while (true) {
            if (e in newerEndings) return e
            val up = e.substringAfter('.', "")
            if (up.isEmpty()) return null
            if ("*.$up" in newerEndings) return e
            e = up
        }
    }

    fun sameSite(a: String, b: String): Boolean = a.isNotEmpty() && b.isNotEmpty() && site(a) == site(b)

    /**
     * Hosts whose pages are sign-in pages (identity providers). Their pop-ups are let through, and
     * fingerprint protection stays off on them: its small random changes can make these pages
     * decide the browser "may not be secure".
     */
    val SIGN_IN_HOSTS = listOf(
        "accounts.google.com", "accounts.youtube.com", "appleid.apple.com", "idmsa.apple.com",
        "login.microsoftonline.com", "login.microsoft.com", "login.live.com", "account.live.com",
        "login.yahoo.com", "api.login.yahoo.com", "id.twitch.tv", "accounts.spotify.com",
        "auth.atlassian.com", "id.atlassian.com", "oauth.vk.com", "id.vk.com", "oauth.yandex.com",
        "oauth.yandex.ru", "passport.yandex.com", "passport.yandex.ru", "kauth.kakao.com",
        "accounts.kakao.com", "nid.naver.com", "access.line.me", "oauth.telegram.org",
        "accounts.zoho.com", "login.salesforce.com", "auth.openai.com", "account.samsung.com",
        "okta.com", "oktapreview.com", "auth0.com", "onelogin.com", "b2clogin.com", "amazoncognito.com",
    )

    private val signInPaths = Regex(
        "/(o/)?oauth2?(/|$)|/oauth2?/(authorize|auth|token)|/authorize(/|$|\\?)|/openid|/saml2?/|/sso/|/__/auth/|" +
            "/dialog/oauth|/login/oauth/|/i/oauth2/|/ap/(signin|oa)|/signin/authorize|/connect/authorize",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Whether an address is a sign-in step: an identity provider's page ("Sign in with Google, Apple,
     * Microsoft…") or any standard OAuth, OpenID or SAML request. Pop-ups to these are what sign-in
     * buttons open, so the pop-up blocker lets them through.
     */
    fun isSignInUrl(url: String): Boolean {
        if (isSignInStep(url)) return true
        // "Log in with PayPal" and PayPal's own checkout window.
        val h = host(url)
        return h == "paypal.com" || h.endsWith(".paypal.com")
    }

    /** [isSignInUrl] without PayPal, whose pages are also ordinary ones. */
    fun isSignInStep(url: String): Boolean {
        val u = url.toHttpUrlOrNull() ?: return false
        val h = u.host.lowercase()
        if (SIGN_IN_HOSTS.any { h == it || h.endsWith(".$it") }) return true
        val q = u.encodedQuery.orEmpty().lowercase()
        if ("client_id=" in q && ("redirect_uri=" in q || "response_type=" in q)) return true
        if ("samlrequest=" in q || "openid.mode=" in q || "oauth_token=" in q || "authtype=signinviapopup" in q) return true
        return signInPaths.containsMatchIn(u.encodedPath)
    }

    fun displayHost(url: String): String = host(url).removePrefix("www.")

    /** The same page, however the address is written ("example.com" and "example.com/", with or without a place on it). */
    fun sameAddress(a: String, b: String): Boolean =
        a == b || a.toHttpUrlOrNull()?.newBuilder()?.fragment(null)?.build()?.let { it == b.toHttpUrlOrNull()?.newBuilder()?.fragment(null)?.build() } == true

    /**
     * Sites that check the browser itself before they let you in, and pages that ask whether you're
     * human: Cookies changes none of the browser's functions there (see PageScripts).
     */
    val CHECKING_HOSTS = listOf(
        "reddit.com", "hcaptcha.com", "recaptcha.net", "challenges.cloudflare.com",
        // AI assistants look the browser over again and again while you use them, not only at the door:
        // what Fingerprint guard changes there costs you "verify you are human" and being signed out.
        "chatgpt.com", "openai.com", "claude.ai", "claude.com", "anthropic.com", "perplexity.ai", "grok.com", "x.ai",
        "poe.com", "character.ai", "deepseek.com",
    )

    fun isReddit(url: String): Boolean = host(url).let { it == "reddit.com" || it.endsWith(".reddit.com") }

    /** What was searched for on Reddit ("https://www.reddit.com/search/?q=…"), or null. */
    fun redditQuery(url: String): String? {
        if (!isReddit(url)) return null
        val u = url.toHttpUrlOrNull() ?: return null
        if ("search" !in u.pathSegments) return null
        return u.queryParameter("q")?.trim()?.takeIf { it.isNotEmpty() }
    }

    /** [url] as it was before Reddit's browser check added its own answers to it. */
    fun withoutRedditCheck(url: String): String {
        val u = url.toHttpUrlOrNull() ?: return url
        val own = setOf("solution", "js_challenge", "token", "jsc_token", "jsc_orig_r")
        if (u.queryParameterNames.none { it in own }) return url
        return u.newBuilder().apply { own.forEach { removeAllQueryParameters(it) } }.build().toString()
    }

    fun isHttps(url: String) = url.startsWith("https://", true)

    /** Whether an http:// address should first be tried over HTTPS. */
    fun canUpgrade(url: String): Boolean {
        val u = url.toHttpUrlOrNull() ?: return false
        if (u.scheme != "http") return false
        val h = u.host
        if (isOnion(h)) return false
        if (h == "localhost" || h.endsWith(".local") || h.endsWith(".lan") || h.endsWith(".home.arpa") || h.endsWith(".internal")) return false
        if (h.startsWith("[")) return false
        if (bareIp.matches(h)) return false
        if (u.port != 80) return false
        return true
    }

    /** A site's front page: what's there leads to articles, but isn't one. */
    fun isFrontPage(url: String): Boolean = url.toHttpUrlOrNull()?.let { u -> u.encodedPath.length <= 1 && u.encodedQuery == null } ?: true

    fun isOnion(host: String): Boolean = host.lowercase().trimEnd('.').endsWith(".onion")

    fun upgrade(url: String): String = "https://" + url.substring("http://".length)

    private val urlInText = Regex("https?://[^\\s<>\"']+", RegexOption.IGNORE_CASE)

    fun firstUrlIn(text: String): String? = urlInText.find(text)?.value?.trimEnd('.', ',', ')', ']', '!', '?')

    /**
     * The mobile user agent, as every Chromium browser on Android sends it: "Android 10; K" for any
     * phone, and only the first number of the version. WebView's own names the phone, its build and
     * the exact version (and says "wv"), which gives you away and, without the "wv", is a mix that no
     * browser sends, which sites that check for bots (Reddit) may refuse.
     */
    fun cleanUserAgent(default: String): String =
        default.replace("; wv", "").replace(Regex(" Version/\\d+(\\.\\d+)*"), "")
            .replace(Regex("\\(Linux; Android [^)]*\\)"), "(Linux; Android 10; K)")
            .replace(Regex("Chrome/(\\d+)[\\d.]*"), "Chrome/$1.0.0.0")

    /**
     * A plain desktop Chrome on Windows, in the reduced format Chrome itself sends, with the same Chrome
     * version as this phone's WebView. Sites that look for "Android" or "Mobile" get nothing to find.
     */
    fun desktopUserAgent(default: String): String {
        val major = Regex("Chrome/(\\d+)").find(default)?.groupValues?.get(1) ?: "131"
        return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$major.0.0.0 Safari/537.36"
    }

    /** The desktop address for a mobile one: m.example.com and en.m.wikipedia.org lose their "m.". */
    fun desktopUrl(url: String): String {
        val m = Regex("^(https?://)([^/?#]+)(.*)$", RegexOption.IGNORE_CASE).find(url) ?: return url
        val (scheme, host, rest) = m.destructured
        val parts = host.split('.')
        if (parts.size < 3) return url
        val kept = parts.filterIndexed { i, p -> !(i < parts.size - 2 && (p.equals("m", true) || p.equals("mobile", true))) }
        return if (kept.size == parts.size) url else scheme + kept.joinToString(".") + rest
    }
}
