package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.BuildConfig
import com.kelsuita.starroad.data.tr
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * Settings root directory strictly following §5.6 (5 Cards, no group titles, Stage 1 hides
 * Charts & Statistics until Stage 2).
 */
@Composable
internal fun SettingsPage(
    currentBookName: String,
    developerMode: Boolean = false,
    onBack: () -> Unit,
    onOpenBookData: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenAccountingSettings: () -> Unit,
    onOpenChartSettings: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenExtension: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenRecycle: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenDeveloper: () -> Unit,
    onPendingItemClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pageBackground = MiuixTheme.colorScheme.background
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val isScrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0 }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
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
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = iconBack,
                            contentDescription = tr("common.back"),
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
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
                        .overScrollVertical()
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
                    item(key = "card_book") {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SettingsEntryRow(
                                title = tr("settings.book_data"),
                                icon = { SettingsEntryIcon(SettingsAccents.Blue, iconBook) },
                                endText = currentBookName,
                                onClick = onOpenBookData,
                            )
                        }
                    }
                    item(key = "card_core") {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SettingsEntryRow(
                                title = tr("settings.theme"),
                                icon = { SettingsEntryIcon(SettingsAccents.Purple, iconTheme) },
                                onClick = onOpenTheme,
                            )
                            SettingsEntryRow(
                                title = tr("settings.accounting"),
                                icon = { SettingsEntryIcon(SettingsAccents.Orange, iconAccounting) },
                                onClick = onOpenAccountingSettings,
                            )
                            SettingsEntryRow(
                                title = tr("settings.chart"),
                                icon = { SettingsEntryIcon(SettingsAccents.Blue, iconChart) },
                                onClick = onOpenChartSettings,
                            )
                            SettingsEntryRow(
                                title = tr("settings.notifications"),
                                icon = { SettingsEntryIcon(SettingsAccents.Red, iconNotifications) },
                                onClick = onOpenNotifications,
                            )
                        }
                    }
                    item(key = "card_security") {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SettingsEntryRow(
                                title = tr("settings.security"),
                                icon = { SettingsEntryIcon(SettingsAccents.Green, iconSecurity) },
                                onClick = onOpenSecurity,
                            )
                            SettingsEntryRow(
                                title = tr("settings.extension"),
                                icon = { SettingsEntryIcon(SettingsAccents.Teal, iconExtension) },
                                onClick = onOpenExtension,
                            )
                        }
                    }
                    item(key = "card_data") {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SettingsEntryRow(
                                title = tr("settings.backup"),
                                icon = { SettingsEntryIcon(SettingsAccents.Blue, iconBackupData) },
                                onClick = onOpenBackup,
                            )
                            SettingsEntryRow(
                                title = tr("settings.recycle"),
                                icon = { SettingsEntryIcon(SettingsAccents.Orange, iconDelete) },
                                onClick = onOpenRecycle,
                            )
                        }
                    }
                    item(key = "card_about") {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SettingsEntryRow(
                                title = tr("settings.about"),
                                summary = tr("settings.about_summary", BuildConfig.VERSION_NAME),
                                icon = { SettingsEntryIcon(SettingsAccents.Gray, iconAbout) },
                                onClick = onOpenAbout,
                            )
                            if (developerMode) {
                                SettingsEntryRow(
                                    title = tr("settings.developer_options"),
                                    modifier = Modifier.preferenceFlashTarget("settings.developer"),
                                    icon = { SettingsEntryIcon(SettingsAccents.Teal, iconExtension) },
                                    onClick = onOpenDeveloper,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
