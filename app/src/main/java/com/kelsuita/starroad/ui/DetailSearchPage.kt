package com.kelsuita.starroad.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * Standard Miuix SearchBar + InputField search page (NOT full-screen GlassSearchOverlay per §5.2).
 */
@Composable
internal fun DetailSearchPage(
    currentBook: BookEntity?,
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
    dataDisplay: DataDisplayConfig = DataDisplayConfig(),
    amountsHidden: Boolean,
    initialHistory: List<String> = emptyList(),
    onSaveHistory: (List<String>) -> Unit = {},
    onBack: () -> Unit,
    onEditDetail: (Long) -> Unit,
    onOpenLink: (Long, Long?) -> Unit = { _, _ -> },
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
    var criteria by remember { mutableStateOf(DetailFilterCriteria()) }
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
    val dayGroups = remember(results) {
        if (results.isEmpty()) emptyList() else DetailFilterEngine.groupByDay(results)
    }
    val dayFmt = remember(com.kelsuita.starroad.data.Languages.current) {
        DateTimeFormatter.ofPattern("yyyy-MM-dd EEEE", Locale.getDefault())
    }
    val accountNames = remember(accounts) { accounts.associate { it.id to it.name } }
    val memberNames = remember(members) { members.associate { it.id to it.name } }
    val baseCode = currencies[currentBook?.currencyId ?: 0]?.code ?: "CNY"

    DisposableEffect(Unit) {
        onDispose {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("detail.search.title"),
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
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .padding(top = innerPadding.calculateTopPadding())
                .imePadding(),
        ) {
            CenteredContentBox {
                Column(modifier = Modifier.fillMaxSize()) {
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
                            bottom = 16.dp + navBarBottomPadding(),
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (query.isBlank() && searchHistory.isNotEmpty()) {
                            item(key = "history") {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    SmallTitle(tr("detail.search.history"), insideMargin = PaddingValues(bottom = 6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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
                                                accountIds = preset.accountIds,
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
                                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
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
                                                showUnreconciledDot = dataDisplay.detailStyle.showCheckState && d.id !in reconciledIds,
                                                onClick = {
                                                    if (linkPriorityView && isLinked) {
                                                        onOpenLink(d.linkId, d.id)
                                                    } else {
                                                        onEditDetail(d.id)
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
}
