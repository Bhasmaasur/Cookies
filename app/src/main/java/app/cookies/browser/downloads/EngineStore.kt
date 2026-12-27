package app.cookies.browser.downloads

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.cookies.browser.updates.EnginePolicy
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** The download engine in use: the one in the app, or one downloaded since. */
data class Engine(val version: String, val downloaded: Boolean, val early: Boolean = false) {
    /** "2026.12.22.232701" is said without the time it was made. */
    val label get() = version.split('.').take(3).joinToString(".") + if (early) " (early)" else ""
}

/**
 * Keeps yt-dlp's file where youtubedl-android runs it from. That library copies the engine out of the app once and
 * never again, so without this an app update with a newer engine would leave the old one running.
 *
 * What was downloaded is written down with its checksum. The file is only used while the two agree and it's newer
 * than the app's own engine; in every other case (a crash halfway, a damaged file, an app update) the app's own is
 * put back.
 *
 * Beside it there can be a copy with its source already compiled (see res/raw/engine_start.py), made on the phone from
 * the file above and used only while it belongs to that one and to the app's Python.
 *
 * @param home where youtubedl-android keeps its files
 * @param builtInVersion the version of the engine inside the app, and [builtIn] its file
 * @param python tells the app's Python from another version of it
 */
class EngineStore(home: File, private val builtInVersion: String, private val python: () -> String = { "" }, private val builtIn: () -> InputStream) {
    private val dir = File(home, "yt-dlp")
    /** The file that runs. */
    val file = File(dir, "yt-dlp")
    /** A download that has yet to prove itself. Beside [file], so that it can take its place in one step. */
    val candidate = File(dir, "yt-dlp.new")
    private val note = File(home, "cookies-engine.json")
    private val quickNote = File(home, "cookies-engine-compiled.json")
    /** The checksum of [file]. */
    private var sum = ""
    private var quick: File? = null

    /** What to run: the compiled copy when there is one. */
    @get:Synchronized val quickest: File get() = quick ?: file
    @get:Synchronized val isCompiled: Boolean get() = quick != null

    private class Record(val engine: Engine, val sha256: String)

    /** What runs now, for the screens. */
    var engine by mutableStateOf(record()?.engine ?: Engine(builtInVersion, false))
        private set

    /** Only a downloaded engine that's newer than the app's own counts. */
    private fun record(): Record? = runCatching {
        val o = JSONObject(note.readText())
        val version = o.getString("version")
        Record(Engine(version, true, o.getBoolean("early")), o.getString("sha256"))
            .takeIf { EnginePolicy.isNewer(version, builtInVersion) }
    }.getOrNull()

    /** Sees to it that the right engine is in place. Call it before the engine is used for the first time. */
    @Synchronized fun prepare() {
        candidate.delete()
        val kept = record()
        if (kept != null && file.isFile && sha256(file.inputStream()) == kept.sha256) {
            engine = kept.engine
            sum = kept.sha256
        } else placeBuiltIn()
        findCompiled()
        dir.listFiles { f -> f.name.startsWith(COMPILED) && f != quick }?.forEach { it.delete() }
    }

    private fun findCompiled() {
        quick = runCatching {
            val o = JSONObject(quickNote.readText())
            File(dir, o.getString("name")).takeIf {
                o.getString("of") == sum && o.getString("python") == python() && sha256(it.inputStream()) == o.getString("sha256")
            }
        }.getOrNull()
        if (quick == null) quickNote.delete()
    }

    /** Where to put a compiled copy of [file] as it is now. */
    @Synchronized fun roomForCompiled(): File = File(dir, COMPILED + sum.take(12)).also { it.delete() }

    /** [copy] was made from [file]. Not used when that has changed since. */
    @Synchronized fun useCompiled(copy: File) {
        if (copy.name != COMPILED + sum.take(12)) { copy.delete(); return }
        val written = File(quickNote.path + ".tmp")
        written.writeText(JSONObject().put("name", copy.name).put("of", sum).put("python", python()).put("sha256", sha256(copy.inputStream())).toString())
        move(written, quickNote)
        quick = copy
    }

    /** The copy doesn't work. Its file is left for [prepare] to delete, as something may be reading it. */
    @Synchronized fun dropCompiled(): Boolean {
        quickNote.delete()
        return (quick != null).also { quick = null }
    }

    /** Puts the app's own engine (back) in place. */
    @Synchronized fun useBuiltIn() {
        dropCompiled()
        placeBuiltIn()
    }

    private fun placeBuiltIn() {
        note.delete()
        sum = sha256(builtIn())
        if (!file.isFile || sha256(file.inputStream()) != sum) {
            check(dir.isDirectory || dir.mkdirs())
            val copy = File(dir, "yt-dlp.own")
            builtIn().use { from -> copy.outputStream().use { from.copyTo(it); it.fd.sync() } }
            move(copy, file)
        }
        engine = Engine(builtInVersion, false)
    }

    /** Room for a new download. */
    @Synchronized fun emptyCandidate(): File {
        check(dir.isDirectory || dir.mkdirs())
        candidate.delete()
        return candidate
    }

    /** [candidate] has proved itself: from now on it runs. Nothing may be using the engine meanwhile. */
    @Synchronized fun useCandidate(version: String, early: Boolean) {
        require(EnginePolicy.isNewer(version, engine.version))
        // The note goes first. Stopped between the two, the checksum doesn't fit and the app's own engine is used.
        dropCompiled()
        sum = sha256(candidate.inputStream())
        val written = File(note.path + ".tmp")
        written.writeText(JSONObject().put("version", version).put("early", early).put("sha256", sum).toString())
        move(written, note)
        move(candidate, file)
        engine = Engine(version, true, early)
    }

    private fun move(from: File, to: File) {
        Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    private fun sha256(from: InputStream): String {
        val sha = MessageDigest.getInstance("SHA-256")
        from.use { s ->
            val block = ByteArray(65536)
            while (true) { val n = s.read(block); if (n < 0) break; sha.update(block, 0, n) }
        }
        return sha.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object { const val COMPILED = "compiled-" }
}
