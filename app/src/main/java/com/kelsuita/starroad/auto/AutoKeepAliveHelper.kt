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
import com.kelsuita.starroad.MainActivity
import com.kelsuita.starroad.R

/**
 * Isolated keep-alive & dynamic package-filter helper for [StarroadAccessibilityService].
 * Kept completely separate from Tally-ported rule engine files so upstream rule sync stays conflict-free.
 */
object AutoKeepAliveHelper {
    private const val CHANNEL_ID = "starroad_auto_keepalive"
    private const val NOTIFICATION_ID = 4109

    fun updateForegroundNotification(service: AccessibilityService) {
        val enabled = AutoTrackConfig.isKeepAliveNotificationEnabled(service) &&
            AutoTrackConfig.isEnabled(service)
        if (!enabled) {
            runCatching { service.stopForeground(AccessibilityService.STOP_FOREGROUND_REMOVE) }
            return
        }
        runCatching {
            val nm = service.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "自动记账保活服务",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "保持自动记账无障碍服务在后台稳定运行"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
            val openIntent = Intent(service, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pi = PendingIntent.getActivity(
                service,
                4109,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(service, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_starroad)
                .setContentTitle("星程自动记账运行中")
                .setContentText("正在监听支付页面，点击返回星程")
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(pi)
                .build()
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
     * Dynamically updates `serviceInfo.packageNames` from enabled rules + fallback packages.
     * When log capture is ON, keeps `packageNames = null` so node capture works for any app.
     */
    fun updateDynamicPackageNames(
        service: AccessibilityService,
        fallbackPackages: Set<String>,
    ) {
        val info: AccessibilityServiceInfo = service.serviceInfo ?: return
        val logEnabled = AutoTrackConfig.isLogEnabled(service)
        val nextPackages: Array<String>? = if (logEnabled) {
            null
        } else {
            val pkgs = LinkedHashSet<String>()
            if (A11yRuleRepository.isRuleEngineEnabled(service)) {
                A11yRuleRepository.loadRules(service)
                    .filter { it.enabled && it.packageName.isNotBlank() }
                    .forEach { pkgs.add(it.packageName) }
            }
            if (A11yRuleRepository.isLegacyFallbackEnabled(service)) {
                pkgs.addAll(fallbackPackages)
            }
            // Keep SystemUI so pulling down notification shade / control center still dismisses overlay.
            pkgs.add("com.android.systemui")
            pkgs.toTypedArray()
        }
        val same = (info.packageNames == null && nextPackages == null) ||
            (info.packageNames != null && nextPackages != null && info.packageNames.toSet() == nextPackages.toSet())
        if (!same) {
            info.packageNames = nextPackages
            runCatching { service.serviceInfo = info }
        }
    }
}
