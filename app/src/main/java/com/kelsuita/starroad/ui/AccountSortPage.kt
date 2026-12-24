package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.AccountingSettings
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.AccountGroupEntity
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.tr
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun AccountSortPage(
    accounts: List<AccountEntity>,
    groups: List<AccountGroupEntity>,
    settings: AccountingSettings,
    onUpdateSettings: (AccountingSettings) -> Unit,
    masterRepo: MasterDataRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()

    val activeAccounts = remember(accounts) {
        accounts.filter { it.isDeleted == 0 }
    }
    val effectiveGroups = remember(activeAccounts, groups) {
        val persistedMap = groups.associateBy { it.id }
        val activeTypes = activeAccounts.filter { it.isHidden == 0 }.map { it.type }.distinct()
        val fromActiveTypes = activeTypes.map { type ->
            val key = accountGroupKeyForType(type)
            val existing = persistedMap[key]
            existing ?: AccountGroupEntity(
                id = key,
                name = accountTypeLabel(type),
                sortOrder = type.toLong() + 1000L,
            )
        }
        val extraPersisted = groups.filter { g -> fromActiveTypes.none { it.id == g.id } }
        (fromActiveTypes + extraPersisted).sortedWith(compareBy<AccountGroupEntity> { it.sortOrder }.thenBy { it.id })
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("account.sort.title"),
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
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            AppDropdownPreference(
                                title = tr("account.sort.mode"),
                                items = listOf(
                                    tr("account.sort.mode_custom"),
                                    tr("account.sort.mode_balance_desc"),
                                    tr("account.sort.mode_balance_asc"),
                                ),
                                selectedIndex = settings.accountSortMode,
                                onSelectedIndexChange = { onUpdateSettings(settings.copy(accountSortMode = it)) },
                            )
                            SwitchPreference(
                                title = tr("account.sort.credit_auto"),
                                checked = settings.creditCardAutoSort,
                                onCheckedChange = { onUpdateSettings(settings.copy(creditCardAutoSort = it)) },
                            )
                        }
                    }

                    if (effectiveGroups.isNotEmpty()) {
                        item(key = "sort_groups") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                SectionTitle(
                                    tr("account.sort.groups_section"),
                                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    afterSpacing = 0.dp,
                                )
                                DragReorderCard(
                                    items = effectiveGroups,
                                    itemKey = { it.id },
                                    onReorder = { ordered ->
                                        scope.launch { masterRepo.reorderAccountGroups(ordered) }
                                    },
                                ) { g, _ ->
                                    BasicComponent(
                                        title = g.name,
                                        endActions = {
                                            Icon(iconDragHandle, null, tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                        },
                                    )
                                }
                            }
                        }
                    }

                    if (settings.accountSortMode == 0 && activeAccounts.isNotEmpty()) {
                        item(key = "sort_accounts") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                SectionTitle(
                                    tr("account.sort.accounts_section"),
                                    insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    afterSpacing = 0.dp,
                                )
                                DragReorderCard(
                                    items = activeAccounts,
                                    itemKey = { it.id },
                                    onReorder = { ordered ->
                                        scope.launch { masterRepo.reorderAccounts(ordered.map { it.id }) }
                                    },
                                ) { acc, _ ->
                                    BasicComponent(
                                        title = acc.name,
                                        summary = accountTypeLabel(acc.type),
                                        startAction = {
                                            ColoredSymbolBadge(
                                                icon = if (acc.type == 2) iconBankCard else iconWallet,
                                                color = SettingsAccents.Blue,
                                                sizeDp = 30,
                                                iconSizeDp = 16,
                                                cornerDp = 8,
                                            )
                                        },
                                        endActions = {
                                            Icon(iconDragHandle, null, tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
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
