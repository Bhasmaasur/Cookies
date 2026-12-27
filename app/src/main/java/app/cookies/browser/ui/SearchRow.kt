package app.cookies.browser.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import app.cookies.browser.browser.SearchEngine
import app.cookies.browser.data.Settings
import app.cookies.browser.ui.icons.Icons
import app.cookies.browser.ui.theme.Cookies
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/** What the row takes at the end of the list under it, so that the last line can come out from behind it. */
internal val SearchRowRoom = 72.dp

/**
 * Search engines above the keyboard while you type: a tap searches for what's in the box with that one, this
 * once. The engine you chose stays as it is (that's the badge in the address bar, and Settings → Search).
 * A piece of glass that floats over the suggestions, [content]. On a phone on its side there's no room for that
 * between the box and the keyboard: there it's beside the box (see [SearchRow]).
 */
@Composable
internal fun SearchRowOver(
    shown: Boolean, engines: List<SearchEngine>, onSearch: (SearchEngine) -> Unit, onChoose: () -> Unit,
    modifier: Modifier = Modifier, content: @Composable () -> Unit,
) {
    val c = Cookies.colors
    val behind = rememberLayerBackdrop()
    val glass = LocalGlassOn.current && glassSupported()
    val calm = Cookies.reduceMotion
    Box(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxSize().then(if (glass) Modifier.layerBackdrop(behind) else Modifier).background(c.background)) { content() }
        AnimatedVisibility(
            shown, Modifier.align(Alignment.BottomCenter),
            enter = if (calm) fadeIn(tween(90)) else fadeIn(tween(140)) + slideInVertically(spring(dampingRatio = 0.8f, stiffness = 520f)) { it / 4 },
            exit = fadeOut(tween(110)),
        ) {
            Box(contentAlignment = Alignment.BottomCenter) {
                ScrollEdge(SearchRowRoom + 8.dp, atTop = false)
                CompositionLocalProvider(LocalGlassBackdrop provides if (glass) behind else null) { SearchRow(engines, onSearch, onChoose) }
            }
        }
    }
}

/** The row itself: as wide as the screen, or [beside] the box, no wider than it needs to be. */
@Composable
internal fun SearchRow(engines: List<SearchEngine>, onSearch: (SearchEngine) -> Unit, onChoose: () -> Unit, beside: Boolean = false) {
    val c = Cookies.colors
    val scroll = rememberScrollState()
    Row(
        (if (beside) Modifier.widthIn(max = 288.dp).height(BarHeight) else Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).height(52.dp))
            .glass(RoundedCornerShape(50), fallback = c.raised, fallbackShadow = 8.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f, fill = !beside).fadingEnds(scroll).elastic(vertical = false).horizontalScroll(scroll), verticalAlignment = Alignment.CenterVertically) {
            engines.forEach { e ->
                Box(
                    Modifier.size(50.dp).clip(CircleShape)
                        .semantics { contentDescription = "Search once with ${e.label}"; role = Role.Button }
                        .tap(onClickLabel = "Search", scaleTo = 0.86f) { onSearch(e) },
                    contentAlignment = Alignment.Center,
                ) { EngineMark(e, 26.dp, says = null) }
            }
        }
        Box(Modifier.width(1.dp).height(24.dp).background(c.text.copy(alpha = 0.16f)))
        RoundIconButton(Icons.Rounded.Settings, "Choose search icons", onChoose, Modifier.padding(start = 2.dp), tint = c.textSecondary, size = 48.dp)
    }
}

/** More icons than fit: they fade out at the end there's more behind. */
private fun Modifier.fadingEnds(scroll: ScrollState): Modifier = this
    .graphicsLayer { compositingStrategy = if (scroll.maxValue > 0) CompositingStrategy.Offscreen else CompositingStrategy.Auto }
    .drawWithContent {
        drawContent()
        val w = 22.dp.toPx()
        if (scroll.value > 0) drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), 0f, w), blendMode = BlendMode.DstIn)
        if (scroll.value < scroll.maxValue) drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), size.width - w, size.width), blendMode = BlendMode.DstIn)
    }

/** Which engines are in the row. With all of them off there is none, until Settings → Search brings it back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchIconsSheet(settings: Settings, onDismiss: () -> Unit) {
    val c = Cookies.colors
    val on = settings.searchRow
    GlassSheet(rememberModalBottomSheetState(skipPartiallyExpanded = true), onDismiss) {
        SheetTitle("Icons above the keyboard", "A tap on one searches there once. Your usual search engine stays ${settings.searchEngine.label}.")
        Column(Modifier.weight(1f, fill = false).elastic().verticalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
            SearchEngine.inRow.forEach { e ->
                val shown = e in on
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .semantics { role = Role.Switch; toggleableState = ToggleableState(shown) }
                        .tap(buzz = if (shown) Buzz.TOGGLE_OFF else Buzz.TOGGLE_ON, scaleTo = 1f) { settings.searchRow = if (shown) on - e else on + e }
                        .heightIn(min = 54.dp).padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EngineMark(e, 28.dp, says = null)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.label, style = MaterialTheme.typography.bodyLarge, color = c.text)
                        if (e.about.isNotEmpty()) Text(e.about, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                    Spacer(Modifier.width(12.dp))
                    GlassSwitch(shown, null)
                }
            }
        }
    }
}
