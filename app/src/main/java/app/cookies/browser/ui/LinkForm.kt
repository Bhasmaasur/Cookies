package app.cookies.browser.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.cookies.browser.data.Settings
import app.cookies.browser.downloads.SiteOptions
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** What's chosen in "Download from a link", and how it reads and becomes a download. */
class LinkForm(audio: Boolean = false, lines: Int = 0, format: String = "mp3", bitrate: Int = 320) {
    constructor(s: Settings) : this(s.linkAudio, s.linkLines, s.linkFormat, s.linkBitrate)

    var audio by mutableStateOf(audio)
    /** 1080 for "1080p"; 0 for the best there is. */
    var lines by mutableIntStateOf(lines)
    var format by mutableStateOf(format)
    var bitrate by mutableIntStateOf(bitrate)

    var prefer60 by mutableStateOf(false)
    var playlist by mutableStateOf(false)
    var first by mutableStateOf("")
    var last by mutableStateOf("")
    var subtitles by mutableStateOf(false)
    var autoCaptions by mutableStateOf(true)
    var embedSubtitles by mutableStateOf(true)
    var languages by mutableStateOf("en")
    var metadata by mutableStateOf(true)
    var cover by mutableStateOf(false)
    var cut by mutableStateOf(false)
    var skip by mutableStateOf(SiteOptions.USUAL_SKIP)
    var start by mutableStateOf("")
    var end by mutableStateOf("")
    var referer by mutableStateOf("")
    var origin by mutableStateOf("")
    var headers by mutableStateOf<List<Pair<String, String>>>(emptyList())

    /** Starts from these next time. */
    fun remember(s: Settings) { s.linkAudio = audio; s.linkLines = lines; s.linkFormat = format; s.linkBitrate = bitrate }

    val spec: String get() = if (audio) "a:$format" else if (lines > 0) "v:$lines" else "v:best"

    val options: SiteOptions
        get() = SiteOptions(
            bitrate = if (audio && format == "mp3") bitrate else 0, prefer60 = prefer60 && !audio,
            subtitles = subtitles, autoCaptions = autoCaptions, embedSubtitles = embedSubtitles && !audio, languages = languages,
            metadata = metadata, cover = cover && !(audio && format == "wav"), skip = if (cut) skip else emptySet(),
            start = start.trim(), end = end.trim(), referer = referer.trim(), origin = origin.trim(),
            headers = headers.filter { it.first.isNotBlank() || it.second.isNotBlank() },
        )

    /** The part of a playlist asked for, counted from 1; null for all of it. */
    val range: IntRange?
        get() = if (first.isBlank() && last.isBlank()) null else (first.toIntOrNull() ?: 1)..(last.toIntOrNull() ?: Int.MAX_VALUE)

    fun problem(torOn: Boolean): String? {
        if (playlist) {
            val from = first.toIntOrNull()
            val to = last.toIntOrNull()
            if (first.isNotBlank() && (from == null || from < 1) || last.isNotBlank() && (to == null || to < 1)) return "Count playlist items from 1"
            if (from != null && to != null && to < from) return "The last playlist item comes before the first"
        }
        return options.problem(torOn)
    }

    /** "Video · 1080p · 60 FPS off" */
    fun readout(): String = when {
        !audio -> "Video · ${if (lines > 0) "${lines}p" else "Best available"} · 60 FPS ${if (prefer60) "on" else "off"}"
        format == "mp3" -> "Audio · MP3 · $bitrate kbps"
        format == "wav" -> "Audio · WAV · uncompressed"
        else -> "Audio · ${if (format == "m4a") "M4A" else "Opus"} · original quality"
    }

    /** What else will happen to it: "Playlist 1–10 · Subtitles · Trimmed". Empty when nothing. */
    fun extras(): String = buildList {
        if (playlist) add(range?.let { r -> "Playlist ${r.first}–${if (r.last == Int.MAX_VALUE) "end" else r.last}" } ?: "Whole playlist")
        if (subtitles) add("Subtitles")
        if (start.isNotBlank() || end.isNotBlank()) add("Trimmed")
        if (cut && skip.isNotEmpty()) add("Segments cut out")
        if (options.cover) add("Cover picture")
        if (referer.isNotBlank() || origin.isNotBlank() || options.headers.isNotEmpty()) add("Custom headers")
    }.joinToString(" · ")
}

/** What a pasted link stands for, where one address can mean a video or a whole list. */
object LinkTarget {
    private fun youTube(u: HttpUrl) = u.host == "youtu.be" || u.host == "youtube.com" || u.host.endsWith(".youtube.com")

    private fun listId(u: HttpUrl): String? = u.queryParameter("list")?.takeIf { Regex("[A-Za-z0-9_-]{2,80}").matches(it) }

    private fun namesVideo(u: HttpUrl) = when {
        u.host == "youtu.be" -> u.pathSegments.firstOrNull().orEmpty().isNotEmpty()
        else -> !u.queryParameter("v").isNullOrBlank() || u.pathSegments.firstOrNull() in setOf("shorts", "embed", "live")
    }

    /** A YouTube link to one video that also names the playlist it was opened from. */
    fun videoInList(url: String): Boolean = url.toHttpUrlOrNull()?.let { youTube(it) && listId(it) != null && namesVideo(it) } == true

    /** Most likely many videos: these are read before anything is queued. */
    fun looksLikeList(url: String): Boolean {
        val u = url.toHttpUrlOrNull() ?: return false
        val path = u.pathSegments.filter { it.isNotEmpty() }
        if (youTube(u)) return !namesVideo(u) && (path.firstOrNull() in setOf("playlist", "channel", "c", "user") || path.firstOrNull()?.startsWith("@") == true)
        return path.any { it.lowercase() in setOf("playlist", "playlists", "sets", "album", "albums", "series", "showcase") }
    }

    /** The address to download: the whole playlist when that's wanted, else the one video. */
    fun of(url: String, wholeList: Boolean): String {
        val u = url.toHttpUrlOrNull() ?: return url
        val list = listId(u)
        if (!youTube(u) || list == null || !namesVideo(u)) return url
        return if (wholeList) "https://www.youtube.com/playlist?list=$list"
        else u.newBuilder().removeAllQueryParameters("list").removeAllQueryParameters("index").removeAllQueryParameters("start_radio").build().toString()
    }
}
