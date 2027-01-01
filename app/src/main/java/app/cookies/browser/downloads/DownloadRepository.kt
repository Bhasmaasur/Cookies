package app.cookies.browser.downloads

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.mutableStateListOf
import app.cookies.browser.data.Settings
import app.cookies.browser.data.replaceWith
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Protocol
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

/**
 * The download queue: starts, pauses, resumes and saves downloads, and keeps
 * progress for the UI. All public methods are called on the main thread.
 */
class DownloadRepository(
    private val context: Context,
    private val settings: Settings,
    private val scope: CoroutineScope,
    client: OkHttpClient,
    private val site: SiteEngine,
    private val network: NetworkWatch = PhoneNetwork(context),
) {
    val items = mutableStateListOf<DownloadItem>()
    private val pace = Pace()

    // One TCP connection per range is the whole point, so no HTTP/2 multiplexing here.
    private fun engineFor(client: OkHttpClient) = DownloadEngine(
        client.newBuilder()
            .protocols(listOf(Protocol.HTTP_1_1))
            // Keep plenty of finished connections warm, so a new range skips the TCP and TLS handshake.
            .connectionPool(okhttp3.ConnectionPool(64, 5, TimeUnit.MINUTES))
            .readTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addNetworkInterceptor(BrowserHeaders.SiteInterceptor)
            .build(),
        // A download made with one request goes as the browser's would: HTTP/2 where the site has it.
        client.newBuilder().readTimeout(30, TimeUnit.SECONDS).addNetworkInterceptor(BrowserHeaders.SiteInterceptor).build(),
        pace,
        // On mobile data, much that would have to come a second time is for you to decide.
        startOver = { got -> !network.metered || got < 50L * 1024 * 1024 },
    )
    private val engine = engineFor(client)
    /** Private tabs' downloads have their own cookies and connections. */
    private fun engineOf(item: DownloadItem) = item.session?.let { s -> s.engine ?: engineFor(s.http).also { s.engine = it } } ?: engine

    /** The brands the browser's pages report (client hints), so downloads report the same. */
    @Volatile var browserBrands: List<Pair<String, String>> = emptyList()

    /**
     * Fetches a file through the page that offers it (set while the browser is open): for sites that
     * refuse the app's own request, and for files a page built itself (blob: addresses).
     */
    @Volatile var pageFetcher: (suspend (item: DownloadItem, url: String, out: File, progress: (Long, Long) -> Unit) -> PageDownloads.Result)? = null
    private val jobs = HashMap<Long, DownloadJob>()
    private val running = HashMap<Long, Job>()
    private val lastSample = HashMap<Long, Pair<Long, Long>>() // id → (time, bytes)
    private val interrupted = HashSet<Long>()
    private val partDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "partial")
    /** A private tab's: whatever is there when Cookies starts is from before, and goes. */
    private val privateParts = File(partDir, "private")
    private fun partsOf(item: DownloadItem) = if (item.isPrivate) privateParts else partDir
    private val stateFile = File(context.filesDir, "downloads.json")
    private var ticker: Job? = null
    private var lastPersist = 0L
    private var persistVersion = 0L
    @Volatile private var writtenVersion = 0L
    private var lastId = 0L
    private var persistAsked = false

    init {
        if (privateParts.exists()) privateParts.deleteRecursively()
        load()
        network.onChange { scope.launch(Dispatchers.Main) { wake() } }
    }

    fun hasActive() = running.isNotEmpty()

    fun enqueue(
        url: String,
        fileName: String,
        isStream: Boolean = false,
        referer: String? = null,
        userAgent: String? = null,
        mime: String? = null,
        nameLocked: Boolean = false,
        postBody: String? = null,
        fallbackUrl: String? = null,
        singleRequest: Boolean = false,
        /** The tab whose page made the file (a blob: address): only that page can read it. */
        pageTabId: Long? = null,
        start: Start = Start.NOW,
        session: PrivateSession? = null,
    ): DownloadItem {
        // The same file again: no second copy in the list (and no second notification).
        items.firstOrNull { it.url == url && it.session === session && it.site == null && it.status != DownloadStatus.COMPLETED }?.let { existing ->
            if (existing.status == DownloadStatus.FAILED || existing.status == DownloadStatus.PAUSED) resume(existing.id)
            return existing
        }
        val id = newId()
        val item = DownloadItem(id, url, ContentDisposition.sanitize(fileName) ?: "download", isStream,
            System.currentTimeMillis(), referer, userAgent, nameLocked, session)
        session?.keepFor(url, fallbackUrl, referer)
        item.mime = mime
        item.postBody = postBody
        item.fallbackUrl = fallbackUrl?.takeIf { it != url && (it.startsWith("https://") || it.startsWith("http://")) }
        item.singleRequest = singleRequest
        item.viaPage = url.startsWith("blob:")
        item.pageTabId = pageTabId
        item.startAt = start.at
        item.onlyWifi = start.onWifi
        items.add(0, item)
        schedule()
        persist(force = true)
        return item
    }

    /**
     * A page link (YouTube and the like), or a stream that sends its sound separately, that yt-dlp downloads
     * in the quality [spec]. [ownName]: call the file [title], whatever the site calls it.
     */
    fun enqueueSite(
        url: String, title: String, spec: String, thumbUrl: String?, estimate: Long,
        options: SiteOptions? = null, ownName: Boolean = false, start: Start = Start.NOW, session: PrivateSession? = null,
    ): DownloadItem {
        // Asked for twice in the same quality: the one that's there goes on.
        items.firstOrNull { it.url == url && it.session === session && it.site == spec && it.siteOptions == options && it.status != DownloadStatus.COMPLETED }?.let { existing ->
            if (existing.status == DownloadStatus.FAILED || existing.status == DownloadStatus.PAUSED) resume(existing.id)
            return existing
        }
        val id = newId()
        val item = DownloadItem(id, url, ContentDisposition.sanitize(title) ?: "video", false,
            System.currentTimeMillis(), null, null, true, session)
        session?.keepFor(url)
        item.site = spec
        item.siteOptions = options
        item.ownName = ownName
        item.thumbUrl = thumbUrl
        item.startAt = start.at
        item.onlyWifi = start.onWifi
        if (estimate > 0) item.totalBytes = estimate
        items.add(0, item)
        schedule()
        persist(force = true)
        return item
    }

    fun pause(id: Long) {
        val item = find(id) ?: return
        if (item.site != null) site.pause(id)
        running[id]?.cancel()
        jobs[id]?.abortConnections()
        if (item.status == DownloadStatus.RUNNING || item.status == DownloadStatus.QUEUED) item.status = DownloadStatus.PAUSED
        item.speed = 0
        persist(force = true)
    }

    fun pauseAll() { items.filter { it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.QUEUED }.forEach { pause(it.id) } }

    fun resume(id: Long) {
        val item = find(id) ?: return
        if (item.status == DownloadStatus.PAUSED || item.status == DownloadStatus.FAILED) {
            item.status = DownloadStatus.QUEUED
            item.error = null
            schedule()
        }
    }

    /** Doesn't wait any longer: with mobile data too, and before its time. */
    fun startNow(id: Long) {
        val item = find(id) ?: return
        item.startAt = 0
        item.anyNetwork = true
        if (item.status == DownloadStatus.QUEUED) schedule() else resume(id)
        persist(force = true)
    }

    /** What keeps [item] from starting, when it isn't the others before it. */
    private fun waitsFor(item: DownloadItem): Waits? = when {
        item.startAt > System.currentTimeMillis() -> Waits.LATER
        // It comes out of a page that's open: nothing to do with the network.
        item.url.startsWith("blob:") -> null
        !network.online -> Waits.NETWORK
        (settings.downloadsOnWifi || item.onlyWifi) && network.metered && !item.anyNetwork -> Waits.WIFI
        else -> null
    }

    /** The network changed, a time has come, or a setting did: what may go on does, and what may not any more waits. */
    fun wake() {
        pace.most = settings.downloadSpeedLimit * 1024L
        if (network.online) for (item in items.toList()) if (item.id in running && item.status == DownloadStatus.RUNNING && waitsFor(item) == Waits.WIFI) hold(item)
        schedule()
    }

    /** Stops a running download and puts it back in the queue; what it has stays. */
    private fun hold(item: DownloadItem) {
        if (item.site != null) site.pause(item.id)
        item.status = DownloadStatus.QUEUED
        item.waits = waitsFor(item)
        item.speed = 0
        running[item.id]?.cancel()
        jobs[item.id]?.abortConnections()
    }

    /** The connection was lost, not the file: true when [item] goes on by itself once there's a network again. */
    private suspend fun waitsOut(item: DownloadItem, e: Throwable): Boolean {
        val lost = e is SiteException || e is IOException && e !is HttpStatusException && e !is NotAFileException && e !is UnsupportedStreamException && e !is PageFetchException
        if (!lost || item.viaPage) return false
        // The connection breaks a moment before Android says that the network is gone.
        var patience = 10
        while (network.online && patience-- > 0) delay(300)
        if (network.online) return false
        item.status = DownloadStatus.QUEUED
        item.waits = Waits.NETWORK
        item.processing = false
        item.error = null
        item.speed = 0
        return true
    }

    /** Resumes downloads that were running when the app last closed. */
    fun resumeInterrupted() {
        // Android refuses the service while Cookies is out of sight. Now that it's back, downloads get it, for when you leave again.
        if (running.isNotEmpty() && !DownloadService.up) DownloadService.ensureRunning(context)
        if (interrupted.isEmpty()) return
        interrupted.toList().forEach { resume(it) }
        interrupted.clear()
    }

    fun remove(id: Long, deleteFile: Boolean) {
        val item = find(id) ?: return
        if (item.site != null) site.pause(id)
        running[id]?.cancel()
        jobs[id]?.abortConnections()
        jobs.remove(id)
        items.remove(item)
        scope.launch(Dispatchers.IO) {
            if (item.site != null) { delay(300); site.dirFor(id, item.isPrivate).deleteRecursively() }
            File(partsOf(item), "$id.part").delete()
            File(partsOf(item), "$id.d").deleteRecursively()
            if (deleteFile) item.contentUri?.let { MediaStoreSaver.delete(context, it) }
        }
        persist(force = true)
    }

    fun clearFinished() {
        items.filter { it.status == DownloadStatus.COMPLETED }.forEach { items.remove(it) }
        persist(force = true)
    }

    fun openIntent(item: DownloadItem): Intent? {
        val uri = item.contentUri ?: return null
        return Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(uri), item.mime ?: "*/*")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun shareIntent(item: DownloadItem): Intent? {
        val uri = item.contentUri ?: return null
        val send = Intent(Intent.ACTION_SEND).setType(item.mime ?: "*/*").putExtra(Intent.EXTRA_STREAM, Uri.parse(uri))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(send, item.fileName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    // ------------------------------------------------------------- scheduling

    private fun schedule() {
        val limit = settings.parallelDownloads.coerceIn(1, 6)
        pace.most = settings.downloadSpeedLimit * 1024L
        for (item in items.asReversed()) {
            if (item.status != DownloadStatus.QUEUED || item.id in running) continue
            item.waits = waitsFor(item)
            if (item.waits == null && running.size < limit) start(item)
        }
        planAhead()
        if (running.isNotEmpty()) {
            DownloadService.ensureRunning(context)
            startTicker()
        }
    }

    private var planned = false
    private var timer: Job? = null

    /** For those that wait: a clock while Cookies is open, and word to Android for when it isn't. */
    internal fun planAhead(soonest: Long = 1_000L) {
        val waiting = items.filter { it.status == DownloadStatus.QUEUED && it.waits != null }
        timer?.cancel()
        timer = waiting.filter { it.waits == Waits.LATER }.minOfOrNull { it.startAt }?.let { at ->
            scope.launch(Dispatchers.Main) { delay((at - System.currentTimeMillis()).coerceAtLeast(0) + 200); schedule() }
        }
        if (waiting.isNotEmpty() || planned) { planned = waiting.isNotEmpty(); DownloadWaiter.plan(context, waiting, soonest = soonest) }
    }

    private fun start(item: DownloadItem) {
        if (item.site != null) return startSite(item, item.site!!)
        if (PlayLimits.blocks(item.url)) {
            item.status = DownloadStatus.FAILED
            item.error = PlayLimits.YOUTUBE_MESSAGE
            item.speed = 0
            persist(force = true)
            return
        }
        val headers = buildMap {
            val ua = item.userAgent ?: DEFAULT_UA
            put("User-Agent", ua)
            // What Chrome sends with a tapped link: without these, sites that guard their files take
            // the download for a script and refuse it (one answered "517").
            val locales = android.os.LocaleList.getDefault().let { l -> (0 until l.size()).map { l[it] } }
            putAll(BrowserHeaders.forDownload(ua, locales, browserBrands, item.isStream, item.url))
            item.referer?.let { put("Referer", it) }
            item.postBody?.let { put(DownloadEngine.POST_BODY, it) }
            // Cookies come from the browser's store for each address on the way (see WebViewCookieJar).
        }
        val job = jobs.getOrPut(item.id) {
            DownloadJob(item.id, item.url, headers, File(partsOf(item), "${item.id}.part"), File(partsOf(item), "${item.id}.d"),
                settings.connectionsPerDownload, item.isStream).also { it.fallbackUrl = item.fallbackUrl }
        }
        job.singleRequest = item.singleRequest
        job.expectsPage = item.fileName.substringAfterLast('.', "").lowercase() in PAGE_EXTENSIONS ||
            item.mime?.startsWith("text/html") == true
        // After the form was answered with a move to the file, the file is asked for plainly.
        job.headers = if (job.url != item.url) headers - DownloadEngine.POST_BODY else headers
        job.connections = settings.connectionsPerDownload.coerceIn(1, 32)
        item.status = DownloadStatus.RUNNING
        item.error = null
        lastSample[item.id] = System.nanoTime() to job.downloadedBytes()

        running[item.id] = scope.launch(Dispatchers.Main) {
            try {
                if (item.viaPage) {
                    throughPage(item, job, item.url)
                } else {
                    try {
                        engineOf(item).run(job)
                    } catch (e: IOException) {
                        // The site refused the app but shows the file to its page: the page fetches it.
                        if (pageFetcher == null || item.isStream || !pageCanHelp(e)) throw e
                        if (!isActive || item.status == DownloadStatus.PAUSED || find(item.id) == null) throw e
                        item.error = null
                        throughPage(item, job, item.fallbackUrl ?: item.url, e)
                    }
                }
                sample(item, job)
                item.status = DownloadStatus.SAVING
                val name = finalName(item, job)
                val mime = MediaStoreSaver.mimeFor(name, if (item.isStream) streamMime(job) else job.mime ?: item.mime)
                val uri = withContext(Dispatchers.IO) { MediaStoreSaver.save(context, job.partFile, name, mime) }
                item.fileName = name
                item.mime = mime
                item.contentUri = uri.toString()
                item.totalBytes = job.totalBytes
                item.downloadedBytes = job.totalBytes
                item.fraction = 1f
                item.speed = 0
                item.completedAt = System.currentTimeMillis()
                item.status = DownloadStatus.COMPLETED
                item.postBody = null
                jobs.remove(item.id)
                Notifications.completed(context, item)
                // Cookies keeps no list of finished downloads: the file stays in Downloads, the entry goes.
                items.remove(item)
            } catch (e: CancellationException) {
                // Paused or removed.
            } catch (e: SeparateSoundException) {
                // Saved piece by piece this would be a silent video. The media engine fetches both and joins them.
                if (!isActive || item.status == DownloadStatus.PAUSED || find(item.id) == null) return@launch
                item.site = "v:best"
                item.siteOptions = SiteOptions(referer = item.referer.orEmpty(), userAgent = item.userAgent.orEmpty())
                item.ownName = true
                item.fileName = item.fileName.substringBeforeLast('.', item.fileName)
                jobs.remove(item.id)
                item.status = DownloadStatus.QUEUED
            } catch (e: Exception) {
                // Pausing or removing can make the connection fail before the cancel arrives: that's not a failure.
                // It may wait again by then (paused and resumed at once): it starts over from "finally" below.
                if (!isActive || item.status == DownloadStatus.PAUSED || find(item.id) == null) return@launch
                if (waitsOut(item, e)) return@launch
                item.status = DownloadStatus.FAILED
                item.error = friendly(e)
                item.speed = 0
                Notifications.failed(context, item)
            } finally {
                running.remove(item.id)
                item.connections = 0
                persist(force = true)
                schedule()
            }
        }
    }

    /** Downloads [url] through the page that offers it; [cause] is why the app's own request failed. */
    private suspend fun throughPage(item: DownloadItem, job: DownloadJob, url: String, cause: IOException? = null) {
        val fetcher = pageFetcher ?: throw (cause ?: PageFetchException("Open the page in Cookies, then retry"))
        job.segments.clear()
        job.resumable = false
        val seg = Segment(0, Long.MAX_VALUE / 4)
        job.segments.add(seg)
        job.totalBytes = -1
        val result = try {
            fetcher(item, url, job.partFile) { done, total ->
                seg.reached(done)
                if (total > 0) { job.totalBytes = total; seg.extendTo(total - 1) }
            }
        } catch (e: PageFetchException) {
            // The page couldn't either: the app's own error says more, when there was one.
            throw cause ?: e
        }
        withContext(Dispatchers.IO) {
            // A sign-in or error page is never saved as the file (the page got one too).
            val start = job.partFile.inputStream().use { input -> ByteArray(1024).let { b -> String(b, 0, maxOf(0, input.read(b))) } }
            if (isPageType(result.mime) && !job.expectsPage && looksLikeHtml(start)) {
                throw NotAFileException()
            }
        }
        seg.reached(result.bytes)
        seg.extendTo(result.bytes - 1)
        job.totalBytes = result.bytes
        result.fileName?.let { job.suggestedName = it }
        result.mime?.let { job.mime = it }
        result.finalUrl?.takeIf { it.startsWith("http") }?.let { job.url = it }
    }

    private fun startSite(item: DownloadItem, spec: String) {
        item.status = DownloadStatus.RUNNING
        item.error = null
        item.processing = false
        item.speed = 0
        val estimate = item.totalBytes.takeIf { it > 0 } ?: -1L
        running[item.id] = scope.launch(Dispatchers.Main) {
            try {
                // yt-dlp prints a line per progress step on its own thread; fold them into numbers
                // there and hand the UI a fresh copy a few times a second.
                var doneBefore = 0L
                var partTotal = 0L
                var partDone = 0L
                var speed = 0L
                var processing = false
                var lastPost = 0L
                val result = site.download(item.id, item.url, spec, settings.connectionsPerDownload, item.siteOptions ?: SiteOptions(), item.ownName, settings.downloadSpeedLimit, item.session) { line ->
                    when {
                        SiteEngine.isNewFile(line) -> {
                            doneBefore += partTotal; partTotal = 0; partDone = 0
                            // Added before the page was read: it was called by its address until now.
                            if (!item.ownName) SiteEngine.titleIn(line)?.let(ContentDisposition::sanitize)?.let { title ->
                                scope.launch(Dispatchers.Main) { if (item.status == DownloadStatus.RUNNING) item.fileName = title }
                            }
                        }
                        SiteEngine.isPostProcessing(line) -> processing = true
                        else -> SiteEngine.parseProgress(line)?.let { p ->
                            if (p.totalBytes > 0) partTotal = p.totalBytes
                            partDone = (p.percent * partTotal).toLong()
                            speed = p.speed
                        } ?: SiteEngine.cutBytes(line)?.let { partDone = it }
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastPost > 250 || processing) {
                        lastPost = now
                        val got = doneBefore + partDone
                        val total = maxOf(estimate, doneBefore + partTotal)
                        val sp = speed
                        val pp = processing
                        scope.launch(Dispatchers.Main) {
                            if (item.status != DownloadStatus.RUNNING && item.status != DownloadStatus.SAVING) return@launch
                            item.downloadedBytes = got
                            if (total > 0) {
                                item.totalBytes = total
                                item.fraction = (got.toDouble() / total).toFloat().coerceIn(0f, 0.99f)
                            }
                            item.speed = if (pp) 0 else sp
                            item.connections = 0
                            if (pp && !item.processing) { item.processing = true; item.status = DownloadStatus.SAVING }
                        }
                    }
                }
                item.status = DownloadStatus.SAVING
                item.processing = false
                val file = result.file
                item.note = result.note
                val name = (if (item.ownName) ContentDisposition.sanitize(item.fileName + "." + file.extension) else ContentDisposition.sanitize(file.name)) ?: file.name
                val mime = SiteEngine.mimeFor(name) ?: MediaStoreSaver.mimeFor(name, null)
                val size = file.length()
                val uri = withContext(Dispatchers.IO) {
                    MediaStoreSaver.save(context, file, name, mime).also {
                        // "Title.en.srt" beside "Title.mp4", where players look for it.
                        for (text in result.subtitles) runCatching {
                            val language = text.name.removeSuffix("." + text.extension).substringAfterLast('.', "")
                            MediaStoreSaver.save(context, text, name.substringBeforeLast('.') + (if (language.isEmpty()) "" else ".$language") + "." + text.extension, "application/x-subrip")
                        }
                        site.dirFor(item.id, item.isPrivate).deleteRecursively()
                    }
                }
                item.fileName = name
                item.mime = mime
                item.contentUri = uri.toString()
                item.totalBytes = size
                item.downloadedBytes = size
                item.fraction = 1f
                item.speed = 0
                item.completedAt = System.currentTimeMillis()
                item.status = DownloadStatus.COMPLETED
                item.postBody = null
                Notifications.completed(context, item)
                items.remove(item)
            } catch (e: CancellationException) {
                // Paused or removed.
            } catch (e: Exception) {
                // Pausing or removing can make the connection fail before the cancel arrives: that's not a failure.
                // It may wait again by then (paused and resumed at once): it starts over from "finally" below.
                if (!isActive || item.status == DownloadStatus.PAUSED || find(item.id) == null) return@launch
                if (waitsOut(item, e)) return@launch
                item.status = DownloadStatus.FAILED
                item.processing = false
                item.error = friendly(e)
                item.engineMayHelp = (e as? SiteException)?.engineMayHelp == true
                item.speed = 0
                Notifications.failed(context, item)
            } finally {
                running.remove(item.id)
                persist(force = true)
                schedule()
            }
        }
    }

    private fun finalName(item: DownloadItem, job: DownloadJob): String {
        var name = item.fileName
        if (!item.nameLocked) job.suggestedName?.let { name = it }
        if (item.isStream) {
            val ext = job.streamExtension ?: "ts"
            name = name.substringBeforeLast('.', name) + "." + ext
        } else if (!item.nameLocked) {
            val type = LinkFormats.type(job.mime ?: item.mime)
            name = LinkFormats.withType(name, type)
            if ('.' !in name && type != null) {
                android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(type)?.let { name = "$name.$it" }
            }
        }
        return name
    }

    private fun streamMime(job: DownloadJob) = if (job.streamExtension == "mp4") "video/mp4" else "video/mp2t"

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch(Dispatchers.Main) {
            while (running.isNotEmpty()) {
                delay(500)
                for (id in running.keys.toList()) {
                    val item = find(id) ?: continue
                    val job = jobs[id] ?: continue
                    sample(item, job)
                }
                if (System.currentTimeMillis() - lastPersist > 4000) persist()
            }
        }
    }

    private fun sample(item: DownloadItem, job: DownloadJob) {
        val now = System.nanoTime()
        val bytes = job.downloadedBytes()
        val (t0, b0) = lastSample[item.id] ?: (now to bytes)
        val dt = (now - t0) / 1e9
        if (dt > 0.2) {
            val inst = ((bytes - b0).coerceAtLeast(0) / dt).toLong()
            item.speed = if (item.speed == 0L) inst else (item.speed * 0.6 + inst * 0.4).toLong()
            lastSample[item.id] = now to bytes
        }
        item.downloadedBytes = bytes
        item.totalBytes = job.totalBytes
        item.fraction = job.fraction()
        item.connections = job.activeConnections.get()
        if (job.isStream) {
            item.partsDone = job.streamPartsDone.get()
            item.partsTotal = job.streamParts
        } else if (job.totalBytes > 0) {
            val total = job.totalBytes.toFloat()
            item.bars = job.segments.sortedBy { it.start }.map { s ->
                SegmentBar(s.start / total, (s.end + 1) / total, (s.start + s.done) / total)
            }
        }
    }

    private fun friendly(e: Throwable): String = when (e) {
        is SiteException -> e.message ?: "The download engine couldn't save this"
        is UnsupportedStreamException -> e.message ?: "This stream can't be saved"
        is PageFetchException -> e.message ?: "The page couldn't fetch the file"
        is NotAFileException -> "The site sent a web page, not the file. Open the page in Cookies: you may need to sign in, " +
            "or the link expired or reached the site's download limit."
        is HttpStatusException -> when (e.code) {
            401, 403 -> "The site refused the download (${e.code}). Try again from the page."
            404, 410 -> "The file is no longer there (${e.code})"
            416 -> "The server couldn't resume this file"
            429 -> "The site is limiting downloads right now. Try again in a minute."
            503 -> "The site is busy right now (503). Try again in a minute."
            in 500..599 -> if (e.code in STANDARD_CODES) "The server had a problem (${e.code})"
                else "The site refused the download (${e.code}). Open the page in Cookies and retry from there."
            else -> if (e.code in STANDARD_CODES) "The site refused the download (${e.code})"
                else "The site refused the download (${e.code}). Open the page in Cookies and retry from there."
        }
        is UnknownHostException -> "No connection, or the site can't be found"
        is SocketTimeoutException -> "The connection timed out"
        is SSLException -> "The secure connection failed"
        else -> e.message ?: "Something went wrong"
    }

    /** Never the same twice: thirty pictures chosen in the Grabber are added in a moment, and each has its own file by its number. */
    private fun newId() = maxOf(System.currentTimeMillis() * 10, lastId + 1, (items.maxOfOrNull { it.id } ?: 0) + 1).also { lastId = it }

    private fun find(id: Long) = items.firstOrNull { it.id == id }

    // ------------------------------------------------------------ persistence

    private fun persist(force: Boolean = false) {
        if (!force) { if (System.currentTimeMillis() - lastPersist >= 2000) write(); return }
        // Asked for by each of many at once: written down once, after the last.
        if (persistAsked) return
        persistAsked = true
        scope.launch(Dispatchers.Main) { persistAsked = false; write() }
    }

    private fun write() {
        lastPersist = System.currentTimeMillis()
        val arr = JSONArray()
        for (it in items) {
            if (it.isPrivate) continue
            val o = JSONObject()
                .put("id", it.id).put("url", it.url).put("name", it.fileName).put("stream", it.isStream)
                .put("created", it.createdAt).put("status", it.status.name).put("total", it.totalBytes)
                .put("done", it.downloadedBytes).put("lock", it.nameLocked)
            it.referer?.let { r -> o.put("ref", r) }
            it.postBody?.let { b -> o.put("post", b) }
            it.fallbackUrl?.let { f -> o.put("fallback", f) }
            if (it.singleRequest) o.put("single", true)
            it.userAgent?.let { u -> o.put("ua", u) }
            it.error?.let { er -> o.put("err", er) }
            it.contentUri?.let { u -> o.put("uri", u) }
            it.mime?.let { m -> o.put("mime", m) }
            it.site?.let { v -> o.put("site", v) }
            it.siteOptions?.let { v -> o.put("opts", v.toJson()) }
            if (it.ownName) o.put("own", true)
            if (it.startAt > 0) o.put("startAt", it.startAt)
            if (it.anyNetwork) o.put("anyNet", true)
            if (it.onlyWifi) o.put("onlyWifi", true)
            it.thumbUrl?.let { v -> o.put("thumb", v) }
            if (it.completedAt > 0) o.put("completed", it.completedAt)
            jobs[it.id]?.let { j ->
                o.put("jobUrl", j.url).put("jobTotal", j.totalBytes).put("resumable", j.resumable)
                j.suggestedName?.let { s -> o.put("suggested", s) }
                o.put("jobFallback", j.fallbackUrl ?: "")
                j.mime?.let { m -> o.put("jobMime", m) }
                val segs = JSONArray()
                j.segments.forEach { s -> segs.put(JSONArray().put(s.start).put(s.end).put(s.done)) }
                o.put("segs", segs)
            }
            arr.put(o)
        }
        val text = arr.toString()
        val version = ++persistVersion
        scope.launch(Dispatchers.IO) {
            synchronized(stateFile) {
                // Writes can run out of order; an older list must never replace a newer one.
                if (version < writtenVersion) return@synchronized
                writtenVersion = version
                // A download that fills the phone gets here too: the list then stays as it was.
                stateFile.replaceWith(text.toByteArray(), settled = false)
            }
        }
    }

    private fun load() {
        val arr = runCatching { JSONArray(stateFile.readText()) }.getOrNull() ?: return
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val item = DownloadItem(
                o.getLong("id"), o.getString("url"), o.getString("name"), o.optBoolean("stream"),
                o.optLong("created"), o.optString("ref").ifEmpty { null }, o.optString("ua").ifEmpty { null },
                o.optBoolean("lock"),
            )
            val status = runCatching { DownloadStatus.valueOf(o.getString("status")) }.getOrDefault(DownloadStatus.PAUSED)
            if (status == DownloadStatus.COMPLETED) continue // finished downloads aren't listed
            // A file a page built lived in that page, which is gone now.
            if (o.getString("url").startsWith("blob:")) continue
            if (o.has("post")) item.postBody = o.optString("post")
            item.fallbackUrl = o.optString("fallback").ifEmpty { null }
            item.singleRequest = o.optBoolean("single")
            item.totalBytes = o.optLong("total", -1)
            item.downloadedBytes = o.optLong("done")
            item.error = o.optString("err").ifEmpty { null }
            item.contentUri = o.optString("uri").ifEmpty { null }
            item.mime = o.optString("mime").ifEmpty { null }
            item.completedAt = o.optLong("completed")
            item.site = o.optString("site").ifEmpty { null }
            item.siteOptions = o.optJSONObject("opts")?.let { runCatching { SiteOptions.fromJson(it) }.getOrNull() }
            item.ownName = o.optBoolean("own")
            item.startAt = o.optLong("startAt")
            item.anyNetwork = o.optBoolean("anyNet")
            item.onlyWifi = o.optBoolean("onlyWifi")
            item.thumbUrl = o.optString("thumb").ifEmpty { null }
            if (item.totalBytes > 0) item.fraction = (item.downloadedBytes.toDouble() / item.totalBytes).toFloat()
            item.status = when (status) {
                DownloadStatus.RUNNING, DownloadStatus.QUEUED, DownloadStatus.SAVING -> {
                    interrupted.add(item.id); DownloadStatus.PAUSED
                }
                else -> status
            }
            o.optJSONArray("segs")?.let { segs ->
                val job = DownloadJob(item.id, o.optString("jobUrl", item.url), emptyMap(),
                    File(partDir, "${item.id}.part"), File(partDir, "${item.id}.d"), settings.connectionsPerDownload, item.isStream)
                job.totalBytes = o.optLong("jobTotal", -1)
                job.resumable = o.optBoolean("resumable")
                job.suggestedName = o.optString("suggested").ifEmpty { null }
                job.fallbackUrl = if (o.has("jobFallback")) o.optString("jobFallback").ifEmpty { null } else item.fallbackUrl
                job.mime = o.optString("jobMime").ifEmpty { null }
                for (k in 0 until segs.length()) {
                    val s = segs.getJSONArray(k)
                    job.segments.add(Segment(s.getLong(0), s.getLong(1), s.getLong(2)))
                }
                jobs[item.id] = job
                if (job.totalBytes > 0 && !item.isStream) {
                    val total = job.totalBytes.toFloat()
                    item.bars = job.segments.sortedBy { it.start }.map { s -> SegmentBar(s.start / total, (s.end + 1) / total, (s.start + s.done) / total) }
                }
            }
            items.add(item)
        }
    }

    companion object {
        /** Status codes HTTP defines. Others are a site's (or its firewall's) own, usually "not a browser". */
        val STANDARD_CODES = (400..418) + (421..426) + 428 + 429 + 431 + 451 + (500..508) + 510 + 511

        /**
         * Errors the page itself can get past: the site turned the app's request away (403, 406, 412,
         * 418, a code of its own such as 517, a broken secure connection), not "the file is gone".
         */
        fun pageCanHelp(e: Throwable): Boolean = when (e) {
            is HttpStatusException -> e.code == 403 || e.code == 406 || e.code == 412 || e.code == 418 || e.code !in STANDARD_CODES
            is javax.net.ssl.SSLException -> true
            else -> false
        }

        /** A download of one of these is a web page on purpose. */
        val PAGE_EXTENSIONS = setOf("htm", "html", "xhtml", "shtml", "mht", "mhtml")
        const val DEFAULT_UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}
