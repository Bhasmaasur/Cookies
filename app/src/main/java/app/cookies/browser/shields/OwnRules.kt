package app.cookies.browser.shields

import org.json.JSONObject

/** A part of [host]'s pages that you hid. [name]: what it was or said, if that's known. */
data class HiddenPart(val host: String, val selector: String, val on: Boolean, val name: String = "") {
    /** As it stands in your rules. */
    val rule: String get() = "$host##$selector"
}

/**
 * Your own rules: text, one to a line, as uBlock Origin writes them, so they can be taken along to it and back. What you
 * hid on pages is in there too. Switched off, such a line stays where it is as a comment.
 */
object OwnRules {
    const val OFF = "! off: "
    const val MAX = 200_000

    private val PART = Regex("""^([a-z0-9][a-z0-9.-]*)##(?!\+js\(|\^)(\S.*)$""")
    /** What a style sheet alone can't do. */
    private val MORE = listOf(":has-text(", ":contains(", ":upward(", ":nth-ancestor(", ":matches-", ":xpath(", ":min-text-length(", ":watch-attr(", ":others(", ":remove(", ":remove-attr(", ":remove-class(", ":style(", ":-abp-")

    fun bare(host: String) = host.lowercase().removePrefix("www.")

    private fun part(line: String): HiddenPart? {
        val on = !line.startsWith(OFF)
        val m = PART.matchEntire(line.removePrefix(OFF).trim()) ?: return null
        return HiddenPart(m.groupValues[1], m.groupValues[2], on)
    }

    /** What's hidden on pages, in the order it was done. */
    fun parts(text: String, names: Map<String, String> = emptyMap()): List<HiddenPart> =
        text.lineSequence().mapNotNull(::part).distinctBy { it.rule }.map { p -> names[p.rule]?.let { p.copy(name = it) } ?: p }.toList()

    /** Whether hiding it is all the rule does: then it counts on its own, beside the lists (see ShieldsManager.mine). */
    fun isPlain(part: HiddenPart) = MORE.none { it in part.selector }

    /** The rules that have to be read together with the lists: exceptions, scripts, and hiding that takes more than a style. */
    fun beyondHiding(text: String): String = text.lineSequence().filter { l -> part(l)?.let { !isPlain(it) } ?: true }.joinToString("\n")

    /** The other rules: what isn't a hidden part of a page. */
    fun others(text: String): Int = text.lineSequence().count { it.isNotBlank() && !it.startsWith("!") && part(it) == null }

    /** [part] in the text once, switched as it says; where it already was, or at the end. */
    fun put(text: String, part: HiddenPart): String {
        val line = if (part.on) part.rule else OFF + part.rule
        val lines = text.trimEnd().let { if (it.isEmpty()) emptyList() else it.lines() }
        val at = lines.indexOfFirst { part(it)?.rule == part.rule }
        return (if (at < 0) lines + line else lines.mapIndexed { i, l -> if (i == at) line else l }.filterIndexed { i, l -> i == at || part(l)?.rule != part.rule }).joinToString("\n")
    }

    fun drop(text: String, part: HiddenPart): String = text.lines().filter { part(it)?.rule != part.rule }.joinToString("\n").trim()

    /** [text] with the rules of a file added, and how many of them are new. Notes and headings in it stay behind. */
    fun merge(text: String, file: String): Pair<String, Int> {
        val had = text.lines().mapTo(HashSet()) { part(it)?.rule ?: it.trim() }
        val new = file.removePrefix("\uFEFF").lineSequence().map { it.trim() }.filter(::isRule).filter { had.add(part(it)?.rule ?: it) }.toList()
        var all = text.trimEnd()
        var n = 0
        for (l in new) { if (all.length + l.length + 1 > MAX) break; all = if (all.isEmpty()) l else all + "\n" + l; n++ }
        return all to n
    }

    private fun isRule(line: String) = line.length in 3..2_000 && when {
        line.startsWith(OFF) -> part(line) != null
        line[0] == '!' || line[0] == '[' || line.startsWith("# ") -> false
        // Before what it hides a rule has no spaces; a sentence has.
        else -> ' ' !in line.substringBefore('#')
    }

    fun names(json: String): Map<String, String> = runCatching { JSONObject(json).let { o -> o.keys().asSequence().associateWith { o.optString(it) } } }.getOrDefault(emptyMap())
    /** Only for what's still in the rules, so nothing about a site stays once its last part is taken off the list. */
    fun namesText(names: Map<String, String>, text: String): String {
        val there = parts(text).mapTo(HashSet()) { it.rule }
        return JSONObject(names.filter { it.key in there && it.value.isNotBlank() }).toString()
    }
}
