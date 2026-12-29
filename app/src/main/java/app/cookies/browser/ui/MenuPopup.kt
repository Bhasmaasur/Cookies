package app.cookies.browser.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import app.cookies.browser.ui.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.Screen
import app.cookies.browser.Sheet
import app.cookies.browser.tor.TorState
import app.cookies.browser.ui.theme.Cookies
import kotlin.math.exp
import app.cookies.browser.data.Settings

/**
 * The three-dot menu. On top what you do with a page most, below it everything else the page can do, as a grid of icons
 * that takes the room of two lines, and then the rest of the app as a list. Slide from ⋮ onto an item and let go to pick it
 * in one movement (see [MenuDrag]).
 */
@Composable
fun MenuPopup(controller: BrowserController) {
    val open = controller.sheet == Sheet.Menu
    val top = controller.settings.actionsAtTop
    val close = { if (controller.sheet == Sheet.Menu) controller.sheet = null }
    if (open) BackHandler(onBack = close)
    val drag = controller.menuDrag
    SideEffect { drag.dismiss = close }

    Box(Modifier.fillMaxSize()) {
        if (open) {
            // Tapping anywhere outside the menu closes it.
            Box(
                Modifier.fillMaxSize().clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = close,
                ),
            )
        }
        AnimatedVisibility(
            visible = open,
            modifier = Modifier
                .align(if (top) Alignment.TopEnd else Alignment.BottomEnd)
                .barsPadding(status = top, navigation = !top)
                .padding(top = 8.dp, bottom = 8.dp, end = 12.dp),
            enter = scaleIn(
                spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.62f,
                transformOrigin = TransformOrigin(1f, if (top) 0f else 1f),
            ) + fadeIn(tween(120)),
            exit = scaleOut(tween(120), targetScale = 0.92f, transformOrigin = TransformOrigin(1f, if (top) 0f else 1f)) + fadeOut(tween(110)),
        ) {
            // Slid open, the items are there at once, for the finger that's already on its way to one.
            val cascade = remember { !drag.active }
            CompositionLocalProvider(LocalMenuDrag provides drag) {
                if (cascade) StaggerScope(Unit) { MenuCard(controller, close) } else MenuCard(controller, close)
            }
        }
    }
}

@Composable
private fun MenuCard(controller: BrowserController, close: () -> Unit) {
    val c = Cookies.colors
    val open = controller.sheet == Sheet.Menu
    val tab = asLastOpen(open, controller.current)
    val onPage = asLastOpen(open, tab != null && !tab.showingHome)
    val marked = asLastOpen(open, onPage && controller.bookmarks.isBookmarked(tab!!.url))
    val tor = controller.tor
    val torOn = asLastOpen(open, controller.settings.useTor)
    val torDetail = when {
        !torOn -> "For .onion sites"
        tor.state == TorState.ON -> "Connected"
        tor.state == TorState.STARTING -> "Connecting\u2026 ${tor.progress}%"
        else -> "Couldn't connect"
    }
    MenuPane(controller.menuDrag, fromTop = controller.settings.actionsAtTop, width = 304.dp) {
        // Quick page actions, as in Chrome's top row.
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            QuickAction(Icons.AutoMirrored.Rounded.ArrowForward, "Forward", tab?.canGoForward == true) { controller.goForward(); close() }
            QuickAction(if (marked) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (marked) "Remove bookmark" else "Bookmark", onPage, active = marked) {
                controller.toggleBookmark(); close()
            }
            QuickAction(Icons.Rounded.ContentCopy, "Copy link", onPage) { tab?.let { controller.copy(it.url) }; close() }
            QuickAction(Icons.Rounded.Share, "Share", onPage) { controller.share(); close() }
            QuickAction(Icons.Rounded.Refresh, "Reload", onPage) { tab?.let { controller.retry(it) }; close() }
        }
        if (onPage) {
            val tools = controller.tools
            val desktop = asLastOpen(open, tab?.desktopMode == true)
            Column(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 6.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    MenuTile(Icons.Rounded.Reader, "Reader", Modifier.weight(1f)) { close(); tools.openReader() }
                    MenuTile(Icons.Rounded.Translate, "Translate", Modifier.weight(1f)) { controller.sheet = Sheet.Translate }
                    MenuTile(Icons.Rounded.FindInPage, "Find in page", Modifier.weight(1f)) { close(); controller.openFind() }
                    MenuTile(Icons.Rounded.DesktopWindows, "Desktop site", Modifier.weight(1f), on = desktop) { controller.toggleDesktop(); close() }
                }
                Row(Modifier.fillMaxWidth()) {
                    MenuTile(Icons.Rounded.PhotoLibrary, "Grabber", Modifier.weight(1f)) { close(); controller.openGrabber() }
                    MenuTile(Icons.Rounded.Pick, "Hide a part", Modifier.weight(1f)) { close(); tools.startPicking() }
                    MenuTile(Icons.Rounded.PictureAsPdf, "Save as PDF", Modifier.weight(1f)) { close(); controller.savePdf() }
                    MenuTile(Icons.Rounded.AddToHome, "Add to phone", Modifier.weight(1f)) { close(); tools.addToHomeScreen() }
                }
            }
        }
        Divider()
        val link = asLastOpen(open, tab?.url)
        val cleanLink = remember(link) { app.cookies.browser.browser.CleanLinks.alternative(link) }
        if (onPage && cleanLink != null) {
            MenuRow(Icons.Rounded.ContentCopy, "Copy clean link", detail = "Remove common tracking tags") {
                controller.copy(cleanLink)
                close()
            }
        }
        MenuRow(Icons.Rounded.Add, "New tab") { controller.openNewTab(); close() }
        if (controller.privateTabsSupported) {
            MenuRow(Icons.Rounded.VisibilityOff, "New private tab", detail = "No history, cookies wiped on close") { controller.openPrivateTab(); close() }
        }
        MenuRow(OnionIcon, "Tor", detail = torDetail, checked = torOn, tint = if (torOn) TorPurple else null) {
            controller.setTor(!torOn); close()
        }
        Divider()
        MenuRow(Icons.Rounded.History, "History") { close(); controller.open(Screen.HISTORY) }
        MenuRow(Icons.Rounded.Bookmarks, "Bookmarks") { close(); controller.open(Screen.BOOKMARKS) }
        MenuRow(Icons.Rounded.Key, "Passwords") { close(); controller.openPasswords() }
        MenuRow(Icons.Rounded.Download, "Downloads") { close(); controller.open(Screen.DOWNLOADS) }
        MenuRow(Icons.Rounded.AddLink, "Download from a link") { close(); controller.sheet = Sheet.AddDownload }
        Divider()
        MenuRow(Icons.Rounded.Palette, "Customize") { close(); controller.open(Screen.CUSTOMIZE) }
        MenuRow(Icons.Rounded.Settings, "Settings") { close(); controller.open(Screen.SETTINGS) }
    }
}

/**
 * A menu's piece of glass, for a finger that slides over it: a light glides from item to item under it, and a
 * menu taller than the screen moves along.
 */
@Composable
internal fun MenuPane(drag: MenuDrag, fromTop: Boolean, width: androidx.compose.ui.unit.Dp = 280.dp, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val c = Cookies.colors
    val reduce = Cookies.reduceMotion
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    // The light under the finger: it glides from item to item, and a little past each.
    val inside = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val light = remember { Animatable(Rect.Zero, Rect.VectorConverter) }
    val lit = drag.hovered
    val glow by animateFloatAsState(if (lit != null) 1f else 0f, tween(if (lit != null) 90 else 160), label = "menuLight")
    LaunchedEffect(lit) {
        val to = lit?.at?.takeIf { it.isAttached } ?: return@LaunchedEffect
        val from = inside[0]?.takeIf { it.isAttached } ?: return@LaunchedEffect
        val r = from.localBoundingBoxOf(to, clipBounds = false)
        if (glow == 0f || reduce) light.snapTo(r) else light.animateTo(r, spring(dampingRatio = 0.68f, stiffness = 900f))
    }
    // While the finger is down: a menu taller than the screen moves along when you get near its end.
    LaunchedEffect(drag.active) {
        if (!drag.active) return@LaunchedEffect
        val edge = with(density) { 52.dp.toPx() }
        var been = false // away from both ends since it opened: it opens with the finger at one
        var last = 0L
        while (true) {
            val t = withFrameNanos { it }
            val dt = if (last == 0L) 0f else ((t - last) / 1e9f).coerceAtMost(0.05f)
            last = t
            val b = drag.card?.takeIf { it.isAttached }?.boundsInRoot()
            if (b != null && drag.armed) {
                val toEnd = drag.finger.y - (b.bottom - edge)
                val toStart = (b.top + edge) - drag.finger.y
                if (toEnd <= 0f && toStart <= 0f) been = true
                val speed = with(density) { 620.dp.toPx() }
                if (been && toEnd > 0f && scroll.canScrollForward) scroll.dispatchRawDelta(speed * (toEnd / edge).coerceAtMost(1f) * dt)
                else if (been && toStart > 0f && scroll.canScrollBackward) scroll.dispatchRawDelta(-speed * (toStart / edge).coerceAtMost(1f) * dt)
            }
            drag.look()
        }
    }
    // Past its far end, the menu stretches a little after the finger.
    val beyond = if (fromTop) drag.beyond.coerceAtLeast(0f) else (-drag.beyond).coerceAtLeast(0f)
    val most = with(density) { 26.dp.toPx() }
    val stretch by animateFloatAsState(
        if (reduce) 0f else most * (1f - exp(-0.35f * beyond / most)), spring(dampingRatio = 0.5f, stiffness = 420f), label = "menuStretch",
    )
    val mark = c.text.copy(alpha = if (c.isDark) 0.13f else 0.08f)
    Column(
        Modifier
            .width(width)
            .onGloballyPositioned { drag.card = it }
            .graphicsLayer {
                if (stretch != 0f && size.height > 0f) {
                    scaleY = 1f + stretch / size.height
                    transformOrigin = TransformOrigin(0.5f, if (fromTop) 0f else 1f)
                }
            }
            .glass(
                RoundedCornerShape(32.dp), fallback = c.sheet, fallbackShadow = 18.dp,
                tint = glassTint(if (c.isDark) 0.28f else 0.20f), blur = 14.dp, refraction = 20.dp, bend = 44.dp,
            )
            // All of it when it fits: sliding to the last item shouldn't take scrolling.
            .heightIn(max = 860.dp)
            .elastic()
            .verticalScroll(scroll)
            .onGloballyPositioned { inside[0] = it }
            .drawBehind {
                if (glow <= 0f) return@drawBehind
                val r = light.value
                val row = r.width > 100.dp.toPx()
                val inset = if (row) 6.dp.toPx() else 3.dp.toPx()
                val tile = !row && r.height > r.width * 1.12f
                val s = Size((r.width - inset * 2).coerceAtLeast(0f), (r.height - (if (row || tile) 2.dp.toPx() else inset * 2)).coerceAtLeast(0f))
                val round = if (row || tile) 18.dp.toPx() else s.minDimension / 2f
                drawRoundRect(mark, Offset(r.left + inset, r.center.y - s.height / 2f), s, CornerRadius(round, round), alpha = glow)
            }
            .padding(vertical = 10.dp),
    ) {
        content()
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: String, enabled: Boolean, active: Boolean = false, onClick: () -> Unit) {
    val c = Cookies.colors
    val target = rememberMenuTarget(enabled, onClick)
    Box(
        Modifier.size(48.dp).menuTarget(target).appearIn().clip(RoundedCornerShape(50)).tap(enabled = enabled, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon, label, modifier = Modifier.size(22.dp).popUnderFinger(target),
            tint = when { active -> c.accentStrong; enabled -> c.text; else -> c.textTertiary.copy(alpha = 0.5f) },
        )
    }
}

/** One of the page's tools: its icon in a circle, its name below. [on]: it's in use now. */
@Composable
private fun MenuTile(icon: ImageVector, label: String, modifier: Modifier, on: Boolean = false, onClick: () -> Unit) {
    val c = Cookies.colors
    val target = rememberMenuTarget(true, onClick)
    Column(
        modifier.menuTarget(target).appearIn().clip(RoundedCornerShape(20.dp)).tap(scaleTo = 0.94f, onClick = onClick).padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.popUnderFinger(target).size(44.dp).then(if (on) Modifier.filled(RoundedCornerShape(50), c.mark) else Modifier.clip(RoundedCornerShape(50)).background(c.fill)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = if (on) c.onMark else c.text, modifier = Modifier.size(21.dp)) }
        Text(label, style = MaterialTheme.typography.labelSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
internal fun MenuRow(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    detail: String? = null,
    checked: Boolean? = null,
    tint: androidx.compose.ui.graphics.Color? = null,
    onClick: () -> Unit,
) {
    val c = Cookies.colors
    val target = rememberMenuTarget(enabled, onClick)
    Row(
        Modifier.fillMaxWidth().menuTarget(target).appearIn().tap(enabled = enabled, onClick = onClick, scaleTo = 1f).padding(start = 22.dp, end = 20.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint ?: if (enabled) c.text else c.textTertiary.copy(alpha = 0.5f), modifier = Modifier.size(21.dp).popUnderFinger(target))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = if (enabled) c.text else c.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (checked == true) Icon(Icons.Rounded.Check, null, tint = tint ?: c.accentStrong, modifier = Modifier.size(20.dp))
    }
}

/** An item's icon swells while the sliding finger is on it. */
@Composable
private fun Modifier.popUnderFinger(t: MenuDrag.Target): Modifier {
    val on = LocalMenuDrag.current?.hovered === t && !Cookies.reduceMotion
    val k by animateFloatAsState(if (on) 1.12f else 1f, spring(dampingRatio = 0.42f, stiffness = 620f), label = "menuIcon")
    return graphicsLayer { scaleX = k; scaleY = k }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp).height(0.7.dp).background(Cookies.colors.text.copy(alpha = 0.14f)))
}
