package app.cookies.browser.downloads

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File

/**
 * Runs a script of the engine's in the phone's own web engine, which compiles it: QuickJS, which comes with the app,
 * reads it step by step and takes many times as long. The script holds YouTube's, so it runs where a web page's would:
 * outside the app's process, in a worker of an empty page that has no address, no network and no way into the app.
 */
internal class ScriptSolver(private val context: Context) {
    /** What the script says with console.log; null when it didn't work out, and QuickJS should have a go. Not for the main thread. */
    fun solve(script: File): String? = runCatching {
        val text = script.readText()
        runBlocking { withTimeoutOrNull(TIMEOUT) { withContext(Dispatchers.Main) { run(text) } } }
    }.getOrElse { android.util.Log.w("CookiesSite", "The web engine couldn't run the script", it); null }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun run(text: String): String? {
        val opened = CompletableDeferred<Unit>()
        val gone = CompletableDeferred<Unit>()
        app.cookies.browser.browser.EngineFiles.giveBack(context)
        val web = WebView(context)
        try {
            web.settings.apply {
                javaScriptEnabled = true
                blockNetworkLoads = true
                allowFileAccess = false
                allowContentAccess = false
            }
            web.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) { opened.complete(Unit) }
                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean { gone.complete(Unit); opened.complete(Unit); return true }
            }
            web.loadDataWithBaseURL(null, "<!doctype html><title></title>", "text/html", "utf-8", null)
            opened.await()
            suspend fun js(code: String): String {
                val said = CompletableDeferred<String>()
                if (!gone.isCompleted) web.evaluateJavascript(code) { said.complete(it ?: "null") }
                while (!gone.isCompleted) return withTimeoutOrNull(1_000) { said.await() } ?: continue
                error("The page is gone")
            }
            js(PAGE)
            pieces(text).forEach { js("w.postMessage(${JSONObject.quote(it)});0") }
            js("w.postMessage(null);0")
            var length: Int
            while (true) {
                length = js("answer===null?-1:answer.length").toIntOrNull() ?: 0
                if (length >= 0) break
                delay(30)
            }
            if (length == 0) return null
            return buildString(length) {
                for (at in 0 until length step PIECE) append(JSONTokener(js("answer.substr($at,$PIECE)")).nextValue() as String)
            }
        } finally { web.destroy() }
    }

    companion object {
        private const val TIMEOUT = 25_000L
        private const val PIECE = 400_000

        /** What a worker has and QuickJS doesn't is taken away: the script checks for it, and has no use for it. */
        private const val WORKER = "const say=postMessage.bind(self),parts=[];" +
            "for(const k of ['XMLHttpRequest','fetch','WebSocket','EventSource','importScripts','indexedDB','caches','navigator','location','Worker','BroadcastChannel'])" +
            "try{Object.defineProperty(self,k,{value:undefined,writable:true,configurable:true})}catch(e){}" +
            "onmessage=m=>{if(m.data!==null){parts.push(m.data);return}onmessage=null;let said='';" +
            "try{new Function('console',parts.join(''))({log:x=>{said=String(x)}})}catch(e){}say(said)}"
        private const val PAGE = "var answer=null,w=new Worker(URL.createObjectURL(new Blob([\"$WORKER\"])));" +
            "w.onmessage=m=>{answer=m.data};w.onerror=()=>{answer=''};0"

        /** [text] in pieces small enough to hand over, never cut through the middle of a character. */
        internal fun pieces(text: String, most: Int = PIECE): List<String> = buildList {
            var at = 0
            while (at < text.length) {
                var end = minOf(at + most, text.length)
                if (end < text.length && text[end - 1].isHighSurrogate()) end--
                add(text.substring(at, end))
                at = end
            }
        }
    }
}
