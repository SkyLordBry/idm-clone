package com.antigem.idmclone.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.antigem.idmclone.MainActivity
import com.antigem.idmclone.R
import com.antigem.idmclone.util.Actions
import com.antigem.idmclone.util.Notif
import com.antigem.idmclone.util.formatSpeed

object NotificationHelper {
    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                Notif.CHANNEL_PROGRESS,
                context.getString(R.string.notification_channel_progress),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Live download progress" }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                Notif.CHANNEL_COMPLETE,
                context.getString(R.string.notification_channel_complete),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Finished downloads"
                enableVibration(false)
            }
        )
    }

    private fun flags(): Int =
        android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE

    private fun openApp(context: Context): android.app.PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return android.app.PendingIntent.getActivity(context, 0, intent, flags())
    }

    private fun serviceAction(context: Context, action: String, id: Long): android.app.PendingIntent {
        val intent = Intent(context, DownloadService::class.java).apply {
            this.action = action
            putExtra(Actions.EXTRA_ID, id)
        }
        val requestCode = action.hashCode() xor id.toInt()
        return android.app.PendingIntent.getService(context, requestCode, intent, flags())
    }

    fun progress(
        context: Context,
        fileName: String,
        progress: Float,
        speed: Float,
        id: Long,
        paused: Boolean
    ): Notification {
        val percent = (progress * 100).toInt().coerceIn(0, 100)
        return NotificationCompat.Builder(context, Notif.CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(fileName)
            .setContentText(
                if (paused) "Paused · $percent%"
                else "$percent% · ${formatSpeed(speed)}"
            )
            .setProgress(100, percent, progress <= 0f && !paused)
            .setOngoing(!paused)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp(context))
            .addAction(
                if (paused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                if (paused) "Resume" else "Pause",
                serviceAction(context, if (paused) Actions.ACTION_RESUME else Actions.ACTION_PAUSE, id)
            )
            .addAction(
                android.R.drawable.ic_delete, "Cancel",
                serviceAction(context, Actions.ACTION_CANCEL, id)
            )
            .build()
    }

    fun complete(
        context: Context,
        fileName: String,
        id: Long,
        shareUri: Uri?,
        sound: Boolean,
        vibrate: Boolean
    ): Notification {
        val builder = NotificationCompat.Builder(context, Notif.CHANNEL_COMPLETE)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle("Download complete")
            .setContentText(fileName)
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
        if (sound) {
            builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
        }
        if (vibrate) builder.setVibrate(longArrayOf(0, 200, 100, 200))
        if (shareUri != null) {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            builder.addAction(
                android.R.drawable.ic_menu_share, "Share",
                android.app.PendingIntent.getActivity(
                    context, id.toInt(), Intent.createChooser(share, "Share file"), flags()
                )
            )
        }
        return builder.build()
    }

    fun failed(context: Context, fileName: String, error: String?, id: Long): Notification =
        NotificationCompat.Builder(context, Notif.CHANNEL_COMPLETE)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle("Download failed")
            .setContentText("$fileName · ${error ?: "Unknown error"}")
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .addAction(
                android.R.drawable.ic_media_play, "Retry",
                serviceAction(context, Actions.ACTION_RESUME, id)
            )
            .build()

    fun combined(context: Context, count: Int, progress: Float): Notification =
        NotificationCompat.Builder(context, Notif.CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle("1DM Clone")
            .setContentText(
                if (count == 0) "Ready · no active downloads"
                else "$count active · ${(progress * 100).toInt()}%"
            )
            .setOngoing(count > 0)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp(context))
            .build()

    /** Wrapped so a missing POST_NOTIFICATIONS permission can never crash a download. */
    fun notify(context: Context, id: Int, notification: Notification) {
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }

    fun cancel(context: Context, id: Int) {
        runCatching { NotificationManagerCompat.from(context).cancel(id) }
    }
}
