package app.cookies.browser.ui

import android.graphics.Color as AndroidColor
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.CompositionLocalProvider
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import app.cookies.browser.BrowserController
import app.cookies.browser.Screen
import app.cookies.browser.Sheet
import app.cookies.browser.ui.theme.Cookies
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import app.cookies.browser.ui.icons.Icons

@Composable
fun CookiesRoot(controller: BrowserController, onExit: () -> Unit) {
    val c = Cookies.colors
    val reduce = Cookies.reduceMotion
    BackHandler { if (!controller.handleBack()) onExit() }
    LaunchedEffect(controller.shields.scriptVersion) { controller.refreshWebViews() }

    // Status and navigation bar icons follow the app's own light/dark choice, not just the system's; beside a web
    // page, the page: dark icons over a white one.
    val view = LocalView.current
    val besidePage = controller.settings.liquidGlass && glassSupported() && controller.topScreen == null && !controller.editingAddress &&
        controller.sheet != Sheet.Tabs && controller.front?.let { !it.showingHome && it.error == null } == true
    // The reading view has a paper of its own, and the game its own day and night.
    val paperIsLight = when (controller.topScreen) {
        app.cookies.browser.Screen.READER -> !Paper.of(controller.settings.readerPaper).wear(c).isDark
        app.cookies.browser.Screen.GAME -> controller.gameIsLight
        else -> null
    }
    val clockOnLight = paperIsLight ?: (if (besidePage) controller.pageLight.topIsLight else null) ?: !c.isDark
    val buttonsOnLight = paperIsLight ?: (if (besidePage && !controller.settings.actionsAtTop && controller.current?.barHidden != true && controller.tools.picking == null) controller.pageLight.bottomIsLight else null) ?: !c.isDark
    // Over the black around a video that's slid down, light icons.
    val dark by remember(controller) { androidx.compose.runtime.derivedStateOf { controller.videoSlide.part > 0.3f } }
    LaunchedEffect(clockOnLight, buttonsOnLight, dark) {
        (view.context as? Activity)?.window?.let { w ->
            WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = clockOnLight && !dark
                isAppearanceLightNavigationBars = buttonsOnLight && !dark
            }
        }
    }

    // With every tab closed, the tab switcher shows an empty list; leaving it opens a fresh tab.
    LaunchedEffect(controller.sheet, controller.tabs.size) {
        if (controller.sheet != Sheet.Tabs && controller.tabs.isEmpty()) controller.newTab()
    }
    val glassOn = controller.settings.liquidGlass && glassSupported()
    val appBackdrop = rememberLayerBackdrop()
    // A live web page is never recorded into the glass layer. Recording it (and drawing it a second
    // time, blurred, under a menu) made WebView skip frames: pages opened from the address bar or
    // with a menu open could stay blank, or half drawn, until they were reloaded. Over a web page,
    // menus and sheets use their solid look; the home page keeps the full glass.
    val webShowing = controller.front?.let { !it.showingHome } == true
    val recordApp = glassOn && !webShowing
    // Over a web page the menu's glass sees the small picture the bars have of it (see PageLight).
    val pictured = remember(c.background) { PageBackdrop(controller.pageLight, c.background) }
    val menuOverPage = glassOn && webShowing && controller.topScreen == null && (controller.sheet == Sheet.Menu || controller.sheet is Sheet.Quick || controller.sheet == Sheet.Tabs)
    // Until it has faded away: glass that turned solid on its way out flashed.
    val overPicture = remember(pictured) { arrayOf(false) }
    var menuFades by remember { androidx.compose.runtime.mutableStateOf(false) }
    if (menuOverPage && !menuFades && !overPicture[0]) overPicture[0] = pictured.hold()
    LaunchedEffect(menuOverPage) {
        if (menuOverPage) menuFades = true else { kotlinx.coroutines.delay(260L); menuFades = false; overPicture[0] = false }
    }
    val picturedNow = glassOn && overPicture[0] && (menuOverPage || menuFades)
    // Screenshots, the recent apps and other apps' windows follow what's on screen.
    val safety = controller.safety
    LaunchedEffect(safety.screenSecret, safety.nothingOnTop, safety.protectedInFront, controller.settings.appLock) { controller.updateSecureWindow() }
    CompositionLocalProvider(
        LocalGlassOn provides glassOn,
        LocalBuzzer provides controller.buzzer,
        LocalHapticFeedback provides controller.buzzer,
    ) {
    if (safety.locked) { LockScreen(controller); return@CompositionLocalProvider }
    if (!controller.inPip) { AppUpdateDialog(controller); LockOffer(controller) }
    Box(Modifier.fillMaxSize().background(c.background)) {
      // Everything below is what the menu, messages and tab switcher see through their glass.
      Box(Modifier.fillMaxSize().then(if (recordApp) Modifier.layerBackdrop(appBackdrop) else Modifier)) {
        // The browser stays composed underneath, so pages keep their state while screens slide over it.
        CompositionLocalProvider(LocalSteadyBars provides controller.videoSlide.steady) { BrowserScreen(controller) }
        AnimatedContent(
            targetState = controller.topScreen,
            transitionSpec = {
                // No change of size to animate: growing from nothing, a screen was uncovered from its corner.
                (when {
                    reduce -> fadeIn(tween(90)) togetherWith fadeOut(tween(90))
                    controller.navForward ->
                        (slideInHorizontally(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)) { it / 5 } + fadeIn(tween(200))) togetherWith
                            fadeOut(tween(160))
                    else -> fadeIn(tween(160)) togetherWith (slideOutHorizontally(tween(220)) { it / 6 } + fadeOut(tween(180)))
                }) using null
            },
            label = "screens", modifier = Modifier.fillMaxSize(),
        ) { screen ->
            StaggerScope(screen) { when (screen) {
                null -> Box(Modifier)
                Screen.DOWNLOADS -> DownloadsScreen(controller)
                Screen.SETTINGS, Screen.SEARCH_SETTINGS, Screen.ACCOUNT_SETTINGS, Screen.PRIVACY_SETTINGS,
                Screen.SHIELD_SETTINGS, Screen.DOWNLOAD_SETTINGS, Screen.LIBRARY_SETTINGS, Screen.ABOUT,
                Screen.SHIELD_ADS, Screen.SHIELD_BOXES, Screen.SHIELD_DISTRACTIONS, Screen.SHIELD_PRIVACY, Screen.SHIELD_OWN ->
                    SettingsScreen(controller, screen)
                Screen.HISTORY -> HistoryScreen(controller)
                Screen.BOOKMARKS -> BookmarksScreen(controller)
                Screen.CUSTOMIZE -> CustomizeScreen(controller)
                Screen.APP_ICONS -> AppIconsScreen(controller)
                Screen.ACCENT_MIXER, Screen.BACKGROUND_MIXER ->
                    ColourMixerScreen(controller, background = screen == Screen.BACKGROUND_MIXER)
                Screen.PASSWORDS -> PasswordsScreen(controller)
                Screen.READER -> ReaderScreen(controller)
                Screen.HIDDEN -> HiddenScreen(controller)
                Screen.GAME -> GameScreen(controller)
                Screen.GRABBER -> controller.grab?.let { GrabberScreen(controller, it) } ?: Box(Modifier)
            } }
        }
      }
      VideoSlideCover(controller)
      if (!controller.inPip) CompositionLocalProvider(
          LocalGlassBackdrop provides when { picturedNow -> pictured; recordApp -> appBackdrop; else -> null },
      ) {
        SiteWindow(controller)
        FindBar(controller)
        PickBar(controller)
        PasswordBar(controller)
        AddressEditor(controller)
        SheetHost(controller)
        TabSwitcher(controller)
        MenuPopup(controller)
        QuickMenu(controller)
        ImportDialog(controller)
        controller.editingBookmark?.let { b ->
            EditBookmarkDialog(
                b, onDismiss = { controller.editingBookmark = null },
                onDelete = { controller.bookmarks.remove(b.id); controller.editingBookmark = null; controller.showMessage("Bookmark removed") },
            ) { url, title -> controller.bookmarks.update(b.id, url, title); controller.editingBookmark = null }
        }
        val onBrowser = controller.topScreen == null && !controller.editingAddress
        // The app in its last colours, fading away over the new ones (see BrowserController.dissolve).
        controller.curtain?.let { picture ->
            val left = remember(picture) { androidx.compose.animation.core.Animatable(1f) }
            LaunchedEffect(picture) {
                // Once the new colours have been drawn beneath.
                repeat(2) { androidx.compose.runtime.withFrameNanos { } }
                left.animateTo(0f, tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                if (controller.curtain === picture) controller.curtain = null
            }
            androidx.compose.foundation.Image(
                picture, null, Modifier.fillMaxSize().graphicsLayer { alpha = left.value }, contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
            )
        }
        MessageHost(
            controller,
            Modifier.align(Alignment.BottomCenter)
                .navigationBarsPadding()
                // Above the group bar, when it's there.
                .padding(bottom = if (onBrowser && controller.sheet != Sheet.Tabs && controller.groupBarShowing && controller.current?.barHidden != true) 60.dp else 0.dp)
                .padding(bottom = if (controller.sheet == Sheet.Tabs) 92.dp /* clear of the switcher's + and ⋮ */ else if (onBrowser && !controller.settings.actionsAtTop) (if (glassOn) 92.dp else 76.dp) else if (controller.topScreen == Screen.GRABBER) 96.dp else 24.dp),
        )
      }
        FullscreenHost(controller)
    }
    }
}

@Composable
private fun ImportDialog(controller: BrowserController) {
    val p = controller.importPreview ?: return
    val c = Cookies.colors
    var settingsToo by remember(p) { mutableStateOf(p.settings != null) }
    var bookmarksToo by remember(p) { mutableStateOf(p.bookmarks.isNotEmpty()) }
    var historyToo by remember(p) { mutableStateOf(p.history.isNotEmpty()) }
    AlertDialog(
        onDismissRequest = { controller.importPreview = null },
        title = { Text("Import backup?") },
        text = {
            Column {
                Text(
                    "This file has ${p.summary}" + if (p.exportedAt > 0) ", saved ${dayLabel(p.exportedAt).lowercase()}." else ".",
                    style = MaterialTheme.typography.bodyMedium, color = c.textSecondary,
                )
                Spacer(Modifier.height(10.dp))
                if (p.settings != null) CheckRow("Settings, look and site Shields (replaces current)", settingsToo) { settingsToo = it }
                if (p.bookmarks.isNotEmpty()) CheckRow("Bookmarks (adds new ones)", bookmarksToo) { bookmarksToo = it }
                if (p.history.isNotEmpty()) CheckRow("History (adds new entries)", historyToo) { historyToo = it }
            }
        },
        confirmButton = {
            TextButton(enabled = settingsToo || bookmarksToo || historyToo, onClick = tapped { controller.applyImport(p, settingsToo, bookmarksToo, historyToo) }) {
                Text("Import", color = c.accentStrong)
            }
        },
        dismissButton = { TextButton(onClick = tapped { controller.importPreview = null }) { Text("Cancel", color = c.textSecondary) } },
    )
}

/** Something to include or not: a round tick, as when choosing mail or photos. */
@Composable
fun CheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Cookies.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .semantics { role = androidx.compose.ui.semantics.Role.Checkbox; toggleableState = androidx.compose.ui.state.ToggleableState(checked) }
            .tap(buzz = if (checked) Buzz.TOGGLE_OFF else Buzz.TOGGLE_ON, scaleTo = 1f) { onChange(!checked) }.heightIn(min = 44.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tick(checked)
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = c.text)
    }
}

/** A round tick mark, filled when chosen. */
@Composable
fun Tick(on: Boolean, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 24.dp) {
    val c = Cookies.colors
    Box(
        modifier.size(size).then(if (on) Modifier.filled(CircleShape, c.mark) else Modifier.border(1.8.dp, c.textTertiary, CircleShape)),
        contentAlignment = Alignment.Center,
    ) { if (on) Icon(Icons.Rounded.Check, null, tint = c.onMark, modifier = Modifier.size(size * 0.66f)) }
}

@Composable
private fun FullscreenHost(controller: BrowserController) {
    val view = controller.fullscreenView ?: return
    key(view) {
        AndroidView(
            factory = { ctx -> FrameLayout(ctx).apply { setBackgroundColor(AndroidColor.BLACK) } },
            update = { frame ->
                if (view.parent !== frame) {
                    (view.parent as? ViewGroup)?.removeView(view)
                    frame.removeAllViews()
                    frame.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                }
            },
            onRelease = { it.removeAllViews() },
            modifier = Modifier.fillMaxSize().background(Color.Black),
        )
    }
}
