package app.cookies.browser.media

import org.json.JSONObject

/**
 * What a page is playing, as its script reports it ("mp"): enough for the media notification, the
 * lock screen, the floating window and background play. [position] was true at [at]
 * (elapsedRealtime); while playing it moves on at [rate].
 */
data class NowPlaying(
    val tabId: Long,
    val title: String,
    val artist: String,
    val artwork: String,
    val site: String,
    val duration: Double,
    val position: Double,
    val at: Long,
    val playing: Boolean,
    val ended: Boolean,
    /** A video with a picture (not audio, not a video element playing only sound). */
    val video: Boolean,
    val width: Int,
    val height: Int,
    /** Not muted, volume above 0: the kind of media background play keeps going. */
    val audible: Boolean,
    val hasNext: Boolean,
    val hasPrevious: Boolean,
    /** Protected (DRM) media: controls work, but the Grabber leaves it alone. */
    val protected: Boolean,
    val rate: Float,
    /** The file it plays from, when it has an address of its own (not a blob: stream). */
    val source: String,
    val pageUrl: String,
    /** Reported by the page itself, not a frame inside it. */
    val mainFrame: Boolean,
) {
    val hasDuration: Boolean get() = duration > 0 && duration.isFinite()

    /** Where it is now, in seconds. */
    fun positionAt(nowElapsed: Long): Double {
        if (!playing) return position
        val p = position + (nowElapsed - at).coerceAtLeast(0) / 1000.0 * rate
        return if (hasDuration) p.coerceAtMost(duration) else p
    }

    /** The floating window's shape: the video's own, within what Android allows (2.39:1 to 1:2.39). */
    fun aspect(): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return 16 to 9
        val r = width.toDouble() / height
        return when {
            r > 2.39 -> 239 to 100
            r < 1 / 2.39 -> 100 to 239
            else -> width to height
        }
    }

    companion object {
        /** Parses a page's "mp" message; null for one that isn't. */
        fun from(o: JSONObject, tabId: Long, mainFrame: Boolean, site: String, now: Long): NowPlaying? {
            if (o.optString("t") != "mp") return null
            val state = o.optInt("s", 0)
            fun num(k: String) = o.optDouble(k, -1.0).takeIf { it.isFinite() } ?: -1.0
            return NowPlaying(
                tabId = tabId,
                title = o.optString("ti").trim().take(200),
                artist = o.optString("ar").trim().take(120),
                artwork = o.optString("art").takeIf { it.startsWith("https://") || it.startsWith("http://") } ?: "",
                site = site,
                duration = num("d"),
                position = num("p").coerceAtLeast(0.0),
                at = now,
                playing = state == 1,
                ended = state == 2,
                video = o.optInt("v") == 1,
                width = o.optInt("w").coerceAtLeast(0),
                height = o.optInt("h").coerceAtLeast(0),
                audible = o.optInt("a") == 1,
                hasNext = o.optInt("n") == 1,
                hasPrevious = o.optInt("b") == 1,
                protected = o.optInt("x") == 1,
                rate = o.optDouble("rt", 1.0).toFloat().takeIf { it.isFinite() && it > 0f } ?: 1f,
                source = o.optString("u").takeIf { it.startsWith("http") } ?: "",
                pageUrl = o.optString("r"),
                mainFrame = mainFrame,
            )
        }
    }
}
