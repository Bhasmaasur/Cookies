package app.cookies.browser.downloads

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Everything beyond the quality that can be chosen for a page-link download (Advanced options in
 * "Download from a link"). Kept with the download, so pausing, retrying or restarting the app uses the
 * same. Every value is checked here before it becomes an instruction for the download engine.
 */
data class SiteOptions(
    /** MP3 bitrate in kbps; 0 for the best the format has. */
    val bitrate: Int = 0,
    /** Choose 50 or 60 frames a second over a slower copy of the same video. */
    val prefer60: Boolean = false,
    val subtitles: Boolean = false,
    val autoCaptions: Boolean = true,
    val embedSubtitles: Boolean = true,
    /** Language codes: "en, hi". */
    val languages: String = "en",
    val metadata: Boolean = true,
    val cover: Boolean = false,
    /** SponsorBlock categories to cut out. */
    val skip: Set<String> = emptySet(),
    /** "90", "1:30" or "0:01:30"; empty for the video's own start and end. */
    val start: String = "",
    val end: String = "",
    val referer: String = "",
    val origin: String = "",
    val userAgent: String = "",
    val headers: List<Pair<String, String>> = emptyList(),
) {
    val trims: Boolean get() = start.isNotBlank() || end.isNotBlank()
    /** The site is asked with headers of its own, so what it answered without them doesn't count. */
    val asksDifferently: Boolean get() = referer.isNotBlank() || origin.isNotBlank() || userAgent.isNotBlank() || headers.isNotEmpty()

    /** What's wrong with these, to say before anything is queued; null when they're fine. */
    fun problem(torOn: Boolean = false): String? {
        val from = seconds(start)
        val to = seconds(end)
        return when {
            start.isNotBlank() && from == null -> "Write the trim start as seconds, 1:30 or 0:01:30"
            end.isNotBlank() && to == null -> "Write the trim end as seconds, 1:30 or 0:01:30"
            to != null && to <= (from ?: 0.0) -> "The trim end must be after its start"
            trims && torOn -> "Trimming needs a direct connection, so it's off while Tor is on"
            subtitles && languageList().isEmpty() -> "Write the subtitle languages as codes, such as en, hi"
            referer.isNotBlank() && !isAddress(referer) -> "The Referer must be a web address"
            origin.isNotBlank() && !isAddress(origin) -> "The Origin must be a web address"
            else -> headers.firstNotNullOfOrNull { (n, v) -> headerProblem(n, v) }
        }
    }

    private fun languageList() = languages.split(',', ' ', ';').map { it.trim() }.filter { LANGUAGE.matches(it) }.distinct().take(6)

    /** The engine's own words for these. [audio]: only the sound is kept. */
    fun args(audio: Boolean): List<Pair<String, String?>> = buildList {
        if (metadata) add("--embed-metadata" to null)
        if (cover) {
            add("--embed-thumbnail" to null)
            add("--convert-thumbnails" to "jpg")
        }
        if (subtitles) {
            add("--write-subs" to null)
            if (autoCaptions) add("--write-auto-subs" to null)
            // Sites offer automatic captions translated into a hundred languages ("en-hi"): never all of those.
            add("--sub-langs" to languageList().joinToString(",") { l -> if (autoCaptions) if (l == "en") "en,en-orig,en-US,en-GB,en-IN" else "$l,$l-orig" else "$l.*,$l" })
            add("--convert-subs" to "srt")
            add("--sleep-subtitles" to "1")
            if (embedSubtitles && !audio) add("--embed-subs" to null)
        }
        val cut = skip.filter { it in SKIPPABLE }
        if (cut.isNotEmpty()) add("--sponsorblock-remove" to cut.joinToString(","))
        if (trims) {
            add("--download-sections" to "*${number(seconds(start) ?: 0.0)}-${seconds(end)?.let(::number) ?: "inf"}")
            add("--force-keyframes-at-cuts" to null)
        }
        if (USER_AGENT.matches(userAgent)) add("--user-agent" to userAgent)
        if (isAddress(referer)) add("--add-header" to "Referer:${referer.trim()}")
        if (isAddress(origin)) add("--add-header" to "Origin:${origin.trim().trimEnd('/')}")
        headers.filter { (n, v) -> n.isNotBlank() && headerProblem(n, v) == null }.forEach { (n, v) -> add("--add-header" to "${n.trim()}:${v.trim()}") }
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("br", bitrate); put("f60", prefer60); put("subs", subtitles); put("auto", autoCaptions); put("embed", embedSubtitles)
        put("lang", languages); put("meta", metadata); put("cover", cover); put("skip", JSONArray(skip.toList()))
        put("from", start); put("to", end); put("ref", referer); put("org", origin); put("ua", userAgent)
        put("head", JSONArray().apply { headers.forEach { (n, v) -> put(JSONArray().put(n).put(v)) } })
    }

    companion object {
        /** SponsorBlock's names for them, and what they're called on screen. */
        val SKIPPABLE = linkedMapOf(
            "sponsor" to "Sponsors", "selfpromo" to "Self-promotion", "interaction" to "Like & subscribe",
            "intro" to "Intros", "outro" to "Outros", "preview" to "Recaps", "music_offtopic" to "Non-music parts",
        )
        val USUAL_SKIP = setOf("sponsor", "selfpromo", "interaction")
        val BITRATES = listOf(320, 256, 224, 192, 160, 128)
        private val LANGUAGE = Regex("[a-zA-Z]{2,3}(-[a-zA-Z0-9]{2,8}){0,2}")
        private val HEADER_NAME = Regex("[A-Za-z0-9!#$%&'*+.^_`|~-]{1,64}")
        private val USER_AGENT = Regex("[\\x20-\\x7e]{1,400}")
        /** The engine and the connection set these; a sign-in belongs to the site you signed in to, not to every server a download visits. */
        private val KEPT = setOf("cookie", "cookie2", "authorization", "proxy-authorization", "host", "content-length",
            "transfer-encoding", "connection", "range", "accept-encoding", "te", "trailer", "upgrade")

        private fun isAddress(s: String): Boolean = s.trim().let { a ->
            a.length <= 2_000 && Regex("https?://[^\\s/\\\\]+(/\\S*)?", RegexOption.IGNORE_CASE).matches(a) && a.none { it < ' ' || it == '\u007f' }
        }

        fun headerProblem(name: String, value: String): String? {
            val n = name.trim()
            return when {
                n.isEmpty() && value.isBlank() -> null
                !HEADER_NAME.matches(n) -> "\u201c${n.take(30)}\u201d isn't a header name"
                n.lowercase(Locale.ROOT) in KEPT -> "$n is set by Cookies and can't be changed here"
                value.isBlank() -> "$n needs a value"
                value.length > 2_000 || value.any { it < ' ' || it == '\u007f' } -> "$n has characters that can't be sent"
                else -> null
            }
        }

        /** "90", "1:30", "0:01:30" and "12.5" in seconds; null for anything else. */
        fun seconds(text: String): Double? {
            val t = text.trim()
            if (!Regex("(?:(?:\\d{1,3}:)?\\d{1,3}:)?\\d{1,6}(?:\\.\\d{1,3})?").matches(t)) return null
            val parts = t.split(':').map { it.toDouble() }
            if (parts.size > 1 && parts.drop(1).any { it >= 60 }) return null
            return parts.fold(0.0) { sum, p -> sum * 60 + p }
        }

        private fun number(d: Double): String = if (d == Math.floor(d)) d.toLong().toString() else String.format(Locale.ROOT, "%.3f", d)

        fun fromJson(o: JSONObject): SiteOptions = SiteOptions(
            bitrate = o.optInt("br"), prefer60 = o.optBoolean("f60"), subtitles = o.optBoolean("subs"), autoCaptions = o.optBoolean("auto", true),
            embedSubtitles = o.optBoolean("embed", true), languages = o.optString("lang", "en"), metadata = o.optBoolean("meta", true),
            cover = o.optBoolean("cover"), skip = o.optJSONArray("skip")?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() }.orEmpty(),
            start = o.optString("from"), end = o.optString("to"), referer = o.optString("ref"), origin = o.optString("org"), userAgent = o.optString("ua"),
            headers = o.optJSONArray("head")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONArray(it)?.let { h -> h.optString(0) to h.optString(1) } } }.orEmpty(),
        )
    }
}
