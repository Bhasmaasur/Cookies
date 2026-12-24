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
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.Videocam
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cookies.browser.BrowserController
import app.cookies.browser.GrabFilter
import app.cookies.browser.GrabSort
import app.cookies.browser.GrabSession
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.browser.WebViewFactory
import app.cookies.browser.grabber.GrabGroup
import app.cookies.browser.grabber.GrabGroups
import app.cookies.browser.grabber.GrabItem
import app.cookies.browser.grabber.GrabKind
import app.cookies.browser.grabber.GrabNet
import app.cookies.browser.grabber.Grabber
import app.cookies.browser.ui.theme.Cookies

private enum class Section(val title: String) { VIDEO("Videos"), AUDIO("Audio"), IMAGES("Pictures"), FILES("Files") }

private fun sectionOf(k: GrabKind) = when (k) {
    GrabKind.VIDEO, GrabKind.STREAM -> Section.VIDEO
    GrabKind.AUDIO -> Section.AUDIO
    GrabKind.IMAGE -> Section.IMAGES
    GrabKind.FILE -> Section.FILES
}

private fun GrabFilter.accepts(k: GrabKind) = when (this) {
    GrabFilter.ALL -> true
    GrabFilter.VIDEO -> k == GrabKind.VIDEO || k == GrabKind.STREAM
    GrabFilter.AUDIO -> k == GrabKind.AUDIO
    GrabFilter.IMAGES -> k == GrabKind.IMAGE
    GrabFilter.FILES -> k == GrabKind.FILE
}

private fun GrabSession.results(groups: List<GrabGroup>): List<GrabGroup> {
    val query = search.trim()
    val matches = groups.filter { g ->
        (!selectedOnly || isSelected(g)) && (!multipleOnly || g.count > 1) &&
            (!hideSmall || isSelected(g) || g.variants.any { v ->
                val d = dims[v.url]
                !Grabber.isSmall(if (d == null) v else v.copy(width = d.first, height = d.second), sizes[v.url])
            }) && (query.isEmpty() || g.variants.any { v ->
                v.label.contains(query, true) || Grabber.fileName(v, pageTitle, 0).contains(query, true) ||
                    GrabGroups.describe(v, dims[v.url], GrabGroups.master(v)).contains(query, true) ||
                    UrlUtils.displayHost(v.url).contains(query, true)
            })
    }
    return matches
}

private fun GrabSession.ordered(list: List<GrabGroup>): List<GrabGroup> {
    fun bytes(v: GrabItem) = sizes[v.url]?.takeIf { it > 0 } ?: v.sizeHint
    return when (sort) {
        GrabSort.PAGE -> list
        GrabSort.SIZE -> list.sortedByDescending { bytes(pick(it)) }
        GrabSort.NAME -> list.sortedBy { Grabber.fileName(pick(it), pageTitle, 0).lowercase() }
        GrabSort.QUALITY -> list.map { g ->
            val v = pick(g)
            val quality = when {
                GrabGroups.master(v) -> Int.MAX_VALUE
                v.kind == GrabKind.AUDIO -> GrabGroups.bitrateOf(v.url)
                v.kind == GrabKind.IMAGE -> dims[v.url]?.let { maxOf(it.first, it.second) } ?: GrabGroups.resolution(v)
                else -> GrabGroups.resolution(v)
            }
            Triple(g, quality, bytes(v))
        }.sortedWith(compareByDescending<Triple<GrabGroup, Int, Long>> { it.second }.thenByDescending { it.third }).map { it.first }
    }
}

/** What the Grabber screen can ask the browser to do. */
class GrabActions(val back: () -> Unit, val rescan: () -> Unit, val openInTab: (String) -> Unit, val download: () -> Unit)

@Composable
fun GrabberScreen(controller: BrowserController, session: GrabSession) {
    val context = LocalContext.current
    val ua = remember { WebViewFactory.userAgent(context, false) }
    val actions = remember(controller, session) {
        GrabActions(
            back = { controller.closeScreen() }, rescan = { controller.rescanGrabber() },
            openInTab = { controller.previewFromGrabber(it) }, download = { controller.downloadGrabbed(session) },
        )
    }
    GrabberContent(session, controller.app.grabNet, ua, actions)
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
    val selectedItems = session.selectedItems(all)
    if (toolsOpen) GrabTools(session) { toolsOpen = false }

    Box(Modifier.fillMaxSize().background(c.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            TopBar("Grabber", onBack = actions.back) {
                RoundIconButton(if (session.searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                    if (session.searchOpen) "Close search" else "Search results", {
                        session.searchOpen = !session.searchOpen
                        session.search = ""
                    }, tint = c.textSecondary)
                RoundIconButton(Icons.Rounded.FilterList, "Filter and sort", { toolsOpen = true },
                    tint = if (session.multipleOnly || session.selectedOnly || session.sort != GrabSort.QUALITY) c.accentStrong else c.textSecondary)
                RoundIconButton(Icons.Rounded.Refresh, "Scan again", actions.rescan, tint = c.textSecondary)
            }
            if (session.searchOpen) Box(Modifier.padding(horizontal = 16.dp)) {
                FieldBox(session.search, { session.search = it.take(100) }, "Name, format, quality or site")
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    UrlUtils.displayHost(session.pageUrl) + if (!session.scanning) " · ${visible.size} found" else "",
                    style = MaterialTheme.typography.bodySmall, color = c.textSecondary,
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (!session.scanning && visible.isNotEmpty()) {
                    Text("Select best", style = MaterialTheme.typography.labelLarge, color = c.accentStrong,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).tap { session.pickBest(visible) }.padding(10.dp))
                }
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
            FormatPicker(session, live, net, ua, actions.openInTab, onDismiss = { picking = null })
        }
        AnimatedVisibility(
            visible = selectedItems.isNotEmpty() && !session.scanning,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(tween(150)),
            exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(150)),
        ) {
            SelectionBar(actions, session, selectedItems)
        }
    }
}

@Composable
private fun GrabTools(session: GrabSession, close: () -> Unit) {
    val c = Cookies.colors
    androidx.compose.material3.AlertDialog(
        onDismissRequest = close, containerColor = glassPopupColor(c.raised), modifier = Modifier.glassDialog(),
        title = { Text("Filter and sort", color = c.text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Sort by", color = c.textSecondary, style = MaterialTheme.typography.labelMedium)
                GrabSort.entries.forEach { order ->
                    GrabOption(order.label, session.sort == order) { session.sort = order }
                }
                Spacer(Modifier.height(12.dp))
                Text("Show", color = c.textSecondary, style = MaterialTheme.typography.labelMedium)
                GrabOption("Multiple versions only", session.multipleOnly) { session.multipleOnly = !session.multipleOnly }
                GrabOption("Selected only", session.selectedOnly) { session.selectedOnly = !session.selectedOnly }
                GrabOption("Hide small pictures", session.hideSmall) { session.hideSmall = !session.hideSmall }
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = {
                session.sort = GrabSort.QUALITY
                session.filter = GrabFilter.ALL
                session.search = ""
                session.selectedOnly = false
                session.multipleOnly = false
                session.hideSmall = false
                close()
            }) { Text("Show all", color = c.accentStrong) }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = tapped(action = close)) { Text("Done", color = c.accentStrong) } },
    )
}

@Composable
private fun GrabOption(title: String, on: Boolean, change: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).tap { change() }.heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f), color = Cookies.colors.text)
        SelectDot(on)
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
        Box(Modifier.width(1.dp).height(22.dp).background(c.border))
        Chip("Hide small", session.hideSmall, icon = Icons.Rounded.FilterList) { session.hideSmall = !session.hideSmall }
        if (session.multipleOnly) Chip("Multiple versions", true) { session.multipleOnly = false }
        if (session.selectedOnly || session.selected.isNotEmpty()) Chip("Selected", session.selectedOnly) {
            if (session.selectedOnly) session.selectedOnly = false else session.reviewSelected()
        }
    }
}

@Composable
private fun Chip(text: String, on: Boolean, icon: ImageVector? = null, onClick: () -> Unit) {
    val c = Cookies.colors
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(if (on) c.accent else c.surface).tap(onClick = onClick, buzz = Buzz.TICK)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (on) c.onAccent else c.textSecondary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (on) c.onAccent else c.text)
    }
}

@Composable
private fun CenterNote(breathing: Boolean, title: String, body: String?, modifier: Modifier) {
    val c = Cookies.colors
    Column(modifier.elasticArea().fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        CookieMark(44.dp, breathing = breathing)
        Spacer(Modifier.height(16.dp))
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
        columns = GridCells.Fixed(3),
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
                    Text(section.title, style = MaterialTheme.typography.titleMedium, color = c.text)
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

@Composable
private fun SelectDot(selected: Boolean, modifier: Modifier = Modifier, onDark: Boolean = false) {
    val c = Cookies.colors
    Box(
        modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (selected) c.accent else if (onDark) Color.Black.copy(alpha = 0.25f) else Color.Transparent)
            .border(1.6.dp, if (selected) c.accent else if (onDark) Color.White.copy(alpha = 0.9f) else c.textTertiary, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.Check, null, tint = c.onAccent, modifier = Modifier.size(16.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GrabTile(actions: GrabActions, session: GrabSession, group: GrabGroup, net: GrabNet, ua: String, modifier: Modifier, onFormats: (GrabGroup) -> Unit) {
    val c = Cookies.colors
    val item = session.pick(group)
    val selected = session.isSelected(group)
    val bmp by produceState<Bitmap?>(net.cachedThumb(item.url), item.url) {
        value = net.cachedThumb(item.url)
        if (value == null) value = net.thumbnail(item.url, session.pageUrl, ua, 260)
        net.cachedSize(item.url)?.let { if (it > 0) session.sizes[item.url] = it }
        net.cachedDigest(item.url)?.let { session.imageDigests[item.url] = it }
        net.cachedDims(item.url)?.let { session.dims[item.url] = it }
    }
    val dims = if (item.width > 0 && item.height > 0) item.width to item.height else session.dims[item.url]
    val label = dims?.let { "${it.first}×${it.second}" } ?: session.sizes[item.url]?.let { formatBytes(it) }
    Box(
        modifier
            .aspectRatio(1f)
            .glassSurface(RoundedCornerShape(14.dp), c.surface)
            .tap(buzz = Buzz.TICK, onLongClick = { actions.openInTab(item.url) }) {
                session.select(group, !selected)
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
        if (selected) Box(Modifier.fillMaxSize().border(3.dp, c.accent, RoundedCornerShape(14.dp)))
        SelectDot(selected, Modifier.align(Alignment.TopEnd).padding(7.dp), onDark = true)
        if (label != null) {
            Text(
                label, color = Color.White, fontSize = 10.sp, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }
        if (group.count > 1) {
            // The same picture in other sizes and formats: one tile, and this opens the list of them.
            Row(
                Modifier.align(Alignment.TopStart).padding(6.dp).clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.55f)).tap(buzz = Buzz.TAP, onClickLabel = "Choose a size") { onFormats(group) }
                    .padding(start = 6.dp, end = 3.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${group.count}", color = Color.White, fontSize = 10.sp, style = MaterialTheme.typography.labelSmall)
                Icon(Icons.Rounded.UnfoldMore, null, tint = Color.White, modifier = Modifier.size(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GrabRow(actions: GrabActions, session: GrabSession, group: GrabGroup, net: GrabNet, ua: String, modifier: Modifier, onFormats: (GrabGroup) -> Unit) {
    val c = Cookies.colors
    val item = session.pick(group)
    val selected = session.isSelected(group)
    LaunchedEffect(item.url) {
        if (session.sizes[item.url] != null) return@LaunchedEffect
        if (item.byLabel) {
            // A button such as "EPUB, 545 KB" on a "/dl/…" address: sites often count every visit to
            // those as a download (or the address works once), so the size comes from the button.
            if (item.sizeHint > 0) session.estimated[item.url] = true
            session.sizes[item.url] = item.sizeHint
            return@LaunchedEffect
        }
        if (item.kind == GrabKind.STREAM && item.dash) {
            session.sizes[item.url] = -1L // the download engine reads DASH playlists; no estimate here
        } else if (item.kind == GrabKind.STREAM) {
            val est = net.streamSize(item.url, session.pageUrl, ua)
            if (est != null) session.estimated[item.url] = true
            session.sizes[item.url] = est ?: -1L
        } else {
            session.sizes[item.url] = net.size(item.url, session.pageUrl, ua) ?: -1L
        }
    }
    val icon = when (item.kind) {
        GrabKind.VIDEO -> Icons.Rounded.Videocam
        GrabKind.STREAM -> Icons.Rounded.LiveTv
        GrabKind.AUDIO -> Icons.Rounded.Audiotrack
        else -> Icons.AutoMirrored.Rounded.InsertDriveFile
    }
    val kindLabel = when (item.kind) {
        GrabKind.VIDEO -> "Video"; GrabKind.STREAM -> if (item.dash) "Stream (DASH)" else "Stream (HLS)"; GrabKind.AUDIO -> "Audio"; else -> "File"
    }
    val quality = when {
        group.count > 1 -> null
        item.kind == GrabKind.AUDIO -> GrabGroups.bitrateOf(item.url).takeIf { it > 0 }?.let { "$it kbps" }
        else -> GrabGroups.resolution(item).takeIf { it > 0 }?.let { "${it}p" }
    }
    val known = session.sizes[item.url]
    val size = when {
        known == null -> if (item.isMedia) "checking size\u2026" else null
        known > 0 -> (if (session.estimated[item.url] == true) "about " else "") + formatBytes(known)
        item.isMedia -> "size unknown"
        else -> null
    }
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) c.accentSoft else c.raised)
            .tap(buzz = Buzz.TICK, scaleTo = ROW_PRESS, onLongClick = { actions.openInTab(item.url) }) {
                session.select(group, !selected)
            }
            .padding(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.isMedia) MediaThumb(session, item, net, ua, icon)
        else Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.accentStrong, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(breakable(Grabber.fileName(item, session.pageTitle, 0)), style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(size, quality, kindLabel, item.extension.uppercase().takeIf { it.isNotEmpty() && item.kind != GrabKind.STREAM }, UrlUtils.displayHost(item.url))
                    .joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (group.count > 1) {
                // Other formats and qualities of the same thing, in one list instead of one row each.
                Row(
                    Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).background(c.accentSoft)
                        .tap(buzz = Buzz.TAP, onClickLabel = "Choose a format") { onFormats(group) }
                        .padding(start = 8.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        (if (item == group.best) "Best · " else "") + GrabGroups.describe(item, session.dims[item.url], GrabGroups.master(item)) + " · " + GrabGroups.countLabel(group),
                        style = MaterialTheme.typography.labelMedium, color = c.accentStrong, maxLines = 1,
                    )
                    Icon(Icons.Rounded.UnfoldMore, null, tint = c.accentStrong, modifier = Modifier.size(14.dp))
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        SelectDot(selected)
    }
}

/** A small preview of a video, stream or audio file: a frame, cover art or the page's poster. */
@Composable
private fun MediaThumb(session: GrabSession, item: GrabItem, net: GrabNet, ua: String, icon: ImageVector) {
    val c = Cookies.colors
    val bmp by produceState<Bitmap?>(net.cachedMediaThumb(item.url), item.url, session.preview) {
        value = net.cachedMediaThumb(item.url)
        if (value == null) value = net.mediaThumbnail(item, item.poster.ifEmpty { session.preview }, session.pageUrl, ua, 160)
    }
    val audio = item.kind == GrabKind.AUDIO
    Box(
        Modifier.width(if (audio) 48.dp else 68.dp).height(48.dp).clip(RoundedCornerShape(12.dp)).background(c.accentSoft),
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
 * Every copy of one thing (sizes, formats, qualities), best first, with what tells them apart and
 * their size: pick the one to download.
 */
@Composable
private fun FormatPicker(session: GrabSession, group: GrabGroup, net: GrabNet, ua: String, preview: (String) -> Unit, onDismiss: () -> Unit) {
    val c = Cookies.colors
    val current = session.pick(group)
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = glassPopupColor(c.raised),
        modifier = Modifier.glassDialog(),
        title = {
            Text(
                when (group.kind) { GrabKind.IMAGE -> "Choose a size"; GrabKind.STREAM, GrabKind.VIDEO -> "Choose a quality"; else -> "Choose a format" },
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(Modifier.heightIn(max = 420.dp).elastic().verticalScroll(rememberScrollState())) {
                group.variants.forEachIndexed { i, v ->
                    LaunchedEffect(v.url) {
                        if (session.sizes[v.url] != null || v.byLabel) return@LaunchedEffect
                        session.sizes[v.url] = when {
                            v.kind == GrabKind.STREAM && v.dash -> -1L
                            v.kind == GrabKind.STREAM -> net.streamSize(v.url, session.pageUrl, ua)?.also { session.estimated[v.url] = true } ?: -1L
                            else -> net.size(v.url, session.pageUrl, ua) ?: -1L
                        }
                        if (v.kind == GrabKind.IMAGE && session.dims[v.url] == null) net.cachedDims(v.url)?.let { session.dims[v.url] = it }
                    }
                    val on = v.url == current.url
                    val bytes = session.sizes[v.url]?.takeIf { it > 0 }?.let { (if (session.estimated[v.url] == true) "about " else "") + formatBytes(it) }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (on) c.accentSoft else Color.Transparent)
                            .tap(buzz = Buzz.TICK, scaleTo = ROW_PRESS) {
                                session.choose(group, v)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                GrabGroups.describe(v, session.dims[v.url], isMaster = GrabGroups.master(v)) + if (i == 0) "  · Best" else "",
                                style = MaterialTheme.typography.titleSmall, color = c.text,
                            )
                            Text(
                                listOfNotNull(bytes, UrlUtils.displayHost(v.url)).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (on) Icon(Icons.Rounded.Check, null, tint = c.accentStrong, modifier = Modifier.size(20.dp))
                        if (v.kind != GrabKind.FILE) RoundIconButton(Icons.Rounded.Search, "Preview this version", {
                            onDismiss()
                            preview(v.url)
                        }, tint = c.textSecondary)
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = tapped(action = onDismiss)) { Text("Done", color = c.accentStrong) } },
    )
}

@Composable
private fun SelectionBar(actions: GrabActions, session: GrabSession, selectedItems: List<GrabItem>) {
    val c = Cookies.colors
    val count = selectedItems.size
    val amounts = selectedItems.map { (session.sizes[it.url] ?: it.sizeHint).coerceAtLeast(0L) }
    val bytes = amounts.sum()
    val prefix = if (amounts.any { it == 0L }) "Partial " else "About "
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(12.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(c.text)
            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).tap(onClickLabel = "Review selected items") {
            session.reviewSelected()
        }.heightIn(min = 44.dp), verticalArrangement = Arrangement.Center) {
            Text("$count selected", style = MaterialTheme.typography.titleSmall, color = c.background)
            if (bytes > 0) Text(prefix + formatBytes(bytes), style = MaterialTheme.typography.bodySmall, color = c.background.copy(alpha = 0.7f))
        }
        Text(
            "Clear", style = MaterialTheme.typography.labelLarge, color = c.background.copy(alpha = 0.8f),
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).tap { session.clearSelection() }.padding(horizontal = 12.dp, vertical = 10.dp),
        )
        AccentPill("Download", actions.download, icon = Icons.Rounded.Download)
    }
}
