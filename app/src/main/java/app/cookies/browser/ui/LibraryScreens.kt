package app.cookies.browser.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val c = Cookies.colors
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .height(46.dp)
            .glassSurface(RoundedCornerShape(23.dp), c.surface)
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = c.textTertiary, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.textTertiary)
            BasicTextField(
                value, onChange, singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
                cursorBrush = SolidColor(c.accentStrong),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) RoundIconButton(Icons.Rounded.Close, "Clear", { onChange("") }, tint = c.textTertiary, size = 38.dp, iconSize = 17.dp)
    }
}

@Composable
private fun EmptyNote(title: String, body: String, modifier: Modifier = Modifier) {
    val c = Cookies.colors
    Column(modifier.elasticArea().fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        CookieMark(40.dp)
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, color = c.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PageRow(title: String, subtitle: String, onClick: () -> Unit, trailing: @Composable () -> Unit) {
    val c = Cookies.colors
    Row(
        Modifier.fillMaxWidth().tap(onClick = onClick, scaleTo = ROW_PRESS).padding(start = 18.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SiteIcon(UrlUtils.displayHost(subtitle.substringBefore(" ·")).ifEmpty { title }, null, 38.dp, corner = 12.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

// ---------------------------------------------------------------- history

fun dayLabel(millis: Long, today: LocalDate = LocalDate.now()): String {
    val d = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    return when {
        d == today -> "Today"
        d == today.minusDays(1) -> "Yesterday"
        d.year == today.year -> d.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
        else -> d.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault()))
    }
}

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun HistoryScreen(controller: BrowserController) {
    val history = controller.history
    var query by remember { mutableStateOf("") }
    val version = history.version
    val entries = remember(version, query) {
        val q = query.trim().lowercase()
        history.all().filter { q.isEmpty() || it.url.lowercase().contains(q) || it.title.lowercase().contains(q) }
    }
    HistoryContent(
        entries = entries, query = query, onQuery = { query = it }, hasAny = history.all().isNotEmpty(),
        onBack = { controller.closeScreen() }, onClear = { history.clear() },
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
    onOpen: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val c = Cookies.colors
    var confirm by remember { mutableStateOf(false) }
    val groups = remember(entries) { entries.groupBy { dayLabel(it.lastVisit) } }
    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
        TopBar("History", onBack = onBack) {
            if (hasAny) RoundIconButton(Icons.Rounded.DeleteOutline, "Clear history", { confirm = true }, tint = c.textSecondary)
        }
        SearchField(query, onQuery, "Search history")
        if (entries.isEmpty()) {
            EmptyNote(
                if (query.isEmpty()) "No history yet" else "No matches",
                if (query.isEmpty()) "Pages you visit show up here. They stay on this phone." else "Try a different word or site name.",
                Modifier.weight(1f),
            )
        } else {
            LazyColumn(Modifier.weight(1f).elastic(), contentPadding = PaddingValues(bottom = 40.dp)) {
                groups.forEach { (day, list) ->
                    stickyHeader(key = "d-$day") {
                        Text(
                            day, style = MaterialTheme.typography.labelLarge, color = c.textSecondary,
                            modifier = Modifier.fillMaxWidth().background(c.background).padding(start = 20.dp, top = 14.dp, bottom = 6.dp),
                        )
                    }
                    items(list, key = { it.url }) { e ->
                        val time = Instant.ofEpochMilli(e.lastVisit).atZone(ZoneId.systemDefault()).format(timeFormat)
                        Box(Modifier.animateItem()) {
                            PageRow(e.title.ifBlank { UrlUtils.displayHost(e.url) }, "${UrlUtils.displayHost(e.url)} · $time", onClick = { onOpen(e.url) }) {
                                RoundIconButton(Icons.Rounded.Close, "Remove from history", { onDelete(e.url) }, tint = c.textTertiary, size = 40.dp, iconSize = 18.dp)
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            containerColor = glassPopupColor(c.raised),
            modifier = Modifier.glassDialog(),
            title = { Text("Clear all history?", style = MaterialTheme.typography.headlineSmall) },
            text = { Text("This removes every page from your history on this phone. Bookmarks stay.", color = c.textSecondary) },
            confirmButton = { TextButton(onClick = tapped { onClear(); confirm = false }) { Text("Clear", color = c.danger) } },
            dismissButton = { TextButton(onClick = tapped { confirm = false }) { Text("Cancel", color = c.textSecondary) } },
        )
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

    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding()) {
        TopBar("Bookmarks", onBack = actions.back) {
            Box {
                RoundIconButton(Icons.Rounded.MoreVert, "More", { menu = true }, tint = c.textSecondary)
                DropdownMenu(menu, { menu = false }, containerColor = glassPopupColor(c.raised), shape = RoundedCornerShape(18.dp), border = glassBorder(), shadowElevation = glassMenuShadow(), tonalElevation = 0.dp, modifier = Modifier.blurBehind(12.dp)) {
                    DropdownMenuItem(text = { Text("Import bookmarks (HTML)") }, onClick = tapped { menu = false; actions.importHtml() })
                    DropdownMenuItem(text = { Text("Export bookmarks (HTML)") }, enabled = all.isNotEmpty(), onClick = tapped { menu = false; actions.exportHtml() })
                }
            }
        }
        if (all.isNotEmpty()) SearchField(query, { query = it }, "Search bookmarks")
        when {
            all.isEmpty() -> EmptyNote(
                "No bookmarks yet",
                "On any page, open the menu and tap Bookmark. You can also import bookmarks from Chrome, Brave or Firefox.",
                Modifier.weight(1f),
            )
            list.isEmpty() -> EmptyNote("No matches", "Try a different word or site name.", Modifier.weight(1f))
            else -> LazyColumn(Modifier.weight(1f).elastic(), contentPadding = PaddingValues(top = 4.dp, bottom = 40.dp)) {
                items(list, key = { it.id }) { b ->
                    Box(Modifier.animateItem()) { BookmarkRow(b, actions) { editing = b } }
                }
            }
        }
    }
    editing?.let { b -> EditBookmarkDialog(b, onDismiss = { editing = null }) { url, title -> actions.update(b.id, url, title); editing = null } }
}

@Composable
private fun BookmarkRow(b: Bookmark, actions: BookmarkActions, onEdit: () -> Unit) {
    val c = Cookies.colors
    var menu by remember { mutableStateOf(false) }
    PageRow(b.title, UrlUtils.displayHost(b.url).ifEmpty { b.url }, onClick = { actions.open(b.url) }) {
        Box {
            RoundIconButton(Icons.Rounded.MoreVert, "More", { menu = true }, tint = c.textTertiary, size = 40.dp)
            DropdownMenu(menu, { menu = false }, containerColor = glassPopupColor(c.raised), shape = RoundedCornerShape(18.dp), border = glassBorder(), shadowElevation = glassMenuShadow(), tonalElevation = 0.dp, modifier = Modifier.blurBehind(12.dp)) {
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
        containerColor = glassPopupColor(c.raised),
        modifier = Modifier.glassDialog(),
        title = { Text("Edit bookmark", style = MaterialTheme.typography.headlineSmall) },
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
            Row {
                if (onDelete != null) TextButton(onClick = tapped(Buzz.TOGGLE_OFF, onDelete)) { Text("Remove", color = c.danger) }
                TextButton(onClick = tapped(action = onDismiss)) { Text("Cancel", color = c.textSecondary) }
            }
        },
    )
}
