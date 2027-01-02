package com.kelsuita.starroad.ui

import android.graphics.Color as AndroidColor
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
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
import com.github.mikephil.charting.highlight.Highlight
import com.github.mikephil.charting.listener.OnChartValueSelectedListener
import com.kelsuita.starroad.data.AccountExtrasStore
import com.kelsuita.starroad.data.AssetReportPrefs
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.CyclePlanEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.AssetBreakdown
import com.kelsuita.starroad.domain.AssetReportEngine
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.NetAssetHistoryPoint
import com.kelsuita.starroad.domain.NetAssetsSummary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * Standalone Asset Report page aligned with Xiaoxing `AccountChartActivity`:
 * - Asset composition donut card (toggle % / amount, toggle by account / by type)
 * - Debt composition donut card (toggle % / amount, toggle by account / by type)
 * - Net-assets trend bezier line card (toggle monthly / yearly, tappable point inspection)
 * - Full reverse-chronological historical net-assets delta table
 * - Top-bar settings sheet (show asset pie, show debt pie, max pie slices 5..10)
 */
@Composable
internal fun AssetReportPage(
    accounts: List<AccountEntity>,
    allDetails: List<DetailEntity>,
    balances: Map<Long, Long>,
    currencies: Map<Int, CurrencyEntity>,
    baseCurrencyId: Int,
    netAssets: NetAssetsSummary,
    pendingReimburseAssetsCents: Long,
    includePendingReimbursement: Boolean = false,
    cyclePlans: List<CyclePlanEntity> = emptyList(),
    amountsHidden: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()

    var prefs by remember { mutableStateOf(AccountExtrasStore.loadAssetReportPrefs(context)) }
    fun updatePrefs(next: AssetReportPrefs) {
        prefs = next
        AccountExtrasStore.saveAssetReportPrefs(context, next)
    }

    var assetsShowAmount by remember { mutableStateOf(false) }
    var debtShowAmount by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var selectedChartIndex by remember(prefs.balanceByYear) { mutableIntStateOf(-1) }

    val baseCode = currencies[baseCurrencyId]?.code ?: "CNY"
    val otherLabel = tr("asset_report.other")
    val pendingBxLabel = tr("asset_report.pending_reimburse")
    val typeLabelProvider: (Int) -> String = remember(com.kelsuita.starroad.data.Languages.current) {
        { type ->
            when (type) {
                0 -> tr("accounts.group.cash")
                1 -> tr("accounts.group.debit")
                2 -> tr("accounts.group.credit")
                3 -> tr("accounts.group.network")
                4 -> tr("accounts.group.investment")
                5 -> tr("accounts.group.prepaid")
                6 -> tr("accounts.group.virtual")
                7 -> tr("accounts.group.borrow")
                else -> tr("accounts.group.custom")
            }
        }
    }

    val assetsBreakdown = remember(
        accounts,
        balances,
        currencies,
        baseCurrencyId,
        pendingReimburseAssetsCents,
        prefs.assetsByType,
        prefs.pieItemCount,
        otherLabel,
        pendingBxLabel,
    ) {
        AssetReportEngine.computeAssetBreakdown(
            accounts = accounts,
            balances = balances,
            currencies = currencies,
            baseCurrencyId = baseCurrencyId,
            pendingReimburseAssetsCents = pendingReimburseAssetsCents,
            byType = prefs.assetsByType,
            maxSlices = prefs.pieItemCount,
            otherLabel = otherLabel,
            pendingReimburseLabel = pendingBxLabel,
            typeLabelProvider = typeLabelProvider,
        )
    }

    val debtBreakdown = remember(
        accounts,
        balances,
        currencies,
        baseCurrencyId,
        prefs.debtByType,
        prefs.pieItemCount,
        otherLabel,
    ) {
        AssetReportEngine.computeDebtBreakdown(
            accounts = accounts,
            balances = balances,
            currencies = currencies,
            baseCurrencyId = baseCurrencyId,
            byType = prefs.debtByType,
            maxSlices = prefs.pieItemCount,
            otherLabel = otherLabel,
            typeLabelProvider = typeLabelProvider,
        )
    }

    val historyChronological = remember(
        accounts,
        netAssets.netAssetsCents,
        allDetails,
        currencies,
        baseCurrencyId,
        prefs.balanceByYear,
        includePendingReimbursement,
        cyclePlans,
    ) {
        AssetReportEngine.computeNetAssetsHistory(
            accounts = accounts,
            currentNetAssetsCents = netAssets.netAssetsCents,
            allDetails = allDetails,
            currencies = currencies,
            baseCurrencyId = baseCurrencyId,
            byYear = prefs.balanceByYear,
            includePendingReimbursement = includePendingReimbursement,
            cyclePlans = cyclePlans,
        )
    }
    val chartPoints = remember(historyChronological, prefs.balanceByYear) {
        if (prefs.balanceByYear) historyChronological else historyChronological.takeLast(12)
    }
    val historyReversed = remember(historyChronological) { historyChronological.asReversed() }
    var visibleHistoryCount by remember(prefs.balanceByYear, historyReversed.size) {
        mutableIntStateOf(12)
    }
    val displayedHistory = remember(historyReversed, visibleHistoryCount) {
        historyReversed.take(visibleHistoryCount)
    }

    val assetPalette = rememberChartPalette(isExpense = false)
    val debtPalette = rememberChartPalette(isExpense = true)
    val balanceLineColor = chartLineColor(isExpense = false, isBalance = true)
    val incColor = incomeColor()
    val expColor = expenseColor()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("asset_report.title"),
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
                        onClick = { showSettingsSheet = true },
                        icon = iconSettings,
                        contentDescription = tr("asset_report.settings_title"),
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
                        bottom = pageBottomPadding(innerPadding, 24.dp),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (prefs.showAssetsPie) {
                        item(key = "asset_report_assets_pie") {
                            CardSection(title = tr("asset_report.assets_pie_title")) {
                                AssetCompositionPieCard(
                                    totalLabel = tr("accounts.total_assets"),
                                    emptyText = tr("asset_report.empty_assets"),
                                    breakdown = assetsBreakdown,
                                    palette = assetPalette,
                                    baseCode = baseCode,
                                    amountsHidden = amountsHidden,
                                    showAmount = assetsShowAmount,
                                    byType = prefs.assetsByType,
                                    onToggleShowAmount = { assetsShowAmount = !assetsShowAmount },
                                    onByTypeChange = { updatePrefs(prefs.copy(assetsByType = it)) },
                                )
                            }
                        }
                    }

                    if (prefs.showDebtPie) {
                        item(key = "asset_report_debt_pie") {
                            CardSection(title = tr("asset_report.debt_pie_title")) {
                                AssetCompositionPieCard(
                                    totalLabel = tr("accounts.total_liabilities"),
                                    emptyText = tr("asset_report.empty_debt"),
                                    breakdown = debtBreakdown,
                                    palette = debtPalette,
                                    baseCode = baseCode,
                                    amountsHidden = amountsHidden,
                                    showAmount = debtShowAmount,
                                    byType = prefs.debtByType,
                                    onToggleShowAmount = { debtShowAmount = !debtShowAmount },
                                    onByTypeChange = { updatePrefs(prefs.copy(debtByType = it)) },
                                )
                            }
                        }
                    }

                    item(key = "asset_report_net_line") {
                        CardSection(title = tr("asset_report.net_line_title")) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    SegmentedTypeRow(
                                        tabs = listOf(tr("asset_report.period_month"), tr("asset_report.period_year")),
                                        selectedIndex = if (prefs.balanceByYear) 1 else 0,
                                        onSelect = { idx ->
                                            val byYear = idx == 1
                                            if (byYear != prefs.balanceByYear) {
                                                selectedChartIndex = -1
                                                updatePrefs(prefs.copy(balanceByYear = byYear))
                                            }
                                        },
                                        insideCard = true,
                                    )
                                if (chartPoints.isEmpty()) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().height(176.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = tr("asset_report.empty_line"),
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                } else {
                                    val inspected = chartPoints.getOrNull(selectedChartIndex)
                                    if (inspected != null) {
                                        val changePrefix = if (inspected.changeCents > 0L) "+" else ""
                                        val changeColor = when {
                                            inspected.changeCents > 0L -> incColor
                                            inspected.changeCents < 0L -> expColor
                                            else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .squircleSurface(MiuixTheme.colorScheme.surfaceContainerHigh, 12.dp)
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = inspected.tooltipPeriodLabel,
                                                style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                                                color = MiuixTheme.colorScheme.onSurface,
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = Money.format(inspected.netAssetsCents, baseCode, hidden = amountsHidden),
                                                    style = MiuixTheme.textStyles.footnote1.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontFeatureSettings = "tnum",
                                                    ),
                                                    color = MiuixTheme.colorScheme.onSurface,
                                                )
                                                Text(
                                                    text = if (amountsHidden) {
                                                        Money.format(0L, hidden = true)
                                                    } else {
                                                        "$changePrefix${Money.format(inspected.changeCents, baseCode, showSymbol = false)}"
                                                    },
                                                    style = MiuixTheme.textStyles.footnote1.copy(
                                                        fontWeight = FontWeight.Medium,
                                                        fontFeatureSettings = "tnum",
                                                    ),
                                                    color = changeColor,
                                                )
                                            }
                                        }
                                    }

                                    NetAssetsTrendLineChart(
                                        points = chartPoints,
                                        lineColor = balanceLineColor,
                                        amountsHidden = amountsHidden,
                                        onSelectIndex = { selectedChartIndex = it },
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = tr("accounts.net_assets"),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = Money.format(netAssets.netAssetsCents, baseCode, hidden = amountsHidden),
                                        style = MiuixTheme.textStyles.body1.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                        }
                    }

                    if (historyReversed.isNotEmpty()) {
                        item(key = "asset_report_history_card") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(vertical = 8.dp),
                                showDividers = LocalDividerConfig.current.showReport,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = tr("asset_report.col_date"),
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.Center,
                                        style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    Text(
                                        text = tr("asset_report.col_change"),
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.Center,
                                        style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    Text(
                                        text = tr("accounts.net_assets"),
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.Center,
                                        style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                                displayedHistory.forEach { row ->
                                    val changeColor = when {
                                        row.changeCents > 0L -> incColor
                                        row.changeCents < 0L -> expColor
                                        else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
                                    }
                                    val changeText = if (amountsHidden) {
                                        Money.format(0L, hidden = true)
                                    } else {
                                        val formatted = Money.format(row.changeCents, baseCode, showSymbol = false)
                                        if (row.changeCents > 0L) "+$formatted" else formatted
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = row.dateLabel,
                                            modifier = Modifier.weight(1f),
                                            textAlign = TextAlign.Center,
                                            style = MiuixTheme.textStyles.body2.copy(fontFeatureSettings = "tnum"),
                                            color = MiuixTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                        )
                                        Text(
                                            text = changeText,
                                            modifier = Modifier.weight(1f),
                                            textAlign = TextAlign.Center,
                                            style = MiuixTheme.textStyles.body2.copy(
                                                fontWeight = FontWeight.Medium,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = changeColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = Money.format(row.netAssetsCents, baseCode, showSymbol = false, hidden = amountsHidden),
                                            modifier = Modifier.weight(1f),
                                            textAlign = TextAlign.Center,
                                            style = MiuixTheme.textStyles.body2.copy(
                                                fontWeight = FontWeight.Medium,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = MiuixTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                val remainingCount = historyReversed.size - displayedHistory.size
                                if (remainingCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { visibleHistoryCount += 24 }
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = tr("asset_report.load_more", remainingCount),
                                            style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                            color = MiuixTheme.colorScheme.primary,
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

    val sliceCountOptions = remember { (5..10).map { it.toString() } }
    AppBottomSheet(
        show = showSettingsSheet,
        title = tr("asset_report.settings_title"),
        onDismissRequest = { showSettingsSheet = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                showDividers = LocalDividerConfig.current.showReport,
            ) {
                SwitchPreference(
                    title = tr("asset_report.setting_show_assets"),
                    checked = prefs.showAssetsPie,
                    onCheckedChange = { updatePrefs(prefs.copy(showAssetsPie = it)) },
                )
                SwitchPreference(
                    title = tr("asset_report.setting_show_debt"),
                    checked = prefs.showDebtPie,
                    onCheckedChange = { updatePrefs(prefs.copy(showDebtPie = it)) },
                )
                AppDropdownPreference(
                    title = tr("asset_report.setting_pie_count"),
                    items = sliceCountOptions,
                    selectedIndex = (prefs.pieItemCount - 5).coerceIn(0, 5),
                    onSelectedIndexChange = { idx -> updatePrefs(prefs.copy(pieItemCount = idx + 5)) },
                )
            }
        }
    }
}

@Composable
private fun AssetCompositionPieCard(
    totalLabel: String,
    emptyText: String,
    breakdown: AssetBreakdown,
    palette: List<Color>,
    baseCode: String,
    amountsHidden: Boolean,
    showAmount: Boolean,
    byType: Boolean,
    onToggleShowAmount: () -> Unit,
    onByTypeChange: (Boolean) -> Unit,
) {
    val trackColorArgb = MiuixTheme.colorScheme.surfaceContainerHigh.toArgb()
    val sliceColorsArgb = remember(palette) { palette.map { it.toArgb() } }

    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SegmentedTypeRow(
                tabs = listOf(tr("asset_report.by_account"), tr("asset_report.by_type")),
                selectedIndex = if (byType) 1 else 0,
                onSelect = { onByTypeChange(it == 1) },
                insideCard = true,
            )

            if (breakdown.slices.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = emptyText,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(136.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val values = remember(breakdown.slices) { breakdown.slices.map { it.amountCents.toFloat() } }
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                PieChart(ctx).apply {
                                    description.isEnabled = false
                                    legend.isEnabled = false
                                    setDrawEntryLabels(false)
                                    isDrawHoleEnabled = true
                                    holeRadius = 60f
                                    transparentCircleRadius = 64f
                                    setHoleColor(AndroidColor.TRANSPARENT)
                                    setTransparentCircleColor(AndroidColor.TRANSPARENT)
                                    isRotationEnabled = false
                                    setTouchEnabled(false)
                                    isHighlightPerTapEnabled = false
                                    setExtraOffsets(0f, 0f, 0f, 0f)
                                    minOffset = 0f
                                    setNoDataText("")
                                }
                            },
                            update = { chart ->
                                val tagKey = listOf(values, sliceColorsArgb, trackColorArgb)
                                if (chart.tag == tagKey) return@AndroidView
                                val firstRender = chart.tag == null
                                chart.tag = tagKey
                                val entries = values.map { PieEntry(it) }
                                val colors = values.indices.map { sliceColorsArgb[it % sliceColorsArgb.size] }
                                val ds = PieDataSet(entries, "").apply {
                                    setDrawValues(false)
                                    setColors(colors)
                                    sliceSpace = if (entries.size > 1) 1.5f else 0f
                                    selectionShift = 0f
                                }
                                chart.data = PieData(ds)
                                if (firstRender) {
                                    chart.animateY(480, Easing.EaseInOutQuad)
                                } else {
                                    chart.invalidate()
                                }
                            },
                        )
                        Row(
                            modifier = Modifier
                                .squircleClip(10.dp)
                                .clickable(onClick = onToggleShowAmount)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = tr(if (showAmount) "asset_report.mode_amount" else "asset_report.mode_percent"),
                                style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Icon(
                                imageVector = iconCycle,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }

                    Spacer(Modifier.width(18.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        breakdown.slices.forEachIndexed { idx, slice ->
                            val valueText = if (showAmount) {
                                Money.format(slice.amountCents, baseCode, showSymbol = false, hidden = amountsHidden)
                            } else {
                                String.format(Locale.US, "%.2f%%", slice.share * 100f)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(palette[idx % palette.size]),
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
                                    text = valueText,
                                    style = MiuixTheme.textStyles.body2.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = totalLabel,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = Money.format(breakdown.totalCents, baseCode, hidden = amountsHidden),
                    style = MiuixTheme.textStyles.body1.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MiuixTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun NetAssetsTrendLineChart(
    points: List<NetAssetHistoryPoint>,
    lineColor: Color,
    amountsHidden: Boolean,
    onSelectIndex: (Int) -> Unit,
) {
    val labels = remember(points) { points.map { it.chartAxisLabel } }
    val rawValues = remember(points) { points.map { it.netAssetsCents } }
    val xLabelColorArgb = MiuixTheme.colorScheme.onSurfaceVariantSummary.toArgb()
    val valueLabelColorArgb = MiuixTheme.colorScheme.onSurface.toArgb()
    val refLineColorArgb = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.28f).toArgb()
    val dotFillColorArgb = MiuixTheme.colorScheme.surfaceContainer.toArgb()
    val lineColorArgb = lineColor.toArgb()
    val fillTopArgb = lineColor.copy(alpha = 0.26f).toArgb()
    val fillBottomArgb = lineColor.copy(alpha = 0.0f).toArgb()
    val highlightArgb = lineColor.copy(alpha = 0.45f).toArgb()
    val onSelectIndexState = rememberUpdatedState(onSelectIndex)

    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp),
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
                setTouchEnabled(true)
                isHighlightPerTapEnabled = true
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
                setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
                    override fun onValueSelected(e: Entry?, h: Highlight?) {
                        val idx = e?.x?.toInt() ?: return
                        onSelectIndexState.value(idx)
                    }

                    override fun onNothingSelected() {
                        onSelectIndexState.value(-1)
                    }
                })
            }
        },
        update = { chart ->
            val tagKey = listOf(
                rawValues,
                labels,
                lineColorArgb,
                xLabelColorArgb,
                valueLabelColorArgb,
                dotFillColorArgb,
                refLineColorArgb,
                amountsHidden,
            )
            if (chart.tag == tagKey) return@AndroidView
            val firstRender = chart.tag == null
            chart.tag = tagKey

            val entries = rawValues.mapIndexed { idx, cents ->
                Entry(idx.toFloat(), (cents / 100.0).toFloat())
            }
            val minYuan = minOf(0f, entries.minOfOrNull { it.y } ?: 0f)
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
                axisMinimum = if (minYuan < 0f) minYuan - span * 0.14f else 0f
                axisMaximum = maxYuan + span * 0.22f
                if (minYuan < 0f) {
                    addLimitLine(
                        LimitLine(0f).apply {
                            lineWidth = 0.8f
                            this.lineColor = refLineColorArgb
                            enableDashedLine(8f, 6f, 0f)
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
                        if (entry == null) return ""
                        val idx = entry.x.toInt()
                        if (dense && idx % 2 != 0 && idx != entries.lastIndex) return ""
                        val cents = round(entry.y * 100.0).toLong()
                        val yuan = cents / 100.0
                        val absYuan = abs(yuan)
                        val sign = if (yuan < 0.0) "-" else ""
                        return when {
                            absYuan >= 10000.0 -> String.format(Locale.US, "%s%.2fw", sign, absYuan / 10000.0)
                            absYuan >= 1000.0 -> String.format(Locale.US, "%s%.2fk", sign, absYuan / 1000.0)
                            else -> String.format(Locale.US, "%s%.2f", sign, absYuan)
                        }
                    }
                }
                highLightColor = highlightArgb
                highlightLineWidth = 1f
                enableDashedHighlightLine(8f, 6f, 0f)
                setDrawHorizontalHighlightIndicator(false)
            }
            chart.data = LineData(dataSet)
            if (firstRender) {
                chart.animateY(480, Easing.EaseInOutCubic)
            } else {
                chart.invalidate()
            }
        },
    )
}
