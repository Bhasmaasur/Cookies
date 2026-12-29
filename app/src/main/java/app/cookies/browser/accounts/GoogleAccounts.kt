package app.cookies.browser.accounts

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import app.cookies.browser.browser.WebViewFactory
import org.json.JSONArray
import org.json.JSONTokener

/**
 * Which Google accounts are signed in here, and the picture of each: Google's own answer to its own cookies, asked the way
 * Chrome does it for the picture beside its address bar ("ListAccounts"). The question goes to accounts.google.com alone, from a
 * page of that site without a script in it, and names nobody. Pages you open don't have to show the picture for it to be found.
 */
internal object GoogleAccounts {
    class Found(val emails: Set<String>, val photo: String?)

    private const val SITE = "https://accounts.google.com"
    /** A few lines of plain text of that site: somewhere to ask from. */
    private const val PAGE = "$SITE/robots.txt"

    const val ASK = """(function(){
  if(location.origin!=='https://accounts.google.com'||window.top!==window) return false;
  if(window.cookiesList===undefined){
    window.cookiesList=null;
    fetch('/ListAccounts?json=standard&laf=b64bin',{method:'POST',body:' ',headers:{'Content-Type':'application/x-www-form-urlencoded'},credentials:'include',cache:'no-store',redirect:'error'})
      .then(function(r){return r.ok?r.text():'';}).then(function(t){window.cookiesList=t.length<60000?t:'';},function(){window.cookiesList='';});
  }
  return true;
})()"""
    const val ANSWER = "window.cookiesList"

    /** Asks, off screen, and gives what came back: null when there was no answer. On the main thread, at most [WAIT_MS] later. */
    @SuppressLint("SetJavaScriptEnabled")
    fun ask(context: Context, then: (String?) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        app.cookies.browser.browser.EngineFiles.giveBack(context)
        val view = runCatching { WebView(context) }.getOrNull() ?: return then(null)
        var done = false
        fun finish(text: String?) {
            if (done) return
            done = true
            main.post { (view.parent as? ViewGroup)?.removeView(view); runCatching { view.stopLoading(); view.destroy() } }
            then(text)
        }
        fun look() {
            if (!done) view.evaluateJavascript(ANSWER) { raw ->
                val text = runCatching { JSONTokener(raw ?: "null").nextValue() as? String }.getOrNull()
                if (text != null) finish(text.ifBlank { null }) else main.postDelayed(::look, 250)
            }
        }
        view.settings.apply {
            javaScriptEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            userAgentString = WebViewFactory.userAgent(context, false)
        }
        view.webViewClient = object : WebViewClient() {
            // It stays where it is.
            override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest) = true
            override fun onPageFinished(v: WebView, url: String?) {
                if (done) return
                if (url?.startsWith("$SITE/") != true) return finish(null)
                v.evaluateJavascript(ASK) { if (it == "true") look() else finish(null) }
            }
            override fun onRenderProcessGone(v: WebView, detail: RenderProcessGoneDetail): Boolean { finish(null); return true }
        }
        main.postDelayed({ finish(null) }, WAIT_MS)
        view.loadUrl(PAGE)
    }

    private val EMAIL = Regex("""[^\s@<>"]{1,64}@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}""")

    /**
     * The accounts in Google's [answer]: base64 of a list in its binary form, or JSON, as it was before. Only two things are looked
     * for in each, by what they look like and not by where they stand. Null if it can't be read.
     */
    fun read(answer: String): List<Found>? = runCatching {
        val text = answer.trim()
        val accounts: List<List<String>> = if (text.startsWith("[")) {
            val list = JSONArray(text).getJSONArray(1)
            (0 until list.length()).map { i -> list.getJSONArray(i).let { a -> (0 until a.length()).mapNotNull { a.opt(it) as? String } } }
        } else fields(Base64.decode(text, if ('-' in text || '_' in text) Base64.URL_SAFE else Base64.DEFAULT))!!
            .mapNotNull { one -> fields(one)?.map { String(it, Charsets.UTF_8) } }
        accounts.mapNotNull { said ->
            val emails = said.filter { EMAIL.matches(it) }.toSet()
            if (emails.isEmpty()) null else Found(emails, said.firstOrNull { ProfilePicture.publicThumbnail(AccountProvider.GOOGLE, it) })
        }
    }.getOrNull()

    /** The texts and lists directly in a message in Google's binary form ("protocol buffers"), or null if it isn't one. */
    private fun fields(b: ByteArray): List<ByteArray>? {
        val out = ArrayList<ByteArray>()
        var i = 0
        fun number(): Long {
            var n = 0L; var shift = 0
            while (true) {
                if (i >= b.size || shift > 63) return -1
                val c = b[i++].toInt()
                n = n or ((c and 127).toLong() shl shift)
                if (c and 128 == 0) return n
                shift += 7
            }
        }
        while (i < b.size) {
            val tag = number()
            if (tag < 8) return null
            when ((tag and 7).toInt()) {
                0 -> number()
                1 -> i += 8
                5 -> i += 4
                2 -> {
                    val n = number()
                    if (n < 0 || n > b.size - i) return null
                    out += b.copyOfRange(i, i + n.toInt()); i += n.toInt()
                }
                else -> return null
            }
            if (i > b.size) return null
        }
        return out
    }

    private const val WAIT_MS = 15_000L
}
