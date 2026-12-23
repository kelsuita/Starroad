package com.kelsuita.starroad.data

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.kelsuita.starroad.MainActivity
import com.kelsuita.starroad.R

internal fun notificationsAllowed(context: Context): Boolean {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return false
    if (!manager.areNotificationsEnabled()) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false
    }
    return true
}

object UpdateNotifications {
    internal const val ChannelId = "app_updates"
    private const val LastNotifiedKey = "update_notified_release_key"
    private const val NotificationId = 4301
    private const val RequestCode = 4301

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            ChannelId,
            tr("notify.channel_update"),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = tr("notify.channel_update_desc") }
        manager.createNotificationChannel(channel)
    }

    fun showAvailable(context: Context, release: AppUpdates.ReleaseInfo) {
        if (!notificationsAllowed(context)) return
        val key = AppUpdates.releaseKey(release)
        val prefs = context.getSharedPreferences(PreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(LastNotifiedKey, null) == key) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            putExtra(AppUpdates.EXTRA_OPEN_UPDATE, true)
        }
        val pending = PendingIntent.getActivity(
            context,
            RequestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val body = tr("notify.update_notification_body")
        val notification = Notification.Builder(context, ChannelId)
            .setSmallIcon(R.drawable.ic_notification_starroad)
            .setContentTitle(tr("notify.update_notification_title", release.versionName))
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_STATUS)
            .setContentIntent(pending)
            .build()
        manager.notify(NotificationId, notification)
        prefs.edit().putString(LastNotifiedKey, key).apply()
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(NotificationId)
    }
}
