package app.cookies.browser.downloads

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Minimal HLS (.m3u8) playlist parsing for saving unencrypted, finished streams. */
object HlsParser {
    data class Variant(
        val uri: String,
        val bandwidth: Long,
        val resolution: String?,
        /** What the stream averages, when it says: closer to the saved file's size than its peak. */
        val average: Long = 0L,
        val fps: Double = 0.0,
        val codecs: String? = null,
        /** The sound comes in a playlist of its own: this playlist alone is a silent picture. */
        val separateAudio: Boolean = false,
    ) {
        val width: Int get() = resolution?.lowercase()?.substringBefore('x')?.trim()?.toIntOrNull() ?: 0
        val height: Int get() = resolution?.lowercase()?.substringAfter('x', "")?.trim()?.toIntOrNull() ?: 0
        /** Sound without a picture, offered for weak connections. */
        val audioOnly: Boolean get() = resolution == null && codecs != null &&
            codecs.split(',').all { c -> AUDIO_CODECS.any { c.trim().startsWith(it, true) } }
    }

    private val AUDIO_CODECS = listOf("mp4a", "ac-3", "ec-3", "opus", "flac", "mp3")

    data class MediaPlaylist(
        val segments: List<String>,
        val initSegment: String?,
        val encrypted: Boolean,
        val ended: Boolean,
        val usesByteRanges: Boolean,
        val durationSeconds: Double,
    )

    fun isMaster(text: String) = text.contains("#EXT-X-STREAM-INF")

    fun parseMaster(text: String, baseUrl: String): List<Variant> {
        val out = ArrayList<Variant>()
        val lines = text.lines().map { it.trim() }
        val soundLists = lines.filter { it.startsWith("#EXT-X-MEDIA:") }.map { attributes(it.substringAfter(':')) }
            .filter { it["TYPE"] == "AUDIO" && !it["URI"].isNullOrEmpty() }.mapNotNullTo(HashSet()) { it["GROUP-ID"] }
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (line.startsWith("#EXT-X-STREAM-INF:")) {
                val attrs = attributes(line.substringAfter(':'))
                var j = i + 1
                while (j < lines.size && (lines[j].isEmpty() || lines[j].startsWith("#"))) j++
                if (j < lines.size) {
                    out.add(
                        Variant(
                            resolve(baseUrl, lines[j]),
                            attrs["BANDWIDTH"]?.toLongOrNull() ?: attrs["AVERAGE-BANDWIDTH"]?.toLongOrNull() ?: 0L,
                            attrs["RESOLUTION"],
                            average = attrs["AVERAGE-BANDWIDTH"]?.toLongOrNull() ?: 0L,
                            fps = attrs["FRAME-RATE"]?.toDoubleOrNull() ?: 0.0,
                            codecs = attrs["CODECS"],
                            separateAudio = attrs["AUDIO"]?.let { it in soundLists } == true,
                        )
                    )
                }
                i = j
            }
            i++
        }
        return out
    }

    /** The other playlists a master playlist names: sound tracks, subtitles and picture-only previews. */
    fun renditions(text: String, baseUrl: String): List<String> = text.lineSequence().map { it.trim() }
        .filter { it.startsWith("#EXT-X-MEDIA:") || it.startsWith("#EXT-X-I-FRAME-STREAM-INF:") }
        .mapNotNull { attributes(it.substringAfter(':'))["URI"]?.takeIf(String::isNotEmpty) }
        .map { resolve(baseUrl, it) }.toList()

    fun parseMedia(text: String, baseUrl: String): MediaPlaylist {
        val segs = ArrayList<String>()
        var init: String? = null
        var encrypted = false
        var ended = false
        var byteRanges = false
        var duration = 0.0
        for (raw in text.lines()) {
            val line = raw.trim()
            when {
                line.isEmpty() -> {}
                line.startsWith("#EXT-X-KEY:") -> {
                    val method = attributes(line.substringAfter(':'))["METHOD"]
                    if (method != null && method != "NONE") encrypted = true
                }
                line.startsWith("#EXT-X-MAP:") -> {
                    val attrs = attributes(line.substringAfter(':'))
                    attrs["URI"]?.let { init = resolve(baseUrl, it) }
                    if (attrs.containsKey("BYTERANGE")) byteRanges = true
                }
                line.startsWith("#EXT-X-BYTERANGE") -> byteRanges = true
                line.startsWith("#EXT-X-ENDLIST") -> ended = true
                line.startsWith("#EXT-X-PLAYLIST-TYPE:VOD") -> ended = true
                line.startsWith("#EXTINF:") -> duration += line.substringAfter(':').substringBefore(',').toDoubleOrNull() ?: 0.0
                line.startsWith("#") -> {}
                else -> segs.add(resolve(baseUrl, line))
            }
        }
        return MediaPlaylist(segs, init, encrypted, ended, byteRanges, duration)
    }

    /** Parses KEY=VALUE,KEY="quoted, value" attribute lists. */
    fun attributes(s: String): Map<String, String> {
        val out = HashMap<String, String>()
        var i = 0
        while (i < s.length) {
            val eq = s.indexOf('=', i)
            if (eq < 0) break
            val key = s.substring(i, eq).trim().trimStart(',').trim()
            var j = eq + 1
            val value: String
            if (j < s.length && s[j] == '"') {
                val close = s.indexOf('"', j + 1).let { if (it < 0) s.length else it }
                value = s.substring(j + 1, close)
                j = close + 1
            } else {
                val comma = s.indexOf(',', j).let { if (it < 0) s.length else it }
                value = s.substring(j, comma)
                j = comma
            }
            out[key.uppercase()] = value.trim()
            i = if (j < s.length && s[j] == ',') j + 1 else j
        }
        return out
    }

    fun resolve(base: String, ref: String): String =
        base.toHttpUrlOrNull()?.resolve(ref)?.toString() ?: ref
}
