package app.cookies.browser.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.cookies.browser.ui.icons.Icons
import app.cookies.browser.ui.theme.Cookies
import app.cookies.browser.ui.theme.lookTile
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlin.math.roundToInt
import androidx.compose.material3.ripple
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.role

/*
 * The design kit: every screen is put together from these. One way to show a page, a group, a row, a
 * switch, a choice, a button, a question, so that what you learn on one screen holds on all of them.
 *
 * Content lies on plain cards; what floats above it (bars, buttons, menus, sheets) is glass.
 */

/** Cards, and the space around everything. */
val CardShape = RoundedCornerShape(26.dp)
val PageMargin = 16.dp
/** How tall the floating row at the top of a page is, below the clock. */
private val HeadHeight = 60.dp

// ---------------------------------------------------------------------- pages

/** How far a page's large title has scrolled away: 0 all there, 1 gone (then its small one shows in the bar). */
fun ScrollState.titleGone(px: Float): Float = (value / px).coerceIn(0f, 1f)
fun LazyListState.titleGone(px: Float): Float = if (firstVisibleItemIndex > 0) 1f else (firstVisibleItemScrollOffset / px).coerceIn(0f, 1f)

/**
 * A page: its content runs from edge to edge, with the back button and [actions] floating over it in
 * glass. [gone] says how far the large title has scrolled away. [content] gets the room to keep clear of
 * the floating parts; it draws its own [LargeTitle] as the first thing that scrolls.
 */
@Composable
fun PageFrame(
    title: String,
    onBack: () -> Unit,
    gone: () -> Float,
    modifier: Modifier = Modifier,
    actions: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val c = Cookies.colors
    val behind = rememberLayerBackdrop()
    val glass = LocalGlassOn.current && glassSupported()
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(modifier.fillMaxSize().background(c.background)) {
        Box(Modifier.fillMaxSize().then(if (glass) Modifier.layerBackdrop(behind) else Modifier).ground()) {
            content(PaddingValues(top = status + HeadHeight, bottom = nav + 28.dp))
        }
        // What scrolls up under the clock and the buttons fades away instead of colliding with them.
        ScrollEdge(status + HeadHeight + 14.dp, atTop = true, strength = gone)
        CompositionLocalProvider(LocalGlassBackdrop provides if (glass) behind else null) {
            Box(Modifier.fillMaxWidth().statusBarsPadding().height(HeadHeight).padding(horizontal = 12.dp)) {
                GlassCircle(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, Modifier.align(Alignment.CenterStart))
                // In the middle of the screen, as far as the wider side leaves room.
                var beside by remember { mutableIntStateOf(0) }
                Text(
                    title, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    // Read out once, from the large title.
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = maxOf(62.dp, with(LocalDensity.current) { beside.toDp() } + 12.dp)).clearAndSetSemantics { }.graphicsLayer {
                        val a = ((gone() - 0.7f) / 0.3f).coerceIn(0f, 1f)
                        alpha = a; translationY = (1f - a) * 8.dp.toPx()
                    },
                )
                if (actions != null) GlassGroup(Modifier.align(Alignment.CenterEnd).onSizeChanged { beside = it.width }, content = actions)
            }
            footer?.invoke(this)
        }
    }
}

/** Where what scrolls passes under floating glass, it fades into the background: the glass and the clock stay easy to read. */
@Composable
fun ScrollEdge(height: Dp, atTop: Boolean, modifier: Modifier = Modifier, strength: () -> Float = { 1f }) {
    val c = Cookies.colors.background
    Box(modifier.fillMaxWidth().height(height).drawBehind {
        val a = strength()
        if (a <= 0f) return@drawBehind
        val fade = arrayOf(0f to c.copy(alpha = 0.96f * a), 0.55f to c.copy(alpha = 0.80f * a), 1f to c.copy(alpha = 0f))
        drawRect(if (atTop) Brush.verticalGradient(*fade) else Brush.verticalGradient(*fade.map { (at, colour) -> 1f - at to colour }.reversed().toTypedArray()))
    })
}

/** A page whose content is one column: the usual one. */
@Composable
fun Page(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    val px = with(LocalDensity.current) { 46.dp.toPx() }
    PageFrame(title, onBack, { scroll.titleGone(px) }, modifier, actions, footer) { room ->
        Column(Modifier.fillMaxSize().elastic().verticalScroll(scroll).padding(room)) {
            LargeTitle(title, subtitle)
            content()
        }
    }
}

@Composable
fun LargeTitle(title: String, subtitle: String? = null) {
    val c = Cookies.colors
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) {
        Text(title, style = MaterialTheme.typography.displaySmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, modifier = Modifier.padding(top = 2.dp))
    }
}

/** A round glass button. */
@Composable
fun GlassCircle(icon: ImageVector, says: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 46.dp, tint: Color = Cookies.colors.text, enabled: Boolean = true) {
    val c = Cookies.colors
    Box(
        modifier.size(size).glass(RoundedCornerShape(50), fallback = c.raised, fallbackShadow = 6.dp)
            .tap(enabled = enabled, onClickLabel = says, scaleTo = 0.92f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, says, tint = if (enabled) tint else tint.copy(alpha = 0.35f), modifier = Modifier.size(size * 0.5f)) }
}

/** Buttons that belong together share one piece of glass. */
@Composable
fun GlassGroup(modifier: Modifier = Modifier, height: Dp = 46.dp, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.height(height).widthIn(min = height).glass(RoundedCornerShape(50), fallback = Cookies.colors.raised, fallbackShadow = 6.dp).padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, content = content,
    )
}

// ---------------------------------------------------------------------- groups

/**
 * Rows that belong together, on one card, with a line between them. [title] says what they share, [note]
 * explains what isn't clear from the rows. [inset]: where the lines start (after the icons).
 */
@Composable
fun Group(title: String? = null, note: String? = null, modifier: Modifier = Modifier, inset: Dp = 62.dp, content: @Composable () -> Unit) {
    val c = Cookies.colors
    Column(modifier.fillMaxWidth().padding(start = PageMargin, end = PageMargin, bottom = 20.dp)) {
        if (title != null) GroupTitle(title)
        GroupCard(inset = inset, content = content)
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp))
    }
}

@Composable
fun GroupTitle(text: String, modifier: Modifier = Modifier) = Text(
    text, style = MaterialTheme.typography.titleSmall, color = Cookies.colors.textSecondary,
    modifier = modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp).semantics { heading() },
)

@Composable
fun GroupCard(modifier: Modifier = Modifier, inset: Dp = 62.dp, color: Color = Cookies.colors.surface, content: @Composable () -> Unit) {
    val line = Cookies.colors.text.copy(alpha = if (Cookies.colors.isDark) 0.13f else 0.10f)
    // Where one row ends and the next begins; known once they're laid out.
    val seams = remember { ArrayList<Int>() }
    Layout(
        content,
        modifier.fillMaxWidth().clip(CardShape).background(color).drawWithContent {
            drawContent()
            for (y in seams) drawRect(line, Offset(inset.toPx(), y.toFloat()), Size((size.width - inset.toPx() - 16.dp.toPx()).coerceAtLeast(0f), 0.7.dp.toPx()))
        },
    ) { children, cons ->
        val rows = children.map { it.measure(cons.copy(minHeight = 0)) }
        seams.clear()
        var y = 0
        val at = rows.map { r -> if (r.height > 0 && y > 0) seams.add(y); y.also { y += r.height } }
        layout(cons.maxWidth, y) { rows.forEachIndexed { i, r -> r.place(0, at[i]) } }
    }
}

/** One row of a long list, as its part of a card: round at the [first] and [last], a line above the others. */
@Composable
fun Modifier.onCard(first: Boolean, last: Boolean, inset: Dp = 70.dp): Modifier {
    val c = Cookies.colors
    val line = c.text.copy(alpha = if (c.isDark) 0.13f else 0.10f)
    val r = 26.dp
    return this.fillMaxWidth().padding(horizontal = PageMargin)
        .clip(RoundedCornerShape(topStart = if (first) r else 0.dp, topEnd = if (first) r else 0.dp, bottomStart = if (last) r else 0.dp, bottomEnd = if (last) r else 0.dp))
        .background(c.surface)
        .drawBehind { if (!first) drawRect(line, Offset(inset.toPx(), 0f), Size((size.width - inset.toPx() - 16.dp.toPx()).coerceAtLeast(0f), 0.7.dp.toPx())) }
}

/** What kind of thing a row's icon stands for, in colour: the same thing has the same colour everywhere. */
internal fun colourOf(icon: ImageVector): Color = when (icon.name.substringAfterLast('.')) {
    "Download", "SystemUpdateAlt", "Upload", "Speed", "OpenInNew", "TravelExplore", "Language", "Public", "Link", "AddLink", "FormatSize", "TextFields", "ManageSearch" -> Color(0xFF1A7CF5)
    "Security", "Shield", "VerifiedUser", "Lock", "LockOpen", "Https", "TaskAlt", "CheckCircle", "DoneAll", "Restore", "SettingsBackupRestore" -> Color(0xFF2DB457)
    "Block", "DeleteOutline", "DeleteSweep", "AutoDelete", "RemoveModerator", "GppMaybe", "LinkOff", "PictureAsPdf" -> Color(0xFFF0453A)
    "Palette", "AutoAwesome", "PhotoLibrary", "Image", "Fingerprint", "Animation" -> Color(0xFFE8427C)
    "Key", "Password", "Settings", "Tune", "ManageAccounts", "SwapHoriz", "Vibration", "WebAsset", "DesktopWindows", "VisibilityOff", "UnfoldLess", "Android" -> Color(0xFF83838A)
    "Cookie", "Bookmarks", "Star", "StarBorder", "History", "Bolt", "FolderZip", "CreateNewFolder", "DriveFileMove" -> Color(0xFFF08A1A)
    "PrivacyTip", "Policy", "DarkMode", "Layers", "Hub", "Movie", "Videocam", "FormatQuote", "PlaylistPlay" -> Color(0xFF6A5CE8)
    "BlurOn", "Refresh", "BarChart", "Share", "AccountCircle", "Person", "AlternateEmail", "FindInPage" -> Color(0xFF17A9C4)
    "Audiotrack", "MusicNote", "Mic" -> Color(0xFFF0453A)
    else -> if ("nion" in icon.name) TorPurple else Color(0xFF83838A)
}

/** The same, in the colours of the app icon's look. What deletes or blocks stays red, and Tor keeps its purple. */
@Composable
internal fun tileOf(plain: Color): Color {
    val c = Cookies.colors
    val second = c.second ?: return plain
    val kind = when (plain) {
        Color(0xFF1A7CF5) -> 0
        Color(0xFFF08A1A), Color(0xFFB07A45) -> 1
        Color(0xFF2DB457) -> 2
        Color(0xFF6A5CE8) -> 3
        Color(0xFF17A9C4) -> 4
        Color(0xFFE8427C) -> 5
        Color(0xFF83838A) -> return remember(c.accent) { lerp(Color(0xFF83838A), lookTile(c.accent, second, 0), 0.45f) }
        else -> return plain
    }
    return remember(c.accent, second, kind) { lookTile(c.accent, second, kind) }
}

/** A row's icon on its own small tile. */
@Composable
fun IconTile(icon: ImageVector, modifier: Modifier = Modifier, color: Color = colourOf(icon), size: Dp = 30.dp, enabled: Boolean = true) {
    val own = tileOf(color)
    val base = if (enabled) own else lerp(own, Cookies.colors.surface, 0.55f)
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.29f)).background(Brush.verticalGradient(listOf(lerp(base, Color.White, 0.16f), base))),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.62f)) }
}

/** The bones of every row: icon, what it is, what it says, what you do with it. */
@Composable
fun RowFrame(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    color: Color? = null,
    enabled: Boolean = true,
    titleColor: Color = Cookies.colors.text,
    tile: Dp = 30.dp,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val c = Cookies.colors
    Row(modifier.fillMaxWidth().heightIn(min = 54.dp).padding(start = 16.dp, end = 16.dp, top = 9.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { IconTile(icon, color = color ?: colourOf(icon), size = tile, enabled = enabled); Spacer(Modifier.width(16.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (enabled) titleColor else c.textTertiary)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(top = 1.dp))
        }
        if (trailing != null) { Spacer(Modifier.width(12.dp)); trailing() }
    }
}

// ---------------------------------------------------------------------- controls

/** A switch: a white glass bead in a capsule. Held, the bead swells and clears. */
@Composable
fun GlassSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = Cookies.colors
    val touch = remember { MutableInteractionSource() }
    val held by touch.collectIsPressedAsState()
    val calm = Cookies.reduceMotion
    val at by animateFloatAsState(if (checked) 1f else 0f, if (calm) tween(0) else spring(dampingRatio = 0.72f, stiffness = 520f), label = "switch")
    val swell by animateFloatAsState(if (held && !calm) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "swell")
    val on = c.mark
    val off = c.fillStrong
    Box(
        modifier.size(width = 58.dp, height = 30.dp)
            .then(if (onCheckedChange != null) Modifier.toggleable(checked, touch, null, enabled, Role.Switch, onCheckedChange) else Modifier)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .drawBehind { drawRoundRect(lerp(off, on, at.coerceIn(0f, 1f)), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2)) },
    ) {
        Box(
            Modifier.offset { IntOffset((2.5.dp.toPx() + at * 19.dp.toPx()).roundToInt(), 2.5.dp.toPx().roundToInt()) }
                .size(width = 34.dp, height = 25.dp)
                .graphicsLayer { scaleX = 1f + 0.16f * swell; scaleY = 1f + 0.22f * swell }
                .shadow(3.dp, CircleShape, clip = false, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.35f))
                .clip(CircleShape).drawBehind {
                    drawRect(Color.White.copy(alpha = 1f - 0.45f * swell))
                    drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.9f), Color.White.copy(alpha = 0.55f))), alpha = swell * 0.6f)
                },
        )
    }
}

/** One of a few: the choice lies under a bead that slides to it. */
@Composable
fun Segmented(options: List<String>, selected: Int, inset: Dp = PageMargin, onPick: (Int) -> Unit) {
    val c = Cookies.colors
    BoxWithConstraints(Modifier.padding(horizontal = inset).fillMaxWidth().height(40.dp).clip(RoundedCornerShape(50)).background(c.fill).padding(3.dp)) {
        val w = maxWidth / options.size
        val x by animateDpAsState(w * selected.coerceIn(0, options.lastIndex), if (Cookies.reduceMotion) tween(0) else spring(dampingRatio = 0.78f, stiffness = 480f), label = "segment")
        if (selected in options.indices) Box(
            Modifier.offset(x = x).width(w).fillMaxHeight()
                .shadow(2.dp, CircleShape, clip = false, ambientColor = Color.Black.copy(alpha = 0.3f), spotColor = Color.Black.copy(alpha = 0.3f))
                .clip(CircleShape).background(if (!c.isDark) Color.White else if (c.look == null) Color(0xFF6A6A70) else lerp(c.wash, c.raised, 0.35f)),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, label ->
                Box(Modifier.weight(1f).fillMaxHeight().clip(CircleShape).tap(buzz = Buzz.SEGMENT, ripple = false) { if (i != selected) onPick(i) }, contentAlignment = Alignment.Center) {
                    Text(
                        label, style = if (i == selected) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (i == selected && c.isDark) Color.White else if (i == selected) Color(0xFF0B0B0D) else c.text,
                    )
                }
            }
        }
    }
}

/** A slider with a glass bead. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassSlider(value: Float, onChange: (Float) -> Unit, range: ClosedFloatingPointRange<Float>, modifier: Modifier = Modifier, steps: Int = 0, onDone: () -> Unit = {}, color: Color = Cookies.colors.mark) {
    val c = Cookies.colors
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val dragged by touch.collectIsDraggedAsState()
    val swell by animateFloatAsState(if ((pressed || dragged) && !Cookies.reduceMotion) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 600f), label = "bead")
    androidx.compose.material3.Slider(
        value = value, onValueChange = onChange, onValueChangeFinished = onDone, valueRange = range, steps = steps, interactionSource = touch, modifier = modifier,
        thumb = {
            Box(
                Modifier.size(width = 36.dp, height = 24.dp).graphicsLayer { scaleX = 1f + 0.18f * swell; scaleY = 1f + 0.22f * swell }
                    .shadow(4.dp, CircleShape, clip = false, ambientColor = Color.Black.copy(alpha = 0.4f), spotColor = Color.Black.copy(alpha = 0.4f))
                    .clip(CircleShape).background(Color.White.copy(alpha = 1f - 0.35f * swell)).glassEdge(CircleShape),
            )
        },
        track = { s ->
            val span = s.valueRange.endInclusive - s.valueRange.start
            val f = if (span <= 0f) 0f else ((s.value - s.valueRange.start) / span).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(c.fillStrong).drawBehind { drawRect(color, size = Size(size.width * f, size.height)) })
        },
    )
}

/** The button for what you most likely came to do: one to a screen. */
@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val c = Cookies.colors
    val base by animateColorAsState(if (enabled) c.mark else c.fill, tween(160), label = "main")
    val ink = if (enabled) c.onMark else c.textTertiary
    Row(
        modifier.fillMaxWidth().height(52.dp).filled(CircleShape, base).tap(enabled = enabled, scaleTo = 0.975f, onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, tint = ink, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(9.dp)) }
        Text(text, style = MaterialTheme.typography.titleMedium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Coloured glass: the colour, lit from above, with a bright edge. */
@Composable
fun Modifier.filled(shape: Shape, color: Color): Modifier = this.clip(shape)
    .background(Brush.verticalGradient(listOf(lerp(color, Color.White, 0.13f), color, lerp(color, Color.Black, 0.05f))))
    .then(if (color.alpha > 0.5f) Modifier.glassEdgeSoft(shape) else Modifier)

@Composable
private fun Modifier.glassEdgeSoft(shape: Shape): Modifier = this.border(0.8.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.16f))), shape)

// ---------------------------------------------------------------------- questions

private val LocalAsking = compositionLocalOf { false }

/**
 * A question in the middle of the screen: what it's about, what it means, and the answers as wide
 * buttons side by side (one above the other when their words need the room).
 * It takes what Material's dialog takes, so every dialog of the app looks like this one.
 */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    containerColor: Color = Color.Unspecified,
    properties: DialogProperties = DialogProperties(),
    /** For what's about Cookies itself: its logo on top, and everything in the middle under it. */
    logo: Boolean = false,
) {
    val c = Cookies.colors
    val shape = RoundedCornerShape(34.dp)
    val align = if (logo) androidx.compose.ui.text.style.TextAlign.Center else androidx.compose.ui.text.style.TextAlign.Unspecified
    Dialog(onDismissRequest, properties) {
        Column(
            Modifier.widthIn(min = 280.dp, max = 360.dp).fillMaxWidth().shadow(if (LocalGlassOn.current) 0.dp else 18.dp, shape).clip(shape)
                .background(if (containerColor == Color.Unspecified) glassPopupColor(c.sheet) else containerColor).blurBehind().glassEdge(shape)
                .padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 16.dp),
            horizontalAlignment = if (logo) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            if (logo) { CookieTile(LocalCookieIcon.current, 68.dp, Modifier.testTag("logo")); Spacer(Modifier.height(16.dp)) }
            if (title != null) CompositionLocalProvider(androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.titleLarge.copy(textAlign = align), androidx.compose.material3.LocalContentColor provides c.text) {
                Box(Modifier.semantics { heading() }) { title() }
                Spacer(Modifier.height(8.dp))
            }
            if (text != null) CompositionLocalProvider(androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.bodyMedium.copy(textAlign = align), androidx.compose.material3.LocalContentColor provides c.textSecondary) {
                Box(Modifier.weight(1f, fill = false)) { text() }
            }
            Spacer(Modifier.height(20.dp))
            CompositionLocalProvider(LocalAsking provides true) { Answers { dismissButton?.invoke(); confirmButton() } }
        }
    }
}

/** Side by side when each fits in its share, otherwise stacked with the main answer on top. */
@Composable
private fun Answers(content: @Composable () -> Unit) = Layout(content, Modifier.fillMaxWidth()) { all, cons ->
    val gap = 10.dp.roundToPx()
    val n = all.size.coerceAtLeast(1)
    val share = (cons.maxWidth - gap * (n - 1)) / n
    if (n == 1 || all.all { it.maxIntrinsicWidth(cons.maxHeight) <= share }) {
        val p = all.map { it.measure(cons.copy(minWidth = share, maxWidth = share, minHeight = 0)) }
        layout(cons.maxWidth, p.maxOfOrNull { it.height } ?: 0) { p.forEachIndexed { i, b -> b.place(i * (share + gap), 0) } }
    } else {
        val p = all.map { it.measure(cons.copy(minWidth = cons.maxWidth, minHeight = 0)) }.reversed()
        layout(cons.maxWidth, p.sumOf { it.height } + gap * (n - 1)) { var y = 0; p.forEach { it.place(0, y); y += it.height + gap } }
    }
}

/** A button that's only words. In a question it's a wide capsule. */
@Composable
fun TextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val c = Cookies.colors
    val asking = LocalAsking.current
    Row(
        modifier.graphicsLayer { alpha = if (enabled) 1f else 0.4f }.clip(CircleShape).then(if (asking) Modifier.background(c.fill) else Modifier)
            // (What it does says how it feels: see [tapped].)
            .clickable(remember { MutableInteractionSource() }, androidx.compose.material3.ripple(), enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = if (asking) 48.dp else 40.dp).padding(horizontal = if (asking) 18.dp else 14.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.labelLarge, androidx.compose.material3.LocalContentColor provides c.accentStrong) { content() }
    }
}

// ---------------------------------------------------------------------- small menus

/** A small menu by its button. Takes what Material's takes; looks like the app's own. */
@Composable
fun DropdownMenu(expanded: Boolean, onDismissRequest: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = Cookies.colors
    androidx.compose.material3.DropdownMenu(
        expanded = expanded, onDismissRequest = onDismissRequest, containerColor = glassPopupColor(c.sheet), shape = RoundedCornerShape(24.dp),
        border = glassBorder(), shadowElevation = glassMenuShadow(), tonalElevation = 0.dp, modifier = modifier.blurBehind(18.dp).widthIn(min = 200.dp), content = content,
    )
}

@Composable
fun DropdownMenuItem(
    text: @Composable () -> Unit, onClick: () -> Unit, modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null, trailingIcon: (@Composable () -> Unit)? = null, enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp),
) = androidx.compose.material3.DropdownMenuItem(
    text = { CompositionLocalProvider(androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.bodyLarge) { text() } },
    onClick = onClick, modifier = modifier, leadingIcon = leadingIcon, trailingIcon = trailingIcon, enabled = enabled, contentPadding = contentPadding,
)

/** An empty screen says what will be here, and shows it's meant to be so. */
@Composable
fun NothingHere(title: String, body: String?, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val c = Cookies.colors
    Column(modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (icon != null) Icon(icon, null, tint = c.textTertiary, modifier = Modifier.size(52.dp)) else CookieMark(76.dp)
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, color = c.text, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (body != null) Text(body, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
    }
}
