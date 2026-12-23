package com.kelsuita.starroad.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Page-level segmented switcher: uses [GlassSegmentedTabRow] sampling a sibling backdrop when
 * blur is active (never the outer modalBackdrop, avoiding RenderNode cycles), and falls back to
 * [TabRowWithContour] inside cards or when blur is off.
 */
@Composable
internal fun SegmentedTypeRow(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    insideCard: Boolean = false,
) {
    val blurActive = LocalBlurActive.current
    if (!insideCard && blurActive) {
        Box(modifier.fillMaxWidth()) {
            val rowBackdrop = rememberLayerBackdrop(backgroundColor = pageSurfaceColor())
            Box(Modifier.matchParentSize().layerBackdrop(rowBackdrop))
            GlassSegmentedTabRow(
                tabs = tabs,
                selectedIndex = selectedIndex,
                onSelect = onSelect,
                backdrop = rowBackdrop,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    } else {
        TabRowWithContour(
            tabs = tabs,
            selectedTabIndex = selectedIndex,
            onTabSelected = onSelect,
            modifier = modifier.fillMaxWidth(),
            colors = TabRowDefaults.tabRowColors(
                backgroundColor = MiuixTheme.colorScheme.surfaceContainerHigh,
                selectedBackgroundColor = MiuixTheme.colorScheme.surfaceContainer,
                selectedContentColor = MiuixTheme.colorScheme.onSurface,
            ),
            maxWidth = Dp.Infinity,
        )
    }
}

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
    if (blurActive && modalBackdrop != null) {
        CompositionLocalProvider(LocalSheetGlass provides true) {
            GlassBottomSheet(
                show = show,
                backdrop = modalBackdrop,
                title = title,
                progressiveBlur = true,
                onDismissRequest = onDismissRequest,
                onDismissFinished = onDismissFinished,
                startAction = startAction,
                endAction = endAction,
                content = content,
            )
        }
    } else {
        CompositionLocalProvider(LocalSheetGlass provides false) {
            OverlayBottomSheet(
                show = show,
                title = title,
                onDismissRequest = onDismissRequest,
                onDismissFinished = onDismissFinished,
                startAction = startAction,
                endAction = endAction,
            ) {
                content(PaddingValues(0.dp))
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

/** Custom rounded capsule chip (Miuix has no Chip component). */
@Composable
internal fun ActionCapsule(
    label: String,
    selected: Boolean = false,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(999.dp)
    val bg = if (selected) selectedContainerColor() else MiuixTheme.colorScheme.surfaceContainerHigh
    val fg = if (selected) selectedContentColor() else MiuixTheme.colorScheme.onSurface
    val border = if (selected) BorderStroke(1.dp, selectedContentColor().copy(alpha = 0.35f)) else null
    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = bg,
        border = border,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = fg,
                )
            }
            Text(
                text = label,
                style = MiuixTheme.textStyles.body2.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = fg,
                maxLines = 1,
            )
            if (trailingIcon != null) {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = fg,
                )
            }
        }
    }
}
