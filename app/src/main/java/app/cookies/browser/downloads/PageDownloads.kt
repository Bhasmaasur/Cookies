package app.cookies.browser.downloads

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** The page couldn't fetch the file either (or wasn't there to ask). */
class PageFetchException(message: String, val status: Int = 0) : IOException(message)

/**
 * Downloads through the page: the page that offers a file fetches it itself (the browser's own
 * connection, cookies and headers, exactly as when you tap the link) and hands it over in pieces.
 * Used when a site refuses the app's own request, and for files a page built itself (`blob:`
 * addresses), which only that page can read. The page part is in PageScripts.
 */
class PageDownloads(
    private val scope: CoroutineScope,
    /** Runs on the thread the page's messages must be sent from (the main thread in the app). */
    private val onMain: (() -> Unit) -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    /** How long the page may go quiet before the download is given up. */
    private val quietLimitMs: Long = 60_000,
    /** How long the page has to start answering (a page that's gone never does). */
    private val firstAnswerMs: Long = 20_000,
) {
    /** Sends a message to the page; false when the page is gone. */
    fun interface Page { fun post(message: String): Boolean }

    data class Result(val fileName: String?, val mime: String?, val finalUrl: String?, val bytes: Long)

    private class Session(val owner: Long, val page: Page, val out: FileOutputStream, val progress: (Long, Long) -> Unit) {
        val done = CompletableDeferred<Result>()
        /** As they came, in base64: they're turned back into bytes by the writer, not on the thread the app is drawn on. */
        val pieces = Channel<String>(Channel.UNLIMITED)
        @Volatile var lastHeard = System.currentTimeMillis()
        @Volatile var answered = false
        @Volatile var total = -1L
        @Volatile var bytes = 0L
        @Volatile var name: String? = null
        @Volatile var mime: String? = null
        @Volatile var finalUrl: String? = null
    }

    private val sessions = ConcurrentHashMap<String, Session>()
    private val END = String(CharArray(0))

    /** Told (on [onMain]'s thread) when another page is fetching a file, or no longer. */
    var onChange: () -> Unit = {}

    /** Tab [owner]'s page is fetching a file: it has to stay, and stay awake, until that's done. */
    fun holds(owner: Long): Boolean = sessions.values.any { it.owner == owner }

    /**
     * Asks the page of tab [owner] to fetch [url] (with [postBody] as a form, if given) and writes
     * what it sends to [out]. [progress] gets (bytes so far, total or -1).
     */
    suspend fun fetch(page: Page, owner: Long, url: String, postBody: String?, out: File, progress: (Long, Long) -> Unit): Result {
        val id = UUID.randomUUID().toString().replace("-", "")
        out.parentFile?.mkdirs()
        val s = Session(owner, page, FileOutputStream(out, false), progress)
        sessions[id] = s
        onMain { onChange() }
        val writer = scope.launch(io) {
            try {
                for (piece in s.pieces) {
                    if (piece === END) {
                        s.out.flush(); s.out.fd.sync()
                        s.done.complete(Result(s.name, s.mime, s.finalUrl, s.bytes))
                        break
                    }
                    val bytes = runCatching { Base64.getDecoder().decode(piece) }.getOrElse { throw PageFetchException("The page sent a damaged piece of the file") }
                    s.out.write(bytes)
                    s.bytes += bytes.size
                    s.progress(s.bytes, s.total)
                    onMain { s.page.post("dlack:$id") }
                }
            } catch (e: Exception) {
                s.done.completeExceptionally(e)
            }
        }
        var whole = false
        try {
            val req = JSONObject().put("id", id).put("u", url)
            if (postBody != null) req.put("m", "POST").put("b", postBody)
            val asked = CompletableDeferred<Boolean>()
            onMain { asked.complete(runCatching { page.post("dlget:$req") }.getOrDefault(false)) }
            if (!asked.await()) throw PageFetchException("The page is gone. Open it again in Cookies, then retry.")
            while (true) {
                withTimeoutOrNull(1_000) { s.done.await() }?.let { whole = true; return it }
                val quiet = System.currentTimeMillis() - s.lastHeard
                if (!s.answered && quiet > firstAnswerMs) throw PageFetchException("The page didn't answer. Open it again in Cookies, then retry.")
                if (quiet > quietLimitMs) throw PageFetchException("The page stopped sending the file")
            }
        } finally {
            sessions.remove(id)
            writer.cancel()
            // Stopped half way: the page lets go of its connection too.
            onMain { if (!whole) runCatching { page.post("dlstop:$id") }; onChange() }
            runCatching { s.out.close() }
        }
    }

    /** A piece of a file from tab [owner]'s page: "dlc:id:base64". Hundreds of kilobytes each, so it's not wrapped in anything that has to be read first. */
    fun onPiece(owner: Long, message: String) {
        val at = message.indexOf(':', PIECE.length)
        val s = sessions[if (at < 0) return else message.substring(PIECE.length, at)] ?: return
        if (s.owner != owner) return
        s.lastHeard = System.currentTimeMillis()
        s.answered = true
        s.pieces.trySend(message.substring(at + 1))
    }

    /** A message from the page's top frame in tab [owner]: "dlh" (what it is), "dlc" (a piece), "dle" (done), "dlx" (failed). */
    fun onMessage(owner: Long, obj: JSONObject) {
        val s = sessions[obj.optString("id")] ?: return
        if (s.owner != owner) return // only the page that was asked
        s.lastHeard = System.currentTimeMillis()
        s.answered = true
        when (obj.optString("t")) {
            "dlh" -> {
                s.mime = obj.optString("ty").substringBefore(';').trim().lowercase().ifEmpty { null }
                s.total = obj.optLong("l", -1).takeIf { it > 0 } ?: -1
                s.name = ContentDisposition.fileName(obj.optString("cd").ifEmpty { null })
                s.finalUrl = obj.optString("u").ifEmpty { null }
                s.progress(0, s.total)
            }
            "dlc" -> s.pieces.trySend(obj.optString("d"))
            "dle" -> s.pieces.trySend(END)
            "dlx" -> {
                val status = obj.optInt("s")
                s.done.completeExceptionally(
                    if (status > 0) HttpStatusException(status)
                    else PageFetchException(obj.optString("e").ifEmpty { "The page couldn't fetch the file" }),
                )
            }
        }
    }

    /** Tab [owner] closed or left the page: its downloads can't go on. */
    fun pageGone(owner: Long) {
        sessions.values.filter { it.owner == owner }.forEach {
            it.done.completeExceptionally(PageFetchException("The page was closed before the file arrived. Open it again, then retry."))
        }
    }

    companion object {
        /** How a piece of a file begins (see [onPiece]). */
        const val PIECE = "dlc:"
    }
}
