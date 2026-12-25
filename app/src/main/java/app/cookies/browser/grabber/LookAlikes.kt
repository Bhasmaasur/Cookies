package app.cookies.browser.grabber

/**
 * Puts pictures that look the same together, one at a time as they come in. Give it each picture once;
 * [add] says which family it belongs to, and [families] who belongs with whom so far.
 */
class LookAlikes {
    private class Member(val id: String, val look: PictureLook, val seconds: Double?)

    private val members = ArrayList<Member>()
    private val parent = HashMap<String, String>()

    @Synchronized fun knows(id: String) = id in parent

    private fun head(id: String): String { var x = id; while (parent.getValue(x) != x) x = parent.getValue(x); return x }

    /**
     * Adds a picture, or a video's frame with its length in [seconds]. True when it turned out to be like one already here.
     * Two videos can open with the same title card, so they have to be equally long too.
     */
    fun add(id: String, look: PictureLook, seconds: Double? = null, video: Boolean = false): Boolean {
        val others = synchronized(this) {
            if (id in parent) return false
            parent[id] = id
            members.toList()
        }
        if (video && (seconds == null || seconds <= 0)) return false
        val alike = others.filter { o ->
            (o.seconds != null) == video && (!video || kotlin.math.abs(o.seconds!! - seconds!!) <= maxOf(0.6, seconds * 0.01)) && PictureLook.same(look, o.look)
        }
        synchronized(this) {
            members += Member(id, look, if (video) seconds else null)
            for (o in alike) { val a = head(id); val b = head(o.id); if (a != b) parent[a] = b }
        }
        return alike.isNotEmpty()
    }

    /** Every picture that has company, with its family's name. */
    @Synchronized fun families(): Map<String, String> {
        val heads = parent.keys.associateWith { head(it) }
        val many = heads.values.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        return heads.filterValues { it in many }
    }
}
