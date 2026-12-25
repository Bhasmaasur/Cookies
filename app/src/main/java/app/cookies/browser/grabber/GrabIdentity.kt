package app.cookies.browser.grabber

import java.net.URI
import java.util.Locale

/** Comparison only. Keep the original address intact for preview and download. */
internal object GrabIdentity {
    private val changing = setOf(
        "signature", "sig", "expires", "expire", "policy", "key-pair-id", "token", "auth_key",
        "bytestart", "byteend", "range", "oh", "oe", "_nc_ohc", "_nc_ht", "_nc_sid",
        "fbclid", "gclid", "cachebuster", "cache_buster", "cb", "x-amz-signature",
        "x-amz-date", "x-amz-expires", "x-amz-credential", "x-amz-security-token",
        "x-goog-signature", "x-goog-credential", "x-goog-date", "x-goog-expires",
    )
    private val transforms = setOf(
        "width", "height", "w", "h", "dpr", "quality", "q", "format", "fmt", "fm", "fit", "crop",
        "size", "sz", "s", "res", "resolution", "bitrate", "br", "fps", "codec", "itag", "mime",
        "auto", "imwidth", "maxwidth", "maxheight", "max-w", "max-h", "resize", "scale", "rect",
    )
    private val imageTransforms = setOf("f", "ixid", "ixlib")
    private val generic = setOf("video", "audio", "download", "file", "get", "stream", "play", "media",
        "image", "proxy", "thumbnail", "asset", "index", "videoplayback", "photo", "display", "view")
    private val sharded = Regex("""^(cdn|img|images|media|video|static)[-]?[0-9]{1,3}\.(.+\..+)$""")
    private val byteRange = Regex("""[?&](?:bytestart|byteend|range)=""", RegexOption.IGNORE_CASE)

    fun partial(item: GrabItem) = byteRange.containsMatchIn(item.url)

    fun host(uri: URI): String {
        val h = (uri.host ?: uri.rawAuthority.orEmpty()).lowercase(Locale.ROOT).removePrefix("www.")
        val common = when {
            h.endsWith(".cdninstagram.com") -> "cdninstagram.com"
            h.endsWith(".fbcdn.net") -> "fbcdn.net"
            h.matches(Regex("""lh[3-6]\.googleusercontent\.com""")) -> "lh.googleusercontent.com"
            else -> sharded.matchEntire(h)?.let { it.groupValues[1] + "." + it.groupValues[2] } ?: h
        }
        return common + if (uri.port > 0) ":" + uri.port else ""
    }

    fun query(uri: URI, kind: GrabKind, family: Boolean): String {
        val params = uri.rawQuery?.split('&') ?: return ""
        val path = uri.rawPath.orEmpty().trimEnd('/').substringAfterLast('/').substringBefore('.').lowercase(Locale.ROOT)
        // Opaque download routes can use a token as the only identifier. Never collapse those.
        val named = path.isNotBlank() && path !in generic || params.any {
            it.substringBefore('=').lowercase(Locale.ROOT) in setOf("id","v","video_id","file","fileid","src","media","url","photo","key")
        }
        val keep = params.filter { part ->
            val n = part.substringBefore('=').lowercase(Locale.ROOT)
            when {
                n.isBlank() || n.startsWith("utm_") || n == "gclid" || n == "fbclid" -> false
                named && n in changing -> false
                kind == GrabKind.FILE || !family -> true
                n in transforms -> false
                kind == GrabKind.IMAGE && path !in generic && n in imageTransforms -> false
                kind == GrabKind.IMAGE && n == "name" && uri.host == "pbs.twimg.com" -> false
                else -> true
            }
        }.sorted()
        return if (keep.isEmpty()) "" else keep.joinToString("&", prefix = "?")
    }

    private val formatParam = Regex("(?<=[?&])(?:convertedto|format|fmt|ext|extension|filetype)=[^&]*&?", RegexOption.IGNORE_CASE)

    /** "/dl/x1?convertedTo=pdf" and "/dl/x1" are one book: what differs is only the format its button names. */
    fun withoutFormat(query: String): String = query.replace(formatParam, "").trimEnd('?', '&')

    /** URLs for the same rendition can carry different expiries, byte offsets and tracking tags. */
    fun copyKey(item: GrabItem): String {
        val uri = runCatching { URI(item.url) }.getOrNull() ?: return Grabber.key(item.url)
        return item.kind.name + "|" + host(uri) + uri.rawPath + query(uri, item.kind, false)
    }

    fun preferred(old: GrabItem, next: GrabItem): GrabItem {
        val a = partial(old)
        val b = partial(next)
        return when {
            a != b -> if (a) next else old
            old.fromNetwork != next.fromNetwork -> if (old.fromNetwork) next else old
            old.width > 0 && next.width <= 0 -> old
            else -> next
        }
    }

    // ------------------------------------------------------------------ sites

    /** What an address says about the video it belongs to, on sites whose file names say nothing. */
    class Known(
        /** The same for every file of one video. */
        val video: String,
        /** Just the sound of it. */
        val soundOnly: Boolean = false,
        /** Just the picture: saved by itself, it would be silent. */
        val silent: Boolean = false,
        val lines: Int = 0,
    )

    private val xVideo = Regex("^/(?:amplify_video|ext_tw_video|tweet_video)/(\\d{6,})/")
    private val redditId = Regex("^/([a-z0-9]{8,16})/")
    private val metaId = Regex("\"(?:xpv_asset_id|video_id)\"\\s*:\\s*\"?(\\d{6,})")
    private val metaTag = Regex("\"vencode_tag\"\\s*:\\s*\"([^\"]*)")
    private val tagLines = Regex("[._-](\\d{3,4})p?(?=[._-]|$)")

    // The Grabber groups again with every size it learns, so what an address says is worked out once.
    private val memo = object : LinkedHashMap<String, java.util.Optional<Known>>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, java.util.Optional<Known>>?) = size > 2000
    }

    fun known(url: String): Known? {
        synchronized(memo) { memo[url]?.let { return it.orElse(null) } }
        val k = read(url)
        synchronized(memo) { memo[url] = java.util.Optional.ofNullable(k) }
        return k
    }

    private fun read(url: String): Known? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        val path = uri.rawPath.orEmpty()
        return when {
            host == "video.twimg.com" -> xVideo.find(path)?.let {
                // Each quality of a stream has a random name, but the post's number is in all of them.
                Known("x/" + it.groupValues[1], soundOnly = "/pl/mp4a/" in path || "/aud/" in path,
                    silent = Regex("/pl/(?:avc1|hevc|hvc1|vp0?9|av01)/").containsMatchIn(path))
            }
            host == "v.redd.it" || host == "packaged-media.redd.it" -> redditId.find(path)?.let {
                val name = path.substringAfterLast('/').lowercase(Locale.ROOT)
                val sound = "audio" in name
                // DASH_720.mp4 is the picture alone; Reddit's packaged files have both.
                Known("reddit/" + it.groupValues[1], soundOnly = sound, silent = !sound && name.startsWith("dash_"))
            }
            host.endsWith(".fbcdn.net") || host.endsWith(".cdninstagram.com") -> meta(uri)
            else -> null
        }
    }

    /** Instagram and Facebook put the video's number and the file's quality in "efg", as base64. */
    private fun meta(uri: URI): Known? {
        val raw = uri.rawQuery?.split('&')?.firstOrNull { it.startsWith("efg=") }?.substringAfter('=') ?: return null
        if (raw.length > 4_000) return null
        val text = runCatching {
            val plain = java.net.URLDecoder.decode(raw, "UTF-8").replace('-', '+').replace('_', '/').replace(' ', '+').trimEnd('=')
            String(java.util.Base64.getDecoder().decode(plain), Charsets.UTF_8)
        }.getOrNull() ?: return null
        val id = metaId.find(text)?.groupValues?.get(1) ?: return null
        val tag = metaTag.find(text)?.groupValues?.get(1)?.lowercase(Locale.ROOT).orEmpty()
        val sound = "audio" in tag
        return Known("meta/$id", soundOnly = sound, silent = !sound && tag.startsWith("dash_"),
            lines = tagLines.findAll(tag).map { it.groupValues[1].toInt() }.lastOrNull { it in 144..4320 } ?: 0)
    }
}
