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
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.ReimbursementEngine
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
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun ReimbursementPage(
    currentBook: BookEntity?,
    details: List<DetailEntity>,
    accounts: List<AccountEntity>,
    accountGroups: List<AccountGroupEntity>,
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
    val isScrolled = listState.canScrollBackward || scrollBehavior.state.overscrollOffset < -1f

    var selectedTab by remember { mutableIntStateOf(0) } // 0 pending, 1 completed
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }
    var showConfirmSheet by remember { mutableStateOf(false) }

    val baseCode = currencies[currentBook?.currencyId ?: 0]?.code ?: "CNY"
    val accountNames = remember(accounts) { accounts.associate { it.id to it.name } }
    val monthFmt = remember { SimpleDateFormat("yyyy年M月", Locale.CHINA) }
    val dayFmt = remember { SimpleDateFormat("MM-dd", Locale.getDefault()) }

    val pending = remember(details, currentBook?.id) {
        ReimbursementEngine.pendingItems(details, currentBook?.id)
    }
    val completed = remember(details, currentBook?.id) {
        ReimbursementEngine.completedItems(details, currentBook?.id)
    }
    val shownItems = if (selectedTab == 0) pending else completed
    val totalCents = remember(shownItems, selectedTab) {
        if (selectedTab == 0) {
            shownItems.sumOf { ReimbursementEngine.remainingCents(it) }
        } else {
            shownItems.sumOf { (it.bxAmountCents.takeIf { b -> b > 0L } ?: (it.amountCents - it.refundAmountCents)).coerceAtLeast(0L) }
        }
    }
    val grouped = remember(shownItems) {
        shownItems.sortedByDescending { it.timeMs }.groupBy { monthFmt.format(Date(it.timeMs)) }.entries.toList()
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
                title = tr("reimburse.title"),
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = isScrolled,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                },
                actions = {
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
                                items.sumOf { (it.bxAmountCents.takeIf { b -> b > 0L } ?: (it.amountCents - it.refundAmountCents)).coerceAtLeast(0L) }
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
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
                                MiuixExpandableContent(expanded = isExpanded) {
                                    items.forEachIndexed { idx, item ->
                                        val remain = ReimbursementEngine.remainingCents(item)
                                        val checked = item.id in selectedIds
                                        val sub = buildList {
                                            add(dayFmt.format(Date(item.timeMs)))
                                            accountNames[item.accountId]?.let { add(it) }
                                            if (!item.remark.isNullOrBlank()) add(item.remark)
                                            if (selectedTab == 0 && item.bxAmountCents > 0L) {
                                                add(tr("reimburse.already_paid", Money.format(item.bxAmountCents, baseCode)))
                                            }
                                        }.joinToString(" · ")
                                        BasicComponent(
                                            title = item.smallTypeName ?: item.bigTypeName ?: tr("detail.type.expense"),
                                            summary = sub,
                                            startAction = {
                                                if (selectedTab == 0) {
                                                    Checkbox(
                                                        state = ToggleableState(checked),
                                                        onClick = {
                                                            selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id
                                                        },
                                                    )
                                                } else {
                                                    ColoredSymbolBadge(
                                                        icon = iconOk,
                                                        color = SettingsAccents.Green,
                                                        sizeDp = 30,
                                                        iconSizeDp = 16,
                                                        cornerDp = 8,
                                                    )
                                                }
                                            },
                                            endActions = {
                                                Text(
                                                    Money.format(
                                                        if (selectedTab == 0) remain else (item.bxAmountCents.takeIf { it > 0L } ?: (item.amountCents - item.refundAmountCents)),
                                                        baseCode,
                                                        hidden = amountsHidden,
                                                    ),
                                                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                                    color = if (selectedTab == 0) SettingsAccents.Orange else incomeColor(),
                                                )
                                                IconButton(onClick = { onEditDetail(item.id) }) {
                                                    Icon(iconEdit, tr("common.edit"), modifier = Modifier.size(18.dp))
                                                }
                                            },
                                            onClick = {
                                                if (selectedTab == 0) {
                                                    selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id
                                                } else {
                                                    onEditDetail(item.id)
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
        onConfirm = { accId, confirmTimeMs, actualCents, complete ->
            showConfirmSheet = false
            val ids = selectedList.map { it.id }
            scope.launch {
                val ok = detailRepository.settleReimbursements(
                    selectedIds = ids,
                    targetAccountId = accId,
                    actualAmountCents = actualCents,
                    confirmTimeMs = confirmTimeMs,
                    complete = complete,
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
    onConfirm: (accountId: Long, timeMs: Long, actualCents: Long, complete: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val amountInput = rememberTextFieldState()
    var targetAccountId by remember { mutableLongStateOf(0L) }
    var confirmTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var partialMode by remember { mutableStateOf(false) }
    var showAccountPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    val dayFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }

    LaunchedEffect(show, totalRemainingCents) {
        if (show) {
            amountInput.setTextAndPlaceCursorAtEnd(Money.format(totalRemainingCents, showSymbol = false, grouping = false))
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
                        onConfirm(targetAccountId, confirmTimeMs, parsedActual.coerceAtLeast(0L), !(canPartial && partialMode))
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
