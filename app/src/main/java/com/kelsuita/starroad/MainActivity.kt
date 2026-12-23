package com.kelsuita.starroad

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowInsetsControllerCompat
import com.kelsuita.starroad.data.KEY_COLOR_VALUES
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.normalizeUiScale
import com.kelsuita.starroad.ui.LocalBlurActive
import com.kelsuita.starroad.ui.LocalExpenseRedIncomeGreen
import com.kelsuita.starroad.ui.LocalStockPalette
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as StarroadApplication
        val prefs = app.preferences

        setContent {
            var appearance by remember { mutableStateOf(prefs.appearance()) }
            var accountingSettings by remember { mutableStateOf(prefs.accountingSettings()) }
            val systemDark = isSystemInDarkTheme()
            val dark = when (appearance.themeMode) {
                1 -> true
                2 -> false
                else -> systemDark
            }
            val stockPalette = !appearance.monetEnabled && appearance.keyColorIndex == 0
            val colorSchemeMode = when {
                appearance.monetEnabled && appearance.themeMode == 1 -> ColorSchemeMode.MonetDark
                appearance.monetEnabled && appearance.themeMode == 2 -> ColorSchemeMode.MonetLight
                appearance.monetEnabled -> ColorSchemeMode.MonetSystem
                appearance.themeMode == 1 -> ColorSchemeMode.Dark
                appearance.themeMode == 2 -> ColorSchemeMode.Light
                else -> ColorSchemeMode.System
            }
            val keyColor: Color? = if (appearance.keyColorIndex in 1..KEY_COLOR_VALUES.size) {
                Color(KEY_COLOR_VALUES[appearance.keyColorIndex - 1])
            } else {
                null
            }
            val paletteStyle = ThemePaletteStyle.entries.getOrElse(appearance.paletteStyle) {
                ThemePaletteStyle.TonalSpot
            }
            val colorSpec = ThemeColorSpec.entries.getOrElse(appearance.colorSpec) {
                ThemeColorSpec.Spec2025
            }
            val controller = remember(colorSchemeMode, keyColor, paletteStyle, colorSpec) {
                ThemeController(
                    colorSchemeMode = colorSchemeMode,
                    keyColor = keyColor,
                    paletteStyle = paletteStyle,
                    colorSpec = colorSpec,
                )
            }
            val blurActive = appearance.blurEnabled &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                isRuntimeShaderSupported()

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
                    StarroadApp(
                        activity = this,
                        database = app.database,
                        importRepository = app.importRepository,
                        detailRepository = app.detailRepository,
                        masterDataRepository = app.masterDataRepository,
                        appearance = appearance,
                        accountingSettings = accountingSettings,
                        dark = dark,
                        onToggleAmountsHidden = {
                            val next = !appearance.amountsHidden
                            prefs.setAmountsHidden(next)
                            appearance = appearance.copy(amountsHidden = next)
                        },
                        onUpdateAccountingSettings = { next ->
                            prefs.setAccountingSettings(next)
                            accountingSettings = next
                        },
                    )
                }
            }
        }
    }
}
