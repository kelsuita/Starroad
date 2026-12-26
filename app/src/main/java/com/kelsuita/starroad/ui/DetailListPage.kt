package com.kelsuita.starroad.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.InterceptBack
import com.kelsuita.starroad.data.DataDisplayConfig
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.DatePeriods
import com.kelsuita.starroad.domain.DetailFilterCriteria
import com.kelsuita.starroad.domain.DetailFilterEngine
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.PeriodRange
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.FloatingToolbar
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.ToolbarPosition
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun DetailListPage(
    currentBook: BookEntity?,
    books: List<BookEntity>,
    details: List<DetailEntity>,
    accounts: List<AccountEntity>,
    smallCategories: List<CategorySmallEntity>,
    tags: List<TagEntity>,
    shops: List<ShopEntity>,
    currencies: Map<Int, CurrencyEntity>,
    monthStart: Int,
    amountsHidden: Boolean,
    dataDisplay: DataDisplayConfig = DataDisplayConfig(),
    drillTitle: String? = null,
    initialCriteria: DetailFilterCriteria? = null,
    fixedRange: PeriodRange? = null,
    detailRepository: DetailRepository,
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenCalendar: () -> Unit,
    onEditDetail: (Long) -> Unit,
    onCreateDetail: () -> Unit,
    onShowNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val zone = remember { ZoneId.systemDefault() }
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val isScrolled by remember(listState, scrollBehavior) {
        derivedStateOf { listState.canScrollBackward || scrollBehavior.state.overscrollOffset < -1f }
    }

    var viewMode by remember { mutableIntStateOf(0) } // 0 = month, 1 = year
    var anchorDate by remember { mutableStateOf(LocalDate.now(zone)) }
    var filterCriteria by remember { mutableStateOf(initialCriteria ?: DetailFilterCriteria()) }
    var showFilterSheet by remember { mutableStateOf(false) }

    // Multi-select mode (NO export button per §5.2 & §6)
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showMoveBookSheet by remember { mutableStateOf(false) }
    var showMergeConfirm by remember { mutableStateOf(false) }

    // Expandable groups state for Year/All view (first group expanded by default)
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }

    InterceptBack(enabled = selectionMode) {
        selectionMode = false
        selectedIds = emptySet()
    }

    val anchorMs = remember(anchorDate) { anchorDate.atStartOfDay(zone).toInstant().toEpochMilli() }
    val activeRange = remember(viewMode, anchorMs, monthStart, fixedRange) {
        if (fixedRange != null) fixedRange
        else if (viewMode == 0) DatePeriods.monthRange(anchorMs, monthStart, zone)
        else DatePeriods.yearRange(anchorMs, monthStart, zone)
    }
    val filtered = remember(details, filterCriteria, activeRange, dataDisplay.hideSystemDetails) {
        DetailFilterEngine.filter(details, filterCriteria.copy(range = activeRange))
            .let { list -> if (dataDisplay.hideSystemDetails) list.filter { it.detailType != 4 } else list }
    }
    val summary = remember(filtered) { DetailFilterEngine.summarize(filtered) }
    val baseCode = currencies[currentBook?.currencyId ?: 0]?.code ?: "CNY"
    val accountNames = remember(accounts) { accounts.associate { it.id to it.name } }

    val dayGroups = remember(filtered, viewMode) {
        if (viewMode == 0) DetailFilterEngine.groupByDay(filtered, zone) else emptyList()
    }
    val periodGroups = remember(filtered, viewMode) {
        if (viewMode == 1) DetailFilterEngine.groupByMonth(filtered, zone) else emptyList()
    }

    val periodLabel = drillTitle ?: if (viewMode == 0) {
        tr("detail.list.month_title", anchorDate.year, anchorDate.monthValue)
    } else {
        tr("detail.list.year_title", anchorDate.year)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            if (selectionMode) {
                StarroadTopAppBar(
                    title = tr("detail.list.selected_count", selectedIds.size),
                    expandable = false,
                    glass = blurActive,
                    pageBackground = pageBackground,
                    backdrop = pageBackdrop,
                    isContentScrolled = isScrolled,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        TopBarIconButton(
                            onClick = { selectionMode = false; selectedIds = emptySet() },
                            icon = iconClose,
                            contentDescription = tr("common.cancel"),
                        )
                    },
                    actions = {
                        TopBarIconButton(
                            onClick = {
                                val all = filtered.map { it.id }.toSet()
                                selectedIds = if (selectedIds.size == all.size) emptySet() else all
                            },
                            icon = iconSelectAll,
                            contentDescription = tr("common.select_all"),
                        )
                    },
                )
            } else {
                StarroadTopAppBar(
                    title = periodLabel,
                    glass = blurActive,
                    pageBackground = pageBackground,
                    backdrop = pageBackdrop,
                    isContentScrolled = isScrolled,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                    },
                    actions = {
                        TopBarIconButton(onClick = onOpenSearch, icon = iconSearch, contentDescription = tr("common.search"))
                        TopBarIconButton(
                            onClick = { showFilterSheet = true },
                            icon = iconFilter,
                            contentDescription = tr("common.filter"),
                            tint = if (filterCriteria.activeFilterCount > 0) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                        )
                        TopBarIconButton(onClick = onOpenCalendar, icon = iconDate, contentDescription = tr("detail.calendar.title"))
                    },
                )
            }
        },
        floatingActionButton = {
            if (!selectionMode) {
                FloatingActionButton(
                    onClick = onCreateDetail,
                    modifier = Modifier.fabSafePadding(),
                ) {
                    Icon(iconAdd, tr("home.add_record"), tint = MiuixTheme.colorScheme.onPrimary)
                }
            }
        },
        floatingToolbarPosition = ToolbarPosition.BottomCenter,
        floatingToolbar = {
            if (selectionMode && selectedIds.isNotEmpty()) {
                // Multi-select batch toolbar: Edit / Merge / Link / Reconcile / Move Book / Delete (NO export)
                FloatingToolbar {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                if (selectedIds.size == 1) {
                                    val id = selectedIds.first()
                                    selectionMode = false
                                    selectedIds = emptySet()
                                    onEditDetail(id)
                                }
                            },
                            enabled = selectedIds.size == 1,
                        ) {
                            Icon(iconEdit, tr("detail.list.action_edit"), tint = MiuixTheme.colorScheme.onSurface)
                        }
                        IconButton(
                            onClick = { showMergeConfirm = true },
                            enabled = selectedIds.size >= 2,
                        ) {
                            Icon(iconMoveBook, tr("detail.list.action_merge"), tint = MiuixTheme.colorScheme.onSurface)
                        }
                        IconButton(
                            onClick = {
                                val ids = selectedIds
                                scope.launch {
                                    val ok = detailRepository.linkDetails(ids, tr("detail.list.link_name"))
                                    onShowNotice(tr(if (ok) "detail.list.link_done" else "detail.list.link_failed"))
                                    if (ok) {
                                        selectionMode = false
                                        selectedIds = emptySet()
                                    }
                                }
                            },
                            enabled = selectedIds.size >= 2,
                        ) {
                            Icon(iconAccounting, tr("detail.list.action_link"), tint = MiuixTheme.colorScheme.onSurface)
                        }
                        IconButton(
                            onClick = {
                                val ids = selectedIds
                                scope.launch {
                                    val count = detailRepository.toggleReconciled(ids)
                                    onShowNotice(tr("detail.list.reconcile_done", count))
                                    selectionMode = false
                                    selectedIds = emptySet()
                                }
                            },
                        ) {
                            Icon(iconOk, tr("detail.list.action_reconcile"), tint = MiuixTheme.colorScheme.primary)
                        }
                        IconButton(
                            onClick = { showMoveBookSheet = true },
                        ) {
                            Icon(iconBook, tr("detail.list.action_move_book"), tint = MiuixTheme.colorScheme.onSurface)
                        }
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                        ) {
                            Icon(iconDelete, tr("detail.list.action_delete"), tint = MiuixTheme.colorScheme.error)
                        }
                    }
                }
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
                        bottom = 96.dp + navBarBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Date granularity segmented bar + arrows
                    if (drillTitle == null && fixedRange == null) {
                        item(key = "period_bar") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                IconButton(
                                    onClick = {
                                        anchorDate = if (viewMode == 0) anchorDate.minusMonths(1) else anchorDate.minusYears(1)
                                    },
                                ) {
                                    Icon(iconBack, tr("common.back"), tint = MiuixTheme.colorScheme.onSurface)
                                }
                                Box(Modifier.weight(1f)) {
                                    SegmentedTypeRow(
                                        tabs = listOf(
                                            tr("detail.list.mode_month"),
                                            tr("detail.list.mode_year"),
                                        ),
                                        selectedIndex = viewMode.coerceIn(0, 1),
                                        onSelect = { viewMode = it },
                                        insideCard = true,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        anchorDate = if (viewMode == 0) anchorDate.plusMonths(1) else anchorDate.plusYears(1)
                                    },
                                ) {
                                    Icon(iconChevronForward, tr("common.confirm"), tint = MiuixTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }

                    // Three-column summary card
                    item(key = "summary_card") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(horizontal = 8.dp, vertical = 14.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                SummaryCell(tr("detail.list.income_label"), Money.format(summary.incomeCents, baseCode, hidden = amountsHidden), incomeColor(), Modifier.weight(1f))
                                SummaryCell(tr("detail.list.expense_label"), Money.format(summary.expenseCents, baseCode, hidden = amountsHidden), expenseColor(), Modifier.weight(1f))
                                SummaryCell(tr("detail.list.balance_label"), Money.format(summary.balanceCents, baseCode, hidden = amountsHidden), MiuixTheme.colorScheme.onSurface, Modifier.weight(1f))
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item(key = "empty") {
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ColoredSymbolBadge(iconNotes, MiuixTheme.colorScheme.tertiaryContainer, 44, 22, 12, MiuixTheme.colorScheme.onTertiaryContainer)
                                    Text(tr("detail.list.empty_title"), style = MiuixTheme.textStyles.headline2)
                                    Text(tr("detail.list.empty_summary"), style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                }
                            }
                        }
                    } else if (viewMode == 0) {
                        // Monthly view: collapsible day cards matching yearly expandable group style
                        items(dayGroups.size, key = { "day_${dayGroups[it].date}" }) { idx ->
                            val group = dayGroups[idx]
                            val dayKey = "day_${group.date}"
                            val expanded = expandedGroups[dayKey] ?: true
                            val dayTitle = group.date.format(DateTimeFormatter.ofPattern("MM-dd EEEE", Locale.CHINA))
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                BasicComponent(
                                    modifier = Modifier.semantics {
                                        if (expanded) {
                                            collapse {
                                                expandedGroups[dayKey] = false
                                                true
                                            }
                                        } else {
                                            expand {
                                                expandedGroups[dayKey] = true
                                                true
                                            }
                                        }
                                    },
                                    title = dayTitle,
                                    summary = tr(
                                        "detail.list.day_summary",
                                        Money.format(group.incomeCents, baseCode, showSymbol = false, hidden = amountsHidden),
                                        Money.format(group.expenseCents, baseCode, showSymbol = false, hidden = amountsHidden),
                                    ),
                                    onClick = { expandedGroups[dayKey] = !expanded },
                                    endActions = {
                                        MiuixExpandArrow(
                                            expanded = expanded,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    },
                                )
                                MiuixExpandableContent(expanded = expanded) {
                                    group.items.forEachIndexed { _, d ->
                                        DetailListRow(
                                            detail = d,
                                            accountName = accountNames[d.accountId],
                                            currencyCode = currencies[d.currencyId]?.code ?: baseCode,
                                            amountsHidden = amountsHidden,
                                            dataDisplay = dataDisplay,
                                            selectionMode = selectionMode,
                                            selected = d.id in selectedIds,
                                            onClick = {
                                                if (selectionMode) {
                                                    selectedIds = if (d.id in selectedIds) selectedIds - d.id else selectedIds + d.id
                                                } else {
                                                    onEditDetail(d.id)
                                                }
                                            },
                                            onLongClick = {
                                                selectionMode = true
                                                selectedIds = selectedIds + d.id
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Year/All view: Miuix expandable groups (first expanded by default per §5.2)
                        items(periodGroups.size, key = { periodGroups[it].key }) { idx ->
                            val group = periodGroups[idx]
                            val expanded = expandedGroups[group.key] ?: (idx == 0)
                            val title = if (group.month != null) {
                                tr("detail.list.group_month_label", group.year, group.month)
                            } else {
                                tr("detail.list.year_title", group.year)
                            }
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                BasicComponent(
                                    modifier = Modifier.semantics {
                                        if (expanded) collapse { expandedGroups[group.key] = false; true }
                                        else expand { expandedGroups[group.key] = true; true }
                                    },
                                    title = title,
                                    summary = tr(
                                        "detail.list.day_summary",
                                        Money.format(group.incomeCents, baseCode, showSymbol = false, hidden = amountsHidden),
                                        Money.format(group.expenseCents, baseCode, showSymbol = false, hidden = amountsHidden),
                                    ),
                                    onClick = { expandedGroups[group.key] = !expanded },
                                    endActions = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = Money.format(group.balanceCents, baseCode, hidden = amountsHidden),
                                                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            MiuixExpandArrow(
                                                expanded = expanded,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        }
                                    },
                                )
                                MiuixExpandableContent(expanded = expanded) {
                                    group.items.forEachIndexed { i, d ->
                                        DetailListRow(
                                            detail = d,
                                            accountName = accountNames[d.accountId],
                                            currencyCode = currencies[d.currencyId]?.code ?: baseCode,
                                            amountsHidden = amountsHidden,
                                            dataDisplay = dataDisplay,
                                            selectionMode = selectionMode,
                                            selected = d.id in selectedIds,
                                            onClick = {
                                                if (selectionMode) {
                                                    selectedIds = if (d.id in selectedIds) selectedIds - d.id else selectedIds + d.id
                                                } else {
                                                    onEditDetail(d.id)
                                                }
                                            },
                                            onLongClick = {
                                                selectionMode = true
                                                selectedIds = selectedIds + d.id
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

    DetailFilterSheet(
        show = showFilterSheet,
        initial = filterCriteria,
        accounts = accounts,
        smallCategories = smallCategories,
        tags = tags,
        shops = shops,
        onApply = { filterCriteria = it },
        onDismiss = { showFilterSheet = false },
    )

    BookPickerSheet(
        show = showMoveBookSheet,
        books = books,
        currentBookId = currentBook?.id ?: 1L,
        title = tr("detail.list.move_book_title"),
        onSelect = { target ->
            val ids = selectedIds
            scope.launch {
                detailRepository.moveDetailsToBook(ids, target.id)
                selectionMode = false
                selectedIds = emptySet()
                onShowNotice(tr("common.moved"))
            }
        },
        onDismiss = { showMoveBookSheet = false },
    )

    AppConfirmDialog(
        show = showDeleteConfirm,
        title = tr("detail.list.delete_confirm_title"),
        summary = tr("detail.list.delete_confirm_message", selectedIds.size),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            showDeleteConfirm = false
            val ids = selectedIds
            scope.launch {
                detailRepository.softDeleteDetails(ids)
                selectionMode = false
                selectedIds = emptySet()
                onShowNotice(tr("common.deleted_count", ids.size))
            }
        },
        onDismissRequest = { showDeleteConfirm = false },
    )

    AppConfirmDialog(
        show = showMergeConfirm,
        title = tr("detail.list.merge_confirm_title"),
        summary = tr("detail.list.merge_confirm_message", (selectedIds.size - 1).coerceAtLeast(0)),
        confirmText = tr("detail.list.action_merge"),
        onConfirm = {
            showMergeConfirm = false
            val ids = selectedIds
            scope.launch {
                val ok = detailRepository.mergeDetails(ids)
                onShowNotice(tr(if (ok) "detail.list.merge_done" else "detail.list.merge_incompatible"))
                if (ok) {
                    selectionMode = false
                    selectedIds = emptySet()
                }
            }
        },
        onDismissRequest = { showMergeConfirm = false },
    )
}

@Composable
private fun SummaryCell(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        Text(value, style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun DetailListRow(
    detail: DetailEntity,
    accountName: String?,
    currencyCode: String,
    amountsHidden: Boolean,
    dataDisplay: DataDisplayConfig = DataDisplayConfig(),
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val style = dataDisplay.detailStyle
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val isExpense = detail.detailType == 0
    val isIncome = detail.detailType == 1
    // Mirrors Xiaoxing TypeIconUtil.i() & DetailEntity.q():
    // Only bx == 0 && isNotInclude == 0 uses vivid category/amount colors; otherwise muted neutral gray.
    val isMuted = detail.bx != 0 || detail.isNotInclude != 0
    val amountColor = when {
        isMuted -> MiuixTheme.colorScheme.onSurfaceVariantSummary
        isExpense -> expenseColor()
        isIncome -> incomeColor()
        else -> MiuixTheme.colorScheme.onSurface
    }
    val baseTitle = detail.smallTypeName?.takeIf { it.isNotBlank() }
        ?: detail.bigTypeName?.takeIf { it.isNotBlank() }
        ?: when (detail.detailType) {
            0 -> tr("detail.type.expense")
            1 -> tr("detail.type.income")
            2 -> tr("detail.type.transfer")
            3 -> tr("detail.type.borrow")
            else -> tr("detail.type.system")
        }
    val title = if (style.showBigCategory && !detail.bigTypeName.isNullOrBlank() && detail.bigTypeName != baseTitle) {
        "${detail.bigTypeName} - $baseTitle"
    } else {
        baseTitle
    }
    val remarkText = detail.remark?.takeIf { style.showRemark && it.isNotBlank() }
    val subParts = buildList {
        if (style.showAccount && !accountName.isNullOrBlank()) add(accountName)
        if (style.showTag && !detail.tagName.isNullOrBlank()) add(detail.tagName)
        if (style.showShop && !detail.shopName.isNullOrBlank()) add(detail.shopName)
        if (dataDisplay.showRecordTime && detail.timeMs > 0L) add(timeFmt.format(Date(detail.timeMs)))
    }
    val badgeColor = when (detail.detailType) {
        0 -> SettingsAccents.Red
        1 -> SettingsAccents.Green
        2 -> SettingsAccents.Blue
        3 -> SettingsAccents.Orange
        else -> SettingsAccents.Gray
    }
    val sign = when {
        isExpense -> "-"
        isIncome -> "+"
        else -> ""
    }
    val hasRefund = detail.detailType in 0..1 && detail.refundAmountCents > 0L
    val showRefundPill = isExpense && hasRefund
    val hasPreferential = isExpense && detail.preferentialAmountCents > 0L
    val netCents = if (hasRefund) {
        (abs(detail.amountCents) - detail.refundAmountCents).coerceAtLeast(0L)
    } else {
        abs(detail.amountCents)
    }
    val rawCents = abs(detail.amountCents) + if (hasPreferential) detail.preferentialAmountCents else 0L
    val showRawStrikethrough = !amountsHidden && (hasPreferential || hasRefund) && rawCents > netCents
    val amtText = if (amountsHidden) {
        Money.MASKED
    } else {
        sign + Money.format(
            netCents,
            currencyCode = currencyCode,
            grouping = style.useThousandSeparator,
        )
    }
    val rawAmtText = if (showRawStrikethrough) {
        Money.format(
            rawCents,
            currencyCode = currencyCode,
            showSymbol = false,
            grouping = style.useThousandSeparator,
        )
    } else {
        null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        BasicComponent(
            title = title,
            summary = subParts.joinToString(if (style.remarkSingleLine) "\n" else " · ").takeIf { it.isNotBlank() },
            startAction = {
                if (selectionMode) {
                    Checkbox(
                        state = ToggleableState(selected),
                        onClick = onClick,
                    )
                } else {
                    ColoredSymbolBadge(
                        icon = CategoryIcons.resolve(null, detail.smallTypeName, detail.bigTypeName, detail.detailType),
                        color = if (isMuted) MiuixTheme.colorScheme.surfaceContainerHigh else badgeColor,
                        tint = if (isMuted) MiuixTheme.colorScheme.onSurfaceVariantSummary else androidx.compose.ui.graphics.Color.White,
                        sizeDp = 34,
                        iconSizeDp = 18,
                        cornerDp = 10,
                    )
                }
            },
            endActions = {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (rawAmtText != null) {
                            Text(
                                text = rawAmtText,
                                style = MiuixTheme.textStyles.footnote1.copy(
                                    textDecoration = TextDecoration.LineThrough,
                                ),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = amtText,
                            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                            color = amountColor,
                            maxLines = 1,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (hasPreferential) {
                            DetailMetaPill(
                                text = tr(
                                    "detail.list.pill_discount",
                                    Money.format(detail.preferentialAmountCents, currencyCode, showSymbol = false, hidden = amountsHidden),
                                ),
                                color = incomeColor(),
                            )
                        }
                        if (showRefundPill) {
                            DetailMetaPill(
                                text = tr(
                                    "detail.list.pill_refunded",
                                    Money.format(detail.refundAmountCents, currencyCode, showSymbol = false, hidden = amountsHidden),
                                ),
                                color = incomeColor(),
                            )
                        }
                        if (detail.bx == 1 || detail.bx == 2) {
                            ReimbursementStatusBadge(bx = detail.bx)
                        }
                        if (detail.isNotInclude != 0 || detail.isReimbursement != 0) {
                            val includeText = when {
                                detail.isNotInclude != 0 && detail.isReimbursement != 0 ->
                                    tr("detail.list.pill_not_include_budget")
                                detail.isNotInclude != 0 -> tr("detail.list.pill_not_include")
                                else -> tr("detail.list.pill_not_budget")
                            }
                            DetailMetaPill(
                                text = includeText,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            },
            bottomAction = remarkText?.let { remark ->
                {
                    Text(
                        text = remark,
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = if (style.remarkSingleLine) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 42.dp),
                    )
                }
            },
        )
    }
}

@Composable
private fun DetailMetaPill(
    text: String,
    color: androidx.compose.ui.graphics.Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Medium),
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
internal fun ReimbursementStatusBadge(bx: Int) {
    val isPending = bx == 1
    val accent = if (isPending) SettingsAccents.Orange else SettingsAccents.Green
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.14f))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(
            text = tr(if (isPending) "reimburse.tab_pending" else "reimburse.tab_completed"),
            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Medium),
            color = accent,
            maxLines = 1,
        )
    }
}
