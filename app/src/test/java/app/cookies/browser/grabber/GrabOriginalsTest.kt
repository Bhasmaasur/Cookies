package app.cookies.browser.grabber

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

/** The full-size picture behind a small copy is in the copy's own address. */
class GrabOriginalsTest {
    private fun brave(original: String, options: String = "rs:fit:500:0:1:0/g:ce") =
        "https://imgs.search.brave.com/dnvOHfVqaZsbb2L0g7-abcDEF_123/$options/" + Base64.getUrlEncoder().withoutPadding().encodeToString(original.toByteArray()).chunked(16).joinToString("/")

    @Test fun braveSearchNamesTheOriginal() {
        for (o in listOf("https://media.istockphoto.com/id/93355119/photo/indian-saris.jpg?s=612x612&w=0&k=20&c=EJzfeaxogxrFOM94", "https://images.unsplash.com/photo-1610030469983-98e550d6193c", "https://i.pinimg.com/originals/ab/cd/ef.jpg"))
            assertEquals(o, GrabOriginals.of(brave(o)))
    }

    @Test fun otherSitesDoTheirOwnWay() {
        assertEquals("https://shop.example/a b.jpg".replace(" ", "%20"), GrabOriginals.of("https://shop.example/_next/image?url=%2Fa%2520b.jpg&w=640&q=75"))
        assertEquals("https://cdn.example/x.png", GrabOriginals.of("https://site.example/_next/image?url=https%3A%2F%2Fcdn.example%2Fx.png&w=640&q=75"))
        assertEquals("https://blog.example/wp-content/a.jpg", GrabOriginals.of("https://i0.wp.com/blog.example/wp-content/a.jpg?resize=300%2C200"))
        assertEquals("https://site.example/img/a.jpg", GrabOriginals.of("https://site.example/cdn-cgi/image/width=300,quality=75/img/a.jpg"))
        assertEquals("https://bucket.example/a/b.jpeg", GrabOriginals.of("https://substackcdn.com/image/fetch/w_600,c_limit,f_auto/https%3A%2F%2Fbucket.example%2Fa%2Fb.jpeg"))
        assertEquals("https://a.example/c.jpg", GrabOriginals.of("https://external-content.duckduckgo.com/iu/?u=https%3A%2F%2Fa.example%2Fc.jpg&f=1"))
        assertNull("Bing's own small copy", GrabOriginals.of("https://external-content.duckduckgo.com/iu/?u=https%3A%2F%2Ftse1.mm.bing.net%2Fth%3Fid%3DOIP.x&f=1"))
        assertNull(GrabOriginals.of("https://external-content.duckduckgo.com/iu/?u=https%3A%2F%2Ftse2.explicit.bing.net%2Fth%2Fid%2FOIP.HRcHs%3Fr%3D0%26pid%3DApi&f=1&ipo=images"))
        assertEquals("https://a.example/b.jpg", GrabOriginals.of("https://wsrv.nl/?url=a.example/b.jpg&w=300"))
    }

    @Test fun anOrdinaryAddressNamesNone() {
        for (u in listOf("https://site.example/photo.jpg", "https://site.example/a:b/c.jpg", "https://imgs.search.brave.com/abcdefgh/rs:fit:500/g:ce/bm90IGFuIGFkZHJlc3M", "https://site.example/_next/image?url=javascript:alert(1)&w=1", "not an address"))
            assertNull(u, GrabOriginals.of(u))
        assertNull("never a file on the phone", GrabOriginals.of(brave("file:///data/data/app/x.jpg")))
    }

    @Test fun aSearchPageShowsEachPictureOnceWithItsOriginalFirst() {
        val full = "https://media.example/id/1/saree.jpg"
        val small = GrabItem(brave(full), GrabKind.IMAGE, 500, 750, label = "Red saree")
        val items = Grabber.merge(listOf(small), emptyList(), emptyList())
        assertEquals(2, items.size)
        val g = GrabGroups.group(items).single()
        assertEquals(full, g.best.url)
        assertTrue(g.best.original)
        assertEquals("shown by the copy, so its site isn't asked", small.url, g.best.poster)
        assertEquals(listOf("Original", "500 \u00d7 750"), g.choices.map { it.label })
        // Measured, it says how big it is.
        val known = GrabGroups.group(items, dims = mapOf(full to (3000 to 4500))).single().choices.first()
        assertEquals("3000 \u00d7 4500", known.label)
        assertEquals("Original \u00b7 JPG", known.detail)
        // It can also turn out to be the smaller one.
        assertEquals(small.url, GrabGroups.group(items, dims = mapOf(full to (200 to 300))).single().best.url)
    }

    @Test fun aPageThatKnowsTheOriginalsSizeIsBelievedUntilItsMeasured() {
        val small = GrabItem("https://external-content.duckduckgo.com/iu/?u=x", GrabKind.IMAGE, 474, 711)
        val full = GrabItem("https://cdn.example/woman.jpg", GrabKind.IMAGE, 853, 1280, poster = small.url, original = true)
        val g = GrabGroups.group(Grabber.merge(listOf(small, full), emptyList(), emptyList())).single()
        assertEquals(full.url, g.best.url)
        assertEquals(listOf("853 \u00d7 1280", "474 \u00d7 711"), g.choices.map { it.label })
        assertEquals("Original \u00b7 JPG", g.choices[0].detail)
        assertEquals("600 \u00d7 900", GrabGroups.group(listOf(small, full), dims = mapOf(full.url to (600 to 900))).single().choices[0].label)
    }

    @Test fun aCopyAsBigAsItsOriginalIsntListedAgain() {
        val small = GrabItem("https://proxy.example/1", GrabKind.IMAGE, 474, 1062)
        val full = GrabItem("https://cdn.example/1.jpg", GrabKind.IMAGE, poster = small.url, original = true)
        val g = GrabGroups.group(listOf(small, full), sizes = mapOf(small.url to 123_000L, full.url to 123_000L), dims = mapOf(full.url to (474 to 1062))).single()
        assertEquals(listOf(full.url), g.choices.map { it.url })
        // Unless the original is the poorer file.
        assertEquals(2, GrabGroups.group(listOf(small, full), sizes = mapOf(small.url to 123_000L, full.url to 60_000L), dims = mapOf(full.url to (474 to 1062))).single().choices.size)
    }

    @Test fun lookAlikesBecomeOneWithEveryVersionToChooseFrom() {
        val a = GrabItem("https://a.example/green.jpg", GrabKind.IMAGE, 500, 750); val b = GrabItem("https://b.example/grey.jpg", GrabKind.IMAGE, 1000, 1500)
        val c = GrabItem("https://c.example/else.jpg", GrabKind.IMAGE, 500, 750)
        assertEquals(3, GrabGroups.group(listOf(a, b, c)).size)
        val g = GrabGroups.group(listOf(a, b, c), twins = mapOf(a.url to "f", b.url to "f"))
        assertEquals(2, g.size)
        assertEquals("the biggest first", b.url, g[0].best.url)
        assertTrue(g[0].alike)
        assertEquals("2 versions", GrabGroups.countLabel(g[0]))
        assertEquals(listOf(b.url, a.url), g[0].choices.map { it.url })
    }
}
