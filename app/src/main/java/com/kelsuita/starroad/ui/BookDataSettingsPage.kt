package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.repo.MasterDataRules
import com.kelsuita.starroad.data.tr
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun BookDataSettingsPage(
    currentBook: BookEntity?,
    smallCategories: List<CategorySmallEntity>,
    tags: List<TagEntity>,
    members: List<MemberEntity>,
    shops: List<ShopEntity>,
    currencies: List<CurrencyEntity>,
    onBack: () -> Unit,
    onOpenCategories: (Int) -> Unit,
    onOpenTags: () -> Unit,
    onOpenMembers: () -> Unit,
    onOpenShops: () -> Unit,
    onOpenCurrencies: () -> Unit,
    onOpenBookManage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()

    val countByType = remember(smallCategories) {
        smallCategories.filter { it.isDeleted == 0 }.groupingBy { it.detailType }.eachCount()
    }
    val sysCount = remember(smallCategories) { smallCategories.count { it.isDeleted == 0 && it.isSystem != 0 } }
    val baseCur = currencies.firstOrNull { it.id.toInt() == (currentBook?.currencyId ?: 0) }
    val enabledCurrencyCount = remember(currencies) { MasterDataRules.selectableCurrencies(currencies).size }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("book_data.title"),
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
                            SettingsEntryRow(
                                title = tr("book.manage.title"),
                                icon = { SettingsEntryIcon(SettingsAccents.Blue, iconBook) },
                                endText = currentBook?.name ?: tr("common.default_book"),
                                onClick = onOpenBookManage,
                            )
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SettingsEntryRow(
                                title = tr("book_data.expense_types"),
                                icon = { SettingsEntryIcon(SettingsAccents.Red, iconAccounting) },
                                endText = tr("book_data.count_suffix", countByType[0] ?: 0),
                                onClick = { onOpenCategories(0) },
                            )
                            SettingsEntryRow(
                                title = tr("book_data.income_types"),
                                icon = { SettingsEntryIcon(SettingsAccents.Green, iconAccounting) },
                                endText = tr("book_data.count_suffix", countByType[1] ?: 0),
                                onClick = { onOpenCategories(1) },
                            )
                            SettingsEntryRow(
                                title = tr("book_data.transfer_types"),
                                icon = { SettingsEntryIcon(SettingsAccents.Blue, iconRefresh) },
                                endText = tr("book_data.count_suffix", countByType[2] ?: 0),
                                onClick = { onOpenCategories(2) },
                            )
                            SettingsEntryRow(
                                title = tr("book_data.borrow_types"),
                                icon = { SettingsEntryIcon(SettingsAccents.Orange, iconWallet) },
                                endText = tr("book_data.count_suffix", countByType[3] ?: 0),
                                onClick = { onOpenCategories(3) },
                            )
                            SettingsEntryRow(
                                title = tr("book_data.system_types"),
                                icon = { SettingsEntryIcon(SettingsAccents.Gray, iconSettings) },
                                endText = tr("book_data.count_suffix", sysCount),
                                onClick = { onOpenCategories(4) },
                            )
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SettingsEntryRow(
                                title = tr("book_data.tags"),
                                icon = { SettingsEntryIcon(SettingsAccents.Purple, iconTags) },
                                endText = tr("book_data.count_suffix", tags.size),
                                onClick = onOpenTags,
                            )
                            SettingsEntryRow(
                                title = tr("book_data.members"),
                                icon = { SettingsEntryIcon(SettingsAccents.Teal, iconMembers) },
                                endText = tr("book_data.count_suffix", members.size),
                                onClick = onOpenMembers,
                            )
                            SettingsEntryRow(
                                title = tr("book_data.shops"),
                                icon = { SettingsEntryIcon(SettingsAccents.Orange, iconStore) },
                                endText = tr("book_data.count_suffix", shops.size),
                                onClick = onOpenShops,
                            )
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SettingsEntryRow(
                                title = tr("book_data.base_currency"),
                                icon = { SettingsEntryIcon(SettingsAccents.Blue, iconCurrency) },
                                endText = baseCur?.let { "${it.name} (${it.code})" } ?: "CNY",
                                onClick = onOpenBookManage,
                            )
                            SettingsEntryRow(
                                title = tr("book_data.currency_manage"),
                                icon = { SettingsEntryIcon(SettingsAccents.Green, iconCurrency) },
                                endText = tr("book_data.count_suffix", enabledCurrencyCount),
                                onClick = onOpenCurrencies,
                            )
                        }
                    }
                }
            }
        }
    }
}
