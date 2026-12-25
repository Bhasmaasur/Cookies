package app.cookies.browser.downloads

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** One file catalogue for direct links, page results and the final name in Downloads. */
internal object LinkFormats {
    private val extensions = buildMap<String, FileKind> {
        fun register(kind: FileKind, names: String) = names.split(' ').forEach { put(it, kind) }
        register(FileKind.IMAGE, "jpg jpeg jpe jfif png apng gif webp avif heic heif bmp tif tiff svg ico dng jxl")
        register(FileKind.VIDEO, "mp4 mkv webm mov avi m4v 3gp m3u8 mpd flv ogv mpg mpeg wmv")
        register(FileKind.AUDIO, "mp3 m4a aac flac wav ogg oga opus weba aiff wma amr")
        register(FileKind.DOCUMENT, "pdf epub doc docx xls xlsx ppt pptx txt csv tsv odt ods odp rtf md json xml srt vtt vcf ics " +
            "mobi azw azw3 kfx fb2 djvu djv cbz cbr lit prc")
        register(FileKind.ARCHIVE, "zip rar 7z tar gz tgz bz2 xz zst iso")
        register(FileKind.APP, "apk apks xapk apkm aab")
        register(FileKind.OTHER, "img bin exe msi dmg deb psd ai eps ttf otf woff woff2")
        put("torrent", FileKind.TORRENT)
    }
    private val mimeExtensions = mapOf(
        "image/jpeg" to "jpg", "image/png" to "png", "image/gif" to "gif", "image/webp" to "webp",
        "image/avif" to "avif", "image/heif" to "heif", "image/heic" to "heic", "image/tiff" to "tiff",
        "image/svg+xml" to "svg", "image/apng" to "apng", "image/bmp" to "bmp",
        "application/pdf" to "pdf", "application/epub+zip" to "epub", "application/zip" to "zip",
        "application/x-7z-compressed" to "7z", "application/vnd.rar" to "rar", "application/gzip" to "gz",
        "application/vnd.android.package-archive" to "apk", "application/x-bittorrent" to "torrent",
        "application/msword" to "doc", "application/vnd.ms-excel" to "xls", "application/vnd.ms-powerpoint" to "ppt",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" to "docx",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" to "xlsx",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation" to "pptx",
        "audio/mpeg" to "mp3", "audio/mp4" to "m4a", "audio/ogg" to "ogg", "audio/flac" to "flac",
        "audio/wav" to "wav", "video/mp4" to "mp4", "video/webm" to "webm", "video/quicktime" to "mov",
        "text/plain" to "txt", "text/csv" to "csv", "application/json" to "json",
    )

    fun type(raw: String?) = raw?.substringBefore(';')?.trim()?.lowercase()?.takeIf { '/' in it }
    private fun ext(name: String) = name.substringAfterLast('.', "").lowercase()
    fun fromName(name: String) = extensions[ext(name)]
    fun direct(url: String): Boolean = fromName(url.toHttpUrlOrNull()?.pathSegments?.lastOrNull().orEmpty()) != null

    fun fromMime(mime: String?): FileKind? {
        val m = type(mime) ?: return null
        return when {
            isPageType(m) -> null
            m.contains("mpegurl") || m == "application/dash+xml" || m.startsWith("video/") -> FileKind.VIDEO
            m.startsWith("image/") -> FileKind.IMAGE
            m.startsWith("audio/") -> FileKind.AUDIO
            m.startsWith("text/") || m.contains("document") -> FileKind.DOCUMENT
            m in mimeExtensions -> extensions.getValue(mimeExtensions.getValue(m))
            m.contains("zip") || m.contains("compressed") || m.contains("x-tar") -> FileKind.ARCHIVE
            m == "application/octet-stream" -> FileKind.OTHER
            else -> null
        }
    }

    fun kind(name: String, mime: String? = null): FileKind {
        val named = fromName(name)
        val served = fromMime(mime)
        return when {
            named == FileKind.APP || served == FileKind.APP -> FileKind.APP
            served == FileKind.IMAGE -> FileKind.IMAGE
            type(mime) == "application/pdf" -> FileKind.DOCUMENT
            else -> named ?: served ?: FileKind.OTHER
        }
    }

    /** HttpUrl already decoded the path once. Keep literal plus and percent characters. */
    fun name(url: HttpUrl, suggested: String? = null, mime: String? = null): String {
        val path = ContentDisposition.sanitize(url.pathSegments.lastOrNull().orEmpty()) ?: "download"
        val queryName = listOf("filename", "file", "download", "name").firstNotNullOfOrNull { key ->
            url.queryParameter(key)?.let(ContentDisposition::sanitize)?.takeIf { fromName(it) != null }
        }
        val format = listOf("format", "fm", "ext").firstNotNullOfOrNull { key ->
            url.queryParameter(key)?.lowercase()?.takeIf { extensions[it] == FileKind.IMAGE }
        }
        val explicit = suggested?.let(ContentDisposition::sanitize)
        val name = explicit ?: if (fromName(path) != null) path else queryName ?: path
        val candidate = when {
            explicit != null || format == null -> name
            format == "gif" && fromName(name) in setOf(FileKind.IMAGE, FileKind.VIDEO) -> withType(name, "image/gif")
            fromName(name) == null -> "$name.$format"
            else -> name
        }
        return withType(candidate, mime)
    }

    fun withType(name: String, mime: String?): String {
        val suffix = mimeExtensions[type(mime) ?: return name] ?: return name
        val old = ext(name)
        if (old == suffix || old in setOf("jpeg", "jpe", "jfif") && suffix == "jpg" ||
            old == "tif" && suffix == "tiff") return name
        val usefulType = extensions[suffix] == FileKind.IMAGE || suffix == "pdf"
        val replace = old in setOf("bin", "php", "aspx", "ashx", "jsp", "cgi", "download") ||
            (usefulType && extensions[old] == FileKind.IMAGE) ||
            (suffix == "gif" && extensions[old] != FileKind.APP && (extensions[old] == FileKind.VIDEO || extensions[old] == null)) ||
            (old == "gif" && extensions[suffix] == FileKind.VIDEO)
        if (old.isNotBlank() && !replace) return name
        val stem = if (replace) name.substringBeforeLast('.') else name
        return stem.take(179 - suffix.length) + "." + suffix
    }

    // A number of animation hosts send a video type and even a .mp4 filename for GIF bytes.
    // Conversely, a .gif URL may serve a video rendition. Never just rename an MP4 to GIF.
    fun detectedType(bytes: ByteArray, declared: String?, name: String): String? {
        val detected = signature(bytes)
        if (detected == "image/gif") return detected
        if (declared == "image/gif" || name.endsWith(".gif", true)) {
            if (detected != null) return detected
            val head = String(bytes, Charsets.ISO_8859_1)
            if (head.startsWith("ftyp", 4)) {
                return when (head.drop(8).take(4)) {
                    "avif", "avis" -> "image/avif"
                    "heic", "heix" -> "image/heic"
                    else -> "video/mp4"
                }
            }
            if (head.startsWith("\u001a\u0045\u00df\u00a3")) return "video/webm"
        }
        return declared
    }

    /** A short prefix is enough on hosts that send only a generic content type. */
    fun signature(bytes: ByteArray): String? {
        val head = String(bytes, 0, minOf(bytes.size, 12), Charsets.ISO_8859_1)
        return when {
            head.startsWith("GIF87a") || head.startsWith("GIF89a") -> "image/gif"
            head.startsWith("%PDF-") -> "application/pdf"
            head.startsWith("\u0089PNG\r\n\u001a\n") -> "image/png"
            head.startsWith("\u00ff\u00d8\u00ff") -> "image/jpeg"
            head.startsWith("RIFF") && head.drop(8) == "WEBP" -> "image/webp"
            else -> null
        }
    }
}

internal enum class LinkFilter(val label: String) {
    PHOTOS("Photos"), GIFS("GIFs"), PDF("PDFs"), DOCS("Documents"),
    AUDIO("Audio"), VIDEO("Videos"), ARCHIVES("Archives"), OTHER("Other files");

    companion object {
        fun of(file: PageFile): LinkFilter = when (file.kind) {
            FileKind.IMAGE -> if (file.mime == "image/gif" || file.name.endsWith(".gif", true)) GIFS else PHOTOS
            FileKind.DOCUMENT -> if (file.mime == "application/pdf" || file.name.endsWith(".pdf", true)) PDF else DOCS
            FileKind.AUDIO -> AUDIO
            FileKind.VIDEO -> VIDEO
            FileKind.ARCHIVE -> ARCHIVES
            else -> OTHER
        }
    }
}
