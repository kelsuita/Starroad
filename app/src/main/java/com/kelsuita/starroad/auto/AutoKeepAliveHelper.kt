package com.kelsuita.starroad.auto

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.google.android.accessibility.selecttospeak.SelectToSpeakService
import com.kelsuita.starroad.MainActivity
import com.kelsuita.starroad.R
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.DatabaseSeeder
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.BalanceCalculator
import com.kelsuita.starroad.domain.BudgetEngine
import com.kelsuita.starroad.domain.BudgetFilterSpec
import com.kelsuita.starroad.domain.CreditRecommendationEngine
import com.kelsuita.starroad.domain.HomeMetric
import com.kelsuita.starroad.domain.HomeSummaryCalculator
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.NetAssetsCalculator
import com.kelsuita.starroad.domain.ReimbursementEngine
import com.kelsuita.starroad.sync.ReminderNotifications
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Isolated keep-alive & dynamic package-filter helper for [SelectToSpeakService].
 * Kept completely separate from Tally-ported rule engine files so upstream rule sync stays conflict-free.
 *
 * Foreground notification mirrors Xiaoxing's persistent auto-accounting bar using the standard
 * system notification template (no custom RemoteViews):
 * - Configurable book scope, up to 2 data slots (statistics / account balance / credit recommendation / none).
 * - Optional quick action buttons (record / template) with configurable tap behavior.
 * - Tapping the notification toggles pause/resume or opens the app.
 */
object AutoKeepAliveHelper {
    private const val CHANNEL_ID = "starroad_auto_keepalive"
    private const val NOTIFICATION_ID = 4109

    const val ACTION_TOGGLE_PAUSE = "com.kelsuita.starroad.auto.ACTION_TOGGLE_PAUSE"
    const val ACTION_REFRESH_NOTIFICATION = "com.kelsuita.starroad.auto.ACTION_REFRESH_NOTIFICATION"

    fun updateForegroundNotification(
        service: AccessibilityService,
        scope: CoroutineScope,
        isPaused: Boolean,
    ) {
        val enabled = AutoTrackConfig.isKeepAliveNotificationEnabled(service) &&
            AutoTrackConfig.isEnabled(service)
        if (!enabled) {
            runCatching { service.stopForeground(AccessibilityService.STOP_FOREGROUND_REMOVE) }
            return
        }
        scope.launch(Dispatchers.IO) {
            val dataLine = runCatching { buildLiveDataLine(service) }
                .getOrElse { tr("app.name") }
            withContext(Dispatchers.Main) {
                postForegroundNotification(service, dataLine, isPaused)
            }
        }
    }

    private suspend fun buildLiveDataLine(context: Context): String {
        val slot1 = AutoTrackConfig.keepAliveNotifSlot1(context)
        val slot2 = AutoTrackConfig.keepAliveNotifSlot2(context)
        if (slot1 == AutoTrackConfig.NOTIFY_SLOT_NONE && slot2 == AutoTrackConfig.NOTIFY_SLOT_NONE) {
            return tr("app.name")
        }
        val db = StarroadDatabase.getInstance(context)
        val books = db.bookDao().getActive()
        val appCurrentBookId = db.appConfigDao().get(DatabaseSeeder.KEY_CURRENT_BOOK_ID)?.toLongOrNull()
            ?: books.firstOrNull()?.id
            ?: 1L
        val preferredBookId = AutoTrackConfig.keepAliveNotifBookId(context)
        val currentBookId = if (preferredBookId > 0L && books.any { it.id == preferredBookId }) {
            preferredBookId
        } else {
            appCurrentBookId
        }
        val currentBook = books.firstOrNull { it.id == currentBookId } ?: books.firstOrNull()
        val currencies = db.currencyDao().getAll().associateBy { it.id.toInt() }
        val baseCurrencyId = currentBook?.currencyId ?: 0
        val baseCode = currencies[baseCurrencyId]?.code ?: "CNY"
        val monthStart = (db.appConfigDao().get(DatabaseSeeder.KEY_MONTH_START)?.toIntOrNull() ?: 1).coerceIn(1, 28)
        val weekStart = db.appConfigDao().get(DatabaseSeeder.KEY_WEEK_START)?.toIntOrNull() ?: 1
        val allDetails = db.detailDao().getAllActive()
        val bookDetails = allDetails.filter { it.bookId == currentBookId }
        val accounts = db.accountDao().getActiveAccounts()
        val cyclePlans = db.cyclePlanDao().getActive()
        val balances = BalanceCalculator.computeBalances(accounts, allDetails, cyclePlans, currencies)
        val prefs = PreferencesStore(context)
        val accounting = prefs.accountingSettings()
        val pendingBx = if (accounting.reimburseIncludeInNetAssets) {
            ReimbursementEngine.pendingNetAssetsBonusCents(allDetails, accounts, currencies, baseCurrencyId)
        } else {
            0L
        }
        val netAssets = NetAssetsCalculator.compute(
            accounts = accounts,
            balances = balances,
            currencies = currencies,
            baseCurrencyId = baseCurrencyId,
            pendingReimburseAssetsCents = pendingBx,
        )
        val nowMs = System.currentTimeMillis()
        val budgetItems = db.budgetDao().getAllItems().filter { it.isHide == 0 && it.bookId == currentBookId }
        val defaultBudgetItem = budgetItems.firstOrNull { it.detailType == 0 && it.isDefault != 0 }
            ?: budgetItems.firstOrNull { it.detailType == 0 }
        val defaultBudget = defaultBudgetItem?.let { item ->
            val filters = BudgetFilterSpec.fromEntities(db.budgetDao().getFiltersForItem(item.id))
            BudgetEngine.evaluate(
                item = item,
                filters = filters,
                details = bookDetails,
                nowMs = nowMs,
                monthStart = monthStart,
                weekStart = weekStart,
            )
        }

        val creditRecommendation = CreditRecommendationEngine.recommend(accounts, LocalDate.now())

        fun resolveSlot(slot: Int): String? {
            if (slot == AutoTrackConfig.NOTIFY_SLOT_NONE) return null
            if (slot == AutoTrackConfig.NOTIFY_SLOT_CREDIT_RECOMMEND) {
                val recommendation = creditRecommendation
                    ?: return tr("auto.keepalive_slot_credit_empty")
                return tr(
                    "auto.keepalive_slot_credit_value",
                    recommendation.account.name,
                    recommendation.interestFreeDays,
                )
            }
            if (slot <= -AutoTrackConfig.NOTIFY_SLOT_ACCOUNT_OFFSET) {
                val accId = (-slot - AutoTrackConfig.NOTIFY_SLOT_ACCOUNT_OFFSET).toLong()
                val acc = accounts.firstOrNull { it.id == accId } ?: return null
                val accCode = currencies[acc.currencyId]?.code ?: baseCode
                val bal = balances[acc.id] ?: 0L
                return "${acc.name} ${Money.format(bal, accCode)}"
            }
            val metric = HomeMetric.fromId(slot)
            val value = HomeSummaryCalculator.metricValue(
                metric = metric,
                bookDetails = bookDetails,
                netAssets = netAssets,
                nowMs = nowMs,
                monthStart = monthStart,
                weekStart = weekStart,
                defaultBudget = defaultBudget,
            )
            return "${tr(metric.labelKey)} ${Money.format(value, baseCode)}"
        }

        val parts = listOfNotNull(resolveSlot(slot1), resolveSlot(slot2))
        return if (parts.isEmpty()) tr("app.name") else parts.joinToString(" · ")
    }

    private fun postForegroundNotification(
        service: AccessibilityService,
        dataLine: String,
        isPaused: Boolean,
    ) {
        if (!AutoTrackConfig.isKeepAliveNotificationEnabled(service) || !AutoTrackConfig.isEnabled(service)) {
            runCatching { service.stopForeground(AccessibilityService.STOP_FOREGROUND_REMOVE) }
            return
        }
        runCatching {
            val nm = service.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    tr("auto.keepalive_channel"),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = tr("auto.keepalive_channel_desc")
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
            val togglePauseIntent = Intent(ACTION_TOGGLE_PAUSE).setPackage(service.packageName)
            val togglePausePi = PendingIntent.getBroadcast(
                service,
                4110,
                togglePauseIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            fun routeIntent(route: String?, reqCode: Int): PendingIntent {
                val intent = Intent(service, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    if (route != null) putExtra(ReminderNotifications.EXTRA_OPEN_ROUTE, route)
                }
                return PendingIntent.getActivity(
                    service,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }
            val clickAction = AutoTrackConfig.keepAliveNotifClickAction(service)
            val tapTogglesPause = clickAction == AutoTrackConfig.NOTIFY_CLICK_TAP_TOGGLE_ICON_OPEN
            val tapOpensRecord = clickAction == AutoTrackConfig.NOTIFY_CLICK_RECORD
            val openAppPi = routeIntent(null, 4109)
            val contentPi = when {
                tapTogglesPause -> togglePausePi
                tapOpensRecord -> routeIntent("detail_create", 4113)
                else -> openAppPi
            }
            val title = if (isPaused) {
                tr("auto.keepalive_paused_title", dataLine)
            } else {
                dataLine
            }
            val body = when {
                isPaused && tapTogglesPause ->
                    tr("auto.keepalive_paused_body_toggle")
                isPaused && tapOpensRecord ->
                    tr("auto.keepalive_paused_body_record")
                isPaused ->
                    tr("auto.keepalive_paused_body_open")
                tapTogglesPause ->
                    tr("auto.keepalive_active_body_toggle")
                tapOpensRecord ->
                    tr("auto.keepalive_active_body_record")
                else ->
                    tr("auto.keepalive_active_body_open")
            }

            val builder = NotificationCompat.Builder(service, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_starroad)
                .setContentTitle(title)
                .setContentText(body)
                .setOngoing(true)
                .setSilent(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setContentIntent(contentPi)
                .addAction(
                    0,
                    tr(if (isPaused) "auto.keepalive_action_resume" else "auto.keepalive_action_pause"),
                    togglePausePi,
                )
            if (AutoTrackConfig.isKeepAliveShowTemplateButton(service)) {
                builder.addAction(
                    0,
                    tr("notify.quick_bar_action_template"),
                    routeIntent("template_list", 4111),
                )
            }
            if (AutoTrackConfig.isKeepAliveShowRecordButton(service)) {
                builder.addAction(
                    0,
                    tr("notify.quick_bar_action_record"),
                    routeIntent("detail_create", 4112),
                )
            }
            val notification = builder.build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                service.startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                service.startForeground(NOTIFICATION_ID, notification)
            }
        }.onFailure {
            AutoTrackLogManager.log(service, "KeepAlive", "前台保活通知启动失败: ${it.message}", "WARN")
        }
    }

    /**
     * Attaches or detaches a 1x1 transparent TYPE_ACCESSIBILITY_OVERLAY pixel view when enabled.
     * Uses accessibility overlay so it works even without SYSTEM_ALERT_WINDOW.
     */
    fun updateKeepAlivePixel(
        service: AccessibilityService,
        currentView: View?,
    ): View? {
        val want = AutoTrackConfig.isKeepAlivePixelEnabled(service) &&
            AutoTrackConfig.isEnabled(service)
        val wm = service.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return currentView
        if (!want) {
            if (currentView != null) {
                runCatching { wm.removeViewImmediate(currentView) }
            }
            return null
        }
        if (currentView != null) return currentView
        return runCatching {
            val v = View(service).apply {
                alpha = 0f
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY
            }
            val params = WindowManager.LayoutParams(
                1,
                1,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
            }
            wm.addView(v, params)
            v
        }.onFailure {
            AutoTrackLogManager.log(service, "KeepAlive", "1x1 保活视图创建失败: ${it.message}", "WARN")
        }.getOrNull()
    }

    fun removeKeepAlivePixel(service: AccessibilityService, currentView: View?) {
        if (currentView == null) return
        val wm = service.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        runCatching { wm.removeViewImmediate(currentView) }
    }

    /**
     * Aligns with Tally's `SelectToSpeakService`: keeps `serviceInfo.packageNames = null` (from XML)
     * and relies on O(1) package filtering in [SelectToSpeakService.onAccessibilityEvent].
     * Mutating `service.serviceInfo` dynamically at runtime can drop events on ColorOS when toggling
     * log capture or updating rules.
     */
    fun updateDynamicPackageNames(
        service: AccessibilityService,
        @Suppress("UNUSED_PARAMETER") fallbackPackages: Set<String>,
    ) {
        val info: AccessibilityServiceInfo = service.serviceInfo ?: return
        if (info.packageNames != null) {
            info.packageNames = null
            runCatching { service.serviceInfo = info }
        }
    }
}
