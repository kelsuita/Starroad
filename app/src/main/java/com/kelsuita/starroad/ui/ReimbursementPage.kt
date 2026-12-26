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
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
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
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.AccountGroupEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.DetailFilterCriteria
import com.kelsuita.starroad.domain.DetailFilterEngine
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.ReimbursementEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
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
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun ReimbursementPage(
    currentBook: BookEntity?,
    books: List<BookEntity> = emptyList(),
    details: List<DetailEntity>,
    accounts: List<AccountEntity>,
    accountGroups: List<AccountGroupEntity>,
    smallCategories: List<CategorySmallEntity> = emptyList(),
    tags: List<TagEntity> = emptyList(),
    shops: List<ShopEntity> = emptyList(),
    balances: Map<Long, Long>,
    currencies: Map<Int, CurrencyEntity>,
    amountsHidden: Boolean,
    onToggleAmountsHidden: () -> Unit,
    detailRepository: DetailRepository,
    onBack: () -> Unit,
    onCreateReimburseExpense: () -> Unit,
    onEditDetail: (Long) -> Unit,
    onOpenSettings: () -> Unit,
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

    var selectedBookId by remember(currentBook?.id) { mutableLongStateOf(currentBook?.id ?: 0L) }
    val activeBook = remember(books, currentBook, selectedBookId) {
        books.firstOrNull { it.id == selectedBookId } ?: currentBook
    }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 pending, 1 completed
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }
    var showConfirmSheet by remember { mutableStateOf(false) }
    var showBookPicker by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var filterCriteria by remember { mutableStateOf(DetailFilterCriteria()) }
    var inspectedExpense by remember { mutableStateOf<DetailEntity?>(null) }
    var lastInspectedExpense by remember { mutableStateOf<DetailEntity?>(null) }
    LaunchedEffect(inspectedExpense) {
        if (inspectedExpense != null) lastInspectedExpense = inspectedExpense
    }

    val baseCurrencyId = activeBook?.currencyId ?: 0
    val baseCode = currencies[baseCurrencyId]?.code ?: "CNY"
    val accountNames = remember(accounts) { accounts.associate { it.id to it.name } }
    val zone = remember { java.time.ZoneId.systemDefault() }
    val dayFmt = remember { SimpleDateFormat("MM-dd", Locale.getDefault()) }
    val fullDateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    val linkedCountByOriginId = remember(details) {
        val counts = HashMap<Long, Int>()
        for (d in details) {
            if (d.isDeleted == 0 && d.source == 6 && d.linkId > 0L) {
                counts[d.linkId] = (counts[d.linkId] ?: 0) + 1
            }
        }
        counts
    }

    val pendingAll = remember(details, activeBook?.id) {
        ReimbursementEngine.pendingItems(details, activeBook?.id)
    }
    val completedAll = remember(details, activeBook?.id) {
        ReimbursementEngine.completedItems(details, activeBook?.id)
    }
    val hasActiveFilter = filterCriteria.activeFilterCount > 0
    val pending = remember(pendingAll, filterCriteria) {
        if (filterCriteria.activeFilterCount == 0) pendingAll else DetailFilterEngine.filter(pendingAll, filterCriteria)
    }
    val completed = remember(completedAll, filterCriteria) {
        if (filterCriteria.activeFilterCount == 0) completedAll else DetailFilterEngine.filter(completedAll, filterCriteria)
    }
    val shownItems = if (selectedTab == 0) pending else completed
    val totalCents = remember(shownItems, selectedTab) {
        if (selectedTab == 0) {
            shownItems.sumOf { ReimbursementEngine.remainingCents(it) }
        } else {
            shownItems.sumOf { ReimbursementEngine.completedCents(it) }
        }
    }
    val grouped = remember(shownItems, com.kelsuita.starroad.data.Languages.current) {
        shownItems.sortedByDescending { it.timeMs }.groupBy {
            val d = java.time.Instant.ofEpochMilli(it.timeMs).atZone(zone).toLocalDate()
            tr("detail.list.month_title", d.year, d.monthValue)
        }.entries.toList()
    }
    val selectedList = remember(pending, selectedIds) { pending.filter { it.id in selectedIds } }
    val selectedRemainingTotal = remember(selectedList) { selectedList.sumOf { ReimbursementEngine.remainingCents(it) } }

    LaunchedEffect(pending) {
        val valid = pending.mapTo(HashSet()) { it.id }
        selectedIds = selectedIds.intersect(valid)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = if (books.size > 1 && activeBook != null) {
                    "${tr("reimburse.title")} · ${activeBook.name}"
                } else {
                    tr("reimburse.title")
                },
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = isScrolled,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                },
                actions = {
                    if (books.size > 1) {
                        TopBarIconButton(
                            onClick = { showBookPicker = true },
                            icon = iconBook,
                            contentDescription = tr("picker.book.title"),
                        )
                    }
                    TopBarIconButton(
                        onClick = { showFilterSheet = true },
                        icon = iconFilter,
                        contentDescription = tr("common.filter"),
                        tint = if (hasActiveFilter) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                    )
                    if (selectedTab == 0 && pending.isNotEmpty()) {
                        TopBarIconButton(
                            onClick = {
                                selectedIds = if (selectedIds.size == pending.size) emptySet()
                                else pending.mapTo(HashSet()) { it.id }
                            },
                            icon = iconSelectAll,
                            contentDescription = tr("reimburse.select_all"),
                        )
                    }
                    TopBarIconButton(onClick = onOpenSettings, icon = iconSettings, contentDescription = tr("settings.reimburse"), tint = MiuixTheme.colorScheme.onSurface)
                },
            )
        },
        floatingActionButton = {
            if (!(selectedTab == 0 && selectedList.isNotEmpty())) {
                FloatingActionButton(
                    onClick = onCreateReimburseExpense,
                    modifier = Modifier.horizontalCutoutPadding().navigationBarsPadding().padding(bottom = 8.dp),
                ) {
                    Icon(iconAdd, tr("reimburse.add"), tint = MiuixTheme.colorScheme.onPrimary)
                }
            }
        },
        bottomBar = {
            if (selectedTab == 0 && selectedList.isNotEmpty()) {
                Surface(color = MiuixTheme.colorScheme.surfaceContainer) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalCutoutPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                tr("reimburse.selected_count", selectedList.size),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Text(
                                Money.format(selectedRemainingTotal, baseCode, hidden = amountsHidden),
                                style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.Bold),
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                        Button(
                            onClick = { showConfirmSheet = true },
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Text(tr("reimburse.action_confirm"), color = MiuixTheme.colorScheme.onPrimary)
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
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollBehavior))
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = innerPadding.calculateBottomPadding() + 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "bx_tabs") {
                        SegmentedTypeRow(
                            tabs = listOf(tr("reimburse.tab_pending"), tr("reimburse.tab_completed")),
                            selectedIndex = selectedTab,
                            onSelect = {
                                selectedTab = it
                                selectedIds = emptySet()
                            },
                        )
                    }

                    item(key = "bx_summary") {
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
                                        tr(if (selectedTab == 0) "reimburse.total_pending" else "reimburse.total_completed"),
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
                                    text = Money.format(totalCents, baseCode, hidden = amountsHidden),
                                    style = MiuixTheme.textStyles.title2.copy(fontWeight = FontWeight.Bold),
                                    color = if (selectedTab == 0) SettingsAccents.Orange else incomeColor(),
                                )
                            }
                        }
                    }

                    if (grouped.isEmpty()) {
                        item(key = "bx_empty") {
                            Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ColoredSymbolBadge(
                                        icon = iconAccounting,
                                        color = MiuixTheme.colorScheme.tertiaryContainer,
                                        tint = MiuixTheme.colorScheme.onTertiaryContainer,
                                        sizeDp = 44,
                                        iconSizeDp = 24,
                                        cornerDp = 12,
                                    )
                                    Text(
                                        tr(if (selectedTab == 0) "reimburse.empty_pending" else "reimburse.empty_completed"),
                                        style = MiuixTheme.textStyles.body1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    } else {
                        items(grouped, key = { "${selectedTab}_${it.key}" }) { (month, items) ->
                            val isExpanded = expandedGroups[month] ?: true
                            val groupTotal = if (selectedTab == 0) {
                                items.sumOf { ReimbursementEngine.remainingCents(it) }
                            } else {
                                items.sumOf { ReimbursementEngine.completedCents(it) }
                            }
                            val groupIds = items.map { it.id }
                            val groupSelectedCount = groupIds.count { it in selectedIds }
                            val groupToggleState = when {
                                groupSelectedCount == 0 -> ToggleableState.Off
                                groupSelectedCount == groupIds.size -> ToggleableState.On
                                else -> ToggleableState.Indeterminate
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                BasicComponent(
                                    title = month,
                                    startAction = if (selectedTab == 0) {
                                        {
                                            Checkbox(
                                                state = groupToggleState,
                                                onClick = {
                                                    selectedIds = if (groupSelectedCount == groupIds.size) {
                                                        selectedIds - groupIds.toSet()
                                                    } else {
                                                        selectedIds + groupIds
                                                    }
                                                },
                                            )
                                        }
                                    } else {
                                        null
                                    },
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
                                MiuixExpandableContent(expanded = isExpanded) {
                                    items.forEach { item ->
                                        val remain = ReimbursementEngine.remainingCents(item)
                                        val completedAmt = ReimbursementEngine.completedCents(item)
                                        val isForeign = item.currencyId != baseCurrencyId
                                        val itemCode = currencies[item.currencyId]?.code ?: baseCode
                                        val displayAmt = when {
                                            selectedTab == 0 && isForeign -> ReimbursementEngine.remainingCurrencyCents(item)
                                            selectedTab == 0 -> remain
                                            isForeign -> ReimbursementEngine.completedCurrencyCents(item)
                                            else -> completedAmt
                                        }
                                        val checked = item.id in selectedIds
                                        val linkedCount = if (selectedTab == 1 || item.bxAmountCents > 0L) {
                                            linkedCountByOriginId[item.id] ?: 0
                                        } else {
                                            0
                                        }
                                        val sub = buildList {
                                            add(dayFmt.format(Date(item.timeMs)))
                                            accountNames[item.accountId]?.let { add(it) }
                                            if (!item.remark.isNullOrBlank()) add(item.remark)
                                            if (selectedTab == 0 && item.bxAmountCents > 0L) {
                                                add(tr("reimburse.already_paid", Money.format(item.bxAmountCents, baseCode)))
                                            }
                                            if (selectedTab == 1 && linkedCount > 0) {
                                                add(tr("reimburse.linked_count", linkedCount))
                                            }
                                        }.joinToString(" · ")
                                        val catIcon = CategoryIcons.resolve(null, item.smallTypeName, item.bigTypeName, item.detailType)
                                        BasicComponent(
                                            title = item.smallTypeName ?: item.bigTypeName ?: tr("detail.type.expense"),
                                            summary = sub,
                                            startAction = {
                                                if (selectedTab == 0) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    ) {
                                                        Checkbox(
                                                            state = ToggleableState(checked),
                                                            onClick = {
                                                                selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id
                                                            },
                                                        )
                                                        ColoredSymbolBadge(
                                                            icon = catIcon,
                                                            color = SettingsAccents.Orange,
                                                            sizeDp = 30,
                                                            iconSizeDp = 16,
                                                            cornerDp = 8,
                                                        )
                                                    }
                                                } else {
                                                    ColoredSymbolBadge(
                                                        icon = catIcon,
                                                        color = SettingsAccents.Green,
                                                        sizeDp = 30,
                                                        iconSizeDp = 16,
                                                        cornerDp = 8,
                                                    )
                                                }
                                            },
                                            endActions = {
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        Money.format(
                                                            displayAmt,
                                                            if (isForeign) itemCode else baseCode,
                                                            hidden = amountsHidden,
                                                        ),
                                                        style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                                        color = if (selectedTab == 0) SettingsAccents.Orange else incomeColor(),
                                                    )
                                                    if (isForeign && !amountsHidden) {
                                                        Text(
                                                            Money.format(if (selectedTab == 0) remain else completedAmt, baseCode),
                                                            style = MiuixTheme.textStyles.footnote2,
                                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                        )
                                                    }
                                                }
                                                IconButton(onClick = { onEditDetail(item.id) }) {
                                                    Icon(iconEdit, tr("common.edit"), modifier = Modifier.size(18.dp))
                                                }
                                            },
                                            onClick = {
                                                if (selectedTab == 0) {
                                                    selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id
                                                } else {
                                                    inspectedExpense = item
                                                }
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

    ReimbursementConfirmSheet(
        show = showConfirmSheet,
        selected = selectedList,
        totalRemainingCents = selectedRemainingTotal,
        baseCode = baseCode,
        accounts = accounts,
        accountGroups = accountGroups,
        balances = balances,
        currencies = currencies,
        amountsHidden = amountsHidden,
        onToggleAmountsHidden = onToggleAmountsHidden,
        onConfirm = { accId, confirmTimeMs, actualCents, complete, customRemark ->
            showConfirmSheet = false
            val ids = selectedList.map { it.id }
            scope.launch {
                val ok = detailRepository.settleReimbursements(
                    selectedIds = ids,
                    targetAccountId = accId,
                    actualAmountCents = actualCents,
                    confirmTimeMs = confirmTimeMs,
                    complete = complete,
                    customRemark = customRemark,
                )
                if (ok) {
                    selectedIds = emptySet()
                    onShowNotice(tr("reimburse.settled_done"))
                } else {
                    onShowNotice(tr("reimburse.settled_failed"))
                }
            }
        },
        onDismiss = { showConfirmSheet = false },
    )

    BookPickerSheet(
        show = showBookPicker,
        books = books,
        currentBookId = activeBook?.id ?: 0L,
        onSelect = { target ->
            selectedBookId = target.id
            selectedIds = emptySet()
        },
        onDismiss = { showBookPicker = false },
    )

    DetailFilterSheet(
        show = showFilterSheet,
        initial = filterCriteria,
        accounts = accounts,
        smallCategories = smallCategories,
        tags = tags,
        shops = shops,
        onApply = { filterCriteria = it },
        onDismiss = { showFilterSheet = false },
    )

    // Linked reimbursement settlement details sheet
    AppBottomSheet(
        show = inspectedExpense != null,
        title = tr("reimburse.linked_title"),
        onDismissRequest = { inspectedExpense = null },
    ) { sheetPadding ->
        val expense = lastInspectedExpense
        val linked = remember(expense, details) {
            if (expense == null) emptyList() else ReimbursementEngine.linkedSettlementDetails(expense, details)
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().sheetMaxHeight(0.65f),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = sheetPadding.calculateTopPadding() + 8.dp,
                bottom = sheetPadding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (expense != null) {
                item(key = "origin") {
                    val expCode = currencies[expense.currencyId]?.code ?: baseCode
                    val expAmt = if (expense.currencyId != baseCurrencyId) {
                        ReimbursementEngine.completedCurrencyCents(expense)
                    } else {
                        ReimbursementEngine.completedCents(expense)
                    }
                    SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                        BasicComponent(
                            title = expense.smallTypeName ?: expense.bigTypeName ?: tr("detail.type.expense"),
                            summary = listOfNotNull(
                                fullDateFmt.format(Date(expense.timeMs)),
                                accountNames[expense.accountId],
                                expense.remark?.takeIf { it.isNotBlank() },
                            ).joinToString(" · "),
                            endActions = {
                                Text(
                                    Money.format(expAmt, expCode, hidden = amountsHidden),
                                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                    color = expenseColor(),
                                )
                            },
                            onClick = {
                                val id = expense.id
                                inspectedExpense = null
                                onEditDetail(id)
                            },
                        )
                    }
                }
                if (linked.isEmpty()) {
                    item(key = "linked_empty") {
                        SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                            Text(
                                text = tr("reimburse.linked_empty"),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                } else {
                    item(key = "linked_list") {
                        SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                            linked.forEach { row ->
                                val rowCode = currencies[row.currencyId]?.code ?: baseCode
                                val isInc = row.detailType == 1
                                val sign = if (isInc) "+" else "-"
                                BasicComponent(
                                    title = row.smallTypeName ?: row.bigTypeName ?: tr(if (isInc) "detail.type.income" else "detail.type.expense"),
                                    summary = listOfNotNull(
                                        fullDateFmt.format(Date(row.timeMs)),
                                        accountNames[row.accountId],
                                        row.remark?.takeIf { it.isNotBlank() },
                                    ).joinToString(" · "),
                                    endActions = {
                                        Text(
                                            if (amountsHidden) Money.MASKED else "$sign${Money.format(abs(row.amountCents), rowCode)}",
                                            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                            color = if (isInc) incomeColor() else expenseColor(),
                                        )
                                    },
                                    onClick = {
                                        val id = row.id
                                        inspectedExpense = null
                                        onEditDetail(id)
                                    },
                                )
                            }
                        }
                    }
                }
                item(key = "edit_origin_btn") {
                    TextButton(
                        text = tr("reimburse.edit_origin"),
                        onClick = {
                            val id = expense.id
                            inspectedExpense = null
                            onEditDetail(id)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReimbursementConfirmSheet(
    show: Boolean,
    selected: List<DetailEntity>,
    totalRemainingCents: Long,
    baseCode: String,
    accounts: List<AccountEntity>,
    accountGroups: List<AccountGroupEntity>,
    balances: Map<Long, Long>,
    currencies: Map<Int, CurrencyEntity>,
    amountsHidden: Boolean,
    onToggleAmountsHidden: () -> Unit,
    onConfirm: (accountId: Long, timeMs: Long, actualCents: Long, complete: Boolean, customRemark: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val amountInput = rememberTextFieldState()
    val remarkInput = rememberTextFieldState()
    var targetAccountId by remember { mutableLongStateOf(0L) }
    var confirmTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var partialMode by remember { mutableStateOf(false) }
    var showAccountPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    val dayFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }

    LaunchedEffect(show, totalRemainingCents) {
        if (show) {
            amountInput.setTextAndPlaceCursorAtEnd(Money.format(totalRemainingCents, showSymbol = false, grouping = false))
            remarkInput.setTextAndPlaceCursorAtEnd("")
            confirmTimeMs = System.currentTimeMillis()
            partialMode = false
            if (targetAccountId == 0L || accounts.none { it.id == targetAccountId }) {
                targetAccountId = selected.firstOrNull()?.accountId?.takeIf { id -> accounts.any { it.id == id } }
                    ?: accounts.firstOrNull()?.id ?: 0L
            }
        }
    }

    val parsedActual = Money.yuanStringToCents(amountInput.text.toString()) ?: 0L
    val canPartial = selected.size == 1 && parsedActual in 1 until totalRemainingCents
    val targetAcc = accounts.firstOrNull { it.id == targetAccountId }

    AppBottomSheet(
        show = show,
        title = tr("reimburse.confirm_title"),
        onDismissRequest = onDismiss,
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = sheetPadding.calculateTopPadding() + 8.dp, bottom = sheetPadding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetTextField(
                state = amountInput,
                label = tr("reimburse.actual_amount"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )

            SheetTextField(
                state = remarkInput,
                label = tr("reimburse.remark_optional"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )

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
                if (canPartial) {
                    SwitchPreference(
                        title = tr("reimburse.partial_mode"),
                        summary = tr("reimburse.partial_summary", Money.format(totalRemainingCents - parsedActual, baseCode)),
                        checked = partialMode,
                        onCheckedChange = { partialMode = it },
                    )
                }
            }

            val diff = parsedActual - totalRemainingCents
            if (!(canPartial && partialMode) && diff != 0L && parsedActual >= 0L) {
                val hint = if (diff > 0L) {
                    tr("reimburse.diff_income", Money.format(diff, baseCode))
                } else {
                    tr("reimburse.diff_expense", Money.format(-diff, baseCode))
                }
                Text(
                    text = hint,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            Button(
                onClick = {
                    if (targetAccountId > 0L) {
                        onConfirm(
                            targetAccountId,
                            confirmTimeMs,
                            parsedActual.coerceAtLeast(0L),
                            !(canPartial && partialMode),
                            remarkInput.text.toString().trim().ifEmpty { null },
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(tr("reimburse.action_confirm"), color = MiuixTheme.colorScheme.onPrimary)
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
        totalAmountCents = parsedActual,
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
