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
import com.kelsuita.starroad.PredictiveBack
import com.kelsuita.starroad.data.Appearance
import com.kelsuita.starroad.data.DisplaySettings
import com.kelsuita.starroad.data.HomeModuleIds
import com.kelsuita.starroad.data.KEY_COLOR_LABELS
import com.kelsuita.starroad.data.Spec2025SupportedPaletteStyles
import com.kelsuita.starroad.data.db.BookEntity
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
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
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
    onOpenNavBar: () -> Unit,
    onOpenCustomHome: () -> Unit,
    onOpenDetailStyle: () -> Unit,
    onOpenFeatureSwitches: () -> Unit,
) {
    val activity = LocalActivity.current
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()
    val predictiveBackAvailable = Build.VERSION.SDK_INT >= 33
    val blurCapable = Build.VERSION.SDK_INT >= 33

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("settings.theme"),
                expandable = false,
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
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp,
                    ),
                ) {
                    ThemeModePicker(
                        dark = dark,
                        followSystem = appearance.themeMode == 0,
                        wide = wideLayout,
                        onSelectMode = { mode -> onUpdateAppearance(appearance.copy(themeMode = mode)) },
                    )

                    SmallTitle(tr("theme.section_appearance"))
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
                            Column {
                                val effectiveKeyColor = appearance.withMonet(appearance.monetEnabled, monetAvailable).keyColorIndex
                                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                AppDropdownPreference(
                                    title = tr("theme.key_color"),
                                    items = (if (monetAvailable) listOf(tr("theme.palette_default")) else emptyList()) +
                                        KEY_COLOR_LABELS.map { tr(it) },
                                    selectedIndex = (effectiveKeyColor - if (monetAvailable) 0 else 1).coerceAtLeast(0),
                                    onSelectedIndexChange = { idx ->
                                        val mapped = if (monetAvailable) idx else idx + 1
                                        onUpdateAppearance(appearance.copy(keyColorIndex = mapped))
                                    },
                                )
                                AnimatedVisibility(
                                    visible = effectiveKeyColor != 0,
                                    enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                                    exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
                                ) {
                                    Column {
                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                        AppDropdownPreference(
                                            title = tr("theme.palette_style"),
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
                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                        AppDropdownPreference(
                                            title = tr("theme.color_spec"),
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
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("theme.pure_black"),
                            modifier = Modifier.preferenceFlashTarget("theme.pure_black"),
                            summary = tr("theme.pure_black_summary"),
                            checked = appearance.pureBlackBackground,
                            onCheckedChange = { onUpdateAppearance(appearance.copy(pureBlackBackground = it)) },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("theme.blur"),
                            modifier = Modifier.preferenceFlashTarget("theme.blur"),
                            summary = if (blurCapable) tr("theme.blur_summary") else tr("theme.needs_android13"),
                            enabled = blurCapable,
                            checked = blurCapable && appearance.blurEnabled,
                            onCheckedChange = { onUpdateAppearance(appearance.copy(blurEnabled = it)) },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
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

                    SmallTitle(tr("settings.interaction"))
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        ArrowPreference(
                            title = tr("settings.navigation"),
                            modifier = Modifier.preferenceFlashTarget("settings.navigation"),
                            summary = tr("settings.navigation_summary"),
                            onClick = onOpenNavBar,
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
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
                                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                SwitchPreference(
                                    title = tr("settings.predictive_back_fix"),
                                    summary = tr("settings.predictive_back_fix_summary"),
                                    checked = appearance.predictiveBackFix,
                                    onCheckedChange = { onUpdateAppearance(appearance.copy(predictiveBackFix = it)) },
                                )
                            }
                        }
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("settings.swipe_back"),
                            modifier = Modifier.preferenceFlashTarget("settings.swipe_back"),
                            summary = tr("settings.swipe_back_summary"),
                            checked = appearance.swipeBackEnabled,
                            onCheckedChange = { onUpdateAppearance(appearance.copy(swipeBackEnabled = it)) },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        AppDropdownPreference(
                            title = tr("settings.pager_gesture"),
                            modifier = Modifier.preferenceFlashTarget("settings.pager_gesture"),
                            items = listOf(tr("settings.pager_gesture_native"), tr("settings.pager_gesture_cross_axis")),
                            selectedIndex = appearance.pagerInterceptionMode.coerceIn(0, 1),
                            onSelectedIndexChange = { onUpdateAppearance(appearance.copy(pagerInterceptionMode = it)) },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        PageScalePreference(
                            scale = appearance.uiScale,
                            onScaleChange = { onUpdateAppearance(appearance.copy(uiScale = it)) },
                        )
                    }

                    SmallTitle(tr("theme.section_home_nav"))
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        ArrowPreference(
                            title = tr("custom_home.title"),
                            modifier = Modifier.preferenceFlashTarget("custom_home.entry"),
                            onClick = onOpenCustomHome,
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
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
                    }

                    SmallTitle(tr("theme.section_data_display"))
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        ArrowPreference(
                            title = tr("detail_style.title"),
                            modifier = Modifier.preferenceFlashTarget("detail_style.entry"),
                            onClick = onOpenDetailStyle,
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("theme.hide_system_details"),
                            modifier = Modifier.preferenceFlashTarget("theme.hide_system_details"),
                            checked = displaySettings.dataDisplay.hideSystemDetails,
                            onCheckedChange = {
                                onUpdateDisplay(displaySettings.copy(dataDisplay = displaySettings.dataDisplay.copy(hideSystemDetails = it)))
                            },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("theme.show_record_time"),
                            modifier = Modifier.preferenceFlashTarget("theme.show_record_time"),
                            checked = displaySettings.dataDisplay.showRecordTime,
                            onCheckedChange = {
                                onUpdateDisplay(displaySettings.copy(dataDisplay = displaySettings.dataDisplay.copy(showRecordTime = it)))
                            },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("theme.short_date"),
                            modifier = Modifier.preferenceFlashTarget("theme.short_date"),
                            checked = displaySettings.dataDisplay.shortDate,
                            onCheckedChange = {
                                onUpdateDisplay(displaySettings.copy(dataDisplay = displaySettings.dataDisplay.copy(shortDate = it)))
                            },
                        )
                    }

                    SmallTitle(tr("theme.section_features"))
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        ArrowPreference(
                            title = tr("features.title"),
                            modifier = Modifier.preferenceFlashTarget("features.entry"),
                            onClick = onOpenFeatureSwitches,
                        )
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
                expandable = false,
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
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp,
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
                                .clip(RoundedCornerShape(16.dp))
                                .background(MiuixTheme.colorScheme.surfaceContainerHigh),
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
                                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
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

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        val book = currentBook ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val savedPath = copyCoverToPrivateStorage(context, uri, book.id)
            if (savedPath != null) {
                masterRepo.setBookCoverPath(book.id, savedPath)
                onShowNotice(tr("common.saved"))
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
                expandable = false,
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
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp,
                    ),
                ) {
                    SmallTitle(tr("custom_home.section_cover"))
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        ArrowPreference(
                            title = tr("book.manage.cover_pick"),
                            modifier = Modifier.preferenceFlashTarget("custom_home.cover"),
                            onClick = { coverPicker.launch("image/*") },
                        )
                        if (hasCover) {
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            ArrowPreference(
                                title = tr("book.manage.cover_clear"),
                                onClick = {
                                    scope.launch {
                                        masterRepo.setBookCoverPath(currentBook.id, null)
                                        onShowNotice(tr("common.saved"))
                                    }
                                },
                            )
                        }
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        AppDropdownPreference(
                            title = tr("custom_home.cover_text"),
                            items = listOf(tr("custom_home.cover_text_light"), tr("custom_home.cover_text_dark")),
                            selectedIndex = if (home.coverTextDark) 1 else 0,
                            onSelectedIndexChange = { idx -> updateHome { copy(coverTextDark = idx == 1) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("custom_home.cover_click_book"),
                            checked = home.coverClickToBook,
                            onCheckedChange = { updateHome { copy(coverClickToBook = it) } },
                        )
                    }

                    SmallTitle(tr("custom_home.section_metrics"))
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        AppDropdownPreference(
                            title = tr("custom_home.metric_1"),
                            modifier = Modifier.preferenceFlashTarget("custom_home.metrics"),
                            items = metricLabels,
                            selectedIndex = allMetrics.indexOfFirst { it.id == home.metric1Id }.coerceAtLeast(0),
                            onSelectedIndexChange = { idx -> updateHome { copy(metric1Id = allMetrics[idx].id) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        AppDropdownPreference(
                            title = tr("custom_home.metric_2"),
                            items = metricLabels,
                            selectedIndex = allMetrics.indexOfFirst { it.id == home.metric2Id }.coerceAtLeast(0),
                            onSelectedIndexChange = { idx -> updateHome { copy(metric2Id = allMetrics[idx].id) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        AppDropdownPreference(
                            title = tr("custom_home.metric_3"),
                            items = metricLabels,
                            selectedIndex = allMetrics.indexOfFirst { it.id == home.metric3Id }.coerceAtLeast(0),
                            onSelectedIndexChange = { idx -> updateHome { copy(metric3Id = allMetrics[idx].id) } },
                        )
                    }

                    SmallTitle(tr("custom_home.section_behavior"))
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        AppDropdownPreference(
                            title = tr("custom_home.recent_count"),
                            items = countLabels,
                            selectedIndex = countOptions.indexOf(home.recentCount).coerceAtLeast(0),
                            onSelectedIndexChange = { idx -> updateHome { copy(recentCount = countOptions[idx]) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        AppDropdownPreference(
                            title = tr("custom_home.pull_action"),
                            items = pullOptions,
                            selectedIndex = home.pullRefreshAction.coerceIn(0, pullOptions.lastIndex),
                            onSelectedIndexChange = { idx -> updateHome { copy(pullRefreshAction = idx) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("custom_home.show_quick_entry"),
                            modifier = Modifier.preferenceFlashTarget("custom_home.quick_entry"),
                            checked = home.showQuickEntry,
                            onCheckedChange = { updateHome { copy(showQuickEntry = it) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("custom_home.show_budget_card"),
                            modifier = Modifier.preferenceFlashTarget("custom_home.budget_card"),
                            checked = home.showBudgetCard,
                            onCheckedChange = { updateHome { copy(showBudgetCard = it) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("custom_home.hide_budget_more"),
                            checked = home.hideBudgetMore,
                            onCheckedChange = { updateHome { copy(hideBudgetMore = it) } },
                        )
                    }

                    SmallTitle(tr("custom_home.section_module_order"))
                    val order = remember(home.moduleOrder) {
                        (home.moduleOrder + HomeModuleIds.defaultOrder).distinct()
                    }
                    DragReorderCard(
                        items = order,
                        itemKey = { it },
                        onReorder = { next -> updateHome { copy(moduleOrder = next) } },
                    ) { id, _ ->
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
                        )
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

    val previewSubParts = buildList {
        if (style.showRemark) add(tr("detail_style.preview_remark"))
        if (style.showAccount) add(tr("detail_style.preview_account"))
        if (features.tag && style.showTag) add(tr("detail_style.preview_tag"))
        if (features.member && style.showMember) add(tr("detail_style.preview_member"))
        if (features.shop && style.showShop) add(tr("detail_style.preview_shop"))
    }
    val previewTitle = if (style.showBigCategory) {
        tr("detail_style.preview_title_with_big")
    } else {
        tr("detail_style.preview_title")
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("detail_style.title"),
                expandable = false,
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
                LazyColumn(
                    state = scrollController.listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            BasicComponent(
                                title = previewTitle,
                                summary = previewSubParts.joinToString(if (style.remarkSingleLine) "\n" else " · "),
                                startAction = {
                                    Box {
                                        ColoredSymbolBadge(iconAccounting, SettingsAccents.Red, 34, 18, 10)
                                        if (style.showCheckState) {
                                            Box(
                                                Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(8.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color(0xFFFA382E)),
                                            )
                                        }
                                    }
                                },
                                endActions = {
                                    Text(
                                        text = "-" + Money.format(123456L, grouping = style.useThousandSeparator),
                                        style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                        color = expenseColor(),
                                    )
                                },
                            )
                        }
                    }

                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SwitchPreference(title = tr("detail_style.check_state"), checked = style.showCheckState, onCheckedChange = { updateStyle { copy(showCheckState = it) } })
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            SwitchPreference(title = tr("detail_style.account"), checked = style.showAccount, onCheckedChange = { updateStyle { copy(showAccount = it) } })
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            SwitchPreference(title = tr("detail_style.remark"), checked = style.showRemark, onCheckedChange = { updateStyle { copy(showRemark = it) } })
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            SwitchPreference(title = tr("detail_style.remark_single_line"), checked = style.remarkSingleLine, onCheckedChange = { updateStyle { copy(remarkSingleLine = it) } })
                            if (features.tag) {
                                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                SwitchPreference(title = tr("detail_style.tag"), checked = style.showTag, onCheckedChange = { updateStyle { copy(showTag = it) } })
                            }
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            SwitchPreference(title = tr("detail_style.thousand_sep"), checked = style.useThousandSeparator, onCheckedChange = { updateStyle { copy(useThousandSeparator = it) } })
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            SwitchPreference(
                                title = tr("detail_style.big_category"),
                                modifier = Modifier.preferenceFlashTarget("detail_style.big_category"),
                                checked = style.showBigCategory,
                                onCheckedChange = { updateStyle { copy(showBigCategory = it) } },
                            )
                            if (features.member) {
                                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                SwitchPreference(title = tr("detail_style.member"), checked = style.showMember, onCheckedChange = { updateStyle { copy(showMember = it) } })
                            }
                            if (features.shop) {
                                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                SwitchPreference(title = tr("detail_style.shop"), checked = style.showShop, onCheckedChange = { updateStyle { copy(showShop = it) } })
                            }
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            SwitchPreference(title = tr("detail_style.image"), checked = style.showImage, onCheckedChange = { updateStyle { copy(showImage = it) } })
                        }
                    }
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
                expandable = false,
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
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp,
                    ),
                ) {
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        SwitchPreference(
                            title = tr("features.tag"),
                            modifier = Modifier.preferenceFlashTarget("features.tag"),
                            checked = features.tag,
                            onCheckedChange = { update { copy(tag = it) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("features.member"),
                            modifier = Modifier.preferenceFlashTarget("features.member"),
                            checked = features.member,
                            onCheckedChange = { update { copy(member = it) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("features.shop"),
                            modifier = Modifier.preferenceFlashTarget("features.shop"),
                            checked = features.shop,
                            onCheckedChange = { update { copy(shop = it) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("features.multi_book"),
                            checked = features.multiBook,
                            onCheckedChange = { update { copy(multiBook = it) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("features.multi_currency"),
                            modifier = Modifier.preferenceFlashTarget("features.multi_currency"),
                            checked = features.multiCurrency,
                            onCheckedChange = { update { copy(multiCurrency = it) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("features.expense_discount"),
                            checked = features.expenseDiscount,
                            onCheckedChange = { update { copy(expenseDiscount = it) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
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
    appearance: Appearance,
    onUpdateAppearance: (Appearance) -> Unit,
    onDisableDeveloperMode: () -> Unit,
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
                expandable = false,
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
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    LiquidBarBlurPreference(
                        enabled = liquidEnabled,
                        radius = appearance.liquidBarBlurRadius,
                        onRadiusChange = { r -> onUpdateAppearance(appearance.copy(liquidBarBlurRadius = r)) },
                        onRadiusChangeFinished = { },
                    )
                    Button(
                        onClick = {
                            onDisableDeveloperMode()
                            onBack()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(color = MiuixTheme.colorScheme.errorContainer),
                    ) {
                        Text(tr("developer.disable"), color = MiuixTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
