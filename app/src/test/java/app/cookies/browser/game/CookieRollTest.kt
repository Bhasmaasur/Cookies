package app.cookies.browser.game

import app.cookies.browser.game.CookieRoll.Event
import app.cookies.browser.game.CookieRoll.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The rules of the game for when there's no internet. */
class CookieRollTest {
    private fun game(seed: Long = 1, ahead: Float = 10f) = CookieRoll(seed).apply { this.ahead = ahead; start() }

    @Test fun everyStretchCanBeGotOver() {
        // On a narrow phone, on a wide one, and lying on its side; with a thumb that's a little early or late.
        for (ahead in listOf(8.5f, 11f, 18f)) for (seed in 1L..40L) {
            val g = game(seed, ahead)
            val thumb = Random(seed)
            var off = 0f
            var last: Any? = null
            var t = 0f
            while (g.state == State.ROLLING && t < 240f) {
                val o = g.obstacles.filter { it.end > -0.4f }.minByOrNull { it.x }
                if (o !== last) { last = o; off = (thumb.nextFloat() * 2 - 1) * 0.06f }
                if (g.onCounter && o != null && o.thing.low == 0f && o.x + o.thing.wide / 2f <= g.speed * (CookieRoll.AIR / 2f + off)) g.press()
                g.step(1f / 60f)
                t += 1f / 60f
            }
            assertEquals("seed $seed, seeing $ahead ahead, after $t s", State.ROLLING, g.state)
            assertTrue(g.speed <= CookieRoll.FAST)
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
