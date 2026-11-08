package com.open.snaptube.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.open.snaptube.MainActivity
import com.open.snaptube.R
import com.open.snaptube.domain.model.DownloadType

/**
 * All download notifications: progress (with cancel action), finished (tap to open app)
 * and errored (tap to open app, message carries the yt-dlp error).
 */
object Notifications {
    const val CHANNEL_ID = "downloads"
    const val ACTION_CANCEL_DOWNLOAD = "com.open.snaptube.action.CANCEL_DOWNLOAD"
    const val EXTRA_DOWNLOAD_ID = "downloadId"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_downloads),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notif_channel_downloads_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun contentIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun cancelIntent(context: Context, downloadId: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context, downloadId.toInt(),
            Intent(context, CancelDownloadReceiver::class.java).apply {
                action = ACTION_CANCEL_DOWNLOAD
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun progress(
        context: Context,
        downloadId: Long,
        title: String,
        type: DownloadType,
        percent: Int,
        line: String,
    ): Notification =
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("${type.name.lowercase()}: $title")
            .setContentText(line.take(120))
            .setProgress(100, percent.coerceIn(0, 100), percent < 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent(context))
            .addAction(0, context.getString(R.string.cancel), cancelIntent(context, downloadId))
            .build()

    fun finished(
        context: Context,
        downloadId: Long,
        title: String,
        path: String?,
    ): Notification =
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(context.getString(R.string.notif_download_finished))
            .setContentText(path?.substringAfterLast('/') ?: title)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context))
            .build()

    fun errored(
        context: Context,
        downloadId: Long,
        title: String,
        message: String?,
    ): Notification =
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(context.getString(R.string.notif_download_error))
            .setContentText(message?.take(150) ?: title)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message?.take(2000) ?: title))
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context))
            .build()

    fun cancelled(context: Context, title: String): Notification =
        NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(context.getString(R.string.notif_download_cancelled))
            .setContentText(title)
            .setAutoCancel(true)
            .build()

    fun cancelProgress(context: Context, downloadId: Long) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(downloadId.toInt())
    }
}

/** Notification cancel button -> kills the yt-dlp process tree for that download id. */
class CancelDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Notifications.ACTION_CANCEL_DOWNLOAD) return
        val downloadId = intent.getLongExtra(Notifications.EXTRA_DOWNLOAD_ID, -1)
        if (downloadId <= 0) return
        val killed = com.open.snaptube.download.DownloadWorker.cancel(downloadId)
        android.util.Log.i("CancelDownloadReceiver", "cancel requested for $downloadId, killed=$killed")
    }
}
