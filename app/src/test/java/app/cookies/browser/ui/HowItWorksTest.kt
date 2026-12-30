package app.cookies.browser.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Looper
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import app.cookies.browser.BrowserController
import app.cookies.browser.CookiesApp
import app.cookies.browser.MainActivity
import app.cookies.browser.R
import app.cookies.browser.Sheet
import app.cookies.browser.browser.CookiesWebViewClient
import app.cookies.browser.downloads.SiteEngine
import app.cookies.browser.downloads.SiteInfo
import app.cookies.browser.downloads.SiteReads
import app.cookies.browser.grabber.GrabNet
import app.cookies.browser.data.ThemeMode
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

/**
 * The steps in the guide for Grabber, "Download from a link" and "Hide a part", taken in the real app on a page made up here. The
 * pictures of each step go to build/pictures, for the posters on the project page (tools/icons/howto.py).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h860dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HowItWorksTest {
    @get:Rule(order = 0) val noticed = Noticed()
    @get:Rule(order = 1) val compose = createEmptyComposeRule()
    private val app get() = RuntimeEnvironment.getApplication() as CookiesApp
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var ctl: BrowserController

    // ---- a small internet

    private class Answer(val type: String, val body: ByteArray, val size: Long)
    private val web = ConcurrentHashMap<String, Answer>()
    private val client = OkHttpClient.Builder().addInterceptor { chain ->
        val ask = chain.request()
        val a = web[ask.url.toString()]
        val piece = a != null && ask.header("Range") == "bytes=0-0"
        Response.Builder().request(ask).protocol(Protocol.HTTP_1_1).code(if (a == null) 404 else if (piece) 206 else 200).message("")
            .apply { if (piece) header("Content-Range", "bytes 0-0/${a!!.size}") }
            .body((if (a == null) ByteArray(0) else if (piece) a.body.copyOf(1) else a.body).toResponseBody((a?.type ?: "text/plain").toMediaType())).build()
    }.build()

    private fun put(owner: Any, name: String, value: Any) = owner.javaClass.getDeclaredField(name).apply { isAccessible = true }.set(owner, value)
    private fun art(id: Int): Bitmap = BitmapFactory.decodeResource(app.resources, id, BitmapFactory.Options().apply { inScaled = false })
    private fun serve(url: String, b: Bitmap) = ByteArrayOutputStream().let { b.compress(Bitmap.CompressFormat.JPEG, 92, it); web[url] = Answer("image/jpeg", it.toByteArray(), it.size().toLong()) }

    /** A picture for a video: a cookie on a wall of two colours. */
    private fun still(cookie: Int, from: Int, to: Int) = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888).also { b ->
        val c = Canvas(b)
        c.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 960f, 540f, from, to, Shader.TileMode.CLAMP) })
        c.drawBitmap(art(cookie), null, RectF(60f, -150f, 900f, 690f), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    @Before fun start() {
        com.kyant.backdrop.runtimeShadersDisabledForTests = true
        compose.mainClock.autoAdvance = false
        app.settings.themeMode = ThemeMode.LIGHT
        CookieIcon.Orbit.activate(app)
        put(app, "webHttp", client)
        put(app, "grabNet", GrabNet(client, directMedia = { false }))
        scenario = ActivityScenario.launch(MainActivity::class.java)
        settle()
        scenario.onActivity { a -> ctl = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }.get(a) as BrowserController }
    }

    @After fun close() { scenario.close() }

    /** Lets what goes on in the background (a picture that's read) come back to the screen. */
    private fun settle(ms: Long = 1500) = repeat((ms / 50).toInt()) {
        Thread.sleep(2)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
        compose.mainClock.advanceTimeBy(50)
        answer()
    }

    private fun tap(node: SemanticsNodeInteraction) { node.performClick(); settle() }
    private fun text(t: String, part: Boolean = false) = compose.onNodeWithText(t, substring = part)

    /** The screen, with a sheet over it if there is one, and where on it the finger goes next. */
    private fun picture(name: String, vararg taps: SemanticsNodeInteraction) {
        scenario.onActivity { a ->
            val all = a.picture().copy(Bitmap.Config.ARGB_8888, true)
            ShadowDialog.getLatestDialog()?.takeIf { it.isShowing }?.window?.decorView?.let { Canvas(all).drawBitmap(it.picture(), 0f, 0f, null) }
            File("build/pictures").mkdirs()
            File("build/pictures/$name.png").outputStream().use { all.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val at = JSONArray(taps.map { t -> t.fetchSemanticsNode().boundsInWindow.let { JSONArray(listOf(it.left, it.top, it.right, it.bottom).map { v -> v.toDouble() }) } })
        File("build/pictures/$name.json").writeText(at.toString())
    }

    // ---- the page

    private val page = "https://bakery.example/cookies"

    private fun openPage() {
        scenario.onActivity { ctl.load(ctl.current!!, page) }
        settle()
        scenario.onActivity {
            val wv = ctl.current!!.webView!!
            val client = shadowOf(wv).webViewClient as CookiesWebViewClient
            shadowOf(wv).webChromeClient?.onReceivedTitle(wv, "The perfect cookie")
            client.onPageStarted(wv, page, null); client.onPageCommitVisible(wv, page); client.onPageFinished(wv, page)
        }
        show { }
    }

    /** No web engine here: the page is painted, and shown where it would be. [over]: what's on top of it. */
    private fun show(over: Canvas.(Float) -> Unit) {
        scenario.onActivity {
            (ctl.current!!.webView!!.parent as android.widget.FrameLayout).run {
                high = height / (width / 411f)
                foreground = android.graphics.drawable.BitmapDrawable(app.resources, bakery(width, height).also { Canvas(it).over(width / 411f) })
            }
        }
        settle()
    }

    private fun font(id: Int, size: Float, colour: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = app.resources.getFont(id); textSize = size; color = colour }

    private fun bakery(w: Int, h: Int) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
        val c = Canvas(b); val k = w / 411f
        fun font(id: Int, size: Float, colour: Int): Paint = this.font(id, size * k, colour)
        c.drawColor(Color.WHITE)
        // Below the address bar.
        c.translate(0f, -72 * k)
        "Bakery   Recipes   About".let { c.drawText(it, 22 * k, 108 * k, font(R.font.inter_semibold, 15f, 0xFF1C1724.toInt())) }
        c.drawRect(0f, 130 * k, w.toFloat(), 500 * k, Paint().apply { shader = LinearGradient(0f, 130 * k, w.toFloat(), 500 * k, 0xFFFF9A5A.toInt(), 0xFFC23BD6.toInt(), Shader.TileMode.CLAMP) })
        c.drawText("The perfect cookie,", 22 * k, 180 * k, font(R.font.inter_bold, 30f, Color.WHITE))
        c.drawText("one tray at a time", 22 * k, 218 * k, font(R.font.inter_bold, 30f, Color.WHITE))
        c.drawBitmap(art(R.drawable.glaze_golden_fg), null, RectF(60 * k, 200 * k, 352 * k, 492 * k), Paint(Paint.FILTER_BITMAP_FLAG))
        listOf("Brown the butter slowly, until it smells of nuts.", "Let it cool before the sugar goes in.").forEachIndexed { i, t ->
            c.drawText(t, 22 * k, (540 + i * 26) * k, font(R.font.inter_regular, 16f, 0xFF332C3D.toInt()))
        }
        c.drawBitmap(still(R.drawable.glaze_donut_fg, 0xFF35C4B5.toInt(), 0xFF2E8FE0.toInt()), null, RectF(22 * k, 620 * k, 389 * k, 900 * k), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    /** A box at the bottom of the screen that asks for your address, as they do: [popup] is its place, in the page's own pixels. */
    private val popup get() = RectF(12f, high - 244, 399f, high - 12)
    private var high = 0f

    private fun Canvas.popup(k: Float) {
        val at = popup.let { RectF(it.left * k, it.top * k, it.right * k, it.bottom * k) }
        drawRoundRect(at, 22 * k, 22 * k, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; setShadowLayer(20 * k, 0f, 8 * k, 0x66000000) })
        drawText("Wait, don\u2019t go yet!", 34 * k, (popup.top + 44) * k, font(R.font.inter_bold, 23 * k, 0xFF1C1724.toInt()))
        drawText("Get our newsletter every day,", 34 * k, (popup.top + 76) * k, font(R.font.inter_regular, 16 * k, 0xFF332C3D.toInt()))
        drawText("and twice on Sundays.", 34 * k, (popup.top + 100) * k, font(R.font.inter_regular, 16 * k, 0xFF332C3D.toInt()))
        drawRoundRect(RectF(34 * k, (popup.top + 140) * k, 194 * k, (popup.top + 192) * k), 26 * k, 26 * k, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF7A3D.toInt() })
        drawText("Sign me up", 66 * k, (popup.top + 172) * k, font(R.font.inter_semibold, 17 * k, Color.WHITE))
    }

    /** What the script in the page puts over it while you pick (see PickScript): a veil, and a red frame around what you tapped. */
    private fun Canvas.veil() = drawColor(0x2E000000)
    private fun Canvas.frame(k: Float) {
        val at = popup.let { RectF((it.left - 3) * k, (it.top - 3) * k, (it.right + 3) * k, (it.bottom + 3) * k) }
        drawRoundRect(at, 8 * k, 8 * k, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x3DFF453A })
        at.inset(1.25f * k, 1.25f * k)
        drawRoundRect(at, 7 * k, 7 * k, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF453A.toInt(); style = Paint.Style.STROKE; strokeWidth = 2.5f * k })
    }

    /** What that script says when the app asks how things stand. */
    private var picked: (() -> String)? = null
    private fun answer() {
        val say = picked ?: return
        val wv = ctl.current?.webView ?: return
        // It has no size of its own here, and the bar goes by that.
        (wv.parent as? android.view.View)?.let { wv.right = it.width; wv.bottom = it.height; high = it.height / (it.width / 411f) }
        shadowOf(wv).run { if (lastEvaluatedJavascript?.endsWith(".state():''") == true) lastEvaluatedJavascriptCallback?.onReceiveValue(JSONObject.quote(say())) }
    }

    /** What the scan finds on it. */
    private fun found(): String {
        serve("$page/film.jpg", still(R.drawable.glaze_golden_fg, 0xFFFF9A5A.toInt(), 0xFFC23BD6.toInt()))
        serve("$page/butter.jpg", still(R.drawable.glaze_donut_fg, 0xFF35C4B5.toInt(), 0xFF2E8FE0.toInt()))
        web["$page/film/master.m3u8"] = "#EXTM3U\n${listOf(3840 to 2160, 1920 to 1080, 1280 to 720, 854 to 480).joinToString("") { (w, h) ->
            "#EXT-X-STREAM-INF:BANDWIDTH=${h * h * 2.6.toInt()},RESOLUTION=${w}x$h,CODECS=\"avc1.640028,mp4a.40.2\"\n$h.m3u8\n" }}".toByteArray().let { Answer("application/vnd.apple.mpegurl", it, it.size.toLong()) }
        for (h in listOf(2160, 1080, 720, 480)) web["$page/film/$h.m3u8"] = "#EXTM3U\n#EXT-X-TARGETDURATION:6\n${(1..32).joinToString("") { "#EXTINF:6.0,\n$h-$it.ts\n" }}#EXT-X-ENDLIST\n".toByteArray().let { Answer("application/vnd.apple.mpegurl", it, it.size.toLong()) }
        web["$page/Browning%20butter.mp4"] = Answer("video/mp4", ByteArray(1), 28_400_000)
        web["$page/Kitchen%20radio.mp3"] = Answer("audio/mpeg", ByteArray(1), 6_100_000)
        web["$page/Recipe%20card.pdf"] = Answer("application/pdf", ByteArray(1), 840_000)
        val out = JSONArray()
        fun add(url: String, kind: String, vararg more: Pair<String, Any>) { out.put(JSONObject(mapOf("u" to "$page/$url", "k" to kind) + more)) }
        add("film/master.m3u8", "video", "l" to "Baking the perfect cookie", "p" to "$page/film.jpg", "w" to 1920, "h" to 1080)
        add("Browning%20butter.mp4", "video", "l" to "Browning butter", "p" to "$page/butter.jpg", "w" to 1280, "h" to 720)
        add("Kitchen%20radio.mp3", "audio", "l" to "Kitchen radio")
        listOf(R.drawable.glaze_macaron, R.drawable.glaze_golden, R.drawable.glaze_donut, R.drawable.glaze_gingerbread, R.drawable.glaze_jamheart, R.drawable.glaze_doublechoc,
            R.drawable.biscuit_honey, R.drawable.glaze_kitty, R.drawable.glaze_easter).forEachIndexed { i, id ->
            serve("$page/tray-${i + 1}.jpg", art(id))
            add("tray-${i + 1}.jpg", "image", "l" to "Tray ${i + 1}", "w" to 1600, "h" to 1600)
        }
        add("Recipe%20card.pdf", "file", "l" to "Recipe card")
        return out.toString()
    }

    // ---- the steps

    @Test fun grabber() {
        openPage()
        tap(compose.onNode(androidx.compose.ui.test.hasContentDescription("Menu")))
        picture("howto-grabber-1", text("Grabber"))
        text("Grabber").performClick()
        settle(300)
        scenario.onActivity { shadowOf(ctl.current!!.webView!!).lastEvaluatedJavascriptCallback.onReceiveValue(JSONObject.quote(found())) }
        settle()
        repeat(40) { if (ctl.grab!!.scanning || ctl.grab!!.comparing > 0) settle(500) }
        settle()
        val film = text("Baking the perfect cookie", part = true)
        picture("howto-grabber-2", film)
        assertEquals(13, ctl.grab!!.groups().size)
        tap(film)
        text("Choose a quality").assertExists()
        tap(text("1080p"))
        picture("howto-grabber-3", text("Download 1080p"))
        tap(text("Download 1080p"))
        assertTrue(app.downloads.items.any { it.fileName.startsWith("Baking the perfect cookie") })
    }

    @Test fun downloadFromALink() {
        val link = "https://videos.example/watch/perfect-cookie"
        serve("https://videos.example/cookie.jpg", still(R.drawable.glaze_golden_fg, 0xFFFF9A5A.toInt(), 0xFFC23BD6.toInt()))
        web[link] = "<html><head><title>The perfect cookie</title></head><body><a href=\"/Recipe.pdf\">Recipe</a></body></html>".toByteArray().let { Answer("text/html", it, it.size.toLong()) }
        fun f(h: Int, bytes: Long) = """{"ext":"mp4","vcodec":"avc1","acodec":"mp4a","width":${h * 16 / 9},"height":$h,"tbr":$h,"filesize":$bytes}"""
        val info = SiteEngine.parseInfo(JSONObject("""{"title":"Baking the perfect cookie, one tray at a time","uploader":"Bakery Kitchen","duration":192,"thumbnail":"https://videos.example/cookie.jpg",
            "formats":[${f(2160, 412_000_000)},${f(1080, 96_000_000)},${f(720, 48_000_000)},${f(480, 21_000_000)}]}"""), link)
        // The engine has read it already (there's none on this computer).
        put(app.site, "ready", true)
        val read = Class.forName("app.cookies.browser.downloads.SiteEngine\$Read").getDeclaredConstructor(SiteInfo::class.java, String::class.java).apply { isAccessible = true }.newInstance(info, "{}")
        put(app.site, "reads", SiteReads<Any>(app.appScope) { read })
        app.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("", link))

        openPage()
        tap(compose.onNode(androidx.compose.ui.test.hasContentDescription("Menu")))
        picture("howto-link-1", text("Download from a link"))
        tap(text("Download from a link"))
        picture("howto-link-2", text("Paste"))
        tap(text("Paste"))
        settle(3_000)
        text("Baking the perfect cookie, one tray at a time").assertExists()
        text("Best available · 393 MB").assertIsSelected()
        picture("howto-link-3", text("Start Downloading"))
        tap(text("Start Downloading").assertIsEnabled())
        assertTrue(app.downloads.items.any { it.fileName.startsWith("Baking the perfect cookie") })
    }

    @Test fun hideAPart() {
        openPage()
        show { popup(it) }
        tap(compose.onNode(androidx.compose.ui.test.hasContentDescription("Menu")))
        picture("howto-hide-1", text("Hide a part"))
        // As the script answers in a browser with this box on a page.
        picked = { """{"t":0,"g0":0,"g1":${popup.top / high}}""" }
        tap(text("Hide a part"))
        show { popup(it); veil() }
        text("Tap what to hide").assertExists()
        // The box is tapped.
        picked = {
            """{"t":1,"g0":0,"g1":${popup.top / high},"y0":${popup.top / high},"y1":${popup.bottom / high},"peek":false,"k":"box","x":"Wait, don\u2019t go yet!","s":"div.signup","n":1,"a":0,"all":false,"up":false,"down":false}"""
        }
        show { popup(it); veil(); frame(it) }
        picture("howto-hide-2", text("Hide"))
        text("Hide").performClick()
        picked = { """{"t":2,"g0":0,"g1":1}""" }
        show { veil() }
        text("1 hidden").assertExists()
        picture("howto-hide-3", text("Done"))
        tap(text("Done"))
        show { }
        text("Done").assertDoesNotExist()
        assertTrue(app.shields.hiddenOn("bakery.example").toString(), app.shields.hiddenOn("bakery.example").any { "div.signup" in it.toString() })
        // And back again: under the shield.
        scenario.onActivity { ctl.sheet = Sheet.Shields }
        settle()
        text("Hidden by you here").assertExists()
    }
}
