package app.cookies.browser

import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.net.Uri
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.cookies.browser.browser.BrowserTab
import app.cookies.browser.browser.UrlUtils
import app.cookies.browser.reader.Article
import app.cookies.browser.reader.ReadAloud
import app.cookies.browser.reader.ReaderScript
import app.cookies.browser.shields.PickScript
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.json.JSONTokener
import kotlin.coroutines.resume

/** What can be done with the page you're on, besides browsing it: read it, have it read out, translate it, hide something on it. */
class PageTools(private val controller: BrowserController) {
    private val scope: CoroutineScope get() = controller.app.appScope
    private val settings get() = controller.settings
    private fun asset(name: String) = controller.app.assets.open("reader/$name").bufferedReader().use { it.readText() }

    /** Runs [script] on the page and gives what it answers: a text, or null. */
    private suspend fun ask(wv: WebView, script: String): String? = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { waiting ->
            runCatching { wv.evaluateJavascript(script) { if (waiting.isActive) waiting.resume(runCatching { JSONTokener(it).nextValue() as? String }.getOrNull()) } }
                .onFailure { if (waiting.isActive) waiting.resume(null) }
        }
    }

    // ---------------------------------------------------------------- the reading view

    var article by mutableStateOf<Article?>(null); private set
    val voice by lazy { ReadAloud(controller.app).also { it.problem = { said -> controller.showMessage(said) } } }
    private val readerable by lazy { ReaderScript.looks(asset("readerable.js")) }

    /** A page has loaded: whether the address bar offers the reading view. */
    fun look(tab: BrowserTab) {
        val wv = tab.webView ?: return
        val url = tab.url
        if (!url.startsWith("http") || controller.safety.isProtected(tab.pageHost) || !wv.settings.javaScriptEnabled || UrlUtils.isFrontPage(url)) { tab.readable = false; return }
        runCatching { wv.evaluateJavascript(readerable) { if (tab.webView === wv && tab.url == url) tab.readable = it == "true" } }
    }

    fun openReader() {
        val tab = controller.current ?: return
        val wv = tab.webView ?: return
        if (controller.safety.isProtected(tab.pageHost)) { controller.showMessage("Nothing of Cookies runs on this site\u2019s pages"); return }
        val url = tab.url
        scope.launch {
            val script = withContext(Dispatchers.IO) { ReaderScript.read(asset("readability.js")) }
            val found = ask(wv, script)?.let { withContext(Dispatchers.Default) { Article.parse(it, url) } }
            if (controller.current !== tab || tab.url != url) return@launch
            if (found == null) { controller.showMessage("There\u2019s no article on this page"); return@launch }
            show(found)
        }
    }

    internal fun show(found: Article) {
        article = found
        controller.open(Screen.READER)
    }

    /** The reading view has gone, or the page under it has. */
    fun leaveReader() {
        if (article == null) return
        article = null
        voice.close()
    }

    /** Reads from the piece numbered [from] (as [Article.pieces] counts them) on. */
    fun listen(from: Int) {
        val a = article ?: return
        // The headline first, unless you begin somewhere in the text.
        val texts = listOf(a.title) + a.pieces.map { it.spoken }
        voice.start(texts, a.language, if (from <= 0) 0 else from + 1)
    }

    // ---------------------------------------------------------------- hiding something

    /** What's framed on the page now. [top] and [bottom]: where, as parts of the page's height on screen; both below 0 while it's previewed. */
    data class Pick(
        val turn: Int, val kind: String, val words: String, val selector: String, val count: Int, val alike: Int, val all: Boolean, val wider: Boolean, val narrower: Boolean,
        val top: Float = -1f, val bottom: Float = -1f, val previewed: Boolean = false,
    )
    /** The page on the screen, in pixels of the window, and what stays at its top and bottom while it scrolls, as parts of its height. */
    data class Place(val top: Int, val height: Int, val stuckTop: Float, val stuckBottom: Float)

    /** Something is being picked on this tab's page. */
    var picking by mutableStateOf<BrowserTab?>(null); private set
    var pick by mutableStateOf<Pick?>(null); private set
    var place by mutableStateOf<Place?>(null); private set
    /** What was hidden since the pane went up, for Undo. */
    var hidden by mutableStateOf<List<String>>(emptyList()); private set
    private var pickJob: Job? = null
    private val pane get() = controller.shields.bridgeName + "_p"

    /** Whether parts of [tab]'s page can be hidden: not where nothing of Cookies runs. */
    fun canPick(tab: BrowserTab?): Boolean = tab?.webView != null && !tab.showingHome && tab.error == null && controller.current === tab && !controller.safety.isProtected(tab.pageHost)

    /** [atFinger]: with what was last touched on the page framed at once. [then]: once the page has been told. */
    fun startPicking(atFinger: Boolean = false, then: () -> Unit = {}) {
        val tab = controller.current ?: return then()
        val wv = tab.webView ?: return then()
        if (controller.safety.isProtected(tab.pageHost)) { controller.showMessage("Nothing of Cookies runs on this site\u2019s pages"); return then() }
        if (!controller.shields.isOn(tab.pageHost)) { controller.showMessage("Shields are off for this site, so nothing stays hidden", "Shields") { controller.sheet = Sheet.Shields }; return then() }
        stopPicking()
        tab.barHidden = false
        picking = tab
        hidden = emptyList()
        val url = tab.url
        val at = if (atFinger && wv.width > 0) "${tab.touchX},${tab.touchY},${wv.width}" else null
        runCatching { wv.evaluateJavascript(PickScript.start(pane, at)) { then() } }.onFailure { then() }
        pickJob = scope.launch(Dispatchers.Main) {
            // Asked a few times a second how things stand: what the page says itself could be anything.
            while (picking === tab) {
                if (tab.webView !== wv || tab.url != url || controller.current !== tab || tab.showingHome) { stopPicking(); break }
                // A page busy with itself answers late: the bar with the way out is there all the same.
                val said = withTimeoutOrNull(500) { ask(wv, "window[${JSONObject.quote(pane)}]?window[${JSONObject.quote(pane)}].state():''") }?.let { runCatching { JSONObject(it) }.getOrNull() }
                pick = said?.let(::readPick)
                val at0 = IntArray(2).also { wv.getLocationInWindow(it) }
                place = Place(at0[1], wv.height, said?.part("g0") ?: 0f, said?.part("g1") ?: 1f)
                delay(160)
            }
        }
    }

    private fun JSONObject.part(name: String): Float? = optDouble(name).toFloat().takeIf { it.isFinite() }

    private fun readPick(o: JSONObject): Pick? {
        val s = o.optString("s")
        if (!isSelector(s)) return null
        return Pick(
            o.optInt("t"), o.optString("k"), o.optString("x"), s, o.optInt("n"), o.optInt("a"), o.optBoolean("all"), o.optBoolean("up"), o.optBoolean("down"),
            o.part("y0") ?: -1f, o.part("y1") ?: -1f, o.optBoolean("peek"),
        )
    }

    private fun tell(what: String) {
        runCatching { picking?.webView?.evaluateJavascript("window[${JSONObject.quote(pane)}]&&window[${JSONObject.quote(pane)}].$what", null) }
    }
    fun wider() = tell("wider()")
    fun narrower() = tell("narrower()")
    fun every(on: Boolean) = tell("every($on)")
    /** The page without it, as it will be, before you decide. */
    fun preview(on: Boolean) = tell("peek($on)")

    fun hidePicked() {
        val tab = picking ?: return
        val p = pick ?: return
        tell("hide()")
        // A private tab leaves nothing behind, so not this either.
        if (tab.isPrivate) { if (hidden.isEmpty()) controller.showMessage("Hidden until this page loads again. Private tabs keep nothing") }
        else controller.shields.hideOn(tab.pageHost, p.selector, nameOf(p.kind, p.words))
        hidden = hidden + p.selector
        pick = null
    }

    fun undoHidden() {
        val tab = picking ?: return
        val s = hidden.lastOrNull() ?: return
        tell("back()")
        if (!tab.isPrivate) controller.shields.showAgainOn(tab.pageHost, s)
        hidden = hidden.dropLast(1)
    }

    fun stopPicking() {
        pickJob?.cancel()
        if (picking != null) tell("stop()")
        picking = null
        pick = null
        place = null
    }

    // ---------------------------------------------------------------- translating

    /** Opens the page as Google Translate gives it, in [language] ("hi"). */
    fun translate(language: String) {
        val tab = controller.current ?: return
        settings.translateTo = language
        val to = Translate.address(Translate.original(tab.url) ?: tab.url, language) ?: run { controller.showMessage("This page can\u2019t be translated"); return }
        controller.load(tab, to)
    }

    fun showOriginal() {
        val tab = controller.current ?: return
        Translate.original(tab.url)?.let { controller.load(tab, it) }
    }

    // ---------------------------------------------------------------- the phone's home screen

    fun addToHomeScreen() {
        val tab = controller.current ?: return
        val url = tab.url
        if (!url.startsWith("http")) return
        val manager = controller.app.getSystemService(ShortcutManager::class.java)
        if (manager?.isRequestPinShortcutSupported != true) { controller.showMessage("Your home screen doesn\u2019t take shortcuts"); return }
        val name = tab.title.ifBlank { UrlUtils.displayHost(url) }
        val open = Intent(Intent.ACTION_VIEW, Uri.parse(url)).setClass(controller.app, MainActivity::class.java)
        val info = ShortcutInfo.Builder(controller.app, "page-" + Integer.toHexString(url.hashCode()))
            .setShortLabel(name.take(24)).setLongLabel(name.take(60)).setIntent(open)
            .setIcon(Icon.createWithAdaptiveBitmap(shortcutPicture(tab.favicon, UrlUtils.displayHost(url)))).build()
        runCatching { manager.requestPinShortcut(info, null) }.onFailure { controller.showMessage("Your home screen doesn\u2019t take shortcuts") }
    }

    companion object {
        /** A picked selector goes into a rule of its own line: nothing that could end the rule and begin another. */
        internal fun isSelector(s: String): Boolean = s.length in 2..500 && s.none { it == '\n' || it == '\r' || it == '{' || it == '}' } && "##" !in s && "#@#" !in s

        /** What a picked part is called in the list of hidden ones. */
        internal fun nameOf(kind: String, words: String): String {
            val name = when (kind) { "picture" -> "Picture"; "video" -> "Video"; "frame" -> "Box from another site"; else -> "" }
            val said = words.trim().take(60)
            return when { said.isEmpty() -> name.ifEmpty { "Part of the page" }; name.isEmpty() -> said; else -> "$name: $said" }
        }

        /** The site's own picture on white, or its first letter, as large as home screens want it. */
        internal fun shortcutPicture(favicon: Bitmap?, host: String): Bitmap {
            val size = 432
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(out)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
            if (favicon != null && favicon.width >= 32) {
                c.drawColor(android.graphics.Color.WHITE)
                // Home screens show the middle two thirds.
                val side = size * 0.42f
                val from = (size - side) / 2f
                c.drawBitmap(favicon, null, android.graphics.RectF(from, from, from + side, from + side), paint)
            } else {
                c.drawColor(android.graphics.Color.HSVToColor(floatArrayOf((host.hashCode() and 0xffff) % 360f, 0.55f, 0.62f)))
                paint.color = android.graphics.Color.WHITE
                paint.textAlign = android.graphics.Paint.Align.CENTER
                paint.textSize = size * 0.32f
                paint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
                val letter = host.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
                c.drawText(letter, size / 2f, size / 2f - (paint.ascent() + paint.descent()) / 2f, paint)
            }
            return out
        }
    }
}

/** Google Translate's own way of showing a whole site in another language: under an address of its own, made from the site's. */
object Translate {
    private const val HOME = ".translate.goog"

    /** What it can put pages into, the most spoken first. */
    val LANGUAGES = listOf(
        "en", "hi", "es", "fr", "ar", "bn", "pt", "ru", "ur", "id", "de", "ja", "mr", "te", "tr", "ta", "zh-CN", "zh-TW", "vi", "ko", "it", "gu", "th", "kn", "ml", "or", "pa", "as",
        "pl", "uk", "ro", "nl", "el", "hu", "cs", "sv", "da", "fi", "no", "he", "fa", "ne", "si", "my", "km", "ms", "tl", "sw", "am", "bg", "hr", "sr", "sk", "sl", "lt", "lv", "et", "ka", "hy", "az", "kk", "uz",
    )

    /** "हिन्दी" and "Hindi": a language by its own name and by the phone's. */
    fun names(code: String, phone: java.util.Locale = java.util.Locale.getDefault()): Pair<String, String> {
        val l = java.util.Locale.forLanguageTag(when (code) { "zh-CN" -> "zh-Hans"; "zh-TW" -> "zh-Hant"; "no" -> "nb"; "tl" -> "fil"; else -> code })
        fun String.big() = replaceFirstChar { it.titlecase(l) }
        return if (code.startsWith("zh")) (if (code == "zh-CN") "简体中文" to "Chinese (simplified)" else "繁體中文" to "Chinese (traditional)")
        else l.getDisplayLanguage(l).big() to l.getDisplayLanguage(phone).replaceFirstChar { it.titlecase(phone) }
    }

    /** What to begin with: the phone's first language that's in the list. */
    fun preferred(locales: List<java.util.Locale>): String = locales.firstNotNullOfOrNull { l ->
        if (l.language == "zh") (if (l.country in setOf("TW", "HK", "MO") || l.script == "Hant") "zh-TW" else "zh-CN")
        else (if (l.language == "nb" || l.language == "nn") "no" else if (l.language == "fil") "tl" else l.language).takeIf { it in LANGUAGES }
    } ?: "en"

    /** The address of [url] in [language]; null for what has none (an address of numbers, one with a port, a part of your own network). */
    fun address(url: String, language: String): String? {
        val m = Regex("^(https?)://([^/?#:@]+)(/[^?#]*)?(\\?[^#]*)?(#.*)?$").find(url) ?: return null
        val (scheme, host, path, query, hash) = m.destructured
        if (!host.contains('.') || host.all { it.isDigit() || it == '.' } || host.length > 60 || host.endsWith(HOME) || UrlUtils.isOnion(host)) return null
        val name = host.lowercase().replace("-", "--").replace('.', '-')
        val say = "_x_tr_sl=auto&_x_tr_tl=$language&_x_tr_hl=$language" + if (scheme == "http") "&_x_tr_sch=http" else ""
        return "https://$name$HOME${path.ifEmpty { "/" }}${if (query.length > 1) "$query&" else "?"}$say$hash"
    }

    /** The page's own address, when [url] is one in translation. */
    fun original(url: String): String? {
        val host = UrlUtils.host(url)
        if (!host.endsWith(HOME)) return null
        // "--" is a line in the name, "-" a dot. (Three in a row: the line came first.)
        val name = host.removeSuffix(HOME).replace("--", "\u0000").replace('-', '.').replace('\u0000', '-')
        if (!name.contains('.')) return null
        val rest = url.substringAfter("://").let { it.substring(it.indexOfFirst { c -> c == '/' || c == '?' || c == '#' }.takeIf { i -> i >= 0 } ?: it.length) }
        val hash = rest.indexOf('#').let { if (it < 0) "" else rest.substring(it) }
        val body = rest.removeSuffix(hash)
        val scheme = if ("_x_tr_sch=http" in body) "http" else "https"
        val query = body.substringAfter('?', "").split('&').filter { it.isNotEmpty() && !it.startsWith("_x_tr_") }.joinToString("&")
        return "$scheme://$name${body.substringBefore('?').ifEmpty { "/" }}${if (query.isEmpty()) "" else "?$query"}$hash"
    }
}
