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
            .setContentTitle(title)
            .setContentText(line.take(120))
            .setProgress(100, percent.coerceIn(0, 100), percent < 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent(context))
            .addAction(0, context.getString(R.string.cancel), cancelIntent(context, downloadId))
            .build()

    /** Tap opens the published file (content:// uri); falls back to opening the app. */
    fun finished(
        context: Context,
        downloadId: Long,
        title: String,
        output: String?,
    ): Notification {
        val openIntent: PendingIntent = runCatching {
            if (output != null && output.startsWith("content://")) {
                val uri = android.net.Uri.parse(output)
                val mime = context.contentResolver.getType(uri) ?: "*/*"
                PendingIntent.getActivity(
                    context, downloadId.toInt(),
                    Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            } else {
                null
            }
        }.getOrNull() ?: contentIntent(context)
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(context.getString(R.string.notif_download_finished))
            .setContentText(output?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: title)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()
    }

    /** Content text = localized friendly line; the raw yt-dlp text stays in the expanded style. */
    fun errored(
        context: Context,
        downloadId: Long,
        title: String,
        message: String?,
    ): Notification {
        val (kind, technical) = com.open.snaptube.download.FriendlyError.parseStored(message)
        val friendly = when (kind) {
            com.open.snaptube.download.FriendlyError.Kind.LOGIN_REQUIRED -> R.string.err_login_required
            com.open.snaptube.download.FriendlyError.Kind.UNAVAILABLE -> R.string.err_unavailable
            com.open.snaptube.download.FriendlyError.Kind.UNSUPPORTED -> R.string.err_unsupported
            com.open.snaptube.download.FriendlyError.Kind.NETWORK -> R.string.err_network
            com.open.snaptube.download.FriendlyError.Kind.OUTDATED_ENGINE -> R.string.err_outdated
            com.open.snaptube.download.FriendlyError.Kind.UNKNOWN, null -> R.string.err_unknown
        }
        val body = context.getString(friendly)
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle(context.getString(R.string.notif_download_error))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$body\n\n${technical.take(1500)}"))
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context))
            .build()
    }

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
