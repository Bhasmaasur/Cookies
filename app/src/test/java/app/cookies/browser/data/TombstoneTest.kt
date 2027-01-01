package app.cookies.browser.data

import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Android's own record of a fault below the app, read for the report. */
class TombstoneTest {
    private class Message { val out = ByteArrayOutputStream()
        private fun number(n: Long) { var v = n; while (v and 0x7fL.inv() != 0L) { out.write((v and 0x7f or 0x80).toInt()); v = v ushr 7 }; out.write(v.toInt()) }
        fun put(field: Int, n: Long) = apply { number(field.toLong() shl 3); number(n) }
        fun put(field: Int, b: ByteArray) = apply { number(field.toLong() shl 3 or 2); number(b.size.toLong()); out.write(b) }
        fun put(field: Int, s: String) = put(field, s.toByteArray())
        fun fixed(field: Int) = apply { number(field.toLong() shl 3 or 1); out.write(ByteArray(8)) }
        fun put(field: Int, m: Message) = put(field, m.out.toByteArray())
    }

    private fun frame(at: Long, file: String, function: String = "", build: String = "") =
        Message().put(1, at).put(2, -1L).put(3, 77).put(4, function).put(5, 4).put(6, file).put(8, build)

    private fun thread(id: Long, name: String, vararg steps: Message) =
        Message().put(1, id).put(2, name).put(3, Message().put(1, "x0").put(2, 9)).also { t -> steps.forEach { t.put(4, it) } }

    private fun entry(id: Long, thread: Message) = Message().put(1, id).put(2, thread)

    private val file = Message().put(1, 1).put(2, "maker/phone").fixed(40).put(5, 100).put(6, 101).put(14, "Check failed: !reserved")
        .put(16, entry(100, thread(100, "main", frame(1, "/system/lib64/libc.so", "read"))))
        .put(16, entry(101, thread(101, "CrBrowserMain", frame(0x7bdca3c, "/data/app/x/base.apk!libwebviewchromium.so", build = "e06b67cbc1edda8c5ec0"), frame(0x90, "/apex/libart.so", "art_jni"))))
        .out.toByteArray()

    @Test fun namesThePartThatFailed() {
        assertEquals(
            "Thread: CrBrowserMain\nIt said: Check failed: !reserved\n#0 7bdca3c base.apk!libwebviewchromium.so [e06b67cbc1edda8c]\n#1 90 libart.so (art_jni)\n",
            Tombstone.read(file),
        )
    }

    @Test fun neverFailsOnWhatItCantRead() {
        assertNull(Tombstone.read(ByteArray(0)))
        assertNull(Tombstone.read("*** *** not protobuf".toByteArray()))
        for (n in file.indices) Tombstone.read(file.copyOf(n))
        val noise = java.util.Random(7)
        repeat(300) { Tombstone.read(ByteArray(200).also(noise::nextBytes)) }
        assertTrue(Tombstone.read(file + byteArrayOf(-1, -1, -1))!!.startsWith("Thread: CrBrowserMain"))
    }
}
