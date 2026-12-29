package app.cookies.browser.grabber

import java.net.URI
import java.util.Locale

/**
 * One thing on a page and every copy of it the page offers: the same photo in five sizes and three
 * formats (srcset, <picture>, a CDN's ?w=… and ?format=…), the same video as MP4 and WebM or in 360p
 * and 1080p, a stream's master playlist and the playlist of each quality. [variants] are best first.
 */
data class GrabGroup(
    val key: String,
    val kind: GrabKind,
    val variants: List<GrabItem>,
    val sources: List<String> = variants.map { it.url },
    /** What "Choose a quality" lists: each quality, size or format once, best first. Never empty. */
    val choices: List<GrabChoice> = GrabChoices.of(kind, variants),
    /** Brought together because they look the same: its versions can differ in more than their size. */
    val alike: Boolean = false,
) {
    val best: GrabItem get() = variants.first()
    val count: Int get() = variants.size

    /** The choice made, else the best. */
    fun choice(chosen: String?): GrabChoice = choices.firstOrNull { it.id == chosen } ?: choices.first()

    /** The variant to download: the one picked in the format list, else the best. */
    fun pick(chosen: String?): GrabItem = variants.firstOrNull { it.url == chosen } ?: best
}

object GrabGroups {

    /**
     * Groups [items] into things, each with its copies, in the order the things were found.
     * [sizes] (bytes) and [dims] (pixels) are what the Grabber has learned so far; they decide the best.
     */
    fun group(
        items: List<GrabItem>,
        sizes: Map<String, Long> = emptyMap(),
        dims: Map<String, Pair<Int, Int>> = emptyMap(),
        imageDigests: Map<String, String> = emptyMap(),
        streams: Map<String, StreamInfo> = emptyMap(),
        estimated: Map<String, Boolean> = emptyMap(),
        /** Pictures and videos that look the same (see LookAlikes): address to the name of the family. */
        twins: Map<String, String> = emptyMap(),
    ): List<GrabGroup> = groupWhole(whole(items, sizes, streams), sizes, dims, imageDigests, streams, estimated, twins)

    /**
     * Leaves out what isn't a file of its own: a stream is played from hundreds of small pieces, and some
     * players fetch them as ".mp4" files. Saved by themselves they're a few hundred bytes that play nothing.
     */
    private fun whole(items: List<GrabItem>, sizes: Map<String, Long>, streams: Map<String, StreamInfo>): List<GrabItem> {
        if (items.none { it.kind == GrabKind.VIDEO || it.kind == GrabKind.AUDIO }) return items
        val streaming = items.any { it.kind == GrabKind.STREAM }
        val pieces = streams.values.flatMapTo(HashSet()) { it.pieces }
        return items.filterNot { i ->
            if (!i.fromNetwork || (i.kind != GrabKind.VIDEO && i.kind != GrabKind.AUDIO)) return@filterNot false
            val bytes = sizes[i.url] ?: -1L
            GrabStreams.isPieceAddress(i.url) || (pieces.isNotEmpty() && GrabStreams.address(i.url) in pieces) ||
                bytes in 1..GrabStreams.HEADER_BYTES || (streaming && (bytes in 1..GrabStreams.PIECE_BYTES || GrabStreams.isPieceName(i.url)))
        }
    }

    private fun groupWhole(
        items: List<GrabItem>,
        sizes: Map<String, Long>,
        dims: Map<String, Pair<Int, Int>>,
        imageDigests: Map<String, String>,
        streams: Map<String, StreamInfo>,
        estimated: Map<String, Boolean>,
        twins: Map<String, String>,
    ): List<GrabGroup> {
        // Union of two ways to know copies belong together: the page said so (the same <video> or
        // <picture>), or their addresses are the same once sizes, formats and qualities are taken out.
        val parent = IntArray(items.size) { it }
        fun find(i: Int): Int { var x = i; while (parent[x] != x) { parent[x] = parent[parent[x]]; x = parent[x] }; return x }
        fun join(a: Int, b: Int) { val ra = find(a); val rb = find(b); if (ra != rb) parent[maxOf(ra, rb)] = minOf(ra, rb) }
        val byKey = HashMap<String, Int>()
        val byElement = HashMap<String, Int>()
        val byDigest = HashMap<String, Int>()
        val byFile = HashMap<String, Int>()
        val byLook = HashMap<String, Int>()
        val byOriginal = HashMap<String, Int>()
        items.forEachIndexed { i, item ->
            twins[item.url]?.let { family ->
                val l = sectionOf(item.kind) + ":" + family
                byLook[l]?.let { join(it, i) } ?: run { byLook[l] = i }
            }
            // The same file on two servers: one name, and to the byte the same size.
            if (item.kind == GrabKind.FILE && item.extension in Grabber.fileExt) sizes[item.url]?.takeIf { it > 0 }?.let { bytes ->
                val same = item.url.substringBefore('?').substringBefore('#').substringAfterLast('/').lowercase(Locale.ROOT) + ":" + bytes
                byFile[same]?.let { join(it, i) } ?: run { byFile[same] = i }
            }
            // The sound track of a known video goes with it, not among the page's audio.
            val k = (if (item.kind == GrabKind.AUDIO && GrabIdentity.known(item.url) != null) "v" else sectionOf(item.kind)) + ":" + keyOf(item)
            byKey[k]?.let { join(it, i) } ?: run { byKey[k] = i }
            if (item.kind == GrabKind.IMAGE) imageDigests[item.url]?.let { digest ->
                byDigest[digest]?.let { join(it, i) } ?: run { byDigest[digest] = i }
            }
            // A small copy names the picture it was made from; two copies of one picture name the same.
            if (item.kind == GrabKind.IMAGE) {
                val full = Grabber.key(GrabOriginals.fullest(item.url))
                byOriginal[full]?.let { join(it, i) } ?: run { byOriginal[full] = i }
                if (item.original) { val copy = Grabber.key(item.poster); byOriginal[copy]?.let { join(it, i) } ?: run { byOriginal[copy] = i } }
            }
            if (item.group.isNotEmpty()) {
                val g = sectionOf(item.kind) + ":" + item.group
                byElement[g]?.let { join(it, i) } ?: run { byElement[g] = i }
            }
        }
        // A main playlist names the playlists of its qualities and sound tracks: all of them are that video.
        if (streams.values.any { it.isMaster }) {
            val at = HashMap<String, MutableList<Int>>()
            items.forEachIndexed { i, item -> if (item.isMedia) at.getOrPut(GrabStreams.address(item.url)) { ArrayList(1) }.add(i) }
            items.forEachIndexed { i, item ->
                streams[item.url]?.takeIf { it.isMaster }?.children?.forEach { child -> at[child]?.forEach { join(i, it) } }
            }
        }
        val members = LinkedHashMap<Int, MutableList<GrabItem>>()
        items.forEachIndexed { i, item -> members.getOrPut(find(i)) { ArrayList() }.add(item) }
        val seen = if (items.none { it.original }) emptyMap() else HashMap<String, Pair<Int, Int>>().also { m -> items.forEach {
            if (it.original || it.width <= 0 || it.height <= 0) return@forEach
            m[it.url] = it.width to it.height
            // The whole picture is at least as big as the biggest copy of it.
            val whole = GrabOriginals.fullest(it.url)
            if ((m[whole]?.let { p -> p.first.toLong() * p.second } ?: 0L) < it.width.toLong() * it.height) m[whole] = it.width to it.height
        } }
        val order = bestFirst(sizes, dims, streams, seen)
        return members.values.map { list ->
            val sorted = if (list.size == 1) list else distinctCopies(list, imageDigests).map { it to order(it) }
                .sortedWith(compareBy<Pair<GrabItem, Score>> { it.second }).map { it.first }
            // A stream with its sound track is a video, whichever of them comes first.
            val kind = if (list.any { it.kind == GrabKind.VIDEO || it.kind == GrabKind.STREAM }) sorted.first { it.kind != GrabKind.AUDIO }.kind else sorted.first().kind
            // Ranking changes as metadata arrives. The identity must never depend on rank.
            GrabGroup(sectionOf(kind) + ":" + list.minOf { keyOf(it) }, kind, sorted, list.map { it.url },
                GrabChoices.of(kind, sorted, streams, sizes, dims, estimated), alike = twins.isNotEmpty() && list.any { it.url in twins })
        }
    }

    // A visible tile gets its byte fingerprint before its other aliases. Give the whole
    // rendition the same identity while keeping copies whose measured bytes actually differ.
    private fun distinctCopies(list: List<GrabItem>, digests: Map<String, String>): Collection<GrabItem> {
        val ids = list.map { GrabIdentity.copyKey(it) }
        val known = HashMap<String, String>()
        if (list.first().kind == GrabKind.IMAGE && digests.isNotEmpty()) {
            list.forEachIndexed { index, item ->
                digests[item.url]?.let { digest -> known[ids[index]] = digest }
            }
        }
        val distinct = LinkedHashMap<String, GrabItem>()
        list.forEachIndexed { index, item ->
            val digest = if (item.kind == GrabKind.IMAGE) digests[item.url] ?: known[ids[index]] else null
            val id = if (digest == null) ids[index] else "bytes:$digest"
            val prior = distinct[id]
            distinct[id] = if (prior == null) item else GrabIdentity.preferred(prior, item)
        }
        return distinct.values
    }

    private fun sectionOf(k: GrabKind) = when (k) {
        GrabKind.VIDEO, GrabKind.STREAM -> "v"
        GrabKind.AUDIO -> "a"
        GrabKind.IMAGE -> "i"
        GrabKind.FILE -> "f"
    }

    // ------------------------------------------------------------------ family key

    private val keys = GrabKind.entries.map { Memo<String>() }

    private fun keyOf(item: GrabItem): String = keys[item.kind.ordinal].of(item.url) { familyKey(item) }!!

    private val cloudinaryParam = "(?:w|h|c|f|q|g|x|y|z|e|r|a|o|b|t|l|dpr|ar|fl|bo|co)_[a-z0-9.:-]+"
    private val cloudinary = Regex("^$cloudinaryParam(?:,$cloudinaryParam)*$")
    /** Widths image sites put at the end of a name ("hero-1600", "card_800w"). */
    private val widths = "100|120|150|160|180|200|240|250|300|320|360|400|450|480|500|540|560|600|640|700|720|750|768|800|900|960|" +
        "1000|1024|1080|1200|1280|1366|1440|1500|1536|1600|1800|1920|2000|2048|2400|2560|3000|3840|4096"
    /** Playlist names that say nothing about which video it is: a stream's qualities share them. */
    private val genericPlaylist = Regex("^(master|index|playlist|prog_index|chunklist|media|stream|variant|rendition|manifest|main|video|hls|\\d+)([-_].*)?$")
    private val qualityWord = "low|medium|med|high|hq|lq|mq|hd|sd|fhd|uhd|4k|2k|small|large|big|thumb|thumbnail|preview|mini|tiny|orig|original|full|xl|xxl|lg|md|sm|xs"
    private val heights = "144|180|240|270|360|432|480|540|576|640|720|960|1080|1440|2160|4320"

    /** The address with everything that differs between copies of one thing taken out. */
    fun familyKey(item: GrabItem): String {
        val uri = runCatching { URI(item.url) }.getOrNull() ?: return item.url.substringBefore('#')
        if (item.kind == GrabKind.VIDEO || item.kind == GrabKind.STREAM || item.kind == GrabKind.AUDIO)
            GrabIdentity.known(item.url)?.let { return it.video }
        val host = GrabIdentity.host(uri)
        val path = uri.rawPath.orEmpty()
        val family = when (item.kind) {
            GrabKind.FILE -> filePath(path)
            GrabKind.IMAGE -> imagePath(path)
            else -> mediaPath(path, item.kind == GrabKind.STREAM)
        }
        val query = GrabIdentity.query(uri, item.kind, true)
        return host + family + if (item.kind == GrabKind.FILE && item.format.isNotEmpty()) GrabIdentity.withoutFormat(query) else query
    }

    private val documents = setOf("pdf", "epub", "mobi", "azw", "azw3", "kfx", "fb2", "djvu", "djv", "cbz", "cbr", "lit", "prc",
        "doc", "docx", "odt", "rtf", "txt", "ppt", "pptx", "odp", "xls", "xlsx", "ods", "csv")
    private val archives = setOf("zip", "rar", "7z", "tar", "gz", "tgz", "xz", "bz2")

    /** "guide.pdf" and "guide.epub" are one book, "source.zip" and "source.tar.gz" one archive. Anything else is itself. */
    private fun filePath(raw: String): String {
        val name = raw.substringAfterLast('/')
        val stem = name.substringBeforeLast('.', "")
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val kind = when (ext) { in documents -> "document"; in archives -> "archive"; else -> return raw }
        val whole = if (kind == "archive") stem.removeSuffix(".tar") else stem
        return if (whole.isEmpty()) raw else raw.substringBeforeLast('/', "") + "/" + whole + "." + kind
    }

    private fun imagePath(raw: String): String {
        var segs = raw.split('/').filter { it.isNotEmpty() }
        // Wikimedia: /thumb/a/ab/File.jpg/220px-File.jpg is /a/ab/File.jpg.
        val thumb = segs.indexOf("thumb")
        if (thumb >= 0 && segs.size >= thumb + 4 && WIKI_SIZE.containsMatchIn(segs.last())) segs = segs.subList(0, thumb) + segs.subList(thumb + 1, segs.size - 1)
        segs = segs.filterNot { s ->
            val l = s.lowercase(Locale.ROOT)
            // Cloudinary transformations (w_600,h_400,c_fill / f_auto / q_80) and versions (v1712345678),
            // Thumbor and imgix sizes (fit-in, 800x600, filters:…), Blogger's /s1600/ and /w800-h600/.
            cloudinary.matches(l) || VERSION_PART.matches(l) ||
                l == "fit-in" || l == "smart" || l == "trim" || l.startsWith("filters:") ||
                SIZE_PART.matches(l) || BLOGGER_SIZE.matches(l) ||
                QUALITY_PART.matches(l)
        }
        if (segs.isEmpty()) return "/"
        val last = stem(segs.last())
        return "/" + (segs.dropLast(1) + last).joinToString("/")
    }

    /** A file name without its sizes, its formats and Google's "=s1600" tail. */
    private fun stem(name: String): String {
        var s = name.substringBefore('=').lowercase(Locale.ROOT)
        // photo.jpg.webp, photo.webp: the format isn't the thing.
        repeat(2) { s = s.replace(IMAGE_ENDING, "") }
        s = s.replace(DENSITY, "")
            .replace(SIZE_TAIL, "")
            .replace(SCALED_TAIL, "")
            .replace(QUALITY_TAIL, "")
            // "hero-1600" and "card_800w", but never a camera's "IMG_1234".
            .replace(WIDTH_TAIL, "")
        return s
    }

    private fun mediaPath(raw: String, stream: Boolean): String {
        val segs = raw.split('/').filter { it.isNotEmpty() }.filterNot { s ->
            MEDIA_PART.matches(s.lowercase(Locale.ROOT))
        }
        if (segs.isEmpty()) return "/"
        if (stream) {
            // A stream's qualities each have a playlist beside (or under) its master playlist, with
            // names like index_720.m3u8 or chunklist_b2000000.m3u8: one thing. Named playlists
            // (clip1.m3u8, clip2.m3u8) are things of their own.
            val name = segs.last().lowercase(Locale.ROOT).removeSuffix(".m3u8").removeSuffix(".mpd")
                .replace(PLAYLIST_TAIL, "")
            val dir = "/" + segs.dropLast(1).joinToString("/")
            return if (genericPlaylist.matches(name)) "$dir/*.stream" else "$dir/$name.stream"
        }
        var name = segs.last().lowercase(Locale.ROOT)
            .replace(MEDIA_ENDING, "")
        repeat(4) {
            name = name.replace(MEDIA_TAIL, "")
        }
        return "/" + (segs.dropLast(1) + name).joinToString("/")
    }

    // ------------------------------------------------------------------ best first

    /** How tall a video copy says it is ("720p", "_1080.", "/480/"), or 0. */
    fun heightOf(url: String): Int = heightsSeen.of(url, ::readHeight)!!

    private fun readHeight(url: String): Int {
        val lower = url.lowercase(Locale.ROOT)
        val query = HEIGHT_ASKED
            .find(lower)?.groupValues?.get(1)?.toIntOrNull()
        if (query != null && query in 90..8640) return query
        val path = lower.substringBefore('?')
        // The short side: an upright 1080×1920 video is "1080p" as much as a wide one.
        FRAME_NAMED.find(path)?.let { return linesOf(it.groupValues[1].toInt(), it.groupValues[2].toInt()) }
        val m = HEIGHT_NAMED.findAll(path).lastOrNull()
        if (m != null) return m.groupValues[1].toInt()
        val word = QUALITY_NAMED.find(lower)?.groupValues?.get(1)
        return when (word) { "4k", "uhd" -> 2160; "2k" -> 1440; "fhd" -> 1080; "hd" -> 720; "sd" -> 480; else -> 0 }
    }

    fun bitrateOf(url: String): Int {
        val lower = url.lowercase(Locale.ROOT)
        val kb = RATE_NAMED.find(lower)?.groupValues?.get(1)?.toIntOrNull()
        if (kb != null) return kb
        val rate = RATE_ASKED.find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: return 0
        return if (rate > 50_000) rate / 1000 else rate
    }

    fun resolution(item: GrabItem) = when (item.kind) {
        GrabKind.VIDEO, GrabKind.STREAM -> linesOf(item.width, item.height).takeIf { it > 0 } ?: heightOf(item.url)
        GrabKind.IMAGE -> maxOf(item.width, item.height).takeIf { it > 0 } ?: widthHint(item.url)
        else -> 0
    }
    fun master(item: GrabItem) = item.kind == GrabKind.STREAM &&
        resolution(item) == 0 && MAIN_PLAYLIST.containsMatchIn(item.url.substringBefore('?').substringBefore('#'))

    /** The width an image address asks for (w=800, -800x600, =s1600, 800px-, _1600w), or 0. [sure]: no guessing. */
    fun widthHint(url: String, sure: Boolean = false): Int =
        if (sure) sureWidthsSeen.of(url) { readWidth(it, true) }!! else widthsSeen.of(url) { readWidth(it, false) }!!

    private fun readWidth(url: String, sure: Boolean): Int {
        val u = url.lowercase(Locale.ROOT)
        val found = listOfNotNull(
            WIDTH_ASKED.find(u)?.groupValues?.get(1),
            SIZE_INSIDE.find(u)?.groupValues?.get(1),
            GOOGLE_WIDTH.find(u)?.groupValues?.get(1),
            WIKI_WIDTH.find(u)?.groupValues?.get(1),
            // A number at the end can as well be the article's.
            if (sure) null else WIDTH_AT_END.find(u)?.groupValues?.get(1),
            CLOUDINARY_WIDTH.find(u)?.groupValues?.get(1),
        )
        return found.mapNotNull { it.toIntOrNull() }.maxOrNull() ?: 0
    }

    /** An address that asks for no particular size: usually the original, the biggest there is. */
    private fun isPlain(item: GrabItem): Boolean = widthHint(item.url) == 0 && heightOf(item.url) == 0

    private fun formatRank(item: GrabItem): Int = when (item.extension) {
        "png", "jpg", "jpeg" -> 0
        "webp" -> 1
        "avif", "heic", "heif" -> 2
        "mp4", "m4v", "m4a", "mp3" -> 0
        "webm", "weba", "opus", "ogg" -> 1
        "" -> 2
        else -> 3
    }

    /** Files come in formats, not qualities: the one most phones open first. A bigger file isn't a better one. */
    private fun fileRank(item: GrabItem): Int {
        val ext = item.extension.ifEmpty { item.format }
        val at = listOf("pdf", "epub", "docx", "doc", "odt", "pptx", "ppt", "xlsx", "xls", "zip", "7z", "rar").indexOf(ext)
        return if (at < 0) 50 else at
    }

    /** Lossless sound beats any bitrate. */
    private fun soundRank(item: GrabItem): Int = if (item.extension in setOf("flac", "wav")) 5_000 else bitrateOf(item.url)

    /**
     * Best first, by one consistent score per copy (pairwise rules could contradict each other):
     * pictures by their size in pixels, known or estimated from the address (an address that asks
     * for no size is usually the original); videos by their height; then the bigger file, the more
     * widely playable format, and what the page itself names before what was only seen on the network.
     * Worked out once per copy; the smaller score comes first.
     */
    data class Score(val notMaster: Int, val size: Long, val bytes: Long, val format: Int, val network: Int) : Comparable<Score> {
        override fun compareTo(other: Score): Int = compareValuesBy(this, other, { it.notMaster }, { -it.size }, { -it.bytes }, { it.format }, { it.network })
    }

    private fun bestFirst(sizes: Map<String, Long>, dims: Map<String, Pair<Int, Int>>, streams: Map<String, StreamInfo>, seen: Map<String, Pair<Int, Int>>): (GrabItem) -> Score {
        // An original nobody has looked at yet: as big as its address asks for, in the shape of the copy that shows it.
        fun original(i: GrabItem): Long {
            dims[i.url]?.let { return it.first.toLong() * it.second }
            if (i.width > 0 && i.height > 0) return i.width.toLong() * i.height
            val copy = seen[i.url] ?: seen[i.poster] ?: dims[i.poster]
            val area = copy?.let { it.first.toLong() * it.second } ?: 0L
            val w = widthHint(i.url, sure = true).toLong()
            return when {
                w == 0L -> maxOf(PLAIN_PIXELS, area + 1)
                copy == null || copy.first <= 0 -> w * w
                else -> w * w * copy.second / copy.first + if (w >= copy.first) 1 else 0
            }
        }
        fun pixels(i: GrabItem): Long {
            if (i.original) return original(i)
            if (i.width > 0 && i.height > 0) return i.width.toLong() * i.height
            dims[i.url]?.let { return it.first.toLong() * it.second }
            val w = i.width.takeIf { it > 0 } ?: widthHint(i.url)
            if (w > 0) return w.toLong() * w * 9 / 16
            return if (isPlain(i)) PLAIN_PIXELS else 0
        }
        return { it ->
            Score(
                notMaster = if (master(it) || streams[it.url]?.isMaster == true) 0 else 1,
                size = when (it.kind) {
                    GrabKind.IMAGE -> pixels(it)
                    GrabKind.FILE -> -fileRank(it).toLong()
                    GrabKind.AUDIO -> soundRank(it).toLong()
                    else -> resolution(it).toLong() * 100_000L + bitrateOf(it.url).coerceAtMost(99_999)
                },
                bytes = if (it.kind == GrabKind.FILE) 0 else sizes[it.url]?.takeIf { s -> s > 0 } ?: it.sizeHint.coerceAtLeast(0),
                format = formatRank(it),
                network = if (it.fromNetwork) 1 else 0,
            )
        }
    }

    /** What a picture whose address names no size is taken to be (about 1000 × 1000) until it's measured. */
    private const val PLAIN_PIXELS = 1_000_000L

    // ------------------------------------------------------------------ labels

    /** What tells one copy from another in the format list: "1920×1080 · WEBP", "720p · MP4", "Every quality · HLS". */
    fun describe(item: GrabItem, dims: Pair<Int, Int>?, isMaster: Boolean = false): String {
        val fmt = when {
            item.kind == GrabKind.STREAM && item.dash -> "DASH"
            item.kind == GrabKind.STREAM -> "HLS"
            item.extension.isNotEmpty() -> item.extension.uppercase(Locale.ROOT).replace("JPEG", "JPG")
            item.format.isNotEmpty() -> item.format.uppercase(Locale.ROOT)
            else -> null
        }
        if (item.original && dims == null) return listOfNotNull("Original", fmt).joinToString(" · ")
        val size = when (item.kind) {
            GrabKind.IMAGE -> (if (item.width > 0 && item.height > 0) item.width to item.height else dims)?.let { "${it.first}×${it.second}" }
                ?: resolution(item).takeIf { it > 0 }?.let { "$it px wide" }
            GrabKind.STREAM -> if (isMaster) "Every quality" else resolution(item).takeIf { it > 0 }?.let { "${it}p" }
            GrabKind.AUDIO -> bitrateOf(item.url).takeIf { it > 0 }?.let { "$it kbps" }
            else -> resolution(item).takeIf { it > 0 }?.let { "${it}p" }
        }
        return listOfNotNull(size, fmt).joinToString(" · ").ifEmpty { "Copy" }
    }

    /** A video that comes in several formats without saying how good each one is. */
    fun byFormat(group: GrabGroup): Boolean =
        (group.kind == GrabKind.VIDEO || group.kind == GrabKind.STREAM) && group.choices.size > 1 && group.choices.all { it.rank == 0L }

    /** "3 sizes", "2 formats", "4 qualities": what the badge on a grouped thing says. */
    fun countLabel(group: GrabGroup): String {
        val n = group.choices.size
        return when (group.kind) {
            GrabKind.IMAGE -> if (n == 1) "1 size" else if (group.alike || group.variants.any { it.original }) "$n versions" else "$n sizes"
            GrabKind.STREAM, GrabKind.VIDEO -> if (n == 1) "1 quality" else if (byFormat(group)) "$n formats" else "$n qualities"
            GrabKind.AUDIO -> if (n == 1) "1 version" else "$n versions"
            GrabKind.FILE -> if (n == 1) "1 format" else "$n formats"
        }
    }

    private val heightsSeen = Memo<Int>()
    private val widthsSeen = Memo<Int>()
    private val sureWidthsSeen = Memo<Int>()

    // Patterns, made once: these functions run for every address on a page.
    private val WIKI_SIZE = Regex("^\\d+px-")
    private val VERSION_PART = Regex("^v\\d{6,}$")
    private val SIZE_PART = Regex("^\\d{2,5}x\\d{0,5}$")
    private val BLOGGER_SIZE = Regex("^[swh]\\d{2,4}(-[a-z0-9-]+)?$")
    private val QUALITY_PART = Regex("^($qualityWord)$")
    private val IMAGE_ENDING = Regex("\\.(jpe?g|png|gif|webp|avif|bmp|heic|heif|jfif|svg)$")
    private val DENSITY = Regex("@\\dx$")
    private val SIZE_TAIL = Regex("[-_]\\d{2,5}x\\d{2,5}$")
    private val SCALED_TAIL = Regex("[-_](scaled|e\\d{10,})$")
    private val QUALITY_TAIL = Regex("[-_]($qualityWord)$")
    private val WIDTH_TAIL = Regex("(-($widths)w?|_($widths)w)$")
    private val MEDIA_PART = Regex("^(($heights)p?|$qualityWord|\\d{3,5}k|[0-9]+x[0-9]+)$")
    private val PLAYLIST_TAIL = Regex("[-_.](($heights)p?|$qualityWord|\\d{3,5}k|b\\d{4,})$")
    private val MEDIA_ENDING = Regex("\\.(mp4|m4v|webm|mkv|mov|3gp|ogv|mp3|m4a|aac|ogg|oga|opus|wav|flac|weba)$")
    private val MEDIA_TAIL = Regex("""[-_.](?:($heights)p?(?:30|60)?|$qualityWord|[0-9]{2,5}k(?:bps)?|[0-9]{2,5}x[0-9]{2,5}|h26[45]|avc|hevc|vp9|av1|[0-9]{2}fps)$""")
    private val HEIGHT_ASKED = Regex("""[?&](?:height|h|quality|res|resolution|size)=(?:[0-9]{2,5}x)?([0-9]{2,4})p?(?:&|#|$)""")
    private val FRAME_NAMED = Regex("""(?:^|[/_.-])([0-9]{3,5})x([0-9]{2,5})(?=$|[/_.-])""")
    private val HEIGHT_NAMED = Regex("""(?:^|[/_.-])($heights)p?(?:30|60)?(?=$|[/_.-])""")
    private val QUALITY_NAMED = Regex("""(?:[?&]quality=|^|[/_.-])(4k|uhd|2k|fhd|hd|sd)(?=$|[/_.&-])""")
    private val RATE_NAMED = Regex("""(?:[/_.-])([0-9]{2,5})k(?:bps)?(?=[/_.-]|$)""")
    private val RATE_ASKED = Regex("""[?&](?:br|bitrate)=([0-9]{2,9})(?:k|kbps)?(?:&|$)""")
    private val MAIN_PLAYLIST = Regex("""(?:^|/)(?:master|playlist|manifest)\.(?:m3u8|mpd)$""",
            RegexOption.IGNORE_CASE)
    private val WIDTH_ASKED = Regex("[?&](?:w|width|imwidth|maxwidth|max-w|sz|size|s)=(\\d{2,5})")
    private val SIZE_INSIDE = Regex("[-_/](\\d{2,5})x\\d{2,5}")
    private val GOOGLE_WIDTH = Regex("=[sw](\\d{2,5})")
    private val WIKI_WIDTH = Regex("/(\\d{2,5})px-")
    private val WIDTH_AT_END = Regex("[-_](\\d{3,4})w?\\.(?:jpe?g|png|webp|avif|gif)")
    private val CLOUDINARY_WIDTH = Regex("/w_(\\d{2,5})")
}
