package com.kelsuita.starroad.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.BudgetGroupEntity
import com.kelsuita.starroad.data.db.BudgetItemEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.repo.BudgetRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.BudgetEngine
import com.kelsuita.starroad.domain.BudgetFilterSpec
import com.kelsuita.starroad.domain.BudgetProgress
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.sync.ChinaHolidayService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun BudgetListPage(
    currentBook: BookEntity?,
    budgets: List<BudgetProgress>,
    budgetGroups: List<BudgetGroupEntity> = emptyList(),
    currencies: Map<Int, CurrencyEntity>,
    monthStart: Int,
    weekStart: Int,
    amountsHidden: Boolean,
    budgetRepository: BudgetRepository,
    onBack: () -> Unit,
    onCreateBudget: (detailType: Int) -> Unit,
    onEditBudget: (Long) -> Unit,
    onDrillDownBudget: (BudgetProgress) -> Unit,
    onShowNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val isScrolled by remember(listState, scrollBehavior) {
        derivedStateOf { listState.canScrollBackward || scrollBehavior.state.overscrollOffset < -1f }
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 expense, 1 income, 2 balance
    var showTransferSheet by remember { mutableStateOf(false) }
    var showGroupsSheet by remember { mutableStateOf(false) }
    val groupNameState = rememberTextFieldState()
    var editingGroup by remember { mutableStateOf<BudgetGroupEntity?>(null) }
    val expandedGroups = remember { mutableStateMapOf<Long, Boolean>() }
    val groupMap = remember(budgetGroups) { budgetGroups.associateBy { it.id } }
    val useCustomGroups = budgetGroups.isNotEmpty()

    LaunchedEffect(Unit) {
        try {
            budgetRepository.runDueCarryOvers(monthStart, weekStart)
        } catch (_: Exception) {
        }
    }

    val baseCode = currencies[currentBook?.currencyId ?: 0]?.code ?: "CNY"
    val filtered = remember(budgets, selectedTab) {
        budgets.filter { it.item.detailType == selectedTab }
    }
    val grouped: List<Pair<Long, List<BudgetProgress>>> = remember(filtered, budgetGroups, useCustomGroups) {
        if (useCustomGroups) {
            val byGroup = filtered.groupBy { bp -> if (bp.item.groupId in groupMap) bp.item.groupId else 0L }
            buildList {
                budgetGroups.forEach { g ->
                    byGroup[g.id]?.takeIf { it.isNotEmpty() }?.let { add(g.id to it) }
                }
                byGroup[0L]?.takeIf { it.isNotEmpty() }?.let { add(0L to it) }
            }
        } else {
            // group keys: 0 month, 1 year, 2 week, 3 custom once
            filtered.groupBy { (if (it.item.isRepeat == 0) 3 else it.item.type).toLong() }
                .entries
                .sortedBy { it.key }
                .map { it.key to it.value }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("budget.title"),
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = isScrolled,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                },
                actions = {
                    TopBarIconButton(
                        onClick = {
                            editingGroup = null
                            groupNameState.setTextAndPlaceCursorAtEnd("")
                            showGroupsSheet = true
                        },
                        icon = iconListView,
                        contentDescription = tr("budget.group_manage"),
                    )
                    if (filtered.size >= 2) {
                        TopBarIconButton(
                            onClick = { showTransferSheet = true },
                            icon = iconRefresh,
                            contentDescription = tr("budget.transfer"),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onCreateBudget(selectedTab) },
                modifier = Modifier.fabSafePadding(),
            ) {
                Icon(iconAdd, tr("budget.create"), tint = MiuixTheme.colorScheme.onPrimary)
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
                        bottom = pageBottomPadding(innerPadding, 96.dp),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "budget_tabs") {
                        SegmentedTypeRow(
                            tabs = listOf(
                                tr("budget.tab_expense"),
                                tr("budget.tab_income"),
                                tr("budget.tab_balance"),
                            ),
                            selectedIndex = selectedTab,
                            onSelect = { selectedTab = it },
                        )
                    }

                    if (grouped.isEmpty()) {
                        item(key = "budget_empty") {
                            Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ColoredSymbolBadge(
                                        icon = iconChart,
                                        color = MiuixTheme.colorScheme.tertiaryContainer,
                                        tint = MiuixTheme.colorScheme.onTertiaryContainer,
                                        sizeDp = 44,
                                        iconSizeDp = 24,
                                        cornerDp = 12,
                                    )
                                    Text(
                                        tr("budget.empty_title"),
                                        style = MiuixTheme.textStyles.headline2,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        tr("budget.empty_summary"),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    } else {
                        items(grouped, key = { "${selectedTab}_${useCustomGroups}_${it.first}" }) { (groupKey, items) ->
                            val expanded = expandedGroups[groupKey] ?: true
                            val groupTitle = if (useCustomGroups) {
                                groupMap[groupKey]?.name ?: tr("budget.group_ungrouped")
                            } else {
                                when (groupKey.toInt()) {
                                    0 -> tr("budget.group_month")
                                    1 -> tr("budget.group_year")
                                    2 -> tr("budget.group_week")
                                    else -> tr("budget.group_custom")
                                }
                            }
                            val showBudgetDividers = LocalDividerConfig.current.showBudget
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                                showDividers = showBudgetDividers,
                            ) {
                                BasicComponent(
                                    title = groupTitle,
                                    onClick = { expandedGroups[groupKey] = !expanded },
                                    endActions = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                tr("budget.group_count", items.size),
                                                style = MiuixTheme.textStyles.body2,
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
                                MiuixExpandableContent(expanded = expanded, showDividers = showBudgetDividers) {
                                    items.forEachIndexed { idx, bp ->
                                        BudgetProgressRow(
                                            progress = bp,
                                            baseCode = baseCode,
                                            amountsHidden = amountsHidden,
                                            onClick = { onDrillDownBudget(bp) },
                                            onEdit = { onEditBudget(bp.item.id) },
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

    BudgetTransferSheet(
        show = showTransferSheet,
        budgets = filtered.map { it.item },
        baseCode = baseCode,
        onConfirm = { fromId, toId, cents ->
            showTransferSheet = false
            scope.launch {
                val ok = budgetRepository.transferBudget(fromId, toId, cents, monthStart, weekStart)
                onShowNotice(tr(if (ok) "budget.transfer_done" else "budget.transfer_failed"))
            }
        },
        onDismiss = { showTransferSheet = false },
    )

    AppBottomSheet(
        show = showGroupsSheet,
        title = tr("budget.group_manage"),
        progressiveBlur = false,
        onDismissRequest = { showGroupsSheet = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.68f)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetTextField(
                state = groupNameState,
                label = if (editingGroup == null) tr("budget.group_new_name") else tr("budget.group_rename"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    val clean = groupNameState.text.toString().trim()
                    val bId = currentBook?.id ?: 1L
                    if (clean.isEmpty()) return@Button
                    scope.launch {
                        budgetRepository.saveGroup(bId, clean, editingGroup)
                        editingGroup = null
                        groupNameState.setTextAndPlaceCursorAtEnd("")
                        onShowNotice(tr("common.saved"))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(tr(if (editingGroup == null) "common.add" else "common.save"), color = MiuixTheme.colorScheme.onPrimary)
            }
            LazyColumn(
                overscrollEffect = null,
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).overScrollVertical(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(budgetGroups, key = { it.id }) { grp ->
                    SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                        BasicComponent(
                            title = grp.name,
                            endActions = {
                                IconButton(onClick = {
                                    scope.launch {
                                        budgetRepository.deleteGroup(grp.id)
                                        if (editingGroup?.id == grp.id) editingGroup = null
                                        onShowNotice(tr("common.deleted"))
                                    }
                                }) {
                                    Icon(iconDelete, tr("common.delete"), tint = MiuixTheme.colorScheme.error)
                                }
                            },
                            onClick = {
                                editingGroup = grp
                                groupNameState.setTextAndPlaceCursorAtEnd(grp.name)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BudgetProgressRow(
    progress: BudgetProgress,
    baseCode: String,
    amountsHidden: Boolean,
    onClick: () -> Unit,
    onEdit: (() -> Unit)? = null,
) {
    val barColor = when {
        progress.isOverspent -> MiuixTheme.colorScheme.error
        progress.progress >= 0.85f -> SettingsAccents.Orange
        else -> MiuixTheme.colorScheme.primary
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                val customIconBmp = rememberPrivateImageBitmap("budget_icons", progress.item.icon)
                if (customIconBmp != null) {
                    Image(
                        bitmap = customIconBmp,
                        contentDescription = progress.item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(22.dp)
                            .squircleClip(6.dp),
                    )
                }
                Text(
                    text = progress.item.name,
                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (progress.item.isDefault != 0) {
                    BudgetTagChip(tr("budget.badge_default"), MiuixTheme.colorScheme.tertiaryContainer, MiuixTheme.colorScheme.onTertiaryContainer)
                }
                if (progress.item.isCarryOver != 0) {
                    BudgetTagChip(tr("budget.badge_carry"), MiuixTheme.colorScheme.secondaryContainer, MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
                val dayFilter = if (progress.item.isRepeat != 0) BudgetEngine.dayFilterOf(progress.item.type) else BudgetEngine.DAY_FILTER_ALL
                if (dayFilter == BudgetEngine.DAY_FILTER_WORKDAY) {
                    BudgetTagChip(
                        tr(if (progress.isActiveToday) "budget.period_workday" else "budget.inactive_workday"),
                        MiuixTheme.colorScheme.secondaryContainer,
                        MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                } else if (dayFilter == BudgetEngine.DAY_FILTER_HOLIDAY) {
                    BudgetTagChip(
                        tr(if (progress.isActiveToday) "budget.period_holiday" else "budget.inactive_holiday"),
                        MiuixTheme.colorScheme.secondaryContainer,
                        MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (progress.isOverspent) {
                        tr("budget.overspent", Money.format(-progress.remainingCents, baseCode, hidden = amountsHidden))
                    } else {
                        tr("budget.remaining", Money.format(progress.remainingCents, baseCode, hidden = amountsHidden))
                    },
                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                    color = if (progress.isOverspent) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurface,
                )
                if (onEdit != null) {
                    IconButton(onClick = onEdit) {
                        Icon(iconEdit, tr("common.edit"), tint = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                }
            }
        }

        val trackColor = MiuixTheme.colorScheme.surfaceContainerHigh
        val dotColor = MiuixTheme.colorScheme.onSurfaceVariantActions
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp),
        ) {
            val barHeight = 6.dp.toPx()
            val barTop = (size.height - barHeight) / 2f
            val corner = CornerRadius(barHeight / 2f, barHeight / 2f)
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, barTop),
                size = Size(size.width, barHeight),
                cornerRadius = corner,
            )
            val filled = progress.progress.coerceIn(0f, 1f)
            if (filled > 0f) {
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(0f, barTop),
                    size = Size(size.width * filled, barHeight),
                    cornerRadius = corner,
                )
            }
            // Ideal-progress marker: where usage would sit if spent evenly across the period.
            val dotRadius = 4.dp.toPx()
            val idealX = (size.width * progress.timeProgress.coerceIn(0f, 1f))
                .coerceIn(dotRadius, (size.width - dotRadius).coerceAtLeast(dotRadius))
            drawCircle(
                color = dotColor,
                radius = dotRadius,
                center = Offset(idealX, size.height / 2f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                tr(
                    "budget.used_of_available",
                    Money.format(progress.usedCents, baseCode, hidden = amountsHidden),
                    Money.format(progress.availableCents, baseCode, hidden = amountsHidden),
                ),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                tr("budget.daily_available", Money.format(progress.dailyAvailableCents, baseCode, hidden = amountsHidden)),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun BudgetTagChip(label: String, bg: Color, fg: Color) {
    Text(
        text = label,
        style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Medium),
        color = fg,
        modifier = Modifier
            .squircleClip(6.dp)
            .background(bg)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

@Composable
private fun BudgetTransferSheet(
    show: Boolean,
    budgets: List<BudgetItemEntity>,
    baseCode: String,
    onConfirm: (fromId: Long, toId: Long, amountCents: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var fromId by remember { mutableLongStateOf(0L) }
    var toId by remember { mutableLongStateOf(0L) }
    val amountInput = rememberTextFieldState()

    LaunchedEffect(show) {
        if (show && budgets.size >= 2) {
            fromId = budgets[0].id
            toId = budgets[1].id
            amountInput.setTextAndPlaceCursorAtEnd("")
        }
    }

    AppBottomSheet(
        show = show,
        title = tr("budget.transfer"),
        onDismissRequest = onDismiss,
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = sheetPadding.calculateTopPadding() + 8.dp, bottom = sheetPadding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(tr("budget.transfer_from"), style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                budgets.forEach { b ->
                    ActionCapsule(label = b.name, selected = fromId == b.id, onClick = { fromId = b.id })
                }
            }
            Text(tr("budget.transfer_to"), style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                budgets.forEach { b ->
                    ActionCapsule(label = b.name, selected = toId == b.id, onClick = { toId = b.id })
                }
            }
            SheetTextField(
                state = amountInput,
                label = tr("budget.transfer_amount", baseCode),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    val cents = Money.yuanStringToCents(amountInput.text.toString()) ?: 0L
                    if (fromId > 0L && toId > 0L && fromId != toId && cents > 0L) {
                        onConfirm(fromId, toId, cents)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(tr("common.confirm"), color = MiuixTheme.colorScheme.onPrimary)
            }
        }
    }
}

private data class BudgetEditFormSnapshot(
    val name: String,
    val amount: String,
    val detailType: Int,
    val isRepeat: Boolean,
    val periodType: Int,
    val startDateMs: Long,
    val endDateMs: Long,
    val isCarryOver: Boolean,
    val isDefault: Boolean,
    val showHome: Boolean,
    val selectedGroupId: Long,
    val selectedSmallIds: Set<Long>,
    val selectedAccountIds: Set<Long>,
    val selectedTagIds: Set<Long>,
    val selectedShopIds: Set<Long>,
)

@Composable
internal fun BudgetEditPage(
    budgetId: Long?,
    initialDetailType: Int,
    currentBook: BookEntity?,
    budgets: List<BudgetProgress>,
    budgetGroups: List<BudgetGroupEntity> = emptyList(),
    smallCategories: List<CategorySmallEntity>,
    accounts: List<AccountEntity>,
    tags: List<TagEntity>,
    shops: List<ShopEntity>,
    monthStart: Int,
    weekStart: Int,
    budgetRepository: BudgetRepository,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()
    val dayFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }

    val existing = remember(budgetId, budgets) { budgetId?.let { id -> budgets.firstOrNull { it.item.id == id } } }
    val nameState = rememberTextFieldState(existing?.item?.name.orEmpty())
    val amountState = rememberTextFieldState(
        existing?.let { Money.format(it.item.amountCents, showSymbol = false, grouping = false) }.orEmpty(),
    )
    var detailType by remember { mutableIntStateOf(existing?.item?.detailType ?: initialDetailType.coerceIn(0, 2)) }
    var isRepeat by remember { mutableStateOf((existing?.item?.isRepeat ?: 1) != 0) }
    var periodType by remember { mutableIntStateOf(existing?.item?.type ?: BudgetEngine.TYPE_MONTH) }
    var startDateMs by remember { mutableLongStateOf(existing?.item?.startDateMs?.takeIf { it > 0L } ?: System.currentTimeMillis()) }
    var endDateMs by remember { mutableLongStateOf(existing?.item?.endDateMs?.takeIf { it > 0L } ?: (System.currentTimeMillis() + 30L * 86_400_000L)) }
    var isCarryOver by remember { mutableStateOf((existing?.item?.isCarryOver ?: 0) != 0) }
    var isDefault by remember { mutableStateOf((existing?.item?.isDefault ?: 0) != 0) }
    var showHome by remember { mutableStateOf((existing?.item?.showHome ?: 1) != 0) }
    var selectedGroupId by remember(existing?.item?.groupId) { mutableLongStateOf(existing?.item?.groupId ?: 0L) }

    var selectedSmallIds by remember { mutableStateOf(existing?.filters?.smallCategoryIds ?: emptySet()) }
    var selectedAccountIds by remember { mutableStateOf(existing?.filters?.accountIds ?: emptySet()) }
    var selectedTagIds by remember { mutableStateOf(existing?.filters?.tagIds ?: emptySet()) }
    var selectedShopIds by remember { mutableStateOf(existing?.filters?.shopIds ?: emptySet()) }
    var savingBudget by remember { mutableStateOf(false) }

    LaunchedEffect(detailType) {
        if (detailType == BudgetEngine.DETAIL_EXPENSE || detailType == BudgetEngine.DETAIL_INCOME) {
            val validForType = smallCategories
                .filter { it.isDeleted == 0 && it.detailType == detailType }
                .map { it.id }
                .toSet()
            val kept = selectedSmallIds.filterTo(HashSet()) { it in validForType }
            if (kept != selectedSmallIds) selectedSmallIds = kept
        }
    }

    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var filterSheetKind by remember { mutableStateOf<String?>(null) }

    fun formSnapshot() = BudgetEditFormSnapshot(
        name = nameState.text.toString(),
        amount = amountState.text.toString(),
        detailType = detailType,
        isRepeat = isRepeat,
        periodType = periodType,
        startDateMs = startDateMs,
        endDateMs = endDateMs,
        isCarryOver = isCarryOver,
        isDefault = isDefault,
        showHome = showHome,
        selectedGroupId = selectedGroupId,
        selectedSmallIds = selectedSmallIds,
        selectedAccountIds = selectedAccountIds,
        selectedTagIds = selectedTagIds,
        selectedShopIds = selectedShopIds,
    )
    val initialFormSnapshot = remember(budgetId) { formSnapshot() }
    val hasUnsavedChanges = formSnapshot() != initialFormSnapshot
    val requestExit = rememberUnsavedChangesExitGuard(hasUnsavedChanges, onBack)

    fun submit() {
        if (savingBudget) return
        val name = nameState.text.toString().trim()
        val cents = Money.yuanStringToCents(amountState.text.toString())
        if (name.isEmpty()) {
            onShowNotice(tr("budget.error_name"))
            return
        }
        if (cents == null || cents <= 0L) {
            onShowNotice(tr("detail.error.invalid_amount"))
            return
        }
        val item = BudgetItemEntity(
            id = existing?.item?.id ?: 0L,
            bookId = existing?.item?.bookId ?: (currentBook?.id ?: 1L),
            groupId = selectedGroupId,
            name = name,
            icon = existing?.item?.icon,
            amountCents = cents,
            detailType = detailType,
            type = periodType,
            isRepeat = if (isRepeat) 1 else 0,
            startDateMs = if (isRepeat) 0L else startDateMs,
            endDateMs = if (isRepeat) 0L else maxOf(endDateMs, startDateMs + 86_400_000L),
            isCarryOver = if (isRepeat && isCarryOver) 1 else 0,
            nextCarryOverTimeMs = existing?.item?.nextCarryOverTimeMs ?: 0L,
            carryOverAmountCents = existing?.item?.carryOverAmountCents ?: 0L,
            transferAmountCents = existing?.item?.transferAmountCents ?: 0L,
            transferValidTimeMs = existing?.item?.transferValidTimeMs ?: 0L,
            isDefault = if (isDefault) 1 else 0,
            showHome = if (showHome) 1 else 0,
            isHide = 0,
            sortOrder = existing?.item?.sortOrder ?: 0L,
        )
        val filterSpec = BudgetFilterSpec(
            smallCategoryIds = selectedSmallIds,
            accountIds = selectedAccountIds,
            tagIds = selectedTagIds,
            shopIds = selectedShopIds,
        )
        savingBudget = true
        scope.launch {
            try {
                runCatching { budgetRepository.saveBudget(item, filterSpec, monthStart, weekStart) }
                    .onSuccess {
                        onShowNotice(tr("common.saved"))
                        onBack()
                    }
                    .onFailure { onShowNotice(it.message ?: tr("budget.save_failed")) }
            } finally {
                savingBudget = false
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr(if (existing == null) "budget.create" else "budget.edit"),
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = scrollController.isScrolled,
                scrollBehavior = scrollController.scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = requestExit, icon = iconBack, contentDescription = tr("common.back"))
                },
                actions = {
                    if (existing != null) {
                        TopBarIconButton(
                            onClick = { showDeleteConfirm = true },
                            icon = iconDelete,
                            contentDescription = tr("common.delete"),
                            tint = MiuixTheme.colorScheme.error,
                        )
                    }
                    TopBarIconButton(
                        onClick = ::submit,
                        icon = iconOk,
                        contentDescription = tr("common.save"),
                        tint = MiuixTheme.colorScheme.onSurface,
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
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection)
                        .verticalScroll(scrollController.scrollState, overscrollEffect = null)
                        .imePadding()
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            top = innerPadding.calculateTopPadding() + 8.dp,
                            bottom = pageBottomPadding(innerPadding, 32.dp),
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SegmentedTypeRow(
                        tabs = listOf(
                            tr("budget.tab_expense"),
                            tr("budget.tab_income"),
                            tr("budget.tab_balance"),
                        ),
                        selectedIndex = detailType,
                        onSelect = { detailType = it },
                    )

                    TextField(
                        state = nameState,
                        label = tr("budget.field_name"),
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextField(
                        state = amountState,
                        label = tr("budget.field_amount"),
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        if (budgetGroups.isNotEmpty()) {
                            val groupOptions = listOf(0L to tr("budget.group_ungrouped")) + budgetGroups.map { it.id to it.name }
                            AppDropdownPreference(
                                title = tr("budget.group_belongs"),
                                items = groupOptions.map { it.second },
                                selectedIndex = groupOptions.indexOfFirst { it.first == selectedGroupId }.coerceAtLeast(0),
                                onSelectedIndexChange = { idx ->
                                    selectedGroupId = groupOptions.getOrNull(idx)?.first ?: 0L
                                },
                            )
                        }
                        SwitchPreference(
                            title = tr("budget.field_repeat"),
                            summary = tr("budget.field_repeat_summary"),
                            checked = isRepeat,
                            onCheckedChange = { isRepeat = it },
                        )
                        MiuixExpandableContent(expanded = isRepeat) {
                            val currentBase = BudgetEngine.basePeriodOf(periodType)
                            val currentFilter = BudgetEngine.dayFilterOf(periodType)
                            val periodMenuIndex = when {
                                currentFilter == BudgetEngine.DAY_FILTER_WORKDAY -> 4
                                currentFilter == BudgetEngine.DAY_FILTER_HOLIDAY -> 5
                                currentBase == BudgetEngine.TYPE_YEAR -> 0
                                currentBase == BudgetEngine.TYPE_MONTH -> 1
                                currentBase == BudgetEngine.TYPE_WEEK -> 2
                                currentBase == BudgetEngine.TYPE_DAY -> 3
                                else -> 1
                            }
                            val periodLabels = listOf(
                                tr("budget.period_year"),
                                tr("budget.period_month"),
                                tr("budget.period_week"),
                                tr("budget.period_day"),
                                tr("budget.period_workday"),
                                tr("budget.period_holiday"),
                            )
                            AppDropdownPreference(
                                title = tr("budget.field_period"),
                                items = periodLabels,
                                selectedIndex = periodMenuIndex,
                                onSelectedIndexChange = { idx ->
                                    val baseForFilter = if (currentBase in 0..2) currentBase else BudgetEngine.TYPE_MONTH
                                    periodType = when (idx) {
                                        0 -> BudgetEngine.TYPE_YEAR
                                        1 -> BudgetEngine.TYPE_MONTH
                                        2 -> BudgetEngine.TYPE_WEEK
                                        3 -> BudgetEngine.TYPE_DAY
                                        4 -> BudgetEngine.encodePeriodType(baseForFilter, BudgetEngine.DAY_FILTER_WORKDAY)
                                        5 -> BudgetEngine.encodePeriodType(baseForFilter, BudgetEngine.DAY_FILTER_HOLIDAY)
                                        else -> BudgetEngine.TYPE_MONTH
                                    }
                                },
                            )
                            val isSpecialDayFilter = currentFilter != BudgetEngine.DAY_FILTER_ALL
                            MiuixExpandableContent(expanded = isSpecialDayFilter) {
                                val baseOptions = listOf(
                                    BudgetEngine.TYPE_MONTH to tr("budget.period_month"),
                                    BudgetEngine.TYPE_WEEK to tr("budget.period_week"),
                                    BudgetEngine.TYPE_YEAR to tr("budget.period_year"),
                                )
                                val baseIdx = baseOptions.indexOfFirst { it.first == currentBase }.coerceAtLeast(0)
                                AppDropdownPreference(
                                    title = tr("budget.field_base_period"),
                                    summary = tr(
                                        if (currentFilter == BudgetEngine.DAY_FILTER_WORKDAY) {
                                            "budget.field_workday_summary"
                                        } else {
                                            "budget.field_holiday_summary"
                                        },
                                    ),
                                    items = baseOptions.map { it.second },
                                    selectedIndex = baseIdx,
                                    onSelectedIndexChange = { idx ->
                                        val nextBase = baseOptions.getOrNull(idx)?.first ?: BudgetEngine.TYPE_MONTH
                                        periodType = BudgetEngine.encodePeriodType(nextBase, currentFilter)
                                    },
                                )
                                val ctx = androidx.compose.ui.platform.LocalContext.current
                                var syncingHoliday by remember { mutableStateOf(false) }
                                val lastSync = ChinaHolidayService.lastSyncMs(ctx)
                                BasicComponent(
                                    title = if (syncingHoliday) tr("cycle.holiday.syncing") else tr("cycle.holiday.sync"),
                                    summary = if (lastSync > 0L) {
                                        tr("cycle.holiday.last_sync", dayFmt.format(Date(lastSync)))
                                    } else {
                                        tr("cycle.holiday.auto_summary")
                                    },
                                    onClick = {
                                        if (syncingHoliday) return@BasicComponent
                                        syncingHoliday = true
                                        scope.launch {
                                            val res = ChinaHolidayService.syncIfNeeded(ctx, force = true)
                                            syncingHoliday = false
                                            if (res.errorMessage != null) {
                                                onShowNotice(tr("cycle.holiday.failed", res.errorMessage))
                                            } else {
                                                onShowNotice(
                                                    tr("cycle.holiday.updated", res.holidayCount, res.makeupWorkdayCount),
                                                )
                                            }
                                        }
                                    },
                                )
                            }
                            SwitchPreference(
                                title = tr("budget.field_carry_over"),
                                summary = tr("budget.field_carry_over_summary"),
                                checked = isCarryOver,
                                onCheckedChange = { isCarryOver = it },
                            )
                        }
                        MiuixExpandableContent(expanded = !isRepeat) {
                            BasicComponent(
                                title = tr("budget.field_start_date"),
                                endActions = { Text(dayFmt.format(Date(startDateMs)), color = MiuixTheme.colorScheme.onSurfaceVariantActions) },
                                onClick = { showStartPicker = true },
                            )
                            BasicComponent(
                                title = tr("budget.field_end_date"),
                                endActions = { Text(dayFmt.format(Date(endDateMs)), color = MiuixTheme.colorScheme.onSurfaceVariantActions) },
                                onClick = { showEndPicker = true },
                            )
                        }
                        SwitchPreference(
                            title = tr("budget.field_default"),
                            checked = isDefault,
                            onCheckedChange = { isDefault = it },
                        )
                        SwitchPreference(
                            title = tr("budget.field_show_home"),
                            checked = showHome,
                            onCheckedChange = { showHome = it },
                        )
                    }

                    CardSection(tr("budget.section_filters")) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            BasicComponent(
                                title = tr("chart.dim.small"),
                                endActions = {
                                    Text(filterCountLabel(selectedSmallIds.size), color = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                },
                                onClick = { filterSheetKind = BudgetEngine.KIND_SMALL_CATEGORY },
                            )
                            BasicComponent(
                                title = tr("chart.dim.account"),
                                endActions = {
                                    Text(filterCountLabel(selectedAccountIds.size), color = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                },
                                onClick = { filterSheetKind = BudgetEngine.KIND_ACCOUNT },
                            )
                            BasicComponent(
                                title = tr("chart.dim.tag"),
                                endActions = {
                                    Text(filterCountLabel(selectedTagIds.size), color = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                },
                                onClick = { filterSheetKind = BudgetEngine.KIND_TAG },
                            )
                            BasicComponent(
                                title = tr("chart.dim.shop"),
                                endActions = {
                                    Text(filterCountLabel(selectedShopIds.size), color = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                },
                                onClick = { filterSheetKind = BudgetEngine.KIND_SHOP },
                            )
                        }
                    }

                    Button(
                        onClick = ::submit,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                    }
                }
            }
        }
    }

    val sheetKind = filterSheetKind
    var lastFilterKind by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(sheetKind) {
        if (sheetKind != null) lastFilterKind = sheetKind
    }
    val activeKind = sheetKind ?: lastFilterKind
    val activeOptions = remember(activeKind, smallCategories, accounts, tags, shops, detailType, com.kelsuita.starroad.data.Languages.current) {
        when (activeKind) {
            BudgetEngine.KIND_SMALL_CATEGORY -> smallCategories
                .filter { it.isDeleted == 0 && (detailType == 2 || it.detailType == detailType) }
                .map { it.id to it.name }
            BudgetEngine.KIND_ACCOUNT -> accounts.filter { it.isDeleted == 0 }.map { it.id to it.name }
            BudgetEngine.KIND_TAG -> listOf(0L to tr("chart.bucket.no_tag")) + tags.filter { it.isDeleted == 0 }.map { it.id to it.name }
            BudgetEngine.KIND_SHOP -> shops.filter { it.isDeleted == 0 }.map { it.id to it.name }
            else -> emptyList()
        }
    }
    val activeSelected = when (activeKind) {
        BudgetEngine.KIND_SMALL_CATEGORY -> selectedSmallIds
        BudgetEngine.KIND_ACCOUNT -> selectedAccountIds
        BudgetEngine.KIND_TAG -> selectedTagIds
        BudgetEngine.KIND_SHOP -> selectedShopIds
        else -> emptySet()
    }
    AppBottomSheet(
        show = sheetKind != null,
        title = tr("budget.section_filters"),
        onDismissRequest = { filterSheetKind = null },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.65f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(top = sheetPadding.calculateTopPadding() + 8.dp, bottom = sheetPadding.calculateBottomPadding() + 16.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp), insideMargin = PaddingValues(0.dp)) {
                activeOptions.forEach { (id, label) ->
                    val checked = id in activeSelected
                    top.yukonga.miuix.kmp.preference.CheckboxPreference(
                        title = label,
                        checked = checked,
                        onCheckedChange = {
                            val next = if (checked) activeSelected - id else activeSelected + id
                            when (activeKind) {
                                BudgetEngine.KIND_SMALL_CATEGORY -> selectedSmallIds = next
                                BudgetEngine.KIND_ACCOUNT -> selectedAccountIds = next
                                BudgetEngine.KIND_TAG -> selectedTagIds = next
                                BudgetEngine.KIND_SHOP -> selectedShopIds = next
                            }
                        },
                    )
                }
            }
        }
    }

    DateTimePickerSheet(
        show = showStartPicker,
        initialTimeMs = startDateMs,
        onConfirm = { startDateMs = it },
        onDismiss = { showStartPicker = false },
    )
    DateTimePickerSheet(
        show = showEndPicker,
        initialTimeMs = endDateMs,
        onConfirm = { endDateMs = it },
        onDismiss = { showEndPicker = false },
    )
    AppConfirmDialog(
        show = showDeleteConfirm,
        title = tr("budget.delete_title"),
        summary = tr("budget.delete_summary"),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            showDeleteConfirm = false
            val id = existing?.item?.id ?: return@AppConfirmDialog
            scope.launch {
                budgetRepository.deleteBudget(id)
                onShowNotice(tr("common.deleted"))
                onBack()
            }
        },
        onDismissRequest = { showDeleteConfirm = false },
    )
}

private fun filterCountLabel(count: Int): String =
    if (count == 0) tr("budget.filter_all") else tr("budget.filter_count", count)
