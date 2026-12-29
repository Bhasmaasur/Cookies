package app.cookies.browser.shields

import java.io.BufferedReader
import java.io.File
import java.nio.ByteBuffer

/**
 * What the big domain lists (some 240,000 names) come down to: a fingerprint of each name, and the few lines that say
 * more than a name. Reading the lists themselves, six megabytes of text, took most of the work that starting Cookies
 * gives a phone, every time. This is read in a blink, and only made again when a list has changed.
 */
internal class DomainLists(val hashes: LongArray, val lines: List<String>) {
    /** Written for the next start, if it can be: without it the lists are simply read again. */
    fun save(file: File, signature: Long) {
        val text = lines.joinToString("\n").toByteArray()
        val out = ByteBuffer.allocate(HEAD + hashes.size * 8 + text.size)
        out.putInt(MAGIC).putLong(signature).putInt(hashes.size)
        out.asLongBuffer().put(hashes)
        out.position(HEAD + hashes.size * 8)
        out.put(text)
        val tmp = File(file.path + ".tmp")
        runCatching { tmp.writeBytes(out.array()); check(tmp.renameTo(file)) }.onFailure { tmp.delete() }
    }

    /** Collects names and lines while the lists are read. */
    class Reading {
        private var hashes = LongArray(1 shl 16)
        private var n = 0
        private val lines = ArrayList<String>()

        fun read(list: BufferedReader) {
            while (true) {
                val line = (list.readLine() ?: break).trim()
                if (line.isEmpty() || line[0] == '!' || line[0] == '[' || line[0] == '#') continue
                if (isPlain(line)) {
                    if (n == hashes.size) hashes = hashes.copyOf(n * 2)
                    hashes[n++] = hostHash(line, 2, line.length - 1)
                } else lines.add(line)
            }
        }

        fun done(): DomainLists = DomainLists(distinct(hashes.copyOf(n)), lines)
    }

    companion object {
        private const val MAGIC = 0x434B4431 // "CKD1"
        private const val HEAD = 16

        /** The lists as [save] left them, when they were made from the same files ([signature]). */
        fun load(file: File, signature: Long): DomainLists? = runCatching {
            if (!file.exists()) return null
            val bytes = file.readBytes()
            val b = ByteBuffer.wrap(bytes)
            if (b.getInt() != MAGIC || b.getLong() != signature) return null
            val n = b.getInt()
            if (n !in 1..5_000_000 || HEAD + n * 8L > bytes.size) return null
            val hashes = LongArray(n).also { b.asLongBuffer().get(it) }
            // A damaged file is of no use: a name is only found in an order without gaps.
            for (i in 1 until n) if (hashes[i] <= hashes[i - 1]) return null
            val at = HEAD + n * 8
            DomainLists(hashes, String(bytes, at, bytes.size - at).split('\n').filter { it.isNotEmpty() })
        }.getOrNull()

        /** "||name^", and nothing else. */
        fun isPlain(line: String): Boolean {
            val end = line.length - 1
            if (end < 3 || line[end] != '^' || line[0] != '|' || line[1] != '|') return false
            for (i in 2 until end) when (line[i]) { '$', '/', '*', '|', '^' -> return false }
            return true
        }

        /** [all] in order, each once. */
        fun distinct(all: LongArray): LongArray {
            all.sort()
            var n = 0
            for (i in all.indices) if (n == 0 || all[i] != all[n - 1]) all[n++] = all[i]
            return if (n == all.size) all else all.copyOf(n)
        }
    }
}

/** FNV-1a, 64 bits, of [s] from [from] to [to] in lower case: unique enough for a quarter of a million host names. */
internal fun hostHash(s: String, from: Int = 0, to: Int = s.length): Long {
    var h = -0x340d631b7bdddcdbL
    for (i in from until to) {
        val c = s[i]
        h = h xor (if (c in 'A'..'Z') c + 32 else c).code.toLong()
        h *= 0x100000001b3L
    }
    return h
}
