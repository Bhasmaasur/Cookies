package app.cookies.browser.grabber

import java.util.Optional

/**
 * What an address was worked out to mean. The Grabber groups what it found again with every size it learns, while you
 * scroll, so each address is read once. Any thread; the ones not asked for longest go when there are [most].
 */
internal class Memo<V : Any>(private val most: Int = 4_000) {
    private val known = object : LinkedHashMap<String, Optional<V>>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Optional<V>>?) = size > most
    }

    fun of(address: String, read: (String) -> V?): V? {
        synchronized(known) { known[address]?.let { return it.orElse(null) } }
        val v = read(address)
        synchronized(known) { known[address] = Optional.ofNullable(v) }
        return v
    }
}
