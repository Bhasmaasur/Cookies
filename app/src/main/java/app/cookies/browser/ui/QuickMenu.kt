package app.cookies.browser.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.NavButton
import app.cookies.browser.Screen
import app.cookies.browser.Sheet
import app.cookies.browser.ui.icons.Icons
import app.cookies.browser.ui.theme.Cookies

private val QuickWidth = 236.dp

/**
 * One of the buttons at the bottom, held: the phone gives a tap, the button lifts, and a few things that go with it
 * appear above. Slide onto one and let go, or let go and tap, as with the menu (see [MenuDrag]).
 */
@Composable
internal fun Modifier.offersMore(controller: BrowserController, button: NavButton): Modifier {
    val me = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val open = {
        controller.quickAnchor = me[0]?.takeIf { it.isAttached }?.boundsInRoot() ?: controller.quickAnchor
        controller.sheet = Sheet.Quick(button)
    }
    val on = controller.sheet == Sheet.Quick(button)
    val lift by animateFloatAsState(
        if (on) 1f else 0f, if (Cookies.reduceMotion) tween(0) else spring(dampingRatio = 0.5f, stiffness = 520f), label = "held",
    )
    val light = Cookies.colors.fillStrong
    return this
        .onGloballyPositioned { me[0] = it }
        .semantics { onLongClick("More for this button") { open(); true } }
        .opensMenuByDragging(controller.quickDrag, held = true, open = open)
        .graphicsLayer { scaleX = 1f + 0.12f * lift; scaleY = 1f + 0.12f * lift }
        .drawBehind { if (lift > 0f) drawCircle(light, radius = size.minDimension / 2f * lift.coerceIn(0f, 1f), alpha = lift.coerceIn(0f, 1f)) }
}

/** What the held button offers, on a piece of glass that grows out of it. */
@Composable
fun QuickMenu(controller: BrowserController) {
    val open = controller.sheet as? Sheet.Quick
    var shown by remember { mutableStateOf<Sheet.Quick?>(null) }
    if (open != null) shown = open
    val close = { if (controller.sheet is Sheet.Quick) controller.sheet = null }
    if (open != null) BackHandler(onBack = close)
    val drag = controller.quickDrag
    SideEffect { drag.dismiss = close }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (open != null) Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null, onClick = close))
        val now = shown ?: return@BoxWithConstraints
        val at = with(LocalDensity.current) { controller.quickAnchor.let { r -> androidx.compose.ui.unit.DpRect(r.left.toDp(), r.top.toDp(), r.right.toDp(), r.bottom.toDp()) } }
        val middle = (at.left + at.right) / 2
        val left = (middle - QuickWidth / 2).coerceIn(12.dp, (maxWidth - QuickWidth - 12.dp).coerceAtLeast(12.dp))
        // Above a button in the lower half of the screen, below one in the upper.
        val above = at.top > maxHeight / 2
        val out = TransformOrigin(((middle - left) / QuickWidth).coerceIn(0f, 1f), if (above) 1f else 0f)
        AnimatedVisibility(
            visible = open != null,
            modifier = Modifier.align(if (above) Alignment.BottomStart else Alignment.TopStart)
                .padding(start = left, bottom = if (above) (maxHeight - at.top + 12.dp).coerceAtLeast(0.dp) else 0.dp, top = if (above) 0.dp else at.bottom + 12.dp),
            enter = scaleIn(spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.5f, transformOrigin = out) + fadeIn(tween(110)),
            exit = scaleOut(tween(120), targetScale = 0.86f, transformOrigin = out) + fadeOut(tween(110)),
        ) {
            CompositionLocalProvider(LocalMenuDrag provides drag) {
                MenuPane(drag, fromTop = !above, width = QuickWidth) { QuickItems(controller, now.button, close) }
            }
        }
    }
}

/** [now] while it's [open]; what it was last while it closes: a menu's rows don't change as it fades away. */
@Composable
internal fun <T> asLastOpen(open: Boolean, now: T): T {
    val last = remember { arrayOf<Any?>(now) }
    if (open) last[0] = now
    @Suppress("UNCHECKED_CAST")
    return last[0] as T
}

@Composable
private fun QuickItems(controller: BrowserController, button: NavButton, close: () -> Unit) {
    val open = controller.sheet is Sheet.Quick
    val tab = asLastOpen(open, controller.current)
    val onPage = asLastOpen(open, tab != null && !tab.showingHome)
    val several = asLastOpen(open, controller.tabs.size > 1)
    when (button) {
        NavButton.HOME -> {
            if (onPage) MenuRow(Icons.Rounded.KeyboardArrowUp, "Top of the page") { close(); controller.toTop() }
            MenuRow(Icons.Rounded.Add, "Home in a new tab") { close(); controller.openNewTab() }
            MenuRow(Icons.Rounded.Palette, "Customize") { close(); controller.open(Screen.CUSTOMIZE) }
        }
        NavButton.BOOKMARKS -> {
            val marked = asLastOpen(open, onPage && controller.bookmarks.isBookmarked(tab!!.url))
            if (onPage) MenuRow(if (marked) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (marked) "Remove bookmark" else "Bookmark this page") { close(); controller.toggleBookmark() }
            MenuRow(Icons.Rounded.History, "History") { close(); controller.open(Screen.HISTORY) }
            MenuRow(Icons.Rounded.Download, "Downloads") { close(); controller.open(Screen.DOWNLOADS) }
        }
        NavButton.SEARCH -> {
            // Asked once, when it opens: a row that comes and goes under a finger isn't kind.
            val paste = remember { controller.canPaste() }
            if (paste) MenuRow(Icons.Rounded.ContentCopy, "Paste and go") { close(); controller.pasteAndGo() }
            if (onPage) MenuRow(Icons.Rounded.FindInPage, "Find in page") { close(); controller.openFind() }
            MenuRow(Icons.Rounded.ManageSearch, "Search settings") { close(); controller.open(Screen.SEARCH_SETTINGS) }
        }
        NavButton.TABS -> {
            MenuRow(Icons.Rounded.Add, "New tab") { close(); controller.openNewTab() }
            if (controller.privateTabsSupported) MenuRow(Icons.Rounded.VisibilityOff, "New private tab") { close(); controller.openPrivateTab() }
            if (asLastOpen(open, controller.closedPages.isNotEmpty())) MenuRow(Icons.Rounded.Restore, "Closed tabs") { controller.sheet = Sheet.ClosedTabs }
            if (tab != null && (onPage || several)) MenuRow(Icons.Rounded.Close, "Close this tab", tint = Cookies.colors.danger) { close(); controller.closeTab(tab, undoable = true) }
        }
    }
}
