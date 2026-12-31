package app.cookies.browser.updates

import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import app.cookies.browser.BuildConfig
import app.cookies.browser.CookiesApp
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.CookieJar
import okhttp3.Request
import okhttp3.Response

class UpdateFileProvider : FileProvider()

internal sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object Current : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val release: Release, val percent: Int) : UpdateState
    data class Verified(val release: Release, val apk: File) : UpdateState
    data class Problem(val message: String) : UpdateState
}

/** App-scoped. No WebView, account, browsing cookies, unattended downloads or automatic installs. */
internal class AppUpdater(private val app: CookiesApp) {
    private val settings = app.settings
    private fun initialState(): UpdateState {
        if (BuildConfig.PLAY_BUILD) return UpdateState.Idle
        if (!UpdateTiming.fresh(settings.lastAppCheck, System.currentTimeMillis())) return UpdateState.Idle
        val release = Release.restore(settings.cachedUpdate, BuildConfig.VERSION_NAME) ?: return UpdateState.Idle
        return UpdateState.Available(release)
    }

    var state by mutableStateOf(initialState())
        private set
    private val dir = File(app.cacheDir, "verified-updates")
    private var task: Job? = null
    @Volatile private var call: Call? = null
    private val client by lazy {
        app.http.newBuilder().cookieJar(CookieJar.NO_COOKIES)
            .followRedirects(false).followSslRedirects(false)
            .callTimeout(15, TimeUnit.MINUTES).build()
    }

    init {
        // A previous process may have been stopped while an installer still needed its file.
        app.appScope.launch(Dispatchers.IO) {
            val expired = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
            dir.listFiles()?.filter { it.lastModified() < expired }?.forEach { it.delete() }
        }
    }

    private class Limited(val retryAt: Long) : IOException()

    private fun respectLimit(response: Response) {
        if (response.code != 403 && response.code != 429) return
        val now = System.currentTimeMillis()
        val seconds = response.header("Retry-After")?.toLongOrNull()
            ?: response.header("X-RateLimit-Reset")?.toLongOrNull()?.let { it - now / 1000 }
            ?: 3600L
        throw Limited(now + seconds.coerceIn(60L, 86400L) * 1000)
    }

    /** Only read the public tag redirect. No page body, cookies or third-party push service. */
    private suspend fun latestTag(): String? {
        val req = Request.Builder().url(UpdatePolicy.LATEST_PAGE).head()
            .header("User-Agent", "Cookies-Android").header("Cache-Control", "no-cache").build()
        val active = client.newCall(req)
        call = active
        currentCoroutineContext().ensureActive()
        active.timeout().timeout(12, TimeUnit.SECONDS)
        return active.execute().use { response ->
            respectLimit(response)
            if (response.isRedirect) UpdatePolicy.releaseHint(response.header("Location")) else null
        }
    }

    fun checkForUpdate(automatic: Boolean = false, foregroundAt: Long = 0L) {
        if (BuildConfig.PLAY_BUILD) return
        if (task?.isCompleted == false || state is UpdateState.Verified) return
        if (!BuildConfig.DEBUG && app.packageName != "io.github.bhasmaasur.cookies.browser") {
            state = UpdateState.Problem("This build uses a different app ID.")
            return
        }
        val now = System.currentTimeMillis()
        if (automatic && (!settings.checkAppUpdates || settings.useTor || BuildConfig.DEBUG ||
                UpdateTiming.untilCheck(settings.lastAppCheck, settings.lastAppAttempt, now, foregroundAt, settings.appCheckRetryAfter) > 0)) return
        if (BuildConfig.DEBUG) {
            state = UpdateState.Problem("App updates are available only in the signed release of Cookies.")
            return
        }
        val pending = state as? UpdateState.Available
        settings.lastAppAttempt = now
        state = UpdateState.Checking
        task = app.appScope.launch {
            try {
                val release = withContext(Dispatchers.IO) {
                    // Only a complete verified release response can trigger a new offer.
                    // Fall back to the API if GitHub does not provide a recognised redirect.
                    if (automatic) {
                        val tag = try { latestTag() } catch (e: Limited) { throw e } catch (_: IOException) { null }
                        currentCoroutineContext().ensureActive()
                        if (tag == BuildConfig.VERSION_NAME) return@withContext null
                        if (pending != null && pending.release.version == tag) return@withContext pending.release
                    }
                    request(UpdatePolicy.LATEST, metadata = true).use { response ->
                        respectLimit(response)
                        when (response.code) {
                            404 -> throw IOException("No public release yet.")
                        }
                        check(response.code == 200)
                        val max = 512L * 1024
                        val bytes = response.peekBody(max + 1).bytes()
                        require(bytes.size.toLong() <= max)
                        Release.parse(String(bytes, Charsets.UTF_8), BuildConfig.VERSION_NAME)
                    }
                }
                settings.appCheckRetryAfter = 0L
                settings.cachedUpdate = release?.cache().orEmpty()
                settings.lastAppCheck = System.currentTimeMillis()
                state = if (release == null) UpdateState.Current else UpdateState.Available(release)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is Limited) settings.appCheckRetryAfter = e.retryAt
                val detail = if (e is Limited) "GitHub is busy. Please try again later." else when (e.message) {
                    "No public release yet." -> "No public release is available yet. Try again later."
                    else -> "Couldn’t check for a verified release. Check your connection and try again."
                }
                state = if (automatic && pending != null) pending else UpdateState.Problem(detail)
            } finally { call = null }
        }
    }

    private suspend fun request(url: String, metadata: Boolean): Response {
        var next = Request.Builder().url(url).header("User-Agent", "Cookies-Android")
            .apply { if (metadata) header("Cache-Control", "no-cache") }
            .header("Accept", if (metadata) "application/vnd.github+json" else "application/octet-stream")
            .build()
        repeat(4) {
            val active = client.newCall(next)
            call = active
            currentCoroutineContext().ensureActive()
            if (metadata) active.timeout().timeout(20, TimeUnit.SECONDS)
            val response = active.execute()
            if (!response.isRedirect) return response
            response.use {
                require(!metadata)
                val target = requireNotNull(next.url.resolve(requireNotNull(it.header("Location"))))
                require(UpdatePolicy.permitsRedirect(target.toUri()))
                next = next.newBuilder().url(target).build()
            }
        }
        throw IOException("Too many redirects")
    }

    fun download() {
        if (BuildConfig.PLAY_BUILD) return
        if (BuildConfig.DEBUG) return
        val release = (state as? UpdateState.Available)?.release ?: return
        if (task?.isCompleted == false) return
        // F-Droid normally signs its builds with its own key. Say so before a download Android would refuse.
        if (BuildConfig.FDROID_BUILD && !UpdatePolicy.signedBy(installedSigner(), BuildConfig.COOKIES_CERTIFICATE)) {
            state = UpdateState.Problem("Cookies ${release.version} is out. F-Droid signed this copy, so Android can’t install the GitHub file over it. Update Cookies in your F-Droid app.")
            return
        }
        settings.cachedUpdate = ""
        state = UpdateState.Downloading(release, 0)
        task = app.appScope.launch {
            var temporary: File? = null
            var keep = false
            try {
                val apk = withContext(Dispatchers.IO) {
                    check(dir.isDirectory || dir.mkdirs())
                    check(dir.usableSpace > release.size + 16L * 1024 * 1024)
                    val file = File.createTempFile("cookies-", ".apk", dir)
                    temporary = file
                    val context = currentCoroutineContext()
                    request(release.url, metadata = false).use { response ->
                        check(response.code == 200)
                        val body = requireNotNull(response.body)
                        val length = body.contentLength()
                        require(length == -1L || length == release.size)
                        file.outputStream().buffered().use { output ->
                            UpdatePolicy.copyVerified(body.byteStream(), output, release.size, release.digest) { n ->
                                context.ensureActive()
                                app.appScope.launch {
                                    if ((state as? UpdateState.Downloading)?.release === release)
                                        state = UpdateState.Downloading(release, n)
                                }
                            }
                        }
                    }
                    context.ensureActive()
                    verifyPackage(file, release)
                    file
                }
                keep = true
                state = UpdateState.Verified(release, apk)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state = UpdateState.Problem("Download or verification failed. Nothing was installed. Check your connection and free space, then try again.")
            } finally {
                call = null
                if (!keep) temporary?.delete()
            }
        }
    }

    fun cancel() {
        if (state !is UpdateState.Downloading && state !is UpdateState.Checking) return
        val download = state as? UpdateState.Downloading
        task?.cancel()
        call?.cancel()
        if (download != null) {
            settings.cachedUpdate = download.release.cache()
            state = UpdateState.Available(download.release)
        } else state = UpdateState.Idle
    }

    fun discard() {
        (state as? UpdateState.Verified)?.apk?.delete()
        state = UpdateState.Idle
    }

    private fun signer(info: PackageInfo) = info.signingInfo?.apkContentsSigners?.singleOrNull()?.toByteArray()

    private fun installedSigner() = runCatching {
        signer(app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_SIGNING_CERTIFICATES))
    }.getOrNull()

    @Suppress("DEPRECATION")
    private fun verifyPackage(file: File, release: Release) {
        val pm = app.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val installed = pm.getPackageInfo(app.packageName, flags)
        val apk = requireNotNull(pm.getPackageArchiveInfo(file.absolutePath, flags))
        val info = requireNotNull(apk.applicationInfo)
        require((info.flags and (ApplicationInfo.FLAG_DEBUGGABLE or ApplicationInfo.FLAG_TEST_ONLY)) == 0)
        require(info.minSdkVersion <= android.os.Build.VERSION.SDK_INT)
        require(UpdatePolicy.acceptsPackage(
            installed.packageName, installed.longVersionCode, installed.versionName, signer(installed),
            release.version, apk.packageName, apk.longVersionCode, apk.versionName, signer(apk),
        ))
    }

    /** Called only by the Install button. The platform enforces signing and asks the user. */
    fun install(activity: Activity): String? {
        if (BuildConfig.PLAY_BUILD) return null
        val verified = state as? UpdateState.Verified ?: return null
        if (verified.apk.length() != verified.release.size) {
            discard()
            return "The cached file has expired. Please check again."
        }
        return try {
            if (!activity.packageManager.canRequestPackageInstalls()) {
                activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + app.packageName)))
                "Allow this source for Cookies, return here and tap Install again."
            } else {
                val uri = FileProvider.getUriForFile(app, app.packageName + ".updates", verified.apk)
                val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                @Suppress("DEPRECATION")
                val installer = activity.packageManager.queryIntentActivities(intent, PackageManager.MATCH_SYSTEM_ONLY or PackageManager.MATCH_DEFAULT_ONLY)
                    .mapNotNull { it.activityInfo }
                    .firstOrNull { it.exported && it.packageName != app.packageName }
                    ?: return "Android’s system installer is unavailable on this phone."
                intent.setClassName(installer.packageName, installer.name)
                activity.startActivity(intent)
                null
            }
        } catch (_: Exception) {
            "Android couldn’t open the installer. Check whether installation is allowed for Cookies."
        }
    }
}
