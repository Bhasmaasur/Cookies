package app.cookies.browser.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.browser.BrowserTab
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.ui.theme.Cookies
import kotlin.math.roundToInt

/**
 * A window a site opened over its page, most often "Continue with Google": it slides up over the
 * page, says whose page it is and which site asked for it, and slides away when it's done. Pull its
 * top down, tap ×, or go Back to leave it.
 */
@Composable
fun SiteWindow(controller: BrowserController) {
    val now = controller.window
    // On its way out it keeps showing what it showed.
    var last by remember { mutableStateOf<BrowserTab?>(null) }
    LaunchedEffect(now) { if (now != null) last = now }
    val reduce = Cookies.reduceMotion
    // Starts away, so the first window slides in like any other.
    val dimmed = remember { MutableTransitionState(false) }.apply { targetState = now != null }
    val there = remember { MutableTransitionState(false) }.apply { targetState = now != null }
    AnimatedVisibility(dimmed, enter = fadeIn(tween(200)), exit = fadeOut(tween(220))) {
        // The page behind is out of reach until the window is gone.
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
                .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
        )
    }
    AnimatedVisibility(
        there,
        enter = if (reduce) fadeIn(tween(120)) else slideInVertically(spring(dampingRatio = 0.9f, stiffness = 420f)) { it },
        exit = if (reduce) fadeOut(tween(120)) else slideOutVertically(tween(240)) { it },
    ) { (now ?: last)?.let { w -> WindowCard(controller, w, here = now === w) } }
}

/** The app's own colour where a new page is about to be, until it has drawn something: not a white flash. */
@Composable
internal fun PageCover(shown: Boolean, turning: Boolean = false) {
    val c = Cookies.colors
    AnimatedVisibility(shown, enter = EnterTransition.None, exit = fadeOut(tween(180))) {
        Box(Modifier.fillMaxSize().background(c.background), contentAlignment = Alignment.Center) {
            if (turning) CircularProgressIndicator(
                Modifier.size(28.dp).semantics { contentDescription = "Loading" },
                color = c.accentStrong, trackColor = c.surface, strokeWidth = 2.5.dp,
            )
        }
    }
}

@Composable
private fun WindowCard(controller: BrowserController, w: BrowserTab, here: Boolean) {
    val c = Cookies.colors
    val density = LocalDensity.current
    // Pulled down by its top: it follows the finger, and goes if you let go far enough down (or flick).
    var pulled by remember(w) { mutableFloatStateOf(0f) }
    val away = with(density) { 140.dp.toPx() }
    val passwordBar = passwordBarShowing(controller)
    Column(
        Modifier
            .fillMaxSize()
            .offset { IntOffset(0, pulled.roundToInt()) }
            .barsPadding(status = true)
            .padding(top = 18.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                // Its edge shows against a page as dark as itself: a pixel of the border's colour on top.
                .background(c.border).padding(top = 1.dp)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(c.sheet)
                .draggable(
                    rememberDraggableState { d -> pulled = (pulled + d).coerceAtLeast(0f) },
                    Orientation.Vertical,
                    onDragStopped = { v ->
                        if (here && (pulled > away || v > 1600f && pulled > away / 6)) controller.closeTab(w)
                        else animate(pulled, 0f, v, spring(dampingRatio = 0.8f, stiffness = 400f)) { x, _ -> pulled = x.coerceAtLeast(0f) }
                    },
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(7.dp))
            Box(Modifier.size(34.dp, 4.dp).clip(CircleShape).background(c.border))
            Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(Icons.Rounded.Close, "Close this window", { controller.closeTab(w) })
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    // Whose page it is, always: a window that only looks like Google's shows here.
                    val secure = UrlUtils.isHttps(w.url)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (w.url.startsWith("http")) Icon(
                            if (secure) Icons.Rounded.Lock else Icons.Rounded.LockOpen, if (secure) "Secure" else "Not secure",
                            tint = if (secure) c.textSecondary else c.danger, modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            ownerOf(w.url).ifEmpty { "Opening\u2026" }, style = MaterialTheme.typography.titleSmall,
                            color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val asked = remember(w) { if (w.forAccount) null else controller.current?.url?.let(UrlUtils::displayHost)?.takeIf { it.isNotEmpty() } }
                    if (asked != null) Text("Opened by $asked", style = MaterialTheme.typography.labelSmall, color = c.textTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                RoundIconButton(Icons.AutoMirrored.Rounded.OpenInNew, "Open as a tab", { controller.windowToTab() }, tint = c.textSecondary, iconSize = 19.dp)
            }
            Hairline()
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().background(c.background)
                .barsPadding(navigation = true, ime = true, imeAtOnce = true)
                .padding(bottom = if (passwordBar) PasswordBarHeight else 0.dp),
        ) {
            // Pulling down doesn't reload it: that would lose what the page behind is waiting for.
            WebPage(w, controller, here = here, reloads = false)
            PageCover(shown = !w.painted && w.error == null && w.progress < 0.7f, turning = true)
            w.error?.let { ErrorPage(it, null, retrying = w.retrying, onWarning = { a -> controller.safety.answer(w, a) }, onRetry = { controller.retry(w) }) }
            ProgressLine(w, Modifier.align(Alignment.TopCenter))
        }
    }
}

/** The site's name for the window's top. A long one loses its start, never its end: the end says whose it is. */
internal fun ownerOf(url: String): String = UrlUtils.displayHost(url).let { if (it.length > 30) "\u2026" + it.takeLast(29) else it }
