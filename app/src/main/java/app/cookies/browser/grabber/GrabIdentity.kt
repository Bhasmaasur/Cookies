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
}
