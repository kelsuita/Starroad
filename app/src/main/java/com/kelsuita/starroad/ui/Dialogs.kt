package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.kelsuita.starroad.InterceptBack
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.tr
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Whether the enclosing [AppDialog] is currently open (`show == true`), used to ignore taps during exit animation. */
internal val LocalDialogShowing = compositionLocalOf { true }

/**
 * Always kept composed in the tree (controlled via [show]), routing to [GlassDialog] when blur
 * is active with a non-null backdrop and falling back cleanly to [OverlayDialog] otherwise.
 *
 * Also provides [LocalSheetGlass] so dialog content can use [SheetCard], [SheetTextField],
 * [DialogTextButton], and [DialogActionRow] without duplicating blur / non-blur branches.
 */
@Composable
internal fun AppDialog(
    show: Boolean,
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    onDismissFinished: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val blurActive = LocalBlurActive.current
    val modalBackdrop = LocalModalBackdrop.current
    val desiredGlass = blurActive && modalBackdrop != null
    var dismissing by remember { mutableStateOf(false) }
    val sessionHolder = remember { object { var lockedGlass: Boolean? = null } }
    if (!show && !dismissing) {
        sessionHolder.lockedGlass = null
    }
    val useGlass = (sessionHolder.lockedGlass ?: desiredGlass) && modalBackdrop != null
    if (show && sessionHolder.lockedGlass == null) {
        sessionHolder.lockedGlass = useGlass
    }
    LaunchedEffect(show) {
        if (show) dismissing = true
    }
    LaunchedEffect(useGlass) {
        if (!show) {
            dismissing = false
            sessionHolder.lockedGlass = null
        }
    }
    val handleDismissFinished = {
        dismissing = false
        sessionHolder.lockedGlass = null
        onDismissFinished()
    }
    if (useGlass) {
        GlassDialog(
            show = show,
            title = title,
            summary = summary,
            backdrop = modalBackdrop,
            modifier = modifier,
            onDismissRequest = onDismissRequest,
            onDismissFinished = handleDismissFinished,
        ) {
            CompositionLocalProvider(
                LocalSheetGlass provides true,
                LocalDialogShowing provides show,
            ) {
                content()
            }
        }
    } else {
        OverlayDialog(
            show = show,
            title = title,
            summary = summary,
            modifier = modifier,
            onDismissRequest = onDismissRequest,
            onDismissFinished = handleDismissFinished,
        ) {
            CompositionLocalProvider(
                LocalSheetGlass provides false,
                LocalDialogShowing provides show,
            ) {
                content()
            }
        }
    }
}

/** Blur-aware dialog action: [GlassDialogButton] in glass dialogs, [TextButton] in overlay dialogs. */
@Composable
internal fun DialogTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glass: Boolean = LocalSheetGlass.current,
    enabled: Boolean = true,
    role: GlassDialogButtonRole = GlassDialogButtonRole.Normal,
    destructive: Boolean = false,
) {
    val dialogShowing = LocalDialogShowing.current
    val guardedClick: () -> Unit = { if (dialogShowing) onClick() }
    if (glass) {
        GlassDialogButton(
            onClick = guardedClick,
            modifier = modifier,
            enabled = enabled,
            role = if (destructive) GlassDialogButtonRole.Destructive else role,
        ) {
            Text(text, style = MiuixTheme.textStyles.button)
        }
    } else {
        TextButton(
            text = text,
            onClick = guardedClick,
            modifier = modifier,
            enabled = enabled,
            colors = when {
                destructive -> ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error)
                role == GlassDialogButtonRole.Primary -> ButtonDefaults.textButtonColorsPrimary()
                else -> ButtonDefaults.textButtonColors()
            },
        )
    }
}

/** Standard cancel/confirm action row inside [AppDialog] (12dp spacing in glass, 20dp in overlay). */
@Composable
internal fun DialogActionRow(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    dismissText: String = tr("common.cancel"),
    confirmText: String = tr("common.confirm"),
    confirmEnabled: Boolean = true,
    destructive: Boolean = false,
) {
    val glass = LocalSheetGlass.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (glass) 12.dp else 20.dp),
    ) {
        DialogTextButton(
            text = dismissText,
            onClick = onDismiss,
            modifier = Modifier.weight(1f),
            glass = glass,
            role = GlassDialogButtonRole.Normal,
        )
        DialogTextButton(
            text = confirmText,
            onClick = onConfirm,
            modifier = Modifier.weight(1f),
            glass = glass,
            enabled = confirmEnabled,
            role = GlassDialogButtonRole.Primary,
            destructive = destructive,
        )
    }
}

/** Whether the enclosing [AppDialog] is currently open (`show == true`), used to ignore taps during exit animation. */
internal val LocalDialogShowing = compositionLocalOf { true }

/**
 * Always kept composed in the tree (controlled via [show]), routing to [GlassDialog] when blur
 * is active with a non-null backdrop and falling back cleanly to [OverlayDialog] otherwise.
 *
 * Miuix's dialog layout already inserts spacing below the title/summary, so actions follow the
 * content directly. Overlay actions use [TextButton] with 20dp spacing per Miuix dialog demos.
 */
@Composable
internal fun AppConfirmDialog(
    show: Boolean,
    title: String,
    summary: String,
    confirmText: String = tr("common.confirm"),
    dismissText: String = tr("common.cancel"),
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    onDismissFinished: () -> Unit = {},
) {
    AppDialog(
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
    ) {
        DialogActionRow(
            onDismiss = onDismissRequest,
            onConfirm = onConfirm,
            dismissText = dismissText,
            confirmText = confirmText,
            destructive = destructive,
        )
    }
}

/**
 * Shared guard for form pages with unsaved edits. Intercepts system back and disables in-app
 * swipe-dismiss (via [InterceptBack]) while [hasUnsavedChanges] is true, returning a `requestExit`
 * callback for top-bar back buttons that shows the same confirmation dialog.
 */
@Composable
internal fun rememberUnsavedChangesExitGuard(
    hasUnsavedChanges: Boolean,
    onExit: () -> Unit,
): () -> Unit {
    var showConfirm by remember { mutableStateOf(false) }
    val latestHasChanges by rememberUpdatedState(hasUnsavedChanges)
    val latestOnExit by rememberUpdatedState(onExit)
    InterceptBack(enabled = hasUnsavedChanges) { showConfirm = true }
    AppBackHandler(enabled = hasUnsavedChanges) { showConfirm = true }
    AppConfirmDialog(
        show = showConfirm,
        title = tr("common.unsaved_exit_title"),
        summary = tr("common.unsaved_exit_message"),
        confirmText = tr("common.unsaved_exit_confirm"),
        dismissText = tr("common.cancel"),
        destructive = true,
        onConfirm = {
            showConfirm = false
            latestOnExit()
        },
        onDismissRequest = { showConfirm = false },
    )
    return remember {
        {
            if (latestHasChanges) showConfirm = true else latestOnExit()
        }
    }
}

@Composable
internal fun AppMessageDialog(
    show: Boolean,
    title: String,
    summary: String,
    buttonText: String = tr("common.ok"),
    onDismiss: () -> Unit,
    onDismissFinished: () -> Unit = {},
) {
    AppDialog(
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
    ) {
        DialogTextButton(
            text = buttonText,
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            role = GlassDialogButtonRole.Primary,
        )
    }
}

@Composable
internal fun AppLoadingDialog(
    show: Boolean,
    title: String,
    message: String,
) {
    AppDialog(
        show = show,
        title = title,
        onDismissRequest = {},
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfiniteProgressIndicator()
            Spacer(Modifier.width(16.dp))
            Text(
                text = message,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
