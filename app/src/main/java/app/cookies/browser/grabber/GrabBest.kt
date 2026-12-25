package app.cookies.browser.grabber

import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * What "Select best" goes by. Every item is already in its best quality; this is about which items stand out:
 * for pictures the big, sharp, lively ones, not the page's banners and icons; for videos the highest resolution.
 */
object GrabBest {
    /** What is known about a picture when it's judged. */
    class Picture(
        val width: Int, val height: Int,
        /** The full-size original can be had, whatever size is shown. */
        val original: Boolean,
        val look: PictureLook?,
        /** The page's own preview picture or banner. */
        val furniture: Boolean,
        val small: Boolean,
    )

    private fun part(v: Float, from: Float, to: Float) = ((v - from) / (to - from)).coerceIn(0f, 1f)

    fun score(p: Picture): Double {
        val pixels = max(1L, p.width.toLong() * p.height)
        var s = if (p.width > 0 && p.height > 0) (1.5 * ln(pixels / 250_000.0)).coerceIn(-5.0, 5.0) else 0.0
        if (p.original) s += 1.5
        s += if (p.look == null) 1.4 else 1.6 * part(p.look.sharpness, 22f, 66f) + 1.2 * part(p.look.contrast, 0.3f, 0.8f)
        if (p.look != null && p.look.flatness > 0.45f) s -= 2.5 * part(p.look.flatness, 0.45f, 0.75f)
        if (p.width > 0 && p.height > 0) { val shape = max(p.width, p.height) / min(p.width, p.height).toDouble(); if (shape > 2.3) s -= 3.0 }
        if (p.furniture) s -= 6.0
        if (p.small) s -= 8.0
        return s
    }

    /** How many of [n] things of one kind are "the best". */
    fun share(n: Int): Int = when { n <= 0 -> 0; n <= 5 -> 1; n <= 12 -> 3; n <= 30 -> 5; else -> 10 }

    private val LADDER = intArrayOf(1, 3, 5, 10, 15, 20, 30, 50, 75, 100, 150, 200, 300, 500, 1000)

    /** One step more than [now], or fewer, out of [total]. */
    fun step(now: Int, total: Int, more: Boolean): Int =
        if (more) (LADDER.firstOrNull { it > now } ?: total).coerceAtMost(total) else LADDER.lastOrNull { it < now } ?: 1

    /**
     * [sections] (each best first) as one list to take the first so many of: the best of each kind first, then evenly.
     */
    fun <T> interleave(sections: List<List<T>>): List<T> {
        val heads = sections.flatMap { l -> l.take(share(l.size)) }
        val rest = sections.flatMap { l -> l.drop(share(l.size)).mapIndexed { i, t -> (i + 1.0) / l.size to t } }.sortedBy { it.first }.map { it.second }
        return heads + rest
    }
}
