package app.cookies.browser.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import app.cookies.browser.CookiesApp
import app.cookies.browser.MainActivity
import app.cookies.browser.R
import java.util.concurrent.Executors

/**
 * Background play: a media-playback foreground service, so Android lets a page play on when you
 * leave Cookies or the screen turns off, with its notification (play and pause, 10 seconds back
 * and forward, previous and next when the site has them), lock-screen controls and headset
 * buttons. It pauses when headphones are unplugged. Paused for a few minutes, it goes away.
 *
 * It never asks Android for audio focus. WebView's player already holds it while a page plays (and
 * gives way to calls and other apps by itself); a second request from the same app took it away
 * from WebView, which paused the video a moment after every start (1.16.0, on YouTube and
 * everywhere else).
 */
class MediaPlaybackService : Service() {
    companion object {
        @Volatile var instance: MediaPlaybackService? = null
            private set
        const val CHANNEL = "media_playback"
        const val NOTIFICATION_ID = 4107
        const val ACTION_PLAY_PAUSE = "app.cookies.browser.media.PLAY_PAUSE"
        const val ACTION_BACK = "app.cookies.browser.media.BACK"
        const val ACTION_FORWARD = "app.cookies.browser.media.FORWARD"
        const val ACTION_NEXT = "app.cookies.browser.media.NEXT"
        const val ACTION_PREVIOUS = "app.cookies.browser.media.PREVIOUS"
        const val ACTION_STOP = "app.cookies.browser.media.STOP"
        /** How long the notification stays after a pause, for picking up again from the lock screen. */
        const val PAUSED_KEEP_MS = 5 * 60_000L
        private const val SKIP_SECONDS = 10

        /** A button for the notification or the floating window. */
        fun pending(context: Context, action: String): PendingIntent = PendingIntent.getService(
            context, action.hashCode(), Intent(context, MediaPlaybackService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private val hub get() = CookiesApp.instance.media
    private val main = Handler(Looper.getMainLooper())
    private val artLoader = Executors.newSingleThreadExecutor()
    private lateinit var session: MediaSession
    private var art: Pair<String, Bitmap?>? = null
    private var artLoading: String? = null
    private var pausedSince = 0L

    private val expire = Runnable { if (hub.now?.playing != true) finish() }

    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) hub.pause()
        }
    }

    private val callbacks = object : MediaSession.Callback() {
        override fun onPlay() = hub.play()
        override fun onPause() = hub.pause()
        override fun onStop() { hub.pause(); finish() }
        override fun onSeekTo(pos: Long) { hub.seekTo(pos / 1000.0) }
        override fun onFastForward() { hub.seekBy(SKIP_SECONDS) }
        override fun onRewind() { hub.seekBy(-SKIP_SECONDS) }
        override fun onSkipToNext() { hub.command("next") }
        override fun onSkipToPrevious() { hub.command("prev") }
        override fun onCustomAction(action: String, extras: Bundle?) {
            when (action) { ACTION_BACK -> hub.seekBy(-SKIP_SECONDS); ACTION_FORWARD -> hub.seekBy(SKIP_SECONDS) }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Playing media", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Controls for videos and music playing in Cookies"
                setShowBadge(false)
            },
        )
        session = MediaSession(this, "Cookies").apply { setCallback(callbacks, main); isActive = true }
        runCatching { ContextCompat.registerReceiver(this, noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Android wants the notification up right after the service was started, whatever happens next.
        foreground(build(hub.now))
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> hub.playPause()
            ACTION_BACK -> hub.seekBy(-SKIP_SECONDS)
            ACTION_FORWARD -> hub.seekBy(SKIP_SECONDS)
            ACTION_NEXT -> hub.command("next")
            ACTION_PREVIOUS -> hub.command("prev")
            ACTION_STOP -> { hub.pause(); finish(); return START_NOT_STICKY }
        }
        update()
        return START_NOT_STICKY
    }

    /** Shows what's playing now (the hub calls this whenever it changes). */
    fun update() {
        val n = hub.now
        if (n == null || !hub.wantsService) { finish(); return }
        session.setMetadata(metadata(n))
        session.setPlaybackState(state(n))
        main.removeCallbacks(expire)
        if (n.playing) {
            pausedSince = 0L
        } else {
            if (pausedSince == 0L) pausedSince = SystemClock.elapsedRealtime()
            val left = PAUSED_KEEP_MS - (SystemClock.elapsedRealtime() - pausedSince)
            if (left <= 0) { finish(); return }
            main.postDelayed(expire, left)
        }
        foreground(build(n))
        loadArt(n.artwork)
    }

    /** Takes the notification down and stops. */
    fun finish() {
        main.removeCallbacks(expire)
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Swiped away from Recents: the pages go with it.
        hub.pause()
        finish()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        instance = null
        main.removeCallbacksAndMessages(null)
        runCatching { unregisterReceiver(noisy) }
        session.release()
        artLoader.shutdownNow()
        super.onDestroy()
    }

    private fun foreground(n: Notification) {
        runCatching { startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) }
            .onFailure { runCatching { getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, n) } }
    }

    /** The app's icon stands in for what has no picture of its own, or hasn't got it yet. */
    private val logo: Bitmap? by lazy {
        val icon = app.cookies.browser.ui.CookieIcon.last(this) ?: app.cookies.browser.ui.CookieIcon.STANDARD
        runCatching { BitmapFactory.decodeResource(resources, icon.art, BitmapFactory.Options().apply { inScaled = false }) }.getOrNull()
    }
    private fun artFor(n: NowPlaying): Bitmap? = art?.takeIf { it.first == n.artwork }?.second ?: logo

    private fun metadata(n: NowPlaying): MediaMetadata = MediaMetadata.Builder().apply {
        putString(MediaMetadata.METADATA_KEY_TITLE, n.title.ifBlank { n.site })
        putString(MediaMetadata.METADATA_KEY_ARTIST, n.artist.ifBlank { n.site })
        putString(MediaMetadata.METADATA_KEY_ALBUM, n.site)
        if (n.hasDuration) putLong(MediaMetadata.METADATA_KEY_DURATION, (n.duration * 1000).toLong())
        artFor(n)?.let { putBitmap(MediaMetadata.METADATA_KEY_ART, it) }
    }.build()

    private fun state(n: NowPlaying): PlaybackState {
        var actions = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_STOP or PlaybackState.ACTION_FAST_FORWARD or PlaybackState.ACTION_REWIND
        if (n.hasDuration) actions = actions or PlaybackState.ACTION_SEEK_TO
        if (n.hasNext) actions = actions or PlaybackState.ACTION_SKIP_TO_NEXT
        if (n.hasPrevious) actions = actions or PlaybackState.ACTION_SKIP_TO_PREVIOUS
        val now = SystemClock.elapsedRealtime()
        return PlaybackState.Builder()
            .setActions(actions)
            .setState(if (n.playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, (n.positionAt(now) * 1000).toLong(), if (n.playing) n.rate else 0f, now)
            .apply {
                // Android 13 and later draw these where previous and next would be, when the site has none.
                if (!n.hasPrevious) addCustomAction(PlaybackState.CustomAction.Builder(ACTION_BACK, "Back $SKIP_SECONDS seconds", android.R.drawable.ic_media_rew).build())
                if (!n.hasNext) addCustomAction(PlaybackState.CustomAction.Builder(ACTION_FORWARD, "Forward $SKIP_SECONDS seconds", android.R.drawable.ic_media_ff).build())
            }
            .build()
    }

    private fun button(icon: Int, title: String, action: String) =
        Notification.Action.Builder(Icon.createWithResource(this, icon), title, pending(this, action)).build()

    private fun build(n: NowPlaying?): Notification {
        val b = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.cookies_notification)
            .setColor(app.cookies.browser.downloads.Notifications.colour(this))
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
        if (n == null) return b.setContentTitle("Cookies").build()
        val open = Intent(this, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_TAB, n.tabId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        b.setContentTitle(n.title.ifBlank { n.site })
            .setContentText(n.artist.ifBlank { n.site })
            .setContentIntent(PendingIntent.getActivity(this, 1, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            .setDeleteIntent(pending(this, ACTION_STOP))
        artFor(n)?.let { b.setLargeIcon(it) }
        val buttons = ArrayList<Notification.Action>()
        if (n.hasPrevious) buttons += button(android.R.drawable.ic_media_previous, "Previous", ACTION_PREVIOUS)
        buttons += button(android.R.drawable.ic_media_rew, "Back $SKIP_SECONDS seconds", ACTION_BACK)
        val play = buttons.size
        buttons += if (n.playing) button(android.R.drawable.ic_media_pause, "Pause", ACTION_PLAY_PAUSE)
        else button(android.R.drawable.ic_media_play, "Play", ACTION_PLAY_PAUSE)
        buttons += button(android.R.drawable.ic_media_ff, "Forward $SKIP_SECONDS seconds", ACTION_FORWARD)
        if (n.hasNext) buttons += button(android.R.drawable.ic_media_next, "Next", ACTION_NEXT)
        buttons.forEach { b.addAction(it) }
        b.setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(play - 1, play, play + 1))
        return b.build()
    }

    /** The site's cover art or video picture, small, fetched once per address. */
    private fun loadArt(url: String) {
        if (url.isEmpty() || art?.first == url || artLoading == url) return
        artLoading = url
        runCatching {
            artLoader.execute {
                val bmp = runCatching {
                    val req = okhttp3.Request.Builder().url(url).header("User-Agent", app.cookies.browser.browser.WebViewFactory.userAgent(this, false)).build()
                    CookiesApp.instance.http.newCall(req).execute().use { r ->
                        val bytes = r.body?.takeIf { r.isSuccessful && (it.contentLength() in 1..8_000_000 || it.contentLength() < 0) }?.bytes() ?: return@use null
                        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
                        var sample = 1
                        while (maxOf(o.outWidth, o.outHeight) / (sample * 2) >= 512) sample *= 2
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                    }
                }.getOrNull()
                main.post {
                    if (artLoading == url) artLoading = null
                    art = url to bmp
                    if (instance === this && hub.now?.artwork == url) update()
                }
            }
        }
    }
}
