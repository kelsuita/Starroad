package com.kelsuita.starroad.ui

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.SinkFeedback
import top.yukonga.miuix.kmp.utils.TiltFeedback
import top.yukonga.miuix.kmp.utils.pressable

/** Starroad unified card corner radius (matches Xingyuan / GlassCardDefaults 20dp G2 curve). */
internal val AppCardRadius = 20.dp

/** G2 continuous-curvature rounded rectangle used for every Starroad card. */
@Composable
internal fun continuousCardShape(cornerRadius: Dp): RoundedRectangle =
    remember(cornerRadius) { RoundedRectangle(cornerRadius, RoundedCornerStyle.Continuous) }

/**
 * Shrinks the measured height of a section header by [afterSpacing] so the parent
 * `Arrangement.spacedBy(afterSpacing)` leaves only Miuix's 8dp bottom title padding between
 * the title and the following card (matching Xingyuan's section spacing).
 */
internal fun Modifier.sectionSpacingReduction(afterSpacing: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val reduced = (placeable.height - afterSpacing.roundToPx()).coerceAtLeast(0)
    layout(placeable.width, reduced) {
        placeable.place(0, 0)
    }
}

/**
 * Section title above a large card group. Keeps Miuix [SmallTitle] typography/padding while
 * making the title-to-card gap 8dp (instead of 8dp + parent 12dp spacing).
 */
@Composable
internal fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    insideMargin: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    afterSpacing: Dp = 12.dp,
) {
    SmallTitle(
        text = text,
        modifier = modifier.sectionSpacingReduction(afterSpacing),
        insideMargin = insideMargin,
    )
}

/**
 * Miuix-styled card whose corners use kyant0 shapes' G2 continuous curvature
 * ([RoundedCornerStyle.Continuous]) instead of Miuix's default squircle extension.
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
    val shape = continuousCardShape(cornerRadius)
    CompositionLocalProvider(LocalContentColor provides colors.contentColor) {
        Box(
            modifier = modifier
                .semantics(mergeDescendants = false) {
                    isTraversalGroup = true
                }
                .clip(shape)
                .background(colors.color),
            propagateMinConstraints = true,
        ) {
            Column(
                modifier = Modifier.padding(insideMargin),
                content = content,
            )
        }
    }
}

/** Clickable counterpart of [Card], mirroring Miuix's press feedback with G2 continuous corners. */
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
    content: @Composable ColumnScope.() -> Unit,
) {
    val hasOnClick = onClick != null
    val hasLongPress = onLongPress != null
    val isClickable = hasOnClick || hasLongPress
    val needsInteractionSource = isClickable || pressFeedbackType != PressFeedbackType.None || holdDownState
    val interactionSource = if (needsInteractionSource) remember { MutableInteractionSource() } else null
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongPress by rememberUpdatedState(onLongPress)

    val pressFeedback = remember(pressFeedbackType) {
        when (pressFeedbackType) {
            PressFeedbackType.None -> null
            PressFeedbackType.Sink -> SinkFeedback()
            PressFeedbackType.Tilt -> TiltFeedback()
        }
    }

    val usedInteractionSource = if (pressFeedback != null) interactionSource else null
    val indicationToUse = if (showIndication) LocalIndication.current else null

    val clickableModifier = remember(isClickable, hasLongPress, interactionSource, indicationToUse) {
        if (isClickable && interactionSource != null) {
            Modifier.combinedClickable(
                interactionSource = interactionSource,
                indication = indicationToUse,
                onClick = { currentOnClick?.invoke() },
                onLongClick = if (hasLongPress) {
                    { currentOnLongPress?.invoke() }
                } else {
                    null
                },
            )
        } else {
            Modifier
        }
    }

    val shape = continuousCardShape(cornerRadius)
    CompositionLocalProvider(LocalContentColor provides colors.contentColor) {
        Box(
            modifier = modifier
                .semantics(mergeDescendants = false) {
                    isTraversalGroup = true
                }
                .clip(shape)
                .background(colors.color)
                .pressable(
                    interactionSource = usedInteractionSource,
                    indication = pressFeedback,
                    delay = null,
                ),
            propagateMinConstraints = true,
        ) {
            Column(
                modifier = Modifier
                    .then(clickableModifier)
                    .padding(insideMargin),
                content = content,
            )
        }
    }
}

/** G2-continuous counterpart of Miuix's [GlassCard], sharing its translucent glass fill colors. */
@Composable
@NonRestartableComposable
internal fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = GlassCardDefaults.CornerRadius,
    insideMargin: PaddingValues = GlassCardDefaults.InsideMargin,
    colors: CardColors = GlassCardDefaults.colors(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier,
        cornerRadius = cornerRadius,
        insideMargin = insideMargin,
        colors = colors,
        content = content,
    )
}

/** Clickable counterpart of [GlassCard] with G2 continuous corners. */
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
    Card(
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
