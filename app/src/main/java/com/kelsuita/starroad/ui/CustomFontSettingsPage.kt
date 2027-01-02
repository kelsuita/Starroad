package com.kelsuita.starroad.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.AppLanguage
import com.kelsuita.starroad.data.Appearance
import com.kelsuita.starroad.data.CustomFontManager
import com.kelsuita.starroad.data.FontDownloads
import com.kelsuita.starroad.data.Languages
import com.kelsuita.starroad.data.tr
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.TextStyles
import top.yukonga.miuix.kmp.utils.MiuixIndication
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

/**
 * Stock Miuix text styles without font override, so the "Follow system" dropdown option
 * always renders in the system typeface even while a custom font is active globally.
 */
internal val LocalBaseTextStyles = staticCompositionLocalOf<TextStyles?> { null }

private fun serifFontName(): String = when (Languages.current) {
    AppLanguage.SimplifiedChinese -> "梦源宋体 Full VF"
    else -> "Dream Han Serif Full VF"
}

@Composable
internal fun customFontDisplayLabel(appearance: Appearance): String = when (appearance.fontMode) {
    CustomFontManager.DOWNLOADED_SERIF -> serifFontName()
    CustomFontManager.CUSTOM -> tr("theme.font_custom")
    else -> tr("theme.font_system")
}

@Composable
internal fun CustomFontSettingsPage(
    appearance: Appearance,
    onUpdateAppearance: (Appearance) -> Unit,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()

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
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier),
        ) {
            CenteredContentBox {
                SettingsScrollColumn(
                    scrollState = scrollController.scrollState,
                    scrollBehavior = scrollController.scrollBehavior,
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp + navBarBottomPadding(),
                    ),
                ) {
                    FontPreviewCard()
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        FontPreferenceContent(
                            appearance = appearance,
                            onUpdateAppearance = onUpdateAppearance,
                            onShowNotice = onShowNotice,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FontPreviewCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surfaceContainer),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "睡起觉微寒 梅花鬓上残",
                style = MiuixTheme.textStyles.title2,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Text(
                text = "The Quick Brown Fox Jumps",
                style = MiuixTheme.textStyles.title2,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Text(
                text = "0123456789 !@#$%&",
                style = MiuixTheme.textStyles.title2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun FontPreferenceContent(
    appearance: Appearance,
    onUpdateAppearance: (Appearance) -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val backdrop = LocalModalBackdrop.current
    val blurActive = LocalBlurActive.current

    var expanded by remember { mutableStateOf(false) }
    val mounted = remember { mutableStateOf(false) }
    val anchor = rememberGlassPopupAnchor()
    val rowBoundsHolder = remember { object { var rect = Rect.Zero } }
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }
    var fontVersion by remember { mutableIntStateOf(0) }

    val download by FontDownloads.state.collectAsState()
    val downloadHidden by FontDownloads.dialogHidden.collectAsState()
    val downloading = download is FontDownloads.State.Running
    val downloadProgress = (download as? FontDownloads.State.Running)?.progress ?: 0f
    val downloadFailed = download is FontDownloads.State.Failed
    val serifReady = remember(download, fontVersion) { CustomFontManager.serifDownloaded(context) }

    var importError by remember { mutableStateOf<String?>(null) }
    var lastImportError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(importError) {
        if (importError != null) lastImportError = importError
    }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmSerifDownload by remember { mutableStateOf(false) }
    var serifDownloadMb by remember { mutableIntStateOf(CustomFontManager.SERIF_DOWNLOAD_MB) }
    val choice = appearance.fontMode

    LaunchedEffect(download) {
        when (download) {
            FontDownloads.State.Cancelled -> {
                if (!CustomFontManager.serifDownloaded(context) && choice == CustomFontManager.DOWNLOADED_SERIF) {
                    onUpdateAppearance(appearance.copy(fontMode = CustomFontManager.FOLLOW_SYSTEM))
                }
                FontDownloads.reset()
            }
            FontDownloads.State.Done -> {
                fontVersion++
                onUpdateAppearance(appearance.copy(fontRevision = appearance.fontRevision + 1))
                onShowNotice(tr("theme.font_download_done"))
                FontDownloads.reset()
            }
            else -> Unit
        }
    }

    val serifFamily = remember(serifReady, fontVersion, appearance.fontWeight) {
        if (serifReady) CustomFontManager.load(context, CustomFontManager.DOWNLOADED_SERIF, appearance.fontWeight) else null
    }
    val customFamily = remember(choice, fontVersion, appearance.fontWeight) {
        if (choice == CustomFontManager.CUSTOM) CustomFontManager.load(context, CustomFontManager.CUSTOM, appearance.fontWeight) else null
    }
    val weightRange = remember(choice, fontVersion, serifReady) {
        CustomFontManager.weightRange(context, choice)
    }
    val weightEnabled = weightRange != null
    val sliderRange = weightRange ?: (CustomFontManager.MIN_WEIGHT..CustomFontManager.MAX_WEIGHT)
    val sliderWeight = appearance.fontWeight.coerceIn(sliderRange)
    val defaultWeight = CustomFontManager.DEFAULT_WEIGHT.coerceIn(sliderRange)
    val weightInstances = remember(choice, fontVersion, weightRange, Languages.current) {
        if (choice == CustomFontManager.CUSTOM) {
            CustomFontManager.customWeightInstances(CustomFontManager.customFontFile(context))
        } else {
            emptyList()
        }
    }
    var weightDraft by remember { mutableFloatStateOf(sliderWeight.toFloat()) }
    var weightDragging by remember { mutableStateOf(false) }
    LaunchedEffect(sliderWeight, weightDragging) {
        if (!weightDragging) weightDraft = sliderWeight.toFloat()
    }
    val draftWeight = weightDraft.roundToInt().coerceIn(sliderRange)
    val weightKeyPoints = remember(choice, weightRange, weightInstances) {
        when {
            choice == CustomFontManager.DOWNLOADED_SERIF -> listOf(400f, 500f, 700f, 900f)
            weightRange == null -> emptyList()
            weightInstances.isNotEmpty() -> (weightInstances.map { it.weight } +
                listOf(weightRange.first, weightRange.last)).distinct().sorted().map { it.toFloat() }
            else -> (listOf(weightRange.first) + (100..900 step 100).filter { it in weightRange } +
                listOf(weightRange.last)).distinct().sorted().map { it.toFloat() }
        }
    }
    val weightDescription = when {
        !weightEnabled -> null
        choice == CustomFontManager.CUSTOM -> CustomFontManager.weightInstanceName(weightInstances, draftWeight)
            ?: tr(CustomFontManager.weightLabelKey(draftWeight))
        else -> tr(CustomFontManager.weightLabelKey(draftWeight))
    }
    var weightDialog by rememberSaveable { mutableStateOf(false) }
    var weightHoldDown by rememberSaveable { mutableStateOf(false) }
    val weightInput = rememberTextFieldState()
    LaunchedEffect(weightEnabled) {
        if (!weightEnabled) {
            weightDialog = false
            weightHoldDown = false
        }
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) return
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val displayName = CustomFontManager.importCustom(context, uri)
                fontVersion++
                val (single, lacksWeights) = withContext(Dispatchers.IO) {
                    val imported = CustomFontManager.customFontFile(context)
                    val isSingle = CustomFontManager.isSingleWeight(imported)
                    val lacks = !isSingle && CustomFontManager.lacksUiWeights(imported, appearance.fontWeight)
                    isSingle to lacks
                }
                onUpdateAppearance(
                    appearance.copy(
                        fontMode = CustomFontManager.CUSTOM,
                        fontWeight = if (single) CustomFontManager.DEFAULT_WEIGHT else appearance.fontWeight,
                        customFontName = displayName,
                        fontRevision = appearance.fontRevision + 1,
                    ),
                )
                if (single) {
                    onShowNotice(tr("theme.font_weight_single"))
                } else if (lacksWeights) {
                    onShowNotice(tr("theme.font_missing_weights"))
                }
            } catch (_: CustomFontManager.FontTooLarge) {
                importError = tr("theme.font_file_too_large")
            } catch (_: Exception) {
                importError = tr("theme.font_file_invalid")
            }
        }
    }

    fun select(index: Int) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        when (index) {
            CustomFontManager.DOWNLOADED_SERIF -> {
                if (CustomFontManager.serifDownloaded(context) || downloading) {
                    expanded = false
                    onUpdateAppearance(appearance.copy(fontMode = CustomFontManager.DOWNLOADED_SERIF))
                    if (downloading) FontDownloads.showDialog()
                } else {
                    expanded = false
                    serifDownloadMb = CustomFontManager.serifDownloadMb(context)
                    confirmSerifDownload = true
                }
            }
            CustomFontManager.CUSTOM -> {
                expanded = false
                picker.launch(arrayOf("*/*"))
            }
            else -> {
                expanded = false
                onUpdateAppearance(appearance.copy(fontMode = CustomFontManager.FOLLOW_SYSTEM))
            }
        }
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
    AppBackHandler(enabled = expanded) { expanded = false }

    val actionColor = MiuixTheme.colorScheme.onSurfaceVariantActions
    BasicComponent(
        title = tr("theme.font_select"),
        modifier = Modifier.fillMaxWidth().preferenceFlashTarget("theme.font_select"),
        holdDownState = mounted.value,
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
                Text(
                    customFontDisplayLabel(appearance),
                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                    color = actionColor,
                    textAlign = TextAlign.End,
                )
                DropdownArrowEndAction(actionColor = actionColor)
            }
        },
    )

    SliderPreference(
        modifier = Modifier.preferenceFlashTarget("theme.font_weight"),
        value = weightDraft.coerceIn(sliderRange.first.toFloat(), sliderRange.last.toFloat()),
        onValueChange = { value ->
            weightDragging = true
            weightDraft = value.roundToInt().coerceIn(sliderRange).toFloat()
        },
        title = tr("theme.font_weight"),
        summary = when {
            choice == CustomFontManager.FOLLOW_SYSTEM -> tr("theme.font_weight_unavailable")
            !weightEnabled -> tr("theme.font_weight_single")
            else -> tr("theme.font_weight_summary")
        },
        valueText = if (!weightEnabled || weightDescription == null) {
            null
        } else {
            tr("theme.font_weight_value", draftWeight, weightDescription)
        },
        onClick = if (weightEnabled) {
            {
                weightInput.setTextAndPlaceCursorAtEnd(draftWeight.toString())
                weightHoldDown = true
                weightDialog = true
            }
        } else {
            null
        },
        holdDownState = weightHoldDown,
        enabled = weightEnabled,
        valueRange = sliderRange.first.toFloat()..sliderRange.last.toFloat(),
        onValueChangeFinished = {
            weightDragging = false
            val weight = weightDraft.roundToInt().coerceIn(sliderRange)
            if (weight != appearance.fontWeight) {
                onUpdateAppearance(appearance.copy(fontWeight = weight))
            }
        },
        steps = 0,
        showKeyPoints = weightEnabled,
        keyPoints = weightKeyPoints,
        magnetThreshold = 0.01f,
        hapticEffect = SliderDefaults.SliderHapticEffect.Step,
    )

    AppDialog(
        show = weightEnabled && weightDialog,
        title = tr("theme.font_weight"),
        summary = tr(
            "theme.font_weight_range",
            defaultWeight,
            CustomFontManager.weightInstanceName(weightInstances, defaultWeight)
                ?: tr(CustomFontManager.weightLabelKey(defaultWeight)),
            sliderRange.first,
            sliderRange.last,
            1,
        ),
        onDismissRequest = { weightDialog = false },
        onDismissFinished = { weightHoldDown = false },
    ) {
        SheetTextField(
            state = weightInput,
            inputTransformation = InputTransformation {
                val text = asCharSequence()
                if (text.length > 3 || !text.all { it.isDigit() }) revertAllChanges()
            },
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            label = tr("theme.font_weight"),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        val parsedWeight = weightInput.text.toString().toIntOrNull()
        DialogActionRow(
            onDismiss = { weightDialog = false },
            confirmEnabled = parsedWeight != null && parsedWeight in sliderRange,
            onConfirm = {
                val weight = CustomFontManager.normalizeWeight(
                    parsedWeight ?: CustomFontManager.DEFAULT_WEIGHT,
                ).coerceIn(sliderRange)
                weightDraft = weight.toFloat()
                if (weight != appearance.fontWeight) {
                    onUpdateAppearance(appearance.copy(fontWeight = weight))
                }
                weightDialog = false
            },
        )
    }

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
                    val systemStyles = LocalBaseTextStyles.current
                    if (systemStyles != null) {
                        MiuixTheme(colors = MiuixTheme.colorScheme, textStyles = systemStyles) {
                            FontOption(
                                text = tr("theme.font_system"),
                                selected = choice == CustomFontManager.FOLLOW_SYSTEM,
                                onClick = { select(CustomFontManager.FOLLOW_SYSTEM) },
                            )
                        }
                    } else {
                        FontOption(
                            text = tr("theme.font_system"),
                            selected = choice == CustomFontManager.FOLLOW_SYSTEM,
                            onClick = { select(CustomFontManager.FOLLOW_SYSTEM) },
                        )
                    }

                    val serifStyles = serifFamily?.let { CustomFontManager.applyFontFamily(MiuixTheme.textStyles, it) }
                    if (serifStyles != null) {
                        MiuixTheme(colors = MiuixTheme.colorScheme, textStyles = serifStyles) {
                            FontOption(
                                text = serifFontName(),
                                selected = choice == CustomFontManager.DOWNLOADED_SERIF,
                                summary = tr("theme.font_serif_long_press"),
                                onClick = { select(CustomFontManager.DOWNLOADED_SERIF) },
                                onLongClick = {
                                    expanded = false
                                    confirmDelete = true
                                },
                            )
                        }
                    } else {
                        FontOption(
                            text = serifFontName(),
                            selected = choice == CustomFontManager.DOWNLOADED_SERIF,
                            summary = when {
                                downloading -> tr("theme.font_download_progress", (downloadProgress * 100).toInt())
                                choice == CustomFontManager.DOWNLOADED_SERIF -> tr("theme.font_serif_resume")
                                else -> tr("theme.font_download_hint", CustomFontManager.serifDownloadMb(context))
                            },
                            onClick = { select(CustomFontManager.DOWNLOADED_SERIF) },
                        )
                    }

                    val customStyles = customFamily?.let { CustomFontManager.applyFontFamily(MiuixTheme.textStyles, it) }
                    if (customStyles != null) {
                        MiuixTheme(colors = MiuixTheme.colorScheme, textStyles = customStyles) {
                            FontOption(
                                text = tr("theme.font_custom"),
                                selected = choice == CustomFontManager.CUSTOM,
                                onClick = { select(CustomFontManager.CUSTOM) },
                            )
                        }
                    } else {
                        FontOption(
                            text = tr("theme.font_custom"),
                            selected = choice == CustomFontManager.CUSTOM,
                            onClick = { select(CustomFontManager.CUSTOM) },
                        )
                    }
                }
            }
        }
    }

    AppDialog(
        show = (downloading || downloadFailed) && !downloadHidden,
        title = if (downloadFailed) tr("theme.font_download_failed") else tr("theme.font_downloading"),
        onDismissRequest = {
            if (downloadFailed) {
                FontDownloads.reset()
                if (!CustomFontManager.serifDownloaded(context)) {
                    onUpdateAppearance(appearance.copy(fontMode = CustomFontManager.FOLLOW_SYSTEM))
                }
            }
        },
    ) {
        Text(
            text = if (downloadFailed) {
                tr("theme.font_download_failed_summary")
            } else {
                tr("theme.font_download_progress", (downloadProgress * 100).toInt())
            },
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        if (!downloadFailed) {
            LinearProgressIndicator(
                progress = { downloadProgress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            )
        }
        if (downloadFailed) {
            DialogActionRow(
                dismissText = tr("common.not_now"),
                confirmText = tr("common.retry"),
                onDismiss = {
                    FontDownloads.reset()
                    onUpdateAppearance(appearance.copy(fontMode = CustomFontManager.FOLLOW_SYSTEM))
                },
                onConfirm = { FontDownloads.start(context) },
            )
        } else {
            DialogActionRow(
                dismissText = tr("common.cancel"),
                confirmText = tr("theme.font_background_download"),
                onDismiss = {
                    FontDownloads.cancel(context)
                    onUpdateAppearance(appearance.copy(fontMode = CustomFontManager.FOLLOW_SYSTEM))
                },
                onConfirm = {
                    requestNotificationPermission()
                    FontDownloads.hideDialog()
                    onShowNotice(tr("theme.font_background_started"))
                },
            )
        }
    }

    AppConfirmDialog(
        show = confirmSerifDownload,
        title = serifFontName(),
        summary = tr("theme.font_download_confirm", serifDownloadMb),
        confirmText = tr("theme.font_download_start"),
        onDismissRequest = { confirmSerifDownload = false },
        onConfirm = {
            confirmSerifDownload = false
            onUpdateAppearance(appearance.copy(fontMode = CustomFontManager.DOWNLOADED_SERIF))
            FontDownloads.start(context)
        },
    )

    AppMessageDialog(
        show = importError != null,
        title = tr("theme.font"),
        summary = lastImportError.orEmpty(),
        confirmText = tr("common.confirm"),
        onDismissRequest = { importError = null },
    )

    AppConfirmDialog(
        show = confirmDelete,
        title = tr("theme.font_delete_title"),
        summary = tr("theme.font_delete_message", CustomFontManager.SERIF_DOWNLOAD_MB),
        confirmText = tr("common.delete"),
        destructive = true,
        onDismissRequest = { confirmDelete = false },
        onConfirm = {
            CustomFontManager.deleteSerif(context)
            fontVersion++
            if (choice == CustomFontManager.DOWNLOADED_SERIF) {
                onUpdateAppearance(
                    appearance.copy(
                        fontMode = CustomFontManager.FOLLOW_SYSTEM,
                        fontRevision = appearance.fontRevision + 1,
                    ),
                )
            }
            confirmDelete = false
        },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FontOption(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    summary: String? = null,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
) {
    if (onLongClick == null) {
        GlassPopupItem(
            text = text,
            summary = summary,
            selected = selected,
            enabled = enabled,
            onClick = onClick,
        )
        return
    }
    val onSurface = MiuixTheme.colorScheme.onSurfaceContainer
    val variant = MiuixTheme.colorScheme.onSurfaceContainerVariant
    val accent = MiuixTheme.colorScheme.primary
    val pressedColor = GlassPopupDefaults.itemPressedColor()
    val interactionSource = remember { MutableInteractionSource() }
    val indication = remember(pressedColor) {
        MiuixIndication(color = pressedColor.copy(alpha = 1f), pressAlpha = pressedColor.alpha)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = GlassPopupDefaults.ItemMinHeight)
            .padding(horizontal = GlassPopupDefaults.ItemPressInset)
            .squircleClip(GlassPopupDefaults.ItemPressRadius)
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick,
                indication = indication,
                interactionSource = interactionSource,
            )
            .padding(
                horizontal = GlassPopupDefaults.ItemPaddingHorizontal - GlassPopupDefaults.ItemPressInset,
                vertical = GlassPopupDefaults.ItemPaddingVertical,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = text,
                fontSize = MiuixTheme.textStyles.body1.fontSize,
                fontWeight = FontWeight.Medium,
                color = if (selected) accent else onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (summary != null) {
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.body2,
                    color = variant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok, weight = SymbolWeights.Max),
            contentDescription = null,
            modifier = Modifier
                .padding(start = GlassPopupDefaults.ItemIconGap)
                .size(GlassPopupDefaults.ItemTickSize),
            tint = if (selected) accent else Color.Transparent,
        )
    }
}
