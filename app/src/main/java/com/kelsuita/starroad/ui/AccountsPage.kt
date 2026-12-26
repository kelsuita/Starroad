package com.kelsuita.starroad.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelsuita.starroad.data.AccountExtrasStore
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.AccountGroupEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.AccountLinkRules
import com.kelsuita.starroad.domain.CreditShareSummary
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.NetAssetsSummary
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.menu.OverlayIconDropdownMenu
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private data class AccountDisplayGroup(
    val key: Long,
    val title: String,
    val accounts: List<AccountEntity>,
    val totalCents: Long,
    val initialClosed: Boolean,
    val persistedGroupId: Long?,
)

@Composable
internal fun AccountsPage(
    accounts: List<AccountEntity>,
    accountGroups: List<AccountGroupEntity>,
    allDetails: List<DetailEntity> = emptyList(),
    balances: Map<Long, Long>,
    currencies: Map<Int, CurrencyEntity>,
    baseCurrencyId: Int = 0,
    netAssets: NetAssetsSummary,
    amountsHidden: Boolean,
    accountSortMode: Int,
    creditCardAutoSort: Boolean = false,
    pendingReimburseCents: Long = 0L,
    pendingReimburseCount: Int = 0,
    showReimburseEntry: Boolean = true,
    coverRelPath: String? = null,
    coverTextDark: Boolean = false,
    onCoverClick: () -> Unit = {},
    onOpenReimbursement: () -> Unit = {},
    onToggleAmountsHidden: () -> Unit,
    onSetGroupClosed: (Long, Boolean) -> Unit,
    onOpenAddAccount: () -> Unit,
    onOpenSortAccounts: () -> Unit,
    onOpenAccountDetail: (Long) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    // Official Miuix 0.9.5-rc06 MainPage dual-backdrop structure:
    // - pageBackdrop records the whole Scaffold (top bar + content) for sibling popups (GlassIconDropdownMenu).
    // - contentBackdrop records the scrollable body for GlassTopAppBar so the bar never samples itself.
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val contentBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val isScrolled by remember(listState, scrollBehavior) {
        derivedStateOf { listState.canScrollBackward || scrollBehavior.state.overscrollOffset < -1f }
    }

    // Ephemeral fallback map for synthetic groups (like Hidden) not backed by account_group table.
    val ephemeralExpanded = remember { mutableStateMapOf<Long, Boolean>() }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showHiddenSheet by remember { mutableStateOf(false) }
    var showAssetTrendSheet by remember { mutableStateOf(false) }
    val searchState = rememberTextFieldState()
    val moreAnchor = rememberGlassPopupAnchor()

    val displayGroups = remember(accounts, accountGroups, balances, currencies, accountSortMode, creditCardAutoSort) {
        buildAccountGroups(accounts, accountGroups, balances, currencies, accountSortMode, creditCardAutoSort)
    }
    val hiddenAccounts = remember(accounts) {
        accounts.filter { it.isDeleted == 0 && it.isHidden != 0 }
    }
    val allActiveAccounts = remember(accounts) {
        accounts.filter { it.isDeleted == 0 }
    }

    fun isGroupExpanded(group: AccountDisplayGroup): Boolean =
        if (group.persistedGroupId != null) !group.initialClosed
        else ephemeralExpanded[group.key] ?: !group.initialClosed

    fun toggleAllGroups() {
        val anyCollapsed = displayGroups.any { !isGroupExpanded(it) }
        val targetExpanded = anyCollapsed
        displayGroups.forEach { group ->
            if (group.persistedGroupId != null) {
                onSetGroupClosed(group.persistedGroupId, !targetExpanded)
            } else {
                ephemeralExpanded[group.key] = targetExpanded
            }
        }
    }

    val moreEntries = remember(com.kelsuita.starroad.data.Languages.current, displayGroups) {
        listOf(
            DropdownEntry(
                listOf(
                    DropdownItem(text = tr("account.title_new"), onClick = onOpenAddAccount),
                    DropdownItem(text = tr("accounts.menu.asset_trend"), onClick = { showAssetTrendSheet = true }),
                    DropdownItem(text = tr("account.sort.title"), onClick = onOpenSortAccounts),
                    DropdownItem(text = tr("accounts.menu.hidden"), onClick = { showHiddenSheet = true }),
                    DropdownItem(text = tr("accounts.menu.expand_toggle"), onClick = ::toggleAllGroups),
                ),
            ),
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier),
            containerColor = pageBackground,
            topBar = {
                StarroadTopAppBar(
                    title = tr("accounts.title"),
                    glass = blurActive,
                    pageBackground = pageBackground,
                    backdrop = contentBackdrop,
                    isContentScrolled = isScrolled,
                    scrollBehavior = scrollBehavior,
                    actions = {
                        TopBarIconButton(
                            onClick = {
                                searchState.setTextAndPlaceCursorAtEnd("")
                                showSearchSheet = true
                            },
                            icon = iconSearch,
                            contentDescription = tr("accounts.menu.search"),
                        )
                        val isTopBarGlass = LocalTopBarGlass.current
                        if (isTopBarGlass) {
                            // Official Miuix example (MainPageTopBarActions): GlassIconButton + glassPopupAnchor;
                            // anchor cornerRadius uses GlassTopAppBarDefaults.ButtonSize / 2.
                            GlassIconButton(
                                onClick = { showMoreMenu = !showMoreMenu },
                                modifier = Modifier.glassPopupAnchor(
                                    anchor = moreAnchor,
                                    cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                                    floating = true,
                                ),
                                content = {
                                    Icon(
                                        imageVector = iconMore,
                                        contentDescription = tr("common.more"),
                                        tint = MiuixTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(28.dp).glassPopupAnchorContent(moreAnchor),
                                    )
                                },
                            )
                        } else {
                            // Blur off -> official non-glass OverlayIconDropdownMenu (regular menu).
                            OverlayIconDropdownMenu(
                                entries = moreEntries,
                                collapseOnSelection = true,
                            ) {
                                Icon(
                                    imageVector = iconMore,
                                    contentDescription = tr("common.more"),
                                    tint = MiuixTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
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
                val creditShares = remember(accounts, balances) {
                    accounts.filter { it.isDeleted == 0 && it.type == 2 }
                        .mapNotNull { acc ->
                            AccountLinkRules.computeCreditShare(acc, accounts, balances)?.let { acc.id to it }
                        }
                        .toMap()
                }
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
                        bottom = maxOf(innerPadding.calculateBottomPadding(), contentPadding.calculateBottomPadding()) + 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "accounts_cover") {
                        AccountsCoverCard(
                            netAssets = netAssets,
                            amountsHidden = amountsHidden,
                            coverRelPath = coverRelPath,
                            coverTextDark = coverTextDark,
                            onCoverClick = onCoverClick,
                            onToggleHidden = onToggleAmountsHidden,
                        )
                    }

                    if (showReimburseEntry && pendingReimburseCount > 0) {
                        item(key = "accounts_reimburse_entry") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                BasicComponent(
                                    title = tr("accounts.pending_reimburse", pendingReimburseCount),
                                    startAction = {
                                        ColoredSymbolBadge(iconAccounting, SettingsAccents.Green, sizeDp = 32, iconSizeDp = 18, cornerDp = 9)
                                    },
                                    endActions = {
                                        Text(
                                            Money.format(pendingReimburseCents, hidden = amountsHidden),
                                            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                            color = SettingsAccents.Orange,
                                        )
                                    },
                                    onClick = onOpenReimbursement,
                                )
                            }
                        }
                    }

                    if (displayGroups.isEmpty()) {
                        item(key = "accounts_empty") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ColoredSymbolBadge(
                                        icon = iconAccounts,
                                        color = MiuixTheme.colorScheme.tertiaryContainer,
                                        tint = MiuixTheme.colorScheme.onTertiaryContainer,
                                        sizeDp = 44,
                                        iconSizeDp = 24,
                                        cornerDp = 12,
                                    )
                                    Text(
                                        text = tr("accounts.empty_title"),
                                        style = MiuixTheme.textStyles.headline2,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = tr("accounts.empty_summary"),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    } else {
                        items(displayGroups, key = { it.key }) { group ->
                            val expanded = isGroupExpanded(group)
                            val toggle: (Boolean) -> Unit = { target ->
                                if (group.persistedGroupId != null) {
                                    onSetGroupClosed(group.persistedGroupId, !target)
                                } else {
                                    ephemeralExpanded[group.key] = target
                                }
                            }
                            AccountExpandableGroupCard(
                                group = group,
                                expanded = expanded,
                                amountsHidden = amountsHidden,
                                balances = balances,
                                currencies = currencies,
                                creditShares = creditShares,
                                onToggle = { toggle(!expanded) },
                                onAccountClick = onOpenAccountDetail,
                            )
                        }
                    }
                }
            }
        }
        }

        if (blurActive) {
            GlassIconDropdownMenu(
                show = showMoreMenu,
                onDismissRequest = { showMoreMenu = false },
                anchor = moreAnchor,
                anchorContent = {
                    Icon(iconMore, contentDescription = null, modifier = Modifier.size(28.dp))
                },
                entries = moreEntries,
                // Must sample the sibling page-level backdrop recorded on Scaffold (not the outer
                // app-level LocalModalBackdrop, which records this popup's own subtree and would
                // trigger self-sampling guard and lose blur/fill). Matches official Miuix MainPage.
                backdrop = pageBackdrop,
                collapseOnSelection = true,
            )
        }
    }

    AppBottomSheet(
        show = showAssetTrendSheet,
        title = tr("accounts.trend.title"),
        onDismissRequest = { showAssetTrendSheet = false },
    ) { p ->
        var trendMode by remember { mutableIntStateOf(0) } // 0 net, 1 assets, 2 liabilities, 3 account
        var trendAccountId by remember { mutableLongStateOf(0L) }
        val baseCode = currencies[baseCurrencyId]?.code ?: "CNY"
        val triple = remember(accounts, balances, currencies, baseCurrencyId, netAssets.netAssetsCents, allDetails) {
            AccountExtrasStore.computeAssetsLiabilitiesMonthlyTrend(
                accounts = accounts,
                balances = balances,
                currencies = currencies,
                baseCurrencyId = baseCurrencyId,
                allDetails = allDetails,
                months = 12,
            )
        }
        val activeAccounts = remember(accounts) { accounts.filter { it.isDeleted == 0 } }
        val selectedTrendAccount = activeAccounts.firstOrNull { it.id == trendAccountId }
        val points = remember(trendMode, trendAccountId, triple, allDetails, balances, currencies, baseCurrencyId) {
            when (trendMode) {
                1 -> triple.first
                2 -> triple.second
                3 -> {
                    if (trendAccountId <= 0L) {
                        emptyList()
                    } else {
                        val acc = activeAccounts.firstOrNull { it.id == trendAccountId }
                        val accRate = currencies[acc?.currencyId ?: 0]?.rate?.takeIf { it > 0.0 } ?: 1.0
                        val baseRate = currencies[baseCurrencyId]?.rate?.takeIf { it > 0.0 } ?: 1.0
                        AccountExtrasStore.computeAccountMonthlyTrend(
                            accountId = trendAccountId,
                            currentBalanceCents = balances[trendAccountId] ?: 0L,
                            allDetails = allDetails,
                            months = 12,
                        ).map { (label, v) -> label to Money.convert(v, accRate, baseRate) }
                    }
                }
                else -> triple.third
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    0 to tr("accounts.trend.net"),
                    1 to tr("accounts.trend.assets"),
                    2 to tr("accounts.trend.liabilities"),
                    3 to tr("accounts.trend.account"),
                ).forEach { (mode, label) ->
                    ActionCapsule(
                        label = label,
                        selected = trendMode == mode,
                        onClick = {
                            trendMode = mode
                            if (mode == 3 && trendAccountId == 0L) {
                                trendAccountId = activeAccounts.firstOrNull()?.id ?: 0L
                            }
                        },
                    )
                }
            }
            if (trendMode == 3 && activeAccounts.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    activeAccounts.forEach { acc ->
                        ActionCapsule(
                            label = acc.name,
                            selected = trendAccountId == acc.id,
                            onClick = { trendAccountId = acc.id },
                        )
                    }
                }
            }
            if (points.isEmpty()) {
                Text(
                    text = tr("accounts.trend.empty"),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                BalanceTrendLineChart(
                    points = points,
                    lineColor = when (trendMode) {
                        2 -> SettingsAccents.Red
                        else -> MiuixTheme.colorScheme.primary
                    },
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                )
                val latest = points.lastOrNull()?.second ?: 0L
                val summary = when (trendMode) {
                    1 -> tr("accounts.trend.assets_summary", Money.format(latest, baseCode, hidden = amountsHidden))
                    2 -> tr("accounts.trend.liabilities_summary", Money.format(latest, baseCode, hidden = amountsHidden))
                    3 -> tr(
                        "accounts.trend.account_summary",
                        selectedTrendAccount?.name.orEmpty(),
                        Money.format(latest, baseCode, hidden = amountsHidden),
                    )
                    else -> tr("accounts.trend.net_summary", Money.format(latest, baseCode, hidden = amountsHidden))
                }
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }

    AppBottomSheet(
        show = showSearchSheet,
        title = tr("accounts.menu.search"),
        onDismissRequest = { showSearchSheet = false },
    ) { sheetPadding ->
        val query = searchState.text.toString().trim().lowercase()
        val matched = remember(allActiveAccounts, query) {
            if (query.isEmpty()) allActiveAccounts
            else allActiveAccounts.filter { acc ->
                acc.name.lowercase().contains(query) ||
                    (acc.remark?.lowercase()?.contains(query) == true) ||
                    (acc.cardNum?.lowercase()?.contains(query) == true)
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.64f)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetTextField(
                state = searchState,
                label = tr("accounts.search.placeholder"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                if (matched.isEmpty()) {
                    item(key = "search_empty") {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(tr("picker.empty"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                    }
                } else {
                    items(matched, key = { it.id }) { acc ->
                        val code = currencies[acc.currencyId]?.code ?: "CNY"
                        val bal = balances[acc.id] ?: 0L
                        val summary = listOfNotNull(
                            acc.remark?.takeIf { it.isNotBlank() },
                            acc.cardNum?.takeIf { it.isNotBlank() },
                        ).joinToString(" · ").ifEmpty { null }
                        BasicComponent(
                            modifier = Modifier.alpha(if (acc.isRecordNetAssets == 0) 0.5f else 1f),
                            title = acc.name,
                            summary = summary,
                            startAction = {
                                ColoredSymbolBadge(
                                    icon = if (acc.type == 2) iconBankCard else iconWallet,
                                    color = accountBadgeColor(acc.type),
                                    sizeDp = 32,
                                    iconSizeDp = 16,
                                    cornerDp = 9,
                                )
                            },
                            endActions = {
                                Text(
                                    text = Money.format(bal, currencyCode = code, hidden = amountsHidden),
                                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                    color = MiuixTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            },
                            onClick = {
                                showSearchSheet = false
                                onOpenAccountDetail(acc.id)
                            },
                        )
                    }
                }
            }
        }
    }

    AppBottomSheet(
        show = showHiddenSheet,
        title = tr("accounts.menu.hidden"),
        onDismissRequest = { showHiddenSheet = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.60f)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
        ) {
            if (hiddenAccounts.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(tr("accounts.hidden.empty"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(hiddenAccounts, key = { it.id }) { acc ->
                        val code = currencies[acc.currencyId]?.code ?: "CNY"
                        val bal = balances[acc.id] ?: 0L
                        val summary = listOfNotNull(
                            acc.remark?.takeIf { it.isNotBlank() },
                            acc.cardNum?.takeIf { it.isNotBlank() },
                        ).joinToString(" · ").ifEmpty { null }
                        BasicComponent(
                            modifier = Modifier.alpha(if (acc.isRecordNetAssets == 0) 0.5f else 1f),
                            title = acc.name,
                            summary = summary,
                            startAction = {
                                ColoredSymbolBadge(
                                    icon = if (acc.type == 2) iconBankCard else iconWallet,
                                    color = accountBadgeColor(acc.type),
                                    sizeDp = 32,
                                    iconSizeDp = 16,
                                    cornerDp = 9,
                                )
                            },
                            endActions = {
                                Text(
                                    text = Money.format(bal, currencyCode = code, hidden = amountsHidden),
                                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                    color = MiuixTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            },
                            onClick = {
                                showHiddenSheet = false
                                onOpenAccountDetail(acc.id)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountExpandableGroupCard(
    group: AccountDisplayGroup,
    expanded: Boolean,
    amountsHidden: Boolean,
    balances: Map<Long, Long>,
    currencies: Map<Int, CurrencyEntity>,
    creditShares: Map<Long, CreditShareSummary> = emptyMap(),
    onToggle: () -> Unit,
    onAccountClick: (Long) -> Unit,
) {
    val headerTitle = if (expanded) {
        group.title
    } else {
        tr("accounts.group.collapsed_count", group.title, group.accounts.size)
    }
    val stateLabel = tr(if (expanded) "accounts.expanded_state" else "accounts.collapsed_state")
    // One single Miuix Card(insideMargin = 0) holds header + MiuixExpandableContent
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(0.dp),
    ) {
        BasicComponent(
            modifier = Modifier.semantics {
                stateDescription = stateLabel
                if (expanded) {
                    collapse {
                        onToggle()
                        true
                    }
                } else {
                    expand {
                        onToggle()
                        true
                    }
                }
            },
            title = headerTitle,
            onClick = onToggle,
            endActions = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = Money.format(group.totalCents, hidden = amountsHidden),
                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(6.dp))
                    // Miuix chevron arrow in onSurfaceVariantSummary
                    MiuixExpandArrow(
                        expanded = expanded,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            },
        )
        MiuixExpandableContent(expanded = expanded) {
            group.accounts.forEachIndexed { index, account ->
                val cur = currencies[account.currencyId]
                val code = cur?.code ?: "CNY"
                val bal = balances[account.id] ?: 0L
                val summaryParts = buildList {
                    if (!account.remark.isNullOrBlank()) add(account.remark)
                    if (!account.cardNum.isNullOrBlank()) add(account.cardNum)
                    if (account.type == 2) {
                        val share = creditShares[account.id]
                        val effLimit = share?.effectiveLimitCents ?: account.creditLimitCents
                        if (effLimit > 0L) {
                            val avail = share?.availableLimitCents ?: (effLimit + bal)
                            add(tr("accounts.credit_available", Money.format(avail, code, hidden = amountsHidden)))
                            if (share?.isShared == true) add(tr("accounts.credit_shared_badge"))
                        }
                    }
                    if (account.isRecordNetAssets == 0) add(tr("accounts.not_in_net_assets"))
                }
                val summaryText = summaryParts.joinToString(" · ").ifEmpty { null }
                BasicComponent(
                    modifier = Modifier.alpha(if (account.isRecordNetAssets == 0) 0.5f else 1f),
                    title = account.name,
                    summary = summaryText,
                    startAction = {
                        ColoredSymbolBadge(
                            icon = if (account.type == 2) iconBankCard else iconWallet,
                            color = accountBadgeColor(account.type),
                            sizeDp = 34,
                            iconSizeDp = 18,
                            cornerDp = 10,
                        )
                    },
                    endActions = {
                        Text(
                            text = Money.format(bal, currencyCode = code, hidden = amountsHidden),
                            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                            color = MiuixTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    },
                    onClick = { onAccountClick(account.id) },
                )
            }
        }
    }
}

@Composable
private fun AccountsCoverCard(
    netAssets: NetAssetsSummary,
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
                if (file.isFile) runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
                else null
            }
        }
    }
    val fg = if (coverTextDark) Color(0xFF1B2340) else Color.White
    val fgSub = if (coverTextDark) Color(0xFF1B2340).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.85f)
    val scrim = if (coverTextDark) {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.68f)))
    } else {
        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.14f), Color.Black.copy(alpha = 0.44f)))
    }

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
                        .background(Brush.linearGradient(colors = listOf(Color(0xFF182240), Color(0xFF324D8E)))),
                )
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = tr("accounts.net_assets"),
                            style = MiuixTheme.textStyles.body2,
                            color = fgSub,
                        )
                        IconButton(onClick = onToggleHidden, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = if (amountsHidden) iconHide else iconShow,
                                contentDescription = tr(if (amountsHidden) "common.show_amount" else "common.hide_amount"),
                                tint = fg.copy(alpha = 0.9f),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Text(
                        text = Money.format(netAssets.netAssetsCents, hidden = amountsHidden),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("accounts.total_assets"),
                                style = MiuixTheme.textStyles.footnote1,
                                color = fgSub,
                            )
                            Text(
                                text = Money.format(netAssets.totalAssetsCents, hidden = amountsHidden),
                                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                                color = fg,
                                maxLines = 1,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("accounts.total_liabilities"),
                                style = MiuixTheme.textStyles.footnote1,
                                color = fgSub,
                            )
                            Text(
                                text = Money.format(netAssets.totalLiabilitiesCents, hidden = amountsHidden),
                                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                                color = fg,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun accountBadgeColor(type: Int): Color = when (type) {
    0 -> SettingsAccents.Green
    1 -> SettingsAccents.Blue
    2 -> SettingsAccents.Red
    3 -> SettingsAccents.Teal
    4 -> SettingsAccents.Orange
    5 -> SettingsAccents.Purple
    7 -> Color(0xFFE65100)
    else -> SettingsAccents.Gray
}

private fun groupNameForType(type: Int): String = when (type) {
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

private fun buildAccountGroups(
    accounts: List<AccountEntity>,
    persistedGroups: List<AccountGroupEntity>,
    balances: Map<Long, Long>,
    currencies: Map<Int, CurrencyEntity>,
    sortMode: Int,
    creditCardAutoSort: Boolean = false,
): List<AccountDisplayGroup> {
    val active = accounts.filter { it.isDeleted == 0 }
    if (active.isEmpty()) return emptyList()

    val todayDay = java.time.LocalDate.now().dayOfMonth
    fun daysUntilDay(day: Int): Int {
        if (day !in 1..31) return Int.MAX_VALUE
        return if (day >= todayDay) day - todayDay else (31 - todayDay) + day
    }

    fun sortItems(items: List<AccountEntity>, groupType: Int? = null): List<AccountEntity> {
        if (creditCardAutoSort && groupType == 2) {
            return items.sortedWith(
                compareBy<AccountEntity> { daysUntilDay(it.repayDate) }
                    .thenBy { daysUntilDay(it.billingDate) }
                    .thenBy { it.sortOrder }
                    .thenBy { it.id },
            )
        }
        return when (sortMode) {
            1 -> items.sortedByDescending { balances[it.id] ?: 0L }
            2 -> items.sortedBy { balances[it.id] ?: 0L }
            else -> items.sortedWith(compareBy<AccountEntity> { it.sortOrder }.thenBy { it.id })
        }
    }

    val visible = active.filter { it.isHidden == 0 }
    val hidden = active.filter { it.isHidden != 0 }
    val groupMap = persistedGroups.associateBy { it.id }

    fun totalInCny(items: List<AccountEntity>): Long = items
        .filter { it.isRecordNetAssets != 0 }
        .sumOf { acc ->
            val raw = balances[acc.id] ?: 0L
            if (acc.currencyId == 0) raw
            else Money.convertToBaseCents(raw, currencies[acc.currencyId]?.rate ?: 1.0)
        }

    val byType = visible.groupBy { it.type }
    val sortedTypes = byType.keys.sortedBy { type ->
        groupMap[accountGroupKeyForType(type)]?.sortOrder ?: (type.toLong() + 1000L)
    }

    val result = mutableListOf<AccountDisplayGroup>()
    for (type in sortedTypes) {
        val list = byType[type].orEmpty()
        if (list.isEmpty()) continue
        val meta = groupMap[accountGroupKeyForType(type)]
        result += AccountDisplayGroup(
            key = type.toLong(),
            title = meta?.name?.takeIf { it.isNotBlank() } ?: groupNameForType(type),
            accounts = sortItems(list, groupType = type),
            totalCents = totalInCny(list),
            initialClosed = (meta?.isClosed ?: 0) != 0,
            persistedGroupId = meta?.id,
        )
    }
    if (hidden.isNotEmpty()) {
        result += AccountDisplayGroup(
            key = -999L,
            title = tr("accounts.group.hidden"),
            accounts = sortItems(hidden),
            totalCents = totalInCny(hidden),
            initialClosed = true,
            persistedGroupId = null,
        )
    }
    return result
}
