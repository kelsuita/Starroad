package com.kelsuita.starroad.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class PreferencesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun appearance(): Appearance = Appearance(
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
        liquidBarBlurRadius = prefs.getInt("liquid_bar_blur_radius", 25).coerceIn(0, 40),
        amountsHidden = prefs.getBoolean("amounts_hidden", false),
    )

    fun setAmountsHidden(hidden: Boolean) {
        prefs.edit { putBoolean("amounts_hidden", hidden) }
    }

    fun accountingSettings(): AccountingSettings {
        val raw = prefs.getString("accounting_settings_json", null) ?: return AccountingSettings()
        return runCatching { json.decodeFromString<AccountingSettings>(raw) }
            .getOrDefault(AccountingSettings())
    }

    fun setAccountingSettings(settings: AccountingSettings) {
        prefs.edit { putString("accounting_settings_json", json.encodeToString(settings)) }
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
