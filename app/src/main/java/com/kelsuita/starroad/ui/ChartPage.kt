package com.kelsuita.starroad.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
import com.patrykandpatrick.vico.compose.cartesian.data.lineModel
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoZoomState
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
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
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
private fun rememberChartPalette(isExpense: Boolean): List<Color> {
    val expenseRed = LocalExpenseRedIncomeGreen.current
    return remember(isExpense, expenseRed) {
        val base = listOf(
            Color(0xFFE55A42),
            Color(0xFFE4B218),
            Color(0xFFE49110),
            Color(0xFF2AA6DA),
            Color(0xFF237FD9),
            Color(0xFFB4CD0E),
            Color(0xFF0C8F85),
        )
        val reverse = if (isExpense) !expenseRed else expenseRed
        if (reverse) base.reversed() else base
    }
}

/** Original Xiaoxing chart line/bar colors (night variants use the softer translucent tones). */
@Composable
private fun chartLineColor(isExpense: Boolean, isBalance: Boolean = false): Color {
    val dark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val expenseRed = LocalExpenseRedIncomeGreen.current
    return when {
        isBalance -> if (dark) Color(0xCC9CCAFF) else Color(0xE5237FD9)
        isExpense == expenseRed -> if (dark) Color(0xCCFFB3B1) else Color(0xE5E55A42)
        else -> if (dark) Color(0xCC50DE9E) else Color(0xE50C8F85)
    }
}

@Composable
private fun ChartDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(0.5.dp)
            .background(MiuixTheme.colorScheme.surfaceContainerHighest),
    )
}

/**
 * Report page modelled after Xiaoxing's original chart page:
 * - Date period in the top bar with previous/next navigation and a period picker.
 * - Card order from [ChartHomeConfig.cardOrder]: expense breakdown, income breakdown, balance
 *   comparison and summary.
 * - Each breakdown card has dimension tabs, donut + legend, monthly trend line and a tappable
 *   textual summary row that drills into the detail list.
 */
@Suppress("UNUSED_PARAMETER")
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
    configMap: Map<String, String>,
    amountsHidden: Boolean,
    onToggleAmountsHidden: () -> Unit,
    onOpenAddAccount: () -> Unit,
    onOpenChartSettings: () -> Unit,
    onSaveChartSummary: (String, String) -> Unit,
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

    var allBooksScope by remember { mutableStateOf(false) }
    var showScopeSheet by remember { mutableStateOf(false) }
    var showPeriodSheet by remember { mutableStateOf(false) }
    var showSummarySheet by remember { mutableStateOf(false) }
    var periodMode by remember { mutableStateOf(ChartPeriodMode.MONTH) }
    var anchorDate by remember { mutableStateOf(today) }
    var expenseDim by remember { mutableStateOf(ChartDimension.SMALL_CATEGORY) }
    var incomeDim by remember { mutableStateOf(ChartDimension.SMALL_CATEGORY) }
    val summaryInputState = rememberTextFieldState()

    val chartConfig = displaySettings.chart
    val features = displaySettings.features
    val baseCurrencyCode = currencies[currentBook?.currencyId ?: 0]?.code ?: "CNY"
    val scopeTitle = if (allBooksScope) tr("chart.scope_all_books") else (currentBook?.name ?: tr("chart.title"))

    val scopedDetails = remember(allDetails, currentBook?.id, allBooksScope) {
        if (allBooksScope) allDetails else allDetails.filter { it.bookId == (currentBook?.id ?: 1L) }
    }
    val accountNames = remember(accounts) { accounts.associate { it.id to it.name } }
    val memberNames = remember(members) { members.associate { it.id to it.name } }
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
        scopedDetails, expenseDim, activeRange, accountNames, memberNames, defaultMemberName,
        chartConfig.showTagNone, chartConfig.showShopNone, noTagLabel, noShopLabel, unknownLabel,
    ) {
        ChartEngine.computeBreakdown(
            details = scopedDetails,
            detailType = 0,
            dimension = expenseDim,
            range = activeRange,
            accountNames = accountNames,
            memberNames = memberNames,
            defaultMemberName = defaultMemberName,
            noTagLabel = noTagLabel,
            noShopLabel = noShopLabel,
            unknownLabel = unknownLabel,
            showTagNone = chartConfig.showTagNone,
            showShopNone = chartConfig.showShopNone,
        )
    }
    val incomeBreakdown = remember(
        scopedDetails, incomeDim, activeRange, accountNames, memberNames, defaultMemberName,
        chartConfig.showTagNone, chartConfig.showShopNone, noTagLabel, noShopLabel, unknownLabel,
    ) {
        ChartEngine.computeBreakdown(
            details = scopedDetails,
            detailType = 1,
            dimension = incomeDim,
            range = activeRange,
            accountNames = accountNames,
            memberNames = memberNames,
            defaultMemberName = defaultMemberName,
            noTagLabel = noTagLabel,
            noShopLabel = noShopLabel,
            unknownLabel = unknownLabel,
            showTagNone = chartConfig.showTagNone,
            showShopNone = chartConfig.showShopNone,
        )
    }
    val monthlyPoints = remember(scopedDetails, periodMode, anchorDate) {
        ChartEngine.computeMonthlyTrend(scopedDetails, anchorDate, periodMode, zone)
    }
    val summary = remember(scopedDetails, periodMode, anchorDate, monthStart, weekStart) {
        ChartEngine.computeSummary(scopedDetails, periodMode, anchorDate, monthStart, weekStart, zoneId = zone)
    }
    val periodItems = remember(scopedDetails, activeRange) {
        scopedDetails.filter { d ->
            ChartEngine.isEligible(d) && (activeRange == null || activeRange.contains(d.timeMs))
        }
    }
    val expenseCount = remember(periodItems) { periodItems.count { it.detailType == 0 } }
    val incomeCount = remember(periodItems) { periodItems.count { it.detailType == 1 } }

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
    val orderedCards = remember(chartConfig.cardOrder) {
        (chartConfig.cardOrder.filter { it in ChartCardIds.defaultOrder } + ChartCardIds.defaultOrder).distinct()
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
    val summaryKey = "chart_summary:${if (allBooksScope) 0L else (currentBook?.id ?: 0L)}:$periodLabel"
    val currentSummaryText = configMap[summaryKey].orEmpty()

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

    fun drillType(detailType: Int) {
        onDrillDown(
            ChartDrillRequest(
                title = tr(if (detailType == 0) "chart.card.expense" else "chart.card.income"),
                range = activeRange,
                detailType = detailType,
                allBooks = allBooksScope,
            ),
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            ChartTopBar(
                periodLabel = periodLabel,
                arrowsEnabled = periodMode != ChartPeriodMode.ALL,
                showScopeIcon = books.size > 1,
                pageBackground = pageBackground,
                onPrev = { anchorDate = ChartEngine.shiftAnchor(periodMode, anchorDate, -1) },
                onNext = { anchorDate = ChartEngine.shiftAnchor(periodMode, anchorDate, 1) },
                onPeriodClick = { showPeriodSheet = true },
                onOpenScope = { showScopeSheet = true },
                amountsHidden = amountsHidden,
                onToggleAmountsHidden = onToggleAmountsHidden,
                onOpenSettings = onOpenChartSettings,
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
                        .overScrollVertical(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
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
                        if (books.size > 1) {
                            item(key = "chart_scope_card") {
                                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { showScopeSheet = true }
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(MiuixTheme.colorScheme.primary),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = scopeTitle,
                                            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                            color = MiuixTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Icon(iconChevronForward, null, tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                    }
                                }
                            }
                        }

                        orderedCards.forEach { cardId ->
                            when (cardId) {
                                ChartCardIds.EXPENSE -> item(key = "card_expense") {
                                    ReportBreakdownCard(
                                        detailType = 0,
                                        breakdown = expenseBreakdown,
                                        dimension = expenseDim,
                                        availableDims = availableDims,
                                        baseCode = baseCurrencyCode,
                                        amountsHidden = amountsHidden,
                                        monthlyPoints = monthlyPoints,
                                        summary = summary,
                                        periodCount = expenseCount,
                                        periodMode = periodMode,
                                        onDimensionChange = { expenseDim = it },
                                        onSliceClick = { drillSlice(0, expenseDim, it) },
                                        onDrillAll = { drillType(0) },
                                        onDrillMonthly = { range ->
                                            onDrillDown(
                                                ChartDrillRequest(
                                                    title = tr("chart.type.speeding_month"),
                                                    range = range,
                                                    detailType = 0,
                                                    allBooks = allBooksScope,
                                                ),
                                            )
                                        },
                                    )
                                }
                                ChartCardIds.INCOME -> item(key = "card_income") {
                                    ReportBreakdownCard(
                                        detailType = 1,
                                        breakdown = incomeBreakdown,
                                        dimension = incomeDim,
                                        availableDims = availableDims,
                                        baseCode = baseCurrencyCode,
                                        amountsHidden = amountsHidden,
                                        monthlyPoints = monthlyPoints,
                                        summary = summary,
                                        periodCount = incomeCount,
                                        periodMode = periodMode,
                                        onDimensionChange = { incomeDim = it },
                                        onSliceClick = { drillSlice(1, incomeDim, it) },
                                        onDrillAll = { drillType(1) },
                                        onDrillMonthly = { range ->
                                            onDrillDown(
                                                ChartDrillRequest(
                                                    title = tr("chart.type.income_month"),
                                                    range = range,
                                                    detailType = 1,
                                                    allBooks = allBooksScope,
                                                ),
                                            )
                                        },
                                    )
                                }
                                ChartCardIds.COMPARE -> item(key = "card_compare") {
                                    BalanceReportCard(
                                        summary = summary,
                                        incomeTotalCents = summary.incomeCents,
                                        expenseTotalCents = summary.expenseCents,
                                        monthlyPoints = monthlyPoints,
                                        baseCode = baseCurrencyCode,
                                        amountsHidden = amountsHidden,
                                        periodMode = periodMode,
                                        onDrillAll = {
                                            onDrillDown(
                                                ChartDrillRequest(
                                                    title = tr("chart.balance"),
                                                    range = activeRange,
                                                    allBooks = allBooksScope,
                                                ),
                                            )
                                        },
                                        onDrillMonthly = { range ->
                                            onDrillDown(
                                                ChartDrillRequest(
                                                    title = tr("chart.type.balance"),
                                                    range = range,
                                                    allBooks = allBooksScope,
                                                ),
                                            )
                                        },
                                    )
                                }
                                ChartCardIds.SUMMARY -> if (chartConfig.showSummary && !allBooksScope) {
                                    item(key = "card_summary") {
                                        ChartSummaryCard(
                                            summaryText = currentSummaryText,
                                            onEdit = {
                                                summaryInputState.setTextAndPlaceCursorAtEnd(currentSummaryText)
                                                showSummarySheet = true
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

    // Book / all-books scope chooser
    AppBottomSheet(
        show = showScopeSheet,
        title = tr("chart.scope_title"),
        onDismissRequest = { showScopeSheet = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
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

    // Period mode chooser
    AppBottomSheet(
        show = showPeriodSheet,
        title = tr("chart.period.title"),
        onDismissRequest = { showPeriodSheet = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
        ) {
            listOf(
                ChartPeriodMode.WEEK to tr("chart.period.week"),
                ChartPeriodMode.MONTH to tr("chart.period.month"),
                ChartPeriodMode.YEAR to tr("chart.period.year"),
                ChartPeriodMode.ALL to tr("chart.period.all"),
            ).forEach { (mode, label) ->
                BasicComponent(
                    title = label,
                    endActions = {
                        if (periodMode == mode) Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary)
                    },
                    onClick = {
                        periodMode = mode
                        showPeriodSheet = false
                    },
                )
            }
            if (!isCurrentPeriod) {
                BasicComponent(
                    title = tr("chart.back_today"),
                    onClick = {
                        anchorDate = today
                        showPeriodSheet = false
                    },
                )
            }
        }
    }

    // Chart summary editor (Xiaoxing-style free-form summary card)
    AppBottomSheet(
        show = showSummarySheet,
        title = tr("chart.summary.title", periodLabel),
        onDismissRequest = { showSummarySheet = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetTextField(
                state = summaryInputState,
                label = tr("chart.summary_hint"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 6),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(
                    text = tr("common.cancel"),
                    onClick = { showSummarySheet = false },
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        onSaveChartSummary(summaryKey, summaryInputState.text.toString().trim())
                        showSummarySheet = false
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                }
            }
        }
    }
}

@Composable
private fun ChartTopBar(
    periodLabel: String,
    arrowsEnabled: Boolean,
    showScopeIcon: Boolean,
    pageBackground: Color,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPeriodClick: () -> Unit,
    onOpenScope: () -> Unit,
    amountsHidden: Boolean,
    onToggleAmountsHidden: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(pageBackground)
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 8.dp),
    ) {
        if (showScopeIcon) {
            IconButton(
                onClick = onOpenScope,
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                Icon(iconBook, tr("chart.scope_title"), tint = MiuixTheme.colorScheme.onSurface)
            }
        }
        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IconButton(
                onClick = onPrev,
                enabled = arrowsEnabled,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    iconBack,
                    tr("common.back"),
                    tint = if (arrowsEnabled) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MiuixTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.clickable(onClick = onPeriodClick),
            ) {
                Text(
                    text = periodLabel,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
            IconButton(
                onClick = onNext,
                enabled = arrowsEnabled,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    iconChevronForward,
                    null,
                    tint = if (arrowsEnabled) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                )
            }
        }
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onToggleAmountsHidden) {
                Icon(
                    if (amountsHidden) iconHide else iconShow,
                    tr(if (amountsHidden) "common.show_amount" else "common.hide_amount"),
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
            IconButton(onClick = onOpenSettings) {
                Icon(iconSettings, tr("settings.chart"), tint = MiuixTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun ReportBreakdownCard(
    detailType: Int,
    breakdown: ChartBreakdown,
    dimension: ChartDimension,
    availableDims: List<ChartDimension>,
    baseCode: String,
    amountsHidden: Boolean,
    monthlyPoints: List<ChartTrendPoint>,
    summary: ChartSummary,
    periodCount: Int,
    periodMode: ChartPeriodMode,
    onDimensionChange: (ChartDimension) -> Unit,
    onSliceClick: (ChartSlice) -> Unit,
    onDrillAll: () -> Unit,
    onDrillMonthly: (PeriodRange?) -> Unit,
) {
    val isExpense = detailType == 0
    val chartPalette = rememberChartPalette(isExpense)
    val lineColor = chartLineColor(isExpense)
    val modelProducer = remember { PieChartModelProducer() }
    val otherLabel = tr("chart.bucket.other")
    val legendSlices = remember(breakdown.slices, otherLabel) {
        if (breakdown.slices.size <= 5) {
            breakdown.slices
        } else {
            val rest = breakdown.slices.drop(4)
            breakdown.slices.take(4) + ChartSlice(
                key = "other",
                label = otherLabel,
                refId = 0L,
                isNoneBucket = false,
                amountCents = rest.sumOf { it.amountCents },
                count = rest.sumOf { it.count },
                fraction = rest.fold(0f) { acc, slice -> acc + slice.fraction },
                colorIndex = 4,
            )
        }
    }
    val sliceColors = remember(legendSlices, chartPalette) {
        if (legendSlices.isEmpty()) listOf(chartPalette.first())
        else legendSlices.map { chartPalette[it.colorIndex % chartPalette.size] }
    }

    LaunchedEffect(legendSlices) {
        if (legendSlices.isNotEmpty()) {
            modelProducer.runTransaction {
                pieModel {
                    series(legendSlices.map { it.amountCents / 100.0 })
                }
            }
        }
    }

    val trendValues: (ChartTrendPoint) -> Long = { pt -> if (isExpense) pt.expenseCents else pt.incomeCents }
    val trendTotal = remember(monthlyPoints) { monthlyPoints.sumOf { trendValues(it) } }
    val summaryText = remember(summary, periodCount, periodMode, baseCode, amountsHidden, isExpense) {
        val total = if (isExpense) summary.expenseCents else summary.incomeCents
        val avg = if (isExpense) summary.dailyAvgExpenseCents else summary.dailyAvgIncomeCents
        val amountStr = Money.format(total, baseCode, hidden = amountsHidden)
        val avgStr = Money.format(avg, baseCode, hidden = amountsHidden)
        when {
            periodCount == 0 -> tr(if (isExpense) "chart.empty_speeding" else "chart.empty_income")
            periodMode == ChartPeriodMode.ALL -> tr(
                if (isExpense) "chart.speeding_text_no_avg" else "chart.income_text_no_avg",
                amountStr,
                periodCount,
            )
            else -> tr(
                if (isExpense) "chart.speeding_text" else "chart.income_text",
                amountStr,
                avgStr,
                periodCount,
            )
        }
    }

    Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ChartDimensionTabBar(
                tabs = availableDims.map { tr(it.labelKey) },
                selectedIndex = availableDims.indexOf(dimension).coerceAtLeast(0),
                accentColor = lineColor,
                onSelect = { idx -> availableDims.getOrNull(idx)?.let(onDimensionChange) },
            )

            if (legendSlices.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        tr(if (isExpense) "chart.empty_speeding" else "chart.empty_income"),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(160.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val slices = remember(sliceColors) {
                        sliceColors.map { PieChart.Slice(fill = Fill(it)) }
                    }
                    val pieChart = rememberPieChart(
                        sliceProvider = PieChart.SliceProvider.series(slices),
                        spacing = 0.dp,
                        outerSize = PieSize.Outer.Fill,
                        innerSize = PieSize.Inner.fixed(96.dp),
                    )
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDrillAll),
                        contentAlignment = Alignment.Center,
                    ) {
                        PieChartHost(
                            chart = pieChart,
                            modelProducer = modelProducer,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = tr(if (isExpense) "chart.pie_center_expense" else "chart.pie_center_income"),
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Text(
                                text = Money.format(breakdown.visibleTotalCents, baseCode, hidden = amountsHidden),
                                style = MiuixTheme.textStyles.body2.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp,
                                ),
                                color = MiuixTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.width(24.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        legendSlices.forEachIndexed { idx, slice ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        if (slice.key == "other") onDrillAll() else onSliceClick(slice)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(sliceColors[idx % sliceColors.size]),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = slice.label,
                                    style = MiuixTheme.textStyles.body2.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.5.sp,
                                    ),
                                    color = MiuixTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = Money.format(slice.amountCents, baseCode, showSymbol = false, hidden = amountsHidden),
                                    style = MiuixTheme.textStyles.body2.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.5.sp,
                                    ),
                                    color = MiuixTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            ChartDivider()

            // Monthly trend section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val first = monthlyPoints.firstOrNull()?.range
                        val last = monthlyPoints.lastOrNull()?.range
                        onDrillMonthly(if (first != null && last != null) PeriodRange(first.startMs, last.endMs) else null)
                    }
                    .padding(bottom = 8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tr(if (isExpense) "chart.type.speeding_month" else "chart.type.income_month"),
                        style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    if (periodMode == ChartPeriodMode.YEAR && trendTotal > 0L) {
                        Text(
                            text = tr(
                                "chart.avg_month",
                                Money.format(trendTotal / 12L, baseCode, hidden = amountsHidden),
                            ),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                VicoMonthlyLineChart(
                    points = monthlyPoints,
                    values = trendValues,
                    lineColor = lineColor,
                    amountsHidden = amountsHidden,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }

            ChartDivider()

            // Summary text row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clickable(onClick = onDrillAll)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(lineColor),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = summaryText,
                    style = MiuixTheme.textStyles.body2.copy(fontSize = 13.sp, lineHeight = 19.sp),
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun BalanceReportCard(
    summary: ChartSummary,
    incomeTotalCents: Long,
    expenseTotalCents: Long,
    monthlyPoints: List<ChartTrendPoint>,
    baseCode: String,
    amountsHidden: Boolean,
    periodMode: ChartPeriodMode,
    onDrillAll: () -> Unit,
    onDrillMonthly: (PeriodRange?) -> Unit,
) {
    val balanceCents = incomeTotalCents - expenseTotalCents
    val balanceBlue = chartLineColor(isExpense = false, isBalance = true)
    val balanceColor = if (balanceCents >= 0L) balanceBlue else Color(0xFFE55A42)
    val balanceAvgCents = summary.dailyAvgIncomeCents - summary.dailyAvgExpenseCents
    val balanceText = when {
        incomeTotalCents == 0L && expenseTotalCents == 0L -> tr("chart.empty_balance")
        periodMode == ChartPeriodMode.ALL -> tr(
            "chart.balance_text_no_avg",
            Money.format(balanceCents, baseCode, hidden = amountsHidden),
        )
        else -> {
            val avgYuan = balanceAvgCents / 100.0
            val balYuan = balanceCents / 100.0
            val key = if (avgYuan < 0.0 || avgYuan >= 260.0) {
                if (balYuan >= 260.0) "chart.balance_text2_avg" else "chart.balance_text3_avg"
            } else {
                "chart.balance_text1_avg"
            }
            tr(
                key,
                Money.format(balanceCents, baseCode, hidden = amountsHidden),
                Money.format(balanceAvgCents, baseCode, hidden = amountsHidden),
            )
        }
    }
    val monthlyTotal = remember(monthlyPoints) { monthlyPoints.sumOf { it.balanceCents } }
    val expenseBarColor = chartLineColor(isExpense = true)
    val incomeBarColor = chartLineColor(isExpense = false)

    Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = tr("chart.balance"),
                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                color = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
            )

            val maxValue = maxOf(incomeTotalCents, expenseTotalCents, abs(balanceCents), 1L)
            val bars = listOf(
                Triple(tr("detail.type.expense"), expenseTotalCents, expenseBarColor),
                Triple(tr("detail.type.income"), incomeTotalCents, incomeBarColor),
                Triple(tr("detail.list.balance_label"), balanceCents, balanceColor),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                bars.forEach { (label, value, color) ->
                    val target = (abs(value).toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)
                    val fraction by animateFloatAsState(targetValue = target, label = "balanceBar")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = label,
                            style = MiuixTheme.textStyles.body2.copy(fontSize = 13.5.sp),
                            color = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.width(40.dp),
                            maxLines = 1,
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                        ) {
                            if (fraction > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(color),
                                )
                            }
                        }
                        Text(
                            text = Money.format(value, baseCode, hidden = amountsHidden),
                            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                            color = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.width(104.dp),
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            ChartDivider()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val first = monthlyPoints.firstOrNull()?.range
                        val last = monthlyPoints.lastOrNull()?.range
                        onDrillMonthly(if (first != null && last != null) PeriodRange(first.startMs, last.endMs) else null)
                    }
                    .padding(bottom = 8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tr("chart.type.balance"),
                        style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    if (periodMode == ChartPeriodMode.YEAR && monthlyTotal != 0L) {
                        Text(
                            text = tr(
                                "chart.avg_month",
                                Money.format(monthlyTotal / 12L, baseCode, hidden = amountsHidden),
                            ),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                VicoMonthlyLineChart(
                    points = monthlyPoints,
                    values = { it.balanceCents },
                    lineColor = balanceBlue,
                    amountsHidden = amountsHidden,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }

            ChartDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clickable(onClick = onDrillAll)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(balanceBlue),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = balanceText,
                    style = MiuixTheme.textStyles.body2.copy(fontSize = 13.sp, lineHeight = 19.sp),
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun VicoMonthlyLineChart(
    points: List<ChartTrendPoint>,
    values: (ChartTrendPoint) -> Long,
    lineColor: Color,
    amountsHidden: Boolean,
    modifier: Modifier = Modifier,
) {
    val axisLabelColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val modelProducer = remember { CartesianChartModelProducer() }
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
    val hasData = remember(chartPoints) { chartPoints.any { values(it) != 0L } }

    LaunchedEffect(chartPoints, hasData) {
        if (hasData && chartPoints.isNotEmpty()) {
            modelProducer.runTransaction {
                lineModel {
                    series(chartPoints.map { values(it) / 100.0 })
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
    val yFormatter = remember(amountsHidden) {
        CartesianValueFormatter { _, value, _ ->
            if (amountsHidden) {
                "***"
            } else {
                when {
                    abs(value) >= 10000.0 -> "%.1fw".format(value / 10000.0)
                    abs(value) >= 1000.0 -> "%.1fk".format(value / 1000.0)
                    else -> "%.0f".format(value)
                }
            }
        }
    }

    if (!hasData) {
        Box(
            modifier = modifier.fillMaxWidth().height(160.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                tr("chart.empty_period"),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        return
    }

    val axisText = rememberTextComponent(style = MiuixTheme.textStyles.footnote1.copy(color = axisLabelColor))
    val gridLine = rememberLineComponent(
        fill = Fill(MiuixTheme.colorScheme.surfaceContainerHighest),
        thickness = 0.5.dp,
    )
    val line = remember(lineColor) {
        LineCartesianLayer.Line(fill = LineCartesianLayer.LineFill.single(Fill(lineColor)))
    }
    val layer = rememberLineCartesianLayer(
        lineProvider = LineCartesianLayer.LineProvider.series(line),
    )
    val chart = rememberCartesianChart(
        layer,
        startAxis = VerticalAxis.rememberStart(
            label = axisText,
            valueFormatter = yFormatter,
            guideline = gridLine,
            line = null,
            tick = null,
        ),
        bottomAxis = HorizontalAxis.rememberBottom(
            label = axisText,
            valueFormatter = xFormatter,
            guideline = null,
            tick = null,
            line = gridLine,
        ),
    )
    CartesianChartHost(
        chart = chart,
        modelProducer = modelProducer,
        scrollState = rememberVicoScrollState(scrollEnabled = false),
        zoomState = rememberVicoZoomState(zoomEnabled = false),
        modifier = modifier.fillMaxWidth().height(160.dp),
    )
}

@Composable
private fun ChartDimensionTabBar(
    tabs: List<String>,
    selectedIndex: Int,
    accentColor: Color,
    onSelect: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { idx, label ->
                val selected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelect(idx) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MiuixTheme.textStyles.body2.copy(
                            fontSize = 13.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (selected) accentColor else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .width(20.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(accentColor),
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(MiuixTheme.colorScheme.surfaceContainerHighest),
        )
    }
}

@Composable
private fun ChartSummaryCard(
    summaryText: String,
    onEdit: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
        if (summaryText.isBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clickable(onClick = onEdit)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = iconNotes,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = tr("chart.summary_add"),
                    style = MiuixTheme.textStyles.body2.copy(fontSize = 14.sp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clickable(onClick = onEdit)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    Modifier
                        .padding(top = 4.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE49110)),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = summaryText,
                    style = MiuixTheme.textStyles.body2.copy(fontSize = 13.sp, lineHeight = 19.sp),
                    color = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
