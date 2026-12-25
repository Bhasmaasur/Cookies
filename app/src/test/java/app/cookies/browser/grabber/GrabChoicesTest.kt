package app.cookies.browser.grabber

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One row per video, picture or file, and a short list of qualities behind it. */
class GrabChoicesTest {
    private val post = "https://video.twimg.com/amplify_video/2003456789012345678"
    private fun seen(u: String, k: GrabKind) = GrabItem(u, k, label = "Dhruv on X coming soon X", fromNetwork = true)
    private fun stream(u: String) = seen(u, GrabKind.STREAM)
    private fun video(u: String) = seen(u, GrabKind.VIDEO)
    private fun file(u: String) = GrabItem(u, GrabKind.FILE)

    /** What X's player asks for while one video plays: a main playlist, one per quality and sound, and pieces. */
    private val xItems = listOf(
        stream("$post/pl/Fh3kd92KsLq0aZpT.m3u8?tag=21&variant_version=1"),
        stream("$post/pl/avc1/3840x2160/gtSaDNocHw1J5g6T.m3u8"),
        stream("$post/pl/avc1/1920x1080/XHlliVD-7LYzEMOB.m3u8"),
        stream("$post/pl/avc1/480x270/Zq81mmLp0sQe72Tb.m3u8"),
        stream("$post/pl/mp4a/128000/fxoCY9Gp2uDxnmQ5.m3u8"),
        stream("$post/pl/mp4a/32000/aa0CY9Gp2uDxnmQ5.m3u8"),
        video("$post/vid/avc1/0/0/3840x2160/gtSaDNocHw1J5g6T.mp4"),
        video("$post/vid/avc1/0/0/1920x1080/XHlliVD-7LYzEMOB.mp4"),
        video("$post/aud/mp4a/0/0/128000/fxoCY9Gp2uDxnmQ5.mp4"),
        video("$post/vid/avc1/0/3000/480x270/Zq81mmLp0sQe72Tb.mp4"),
    )
    private val xMaster = """
        #EXTM3U
        #EXT-X-VERSION:6
        #EXT-X-INDEPENDENT-SEGMENTS
        #EXT-X-MEDIA:NAME="Audio",TYPE=AUDIO,GROUP-ID="audio-128000",AUTOSELECT=YES,URI="/amplify_video/2003456789012345678/pl/mp4a/128000/fxoCY9Gp2uDxnmQ5.m3u8"
        #EXT-X-MEDIA:NAME="Audio",TYPE=AUDIO,GROUP-ID="audio-32000",AUTOSELECT=YES,URI="/amplify_video/2003456789012345678/pl/mp4a/32000/aa0CY9Gp2uDxnmQ5.m3u8"
        #EXT-X-STREAM-INF:AVERAGE-BANDWIDTH=300000,BANDWIDTH=400000,RESOLUTION=480x270,CODECS="mp4a.40.2,avc1.4D401E",AUDIO="audio-32000"
        /amplify_video/2003456789012345678/pl/avc1/480x270/Zq81mmLp0sQe72Tb.m3u8
        #EXT-X-STREAM-INF:AVERAGE-BANDWIDTH=5000000,BANDWIDTH=8000000,RESOLUTION=1920x1080,CODECS="mp4a.40.2,avc1.640028",AUDIO="audio-128000"
        /amplify_video/2003456789012345678/pl/avc1/1920x1080/XHlliVD-7LYzEMOB.m3u8
        #EXT-X-STREAM-INF:AVERAGE-BANDWIDTH=14000000,BANDWIDTH=20000000,RESOLUTION=3840x2160,CODECS="mp4a.40.2,avc1.640033",AUDIO="audio-128000"
        /amplify_video/2003456789012345678/pl/avc1/3840x2160/gtSaDNocHw1J5g6T.m3u8
    """.trimIndent()
    private val xDetail = """
        #EXTM3U
        #EXT-X-MAP:URI="/amplify_video/2003456789012345678/vid/avc1/0/0/3840x2160/gtSaDNocHw1J5g6T.mp4"
        #EXTINF:3.0,
        /amplify_video/2003456789012345678/vid/avc1/0/3000/3840x2160/one.m4s
        #EXTINF:7.0,
        /amplify_video/2003456789012345678/vid/avc1/3000/10000/3840x2160/two.m4s
        #EXT-X-ENDLIST
    """.trimIndent()

    @Test fun oneXVideoIsOneRowBeforeAnyPlaylistIsRead() {
        val g = GrabGroups.group(xItems)
        assertEquals("ten addresses, one video", 1, g.size)
        assertEquals(GrabKind.STREAM, g[0].kind)
        assertEquals("the pieces aren't files", 6, g[0].variants.size)
        assertEquals("the main playlist covers every quality", xItems[0].url, g[0].choices.first().url)
        assertEquals("Best available", g[0].choices.first().label)
    }

    @Test fun oneXVideoOffersEachQualityOnceBestFirst() {
        val master = GrabStreams.master(xMaster, xItems[0].url, GrabStreams.media(xDetail, xItems[1].url))
        assertEquals(10.0, master.seconds, 0.01)
        val g = GrabGroups.group(xItems, streams = mapOf(xItems[0].url to master)).single()
        assertEquals(listOf("2160p", "1080p", "270p", "Sound only"), g.choices.map { it.label })
        assertEquals(listOf("4K · MP4", "Full HD · MP4", "MP4", "M4A"), g.choices.map { it.detail })
        val best = g.choice(null)
        assertEquals("the best unless you pick another", "2160p", best.label)
        // The picture and the sound come separately here: the engine joins them, or the video would be silent.
        assertEquals(GrabRoute.ENGINE, best.route)
        assertEquals("v:2160", best.spec)
        assertEquals(xItems[0].url, best.url)
        assertEquals("average rate × length", 14_000_000L / 8 * 10, best.bytes)
        assertEquals("a:m4a", g.choices.last().spec)
        assertEquals("4 qualities", GrabGroups.countLabel(g))
        assertEquals("a pick survives", "1080p", g.choice(g.choices[1].id).label)
        assertEquals("a pick that's gone falls back to the best", best, g.choice("gone"))
    }

    @Test fun differentPostsStayApart() {
        val other = "https://video.twimg.com/ext_tw_video/1999999999999999999/pu"
        val g = GrabGroups.group(xItems + stream("$other/pl/abc123abc123abc1.m3u8") + video("$other/vid/avc1/1280x720/zzz.mp4?tag=12") + video("$other/vid/avc1/480x270/yyy.mp4?tag=12"))
        assertEquals(2, g.size)
        // Whole MP4s of a post are its qualities.
        assertEquals(listOf("Best available", "720p", "270p"), g[1].choices.map { it.label })
        assertEquals(GrabRoute.FILE, g[1].choices[1].route)
    }

    @Test fun anyStreamsMainPlaylistGathersItsQualitiesWhateverTheirNames() {
        val main = stream("https://a.example/v/9f/main-aa11.m3u8?token=1")
        val hi = stream("https://b.example/q/71c2.m3u8?k=2")
        val lo = stream("https://b.example/z/99d3.m3u8?k=2")
        val piece = video("https://b.example/z/header.mp4")
        val other = video("https://b.example/z/another-film.mp4")
        val items = listOf(main, hi, lo, piece, other)
        assertEquals("nothing in the addresses says so", 5, GrabGroups.group(items).size)
        val text = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=900000,RESOLUTION=640x360,FRAME-RATE=25\nhttps://b.example/z/99d3.m3u8?k=2\n" +
            "#EXT-X-STREAM-INF:BANDWIDTH=4000000,RESOLUTION=1280x720,FRAME-RATE=59.94\nhttps://b.example/q/71c2.m3u8?k=2\n"
        val detail = GrabStreams.media("#EXTM3U\n#EXT-X-MAP:URI=\"header.mp4\"\n#EXTINF:8,\ns1.m4s\n#EXT-X-ENDLIST\n", lo.url)
        val g = GrabGroups.group(items, streams = mapOf(main.url to GrabStreams.master(text, main.url, null), lo.url to detail))
        assertEquals(listOf(main.url, other.url), g.map { it.best.url })
        assertEquals(listOf("720p", "360p"), g[0].choices.map { it.label })
        assertEquals("HD · 60 FPS", g[0].choices[0].detail)
        // Picture and sound together: that quality's own playlist is saved as before.
        assertEquals(GrabRoute.STREAM, g[0].choices[0].route)
        assertEquals(hi.url, g[0].choices[0].url)
    }

    @Test fun headersAndPiecesNeverShow() {
        val film = video("https://m.example/film.mp4")
        val header = video("https://m.example/x/7a.mp4")
        val sizes = mapOf(film.url to 80_000_000L, header.url to 826L)
        assertEquals(listOf(film.url), GrabGroups.group(listOf(film, header), sizes).map { it.best.url })
        assertTrue(GrabStreams.isPieceName("https://m.example/hls/seg-12-v1-a1.mp4"))
        assertTrue(GrabStreams.isPieceName("https://m.example/hls/init-stream0.mp4"))
        assertFalse(GrabStreams.isPieceName("https://m.example/segment-of-a-lecture.mp4"))
        assertFalse(GrabStreams.isPieceName("https://m.example/movie-part-1.mp4"))
        // What the page itself offers is always shown.
        assertEquals(1, GrabGroups.group(listOf(GrabItem(header.url, GrabKind.VIDEO)), sizes).size)
        assertTrue(GrabStreams.isPieceAddress("https://video.twimg.com/ext_tw_video/1999999999999999999/pu/vid/avc1/0/3000/1280x720/a.mp4"))
        assertFalse(GrabStreams.isPieceAddress("https://video.twimg.com/ext_tw_video/1999999999999999999/pu/vid/avc1/1280x720/a.mp4"))
    }

    @Test fun redditsSilentFilesAreNotOfferedBesideItsStream() {
        val id = "https://v.redd.it/8xk2m1q0z9ab1"
        val items = listOf(video("$id/DASH_720.mp4?source=fallback"), video("$id/DASH_1080.mp4"), video("$id/DASH_AUDIO_128.mp4"),
            GrabItem("$id/DASHPlaylist.mpd?a=1", GrabKind.STREAM, fromNetwork = true, dash = true))
        val before = GrabGroups.group(items).single()
        assertEquals(listOf("Best available"), before.choices.map { it.label })
        assertEquals(GrabRoute.ENGINE, before.choices[0].route)
        val mpd = """<MPD mediaPresentationDuration="PT1M4.5S"><Period><AdaptationSet contentType="video" mimeType="video/mp4">
            <Representation id="1" bandwidth="2400000" width="1280" height="720" frameRate="30"/><Representation id="2" bandwidth="4800000" width="1920" height="1080" frameRate="30000/1001"/>
            </AdaptationSet><AdaptationSet contentType="audio" mimeType="audio/mp4"><Representation id="3" bandwidth="128000"/></AdaptationSet></Period></MPD>"""
        val info = GrabStreams.dash(mpd)
        assertEquals(64.5, info.seconds, 0.01)
        val g = GrabGroups.group(items, streams = mapOf(items[3].url to info)).single()
        assertEquals(listOf("1080p", "720p", "Sound only"), g.choices.map { it.label })
        assertEquals("v:1080", g.choices[0].spec)
        // Without the stream, the silent picture is all there is: said so.
        val alone = GrabGroups.group(items.take(3)).single()
        assertEquals(listOf("1080p", "720p"), alone.choices.map { it.label })
        assertTrue(alone.choices.all { "no sound" in it.detail })
    }

    @Test fun instagramSaysWhichFilesAreOneVideo() {
        fun efg(json: String) = java.net.URLEncoder.encode(java.util.Base64.getEncoder().encodeToString(json.toByteArray()), "UTF-8")
        fun ig(name: String, tag: String, id: String) = video("https://scontent-bom1-1.cdninstagram.com/o1/v/t16/f2/m86/$name.mp4?efg=" +
            efg("""{"vencode_tag":"$tag","xpv_asset_id":$id,"duration_s":21}""") + "&_nc_ht=x&oh=1&oe=2")
        val g = GrabGroups.group(listOf(
            ig("AQOne", "xpv_progressive.INSTAGRAM.CLIPS.C3.720.dash_baseline_1_v1", "17900000000000001"),
            ig("AQTwo", "dash_vp9-basic-gen2_1080p", "17900000000000001"),
            ig("AQThree", "dash_ln_heaac_vbr3_audio", "17900000000000001"),
            ig("AQFour", "xpv_progressive.INSTAGRAM.CLIPS.C3.720.dash_baseline_1_v1", "17900000000000002"),
        ))
        assertEquals(2, g.size)
        assertEquals("the one with its sound", listOf("720p"), g[0].choices.map { it.label })
        assertNull(GrabIdentity.known("https://scontent.cdninstagram.com/v/x.mp4?efg=%%%"))
        assertNotNull(GrabIdentity.known(g[0].best.url))
    }

    @Test fun uprightVideosAreNamedByTheirShortSide() {
        val g = GrabGroups.group(listOf(GrabItem("https://s.example/reel.mp4", GrabKind.VIDEO, 1080, 1920))).single()
        assertEquals("1080p", g.choices.single().label)
        assertEquals(1080, GrabGroups.heightOf("https://s.example/v/1080x1920/reel.mp4"))
        assertEquals("v:720", GrabChoices.of(GrabKind.STREAM, listOf(stream("https://s.example/m.m3u8")),
            mapOf("https://s.example/m.m3u8" to StreamInfo(listOf(StreamQuality("https://s.example/a.m3u8", 720, 1280, separateAudio = true)), seconds = 4.0)))[0].spec)
    }

    @Test fun picturesListEachSizeOnce() {
        val urls = listOf("https://p.example/a/beach-300x200.jpg", "https://p.example/a/beach-1024x683.jpg", "https://p.example/a/beach.jpg", "https://p.example/a/beach-1024x683.webp")
        val items = urls.map { GrabItem(it, GrabKind.IMAGE) }
        val g = GrabGroups.group(items, dims = mapOf(urls[2] to (4000 to 2667), urls[1] to (1024 to 683), urls[3] to (1024 to 683), urls[0] to (300 to 200))).single()
        assertEquals(listOf("4000 × 2667", "1024 × 683", "1024 × 683", "300 × 200"), g.choices.map { it.label })
        assertEquals(listOf("JPG", "JPG", "WEBP", "JPG"), g.choices.map { it.detail })
        assertEquals("Original", GrabGroups.group(items).single().choices.first().label)
        assertEquals("4 sizes", GrabGroups.countLabel(g))
    }

    @Test fun aBookInThreeFormatsIsOneBook() {
        val g = GrabGroups.group(listOf(
            file("https://b.example/files/Gita.epub"), file("https://b.example/files/Gita.pdf"), file("https://b.example/files/Gita.docx"),
            file("https://b.example/files/Notes.pdf"), file("https://b.example/src/app-1.0.zip"), file("https://b.example/src/app-1.0.tar.gz"),
            file("https://b.example/apk/app-1.0.apk"),
        ))
        assertEquals(listOf(listOf("PDF", "EPUB", "DOCX"), listOf("PDF"), listOf("ZIP", "GZ"), listOf("APK")), g.map { it.choices.map { c -> c.label } })
        assertEquals("3 formats", GrabGroups.countLabel(g[0]))
        // Buttons that ask for the same book converted ("?convertedTo=pdf").
        fun button(q: String, f: String) = GrabItem("https://l.example/dl/x1$q", GrabKind.FILE, format = f)
        assertEquals(1, GrabGroups.group(listOf(button("", "epub"), button("?convertedTo=pdf", "pdf"), button("?convertedTo=mobi", "mobi"))).size)
        assertEquals(2, GrabGroups.group(listOf(button("?id=1&format=pdf", "pdf"), button("?id=2&format=pdf", "pdf"))).size)
    }

    @Test fun theSameFileOnTwoServersShowsOnce() {
        val a = file("https://one.example/get/Report.pdf")
        val b = file("https://two.example/mirror/Report.pdf")
        assertEquals(2, GrabGroups.group(listOf(a, b)).size)
        assertEquals(1, GrabGroups.group(listOf(a, b), mapOf(a.url to 5_120L, b.url to 5_120L)).single().choices.size)
        assertEquals("another size is another file", 2, GrabGroups.group(listOf(a, b), mapOf(a.url to 5_120L, b.url to 9_000L)).size)
    }

    @Test fun songsGoByBitrateAndLosslessFirst() {
        fun song(u: String) = GrabItem("https://m.example/$u", GrabKind.AUDIO)
        val g = GrabGroups.group(listOf(song("raga-128k.mp3"), song("raga-320k.mp3"), song("raga.flac"))).single()
        assertEquals(listOf("FLAC", "320 kbps", "128 kbps"), g.choices.map { it.label })
        assertEquals("3 versions", GrabGroups.countLabel(g))
    }

    @Test fun aGroupKeepsItsNameWhilePlaylistsArrive() {
        val before = GrabGroups.group(xItems).single()
        val master = GrabStreams.master(xMaster, xItems[0].url, null)
        val after = GrabGroups.group(xItems, streams = mapOf(xItems[0].url to master)).single()
        assertEquals(before.key, after.key)
        assertTrue("sizes wait for the length", after.choices.all { it.bytes == -1L })
    }

    @Test fun machineNamesGiveWayToTheTitle() {
        fun name(u: String) = Grabber.fileName(GrabItem(u, GrabKind.VIDEO, label = "Coast walk"), "Page", 0)
        assertEquals("Coast walk.mp4", name("https://m.example/v/gtSaDNocHw1J5g6T.mp4"))
        assertEquals("Coast walk.mp4", name("https://m.example/v/XHlliVD-7LYzEMOB.mp4"))
        assertEquals("Coast walk.webm", name("https://m.example/v/8f14e45fceea167a5a36dedd4bea2543.webm"))
        for (kept in listOf("River-1080p.mp4", "VID_20240101_123456.mp4", "MyHolidayVideo2024Final.mp4", "S01E02.mp4", "big_buck_bunny_720p_h264.mp4"))
            assertEquals(kept, name("https://m.example/v/$kept"))
    }

    @Test fun disguisedNamesAreShownAsTheyAre() {
        fun clean(n: String) = app.cookies.browser.downloads.ContentDisposition.sanitize(n)
        // Drawn right to left from the hidden mark on, this read "invoicekpa.pdf".
        assertEquals("invoicefdp.apk", clean("invoice\u202Efdp.apk"))
        assertEquals("photo.jpg", clean("photo\u200B\u2066.jpg\u2069"))
        assertEquals("\u0915\u094D\u200D\u0937.pdf", clean("\u0915\u094D\u200D\u0937.pdf"))
        val long = clean("a".repeat(400) + ".apk")!!
        assertEquals("the end says what it is", 180, long.length)
        assertTrue(long.endsWith(".apk"))
        assertNull(clean("\u202E \u200B"))
    }

    @Test fun formatsOfOneVideoWithoutAQualityAreBothOffered() {
        val mp4 = GrabItem("https://site.test/clip.mp4", GrabKind.VIDEO)
        val webm = GrabItem("https://site.test/clip.webm", GrabKind.VIDEO)
        val g = GrabGroups.group(listOf(mp4, webm), emptyMap(), emptyMap()).single()
        assertEquals(listOf("MP4", "WEBM"), g.choices.map { it.label }.sorted())
        assertEquals("2 formats", GrabGroups.countLabel(g))
        // On its own it's simply the original.
        assertEquals("Original", GrabGroups.group(listOf(mp4), emptyMap(), emptyMap()).single().choices.single().label)
    }

    @Test fun theSitesOwnIconIsNotAPictureToGrab() {
        for (u in listOf("https://x.com/favicon.ico", "https://x.com/apple-touch-icon-152x152.png?v=2", "https://x.com/a/logo.ico"))
            assertTrue(u, Grabber.isSmall(GrabItem(u, GrabKind.IMAGE), null))
        assertFalse(Grabber.isSmall(GrabItem("https://x.com/photos/icon-of-an-age.jpg", GrabKind.IMAGE), null))
    }
}
