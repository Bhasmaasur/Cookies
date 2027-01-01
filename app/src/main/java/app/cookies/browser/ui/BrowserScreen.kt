package app.cookies.browser.ui

import androidx.compose.ui.graphics.toArgb
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.graphics.Color
import app.cookies.browser.tor.TorState
import android.view.ViewGroup
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import app.cookies.browser.ui.icons.Icons
import app.cookies.browser.Screen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.FastOutSlowInEasing
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.ui.unit.Dp
import app.cookies.browser.browser.SearchEngine
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import app.cookies.browser.BrowserController
import app.cookies.browser.NavButton
import app.cookies.browser.Sheet
import app.cookies.browser.browser.BrowserTab
import app.cookies.browser.browser.PageError
import app.cookies.browser.browser.CookiesWebView
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.ui.theme.Cookies
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.buildAnnotatedString
import kotlin.math.sin
import kotlinx.coroutines.delay
import androidx.compose.ui.res.painterResource

/**
 * Whether a web page runs all the way to the bottom of the screen: when Android's navigation area
 * holds only the gesture line ([tappableBottom] 0, nothing there to tap). With the three buttons, or
 * on the home page, it stops above the navigation area.
 */
internal fun pageRunsUnderGestureLine(onHome: Boolean, navigationBottom: Int, tappableBottom: Int): Boolean =
    !onHome && navigationBottom > 0 && tappableBottom == 0

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrowserScreen(controller: BrowserController) {
    val c = Cookies.colors
    val tab = controller.current
    // Typing in a window over the page (a sign-in) leaves the page behind it as it is.
    val behind = controller.window != null
    // Where the keyboard is going, not where it is: everything makes room for it in one step.
    val imeOpen = WindowInsets.imeAnimationTarget.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0 && !behind
    val top = controller.settings.addressAtTop
    val split = controller.settings.splitToolbar
    val glass = LocalGlassOn.current
    val pageBackdrop = rememberLayerBackdrop()
    val light = controller.pageLight
    // On the home page the bars float over the page, so their glass bends the picture behind them. A web page is
    // never recorded into a glass layer (that blanked pages while loading): there the glass sees a small picture
    // of the page's edge instead (see PageLight).
    val onHome = tab == null || tab.showingHome
    val overlayBar = onHome
    val docked = !overlayBar
    // Scrolling down a page slides the address bar away; scrolling up brings it back.
    // In the floating window (picture in picture) only the page's video shows.
    val pip = controller.inPip
    // While you pick something to hide, the whole screen is the page's: what you want to be rid of may be under a bar.
    val barGoes = tab != null && !onHome && (tab.barHidden || controller.tools.picking === tab) && !controller.editingAddress
    // First the page gets its new height, out of sight below the screen, and then the bar slides away: a page takes a
    // moment to fill the new part, and that moment showed as an empty strip at the end of the screen.
    var barAway by remember(tab?.id, onHome, top) { mutableStateOf(barGoes) }
    LaunchedEffect(tab?.id, onHome, top, barGoes) {
        if (barGoes && !barAway && top) tab?.webView?.let { drawnAgain(it) }
        barAway = barGoes
    }
    val barHidden = pip || barAway
    val barEnter = expandVertically(tween(200)) + fadeIn(tween(200))
    val barExit = shrinkVertically(tween(180)) + fadeOut(tween(140))
    // The page isn't laid out again at every step while a bar slides (a heavy page can't keep up, and
    // shook): it's as tall as it will be without the bar from the first step to the last, only moving.
    val barThere = remember(top, overlayBar) { MutableTransitionState(!barHidden) }.apply { targetState = !barHidden }
    val stripShown = controller.groupBarShowing && !imeOpen && !barHidden
    val stripThere = remember(top, overlayBar) { MutableTransitionState(stripShown) }.apply { targetState = stripShown }
    val aboutToGo = barGoes && !barAway
    val barSlides = top && !overlayBar && !pip && (!barThere.isIdle || aboutToGo)
    val stripSlides = top && !overlayBar && !pip && (!stripThere.isIdle || aboutToGo && stripShown) && tab?.barFloats != true
    val heights = remember { IntArray(2) }
    fun Modifier.noteHeight(i: Int) = layout { m, cons -> val p = m.measure(cons); heights[i] = p.height; layout(p.width, p.height) { p.place(0, 0) } }
    // At the bottom, a web page runs to the edge of the screen when Android shows only its thin
    // gesture line there (no strip over it, no empty band under it); with the three navigation
    // buttons it stops above them, so they never sit on the page's text.
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Split: the five buttons under the page.
    val splitShown = split && docked && !imeOpen && !barHidden
    val toEdge = pageRunsUnderGestureLine(
        onHome,
        steadyNavigationBars().getBottom(density),
        steadyTappableElement().getBottom(density),
    )
    // The page runs on under the bar at the bottom, which floats over it with nothing behind. Scrolling down slides the
    // bar away, so the page's last lines can always be read. Only a page with a bar of its own down there, or one that
    // doesn't scroll, stops above it while that's so (see BrowserTab.barFloats): nothing you can tap is ever under it.
    val floats = docked && !pip && tab?.barFloats == true && tab.error == null
    // (How high the page is comes from its place on the screen: a new tab's page isn't there yet when its bar is.)
    var pageHigh by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    LaunchedEffect(tab?.id, floats) {
        androidx.compose.runtime.snapshotFlow { if (floats && pageHigh > 0) light.covered.toFloat() / pageHigh else 0f }.collect { controller.barPart = it }
    }
    Column(
        // One padding modifier, always in the same place (see barsPadding): adding and removing
        // separate ones here crashed the app when a restored web page gave way to the home page.
        Modifier.fillMaxSize().background(if (pip) Color.Black else c.background)
            .barsPadding(navigation = docked && !toEdge && (floats || top && !splitShown), ime = !behind, imeAtOnce = !onHome),
    ) {
        if (docked) {
            // Over the home page as that fades away (see staysPut).
            Ground(light, atTop = true, reflects = !onHome && !pip, modifier = Modifier.zIndex(1f)) {
                Spacer(Modifier.windowInsetsTopHeight(steadyStatusBars()))
                if (top) {
                    AnimatedVisibility(barThere, enter = barEnter, exit = barExit, modifier = Modifier.noteHeight(0)) {
                        BottomBar(controller, tab, atTop = true)
                    }
                }
            }
        }
        val passwordBar = passwordBarShowing(controller) && !pip && !behind
        Box(
            Modifier.weight(1f).fillMaxWidth().onSizeChanged { pageHigh = it.height }
                // Out of a sliding bar's way without drawing over what's below (the navigation buttons).
                .then(if ((barSlides || stripSlides) && !toEdge) Modifier.clipToBounds() else Modifier)
                .layout { m, cons ->
                    // The bars are measured before the page (it takes what they leave).
                    val more = (if (barSlides) heights[0] else 0) + (if (stripSlides) heights[1] else 0)
                    val p = m.measure(cons.copy(minHeight = cons.minHeight + more, maxHeight = cons.maxHeight + more))
                    layout(p.width, cons.maxHeight) { p.place(0, 0) }
                }
                .padding(bottom = if (passwordBar) PasswordBarHeight else 0.dp),
        ) {
            if (tab != null) {
                Box(Modifier.fillMaxSize().then(if (overlayBar) Modifier.layerBackdrop(pageBackdrop) else Modifier)) {
                    key(tab.id) {
                        Crossfade(targetState = tab.showingHome, animationSpec = tween(220), label = "page") { home ->
                            Box(Modifier.staysPut(leaving = home != tab.showingHome)) {
                                if (home) HomePage(controller) else {
                                    WebPage(tab, controller)
                                    PageCover(shown = !tab.painted && tab.error == null && (tab.settingOff || tab.loading && tab.progress < 0.7f))
                                }
                            }
                        }
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = tab.error != null && !tab.showingHome,
                        enter = fadeIn(tween(200)), exit = fadeOut(tween(150)),
                    ) {
                        tab.error?.let {
                            val torProgress = if (it.waitingForTor && controller.tor.state == TorState.STARTING) controller.tor.progress else null
                            ErrorPage(it, torProgress, retrying = tab.retrying, onPlay = { controller.open(app.cookies.browser.Screen.GAME) }, onInstead = { controller.openInstead(tab) },
                                onWarning = { a -> controller.safety.answer(tab, a) }, onRetry = { controller.retry(tab) })
                        }
                    }
                }
                ProgressLine(tab, Modifier.align(if (top) Alignment.TopCenter else Alignment.BottomCenter))
            }
            if (floats) OverPage(light, Modifier.align(Alignment.BottomCenter)) {
                if (top) GroupStrip(controller, StripLook.FLOATING, hidden = imeOpen || barHidden, modifier = Modifier.barsPadding(navigation = !split || imeOpen), shown = stripThere)
                androidx.compose.animation.AnimatedVisibility(
                    visible = if (top) splitShown else !barHidden && !imeOpen,
                    enter = slideInVertically(tween(200)) { it } + fadeIn(tween(200)),
                    // The keyboard takes its place at once.
                    exit = if (imeOpen) fadeOut(tween(0)) else slideOutVertically(tween(160)) { it } + fadeOut(tween(140)),
                ) {
                    Column {
                        if (top) SplitRow(controller) else {
                            GroupStrip(controller, StripLook.FLOATING)
                            BottomBar(controller, tab, atTop = false)
                        }
                    }
                }
            }
            if (overlayBar) {
                CompositionLocalProvider(LocalGlassBackdrop provides pageBackdrop) {
                    if (top) {
                        Column(Modifier.align(Alignment.TopCenter).barsPadding(status = true)) {
                            BottomBar(controller, tab, atTop = true)
                        }
                        // The tab's group, at the bottom of the screen (as in Brave), and under it Split's buttons.
                        Column(Modifier.align(Alignment.BottomCenter)) {
                            GroupStrip(controller, StripLook.FLOATING, hidden = imeOpen, modifier = Modifier.barsPadding(navigation = !split || imeOpen))
                            if (split && !imeOpen) SplitRow(controller)
                        }
                    } else {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !imeOpen,
                            modifier = Modifier.align(Alignment.BottomCenter),
                            enter = slideInVertically(tween(180)) { it } + fadeIn(tween(180)),
                            exit = slideOutVertically(tween(120)) { it } + fadeOut(tween(100)),
                        ) {
                            Column {
                                GroupStrip(controller, StripLook.FLOATING)
                                BottomBar(controller, tab, atTop = false)
                            }
                        }
                    }
                }
            }
        }
        // For the keyboard it's gone at once, and the page takes its place in the same step; the
        // keyboard uncovers it again as it goes down.
        if (!top && !overlayBar && !imeOpen && !floats) {
            // The ground is there from the first step to the last; only the bar slides over it.
            Ground(light, atTop = false, reflects = true) {
                AnimatedVisibility(
                    visible = !barHidden,
                    enter = slideInVertically(tween(180)) { it } + fadeIn(tween(180)),
                    exit = slideOutVertically(tween(120)) { it } + fadeOut(tween(100)),
                ) {
                    Column {
                        GroupStrip(controller, StripLook.CLEAR)
                        BottomBar(controller, tab, atTop = false)
                    }
                }
            }
        }
        // Scrolled away: the page still stops above Android's three buttons.
        if (!top && docked && !floats && !toEdge && !imeOpen && !pip && barHidden && barThere.isIdle) Spacer(Modifier.windowInsetsBottomHeight(steadyNavigationBars()))
        // The group strip stays above the bottom controls in Split.
        if (top && !overlayBar && !floats) GroupStrip(
            controller, StripLook.FLOATING, hidden = imeOpen || barHidden,
            modifier = Modifier.noteHeight(1).background(if (pip) Color.Black else c.background).barsPadding(navigation = !splitShown),
            shown = stripThere,
        )
        if (splitShown && !floats) Ground(light, atTop = false, reflects = true) { SplitRow(controller) }
    }
    // The home page fades over into a web page: until that's over, the edges have the colours of both.
    var comes by remember { mutableStateOf(onHome) }
    LaunchedEffect(onHome) { if (!onHome && comes) delay(240L); comes = onHome }
    // An address that turns out to be a file, or nothing at all: the page before it shows again.
    LaunchedEffect(tab?.id, tab?.settingOff) { if (tab?.settingOff == true) { delay(15_000L); tab.settingOff = false } }
    // Colours of the page's edges, for the ground under the bars. Not on pages with extra protection: those aren't pictured at all.
    val seen = tab?.takeIf { glass && !onHome && !pip && it.error == null && !controller.safety.isProtected(it.pageHost) }
    // (Nor of the black around a video that's slid down: the bars kept that for their glass once it was over.)
    val videoSlides = controller.videoSlide.place != null
    val clear = !comes && (tab?.painted == true || tab?.loading != true && tab?.settingOff != true) && controller.resumed && controller.topScreen == null && !controller.editingAddress && !controller.findOpen && !behind &&
        controller.sheet != Sheet.Menu && controller.sheet !is Sheet.Quick && controller.sheet != Sheet.Tabs && !videoSlides
    FollowPage(light, seen?.webView, clear, with(density) { 96.dp.roundToPx() })
    // (Watched beside the drawing: every step of a page's progress had this whole screen worked out again.)
    LaunchedEffect(tab, videoSlides) { androidx.compose.runtime.snapshotFlow { Triple(tab?.progress, tab?.loading, tab?.painted) }.collect { light.stir() } }
}

/**
 * One of two pages that fade into each other, where the bars around them change at the same moment: the one that's
 * [leaving] keeps the size and the place it had, instead of jumping by a bar's height on its way out.
 */
@Composable
private fun Modifier.staysPut(leaving: Boolean): Modifier {
    val had = remember { arrayOfNulls<Pair<androidx.compose.ui.unit.IntSize, androidx.compose.ui.geometry.Offset>>(1) }
    return layout { m, cons ->
        val was = had[0]?.takeIf { leaving && it.first.width == cons.maxWidth }
        val p = m.measure(if (was == null) cons else androidx.compose.ui.unit.Constraints.fixed(was.first.width, was.first.height))
        layout(cons.maxWidth, cons.maxHeight) {
            val here = coordinates?.positionInRoot()
            if (was == null) { if (here != null && !leaving) had[0] = androidx.compose.ui.unit.IntSize(p.width, p.height) to here; p.place(0, 0) }
            else p.place(0, if (here == null) 0 else (was.second.y - here.y).roundToInt())
        }
    }
}

/** Waits until [page] has drawn itself at the size it was just given, or a moment. */
private suspend fun drawnAgain(page: android.webkit.WebView) {
    kotlinx.coroutines.withTimeoutOrNull(160L) {
        repeat(2) { androidx.compose.runtime.withFrameNanos { } }
        kotlinx.coroutines.suspendCancellableCoroutine { waiting ->
            page.postVisualStateCallback(0L, object : android.webkit.WebView.VisualStateCallback() {
                override fun onComplete(requestId: Long) { if (waiting.isActive) waiting.resumeWith(Result.success(Unit)) }
            })
        }
    }
}

/** What a bar beside a web page stands on: a reflection of the page's edge, which the bar's glass then bends. */
@Composable
private fun Ground(light: PageLight, atTop: Boolean, reflects: Boolean, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val ground = rememberLayerBackdrop()
    val glass = LocalGlassOn.current && glassSupported()
    OnPage(if (!reflects || !glass) null else if (atTop) light.topIsLight else light.bottomIsLight) {
        Box(modifier.fillMaxWidth()) {
        Box(
            Modifier.matchParentSize().then(if (glass) Modifier.layerBackdrop(ground) else Modifier)
                .then(if (reflects && glass) Modifier.pageLight(light, atTop) else Modifier.background(Cookies.colors.background)),
        )
        CompositionLocalProvider(LocalGlassBackdrop provides if (glass) ground else null) { Column(Modifier.fillMaxWidth(), content = content) }
        }
    }
}

/** Bars that float over a web page. Their glass sees the page's last lines above them, small, and carried on below. */
@Composable
private fun OverPage(light: PageLight, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val glass = LocalGlassOn.current && glassSupported()
    androidx.compose.runtime.DisposableEffect(light) { onDispose { light.covered = 0 } }
    OnPage(if (glass) light.bottomIsLight else null) {
        val c = Cookies.colors
        val sees = remember(light, c.background, c.isDark) { EdgeBackdrop(light, c.background, if (c.isDark) Color.Black else Color.White) }
        CompositionLocalProvider(LocalGlassBackdrop provides if (glass) sees else null) {
            Column(modifier.fillMaxWidth().onSizeChanged { light.covered = it.height }, content = content)
        }
    }
}

/** Split's five buttons, in one piece of glass. */
@Composable
private fun SplitRow(controller: BrowserController) {
    val menu = { controller.sheet = Sheet.Menu }
    Row(
        Modifier.fillMaxWidth().barsPadding(navigation = true).padding(horizontal = 12.dp, vertical = 8.dp).height(54.dp)
            .glass(RoundedCornerShape(50), fallback = Cookies.colors.raised, fallbackShadow = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.offersMore(controller, NavButton.HOME)) { RoundIconButton(Icons.Outlined.Home, "Home", { controller.showHome() }, size = 48.dp, iconSize = 23.dp) }
        Box(Modifier.offersMore(controller, NavButton.BOOKMARKS)) { RoundIconButton(Icons.Outlined.BookmarkBorder, "Bookmarks", { controller.open(Screen.BOOKMARKS) }, size = 48.dp, iconSize = 23.dp) }
        Box(Modifier.offersMore(controller, NavButton.SEARCH)) { RoundIconButton(Icons.Rounded.Search, "Search", { controller.editingAddress = true }, size = 48.dp, iconSize = 23.dp) }
        Box(Modifier.offersMore(controller, NavButton.TABS)) { TabsButton(controller.tabs.size, { controller.openTabSwitcher() }, size = 48.dp) }
        Box(Modifier.opensMenuByDragging(controller.menuDrag, open = menu)) {
            RoundIconButton(Icons.Rounded.MoreVert, "Menu", menu, size = 48.dp, iconSize = 23.dp)
        }
    }
}

/** A tab's web page. [here]: this is where it's shown now (a window on its way out no longer holds its page); [reloads]: pulling it down does. */
@Composable
internal fun WebPage(tab: BrowserTab, controller: BrowserController, here: Boolean = true, reloads: Boolean = true) {
    val wv = tab.webView ?: return
    val c = Cookies.colors
    val pull = controller.settings.pullToRefresh
    val reduce = Cookies.reduceMotion
    val buzzer = LocalBuzzer.current
    val spinnerBg = c.raised.toArgb()
    val spinnerFg = c.accent.toArgb()
    // The floating window: the page keeps the size it had (it isn't laid out again for a tiny window)
    // and the window shows its video part, zoomed to fit, everything around it cut away.
    val frozen = controller.pipPageSize
    var area by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val light = controller.pageLight
    // A touch or a scroll may change what's at the page's edges.
    androidx.compose.runtime.DisposableEffect(wv) {
        val moved = android.view.ViewTreeObserver.OnScrollChangedListener { light.stir() }
        val watched = wv.viewTreeObserver
        watched.addOnScrollChangedListener(moved)
        onDispose { runCatching { (if (watched.isAlive) watched else wv.viewTreeObserver).removeOnScrollChangedListener(moved) } }
    }
    val pageModifier = Modifier.fillMaxSize()
        .onSizeChanged { area = it }
        .onGloballyPositioned { light.at = it }
        .pointerInput(light) { awaitPointerEventScope { while (true) { awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial); light.stir() } } }
        .then(
            if (frozen == null) Modifier
            else Modifier.layout { m, cons ->
                val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(frozen.width, frozen.height))
                layout(cons.maxWidth, cons.maxHeight) { p.place(0, 0) }
            },
        )
    key(wv) {
        AndroidView(
            // Pull down at the top of the page to reload it (see PullRefreshLayout).
            factory = { ctx ->
                PullRefreshLayout(ctx).apply {
                    page = object : PullRefreshLayout.Page {
                        override fun atTop() = wv.scrollY <= 0 && !wv.canScrollVertically(-1)
                        override fun refusesPull() = tab.innerScrolledDown || tab.pageKeepsPull || controller.videoSlide.holds(wv)
                        override fun lastTopOverscrollAt(): Long =
                            if (CookiesWebView.reportsOverscroll) (wv as? CookiesWebView)?.lastTopOverscrollAt ?: -1L else -1L
                    }
                    onRefresh = { controller.retry(tab) }
                    buzz = { buzzer.buzz(it) }
                }
            },
            update = { frame ->
                if (here && wv.parent !== frame) {
                    (wv.parent as? ViewGroup)?.removeView(wv)
                    // Only take out an old page: the refresh circle is a child of this layout too.
                    for (i in frame.childCount - 1 downTo 0) {
                        val child = frame.getChildAt(i)
                        if (child is android.webkit.WebView) frame.removeView(child)
                    }
                    frame.addView(wv, 0, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                }
                frame.pullEnabled = pull && reloads && !controller.inPip
                frame.reduceMotion = reduce
                frame.setColors(spinnerBg, spinnerFg)
                PipZoom.apply(frame, if (controller.inPip && frozen != null) frozen else null, controller.pipVideoRect, area, controller.app.media.now)
                controller.videoSlide.keep(wv)
                // Read here, not above: only this block runs again as the page loads, not the whole page.
                frame.onPageState(tab.loading, tab.progress)
            },
            onRelease = { frame ->
                for (i in frame.childCount - 1 downTo 0) {
                    val child = frame.getChildAt(i)
                    if (child is android.webkit.WebView) frame.removeView(child)
                }
            },
            modifier = pageModifier,
        )
    }
}

/** How the floating window shows a page's video: View transforms, so WebView knows what's in sight. */
internal object PipZoom {
    /**
     * Zooms [frame] (laid out at [page] size) so the video's [rect] fills [window], centred, and cuts
     * away the rest. Unknown rect: the top of the page across its width, at the video's shape (where
     * YouTube and most sites put their player). [page] null: back to normal.
     */
    fun apply(frame: android.view.View, page: androidx.compose.ui.unit.IntSize?, rect: android.graphics.Rect?, window: androidx.compose.ui.unit.IntSize, np: app.cookies.browser.media.NowPlaying?) {
        val t = transform(page, rect, window, np)
        frame.pivotX = 0f; frame.pivotY = 0f
        frame.scaleX = t?.scale ?: 1f; frame.scaleY = t?.scale ?: 1f
        frame.translationX = t?.dx ?: 0f; frame.translationY = t?.dy ?: 0f
        frame.clipBounds = t?.clip
    }

    data class Zoom(val scale: Float, val dx: Float, val dy: Float, val clip: android.graphics.Rect)

    fun transform(page: androidx.compose.ui.unit.IntSize?, rect: android.graphics.Rect?, window: androidx.compose.ui.unit.IntSize, np: app.cookies.browser.media.NowPlaying?): Zoom? {
        if (page == null || window.width <= 0 || window.height <= 0) return null
        val r = rect ?: run {
            val (aw, ah) = np?.aspect() ?: (16 to 9)
            android.graphics.Rect(0, 0, page.width, (page.width.toLong() * ah / aw).toInt().coerceAtMost(page.height))
        }
        if (r.width() <= 0 || r.height() <= 0) return null
        val s = minOf(window.width / r.width().toFloat(), window.height / r.height().toFloat())
        val dx = (window.width - r.width() * s) / 2f - r.left * s
        val dy = (window.height - r.height() * s) / 2f - r.top * s
        return Zoom(s, dx, dy, android.graphics.Rect(r))
    }
}

/**
 * The line that shows how far a page is. Signing in goes through five or six pages in a few seconds
 * (the site, its sign-in server, Google, and back): the line waits a moment before it goes, and only
 * moves forward meanwhile, so that reads as one trip instead of blinking at every hop.
 */
@Composable
internal fun ProgressLine(tab: BrowserTab, modifier: Modifier) = androidx.compose.runtime.key(tab) {
    val c = Cookies.colors
    var trip by remember { mutableStateOf(false) }
    var most by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val under = tab.loading || tab.settingOff
    androidx.compose.runtime.LaunchedEffect(under) {
        if (under) { if (!trip) most = 0f; trip = true }
        else if (trip) { kotlinx.coroutines.delay(450); trip = false }
    }
    // Past 90% only once it's really over: another page may follow.
    androidx.compose.runtime.LaunchedEffect(tab.progress, tab.loading) { if (tab.loading) most = maxOf(most, (tab.progress * 0.9f).coerceAtLeast(LINE_START)) }
    val end = remember { androidx.compose.animation.core.Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(trip) {
        if (!trip) { end.animateTo(1f, tween(280)); return@LaunchedEffect }
        // It sets off from the start. (Left at the end of the last trip, it ran backwards across the screen first.)
        end.snapTo(LINE_START)
        androidx.compose.runtime.snapshotFlow { most }.collectLatest { end.animateTo(maxOf(it, LINE_START), tween(280)) }
    }
    val alpha by animateFloatAsState(if (trip && !tab.showingHome) 1f else 0f, tween(if (trip) 120 else 450), label = "progressAlpha")
    Box(modifier.fillMaxWidth().height(2.5.dp).graphicsLayer { this.alpha = alpha }.drawBehind {
        drawRoundRect(c.mark, size = androidx.compose.ui.geometry.Size(size.width * end.value, size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
    })
}

private const val LINE_START = 0.08f

/** Everything the toolbar shows, so it can be drawn without a live browser. */
data class BarState(
    val home: Boolean,
    val host: String,
    val secure: Boolean,
    val blocked: Int,
    val shieldsOn: Boolean,
    val loading: Boolean,
    val tabCount: Int,
    val canBack: Boolean = false,
    val canForward: Boolean = false,
    val tor: Boolean = false,
    /** The tab is private: shown with a badge, like Tor. */
    val private: Boolean = false,
    /** On the home page, the search engine shown (and picked) at the left of the address bar. */
    val engine: SearchEngine? = null,
    /** The page is bookmarked: the star in the address bar is filled. Null: no star (home, or a test). */
    val bookmarked: Boolean? = null,
    /** The page came over a connection others can read and change. */
    val insecure: Boolean = false,
    /** The address is known for certain to be the bank's (or other important site's) own. */
    val genuine: Boolean = false,
    /** The page is an article: there's a button for the reading view. */
    val readable: Boolean = false,
)

@Composable
private fun BottomBar(controller: BrowserController, tab: BrowserTab?, atTop: Boolean) {
    val home = tab == null || tab.showingHome
    val shown = if (tab == null || home) "" else tab.shownUrl
    val here = tab != null && !home && tab.arrived
    BottomBarContent(
        BarState(
            home = home,
            host = if (home) "" else UrlUtils.displayHost(shown).ifEmpty { shown },
            // (An error page has no connection to speak of, nor has an address that isn't open yet.)
            secure = here && UrlUtils.isHttps(shown),
            insecure = here && shown.startsWith("http://") && !UrlUtils.isOnion(UrlUtils.host(shown)),
            genuine = here && remember(shown) {
                UrlUtils.isHttps(shown) && app.cookies.browser.security.SafeSites.certainly(UrlUtils.host(shown)) != null
            },
            blocked = if (home) 0 else tab?.blocked ?: 0,
            shieldsOn = home || tab?.shieldsActive == true,
            loading = tab?.loading == true,
            tabCount = controller.tabs.size,
            canBack = tab != null && (!home || tab.canGoBack),
            canForward = tab?.canGoForward == true,
            tor = controller.tor.state == TorState.ON,
            private = tab?.isPrivate == true,
            engine = if (home) controller.settings.searchEngine else null,
            bookmarked = if (home || tab == null) null else controller.bookmarks.isBookmarked(tab.url),
            readable = tab != null && !home && tab.error == null && tab.readable,
        ),
        onReader = { controller.tools.openReader() },
        onNeighbour = if (controller.tabs.size > 1) controller::toNeighbour else null,
        onBookmark = { controller.toggleBookmark(feedback = false) },
        onBookmarkHold = { controller.editBookmarkHere() },
        onEngine = { controller.settings.searchEngine = it; controller.showMessage("Searching with ${it.label}") },
        onAddress = { controller.editingAddress = true },
        onShields = { if (!home) controller.sheet = Sheet.Shields },
        onReload = { controller.reloadOrStop() },
        onTabs = { controller.openTabSwitcher() },
        onMenu = { controller.sheet = Sheet.Menu },
        menuDrag = controller.menuDrag,
        tabsHold = Modifier.offersMore(controller, NavButton.TABS),
        atTop = atTop,
        showNav = controller.settings.showNavButtons,
        split = controller.settings.splitToolbar,
        onBack = { controller.handleBack() },
        onForward = { controller.goForward() },
        // Your account, beside the tabs on the home page (not in private tabs or with Tor). With the bar at the
        // bottom it has the top corner of the page to itself (see HomePage).
        accountSlot = if (atTop && home && tab?.isPrivate != true && controller.tor.state != TorState.ON) { { AccountButton(controller) } } else null,
    )
}

@Composable
fun BottomBarContent(
    state: BarState,
    onAddress: () -> Unit,
    onShields: () -> Unit,
    onReload: () -> Unit,
    onEngine: (SearchEngine) -> Unit = {},
    onTabs: () -> Unit,
    onMenu: () -> Unit,
    atTop: Boolean = false,
    showNav: Boolean = false,
    onBack: () -> Unit = {},
    onForward: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") floating: Boolean = true,
    accountSlot: (@Composable () -> Unit)? = null,
    onBookmark: () -> Unit = {},
    onBookmarkHold: () -> Unit = {},
    menuDrag: MenuDrag? = null,
    /** What the tabs button does when it's held. */
    tabsHold: Modifier = Modifier,
    split: Boolean = false,
    onReader: () -> Unit = {},
    /** Sliding along the address goes to the next tab (true) or the one before; it says whether there was one. */
    onNeighbour: ((Boolean) -> Boolean)? = null,
) {
    val c = Cookies.colors
    // Three pieces of glass side by side: where you've been, where you are, and everything else.
    Row(
        Modifier.fillMaxWidth().barsPadding(navigation = !atTop).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showNav) GlassGroup(height = BarHeight) {
            RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, enabled = state.canBack, size = 42.dp, iconSize = 24.dp)
            RoundIconButton(Icons.AutoMirrored.Rounded.ArrowForward, "Forward", onForward, enabled = state.canForward, size = 42.dp, iconSize = 24.dp)
        }
        Row(
            Modifier
                .weight(1f)
                .height(BarHeight)
                .slidesToTabs(onNeighbour)
                .glass(RoundedCornerShape(50), fallback = c.raised, fallbackShadow = 8.dp)
                .tap(scaleTo = 0.985f, onClick = onAddress)
                .padding(start = 5.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
                // On the home page the left of the bar picks the search engine; on a site it's Shields.
                if (state.home && state.engine != null) EngineBadge(state.engine, onEngine)
                else ShieldBadge(count = state.blocked, on = state.shieldsOn, onClick = onShields)
                if (state.private) {
                    Text(
                        "Private", style = MaterialTheme.typography.labelSmall, color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(PrivateSlate).padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                if (state.tor) {
                    Text(
                        "Tor", style = MaterialTheme.typography.labelSmall, color = Color.White,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(TorPurple).padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                if (state.home) Text(
                    text = "Search or enter address",
                    style = MaterialTheme.typography.bodyLarge, color = c.textSecondary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 3.dp),
                ) else Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    if (state.secure) {
                        if (state.genuine) Icon(Icons.Rounded.VerifiedUser, "The site\u2019s own address, secure connection", tint = c.accentStrong, modifier = Modifier.size(15.dp))
                        else Icon(Icons.Rounded.Lock, "Secure connection", tint = c.textSecondary, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(5.dp))
                    }
                    if (state.insecure) {
                        Text("Not secure", style = MaterialTheme.typography.labelMedium, color = c.danger, maxLines = 1)
                        Spacer(Modifier.width(7.dp))
                    }
                    HostText(state.host, MaterialTheme.typography.bodyLarge, Modifier.weight(1f, fill = false))
                }
                AnimatedVisibility(state.readable, enter = fadeIn(tween(200)) + scaleIn(tween(240), initialScale = 0.5f), exit = fadeOut(tween(90))) {
                    RoundIconButton(Icons.Rounded.Reader, "Reading view", onReader, tint = c.accentStrong, size = 38.dp, iconSize = 20.dp)
                }
                if (!state.home && state.bookmarked != null) BookmarkStar(state.bookmarked, onBookmark, onBookmarkHold)
                if (!state.home) {
                    // Reload turns its arrow once as it starts; stop and reload swap with a quarter turn.
                    val spin = remember { androidx.compose.animation.core.Animatable(0f) }
                    val scope = rememberCoroutineScope()
                    val reduce = Cookies.reduceMotion
                    AnimatedContent(
                        state.loading,
                        transitionSpec = {
                            if (reduce) fadeIn(tween(90)) togetherWith fadeOut(tween(90))
                            else (fadeIn(tween(160)) + scaleIn(tween(200), initialScale = 0.6f)) togetherWith (fadeOut(tween(120)) + scaleOut(tween(160), targetScale = 0.6f))
                        },
                        label = "reload",
                    ) { loading ->
                        RoundIconButton(
                            if (loading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                            if (loading) "Stop" else "Reload",
                            {
                                if (!loading && !reduce) scope.launch {
                                    spin.snapTo(0f)
                                    spin.animateTo(360f, tween(520, easing = FastOutSlowInEasing))
                                }
                                onReload()
                            },
                            modifier = Modifier.graphicsLayer { rotationZ = if (loading) 0f else spin.value },
                            tint = c.textSecondary, size = 40.dp, iconSize = 20.dp,
                        )
                    }
                }
            }
        if (!split) GlassGroup(height = BarHeight) {
            accountSlot?.invoke()
            Box(tabsHold) { TabsButton(state.tabCount, onTabs, size = 42.dp) }
            Box(Modifier.opensMenuByDragging(menuDrag, open = onMenu)) { RoundIconButton(Icons.Rounded.MoreVert, "Menu", onMenu, size = 42.dp, iconSize = 23.dp) }
        } else accountSlot?.let { slot -> GlassGroup(height = BarHeight) { slot() } }
    }
}

/**
 * A finger that slides along the address goes to the tab beside this one, as sliding along the bottom of the phone goes to
 * the app beside. The bar follows the finger a little, and comes back.
 */
@Composable
private fun Modifier.slidesToTabs(go: ((Boolean) -> Boolean)?): Modifier {
    if (go == null) return this
    val scope = rememberCoroutineScope()
    val buzzer = LocalBuzzer.current
    val at = remember { androidx.compose.animation.core.Animatable(0f) }
    val now by androidx.compose.runtime.rememberUpdatedState(go)
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    return this.pointerInput(Unit) {
        var moved = 0f
        val far = 56.dp.toPx()
        fun back() { scope.launch { at.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 480f)) } }
        detectHorizontalDragGestures(
            onDragStart = { moved = 0f },
            onDragCancel = { back() },
            onDragEnd = {
                val forward = (moved < 0) != rtl
                if (kotlin.math.abs(moved) > far) {
                    if (now(forward)) { buzzer.buzz(Buzz.SEGMENT); scope.launch { at.snapTo(if (moved < 0) far * 0.8f else -far * 0.8f); at.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 420f)) } } else back()
                } else back()
            },
        ) { change, by ->
            change.consume()
            moved += by
            scope.launch { at.snapTo((moved * 0.4f).coerceIn(-far, far)) }
        }
    }.graphicsLayer { translationX = at.value }
}

/** How tall the bar's pieces of glass are. */
internal val BarHeight = 50.dp

/**
 * Bookmark the page in one tap, right in the address bar (no menu to open): the star fills with a
 * little pop and the phone's on or off feedback. Touch and hold to rename the bookmark.
 */
@Composable
private fun BookmarkStar(on: Boolean, onToggle: () -> Unit, onHold: () -> Unit) {
    val c = Cookies.colors
    val reduce = Cookies.reduceMotion
    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
    var was by remember { mutableStateOf(on) }
    LaunchedEffect(on) {
        if (on == was) return@LaunchedEffect
        was = on
        if (on && !reduce) {
            pop.snapTo(0.55f)
            pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.32f, stiffness = 520f))
        }
    }
    val tint by androidx.compose.animation.animateColorAsState(if (on) c.accent else c.textSecondary, tween(200), label = "star")
    Box(
        Modifier.size(40.dp).clip(CircleShape)
            .tap(onClickLabel = if (on) "Remove bookmark" else "Bookmark this page", buzz = if (on) Buzz.TOGGLE_OFF else Buzz.TOGGLE_ON,
                scaleTo = 0.86f, onLongClick = onHold, onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (on) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (on) "Bookmarked" else "Bookmark",
            tint = tint, modifier = Modifier.size(21.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
        )
    }
}

/** The search engine's mark and a small arrow; tapping it lists the engines to choose from. */
@Composable
private fun EngineBadge(engine: SearchEngine, onPick: (SearchEngine) -> Unit) {
    val c = Cookies.colors
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).tap { open = true }.padding(start = 7.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EngineMark(engine, 22.dp)
            Icon(Icons.Rounded.ArrowDropDown, "Choose search engine", tint = c.textTertiary, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(
            expanded = open, onDismissRequest = { open = false },
            modifier = Modifier.widthIn(min = 240.dp, max = 320.dp).heightIn(max = 520.dp),
        ) {
            @Composable
            fun header(text: String, top: Dp) = Text(
                text, style = MaterialTheme.typography.titleSmall, color = c.textSecondary,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = top, bottom = 4.dp),
            )
            @Composable
            fun row(e: SearchEngine) = DropdownMenuItem(
                text = {
                    Column {
                        Text(e.label, style = MaterialTheme.typography.bodyLarge, color = c.text)
                        if (e.about.isNotEmpty()) Text(e.about, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                },
                leadingIcon = { EngineMark(e, 24.dp) },
                trailingIcon = { if (e == engine) Icon(Icons.Rounded.Check, "Selected", tint = c.accentStrong, modifier = Modifier.size(20.dp)) },
                onClick = tapped(Buzz.TICK) { open = false; if (e != engine) onPick(e) },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = if (e.about.isNotEmpty()) 6.dp else 0.dp),
            )
            header("Search with", 6.dp)
            SearchEngine.choices.filter { !it.deep }.forEach { row(it) }
            HorizontalDivider(Modifier.padding(vertical = 6.dp, horizontal = 16.dp), color = c.border)
            header("Find what others miss", 2.dp)
            SearchEngine.choices.filter { it.deep }.forEach { row(it) }
        }
    }
}

/** A search engine's own logo, bundled in the app (nothing is fetched to show it). [says] null: what it's in says it. */
@Composable
fun EngineMark(engine: SearchEngine, size: Dp, says: String? = engine.label) {
    val res = when (engine) {
        SearchEngine.DUCKDUCKGO -> app.cookies.browser.R.drawable.engine_duckduckgo
        SearchEngine.BRAVE -> app.cookies.browser.R.drawable.engine_brave
        SearchEngine.STARTPAGE -> app.cookies.browser.R.drawable.engine_startpage
        SearchEngine.ECOSIA -> app.cookies.browser.R.drawable.engine_ecosia
        SearchEngine.GOOGLE -> app.cookies.browser.R.drawable.engine_google
        SearchEngine.BING -> app.cookies.browser.R.drawable.engine_bing
        SearchEngine.YANDEX -> app.cookies.browser.R.drawable.engine_yandex
        SearchEngine.YOUTUBE -> app.cookies.browser.R.drawable.engine_youtube
        SearchEngine.AHMIA -> app.cookies.browser.R.drawable.engine_ahmia
        SearchEngine.ARCHIVE -> app.cookies.browser.R.drawable.engine_archive
        SearchEngine.MARGINALIA -> app.cookies.browser.R.drawable.engine_marginalia
    }
    androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(res), says,
        modifier = Modifier.size(size),
    )
}

@Composable
private fun ShieldBadge(count: Int, on: Boolean, onClick: () -> Unit) {
    val c = Cookies.colors
    Row(
        Modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).tap(onClick = onClick).padding(start = 9.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The shield warms up as more ads and trackers are caught on the page:
        // grey (none yet), green, yellow, orange, then red for a page full of them.
        val tier = when {
            !on || count <= 0 -> 0
            count < 10 -> 1
            count < 25 -> 2
            count < 50 -> 3
            else -> 4
        }
        val target = when (tier) {
            1 -> Color(0xFF2E9E5B)
            2 -> Color(0xFFE0A800)
            3 -> Color(0xFFF07A1A)
            4 -> Color(0xFFE53935)
            else -> if (on) c.accent else c.textTertiary
        }
        val countTint by animateColorAsState(target, tween(700), label = "countTint")
        ShieldIcon(on, tier, target)
        AnimatedVisibility(
            visible = count > 0,
            enter = scaleIn(spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)) + fadeIn(),
            exit = scaleOut() + fadeOut(),
        ) {
            AnimatedContent(count, transitionSpec = {
                (slideInVertically { -it } + fadeIn(tween(160))) togetherWith (slideOutVertically { it } + fadeOut(tween(120)))
            }, label = "count") { n ->
                Text(
                    if (n > 999) "999+" else n.toString(),
                    style = MaterialTheme.typography.labelMedium, color = if (tier > 0) countTint else c.accentStrong,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun TabsButton(count: Int, onClick: () -> Unit, size: Dp = 44.dp) {
    val c = Cookies.colors
    // A new tab makes the square swell a little while the number rolls up; closing one rolls it down.
    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
    var last by remember { mutableStateOf(count) }
    val reduce = Cookies.reduceMotion
    LaunchedEffect(count) {
        if (count != last && !reduce) {
            pop.snapTo(if (count > last) 1.22f else 0.86f)
            pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 520f))
        }
        last = count
    }
    Box(Modifier.size(size).clip(CircleShape).tap(onClickLabel = "Tabs", onClick = onClick), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(22.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }.border(1.8.dp, c.text, RoundedCornerShape(7.dp)),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                count,
                transitionSpec = {
                    if (reduce) fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                    else if (targetState > initialState) (slideInVertically { it } + fadeIn(tween(140))) togetherWith (slideOutVertically { -it } + fadeOut(tween(100)))
                    else (slideInVertically { -it } + fadeIn(tween(140))) togetherWith (slideOutVertically { it } + fadeOut(tween(100)))
                },
                label = "tabCount",
            ) { n ->
                Text(if (n > 99) ":)" else n.toString(), style = MaterialTheme.typography.labelSmall, color = c.text, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun MediaPill(label: String, visible: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val c = Cookies.colors
    AnimatedVisibility(
        visible = visible, modifier = modifier,
        enter = scaleIn(spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.6f) + fadeIn(tween(160)),
        exit = scaleOut(targetScale = 0.8f) + fadeOut(tween(140)),
    ) {
        Row(
            Modifier
                .glass(RoundedCornerShape(50), fallback = c.raised, fallbackShadow = 8.dp)
                .pressable(onClick)
                .padding(start = 10.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(28.dp).filled(CircleShape, c.mark), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Download, null, tint = c.onMark, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = c.text)
        }
    }
}

@Composable
internal fun ErrorPage(
    error: PageError, torProgress: Int?, retrying: Boolean = false, onInstead: () -> Unit = {},
    onWarning: (app.cookies.browser.security.SafetyGuard.Answer) -> Unit = {}, onPlay: (() -> Unit)? = null, onRetry: () -> Unit,
) {
    if (error.warning != null) { WarningPage(error, error.warning, onWarning); return }
    val c = Cookies.colors
    Column(
        Modifier.fillMaxSize().ground().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // The cookie, with a small badge saying what's wrong.
        Box(Modifier.size(124.dp)) {
            CookieMark(108.dp, Modifier.align(Alignment.TopStart))
            Box(
                Modifier.align(Alignment.BottomEnd).size(42.dp).clip(CircleShape).background(c.raised).glassEdge(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    when { error.waitingForTor -> OnionIcon; error.canRetry -> Icons.Rounded.CloudOff; else -> Icons.Rounded.Lock },
                    null, tint = if (error.waitingForTor) TorPurple else c.textSecondary, modifier = Modifier.size(22.dp),
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(error.title, style = MaterialTheme.typography.headlineSmall, color = c.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(error.detail, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(UrlUtils.displayHost(error.url), style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
        if (error.autoRetry && torProgress == null) {
            // Cookies tries the page again by itself (see AutoReload): say so, and show when it's trying.
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.animation.AnimatedVisibility(retrying, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                    androidx.compose.material3.CircularProgressIndicator(
                        Modifier.padding(end = 8.dp).size(14.dp), color = c.accentStrong, strokeWidth = 2.dp, trackColor = c.surface,
                    )
                }
                Text(
                    when {
                        retrying -> "Trying again\u2026"
                        error.offline -> "Waiting for a connection"
                        else -> "Cookies will try again by itself"
                    },
                    style = MaterialTheme.typography.labelMedium, color = c.textSecondary,
                )
            }
        }
        if (torProgress != null) {
            Spacer(Modifier.height(24.dp))
            LinearProgressIndicator(
                progress = { torProgress / 100f },
                modifier = Modifier.width(200.dp).height(6.dp).clip(RoundedCornerShape(50)),
                color = TorPurple, trackColor = c.surface,
            )
            Spacer(Modifier.height(8.dp))
            Text("$torProgress%", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
        } else if (error.instead != null) {
            Spacer(Modifier.height(24.dp))
            AccentPill(error.instead.first, onInstead, icon = Icons.Rounded.Search)
            Spacer(Modifier.height(6.dp))
            Text(
                error.actionLabel, style = MaterialTheme.typography.labelLarge, color = c.textSecondary,
                modifier = Modifier.clip(RoundedCornerShape(50)).tap(onClick = onRetry).padding(horizontal = 18.dp, vertical = 12.dp),
            )
        } else if (error.canRetry) {
            Spacer(Modifier.height(24.dp))
            AccentPill(error.actionLabel, onRetry, icon = if (error.waitingForTor) OnionIcon else Icons.Rounded.Refresh)
        }
        if (error.offline && onPlay != null) {
            Spacer(Modifier.height(12.dp))
            QuietPill("Play while you wait", onPlay, icon = Icons.Rounded.Game)
        }
    }
}

/**
 * Cookies stopped before a page opened: what's wrong, in plain words, and the safe way out as the big
 * button. Opening it anyway, where that's allowed, is a small line of text at the bottom.
 */
@Composable
private fun WarningPage(error: PageError, w: app.cookies.browser.browser.SiteWarning, answer: (app.cookies.browser.security.SafetyGuard.Answer) -> Unit) {
    val c = Cookies.colors
    val real = w.real?.let(UrlUtils::displayHost)
    @Composable fun Quiet(text: String, color: Color, a: app.cookies.browser.security.SafetyGuard.Answer) = Text(
        text, style = MaterialTheme.typography.labelLarge, color = color,
        modifier = Modifier.clip(RoundedCornerShape(50)).tap(onClick = { answer(a) }).padding(horizontal = 18.dp, vertical = 12.dp),
    )
    Column(
        Modifier.fillMaxSize().ground().verticalScroll(rememberScrollState()).padding(horizontal = 30.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(68.dp).clip(CircleShape).background(c.danger.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.GppMaybe, null, tint = c.danger, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(error.title, style = MaterialTheme.typography.headlineSmall, color = c.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        // The whole address: what comes last says whose it is.
        val host = UrlUtils.host(error.url)
        val site = UrlUtils.site(host)
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                append(host.removeSuffix(site))
                pushStyle(androidx.compose.ui.text.SpanStyle(color = c.danger, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)); append(site); pop()
            },
            style = MaterialTheme.typography.bodyLarge, color = c.textSecondary, textAlign = TextAlign.Center,
            modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(c.surface).padding(horizontal = 16.dp, vertical = 9.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text(error.detail, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(26.dp))
        if (real != null) {
            AccentPill("Go to $real", { answer(app.cookies.browser.security.SafetyGuard.Answer.REAL) }, icon = Icons.Rounded.VerifiedUser)
            Spacer(Modifier.height(6.dp))
            Quiet("Go back", c.text, app.cookies.browser.security.SafetyGuard.Answer.BACK)
        } else AccentPill("Go back", { answer(app.cookies.browser.security.SafetyGuard.Answer.BACK) }, icon = Icons.AutoMirrored.Rounded.ArrowBack)
        if (w.retry) { Spacer(Modifier.height(6.dp)); Quiet("Try again", c.text, app.cookies.browser.security.SafetyGuard.Answer.RETRY) }
        if (w.proceed != null) { Spacer(Modifier.height(10.dp)); Quiet(w.proceed, c.textTertiary, app.cookies.browser.security.SafetyGuard.Answer.PROCEED) }
    }
}

/**
 * A site's address, whose it is always in sight. The end of an address says that, and a long one used to
 * lose just its end: "paypal.com.account.example" showed as "paypal.com.acc\u2026". Now the start gives way,
 * and the site's own name stands out from what's in front of it.
 */
@Composable
internal fun HostText(host: String, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier) {
    val c = Cookies.colors
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        val room = constraints.maxWidth
        val (shown, used) = remember(host, room, style) {
            fun fits(t: String, s: androidx.compose.ui.text.TextStyle) = measurer.measure(t, s, maxLines = 1, softWrap = false).size.width <= room
            val small = style.copy(fontSize = style.fontSize * 0.84f)
            when {
                room <= 0 || fits(host, style) -> host to style
                fits(host, small) -> host to small
                else -> {
                    // The longest end that fits.
                    var lo = 1; var hi = host.length - 1
                    while (lo < hi) { val m = (lo + hi + 1) / 2; if (fits("\u2026" + host.takeLast(m), small)) lo = m else hi = m - 1 }
                    "\u2026" + host.takeLast(lo) to small
                }
            }
        }
        val site = remember(host) { if (UrlUtils.host("https://$host/").isEmpty()) host else UrlUtils.site(host) }
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                val before = if (shown.length > site.length && shown.endsWith(site)) shown.length - site.length else 0
                if (before > 0) { pushStyle(androidx.compose.ui.text.SpanStyle(color = c.textTertiary)); append(shown.take(before)); pop() }
                append(shown.drop(before))
            },
            style = used, color = c.text, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
        )
    }
}

/** Tor's own purple, used wherever Cookies shows that Tor is in use. */
val TorPurple = Color(0xFF7D4698)

/** The colour that marks a private tab. */
val PrivateSlate = Color(0xFF4A4F63)

/**
 * The Shields icon in the address bar. When its colour changes, the new colour rises up through
 * the shield like liquid filling it, with a soft wave at its surface, and a glow of the new colour
 * swells behind it and settles. With Liquid glass on, the shield also gets a glassy shine and sits
 * in a small tinted glass bubble.
 */
@Composable
internal fun ShieldIcon(on: Boolean, tier: Int, target: Color) {
    val glass = LocalGlassOn.current
    val icon = if (on) Icons.Rounded.Shield else Icons.Rounded.RemoveModerator
    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    val fill = remember { androidx.compose.animation.core.Animatable(1f) }
    val glow = remember { androidx.compose.animation.core.Animatable(if (tier > 0) 0.22f else 0f) }
    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(target) {
        if (target == to) { fill.snapTo(1f); return@LaunchedEffect }
        // Start from whatever is showing right now, even mid-fill.
        from = androidx.compose.ui.graphics.lerp(from, to, fill.value.coerceIn(0f, 1f))
        to = target
        fill.snapTo(0f)
        kotlinx.coroutines.coroutineScope {
            launch { fill.animateTo(1f, tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
            launch {
                if (tier > 0) {
                    glow.animateTo(0.6f, tween(260))
                    glow.animateTo(0.22f, tween(900))
                } else glow.animateTo(0f, tween(400))
            }
            launch {
                if (tier > 0) {
                    pop.animateTo(1.22f, tween(160))
                    pop.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow))
                }
            }
        }
    }
    // A page full of trackers: the glow breathes three times, then rests. (Breathing for as long as the
    // page was open redrew the whole window, the page included, every frame: slower pages, more battery.)
    val breath = remember { androidx.compose.animation.core.Animatable(0f) }
    val heavy = tier >= 3
    val still = Cookies.reduceMotion
    androidx.compose.runtime.LaunchedEffect(heavy) {
        if (!heavy || still) { breath.snapTo(0f); return@LaunchedEffect }
        repeat(3) { breath.animateTo(1f, tween(1400)); breath.animateTo(0f, tween(1400)) }
    }
    // The liquid's surface waves only while it is rising.
    val wave = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(to) {
        while (kotlinx.coroutines.currentCoroutineContext().isActive && fill.value < 1f) { wave.snapTo(0f); wave.animateTo(1f, tween(600, easing = androidx.compose.animation.core.LinearEasing)) }
    }
    val glowColor = to
    Box(
        Modifier.size(30.dp).drawBehind {
            val g = glow.value + if (tier >= 3) 0.12f * breath.value else 0f
            if (g > 0.01f) {
                drawCircle(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        listOf(glowColor.copy(alpha = g), glowColor.copy(alpha = 0f)), center, size.minDimension / 2,
                    ),
                )
            }
            if (glass && tier > 0) {
                // A small glass bubble: tinted body, bright rim along the top.
                val r = size.minDimension / 2 - 1.dp.toPx()
                drawCircle(glowColor.copy(alpha = 0.10f), r)
                drawCircle(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.7f), Color.White.copy(alpha = 0.05f), glowColor.copy(alpha = 0.35f)),
                    ),
                    r, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()),
                )
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        val iconMod = Modifier.size(20.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }
        Box(iconMod) {
            Icon(icon, if (on) "Shields up" else "Shields down", tint = from, modifier = Modifier.matchParentSize())
            // The new colour, shown only below a rising, gently waving surface.
            Icon(
                icon, null, tint = to,
                modifier = Modifier.matchParentSize()
                    .drawWithContent {
                        val f = fill.value.coerceIn(0f, 1f)
                        if (f >= 1f) { drawContent(); return@drawWithContent }
                        val level = size.height * (1f - f)
                        val amp = size.height * 0.08f * (1f - f) * f * 4f
                        val path = androidx.compose.ui.graphics.Path().apply {
                            moveTo(0f, level)
                            val steps = 12
                            for (i in 0..steps) {
                                val x = size.width * i / steps
                                val y = level + amp * kotlin.math.sin((i.toFloat() / steps + wave.value) * 2f * Math.PI.toFloat())
                                lineTo(x, y)
                            }
                            lineTo(size.width, size.height); lineTo(0f, size.height); close()
                        }
                        // Only what's under the surface. (Drawn whole first and cut afterwards, it was all there at once: the cut never reached what's above.)
                        clipPath(path) { this@drawWithContent.drawContent() }
                    },
            )
            if (glass) {
                // Glassy shine across the top of the shield.
                Icon(
                    icon, null, tint = Color.White,
                    modifier = Modifier.matchParentSize()
                        .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                androidx.compose.ui.graphics.Brush.linearGradient(
                                    0f to Color.Black.copy(alpha = 0.55f), 0.45f to Color.Black.copy(alpha = 0.12f), 0.6f to Color.Transparent,
                                    start = androidx.compose.ui.geometry.Offset.Zero,
                                    end = androidx.compose.ui.geometry.Offset(size.width, size.height),
                                ),
                                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                            )
                        },
                )
            }
        }
    }
}
