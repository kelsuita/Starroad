package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.DatePeriods
import com.kelsuita.starroad.domain.DetailFilterEngine
import com.kelsuita.starroad.domain.Money
import io.github.suqi8.coui.kmp.basic.ExpandableGroupArrow
import io.github.suqi8.coui.kmp.basic.ExpandableGroupContent
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun AccountDetailPage(
    account: AccountEntity?,
    allDetails: List<DetailEntity>,
    currencies: Map<Int, CurrencyEntity>,
    balanceCents: Long,
    currentBookId: Long,
    monthStart: Int,
    amountsHidden: Boolean,
    masterRepo: MasterDataRepository,
    onBack: () -> Unit,
    onEditAccount: (Long) -> Unit,
    onEditDetail: (Long) -> Unit,
    onAddRecord: (Long) -> Unit,
    onShowNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.background
    val blurActive = LocalBlurActive.current
    val modalBackdrop = LocalModalBackdrop.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val isScrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0 }
    }

    var showAdjustDialog by remember { mutableStateOf(false) }
    val adjustInput = rememberTextFieldState()
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }

    if (account == null) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = pageBackground,
            topBar = {
                StarroadTopAppBar(
                    title = tr("account.detail.title"),
                    expandable = false,
                    glass = blurActive,
                    pageBackground = pageBackground,
                    backdrop = pageBackdrop,
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(iconBack, tr("common.back"), tint = MiuixTheme.colorScheme.onSurface)
                        }
                    },
                )
            },
        ) { }
        return
    }

    val accCode = currencies[account.currencyId]?.code ?: "CNY"
    val accRate = currencies[account.currencyId]?.rate ?: 1.0
    val relatedDetails = remember(allDetails, account.id) {
        allDetails
            .filter { it.isDeleted == 0 && (it.accountId == account.id || it.account2Id == account.id) }
            .sortedWith(compareByDescending<DetailEntity> { it.timeMs }.thenByDescending { it.id })
    }
    val monthRange = remember(monthStart) { DatePeriods.monthRange(System.currentTimeMillis(), monthStart) }
    val monthSummary = remember(relatedDetails, monthRange) {
        DetailFilterEngine.summarize(relatedDetails.filter { monthRange.contains(it.timeMs) })
    }
    val yearMonthGroups = remember(relatedDetails) { DetailFilterEngine.groupByMonth(relatedDetails) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = account.name,
                expandable = false,
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = isScrolled,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(iconBack, tr("common.back"), tint = MiuixTheme.colorScheme.onSurface)
                    }
                },
                actions = {
                    IconButton(onClick = { onEditAccount(account.id) }) {
                        Icon(iconEdit, tr("account.title_edit"), tint = MiuixTheme.colorScheme.onSurface)
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onAddRecord(account.id) },
                modifier = Modifier.navigationBarsPadding(),
            ) {
                Icon(iconAdd, tr("home.add_record"), tint = MiuixTheme.colorScheme.onPrimary)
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
                        .overScrollVertical()
                        .nestedScroll(scrollBehavior.nestedScrollConnection)
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "header") {
                        Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = accountTypeLabel(account.type),
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Text(
                                    text = Money.format(balanceCents, accCode, hidden = amountsHidden),
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                                if (account.currencyId != 0 && !amountsHidden) {
                                    Text(
                                        text = tr(
                                            "detail.create.converted_hint",
                                            Money.format(Money.convertToBaseCents(balanceCents, accRate), "CNY"),
                                        ),
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                                if (account.type == 2 && (account.billingDate > 0 || account.repayDate > 0)) {
                                    Text(
                                        text = tr("account.detail.billing_repay", account.billingDate, account.repayDate),
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    TextButton(
                                        text = tr("account.detail.adjust_balance"),
                                        onClick = {
                                            adjustInput.setTextAndPlaceCursorAtEnd(
                                                Money.format(balanceCents, showSymbol = false, grouping = false),
                                            )
                                            showAdjustDialog = true
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        text = tr("account.title_edit"),
                                        onClick = { onEditAccount(account.id) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    item(key = "month_sum") {
                        Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(tr("account.detail.month_summary"), style = MiuixTheme.textStyles.body2)
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        text = "+${Money.format(monthSummary.incomeCents, accCode, showSymbol = false, hidden = amountsHidden)}",
                                        color = incomeColor(),
                                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                    )
                                    Text(
                                        text = "-${Money.format(monthSummary.expenseCents, accCode, showSymbol = false, hidden = amountsHidden)}",
                                        color = expenseColor(),
                                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                    )
                                }
                            }
                        }
                    }

                    if (yearMonthGroups.isEmpty()) {
                        item(key = "empty") {
                            Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                                Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        tr("account.detail.empty_details"),
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    } else {
                        items(yearMonthGroups.size, key = { yearMonthGroups[it].key }) { idx ->
                            val group = yearMonthGroups[idx]
                            val expanded = expandedGroups[group.key] ?: (idx == 0)
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                BasicComponent(
                                    modifier = Modifier.semantics {
                                        if (expanded) collapse { expandedGroups[group.key] = false; true }
                                        else expand { expandedGroups[group.key] = true; true }
                                    },
                                    title = tr("detail.list.group_month_label", group.year, group.month ?: 1),
                                    summary = tr(
                                        "detail.list.day_summary",
                                        Money.format(group.incomeCents, accCode, showSymbol = false, hidden = amountsHidden),
                                        Money.format(group.expenseCents, accCode, showSymbol = false, hidden = amountsHidden),
                                    ),
                                    onClick = { expandedGroups[group.key] = !expanded },
                                    endActions = {
                                        ExpandableGroupArrow(
                                            expanded = expanded,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    },
                                )
                                ExpandableGroupContent(expanded = expanded) {
                                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                    group.items.forEachIndexed { i, d ->
                                        DetailListRow(
                                            detail = d,
                                            accountName = account.name,
                                            currencyCode = currencies[d.currencyId]?.code ?: accCode,
                                            amountsHidden = amountsHidden,
                                            onClick = { onEditDetail(d.id) },
                                        )
                                        if (i < group.items.lastIndex) {
                                            HorizontalDivider(Modifier.padding(start = 62.dp, end = 16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Balance adjustment dialog
    if (blurActive && modalBackdrop != null) {
        GlassDialog(
            show = showAdjustDialog,
            title = tr("account.detail.adjust_balance"),
            summary = tr("account.detail.adjust_hint"),
            backdrop = modalBackdrop,
            onDismissRequest = { showAdjustDialog = false },
        ) {
            GlassCard {
                GlassTextField(
                    state = adjustInput,
                    label = tr("account.detail.target_balance"),
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassDialogButton({ showAdjustDialog = false }, Modifier.weight(1f), role = GlassDialogButtonRole.Normal) {
                    Text(tr("common.cancel"), style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    {
                        val target = Money.yuanStringToCents(adjustInput.text.toString())
                        if (target != null) {
                            scope.launch {
                                masterRepo.adjustAccountBalance(
                                    accountId = account.id,
                                    currencyId = account.currencyId,
                                    targetCents = target,
                                    currentCents = balanceCents,
                                    bookId = currentBookId,
                                )
                                showAdjustDialog = false
                                onShowNotice(tr("common.saved"))
                            }
                        }
                    },
                    Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                ) {
                    Text(tr("common.confirm"), style = MiuixTheme.textStyles.button)
                }
            }
        }
    } else {
        OverlayDialog(
            show = showAdjustDialog,
            title = tr("account.detail.adjust_balance"),
            summary = tr("account.detail.adjust_hint"),
            onDismissRequest = { showAdjustDialog = false },
        ) {
            GlassTextField(
                state = adjustInput,
                label = tr("account.detail.target_balance"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val target = Money.yuanStringToCents(adjustInput.text.toString())
                    if (target != null) {
                        scope.launch {
                            masterRepo.adjustAccountBalance(
                                accountId = account.id,
                                currencyId = account.currencyId,
                                targetCents = target,
                                currentCents = balanceCents,
                                bookId = currentBookId,
                            )
                            showAdjustDialog = false
                            onShowNotice(tr("common.saved"))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(tr("common.confirm"), color = MiuixTheme.colorScheme.onPrimary)
            }
        }
    }
}
