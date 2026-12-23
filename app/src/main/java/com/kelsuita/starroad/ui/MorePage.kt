package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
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
import com.kelsuita.starroad.data.tr
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * More tab strictly following §5.6:
 * - No brand card, no group titles above cards.
 * - Stage 1 Node A exposes implemented entries only: Auto Accounting (shell), Backup & Restore,
 *   Recycle Bin (toast notice), and Settings.
 */
@Composable
internal fun MorePage(
    showBudget: Boolean = true,
    onOpenAutoAccounting: () -> Unit,
    onOpenCycle: () -> Unit,
    onOpenReimbursement: () -> Unit,
    onOpenReceivablePayable: () -> Unit,
    onOpenBudget: () -> Unit = {},
    onOpenTemplates: () -> Unit = {},
    onOpenBackup: () -> Unit,
    onOpenRecycle: () -> Unit,
    onOpenSettings: () -> Unit,
    contentPadding: PaddingValues,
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
                title = tr("more.title"),
                expandable = true,
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = isScrolled,
                scrollBehavior = scrollBehavior,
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
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = maxOf(innerPadding.calculateBottomPadding(), contentPadding.calculateBottomPadding()) + 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "more_tools") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            SettingsEntryRow(
                                title = tr("more.auto_accounting"),
                                icon = { SettingsEntryIcon(SettingsAccents.Teal, iconExtension) },
                                onClick = onOpenAutoAccounting,
                            )
                            SettingsEntryRow(
                                title = tr("more.cycle"),
                                icon = { SettingsEntryIcon(SettingsAccents.Blue, iconRefresh) },
                                onClick = onOpenCycle,
                            )
                            SettingsEntryRow(
                                title = tr("more.reimburse"),
                                icon = { SettingsEntryIcon(SettingsAccents.Green, iconAccounting) },
                                onClick = onOpenReimbursement,
                            )
                            SettingsEntryRow(
                                title = tr("more.receivable_payable"),
                                icon = { SettingsEntryIcon(SettingsAccents.Orange, iconDate) },
                                onClick = onOpenReceivablePayable,
                            )
                            if (showBudget) {
                                SettingsEntryRow(
                                    title = tr("more.budget"),
                                    icon = { SettingsEntryIcon(SettingsAccents.Purple, iconChart) },
                                    onClick = onOpenBudget,
                                )
                            }
                            SettingsEntryRow(
                                title = tr("more.template"),
                                icon = { SettingsEntryIcon(SettingsAccents.Blue, iconNotes) },
                                onClick = onOpenTemplates,
                            )
                        }
                    }
                    item(key = "more_data") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            SettingsEntryRow(
                                title = tr("more.backup"),
                                icon = { SettingsEntryIcon(SettingsAccents.Blue, iconBackupData) },
                                onClick = onOpenBackup,
                            )
                            SettingsEntryRow(
                                title = tr("more.recycle"),
                                icon = { SettingsEntryIcon(SettingsAccents.Orange, iconDelete) },
                                onClick = onOpenRecycle,
                            )
                        }
                    }
                    item(key = "more_settings") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            SettingsEntryRow(
                                title = tr("more.settings"),
                                icon = { SettingsEntryIcon(SettingsAccents.Gray, iconSettings) },
                                onClick = onOpenSettings,
                            )
                        }
                    }
                }
            }
        }
    }
}
