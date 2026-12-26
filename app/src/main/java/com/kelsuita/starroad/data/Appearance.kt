package com.kelsuita.starroad.data

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

const val PALETTE_STYLE_MAX = 9
const val KEY_COLOR_COUNT = 7
val KEY_COLOR_VALUES = listOf(
    0xFF3482FF,
    0xFF36D167,
    0xFF7C4DFF,
    0xFFFFB21D,
    0xFFFF5722,
    0xFFE91E63,
    0xFF00BCD4,
)
val KEY_COLOR_LABELS = listOf(
    "theme.color_blue",
    "theme.color_green",
    "theme.color_purple",
    "theme.color_yellow",
    "theme.color_orange",
    "theme.color_pink",
    "theme.color_teal",
)

val Spec2025SupportedPaletteStyles = setOf(
    ThemePaletteStyle.TonalSpot,
    ThemePaletteStyle.Neutral,
    ThemePaletteStyle.Vibrant,
    ThemePaletteStyle.Expressive,
)

const val LIQUID_BAR_BLUR_DEFAULT_PX = 25
const val LIQUID_BAR_BLUR_MAX_PX = 40

const val UI_SCALE_MIN = 0.8f
const val UI_SCALE_MAX = 1.1f
const val UI_SCALE_DEFAULT = 0.95f

fun normalizeUiScale(value: Float): Float =
    if (value.isFinite()) value.coerceIn(UI_SCALE_MIN, UI_SCALE_MAX) else UI_SCALE_DEFAULT

/** Devices without a wallpaper palette can still generate a scheme from a fixed seed. */
internal fun Appearance.withMonet(enabled: Boolean, wallpaperAvailable: Boolean): Appearance = copy(
    monetEnabled = enabled,
    keyColorIndex = if (enabled && !wallpaperAvailable && keyColorIndex == 0) 1 else keyColorIndex,
)

/**
 * Defaults strictly follow Starroad specification §5.6:
 * - Follow system theme (0), Monet off, key color default (0), pure black off
 * - Blur & motion on
 * - Expense red / income green (`expenseRedIncomeGreen = true`)
 * - Floating nav bar off, floating style Miuix floating (0)
 * - Predictive back on, predictive back fix off, swipe back on
 * - Pager interception = CrossAxis (1), UI scale = 1.0
 * - Liquid glass blur radius = 25px
 */
@Serializable
data class Appearance(
    val themeMode: Int = 0, // 0 system, 1 dark, 2 light
    val monetEnabled: Boolean = false,
    val keyColorIndex: Int = 0,
    val paletteStyle: Int = 0,
    val colorSpec: Int = 1,
    val blurEnabled: Boolean = true,
    val pureBlackBackground: Boolean = false,
    val expenseRedIncomeGreen: Boolean = true,
    val floatingNavBar: Boolean = false,
    val floatingNavBarStyle: Int = 0, // 0 Miuix floating, 1 Miuix glass, 2 Liquid glass
    val predictiveBackEnabled: Boolean = true,
    val predictiveBackFix: Boolean = false,
    val swipeBackEnabled: Boolean = true,
    val pagerInterceptionMode: Int = 1, // 0 native, 1 cross-axis
    val uiScale: Float = UI_SCALE_DEFAULT,
    val liquidBarBlurRadius: Int = 25,
    val amountsHidden: Boolean = false,
    val fontMode: Int = 0, // 0 follow system, 1 downloaded Dream Han Serif VF, 2 custom imported font
    val fontWeight: Int = 400,
    val customFontName: String = "",
    val fontRevision: Int = 0,
)
