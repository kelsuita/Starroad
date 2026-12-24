package com.kelsuita.starroad.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelsuita.starroad.data.tr
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Custom Compose numeric keypad for Detail Create/Edit.
 * - Left 3 columns: digits 1..9, `.`, `0`, calculator toggle (or operators when expanded).
 * - Right column: Backspace (long-press clears), Save & Again, Save (or `=` while expression pending).
 * - Handles `navigationBarsPadding()` and caps width at 720dp on wide screens per §4.4.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NumericKeypad(
    showOperators: Boolean,
    hasPendingOperator: Boolean,
    hapticEnabled: Boolean = true,
    reverseDigits: Boolean = false,
    largeSize: Boolean = false,
    onToggleOperators: () -> Unit,
    onDigit: (Char) -> Unit,
    onDecimal: () -> Unit,
    onOperator: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onSaveAgain: () -> Unit,
    onPrimaryAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val winHeightDp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val compactHeight = winHeightDp < 520.dp
    val keyBg = MiuixTheme.colorScheme.surfaceContainerHigh
    val opBg = MiuixTheme.colorScheme.secondaryContainer
    val primaryBg = MiuixTheme.colorScheme.primary
    val onPrimary = MiuixTheme.colorScheme.onPrimary
    val onSurface = MiuixTheme.colorScheme.onSurface
    val btnHeight = when {
        compactHeight -> if (showOperators) 38 else 42
        largeSize -> 58
        else -> 50
    }
    val opHeight = if (compactHeight) 34 else 42
    val rowGap = if (compactHeight) 6.dp else 8.dp
    val btnFont = when {
        compactHeight -> 18
        largeSize -> 22
        else -> 20
    }
    val digitRows = if (reverseDigits) {
        listOf(
            listOf('7', '8', '9'),
            listOf('4', '5', '6'),
            listOf('1', '2', '3'),
        )
    } else {
        listOf(
            listOf('1', '2', '3'),
            listOf('4', '5', '6'),
            listOf('7', '8', '9'),
        )
    }

    fun buzz() {
        if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .padding(horizontal = 10.dp, vertical = if (compactHeight) 6.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(rowGap),
        ) {
            if (showOperators) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(rowGap),
                ) {
                    listOf('+', '-', '×', '÷').forEach { op ->
                        KeypadButton(
                            label = op.toString(),
                            background = opBg,
                            contentColor = onSurface,
                            heightDp = opHeight,
                            modifier = Modifier.weight(1f),
                            onClick = { buzz(); onOperator(op) },
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(3f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    digitRows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            row.forEach { d ->
                                KeypadButton(
                                    label = d.toString(),
                                    background = keyBg,
                                    contentColor = onSurface,
                                                                        heightDp = btnHeight,
                                    fontSizeSp = btnFont,
                                    modifier = Modifier.weight(1f),
                                    onClick = { buzz(); onDigit(d) },
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        KeypadButton(
                            label = if (showOperators) "÷×" else tr("detail.create.keypad_calc"),
                            background = if (showOperators) MiuixTheme.colorScheme.tertiaryContainer else opBg,
                            contentColor = if (showOperators) MiuixTheme.colorScheme.onTertiaryContainer else onSurface,
                                                        heightDp = btnHeight,
                            fontSizeSp = 15,
                            modifier = Modifier.weight(1f),
                            onClick = { buzz(); onToggleOperators() },
                        )
                        KeypadButton(
                            label = "0",
                            background = keyBg,
                            contentColor = onSurface,
                                                        heightDp = btnHeight,
                            fontSizeSp = btnFont,
                            modifier = Modifier.weight(1f),
                            onClick = { buzz(); onDigit('0') },
                        )
                        KeypadButton(
                            label = ".",
                            background = keyBg,
                            contentColor = onSurface,
                                                        heightDp = btnHeight,
                            fontSizeSp = btnFont,
                            modifier = Modifier.weight(1f),
                            onClick = { buzz(); onDecimal() },
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Backspace (long-press clears)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(btnHeight.dp)
                            .squircleSurface(color = opBg, cornerRadius = 14.dp)
                            .combinedClickable(
                                onClick = { buzz(); onBackspace() },
                                onLongClick = {
                                    if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onClear()
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = iconDelete,
                            contentDescription = tr("common.clear"),
                            modifier = Modifier.size(20.dp),
                            tint = onSurface,
                        )
                    }
                    KeypadButton(
                        label = tr("detail.create.keypad_again"),
                        background = MiuixTheme.colorScheme.tertiaryContainer,
                        contentColor = MiuixTheme.colorScheme.onTertiaryContainer,
                                                fontSizeSp = 15,
                        heightDp = btnHeight,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { buzz(); onSaveAgain() },
                    )
                    // Double-height Save / Equals button
                    KeypadButton(
                        label = if (hasPendingOperator) tr("detail.create.keypad_equals") else tr("detail.create.keypad_save"),
                        background = primaryBg,
                        contentColor = onPrimary,
                                                fontSizeSp = if (hasPendingOperator) 24 else 16,
                        heightDp = btnHeight * 2 + 8,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { buzz(); onPrimaryAction() },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeypadButton(
    label: String,
    background: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    heightDp: Int = 50,
    fontSizeSp: Int = 20,
) {
    Box(
        modifier = modifier
            .height(heightDp.dp)
            .squircleSurface(color = background, cornerRadius = 14.dp)
            .combinedClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
        )
    }
}
