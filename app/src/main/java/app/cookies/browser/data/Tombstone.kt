package app.cookies.browser.data

/**
 * Reads what Android (12 and newer) keeps about a fault below the app: which part it was in, step by step. It's in protobuf
 * (system/core/debuggerd/proto/tombstone.proto); only the few fields needed are looked at, never the memory it also holds.
 */
internal object Tombstone {
    private const val STEPS = 24

    /** The thread that failed, the reason it gave and its last steps; null when there's nothing of that in [file]. */
    fun read(file: ByteArray): String? {
        var failed = -1L
        var reason = ""
        val threads = ArrayList<Fields>()
        for ((field, value) in Fields(file)) when (field) {
            6 -> failed = value as? Long ?: continue
            14 -> reason = text(value)
            // One of a map: the thread is its second field.
            16 -> for ((k, v) in Fields(value as? ByteArray ?: continue)) if (k == 2 && v is ByteArray) threads += Fields(v)
        }
        val thread = threads.firstOrNull { t -> t.any { (k, v) -> k == 1 && v == failed } } ?: return null
        val name = thread.firstOrNull { it.first == 2 }?.let { text(it.second) }.orEmpty()
        val steps = thread.filter { it.first == 4 }.take(STEPS).mapNotNull { (_, v) -> (v as? ByteArray)?.let(::step) }
        if (steps.isEmpty() && reason.isBlank()) return null
        return buildString {
            append("Thread: ").append(name).append('\n')
            if (reason.isNotBlank()) append("It said: ").append(reason.take(300)).append('\n')
            steps.forEachIndexed { i, s -> append('#').append(i).append(' ').append(s).append('\n') }
        }
    }

    private fun step(frame: ByteArray): String {
        var at = 0L; var function = ""; var file = ""; var build = ""
        for ((field, value) in Fields(frame)) when (field) {
            1 -> at = value as? Long ?: 0L
            4 -> function = text(value)
            6 -> file = text(value).substringAfterLast('/')
            8 -> build = text(value)
        }
        return java.lang.Long.toHexString(at) + " " + file + (if (function.isEmpty()) "" else " ($function)") + (if (build.isEmpty()) "" else " [${build.take(16)}]")
    }

    private fun text(value: Any): String = (value as? ByteArray)?.toString(Charsets.UTF_8).orEmpty()

    /** The fields of one message, in order: a number as Long, all else as its bytes. Ends where it can't be read on. */
    private class Fields(private val bytes: ByteArray) : Iterable<Pair<Int, Any>> {
        override fun iterator() = iterator {
            var at = 0
            fun number(): Long? {
                var n = 0L
                for (i in 0 until 10) {
                    val b = bytes.getOrNull(at++)?.toInt() ?: return null
                    n = n or ((b and 0x7f).toLong() shl (7 * i))
                    if (b and 0x80 == 0) return n
                }
                return null
            }
            while (at < bytes.size) {
                val key = number() ?: break
                val field = (key ushr 3).toInt()
                when ((key and 7).toInt()) {
                    0 -> yield(field to (number() ?: break))
                    1 -> at += 8
                    2 -> {
                        val size = number() ?: break
                        if (size < 0 || size > bytes.size - at) break
                        yield(field to bytes.copyOfRange(at, at + size.toInt()))
                        at += size.toInt()
                    }
                    5 -> at += 4
                    else -> break
                }
            }
        }
    }
}
