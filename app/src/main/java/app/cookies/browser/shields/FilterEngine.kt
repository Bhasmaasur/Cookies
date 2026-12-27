package app.cookies.browser.shields

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.ConcurrentHashMap

/** Resource types as a bit mask, following Adblock Plus option names. */
object ResourceType {
    const val SCRIPT = 1
    const val IMAGE = 1 shl 1
    const val STYLESHEET = 1 shl 2
    const val XHR = 1 shl 3
    const val SUBDOCUMENT = 1 shl 4
    const val MEDIA = 1 shl 5
    const val FONT = 1 shl 6
    const val OTHER = 1 shl 7
    const val PING = 1 shl 8
    const val WEBSOCKET = 1 shl 9
    const val OBJECT = 1 shl 10

    /** WebView doesn't report a request's type, so an unknown one may be any of these. */
    const val UNKNOWN = SCRIPT or XHR or IMAGE or OTHER or PING or OBJECT

    private val byName = mapOf(
        "script" to SCRIPT, "image" to IMAGE, "stylesheet" to STYLESHEET, "css" to STYLESHEET,
        "xmlhttprequest" to XHR, "xhr" to XHR, "subdocument" to SUBDOCUMENT, "frame" to SUBDOCUMENT,
        "media" to MEDIA, "font" to FONT, "other" to OTHER, "ping" to PING, "beacon" to PING,
        "websocket" to WEBSOCKET, "object" to OBJECT, "object-subrequest" to OBJECT,
    )

    fun fromOption(name: String): Int? = byName[name]

    private val imageExt = setOf("png", "jpg", "jpeg", "gif", "webp", "svg", "ico", "bmp", "avif")
    private val fontExt = setOf("woff", "woff2", "ttf", "otf", "eot")
    private val mediaExt = setOf("mp4", "webm", "mp3", "m4a", "ogg", "wav", "m3u8", "ts", "m4s", "aac", "flac", "mov")

    /** Best guess at a request's type from its extension and Accept header. */
    fun infer(url: String, accept: String?, isFrame: Boolean = false): Int {
        if (isFrame) return SUBDOCUMENT
        val ext = extensionOf(url)
        when {
            ext == "js" || ext == "mjs" -> return SCRIPT
            ext == "css" -> return STYLESHEET
            ext in imageExt -> return IMAGE
            ext in fontExt -> return FONT
            ext in mediaExt -> return MEDIA
        }
        if (accept != null) {
            when {
                accept.startsWith("image/") -> return IMAGE
                accept.startsWith("text/css") -> return STYLESHEET
                accept.startsWith("text/html") -> return SUBDOCUMENT
            }
        }
        return UNKNOWN
    }

    fun extensionOf(url: String): String {
        var end = url.length
        val q = url.indexOf('?'); if (q >= 0) end = q
        val h = url.indexOf('#'); if (h in 0 until end) end = h
        val slash = url.lastIndexOf('/', end - 1)
        val dot = url.lastIndexOf('.', end - 1)
        if (dot <= slash || dot < 0) return ""
        val ext = url.substring(dot + 1, end)
        return if (ext.length in 1..5) ext.lowercase() else ""
    }
}

/** One network request, as the engine sees it. */
class FilterRequest(
    val url: String,
    val host: String,
    val pageHost: String,
    val type: Int,
) {
    val urlLower: String = url.lowercase()
    val isThirdParty: Boolean by lazy { Domains.isThirdParty(host, pageHost) }
}

object Domains {
    private val cache = ConcurrentHashMap<String, String>()

    /** eTLD+1 using OkHttp's bundled public-suffix list. */
    fun registrable(host: String): String {
        if (host.isEmpty()) return host
        cache[host]?.let { return it }
        val r = ("https://$host/").toHttpUrlOrNull()?.topPrivateDomain() ?: host
        if (cache.size > 4000) cache.clear()
        cache[host] = r
        return r
    }

    fun isThirdParty(host: String, pageHost: String): Boolean {
        if (pageHost.isEmpty() || host.isEmpty()) return false
        if (host == pageHost) return false
        return registrable(host) != registrable(pageHost)
    }

    /** host equals domain or is a subdomain of it. */
    fun matches(host: String, domain: String): Boolean =
        host == domain || (host.length > domain.length && host.endsWith(domain) && host[host.length - domain.length - 1] == '.')

    /** Supports entity domains like "google.*". */
    fun matchesEntity(host: String, domain: String): Boolean {
        if (!domain.endsWith(".*")) return matches(host, domain)
        val reg = registrable(host)
        val suffixStart = reg.indexOf('.')
        if (suffixStart < 0) return false
        val withoutSuffix = host.removeSuffix(reg.substring(suffixStart))
        return matches(withoutSuffix, domain.dropLast(2))
    }
}

private class RuleOptions(
    val thirdParty: Boolean?, // null: any, true: 3p only, false: 1p only
    val includeDomains: Array<String>?,
    val excludeDomains: Array<String>?,
    val types: Int,
    val excludedTypes: Int,
    val matchCase: Boolean,
    val important: Boolean,
    /** uBO's to= and denyallow=: the request's own host must (not) be one of these. */
    val toInclude: Array<String>? = null,
    val toExclude: Array<String>? = null,
) {
    fun matches(req: FilterRequest): Boolean {
        if (thirdParty != null && req.isThirdParty != thirdParty) return false
        if (toInclude != null && toInclude.none { Domains.matchesEntity(req.host, it) }) return false
        if (toExclude != null && toExclude.any { Domains.matchesEntity(req.host, it) }) return false
        if (types != 0 && (req.type and types) == 0) return false
        if (excludedTypes != 0 && (req.type and excludedTypes) != 0) return false
        if (includeDomains != null && includeDomains.none { Domains.matchesEntity(req.pageHost, it) }) return false
        if (excludeDomains != null && excludeDomains.any { Domains.matchesEntity(req.pageHost, it) }) return false
        return true
    }

    companion object {
        val NONE = RuleOptions(null, null, null, 0, 0, false, false)
    }
}

private class PatternRule(val pattern: String, val options: RuleOptions, val isRegex: Boolean = false) {
    @Volatile private var regex: Regex? = null
    /** Text every matching URL must contain, checked before the (much slower) regex runs. */
    private val literal: String? = (if (isRegex) requiredLiteral(pattern) else plainLiteral(pattern))
        ?.let { if (options.matchCase) it else it.lowercase() }

    fun matches(req: FilterRequest): Boolean {
        if (literal != null && !(if (options.matchCase) req.url else req.urlLower).contains(literal)) return false
        if (!options.matches(req)) return false
        val re = regex ?: compile().also { regex = it }
        // Plain patterns are compiled in lower case and run on the lower-case URL: no case-folding regex.
        return re.containsMatchIn(if (!isRegex && !options.matchCase) req.urlLower else req.url)
    }

    /** The longest run of plain characters in an adblock pattern (between *, ^ and anchors). */
    private fun plainLiteral(p: String): String? {
        var body = p
        if (body.startsWith("||")) body = body.substring(2) else if (body.startsWith("|")) body = body.substring(1)
        if (body.endsWith("|")) body = body.dropLast(1)
        var best: String? = null
        for (piece in body.split('*', '^')) if (piece.length >= 3 && piece.length > (best?.length ?: 0)) best = piece
        return best
    }

    private fun compile(): Regex {
        if (isRegex) {
            val opts = if (options.matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE)
            return try { Regex(pattern, opts) } catch (e: Exception) { Regex("(?!)") }
        }
        var p = pattern
        val sb = StringBuilder()
        when {
            p.startsWith("||") -> { sb.append("^[a-z][a-z0-9+.-]*://(?:[^/?#]*\\.)?"); p = p.substring(2) }
            p.startsWith("|") -> { sb.append('^'); p = p.substring(1) }
        }
        val endAnchor = p.endsWith("|")
        if (endAnchor) p = p.dropLast(1)
        for (c in p) {
            when (c) {
                '*' -> sb.append(".*")
                '^' -> sb.append("(?:[^\\w.%-]|$)")
                else -> if (c.isLetterOrDigit() || c == '_') sb.append(c) else sb.append('\\').append(c)
            }
        }
        if (endAnchor) sb.append('$')
        val text = if (options.matchCase) sb.toString() else sb.toString().lowercase()
        return try { Regex(text) } catch (e: Exception) { Regex("(?!)") }
    }
}

/**
 * The longest piece of plain text (3+ characters) that any match of [re] must contain, or null if
 * the regex has alternatives or nothing certain. Used only to skip regexes quickly.
 */
internal fun requiredLiteral(re: String): String? {
    if (re.contains('|')) return null
    var best = ""
    val cur = StringBuilder()
    fun flush() { if (cur.length > best.length) best = cur.toString(); cur.setLength(0) }
    var i = 0
    var depthClass = false
    var depthGroup = 0
    while (i < re.length) {
        val c = re[i]
        when {
            depthClass -> { if (c == '\\') i++ else if (c == ']') depthClass = false }
            c == '[' -> { flush(); depthClass = true }
            c == '(' -> { flush(); depthGroup++ }
            c == ')' -> { flush(); depthGroup--
                // a quantified group may be absent
            }
            depthGroup > 0 -> {}
            c == '\\' && i + 1 < re.length -> {
                val n = re[i + 1]
                if (n.isLetterOrDigit()) flush() else cur.append(n) // \d, \w… are classes; \/ \. are literal
                i++
            }
            c == '?' || c == '*' || c == '{' -> {
                if (cur.isNotEmpty()) cur.setLength(cur.length - 1)
                flush()
                if (c == '{') { val end = re.indexOf('}', i); if (end > 0) i = end }
            }
            c == '+' -> flush()
            c == '.' || c == '^' || c == '$' -> flush()
            else -> cur.append(c)
        }
        i++
    }
    flush()
    return best.takeIf { it.length >= 3 }
}

enum class Verdict { BLOCK, ALLOW, NONE }

/**
 * A compact Adblock Plus–syntax filter engine. Network rules are indexed by host
 * (for `||host^` rules) and by a distinctive token (for path patterns), so each
 * request only checks a handful of candidate rules.
 */
class FilterEngine {
    private val hostBlock = HashMap<String, ArrayList<RuleOptions>>()
    // Plain "||host^" rules with no options (the big domain lists hold about 240,000 of them).
    // They're kept as a sorted array of 64-bit hashes: about 2 MB instead of 30+ MB of strings,
    // which ran phones out of memory. New ones collect in [pendingHashes] until [freeze].
    @Volatile private var plainHashes = LongArray(0)
    private var pendingHashes = LongArray(4096)
    private var pendingCount = 0
    private val hostAllow = HashMap<String, ArrayList<RuleOptions>>()
    private val tokenBlock = HashMap<String, ArrayList<PatternRule>>()
    private val tokenAllow = HashMap<String, ArrayList<PatternRule>>()
    private val domainBlock = HashMap<String, ArrayList<PatternRule>>() // token-less rules limited to domains
    private val domainAllow = HashMap<String, ArrayList<PatternRule>>()
    private val looseBlock = ArrayList<PatternRule>()
    private val looseAllow = ArrayList<PatternRule>()
    private val documentAllow = HashSet<String>()
    private val docBlockHosts = HashSet<String>()
    private val docBlockPatterns = ArrayList<PatternRule>()
    // $popup rules: windows a page opens to these addresses are ad pop-ups / pop-unders.
    private val popupHosts = HashMap<String, ArrayList<RuleOptions>>()
    private val popupPatterns = ArrayList<PatternRule>()
    private val popupAllow = HashSet<String>()
    // Rules that hand a blocked request a stand-in instead of an error, with the stand-in's name.
    private val redirectRules = ArrayList<Pair<PatternRule, String>>()
    private val noGenericCosmetic = HashSet<String>()

    private val genericHide = LinkedHashSet<String>()
    private val hostHide = HashMap<String, LinkedHashSet<String>>()
    private val hostUnhide = HashMap<String, HashSet<String>>()

    var networkRules = 0; private set
    var cosmeticRules = 0; private set

    fun addList(text: String) = addLists(listOf(text))

    /**
     * Adds several lists at once, the way uBlock Origin reads them: `!#if` blocks are kept or
     * dropped for a Chromium-based mobile browser, and a `$badfilter` rule in any list cancels
     * the same rule in every list.
     */
    fun addLists(texts: List<String>) {
        val kept = texts.map { preprocess(it) }
        val bad = HashSet<String>()
        for (lines in kept) for (l in lines) {
            val t = l.trim()
            if (t.contains("badfilter") && !t.startsWith("!")) withoutBadfilter(t)?.let { bad.add(it) }
        }
        for (lines in kept) for (l in lines) {
            val t = l.trim()
            if (bad.isNotEmpty() && t in bad) continue
            addLine(t)
        }
        freeze()
    }

    /** "rule$a,badfilter" → "rule$a"; null if the rule has no badfilter option. */
    private fun withoutBadfilter(line: String): String? {
        val dollar = line.lastIndexOf('$')
        if (dollar < 0) return null
        val opts = line.substring(dollar + 1).split(',')
        if (opts.none { it.trim() == "badfilter" }) return null
        val rest = opts.filter { it.trim() != "badfilter" }
        return if (rest.isEmpty()) line.substring(0, dollar) else line.substring(0, dollar + 1) + rest.joinToString(",")
    }

    private fun preprocess(text: String): List<String> {
        val out = ArrayList<String>(text.length / 40)
        val stack = ArrayList<Boolean>() // whether each open !#if block is active
        for (raw in text.lineSequence()) {
            val t = raw.trim()
            when {
                t.startsWith("!#if ") -> stack.add(evalCondition(t.substring(5).trim()))
                t.startsWith("!#else") -> if (stack.isNotEmpty()) stack[stack.lastIndex] = !stack.last()
                t.startsWith("!#endif") -> if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
                stack.all { it } -> out.add(t)
            }
        }
        return out
    }

    private fun evalCondition(expr: String): Boolean =
        expr.split("||").any { part -> part.split("&&").all { term ->
            val x = term.trim().removePrefix("(").removeSuffix(")").trim()
            if (x.startsWith("!")) !(x.substring(1).trim() in TRUE_TOKENS) else x in TRUE_TOKENS
        } }

    fun addLine(raw: String) {
        val line = raw.trim()
        if (line.isEmpty() || line[0] == '!' || line[0] == '[') return
        // Hosts-file lists (Peter Lowe's): "127.0.0.1 ads.example.com" blocks that host.
        if (line.startsWith("127.0.0.1 ") || line.startsWith("0.0.0.0 ") || line.startsWith("127.0.0.1\t") || line.startsWith("0.0.0.0\t")) {
            val h = line.split(' ', '\t').filter { it.isNotEmpty() }.getOrNull(1)?.lowercase()
            if (h != null && h != "localhost" && h != "0.0.0.0" && h.contains('.')) addNetwork("||$h^")
            return
        }
        if (line[0] == '#' && !line.startsWith("##") && !line.startsWith("#@#") && !line.startsWith("#?#") &&
            !line.startsWith("#$#") && !line.startsWith("#+js")) return // a comment in a hosts file
        val cos = cosmeticSeparator(line)
        if (cos != null) { addCosmetic(line, cos.first, cos.second); return }
        if (line.contains("##") || line.contains("#@#")) return
        addNetwork(line)
    }

    // ---------------------------------------------------------------- network

    private fun addNetwork(line: String) {
        val exception = line.startsWith("@@")
        var body = if (exception) line.substring(2) else line
        var optionText: String? = null
        val dollar = body.lastIndexOf('$')
        if (dollar >= 0 && !(body.startsWith("/") && body.indexOf('/', 1) > dollar)) {
            optionText = body.substring(dollar + 1)
            body = body.substring(0, dollar)
        }
        // Regular-expression rules.
        var isRegex = false
        if (body.length > 2 && body.startsWith("/") && body.endsWith("/")) {
            val inner = body.substring(1, body.length - 1)
            if (inner.any { it in "\\^\$()[]{}|?+.*" }) isRegex = true
            body = inner
        }

        var isDocument = false
        var noGeneric = false
        var alsoDoc = false
        var isPopup = false
        var redirect: String? = null
        var redirectOnly = false
        val options = if (optionText == null) RuleOptions.NONE else {
            var third: Boolean? = null
            var include: MutableList<String>? = null
            var exclude: MutableList<String>? = null
            var types = 0
            var excluded = 0
            var matchCase = false
            var important = false
            var toIn: MutableList<String>? = null
            var toEx: MutableList<String>? = null
            for (opt in optionText.split(',')) {
                val o = opt.trim().lowercase()
                if (o.isEmpty()) continue
                when {
                    o == "third-party" || o == "3p" -> third = true
                    o == "~third-party" || o == "~3p" || o == "first-party" || o == "1p" -> third = false
                    o.startsWith("domain=") || o.startsWith("from=") -> {
                        for (d in o.substringAfter('=').split('|')) {
                            if (d.isEmpty()) continue
                            if (d.startsWith("~")) (exclude ?: mutableListOf<String>().also { exclude = it }).add(d.substring(1))
                            else (include ?: mutableListOf<String>().also { include = it }).add(d)
                        }
                    }
                    o.startsWith("to=") -> for (d in o.substring(3).split('|')) {
                        if (d.isEmpty()) continue
                        if (d.startsWith("~")) (toEx ?: mutableListOf<String>().also { toEx = it }).add(d.substring(1))
                        else (toIn ?: mutableListOf<String>().also { toIn = it }).add(d)
                    }
                    o.startsWith("denyallow=") -> for (d in o.substring(10).split('|')) {
                        if (d.isNotEmpty()) (toEx ?: mutableListOf<String>().also { toEx = it }).add(d)
                    }
                    o == "strict1p" -> third = false
                    o == "strict3p" -> third = true
                    // redirect= blocks the request (uBO then serves a harmless stand-in; an empty reply does the same job).
                    // redirect=: blocked, and the page gets a harmless stand-in (uBO's "redirect resources").
                    o.startsWith("redirect=") -> redirect = o.substringAfter('=').substringBefore(':')
                    // redirect-rule=: only the stand-in, for requests some other rule blocks.
                    o.startsWith("redirect-rule=") -> { redirect = o.substringAfter('=').substringBefore(':'); redirectOnly = true }
                    o == "empty" -> redirect = "nooptext"
                    o == "mp4" -> redirect = "noopmp4-1s"
                    o == "_" || o.all { it == '_' } || o.startsWith("reason=") -> {}
                    o == "match-case" -> matchCase = true
                    o == "important" -> important = true
                    o == "all" -> alsoDoc = true
                    o == "popup" -> isPopup = true
                    o == "popunder" -> return
                    o == "document" || o == "doc" -> isDocument = true
                    o == "elemhide" || o == "ehide" || o == "generichide" || o == "ghide" -> noGeneric = true
                    o.startsWith("~") && ResourceType.fromOption(o.substring(1)) != null ->
                        excluded = excluded or ResourceType.fromOption(o.substring(1))!!
                    ResourceType.fromOption(o) != null -> types = types or ResourceType.fromOption(o)!!
                    else -> return // popup, csp, redirect, removeparam… are not supported: skip the rule
                }
            }
            RuleOptions(third, include?.toTypedArray(), exclude?.toTypedArray(), types, excluded, matchCase, important, toIn?.toTypedArray(), toEx?.toTypedArray())
        }

        if (redirect != null && redirect!!.isNotEmpty() && !exception && !isPopup) {
            redirectRules.add(PatternRule(body.ifEmpty { "*" }, options, isRegex) to redirect!!)
        }
        if (redirectOnly) return
        if (isPopup) {
            val h = if (isRegex) null else pureHost(body)
            if (exception) { if (h != null) popupAllow.add(h); return }
            if (h != null) popupHosts.getOrPut(h) { ArrayList(1) }.add(options)
            else if (body.isNotEmpty() && body != "*") popupPatterns.add(PatternRule(body, options, isRegex))
            networkRules++
            return
        }
        if (alsoDoc && !exception && !isDocument) {
            val h = if (isRegex) null else pureHost(body)
            if (h != null) docBlockHosts.add(h)
        }
        if (isDocument && !exception && !noGeneric) {
            // $doc block rules (uBO's badware list): the page itself is blocked.
            val host = pureHost(body)
            if (host != null) docBlockHosts.add(host)
            else if (body.isNotEmpty() && body != "*") docBlockPatterns.add(PatternRule(body, options, isRegex))
            networkRules++
            return
        }
        if (isDocument || noGeneric) {
            if (!exception) return
            val host = pureHost(body) ?: return
            if (isDocument) documentAllow.add(host)
            if (noGeneric) noGenericCosmetic.add(host)
            return
        }

        val host = if (isRegex) null else pureHost(body)
        if (host != null) {
            if (!exception && options === RuleOptions.NONE) { addPlainHost(host); return }
            (if (exception) hostAllow else hostBlock).getOrPut(host) { ArrayList(1) }.add(options)
            networkRules++
            return
        }
        if (body.isEmpty() || body == "*") {
            val domains = options.includeDomains ?: return // would match every request
            val rule = PatternRule("*", options)
            for (d in domains) (if (exception) domainAllow else domainBlock).getOrPut(d) { ArrayList(1) }.add(rule)
            networkRules++
            return
        }
        val rule = PatternRule(body, options, isRegex)
        val token = if (isRegex) null else bestToken(body)
        if (token != null) {
            (if (exception) tokenAllow else tokenBlock).getOrPut(token) { ArrayList(1) }.add(rule)
        } else if (options.includeDomains != null) {
            for (d in options.includeDomains) (if (exception) domainAllow else domainBlock).getOrPut(d) { ArrayList(1) }.add(rule)
        } else {
            (if (exception) looseAllow else looseBlock).add(rule)
        }
        networkRules++
    }

    /** "||example.com^" → "example.com"; null when the rule has a path or wildcards. */
    private fun pureHost(body: String): String? {
        if (!body.startsWith("||")) return null
        var h = body.substring(2)
        if (h.endsWith("^|")) h = h.dropLast(2) else if (h.endsWith("^")) h = h.dropLast(1)
        if (h.isEmpty() || h.length > 253) return null
        for (c in h) if (!(c.isLetterOrDigit() || c == '.' || c == '-')) return null
        return h.lowercase()
    }

    private val weakTokens = setOf("http", "https", "www", "com", "net", "org", "js", "html", "php", "cdn", "static")

    /** The longest alphanumeric run that must appear whole in a matching URL. */
    private fun bestToken(pattern: String): String? {
        val p = pattern.lowercase()
        var best: String? = null
        var i = 0
        while (i < p.length) {
            if (!isTokenChar(p[i])) { i++; continue }
            val start = i
            while (i < p.length && isTokenChar(p[i])) i++
            val end = i
            // A token is only usable if the URL can't extend it: it must be bounded on both
            // sides by a separator or an anchor, never by a wildcard or the open pattern edge.
            val leftOk = start > 0 && p[start - 1] != '*' && (p[start - 1] != '|' || start <= 2)
            val rightOk = end < p.length && p[end] != '*'
            if (leftOk && rightOk && end - start >= 2) {
                val tok = p.substring(start, end)
                val better = best == null ||
                    (best in weakTokens && tok !in weakTokens) ||
                    ((tok in weakTokens) == (best in weakTokens) && tok.length > best.length)
                if (better) best = tok
            }
        }
        return best
    }

    private fun isTokenChar(c: Char) = (c in 'a'..'z') || (c in '0'..'9') || c == '%'

    private fun urlTokens(url: String): List<String> {
        val out = ArrayList<String>(24)
        var i = 0
        val n = url.length
        while (i < n) {
            if (!isTokenChar(url[i])) { i++; continue }
            val s = i
            while (i < n && isTokenChar(url[i])) i++
            if (i - s >= 2) out.add(url.substring(s, i))
        }
        return out
    }

    fun match(req: FilterRequest): Verdict {
        if (req.pageHost.isNotEmpty() && hostSuffixHit(req.pageHost) { documentAllow.contains(it) }) return Verdict.NONE
        if (quickAllowed(req)) return Verdict.NONE
        val tokens by lazy { urlTokens(req.urlLower) }
        val block = findBlock(req) { tokens } ?: return Verdict.NONE
        if (block) return Verdict.BLOCK // "important" rules ignore exceptions
        return if (findAllow(req) { tokens }) Verdict.ALLOW else Verdict.BLOCK
    }

    fun shouldBlock(req: FilterRequest) = match(req) == Verdict.BLOCK

    /** The stand-in (uBO redirect resource name) for a request that is being blocked, if a rule names one. */
    fun redirectFor(req: FilterRequest): String? {
        var best: String? = null
        for ((rule, name) in redirectRules) if (rule.matches(req)) { best = name; if (!name.startsWith("noop")) break }
        return best
    }

    /** True when uBO's lists mark a window opened to [url] by a page on [openerHost] as an ad pop-up. */
    fun blocksPopup(url: String, host: String, openerHost: String): Boolean {
        if (hostSuffixHit(host) { popupAllow.contains(it) }) return false
        if (hostSuffixHit(host) { docBlockHosts.contains(it) }) return true
        val req = FilterRequest(url, host, openerHost, ResourceType.SUBDOCUMENT)
        if (hostSuffixHit(host) { h -> popupHosts[h]?.any { it.matches(req) } == true }) return true
        return popupPatterns.any { it.matches(req) }
    }

    /**
     * True when the address's host itself is an ad or tracking server (a `||host^` rule, or one of the
     * big domain lists), unless an exception lets it through. Unlike [shouldBlock], a rule about a
     * path (`/ads/`, `-banner-`) doesn't count: those are meant for the files a page loads, and they
     * also match ordinary articles a site may send you to.
     */
    fun blocksHost(req: FilterRequest): Boolean {
        if (req.pageHost.isNotEmpty() && hostSuffixHit(req.pageHost) { documentAllow.contains(it) }) return false
        if (quickAllowed(req)) return false
        var hit: Boolean? = null
        forEachSuffix(req.host) { h ->
            if (hit == null && plainHashes.isNotEmpty() && java.util.Arrays.binarySearch(plainHashes, hostHash(h)) >= 0) hit = false
            hostBlock[h]?.forEach { if (it.matches(req)) { if (it.important) return true; hit = false } }
        }
        if (hit == null) return false
        val tokens by lazy { urlTokens(req.urlLower) }
        return !findAllow(req) { tokens }
    }

    /** True when a $doc rule blocks opening this page at all (known malware, scam and phishing sites). */
    fun blocksDocument(url: String, host: String): Boolean {
        if (hostSuffixHit(host) { documentAllow.contains(it) }) return false
        if (hostSuffixHit(host) { docBlockHosts.contains(it) }) return true
        if (docBlockPatterns.isEmpty()) return false
        val req = FilterRequest(url, host, host, ResourceType.SUBDOCUMENT)
        return docBlockPatterns.any { it.matches(req) }
    }

    /** Returns null when nothing blocks; true when an important rule blocks; false otherwise. */
    private inline fun findBlock(req: FilterRequest, tokens: () -> List<String>): Boolean? {
        var hit: Boolean? = null
        forEachSuffix(req.host) { h ->
            if (hit == null && plainHashes.isNotEmpty() && java.util.Arrays.binarySearch(plainHashes, hostHash(h)) >= 0) hit = false
            hostBlock[h]?.forEach { if (it.matches(req)) { if (it.important) return true; hit = false } }
        }
        if (hit != null) return hit
        for (t in tokens()) {
            tokenBlock[t]?.forEach { if (it.matches(req)) { if (it.options.important) return true; hit = false } }
        }
        if (hit != null) return hit
        forEachSuffix(req.pageHost) { h -> domainBlock[h]?.forEach { if (it.matches(req)) return it.options.important } }
        for (r in looseBlock) if (r.matches(req)) return r.options.important
        return null
    }

    private inline fun findAllow(req: FilterRequest, tokens: () -> List<String>): Boolean {
        forEachSuffix(req.host) { h -> hostAllow[h]?.forEach { if (it.matches(req)) return true } }
        for (t in tokens()) tokenAllow[t]?.forEach { if (it.matches(req)) return true }
        forEachSuffix(req.pageHost) { h -> domainAllow[h]?.forEach { if (it.matches(req)) return true } }
        for (r in looseAllow) if (r.matches(req)) return true
        return false
    }

    private fun addPlainHost(host: String) {
        if (pendingCount == pendingHashes.size) pendingHashes = pendingHashes.copyOf(pendingCount * 2)
        pendingHashes[pendingCount++] = hostHash(host)
        networkRules++
    }

    /** Sorts the plain host rules added so far into the lookup array. Call after adding lists. */
    fun freeze() {
        if (pendingCount == 0) return
        val all = plainHashes.copyOf(plainHashes.size + pendingCount)
        System.arraycopy(pendingHashes, 0, all, plainHashes.size, pendingCount)
        all.sort()
        var n = 0
        for (i in all.indices) if (n == 0 || all[i] != all[n - 1]) all[n++] = all[i]
        networkRules -= all.size - n
        plainHashes = all.copyOf(n)
        pendingHashes = LongArray(16)
        pendingCount = 0
    }

    /**
     * Adds a big domain list (HaGeZi's, Peter Lowe's hosts file) line by line, straight from the
     * file, without holding the whole text in memory. Plain domains take the fast path.
     */
    fun addDomainList(reader: java.io.BufferedReader) {
        while (true) {
            val raw = reader.readLine() ?: break
            val line = raw.trim()
            if (line.isEmpty() || line[0] == '!' || line[0] == '[' || line[0] == '#') continue
            if (line.startsWith("||") && line.endsWith("^") && line.indexOfAny(charArrayOf('$', '/', '*', '|', '^'), 2) == line.length - 1) {
                addPlainHost(line.substring(2, line.length - 1).lowercase())
            } else addLine(line)
        }
    }

    /** FNV-1a, 64 bits: unique enough for a quarter of a million host names. */
    private fun hostHash(s: String): Long {
        var h = -0x340d631b7bdddcdbL
        for (ch in s) { h = h xor ch.code.toLong(); h *= 0x100000001b3L }
        return h
    }

    private inline fun forEachSuffix(host: String, action: (String) -> Unit) {
        if (host.isEmpty()) return
        var h = host
        while (true) {
            action(h)
            val dot = h.indexOf('.')
            if (dot < 0) break
            h = h.substring(dot + 1)
        }
    }

    private inline fun hostSuffixHit(host: String, test: (String) -> Boolean): Boolean {
        forEachSuffix(host) { if (test(it)) return true }
        return false
    }

    // --------------------------------------------------------------- cosmetic

    private val proceduralMarkers = listOf(
        ":-abp-", ":has-text(", ":xpath(", ":matches-css", ":upward(", ":remove(", ":style(", ":contains(",
        ":watch-attr", ":min-text-length", ":matches-path", ":others(", ":if(", ":if-not(", ":matches-attr(",
        ":matches-media(", ":matches-prop(", ":nth-ancestor", ":remove-attr", ":remove-class",
    )

    /** Returns (index, kind) where kind is "##" or "#@#"; null if not cosmetic. */
    private fun cosmeticSeparator(line: String): Pair<Int, String>? {
        var i = line.indexOf('#')
        while (i >= 0 && i + 1 < line.length) {
            val rest = line.substring(i)
            when {
                rest.startsWith("##") -> return i to "##"
                rest.startsWith("#@#") -> return i to "#@#"
                rest.startsWith("#?#") -> return i to "#?#"
                rest.startsWith("#@?#") -> return i to "#@?#"
                rest.startsWith("#$#") || rest.startsWith("#@$#") || rest.startsWith("#%#") || rest.startsWith("#@%#") -> return i to "skip"
            }
            i = line.indexOf('#', i + 1)
        }
        return null
    }

    private fun addCosmetic(line: String, idx: Int, kind: String) {
        if (kind == "skip") return
        val domainsPart = line.substring(0, idx)
        val exception = kind.startsWith("#@")
        val selector = line.substring(idx + kind.length).trim()
        val domains = if (domainsPart.isEmpty()) emptyList() else domainsPart.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val include = domains.filter { !it.startsWith("~") }
        val exclude = domains.filter { it.startsWith("~") }.map { it.substring(1) }

        // Scriptlets: example.com##+js(set-constant, ads, false)
        if (selector.startsWith("+js(") && selector.endsWith(")")) {
            val body = selector.substring(4, selector.length - 1).trim()
            if (exception) {
                for (d in include.ifEmpty { listOf("*") }) scriptletAllow.getOrPut(d) { HashSet() }.add(body)
                return
            }
            if (include.isEmpty() || body.isEmpty()) return // generic scriptlets can break any site: skipped, as uBO mostly does
            for (d in include) scriptlets.getOrPut(d) { LinkedHashSet() }.add(body)
            for (d in exclude) scriptletAllow.getOrPut(d) { HashSet() }.add(body)
            cosmeticRules++
            return
        }
        if (selector.isEmpty() || selector.startsWith("^") || selector.length > 600) return

        // :style(...) on a plain selector is just CSS.
        val styleAt = selector.indexOf(":style(")
        val procedural = kind == "#?#" || kind == "#@?#" || proceduralMarkers.any { selector.contains(it) }
        if (styleAt > 0 && selector.endsWith(")") && proceduralMarkers.none { selector.substring(0, styleAt).contains(it) }) {
            val base = selector.substring(0, styleAt)
            val decl = selector.substring(styleAt + 7, selector.length - 1)
            if (decl.contains('{') || decl.contains('}') || decl.contains("url(", true) || include.isEmpty()) return
            if (exception) { for (d in include) hostUnhide.getOrPut(d) { HashSet() }.add(selector); return }
            for (d in include) hostStyle.getOrPut(d) { LinkedHashSet() }.add(base to decl)
            cosmeticRules++
            return
        }
        if (procedural) {
            if (exception) { for (d in include) hostUnhide.getOrPut(d) { HashSet() }.add(selector); return }
            if (include.isEmpty()) return // generic procedural filters are too costly to run everywhere
            for (d in include) hostProcedural.getOrPut(d) { LinkedHashSet() }.add(selector)
            for (d in exclude) hostUnhide.getOrPut(d) { HashSet() }.add(selector)
            cosmeticRules++
            return
        }
        if (selector.contains('{') || selector.contains('}')) return
        if (exception) {
            for (d in include) hostUnhide.getOrPut(d) { HashSet() }.add(selector)
            return
        }
        if (include.isEmpty()) {
            if (genericHide.add(selector)) indexGeneric(selector)
            for (d in exclude) hostUnhide.getOrPut(d) { HashSet() }.add(selector)
        } else {
            for (d in include) hostHide.getOrPut(d) { LinkedHashSet() }.add(selector)
            // "news.example,~shop.news.example##.box": everywhere on the site but there.
            for (d in exclude) hostUnhide.getOrPut(d) { HashSet() }.add(selector)
        }
        cosmeticRules++
    }

    private val hostStyle = HashMap<String, LinkedHashSet<Pair<String, String>>>()
    private val hostProcedural = HashMap<String, LinkedHashSet<String>>()
    private val scriptlets = HashMap<String, LinkedHashSet<String>>()
    private val scriptletAllow = HashMap<String, HashSet<String>>()

    /** Calls the page's host and every parent domain, plus its entity form (google.* for google.co.uk). */
    private inline fun forEachSiteKey(pageHost: String, action: (String) -> Unit) {
        forEachSuffix(pageHost, action)
        val reg = Domains.registrable(pageHost)
        val dot = reg.indexOf('.')
        if (dot > 0) {
            val prefix = pageHost.removeSuffix(reg.substring(dot))
            forEachSuffix(prefix) { action("$it.*") }
        }
    }

    /** uBO procedural filters (:has-text, :upward, :remove…) for this site, run by the page script. */
    fun proceduralFor(pageHost: String): List<String> {
        if (pageHost.isEmpty() || hostSuffixHit(pageHost) { documentAllow.contains(it) }) return emptyList()
        val out = LinkedHashSet<String>()
        val unhide = HashSet<String>()
        forEachSiteKey(pageHost) { h -> hostProcedural[h]?.let { out.addAll(it) }; hostUnhide[h]?.let { unhide.addAll(it) } }
        return out.filter { it !in unhide }
    }

    /** Scriptlet calls ("name, arg1, arg2") for this site, minus any exceptions. */
    fun scriptletsFor(pageHost: String): List<String> {
        if (pageHost.isEmpty() || hostSuffixHit(pageHost) { documentAllow.contains(it) }) return emptyList()
        val out = LinkedHashSet<String>()
        val allow = HashSet<String>()
        forEachSiteKey(pageHost) { h -> scriptlets[h]?.let { out.addAll(it) }; scriptletAllow[h]?.let { allow.addAll(it) } }
        scriptletAllow["*"]?.let { allow.addAll(it) }
        if ("" in allow) return emptyList() // #@#+js() turns them all off for the site
        return out.filter { it !in allow }
    }

    /** Generic hiding CSS, applied everywhere (one rule per selector so one bad selector can't void the rest). */
    fun genericCss(): String {
        val sb = StringBuilder(genericHide.size * 40)
        for (s in genericHide) sb.append(s).append("{display:none!important}\n")
        return sb.toString()
    }

    fun genericSelectorCount() = genericHide.size

    // Generic hiding, the way uBlock Origin does it. Nearly all generic selectors (about 13,000 of
    // 14,000) start with one class or id, like ".ad-banner" or "#sponsor > div". Those are only
    // sent to a page that actually has that class or id, which the page script reports as it
    // finds them. The few hundred others ("highly generic", like a[href^="…"]) always apply.
    // Before this, every page and every frame got all 14,000 selectors in a 565 KB script.
    private val genericByClass = HashMap<String, ArrayList<String>>()
    private val genericById = HashMap<String, ArrayList<String>>()
    private val genericHigh = ArrayList<String>()

    private fun indexGeneric(selector: String) {
        val key = genericKey(selector)
        when {
            key == null -> genericHigh.add(selector)
            key[0] == '.' -> genericByClass.getOrPut(key.substring(1)) { ArrayList(1) }.add(selector)
            else -> genericById.getOrPut(key.substring(1)) { ArrayList(1) }.add(selector)
        }
    }

    /** ".name" or "#name" when the selector starts with exactly one plain class or id; null otherwise. */
    internal fun genericKey(selector: String): String? {
        if (selector.length < 2 || (selector[0] != '.' && selector[0] != '#')) return null
        if (selector.indexOf(',') >= 0) return null // a list: its other parts would be missed
        var i = 1
        while (i < selector.length) {
            val ch = selector[i]
            if (ch.isLetterOrDigit() || ch == '-' || ch == '_' || ch.code > 127) i++
            else if (ch == '\\') return null // escaped names are rare: keep them always-on
            else break
        }
        if (i == 1) return null
        return selector.substring(0, i)
    }

    /** True when generic hiding is off for this page ($generichide, $elemhide or a $document exception). */
    private fun genericOff(pageHost: String) = pageHost.isNotEmpty() &&
        hostSuffixHit(pageHost) { noGenericCosmetic.contains(it) || documentAllow.contains(it) }

    private fun unhiddenOn(pageHost: String): Set<String> {
        if (pageHost.isEmpty()) return emptySet()
        var out: HashSet<String>? = null
        forEachSiteKey(pageHost) { h -> hostUnhide[h]?.let { (out ?: HashSet<String>().also { s -> out = s }).addAll(it) } }
        return out ?: emptySet()
    }

    /** The always-on generic selectors as CSS for [pageHost], minus that site's exceptions. */
    fun highGenericCss(pageHost: String): String {
        if (genericOff(pageHost) || genericHigh.isEmpty()) return ""
        val unhide = unhiddenOn(pageHost)
        val sb = StringBuilder(genericHigh.size * 48)
        for (s in genericHigh) if (s !in unhide) sb.append(s).append("{display:none!important}\n")
        return sb.toString()
    }

    /** CSS for the generic selectors keyed by these [classes] and [ids], minus [pageHost]'s exceptions. */
    fun genericCssFor(pageHost: String, classes: Collection<String>, ids: Collection<String>): String {
        if (genericOff(pageHost)) return ""
        var sb: StringBuilder? = null
        var unhide: Set<String>? = null
        fun add(list: List<String>?) {
            if (list == null) return
            val skip = unhide ?: unhiddenOn(pageHost).also { unhide = it }
            for (s in list) if (s !in skip) (sb ?: StringBuilder().also { sb = it }).append(s).append("{display:none!important}\n")
        }
        for (c in classes) add(genericByClass[c])
        for (i in ids) add(genericById[i])
        return sb?.toString() ?: ""
    }

    /** How many generic selectors are always on, and how many wait for their class or id. */
    fun genericSplit() = genericHigh.size to (genericByClass.values.sumOf { it.size } + genericById.values.sumOf { it.size })

    // ------------------------------------------------------ start-up snapshot

    /** The plain host rules, for [ShieldsManager] to keep on disk so the next launch blocks at once. */
    fun plainHostHashes(): LongArray = plainHashes

    /**
     * Hosts and sites that any exception rule mentions. The quick start-up rules don't carry the
     * exceptions themselves, so for those few seconds these hosts are simply left alone: better to let
     * one tracker through than break a site's first load.
     */
    fun exceptionHostHashes(): LongArray {
        val set = HashSet<Long>()
        for (h in hostAllow.keys) set.add(hostHash(h))
        for (h in documentAllow) set.add(hostHash(h))
        for (h in domainAllow.keys) set.add(hostHash(h))
        return set.toLongArray().also { it.sort() }
    }

    @Volatile private var quickAllow = LongArray(0)

    /** Starts from host rules saved by an earlier launch (see [plainHostHashes] and [exceptionHostHashes]). */
    fun loadPlainHostHashes(sorted: LongArray, exceptions: LongArray = LongArray(0)) {
        plainHashes = sorted
        quickAllow = exceptions
        networkRules += sorted.size
    }

    private fun quickAllowed(req: FilterRequest): Boolean {
        val allow = quickAllow
        if (allow.isEmpty()) return false
        forEachSuffix(req.host) { if (java.util.Arrays.binarySearch(allow, hostHash(it)) >= 0) return true }
        forEachSuffix(req.pageHost) { if (java.util.Arrays.binarySearch(allow, hostHash(it)) >= 0) return true }
        return false
    }

    /** Site-specific hiding CSS, plus overrides that un-hide generic selectors the site needs. */
    fun siteCss(pageHost: String): String {
        if (pageHost.isEmpty()) return ""
        if (hostSuffixHit(pageHost) { documentAllow.contains(it) }) return ""
        val hide = LinkedHashSet<String>()
        val unhide = HashSet<String>()
        forEachSuffix(pageHost) { h ->
            hostHide[h]?.let { hide.addAll(it) }
            hostUnhide[h]?.let { unhide.addAll(it) }
        }
        // Entity rules such as google.*##.ad
        val reg = Domains.registrable(pageHost)
        val dot = reg.indexOf('.')
        if (dot > 0) {
            val entity = reg.substring(0, dot) + ".*"
            hostHide[entity]?.let { hide.addAll(it) }
            hostUnhide[entity]?.let { unhide.addAll(it) }
        }
        val sb = StringBuilder()
        for (s in hide) if (s !in unhide) sb.append(s).append("{display:none!important}\n")
        forEachSiteKey(pageHost) { h ->
            hostStyle[h]?.forEach { (sel, decl) ->
                if ("$sel:style($decl)" !in unhide) sb.append(sel).append('{').append(decl.replace(Regex("\\s*!important"), "").split(';').filter { it.isNotBlank() }.joinToString(";") { "$it!important" }).append("}\n")
            }
        }
        val genericOff = hostSuffixHit(pageHost) { noGenericCosmetic.contains(it) }
        for (s in unhide) if (s in genericHide || genericOff) sb.append(s).append("{display:revert!important}\n")
        return sb.toString()
    }

    /** True when the page turned off generic cosmetic filtering with an exception rule. */
    fun genericHidingDisabled(pageHost: String) = hostSuffixHit(pageHost) { noGenericCosmetic.contains(it) || documentAllow.contains(it) }

    fun debugStats() = "host=${hostBlock.size}/${hostAllow.size} token=${tokenBlock.size}/${tokenAllow.size} " +
        "domain=${domainBlock.size}/${domainAllow.size} loose=${looseBlock.size}/${looseAllow.size} " +
        "generic=${genericHide.size} siteHide=${hostHide.size}"

    companion object {
        /** uBlock Origin's !#if tokens that hold for Cookies: a Chromium-based browser on a phone. */
        private val TRUE_TOKENS = setOf("env_chromium", "env_mobile", "cap_ipaddress")
    }
}
