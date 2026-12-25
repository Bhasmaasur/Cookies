package app.cookies.browser.grabber

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The same picture is recognised whatever happened to it, and another one isn't. */
class PictureLookTest {
    private class Pic(val w: Int, val h: Int, val px: IntArray = IntArray(w * h)) {
        fun look() = PictureLook.of(px, w, h)!!
        operator fun get(x: Int, y: Int) = px[y * w + x]
        fun map(f: (Int) -> Int) = Pic(w, h, IntArray(px.size) { f(px[it]) })
        fun crop(l: Int, t: Int, r: Int, b: Int) = Pic(r - l, b - t).also { o -> for (y in 0 until o.h) for (x in 0 until o.w) o.px[y * o.w + x] = this[l + x, t + y] }
        fun scaled(nw: Int, nh: Int) = Pic(nw, nh).also { o -> for (y in 0 until nh) for (x in 0 until nw) o.px[y * nw + x] = this[x * w / nw, y * h / nh] }
        fun box(l: Int, t: Int, r: Int, b: Int, c: Int) { for (y in t.coerceAtLeast(0) until b.coerceAtMost(h)) for (x in l.coerceAtLeast(0) until r.coerceAtMost(w)) px[y * w + x] = c }
        fun disc(cx: Int, cy: Int, r: Int, c: Int) { for (y in (cy - r).coerceAtLeast(0) until (cy + r).coerceAtMost(h)) for (x in (cx - r).coerceAtLeast(0) until (cx + r).coerceAtMost(w)) if ((x - cx) * (x - cx) + (y - cy) * (y - cy) < r * r) px[y * w + x] = c }
    }

    private fun rgb(r: Int, g: Int, b: Int) = (255 shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    /** Someone in patterned clothes in front of a plain wall. */
    private fun portrait(seed: Int, wall: Int): Pic {
        val r = Random(seed); val p = Pic(400, 600)
        p.px.fill(wall)
        p.disc(200, 120, 70, rgb(196, 150, 120))
        p.box(90, 180, 310, 600, rgb(150, 30, 50))
        repeat(170) {
            val x = 100 + r.nextInt(200); val y = 190 + r.nextInt(400); val c = rgb(r.nextInt(256), r.nextInt(200), r.nextInt(160))
            if (r.nextBoolean()) p.disc(x, y, 5 + r.nextInt(16), c) else p.box(x, y, x + 6 + r.nextInt(30), y + 5 + r.nextInt(22), c)
        }
        return p
    }

    private val green = rgb(96, 104, 48); private val grey = rgb(190, 180, 184)

    @Test fun onePhotoOnTwoBackgroundsIsOnePhoto() {
        for (seed in 1..6) assertTrue("photo $seed", PictureLook.same(portrait(seed, green).look(), portrait(seed, grey).look()))
    }

    @Test fun twoPhotosOnOneBackgroundAreTwoPhotos() {
        val looks = (1..12).map { portrait(it, grey).look() }
        for (i in looks.indices) for (j in i + 1 until looks.size) assertFalse("$i and $j", PictureLook.same(looks[i], looks[j]))
    }

    @Test fun resizedCroppedMarkedAndFadedCopiesAreRecognised() {
        val p = portrait(3, green); val look = p.look()
        val copies = mapOf(
            "smaller" to p.scaled(180, 270), "bigger" to p.scaled(900, 1350), "cropped" to p.crop(40, 60, 380, 560),
            "square" to p.crop(0, 150, 400, 550),
            "marked" to p.crop(0, 0, 400, 600).also { it.box(250, 540, 390, 590, rgb(255, 255, 255)) },
            "faded" to p.map { c -> rgb((c ushr 16 and 255) * 7 / 10 + 60, (c ushr 8 and 255) * 7 / 10 + 60, (c and 255) * 7 / 10 + 60) },
            "without colour" to p.map { c -> val l = ((c ushr 16 and 255) * 3 + (c ushr 8 and 255) * 6 + (c and 255)) / 10; rgb(l, l, l) },
        )
        for ((what, copy) in copies) {
            assertTrue(what, PictureLook.same(look, copy.look()))
            assertTrue("$what, the other way round", PictureLook.same(copy.look(), look))
        }
    }

    @Test fun plainDrawingsHaveToBeAlikeAllOver() {
        fun logo(c: Int, r: Int) = Pic(300, 300).also { it.px.fill(rgb(255, 255, 255)); it.disc(150, 150, r, c) }
        assertTrue(PictureLook.same(logo(rgb(200, 30, 30), 90).look(), logo(rgb(200, 30, 30), 90).scaled(120, 120).look()))
        assertFalse(PictureLook.same(logo(rgb(200, 30, 30), 90).look(), logo(rgb(200, 30, 30), 45).look()))
        assertNull("too small to say", PictureLook.of(IntArray(256), 16, 16))
    }

    @Test fun coloursAreNamedAsAPersonWould() {
        fun plain(r: Int, g: Int, b: Int) = Pic(200, 200).also { it.px.fill(rgb(r, g, b)) }.look().hue
        assertEquals(PictureHue.RED, plain(200, 20, 40)); assertEquals(PictureHue.ORANGE, plain(240, 130, 20)); assertEquals(PictureHue.YELLOW, plain(240, 215, 40))
        assertEquals(PictureHue.GREEN, plain(40, 150, 60)); assertEquals(PictureHue.BLUE, plain(30, 90, 210)); assertEquals(PictureHue.PURPLE, plain(120, 40, 200))
        assertEquals(PictureHue.PINK, plain(240, 80, 170)); assertEquals(PictureHue.DARK, plain(12, 12, 14)); assertEquals(PictureHue.LIGHT, plain(245, 244, 240)); assertEquals(PictureHue.GREY, plain(128, 128, 130))
    }

    @Test fun familiesFormAsPicturesComeIn() {
        val l = LookAlikes()
        assertFalse(l.add("green", portrait(1, green).look()))
        assertFalse(l.add("other", portrait(2, green).look()))
        assertTrue(l.families().isEmpty())
        assertTrue(l.add("grey", portrait(1, grey).look()))
        assertFalse("only counted once", l.add("grey", portrait(1, grey).look()))
        assertTrue(l.add("small", portrait(1, grey).scaled(200, 300).look()))
        val f = l.families()
        assertEquals(setOf("green", "grey", "small"), f.keys)
        assertEquals(1, f.values.toSet().size)
    }

    @Test fun videosAlsoHaveToBeEquallyLong() {
        val l = LookAlikes(); val card = portrait(4, grey).look()
        assertFalse(l.add("part one", card, 61.0, video = true))
        assertFalse("the same title card, another episode", l.add("part two", portrait(4, grey).look(), 95.0, video = true))
        assertTrue(l.add("part one again", portrait(4, grey).scaled(200, 300).look(), 61.3, video = true))
        assertFalse("nobody knows how long", l.add("live", card, null, video = true))
        assertFalse("its poster isn't the video", l.add("poster", card))
    }
}
