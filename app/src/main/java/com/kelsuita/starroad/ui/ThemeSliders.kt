package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.LIQUID_BAR_BLUR_DEFAULT_PX
import com.kelsuita.starroad.data.LIQUID_BAR_BLUR_MAX_PX
import com.kelsuita.starroad.data.UI_SCALE_DEFAULT
import com.kelsuita.starroad.data.UI_SCALE_MAX
import com.kelsuita.starroad.data.UI_SCALE_MIN
import com.kelsuita.starroad.data.normalizeUiScale
import com.kelsuita.starroad.data.tr
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val PageScaleKeyPoints = listOf(80f, 90f, 100f, 110f)

@Composable
internal fun PageScalePreference(
    scale: Float,
    onScaleChange: (Float) -> Unit,
) {
    val blurActive = LocalBlurActive.current
    val modalBackdrop = LocalModalBackdrop.current
    var draft by remember { mutableFloatStateOf((scale * 100f).roundToInt().toFloat()) }
    var showDialog by rememberSaveable { mutableStateOf(false) }
    var holdDown by rememberSaveable { mutableStateOf(false) }
    val input = rememberTextFieldState()

    LaunchedEffect(scale) {
        draft = (scale * 100f).roundToInt().toFloat()
    }

    fun commit(percent: Float) {
        val nextPercent = percent.roundToInt().coerceIn(
            (UI_SCALE_MIN * 100f).roundToInt(),
            (UI_SCALE_MAX * 100f).roundToInt(),
        )
        val nextScale = normalizeUiScale(nextPercent / 100f)
        draft = nextScale * 100f
        onScaleChange(nextScale)
    }

    ArrowPreference(
        title = tr("settings.page_scale"),
        modifier = Modifier.preferenceFlashTarget("settings.page_scale"),
        summary = tr("settings.page_scale_summary"),
        endActions = {
            Text(
                text = "${draft.roundToInt()}%",
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
        bottomAction = {
            Slider(
                value = draft.coerceIn(UI_SCALE_MIN * 100f, UI_SCALE_MAX * 100f),
                onValueChange = { value -> draft = value },
                modifier = Modifier.fillMaxWidth(),
                valueRange = (UI_SCALE_MIN * 100f)..(UI_SCALE_MAX * 100f),
                onValueChangeFinished = { commit(draft) },
                showKeyPoints = true,
                keyPoints = PageScaleKeyPoints,
                magnetThreshold = 0.01f,
                hapticEffect = SliderDefaults.SliderHapticEffect.Step,
            )
        },
        onClick = {
            input.setTextAndPlaceCursorAtEnd(draft.roundToInt().toString())
            holdDown = true
            showDialog = true
        },
        holdDownState = holdDown,
    )

    val dialogSummary = tr(
        "settings.page_scale_range",
        (UI_SCALE_DEFAULT * 100f).roundToInt(),
        (UI_SCALE_MIN * 100f).roundToInt(),
        (UI_SCALE_MAX * 100f).roundToInt(),
    )
    if (blurActive && modalBackdrop != null) {
        AppGlassDialog(
            backdrop = modalBackdrop,
            show = showDialog,
            title = tr("settings.page_scale"),
            summary = dialogSummary,
            onDismissRequest = { showDialog = false },
            onDismissFinished = { holdDown = false },
        ) {
            SheetTextField(
                state = input,
                inputTransformation = InputTransformation {
                    if (!asCharSequence().all { it.isDigit() }) revertAllChanges()
                },
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                label = tr("settings.page_scale_percent"),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            DialogCancelConfirmRow(
                onCancel = { showDialog = false },
                onConfirm = {
                    commit(input.text.toString().toFloatOrNull() ?: (UI_SCALE_DEFAULT * 100f))
                    showDialog = false
                },
            )
        }
    } else {
        OverlayDialog(
            show = showDialog,
            title = tr("settings.page_scale"),
            summary = dialogSummary,
            onDismissRequest = { showDialog = false },
            onDismissFinished = { holdDown = false },
        ) {
            TextField(
                state = input,
                inputTransformation = InputTransformation {
                    if (!asCharSequence().all { it.isDigit() }) revertAllChanges()
                },
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                label = tr("settings.page_scale_percent"),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            DialogCancelConfirmRow(
                onCancel = { showDialog = false },
                onConfirm = {
                    commit(input.text.toString().toFloatOrNull() ?: (UI_SCALE_DEFAULT * 100f))
                    showDialog = false
                },
            )
        }
    }
}

@Composable
internal fun LiquidBarBlurPreference(
    enabled: Boolean,
    radius: Int,
    onRadiusChange: (Int) -> Unit,
    onRadiusChangeFinished: () -> Unit,
) {
    val blurActive = LocalBlurActive.current
    val modalBackdrop = LocalModalBackdrop.current
    val title = tr("settings.liquid_bar_blur")
    val valueText = "$radius/${LIQUID_BAR_BLUR_MAX_PX}px"
    var showDialog by rememberSaveable { mutableStateOf(false) }
    var holdDown by rememberSaveable { mutableStateOf(false) }
    val input = rememberTextFieldState()

    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        if (enabled) {
            SliderPreference(
                title = title,
                modifier = Modifier.preferenceFlashTarget("settings.liquid_bar_blur"),
                summary = tr("settings.liquid_bar_blur_summary"),
                valueText = valueText,
                value = radius.toFloat(),
                valueRange = 0f..LIQUID_BAR_BLUR_MAX_PX.toFloat(),
                steps = LIQUID_BAR_BLUR_MAX_PX - 1,
                onValueChange = { onRadiusChange(it.roundToInt()) },
                onValueChangeFinished = onRadiusChangeFinished,
                onClick = {
                    input.setTextAndPlaceCursorAtEnd(radius.toString())
                    holdDown = true
                    showDialog = true
                },
                holdDownState = holdDown,
            )
        } else {
            ArrowPreference(
                title = title,
                summary = tr("settings.liquid_bar_blur_unavailable"),
                enabled = false,
                endActions = {
                    Text(
                        valueText,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                    )
                },
            )
        }
    }

    val digitTransform = InputTransformation {
        val digits = asCharSequence().mapNotNull { it.digitToIntOrNull() }.joinToString("")
        val normalized = if (digits.isEmpty()) "" else {
            (digits.toIntOrNull() ?: LIQUID_BAR_BLUR_MAX_PX)
                .coerceAtMost(LIQUID_BAR_BLUR_MAX_PX).toString()
        }
        if (normalized != asCharSequence().toString()) replace(0, length, normalized)
    }

    if (blurActive && modalBackdrop != null) {
        AppGlassDialog(
            backdrop = modalBackdrop,
            show = enabled && showDialog,
            title = tr("settings.liquid_bar_blur_adjust"),
            summary = tr("settings.liquid_bar_blur_input_hint"),
            onDismissRequest = { showDialog = false },
            onDismissFinished = { holdDown = false },
        ) {
            SheetTextField(
                state = input,
                inputTransformation = digitTransform,
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            DialogCancelConfirmRow(
                onCancel = { showDialog = false },
                onConfirm = {
                    onRadiusChange(input.text.toString().toIntOrNull() ?: LIQUID_BAR_BLUR_DEFAULT_PX)
                    onRadiusChangeFinished()
                    showDialog = false
                },
            )
        }
    } else {
        OverlayDialog(
            show = enabled && showDialog,
            title = tr("settings.liquid_bar_blur_adjust"),
            summary = tr("settings.liquid_bar_blur_input_hint"),
            onDismissRequest = { showDialog = false },
            onDismissFinished = { holdDown = false },
        ) {
            TextField(
                state = input,
                inputTransformation = digitTransform,
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            DialogCancelConfirmRow(
                onCancel = { showDialog = false },
                onConfirm = {
                    onRadiusChange(input.text.toString().toIntOrNull() ?: LIQUID_BAR_BLUR_DEFAULT_PX)
                    onRadiusChangeFinished()
                    showDialog = false
                },
            )
        }
    }
}

@Composable
private fun DialogCancelConfirmRow(
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(
            text = tr("common.cancel"),
            onClick = onCancel,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(20.dp))
        TextButton(
            text = tr("common.confirm"),
            onClick = onConfirm,
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.textButtonColorsPrimary(),
        )
    }
}
