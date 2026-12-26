package app.cookies.browser.grabber

import java.util.Locale

/** How a choice is saved. */
enum class GrabRoute {
    /** The address is the file. */
    FILE,
    /** An HLS playlist whose pieces are joined by the download engine in the app. */
    STREAM,
    /** yt-dlp fetches it: DASH, and streams that send picture and sound separately. */
    ENGINE,
}

/** One line in "Choose a quality": what it's called and how it's saved. */
data class GrabChoice(
    /** Stays the same while sizes and playlists are still being read, so a pick isn't lost. */
    val id: String,
    val label: String,
    val detail: String,
    val url: String,
    val item: GrabItem,
    val route: GrabRoute = GrabRoute.FILE,
    /** For [GrabRoute.ENGINE]: the quality asked for (see SiteEngine.formatArgs). */
    val spec: String? = null,
    val bytes: Long = -1L,
    val estimated: Boolean = false,
    /** Lines for a video, kbps for sound, pixels for a picture: what "best first" goes by. */
    val rank: Long = 0L,
) {
    val soundOnly: Boolean get() = spec?.startsWith("a:") == true
}

/**
 * Turns every copy of one thing into the short list you choose from: each quality once, best first.
 * A page often has the same quality several times (as a file, in a stream, in two formats).
 */
object GrabChoices {
    /** Separates an address from the quality within it; never part of an address. */
    private const val MARK = '\n'
    /** What a video is called when nothing says how good it is. */
    private const val UNNAMED = "Original"

    fun addressOf(id: String): String = id.substringBefore(MARK)

    fun of(
        kind: GrabKind,
        variants: List<GrabItem>,
        streams: Map<String, StreamInfo> = emptyMap(),
        sizes: Map<String, Long> = emptyMap(),
        dims: Map<String, Pair<Int, Int>> = emptyMap(),
        estimated: Map<String, Boolean> = emptyMap(),
    ): List<GrabChoice> = when (kind) {
        GrabKind.VIDEO, GrabKind.STREAM -> video(variants, streams, sizes, estimated)
        else -> copies(kind, variants, sizes, dims, estimated)
    }

    // ------------------------------------------------------------------ pictures, sound, files

    private fun copies(kind: GrabKind, variants: List<GrabItem>, sizes: Map<String, Long>, dims: Map<String, Pair<Int, Int>>, estimated: Map<String, Boolean>): List<GrabChoice> {
        val out = LinkedHashMap<String, GrabChoice>()
        variants.forEachIndexed { i, v ->
            val bytes = bytesOf(v, sizes)
            val format = formatOf(v)
            var rank = 0L
            val label: String
            var detail = format
            when (kind) {
                GrabKind.IMAGE -> {
                    // A page can be wrong about the size of an original it doesn't have.
                    val said = if (v.width > 0 && v.height > 0) v.width to v.height else null
                    val d = if (v.original) dims[v.url] ?: said else said ?: dims[v.url]
                    val wide = v.width.takeIf { it > 0 } ?: GrabGroups.widthHint(v.url)
                    rank = d?.let { it.first.toLong() * it.second } ?: (wide.toLong() * wide)
                    label = when {
                        d != null -> "${d.first} × ${d.second}"
                        v.original -> "Original"
                        wide > 0 -> "$wide px wide"
                        i == 0 -> "Original"
                        else -> "Another copy"
                    }
                }
                GrabKind.AUDIO -> {
                    val kbps = GrabGroups.bitrateOf(v.url)
                    rank = kbps.toLong()
                    label = if (kbps > 0) "$kbps kbps" else if (variants.size == 1) "Original" else format.ifEmpty { "Original" }
                    if (label == format) detail = ""
                }
                else -> { label = format.ifEmpty { "File" }; detail = "" }
            }
            // Two copies that look and weigh the same are one choice.
            if (v.original) detail = listOf("Original".takeIf { it != label }, format.ifEmpty { null }).filterNotNull().joinToString(" · ")
            val key = if (label == "Another copy" || v.original) v.url else "$label|$detail|" + (if (bytes > 0) bytes else "?")
            if (key !in out) out[key] = GrabChoice(v.url, label, detail, v.url, v, bytes = bytes, estimated = estimated[v.url] == true, rank = rank)
        }
        // A copy as big as its original adds nothing to choose from.
        val list = out.values.toList().let { all -> all.filterNot { c -> !c.item.original && c.rank > 0 && all.any { it.item.original && it.item.poster == c.url && it.rank == c.rank && (it.bytes <= 0 || it.bytes >= c.bytes) } } }
        // The same size and format twice, one of them not weighed yet: wait for its size before listing it.
        return list.filterNot { c -> c.bytes <= 0 && c.rank > 0 && list.any { it !== c && it.label == c.label && it.detail == c.detail && it.bytes > 0 } }
    }

    fun formatOf(v: GrabItem): String = when {
        v.kind == GrabKind.STREAM -> if (v.dash) "DASH" else "Stream"
        v.extension.isNotEmpty() -> v.extension.uppercase(Locale.ROOT).let { if (it == "JPEG" || it == "JFIF") "JPG" else it }
        v.format.isNotEmpty() -> v.format.uppercase(Locale.ROOT)
        else -> ""
    }

    private fun bytesOf(v: GrabItem, sizes: Map<String, Long>) = sizes[v.url]?.takeIf { it > 0 } ?: v.sizeHint.takeIf { it > 0 } ?: -1L

    // ------------------------------------------------------------------ video

    private fun video(variants: List<GrabItem>, streams: Map<String, StreamInfo>, sizes: Map<String, Long>, estimated: Map<String, Boolean>): List<GrabChoice> {
        val byLines = LinkedHashMap<String, GrabChoice>()
        fun offer(c: GrabChoice) {
            // Files that don't say their quality are told apart by format (MP4, WEBM).
            val name = if (c.label == UNNAMED) "${c.label} ${c.detail}" else c.label
            val same = byLines[name]
            // The first one offered wins: main playlists come first, then files that have their sound.
            if (same == null) byLines[name] = c
            else if (same.bytes <= 0 && c.bytes > 0 && same.route == c.route) byLines[name] = c
        }
        val masters = variants.filter { it.kind == GrabKind.STREAM && streams[it.url]?.isMaster == true }
        // Some pages have a main playlist per codec or per server: the one with the most to choose from.
        val master = masters.maxByOrNull { m -> streams.getValue(m.url).qualities.maxOf { it.lines } * 100L + streams.getValue(m.url).qualities.size }
        if (master != null) fromMaster(master, streams.getValue(master.url)).forEach(::offer)

        val known = variants.associateWith { GrabIdentity.known(it.url) }
        fun rest(wantSilent: Boolean) = variants.filter { v ->
            val k = known[v]
            v !in masters && k?.soundOnly != true && (k?.silent == true) == wantSilent
        }
        // An unread main playlist still saves the best there is.
        val files = rest(false).filter { it.kind == GrabKind.VIDEO } + (if (master == null) rest(false).filter { it.kind == GrabKind.STREAM } else emptyList())
        files.map { single(it, known[it], streams, sizes, estimated, silent = false) }
            // Next to a stream that names its qualities, a file that doesn't is one of those again.
            .filterNot { master != null && it.rank == 0L }.forEach(::offer)
        // The picture without its sound is only worth offering when there's nothing better.
        if (byLines.isEmpty()) rest(true).forEach { offer(single(it, known[it], streams, sizes, estimated, silent = true)) }
        // Everything was a sound track: that, then.
        if (byLines.isEmpty()) variants.forEach { offer(single(it, null, streams, sizes, estimated, silent = false)) }
        val unnamed = byLines.values.count { it.label == UNNAMED }
        val list = byLines.values.map { if (unnamed > 1 && it.label == UNNAMED && it.detail.isNotEmpty()) it.copy(label = it.detail, detail = "") else it }
        return list.sortedWith(compareBy<GrabChoice> { it.soundOnly }.thenByDescending { it.rank })
    }

    private fun fromMaster(m: GrabItem, info: StreamInfo): List<GrabChoice> {
        val out = ArrayList<GrabChoice>()
        val pictures = info.qualities.filterNot { it.audioOnly }
        val separate = m.dash || pictures.any { it.separateAudio }
        val sound = info.qualities.filter { it.audioOnly }.maxOfOrNull { it.bitrate } ?: 0L
        // Players list a quality once per codec and server: the best of each is enough.
        pictures.groupBy { it.lines to (it.fps >= 50) }.values.map { same -> same.maxBy { it.bitrate } }
            .groupBy { it.lines }.values.map { same -> same.maxBy { it.fps * 1_000_000_000L + it.bitrate } }
            .sortedByDescending { it.lines * 100_000_000L + it.bitrate }
            .forEach { q ->
                val bytes = info.bytesOf(q).let { if (it > 0 && m.dash) it + (sound / 8.0 * info.seconds).toLong() else it }
                val label = if (q.lines > 0) "${q.lines}p" else if (pictures.size == 1) "Best available" else "${q.bitrate / 1000} kbps"
                val viaEngine = separate || q.uri == null
                out += GrabChoice(
                    id = m.url + MARK + (if (q.lines > 0) "${q.lines}" else "b${q.bitrate}"),
                    label = label, detail = listOfNotNull(nameOf(q.lines), if (q.fps >= 50) "${q.fps} FPS" else null, "MP4".takeIf { viaEngine }).joinToString(" · "),
                    url = if (viaEngine) m.url else q.uri!!, item = m,
                    route = if (viaEngine) GrabRoute.ENGINE else GrabRoute.STREAM,
                    spec = if (viaEngine) (if (q.lines > 0) "v:${q.lines}" else "v:best") else null,
                    bytes = bytes, estimated = bytes > 0, rank = q.lines * 100_000L + (q.bitrate / 1000).coerceAtMost(99_999),
                )
            }
        if (separate && out.isNotEmpty()) out += GrabChoice(
            m.url + MARK + "audio", "Sound only", "M4A", m.url, m, GrabRoute.ENGINE, "a:m4a",
            bytes = if (sound > 0 && info.seconds > 0) (sound / 8.0 * info.seconds).toLong() else -1L, estimated = true,
        )
        return out
    }

    private fun single(v: GrabItem, known: GrabIdentity.Known?, streams: Map<String, StreamInfo>, sizes: Map<String, Long>, estimated: Map<String, Boolean>, silent: Boolean): GrabChoice {
        val lines = GrabGroups.resolution(v).takeIf { it > 0 } ?: known?.lines ?: 0
        val kbps = GrabGroups.bitrateOf(v.url).takeIf { it > 0 } ?: playlistRate(v.url)
        val stream = v.kind == GrabKind.STREAM
        val label = when {
            lines > 0 -> "${lines}p"
            stream && (GrabGroups.master(v) || kbps == 0) -> "Best available"
            kbps > 0 -> "$kbps kbps"
            else -> UNNAMED
        }
        val bytes = bytesOf(v, sizes).takeIf { it > 0 } ?: streams[v.url]?.bytes ?: -1L
        return GrabChoice(
            v.url, label, listOfNotNull(nameOf(lines), formatOf(v).takeIf { it.isNotEmpty() && !stream }, "no sound".takeIf { silent }).joinToString(" · "),
            v.url, v, route = if (!stream) GrabRoute.FILE else if (v.dash) GrabRoute.ENGINE else GrabRoute.STREAM,
            spec = if (stream && v.dash) "v:best" else null,
            bytes = bytes, estimated = stream || estimated[v.url] == true,
            // "Best available" covers every quality, so it goes before any single one of them.
            rank = if (label == "Best available") Long.MAX_VALUE / 2 else lines * 100_000L + kbps.coerceAtMost(99_999),
        )
    }

    /** "chunklist_b2000000.m3u8" is the 2000 kbps playlist. */
    private fun playlistRate(url: String): Int =
        Regex("""[_-]b(\d{5,9})(?=[._-])""").find(url.substringBefore('?'))?.groupValues?.get(1)?.toIntOrNull()?.div(1000) ?: 0

    fun nameOf(lines: Int): String? = when {
        lines >= 4320 -> "8K"
        lines >= 2160 -> "4K"
        lines >= 1440 -> "2K"
        lines >= 1080 -> "Full HD"
        lines >= 720 -> "HD"
        else -> null
    }
}
