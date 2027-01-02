package com.kelsuita.starroad.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.platform.LocalContext
import com.kelsuita.starroad.data.DataDisplayConfig
import com.kelsuita.starroad.data.DetailMediaAndFilterStore
import com.kelsuita.starroad.data.SavedFilterPreset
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
import com.kelsuita.starroad.domain.DetailFilterCriteria
import com.kelsuita.starroad.domain.DetailFilterEngine
import com.kelsuita.starroad.domain.Money
import java.time.format.DateTimeFormatter
import java.util.Locale
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SearchBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollHorizontal
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * Standard Miuix SearchBar + InputField search page (NOT full-screen GlassSearchOverlay per §5.2).
 */
@Composable
internal fun DetailSearchPage(
    currentBook: BookEntity?,
    books: List<BookEntity> = emptyList(),
    details: List<DetailEntity>,
    accounts: List<AccountEntity>,
    smallCategories: List<CategorySmallEntity>,
    tags: List<TagEntity>,
    shops: List<ShopEntity>,
    members: List<MemberEntity> = emptyList(),
    detailRepository: DetailRepository? = null,
    currencies: Map<Int, CurrencyEntity>,
    validLinkIds: Set<Long> = emptySet(),
    reconciledIds: Set<Long> = emptySet(),
    linkPriorityView: Boolean = true,
    dataDisplay: DataDisplayConfig = DataDisplayConfig(),
    amountsHidden: Boolean,
    initialAccountId: Long? = null,
    initialHistory: List<String> = emptyList(),
    onSaveHistory: (List<String>) -> Unit = {},
    onBack: () -> Unit,
    onEditDetail: (Long) -> Unit,
    onOpenLink: (Long, Long?) -> Unit = { _, _ -> },
    onShowNotice: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var searchHistory by remember(initialHistory) { mutableStateOf(initialHistory) }
    var criteria by remember(initialAccountId) {
        mutableStateOf(
            if (initialAccountId != null) DetailFilterCriteria(accountIds = setOf(initialAccountId))
            else DetailFilterCriteria(),
        )
    }
    var onlyRefunds by remember { mutableStateOf(false) }
    var savedPresets by remember { mutableStateOf(DetailMediaAndFilterStore.loadFilterPresets(context)) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    val presetNameState = rememberTextFieldState()
    var showFilterSheet by remember { mutableStateOf(false) }

    val results = remember(details, query, criteria, onlyRefunds) {
        if (query.isBlank() && criteria.activeFilterCount == 0 && !onlyRefunds) {
            emptyList()
        } else {
            val base = DetailFilterEngine.filter(details, criteria.copy(keyword = query))
            if (onlyRefunds) base.filter { it.refundAmountCents != 0L || (it.detailType == 4 && it.source == 5) } else base
        }
    }
    val batchState = rememberDetailBatchSelectionState()
    val selectedDetails = remember(results, batchState.selectedIds) {
        results.filter { it.id in batchState.selectedIds }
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
    LaunchedEffect(query, criteria, onlyRefunds) {
        if (batchState.selectionMode) batchState.exit()
    }
    val dayGroups = remember(results) {
        if (results.isEmpty()) emptyList() else DetailFilterEngine.groupByDay(results)
    }
    val dayFmt = remember(com.kelsuita.starroad.data.Languages.current) {
        DateTimeFormatter.ofPattern("yyyy-MM-dd EEEE", Locale.getDefault())
    }
    val accountNames = rememberAccountNames(accounts)
    val memberNames = remember(members) { members.associate { it.id to it.name } }
    val baseCode = currencies[currentBook?.currencyId ?: 0]?.code ?: "CNY"

    DisposableEffect(Unit) {
        onDispose {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = if (batchState.selectionMode) tr("detail.list.selected_count", batchState.selectedIds.size) else tr("detail.search.title"),
                expandable = false,
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = scrollController.isScrolled,
                scrollBehavior = scrollController.scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(
                        onClick = {
                            focusManager.clearFocus()
                            keyboard?.hide()
                            onBack()
                        },
                        icon = iconBack,
                        contentDescription = tr("common.back"),
                    )
                },
                actions = {
                    TopBarIconButton(
                        onClick = { showFilterSheet = true },
                        icon = iconFilter,
                        contentDescription = tr("common.filter"),
                        tint = if (criteria.activeFilterCount > 0) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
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
                        onClick = { batchState.selectAll(results.map { it.id }) },
                        icon = iconSelectAll,
                        contentDescription = tr("common.select_all"),
                    )
                },
            )
        },
        bottomBar = {},
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .imePadding(),
        ) {
            CenteredContentBox {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding()),
                ) {
                    SearchBar(
                        inputField = {
                            InputField(
                                query = query,
                                onQueryChange = { query = it },
                                onSearch = {
                                    val q = query.trim()
                                    if (q.isNotEmpty()) {
                                        val next = (listOf(q) + searchHistory.filterNot { it == q }).take(20)
                                        searchHistory = next
                                        onSaveHistory(next)
                                    }
                                },
                                expanded = false,
                                onExpandedChange = {},
                                label = tr("detail.search.placeholder"),
                            )
                        },
                        expanded = false,
                        onExpandedChange = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                    ) {}

                    LazyColumn(
                        state = scrollController.listState,
                        overscrollEffect = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .scrollEndHaptic()
                            .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                            .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 8.dp,
                            bottom = 16.dp + if (imeVisible()) 0.dp else navBarBottomPadding(),
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (query.isBlank() && searchHistory.isNotEmpty()) {
                            item(key = "history") {
                                CardSection(title = tr("detail.search.history")) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().overScrollHorizontal().horizontalScroll(rememberScrollState(), overscrollEffect = null),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        searchHistory.forEach { term ->
                                            ActionCapsule(label = term, onClick = { query = term })
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "quick_filter_presets") {
                            Row(
                                modifier = Modifier.fillMaxWidth().overScrollHorizontal().horizontalScroll(rememberScrollState(), overscrollEffect = null),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ActionCapsule(
                                    label = tr("detail.search.only_refund"),
                                    selected = onlyRefunds,
                                    onClick = { onlyRefunds = !onlyRefunds },
                                )
                                if (criteria.activeFilterCount > 0 || onlyRefunds) {
                                    ActionCapsule(
                                        label = tr("detail.search.save_preset"),
                                        onClick = {
                                            presetNameState.setTextAndPlaceCursorAtEnd("")
                                            showSavePresetDialog = true
                                        },
                                    )
                                }
                                savedPresets.forEach { preset ->
                                    ActionCapsule(
                                        label = preset.name,
                                        onClick = {
                                            onlyRefunds = preset.onlyRefunds
                                            criteria = DetailFilterCriteria(
                                                detailTypes = preset.detailTypes,
                                                accountIds = if (preset.accountIds.isEmpty() && initialAccountId != null && initialAccountId > 0L) {
                                                    setOf(initialAccountId)
                                                } else {
                                                    preset.accountIds
                                                },
                                                smallTypeIds = preset.smallTypeIds,
                                                tagIds = preset.tagIds,
                                                shopIds = preset.shopIds,
                                            )
                                        },
                                    )
                                }
                            }
                        }

                        if ((query.isNotBlank() || criteria.activeFilterCount > 0 || onlyRefunds) && results.isEmpty()) {
                            item(key = "empty") {
                                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(16.dp)) {
                                    Text(
                                        text = tr("detail.search.empty"),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        } else if (dayGroups.isNotEmpty()) {
                            items(dayGroups, key = { it.date.toString() }) { group ->
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = group.date.format(dayFmt),
                                            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                        Text(
                                            text = tr(
                                                "detail.list.day_summary",
                                                Money.format(group.incomeCents, baseCode, showSymbol = false, hidden = amountsHidden),
                                                Money.format(group.expenseCents, baseCode, showSymbol = false, hidden = amountsHidden),
                                            ),
                                            style = MiuixTheme.textStyles.footnote1,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                    Card(
                                        Modifier.fillMaxWidth(),
                                        cornerRadius = AppCardRadius,
                                        insideMargin = PaddingValues(0.dp),
                                        showDividers = LocalDividerConfig.current.showDetail,
                                    ) {
                                        group.items.forEach { d ->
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
                                                selectionMode = batchState.selectionMode,
                                                selected = d.id in batchState.selectedIds,
                                                showUnreconciledDot = dataDisplay.detailStyle.showCheckState && d.id !in reconciledIds,
                                                onClick = {
                                                    if (batchState.selectionMode) {
                                                        batchState.toggle(d.id)
                                                    } else if (linkPriorityView && isLinked) {
                                                        onOpenLink(d.linkId, d.id)
                                                    } else {
                                                        onEditDetail(d.id)
                                                    }
                                                },
                                                onLongClick = {
                                                    if (batchState.selectionMode) {
                                                        batchState.toggle(d.id)
                                                    } else {
                                                        focusManager.clearFocus()
                                                        keyboard?.hide()
                                                        batchState.enter(d.id)
                                                    }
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
        DetailBatchActionBar(
            items = batchActions.barItems,
            moreItems = batchActions.moreItems,
            backdrop = if (blurActive) pageBackdrop else null,
            visible = batchState.selectionMode,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    AppDialog(
        show = showSavePresetDialog,
        title = tr("detail.search.save_preset_title"),
        onDismissRequest = { showSavePresetDialog = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTextField(
                state = presetNameState,
                label = tr("detail.search.save_preset_hint"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            DialogActionRow(
                onDismiss = { showSavePresetDialog = false },
                onConfirm = {
                    val clean = presetNameState.text.toString().trim()
                    if (clean.isNotEmpty()) {
                        savedPresets = DetailMediaAndFilterStore.saveFilterPreset(
                            context,
                            SavedFilterPreset(
                                id = "preset_${System.currentTimeMillis()}",
                                name = clean,
                                detailTypes = criteria.detailTypes,
                                accountIds = criteria.accountIds,
                                smallTypeIds = criteria.smallTypeIds,
                                tagIds = criteria.tagIds,
                                shopIds = criteria.shopIds,
                                onlyRefunds = onlyRefunds,
                            ),
                        )
                        showSavePresetDialog = false
                    }
                },
            )
        }
    }

    DetailFilterSheet(
        show = showFilterSheet,
        initial = criteria,
        accounts = accounts,
        smallCategories = smallCategories,
        tags = tags,
        shops = shops,
        onApply = { criteria = it },
        onDismiss = { showFilterSheet = false },
    )

    DetailBatchOverlays(
        state = batchState,
        detailRepository = detailRepository,
        books = books,
        accounts = accounts,
        tags = tags,
        shops = shops,
        currentBookId = currentBook?.id ?: 1L,
        onShowNotice = onShowNotice,
        onOpenLink = onOpenLink,
    )
}

/**
 * Full-screen Miuix 0.9.5-rc08 [GlassSearchOverlay] for detail search, sharing the exact same
 * transition animation, header geometry, and scroll-material behavior as [SettingsSearchOverlay].
 */
@Composable
internal fun DetailSearchOverlay(
    expanded: Boolean,
    onDismiss: () -> Unit,
    currentBook: BookEntity?,
    books: List<BookEntity> = emptyList(),
    details: List<DetailEntity>,
    accounts: List<AccountEntity>,
    smallCategories: List<CategorySmallEntity>,
    tags: List<TagEntity>,
    shops: List<ShopEntity>,
    members: List<MemberEntity> = emptyList(),
    detailRepository: DetailRepository? = null,
    currencies: Map<Int, CurrencyEntity>,
    validLinkIds: Set<Long> = emptySet(),
    reconciledIds: Set<Long> = emptySet(),
    linkPriorityView: Boolean = true,
    dataDisplay: DataDisplayConfig = DataDisplayConfig(),
    amountsHidden: Boolean,
    initialAccountId: Long? = null,
    initialHistory: List<String> = emptyList(),
    onSaveHistory: (List<String>) -> Unit = {},
    onEditDetail: (Long) -> Unit,
    onOpenLink: (Long, Long?) -> Unit = { _, _ -> },
    onShowNotice: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val wideLayout = isMiuixWideWindow()

    val listState = rememberLazyListState()
    var bouncePx by remember { mutableFloatStateOf(0f) }
    val queryState = remember { TextFieldState() }
    var exitQuery by remember { mutableStateOf<String?>(null) }
    var searchHistory by remember(initialHistory) { mutableStateOf(initialHistory) }
    var criteria by remember(initialAccountId) {
        mutableStateOf(
            if (initialAccountId != null) DetailFilterCriteria(accountIds = setOf(initialAccountId))
            else DetailFilterCriteria(),
        )
    }
    var onlyRefunds by remember { mutableStateOf(false) }
    var savedPresets by remember { mutableStateOf(DetailMediaAndFilterStore.loadFilterPresets(context)) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    val presetNameState = rememberTextFieldState()
    var showFilterSheet by remember { mutableStateOf(false) }
    val batchState = rememberDetailBatchSelectionState()

    fun recordHistory(raw: String) {
        val q = raw.trim()
        if (q.isEmpty()) return
        val next = (listOf(q) + searchHistory.filterNot { it == q }).take(20)
        searchHistory = next
        onSaveHistory(next)
    }

    fun dismissOverlay() {
        if (!expanded) return
        val current = queryState.text.toString()
        recordHistory(current)
        exitQuery = current
        if (batchState.selectionMode) batchState.exit()
        focusManager.clearFocus()
        keyboard?.hide()
        onDismiss()
    }

    LaunchedEffect(expanded) {
        if (expanded) {
            exitQuery = null
            onlyRefunds = false
            criteria = if (initialAccountId != null) {
                DetailFilterCriteria(accountIds = setOf(initialAccountId))
            } else {
                DetailFilterCriteria()
            }
            if (batchState.selectionMode) batchState.exit()
            listState.scrollToItem(0)
        }
    }

    val safeInsets = WindowInsets.systemBars.union(WindowInsets.captionBar).union(WindowInsets.displayCutout)
    val safeTop = safeInsets.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val glassRail = LocalGlassRailState.current
    val searchExtraTop = (GlassNavigationRailDefaults.MinTopInset - safeTop).coerceAtLeast(0.dp)
    val railSearchClearance = if (glassRail != null) {
        (searchExtraTop +
            GlassNavigationRailDefaults.CollapsedTop +
            GlassNavigationRailDefaults.CollapsedHeight +
            4.dp) * (1f - glassRail.progress)
    } else {
        0.dp
    }
    val baseSide = if (wideLayout) 32.dp else 12.dp
    val headerReserve = safeTop +
        railSearchClearance +
        GlassSearchOverlayDefaults.BarHeight +
        GlassSearchOverlayDefaults.VerticalPadding * 2 +
        8.dp
    val dayFmt = remember(com.kelsuita.starroad.data.Languages.current) {
        DateTimeFormatter.ofPattern("yyyy-MM-dd EEEE", Locale.getDefault())
    }
    val accountNames = rememberAccountNames(accounts)
    val memberNames = remember(members) { members.associate { it.id to it.name } }
    val baseCode = currencies[currentBook?.currencyId ?: 0]?.code ?: "CNY"
    var hasResults by remember { mutableStateOf(false) }

    val activeQueryForBatch = (if (!expanded && exitQuery != null) exitQuery else queryState.text.toString()).orEmpty().trim()
    val batchCandidateResults = remember(expanded, exitQuery, details, activeQueryForBatch, criteria, onlyRefunds) {
        if ((!expanded && exitQuery == null) || (activeQueryForBatch.isBlank() && criteria.activeFilterCount == 0 && !onlyRefunds)) {
            emptyList()
        } else {
            val base = DetailFilterEngine.filter(details, criteria.copy(keyword = activeQueryForBatch))
            if (onlyRefunds) base.filter { it.refundAmountCents != 0L || (it.detailType == 4 && it.source == 5) } else base
        }
    }
    val selectedDetails = remember(batchCandidateResults, batchState.selectedIds) {
        batchCandidateResults.filter { it.id in batchState.selectedIds }
    }
    val batchActions = rememberDetailBatchActionSet(
        state = batchState,
        detailRepository = detailRepository,
        selectedDetails = selectedDetails,
        validLinkIds = validLinkIds,
        pinnedActions = dataDisplay.detailStyle.batchBarPinned,
        onEditSingle = { id ->
            recordHistory(queryState.text.toString())
            focusManager.clearFocus()
            keyboard?.hide()
            onEditDetail(id)
        },
        onShowNotice = onShowNotice,
    )

    GlassSearchOverlay(
        expanded = expanded,
        onDismissRequest = ::dismissOverlay,
        scrollMaterialThreshold = GlassSearchOverlayDefaults.VerticalPadding,
        modifier = modifier.fillMaxSize().searchLayer(active = expanded),
        horizontalInsetsModifier = Modifier.horizontalSafeAndRailPadding(),
        label = tr("detail.search.placeholder"),
        queryState = queryState,
        topInsets = safeInsets.only(WindowInsetsSides.Top),
        searchTopPadding = { railSearchClearance },
        scrollOffset = {
            when {
                !hasResults || listState.layoutInfo.totalItemsCount == 0 -> 0f
                listState.firstVisibleItemIndex == 0 -> listState.firstVisibleItemScrollOffset - bouncePx
                else -> Float.MAX_VALUE
            }
        },
        blurEnabled = blurActive,
        searchIcon = iconSearch,
        closeIcon = iconClose,
    ) { query ->
        DetailBatchBackHandler(batchState)

        val trimmed = (if (!expanded && exitQuery != null) exitQuery else query).orEmpty().trim()
        LaunchedEffect(trimmed, criteria, onlyRefunds) {
            if (batchState.selectionMode) batchState.exit()
            listState.requestScrollToItem(0)
        }
        val results = remember(details, trimmed, criteria, onlyRefunds) {
            if (trimmed.isBlank() && criteria.activeFilterCount == 0 && !onlyRefunds) {
                emptyList()
            } else {
                val base = DetailFilterEngine.filter(details, criteria.copy(keyword = trimmed))
                if (onlyRefunds) base.filter { it.refundAmountCents != 0L || (it.detailType == 4 && it.source == 5) } else base
            }
        }
        val dayGroups = remember(results) {
            if (results.isEmpty()) emptyList() else DetailFilterEngine.groupByDay(results)
        }
        val hasResultsNow = dayGroups.isNotEmpty()
        LaunchedEffect(hasResultsNow) {
            hasResults = hasResultsNow
        }

        val resultsBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)

        Box(modifier = Modifier.fillMaxSize().imePadding()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalSafeAndRailPadding()
                    .then(if (blurActive && expanded) Modifier.layerBackdrop(resultsBackdrop) else Modifier),
                contentAlignment = Alignment.TopCenter,
            ) {
                LazyColumn(
                    state = listState,
                    overscrollEffect = null,
                    modifier = Modifier
                        .widthIn(max = 840.dp)
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = { bouncePx = it }),
                    contentPadding = PaddingValues(
                        start = baseSide,
                        end = baseSide,
                        top = headerReserve,
                        bottom = navBottom + if (batchState.selectionMode) 96.dp else 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (batchState.selectionMode) {
                        item(key = "batch_header") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = tr("detail.list.selected_count", batchState.selectedIds.size),
                                        style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ActionCapsule(
                                            label = tr("common.select_all"),
                                            onClick = { batchState.selectAll(results.map { it.id }) },
                                        )
                                        ActionCapsule(
                                            label = tr("common.cancel"),
                                            onClick = { batchState.exit() },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "quick_filter_presets") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .overScrollHorizontal()
                                .horizontalScroll(rememberScrollState(), overscrollEffect = null),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ActionCapsule(
                                label = if (criteria.activeFilterCount > 0) {
                                    tr("detail.search.filter_count", criteria.activeFilterCount)
                                } else {
                                    tr("common.filter")
                                },
                                selected = criteria.activeFilterCount > 0,
                                onClick = {
                                    focusManager.clearFocus()
                                    keyboard?.hide()
                                    showFilterSheet = true
                                },
                            )
                            ActionCapsule(
                                label = tr("detail.search.only_refund"),
                                selected = onlyRefunds,
                                onClick = { onlyRefunds = !onlyRefunds },
                            )
                            if (criteria.activeFilterCount > 0 || onlyRefunds) {
                                ActionCapsule(
                                    label = tr("detail.search.save_preset"),
                                    onClick = {
                                        presetNameState.setTextAndPlaceCursorAtEnd("")
                                        showSavePresetDialog = true
                                    },
                                )
                            }
                            savedPresets.forEach { preset ->
                                ActionCapsule(
                                    label = preset.name,
                                    onClick = {
                                        onlyRefunds = preset.onlyRefunds
                                        criteria = DetailFilterCriteria(
                                            detailTypes = preset.detailTypes,
                                            accountIds = if (preset.accountIds.isEmpty() && initialAccountId != null && initialAccountId > 0L) {
                                                setOf(initialAccountId)
                                            } else {
                                                preset.accountIds
                                            },
                                            smallTypeIds = preset.smallTypeIds,
                                            tagIds = preset.tagIds,
                                            shopIds = preset.shopIds,
                                        )
                                    },
                                )
                            }
                        }
                    }

                    if (trimmed.isEmpty() && searchHistory.isNotEmpty()) {
                        item(key = "history") {
                            CardSection(title = tr("detail.search.history")) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .overScrollHorizontal()
                                        .horizontalScroll(rememberScrollState(), overscrollEffect = null),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    searchHistory.forEach { term ->
                                        ActionCapsule(
                                            label = term,
                                            onClick = { queryState.setTextAndPlaceCursorAtEnd(term) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if ((trimmed.isNotEmpty() || criteria.activeFilterCount > 0 || onlyRefunds) && results.isEmpty()) {
                        item(key = "empty") {
                            Card(
                                Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Text(
                                    text = tr("detail.search.empty"),
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    } else if (dayGroups.isNotEmpty()) {
                        items(dayGroups, key = { it.date.toString() }) { group ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = group.date.format(dayFmt),
                                        style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    Text(
                                        text = tr(
                                            "detail.list.day_summary",
                                            Money.format(group.incomeCents, baseCode, showSymbol = false, hidden = amountsHidden),
                                            Money.format(group.expenseCents, baseCode, showSymbol = false, hidden = amountsHidden),
                                        ),
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                                Card(
                                    Modifier.fillMaxWidth(),
                                    cornerRadius = AppCardRadius,
                                    insideMargin = PaddingValues(0.dp),
                                    showDividers = LocalDividerConfig.current.showDetail,
                                ) {
                                    group.items.forEach { d ->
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
                                            selectionMode = batchState.selectionMode,
                                            selected = d.id in batchState.selectedIds,
                                            showUnreconciledDot = dataDisplay.detailStyle.showCheckState && d.id !in reconciledIds,
                                            onClick = {
                                                if (batchState.selectionMode) {
                                                    batchState.toggle(d.id)
                                                } else {
                                                    recordHistory(trimmed)
                                                    focusManager.clearFocus()
                                                    keyboard?.hide()
                                                    if (linkPriorityView && isLinked) {
                                                        onOpenLink(d.linkId, d.id)
                                                    } else {
                                                        onEditDetail(d.id)
                                                    }
                                                }
                                            },
                                            onLongClick = {
                                                if (batchState.selectionMode) {
                                                    batchState.toggle(d.id)
                                                } else {
                                                    focusManager.clearFocus()
                                                    keyboard?.hide()
                                                    batchState.enter(d.id)
                                                }
                                            },
                                        )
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
                backdrop = if (blurActive) resultsBackdrop else null,
                visible = batchState.selectionMode,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    AppDialog(
        show = showSavePresetDialog,
        title = tr("detail.search.save_preset_title"),
        onDismissRequest = { showSavePresetDialog = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTextField(
                state = presetNameState,
                label = tr("detail.search.save_preset_hint"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            DialogActionRow(
                onDismiss = { showSavePresetDialog = false },
                onConfirm = {
                    val clean = presetNameState.text.toString().trim()
                    if (clean.isNotEmpty()) {
                        savedPresets = DetailMediaAndFilterStore.saveFilterPreset(
                            context,
                            SavedFilterPreset(
                                id = "preset_${System.currentTimeMillis()}",
                                name = clean,
                                detailTypes = criteria.detailTypes,
                                accountIds = criteria.accountIds,
                                smallTypeIds = criteria.smallTypeIds,
                                tagIds = criteria.tagIds,
                                shopIds = criteria.shopIds,
                                onlyRefunds = onlyRefunds,
                            ),
                        )
                        showSavePresetDialog = false
                    }
                },
            )
        }
    }

    DetailFilterSheet(
        show = showFilterSheet,
        initial = criteria,
        accounts = accounts,
        smallCategories = smallCategories,
        tags = tags,
        shops = shops,
        onApply = { criteria = it },
        onDismiss = { showFilterSheet = false },
    )

    DetailBatchOverlays(
        state = batchState,
        detailRepository = detailRepository,
        books = books,
        accounts = accounts,
        tags = tags,
        shops = shops,
        currentBookId = currentBook?.id ?: 1L,
        onShowNotice = onShowNotice,
        onOpenLink = onOpenLink,
    )
}
