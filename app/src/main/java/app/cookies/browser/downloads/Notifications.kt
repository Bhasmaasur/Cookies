package app.cookies.browser.downloads

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import app.cookies.browser.R
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.compose.ui.graphics.toArgb
import app.cookies.browser.MainActivity
import app.cookies.browser.ui.CookieIcon
import app.cookies.browser.ui.formatBytes

object Notifications {
    const val CHANNEL_ACTIVE = "downloads_active"
    const val CHANNEL_DONE = "downloads_done"
    const val PROGRESS_ID = 1001
    const val CHANNEL_UPLOADS = "uploads_active"
    const val UPLOAD_ID = 1002

    /** The app icon's own colour, so with the logo a white cookie on blue. Black for the one icon without a look. */
    internal fun colour(context: Context) = (CookieIcon.last(context) ?: CookieIcon.STANDARD).look?.accent?.toArgb() ?: 0xFF000000.toInt()

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL_ACTIVE, "Downloads in progress", NotificationManager.IMPORTANCE_LOW).apply {
            setShowBadge(false)
        })
        nm.createNotificationChannel(NotificationChannel(CHANNEL_UPLOADS, "Uploads in progress", NotificationManager.IMPORTANCE_LOW).apply {
            setShowBadge(false)
        })
        nm.createNotificationChannel(NotificationChannel(CHANNEL_DONE, "Finished downloads", NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun canNotify(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun post(context: Context, id: Int, notification: Notification) {
        if (!canNotify(context)) return
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission can change between the check and notify. Downloads still appear in the app.
        }
    }

    private fun openDownloads(context: Context) = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_DOWNLOADS, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** What's on the lock screen and in the list of notifications says nothing of what a private tab downloads. */
    private fun nameOf(item: DownloadItem) = if (item.isPrivate) PRIVATE else item.fileName
    const val PRIVATE = "Private download"

    fun progress(context: Context, items: List<DownloadItem>): Notification {
        val active = items.filter { it.isActive }
        val total = active.sumOf { it.totalBytes.coerceAtLeast(0) }
        val done = active.sumOf { it.downloadedBytes }
        val speed = active.sumOf { it.speed }
        val known = active.isNotEmpty() && active.all { it.totalBytes > 0 }
        val title = when (active.size) {
            0 -> "Finishing downloads"
            1 -> nameOf(active[0])
            else -> "Downloading ${active.size} files"
        }
        val text = buildString {
            append(formatBytes(done))
            if (known) append(" of ").append(formatBytes(total))
            if (speed > 0) append(" · ").append(formatBytes(speed)).append("/s")
        }
        val pauseAll = PendingIntent.getBroadcast(
            context, 1, Intent(context, DownloadActionReceiver::class.java).setAction(DownloadActionReceiver.ACTION_PAUSE_ALL),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_ACTIVE)
            .setSmallIcon(R.drawable.cookies_notification)
            .setColor(colour(context))
            .setContentTitle(title)
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setSilent(true)
            .setProgress(100, if (known && total > 0) (done * 100 / total).toInt() else 0, !known)
            .setContentIntent(openDownloads(context))
            .addAction(0, "Pause all", pauseAll)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    fun completed(context: Context, item: DownloadItem) {
        if (!canNotify(context)) return
        val uri = item.contentUri ?: return
        val view = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(uri), item.mime ?: "*/*")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(context, item.id.toInt(), view, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, CHANNEL_DONE)
            .setSmallIcon(R.drawable.cookies_notification)
            .setColor(colour(context))
            .setContentTitle(nameOf(item))
            .setContentText(item.note?.let { "$it · saved to Downloads/${MediaStoreSaver.FOLDER}" } ?: "Saved to Downloads/${MediaStoreSaver.FOLDER} · ${formatBytes(item.totalBytes)}")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        post(context, item.id.toInt(), n)
    }

    fun failed(context: Context, item: DownloadItem) {
        if (!canNotify(context)) return
        val n = NotificationCompat.Builder(context, CHANNEL_DONE)
            .setSmallIcon(R.drawable.cookies_notification)
            .setColor(colour(context))
            .setContentTitle(nameOf(item))
            .setContentText(item.error?.takeUnless { item.isPrivate } ?: "Download failed")
            .setContentIntent(openDownloads(context))
            .setAutoCancel(true)
            .build()
        post(context, item.id.toInt(), n)
    }

    fun update(context: Context, n: Notification, id: Int = PROGRESS_ID) {
        post(context, id, n)
    }

    /** Neither the site nor the files are named: a private tab's upload looks the same. */
    fun uploading(context: Context, u: UploadKeeper): Notification = NotificationCompat.Builder(context, CHANNEL_UPLOADS)
        .setSmallIcon(R.drawable.cookies_notification)
        .setColor(colour(context))
        .setContentTitle("Uploading")
        .setContentText(formatBytes(u.total) + " sent" + if (u.speed > 0) " · ${formatBytes(u.speed)}/s" else "")
        .setOnlyAlertOnce(true)
        .setOngoing(true)
        .setSilent(true)
        .setProgress(0, 0, true)
        .setContentIntent(PendingIntent.getActivity(
            context, 2, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ))
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .build()
}
