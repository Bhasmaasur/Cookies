package app.cookies.browser.security

import java.io.BufferedReader
import java.io.File
import java.nio.ByteBuffer

/**
 * Phishing, scam and malware sites (HaGeZi's Threat Intelligence Feeds, the size made for phones): about
 * 125,000 names, kept as sorted 64-bit fingerprints, one megabyte in memory. Looked up on the phone, so
 * no one hears which sites you open.
 */
class ThreatList(private val hashes: LongArray) {
    val size: Int get() = hashes.size

    /** Whether [host], or the site it's part of, is on the list. Any thread. */
    fun contains(host: String): Boolean {
        var h = host.lowercase().trimEnd('.')
        while (h.contains('.')) {
            if (java.util.Arrays.binarySearch(hashes, hash(h)) >= 0) return true
            h = h.substringAfter('.')
        }
        return false
    }

    fun save(file: File, signature: Long) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        val out = ByteBuffer.allocate(16 + hashes.size * 8).putInt(MAGIC).putLong(signature).putInt(hashes.size)
        out.asLongBuffer().put(hashes)
        tmp.writeBytes(out.array())
        if (!tmp.renameTo(file)) tmp.delete()
    }

    companion object {
        private const val MAGIC = 0x434B5431 // "CKT1"

        /** Reads "||name^" lines; anything else in the file is left out. */
        fun parse(reader: BufferedReader): ThreatList {
            var a = LongArray(1 shl 16)
            var n = 0
            while (true) {
                val l = reader.readLine() ?: break
                if (!l.startsWith("||") || !l.endsWith("^")) continue
                val name = l.substring(2, l.length - 1).lowercase()
                if ('.' !in name || name.any { it == '*' || it == '/' || it == '$' || it == '^' }) continue
                if (n == a.size) a = a.copyOf(n * 2)
                a[n++] = hash(name)
            }
            return ThreatList(a.copyOf(n).apply { sort() })
        }

        /** The list as [save] left it, if it was made from the same file ([signature]). */
        fun load(file: File, signature: Long): ThreatList? = runCatching {
            if (!file.exists()) return null
            // All at once: the first page waits for this, and number by number through a stream took ten times as long.
            val bytes = file.readBytes()
            if (bytes.size < 16) return null
            val i = ByteBuffer.wrap(bytes)
            if (i.getInt() != MAGIC || i.getLong() != signature) return null
            val n = i.getInt()
            if (n !in 1..2_000_000) return null
            // Reject incomplete and unsorted cache files so the original list is used instead.
            if (bytes.size != 16 + n * 8) return null
            val entries = LongArray(n).also { i.asLongBuffer().get(it) }
            for (index in 1 until n) if (entries[index] < entries[index - 1]) return null
            ThreatList(entries)
        }.getOrNull()

        /** FNV-1a, 64 bits. */
        internal fun hash(s: String): Long {
            var h = -0x340d631b7bdddcdbL
            for (ch in s) { h = h xor ch.code.toLong(); h *= 0x100000001b3L }
            return h
        }
    }
}
