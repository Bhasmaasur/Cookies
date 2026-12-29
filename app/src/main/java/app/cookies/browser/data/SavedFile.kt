package app.cookies.browser.data

import java.io.File
import java.io.IOException

/**
 * Writes [bytes] beside this file, then puts them in its place. A full phone, or one that switches off halfway, leaves
 * the old file whole, and never takes the app down. [settled]: also waits until they are really on the storage, for what
 * can't be made again. False when nothing was saved.
 */
internal fun File.replaceWith(bytes: ByteArray, settled: Boolean = true): Boolean {
    val new = File("$path.tmp")
    return try {
        new.outputStream().use { it.write(bytes); if (settled) it.fd.sync() }
        new.renameTo(this).also { if (!it) new.delete() }
    } catch (e: IOException) {
        new.delete()
        false
    }
}
