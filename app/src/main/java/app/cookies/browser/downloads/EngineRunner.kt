package app.cookies.browser.downloads

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** What the engine wrote, and the number it ended with. */
internal class EngineAnswer(val out: String, val err: String, val code: Int)

/** Stopped with [EngineRunner.stop]. */
internal class EngineStopped : Exception()

/**
 * Runs the engine in Python. Starting that and loading the engine takes a phone seconds, so one can be started ahead
 * ([warm]) that waits for its command line; res/raw/engine_start.py is what it runs. The input stays open for as long
 * as the work should go on: when it closes, Python ends, and QuickJS or FFmpeg with it.
 *
 * @param python the program, [script] our copy of engine_start.py, and [env] what Python needs to find its own files
 * @param solve runs a script file of the engine's faster than QuickJS can; null from it means QuickJS has to do it
 */
internal class EngineRunner(
    private val python: String, private val script: File, private val env: Map<String, String>, private val solve: ((File) -> String?)? = null,
) {
    private class Started(val engine: File, val process: Process)

    private var ahead: Started? = null
    private val running = ConcurrentHashMap<String, Process>()
    private val stopped = ConcurrentHashMap.newKeySet<String>()

    /** Has one ready for [engine]. */
    @Synchronized fun warm(engine: File) {
        val now = ahead
        if (now != null && now.engine == engine && now.process.isAlive) return
        cool()
        ahead = runCatching { Started(engine, start(engine)) }.getOrNull()
    }

    /** Lets the waiting one go. */
    @Synchronized fun cool() {
        ahead?.let { end(it.process) }
        ahead = null
    }

    @Synchronized private fun take(engine: File): Process {
        val now = ahead?.takeIf { it.engine == engine && it.process.isAlive }
        if (now == null) cool()
        ahead = null
        return now?.process ?: start(engine)
    }

    private fun start(engine: File): Process =
        ProcessBuilder(python, script.absolutePath, "run", engine.absolutePath).apply { environment().putAll(env) }.start()

    /** Runs the engine with [args] and waits for its end. [onLine] gets every line as it's written. */
    fun run(engine: File, args: List<String>, id: String, onLine: ((String) -> Unit)? = null): EngineAnswer {
        val process = take(engine)
        running[id] = process
        try {
            val err = StringBuffer()
            val errors = thread(name = "engine-errors") { runCatching { process.errorStream.reader().forEachBlock { b, n -> err.append(b, 0, n) } } }
            // One that ended already says why on its other output.
            fun tell(what: Any?) { try { process.outputStream.apply { write(line(what)); flush() } } catch (_: IOException) {} }
            tell(JSONObject().put("args", JSONArray(args)).put("solves", solve != null))
            val out = StringBuilder()
            var from = 0
            try {
                process.inputStream.reader().forEachBlock { block, n ->
                    out.append(block, 0, n)
                    for (i in out.length - n until out.length) if (out[i] == '\n' || out[i] == '\r') {
                        if (i - from > ASK.length && out.startsWith(ASK, from)) tell(solve?.invoke(File(out.substring(from + ASK.length, i))))
                        else if (onLine != null) onLine(out.substring(from, i))
                        from = i + 1
                    }
                }
            } catch (_: IOException) {} // Its output closes in the middle when it's stopped.
            errors.join()
            val code = process.waitFor()
            if (id in stopped) throw EngineStopped()
            return EngineAnswer(out.toString(), err.toString(), code)
        } finally {
            running.remove(id)
            stopped.remove(id)
            end(process)
        }
    }

    /** Stops the run called [id], if there is one. */
    fun stop(id: String) {
        val process = running[id] ?: return
        stopped += id
        end(process)
    }

    /** Makes [copy] out of [engine], ready compiled. */
    fun compile(engine: File, copy: File): Boolean {
        val process = ProcessBuilder(python, script.absolutePath, "compile", engine.absolutePath, copy.absolutePath)
            .redirectErrorStream(true).apply { environment().putAll(env) }.start()
        val said = StringBuffer()
        val reader = thread(name = "engine-compile") { runCatching { process.inputStream.reader().forEachBlock { b, n -> said.append(b, 0, n) } } }
        val done = process.waitFor(3, TimeUnit.MINUTES)
        if (!done) process.destroyForcibly()
        reader.join(1_000)
        if (done && process.exitValue() == 0) return true
        android.util.Log.w("CookiesSite", "No compiled copy: ${said.takeLast(400)}")
        return false
    }

    private fun end(process: Process) {
        runCatching { process.outputStream.close() }
        if (process.isAlive) thread(name = "engine-end") { if (!process.waitFor(1, TimeUnit.SECONDS)) process.destroyForcibly() }
    }

    companion object {
        /** How the engine asks for a script to be run: this and the file. The answer is a line on its input. */
        private const val ASK = "[Cookies] solve "

        /** One line of JSON in plain ASCII, whatever encoding Python thinks its input has. */
        fun line(what: Any?): ByteArray = (when (what) { null -> "null"; is String -> JSONObject.quote(what); else -> what.toString() })
            .replace(Regex("[^\\x20-\\x7e]")) { "\\u%04x".format(it.value[0].code) }.plus("\n").toByteArray(Charsets.US_ASCII)

        private fun java.io.Reader.forEachBlock(use: (CharArray, Int) -> Unit) {
            val block = CharArray(8192)
            while (true) { val n = read(block); if (n < 0) return; use(block, n) }
        }
    }
}
