package app.cookies.browser.updates

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.cookies.browser.downloads.Engine
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/** A newer engine on yt-dlp's release page. */
data class EngineRelease(val project: String, val version: String) {
    val early get() = project == EnginePolicy.EARLY
    val label get() = Engine(version, true, early).label
}

sealed interface EngineState {
    data object Idle : EngineState
    data object Looking : EngineState
    /** Nothing newer. [early]: not among the early versions either. */
    data class Newest(val early: Boolean) : EngineState
    data class Available(val release: EngineRelease) : EngineState
    data class Downloading(val percent: Int) : EngineState
    /** Its signature is right: a first start, and then running downloads may finish before it takes over. */
    data object Testing : EngineState
    data class Updated(val engine: Engine) : EngineState
    data class Problem(val message: String) : EngineState

    val busy get() = this is Looking || this is Downloading || this is Testing
}

/** The engine as the updater sees it: SiteEngine, or a stand-in in tests. */
interface EngineHost {
    val current: Engine
    /** An empty place for the download. */
    suspend fun candidate(): File
    /** Starts the download once, apart from the engine in use. Throws when it doesn't work. */
    suspend fun tryCandidate(version: String)
    /** Waits until nothing uses the engine, then lets the download take over. */
    suspend fun switch(version: String, early: Boolean)
    suspend fun discard()
}

/**
 * Gets a newer yt-dlp from its makers' release page, without a new Cookies. Nothing is downloaded until it's asked
 * for, and nothing runs that isn't signed by them (see EnginePolicy).
 */
class EngineUpdater(
    private val scope: CoroutineScope,
    http: OkHttpClient,
    private val host: EngineHost,
    /** The real addresses; tests answer them from this phone. */
    private val rewrite: (String) -> String = { it },
) {
    var state by mutableStateOf<EngineState>(EngineState.Idle)
        private set
    private var task: Job? = null
    private val client by lazy {
        http.newBuilder().cookieJar(CookieJar.NO_COOKIES).followRedirects(false).followSslRedirects(false)
            .callTimeout(5, TimeUnit.MINUTES).build()
    }

    /** What went wrong, in words for the person. */
    private class Refused(message: String) : IOException(message)

    /**
     * Looks for a newer regular version, and with [early] also for an early one when there's none.
     * [quietly]: nobody asked, so a failure isn't mentioned.
     */
    fun look(early: Boolean = false, quietly: Boolean = false, done: (Boolean) -> Unit = {}) {
        if (app.cookies.browser.BuildConfig.PLAY_BUILD) return
        if (state.busy) return
        val before = state
        state = EngineState.Looking
        task = scope.launch(Dispatchers.Main) {
            try {
                val current = host.current.version
                val found = withContext(Dispatchers.IO) {
                    newest(EnginePolicy.REGULAR, current) ?: if (early) newest(EnginePolicy.EARLY, current) else null
                }
                state = if (found != null) EngineState.Available(found) else EngineState.Newest(early)
                done(true)
            } catch (e: CancellationException) {
                state = before
                throw e
            } catch (e: Exception) {
                state = if (quietly) before else EngineState.Problem((e as? Refused)?.message ?: "Couldn’t look for a newer engine. Check your connection and try again.")
                done(false)
            }
        }
    }

    /** Only the address that the release page redirects to is read. No page, cookies or account. */
    private suspend fun newest(project: String, current: String): EngineRelease? {
        val call = client.newCall(request(EnginePolicy.latestPage(project)).head().build())
        call.timeout().timeout(15, TimeUnit.SECONDS)
        currentCoroutineContext().ensureActive()
        val version = call.execute().use { r ->
            busyThere(r)
            if (!r.isRedirect) throw IOException("No release")
            EnginePolicy.versionIn(project, r.header("Location")) ?: throw IOException("Not a release")
        }
        return if (EnginePolicy.isNewer(version, current)) EngineRelease(project, version) else null
    }

    private fun busyThere(r: Response) {
        if (r.code == 429 || r.code == 403) throw Refused("GitHub is busy. Please try again later.")
    }

    private fun request(url: String) = Request.Builder().url(rewrite(url)).header("User-Agent", "Cookies-Android")
        // As it is: compressed on the way, its size wouldn't be known.
        .header("Accept-Encoding", "identity").header("Cache-Control", "no-cache")

    /** Downloads what [look] found, checks it, tries it and switches over. [done] runs only once it's in use. */
    fun update(done: () -> Unit = {}) {
        if (app.cookies.browser.BuildConfig.PLAY_BUILD) return
        val release = (state as? EngineState.Available)?.release ?: return
        state = EngineState.Downloading(0)
        task = scope.launch(Dispatchers.Main) {
            try {
                withContext(Dispatchers.IO) { fetch(release) }
                state = EngineState.Testing
                try {
                    host.tryCandidate(release.version)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    throw Refused("The new engine doesn’t start on this phone. Cookies keeps the one it has.")
                }
                host.switch(release.version, release.early)
                state = EngineState.Updated(host.current)
                done()
            } catch (e: CancellationException) {
                state = EngineState.Available(release)
                throw e
            } catch (e: Exception) {
                state = EngineState.Problem((e as? Refused)?.message ?: "The download didn’t work. Nothing has changed. Check your connection and free space, then try again.")
            } finally {
                withContext(kotlinx.coroutines.NonCancellable) { host.discard() }
            }
        }
    }

    private suspend fun fetch(release: EngineRelease) {
        fun address(file: String) = EnginePolicy.address(release.project, release.version, file)
        val sums = download(address(EnginePolicy.SUMS)) { EnginePolicy.readAll(it.body!!.byteStream(), EnginePolicy.MAX_SUMS) }
        val signature = download(address(EnginePolicy.SUMS_SIGNATURE)) { EnginePolicy.readAll(it.body!!.byteStream(), EnginePolicy.MAX_SIGNATURE) }
        val wrong = "This engine isn’t signed by its makers, so Cookies didn’t use it. Nothing has changed."
        if (!EnginePolicy.signedByMaker(sums, signature)) throw Refused(wrong)
        val digest = EnginePolicy.digestIn(sums) ?: throw Refused(wrong)
        val file = host.candidate()
        val context = currentCoroutineContext()
        download(address(EnginePolicy.FILE)) { r ->
            val body = r.body!!
            val size = body.contentLength()
            if (size !in 1..EnginePolicy.MAX_BYTES) throw IOException("Unexpected size")
            file.outputStream().use { out ->
                UpdatePolicy.copyVerified(body.byteStream(), out, size, digest) { n ->
                    context.ensureActive()
                    scope.launch(Dispatchers.Main) { if (state is EngineState.Downloading) state = EngineState.Downloading(n) }
                }
                out.fd.sync()
            }
        }
        if (!EnginePolicy.isRelease(file, release.project, release.version)) throw Refused("This file isn’t the version it should be, so Cookies didn’t use it. Nothing has changed.")
    }

    /** Follows GitHub to its own file servers and nowhere else. */
    private suspend fun <T> download(url: String, read: (Response) -> T): T {
        var next = request(url).build()
        repeat(4) {
            currentCoroutineContext().ensureActive()
            client.newCall(next).execute().use { r ->
                if (!r.isRedirect) {
                    busyThere(r)
                    if (r.code != 200) throw IOException("Unexpected answer (${r.code})")
                    return read(r)
                }
                val target = next.url.resolve(r.header("Location").orEmpty()) ?: throw IOException("Unexpected redirect")
                if (!UpdatePolicy.permitsRedirect(target.toUri())) throw IOException("Unexpected redirect")
                next = request(target.toString()).build()
            }
        }
        throw IOException("Too many redirects")
    }

    /** The app's own engine is back in use: what was said about another one no longer holds. */
    fun reset() { if (!state.busy) state = EngineState.Idle }
}
