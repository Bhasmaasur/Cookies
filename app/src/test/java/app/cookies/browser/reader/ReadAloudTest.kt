package app.cookies.browser.reader

import android.os.Looper
import android.speech.tts.TextToSpeech
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTextToSpeech

/** The phone's voice takes a moment to be there, and may not be there at all. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class ReadAloudTest {
    private val said = ArrayList<String>()
    private lateinit var voice: ReadAloud
    private val texts = listOf("One.", "Two.", "Three.")

    @Before fun setUp() { voice = ReadAloud(RuntimeEnvironment.getApplication()).apply { problem = { said += it } } }

    private fun phone() = ShadowTextToSpeech.getLastTextToSpeechInstance()
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()
    private fun setUpVoice(status: Int = TextToSpeech.SUCCESS) { shadowOf(phone()).onInitListener.onInit(status); idle() }

    @Test fun readsToTheEnd() {
        voice.start(texts, "", 0)
        assertEquals(ReadAloud.State.STARTING, voice.state)
        setUpVoice()
        assertEquals(texts, shadowOf(phone()).spokenTextList)
        assertEquals("it's over", ReadAloud.State.OFF, voice.state)
        assertEquals(2, voice.at)
    }

    /** Stop, and Listen again, before the voice was there: it stood at "reading" for good. */
    @Test fun stoppedAndStartedAgainWhileTheVoiceIsBeingSetUp() {
        voice.start(texts, "", 0)
        voice.stop()
        voice.start(texts, "", 1)
        assertEquals("still being set up", ReadAloud.State.STARTING, voice.state)
        setUpVoice()
        assertEquals(listOf("Two.", "Three."), shadowOf(phone()).spokenTextList)
        assertEquals("it hears how far it is", 2, voice.at)
        assertEquals(ReadAloud.State.OFF, voice.state)
        assertTrue("$said", said.isEmpty())
    }

    @Test fun stoppedForGoodWhileTheVoiceIsBeingSetUp() {
        voice.start(texts, "", 0)
        voice.stop()
        setUpVoice()
        assertEquals(ReadAloud.State.OFF, voice.state)
        assertTrue(shadowOf(phone()).spokenTextList.isEmpty())
        voice.start(texts, "", 2); idle()
        assertEquals(listOf("Three."), shadowOf(phone()).spokenTextList)
        assertEquals(2, voice.at)
    }

    @Test fun aVoicePutOnThePhoneLaterIsFound() {
        voice.start(texts, "", 0)
        val first = phone()
        setUpVoice(TextToSpeech.ERROR)
        assertEquals(1, said.size); assertEquals(ReadAloud.State.OFF, voice.state)
        voice.start(texts, "", 0)
        assertNotSame(first, phone())
        setUpVoice()
        assertEquals(texts, shadowOf(phone()).spokenTextList)
        assertEquals(1, said.size)
    }
}
