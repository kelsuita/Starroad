package com.kelsuita.starroad.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.InterceptBack
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

/**
 * Shared shell for Miuix 0.9.5 glass dropdown rows with custom popup content (e.g. grouped or
 * multi-choice menus). Follows the official `GlassDropdownPreference` scene: a [BasicComponent]
 * row whose end actions report the value bounds, a [GlassDropdownPopup] hosted through
 * [PopupLayout], and `onDismissFinished` to keep the host composed until the exit animation ends.
 */
@Composable
internal fun GlassMenuPreference(
    title: String,
    valueText: String?,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    content: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val blurActive = LocalBlurActive.current
    var expanded by remember { mutableStateOf(false) }
    val mounted = remember { mutableStateOf(false) }
    val anchor = rememberGlassPopupAnchor()
    val rowBoundsHolder = remember { object { var rect = Rect.Zero } }
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }

    LaunchedEffect(enabled) {
        if (!enabled) expanded = false
    }
    LaunchedEffect(expanded, mounted.value) {
        if (mounted.value && !expanded) {
            delay(500)
            if (!expanded) mounted.value = false
        }
    }
    LaunchedEffect(mounted.value) {
        if (!mounted.value) expanded = false
    }
    InterceptBack(enabled = expanded) { expanded = false }

    val actionColor = if (enabled) {
        MiuixTheme.colorScheme.onSurfaceVariantActions
    } else {
        MiuixTheme.colorScheme.disabledOnSecondaryVariant
    }
    BasicComponent(
        title = title,
        summary = summary,
        modifier = modifier.fillMaxWidth(),
        holdDownState = mounted.value,
        enabled = enabled,
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
            if (expanded) {
                expanded = false
            } else {
                anchorBounds = rowBoundsHolder.rect
                expanded = true
                mounted.value = true
            }
        },
        role = Role.DropdownList,
        endActions = {
            Row(
                modifier = Modifier
                    .glassPopupAnchorValue(anchor)
                    .onGloballyPositioned { rowBoundsHolder.rect = it.boundsInWindow() }
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!valueText.isNullOrEmpty()) {
                    Text(
                        text = valueText,
                        modifier = Modifier.weight(1f, fill = false),
                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                        color = actionColor,
                        textAlign = TextAlign.End,
                    )
                }
                DropdownArrowEndAction(actionColor = actionColor)
            }
        },
    )

    if (mounted.value && anchorBounds != Rect.Zero) {
        PopupLayout(
            visible = mounted,
            enableWindowDim = false,
            enableBackHandler = false,
            enterTransition = EnterTransition.None,
            exitTransition = ExitTransition.None,
        ) {
            Box(Modifier.fillMaxSize()) {
                GlassDropdownPopup(
                    show = expanded,
                    onDismissRequest = { expanded = false },
                    anchorBounds = anchorBounds,
                    backdrop = if (blurActive) backdrop else null,
                    anchor = anchor,
                ) {
                    content { expanded = false }
                }
            }
        }
    }
}

/**
 * Blur-aware dropdown row: uses the official [GlassDropdownPreference] when blur is active with a
 * non-null backdrop, and falls back to [OverlayDropdownPreference] otherwise.
 */
@Composable
internal fun AppDropdownPreference(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
) {
    val blurActive = LocalBlurActive.current
    val modalBackdrop = LocalModalBackdrop.current
    if (blurActive && modalBackdrop != null) {
        GlassDropdownPreference(
            onSelectedIndexChange = onSelectedIndexChange,
            items = items,
            selectedIndex = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)),
            title = title,
            backdrop = modalBackdrop,
            modifier = modifier,
            enabled = enabled,
            summary = summary,
        )
    } else {
        OverlayDropdownPreference(
            title = title,
            items = items,
            selectedIndex = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)),
            onSelectedIndexChange = onSelectedIndexChange,
            modifier = modifier,
            summary = summary,
            enabled = enabled,
        )
    }
}
