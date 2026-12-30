package app.cookies.browser

import android.content.Intent
import android.os.Bundle
import app.cookies.browser.ui.CookieIcon
import app.cookies.browser.ui.LocalCookieIcon
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.cookies.browser.ui.CookiesRoot
import app.cookies.browser.ui.theme.CookiesColors
import app.cookies.browser.ui.theme.CookiesTheme
import app.cookies.browser.ui.theme.accentOf
import app.cookies.browser.ui.theme.browserColors
import app.cookies.browser.ui.theme.worn
import app.cookies.browser.data.BackgroundTone
import app.cookies.browser.ui.theme.onAccentFor
import androidx.compose.ui.graphics.Color
import app.cookies.browser.data.ThemeMode
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import app.cookies.browser.ui.theme.Cookies

class MainActivity : ComponentActivity() {
    private val appIcon by lazy { mutableStateOf(CookieIcon.active(this)) }

    /** Changes the app's icon, and with it the look of the whole app. */
    internal fun chooseIcon(style: CookieIcon) {
        val settings = CookiesApp.instance.settings
        val own = settings.ownColours
        val same = style == appIcon.value
        if (same && own == null) return
        if (!same && runCatching { style.activate(this) }.isFailure) {
            controller.showMessage("Couldn’t change the icon on this phone")
            return
        }
        controller.dissolve {
            appIcon.value = style
            // Colours mixed for the last look would hide this one. They can be had back.
            settings.wear(null)
        }
        if (!same) showIconInRecents(style)
        controller.applyLaunchScreen(style)
        val says = if (same) "All of Cookies has the ${style.label} look again" else "All of Cookies now has the ${style.label} look. Your home screen may take a moment to follow."
        if (own == null) controller.showMessage(says) else controller.showMessage(says, "Keep my colours") { controller.dissolve { settings.wear(own) } }
    }

    private lateinit var controller: BrowserController

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // If Cookies crashed last time, show the report first, in a screen of its own, before
        // anything here can crash again.
        val report = app.cookies.browser.data.CrashLog.take(this) ?: app.cookies.browser.data.CrashLog.closedByPhone(this, BuildConfig.VERSION_NAME)
        if (report != null) {
            startActivity(Intent(this, CrashReportActivity::class.java).putExtra(CrashReportActivity.EXTRA_TEXT, report))
            finish()
            return
        }
        start(savedInstanceState)
    }

    /**
     * The name and picture Recents shows for Cookies, given outright. Left to find the app's icon by
     * itself, the Recents screen on some phones (and in app cloners) shows Android's stand-in icon.
     * The picture fills its square, on the icon's own black, so it fits whatever shape it's cut to.
     */
    private fun showIconInRecents(style: CookieIcon = appIcon.value) {
        runCatching {
            val px = getSystemService(android.app.ActivityManager::class.java).launcherLargeIconSize.coerceIn(96, 256)
            val black = getColor(R.color.cookies_logo_bg)
            val icon = android.graphics.Bitmap.createBitmap(px, px, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(icon)
            canvas.drawColor(black)
            // The cookie is 44 of its drawing's 108 across: drawn to take 70% of the picture.
            val half = (px * 0.70f * 108f / 44f / 2f).toInt()
            if (style == CookieIcon.Original) {
                getDrawable(R.drawable.cookies_icon_fg)!!.apply { setBounds(px / 2 - half, px / 2 - half, px / 2 + half, px / 2 + half); draw(canvas) }
            } else {
                getDrawable(style.art)!!.apply { setBounds(0, 0, px, px); draw(canvas) }
            }
            // The newer builder only takes a resource, which is what those Recents screens fail to load.
            @Suppress("DEPRECATION")
            // Phones that set the picture on a disc get a disc of its own colour.
            setTaskDescription(android.app.ActivityManager.TaskDescription(getString(R.string.app_name), icon, icon.getPixel(px / 2, px / 24) or black))
        }.onFailure { android.util.Log.w("Cookies", "No icon for Recents", it) }
    }

    /** Every colour, from the settings, the home photo and the look of the app icon. */
    private fun coloursNow(s: app.cookies.browser.data.Settings, dark: Boolean): CookiesColors {
        val photo = s.matchPhotoColors && s.homePhotoVersion != 0L && s.photoAccent != 0
        val look = appIcon.value.look
        val night = s.themeMode == ThemeMode.NIGHT
        // Night is black, whatever colours are chosen, and Dark is dark.
        val own = if (night) null else s.customBackground?.let { worn(Color(it), dark, s.backgroundPickedDark) }
        return browserColors(
            dark, night = night, accent = accentOf(s.accent, look, if (own != null) onAccentFor(own) == Color.White else dark),
            backgroundTone = if (night) BackgroundTone.DEFAULT else s.backgroundTone, customBackground = own,
            photoAccent = if (photo) Color(s.photoAccent) else null, photoTint = if (photo) Color(s.photoTint) else null, look = look,
        )
    }

    private fun isDark(mode: ThemeMode, phoneIsDark: Boolean): Boolean = when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.NIGHT -> true
        ThemeMode.SYSTEM -> phoneIsDark
    }

    private fun start(savedInstanceState: Bundle?) {
        controller = BrowserController(this)
        if (savedInstanceState == null && CookiesApp.instance.settings.clearOnExit) controller.clearBrowsingData(includeHistory = true)
        controller.restoreSession()
        if (savedInstanceState == null) controller.handleIntent(intent)
        controller.applyThemeMode()
        // Paint the window in the theme's colour right away, so nothing light flashes before the first frame.
        run {
            val s = CookiesApp.instance.settings
            val night = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
            val dark = isDark(s.themeMode, night)
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(coloursNow(s, dark).background.toArgb()))
        }
        setContent {
            val s = CookiesApp.instance.settings
            val dark = isDark(s.themeMode, isSystemInDarkTheme())
            CookiesTheme(
                coloursNow(s, dark), serifHeadings = s.serifHeadings, reduceMotion = s.reduceMotion,
            ) {
                val background = Cookies.colors.background
                LaunchedEffect(background) {
                    window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(background.toArgb()))
                }
                // The very first picture is the bare page, in the launch screen's colour. It's ready at once, and stays up while
                // the phone prepares the glass for the first time, which would otherwise leave the window black that long.
                var ready by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { withFrameNanos { }; ready = true }
                // The phone notes how long that took, and prepares for the next time what was used until here.
                LaunchedEffect(ready) { if (ready) { repeat(2) { withFrameNanos { } }; reportFullyDrawn() } }
                CompositionLocalProvider(LocalCookieIcon provides appIcon.value) {
                    if (ready) CookiesRoot(controller, onExit = { moveTaskToBack(true) })
                    else Box(Modifier.fillMaxSize().background(background))
                }
            }
        }
        // Once the first screen is up and the app is idle, warm the web engine for the first page.
        window.decorView.post {
            controller.applyLaunchScreen()
            // (The picture for Recents isn't needed before there's something to see here.)
            android.os.Looper.myQueue().addIdleHandler { showIconInRecents(); false }
            android.os.Looper.myQueue().addIdleHandler { if (::controller.isInitialized) controller.warmUp(); false }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (::controller.isInitialized) controller.handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        CookiesApp.instance.downloads.resumeInterrupted()
        if (::controller.isInitialized) controller.onStart()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // With the System theme, a switch between light and dark changes how web pages should look.
        if (::controller.isInitialized) controller.refreshWebViews()
    }

    override fun onResume() {
        super.onResume()
        if (::controller.isInitialized) controller.onResume()
    }

    override fun onPause() {
        if (::controller.isInitialized) controller.onPause()
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && ::controller.isInitialized) controller.forgetCopiedSecret()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Leaving with a video playing: the floating window (Android 12 and later enter it by themselves).
        if (::controller.isInitialized) controller.onUserLeaveHint()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        if (::controller.isInitialized) controller.onPipChanged(isInPictureInPictureMode)
    }

    override fun onStop() {
        if (::controller.isInitialized) controller.onStop()
        super.onStop()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::controller.isInitialized) controller.trimMemory(level)
    }

    @Deprecated("Deprecated in Java")
    override fun onLowMemory() {
        super.onLowMemory()
        @Suppress("DEPRECATION")
        if (::controller.isInitialized) controller.trimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
    }

    override fun onDestroy() {
        if (::controller.isInitialized) controller.onDestroy(isFinishing)
        super.onDestroy()
    }

    companion object {
        const val EXTRA_OPEN_DOWNLOADS = "open_downloads"
        /** From the media notification: the tab that's playing. */
        const val EXTRA_OPEN_TAB = "open_tab"
    }
}
