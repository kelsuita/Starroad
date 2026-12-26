package com.kelsuita.starroad.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelsuita.starroad.InterceptBack
import com.kelsuita.starroad.data.DataDisplayConfig
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.DatePeriods
import com.kelsuita.starroad.domain.DetailFilterCriteria
import com.kelsuita.starroad.domain.DetailFilterEngine
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.PeriodRange
import java.io.File
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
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
    members: List<MemberEntity> = emptyList(),
    currencies: Map<Int, CurrencyEntity>,
    validLinkIds: Set<Long> = emptySet(),
    reconciledIds: Set<Long> = emptySet(),
    linkPriorityView: Boolean = false,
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
    onOpenLink: (Long, Long?) -> Unit = { _, _ -> },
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

    // Multi-select mode (aligned with Xiaoxing detail_batch_edit_layout; NO export button)
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showMoveBookSheet by remember { mutableStateOf(false) }
    var showMergeConfirm by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    val linkNameState = rememberTextFieldState()
    var showBatchEditSheet by remember { mutableStateOf(false) }

    // Expandable groups state for Year/All view (first group expanded by default)
    val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }

    InterceptBack(enabled = selectionMode) {
        selectionMode = false
        selectedIds = emptySet()
    }

    LaunchedEffect(viewMode, anchorDate) {
        if (selectionMode) {
            selectionMode = false
            selectedIds = emptySet()
        }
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
    val memberNames = remember(members) { members.associate { it.id to it.name } }
    val selectedSummary = remember(filtered, selectedIds) {
        if (selectedIds.isEmpty()) 0L
        else filtered.filter { it.id in selectedIds }.sumOf { d ->
            when (d.detailType) {
                0 -> -abs(d.amountCents)
                1 -> abs(d.amountCents)
                else -> d.amountCents
            }
        }
    }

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
        bottomBar = {
            if (selectionMode) {
                val allIds = filtered.map { it.id }.toSet()
                val allSelected = allIds.isNotEmpty() && selectedIds.size == allIds.size
                val hasSelection = selectedIds.isNotEmpty()
                Surface(
                    color = MiuixTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.clickable {
                                    selectedIds = if (allSelected) emptySet() else allIds
                                },
                            ) {
                                Checkbox(
                                    state = ToggleableState(allSelected),
                                    onClick = { selectedIds = if (allSelected) emptySet() else allIds },
                                )
                                Text(
                                    text = tr("common.select_all"),
                                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = tr("detail.list.selected_count", selectedIds.size),
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                if (hasSelection) {
                                    Text(
                                        text = Money.format(selectedSummary, baseCode, hidden = amountsHidden),
                                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (selectedSummary < 0L) expenseColor() else if (selectedSummary > 0L) incomeColor() else MiuixTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BatchActionButton(
                                icon = iconBook,
                                label = tr("detail.batch.short_migrate"),
                                enabled = hasSelection,
                                onClick = { showMoveBookSheet = true },
                                modifier = Modifier.weight(1f),
                            )
                            BatchActionButton(
                                icon = iconEdit,
                                label = tr("detail.batch.short_edit"),
                                enabled = hasSelection,
                                onClick = {
                                    if (selectedIds.size == 1) {
                                        val id = selectedIds.first()
                                        selectionMode = false
                                        selectedIds = emptySet()
                                        onEditDetail(id)
                                    } else {
                                        showBatchEditSheet = true
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            BatchActionButton(
                                icon = iconMoveBook,
                                label = tr("detail.batch.short_merge"),
                                enabled = selectedIds.size >= 2,
                                onClick = { showMergeConfirm = true },
                                modifier = Modifier.weight(1f),
                            )
                            BatchActionButton(
                                icon = iconLink,
                                label = tr("detail.batch.short_link"),
                                enabled = selectedIds.size >= 2,
                                onClick = {
                                    linkNameState.setTextAndPlaceCursorAtEnd(tr("detail.link.title"))
                                    showLinkDialog = true
                                },
                                modifier = Modifier.weight(1f),
                            )
                            BatchActionButton(
                                icon = iconOk,
                                label = tr("detail.batch.short_reconcile"),
                                enabled = hasSelection,
                                onClick = {
                                    val ids = selectedIds
                                    scope.launch {
                                        val count = detailRepository.toggleReconciled(ids)
                                        onShowNotice(tr("detail.list.reconcile_done", count))
                                        selectionMode = false
                                        selectedIds = emptySet()
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            BatchActionButton(
                                icon = iconDelete,
                                label = tr("detail.batch.short_delete"),
                                enabled = hasSelection,
                                tint = MiuixTheme.colorScheme.error,
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.weight(1f),
                            )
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
                        bottom = maxOf(innerPadding.calculateBottomPadding(), navBarBottomPadding()) + 96.dp,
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
                                            selectionMode = selectionMode,
                                            selected = d.id in selectedIds,
                                            onClick = {
                                                if (selectionMode) {
                                                    selectedIds = if (d.id in selectedIds) selectedIds - d.id else selectedIds + d.id
                                                } else if (linkPriorityView && isLinked) {
                                                    onOpenLink(d.linkId, d.id)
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
                                    group.items.forEachIndexed { _, d ->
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
                                            showDateInRow = true,
                                            selectionMode = selectionMode,
                                            selected = d.id in selectedIds,
                                            onClick = {
                                                if (selectionMode) {
                                                    selectedIds = if (d.id in selectedIds) selectedIds - d.id else selectedIds + d.id
                                                } else if (linkPriorityView && isLinked) {
                                                    onOpenLink(d.linkId, d.id)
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

    AppDialog(
        show = showLinkDialog,
        title = tr("detail.link.create_dialog_title"),
        summary = tr("detail.link.create_dialog_summary", selectedIds.size),
        onDismissRequest = { showLinkDialog = false },
    ) {
        SheetCard {
            SheetTextField(
                state = linkNameState,
                label = tr("detail.link.create_name_hint"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(12.dp))
        DialogActionRow(
            onDismiss = { showLinkDialog = false },
            onConfirm = {
                val ids = selectedIds
                val name = linkNameState.text.toString().trim().ifBlank { tr("detail.link.title") }
                showLinkDialog = false
                scope.launch {
                    val newLinkId = detailRepository.linkDetails(ids, name)
                    if (newLinkId != null) {
                        selectionMode = false
                        selectedIds = emptySet()
                        onShowNotice(tr("detail.list.link_done"))
                        onOpenLink(newLinkId, null)
                    } else {
                        onShowNotice(tr("detail.list.link_failed"))
                    }
                }
            },
        )
    }

    BatchEditSheet(
        show = showBatchEditSheet,
        count = selectedIds.size,
        accounts = accounts.filter { it.isDeleted == 0 },
        tags = tags.filter { it.isDeleted == 0 },
        shops = shops.filter { it.isDeleted == 0 },
        onApply = { accountId, tagId, clearTag, shopId, clearShop, remark, isNotInclude ->
            val ids = selectedIds
            showBatchEditSheet = false
            scope.launch {
                val n = detailRepository.batchUpdateDetails(
                    ids = ids,
                    accountId = accountId,
                    tagId = tagId,
                    clearTag = clearTag,
                    shopId = shopId,
                    clearShop = clearShop,
                    remark = remark,
                    isNotInclude = isNotInclude,
                )
                selectionMode = false
                selectedIds = emptySet()
                onShowNotice(tr("detail.batch.saved_count", n))
            }
        },
        onDismiss = { showBatchEditSheet = false },
    )
}

@Composable
private fun BatchActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    tint: Color = MiuixTheme.colorScheme.onSurface,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val effectiveTint = if (enabled) tint else MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.4f)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = effectiveTint,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2,
            color = effectiveTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BatchEditSheet(
    show: Boolean,
    count: Int,
    accounts: List<AccountEntity>,
    tags: List<TagEntity>,
    shops: List<ShopEntity>,
    onApply: (
        accountId: Long?,
        tagId: Long?,
        clearTag: Boolean,
        shopId: Long?,
        clearShop: Boolean,
        remark: String?,
        isNotInclude: Int?,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    var pickedAccountIdx by remember(show) { mutableIntStateOf(0) } // 0 = no change
    var pickedTagIdx by remember(show) { mutableIntStateOf(0) } // 0 = no change, 1 = clear, 2+ = tag
    var pickedShopIdx by remember(show) { mutableIntStateOf(0) } // 0 = no change, 1 = clear, 2+ = shop
    var pickedIncludeIdx by remember(show) { mutableIntStateOf(0) } // 0 = keep, 1 = not include, 2 = include
    val remarkState = rememberTextFieldState()
    LaunchedEffect(show) {
        if (show) remarkState.setTextAndPlaceCursorAtEnd("")
    }

    val accountItems = remember(accounts) { listOf(tr("detail.batch.no_change")) + accounts.map { it.name } }
    val tagItems = remember(tags) { listOf(tr("detail.batch.no_change"), tr("detail.batch.clear")) + tags.map { it.name } }
    val shopItems = remember(shops) { listOf(tr("detail.batch.no_change"), tr("detail.batch.clear")) + shops.map { it.name } }
    val includeItems = listOf(
        tr("detail.batch.not_include_keep"),
        tr("detail.batch.not_include_yes"),
        tr("detail.batch.not_include_no"),
    )

    AppBottomSheet(
        show = show,
        title = tr("detail.batch.title", count),
        onDismissRequest = onDismiss,
    ) { p ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.75f)
                .verticalScroll(rememberScrollState())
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
                    title = tr("detail.create.account"),
                    items = accountItems,
                    selectedIndex = pickedAccountIdx.coerceIn(0, accountItems.lastIndex),
                    onSelectedIndexChange = { pickedAccountIdx = it },
                )
                AppDropdownPreference(
                    title = tr("detail.create.tag"),
                    items = tagItems,
                    selectedIndex = pickedTagIdx.coerceIn(0, tagItems.lastIndex),
                    onSelectedIndexChange = { pickedTagIdx = it },
                )
                AppDropdownPreference(
                    title = tr("detail.create.shop"),
                    items = shopItems,
                    selectedIndex = pickedShopIdx.coerceIn(0, shopItems.lastIndex),
                    onSelectedIndexChange = { pickedShopIdx = it },
                )
                AppDropdownPreference(
                    title = tr("detail.create.not_include"),
                    items = includeItems,
                    selectedIndex = pickedIncludeIdx.coerceIn(0, includeItems.lastIndex),
                    onSelectedIndexChange = { pickedIncludeIdx = it },
                )
            }
            SheetCard {
                SheetTextField(
                    state = remarkState,
                    label = tr("detail.batch.remark_hint"),
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Button(
                onClick = {
                    val accountId = if (pickedAccountIdx > 0) accounts.getOrNull(pickedAccountIdx - 1)?.id else null
                    val clearTag = pickedTagIdx == 1
                    val tagId = if (pickedTagIdx >= 2) tags.getOrNull(pickedTagIdx - 2)?.id else null
                    val clearShop = pickedShopIdx == 1
                    val shopId = if (pickedShopIdx >= 2) shops.getOrNull(pickedShopIdx - 2)?.id else null
                    val remark = remarkState.text.toString().takeIf { it.isNotBlank() }
                    val isNotInclude = when (pickedIncludeIdx) {
                        1 -> 1
                        2 -> 0
                        else -> null
                    }
                    onApply(accountId, tagId, clearTag, shopId, clearShop, remark, isNotInclude)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
            }
        }
    }
}

@Composable
private fun SummaryCell(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        Text(value, style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private val detailRowJson = Json { ignoreUnknownKeys = true }

private fun parseDetailMemberNames(raw: String?, memberNames: Map<Long, String>): List<String> {
    if (raw.isNullOrBlank() || memberNames.isEmpty()) return emptyList()
    return runCatching {
        val el = detailRowJson.parseToJsonElement(raw)
        val arr = when (el) {
            is JsonArray -> el
            is JsonObject -> el["data"] as? JsonArray
            else -> null
        } ?: return emptyList()
        arr.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val id = (obj["memberId"] as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null
            memberNames[id]?.takeIf { it.isNotBlank() }
        }.distinct()
    }.getOrDefault(emptyList())
}

private fun parseDetailImagePaths(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.split(",", "|", "\n")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .take(4)
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun DetailListRow(
    detail: DetailEntity,
    accountName: String?,
    account2Name: String? = null,
    accountRightText: String? = null,
    bookPrefix: String? = null,
    memberNames: Map<Long, String> = emptyMap(),
    currencyCode: String,
    amountsHidden: Boolean,
    dataDisplay: DataDisplayConfig = DataDisplayConfig(),
    isLinked: Boolean = false,
    showUnreconciledDot: Boolean = false,
    showDateInRow: Boolean = false,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val style = dataDisplay.detailStyle
    val timeFmt = remember(showDateInRow) {
        SimpleDateFormat(if (showDateInRow) "MM-dd HH:mm" else "HH:mm", Locale.getDefault())
    }
    val borrowFmt = remember { SimpleDateFormat("MM-dd", Locale.getDefault()) }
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
    val catTitle = if (style.showBigCategory && !detail.bigTypeName.isNullOrBlank() && detail.bigTypeName != baseTitle) {
        "${detail.bigTypeName} - $baseTitle"
    } else {
        baseTitle
    }
    val title = if (!bookPrefix.isNullOrBlank()) "[$bookPrefix] $catTitle" else catTitle
    val remarkText = detail.remark?.takeIf { style.showRemark && it.isNotBlank() }
    val resolvedMembers = remember(detail.memberAmount, memberNames, style.showMember) {
        if (style.showMember) parseDetailMemberNames(detail.memberAmount, memberNames) else emptyList()
    }
    val imagePaths = remember(detail.img) { parseDetailImagePaths(detail.img) }
    val tagList = remember(detail.tagName, style.showTag) {
        if (!style.showTag || detail.tagName.isNullOrBlank()) emptyList()
        else detail.tagName.split(",", "、").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    // Line 2 left: time · member · shop [· inline remark when !remarkSingleLine] (Xiaoxing tv_date)
    val leftMeta = buildList {
        if (dataDisplay.showRecordTime && detail.timeMs > 0L) add(timeFmt.format(Date(detail.timeMs)))
        if (resolvedMembers.isNotEmpty()) add(resolvedMembers.joinToString("、"))
        if (style.showShop && !detail.shopName.isNullOrBlank()) add(detail.shopName)
        if (!style.remarkSingleLine && remarkText != null) add(remarkText)
    }.joinToString(" · ")

    // Line 2 right: account name / transfer "A → B" / custom right label (Xiaoxing tv_account)
    val rightAccount = when {
        !style.showAccount -> null
        !accountRightText.isNullOrBlank() -> accountRightText
        detail.detailType == 2 && !accountName.isNullOrBlank() && !account2Name.isNullOrBlank() ->
            "$accountName → $account2Name"
        !accountName.isNullOrBlank() -> accountName
        else -> null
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

    val showCycleIcon = detail.source == 3
    val showImageMaskIcon = imagePaths.isNotEmpty() && !style.showImage
    val hasBorrowDue = detail.detailType == 3 && detail.borrowDateMs > 0L
    val hasMetaLabels = tagList.isNotEmpty() ||
        hasBorrowDue ||
        detail.bx == 1 ||
        detail.bx == 2 ||
        showRefundPill ||
        detail.isNotInclude != 0 ||
        detail.isReimbursement != 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        // Left icon / checkbox slot (matches Xiaoxing 36dp icon + 12dp gap)
        Box(
            modifier = Modifier.size(36.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (selectionMode) {
                Checkbox(
                    state = ToggleableState(selected),
                    onClick = onClick,
                )
            } else {
                ColoredSymbolBadge(
                    icon = CategoryIcons.resolve(null, detail.smallTypeName, detail.bigTypeName, detail.detailType),
                    color = if (isMuted) MiuixTheme.colorScheme.surfaceContainerHigh else badgeColor,
                    tint = if (isMuted) MiuixTheme.colorScheme.onSurfaceVariantSummary else Color.White,
                    sizeDp = 36,
                    iconSizeDp = 19,
                    cornerDp = 10,
                )
                if (showUnreconciledDot) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MiuixTheme.colorScheme.error),
                    )
                }
            }
        }

        Spacer(Modifier.width(12.dp))

        // Right content column (Lines 1..5 aligned with title start)
        Column(modifier = Modifier.weight(1f)) {
            // Line 1: Title + preferential pill + cycle/image/link icons + raw strikethrough + net amount
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (hasPreferential) {
                        DetailMetaPill(
                            text = tr(
                                "detail.list.pill_discount",
                                Money.format(detail.preferentialAmountCents, currencyCode, showSymbol = false, hidden = amountsHidden),
                            ),
                            color = incomeColor(),
                        )
                    }
                    if (showCycleIcon) {
                        Icon(
                            imageVector = iconCycle,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    if (showImageMaskIcon) {
                        Icon(
                            imageVector = iconImage,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    if (isLinked) {
                        Icon(
                            imageVector = iconLink,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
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
            }

            // Line 2: Left (time · member · shop [· remark]) + Right (account name)
            if (leftMeta.isNotEmpty() || !rightAccount.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = leftMeta,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (!rightAccount.isNullOrBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = rightAccount,
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Line 3: Dedicated remark line (only when remarkSingleLine == true)
            if (style.remarkSingleLine && remarkText != null) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = remarkText,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Line 4: Tags (#tag), borrow due date, reimburse, refund, not-include pills (Xiaoxing tv_tag / tv_bx / tv_refund / tv_include)
            if (hasMetaLabels) {
                Spacer(Modifier.height(5.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (hasBorrowDue) {
                        DetailMetaPill(
                            text = tr("detail.list.borrow_due", borrowFmt.format(Date(detail.borrowDateMs))),
                            color = SettingsAccents.Orange,
                        )
                    }
                    tagList.forEach { tag ->
                        DetailMetaPill(
                            text = "#$tag",
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                    if (detail.bx == 1 || detail.bx == 2) {
                        ReimbursementStatusBadge(bx = detail.bx)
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
                    if (detail.isNotInclude != 0 || detail.isReimbursement != 0) {
                        val includeText = when {
                            detail.isNotInclude != 0 && detail.isReimbursement != 0 ->
                                tr("detail.list.pill_not_include_budget")
                            detail.isNotInclude != 0 -> tr("detail.list.pill_not_include")
                            else -> tr("detail.list.pill_not_budget")
                        }
                        DetailMetaPill(
                            text = includeText,
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Line 5: Inline bill photo thumbnails (up to 4, async downsampled decode)
            if (style.showImage && imagePaths.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                DetailRowImageThumbnails(paths = imagePaths)
            }
        }
    }
}

@Composable
private fun DetailRowImageThumbnails(paths: List<String>) {
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        paths.take(4).forEach { rel ->
            val bitmap by produceState<ImageBitmap?>(initialValue = null, rel) {
                value = withContext(Dispatchers.IO) {
                    val file = if (rel.startsWith("/")) File(rel) else File(context.filesDir, rel)
                    if (!file.isFile) return@withContext null
                    runCatching {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(file.absolutePath, bounds)
                        var sample = 1
                        while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > 160) {
                            sample *= 2
                        }
                        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                        BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
                    }.getOrNull()
                }
            }
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = bitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = iconImage,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.5f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailMetaPill(
    text: String,
    color: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = 0.13f))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.footnote2.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
            ),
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
            .clip(RoundedCornerShape(5.dp))
            .background(accent.copy(alpha = 0.13f))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            text = tr(if (isPending) "reimburse.tab_pending" else "reimburse.tab_completed"),
            style = MiuixTheme.textStyles.footnote2.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = accent,
            maxLines = 1,
        )
    }
}
