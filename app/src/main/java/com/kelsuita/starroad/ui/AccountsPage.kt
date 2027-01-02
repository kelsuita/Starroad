package com.kelsuita.starroad.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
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
import com.kelsuita.starroad.data.AccountListDisplayOptions
import com.kelsuita.starroad.data.AccountPageModuleIds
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
import top.yukonga.miuix.kmp.preference.SwitchPreference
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
    allAccounts: List<AccountEntity> = accounts,
    accountGroups: List<AccountGroupEntity>,
    allDetails: List<DetailEntity> = emptyList(),
    balances: Map<Long, Long>,
    currencies: Map<Int, CurrencyEntity>,
    baseCurrencyId: Int = 0,
    netAssets: NetAssetsSummary,
    amountsHidden: Boolean,
    accountSortMode: Int,
    creditCardAutoSort: Boolean = false,
    accountListDisplay: AccountListDisplayOptions = AccountListDisplayOptions(),
    onUpdateAccountListDisplay: (AccountListDisplayOptions) -> Unit = {},
    accountModuleOrder: List<String> = emptyList(),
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
    onOpenAssetReport: () -> Unit = {},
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
    var showDisplaySheet by remember { mutableStateOf(false) }
    val searchState = rememberTextFieldState()
    val moreAnchor = rememberGlassPopupAnchor()

    val baseCode = currencies[baseCurrencyId]?.code ?: "CNY"
    val displayGroups = remember(
        accounts,
        accountGroups,
        balances,
        currencies,
        baseCurrencyId,
        accountSortMode,
        creditCardAutoSort,
        com.kelsuita.starroad.data.Languages.current,
    ) {
        buildAccountGroups(
            accounts = accounts,
            persistedGroups = accountGroups,
            balances = balances,
            currencies = currencies,
            baseCurrencyId = baseCurrencyId,
            sortMode = accountSortMode,
            creditCardAutoSort = creditCardAutoSort,
        )
    }
    val hiddenAccounts = remember(accounts, balances) {
        accounts.filter { it.isDeleted == 0 && isAccountEffectivelyHidden(it, balances[it.id] ?: 0L) }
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
                    DropdownItem(
                        text = tr("accounts.menu.search"),
                        onClick = {
                            searchState.setTextAndPlaceCursorAtEnd("")
                            showSearchSheet = true
                        },
                    ),
                    DropdownItem(text = tr("accounts.menu.hidden"), onClick = { showHiddenSheet = true }),
                    DropdownItem(text = tr("accounts.menu.display_items"), onClick = { showDisplaySheet = true }),
                    DropdownItem(text = tr("account.sort.title"), onClick = onOpenSortAccounts),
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
                    fadeTitleWithGlassRail = true,
                    actions = {
                        TopBarIconButton(
                            onClick = onOpenAddAccount,
                            icon = iconAdd,
                            contentDescription = tr("account.title_new"),
                        )
                        TopBarIconButton(
                            onClick = onOpenAssetReport,
                            icon = iconChart,
                            contentDescription = tr("asset_report.title"),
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
                                    modifier = Modifier.size(24.dp),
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
                val creditShares = remember(accounts, allAccounts, balances) {
                    accounts.filter { it.isDeleted == 0 && it.type == 2 }
                        .mapNotNull { acc ->
                            AccountLinkRules.computeCreditShare(acc, allAccounts, balances)?.let { acc.id to it }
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
                        bottom = maxOf(
                            innerPadding.calculateBottomPadding(),
                            contentPadding.calculateBottomPadding(),
                            navBarBottomPadding(),
                        ) + 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val visibleGroups = displayGroups.filter { it.key != HIDDEN_GROUP_KEY }
                    val hiddenGroup = displayGroups.firstOrNull { it.key == HIDDEN_GROUP_KEY }
                    val orderedSections = AccountPageModuleIds.normalize(
                        accountModuleOrder,
                        visibleGroups.map { accountGroupOrderId(it) },
                    )
                    orderedSections.forEach { sectionId ->
                        when {
                            sectionId == AccountPageModuleIds.COVER -> if (accountListDisplay.showCover) {
                                item(key = "accounts_cover") {
                                    AccountsCoverCard(
                                        netAssets = netAssets,
                                        baseCurrencyCode = baseCode,
                                        amountsHidden = amountsHidden,
                                        coverRelPath = coverRelPath,
                                        coverTextDark = coverTextDark,
                                        onCoverClick = onCoverClick,
                                        onToggleHidden = onToggleAmountsHidden,
                                    )
                                }
                            }
                            sectionId == AccountPageModuleIds.REIMBURSE -> if (showReimburseEntry && pendingReimburseCount > 0) {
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
                                                    Money.format(pendingReimburseCents, currencyCode = baseCode, hidden = amountsHidden),
                                                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                                    color = SettingsAccents.Orange,
                                                )
                                            },
                                            onClick = onOpenReimbursement,
                                        )
                                    }
                                }
                            }
                            else -> {
                                val groupId = AccountPageModuleIds.groupId(sectionId)
                                val group = visibleGroups.firstOrNull { accountGroupOrderId(it) == groupId }
                                if (group != null) {
                                    item(key = group.key) {
                                        AccountExpandableGroupCard(
                                            group = group,
                                            baseCurrencyCode = baseCode,
                                            expanded = isGroupExpanded(group),
                                            amountsHidden = amountsHidden,
                                            balances = balances,
                                            currencies = currencies,
                                            creditShares = creditShares,
                                            display = accountListDisplay,
                                            onToggle = {
                                                val target = !isGroupExpanded(group)
                                                if (group.persistedGroupId != null) {
                                                    onSetGroupClosed(group.persistedGroupId, !target)
                                                } else {
                                                    ephemeralExpanded[group.key] = target
                                                }
                                            },
                                            onAccountClick = onOpenAccountDetail,
                                        )
                                    }
                                }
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
                    }
                    hiddenGroup?.let { group ->
                        item(key = group.key) {
                            AccountExpandableGroupCard(
                                group = group,
                                baseCurrencyCode = baseCode,
                                expanded = isGroupExpanded(group),
                                amountsHidden = amountsHidden,
                                balances = balances,
                                currencies = currencies,
                                creditShares = creditShares,
                                display = accountListDisplay,
                                onToggle = { ephemeralExpanded[group.key] = !isGroupExpanded(group) },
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
        show = showSearchSheet,
        title = tr("accounts.menu.search"),
        progressiveBlur = false,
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
            LazyColumn(overscrollEffect = null, modifier = Modifier.fillMaxWidth().weight(1f, fill = false).overScrollVertical()) {
                if (matched.isEmpty()) {
                    item(key = "search_empty") {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(tr("picker.empty"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                    }
                } else {
                    itemsIndexed(matched, key = { _, it -> it.id }) { idx, acc ->
                        val showAccountDividers = LocalDividerConfig.current.showAccount
                        val code = currencies[acc.currencyId]?.code ?: "CNY"
                        val bal = balances[acc.id] ?: 0L
                        val expireInfo = if (accountListDisplay.showExpire) formatAccountExpireBadge(acc) else null
                        val summary = listOfNotNull(
                            acc.remark?.takeIf { it.isNotBlank() && accountListDisplay.showRemark },
                            acc.cardNum?.takeIf { it.isNotBlank() && accountListDisplay.showCardNum },
                            expireInfo?.text,
                        ).joinToString(" · ").ifEmpty { null }
                        Column(Modifier.fillMaxWidth()) {
                            BasicComponent(
                                modifier = Modifier.alpha(if (acc.isRecordNetAssets == 0) 0.5f else 1f),
                                title = acc.name,
                                summary = summary,
                                startAction = {
                                    AccountIconBadge(account = acc, sizeDp = 32, cornerDp = 9)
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
                            if (showAccountDividers && idx < matched.lastIndex) {
                                ItemDivider()
                            }
                        }
                    }
                }
            }
        }
    }

    AppBottomSheet(
        show = showHiddenSheet,
        title = tr("accounts.menu.hidden"),
        progressiveBlur = false,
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
                LazyColumn(overscrollEffect = null, modifier = Modifier.fillMaxWidth().overScrollVertical()) {
                    itemsIndexed(hiddenAccounts, key = { _, it -> it.id }) { idx, acc ->
                        val showAccountDividers = LocalDividerConfig.current.showAccount
                        val code = currencies[acc.currencyId]?.code ?: "CNY"
                        val bal = balances[acc.id] ?: 0L
                        val expireInfo = if (accountListDisplay.showExpire) formatAccountExpireBadge(acc) else null
                        val summary = listOfNotNull(
                            acc.remark?.takeIf { it.isNotBlank() && accountListDisplay.showRemark },
                            acc.cardNum?.takeIf { it.isNotBlank() && accountListDisplay.showCardNum },
                            expireInfo?.text,
                        ).joinToString(" · ").ifEmpty { null }
                        Column(Modifier.fillMaxWidth()) {
                            BasicComponent(
                                modifier = Modifier.alpha(if (acc.isRecordNetAssets == 0) 0.5f else 1f),
                                title = acc.name,
                                summary = summary,
                                startAction = {
                                    AccountIconBadge(account = acc, sizeDp = 32, cornerDp = 9)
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
                            if (showAccountDividers && idx < hiddenAccounts.lastIndex) {
                                ItemDivider()
                            }
                        }
                    }
                }
            }
        }
    }

    AppBottomSheet(
        show = showDisplaySheet,
        title = tr("accounts.menu.display_items"),
        progressiveBlur = false,
        onDismissRequest = { showDisplaySheet = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                SwitchPreference(
                    title = tr("accounts.display.only_current_book"),
                    checked = accountListDisplay.onlyCurrentBook,
                    onCheckedChange = { onUpdateAccountListDisplay(accountListDisplay.copy(onlyCurrentBook = it)) },
                )
                SwitchPreference(
                    title = tr("accounts.display.cover"),
                    checked = accountListDisplay.showCover,
                    onCheckedChange = { onUpdateAccountListDisplay(accountListDisplay.copy(showCover = it)) },
                )
                SwitchPreference(
                    title = tr("accounts.display.remark"),
                    checked = accountListDisplay.showRemark,
                    onCheckedChange = { onUpdateAccountListDisplay(accountListDisplay.copy(showRemark = it)) },
                )
                SwitchPreference(
                    title = tr("accounts.display.card_num"),
                    checked = accountListDisplay.showCardNum,
                    onCheckedChange = { onUpdateAccountListDisplay(accountListDisplay.copy(showCardNum = it)) },
                )
                SwitchPreference(
                    title = tr("accounts.display.credit_available"),
                    checked = accountListDisplay.showCreditAvailable,
                    onCheckedChange = { onUpdateAccountListDisplay(accountListDisplay.copy(showCreditAvailable = it)) },
                )
                SwitchPreference(
                    title = tr("accounts.display.expire"),
                    checked = accountListDisplay.showExpire,
                    onCheckedChange = { onUpdateAccountListDisplay(accountListDisplay.copy(showExpire = it)) },
                )
                SwitchPreference(
                    title = tr("accounts.display.not_in_net_assets"),
                    checked = accountListDisplay.showNotInNetAssets,
                    onCheckedChange = { onUpdateAccountListDisplay(accountListDisplay.copy(showNotInNetAssets = it)) },
                )
            }
        }
    }
}

@Composable
private fun AccountExpandableGroupCard(
    group: AccountDisplayGroup,
    baseCurrencyCode: String = "CNY",
    expanded: Boolean,
    amountsHidden: Boolean,
    balances: Map<Long, Long>,
    currencies: Map<Int, CurrencyEntity>,
    creditShares: Map<Long, CreditShareSummary> = emptyMap(),
    display: AccountListDisplayOptions = AccountListDisplayOptions(),
    onToggle: () -> Unit,
    onAccountClick: (Long) -> Unit,
) {
    val headerTitle = if (expanded) {
        group.title
    } else {
        tr("accounts.group.collapsed_count", group.title, group.accounts.size)
    }
    val stateLabel = tr(if (expanded) "accounts.expanded_state" else "accounts.collapsed_state")
    val showAccountDividers = LocalDividerConfig.current.showAccount
    // One single Miuix Card(insideMargin = 0) holds header + MiuixExpandableContent
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(0.dp),
        showDividers = showAccountDividers,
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
                        text = Money.format(group.totalCents, currencyCode = baseCurrencyCode, hidden = amountsHidden),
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
        MiuixExpandableContent(expanded = expanded, showDividers = showAccountDividers) {
            group.accounts.forEachIndexed { index, account ->
                val cur = currencies[account.currencyId]
                val code = cur?.code ?: "CNY"
                val bal = balances[account.id] ?: 0L
                val summaryParts = buildList {
                    if (display.showRemark && !account.remark.isNullOrBlank()) add(account.remark)
                    if (display.showCardNum && !account.cardNum.isNullOrBlank()) add(account.cardNum)
                    if (display.showCreditAvailable && account.type == 2) {
                        val share = creditShares[account.id]
                        val effLimit = share?.effectiveLimitCents ?: account.creditLimitCents
                        if (effLimit > 0L) {
                            val avail = share?.availableLimitCents ?: (effLimit + bal)
                            add(tr("accounts.credit_available", Money.format(avail, code, hidden = amountsHidden)))
                            if (share?.isShared == true) add(tr("accounts.credit_shared_badge"))
                        }
                    }
                    if (display.showNotInNetAssets && account.isRecordNetAssets == 0) add(tr("accounts.not_in_net_assets"))
                }
                val summaryText = summaryParts.joinToString(" · ").ifEmpty { null }
                val expireInfo = if (display.showExpire) formatAccountExpireBadge(account) else null
                val expireColor = when (expireInfo?.severity) {
                    ExpireBadgeSeverity.OVERDUE -> MiuixTheme.colorScheme.error
                    ExpireBadgeSeverity.SOON -> SettingsAccents.Orange
                    else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
                }
                BasicComponent(
                    modifier = Modifier.alpha(if (account.isRecordNetAssets == 0) 0.5f else 1f),
                    title = account.name,
                    summary = summaryText,
                    bottomAction = if (expireInfo != null) {
                        {
                            Text(
                                text = expireInfo.text,
                                style = MiuixTheme.textStyles.footnote1,
                                color = expireColor,
                                maxLines = 1,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    } else {
                        null
                    },
                    startAction = {
                        AccountIconBadge(
                            account = account,
                            sizeDp = 34,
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
    baseCurrencyCode: String = "CNY",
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
    val isDarkTheme = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val fg = if (coverBitmap != null && coverTextDark) Color(0xFF1B2340) else Color.White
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
                            .background(Brush.linearGradient(colors = listOf(Color(0xFF182240), Color(0xFF324D8E)))),
                    )
                }
                CoverBannerContent(
                    minHeight = minBannerHeight,
                    primaryLabel = {
                        Text(
                            text = tr("accounts.net_assets"),
                            style = MiuixTheme.textStyles.footnote2,
                            color = fg,
                        )
                    },
                    primaryAmount = {
                        CoverPrimaryAmount(
                            text = Money.format(netAssets.netAssetsCents, currencyCode = baseCurrencyCode, hidden = amountsHidden),
                            color = fg,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    bottomMetrics = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = tr("accounts.total_assets"),
                                style = MiuixTheme.textStyles.footnote2,
                                color = fg,
                                maxLines = 1,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = Money.format(netAssets.totalAssetsCents, currencyCode = baseCurrencyCode, hidden = amountsHidden),
                                style = MiuixTheme.textStyles.body2.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(20.dp))
                            Text(
                                text = tr("accounts.total_liabilities"),
                                style = MiuixTheme.textStyles.footnote2,
                                color = fg,
                                maxLines = 1,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = Money.format(netAssets.totalLiabilitiesCents, currencyCode = baseCurrencyCode, hidden = amountsHidden),
                                style = MiuixTheme.textStyles.body2.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
private fun CoverInlineMetric(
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

private fun isAccountEffectivelyHidden(account: AccountEntity, balanceCents: Long): Boolean =
    account.isHidden != 0 || (account.hideType == 1 && balanceCents == 0L)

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

private enum class ExpireBadgeSeverity { NORMAL, SOON, OVERDUE }

private data class AccountExpireBadgeInfo(
    val text: String,
    val severity: ExpireBadgeSeverity,
)

private val AccountExpireDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

private fun formatAccountExpireBadge(account: AccountEntity): AccountExpireBadgeInfo? {
    if (account.expireDateMs <= 0L) return null
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val target = Instant.ofEpochMilli(account.expireDateMs).atZone(zone).toLocalDate()
    val daysLeft = ChronoUnit.DAYS.between(today, target)
    if (account.expireShowOnly != 0 && daysLeft >= 100L) return null
    val dateStr = target.format(AccountExpireDateFormatter)
    return when {
        daysLeft < 0L -> AccountExpireBadgeInfo(
            text = tr("account.detail.expire_overdue_days", dateStr, -daysLeft),
            severity = ExpireBadgeSeverity.OVERDUE,
        )
        daysLeft == 0L -> AccountExpireBadgeInfo(
            text = tr("account.detail.expire_today", dateStr),
            severity = ExpireBadgeSeverity.OVERDUE,
        )
        daysLeft <= 30L -> AccountExpireBadgeInfo(
            text = tr("account.detail.expire_remaining_days", dateStr, daysLeft),
            severity = ExpireBadgeSeverity.SOON,
        )
        else -> AccountExpireBadgeInfo(
            text = tr("account.detail.expire_remaining_days", dateStr, daysLeft),
            severity = ExpireBadgeSeverity.NORMAL,
        )
    }
}

private const val HIDDEN_GROUP_KEY = -999L

private fun accountGroupOrderId(group: AccountDisplayGroup): Long =
    group.persistedGroupId ?: accountGroupKeyForType(group.key.toInt())

private fun buildAccountGroups(
    accounts: List<AccountEntity>,
    persistedGroups: List<AccountGroupEntity>,
    balances: Map<Long, Long>,
    currencies: Map<Int, CurrencyEntity>,
    baseCurrencyId: Int = 0,
    sortMode: Int,
    creditCardAutoSort: Boolean = false,
): List<AccountDisplayGroup> {
    val active = accounts.filter { it.isDeleted == 0 }
    if (active.isEmpty()) return emptyList()

    val today = java.time.LocalDate.now()
    val todayDay = today.dayOfMonth
    fun daysUntilDay(day: Int): Int {
        if (day !in 1..31) return Int.MAX_VALUE
        return if (day >= todayDay) day - todayDay else (31 - todayDay) + day
    }
    fun daysUntilCreditRepay(acc: AccountEntity): Int {
        val due = com.kelsuita.starroad.domain.CreditRecommendationEngine.nextRepaymentDueDate(acc, today)
            ?: return Int.MAX_VALUE
        return java.time.temporal.ChronoUnit.DAYS.between(today, due).toInt().coerceAtLeast(0)
    }

    fun sortItems(items: List<AccountEntity>, groupType: Int? = null): List<AccountEntity> {
        if (creditCardAutoSort && groupType == 2) {
            return items.sortedWith(
                compareBy<AccountEntity> { daysUntilCreditRepay(it) }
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

    val visible = active.filter { !isAccountEffectivelyHidden(it, balances[it.id] ?: 0L) }
    val hidden = active.filter { isAccountEffectivelyHidden(it, balances[it.id] ?: 0L) }
    val groupMap = persistedGroups.associateBy { it.id }
    val baseRate = currencies[baseCurrencyId]?.rate?.takeIf { it > 0.0 } ?: 1.0

    fun totalInBase(items: List<AccountEntity>): Long = items
        .filter { it.isRecordNetAssets != 0 }
        .sumOf { acc ->
            val raw = balances[acc.id] ?: 0L
            if (acc.currencyId == baseCurrencyId) raw
            else {
                val accRate = currencies[acc.currencyId]?.rate?.takeIf { it > 0.0 } ?: 1.0
                Money.convert(raw, accRate, baseRate)
            }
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
            totalCents = totalInBase(list),
            initialClosed = (meta?.isClosed ?: 0) != 0,
            persistedGroupId = meta?.id,
        )
    }
    if (hidden.isNotEmpty()) {
        result += AccountDisplayGroup(
            key = -999L,
            title = tr("accounts.group.hidden"),
            accounts = sortItems(hidden),
            totalCents = totalInBase(hidden),
            initialClosed = true,
            persistedGroupId = null,
        )
    }
    return result
}
