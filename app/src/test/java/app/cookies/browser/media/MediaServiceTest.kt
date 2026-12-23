package app.cookies.browser.media

import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import app.cookies.browser.CookiesApp
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The media notification's service, with a page playing. 1.16.0 asked Android for audio focus here;
 * WebView's own player holds it while a page plays, so that took it away from WebView, which paused
 * the video a moment after every start. Never again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaServiceTest {
    private val playing = """{"t":"mp","s":1,"ti":"A video","ar":"A channel","d":1557,"p":1,"v":1,"w":1280,"h":720,"a":1,"n":0,"b":0,"u":"","r":"https://m.youtube.com/watch?v=x","x":0,"rt":1}"""

    @Test fun neverTakesAudioFocusFromThePage() {
        val app = ApplicationProvider.getApplicationContext<CookiesApp>()
        val sent = ArrayList<String>()
        app.media.report(NowPlaying.from(JSONObject(playing), 1, true, "m.youtube.com", 0)!!) { sent += it; true }
        val service = Robolectric.buildService(MediaPlaybackService::class.java).create().startCommand(0, 1).get()
        service.update()
        val audio = app.getSystemService(AudioManager::class.java)
        assertNull("the page's player keeps the sound", shadowOf(audio).lastAudioFocusRequest)
        assertNotNull("the notification is up", shadowOf(service).lastForegroundNotification)
        assertEquals("nothing paused the page", emptyList<String>(), sent)
        // Its buttons still reach the page.
        service.onStartCommand(android.content.Intent(app, MediaPlaybackService::class.java).setAction(MediaPlaybackService.ACTION_PLAY_PAUSE), 0, 2)
        assertEquals(listOf("mc:pause"), sent)
        service.finish()
    }
}
