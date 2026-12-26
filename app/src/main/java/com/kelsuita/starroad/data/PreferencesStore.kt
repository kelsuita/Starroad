package com.kelsuita.starroad.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class PreferencesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun appearance(): Appearance {
        val raw = prefs.getString("appearance_json", null)
        if (raw != null) {
            return runCatching { json.decodeFromString<Appearance>(raw) }
                .getOrNull()
                ?.let {
                    it.copy(
                        paletteStyle = it.paletteStyle.coerceIn(0, PALETTE_STYLE_MAX),
                        floatingNavBarStyle = it.floatingNavBarStyle.coerceIn(0, 2),
                        pagerInterceptionMode = it.pagerInterceptionMode.coerceIn(0, 1),
                        uiScale = normalizeUiScale(it.uiScale),
                        liquidBarBlurRadius = it.liquidBarBlurRadius.coerceIn(0, LIQUID_BAR_BLUR_MAX_PX),
                        fontMode = it.fontMode.coerceIn(0, 2),
                        fontWeight = it.fontWeight.coerceIn(100, 900),
                    )
                }
                ?: Appearance()
        }
        return Appearance(
            themeMode = prefs.getInt("theme_mode", 0),
            monetEnabled = prefs.getBoolean("monet_enabled", false),
            keyColorIndex = prefs.getInt("key_color_index", 0),
            paletteStyle = prefs.getInt("palette_style", 0).coerceIn(0, PALETTE_STYLE_MAX),
            colorSpec = prefs.getInt("color_spec", 1),
            blurEnabled = prefs.getBoolean("blur_enabled", true),
            pureBlackBackground = prefs.getBoolean("pure_black", false),
            expenseRedIncomeGreen = prefs.getBoolean("expense_red_income_green", true),
            floatingNavBar = prefs.getBoolean("floating_nav_bar", false),
            floatingNavBarStyle = prefs.getInt("floating_nav_bar_style", 0).coerceIn(0, 2),
            predictiveBackEnabled = prefs.getBoolean("predictive_back", true),
            predictiveBackFix = prefs.getBoolean("predictive_back_fix", false),
            swipeBackEnabled = prefs.getBoolean("swipe_back", true),
            pagerInterceptionMode = prefs.getInt("pager_interception_mode", 1).coerceIn(0, 1),
            uiScale = normalizeUiScale(prefs.getFloat("ui_scale", UI_SCALE_DEFAULT)),
            liquidBarBlurRadius = prefs.getInt("liquid_bar_blur_radius", LIQUID_BAR_BLUR_DEFAULT_PX)
                .coerceIn(0, LIQUID_BAR_BLUR_MAX_PX),
            amountsHidden = prefs.getBoolean("amounts_hidden", false),
        )
    }

    fun setAppearance(value: Appearance) {
        val normalized = value.copy(
            paletteStyle = value.paletteStyle.coerceIn(0, PALETTE_STYLE_MAX),
            floatingNavBarStyle = value.floatingNavBarStyle.coerceIn(0, 2),
            pagerInterceptionMode = value.pagerInterceptionMode.coerceIn(0, 1),
            uiScale = normalizeUiScale(value.uiScale),
            liquidBarBlurRadius = value.liquidBarBlurRadius.coerceIn(0, LIQUID_BAR_BLUR_MAX_PX),
            fontMode = value.fontMode.coerceIn(0, 2),
            fontWeight = value.fontWeight.coerceIn(100, 900),
        )
        prefs.edit {
            putString("appearance_json", json.encodeToString(normalized))
            putBoolean("amounts_hidden", normalized.amountsHidden)
            putBoolean("predictive_back", normalized.predictiveBackEnabled)
        }
    }

    fun setAmountsHidden(hidden: Boolean) {
        setAppearance(appearance().copy(amountsHidden = hidden))
    }

    fun cancelPendingSerifDownload(context: Context) {
        val current = appearance()
        if (current.fontMode == CustomFontManager.DOWNLOADED_SERIF && !CustomFontManager.serifDownloaded(context)) {
            setAppearance(current.copy(fontMode = CustomFontManager.FOLLOW_SYSTEM))
        }
    }

    fun accountingSettings(): AccountingSettings {
        val raw = prefs.getString("accounting_settings_json", null) ?: return AccountingSettings()
        return runCatching { json.decodeFromString<AccountingSettings>(raw) }
            .getOrDefault(AccountingSettings())
    }

    fun setAccountingSettings(settings: AccountingSettings) {
        prefs.edit { putString("accounting_settings_json", json.encodeToString(settings)) }
    }

    fun displaySettings(): DisplaySettings {
        val raw = prefs.getString("display_settings_json", null) ?: return DisplaySettings()
        return runCatching { json.decodeFromString<DisplaySettings>(raw) }
            .getOrDefault(DisplaySettings())
    }

    fun setDisplaySettings(settings: DisplaySettings) {
        prefs.edit { putString("display_settings_json", json.encodeToString(settings)) }
    }

    fun reminderSettings(): ReminderSettings {
        val raw = prefs.getString("reminder_settings_json", null) ?: return ReminderSettings()
        return runCatching { json.decodeFromString<ReminderSettings>(raw) }
            .getOrDefault(ReminderSettings())
    }

    fun setReminderSettings(settings: ReminderSettings) {
        prefs.edit { putString("reminder_settings_json", json.encodeToString(settings)) }
    }

    fun extensionSettings(): ExtensionSettings {
        val raw = prefs.getString("extension_settings_json", null) ?: return ExtensionSettings()
        return runCatching { json.decodeFromString<ExtensionSettings>(raw) }
            .getOrDefault(ExtensionSettings())
    }

    fun setExtensionSettings(settings: ExtensionSettings) {
        prefs.edit { putString("extension_settings_json", json.encodeToString(settings)) }
    }

    fun developerMode(): Boolean = prefs.getBoolean("developer_mode", false)

    fun setDeveloperMode(enabled: Boolean) {
        prefs.edit { putBoolean("developer_mode", enabled) }
        if (!enabled) {
            val current = appearance()
            if (current.liquidBarBlurRadius != LIQUID_BAR_BLUR_DEFAULT_PX) {
                setAppearance(current.copy(liquidBarBlurRadius = LIQUID_BAR_BLUR_DEFAULT_PX))
            }
        }
    }

    fun language(): AppLanguage {
        val name = prefs.getString("language", AppLanguage.FollowSystem.name)
        return AppLanguage.entries.firstOrNull { it.name == name } ?: AppLanguage.FollowSystem
    }

    fun setLanguage(language: AppLanguage) {
        prefs.edit { putString("language", language.name) }
        Languages.set(language)
    }

    // ---------------------------------------------------------------- Local SAF backup
    fun localBackupTreeUri(): String = prefs.getString("local_backup_tree_uri", "").orEmpty()
    fun setLocalBackupTreeUri(value: String) { prefs.edit { putString("local_backup_tree_uri", value) } }
    fun localBackupEnabled(): Boolean = prefs.getBoolean("local_backup_enabled", false)
    fun setLocalBackupEnabled(enabled: Boolean) { prefs.edit { putBoolean("local_backup_enabled", enabled) } }
    fun localBackupIntervalHours(): Int = prefs.getInt("local_backup_interval_hours", 24).coerceAtLeast(1)
    fun setLocalBackupIntervalHours(hours: Int) { prefs.edit { putInt("local_backup_interval_hours", hours.coerceAtLeast(1)) } }
    fun localBackupKeep(): Int = prefs.getInt("local_backup_keep", 30).coerceIn(1, 200)
    fun setLocalBackupKeep(keep: Int) { prefs.edit { putInt("local_backup_keep", keep.coerceIn(1, 200)) } }
    fun localBackupWifiOnly(): Boolean = prefs.getBoolean("local_backup_wifi_only", false)
    fun setLocalBackupWifiOnly(wifiOnly: Boolean) { prefs.edit { putBoolean("local_backup_wifi_only", wifiOnly) } }
    fun localBackupLastAt(): Long = prefs.getLong("local_backup_last_at", 0L)
    fun setLocalBackupLastAt(atMs: Long) { prefs.edit { putLong("local_backup_last_at", atMs) } }
    fun localBackupFailure(): Pair<String, String?>? {
        val key = prefs.getString("local_backup_fail_key", null) ?: return null
        return key to prefs.getString("local_backup_fail_arg", null)
    }
    fun setLocalBackupFailure(key: String, arg: String?) {
        prefs.edit { putString("local_backup_fail_key", key); putString("local_backup_fail_arg", arg) }
    }
    fun clearLocalBackupFailure() {
        prefs.edit { remove("local_backup_fail_key"); remove("local_backup_fail_arg") }
    }
    fun deviceNameOverride(): String = prefs.getString("backup_device_name", "").orEmpty()
    fun setDeviceNameOverride(name: String) { prefs.edit { putString("backup_device_name", name.trim()) } }

    // ---------------------------------------------------------------- WebDAV & QuickSync
    fun webDavBackupUrl(): String = prefs.getString("webdav_url", "https://dav.jianguoyun.com/dav/").orEmpty()
    fun webDavBackupAccount(): String = prefs.getString("webdav_account", "").orEmpty()
    fun encryptedWebDavBackupPassword(): String = prefs.getString("webdav_password_enc", "").orEmpty()
    fun encryptedWebDavBackupSecret(): String = prefs.getString("webdav_secret_enc", "").orEmpty()

    fun saveWebDavConfig(url: String, account: String, encryptedPassword: String, encryptedSecret: String) {
        prefs.edit {
            putString("webdav_url", url.trim())
            putString("webdav_account", account.trim())
            putString("webdav_password_enc", encryptedPassword)
            putString("webdav_secret_enc", encryptedSecret)
        }
    }

    fun webDavBackupConfigured(): Boolean =
        webDavBackupUrl().isNotBlank() && webDavBackupAccount().isNotBlank() && encryptedWebDavBackupPassword().isNotBlank()

    fun backupEndpoint(): Pair<String, String> = webDavBackupUrl() to webDavBackupAccount()

    fun webDavBackupEnabled(): Boolean = prefs.getBoolean("webdav_enabled", false)
    fun setWebDavBackupEnabled(enabled: Boolean) { prefs.edit { putBoolean("webdav_enabled", enabled) } }
    fun webDavBackupIntervalHours(): Int = prefs.getInt("webdav_interval_hours", 24).coerceAtLeast(1)
    fun setWebDavBackupIntervalHours(hours: Int) { prefs.edit { putInt("webdav_interval_hours", hours.coerceAtLeast(1)) } }
    fun webDavBackupKeep(): Int = prefs.getInt("webdav_keep", 30).coerceIn(1, 200)
    fun setWebDavBackupKeep(keep: Int) { prefs.edit { putInt("webdav_keep", keep.coerceIn(1, 200)) } }
    fun webDavBackupWifiOnly(): Boolean = prefs.getBoolean("webdav_wifi_only", false)
    fun setWebDavBackupWifiOnly(wifiOnly: Boolean) { prefs.edit { putBoolean("webdav_wifi_only", wifiOnly) } }
    fun webDavBackupLastAt(): Long = prefs.getLong("webdav_last_at", 0L)
    fun webDavBackupFailure(): Pair<String, String?>? {
        val key = prefs.getString("webdav_fail_key", null) ?: return null
        return key to prefs.getString("webdav_fail_arg", null)
    }
    fun setWebDavBackupFailure(key: String, arg: String?) {
        prefs.edit { putString("webdav_fail_key", key); putString("webdav_fail_arg", arg) }
    }
    fun clearWebDavBackupFailure() {
        prefs.edit { remove("webdav_fail_key"); remove("webdav_fail_arg") }
    }
    fun webDavBackupDue(now: Long = System.currentTimeMillis()): Boolean =
        LocalBackupPolicy.due(
            webDavBackupEnabled(),
            webDavBackupConfigured(),
            webDavBackupLastAt(),
            webDavBackupIntervalHours(),
            now,
        )

    fun quickSyncEnabled(): Boolean = prefs.getBoolean("quick_sync_enabled", false)
    fun setQuickSyncEnabled(enabled: Boolean) { prefs.edit { putBoolean("quick_sync_enabled", enabled) } }
    fun quickSyncNoticeShown(): Boolean = prefs.getBoolean("quick_sync_notice_shown", false)
    fun setQuickSyncNoticeShown() { prefs.edit { putBoolean("quick_sync_notice_shown", true) } }
    fun quickSyncKnownRemoteName(): String = prefs.getString("quick_sync_known_remote", "").orEmpty()
    fun lastLocalChangeAt(): Long = prefs.getLong("last_local_change_at", 0L)
    fun syncedChangeAt(): Long = prefs.getLong("synced_change_at", 0L)
    fun touchLocalDataChange(now: Long = System.currentTimeMillis()) {
        prefs.edit { putLong("last_local_change_at", now) }
    }

    data class PendingSync(val name: String, val revision: Long, val size: Long)

    fun quickSyncPending(): PendingSync? {
        val name = prefs.getString("quick_sync_pending_name", null) ?: return null
        return PendingSync(
            name = name,
            revision = prefs.getLong("quick_sync_pending_rev", 0L),
            size = prefs.getLong("quick_sync_pending_size", 0L),
        )
    }

    fun recordPendingSync(name: String, revision: Long, size: Long) {
        prefs.edit {
            putString("quick_sync_pending_name", name)
            putLong("quick_sync_pending_rev", revision)
            putLong("quick_sync_pending_size", size)
        }
    }

    fun clearPendingSync() {
        prefs.edit {
            remove("quick_sync_pending_name")
            remove("quick_sync_pending_rev")
            remove("quick_sync_pending_size")
        }
    }

    fun recordSync(name: String, revision: Long, at: Long = System.currentTimeMillis()) {
        prefs.edit {
            putString("quick_sync_known_remote", name)
            putLong("synced_change_at", revision)
            putLong("webdav_last_at", at)
            remove("quick_sync_pending_name")
            remove("quick_sync_pending_rev")
            remove("quick_sync_pending_size")
            remove("webdav_fail_key")
            remove("webdav_fail_arg")
        }
    }

    // ---------------------------------------------------------------- AppLock (device-local ONLY)
    fun pinHash(): String = prefs.getString("app_lock_pin_hash", "").orEmpty()

    fun appLockSettings(): AppLockSettings {
        val hash = pinHash()
        return AppLockSettings(
            enabled = prefs.getBoolean("app_lock_enabled", false) && hash.isNotBlank(),
            autoLockSeconds = AppLock.normalizeAutoLockSeconds(prefs.getInt("app_lock_auto_sec", AppLock.DEFAULT_AUTO_LOCK_SECONDS)),
            lockOnScreenOff = prefs.getBoolean("app_lock_screen_off", true),
            allowScreenshots = prefs.getBoolean("app_lock_allow_screenshots", true),
            persistUnlocked = prefs.getBoolean("app_lock_persist_unlocked", false),
            lockAfterReboot = prefs.getBoolean("app_lock_after_reboot", true),
            biometricEnabled = prefs.getBoolean("app_lock_biometric", false),
            biometricRequireConfirmation = prefs.getBoolean("app_lock_bio_confirm", false),
            biometricTimeoutSeconds = AppLock.normalizeBiometricTimeoutSeconds(
                prefs.getLong("app_lock_bio_timeout", AppLock.DEFAULT_BIOMETRIC_TIMEOUT_SECONDS),
            ),
            autoUnlockBiometric = prefs.getBoolean("app_lock_bio_auto", true),
            hasPin = hash.isNotBlank(),
            pinLength = prefs.getInt("app_lock_pin_len", 0),
        )
    }

    fun setAppLockEnabled(enabled: Boolean) { prefs.edit { putBoolean("app_lock_enabled", enabled) } }
    fun setAppLockAutoSeconds(seconds: Int) { prefs.edit { putInt("app_lock_auto_sec", AppLock.normalizeAutoLockSeconds(seconds)) } }
    fun setAppLockOnScreenOff(value: Boolean) { prefs.edit { putBoolean("app_lock_screen_off", value) } }
    fun setAppLockAllowScreenshots(value: Boolean) { prefs.edit { putBoolean("app_lock_allow_screenshots", value) } }
    fun setAppLockPersistUnlocked(value: Boolean) { prefs.edit { putBoolean("app_lock_persist_unlocked", value) } }
    fun setAppLockAfterReboot(value: Boolean) { prefs.edit { putBoolean("app_lock_after_reboot", value) } }
    fun setAppLockBiometric(value: Boolean) { prefs.edit { putBoolean("app_lock_biometric", value) } }
    fun setAppLockBioConfirm(value: Boolean) { prefs.edit { putBoolean("app_lock_bio_confirm", value) } }
    fun setAppLockBioTimeout(seconds: Long) { prefs.edit { putLong("app_lock_bio_timeout", AppLock.normalizeBiometricTimeoutSeconds(seconds)) } }
    fun setAppLockBioAuto(value: Boolean) { prefs.edit { putBoolean("app_lock_bio_auto", value) } }

    fun savePinHash(hash: String, length: Int, enableLock: Boolean) {
        prefs.edit {
            putString("app_lock_pin_hash", hash)
            putInt("app_lock_pin_len", length)
            if (enableLock) putBoolean("app_lock_enabled", true)
        }
    }

    fun clearPinAndDisableLock() {
        prefs.edit {
            putBoolean("app_lock_enabled", false)
            putBoolean("app_lock_biometric", false)
            remove("app_lock_pin_hash")
            remove("app_lock_pin_len")
            remove("app_lock_failed")
            remove("app_lock_lockout_until")
            remove("app_lock_unlock_boot")
            remove("app_lock_unlock_elapsed")
            remove("app_lock_bg_at")
            remove("app_lock_pin_last_at")
        }
    }

    fun pinFailedAttempts(): Int = prefs.getInt("app_lock_failed", 0)
    fun pinRetryAfterMillis(now: Long = System.currentTimeMillis()): Long =
        (prefs.getLong("app_lock_lockout_until", 0L) - now).coerceAtLeast(0L)

    fun recordPinFailure(now: Long = System.currentTimeMillis()) {
        val next = pinFailedAttempts() + 1
        val cooldown = AppLock.pinLockoutMillis(next)
        prefs.edit {
            putInt("app_lock_failed", next)
            if (cooldown > 0L) putLong("app_lock_lockout_until", now + cooldown)
        }
    }

    fun clearPinFailures() {
        prefs.edit {
            remove("app_lock_failed")
            remove("app_lock_lockout_until")
        }
    }

    fun lastPinUnlockAt(): Long = prefs.getLong("app_lock_pin_last_at", 0L)
    fun appLockBackgroundAt(): Long = prefs.getLong("app_lock_bg_at", 0L)
    fun setAppLockBackgroundAt(ms: Long) { prefs.edit { putLong("app_lock_bg_at", ms) } }

    fun recordUnlock(usedBiometric: Boolean, now: Long, bootCount: Int, elapsedMs: Long) {
        prefs.edit {
            remove("app_lock_failed")
            remove("app_lock_lockout_until")
            remove("app_lock_bg_at")
            if (!usedBiometric) putLong("app_lock_pin_last_at", now)
            putInt("app_lock_unlock_boot", bootCount)
            putLong("app_lock_unlock_elapsed", elapsedMs)
        }
    }

    fun clearAppLockPersistedUnlock() {
        prefs.edit {
            remove("app_lock_unlock_boot")
            remove("app_lock_unlock_elapsed")
            remove("app_lock_bg_at")
        }
    }

    fun hasValidPersistedUnlock(bootCount: Int, elapsedMs: Long, lockAfterReboot: Boolean): Boolean {
        val storedBoot = prefs.getInt("app_lock_unlock_boot", -1)
        val storedElapsed = prefs.getLong("app_lock_unlock_elapsed", -1L)
        if (storedElapsed <= 0L) return false
        if (lockAfterReboot && AppLock.rebootedSinceUnlock(storedBoot, bootCount, storedElapsed, elapsedMs)) {
            return false
        }
        return true
    }

    companion object {
        const val PREFS_NAME = "starroad_prefs_v1"
    }
}
