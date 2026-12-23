package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.BackupOptions
import com.kelsuita.starroad.data.tr
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun BackupOptionsSheet(
    show: Boolean,
    initial: BackupOptions = BackupOptions(),
    onConfirm: (BackupOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    var images by remember { mutableStateOf(initial.images) }
    var webDavConfig by remember { mutableStateOf(initial.webDavConfig) }

    LaunchedEffect(show) {
        if (show) {
            images = initial.images
            webDavConfig = initial.webDavConfig
        }
    }

    AppBottomSheet(
        show = show,
        title = tr("backup.options_title"),
        onDismissRequest = onDismiss,
        startAction = { SheetTextAction(text = tr("common.cancel"), icon = iconClose, onClick = onDismiss) },
    ) { insets ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = insets.calculateTopPadding() + 8.dp, bottom = insets.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val blurActive = LocalBlurActive.current
            if (blurActive) {
                SheetCard(insideMargin = PaddingValues(0.dp)) {
                    SwitchPreference(
                        title = tr("backup.opt_images"),
                        summary = tr("backup.opt_images_summary"),
                        checked = images,
                        onCheckedChange = { images = it },
                    )
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    SwitchPreference(
                        title = tr("backup.opt_webdav"),
                        summary = tr("backup.opt_webdav_summary"),
                        checked = webDavConfig,
                        onCheckedChange = { webDavConfig = it },
                    )
                }
            } else {
                top.yukonga.miuix.kmp.basic.Card(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = AppCardRadius,
                    insideMargin = PaddingValues(0.dp),
                ) {
                    SwitchPreference(
                        title = tr("backup.opt_images"),
                        summary = tr("backup.opt_images_summary"),
                        checked = images,
                        onCheckedChange = { images = it },
                    )
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    SwitchPreference(
                        title = tr("backup.opt_webdav"),
                        summary = tr("backup.opt_webdav_summary"),
                        checked = webDavConfig,
                        onCheckedChange = { webDavConfig = it },
                    )
                }
            }
            Text(
                text = tr("backup.opt_applock_excluded"),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Button(
                onClick = {
                    onDismiss()
                    onConfirm(BackupOptions(images = images, webDavConfig = webDavConfig))
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(tr("backup.options_continue"), color = MiuixTheme.colorScheme.onPrimary)
            }
        }
    }
}

@Composable
internal fun BackupPasswordDialog(
    show: Boolean,
    title: String,
    summary: String,
    allowEmpty: Boolean,
    errorText: String = "",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val blurActive = LocalBlurActive.current
    val modalBackdrop = LocalModalBackdrop.current
    val input = rememberTextFieldState()
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(show) {
        if (show) {
            input.setTextAndPlaceCursorAtEnd("")
            visible = false
        }
    }

    val canSubmit = allowEmpty || input.text.isNotEmpty()
    val eyeButton: @Composable () -> Unit = {
        IconButton(onClick = { visible = !visible }, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = if (visible) iconHide else iconShow,
                contentDescription = tr(if (visible) "common.hide_amount" else "common.show_amount"),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(18.dp),
            )
        }
    }

    if (blurActive && modalBackdrop != null) {
        AppGlassDialog(
            show = show,
            backdrop = modalBackdrop,
            title = title,
            summary = summary,
            onDismissRequest = onDismiss,
        ) {
            SheetTextField(
                state = input,
                label = tr("backup.password_label"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                outputTransformation = if (visible) null else StarroadPasswordMask,
                trailingIcon = eyeButton,
                modifier = Modifier.fillMaxWidth(),
            )
            if (errorText.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(errorText, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.error)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassDialogButton(onDismiss, Modifier.weight(1f), role = GlassDialogButtonRole.Normal) {
                    Text(tr("common.cancel"), style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    { if (canSubmit) onConfirm(input.text.toString()) },
                    Modifier.weight(1f),
                    enabled = canSubmit,
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text(tr("common.confirm"), style = MiuixTheme.textStyles.button)
                }
            }
        }
    } else {
        OverlayDialog(
            show = show,
            title = title,
            summary = summary,
            onDismissRequest = onDismiss,
        ) {
            TextField(
                state = input,
                label = tr("backup.password_label"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                outputTransformation = if (visible) null else StarroadPasswordMask,
                trailingIcon = eyeButton,
                modifier = Modifier.fillMaxWidth(),
            )
            if (errorText.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(errorText, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.error)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(text = tr("common.cancel"), onClick = onDismiss, modifier = Modifier.weight(1f))
                TextButton(
                    text = tr("common.confirm"),
                    onClick = { if (canSubmit) onConfirm(input.text.toString()) },
                    enabled = canSubmit,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

@Composable
internal fun QuickSyncConflictDialog(
    show: Boolean,
    remoteName: String,
    onUseCloud: () -> Unit,
    onOverwriteCloud: () -> Unit,
    onDefer: () -> Unit,
) {
    val blurActive = LocalBlurActive.current
    val modalBackdrop = LocalModalBackdrop.current
    val title = tr("quicksync.conflict_title")
    val summary = tr("quicksync.conflict_summary", remoteName)

    val buttons: @Composable (Boolean) -> Unit = { glass ->
        Column(verticalArrangement = Arrangement.spacedBy(if (glass) 12.dp else 8.dp)) {
            DialogTextButton(
                text = tr("quicksync.use_cloud"),
                onClick = onUseCloud,
                glass = glass,
                modifier = Modifier.fillMaxWidth(),
                role = GlassDialogButtonRole.Primary,
            )
            DialogTextButton(
                text = tr("quicksync.overwrite_cloud"),
                onClick = onOverwriteCloud,
                glass = glass,
                modifier = Modifier.fillMaxWidth(),
                destructive = true,
            )
            DialogTextButton(
                text = tr("quicksync.defer"),
                onClick = onDefer,
                glass = glass,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (blurActive && modalBackdrop != null) {
        AppGlassDialog(show = show, backdrop = modalBackdrop, title = title, summary = summary, onDismissRequest = onDefer) {
            buttons(true)
        }
    } else {
        OverlayDialog(show = show, title = title, summary = summary, onDismissRequest = onDefer) {
            buttons(false)
        }
    }
}
