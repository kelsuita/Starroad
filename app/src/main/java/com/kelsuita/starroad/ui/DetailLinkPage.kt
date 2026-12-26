package com.kelsuita.starroad.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.InterceptBack
import com.kelsuita.starroad.data.DataDisplayConfig
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.DetailFilterEngine
import com.kelsuita.starroad.domain.Money
import kotlin.math.abs
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.FloatingToolbar
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.ToolbarPosition
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun DetailLinkPage(
    linkId: Long,
    fromDetailId: Long?,
    database: StarroadDatabase,
    detailRepository: DetailRepository,
    currentBook: BookEntity?,
    books: List<BookEntity>,
    accounts: List<AccountEntity>,
    members: List<MemberEntity>,
    currencies: Map<Int, CurrencyEntity>,
    reconciledIds: Set<Long>,
    amountsHidden: Boolean,
    dataDisplay: DataDisplayConfig,
    onBack: () -> Unit,
    onEditDetail: (Long) -> Unit,
    onShowNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val isScrolled by remember(listState, scrollBehavior) {
        derivedStateOf { listState.canScrollBackward || scrollBehavior.state.overscrollOffset < -1f }
    }

    val linkEntity by remember(linkId) { database.detailDao().observeLinkById(linkId) }
        .collectAsState(initial = null)
    val linkedDetails by remember(linkId) { database.detailDao().observeActiveByLinkId(linkId) }
        .collectAsState(initial = emptyList())

    val baseCode = currencies[currentBook?.currencyId ?: 0]?.code ?: "CNY"
    val accountNames = remember(accounts) { accounts.associate { it.id to it.name } }
    val memberNames = remember(members) { members.associate { it.id to it.name } }
    val bookNames = remember(books) { books.associate { it.id to it.name } }
    val multiBook = remember(linkedDetails) { linkedDetails.map { it.bookId }.distinct().size > 1 }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showUnlinkAllConfirm by remember { mutableStateOf(false) }
    var showUnlinkSelectedConfirm by remember { mutableStateOf(false) }
    var showCopyConfirm by remember { mutableStateOf(false) }
    var showMoveBookSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val renameState = rememberTextFieldState()

    InterceptBack(enabled = selectionMode) {
        selectionMode = false
        selectedIds = emptySet()
    }

    val linkName = linkEntity?.name?.takeIf { it.isNotBlank() } ?: tr("detail.link.title")
    val isRefundLink = linkName == "退款关联"
    val isReimburseLink = linkName == "报销关联"

    val summary = remember(linkedDetails) { DetailFilterEngine.summarize(linkedDetails) }
    // Mirrors Xiaoxing DetailLinkEntity.a(): refund link sums refund amounts, others sum net amount.
    val linkHeaderSubtitle = remember(linkedDetails, isRefundLink, isReimburseLink, baseCode, amountsHidden) {
        if (linkedDetails.size < 2 || isReimburseLink) {
            null
        } else if (isRefundLink) {
            val totalRefund = linkedDetails.sumOf { d ->
                if (d.refundAmountCents > 0L) d.refundAmountCents else abs(d.amountCents)
            }
            tr("detail.link.subtitle_refund", Money.format(totalRefund, baseCode, hidden = amountsHidden))
        } else {
            val totalAmt = linkedDetails.sumOf { d ->
                when (d.detailType) {
                    0 -> -abs(d.amountCents)
                    1 -> abs(d.amountCents)
                    else -> d.amountCents
                }
            }
            tr("detail.link.subtitle_total", Money.format(totalAmt, baseCode, hidden = amountsHidden))
        }
    }

    val originDetail = remember(linkedDetails, fromDetailId) {
        if (fromDetailId != null && fromDetailId > 0L) {
            linkedDetails.firstOrNull { it.id == fromDetailId }
        } else {
            null
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            if (selectionMode) {
                StarroadTopAppBar(
                    title = tr("detail.list.selected_count", selectedIds.size),
                    expandable = false,
                    glass = blurActive,
                    pageBackground = pageBackground,
                    backdrop = pageBackdrop,
                    isContentScrolled = isScrolled,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        TopBarIconButton(
                            onClick = { selectionMode = false; selectedIds = emptySet() },
                            icon = iconClose,
                            contentDescription = tr("common.cancel"),
                        )
                    },
                    actions = {
                        TopBarIconButton(
                            onClick = {
                                val all = linkedDetails.map { it.id }.toSet()
                                selectedIds = if (selectedIds.size == all.size) emptySet() else all
                            },
                            icon = iconSelectAll,
                            contentDescription = tr("common.select_all"),
                        )
                    },
                )
            } else {
                StarroadTopAppBar(
                    title = linkName,
                    subtitle = linkHeaderSubtitle.orEmpty(),
                    glass = blurActive,
                    pageBackground = pageBackground,
                    backdrop = pageBackdrop,
                    isContentScrolled = isScrolled,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                    },
                    actions = {
                        if (!isRefundLink && linkEntity != null) {
                            TopBarIconButton(
                                onClick = {
                                    renameState.setTextAndPlaceCursorAtEnd(linkName)
                                    showRenameDialog = true
                                },
                                icon = iconRename,
                                contentDescription = tr("detail.link.action_rename"),
                            )
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (!selectionMode && originDetail != null) {
                FloatingActionButton(
                    onClick = { onEditDetail(originDetail.id) },
                    modifier = Modifier
                        .fabSafePadding()
                        .padding(bottom = 64.dp),
                ) {
                    Icon(iconEdit, tr("detail.link.edit_origin"), tint = MiuixTheme.colorScheme.onPrimary)
                }
            }
        },
        floatingToolbarPosition = ToolbarPosition.BottomCenter,
        floatingToolbar = {
            if (selectionMode) {
                if (selectedIds.isNotEmpty()) {
                    FloatingToolbar {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {
                                    if (selectedIds.size == 1) {
                                        val id = selectedIds.first()
                                        selectionMode = false
                                        selectedIds = emptySet()
                                        onEditDetail(id)
                                    }
                                },
                                enabled = selectedIds.size == 1,
                            ) {
                                Icon(iconEdit, tr("detail.list.action_edit"), tint = MiuixTheme.colorScheme.onSurface)
                            }
                            IconButton(
                                onClick = { showUnlinkSelectedConfirm = true },
                            ) {
                                Icon(iconLink, tr("detail.link.action_remove_selected"), tint = MiuixTheme.colorScheme.onSurface)
                            }
                            IconButton(
                                onClick = { showMoveBookSheet = true },
                            ) {
                                Icon(iconBook, tr("detail.list.action_move_book"), tint = MiuixTheme.colorScheme.onSurface)
                            }
                            IconButton(
                                onClick = { showDeleteConfirm = true },
                            ) {
                                Icon(iconDelete, tr("detail.list.action_delete"), tint = MiuixTheme.colorScheme.error)
                            }
                        }
                    }
                }
            } else if (linkedDetails.isNotEmpty()) {
                FloatingToolbar {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!isRefundLink) {
                            IconButton(
                                onClick = {
                                    renameState.setTextAndPlaceCursorAtEnd(linkName)
                                    showRenameDialog = true
                                },
                            ) {
                                Icon(iconRename, tr("detail.link.action_rename"), tint = MiuixTheme.colorScheme.onSurface)
                            }
                        }
                        IconButton(onClick = { showUnlinkAllConfirm = true }) {
                            Icon(iconLink, tr("detail.link.action_unlink"), tint = MiuixTheme.colorScheme.error)
                        }
                        IconButton(onClick = { showCopyConfirm = true }) {
                            Icon(iconCopy, tr("detail.link.action_copy"), tint = MiuixTheme.colorScheme.onSurface)
                        }
                        IconButton(
                            onClick = {
                                selectionMode = true
                                selectedIds = emptySet()
                            },
                        ) {
                            Icon(iconSelectAll, tr("detail.link.action_batch"), tint = MiuixTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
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
                        bottom = 112.dp + navBarBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (linkedDetails.isNotEmpty()) {
                        item(key = "link_summary") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = tr("detail.link.summary_count", linkedDetails.size),
                                            style = MiuixTheme.textStyles.footnote1,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                        if (!isRefundLink && linkEntity != null) {
                                            Text(
                                                text = tr("detail.link.action_rename"),
                                                style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                                                color = MiuixTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .clickable {
                                                        renameState.setTextAndPlaceCursorAtEnd(linkName)
                                                        showRenameDialog = true
                                                    }
                                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        LinkSummaryMetric(
                                            label = tr("detail.type.expense"),
                                            value = Money.format(summary.expenseCents, baseCode, hidden = amountsHidden),
                                            color = expenseColor(),
                                            modifier = Modifier.weight(1f),
                                        )
                                        LinkSummaryMetric(
                                            label = tr("detail.type.income"),
                                            value = Money.format(summary.incomeCents, baseCode, hidden = amountsHidden),
                                            color = incomeColor(),
                                            modifier = Modifier.weight(1f),
                                        )
                                        LinkSummaryMetric(
                                            label = tr("detail.list.balance"),
                                            value = Money.format(summary.balanceCents, baseCode, hidden = amountsHidden),
                                            color = MiuixTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "link_list") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                linkedDetails.forEach { d ->
                                    DetailListRow(
                                        detail = d,
                                        accountName = accountNames[d.accountId],
                                        account2Name = accountNames[d.account2Id],
                                        bookPrefix = if (multiBook) bookNames[d.bookId] else null,
                                        memberNames = memberNames,
                                        currencyCode = currencies[d.currencyId]?.code ?: baseCode,
                                        amountsHidden = amountsHidden,
                                        dataDisplay = dataDisplay,
                                        isLinked = linkedDetails.size >= 2,
                                        showUnreconciledDot = dataDisplay.detailStyle.showCheckState && d.id !in reconciledIds,
                                        showDateInRow = true,
                                        selectionMode = selectionMode,
                                        selected = d.id in selectedIds,
                                        onClick = {
                                            if (selectionMode) {
                                                selectedIds = if (d.id in selectedIds) selectedIds - d.id else selectedIds + d.id
                                            } else {
                                                onEditDetail(d.id)
                                            }
                                        },
                                        onLongClick = {
                                            selectionMode = true
                                            selectedIds = selectedIds + d.id
                                        },
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "link_empty") {
                            Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = tr("detail.link.empty"),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    AppDialog(
        show = showRenameDialog,
        title = tr("detail.link.rename_title"),
        onDismissRequest = { showRenameDialog = false },
    ) {
        SheetCard {
            SheetTextField(
                state = renameState,
                label = tr("detail.link.rename_hint"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(12.dp))
        DialogActionRow(
            onDismiss = { showRenameDialog = false },
            onConfirm = {
                val next = renameState.text.toString().trim()
                if (next.isNotBlank()) {
                    scope.launch {
                        if (detailRepository.renameLink(linkId, next)) {
                            showRenameDialog = false
                            onShowNotice(tr("common.saved"))
                        }
                    }
                }
            },
        )
    }

    AppConfirmDialog(
        show = showUnlinkAllConfirm,
        title = tr("detail.link.unlink_confirm_title"),
        summary = tr("detail.link.unlink_confirm_msg", linkedDetails.size),
        confirmText = tr("detail.link.action_unlink"),
        destructive = true,
        onConfirm = {
            showUnlinkAllConfirm = false
            scope.launch {
                detailRepository.unlinkAll(linkId)
                onShowNotice(tr("detail.link.unlink_done"))
                onBack()
            }
        },
        onDismissRequest = { showUnlinkAllConfirm = false },
    )

    AppConfirmDialog(
        show = showUnlinkSelectedConfirm,
        title = tr("detail.link.action_remove_selected"),
        summary = tr("detail.link.unlink_selected_msg", selectedIds.size),
        confirmText = tr("common.confirm"),
        destructive = true,
        onConfirm = {
            showUnlinkSelectedConfirm = false
            val ids = selectedIds
            scope.launch {
                detailRepository.unlinkDetails(ids)
                selectionMode = false
                selectedIds = emptySet()
                onShowNotice(tr("detail.link.unlink_done"))
            }
        },
        onDismissRequest = { showUnlinkSelectedConfirm = false },
    )

    AppConfirmDialog(
        show = showCopyConfirm,
        title = tr("detail.link.copy_confirm_title"),
        summary = tr("detail.link.copy_confirm_msg", linkedDetails.size),
        confirmText = tr("common.confirm"),
        onConfirm = {
            showCopyConfirm = false
            scope.launch {
                val n = detailRepository.duplicateLinkedGroup(linkId)
                if (n > 0) onShowNotice(tr("detail.create.linked_group_copied", n))
            }
        },
        onDismissRequest = { showCopyConfirm = false },
    )

    BookPickerSheet(
        show = showMoveBookSheet,
        books = books,
        currentBookId = currentBook?.id ?: 1L,
        title = tr("detail.list.move_book_title"),
        onSelect = { target ->
            val ids = selectedIds
            scope.launch {
                detailRepository.moveDetailsToBook(ids, target.id)
                selectionMode = false
                selectedIds = emptySet()
                onShowNotice(tr("common.moved"))
            }
        },
        onDismiss = { showMoveBookSheet = false },
    )

    AppConfirmDialog(
        show = showDeleteConfirm,
        title = tr("detail.list.delete_confirm_title"),
        summary = tr("detail.list.delete_confirm_message", selectedIds.size),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            showDeleteConfirm = false
            val ids = selectedIds
            scope.launch {
                detailRepository.softDeleteDetails(ids)
                selectionMode = false
                selectedIds = emptySet()
                onShowNotice(tr("common.deleted_count", ids.size))
            }
        },
        onDismissRequest = { showDeleteConfirm = false },
    )
}

@Composable
private fun LinkSummaryMetric(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Text(
            text = value,
            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = 1,
        )
    }
}
