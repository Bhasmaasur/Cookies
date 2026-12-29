package app.cookies.browser.grabber

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import android.util.Size
import app.cookies.browser.downloads.CookieStore
import app.cookies.browser.downloads.HlsParser
import app.cookies.browser.downloads.WebViewCookieJar
import app.cookies.browser.media.MediaDetector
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
    client: OkHttpClient,
    private val cookies: (String) -> String? = { null },
    /** Whether the system media reader (which doesn't use Cookies' proxy) may fetch frames and cover art. */
    private val directMedia: () -> Boolean = { true },
) {
    /**
     * Each server on the way gets its own cookies. As a plain header they'd go along to wherever a site
     * redirects to: any page could have collected another site's sign-in that way.
     */
    private val client = client.newBuilder().cookieJar(WebViewCookieJar(object : CookieStore {
        override fun get(url: String): String? = cookies(url)
        // Looking at a page's files changes nothing in the browser.
        override fun set(url: String, setCookie: String) = Unit
    })).build()
    private val sizes = ConcurrentHashMap<String, Long>() // -1 = unknown
    private val streams = ConcurrentHashMap<String, StreamInfo>()
    private val unreadable = ConcurrentHashMap.newKeySet<String>()
    /**
     * What couldn't be fetched because the connection was gone, and when. That says nothing about the file: it's tried again
     * after a moment. (Kept with what the site itself refused, one lift ride left the pictures blank until Cookies was closed.)
     */
    private val lost = ConcurrentHashMap<String, Long>()
    private fun justLost(url: String, forMs: Long = LOST_MS) = lost[url]?.let { System.nanoTime() - it < forMs * 1_000_000 } == true
    private fun <T> Result<T>.noteLost(url: String): Result<T> = onFailure { if (it is java.io.IOException) lost[url] = System.nanoTime() }.onSuccess { lost.remove(url) }
    private val streamGate = Semaphore(6)
    private val sizeGate = Semaphore(4)
    private val thumbGate = Semaphore(4)
    /** For pictures nobody is looking at yet: those on the screen don't wait for them. */
    private val lookGate = Semaphore(4)
    private val mediaGate = Semaphore(2)
    private val retrieverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val failedMediaThumbs = ConcurrentHashMap<String, Long>()
    /** Previews that show the video itself or its own poster, not the page's general picture. */
    private val ownThumbs = ConcurrentHashMap.newKeySet<String>()
    private val lengths = ConcurrentHashMap<String, Double>()
    private val mediaThumbs = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val failedThumbs = ConcurrentHashMap.newKeySet<String>()
    private val dims = ConcurrentHashMap<String, Pair<Int, Int>>()
    private val thumbs = object : LruCache<String, Bitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun cachedSize(url: String): Long? = sizes[url]

    private fun request(url: String, referer: String?, userAgent: String): Request.Builder =
        Request.Builder().url(url).header("User-Agent", userAgent).apply {
            referer?.let { header("Referer", it) }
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
        if (justLost(url)) return null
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
                }.noteLost(url).getOrNull()
                val result = ranged ?: runCatching {
                    val req = request(url, referer, userAgent).head().header("Accept-Encoding", "identity").build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) resp.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0 } else null
                    }
                }.noteLost(url).getOrNull()
                if (result != null || !justLost(url)) sizes[url] = result ?: -1
                result
            }
        }
    }

    /**
     * Reads a stream's playlist: its qualities, the other addresses that are part of it, its length and
     * whether it's live or protected. Null when it can't be read. The main playlist of a video names all
     * the rest, so this is what turns a player's dozen requests into one item.
     */
    suspend fun stream(url: String, referer: String?, userAgent: String): StreamInfo? {
        streams[url]?.let { return it }
        if (url in unreadable || justLost(url)) return null
        return streamGate.withPermit {
            withContext(Dispatchers.IO) {
                val info = runCatching { readStream(url, referer, userAgent) }.noteLost(url).getOrNull()
                if (info != null) streams[url] = info else if (!justLost(url)) unreadable.add(url)
                info
            }
        }
    }

    private fun readStream(url: String, referer: String?, userAgent: String): StreamInfo? {
        val (text, base) = fetchText(url, referer, userAgent) ?: return null
        if (MediaDetector.isDash(url) || "<MPD" in text.take(2_000)) return GrabStreams.dash(text).takeIf { it.isMaster }
        if (!text.trimStart('\uFEFF', ' ', '\r', '\n').startsWith("#EXTM3U")) return null
        if (HlsParser.isMaster(text)) {
            // The length is in the playlists of the qualities; they're all as long.
            val one = HlsParser.parseMaster(text, base).filterNot { it.audioOnly }.maxByOrNull { it.bandwidth }
            val detail = one?.let { v -> runCatching { fetchText(v.uri, referer, userAgent) }.getOrNull() }?.let { (t, b) -> GrabStreams.media(t, b) }
            return GrabStreams.master(text, base, detail)
        }
        val info = GrabStreams.media(text, base)
        val list = HlsParser.parseMedia(text, base)
        if (info.live || list.segments.isEmpty() || list.usesByteRanges) return info
        val first = sizeNow(list.segments.first(), referer, userAgent) ?: return info
        return info.copy(bytes = first * list.segments.size)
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

    /** A playlist's text, and the address it came from in the end: the names in it are relative to that. */
    private fun fetchText(url: String, referer: String?, userAgent: String): Pair<String, String>? {
        val req = request(url, referer, userAgent).build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val src = resp.body?.source() ?: return@use null
            src.request(MAX_PLAYLIST + 1)
            if (src.buffer.size > MAX_PLAYLIST) null else src.buffer.readUtf8() to resp.request.url.toString()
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
        // (Android's reader doesn't say what went wrong: after a while it's tried once more.)
        failedMediaThumbs[item.url]?.let { if (System.nanoTime() - it < MEDIA_AGAIN_MS * 1_000_000) return null }
        val fromPoster: suspend () -> Bitmap? = {
            poster?.takeIf { it.startsWith("http") }?.let { thumbnail(it, referer, userAgent, targetPx) }
        }
        val direct = directMedia()
        val bmp = mediaGate.withPermit {
            if (!direct) return@withPermit fromPoster()
            when (item.kind) {
                GrabKind.VIDEO -> frameOf(item.url, referer, userAgent, targetPx)?.also { ownThumbs.add(item.url) } ?: fromPoster()
                GrabKind.AUDIO -> coverOf(item.url, referer, userAgent, targetPx) ?: fromPoster()
                GrabKind.STREAM -> fromPoster() ?: streamFrame(item.url, referer, userAgent, targetPx)?.also { ownThumbs.add(item.url) }
                else -> null
            }
        }
        if (bmp != null && item.poster.isNotEmpty() && poster == item.poster) ownThumbs.add(item.url)
        if (bmp != null) mediaThumbs.put(item.url, bmp) else if (direct) failedMediaThumbs[item.url] = System.nanoTime()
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
                        runCatching { cookies(url) }.getOrNull()?.takeIf { it.isNotBlank() }?.let {
                            h["Cookie"] = it
                            // Android's reader sends the same headers wherever it's sent on to: with cookies, it stays put.
                            h["android-allow-cross-domain-redirect"] = "0"
                        }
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
            if (dur > 0) lengths[url] = dur / 1000.0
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
                var (text, base) = fetchText(url, referer, userAgent) ?: return@runCatching null
                if (HlsParser.isMaster(text)) {
                    val light = HlsParser.parseMaster(text, base).filterNot { it.audioOnly }.minByOrNull { it.bandwidth } ?: return@runCatching null
                    val next = fetchText(light.uri, referer, userAgent) ?: return@runCatching null
                    text = next.first; base = next.second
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

    /** How long a video file is, once a frame of it has been read. */
    fun cachedLength(url: String): Double? = lengths[url]

    /** What a picture looks like, for finding the same one elsewhere on the page. */
    suspend fun look(url: String, referer: String?, userAgent: String): PictureLook? {
        val bmp = thumbnail(url, referer, userAgent, 260, waiting = false) ?: return null
        return withContext(Dispatchers.Default) { lookAt(bmp) }
    }

    /** The same for a video, from a frame or its own poster; null when there's only the page's picture to go by. */
    suspend fun mediaLook(item: GrabItem, referer: String?, userAgent: String): PictureLook? {
        val bmp = mediaThumbnail(item, item.poster.ifEmpty { null }, referer, userAgent, 160) ?: return null
        if (item.url !in ownThumbs) return null
        return withContext(Dispatchers.Default) { lookAt(bmp) }
    }

    private fun lookAt(bmp: Bitmap): PictureLook? = runCatching {
        val pixels = IntArray(bmp.width * bmp.height)
        bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        PictureLook.of(pixels, bmp.width, bmp.height)
    }.getOrNull()

    /** How big a picture is, from its first few kilobytes; false when there is no picture at that address. */
    suspend fun measure(url: String, referer: String?, userAgent: String): Boolean = sizeGate.withPermit {
        withContext(Dispatchers.IO) {
            runCatching {
                val req = request(url, referer, userAgent).header("Range", "bytes=0-${HEAD_BYTES - 1}").header("Accept-Encoding", "identity")
                    // Asked for the way it will be downloaded: the size said here is the size you get.
                    .header("Accept", if (app.cookies.browser.downloads.BrowserHeaders.isPlainPicture(url)) "image/apng,image/png,image/jpeg,image/*;q=0.8" else "image/avif,image/webp,image/png,image/jpeg,image/*;q=0.8").build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use false
                    val src = resp.body?.source() ?: return@use false
                    src.request(HEAD_BYTES)
                    val head = src.buffer.readByteArray(minOf(src.buffer.size, HEAD_BYTES))
                    val total = resp.header("Content-Range")?.substringAfter('/')?.trim()?.toLongOrNull()
                        ?: resp.body?.contentLength()?.takeIf { it > 0 && resp.code == 200 }
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(head, 0, head.size, bounds)
                    if (bounds.outWidth > 0 && bounds.outHeight > 0) dims[url] = bounds.outWidth to bounds.outHeight
                    // A long preamble hides the size, but the server says it's a picture. "Not found" pages say they're text.
                    else if (resp.header("Content-Type")?.startsWith("image/") != true) return@use false
                    if (total != null && total > 0) sizes[url] = total
                    true
                }
            }.getOrDefault(false)
        }
    }

    /**
     * A downsampled thumbnail (about [targetPx] on its short side), or null if it can't be shown.
     * [waiting]: it's on the screen, someone is waiting for it.
     */
    suspend fun thumbnail(url: String, referer: String?, userAgent: String, targetPx: Int, waiting: Boolean = true): Bitmap? {
        thumbs.get(url)?.let { return it }
        if (url in failedThumbs || justLost(url)) return null
        return (if (waiting) thumbGate else lookGate).withPermit {
            // Fetched for the other purpose in the meantime.
            thumbs.get(url)?.let { return@withPermit it }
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
                }.noteLost(url).getOrNull()
                if (bmp != null) thumbs.put(url, bmp) else if (!justLost(url)) failedThumbs.add(url)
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
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        // Halving stops short of the size asked for, and four times the memory means a quarter of the pictures kept.
        val k = targetPx / minOf(bmp.width, bmp.height).toFloat()
        if (k > 0.8f) return bmp
        return Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt().coerceAtLeast(1), (bmp.height * k).toInt().coerceAtLeast(1), true)
    }

    companion object {
        private const val MAX_BYTES = 15L * 1024 * 1024
        private const val HEAD_BYTES = 96L * 1024
        private const val MAX_PLAYLIST = 2L * 1024 * 1024
        private const val RETRIEVE_TIMEOUT_MS = 20_000L
        internal const val LOST_MS = 3_000L
        private const val MEDIA_AGAIN_MS = 120_000L
    }
}
