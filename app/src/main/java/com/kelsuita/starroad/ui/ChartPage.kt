package com.kelsuita.starroad.ui

import android.graphics.Color as AndroidColor
import android.graphics.drawable.GradientDrawable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.mikephil.charting.animation.Easing
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.components.LimitLine
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.ValueFormatter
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.squircle.squircleClip
import androidx.compose.ui.state.ToggleableState
import com.kelsuita.starroad.domain.DetailFilterEngine
import top.yukonga.miuix.kmp.basic.Checkbox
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

private val LocalChartAnimatedKeys = staticCompositionLocalOf<MutableMap<String, Any>> { mutableMapOf() }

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
    val bookIds: Set<Long> = emptySet(),
    val memberId: Long = 0L,
)

@Composable
internal fun rememberChartPalette(isExpense: Boolean): List<Color> {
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
internal fun chartLineColor(isExpense: Boolean, isBalance: Boolean = false): Color {
    val dark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val expenseRed = LocalExpenseRedIncomeGreen.current
    return when {
        isBalance -> if (dark) Color(0xCC9CCAFF) else Color(0xE5237FD9)
        isExpense == expenseRed -> if (dark) Color(0xCCFFB3B1) else Color(0xE5E55A42)
        else -> if (dark) Color(0xCC50DE9E) else Color(0xE50C8F85)
    }
}

@Composable
private fun ChartSectionSpacer() {
    Spacer(Modifier.height(8.dp))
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
    onSaveChartBooks: (String?) -> Unit = {},
    onEditDetail: (Long) -> Unit,
    onDrillDown: (ChartDrillRequest) -> Unit,
    onOpenRank: (
        mode: Int,
        title: String,
        dimensionId: Int,
        range: PeriodRange?,
        periodLabel: String,
        allBooks: Boolean,
        bookIds: Set<Long>,
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val listState = rememberLazyListState()
    val animatedChartKeys = remember { mutableMapOf<String, Any>() }

    var allBooksScope by remember { mutableStateOf(false) }
    val activeBooksForScope = remember(books) { books.filter { it.isDeleted == 0 } }
    val savedCustomBookIds = remember(currentBook?.id, currentBook?.chartBooks, activeBooksForScope) {
        val validIds = activeBooksForScope.map { it.id }.toSet()
        val ids = com.kelsuita.starroad.domain.IdListCodec.parse(currentBook?.chartBooks)
            .filter { it in validIds }
            .toSet()
        when {
            ids.isEmpty() -> emptySet()
            ids == setOf(currentBook?.id) -> emptySet()
            else -> ids
        }
    }
    var customBookIds by remember(currentBook?.id, currentBook?.chartBooks) { mutableStateOf(savedCustomBookIds) }
    fun updateCustomBookIds(next: Set<Long>) {
        customBookIds = next
        onSaveChartBooks(com.kelsuita.starroad.domain.IdListCodec.encode(next))
    }
    var showScopeSheet by remember { mutableStateOf(false) }
    var showPeriodSheet by remember { mutableStateOf(false) }
    var showSummarySheet by remember { mutableStateOf(false) }
    var showDailyRankSheet by remember { mutableStateOf(false) }
    var periodMode by remember { mutableStateOf(ChartPeriodMode.MONTH) }
    var customRange by remember { mutableStateOf<PeriodRange?>(null) }
    var customStartMs by remember { mutableStateOf(System.currentTimeMillis() - 30L * 86_400_000L) }
    var customEndMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var showCustomStartPicker by remember { mutableStateOf(false) }
    var showCustomEndPicker by remember { mutableStateOf(false) }
    var anchorDate by remember { mutableStateOf(today) }
    var expenseDim by remember { mutableStateOf(ChartDimension.SMALL_CATEGORY) }
    var incomeDim by remember { mutableStateOf(ChartDimension.SMALL_CATEGORY) }
    val summaryInputState = rememberTextFieldState()

    val chartConfig = displaySettings.chart
    val features = displaySettings.features
    val activeBooks = remember(books) { books.filter { it.isDeleted == 0 } }
    val baseCurrencyCode = currencies[currentBook?.currencyId ?: 0]?.code ?: "CNY"
    val scopeTitle = when {
        customBookIds.isNotEmpty() -> {
            val names = activeBooks.filter { it.id in customBookIds }.map { it.name }
            if (names.size <= 2) names.joinToString(" + ") else tr("chart.scope_custom_count", names.take(2).joinToString(" + "), names.size)
        }
        allBooksScope -> tr("chart.scope_all_books")
        else -> currentBook?.name ?: tr("chart.title")
    }

    val scopedDetails = remember(allDetails, currentBook?.id, allBooksScope, customBookIds) {
        when {
            customBookIds.isNotEmpty() -> allDetails.filter { it.bookId in customBookIds }
            allBooksScope -> allDetails
            else -> allDetails.filter { it.bookId == (currentBook?.id ?: 1L) }
        }
    }
    val accountNames = remember(accounts) { accounts.associate { it.id to it.name } }
    val memberNames = remember(members) { members.associate { it.id to it.name } }
    val defaultMemberName = remember(members) {
        members.firstOrNull { it.isDefault != 0 }?.name ?: tr("common.default_member")
    }
    val activeRange = remember(periodMode, anchorDate, monthStart, weekStart, customRange) {
        customRange ?: ChartEngine.activeRange(periodMode, anchorDate, monthStart, weekStart, zone)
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
    val monthlyPoints = remember(scopedDetails, periodMode, anchorDate, monthStart) {
        ChartEngine.computeMonthlyTrend(scopedDetails, anchorDate, periodMode, monthStart, zone)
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

    val periodLabel = remember(periodMode, anchorDate, activeRange, customRange) {
        if (customRange != null) {
            val s = Instant.ofEpochMilli(customRange!!.startMs).atZone(zone).toLocalDate()
            val e = Instant.ofEpochMilli(customRange!!.endMs - 1L).atZone(zone).toLocalDate()
            "${s.year}/${s.monthValue}/${s.dayOfMonth} - ${e.monthValue}/${e.dayOfMonth}"
        } else {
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
                memberId = slice.refId,
                allBooks = allBooksScope,
                bookIds = customBookIds,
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

    CompositionLocalProvider(LocalChartAnimatedKeys provides animatedChartKeys) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            ChartTopBar(
                periodLabel = periodLabel,
                arrowsEnabled = customRange == null && periodMode != ChartPeriodMode.ALL,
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
                                        onOpenRank = {
                                            onOpenRank(
                                                ChartRankModes.EXPENSE_BREAKDOWN,
                                                tr("detail.type.expense"),
                                                expenseDim.id,
                                                activeRange,
                                                periodLabel,
                                                allBooksScope,
                                                customBookIds,
                                            )
                                        },
                                        onOpenMonthlyRank = {
                                            onOpenRank(
                                                ChartRankModes.EXPENSE_MONTHLY,
                                                tr("chart.type.speeding_month"),
                                                expenseDim.id,
                                                activeRange,
                                                periodLabel,
                                                allBooksScope,
                                                customBookIds,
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
                                        onOpenRank = {
                                            onOpenRank(
                                                ChartRankModes.INCOME_BREAKDOWN,
                                                tr("detail.type.income"),
                                                incomeDim.id,
                                                activeRange,
                                                periodLabel,
                                                allBooksScope,
                                                customBookIds,
                                            )
                                        },
                                        onOpenMonthlyRank = {
                                            onOpenRank(
                                                ChartRankModes.INCOME_MONTHLY,
                                                tr("chart.type.income_month"),
                                                incomeDim.id,
                                                activeRange,
                                                periodLabel,
                                                allBooksScope,
                                                customBookIds,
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
                                        onOpenDailyRank = {
                                            onOpenRank(
                                                ChartRankModes.DAILY_BALANCE,
                                                tr("chart.daily_rank.title"),
                                                0,
                                                activeRange,
                                                periodLabel,
                                                allBooksScope,
                                                customBookIds,
                                            )
                                        },
                                        onOpenMonthlyRank = {
                                            onOpenRank(
                                                ChartRankModes.BALANCE_MONTHLY,
                                                tr("chart.type.balance"),
                                                0,
                                                activeRange,
                                                periodLabel,
                                                allBooksScope,
                                                customBookIds,
                                            )
                                        },
                                    )
                                }
                                ChartCardIds.SUMMARY -> if (chartConfig.showSummary && !allBooksScope && customBookIds.isEmpty()) {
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
    }

    // Book / all-books / custom multi-book scope chooser
    AppBottomSheet(
        show = showScopeSheet,
        title = tr("chart.scope_title"),
        onDismissRequest = { showScopeSheet = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.68f)
                .verticalScroll(rememberScrollState())
                .padding(
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
        ) {
            BasicComponent(
                title = currentBook?.name ?: tr("common.default_book"),
                endActions = {
                    if (!allBooksScope && customBookIds.isEmpty()) Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary)
                },
                onClick = {
                    allBooksScope = false
                    updateCustomBookIds(emptySet())
                    showScopeSheet = false
                },
            )
            BasicComponent(
                title = tr("chart.scope_all_books"),
                endActions = {
                    if (allBooksScope && customBookIds.isEmpty()) Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary)
                },
                onClick = {
                    allBooksScope = true
                    updateCustomBookIds(emptySet())
                    showScopeSheet = false
                },
            )
            if (activeBooks.size > 1) {
                Text(
                    text = tr("chart.scope_custom_books"),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                activeBooks.forEach { b ->
                    val checked = b.id in customBookIds
                    BasicComponent(
                        title = b.name,
                        endActions = {
                            Checkbox(
                                state = ToggleableState(checked),
                                onClick = {
                                    updateCustomBookIds(if (checked) customBookIds - b.id else customBookIds + b.id)
                                    allBooksScope = false
                                },
                            )
                        },
                        onClick = {
                            updateCustomBookIds(if (checked) customBookIds - b.id else customBookIds + b.id)
                            allBooksScope = false
                        },
                    )
                }
            }
        }
    }

    // Period mode chooser (with custom date range)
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
                        if (customRange == null && periodMode == mode) Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary)
                    },
                    onClick = {
                        customRange = null
                        periodMode = mode
                        showPeriodSheet = false
                    },
                )
            }
            BasicComponent(
                title = tr("chart.period.custom_range"),
                summary = if (customRange != null) periodLabel else tr("chart.period.custom_range_summary"),
                endActions = {
                    if (customRange != null) Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary)
                },
                onClick = {
                    showPeriodSheet = false
                    showCustomStartPicker = true
                },
            )
            if (!isCurrentPeriod || customRange != null) {
                BasicComponent(
                    title = tr("chart.back_today"),
                    onClick = {
                        customRange = null
                        anchorDate = today
                        showPeriodSheet = false
                    },
                )
            }
        }
    }

    DateTimePickerSheet(
        show = showCustomStartPicker,
        initialTimeMs = customStartMs,
        initialTab = 0,
        onConfirm = { picked ->
            customStartMs = picked
            showCustomStartPicker = false
            showCustomEndPicker = true
        },
        onDismiss = { showCustomStartPicker = false },
    )

    DateTimePickerSheet(
        show = showCustomEndPicker,
        initialTimeMs = maxOf(customEndMs, customStartMs),
        initialTab = 0,
        onConfirm = { picked ->
            val endDayEnd = Instant.ofEpochMilli(maxOf(picked, customStartMs))
                .atZone(zone)
                .toLocalDate()
                .plusDays(1)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
            val startDayStart = Instant.ofEpochMilli(customStartMs)
                .atZone(zone)
                .toLocalDate()
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
            customEndMs = picked
            customRange = PeriodRange(startDayStart, endDayEnd)
            showCustomEndPicker = false
        },
        onDismiss = { showCustomEndPicker = false },
    )

    // Daily income/expense/balance breakdown sheet
    AppBottomSheet(
        show = showDailyRankSheet,
        title = tr("chart.daily_detail_title", periodLabel),
        onDismissRequest = { showDailyRankSheet = false },
    ) { sheetPadding ->
        val dayGroups = remember(periodItems) { DetailFilterEngine.groupByDay(periodItems) }
        val maxDayAmt = remember(dayGroups) {
            dayGroups.maxOfOrNull { maxOf(it.expenseCents, it.incomeCents) }?.coerceAtLeast(1L) ?: 1L
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.72f)
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(dayGroups.size, key = { dayGroups[it].date.toString() }) { idx ->
                val g = dayGroups[idx]
                SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = tr("chart.daily_detail_day", g.date.monthValue, g.date.dayOfMonth, g.items.size),
                                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                            )
                            Text(
                                text = tr(
                        "chart.daily_detail_balance",
                        Money.format(g.incomeCents - g.expenseCents, baseCurrencyCode, hidden = amountsHidden),
                    ),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        if (g.expenseCents > 0L) {
                            val ratio = (g.expenseCents.toFloat() / maxDayAmt.toFloat()).coerceIn(0.03f, 1f)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(ratio)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(expenseColor()),
                                    )
                                }
                                Text(
                                    text = "-${Money.format(g.expenseCents, baseCurrencyCode, showSymbol = false, hidden = amountsHidden)}",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = expenseColor(),
                                )
                            }
                        }
                        if (g.incomeCents > 0L) {
                            val ratio = (g.incomeCents.toFloat() / maxDayAmt.toFloat()).coerceIn(0.03f, 1f)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(ratio)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(incomeColor()),
                                    )
                                }
                                Text(
                                    text = "+${Money.format(g.incomeCents, baseCurrencyCode, showSymbol = false, hidden = amountsHidden)}",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = incomeColor(),
                                )
                            }
                        }
                    }
                }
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
                .sheetMaxHeight(0.65f)
                .verticalScroll(rememberScrollState())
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
            .horizontalCutoutPadding()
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
            modifier = Modifier
                .align(Alignment.Center)
                .pointerInput(arrowsEnabled) {
                    if (!arrowsEnabled) return@pointerInput
                    var dragTotal = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dragTotal = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragTotal += dragAmount },
                        onDragEnd = {
                            if (dragTotal > 48f) onPrev()
                            else if (dragTotal < -48f) onNext()
                        },
                    )
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (arrowsEnabled) {
                IconButton(
                    onClick = onPrev,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        iconBack,
                        tr("common.back"),
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                    .clickable(onClick = onPeriodClick)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = periodLabel,
                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
            if (arrowsEnabled) {
                IconButton(
                    onClick = onNext,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        iconChevronForward,
                        null,
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }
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
    onOpenRank: () -> Unit,
    onOpenMonthlyRank: () -> Unit,
) {
    val isExpense = detailType == 0
    val chartPalette = rememberChartPalette(isExpense)
    val lineColor = chartLineColor(isExpense)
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clickable(onClick = onOpenRank),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        tr(if (isExpense) "chart.empty_speeding" else "chart.empty_income"),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            } else {
                // Entire pie + legend block is one clickable target matching Xiaoxing chart_speeding_pie_layout
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenRank)
                        .padding(horizontal = 16.dp)
                        .height(160.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        XiaoxingDonutChart(
                            values = legendSlices.map { it.amountCents.toFloat() },
                            colors = sliceColors,
                            chartKey = if (isExpense) "report_expense" else "report_income",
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

            ChartSectionSpacer()

            // Monthly trend section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenMonthlyRank)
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
                XiaoxingBezierAreaChart(
                    points = monthlyPoints,
                    values = trendValues,
                    lineColor = lineColor,
                    amountsHidden = amountsHidden,
                    averageCents = if (periodMode == ChartPeriodMode.YEAR && trendTotal > 0L) trendTotal / 12L else null,
                    chartKey = if (isExpense) "report_expense" else "report_income",
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }

            ChartSectionSpacer()

            // Summary text row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clickable(onClick = onOpenRank)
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
    onOpenDailyRank: () -> Unit,
    onOpenMonthlyRank: () -> Unit,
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
            // Top balance bar section is clickable as a whole (matches Xiaoxing card_balance -> daily balance rank)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenDailyRank),
            ) {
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
                                    .clip(CircleShape)
                                    .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                            ) {
                                if (fraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction)
                                            .fillMaxHeight()
                                            .clip(CircleShape)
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
            }

            ChartSectionSpacer()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenMonthlyRank)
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
                XiaoxingBezierAreaChart(
                    points = monthlyPoints,
                    values = { it.balanceCents },
                    lineColor = balanceBlue,
                    amountsHidden = amountsHidden,
                    averageCents = if (periodMode == ChartPeriodMode.YEAR && monthlyTotal != 0L) monthlyTotal / 12L else null,
                    allowNegative = true,
                    chartKey = "report_balance",
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }

            ChartSectionSpacer()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clickable(onClick = onOpenDailyRank)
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

/**
 * MPAndroidChart PieChart configured in Xiaoxing's donut ring proportions (78% inner hole),
 * smooth sweep-in animation, and tap-highlight support.
 */
@Composable
internal fun XiaoxingDonutChart(
    values: List<Float>,
    colors: List<Color>,
    chartKey: String,
    modifier: Modifier = Modifier,
) {
    val total = remember(values) { values.sumOf { it.toDouble().coerceAtLeast(0.0) }.toFloat() }
    val trackColorArgb = MiuixTheme.colorScheme.surfaceContainerHigh.toArgb()
    val fallbackColorArgb = MiuixTheme.colorScheme.primary.toArgb()
    val sliceColorsArgb = remember(colors, fallbackColorArgb) {
        colors.map { it.toArgb() }.ifEmpty { listOf(fallbackColorArgb) }
    }
    val animatedKeys = LocalChartAnimatedKeys.current
    val slotKey = remember(chartKey, sliceColorsArgb) { "${chartKey}_donut_${sliceColorsArgb.hashCode()}" }
    val dataKey = remember(values, sliceColorsArgb) { values.hashCode() to sliceColorsArgb.hashCode() }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            PieChart(context).apply {
                description.isEnabled = false
                legend.isEnabled = false
                setDrawEntryLabels(false)
                isDrawHoleEnabled = true
                holeRadius = 78f
                transparentCircleRadius = 80f
                setHoleColor(AndroidColor.TRANSPARENT)
                setTransparentCircleAlpha(0)
                setBackgroundColor(AndroidColor.TRANSPARENT)
                isRotationEnabled = false
                setTouchEnabled(false)
                isHighlightPerTapEnabled = false
                setExtraOffsets(0f, 0f, 0f, 0f)
                minOffset = 0f
                setNoDataText("")
            }
        },
        update = { chart ->
            val renderKey = listOf(values, sliceColorsArgb, trackColorArgb, total)
            if (chart.tag == renderKey) return@AndroidView
            chart.tag = renderKey
            val positiveEntries = mutableListOf<PieEntry>()
            val entryColors = mutableListOf<Int>()
            values.forEachIndexed { idx, raw ->
                if (raw > 0f) {
                    positiveEntries += PieEntry(raw)
                    entryColors += sliceColorsArgb[idx % sliceColorsArgb.size]
                }
            }
            val dataSet = if (total <= 0f || positiveEntries.isEmpty()) {
                chart.isHighlightPerTapEnabled = false
                PieDataSet(listOf(PieEntry(1f)), "").apply {
                    setDrawValues(false)
                    setColors(listOf(trackColorArgb))
                    sliceSpace = 0f
                    selectionShift = 0f
                }
            } else {
                chart.isHighlightPerTapEnabled = false
                PieDataSet(positiveEntries, "").apply {
                    setDrawValues(false)
                    setColors(entryColors)
                    sliceSpace = if (positiveEntries.size > 1) 1.5f else 0f
                    selectionShift = 3f
                }
            }
            chart.data = PieData(dataSet)
            if (animatedKeys[slotKey] != dataKey) {
                animatedKeys[slotKey] = dataKey
                chart.animateY(600, Easing.EaseInOutQuad)
            } else {
                chart.invalidate()
            }
        },
    )
}

/**
 * MPAndroidChart LineChart configured in Xiaoxing's horizontal-bezier area style:
 * - Clean X-axis labels at bottom, no cluttered Y-axis ticks.
 * - `LineDataSet.Mode.HORIZONTAL_BEZIER` curve with vertical gradient area fill.
 * - Hollow circular point markers and compact value labels above non-zero points.
 * - Optional dashed average/zero reference LimitLine and smooth Y-axis rise-in animation.
 */
@Composable
internal fun XiaoxingBezierAreaChart(
    points: List<ChartTrendPoint>,
    values: (ChartTrendPoint) -> Long,
    lineColor: Color,
    amountsHidden: Boolean,
    averageCents: Long? = null,
    allowNegative: Boolean = false,
    chartKey: String,
    modifier: Modifier = Modifier,
) {
    val rawValues = remember(points, values) { points.map { values(it) } }
    val hasData = remember(rawValues) { rawValues.any { it != 0L } }

    if (!hasData || points.isEmpty()) {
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

    val labels = remember(points) { points.map { it.label } }
    val xLabelColorArgb = MiuixTheme.colorScheme.onSurfaceVariantSummary.toArgb()
    val valueLabelColorArgb = MiuixTheme.colorScheme.onSurface.toArgb()
    val refLineColorArgb = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.28f).toArgb()
    val dotFillColorArgb = MiuixTheme.colorScheme.surfaceContainer.toArgb()
    val lineColorArgb = lineColor.toArgb()
    val fillTopArgb = lineColor.copy(alpha = 0.26f).toArgb()
    val fillBottomArgb = lineColor.copy(alpha = 0.0f).toArgb()
    val avgLineArgb = lineColor.copy(alpha = 0.48f).toArgb()
    val highlightArgb = lineColor.copy(alpha = 0.45f).toArgb()
    val animatedKeys = LocalChartAnimatedKeys.current
    val slotKey = remember(chartKey, lineColorArgb, allowNegative) { "${chartKey}_line_${lineColorArgb}_$allowNegative" }
    val dataKey = remember(rawValues, labels, lineColorArgb) {
        listOf(rawValues.hashCode(), labels.hashCode(), lineColorArgb)
    }

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(176.dp),
        factory = { context ->
            LineChart(context).apply {
                description.isEnabled = false
                legend.isEnabled = false
                setBackgroundColor(AndroidColor.TRANSPARENT)
                setDrawGridBackground(false)
                setScaleEnabled(false)
                isDragEnabled = false
                setPinchZoom(false)
                isDoubleTapToZoomEnabled = false
                setTouchEnabled(false)
                isHighlightPerTapEnabled = false
                setNoDataText("")
                extraTopOffset = 14f
                extraBottomOffset = 6f
                extraLeftOffset = 10f
                extraRightOffset = 10f
                axisRight.isEnabled = false
                xAxis.apply {
                    position = XAxis.XAxisPosition.BOTTOM
                    setDrawGridLines(false)
                    setDrawAxisLine(true)
                    axisLineWidth = 0.8f
                    textSize = 11f
                    granularity = 1f
                    isGranularityEnabled = true
                    setAvoidFirstLastClipping(true)
                }
                axisLeft.apply {
                    isEnabled = true
                    setDrawLabels(false)
                    setDrawAxisLine(false)
                    setDrawGridLines(false)
                }
            }
        },
        update = { chart ->
            val entries = rawValues.mapIndexed { idx, cents ->
                Entry(idx.toFloat(), (cents / 100.0).toFloat())
            }
            val minYuan = if (allowNegative) minOf(0f, entries.minOfOrNull { it.y } ?: 0f) else 0f
            val maxYuan = maxOf(0f, entries.maxOfOrNull { it.y } ?: 0f)
            val span = (maxYuan - minYuan).coerceAtLeast(1f)

            chart.xAxis.apply {
                textColor = xLabelColorArgb
                axisLineColor = refLineColorArgb
                valueFormatter = IndexAxisValueFormatter(labels)
                setLabelCount(minOf(labels.size, 6), false)
            }

            chart.axisLeft.apply {
                removeAllLimitLines()
                axisMinimum = if (allowNegative && minYuan < 0f) minYuan - span * 0.14f else 0f
                axisMaximum = maxYuan + span * 0.22f
                if (allowNegative && minYuan < 0f) {
                    addLimitLine(
                        LimitLine(0f).apply {
                            lineWidth = 0.8f
                            this.lineColor = refLineColorArgb
                            enableDashedLine(8f, 6f, 0f)
                        },
                    )
                }
                if (averageCents != null && averageCents != 0L) {
                    addLimitLine(
                        LimitLine((averageCents / 100.0).toFloat()).apply {
                            lineWidth = 1f
                            this.lineColor = avgLineArgb
                            enableDashedLine(10f, 8f, 0f)
                        },
                    )
                }
            }

            val dense = entries.size > 7
            val dataSet = LineDataSet(entries, "").apply {
                mode = LineDataSet.Mode.HORIZONTAL_BEZIER
                cubicIntensity = 0.2f
                color = lineColorArgb
                lineWidth = 2.2f
                setDrawCircles(true)
                circleRadius = 3.6f
                circleHoleRadius = 2.0f
                setCircleColor(lineColorArgb)
                circleHoleColor = dotFillColorArgb
                setDrawFilled(true)
                fillDrawable = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(fillTopArgb, fillBottomArgb),
                )
                setDrawValues(!amountsHidden)
                valueTextColor = valueLabelColorArgb
                valueTextSize = 10f
                valueFormatter = object : ValueFormatter() {
                    override fun getPointLabel(entry: Entry?): String {
                        if (entry == null || entry.y == 0f) return ""
                        val idx = entry.x.toInt()
                        if (dense && idx % 2 != 0 && idx != entries.lastIndex) return ""
                        return formatCompactChartAmount((entry.y * 100.0).toLong())
                    }
                }
                highLightColor = highlightArgb
                highlightLineWidth = 1f
                enableDashedHighlightLine(8f, 6f, 0f)
                setDrawHorizontalHighlightIndicator(false)
            }

            chart.data = LineData(dataSet)
            if (animatedKeys[slotKey] != dataKey) {
                animatedKeys[slotKey] = dataKey
                chart.animateY(520, Easing.EaseInOutCubic)
            } else {
                chart.invalidate()
            }
        },
    )
}

private fun formatCompactChartAmount(cents: Long): String {
    val yuan = cents / 100.0
    val absYuan = abs(yuan)
    val sign = if (yuan < 0.0) "-" else ""
    return when {
        absYuan >= 10000.0 -> String.format(java.util.Locale.US, "%s%.1fw", sign, absYuan / 10000.0)
        absYuan >= 1000.0 -> String.format(java.util.Locale.US, "%s%.1fk", sign, absYuan / 1000.0)
        absYuan == absYuan.toLong().toDouble() -> "$sign${absYuan.toLong()}"
        else -> String.format(java.util.Locale.US, "%s%.1f", sign, absYuan)
    }
}

@Composable
internal fun ChartDimensionTabBar(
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
                                .clip(CircleShape)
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
                        .background(SettingsAccents.Orange),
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
