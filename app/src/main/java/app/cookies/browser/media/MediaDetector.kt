package app.cookies.browser.media

import app.cookies.browser.shields.ResourceType

enum class MediaKind { VIDEO, AUDIO, STREAM }

data class MediaCandidate(
    val url: String,
    val kind: MediaKind,
    val pageTitle: String,
    val pageUrl: String,
    /** The page or frame that asked for the file, which video hosts often check (Referer). */
    val referer: String? = null,
    /** When it was seen (elapsedRealtime), to find the file behind a player that plays from memory. */
    val at: Long = android.os.SystemClock.elapsedRealtime(),
) {
    /** A readable file name for the list and the saved file. */
    val fileName: String get() = MediaDetector.fileNameFor(url, kind, pageTitle)
}

object MediaDetector {
    private val video = setOf("mp4", "m4v", "webm", "mkv", "mov", "3gp", "avi", "flv", "ogv")
    private val audio = setOf("mp3", "m4a", "aac", "ogg", "oga", "opus", "wav", "flac", "weba")

    fun classify(url: String, mime: String? = null): MediaKind? {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return null
        val m = mime?.lowercase()?.substringBefore(';')?.trim()
        if (m != null) {
            when {
                m == "application/vnd.apple.mpegurl" || m == "application/x-mpegurl" || m == "audio/mpegurl" -> return MediaKind.STREAM
                m.startsWith("video/") && m != "video/mp2t" -> return MediaKind.VIDEO
                m.startsWith("audio/") -> return MediaKind.AUDIO
            }
        }
        val ext = ResourceType.extensionOf(url)
        return when (ext) {
            "m3u8", "mpd" -> MediaKind.STREAM
            in video -> MediaKind.VIDEO
            in audio -> MediaKind.AUDIO
            else -> null
        }
    }

    private val dashSeen = object : LinkedHashMap<String, Boolean>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?) = size > 200
    }

    /** A page's player streamed this from a DASH playlist (the server said application/dash+xml). */
    @Synchronized fun noteDash(url: String) { dashSeen[url] = true }

    /**
     * A DASH playlist (.mpd, or one a server said is one). Cookies' own stream saver reads HLS; DASH
     * goes to the download engine (yt-dlp), which joins its video and sound.
     */
    @Synchronized fun isDash(url: String): Boolean =
        ResourceType.extensionOf(url) == "mpd" || dashSeen.containsKey(url)

    private val notInNames = Regex("[\\\\/:*?\"<>|\\u0000-\\u001f]")
    private val spaces = Regex("\\s+")

    fun fileNameFor(url: String, kind: MediaKind, pageTitle: String): String {
        val ext = when (kind) {
            MediaKind.STREAM -> "mp4"
            else -> ResourceType.extensionOf(url).ifEmpty { if (kind == MediaKind.AUDIO) "mp3" else "mp4" }
        }
        val fromPage = pageTitle.replace(notInNames, " ")
            .replace(spaces, " ").trim().take(80)
        val titled = fromPage.removeSuffix(".$ext").removeSuffix(".${ext.uppercase()}").trim()
        if (titled.isNotEmpty()) return "$titled.$ext"
        val last = url.substringBefore('?').substringBefore('#').trimEnd('/').substringAfterLast('/')
        val base = last.substringBeforeLast('.').ifBlank { "media" }.take(80)
        return "$base.$ext"
    }
}
