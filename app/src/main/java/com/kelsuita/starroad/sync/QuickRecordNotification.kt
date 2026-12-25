package com.kelsuita.starroad.sync

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.kelsuita.starroad.MainActivity
import com.kelsuita.starroad.R
import com.kelsuita.starroad.data.ReminderSettings
import com.kelsuita.starroad.data.db.DatabaseSeeder
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.notificationsAllowed
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.DatePeriods
import com.kelsuita.starroad.domain.DetailFilterEngine
import com.kelsuita.starroad.domain.Money
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Ongoing silent notification bar providing quick-record, template, and search actions
 * plus live today/month spending summary (mirrors Xiaoxing's `AutoNotifySettingActivity`).
 */
object QuickRecordNotification {
    const val CHANNEL_QUICK_BAR = "starroad_quick_bar"
    private const val NOTIFICATION_ID = 9100

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_QUICK_BAR,
                tr("notify.quick_bar_channel"),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = tr("notify.quick_bar_summary")
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            },
        )
    }

    fun cancel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(NOTIFICATION_ID)
    }

    fun syncAsync(
        scope: CoroutineScope,
        context: Context,
        database: StarroadDatabase,
        settings: ReminderSettings,
    ) {
        val appCtx = context.applicationContext
        scope.launch(Dispatchers.IO) {
            runCatching { sync(appCtx, database, settings) }
        }
    }

    suspend fun sync(
        context: Context,
        database: StarroadDatabase,
        settings: ReminderSettings,
    ) = withContext(Dispatchers.IO) {
        if (!settings.persistentQuickBarEnabled || !notificationsAllowed(context)) {
            cancel(context)
            return@withContext
        }
        ensureChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return@withContext

        val books = database.bookDao().getActive()
        val activeBookId = database.appConfigDao().get(DatabaseSeeder.KEY_CURRENT_BOOK_ID)?.toLongOrNull()
            ?: books.firstOrNull()?.id
            ?: 1L
        val activeBook = books.firstOrNull { it.id == activeBookId } ?: books.firstOrNull()
        val currencies = database.currencyDao().getAll().associateBy { it.id.toInt() }
        val currencyCode = currencies[activeBook?.currencyId ?: 0]?.code ?: "CNY"
        val monthStart = database.appConfigDao().get(DatabaseSeeder.KEY_MONTH_START)?.toIntOrNull() ?: 1

        val now = System.currentTimeMillis()
        val details = database.detailDao().getActiveByBook(activeBookId).filter {
            it.isPre == 0 && it.isNotInclude == 0
        }

        val bodyText = when (settings.persistentQuickBarMode) {
            1 -> {
                val range = DatePeriods.monthRange(now, monthStart)
                val sum = DetailFilterEngine.summarize(details.filter { range.contains(it.timeMs) })
                tr(
                    "notify.quick_bar_body_month",
                    Money.format(sum.expenseCents, currencyCode),
                    Money.format(sum.incomeCents, currencyCode),
                )
            }
            2 -> tr("notify.quick_bar_body_simple")
            else -> {
                val range = DatePeriods.dayRange(now)
                val sum = DetailFilterEngine.summarize(details.filter { range.contains(it.timeMs) })
                tr(
                    "notify.quick_bar_body_today",
                    Money.format(sum.expenseCents, currencyCode),
                    Money.format(sum.incomeCents, currencyCode),
                )
            }
        }

        fun routeIntent(route: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(ReminderNotifications.EXTRA_OPEN_ROUTE, route)
            }
            return PendingIntent.getActivity(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }

        val title = activeBook?.name?.takeIf { it.isNotBlank() }?.let {
            tr("notify.quick_bar_title_with_book", it)
        } ?: tr("notify.quick_bar_title")

        val notification = Notification.Builder(context, CHANNEL_QUICK_BAR)
            .setSmallIcon(R.drawable.ic_notification_starroad)
            .setContentTitle(title)
            .setContentText(bodyText)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setContentIntent(routeIntent("detail_create", 9101))
            .addAction(
                Notification.Action.Builder(
                    null,
                    tr("notify.quick_bar_action_record"),
                    routeIntent("detail_create", 9102),
                ).build(),
            )
            .addAction(
                Notification.Action.Builder(
                    null,
                    tr("notify.quick_bar_action_template"),
                    routeIntent("template_list", 9103),
                ).build(),
            )
            .addAction(
                Notification.Action.Builder(
                    null,
                    tr("notify.quick_bar_action_search"),
                    routeIntent("detail_search", 9104),
                ).build(),
            )
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }
}
