package app.cookies.browser.game

import app.cookies.browser.game.CookieRoll.Event
import app.cookies.browser.game.CookieRoll.State
import app.cookies.browser.game.CookieRoll.Thing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The rules of the game for when there's no internet. */
class CookieRollTest {
    private fun game(seed: Long = 1, ahead: Float = 10f) = CookieRoll(seed).apply { this.ahead = ahead; start() }

    /** Plays with a thumb that's up to [off] seconds early or late, until it's over or [seconds] have gone. How long it lasted. */
    private fun play(g: CookieRoll, seed: Long, off: Float, seconds: Float, each: (CookieRoll) -> Unit = {}): Float {
        val thumb = Random(seed)
        var late = 0f
        var last: Any? = null
        var t = 0f
        var letGo = 0f
        while (g.state == State.ROLLING && t < seconds) {
            val o = g.obstacles.filter { it.end > -0.4f && !it.overhead }.minByOrNull { it.x / (1f + it.thing.own) }
            if (o !== last) { last = o; late = (thumb.nextFloat() * 2 - 1) * off }
            if (g.onCounter && CookieRoll.wouldJump(g, late)) { letGo = if (CookieRoll.wouldTap(g)) t + 0.045f else t + 1f; g.press() }
            if (t >= letGo) g.release()
            g.step(1f / 60f)
            t += 1f / 60f
            each(g)
        }
        return t
    }

    @Test fun everyStretchCanBeGotOver() {
        // On a narrow phone, on a wide one, and lying on its side; with a thumb that's a little early or late.
        for (ahead in listOf(8.5f, 11f, 18f)) for (seed in 1L..40L) {
            val g = game(seed, ahead)
            val t = play(g, seed, 0.045f, 240f)
            val by = g.obstacles.filter { it.x < 1.5f && it.end > -1.5f }.joinToString { "${it.thing} at ${it.x}, ${it.low} up${if (it.dives) ", diving" else ""}" }
            assertEquals("seed $seed, seeing $ahead ahead, after $t s, ${g.way} cookies: $by, cookie at ${g.height}", State.ROLLING, g.state)
            assertTrue(g.speed <= CookieRoll.FAST)
        }
    }

    @Test fun birdsAndDinosaursComeSoon() {
        val g = game(ahead = 11f)
        val first = LinkedHashMap<Thing, Float>()
        var t = 0f
        play(g, 1, 0f, 60f) { t += 1f / 60f; for (o in it.obstacles) first.putIfAbsent(o.thing, t) }
        assertEquals("all of them", Thing.entries.toSet(), first.keys)
        assertTrue("a bird after ${first[Thing.BIRD]} s", first[Thing.BIRD]!! < 6f)
        assertTrue("a dinosaur after ${first[Thing.RAPTOR]} s", first[Thing.RAPTOR]!! < 12f)
        assertTrue("the largest after ${first[Thing.REX]} s", first[Thing.REX]!! < 32f)
        assertTrue("one new thing after another", first[Thing.BIRD]!! < first[Thing.RAPTOR]!! && first[Thing.PTERO]!! < first[Thing.REX]!!)
    }

    @Test fun everythingComesInItsTurnAndCanBeSeenInTime() {
        val high = HashSet<Thing>()
        var dived = 0
        var above = 0
        for (seed in 1L..12L) {
            val g = game(seed, 10f)
            val seen = HashMap<CookieRoll.Obstacle, Float>()
            var t = 0f
            play(g, seed, 0f, 90f) {
                t += 1f / 60f
                for (o in it.obstacles) {
                    if (o.x < 10f && o !in seen) seen[o] = t
                    if (o.overhead) high += o.thing
                    if (o.x in 0f..0.3f) {
                        assertTrue("${o.thing} was in sight for ${t - seen[o]!!} s", t - seen[o]!! > 0.55f)
                        if (o.dives) { dived++; assertEquals("down in time", o.thing.low, o.low, 0.001f) }
                        // Nothing else to jump over at the same moment.
                        assertEquals(1, it.obstacles.count { p -> !p.overhead && p.x < o.end + 0.6f && p.end > o.x - 0.6f }.coerceAtLeast(1))
                    }
                }
                above += it.obstacles.count { b -> b.thing == Thing.BIRD && b.low > 2f }
            }
        }
        assertTrue("high ones to stay below: $high", Thing.BIRD in high && Thing.PTERO in high)
        assertTrue("$dived dives, $above above", dived > 5 && above > 5)
    }

    @Test fun aBirdAboveAMugAsksForAShortTouch() {
        fun ends(hold: Float): State {
            val g = game()
            g.obstacles.add(CookieRoll.Obstacle(Thing.MUG, 5f)); g.obstacles.add(CookieRoll.Obstacle(Thing.BIRD, 6f, 2.75f))
            assertTrue(CookieRoll.wouldTap(g))
            var held = -1f
            repeat(70) {
                if (held < 0f && CookieRoll.wouldJump(g)) { g.press(); held = 0f }
                if (held >= 0f) { held += 1f / 60f; if (held >= hold) g.release() }
                g.step(1f / 60f)
            }
            return g.state
        }
        assertEquals("a tap goes between them", State.ROLLING, ends(0.05f))
        assertEquals("a slower one too", State.ROLLING, ends(0.1f))
        assertEquals("a long one doesn't", State.OVER, ends(1f))
    }

    @Test fun whatFliesHighIsRolledUnder() {
        for (thing in listOf(Thing.BIRD, Thing.PTERO)) for (at in listOf(0f, 1.2f, 1.7f, 2.2f)) {
            val jump = at > 0f
            val g = game()
            val o = CookieRoll.Obstacle(thing, 4f, 1.7f)
            g.obstacles.add(o)
            assertTrue(o.overhead)
            assertFalse("nothing to jump over", CookieRoll.wouldJump(g))
            repeat(50) { if (jump && o.x < at && g.onCounter) g.press(); g.step(1f / 60f) }
            assertEquals("$thing, jumped at $at", if (jump) State.OVER else State.ROLLING, g.state)
        }
    }

    @Test fun withoutJumpingItEnds() {
        val g = game()
        var t = 0f
        while (g.state == State.ROLLING && t < 30f) { g.step(1f / 60f); t += 1f / 60f }
        assertEquals(State.OVER, g.state)
        assertTrue("not before anyone could have done something: $t s", t > 1.5f)
        assertTrue(Event.OVER in g.events)
        val points = g.points
        g.press(); g.step(1f)
        assertEquals("over is over", points, g.points)
        g.start()
        assertEquals(0, g.points)
    }

    @Test fun aShortTouchIsASmallJump() {
        fun top(hold: Boolean): Float {
            val g = game()
            g.press()
            var most = 0f
            repeat(80) { g.step(1f / 60f); if (it == 3 && !hold) g.release(); most = maxOf(most, g.height) }
            assertTrue("back on the counter", g.onCounter)
            return most
        }
        assertEquals(CookieRoll.TOP, top(hold = true), 0.1f)
        assertTrue(top(hold = false) in 0.6f..1.7f)
    }

    @Test fun aTouchJustBeforeLandingStillCounts() {
        val g = game()
        g.press()
        while (!(g.rise < 0f && g.height < 0.8f)) g.step(1f / 120f)
        g.press()
        g.events.clear()
        repeat(20) { g.step(1f / 120f) }
        assertTrue("it jumped again", Event.LAND in g.events && Event.JUMP in g.events)
        // One much too early doesn't.
        val h = game()
        h.press(); h.step(0.05f); h.press(); h.events.clear()
        repeat(60) { h.step(1f / 60f) }
        assertFalse(Event.JUMP in h.events)
    }

    @Test fun theSameWhateverTheScreenDraws() {
        fun play(fps: Int): Pair<Int, Float> {
            val g = game(7)
            var t = 0
            while (g.state == State.ROLLING && t < 40 * 240) { repeat(1) { g.step(1f / fps) }; t += 240 / fps }
            return g.points to g.way
        }
        val slow = play(30)
        val quick = play(120)
        assertEquals(slow.second, quick.second, 0.6f)
    }

    @Test fun icingKeepsItWholeOnce() {
        // Rolls on without ever jumping until it has picked one up: put there by hand.
        val g = game(5)
        g.treats.add(CookieRoll.Chip(1f, 0.6f, glaze = true))
        repeat(20) { g.step(1f / 60f) }
        assertTrue(g.glazed)
        while (Event.CRACK !in g.events) { g.step(1f / 60f); assertEquals(State.ROLLING, g.state) }
        assertFalse(g.glazed)
        assertTrue("a moment to get away", g.safe > 1f)
        while (g.state == State.ROLLING) g.step(1f / 60f)
        assertTrue(Event.OVER in g.events)
    }

    @Test fun chipsCountAndItGetsFaster() {
        val g = game(3, ahead = 20f)
        g.treats.add(CookieRoll.Chip(0.6f, 0.5f))
        repeat(12) { g.step(1f / 60f) }
        assertEquals(1, g.chips)
        assertTrue(g.points >= 5)
        val before = g.speed
        repeat(60) { if (CookieRoll.wouldJump(g)) g.press(); g.step(1f / 60f) }
        assertTrue(g.speed > before)
    }
}
