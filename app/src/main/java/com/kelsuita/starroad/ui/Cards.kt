package com.kelsuita.starroad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.kelsuita.starroad.data.DividerConfig
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.DividerDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassCard as MiuixGlassCard
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationRailState
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.squircle.squircleClip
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

internal val ZeroCardMargin = PaddingValues(0.dp)

private class DividerYsHolder {
    var ys: FloatArray = FloatArray(0)
    var version by mutableIntStateOf(0)
}

/**
 * Official Miuix 0.9.5-rc07 [HorizontalDivider] with 16.dp horizontal inset, or edge-to-edge when
 * [DividerConfig.fullWidth] is enabled.
 */
@Composable
internal fun ItemDivider(
    modifier: Modifier = Modifier,
    horizontalInset: Dp = 16.dp,
) {
    val effectiveInset = if (LocalDividerConfig.current.fullWidth) 0.dp else horizontalInset
    HorizontalDivider(
        modifier = modifier.padding(horizontal = effectiveInset),
        thickness = DividerDefaults.Thickness,
        color = DividerDefaults.DividerColor,
    )
}

/**
 * Vertical container that draws official Miuix [DividerDefaults.Thickness] / [DividerDefaults.DividerColor]
 * horizontal dividers strictly between adjacent visible (`height > 0`) children. Keeps the exact same
 * composition tree when [showDividers] toggles so inner switches/animations never reset.
 */
@Composable
internal fun DividedVerticalLayout(
    showDividers: Boolean,
    modifier: Modifier = Modifier,
    horizontalInset: Dp = 16.dp,
    thickness: Dp = DividerDefaults.Thickness,
    color: Color = DividerDefaults.DividerColor,
    content: @Composable () -> Unit,
) {
    val holder = remember { DividerYsHolder() }
    val density = LocalDensity.current
    val effectiveInset = if (LocalDividerConfig.current.fullWidth) 0.dp else horizontalInset
    val insetPx = with(density) { effectiveInset.toPx() }
    val thicknessPx = with(density) { thickness.toPx() }
    val thicknessInt = thicknessPx.roundToInt().coerceAtLeast(1)
    Layout(
        content = content,
        modifier = modifier.drawWithContent {
            drawContent()
            if (showDividers) {
                @Suppress("UNUSED_VARIABLE")
                val v = holder.version
                val ys = holder.ys
                if (ys.isNotEmpty() && size.width > insetPx * 2f) {
                    for (i in ys.indices) {
                        val y = ys[i]
                        drawLine(
                            color = color,
                            start = Offset(insetPx, y),
                            end = Offset(size.width - insetPx, y),
                            strokeWidth = thicknessPx,
                        )
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val childConstraints = constraints.copy(minHeight = 0)
        val placeables = measurables.map { it.measure(childConstraints) }
        val visibleCount = if (showDividers) placeables.count { it.height > 0 } else 0
        val dividerCount = if (showDividers) (visibleCount - 1).coerceAtLeast(0) else 0
        val dividerYs = if (dividerCount > 0) FloatArray(dividerCount) else FloatArray(0)
        val totalHeight = placeables.sumOf { it.height } + dividerCount * thicknessInt
        val width = maxOf(constraints.minWidth, placeables.maxOfOrNull { it.width } ?: 0)
            .coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = totalHeight.coerceIn(constraints.minHeight, constraints.maxHeight)

        layout(width, height) {
            var y = 0
            var seenVisible = 0
            var dIdx = 0
            for (p in placeables) {
                if (showDividers && p.height > 0) {
                    if (seenVisible > 0) {
                        dividerYs[dIdx++] = y + thicknessInt / 2f
                        y += thicknessInt
                    }
                    p.placeRelative(0, y)
                    y += p.height
                    seenVisible++
                } else {
                    p.placeRelative(0, y)
                    y += p.height
                }
            }
            if (!holder.ys.contentEquals(dividerYs)) {
                holder.ys = dividerYs
                holder.version++
            }
        }
    }
}

/** Vertical container for nested option blocks (e.g. inside AnimatedVisibility in settings cards). */
@Composable
internal fun OptionDividerColumn(
    modifier: Modifier = Modifier,
    showDividers: Boolean = LocalOptionCardDividers.current,
    content: @Composable () -> Unit,
) {
    DividedVerticalLayout(
        showDividers = showDividers,
        modifier = modifier.fillMaxWidth(),
        content = content,
    )
}

/**
 * Starroad card delegating directly to Miuix's official [MiuixCard], which renders
 * Miuix's native G2 continuous squircle (`squircleSurface`, extension = 1.1f) identically to Starswish.
 */
@Composable
internal fun Card(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = AppCardRadius,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    colors: CardColors = CardDefaults.defaultColors(),
    showDividers: Boolean? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val zeroMargin = insideMargin == ZeroCardMargin
    val optionDividers = LocalOptionCardDividers.current
    val useDividedLayout = showDividers != null || zeroMargin
    val activeDividers = showDividers ?: (zeroMargin && optionDividers)
    MiuixCard(
        modifier = modifier,
        cornerRadius = cornerRadius,
        insideMargin = insideMargin,
        colors = colors,
    ) {
        if (useDividedLayout) {
            val columnScope = this
            DividedVerticalLayout(
                showDividers = activeDividers,
                modifier = Modifier.fillMaxWidth(),
            ) {
                columnScope.content()
            }
        } else {
            content()
        }
    }
}

/** Clickable counterpart of [Card] delegating directly to Miuix's official [MiuixCard]. */
@Composable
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
    showDividers: Boolean? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val zeroMargin = insideMargin == ZeroCardMargin
    val optionDividers = LocalOptionCardDividers.current
    val useDividedLayout = showDividers != null || (zeroMargin && onClick == null)
    val activeDividers = showDividers ?: (zeroMargin && onClick == null && optionDividers)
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
    ) {
        if (useDividedLayout) {
            val columnScope = this
            DividedVerticalLayout(
                showDividers = activeDividers,
                modifier = Modifier.fillMaxWidth(),
            ) {
                columnScope.content()
            }
        } else {
            content()
        }
    }
}

/** Glass card delegating directly to Miuix's official [MiuixGlassCard] (native G2 squircle). */
@Composable
internal fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = GlassCardDefaults.CornerRadius,
    insideMargin: PaddingValues = GlassCardDefaults.InsideMargin,
    colors: CardColors = GlassCardDefaults.colors(),
    showDividers: Boolean? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val zeroMargin = insideMargin == ZeroCardMargin
    val optionDividers = LocalOptionCardDividers.current
    val useDividedLayout = showDividers != null || zeroMargin
    val activeDividers = showDividers ?: (zeroMargin && optionDividers)
    MiuixGlassCard(
        modifier = modifier,
        cornerRadius = cornerRadius,
        insideMargin = insideMargin,
        colors = colors,
    ) {
        if (useDividedLayout) {
            val columnScope = this
            DividedVerticalLayout(
                showDividers = activeDividers,
                modifier = Modifier.fillMaxWidth(),
            ) {
                columnScope.content()
            }
        } else {
            content()
        }
    }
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
internal val LocalDividerConfig = compositionLocalOf { DividerConfig() }
internal val LocalOptionCardDividers = compositionLocalOf { false }

/** True while a top bar is rendered as the OS4 glass bar, so its actions use [GlassIconButton]. */
internal val LocalTopBarGlass = compositionLocalOf { false }

/** Horizontal inset reserved for an overlaid wide-screen navigation rail (fixed/non-glass). */
internal val LocalRailInset = compositionLocalOf { 0.dp }

/** Active OS4 [GlassNavigationRailState] on wide screens, read in layout phase for smooth expand/collapse. */
internal val LocalGlassRailState = compositionLocalOf<GlassNavigationRailState?> { null }

/** Reads [GlassNavigationRailState.progress] during layout only, matching Miuix OS4 SettingsShell. */
internal class GlassRailWindowInsets(
    private val rail: GlassNavigationRailState,
    private val clearCollapsedCapsule: Boolean = false,
) : WindowInsets {
    private fun width(density: Density): Int = with(density) {
        val expandedW = GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth
        val collapsedW = if (clearCollapsedCapsule && rail.collapsedWidth > 0.dp) {
            rail.collapsedStart + rail.collapsedWidth + 8.dp
        } else {
            0.dp
        }
        val currentW = collapsedW + (expandedW - collapsedW) * rail.progress
        currentW.roundToPx().coerceAtLeast(0)
    }

    override fun getLeft(density: Density, layoutDirection: LayoutDirection): Int =
        if (layoutDirection == LayoutDirection.Ltr) width(density) else 0

    override fun getRight(density: Density, layoutDirection: LayoutDirection): Int =
        if (layoutDirection == LayoutDirection.Rtl) width(density) else 0

    override fun getTop(density: Density): Int = 0
    override fun getBottom(density: Density): Int = 0
}

@Composable
internal fun Modifier.railStartPadding(clearCollapsedCapsule: Boolean = false): Modifier {
    val glassRail = LocalGlassRailState.current
    if (glassRail != null) {
        val insets = remember(glassRail, clearCollapsedCapsule) {
            GlassRailWindowInsets(glassRail, clearCollapsedCapsule)
        }
        return this.padding(insets.asPaddingValues())
    }
    val staticInset = LocalRailInset.current
    return if (staticInset > 0.dp) this.padding(start = staticInset) else this
}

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
    showDividers: Boolean? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalSheetGlass.current) {
        GlassCard(
            modifier = modifier,
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            showDividers = showDividers,
            content = content,
        )
    } else {
        Card(
            modifier = modifier,
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            showDividers = showDividers,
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
    val density = LocalPlatformDensity.current ?: LocalDensity.current
    val horizontalSafe = WindowInsets.systemBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal)
    val safeLeftPx = horizontalSafe.getLeft(density, LayoutDirection.Ltr)
    val safeRightPx = horizontalSafe.getRight(density, LayoutDirection.Ltr)
    val widthDp = with(density) { size.width.toDp() }
    val heightDp = with(density) { size.height.toDp() }
    val remainingWidthDp = with(density) { (size.width - safeLeftPx - safeRightPx).coerceAtLeast(0).toDp() }
    return remainingWidthDp >= 600.dp && (widthDp >= 840.dp || heightDp < widthDp * 1.2f)
}

@Composable
internal fun Modifier.horizontalCutoutPadding(): Modifier =
    this.windowInsetsPadding(
        WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
    )

/**
 * Applies horizontal safe insets (systemBars + displayCutout) together with rail start clearance.
 * When [clearCollapsedCapsule] is true and a collapsed OS4 [GlassNavigationRail] is active, uses
 * `union` on the start side so window-origin `collapsedStart` does not double-count the start cutout.
 */
@Composable
internal fun Modifier.horizontalSafeAndRailPadding(clearCollapsedCapsule: Boolean = false): Modifier {
    val safeHoriz = WindowInsets.systemBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal)
    val glassRail = LocalGlassRailState.current
    if (glassRail != null) {
        val railInsets = remember(glassRail, clearCollapsedCapsule) {
            GlassRailWindowInsets(glassRail, clearCollapsedCapsule)
        }
        return if (clearCollapsedCapsule && !glassRail.expanded && glassRail.collapsedWidth > 0.dp) {
            this.windowInsetsPadding(safeHoriz.union(railInsets))
        } else {
            this.windowInsetsPadding(safeHoriz).padding(railInsets.asPaddingValues())
        }
    }
    return this.windowInsetsPadding(safeHoriz).railStartPadding(clearCollapsedCapsule = false)
}

@Composable
internal fun navBarBottomPadding(): Dp =
    WindowInsets.systemBars
        .union(WindowInsets.displayCutout)
        .union(WindowInsets.captionBar)
        .only(WindowInsetsSides.Bottom)
        .asPaddingValues()
        .calculateBottomPadding()

@Composable
internal fun imeVisible(): Boolean =
    WindowInsets.ime.getBottom(LocalDensity.current) > 0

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
            .railStartPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(modifier = Modifier.widthIn(max = AppMaxContentWidth).fillMaxWidth()) {
            content()
        }
    }
}

/** Picks a readable foreground (black or white) for an arbitrary solid background color. */
internal fun readableOnColor(background: Color): Color =
    if (background.luminance() > 0.38f) Color.Black else Color.White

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
    val brush = remember(color) {
        Brush.linearGradient(
            listOf(
                lerp(color, Color.White, 0.16f),
                color,
                lerp(color, Color.Black, 0.12f),
            ),
        )
    }
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .squircleClip(cornerDp.dp)
            .background(brush),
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
