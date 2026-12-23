package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.basic.Icon
import androidx.compose.ui.graphics.vector.ImageVector

/** Starroad unified card corner radius per spec §4.3 (NOT screen corner radius). */
internal val AppCardRadius = 16.dp

/** Max content width on wide screens / tablets per spec §4.1. */
internal val AppMaxContentWidth = 880.dp

internal val LocalModalBackdrop = compositionLocalOf<LayerBackdrop?> { null }
internal val LocalBlurActive = compositionLocalOf { false }
internal val LocalStockPalette = compositionLocalOf { true }
internal val LocalExpenseRedIncomeGreen = compositionLocalOf { true }

/**
 * Matches Miuix adaptive wide-window rule (§4.1):
 * `windowWidth >= 840.dp || (windowWidth >= 600.dp && windowHeight < windowWidth * 1.2f)`.
 */
@Composable
internal fun isMiuixWideWindow(): Boolean {
    val size = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val widthDp = with(density) { size.width.toDp() }
    val heightDp = with(density) { size.height.toDp() }
    return widthDp >= 840.dp || (widthDp >= 600.dp && heightDp < widthDp * 1.2f)
}

@Composable
internal fun CenteredContentBox(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(modifier = Modifier.fillMaxWidth().widthIn(max = AppMaxContentWidth)) {
            content()
        }
    }
}

@Composable
internal fun ColoredSymbolBadge(
    icon: ImageVector,
    color: Color,
    sizeDp: Int = 36,
    iconSizeDp: Int = 20,
    cornerDp: Int = 10,
    tint: Color = Color.White,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .squircleSurface(color = color, cornerRadius = cornerDp.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(iconSizeDp.dp),
            tint = tint,
        )
    }
}

/** Semantic amount colors honoring `expenseRedIncomeGreen`. */
@Composable
internal fun expenseColor(): Color =
    if (LocalExpenseRedIncomeGreen.current) Color(0xFFE53935) else Color(0xFF1E9F4E)

@Composable
internal fun incomeColor(): Color =
    if (LocalExpenseRedIncomeGreen.current) Color(0xFF1E9F4E) else Color(0xFFE53935)
