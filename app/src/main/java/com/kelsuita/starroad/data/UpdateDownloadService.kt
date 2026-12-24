package com.kelsuita.starroad.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.kelsuita.starroad.MainActivity
import com.kelsuita.starroad.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class UpdateDownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var downloading = false
    private var generation = 0

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundCompat(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, ProgressId, notification, type)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        if (intent?.action == ActionCancel) {
            AppUpdates.cancelDownload(this)
            cancelNotification(ProgressId)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        val release = AppUpdates.downloadingRelease
        if (downloading) {
            if (release != null) {
                val p = (AppUpdates.download.value as? AppUpdates.Download.Running)?.progress ?: 0f
                startForegroundCompat(progressNotification(release, p))
            }
            return START_NOT_STICKY
        }
        if (release == null) {
            startForegroundCompat(failedNotification())
            AppUpdates.finishDownload(false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
            return START_NOT_STICKY
        }
        downloading = true
        val run = ++generation
        startForegroundCompat(progressNotification(release, 0f))
        scope.launch {
            var success = false
            try {
                AppUpdates.downloadApk(applicationContext, release) { value ->
                    AppUpdates.publishProgress(value)
                    notify(ProgressId, progressNotification(release, value))
                }
                success = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                success = false
            }
            downloading = false
            if (isActive && run == generation) {
                AppUpdates.finishDownload(success)
                stopForeground(STOP_FOREGROUND_DETACH)
                cancelNotification(ProgressId)
                notify(ResultId, if (success) doneNotification(release) else failedNotification())
            }
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            ChannelId,
            tr("about.update_channel"),
            NotificationManager.IMPORTANCE_LOW,
        ).apply { setShowBadge(false) }
        manager.createNotificationChannel(channel)
    }

    private fun progressNotification(release: AppUpdates.ReleaseInfo, progress: Float): Notification {
        val percent = (progress * 100).toInt().coerceIn(0, 100)
        return Notification.Builder(this, ChannelId)
            .setSmallIcon(R.drawable.ic_notification_starroad)
            .setContentTitle(tr("about.update_downloading", release.versionName))
            .setContentText(tr("about.update_download_progress", percent))
            .setProgress(100, percent, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(activityIntent(AppUpdates.EXTRA_OPEN_UPDATE, 11))
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, R.drawable.ic_notification_starroad),
                    tr("common.cancel"),
                    cancelIntent(),
                ).build(),
            )
            .build()
    }

    private fun doneNotification(release: AppUpdates.ReleaseInfo): Notification =
        Notification.Builder(this, ChannelId)
            .setSmallIcon(R.drawable.ic_notification_starroad)
            .setContentTitle(tr("about.update_download_done", release.versionName))
            .setContentText(tr("about.update_tap_install"))
            .setAutoCancel(true)
            .setContentIntent(activityIntent(AppUpdates.EXTRA_INSTALL_UPDATE, 12))
            .build()

    private fun failedNotification(): Notification =
        Notification.Builder(this, ChannelId)
            .setSmallIcon(R.drawable.ic_notification_starroad)
            .setContentTitle(tr("about.update_download_failed"))
            .setContentText(tr("about.update_tap_retry"))
            .setAutoCancel(true)
            .setContentIntent(activityIntent(AppUpdates.EXTRA_OPEN_UPDATE, 13))
            .build()

    private fun cancelIntent(): PendingIntent {
        val intent = Intent(this, UpdateDownloadService::class.java).apply { action = ActionCancel }
        return PendingIntent.getService(
            this,
            14,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun activityIntent(extra: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            putExtra(extra, true)
        }
        return PendingIntent.getActivity(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun notify(id: Int, notification: Notification) {
        getSystemService(NotificationManager::class.java)?.notify(id, notification)
    }

    private fun cancelNotification(id: Int) {
        getSystemService(NotificationManager::class.java)?.cancel(id)
    }

    private companion object {
        const val ChannelId = "update_download"
        const val ProgressId = 4102
        const val ResultId = 4103
        const val ActionCancel = "com.kelsuita.starroad.CANCEL_UPDATE_DOWNLOAD"
    }
}
