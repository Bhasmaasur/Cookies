package app.cookies.browser.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.cookies.browser.BrowserController
import app.cookies.browser.Screen
import app.cookies.browser.ui.icons.Icons
import app.cookies.browser.ui.theme.Cookies
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Where the bar goes, as the distance of its top from the top of the room. It stays where it is as long as it's in nobody's
 * way; else it takes the first place that's free: at the bottom, above what stays there on the page (the banners people want
 * to hide), at the top, below what stays there. [frame]: what's picked. All in pixels of the same room.
 */
internal fun pickBarPlace(now: Int?, bar: Int, gap: Int, room: IntRange, stuckTop: Int, stuckBottom: Int, frame: IntRange?): Int {
    val highest = room.first + gap
    val lowest = max(highest, room.last - bar - gap)
    fun shared(y: Int, a: Int, b: Int) = max(0, min(y + bar, b) - max(y, a))
    // What stays on the page counts double: it's small, and it's what people come to hide.
    fun inTheWay(y: Int): Int = 2 * (shared(y, Int.MIN_VALUE / 2, stuckTop) + shared(y, stuckBottom, Int.MAX_VALUE / 2)) + (frame?.let { shared(y, it.first - gap, it.last + gap) } ?: 0)
    val places = listOfNotNull(now, lowest, stuckBottom - bar - gap, highest, stuckTop + gap).filter { it in highest..lowest }
    return places.minByOrNull(::inTheWay) ?: lowest
}

/** "Hide a part": one small bar over the page while you tap things on it (see PageTools). Drag it wherever you like. */
@Composable
fun PickBar(controller: BrowserController) {
    val tools = controller.tools
    val tab = tools.picking
    if (tab != null) BackHandler { tools.stopPicking() }
    var top by remember { mutableIntStateOf(0) }
    var height by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { top = it.positionInWindow().y.roundToInt(); height = it.size.height }) {
        val place = tools.place
        val density = LocalDensity.current
        val status = steadyStatusBars().getTop(density)
        val navigation = steadyNavigationBars().getBottom(density)
        var bar by remember { mutableIntStateOf(0) }
        val gap = with(density) { 10.dp.roundToPx() }
        val y = remember(tab) { Animatable(-1f) }
        val calm = Cookies.reduceMotion
        val scope = rememberCoroutineScope()
        // Looked at anew when something else is picked or the page's own bars come and go, not while you scroll.
        LaunchedEffect(tab, place, tools.pick?.turn, bar, height) {
            val p = place ?: return@LaunchedEffect
            if (tab == null || bar == 0 || height == 0) return@LaunchedEffect
            val from = p.top - top
            fun at(part: Float) = (from + part * p.height).roundToInt()
            val room = max(status, from)..min(height - navigation, from + p.height)
            val pick = tools.pick
            val to = pickBarPlace(
                y.value.takeIf { it >= 0f }?.roundToInt(), bar, gap, room, if (p.stuckTop <= 0f) room.first else at(p.stuckTop), if (p.stuckBottom >= 1f) room.last else at(p.stuckBottom),
                pick?.takeIf { it.bottom > 0f && it.top < 1f }?.let { at(it.top)..at(it.bottom) },
            ).toFloat()
            if (y.value < 0f || calm) y.snapTo(to) else if (y.value != to) y.animateTo(to, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow))
        }
        AnimatedVisibility(
            tab != null && place != null, Modifier.align(Alignment.TopCenter).offset { IntOffset(0, y.value.roundToInt().coerceAtLeast(0)) },
            enter = fadeIn(tween(160)) + scaleIn(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow), 0.86f), exit = fadeOut(tween(120)) + scaleOut(tween(140), 0.9f),
        ) {
            val c = Cookies.colors
            Row(
                Modifier.onSizeChanged { bar = it.height }
                    .pointerInput(tab) {
                        detectVerticalDragGestures { change, by ->
                            change.consume()
                            val to = (y.value + by).coerceIn((status + gap).toFloat(), max(status + gap, height - navigation - bar - gap).toFloat())
                            scope.launch { y.snapTo(to) }
                        }
                    }
                    .glass(CircleShape, fallback = c.sheet, fallbackShadow = 14.dp, tint = glassTint(if (c.isDark) 0.28f else 0.20f), blur = 14.dp).padding(5.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) { PickKeys(controller) }
        }
    }
}

@Composable
private fun PickKeys(controller: BrowserController) {
    val c = Cookies.colors
    val tools = controller.tools
    val pick = tools.pick
    val key = if (LocalConfiguration.current.screenWidthDp < 360) 38.dp else 44.dp
    if (pick != null) {
        RoundIconButton(Icons.Rounded.Close, "Stop hiding", { tools.stopPicking() }, size = key)
        RoundIconButton(Icons.Rounded.Remove, "Smaller", { tools.narrower() }, size = key, enabled = pick.narrower, buzz = Buzz.TICK)
        RoundIconButton(Icons.Rounded.Add, "Bigger", { tools.wider() }, size = key, enabled = pick.wider, buzz = Buzz.TICK)
        if (pick.alike > 1) Box(
            Modifier.height(36.dp).clip(CircleShape).background(if (pick.all) c.mark else c.fill)
                .semantics { stateDescription = if (pick.all) "On" else "Off" }
                .tap(buzz = Buzz.TICK, onClickLabel = if (pick.all) "Just this one" else "All that look the same") { tools.every(!pick.all) }.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) { Text("All ${pick.alike}", style = MaterialTheme.typography.titleSmall, color = if (pick.all) c.onMark else c.text, maxLines = 1) }
        RoundIconButton(
            if (pick.previewed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (pick.previewed) "Show it again" else "Preview", { tools.preview(!pick.previewed) },
            size = key, tint = if (pick.previewed) c.accentStrong else c.text, buzz = Buzz.TICK,
        )
        MainButton("Hide", { tools.hidePicked() }, Modifier.width(84.dp).height(key))
        return
    }
    val done = tools.hidden.size
    if (done == 0) {
        RoundIconButton(Icons.Rounded.Close, "Stop hiding", { tools.stopPicking() }, size = key)
        Text("Tap what to hide", style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp, end = 18.dp))
    } else {
        MainButton("Done", { tools.stopPicking() }, Modifier.width(84.dp).height(key))
        Text("$done hidden", style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 10.dp))
        RoundIconButton(Icons.Rounded.Undo, "Undo", { tools.undoHidden() }, size = key)
        if (tools.picking?.isPrivate == false) RoundIconButton(Icons.Rounded.Tune, "Everything hidden here", { tools.stopPicking(); controller.open(Screen.HIDDEN) }, size = key)
    }
}
