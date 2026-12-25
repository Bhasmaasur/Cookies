package app.cookies.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cookies.browser.GrabFilter
import app.cookies.browser.GrabSession
import app.cookies.browser.GrabSort
import app.cookies.browser.grabber.GrabFacts
import app.cookies.browser.grabber.GrabGroup
import app.cookies.browser.grabber.GrabShape
import app.cookies.browser.grabber.GrabView
import app.cookies.browser.grabber.PictureHue
import app.cookies.browser.ui.theme.Cookies
import app.cookies.browser.ui.theme.onAccentFor

/**
 * "Filter and sort". The list behind it follows every tap, and each choice says how many it would leave, so
 * nothing leads to an empty page. Only what this page has is offered: no colours without pictures, no formats
 * when there's just one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GrabFilterSheet(session: GrabSession, all: List<GrabGroup>, showing: Int, actions: GrabActions, close: () -> Unit) =
    GlassSheet(rememberModalBottomSheetState(skipPartiallyExpanded = true), close) { GrabFilters(session, all, showing, actions, close) }

@Composable
internal fun ColumnScope.GrabFilters(session: GrabSession, all: List<GrabGroup>, showing: Int, actions: GrabActions, close: () -> Unit) {
    val c = Cookies.colors
    val view = session.view
    // Read once for all the counts below.
    val facts = all.map(session::facts)
    fun left(v: GrabView, filter: GrabFilter = session.filter) = facts.count { filter.accepts(it.kind) && v.accepts(it) }
    val formats = remember(facts) { tally(facts.flatMap { it.formats }) }
    val sites = remember(facts) { tally(facts.map { it.site }.filter { it.isNotEmpty() }).take(8) }
    val hues = remember(facts) { facts.mapNotNullTo(HashSet()) { it.hue } }
    val pictures = facts.any { it.width > 0 && it.height > 0 }
    val changed = view.active > 0 || session.filter != GrabFilter.ALL || session.sort != GrabSort.BEST || session.reversed

    SheetTitle("Filter and sort", "$showing of ${all.size} shown", trailing = {
        if (changed) Text(
            "Reset", style = MaterialTheme.typography.labelLarge, color = c.accentStrong,
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).tap {
                session.view = GrabView(); session.filter = GrabFilter.ALL; session.sort = GrabSort.BEST; session.reversed = false
                actions.keep()
            }.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    })
    Column(Modifier.weight(1f, fill = false).elastic(atStart = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Part("Sort by") {
            GrabSort.entries.forEach { s -> Pick(s.label, session.sort == s) { if (session.sort != s) { session.sort = s; session.reversed = false }; actions.keep() } }
        }
        Row(
            Modifier.padding(top = 8.dp).clip(RoundedCornerShape(50)).tap(buzz = Buzz.TICK, onClickLabel = "Turn the order around") { session.reversed = !session.reversed; actions.keep() }
                .padding(end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.SwapVert, null, tint = c.accentStrong, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (session.reversed) session.sort.up else session.sort.down, style = MaterialTheme.typography.labelLarge, color = c.accentStrong)
        }

        val kinds = GrabFilter.entries.filter { f -> facts.any { f.accepts(it.kind) } }
        if (kinds.size > 2) Part("Type") { kinds.forEach { f -> Pick(f.label, session.filter == f, left(view, f)) { session.filter = f } } }

        if (pictures) {
            Part("Size") {
                GrabView.LINES.forEach { (n, name) -> val v = view.copy(lines = n); Pick(name, view.lines == n, if (n == 0) -1 else left(v)) { session.view = v } }
            }
            if (view.lines > 0 && facts.any { it.unmeasured }) Note("Full-size originals are measured when you open them, so they stay in the list.")
            Part("Shape") {
                GrabShape.entries.forEach { s -> val v = view.copy(shape = s); Pick(s.label, view.shape == s, if (s == GrabShape.ANY) -1 else left(v), if (s == GrabShape.ANY) null else ({ ShapeMark(s, it) })) { session.view = v } }
            }
        }
        if (hues.size > 1) Part("Colour") {
            PictureHue.entries.filter { it in hues }.forEach { h ->
                val on = h in view.hues
                Swatch(h, on, left(view.copy(hues = setOf(h)))) { session.view = view.copy(hues = if (on) view.hues - h else view.hues + h) }
            }
        } else if (session.comparing > 0 && pictures) Part("Colour") { Text("Looking at the pictures\u2026", style = MaterialTheme.typography.bodySmall, color = c.textTertiary) }
        if (formats.size > 1) Part("Format") {
            formats.forEach { f -> val on = f in view.formats
                Pick(f, on, left(view.copy(formats = setOf(f)))) { session.view = view.copy(formats = if (on) view.formats - f else view.formats + f) } }
        }
        if (sites.size > 1) Part("Website") {
            sites.forEach { f -> val on = f in view.sites
                Pick(f, on, left(view.copy(sites = setOf(f)))) { session.view = view.copy(sites = if (on) view.sites - f else view.sites + f) } }
        }

        Spacer(Modifier.height(18.dp))
        Hairline()
        Spacer(Modifier.height(6.dp))
        Choice("Combine duplicates", "The same photo or video in another size, crop or background is shown once", session.combine) { session.combine = it; actions.keep() }
        Choice("Hide icons and tiny pictures", null, view.hideSmall) { session.view = view.copy(hideSmall = it) }
        Choice("Only with several versions", null, view.severalOnly) { session.view = view.copy(severalOnly = it) }
        if (session.selected.isNotEmpty() || view.selectedOnly) Choice("Only what's selected", null, view.selectedOnly) { session.view = view.copy(selectedOnly = it) }

        if (pictures) Part("Pictures in a row") {
            (2..4).forEach { n -> Pick("$n", session.columns == n) { session.columns = n; actions.keep() } }
        }
        Spacer(Modifier.height(16.dp))
    }
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        WideButton(if (showing == 0) "Nothing matches" else if (showing == 1) "Show 1 result" else "Show $showing results", showing > 0, Icons.Rounded.Check, close)
    }
}

private fun tally(all: List<String>): List<String> = all.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Part(title: String, content: @Composable () -> Unit) {
    Text(title, style = MaterialTheme.typography.labelMedium, color = Cookies.colors.textSecondary, modifier = Modifier.padding(top = 18.dp, bottom = 9.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
private fun Note(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = Cookies.colors.textTertiary, modifier = Modifier.padding(top = 8.dp))

/** One choice, with how many it leaves; one that leaves nothing is dimmed. */
@Composable
private fun Pick(text: String, on: Boolean, count: Int = -1, mark: (@Composable (Color) -> Unit)? = null, onClick: () -> Unit) {
    val c = Cookies.colors
    val shape = RoundedCornerShape(12.dp)
    val ink = if (on) c.onMark else if (count == 0) c.textTertiary else c.text
    Row(
        Modifier.clip(shape).background(if (on) c.mark else c.raised).border(1.dp, if (on) c.mark else c.border, shape)
            .semantics { selected = on; role = Role.RadioButton }.tap(buzz = Buzz.TICK, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (mark != null) { mark(ink); Spacer(Modifier.width(7.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (count >= 0) {
            Spacer(Modifier.width(6.dp))
            Text("$count", style = MaterialTheme.typography.bodySmall, color = if (on) c.onMark.copy(alpha = 0.75f) else c.textTertiary)
        }
    }
}

@Composable
private fun ShapeMark(s: GrabShape, ink: Color) {
    val (w, h) = when (s) { GrabShape.TALL -> 10.dp to 14.dp; GrabShape.WIDE -> 15.dp to 10.dp; else -> 12.dp to 12.dp }
    Box(Modifier.size(w, h).border(1.5.dp, ink, RoundedCornerShape(2.5.dp)))
}

@Composable
private fun Swatch(hue: PictureHue, on: Boolean, count: Int, onClick: () -> Unit) {
    val c = Cookies.colors
    val colour = Color(hue.argb)
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).semantics(mergeDescendants = true) { contentDescription = "${hue.label}, $count"; selected = on; role = Role.Checkbox }
            .tap(buzz = Buzz.TICK, onClick = onClick).padding(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(40.dp).border(2.dp, if (on) c.text else Color.Transparent, CircleShape).padding(4.dp)
                .clip(CircleShape).background(colour).border(1.dp, c.text.copy(alpha = 0.15f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (on) Icon(Icons.Rounded.Check, null, tint = onAccentFor(colour), modifier = Modifier.size(18.dp)) }
        Text("$count", style = MaterialTheme.typography.labelSmall, color = if (count == 0) c.textTertiary else c.textSecondary)
    }
}

@Composable
private fun Choice(title: String, detail: String?, on: Boolean, change: (Boolean) -> Unit) {
    val c = Cookies.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).semantics(mergeDescendants = true) { role = Role.Switch }
            .tap(buzz = if (on) Buzz.TOGGLE_OFF else Buzz.TOGGLE_ON, scaleTo = ROW_PRESS) { change(!on) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.text)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        Spacer(Modifier.width(14.dp))
        Box(
            Modifier.size(width = 46.dp, height = 28.dp).clip(RoundedCornerShape(50)).background(if (on) c.mark else c.surface)
                .border(1.5.dp, if (on) c.mark else c.textTertiary, RoundedCornerShape(50)).padding(4.dp),
            contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
        ) { Box(Modifier.size(if (on) 20.dp else 15.dp).clip(CircleShape).background(if (on) c.onMark else c.textTertiary)) }
    }
}
