package app.cookies.browser.browser

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.res.AssetManager
import android.os.Build
import android.util.Log
import android.webkit.WebView

/**
 * Keeps the web engine's files within the app's reach until the engine has started.
 *
 * Up to Android 14 the phone lends them to the app's resources as they are at that moment. When those are read anew, and a
 * change of the phone's colours does that, they're gone, and an engine that starts then closes the whole app. (From Android
 * 15 the phone sees to it itself.) Giving them back is what WebView does too, with the first page it shows: here it's done sooner.
 */
internal object EngineFiles {
    /** Every engine starts with this one. */
    private const val FIRST_READ = "assets/icudtl.dat"

    /** Whether loading the engine has begun: before that nothing was lent. */
    @Volatile var begun = false

    /** On the main thread, right before the engine may start. Does nothing if nothing's missing. */
    fun giveBack(context: Context) {
        if (Build.VERSION.SDK_INT >= 35 || !begun || WebViewFactory.engineStarted) return
        val app = context.applicationContext ?: return
        if (reachable(app.assets)) return
        // This waits for a load that's under way, as starting the engine would, and that may have been all.
        val engine = runCatching { WebView.getCurrentWebViewPackage()?.applicationInfo }.getOrNull() ?: return
        if (reachable(app.assets)) return
        val paths = paths(engine)
        runCatching { lend(app, paths) }.onFailure { Log.w("Cookies", "The web engine's files", it) }
        if (!reachable(app.assets)) runCatching { lendForNow(app.assets, paths) }.onFailure { Log.w("Cookies", "The web engine's files", it) }
    }

    private fun reachable(assets: AssetManager) = runCatching { assets.openNonAssetFd(FIRST_READ).close() }.isSuccess

    /** The engine's packages, in the order the phone adds them. */
    fun paths(engine: ApplicationInfo): List<String> =
        (listOfNotNull(engine.sourceDir) + engine.splitSourceDirs.orEmpty() + engine.sharedLibraryFiles.orEmpty()).filter { it.endsWith(".apk") }.distinct()

    /** For as long as the app runs, also when its resources are read anew once more. */
    @SuppressLint("PrivateApi", "DiscouragedPrivateApi")
    private fun lend(app: Context, paths: List<String>) {
        val type = Class.forName("android.app.ResourcesManager")
        val append = type.getMethod("appendLibAssetForMainAssetPath", String::class.java, String::class.java)
        val manager = type.getMethod("getInstance").invoke(null)
        val own = app.applicationInfo
        own.sharedLibraryFiles = (own.sharedLibraryFiles.orEmpty().toList() + paths).distinct().toTypedArray()
        for (p in paths) append.invoke(manager, own.publicSourceDir, p)
    }

    @SuppressLint("PrivateApi", "DiscouragedPrivateApi")
    private fun lendForNow(assets: AssetManager, paths: List<String>) {
        val add = AssetManager::class.java.getMethod("addAssetPathAsSharedLibrary", String::class.java)
        for (p in paths) add.invoke(assets, p)
    }
}
