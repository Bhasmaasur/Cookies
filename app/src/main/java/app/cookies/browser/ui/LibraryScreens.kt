package app.cookies.browser.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import app.cookies.browser.ui.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import app.cookies.browser.BrowserController
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.data.Bookmark
import app.cookies.browser.data.HistoryStore
import app.cookies.browser.ui.theme.Cookies
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.platform.LocalDensity

/** Search within a screen: a glass capsule at the bottom, where the thumb is, that rises with the keyboard. */
@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val c = Cookies.colors
    Row(
        modifier.navigationBarsPadding().imePadding().fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .height(50.dp)
            .glass(RoundedCornerShape(50), fallback = c.raised, fallbackShadow = 8.dp)
            .padding(start = 17.dp, end = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.textSecondary)
            BasicTextField(
                value, onChange, singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
                cursorBrush = SolidColor(c.accentStrong),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) RoundIconButton(Icons.Rounded.Close, "Clear", { onChange("") }, tint = c.textSecondary, size = 40.dp, iconSize = 18.dp)
    }
}

@Composable
private fun PageRow(title: String, subtitle: String, first: Boolean, last: Boolean, onClick: () -> Unit, trailing: @Composable () -> Unit) {
    val c = Cookies.colors
    Row(
        Modifier.onCard(first, last).tap(onClick = onClick, scaleTo = 1f).padding(start = 16.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SiteIcon(UrlUtils.displayHost(subtitle.substringBefore(" \u00b7")).ifEmpty { title }, null, 38.dp, corner = 11.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

// ---------------------------------------------------------------- history

fun dayLabel(millis: Long, today: LocalDate = LocalDate.now()): String =
    dayLabel(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate(), today)

private fun dayLabel(d: LocalDate, today: LocalDate): String = when {
    d == today -> "Today"
    d == today.minusDays(1) -> "Yesterday"
    d.year == today.year -> d.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
    else -> d.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault()))
}

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun HistoryScreen(controller: BrowserController) {
    val history = controller.history
    var query by remember { mutableStateOf("") }
    val version = history.version
    val entries = remember(version, query) {
        val q = query.trim()
        history.all().filter { q.isEmpty() || it.url.contains(q, true) || it.title.contains(q, true) }
    }
    HistoryContent(
        entries = entries, query = query, onQuery = { query = it }, hasAny = remember(version) { !history.isEmpty() },
        onBack = { controller.closeScreen() }, onClear = { history.clear() },
        onClearAll = { controller.clearBrowsingData(); controller.showMessage("Browsing data cleared") },
        onOpen = { controller.openUrl(it) }, onDelete = { history.delete(it) },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HistoryContent(
    entries: List<HistoryStore.Entry>,
    query: String,
    onQuery: (String) -> Unit,
    hasAny: Boolean,
    onBack: () -> Unit,
    onClear: () -> Unit,
    onClearAll: () -> Unit,
    onOpen: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val c = Cookies.colors
    var confirm by remember { mutableStateOf(false) }
    // Newest first, so a day's pages stand together: its name is made once, not for every page.
    val groups = remember(entries) {
        val today = LocalDate.now(); val zone = ZoneId.systemDefault()
        entries.groupBy { Instant.ofEpochMilli(it.lastVisit).atZone(zone).toLocalDate() }.mapKeys { (d, _) -> dayLabel(d, today) }
    }
    val state = rememberLazyListState()
    val px = with(LocalDensity.current) { 46.dp.toPx() }
    PageFrame(
        "History", onBack, { state.titleGone(px) },
        // There without any history too: sites can have left cookies and files behind.
        actions = { RoundIconButton(Icons.Rounded.DeleteOutline, "Clear browsing data", { confirm = true }, size = 42.dp) },
        footer = if (hasAny) { { SearchField(query, onQuery, "Search history", Modifier.align(Alignment.BottomCenter)) } } else null,
    ) { room ->
        LazyColumn(Modifier.fillMaxSize().elastic(), state, contentPadding = PaddingValues(top = room.calculateTopPadding(), bottom = room.calculateBottomPadding() + 64.dp)) {
            item(key = "title") { LargeTitle("History") }
            if (entries.isEmpty()) item(key = "none") {
                NothingHere(
                    if (query.isEmpty()) "No history yet" else "No matches",
                    if (query.isEmpty()) "Pages you visit show up here. They stay on this phone." else "Try a different word or site name.",
                    Modifier.padding(top = 60.dp),
                )
            }
            groups.forEach { (day, list) ->
                item(key = "d-$day") { GroupTitle(day, Modifier.padding(start = PageMargin, end = PageMargin, top = 12.dp)) }
                itemsIndexed(list, key = { _, e -> e.url }) { i, e ->
                    val time = Instant.ofEpochMilli(e.lastVisit).atZone(ZoneId.systemDefault()).format(timeFormat)
                    Box(Modifier.animateItem()) {
                        PageRow(e.title.ifBlank { UrlUtils.displayHost(e.url) }, "${UrlUtils.displayHost(e.url)} \u00b7 $time", i == 0, i == list.lastIndex, onClick = { onOpen(e.url) }) {
                            RoundIconButton(Icons.Rounded.Close, "Remove from history", { onDelete(e.url) }, tint = c.textTertiary, size = 40.dp, iconSize = 17.dp)
                        }
                    }
                }
                item(key = "e-$day") { Spacer(Modifier.height(10.dp)) }
            }
        }
    }
    if (confirm) ClearDialog(hasAny, { confirm = false }) { everything -> confirm = false; if (everything) onClearAll() else onClear() }
}

/**
 * What to clear: the list of pages, or all that browsing leaves behind. It starts on the smaller one, and
 * nothing goes before "Clear", so a slip of the finger signs nobody out.
 */
@Composable
private fun ClearDialog(hasHistory: Boolean, dismiss: () -> Unit, clear: (everything: Boolean) -> Unit) {
    val c = Cookies.colors
    var everything by remember { mutableStateOf(!hasHistory) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Clear browsing data") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ClearChoice("History only", if (hasHistory) "The list of pages you visited. You stay signed in." else "There's nothing in it right now.", !everything, hasHistory) { everything = false }
                ClearChoice("Everything", "History, cookies, site data and cache. You'll be signed out of sites.", everything) { everything = true }
                Text("Bookmarks, passwords and downloads stay.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary, modifier = Modifier.padding(top = 10.dp))
            }
        },
        confirmButton = { TextButton(onClick = tapped { clear(everything) }) { Text("Clear", color = c.danger) } },
        dismissButton = { TextButton(onClick = tapped(action = dismiss)) { Text("Cancel", color = c.textSecondary) } },
    )
}

@Composable
private fun ClearChoice(title: String, detail: String, chosen: Boolean, enabled: Boolean = true, pick: () -> Unit) {
    val c = Cookies.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).semantics { selected = chosen; role = Role.RadioButton }
            .tap(enabled = enabled, buzz = Buzz.TICK, scaleTo = 1f, onClick = pick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tick(chosen, Modifier.alpha(if (enabled) 1f else 0.4f))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = if (enabled) c.text else c.textTertiary)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = if (enabled) c.textSecondary else c.textTertiary, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

// -------------------------------------------------------------- bookmarks

/** What the bookmarks screen can ask for. */
class BookmarkActions(
    val back: () -> Unit,
    val importHtml: () -> Unit,
    val exportHtml: () -> Unit,
    val open: (String) -> Unit,
    val openNewTab: (String) -> Unit,
    val copy: (String) -> Unit,
    val update: (Long, String, String) -> Unit,
    val delete: (Bookmark) -> Unit,
)

@Composable
fun BookmarksScreen(controller: BrowserController) {
    val store = controller.bookmarks
    val actions = remember(controller) {
        BookmarkActions(
            back = { controller.closeScreen() }, importHtml = controller::importBookmarksHtml, exportHtml = controller::exportBookmarksHtml,
            open = { controller.openUrl(it) }, openNewTab = { controller.openUrl(it, newTab = true) }, copy = controller::copy,
            update = { id, url, title -> store.update(id, url, title) },
            delete = { b ->
                store.remove(b.id)
                controller.showMessage("Bookmark deleted", "Undo") { store.add(b.url, b.title) }
            },
        )
    }
    BookmarksContent(store.items, actions)
}

@Composable
fun BookmarksContent(all: List<Bookmark>, actions: BookmarkActions) {
    val c = Cookies.colors
    var query by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Bookmark?>(null) }
    val q = query.trim().lowercase()
    val list = all.filter { q.isEmpty() || it.url.lowercase().contains(q) || it.title.lowercase().contains(q) }

    val state = rememberLazyListState()
    val px = with(LocalDensity.current) { 46.dp.toPx() }
    PageFrame(
        "Bookmarks", actions.back, { state.titleGone(px) },
        actions = {
            Box {
                RoundIconButton(Icons.Rounded.MoreVert, "More", { menu = true }, size = 42.dp)
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("Import bookmarks (HTML)") }, onClick = tapped { menu = false; actions.importHtml() })
                    DropdownMenuItem(text = { Text("Export bookmarks (HTML)") }, enabled = all.isNotEmpty(), onClick = tapped { menu = false; actions.exportHtml() })
                }
            }
        },
        footer = if (all.isNotEmpty()) { { SearchField(query, { query = it }, "Search bookmarks", Modifier.align(Alignment.BottomCenter)) } } else null,
    ) { room ->
        LazyColumn(Modifier.fillMaxSize().elastic(), state, contentPadding = PaddingValues(top = room.calculateTopPadding(), bottom = room.calculateBottomPadding() + 64.dp)) {
            item(key = "title") { LargeTitle("Bookmarks") }
            when {
                all.isEmpty() -> item(key = "none") {
                    NothingHere("No bookmarks yet", "On any page, open the menu and tap Bookmark. You can also import bookmarks from Chrome, Brave or Firefox.", Modifier.padding(top = 60.dp))
                }
                list.isEmpty() -> item(key = "none") { NothingHere("No matches", "Try a different word or site name.", Modifier.padding(top = 60.dp)) }
                else -> itemsIndexed(list, key = { _, b -> b.id }) { i, b ->
                    Box(Modifier.animateItem()) { BookmarkRow(b, i == 0, i == list.lastIndex, actions) { editing = b } }
                }
            }
        }
    }
    editing?.let { b -> EditBookmarkDialog(b, onDismiss = { editing = null }) { url, title -> actions.update(b.id, url, title); editing = null } }
}

@Composable
private fun BookmarkRow(b: Bookmark, first: Boolean, last: Boolean, actions: BookmarkActions, onEdit: () -> Unit) {
    val c = Cookies.colors
    var menu by remember { mutableStateOf(false) }
    PageRow(b.title, UrlUtils.displayHost(b.url).ifEmpty { b.url }, first, last, onClick = { actions.open(b.url) }) {
        Box {
            RoundIconButton(Icons.Rounded.MoreVert, "More", { menu = true }, tint = c.textTertiary, size = 40.dp)
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem(text = { Text("Open in new tab") }, onClick = tapped { menu = false; actions.openNewTab(b.url) })
                DropdownMenuItem(text = { Text("Edit") }, onClick = tapped { menu = false; onEdit() })
                DropdownMenuItem(text = { Text("Copy link") }, onClick = tapped { menu = false; actions.copy(b.url) })
                DropdownMenuItem(text = { Text("Delete", color = c.danger) }, onClick = tapped { menu = false; actions.delete(b) })
            }
        }
    }
}

@Composable
internal fun EditBookmarkDialog(b: Bookmark, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, onSave: (String, String) -> Unit) {
    val c = Cookies.colors
    var title by remember { mutableStateOf(b.title) }
    var url by remember { mutableStateOf(b.url) }
    val valid = UrlUtils.host(url.trim()).isNotEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit bookmark") },
        text = {
            Column {
                Text("Name", style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(bottom = 6.dp))
                FieldBox(title, { title = it }, "Name")
                Spacer(Modifier.height(14.dp))
                Text("Address", style = MaterialTheme.typography.labelMedium, color = c.textSecondary, modifier = Modifier.padding(bottom = 6.dp))
                FieldBox(url, { url = it }, "https://…", androidx.compose.ui.text.input.KeyboardType.Uri)
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = tapped { onSave(url, title) }) { Text("Save", color = if (valid) c.accentStrong else c.textTertiary) } },
        dismissButton = {
            if (onDelete != null) TextButton(onClick = tapped(Buzz.TOGGLE_OFF, onDelete)) { Text("Remove", color = c.danger) }
            TextButton(onClick = tapped(action = onDismiss)) { Text("Cancel", color = c.textSecondary) }
        },
    )
}
