package app.cookies.browser.downloads

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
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
        // One ordinary GET works on page hosts and file servers that reject range probes.
        // Close file responses after headers (or a short signature) without buffering the download.
        val request = Request.Builder().url(url).header("User-Agent", userAgent).build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw HttpStatusException(resp.code)
            val base = resp.request.url
            val disposition = resp.header("Content-Disposition")
            val attachment = disposition?.substringBefore(';')?.trim().equals("attachment", true)
            val type = LinkFormats.type(resp.header("Content-Type"))
            val generic = type == null || type == "application/octet-stream" || type == "binary/octet-stream"
            val sample = if (generic) resp.peekBody(1024).bytes() else byteArrayOf()
            val html = isPageType(type) || (generic && looksLikeHtml(String(sample, Charsets.UTF_8)))
            if (!html || attachment) {
                val mime = LinkFormats.signature(sample) ?: type
                val name = LinkFormats.name(base, ContentDisposition.fileName(disposition), mime)
                val total = resp.header("Content-Range")?.substringAfter('/')?.toLongOrNull()
                    ?: resp.body?.contentLength() ?: -1L
                return@withContext LinkKind.File(PageFile(base.toString(), name, kindOf(name, mime), total,
                    mime, linkUrl = url.takeIf { it != base.toString() }))
            }
            val page = resp.peekBody(3L shl 20).string()
            LinkKind.Page(base.toString(), titleOf(page), scanHtml(page, base))
        }
    }

    companion object {
        internal val SIGN_IN_PAGE = Regex("""[/?&=._-](log-?in|sign-?in|signon|auth|authenticate|account/login|users/sign_in)([/?&#=._-]|$)""", RegexOption.IGNORE_CASE)
        internal val SIGN_IN_TITLE = Regex("""\b(log ?in|sign ?in|войти|anmelden|connexion|iniciar sesi)""", RegexOption.IGNORE_CASE)
        private val ANCHOR = Regex("""<a\b([^>]*)>([\s\S]{0,600}?)</a>""", RegexOption.IGNORE_CASE)
        private val TAGS = Regex("""<[^>]+>""")
        private val META = Regex("""<meta\b[^>]*>""", RegexOption.IGNORE_CASE)
        private val ATTR = Regex("""(?<![a-zA-Z0-9:_-])([a-zA-Z0-9:_-]{1,64})\s*=\s*("([^"]*)"|'([^']*)'|([^\s"'<>]+))""")
        private val TAG = Regex("""<(img|video|audio|source|a|link|embed|object|iframe|base)\b[^>]*>""", RegexOption.IGNORE_CASE)
        private val TITLE = Regex("""<title[^>]*>([^<]{1,200})</title>""", RegexOption.IGNORE_CASE)
        private val JUNK = Regex("""favicon|sprite|spacer|pixel|1x1|blank\.gif|/icons?/|apple-touch|emoji|avatar_?default""", RegexOption.IGNORE_CASE)
        private val DOWNLOAD = Regex("""\sdownload(?=\s|=|/?>)""", RegexOption.IGNORE_CASE)
        private val SPACE = Regex("""\s+""")

        fun kindOf(name: String, mime: String? = null): FileKind = LinkFormats.kind(name, mime)

        private fun attrs(tag: String): Map<String, String> =
            ATTR.findAll(tag).associate { m ->
                m.groupValues[1].lowercase() to unescape(m.groupValues[3].ifEmpty { m.groupValues[4] }.ifEmpty { m.groupValues[5] })
            }

        private fun unescape(s: String) = s.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&#x2F;", "/")

        fun titleOf(html: String): String? =
            (metaContent(html, "og:title") ?: TITLE.find(html)?.groupValues?.get(1))?.trim()?.let(::unescape)?.ifBlank { null }

        private fun metaContent(html: String, key: String): String? = META.findAll(html).map { attrs(it.value) }
            .firstOrNull { (it["property"] ?: it["name"])?.lowercase() == key }?.get("content")

        private fun largest(srcset: String?) = srcset?.split(',')?.asSequence()
            ?.map { it.trim().split(SPACE, limit = 2) }
            ?.filter { it.first().isNotBlank() && !it.first().startsWith("data:", true) }
            ?.maxByOrNull { it.getOrNull(1)?.dropLast(1)?.toFloatOrNull() ?: 0f }?.first()

        /** Match actual assets, preserving signed queries. Fragment-only variants share a row. */
        fun scanHtml(html: String, base: HttpUrl): List<PageFile> {
            val out = LinkedHashMap<String, PageFile>()
            val title = titleOf(html)
            var root = base
            fun resolve(raw: String?): HttpUrl? {
                val path = raw?.trim()?.takeIf { it.isNotEmpty() && !it.startsWith('#') } ?: return null
                val u = root.resolve(path) ?: return null
                if (u.username.isNotEmpty() || u.password.isNotEmpty()) return null
                return u.newBuilder().fragment(null).build()
            }
            fun add(raw: String?, hint: FileKind? = null, suggested: String? = null, type: String? = null,
                    button: Boolean = false, size: Long = -1) {
                if (out.size >= 160) return
                val u = resolve(raw) ?: return
                val s = u.toString()
                if (!button && JUNK.containsMatchIn(u.encodedPath)) return
                val mime = LinkFormats.type(type)
                val name = LinkFormats.name(u, suggested, mime)
                val kind = when {
                    LinkFormats.fromName(u.pathSegments.last()) == FileKind.APP -> FileKind.APP
                    else -> LinkFormats.fromName(name) ?: LinkFormats.fromMime(mime) ?: hint ?: return
                }
                if (s !in out || (button && !out.getValue(s).byLabel)) {
                    out[s] = PageFile(s, name, kind, size, mime, byLabel = button)
                }
            }
            // Social cards are useful on sites that build the rest of the page with JavaScript.
            for (m in META.findAll(html)) {
                val a = attrs(m.value)
                val kind = when ((a["property"] ?: a["name"])?.lowercase()) {
                    "og:video:secure_url", "og:video:url", "og:video", "twitter:player:stream" -> FileKind.VIDEO
                    "og:image:secure_url", "og:image:url", "og:image", "twitter:image", "twitter:image:src" -> FileKind.IMAGE
                    "og:audio", "og:audio:url", "og:audio:secure_url" -> FileKind.AUDIO
                    else -> continue
                }
                add(a["content"], kind)
                if (out.size >= 32) break
            }
            // Preserve the existing priority of a page's video over its cover.
            val social = out.values.sortedBy { it.kind != FileKind.VIDEO }
            out.clear()
            social.forEach { out[it.url] = it }
            var hasBase = false
            for (m in TAG.findAll(html)) {
                val a = attrs(m.value)
                val mime = LinkFormats.type(a["type"])
                when (m.groupValues[1].lowercase()) {
                    "base" -> if (!hasBase) resolve(a["href"])?.let { root = it; hasBase = true }
                    "img", "source" -> {
                        val best = largest(a["data-srcset"] ?: a["srcset"])
                        val source = best ?: a["data-original"] ?: a["data-src"] ?: a["data-lazy-src"] ?: a["src"]
                        val image = best != null || m.groupValues[1].equals("img", true)
                        add(source, if (image) FileKind.IMAGE else FileKind.VIDEO, type = mime)
                    }
                    "video" -> { add(a["src"], FileKind.VIDEO); add(a["poster"], FileKind.IMAGE) }
                    "audio" -> add(a["src"], FileKind.AUDIO)
                    "a" -> {
                        val button = "download" in a || DOWNLOAD.containsMatchIn(m.value)
                        add(a["href"], if (button) FileKind.OTHER else null, a["download"], mime, button)
                    }
                    "object" -> add(a["data"], type = mime)
                    "embed", "iframe" -> add(a["src"], type = mime)
                    "link" -> if (a["rel"].equals("image_src", true)) add(a["href"], FileKind.IMAGE)
                }
                if (out.size >= 160) break
            }
            // Buttons labelled "Download PDF" or "GIF, 2 MB" can point at opaque addresses.
            for (m in ANCHOR.findAll(html)) {
                val a = attrs(m.groupValues[1])
                val u = resolve(a["href"]) ?: continue
                val text = unescape(TAGS.replace(m.groupValues[2], " ")).trim().ifEmpty { a["aria-label"].orEmpty() }
                val format = DownloadLinks.formatNamed(text, u.encodedPath + (u.encodedQuery?.let { "?$it" } ?: "")) ?: continue
                val existing = out[u.toString()]
                if (existing != null && existing.kind != FileKind.OTHER) continue
                val name = DownloadLinks.fileNameFor(title, text, format)
                out[u.toString()] = PageFile(u.toString(), name, kindOf(name), DownloadLinks.sizeIn(text), byLabel = true)
                if (out.size >= 160) break
            }
            return out.values.toList()
        }
    }
}
