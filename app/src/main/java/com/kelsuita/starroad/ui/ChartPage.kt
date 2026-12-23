package com.kelsuita.starroad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelsuita.starroad.data.ChartCardIds
import com.kelsuita.starroad.data.DisplaySettings
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.ChartBreakdown
import com.kelsuita.starroad.domain.ChartDimension
import com.kelsuita.starroad.domain.ChartEngine
import com.kelsuita.starroad.domain.ChartPeriodMode
import com.kelsuita.starroad.domain.ChartSlice
import com.kelsuita.starroad.domain.ChartSummary
import com.kelsuita.starroad.domain.ChartTrendPoint
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.PeriodRange
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.columnModel
import com.patrykandpatrick.vico.compose.cartesian.data.lineModel
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.pie.PieChart
import com.patrykandpatrick.vico.compose.pie.PieChartHost
import com.patrykandpatrick.vico.compose.pie.PieSize
import com.patrykandpatrick.vico.compose.pie.data.PieChartModelProducer
import com.patrykandpatrick.vico.compose.pie.data.pieModel
import com.patrykandpatrick.vico.compose.pie.rememberPieChart
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

internal data class ChartDrillRequest(
    val title: String,
    val range: PeriodRange?,
    val detailType: Int? = null,
    val smallTypeId: Long = 0L,
    val bigTypeId: Long = 0L,
    val tagId: Long = 0L,
    val shopId: Long = 0L,
    val accountId: Long = 0L,
    val onlyNoTag: Boolean = false,
    val onlyNoShop: Boolean = false,
    val allBooks: Boolean = false,
)

@Composable
private fun rememberChartPalette(): List<Color> {
    val scheme = MiuixTheme.colorScheme
    return remember(
        scheme.primary,
        scheme.error,
        scheme.primaryContainer,
        scheme.tertiaryContainer,
        scheme.onTertiaryContainer,
        scheme.secondary,
        scheme.onPrimaryVariant,
        scheme.onSurfaceVariantSummary,
    ) {
        listOf(
            scheme.primary,
            scheme.error,
            scheme.primaryContainer,
            scheme.tertiaryContainer,
            scheme.onTertiaryContainer,
            scheme.secondary,
            scheme.onPrimaryVariant,
            scheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
internal fun ChartPage(
    books: List<BookEntity>,
    currentBook: BookEntity?,
    allDetails: List<DetailEntity>,
    accounts: List<AccountEntity>,
    members: List<MemberEntity>,
    currencies: Map<Int, CurrencyEntity>,
    monthStart: Int,
    weekStart: Int,
    displaySettings: DisplaySettings,
    amountsHidden: Boolean,
    onToggleAmountsHidden: () -> Unit,
    onOpenAddAccount: () -> Unit,
    onOpenChartSettings: () -> Unit,
    onEditDetail: (Long) -> Unit,
    onDrillDown: (ChartDrillRequest) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val isScrolled = listState.canScrollBackward || scrollBehavior.state.overscrollOffset < -1f

    var allBooksScope by remember { mutableStateOf(false) }
    var showScopeSheet by remember { mutableStateOf(false) }
    var periodMode by remember { mutableStateOf(ChartPeriodMode.MONTH) }
    var anchorDate by remember { mutableStateOf(today) }
    var mainTab by remember { mutableIntStateOf(0) } // 0 summary, 1 expense, 2 income, 3 compare
    var expenseDim by remember { mutableStateOf(ChartDimension.SMALL_CATEGORY) }
    var incomeDim by remember { mutableStateOf(ChartDimension.SMALL_CATEGORY) }
    var trendLineMode by remember { mutableStateOf(false) }

    val chartConfig = displaySettings.chart
    val features = displaySettings.features
    val baseCurrencyCode = currencies[currentBook?.currencyId ?: 0]?.code ?: "CNY"
    val scopeTitle = if (allBooksScope) tr("chart.scope_all_books") else (currentBook?.name ?: tr("chart.title"))

    val scopedDetails = remember(allDetails, currentBook?.id, allBooksScope) {
        if (allBooksScope) allDetails else allDetails.filter { it.bookId == (currentBook?.id ?: 1L) }
    }
    val accountNames = remember(accounts) { accounts.associate { it.id to it.name } }
    val defaultMemberName = remember(members) {
        members.firstOrNull { it.isDefault != 0 }?.name ?: tr("common.default_member")
    }
    val activeRange = remember(periodMode, anchorDate, monthStart, weekStart) {
        ChartEngine.activeRange(periodMode, anchorDate, monthStart, weekStart, zone)
    }

    val noTagLabel = tr("chart.bucket.no_tag")
    val noShopLabel = tr("chart.bucket.no_shop")
    val unknownLabel = tr("chart.bucket.other")

    val expenseBreakdown = remember(
        scopedDetails, expenseDim, activeRange, accountNames, defaultMemberName,
        chartConfig.showTagNone, chartConfig.showShopNone, noTagLabel, noShopLabel, unknownLabel,
    ) {
        ChartEngine.computeBreakdown(
            details = scopedDetails,
            detailType = 0,
            dimension = expenseDim,
            range = activeRange,
            accountNames = accountNames,
            defaultMemberName = defaultMemberName,
            noTagLabel = noTagLabel,
            noShopLabel = noShopLabel,
            unknownLabel = unknownLabel,
            showTagNone = chartConfig.showTagNone,
            showShopNone = chartConfig.showShopNone,
        )
    }
    val incomeBreakdown = remember(
        scopedDetails, incomeDim, activeRange, accountNames, defaultMemberName,
        chartConfig.showTagNone, chartConfig.showShopNone, noTagLabel, noShopLabel, unknownLabel,
    ) {
        ChartEngine.computeBreakdown(
            details = scopedDetails,
            detailType = 1,
            dimension = incomeDim,
            range = activeRange,
            accountNames = accountNames,
            defaultMemberName = defaultMemberName,
            noTagLabel = noTagLabel,
            noShopLabel = noShopLabel,
            unknownLabel = unknownLabel,
            showTagNone = chartConfig.showTagNone,
            showShopNone = chartConfig.showShopNone,
        )
    }
    val trendPoints = remember(scopedDetails, periodMode, anchorDate, monthStart, weekStart) {
        ChartEngine.computeTrend(scopedDetails, periodMode, anchorDate, monthStart, weekStart, zone)
    }
    val summary = remember(scopedDetails, periodMode, anchorDate, monthStart, weekStart) {
        ChartEngine.computeSummary(scopedDetails, periodMode, anchorDate, monthStart, weekStart, zoneId = zone)
    }

    val availableDims = remember(features) {
        buildList {
            add(ChartDimension.SMALL_CATEGORY)
            add(ChartDimension.BIG_CATEGORY)
            if (features.tag) add(ChartDimension.TAG)
            if (features.member) add(ChartDimension.MEMBER)
            if (features.shop) add(ChartDimension.SHOP)
            add(ChartDimension.ACCOUNT)
        }
    }

    val periodLabel = remember(periodMode, anchorDate, activeRange) {
        when (periodMode) {
            ChartPeriodMode.WEEK -> {
                if (activeRange != null) {
                    val s = Instant.ofEpochMilli(activeRange.startMs).atZone(zone).toLocalDate()
                    val e = Instant.ofEpochMilli(activeRange.endMs - 1L).atZone(zone).toLocalDate()
                    "${s.monthValue}/${s.dayOfMonth} - ${e.monthValue}/${e.dayOfMonth}"
                } else {
                    ""
                }
            }
            ChartPeriodMode.MONTH -> tr("detail.list.month_title", anchorDate.year, anchorDate.monthValue)
            ChartPeriodMode.YEAR -> tr("detail.list.year_title", anchorDate.year)
            ChartPeriodMode.ALL -> tr("detail.list.mode_all")
        }
    }

    val isCurrentPeriod = periodMode == ChartPeriodMode.ALL ||
        ChartEngine.activeRange(periodMode, today, monthStart, weekStart, zone) == activeRange

    fun drillSlice(detailType: Int, dim: ChartDimension, slice: ChartSlice) {
        val req = when (dim) {
            ChartDimension.SMALL_CATEGORY -> ChartDrillRequest(
                title = slice.label,
                range = activeRange,
                detailType = detailType,
                smallTypeId = slice.refId,
                allBooks = allBooksScope,
            )
            ChartDimension.BIG_CATEGORY -> ChartDrillRequest(
                title = slice.label,
                range = activeRange,
                detailType = detailType,
                bigTypeId = slice.refId,
                allBooks = allBooksScope,
            )
            ChartDimension.TAG -> ChartDrillRequest(
                title = slice.label,
                range = activeRange,
                detailType = detailType,
                tagId = slice.refId,
                onlyNoTag = slice.isNoneBucket,
                allBooks = allBooksScope,
            )
            ChartDimension.SHOP -> ChartDrillRequest(
                title = slice.label,
                range = activeRange,
                detailType = detailType,
                shopId = slice.refId,
                onlyNoShop = slice.isNoneBucket,
                allBooks = allBooksScope,
            )
            ChartDimension.ACCOUNT -> ChartDrillRequest(
                title = slice.label,
                range = activeRange,
                detailType = detailType,
                accountId = slice.refId,
                allBooks = allBooksScope,
            )
            ChartDimension.MEMBER -> ChartDrillRequest(
                title = slice.label,
                range = activeRange,
                detailType = detailType,
                allBooks = allBooksScope,
            )
        }
        onDrillDown(req)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = scopeTitle,
                expandable = false,
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = isScrolled,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    if (books.size > 1) {
                        TopBarIconButton(
                            onClick = { showScopeSheet = true },
                            icon = iconBook,
                            contentDescription = tr("chart.scope_title"),
                        )
                    }
                },
                actions = {
                    TopBarIconButton(
                        onClick = onToggleAmountsHidden,
                        icon = if (amountsHidden) iconHide else iconShow,
                        contentDescription = tr(if (amountsHidden) "common.show_amount" else "common.hide_amount"),
                    )
                    TopBarIconButton(
                        onClick = onOpenChartSettings,
                        icon = iconSettings,
                        contentDescription = tr("settings.chart"),
                    )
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
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollBehavior))
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = maxOf(innerPadding.calculateBottomPadding(), contentPadding.calculateBottomPadding()) + 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (accounts.isEmpty()) {
                        item(key = "chart_empty_accounts") {
                            Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    ColoredSymbolBadge(
                                        icon = iconChart,
                                        color = MiuixTheme.colorScheme.tertiaryContainer,
                                        tint = MiuixTheme.colorScheme.onTertiaryContainer,
                                        sizeDp = 52,
                                        iconSizeDp = 28,
                                        cornerDp = 14,
                                    )
                                    Text(
                                        tr("accounts.empty_title"),
                                        style = MiuixTheme.textStyles.headline2,
                                        color = MiuixTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        tr("chart.empty_accounts_summary"),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Button(
                                        onClick = onOpenAddAccount,
                                        colors = ButtonDefaults.buttonColorsPrimary(),
                                    ) {
                                        Text(tr("account.title_new"), color = MiuixTheme.colorScheme.onPrimary)
                                    }
                                }
                            }
                        }
                    } else {
                        // Period granularity switcher
                        item(key = "chart_period_mode") {
                            SegmentedTypeRow(
                                tabs = listOf(
                                    tr("chart.period.week"),
                                    tr("chart.period.month"),
                                    tr("chart.period.year"),
                                    tr("chart.period.all"),
                                ),
                                selectedIndex = periodMode.ordinal,
                                onSelect = { periodMode = ChartPeriodMode.entries[it] },
                            )
                        }

                        // Period arrows navigator
                        if (periodMode != ChartPeriodMode.ALL) {
                            item(key = "chart_period_nav") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    IconButton(onClick = { anchorDate = ChartEngine.shiftAnchor(periodMode, anchorDate, -1) }) {
                                        Icon(iconBack, tr("common.back"), tint = MiuixTheme.colorScheme.onSurface)
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MiuixTheme.colorScheme.surfaceContainerHigh,
                                        ) {
                                            Text(
                                                text = periodLabel,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                                style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
                                                color = MiuixTheme.colorScheme.onSurface,
                                            )
                                        }
                                        if (!isCurrentPeriod) {
                                            Text(
                                                text = tr("chart.back_today"),
                                                style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                                                color = MiuixTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(MiuixTheme.colorScheme.tertiaryContainer)
                                                    .clickable { anchorDate = today }
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                    IconButton(onClick = { anchorDate = ChartEngine.shiftAnchor(periodMode, anchorDate, 1) }) {
                                        Icon(iconChevronForward, null, tint = MiuixTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }

                        // View mode switcher: Summary / Expense / Income / Compare
                        item(key = "chart_main_tabs") {
                            SegmentedTypeRow(
                                tabs = listOf(
                                    tr("chart.tab.summary"),
                                    tr("chart.tab.expense"),
                                    tr("chart.tab.income"),
                                    tr("chart.tab.compare"),
                                ),
                                selectedIndex = mainTab,
                                onSelect = { mainTab = it },
                                insideCard = true,
                            )
                        }

                        when (mainTab) {
                            0 -> {
                                val ordered = chartConfig.cardOrder.ifEmpty { ChartCardIds.defaultOrder }
                                ordered.forEach { cardId ->
                                    when (cardId) {
                                        ChartCardIds.EXPENSE -> item(key = "card_expense") {
                                            VicoPieCard(
                                                title = tr("chart.card.expense"),
                                                breakdown = expenseBreakdown,
                                                dimension = expenseDim,
                                                availableDims = availableDims,
                                                baseCode = baseCurrencyCode,
                                                amountsHidden = amountsHidden,
                                                accentColor = expenseColor(),
                                                compactList = true,
                                                onDimensionChange = { expenseDim = it },
                                                onSliceClick = { drillSlice(0, expenseDim, it) },
                                            )
                                        }
                                        ChartCardIds.INCOME -> item(key = "card_income") {
                                            VicoPieCard(
                                                title = tr("chart.card.income"),
                                                breakdown = incomeBreakdown,
                                                dimension = incomeDim,
                                                availableDims = availableDims,
                                                baseCode = baseCurrencyCode,
                                                amountsHidden = amountsHidden,
                                                accentColor = incomeColor(),
                                                compactList = true,
                                                onDimensionChange = { incomeDim = it },
                                                onSliceClick = { drillSlice(1, incomeDim, it) },
                                            )
                                        }
                                        ChartCardIds.COMPARE -> item(key = "card_compare") {
                                            VicoTrendCard(
                                                points = trendPoints,
                                                lineMode = trendLineMode,
                                                baseCode = baseCurrencyCode,
                                                amountsHidden = amountsHidden,
                                                compactList = true,
                                                onToggleLineMode = { trendLineMode = it },
                                                onPointClick = { pt ->
                                                    onDrillDown(
                                                        ChartDrillRequest(
                                                            title = pt.label,
                                                            range = pt.range,
                                                            allBooks = allBooksScope,
                                                        ),
                                                    )
                                                },
                                            )
                                        }
                                        ChartCardIds.SUMMARY -> if (chartConfig.showSummary) {
                                            item(key = "card_summary") {
                                                ChartSummaryCard(
                                                    summary = summary,
                                                    showComparison = periodMode != ChartPeriodMode.ALL,
                                                    baseCode = baseCurrencyCode,
                                                    amountsHidden = amountsHidden,
                                                    onEditDetail = onEditDetail,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            1 -> item(key = "tab_expense_card") {
                                VicoPieCard(
                                    title = tr("chart.card.expense"),
                                    breakdown = expenseBreakdown,
                                    dimension = expenseDim,
                                    availableDims = availableDims,
                                    baseCode = baseCurrencyCode,
                                    amountsHidden = amountsHidden,
                                    accentColor = expenseColor(),
                                    compactList = false,
                                    onDimensionChange = { expenseDim = it },
                                    onSliceClick = { drillSlice(0, expenseDim, it) },
                                )
                            }
                            2 -> item(key = "tab_income_card") {
                                VicoPieCard(
                                    title = tr("chart.card.income"),
                                    breakdown = incomeBreakdown,
                                    dimension = incomeDim,
                                    availableDims = availableDims,
                                    baseCode = baseCurrencyCode,
                                    amountsHidden = amountsHidden,
                                    accentColor = incomeColor(),
                                    compactList = false,
                                    onDimensionChange = { incomeDim = it },
                                    onSliceClick = { drillSlice(1, incomeDim, it) },
                                )
                            }
                            else -> item(key = "tab_compare_card") {
                                VicoTrendCard(
                                    points = trendPoints,
                                    lineMode = trendLineMode,
                                    baseCode = baseCurrencyCode,
                                    amountsHidden = amountsHidden,
                                    compactList = false,
                                    onToggleLineMode = { trendLineMode = it },
                                    onPointClick = { pt ->
                                        onDrillDown(
                                            ChartDrillRequest(
                                                title = pt.label,
                                                range = pt.range,
                                                allBooks = allBooksScope,
                                            ),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Book / all-books scope chooser
    AppBottomSheet(
        show = showScopeSheet,
        title = tr("chart.scope_title"),
        onDismissRequest = { showScopeSheet = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = sheetPadding.calculateTopPadding() + 8.dp, bottom = sheetPadding.calculateBottomPadding() + 16.dp),
        ) {
            BasicComponent(
                title = currentBook?.name ?: tr("common.default_book"),
                endActions = {
                    if (!allBooksScope) Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary)
                },
                onClick = {
                    allBooksScope = false
                    showScopeSheet = false
                },
            )
            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            BasicComponent(
                title = tr("chart.scope_all_books"),
                endActions = {
                    if (allBooksScope) Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary)
                },
                onClick = {
                    allBooksScope = true
                    showScopeSheet = false
                },
            )
        }
    }
}

@Composable
private fun VicoPieCard(
    title: String,
    breakdown: ChartBreakdown,
    dimension: ChartDimension,
    availableDims: List<ChartDimension>,
    baseCode: String,
    amountsHidden: Boolean,
    accentColor: Color,
    compactList: Boolean,
    onDimensionChange: (ChartDimension) -> Unit,
    onSliceClick: (ChartSlice) -> Unit,
) {
    val modelProducer = remember { PieChartModelProducer() }
    val chartPalette = rememberChartPalette()
    val sliceColors = remember(breakdown.slices, chartPalette) {
        if (breakdown.slices.isEmpty()) listOf(chartPalette.first())
        else breakdown.slices.map { chartPalette[it.colorIndex % chartPalette.size] }
    }

    LaunchedEffect(breakdown.slices) {
        if (breakdown.slices.isNotEmpty()) {
            modelProducer.runTransaction {
                pieModel {
                    series(breakdown.slices.map { it.amountCents / 100.0 })
                }
            }
        }
    }

    Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Text(
                    text = Money.format(breakdown.visibleTotalCents, baseCode, hidden = amountsHidden),
                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Bold),
                    color = accentColor,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                availableDims.forEach { dim ->
                    ActionCapsule(
                        label = tr(dim.labelKey),
                        selected = dimension == dim,
                        onClick = { onDimensionChange(dim) },
                    )
                }
            }

            if (breakdown.slices.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(110.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        tr("chart.empty_period"),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            } else {
                val slices = remember(sliceColors) {
                    sliceColors.map { PieChart.Slice(fill = Fill(it)) }
                }
                val pieChart = rememberPieChart(
                    sliceProvider = PieChart.SliceProvider.series(slices),
                    spacing = 2.dp,
                    outerSize = PieSize.Outer.Fill,
                    innerSize = PieSize.Inner.fixed(56.dp),
                )
                Box(
                    modifier = Modifier.fillMaxWidth().height(200.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    PieChartHost(
                        chart = pieChart,
                        modelProducer = modelProducer,
                        modifier = Modifier.size(190.dp),
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = tr("chart.total_count", breakdown.totalCount),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Text(
                            text = Money.format(breakdown.visibleTotalCents, baseCode, showSymbol = false, hidden = amountsHidden),
                            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Bold),
                            color = MiuixTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }

                val shownSlices = if (compactList) breakdown.slices.take(5) else breakdown.slices
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    shownSlices.forEachIndexed { idx, slice ->
                        val color = chartPalette[slice.colorIndex % chartPalette.size]
                        val pct = (slice.fraction * 100f).let { "%.1f%%".format(it) }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSliceClick(slice) }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier.size(10.dp).clip(CircleShape).background(color),
                                )
                                Text(
                                    text = "${idx + 1}. ${slice.label}",
                                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                    color = MiuixTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "$pct · ${tr("chart.count_suffix", slice.count)}",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Text(
                                    text = Money.format(slice.amountCents, baseCode, hidden = amountsHidden),
                                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(slice.fraction.coerceIn(0.02f, 1f))
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(color),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VicoTrendCard(
    points: List<ChartTrendPoint>,
    lineMode: Boolean,
    baseCode: String,
    amountsHidden: Boolean,
    compactList: Boolean,
    onToggleLineMode: (Boolean) -> Unit,
    onPointClick: (ChartTrendPoint) -> Unit,
) {
    val expColor = expenseColor()
    val incColor = incomeColor()
    val axisLabelColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val modelProducer = remember { CartesianChartModelProducer() }
    val hasData = remember(points) { points.any { it.expenseCents > 0L || it.incomeCents > 0L } }
    // Vico's aligned horizontal axis placer divides by the x step; a single data point yields a
    // zero x length/step and NaNs that loop forever in getLabelValues. Pad to two slots.
    val chartPoints = remember(points) {
        when {
            points.size >= 2 -> points
            points.size == 1 -> listOf(
                points[0],
                points[0].copy(label = "", expenseCents = 0L, incomeCents = 0L),
            )
            else -> points
        }
    }

    LaunchedEffect(chartPoints, lineMode, hasData) {
        if (hasData) {
            modelProducer.runTransaction {
                val expSeries = chartPoints.map { it.expenseCents / 100.0 }
                val incSeries = chartPoints.map { it.incomeCents / 100.0 }
                if (lineMode) {
                    lineModel {
                        series(expSeries)
                        series(incSeries)
                    }
                } else {
                    columnModel {
                        series(expSeries)
                        series(incSeries)
                    }
                }
            }
        }
    }

    val xFormatter = remember(chartPoints) {
        CartesianValueFormatter { _, value, _ ->
            val i = value.roundToInt()
            chartPoints.getOrNull(i)?.label ?: ""
        }
    }
    val yFormatter = remember {
        CartesianValueFormatter { _, value, _ ->
            when {
                abs(value) >= 10000.0 -> "%.1fw".format(value / 10000.0)
                abs(value) >= 1000.0 -> "%.1fk".format(value / 1000.0)
                else -> "%.0f".format(value)
            }
        }
    }

    Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    tr("chart.card.compare"),
                    style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionCapsule(
                        label = tr("chart.style.bar"),
                        selected = !lineMode,
                        onClick = { onToggleLineMode(false) },
                    )
                    ActionCapsule(
                        label = tr("chart.style.line"),
                        selected = lineMode,
                        onClick = { onToggleLineMode(true) },
                    )
                }
            }

            // Legend row
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendDot(tr("detail.type.expense"), expColor)
                LegendDot(tr("detail.type.income"), incColor)
            }

            if (!hasData) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(110.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        tr("chart.empty_period"),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            } else {
                val axisTextStyle = MiuixTheme.textStyles.footnote1.copy(color = axisLabelColor)
                val axisText = rememberTextComponent(
                    style = axisTextStyle,
                )
                val layer = if (lineMode) {
                    val expLine = remember(expColor) {
                        LineCartesianLayer.Line(fill = LineCartesianLayer.LineFill.single(Fill(expColor)))
                    }
                    val incLine = remember(incColor) {
                        LineCartesianLayer.Line(fill = LineCartesianLayer.LineFill.single(Fill(incColor)))
                    }
                    rememberLineCartesianLayer(
                        lineProvider = LineCartesianLayer.LineProvider.series(expLine, incLine),
                    )
                } else {
                    rememberColumnCartesianLayer(
                        columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                            rememberLineComponent(
                                fill = Fill(expColor),
                                thickness = 10.dp,
                                shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp),
                            ),
                            rememberLineComponent(
                                fill = Fill(incColor),
                                thickness = 10.dp,
                                shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp),
                            ),
                        ),
                    )
                }
                val chart = rememberCartesianChart(
                    layer,
                    startAxis = VerticalAxis.rememberStart(label = axisText, valueFormatter = yFormatter),
                    bottomAxis = HorizontalAxis.rememberBottom(label = axisText, valueFormatter = xFormatter),
                )
                CartesianChartHost(
                    chart = chart,
                    modelProducer = modelProducer,
                    modifier = Modifier.fillMaxWidth().height(210.dp),
                )

                val nonEmptyPoints = remember(points) {
                    points.filter { it.expenseCents > 0L || it.incomeCents > 0L }.reversed()
                }
                val shown = if (compactList) nonEmptyPoints.take(5) else nonEmptyPoints
                Column(modifier = Modifier.fillMaxWidth()) {
                    shown.forEachIndexed { idx, pt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onPointClick(pt) }
                                .padding(vertical = 7.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = pt.label,
                                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                color = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier.width(64.dp),
                            )
                            Text(
                                text = "-${Money.format(pt.expenseCents, baseCode, showSymbol = false, hidden = amountsHidden)}",
                                style = MiuixTheme.textStyles.footnote1,
                                color = expColor,
                            )
                            Text(
                                text = "+${Money.format(pt.incomeCents, baseCode, showSymbol = false, hidden = amountsHidden)}",
                                style = MiuixTheme.textStyles.footnote1,
                                color = incColor,
                            )
                            Text(
                                text = Money.format(pt.balanceCents, baseCode, showSymbol = false, hidden = amountsHidden),
                                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                        if (idx < shown.lastIndex) {
                            HorizontalDivider(Modifier.padding(horizontal = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartSummaryCard(
    summary: ChartSummary,
    showComparison: Boolean,
    baseCode: String,
    amountsHidden: Boolean,
    onEditDetail: (Long) -> Unit,
) {
    val expColor = expenseColor()
    val incColor = incomeColor()

    fun deltaText(cur: Long, prev: Long): String? {
        if (!showComparison || prev <= 0L) return null
        val pct = ((cur - prev) * 100.0 / prev.toDouble())
        val sign = if (pct >= 0) "+" else ""
        return tr("chart.summary.vs_prev", "$sign${"%.1f".format(pct)}%")
    }

    Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                tr("chart.card.summary"),
                style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
                color = MiuixTheme.colorScheme.onSurface,
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricTile(
                    label = tr("detail.list.expense_label"),
                    value = Money.format(summary.expenseCents, baseCode, hidden = amountsHidden),
                    sub = deltaText(summary.expenseCents, summary.prevExpenseCents),
                    color = expColor,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = tr("detail.list.income_label"),
                    value = Money.format(summary.incomeCents, baseCode, hidden = amountsHidden),
                    sub = deltaText(summary.incomeCents, summary.prevIncomeCents),
                    color = incColor,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricTile(
                    label = tr("detail.list.balance_label"),
                    value = Money.format(summary.balanceCents, baseCode, hidden = amountsHidden),
                    sub = tr("chart.total_count", summary.recordCount),
                    color = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = tr("chart.summary.daily_avg_expense"),
                    value = Money.format(summary.dailyAvgExpenseCents, baseCode, hidden = amountsHidden),
                    sub = tr("chart.summary.daily_avg_income", Money.format(summary.dailyAvgIncomeCents, baseCode, hidden = amountsHidden)),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.weight(1f),
                )
            }

            if (summary.topExpense != null || summary.topIncome != null) {
                HorizontalDivider()
                summary.topExpense?.let { d ->
                    BasicComponent(
                        title = tr("chart.summary.top_expense"),
                        summary = listOfNotNull(d.smallTypeName ?: d.bigTypeName, d.remark).joinToString(" · "),
                        endActions = {
                            Text(
                                Money.format(ChartEngine.netAmountCents(d), baseCode, hidden = amountsHidden),
                                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                                color = expColor,
                            )
                        },
                        onClick = { onEditDetail(d.id) },
                    )
                }
                summary.topIncome?.let { d ->
                    BasicComponent(
                        title = tr("chart.summary.top_income"),
                        summary = listOfNotNull(d.smallTypeName ?: d.bigTypeName, d.remark).joinToString(" · "),
                        endActions = {
                            Text(
                                Money.format(ChartEngine.netAmountCents(d), baseCode, hidden = amountsHidden),
                                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                                color = incColor,
                            )
                        },
                        onClick = { onEditDetail(d.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    sub: String?,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        Text(
            value,
            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!sub.isNullOrBlank()) {
            Text(
                sub,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
    }
}
