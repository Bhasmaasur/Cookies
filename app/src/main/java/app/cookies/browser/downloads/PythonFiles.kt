package app.cookies.browser.downloads

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Paths
import java.util.zip.ZipFile

/**
 * Python's own files, unpacked for the engine. They come with the app as one archive that is named like a library, because that
 * is how Android puts it on the phone.
 *
 * @param home where everything of the engine lies. It's in "packages/python" there since the first version with an engine.
 */
internal class PythonFiles(private val archive: File, home: File) {
    private val packages = File(home, "packages")
    private val place = File(packages, "python")
    /** Which archive [place] was unpacked from. Written last, so it also says that all of it is there. */
    private val note = File(packages, "python.txt")

    /** A few seconds the first time and after an update with another Python, nothing otherwise. */
    fun prepare() {
        val mark = archive.length().toString()
        if (place.isDirectory && note.isFile && note.readText() == mark) return
        note.delete()
        val fresh = File(packages, "python.new")
        check(!fresh.exists() || fresh.deleteRecursively()) { "No room for Python" }
        unpack(fresh)
        check(!place.exists() || place.deleteRecursively()) { "The earlier Python can't be replaced" }
        check(fresh.renameTo(place)) { "Python can't be put in place" }
        note.writeText(mark)
    }

    private fun unpack(to: File) {
        check(to.mkdirs()) { "No room for Python" }
        val inside = to.canonicalPath + File.separator
        val links = links()
        ZipFile(archive).use { zip ->
            for (entry in zip.entries()) {
                val file = File(to, entry.name)
                check((file.canonicalPath + File.separator).startsWith(inside)) { entry.name }
                if (entry.isDirectory) { file.mkdirs(); continue }
                file.parentFile?.mkdirs()
                zip.getInputStream(entry).use { from ->
                    // Libraries go by several names. Each other name is a link whose text says where it leads.
                    if (entry.name in links) Files.createSymbolicLink(file.toPath(), Paths.get(String(from.readBytes())))
                    else file.outputStream().use { from.copyTo(it) }
                }
            }
        }
    }

    /** What of the archive is a link. Java's reader of archives doesn't tell; the list at the end of the archive does. */
    private fun links(): Set<String> = RandomAccessFile(archive, "r").use { f ->
        fun part(at: Long, size: Int): ByteBuffer {
            val bytes = ByteArray(size)
            f.seek(at); f.readFully(bytes)
            return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        }
        val tail = minOf(f.length(), 65_557L).toInt()
        val end = part(f.length() - tail, tail)
        val found = (tail - 22 downTo 0).first { end.getInt(it) == 0x06054b50 }
        val count = end.getShort(found + 10).toInt() and 0xffff
        val list = part(end.getInt(found + 16).toLong() and 0xffffffffL, end.getInt(found + 12))
        buildSet {
            var at = 0
            repeat(count) {
                check(list.getInt(at) == 0x02014b50) { "The list of Python's files can't be read" }
                fun short(offset: Int) = list.getShort(at + offset).toInt() and 0xffff
                val name = short(28)
                // The upper half is the kind of file and who may use it, as Unix writes them.
                if ((list.getInt(at + 38) ushr 16) and 0xf000 == 0xa000) add(String(list.array(), at + 46, name))
                at += 46 + name + short(30) + short(32)
            }
        }
    }
}
