package app.cookies.browser.game

import app.cookies.browser.game.CookieRoll.State
import app.cookies.browser.game.CookieRoll.Thing
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/** What the stage is drawn with: ink and paper, in whole points of the screen. At night the two change places. */
interface Pen {
    fun box(x: Int, y: Int, wide: Int, high: Int, ink: Boolean = true)
    /** [k]: how many points of the screen each of its squares is wide. */
    fun picture(bits: Bits, x: Int, y: Int, k: Int)
    /** Draws only from [from] to [to], by day or by night. */
    fun within(from: Int, to: Int, night: Boolean, draw: () -> Unit)
}

/** Your cookie, once for each step of a turn, and in pieces. */
class RollingCookie(private val turns: List<Bits>) {
    private val pieces = HashMap<Int, Pair<Bits, Bits>>()
    private fun step(degrees: Float) = Math.floorMod((degrees / 360f * turns.size).roundToInt(), turns.size)
    fun at(degrees: Float): Bits = turns[step(degrees)]
    /** How many empty rows it has below it in this place: a heart and a moon stand on the ground too. */
    private val gaps = turns.map { b -> (0 until b.high).indexOfFirst { y -> (0 until b.wide).any { b[it, b.high - 1 - y] != Bits.NONE } }.coerceIn(0, 4) }
    fun gapAt(degrees: Float): Int = gaps[step(degrees)]
    fun brokenAt(degrees: Float): Pair<Bits, Bits> = step(degrees).let { s -> pieces.getOrPut(s) { PixelArt.broken(turns[s]) } }
}

/** A line of words in square letters, and where it stands. */
class Line(val words: String, val x: Int, val y: Int, val k: Int) {
    val wide get() = PixelArt.wide(words) * k
    val high get() = PixelArt.LETTER * k
}

class Crumb(var x: Float, var y: Float, var vx: Float, var vy: Float, val size: Int, var left: Float)

/**
 * The picture of the game on a screen of this size: one line to roll on, what's in the way, a few clouds, and the night
 * that comes and goes as you get further. All of it black and white. The rules are in [CookieRoll].
 *
 * [dot]: how many points of the screen one square is wide. [left], [top], [right]: what the phone keeps for itself.
 */
class Stage(val wide: Int, val high: Int, val dot: Int, val tall: Boolean, private val dark: Boolean, private val left: Int = 0, private val top: Int = 0, private val right: Int = 0) {
    private val unit = dot * PixelArt.ONE
    private val cookieX = unit * if (tall) 3 / 2f else 2.6f
    private val ground = (high * if (tall) 0.62f else 0.80f).toInt()
    val ahead = (wide - cookieX) / unit

    /** Where the button to leave is. */
    val close = Line("", left + 9 * dot, top + 9 * dot, dot)
    private val pillY = top + dot * if (tall) 38 else 7
    /** The words on the button to the page that has come. */
    val open = Line(OPEN, (wide - PixelArt.wide(OPEN) * dot) / 2, pillY + 4 * dot, dot)
    private val wordsY = max((high * if (tall) 0.17f else 0.13f).toInt(), pillY + if (tall) 24 * dot else 0)

    /** A heading and what's below it, in the middle. */
    fun words(title: String, vararg below: String): List<Line> {
        val room = wide - left - right - 12 * dot
        val lines = ArrayList<Line>()
        var y = wordsY
        fun put(s: String, k: Int) { lines.add(Line(s, (wide - PixelArt.wide(s) * k) / 2, y, k)); y += (PixelArt.LETTER * k) + 5 * dot }
        put(title, if (PixelArt.wide(title) * 2 * dot <= room) 2 * dot else dot)
        y += 5 * dot
        for (s in below) if (PixelArt.wide(s) * dot <= room) put(s, dot) else s.split(", ").forEach { put(it, dot) }
        return lines
    }

    private fun stretch(way: Float) = floor(max(0f, way) / DAY).toInt()
    private fun isNight(stretch: Int) = (stretch % 2 == 1) != dark
    /** Whether it's night where the phone's own clock is. */
    fun nightAtClock(way: Float) = isNight(stretch(way + (wide * 0.2f - cookieX) / unit))

    /** [fallen]: how far the pieces of a broken cookie have come down. [jolt]: by how many squares everything is shaken. */
    fun draw(pen: Pen, game: CookieRoll, cookie: RollingCookie, crumbs: List<Crumb>, words: List<Line>, best: Int, back: Boolean, jolt: Int = 0, fallen: Float = 0f) {
        val from = stretch(game.way - cookieX / unit)
        val to = stretch(game.way + ahead)
        fun part(a: Int, b: Int, n: Int) = pen.within(a, b, isNight(n)) {
            pen.box(0, 0, wide, high, ink = false)
            sky(pen, game.way, n, words)
            floor(pen, game.way)
            things(pen, game, jolt * dot)
            roller(pen, game, cookie, jolt * dot, fallen)
            for (p in crumbs) { val s = p.size * dot; pen.box((cookieX + p.x * unit).roundToInt(), (ground - p.y * unit).roundToInt() - s, s, s) }
            for (l in words) write(pen, l)
            val points = "${game.points}"
            write(pen, Line(points, wide - right - 8 * dot - PixelArt.wide(points) * 2 * dot, top + 8 * dot, 2 * dot))
            if (best > 0) "Best ${max(best, game.points)}".let { write(pen, Line(it, wide - right - 8 * dot - PixelArt.wide(it) * dot, top + 26 * dot, dot)) }
            pen.picture(CROSS, close.x, close.y, dot)
            if (back) {
                val w = open.wide + 12 * dot
                pen.box(open.x - 6 * dot, pillY + dot, w, 13 * dot)
                pen.box(open.x - 5 * dot, pillY, w - 2 * dot, 15 * dot)
                write(pen, open, ink = false)
            }
        }
        // The night comes towards you like everything else.
        if (from == to) part(0, wide, from) else ((cookieX + (to * DAY - game.way) * unit).roundToInt()).let { part(0, it, from); part(it, wide, to) }
    }

    private fun write(pen: Pen, l: Line, ink: Boolean = true) {
        // On paper of its own: clouds and strings pass behind it.
        if (ink) pen.box(l.x - 2 * dot, l.y - 2 * dot, l.wide + 4 * dot, l.high + 4 * dot, ink = false)
        for ((at, letter) in PixelArt.set(l.words)) {
            if (ink) pen.picture(letter, l.x + at * l.k, l.y, l.k)
            else for (y in 0 until letter.high) for (x in 0 until letter.wide) if (letter[x, y] == Bits.INK) pen.box(l.x + (at + x) * l.k, l.y + y * l.k, l.k, l.k, ink = false)
        }
    }

    private fun sky(pen: Pen, way: Float, stretch: Int, words: List<Line>) {
        val far = way * unit
        // Nothing hangs half behind the words.
        fun hang(b: Bits, x: Int, y: Int) {
            if (words.none { x < it.x + it.wide + 4 * dot && x + b.wide * dot > it.x - 4 * dot && y < it.y + it.high + 4 * dot && y + b.high * dot > it.y - 4 * dot }) pen.picture(b, x, y, dot)
        }
        if (isNight(stretch)) {
            hang(PixelArt.moon, (wide * 0.70f - (way - stretch * DAY).coerceAtLeast(0f) * unit * 0.02f).roundToInt(), max(ground - (if (tall) 128 else 80) * dot, if (tall) wordsY + 54 * dot else top + 6 * dot))
            for (s in STARS) {
                val x = ((s.x * wide - far * 0.01f) % wide + wide) % wide
                val y = ground - ((0.24f + s.y * 0.40f) * ground).toInt()
                pen.box(x.toInt(), y, dot, dot)
                if (s.large) { pen.box(x.toInt() - dot, y, 3 * dot, dot); pen.box(x.toInt(), y - dot, dot, 3 * dot) }
            }
        }
        val cloud = PixelArt.cloud
        val every = wide * 1.35f + cloud.wide * dot
        for (c in CLOUDS) {
            val x = ((c.x * every - far * 0.10f) % every + every) % every - cloud.wide * dot
            if (x < wide) hang(cloud, x.roundToInt(), ground - (c.y * if (tall) 1f else 0.5f).toInt() * dot)
        }
    }

    private fun floor(pen: Pen, way: Float) {
        pen.box(0, ground, wide, dot)
        val all = GRIT_LONG * dot
        val past = (way * unit) % all
        for (g in GRIT) {
            var x = (g.x * dot - past).roundToInt()
            while (x < wide) { if (x + g.wide * dot > 0) pen.box(x, ground + g.y * dot, g.wide * dot, dot); x += all }
        }
    }

    private fun things(pen: Pen, game: CookieRoll, jolt: Int) {
        for (o in game.obstacles) {
            val x = (cookieX + o.x * unit).roundToInt() + jolt
            if (x > wide || x + (o.thing.wide + 1f) * unit < 0) continue
            fun stands(b: Bits, at: Int = 0) = pen.picture(b, x + at, ground - b.high * dot, dot)
            when (o.thing) {
                Thing.MUG -> stands(PixelArt.mug)
                Thing.MUGS -> { stands(PixelArt.mug); stands(PixelArt.mug, unit) }
                Thing.MILK -> stands(PixelArt.milk)
                Thing.PIN -> stands(PixelArt.pin)
                Thing.BUTTER -> stands(PixelArt.butter)
                Thing.BOTTLE -> stands(PixelArt.bottle)
                Thing.RAPTOR -> stands(PixelArt.raptor.moving(o, 2.2f))
                Thing.RAPTORS -> { stands(PixelArt.raptor.moving(o, 2.2f)); stands(PixelArt.raptor.moving(o, 2.2f, 0.25f), (1.2f * unit).roundToInt()) }
                Thing.STEGO -> stands(PixelArt.stego.moving(o, 1.1f))
                Thing.REX -> stands(PixelArt.rex.moving(o, 1.1f))
                Thing.BIRD, Thing.PTERO -> (if (o.thing == Thing.BIRD) PixelArt.bird.moving(o, 0.9f) else PixelArt.ptero.moving(o, 0.6f)).let {
                    pen.picture(it, x, ground - (o.low * unit).roundToInt() - it.high * dot, dot)
                }
                Thing.WHISK -> {
                    val w = PixelArt.whisk
                    val y = ground - (Thing.WHISK.low * unit).roundToInt() - w.high * dot
                    pen.box(x + 6 * dot, 0, 2 * dot, max(0, y))
                    pen.picture(w, x, y, dot)
                }
            }
        }
        for (t in game.treats) {
            val b = if (t.glaze) PixelArt.icing else PixelArt.chip
            val x = (cookieX + t.x * unit).roundToInt() - b.wide * dot / 2
            if (x < wide && x + b.wide * dot > 0) pen.picture(b, x, (ground - t.y * unit).roundToInt() - b.high * dot / 2, dot)
        }
    }

    /** Its feet or wings go as it comes: [often] times for each cookie's width; [behind] another one by so much of that. */
    private fun List<Bits>.moving(o: CookieRoll.Obstacle, often: Float, behind: Float = 0f) = this[floor((o.x + behind) * often).toInt() and 1]

    private fun roller(pen: Pen, game: CookieRoll, cookie: RollingCookie, jolt: Int, fallen: Float) {
        val half = PixelArt.COOKIE * dot / 2
        val x = cookieX.roundToInt() - half + jolt
        val y = ground - ((game.height - fallen).coerceAtLeast(0f) * unit).roundToInt() - 2 * half + cookie.gapAt(game.turned) * dot
        if (game.state == State.OVER) {
            val (a, b) = cookie.brokenAt(game.turned)
            pen.picture(a, x - 3 * dot, y, dot)
            pen.picture(b, x + 3 * dot, y, dot)
            return
        }
        // Hit, it blinks while it can't be hurt.
        if (game.safe > 0f && (game.safe * 12f).toInt() % 2 == 0) return
        pen.picture(cookie.at(game.turned), x, y, dot)
        if (game.glazed) PixelArt.ring.let { pen.picture(it, x + half - it.wide * dot / 2, y + half - it.high * dot / 2, dot) }
    }

    private class Spot(val x: Float, val y: Float, val large: Boolean = false)
    private class Grain(val x: Int, val y: Int, val wide: Int)

    companion object {
        const val OPEN = "Back online. Open page"
        /** How far it is from morning to night, in cookies. */
        const val DAY = 240f
        private val CROSS = Bits(11, 11).also { b -> for (i in 0 until 11) { b[i, i] = Bits.INK; b[10 - i, i] = Bits.INK; if (i < 10) { b[i + 1, i] = Bits.INK; b[9 - i, i] = Bits.INK } } }
        private val CLOUDS = listOf(Spot(0.16f, 62f), Spot(0.47f, 104f), Spot(0.78f, 84f))
        private val STARS = Random(11).let { r -> List(18) { i -> Spot(r.nextFloat(), r.nextFloat(), i % 6 == 0) } }
        private const val GRIT_LONG = 420
        /** Grains below the line, and small bumps on it. */
        private val GRIT = Random(5).let { r ->
            val all = ArrayList<Grain>()
            var x = 0
            while (x < GRIT_LONG - 16) {
                all.add(Grain(x, intArrayOf(3, 5, 5, 8, 11)[r.nextInt(5)], 1 + r.nextInt(4)))
                if (r.nextInt(7) == 0) all.add(Grain(x + 5, -1, 2 + r.nextInt(3)))
                x += 4 + r.nextInt(12)
            }
            all.toList()
        }
    }
}
