package com.kelsuita.starroad.auto

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.TextUtils
import androidx.core.content.edit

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
    private const val KEY_KEEPALIVE_PIXEL = "auto_keepalive_pixel"
    private const val KEY_AUTO_CHANNEL_TAG = "auto_channel_tag"
    private const val KEY_DEFAULT_ACCOUNT_ID = "auto_default_account_id"
    private const val KEY_DEFAULT_EXPENSE_SMALL_ID = "auto_default_expense_small_id"
    private const val KEY_DEFAULT_INCOME_SMALL_ID = "auto_default_income_small_id"

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_ENABLED, false)
    fun setEnabled(ctx: Context, v: Boolean) {
        prefs(ctx).edit { putBoolean(KEY_ENABLED, v) }
        StarroadAccessibilityService.refreshRunningInstance()
    }

    fun isAutoAssetEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AUTO_ASSET, true)
    fun setAutoAssetEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit { putBoolean(KEY_AUTO_ASSET, v) }

    fun isDedupEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_DEDUP, true)
    fun setDedupEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit { putBoolean(KEY_DEDUP, v) }

    fun dedupWindowMinutes(ctx: Context): Int = prefs(ctx).getInt(KEY_DEDUP_WINDOW, 1).coerceIn(1, 30)
    fun setDedupWindowMinutes(ctx: Context, min: Int) = prefs(ctx).edit { putInt(KEY_DEDUP_WINDOW, min.coerceIn(1, 30)) }

    /** Layer 5: when a DB duplicate is hit, false = Toast only (default), true = open edit sheet. */
    fun isRepeatShowEditEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_REPEAT_SHOW_EDIT, false)
    fun setRepeatShowEditEnabled(ctx: Context, v: Boolean) = prefs(ctx).edit { putBoolean(KEY_REPEAT_SHOW_EDIT, v) }

    fun isLogEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_LOG_ENABLED, true)
    fun setLogEnabled(ctx: Context, v: Boolean) {
        prefs(ctx).edit { putBoolean(KEY_LOG_ENABLED, v) }
        StarroadAccessibilityService.refreshRunningInstance()
    }

    fun isSilentSaveDefault(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SILENT_DEFAULT, false)
    fun setSilentSaveDefault(ctx: Context, v: Boolean) = prefs(ctx).edit { putBoolean(KEY_SILENT_DEFAULT, v) }

    fun isKeepAliveNotificationEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_KEEPALIVE_NOTIF, false)
    fun setKeepAliveNotificationEnabled(ctx: Context, v: Boolean) {
        prefs(ctx).edit { putBoolean(KEY_KEEPALIVE_NOTIF, v) }
        StarroadAccessibilityService.refreshRunningInstance()
    }

    fun isKeepAlivePixelEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_KEEPALIVE_PIXEL, false)
    fun setKeepAlivePixelEnabled(ctx: Context, v: Boolean) {
        prefs(ctx).edit { putBoolean(KEY_KEEPALIVE_PIXEL, v) }
        StarroadAccessibilityService.refreshRunningInstance()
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
        val expected = ComponentName(ctx, StarroadAccessibilityService::class.java).flattenToString()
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
