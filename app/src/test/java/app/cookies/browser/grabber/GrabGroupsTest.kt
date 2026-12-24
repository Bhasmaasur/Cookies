package app.cookies.browser.grabber

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Grabber shows each thing once, with its other sizes, formats and qualities in one list. */
class GrabGroupsTest {
    private fun img(u: String, w: Int = 0, h: Int = 0, g: String = "", net: Boolean = false) = GrabItem(u, GrabKind.IMAGE, w, h, group = g, fromNetwork = net)
    private fun vid(u: String, g: String = "", net: Boolean = false) = GrabItem(u, GrabKind.VIDEO, group = g, fromNetwork = net)
    private fun groups(vararg items: GrabItem) = GrabGroups.group(items.toList())

    @Test fun onePhotoInManySizesAndFormatsIsOneThing() {
        val g = groups(
            img("https://cdn.site.com/uploads/2024/05/beach-300x200.jpg"),
            img("https://cdn.site.com/uploads/2024/05/beach-1024x683.jpg"),
            img("https://cdn.site.com/uploads/2024/05/beach.jpg"),
            img("https://cdn.site.com/uploads/2024/05/beach-1024x683.webp"),
            img("https://cdn.site.com/uploads/2024/05/hills.jpg"),
        )
        assertEquals(2, g.size)
        assertEquals(4, g[0].count)
        assertEquals("the original, which names no size", "https://cdn.site.com/uploads/2024/05/beach.jpg", g[0].best.url)
        assertEquals("then the bigger copy, JPG before WebP", "https://cdn.site.com/uploads/2024/05/beach-1024x683.jpg", g[0].variants[1].url)
        assertEquals("https://cdn.site.com/uploads/2024/05/beach-300x200.jpg", g[0].variants.last().url)
    }

    @Test fun imageCdnParametersAndPathsAreSizesNotThings() {
        // imgix / Unsplash style: the same photo at three widths and two formats.
        val unsplash = groups(
            img("https://images.example.com/photo-1501?w=400&q=80&fm=webp&auto=format"),
            img("https://images.example.com/photo-1501?w=1600&q=80"),
            img("https://images.example.com/photo-1501?w=800&fit=crop"),
            img("https://images.example.com/photo-2002?w=1600"),
        )
        assertEquals(2, unsplash.size)
        assertEquals("https://images.example.com/photo-1501?w=1600&q=80", unsplash[0].best.url)
        // Cloudinary transformations and version folders.
        assertEquals(1, groups(
            img("https://res.cloudinary.com/demo/image/upload/w_400,c_fill/v1712345678/sample.jpg"),
            img("https://res.cloudinary.com/demo/image/upload/f_auto,q_80/sample.png"),
        ).size)
        // Google's =s1600 and =w800-h600, X/Twitter's ?format=&name=, Wikimedia thumbs.
        assertEquals(1, groups(img("https://lh3.googleusercontent.com/abc123=s400"), img("https://lh3.googleusercontent.com/abc123=w1600-h900")).size)
        assertEquals(1, groups(img("https://pbs.twimg.com/media/FxYz?format=jpg&name=small"), img("https://pbs.twimg.com/media/FxYz?format=webp&name=large")).size)
        val wiki = groups(
            img("https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Taj_Mahal.jpg/220px-Taj_Mahal.jpg"),
            img("https://upload.wikimedia.org/wikipedia/commons/a/ab/Taj_Mahal.jpg"),
        )
        assertEquals(1, wiki.size)
        assertEquals("https://upload.wikimedia.org/wikipedia/commons/a/ab/Taj_Mahal.jpg", wiki[0].best.url)
    }

    @Test fun differentPhotosStayApart() {
        // Camera names, numbered photos and same-named files in different albums aren't copies.
        assertEquals(3, groups(img("https://s.example/IMG_1234.jpg"), img("https://s.example/IMG_1235.jpg"), img("https://s.example/IMG_1600.jpg")).size)
        assertEquals(2, groups(img("https://s.example/albums/rome/cover.jpg"), img("https://s.example/albums/paris/cover.jpg")).size)
        assertEquals(2, groups(img("https://s.example/image.php?id=1&w=300"), img("https://s.example/image.php?id=2&w=300")).size)
        assertEquals(2, groups(img("https://s.example/my_photos/a.jpg"), img("https://s.example/my_photos/b.jpg")).size)
    }

    @Test fun knownPixelsDecide() {
        val g = GrabGroups.group(
            listOf(img("https://s.example/p/cat.jpg", g = "i0"), img("https://s.example/p/cat-small.jpg", g = "i0")),
            dims = mapOf("https://s.example/p/cat.jpg" to (640 to 480), "https://s.example/p/cat-small.jpg" to (1200 to 900)),
        )
        assertEquals("measured, the bigger one wins whatever its name", "https://s.example/p/cat-small.jpg", g.single().best.url)
    }

    @Test fun thePageSaysWhichSourcesBelongTogether() {
        // <picture> with AVIF and WebP sources and an <img>: different names, one element.
        val g = groups(
            img("https://s.example/a/hero.avif", g = "i3"),
            img("https://s.example/b/banner-final.webp", g = "i3"),
            img("https://s.example/c/x.jpg", g = "i3"),
            img("https://s.example/c/y.jpg", g = "i4"),
        )
        assertEquals(2, g.size)
        assertEquals(3, g[0].count)
        assertEquals("JPG first among unmeasured copies", "https://s.example/c/x.jpg", g[0].best.url)
    }

    @Test fun oneVideoInSeveralQualitiesAndFormats() {
        val g = groups(
            vid("https://v.example/clips/surf_480p.mp4", net = true),
            vid("https://v.example/clips/surf_1080p.mp4", net = true),
            vid("https://v.example/clips/surf_720p.webm", net = true),
            vid("https://v.example/clips/720/surf.mp4", net = true),
            vid("https://v.example/clips/sunset_720p.mp4", net = true),
        )
        assertEquals(2, g.size)
        assertEquals(4, g[0].count)
        assertEquals("https://v.example/clips/surf_1080p.mp4", g[0].best.url)
        assertEquals("720p MP4 before 720p WebM", "https://v.example/clips/720/surf.mp4", g[0].variants[1].url)
        // Pieces of one file and signed copies of it are the same thing.
        assertEquals(1, groups(
            vid("https://cdn.example/v/abc.mp4?bytestart=0&byteend=1000&oh=x1&oe=y1"),
            vid("https://cdn.example/v/abc.mp4?oh=x2&oe=y2"),
        ).size)
        // An id in the query is the thing; a different id is another video.
        assertEquals(2, groups(vid("https://cdn.example/play?id=1&quality=hd"), vid("https://cdn.example/play?id=2&quality=hd")).size)
        assertEquals(1, groups(vid("https://cdn.example/play?id=1&quality=hd"), vid("https://cdn.example/play?id=1&quality=sd")).size)
        // A <video>'s sources.
        assertEquals(1, groups(vid("https://a.example/one.mp4", g = "v0"), vid("https://b.example/two.webm", g = "v0")).size)
    }

    @Test fun aStreamsQualitiesAreOneStream() {
        fun s(u: String) = GrabItem(u, GrabKind.STREAM, fromNetwork = true)
        val g = groups(
            s("https://hls.example/show/ep1/master.m3u8"),
            s("https://hls.example/show/ep1/index_720.m3u8"),
            s("https://hls.example/show/ep1/1080p/index.m3u8"),
            s("https://hls.example/show/ep1/chunklist_b2000000.m3u8"),
            s("https://hls.example/show/clip1.m3u8"),
            s("https://hls.example/show/clip2.m3u8"),
        )
        assertEquals(3, g.size)
        assertEquals(4, g[0].count)
        assertEquals("the master playlist covers every quality", "https://hls.example/show/ep1/master.m3u8", g[0].best.url)
        assertEquals("Every quality · HLS", GrabGroups.describe(g[0].best, null, isMaster = true))
        assertEquals("1080p · HLS", GrabGroups.describe(g[0].variants.first { it.url.contains("1080p") }, null))
        assertEquals("4 qualities", GrabGroups.countLabel(g[0]))
    }

    @Test fun kindsNeverMix() {
        val g = groups(
            img("https://s.example/media/intro.jpg"),
            vid("https://s.example/media/intro.mp4"),
            GrabItem("https://s.example/media/intro.mp3", GrabKind.AUDIO),
        )
        assertEquals(3, g.size)
        // Files are only the same when their address is.
        assertEquals(2, groups(GrabItem("https://s.example/dl?id=1", GrabKind.FILE), GrabItem("https://s.example/dl?id=1&t=2", GrabKind.FILE)).size)
    }

    @Test fun picksAndLabels() {
        val g = groups(img("https://s.example/p-1600.jpg"), img("https://s.example/p-800.jpg")).single()
        assertEquals("https://s.example/p-800.jpg", g.pick("https://s.example/p-800.jpg").url)
        assertEquals("a pick that's gone falls back to the best", g.best, g.pick("https://elsewhere/x.jpg"))
        assertEquals("1920×1080 · JPG", GrabGroups.describe(img("https://s.example/a.jpeg"), 1920 to 1080))
        assertEquals("800 px wide · WEBP", GrabGroups.describe(img("https://s.example/a.webp?w=800"), null))
        assertEquals("720p · MP4", GrabGroups.describe(vid("https://s.example/v_720p.mp4"), null))
        assertEquals("2 sizes", GrabGroups.countLabel(g))
        assertEquals(1080, GrabGroups.heightOf("https://x/v/1080p/a.mp4"))
        assertEquals(0, GrabGroups.heightOf("https://x/v/id/123456/a.mp4"))
        assertTrue(GrabGroups.widthHint("https://x/a-1600x900.jpg") == 1600)
    }

    @Test fun manyCopiesSortWithoutTrouble() {
        // Ordering by one score never contradicts itself, however many copies a page sniffed.
        val items = (1..200).map { i ->
            when (i % 4) {
                0 -> img("https://s.example/big/photo.jpg?w=${i * 10}")
                1 -> img("https://s.example/big/photo.jpg", w = i, h = i)
                2 -> img("https://s.example/big/photo-${i + 100}x${i + 100}.webp")
                else -> img("https://s.example/big/photo.jpg?q=$i", net = true)
            }
        }
        val g = GrabGroups.group(items, dims = items.filterIndexed { i, _ -> i % 7 == 0 }.associate { it.url to (it.url.length to 10) })
        assertEquals(1, g.size)
        assertEquals(items.distinctBy { it.url }.size, g[0].count)
    }

    @Test fun oneFullLinkPerQualityAcrossTemporaryLinksAndRanges() {
        val full = vid("https://cdn2.example.org/reel.mp4?quality=1080p&sig=1")
        val group = groups(
            vid("https://cdn1.example.org/reel.mp4?sig=2&quality=1080p&bytestart=0&byteend=12"),
            full, vid("https://cdn3.example.org/reel.mp4?quality=480p&sig=4")
        ).single()
        assertEquals(2, group.count)
        assertEquals(full, group.best)
        assertEquals(3, group.sources.size)
        assertEquals(2160, GrabGroups.heightOf("https://site.org/o-4k.mp4"))
    }

    @Test fun keepIdentifiersEvenWhenSizesAndHostsMatch() {
        fun file(s: String) = GrabItem("https://example.org/$s", GrabKind.FILE)
        assertEquals(2, groups(file("download?token=a"), file("download?token=b")).size)
        assertEquals(2, groups(file("book.pdf?id=7"), file("book.pdf?id=8")).size)
        assertEquals(1, groups(file("book.pdf?signature=aa"), file("book.pdf?signature=bb")).single().count)
        assertEquals(2, groups(vid("https://video.example/play?id=101"), vid("https://video.example/play?id=102")).size)
    }

    @Test fun identicalPictureBytesCollapseEvenWhenRenamed() {
        val items = listOf("a", "b", "c").map { img("https://site.org/$it.jpg", 1024, 720) }
        val groups = GrabGroups.group(items, items.associate { it.url to 89999L },
            imageDigests = items.associate { it.url to if (it == items.last()) "other" else "same" })
        assertEquals(2, groups.size)
        assertEquals(1, groups.first().count)
        assertEquals(2, groups.first().sources.size)
    }

    @Test fun groupIdentitySurvivesRankingChanges() {
        val a = vid("https://x.test/clipA.mp4", "v1")
        val b = vid("https://x.test/clipB.webm", "v1")
        val updated = GrabGroups.group(listOf(a,b), mapOf(b.url to 9000L)).single()
        assertEquals(groups(a,b).single().key, updated.key)
        assertEquals(b, updated.best)
    }

    @Test fun preferHigherAudioBitrateAndRecogniseResolutionLabels() {
        val a = GrabItem("https://site.test/song-96k.mp3", GrabKind.AUDIO)
        val b = a.copy(url = "https://site.test/song-320kbps.mp3")
        assertEquals(b, groups(a,b).single().best)
        assertEquals("320 kbps · MP3", GrabGroups.describe(b, null))
        val video = groups(vid("https://x.test/clip-720p.mp4"), vid("https://x.test/clip.1920x1080.h264.mp4")).single()
        assertEquals(1080, GrabGroups.resolution(video.best))
    }

    @Test fun aPreviewMustNotBringBackDuplicates() {
        val a = img("https://cdn1.site.test/sunset.jpg?sig=aaa")
        val b = img("https://cdn2.site.test/sunset.jpg?sig=bbb")
        val other = img("https://mirror.test/sea.jpg")
        val items = listOf(a,b,other)
        val loaded = mapOf(a.url to "abc")
        assertEquals(1, GrabGroups.group(items, imageDigests = loaded).first().count)
        assertEquals(1, GrabGroups.group(items, imageDigests = loaded + (other.url to "abc")).single().count)
        assertEquals(2, GrabGroups.group(items, imageDigests = loaded + (b.url to "xyz")).first().count)
        assertEquals(2, groups(img("https://site.test/image?v=42"), img("https://site.test/image?v=43")).size)
    }

    @Test fun numberedPlaylistsKeepTheirOwnResolution() {
        val a = GrabItem("https://site.test/movie/playlist-360.m3u8", GrabKind.STREAM)
        val b = a.copy(url = "https://site.test/movie/playlist-1080.m3u8")
        assertEquals(b, groups(a,b).single().best)
        assertTrue(!GrabGroups.master(a))
    }
}
