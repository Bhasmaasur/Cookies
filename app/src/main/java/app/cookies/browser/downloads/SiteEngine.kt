package app.cookies.browser.downloads

import android.content.Context
import android.webkit.CookieManager
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import app.cookies.browser.updates.EngineHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read

/** One video in a playlist. */
data class SiteEntry(val url: String, val title: String, val thumbnail: String? = null)

/** A quality the person can pick, with the size it will roughly take (or -1 when unknown). */
data class SiteOption(val spec: String, val label: String, val detail: String?, val bytes: Long)

/** What yt-dlp found behind a page link. */
data class SiteInfo(
    val url: String,
    val title: String,
    val site: String?,
    val uploader: String?,
    val thumbnail: String?,
    val durationSec: Long,
    val video: List<SiteOption>,
    val audio: List<SiteOption>,
    val entries: List<SiteEntry>,
    /** X supplies many animated GIFs as silent MP4s, sometimes without a height or duration. */
    val animationUrls: List<String> = emptyList(),
    /** The best quality there is ("1080p" is 1080); 0 when the site doesn't say. */
    val lines: Int = 0,
    /** Roughly what each quality takes, by lines; 0 is the best one. */
    val sizes: Map<Int, Long> = emptyMap(),
) {
    val isPlaylist get() = entries.isNotEmpty()
}

/** A finished download: the file, and subtitles that were asked for as files of their own. */
class SiteResult(val file: File, val subtitles: List<File> = emptyList(), /** Something that was left out, to say so. */ val note: String? = null)

/** One line of yt-dlp's progress output, read into numbers. */
data class SiteProgress(val percent: Float, val totalBytes: Long, val speed: Long)

/** The link could not be read as a media page. */
class SiteException(
    message: String, val unsupported: Boolean = false,
    /** The engine didn't understand the site, which a newer one may. Not for private videos, lost connections and the like. */
    val engineMayHelp: Boolean = false,
) : Exception(message)

/**
 * Page-link downloads, the way VRKA does them: yt-dlp reads the page (YouTube, Instagram,
 * X, Reddit, Vimeo and over a thousand other sites), and FFmpeg joins the video and audio
 * or turns them into an audio file. Both run on the phone: Python comes from the youtubedl-android
 * packaging, FFmpeg from tools/build-ffmpeg.sh. Nothing goes to any server but the site itself.
 */
class SiteEngine(
    private val context: Context, private val cookies: CookieStore = WebCookies { CookieManager.getInstance() }, private val torProxy: () -> String?,
) : EngineHost {
    private val home = File(context.noBackupFilesDir, YoutubeDL.baseName)
    /** Which yt-dlp runs: the app's own, or a newer one that was downloaded. */
    val engines by lazy {
        EngineStore(home, BUNDLED_VERSION, { File(native, "libpython.zip.so").length().toString() }) { context.resources.openRawResource(app.cookies.browser.R.raw.ytdlp) }
    }
    private val native get() = context.applicationInfo.nativeLibraryDir
    /** Outlives the screens: a link goes on being read when its sheet closes. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val script = File(home, "cookies-start.py")
    /** YouTube's prepared script, by engine version. Nothing about you or what you watch. */
    private val kept = File(context.cacheDir, "engine")
    private val runner by lazy { EngineRunner("$native/libpython.so", script, pythonEnv(), ScriptSolver(context)::solve) }
    private val reads = SiteReads(scope) { url -> read(url, null) }
    private val compiling = AtomicBoolean()
    /** Held for reading by everything that runs the engine: Python opens its file again and again, so it may not change meanwhile. */
    private val inUse = ReentrantReadWriteLock()
    private val initLock = Mutex()
    @Volatile private var ready = false
    val isReady: Boolean get() = ready
    private val workDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "site")
    private val privateWork = File(workDir, "private")
    /**
     * What a page answered, for the download that follows. It has the sign-in the page was read with in it, so it's only ever in
     * Cookies' own private storage, outside backups (on Android 10, apps that may read your files could read [workDir] too).
     */
    private val answers = File(context.noBackupFilesDir, "site-answers")
    private val tidied by lazy {
        for (left in listOf(
            context.cacheDir.listFiles { f -> f.name.startsWith("site-cookies-") }, answers.listFiles(),
            // Where earlier versions put it.
            workDir.listFiles()?.map { File(it, "known.json") }?.filter { it.exists() }?.toTypedArray(),
        )) left?.forEach { it.delete() }
        // A private tab's video that wasn't finished.
        privateWork.deleteRecursively()
    }

    /** Deletes what a run that was cut short left of a sign-in. Once per start of the app, before the engine first runs. */
    fun tidyUp() { runCatching { tidied } }

    /** Unpacks Python and yt-dlp the first time; a few seconds once, instant after. */
    suspend fun ensureReady() {
        if (ready) return
        initLock.withLock {
            if (ready) return
            withContext(Dispatchers.IO) {
                tidyUp()
                try {
                    engines.prepare()
                    YoutubeDL.getInstance().init(context)
                    // The one that earlier versions unpacked there.
                    File(home, "packages/ffmpeg").deleteRecursively()
                    val start = context.resources.openRawResource(app.cookies.browser.R.raw.engine_start).use { it.readBytes() }
                    if (!script.isFile || !script.readBytes().contentEquals(start)) script.writeBytes(start)
                } catch (e: Throwable) {
                    android.util.Log.e("CookiesSite", "Engine start failed", e)
                    throw SiteException("The download engine couldn't start: ${describe(e)}")
                }
            }
            ready = true
        }
    }

    /**
     * Has the engine loaded and waiting, for a link that's about to come. Nothing is fetched yet. It costs some
     * memory, so not on phones with little of it, and it's let go again after a while ([rest]).
     */
    suspend fun warm() {
        ensureReady()
        if (context.getSystemService(android.app.ActivityManager::class.java)?.isLowRamDevice != false) return
        withContext(Dispatchers.IO) { if (inUse.readLock().tryLock()) try { runner.warm(engines.quickest) } finally { inUse.readLock().unlock() } }
    }

    /** No link is expected any more. A download that was just asked for still gets the waiting engine. */
    fun rest() { resting?.cancel(); resting = scope.launch { delay(20_000); runner.cool() } }
    @Volatile private var resting: kotlinx.coroutines.Job? = null

    /** What a link led to: for the screen, and as the engine wrote it. */
    private class Read(val info: SiteInfo, val json: String)

    /** The same address can answer differently through Tor, and to a private tab. */
    private fun keyOf(url: String, session: PrivateSession?) = "${torProxy()}\n${session?.let(System::identityHashCode) ?: ""}\n$url"

    /**
     * Reads the page behind [url]: title, picture, and the qualities on offer. Right away if that was done a moment ago.
     * [session]: for a private tab, as its visitor and not as you.
     */
    suspend fun probe(url: String, session: PrivateSession? = null): SiteInfo {
        if (PlayLimits.blocks(url)) throw SiteException(PlayLimits.YOUTUBE_MESSAGE, unsupported = true)
        resting?.cancel()
        val info = withContext(Dispatchers.IO) { (if (session == null) reads.get(keyOf(url, null), url) else reads.get(keyOf(url, session), url) { read(it, session) }).info }
        // A link that only leads to YouTube (a short link, a page with a YouTube player in it).
        if (PlayLimits.blocksReader(info.site)) throw SiteException(PlayLimits.YOUTUBE_MESSAGE, unsupported = true)
        return info
    }

    private suspend fun read(url: String, session: PrivateSession?): Read {
        ensureReady()
        return withContext(Dispatchers.IO) {
            var cookies: File? = null
            val req = YoutubeDLRequest(url).apply {
                cookies = common(this, url, session)
                addOption("--dump-single-json")
                addOption("--flat-playlist")
                addOption("--playlist-end", MAX_PLAYLIST)
                addOption("--socket-timeout", 20)
            }
            val pid = "probe-${System.nanoTime()}"
            // Asked about another link meanwhile: the engine stops, instead of finishing for nobody.
            val stopper = CoroutineScope(currentCoroutineContext()).launch {
                try { awaitCancellation() } finally { runner.stop(pid) }
            }
            val out = try {
                run(req, pid)
            } catch (e: EngineStopped) {
                throw SiteException("Stopped")
            } catch (e: YoutubeDLException) {
                throw friendlyError(e.message)
            } finally {
                stopper.cancel()
                cookies?.delete()
                tidy()
            }
            val json = out.lineSequence().map { it.trim() }.lastOrNull { it.startsWith("{") }
                ?: throw SiteException("Nothing to download was found on that page", unsupported = true)
            Read(parseInfo(JSONObject(json), url), json)
        }
    }

    /** After the engine ran: makes its compiled copy if there's none yet, and keeps only YouTube's newest scripts. */
    private fun tidy() {
        scope.launch {
            runCatching {
                kept.listFiles()?.filter { it.name != engines.engine.version }?.forEach { it.deleteRecursively() }
                val scripts = File(kept, "${engines.engine.version}/challenge-solver").listFiles().orEmpty()
                scripts.sortedByDescending { it.lastModified() }.drop(3).forEach { it.delete() }
            }
            if (engines.isCompiled || !compiling.compareAndSet(false, true)) return@launch
            // Tried once per start of the app: a phone where it doesn't work goes on without.
            inUse.read {
                val copy = engines.roomForCompiled()
                try { if (runner.compile(engines.file, copy)) engines.useCompiled(copy) else copy.delete() }
                catch (e: Exception) { copy.delete(); android.util.Log.w("CookiesSite", "No compiled copy", e) }
            }
        }
    }

    /**
     * Downloads [url] in the quality [spec] into a folder of its own, and returns the finished file.
     * Blocks until done; [pause] stops it, and the next call carries on from the partial file.
     * [ownName]: the file is called by its caller (a stream found on a page has no title of its own).
     */
    suspend fun download(
        id: Long, url: String, spec: String, connections: Int, options: SiteOptions = SiteOptions(), ownName: Boolean = false,
        /** The most KB in a second; 0 for as fast as it goes. */
        speedLimit: Int = 0,
        /** The private tabs it's for. */
        session: PrivateSession? = null,
        onLine: (String) -> Unit,
    ): SiteResult {
        if (PlayLimits.blocks(url)) throw SiteException(PlayLimits.YOUTUBE_MESSAGE, unsupported = true)
        ensureReady()
        // Cutting is done by FFmpeg as it downloads, and FFmpeg can't go through Tor: it would connect directly.
        if (options.trims && torProxy() != null) throw SiteException("Trimming needs a direct connection. Turn Tor off, or download the whole video.")
        return withContext(Dispatchers.IO) {
            var note: String? = null
            // The sheet read this link a moment ago, or is about to have: no need to ask the site all over again.
            val known = if (ownName || spec == GIF || options.asksDifferently) null else try {
                reads.known(keyOf(url, session))?.takeIf { !it.info.isPlaylist }?.json
            } catch (e: SiteException) { null }
            currentCoroutineContext().ensureActive()
            suspend fun fetch(options: SiteOptions) {
                if (known != null) try {
                    return fetch(id, url, spec, connections, options, ownName, speedLimit, session, onLine, known)
                } catch (e: YoutubeDLException) {
                    currentCoroutineContext().ensureActive()
                    if (e.message.orEmpty().contains("subtitle", true)) throw e
                    android.util.Log.w("CookiesSite", "What the sheet read doesn't work any more, reading it again", e)
                }
                fetch(id, url, spec, connections, options, ownName, speedLimit, session, onLine)
            }
            try {
                fetch(options)
            } catch (e: YoutubeDLException) {
                // A site that won't give its subtitles right now shouldn't cost you the video.
                if (!options.subtitles || !e.message.orEmpty().contains("subtitle", true)) throw friendlyError(e.message)
                currentCoroutineContext().ensureActive()
                note = "Subtitles weren't available"
                try {
                    fetch(options.copy(subtitles = false))
                } catch (again: YoutubeDLException) { throw friendlyError(again.message) }
            }
            val dir = dirFor(id, session != null)
            if (spec == GIF) {
                val gif = dir.listFiles()?.firstOrNull { it.isFile && it.extension.equals("gif", true) }
                if (gif == null || !validGif(gif)) throw SiteException("Couldn’t create the GIF. Try the original video.")
                SiteResult(gif)
            } else {
                val file = finishedFile(dir) ?: throw SiteException("yt-dlp finished but no file was made")
                // Embedded ones are inside the video; the rest are saved beside it.
                val texts = if (options.subtitles && (!options.embedSubtitles || spec.startsWith("a:")))
                    dir.listFiles()?.filter { f -> f.isFile && f.extension.lowercase() in SUBTITLES }?.sortedBy { it.name }.orEmpty() else emptyList()
                if (options.subtitles && note == null && !options.embedSubtitles && texts.isEmpty()) note = "This video has no subtitles in those languages"
                SiteResult(file, texts, note)
            }
        }
    }

    /** One run of the engine. Throws its own exception, so the caller can see what went wrong. */
    private fun fetch(id: Long, url: String, spec: String, connections: Int, options: SiteOptions, ownName: Boolean, speedLimit: Int, session: PrivateSession?, onLine: (String) -> Unit, known: String? = null) {
        val dir = dirFor(id, session != null).apply { mkdirs() }
        var cookies: File? = null
        val answer = known?.let { answers.mkdirs(); File(answers, "$id.json").apply { writeText(it) } }
        val req = YoutubeDLRequest(url).apply {
            cookies = common(this, url, session)
            if (answer != null) addOption("--load-info-json", answer.absolutePath)
            addOption("--newline")
            addOption("--progress")
            addOption("--no-mtime")
            addOption("--continue")
            addOption("--no-playlist")
            // One download is one video, even when its address turns out to be a list.
            addOption("--playlist-items", "1")
            addOption("--windows-filenames")
            // Many short pieces at once is where HLS and DASH speed comes from.
            // (The limit counts for each piece that's fetched at the same time, so there's one.)
            addOption("--concurrent-fragments", if (speedLimit > 0) 1 else connections.coerceIn(1, 16))
            if (speedLimit > 0) addOption("--limit-rate", "${speedLimit}K")
            // Sites like YouTube slow down long single requests; asking in 10 MB slices avoids that.
            addOption("--http-chunk-size", "10M")
            addOption("--retries", 10)
            addOption("--fragment-retries", 10)
            addOption("-o", File(dir, if (ownName) "video.%(ext)s" else "%(title).150B.%(ext)s").absolutePath)
            formatArgs(spec, options).forEach { (k, v) -> if (v == null) addOption(k) else addOption(k, v) }
            if (spec != GIF) options.copy(metadata = options.metadata && !ownName, cover = options.cover && spec != "a:wav")
                .args(audio = spec.startsWith("a:")).forEach { (k, v) -> if (v == null) addOption(k) else addOption(k, v) }
        }
        try {
            run(req, id.toString(), onLine)
        } catch (e: EngineStopped) {
            throw kotlinx.coroutines.CancellationException("Paused")
        } finally {
            cookies?.delete()
            answer?.delete()
            tidy()
        }
    }

    /**
     * Runs the engine. When a downloaded one can't even start, the app's own takes its place and has a go:
     * a bad download must never leave Cookies without an engine.
     */
    private fun run(req: YoutubeDLRequest, pid: String, onLine: ((String) -> Unit)? = null): String {
        val args = listOf(
            "--cache-dir", File(kept, engines.engine.version).absolutePath,
            "--js-runtimes", "quickjs:$native/libqjs.so", "--ffmpeg-location", "$native/libffmpeg.so",
        ) + req.buildCommand()
        fun once(): String = inUse.read {
            val answer = runner.run(engines.quickest, args, pid, onLine)
            if (answer.code > 0) throw YoutubeDLException(answer.err)
            answer.out
        }
        val used = engines.engine
        return try {
            once()
        } catch (e: YoutubeDLException) {
            if (!cannotStart(e.message)) throw e
            if (engines.dropCompiled()) try {
                android.util.Log.e("CookiesSite", "The compiled copy doesn't start", e)
                return once()
            } catch (again: YoutubeDLException) { if (!cannotStart(again.message)) throw again }
            if (!used.downloaded) throw e
            android.util.Log.e("CookiesSite", "Engine ${used.version} doesn't start, back to the app's own", e)
            alone(20) { if (engines.engine == used) engines.useBuiltIn() } || throw e
            once()
        }
    }

    private fun pythonEnv(): Map<String, String> {
        val python = File(home, "packages/python/usr")
        return mapOf(
            "LD_LIBRARY_PATH" to "$python/lib:$native", "SSL_CERT_FILE" to "$python/etc/tls/cert.pem",
            "PATH" to "${System.getenv("PATH")}:$native", "PYTHONHOME" to "$python", "HOME" to "$python",
            "TMPDIR" to context.cacheDir.absolutePath, "PYTHONDONTWRITEBYTECODE" to "1", "PYTHONUTF8" to "1",
        )
    }

    /** Does [change] while nothing runs the engine; false when it was in use for all of [seconds]. */
    private fun alone(seconds: Long, change: () -> Unit): Boolean {
        val lock = inUse.writeLock()
        if (!lock.tryLock(seconds, TimeUnit.SECONDS)) return false
        try { runner.cool(); change(); compiling.set(false) } finally { lock.unlock() }
        return true
    }

    // --------------------------------------------------------------- a newer engine (see EngineUpdater)

    override val current: Engine get() = engines.engine

    override suspend fun candidate(): File {
        ensureReady()
        return withContext(Dispatchers.IO) { engines.emptyCandidate() }
    }

    /** Has the phone's own Python load the download, YouTube's part included, and tell its version. */
    override suspend fun tryCandidate(version: String) {
        ensureReady()
        withContext(Dispatchers.IO) {
            val said = File.createTempFile("engine-", ".txt", context.cacheDir)
            try {
                val process = ProcessBuilder("$native/libpython.so", "-c", FIRST_START, engines.candidate.absolutePath)
                    .redirectErrorStream(true).redirectOutput(said).apply {
                        environment().putAll(pythonEnv())
                    }.start()
                try {
                    check(process.waitFor(90, TimeUnit.SECONDS)) { "No answer" }
                } finally { process.destroyForcibly() }
                val answer = said.readText().trim()
                check(process.exitValue() == 0 && answer.lineSequence().last() == version) { answer.takeLast(400) }
            } catch (e: Exception) {
                android.util.Log.e("CookiesSite", "Engine $version didn't pass its first start", e)
                throw e
            } finally { said.delete() }
        }
    }

    override suspend fun switch(version: String, early: Boolean) = withContext(Dispatchers.IO) {
        while (!alone(1) { engines.useCandidate(version, early) }) delay(500)
        tidy()
    }

    override suspend fun discard() { withContext(Dispatchers.IO) { runCatching { engines.candidate.delete() } } }

    /** Back to the engine that came with the app. False when downloads kept the other one busy. */
    suspend fun useBuiltIn(): Boolean {
        ensureReady()
        return withContext(Dispatchers.IO) { alone(2) { engines.useBuiltIn() } }
    }

    /** Stops a running download; its partial file stays for resuming. */
    fun pause(id: Long) {
        runner.stop(id.toString())
    }

    fun dirFor(id: Long, private: Boolean = false) = File(if (private) privateWork else workDir, id.toString())

    fun version(): String = engines.engine.label

    // --------------------------------------------------------------- helpers

    /** Returns the copy of your cookies made for this run, to delete after it. */
    private fun common(req: YoutubeDLRequest, url: String, session: PrivateSession?): File? {
        req.addOption("--ignore-config")
        req.addOption("--no-warnings")
        if (app.cookies.browser.BuildConfig.PLAY_BUILD) req.addOption("--match-filters", PlayLimits.YOUTUBE_FILTER)
        if (isWatchWithList(url)) req.addOption("--no-playlist")
        val proxy = torProxy()
        if (proxy != null) {
            req.addOption("--proxy", proxy)
            // FFmpeg can't use the SOCKS proxy, so it never fetches anything while Tor is on.
            req.addOption("--downloader", "native")
        } else {
            return cookieFile(url, session ?: cookies)?.also { req.addOption("--cookies", it.absolutePath) }
        }
        return null
    }

    /** The browser's cookies for the link's site, so pages you're signed in to work the same here. */
    private fun cookieFile(url: String, cookies: CookieStore): File? = runCatching {
        // Never a bank's (this is for video pages).
        if (app.cookies.browser.CookiesApp.instance.shields.protectedSites.isProtected(app.cookies.browser.browser.UrlUtils.host(url))) return null
        val host = URI(url).host ?: return null
        val until = System.currentTimeMillis() / 1000 + 86_400
        val text = cookies.whole(url)?.let { netscapeCookies(it, host, until) }
            ?: netscapeCookies(host, cookies.get(url)?.takeIf { it.isNotBlank() } ?: return null, until, secure = url.startsWith("https://"))
        if (text.count { it == '\n' } < 2) return null
        File(context.cacheDir, "site-cookies-${System.nanoTime()}.txt").apply { writeText(text) }
    }.getOrNull()

    private fun finishedFile(dir: File): File? = dir.listFiles()
        ?.filter { f -> f.isFile && LEFTOVER.none { f.name.endsWith(it) } && !f.name.contains(".part-Frag") }
        ?.maxByOrNull { it.length() }

    companion object {
        const val BUNDLED_VERSION = "2026.12.12"
        const val MAX_PLAYLIST = 200
        /** Loads a downloaded engine as Python would, apart from its settings and without the network. */
        const val FIRST_START = "import sys; sys.path.insert(0, sys.argv[1]); import yt_dlp, yt_dlp.version, " +
            "yt_dlp_ejs.yt.solver; from yt_dlp.extractor.youtube import YoutubeIE; print(yt_dlp.version.__version__)"

        /** Python couldn't load the engine at all. What the engine says of a site starts with "ERROR:". */
        fun cannotStart(output: String?): Boolean {
            val said = output.orEmpty()
            return "ERROR:" !in said && ("Traceback (most recent call last)" in said || "can't find '__main__' module" in said ||
                "can't open file" in said || "zipimport" in said || "SyntaxError: " in said)
        }
        const val GIF = "gif:loop"
        /** The qualities "Download from a link" offers before it knows the video. */
        val QUALITIES = listOf(2160, 1440, 1080, 720, 480, 360)
        private val POST = Regex("/(?:[A-Za-z0-9_]+|i/web)/status/[0-9]+(?:/video/[0-9]+)?/?")
        fun xPost(raw: String): Boolean {
            val url = raw.toHttpUrlOrNull() ?: return false
            val host = url.host.removePrefix("www.").removePrefix("mobile.")
            return (host == "x.com" || host == "twitter.com") && POST.matches(url.encodedPath)
        }

        fun xAnimation(raw: String): Boolean {
            val url = raw.toHttpUrlOrNull() ?: return false
            return url.isHttps && url.host == "video.twimg.com" && url.port == 443 &&
                url.username.isEmpty() && url.password.isEmpty() &&
                url.encodedPath.startsWith("/tweet_video/") && url.encodedPath.endsWith(".mp4", true)
        }

        private fun animations(o: JSONObject): List<String> = buildList {
            fun collect(item: JSONObject) {
                item.optString("url").takeIf(::xAnimation)?.let { add(it) }
                val formats = item.optJSONArray("formats") ?: return
                for (i in 0 until formats.length()) {
                    formats.optJSONObject(i)?.optString("url")?.takeIf(::xAnimation)?.let { add(it) }
                }
            }
            collect(o)
            val entries = o.optJSONArray("entries") ?: return@buildList
            for (i in 0 until entries.length()) entries.optJSONObject(i)?.let(::collect)
        }.distinct().take(4)

        internal fun validGif(file: File): Boolean = java.io.RandomAccessFile(file, "r").use { f ->
            if (f.length() < 14L) return@use false
            val head = ByteArray(6)
            f.readFully(head)
            f.seek(f.length() - 1)
            LinkFormats.signature(head) == "image/gif" && f.read() == 0x3b
        }

        // One palette per frame bounds memory. Conversion is local and never fetches media via FFmpeg.
        private const val GIF_ARGS = "VideoConvertor+ffmpeg_o:-filter_threads 1 -an -t 30 -vf " +
            "fps=12,scale=480:480:force_original_aspect_ratio=decrease:flags=lanczos,split[a][b];" +
            "[a]palettegen=stats_mode=single[p];[b][p]paletteuse=new=1:dither=bayer -loop 0"
        private val SUBTITLES = setOf("srt", "vtt", "ass", "lrc", "ttml", "srv1", "srv2", "srv3", "json3")
        private val LEFTOVER = listOf(".part", ".ytdl", ".json", ".temp", ".tmp", ".jpg", ".webp", ".png") + SUBTITLES.map { ".$it" }
        private val STANDARD = listOf(4320, 2160, 1440, 1080, 720, 480, 360, 240, 144)

        /** The whole cause chain in one line, e.g. "ExceptionInInitializerError ← InstantiationException: …". */
        fun describe(e: Throwable): String = generateSequence(e) { it.cause?.takeIf { c -> c !== it } }
            .take(4)
            .joinToString(" ← ") { t -> t.javaClass.simpleName + (t.message?.takeIf { it.isNotBlank() }?.let { ": " + it.take(160) } ?: "") }

        /** yt-dlp options for a quality picked in the sheet: "v:best", "v:720", "a:mp3", "a:m4a", "a:opus", "a:wav". */
        fun formatArgs(spec: String, options: SiteOptions = SiteOptions()): List<Pair<String, String?>> {
            if (spec == GIF) return listOf("-f" to "b[ext=mp4]/bv*[ext=mp4]/b/bv*",
                "--recode-video" to "gif", "--postprocessor-args" to GIF_ARGS, "--max-filesize" to "80M")
            val (kind, value) = spec.split(':', limit = 2).let { it[0] to it.getOrElse(1) { "best" } }
            return if (kind == "a") {
                val fmt = when (value) { "m4a" -> "ba[ext=m4a]/ba/b"; "opus" -> "ba[acodec^=opus]/ba/b"; else -> "ba/b" }
                val quality = if (value == "mp3" && options.bitrate in SiteOptions.BITRATES) "${options.bitrate}K" else "0"
                listOf("-f" to fmt, "-x" to null, "--audio-format" to value.ifBlank { "mp3" }, "--audio-quality" to quality)
            } else {
                val lines = value.toIntOrNull()
                val fmt = if (options.prefer60) "bv*[fps>=50]+ba/b[fps>=50]/bv*+ba/b" else "bv*+ba/b"
                // "res:1080" is the best up to 1080p by the short side, so an upright 1080×1920 video counts
                // as 1080p. A limit on the height gave those less than half the size that was picked.
                listOf("-f" to fmt, "-S" to (if (lines == null) "res" else "res:$lines") + ",fps,vcodec:h264,acodec:aac", "--merge-output-format" to "mp4")
            }
        }

        fun labelFor(spec: String): String {
            if (spec == GIF) return "Animated GIF"
            val (kind, value) = spec.split(':', limit = 2).let { it[0] to it.getOrElse(1) { "best" } }
            return if (kind == "a") value.uppercase() + " audio" else if (value == "best") "Best quality" else "${value}p"
        }

        fun mimeFor(name: String): String? = when (name.substringAfterLast('.', "").lowercase()) {
            "gif" -> "image/gif"
            "mp4", "m4v" -> "video/mp4"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "opus", "ogg" -> "audio/ogg"
            "wav" -> "audio/wav"
            else -> null
        }

        /** YouTube watch links that also name a playlist: take the one video, like the page shows. */
        fun isWatchWithList(url: String): Boolean =
            Regex("""(youtube\.com/(watch\?|shorts/)|youtu\.be/[\w-]+)""").containsMatchIn(url)

        /**
         * Each cookie for the servers and the part of the site it's meant for, as in the browser: one that a sign-in page keeps to
         * itself doesn't go to the rest of the site. [whole] is what [CookieStore.whole] says.
         */
        fun netscapeCookies(whole: List<String>, host: String, expiry: Long): String = buildString {
            append("# Netscape HTTP Cookie File\n")
            for (c in whole) {
                val parts = c.split(';').map { it.trim() }
                fun of(name: String) = parts.drop(1).firstOrNull { it.substringBefore('=').trim().equals(name, true) }?.substringAfter('=', "")?.trim()
                if ('=' !in parts[0]) continue
                val name = parts[0].substringBefore('=').trim()
                val value = parts[0].substringAfter('=').trim()
                if (name.isEmpty() || (name + value).any { it < ' ' || it == '\u007f' }) continue
                // With a dot in front it's for the servers under that name too, without one for that server alone.
                val domain = of("domain")?.lowercase()?.takeIf { it.isNotEmpty() && it.none { ch -> ch <= ' ' } } ?: host
                val path = of("path")?.takeIf { it.startsWith("/") && it.none { ch -> ch < ' ' } } ?: "/"
                append(listOf(domain, if (domain.startsWith(".")) "TRUE" else "FALSE", path, if (of("secure") != null) "TRUE" else "FALSE", expiry, name, value).joinToString("\t")).append('\n')
            }
        }

        /** For a WebView that only tells names and values. [secure]: they came over an encrypted connection, and may only go over one. */
        fun netscapeCookies(host: String, raw: String, expiry: Long, secure: Boolean = true): String = buildString {
            append("# Netscape HTTP Cookie File\n")
            val domain = "." + host.removePrefix("www.").removePrefix("m.")
            raw.split(';').map { it.trim() }.filter { it.contains('=') }.forEach { pair ->
                val name = pair.substringBefore('=').trim()
                val value = pair.substringAfter('=').trim()
                if (name.isNotEmpty() && name.none { it == '\t' || it == '\n' } && value.none { it == '\t' || it == '\n' }) {
                    append(domain).append("\tTRUE\t/\t").append(if (secure) "TRUE" else "FALSE").append('\t').append(expiry).append('\t').append(name).append('\t').append(value).append('\n')
                }
            }
        }

        private val NOT_A_BOT = Regex("confirm you.re not a bot", RegexOption.IGNORE_CASE)
        private val PROGRESS = Regex("""\[download]\s+([\d.]+)%\s+of\s+~?\s*([\d.]+)\s*([KMGT]?i?B)(?:\s+at\s+([\d.]+)\s*([KMGT]?i?B)/s)?""")

        /** Reads "[download]  42.0% of ~ 12.34MiB at 3.21MiB/s ETA 00:05" into numbers. */
        fun parseProgress(line: String): SiteProgress? {
            val m = PROGRESS.find(line) ?: return null
            val pct = m.groupValues[1].toFloatOrNull() ?: return null
            val total = toBytes(m.groupValues[2], m.groupValues[3])
            val speed = if (m.groupValues[4].isNotEmpty()) toBytes(m.groupValues[4], m.groupValues[5]) else 0L
            return SiteProgress(pct / 100f, total, speed)
        }

        /** True for the steps after downloading, when FFmpeg joins or converts the file. */
        fun isPostProcessing(line: String): Boolean =
            line.startsWith("[Merger]") || line.startsWith("[ExtractAudio]") || line.startsWith("[VideoConvertor]") ||
                line.startsWith("[VideoRemuxer]") || line.startsWith("[Metadata]") || line.startsWith("[FixupM")

        fun isNewFile(line: String): Boolean = line.startsWith("[download] Destination:")

        /** The video's title, from the first file the engine makes: "[download] Destination: /…/Title.f137.mp4". */
        fun titleIn(line: String): String? = if (!isNewFile(line) || line.trim().substringAfterLast('.') in SUBTITLES) null
            else line.substringAfter("Destination:").trim().substringAfterLast('/').replace(Regex("(\\.f[\\w-]+)?\\.[A-Za-z0-9]{2,5}$"), "").trim().ifEmpty { null }

        private val CUT = Regex("""size=\s*(\d+)\s*(?:KiB|kB)\b""")

        /** While FFmpeg cuts a part out, it says how much it has saved instead of a percentage. */
        fun cutBytes(line: String): Long? = if (!line.startsWith("frame=") && !line.startsWith("size=")) null
            else CUT.find(line)?.groupValues?.get(1)?.toLongOrNull()?.times(1024)

        private fun toBytes(num: String, unit: String): Long {
            val n = num.toDoubleOrNull() ?: return -1
            val mul = when (unit.uppercase().firstOrNull()) {
                'K' -> 1024.0; 'M' -> 1024.0 * 1024; 'G' -> 1024.0 * 1024 * 1024; 'T' -> 1024.0 * 1024 * 1024 * 1024
                else -> 1.0
            }
            return (n * mul).toLong()
        }

        fun friendlyError(raw: String?): SiteException {
            val msg = raw.orEmpty()
            val error = msg.lineSequence().map { it.trim() }.lastOrNull { it.startsWith("ERROR:") }
                ?.removePrefix("ERROR:")?.trim()?.replace(Regex("""^\[[^\]]+]\s*[^:]*:\s*"""), "")
                ?: msg.lineSequence().lastOrNull { it.isNotBlank() }?.trim().orEmpty()
            return when {
                // YouTube doubts the connection, not the engine. An account used for this can get banned, so that isn't suggested.
                NOT_A_BOT.containsMatchIn(msg) ->
                    SiteException("The site thinks this connection is a bot. Wait a while, or try another network.")
                msg.contains("Unsupported URL", true) -> SiteException("This page has no video or audio Cookies can read", unsupported = true)
                msg.contains("Sign in to confirm", true) || msg.contains("login required", true) ||
                    (msg.contains("cookies", true) && msg.contains("authenticat", true)) ->
                    SiteException("The site wants you signed in. Sign in on the page in Cookies, then try again.")
                msg.contains("Private video", true) -> SiteException("This video is private")
                msg.contains("DRM", false) -> SiteException("This video is copy-protected (DRM), so it can't be saved")
                msg.contains("Unable to download webpage", true) || msg.contains("Failed to resolve", true) ||
                    msg.contains("Connection refused", true) || msg.contains("timed out", true) ->
                    SiteException("Couldn't reach the site. Check the connection" + " (or Tor) and try again.")
                error.isNotBlank() -> SiteException(error.take(240), engineMayHelp = true)
                else -> SiteException("The download engine couldn't read that link", engineMayHelp = true)
            }
        }

        fun parseInfo(o: JSONObject, url: String): SiteInfo {
            val title = o.optString("title").ifBlank { o.optString("id").ifBlank { "Video" } }
            val site = o.optString("extractor_key").ifBlank { o.optString("extractor") }.ifBlank { null }
                ?.takeUnless { it.equals("generic", true) }
            val loops = animations(o)
            val entriesJson = o.optJSONArray("entries")
            if (o.optString("_type") == "playlist" || entriesJson != null) {
                val entries = buildList {
                    val arr = entriesJson ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val e = arr.optJSONObject(i) ?: continue
                        val u = e.optString("webpage_url").ifBlank { e.optString("url") }
                        if (u.startsWith("http")) add(SiteEntry(u, e.optString("title").ifBlank { "Item ${i + 1}" }, thumbnailOf(e)))
                    }
                }
                if (entries.isEmpty()) throw SiteException("This playlist is empty, or its videos can't be listed")
                val thumb = thumbnailOf(o) ?: entriesJson?.optJSONObject(0)?.let { thumbnailOf(it) }
                val video = listOf("v:best", "v:1080", "v:720", "v:480", "v:360").map { SiteOption(it, labelFor(it), null, -1) }
                val audio = listOf("a:mp3", "a:m4a", "a:opus").map { SiteOption(it, labelFor(it), null, -1) }
                return SiteInfo(url, title, site, o.optString("uploader").ifBlank { null }, thumb, 0, video, audio, entries, loops)
            }
            val duration = o.optDouble("duration", 0.0).toLong()
            val formats = o.optJSONArray("formats") ?: JSONArray().put(o)
            // The short side, as everywhere else: an upright 1080×1920 video is 1080p.
            fun linesIn(f: JSONObject) = f.optInt("height", 0).let { h -> f.optInt("width", 0).let { w -> if (h > 0 && w > 0) minOf(h, w) else h } }
            data class F(val h: Int, val video: Boolean, val audio: Boolean, val bytes: Long, val tbr: Double, val ext: String, val acodec: String)
            val fs = buildList {
                for (i in 0 until formats.length()) {
                    val f = formats.optJSONObject(i) ?: continue
                    val proto = f.optString("protocol")
                    if (proto.startsWith("mhtml")) continue // storyboards
                    val v = f.optString("vcodec", "unknown")
                    val a = f.optString("acodec", "unknown")
                    val loop = xAnimation(f.optString("url")) || (loops.isNotEmpty() && formats.length() == 1)
                    val hasV = loop || (v != "none" && (f.optInt("height", 0) > 0 || v != "unknown" ||
                        (xPost(url) && f.optString("ext") == "mp4")))
                    val hasA = !loop && a != "none"
                    if (!hasV && !hasA) continue
                    val tbr = f.optDouble("tbr", 0.0).takeUnless { it.isNaN() } ?: 0.0
                    val size = f.optLong("filesize", 0).takeIf { it > 0 } ?: f.optLong("filesize_approx", 0).takeIf { it > 0 }
                        ?: if (tbr > 0 && duration > 0) (tbr * 125 * duration).toLong() else -1
                    add(F(linesIn(f), hasV, hasA, size, tbr, f.optString("ext"), a))
                }
            }
            val audioOnly = fs.filter { !it.video && it.audio }
            val bestAudio = audioOnly.maxByOrNull { it.tbr }
            val heights = fs.filter { it.video && it.h > 0 }.map { it.h }.distinct()
            val maxH = heights.maxOrNull() ?: 0
            val rungs = STANDARD.filter { s -> heights.any { it in (s * 0.85).toInt()..s } || s == maxH }.ifEmpty { heights.sortedDescending() }.ifEmpty { listOf(0) }
            fun sizeFor(h: Int?): Long {
                val pool = fs.filter { it.video && (h == null || it.h <= h) }
                val top = pool.maxOfOrNull { it.h } ?: return -1
                val best = pool.filter { it.h == top }.maxByOrNull { it.tbr } ?: return -1
                if (best.bytes <= 0) return -1
                return if (best.audio) best.bytes else best.bytes + (bestAudio?.bytes?.coerceAtLeast(0) ?: 0)
            }
            val video = buildList {
                add(SiteOption("v:best", "Best quality", if (maxH > 0) "${maxH}p" else null, sizeFor(null)))
                rungs.filter { it < maxH }.take(5).forEach { add(SiteOption("v:$it", "${it}p", null, sizeFor(it))) }
            }.takeIf { fs.any { it.video } }.orEmpty()
            val m4a = audioOnly.filter { it.ext == "m4a" }.maxByOrNull { it.tbr }
            val opus = audioOnly.filter { it.acodec.startsWith("opus") }.maxByOrNull { it.tbr }
            val mp3Size = if (duration > 0) duration * 245 * 125 else -1
            val audio = if (fs.any { it.audio }) listOf(
                SiteOption("a:mp3", "MP3", "best quality", mp3Size),
                SiteOption("a:m4a", "M4A", "original sound", m4a?.bytes ?: bestAudio?.bytes ?: -1),
                SiteOption("a:opus", "Opus", "smallest", opus?.bytes ?: -1),
            ) else emptyList()
            if (video.isEmpty() && audio.isEmpty()) throw SiteException("Nothing to download was found on that page", unsupported = true)
            return SiteInfo(url, title, site, o.optString("uploader").ifBlank { o.optString("channel") }.ifBlank { null },
                thumbnailOf(o), duration, video, audio, emptyList(), loops,
                lines = if (video.isEmpty()) 0 else maxH,
                sizes = if (video.isEmpty()) emptyMap() else buildMap {
                    sizeFor(null).takeIf { it > 0 }?.let { put(0, it) }
                    for (q in QUALITIES) if (q <= rungs.max()) sizeFor(q).takeIf { it > 0 }?.let { put(q, it) }
                })
        }

        private fun thumbnailOf(o: JSONObject): String? {
            o.optString("thumbnail").takeIf { it.startsWith("http") }?.let { return it }
            val arr = o.optJSONArray("thumbnails") ?: return null
            for (i in arr.length() - 1 downTo 0) {
                arr.optJSONObject(i)?.optString("url")?.takeIf { it.startsWith("http") }?.let { return it }
            }
            return null
        }
    }
}
