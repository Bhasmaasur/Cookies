package app.cookies.browser.grabber

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * What a picture looks like, small enough to compare hundreds of them on the phone.
 *
 * Addresses and file sizes only find copies of one file. Shops, search pages and galleries show the same photo
 * from other servers, in another size, cropped, with a logo on it, or on another background, and then nothing
 * but the picture itself gives it away. So this remembers a few hundred small details ([bits]) with their places
 * ([px], [py]): in the same photo they are found again in the same arrangement, whatever happened around them.
 *
 * Everything here is worked out from pixels already fetched for the preview; nothing leaves the phone.
 */
class PictureLook private constructor(
    /** The size this was made at: the long side is [LONG]. */
    val width: Int,
    val height: Int,
    /** Its brightness, a byte a pixel: a few hundred of these are kept at once. */
    private val shade: ByteArray,
    private val px: FloatArray,
    private val py: FloatArray,
    private val bits: LongArray,
    /** How much fine detail is in focus; higher is sharper. */
    val sharpness: Float,
    /** The spread between its dark and its light parts, 0 to 1. */
    val contrast: Float,
    /** The colour that stands out, for sorting by colour. */
    val hue: PictureHue,
    /** The share of the picture that is one flat colour: high for logos, banners and drawings. */
    val flatness: Float,
) {
    val details: Int get() = px.size

    private fun grey() = FloatArray(shade.size) { (shade[it].toInt() and 255).toFloat() }

    companion object {
        /** The long side pictures are compared at. */
        const val LONG = 176
        private const val POINTS = 260
        private const val REACH = 11
        private const val LEVELS = 4
        private const val STEP = 1.26f

        /** Which spots around a detail are compared with each other: fixed, so that every picture is read alike. */
        private val pairs: IntArray = run {
            var seed = 0x2545F491
            fun next(): Int { seed = seed xor (seed shl 13); seed = seed xor (seed ushr 17); seed = seed xor (seed shl 5); return seed }
            // The middle counts most: what's at the rim may be another background.
            fun near(): Int { val a = (next() ushr 1) % (2 * REACH - 1) - (REACH - 1); val b = (next() ushr 1) % (2 * REACH - 1) - (REACH - 1); return ((a + b) / 2f * 1.25f).roundToInt().coerceIn(-(REACH - 1), REACH - 1) }
            IntArray(256 * 4) { near() }
        }

        /** Reads a picture given as ARGB pixels, or null when it's too small to say anything about. */
        fun of(pixels: IntArray, w: Int, h: Int): PictureLook? {
            if (w < 24 || h < 24 || pixels.size < w * h) return null
            val k = LONG / max(w, h).toFloat()
            val tw = (w * k).roundToInt().coerceAtLeast(16)
            val th = (h * k).roundToInt().coerceAtLeast(16)
            val rgb = shrink(pixels, w, h, tw, th)
            val grey = FloatArray(tw * th) { i -> 0.299f * rgb[i * 3] + 0.587f * rgb[i * 3 + 1] + 0.114f * rgb[i * 3 + 2] }

            val xs = ArrayList<Float>(); val ys = ArrayList<Float>(); val words = ArrayList<LongArray>()
            var level = grey; var lw = tw; var lh = th; var scale = 1f
            var left = POINTS
            for (n in 0 until LEVELS) {
                if (min(lw, lh) < 2 * REACH + 6) break
                val smooth = blur(level, lw, lh)
                val share = if (n == LEVELS - 1) left else (POINTS * SHARE[n]).roundToInt().coerceAtMost(left)
                val found = corners(smooth, lw, lh, share)
                left -= found.size
                for (at in found) {
                    val x = at % lw; val y = at / lw
                    xs += (x + 0.5f) * scale; ys += (y + 0.5f) * scale
                    words += describe(smooth, lw, x, y)
                }
                scale *= STEP
                val nw = (tw / scale).roundToInt(); val nh = (th / scale).roundToInt()
                if (n < LEVELS - 1 && min(nw, nh) >= 2 * REACH + 6) { level = resize(grey, tw, th, nw, nh); lw = nw; lh = nh } else break
            }
            val bits = LongArray(words.size * 4)
            words.forEachIndexed { i, v -> System.arraycopy(v, 0, bits, i * 4, 4) }
            return PictureLook(
                tw, th, ByteArray(grey.size) { grey[it].roundToInt().coerceIn(0, 255).toByte() }, xs.toFloatArray(), ys.toFloatArray(), bits,
                sharpness = sharpnessOf(grey, tw, th), contrast = contrastOf(grey), hue = PictureHue.of(rgb, tw, th), flatness = flatnessOf(grey, tw, th),
            )
        }

        private val SHARE = floatArrayOf(0.4f, 0.27f, 0.19f, 0.14f)

        // -------------------------------------------------------------- the same picture?

        /** Whether [a] and [b] show the same picture: resized, recompressed, cropped, marked, or on another background. */
        fun same(a: PictureLook, b: PictureLook): Boolean = compare(a, b).same

        /** What the comparison saw; [same] is the verdict. */
        class Match(val points: Int, val agree: Int, val differ: Int, val shared: Float, val covered: Float, val same: Boolean)

        private val NONE = Match(0, 0, 0, 0f, 0f, false)

        fun compare(a: PictureLook, b: PictureLook): Match {
            if (a.details < FEW || b.details < FEW) return plain(a, b)
            val n = pairUp(a, b)
            if (n.size / 2 < 8) return if (a.details < SOME && b.details < SOME) plain(a, b) else NONE
            val fit = align(a, b, n) ?: return NONE
            return overlay(a, b, fit)
        }

        /** Drawings and logos have too few details to line up: they have to look alike all over. */
        private fun plain(a: PictureLook, b: PictureLook): Match {
            val shape = (a.width.toFloat() / a.height) / (b.width.toFloat() / b.height)
            if (shape !in 0.96f..1.04f) return NONE
            val n = 48
            val x = resize(a.grey(), a.width, a.height, n, n); val y = resize(b.grey(), b.width, b.height, n, n)
            val same = correlation(x, y) > 0.985f && x.indices.sumOf { abs(x[it] - y[it]).toDouble() } / x.size < 7.0
            return Match(0, 0, 0, 1f, 1f, same)
        }

        /** For each detail of [a], the one in [b] that is clearly the most like it. */
        private fun pairUp(a: PictureLook, b: PictureLook): IntArray {
            val out = IntArray(a.details * 2); var n = 0
            val ab = a.bits; val bb = b.bits
            for (i in 0 until a.details) {
                // The clearest details come first: when hardly any of those is there, it's another picture.
                if (i == PROBE && n / 2 < PROBE_FOUND) return IntArray(0)
                val o = i * 4
                val w0 = ab[o]; val w1 = ab[o + 1]; val w2 = ab[o + 2]; val w3 = ab[o + 3]
                var best = 257; var next = 257; var at = -1
                for (j in 0 until b.details) {
                    val p = j * 4
                    // Most are nothing like it: the first half usually says so.
                    var d = java.lang.Long.bitCount(w0 xor bb[p]) + java.lang.Long.bitCount(w1 xor bb[p + 1])
                    if (d >= next) continue
                    d += java.lang.Long.bitCount(w2 xor bb[p + 2]) + java.lang.Long.bitCount(w3 xor bb[p + 3])
                    if (d < best) {
                        // The same spot found at two scales isn't a rival.
                        if (at < 0 || abs(b.px[at] - b.px[j]) > 4 || abs(b.py[at] - b.py[j]) > 4) next = best
                        best = d; at = j
                    } else if (d < next && (abs(b.px[at] - b.px[j]) > 4 || abs(b.py[at] - b.py[j]) > 4)) next = d
                }
                if (at >= 0 && best <= 70 && best < next * 0.82f) { out[n++] = i; out[n++] = at }
            }
            return out.copyOf(n)
        }

        /** Where [a] lies on [b]: b = scale × a + (dx, dy). */
        private class Fit(val scale: Float, val dx: Float, val dy: Float, val points: Int)

        private fun align(a: PictureLook, b: PictureLook, pairs: IntArray): Fit? {
            val n = pairs.size / 2
            val ax = FloatArray(n) { a.px[pairs[it * 2]] }; val ay = FloatArray(n) { a.py[pairs[it * 2]] }
            val bx = FloatArray(n) { b.px[pairs[it * 2 + 1]] }; val by = FloatArray(n) { b.py[pairs[it * 2 + 1]] }
            var top = 0; var ts = 1f; var tx = 0f; var ty = 0f
            var seed = 77777L
            fun roll(limit: Int): Int { seed = seed * 6364136223846793005L + 1442695040888963407L; return ((seed ushr 33) % limit).toInt() }
            fun count(s: Float, x: Float, y: Float): Int {
                var c = 0
                for (i in 0 until n) if (abs(s * ax[i] + x - bx[i]) < NEAR && abs(s * ay[i] + y - by[i]) < NEAR) c++
                return c
            }
            repeat(min(500, n * (n - 1) / 2 * 3)) {
                val i = roll(n); val j = roll(n)
                val ux = ax[j] - ax[i]; val uy = ay[j] - ay[i]
                val far = hypot(ux, uy)
                if (far < 18f) return@repeat
                val vx = bx[j] - bx[i]; val vy = by[j] - by[i]
                // Photos aren't turned: the two details have to lie in the same direction.
                val s = hypot(vx, vy) / far
                if (s < 0.4f || s > 2.5f || abs(ux * vy - uy * vx) > 0.12f * far * hypot(vx, vy) || ux * vx + uy * vy < 0) return@repeat
                val x = (bx[i] + bx[j] - s * (ax[i] + ax[j])) / 2; val y = (by[i] + by[j] - s * (ay[i] + ay[j])) / 2
                val c = count(s, x, y)
                if (c > top) { top = c; ts = s; tx = x; ty = y }
            }
            if (top < 8) return null
            // A closer fit from everything that agrees.
            repeat(2) {
                var c = 0; var sax = 0f; var say = 0f; var sbx = 0f; var sby = 0f
                for (i in 0 until n) if (abs(ts * ax[i] + tx - bx[i]) < NEAR && abs(ts * ay[i] + ty - by[i]) < NEAR) { c++; sax += ax[i]; say += ay[i]; sbx += bx[i]; sby += by[i] }
                if (c < 4) return@repeat
                val mx = sax / c; val my = say / c; val nx = sbx / c; val ny = sby / c
                var up = 0f; var down = 0f
                for (i in 0 until n) if (abs(ts * ax[i] + tx - bx[i]) < NEAR && abs(ts * ay[i] + ty - by[i]) < NEAR) {
                    up += (ax[i] - mx) * (bx[i] - nx) + (ay[i] - my) * (by[i] - ny); down += (ax[i] - mx) * (ax[i] - mx) + (ay[i] - my) * (ay[i] - my)
                }
                if (down > 1f) { ts = up / down; tx = nx - ts * mx; ty = ny - ts * my }
            }
            // Counted once per place: a detail is often found at several scales.
            val spots = HashSet<Int>()
            for (i in 0 until n) if (abs(ts * ax[i] + tx - bx[i]) < NEAR && abs(ts * ay[i] + ty - by[i]) < NEAR) spots += (ax[i] / 5).toInt() * 1000 + (ay[i] / 5).toInt()
            return Fit(ts, tx, ty, spots.size)
        }

        /** Lays one over the other and compares them patch by patch; empty background says nothing either way. */
        private fun overlay(a: PictureLook, b: PictureLook, fit: Fit): Match {
            var agree = 0; var differ = 0; var inside = 0; var all = 0
            var yes = 0f; var no = 0f
            val size = PATCH
            val pa = FloatArray(size * size); val pb = FloatArray(size * size)
            var y = 0
            while (y + size <= a.height) {
                var x = 0
                while (x + size <= a.width) {
                    all++
                    val x0 = fit.scale * x + fit.dx; val y0 = fit.scale * y + fit.dy
                    val reach = fit.scale * size
                    if (x0 >= 0 && y0 >= 0 && x0 + reach < b.width - 1 && y0 + reach < b.height - 1) {
                        inside++
                        for (j in 0 until size) for (i in 0 until size) pa[j * size + i] = (a.shade[(y + j) * a.width + x + i].toInt() and 255).toFloat()
                        val ta = spread(pa)
                        var best = -1f; var tb = 0f
                        // A pixel either way: the two were rarely shrunk alike.
                        for (oy in -1..1) for (ox in -1..1) {
                            for (j in 0 until size) for (i in 0 until size) pb[j * size + i] = at(b, x0 + ox + (i + 0.5f) * fit.scale - 0.5f, y0 + oy + (j + 0.5f) * fit.scale - 0.5f)
                            if (ox == 0 && oy == 0) tb = spread(pb)
                            val c = correlation(pa, pb)
                            if (c > best) best = c
                        }
                        if (ta >= TEXTURE || tb >= TEXTURE) {
                            // What it shows is in the middle. Around the edges a new background is allowed to disagree.
                            val rx = (x + size / 2f) / a.width * 2 - 1; val ry = (y + size / 2f) / a.height * 2 - 1
                            val weight = 1.25f - min(1f, rx * rx + ry * ry * 0.5f)
                            if (best >= 0.72f && min(ta, tb) > max(ta, tb) * 0.3f) { agree++; yes += weight } else { differ++; no += weight }
                        }
                    }
                    x += size
                }
                y += size
            }
            val covered = inside / all.coerceAtLeast(1).toFloat()
            // How much of the other picture that is.
            val other = (min(b.width.toFloat(), fit.scale * a.width + fit.dx) - max(0f, fit.dx)).coerceAtLeast(0f) *
                (min(b.height.toFloat(), fit.scale * a.height + fit.dy) - max(0f, fit.dy)).coerceAtLeast(0f) / (b.width * b.height)
            val shared = if (yes + no <= 0f) 0f else yes / (yes + no)
            val whole = min(covered, other); val most = max(covered, other)
            // Details that line up by the dozen settle it, unless what's in the middle is something else.
            val enough = if (fit.points >= MANY) 0.58f else 0.68f
            val same = fit.points >= 12 && agree >= 10 && shared >= enough && whole >= 0.4f && most >= 0.7f
            return Match(fit.points, agree, differ, shared, whole, same)
        }

        private const val PROBE = 64
        private const val PROBE_FOUND = 9
        private const val FEW = 14
        private const val MANY = 50
        private const val SOME = 40
        private const val NEAR = 2.6f
        private const val PATCH = 11
        private const val TEXTURE = 7f

        // -------------------------------------------------------------- pixels

        private fun at(p: PictureLook, x: Float, y: Float): Float {
            val cx = x.coerceIn(0f, p.width - 1.001f); val cy = y.coerceIn(0f, p.height - 1.001f)
            val ix = cx.toInt(); val iy = cy.toInt(); val fx = cx - ix; val fy = cy - iy
            val o = iy * p.width + ix; val g = p.shade; val d = o + p.width
            val top = (g[o].toInt() and 255) * (1 - fx) + (g[o + 1].toInt() and 255) * fx
            return top * (1 - fy) + ((g[d].toInt() and 255) * (1 - fx) + (g[d + 1].toInt() and 255) * fx) * fy
        }

        private fun spread(v: FloatArray): Float {
            var s = 0f; for (x in v) s += x
            val m = s / v.size; var q = 0f; for (x in v) q += (x - m) * (x - m)
            return sqrt(q / v.size)
        }

        private fun correlation(a: FloatArray, b: FloatArray): Float {
            var sa = 0f; var sb = 0f
            for (i in a.indices) { sa += a[i]; sb += b[i] }
            val ma = sa / a.size; val mb = sb / b.size
            var ab = 0f; var aa = 0f; var bb = 0f
            for (i in a.indices) { val x = a[i] - ma; val y = b[i] - mb; ab += x * y; aa += x * x; bb += y * y }
            return if (aa < 1e-3f || bb < 1e-3f) 0f else ab / sqrt(aa * bb)
        }

        /** Every pixel counts for the small picture: skipping some would turn fabric and foliage into noise. */
        private fun shrink(p: IntArray, w: Int, h: Int, tw: Int, th: Int): FloatArray {
            val out = FloatArray(tw * th * 3); val n = IntArray(tw * th)
            if (w <= tw || h <= th) {
                for (y in 0 until th) for (x in 0 until tw) {
                    val c = p[(y * h / th) * w + x * w / tw]; val o = (y * tw + x) * 3
                    out[o] = (c ushr 16 and 255).toFloat(); out[o + 1] = (c ushr 8 and 255).toFloat(); out[o + 2] = (c and 255).toFloat()
                }
                return out
            }
            for (y in 0 until h) {
                val row = y * th / h * tw
                for (x in 0 until w) {
                    val c = p[y * w + x]; val o = row + x * tw / w
                    // See-through parts are shown on white.
                    val a = c ushr 24; val under = 255 - a
                    out[o * 3] += ((c ushr 16 and 255) * a / 255 + under).toFloat(); out[o * 3 + 1] += ((c ushr 8 and 255) * a / 255 + under).toFloat(); out[o * 3 + 2] += ((c and 255) * a / 255 + under).toFloat()
                    n[o]++
                }
            }
            for (i in n.indices) { val c = n[i].coerceAtLeast(1); out[i * 3] /= c; out[i * 3 + 1] /= c; out[i * 3 + 2] /= c }
            return out
        }

        private fun resize(g: FloatArray, w: Int, h: Int, tw: Int, th: Int): FloatArray {
            val out = FloatArray(tw * th)
            for (y in 0 until th) {
                val fy = ((y + 0.5f) * h / th - 0.5f).coerceIn(0f, h - 1.001f); val iy = fy.toInt(); val ry = fy - iy
                for (x in 0 until tw) {
                    val fx = ((x + 0.5f) * w / tw - 0.5f).coerceIn(0f, w - 1.001f); val ix = fx.toInt(); val rx = fx - ix
                    val o = iy * w + ix
                    out[y * tw + x] = (g[o] * (1 - rx) + g[o + 1] * rx) * (1 - ry) + (g[o + w] * (1 - rx) + g[o + w + 1] * rx) * ry
                }
            }
            return out
        }

        /** A light blur (1 4 6 4 1 both ways), so single pixels don't decide. */
        private fun blur(g: FloatArray, w: Int, h: Int): FloatArray {
            val t = FloatArray(g.size); val out = FloatArray(g.size)
            for (y in 0 until h) for (x in 0 until w) {
                val o = y * w
                t[o + x] = (g[o + max(0, x - 2)] + g[o + min(w - 1, x + 2)] + 4 * (g[o + max(0, x - 1)] + g[o + min(w - 1, x + 1)]) + 6 * g[o + x]) / 16
            }
            for (y in 0 until h) for (x in 0 until w)
                out[y * w + x] = (t[max(0, y - 2) * w + x] + t[min(h - 1, y + 2) * w + x] + 4 * (t[max(0, y - 1) * w + x] + t[min(h - 1, y + 1) * w + x]) + 6 * t[y * w + x]) / 16
            return out
        }

        /** The spots easiest to find again: corners and dots, spread over the whole picture. */
        private fun corners(g: FloatArray, w: Int, h: Int, limit: Int): IntArray {
            val score = FloatArray(w * h)
            val edge = REACH + 1
            val xx = FloatArray(w * h); val yy = FloatArray(w * h); val xy = FloatArray(w * h)
            for (y in 1 until h - 1) for (x in 1 until w - 1) {
                val o = y * w + x
                val dx = g[o + 1] - g[o - 1]; val dy = g[o + w] - g[o - w]
                xx[o] = dx * dx; yy[o] = dy * dy; xy[o] = dx * dy
            }
            for (y in edge until h - edge) for (x in edge until w - edge) {
                var a = 0f; var b = 0f; var c = 0f
                for (j in -2..2) { val r = (y + j) * w + x; for (i in -2..2) { a += xx[r + i]; b += yy[r + i]; c += xy[r + i] } }
                // The weaker of the two directions: a line is only sharp across.
                score[y * w + x] = (a + b) / 2 - sqrt((a - b) * (a - b) / 4 + c * c)
            }
            val found = ArrayList<Int>()
            for (y in edge until h - edge) for (x in edge until w - edge) {
                val o = y * w + x; val s = score[o]
                if (s < 60f) continue
                var top = true
                search@ for (j in -2..2) for (i in -2..2) { val q = score[o + j * w + i]; if (q > s || (q == s && (j < 0 || (j == 0 && i < 0)))) { top = false; break@search } }
                if (top) found += o
            }
            // A share for every part of the picture, so one patterned sleeve doesn't take them all.
            val cell = max(12, max(w, h) / 7)
            val across = w / cell + 1
            val byCell = found.groupBy { (it / w / cell) * across + (it % w) / cell }.values.map { l -> l.sortedByDescending { score[it] } }
            val out = ArrayList<Int>(limit)
            var turn = 0
            while (out.size < limit) {
                val row = byCell.mapNotNull { it.getOrNull(turn) }.sortedByDescending { score[it] }
                if (row.isEmpty()) break
                for (o in row) if (out.size < limit) out += o
                turn++
            }
            return out.toIntArray()
        }

        private fun describe(g: FloatArray, w: Int, x: Int, y: Int): LongArray {
            val out = LongArray(4); val o = y * w + x
            for (i in 0 until 256) {
                val p = i * 4
                if (g[o + pairs[p + 1] * w + pairs[p]] < g[o + pairs[p + 3] * w + pairs[p + 2]]) out[i ushr 6] = out[i ushr 6] or (1L shl (i and 63))
            }
            return out
        }

        // -------------------------------------------------------------- how good is it?

        private fun sharpnessOf(g: FloatArray, w: Int, h: Int): Float {
            // The sharpest third counts: a blurred background behind a sharp face is how it should be.
            val cell = 16; val cells = ArrayList<Float>()
            var y = 1
            while (y + cell < h) {
                var x = 1
                while (x + cell < w) {
                    var s = 0f
                    for (j in 0 until cell) for (i in 0 until cell) { val o = (y + j) * w + x + i; val l = 4 * g[o] - g[o - 1] - g[o + 1] - g[o - w] - g[o + w]; s += l * l }
                    cells += sqrt(s / (cell * cell)); x += cell
                }
                y += cell
            }
            if (cells.isEmpty()) return 0f
            cells.sortDescending()
            return cells.take(max(1, cells.size / 3)).average().toFloat()
        }

        private fun contrastOf(g: FloatArray): Float {
            val bins = IntArray(256); for (v in g) bins[v.toInt().coerceIn(0, 255)]++
            fun level(part: Float): Int { var n = (g.size * part).toInt(); for (i in 0..255) { n -= bins[i]; if (n < 0) return i }; return 255 }
            return (level(0.95f) - level(0.05f)) / 255f
        }

        private fun flatnessOf(g: FloatArray, w: Int, h: Int): Float {
            var flat = 0; var n = 0
            for (y in 1 until h - 1) for (x in 1 until w - 1) {
                val o = y * w + x; n++
                if (abs(g[o] - g[o + 1]) + abs(g[o] - g[o - 1]) + abs(g[o] - g[o + w]) + abs(g[o] - g[o - w]) < 2.2f) flat++
            }
            return if (n == 0) 1f else flat / n.toFloat()
        }
    }
}

/** The colour a picture is remembered by. */
enum class PictureHue(val label: String, val argb: Int) {
    RED("Red", 0xFFD93A3A.toInt()), ORANGE("Orange", 0xFFEE8434.toInt()), YELLOW("Yellow", 0xFFEFC93B.toInt()), GREEN("Green", 0xFF4C9A52.toInt()),
    BLUE("Blue", 0xFF3F7FD6.toInt()), PURPLE("Purple", 0xFF8556C4.toInt()), PINK("Pink", 0xFFE06AA3.toInt()),
    DARK("Dark", 0xFF26262A.toInt()), LIGHT("Light", 0xFFEDEBE6.toInt()), GREY("Grey", 0xFF8E8E93.toInt());

    companion object {
        /** From red, green and blue in turn, 0 to 255. Lively colours count more than dull ones, the middle more than the rim. */
        internal fun of(rgb: FloatArray, w: Int, h: Int): PictureHue {
            val n = w * h
            val votes = FloatArray(entries.size); var lively = 0f; var light = 0f; var all = 0f
            for (i in 0 until n) {
                val r = rgb[i * 3] / 255f; val g = rgb[i * 3 + 1] / 255f; val b = rgb[i * 3 + 2] / 255f
                val hi = max(r, max(g, b)); val lo = min(r, min(g, b)); val c = hi - lo
                val ax = (i % w - w / 2f) / (w / 2f); val ay = (i / w - h / 2f) / (h / 2f)
                val middle = 1.15f - 0.9f * min(1f, (ax * ax + ay * ay) / 1.3f)
                light += (hi + lo) / 2 * middle; all += middle
                val s = if (hi <= 0f) 0f else c / hi
                if (s < 0.28f || hi < 0.18f) continue
                val h = (when (hi) { r -> (g - b) / c + (if (g < b) 6 else 0); g -> (b - r) / c + 2; else -> (r - g) / c + 4 }) * 60
                val at = when {
                    h < 14 || h >= 349 -> if (hi > 0.75f && s < 0.55f) PINK else RED
                    // Skin, wood and sand are orange by the numbers but nobody would call them that.
                    h < 42 -> if (s < 0.55f) null else ORANGE
                    h < 68 -> YELLOW
                    h < 165 -> GREEN
                    h < 255 -> BLUE
                    h < 295 -> PURPLE
                    else -> PINK
                } ?: continue
                val weight = c * s * middle
                votes[at.ordinal] += weight; lively += weight
            }
            val top = votes.indices.maxBy { votes[it] }
            if (lively / all > 0.025f && votes[top] > lively * 0.3f) return entries[top]
            return when { light / all < 0.28f -> DARK; light / all > 0.72f -> LIGHT; else -> GREY }
        }
    }
}
