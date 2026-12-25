package app.cookies.browser.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import app.cookies.browser.GrabSession
import app.cookies.browser.downloads.SiteEngine
import app.cookies.browser.grabber.GrabChoice
import app.cookies.browser.grabber.GrabItem
import app.cookies.browser.grabber.GrabKind
import app.cookies.browser.grabber.GrabNet
import app.cookies.browser.grabber.GrabRoute
import app.cookies.browser.grabber.GrabStreams
import app.cookies.browser.grabber.StreamInfo
import app.cookies.browser.grabber.StreamQuality
import app.cookies.browser.ui.theme.Cookies
import app.cookies.browser.ui.theme.CookiesTheme
import okhttp3.OkHttpClient
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The two places where a quality is chosen: "Download from a link", and a tap in the Grabber. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi", application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LinkAndQualityTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun picture(name: String) { compose.waitForIdle(); compose.activityRule.scenario.saveScreen(name) }

    // ---- Download from a link

    private var url by mutableStateOf("")
    private var facts by mutableStateOf(LinkFacts(status = "yt-dlp 2026.12.12 ready"))
    private var added = 0
    private val form = LinkForm()

    private fun linkScreen(dark: Boolean = false) = compose.setContent {
        CookiesTheme(dark = dark, reduceMotion = true) {
            Column(Modifier.fillMaxSize().background(Cookies.colors.sheet).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SheetTitle("Download from a link", "Videos, music, photos, GIFs, PDFs or other files")
                LinkAddress(url, { url = it }) { url = "https://youtu.be/abc123" }
                LinkComposer(form, facts) { added++ }
            }
        }
    }

    @Test fun everythingIsThereBeforeALinkIs() {
        linkScreen()
        for (t in listOf("Paste", "Video", "Audio", "Best available", "2160p 4K", "1080p FHD", "Advanced options", "Video · Best available · 60 FPS off", "yt-dlp 2026.12.12 ready"))
            compose.onNodeWithText(t).assertExists()
        compose.onNodeWithText("Best available").assertIsSelected()
        compose.onNodeWithText("Add to queue").assertIsNotEnabled()
        picture("link-empty")
        compose.onNodeWithText("Paste").performClick()
        assertEquals("https://youtu.be/abc123", url)
        facts = facts.copy(canAdd = true)
        compose.onNodeWithText("Add to queue").assertIsEnabled().performClick()
        assertEquals(1, added)
        compose.onNodeWithContentDescription("Clear the link").performClick()
        compose.onNodeWithText("Paste").assertExists()
    }

    @Test fun whatTheLinkSaysFillsIn() {
        fun f(h: Int, bytes: Long) = """{"ext":"mp4","vcodec":"avc1","acodec":"mp4a","width":${h * 16 / 9},"height":$h,"tbr":$h,"filesize":$bytes}"""
        val info = SiteEngine.parseInfo(JSONObject("""{"title":"Morning raga at the ghats","extractor_key":"Youtube","uploader":"River Sessions","duration":754,
            "formats":[${f(1080, 182_000_000)},${f(720, 96_000_000)},${f(480, 41_000_000)},${f(360, 22_000_000)}]}"""), "https://youtu.be/abc123")
        url = "https://youtu.be/abc123"
        facts = LinkFacts(info, status = "yt-dlp 2026.12.12 ready", canAdd = true, inList = true)
        linkScreen(dark = true)
        compose.onNodeWithText("Morning raga at the ghats").assertExists()
        assertTrue("only what it has", compose.onAllNodesWithText("2160p 4K").fetchSemanticsNodes().isEmpty())
        compose.onNodeWithText("720p HD", substring = true).performScrollTo().performClick()
        assertEquals("v:720", form.spec)
        compose.onNodeWithText("Video · 720p · 60 FPS off").assertExists()
        compose.onNodeWithText("Whole playlist").performClick()
        assertTrue(form.playlist)
        picture("link-found")
        compose.onNodeWithText("Audio").performClick()
        compose.onNodeWithText("256 kbps").performClick()
        compose.onNodeWithText("Audio · MP3 · 256 kbps").assertExists()
        compose.onNodeWithText("WAV").performClick()
        assertTrue(compose.onAllNodesWithText("256 kbps").fetchSemanticsNodes().isEmpty())
    }

    @Test fun advancedOptionsOpenAndReadBack() {
        linkScreen()
        compose.onNodeWithText("Advanced options").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Prefer 60 FPS").performScrollTo().performClick()
        compose.onNodeWithText("Download subtitles").performScrollTo().performClick()
        compose.onNodeWithText("Cut out sponsor segments").performScrollTo().performClick()
        compose.onNodeWithText("Intros").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Start").performScrollTo().performTextInput("0:30")
        compose.waitForIdle()
        assertEquals(setOf("sponsor", "selfpromo", "interaction", "intro"), form.options.skip)
        assertEquals("0:30", form.options.start)
        assertTrue(form.options.prefer60 && form.options.subtitles)
        compose.onNodeWithText("Subtitles · Trimmed · Segments cut out").assertExists()
        compose.onNodeWithText("Prefer 60 FPS").performScrollTo()
        picture("link-advanced")
        compose.onNodeWithText("Add a header").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Header 1").performScrollTo().performTextInput("Cookie")
        compose.onNodeWithContentDescription("Value 1").performTextInput("a=b")
        assertEquals("Cookie is set by Cookies and can't be changed here", form.problem(false))
    }

    // ---- Grabber

    private val post = "https://video.twimg.com/amplify_video/2003456789012345678"
    private val downloads = ArrayList<GrabChoice>()
    private val session = GrabSession(1, "https://x.com/dhruv/status/1", "Dhruv on X: coming soon")

    private fun grabber(dark: Boolean = false) {
        val main = GrabItem("$post/pl/Fh3kd92KsLq0aZpT.m3u8", GrabKind.STREAM, label = "Dhruv on X coming soon", fromNetwork = true)
        val names = listOf("3840x2160/gtSaDNocHw1J5g6T", "1920x1080/XHlliVD-7LYzEMOB", "480x270/Zq81mmLp0sQe72Tb")
        val found = listOf(main) + names.map { GrabItem("$post/pl/avc1/$it.m3u8", GrabKind.STREAM, label = main.label, fromNetwork = true) } +
            names.map { GrabItem("$post/vid/avc1/0/0/$it.mp4", GrabKind.VIDEO, label = main.label, fromNetwork = true) } +
            GrabItem("https://x.com/files/Schedule.pdf", GrabKind.FILE) + GrabItem("https://x.com/files/Schedule.docx", GrabKind.FILE)
        session.replaceResults(found)
        session.scanning = false
        found.forEach { session.sizes[it.url] = if (it.kind == GrabKind.FILE) 220_000L else 826L }
        session.streams[main.url] = StreamInfo(
            listOf(14_000_000L, 5_000_000L, 180_000L).zip(listOf(3840 to 2160, 1920 to 1080, 480 to 270)) { rate, (w, h) -> StreamQuality("$post/pl/avc1/x.m3u8", w, h, bitrate = rate, separateAudio = true) },
            children = names.mapTo(HashSet()) { GrabStreams.address("$post/pl/avc1/$it.m3u8") }, seconds = 9.8,
        )
        val net = GrabNet(OkHttpClient(), directMedia = { false })
        compose.setContent {
            CookiesTheme(dark = dark, reduceMotion = true) {
                GrabberContent(session, net, "UA", GrabActions({}, {}, {}, {}, { downloads += it }))
            }
        }
        compose.waitForIdle()
    }

    @Test fun aTapAsksWhichQualityAndTheBestIsReady() {
        grabber()
        assertEquals("one video, one document", 2, session.groups().size)
        compose.onNodeWithText("Best · 2160p · 4 qualities").assertExists()
        picture("grabber-grouped")
        compose.onNodeWithText("Dhruv on X coming soon", substring = true).performClick()
        compose.waitForIdle()
        for (t in listOf("Choose a quality", "2160p", "1080p", "270p", "Sound only")) compose.onNodeWithText(t).assertExists()
        // Nothing picked: the best.
        compose.onNodeWithText("Download 2160p").performClick()
        compose.waitForIdle()
        assertEquals("v:2160", downloads.single().spec)
        assertEquals(GrabRoute.ENGINE, downloads.single().route)
        assertTrue("nothing left selected", session.selected.isEmpty())
        // Another one, this time.
        compose.onNodeWithText("Dhruv on X coming soon", substring = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("1080p").performClick()
        compose.onNodeWithText("Download 1080p").performClick()
        compose.waitForIdle()
        assertEquals("v:1080", downloads.last().spec)
        compose.onNodeWithText("1080p · 4 qualities").assertExists()
    }

    @Test fun filesAskForTheirFormatToo() {
        grabber()
        compose.onNodeWithText("Best · PDF · 2 formats").assertExists()
        compose.onNodeWithText("Schedule", substring = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Choose a format").assertExists()
        compose.onNodeWithText("DOCX").performClick()
        compose.onNodeWithText("Download DOCX").performClick()
        compose.waitForIdle()
        assertEquals("https://x.com/files/Schedule.docx", downloads.single().url)
    }

    @Test fun selectingSeveralStillTakesOneTapEach() {
        grabber()
        compose.onAllNodesWithContentDescriptionSelect()[0].performClick()
        compose.waitForIdle()
        assertEquals(1, session.selectedChoices().size)
        // While selecting, a tap on a row selects it instead of asking.
        compose.onNodeWithText("Schedule", substring = true).performClick()
        compose.waitForIdle()
        assertEquals(listOf("v:2160", null), session.selectedChoices().map { it.spec })
        compose.onNodeWithText("2 selected").assertExists()
        // The badge itself still opens the qualities, also then.
        compose.onNodeWithText("Best · PDF · 2 formats").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Choose a format").assertExists()
        assertEquals(2, session.selectedChoices().size)
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithContentDescriptionSelect() =
        onAllNodes(androidx.compose.ui.test.hasContentDescription("Select", substring = false))

    @Test fun theQualityListForAPerson() {
        val main = GrabItem("$post/pl/Fh3kd92KsLq0aZpT.m3u8", GrabKind.STREAM, label = "Dhruv on X coming soon", fromNetwork = true)
        session.replaceResults(listOf(main))
        session.streams[main.url] = StreamInfo(
            listOf(14_000_000L to (3840 to 2160), 5_000_000L to (1920 to 1080), 2_000_000L to (1280 to 720), 180_000L to (480 to 270)).map { (r, s) -> StreamQuality("x", s.first, s.second, bitrate = r, separateAudio = true) },
            seconds = 9.8,
        )
        compose.setContent {
            CookiesTheme(dark = false, reduceMotion = true) {
                Column(Modifier.fillMaxSize().background(Cookies.colors.sheet)) {
                    QualityChoices(session, session.groups().single(), GrabNet(OkHttpClient(), directMedia = { false }), "UA", GrabActions({}, {}, {}, {}), {})
                }
            }
        }
        picture("grabber-quality")
        compose.onNodeWithText("Download 2160p").assertExists()
    }
}
