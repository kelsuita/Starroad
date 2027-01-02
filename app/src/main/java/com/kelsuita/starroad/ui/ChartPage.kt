package com.kelsuita.starroad.ui

import android.graphics.Color as AndroidColor
import android.graphics.drawable.GradientDrawable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.kelsuita.starroad.data.Languages
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.ChartBreakdown
import com.kelsuita.starroad.domain.ChartDimension
import com.kelsuita.starroad.domain.ChartEngine
import com.kelsuita.starroad.domain.ChartPeriodMode
import com.kelsuita.starroad.domain.ChartSlice
import com.kelsuita.starroad.domain.ChartSummary
import com.kelsuita.starroad.domain.ChartTrendPoint
import com.kelsuita.starroad.domain.DatePeriods
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.PeriodRange
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.glassPress
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.material.GlassCapsule
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

internal val LocalChartAnimatedKeys = staticCompositionLocalOf<MutableMap<String, Any>> { mutableMapOf() }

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
    if (LocalDividerConfig.current.showReport) {
        Spacer(Modifier.height(4.dp))
        ItemDivider()
        Spacer(Modifier.height(4.dp))
    } else {
        Spacer(Modifier.height(8.dp))
    }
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
    val contentBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val isScrolled by remember(listState, scrollBehavior) {
        derivedStateOf { listState.canScrollBackward || scrollBehavior.state.overscrollOffset < -1f }
    }
    val animatedChartKeys = remember { mutableMapOf<String, Any>() }

    var allBooksScope by remember { mutableStateOf(false) }
    val activeBooks = remember(books) { books.filter { it.isDeleted == 0 } }
    val hasMultiBooks = activeBooks.size > 1
    val savedCustomBookIds = remember(currentBook?.id, currentBook?.chartBooks, activeBooks) {
        val validIds = activeBooks.map { it.id }.toSet()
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
    val scopePopupAnchor = rememberGlassPopupAnchor()
    val scopePillShape = GlassCapsule
    val scopePillInteraction = remember { MutableInteractionSource() }
    var showScopePopup by remember(blurActive) { mutableStateOf(false) }
    var showScopeSheet by remember { mutableStateOf(false) }
    var showPeriodSheet by remember { mutableStateOf(false) }
    var showSummarySheet by remember { mutableStateOf(false) }
    var periodMode by remember { mutableStateOf(ChartPeriodMode.MONTH) }
    var customRange by remember { mutableStateOf<PeriodRange?>(null) }
    var anchorDate by remember { mutableStateOf(today) }
    var expenseDim by remember { mutableStateOf(ChartDimension.SMALL_CATEGORY) }
    var incomeDim by remember { mutableStateOf(ChartDimension.SMALL_CATEGORY) }
    val summaryInputState = rememberTextFieldState()

    val chartConfig = displaySettings.chart
    val features = displaySettings.features
    val singleSelectedBook = remember(customBookIds, activeBooks, currentBook, allBooksScope) {
        when {
            customBookIds.size == 1 -> activeBooks.firstOrNull { it.id == customBookIds.first() }
            !allBooksScope && customBookIds.isEmpty() -> currentBook
            else -> currentBook
        }
    }
    val baseCurrencyCode = currencies[singleSelectedBook?.currencyId ?: 0]?.code ?: "CNY"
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
    val accountNames = rememberAccountNames(accounts)
    val memberNames = remember(members) { members.associate { it.id to it.name } }
    val defaultMemberName = remember(members, com.kelsuita.starroad.data.Languages.current) {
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
    val monthlyPoints = remember(scopedDetails, periodMode, anchorDate, monthStart, customRange) {
        val range = customRange
        if (range != null) {
            val endDate = Instant.ofEpochMilli((range.endMs - 1L).coerceAtLeast(range.startMs)).atZone(zone).toLocalDate()
            val startDate = Instant.ofEpochMilli(range.startMs).atZone(zone).toLocalDate()
            val trendMode = if (ChronoUnit.DAYS.between(startDate, endDate) > 180L) ChartPeriodMode.YEAR else ChartPeriodMode.MONTH
            ChartEngine.computeMonthlyTrend(scopedDetails, endDate, trendMode, monthStart, zone)
        } else {
            ChartEngine.computeMonthlyTrend(scopedDetails, anchorDate, periodMode, monthStart, zone)
        }
    }
    val periodItems = remember(scopedDetails, activeRange) {
        scopedDetails.filter { d ->
            ChartEngine.isEligible(d) && (activeRange == null || activeRange.contains(d.timeMs))
        }
    }
    val summary = remember(scopedDetails, periodMode, anchorDate, monthStart, weekStart, customRange, periodItems) {
        val range = customRange
        if (range != null) {
            val days = DatePeriods.elapsedDaysInPeriod(range, System.currentTimeMillis(), zone).coerceAtLeast(1)
            var exp = 0L
            var inc = 0L
            var topExp: DetailEntity? = null
            var topExpNet = 0L
            var topInc: DetailEntity? = null
            var topIncNet = 0L
            for (d in periodItems) {
                val net = ChartEngine.netAmountCents(d)
                if (d.detailType == 0) {
                    exp += net
                    if (net > topExpNet) {
                        topExpNet = net
                        topExp = d
                    }
                } else {
                    inc += net
                    if (net > topIncNet) {
                        topIncNet = net
                        topInc = d
                    }
                }
            }
            ChartSummary(
                expenseCents = exp,
                incomeCents = inc,
                balanceCents = inc - exp,
                dailyAvgExpenseCents = exp / days,
                dailyAvgIncomeCents = inc / days,
                recordCount = periodItems.size,
                prevExpenseCents = 0L,
                prevIncomeCents = 0L,
                topExpense = topExp,
                topIncome = topInc,
            )
        } else {
            ChartEngine.computeSummary(scopedDetails, periodMode, anchorDate, monthStart, weekStart, zoneId = zone)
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
    LaunchedEffect(availableDims) {
        if (expenseDim !in availableDims) expenseDim = ChartDimension.SMALL_CATEGORY
        if (incomeDim !in availableDims) incomeDim = ChartDimension.SMALL_CATEGORY
    }
    val orderedCards = remember(chartConfig.cardOrder) {
        (chartConfig.cardOrder.filter { it in ChartCardIds.defaultOrder } + ChartCardIds.defaultOrder).distinct()
    }

    val periodLabel = remember(periodMode, anchorDate, activeRange, customRange, Languages.current) {
        val range = customRange
        if (range != null) {
            val s = Instant.ofEpochMilli(range.startMs).atZone(zone).toLocalDate()
            val e = Instant.ofEpochMilli((range.endMs - 1L).coerceAtLeast(range.startMs)).atZone(zone).toLocalDate()
            when {
                s == e -> "${s.year}/${s.monthValue}/${s.dayOfMonth}"
                s.year == e.year -> "${s.year}/${s.monthValue}/${s.dayOfMonth} - ${e.monthValue}/${e.dayOfMonth}"
                else -> "${s.year}/${s.monthValue}/${s.dayOfMonth} - ${e.year}/${e.monthValue}/${e.dayOfMonth}"
            }
        } else {
            when (periodMode) {
                ChartPeriodMode.WEEK -> {
                    if (activeRange != null) {
                        val s = Instant.ofEpochMilli(activeRange.startMs).atZone(zone).toLocalDate()
                        val e = Instant.ofEpochMilli((activeRange.endMs - 1L).coerceAtLeast(activeRange.startMs)).atZone(zone).toLocalDate()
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

    val canonicalPeriodKey = remember(periodMode, anchorDate, activeRange, customRange) {
        val range = customRange
        if (range != null) {
            "custom:${range.startMs}:${range.endMs}"
        } else {
            when (periodMode) {
                ChartPeriodMode.WEEK -> "week:${activeRange?.startMs ?: anchorDate}"
                ChartPeriodMode.MONTH -> "month:${anchorDate.year}-${anchorDate.monthValue}"
                ChartPeriodMode.YEAR -> "year:${anchorDate.year}"
                ChartPeriodMode.ALL -> "all"
            }
        }
    }
    val scopeBookIdKey = if (allBooksScope) 0L else (singleSelectedBook?.id ?: currentBook?.id ?: 0L)
    val summaryKey = "chart_summary:$scopeBookIdKey:$canonicalPeriodKey"
    val legacySummaryKey = "chart_summary:${if (allBooksScope) 0L else (currentBook?.id ?: 0L)}:$periodLabel"
    val currentSummaryText = if (summaryKey in configMap) {
        configMap[summaryKey].orEmpty()
    } else {
        configMap[legacySummaryKey].orEmpty()
    }

    val selectAllBooksScope = {
        allBooksScope = true
        updateCustomBookIds(emptySet())
    }
    val selectSingleBookScope: (BookEntity) -> Unit = { book ->
        allBooksScope = false
        if (book.id == currentBook?.id) {
            updateCustomBookIds(emptySet())
        } else {
            updateCustomBookIds(setOf(book.id))
        }
    }

    CompositionLocalProvider(
        LocalChartAnimatedKeys provides animatedChartKeys,
        LocalChartCompactAmounts provides chartConfig.compactLargeAmounts,
    ) {
    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurActive && hasMultiBooks) Modifier.layerBackdrop(pageBackdrop) else Modifier),
            containerColor = pageBackground,
            topBar = {
                StarroadTopAppBar(
                    title = tr("chart.title"),
                    expandable = true,
                    glass = blurActive,
                    pageBackground = pageBackground,
                    backdrop = if (blurActive) contentBackdrop else null,
                    isContentScrolled = isScrolled,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        if (hasMultiBooks) {
                            if (blurActive) {
                                val pillWidth = rememberHomeBookPillWidth(scopeTitle, maxTextWidth = 96.dp)
                                GlassIconButton(
                                    onClick = { showScopePopup = true },
                                    modifier = Modifier
                                        .width(pillWidth)
                                        .height(44.dp)
                                        .glassPopupAnchor(
                                            anchor = scopePopupAnchor,
                                            cornerRadius = 20.dp,
                                            floating = true,
                                        )
                                        .semantics { contentDescription = tr("chart.scope_title") },
                                    shape = scopePillShape,
                                    content = {
                                        HomeBookPillContent(
                                            name = scopeTitle,
                                            maxTextWidth = 96.dp,
                                            modifier = Modifier.glassPopupAnchorContent(scopePopupAnchor),
                                        )
                                    },
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .glassPress(scopePillInteraction, enabled = true)
                                        .clickable(
                                            interactionSource = scopePillInteraction,
                                            indication = null,
                                            role = Role.Button,
                                            onClick = { showScopePopup = true },
                                        )
                                        .semantics { contentDescription = tr("chart.scope_title") },
                                ) {
                                    HomeBookPill(name = scopeTitle, maxTextWidth = 96.dp)
                                }
                                ChartScopeDropdownPopup(
                                    show = showScopePopup,
                                    books = activeBooks,
                                    currentBookId = currentBook?.id ?: 0L,
                                    allBooksScope = allBooksScope,
                                    customBookIds = customBookIds,
                                    onDismiss = { showScopePopup = false },
                                    onSelectAllBooks = selectAllBooksScope,
                                    onSelectSingleBook = selectSingleBookScope,
                                    onOpenMultiBookSheet = { showScopeSheet = true },
                                )
                            }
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
                    .then(if (blurActive) Modifier.layerBackdrop(contentBackdrop) else Modifier),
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
                            bottom = maxOf(
                                innerPadding.calculateBottomPadding(),
                                contentPadding.calculateBottomPadding(),
                                navBarBottomPadding(),
                            ) + 28.dp,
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
                            item(key = "chart_period_control") {
                                ChartPeriodControlCard(
                                    periodLabel = periodLabel,
                                    arrowsEnabled = customRange == null && periodMode != ChartPeriodMode.ALL,
                                    expanded = showPeriodSheet,
                                    onPrev = { anchorDate = ChartEngine.shiftAnchor(periodMode, anchorDate, -1) },
                                    onNext = { anchorDate = ChartEngine.shiftAnchor(periodMode, anchorDate, 1) },
                                    onOpenPicker = { showPeriodSheet = true },
                                )
                            }

                            orderedCards.forEach { cardId ->
                                when (cardId) {
                                    ChartCardIds.EXPENSE -> item(key = "card_expense") {
                                        CardSection(title = tr("chart.card.expense")) {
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
                                                isCustomRange = customRange != null,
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
                                    }
                                    ChartCardIds.INCOME -> item(key = "card_income") {
                                        CardSection(title = tr("chart.card.income")) {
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
                                                isCustomRange = customRange != null,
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
                                    }
                                    ChartCardIds.COMPARE -> item(key = "card_compare") {
                                        CardSection(title = tr("chart.card.compare")) {
                                            BalanceReportCard(
                                                summary = summary,
                                                incomeTotalCents = summary.incomeCents,
                                                expenseTotalCents = summary.expenseCents,
                                                monthlyPoints = monthlyPoints,
                                                baseCode = baseCurrencyCode,
                                                amountsHidden = amountsHidden,
                                                periodMode = periodMode,
                                                isCustomRange = customRange != null,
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
                                    }
                                    ChartCardIds.SUMMARY -> if (chartConfig.showSummary && !allBooksScope && customBookIds.isEmpty()) {
                                        item(key = "card_summary") {
                                            CardSection(title = tr("chart.card.summary")) {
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
        ChartScopePopup(
            show = showScopePopup && hasMultiBooks && blurActive,
            books = activeBooks,
            currentBookId = currentBook?.id ?: 0L,
            allBooksScope = allBooksScope,
            customBookIds = customBookIds,
            anchor = scopePopupAnchor,
            backdrop = pageBackdrop,
            anchorContent = {
                HomeBookPillContent(name = scopeTitle, maxTextWidth = 96.dp)
            },
            onDismiss = { showScopePopup = false },
            onSelectAllBooks = selectAllBooksScope,
            onSelectSingleBook = selectSingleBookScope,
            onOpenMultiBookSheet = { showScopeSheet = true },
        )
    }
    }

    // Multi-book scope chooser sheet
    AppBottomSheet(
        show = showScopeSheet,
        title = tr("chart.scope_title"),
        onDismissRequest = { showScopeSheet = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.68f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetCard(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(0.dp),
                showDividers = LocalDividerConfig.current.showReport,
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
            }
            if (activeBooks.size > 1) {
                CardSection(title = tr("chart.scope_custom_books")) {
                    SheetCard(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp),
                        showDividers = LocalDividerConfig.current.showReport,
                    ) {
                        activeBooks.forEach { b ->
                            val checked = b.id in customBookIds
                            top.yukonga.miuix.kmp.preference.CheckboxPreference(
                                title = b.name,
                                checked = checked,
                                onCheckedChange = {
                                    updateCustomBookIds(if (checked) customBookIds - b.id else customBookIds + b.id)
                                    allBooksScope = false
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    ChartPeriodPickerSheet(
        show = showPeriodSheet,
        periodMode = periodMode,
        anchorDate = anchorDate,
        customRange = customRange,
        today = today,
        zone = zone,
        onSelectMonth = { year, month ->
            customRange = null
            periodMode = ChartPeriodMode.MONTH
            anchorDate = if (year == today.year && month == today.monthValue) {
                today
            } else {
                LocalDate.of(year, month, DatePeriods.clampMonthStart(monthStart))
            }
        },
        onSelectYear = { year ->
            customRange = null
            periodMode = ChartPeriodMode.YEAR
            anchorDate = LocalDate.of(year, 1, DatePeriods.clampMonthStart(monthStart))
        },
        onSelectWeek = {
            customRange = null
            periodMode = ChartPeriodMode.WEEK
            anchorDate = today
        },
        onSelectAll = {
            customRange = null
            periodMode = ChartPeriodMode.ALL
        },
        onSelectCustomRange = { range ->
            customRange = range
        },
        onDismiss = { showPeriodSheet = false },
    )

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
                    bottom = sheetPadding.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(12.dp)) {
                SheetTextField(
                    state = summaryInputState,
                    label = tr("chart.summary_hint"),
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 6),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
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
    isCustomRange: Boolean,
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
    val summaryText = remember(summary, periodCount, periodMode, isCustomRange, baseCode, amountsHidden, isExpense, Languages.current) {
        val total = if (isExpense) summary.expenseCents else summary.incomeCents
        val avg = if (isExpense) summary.dailyAvgExpenseCents else summary.dailyAvgIncomeCents
        val amountStr = Money.format(total, baseCode, hidden = amountsHidden)
        val avgStr = Money.format(avg, baseCode, hidden = amountsHidden)
        when {
            periodCount == 0 -> tr(if (isExpense) "chart.empty_speeding" else "chart.empty_income")
            !isCustomRange && periodMode == ChartPeriodMode.ALL -> tr(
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
            ScrollableDimensionTabRow(
                tabs = availableDims.map { tr(it.labelKey) },
                selectedIndex = availableDims.indexOf(dimension).coerceAtLeast(0),
                onSelect = { idx -> availableDims.getOrNull(idx)?.let(onDimensionChange) },
                insideCard = true,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
            )

            if (legendSlices.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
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
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .height(148.dp),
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
                                    fontFeatureSettings = "tnum",
                                ),
                                color = MiuixTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.width(20.dp))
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
                                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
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
                                        fontFeatureSettings = "tnum",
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
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tr(if (isExpense) "chart.type.speeding_month" else "chart.type.income_month"),
                        style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    if (!isCustomRange && periodMode == ChartPeriodMode.YEAR && trendTotal > 0L) {
                        Text(
                            text = tr(
                                "chart.avg_month",
                                Money.format(trendTotal / 12L, baseCode, hidden = amountsHidden),
                            ),
                            style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                XiaoxingBezierAreaChart(
                    points = monthlyPoints,
                    values = trendValues,
                    lineColor = lineColor,
                    amountsHidden = amountsHidden,
                    averageCents = if (!isCustomRange && periodMode == ChartPeriodMode.YEAR && trendTotal > 0L) trendTotal / 12L else null,
                    chartKey = if (isExpense) "report_expense" else "report_income",
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }

            // Soft banner summary row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp)
                    .squircleSurface(MiuixTheme.colorScheme.surfaceContainerHigh, 14.dp)
                    .squircleClip(14.dp)
                    .clickable(onClick = onOpenRank)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(lineColor),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = summaryText,
                    style = MiuixTheme.textStyles.body2.copy(
                        lineHeight = 19.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = iconChevronForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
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
    isCustomRange: Boolean,
    onOpenDailyRank: () -> Unit,
    onOpenMonthlyRank: () -> Unit,
) {
    val balanceCents = incomeTotalCents - expenseTotalCents
    val balanceBlue = chartLineColor(isExpense = false, isBalance = true)
    val balanceColor = if (balanceCents >= 0L) balanceBlue else expenseColor()
    val balanceAvgCents = summary.dailyAvgIncomeCents - summary.dailyAvgExpenseCents
    val balanceText = when {
        incomeTotalCents == 0L && expenseTotalCents == 0L -> tr("chart.empty_balance")
        !isCustomRange && periodMode == ChartPeriodMode.ALL -> tr(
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
                                style = MiuixTheme.textStyles.body2,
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
                                style = MiuixTheme.textStyles.footnote1.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                ),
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
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tr("chart.type.balance"),
                        style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    if (!isCustomRange && periodMode == ChartPeriodMode.YEAR && monthlyTotal != 0L) {
                        Text(
                            text = tr(
                                "chart.avg_month",
                                Money.format(monthlyTotal / 12L, baseCode, hidden = amountsHidden),
                            ),
                            style = MiuixTheme.textStyles.footnote1.copy(fontFeatureSettings = "tnum"),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                XiaoxingBezierAreaChart(
                    points = monthlyPoints,
                    values = { it.balanceCents },
                    lineColor = balanceBlue,
                    amountsHidden = amountsHidden,
                    averageCents = if (!isCustomRange && periodMode == ChartPeriodMode.YEAR && monthlyTotal != 0L) monthlyTotal / 12L else null,
                    allowNegative = true,
                    chartKey = "report_balance",
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp)
                    .squircleSurface(MiuixTheme.colorScheme.surfaceContainerHigh, 14.dp)
                    .squircleClip(14.dp)
                    .clickable(onClick = onOpenDailyRank)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(balanceBlue),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = balanceText,
                    style = MiuixTheme.textStyles.body2.copy(
                        lineHeight = 19.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = iconChevronForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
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
    val compactAmounts = LocalChartCompactAmounts.current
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
    val dataKey = remember(rawValues, labels, lineColorArgb, compactAmounts) {
        listOf(rawValues.hashCode(), labels.hashCode(), lineColorArgb, compactAmounts)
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
            val renderKey = listOf(
                rawValues,
                labels,
                lineColorArgb,
                xLabelColorArgb,
                valueLabelColorArgb,
                refLineColorArgb,
                dotFillColorArgb,
                amountsHidden,
                compactAmounts,
                averageCents,
                allowNegative,
            )
            if (chart.tag == renderKey) return@AndroidView
            chart.tag = renderKey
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
                        return formatChartPointAmount(kotlin.math.round(entry.y * 100.0).toLong(), compactAmounts)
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

private fun formatChartPointAmount(cents: Long, compact: Boolean): String = if (compact) {
    Money.formatCompact(cents, showSymbol = false)
} else {
    Money.format(cents, showSymbol = false, grouping = false)
}

@Composable
private fun ChartSummaryCard(
    summaryText: String,
    onEdit: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(0.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
        onClick = onEdit,
    ) {
        if (summaryText.isBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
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
                Spacer(Modifier.width(6.dp))
                Text(
                    text = tr("chart.summary_add"),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    Modifier
                        .padding(top = 5.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(SettingsAccents.Orange),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = summaryText,
                    style = MiuixTheme.textStyles.body2.copy(lineHeight = 19.sp),
                    color = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
