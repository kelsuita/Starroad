package com.kelsuita.starroad.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.DisplaySettings
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.ChartDimension
import com.kelsuita.starroad.domain.ChartEngine
import com.kelsuita.starroad.domain.ChartPeriodMode
import com.kelsuita.starroad.domain.ChartSlice
import com.kelsuita.starroad.domain.DatePeriods
import com.kelsuita.starroad.domain.DetailFilterEngine
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.PeriodRange
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

internal object ChartRankModes {
    const val EXPENSE_BREAKDOWN = 0
    const val INCOME_BREAKDOWN = 1
    const val EXPENSE_MONTHLY = 2
    const val INCOME_MONTHLY = 3
    const val BALANCE_MONTHLY = 4
    const val DAILY_BALANCE = 5
}

@Composable
internal fun ChartRankPage(
    mode: Int,
    title: String,
    initialDimensionId: Int,
    startMs: Long?,
    endMs: Long?,
    periodLabel: String,
    allBooks: Boolean,
    bookIds: Set<Long>,
    currentBook: BookEntity?,
    allDetails: List<DetailEntity>,
    accounts: List<AccountEntity>,
    members: List<MemberEntity>,
    currencies: Map<Int, CurrencyEntity>,
    monthStart: Int,
    displaySettings: DisplaySettings,
    amountsHidden: Boolean,
    onBack: () -> Unit,
    onDrillDown: (ChartDrillRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    val zone = remember { ZoneId.systemDefault() }
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()
    val animatedChartKeys = remember { mutableMapOf<String, Any>() }

    val baseCode = currencies[currentBook?.currencyId ?: 0]?.code ?: "CNY"
    val features = displaySettings.features
    val chartConfig = displaySettings.chart
    val activeRange = remember(startMs, endMs) {
        if (startMs != null && endMs != null) PeriodRange(startMs, endMs) else null
    }
    val scopedDetails = remember(allDetails, currentBook?.id, allBooks, bookIds) {
        when {
            bookIds.isNotEmpty() -> allDetails.filter { it.bookId in bookIds }
            allBooks -> allDetails
            else -> allDetails.filter { it.bookId == (currentBook?.id ?: 1L) }
        }
    }
    val accountNames = rememberAccountNames(accounts)
    val memberNames = remember(members) { members.associate { it.id to it.name } }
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

    var dimension by remember(initialDimensionId) {
        mutableStateOf(
            ChartDimension.entries.firstOrNull { it.id == initialDimensionId }
                ?.takeIf { it in availableDims }
                ?: ChartDimension.SMALL_CATEGORY,
        )
    }
    LaunchedEffect(availableDims) {
        if (dimension !in availableDims) dimension = availableDims.firstOrNull() ?: ChartDimension.SMALL_CATEGORY
    }
    var pieMaxCount by remember { mutableIntStateOf(5) }
    var showSettingSheet by remember { mutableStateOf(false) }

    val isBreakdown = mode == ChartRankModes.EXPENSE_BREAKDOWN || mode == ChartRankModes.INCOME_BREAKDOWN
    val isExpense = mode == ChartRankModes.EXPENSE_BREAKDOWN || mode == ChartRankModes.EXPENSE_MONTHLY
    val isBalance = mode == ChartRankModes.BALANCE_MONTHLY || mode == ChartRankModes.DAILY_BALANCE
    val accentColor = chartLineColor(isExpense = isExpense, isBalance = isBalance)
    val palette = rememberChartPalette(isExpense = isExpense)

    val noTagLabel = tr("chart.bucket.no_tag")
    val noShopLabel = tr("chart.bucket.no_shop")
    val defaultMemberFallback = tr("chart.bucket.default_member")
    val defaultMemberLabel = remember(members, defaultMemberFallback) {
        members.firstOrNull { it.isDefault != 0 }?.name ?: defaultMemberFallback
    }
    val otherLabel = tr("chart.bucket.other")

    val breakdown = remember(
        scopedDetails, mode, dimension, activeRange, accountNames, memberNames,
        chartConfig.showTagNone, chartConfig.showShopNone,
    ) {
        if (!isBreakdown) {
            null
        } else {
            ChartEngine.computeBreakdown(
                details = scopedDetails,
                detailType = if (mode == ChartRankModes.EXPENSE_BREAKDOWN) 0 else 1,
                dimension = dimension,
                range = activeRange,
                accountNames = accountNames,
                memberNames = memberNames,
                defaultMemberName = defaultMemberLabel,
                noTagLabel = noTagLabel,
                noShopLabel = noShopLabel,
                unknownLabel = otherLabel,
                showTagNone = chartConfig.showTagNone,
                showShopNone = chartConfig.showShopNone,
            )
        }
    }

    val anchorDate = remember(startMs, endMs, zone) {
        val anchorInstantMs = when {
            endMs != null -> (endMs - 1L).coerceAtLeast(startMs ?: 0L)
            startMs != null -> startMs
            else -> null
        }
        if (anchorInstantMs != null) Instant.ofEpochMilli(anchorInstantMs).atZone(zone).toLocalDate()
        else LocalDate.now(zone)
    }
    val monthlyPoints = remember(scopedDetails, anchorDate, monthStart, mode) {
        if (mode in ChartRankModes.EXPENSE_MONTHLY..ChartRankModes.BALANCE_MONTHLY) {
            ChartEngine.computeMonthlyTrend(
                details = scopedDetails,
                anchorDate = anchorDate,
                monthStart = monthStart,
                mode = ChartPeriodMode.YEAR,
                zoneId = zone,
            )
        } else {
            emptyList()
        }
    }

    val dayGroups = remember(scopedDetails, activeRange, mode) {
        if (mode == ChartRankModes.DAILY_BALANCE) {
            val eligible = scopedDetails.filter { d ->
                ChartEngine.isEligible(d) && (activeRange == null || activeRange.contains(d.timeMs))
            }
            DetailFilterEngine.groupByDay(eligible, zone)
        } else {
            emptyList()
        }
    }
    val dayFmt = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd EEEE", Locale.getDefault()) }

    fun drillSlice(slice: ChartSlice) {
        val dt = if (mode == ChartRankModes.EXPENSE_BREAKDOWN) 0 else 1
        onDrillDown(
            ChartDrillRequest(
                title = slice.label,
                range = activeRange,
                detailType = dt,
                smallTypeId = if (dimension == ChartDimension.SMALL_CATEGORY) slice.refId else 0L,
                bigTypeId = if (dimension == ChartDimension.BIG_CATEGORY) slice.refId else 0L,
                tagId = if (dimension == ChartDimension.TAG && !slice.isNoneBucket) slice.refId else 0L,
                shopId = if (dimension == ChartDimension.SHOP && !slice.isNoneBucket) slice.refId else 0L,
                accountId = if (dimension == ChartDimension.ACCOUNT) slice.refId else 0L,
                memberId = if (dimension == ChartDimension.MEMBER) slice.refId else 0L,
                onlyNoTag = dimension == ChartDimension.TAG && slice.isNoneBucket,
                onlyNoShop = dimension == ChartDimension.SHOP && slice.isNoneBucket,
                allBooks = allBooks,
                bookIds = bookIds,
            ),
        )
    }

    CompositionLocalProvider(
        LocalChartAnimatedKeys provides animatedChartKeys,
        LocalChartCompactAmounts provides chartConfig.compactLargeAmounts,
    ) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = title,
                subtitle = periodLabel,
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = scrollController.isScrolled,
                scrollBehavior = scrollController.scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                },
                actions = {
                    if (isBreakdown) {
                        TopBarIconButton(
                            onClick = { showSettingSheet = true },
                            icon = iconSettings,
                            contentDescription = tr("chart.rank.settings"),
                        )
                    }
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
                    state = scrollController.listState,
                    overscrollEffect = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp + navBarBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (isBreakdown && breakdown != null) {
                        val pieSlices = if (breakdown.slices.size <= pieMaxCount) {
                            breakdown.slices
                        } else {
                            val head = breakdown.slices.take(pieMaxCount - 1)
                            val rest = breakdown.slices.drop(pieMaxCount - 1)
                            head + ChartSlice(
                                key = "other",
                                label = otherLabel,
                                refId = 0L,
                                isNoneBucket = false,
                                amountCents = rest.sumOf { it.amountCents },
                                count = rest.sumOf { it.count },
                                fraction = rest.fold(0f) { acc, s -> acc + s.fraction },
                                colorIndex = pieMaxCount - 1,
                            )
                        }
                        val pieColors = if (pieSlices.isEmpty()) listOf(palette.first())
                        else pieSlices.map { palette[it.colorIndex % palette.size] }

                        item(key = "rank_donut_card") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    ScrollableDimensionTabRow(
                                        tabs = availableDims.map { tr(it.labelKey) },
                                        selectedIndex = availableDims.indexOf(dimension).coerceAtLeast(0),
                                        onSelect = { idx -> availableDims.getOrNull(idx)?.let { dimension = it } },
                                        insideCard = true,
                                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                                    )
                                    if (pieSlices.isEmpty()) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().height(160.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = tr(if (isExpense) "chart.empty_speeding" else "chart.empty_income"),
                                                style = MiuixTheme.textStyles.body2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 18.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Box(
                                                modifier = Modifier.size(152.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                XiaoxingDonutChart(
                                                    values = pieSlices.map { it.amountCents.toFloat() },
                                                    colors = pieColors,
                                                    chartKey = "rank_donut_${mode}_${dimension.id}_$pieMaxCount",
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
                                                        style = MiuixTheme.textStyles.body1.copy(
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontFeatureSettings = "tnum",
                                                        ),
                                                        color = MiuixTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (breakdown.slices.isNotEmpty()) {
                            val maxSliceCents = breakdown.slices.maxOf { it.amountCents }.coerceAtLeast(1L)
                            item(key = "rank_full_list") {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = AppCardRadius,
                                    insideMargin = PaddingValues(0.dp),
                                    showDividers = LocalDividerConfig.current.showReport,
                                ) {
                                    breakdown.slices.forEachIndexed { idx, slice ->
                                        val barColor = palette[idx % palette.size]
                                        val pct = (slice.fraction * 100f).coerceIn(0f, 100f)
                                        val ratio = (slice.amountCents.toFloat() / maxSliceCents.toFloat()).coerceIn(0.02f, 1f)
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { drillSlice(slice) }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(barColor),
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = slice.label,
                                                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                                    color = MiuixTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = String.format(java.util.Locale.US, "%.2f%%", pct),
                                                    style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                )
                                                Spacer(Modifier.width(10.dp))
                                                Text(
                                                    text = Money.format(slice.amountCents, baseCode, hidden = amountsHidden),
                                                    style = MiuixTheme.textStyles.body1.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontFeatureSettings = "tnum",
                                                    ),
                                                    color = MiuixTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(6.dp)
                                                        .clip(CircleShape)
                                                        .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth(ratio)
                                                            .fillMaxHeight()
                                                            .clip(CircleShape)
                                                            .background(barColor),
                                                    )
                                                }
                                                Text(
                                                    text = tr("chart.rank.count", slice.count),
                                                    style = MiuixTheme.textStyles.footnote2.copy(fontFeatureSettings = "tnum"),
                                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else if (mode in ChartRankModes.EXPENSE_MONTHLY..ChartRankModes.BALANCE_MONTHLY) {
                        val valFn: (com.kelsuita.starroad.domain.ChartTrendPoint) -> Long = { pt ->
                            when (mode) {
                                ChartRankModes.EXPENSE_MONTHLY -> pt.expenseCents
                                ChartRankModes.INCOME_MONTHLY -> pt.incomeCents
                                else -> pt.balanceCents
                            }
                        }
                        val totalTrend = monthlyPoints.sumOf { valFn(it) }
                        item(key = "rank_monthly_line") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(vertical = 12.dp, horizontal = 8.dp),
                            ) {
                                XiaoxingBezierAreaChart(
                                    points = monthlyPoints,
                                    values = valFn,
                                    lineColor = accentColor,
                                    amountsHidden = amountsHidden,
                                    averageCents = if (totalTrend != 0L && monthlyPoints.isNotEmpty()) {
                                        totalTrend / monthlyPoints.size.toLong()
                                    } else {
                                        null
                                    },
                                    allowNegative = mode == ChartRankModes.BALANCE_MONTHLY,
                                    chartKey = "rank_monthly_$mode",
                                )
                            }
                        }
                        val nonZeroMonths = monthlyPoints.reversed()
                        val maxMonthAbs = nonZeroMonths.maxOfOrNull { abs(valFn(it)) }?.coerceAtLeast(1L) ?: 1L
                        item(key = "rank_monthly_list") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                                showDividers = LocalDividerConfig.current.showReport,
                            ) {
                                nonZeroMonths.forEach { pt ->
                                    val v = valFn(pt)
                                    val ratio = (abs(v).toFloat() / maxMonthAbs.toFloat()).coerceIn(0f, 1f)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onDrillDown(
                                                    ChartDrillRequest(
                                                        title = "${pt.label} · $title",
                                                        range = pt.range,
                                                        detailType = when (mode) {
                                                            ChartRankModes.EXPENSE_MONTHLY -> 0
                                                            ChartRankModes.INCOME_MONTHLY -> 1
                                                            else -> null
                                                        },
                                                        allBooks = allBooks,
                                                        bookIds = bookIds,
                                                    ),
                                                )
                                            }
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = pt.label,
                                                style = MiuixTheme.textStyles.body1.copy(
                                                    fontWeight = FontWeight.Medium,
                                                    fontFeatureSettings = "tnum",
                                                ),
                                                color = MiuixTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = Money.format(v, baseCode, hidden = amountsHidden),
                                                style = MiuixTheme.textStyles.body1.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFeatureSettings = "tnum",
                                                ),
                                                color = when {
                                                    mode == ChartRankModes.EXPENSE_MONTHLY -> expenseColor()
                                                    mode == ChartRankModes.INCOME_MONTHLY -> incomeColor()
                                                    v < 0L -> expenseColor()
                                                    else -> accentColor
                                                },
                                            )
                                        }
                                        if (mode == ChartRankModes.BALANCE_MONTHLY) {
                                            Text(
                                                text = tr(
                                                    "detail.list.day_summary",
                                                    Money.format(pt.incomeCents, baseCode, showSymbol = false, hidden = amountsHidden),
                                                    Money.format(pt.expenseCents, baseCode, showSymbol = false, hidden = amountsHidden),
                                                ),
                                                style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        }
                                        if (ratio > 0f) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(5.dp)
                                                    .clip(CircleShape)
                                                    .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(ratio.coerceAtLeast(0.02f))
                                                        .fillMaxHeight()
                                                        .clip(CircleShape)
                                                        .background(accentColor),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // MODE_DAILY_BALANCE
                        val totalInc = dayGroups.sumOf { it.incomeCents }
                        val totalExp = dayGroups.sumOf { it.expenseCents }
                        val totalBal = totalInc - totalExp
                        item(key = "daily_bal_summary") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    DailyMetricCell(tr("detail.type.expense"), Money.format(totalExp, baseCode, hidden = amountsHidden), expenseColor(), Modifier.weight(1f))
                                    DailyMetricCell(tr("detail.type.income"), Money.format(totalInc, baseCode, hidden = amountsHidden), incomeColor(), Modifier.weight(1f))
                                    DailyMetricCell(tr("detail.list.balance"), Money.format(totalBal, baseCode, hidden = amountsHidden), MiuixTheme.colorScheme.onSurface, Modifier.weight(1f))
                                }
                            }
                        }
                        if (dayGroups.isEmpty()) {
                            item(key = "daily_bal_empty") {
                                Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = tr("chart.empty_balance"),
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }
                        } else {
                            item(key = "daily_bal_list") {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = AppCardRadius,
                                    insideMargin = PaddingValues(0.dp),
                                    showDividers = LocalDividerConfig.current.showReport,
                                ) {
                                    dayGroups.forEach { g ->
                                        val bal = g.incomeCents - g.expenseCents
                                        val dayStart = DatePeriods.startOfDayMs(g.date, zone)
                                        val dayEnd = DatePeriods.startOfDayMs(g.date.plusDays(1), zone)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    onDrillDown(
                                                        ChartDrillRequest(
                                                            title = g.date.format(dayFmt),
                                                            range = PeriodRange(dayStart, dayEnd),
                                                            allBooks = allBooks,
                                                            bookIds = bookIds,
                                                        ),
                                                    )
                                                }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = g.date.format(dayFmt),
                                                    style = MiuixTheme.textStyles.body1.copy(
                                                        fontWeight = FontWeight.Medium,
                                                        fontFeatureSettings = "tnum",
                                                    ),
                                                    color = MiuixTheme.colorScheme.onSurface,
                                                )
                                                Text(
                                                    text = tr(
                                                        "detail.list.day_summary",
                                                        Money.format(g.incomeCents, baseCode, showSymbol = false, hidden = amountsHidden),
                                                        Money.format(g.expenseCents, baseCode, showSymbol = false, hidden = amountsHidden),
                                                    ),
                                                    style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                )
                                            }
                                            Text(
                                                text = Money.format(bal, baseCode, hidden = amountsHidden),
                                                style = MiuixTheme.textStyles.body1.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFeatureSettings = "tnum",
                                                ),
                                                color = if (bal < 0L) expenseColor() else accentColor,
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
    }

    val pieCountOptions = remember { (5..10).toList() }
    AppBottomSheet(
        show = showSettingSheet,
        title = tr("chart.rank.settings"),
        onDismissRequest = { showSettingSheet = false },
    ) { p ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = p.calculateTopPadding() + 8.dp,
                    bottom = p.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetCard(insideMargin = PaddingValues(0.dp)) {
                AppDropdownPreference(
                    title = tr("chart.rank.pie_count"),
                    items = pieCountOptions.map { tr("chart.rank.pie_count_item", it) },
                    selectedIndex = (pieMaxCount - 5).coerceIn(0, pieCountOptions.lastIndex),
                    onSelectedIndexChange = { idx ->
                        pieMaxCount = pieCountOptions[idx]
                    },
                )
            }
        }
    }
}

@Composable
private fun DailyMetricCell(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Text(
            text = value,
            style = MiuixTheme.textStyles.body1.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
