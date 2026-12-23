package com.kelsuita.starroad.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.kelsuita.starroad.data.HomeCustomConfig
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.CyclePlanEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.CycleEngine
import com.kelsuita.starroad.domain.HomeMetric
import com.kelsuita.starroad.domain.HomeSummaryCalculator
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.NetAssetsSummary
import com.kelsuita.starroad.domain.ReceivablePayableEngine
import com.kelsuita.starroad.domain.ReimbursementEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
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
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun HomePage(
    currentBook: BookEntity?,
    accounts: List<AccountEntity>,
    details: List<DetailEntity>,
    cyclePlans: List<CyclePlanEntity> = emptyList(),
    currencies: Map<Int, CurrencyEntity>,
    netAssets: NetAssetsSummary,
    monthStart: Int,
    weekStart: Int,
    recentCount: Int,
    amountsHidden: Boolean,
    fabPosition: Int = 0,
    coverRelPath: String? = null,
    homeConfig: HomeCustomConfig = HomeCustomConfig(),
    hideSystemDetails: Boolean = true,
    onCoverClick: () -> Unit = {},
    onToggleAmountsHidden: () -> Unit,
    onOpenBookPicker: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenDetailList: () -> Unit,
    onOpenCycle: () -> Unit = {},
    onOpenReimbursement: () -> Unit = {},
    onOpenReceivablePayable: () -> Unit = {},
    onEditDetail: (Long) -> Unit,
    onAddClick: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val pageBackground = MiuixTheme.colorScheme.background
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val isScrolled by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0 }
    }
    val baseCurrencyCode = currencies[currentBook?.currencyId ?: 0]?.code ?: "CNY"
    val nowMs = remember(details.size) { System.currentTimeMillis() }

    val m1 = remember(homeConfig.metric1Id) { HomeMetric.fromId(homeConfig.metric1Id) }
    val m2 = remember(homeConfig.metric2Id) { HomeMetric.fromId(homeConfig.metric2Id) }
    val m3 = remember(homeConfig.metric3Id) { HomeMetric.fromId(homeConfig.metric3Id) }
    val metric1 = remember(details, netAssets, monthStart, weekStart, nowMs, m1) {
        HomeSummaryCalculator.metricValue(m1, details, netAssets, nowMs, monthStart, weekStart)
    }
    val metric2 = remember(details, netAssets, monthStart, weekStart, nowMs, m2) {
        HomeSummaryCalculator.metricValue(m2, details, netAssets, nowMs, monthStart, weekStart)
    }
    val metric3 = remember(details, netAssets, monthStart, weekStart, nowMs, m3) {
        HomeSummaryCalculator.metricValue(m3, details, netAssets, nowMs, monthStart, weekStart)
    }
    val recentDetails = remember(details, recentCount, hideSystemDetails) {
        details.filter { it.isDeleted == 0 && it.isPre == 0 && (!hideSystemDetails || it.detailType != 4) }
            .take(recentCount.coerceIn(4, 6))
    }
    val pendingBxItems = remember(details, currentBook?.id) {
        ReimbursementEngine.pendingItems(details, currentBook?.id)
    }
    val pendingBxTotal = remember(pendingBxItems) {
        pendingBxItems.sumOf { ReimbursementEngine.remainingCents(it) }
    }
    val preReceivables = remember(details, currentBook?.id) {
        ReceivablePayableEngine.receivables(details, currentBook?.id)
    }
    val prePayables = remember(details, currentBook?.id) {
        ReceivablePayableEngine.payables(details, currentBook?.id)
    }
    val activeCycleCount = remember(cyclePlans, currentBook?.id) {
        cyclePlans.count {
            it.isDeleted == 0 && it.isPaused == 0 && !CycleEngine.isFinished(it) &&
                (currentBook == null || it.bookId == currentBook.id)
        }
    }
    val accountNames = remember(accounts) { accounts.associate { it.id to it.name } }
    val timeFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = currentBook?.name ?: tr("common.default_book"),
                expandable = false,
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = isScrolled,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onOpenBookPicker) {
                        Icon(
                            imageVector = iconBook,
                            contentDescription = tr("picker.book.title"),
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSearch) {
                        Icon(
                            imageVector = iconSearch,
                            contentDescription = tr("common.search"),
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = onOpenCalendar) {
                        Icon(
                            imageVector = iconDate,
                            contentDescription = tr("detail.calendar.title"),
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = onOpenBackup) {
                        Icon(
                            imageVector = iconBackupData,
                            contentDescription = tr("more.backup"),
                            tint = MiuixTheme.colorScheme.onSurface,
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
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = maxOf(innerPadding.calculateBottomPadding(), contentPadding.calculateBottomPadding()) + 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "home_cover") {
                        HomeCoverCard(
                            primaryLabel = tr(m1.labelKey),
                            primaryAmount = Money.format(metric1, currencyCode = baseCurrencyCode, hidden = amountsHidden),
                            secondLabel = tr(m2.labelKey),
                            secondAmount = Money.format(metric2, currencyCode = baseCurrencyCode, hidden = amountsHidden),
                            thirdLabel = tr(m3.labelKey),
                            thirdAmount = Money.format(metric3, currencyCode = baseCurrencyCode, hidden = amountsHidden),
                            amountsHidden = amountsHidden,
                            coverRelPath = coverRelPath,
                            coverTextDark = homeConfig.coverTextDark,
                            onCoverClick = onCoverClick,
                            onToggleHidden = onToggleAmountsHidden,
                        )
                    }

                    if (pendingBxItems.isNotEmpty() || preReceivables.isNotEmpty() || prePayables.isNotEmpty() || activeCycleCount > 0) {
                        item(key = "home_summary_shortcuts") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                val rows = buildList<@Composable () -> Unit> {
                                    if (pendingBxItems.isNotEmpty()) {
                                        add {
                                            BasicComponent(
                                                title = tr("home.shortcut.reimburse", pendingBxItems.size),
                                                startAction = {
                                                    ColoredSymbolBadge(iconAccounting, SettingsAccents.Green, sizeDp = 30, iconSizeDp = 16, cornerDp = 8)
                                                },
                                                endActions = {
                                                    Text(
                                                        Money.format(pendingBxTotal, baseCurrencyCode, hidden = amountsHidden),
                                                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                                        color = SettingsAccents.Orange,
                                                    )
                                                },
                                                onClick = onOpenReimbursement,
                                            )
                                        }
                                    }
                                    if (preReceivables.isNotEmpty() || prePayables.isNotEmpty()) {
                                        val preTotal = preReceivables.sumOf { it.amountCents } - prePayables.sumOf { it.amountCents }
                                        add {
                                            BasicComponent(
                                                title = tr("home.shortcut.pre", preReceivables.size, prePayables.size),
                                                startAction = {
                                                    ColoredSymbolBadge(iconDate, SettingsAccents.Orange, sizeDp = 30, iconSizeDp = 16, cornerDp = 8)
                                                },
                                                endActions = {
                                                    Text(
                                                        Money.format(preTotal, baseCurrencyCode, hidden = amountsHidden),
                                                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                    )
                                                },
                                                onClick = onOpenReceivablePayable,
                                            )
                                        }
                                    }
                                    if (activeCycleCount > 0) {
                                        add {
                                            BasicComponent(
                                                title = tr("home.shortcut.cycle", activeCycleCount),
                                                startAction = {
                                                    ColoredSymbolBadge(iconRefresh, SettingsAccents.Blue, sizeDp = 30, iconSizeDp = 16, cornerDp = 8)
                                                },
                                                onClick = onOpenCycle,
                                            )
                                        }
                                    }
                                }
                                rows.forEachIndexed { idx, row ->
                                    row()
                                    if (idx < rows.lastIndex) {
                                        HorizontalDivider(Modifier.padding(start = 56.dp, end = 16.dp))
                                    }
                                }
                            }
                        }
                    }

                    if (accounts.isEmpty()) {
                        item(key = "home_empty_accounts") {
                            Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ColoredSymbolBadge(
                                        icon = iconWallet,
                                        color = MiuixTheme.colorScheme.primaryContainer,
                                        tint = MiuixTheme.colorScheme.primary,
                                        sizeDp = 44,
                                        iconSizeDp = 24,
                                        cornerDp = 12,
                                    )
                                    Text(
                                        text = tr("home.empty_accounts_title"),
                                        style = MiuixTheme.textStyles.headline2,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = tr("home.empty_accounts_summary"),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Button(
                                        onClick = onOpenBackup,
                                        colors = ButtonDefaults.buttonColorsPrimary(),
                                    ) {
                                        Text(tr("home.go_import"), color = MiuixTheme.colorScheme.onPrimary)
                                    }
                                }
                            }
                        }
                    } else if (recentDetails.isEmpty()) {
                        item(key = "home_empty_details") {
                            Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ColoredSymbolBadge(
                                        icon = iconAccounting,
                                        color = MiuixTheme.colorScheme.primaryContainer,
                                        tint = MiuixTheme.colorScheme.primary,
                                        sizeDp = 44,
                                        iconSizeDp = 24,
                                        cornerDp = 12,
                                    )
                                    Text(
                                        text = tr("home.empty_details_title"),
                                        style = MiuixTheme.textStyles.headline2,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = tr("home.empty_details_summary"),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "home_recent_title") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SmallTitle(
                                    text = tr("home.recent_details"),
                                    insideMargin = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                )
                                Text(
                                    text = tr("home.more_details"),
                                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                    color = MiuixTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clickable(onClick = onOpenDetailList)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        item(key = "home_recent_card") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                recentDetails.forEachIndexed { index, item ->
                                    val isExpense = item.detailType == 0
                                    val isIncome = item.detailType == 1
                                    val amountColor = when {
                                        isExpense -> expenseColor()
                                        isIncome -> incomeColor()
                                        else -> MiuixTheme.colorScheme.onSurface
                                    }
                                    val typeTitle = item.smallTypeName?.takeIf { it.isNotBlank() }
                                        ?: item.bigTypeName?.takeIf { it.isNotBlank() }
                                        ?: when (item.detailType) {
                                            0 -> tr("detail.type.expense")
                                            1 -> tr("detail.type.income")
                                            2 -> tr("detail.type.transfer")
                                            3 -> tr("detail.type.borrow")
                                            else -> tr("detail.type.system")
                                        }
                                    val subParts = buildList {
                                        if (!item.remark.isNullOrBlank()) add(item.remark)
                                        accountNames[item.accountId]?.let { add(it) }
                                        if (item.timeMs > 0L) add(timeFmt.format(Date(item.timeMs)))
                                    }
                                    val badgeColor = when (item.detailType) {
                                        0 -> SettingsAccents.Red
                                        1 -> SettingsAccents.Green
                                        2 -> SettingsAccents.Blue
                                        3 -> SettingsAccents.Orange
                                        else -> SettingsAccents.Gray
                                    }
                                    val signPrefix = when {
                                        isExpense -> "-"
                                        isIncome -> "+"
                                        else -> ""
                                    }
                                    val amtText = if (amountsHidden) {
                                        Money.MASKED
                                    } else {
                                        signPrefix + Money.format(
                                            abs(item.amountCents),
                                            currencyCode = currencies[item.currencyId]?.code ?: baseCurrencyCode,
                                        )
                                    }
                                    BasicComponent(
                                        title = typeTitle,
                                        summary = subParts.joinToString(" · "),
                                        startAction = {
                                            ColoredSymbolBadge(
                                                icon = if (item.detailType == 2) iconRefresh else iconAccounting,
                                                color = badgeColor,
                                                sizeDp = 34,
                                                iconSizeDp = 18,
                                                cornerDp = 10,
                                            )
                                        },
                                        endActions = {
                                            Text(
                                                text = amtText,
                                                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                                color = amountColor,
                                                maxLines = 1,
                                            )
                                        },
                                        onClick = { onEditDetail(item.id) },
                                    )
                                    if (index < recentDetails.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 62.dp, end = 16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val fabAlign = when (fabPosition) {
                1 -> Alignment.BottomCenter
                2 -> Alignment.BottomStart
                else -> Alignment.BottomEnd
            }
            FloatingActionButton(
                onClick = onAddClick,
                modifier = Modifier
                    .align(fabAlign)
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = maxOf(innerPadding.calculateBottomPadding(), contentPadding.calculateBottomPadding()) + 16.dp,
                    ),
            ) {
                Icon(
                    imageVector = iconAdd,
                    contentDescription = tr("home.add_record"),
                    tint = MiuixTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

@Composable
private fun HomeCoverCard(
    primaryLabel: String,
    primaryAmount: String,
    secondLabel: String,
    secondAmount: String,
    thirdLabel: String,
    thirdAmount: String,
    amountsHidden: Boolean,
    coverRelPath: String?,
    coverTextDark: Boolean,
    onCoverClick: () -> Unit,
    onToggleHidden: () -> Unit,
) {
    val context = LocalContext.current
    val coverBitmap by produceState<ImageBitmap?>(initialValue = null, coverRelPath) {
        value = if (coverRelPath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                val file = File(context.filesDir, coverRelPath)
                if (file.isFile) {
                    runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
                } else {
                    null
                }
            }
        }
    }
    val fg = if (coverTextDark) Color(0xFF1B2340) else Color.White
    val fgSub = if (coverTextDark) Color(0xFF1B2340).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.85f)
    val fgLabel = if (coverTextDark) Color(0xFF1B2340).copy(alpha = 0.68f) else Color.White.copy(alpha = 0.78f)
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(0.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            val bmp = coverBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Brush.linearGradient(colors = listOf(Color(0xFF1F3B82), Color(0xFF2F6BFF)))),
                )
            }
            val scrim = if (coverTextDark) {
                Brush.verticalGradient(colors = listOf(Color.White.copy(alpha = if (bmp != null) 0.36f else 0.25f), Color.White.copy(alpha = if (bmp != null) 0.68f else 0.45f)))
            } else {
                Brush.verticalGradient(colors = listOf(Color.Black.copy(alpha = if (bmp != null) 0.25f else 0.08f), Color.Black.copy(alpha = if (bmp != null) 0.56f else 0.34f)))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(scrim)
                    .clickable(onClick = onCoverClick)
                    .padding(horizontal = 20.dp, vertical = 18.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = primaryLabel,
                            style = MiuixTheme.textStyles.body2,
                            color = fgSub,
                        )
                        IconButton(onClick = onToggleHidden, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = if (amountsHidden) iconHide else iconShow,
                                contentDescription = tr(if (amountsHidden) "common.show_amount" else "common.hide_amount"),
                                tint = fg.copy(alpha = 0.9f),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = primaryAmount,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(secondLabel, style = MiuixTheme.textStyles.footnote1, color = fgLabel)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = secondAmount,
                                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                                color = fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(thirdLabel, style = MiuixTheme.textStyles.footnote1, color = fgLabel)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = thirdAmount,
                                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                                color = fg,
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
