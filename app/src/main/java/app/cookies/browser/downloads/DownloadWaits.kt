package app.cookies.browser.downloads

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import app.cookies.browser.CookiesApp
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What a download in the queue is waiting for, besides its turn. */
enum class Waits { NETWORK, WIFI, LATER }

/** When a download may begin: at once, not before [at], or with the next Wi-Fi. */
data class Start(val at: Long = 0L, val onWifi: Boolean = false) {
    companion object {
        val NOW = Start()

        /** The next time the clock shows [hour] o'clock. */
        fun nextAt(hour: Int, now: java.time.ZonedDateTime = java.time.ZonedDateTime.now()): Start {
            val today = now.toLocalDate().atTime(hour, 0).atZone(now.zone)
            return Start((if (today.isAfter(now)) today else today.plusDays(1)).toInstant().toEpochMilli())
        }
    }
}

/** Whether the phone is online, and whether that costs: tells when either changes. */
interface NetworkWatch {
    val online: Boolean
    /** Mobile data, or a Wi-Fi network marked as metered. */
    val metered: Boolean
    fun onChange(changed: () -> Unit)
}

/** The phone's own word on it. [onChange] is called on whichever thread Android likes. */
class PhoneNetwork(context: Context) : NetworkWatch {
    private val manager = context.getSystemService(ConnectivityManager::class.java)
    @Volatile override var online = true; private set
    @Volatile override var metered = false; private set
    private var tell: () -> Unit = {}
    private var watching = false

    private fun read(c: NetworkCapabilities?) {
        val on = c != null && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val costs = c != null && !c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) &&
            !(android.os.Build.VERSION.SDK_INT >= 30 && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_TEMPORARILY_NOT_METERED))
        if (on == online && costs == metered) return
        online = on
        metered = costs
        tell()
    }

    override fun onChange(changed: () -> Unit) {
        tell = changed
        if (watching) return
        runCatching {
            // (A network Android says nothing more about still counts as one.)
            val now = manager?.activeNetwork
            if (now == null) read(null) else manager.getNetworkCapabilities(now)?.let(::read)
            manager?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = read(caps)
                // Only told when no other network takes over. (Asking for the active one here still names the lost one.)
                override fun onLost(network: Network) = read(null)
            })
            watching = true
        }
    }
}

/** Keeps all downloads together under a speed: whoever has taken more than its share of the second waits a moment. */
class Pace {
    /** Bytes in a second; 0 for as fast as it goes. */
    @Volatile var most = 0L
    private var freeAt = 0L

    /** [n] bytes have come in. */
    suspend fun took(n: Int) {
        val rate = most
        if (rate <= 0) return
        val wait = synchronized(this) {
            val now = System.nanoTime()
            freeAt = maxOf(freeAt, now - 150_000_000L) + n * 1_000_000_000L / rate
            freeAt - now
        }
        if (wait > 1_000_000L) delay(minOf(wait / 1_000_000L, 5_000L))
    }

    companion object {
        /** The choices, in KB a second. */
        val CHOICES = listOf(0, 256, 512, 1024, 2048, 5120)
        fun label(kb: Int): String = when {
            kb <= 0 -> "Off"
            kb < 1024 -> "$kb KB a second"
            else -> "${kb / 1024} MB a second"
        }
    }
}

/**
 * Carries on with waiting downloads while Cookies isn't open: Android starts this when the network they need is there, or
 * their time has come. If it stops the work before they're done, it starts it again later, and they go on where they were.
 */
class DownloadWaiter : JobService() {
    private val scope = MainScope()

    override fun onStartJob(params: JobParameters): Boolean {
        val downloads = CookiesApp.instance.downloads
        atWork += params.jobId
        downloads.resumeInterrupted()
        downloads.wake()
        if (!downloads.hasActive()) {
            atWork -= params.jobId
            // Once this job has ended (planned from here, it would be the same one, and stopped). There was nothing to do: not again at once.
            scope.launch { downloads.planAhead(NOTHING_TO_DO_MS) }
            return false
        }
        scope.launch {
            while (downloads.hasActive()) delay(1_000)
            atWork -= params.jobId
            jobFinished(params, false)
            downloads.planAhead()
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean { atWork -= params.jobId; return true }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        /** For those that wait for a time or for any network, and for those that wait for Wi-Fi. */
        internal const val ID = 7301
        internal const val WIFI_ID = 7302
        private const val NOTHING_TO_DO_MS = 60_000L

        /**
         * Which of the two is running. Android stops a running job when it's planned anew or called off: the downloads it had
         * just begun stood still again.
         */
        internal val atWork = HashSet<Int>()

        /** Asks to be started for [items], if any of them waits for something, but not within [soonest] ms. */
        fun plan(context: Context, items: List<DownloadItem>, now: Long = System.currentTimeMillis(), soonest: Long = 1_000L) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            val (wifi, others) = items.filter { it.status == DownloadStatus.QUEUED && it.waits != null }.partition { it.waits == Waits.WIFI }
            // One for both was started on mobile data for a download that waits for Wi-Fi, had nothing to do, and was planned again,
            // every second, for as long as another one waited for its time.
            plan(context, scheduler, WIFI_ID, JobInfo.NETWORK_TYPE_UNMETERED, wifi, now, soonest)
            plan(context, scheduler, ID, JobInfo.NETWORK_TYPE_ANY, others, now, soonest)
        }

        private fun plan(context: Context, scheduler: JobScheduler, id: Int, network: Int, waiting: List<DownloadItem>, now: Long, soonest: Long) {
            if (id in atWork) return
            runCatching {
                if (waiting.isEmpty()) { scheduler.cancel(id); return }
                val job = JobInfo.Builder(id, ComponentName(context, DownloadWaiter::class.java))
                    .setRequiredNetworkType(network)
                    .setMinimumLatency((waiting.minOf { it.startAt } - now).coerceAtLeast(soonest))
                scheduler.schedule(job.build())
            }
        }
    }
}

/** Several links in one go. */
object ManyLinks {
    const val MOST = 100

    /**
     * The links in [text], each once: one to a line, or among other words. "https://example.com/part[01-12].zip" stands for
     * twelve of them. Empty when there's only one plain link in it.
     */
    fun read(text: String): List<String> {
        val found = LINK.findAll(text).map { it.value.trimEnd('.', ',', ';', ')', '"', '\'', '>', '\u201d') }.toList()
        val all = found.flatMap(::spelledOut).distinct().take(MOST)
        return if (all.size < 2) emptyList() else all
    }

    private val LINK = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
    private val RANGE = Regex("""\[(\d{1,6})-(\d{1,6})]""")

    private fun spelledOut(link: String): List<String> {
        val m = RANGE.find(link) ?: return listOf(link)
        val (from, to) = m.destructured
        val a = from.toInt()
        val b = to.toInt()
        if (b < a || b - a >= MOST) return listOf(link)
        return (a..b).map { link.replaceRange(m.range, it.toString().padStart(from.length, '0')) }
    }
}
