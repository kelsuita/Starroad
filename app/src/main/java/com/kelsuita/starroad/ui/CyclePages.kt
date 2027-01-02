package com.kelsuita.starroad.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import com.kelsuita.starroad.sync.ChinaHolidayService
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.AccountGroupEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.CyclePlanEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.repo.CycleRepository
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.repo.MasterDataRules
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.CycleEngine
import com.kelsuita.starroad.domain.InstallmentOverride
import com.kelsuita.starroad.domain.MemberSplitCodec
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.TagCodec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun CycleListPage(
    plans: List<CyclePlanEntity>,
    accounts: List<AccountEntity>,
    currencies: Map<Int, CurrencyEntity>,
    cycleRepository: CycleRepository,
    filterAccountId: Long? = null,
    initialTab: Int = 0,
    onBack: () -> Unit,
    onCreatePlan: (Int) -> Unit,
    onEditPlan: (Long, Int) -> Unit,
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

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) } // 0 all, 1 periodic, 2 installment
    var showCreateSheet by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<CyclePlanEntity?>(null) }
    var scheduleTargetId by remember { mutableStateOf<Long?>(null) }
    val scheduleTarget = remember(scheduleTargetId, plans) {
        scheduleTargetId?.let { id -> plans.firstOrNull { it.id == id } }
    }
    var deleteTarget by remember { mutableStateOf<CyclePlanEntity?>(null) }
    var repayTarget by remember { mutableStateOf<CyclePlanEntity?>(null) }
    var editPeriodPlanId by remember { mutableStateOf<Long?>(null) }
    val editPeriodPlan = remember(editPeriodPlanId, plans) {
        editPeriodPlanId?.let { id -> plans.firstOrNull { it.id == id } }
    }
    var editPeriodIndex by remember { mutableIntStateOf(-1) }
    val editPeriodPrincipalState = rememberTextFieldState()
    val editPeriodFeeState = rememberTextFieldState()
    var finishedExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val generated = runCatching { cycleRepository.runDueCycles() }.getOrDefault(0)
        if (generated > 0) {
            onShowNotice(tr("cycle.auto_generated", generated))
        }
    }

    val accountNames = rememberAccountNames(accounts)
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }

    val accountScopedPlans = remember(plans, filterAccountId) {
        if (filterAccountId == null) plans else plans.filter { it.accountId == filterAccountId || it.account2Id == filterAccountId }
    }
    val filtered = remember(accountScopedPlans, selectedTab) {
        when (selectedTab) {
            1 -> accountScopedPlans.filter { !CycleEngine.isInstallment(it.cycleType) }
            2 -> accountScopedPlans.filter { CycleEngine.isInstallment(it.cycleType) }
            else -> accountScopedPlans
        }
    }
    val activePlans = remember(filtered) { filtered.filter { !CycleEngine.isFinished(it) } }
    val finishedPlans = remember(filtered) { filtered.filter { CycleEngine.isFinished(it) } }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("cycle.title"),
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = isScrolled,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateSheet = true },
                modifier = Modifier.fabSafePadding(),
            ) {
                Icon(iconAdd, tr("cycle.create"), tint = MiuixTheme.colorScheme.onPrimary)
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
                    item(key = "cycle_tabs") {
                        SegmentedTypeRow(
                            tabs = listOf(
                                tr("cycle.tab.all"),
                                tr("cycle.tab.normal"),
                                tr("cycle.tab.installment"),
                            ),
                            selectedIndex = selectedTab,
                            onSelect = { selectedTab = it },
                        )
                    }

                    if (activePlans.isEmpty() && finishedPlans.isEmpty()) {
                        item(key = "cycle_empty") {
                            Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ColoredSymbolBadge(
                                        icon = iconRefresh,
                                        color = MiuixTheme.colorScheme.tertiaryContainer,
                                        tint = MiuixTheme.colorScheme.onTertiaryContainer,
                                        sizeDp = 44,
                                        iconSizeDp = 24,
                                        cornerDp = 12,
                                    )
                                    Text(
                                        text = tr("cycle.empty_title"),
                                        style = MiuixTheme.textStyles.headline2,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = tr("cycle.empty_summary"),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    } else {
                        if (activePlans.isNotEmpty()) {
                            item(key = "cycle_active_title") {
                                SmallTitle(
                                    text = tr("cycle.section_active", activePlans.size),
                                    insideMargin = SectionTitlePadding,
                                )
                            }
                            items(activePlans, key = { "active_${it.id}" }) { plan ->
                                CyclePlanCard(
                                    plan = plan,
                                    accountName = accountNames[plan.accountId].orEmpty(),
                                    currencyCode = currencies[plan.currencyId]?.code ?: "CNY",
                                    dateFmt = dateFmt,
                                    finished = false,
                                    onClick = { actionTarget = plan },
                                )
                            }
                        }

                        if (finishedPlans.isNotEmpty()) {
                            item(key = "cycle_finished_group") {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = AppCardRadius,
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                    BasicComponent(
                                        title = tr("cycle.section_finished", finishedPlans.size),
                                        onClick = { finishedExpanded = !finishedExpanded },
                                        endActions = {
                                            MiuixExpandArrow(
                                                expanded = finishedExpanded,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        },
                                    )
                                    MiuixExpandableContent(expanded = finishedExpanded) {
                                        finishedPlans.forEachIndexed { idx, plan ->
                                            val code = currencies[plan.currencyId]?.code ?: "CNY"
                                            BasicComponent(
                                                title = plan.name,
                                                summary = cycleTypeLabel(plan.cycleType) + " · " +
                                                    if (CycleEngine.isInstallment(plan.cycleType)) {
                                                        tr("cycle.progress", plan.executedCount, plan.totalCount)
                                                    } else {
                                                        tr("cycle.executed_count", plan.executedCount)
                                                    },
                                                startAction = {
                                                    ColoredSymbolBadge(
                                                        icon = cycleTypeIcon(plan.cycleType),
                                                        color = SettingsAccents.Gray,
                                                        sizeDp = 34,
                                                        iconSizeDp = 18,
                                                        cornerDp = 10,
                                                    )
                                                },
                                                endActions = {
                                                    Text(
                                                        text = Money.format(plan.amountCents, code),
                                                        style = MiuixTheme.textStyles.body2,
                                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                    )
                                                },
                                                onClick = { actionTarget = plan },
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
    }

    // Create type chooser sheet
    AppBottomSheet(
        show = showCreateSheet,
        title = tr("cycle.create_choose_title"),
        onDismissRequest = { showCreateSheet = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                listOf(
                    Triple(CycleEngine.CYCLE_NORMAL, "cycle.type.normal", "cycle.type.normal_desc"),
                    Triple(CycleEngine.CYCLE_CONSUME_INSTALLMENT, "cycle.type.consume_installment", "cycle.type.consume_installment_desc"),
                    Triple(CycleEngine.CYCLE_BILL_INSTALLMENT, "cycle.type.bill_installment", "cycle.type.bill_installment_desc"),
                    Triple(CycleEngine.CYCLE_FAMILY_RESET, "cycle.type.family_reset", "cycle.type.family_reset_desc"),
                ).forEach { (type, titleKey, descKey) ->
                    BasicComponent(
                        title = tr(titleKey),
                        summary = tr(descKey),
                        startAction = {
                            ColoredSymbolBadge(
                                icon = cycleTypeIcon(type),
                                color = cycleTypeColor(type),
                                sizeDp = 36,
                                iconSizeDp = 18,
                                cornerDp = 10,
                            )
                        },
                        onClick = {
                            showCreateSheet = false
                            onCreatePlan(type)
                        },
                    )
                }
            }
        }
    }

    // Plan actions sheet (retain last non-null snapshot during exit animation)
    var lastAction by remember { mutableStateOf<CyclePlanEntity?>(null) }
    if (actionTarget != null) lastAction = actionTarget
    val currentAction = actionTarget ?: lastAction
    AppBottomSheet(
        show = actionTarget != null,
        title = currentAction?.name.orEmpty(),
        onDismissRequest = { actionTarget = null },
    ) { sheetPadding ->
        if (currentAction != null) {
            val isFinished = CycleEngine.isFinished(currentAction)
            val isInst = CycleEngine.isInstallment(currentAction.cycleType)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 12.dp,
                        end = 12.dp,
                        top = sheetPadding.calculateTopPadding() + 8.dp,
                        bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                    ),
            ) {
                SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    if (!isFinished) {
                        BasicComponent(
                            title = tr(if (currentAction.isPaused != 0) "cycle.action.resume" else "cycle.action.pause"),
                            onClick = {
                                actionTarget = null
                                scope.launch {
                                    cycleRepository.setPaused(currentAction.id, currentAction.isPaused == 0)
                                    onShowNotice(tr(if (currentAction.isPaused != 0) "cycle.resumed" else "cycle.paused"))
                                }
                            },
                        )
                        if (currentAction.isPaused == 0) {
                            BasicComponent(
                                title = tr("cycle.action.run_now"),
                                summary = tr("cycle.action.run_now_summary"),
                                onClick = {
                                    actionTarget = null
                                    scope.launch {
                                        val ok = cycleRepository.executeNextNow(currentAction.id)
                                        onShowNotice(tr(if (ok) "cycle.run_now_done" else "cycle.run_now_failed"))
                                    }
                                },
                            )
                        }
                        if (isInst) {
                            BasicComponent(
                                title = tr("cycle.schedule.title"),
                                summary = tr("cycle.schedule.summary"),
                                onClick = {
                                    actionTarget = null
                                    scheduleTargetId = currentAction.id
                                },
                            )
                            BasicComponent(
                                title = tr("cycle.action.early_repay"),
                                summary = tr("cycle.action.early_repay_summary"),
                                onClick = {
                                    actionTarget = null
                                    repayTarget = currentAction
                                },
                            )
                        }
                    }
                    BasicComponent(
                        title = tr("common.edit"),
                        onClick = {
                            actionTarget = null
                            onEditPlan(currentAction.id, currentAction.cycleType)
                        },
                    )
                    BasicComponent(
                        title = tr("common.delete"),
                        onClick = {
                            actionTarget = null
                            deleteTarget = currentAction
                        },
                    )
                }
            }
        }
    }

    // Installment per-period schedule viewer sheet
    var lastSchedule by remember { mutableStateOf<CyclePlanEntity?>(null) }
    if (scheduleTarget != null) lastSchedule = scheduleTarget
    val currentSchedule = scheduleTarget ?: lastSchedule
    AppBottomSheet(
        show = scheduleTarget != null,
        title = tr("cycle.schedule.sheet_title", currentSchedule?.name.orEmpty()),
        onDismissRequest = { scheduleTargetId = null },
    ) { sheetPadding ->
        if (currentSchedule != null) {
            val periods = remember(currentSchedule) { CycleEngine.installmentSchedule(currentSchedule) }
            val code = currencies[currentSchedule.currencyId]?.code ?: "CNY"
            LazyColumn(
                overscrollEffect = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .sheetMaxHeight(0.72f)
                    .padding(
                        start = 12.dp,
                        end = 12.dp,
                        top = sheetPadding.calculateTopPadding() + 8.dp,
                        bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                    )
                    .overScrollVertical(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(periods.size, key = { periods[it].index }) { idx ->
                    val p = periods[idx]
                    val periodNo = p.index + 1
                    val executed = periodNo <= currentSchedule.executedCount
                    SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                        BasicComponent(
                            title = tr("cycle.schedule.period_title", periodNo, periods.size, dateFmt.format(Date(p.dueTimeMs))),
                            summary = buildString {
                                append(tr("cycle.schedule.principal", Money.format(p.principalCents, code)))
                                if (p.feeCents > 0L) append(tr("cycle.schedule.fee", Money.format(p.feeCents, code)))
                            },
                            endActions = {
                                Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                                    Text(
                                        text = Money.format(p.principalCents + p.feeCents, code),
                                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (executed) tr("cycle.schedule.executed") else tr("cycle.schedule.pending"),
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = if (executed) SettingsAccents.Green else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            },
                            onClick = {
                                if (!executed) {
                                    editPeriodPlanId = currentSchedule.id
                                    editPeriodIndex = p.index
                                    editPeriodPrincipalState.setTextAndPlaceCursorAtEnd(
                                        Money.format(p.principalCents, showSymbol = false, grouping = false),
                                    )
                                    editPeriodFeeState.setTextAndPlaceCursorAtEnd(
                                        Money.format(p.feeCents, showSymbol = false, grouping = false),
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    var lastEditPeriodPlan by remember { mutableStateOf<CyclePlanEntity?>(null) }
    LaunchedEffect(editPeriodPlan) {
        if (editPeriodPlan != null) lastEditPeriodPlan = editPeriodPlan
    }
    AppBottomSheet(
        show = editPeriodPlan != null,
        title = tr("cycle.period_edit_title", editPeriodIndex + 1),
        onDismissRequest = { editPeriodPlanId = null },
    ) { sheetPadding ->
        val plan = editPeriodPlan ?: lastEditPeriodPlan
        if (plan != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .sheetMaxHeight(0.75f)
                    .overScrollVertical()
                    .verticalScroll(rememberScrollState(), overscrollEffect = null)
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = sheetPadding.calculateTopPadding() + 8.dp,
                        bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SheetTextField(
                    state = editPeriodPrincipalState,
                    label = tr("cycle.field.principal"),
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                SheetTextField(
                    state = editPeriodFeeState,
                    label = tr("cycle.field.fee"),
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        val principal = Money.yuanStringToCents(editPeriodPrincipalState.text.toString())
                            ?.coerceAtLeast(0L) ?: 0L
                        val fee = Money.yuanStringToCents(editPeriodFeeState.text.toString())
                            ?.coerceAtLeast(0L) ?: 0L
                        val overrides = CycleEngine.parseCustomSchedule(plan.customScheduleJson).toMutableMap()
                        overrides[editPeriodIndex] = InstallmentOverride(principal, fee)
                        val json = overrides.entries.sortedBy { it.key }.joinToString(
                            prefix = "[",
                            postfix = "]",
                        ) { (idx, ov) ->
                            buildString {
                                append("{\"index\":")
                                append(idx)
                                ov.principalCents?.let { append(",\"principalCents\":").append(it) }
                                ov.feeCents?.let { append(",\"feeCents\":").append(it) }
                                append("}")
                            }
                        }
                        editPeriodPlanId = null
                        scope.launch {
                            runCatching {
                                cycleRepository.savePlan(
                                    plan.copy(customScheduleJson = json),
                                    executeImmediately = false,
                                )
                            }.onSuccess {
                                onShowNotice(tr("common.saved"))
                            }.onFailure {
                                onShowNotice(it.message ?: tr("cycle.save_failed"))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                }
            }
        }
    }

    AppConfirmDialog(
        show = repayTarget != null,
        title = tr("cycle.action.early_repay"),
        summary = tr("cycle.early_repay_confirm"),
        confirmText = tr("common.confirm"),
        onConfirm = {
            val target = repayTarget ?: return@AppConfirmDialog
            repayTarget = null
            scope.launch {
                val ok = cycleRepository.earlyRepayInstallment(target.id)
                onShowNotice(tr(if (ok) "cycle.early_repay_done" else "cycle.run_now_failed"))
            }
        },
        onDismissRequest = { repayTarget = null },
    )

    AppConfirmDialog(
        show = deleteTarget != null,
        title = tr("cycle.delete_title"),
        summary = tr("cycle.delete_summary"),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            val target = deleteTarget ?: return@AppConfirmDialog
            deleteTarget = null
            scope.launch {
                cycleRepository.softDelete(target.id)
                onShowNotice(tr("common.deleted"))
            }
        },
        onDismissRequest = { deleteTarget = null },
    )
}

@Composable
private fun CyclePlanCard(
    plan: CyclePlanEntity,
    accountName: String,
    currencyCode: String,
    dateFmt: SimpleDateFormat,
    finished: Boolean,
    onClick: () -> Unit,
) {
    val isInst = CycleEngine.isInstallment(plan.cycleType)
    val subParts = buildList {
        add(cycleTypeLabel(plan.cycleType))
        if (plan.isPaused != 0) add(tr("cycle.status_paused"))
        if (accountName.isNotBlank()) add(accountName)
        add(frequencyLabel(plan.frequencyType, plan.customIntervalDays))
        if (!finished && plan.nextRunTimeMs > 0L) {
            add(tr("cycle.next_run", dateFmt.format(Date(plan.nextRunTimeMs))))
        }
    }
    val remaining = if (isInst) CycleEngine.remainingCreditCommitmentCents(plan) else 0L

    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(0.dp),
    ) {
        BasicComponent(
            title = plan.name,
            summary = subParts.joinToString(" · "),
            startAction = {
                ColoredSymbolBadge(
                    icon = cycleTypeIcon(plan.cycleType),
                    color = if (plan.isPaused != 0) SettingsAccents.Gray else cycleTypeColor(plan.cycleType),
                    sizeDp = 36,
                    iconSizeDp = 18,
                    cornerDp = 10,
                )
            },
            endActions = {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Money.format(plan.amountCents, currencyCode),
                        style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    Text(
                        text = if (isInst) {
                            if (remaining > 0L) {
                                "${tr("cycle.progress", plan.executedCount, plan.totalCount)} · ${Money.format(remaining, currencyCode)}"
                            } else {
                                tr("cycle.progress", plan.executedCount, plan.totalCount)
                            }
                        } else {
                            tr("cycle.executed_count", plan.executedCount)
                        },
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                }
            },
            onClick = onClick,
        )
    }
}

private data class CycleEditFormSnapshot(
    val name: String,
    val amount: String,
    val fee: String,
    val count: String,
    val customDays: String,
    val remark: String,
    val preferential: String,
    val interest: String,
    val detailType: Int,
    val currencyId: Int,
    val selectedBigId: Long,
    val selectedSmallId: Long,
    val selectedAccountId: Long,
    val selectedAccount2Id: Long,
    val frequencyType: Int,
    val startTimeMs: Long,
    val endMode: Int,
    val endTimeMs: Long,
    val handlingFeeMode: Int,
    val remainderMode: Int,
    val feeInCreditLimit: Boolean,
    val includeRemainingInAccount: Boolean,
    val isNotInclude: Boolean,
    val isReimbursement: Boolean,
    val isPre: Boolean,
    val bx: Int,
    val outIncludeHandlingFee: Boolean,
    val selectedTagIds: List<Long>,
    val selectedMemberId: Long,
)

@Composable
internal fun CycleEditPage(
    planId: Long?,
    initialCycleType: Int,
    currentBook: BookEntity?,
    accounts: List<AccountEntity>,
    accountGroups: List<AccountGroupEntity>,
    balances: Map<Long, Long>,
    currencies: Map<Int, CurrencyEntity>,
    bigCategories: List<CategoryBigEntity>,
    smallCategories: List<CategorySmallEntity>,
    tags: List<TagEntity> = emptyList(),
    members: List<MemberEntity> = emptyList(),
    plans: List<CyclePlanEntity>,
    amountsHidden: Boolean,
    onToggleAmountsHidden: () -> Unit,
    cycleRepository: CycleRepository,
    masterRepo: MasterDataRepository? = null,
    onOpenCategoryManage: ((Int) -> Unit)? = null,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()

    val existing = remember(planId, plans) { planId?.let { id -> plans.firstOrNull { it.id == id } } }
    val cycleType = existing?.cycleType ?: initialCycleType.coerceIn(0, 3)
    val isInst = CycleEngine.isInstallment(cycleType)
    val isFamily = cycleType == CycleEngine.CYCLE_FAMILY_RESET

    val nameState = rememberTextFieldState(existing?.name.orEmpty())
    val amountState = rememberTextFieldState(
        existing?.let { Money.format(it.amountCents, showSymbol = false, grouping = false) }.orEmpty(),
    )
    val feeState = rememberTextFieldState(
        existing?.takeIf { it.handlingFeeCents > 0L }
            ?.let { Money.format(it.handlingFeeCents, showSymbol = false, grouping = false) }.orEmpty(),
    )
    val countState = rememberTextFieldState((existing?.totalCount?.takeIf { it > 0 } ?: 12).toString())
    val customDaysState = rememberTextFieldState((existing?.customIntervalDays?.takeIf { it > 0 } ?: 10).toString())
    val remarkState = rememberTextFieldState(existing?.remark.orEmpty())

    var detailType by remember { mutableIntStateOf(existing?.detailType ?: if (isFamily) 4 else 0) }
    var currencyId by remember { mutableIntStateOf(existing?.currencyId ?: currentBook?.currencyId ?: 0) }
    var selectedBigId by remember { mutableLongStateOf(existing?.bigTypeId ?: 0L) }
    var selectedSmallId by remember { mutableLongStateOf(existing?.smallTypeId ?: 0L) }
    var selectedAccountId by remember { mutableLongStateOf(existing?.accountId ?: 0L) }
    var selectedAccount2Id by remember { mutableLongStateOf(existing?.account2Id ?: 0L) }
    var frequencyType by remember { mutableIntStateOf(existing?.frequencyType ?: CycleEngine.FREQ_MONTHLY) }
    var startTimeMs by remember { mutableLongStateOf(existing?.startTimeMs?.takeIf { it > 0L } ?: System.currentTimeMillis()) }
    var endMode by remember { mutableIntStateOf(existing?.endMode ?: if (isInst) CycleEngine.END_BY_COUNT else CycleEngine.END_NEVER) }
    var endTimeMs by remember { mutableLongStateOf(existing?.endTimeMs?.takeIf { it > 0L } ?: (System.currentTimeMillis() + 30L * 86_400_000L)) }
    var handlingFeeMode by remember { mutableIntStateOf(existing?.handlingFeeMode ?: 0) }
    var remainderMode by remember { mutableIntStateOf(existing?.remainderMode ?: 0) }
    var feeInCreditLimit by remember { mutableStateOf((existing?.feeInCreditLimit ?: 1) != 0) }
    var includeRemainingInAccount by remember { mutableStateOf((existing?.includeRemainingInAccount ?: 1) != 0) }
    var isNotInclude by remember { mutableStateOf((existing?.isNotInclude ?: 0) != 0) }
    var isReimbursement by remember { mutableStateOf((existing?.isReimbursement ?: 0) != 0) }
    var isPre by remember { mutableStateOf((existing?.isPre ?: 0) != 0) }
    var bx by remember { mutableIntStateOf(existing?.bx ?: 0) }
    var outIncludeHandlingFee by remember { mutableStateOf((existing?.outIncludeHandlingFee ?: 1) != 0) }
    val preferentialState = rememberTextFieldState(
        existing?.preferentialCents?.takeIf { it > 0L }
            ?.let { Money.format(it, showSymbol = false, grouping = false) }.orEmpty(),
    )
    val interestState = rememberTextFieldState(
        existing?.interestCents?.takeIf { it > 0L }
            ?.let { Money.format(it, showSymbol = false, grouping = false) }.orEmpty(),
    )
    var selectedTagIds by remember { mutableStateOf(TagCodec.parseTagIds(existing?.tagIds, existing?.tagId ?: 0L)) }
    val initialMemberId = remember(existing?.id) {
        Regex("\"memberId\"\\s*:\\s*(\\d+)").find(existing?.memberAmount.orEmpty())
            ?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
    }
    var selectedMemberId by remember { mutableLongStateOf(initialMemberId) }

    var showCategoryPicker by remember { mutableStateOf(false) }
    var showAccountPicker by remember { mutableStateOf(false) }
    var pickingAccount2 by remember { mutableStateOf(false) }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showFreqSheet by remember { mutableStateOf(false) }
    var showTagPicker by remember { mutableStateOf(false) }
    var showMemberPicker by remember { mutableStateOf(false) }

    val prioritizedAccounts = remember(accounts, isInst) {
        if (isInst) accounts.sortedByDescending { if (it.type == 2) 1 else 0 } else accounts
    }
    LaunchedEffect(prioritizedAccounts, existing) {
        if (existing == null && selectedAccountId == 0L && prioritizedAccounts.isNotEmpty()) {
            selectedAccountId = prioritizedAccounts.first().id
        }
    }
    val typedBigs = remember(bigCategories, detailType) {
        bigCategories.filter { it.detailType == detailType && it.isDeleted == 0 }
    }
    val typedSmalls = remember(smallCategories, detailType) {
        smallCategories.filter { it.detailType == detailType && it.isDeleted == 0 }
    }
    LaunchedEffect(typedSmalls, detailType, cycleType) {
        if (!isFamily && cycleType != CycleEngine.CYCLE_BILL_INSTALLMENT && detailType in 0..1 && typedSmalls.none { it.id == selectedSmallId }) {
            val first = typedSmalls.firstOrNull()
            selectedSmallId = first?.id ?: 0L
            selectedBigId = first?.bigTypeId ?: 0L
        }
    }

    fun formSnapshot() = CycleEditFormSnapshot(
        name = nameState.text.toString(),
        amount = amountState.text.toString(),
        fee = feeState.text.toString(),
        count = countState.text.toString(),
        customDays = customDaysState.text.toString(),
        remark = remarkState.text.toString(),
        preferential = preferentialState.text.toString(),
        interest = interestState.text.toString(),
        detailType = detailType,
        currencyId = currencyId,
        selectedBigId = selectedBigId,
        selectedSmallId = selectedSmallId,
        selectedAccountId = selectedAccountId,
        selectedAccount2Id = selectedAccount2Id,
        frequencyType = frequencyType,
        startTimeMs = startTimeMs,
        endMode = endMode,
        endTimeMs = endTimeMs,
        handlingFeeMode = handlingFeeMode,
        remainderMode = remainderMode,
        feeInCreditLimit = feeInCreditLimit,
        includeRemainingInAccount = includeRemainingInAccount,
        isNotInclude = isNotInclude,
        isReimbursement = isReimbursement,
        isPre = isPre,
        bx = bx,
        outIncludeHandlingFee = outIncludeHandlingFee,
        selectedTagIds = selectedTagIds,
        selectedMemberId = selectedMemberId,
    )
    var initialFormSnapshot by remember(planId) { mutableStateOf<CycleEditFormSnapshot?>(null) }
    val cycleBaselineReady = planId != null ||
        ((isFamily || cycleType == CycleEngine.CYCLE_BILL_INSTALLMENT || selectedSmallId != 0L || smallCategories.isEmpty()) &&
            (selectedAccountId != 0L || accounts.isEmpty()))
    LaunchedEffect(planId, cycleBaselineReady) {
        if (cycleBaselineReady && initialFormSnapshot == null) {
            withFrameNanos { }
            initialFormSnapshot = formSnapshot()
        }
    }
    val hasUnsavedChanges = initialFormSnapshot != null && formSnapshot() != initialFormSnapshot
    val requestExit = rememberUnsavedChangesExitGuard(hasUnsavedChanges, onBack)

    val dayFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    val selectedSmall = smallCategories.firstOrNull { it.id == selectedSmallId }
    val selectedBig = bigCategories.firstOrNull { it.id == selectedBigId }
    val selectedAcc1 = accounts.firstOrNull { it.id == selectedAccountId }
    val selectedAcc2 = accounts.firstOrNull { it.id == selectedAccount2Id }
    val currencyCode = currencies[currencyId]?.code ?: "CNY"

    val parsedAmount = Money.yuanStringToCents(amountState.text.toString())
    val parsedFee = Money.yuanStringToCents(feeState.text.toString()) ?: 0L
    val parsedCount = countState.text.toString().toIntOrNull()?.coerceIn(1, 360) ?: 12
    val parsedCustomDays = customDaysState.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 1
    val parsedPreferential = Money.yuanStringToCents(preferentialState.text.toString())?.coerceAtLeast(0L) ?: 0L
    val parsedInterest = Money.yuanStringToCents(interestState.text.toString())?.coerceAtLeast(0L) ?: 0L

    val previewPlan = remember(
        cycleType, parsedAmount, parsedFee, parsedCount, handlingFeeMode, remainderMode, frequencyType, startTimeMs,
    ) {
        CyclePlanEntity(
            bookId = currentBook?.id ?: 1L,
            cycleType = cycleType,
            name = "preview",
            amountCents = (parsedAmount ?: 0L).coerceAtLeast(0L),
            handlingFeeCents = parsedFee.coerceAtLeast(0L),
            handlingFeeMode = handlingFeeMode,
            remainderMode = remainderMode,
            totalCount = parsedCount,
            frequencyType = frequencyType,
            startTimeMs = startTimeMs,
            nextRunTimeMs = startTimeMs,
            endMode = CycleEngine.END_BY_COUNT,
        )
    }
    val previewSchedule = remember(previewPlan, isInst, parsedAmount) {
        if (isInst && (parsedAmount ?: 0L) > 0L) CycleEngine.installmentSchedule(previewPlan) else emptyList()
    }

    var savingCycle by remember { mutableStateOf(false) }

    fun submit() {
        if (savingCycle) return
        val amt = parsedAmount
        val amtOk = if (isFamily) amt != null && amt >= 0L else amt != null && amt > 0L
        if (!amtOk) {
            onShowNotice(tr("detail.error.invalid_amount"))
            return
        }
        if (selectedAccountId <= 0L) {
            onShowNotice(tr("detail.error.missing_account"))
            return
        }
        if (cycleType == CycleEngine.CYCLE_NORMAL && detailType in 2..3 && (selectedAccount2Id <= 0L || selectedAccount2Id == selectedAccountId)) {
            onShowNotice(tr("detail.error.same_account"))
            return
        }
        val finalName = nameState.text.toString().trim().ifEmpty {
            selectedSmall?.name ?: cycleTypeLabel(cycleType)
        }
        val finalAmt = amt!!
        val resolvedTags = selectedTagIds.mapNotNull { id -> tags.firstOrNull { it.id == id } }
        val tagIdsCsv = TagCodec.encodeTagIds(selectedTagIds)
        val tagNameCsv = resolvedTags.joinToString(",") { it.name }.ifEmpty { null }
        val memberAmountJson = when {
            isFamily || detailType !in 0..1 -> null
            selectedMemberId == initialMemberId && finalAmt == existing?.amountCents -> existing?.memberAmount
            selectedMemberId == initialMemberId && existing?.memberAmount != null && MemberSplitCodec.encodesMultipleMembers(existing.memberAmount) -> {
                val oldTotal = existing.amountCents
                if (oldTotal > 0L) {
                    val splits = MemberSplitCodec.parseCents(existing.memberAmount)
                    var running = 0L
                    val rescaled = splits.mapIndexed { idx, (mid, cents) ->
                        val nextCents = if (idx == splits.lastIndex) {
                            (finalAmt - running).coerceAtLeast(0L)
                        } else {
                            ((cents.toDouble() / oldTotal.toDouble()) * finalAmt.toDouble()).toLong().coerceAtLeast(0L)
                        }
                        running += nextCents
                        mid to nextCents
                    }
                    MemberSplitCodec.encodeMulti(rescaled)
                } else {
                    existing.memberAmount
                }
            }
            selectedMemberId > 0L -> MemberSplitCodec.encodeSingle(selectedMemberId, finalAmt)
            else -> null
        }
        val entity = CyclePlanEntity(
            id = existing?.id ?: 0L,
            bookId = existing?.bookId ?: (currentBook?.id ?: 1L),
            cycleType = cycleType,
            name = finalName,
            detailType = when (cycleType) {
                CycleEngine.CYCLE_FAMILY_RESET -> 4
                CycleEngine.CYCLE_BILL_INSTALLMENT -> 4
                CycleEngine.CYCLE_CONSUME_INSTALLMENT -> 0
                else -> detailType
            },
            isNotInclude = if (isNotInclude) 1 else 0,
            isReimbursement = if (isReimbursement) 1 else 0,
            bx = if (cycleType == CycleEngine.CYCLE_NORMAL && detailType == 0 && !isPre) bx else 0,
            isPre = if (isPre) 1 else 0,
            amountCents = finalAmt,
            currencyId = currencyId,
            bigTypeId = if (isFamily) 0L else selectedBigId,
            bigTypeName = if (isFamily) null else selectedBig?.name,
            smallTypeId = if (isFamily) 0L else selectedSmallId,
            smallTypeName = if (isFamily) null else selectedSmall?.name,
            accountId = selectedAccountId,
            account2Id = if (cycleType == CycleEngine.CYCLE_NORMAL && detailType in 2..3) selectedAccount2Id else 0L,
            tagId = selectedTagIds.firstOrNull() ?: 0L,
            tagName = tagNameCsv,
            tagIds = tagIdsCsv,
            remark = remarkState.text.toString().trim().ifEmpty { null },
            frequencyType = frequencyType,
            customIntervalDays = parsedCustomDays,
            startTimeMs = startTimeMs,
            nextRunTimeMs = existing?.nextRunTimeMs?.takeIf { it > 0L && it >= startTimeMs } ?: startTimeMs,
            endMode = if (isInst) CycleEngine.END_BY_COUNT else endMode,
            endTimeMs = if (!isInst && endMode == CycleEngine.END_BY_DATE) endTimeMs else 0L,
            totalCount = if (isInst || endMode == CycleEngine.END_BY_COUNT) parsedCount else 0,
            executedCount = existing?.executedCount ?: 0,
            handlingFeeCents = if (isInst || (cycleType == CycleEngine.CYCLE_NORMAL && detailType == 2)) parsedFee.coerceAtLeast(0L) else 0L,
            handlingFeeMode = handlingFeeMode,
            feeInCreditLimit = if (feeInCreditLimit) 1 else 0,
            includeRemainingInAccount = if (includeRemainingInAccount) 1 else 0,
            remainderMode = remainderMode,
            isPaused = existing?.isPaused ?: 0,
            isDeleted = 0,
            createdAtMs = existing?.createdAtMs ?: 0L,
            interestCents = if (cycleType == CycleEngine.CYCLE_NORMAL && detailType == 3) parsedInterest else 0L,
            preferentialCents = if (cycleType == CycleEngine.CYCLE_NORMAL && detailType == 0) parsedPreferential else 0L,
            memberAmount = memberAmountJson,
            outIncludeHandlingFee = if (outIncludeHandlingFee) 1 else 0,
            customScheduleJson = existing?.customScheduleJson,
        )
        savingCycle = true
        scope.launch {
            try {
                runCatching { cycleRepository.savePlan(entity, executeImmediately = existing == null) }
                    .onSuccess {
                        onShowNotice(tr("common.saved"))
                        onBack()
                    }
                    .onFailure { onShowNotice(it.message ?: tr("cycle.save_failed")) }
            } finally {
                savingCycle = false
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = if (existing == null) cycleTypeLabel(cycleType) else tr("cycle.edit_title"),
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = scrollController.isScrolled,
                scrollBehavior = scrollController.scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = requestExit, icon = iconBack, contentDescription = tr("common.back"))
                },
                actions = {
                    TopBarIconButton(onClick = ::submit, icon = iconOk, contentDescription = tr("common.save"), tint = MiuixTheme.colorScheme.onSurface)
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
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection)
                        .verticalScroll(scrollController.scrollState, overscrollEffect = null)
                        .imePadding()
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            top = innerPadding.calculateTopPadding() + 8.dp,
                            bottom = pageBottomPadding(innerPadding, 32.dp),
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (cycleType == CycleEngine.CYCLE_NORMAL) {
                        SegmentedTypeRow(
                            tabs = listOf(
                                tr("detail.type.expense"),
                                tr("detail.type.income"),
                                tr("detail.type.transfer"),
                                tr("detail.type.borrow"),
                            ),
                            selectedIndex = detailType.coerceIn(0, 3),
                            onSelect = { detailType = it },
                        )
                    }

                    TextField(
                        state = nameState,
                        label = tr("cycle.field.name"),
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    TextField(
                        state = amountState,
                        label = tr(if (isFamily) "cycle.field.target_balance" else "cycle.field.amount"),
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = AppCardRadius,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        if (!isFamily && detailType in 0..1 && cycleType != CycleEngine.CYCLE_BILL_INSTALLMENT) {
                            BasicComponent(
                                title = tr("cycle.field.category"),
                                endActions = {
                                    Text(
                                        selectedSmall?.name ?: tr("detail.error.missing_category"),
                                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                    )
                                },
                                onClick = { showCategoryPicker = true },
                            )
                        }
                        BasicComponent(
                            title = if (cycleType == CycleEngine.CYCLE_NORMAL && detailType in 2..3) {
                                tr("detail.create.account_from")
                            } else {
                                tr("detail.create.account")
                            },
                            endActions = {
                                Text(
                                    selectedAcc1?.name ?: tr("detail.create.account_pick"),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                )
                            },
                            onClick = {
                                pickingAccount2 = false
                                showAccountPicker = true
                            },
                        )
                        if (cycleType == CycleEngine.CYCLE_NORMAL && detailType in 2..3) {
                            BasicComponent(
                                title = tr("detail.create.account_to"),
                                endActions = {
                                    Text(
                                        selectedAcc2?.name ?: tr("detail.create.account_pick"),
                                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                    )
                                },
                                onClick = {
                                    pickingAccount2 = true
                                    showAccountPicker = true
                                },
                            )
                        }
                        BasicComponent(
                            title = tr("picker.currency.title"),
                            endActions = {
                                Text(currencyCode, color = MiuixTheme.colorScheme.onSurfaceVariantActions)
                            },
                            onClick = { showCurrencyPicker = true },
                        )
                    }

                    if (!isFamily) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            val tagLabel = selectedTagIds
                                .mapNotNull { id -> tags.firstOrNull { it.id == id }?.name }
                                .joinToString(",")
                                .ifEmpty { tr("detail.create.chip_tag") }
                            BasicComponent(
                                title = tr("detail.create.chip_tag"),
                                endActions = {
                                    Text(tagLabel, color = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                },
                                onClick = { showTagPicker = true },
                            )
                            if (detailType in 0..1) {
                                val memberLabel = members.firstOrNull { it.id == selectedMemberId }?.name
                                    ?: tr("detail.create.chip_member")
                                BasicComponent(
                                    title = tr("detail.create.chip_member"),
                                    endActions = {
                                        Text(memberLabel, color = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                    },
                                    onClick = { showMemberPicker = true },
                                )
                            }
                        }
                    }

                    if (cycleType == CycleEngine.CYCLE_NORMAL) {
                        when (detailType) {
                            0 -> Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(12.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextField(
                                        state = preferentialState,
                                        label = tr("detail.create.discount_title"),
                                        useLabelAsPlaceholder = true,
                                        lineLimits = TextFieldLineLimits.SingleLine,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Text(
                                        tr("detail.create.chip_bx"),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        listOf(
                                            0 to tr("detail.create.chip_bx"),
                                            1 to tr("detail.create.chip_bx_pending"),
                                            2 to tr("detail.create.chip_bx_done"),
                                        ).forEach { (state, label) ->
                                            ActionCapsule(
                                                label = label,
                                                selected = bx == state,
                                                onClick = { bx = state },
                                            )
                                        }
                                    }
                                }
                            }
                            2 -> Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TextField(
                                        state = feeState,
                                        label = tr("cycle.field.handling_fee"),
                                        useLabelAsPlaceholder = true,
                                        lineLimits = TextFieldLineLimits.SingleLine,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                SwitchPreference(
                                    title = tr("cycle.switch.fee_outside"),
                                    checked = outIncludeHandlingFee,
                                    onCheckedChange = { outIncludeHandlingFee = it },
                                )
                            }
                            3 -> Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(12.dp),
                            ) {
                                TextField(
                                    state = interestState,
                                    label = tr("cycle.field.interest"),
                                    useLabelAsPlaceholder = true,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    CardSection(tr("cycle.section_schedule")) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            BasicComponent(
                                title = tr("cycle.field.frequency"),
                                endActions = {
                                    Text(
                                        frequencyLabel(frequencyType, parsedCustomDays),
                                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                    )
                                },
                                onClick = { showFreqSheet = true },
                            )
                            MiuixExpandableContent(expanded = frequencyType == CycleEngine.FREQ_LEGAL_WORKDAY) {
                                val ctx = LocalContext.current
                                var syncingHoliday by remember { mutableStateOf(false) }
                                val lastSync = ChinaHolidayService.lastSyncMs(ctx)
                                BasicComponent(
                                    title = if (syncingHoliday) tr("cycle.holiday.syncing") else tr("cycle.holiday.sync"),
                                    summary = if (lastSync > 0L) {
                                        tr("cycle.holiday.last_sync", dayFmt.format(Date(lastSync)))
                                    } else {
                                        tr("cycle.holiday.auto_summary")
                                    },
                                    onClick = {
                                        if (syncingHoliday) return@BasicComponent
                                        syncingHoliday = true
                                        scope.launch {
                                            val res = ChinaHolidayService.syncIfNeeded(ctx, force = true)
                                            syncingHoliday = false
                                            if (res.errorMessage != null) {
                                                onShowNotice(tr("cycle.holiday.failed", res.errorMessage))
                                            } else {
                                                onShowNotice(
                                                    tr("cycle.holiday.updated", res.holidayCount, res.makeupWorkdayCount),
                                                )
                                            }
                                        }
                                    },
                                )
                            }
                            BasicComponent(
                                title = tr("cycle.field.start_date"),
                                endActions = {
                                    Text(
                                        dayFmt.format(Date(startTimeMs)),
                                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                    )
                                },
                                onClick = { showStartDatePicker = true },
                            )
                        }
                    }

                    MiuixExpandableContent(expanded = frequencyType == CycleEngine.FREQ_CUSTOM_DAYS) {
                        TextField(
                            state = customDaysState,
                            label = tr("cycle.field.custom_days"),
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (!isInst) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(12.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    tr("cycle.field.end_mode"),
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(
                                        CycleEngine.END_NEVER to "cycle.end.never",
                                        CycleEngine.END_BY_DATE to "cycle.end.date",
                                        CycleEngine.END_BY_COUNT to "cycle.end.count",
                                    ).forEach { (mode, key) ->
                                        ActionCapsule(
                                            label = tr(key),
                                            selected = endMode == mode,
                                            onClick = { endMode = mode },
                                        )
                                    }
                                }
                                MiuixExpandableContent(expanded = endMode == CycleEngine.END_BY_DATE) {
                                    BasicComponent(
                                        title = tr("cycle.field.end_date"),
                                        endActions = {
                                            Text(
                                                dayFmt.format(Date(endTimeMs)),
                                                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                            )
                                        },
                                        onClick = { showEndDatePicker = true },
                                    )
                                }
                                MiuixExpandableContent(expanded = endMode == CycleEngine.END_BY_COUNT) {
                                    TextField(
                                        state = countState,
                                        label = tr("cycle.field.total_count"),
                                        useLabelAsPlaceholder = true,
                                        lineLimits = TextFieldLineLimits.SingleLine,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    } else {
                        CardSection(tr("cycle.section_installment")) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(12.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(3, 6, 12, 24).forEach { p ->
                                            ActionCapsule(
                                                label = tr("cycle.period_chip", p),
                                                selected = parsedCount == p,
                                                onClick = { countState.setTextAndPlaceCursorAtEnd(p.toString()) },
                                            )
                                        }
                                    }
                                TextField(
                                    state = countState,
                                    label = tr("cycle.field.total_count"),
                                    useLabelAsPlaceholder = true,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                TextField(
                                    state = feeState,
                                    label = tr("cycle.field.handling_fee"),
                                    useLabelAsPlaceholder = true,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ActionCapsule(
                                        label = tr("cycle.fee_mode.equal"),
                                        selected = handlingFeeMode == 0,
                                        onClick = { handlingFeeMode = 0 },
                                    )
                                    ActionCapsule(
                                        label = tr("cycle.fee_mode.first"),
                                        selected = handlingFeeMode == 1,
                                        onClick = { handlingFeeMode = 1 },
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ActionCapsule(
                                        label = tr("cycle.remainder.first"),
                                        selected = remainderMode == 0,
                                        onClick = { remainderMode = 0 },
                                    )
                                    ActionCapsule(
                                        label = tr("cycle.remainder.last"),
                                        selected = remainderMode == 1,
                                        onClick = { remainderMode = 1 },
                                    )
                                }
                            }
                        }
                        }

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            SwitchPreference(
                                title = tr("cycle.switch.fee_in_limit"),
                                summary = tr("cycle.switch.fee_in_limit_summary"),
                                checked = feeInCreditLimit,
                                onCheckedChange = { feeInCreditLimit = it },
                            )
                            SwitchPreference(
                                title = tr("cycle.switch.include_remaining"),
                                summary = tr("cycle.switch.include_remaining_summary"),
                                checked = includeRemainingInAccount,
                                onCheckedChange = { includeRemainingInAccount = it },
                            )
                        }

                        if (previewSchedule.isNotEmpty()) {
                            val pFirst = previewSchedule.first()
                            val pLast = previewSchedule.last()
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(14.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        tr("cycle.preview.title"),
                                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        tr(
                                            "cycle.preview.period",
                                            1,
                                            Money.format(pFirst.principalCents, currencyCode),
                                            Money.format(pFirst.feeCents, currencyCode),
                                        ),
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    if (previewSchedule.size > 1) {
                                        Text(
                                            tr(
                                                "cycle.preview.period",
                                                previewSchedule.size,
                                                Money.format(pLast.principalCents, currencyCode),
                                                Money.format(pLast.feeCents, currencyCode),
                                            ),
                                            style = MiuixTheme.textStyles.footnote1,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = AppCardRadius,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        if (cycleType == CycleEngine.CYCLE_NORMAL && detailType in 0..1) {
                            SwitchPreference(
                                title = tr("cycle.switch.pre"),
                                checked = isPre,
                                onCheckedChange = { isPre = it },
                            )
                        }
                        SwitchPreference(
                            title = tr("detail.create.chip_not_include"),
                            checked = isNotInclude,
                            onCheckedChange = { isNotInclude = it },
                        )
                        SwitchPreference(
                            title = tr("detail.create.chip_no_budget"),
                            checked = isReimbursement,
                            onCheckedChange = { isReimbursement = it },
                        )
                    }

                    TextField(
                        state = remarkState,
                        label = tr("detail.create.remark_hint"),
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = ::submit,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                    }
                }
            }
        }
    }

    // Frequency sheet
    AppBottomSheet(
        show = showFreqSheet,
        title = tr("cycle.field.frequency"),
        onDismissRequest = { showFreqSheet = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                listOf(
                    CycleEngine.FREQ_DAILY,
                    CycleEngine.FREQ_WEEKLY,
                    CycleEngine.FREQ_MONTHLY,
                    CycleEngine.FREQ_QUARTERLY,
                    CycleEngine.FREQ_YEARLY,
                    CycleEngine.FREQ_CUSTOM_DAYS,
                    CycleEngine.FREQ_WEEKDAYS,
                    CycleEngine.FREQ_LEGAL_WORKDAY,
                ).forEach { f ->
                    BasicComponent(
                        title = frequencyLabel(f, parsedCustomDays),
                        endActions = {
                            if (frequencyType == f) Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary)
                        },
                        onClick = {
                            frequencyType = f
                            showFreqSheet = false
                        },
                    )
                }
            }
        }
    }

    CategoryPickerSheet(
        show = showCategoryPicker,
        bigCategories = typedBigs,
        smallCategories = typedSmalls,
        selectedSmallId = selectedSmallId,
        detailType = detailType,
        bookId = currentBook?.id ?: 1L,
        masterRepo = masterRepo,
        onSelect = { big, small ->
            selectedBigId = big.id
            selectedSmallId = small.id
        },
        onManageCategories = onOpenCategoryManage?.let { open -> { open(detailType) } },
        onShowNotice = onShowNotice,
        onDismiss = { showCategoryPicker = false },
    )
    AccountPickerSheet(
        show = showAccountPicker,
        accounts = prioritizedAccounts,
        accountGroups = accountGroups,
        balances = balances,
        currencies = currencies,
        selectedAccountId = if (pickingAccount2) selectedAccount2Id else selectedAccountId,
        amountsHidden = amountsHidden,
        onToggleAmountsHidden = onToggleAmountsHidden,
        canMulti = false,
        totalAmountCents = parsedAmount ?: 0L,
        initialMulti = emptyList(),
        masterRepo = masterRepo,
        bookId = currentBook?.id ?: 1L,
        defaultCurrencyId = currentBook?.currencyId ?: 0,
        onAccountCreated = { acc ->
            if (pickingAccount2) selectedAccount2Id = acc.id else selectedAccountId = acc.id
        },
        onShowNotice = onShowNotice,
        onSelectSingle = { acc ->
            if (pickingAccount2) selectedAccount2Id = acc.id else selectedAccountId = acc.id
        },
        onConfirmMulti = {},
        onDismiss = { showAccountPicker = false },
    )
    SimpleItemPickerSheet(
        show = showCurrencyPicker,
        title = tr("picker.currency.title"),
        items = MasterDataRules.selectableCurrencies(currencies.values, currencyId).map { Triple(it.id, it.name, it.code) },
        selectedId = currencyId.toLong(),
        allowClear = false,
        onSelect = { currencyId = it.toInt() },
        onDismiss = { showCurrencyPicker = false },
    )
    DateTimePickerSheet(
        show = showStartDatePicker,
        initialTimeMs = startTimeMs,
        onConfirm = { startTimeMs = it },
        onDismiss = { showStartDatePicker = false },
    )
    DateTimePickerSheet(
        show = showEndDatePicker,
        initialTimeMs = endTimeMs,
        onConfirm = { endTimeMs = it },
        onDismiss = { showEndDatePicker = false },
    )
    SimpleItemPickerSheet(
        show = showMemberPicker,
        title = tr("detail.create.chip_member"),
        items = members.map { Triple(it.id, it.name, null) },
        selectedId = selectedMemberId,
        allowClear = true,
        onSelect = { selectedMemberId = it },
        onDismiss = { showMemberPicker = false },
    )
    CycleTagPickerSheet(
        show = showTagPicker,
        tags = tags,
        selectedIds = selectedTagIds,
        onToggle = { id ->
            selectedTagIds = if (id in selectedTagIds) selectedTagIds - id else selectedTagIds + id
        },
        onDismiss = { showTagPicker = false },
    )
}

@Composable
private fun CycleTagPickerSheet(
    show: Boolean,
    tags: List<TagEntity>,
    selectedIds: List<Long>,
    onToggle: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    AppBottomSheet(
        show = show,
        title = tr("detail.create.chip_tag"),
        onDismissRequest = onDismiss,
    ) { innerPadding ->
        LazyColumn(
            overscrollEffect = null,
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.6f)
                .overScrollVertical(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 16.dp,
                start = 12.dp,
                end = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(tags.filter { it.isDeleted == 0 }, key = { it.id }) { tag ->
                val checked = tag.id in selectedIds
                SheetCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    BasicComponent(
                        title = tag.name,
                        endActions = {
                            if (checked) Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary)
                        },
                        onClick = { onToggle(tag.id) },
                    )
                }
            }
        }
    }
}

private fun cycleTypeLabel(type: Int): String = when (type) {
    CycleEngine.CYCLE_CONSUME_INSTALLMENT -> tr("cycle.type.consume_installment")
    CycleEngine.CYCLE_BILL_INSTALLMENT -> tr("cycle.type.bill_installment")
    CycleEngine.CYCLE_FAMILY_RESET -> tr("cycle.type.family_reset")
    else -> tr("cycle.type.normal")
}

private fun cycleTypeIcon(type: Int) = when (type) {
    CycleEngine.CYCLE_CONSUME_INSTALLMENT, CycleEngine.CYCLE_BILL_INSTALLMENT -> iconBankCard
    CycleEngine.CYCLE_FAMILY_RESET -> iconWallet
    else -> iconRefresh
}

private fun cycleTypeColor(type: Int): Color = when (type) {
    CycleEngine.CYCLE_CONSUME_INSTALLMENT -> SettingsAccents.Orange
    CycleEngine.CYCLE_BILL_INSTALLMENT -> SettingsAccents.Red
    CycleEngine.CYCLE_FAMILY_RESET -> SettingsAccents.Teal
    else -> SettingsAccents.Blue
}

private fun frequencyLabel(freq: Int, customDays: Int): String = when (freq) {
    CycleEngine.FREQ_DAILY -> tr("cycle.freq.daily")
    CycleEngine.FREQ_WEEKLY -> tr("cycle.freq.weekly")
    CycleEngine.FREQ_MONTHLY -> tr("cycle.freq.monthly")
    CycleEngine.FREQ_QUARTERLY -> tr("cycle.freq.quarterly")
    CycleEngine.FREQ_YEARLY -> tr("cycle.freq.yearly")
    CycleEngine.FREQ_CUSTOM_DAYS -> tr("cycle.freq.custom_days", customDays.coerceAtLeast(1))
    CycleEngine.FREQ_WEEKDAYS -> tr("cycle.freq.weekdays")
    CycleEngine.FREQ_LEGAL_WORKDAY -> tr("cycle.freq.legal_workday")
    else -> tr("cycle.freq.monthly")
}
