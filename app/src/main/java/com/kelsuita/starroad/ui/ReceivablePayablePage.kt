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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.DataDisplayConfig
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.AccountGroupEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.ReceivablePayableEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun ReceivablePayablePage(
    initialTab: Int,
    currentBook: BookEntity?,
    details: List<DetailEntity>,
    accounts: List<AccountEntity>,
    accountGroups: List<AccountGroupEntity>,
    members: List<MemberEntity> = emptyList(),
    balances: Map<Long, Long>,
    currencies: Map<Int, CurrencyEntity>,
    amountsHidden: Boolean,
    dataDisplay: DataDisplayConfig = DataDisplayConfig(),
    validLinkIds: Set<Long> = emptySet(),
    onToggleAmountsHidden: () -> Unit,
    detailRepository: DetailRepository,
    onBack: () -> Unit,
    onCreatePreDetail: (detailType: Int) -> Unit,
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

    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 1)) } // 0 receivable, 1 payable
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }
    var showConfirmSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val baseCode = currencies[currentBook?.currencyId ?: 0]?.code ?: "CNY"
    val accountNames = rememberAccountNames(accounts)
    val memberNames = remember(members) { members.associate { it.id to it.name } }
    val zone = remember { java.time.ZoneId.systemDefault() }
    val dayFmt = remember { SimpleDateFormat("MM-dd", Locale.getDefault()) }

    val receivables = remember(details, currentBook?.id) {
        ReceivablePayableEngine.receivables(details, currentBook?.id)
    }
    val payables = remember(details, currentBook?.id) {
        ReceivablePayableEngine.payables(details, currentBook?.id)
    }
    val shownItems = if (selectedTab == 0) receivables else payables
    val totalCents = remember(shownItems) { shownItems.sumOf { it.amountCents } }
    val grouped = remember(shownItems, com.kelsuita.starroad.data.Languages.current) {
        shownItems.sortedByDescending { it.timeMs }.groupBy {
            val d = java.time.Instant.ofEpochMilli(it.timeMs).atZone(zone).toLocalDate()
            tr("detail.list.month_title", d.year, d.monthValue)
        }.entries.toList()
    }
    val selectedList = remember(shownItems, selectedIds) { shownItems.filter { it.id in selectedIds } }
    val selectedTotal = remember(selectedList) { selectedList.sumOf { it.amountCents } }

    LaunchedEffect(shownItems) {
        val valid = shownItems.mapTo(HashSet()) { it.id }
        selectedIds = selectedIds.intersect(valid)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("pre.title"),
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = isScrolled,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                },
                actions = {
                    if (shownItems.isNotEmpty()) {
                        TopBarIconButton(
                            onClick = {
                                selectedIds = if (selectedIds.size == shownItems.size) emptySet()
                                else shownItems.mapTo(HashSet()) { it.id }
                            },
                            icon = iconSelectAll,
                            contentDescription = tr("reimburse.select_all"),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (selectedList.isEmpty()) {
                FloatingActionButton(
                    onClick = { onCreatePreDetail(if (selectedTab == 0) 1 else 0) },
                    modifier = Modifier.fabSafePadding(),
                ) {
                    Icon(iconAdd, tr("common.add"), tint = MiuixTheme.colorScheme.onPrimary)
                }
            }
        },
        bottomBar = {
            if (selectedList.isNotEmpty()) {
                Surface(color = MiuixTheme.colorScheme.surfaceContainer) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalCutoutPadding()
                            .railStartPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                tr("reimburse.selected_count", selectedList.size),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Text(
                                Money.format(selectedTotal, baseCode, hidden = amountsHidden),
                                style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.Bold),
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                        TextButton(
                            text = tr("common.delete"),
                            onClick = { showDeleteConfirm = true },
                            colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error),
                        )
                        Button(
                            onClick = { showConfirmSheet = true },
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Text(
                                tr(if (selectedTab == 0) "pre.confirm_receive" else "pre.confirm_pay"),
                                color = MiuixTheme.colorScheme.onPrimary,
                            )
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
                        bottom = pageBottomPadding(innerPadding, 96.dp),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "pre_tabs") {
                        SegmentedTypeRow(
                            tabs = listOf(tr("pre.tab_receivable"), tr("pre.tab_payable")),
                            selectedIndex = selectedTab,
                            onSelect = {
                                selectedTab = it
                                selectedIds = emptySet()
                            },
                        )
                    }

                    item(key = "pre_summary") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        tr(if (selectedTab == 0) "pre.total_receivable" else "pre.total_payable"),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    Text(
                                        tr("reimburse.item_count", shownItems.size),
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                                Text(
                                    Money.format(totalCents, baseCode, hidden = amountsHidden),
                                    style = MiuixTheme.textStyles.title2.copy(fontWeight = FontWeight.Bold),
                                    color = if (selectedTab == 0) incomeColor() else expenseColor(),
                                )
                            }
                        }
                    }

                    if (grouped.isEmpty()) {
                        item(key = "pre_empty") {
                            Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ColoredSymbolBadge(
                                        icon = iconDate,
                                        color = MiuixTheme.colorScheme.tertiaryContainer,
                                        tint = MiuixTheme.colorScheme.onTertiaryContainer,
                                        sizeDp = 44,
                                        iconSizeDp = 24,
                                        cornerDp = 12,
                                    )
                                    Text(
                                        tr(if (selectedTab == 0) "pre.empty_receivable" else "pre.empty_payable"),
                                        style = MiuixTheme.textStyles.body1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    } else {
                        items(grouped, key = { "${selectedTab}_${it.key}" }) { (month, items) ->
                            val isExpanded = expandedGroups[month] ?: true
                            val groupTotal = items.sumOf { it.amountCents }
                            val showDetailDividers = LocalDividerConfig.current.showDetail
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                                showDividers = showDetailDividers,
                            ) {
                                BasicComponent(
                                    title = month,
                                    onClick = { expandedGroups[month] = !isExpanded },
                                    endActions = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                Money.format(groupTotal, baseCode, hidden = amountsHidden),
                                                style = MiuixTheme.textStyles.body2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            MiuixExpandArrow(
                                                expanded = isExpanded,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        }
                                    },
                                )
                                MiuixExpandableContent(expanded = isExpanded, showDividers = showDetailDividers) {
                                    items.forEach { item ->
                                        val checked = item.id in selectedIds
                                        val itemCode = currencies[item.currencyId]?.code ?: baseCode
                                        DetailListRow(
                                            detail = item,
                                            accountName = accountNames[item.accountId],
                                            account2Name = accountNames[item.account2Id],
                                            memberNames = memberNames,
                                            currencyCode = itemCode,
                                            amountsHidden = amountsHidden,
                                            dataDisplay = dataDisplay,
                                            isLinked = item.linkId > 0L && item.linkId in validLinkIds,
                                            showDateInRow = true,
                                            selectionMode = true,
                                            selected = checked,
                                            onClick = {
                                                selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id
                                            },
                                            onLongClick = { onEditDetail(item.id) },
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

    PreConfirmSheet(
        show = showConfirmSheet,
        isReceivable = selectedTab == 0,
        selected = selectedList,
        totalCents = selectedTotal,
        baseCode = baseCode,
        accounts = accounts,
        accountGroups = accountGroups,
        balances = balances,
        currencies = currencies,
        amountsHidden = amountsHidden,
        onToggleAmountsHidden = onToggleAmountsHidden,
        onConfirm = { accId, confirmTimeMs, actualCents, merge ->
            showConfirmSheet = false
            val ids = selectedList.map { it.id }
            val noteSuffix = tr(if (selectedTab == 0) "pre.note_received" else "pre.note_paid")
            scope.launch {
                val ok = detailRepository.confirmPreDetails(
                    selectedIds = ids,
                    targetAccountId = accId,
                    confirmTimeMs = confirmTimeMs,
                    actualAmountCents = actualCents,
                    merge = merge,
                    noteSuffix = noteSuffix,
                )
                if (ok) {
                    selectedIds = emptySet()
                    onShowNotice(tr("pre.confirmed_done"))
                } else {
                    onShowNotice(tr("pre.confirmed_failed"))
                }
            }
        },
        onDismiss = { showConfirmSheet = false },
    )

    AppConfirmDialog(
        show = showDeleteConfirm,
        title = tr("pre.delete_title"),
        summary = tr("pre.delete_summary", selectedList.size),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            showDeleteConfirm = false
            val ids = selectedList.map { it.id }
            scope.launch {
                detailRepository.softDeleteDetails(ids)
                selectedIds = emptySet()
                onShowNotice(tr("common.deleted"))
            }
        },
        onDismissRequest = { showDeleteConfirm = false },
    )
}

@Composable
private fun PreConfirmSheet(
    show: Boolean,
    isReceivable: Boolean,
    selected: List<DetailEntity>,
    totalCents: Long,
    baseCode: String,
    accounts: List<AccountEntity>,
    accountGroups: List<AccountGroupEntity>,
    balances: Map<Long, Long>,
    currencies: Map<Int, CurrencyEntity>,
    amountsHidden: Boolean,
    onToggleAmountsHidden: () -> Unit,
    onConfirm: (accountId: Long, timeMs: Long, actualCents: Long?, merge: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val amountInput = rememberTextFieldState()
    var targetAccountId by remember { mutableLongStateOf(0L) }
    var confirmTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var merge by remember { mutableStateOf(false) }
    var showAccountPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    val dayFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }

    LaunchedEffect(show, totalCents) {
        if (show) {
            amountInput.setTextAndPlaceCursorAtEnd(Money.format(totalCents, showSymbol = false, grouping = false))
            confirmTimeMs = System.currentTimeMillis()
            merge = false
            if (targetAccountId == 0L || accounts.none { it.id == targetAccountId }) {
                targetAccountId = selected.firstOrNull()?.accountId?.takeIf { id -> accounts.any { it.id == id } }
                    ?: accounts.firstOrNull()?.id ?: 0L
            }
        }
    }

    val parsedActual = Money.yuanStringToCents(amountInput.text.toString())
    val singleAmountValid = selected.size != 1 || (parsedActual != null && parsedActual > 0L)
    val showSplitHint = selected.size == 1 && parsedActual != null && parsedActual in 1 until totalCents
    val targetAcc = accounts.firstOrNull { it.id == targetAccountId }

    AppBottomSheet(
        show = show,
        title = tr(if (isReceivable) "pre.confirm_receive" else "pre.confirm_pay"),
        onDismissRequest = onDismiss,
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.75f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(horizontal = 16.dp)
                .padding(top = sheetPadding.calculateTopPadding() + 8.dp, bottom = sheetPadding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (selected.size == 1) {
                SheetTextField(
                    state = amountInput,
                    label = tr("pre.actual_amount"),
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (showSplitHint) {
                Text(
                    text = tr(
                        "pre.split_preview",
                        Money.format(parsedActual, baseCode),
                        Money.format(totalCents - parsedActual, baseCode),
                    ),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            SheetCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = AppCardRadius,
                insideMargin = PaddingValues(0.dp),
            ) {
                BasicComponent(
                    title = tr("reimburse.target_account"),
                    endActions = {
                        Text(targetAcc?.name ?: tr("detail.create.account_pick"), color = MiuixTheme.colorScheme.onSurfaceVariantActions)
                    },
                    onClick = { showAccountPicker = true },
                )
                BasicComponent(
                    title = tr("reimburse.confirm_date"),
                    endActions = {
                        Text(dayFmt.format(Date(confirmTimeMs)), color = MiuixTheme.colorScheme.onSurfaceVariantActions)
                    },
                    onClick = { showDatePicker = true },
                )
                if (selected.size > 1) {
                    SwitchPreference(
                        title = tr("pre.merge_toggle"),
                        summary = tr("pre.merge_summary"),
                        checked = merge,
                        onCheckedChange = { merge = it },
                    )
                }
            }

            Button(
                enabled = targetAccountId > 0L && singleAmountValid,
                onClick = {
                    if (targetAccountId > 0L && singleAmountValid) {
                        onConfirm(
                            targetAccountId,
                            confirmTimeMs,
                            if (selected.size == 1) parsedActual else null,
                            merge,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(
                    tr(if (isReceivable) "pre.confirm_receive" else "pre.confirm_pay"),
                    color = MiuixTheme.colorScheme.onPrimary,
                )
            }
        }
    }

    AccountPickerSheet(
        show = showAccountPicker,
        accounts = accounts,
        accountGroups = accountGroups,
        balances = balances,
        currencies = currencies,
        selectedAccountId = targetAccountId,
        amountsHidden = amountsHidden,
        onToggleAmountsHidden = onToggleAmountsHidden,
        canMulti = false,
        totalAmountCents = parsedActual ?: totalCents,
        initialMulti = emptyList(),
        onSelectSingle = { targetAccountId = it.id },
        onConfirmMulti = {},
        onDismiss = { showAccountPicker = false },
    )
    DateTimePickerSheet(
        show = showDatePicker,
        initialTimeMs = confirmTimeMs,
        onConfirm = { confirmTimeMs = it },
        onDismiss = { showDatePicker = false },
    )
}
