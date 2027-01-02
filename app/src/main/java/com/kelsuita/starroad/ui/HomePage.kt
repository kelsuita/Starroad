package com.kelsuita.starroad.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.kelsuita.starroad.data.DataDisplayConfig
import com.kelsuita.starroad.data.HomeCustomConfig
import com.kelsuita.starroad.data.HomeModuleIds
import com.kelsuita.starroad.data.HomeQuickEntryIds
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.db.TemplateEntity
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.BudgetProgress
import com.kelsuita.starroad.domain.DatePeriods
import com.kelsuita.starroad.domain.DetailFilterEngine
import com.kelsuita.starroad.domain.HomeMetric
import com.kelsuita.starroad.domain.HomeSummaryCalculator
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.NetAssetsSummary
import com.kelsuita.starroad.domain.ReceivablePayableEngine
import com.kelsuita.starroad.domain.ReimbursementEngine
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.FabPosition
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.glassPress
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.glass.rememberGlassSearchBarAlpha
import top.yukonga.miuix.kmp.material.GlassCapsule
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.overScrollHorizontal
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomePage(
    currentBook: BookEntity?,
    books: List<BookEntity> = emptyList(),
    accounts: List<AccountEntity>,
    details: List<DetailEntity>,
    smallCategories: List<CategorySmallEntity> = emptyList(),
    members: List<MemberEntity> = emptyList(),
    tags: List<TagEntity> = emptyList(),
    shops: List<ShopEntity> = emptyList(),
    detailRepository: DetailRepository? = null,
    budgets: List<BudgetProgress> = emptyList(),
    templates: List<TemplateEntity> = emptyList(),
    currencies: Map<Int, CurrencyEntity>,
    validLinkIds: Set<Long> = emptySet(),
    reconciledIds: Set<Long> = emptySet(),
    linkPriorityView: Boolean = true,
    netAssets: NetAssetsSummary,
    monthStart: Int,
    weekStart: Int,
    recentCount: Int,
    amountsHidden: Boolean,
    fabPosition: Int = 0,
    fabLongPressAction: Int = -1,
    showBudgetFeature: Boolean = true,
    coverRelPath: String? = null,
    homeConfig: HomeCustomConfig = HomeCustomConfig(),
    dataDisplay: DataDisplayConfig = DataDisplayConfig(),
    hideSystemDetails: Boolean = true,
    onCoverClick: () -> Unit = {},
    onToggleAmountsHidden: () -> Unit,
    onOpenBookPicker: () -> Unit = {},
    onSelectBook: (BookEntity) -> Unit = {},
    searchExpanded: Boolean = false,
    onSearchExpandedChange: (Boolean) -> Unit = {},
    searchHistory: List<String> = emptyList(),
    onSaveSearchHistory: (List<String>) -> Unit = {},
    onOpenSearch: () -> Unit = { onSearchExpandedChange(true) },
    onOpenCalendar: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenDetailList: () -> Unit,
    onOpenReimbursement: () -> Unit = {},
    onOpenReceivablePayable: () -> Unit = {},
    onOpenDrafts: () -> Unit = {},
    onOpenAutoAccounting: () -> Unit = {},
    unreadDraftCount: Int = 0,
    onOpenShops: () -> Unit = {},
    onOpenBudgetList: () -> Unit = {},
    onOpenTemplateList: () -> Unit = {},
    onOpenCyclePlans: () -> Unit = {},
    onOpenChart: () -> Unit = {},
    onOpenRecycle: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onUseTemplate: (TemplateEntity) -> Unit = {},
    onUpdateFabLongPressAction: (Int) -> Unit = {},
    onUpdateQuickEntries: (List<String>) -> Unit = {},
    onEditDetail: (Long) -> Unit,
    onOpenLink: (Long, Long?) -> Unit = { _, _ -> },
    onShowNotice: (String) -> Unit = {},
    onBatchSelectionChange: (Boolean) -> Unit = {},
    onAddClick: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    // Official dual-backdrop structure: pageBackdrop records the whole Scaffold for sibling popups,
    // contentBackdrop records the scrollable body for the top bar so the bar never samples itself.
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val contentBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val isScrolled by remember(listState, scrollBehavior) {
        derivedStateOf { listState.canScrollBackward || scrollBehavior.state.overscrollOffset < -1f }
    }
    val baseCurrencyCode = currencies[currentBook?.currencyId ?: 0]?.code ?: "CNY"
    var nowMs by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(details.size) {
        nowMs = System.currentTimeMillis()
    }
    val homeLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(homeLifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                nowMs = System.currentTimeMillis()
            }
        }
        homeLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { homeLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var showTemplatePicker by remember { mutableStateOf(false) }
    var showFabLongPressChooser by remember { mutableStateOf(false) }
    var showAllQuickEntriesSheet by remember { mutableStateOf(false) }
    val bookPopupAnchor = rememberGlassPopupAnchor()
    val bookPillShape = GlassCapsule
    val bookPillInteraction = remember { MutableInteractionSource() }
    var showBookPopup by remember(blurActive) { mutableStateOf(false) }
    var showBookSheet by remember { mutableStateOf(false) }
    var pendingBookId by remember { mutableStateOf<Long?>(null) }
    val bookPickerScope = rememberCoroutineScope()
    val currentBookId = currentBook?.id ?: 0L
    val currentBookName = currentBook?.name ?: tr("common.default_book")
    val etaBookPickerEnabled = homeConfig.etaBookPicker
    val etaLargeTitleEnabled = etaBookPickerEnabled && homeConfig.etaLargeTitle
    val etaPillMaxTextWidth = if (etaLargeTitleEnabled) 128.dp else 180.dp
    LaunchedEffect(etaBookPickerEnabled) {
        if (!etaBookPickerEnabled) {
            showBookPopup = false
            showBookSheet = false
            pendingBookId = null
        }
    }
    val triggerBookPicker: () -> Unit = {
        if (etaBookPickerEnabled && books.isNotEmpty()) {
            if (books.size <= HOME_BOOK_POPUP_LIMIT) {
                showBookPopup = true
            } else {
                showBookSheet = true
            }
        }
    }
    val confirmBookPick: (BookEntity) -> Unit = { book ->
        if (etaBookPickerEnabled && pendingBookId == null) {
            pendingBookId = book.id
            bookPickerScope.launch {
                try {
                    delay(140L)
                    onSelectBook(book)
                    showBookPopup = false
                    showBookSheet = false
                    delay(400L)
                } finally {
                    pendingBookId = null
                }
            }
        }
    }
    val openQuickEntry: (String) -> Unit = { entryId ->
        when (entryId) {
            HomeQuickEntryIds.BUDGET -> onOpenBudgetList()
            HomeQuickEntryIds.TEMPLATE -> onOpenTemplateList()
            HomeQuickEntryIds.CYCLE -> onOpenCyclePlans()
            HomeQuickEntryIds.REIMBURSE -> onOpenReimbursement()
            HomeQuickEntryIds.PRE -> onOpenReceivablePayable()
            HomeQuickEntryIds.DRAFT -> onOpenDrafts()
            HomeQuickEntryIds.SHOP -> onOpenShops()
            HomeQuickEntryIds.AUTO_ACCOUNTING -> onOpenAutoAccounting()
            HomeQuickEntryIds.SEARCH -> onOpenSearch()
            HomeQuickEntryIds.CALENDAR -> onOpenCalendar()
            HomeQuickEntryIds.DETAIL_LIST -> onOpenDetailList()
            HomeQuickEntryIds.ACCOUNT_CHART -> onOpenChart()
            HomeQuickEntryIds.BACKUP -> onOpenBackup()
            HomeQuickEntryIds.ADD_DETAIL -> onAddClick()
            HomeQuickEntryIds.RECYCLE -> onOpenRecycle()
            HomeQuickEntryIds.SETTINGS -> onOpenSettings()
        }
    }
    var dismissedDraftCount by remember { mutableIntStateOf(0) }
    val showDraftBanner = unreadDraftCount > 0 && dismissedDraftCount != unreadDraftCount
    val pullToRefreshState = rememberPullToRefreshState()
    var isRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            delay(380L)
            when (homeConfig.pullRefreshAction) {
                1, 2 -> onOpenBackup()
                3 -> onAddClick()
                4 -> onOpenDetailList()
                else -> Unit
            }
            isRefreshing = false
        }
    }

    val todaySummary = remember(details, nowMs) {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dayStart = cal.timeInMillis
        cal.add(Calendar.DAY_OF_MONTH, 1)
        val dayEnd = cal.timeInMillis
        var inc = 0L
        var exp = 0L
        var hasAny = false
        for (d in details) {
            if (d.isDeleted != 0 || d.timeMs < dayStart || d.timeMs >= dayEnd) continue
            hasAny = true
            if (d.isPre != 0 || d.isNotInclude != 0 || d.bx != 0) continue
            val net = (d.amountCents - d.refundAmountCents).coerceAtLeast(0L)
            if (d.detailType == 1) inc += net else if (d.detailType == 0) exp += net
        }
        Triple(hasAny, inc, exp)
    }
    val todayLabel = remember(nowMs, com.kelsuita.starroad.data.Languages.current) {
        val locale = Locale.getDefault()
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "MMMdEEE")
        SimpleDateFormat(pattern, locale).format(Date(nowMs))
    }

    val defaultBudget = remember(budgets) {
        budgets.firstOrNull { it.item.detailType == 0 && it.item.isDefault != 0 }
            ?: budgets.firstOrNull { it.item.detailType == 0 }
    }
    val homeBudgets = remember(budgets) {
        budgets.filter { it.item.showHome != 0 }.take(2)
    }
    val orderedHomeModules = remember(homeConfig.moduleOrder) {
        HomeModuleIds.normalizeOrder(homeConfig.moduleOrder)
    }

    val m1 = remember(homeConfig.metric1Id) { HomeMetric.fromId(homeConfig.metric1Id) }
    val m2 = remember(homeConfig.metric2Id) { HomeMetric.fromId(homeConfig.metric2Id) }
    val m3 = remember(homeConfig.metric3Id) { HomeMetric.fromId(homeConfig.metric3Id) }
    val metric1 = remember(details, netAssets, monthStart, weekStart, nowMs, m1, defaultBudget) {
        HomeSummaryCalculator.metricValue(m1, details, netAssets, nowMs, monthStart, weekStart, defaultBudget = defaultBudget)
    }
    val metric2 = remember(details, netAssets, monthStart, weekStart, nowMs, m2, defaultBudget) {
        HomeSummaryCalculator.metricValue(m2, details, netAssets, nowMs, monthStart, weekStart, defaultBudget = defaultBudget)
    }
    val metric3 = remember(details, netAssets, monthStart, weekStart, nowMs, m3, defaultBudget) {
        HomeSummaryCalculator.metricValue(m3, details, netAssets, nowMs, monthStart, weekStart, defaultBudget = defaultBudget)
    }
    val recentDetails = remember(details, recentCount, hideSystemDetails) {
        details.filter { it.isDeleted == 0 && it.isPre == 0 && (!hideSystemDetails || it.detailType != 4) }
            .take(recentCount.coerceIn(4, 6))
    }
    val batchState = rememberDetailBatchSelectionState()
    val selectedDetails = remember(recentDetails, batchState.selectedIds) {
        recentDetails.filter { it.id in batchState.selectedIds }
    }
    val batchActions = rememberDetailBatchActionSet(
        state = batchState,
        detailRepository = detailRepository,
        selectedDetails = selectedDetails,
        validLinkIds = validLinkIds,
        pinnedActions = dataDisplay.detailStyle.batchBarPinned,
        onEditSingle = onEditDetail,
        onShowNotice = onShowNotice,
    )
    DetailBatchBackHandler(batchState)
    val latestOnBatchSelectionChange by rememberUpdatedState(onBatchSelectionChange)
    LaunchedEffect(batchState.selectionMode) {
        latestOnBatchSelectionChange(batchState.selectionMode)
    }
    DisposableEffect(Unit) {
        onDispose { latestOnBatchSelectionChange(false) }
    }
    val pendingBxItems = remember(details, currentBook?.id) {
        ReimbursementEngine.pendingItems(details, currentBook?.id)
    }
    val monthRange = remember(nowMs, monthStart) { DatePeriods.monthRange(nowMs, monthStart) }
    val monthActiveDetails = remember(details, monthRange) {
        details.filter {
            it.isDeleted == 0 && it.isPre == 0 && it.isNotInclude == 0 && monthRange.contains(it.timeMs)
        }
    }
    val monthSummary = remember(monthActiveDetails) {
        DetailFilterEngine.summarize(monthActiveDetails)
    }
    val uncategorizedLabel = tr("common.uncategorized")
    val monthExpenseTop = remember(monthActiveDetails, uncategorizedLabel) {
        monthActiveDetails.filter { it.detailType == 0 && it.bx == 0 }
            .groupBy { it.bigTypeName.orEmpty().ifBlank { it.smallTypeName.orEmpty().ifBlank { uncategorizedLabel } } }
            .map { (name, list) -> name to list.sumOf { (it.amountCents - it.refundAmountCents).coerceAtLeast(0L) } }
            .filter { it.second > 0L }
            .sortedByDescending { it.second }
            .take(5)
    }
    val monthIncomeTop = remember(monthActiveDetails, uncategorizedLabel) {
        monthActiveDetails.filter { it.detailType == 1 && it.bx == 0 }
            .groupBy { it.bigTypeName.orEmpty().ifBlank { it.smallTypeName.orEmpty().ifBlank { uncategorizedLabel } } }
            .map { (name, list) -> name to list.sumOf { (it.amountCents - it.refundAmountCents).coerceAtLeast(0L) } }
            .filter { it.second > 0L }
            .sortedByDescending { it.second }
            .take(5)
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
    val accountNames = rememberAccountNames(accounts)
    val memberNames = remember(members) { members.associate { it.id to it.name } }
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val fabBottomExtra = (contentPadding.calculateBottomPadding() - navInset).coerceAtLeast(0.dp)
    val onFabLongClick = {
        when (fabLongPressAction) {
            1 -> showTemplatePicker = true
            else -> showFabLongPressChooser = true
        }
    }
    val fabLongPressModifier = rememberFabLongPressModifier(onFabLongClick)

    val pageAlpha = rememberGlassSearchBarAlpha(searchExpanded)
    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = pageAlpha.value }
                .searchLayer(active = !searchExpanded)
                .then(
                    if (blurActive && etaBookPickerEnabled) Modifier.layerBackdrop(pageBackdrop)
                    else Modifier,
                ),
            containerColor = pageBackground,
            floatingActionButtonPosition = when (fabPosition) {
                1 -> FabPosition.Center
                2 -> FabPosition.Start
                else -> FabPosition.End
            },
            floatingActionButton = {
                DetailBatchFabReveal(visible = !batchState.selectionMode) {
                    FloatingActionButton(
                        onClick = onAddClick,
                        modifier = Modifier
                            .horizontalCutoutPadding()
                            .padding(bottom = fabBottomExtra)
                            .then(fabLongPressModifier),
                    ) {
                        Icon(
                            imageVector = iconAdd,
                            contentDescription = tr("home.add_record"),
                            tint = MiuixTheme.colorScheme.onPrimary,
                        )
                    }
                }
            },
            topBar = {
                StarroadTopAppBar(
                    title = when {
                        batchState.selectionMode -> tr("detail.list.selected_count", batchState.selectedIds.size)
                        !etaBookPickerEnabled -> currentBookName
                        etaLargeTitleEnabled -> tr("nav.home")
                        else -> ""
                    },
                    expandable = !etaBookPickerEnabled || etaLargeTitleEnabled,
                    forceCompact = etaBookPickerEnabled && !etaLargeTitleEnabled,
                    glass = blurActive,
                    fadeTitleWithGlassRail = !etaBookPickerEnabled,
                    pageBackground = pageBackground,
                    backdrop = if (etaBookPickerEnabled) {
                        if (blurActive) contentBackdrop else null
                    } else {
                        pageBackdrop
                    },
                    isContentScrolled = isScrolled,
                    scrollBehavior = scrollBehavior,
                    searchExpanded = searchExpanded,
                    navigationIcon = {
                        if (etaBookPickerEnabled) {
                            if (blurActive) {
                                val pillWidth = rememberHomeBookPillWidth(currentBookName, maxTextWidth = etaPillMaxTextWidth)
                                GlassIconButton(
                                    onClick = triggerBookPicker,
                                    modifier = Modifier
                                        .width(pillWidth)
                                        .height(44.dp)
                                        .glassPopupAnchor(
                                            anchor = bookPopupAnchor,
                                            cornerRadius = 20.dp,
                                            floating = true,
                                        )
                                        .semantics { contentDescription = tr("picker.book.title") },
                                    shape = bookPillShape,
                                    content = {
                                        HomeBookPillContent(
                                            name = currentBookName,
                                            maxTextWidth = etaPillMaxTextWidth,
                                            modifier = Modifier.glassPopupAnchorContent(bookPopupAnchor),
                                        )
                                    },
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .glassPress(bookPillInteraction, enabled = true)
                                        .clickable(
                                            interactionSource = bookPillInteraction,
                                            indication = null,
                                            role = Role.Button,
                                            onClick = triggerBookPicker,
                                        )
                                        .semantics { contentDescription = tr("picker.book.title") },
                                ) {
                                    HomeBookPill(name = currentBookName, maxTextWidth = etaPillMaxTextWidth)
                                }
                                HomeBookDropdownPopup(
                                    show = showBookPopup,
                                    books = books,
                                    currentBookId = currentBookId,
                                    pendingBookId = pendingBookId,
                                    onDismiss = { showBookPopup = false },
                                    onSelect = confirmBookPick,
                                )
                            }
                        } else {
                            TopBarIconButton(
                                onClick = onOpenBookPicker,
                                icon = iconBook,
                                contentDescription = tr("picker.book.title"),
                            )
                        }
                    },
                    actions = {
                        TopBarIconButton(
                            onClick = onOpenSearch,
                            icon = iconSearch,
                            contentDescription = tr("common.search"),
                        )
                    },
                    showAlternateButtons = batchState.selectionMode,
                    alternateNavigationIcon = {
                        TopBarIconButton(
                            onClick = { batchState.exit() },
                            icon = iconClose,
                            contentDescription = tr("common.cancel"),
                        )
                    },
                    alternateActions = {
                        TopBarIconButton(
                            onClick = { batchState.selectAll(recentDetails.map { it.id }) },
                            icon = iconSelectAll,
                            contentDescription = tr("common.select_all"),
                        )
                    },
                )
            },
            ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        when {
                            !blurActive -> Modifier
                            etaBookPickerEnabled -> Modifier.layerBackdrop(contentBackdrop)
                            else -> Modifier.layerBackdrop(pageBackdrop)
                        },
                    ),
            ) {
                CenteredContentBox {
                    PullToRefresh(
                        isRefreshing = isRefreshing,
                        onRefresh = { isRefreshing = true },
                        pullToRefreshState = pullToRefreshState,
                        contentPadding = PaddingValues(top = innerPadding.calculateTopPadding()),
                        refreshTexts = listOf(
                            tr("home.pull.pulling"),
                            tr("home.pull.release"),
                            tr("home.pull.refreshing"),
                            tr("home.pull.complete"),
                        ),
                    ) {
                        LazyColumn(
                            state = listState,
                            userScrollEnabled = !searchExpanded,
                            modifier = Modifier
                                .fillMaxSize()
                                .scrollEndHaptic()
                                .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollBehavior))
                                .nestedScroll(scrollBehavior.nestedScrollConnection),
                            overscrollEffect = null,
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = innerPadding.calculateTopPadding() + 8.dp,
                                bottom = maxOf(
                                    innerPadding.calculateBottomPadding(),
                                    contentPadding.calculateBottomPadding(),
                                    navBarBottomPadding(),
                                ) + 96.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                        orderedHomeModules.forEach { moduleId ->
                            when (moduleId) {
                                HomeModuleIds.COVER -> if (homeConfig.showCover) {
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
                                    if (showDraftBanner) {
                                        item(key = "home_unread_drafts_banner") {
                                            HomeUnreadDraftBanner(
                                                unreadCount = unreadDraftCount,
                                                onOpen = onOpenDrafts,
                                                onDismiss = { dismissedDraftCount = unreadDraftCount },
                                            )
                                        }
                                    }
                                } else if (showDraftBanner) {
                                    item(key = "home_unread_drafts_banner") {
                                        HomeUnreadDraftBanner(
                                            unreadCount = unreadDraftCount,
                                            onOpen = onOpenDrafts,
                                            onDismiss = { dismissedDraftCount = unreadDraftCount },
                                        )
                                    }
                                }
                                HomeModuleIds.TODAY_CALENDAR -> item(key = "home_today_calendar") {
                                    val (hasTodayRecords, todayIncome, todayExpense) = todaySummary
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        cornerRadius = AppCardRadius,
                                        insideMargin = PaddingValues(0.dp),
                                        pressFeedbackType = PressFeedbackType.Sink,
                                        showIndication = true,
                                        onClick = onOpenCalendar,
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            ColoredSymbolBadge(
                                                icon = iconDate,
                                                color = if (hasTodayRecords) MiuixTheme.colorScheme.tertiaryContainer else MiuixTheme.colorScheme.surfaceContainerHigh,
                                                tint = if (hasTodayRecords) MiuixTheme.colorScheme.onTertiaryContainer else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                sizeDp = 34,
                                                iconSizeDp = 18,
                                                cornerDp = 10,
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Text(
                                                text = todayLabel,
                                                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                                color = MiuixTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                text = tr("home.today_income_short"),
                                                style = MiuixTheme.textStyles.footnote1,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = Money.format(todayIncome, baseCurrencyCode, hidden = amountsHidden),
                                                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                                color = incomeColor(),
                                                maxLines = 1,
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                text = tr("home.today_expense_short"),
                                                style = MiuixTheme.textStyles.footnote1,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = Money.format(todayExpense, baseCurrencyCode, hidden = amountsHidden),
                                                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                                color = expenseColor(),
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }

                                HomeModuleIds.QUICK_ENTRY -> if (homeConfig.showQuickEntry && homeConfig.quickEntries.isNotEmpty()) {
                                    item(key = "home_quick_entry") {
                                        HomeQuickEntryCard(
                                            entries = homeConfig.quickEntries,
                                            pendingBxCount = pendingBxItems.size,
                                            receivableCount = preReceivables.size,
                                            onSelect = openQuickEntry,
                                            onOpenAll = { showAllQuickEntriesSheet = true },
                                        )
                                    }
                                }

                                HomeModuleIds.EXPENSE_CHART -> if (homeConfig.showExpenseChart) {
                                    item(key = "home_expense_chart") {
                                        HomeCategoryBreakdownCard(
                                            title = tr("home.chart.month_expense_title"),
                                            items = monthExpenseTop,
                                            totalCents = monthSummary.expenseCents,
                                            barColor = expenseColor(),
                                            currencyCode = baseCurrencyCode,
                                            amountsHidden = amountsHidden,
                                            onClick = onOpenChart,
                                        )
                                    }
                                }

                                HomeModuleIds.INCOME_CHART -> if (homeConfig.showIncomeChart) {
                                    item(key = "home_income_chart") {
                                        HomeCategoryBreakdownCard(
                                            title = tr("home.chart.month_income_title"),
                                            items = monthIncomeTop,
                                            totalCents = monthSummary.incomeCents,
                                            barColor = incomeColor(),
                                            currencyCode = baseCurrencyCode,
                                            amountsHidden = amountsHidden,
                                            onClick = onOpenChart,
                                        )
                                    }
                                }

                                HomeModuleIds.COMPARE_CHART -> if (homeConfig.showCompareChart) {
                                    item(key = "home_compare_chart") {
                                        HomeCompareChartCard(
                                            expenseCents = monthSummary.expenseCents,
                                            incomeCents = monthSummary.incomeCents,
                                            currencyCode = baseCurrencyCode,
                                            amountsHidden = amountsHidden,
                                            onClick = onOpenChart,
                                        )
                                    }
                                }

                                HomeModuleIds.REPORT_SUMMARY -> if (homeConfig.showReportSummary) {
                                    item(key = "home_report_summary") {
                                        val elapsedDays = (((nowMs - monthRange.startMs) / 86_400_000L) + 1L).coerceAtLeast(1L)
                                        HomeReportSummaryCard(
                                            expenseCents = monthSummary.expenseCents,
                                            incomeCents = monthSummary.incomeCents,
                                            dailyAvgExpenseCents = monthSummary.expenseCents / elapsedDays,
                                            recordCount = monthActiveDetails.size,
                                            currencyCode = baseCurrencyCode,
                                            amountsHidden = amountsHidden,
                                            onClick = onOpenChart,
                                        )
                                    }
                                }

                                HomeModuleIds.BUDGET -> if (showBudgetFeature && homeConfig.showBudgetCard) {
                                    item(key = "home_budget_card") {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                SmallTitle(
                                                    text = tr("home.quick.budget"),
                                                    insideMargin = SectionTitlePadding,
                                                )
                                                Text(
                                                    text = tr("home.more_budget"),
                                                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                                    color = MiuixTheme.colorScheme.primary,
                                                    modifier = Modifier
                                                        .clickable(onClick = onOpenBudgetList)
                                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                            if (homeBudgets.isEmpty()) {
                                                Card(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    cornerRadius = AppCardRadius,
                                                    insideMargin = PaddingValues(0.dp),
                                                    pressFeedbackType = PressFeedbackType.Sink,
                                                    showIndication = true,
                                                    onClick = onOpenBudgetList,
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 16.dp, vertical = 18.dp),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Text(
                                                            text = tr("home.budget_empty"),
                                                            style = MiuixTheme.textStyles.body2,
                                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                            textAlign = TextAlign.Center,
                                                        )
                                                    }
                                                }
                                            } else {
                                                Card(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    cornerRadius = AppCardRadius,
                                                    insideMargin = PaddingValues(0.dp),
                                                    showDividers = LocalDividerConfig.current.showBudget,
                                                ) {
                                                    homeBudgets.forEachIndexed { idx, bp ->
                                                        BudgetProgressRow(
                                                            progress = bp,
                                                            baseCode = baseCurrencyCode,
                                                            amountsHidden = amountsHidden,
                                                            onClick = onOpenBudgetList,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                HomeModuleIds.OTHER -> if (pendingBxItems.isNotEmpty() || preReceivables.isNotEmpty() || prePayables.isNotEmpty()) {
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
                                            }
                                            rows.forEach { row -> row() }
                                        }
                                    }
                                }

                                HomeModuleIds.DETAIL_LIST -> {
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
                                                        color = MiuixTheme.colorScheme.tertiaryContainer,
                                                        tint = MiuixTheme.colorScheme.onTertiaryContainer,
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
                                                        color = MiuixTheme.colorScheme.tertiaryContainer,
                                                        tint = MiuixTheme.colorScheme.onTertiaryContainer,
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
                                        item(key = "home_recent_details") {
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    SmallTitle(
                                                        text = tr("home.recent_details"),
                                                        insideMargin = SectionTitlePadding,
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
                                                Card(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    cornerRadius = AppCardRadius,
                                                    insideMargin = PaddingValues(0.dp),
                                                    showDividers = LocalDividerConfig.current.showDetail,
                                                ) {
                                                    recentDetails.forEach { item ->
                                                        val isLinked = item.linkId > 0L && item.linkId in validLinkIds
                                                        DetailListRow(
                                                            detail = item,
                                                            accountName = accountNames[item.accountId],
                                                            account2Name = accountNames[item.account2Id],
                                                            memberNames = memberNames,
                                                            currencyCode = currencies[item.currencyId]?.code ?: baseCurrencyCode,
                                                            amountsHidden = amountsHidden,
                                                            dataDisplay = dataDisplay,
                                                            isLinked = isLinked,
                                                            selectionMode = batchState.selectionMode,
                                                            selected = item.id in batchState.selectedIds,
                                                            showUnreconciledDot = dataDisplay.detailStyle.showCheckState && item.id !in reconciledIds,
                                                            showDateInRow = true,
                                                            onClick = {
                                                                if (batchState.selectionMode) {
                                                                    batchState.toggle(item.id)
                                                                } else if (linkPriorityView && isLinked) {
                                                                    onOpenLink(item.linkId, item.id)
                                                                } else {
                                                                    onEditDetail(item.id)
                                                                }
                                                            },
                                                            onLongClick = {
                                                                if (batchState.selectionMode) batchState.toggle(item.id) else batchState.enter(item.id)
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
                }
            }
        }
        DetailBatchActionBar(
            items = batchActions.barItems,
            moreItems = batchActions.moreItems,
            backdrop = if (blurActive) {
                if (etaBookPickerEnabled) contentBackdrop else pageBackdrop
            } else {
                null
            },
            visible = batchState.selectionMode,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
        HomeBookPopup(
            show = showBookPopup && etaBookPickerEnabled && blurActive,
            books = books,
            currentBookId = currentBookId,
            pendingBookId = pendingBookId,
            anchor = bookPopupAnchor,
            backdrop = pageBackdrop,
            anchorContent = {
                HomeBookPillContent(name = currentBookName, maxTextWidth = etaPillMaxTextWidth)
            },
            onDismiss = { showBookPopup = false },
            onSelect = confirmBookPick,
        )
        DetailSearchOverlay(
            expanded = searchExpanded,
            onDismiss = { onSearchExpandedChange(false) },
            currentBook = currentBook,
            books = books,
            details = details,
            accounts = accounts,
            smallCategories = smallCategories,
            tags = tags,
            shops = shops,
            members = members,
            detailRepository = detailRepository,
            currencies = currencies,
            validLinkIds = validLinkIds,
            reconciledIds = reconciledIds,
            linkPriorityView = linkPriorityView,
            dataDisplay = dataDisplay,
            amountsHidden = amountsHidden,
            initialHistory = searchHistory,
            onSaveHistory = onSaveSearchHistory,
            onEditDetail = onEditDetail,
            onOpenLink = onOpenLink,
            onShowNotice = onShowNotice,
        )
    }

    HomeBookPickerSheet(
        show = showBookSheet && etaBookPickerEnabled,
        books = books,
        currentBookId = currentBookId,
        pendingBookId = pendingBookId,
        onSelect = confirmBookPick,
        onDismiss = { showBookSheet = false },
    )

    TemplatePickerSheet(
        show = showTemplatePicker,
        templates = templates,
        currencies = currencies,
        onSelect = onUseTemplate,
        onManage = onOpenTemplateList,
        onDismiss = { showTemplatePicker = false },
    )

    AppBottomSheet(
        show = showFabLongPressChooser,
        title = tr("home.fab_long_press.title"),
        onDismissRequest = { showFabLongPressChooser = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = sheetPadding.calculateTopPadding() + 8.dp, bottom = sheetPadding.calculateBottomPadding() + 16.dp),
        ) {
            BasicComponent(
                title = tr("home.fab_long_press.template"),
                summary = tr("home.fab_long_press.template_summary"),
                onClick = {
                    showFabLongPressChooser = false
                    onUpdateFabLongPressAction(1)
                    showTemplatePicker = true
                },
            )
        }
    }

    AppBottomSheet(
        show = showAllQuickEntriesSheet,
        title = tr("home.quick_all_title"),
        onDismissRequest = { showAllQuickEntriesSheet = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.72f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
        ) {
            HomeQuickEntryIds.all.forEach { entryId ->
                val (label, icon, accent) = homeQuickEntryMeta(entryId, pendingBxItems.size, preReceivables.size)
                val pinned = entryId in homeConfig.quickEntries
                BasicComponent(
                    title = label,
                    summary = if (pinned) tr("home.quick_all_pinned") else tr("home.quick_all_unpinned"),
                    startAction = {
                        ColoredSymbolBadge(
                            icon = icon,
                            color = accent,
                            sizeDp = 34,
                            iconSizeDp = 18,
                            cornerDp = 10,
                        )
                    },
                    endActions = {
                        Switch(
                            checked = pinned,
                            onCheckedChange = { checked ->
                                val next = if (checked) {
                                    (homeConfig.quickEntries + entryId).distinct()
                                } else {
                                    val filtered = homeConfig.quickEntries.filterNot { it == entryId }
                                    if (filtered.isEmpty()) homeConfig.quickEntries else filtered
                                }
                                onUpdateQuickEntries(next)
                            },
                        )
                    },
                    onClick = {
                        showAllQuickEntriesSheet = false
                        openQuickEntry(entryId)
                    },
                )
            }
        }
    }

    DetailBatchOverlays(
        state = batchState,
        detailRepository = detailRepository,
        books = books,
        accounts = accounts,
        tags = tags,
        shops = shops,
        currentBookId = currentBookId,
        onShowNotice = onShowNotice,
        onOpenLink = onOpenLink,
    )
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
    val isDarkTheme = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val useDarkFg = coverBitmap != null && coverTextDark
    val fg = if (useDarkFg) Color(0xFF1B2340) else Color.White
    val fgLabel = if (useDarkFg) Color(0xFF1B2340).copy(alpha = 0.68f) else Color.White.copy(alpha = 0.78f)
    // Mirrors Xiaoxing main_home_fragment.xml @color/main_app_bar_mask:
    // Light mode: #26000000 (15% black), Night mode: #55000000 (33% black), no milky white overlay.
    val coverMaskColor = if (isDarkTheme) Color(0x55000000) else Color(0x26000000)
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(0.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val minBannerHeight = maxOf(maxWidth * (403f / 1152f), 110.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onCoverClick),
            ) {
                val bmp = coverBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(coverMaskColor),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Brush.linearGradient(colors = listOf(Color(0xFF1F3B82), Color(0xFF2F6BFF)))),
                    )
                }
                CoverBannerContent(
                    minHeight = minBannerHeight,
                    primaryLabel = {
                        Text(
                            text = primaryLabel,
                            style = MiuixTheme.textStyles.footnote2,
                            color = fgLabel,
                        )
                    },
                    primaryAmount = {
                        CoverPrimaryAmount(
                            text = primaryAmount,
                            color = fg,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    bottomMetrics = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HomeCoverInlineMetric(
                                label = secondLabel,
                                value = secondAmount,
                                fg = fg,
                                fgSub = fgLabel,
                            )
                            HomeCoverInlineMetric(
                                label = thirdLabel,
                                value = thirdAmount,
                                fg = fg,
                                fgSub = fgLabel,
                            )
                        }
                    },
                )
                IconButton(
                    onClick = onToggleHidden,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 16.dp)
                        .size(36.dp),
                ) {
                    Icon(
                        imageVector = if (amountsHidden) iconHide else iconShow,
                        contentDescription = tr(if (amountsHidden) "common.show_amount" else "common.hide_amount"),
                        tint = fg.copy(alpha = 0.9f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeCoverInlineMetric(
    label: String,
    value: String,
    fg: Color,
    fgSub: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2,
            color = fgSub,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MiuixTheme.textStyles.body2.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}


@Composable
private fun homeQuickEntryMeta(
    entryId: String,
    pendingBxCount: Int = 0,
    receivableCount: Int = 0,
): Triple<String, androidx.compose.ui.graphics.vector.ImageVector, Color> = when (entryId) {
    HomeQuickEntryIds.BUDGET -> Triple(tr("home.quick.budget"), iconChart, SettingsAccents.Blue)
    HomeQuickEntryIds.TEMPLATE -> Triple(tr("home.quick.template"), iconListView, SettingsAccents.Purple)
    HomeQuickEntryIds.CYCLE -> Triple(tr("home.quick.cycle"), iconDate, SettingsAccents.Teal)
    HomeQuickEntryIds.REIMBURSE -> Triple(
        if (pendingBxCount > 0) tr("home.quick.reimburse_count", pendingBxCount) else tr("home.quick.reimburse"),
        iconAccounting,
        SettingsAccents.Orange,
    )
    HomeQuickEntryIds.PRE -> Triple(
        if (receivableCount > 0) tr("home.quick.pre_count", receivableCount) else tr("home.quick.pre"),
        iconWallet,
        SettingsAccents.Green,
    )
    HomeQuickEntryIds.DRAFT -> Triple(tr("home.quick.draft"), iconNotes, SettingsAccents.Red)
    HomeQuickEntryIds.SHOP -> Triple(tr("home.quick.shop"), iconStore, SettingsAccents.Blue)
    HomeQuickEntryIds.AUTO_ACCOUNTING -> Triple(tr("more.auto_accounting"), iconAutoAccounting, SettingsAccents.Purple)
    HomeQuickEntryIds.SEARCH -> Triple(tr("home.quick.search"), iconSearch, SettingsAccents.Blue)
    HomeQuickEntryIds.CALENDAR -> Triple(tr("home.quick.calendar"), iconDate, SettingsAccents.Red)
    HomeQuickEntryIds.DETAIL_LIST -> Triple(tr("home.quick.detail_list"), iconListView, SettingsAccents.Blue)
    HomeQuickEntryIds.ACCOUNT_CHART -> Triple(tr("home.quick.account_chart"), iconChart, SettingsAccents.Teal)
    HomeQuickEntryIds.BACKUP -> Triple(tr("home.quick.backup"), iconBackupData, SettingsAccents.Purple)
    HomeQuickEntryIds.ADD_DETAIL -> Triple(tr("home.quick.add_detail"), iconAdd, SettingsAccents.Green)
    HomeQuickEntryIds.RECYCLE -> Triple(tr("home.quick.recycle"), iconRefresh, SettingsAccents.Gray)
    HomeQuickEntryIds.SETTINGS -> Triple(tr("home.quick.settings"), iconSettings, SettingsAccents.Gray)
    else -> Triple(tr("home.quick.calendar"), iconDate, SettingsAccents.Red)
}

@Composable
private fun HomeQuickEntryCard(
    entries: List<String>,
    pendingBxCount: Int = 0,
    receivableCount: Int = 0,
    onSelect: (String) -> Unit,
    onOpenAll: () -> Unit,
) {
    val allLabel = tr("common.all")
    val fitsInOneRow = entries.size <= 4
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
    ) {
        if (fitsInOneRow) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                entries.forEach { entryId ->
                    val (label, icon, accent) = homeQuickEntryMeta(entryId, pendingBxCount, receivableCount)
                    QuickEntryTile(
                        label = label,
                        icon = icon,
                        accent = accent,
                        onClick = { onSelect(entryId) },
                        modifier = Modifier.weight(1f),
                    )
                }
                QuickEntryTile(
                    label = allLabel,
                    icon = iconGridView,
                    accent = SettingsAccents.Gray,
                    onClick = onOpenAll,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .overScrollHorizontal()
                    .horizontalScroll(rememberScrollState(), overscrollEffect = null),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                entries.forEach { entryId ->
                    val (label, icon, accent) = homeQuickEntryMeta(entryId, pendingBxCount, receivableCount)
                    QuickEntryTile(
                        label = label,
                        icon = icon,
                        accent = accent,
                        onClick = { onSelect(entryId) },
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                QuickEntryTile(
                    label = allLabel,
                    icon = iconGridView,
                    accent = SettingsAccents.Gray,
                    onClick = onOpenAll,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun QuickEntryTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .squircleClip(12.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ColoredSymbolBadge(
            icon = icon,
            color = accent,
            sizeDp = 36,
            iconSizeDp = 18,
            cornerDp = 11,
        )
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HomeCategoryBreakdownCard(
    title: String,
    items: List<Pair<String, Long>>,
    totalCents: Long,
    barColor: Color,
    currencyCode: String,
    amountsHidden: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(16.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
        onClick = onClick,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Text(
                    text = Money.format(totalCents, currencyCode, hidden = amountsHidden),
                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                    color = barColor,
                )
            }
            if (items.isEmpty() || totalCents <= 0L) {
                Text(
                    text = tr("home.chart.empty"),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                items.forEach { (name, cents) ->
                    val ratio = (cents.toFloat() / totalCents.toFloat()).coerceIn(0.02f, 1f)
                    val pct = (cents * 100.0 / totalCents).coerceIn(0.0, 100.0)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "$name (${"%.0f".format(pct)}%)",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = Money.format(cents, currencyCode, hidden = amountsHidden),
                                style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(barColor),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeCompareChartCard(
    expenseCents: Long,
    incomeCents: Long,
    currencyCode: String,
    amountsHidden: Boolean,
    onClick: () -> Unit,
) {
    val maxVal = maxOf(expenseCents, incomeCents, 1L)
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(16.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
        onClick = onClick,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tr("home.chart.month_compare_title"),
                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Text(
                    text = Money.format(incomeCents - expenseCents, currencyCode, hidden = amountsHidden),
                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            listOf(
                Triple(tr("detail.type.income"), incomeCents, incomeColor()),
                Triple(tr("detail.type.expense"), expenseCents, expenseColor()),
            ).forEach { (label, cents, color) ->
                val ratio = if (cents <= 0L) 0f else (cents.toFloat() / maxVal.toFloat()).coerceIn(0.03f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(label, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurface)
                        Text(
                            Money.format(cents, currencyCode, hidden = amountsHidden),
                            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                            color = color,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                    ) {
                        if (ratio > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(color),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeReportSummaryCard(
    expenseCents: Long,
    incomeCents: Long,
    dailyAvgExpenseCents: Long,
    recordCount: Int,
    currencyCode: String,
    amountsHidden: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(16.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
        onClick = onClick,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = tr("home.chart.month_summary_title"),
                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                color = MiuixTheme.colorScheme.onSurface,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("detail.type.expense"), style = MiuixTheme.textStyles.footnote2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    Text(
                        Money.format(expenseCents, currencyCode, hidden = amountsHidden),
                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                        color = expenseColor(),
                        maxLines = 1,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("detail.type.income"), style = MiuixTheme.textStyles.footnote2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    Text(
                        Money.format(incomeCents, currencyCode, hidden = amountsHidden),
                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                        color = incomeColor(),
                        maxLines = 1,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("home.chart.daily_avg_expense"), style = MiuixTheme.textStyles.footnote2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    Text(
                        Money.format(dailyAvgExpenseCents, currencyCode, hidden = amountsHidden),
                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
            Text(
                text = "${tr("home.chart.record_count")}：$recordCount",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun HomeUnreadDraftBanner(
    unreadCount: Int,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(0.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
        onClick = onOpen,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ColoredSymbolBadge(
                icon = iconNotes,
                color = MiuixTheme.colorScheme.tertiaryContainer,
                tint = MiuixTheme.colorScheme.onTertiaryContainer,
                sizeDp = 32,
                iconSizeDp = 17,
                cornerDp = 9,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("home.draft_banner_title", unreadCount),
                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = tr("home.draft_banner_summary"),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = iconClose,
                contentDescription = tr("common.close"),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss),
            )
        }
    }
}

@Composable
private fun rememberFabLongPressModifier(onLongClick: () -> Unit): Modifier {
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    return Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val longPress = awaitLongPressOrCancellation(down.id)
            if (longPress != null) {
                currentOnLongClick()
                longPress.consume()
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                    if (event.changes.none { it.pressed }) break
                }
            }
        }
    }
}
