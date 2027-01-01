package app.cookies.browser.ui

import androidx.compose.ui.composed
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import app.cookies.browser.ui.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cookies.browser.BrowserController
import app.cookies.browser.Sheet
import app.cookies.browser.browser.BrowserTab
import app.cookies.browser.browser.TabGroup
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.ui.theme.Cookies
import androidx.compose.animation.core.animateFloatAsState
import com.kyant.backdrop.backdrops.layerBackdrop
import androidx.compose.foundation.layout.WindowInsets
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay

/** The tab switcher's feedback: through the app's shared haptics (see Haptics.kt). */
private class Haptics(private val buzzer: Buzzer) {
    fun tick() = buzzer.buzz(Buzz.TICK)
    fun pickUp() = buzzer.buzz(Buzz.DRAG_START)
    fun confirm() = buzzer.buzz(Buzz.CONFIRM)
}

@Composable
private fun rememberHaptics(@Suppress("UNUSED_PARAMETER") controller: BrowserController): Haptics {
    val buzzer = LocalBuzzer.current
    return remember(buzzer) { Haptics(buzzer) }
}

/** Tab group colours, picked to sit well with Cookies' warm palette in light and dark. */
private val groupPalette = listOf(
    Color(0xFF3F7CAC), Color(0xFF4E9A6A), Color(0xFF8A5CB8), Color(0xFFC2547E), Color(0xFFC08A2E), Color(0xFF5F6B7A),
)

fun groupColor(group: TabGroup?): Color = groupPalette[((group?.color ?: 0) % groupPalette.size + groupPalette.size) % groupPalette.size]

/** The full-screen tab switcher: a grid of tab cards and tab groups, with search. */
@Composable
fun TabSwitcher(controller: BrowserController) {
    val open = controller.sheet == Sheet.Tabs
    AnimatedVisibility(
        visible = open,
        enter = scaleIn(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.94f) + fadeIn(tween(160)),
        exit = scaleOut(tween(150), targetScale = 0.96f) + fadeOut(tween(140)),
    ) {
        SwitcherContent(controller)
    }
}

private sealed interface Entry {
    data class One(val tab: BrowserTab) : Entry
    data class Group(val group: TabGroup) : Entry
}

@Composable
private fun SwitcherContent(controller: BrowserController) {
    val c = Cookies.colors
    var page by remember { mutableStateOf(0) } // 0 = tabs, 1 = groups
    var query by remember { mutableStateOf("") }
    var tabMenu by remember { mutableStateOf<BrowserTab?>(null) }
    var confirmCloseAll by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    var groupMenu by remember { mutableStateOf<TabGroup?>(null) }
    // "Select tabs": pick several, then group or close them together.
    var selecting by remember { mutableStateOf(false) }
    val picked = remember { androidx.compose.runtime.mutableStateListOf<Long>() }
    val endPicking = { selecting = false; picked.clear() }
    if (selecting) BackHandler { endPicking() }
    val close = { controller.sheet = null; controller.switcherGroupId = null }
    val openGroup = controller.group(controller.switcherGroupId)
    // The group last opened stays on screen while it animates closed.
    var shownGroup by remember { mutableStateOf(openGroup) }
    if (openGroup != null) shownGroup = openGroup
    // The tab grid sinks back a little while a group is open over it, and comes forward as it closes.
    val depth by androidx.compose.animation.core.animateFloatAsState(
        if (openGroup != null) 1f else 0f,
        androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 380f), label = "groupDepth",
    )

    // The cards run from edge to edge; the glass at the top and bottom bends them as they pass.
    val cards = com.kyant.backdrop.backdrops.rememberLayerBackdrop()
    val glass = LocalGlassOn.current && glassSupported()
    val glassSees = if (glass) cards else null
    Box(Modifier.fillMaxSize().frosted(fallback = c.background, wash = c.background.copy(alpha = if (c.isDark) 0.80f else 0.74f), blur = 34.dp)) {
        Column(Modifier.fillMaxSize().then(if (glass) Modifier.layerBackdrop(cards) else Modifier).graphicsLayer {
            val k = 1f - 0.06f * depth
            scaleX = k; scaleY = k; alpha = 1f - 0.5f * depth
        }) {
            val q = query.trim()
            val entries: List<Entry> = when {
                q.isNotEmpty() -> controller.tabs.filter {
                    it.displayTitle.contains(q, true) || (!it.showingHome && it.url.contains(q, true))
                }.map { Entry.One(it) }
                page == 1 -> controller.groups.map { Entry.Group(it) }
                else -> {
                    val seen = HashSet<Long>()
                    controller.tabs.mapNotNull { t ->
                        val g = controller.group(t.groupId)
                        when {
                            g == null -> Entry.One(t)
                            seen.add(g.id) -> Entry.Group(g)
                            else -> null
                        }
                    }
                }
            }
            if (entries.isEmpty()) {
                EmptyNote(
                    when {
                        q.isNotEmpty() -> "No tabs match \u201c$q\u201d"
                        page == 1 -> "No tab groups yet"
                        else -> "No open tabs"
                    },
                    when {
                        page == 1 && q.isEmpty() -> "Touch and hold a tab, drag it onto another and hold until it lights up: let go and the two make a group. " +
                            "Or choose Select tabs in the \u2022\u2022\u2022 menu. A window a site opens joins its page's group by itself."
                        q.isEmpty() && controller.tabs.isEmpty() -> "Tap + to open a new tab"
                        else -> null
                    },
                    Modifier.weight(1f).elasticArea(),
                )
            } else {
                TabGrid(
                    entries, controller,
                    onTab = { controller.selectTab(it); close() },
                    onTabLong = { tabMenu = it },
                    onGroup = { controller.switcherGroupId = it.id },
                    modifier = Modifier.weight(1f),
                    onGroupLong = { groupMenu = it },
                    picking = if (!selecting) null else Picking(
                        picked.toList(),
                        onTab = { t -> if (!picked.remove(t.id)) picked.add(t.id) },
                        onGroup = { g ->
                            val ids = controller.tabsIn(g).map { it.id }
                            if (ids.all { it in picked }) picked.removeAll(ids) else ids.forEach { if (it !in picked) picked.add(it) }
                        },
                    ),
                    canGroup = q.isEmpty(), overlaid = true,
                )
            }
        }

        ScrollEdge(WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 66.dp, atTop = true, modifier = Modifier.align(Alignment.TopCenter).graphicsLayer { alpha = 0.9f * (1f - depth) })
        ScrollEdge(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 84.dp, atTop = false, modifier = Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = 0.8f * (1f - depth) })
        // At the top: find a tab, and what else there is to do.
        androidx.compose.runtime.CompositionLocalProvider(LocalGlassBackdrop provides glassSees) {
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().graphicsLayer { alpha = 1f - depth }.statusBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TabSearch(query, { query = it }, "Search your tabs", Modifier.weight(1f))
            Box {
                GlassCircle(Icons.Rounded.MoreVert, "More", { more = true }, size = 48.dp)
                DropdownMenu(more, { more = false }) {
                    DropdownMenuItem(
                        { Text("Select tabs") },
                        onClick = tapped { more = false; page = 0; selecting = true },
                    )
                    DropdownMenuItem(
                        { Text("New tab group") },
                        onClick = tapped {
                            more = false
                            val t = controller.newTab(select = false)
                            val g = controller.newGroup(listOf(t), name = "Group ${controller.groups.size + 1}")
                            controller.namingGroupId = g.id
                            controller.switcherGroupId = g.id
                        },
                    )
                    if (controller.closedPages.isNotEmpty()) DropdownMenuItem({ Text("Closed tabs") }, onClick = tapped { more = false; controller.sheet = Sheet.ClosedTabs })
                    DropdownMenuItem(
                        { Text("Close all tabs", color = c.danger) },
                        onClick = tapped { more = false; confirmCloseAll = true },
                    )
                }
            }
        }
        if (selecting) {
            // Picking tabs: what to do with them, in place of the new-tab button.
            val chosen = controller.tabs.filter { it.id in picked }
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(12.dp)
                    .glass(RoundedCornerShape(50), fallback = c.raised, fallbackShadow = 8.dp).padding(start = 6.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIconButton(Icons.Rounded.Close, "Stop selecting", endPicking, tint = c.textSecondary)
                Text(
                    if (chosen.isEmpty()) "Select tabs" else "${chosen.size} selected",
                    style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                TextButton(tapped(Buzz.CONFIRM) {
                    val g = controller.groupTabs(chosen)
                    endPicking()
                    if (g != null) { controller.namingGroupId = g.id; controller.switcherGroupId = g.id }
                }, enabled = chosen.isNotEmpty()) {
                    Icon(Icons.Rounded.CreateNewFolder, null, tint = if (chosen.isNotEmpty()) c.accentStrong else c.textTertiary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Group", color = if (chosen.isNotEmpty()) c.accentStrong else c.textTertiary)
                }
                TextButton(tapped(Buzz.CONFIRM) { controller.closeTabs(chosen); endPicking() }, enabled = chosen.isNotEmpty()) {
                    Text("Close", color = if (chosen.isNotEmpty()) c.danger else c.textTertiary)
                }
            }
        } else {
            // At the bottom: a new tab, all tabs or groups, and back to the page.
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().graphicsLayer { alpha = 1f - depth }.navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                NewTabButton(Modifier) { controller.openNewTab(); close() }
                GlassGroup(height = 54.dp) {
                    SegmentIcon(page == 0, "Tabs", { page = 0 }) { TabCountGlyph(controller.tabs.size, if (page == 0) c.text else c.textSecondary) }
                    SegmentIcon(page == 1, "Tab groups", { page = 1 }) {
                        Icon(Icons.Rounded.GridView, null, tint = if (page == 1) c.text else c.textSecondary, modifier = Modifier.size(22.dp))
                    }
                }
                GlassCircle(Icons.Rounded.Check, "Back to page", close, size = 54.dp)
            }
        }
        }

        if (openGroup != null) BackHandler { controller.switcherGroupId = null }
        // Opening a group grows it out of the grid like a folder; closing shrinks it back in.
        AnimatedVisibility(
            visible = openGroup != null,
            enter = androidx.compose.animation.scaleIn(
                androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 420f), initialScale = 0.82f,
            ) + androidx.compose.animation.fadeIn(tween(180)),
            exit = androidx.compose.animation.scaleOut(tween(200), targetScale = 0.86f) + androidx.compose.animation.fadeOut(tween(180)),
        ) {
            shownGroup?.let { g ->
                GroupDetail(controller, g, onTab = { controller.selectTab(it); close() }, onTabLong = { tabMenu = it }, onBack = { controller.switcherGroupId = null }, closeSwitcher = close)
            }
        }
    }

    tabMenu?.let { t -> TabOptions(controller, t) { tabMenu = null } }
    groupMenu?.let { g -> GroupOptions(controller, g) { groupMenu = null } }
    if (confirmCloseAll) {
        AlertDialog(
            onDismissRequest = { confirmCloseAll = false },
            title = { Text("Close all ${controller.tabs.size} tabs?") },
            text = { Text("Tab groups close too.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary) },
            confirmButton = { TextButton(tapped { confirmCloseAll = false; controller.closeAllTabs() }) { Text("Close all", color = c.danger) } },
            dismissButton = { TextButton(tapped { confirmCloseAll = false }) { Text("Cancel", color = c.textSecondary) } },
        )
    }
}

@Composable
private fun SegmentIcon(on: Boolean, label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    val c = Cookies.colors
    val bg by animateColorAsState(if (on) c.fillStrong else c.fillStrong.copy(alpha = 0f), tween(200), label = "seg")
    Box(
        Modifier.size(width = 66.dp, height = 46.dp).clip(RoundedCornerShape(50)).background(bg).tap(onClickLabel = label, onClick = onClick, buzz = Buzz.TICK),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun TabCountGlyph(count: Int, color: Color) {
    Box(Modifier.size(22.dp).border(1.8.dp, color, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
        Text(if (count > 99) ":)" else count.toString(), color = color, fontSize = 11.sp, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun TabSearch(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier) {
    val c = Cookies.colors
    Row(
        modifier.height(48.dp).glass(RoundedCornerShape(50), fallback = c.raised, fallbackShadow = 6.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = c.textTertiary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.textTertiary)
            BasicTextField(
                value, onChange, singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
                cursorBrush = SolidColor(c.accentStrong),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) RoundIconButton(Icons.Rounded.Close, "Clear search", { onChange("") }, tint = c.textTertiary, size = 34.dp, iconSize = 18.dp)
    }
}

@Composable
private fun EmptyNote(title: String, body: String?, modifier: Modifier) = NothingHere(title, body, modifier)

/** In the tab switcher's "Select tabs": which tabs are picked, and what tapping a card or a group does. */
private class Picking(val ids: List<Long>, val onTab: (BrowserTab) -> Unit, val onGroup: (TabGroup) -> Unit)

@Composable
private fun TabGrid(
    entries: List<Entry>,
    controller: BrowserController,
    onTab: (BrowserTab) -> Unit,
    onTabLong: (BrowserTab) -> Unit,
    onGroup: (TabGroup) -> Unit,
    modifier: Modifier,
    header: (@Composable () -> Unit)? = null,
    onGroupLong: (TabGroup) -> Unit = {},
    picking: Picking? = null,
    /** Dropping a tab on another makes a group; not inside a group's own page. */
    canGroup: Boolean = true,
    /** Glass floats over the first and last cards: room for it, inside what scrolls. */
    overlaid: Boolean = false,
) {
    val haptics = rememberHaptics(controller)
    // It opens where you are: with many tabs, the one you came from was somewhere far below.
    val here = remember { entries.indexOfFirst { e -> when (e) { is Entry.One -> e.tab.id == controller.currentId; is Entry.Group -> controller.current?.groupId == e.group.id } } }
    val gridState = rememberLazyGridState(initialFirstVisibleItemIndex = if (here < 4) 0 else here - 2 + if (header != null) 1 else 0)
    // Long-press a tab card, then drag it: over the edge of another card it moves there; held over the
    // middle of another tab or a group for a moment, that card lights up and letting go groups them.
    // A long-press without moving opens the tab's options.
    var dragKey by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var dragMoved by remember { mutableStateOf(false) }
    var hover by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // card under the dragged one; true: its middle
    var mergeKey by remember { mutableStateOf<String?>(null) }
    val currentEntries by rememberUpdatedState(entries)
    fun keyOf(e: Entry) = when (e) { is Entry.One -> "t${e.tab.id}"; is Entry.Group -> "g${e.group.id}" }
    fun draggedTab() = (currentEntries.firstOrNull { keyOf(it) == dragKey } as? Entry.One)?.tab
    fun reorderOnto(targetKey: String) {
        val info = gridState.layoutInfo.visibleItemsInfo
        val me = info.firstOrNull { it.key == dragKey } ?: return
        val target = info.firstOrNull { it.key == targetKey } ?: return
        val dragged = draggedTab() ?: return
        val over = currentEntries.firstOrNull { keyOf(it) == targetKey } ?: return
        val moved = when (over) {
            is Entry.One -> controller.moveTab(dragged, controller.tabs.indexOf(over.tab))
            is Entry.Group -> controller.moveTabPastGroup(dragged, over.group)
        }
        if (moved) {
            // The card now sits where the target was: keep it under the finger.
            dragOffset += Offset((me.offset.x - target.offset.x).toFloat(), (me.offset.y - target.offset.y).toFloat())
            haptics.tick()
        }
    }
    fun onDrag(amount: Offset) {
        val key = dragKey ?: return
        dragOffset += amount
        if (dragOffset.getDistance() > 24f) dragMoved = true
        val info = gridState.layoutInfo.visibleItemsInfo
        val me = info.firstOrNull { it.key == key } ?: return
        val center = Offset(me.offset.x + me.size.width / 2f, me.offset.y + me.size.height / 2f) + dragOffset
        val target = info.firstOrNull {
            it.key != key && (it.key as? String)?.let { k -> k.startsWith("t") || k.startsWith("g") } == true &&
                center.x >= it.offset.x && center.x <= it.offset.x + it.size.width &&
                center.y >= it.offset.y && center.y <= it.offset.y + it.size.height
        }
        val now = target?.let {
            val inX = center.x - it.offset.x in it.size.width * 0.22f..it.size.width * 0.78f
            val inY = center.y - it.offset.y in it.size.height * 0.22f..it.size.height * 0.78f
            (it.key as String) to (canGroup && inX && inY)
        }
        if (now != hover) {
            hover = now
            // Off the middle of the lit card (or onto another): no group on release any more.
            if (mergeKey != null && (now?.second != true || mergeKey != now.first)) mergeKey = null
        }
    }
    // What happens depends on how long the dragged card stays: a moment over an edge moves it there,
    // a little longer over the middle readies the group.
    androidx.compose.runtime.LaunchedEffect(hover, dragKey) {
        val h = hover ?: return@LaunchedEffect
        if (dragKey == null) return@LaunchedEffect
        if (h.second) {
            kotlinx.coroutines.delay(420)
            mergeKey = h.first
            haptics.tick()
        } else {
            kotlinx.coroutines.delay(120)
            reorderOnto(h.first)
            hover = null
        }
    }
    fun drop() {
        val dragged = draggedTab()
        val onto = mergeKey?.let { k -> currentEntries.firstOrNull { keyOf(it) == k } }
        if (dragged != null && onto != null) when (onto) {
            is Entry.One -> controller.groupTogether(dragged, onto.tab)
            is Entry.Group -> controller.dropIntoGroup(dragged, onto.group)
        }
        dragKey = null; dragOffset = Offset.Zero; hover = null; mergeKey = null
    }
    val clock = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val gesture = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        state = gridState,
        modifier = modifier.fillMaxWidth().elastic(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = if (overlaid) clock + 76.dp else 6.dp, bottom = gesture + 96.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (header != null) item(span = { GridItemSpan(maxLineSpan) }) { header() }
        items(entries, key = { e -> when (e) { is Entry.One -> "t${e.tab.id}"; is Entry.Group -> "g${e.group.id}" } }) { e ->
            val key = keyOf(e)
            // The card a dragged tab will group with grows a little and lights up.
            val target by androidx.compose.animation.core.animateFloatAsState(if (mergeKey == key) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "dropTarget")
            val lit = Modifier.graphicsLayer { val k = 1f + 0.05f * target; scaleX = k; scaleY = k }
                .then(if (mergeKey == key) Modifier.border(3.dp, Cookies.colors.mark, RoundedCornerShape(26.dp)) else Modifier)
            when (e) {
                is Entry.One -> {
                    val dragging = dragKey == key
                    val picked = picking?.ids?.contains(e.tab.id)
                    Box(lit) {
                        TabCard(
                            e.tab, picking == null && e.tab.id == controller.currentId, controller.group(e.tab.groupId),
                            onClick = { if (picking != null) picking.onTab(e.tab) else onTab(e.tab) },
                            onClose = { haptics.confirm(); controller.closeTab(e.tab, undoable = true) },
                            modifier = (if (dragging) Modifier.zIndex(1f).graphicsLayer {
                                translationX = dragOffset.x; translationY = dragOffset.y
                                val k = if (mergeKey != null) 0.9f else 1.05f
                                scaleX = k; scaleY = k
                            } else Modifier.animateItem())
                                .then(if (picking != null) Modifier else Modifier.pointerInput(key) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { dragKey = key; dragOffset = Offset.Zero; dragMoved = false; mergeKey = null; haptics.pickUp() },
                                        onDrag = { change, amount -> change.consume(); onDrag(amount) },
                                        onDragEnd = {
                                            if (!dragMoved) { dragKey = null; dragOffset = Offset.Zero; onTabLong(e.tab) } else drop()
                                        },
                                        onDragCancel = { dragKey = null; dragOffset = Offset.Zero; hover = null; mergeKey = null },
                                    )
                                }),
                            lift = if (dragging) 18.dp else 0.dp,
                            strength = if (dragging && mergeKey != null) 0.85f else 1f,
                        )
                        if (picked != null) PickMark(picked, Modifier.align(Alignment.TopEnd).padding(8.dp))
                    }
                }
                is Entry.Group -> {
                    val members = controller.tabsIn(e.group)
                    Box(lit.then(Modifier.animateItem())) {
                        GroupCard(
                            e.group, members, picking == null && controller.current?.groupId == e.group.id,
                            onClick = { if (picking != null) picking.onGroup(e.group) else onGroup(e.group) },
                            onClose = { haptics.confirm(); controller.closeGroup(e.group, undoable = true) },
                            onLongClick = if (picking == null) ({ onGroupLong(e.group) }) else null,
                        )
                        if (picking != null) PickMark(members.isNotEmpty() && members.all { it.id in picking.ids }, Modifier.align(Alignment.TopEnd).padding(8.dp))
                    }
                }
            }
        }
    }
}

/** The tick on a card picked in "Select tabs". */
@Composable
private fun PickMark(on: Boolean, modifier: Modifier) {
    val c = Cookies.colors
    Box(
        modifier.size(26.dp).clip(CircleShape).background(if (on) c.mark else Color.Black.copy(alpha = 0.3f))
            .border(1.8.dp, if (on) c.mark else Color.White.copy(alpha = 0.9f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (on) Icon(Icons.Rounded.Check, null, tint = c.onMark, modifier = Modifier.size(17.dp))
    }
}

/** Swipe a card left or right to close it, like Chrome and Brave: past a third of its width it flies off. */
private fun Modifier.swipeToClose(key: Any, onClose: () -> Unit): Modifier = composed {
    val offset = remember(key) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var width by remember { mutableStateOf(1f) }
    val currentOnClose by rememberUpdatedState(onClose)
    this
        .onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }
        .graphicsLayer {
            translationX = offset.value
            alpha = 1f - (abs(offset.value) / width).coerceIn(0f, 1f) * 0.8f
        }
        .draggable(
            orientation = Orientation.Horizontal,
            state = rememberDraggableState { d -> scope.launch { offset.snapTo(offset.value + d) } },
            onDragStopped = { velocity ->
                val gone = abs(offset.value) > width / 3 || abs(velocity) > 2200f
                if (gone) {
                    val dir = if (offset.value + velocity * 0.05f >= 0) 1f else -1f
                    offset.animateTo(dir * width * 1.4f, tween(160))
                    currentOnClose()
                } else {
                    offset.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium))
                }
            },
        )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabCard(
    tab: BrowserTab,
    selected: Boolean,
    group: TabGroup?,
    onClick: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** How high the card is held, while it's dragged. */
    lift: Dp = 0.dp,
    /** Less than 1: the card shows what it's held over. */
    strength: Float = 1f,
) {
    val c = Cookies.colors
    val shape = RoundedCornerShape(26.dp)
    val touches = remember { MutableInteractionSource() }
    // The page is the card; its name stands underneath, on nothing. So the shadow and the ripple are the page's
    // alone: around both, they drew a box round the name.
    Column(
        modifier
            .swipeToClose(tab.id, onClose)
            .aspectRatio(0.70f)
            .tap(ripple = false, touches = touches, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.weight(1f).fillMaxWidth().graphicsLayer { shadowElevation = lift.toPx(); alpha = strength; this.shape = shape; clip = true }.indication(touches, ripple()).border(if (selected) 3.dp else 0.8.dp, if (selected) c.mark else c.text.copy(alpha = 0.12f), shape)) {
            PagePreview(tab, Modifier.fillMaxSize())
            Box(
                Modifier.align(Alignment.TopEnd).padding(7.dp).size(32.dp).clip(CircleShape).background(c.raised.copy(alpha = 0.82f)).glassEdge(CircleShape)
                    .tap(onClickLabel = "Close tab", scaleTo = 0.86f, onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Close, "Close tab", tint = c.text, modifier = Modifier.size(17.dp)) }
        }
        Row(Modifier.graphicsLayer { alpha = strength }.height(34.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (group != null) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(groupColor(group)))
                Spacer(Modifier.width(6.dp))
            }
            if (tab.isPrivate) {
                Box(Modifier.size(17.dp).clip(RoundedCornerShape(5.dp)).background(PrivateSlate), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.VisibilityOff, "Private tab", tint = Color.White, modifier = Modifier.size(11.dp))
                }
            } else if (tab.showingHome) CookieMark(17.dp) else SiteIcon(UrlUtils.displayHost(tab.url), tab.favicon, 18.dp, corner = 5.dp)
            Spacer(Modifier.width(6.dp))
            Text(tab.displayTitle, style = if (selected) MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp) else MaterialTheme.typography.bodySmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PagePreview(tab: BrowserTab, modifier: Modifier) {
    val c = Cookies.colors
    Box(modifier.background(c.raised), contentAlignment = Alignment.Center) {
        val thumb = tab.thumbnail
        when {
            tab.showingHome -> Box(Modifier.fillMaxSize().homeLight(true), contentAlignment = Alignment.Center) { CookieMark(46.dp) }
            thumb != null -> Image(thumb.asImageBitmap(), null, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize())
            else -> SiteIcon(UrlUtils.displayHost(tab.url), tab.favicon, 44.dp, corner = 14.dp)
        }
    }
}

@Composable
private fun GroupCard(
    group: TabGroup, members: List<BrowserTab>, current: Boolean, onClick: () -> Unit, onClose: () -> Unit,
    modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null,
) {
    val c = Cookies.colors
    val color = groupColor(group)
    val shape = RoundedCornerShape(26.dp)
    val touches = remember { MutableInteractionSource() } // the ripple stays off the name, as on a tab's card
    Column(
        modifier
            .swipeToClose("g${group.id}", onClose)
            .aspectRatio(0.70f)
            .tap(ripple = false, touches = touches, onClick = onClick, onLongClick = onLongClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Up to four tabs, as a 2 × 2 mosaic.
        Column(
            Modifier.weight(1f).fillMaxWidth().clip(shape).indication(touches, ripple()).background(c.surface).border(if (current) 3.dp else 1.4.dp, color, shape).padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (row in 0 until 2) {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (col in 0 until 2) {
                        val i = row * 2 + col
                        val t = members.getOrNull(i)
                        val cell = Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(14.dp))
                        when {
                            i == 3 && members.size > 4 -> Box(cell.background(c.fill), contentAlignment = Alignment.Center) {
                                Text("+${members.size - 3}", style = MaterialTheme.typography.titleSmall, color = c.textSecondary)
                            }
                            t != null -> PagePreview(t, cell)
                            else -> Box(cell.background(c.fill))
                        }
                    }
                }
            }
        }
        Row(Modifier.height(34.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(6.dp))
            Text(group.name, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(6.dp))
            Text("${members.size}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
    }
}

/** One group opened up: its tabs, its name (editable), and what you can do with it. */
@Composable
private fun GroupDetail(
    controller: BrowserController,
    group: TabGroup,
    onTab: (BrowserTab) -> Unit,
    onTabLong: (BrowserTab) -> Unit,
    onBack: () -> Unit,
    closeSwitcher: () -> Unit,
) {
    val c = Cookies.colors
    var renaming by remember(group.id) { mutableStateOf(controller.namingGroupId == group.id) }
    if (controller.namingGroupId == group.id) controller.namingGroupId = null
    var confirmClose by remember(group.id) { mutableStateOf(false) }
    var adding by remember(group.id) { mutableStateOf(false) }
    val now = controller.tabsIn(group)
    // Closed or taken apart, the group goes away as it was, not as an empty one with "0 tabs".
    val before = remember(group.id) { arrayOf(now) }
    if (controller.group(group.id) != null) before[0] = now
    val members = before[0]
    Box(Modifier.fillMaxSize().ground()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassCircle(Icons.AutoMirrored.Rounded.ArrowBack, "All tabs", onBack)
                Spacer(Modifier.width(14.dp))
                Box(Modifier.size(12.dp).clip(CircleShape).background(groupColor(group)))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(group.name, style = MaterialTheme.typography.headlineSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (members.size == 1) "1 tab" else "${members.size} tabs", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
                GlassCircle(Icons.Rounded.Edit, "Rename group", { renaming = true })
            }
            Row(
                Modifier.fillMaxWidth().elastic(vertical = false).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (controller.tabs.any { it.groupId != group.id }) ActionChip(Icons.Rounded.Add, "Add tabs") { adding = true }
                ActionChip(Icons.Rounded.LinkOff, "Ungroup") { controller.ungroup(group); onBack() }
                ActionChip(Icons.Rounded.DeleteSweep, "Close group") { confirmClose = true }
            }
            ColorDots(group.color) { controller.setGroupColor(group, it) }
            Spacer(Modifier.height(4.dp))
            // The group's tabs rise into place just after the group opens.
            val appear = remember(group.id) { androidx.compose.animation.core.Animatable(0f) }
            androidx.compose.runtime.LaunchedEffect(group.id) {
                appear.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 300f))
            }
            TabGrid(
                members.map { Entry.One(it) }, controller,
                onTab = onTab, onTabLong = onTabLong, onGroup = {}, canGroup = false,
                modifier = Modifier.weight(1f).graphicsLayer {
                    translationY = (1f - appear.value) * 48.dp.toPx()
                    alpha = appear.value.coerceIn(0f, 1f)
                },
            )
        }
        Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(vertical = 12.dp)) {
            NewTabButton(Modifier) { controller.openNewTab(group); closeSwitcher() }
        }
    }
    if (renaming) {
        var name by remember { mutableStateOf(group.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Name this group") },
            text = { FieldBox(name, { name = it.take(40) }, "Group name") },
            confirmButton = { TextButton(tapped { controller.renameGroup(group, name); renaming = false }) { Text("Save", color = c.accentStrong) } },
            dismissButton = { TextButton(tapped { renaming = false }) { Text("Cancel", color = c.textSecondary) } },
        )
    }
    if (adding) AddTabsDialog(controller, group) { adding = false }
    if (confirmClose) {
        AlertDialog(
            onDismissRequest = { confirmClose = false },
            title = { Text("Close \u201c${group.name}\u201d?") },
            text = { Text("Its ${members.size} tabs close too.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary) },
            confirmButton = { TextButton(tapped { confirmClose = false; onBack(); controller.closeGroup(group) }) { Text("Close group", color = c.danger) } },
            dismissButton = { TextButton(tapped { confirmClose = false }) { Text("Cancel", color = c.textSecondary) } },
        )
    }
}

@Composable
private fun ActionChip(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = Cookies.colors
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(c.fill).tap(onClick = onClick).padding(horizontal = 15.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.textSecondary, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = c.text)
    }
}

@Composable
private fun NewTabButton(modifier: Modifier, onClick: () -> Unit) {
    val c = Cookies.colors
    Box(
        modifier.size(54.dp).shadow(10.dp, CircleShape, ambientColor = c.mark, spotColor = c.mark).filled(CircleShape, c.mark).pressable(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Add, "New tab", tint = c.onMark, modifier = Modifier.size(27.dp))
    }
}

/** What a long-press on a tab offers: grouping, and closing. */
@Composable
private fun TabOptions(controller: BrowserController, tab: BrowserTab, dismiss: () -> Unit) {
    val c = Cookies.colors
    val current = controller.group(tab.groupId)
    val others = controller.groups.filter { it.id != tab.groupId }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(tab.displayTitle, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                OptionRow(Icons.Rounded.CreateNewFolder, "Add to new group") {
                    val g = controller.newGroup(listOf(tab))
                    dismiss()
                    // Straight to the new group, asking for its name.
                    controller.namingGroupId = g.id
                    controller.switcherGroupId = g.id
                }
                others.forEach { g ->
                    OptionRow(Icons.Rounded.DriveFileMove, "Add to \u201c${g.name}\u201d", dot = groupColor(g)) { controller.moveToGroup(tab, g); dismiss() }
                }
                if (current != null) OptionRow(Icons.Rounded.LinkOff, "Remove from \u201c${current.name}\u201d") { controller.removeFromGroup(tab); dismiss() }
                OptionRow(Icons.Rounded.Close, "Close tab", tint = c.danger) { controller.closeTab(tab, undoable = true); dismiss() }
            }
        },
        confirmButton = { TextButton(tapped(action = dismiss)) { Text("Cancel", color = c.textSecondary) } },
    )
}

/** A group's colour, picked from the six the tab switcher uses. */
@Composable
private fun ColorDots(current: Int, onPick: (Int) -> Unit) {
    val c = Cookies.colors
    Row(Modifier.padding(horizontal = 18.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until app.cookies.browser.GROUP_COLORS) {
            val on = i == current
            val ring by animateColorAsState(if (on) c.text else Color.Transparent, tween(180), label = "ring")
            Box(
                Modifier.size(30.dp).clip(CircleShape).border(2.dp, ring, CircleShape).padding(4.dp).clip(CircleShape)
                    .background(groupPalette[i % groupPalette.size]).tap(onClickLabel = "Colour ${i + 1}", buzz = Buzz.TICK) { onPick(i) },
            )
        }
    }
}

/** Touch and hold a group: what you can do with it, without opening it. */
@Composable
private fun GroupOptions(controller: BrowserController, group: TabGroup, dismiss: () -> Unit) {
    val c = Cookies.colors
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(group.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                ColorDots(group.color) { controller.setGroupColor(group, it) }
                OptionRow(Icons.Rounded.Edit, "Rename") { dismiss(); controller.namingGroupId = group.id; controller.switcherGroupId = group.id }
                OptionRow(Icons.Rounded.Add, "New tab in this group") { dismiss(); controller.openNewTab(group); controller.sheet = null }
                OptionRow(Icons.Rounded.LinkOff, "Ungroup") { controller.ungroup(group); dismiss() }
                OptionRow(Icons.Rounded.DeleteSweep, "Close group", tint = c.danger) { controller.closeGroup(group, undoable = true); dismiss() }
            }
        },
        confirmButton = { TextButton(tapped(action = dismiss)) { Text("Done", color = c.accentStrong) } },
    )
}

/** Tabs outside a group, to tick and add to it. */
@Composable
private fun AddTabsDialog(controller: BrowserController, group: TabGroup, dismiss: () -> Unit) {
    val c = Cookies.colors
    val others = controller.tabs.filter { it.groupId != group.id }
    val ticked = remember { androidx.compose.runtime.mutableStateListOf<Long>() }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Add to \u201c${group.name}\u201d", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.heightIn(max = 380.dp).elastic().verticalScroll(rememberScrollState())) {
                others.forEach { t ->
                    val on = t.id in ticked
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (on) c.accentSoft else Color.Transparent)
                            .tap(buzz = if (on) Buzz.TOGGLE_OFF else Buzz.TOGGLE_ON, scaleTo = ROW_PRESS) { if (!ticked.remove(t.id)) ticked.add(t.id) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (t.showingHome) CookieMark(22.dp) else SiteIcon(UrlUtils.displayHost(t.url), t.favicon, 22.dp, corner = 6.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.displayTitle, style = MaterialTheme.typography.bodyLarge, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            controller.group(t.groupId)?.let { g -> Text("In \u201c${g.name}\u201d", style = MaterialTheme.typography.bodySmall, color = c.textSecondary) }
                        }
                        PickMark(on, Modifier)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(tapped(Buzz.CONFIRM) { controller.addToGroup(others.filter { it.id in ticked }, group); dismiss() }, enabled = ticked.isNotEmpty()) {
                Text(if (ticked.size > 1) "Add ${ticked.size} tabs" else "Add", color = if (ticked.isNotEmpty()) c.accentStrong else c.textTertiary)
            }
        },
        dismissButton = { TextButton(tapped(action = dismiss)) { Text("Cancel", color = c.textSecondary) } },
    )
}

@Composable
private fun OptionRow(icon: ImageVector, label: String, tint: Color? = null, dot: Color? = null, onClick: () -> Unit) {
    val c = Cookies.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).tap(onClick = onClick, scaleTo = ROW_PRESS).padding(horizontal = 6.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint ?: c.textSecondary, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(14.dp))
        if (dot != null) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint ?: c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** How the group bar looks where it is: on its own, or inside a glass panel, or a floating glass pill. */
enum class StripLook { FLAT, CLEAR, FLOATING }

/**
 * While the open tab is in a group, the group's tabs at the bottom of the screen, as in Brave: ^ opens
 * the group in the tab switcher, each tab is its site's icon in a circle (the open one ringed in the
 * group's colour, with an × to close it), and + adds a tab to the group. Slides away with the bar
 * while you scroll down a page.
 */
@Composable
fun GroupStrip(
    controller: BrowserController, look: StripLook, hidden: Boolean = false, modifier: Modifier = Modifier,
    /** Whether it's there, kept by whoever lays out around it. */
    shown: androidx.compose.animation.core.MutableTransitionState<Boolean> = remember { androidx.compose.animation.core.MutableTransitionState(controller.groupBarShowing && !hidden) }
        .apply { targetState = controller.groupBarShowing && !hidden },
) {
    val tab = controller.current
    val group = tab?.let { controller.group(it.groupId) }
    // The bar slides in when the tab joins a group and away when it leaves; it keeps showing the last
    // group while it goes.
    var last by remember { mutableStateOf<Pair<BrowserTab, TabGroup>?>(null) }
    if (tab != null && group != null) last = tab to group
    AnimatedVisibility(
        visibleState = shown,
        // As long as the address bar's, which comes back with it: the page is laid out again once, after both.
        enter = androidx.compose.animation.expandVertically(tween(200)) + fadeIn(tween(180)),
        exit = androidx.compose.animation.shrinkVertically(tween(180)) + fadeOut(tween(140)),
        modifier = modifier,
    ) {
        last?.let { (t, g) -> GroupStripContent(controller, t, g, look) }
    }
}

@Composable
private fun GroupStripContent(controller: BrowserController, tab: BrowserTab, group: TabGroup, look: StripLook) {
    val c = Cookies.colors
    val members = controller.tabsIn(group)
    val color = groupColor(group)
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    // The open tab stays in sight as you hop between tabs or add one.
    androidx.compose.runtime.LaunchedEffect(tab.id, members.size) {
        val i = members.indexOfFirst { it.id == tab.id }
        if (i >= 0) runCatching { list.animateScrollToItem((i - 1).coerceAtLeast(0)) }
    }
    Column(
        when (look) {
            StripLook.FLAT -> Modifier.fillMaxWidth().background(c.background)
            StripLook.CLEAR -> Modifier.fillMaxWidth()
            StripLook.FLOATING -> Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                .glass(RoundedCornerShape(50), fallback = c.raised, fallbackShadow = 8.dp)
        },
    ) {
        if (look == StripLook.FLAT) Hairline()
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.Rounded.KeyboardArrowUp, "Show the group \u201c${group.name}\u201d", { controller.openTabSwitcher(group.id) }, tint = c.textSecondary)
            androidx.compose.foundation.lazy.LazyRow(
                state = list,
                modifier = Modifier.weight(1f).elastic(vertical = false),
                contentPadding = PaddingValues(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(members.size, key = { members[it].id }) { i ->
                    val t = members[i]
                    StripTab(
                        t, on = t.id == tab.id, color = color,
                        onSelect = { controller.selectTab(t) }, onClose = { controller.closeTab(t, undoable = true) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            Box(
                Modifier.padding(horizontal = 6.dp).size(40.dp).clip(CircleShape).border(1.6.dp, c.textTertiary, CircleShape)
                    .tap(onClickLabel = "New tab in \u201c${group.name}\u201d", scaleTo = 0.88f) { controller.openNewTab(group) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Add, "New tab in this group", tint = c.text, modifier = Modifier.size(24.dp)) }
        }
    }
}

/** One of the group's tabs in the group bar: tap to open it; the open one has an × to close it. */
@Composable
private fun StripTab(t: BrowserTab, on: Boolean, color: Color, onSelect: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val c = Cookies.colors
    // The open tab pops gently as you switch to it.
    val pop by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0.9f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "stripPop")
    val ring by animateColorAsState(if (on) color else Color.Transparent, tween(180), label = "stripRing")
    Box(modifier.size(50.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(42.dp).graphicsLayer { scaleX = pop; scaleY = pop }.clip(CircleShape).background(c.surface)
                .border(2.2.dp, ring, CircleShape)
                .tap(onClickLabel = if (on) "Open tab: ${t.displayTitle}" else "Switch to ${t.displayTitle}", buzz = Buzz.TICK, scaleTo = 0.88f, onClick = onSelect),
            contentAlignment = Alignment.Center,
        ) {
            if (t.showingHome) CookieMark(22.dp) else SiteIcon(UrlUtils.displayHost(t.url), t.favicon, 22.dp, corner = 6.dp)
        }
        // Easier to hit than it looks: the touch area is larger than the badge.
        if (on) Box(
            Modifier.align(Alignment.TopEnd).size(30.dp)
                .tap(onClickLabel = "Close ${t.displayTitle}", buzz = Buzz.CONFIRM, scaleTo = 0.8f, onClick = onClose),
            contentAlignment = Alignment.TopEnd,
        ) {
            Box(
                Modifier.size(20.dp).clip(CircleShape).background(c.text).border(1.5.dp, c.background, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Close, "Close this tab", tint = c.background, modifier = Modifier.size(12.dp)) }
        }
    }
}
