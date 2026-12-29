package app.cookies.browser.downloads

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.channels.FileChannel
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

class HttpStatusException(val code: Int, val retryAfterMs: Long = 0) : IOException("Server answered $code")

/** Seconds (or an HTTP date) from a Retry-After header, as milliseconds; 0 when absent. */
internal fun retryAfterMs(value: String?): Long {
    if (value.isNullOrBlank()) return 0
    value.trim().toLongOrNull()?.let { return (it * 1000).coerceIn(0, 60_000) }
    return runCatching {
        val t = java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", java.util.Locale.US).parse(value.trim())!!.time
        (t - System.currentTimeMillis()).coerceIn(0, 60_000)
    }.getOrDefault(0)
}
/** The server refused another parallel connection; the range goes back to the pool. */
class ThrottledException : IOException("Server limited connections")

class UnsupportedStreamException(message: String) : IOException(message)

/** The stream sends its picture and its sound separately: joined by the media engine, or the video would be silent. */
class SeparateSoundException : IOException("This stream's sound comes separately")

/**
 * The server answered with a web page where a file was expected: a sign-in page, "you've reached
 * today's limit", or a link that expired. Saving it under the file's name would leave a broken file.
 */
class NotAFileException : IOException("The site sent a web page instead of the file")

/** Engine-side state of one download. Safe to read from any thread. */
class DownloadJob(
    val id: Long,
    @Volatile var url: String,
    @Volatile var headers: Map<String, String>,
    val partFile: File,
    val workDir: File,
    @Volatile var connections: Int,
    val isStream: Boolean,
) {
    @Volatile var totalBytes: Long = -1
    @Volatile var resumable = false
    val segments = CopyOnWriteArrayList<Segment>()

    @Volatile var suggestedName: String? = null
    @Volatile var mime: String? = null

    /**
     * The link as first given, before the server redirected it. File servers often hand out
     * addresses that work once or for a short while; when one stops working, the download starts
     * again from here (once), which gets a fresh one.
     */
    @Volatile var fallbackUrl: String? = null
    /** Fetch with one plain request, no size check first: for links that may only work once. */
    @Volatile var singleRequest = false
    /** A web page is what was asked for (an .html file), so getting one isn't an error. */
    @Volatile var expectsPage = false

    // HLS streams
    @Volatile var streamParts = 0
    val streamPartsDone = AtomicInteger(0)
    val streamBytes = AtomicLong(0)
    @Volatile var streamExtension: String? = null

    val activeConnections = AtomicInteger(0)
    internal val calls: MutableSet<Call> = ConcurrentHashMap.newKeySet()

    fun downloadedBytes(): Long = if (isStream) streamBytes.get() else segments.sumOf { it.done }

    /** 0..1, or -1 when unknown. */
    fun fraction(): Float = when {
        isStream -> if (streamParts > 0) streamPartsDone.get().toFloat() / streamParts else -1f
        totalBytes > 0 -> (downloadedBytes().toDouble() / totalBytes).toFloat().coerceIn(0f, 1f)
        else -> -1f
    }

    /** Drops open connections at once (used on pause/cancel so reads don't linger). */
    fun abortConnections() { calls.forEach { it.cancel() } }
}

data class ProbeResult(
    val finalUrl: String,
    val total: Long,
    val acceptsRanges: Boolean,
    val fileName: String?,
    val mime: String?,
    /** The server sent a Content-Disposition header: it says this is a file to save. */
    val attachment: Boolean = false,
)

internal fun isPageType(mime: String?) = mime == "text/html" || mime == "application/xhtml+xml"

/** Whether the start of a response is an HTML document (not, say, a text file that was mislabelled). */
internal fun looksLikeHtml(start: String): Boolean {
    val s = start.trimStart('\uFEFF', ' ', '\t', '\r', '\n').lowercase()
    return s.startsWith("<!doctype html") || s.startsWith("<html") || s.startsWith("<head") || s.startsWith("<!--") ||
        s.startsWith("<body") || s.startsWith("<meta") || s.startsWith("<script") || s.startsWith("<title") ||
        Regex("<(html|head|body)[\\s>]").containsMatchIn(s.take(1024))
}

/**
 * Downloads files over several parallel HTTP range requests, keeps every connection
 * busy by splitting the largest unfinished range whenever one frees up, retries
 * dropped connections, and resumes from the exact byte where it stopped.
 */
class DownloadEngine(
    private val client: OkHttpClient,
    /** For downloads made with one request: like the browser's own (HTTP/2, compression). */
    private val singleClient: OkHttpClient = client,
    /** The speed limit of all downloads together. */
    private val pace: Pace = Pace(),
    /** Whether so many bytes may be fetched a second time, for a file that can't be resumed. */
    private val startOver: (Long) -> Boolean = { true },
) {

    suspend fun run(job: DownloadJob) {
        if (job.isStream) runStream(job) else runFile(job)
    }

    // ------------------------------------------------------------------ files

    /**
     * Asks the server about the file. A server that is rate limiting (429, or 503 while busy) is
     * asked again after the pause it requests, a few times, before giving up.
     */
    suspend fun probe(url: String, headers: Map<String, String>): ProbeResult {
        var attempt = 0
        while (true) {
            try {
                return probeOnce(url, headers)
            } catch (e: HttpStatusException) {
                if ((e.code != 429 && e.code != 503) || ++attempt > 4) throw e
                delay(maxOf(e.retryAfterMs, backoff(attempt) + 1000))
            }
        }
    }

    private suspend fun probeOnce(url: String, headers: Map<String, String>): ProbeResult = withContext(Dispatchers.IO) {
        val req = request(url, headers).header("Range", "bytes=0-0").build()
        val call = client.newCall(req)
        call.execute().use { resp ->
            val finalUrl = resp.request.url.toString()
            val disposition = resp.header("Content-Disposition")
            val name = ContentDisposition.fileName(disposition)
            val mime = resp.header("Content-Type")?.substringBefore(';')?.trim()?.lowercase()
            val attachment = disposition != null
            when (resp.code) {
                206 -> {
                    val total = resp.header("Content-Range")?.substringAfter('/')?.trim()?.toLongOrNull() ?: -1L
                    ProbeResult(finalUrl, total, total > 0, name, mime, attachment)
                }
                200 -> ProbeResult(finalUrl, resp.body?.contentLength() ?: -1L, false, name, mime, attachment)
                416 -> ProbeResult(finalUrl, 0, false, name, mime, attachment)
                else -> throw HttpStatusException(resp.code, retryAfterMs(resp.header("Retry-After")))
            }
        }
    }

    private suspend fun runFile(job: DownloadJob) = withContext(Dispatchers.IO) {
        try {
            if (job.singleRequest && !(job.resumable && job.segments.isNotEmpty())) fresh(job, job.url) else runProbed(job)
        } catch (e: IOException) {
            val fallback = job.fallbackUrl
            if (fallback == null || !startOverHelps(e)) throw e
            currentCoroutineContext().ensureActive()
            job.fallbackUrl = null
            fresh(job, fallback)
        }
        // Check the finished file, including downloads assembled from one-byte probes and ranges.
        val head = ByteArray(12)
        val n = job.partFile.inputStream().use { it.read(head) }
        val name = job.suggestedName ?: job.url.substringBefore('?').substringBefore('#')
        if (n > 0) job.mime = LinkFormats.detectedType(head.copyOf(n), LinkFormats.type(job.mime), name)
    }

    /** Errors an expired or used-up file address gives, which a fresh start from the link can fix. */
    private fun startOverHelps(e: IOException) =
        e is NotAFileException || (e is HttpStatusException && e.code in setOf(401, 403, 404, 410, 498))

    /** Downloads [url] with a single request, reading what the file is from that same answer. */
    private suspend fun fresh(job: DownloadJob, url: String) {
        job.partFile.parentFile?.mkdirs()
        RandomAccessFile(job.partFile, "rw").use { raf ->
            raf.setLength(0)
            runFresh(job, url, raf.channel)
            raf.fd.sync()
        }
    }

    private suspend fun runFresh(job: DownloadJob, url: String, channel: FileChannel) {
        job.segments.clear()
        job.resumable = false
        // As the browser asks: no byte ranges here, so compression is fine (OkHttp undoes it), and a
        // download that insists on "identity" is one more sign of a script to sites that check.
        val call = singleClient.newCall(request(url, job.headers, identity = false).build())
        job.calls.add(call)
        job.activeConnections.incrementAndGet()
        var seg: Segment? = null
        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) throw HttpStatusException(resp.code, retryAfterMs(resp.header("Retry-After")))
                val type = resp.header("Content-Type")?.substringBefore(';')?.trim()?.lowercase()
                val disposition = resp.header("Content-Disposition")
                val source = resp.body!!.source()
                val generic = type == null || type == "application/octet-stream" || type == "binary/octet-stream"
                if ((isPageType(type) || generic) && disposition == null && !job.expectsPage) {
                    // Look before saving: a real page starts like one.
                    source.request(1024)
                    if (looksLikeHtml(source.buffer.snapshot(minOf(1024L, source.buffer.size).toInt()).utf8())) throw NotAFileException()
                }
                if (url != job.url || resp.request.url.toString() != url) {
                    job.headers = job.headers - POST_BODY
                }
                job.url = resp.request.url.toString()
                ContentDisposition.fileName(disposition)?.let { job.suggestedName = it }
                job.mime = if (generic) LinkFormats.signature(resp.peekBody(12).bytes()) ?: type else type
                val length = resp.body!!.contentLength()
                job.totalBytes = length
                val s = Segment(0, if (length > 0) length - 1 else Long.MAX_VALUE / 4)
                seg = s
                job.segments.add(s)
                pump(source.inputStream(), ByteArray(BUFFER)) { buf, n -> s.write(channel, buf, n) }
            }
        } finally {
            job.activeConnections.decrementAndGet()
            job.calls.remove(call)
        }
        val s = seg ?: return
        if (job.totalBytes <= 0) {
            s.extendTo(s.done - 1)
            job.totalBytes = s.done
        } else if (s.done < job.totalBytes) {
            throw IOException("Connection closed early")
        }
    }

    private suspend fun runProbed(job: DownloadJob) {
        val p = try {
            probe(job.url, job.headers)
        } catch (e: HttpStatusException) {
            // Some file services accept a full GET but reject a range probe.
            if (e.code !in setOf(400, 405, 501) || job.headers.containsKey(POST_BODY)) throw e
            fresh(job, job.url)
            return
        }
        if (isPageType(p.mime) && !p.attachment && !job.expectsPage) {
            // Probably a sign-in or error page; one plain request checks what it really is.
            fresh(job, job.url)
            return
        }
        // Redirected to the file's own address: if that stops working, start again from the link.
        if (p.finalUrl != job.url && job.fallbackUrl == null && !job.headers.containsKey(POST_BODY)) job.fallbackUrl = job.url
        job.suggestedName = job.suggestedName ?: p.fileName
        job.mime = p.mime ?: job.mime
        val canContinue = job.resumable && p.acceptsRanges && p.total == job.totalBytes &&
            job.segments.isNotEmpty() && job.partFile.exists() && job.partFile.length() == job.totalBytes
        if (!canContinue) {
            // The form was answered with a move to the file itself: from there it's a plain download.
            if (p.finalUrl != job.url && job.headers.containsKey(POST_BODY)) job.headers = job.headers - POST_BODY
            job.url = p.finalUrl
            job.totalBytes = p.total
            job.resumable = p.acceptsRanges
            job.segments.clear()
            job.partFile.delete()
            // Pieces of at least 2 MB: a small file gets a few connections, not dozens, which is
            // faster to set up and doesn't make servers like Wikimedia's think it's being flooded.
            if (job.resumable) job.segments.addAll(SegmentPlanner.plan(p.total, job.connections, 2L * 1024 * 1024))
        }
        job.partFile.parentFile?.mkdirs()
        RandomAccessFile(job.partFile, "rw").use { raf ->
            if (job.resumable) {
                if (raf.length() != job.totalBytes) raf.setLength(job.totalBytes)
                runSegments(job, raf.channel)
            } else {
                raf.setLength(0)
                runSingle(job, raf.channel)
            }
            raf.fd.sync()
        }
    }

    private suspend fun runSegments(job: DownloadJob, channel: FileChannel) = coroutineScope {
        val finished = Channel<Segment>(Channel.UNLIMITED)
        val pending = ArrayDeque(job.segments.filter { it.remaining() > 0 })
        var running = 0
        // How many connections this server will take. Starts at the setting and backs off by as many as
        // the server turned away, instead of failing the download.
        var limit = connectionsFor(job.totalBytes, job.connections)
        val throttled = java.util.concurrent.atomic.AtomicInteger(0)

        fun start(seg: Segment) {
            running++
            launch(lanes) {
                job.activeConnections.incrementAndGet()
                try {
                    fetchRange(job, seg, channel)
                } catch (e: ThrottledException) {
                    throttled.incrementAndGet()
                    delay(400)
                } finally {
                    job.activeConnections.decrementAndGet()
                    finished.trySend(seg)
                }
            }
        }

        fun stealWork(): Boolean {
            val victim = job.segments.maxByOrNull { it.remaining() } ?: return false
            val piece = victim.split(SegmentPlanner.MIN_SPLIT) ?: return false
            job.segments.add(piece)
            start(piece)
            return true
        }

        fun fill() {
            while (running < limit) {
                if (pending.isNotEmpty()) start(pending.removeFirst()) else if (!stealWork()) break
            }
        }

        fill()
        while (running > 0) {
            val seg = finished.receive()
            running--
            // Keep only as many connections as the server accepted. All of them turned away says nothing
            // about how many it does take: try half.
            val refused = throttled.getAndSet(0)
            if (refused > 0) limit = maxOf(1, if (refused >= limit) limit / 2 else limit - refused)
            if (seg.remaining() > 0) pending.addLast(seg) // handed back by a throttled connection
            fill()
        }
    }

    private suspend fun fetchRange(job: DownloadJob, seg: Segment, channel: FileChannel) {
        var failures = 0
        /** What the whole file had when this connection last failed for the first time. */
        var before = 0L
        val buf = ByteArray(RANGE_BUFFER)
        while (seg.remaining() > 0) {
            currentCoroutineContext().ensureActive()
            val req = request(job.url, job.headers).header("Range", "bytes=${seg.position}-${seg.end}").build()
            val call = client.newCall(req)
            job.calls.add(call)
            try {
                call.execute().use { resp ->
                    if (resp.code != 206) {
                        // The server is limiting connections: give this range back to the others.
                        if ((resp.code == 429 || resp.code == 503) && job.activeConnections.get() > 1) throw ThrottledException()
                        throw HttpStatusException(resp.code, retryAfterMs(resp.header("Retry-After")))
                    }
                    pump(resp.body!!.byteStream(), buf) { b, n -> failures = 0; seg.write(channel, b, n) }
                }
            } catch (e: ThrottledException) {
                // Not retried here: runSegments takes the range back and runs fewer connections.
                throw e
            } catch (e: IOException) {
                currentCoroutineContext().ensureActive()
                if (++failures == 1) before = job.downloadedBytes()
                // Turned away twice in a row (hung up on, or refused outright) while the others keep getting data:
                // the server takes fewer connections than this. The range goes back to the others.
                val turnedAway = failures >= 2 && job.activeConnections.get() > 1 && job.downloadedBytes() > before
                if (turnedAway) throw ThrottledException()
                // One of many refused is no reason to give up on the file; ask once more before believing it.
                val refusedOnce = e is HttpStatusException && e.code == 403 && failures == 1 && job.activeConnections.get() > 1
                if ((!retryable(e) && !refusedOnce) || failures > MAX_RETRIES) throw e
                delay(maxOf(backoff(failures), (e as? HttpStatusException)?.retryAfterMs ?: 0))
            } finally {
                job.calls.remove(call)
            }
        }
    }

    /** A server that can't go on in the middle of a file: when the connection breaks on the way, it's asked for all of it again. */
    private suspend fun runSingle(job: DownloadJob, channel: FileChannel) {
        var failures = 0
        while (true) {
            try {
                return runOnce(job, channel)
            } catch (e: IOException) {
                currentCoroutineContext().ensureActive()
                val got = job.segments.firstOrNull()?.done ?: 0L
                // Nothing at all came: that's an answer, not a broken connection. A form is sent once.
                if (got <= 0 || e is HttpStatusException || job.headers.containsKey(POST_BODY) || ++failures > MAX_FRESH || !startOver(got)) throw e
                delay(backoff(failures))
            }
        }
    }

    private suspend fun runOnce(job: DownloadJob, channel: FileChannel) {
        channel.truncate(0)
        val seg = Segment(0, if (job.totalBytes > 0) job.totalBytes - 1 else Long.MAX_VALUE / 4)
        job.segments.clear()
        job.segments.add(seg)
        val req = request(job.url, job.headers).build()
        val call = client.newCall(req)
        job.calls.add(call)
        job.activeConnections.incrementAndGet()
        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) throw HttpStatusException(resp.code, retryAfterMs(resp.header("Retry-After")))
                pump(resp.body!!.byteStream(), ByteArray(BUFFER)) { buf, n -> seg.write(channel, buf, n) }
            }
        } finally {
            job.activeConnections.decrementAndGet()
            job.calls.remove(call)
        }
        if (job.totalBytes <= 0) {
            seg.extendTo(seg.done - 1)
            job.totalBytes = seg.done
        } else if (seg.done < job.totalBytes) {
            throw IOException("Connection closed early")
        }
    }

    // ---------------------------------------------------------------- streams

    private suspend fun runStream(job: DownloadJob) = withContext(Dispatchers.IO) {
        var (text, base) = fetchText(job.url, job.headers)
        if (HlsParser.isMaster(text)) {
            val best = HlsParser.parseMaster(text, base).maxByOrNull { it.bandwidth }
                ?: throw UnsupportedStreamException("No playable quality found in this stream")
            if (best.separateAudio) throw SeparateSoundException()
            val r = fetchText(best.uri, job.headers)
            text = r.first; base = r.second
        }
        val pl = HlsParser.parseMedia(text, base)
        when {
            pl.encrypted -> throw UnsupportedStreamException("This stream is protected, so it can't be saved")
            !pl.ended -> throw UnsupportedStreamException("Live streams can't be saved")
            pl.usesByteRanges -> throw UnsupportedStreamException("This stream format isn't supported yet")
            pl.segments.isEmpty() -> throw UnsupportedStreamException("This stream is empty")
        }
        val parts = listOfNotNull(pl.initSegment) + pl.segments
        job.streamExtension = if (pl.initSegment != null) "mp4" else "ts"
        job.streamParts = parts.size
        job.workDir.mkdirs()
        val existing = parts.indices.map { File(job.workDir, pieceName(it)) }.filter { it.exists() }
        job.streamPartsDone.set(existing.size)
        job.streamBytes.set(existing.sumOf { it.length() })

        val gate = Semaphore(job.connections.coerceIn(1, 16))
        coroutineScope {
            parts.forEachIndexed { i, url ->
                val out = File(job.workDir, pieceName(i))
                if (out.exists()) return@forEachIndexed
                launch(lanes) {
                    gate.withPermit {
                        job.activeConnections.incrementAndGet()
                        try { fetchPiece(job, url, out) } finally { job.activeConnections.decrementAndGet() }
                        job.streamPartsDone.incrementAndGet()
                    }
                }
            }
        }
        job.partFile.parentFile?.mkdirs()
        FileOutputStream(job.partFile).use { out ->
            // The pieces are joined by the kernel, piece after piece, without passing through the app.
            val ch = out.channel
            for (i in parts.indices) MediaStoreSaver.copyAll(File(job.workDir, pieceName(i)), ch)
            out.fd.sync()
        }
        job.totalBytes = job.partFile.length()
        job.workDir.deleteRecursively()
    }

    private suspend fun fetchPiece(job: DownloadJob, url: String, out: File) {
        var failures = 0
        val tmp = File(out.path + ".tmp")
        val buf = ByteArray(BUFFER)
        while (true) {
            currentCoroutineContext().ensureActive()
            var counted = 0L
            val call = client.newCall(request(url, job.headers).build())
            job.calls.add(call)
            try {
                call.execute().use { resp ->
                    if (!resp.isSuccessful) throw HttpStatusException(resp.code, retryAfterMs(resp.header("Retry-After")))
                    FileOutputStream(tmp).use { fos ->
                        pump(resp.body!!.byteStream(), buf) { b, n ->
                            fos.write(b, 0, n)
                            counted += n
                            job.streamBytes.addAndGet(n.toLong())
                            true
                        }
                    }
                }
                if (!tmp.renameTo(out)) throw IOException("Couldn't save part")
                return
            } catch (e: IOException) {
                job.streamBytes.addAndGet(-counted)
                tmp.delete()
                currentCoroutineContext().ensureActive()
                if (!retryable(e) || ++failures > MAX_RETRIES) throw e
                delay(maxOf(backoff(failures), (e as? HttpStatusException)?.retryAfterMs ?: 0))
            } catch (e: CancellationException) {
                job.streamBytes.addAndGet(-counted)
                tmp.delete()
                throw e
            } finally {
                job.calls.remove(call)
            }
        }
    }

    private fun fetchText(url: String, headers: Map<String, String>): Pair<String, String> {
        client.newCall(request(url, headers).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw HttpStatusException(resp.code)
            // Read up to a limit: a "playlist" that never ends would fill the phone's memory and close the app.
            val src = resp.body?.source() ?: throw UnsupportedStreamException("This isn't a stream playlist")
            src.request(MAX_PLAYLIST + 1)
            if (src.buffer.size > MAX_PLAYLIST) throw UnsupportedStreamException("This stream's playlist is too long")
            val body = src.buffer.readUtf8()
            if (!body.trimStart().startsWith("#EXTM3U")) throw UnsupportedStreamException("This isn't a stream playlist")
            return body to resp.request.url.toString()
        }
    }

    // ---------------------------------------------------------------- helpers

    /**
     * Reads [input] to its end, or until [write] has had enough (false). A connection gives a few kilobytes at a time, however
     * big [buf] is; saved one by one, that's a hundred thousand little writes for a film, which kept a phone's processor from
     * fetching. They're gathered until [buf] is full, or for a moment when they come in slowly. Whatever ends it, what
     * came in is kept.
     */
    private suspend fun pump(input: InputStream, buf: ByteArray, write: (ByteArray, Int) -> Boolean) {
        var have = 0
        var since = 0L
        try {
            while (true) {
                currentCoroutineContext().ensureActive()
                val n = input.read(buf, have, buf.size - have)
                if (n < 0) break
                val now = System.nanoTime()
                if (have == 0) since = now
                have += n
                if (have == buf.size || now - since >= GATHER_NS) {
                    val all = have
                    have = 0
                    if (!write(buf, all)) return
                }
                pace.took(n)
            }
        } catch (e: Throwable) {
            val left = have
            have = 0
            if (left > 0) runCatching { write(buf, left) }
            throw e
        }
        if (have > 0) write(buf, have)
    }

    private fun request(url: String, headers: Map<String, String>, identity: Boolean = true): Request.Builder {
        val b = Request.Builder().url(url)
        for ((k, v) in headers) {
            if (k.equals("Range", true) || k.equals("Host", true) || k.equals("Accept-Encoding", true)) continue
            if (k == POST_BODY) {
                b.post(v.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
                // A browser sends the form's page as Origin with a POST; some servers check it.
                (headers["Referer"] ?: url).toHttpUrlOrNull()?.let { u ->
                    b.header("Origin", "${u.scheme}://${u.host}" + if (u.port != okhttp3.HttpUrl.defaultPort(u.scheme)) ":${u.port}" else "")
                }
                continue
            }
            b.header(k, v)
        }
        // Byte offsets must refer to the file itself, never a compressed copy.
        if (identity) b.header("Accept-Encoding", "identity")
        return b
    }

    private fun retryable(e: IOException) = when (e) {
        is UnsupportedStreamException, is SeparateSoundException -> false
        is HttpStatusException -> e.code == 408 || e.code == 429 || e.code >= 500
        else -> true
    }

    private fun backoff(failures: Int) = minOf(800L * failures * failures, 15_000L)

    private fun pieceName(i: Int) = "%06d.part".format(i)

    companion object {
        /** Not sent as a header: the URL-encoded body of a download that must be asked for by POST. */
        const val POST_BODY = "\u0000post"
        /** Big reads mean fewer system calls and disk writes per megabyte. */
        const val BUFFER = 256 * 1024
        /** For one of many connections: they add up. */
        private const val RANGE_BUFFER = 64 * 1024
        /** The longest that bytes wait for more before they're saved. */
        private const val GATHER_NS = 150_000_000L
        const val MAX_RETRIES = 6
        /** How often a file that can't be resumed is begun again by itself. */
        const val MAX_FRESH = 3
        /**
         * How many of the [wanted] connections a file of [total] bytes gets: up to eight for any, and one more for
         * every megabyte. Setting up dozens takes longer than fetching a photo, and looks like an attack to its server.
         */
        internal fun connectionsFor(total: Long, wanted: Int): Int =
            minOf(wanted.toLong(), maxOf(8L, total / (1024 * 1024))).toInt().coerceAtLeast(1)
        /**
         * Downloads wait for the network on threads of their own: five files with 32 connections each would
         * take every thread there is for reading and writing, and the rest of the app would wait for them.
         */
        private val lanes = Dispatchers.IO.limitedParallelism(5 * 32)
        /** A ten-hour stream's playlist is about one megabyte. */
        const val MAX_PLAYLIST = 16L * 1024 * 1024
    }
}

object ContentDisposition {
    fun fileName(header: String?): String? {
        if (header.isNullOrBlank()) return null
        Regex("filename\\*\\s*=\\s*([^']*)'[^']*'([^;]+)", RegexOption.IGNORE_CASE).find(header)?.let { m ->
            val charset = m.groupValues[1].ifBlank { "UTF-8" }
            return try {
                java.net.URLDecoder.decode(m.groupValues[2].trim().trim('"').replace("+", "%2B"), charset)
            } catch (e: Exception) { m.groupValues[2] }.let(::sanitize)
        }
        Regex("filename\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE).find(header)?.let { return sanitize(it.groupValues[1]) }
        Regex("filename\\s*=\\s*([^;]+)", RegexOption.IGNORE_CASE).find(header)?.let { return sanitize(it.groupValues[1].trim()) }
        return null
    }

    /**
     * Characters that show nothing but change how a name reads: "invoice\u202Efdp.apk" is drawn as
     * "invoicekpa.pdf", so an app could pass for a document. Joiners stay: Hindi, Persian and emoji need them.
     */
    private val DISGUISES = Regex("[\\u007f-\\u009f\\u00ad\\u061c\\u180e\\u200b\\u200e\\u200f\\u2028-\\u202e\\u2060-\\u206f\\ufeff\\ufff9-\\ufffb]")

    fun sanitize(name: String): String? {
        val clean = name.substringAfterLast('/').substringAfterLast('\\').replace(DISGUISES, "")
            .replace(Regex("[\\u0000-\\u001f<>:\"|?*]"), "_").trim().trim('.').trim()
        if (clean.length <= MAX_NAME) return clean.ifBlank { null }
        // Too long: the end says what the file is, so that's never what gets cut.
        val ext = clean.substringAfterLast('.', "").takeIf { it.length in 1..12 && it.all(Char::isLetterOrDigit) }
        return if (ext == null) clean.take(MAX_NAME) else clean.substringBeforeLast('.').take(MAX_NAME - 1 - ext.length).trimEnd() + "." + ext
    }

    private const val MAX_NAME = 180
}
