package app.cookies.browser.grabber

import app.cookies.browser.downloads.HlsParser
import java.net.URI
import java.util.Locale

/** One quality a stream offers. */
data class StreamQuality(
    /** The playlist of just this quality; null for DASH, where the download engine picks it. */
    val uri: String?,
    val width: Int = 0,
    val height: Int = 0,
    val fps: Int = 0,
    val bitrate: Long = 0L,
    val separateAudio: Boolean = false,
    val audioOnly: Boolean = false,
) {
    /** What people call it: 1080 for 1920×1080, and for an upright 1080×1920 too. */
    val lines: Int get() = linesOf(width, height)
}

/** The short side of a video, which is what "1080p" means; the known side if only one is. */
fun linesOf(width: Int, height: Int): Int = if (width > 0 && height > 0) minOf(width, height) else maxOf(width, height)

/**
 * What a stream's own playlist says. This is how the Grabber knows for certain that ten addresses a
 * player asked for are one video: the main playlist names the playlist of each quality, and each of
 * those names its pieces.
 */
data class StreamInfo(
    val qualities: List<StreamQuality> = emptyList(),
    /** Playlists that belong to this one: a quality, a sound track, subtitles. */
    val children: Set<String> = emptySet(),
    /** Pieces of the video: never files of their own. */
    val pieces: Set<String> = emptySet(),
    val seconds: Double = 0.0,
    val live: Boolean = false,
    val protectedStream: Boolean = false,
    /** Bytes of a stream in one quality, worked out from its first piece; -1 when unknown. */
    val bytes: Long = -1L,
) {
    val isMaster: Boolean get() = qualities.isNotEmpty()

    fun bytesOf(q: StreamQuality): Long = if (q.bitrate > 0 && seconds > 0) (q.bitrate / 8.0 * seconds).toLong() else -1L
}

object GrabStreams {
    /** Addresses compared without what changes from one request to the next (signatures, expiry times). */
    fun address(url: String): String {
        val uri = runCatching { URI(url) }.getOrNull() ?: return url.substringBefore('#')
        return GrabIdentity.host(uri) + uri.rawPath.orEmpty() + GrabIdentity.query(uri, GrabKind.FILE, false)
    }

    /** Reads an HLS main playlist. [seconds] and the rest come from the playlist of one of its qualities. */
    fun master(text: String, base: String, detail: StreamInfo?): StreamInfo {
        val variants = HlsParser.parseMaster(text, base)
        return StreamInfo(
            qualities = variants.map { v ->
                StreamQuality(v.uri, v.width, v.height, Math.round(v.fps).toInt(), v.average.takeIf { it > 0 } ?: v.bandwidth, v.separateAudio, v.audioOnly)
            },
            children = (variants.map { it.uri } + HlsParser.renditions(text, base)).mapTo(HashSet(), ::address),
            pieces = detail?.pieces.orEmpty(),
            seconds = detail?.seconds ?: 0.0,
            live = detail?.live == true,
            protectedStream = detail?.protectedStream == true,
        )
    }

    /** Reads the HLS playlist of one quality. */
    fun media(text: String, base: String): StreamInfo {
        val p = HlsParser.parseMedia(text, base)
        return StreamInfo(
            pieces = (listOfNotNull(p.initSegment) + p.segments).asSequence().take(MAX_PIECES).mapTo(HashSet(), ::address),
            seconds = p.durationSeconds, live = !p.ended, protectedStream = p.encrypted,
        )
    }

    private val REPRESENTATION = Regex("""<Representation\b[^>]*>""")
    private val SET = Regex("""<AdaptationSet\b[^>]*>""")
    private val DURATION = Regex("""mediaPresentationDuration\s*=\s*"PT(?:(\d+)H)?(?:(\d+)M)?(?:([\d.]+)S)?"""")

    private fun attr(tag: String, name: String) = Regex("""\b$name\s*=\s*"([^"]*)"""").find(tag)?.groupValues?.get(1)

    /** Reads the qualities out of a DASH playlist (.mpd). The engine does the rest, so nothing more is needed. */
    fun dash(text: String): StreamInfo {
        val live = DYNAMIC.containsMatchIn(text)
        val seconds = DURATION.find(text)?.groupValues?.let { g ->
            (g[1].toDoubleOrNull() ?: 0.0) * 3600 + (g[2].toDoubleOrNull() ?: 0.0) * 60 + (g[3].toDoubleOrNull() ?: 0.0)
        } ?: 0.0
        val sets = SET.findAll(text).map { it.range.first to it.value }.toList()
        val found = REPRESENTATION.findAll(text).mapNotNull { m ->
            val set = sets.lastOrNull { it.first < m.range.first }?.second.orEmpty()
            fun value(name: String) = attr(m.value, name) ?: attr(set, name)
            val type = (value("mimeType") ?: value("contentType")).orEmpty()
            val h = value("height")?.toIntOrNull() ?: 0
            val w = value("width")?.toIntOrNull() ?: 0
            if (type.startsWith("text") || type.startsWith("application") || type.startsWith("image")) return@mapNotNull null
            val rate = value("frameRate").orEmpty().split('/').mapNotNull { it.toDoubleOrNull() }
            val fps = when (rate.size) { 0 -> 0.0; 1 -> rate[0]; else -> if (rate[1] > 0) rate[0] / rate[1] else 0.0 }
            StreamQuality(null, w, h, Math.round(fps).toInt(), value("bandwidth")?.toLongOrNull() ?: 0L,
                separateAudio = true, audioOnly = type.startsWith("audio") || (h == 0 && w == 0))
        }.toList()
        return StreamInfo(qualities = found, seconds = seconds, live = live,
            protectedStream = PROTECTED.containsMatchIn(text))
    }

    // ------------------------------------------------------------------ pieces

    /** X cuts its videos up by time: ".../vid/avc1/0/3000/1280x720/….mp4" is three seconds, ".../0/0/…" the header. */
    private val X_PIECE = Regex("^/[a-z_]+/\\d+/(?:[a-z]{2}/)?(?:vid|aud)/[^/]+/\\d+/\\d+/")
    private val PIECE_NAME = Regex("^(?:.*[-_.])?(?:init|seg|segment|chunk|frag|fragment)[-_.]?\\d*(?:[-_.](?:(?:stream|track|rep|[a-z])?\\d+[a-z]?|video|audio))*$")

    /** Known by its address alone to be a piece of a stream. */
    fun isPieceAddress(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        return uri.host.equals("video.twimg.com", true) && X_PIECE.containsMatchIn(uri.rawPath.orEmpty())
    }

    /** Named the way packagers name pieces ("init.mp4", "seg-12.m4a"). Only counts beside a stream. */
    fun isPieceName(url: String): Boolean {
        val name = url.substringBefore('?').substringBefore('#').trimEnd('/').substringAfterLast('/').lowercase(Locale.ROOT)
        return name.length <= 120 && PIECE_NAME.matches(name.substringBeforeLast('.', name))
    }

    /** Nothing that plays is this small: the header of a stream, or a player's test clip. */
    const val HEADER_BYTES = 2_048L
    /** Beside a stream, a file this small is one of its pieces. */
    const val PIECE_BYTES = 48L * 1024
    private const val MAX_PIECES = 6_000

    // Patterns, made once: these functions run for every address on a page.
    private val DYNAMIC = Regex("""\btype\s*=\s*"dynamic"""")
    private val PROTECTED = Regex("""<(?:\w+:)?ContentProtection\b""")
}
