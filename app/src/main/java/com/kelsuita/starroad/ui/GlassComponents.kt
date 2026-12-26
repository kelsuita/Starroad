package com.kelsuita.starroad.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Unified segmented switcher following Miuix 0.9.5-rc06:
 * - Blur ON: always [GlassSegmentedTabRow] sampling a sibling [LayerBackdrop] (avoids self-sampling
 *   or RenderNode cycles inside cards and bottom sheets).
 * - Blur OFF: falls back to classic [TabRowWithContour].
 */
@Composable
internal fun SegmentedTypeRow(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    insideCard: Boolean = false,
    primaryFallback: Boolean = false,
) {
    val blurActive = LocalBlurActive.current
    if (blurActive) {
        val inContainer = insideCard || LocalSheetGlass.current
        val backdropColor = if (inContainer) {
            MiuixTheme.colorScheme.surfaceContainer
        } else {
            pageSurfaceColor()
        }
        Box(modifier.fillMaxWidth()) {
            val rowBackdrop = rememberLayerBackdrop(backgroundColor = backdropColor)
            Box(
                Modifier
                    .matchParentSize()
                    .clip(CircleShape)
                    .layerBackdrop(rowBackdrop)
                    .background(backdropColor),
            )
            GlassSegmentedTabRow(
                tabs = tabs,
                selectedIndex = selectedIndex,
                onSelect = onSelect,
                backdrop = rowBackdrop,
                shadow = if (inContainer) null else GlassShadows.Float,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    } else if (primaryFallback) {
        GlassTabRow(
            tabs = tabs,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            backdrop = null,
            colors = GlassTabRowDefaults.primaryColors(),
            modifier = modifier.fillMaxWidth(),
        )
    } else {
        TabRowWithContour(
            tabs = tabs,
            selectedTabIndex = selectedIndex,
            onTabSelected = onSelect,
            modifier = modifier.fillMaxWidth(),
            colors = TabRowDefaults.tabRowColors(
                backgroundColor = MiuixTheme.colorScheme.surfaceContainerHigh,
                selectedBackgroundColor = MiuixTheme.colorScheme.surfaceContainer,
                selectedContentColor = MiuixTheme.colorScheme.onBackground,
            ),
            maxWidth = Dp.Infinity,
        )
    }
}

/**
 * Caps a bottom-sheet body height to a fraction of the current window height (subtracting IME
 * when visible) so sheets never overflow landscape screens or get clipped behind the keyboard.
 */
@Composable
internal fun Modifier.sheetMaxHeight(
    fraction: Float = 0.66f,
    minHeight: Dp = 180.dp,
): Modifier {
    val density = LocalDensity.current
    val containerHeightDp = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
    val statusTopDp = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val imeBottomDp = with(density) { WindowInsets.ime.getBottom(density).toDp() }
    val navBottomDp = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val available = (containerHeightDp - statusTopDp - maxOf(imeBottomDp, navBottomDp)).coerceAtLeast(minHeight)
    val maxCap = (available * fraction).coerceAtLeast(minHeight)
    return this.heightIn(max = maxCap)
}

/**
 * When true (inside non-fullscreen system overlay dialogs), [AppBottomSheet] renders
 * [OverlayBottomSheet] with `dimColor = Color.Transparent` so no cropped dark scrim strip
 * appears above the sheet.
 */
internal val LocalOverlaySheetNoDim = staticCompositionLocalOf { false }

/**
 * Always kept composed in the tree (controlled via [show]). Routes to [GlassBottomSheet] with
 * progressive blur when blur is active and falls back cleanly to [OverlayBottomSheet].
 *
 * Also provides [LocalSheetGlass] so sheet content can use [SheetCard] / [SheetTextField] and
 * automatically fall back to plain [top.yukonga.miuix.kmp.basic.Card] / [TextField].
 */
@Composable
internal fun AppBottomSheet(
    show: Boolean,
    title: String,
    onDismissRequest: () -> Unit,
    onDismissFinished: () -> Unit = {},
    startAction: (@Composable () -> Unit)? = null,
    endAction: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val blurActive = LocalBlurActive.current
    val modalBackdrop = LocalModalBackdrop.current
    val desiredGlass = blurActive && modalBackdrop != null
    var sessionGlass by remember { mutableStateOf(desiredGlass) }
    var sessionActive by remember { mutableStateOf(false) }
    if (!sessionActive) {
        if (show) {
            sessionActive = true
            sessionGlass = desiredGlass
        } else if (sessionGlass != desiredGlass) {
            sessionGlass = desiredGlass
        }
    }
    val useGlass = sessionGlass && modalBackdrop != null
    val handleDismissFinished = {
        sessionActive = false
        onDismissFinished()
    }
    val sheetAnimModifier = Modifier
        .fillMaxWidth()
        .imePadding()
        .animateContentSize(
            animationSpec = spring(
                dampingRatio = 0.88f,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    if (useGlass) {
        CompositionLocalProvider(LocalSheetGlass provides true) {
            GlassBottomSheet(
                show = show,
                backdrop = modalBackdrop,
                title = title,
                progressiveBlur = true,
                onDismissRequest = onDismissRequest,
                onDismissFinished = handleDismissFinished,
                startAction = startAction,
                endAction = endAction,
                content = { inner ->
                    Box(sheetAnimModifier) {
                        content(inner)
                    }
                },
            )
        }
    } else {
        val noDim = LocalOverlaySheetNoDim.current
        CompositionLocalProvider(LocalSheetGlass provides false) {
            if (noDim) {
                OverlayBottomSheet(
                    show = show,
                    title = title,
                    dimColor = Color.Transparent,
                    onDismissRequest = onDismissRequest,
                    onDismissFinished = handleDismissFinished,
                    startAction = startAction,
                    endAction = endAction,
                ) {
                    Box(sheetAnimModifier) {
                        content(PaddingValues(0.dp))
                    }
                }
            } else {
                OverlayBottomSheet(
                    show = show,
                    title = title,
                    onDismissRequest = onDismissRequest,
                    onDismissFinished = handleDismissFinished,
                    startAction = startAction,
                    endAction = endAction,
                ) {
                    Box(sheetAnimModifier) {
                        content(PaddingValues(0.dp))
                    }
                }
            }
        }
    }
}

/** Sheet header action: [GlassIconButton] inside a glass sheet, standard [TextButton] otherwise. */
@Composable
internal fun SheetTextAction(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    if (LocalSheetGlass.current) {
        GlassIconButton(onClick = onClick) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                modifier = Modifier.size(28.dp),
                tint = MiuixTheme.colorScheme.onSurface,
            )
        }
    } else {
        TextButton(text = text, onClick = onClick)
    }
}

/** Icon-only sheet header action matching [TopBarIconButton]'s glass/fallback split. */
@Composable
internal fun SheetIconAction(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MiuixTheme.colorScheme.onSurface,
) {
    if (LocalSheetGlass.current) {
        GlassIconButton(onClick = onClick, modifier = modifier) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(28.dp),
                tint = tint,
            )
        }
    } else {
        IconButton(onClick = onClick, modifier = modifier) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
            )
        }
    }
}

/**
 * Miuix-style option button (replaces the former COUI-like capsule chip).
 * Uses Miuix's [Button] shape/colors/press feedback: 16.dp squircle radius, secondary or primary
 * role depending on [selected].
 */
@Composable
internal fun ActionCapsule(
    label: String,
    selected: Boolean = false,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        cornerRadius = 16.dp,
        minWidth = 0.dp,
        minHeight = 36.dp,
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        colors = if (selected) ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors(),
    ) {
        val fg = LocalContentColor.current
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = fg,
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = fg,
            maxLines = 1,
        )
        if (trailingIcon != null) {
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = fg,
            )
        }
    }
}

/** Miuix chevron used by expandable cards, rotating 90 degrees when expanded. */
@Composable
internal fun MiuixExpandArrow(
    expanded: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        label = "miuixExpandArrow",
    )
    Icon(
        imageVector = iconChevronForward,
        contentDescription = null,
        modifier = modifier
            .size(18.dp)
            .graphicsLayer { rotationZ = rotation },
        tint = color,
    )
}

/** Collapsible content for Miuix [top.yukonga.miuix.kmp.basic.Card] groups. */
@Composable
internal fun MiuixExpandableContent(
    expanded: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = expanded,
        enter = expandVertically(),
        exit = shrinkVertically(),
    ) {
        Column(content = content)
    }
}
