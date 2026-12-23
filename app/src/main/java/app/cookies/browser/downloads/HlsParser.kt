package app.cookies.browser.downloads

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Minimal HLS (.m3u8) playlist parsing for saving unencrypted, finished streams. */
object HlsParser {
    data class Variant(val uri: String, val bandwidth: Long, val resolution: String?)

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
                        )
                    )
                }
                i = j
            }
            i++
        }
        return out
    }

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
