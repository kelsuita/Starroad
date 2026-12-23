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

    companion object {
        const val PREFS_NAME = "starroad_prefs_v1"
    }
}
