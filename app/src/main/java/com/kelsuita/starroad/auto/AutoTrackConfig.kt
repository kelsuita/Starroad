package com.kelsuita.starroad.auto

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.TextUtils
import androidx.core.content.edit
import com.google.android.accessibility.selecttospeak.SelectToSpeakService

object AutoTrackConfig {
    private const val PREFS = "starroad_auto_track_prefs"
    private const val KEY_ENABLED = "auto_enabled"
    private const val KEY_AUTO_ASSET = "auto_asset_enabled"
    private const val KEY_DEDUP = "auto_dedup_enabled"
    private const val KEY_DEDUP_WINDOW = "auto_dedup_window_min"
    private const val KEY_REPEAT_SHOW_EDIT = "auto_repeat_show_edit"
    private const val KEY_LOG_ENABLED = "auto_log_enabled"
    private const val KEY_SILENT_DEFAULT = "auto_silent_default"
    private const val KEY_KEEPALIVE_NOTIF = "auto_keepalive_notif"
    private const val KEY_KEEPALIVE_SLOT1 = "auto_keepalive_slot1"
    private const val KEY_KEEPALIVE_SLOT2 = "auto_keepalive_slot2"
    private const val KEY_KEEPALIVE_CLICK_ACTION = "auto_keepalive_click_action"
    private const val KEY_KEEPALIVE_CLICK_ACTION_V2 = "auto_keepalive_click_action_v2"
    private const val KEY_KEEPALIVE_PIXEL = "auto_keepalive_pixel"
    private const val KEY_KEEPALIVE_SHOW_RECORD = "auto_keepalive_show_record"
    private const val KEY_KEEPALIVE_SHOW_TEMPLATE = "auto_keepalive_show_template"
    private const val KEY_KEEPALIVE_BOOK_ID = "auto_keepalive_book_id"

    /** Slot hidden. */
    const val NOTIFY_SLOT_NONE = -1

    /** Slot shows today's recommended credit account (longest interest-free period). */
    const val NOTIFY_SLOT_CREDIT_RECOMMEND = -2
    const val NOTIFY_SLOT_ACCOUNT_OFFSET = 100

    /** Slot content categories used by the two-level settings dropdowns. */
    const val NOTIFY_SLOT_TYPE_STATS = 0
    const val NOTIFY_SLOT_TYPE_ACCOUNT = 1
    const val NOTIFY_SLOT_TYPE_CREDIT = 2
    const val NOTIFY_SLOT_TYPE_NONE = 3

    fun keepAliveSlotType(slot: Int): Int = when {
        slot == NOTIFY_SLOT_NONE -> NOTIFY_SLOT_TYPE_NONE
        slot == NOTIFY_SLOT_CREDIT_RECOMMEND -> NOTIFY_SLOT_TYPE_CREDIT
        slot <= -NOTIFY_SLOT_ACCOUNT_OFFSET -> NOTIFY_SLOT_TYPE_ACCOUNT
        else -> NOTIFY_SLOT_TYPE_STATS
    }

    /** Keep-alive notification follows the app's current book. */
    const val NOTIFY_BOOK_CURRENT = -1L

    /** Click notification body to open app, click left icon to pause/resume auto-accounting. */
    const val NOTIFY_CLICK_TAP_OPEN_ICON_TOGGLE = 0

    /** Click notification body to pause/resume auto-accounting, click left icon to open app. */
    const val NOTIFY_CLICK_TAP_TOGGLE_ICON_OPEN = 1

    /** Any click opens the app. */
    const val NOTIFY_CLICK_TAP_OPEN_ONLY = 2

    /** Tapping the notification opens Quick Record. */
    const val NOTIFY_CLICK_RECORD = 3
    private const val KEY_AUTO_CHANNEL_TAG = "auto_channel_tag"
    private const val KEY_DEFAULT_ACCOUNT_ID = "auto_default_account_id"
    private const val KEY_DEFAULT_EXPENSE_SMALL_ID = "auto_default_expense_small_id"
    private const val KEY_DEFAULT_INCOME_SMALL_ID = "auto_default_income_small_id"
    private const val KEY_WECHAT_CLONE_PACKAGES = "auto_wechat_clone_packages"
    private const val KEY_STARTUP_A11Y_CHECK = "auto_startup_a11y_check"
    private const val KEY_SHOW_COMMON_CATEGORY = "auto_show_common_category"
    private const val KEY_SMALL_DISCOUNT_TOLERANCE = "auto_small_discount_tolerance"
    private const val KEY_COLLAPSE_TIP_DISMISSED = "auto_collapse_tip_dismissed"

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_ENABLED, false)
    fun setEnabled(ctx: Context, v: Boolean) {
        prefs(ctx).edit { putBoolean(KEY_ENABLED, v) }
        SelectToSpeakService.refreshRunningInstance()
    }

    fun isAutoAssetEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AUTO_ASSET, true)
    fun setAutoAssetEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit { putBoolean(KEY_AUTO_ASSET, v) }

    fun isDedupEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_DEDUP, true)
    fun setDedupEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit { putBoolean(KEY_DEDUP, v) }

    fun dedupWindowMinutes(ctx: Context): Int = prefs(ctx).getInt(KEY_DEDUP_WINDOW, 1).coerceIn(1, 30)
    fun setDedupWindowMinutes(ctx: Context, min: Int) = prefs(ctx).edit { putInt(KEY_DEDUP_WINDOW, min.coerceIn(1, 30)) }

    /** Layer 5: when a DB duplicate is hit, true = open 3-way duplicate sheet (default), false = Toast only. */
    fun isRepeatShowEditEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_REPEAT_SHOW_EDIT, true)
    fun setRepeatShowEditEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit { putBoolean(KEY_REPEAT_SHOW_EDIT, v) }

    fun wechatClonePackages(ctx: Context): Set<String> {
        val raw = prefs(ctx).getString(KEY_WECHAT_CLONE_PACKAGES, "").orEmpty()
        return AutoPackageBridge.parsePackageList(raw)
    }

    fun wechatClonePackagesRaw(ctx: Context): String =
        prefs(ctx).getString(KEY_WECHAT_CLONE_PACKAGES, "").orEmpty()

    fun setWeChatClonePackages(ctx: Context, packages: Set<String>) {
        val normalized = packages.map { it.trim() }
            .filter { it.isNotEmpty() && it.contains('.') && it != AutoPackageBridge.WECHAT_PACKAGE }
            .distinct()
            .joinToString("\n")
        prefs(ctx).edit { putString(KEY_WECHAT_CLONE_PACKAGES, normalized) }
        SelectToSpeakService.refreshRunningInstance()
    }

    fun isStartupA11yCheckEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_STARTUP_A11Y_CHECK, true)
    fun setStartupA11yCheckEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit { putBoolean(KEY_STARTUP_A11Y_CHECK, v) }

    fun isShowCommonCategoryEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SHOW_COMMON_CATEGORY, true)
    fun setShowCommonCategoryEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit { putBoolean(KEY_SHOW_COMMON_CATEGORY, v) }

    fun isSmallDiscountToleranceEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_SMALL_DISCOUNT_TOLERANCE, true)
    fun setSmallDiscountToleranceEnabled(ctx: Context, v: Boolean) =
        prefs(ctx).edit { putBoolean(KEY_SMALL_DISCOUNT_TOLERANCE, v) }

    fun isCollapseTipDismissed(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_COLLAPSE_TIP_DISMISSED, false)
    fun setCollapseTipDismissed(ctx: Context, v: Boolean) = prefs(ctx).edit { putBoolean(KEY_COLLAPSE_TIP_DISMISSED, v) }

    fun isLogEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_LOG_ENABLED, false)
    fun setLogEnabled(ctx: Context, v: Boolean) {
        prefs(ctx).edit { putBoolean(KEY_LOG_ENABLED, v) }
        SelectToSpeakService.refreshRunningInstance()
    }

    fun isSilentSaveDefault(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SILENT_DEFAULT, false)
    fun setSilentSaveDefault(ctx: Context, v: Boolean) = prefs(ctx).edit { putBoolean(KEY_SILENT_DEFAULT, v) }

    fun isKeepAliveNotificationEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_KEEPALIVE_NOTIF, false)
    fun setKeepAliveNotificationEnabled(ctx: Context, v: Boolean) {
        prefs(ctx).edit { putBoolean(KEY_KEEPALIVE_NOTIF, v) }
        SelectToSpeakService.refreshRunningInstance()
    }

    /** Slot values: -1 = hidden, 0..23 = HomeMetric.id, <= -100 = specific account ((-value) - 100). */
    fun keepAliveNotifSlot1(ctx: Context): Int = prefs(ctx).getInt(KEY_KEEPALIVE_SLOT1, 3) // MONTH_EXPENSE
    fun setKeepAliveNotifSlot1(ctx: Context, value: Int) {
        prefs(ctx).edit { putInt(KEY_KEEPALIVE_SLOT1, value) }
        SelectToSpeakService.refreshRunningInstance()
    }

    fun keepAliveNotifSlot2(ctx: Context): Int = prefs(ctx).getInt(KEY_KEEPALIVE_SLOT2, 5) // MONTH_BALANCE
    fun setKeepAliveNotifSlot2(ctx: Context, value: Int) {
        prefs(ctx).edit { putInt(KEY_KEEPALIVE_SLOT2, value) }
        SelectToSpeakService.refreshRunningInstance()
    }

    fun keepAliveNotifClickAction(ctx: Context): Int {
        val p = prefs(ctx)
        if (!p.getBoolean(KEY_KEEPALIVE_CLICK_ACTION_V2, false)) {
            val legacyKeyPresent = p.contains(KEY_KEEPALIVE_CLICK_ACTION)
            val migrated = if (!legacyKeyPresent) {
                NOTIFY_CLICK_TAP_TOGGLE_ICON_OPEN
            } else {
                when (p.getInt(KEY_KEEPALIVE_CLICK_ACTION, 0)) {
                    0 -> NOTIFY_CLICK_TAP_TOGGLE_ICON_OPEN
                    1 -> NOTIFY_CLICK_TAP_OPEN_ONLY
                    else -> NOTIFY_CLICK_TAP_TOGGLE_ICON_OPEN
                }
            }
            p.edit {
                putInt(KEY_KEEPALIVE_CLICK_ACTION, migrated)
                putBoolean(KEY_KEEPALIVE_CLICK_ACTION_V2, true)
            }
            return migrated
        }
        return p.getInt(KEY_KEEPALIVE_CLICK_ACTION, NOTIFY_CLICK_TAP_TOGGLE_ICON_OPEN)
            .coerceIn(NOTIFY_CLICK_TAP_OPEN_ICON_TOGGLE, NOTIFY_CLICK_RECORD)
    }

    fun setKeepAliveNotifClickAction(ctx: Context, action: Int) {
        prefs(ctx).edit {
            putInt(KEY_KEEPALIVE_CLICK_ACTION, action.coerceIn(NOTIFY_CLICK_TAP_OPEN_ICON_TOGGLE, NOTIFY_CLICK_RECORD))
            putBoolean(KEY_KEEPALIVE_CLICK_ACTION_V2, true)
        }
        SelectToSpeakService.refreshRunningInstance()
    }

    fun isKeepAliveShowRecordButton(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_KEEPALIVE_SHOW_RECORD, true)
    fun setKeepAliveShowRecordButton(ctx: Context, v: Boolean) {
        prefs(ctx).edit { putBoolean(KEY_KEEPALIVE_SHOW_RECORD, v) }
        SelectToSpeakService.refreshRunningInstance()
    }

    fun isKeepAliveShowTemplateButton(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_KEEPALIVE_SHOW_TEMPLATE, true)
    fun setKeepAliveShowTemplateButton(ctx: Context, v: Boolean) {
        prefs(ctx).edit { putBoolean(KEY_KEEPALIVE_SHOW_TEMPLATE, v) }
        SelectToSpeakService.refreshRunningInstance()
    }

    /** Book shown by the keep-alive notification; [NOTIFY_BOOK_CURRENT] follows the app's current book. */
    fun keepAliveNotifBookId(ctx: Context): Long = prefs(ctx).getLong(KEY_KEEPALIVE_BOOK_ID, NOTIFY_BOOK_CURRENT)
    fun setKeepAliveNotifBookId(ctx: Context, bookId: Long) {
        prefs(ctx).edit { putLong(KEY_KEEPALIVE_BOOK_ID, bookId) }
        SelectToSpeakService.refreshRunningInstance()
    }

    fun isKeepAlivePixelEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_KEEPALIVE_PIXEL, false)
    fun setKeepAlivePixelEnabled(ctx: Context, v: Boolean) {
        prefs(ctx).edit { putBoolean(KEY_KEEPALIVE_PIXEL, v) }
        SelectToSpeakService.refreshRunningInstance()
    }

    fun isAutoChannelTagEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AUTO_CHANNEL_TAG, false)
    fun setAutoChannelTagEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit { putBoolean(KEY_AUTO_CHANNEL_TAG, v) }

    fun defaultAccountId(ctx: Context): Long = prefs(ctx).getLong(KEY_DEFAULT_ACCOUNT_ID, 0L)
    fun setDefaultAccountId(ctx: Context, id: Long) = prefs(ctx).edit { putLong(KEY_DEFAULT_ACCOUNT_ID, id) }

    fun defaultExpenseSmallId(ctx: Context): Long = prefs(ctx).getLong(KEY_DEFAULT_EXPENSE_SMALL_ID, 0L)
    fun setDefaultExpenseSmallId(ctx: Context, id: Long) = prefs(ctx).edit { putLong(KEY_DEFAULT_EXPENSE_SMALL_ID, id) }

    fun defaultIncomeSmallId(ctx: Context): Long = prefs(ctx).getLong(KEY_DEFAULT_INCOME_SMALL_ID, 0L)
    fun setDefaultIncomeSmallId(ctx: Context, id: Long) = prefs(ctx).edit { putLong(KEY_DEFAULT_INCOME_SMALL_ID, id) }

    fun isOverlayPermissionGranted(ctx: Context): Boolean =
        Settings.canDrawOverlays(ctx.applicationContext)

    fun openOverlayPermissionSettings(ctx: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${ctx.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            ctx.startActivity(intent)
            true
        }.getOrElse {
            runCatching {
                ctx.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                true
            }.getOrDefault(false)
        }
    }

    fun isAccessibilityServiceEnabled(ctx: Context): Boolean {
        val expected = ComponentName(ctx, SelectToSpeakService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabled)
        while (splitter.hasNext()) {
            val comp = splitter.next()
            if (comp.equals(expected, ignoreCase = true)) return true
        }
        return false
    }
}
