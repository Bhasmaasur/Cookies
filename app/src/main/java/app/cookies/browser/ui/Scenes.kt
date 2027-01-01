package app.cookies.browser.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import app.cookies.browser.ui.theme.Scene
import app.cookies.browser.ui.theme.hsvOf
import app.cookies.browser.ui.theme.turned
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.math.abs

/** One layer of a scene: shapes of one colour, filled, or drawn as lines [line] wide. */
internal class SceneLayer(val path: Path, val color: Color, val line: Float = 0f)

/**
 * Draws the scenes behind the home page. It's all plain shapes, the same every time, worked out once and
 * then only painted: it costs nothing while the page stands still. The middle, where the greeting and the
 * quote are, stays clear.
 *
 * Everything is measured on a page 390 wide; [u] is one of those, so a small preview shows the same picture.
 */
internal class ScenePainter(private val width: Float, private val height: Float, density: Float, private val a: Color, private val b: Color, private val dark: Boolean) {
    private val u = minOf(width / 390f, density).coerceAtLeast(0.01f)
    private val w = width / u
    private val h = height / u
    private val rnd = Random(7)
    private val layers = ArrayList<SceneLayer>()

    // ---- tools

    /** Adds a layer. [strength] is how much of the colour shows: 1 is as much as a scene may have. */
    private fun ink(color: Color, strength: Float = 1f, line: Float = 0f, draw: Path.() -> Unit) {
        val path = Path()
        path.draw()
        layers += SceneLayer(path, color.copy(alpha = ((if (dark) 0.34f else 0.30f) * strength).coerceIn(0f, 1f)), line * u)
    }
    private fun Path.to(x: Float, y: Float) = lineTo(x * u, y * u)
    private fun Path.from(x: Float, y: Float) = moveTo(x * u, y * u)
    private fun Path.curve(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) = cubicTo(x1 * u, y1 * u, x2 * u, y2 * u, x3 * u, y3 * u)
    private fun Path.oval(x: Float, y: Float, rx: Float, ry: Float = rx) = addOval(Rect((x - rx) * u, (y - ry) * u, (x + rx) * u, (y + ry) * u))
    private fun random(from: Float, to: Float) = from + rnd.nextFloat() * (to - from)
    private fun rad(degrees: Float) = (degrees * PI / 180).toFloat()

    /** A closed or open line through points given around (0, 0), turned and moved into place. */
    private fun Path.shape(x: Float, y: Float, size: Float, turn: Float, vararg p: Float) {
        // Each step is a curve of three points; the first two numbers are where it starts.
        val c = cos(rad(turn)) * size
        val s = sin(rad(turn)) * size
        fun px(i: Int) = x + p[i] * c - p[i + 1] * s
        fun py(i: Int) = y + p[i] * s + p[i + 1] * c
        from(px(0), py(0))
        var i = 2
        while (i + 5 < p.size) { curve(px(i), py(i), px(i + 2), py(i + 2), px(i + 4), py(i + 4)); i += 6 }
        close()
    }
    private fun Path.points(x: Float, y: Float, turn: Float, n: Int, radius: (Int) -> Float) {
        for (i in 0 until n) {
            val t = rad(turn + 360f * i / n)
            val r = radius(i)
            if (i == 0) from(x + r * cos(t), y + r * sin(t)) else to(x + r * cos(t), y + r * sin(t))
        }
        close()
    }
    private fun Path.sparkle(x: Float, y: Float, r: Float) {
        val k = r * 0.12f
        from(x, y - r); curve(x + k, y - k, x + k, y - k, x + r, y); curve(x + k, y + k, x + k, y + k, x, y + r)
        curve(x - k, y + k, x - k, y + k, x - r, y); curve(x - k, y - k, x - k, y - k, x, y - r); close()
    }
    private fun Path.heart(x: Float, y: Float, r: Float, turn: Float) = shape(x, y, r, turn,
        0f, -0.45f, -0.20f, -0.95f, -1.02f, -0.92f, -1.02f, -0.24f, -1.02f, 0.28f, -0.42f, 0.60f, 0f, 0.98f,
        0.42f, 0.60f, 1.02f, 0.28f, 1.02f, -0.24f, 1.02f, -0.92f, 0.20f, -0.95f, 0f, -0.45f)
    private fun Path.leaf(x: Float, y: Float, r: Float, turn: Float) = shape(x, y, r, turn,
        0f, 1f, -0.75f, 0.45f, -0.62f, -0.50f, 0f, -1f, 0.62f, -0.50f, 0.75f, 0.45f, 0f, 1f)
    private fun Path.petal(x: Float, y: Float, r: Float, turn: Float) = shape(x, y, r, turn,
        0f, 1f, -0.80f, 0.55f, -0.85f, -0.45f, -0.30f, -0.98f, -0.20f, -0.80f, -0.08f, -0.72f, 0f, -0.70f,
        0.08f, -0.72f, 0.20f, -0.80f, 0.30f, -0.98f, 0.85f, -0.45f, 0.80f, 0.55f, 0f, 1f)
    private fun Path.drop(x: Float, y: Float, r: Float, turn: Float) = shape(x, y, r, turn,
        0f, -1f, 0.35f, -0.35f, 0.66f, 0.05f, 0.66f, 0.40f, 0.66f, 0.80f, 0.34f, 1f, 0f, 1f, -0.34f, 1f, -0.66f, 0.80f, -0.66f, 0.40f, -0.66f, 0.05f, -0.35f, -0.35f, 0f, -1f)
    private fun Path.pebble(x: Float, y: Float, r: Float, turn: Float) = shape(x, y, r, turn,
        0f, -0.86f, 0.62f, -0.90f, 1f, -0.52f, 0.96f, 0.05f, 0.92f, 0.62f, 0.50f, 0.88f, -0.05f, 0.84f, -0.66f, 0.82f, -1f, 0.48f, -0.95f, -0.08f, -0.90f, -0.60f, -0.55f, -0.82f, 0f, -0.86f)
    private fun Path.stick(x: Float, y: Float, length: Float, turn: Float) {
        val dx = cos(rad(turn)) * length / 2
        val dy = sin(rad(turn)) * length / 2
        from(x - dx, y - dy); to(x + dx, y + dy)
    }
    private fun Path.arc(x: Float, y: Float, r: Float, from: Float, sweep: Float) {
        // A quarter at a time, as curves: the same on any Android.
        val n = (kotlin.math.abs(sweep) / 45f).toInt().coerceAtLeast(1)
        val step = rad(sweep / n)
        val k = (4f / 3f * kotlin.math.tan(step / 4f)) * r
        var t = rad(from)
        from(x + r * cos(t), y + r * sin(t))
        repeat(n) {
            val e = t + step
            curve(x + r * cos(t) - k * sin(t), y + r * sin(t) + k * cos(t), x + r * cos(e) + k * sin(e), y + r * sin(e) - k * cos(e), x + r * cos(e), y + r * sin(e))
            t = e
        }
    }
    /** A smooth line through [ys], evenly spread over the page, then closed along the bottom. */
    private fun Path.hills(ys: List<Float>, closeAt: Float = h + 10f) {
        val step = (w + 40f) / (ys.size - 1)
        from(-20f, ys[0])
        for (i in 1 until ys.size) { val x = -20f + i * step; curve(x - step / 2, ys[i - 1], x - step / 2, ys[i], x, ys[i]) }
        to(w + 20f, closeAt); to(-20f, closeAt); close()
    }
    private fun wave(base: Float, height: Float, count: Int, phase: Float) = List(count * 2 + 1) { base + (if ((it + phase.toInt()) % 2 == 0) -height else height) * (0.8f + 0.4f * rnd.nextFloat()) }

    /** Whether a place is in the middle, where the words are: a box with round corners. */
    private fun middle(x: Float, y: Float, tall: Float): Boolean {
        val dx = (x / w - 0.5f) / minOf(0.48f, 250f / w)
        val dy = (y / h - 0.512f) / tall
        return dx * dx * dx * dx + dy * dy * dy * dy < 1f
    }

    /** Places spread evenly but not in rows. Nothing in the middle, where the words are. */
    private fun places(cell: Float, most: Int = 60, clear: Boolean = true): List<Triple<Float, Float, Int>> {
        val columns = (w / cell).toInt().coerceAtLeast(2)
        val rows = (h / cell).toInt().coerceAtLeast(2)
        // On a screen on its side, and in a small preview, the words take most of the height.
        val tall = if (h < w * 1.2f) 0.42f else 0.228f
        val all = ArrayList<Triple<Float, Float, Int>>()
        for (r in 0 until rows) for (c in 0 until columns) {
            val x = w * (c + 0.5f + random(-0.36f, 0.36f) + if (r % 2 == 0) 0.18f else -0.18f) / columns
            val y = h * (r + 0.5f + random(-0.34f, 0.34f)) / rows
            if (!clear || !middle(x, y, tall)) all += Triple(x, y, all.size)
        }
        return all.take(most)
    }
    /** The same shape scattered over the page in both colours. */
    private fun scatter(cell: Float, small: Float, large: Float, strength: Float = 1f, turn: Float = 180f, line: Float = 0f, shape: Path.(Float, Float, Float, Float) -> Unit) {
        val all = places(cell).map { (x, y, i) -> floatArrayOf(x, y, random(small, large), random(-turn, turn), i.toFloat()) }
        for (k in 0..1) ink(if (k == 0) a else b, strength * if (k == 0) 0.85f else 1f, line) { all.filter { it[4].toInt() % 2 == k }.forEach { shape(it[0], it[1], it[2], it[3]) } }
    }
    /** Five lively colours around the look's own two. */
    private val party = listOf(a, b, turned(a, 70f, 0.85f), turned(b, 60f, 0.85f), turned(a, 180f, 0.85f))

    // ---- the scenes

    fun paint(scene: Scene): List<SceneLayer> {
        when (scene) {
            Scene.NONE -> {}
            Scene.STARS -> { scatter(78f, 4f, 11f) { x, y, r, _ -> sparkle(x, y, r) }; dust(70) }
            Scene.SPIRAL -> {
                for (arm in 0..1) ink(if (arm == 0) a else b, 0.75f) {
                    for (i in 6..64) {
                        val t = i * 9.5f + arm * 180f
                        val r = 3.4f * i
                        oval(w * 0.86f + r * cos(rad(t)) + random(-6f, 6f), h * 0.12f + r * 0.62f * sin(rad(t)) + random(-6f, 6f), random(1f, 3.6f))
                    }
                }
                scatter(104f, 4f, 9f) { x, y, r, _ -> sparkle(x, y, r) }; dust(60)
            }
            Scene.BUBBLES -> {
                scatter(84f, 8f, 26f, 0.9f, line = 1.6f) { x, y, r, _ -> oval(x, y, r) }
                ink(b, 0.35f) { places(84f).forEach { (x, y, _) -> oval(x, y, random(5f, 12f)) } }
            }
            Scene.DOTS -> scatter(80f, 6f, 22f, 0.75f) { x, y, r, _ -> oval(x, y, r) }
            Scene.CHIPS -> scatter(84f, 7f, 17f, 0.95f) { x, y, r, t -> pebble(x, y, r, t) }
            Scene.SEEDS -> scatter(66f, 5f, 8f, 1f, turn = 24f) { x, y, r, t -> drop(x, y, r, t) }
            Scene.LEAVES -> {
                val all = places(86f).map { (x, y, i) -> floatArrayOf(x, y, random(12f, 24f), random(-180f, 180f), i.toFloat()) }
                for (k in 0..1) ink(if (k == 0) a else b, 0.85f) { all.filter { it[4].toInt() % 2 == k }.forEach { leaf(it[0], it[1], it[2], it[3]) } }
                ink(if (dark) Color.Black else Color.White, 1.6f, 1.2f) { all.forEach { stick(it[0], it[1], it[2] * 1.5f, it[3] + 90f) } }
            }
            Scene.PETALS -> scatter(80f, 8f, 17f, 0.95f) { x, y, r, t -> petal(x, y, r, t) }
            Scene.HEARTS -> scatter(84f, 7f, 18f, 0.9f, turn = 28f) { x, y, r, t -> heart(x, y, r, t) }
            Scene.STARLETS -> scatter(84f, 8f, 19f, 0.9f, turn = 40f) { x, y, r, t -> points(x, y, t - 90f, 10) { if (it % 2 == 0) r else r * 0.48f } }
            Scene.SPRINKLES, Scene.CONFETTI -> {
                val all = places(62f).map { (x, y, i) -> floatArrayOf(x, y, random(11f, 17f), random(-180f, 180f), i.toFloat()) }
                party.forEachIndexed { k, colour ->
                    val mine = all.filter { it[4].toInt() % party.size == k }
                    if (scene == Scene.SPRINKLES) ink(colour, 1.05f, 5f) { mine.forEach { stick(it[0], it[1], it[2], it[3]) } }
                    else {
                        ink(colour, 1.05f) { mine.forEach { if (it[4].toInt() % 3 == 0) oval(it[0], it[1], it[2] * 0.32f) else if (it[4].toInt() % 3 == 1) points(it[0], it[1], it[3], 4) { i -> it[2] * if (i % 2 == 0) 0.62f else 0.40f } } }
                        ink(colour, 1.05f, 3f) { mine.filter { it[4].toInt() % 3 == 2 }.forEach { shape(it[0], it[1], it[2], it[3], -0.6f, 0f, -0.3f, -0.6f, 0f, -0.6f, 0f, 0f, 0f, 0.6f, 0.3f, 0.6f, 0.6f, 0f, 0.3f, 0.5f, 0.05f, 0.5f, 0f, 0f, -0.05f, -0.5f, -0.3f, -0.5f, -0.6f, 0f) } }
                    }
                }
            }
            Scene.CHERRIES -> {
                val all = places(104f).map { (x, y, _) -> floatArrayOf(x, y, random(9f, 14f), random(-14f, 14f)) }
                ink(b, 0.9f, 1.8f) { all.forEach { (x, y, r, t) -> from(x - r, y); curve(x - r * 0.6f, y - r * 1.6f, x, y - r * 2.4f, x + r * 0.6f + t * 0.1f, y - r * 3f); from(x + r * 1.3f, y + r * 0.4f); curve(x + r * 1.2f, y - r * 1.2f, x + r, y - r * 2.2f, x + r * 0.6f + t * 0.1f, y - r * 3f) } }
                ink(a, 0.95f) { all.forEach { (x, y, r) -> oval(x - r, y + r * 0.7f, r); oval(x + r * 1.3f, y + r * 1.1f, r) } }
                ink(Color.White, 1.2f) { all.forEach { (x, y, r) -> oval(x - r * 1.35f, y + r * 0.4f, r * 0.22f); oval(x + r * 0.95f, y + r * 0.8f, r * 0.22f) } }
            }
            Scene.SLICES -> for ((x, y, r) in listOf(Triple(w * 0.02f, h * 0.13f, 78f), Triple(w * 0.97f, h * 0.27f, 52f), Triple(w * 0.93f, h * 0.88f, 92f), Triple(w * 0.08f, h * 0.80f, 46f))) {
                ink(a, 0.85f, r * 0.075f) { oval(x, y, r) }
                ink(b, 0.9f) {
                    for (i in 0 until 9) {
                        val t = 40f * i + 7f
                        val c = r * 0.13f
                        val mx = x + c * cos(rad(t)); val my = y + c * sin(rad(t))
                        from(mx, my)
                        to(mx + r * 0.72f * cos(rad(t - 15f)), my + r * 0.72f * sin(rad(t - 15f)))
                        curve(mx + r * 0.84f * cos(rad(t - 7f)), my + r * 0.84f * sin(rad(t - 7f)), mx + r * 0.84f * cos(rad(t + 7f)), my + r * 0.84f * sin(rad(t + 7f)), mx + r * 0.72f * cos(rad(t + 15f)), my + r * 0.72f * sin(rad(t + 15f)))
                        close()
                    }
                }
            }
            Scene.DRIPS -> {
                for (k in 0..1) ink(if (k == 0) b else a, if (k == 0) 0.7f else 1f) {
                    val n = 7
                    val step = (w + 40f) / n
                    val top = if (k == 0) 46f else 26f
                    from(-20f, -10f); to(-20f, top)
                    for (i in 0 until n) {
                        val x = -20f + i * step
                        val deep = top + random(30f, if (i in 2..4) 74f else 124f)
                        val r = step * 0.26f
                        curve(x + step * 0.10f, top, x + step * 0.18f, top + 8f, x + step * 0.20f, top + 24f)
                        to(x + step * 0.20f, deep)
                        curve(x + step * 0.20f, deep + r * 1.35f, x + step * 0.20f + 2 * r, deep + r * 1.35f, x + step * 0.20f + 2 * r, deep)
                        to(x + step * 0.20f + 2 * r, top + 24f)
                        curve(x + step * 0.74f, top + 8f, x + step * 0.90f, top, x + step, top)
                    }
                    to(w + 30f, -10f); close()
                }
                ink(a, 0.6f) { places(110f).filter { it.second > h * 0.66f }.forEach { (x, y, _) -> pebble(x, y, random(6f, 13f), random(-90f, 90f)) } }
            }
            Scene.STEAM -> for (k in 0..1) ink(if (k == 0) a else b, 0.8f, 5f) {
                for (i in 0..4) {
                    val x = w * (0.10f + 0.20f * i) + k * 26f + random(-8f, 8f)
                    var y = h + 10f
                    from(x, y)
                    val tall = if (i in 1..3) 3 else 5
                    repeat(tall) { j -> val up = random(38f, 52f); val side = if ((j + i) % 2 == 0) 18f else -18f; curve(x + side, y - up * 0.33f, x + side, y - up * 0.66f, x, y - up); y -= up }
                }
            }
            Scene.HORIZON -> {
                val r = minOf(w * 0.40f, h * 0.27f)
                val y = h * 0.93f
                ink(b, 0.55f) { oval(w / 2, y, r * 1.42f) }
                ink(a, 0.75f) { oval(w / 2, y, r) }
                for (i in 0..5) ink(if (i % 2 == 0) a else b, 0.9f, 3.4f) { val yy = y - r * 0.55f + i * r * 0.17f; val half = r * (0.25f + 0.20f * i); from(w / 2 - half, yy); to(w / 2 + half, yy) }
                ink(b, 0.8f, 2.4f) { for ((x, yy) in listOf(0.20f to 0.17f, 0.31f to 0.145f, 0.74f to 0.22f)) { val s = 11f; from(w * x - s, h * yy); curve(w * x - s * 0.6f, h * yy - s * 0.7f, w * x - s * 0.2f, h * yy - s * 0.5f, w * x, h * yy); curve(w * x + s * 0.2f, h * yy - s * 0.5f, w * x + s * 0.6f, h * yy - s * 0.7f, w * x + s, h * yy) } }
            }
            Scene.WAVES -> {
                // A sea in one family of colours, even when the look's second colour is far from its first.
                val apart = kotlin.math.abs(hsvOf(a)[0] - hsvOf(b)[0]).let { minOf(it, 360f - it) }
                val foam = if (apart > 60f) turned(a, -16f, 0.85f) else b
                for (i in 0..3) ink(if (i % 2 == 0) foam else a, 0.55f + 0.12f * i) { hills(wave(h * (0.80f + 0.055f * i), 9f - i, 4 + i % 2, i.toFloat())) }
                scatter(96f, 3f, 9f, 0.7f, line = 1.4f) { x, y, r, _ -> if (y < h * 0.76f) oval(x, y, r) }
            }
            Scene.DUNES -> {
                ink(b, 0.75f) { oval(w * 0.80f, h * 0.15f, 44f) }; ink(b, 0.32f) { oval(w * 0.80f, h * 0.15f, 72f) }
                ink(b, 0.65f) { hills(listOf(h * 0.84f, h * 0.78f, h * 0.83f, h * 0.76f, h * 0.80f)) }
                ink(a, 0.70f) { hills(listOf(h * 0.82f, h * 0.87f, h * 0.82f, h * 0.88f)) }
                ink(a, 0.95f) { hills(listOf(h * 0.93f, h * 0.89f, h * 0.95f, h * 0.90f, h * 0.94f)) }
            }
            Scene.PEAKS -> {
                fun range(base: Float, tall: Float, n: Int, colour: Color, strength: Float, snow: Boolean) {
                    val tops = List(n) { Triple(w * (it + 0.5f + random(-0.2f, 0.2f)) / n, h * base - tall * random(0.6f, 1f), w / n * random(0.75f, 1f)) }
                    ink(colour, strength) { tops.forEach { (x, y, half) -> from(x, y); to(x + half, h + 10f); to(x - half, h + 10f); close() } }
                    if (snow) ink(Color.White, if (dark) 0.8f else 2.4f) { tops.forEach { (x, y, half) -> val d = (h - y) * 0.20f; val s = half * d / (h + 10f - y); from(x, y); to(x + s, y + d); to(x + s * 0.4f, y + d * 0.74f); to(x, y + d * 1.1f); to(x - s * 0.45f, y + d * 0.72f); to(x - s, y + d); close() } }
                }
                range(0.92f, 130f, 4, b, 0.65f, true); range(0.99f, 110f, 5, a, 0.75f, true); dust(50); scatter(120f, 5f, 9f) { x, y, r, _ -> if (y < h * 0.7f) sparkle(x, y, r) }
            }
            Scene.PINES -> {
                fun row(base: Float, n: Int, tall: Float, colour: Color, strength: Float) = ink(colour, strength) {
                    for (i in 0..n) {
                        val x = w * i / n + random(-10f, 10f)
                        val t = tall * random(0.65f, 1f) * if (x in w * 0.25f..w * 0.75f) 0.72f else 1f
                        val y = h * base
                        for (k in 0..2) { val top = y - t + t * 0.24f * k; val half = t * (0.15f + 0.07f * k); from(x, top); to(x + half, top + t * 0.36f); to(x - half, top + t * 0.36f); close() }
                        from(x - t * 0.035f, y - t * 0.2f); to(x + t * 0.035f, y - t * 0.2f); to(x + t * 0.035f, h + 10f); to(x - t * 0.035f, h + 10f); close()
                    }
                }
                ink(b, 0.45f) { hills(listOf(h * 0.86f, h * 0.82f, h * 0.87f, h * 0.83f)) }
                row(0.96f, 11, 120f, b, 0.6f); row(1.01f, 8, 128f, a, 0.8f); dust(40)
            }
            Scene.RIBBONS -> {
                val third = turned(b, -110f, 0.9f)
                listOf(a, third, b).forEachIndexed { i, colour ->
                    for (k in 0..2) ink(colour, 0.42f) {
                        val top = h * (0.03f + 0.055f * i) + 13f * k
                        val deep = 78f - 24f * k
                        from(-20f, top + 40f); curve(w * 0.25f, top - 50f, w * 0.45f, top + 90f, w * 0.70f, top + 22f); curve(w * 0.85f, top - 18f, w * 0.95f, top + 10f, w + 20f, top - 20f)
                        to(w + 20f, top - 20f + deep); curve(w * 0.95f, top + 10f + deep, w * 0.85f, top - 18f + deep, w * 0.70f, top + 22f + deep); curve(w * 0.45f, top + 90f + deep, w * 0.25f, top - 50f + deep, -20f, top + 40f + deep); close()
                    }
                }
                dust(80); scatter(130f, 4f, 9f) { x, y, r, _ -> if (y > h * 0.3f) sparkle(x, y, r) }
            }
            Scene.SPARKS -> {
                val all = List(76) { val up = random(0f, 1f); floatArrayOf(random(0f, w), h * (1f - up * up * 0.98f), random(1.6f, 5.6f) * (1f - up * 0.5f), random(-30f, 30f), it.toFloat()) }.filter { val dx = (it[0] / w - 0.5f) / 0.42f; val dy = (it[1] / h - 0.52f) / 0.22f; dx * dx + dy * dy > 1f }
                for (k in 0..1) ink(if (k == 0) a else b, 1.15f) { all.filter { it[4].toInt() % 2 == k }.forEach { leaf(it[0], it[1], it[2] * 1.5f, it[3]) } }
                ink(a, 0.45f) { hills(wave(h * 0.95f, 12f, 4, 0f)) }; ink(b, 0.5f) { hills(wave(h * 0.975f, 9f, 5, 1f)) }
            }
            Scene.FLAMES -> {
                fun tongues(base: Float, n: Int, tall: Float, colour: Color, strength: Float) = ink(colour, strength) {
                    val step = (w + 40f) / n
                    from(-20f, h + 10f); to(-20f, h * base)
                    for (i in 0 until n) {
                        val x = -20f + i * step
                        val near = kotlin.math.abs((x + step / 2) / w - 0.5f)
                        val t = tall * random(0.55f, 1f) * (0.45f + near * 1.3f)
                        val lean = step * random(-0.25f, 0.55f)
                        curve(x + step * 0.05f, h * base - t * 0.35f, x + step * 0.42f + lean * 0.2f, h * base - t * 0.45f, x + step * 0.5f + lean, h * base - t)
                        curve(x + step * 0.55f + lean * 0.4f, h * base - t * 0.5f, x + step * 1.02f, h * base - t * 0.4f, x + step, h * base)
                    }
                    to(w + 20f, h + 10f); close()
                }
                tongues(0.94f, 6, 190f, b, 0.45f); tongues(0.97f, 7, 150f, a, 0.6f); tongues(0.99f, 8, 100f, b, 0.7f)
                scatter(96f, 3f, 7f, 1.1f, turn = 30f) { x, y, r, t -> if (y < h * 0.8f) leaf(x, y, r, t) }
            }
            Scene.RAYS -> {
                val x0 = w * 0.5f; val y0 = h * 1.0f
                ink(b, 0.42f) { for (i in 0 until 12) { val t = -174f + 15.3f * i; val far = maxOf(w, h) * 1.2f; from(x0, y0); to(x0 + far * cos(rad(t - 3.6f)), y0 + far * sin(rad(t - 3.6f))); to(x0 + far * cos(rad(t + 3.6f)), y0 + far * sin(rad(t + 3.6f))); close() } }
                val r = minOf(w * 0.38f, h * 0.24f)
                ink(b, 0.6f) { oval(x0, y0, r) }; ink(a, 0.8f) { oval(x0, y0, r * 0.71f) }
            }
            Scene.FEATHERS -> {
                val all = places(118f).map { (x, y, _) -> floatArrayOf(x, y, random(20f, 32f), random(-40f, 40f)) }
                ink(a, 0.6f) { all.forEach { drop(it[0], it[1], it[2], it[3]) } }
                ink(b, 0.95f) { all.forEach { oval(it[0], it[1] + it[2] * 0.30f, it[2] * 0.44f) } }
                ink(a, 1.5f) { all.forEach { oval(it[0], it[1] + it[2] * 0.36f, it[2] * 0.25f) } }
                ink(a, 0.6f, 1.6f) { all.forEach { (x, y, r) -> from(x, y + r); curve(x + 4f, y + r * 1.5f, x - 6f, y + r * 2f, x, y + r * 2.7f) } }
            }
            Scene.RAIN -> { scatter(46f, 11f, 24f, 0.95f, line = 2.2f) { x, y, r, _ -> stick(x, y, r, 108f) }; cloud(w * 0.18f, h * 0.085f, 58f, a, 0.8f); cloud(w * 0.78f, h * 0.07f, 74f, b, 0.8f) }
            // The same sky twice: the sun and white clouds by day, stars at night. There's no moon: on the home page the Earth is in front of it (see Globe).
            Scene.SKY -> if (dark) {
                scatter(84f, 3.5f, 9f) { x, y, r, _ -> sparkle(x, y, r) }; dust(90)
                cloud(w * 0.17f, h * 0.80f, 60f, a, 0.42f); cloud(w * 0.86f, h * 0.88f, 74f, a, 0.55f); cloud(w * 0.46f, h * 0.965f, 52f, b, 0.36f)
            } else {
                val x = w * 0.79f; val y = h * 0.215f
                for ((r, k) in listOf(150f to 0.55f, 108f to 0.75f, 72f to 1f)) ink(Color.White, k) { oval(x, y, r) }
                ink(Color.White, 3f) { oval(x, y, 42f) }
                cloud(w * 0.15f, h * 0.175f, 60f, Color.White, 2.7f); cloud(w * 0.93f, h * 0.312f, 40f, Color.White, 2.5f)
                cloud(w * 0.12f, h * 0.80f, 52f, Color.White, 2f); cloud(w * 0.84f, h * 0.865f, 80f, Color.White, 2.7f); cloud(w * 0.40f, h * 0.96f, 60f, Color.White, 2.3f)
            }
            Scene.CLOUDS -> { cloud(w * 0.15f, h * 0.16f, 66f, b, 0.95f); cloud(w * 0.86f, h * 0.24f, 52f, a, 0.55f); cloud(w * 0.80f, h * 0.08f, 38f, b, 0.8f); cloud(w * 0.12f, h * 0.82f, 54f, a, 0.55f); cloud(w * 0.82f, h * 0.86f, 78f, b, 0.95f); cloud(w * 0.42f, h * 0.95f, 50f, a, 0.45f) }
            Scene.RINGS -> for ((x, y, r) in listOf(Triple(0f, h * 0.90f, 34f), Triple(w, h * 0.10f, 30f))) for (i in 1..5) ink(if (i % 2 == 0) b else a, 1.05f - 0.14f * i, 7f - i * 0.7f) { oval(x, y, r * i) }
            Scene.SWIRLS -> {
                val all = places(112f).map { (x, y, i) -> floatArrayOf(x, y, random(16f, 32f), random(-180f, 180f), i.toFloat()) }
                for (k in 0..1) for (s in all.filter { it[4].toInt() % 2 == k }) ink(if (k == 0) a else b, 0.95f, s[2] * 0.17f) { for (i in 0..44) { val t = s[3] + i * 20f; val r = s[2] * (0.06f + 0.94f * i / 44f); if (i == 0) from(s[0] + r * cos(rad(t)), s[1] + r * sin(rad(t))) else to(s[0] + r * cos(rad(t)), s[1] + r * sin(rad(t))) } }
            }
            Scene.WAFFLE -> net { x, y, far -> val s = 15f; val r = 5f; val t = rad(-14f); val c = cos(t); val d = sin(t)
                fun px(ax: Float, ay: Float) = x + ax * c - ay * d
                fun py(ax: Float, ay: Float) = y + ax * d + ay * c
                from(px(-s + r, -s), py(-s + r, -s)); to(px(s - r, -s), py(s - r, -s)); curve(px(s, -s), py(s, -s), px(s, -s), py(s, -s), px(s, -s + r), py(s, -s + r)); to(px(s, s - r), py(s, s - r)); curve(px(s, s), py(s, s), px(s, s), py(s, s), px(s - r, s), py(s - r, s))
                to(px(-s + r, s), py(-s + r, s)); curve(px(-s, s), py(-s, s), px(-s, s), py(-s, s), px(-s, s - r), py(-s, s - r)); to(px(-s, -s + r), py(-s, -s + r)); curve(px(-s, -s), py(-s, -s), px(-s, -s), py(-s, -s), px(-s + r, -s), py(-s + r, -s)); close(); far }
            Scene.COMBS -> net(hexes = true) { x, y, far -> points(x, y, 30f, 6) { 21f }; far }
            Scene.ARCS -> listOf(0xFFFF5A6E, 0xFFFF9A3D, 0xFFFFD84A, 0xFF5FD07A, 0xFF4DB2FF, 0xFF8F78F5).forEachIndexed { i, colour ->
                ink(Color(colour), 1.15f, 17f) { arc(w * 1.02f, h * 0.02f, 214f - 17.4f * i, 90f, 90f) }
                ink(Color(colour), 0.95f, 13f) { arc(-6f, h * 1.01f, 176f - 13.4f * i, 270f, 90f) }
            }
            Scene.SHINE -> {
                for ((i, x) in listOf(-0.30f, -0.02f, 0.30f, 0.86f, 1.10f).withIndex()) ink(if (i % 2 == 0) b else a, if (i % 2 == 0) 0.7f else 0.34f) { val wide = listOf(58f, 14f, 26f, 70f, 18f)[i]; val far = h * 0.62f; from(w * x, -10f); to(w * x + wide, -10f); to(w * x + wide + far, h + 10f); to(w * x + far, h + 10f); close() }
                scatter(150f, 6f, 13f, 1.1f) { x, y, r, _ -> sparkle(x, y, r) }
            }
            Scene.LINES -> { ink(b, 0.55f, 1.2f) { var y = 74f; while (y < h) { from(0f, y); to(w, y); y += 34f } }; ink(a, 0.9f, 1.6f) { from(44f, -5f); to(44f, h + 5f) } }
            Scene.DAISIES -> {
                val all = places(98f).map { (x, y, i) -> floatArrayOf(x, y, random(11f, 21f), random(0f, 60f), i.toFloat()) }
                for (k in 0..1) ink(if (k == 0) a else b, 0.85f) { all.filter { it[4].toInt() % 2 == k }.forEach { f -> for (i in 0 until 6) { val t = f[3] + 60f * i; leaf(f[0] + f[2] * 0.62f * cos(rad(t)), f[1] + f[2] * 0.62f * sin(rad(t)), f[2] * 0.52f, t + 90f) } } }
                for (k in 0..1) ink(if (k == 0) b else a, 1.7f) { all.filter { it[4].toInt() % 2 == k }.forEach { oval(it[0], it[1], it[2] * 0.26f) } }
            }
            Scene.CLOVERS -> {
                val all = places(92f).map { (x, y, i) -> floatArrayOf(x, y, random(8f, 15f), random(0f, 90f), i.toFloat()) }
                for (k in 0..1) ink(if (k == 0) a else b, 0.85f) { all.filter { it[4].toInt() % 2 == k }.forEach { f -> val leaves = if (f[4].toInt() % 5 == 0) 4 else 3; for (i in 0 until leaves) { val t = f[3] + 360f / leaves * i; heart(f[0] + f[2] * 0.95f * cos(rad(t)), f[1] + f[2] * 0.95f * sin(rad(t)), f[2] * 0.80f, t + 90f) } } }
                ink(a, 0.85f, 2f) { all.forEach { (x, y, r, t) -> from(x, y); curve(x + r * 0.3f, y + r, x + r * 0.2f, y + r * 1.7f, x + r * cos(rad(t)) * 0.8f, y + r * 2.4f) } }
            }
            Scene.PAWS -> {
                fun paw(p: Path, x: Float, y: Float, r: Float, t: Float) = with(p) {
                    heartless(x, y, r, t)
                    for ((d, turn) in listOf(1.42f to -58f, 1.62f to -20f, 1.62f to 20f, 1.42f to 58f)) { val q = rad(t + turn - 90f); leaf(x + r * d * cos(q), y + r * d * sin(q), r * 0.46f, t + turn * 0.6f) }
                }
                scatter(92f, 8f, 13f, 0.95f, turn = 40f) { x, y, r, t -> paw(this, x, y, r, t) }
            }
            Scene.ICING -> {
                for ((k, y) in listOf(h * 0.055f, h * 0.085f, h * 0.925f, h * 0.955f).withIndex()) ink(if (k % 2 == 0) a else b, 0.95f, 5f) { from(-10f, y); var x = -10f; var i = 0; while (x < w + 10f) { val up = if (i % 2 == 0) -15f else 15f; curve(x + 8f, y + up, x + 18f, y + up, x + 26f, y); x += 26f; i++ } }
                scatter(104f, 5f, 9f, 0.95f) { x, y, r, _ -> if (y > h * 0.12f && y < h * 0.89f) oval(x, y, r) }
            }
            Scene.FACETS -> for ((x, y, r) in listOf(Triple(w * 0.98f, h * 0.10f, 118f), Triple(w * 0.02f, h * 0.24f, 66f), Triple(w * 0.04f, h * 0.90f, 128f), Triple(w * 0.96f, h * 0.80f, 72f))) {
                val n = 8
                fun p(rr: Float, t: Float) = x + r * rr * cos(rad(t)) to y + r * rr * sin(rad(t))
                for (i in 0 until n) {
                    val t = 360f / n * i + 11f
                    val (ax, ay) = p(1f, t - 22.5f); val (bx, by) = p(1f, t + 22.5f); val (cx, cy) = p(0.55f, t); val (dx, dy) = p(0.55f, t + 45f)
                    ink(if (i % 2 == 0) a else b, listOf(0.85f, 0.5f, 0.3f, 0.6f, 0.95f, 0.45f, 0.35f, 0.7f)[i]) { from(ax, ay); to(bx, by); to(cx, cy); close() }
                    ink(if (i % 2 == 0) b else a, listOf(0.4f, 0.7f, 0.5f, 0.3f, 0.45f, 0.8f, 0.6f, 0.35f)[i]) { from(bx, by); to(cx, cy); to(dx, dy); close() }
                }
                ink(b, 0.4f) { points(x, y, 11f, n) { r * 0.55f } }
                ink(Color.White, if (dark) 0.7f else 2.2f, 1f) { points(x, y, 11f, n) { r * 0.55f }; points(x, y, 33.5f, n) { r } }
            }
            Scene.POWDER -> {
                val spots = listOf(0.04f to 0.10f, 0.92f to 0.16f, 0.06f to 0.88f, 0.94f to 0.84f, 0.52f to 0.02f, 0.50f to 0.99f)
                spots.forEachIndexed { i, (px, py) ->
                    val colour = party[i % party.size]
                    for (k in 0..3) ink(colour, 0.26f + 0.06f * k) { val r = 92f - 20f * k; for (j in 0 until 7) { val t = 51.4f * j + k * 20f; oval(w * px + r * 0.52f * cos(rad(t)) + random(-8f, 8f), h * py + r * 0.52f * sin(rad(t)) + random(-8f, 8f), r * random(0.36f, 0.62f)) } }
                    ink(colour, 0.95f) { repeat(26) { val t = random(0f, 360f); val r = random(60f, 150f); oval(w * px + r * cos(rad(t)), h * py + r * sin(rad(t)), random(1.2f, 4.6f)) } }
                }
            }
            Scene.LAMPS -> {
                val n = 6
                for (i in 0 until n) {
                    val x = w * (i + 0.5f) / n; val s = 19f; val y = h * 0.945f + if (i in 2..3) 10f else 0f
                    ink(b, 0.35f) { oval(x, y - s * 1.1f, s * 1.5f) }
                    ink(a, 1.25f) { from(x - s, y); curve(x - s * 0.7f, y + s * 0.95f, x + s * 0.7f, y + s * 0.95f, x + s, y); curve(x + s * 0.4f, y + s * 0.22f, x - s * 0.4f, y + s * 0.22f, x - s, y); close() }
                    ink(b, 1.7f) { drop(x, y - s * 0.62f, s * 0.60f, 0f) }
                }
                for (i in 0..3) ink(if (i % 2 == 0) a else b, 0.8f) { val n2 = 10 + i * 5; val r = (34f + i * 24f) * (h / 620f).coerceIn(0.55f, 1f); for (k in 0 until n2) { val t = 360f / n2 * k; leaf(w * 0.5f + r * cos(rad(t)), r * sin(rad(t)), (9f + i) * (h / 620f).coerceIn(0.55f, 1f), t + 90f) } }
                scatter(110f, 4f, 9f, 1f) { x, y, r, _ -> if (y < h * 0.84f && y > h * 0.16f) sparkle(x, y, r) }
            }
            Scene.SNOW -> {
                val all = places(84f).map { (x, y, i) -> floatArrayOf(x, y, random(7f, 15f), random(0f, 60f), i.toFloat()) }
                for (k in 0..1) ink(if (k == 0) a else b, 1f, 1.8f) { all.filter { it[4].toInt() % 2 == k }.forEach { f -> for (i in 0 until 6) { val t = f[3] + 60f * i; val c = cos(rad(t)); val s = sin(rad(t)); from(f[0], f[1]); to(f[0] + f[2] * c, f[1] + f[2] * s); for (side in listOf(-45f, 45f)) { from(f[0] + f[2] * 0.58f * c, f[1] + f[2] * 0.58f * s); to(f[0] + f[2] * 0.58f * c + f[2] * 0.34f * cos(rad(t + side)), f[1] + f[2] * 0.58f * s + f[2] * 0.34f * sin(rad(t + side))) } } } }
                dust(60); ink(b, 0.6f) { hills(listOf(h * 0.95f, h * 0.915f, h * 0.95f, h * 0.92f)) }; ink(a, 0.5f) { hills(listOf(h * 0.945f, h * 0.975f, h * 0.94f, h * 0.97f)) }
            }
            Scene.FIREWORKS -> {
                listOf(Triple(0.14f, 0.13f, 74f), Triple(0.86f, 0.19f, 60f), Triple(0.55f, 0.07f, 40f), Triple(0.10f, 0.83f, 52f), Triple(0.90f, 0.88f, 70f)).forEachIndexed { i, (x, y, r) ->
                    val colour = party[i % party.size]
                    ink(colour, 1f, 2.2f) { for (k in 0 until 16) { val t = 22.5f * k; val c = cos(rad(t)); val s = sin(rad(t)); from(w * x + r * 0.28f * c, h * y + r * 0.28f * s); to(w * x + r * 0.80f * c, h * y + r * 0.80f * s) } }
                    ink(colour, 1.2f) { for (k in 0 until 16) { val t = 22.5f * k; oval(w * x + r * cos(rad(t)), h * y + r * sin(rad(t)), 2.4f); oval(w * x + r * 0.55f * cos(rad(t + 11f)), h * y + r * 0.55f * sin(rad(t + 11f)), 1.7f) } }
                }
                dust(50)
            }
            Scene.BATS -> {
                ink(a, 0.7f) { oval(w * 0.84f, h * 0.13f, 50f) }; ink(a, 0.3f) { oval(w * 0.84f, h * 0.13f, 76f) }
                val flock = listOf(floatArrayOf(0.76f, 0.115f, 24f, -8f), floatArrayOf(0.18f, 0.15f, 30f, 12f), floatArrayOf(0.40f, 0.085f, 17f, -6f), floatArrayOf(0.08f, 0.27f, 18f, -14f), floatArrayOf(0.90f, 0.29f, 19f, 10f), floatArrayOf(0.13f, 0.80f, 23f, 8f), floatArrayOf(0.88f, 0.77f, 27f, -10f))
                ink(b, 1.7f) { flock.forEach { (x, y, s, t) -> shape(w * x, h * y, s, t,
                    0f, -0.12f, 0.05f, -0.22f, 0.10f, -0.30f, 0.13f, -0.34f, 0.17f, -0.22f, 0.20f, -0.12f, 0.24f, -0.06f, 0.45f, -0.20f, 0.72f, -0.36f, 1.05f, -0.42f, 0.98f, -0.20f, 0.94f, 0f, 0.96f, 0.22f, 0.80f, 0.06f, 0.66f, 0.06f, 0.54f, 0.24f,
                    0.42f, 0.10f, 0.28f, 0.14f, 0.20f, 0.30f, 0.12f, 0.34f, 0.05f, 0.42f, 0f, 0.52f, -0.05f, 0.42f, -0.12f, 0.34f, -0.20f, 0.30f, -0.28f, 0.14f, -0.42f, 0.10f, -0.54f, 0.24f, -0.66f, 0.06f, -0.80f, 0.06f, -0.96f, 0.22f,
                    -0.94f, 0f, -0.98f, -0.20f, -1.05f, -0.42f, -0.72f, -0.36f, -0.45f, -0.20f, -0.24f, -0.06f, -0.20f, -0.12f, -0.17f, -0.22f, -0.13f, -0.34f, -0.10f, -0.30f, -0.05f, -0.22f, 0f, -0.12f) } }
                ink(b, 0.75f) { hills(listOf(h * 0.93f, h * 0.89f, h * 0.94f, h * 0.90f, h * 0.93f)) }
                ink(a, 0.95f) { for ((x, s) in listOf(0.14f to 17f, 0.27f to 11f, 0.85f to 20f)) { val y = h * 0.93f; oval(w * x - s * 0.45f, y, s * 0.6f, s * 0.72f); oval(w * x + s * 0.45f, y, s * 0.6f, s * 0.72f); oval(w * x, y, s * 0.55f, s * 0.78f) } }
                dust(36)
            }
            Scene.GHOSTS -> {
                val all = places(112f).map { (x, y, i) -> floatArrayOf(x, y, random(15f, 26f), random(-12f, 12f), i.toFloat()) }
                for (k in 0..1) ink(if (k == 0) a else b, if (k == 0) 0.7f else 1f) { all.filter { it[4].toInt() % 2 == k }.forEach { shape(it[0], it[1], it[2], it[3],
                    -0.72f, 0.92f, -0.74f, 0.5f, -0.72f, 0.1f, -0.72f, -0.24f, -0.72f, -0.72f, -0.40f, -1f, 0f, -1f, 0.40f, -1f, 0.72f, -0.72f, 0.72f, -0.24f, 0.72f, 0.1f, 0.74f, 0.5f, 0.72f, 0.92f,
                    0.60f, 1.02f, 0.45f, 0.66f, 0.28f, 0.72f, 0.16f, 0.76f, 0.10f, 1f, 0f, 1f, -0.10f, 1f, -0.16f, 0.76f, -0.28f, 0.72f, -0.45f, 0.66f, -0.60f, 1.02f, -0.72f, 0.92f) } }
                ink(if (dark) Color.Black else Color.White, 2.2f) { all.forEach { oval(it[0] - it[2] * 0.24f, it[1] - it[2] * 0.30f, it[2] * 0.10f, it[2] * 0.14f); oval(it[0] + it[2] * 0.24f, it[1] - it[2] * 0.30f, it[2] * 0.10f, it[2] * 0.14f) } }
            }
            Scene.LANTERNS -> {
                val hung = listOf(Triple(0.08f, 0.17f, 15f), Triple(0.24f, 0.09f, 11f), Triple(0.78f, 0.10f, 12f), Triple(0.93f, 0.20f, 17f))
                ink(b, 0.9f, 1.6f) { hung.forEach { (x, y, s) -> from(w * x, -5f); to(w * x, h * y - s * 1.5f) } }
                ink(b, 1.15f) { hung.forEach { (x, y, s) -> val cx = w * x; val cy = h * y; from(cx - s * 0.7f, cy - s); curve(cx - s * 0.5f, cy - s * 1.5f, cx - s * 0.1f, cy - s * 1.5f, cx, cy - s * 1.8f); curve(cx + s * 0.1f, cy - s * 1.5f, cx + s * 0.5f, cy - s * 1.5f, cx + s * 0.7f, cy - s); close(); from(cx - s * 0.62f, cy + s); to(cx + s * 0.62f, cy + s); to(cx + s * 0.36f, cy + s * 1.4f); to(cx - s * 0.36f, cy + s * 1.4f); close() } }
                ink(a, 1f) { hung.forEach { (x, y, s) -> val cx = w * x; val cy = h * y; from(cx - s * 0.66f, cy - s * 0.92f); to(cx + s * 0.66f, cy - s * 0.92f); to(cx + s * 0.92f, cy); to(cx + s * 0.60f, cy + s * 0.92f); to(cx - s * 0.60f, cy + s * 0.92f); to(cx - s * 0.92f, cy); close() } }
                ink(b, 1.3f) { hung.forEach { (x, y, s) -> leaf(w * x, h * y, s * 0.62f, 0f) } }
                ink(a, 0.7f) { from(-10f, h + 10f); to(-10f, h * 0.93f); to(w * 0.10f, h * 0.93f)
                    for ((x, r) in listOf(0.21f to 24f, 0.5f to 40f, 0.79f to 24f)) { val cx = w * x; val y = h * 0.935f; to(cx - r, y); curve(cx - r * 1.12f, y - r * 0.9f, cx - r * 0.2f, y - r * 0.95f, cx, y - r * 1.6f); curve(cx + r * 0.2f, y - r * 0.95f, cx + r * 1.12f, y - r * 0.9f, cx + r, y) }
                    to(w + 10f, h * 0.93f); to(w + 10f, h + 10f); close()
                    for (x in listOf(0.055f, 0.345f, 0.655f, 0.945f)) { val cx = w * x; from(cx - 4f, h); to(cx - 4f, h * 0.875f); to(cx, h * 0.855f); to(cx + 4f, h * 0.875f); to(cx + 4f, h); close() } }
                crescent(w * 0.52f, h * 0.10f, 24f, b); dust(44)
            }
            Scene.MOON -> { crescent(w * 0.82f, h * 0.14f, 52f, b); ink(b, 0.28f) { oval(w * 0.82f, h * 0.14f, 86f) }; scatter(92f, 4f, 10f) { x, y, r, _ -> if (x < w * 0.62f || y > h * 0.27f) sparkle(x, y, r) }; dust(56); cloud(w * 0.12f, h * 0.90f, 60f, a, 0.6f); cloud(w * 0.80f, h * 0.95f, 80f, a, 0.6f) }
            Scene.EGGS -> {
                val all = places(100f).map { (x, y, i) -> floatArrayOf(x, y, random(12f, 20f), random(-24f, 24f), i.toFloat()) }
                for (k in 0..1) ink(if (k == 0) a else b, 0.75f) { all.filter { it[4].toInt() % 2 == k }.forEach { shape(it[0], it[1], it[2], it[3], 0f, -1f, 0.46f, -1f, 0.76f, -0.28f, 0.76f, 0.22f, 0.76f, 0.70f, 0.42f, 1f, 0f, 1f, -0.42f, 1f, -0.76f, 0.70f, -0.76f, 0.22f, -0.76f, -0.28f, -0.46f, -1f, 0f, -1f) } }
                ink(Color.White, if (dark) 0.9f else 2f, 2.2f) { all.forEach { (x, y, r, t) -> for (d in listOf(-0.10f, 0.34f)) { val c = cos(rad(t)); val s = sin(rad(t)); val pts = listOf(-0.62f to d, -0.31f to d - 0.14f, 0f to d, 0.31f to d - 0.14f, 0.62f to d); pts.forEachIndexed { i, (px, py) -> val qx = x + r * (px * c - py * s); val qy = y + r * (px * s + py * c); if (i == 0) from(qx, qy) else to(qx, qy) } } } }
            }
            Scene.ORBITS -> {
                val x0 = w * 0.90f; val y0 = h * 0.12f
                ink(b, 0.9f) { oval(x0, y0, 34f) }
                for (i in 1..5) { val r = 34f + 46f * i; ink(if (i % 2 == 0) a else b, 0.85f - 0.08f * i, 1.8f) { oval(x0, y0, r, r) }; val t = 100f + 17f * i; ink(if (i % 2 == 0) b else a, 1.4f) { oval(x0 + r * cos(rad(t)), y0 + r * sin(rad(t)), 4f + i % 3 * 3f) } }
                dust(56); scatter(130f, 4f, 9f) { x, y, r, _ -> sparkle(x, y, r) }
            }
            Scene.GRID -> {
                val y0 = h * 0.80f
                ink(a, 0.8f, 1.6f) { for (i in -9..9) { from(w / 2 + i * 13f, y0); to(w / 2 + i * 74f, h + 10f) } }
                ink(b, 0.95f, 1.6f) { for (i in 0..7) { val y = y0 + (h - y0) * (i / 7f) * (i / 7f); from(-10f, y); to(w + 10f, y) } }
                ink(b, 0.9f, 3f) { points(w * 0.10f, h * 0.15f, -90f, 3) { 26f }; oval(w * 0.90f, h * 0.24f, 20f) }
                ink(a, 0.9f, 3f) { oval(w * 0.86f, h * 0.09f, 13f); points(w * 0.13f, h * 0.70f, 20f, 4) { 17f }; stick(w * 0.30f, h * 0.085f, 34f, -30f); stick(w * 0.90f, h * 0.72f, 34f, 40f) }
            }
        }
        return layers
    }

    private fun dust(n: Int) = ink(if (dark) Color.White else b, if (dark) 1.3f else 1f) {
        repeat(n) { val x = random(0f, w); val y = random(0f, h); if (!middle(x, y, 0.228f)) oval(x, y, random(0.7f, 1.8f)) }
    }
    private fun cloud(x: Float, y: Float, s: Float, colour: Color, strength: Float) = ink(colour, strength) {
        shape(x, y, s, 0f, -0.92f, 0.42f, -1.32f, 0.42f, -1.36f, -0.16f, -0.92f, -0.16f, -0.94f, -0.56f, -0.50f, -0.68f, -0.34f, -0.46f, -0.20f, -0.92f, 0.46f, -0.90f, 0.52f, -0.34f, 0.80f, -0.50f, 1.08f, -0.26f, 0.98f, 0f, 1.32f, 0.02f, 1.28f, 0.42f, 0.94f, 0.42f, 0.40f, 0.42f, -0.40f, 0.42f, -0.92f, 0.42f)
    }
    private fun crescent(x: Float, y: Float, s: Float, colour: Color) = ink(colour, 1.2f) {
        shape(x, y, s, 0f, 0.36f, -0.93f, -0.24f, -1.10f, -1f, -0.66f, -1f, 0.04f, -1f, 0.72f, -0.36f, 1.06f, 0.10f, 1f, 0.52f, 0.95f, 0.86f, 0.66f, 0.98f, 0.30f, 0.62f, 0.50f, 0f, 0.42f, -0.18f, -0.02f, -0.34f, -0.42f, -0.06f, -0.80f, 0.36f, -0.93f)
    }
    /** The pad of a paw. */
    private fun Path.heartless(x: Float, y: Float, r: Float, turn: Float) = shape(x, y, r, turn,
        0f, -0.80f, 0.55f, -0.80f, 0.98f, 0.05f, 0.98f, 0.42f, 0.98f, 0.92f, 0.42f, 0.78f, 0f, 0.78f, -0.42f, 0.78f, -0.98f, 0.92f, -0.98f, 0.42f, -0.98f, 0.05f, -0.55f, -0.80f, 0f, -0.80f)
    /** A pattern of cells that is there in two corners and thins out towards the middle. */
    private fun net(hexes: Boolean = false, cell: Path.(Float, Float, Float) -> Float) {
        val step = 38f
        val near = ArrayList<FloatArray>()
        for (r in -2..(h / step).toInt() + 3) for (c in -2..(w / step).toInt() + 3) {
            val x: Float; val y: Float
            if (hexes) { x = c * step + if (r % 2 == 0) 0f else step / 2; y = r * step * 0.866f }
            else { val t = rad(-14f); x = c * step * cos(t) - r * step * sin(t) - 60f; y = c * step * sin(t) + r * step * cos(t) + 40f }
            val far = minOf(sqrt((x - w) * (x - w) + y * y), sqrt(x * x + (y - h) * (y - h))) / 250f
            if (far < 1f) near += floatArrayOf(x, y, far)
        }
        for (k in 0..4) ink(if (k % 2 == 0) a else b, 0.95f - 0.17f * k) { near.filter { (it[2] * 5).toInt() == k }.forEach { cell(it[0], it[1], it[2]) } }
    }
}
