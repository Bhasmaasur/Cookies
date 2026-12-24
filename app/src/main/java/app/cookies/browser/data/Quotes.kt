package app.cookies.browser.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

data class Quote(val text: String, val author: String, val meaning: String? = null, val lesson: Boolean = false)

/**
 * A fresh quote under the home greeting each time the app is opened.
 *
 * Quotes come from ZenQuotes (zenquotes.io) fifty at a time and are kept on the phone, so one
 * request covers dozens of opens and the quote shows at once, with no wait. The request goes
 * through Tor when Tor is on, like everything else. With nothing saved yet, or offline, a quote
 * from a small built-in collection is used.
 */
class QuoteStore(context: Context, private val http: OkHttpClient, private val scope: CoroutineScope) {
    private val prefs = context.getSharedPreferences("cookies_quotes", Context.MODE_PRIVATE)
    var current by mutableStateOf<Quote?>(null); private set
    @Volatile private var fetching = false
    private var pending = true

    fun onStart() { pending = true }

    /** One reading per foreground visit, including a return from private or locked mode. */
    fun showIfPending(enabled: Boolean) {
        if (pending && enabled) onAppOpened(true)
    }

    @Synchronized fun onAppOpened(enabled: Boolean) {
        if (!enabled) return
        pending = false
        val step = prefs.getLong("reading", 0L).coerceAtLeast(0L)
        val round = step / 3L
        val queue = load().toMutableList()
        fun pick(options: List<Quote>) = options[(round % options.size).toInt()]
        current = when (step % 3L) {
            0L -> pick(HomeReadings.verses)
            1L -> pick(HomeReadings.lessons)
            else -> if (queue.isNotEmpty()) queue.removeAt(0) else pick(builtIn)
        }
        prefs.edit().putLong("reading", step + 1L).apply()
        if (step % 3L == 2L) save(queue)
        if (queue.size < 10) refill()
    }

    @Synchronized private fun merge(fresh: List<Quote>) {
        save((load() + fresh.shuffled()).distinct().take(120))
    }

    private fun refill() {
        if (fetching) return
        fetching = true
        scope.launch(Dispatchers.IO) {
            try {
                val fresh = runCatching {
                    val req = Request.Builder().url(SOURCE).header("Accept", "application/json").build()
                    http.newCall(req).execute().use { resp -> if (resp.isSuccessful) parse(resp.body?.string() ?: "") else emptyList() }
                }.getOrDefault(emptyList())
                if (fresh.isNotEmpty()) {
                    merge(fresh)
                }
            } finally {
                fetching = false
            }
        }
    }

    private fun load(): List<Quote> = runCatching {
        val arr = JSONArray(prefs.getString(KEY, "[]"))
        (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { Quote(it.optString("q"), it.optString("a")) } }
            .filter { it.text.isNotBlank() }
    }.getOrDefault(emptyList())

    private fun save(list: List<Quote>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("q", it.text).put("a", it.author)) }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    companion object {
        const val SOURCE = "https://zenquotes.io/api/quotes"
        private const val KEY = "queue"

        /** Reads ZenQuotes' [{"q": text, "a": author}, …], dropping its rate-limit notices and very long quotes. */
        fun parse(json: String): List<Quote> {
            val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val text = o.optString("q").replace(Regex("\\s+"), " ").trim()
                val author = o.optString("a").trim()
                when {
                    text.isEmpty() || text.length > 220 -> null
                    author.contains("zenquotes", ignoreCase = true) -> null // "Too many requests" notices
                    else -> Quote(text, author.ifEmpty { "Unknown" })
                }
            }
        }

        val builtIn = listOf(
            Quote("The secret of getting ahead is getting started.", "Mark Twain"),
            Quote("Well done is better than well said.", "Benjamin Franklin"),
            Quote("Simplicity is the ultimate sophistication.", "Leonardo da Vinci"),
            Quote("It does not matter how slowly you go as long as you do not stop.", "Confucius"),
            Quote("What we think, we become.", "Buddha"),
            Quote("Knowing yourself is the beginning of all wisdom.", "Aristotle"),
            Quote("Nothing will work unless you do.", "Maya Angelou"),
            Quote("The best way out is always through.", "Robert Frost"),
            Quote("Quality is not an act, it is a habit.", "Aristotle"),
            Quote("Do what you can, with what you have, where you are.", "Theodore Roosevelt"),
            Quote("Be yourself; everyone else is already taken.", "Oscar Wilde"),
            Quote("The journey of a thousand miles begins with one step.", "Lao Tzu"),
            Quote("He who has a why to live can bear almost any how.", "Friedrich Nietzsche"),
            Quote("Act as if what you do makes a difference. It does.", "William James"),
            Quote("Little by little, one travels far.", "J.R.R. Tolkien"),
            Quote("Dwell on the beauty of life.", "Marcus Aurelius"),
            Quote("Happiness depends upon ourselves.", "Aristotle"),
            Quote("Turn your wounds into wisdom.", "Oprah Winfrey"),
            Quote("Wherever you go, go with all your heart.", "Confucius"),
            Quote("The obstacle is the path.", "Zen proverb"),
            Quote("Keep your face always toward the sunshine, and shadows will fall behind you.", "Walt Whitman"),
            Quote("In the middle of difficulty lies opportunity.", "Albert Einstein"),
            Quote("Courage is grace under pressure.", "Ernest Hemingway"),
            Quote("We become what we repeatedly do.", "Will Durant"),
        )
    }
}
