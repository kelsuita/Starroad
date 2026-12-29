package com.kelsuita.starroad.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelsuita.starroad.data.tr
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val keypadEasing = CubicBezierEasing(0.455f, 0.03f, 0.515f, 0.955f)

private val iconKeypadCalculator: ImageVector by lazy {
    ImageVector.Builder(
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(
            "M19,3H5C3.9,3 3,3.9 3,5v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3zM19,19H5V5h14V19z" +
                "M6.25,7.72h5v1.5h-5z" +
                "M13,15.75h5v1.5h-5z" +
                "M13,13.25h5v1.5h-5z" +
                "M8,18l1.5,0l0,-2l2,0l0,-1.5l-2,0l0,-2l-1.5,0l0,2l-2,0l0,1.5l2,0z" +
                "M14.09,10.95l1.41,-1.41l1.41,1.41l1.06,-1.06l-1.41,-1.42l1.41,-1.41l-1.06,-1.06l-1.41,1.41l-1.41,-1.41l-1.06,1.06l1.41,1.41l-1.41,1.42z",
        ),
        fill = SolidColor(Color.Black),
    ).build()
}

private val iconKeypadEquals: ImageVector by lazy {
    ImageVector.Builder(
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes("M19,10H5V8H19V10M19,16H5V14H19V16Z"),
        fill = SolidColor(Color.Black),
    ).build()
}

private val iconKeypadBackspace: ImageVector by lazy {
    ImageVector.Builder(
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(
            "M22,3L7,3c-0.69,0 -1.23,0.35 -1.59,0.88L0,12l5.41,8.11c0.36,0.53 0.9,0.89 1.59,0.89h15c1.1,0 2,-0.9 2,-2L24,5c0,-1.1 -0.9,-2 -2,-2z" +
                "M22,19L7.07,19L2.4,12l4.66,-7L22,5v14z" +
                "M10.41,17L14,13.41 17.59,17 19,15.59 15.41,12 19,8.41 17.59,7 14,10.59 10.41,7 9,8.41 12.59,12 9,15.59z",
        ),
        fill = SolidColor(Color.Black),
    ).build()
}

/**
 * Custom Compose numeric keypad for Detail Create/Edit, structured to match Xiaoxing's
 * `widget_keyboard.xml` / `KeyboardWidget`:
 * - Optional top 44dp right-aligned scrollable expression bar in calculator mode.
 * - Left 3×4 digit grid with calculator toggle icon in the bottom-left cell.
 * - Middle vertical operator column (`+`, `-`, `×`, `÷`, 48dp / 56dp large) animated open in
 *   calculator/operator mode.
 * - Right fixed 68dp action column (1:1:2 weights): Backspace (long-press clears), `再记` / `=`,
 *   and double-height `保存` / `✓`.
 * - Handles `navigationBarsPadding()` and caps width at 720dp on wide screens.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NumericKeypad(
    showOperators: Boolean,
    calcMode: Boolean,
    expression: String,
    error: Boolean = false,
    hapticEnabled: Boolean = true,
    reverseDigits: Boolean = false,
    largeSize: Boolean = false,
    onToggleCalculator: () -> Unit,
    onDigit: (Char) -> Unit,
    onDecimal: () -> Unit,
    onOperator: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onSaveAgain: () -> Unit,
    onEquals: () -> Unit,
    onPrimaryAction: () -> Unit,
    showSaveAgain: Boolean = true,
    primaryActionLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val winHeightDp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val compactHeight = winHeightDp < 520.dp
    val keyBg = MiuixTheme.colorScheme.surfaceContainerHigh
    val opBg = MiuixTheme.colorScheme.secondaryContainer
    val onOpBg = MiuixTheme.colorScheme.onSecondaryContainer
    val backspaceBg = MiuixTheme.colorScheme.tertiaryContainer
    val onBackspaceBg = MiuixTheme.colorScheme.onTertiaryContainer
    val primaryBg = MiuixTheme.colorScheme.primary
    val onPrimary = MiuixTheme.colorScheme.onPrimary
    val onSurface = MiuixTheme.colorScheme.onSurface

    val rowGap = if (compactHeight) 6.dp else 8.dp
    val keyboardHeight = when {
        compactHeight -> 170.dp
        largeSize -> 256.dp
        else -> 224.dp
    }
    val opColumnWidth = if (largeSize && !compactHeight) 56.dp else 48.dp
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

    val opProgress by animateFloatAsState(
        targetValue = if (showOperators) 1f else 0f,
        animationSpec = tween(durationMillis = 200, easing = keypadEasing),
        label = "keypadOperators",
    )
    val displayProgress by animateFloatAsState(
        targetValue = if (calcMode) 1f else 0f,
        animationSpec = tween(durationMillis = 200, easing = keypadEasing),
        label = "keypadDisplay",
    )

    fun buzz() {
        if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .horizontalCutoutPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .padding(vertical = 8.dp),
        ) {
            val displayHeightPx = with(LocalDensity.current) { 44.dp.roundToPx() }
            val isEmptyValue = expression.isEmpty() || expression == "0"
            val displayText = if (isEmptyValue) "0.00" else expression
            val textColor = when {
                error -> MiuixTheme.colorScheme.error
                isEmptyValue -> MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.6f)
                else -> onSurface
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .layout { measurable, constraints ->
                        val heightPx = (displayHeightPx * displayProgress.coerceIn(0f, 1f)).toInt()
                        val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = heightPx))
                        layout(placeable.width, heightPx) {
                            placeable.place(0, 0)
                        }
                    }
                    .graphicsLayer { alpha = displayProgress }
                    .clipToBounds(),
                contentAlignment = Alignment.BottomEnd,
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    contentAlignment = Alignment.BottomEnd,
                ) {
                    val viewportWidth = maxWidth
                    val scrollState = rememberScrollState()
                    LaunchedEffect(displayText, scrollState.maxValue) {
                        scrollState.scrollTo(scrollState.maxValue)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .horizontalScroll(scrollState),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(
                            text = displayText,
                            fontSize = 20.sp,
                            color = textColor,
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.End,
                            modifier = Modifier.widthIn(min = viewportWidth),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(keyboardHeight),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(rowGap),
                ) {
                    digitRows.forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            row.forEach { d ->
                                KeypadButton(
                                    label = d.toString(),
                                    background = keyBg,
                                    contentColor = onSurface,
                                    fontSizeSp = btnFont,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    onClick = { buzz(); onDigit(d) },
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        KeypadButton(
                            label = null,
                            icon = iconKeypadCalculator,
                            contentDescription = tr("detail.create.keypad_calc"),
                            background = keyBg,
                            contentColor = onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClick = { buzz(); onToggleCalculator() },
                        )
                        KeypadButton(
                            label = "0",
                            background = keyBg,
                            contentColor = onSurface,
                            fontSizeSp = btnFont,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClick = { buzz(); onDigit('0') },
                        )
                        KeypadButton(
                            label = ".",
                            background = keyBg,
                            contentColor = onSurface,
                            contentDescription = tr("detail.create.keypad_decimal"),
                            fontSizeSp = btnFont,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClick = { buzz(); onDecimal() },
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .layout { measurable, constraints ->
                            val fullWidthPx = (opColumnWidth + 8.dp).roundToPx()
                            val widthPx = (fullWidthPx * opProgress.coerceIn(0f, 1f)).toInt()
                            val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = widthPx))
                            layout(widthPx, placeable.height) {
                                placeable.place(0, 0)
                            }
                        }
                        .fillMaxHeight()
                        .graphicsLayer { alpha = opProgress }
                        .clipToBounds(),
                ) {
                    Column(
                        modifier = Modifier
                            .width(opColumnWidth)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(rowGap),
                    ) {
                        listOf('+', '-', '×', '÷').forEach { op ->
                            KeypadButton(
                                label = op.toString(),
                                background = opBg,
                                contentColor = onOpBg,
                                fontSizeSp = btnFont,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                onClick = { buzz(); onOperator(op) },
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .width(76.dp)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopStart,
                ) {
                    Column(
                        modifier = Modifier
                            .width(68.dp)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(rowGap),
                    ) {
                        KeypadButton(
                            label = null,
                            icon = iconKeypadBackspace,
                            contentDescription = tr("common.delete"),
                            background = backspaceBg,
                            contentColor = onBackspaceBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            onClick = { buzz(); onBackspace() },
                            onLongClick = {
                                if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onClear()
                            },
                        )
                        if (calcMode) {
                            KeypadButton(
                                label = null,
                                icon = iconKeypadEquals,
                                contentDescription = tr("detail.create.keypad_equals_desc"),
                                background = opBg,
                                contentColor = onOpBg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                onClick = { buzz(); onEquals() },
                            )
                        } else if (showSaveAgain) {
                            KeypadButton(
                                label = tr("detail.create.keypad_again"),
                                background = opBg,
                                contentColor = onOpBg,
                                fontSizeSp = 14,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                onClick = { buzz(); onSaveAgain() },
                            )
                        }
                        if (calcMode) {
                            KeypadButton(
                                label = null,
                                icon = iconOk,
                                contentDescription = tr("common.ok"),
                                background = primaryBg,
                                contentColor = onPrimary,
                                cornerRadius = 16.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(2f),
                                onClick = { buzz(); onPrimaryAction() },
                            )
                        } else {
                            KeypadButton(
                                label = primaryActionLabel ?: tr("detail.create.keypad_save"),
                                background = primaryBg,
                                contentColor = onPrimary,
                                fontSizeSp = 16,
                                cornerRadius = 16.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(2f),
                                onClick = { buzz(); onPrimaryAction() },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeypadButton(
    label: String?,
    background: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    contentDescription: String? = null,
    fontSizeSp: Int = 20,
    cornerRadius: Dp = 14.dp,
    onLongClick: (() -> Unit)? = null,
) {
    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics {
            role = Role.Button
            this.contentDescription = contentDescription
        }
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .then(semanticsModifier)
            .squircleSurface(color = background, cornerRadius = cornerRadius)
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(24.dp),
            )
        } else if (label != null) {
            Text(
                text = label,
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}
