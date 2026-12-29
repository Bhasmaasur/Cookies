package app.cookies.browser.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * The game for when there's no internet: a cookie rolls along a counter and jumps over what stands on it.
 * This is only its rules, without a picture (that's [Stage]): lengths are in cookies (it's one across), times in
 * seconds, and the counter's top is at height 0.
 */
class CookieRoll(seed: Long = System.nanoTime()) {
    enum class State { READY, ROLLING, OVER }

    /** What stands on the counter, or hangs over it. [low] is how far above the counter it begins. */
    enum class Thing(val wide: Float, val high: Float, val low: Float = 0f) {
        MUG(0.95f, 0.85f),
        MILK(0.70f, 1.20f),
        PIN(2.10f, 0.62f),
        BUTTER(1.35f, 0.66f),
        BOTTLE(0.66f, 1.60f),
        MUGS(1.95f, 0.85f),
        /** From above: don't jump now. */
        WHISK(0.80f, 4f, low = 1.42f),
    }

    class Obstacle(val thing: Thing, var x: Float) { val end get() = x + thing.wide }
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
    private var glazeAt = 260f + random.nextFloat() * 120f
    private var hundreds = 0
    /** How far ahead can be seen: it never rolls faster than eyes and a thumb can follow. */
    var ahead = 10f
        set(value) { field = value.coerceIn(6f, 40f) }
    private val fast get() = min(FAST, ahead / 0.82f)

    fun start() {
        state = State.ROLLING
        height = 0f; rise = 0f; speed = SLOW; way = 0f; chips = 0; glazed = false; safe = 0f
        obstacles.clear(); treats.clear(); events.clear()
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
        speed = min(fast, SLOW + way * 0.011f)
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
        for (o in obstacles) o.x -= by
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

    /** How long a full jump lasts, and so the least room there has to be between two things. */
    private fun putNext() {
        val x = ahead + 2f
        val known = when { way < 45f -> 2; way < 110f -> 4; way < 200f -> 5; else -> Thing.entries.size }
        val thing = Thing.entries[random.nextInt(known)]
        obstacles.add(Obstacle(thing, x))
        // The further it goes, the less time there is between two jumps.
        val room = speed * (AIR + 0.34f - min(0.16f, way / 9_000f))
        val gap = room * (1f + random.nextFloat() * 0.95f)
        nextAt = thing.wide + gap
        when {
            way > glazeAt && !glazed -> { treats.add(Chip(x + thing.wide + gap * 0.5f, 0.75f, glaze = true)); glazeAt = way + 320f + random.nextFloat() * 220f }
            thing == Thing.WHISK -> repeat(3) { treats.add(Chip(x - 0.4f + it * 0.8f, 0.5f)) }
            random.nextFloat() < 0.6f -> {
                // Over it, where a good jump goes.
                val top = thing.high + 0.95f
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
        val ny = cy.coerceIn(o.thing.low + (if (o.thing.low > 0f) inset else 0f), o.thing.low + o.thing.high - inset)
        return nx * nx + (cy - ny) * (cy - ny) < r * r
    }

    companion object {
        const val SLOW = 6.2f
        const val FAST = 15f
        const val GRAVITY = 40f
        /** As high as it takes to clear the tallest thing with a bit to spare. */
        const val TOP = 2.35f
        val JUMP = sqrt(2f * GRAVITY * TOP)
        /** From the counter and back. */
        val AIR = 2f * JUMP / GRAVITY
        /** How much of the cookie counts when it touches something. */
        private const val KIND = 0.84f
        private const val PATIENCE = 0.13f
        private const val TICK = 1f / 240f

        /** When to press, for someone who sees everything in time (the tests play with it: every stretch can be got over). */
        fun wouldJump(g: CookieRoll): Boolean {
            if (!g.onCounter) return true
            val o = g.obstacles.filter { it.end > -0.4f }.minByOrNull { max(it.x, -0.4f) } ?: return false
            if (o.thing.low > 0f) return false
            // So that its highest point is over the middle of the thing.
            return o.x + o.thing.wide / 2f <= g.speed * AIR / 2f
        }
    }
}
