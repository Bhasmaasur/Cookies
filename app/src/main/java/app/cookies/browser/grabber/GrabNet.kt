package app.cookies.browser.grabber

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import android.util.Size
import app.cookies.browser.downloads.HlsParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap

/**
 * Small network helpers for the Grabber: file sizes and thumbnails, all cached.
 * [cookies] gives the browser's cookies for a URL, so media behind a sign-in or a
 * session cookie answers the same way it does for the page's own player.
 */
class GrabNet(
    private val client: OkHttpClient,
    private val cookies: (String) -> String? = { null },
    /** Whether the system media reader (which doesn't use Cookies' proxy) may fetch frames and cover art. */
    private val directMedia: () -> Boolean = { true },
) {
    private val sizes = ConcurrentHashMap<String, Long>() // -1 = unknown
    private val estimates = ConcurrentHashMap<String, Long>() // streams: -1 = unknown
    private val sizeGate = Semaphore(4)
    private val thumbGate = Semaphore(4)
    private val mediaGate = Semaphore(2)
    private val retrieverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val failedMediaThumbs = ConcurrentHashMap.newKeySet<String>()
    private val mediaThumbs = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val failedThumbs = ConcurrentHashMap.newKeySet<String>()
    private val dims = ConcurrentHashMap<String, Pair<Int, Int>>()
    private val thumbs = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun cachedSize(url: String): Long? = sizes[url]

    private fun request(url: String, referer: String?, userAgent: String): Request.Builder =
        Request.Builder().url(url).header("User-Agent", userAgent).apply {
            referer?.let { header("Referer", it) }
            runCatching { cookies(url) }.getOrNull()?.takeIf { it.isNotBlank() }?.let { header("Cookie", it) }
        }

    private fun headers(referer: String?, userAgent: String): Map<String, String> = buildMap {
        put("User-Agent", userAgent)
        referer?.let { put("Referer", it) }
    }

    /**
     * Total bytes, from a one-byte range request, then a HEAD request if the server
     * refuses ranges; null when the server won't say.
     */
    suspend fun size(url: String, referer: String?, userAgent: String): Long? {
        sizes[url]?.let { return it.takeIf { s -> s >= 0 } }
        return sizeGate.withPermit {
            withContext(Dispatchers.IO) {
                val ranged = runCatching {
                    val req = request(url, referer, userAgent).header("Range", "bytes=0-0").header("Accept-Encoding", "identity").build()
                    client.newCall(req).execute().use { resp ->
                        when (resp.code) {
                            206 -> resp.header("Content-Range")?.substringAfter('/')?.trim()?.toLongOrNull()
                            200 -> resp.header("Content-Length")?.toLongOrNull()
                            else -> null
                        }
                    }
                }.getOrNull()
                val result = ranged ?: runCatching {
                    val req = request(url, referer, userAgent).head().header("Accept-Encoding", "identity").build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) resp.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0 } else null
                    }
                }.getOrNull()
                sizes[url] = result ?: -1
                result
            }
        }
    }

    fun cachedStreamSize(url: String): Long? = estimates[url]

    /**
     * Estimated bytes of an HLS stream at the quality Cookies saves (the best one):
     * bitrate × length when the playlist gives a bitrate, otherwise the first piece's
     * size × the number of pieces. Null for live or unreadable streams.
     */
    suspend fun streamSize(url: String, referer: String?, userAgent: String): Long? {
        estimates[url]?.let { return it.takeIf { s -> s >= 0 } }
        return sizeGate.withPermit {
            withContext(Dispatchers.IO) {
                val result = runCatching {
                    var text = fetchText(url, referer, userAgent) ?: return@runCatching null
                    var base = url
                    var bandwidth = 0L
                    if (HlsParser.isMaster(text)) {
                        val best = HlsParser.parseMaster(text, url).maxByOrNull { it.bandwidth } ?: return@runCatching null
                        bandwidth = best.bandwidth
                        base = best.uri
                        text = fetchText(base, referer, userAgent) ?: return@runCatching null
                    }
                    val pl = HlsParser.parseMedia(text, base)
                    if (!pl.ended || pl.segments.isEmpty()) return@runCatching null
                    if (bandwidth > 0 && pl.durationSeconds > 0) return@runCatching (bandwidth / 8.0 * pl.durationSeconds).toLong()
                    if (pl.usesByteRanges) return@runCatching null
                    val first = sizeNow(pl.segments.first(), referer, userAgent) ?: return@runCatching null
                    first * pl.segments.size
                }.getOrNull()
                estimates[url] = result ?: -1
                result
            }
        }
    }

    private fun sizeNow(url: String, referer: String?, userAgent: String): Long? = runCatching {
        val req = request(url, referer, userAgent).header("Range", "bytes=0-0").header("Accept-Encoding", "identity").build()
        client.newCall(req).execute().use { resp ->
            when (resp.code) {
                206 -> resp.header("Content-Range")?.substringAfter('/')?.trim()?.toLongOrNull()
                200 -> resp.header("Content-Length")?.toLongOrNull()
                else -> null
            }
        }
    }.getOrNull()

    private fun fetchText(url: String, referer: String?, userAgent: String): String? {
        val req = request(url, referer, userAgent).build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val src = resp.body?.source() ?: return@use null
            src.request(MAX_PLAYLIST + 1)
            if (src.buffer.size > MAX_PLAYLIST) null else src.buffer.readUtf8()
        }
    }

    fun cachedMediaThumb(url: String): Bitmap? = mediaThumbs.get(url)

    /**
     * A preview picture for a video, stream or audio file, about [targetPx] tall:
     * a frame from the video itself, the cover art of an audio file, or else [poster]
     * (the player's poster or the page's preview image). Null when none can be had.
     */
    suspend fun mediaThumbnail(item: GrabItem, poster: String?, referer: String?, userAgent: String, targetPx: Int): Bitmap? {
        mediaThumbs.get(item.url)?.let { return it }
        if (item.url in failedMediaThumbs) return null
        val fromPoster: suspend () -> Bitmap? = {
            poster?.takeIf { it.startsWith("http") }?.let { thumbnail(it, referer, userAgent, targetPx) }
        }
        val direct = directMedia()
        val bmp = mediaGate.withPermit {
            if (!direct) return@withPermit fromPoster()
            when (item.kind) {
                GrabKind.VIDEO -> frameOf(item.url, referer, userAgent, targetPx) ?: fromPoster()
                GrabKind.AUDIO -> coverOf(item.url, referer, userAgent, targetPx) ?: fromPoster()
                GrabKind.STREAM -> fromPoster() ?: streamFrame(item.url, referer, userAgent, targetPx)
                else -> null
            }
        }
        if (bmp != null) mediaThumbs.put(item.url, bmp) else if (direct) failedMediaThumbs.add(item.url)
        return bmp
    }

    private suspend fun <T> retrieve(url: String, referer: String?, userAgent: String, block: (MediaMetadataRetriever) -> T?): T? =
        // The retriever blocks in native code and can't be cancelled, so it runs apart
        // and a slow server only costs us the wait, not a stuck screen.
        retrieverScope.async {
                runCatching {
                    val r = MediaMetadataRetriever()
                    try {
                        val h = headers(referer, userAgent).toMutableMap()
                        runCatching { cookies(url) }.getOrNull()?.takeIf { it.isNotBlank() }?.let { h["Cookie"] = it }
                        r.setDataSource(url, h)
                        block(r)
                    } finally {
                        runCatching { r.release() }
                    }
                }.getOrNull()
        }.let { job -> withTimeoutOrNull(RETRIEVE_TIMEOUT_MS) { job.await() } }

    private suspend fun frameOf(url: String, referer: String?, userAgent: String, targetPx: Int): Bitmap? =
        retrieve(url, referer, userAgent) { r ->
            val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            // A second in (or a tenth of a short clip) skips black opening frames.
            val atUs = if (dur > 0) minOf(1_000_000L, dur * 100L) else 0L
            if (w > 0 && h > 0) {
                val scale = targetPx.toFloat() / minOf(w, h)
                if (scale < 1f) r.getScaledFrameAtTime(atUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, (w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                else r.getFrameAtTime(atUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } else r.getFrameAtTime(atUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }

    private suspend fun coverOf(url: String, referer: String?, userAgent: String, targetPx: Int): Bitmap? =
        retrieve(url, referer, userAgent) { r -> r.embeddedPicture }?.let { decode(url, it, targetPx) }

    /** A frame from the first piece of the lightest quality of a stream (MPEG-TS pieces only). */
    private suspend fun streamFrame(url: String, referer: String?, userAgent: String, targetPx: Int): Bitmap? {
        val first = withContext(Dispatchers.IO) {
            runCatching {
                var text = fetchText(url, referer, userAgent) ?: return@runCatching null
                var base = url
                if (HlsParser.isMaster(text)) {
                    val light = HlsParser.parseMaster(text, url).minByOrNull { it.bandwidth } ?: return@runCatching null
                    base = light.uri
                    text = fetchText(base, referer, userAgent) ?: return@runCatching null
                }
                val pl = HlsParser.parseMedia(text, base)
                if (pl.encrypted || pl.initSegment != null || pl.usesByteRanges) null else pl.segments.firstOrNull()
            }.getOrNull()
        } ?: return null
        return frameOf(first, referer, userAgent, targetPx)
    }

    /**
     * A thumbnail for a row in Downloads: what the Grabber already showed for this
     * address, or once the file is saved, the system's own thumbnail of it.
     */
    suspend fun downloadThumbnail(context: Context, url: String, contentUri: String?, mime: String?, targetPx: Int): Bitmap? {
        mediaThumbs.get(url)?.let { return it }
        thumbs.get(url)?.let { return it }
        val m = mime ?: return null
        if (contentUri == null || !(m.startsWith("video/") || m.startsWith("audio/") || m.startsWith("image/"))) return null
        return withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.loadThumbnail(Uri.parse(contentUri), Size(targetPx * 16 / 9, targetPx), null) }.getOrNull()
        }?.also { mediaThumbs.put(url, it) }
    }

    fun cachedThumb(url: String): Bitmap? = thumbs.get(url)

    /** Seeds the cache with a picture already in hand. */
    fun put(url: String, bmp: Bitmap, bytes: Long = -1) {
        thumbs.put(url, bmp)
        dims[url] = bmp.width to bmp.height
        if (bytes > 0) sizes[url] = bytes
    }

    /** Original pixel size of a picture whose thumbnail was loaded. */
    private val digests = LruCache<String, String>(2000)
    fun cachedDigest(url: String): String? = digests.get(url)
    fun cachedDims(url: String): Pair<Int, Int>? = dims[url]

    /** A downsampled thumbnail (about [targetPx] on its short side), or null if it can't be shown. */
    suspend fun thumbnail(url: String, referer: String?, userAgent: String, targetPx: Int): Bitmap? {
        thumbs.get(url)?.let { return it }
        if (url in failedThumbs) return null
        return thumbGate.withPermit {
            withContext(Dispatchers.IO) {
                val bmp = runCatching {
                    val req = request(url, referer, userAgent)
                        .header("Accept", "image/avif,image/webp,image/png,image/jpeg,image/*;q=0.8").build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val body = resp.body ?: return@use null
                        if (body.contentLength() > MAX_BYTES) return@use null
                        val bytes = body.source().let { src ->
                            src.request(MAX_BYTES + 1)
                            if (src.buffer.size > MAX_BYTES) return@use null
                            src.buffer.readByteArray()
                        }
                        sizes[url] = bytes.size.toLong()
                        decode(url, bytes, targetPx)?.also {
                            // Compare only complete pictures already fetched for visible tiles.
                            if (resp.code == 200) digests.put(url, android.util.Base64.encodeToString(
                                java.security.MessageDigest.getInstance("SHA-256").digest(bytes), android.util.Base64.NO_WRAP))
                        }
                    }
                }.getOrNull()
                if (bmp != null) thumbs.put(url, bmp) else failedThumbs.add(url)
                bmp
            }
        }
    }

    private fun decode(url: String, bytes: ByteArray, targetPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        dims[url] = bounds.outWidth to bounds.outHeight
        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= targetPx) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    companion object {
        private const val MAX_BYTES = 15L * 1024 * 1024
        private const val MAX_PLAYLIST = 2L * 1024 * 1024
        private const val RETRIEVE_TIMEOUT_MS = 20_000L
    }
}
