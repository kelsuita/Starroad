package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Starroad unified card corner radius per spec §4.3 (NOT screen corner radius). */
internal val AppCardRadius = 16.dp

/** Max content width on wide screens / tablets per spec §4.1. */
internal val AppMaxContentWidth = 880.dp

internal val LocalModalBackdrop = compositionLocalOf<top.yukonga.miuix.kmp.blur.LayerBackdrop?> { null }
internal val LocalBlurActive = compositionLocalOf { false }
internal val LocalStockPalette = compositionLocalOf { true }
internal val LocalExpenseRedIncomeGreen = compositionLocalOf { true }

/** True while a top bar is rendered as the OS4 glass bar, so its actions use [GlassIconButton]. */
internal val LocalTopBarGlass = compositionLocalOf { false }

/** Horizontal inset reserved for an overlaid wide-screen navigation rail. */
internal val LocalRailInset = compositionLocalOf { 0.dp }

/** True while content is hosted inside a glass bottom sheet, switching Card/TextField to Glass*. */
internal val LocalSheetGlass = compositionLocalOf { false }

/** Page and scaffold surface color: Miuix `surface` (not `background`) so cards keep separation. */
@Composable
internal fun pageSurfaceColor(): Color = MiuixTheme.colorScheme.surface

/** Official selected-state container/content pair for chips, groups and list selections. */
@Composable
internal fun selectedContainerColor(): Color = MiuixTheme.colorScheme.tertiaryContainer

@Composable
internal fun selectedContentColor(): Color = MiuixTheme.colorScheme.onTertiaryContainer

/**
 * Blur-aware card for bottom sheets and dialogs: uses [GlassCard] only inside a real glass
 * surface, and falls back to the standard [Card] when blur is unavailable.
 */
@Composable
internal fun SheetCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = AppCardRadius,
    insideMargin: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalSheetGlass.current) {
        GlassCard(
            modifier = modifier,
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            content = content,
        )
    } else {
        Card(
            modifier = modifier,
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            content = content,
        )
    }
}

/** Blur-aware text field matching [SheetCard]'s fallback contract. */
@Composable
internal fun SheetTextField(
    state: TextFieldState,
    label: String = "",
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    useLabelAsPlaceholder: Boolean = true,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.SingleLine,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    if (LocalSheetGlass.current) {
        GlassTextField(
            state = state,
            modifier = modifier,
            label = label,
            enabled = enabled,
            useLabelAsPlaceholder = useLabelAsPlaceholder,
            lineLimits = lineLimits,
            keyboardOptions = keyboardOptions,
            inputTransformation = inputTransformation,
            outputTransformation = outputTransformation,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
        )
    } else {
        TextField(
            state = state,
            modifier = modifier,
            label = label,
            enabled = enabled,
            useLabelAsPlaceholder = useLabelAsPlaceholder,
            lineLimits = lineLimits,
            keyboardOptions = keyboardOptions,
            inputTransformation = inputTransformation,
            outputTransformation = outputTransformation,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
        )
    }
}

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
        modifier = modifier
            .fillMaxWidth()
            .padding(start = LocalRailInset.current),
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
