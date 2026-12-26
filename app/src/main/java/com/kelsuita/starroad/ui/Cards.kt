package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassCard as MiuixGlassCard
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/** Starroad unified card corner radius (matches Starswish / GlassCardDefaults 20dp G2 squircle). */
internal val AppCardRadius = 20.dp

/**
 * Shrinks the measured height of a section header by [afterSpacing] so the parent
 * `Arrangement.spacedBy(afterSpacing)` leaves only Miuix's 8dp bottom title padding between
 * the title and the following card (matching Xingyuan's section spacing).
 */
internal val SectionTitlePadding = PaddingValues(start = 16.dp, top = 8.dp, bottom = 8.dp)

/**
 * Starswish-aligned section wrapper: pairs a stock Miuix [SmallTitle] with its card(s) inside a
 * plain [Column] so title-to-card spacing is always exact (8dp) without any negative-height hacks.
 */
@Composable
internal fun CardSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SmallTitle(text = title, insideMargin = SectionTitlePadding)
        content()
    }
}

/**
 * Starroad card delegating directly to Miuix's official [MiuixCard], which renders
 * Miuix's native G2 continuous squircle (`squircleSurface`, extension = 1.1f) identically to Starswish.
 */
@Composable
@NonRestartableComposable
internal fun Card(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = AppCardRadius,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    colors: CardColors = CardDefaults.defaultColors(),
    content: @Composable ColumnScope.() -> Unit,
) {
    MiuixCard(
        modifier = modifier,
        cornerRadius = cornerRadius,
        insideMargin = insideMargin,
        colors = colors,
        content = content,
    )
}

/** Clickable counterpart of [Card] delegating directly to Miuix's official [MiuixCard]. */
@Composable
@NonRestartableComposable
internal fun Card(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = AppCardRadius,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    colors: CardColors = CardDefaults.defaultColors(),
    pressFeedbackType: PressFeedbackType = PressFeedbackType.None,
    showIndication: Boolean = false,
    holdDownState: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    MiuixCard(
        modifier = modifier,
        cornerRadius = cornerRadius,
        insideMargin = insideMargin,
        colors = colors,
        pressFeedbackType = pressFeedbackType,
        showIndication = showIndication,
        holdDownState = holdDownState,
        onClick = onClick,
        onLongPress = onLongPress,
        content = content,
    )
}

/** Glass card delegating directly to Miuix's official [MiuixGlassCard] (native G2 squircle). */
@Composable
@NonRestartableComposable
internal fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = GlassCardDefaults.CornerRadius,
    insideMargin: PaddingValues = GlassCardDefaults.InsideMargin,
    colors: CardColors = GlassCardDefaults.colors(),
    content: @Composable ColumnScope.() -> Unit,
) {
    MiuixGlassCard(
        modifier = modifier,
        cornerRadius = cornerRadius,
        insideMargin = insideMargin,
        colors = colors,
        content = content,
    )
}

/** Clickable counterpart of [GlassCard] delegating directly to Miuix's official [MiuixGlassCard]. */
@Composable
@NonRestartableComposable
internal fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = GlassCardDefaults.CornerRadius,
    insideMargin: PaddingValues = GlassCardDefaults.InsideMargin,
    colors: CardColors = GlassCardDefaults.colors(),
    pressFeedbackType: PressFeedbackType = PressFeedbackType.None,
    showIndication: Boolean = false,
    holdDownState: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    MiuixGlassCard(
        modifier = modifier,
        cornerRadius = cornerRadius,
        insideMargin = insideMargin,
        colors = colors,
        pressFeedbackType = pressFeedbackType,
        showIndication = showIndication,
        holdDownState = holdDownState,
        onClick = onClick,
        onLongPress = onLongPress,
        content = content,
    )
}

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
internal fun Modifier.horizontalCutoutPadding(): Modifier =
    this.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))

@Composable
internal fun navBarBottomPadding(): Dp =
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/** Safe bottom padding for scrollable secondary-page content so the last item clears the gesture bar. */
@Composable
internal fun pageBottomPadding(innerPadding: PaddingValues, extra: Dp = 28.dp): Dp =
    maxOf(innerPadding.calculateBottomPadding(), navBarBottomPadding()) + extra

/** Safe padding for a secondary-page [FloatingActionButton] clearing both horizontal display cutouts and the gesture bar. */
@Composable
internal fun Modifier.fabSafePadding(extraBottom: Dp = 8.dp): Modifier =
    this.horizontalCutoutPadding().padding(bottom = navBarBottomPadding() + extraBottom)

/**
 * Unified back handler using [NavigationBackHandler] so child pages participate cleanly in
 * Android 14+ predictive back dispatch alongside [com.kelsuita.starroad.RootBackCoordinator]
 * without conflicting with legacy `BackHandler` registrations.
 */
@Composable
internal fun AppBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
) {
    val navState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = navState,
        isBackEnabled = enabled,
        onBackCompleted = onBack,
    )
}

@Composable
internal fun CenteredContentBox(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .horizontalCutoutPadding()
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

/** Semantic amount colors honoring `expenseRedIncomeGreen` and adapting contrast for dark surfaces. */
@Composable
internal fun expenseColor(): Color {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val red = if (isDark) Color(0xFFFF6B66) else Color(0xFFE53935)
    val green = if (isDark) Color(0xFF4CD97B) else Color(0xFF1E9F4E)
    return if (LocalExpenseRedIncomeGreen.current) red else green
}

@Composable
internal fun incomeColor(): Color {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val red = if (isDark) Color(0xFFFF6B66) else Color(0xFFE53935)
    val green = if (isDark) Color(0xFF4CD97B) else Color(0xFF1E9F4E)
    return if (LocalExpenseRedIncomeGreen.current) green else red
}
