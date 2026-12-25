package app.cookies.browser.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import app.cookies.browser.browser.SearchEngine
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.data.HistoryStore

/** A line under the address bar. */
internal class AddressRow(
    val kind: Kind,
    val title: String,
    val subtitle: String?,
    /** What tapping it opens or searches for. */
    val value: String,
    /** What its arrow puts in the box. */
    val fill: String,
    /** The search in your history it stands for: touch and hold to forget it. */
    val search: HistoryStore.Search? = null,
) {
    enum class Kind {
        /** An address you're typing. */ ADDRESS,
        /** What you typed, as it is. */ TYPED,
        /** Something you searched for before. */ RECENT,
        /** From the search engine. */ SUGGESTED,
        /** A page you've been to. */ SITE,
    }
}

/**
 * The lines under the address bar, best first.
 *
 * - Nothing typed yet: nothing. Whoever looks at the screen sees what you do next, not what you did before.
 * - Typing: the search engine's suggestions.
 *
 * With [showHistory] (Settings → Search): your latest searches and the sites you were on lately at first, and
 * while typing, sites and searches of yours that match, around the suggestions.
 *
 * [suggested] is null while the engine hasn't answered; what you typed is a line of its own only
 * when there's nothing better to show ([nothingBetter]) or it's an address.
 */
internal fun addressRows(
    typed: String,
    engine: SearchEngine,
    history: HistoryStore,
    suggested: List<String>?,
    nothingBetter: Boolean,
    private: Boolean,
    showHistory: Boolean = false,
): List<AddressRow> {
    val q = typed.trim()
    val rows = ArrayList<AddressRow>()
    fun recent(s: HistoryStore.Search) = AddressRow(AddressRow.Kind.RECENT, s.query, null, s.query, s.query + " ", s)
    fun site(e: HistoryStore.Entry) = AddressRow(AddressRow.Kind.SITE, e.title.ifBlank { UrlUtils.displayHost(e.url) }, e.url, e.url, e.url)
    if (q.isEmpty()) {
        if (private || !showHistory) return rows
        history.searches().take(15).mapTo(rows, ::recent)
        history.all().asSequence().filter { SearchEngine.queryOf(it.url) == null }.distinctBy { UrlUtils.displayHost(it.url) }.take(6).mapTo(rows, ::site)
        return rows
    }
    val low = q.lowercase()
    val asUrl = UrlUtils.fromInput(q, engine)
    val address = SearchEngine.queryOf(asUrl) == null
    if (address) rows += AddressRow(AddressRow.Kind.ADDRESS, UrlUtils.displayHost(asUrl).ifEmpty { q }, asUrl, asUrl, q)

    if (private) {
        if (!address) rows += AddressRow(AddressRow.Kind.TYPED, q, "Search with ${engine.label}", q, "$q ")
        return rows
    }
    val sites = (if (showHistory) history.suggest(q, 12) else emptyList()).filter { SearchEngine.queryOf(it.url) == null && it.url != asUrl }
    val (named, others) = sites.partition { UrlUtils.displayHost(it.url).startsWith(low) }
    named.take(2).mapTo(rows, ::site)

    val before = (if (showHistory) history.searches() else emptyList()).filter { s -> s.query.lowercase().let { it.startsWith(low) || " $low" in it } }.take(3)
    before.mapTo(rows, ::recent)
    val said = before.mapTo(HashSet()) { it.query.lowercase() }
    suggested.orEmpty().filter { said.add(it.lowercase()) }.take(10).mapTo(rows) { AddressRow(AddressRow.Kind.SUGGESTED, it, null, it, "$it ") }
    if (!address && suggested.isNullOrEmpty() && nothingBetter && low !in said)
        rows.add(named.take(2).size, AddressRow(AddressRow.Kind.TYPED, q, "Search with ${engine.label}", q, "$q "))
    (named.drop(2) + others).take(4).mapTo(rows, ::site)
    return rows
}

/**
 * [title] with what it adds to [typed] in bold: the start of each word you've typed is plain, the
 * rest stands out, so the eye goes to what's different from line to line.
 */
internal fun emphasized(title: String, typed: String): AnnotatedString = buildAnnotatedString {
    val left = typed.lowercase().split(' ').filter { it.isNotEmpty() }.toMutableList()
    val bold = SpanStyle(fontWeight = FontWeight.Bold)
    var at = 0
    while (at < title.length) {
        val end = title.indexOf(' ', at).let { if (it < 0) title.length else it }
        val word = title.substring(at, end)
        // The longest of the typed words this one starts with: "explain" before "ex".
        val hit = left.filter { word.lowercase().startsWith(it) }.maxByOrNull { it.length }
        if (hit != null && hit.length <= word.length) {
            left.remove(hit)
            append(word.substring(0, hit.length))
            withStyle(bold) { append(word.substring(hit.length)) }
        } else withStyle(bold) { append(word) }
        if (end < title.length) append(' ')
        at = end + 1
    }
}
