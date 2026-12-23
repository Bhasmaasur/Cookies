package app.cookies.browser.downloads

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/** What kind of file a link holds, for its icon and for "download all photos". */
enum class FileKind { IMAGE, VIDEO, AUDIO, DOCUMENT, ARCHIVE, TORRENT, APP, OTHER }

/**
 * One downloadable file found behind a link or on a page. [linkUrl] is the link it came from when
 * that redirected here: the download starts again from it if this address only worked once.
 */
data class PageFile(
    val url: String, val name: String, val kind: FileKind, val bytes: Long = -1, val mime: String? = null,
    val linkUrl: String? = null,
    /** Found by what its button says ("EPUB, 545 KB"): fetched with one request, its size is the button's. */
    val byLabel: Boolean = false,
)

/** What a link turned out to be before anything is downloaded. */
sealed interface LinkKind {
    /** The link itself is a file (a photo, PDF, archive, .torrent …). */
    data class File(val file: PageFile) : LinkKind
    /** A web page: [files] are the photos, videos and documents found in it. */
    data class Page(val url: String, val title: String?, val files: List<PageFile>) : LinkKind {
        /** The link led to a sign-in page: the file is there for signed-in visitors only. */
        val isSignIn: Boolean get() = LinkInspector.SIGN_IN_PAGE.containsMatchIn(url.substringBefore('#')) ||
            title?.let { LinkInspector.SIGN_IN_TITLE.containsMatchIn(it) } == true
    }
}

/**
 * Looks at a link the way a download manager does: asks the server what's there (without
 * downloading it), and when it's a page, reads the page for the files it shows or links to.
 */
class LinkInspector(private val client: OkHttpClient) {

    suspend fun inspect(url: String, userAgent: String): LinkKind = withContext(Dispatchers.IO) {
        // A one-byte range answers "what is this, and how big" without fetching the file.
        val head = Request.Builder().url(url).header("User-Agent", userAgent).header("Range", "bytes=0-0").build()
        client.newCall(head).execute().use { resp ->
            if (!resp.isSuccessful && resp.code != 416) throw HttpStatusException(resp.code)
            val finalUrl = resp.request.url.toString()
            val type = resp.header("Content-Type")?.substringBefore(';')?.trim()?.lowercase()
            val isPage = type == null || type == "text/html" || type == "application/xhtml+xml"
            if (!isPage) {
                val total = resp.header("Content-Range")?.substringAfter('/')?.toLongOrNull()
                    ?: resp.header("Content-Length")?.toLongOrNull()?.takeIf { resp.code == 200 } ?: -1
                val name = ContentDisposition.fileName(resp.header("Content-Disposition"))
                    ?: android.webkit.URLUtil.guessFileName(finalUrl, null, type)
                return@withContext LinkKind.File(PageFile(finalUrl, name, kindOf(name, type), total, type, linkUrl = url.takeIf { it != finalUrl }))
            }
        }
        val page = Request.Builder().url(url).header("User-Agent", userAgent).build()
        client.newCall(page).execute().use { resp ->
            if (!resp.isSuccessful) throw HttpStatusException(resp.code)
            val base = resp.request.url
            // Pages are read up to 3 MB: plenty for the tags that matter, and safe on memory.
            val html = resp.body?.source()?.let { src -> src.request(3L shl 20); src.buffer.clone().readUtf8() }.orEmpty()
            LinkKind.Page(base.toString(), titleOf(html), scanHtml(html, base))
        }
    }

    companion object {
        internal val SIGN_IN_PAGE = Regex("""[/?&=._-](log-?in|sign-?in|signon|auth|authenticate|account/login|users/sign_in)([/?&#=._-]|$)""", RegexOption.IGNORE_CASE)
        internal val SIGN_IN_TITLE = Regex("""\b(log ?in|sign ?in|войти|anmelden|connexion|iniciar sesi)""", RegexOption.IGNORE_CASE)
        private val ANCHOR = Regex("""<a\b([^>]*)>([\s\S]{0,600}?)</a>""", RegexOption.IGNORE_CASE)
        private val TAGS = Regex("""<[^>]+>""")
        private val EXT_KIND = buildMap {
            listOf("jpg", "jpeg", "png", "gif", "webp", "avif", "heic", "bmp").forEach { put(it, FileKind.IMAGE) }
            listOf("mp4", "mkv", "webm", "mov", "avi", "m4v", "3gp", "m3u8").forEach { put(it, FileKind.VIDEO) }
            listOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus").forEach { put(it, FileKind.AUDIO) }
            listOf("pdf", "epub", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "odt", "rtf",
                "mobi", "azw", "azw3", "kfx", "fb2", "djvu", "djv", "cbz", "cbr", "lit", "prc").forEach { put(it, FileKind.DOCUMENT) }
            listOf("zip", "rar", "7z", "tar", "gz", "xz", "iso").forEach { put(it, FileKind.ARCHIVE) }
            listOf("apk", "apks", "xapk").forEach { put(it, FileKind.APP) }
            put("torrent", FileKind.TORRENT)
        }

        fun kindOf(name: String, mime: String? = null): FileKind {
            EXT_KIND[name.substringAfterLast('.', "").lowercase()]?.let { return it }
            val m = mime.orEmpty()
            return when {
                m.startsWith("image/") -> FileKind.IMAGE
                m.startsWith("video/") || m.contains("mpegurl") -> FileKind.VIDEO
                m.startsWith("audio/") -> FileKind.AUDIO
                m == "application/pdf" || m.startsWith("text/") || m.contains("document") -> FileKind.DOCUMENT
                m == "application/x-bittorrent" -> FileKind.TORRENT
                m.contains("zip") || m.contains("compressed") || m.contains("x-tar") -> FileKind.ARCHIVE
                m == "application/vnd.android.package-archive" -> FileKind.APP
                else -> FileKind.OTHER
            }
        }

        private val META = Regex("""<meta\b[^>]*>""", RegexOption.IGNORE_CASE)
        private val ATTR = Regex("""([a-zA-Z:_-]+)\s*=\s*("([^"]*)"|'([^']*)')""")
        private val TAG = Regex("""<(img|video|audio|source|a|link)\b[^>]*>""", RegexOption.IGNORE_CASE)
        private val TITLE = Regex("""<title[^>]*>([^<]{1,200})</title>""", RegexOption.IGNORE_CASE)
        /** Little pictures every page has that nobody wants to save. */
        private val JUNK = Regex("""favicon|sprite|spacer|pixel|1x1|blank\.gif|/icons?/|apple-touch|emoji|avatar_?default|\.svg(\?|$)""", RegexOption.IGNORE_CASE)

        private fun attrs(tag: String): Map<String, String> =
            ATTR.findAll(tag).associate { m -> m.groupValues[1].lowercase() to unescape(m.groupValues[3].ifEmpty { m.groupValues[4] }) }

        private fun unescape(s: String) = s.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&#x2F;", "/")

        fun titleOf(html: String): String? =
            (metaContent(html, "og:title") ?: TITLE.find(html)?.groupValues?.get(1))?.trim()?.let(::unescape)?.ifBlank { null }

        private fun metaContent(html: String, key: String): String? = META.findAll(html).map { attrs(it.value) }
            .firstOrNull { (it["property"] ?: it["name"])?.lowercase() == key }?.get("content")

        /** The photos, videos, audio and files a page shows or links to, best first. */
        fun scanHtml(html: String, base: HttpUrl): List<PageFile> {
            val out = LinkedHashMap<String, PageFile>()
            fun add(raw: String?, hint: FileKind? = null) {
                val v = raw?.trim().orEmpty()
                if (v.isEmpty() || v.startsWith("data:") || v.startsWith("blob:") || v.startsWith("javascript:") || v.startsWith("#")) return
                val u = base.resolve(v) ?: return
                if (u.scheme != "https" && u.scheme != "http") return
                val s = u.toString()
                if (s in out || JUNK.containsMatchIn(s)) return
                val name = u.pathSegments.lastOrNull { it.isNotEmpty() }?.let { java.net.URLDecoder.decode(it, "UTF-8") } ?: u.host
                val byExt = EXT_KIND[name.substringAfterLast('.', "").lowercase()]
                val kind = byExt ?: hint ?: return
                out[s] = PageFile(s, if (name.contains('.')) name else "$name.${defaultExt(kind)}", kind)
            }
            // What the page says it's about comes first: its share picture, video and sound.
            for (key in listOf("og:video:secure_url", "og:video:url", "og:video", "twitter:player:stream")) add(metaContent(html, key), FileKind.VIDEO)
            for (key in listOf("og:image:secure_url", "og:image:url", "og:image", "twitter:image", "twitter:image:src")) add(metaContent(html, key), FileKind.IMAGE)
            add(metaContent(html, "og:audio"), FileKind.AUDIO)
            for (m in TAG.findAll(html)) {
                val a = attrs(m.value)
                when (m.groupValues[1].lowercase()) {
                    "img" -> {
                        // The largest picture in srcset, else the plain source (lazy pages use data-src).
                        val best = (a["srcset"] ?: a["data-srcset"])?.split(',')?.map { it.trim().split(Regex("\\s+")) }
                            ?.maxByOrNull { p -> p.getOrNull(1)?.dropLast(1)?.toFloatOrNull() ?: 0f }?.firstOrNull()
                        add(best ?: a["data-src"] ?: a["src"], FileKind.IMAGE)
                    }
                    "video" -> { add(a["src"], FileKind.VIDEO); add(a["poster"], FileKind.IMAGE) }
                    "audio" -> add(a["src"], FileKind.AUDIO)
                    "source" -> add(a["src"], if (a["type"]?.startsWith("audio") == true) FileKind.AUDIO else FileKind.VIDEO)
                    "a" -> add(a["href"]) // only links whose name says they're a file
                    "link" -> if (a["rel"]?.contains("image_src") == true) add(a["href"], FileKind.IMAGE)
                }
                if (out.size >= 80) break
            }
            // Download buttons whose address doesn't name the file ("/dl/abc123"): their text does.
            val title = titleOf(html)
            for (m in ANCHOR.findAll(html)) {
                if (out.size >= 80) break
                val href = attrs("<a ${m.groupValues[1]}>")["href"] ?: continue
                val u = base.resolve(href.trim()) ?: continue
                if (u.scheme != "https" && u.scheme != "http") continue
                val s = u.toString()
                if (s in out) continue
                val text = unescape(TAGS.replace(m.groupValues[2], " "))
                val format = DownloadLinks.formatNamed(text, u.encodedPath + (u.encodedQuery?.let { "?$it" } ?: "")) ?: continue
                if (EXT_KIND.containsKey(u.pathSegments.lastOrNull().orEmpty().substringAfterLast('.', "").lowercase())) continue
                val name = DownloadLinks.fileNameFor(title, text, format)
                out[s] = PageFile(s, name, kindOf(name), DownloadLinks.sizeIn(text), byLabel = true)
            }
            return out.values.toList()
        }

        private fun defaultExt(kind: FileKind) = when (kind) {
            FileKind.IMAGE -> "jpg"; FileKind.VIDEO -> "mp4"; FileKind.AUDIO -> "mp3"; else -> "bin"
        }
    }
}
