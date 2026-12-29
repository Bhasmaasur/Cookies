package app.cookies.browser.reader

import org.json.JSONArray
import org.json.JSONObject

/** The article of a page, in pieces the reading view can draw. */
class Article(
    val url: String,
    val title: String,
    val byline: String,
    val site: String,
    /** The language it says it's in ("en-GB"), empty when it doesn't. */
    val language: String,
    val rightToLeft: Boolean,
    val pieces: List<Piece>,
) {
    /** Some words in one style: bits of [BOLD] and the others, and where they lead. */
    class Run(val text: String, val style: Int, val link: String?)

    sealed interface Piece {
        /** What's read out; empty for what isn't. */
        val spoken: String get() = ""
    }
    enum class Kind { TITLE, HEADING, SMALL_HEADING, PARAGRAPH, QUOTE, ITEM, CAPTION, CODE }
    class Text(val kind: Kind, val runs: List<Run>, val depth: Int = 0, val number: Int = 0) : Piece {
        val plain: String = runs.joinToString("") { it.text }
        // Code read aloud helps nobody, and little numbers for footnotes only get in the way.
        override val spoken: String = if (kind == Kind.CODE) "" else runs.filter { it.style and RAISED == 0 || it.text.length > 3 }.joinToString("") { it.text }.trim()
    }
    class Picture(val url: String, val says: String, val ratio: Float?) : Piece
    class Table(val rows: List<List<String>>) : Piece
    data object Line : Piece

    val words: Int by lazy { pieces.sumOf { p -> (p as? Text)?.let { countWords(it.plain) } ?: 0 } }
    /** About how long it takes to read. */
    val minutes: Int get() = ((words + 119) / 230).coerceAtLeast(1)

    companion object {
        const val BOLD = 1
        const val ITALIC = 2
        const val CODE = 4
        const val RAISED = 8
        const val LOWERED = 16

        /** Words, and for the languages written without spaces, half their signs. */
        fun countWords(text: String): Int {
            var n = 0
            var inside = false
            var signs = 0
            for (c in text) {
                if (c in '\u3040'..'\u30ff' || c in '\u4e00'..'\u9fff' || c in '\u0e00'..'\u0e7f') { signs++; inside = false }
                else if (c.isLetterOrDigit() || Character.getType(c) == Character.NON_SPACING_MARK.toInt() || Character.getType(c) == Character.COMBINING_SPACING_MARK.toInt()) { if (!inside) n++; inside = true }
                else if (c != '\'' && c != '\u2019' && c != '-') inside = false
            }
            return n + signs / 2
        }

        /** Reads what [ReaderScript.read] found; null when it isn't an article. */
        fun parse(json: String, url: String): Article? = runCatching {
            val o = JSONObject(json)
            val title = o.optString("title").ifBlank { return null }
            val b = o.getJSONArray("b")
            val pieces = (0 until b.length()).mapNotNull { piece(b.getJSONObject(it)) }
                // The page's own headline, once more at the beginning of its text.
                .let { l -> val first = l.firstOrNull() as? Text; if (first != null && first.kind != Kind.PARAGRAPH && first.plain.trim().equals(title, true)) l.drop(1) else l }
                .let { l ->
                    val by = o.optString("by").trim()
                    val first = (l.firstOrNull() as? Text)?.plain?.trim()?.replace(Regex("^by[: ]+", RegexOption.IGNORE_CASE), "")
                    if (by.isNotEmpty() && first.equals(by.replace(Regex("^by[: ]+", RegexOption.IGNORE_CASE), ""), true)) l.drop(1) else l
                }
                .let { l -> if (l.lastOrNull() == Line) l.dropLast(1) else l }
            if (pieces.none { it is Text }) return null
            Article(url, title, o.optString("by"), o.optString("site"), o.optString("lang"), o.optString("dir").equals("rtl", true), pieces)
        }.getOrNull()

        private fun piece(o: JSONObject): Piece? {
            val kind = when (o.getString("t")) {
                "p" -> Kind.PARAGRAPH
                "h2" -> Kind.HEADING
                "h3" -> Kind.SMALL_HEADING
                "q" -> Kind.QUOTE
                "li" -> Kind.ITEM
                "cap" -> Kind.CAPTION
                "pre" -> Kind.CODE
                "hr" -> return Line
                "img" -> {
                    val w = o.optInt("w")
                    val h = o.optInt("h")
                    return Picture(o.getString("u"), o.optString("a"), if (w > 0 && h > 0) (w.toFloat() / h).coerceIn(0.3f, 4f) else null)
                }
                "tab" -> return Table(o.getJSONArray("r").let { r -> (0 until r.length()).map { i -> r.getJSONArray(i).let { c -> (0 until c.length()).map { c.getString(it) } } } })
                else -> return null
            }
            return Text(kind, runs(o.getJSONArray("s")), o.optInt("d"), o.optInt("n"))
        }

        private fun runs(a: JSONArray): List<Run> = (0 until a.length()).map { i ->
            val r = a.getJSONArray(i)
            // (A line break within a paragraph comes as a sign of its own.)
            Run(r.getString(0).replace('\ue000', '\n'), r.optInt(1), r.optString(2).takeIf { it.startsWith("http") })
        }
    }
}
