package app.cookies.browser.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * The game for when there's no internet: a cookie rolls along a counter and jumps over what stands on it, while birds
 * fly at it and dinosaurs run at it.
 * This is only its rules, without a picture (that's [Stage]): lengths are in cookies (it's one across), times in
 * seconds, and the counter's top is at height 0.
 */
class CookieRoll(seed: Long = System.nanoTime()) {
    enum class State { READY, ROLLING, OVER }

    /**
     * What stands on the counter, hangs over it, runs along it or flies. [low] is how far above the counter it begins, [own] how
     * much faster than the counter it comes, as a part of the cookie's speed, and [from] how far you have to roll to meet it.
     */
    enum class Thing(val wide: Float, val high: Float, val low: Float = 0f, val own: Float = 0f, val from: Float = 0f, val alive: Boolean = false) {
        MUG(0.95f, 0.85f),
        MILK(0.70f, 1.20f),
        BIRD(1.00f, 0.67f, low = 0.25f, own = 0.20f, from = 25f, alive = true),
        PIN(2.10f, 0.62f, from = 40f),
        RAPTOR(1.11f, 0.89f, own = 0.25f, from = 60f, alive = true),
        BUTTER(1.35f, 0.66f, from = 80f),
        BOTTLE(0.66f, 1.60f, from = 105f),
        PTERO(1.56f, 0.89f, low = 0.25f, own = 0.12f, from = 125f, alive = true),
        STEGO(1.89f, 1.00f, own = 0.06f, from = 155f, alive = true),
        MUGS(1.95f, 0.85f, from = 175f),
        /** From above: don't jump now. */
        WHISK(0.80f, 4f, low = 1.42f, from = 195f),
        REX(1.33f, 1.61f, own = 0.10f, from = 215f, alive = true),
        /** Two of them, one behind the other. */
        RAPTORS(2.31f, 0.89f, own = 0.25f, from = 280f, alive = true),
    }

    /** [low] as in [Thing], but birds choose how high they fly. One that [dives] comes in high, and then comes down. */
    class Obstacle(val thing: Thing, var x: Float, var low: Float = thing.low, val dives: Boolean = false) {
        val end get() = x + thing.wide
        /** There's room to roll under it: don't jump. */
        val overhead get() = !dives && low >= OVERHEAD
    }
    /** A chocolate chip, or ([glaze]) sugar icing that keeps the cookie whole once. */
    class Chip(var x: Float, val y: Float, val glaze: Boolean = false)
    /** What happened, for the picture, the crumbs and the little taps of the phone. */
    enum class Event { JUMP, LAND, CHIP, GLAZE, CRACK, OVER, HUNDRED }

    var state = State.READY; private set
    /** How far the cookie's underside is above the counter. */
    var height = 0f; private set
    var rise = 0f; private set
    var speed = SLOW; private set
    /** How far it has rolled, in cookies. */
    var way = 0f; private set
    var chips = 0; private set
    var glazed = false; private set
    /** Seconds left in which nothing can hurt it, after the icing cracked. */
    var safe = 0f; private set
    val obstacles = ArrayList<Obstacle>()
    val treats = ArrayList<Chip>()
    val events = ArrayList<Event>()

    val points: Int get() = (way * 1.0f).toInt() + chips * 5
    val onCounter get() = height <= 0f && rise <= 0f
    /** How far it has turned, in degrees: it rolls, it doesn't slide. */
    val turned: Float get() = (way / (PI.toFloat() * 1f) * 360f) % 360f

    private val random = Random(seed)
    private var held = false
    private var asked = 0f
    private var left = 0f
    private var nextAt = 0f
    private val met = HashSet<Thing>()
    private var before: Thing? = null
    private var glazeAt = 260f + random.nextFloat() * 120f
    private var hundreds = 0
    /** How far ahead can be seen: it never rolls faster than eyes and a thumb can follow. */
    var ahead = 10f
        set(value) { field = value.coerceIn(6f, 40f) }
    private val fast get() = min(FAST, ahead / 0.78f)

    fun start() {
        state = State.ROLLING
        height = 0f; rise = 0f; speed = SLOW; way = 0f; chips = 0; glazed = false; safe = 0f
        obstacles.clear(); treats.clear(); events.clear()
        met.clear(); before = null
        held = false; asked = 0f; left = 0f; hundreds = 0
        nextAt = ahead + 3f
        glazeAt = 260f + random.nextFloat() * 120f
    }

    /** A finger comes down: it jumps, or does as soon as it lands when that's in a moment. */
    fun press() {
        if (state != State.ROLLING) return
        held = true
        asked = PATIENCE
    }

    /** The finger is up again: a short touch is a small jump. */
    fun release() { held = false }

    /** Goes on by [seconds], in steps so small that nothing is ever jumped through. */
    fun step(seconds: Float) {
        if (state != State.ROLLING) return
        left += seconds.coerceIn(0f, 0.1f)
        while (left >= TICK && state == State.ROLLING) { left -= TICK; tick(TICK) }
    }

    private fun tick(t: Float) {
        speed = min(fast, SLOW + way * 0.014f)
        val by = speed * t
        way += by
        if (safe > 0f) safe -= t
        if (asked > 0f) {
            asked -= t
            if (onCounter) { rise = JUMP; asked = 0f; events.add(Event.JUMP) }
        }
        if (!onCounter) {
            // Rising with the finger up, it's pulled down harder: that's what makes a small jump.
            rise -= (if (rise > 0f && !held) GRAVITY * 2.1f else GRAVITY) * t
            height += rise * t
            if (height <= 0f) { height = 0f; rise = 0f; events.add(Event.LAND) }
        }
        for (o in obstacles) {
            o.x -= by * (1f + o.thing.own)
            // Down again in time to jump over it, however fast it all goes.
            if (o.dives) o.low = HIGH + (o.thing.low - HIGH) * ((DIVE_FROM - o.x / (speed * (1f + o.thing.own))) / (DIVE_FROM - DIVE_TO)).coerceIn(0f, 1f)
        }
        for (c in treats) c.x -= by
        obstacles.removeAll { it.end < -3f }
        treats.removeAll { it.x < -3f }
        nextAt -= by
        if (nextAt <= 0f) putNext()
        collect()
        if (safe <= 0f) obstacles.firstOrNull(::hits)?.let { o ->
            if (glazed) { glazed = false; safe = 1.1f; events.add(Event.CRACK) }
            else { state = State.OVER; events.add(Event.OVER) }
        }
        if (points / 100 > hundreds) { hundreds = points / 100; events.add(Event.HUNDRED) }
    }

    /** Everything has its first time, in order; after that it's any of them, something alive half of the time, and never the same twice running. */
    private fun choose(): Thing {
        val known = Thing.entries.filter { way >= it.from }
        known.firstOrNull { it.from > 0f && met.add(it) }?.let { return it }
        val alive = random.nextFloat() < 0.5f
        val some = known.filter { it.alive == alive }.ifEmpty { known }
        return some[random.nextInt(some.size)].let { if (it == before && some.size > 1) (some - it)[random.nextInt(some.size - 1)] else it }
    }

    private fun putNext() {
        val x = ahead + 2f
        val thing = choose()
        before = thing
        // What comes faster starts further away, so it's here in its turn and never runs into the thing before it on the way.
        fun put(t: Thing, at: Float, low: Float = t.low, dives: Boolean = false) = Obstacle(t, at * (1f + t.own), low, dives).also { obstacles.add(it) }
        val flies = thing == Thing.BIRD || thing == Thing.PTERO
        val kind = random.nextFloat()
        val dives = flies && way > 250f && kind < 0.3f
        val o = put(thing, x, if (flies && (dives || kind > 0.6f)) HIGH else thing.low, dives)
        // A bird right above it: only a short touch gets you through between the two.
        val between = way > 330f && (thing == Thing.MUG || thing == Thing.BUTTER) && random.nextFloat() < 0.4f
        if (between) put(Thing.BIRD, x + (thing.wide - Thing.BIRD.wide) / 2f, ABOVE)
        // How long a full jump lasts, and so the least room there has to be between two things. The further it goes, the less time there is.
        val room = speed * (AIR + 0.27f - min(0.17f, way / 2_500f))
        val gap = room * (1f + random.nextFloat() * (0.75f - min(0.50f, way / 900f)))
        nextAt = thing.wide + gap
        when {
            way > glazeAt && !glazed -> { treats.add(Chip(x + thing.wide + gap * 0.5f, 0.75f, glaze = true)); glazeAt = way + 320f + random.nextFloat() * 220f }
            o.low >= OVERHEAD && !dives -> repeat(3) { treats.add(Chip(x - 0.4f + it * 0.8f, 0.5f)) }
            !between && !dives && random.nextFloat() < 0.6f -> {
                // Over it, where a good jump goes.
                val top = thing.low + thing.high + 0.95f
                for (i in -1..1) treats.add(Chip(x + thing.wide / 2f + i * 0.95f, top - abs(i) * 0.32f))
            }
        }
    }

    private fun collect() {
        val y = height + 0.5f
        val got = treats.filter { c -> val dx = c.x - 0f; val dy = c.y - y; dx * dx + dy * dy < 0.62f * 0.62f }
        for (c in got) {
            treats.remove(c)
            if (c.glaze) { glazed = true; events.add(Event.GLAZE) } else { chips++; events.add(Event.CHIP) }
        }
    }

    /** Whether the cookie (its middle is at x = 0) runs into [o]; a touch at the edge is let go. */
    private fun hits(o: Obstacle): Boolean {
        val r = 0.5f * KIND
        val cy = height + 0.5f
        val inset = 0.07f
        val nx = 0f.coerceIn(o.x + inset, o.end - inset)
        val ny = cy.coerceIn(o.low + (if (o.low > 0f) inset else 0f), o.low + o.thing.high - inset)
        return nx * nx + (cy - ny) * (cy - ny) < r * r
    }

    companion object {
        const val SLOW = 7f
        const val FAST = 15f
        const val GRAVITY = 46f
        /** As high as it takes to clear the tallest thing with a bit to spare. */
        const val TOP = 2.3f
        val JUMP = sqrt(2f * GRAVITY * TOP)
        /** From the counter and back. */
        val AIR = 2f * JUMP / GRAVITY
        /** How much of the cookie counts when it touches something. */
        private const val KIND = 0.84f
        private const val PATIENCE = 0.13f
        private const val TICK = 1f / 240f

        /** What's at least this far up is rolled under. */
        const val OVERHEAD = 1.3f
        /** How high birds fly when they don't fly low, and how high the one above a mug does. */
        private const val HIGH = 1.7f
        private const val ABOVE = 2.75f
        /** How long before it's here a bird that dives begins to come down, and has come down, in seconds. */
        private const val DIVE_FROM = 1.0f
        private const val DIVE_TO = 0.66f

        /** Whether a short jump is asked for now: a bird flies right above the thing to jump over. */
        fun wouldTap(g: CookieRoll): Boolean {
            val o = next(g) ?: return false
            return g.obstacles.any { it !== o && it.overhead && abs(it.x + it.thing.wide / 2f - o.x - o.thing.wide / 2f) < 2.5f }
        }

        private fun next(g: CookieRoll) = g.obstacles.filter { it.end > -0.4f && !it.overhead }.minByOrNull { it.x / (1f + it.thing.own) }

        /** When to press, for someone who sees everything in time (the tests play with it: every stretch can be got over). [off]: how many seconds late. */
        fun wouldJump(g: CookieRoll, off: Float = 0f): Boolean {
            if (!g.onCounter) return true
            val o = next(g) ?: return false
            // So that its highest point is over the middle of the thing.
            return o.x + o.thing.wide / 2f <= g.speed * (1f + o.thing.own) * ((if (wouldTap(g)) TAP_AIR else AIR) / 2f - off)
        }

        /** From the counter and back with the shortest touch that makes sense, a twentieth of a second. */
        private const val TAP_AIR = 0.42f
    }
}
