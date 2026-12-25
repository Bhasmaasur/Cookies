package app.cookies.browser.grabber

import kotlin.math.max
import kotlin.math.min

/** Pictures by their shape. */
enum class GrabShape(val label: String) {
    ANY("Any"), TALL("Portrait"), WIDE("Landscape"), SQUARE("Square");

    fun accepts(w: Int, h: Int): Boolean {
        if (this == ANY) return true
        if (w <= 0 || h <= 0) return false
        val r = w / h.toFloat()
        return when (this) { TALL -> r < 0.91f; WIDE -> r > 1.1f; else -> r in 0.91f..1.1f }
    }
}

/** What an item is, as far as filters care. Zero and null mean: not known (yet). */
class GrabFacts(
    val kind: GrabKind,
    val formats: Set<String>,
    val width: Int = 0,
    val height: Int = 0,
    val hue: PictureHue? = null,
    val site: String = "",
    val versions: Int = 1,
    val small: Boolean = false,
    val selected: Boolean = false,
    /** Its full-size original can be had but hasn't been measured. */
    val unmeasured: Boolean = false,
) {
    /** The short side: "720p" for a video, and as good a measure for a picture. */
    val lines: Int get() = if (width > 0 && height > 0) min(width, height) else max(width, height)
}

/** The choices in "Filter and sort" that narrow the list. */
data class GrabView(
    val formats: Set<String> = emptySet(),
    val shape: GrabShape = GrabShape.ANY,
    /** At least this many lines (the short side in pixels); 0 for any. */
    val lines: Int = 0,
    val hues: Set<PictureHue> = emptySet(),
    val sites: Set<String> = emptySet(),
    val severalOnly: Boolean = false,
    val selectedOnly: Boolean = false,
    val hideSmall: Boolean = true,
) {
    /** How many are on, for the number on the button. What's hidden from the start doesn't count. */
    val active: Int get() = listOf(formats.isNotEmpty(), shape != GrabShape.ANY, lines > 0, hues.isNotEmpty(), sites.isNotEmpty(), severalOnly, selectedOnly, !hideSmall).count { it }

    fun accepts(f: GrabFacts): Boolean {
        if (selectedOnly && !f.selected) return false
        if (severalOnly && f.versions < 2) return false
        // What you've selected doesn't vanish because it's small.
        if (hideSmall && f.small && !f.selected) return false
        if (formats.isNotEmpty() && f.formats.none { it in formats }) return false
        if (sites.isNotEmpty() && f.site !in sites) return false
        if (shape != GrabShape.ANY && !(f.kind != GrabKind.AUDIO && f.kind != GrabKind.FILE && shape.accepts(f.width, f.height))) return false
        // An original that hasn't been measured may well be big enough: it stays.
        if (lines > 0 && !f.unmeasured && (f.kind == GrabKind.AUDIO || f.kind == GrabKind.FILE || f.lines < lines)) return false
        if (hues.isNotEmpty() && f.hue !in hues) return false
        return true
    }

    companion object {
        val LINES = listOf(0 to "Any", 480 to "480+", 720 to "HD 720+", 1080 to "Full HD", 2160 to "4K")
    }
}
