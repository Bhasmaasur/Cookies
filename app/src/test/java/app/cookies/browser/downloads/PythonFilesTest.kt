package app.cookies.browser.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PythonFilesTest {
    @get:Rule val folder = TemporaryFolder()
    private val home by lazy { folder.newFolder("youtubedl-android") }
    private val python get() = File(home, "packages/python")
    private val archive by lazy { File(folder.root, "libpython.zip.so") }

    /** An archive as Python's is made: a link is an entry marked as one, with where it leads as its text. */
    private fun pack(files: Map<String, String>, links: Map<String, String> = emptyMap()) {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            zip.putNextEntry(ZipEntry("usr/")); zip.closeEntry()
            for ((name, text) in files + links) { zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray()); zip.closeEntry() }
            zip.setComment("PK\u0005\u0006 made by a test")
        }
        val all = ByteBuffer.wrap(bytes.toByteArray()).order(ByteOrder.LITTLE_ENDIAN)
        for (at in 0 until all.capacity() - 46) if (all.getInt(at) == 0x02014b50) {
            val name = String(all.array(), at + 46, all.getShort(at + 28).toInt())
            all.put(at + 5, 3) // Unix
            all.putInt(at + 38, (if (name in links) 0xa1ff else 0x81a4) shl 16)
        }
        archive.writeBytes(all.array())
    }

    @Test fun filesAndTheirOtherNamesAreUnpacked() {
        pack(mapOf("usr/lib/libz.so.1.3.1" to "the library", "usr/lib/python3.12/os.py" to "import sys"), mapOf("usr/lib/libz.so" to "libz.so.1.3.1"))
        PythonFiles(archive, home).prepare()
        assertEquals("import sys", File(python, "usr/lib/python3.12/os.py").readText())
        val link = File(python, "usr/lib/libz.so")
        assertTrue(Files.isSymbolicLink(link.toPath()))
        assertEquals("the library", link.readText())
        assertFalse(File(home, "packages/python.new").exists())
    }

    @Test fun itsDoneOnceForEachPython() {
        pack(mapOf("usr/a" to "1", "usr/old" to "x"))
        PythonFiles(archive, home).prepare()
        File(python, "usr/a").writeText("still the same")
        PythonFiles(archive, home).prepare()
        assertEquals("still the same", File(python, "usr/a").readText())
        pack(mapOf("usr/a" to "22"))
        PythonFiles(archive, home).prepare()
        assertEquals("22", File(python, "usr/a").readText())
        assertFalse("Nothing of the earlier one stays", File(python, "usr/old").exists())
    }

    @Test fun whatTheLibraryUnpackedBeforeIsReplacedOnce() {
        File(python, "usr").mkdirs()
        File(python, "usr/a").writeText("from an earlier version of Cookies")
        pack(mapOf("usr/a" to "1"))
        PythonFiles(archive, home).prepare()
        assertEquals("1", File(python, "usr/a").readText())
    }

    @Test fun stoppedHalfwayItStartsAgain() {
        File(home, "packages/python.new/usr").mkdirs()
        File(home, "packages/python.new/usr/half").writeText("ha")
        pack(mapOf("usr/a" to "1"))
        PythonFiles(archive, home).prepare()
        assertEquals("1", File(python, "usr/a").readText())
        assertFalse(File(python, "usr/half").exists())
    }

    @Test fun nothingIsWrittenOutsideItsFolder() {
        pack(mapOf("usr/a" to "1", "../../escaped" to "2"))
        try { PythonFiles(archive, home).prepare(); fail("An entry led out of the folder") } catch (_: IllegalStateException) { }
        assertFalse(File(home, "escaped").exists())
        assertFalse("It isn't taken for ready", python.exists())
    }

    @Test fun aRequestIsItsOptionsInOrderAndThenTheAddress() {
        val asked = EngineRequest("https://example.com/v").apply { addOption("--newline"); addOption("--retries", 10); addOption("-o", "a b.%(ext)s") }
        assertEquals(listOf("--newline", "--retries", "10", "-o", "a b.%(ext)s", "https://example.com/v"), asked.buildCommand())
    }
}
