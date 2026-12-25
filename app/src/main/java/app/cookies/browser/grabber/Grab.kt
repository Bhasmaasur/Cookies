package app.cookies.browser.grabber

import app.cookies.browser.downloads.ContentDisposition
import app.cookies.browser.downloads.DownloadLinks
import app.cookies.browser.media.MediaCandidate
import app.cookies.browser.media.MediaDetector
import app.cookies.browser.media.MediaKind
import app.cookies.browser.shields.ResourceType
import org.json.JSONArray
import java.net.URLDecoder

enum class GrabKind { VIDEO, STREAM, AUDIO, IMAGE, FILE }

/** One thing on a page that can be saved. Width/height are known for images found in the page. */
data class GrabItem(
    val url: String,
    val kind: GrabKind,
    val width: Int = 0,
    val height: Int = 0,
    val label: String = "",
    val fromNetwork: Boolean = false,
    /** For a video: the player's poster picture, if the page set one. For an original: the copy to show for it. */
    val poster: String = "",
    /** A social preview picture of the page (og:image and the like). */
    val isPagePreview: Boolean = false,
    /** The format a download button names ("epub" for "EPUB, 545 KB") when its address doesn't. */
    val format: String = "",
    /** The size the button states, in bytes, or -1. */
    val sizeHint: Long = -1,
    /** The page element it came from (a <video>, a <picture>): its other sources are copies of the same thing. */
    val group: String = "",
    /** A DASH stream (saved by the download engine, which joins its picture and sound). */
    val dash: Boolean = false,
    /** The full-size picture a small copy on the page was made from (see GrabOriginals); [poster] is that copy. */
    val original: Boolean = false,
) {
    val extension: String get() = ResourceType.extensionOf(url)
    val isMedia get() = kind == GrabKind.VIDEO || kind == GrabKind.STREAM || kind == GrabKind.AUDIO
    /**
     * Found by what the button says, not by its address ("/dl/abc123"). Such links are often counted
     * or used up by the site when opened, so nothing is fetched from them until you download.
     */
    val byLabel: Boolean get() = format.isNotEmpty() && extension !in Grabber.fileExt && extension !in Grabber.imageExt
}

/** Sorts and labels everything the page scan and the network sniffer found. */
object Grabber {
    val imageExt = setOf("jpg", "jpeg", "png", "gif", "webp", "avif", "bmp", "svg", "heic", "heif", "jfif")
    val fileExt = setOf(
        "pdf", "zip", "rar", "7z", "tar", "gz", "tgz", "xz", "bz2", "apk", "apks", "xapk", "exe", "msi", "dmg",
        "deb", "iso", "img", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "epub", "mobi",
        "azw", "azw3", "kfx", "fb2", "djvu", "djv", "cbz", "cbr", "lit", "prc",
        "csv", "txt", "rtf", "torrent", "srt", "vtt", "psd", "ai", "ttf", "otf",
    )

    /** "EPUB, 545 KB" → 558080 (see [DownloadLinks.sizeIn]). */
    fun sizeIn(text: String): Long = DownloadLinks.sizeIn(text)

    fun classify(url: String, hint: String? = null): GrabKind? {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return null
        when (MediaDetector.classify(url)) {
            MediaKind.VIDEO -> return GrabKind.VIDEO
            MediaKind.AUDIO -> return GrabKind.AUDIO
            MediaKind.STREAM -> return GrabKind.STREAM
            null -> {}
        }
        val ext = ResourceType.extensionOf(url)
        if (ext in imageExt) return GrabKind.IMAGE
        if (ext in fileExt) return GrabKind.FILE
        return when (hint) {
            "image", "bg", "meta-image" -> GrabKind.IMAGE
            "video" -> GrabKind.VIDEO
            "audio" -> GrabKind.AUDIO
            "file" -> GrabKind.FILE
            else -> null
        }
    }

    /** Parses the JSON array the page scan returns: [{u, k, w, h, l, p?}, …]. */
    fun parseScan(json: String): List<GrabItem> {
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        val out = ArrayList<GrabItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val url = o.optString("u")
            val kind = classify(url, o.optString("k")) ?: continue
            val label = o.optString("l").trim()
            val format = o.optString("f").lowercase().filter { it.isLetterOrDigit() }.take(5)
            out.add(
                GrabItem(
                    url, kind, o.optInt("w"), o.optInt("h"), label,
                    poster = o.optString("p").takeIf { it.startsWith("http") } ?: "",
                    isPagePreview = o.optString("k") == "meta-image",
                    format = format,
                    sizeHint = if (format.isNotEmpty()) sizeIn(label) else -1,
                    group = o.optString("g"),
                    dash = MediaDetector.isDash(url),
                    original = kind == GrabKind.IMAGE && o.optInt("o") == 1 && o.optString("p").startsWith("http"),
                )
            )
        }
        return out
    }

    fun key(url: String) = url.substringBefore('#')

    /** Page scan first (it knows sizes and captions), then whatever the network sniffer caught. */
    fun merge(scan: List<GrabItem>, sniffedMedia: List<MediaCandidate>, sniffedImages: List<String>): List<GrabItem> {
        val byKey = LinkedHashMap<String, GrabItem>()
        for (item in scan) {
            val k = key(item.url)
            val prev = byKey[k]
            // The page itself shows it: then it's no longer an original that has to be asked for.
            if (prev == null || (prev.width == 0 && item.width > 0) || (prev.original && !item.original)) byKey[k] = item
        }
        for (m in sniffedMedia) {
            val k = key(m.url)
            if (k in byKey) continue
            val kind = when (m.kind) { MediaKind.VIDEO -> GrabKind.VIDEO; MediaKind.AUDIO -> GrabKind.AUDIO; MediaKind.STREAM -> GrabKind.STREAM }
            byKey[k] = GrabItem(m.url, kind, label = m.pageTitle, fromNetwork = true, dash = kind == GrabKind.STREAM && MediaDetector.isDash(m.url))
        }
        for (u in sniffedImages) {
            val k = key(u)
            if (k !in byKey) byKey[k] = GrabItem(u, GrabKind.IMAGE, fromNetwork = true)
        }
        return GrabOriginals.added(byKey.values.sortedBy { it.kind.ordinal })
    }

    /** The best stand-in picture for media that has none of its own: a video poster, else the page's preview image. */
    fun pagePreview(scan: List<GrabItem>): String? =
        scan.firstOrNull { it.poster.isNotEmpty() }?.poster ?: scan.firstOrNull { it.isPagePreview }?.url

    /** The site's own icon, which the browser asks for on every page. */
    private val siteIcon = Regex("""/(favicon|apple-touch-icon)[^/]*$|\.ico$""", RegexOption.IGNORE_CASE)

    /** Tiny images are icons, spacers and tracking pixels: hidden unless asked for. */
    fun isSmall(item: GrabItem, bytes: Long?): Boolean {
        if (item.kind != GrabKind.IMAGE) return false
        if (siteIcon.containsMatchIn(item.url.substringBefore('?'))) return true
        if (item.width > 0 && item.height > 0 && maxOf(item.width, item.height) < 150) return true
        if (bytes != null && bytes in 1..6_000) return true
        return false
    }

    private fun clean(s: String) =
        s.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001f]"), " ").replace(Regex("\\s+"), " ").trim().take(60)

    /** A name made by a machine: letters, digits and capitals change places with no word among them. */
    internal fun looksRandom(stem: String): Boolean {
        if (stem.length < 10 || !stem.all { it.isLetterOrDigit() || it == '-' || it == '_' }) return false
        if (Regex("[a-z]{5}|[A-Z]?[a-z]{4}(?![a-z0-9])").containsMatchIn(stem) && !Regex("^[0-9a-f-]+$").matches(stem)) return false
        fun kind(c: Char) = when { c.isDigit() -> 0; c.isUpperCase() -> 1; c.isLowerCase() -> 2; else -> 3 }
        val changes = stem.zipWithNext().count { (a, b) -> kind(a) != kind(b) && kind(a) != 3 && kind(b) != 3 }
        return changes >= maxOf(4, stem.length / 4)
    }

    /** A sensible file name: the URL's own name when it has one, otherwise the caption or page title. */
    fun fileName(item: GrabItem, pageTitle: String, index: Int): String {
        if (item.kind == GrabKind.STREAM || (item.isMedia && item.extension.isEmpty())) {
            val kind = when (item.kind) { GrabKind.AUDIO -> MediaKind.AUDIO; GrabKind.STREAM -> MediaKind.STREAM; else -> MediaKind.VIDEO }
            return MediaDetector.fileNameFor(item.url, kind, item.label.ifBlank { pageTitle })
        }
        val suffix = if (index > 0) " $index" else ""
        if (item.byLabel) {
            // A button like "EPUB, 545 KB": the page's title, with the format it names. The site's own
            // file name replaces this when the download starts, if it sends one.
            return DownloadLinks.fileNameFor(pageTitle, item.label, item.format, index)
        }
        val last = item.url.substringBefore('?').substringBefore('#').trimEnd('/').substringAfterLast('/')
        val decoded = runCatching { URLDecoder.decode(last.replace("+", "%2B"), "UTF-8") }.getOrDefault(last)
        val named = ContentDisposition.sanitize(decoded)
        // "gtSaDNocHw1J5g6T.mp4" says nothing: the video's caption or the page's title does.
        val title = item.label.ifBlank { pageTitle }
        if (named != null && item.isMedia && title.isNotBlank() && looksRandom(named.substringBeforeLast('.')))
            return MediaDetector.fileNameFor(item.url, if (item.kind == GrabKind.AUDIO) MediaKind.AUDIO else MediaKind.VIDEO, title)
        if (named != null && named.contains('.') && named.length > 2) return named
        val base = clean(item.label.ifBlank { pageTitle }).ifBlank { "file" }
        return base + suffix + (if (item.kind == GrabKind.IMAGE && item.extension.isNotEmpty()) ".${item.extension}" else "")
    }
}
