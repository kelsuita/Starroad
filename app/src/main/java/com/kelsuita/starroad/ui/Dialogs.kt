package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.tr
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** [GlassDialog] wrapper that also marks its content as a glass surface for [SheetCard]/[SheetTextField]. */
@Composable
internal fun AppGlassDialog(
    show: Boolean,
    title: String,
    backdrop: Backdrop,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    onDismissFinished: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    GlassDialog(
        show = show,
        title = title,
        summary = summary,
        backdrop = backdrop,
        modifier = modifier,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
    ) {
        CompositionLocalProvider(LocalSheetGlass provides true) {
            content()
        }
    }
}

/** Blur-aware dialog action: [GlassDialogButton] in glass dialogs, [TextButton] in overlay dialogs. */
@Composable
internal fun DialogTextButton(
    text: String,
    onClick: () -> Unit,
    glass: Boolean,
    modifier: Modifier = Modifier,
    role: GlassDialogButtonRole = GlassDialogButtonRole.Normal,
    destructive: Boolean = false,
) {
    if (glass) {
        GlassDialogButton(
            onClick = onClick,
            modifier = modifier,
            role = if (destructive) GlassDialogButtonRole.Destructive else role,
        ) {
            Text(text, style = MiuixTheme.textStyles.button)
        }
    } else {
        TextButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            colors = when {
                destructive -> ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error)
                role == GlassDialogButtonRole.Primary -> ButtonDefaults.textButtonColorsPrimary()
                else -> ButtonDefaults.textButtonColors()
            },
        )
    }
}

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
    val blurActive = LocalBlurActive.current
    val modalBackdrop = LocalModalBackdrop.current
    if (blurActive && modalBackdrop != null) {
        GlassDialog(
            show = show,
            title = title,
            summary = summary,
            backdrop = modalBackdrop,
            onDismissRequest = onDismissRequest,
            onDismissFinished = onDismissFinished,
        ) {
            CompositionLocalProvider(LocalSheetGlass provides true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassDialogButton(
                    onClick = onDismissRequest,
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Normal,
                ) {
                    Text(dismissText, style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    role = if (destructive) GlassDialogButtonRole.Destructive else GlassDialogButtonRole.Primary,
                ) {
                    Text(confirmText, style = MiuixTheme.textStyles.button)
                }
            }
            }
        }
    } else {
        OverlayDialog(
            show = show,
            title = title,
            summary = summary,
            onDismissRequest = onDismissRequest,
            onDismissFinished = onDismissFinished,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                TextButton(
                    text = dismissText,
                    onClick = onDismissRequest,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColors(),
                )
                TextButton(
                    text = confirmText,
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                    colors = if (destructive) {
                        ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error)
                    } else {
                        ButtonDefaults.textButtonColorsPrimary()
                    },
                )
            }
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
    val blurActive = LocalBlurActive.current
    val modalBackdrop = LocalModalBackdrop.current
    if (blurActive && modalBackdrop != null) {
        GlassDialog(
            show = show,
            title = title,
            summary = summary,
            backdrop = modalBackdrop,
            onDismissRequest = onDismiss,
            onDismissFinished = onDismissFinished,
        ) {
            CompositionLocalProvider(LocalSheetGlass provides true) {
            Row(modifier = Modifier.fillMaxWidth()) {
                GlassDialogButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text(buttonText, style = MiuixTheme.textStyles.button)
                }
            }
            }
        }
    } else {
        OverlayDialog(
            show = show,
            title = title,
            summary = summary,
            onDismissRequest = onDismiss,
            onDismissFinished = onDismissFinished,
        ) {
            TextButton(
                text = buttonText,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }
}

@Composable
internal fun AppLoadingDialog(
    show: Boolean,
    title: String,
    message: String,
) {
    val blurActive = LocalBlurActive.current
    val modalBackdrop = LocalModalBackdrop.current
    if (blurActive && modalBackdrop != null) {
        GlassDialog(
            show = show,
            title = title,
            backdrop = modalBackdrop,
            onDismissRequest = {},
        ) {
            CompositionLocalProvider(LocalSheetGlass provides true) {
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
    } else {
        OverlayDialog(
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
}
