package app.cookies.browser.downloads

import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/**
 * One byte range of a file, downloaded over its own connection. Ranges can be split
 * while in flight: when a connection frees up, the largest remaining range gives
 * away its back half so the free connection can start on it.
 */
class Segment(val start: Long, end: Long, done: Long = 0) {
    @Volatile var end: Long = end
        private set
    @Volatile var done: Long = done
        private set
    private val lock = Any()

    val position: Long get() = start + done

    fun remaining(): Long = synchronized(lock) { (end - start + 1 - done).coerceAtLeast(0) }

    /**
     * Writes up to [n] bytes at this segment's position. Returns false once the segment
     * is complete, which tells the connection to stop reading.
     */
    fun write(channel: FileChannel, buf: ByteArray, n: Int): Boolean = synchronized(lock) {
        val allowed = (end - start + 1 - done).coerceAtLeast(0)
        val count = minOf(n.toLong(), allowed).toInt()
        if (count > 0) {
            val bb = ByteBuffer.wrap(buf, 0, count)
            var pos = start + done
            while (bb.hasRemaining()) pos += channel.write(bb, pos)
            done += count
        }
        done < end - start + 1
    }

    /** Hands the back half of what's left to a new segment, or null if too little is left. */
    fun split(minPiece: Long): Segment? = synchronized(lock) {
        val rem = end - start + 1 - done
        if (rem < minPiece * 2) return null
        val mid = start + done + rem / 2
        val piece = Segment(mid, end)
        end = mid - 1
        piece
    }

    /** For a stream of unknown length. */
    fun extendTo(newEnd: Long) = synchronized(lock) { end = newEnd }

    /** For bytes written by someone else (a download through the page): how many have arrived. */
    fun reached(bytes: Long) = synchronized(lock) { done = bytes }

    override fun toString() = "Segment($start-$end done=$done)"
}

object SegmentPlanner {
    const val MIN_SEGMENT = 512L * 1024
    const val MIN_SPLIT = 256L * 1024

    fun plan(total: Long, connections: Int, minSize: Long = MIN_SEGMENT): List<Segment> {
        if (total <= 0) return emptyList()
        val n = minOf(connections.toLong().coerceAtLeast(1), (total / minSize).coerceAtLeast(1)).toInt()
        val size = total / n
        return (0 until n).map { i ->
            val s = i * size
            val e = if (i == n - 1) total - 1 else s + size - 1
            Segment(s, e)
        }
    }
}
