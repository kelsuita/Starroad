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
import com.kelsuita.starroad.StarroadRoute
import com.kelsuita.starroad.data.tr
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * Settings tab:
 * - No brand card, no group titles above cards.
 * - Tools card + data card (backup only), followed by the settings directory entries
 *   flattened directly into this page (no intermediate "Settings" row).
 */
@Composable
internal fun MorePage(
    currentBookName: String = "",
    developerMode: Boolean = false,
    showBudget: Boolean = true,
    onOpenAutoAccounting: () -> Unit,
    onOpenCycle: () -> Unit,
    onOpenReimbursement: () -> Unit,
    onOpenReceivablePayable: () -> Unit,
    onOpenBudget: () -> Unit = {},
    onOpenTemplates: () -> Unit = {},
    onOpenBackup: () -> Unit,
    onOpenRoute: (StarroadRoute) -> Unit = {},
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val isScrolled by remember(listState, scrollBehavior) {
        derivedStateOf { listState.canScrollBackward || scrollBehavior.state.overscrollOffset < -1f }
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
                    overscrollEffect = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollBehavior))
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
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
                                onClick = onOpenAutoAccounting,
                            )
                            SettingsEntryRow(
                                title = tr("more.cycle"),
                                onClick = onOpenCycle,
                            )
                            SettingsEntryRow(
                                title = tr("more.reimburse"),
                                onClick = onOpenReimbursement,
                            )
                            SettingsEntryRow(
                                title = tr("more.receivable_payable"),
                                onClick = onOpenReceivablePayable,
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
                                onClick = onOpenBackup,
                            )
                        }
                    }
                    settingsDirectoryItems(
                        currentBookName = currentBookName,
                        developerMode = developerMode,
                        showBudgetFeature = showBudget,
                        showDataCard = false,
                        selectedRoot = null,
                        onSelectRoot = onOpenRoute,
                        onOpenBudgetList = onOpenBudget,
                    )
                }
            }
        }
    }
}
