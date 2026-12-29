package app.cookies.browser.reader

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * Reads an article aloud with the phone's own voice, paragraph by paragraph. Nothing leaves the phone for it, unless the
 * voice you chose in Android's settings is one that works online.
 */
class ReadAloud(private val context: Context) {
    enum class State { OFF, STARTING, READING, PAUSED }

    var state by mutableStateOf(State.OFF); private set
    /** The part being read (what [start] was given, by number). */
    var at by mutableIntStateOf(0); private set
    var speed by mutableFloatStateOf(1f); private set
    /** What kept it from starting, in words for a message. */
    var problem: (String) -> Unit = {}

    private var parts: List<Pair<Int, String>> = emptyList()
    private var next = 0
    private var locale: Locale? = null
    private var tts: TextToSpeech? = null
    /** Android has set [tts] up: it can be spoken with. */
    private var ready = false
    /** Counts the times it was started over: a sentence that ends from before doesn't move the place. */
    private var round = 0
    private val main = Handler(Looper.getMainLooper())
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    // A call, or another player: it waits.
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { if (it == AudioManager.AUDIOFOCUS_LOSS || it == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) pause() }.build()

    /** Reads [texts] from the one numbered [from] on; [language] is what the page says it's written in. */
    fun start(texts: List<String>, language: String, from: Int) {
        parts = texts.flatMapIndexed { i, t -> pieces(t).map { i to it } }
        if (parts.isEmpty()) return
        locale = language.replace('_', '-').takeIf { it.isNotBlank() }?.let { Locale.forLanguageTag(it) }?.takeIf { it.language.isNotEmpty() }
        next = parts.indexOfFirst { it.first >= from }.coerceAtLeast(0)
        at = parts[next].first
        if (ready) { speak(); return }
        state = State.STARTING
        // Stopped while it was being set up, and started again: it reads as soon as it's there. (Spoken with before that, it
        // told nothing of how far it was, and the reading view stood at "reading" for good.)
        if (tts != null) return
        lateinit var mine: TextToSpeech
        mine = TextToSpeech(context.applicationContext) { status ->
            main.post {
                if (tts !== mine) return@post
                if (status != TextToSpeech.SUCCESS) {
                    // Let go of: once there's a voice on the phone, the next try finds it.
                    tts = null
                    mine.shutdown()
                    if (state == State.STARTING) { stop(); problem("Your phone has no voice to read with. Android\u2019s settings have one under \u201cText-to-speech\u201d") }
                    return@post
                }
                mine.setAudioAttributes(attributes)
                mine.setOnUtteranceProgressListener(listener)
                ready = true
                if (state == State.STARTING) speak()
            }
        }
        tts = mine
    }

    private val listener = object : UtteranceProgressListener() {
        override fun onStart(id: String) = moved(id) { i -> next = i; at = parts[i].first }
        override fun onDone(id: String) = moved(id) { i -> if (i == parts.lastIndex) stop() }
        @Deprecated("Deprecated in Java") override fun onError(id: String) = moved(id) { stop(); problem("The voice stopped reading") }
        override fun onError(id: String, code: Int) = moved(id) { stop(); problem(if (code == TextToSpeech.ERROR_NOT_INSTALLED_YET) "The voice for this language isn\u2019t on your phone yet" else "The voice stopped reading") }
        private fun moved(id: String, then: (Int) -> Unit) {
            val (r, i) = id.split(':').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 } ?: return
            main.post { if (r == round && state == State.READING && i in parts.indices) then(i) }
        }
    }

    private fun speak() {
        val engine = tts ?: return
        locale?.let { l -> if (engine.isLanguageAvailable(l) >= TextToSpeech.LANG_AVAILABLE) engine.language = l }
        engine.setSpeechRate(speed)
        audio?.requestAudioFocus(focus)
        round++
        engine.stop()
        state = State.READING
        for (i in next..parts.lastIndex) {
            val r = engine.speak(parts[i].second, if (i == next) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "$round:$i")
            if (r != TextToSpeech.SUCCESS) { stop(); problem("Your phone\u2019s voice couldn\u2019t start"); return }
        }
    }

    fun pause() { if (state == State.READING || state == State.STARTING) { round++; tts?.stop(); state = if (state == State.READING) State.PAUSED else State.OFF } }
    fun resume() { if (state == State.PAUSED) speak() }

    /** To the part numbered [part], or the next one there's something to read in. */
    fun goTo(part: Int) {
        if (state == State.OFF || parts.isEmpty()) return
        val was = state
        next = parts.indexOfFirst { it.first >= part }.let { if (it < 0) parts.lastIndex else it }
        at = parts[next].first
        if (was != State.STARTING) speak()
    }

    fun skip(forward: Boolean) {
        val here = at
        val to = if (forward) parts.firstOrNull { it.first > here } else parts.lastOrNull { it.first < here }
        goTo((to ?: return).first)
    }

    fun setPace(value: Float) {
        speed = value.coerceIn(0.5f, 3f)
        if (state == State.READING) speak()
    }

    fun stop() {
        round++
        tts?.stop()
        audio?.abandonAudioFocusRequest(focus)
        state = State.OFF
    }

    fun close() {
        stop()
        tts?.shutdown()
        tts = null
        ready = false
        parts = emptyList()
    }

    companion object {
        private const val MOST = 1_200

        /** [text] in pieces a voice takes at once, cut where sentences end: a long paragraph can be stopped and sped up on the way. */
        fun pieces(text: String, most: Int = MOST): List<String> {
            val all = text.replace('\n', ' ').trim()
            if (all.isEmpty()) return emptyList()
            if (all.length <= most) return listOf(all)
            val out = ArrayList<String>()
            var from = 0
            while (from < all.length) {
                var to = minOf(from + most, all.length)
                if (to < all.length) {
                    val cut = (to - 1 downTo from + most / 3).firstOrNull { i -> all[i] in ".!?\u0964\u3002\uff01\uff1f\u2026" && all.getOrNull(i + 1)?.let { it == ' ' || it.code > 0x3000 } == true }
                        ?: (to - 1 downTo from + most / 3).firstOrNull { all[it] == ' ' }
                    if (cut != null) to = cut + 1
                }
                all.substring(from, to).trim().let { if (it.isNotEmpty()) out.add(it) }
                from = to
            }
            return out
        }
    }
}
