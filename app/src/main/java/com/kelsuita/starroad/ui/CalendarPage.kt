package com.kelsuita.starroad.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import top.yukonga.miuix.kmp.basic.BasicComponent
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelsuita.starroad.data.DataDisplayConfig
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.DetailFilterEngine
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun CalendarPage(
    currentBook: BookEntity?,
    details: List<DetailEntity>,
    accounts: List<AccountEntity>,
    members: List<MemberEntity> = emptyList(),
    books: List<BookEntity> = emptyList(),
    tags: List<TagEntity> = emptyList(),
    shops: List<ShopEntity> = emptyList(),
    detailRepository: DetailRepository? = null,
    currencies: Map<Int, CurrencyEntity>,
    validLinkIds: Set<Long> = emptySet(),
    reconciledIds: Set<Long> = emptySet(),
    linkPriorityView: Boolean = true,
    dataDisplay: DataDisplayConfig = DataDisplayConfig(),
    weekStart: Int, // 1=Mon .. 7=Sun
    amountsHidden: Boolean,
    onBack: () -> Unit,
    onEditDetail: (Long) -> Unit,
    onOpenLink: (Long, Long?) -> Unit = { _, _ -> },
    onShowNotice: (String) -> Unit = {},
    onCreateForDate: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val wideLayout = isMiuixWideWindow()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()

    var currentMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }
    var heatMode by remember { mutableIntStateOf(0) } // 0 收支, 1 支出, 2 收入, 3 结余
    var filterAccountId by remember { mutableLongStateOf(0L) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showDateWheelPicker by remember { mutableStateOf(false) }

    val activeAccounts = remember(accounts) { accounts.filter { it.isDeleted == 0 } }
    val baseCode = currencies[currentBook?.currencyId ?: 0]?.code ?: "CNY"
    val accountNames = rememberAccountNames(accounts)
    val memberNames = remember(members) { members.associate { it.id to it.name } }

    val monthDetailsByDay = remember(details, currentMonth, filterAccountId, dataDisplay.hideSystemDetails) {
        details
            .filter {
                it.isDeleted == 0 &&
                    it.isPre == 0 &&
                    (!dataDisplay.hideSystemDetails || it.detailType != 4) &&
                    (filterAccountId == 0L || it.accountId == filterAccountId || it.account2Id == filterAccountId)
            }
            .groupBy { Instant.ofEpochMilli(it.timeMs).atZone(zone).toLocalDate() }
            .filterKeys { YearMonth.from(it) == currentMonth }
    }
    val dayTotals = remember(monthDetailsByDay) {
        monthDetailsByDay.mapValues { (_, list) -> DetailFilterEngine.summarize(list) }
    }
    val heatStats = remember(dayTotals) {
        val posExpenses = dayTotals.values.map { it.expenseCents }.filter { it > 0L }
        val posIncomes = dayTotals.values.map { it.incomeCents }.filter { it > 0L }
        val posBalances = dayTotals.values.map { it.balanceCents }.filter { it > 0L }
        val negBalances = dayTotals.values.map { -it.balanceCents }.filter { it > 0L }
        CalendarHeatStats(
            avgExpense = if (posExpenses.isEmpty()) 0.0 else posExpenses.average(),
            avgIncome = if (posIncomes.isEmpty()) 0.0 else posIncomes.average(),
            avgPosBalance = if (posBalances.isEmpty()) Double.MIN_VALUE else posBalances.average(),
            avgNegBalance = if (negBalances.isEmpty()) Double.MIN_VALUE else negBalances.average(),
        )
    }

    val selectedDayList = remember(monthDetailsByDay, selectedDate) {
        monthDetailsByDay[selectedDate].orEmpty().sortedByDescending { it.timeMs }
    }
    val batchState = rememberDetailBatchSelectionState()
    val selectedDetails = remember(selectedDayList, batchState.selectedIds) {
        selectedDayList.filter { it.id in batchState.selectedIds }
    }
    val batchActions = rememberDetailBatchActionSet(
        state = batchState,
        detailRepository = detailRepository,
        selectedDetails = selectedDetails,
        validLinkIds = validLinkIds,
        pinnedActions = dataDisplay.detailStyle.batchBarPinned,
        onEditSingle = onEditDetail,
        onShowNotice = onShowNotice,
    )
    DetailBatchBackHandler(batchState)
    LaunchedEffect(currentMonth, selectedDate, filterAccountId) {
        if (batchState.selectionMode) batchState.exit()
    }

    val weekLabels = remember(weekStart, com.kelsuita.starroad.data.Languages.current) {
        val base = listOf(
            tr("detail.calendar.week_mon"),
            tr("detail.calendar.week_tue"),
            tr("detail.calendar.week_wed"),
            tr("detail.calendar.week_thu"),
            tr("detail.calendar.week_fri"),
            tr("detail.calendar.week_sat"),
            tr("detail.calendar.week_sun"),
        )
        val offset = (weekStart - 1).coerceIn(0, 6)
        List(7) { i -> base[(offset + i) % 7] }
    }

    val goPrevMonth: () -> Unit = {
        val nextMonth = currentMonth.minusMonths(1)
        currentMonth = nextMonth
        selectedDate = nextMonth.atDay(selectedDate.dayOfMonth.coerceAtMost(nextMonth.lengthOfMonth()))
    }
    val goNextMonth: () -> Unit = {
        val nextMonth = currentMonth.plusMonths(1)
        currentMonth = nextMonth
        selectedDate = nextMonth.atDay(selectedDate.dayOfMonth.coerceAtMost(nextMonth.lengthOfMonth()))
    }
    val latestPrevMonth by rememberUpdatedState(goPrevMonth)
    val latestNextMonth by rememberUpdatedState(goNextMonth)
    val monthSwipeModifier = Modifier.pointerInput(Unit) {
        var dragTotal = 0f
        detectHorizontalDragGestures(
            onDragStart = { dragTotal = 0f },
            onHorizontalDrag = { _, dragAmount -> dragTotal += dragAmount },
            onDragEnd = {
                if (dragTotal > 48f) latestPrevMonth()
                else if (dragTotal < -48f) latestNextMonth()
            },
        )
    }

    val gridCard: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(monthSwipeModifier),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = goPrevMonth) {
                    Icon(iconBack, tr("detail.calendar.prev_month"), tint = MiuixTheme.colorScheme.onSurface)
                }
                Row(
                    modifier = Modifier
                        .squircleClip(10.dp)
                        .clickable { showDateWheelPicker = true }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = tr("detail.list.month_title", currentMonth.year, currentMonth.monthValue),
                        style = MiuixTheme.textStyles.headline2,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    MiuixExpandArrow(
                        expanded = showDateWheelPicker,
                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    )
                }
                IconButton(onClick = goNextMonth) {
                    Icon(iconChevronForward, tr("detail.calendar.next_month"), tint = MiuixTheme.colorScheme.onSurface)
                }
            }
            SegmentedTypeRow(
                tabs = listOf(
                    tr("detail.calendar.mode_none"),
                    tr("detail.calendar.mode_expense"),
                    tr("detail.calendar.mode_income"),
                    tr("detail.calendar.mode_balance"),
                ),
                selectedIndex = heatMode,
                onSelect = { heatMode = it },
            )
            if (activeAccounts.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tr("detail.calendar.account_view"),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    ActionCapsule(
                        label = if (filterAccountId == 0L) tr("detail.calendar.all_accounts") else (accountNames[filterAccountId] ?: tr("detail.calendar.all_accounts")),
                        selected = filterAccountId != 0L,
                        onClick = { showAccountDialog = true },
                    )
                }
            }
            Card(
                Modifier
                    .fillMaxWidth()
                    .then(monthSwipeModifier),
                cornerRadius = AppCardRadius,
                insideMargin = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        weekLabels.forEach { label ->
                            Text(
                                text = label,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                    val firstDay = currentMonth.atDay(1)
                    val leadingBlanks = (firstDay.dayOfWeek.value - weekStart + 7) % 7
                    val daysInMonth = currentMonth.lengthOfMonth()
                    val cells = leadingBlanks + daysInMonth
                    val rows = (cells + 6) / 7
                    val expC = expenseColor()
                    val incC = incomeColor()

                    for (r in 0 until rows) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (c in 0 until 7) {
                                val index = r * 7 + c - leadingBlanks + 1
                                if (index in 1..daysInMonth) {
                                    val date = currentMonth.atDay(index)
                                    val totals = dayTotals[date]
                                    val selected = date == selectedDate
                                    val expCents = totals?.expenseCents ?: 0L
                                    val incCents = totals?.incomeCents ?: 0L
                                    val balCents = totals?.balanceCents ?: 0L
                                    val hasActivity = expCents > 0L || incCents > 0L

                                    val heatAlpha = when (heatMode) {
                                        1 -> if (expCents > 0L) xiaoxingHeatAlpha(expCents.toDouble(), heatStats.avgExpense, EXPENSE_HEAT_MULTIPLIERS) else 0f
                                        2 -> if (incCents > 0L) xiaoxingHeatAlpha(incCents.toDouble(), heatStats.avgIncome, INCOME_HEAT_MULTIPLIERS) else 0f
                                        3 -> if (hasActivity) {
                                            if (balCents >= 0L) xiaoxingHeatAlpha(balCents.toDouble(), heatStats.avgPosBalance, INCOME_HEAT_MULTIPLIERS)
                                            else xiaoxingHeatAlpha((-balCents).toDouble(), heatStats.avgNegBalance, EXPENSE_HEAT_MULTIPLIERS)
                                        } else 0f
                                        else -> 0f
                                    }
                                    val cellBg = when (heatMode) {
                                        1 -> if (heatAlpha > 0f) expC.copy(alpha = heatAlpha) else Color.Transparent
                                        2 -> if (heatAlpha > 0f) incC.copy(alpha = heatAlpha) else Color.Transparent
                                        3 -> if (heatAlpha > 0f) (if (balCents >= 0L) incC else expC).copy(alpha = heatAlpha) else Color.Transparent
                                        else -> Color.Transparent
                                    }
                                    val strongHeatText = heatAlpha >= 0.30f

                                    val amountLines: List<Pair<String, Color>> = if (amountsHidden || !hasActivity) {
                                        emptyList()
                                    } else {
                                        val incTextColor = if (strongHeatText) MiuixTheme.colorScheme.onSurface else incC
                                        val expTextColor = if (strongHeatText) MiuixTheme.colorScheme.onSurface else expC
                                        when (heatMode) {
                                            0 -> buildList {
                                                if (incCents > 0L) add(formatCalendarAmount(incCents) to incC)
                                                if (expCents > 0L) add(formatCalendarAmount(expCents) to expC)
                                            }
                                            1 -> if (expCents > 0L) listOf(formatCalendarAmount(expCents) to expTextColor) else emptyList()
                                            2 -> if (incCents > 0L) listOf(formatCalendarAmount(incCents) to incTextColor) else emptyList()
                                            3 -> if (balCents >= 0L) {
                                                listOf("+${formatCalendarAmount(balCents)}" to incTextColor)
                                            } else {
                                                listOf(formatCalendarAmount(balCents) to expTextColor)
                                            }
                                            else -> emptyList()
                                        }
                                    }
                                    val selectedBorderColor = if (heatMode == 0 || amountLines.isEmpty()) {
                                        MiuixTheme.colorScheme.primary
                                    } else {
                                        amountLines.last().second
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(60.dp)
                                            .squircleSurface(cellBg, 10.dp)
                                            .then(
                                                if (selected) Modifier.squircleBorder(1.8.dp, selectedBorderColor, 10.dp)
                                                else Modifier,
                                            )
                                            .clickable { selectedDate = date },
                                        contentAlignment = Alignment.TopCenter,
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 6.dp, start = 1.dp, end = 1.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Text(
                                                text = index.toString(),
                                                style = MiuixTheme.textStyles.body2.copy(
                                                    fontWeight = if (date == today || selected) FontWeight.Bold else FontWeight.Normal,
                                                ),
                                                color = if (date == today) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                            )
                                            amountLines.forEach { (amountText, amountColor) ->
                                                Text(
                                                    text = amountText,
                                                    fontSize = 9.sp,
                                                    lineHeight = 11.sp,
                                                    style = MiuixTheme.textStyles.footnote2.copy(
                                                        fontSize = 9.sp,
                                                        lineHeight = 11.sp,
                                                        fontFeatureSettings = "tnum",
                                                    ),
                                                    color = amountColor,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Clip,
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f).height(60.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val dayListCard: @Composable () -> Unit = {
        Card(
            Modifier.fillMaxWidth(),
            cornerRadius = AppCardRadius,
            insideMargin = PaddingValues(0.dp),
            showDividers = LocalDividerConfig.current.showDetail,
        ) {
            if (selectedDayList.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    Text(tr("detail.calendar.day_empty"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            } else {
                selectedDayList.forEachIndexed { _, d ->
                    val isLinked = d.linkId > 0L && d.linkId in validLinkIds
                    DetailListRow(
                        detail = d,
                        accountName = accountNames[d.accountId],
                        account2Name = accountNames[d.account2Id],
                        memberNames = memberNames,
                        currencyCode = currencies[d.currencyId]?.code ?: baseCode,
                        amountsHidden = amountsHidden,
                        dataDisplay = dataDisplay,
                        isLinked = isLinked,
                        selectionMode = batchState.selectionMode,
                        selected = d.id in batchState.selectedIds,
                        showUnreconciledDot = dataDisplay.detailStyle.showCheckState && d.id !in reconciledIds,
                        onClick = {
                            if (batchState.selectionMode) {
                                batchState.toggle(d.id)
                            } else if (linkPriorityView && isLinked) {
                                onOpenLink(d.linkId, d.id)
                            } else {
                                onEditDetail(d.id)
                            }
                        },
                        onLongClick = {
                            if (batchState.selectionMode) batchState.toggle(d.id) else batchState.enter(d.id)
                        },
                    )
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = if (batchState.selectionMode) tr("detail.list.selected_count", batchState.selectedIds.size) else tr("detail.calendar.title"),
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = scrollController.isScrolled,
                scrollBehavior = scrollController.scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                },
                showAlternateButtons = batchState.selectionMode,
                alternateNavigationIcon = {
                    TopBarIconButton(
                        onClick = { batchState.exit() },
                        icon = iconClose,
                        contentDescription = tr("common.cancel"),
                    )
                },
                alternateActions = {
                    TopBarIconButton(
                        onClick = { batchState.selectAll(selectedDayList.map { it.id }) },
                        icon = iconSelectAll,
                        contentDescription = tr("common.select_all"),
                    )
                },
            )
        },
        floatingActionButton = {
            val showJumpToday = selectedDate != today || currentMonth != YearMonth.from(today)
            DetailBatchFabReveal(visible = !batchState.selectionMode) {
                Row(
                    modifier = Modifier.fabSafePadding(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedVisibility(
                        visible = showJumpToday,
                        enter = scaleIn() + fadeIn(),
                        exit = scaleOut() + fadeOut(),
                    ) {
                        val todayDesc = tr("common.today")
                        FloatingActionButton(
                            onClick = {
                                currentMonth = YearMonth.from(today)
                                selectedDate = today
                            },
                            containerColor = MiuixTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.semantics { contentDescription = todayDesc },
                        ) {
                            Text(
                                text = tr("detail.calendar.today_short"),
                                style = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.Bold),
                                color = MiuixTheme.colorScheme.primary,
                            )
                        }
                    }
                    FloatingActionButton(
                        onClick = {
                            onCreateForDate(selectedDate.atTime(12, 0).atZone(zone).toInstant().toEpochMilli())
                        },
                    ) {
                        Icon(iconAdd, tr("home.add_record"), tint = MiuixTheme.colorScheme.onPrimary)
                    }
                }
            }
        },
        bottomBar = {},
    ) { innerPadding ->
        val navBottom = navBarBottomPadding()
        val topPad = innerPadding.calculateTopPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier),
        ) {
            CenteredContentBox {
                if (wideLayout) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(
                            Modifier
                                .weight(1f)
                                .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                                .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection)
                                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                                .padding(top = topPad + 16.dp, bottom = 24.dp + navBottom),
                        ) { gridCard() }
                        LazyColumn(
                            state = scrollController.listState,
                            overscrollEffect = null,
                            modifier = Modifier
                                .weight(1f)
                                .scrollEndHaptic()
                                .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                                .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                            contentPadding = PaddingValues(top = topPad + 16.dp, bottom = 88.dp + navBottom),
                        ) {
                            item { dayListCard() }
                        }
                    }
                } else {
                    LazyColumn(
                        state = scrollController.listState,
                        overscrollEffect = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .scrollEndHaptic()
                            .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                            .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = topPad + 8.dp, bottom = 96.dp + navBottom),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item { gridCard() }
                        item { dayListCard() }
                    }
                }
            }
        }
        }
        DetailBatchActionBar(
            items = batchActions.barItems,
            moreItems = batchActions.moreItems,
            backdrop = if (blurActive) pageBackdrop else null,
            visible = batchState.selectionMode,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    AppDialog(
        show = showAccountDialog,
        title = tr("detail.calendar.select_account"),
        onDismissRequest = { showAccountDialog = false },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.50f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth()) {
                BasicComponent(
                    title = tr("detail.calendar.all_accounts"),
                    endActions = {
                        if (filterAccountId == 0L) Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary)
                    },
                    onClick = {
                        filterAccountId = 0L
                        showAccountDialog = false
                    },
                )
                activeAccounts.forEach { acc ->
                    BasicComponent(
                        title = acc.name,
                        endActions = {
                            if (filterAccountId == acc.id) Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary)
                        },
                        onClick = {
                            filterAccountId = acc.id
                            showAccountDialog = false
                        },
                    )
                }
            }
        }
    }

    DateWheelPickerSheet(
        show = showDateWheelPicker,
        initialDate = if (YearMonth.from(selectedDate) == currentMonth) {
            selectedDate
        } else {
            currentMonth.atDay(selectedDate.dayOfMonth.coerceAtMost(currentMonth.lengthOfMonth()))
        },
        onConfirm = { picked ->
            currentMonth = YearMonth.from(picked)
            selectedDate = picked
        },
        onDismiss = { showDateWheelPicker = false },
    )

    DetailBatchOverlays(
        state = batchState,
        detailRepository = detailRepository,
        books = books,
        accounts = accounts,
        tags = tags,
        shops = shops,
        currentBookId = currentBook?.id ?: 1L,
        onShowNotice = onShowNotice,
        onOpenLink = onOpenLink,
    )
}

private data class CalendarHeatStats(
    val avgExpense: Double,
    val avgIncome: Double,
    val avgPosBalance: Double,
    val avgNegBalance: Double,
)

private val EXPENSE_HEAT_MULTIPLIERS = doubleArrayOf(0.0, 0.3, 0.7, 1.5, 2.0)
private val INCOME_HEAT_MULTIPLIERS = doubleArrayOf(0.0, 0.2, 0.6, 1.0, 1.5)
private val CALENDAR_ONE_HUNDRED_MILLION = BigDecimal("100000000")
private val CALENDAR_ONE_MILLION = BigDecimal("1000000")
private val CALENDAR_TEN_THOUSAND = BigDecimal("10000")

/**
 * Matches Xiaoxing's `SecurityUtil.a` + `SecurityUtil.v` 5-level heatmap alpha scale (`0.10..0.50`).
 */
private fun xiaoxingHeatAlpha(value: Double, average: Double, multipliers: DoubleArray): Float {
    if (value <= 0.0) return 0f
    val thresholds = doubleArrayOf(
        0.0,
        multipliers[1] * average,
        multipliers[2] * average,
        multipliers[3] * average,
        multipliers[4] * average,
        Double.MAX_VALUE,
    )
    for (i in 0 until thresholds.size - 1) {
        if (value >= thresholds[i] && value < thresholds[i + 1]) {
            return (i + 1) * 0.10f
        }
    }
    return 0.50f
}

/**
 * Matches Xiaoxing's `com.cxincx.xxjz.utils.b.d(double)`:
 * always 2 decimals (HALF_UP), `亿` for >= 1e8, `万` for >= 1e6, no grouping separators.
 */
private fun formatCalendarAmount(cents: Long): String {
    val bd = BigDecimal.valueOf(cents, 2)
    val absBd = bd.abs()
    return when {
        absBd >= CALENDAR_ONE_HUNDRED_MILLION ->
            bd.divide(CALENDAR_ONE_HUNDRED_MILLION, 2, RoundingMode.HALF_UP).toPlainString() + "亿"
        absBd >= CALENDAR_ONE_MILLION ->
            bd.divide(CALENDAR_TEN_THOUSAND, 2, RoundingMode.HALF_UP).toPlainString() + "万"
        else -> bd.setScale(2, RoundingMode.HALF_UP).toPlainString()
    }
}
