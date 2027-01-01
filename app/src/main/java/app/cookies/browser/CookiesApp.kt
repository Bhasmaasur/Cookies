package app.cookies.browser

import android.app.Application
import android.webkit.CookieManager
import android.webkit.WebView
import app.cookies.browser.data.BookmarkStore
import app.cookies.browser.data.HistoryStore
import app.cookies.browser.data.QuoteStore
import app.cookies.browser.data.Settings
import app.cookies.browser.downloads.DownloadRepository
import app.cookies.browser.downloads.WebCookies
import app.cookies.browser.downloads.WebViewCookieJar
import app.cookies.browser.downloads.Notifications
import app.cookies.browser.grabber.GrabNet
import app.cookies.browser.shields.ShieldsManager
import app.cookies.browser.tor.TorManager
import app.cookies.browser.downloads.SiteEngine
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class CookiesApp : Application() {
    internal val updater by lazy { app.cookies.browser.updates.AppUpdater(this) }
    /** Newer versions of the download engine alone. */
    internal val engineUpdater by lazy { app.cookies.browser.updates.EngineUpdater(appScope, http, site) }
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, e ->
        // A full phone or a lost connection in the background is no reason to close the browser. Anything else is.
        if (e is java.io.IOException) android.util.Log.w("Cookies", "In the background", e)
        else Thread.currentThread().let { it.uncaughtExceptionHandler?.uncaughtException(it, e) }
    })

    lateinit var settings: Settings; private set
    lateinit var shields: ShieldsManager; private set
    lateinit var downloads: DownloadRepository; private set
    lateinit var history: HistoryStore; private set
    lateinit var bookmarks: BookmarkStore; private set
    lateinit var grabNet: GrabNet; private set
    /** The cookies of the tab the Grabber is looking at: a private tab's own, never the normal ones. */
    @Volatile var grabCookies: CookieManager? = null
    lateinit var http: OkHttpClient; private set
    /** [http] with the browser's cookies: for downloads and checking links, never for the app's own requests. */
    lateinit var webHttp: OkHttpClient; private set
    /** Uploads from web pages go on when you leave Cookies. */
    val uploads by lazy { app.cookies.browser.downloads.UploadKeeper(this) }
    /** Downloads that pages fetch for the app (see PageDownloads). */
    val pageDownloads by lazy {
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        app.cookies.browser.downloads.PageDownloads(appScope, { f -> main.post(f) })
    }
    lateinit var tor: TorManager; private set
    lateinit var site: SiteEngine; private set
    lateinit var quotes: QuoteStore; private set
    lateinit var passwords: app.cookies.browser.data.PasswordStore; private set
    /** The accounts added to Cookies (Google, Microsoft, Apple, Proton, Tuta, Zoho, Yahoo, other email). */
    lateinit var accounts: app.cookies.browser.data.AccountStore; private set
    /** What's playing, its notification and the floating window (see media/MediaHub). */
    lateinit var media: app.cookies.browser.media.MediaHub; private set

    override fun onCreate() {
        super.onCreate()
        app.cookies.browser.data.CrashLog.install(this, BuildConfig.VERSION_NAME)
        instance = this
        // Off is how it starts out. Saying so again in a published version started the whole web engine before the first screen.
        if (BuildConfig.DEBUG) WebView.setWebContentsDebuggingEnabled(true)
        settings = Settings(this)
        tor = TorManager(this, settings, appScope)
        http = OkHttpClient.Builder()
            .proxySelector(tor.proxySelector)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .build()
        history = HistoryStore(this, appScope)
        bookmarks = BookmarkStore(this, appScope)
        passwords = app.cookies.browser.data.PasswordStore(
            java.io.File(filesDir, app.cookies.browser.data.PasswordStore.FILE), app.cookies.browser.data.KeystoreBox(), appScope,
        ).also { it.load() }
        accounts = app.cookies.browser.data.AccountStore(this)
        media = app.cookies.browser.media.MediaHub(this)
        // With Tor on, the system media reader would fetch outside Tor, so only posters are used then.
        // The app's own requests are encrypted, and stay so wherever they're sent on to.
        val ownHttp = http.newBuilder().followSslRedirects(false).build()
        quotes = QuoteStore(this, ownHttp, appScope)
        grabNet = GrabNet(http, { url -> (grabCookies ?: CookieManager.getInstance()).getCookie(url) }, directMedia = { !settings.useTor })
        // Downloads and link checks carry the browser's cookies, host by host, as the browser would.
        webHttp = http.newBuilder().cookieJar(WebViewCookieJar(WebCookies { CookieManager.getInstance() })).build()
        shields = ShieldsManager(this, settings, appScope, ownHttp)
        site = SiteEngine(this) { tor.socksUrl }
        // (A download that was cut short, by a flat battery or by Android, may have left something of a sign-in behind.)
        appScope.launch(Dispatchers.IO) { site.tidyUp() }
        downloads = DownloadRepository(this, settings, appScope, webHttp, site)
        Notifications.createChannels(this)
        shields.start()
        tor.restore()
        // Needed in a moment, whatever this start is for: read from the phone's storage while the first screen is made.
        app.cookies.browser.browser.WebViewFactory.loadAhead(this, fully = false)
        Thread(::openFonts, "cookies-text").start()
    }

    /** Also when the phone's colours change: what the web engine needs may have gone with the old ones. */
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        app.cookies.browser.browser.EngineFiles.giveBack(this)
    }

    /**
     * The first text an app shows makes the phone open the fonts for it: ours, and for the home page's verses its own Indian ones.
     * That's done here meanwhile, or the first screen waits for it.
     */
    private fun openFonts() {
        runCatching {
            val text = "Good morning कर्मण्येवाधिकारस्ते ।"
            val paint = android.text.TextPaint().apply { textSize = 40f }
            for (font in intArrayOf(R.font.inter_regular, R.font.inter_semibold)) {
                paint.typeface = androidx.core.content.res.ResourcesCompat.getFont(this, font)
                android.text.StaticLayout.Builder.obtain(text, 0, text.length, paint, 600).build()
            }
        }
    }

    companion object {
        lateinit var instance: CookiesApp
            private set
    }
}
