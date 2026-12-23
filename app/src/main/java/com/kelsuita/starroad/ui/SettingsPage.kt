package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.BuildConfig
import com.kelsuita.starroad.StarroadRoute
import com.kelsuita.starroad.data.FeatureSwitches
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.SettingsSearchEngine
import com.kelsuita.starroad.domain.SettingsSearchEntry
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * Shared 5-card settings directory used by both single-pane [SettingsPage]
 * and wide-screen dual-pane [TabletSettingsScreen] so grouping & visibility never diverge.
 */
internal fun LazyListScope.settingsDirectoryItems(
    currentBookName: String,
    developerMode: Boolean,
    selectedRoot: StarroadRoute? = null,
    onSelectRoot: (StarroadRoute) -> Unit,
) {
    item(key = "card_book") {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
            SettingsEntryRow(
                title = tr("settings.book_data"),
                icon = { SettingsEntryIcon(SettingsAccents.Blue, iconBook) },
                endText = currentBookName,
                selected = selectedRoot == StarroadRoute.BookData,
                onClick = { onSelectRoot(StarroadRoute.BookData) },
            )
        }
    }
    item(key = "card_core") {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
            SettingsEntryRow(
                title = tr("settings.theme"),
                icon = { SettingsEntryIcon(SettingsAccents.Purple, iconTheme) },
                selected = selectedRoot == StarroadRoute.ThemeSettings,
                onClick = { onSelectRoot(StarroadRoute.ThemeSettings) },
            )
            SettingsEntryRow(
                title = tr("settings.accounting"),
                icon = { SettingsEntryIcon(SettingsAccents.Orange, iconAccounting) },
                selected = selectedRoot == StarroadRoute.AccountingSettings,
                onClick = { onSelectRoot(StarroadRoute.AccountingSettings) },
            )
            SettingsEntryRow(
                title = tr("settings.chart"),
                icon = { SettingsEntryIcon(SettingsAccents.Blue, iconChart) },
                selected = selectedRoot == StarroadRoute.ChartSettings,
                onClick = { onSelectRoot(StarroadRoute.ChartSettings) },
            )
            SettingsEntryRow(
                title = tr("settings.notifications"),
                icon = { SettingsEntryIcon(SettingsAccents.Red, iconNotifications) },
                selected = selectedRoot == StarroadRoute.Notifications,
                onClick = { onSelectRoot(StarroadRoute.Notifications) },
            )
        }
    }
    item(key = "card_security") {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
            SettingsEntryRow(
                title = tr("settings.security"),
                icon = { SettingsEntryIcon(SettingsAccents.Green, iconSecurity) },
                selected = selectedRoot == StarroadRoute.AppLock,
                onClick = { onSelectRoot(StarroadRoute.AppLock) },
            )
            SettingsEntryRow(
                title = tr("settings.extension"),
                icon = { SettingsEntryIcon(SettingsAccents.Teal, iconExtension) },
                selected = selectedRoot == StarroadRoute.Extension,
                onClick = { onSelectRoot(StarroadRoute.Extension) },
            )
        }
    }
    item(key = "card_data") {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
            SettingsEntryRow(
                title = tr("settings.backup"),
                icon = { SettingsEntryIcon(SettingsAccents.Blue, iconBackupData) },
                selected = selectedRoot == StarroadRoute.Backup,
                onClick = { onSelectRoot(StarroadRoute.Backup) },
            )
            SettingsEntryRow(
                title = tr("settings.recycle"),
                icon = { SettingsEntryIcon(SettingsAccents.Orange, iconDelete) },
                selected = selectedRoot == StarroadRoute.RecycleBin,
                onClick = { onSelectRoot(StarroadRoute.RecycleBin) },
            )
        }
    }
    item(key = "card_about") {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
            SettingsEntryRow(
                title = tr("settings.about"),
                summary = tr("settings.about_summary", BuildConfig.VERSION_NAME),
                icon = { SettingsEntryIcon(SettingsAccents.Gray, iconAbout) },
                selected = selectedRoot == StarroadRoute.About,
                onClick = { onSelectRoot(StarroadRoute.About) },
            )
            if (developerMode) {
                SettingsEntryRow(
                    title = tr("settings.developer_options"),
                    modifier = Modifier.preferenceFlashTarget("settings.developer"),
                    icon = { SettingsEntryIcon(SettingsAccents.Teal, iconExtension) },
                    selected = selectedRoot == StarroadRoute.DeveloperOptions,
                    onClick = { onSelectRoot(StarroadRoute.DeveloperOptions) },
                )
            }
        }
    }
}

/**
 * Full-screen settings search powered by Miuix [GlassSearchOverlay] (§5.6).
 * Kept composed outside any recorded `layerBackdrop` so backdrop sampling and exit animations stay clean.
 */
@Composable
internal fun SettingsSearchOverlay(
    expanded: Boolean,
    onDismiss: () -> Unit,
    entries: List<SettingsSearchEntry<StarroadRoute>>,
    quickEntries: List<SettingsSearchEntry<StarroadRoute>>,
    blurActive: Boolean,
    onSelect: (SettingsSearchEntry<StarroadRoute>) -> Unit,
) {
    val resultListState = rememberLazyListState()
    val searchScrollBehavior = MiuixScrollBehavior()
    val scrollOffsetProvider = remember(resultListState) {
        {
            if (resultListState.firstVisibleItemIndex > 0) 1000f
            else resultListState.firstVisibleItemScrollOffset.toFloat()
        }
    }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val layoutDirection = LocalLayoutDirection.current
    val cutout = WindowInsets.displayCutout.asPaddingValues()
    val sideStart = maxOf(16.dp, cutout.calculateStartPadding(layoutDirection))
    val sideEnd = maxOf(16.dp, cutout.calculateEndPadding(layoutDirection))
    val headerReserve = statusTop +
        GlassSearchOverlayDefaults.BarHeight +
        GlassSearchOverlayDefaults.VerticalPadding * 2 +
        8.dp

    GlassSearchOverlay(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.fillMaxSize(),
        scrollMaterialThreshold = GlassSearchOverlayDefaults.VerticalPadding + 8.dp,
        label = tr("settings.search_hint"),
        scrollOffset = scrollOffsetProvider,
        blurEnabled = blurActive,
        searchIcon = iconSearch,
        closeIcon = iconClose,
    ) { query ->
        val trimmed = query.trim()
        val matches = remember(trimmed, entries) {
            SettingsSearchEngine.filter(entries, trimmed)
        }
        CenteredContentBox(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = resultListState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(searchScrollBehavior))
                    .nestedScroll(searchScrollBehavior.nestedScrollConnection)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(
                    start = sideStart,
                    end = sideEnd,
                    top = headerReserve,
                    bottom = navBottom + 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (trimmed.isEmpty()) {
                    item(key = "quick_title") {
                        SmallTitle(
                            text = tr("settings.search_quick_title"),
                            insideMargin = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                    item(key = "quick_card") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            quickEntries.forEachIndexed { idx, entry ->
                                ArrowPreference(
                                    title = entry.title,
                                    summary = entry.subtitle,
                                    onClick = { onSelect(entry) },
                                )
                                if (idx < quickEntries.lastIndex) {
                                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                }
                            }
                        }
                    }
                    item(key = "empty_hint") {
                        Text(
                            text = tr("settings.search_empty_hint"),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                    }
                } else if (matches.isEmpty()) {
                    item(key = "no_results") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                        ) {
                            BasicComponent(
                                title = tr("settings.search_no_results"),
                                summary = tr("settings.search_empty_hint"),
                            )
                        }
                    }
                } else {
                    item(key = "results_card") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            matches.forEachIndexed { idx, entry ->
                                ArrowPreference(
                                    title = entry.title,
                                    summary = entry.subtitle,
                                    onClick = { onSelect(entry) },
                                )
                                if (idx < matches.lastIndex) {
                                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Single-pane Settings root directory strictly following §5.6 (5 Cards, no group titles,
 * with top-bar search button expanding [SettingsSearchOverlay]).
 */
@Composable
internal fun SettingsPage(
    currentBookName: String,
    developerMode: Boolean,
    features: FeatureSwitches,
    searchExpanded: Boolean,
    onSearchExpandedChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onOpenRoute: (StarroadRoute) -> Unit,
    onSelectSearchEntry: (SettingsSearchEntry<StarroadRoute>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val isScrolled = listState.canScrollBackward

    val searchEntries = remember(developerMode, features) {
        buildSettingsSearchIndex(developerMode, features)
    }
    val quickEntries = remember(developerMode) {
        buildSettingsQuickJumpEntries(developerMode)
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = pageBackground,
            topBar = {
                StarroadTopAppBar(
                    title = tr("settings.title"),
                    expandable = true,
                    glass = blurActive,
                    pageBackground = pageBackground,
                    backdrop = pageBackdrop,
                    isContentScrolled = isScrolled,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        TopBarIconButton(
                            onClick = onBack,
                            icon = iconBack,
                            contentDescription = tr("common.back"),
                        )
                    },
                    actions = {
                        TopBarIconButton(
                            onClick = { onSearchExpandedChange(true) },
                            icon = iconSearch,
                            contentDescription = tr("settings.search_hint"),
                        )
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
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .scrollEndHaptic()
                            .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollBehavior))
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = innerPadding.calculateTopPadding() + 8.dp,
                            bottom = 24.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        settingsDirectoryItems(
                            currentBookName = currentBookName,
                            developerMode = developerMode,
                            selectedRoot = null,
                            onSelectRoot = onOpenRoute,
                        )
                    }
                }
            }
        }

        SettingsSearchOverlay(
            expanded = searchExpanded,
            onDismiss = { onSearchExpandedChange(false) },
            entries = searchEntries,
            quickEntries = quickEntries,
            blurActive = blurActive,
            onSelect = { entry ->
                onSearchExpandedChange(false)
                onSelectSearchEntry(entry)
            },
        )
    }
}
