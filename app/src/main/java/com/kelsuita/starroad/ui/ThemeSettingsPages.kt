package com.kelsuita.starroad.ui

import android.net.Uri
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.BuildConfig
import com.kelsuita.starroad.PredictiveBack
import com.kelsuita.starroad.data.Appearance
import com.kelsuita.starroad.data.DisplaySettings
import com.kelsuita.starroad.data.HomeModuleIds
import com.kelsuita.starroad.data.HomeQuickEntryIds
import com.kelsuita.starroad.data.KEY_COLOR_LABELS
import com.kelsuita.starroad.data.Languages
import com.kelsuita.starroad.data.Spec2025SupportedPaletteStyles
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.repo.MasterDataRules
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.data.withMonet
import com.kelsuita.starroad.domain.HomeMetric
import com.kelsuita.starroad.domain.Money
import com.kyant.backdrop.backdrops.layerBackdrop as liquidLayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop as rememberLiquidLayerBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

@Composable
internal fun ThemeSettingsPage(
    appearance: Appearance,
    displaySettings: DisplaySettings,
    dark: Boolean,
    monetAvailable: Boolean,
    wideLayout: Boolean,
    onUpdateAppearance: (Appearance) -> Unit,
    onUpdateDisplay: (DisplaySettings) -> Unit,
    onBack: () -> Unit,
    onOpenCustomFont: () -> Unit,
    onOpenNavBar: () -> Unit,
    onOpenCustomHome: () -> Unit,
    onOpenDetailStyle: () -> Unit,
    onOpenDividerSettings: () -> Unit,
) {
    val activity = LocalActivity.current
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()
    val predictiveBackAvailable = Build.VERSION.SDK_INT >= 33
    val blurCapable = Build.VERSION.SDK_INT >= 33 && isRuntimeShaderSupported()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("settings.theme"),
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
                    ThemeModePicker(
                        dark = dark,
                        followSystem = appearance.themeMode == 0,
                        wide = wideLayout,
                        onSelectMode = { mode -> onUpdateAppearance(appearance.copy(themeMode = mode)) },
                    )

                    CardSection(tr("theme.section_appearance")) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SwitchPreference(
                                title = tr("theme.monet"),
                                modifier = Modifier.preferenceFlashTarget("theme.monet"),
                                summary = if (monetAvailable) tr("theme.monet_switch_summary") else tr("theme.custom_seed_only"),
                                checked = appearance.monetEnabled,
                                onCheckedChange = { value ->
                                    onUpdateAppearance(appearance.withMonet(value, monetAvailable))
                                },
                            )
                            AnimatedVisibility(
                                visible = appearance.monetEnabled,
                                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                            ) {
                                OptionDividerColumn {
                                    val effectiveKeyColor = appearance.withMonet(appearance.monetEnabled, monetAvailable).keyColorIndex
                                    AppDropdownPreference(
                                        title = tr("theme.key_color"),
                                        modifier = Modifier.preferenceFlashTarget("theme.key_color"),
                                        items = (if (monetAvailable) listOf(tr("theme.palette_default")) else emptyList()) +
                                            KEY_COLOR_LABELS.map { tr(it) },
                                        selectedIndex = (effectiveKeyColor - if (monetAvailable) 0 else 1).coerceAtLeast(0),
                                        onSelectedIndexChange = { idx ->
                                            val mapped = if (monetAvailable) idx else idx + 1
                                            onUpdateAppearance(appearance.copy(keyColorIndex = mapped))
                                        },
                                    )
                                    SwitchPreference(
                                        title = tr("theme.pure_black"),
                                        modifier = Modifier.preferenceFlashTarget("theme.pure_black"),
                                        summary = tr("theme.pure_black_summary"),
                                        checked = appearance.pureBlackBackground,
                                        onCheckedChange = { onUpdateAppearance(appearance.copy(pureBlackBackground = it)) },
                                    )
                                    AnimatedVisibility(
                                        visible = effectiveKeyColor != 0,
                                        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                                        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                                    ) {
                                        OptionDividerColumn {
                                            AppDropdownPreference(
                                                title = tr("theme.palette_style"),
                                                modifier = Modifier.preferenceFlashTarget("theme.palette_style"),
                                                summary = tr("theme.monet_summary"),
                                                items = ThemePaletteStyle.entries.map { it.name },
                                                selectedIndex = appearance.paletteStyle.coerceIn(0, ThemePaletteStyle.entries.lastIndex),
                                                onSelectedIndexChange = { idx ->
                                                    onUpdateAppearance(appearance.copy(paletteStyle = idx))
                                                },
                                            )
                                            val currentStyle = ThemePaletteStyle.entries.getOrElse(appearance.paletteStyle) {
                                                ThemePaletteStyle.TonalSpot
                                            }
                                            val isCmf = currentStyle == ThemePaletteStyle.Cmf
                                            val isSpec2025 = currentStyle in Spec2025SupportedPaletteStyles
                                            val (specItems, specIdx, specEnabled) = when {
                                                isCmf -> Triple(listOf("Spec2026"), 0, false)
                                                !isSpec2025 -> Triple(listOf(ThemeColorSpec.Spec2021.name), 0, false)
                                                else -> Triple(
                                                    ThemeColorSpec.entries.map { it.name },
                                                    appearance.colorSpec.coerceIn(0, ThemeColorSpec.entries.lastIndex),
                                                    true,
                                                )
                                            }
                                            AppDropdownPreference(
                                                title = tr("theme.color_spec"),
                                                modifier = Modifier.preferenceFlashTarget("theme.color_spec"),
                                                summary = tr("theme.material3_palette"),
                                                items = specItems,
                                                selectedIndex = specIdx,
                                                enabled = specEnabled,
                                                onSelectedIndexChange = { idx ->
                                                    onUpdateAppearance(appearance.copy(colorSpec = idx))
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            SwitchPreference(
                                title = tr("theme.blur"),
                                modifier = Modifier.preferenceFlashTarget("theme.blur"),
                                summary = if (blurCapable) tr("theme.blur_summary") else tr("theme.needs_android13"),
                                enabled = blurCapable,
                                checked = blurCapable && appearance.blurEnabled,
                                onCheckedChange = { onUpdateAppearance(appearance.copy(blurEnabled = it)) },
                            )
                            ArrowPreference(
                                title = tr("theme.font"),
                                modifier = Modifier.preferenceFlashTarget("theme.font"),
                                summary = customFontDisplayLabel(appearance),
                                onClick = onOpenCustomFont,
                            )
                            AppDropdownPreference(
                                title = tr("theme.expense_income_color"),
                                modifier = Modifier.preferenceFlashTarget("theme.expense_income_color"),
                                items = listOf(tr("theme.color_red_green"), tr("theme.color_green_red")),
                                selectedIndex = if (appearance.expenseRedIncomeGreen) 0 else 1,
                                onSelectedIndexChange = { idx ->
                                    onUpdateAppearance(appearance.copy(expenseRedIncomeGreen = idx == 0))
                                },
                            )
                        }
                    }

                    CardSection(tr("theme.section_data_display")) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            ArrowPreference(
                                title = tr("detail_style.title"),
                                modifier = Modifier.preferenceFlashTarget("detail_style.entry"),
                                onClick = onOpenDetailStyle,
                            )
                            ArrowPreference(
                                title = tr("divider_settings.title"),
                                modifier = Modifier.preferenceFlashTarget("divider_settings.entry"),
                                onClick = onOpenDividerSettings,
                            )
                            SwitchPreference(
                                title = tr("theme.hide_system_details"),
                                modifier = Modifier.preferenceFlashTarget("theme.hide_system_details"),
                                checked = displaySettings.dataDisplay.hideSystemDetails,
                                onCheckedChange = {
                                    onUpdateDisplay(displaySettings.copy(dataDisplay = displaySettings.dataDisplay.copy(hideSystemDetails = it)))
                                },
                            )
                            SwitchPreference(
                                title = tr("theme.show_record_time"),
                                modifier = Modifier.preferenceFlashTarget("theme.show_record_time"),
                                checked = displaySettings.dataDisplay.showRecordTime,
                                onCheckedChange = {
                                    onUpdateDisplay(displaySettings.copy(dataDisplay = displaySettings.dataDisplay.copy(showRecordTime = it)))
                                },
                            )
                            SwitchPreference(
                                title = tr("theme.short_date"),
                                modifier = Modifier.preferenceFlashTarget("theme.short_date"),
                                checked = displaySettings.dataDisplay.shortDate,
                                onCheckedChange = {
                                    onUpdateDisplay(displaySettings.copy(dataDisplay = displaySettings.dataDisplay.copy(shortDate = it)))
                                },
                            )
                            SwitchPreference(
                                title = tr("theme.settings_icons"),
                                modifier = Modifier.preferenceFlashTarget("theme.settings_icons"),
                                checked = displaySettings.dataDisplay.showSettingsIcons,
                                onCheckedChange = {
                                    onUpdateDisplay(displaySettings.copy(dataDisplay = displaySettings.dataDisplay.copy(showSettingsIcons = it)))
                                },
                            )
                            SwitchPreference(
                                title = tr("theme.use_system_toast"),
                                modifier = Modifier.preferenceFlashTarget("theme.use_system_toast"),
                                summary = tr("theme.use_system_toast_summary"),
                                checked = appearance.useSystemToast,
                                onCheckedChange = { onUpdateAppearance(appearance.copy(useSystemToast = it)) },
                            )
                        }
                    }

                    CardSection(tr("theme.section_home_nav")) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            ArrowPreference(
                                title = tr("settings.navigation"),
                                modifier = Modifier.preferenceFlashTarget("settings.navigation"),
                                summary = tr("settings.navigation_summary"),
                                onClick = onOpenNavBar,
                            )
                            AppDropdownPreference(
                                title = tr("theme.nav_order"),
                                modifier = Modifier.preferenceFlashTarget("theme.nav_order"),
                                items = listOf(
                                    tr("theme.nav_order_0"),
                                    tr("theme.nav_order_1"),
                                    tr("theme.nav_order_2"),
                                ),
                                selectedIndex = displaySettings.dataDisplay.navOrderPreset.coerceIn(0, 2),
                                onSelectedIndexChange = { idx ->
                                    onUpdateDisplay(
                                        displaySettings.copy(
                                            dataDisplay = displaySettings.dataDisplay.copy(navOrderPreset = idx),
                                        ),
                                    )
                                },
                            )
                            ArrowPreference(
                                title = tr("custom_home.title"),
                                modifier = Modifier.preferenceFlashTarget("custom_home.entry"),
                                onClick = onOpenCustomHome,
                            )
                        }
                    }

                    CardSection(tr("settings.interaction")) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SwitchPreference(
                                title = tr("settings.predictive_back"),
                                modifier = Modifier.preferenceFlashTarget("settings.predictive_back"),
                                summary = if (predictiveBackAvailable) tr("settings.predictive_back_summary") else tr("theme.needs_android13"),
                                enabled = predictiveBackAvailable,
                                checked = predictiveBackAvailable && appearance.predictiveBackEnabled,
                                onCheckedChange = { value ->
                                    onUpdateAppearance(appearance.copy(predictiveBackEnabled = value))
                                    if (Build.VERSION.SDK_INT >= 34) {
                                        activity?.let { act ->
                                            if (PredictiveBack.apply(act.applicationInfo, value)) act.recreate()
                                        }
                                    }
                                },
                            )
                            AnimatedVisibility(
                                visible = appearance.predictiveBackEnabled && Build.VERSION.SDK_INT >= 34,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically(),
                            ) {
                                Column {
                                    SwitchPreference(
                                        title = tr("settings.predictive_back_fix"),
                                        summary = tr("settings.predictive_back_fix_summary"),
                                        checked = appearance.predictiveBackFix,
                                        onCheckedChange = { onUpdateAppearance(appearance.copy(predictiveBackFix = it)) },
                                    )
                                }
                            }
                            SwitchPreference(
                                title = tr("settings.swipe_back"),
                                modifier = Modifier.preferenceFlashTarget("settings.swipe_back"),
                                summary = tr("settings.swipe_back_summary"),
                                checked = appearance.swipeBackEnabled,
                                onCheckedChange = { onUpdateAppearance(appearance.copy(swipeBackEnabled = it)) },
                            )
                            AppDropdownPreference(
                                title = tr("settings.pager_gesture"),
                                modifier = Modifier.preferenceFlashTarget("settings.pager_gesture"),
                                summary = tr("settings.pager_gesture_summary"),
                                items = listOf(tr("settings.pager_gesture_native"), tr("settings.pager_gesture_cross_axis")),
                                selectedIndex = appearance.pagerInterceptionMode.coerceIn(0, 1),
                                onSelectedIndexChange = { onUpdateAppearance(appearance.copy(pagerInterceptionMode = it)) },
                            )
                            PageScalePreference(
                                scale = appearance.uiScale,
                                onScaleChange = { onUpdateAppearance(appearance.copy(uiScale = it)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NavigationBarSettingsPage(
    appearance: Appearance,
    navItems: List<Pair<String, ImageVector>>,
    dark: Boolean,
    onUpdateAppearance: (Appearance) -> Unit,
    onBack: () -> Unit,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()
    var previewIndex by remember { mutableIntStateOf(0) }
    val useLiquidPreview = appearance.floatingNavBar && appearance.floatingNavBarStyle == 2 && blurActive
    val previewBackdrop = if (blurActive && !useLiquidPreview) {
        rememberLayerBackdrop(backgroundColor = pageBackground)
    } else null
    val previewLiquidBackdrop = if (blurActive && useLiquidPreview) {
        rememberLiquidLayerBackdrop {
            drawRect(pageBackground)
            drawContent()
        }
    } else null

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("settings.navigation"),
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
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = AppCardRadius,
                        insideMargin = PaddingValues(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(148.dp)
                                .squircleSurface(MiuixTheme.colorScheme.surfaceContainerHigh, 16.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .then(
                                        when {
                                            previewBackdrop != null -> Modifier.layerBackdrop(previewBackdrop)
                                            previewLiquidBackdrop != null -> Modifier.liquidLayerBackdrop(previewLiquidBackdrop)
                                            else -> Modifier
                                        },
                                    ),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(bottom = if (appearance.floatingNavBar) 12.dp else 0.dp),
                            ) {
                                StarroadNavigationBar(
                                    items = navItems,
                                    selectedIndex = previewIndex,
                                    onSelect = { previewIndex = it },
                                    floating = appearance.floatingNavBar,
                                    style = if (blurActive) appearance.floatingNavBarStyle else 0,
                                    selectedColor = MiuixTheme.colorScheme.primary,
                                    background = MiuixTheme.colorScheme.surface,
                                    backdrop = previewBackdrop,
                                    liquidBackdrop = previewLiquidBackdrop,
                                    isDark = dark,
                                    liquidBarBlurRadiusPx = appearance.liquidBarBlurRadius.toFloat(),
                                    defaultWindowInsetsPadding = false,
                                    modifier = Modifier.lockBarGestures { },
                                )
                            }
                        }
                    }

                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        SwitchPreference(
                            title = tr("settings.floating_bar_enabled"),
                            modifier = Modifier.preferenceFlashTarget("nav.floating_bar"),
                            summary = tr("settings.floating_bar_summary"),
                            checked = appearance.floatingNavBar,
                            onCheckedChange = { onUpdateAppearance(appearance.copy(floatingNavBar = it)) },
                        )
                        AnimatedVisibility(visible = appearance.floatingNavBar) {
                            Column {
                                val styleItems = if (blurActive) {
                                    listOf(
                                        tr("theme.nav_style_miuix"),
                                        tr("theme.nav_style_glass"),
                                        tr("theme.nav_style_liquid_glass"),
                                    )
                                } else {
                                    listOf(tr("theme.nav_style_miuix"))
                                }
                                AppDropdownPreference(
                                    title = tr("settings.floating_bar_style"),
                                    modifier = Modifier.preferenceFlashTarget("nav.floating_style"),
                                    summary = if (!blurActive) tr("theme.nav_style_blur_hint") else null,
                                    items = styleItems,
                                    selectedIndex = if (blurActive) appearance.floatingNavBarStyle.coerceIn(0, 2) else 0,
                                    onSelectedIndexChange = { idx ->
                                        onUpdateAppearance(appearance.copy(floatingNavBarStyle = idx))
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CustomHomeSettingsPage(
    currentBook: BookEntity?,
    configMap: Map<String, String>,
    displaySettings: DisplaySettings,
    masterRepo: MasterDataRepository,
    onUpdateDisplay: (DisplaySettings) -> Unit,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()
    val home = displaySettings.home

    val coverPicker = rememberCoverCropPicker { uri ->
        val book = currentBook
        if (book != null) {
            scope.launch {
                val savedPath = copyCoverToPrivateStorage(context, uri, book.id)
                if (savedPath != null) {
                    masterRepo.setBookCoverPath(book.id, savedPath)
                    onShowNotice(tr("common.saved"))
                }
            }
        }
    }

    val allMetrics = remember { HomeMetric.entries }
    val metricLabels = allMetrics.map { tr(it.labelKey) }
    val countOptions = listOf(4, 5, 6)
    val countLabels = countOptions.map { it.toString() }
    val pullOptions = listOf(
        tr("custom_home.pull_refresh"),
        tr("custom_home.pull_backup"),
        tr("custom_home.pull_auto_backup"),
        tr("custom_home.pull_create"),
        tr("custom_home.pull_detail_list"),
    )
    val hasCover = currentBook?.let { !configMap[MasterDataRules.bookCoverConfigKey(it.id)].isNullOrBlank() } == true

    fun updateHome(block: com.kelsuita.starroad.data.HomeCustomConfig.() -> com.kelsuita.starroad.data.HomeCustomConfig) {
        onUpdateDisplay(displaySettings.copy(home = home.block()))
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("custom_home.title"),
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
                    CardSection(tr("custom_home.section_cover")) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            ArrowPreference(
                                title = tr("book.manage.cover_pick"),
                                modifier = Modifier.preferenceFlashTarget("custom_home.cover"),
                                onClick = { coverPicker.launch("image/*") },
                            )
                            AnimatedVisibility(
                                visible = hasCover,
                                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                            ) {
                                ArrowPreference(
                                    title = tr("book.manage.cover_clear"),
                                    onClick = {
                                        scope.launch {
                                            val book = currentBook ?: return@launch
                                            masterRepo.setBookCoverPath(book.id, null)
                                            onShowNotice(tr("common.saved"))
                                        }
                                    },
                                )
                            }
                            AppDropdownPreference(
                                title = tr("custom_home.cover_text"),
                                items = listOf(tr("custom_home.cover_text_light"), tr("custom_home.cover_text_dark")),
                                selectedIndex = if (home.coverTextDark) 1 else 0,
                                onSelectedIndexChange = { idx -> updateHome { copy(coverTextDark = idx == 1) } },
                            )
                            SwitchPreference(
                                title = tr("custom_home.cover_click_book"),
                                checked = home.coverClickToBook,
                                onCheckedChange = { updateHome { copy(coverClickToBook = it) } },
                            )
                        }
                    }

                    CardSection(tr("custom_home.section_metrics")) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            AppDropdownPreference(
                                title = tr("custom_home.metric_1"),
                                modifier = Modifier.preferenceFlashTarget("custom_home.metrics"),
                                items = metricLabels,
                                selectedIndex = allMetrics.indexOfFirst { it.id == home.metric1Id }.coerceAtLeast(0),
                                onSelectedIndexChange = { idx -> updateHome { copy(metric1Id = allMetrics[idx].id) } },
                            )
                            AppDropdownPreference(
                                title = tr("custom_home.metric_2"),
                                items = metricLabels,
                                selectedIndex = allMetrics.indexOfFirst { it.id == home.metric2Id }.coerceAtLeast(0),
                                onSelectedIndexChange = { idx -> updateHome { copy(metric2Id = allMetrics[idx].id) } },
                            )
                            AppDropdownPreference(
                                title = tr("custom_home.metric_3"),
                                items = metricLabels,
                                selectedIndex = allMetrics.indexOfFirst { it.id == home.metric3Id }.coerceAtLeast(0),
                                onSelectedIndexChange = { idx -> updateHome { copy(metric3Id = allMetrics[idx].id) } },
                            )
                        }
                    }

                    CardSection(tr("custom_home.section_behavior")) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SwitchPreference(
                                title = tr("custom_home.eta_book_picker"),
                                checked = home.etaBookPicker,
                                onCheckedChange = { updateHome { copy(etaBookPicker = it) } },
                            )
                            MiuixExpandableContent(expanded = home.etaBookPicker) {
                                SwitchPreference(
                                    title = tr("custom_home.eta_large_title"),
                                    checked = home.etaLargeTitle,
                                    onCheckedChange = { updateHome { copy(etaLargeTitle = it) } },
                                )
                            }
                            AppDropdownPreference(
                                title = tr("custom_home.recent_count"),
                                items = countLabels,
                                selectedIndex = countOptions.indexOf(home.recentCount).coerceAtLeast(0),
                                onSelectedIndexChange = { idx -> updateHome { copy(recentCount = countOptions[idx]) } },
                            )
                            AppDropdownPreference(
                                title = tr("custom_home.pull_action"),
                                items = pullOptions,
                                selectedIndex = home.pullRefreshAction.coerceIn(0, pullOptions.lastIndex),
                                onSelectedIndexChange = { idx -> updateHome { copy(pullRefreshAction = idx) } },
                            )
                            SwitchPreference(
                                title = tr("custom_home.show_budget_card"),
                                modifier = Modifier.preferenceFlashTarget("custom_home.budget_card"),
                                checked = home.showBudgetCard,
                                onCheckedChange = { updateHome { copy(showBudgetCard = it) } },
                            )
                            SwitchPreference(
                                title = tr("custom_home.show_quick_entry"),
                                checked = home.showQuickEntry,
                                onCheckedChange = { updateHome { copy(showQuickEntry = it) } },
                            )
                            AnimatedVisibility(
                                visible = home.showQuickEntry,
                                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    HomeQuickEntryIds.all.forEach { entryId ->
                                        val selected = entryId in home.quickEntries
                                        val label = when (entryId) {
                                            HomeQuickEntryIds.BUDGET -> tr("home.quick.budget")
                                            HomeQuickEntryIds.TEMPLATE -> tr("home.quick.template")
                                            HomeQuickEntryIds.CYCLE -> tr("home.quick.cycle")
                                            HomeQuickEntryIds.REIMBURSE -> tr("home.quick.reimburse")
                                            HomeQuickEntryIds.PRE -> tr("home.quick.pre")
                                            HomeQuickEntryIds.DRAFT -> tr("home.quick.draft")
                                            HomeQuickEntryIds.SHOP -> tr("home.quick.shop")
                                            HomeQuickEntryIds.SEARCH -> tr("home.quick.search")
                                            HomeQuickEntryIds.CALENDAR -> tr("home.quick.calendar")
                                            HomeQuickEntryIds.DETAIL_LIST -> tr("home.quick.detail_list")
                                            HomeQuickEntryIds.ACCOUNT_CHART -> tr("home.quick.account_chart")
                                            HomeQuickEntryIds.BACKUP -> tr("home.quick.backup")
                                            HomeQuickEntryIds.ADD_DETAIL -> tr("home.quick.add_detail")
                                            HomeQuickEntryIds.RECYCLE -> tr("home.quick.recycle")
                                            HomeQuickEntryIds.SETTINGS -> tr("home.quick.settings")
                                            else -> tr("home.quick.calendar")
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(
                                                    if (selected) selectedContainerColor()
                                                    else MiuixTheme.colorScheme.surfaceContainerHigh,
                                                )
                                                .clickable {
                                                    val next = if (selected) {
                                                        home.quickEntries.filterNot { it == entryId }
                                                    } else {
                                                        home.quickEntries + entryId
                                                    }
                                                    if (next.isNotEmpty()) updateHome { copy(quickEntries = next) }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                text = label,
                                                style = MiuixTheme.textStyles.footnote1,
                                                color = if (selected) selectedContentColor() else MiuixTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                            SwitchPreference(
                                title = tr("custom_home.show_expense_chart"),
                                checked = home.showExpenseChart,
                                onCheckedChange = { updateHome { copy(showExpenseChart = it) } },
                            )
                            SwitchPreference(
                                title = tr("custom_home.show_income_chart"),
                                checked = home.showIncomeChart,
                                onCheckedChange = { updateHome { copy(showIncomeChart = it) } },
                            )
                            SwitchPreference(
                                title = tr("custom_home.show_compare_chart"),
                                checked = home.showCompareChart,
                                onCheckedChange = { updateHome { copy(showCompareChart = it) } },
                            )
                            SwitchPreference(
                                title = tr("custom_home.show_report_summary"),
                                checked = home.showReportSummary,
                                onCheckedChange = { updateHome { copy(showReportSummary = it) } },
                            )
                        }
                    }

                    val order = remember(home.moduleOrder) {
                        (home.moduleOrder.filter { it in HomeModuleIds.activeModules } + HomeModuleIds.activeModules).distinct()
                    }
                    CardSection(tr("custom_home.section_module_order")) {
                        DragReorderCard(
                            items = order,
                            itemKey = { it },
                            onReorder = { next -> updateHome { copy(moduleOrder = next) } },
                        ) { id, _ ->
                            val moduleEnabled = when (id) {
                                HomeModuleIds.QUICK_ENTRY -> home.showQuickEntry
                                HomeModuleIds.BUDGET -> home.showBudgetCard
                                HomeModuleIds.EXPENSE_CHART -> home.showExpenseChart
                                HomeModuleIds.INCOME_CHART -> home.showIncomeChart
                                HomeModuleIds.COMPARE_CHART -> home.showCompareChart
                                HomeModuleIds.REPORT_SUMMARY -> home.showReportSummary
                                else -> true
                            }
                            BasicComponent(
                                title = homeModuleLabel(id),
                                startAction = {
                                    Icon(
                                        imageVector = iconDragHandle,
                                        contentDescription = null,
                                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.padding(end = 6.dp).size(18.dp),
                                    )
                                },
                                endActions = {
                                    if (!moduleEnabled) {
                                        Text(
                                            text = tr("custom_home.mod_state_off"),
                                            style = MiuixTheme.textStyles.footnote1,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun homeModuleLabel(id: String): String = when (id) {
    HomeModuleIds.DETAIL_LIST -> tr("custom_home.mod_detail_list")
    HomeModuleIds.BUDGET -> tr("custom_home.mod_budget")
    HomeModuleIds.QUICK_ENTRY -> tr("custom_home.mod_quick_entry")
    HomeModuleIds.EXPENSE_CHART -> tr("custom_home.mod_expense_chart")
    HomeModuleIds.INCOME_CHART -> tr("custom_home.mod_income_chart")
    HomeModuleIds.COMPARE_CHART -> tr("custom_home.mod_compare_chart")
    HomeModuleIds.REPORT_SUMMARY -> tr("custom_home.mod_report_summary")
    HomeModuleIds.TODAY_CALENDAR -> tr("custom_home.mod_today_calendar")
    HomeModuleIds.OTHER -> tr("custom_home.mod_other")
    else -> id
}

@Composable
internal fun DetailListStylePage(
    displaySettings: DisplaySettings,
    onUpdateDisplay: (DisplaySettings) -> Unit,
    onBack: () -> Unit,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()
    val style = displaySettings.dataDisplay.detailStyle
    val features = displaySettings.features

    fun updateStyle(block: com.kelsuita.starroad.data.DetailListStyleConfig.() -> com.kelsuita.starroad.data.DetailListStyleConfig) {
        onUpdateDisplay(
            displaySettings.copy(
                dataDisplay = displaySettings.dataDisplay.copy(detailStyle = style.block()),
            ),
        )
    }

    val previewDetail = remember(features.tag, features.member, features.shop, Languages.current) {
        DetailEntity(
            bookId = 1L,
            timeMs = System.currentTimeMillis(),
            detailType = 0,
            amountCents = 123456L,
            bigTypeName = tr("detail_style.preview_big_category"),
            smallTypeName = tr("detail_style.preview_title"),
            remark = tr("detail_style.preview_remark"),
            tagName = if (features.tag) tr("detail_style.preview_tag") else null,
            shopId = if (features.shop) 1L else 0L,
            shopName = if (features.shop) tr("detail_style.preview_shop") else null,
            memberAmount = if (features.member) """{"data":[{"memberId":1,"amount":1234.56}]}""" else null,
            img = "preview_bill.jpg",
        )
    }
    val previewMemberNames = remember(features.member, Languages.current) {
        if (features.member) mapOf(1L to tr("detail_style.preview_member")) else emptyMap()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("detail_style.title"),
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
                LazyColumn(
                    state = scrollController.listState,
                    overscrollEffect = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp + navBarBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "detail_style_preview") {
                        Card(
                            Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(0.dp),
                            showDividers = false,
                        ) {
                            DetailListRow(
                                detail = previewDetail,
                                accountName = tr("detail_style.preview_account"),
                                memberNames = previewMemberNames,
                                currencyCode = "CNY",
                                amountsHidden = false,
                                dataDisplay = displaySettings.dataDisplay,
                                showUnreconciledDot = style.showCheckState,
                                showDateInRow = true,
                                onClick = {},
                            )
                        }
                    }

                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SwitchPreference(title = tr("detail_style.check_state"), checked = style.showCheckState, onCheckedChange = { updateStyle { copy(showCheckState = it) } })
                            SwitchPreference(title = tr("detail_style.account"), checked = style.showAccount, onCheckedChange = { updateStyle { copy(showAccount = it) } })
                            SwitchPreference(title = tr("detail_style.remark"), checked = style.showRemark, onCheckedChange = { updateStyle { copy(showRemark = it) } })
                            SwitchPreference(title = tr("detail_style.remark_single_line"), checked = style.remarkSingleLine, onCheckedChange = { updateStyle { copy(remarkSingleLine = it) } })
                            if (features.tag) {
                                SwitchPreference(title = tr("detail_style.tag"), checked = style.showTag, onCheckedChange = { updateStyle { copy(showTag = it) } })
                            }
                            SwitchPreference(title = tr("detail_style.thousand_sep"), checked = style.useThousandSeparator, onCheckedChange = { updateStyle { copy(useThousandSeparator = it) } })
                            SwitchPreference(
                                title = tr("detail_style.big_category"),
                                modifier = Modifier.preferenceFlashTarget("detail_style.big_category"),
                                checked = style.showBigCategory,
                                onCheckedChange = { updateStyle { copy(showBigCategory = it) } },
                            )
                            if (features.member) {
                                SwitchPreference(title = tr("detail_style.member"), checked = style.showMember, onCheckedChange = { updateStyle { copy(showMember = it) } })
                            }
                            if (features.shop) {
                                SwitchPreference(title = tr("detail_style.shop"), checked = style.showShop, onCheckedChange = { updateStyle { copy(showShop = it) } })
                            }
                            SwitchPreference(title = tr("detail_style.image"), checked = style.showImage, onCheckedChange = { updateStyle { copy(showImage = it) } })
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DividerSettingsPage(
    displaySettings: DisplaySettings,
    onUpdateDisplay: (DisplaySettings) -> Unit,
    onBack: () -> Unit,
) {
    val dividers = displaySettings.dataDisplay.dividers

    fun updateDividers(block: com.kelsuita.starroad.data.DividerConfig.() -> com.kelsuita.starroad.data.DividerConfig) {
        onUpdateDisplay(
            displaySettings.copy(
                dataDisplay = displaySettings.dataDisplay.copy(dividers = dividers.block()),
            ),
        )
    }

    SettingsScaffold(
        title = tr("divider_settings.title"),
        onBack = onBack,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = AppCardRadius,
            insideMargin = PaddingValues(0.dp),
        ) {
            SwitchPreference(
                title = tr("divider_settings.show"),
                modifier = Modifier.preferenceFlashTarget("divider_settings.show"),
                summary = tr("divider_settings.show_summary"),
                checked = dividers.enabled,
                onCheckedChange = { updateDividers { copy(enabled = it) } },
            )
            AnimatedVisibility(
                visible = dividers.enabled,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                OptionDividerColumn {
                    SwitchPreference(
                        title = tr("divider_settings.detail"),
                        modifier = Modifier.preferenceFlashTarget("divider_settings.detail"),
                        checked = dividers.detailDividers,
                        onCheckedChange = { updateDividers { copy(detailDividers = it) } },
                    )
                    SwitchPreference(
                        title = tr("divider_settings.budget"),
                        modifier = Modifier.preferenceFlashTarget("divider_settings.budget"),
                        checked = dividers.budgetDividers,
                        onCheckedChange = { updateDividers { copy(budgetDividers = it) } },
                    )
                    SwitchPreference(
                        title = tr("divider_settings.account"),
                        modifier = Modifier.preferenceFlashTarget("divider_settings.account"),
                        checked = dividers.accountDividers,
                        onCheckedChange = { updateDividers { copy(accountDividers = it) } },
                    )
                    SwitchPreference(
                        title = tr("divider_settings.report"),
                        modifier = Modifier.preferenceFlashTarget("divider_settings.report"),
                        checked = dividers.reportDividers,
                        onCheckedChange = { updateDividers { copy(reportDividers = it) } },
                    )
                    SwitchPreference(
                        title = tr("divider_settings.other_options"),
                        modifier = Modifier.preferenceFlashTarget("divider_settings.other_options"),
                        summary = tr("divider_settings.other_options_summary"),
                        checked = dividers.otherOptionDividers,
                        onCheckedChange = { updateDividers { copy(otherOptionDividers = it) } },
                    )
                    SwitchPreference(
                        title = tr("divider_settings.full_width"),
                        modifier = Modifier.preferenceFlashTarget("divider_settings.full_width"),
                        summary = tr("divider_settings.full_width_summary"),
                        checked = dividers.fullWidth,
                        onCheckedChange = { updateDividers { copy(fullWidth = it) } },
                    )
                }
            }
        }
    }
}

@Composable
internal fun FeatureSwitchesPage(
    displaySettings: DisplaySettings,
    onUpdateDisplay: (DisplaySettings) -> Unit,
    onBack: () -> Unit,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()
    val features = displaySettings.features

    fun update(block: com.kelsuita.starroad.data.FeatureSwitches.() -> com.kelsuita.starroad.data.FeatureSwitches) {
        onUpdateDisplay(displaySettings.copy(features = features.block()))
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("features.title"),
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
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        SwitchPreference(
                            title = tr("features.tag"),
                            modifier = Modifier.preferenceFlashTarget("features.tag"),
                            checked = features.tag,
                            onCheckedChange = { update { copy(tag = it) } },
                        )
                        SwitchPreference(
                            title = tr("features.member"),
                            modifier = Modifier.preferenceFlashTarget("features.member"),
                            checked = features.member,
                            onCheckedChange = { update { copy(member = it) } },
                        )
                        SwitchPreference(
                            title = tr("features.shop"),
                            modifier = Modifier.preferenceFlashTarget("features.shop"),
                            checked = features.shop,
                            onCheckedChange = { update { copy(shop = it) } },
                        )
                        SwitchPreference(
                            title = tr("features.multi_book"),
                            checked = features.multiBook,
                            onCheckedChange = { update { copy(multiBook = it) } },
                        )
                        SwitchPreference(
                            title = tr("features.multi_currency"),
                            modifier = Modifier.preferenceFlashTarget("features.multi_currency"),
                            checked = features.multiCurrency,
                            onCheckedChange = { update { copy(multiCurrency = it) } },
                        )
                        SwitchPreference(
                            title = tr("features.expense_discount"),
                            checked = features.expenseDiscount,
                            onCheckedChange = { update { copy(expenseDiscount = it) } },
                        )
                        SwitchPreference(
                            title = tr("features.income_big_category"),
                            checked = features.incomeBigCategory,
                            onCheckedChange = { update { copy(incomeBigCategory = it) } },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DeveloperOptionsPage(
    developerMode: Boolean,
    appearance: Appearance,
    onUpdateAppearance: (Appearance) -> Unit,
    onDeveloperModeChange: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()
    val liquidEnabled = blurActive && appearance.floatingNavBar && appearance.floatingNavBarStyle == 2

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("settings.developer_options"),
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
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        SwitchPreference(
                            title = tr("settings.developer_options"),
                            modifier = Modifier.preferenceFlashTarget("settings.developer"),
                            summary = tr("settings.developer_options_summary"),
                            checked = developerMode,
                            onCheckedChange = onDeveloperModeChange,
                        )
                    }
                    AnimatedVisibility(
                        visible = developerMode,
                        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
                    ) {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CardSection(tr("settings.developer_interface")) {
                                LiquidBarBlurPreference(
                                    enabled = liquidEnabled,
                                    radius = appearance.liquidBarBlurRadius,
                                    onRadiusChange = { r -> onUpdateAppearance(appearance.copy(liquidBarBlurRadius = r)) },
                                    onRadiusChangeFinished = { },
                                )
                            }
                            CardSection(tr("settings.developer_more_info")) {
                                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                    BasicComponent(
                                        title = tr("settings.developer_branch"),
                                        endActions = {
                                            Text(
                                                BuildConfig.BUILD_CHANNEL,
                                                style = MiuixTheme.textStyles.body2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        },
                                    )
                                    BasicComponent(
                                        title = tr("settings.developer_commit"),
                                        endActions = {
                                            Text(
                                                BuildConfig.BUILD_COMMIT,
                                                style = MiuixTheme.textStyles.body2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        },
                                    )
                                    BasicComponent(
                                        title = tr("settings.developer_build_time"),
                                        endActions = {
                                            Text(
                                                BuildConfig.BUILD_TIME,
                                                style = MiuixTheme.textStyles.body2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        },
                                    )
                                    BasicComponent(
                                        title = tr("settings.developer_version_code"),
                                        endActions = {
                                            Text(
                                                BuildConfig.VERSION_CODE.toString(),
                                                style = MiuixTheme.textStyles.body2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
