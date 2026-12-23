package com.kelsuita.starroad

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowInsetsControllerCompat
import com.kelsuita.starroad.data.AppUpdates
import com.kelsuita.starroad.data.KEY_COLOR_VALUES
import com.kelsuita.starroad.data.UpdateNotifications
import com.kelsuita.starroad.data.normalizeUiScale
import com.kelsuita.starroad.data.withMonet
import com.kelsuita.starroad.sync.ReminderNotifications
import com.kelsuita.starroad.sync.ReminderScheduler
import com.kelsuita.starroad.ui.LocalBlurActive
import com.kelsuita.starroad.ui.LocalExpenseRedIncomeGreen
import com.kelsuita.starroad.ui.LocalStockPalette
import com.kelsuita.starroad.ui.StarroadBackPreview
import org.json.JSONObject
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

@SuppressLint("InlinedApi")
private fun monetSeedColor(context: Context): Color? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) runCatching {
        val json = Settings.Secure.getString(context.contentResolver, "theme_customization_overlay_packages")
        val hex = json?.let { JSONObject(it).optString("android.theme.customization.system_palette") }.orEmpty()
        if (hex.isNotBlank()) {
            return Color(android.graphics.Color.parseColor(if (hex.startsWith("#")) hex else "#$hex"))
        }
    }
    return runCatching {
        Color(context.resources.getColor(android.R.color.system_accent1_500, context.theme))
    }.getOrNull()
}

class MainActivity : ComponentActivity() {
    private var resumeTick by mutableIntStateOf(0)
    private var pendingDeepRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as StarroadApplication
        val prefs = app.preferences
        UpdateNotifications.ensureChannel(this)
        ReminderNotifications.ensureChannels(this)
        if (savedInstanceState == null) {
            handleLaunchIntent(intent)
        }

        setContent {
            var appearance by remember { mutableStateOf(prefs.appearance()) }
            var accountingSettings by remember { mutableStateOf(prefs.accountingSettings()) }
            var displaySettings by remember { mutableStateOf(prefs.displaySettings()) }
            var reminderSettings by remember { mutableStateOf(prefs.reminderSettings()) }
            var extensionSettings by remember { mutableStateOf(prefs.extensionSettings()) }
            var developerMode by remember { mutableStateOf(prefs.developerMode()) }

            val systemDark = isSystemInDarkTheme()
            val dark = when (appearance.themeMode) {
                1 -> true
                2 -> false
                else -> systemDark
            }
            val monetSeed = remember(resumeTick) { monetSeedColor(this@MainActivity) }
            val monetAvailable = monetSeed != null
            val effectiveKeyColor = appearance.withMonet(appearance.monetEnabled, monetAvailable).keyColorIndex
            val keyColor: Color? = if (appearance.monetEnabled && effectiveKeyColor in 1..KEY_COLOR_VALUES.size) {
                Color(KEY_COLOR_VALUES[effectiveKeyColor - 1])
            } else {
                null
            }
            val stockPalette = !appearance.monetEnabled
            val colorSchemeMode = when {
                !appearance.monetEnabled -> if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light
                keyColor != null -> if (dark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight
                else -> ColorSchemeMode.MonetSystem
            }
            val paletteStyle = ThemePaletteStyle.entries.getOrElse(appearance.paletteStyle) {
                ThemePaletteStyle.TonalSpot
            }
            val colorSpec = ThemeColorSpec.entries.getOrElse(appearance.colorSpec) {
                ThemeColorSpec.Spec2025
            }
            val controller = remember(colorSchemeMode, keyColor, paletteStyle, colorSpec, dark) {
                ThemeController(
                    colorSchemeMode = colorSchemeMode,
                    keyColor = keyColor,
                    paletteStyle = paletteStyle,
                    colorSpec = colorSpec,
                    isDark = dark,
                )
            }
            val blurActive = appearance.blurEnabled &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                isRuntimeShaderSupported()

            if (Build.VERSION.SDK_INT >= 34 && appearance.predictiveBackEnabled && appearance.predictiveBackFix) {
                StarroadBackPreview(this@MainActivity)
            }

            SideEffect {
                WindowInsetsControllerCompat(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }

            val baseDensity = LocalDensity.current
            val scaledDensity = remember(baseDensity, appearance.uiScale) {
                Density(
                    density = baseDensity.density * normalizeUiScale(appearance.uiScale),
                    fontScale = baseDensity.fontScale,
                )
            }

            CompositionLocalProvider(
                LocalDensity provides scaledDensity,
                LocalBlurActive provides blurActive,
                LocalStockPalette provides stockPalette,
                LocalExpenseRedIncomeGreen provides appearance.expenseRedIncomeGreen,
            ) {
                MiuixTheme(controller = controller) {
                    val pureBlackOverride = dark && appearance.pureBlackBackground
                    val scheme = if (pureBlackOverride) {
                        MiuixTheme.colorScheme.copy(background = Color.Black, surface = Color.Black)
                    } else {
                        MiuixTheme.colorScheme
                    }
                    MiuixTheme(colors = scheme) {
                        StarroadApp(
                            activity = this,
                            database = app.database,
                            importRepository = app.importRepository,
                            detailRepository = app.detailRepository,
                            masterDataRepository = app.masterDataRepository,
                            appearance = appearance,
                            accountingSettings = accountingSettings,
                            displaySettings = displaySettings,
                            reminderSettings = reminderSettings,
                            extensionSettings = extensionSettings,
                            developerMode = developerMode,
                            monetAvailable = monetAvailable,
                            dark = dark,
                            pendingDeepRoute = pendingDeepRoute,
                            onClearDeepRoute = { pendingDeepRoute = null },
                            onToggleAmountsHidden = {
                                val next = appearance.copy(amountsHidden = !appearance.amountsHidden)
                                prefs.setAppearance(next)
                                appearance = next
                            },
                            onUpdateAppearance = { next ->
                                prefs.setAppearance(next)
                                appearance = next
                            },
                            onUpdateAccountingSettings = { next ->
                                prefs.setAccountingSettings(next)
                                accountingSettings = next
                            },
                            onUpdateDisplaySettings = { next ->
                                prefs.setDisplaySettings(next)
                                displaySettings = next
                            },
                            onUpdateReminderSettings = { next ->
                                prefs.setReminderSettings(next)
                                reminderSettings = next
                            },
                            onUpdateExtensionSettings = { next ->
                                prefs.setExtensionSettings(next)
                                extensionSettings = next
                            },
                            onSetDeveloperMode = { enabled ->
                                prefs.setDeveloperMode(enabled)
                                developerMode = enabled
                                if (!enabled) appearance = prefs.appearance()
                            },
                            onLanguageChange = { lang ->
                                prefs.setLanguage(lang)
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = application as StarroadApplication
        AppUpdates.checkOnOpen(this, BuildConfig.VERSION_NAME)
        ReminderScheduler.sync(this, app.preferences.reminderSettings())
        resumeTick++
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(AppUpdates.EXTRA_INSTALL_UPDATE, false)) {
            intent.removeExtra(AppUpdates.EXTRA_INSTALL_UPDATE)
            AppUpdates.install(this)
        } else if (intent.getBooleanExtra(AppUpdates.EXTRA_OPEN_UPDATE, false)) {
            intent.removeExtra(AppUpdates.EXTRA_OPEN_UPDATE)
            AppUpdates.reopenDialog()
        }
        intent.getStringExtra(ReminderNotifications.EXTRA_OPEN_ROUTE)?.let { route ->
            pendingDeepRoute = route
            intent.removeExtra(ReminderNotifications.EXTRA_OPEN_ROUTE)
        }
    }
}
