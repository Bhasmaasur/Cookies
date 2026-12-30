package app.cookies.browser.game

import app.cookies.browser.game.CookieRoll.State
import app.cookies.browser.game.CookieRoll.Thing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** The game's picture: two colours, everything on the screen, and nothing larger or smaller than what you can run into. */
class StageTest {
    /** A screen of paper. */
    private class Sheet(val wide: Int, val high: Int) : Pen {
        val points = ByteArray(wide * high)
        val parts = ArrayList<Triple<Int, Int, Boolean>>()
        private var from = 0
        private var to = wide
        private var night = false
        private fun put(x: Int, y: Int, ink: Boolean) { if (x in from until to && x in 0 until wide && y in 0 until high) points[y * wide + x] = if (ink != night) 1 else 2 }
        override fun box(x: Int, y: Int, wide: Int, high: Int, ink: Boolean) { for (v in y until y + high) for (u in x until x + wide) put(u, v, ink) }
        override fun picture(bits: Bits, x: Int, y: Int, k: Int) {
            for (v in 0 until bits.high * k) for (u in 0 until bits.wide * k) bits[u / k, v / k].let { if (it != Bits.NONE) put(x + u, y + v, it == Bits.INK) }
        }
        override fun within(from: Int, to: Int, night: Boolean, draw: () -> Unit) { parts.add(Triple(from, to, night)); this.from = from; this.to = to; this.night = night; draw() }
    }

    /** A round brown cookie with five dark chips, lit from above. */
    private fun brown(): Bits {
        val n = PixelArt.COOKIE
        val fine = 4
        val side = n * fine
        val chips = listOf(0.35f to 0.3f, 0.65f to 0.35f, 0.5f to 0.55f, 0.3f to 0.65f, 0.68f to 0.7f)
        return PixelArt.cookie(IntArray(side * side) { i ->
            val x = (i % side + 0.5f) / side
            val y = (i / side + 0.5f) / side
            val light = (230 - y * 120).toInt()
            when {
                (x - 0.5f) * (x - 0.5f) + (y - 0.5f) * (y - 0.5f) > 0.45f * 0.45f -> 0
                chips.any { (a, b) -> (x - a) * (x - a) + (y - b) * (y - b) < 0.006f } -> 0xFF3A2010.toInt()
                else -> 0xFF shl 24 or (light shl 16) or (light * 3 / 4 shl 8) or (light / 2)
            }
        }, n, fine)
    }

    private fun drawn(stage: Stage, game: CookieRoll, words: List<Line> = emptyList(), back: Boolean = false) =
        Sheet(stage.wide, stage.high).also { stage.draw(it, game, RollingCookie(List(16) { brown() }), listOf(Crumb(0f, 1f, 0f, 0f, 2, 1f)), words, 573, back) }

    @Test fun whatYouSeeIsAsLargeAsWhatYouRunInto() {
        val one = PixelArt.ONE.toFloat()
        for ((thing, b) in listOf(Thing.MUG to PixelArt.mug, Thing.MILK to PixelArt.milk, Thing.PIN to PixelArt.pin, Thing.BUTTER to PixelArt.butter, Thing.BOTTLE to PixelArt.bottle)) {
            assertTrue("$thing", abs(b.wide / one - thing.wide) < 0.06f && abs(b.high / one - thing.high) < 0.06f)
        }
        for ((thing, both) in listOf(Thing.BIRD to PixelArt.bird, Thing.PTERO to PixelArt.ptero, Thing.RAPTOR to PixelArt.raptor, Thing.STEGO to PixelArt.stego, Thing.REX to PixelArt.rex)) {
            for (b in both) assertTrue("$thing", abs(b.wide / one - thing.wide) < 0.06f && abs(b.high / one - thing.high) < 0.06f)
            assertTrue("$thing moves", !both[0].on.contentEquals(both[1].on))
            // Something of it reaches each side: you never run into empty air far from it.
            for (side in listOf<(Bits, Int) -> Byte>({ b, i -> b[0, i] }, { b, i -> b[b.wide - 1, i] })) assertTrue("$thing", both.all { b -> (0 until b.high).any { side(b, it) != Bits.NONE } })
        }
        assertTrue(abs((PixelArt.ONE + PixelArt.mug.wide) / one - Thing.MUGS.wide) < 0.06f)
        assertTrue(abs(PixelArt.whisk.wide / one - Thing.WHISK.wide) < 0.06f)
    }

    @Test fun aCookieStaysACookie() {
        val c = brown()
        val ink = c.on.count { it == Bits.INK }
        val paper = c.on.count { it == Bits.PAPER }
        assertTrue("$ink of ${ink + paper}", paper > ink && ink > 60)
        // The chips are there, for all the light on it.
        for ((x, y) in listOf(7 to 6, 13 to 7, 10 to 11, 6 to 13, 13 to 14)) assertEquals("chip at $x, $y", Bits.INK, c[x, y])
        // Broken, nothing of it is lost.
        val (a, b) = PixelArt.broken(c)
        for (i in c.on.indices) assertTrue((a.on[i] != Bits.NONE) != (b.on[i] != Bits.NONE) || c.on[i] == Bits.NONE)
    }

    @Test fun onlyBlackAndWhiteEverywhere() {
        for ((w, h) in listOf(1080 to 2400, 2400 to 1080, 720 to 1280)) {
            val stage = Stage(w, h, if (h > w) w / 206 else h / 119, h > w, false, top = 60)
            val game = CookieRoll(4)
            game.ahead = stage.ahead
            val sheet = drawn(stage, game, stage.words("Cookie Roll", "Tap to jump.", "Hold for a higher jump.", "Stay down when birds fly high"), back = true)
            assertTrue("every point is one or the other", sheet.points.all { it > 0 })
            assertTrue("mostly paper", sheet.points.count { it.toInt() == 1 } < sheet.points.size / 10)
        }
    }

    @Test fun nightComesFromTheRight() {
        val stage = Stage(1080, 2400, 5, true, false)
        val game = CookieRoll(2)
        game.ahead = stage.ahead
        game.start()
        var before = 1080
        var seen = 0
        while (game.way < Stage.DAY * 1.2f) {
            // Whatever happens to the cookie, the way goes on.
            if (game.state == State.OVER) return assertTrue("it got that far", seen > 0 || game.way < Stage.DAY)
            if (CookieRoll.wouldJump(game)) { if (game.onCounter) game.press() } else game.release()
            game.step(1f / 60)
            val parts = drawn(stage, game).parts
            if (parts.size == 2) {
                seen++
                assertEquals(listOf(false, true), parts.map { it.third })
                assertTrue(parts[0].second <= before)
                before = parts[0].second
            } else assertEquals(before < 1080, parts.single().third)
            assertEquals(parts.size == 2 && parts[0].second < 1080 * 0.2f || parts.size == 1 && parts[0].third, stage.nightAtClock(game.way))
        }
        assertTrue(seen > 5)
    }

    @Test fun wordsFitOnASmallPhone() {
        for ((w, dot) in listOf(640 to 3, 720 to 3, 1080 to 5, 1440 to 7)) {
            val stage = Stage(w, w * 2, dot, true, false)
            for (l in stage.words("A new best!", "12345 points, 1234 chocolate chips", "Hold for a higher jump.", "Stay down when birds fly high") + stage.open) assertTrue("${l.words} on $w", l.x >= 0 && l.x + l.wide <= w)
        }
        assertEquals("every sign can be written", "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789,.!".length, PixelArt.set("abcdefghijklmnopqrstuvwxyz0123456789,.!").size)
    }
}
