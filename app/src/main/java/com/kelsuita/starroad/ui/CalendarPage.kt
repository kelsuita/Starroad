package com.kelsuita.starroad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import top.yukonga.miuix.kmp.basic.BasicComponent
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.DetailFilterEngine
import com.kelsuita.starroad.domain.Money
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.abs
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
    currencies: Map<Int, CurrencyEntity>,
    validLinkIds: Set<Long> = emptySet(),
    reconciledIds: Set<Long> = emptySet(),
    linkPriorityView: Boolean = false,
    dataDisplay: DataDisplayConfig = DataDisplayConfig(),
    weekStart: Int, // 1=Mon .. 7=Sun
    amountsHidden: Boolean,
    onBack: () -> Unit,
    onEditDetail: (Long) -> Unit,
    onOpenLink: (Long, Long?) -> Unit = { _, _ -> },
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
    var heatMode by remember { mutableIntStateOf(1) } // 0 none, 1 expense, 2 income, 3 balance
    var filterAccountId by remember { mutableLongStateOf(0L) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showDateWheelPicker by remember { mutableStateOf(false) }

    val activeAccounts = remember(accounts) { accounts.filter { it.isDeleted == 0 } }
    val baseCode = currencies[currentBook?.currencyId ?: 0]?.code ?: "CNY"
    val accountNames = remember(accounts) { accounts.associate { it.id to it.name } }
    val memberNames = remember(members) { members.associate { it.id to it.name } }

    val monthDetailsByDay = remember(details, currentMonth, filterAccountId) {
        details
            .filter {
                it.isDeleted == 0 &&
                    it.isPre == 0 &&
                    (filterAccountId == 0L || it.accountId == filterAccountId || it.account2Id == filterAccountId)
            }
            .groupBy { Instant.ofEpochMilli(it.timeMs).atZone(zone).toLocalDate() }
            .filterKeys { YearMonth.from(it) == currentMonth }
    }
    val dayTotals = remember(monthDetailsByDay) {
        monthDetailsByDay.mapValues { (_, list) -> DetailFilterEngine.summarize(list) }
    }
    val maxHeat = remember(dayTotals, heatMode) {
        when (heatMode) {
            1 -> dayTotals.values.maxOfOrNull { it.expenseCents } ?: 0L
            2 -> dayTotals.values.maxOfOrNull { it.incomeCents } ?: 0L
            3 -> dayTotals.values.maxOfOrNull { abs(it.balanceCents) } ?: 0L
            else -> 0L
        }.coerceAtLeast(1L)
    }

    val selectedDayList = remember(monthDetailsByDay, selectedDate) {
        monthDetailsByDay[selectedDate].orEmpty().sortedByDescending { it.timeMs }
    }

    val weekLabels = remember(weekStart) {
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

    val gridCard: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
                    Icon(iconBack, tr("common.back"), tint = MiuixTheme.colorScheme.onSurface)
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
                IconButton(onClick = { currentMonth = currentMonth.plusMonths(1) }) {
                    Icon(iconChevronForward, tr("common.confirm"), tint = MiuixTheme.colorScheme.onSurface)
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
                Modifier.fillMaxWidth(),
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
                                    val heatValue = when (heatMode) {
                                        1 -> totals?.expenseCents ?: 0L
                                        2 -> totals?.incomeCents ?: 0L
                                        3 -> totals?.balanceCents ?: 0L
                                        else -> 0L
                                    }
                                    val ratio = (abs(heatValue).toFloat() / maxHeat.toFloat()).coerceIn(0f, 1f)
                                    val cellBg = when {
                                        heatMode == 0 || totals == null || heatValue == 0L -> Color.Transparent
                                        heatMode == 1 -> expC.copy(alpha = 0.08f + 0.30f * ratio)
                                        heatMode == 2 -> incC.copy(alpha = 0.08f + 0.30f * ratio)
                                        heatValue < 0L -> expC.copy(alpha = 0.08f + 0.30f * ratio)
                                        else -> incC.copy(alpha = 0.08f + 0.30f * ratio)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .squircleSurface(cellBg, 10.dp)
                                            .then(
                                                if (selected) Modifier.squircleBorder(1.5.dp, MiuixTheme.colorScheme.primary, 10.dp)
                                                else Modifier,
                                            )
                                            .clickable { selectedDate = date },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = index.toString(),
                                                style = MiuixTheme.textStyles.body2.copy(
                                                    fontWeight = if (date == today || selected) FontWeight.Bold else FontWeight.Normal,
                                                ),
                                                color = if (date == today) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                                            )
                                            if (totals != null && heatMode != 0 && heatValue != 0L && !amountsHidden) {
                                                Text(
                                                    text = Money.format(abs(heatValue), showSymbol = false, grouping = false).removeSuffix(".00"),
                                                    fontSize = 9.sp,
                                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Clip,
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f).height(50.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val dayListCard: @Composable () -> Unit = {
        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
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
                        showUnreconciledDot = dataDisplay.detailStyle.showCheckState && d.id !in reconciledIds,
                        onClick = {
                            if (linkPriorityView && isLinked) {
                                onOpenLink(d.linkId, d.id)
                            } else {
                                onEditDetail(d.id)
                            }
                        },
                    )
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("detail.calendar.title"),
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = scrollController.isScrolled,
                scrollBehavior = scrollController.scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                },
                actions = {
                    TopBarIconButton(
                        onClick = {
                            currentMonth = YearMonth.from(today)
                            selectedDate = today
                        },
                        icon = iconDate,
                        contentDescription = tr("common.today"),
                    )
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    onCreateForDate(selectedDate.atTime(12, 0).atZone(zone).toInstant().toEpochMilli())
                },
                modifier = Modifier.fabSafePadding(),
            ) {
                Icon(iconAdd, tr("home.add_record"), tint = MiuixTheme.colorScheme.onPrimary)
            }
        },
    ) { innerPadding ->
        val navBottom = navBarBottomPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            CenteredContentBox {
                if (wideLayout) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(
                            Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                        ) { gridCard() }
                        LazyColumn(
                            state = scrollController.listState,
                            overscrollEffect = null,
                            modifier = Modifier
                                .weight(1f)
                                .scrollEndHaptic()
                                .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                                .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                            contentPadding = PaddingValues(bottom = 88.dp + navBottom),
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
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp + navBottom),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item { gridCard() }
                        item { dayListCard() }
                    }
                }
            }
        }
    }

    AppDialog(
        show = showAccountDialog,
        title = tr("detail.calendar.select_account"),
        onDismissRequest = { showAccountDialog = false },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState()),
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
}
