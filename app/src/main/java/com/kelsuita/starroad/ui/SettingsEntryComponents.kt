package com.kelsuita.starroad.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal object SettingsAccents {
    val Blue = Color(0xFF2F6BFF)
    val Green = Color(0xFF1DCD3A)
    val Purple = Color(0xFF7767F9)
    val Red = Color(0xFFFA382E)
    val Orange = Color(0xFFFF8A00)
    val Teal = Color(0xFF00A8B5)
    val Gray = Color(0xFF8C9DB0)
}

@Composable
internal fun SettingsEntryRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    endText: String? = null,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    ArrowPreference(
        title = title,
        modifier = modifier,
        summary = summary,
        endActions = {
            if (endText != null) {
                Text(
                    text = endText,
                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                    color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        holdDownState = selected,
        onClick = onClick,
    )
}