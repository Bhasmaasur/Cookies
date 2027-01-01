package app.cookies.browser.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import app.cookies.browser.ui.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cookies.browser.BrowserController
import app.cookies.browser.GrabFilter
import app.cookies.browser.GrabSession
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.browser.WebViewFactory
import app.cookies.browser.grabber.GrabBest
import app.cookies.browser.grabber.GrabChoice
import app.cookies.browser.grabber.GrabGroup
import app.cookies.browser.grabber.GrabGroups
import app.cookies.browser.grabber.GrabItem
import app.cookies.browser.grabber.GrabKind
import app.cookies.browser.grabber.GrabNet
import app.cookies.browser.grabber.GrabShape
import app.cookies.browser.grabber.GrabView
import app.cookies.browser.grabber.Grabber
import com.kyant.backdrop.backdrops.layerBackdrop
import androidx.compose.foundation.layout.RowScope
import app.cookies.browser.ui.theme.Cookies
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

private enum class Section(val title: String) { VIDEO("Videos"), AUDIO("Audio"), IMAGES("Pictures"), FILES("Files") }

private fun sectionOf(k: GrabKind) = when (k) {
    GrabKind.VIDEO, GrabKind.STREAM -> Section.VIDEO
    GrabKind.AUDIO -> Section.AUDIO
    GrabKind.IMAGE -> Section.IMAGES
    GrabKind.FILE -> Section.FILES
}

internal fun GrabFilter.accepts(k: GrabKind) = when (this) {
    GrabFilter.ALL -> true
    GrabFilter.VIDEO -> k == GrabKind.VIDEO || k == GrabKind.STREAM
    GrabFilter.AUDIO -> k == GrabKind.AUDIO
    GrabFilter.IMAGES -> k == GrabKind.IMAGE
    GrabFilter.FILES -> k == GrabKind.FILE
}

private fun GrabSession.results(groups: List<GrabGroup>): List<GrabGroup> {
    val query = search.trim()
    return groups.filter { g -> view.accepts(facts(g)) && (query.isEmpty() || says(g, query)) }
}

private fun GrabSession.says(g: GrabGroup, query: String) = g.variants.any { v ->
    v.label.contains(query, true) || Grabber.fileName(v, pageTitle, 0).contains(query, true) ||
        GrabGroups.describe(v, dims[v.url], GrabGroups.master(v)).contains(query, true) ||
        UrlUtils.displayHost(v.url).contains(query, true)
} || g.choices.any { c -> "${c.label} ${c.detail}".contains(query, true) }

/** What the Grabber screen can ask the browser to do. */
class GrabActions(
    val back: () -> Unit,
    val rescan: () -> Unit,
    val openInTab: (String) -> Unit,
    /** Everything selected. */
    val download: () -> Unit,
    /** Just this, in this quality. */
    val downloadOne: (GrabChoice) -> Unit = {},
    /** The order or the layout changed: next time starts like this. */
    val keep: () -> Unit = {},
)

@Composable
fun GrabberScreen(controller: BrowserController, session: GrabSession) {
    val context = LocalContext.current
    val ua = remember { WebViewFactory.userAgent(context, false) }
    val actions = remember(controller, session) {
        GrabActions(
            back = { controller.closeScreen() }, rescan = { controller.rescanGrabber() },
            openInTab = { controller.previewFromGrabber(it) }, download = { controller.downloadGrabbed(session) },
            downloadOne = { controller.downloadFromGrabber(session, it) },
            keep = { controller.rememberGrabber(session) },
        )
    }
    GrabberContent(session, controller.picturesFor(session.session), ua, actions)
}

@Composable
fun GrabberContent(session: GrabSession, net: GrabNet, ua: String, actions: GrabActions) {
    val c = Cookies.colors

    val all by remember(session) { derivedStateOf { session.groups() } }
    val shown by remember(session) { derivedStateOf { session.results(all) } }
    val visible by remember(session) {
        derivedStateOf { session.ordered(shown.filter { session.filter.accepts(it.kind) }) }
    }
    var picking by remember(session) { androidx.compose.runtime.mutableStateOf<GrabGroup?>(null) }
    var toolsOpen by remember(session) { androidx.compose.runtime.mutableStateOf(false) }
    val selectedChoices = session.selectedChoices(all)
    if (toolsOpen) GrabFilterSheet(session, all, visible.size, actions) { toolsOpen = false }

    // What's found runs down to the edge; the bar for what's chosen floats over it in glass.
    val found = com.kyant.backdrop.backdrops.rememberLayerBackdrop()
    val glass = LocalGlassOn.current && glassSupported()
    Box(Modifier.fillMaxSize().background(c.background)) {
        Column(Modifier.fillMaxSize().then(if (glass) Modifier.layerBackdrop(found) else Modifier).ground().statusBarsPadding()) {
            GrabBar(actions.back) {
                RoundIconButton(if (session.searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                    if (session.searchOpen) "Close search" else "Search results", {
                        session.searchOpen = !session.searchOpen
                        session.search = ""
                    }, size = 42.dp)
                val on = session.view.active
                Box {
                    RoundIconButton(Icons.Rounded.Tune, "Filter and sort", { toolsOpen = true }, size = 42.dp)
                    if (on > 0) Text(
                        "$on", style = MaterialTheme.typography.labelSmall, color = c.onMark, textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 2.dp).clip(CircleShape).background(c.mark).size(16.dp),
                    )
                }
                RoundIconButton(Icons.Rounded.Refresh, "Scan again", actions.rescan, size = 42.dp)
            }
            if (session.searchOpen) Box(Modifier.padding(horizontal = 16.dp)) {
                FieldBox(session.search, { session.search = it.take(100) }, "Name, format, quality or site")
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    UrlUtils.displayHost(session.pageUrl) + when {
                        session.scanning -> ""
                        session.comparing > 0 -> " · ${visible.size} found, combining duplicates\u2026"
                        else -> " · ${visible.size} found"
                    },
                    style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                val rated = session.rated(visible)
                if (!session.scanning && rated.isNotEmpty()) BestControl(session, rated)
            }
            FilterRow(session, shown)
            when {
                session.scanning -> CenterNote(breathing = true, title = "Looking through the page…", body = null, modifier = Modifier.weight(1f))
                visible.isEmpty() -> CenterNote(
                    breathing = false,
                    title = if (session.items.isEmpty()) "Nothing to grab here" else "Nothing in this filter",
                    body = if (session.items.isEmpty()) "Play the video first if the page loads it on demand, then scan again."
                    else "Try a different search or reset Filter and sort.",
                    modifier = Modifier.weight(1f),
                )
                else -> GrabGrid(actions, session, visible, net, ua, Modifier.weight(1f)) { picking = it }
            }
        }
        picking?.let { g ->
            // The group may have changed since (a size learned): show its latest copies.
            val live = all.firstOrNull { it.key == g.key || g.best.url in it.sources } ?: g
            QualitySheet(session, live, net, ua, actions) { picking = null }
        }
        AnimatedVisibility(
            visible = selectedChoices.isNotEmpty() && !session.scanning,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(tween(150)),
            exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(150)),
        ) {
            androidx.compose.runtime.CompositionLocalProvider(LocalGlassBackdrop provides if (glass) found else null) { SelectionBar(actions, session, selectedChoices) }
        }
    }
}

@Composable
private fun GrabBar(back: () -> Unit, tools: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        GlassCircle(Icons.AutoMirrored.Rounded.ArrowBack, "Back", back)
        Text("Grabber", style = MaterialTheme.typography.headlineSmall, color = Cookies.colors.text, maxLines = 1, modifier = Modifier.weight(1f).padding(horizontal = 14.dp))
        GlassGroup(content = tools)
    }
}

/** "Select best" picks the few that stand out; then it says how many, with one tap for more or fewer. */
@Composable
private fun BestControl(session: GrabSession, rated: List<GrabGroup>) {
    val c = Cookies.colors
    val n = session.best
    if (n == 0) {
        Text("Select best", style = MaterialTheme.typography.labelLarge, color = c.accentStrong,
            modifier = Modifier.clip(CircleShape).background(c.fill).tap { session.pickBest(rated) }.padding(horizontal = 15.dp, vertical = 9.dp))
        return
    }
    Row(Modifier.clip(RoundedCornerShape(50)).background(c.fill), verticalAlignment = Alignment.CenterVertically) {
        RoundIconButton(Icons.Rounded.Remove, "Fewer", { session.pickBest(rated, GrabBest.step(n, rated.size, more = false)) },
            tint = if (n > 1) c.text else c.textTertiary, size = 38.dp, iconSize = 18.dp)
        Text("Best $n", style = MaterialTheme.typography.labelLarge, color = c.text)
        RoundIconButton(Icons.Rounded.Add, "More", { session.pickBest(rated, GrabBest.step(n, rated.size, more = true)) },
            tint = if (n < rated.size) c.text else c.textTertiary, size = 38.dp, iconSize = 18.dp)
    }
}

@Composable
private fun FilterRow(session: GrabSession, shown: List<GrabGroup>) {
    val c = Cookies.colors
    Row(
        Modifier.fillMaxWidth().elastic(vertical = false).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GrabFilter.entries.forEach { f ->
            val n = shown.count { f.accepts(it.kind) }
            if (f != GrabFilter.ALL && n == 0 && session.filter != f) return@forEach
            Chip("${f.label} $n", session.filter == f) { session.filter = f }
        }
        // What the list is narrowed to, each with its own way out.
        val v = session.view
        val off = buildList<Pair<String, () -> Unit>> {
            if (v.lines > 0) add((GrabView.LINES.firstOrNull { it.first == v.lines }?.second ?: "${v.lines}+") to { session.view = v.copy(lines = 0) })
            if (v.shape != GrabShape.ANY) add(v.shape.label to { session.view = v.copy(shape = GrabShape.ANY) })
            v.hues.forEach { h -> add(h.label to { session.view = v.copy(hues = v.hues - h) }) }
            v.formats.forEach { f -> add(f to { session.view = v.copy(formats = v.formats - f) }) }
            if (v.severalOnly) add("Several versions" to { session.view = v.copy(severalOnly = false) })
            if (!v.hideSmall) add("With tiny pictures" to { session.view = v.copy(hideSmall = true) })
        }
        if (off.isNotEmpty() || session.selected.isNotEmpty() || v.selectedOnly) Box(Modifier.width(1.dp).height(22.dp).background(c.text.copy(alpha = 0.16f)))
        off.forEach { (label, clear) -> Chip(label, true, closes = true, onClick = clear) }
        if (v.selectedOnly || session.selected.isNotEmpty()) Chip("Selected", v.selectedOnly, closes = v.selectedOnly) {
            if (v.selectedOnly) session.selectedOnly = false else session.reviewSelected()
        }
    }
}

@Composable
private fun Chip(text: String, on: Boolean, closes: Boolean = false, onClick: () -> Unit) {
    val c = Cookies.colors
    Row(
        (if (on) Modifier.filled(CircleShape, c.mark) else Modifier.clip(CircleShape).background(c.fill))
            .tap(onClick = onClick, buzz = Buzz.TICK, onClickLabel = if (closes) "Remove this filter" else null)
            .padding(start = 15.dp, end = if (closes) 10.dp else 15.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (on) c.onMark else c.text, maxLines = 1)
        if (closes) {
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.Close, null, tint = c.onMark, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun CenterNote(breathing: Boolean, title: String, body: String?, modifier: Modifier) {
    val c = Cookies.colors
    Column(modifier.elasticArea().fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        CookieMark(84.dp, breathing = breathing)
        Spacer(Modifier.height(24.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, color = c.text, textAlign = TextAlign.Center)
        if (body != null) {
            Spacer(Modifier.height(8.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, textAlign = TextAlign.Center)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GrabGrid(actions: GrabActions, session: GrabSession, visible: List<GrabGroup>, net: GrabNet, ua: String, modifier: Modifier, onFormats: (GrabGroup) -> Unit) {
    val c = Cookies.colors
    val groups = visible.groupBy { sectionOf(it.kind) }.toSortedMap(compareBy { it.ordinal })
    LazyVerticalGrid(
        columns = GridCells.Fixed(session.columns),
        state = session.scroll,
        modifier = modifier.fillMaxWidth().elastic(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        groups.forEach { (section, list) ->
            item(key = "h-$section", span = { GridItemSpan(maxLineSpan) }) {
                val allOn = list.all { session.isSelected(it) }
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(section.title, style = MaterialTheme.typography.titleLarge, color = c.text)
                    Spacer(Modifier.width(8.dp))
                    Text("${list.size}", style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (allOn) "Clear" else "Select all", style = MaterialTheme.typography.labelLarge, color = c.accentStrong,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).tap {
                            list.forEach { g -> session.select(g, !allOn) }
                        }.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            if (section == Section.IMAGES) {
                items(list, key = { it.key }) { g ->
                    GrabTile(actions, session, g, net, ua, Modifier.animateItem(), onFormats)
                }
            } else {
                items(list, key = { it.key }, span = { GridItemSpan(maxLineSpan) }) { g ->
                    GrabRow(actions, session, g, net, ua, Modifier.animateItem(), onFormats)
                }
            }
        }
    }
}

/**
 * Android widens small buttons to a finger's width. Inside a row that does something else when tapped, that
 * swallowed taps meant for the row: while selecting several, the middle of a row opened the qualities instead.
 */
@Composable
private fun ExactTouch(content: @Composable () -> Unit) {
    val base = androidx.compose.ui.platform.LocalViewConfiguration.current
    val exact = remember(base) {
        object : androidx.compose.ui.platform.ViewConfiguration by base {
            override val minimumTouchTargetSize = androidx.compose.ui.unit.DpSize.Zero
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalViewConfiguration provides exact, content = content)
}

/** The dot with room for a finger around it: selects without opening the list of qualities. */
@Composable
private fun SelectButton(selected: Boolean, modifier: Modifier = Modifier, onDark: Boolean = false, change: () -> Unit) {
    Box(
        modifier.size(44.dp).clip(CircleShape).tap(buzz = Buzz.TICK, onClickLabel = if (selected) "Deselect" else "Select", onClick = change)
            .semantics { contentDescription = if (selected) "Selected" else "Select" },
        contentAlignment = Alignment.Center,
    ) { SelectDot(selected, onDark = onDark) }
}

@Composable
private fun SelectDot(selected: Boolean, modifier: Modifier = Modifier, onDark: Boolean = false) {
    val c = Cookies.colors
    Box(
        modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (selected) c.mark else if (onDark) Color.Black.copy(alpha = 0.25f) else Color.Transparent)
            .border(1.6.dp, if (selected && onDark) c.onMark else if (selected) c.mark else if (onDark) Color.White.copy(alpha = 0.9f) else c.textTertiary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.Check, null, tint = c.onMark, modifier = Modifier.size(16.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GrabTile(actions: GrabActions, session: GrabSession, group: GrabGroup, net: GrabNet, ua: String, modifier: Modifier, onFormats: (GrabGroup) -> Unit) {
    val c = Cookies.colors
    val item = session.pick(group)
    val selected = session.isSelected(group)
    // An original is shown by the copy the page has of it.
    val shown = session.shownFrom(item)
    val bmp by produceState<Bitmap?>(net.cachedThumb(shown), shown) {
        value = net.cachedThumb(shown)
        if (value == null) value = net.thumbnail(shown, session.refererOf(shown), ua, 260)
        net.cachedSize(shown)?.let { if (it > 0 && session.sizes[shown] != it) session.sizes[shown] = it }
        net.cachedDigest(shown)?.let { if (session.imageDigests[shown] != it) session.imageDigests[shown] = it }
        net.cachedDims(shown)?.let { if (session.dims[shown] != it) session.dims[shown] = it }
    }
    val dims = (if (item.original) session.dims[item.url] else null) ?: if (item.width > 0 && item.height > 0) item.width to item.height else session.dims[item.url]
    val label = dims?.let { "${it.first}×${it.second}" } ?: if (item.original) "Full size" else session.sizes[item.url]?.takeIf { it > 0 }?.let { formatBytes(it) }
    // How many the page has of it. That each also has its original isn't news.
    val copies = group.choices.count { !it.item.original }
    val picking = session.selected.isNotEmpty()
    Box(
        modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp)).background(c.fill)
            // A tap asks which size to download. While you're selecting several, it selects.
            .tap(buzz = if (picking) Buzz.TICK else Buzz.TAP, onLongClick = { actions.openInTab(item.url) }) {
                if (picking) session.select(group, !selected) else onFormats(group)
            },
    ) {
        val b = bmp
        if (b != null) {
            Image(b.asImageBitmap(), item.label.ifBlank { null }, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.Image, null, tint = c.textTertiary, modifier = Modifier.size(26.dp))
                if (item.extension.isNotEmpty()) Text(item.extension.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
            }
        }
        if (selected) Box(Modifier.fillMaxSize().border(3.dp, c.mark, RoundedCornerShape(18.dp)))
        SelectButton(selected, Modifier.align(Alignment.TopEnd), onDark = true) { session.select(group, !selected) }
        if (label != null) {
            Text(
                label, color = Color.White, fontSize = 10.sp, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.BottomStart).padding(7.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.42f)).padding(horizontal = 7.dp, vertical = 2.5.dp),
            )
        }
        if (copies > 1) {
            // The same picture in other sizes, formats or colours: one tile, and this opens the list of them.
            ExactTouch {
                Row(
                    Modifier.align(Alignment.TopStart).padding(7.dp).clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f)).tap(buzz = Buzz.TAP, onClickLabel = "Choose a size") { onFormats(group) }
                        .padding(start = 8.dp, end = 5.dp, top = 3.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("$copies", color = Color.White, fontSize = 10.sp, style = MaterialTheme.typography.labelSmall)
                    Icon(Icons.Rounded.UnfoldMore, null, tint = Color.White, modifier = Modifier.size(12.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GrabRow(actions: GrabActions, session: GrabSession, group: GrabGroup, net: GrabNet, ua: String, modifier: Modifier, onFormats: (GrabGroup) -> Unit) {
    val c = Cookies.colors
    val choice = session.choice(group)
    val item = choice.item
    val selected = session.isSelected(group)
    Weigh(session, item, net, ua)
    val icon = when (item.kind) {
        GrabKind.VIDEO -> Icons.Rounded.Videocam
        GrabKind.STREAM -> if (session.streams[item.url]?.live == true) Icons.Rounded.LiveTv else Icons.Rounded.Videocam
        GrabKind.AUDIO -> Icons.Rounded.Audiotrack
        else -> Icons.AutoMirrored.Rounded.InsertDriveFile
    }
    val kindLabel = when (item.kind) {
        GrabKind.VIDEO, GrabKind.STREAM -> if (session.streams[item.url]?.live == true) "Live" else "Video"
        GrabKind.AUDIO -> "Audio"
        else -> "File"
    }
    val size = when {
        choice.bytes > 0 -> (if (choice.estimated) "about " else "") + formatBytes(choice.bytes)
        item.kind == GrabKind.STREAM -> null
        session.sizes[item.url] == null && item.isMedia -> "checking size\u2026"
        else -> null
    }
    val picking = session.selected.isNotEmpty()
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) c.accentSoft else c.surface)
            // A tap asks which quality to download. While you're selecting several, it selects.
            .tap(buzz = if (picking) Buzz.TICK else Buzz.TAP, scaleTo = ROW_PRESS, onLongClick = { actions.openInTab(item.url) }) {
                if (picking) session.select(group, !selected) else onFormats(group)
            }
            .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.isMedia) MediaThumb(session, item, net, ua, icon)
        else FileTypeIcon(Grabber.fileName(item, session.pageTitle, 0), null, 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(breakable(Grabber.fileName(item, session.pageTitle, 0)), style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(size, kindLabel, choice.label.takeIf { group.choices.size == 1 && it != "Original" && it != "File" }, UrlUtils.displayHost(item.url))
                    .joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (group.choices.size > 1) {
                // Other formats and qualities of the same thing, in one list instead of one row each.
                ExactTouch {
                    Row(
                        Modifier.padding(top = 7.dp).clip(CircleShape).background(c.fill)
                            .tap(buzz = Buzz.TAP, onClickLabel = "Choose a format") { onFormats(group) }
                            .padding(start = 11.dp, end = 7.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            (if (choice == group.choices.first() && choice.label != "Best available") "Best · " else "") + choice.label + " · " + GrabGroups.countLabel(group),
                            style = MaterialTheme.typography.labelMedium, color = c.accentStrong, maxLines = 1,
                        )
                        Icon(Icons.Rounded.UnfoldMore, null, tint = c.accentStrong, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        SelectButton(selected) { session.select(group, !selected) }
    }
}

/** Learns how big a file is, the first time it's shown. A stream's size comes with its playlist. */
@Composable
private fun Weigh(session: GrabSession, item: GrabItem, net: GrabNet, ua: String) = LaunchedEffect(item.url) {
    if (item.original && !session.measured(item)) {
        // Opened: now its own site is asked, for its size and whether it's still there.
        if (net.measure(item.url, null, ua)) {
            net.cachedDims(item.url)?.let { session.dims[item.url] = it }
            session.sizes[item.url] = net.cachedSize(item.url) ?: -1L
        } else session.gone[item.url] = true
        return@LaunchedEffect
    }
    if (session.sizes[item.url] != null || item.kind == GrabKind.STREAM) return@LaunchedEffect
    if (item.byLabel) {
        // A button such as "EPUB, 545 KB" on a "/dl/…" address: sites often count every visit to
        // those as a download (or the address works once), so the size comes from the button.
        if (item.sizeHint > 0) session.estimated[item.url] = true
        session.sizes[item.url] = item.sizeHint
        return@LaunchedEffect
    }
    session.sizes[item.url] = net.size(item.url, session.refererOf(item.url), ua) ?: -1L
    if (item.kind == GrabKind.IMAGE && session.dims[item.url] == null) net.cachedDims(item.url)?.let { session.dims[item.url] = it }
}

/** A small preview of a video, stream or audio file: a frame, cover art or the page's poster. */
@Composable
private fun MediaThumb(session: GrabSession, item: GrabItem, net: GrabNet, ua: String, icon: ImageVector) {
    val c = Cookies.colors
    val bmp by produceState<Bitmap?>(net.cachedMediaThumb(item.url), item.url, session.preview) {
        value = net.cachedMediaThumb(item.url)
        if (value == null) value = net.mediaThumbnail(item, item.poster.ifEmpty { session.preview }, session.refererOf(item.url), ua, 160)
    }
    val audio = item.kind == GrabKind.AUDIO
    Box(
        Modifier.width(if (audio) 48.dp else 68.dp).height(48.dp).clip(RoundedCornerShape(13.dp)).background(c.fill),
        contentAlignment = Alignment.Center,
    ) {
        val b = bmp
        if (b != null) {
            Image(b.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(
                Modifier.align(Alignment.BottomStart).padding(4.dp).size(18.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(11.dp))
            }
        } else {
            Icon(icon, null, tint = c.accentStrong, modifier = Modifier.size(22.dp))
        }
    }
}

/**
 * "Choose a quality": the one thing that was tapped, and each quality, size or format it comes in, once. The best
 * is chosen already, so Download is all it takes.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun QualitySheet(session: GrabSession, group: GrabGroup, net: GrabNet, ua: String, actions: GrabActions, dismiss: () -> Unit) =
    GlassSheet(androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true), dismiss) {
        QualityChoices(session, group, net, ua, actions, dismiss)
    }

@Composable
internal fun ColumnScope.QualityChoices(session: GrabSession, group: GrabGroup, net: GrabNet, ua: String, actions: GrabActions, dismiss: () -> Unit) {
    val c = Cookies.colors
    val current = session.choice(group)
    // Every file is weighed for the list (a stream's qualities come with their sizes).
    group.choices.map { it.item }.distinctBy { it.url }.forEach { v -> androidx.compose.runtime.key(v.url) { Weigh(session, v, net, ua) } }
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        QualityPicture(session, current.item, net, ua)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(breakable(Grabber.fileName(current.item, session.pageTitle, 0)), style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val length = session.streams[current.item.url]?.seconds?.toLong()?.takeIf { it > 0 }?.let(::clock)
            Text(listOfNotNull(length, UrlUtils.displayHost(current.item.url)).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    Text(
        when (group.kind) { GrabKind.IMAGE -> if (group.alike) "Choose a version" else "Choose a size"; GrabKind.STREAM, GrabKind.VIDEO, GrabKind.AUDIO -> if (GrabGroups.byFormat(group)) "Choose a format" else "Choose a quality"; else -> "Choose a format" },
        style = MaterialTheme.typography.titleSmall, color = c.textSecondary, modifier = Modifier.padding(start = 32.dp, top = 18.dp, bottom = 8.dp),
    )
    Column(
        Modifier.weight(1f, fill = false).elastic(atStart = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        group.choices.forEachIndexed { i, choice ->
            val on = choice.id == current.id
            val shape = RoundedCornerShape(20.dp)
            Row(
                Modifier.fillMaxWidth().clip(shape).background(c.surface).border(2.dp, if (on) c.mark else Color.Transparent, shape)
                    .tap(buzz = Buzz.TICK, scaleTo = ROW_PRESS) {
                        val marked = session.isSelected(group)
                        session.setChoice(group, choice.id)
                        if (marked) session.select(group, true)
                    }
                    .semantics { this.selected = on; role = androidx.compose.ui.semantics.Role.RadioButton }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(20.dp).border(2.dp, if (on) c.mark else c.textTertiary, CircleShape), contentAlignment = Alignment.Center) {
                    if (on) Box(Modifier.size(10.dp).clip(CircleShape).background(c.mark))
                }
                Spacer(Modifier.width(12.dp))
                // Look-alikes can have another background or crop: only a picture tells which is which.
                if (group.alike && group.kind == GrabKind.IMAGE) {
                    VersionPicture(session, choice.item, net, ua)
                    Spacer(Modifier.width(12.dp))
                }
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(choice.label, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1)
                    if (i == 0 && group.choices.size > 1 && choice.label != "Best available") {
                        Spacer(Modifier.width(8.dp))
                        Text("Best", style = MaterialTheme.typography.labelSmall, color = c.onMark,
                            modifier = Modifier.clip(CircleShape).background(c.mark).padding(horizontal = 7.dp, vertical = 2.dp))
                    }
                    if (choice.detail.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        Text(choice.detail, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (choice.bytes <= 0 && !session.measured(choice.item)) Text("checking\u2026", style = MaterialTheme.typography.bodySmall, color = c.textTertiary, maxLines = 1)
                if (choice.bytes > 0) Text((if (choice.estimated) "about " else "") + formatBytes(choice.bytes), style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1)
            }
        }
    }
    val info = session.streams[current.item.url]
    val warning = when {
        info?.live == true -> "This is live. It can be saved once it has ended."
        info?.protectedStream == true -> "This video is copy-protected, so it can't be saved."
        "no sound" in current.detail -> "The page sends the sound separately. Play the video for a moment and scan again for a version with sound."
        else -> null
    }
    if (warning != null) Text(warning, style = MaterialTheme.typography.bodySmall, color = c.danger, modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 10.dp))
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        WideButton(("Download " + if (group.choices.size > 1) current.label.let { if (it == "Best available") "the best" else it } else "").trim(), info?.live != true && info?.protectedStream != true) {
            dismiss()
            actions.downloadOne(current)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (current.item.kind != GrabKind.FILE) QuietPill("Preview", { dismiss(); actions.openInTab(current.item.url) }, icon = Icons.Rounded.Search)
            val marked = session.isSelected(group)
            QuietPill(if (marked) "Remove from selection" else "Select more", { session.select(group, !marked); dismiss() }, icon = Icons.Rounded.Check)
        }
    }
}

/** The thing itself, small, at the top of the list of its qualities. */
@Composable
private fun QualityPicture(session: GrabSession, item: GrabItem, net: GrabNet, ua: String) {
    val c = Cookies.colors
    if (item.isMedia) { MediaThumb(session, item, net, ua, if (item.kind == GrabKind.AUDIO) Icons.Rounded.Audiotrack else Icons.Rounded.Videocam); return }
    val bmp = if (item.kind == GrabKind.IMAGE) pictureOf(session, item, net, ua) else null
    Box(Modifier.size(56.dp).clip(RoundedCornerShape(13.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) {
        bmp?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            ?: Icon(if (item.kind == GrabKind.IMAGE) Icons.Rounded.Image else Icons.AutoMirrored.Rounded.InsertDriveFile, null, tint = c.accentStrong, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun pictureOf(session: GrabSession, item: GrabItem, net: GrabNet, ua: String): Bitmap? {
    val shown = session.shownFrom(item)
    val bmp by produceState<Bitmap?>(net.cachedThumb(shown), shown) {
        value = net.cachedThumb(shown) ?: net.thumbnail(shown, session.refererOf(shown), ua, 260)
    }
    return bmp
}

/** One of the versions in the list, small. */
@Composable
private fun VersionPicture(session: GrabSession, item: GrabItem, net: GrabNet, ua: String) {
    val bmp = pictureOf(session, item, net, ua)
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Cookies.colors.surface)) {
        if (bmp != null) Image(bmp.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun SelectionBar(actions: GrabActions, session: GrabSession, chosen: List<GrabChoice>) {
    val c = Cookies.colors
    val count = chosen.size
    val amounts = chosen.map { it.bytes.coerceAtLeast(0L) }
    val bytes = amounts.sum()
    // Not everything has been weighed yet.
    val prefix = if (amounts.any { it == 0L }) "At least " else "About "
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .glass(RoundedCornerShape(50), fallback = c.raised, tint = glassTint(0.10f), blur = 12.dp, fallbackShadow = 12.dp)
            .padding(start = 24.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).tap(onClickLabel = "Review selected items") {
            session.reviewSelected()
        }.heightIn(min = 44.dp), verticalArrangement = Arrangement.Center) {
            Text("$count selected", style = MaterialTheme.typography.titleSmall, color = c.text)
            if (bytes > 0) Text(prefix + formatBytes(bytes), style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        Text(
            "Clear", style = MaterialTheme.typography.labelLarge, color = c.text,
            modifier = Modifier.clip(CircleShape).tap { session.clearSelection() }.padding(horizontal = 14.dp, vertical = 11.dp),
        )
        AccentPill("Download", actions.download, icon = Icons.Rounded.Download)
    }
}
