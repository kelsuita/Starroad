package com.kelsuita.starroad.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelsuita.starroad.data.Appearance
import com.kelsuita.starroad.data.CustomFontManager
import com.kelsuita.starroad.data.tr
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun customFontDisplayLabel(appearance: Appearance): String = when (appearance.fontMode) {
    1 -> appearance.customFontName.ifBlank { tr("theme.font_custom") }
    else -> tr("theme.font_system")
}

@Composable
internal fun CustomFontSettingsPage(
    appearance: Appearance,
    onUpdateAppearance: (Appearance) -> Unit,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val modalBackdrop = LocalModalBackdrop.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()

    val hasFile = remember(appearance.fontMode, appearance.fontRevision) {
        CustomFontManager.hasCustomFont(context)
    }
    val weightRange = remember(appearance.fontMode, appearance.fontRevision, hasFile) {
        if (appearance.fontMode == 1 && hasFile && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            CustomFontManager.detectWeightRange(CustomFontManager.customFontFile(context))
        } else {
            null
        }
    }
    val weightAdjustable = appearance.fontMode == 1 && weightRange != null
    val effectiveRange = weightRange ?: 100..900
    var draftWeight by remember {
        mutableFloatStateOf(appearance.fontWeight.coerceIn(effectiveRange.first, effectiveRange.last).toFloat())
    }
    LaunchedEffect(appearance.fontWeight, effectiveRange) {
        draftWeight = appearance.fontWeight.coerceIn(effectiveRange.first, effectiveRange.last).toFloat()
    }

    val previewAppearance = remember(appearance, draftWeight) {
        appearance.copy(fontWeight = draftWeight.roundToInt().coerceIn(effectiveRange.first, effectiveRange.last))
    }
    val previewFamily = remember(previewAppearance) {
        CustomFontManager.loadFontFamily(context, previewAppearance)
    }

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                CustomFontManager.importFromUri(context, uri)
            }
            when (result) {
                is CustomFontManager.ImportResult.Success -> {
                    val clampedWeight = result.weightRange?.let { appearance.fontWeight.coerceIn(it.first, it.last) } ?: 400
                    onUpdateAppearance(
                        appearance.copy(
                            fontMode = 1,
                            fontWeight = clampedWeight,
                            customFontName = result.displayName,
                            fontRevision = appearance.fontRevision + 1,
                        ),
                    )
                    onShowNotice(tr("common.saved"))
                }
                CustomFontManager.ImportResult.TooLarge -> onShowNotice(tr("theme.font_file_too_large"))
                CustomFontManager.ImportResult.Invalid -> onShowNotice(tr("theme.font_file_invalid"))
            }
        }
    }

    var showWeightDialog by rememberSaveable { mutableStateOf(false) }
    var holdDownWeight by rememberSaveable { mutableStateOf(false) }
    val weightInput = rememberTextFieldState()

    fun commitWeight(raw: Int) {
        val snapped = (((raw.coerceIn(effectiveRange.first, effectiveRange.last) + 25) / 50) * 50)
            .coerceIn(effectiveRange.first, effectiveRange.last)
        draftWeight = snapped.toFloat()
        onUpdateAppearance(appearance.copy(fontWeight = snapped))
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("theme.font"),
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = scrollController.isScrolled,
                scrollBehavior = scrollController.scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .navigationBarsPadding(),
        ) {
            CenteredContentBox {
                SettingsScrollColumn(
                    scrollState = scrollController.scrollState,
                    scrollBehavior = scrollController.scrollBehavior,
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp,
                    ),
                ) {
                    // Live font preview card (matches Starswish CustomFontPage)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = AppCardRadius,
                        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val baseStyle = MiuixTheme.textStyles.title3.copy(
                                fontFamily = previewFamily,
                                lineHeight = 28.sp,
                            )
                            Text(
                                text = tr("theme.font_preview_zh"),
                                style = baseStyle,
                                color = MiuixTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = tr("theme.font_preview_en"),
                                style = baseStyle,
                                color = MiuixTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = tr("theme.font_preview_num"),
                                style = baseStyle,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }

                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        AppDropdownPreference(
                            title = tr("theme.font_select"),
                            items = listOf(tr("theme.font_system"), tr("theme.font_custom")),
                            selectedIndex = if (appearance.fontMode == 1 && hasFile) 1 else 0,
                            onSelectedIndexChange = { idx ->
                                if (idx == 0) {
                                    onUpdateAppearance(appearance.copy(fontMode = 0))
                                } else if (hasFile) {
                                    onUpdateAppearance(appearance.copy(fontMode = 1))
                                } else {
                                    fontPicker.launch(arrayOf("*/*"))
                                }
                            },
                        )

                        AnimatedVisibility(
                            visible = appearance.fontMode == 1 && hasFile,
                            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                        ) {
                            ArrowPreference(
                                title = tr("theme.font_replace"),
                                summary = appearance.customFontName.ifBlank { tr("theme.font_custom") },
                                onClick = { fontPicker.launch(arrayOf("*/*")) },
                            )
                        }

                        val weightSummary = when {
                            appearance.fontMode != 1 || !hasFile -> tr("theme.font_weight_unavailable")
                            weightRange == null -> tr("theme.font_weight_single")
                            else -> tr("theme.font_weight_summary")
                        }
                        val roundedDraft = draftWeight.roundToInt().coerceIn(effectiveRange.first, effectiveRange.last)
                        val valueLabel = tr(
                            "theme.font_weight_value",
                            roundedDraft,
                            tr(CustomFontManager.weightLabelKey(roundedDraft)),
                        )

                        if (weightAdjustable) {
                            ArrowPreference(
                                title = tr("theme.font_weight"),
                                summary = weightSummary,
                                endActions = {
                                    Text(
                                        text = valueLabel,
                                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                    )
                                },
                                bottomAction = {
                                    Slider(
                                        value = draftWeight.coerceIn(effectiveRange.first.toFloat(), effectiveRange.last.toFloat()),
                                        onValueChange = { value -> draftWeight = value },
                                        onValueChangeFinished = { commitWeight(draftWeight.roundToInt()) },
                                        modifier = Modifier.fillMaxWidth(),
                                        valueRange = effectiveRange.first.toFloat()..effectiveRange.last.toFloat(),
                                        hapticEffect = SliderDefaults.SliderHapticEffect.Step,
                                    )
                                },
                                onClick = {
                                    weightInput.setTextAndPlaceCursorAtEnd(roundedDraft.toString())
                                    holdDownWeight = true
                                    showWeightDialog = true
                                },
                                holdDownState = holdDownWeight,
                            )
                        } else {
                            BasicComponent(
                                title = tr("theme.font_weight"),
                                summary = weightSummary,
                                enabled = false,
                                bottomAction = {
                                    Slider(
                                        value = draftWeight.coerceIn(effectiveRange.first.toFloat(), effectiveRange.last.toFloat()),
                                        onValueChange = {},
                                        enabled = false,
                                        modifier = Modifier.fillMaxWidth(),
                                        valueRange = effectiveRange.first.toFloat()..effectiveRange.last.toFloat(),
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    val dialogSummary = tr(
        "theme.font_weight_range",
        400,
        tr("theme.font_weight_400"),
        effectiveRange.first,
        effectiveRange.last,
        50,
    )
    val digitsOnly = InputTransformation {
        if (!asCharSequence().all { it.isDigit() }) revertAllChanges()
    }
    if (blurActive && modalBackdrop != null) {
        AppGlassDialog(
            backdrop = modalBackdrop,
            show = weightAdjustable && showWeightDialog,
            title = tr("theme.font_weight"),
            summary = dialogSummary,
            onDismissRequest = { showWeightDialog = false },
            onDismissFinished = { holdDownWeight = false },
        ) {
            SheetTextField(
                state = weightInput,
                inputTransformation = digitsOnly,
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                label = tr("theme.font_weight"),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            Row(horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(
                    text = tr("common.cancel"),
                    onClick = { showWeightDialog = false },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(20.dp))
                TextButton(
                    text = tr("common.confirm"),
                    onClick = {
                        commitWeight(weightInput.text.toString().toIntOrNull() ?: 400)
                        showWeightDialog = false
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    } else {
        OverlayDialog(
            show = weightAdjustable && showWeightDialog,
            title = tr("theme.font_weight"),
            summary = dialogSummary,
            onDismissRequest = { showWeightDialog = false },
            onDismissFinished = { holdDownWeight = false },
        ) {
            TextField(
                state = weightInput,
                inputTransformation = digitsOnly,
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                label = tr("theme.font_weight"),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            Row(horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(
                    text = tr("common.cancel"),
                    onClick = { showWeightDialog = false },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(20.dp))
                TextButton(
                    text = tr("common.confirm"),
                    onClick = {
                        commitWeight(weightInput.text.toString().toIntOrNull() ?: 400)
                        showWeightDialog = false
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}
