package com.kelsuita.starroad.ui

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.Money
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun RecycleBinPage(
    deletedDetails: List<DetailEntity>,
    deletedAccounts: List<AccountEntity>,
    deletedBooks: List<BookEntity>,
    currencies: Map<Int, CurrencyEntity>,
    masterRepo: MasterDataRepository,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()
    var tab by remember { mutableIntStateOf(0) } // 0 details, 1 accounts, 2 books
    var pendingDelete by remember { mutableStateOf<Pair<Int, Long>?>(null) }
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("more.recycle"),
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
                        SegmentedTypeRow(
                            tabs = listOf(
                                tr("recycle.tab_details"),
                                tr("recycle.tab_accounts"),
                                tr("recycle.tab_books"),
                            ),
                            selectedIndex = tab,
                            onSelect = { tab = it },
                        )
                    }

                    val isEmpty = when (tab) {
                        0 -> deletedDetails.isEmpty()
                        1 -> deletedAccounts.isEmpty()
                        else -> deletedBooks.isEmpty()
                    }
                    if (isEmpty) {
                        item {
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ColoredSymbolBadge(
                                        icon = iconDelete,
                                        color = MiuixTheme.colorScheme.tertiaryContainer,
                                        tint = MiuixTheme.colorScheme.onTertiaryContainer,
                                        sizeDp = 44,
                                        iconSizeDp = 24,
                                        cornerDp = 12,
                                    )
                                    Text(
                                        text = tr("recycle.empty"),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    } else {
                        item {
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                when (tab) {
                                    0 -> deletedDetails.forEachIndexed { idx, d ->
                                        val title = d.smallTypeName ?: d.bigTypeName ?: tr("detail.type.expense")
                                        val code = currencies[d.currencyId]?.code ?: "CNY"
                                        val summary = listOfNotNull(
                                            d.remark?.takeIf { it.isNotBlank() },
                                            Money.format(abs(d.amountCents), code),
                                            if (d.timeMs > 0L) fmt.format(Date(d.timeMs)) else null,
                                        ).joinToString(" · ")
                                        RecycleRow(
                                            title = title,
                                            summary = summary,
                                            onRestore = {
                                                scope.launch {
                                                    masterRepo.restoreDetail(d.id)
                                                    onShowNotice(tr("recycle.restored"))
                                                }
                                            },
                                            onDelete = { pendingDelete = 0 to d.id },
                                        )
                                        if (idx < deletedDetails.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                    }
                                    1 -> deletedAccounts.forEachIndexed { idx, a ->
                                        RecycleRow(
                                            title = a.name,
                                            summary = currencies[a.currencyId]?.code ?: "CNY",
                                            onRestore = {
                                                scope.launch {
                                                    masterRepo.restoreAccount(a.id)
                                                    onShowNotice(tr("recycle.restored"))
                                                }
                                            },
                                            onDelete = { pendingDelete = 1 to a.id },
                                        )
                                        if (idx < deletedAccounts.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                    }
                                    else -> deletedBooks.forEachIndexed { idx, b ->
                                        RecycleRow(
                                            title = b.name,
                                            summary = currencies[b.currencyId]?.code ?: "CNY",
                                            onRestore = {
                                                scope.launch {
                                                    masterRepo.restoreBook(b.id)
                                                    onShowNotice(tr("recycle.restored"))
                                                }
                                            },
                                            onDelete = { pendingDelete = 2 to b.id },
                                        )
                                        if (idx < deletedBooks.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    AppConfirmDialog(
        show = pendingDelete != null,
        title = tr("recycle.hard_delete_title"),
        summary = tr("recycle.hard_delete_summary"),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            val target = pendingDelete
            pendingDelete = null
            if (target != null) {
                scope.launch {
                    when (target.first) {
                        0 -> masterRepo.hardDeleteDetail(target.second)
                        1 -> masterRepo.hardDeleteAccount(target.second)
                        else -> masterRepo.hardDeleteBook(target.second)
                    }
                    onShowNotice(tr("common.deleted"))
                }
            }
        },
        onDismissRequest = { pendingDelete = null },
    )
}

@Composable
private fun RecycleRow(
    title: String,
    summary: String,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) {
    BasicComponent(
        title = title,
        summary = summary,
        endActions = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(text = tr("recycle.restore"), onClick = onRestore)
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = iconDelete,
                        contentDescription = tr("common.delete"),
                        modifier = Modifier.size(18.dp),
                        tint = MiuixTheme.colorScheme.error,
                    )
                }
            }
        },
    )
}
