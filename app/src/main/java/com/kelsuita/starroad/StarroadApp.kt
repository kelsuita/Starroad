package com.kelsuita.starroad

import androidx.activity.ComponentActivity
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.AccountingSettings
import com.kelsuita.starroad.data.AppLanguage
import com.kelsuita.starroad.data.AppLockSettings
import com.kelsuita.starroad.data.AppUpdates
import com.kelsuita.starroad.data.Appearance
import com.kelsuita.starroad.data.BackupArchive
import com.kelsuita.starroad.data.DisplaySettings
import com.kelsuita.starroad.data.ExtensionSettings
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.ReminderSettings
import com.kelsuita.starroad.data.db.AppConfigEntity
import com.kelsuita.starroad.data.db.DatabaseSeeder
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.navTabOrderForPreset
import com.kelsuita.starroad.data.repo.BudgetRepository
import com.kelsuita.starroad.data.repo.CycleRepository
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.repo.MasterDataRules
import com.kelsuita.starroad.data.repo.SaveDetailResult
import com.kelsuita.starroad.data.repo.TemplateRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.BalanceCalculator
import com.kelsuita.starroad.domain.BudgetEngine
import com.kelsuita.starroad.domain.BudgetFilterSpec
import com.kelsuita.starroad.domain.DetailFilterCriteria
import com.kelsuita.starroad.domain.NetAssetsCalculator
import com.kelsuita.starroad.domain.PeriodRange
import com.kelsuita.starroad.domain.ReimbursementEngine
import com.kelsuita.starroad.sync.QuickSync
import com.kelsuita.starroad.sync.WebDavBackup
import com.kelsuita.starroad.sync.WebDavBackupLock
import com.kelsuita.starroad.sync.WebDavBackupService
import com.kelsuita.starroad.sync.lch.LchImportRepository
import com.kelsuita.starroad.ui.AboutPage
import com.kelsuita.starroad.ui.AccountDetailPage
import com.kelsuita.starroad.ui.AccountEditPage
import com.kelsuita.starroad.ui.AccountSortPage
import com.kelsuita.starroad.ui.AccountingSettingsPage
import com.kelsuita.starroad.ui.AccountsPage
import com.kelsuita.starroad.ui.ActionOptionsPage
import com.kelsuita.starroad.ui.AppLockSettingsPage
import com.kelsuita.starroad.ui.AutoAccountingPage
import com.kelsuita.starroad.ui.BackupPage
import com.kelsuita.starroad.ui.BookDataSettingsPage
import com.kelsuita.starroad.ui.BookManagePage
import com.kelsuita.starroad.ui.BookPickerSheet
import com.kelsuita.starroad.ui.BudgetEditPage
import com.kelsuita.starroad.ui.BudgetListPage
import com.kelsuita.starroad.ui.CalendarPage
import com.kelsuita.starroad.ui.CategoryManagePage
import com.kelsuita.starroad.ui.ChartPage
import com.kelsuita.starroad.ui.ChartSettingsPage
import com.kelsuita.starroad.ui.CommonRemarkManagePage
import com.kelsuita.starroad.ui.CreatePreferencesPage
import com.kelsuita.starroad.ui.CreditsPage
import com.kelsuita.starroad.ui.CurrencyManagePage
import com.kelsuita.starroad.ui.CustomChartHomePage
import com.kelsuita.starroad.ui.CustomHomeSettingsPage
import com.kelsuita.starroad.ui.CycleEditPage
import com.kelsuita.starroad.ui.CycleListPage
import com.kelsuita.starroad.ui.DetailCreatePage
import com.kelsuita.starroad.ui.DetailListPage
import com.kelsuita.starroad.ui.DetailListStylePage
import com.kelsuita.starroad.ui.DetailSearchPage
import com.kelsuita.starroad.ui.DeveloperOptionsPage
import com.kelsuita.starroad.ui.ExtensionPage
import com.kelsuita.starroad.ui.FeatureSwitchesPage
import com.kelsuita.starroad.ui.HomePage
import com.kelsuita.starroad.ui.LinkSettingsPage
import com.kelsuita.starroad.ui.LocalBackupPage
import com.kelsuita.starroad.ui.LocalBlurActive
import com.kelsuita.starroad.ui.LocalModalBackdrop
import com.kelsuita.starroad.ui.MemberManagePage
import com.kelsuita.starroad.ui.MorePage
import com.kelsuita.starroad.ui.NavigationBarSettingsPage
import com.kelsuita.starroad.ui.NotificationSettingsPage
import com.kelsuita.starroad.ui.QuickSyncConflictDialog
import com.kelsuita.starroad.ui.ReceivablePayablePage
import com.kelsuita.starroad.ui.RecycleBinPage
import com.kelsuita.starroad.ui.ReimbursementPage
import com.kelsuita.starroad.ui.ReimbursementSettingsPage
import com.kelsuita.starroad.ui.RemarkSettingsPage
import com.kelsuita.starroad.ui.SettingsPage
import com.kelsuita.starroad.ui.ShopManagePage
import com.kelsuita.starroad.ui.StarroadNavigationBar
import com.kelsuita.starroad.ui.TagManagePage
import com.kelsuita.starroad.ui.TemplateEditPage
import com.kelsuita.starroad.ui.TemplateListPage
import com.kelsuita.starroad.ui.ThemeSettingsPage
import com.kelsuita.starroad.ui.UpdateAvailableDialog
import com.kelsuita.starroad.ui.UrlSchemeDocsPage
import com.kelsuita.starroad.ui.WebDavBackupPage
import com.kelsuita.starroad.ui.iconAccounts
import com.kelsuita.starroad.ui.iconChart
import com.kelsuita.starroad.ui.iconHome
import com.kelsuita.starroad.ui.iconMore
import com.kelsuita.starroad.ui.isMiuixWideWindow
import com.kelsuita.starroad.ui.lockBarGestures
import com.kyant.backdrop.backdrops.layerBackdrop as liquidLayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop as rememberLiquidLayerBackdrop
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.NavigationRailValue
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.rememberNavigationRailState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import top.yukonga.miuix.kmp.utils.springAnimateToPage

@Serializable
internal sealed interface StarroadRoute : NavKey {
    @Serializable data object Root : StarroadRoute
    @Serializable data class DetailCreate(
        val editDetailId: Long? = null,
        val initialDateMs: Long? = null,
        val initialAccountId: Long? = null,
        val initialDetailType: Int? = null,
        val initialIsPre: Boolean = false,
        val initialBx: Boolean = false,
        val templateId: Long? = null,
    ) : StarroadRoute
    @Serializable data object BudgetList : StarroadRoute
    @Serializable data class BudgetEdit(
        val budgetId: Long? = null,
        val initialDetailType: Int = 0,
    ) : StarroadRoute
    @Serializable data object TemplateList : StarroadRoute
    @Serializable data class TemplateEdit(val templateId: Long? = null) : StarroadRoute
    @Serializable data object CycleList : StarroadRoute
    @Serializable data class CycleEdit(
        val planId: Long? = null,
        val initialCycleType: Int = 0,
    ) : StarroadRoute
    @Serializable data object Reimbursement : StarroadRoute
    @Serializable data class ReceivablePayable(val initialTab: Int = 0) : StarroadRoute
    @Serializable data class DetailList(
        val drillTitle: String? = null,
        val startMs: Long? = null,
        val endMs: Long? = null,
        val detailType: Int? = null,
        val smallTypeId: Long = 0L,
        val bigTypeId: Long = 0L,
        val tagId: Long = 0L,
        val shopId: Long = 0L,
        val accountId: Long = 0L,
        val onlyNoTag: Boolean = false,
        val onlyNoShop: Boolean = false,
        val excludeNotInclude: Boolean = false,
        val excludeBx: Boolean = false,
        val excludeReimbursement: Boolean = false,
        val smallTypeIds: List<Long> = emptyList(),
        val accountIds: List<Long> = emptyList(),
        val tagIds: List<Long> = emptyList(),
        val shopIds: List<Long> = emptyList(),
        val allBooks: Boolean = false,
    ) : StarroadRoute
    @Serializable data object ChartSettings : StarroadRoute
    @Serializable data object CustomChartHome : StarroadRoute
    @Serializable data object DetailSearch : StarroadRoute
    @Serializable data object Calendar : StarroadRoute
    @Serializable data object AccountSort : StarroadRoute
    @Serializable data class AccountDetail(val accountId: Long) : StarroadRoute
    @Serializable data class AccountEdit(val accountId: Long? = null) : StarroadRoute
    @Serializable data object SettingsRoot : StarroadRoute
    @Serializable data object BookManage : StarroadRoute
    @Serializable data object BookData : StarroadRoute
    @Serializable data class CategoryManage(val detailType: Int) : StarroadRoute
    @Serializable data object TagManage : StarroadRoute
    @Serializable data object ShopManage : StarroadRoute
    @Serializable data object MemberManage : StarroadRoute
    @Serializable data object CurrencyManage : StarroadRoute
    @Serializable data object AccountingSettings : StarroadRoute
    @Serializable data object CreatePreferences : StarroadRoute
    @Serializable data object RemarkSettings : StarroadRoute
    @Serializable data object CommonRemarkManage : StarroadRoute
    @Serializable data object ActionOptions : StarroadRoute
    @Serializable data object ReimbursementSettings : StarroadRoute
    @Serializable data object LinkSettings : StarroadRoute
    @Serializable data object ThemeSettings : StarroadRoute
    @Serializable data object NavBarSettings : StarroadRoute
    @Serializable data object CustomHome : StarroadRoute
    @Serializable data object DetailListStyle : StarroadRoute
    @Serializable data object FeatureSwitches : StarroadRoute
    @Serializable data object DeveloperOptions : StarroadRoute
    @Serializable data object Notifications : StarroadRoute
    @Serializable data object Extension : StarroadRoute
    @Serializable data object UrlSchemeDocs : StarroadRoute
    @Serializable data object RecycleBin : StarroadRoute
    @Serializable data object About : StarroadRoute
    @Serializable data object Credits : StarroadRoute
    @Serializable data object AppLock : StarroadRoute
    @Serializable data object Backup : StarroadRoute
    @Serializable data object LocalBackup : StarroadRoute
    @Serializable data object WebDavBackup : StarroadRoute
    @Serializable data object AutoAccounting : StarroadRoute
}

@Composable
internal fun StarroadApp(
    activity: ComponentActivity?,
    database: StarroadDatabase,
    prefs: PreferencesStore,
    importRepository: LchImportRepository,
    detailRepository: DetailRepository,
    cycleRepository: CycleRepository,
    budgetRepository: BudgetRepository,
    templateRepository: TemplateRepository,
    masterDataRepository: MasterDataRepository,
    appearance: Appearance,
    accountingSettings: AccountingSettings,
    displaySettings: DisplaySettings,
    reminderSettings: ReminderSettings,
    extensionSettings: ExtensionSettings,
    lockSettings: AppLockSettings,
    biometricAvailable: Boolean,
    developerMode: Boolean,
    monetAvailable: Boolean,
    dark: Boolean,
    pendingDeepRoute: String?,
    quickSyncConflict: WebDavBackup?,
    onClearDeepRoute: () -> Unit,
    onClearQuickSyncConflict: () -> Unit,
    onReloadAllSettings: () -> Unit,
    onToggleAmountsHidden: () -> Unit,
    onUpdateAppearance: (Appearance) -> Unit,
    onUpdateAccountingSettings: (AccountingSettings) -> Unit,
    onUpdateDisplaySettings: (DisplaySettings) -> Unit,
    onUpdateReminderSettings: (ReminderSettings) -> Unit,
    onUpdateExtensionSettings: (ExtensionSettings) -> Unit,
    onUpdateLockSettings: (AppLockSettings) -> Unit,
    onSaveLockPassword: suspend (String, Boolean) -> Boolean,
    onVerifyLockPassword: (String) -> Boolean,
    onDisableAndClearLock: () -> Unit,
    onLockNow: () -> Unit,
    onSetDeveloperMode: (Boolean) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
) {
    val context = LocalContext.current
    val pageBackground = MiuixTheme.colorScheme.background
    val blurActive = LocalBlurActive.current
    val modalBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val navBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val liquidNavBackdrop = rememberLiquidLayerBackdrop()
    val backInterceptor = remember { BackInterceptor() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val backStack = rememberNavBackStack<StarroadRoute>(StarroadRoute.Root)
    val pagerState = rememberPagerState(pageCount = { 4 })
    val pagerFlingBehavior = PagerDefaults.flingBehavior(
        pagerState,
        snapAnimationSpec = PagerNavigationSpringSpec,
    )
    var selectedTab by remember { mutableIntStateOf(pagerState.currentPage) }
    var isNavigatingTab by remember { mutableStateOf(false) }
    var navJob by remember { mutableStateOf<Job?>(null) }
    var navBarInteracting by remember { mutableStateOf(false) }
    var showHomeBookPicker by remember { mutableStateOf(false) }
    var devTapCount by remember { mutableIntStateOf(0) }
    val updateState by AppUpdates.state.collectAsState()
    val updateDownload by AppUpdates.download.collectAsState()
    val updateDialogRelease by AppUpdates.dialogRelease.collectAsState()

    LaunchedEffect(pendingDeepRoute) {
        val target = pendingDeepRoute ?: return@LaunchedEffect
        when {
            target == "detail_create" -> backStack.add(StarroadRoute.DetailCreate())
            target.startsWith("account_detail:") -> target.removePrefix("account_detail:").toLongOrNull()?.let {
                backStack.add(StarroadRoute.AccountDetail(it))
            }
            target.startsWith("detail_edit:") -> target.removePrefix("detail_edit:").toLongOrNull()?.let {
                backStack.add(StarroadRoute.DetailCreate(editDetailId = it))
            }
        }
        onClearDeepRoute()
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            if (!isNavigatingTab) selectedTab = page
        }
    }

    val wideLayout = isMiuixWideWindow()
    val windowWidthDp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val expandedRail = windowWidthDp >= 1200.dp
    val railState = rememberNavigationRailState(
        initialValue = if (expandedRail) NavigationRailValue.Expanded else NavigationRailValue.Collapsed,
    )
    val glassRailState = rememberGlassNavigationRailState(initialExpanded = expandedRail)
    LaunchedEffect(expandedRail) {
        if (expandedRail) railState.expand() else railState.collapse()
        glassRailState.expanded = expandedRail
    }

    val navCornerRadius = rememberNavSystemCornerRadius()
    val navEffects = remember(wideLayout, navCornerRadius, pageBackground) {
        NavDisplayEffects(
            cornerClipRadius = if (wideLayout) 0.dp else navCornerRadius,
            backdropColor = pageBackground,
        )
    }

    // Reactive database streams
    val configEntries by remember(database) { database.appConfigDao().observeAll() }.collectAsState(emptyList())
    val books by remember(database) { database.bookDao().observeActive() }.collectAsState(emptyList())
    val currenciesList by remember(database) { database.currencyDao().observeActive() }.collectAsState(emptyList())
    val accounts by remember(database) { database.accountDao().observeActiveAccounts() }.collectAsState(emptyList())
    val accountGroups by remember(database) { database.accountDao().observeActiveGroups() }.collectAsState(emptyList())
    val allDetails by remember(database) { database.detailDao().observeAllActive() }.collectAsState(emptyList())
    val cyclePlans by remember(database) { database.cyclePlanDao().observeActive() }.collectAsState(emptyList())
    val allBudgetItems by remember(database) { database.budgetDao().observeAllItems() }.collectAsState(emptyList())
    val allBudgetFilters by remember(database) { database.budgetDao().observeAllFilters() }.collectAsState(emptyList())
    val deletedDetails by remember(database) { database.detailDao().observeDeleted() }.collectAsState(emptyList())
    val deletedAccounts by remember(database) { database.accountDao().observeDeletedAccounts() }.collectAsState(emptyList())
    val deletedBooks by remember(database) { database.bookDao().observeDeleted() }.collectAsState(emptyList())
    val importLogs by remember(database) { database.importDao().observeLogs() }.collectAsState(emptyList())

    val configMap = remember(configEntries) { configEntries.associate { it.key to it.value } }
    val currentBookId = configMap[DatabaseSeeder.KEY_CURRENT_BOOK_ID]?.toLongOrNull() ?: 1L
    val currentBook = remember(books, currentBookId) {
        books.firstOrNull { it.id == currentBookId } ?: books.firstOrNull()
    }
    val effectiveBookId = currentBook?.id ?: 1L
    val monthStart = (configMap[DatabaseSeeder.KEY_MONTH_START]?.toIntOrNull() ?: 1).coerceIn(1, 28)
    val weekStart = (configMap[DatabaseSeeder.KEY_WEEK_START]?.toIntOrNull() ?: 1).coerceIn(1, 7)
    val recentCount = (configMap[DatabaseSeeder.KEY_HOME_DETAIL_COUNT]?.toIntOrNull() ?: 4).coerceIn(4, 6)
    val defaultAccountId = configMap[DatabaseSeeder.KEY_DEFAULT_ACCOUNT_ID]?.toLongOrNull() ?: 0L

    val bigCategories by remember(database, effectiveBookId) {
        database.categoryDao().observeBig(effectiveBookId)
    }.collectAsState(emptyList())
    val smallCategories by remember(database, effectiveBookId) {
        database.categoryDao().observeSmall(effectiveBookId)
    }.collectAsState(emptyList())
    val tags by remember(database, effectiveBookId) {
        database.tagDao().observeActive(effectiveBookId)
    }.collectAsState(emptyList())
    val shops by remember(database, effectiveBookId) {
        database.shopDao().observeActive(effectiveBookId)
    }.collectAsState(emptyList())
    val members by remember(database, effectiveBookId) {
        database.memberDao().observeActive(effectiveBookId)
    }.collectAsState(emptyList())
    val templates by remember(database, effectiveBookId) {
        database.templateDao().observeByBook(effectiveBookId)
    }.collectAsState(emptyList())

    val budgetNowMs = remember(allDetails.size, allBudgetItems.size, monthStart, weekStart) { System.currentTimeMillis() }
    val bookBudgetProgresses = remember(allBudgetItems, allBudgetFilters, allDetails, effectiveBookId, monthStart, weekStart, budgetNowMs) {
        val filterMap = allBudgetFilters.groupBy { it.budgetItemId }
        allBudgetItems
            .filter { it.bookId == effectiveBookId && it.isHide == 0 }
            .map { item ->
                BudgetEngine.evaluate(
                    item = item,
                    filters = BudgetFilterSpec.fromEntities(filterMap[item.id].orEmpty()),
                    details = allDetails,
                    nowMs = budgetNowMs,
                    monthStart = monthStart,
                    weekStart = weekStart,
                )
            }
    }

    val currencies = remember(currenciesList) { currenciesList.associateBy { it.id.toInt() } }
    val bookDetails = remember(allDetails, effectiveBookId) { allDetails.filter { it.bookId == effectiveBookId } }
    val balances = remember(accounts, allDetails, cyclePlans, currencies) {
        BalanceCalculator.computeBalances(accounts, allDetails, cyclePlans, currencies)
    }
    val pendingReimburseItems = remember(allDetails) { ReimbursementEngine.pendingItems(allDetails) }
    val pendingReimburseTotal = remember(pendingReimburseItems) {
        pendingReimburseItems.sumOf { ReimbursementEngine.remainingCents(it) }
    }
    val pendingReimburseAssets = remember(allDetails, accounts, accountingSettings.reimburseIncludeInNetAssets) {
        if (accountingSettings.reimburseIncludeInNetAssets) {
            ReimbursementEngine.pendingNetAssetsBonusCents(allDetails, accounts)
        } else {
            0L
        }
    }
    val netAssets = remember(accounts, balances, currencies, currentBook, pendingReimburseAssets) {
        NetAssetsCalculator.compute(
            accounts = accounts,
            balances = balances,
            currencies = currencies,
            baseCurrencyId = currentBook?.currencyId ?: 0,
            pendingReimburseAssetsCents = pendingReimburseAssets,
        )
    }

    val tabOrder = remember(displaySettings.dataDisplay.navOrderPreset) {
        navTabOrderForPreset(displaySettings.dataDisplay.navOrderPreset)
    }
    val navMeta = listOf(
        tr("nav.home") to iconHome,
        tr("nav.accounts") to iconAccounts,
        tr("nav.chart") to iconChart,
        tr("nav.more") to iconMore,
    )
    val navItems = remember(tabOrder, navMeta) {
        tabOrder.map { navMeta[it] }
    }

    fun selectTab(index: Int) {
        val target = index.coerceIn(0, 3)
        selectedTab = target
        navJob?.cancel()
        isNavigatingTab = true
        navJob = scope.launch {
            try {
                pagerState.springAnimateToPage(target)
            } finally {
                isNavigatingTab = false
            }
        }
    }

    fun showNotice(message: String) {
        scope.launch {
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Custom(durationMillis = 2500),
            )
        }
    }

    val pagerMode = if (appearance.pagerInterceptionMode == 0) {
        PagerInterceptionMode.Native
    } else {
        PagerInterceptionMode.CrossAxis
    }

    CompositionLocalProvider(
        LocalModalBackdrop provides (if (blurActive) modalBackdrop else null),
        LocalBackInterceptor provides backInterceptor,
    ) {
        RootBackCoordinator(
            activity = activity,
            appearance = appearance,
            backStackSize = backStack.size,
            backDialogsOpen = showHomeBookPicker,
            visibleTab = selectedTab,
            pagerState = pagerState,
            onReturnHome = { selectTab(0) },
            onPopRoute = { backStack.removeLastOrNull() },
        )

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = pageBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { _ ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (blurActive) Modifier.layerBackdrop(modalBackdrop) else Modifier),
            ) {
                NavDisplay(
                    backStack = backStack,
                    onBack = { backStack.removeLastOrNull() },
                    effects = navEffects,
                ) {
                    entry<StarroadRoute.Root> {
                        val useGlassBar = appearance.floatingNavBar && appearance.floatingNavBarStyle == 1 && blurActive
                        val useLiquidBar = appearance.floatingNavBar && appearance.floatingNavBarStyle == 2 && blurActive
                        val useGlassRail = wideLayout && (useGlassBar || useLiquidBar)

                        val pagerContent: @Composable (PaddingValues) -> Unit = { shellPadding ->
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 0,
                                overscrollEffect = null,
                                userScrollEnabled = !navBarInteracting && pagerMode == PagerInterceptionMode.Native,
                                flingBehavior = pagerFlingBehavior,
                                pageNestedScrollConnection = if (pagerMode == PagerInterceptionMode.CrossAxis) {
                                    PagerGestureNestedScrollConnection
                                } else {
                                    PagerDefaults.pageNestedScrollConnection(pagerState, Orientation.Horizontal)
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pagerGestureOverride(
                                        pagerState = pagerState,
                                        flingBehavior = pagerFlingBehavior,
                                        mode = pagerMode,
                                        enabled = !navBarInteracting,
                                    )
                                    .then(
                                        if (blurActive) {
                                            Modifier
                                                .layerBackdrop(navBackdrop)
                                                .liquidLayerBackdrop(liquidNavBackdrop)
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) { page ->
                                when (tabOrder.getOrElse(page) { page }) {
                                    0 -> HomePage(
                                        currentBook = currentBook,
                                        accounts = accounts,
                                        details = bookDetails,
                                        cyclePlans = cyclePlans,
                                        budgets = bookBudgetProgresses,
                                        templates = templates,
                                        currencies = currencies,
                                        netAssets = netAssets,
                                        monthStart = monthStart,
                                        weekStart = weekStart,
                                        recentCount = displaySettings.home.recentCount,
                                        amountsHidden = appearance.amountsHidden,
                                        fabPosition = accountingSettings.fabPosition,
                                        fabLongPressAction = accountingSettings.fabLongPressAction,
                                        showBudgetFeature = displaySettings.features.budget,
                                        coverRelPath = currentBook?.let { configMap[MasterDataRules.bookCoverConfigKey(it.id)] },
                                        homeConfig = displaySettings.home,
                                        hideSystemDetails = displaySettings.dataDisplay.hideSystemDetails,
                                        onCoverClick = {
                                            if (displaySettings.home.coverClickToBook) {
                                                backStack.add(StarroadRoute.BookManage)
                                            } else {
                                                backStack.add(StarroadRoute.CustomHome)
                                            }
                                        },
                                        onToggleAmountsHidden = onToggleAmountsHidden,
                                        onOpenBookPicker = { showHomeBookPicker = true },
                                        onOpenSearch = { backStack.add(StarroadRoute.DetailSearch) },
                                        onOpenCalendar = { backStack.add(StarroadRoute.Calendar) },
                                        onOpenBackup = { backStack.add(StarroadRoute.Backup) },
                                        onOpenDetailList = { backStack.add(StarroadRoute.DetailList()) },
                                        onOpenCycle = { backStack.add(StarroadRoute.CycleList) },
                                        onOpenReimbursement = { backStack.add(StarroadRoute.Reimbursement) },
                                        onOpenReceivablePayable = { backStack.add(StarroadRoute.ReceivablePayable()) },
                                        onOpenBudgetList = { backStack.add(StarroadRoute.BudgetList) },
                                        onOpenTemplateList = { backStack.add(StarroadRoute.TemplateList) },
                                        onUseTemplate = { tpl ->
                                            if (tpl.isAutoSave != 0) {
                                                scope.launch {
                                                    val res = templateRepository.saveAutoTemplateDetail(
                                                        template = tpl,
                                                        detailRepository = detailRepository,
                                                        activeAccountIds = accounts.filter { it.isDeleted == 0 }.map { it.id }.toSet(),
                                                    )
                                                    when (res) {
                                                        is SaveDetailResult.Success -> showNotice(tr("template.auto_saved_done", tpl.name))
                                                        is SaveDetailResult.ValidationFailed -> showNotice(tr(res.error.messageKey))
                                                    }
                                                }
                                            } else {
                                                backStack.add(StarroadRoute.DetailCreate(templateId = tpl.id))
                                            }
                                        },
                                        onUpdateFabLongPressAction = { action ->
                                            onUpdateAccountingSettings(accountingSettings.copy(fabLongPressAction = action))
                                        },
                                        onUpdateQuickEntries = { next ->
                                            onUpdateDisplaySettings(
                                                displaySettings.copy(home = displaySettings.home.copy(quickEntries = next)),
                                            )
                                        },
                                        onEditDetail = { id -> backStack.add(StarroadRoute.DetailCreate(editDetailId = id)) },
                                        onAddClick = { backStack.add(StarroadRoute.DetailCreate()) },
                                        onVoiceQuickHint = { showNotice(tr("home.voice_hint")) },
                                        contentPadding = shellPadding,
                                    )
                                    1 -> AccountsPage(
                                        accounts = accounts,
                                        accountGroups = accountGroups,
                                        balances = balances,
                                        currencies = currencies,
                                        netAssets = netAssets,
                                        amountsHidden = appearance.amountsHidden,
                                        accountSortMode = accountingSettings.accountSortMode,
                                        pendingReimburseCents = pendingReimburseTotal,
                                        pendingReimburseCount = pendingReimburseItems.size,
                                        showReimburseEntry = accountingSettings.reimburseShowOnAccount,
                                        coverRelPath = currentBook?.let { configMap[MasterDataRules.bookCoverConfigKey(it.id)] },
                                        coverTextDark = displaySettings.home.coverTextDark,
                                        onCoverClick = {
                                            if (displaySettings.home.coverClickToBook) {
                                                backStack.add(StarroadRoute.BookManage)
                                            } else {
                                                onToggleAmountsHidden()
                                            }
                                        },
                                        onOpenReimbursement = { backStack.add(StarroadRoute.Reimbursement) },
                                        onToggleAmountsHidden = onToggleAmountsHidden,
                                        onSetGroupClosed = { groupId, closed ->
                                            scope.launch {
                                                database.accountDao().setGroupClosed(groupId, if (closed) 1 else 0)
                                            }
                                        },
                                        onOpenAddAccount = { backStack.add(StarroadRoute.AccountEdit(null)) },
                                        onOpenSortAccounts = { backStack.add(StarroadRoute.AccountSort) },
                                        onOpenAccountDetail = { id -> backStack.add(StarroadRoute.AccountDetail(id)) },
                                        contentPadding = shellPadding,
                                    )
                                    2 -> ChartPage(
                                        books = books,
                                        currentBook = currentBook,
                                        allDetails = allDetails,
                                        accounts = accounts,
                                        members = members,
                                        currencies = currencies,
                                        monthStart = monthStart,
                                        weekStart = weekStart,
                                        displaySettings = displaySettings,
                                        amountsHidden = appearance.amountsHidden,
                                        onToggleAmountsHidden = onToggleAmountsHidden,
                                        onOpenAddAccount = { backStack.add(StarroadRoute.AccountEdit(null)) },
                                        onOpenChartSettings = { backStack.add(StarroadRoute.ChartSettings) },
                                        onEditDetail = { id -> backStack.add(StarroadRoute.DetailCreate(editDetailId = id)) },
                                        onDrillDown = { req ->
                                            backStack.add(
                                                StarroadRoute.DetailList(
                                                    drillTitle = req.title,
                                                    startMs = req.range?.startMs,
                                                    endMs = req.range?.endMs,
                                                    detailType = req.detailType,
                                                    smallTypeId = req.smallTypeId,
                                                    bigTypeId = req.bigTypeId,
                                                    tagId = req.tagId,
                                                    shopId = req.shopId,
                                                    accountId = req.accountId,
                                                    onlyNoTag = req.onlyNoTag,
                                                    onlyNoShop = req.onlyNoShop,
                                                    excludeNotInclude = true,
                                                    excludeBx = true,
                                                    allBooks = req.allBooks,
                                                ),
                                            )
                                        },
                                        contentPadding = shellPadding,
                                    )
                                    else -> MorePage(
                                        showBudget = displaySettings.features.budget,
                                        onOpenAutoAccounting = { backStack.add(StarroadRoute.AutoAccounting) },
                                        onOpenCycle = { backStack.add(StarroadRoute.CycleList) },
                                        onOpenReimbursement = { backStack.add(StarroadRoute.Reimbursement) },
                                        onOpenReceivablePayable = { backStack.add(StarroadRoute.ReceivablePayable()) },
                                        onOpenBudget = { backStack.add(StarroadRoute.BudgetList) },
                                        onOpenTemplates = { backStack.add(StarroadRoute.TemplateList) },
                                        onOpenBackup = { backStack.add(StarroadRoute.Backup) },
                                        onOpenRecycle = { backStack.add(StarroadRoute.RecycleBin) },
                                        onOpenSettings = { backStack.add(StarroadRoute.SettingsRoot) },
                                        contentPadding = shellPadding,
                                    )
                                }
                            }
                        }

                        if (wideLayout) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    if (!useGlassRail) {
                                        NavigationRail(
                                            state = railState,
                                            modifier = Modifier.fillMaxHeight(),
                                        ) {
                                            navItems.forEachIndexed { index, (label, icon) ->
                                                NavigationRailItem(
                                                    selected = selectedTab == index,
                                                    onClick = { selectTab(index) },
                                                    icon = icon,
                                                    label = label,
                                                )
                                            }
                                        }
                                    }
                                    val railStartPadding = if (useGlassRail) {
                                        if (expandedRail) 200.dp else 80.dp
                                    } else {
                                        0.dp
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .padding(start = railStartPadding),
                                    ) {
                                        pagerContent(PaddingValues(0.dp))
                                    }
                                }
                                if (useGlassRail) {
                                    GlassNavigationRail(
                                        items = navItems.map { (label, icon) ->
                                            GlassNavigationItem(icon, label, label)
                                        },
                                        selectedIndex = selectedTab,
                                        onSelect = ::selectTab,
                                        backdrop = navBackdrop,
                                        state = glassRailState,
                                        selectedColor = MiuixTheme.colorScheme.primary,
                                    )
                                }
                            }
                        } else {
                            Scaffold(
                                modifier = Modifier.fillMaxSize(),
                                containerColor = pageBackground,
                                bottomBar = {
                                    StarroadNavigationBar(
                                        items = navItems,
                                        selectedIndex = selectedTab,
                                        onSelect = ::selectTab,
                                        floating = appearance.floatingNavBar,
                                        style = appearance.floatingNavBarStyle,
                                        selectedColor = MiuixTheme.colorScheme.primary,
                                        background = MiuixTheme.colorScheme.surface,
                                        backdrop = if (blurActive) navBackdrop else null,
                                        liquidBackdrop = if (blurActive) liquidNavBackdrop else null,
                                        isDark = dark,
                                        liquidBarBlurRadiusPx = appearance.liquidBarBlurRadius.toFloat(),
                                        modifier = Modifier.lockBarGestures { navBarInteracting = it },
                                    )
                                },
                            ) { shellPadding ->
                                pagerContent(shellPadding)
                            }
                        }
                    }

                    entry<StarroadRoute.DetailCreate> { route ->
                        DetailCreatePage(
                            editDetailId = route.editDetailId,
                            initialDateMs = route.initialDateMs,
                            initialAccountId = route.initialAccountId,
                            initialDetailType = route.initialDetailType,
                            initialIsPre = route.initialIsPre,
                            initialBx = route.initialBx,
                            templateId = route.templateId,
                            templates = templates,
                            templateRepository = templateRepository,
                            onOpenTemplateList = { backStack.add(StarroadRoute.TemplateList) },
                            accountingSettings = accountingSettings,
                            currentBook = currentBook,
                            books = books,
                            accounts = accounts,
                            accountGroups = accountGroups,
                            balances = balances,
                            currencies = currencies,
                            bigCategories = bigCategories,
                            smallCategories = smallCategories,
                            tags = tags,
                            shops = shops,
                            members = members,
                            defaultAccountId = defaultAccountId,
                            amountsHidden = appearance.amountsHidden,
                            onToggleAmountsHidden = onToggleAmountsHidden,
                            onSwitchBook = { bookId ->
                                scope.launch { detailRepository.switchCurrentBook(bookId) }
                            },
                            detailRepository = detailRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.CycleList> {
                        CycleListPage(
                            plans = cyclePlans,
                            accounts = accounts,
                            currencies = currencies,
                            cycleRepository = cycleRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onCreatePlan = { type ->
                                backStack.add(StarroadRoute.CycleEdit(planId = null, initialCycleType = type))
                            },
                            onEditPlan = { id, type ->
                                backStack.add(StarroadRoute.CycleEdit(planId = id, initialCycleType = type))
                            },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.CycleEdit> { route ->
                        CycleEditPage(
                            planId = route.planId,
                            initialCycleType = route.initialCycleType,
                            currentBook = currentBook,
                            accounts = accounts,
                            accountGroups = accountGroups,
                            balances = balances,
                            currencies = currencies,
                            bigCategories = bigCategories,
                            smallCategories = smallCategories,
                            plans = cyclePlans,
                            amountsHidden = appearance.amountsHidden,
                            onToggleAmountsHidden = onToggleAmountsHidden,
                            cycleRepository = cycleRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.Reimbursement> {
                        ReimbursementPage(
                            currentBook = currentBook,
                            details = allDetails,
                            accounts = accounts,
                            accountGroups = accountGroups,
                            balances = balances,
                            currencies = currencies,
                            amountsHidden = appearance.amountsHidden,
                            onToggleAmountsHidden = onToggleAmountsHidden,
                            detailRepository = detailRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onCreateReimburseExpense = {
                                backStack.add(StarroadRoute.DetailCreate(initialDetailType = 0, initialBx = true))
                            },
                            onEditDetail = { id -> backStack.add(StarroadRoute.DetailCreate(editDetailId = id)) },
                            onOpenSettings = { backStack.add(StarroadRoute.ReimbursementSettings) },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.ReceivablePayable> { route ->
                        ReceivablePayablePage(
                            initialTab = route.initialTab,
                            currentBook = currentBook,
                            details = allDetails,
                            accounts = accounts,
                            accountGroups = accountGroups,
                            balances = balances,
                            currencies = currencies,
                            amountsHidden = appearance.amountsHidden,
                            onToggleAmountsHidden = onToggleAmountsHidden,
                            detailRepository = detailRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onCreatePreDetail = { type ->
                                backStack.add(StarroadRoute.DetailCreate(initialDetailType = type, initialIsPre = true))
                            },
                            onEditDetail = { id -> backStack.add(StarroadRoute.DetailCreate(editDetailId = id)) },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.BudgetList> {
                        BudgetListPage(
                            currentBook = currentBook,
                            budgets = bookBudgetProgresses,
                            currencies = currencies,
                            monthStart = monthStart,
                            weekStart = weekStart,
                            amountsHidden = appearance.amountsHidden,
                            budgetRepository = budgetRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onCreateBudget = { type -> backStack.add(StarroadRoute.BudgetEdit(null, type)) },
                            onEditBudget = { id -> backStack.add(StarroadRoute.BudgetEdit(id, 0)) },
                            onDrillDownBudget = { bp ->
                                backStack.add(
                                    StarroadRoute.DetailList(
                                        drillTitle = bp.item.name,
                                        startMs = bp.range.startMs,
                                        endMs = bp.range.endMs,
                                        detailType = if (bp.item.detailType in 0..1) bp.item.detailType else null,
                                        smallTypeIds = bp.filters.smallCategoryIds.toList(),
                                        accountIds = bp.filters.accountIds.toList(),
                                        tagIds = bp.filters.tagIds.toList(),
                                        shopIds = bp.filters.shopIds.toList(),
                                        excludeBx = true,
                                        excludeReimbursement = true,
                                    ),
                                )
                            },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.BudgetEdit> { route ->
                        BudgetEditPage(
                            budgetId = route.budgetId,
                            initialDetailType = route.initialDetailType,
                            currentBook = currentBook,
                            budgets = bookBudgetProgresses,
                            smallCategories = smallCategories,
                            accounts = accounts,
                            tags = tags,
                            shops = shops,
                            monthStart = monthStart,
                            weekStart = weekStart,
                            budgetRepository = budgetRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.TemplateList> {
                        TemplateListPage(
                            templates = templates,
                            accounts = accounts,
                            currencies = currencies,
                            templateRepository = templateRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onCreateTemplate = { backStack.add(StarroadRoute.TemplateEdit(null)) },
                            onEditTemplate = { id -> backStack.add(StarroadRoute.TemplateEdit(id)) },
                            onUseTemplate = { tpl ->
                                if (tpl.isAutoSave != 0) {
                                    scope.launch {
                                        val res = templateRepository.saveAutoTemplateDetail(
                                            template = tpl,
                                            detailRepository = detailRepository,
                                            activeAccountIds = accounts.filter { it.isDeleted == 0 }.map { it.id }.toSet(),
                                        )
                                        when (res) {
                                            is SaveDetailResult.Success -> showNotice(tr("template.auto_saved_done", tpl.name))
                                            is SaveDetailResult.ValidationFailed -> showNotice(tr(res.error.messageKey))
                                        }
                                    }
                                } else {
                                    backStack.add(StarroadRoute.DetailCreate(templateId = tpl.id))
                                }
                            },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.TemplateEdit> { route ->
                        TemplateEditPage(
                            templateId = route.templateId,
                            currentBook = currentBook,
                            templates = templates,
                            accounts = accounts,
                            accountGroups = accountGroups,
                            balances = balances,
                            currencies = currencies,
                            bigCategories = bigCategories,
                            smallCategories = smallCategories,
                            tags = tags,
                            shops = shops,
                            amountsHidden = appearance.amountsHidden,
                            onToggleAmountsHidden = onToggleAmountsHidden,
                            templateRepository = templateRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.DetailList> { route ->
                        val drillDetails = if (route.allBooks) allDetails else bookDetails
                        val range = if (route.startMs != null && route.endMs != null) {
                            PeriodRange(route.startMs, route.endMs)
                        } else {
                            null
                        }
                        val initialCriteria = if (route.drillTitle != null) {
                            DetailFilterCriteria(
                                detailTypes = route.detailType?.let { setOf(it) } ?: emptySet(),
                                smallTypeIds = buildSet {
                                    if (route.smallTypeId > 0L) add(route.smallTypeId)
                                    addAll(route.smallTypeIds)
                                },
                                bigTypeIds = if (route.bigTypeId > 0L) setOf(route.bigTypeId) else emptySet(),
                                tagIds = buildSet {
                                    if (route.tagId > 0L) add(route.tagId)
                                    addAll(route.tagIds.filter { it > 0L })
                                },
                                shopIds = buildSet {
                                    if (route.shopId > 0L) add(route.shopId)
                                    addAll(route.shopIds)
                                },
                                accountIds = buildSet {
                                    if (route.accountId > 0L) add(route.accountId)
                                    addAll(route.accountIds)
                                },
                                onlyNoTag = route.onlyNoTag,
                                onlyNoShop = route.onlyNoShop,
                                excludeNotInclude = route.excludeNotInclude,
                                excludeBx = route.excludeBx,
                                excludeReimbursement = route.excludeReimbursement,
                            )
                        } else {
                            null
                        }
                        DetailListPage(
                            currentBook = currentBook,
                            books = books,
                            details = drillDetails,
                            accounts = accounts,
                            smallCategories = smallCategories,
                            tags = tags,
                            shops = shops,
                            currencies = currencies,
                            monthStart = monthStart,
                            amountsHidden = appearance.amountsHidden,
                            dataDisplay = displaySettings.dataDisplay,
                            drillTitle = route.drillTitle,
                            initialCriteria = initialCriteria,
                            fixedRange = range,
                            detailRepository = detailRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onOpenSearch = { backStack.add(StarroadRoute.DetailSearch) },
                            onOpenCalendar = { backStack.add(StarroadRoute.Calendar) },
                            onEditDetail = { id -> backStack.add(StarroadRoute.DetailCreate(editDetailId = id)) },
                            onCreateDetail = { backStack.add(StarroadRoute.DetailCreate()) },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.ChartSettings> {
                        ChartSettingsPage(
                            monthStart = monthStart,
                            weekStart = weekStart,
                            onUpdateMonthStart = { day ->
                                scope.launch {
                                    database.appConfigDao().put(
                                        AppConfigEntity(DatabaseSeeder.KEY_MONTH_START, day.coerceIn(1, 28).toString()),
                                    )
                                }
                            },
                            onUpdateWeekStart = { day ->
                                scope.launch {
                                    database.appConfigDao().put(
                                        AppConfigEntity(DatabaseSeeder.KEY_WEEK_START, day.coerceIn(1, 7).toString()),
                                    )
                                }
                            },
                            onOpenCustomChartHome = { backStack.add(StarroadRoute.CustomChartHome) },
                            onBack = { backStack.removeLastOrNull() },
                        )
                    }

                    entry<StarroadRoute.CustomChartHome> {
                        CustomChartHomePage(
                            config = displaySettings.chart,
                            onUpdate = { next ->
                                onUpdateDisplaySettings(displaySettings.copy(chart = next))
                            },
                            onBack = { backStack.removeLastOrNull() },
                        )
                    }

                    entry<StarroadRoute.DetailSearch> {
                        DetailSearchPage(
                            currentBook = currentBook,
                            details = bookDetails,
                            accounts = accounts,
                            smallCategories = smallCategories,
                            tags = tags,
                            shops = shops,
                            currencies = currencies,
                            amountsHidden = appearance.amountsHidden,
                            onBack = { backStack.removeLastOrNull() },
                            onEditDetail = { id -> backStack.add(StarroadRoute.DetailCreate(editDetailId = id)) },
                        )
                    }

                    entry<StarroadRoute.Calendar> {
                        CalendarPage(
                            currentBook = currentBook,
                            details = bookDetails,
                            accounts = accounts,
                            currencies = currencies,
                            weekStart = weekStart,
                            amountsHidden = appearance.amountsHidden,
                            onBack = { backStack.removeLastOrNull() },
                            onEditDetail = { id -> backStack.add(StarroadRoute.DetailCreate(editDetailId = id)) },
                            onCreateForDate = { ms -> backStack.add(StarroadRoute.DetailCreate(initialDateMs = ms)) },
                        )
                    }

                    entry<StarroadRoute.AccountDetail> { route ->
                        val acc = accounts.firstOrNull { it.id == route.accountId }
                        AccountDetailPage(
                            account = acc,
                            allDetails = allDetails,
                            currencies = currencies,
                            balanceCents = balances[route.accountId] ?: 0L,
                            currentBookId = effectiveBookId,
                            monthStart = monthStart,
                            amountsHidden = appearance.amountsHidden,
                            masterRepo = masterDataRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onEditAccount = { id -> backStack.add(StarroadRoute.AccountEdit(id)) },
                            onEditDetail = { id -> backStack.add(StarroadRoute.DetailCreate(editDetailId = id)) },
                            onAddRecord = { id -> backStack.add(StarroadRoute.DetailCreate(initialAccountId = id)) },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.AccountEdit> { route ->
                        val existing = route.accountId?.let { id -> accounts.firstOrNull { it.id == id } }
                        AccountEditPage(
                            existing = existing,
                            currencies = currenciesList,
                            currentBookId = effectiveBookId,
                            masterRepo = masterDataRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.AccountSort> {
                        AccountSortPage(
                            accounts = accounts,
                            groups = accountGroups,
                            settings = accountingSettings,
                            onUpdateSettings = onUpdateAccountingSettings,
                            masterRepo = masterDataRepository,
                            onBack = { backStack.removeLastOrNull() },
                        )
                    }

                    entry<StarroadRoute.SettingsRoot> {
                        SettingsPage(
                            currentBookName = currentBook?.name ?: tr("common.default_book"),
                            developerMode = developerMode,
                            onBack = { backStack.removeLastOrNull() },
                            onOpenBookData = { backStack.add(StarroadRoute.BookData) },
                            onOpenTheme = { backStack.add(StarroadRoute.ThemeSettings) },
                            onOpenAccountingSettings = { backStack.add(StarroadRoute.AccountingSettings) },
                            onOpenChartSettings = { backStack.add(StarroadRoute.ChartSettings) },
                            onOpenNotifications = { backStack.add(StarroadRoute.Notifications) },
                            onOpenSecurity = { backStack.add(StarroadRoute.AppLock) },
                            onOpenExtension = { backStack.add(StarroadRoute.Extension) },
                            onOpenBackup = { backStack.add(StarroadRoute.Backup) },
                            onOpenRecycle = { backStack.add(StarroadRoute.RecycleBin) },
                            onOpenAbout = { backStack.add(StarroadRoute.About) },
                            onOpenDeveloper = { backStack.add(StarroadRoute.DeveloperOptions) },
                            onPendingItemClick = { showNotice(tr("settings.node_pending")) },
                        )
                    }

                    entry<StarroadRoute.BookData> {
                        BookDataSettingsPage(
                            currentBook = currentBook,
                            smallCategories = smallCategories,
                            tags = tags,
                            members = members,
                            shops = shops,
                            currencies = currenciesList,
                            onBack = { backStack.removeLastOrNull() },
                            onOpenCategories = { type -> backStack.add(StarroadRoute.CategoryManage(type)) },
                            onOpenTags = { backStack.add(StarroadRoute.TagManage) },
                            onOpenMembers = { backStack.add(StarroadRoute.MemberManage) },
                            onOpenShops = { backStack.add(StarroadRoute.ShopManage) },
                            onOpenCurrencies = { backStack.add(StarroadRoute.CurrencyManage) },
                            onOpenBookManage = { backStack.add(StarroadRoute.BookManage) },
                        )
                    }

                    entry<StarroadRoute.BookManage> {
                        BookManagePage(
                            books = books,
                            currentBookId = effectiveBookId,
                            currencies = currenciesList,
                            configMap = configMap,
                            masterRepo = masterDataRepository,
                            onSwitchBook = { bookId ->
                                scope.launch { detailRepository.switchCurrentBook(bookId) }
                            },
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.CategoryManage> { route ->
                        CategoryManagePage(
                            detailType = route.detailType,
                            bookId = effectiveBookId,
                            bigCategories = bigCategories,
                            smallCategories = smallCategories,
                            masterRepo = masterDataRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.TagManage> {
                        TagManagePage(
                            bookId = effectiveBookId,
                            tags = tags,
                            masterRepo = masterDataRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.ShopManage> {
                        ShopManagePage(
                            bookId = effectiveBookId,
                            shops = shops,
                            masterRepo = masterDataRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.MemberManage> {
                        MemberManagePage(
                            bookId = effectiveBookId,
                            members = members,
                            masterRepo = masterDataRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.CurrencyManage> {
                        CurrencyManagePage(
                            currencies = currenciesList,
                            masterRepo = masterDataRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.AccountingSettings> {
                        AccountingSettingsPage(
                            settings = accountingSettings,
                            onUpdate = onUpdateAccountingSettings,
                            onBack = { backStack.removeLastOrNull() },
                            onOpenPreferences = { backStack.add(StarroadRoute.CreatePreferences) },
                            onOpenReimbursement = { backStack.add(StarroadRoute.ReimbursementSettings) },
                            onOpenLink = { backStack.add(StarroadRoute.LinkSettings) },
                            onOpenCurrencies = { backStack.add(StarroadRoute.CurrencyManage) },
                        )
                    }

                    entry<StarroadRoute.CreatePreferences> {
                        CreatePreferencesPage(
                            settings = accountingSettings,
                            onUpdate = onUpdateAccountingSettings,
                            onBack = { backStack.removeLastOrNull() },
                            onOpenRemarks = { backStack.add(StarroadRoute.RemarkSettings) },
                            onOpenActionOptions = { backStack.add(StarroadRoute.ActionOptions) },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.RemarkSettings> {
                        RemarkSettingsPage(
                            settings = accountingSettings,
                            onUpdate = onUpdateAccountingSettings,
                            onBack = { backStack.removeLastOrNull() },
                            onOpenCommonRemarks = { backStack.add(StarroadRoute.CommonRemarkManage) },
                        )
                    }

                    entry<StarroadRoute.CommonRemarkManage> {
                        CommonRemarkManagePage(
                            settings = accountingSettings,
                            onUpdate = onUpdateAccountingSettings,
                            onBack = { backStack.removeLastOrNull() },
                        )
                    }

                    entry<StarroadRoute.ActionOptions> {
                        ActionOptionsPage(
                            settings = accountingSettings,
                            onUpdate = onUpdateAccountingSettings,
                            onBack = { backStack.removeLastOrNull() },
                        )
                    }

                    entry<StarroadRoute.ReimbursementSettings> {
                        ReimbursementSettingsPage(
                            settings = accountingSettings,
                            onUpdate = onUpdateAccountingSettings,
                            onBack = { backStack.removeLastOrNull() },
                        )
                    }

                    entry<StarroadRoute.LinkSettings> {
                        LinkSettingsPage(
                            settings = accountingSettings,
                            onUpdate = onUpdateAccountingSettings,
                            onBack = { backStack.removeLastOrNull() },
                        )
                    }

                    entry<StarroadRoute.ThemeSettings> {
                        ThemeSettingsPage(
                            appearance = appearance,
                            displaySettings = displaySettings,
                            dark = dark,
                            monetAvailable = monetAvailable,
                            wideLayout = wideLayout,
                            onUpdateAppearance = onUpdateAppearance,
                            onUpdateDisplay = onUpdateDisplaySettings,
                            onBack = { backStack.removeLastOrNull() },
                            onOpenNavBar = { backStack.add(StarroadRoute.NavBarSettings) },
                            onOpenCustomHome = { backStack.add(StarroadRoute.CustomHome) },
                            onOpenDetailStyle = { backStack.add(StarroadRoute.DetailListStyle) },
                            onOpenFeatureSwitches = { backStack.add(StarroadRoute.FeatureSwitches) },
                        )
                    }

                    entry<StarroadRoute.NavBarSettings> {
                        NavigationBarSettingsPage(
                            appearance = appearance,
                            navItems = navItems,
                            dark = dark,
                            onUpdateAppearance = onUpdateAppearance,
                            onBack = { backStack.removeLastOrNull() },
                        )
                    }

                    entry<StarroadRoute.CustomHome> {
                        CustomHomeSettingsPage(
                            currentBook = currentBook,
                            configMap = configMap,
                            displaySettings = displaySettings,
                            masterRepo = masterDataRepository,
                            onUpdateDisplay = onUpdateDisplaySettings,
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.DetailListStyle> {
                        DetailListStylePage(
                            displaySettings = displaySettings,
                            onUpdateDisplay = onUpdateDisplaySettings,
                            onBack = { backStack.removeLastOrNull() },
                        )
                    }

                    entry<StarroadRoute.FeatureSwitches> {
                        FeatureSwitchesPage(
                            displaySettings = displaySettings,
                            onUpdateDisplay = onUpdateDisplaySettings,
                            onBack = { backStack.removeLastOrNull() },
                        )
                    }

                    entry<StarroadRoute.DeveloperOptions> {
                        DeveloperOptionsPage(
                            appearance = appearance,
                            onUpdateAppearance = onUpdateAppearance,
                            onDisableDeveloperMode = { onSetDeveloperMode(false) },
                            onBack = { backStack.removeLastOrNull() },
                        )
                    }

                    entry<StarroadRoute.Notifications> {
                        NotificationSettingsPage(
                            settings = reminderSettings,
                            onUpdate = onUpdateReminderSettings,
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.Extension> {
                        ExtensionPage(
                            settings = extensionSettings,
                            onUpdate = onUpdateExtensionSettings,
                            onOpenUrlSchemeDocs = { backStack.add(StarroadRoute.UrlSchemeDocs) },
                            onOpenAutoAccounting = { backStack.add(StarroadRoute.AutoAccounting) },
                            onBack = { backStack.removeLastOrNull() },
                        )
                    }

                    entry<StarroadRoute.UrlSchemeDocs> {
                        UrlSchemeDocsPage(
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.RecycleBin> {
                        RecycleBinPage(
                            deletedDetails = deletedDetails,
                            deletedAccounts = deletedAccounts,
                            deletedBooks = deletedBooks,
                            currencies = currencies,
                            masterRepo = masterDataRepository,
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.About> {
                        AboutPage(
                            versionName = BuildConfig.VERSION_NAME,
                            updateState = updateState,
                            updateDownload = updateDownload,
                            onCheckUpdate = {
                                if (updateState is AppUpdates.State.Available || updateDownload !is AppUpdates.Download.Idle) {
                                    AppUpdates.reopenDialog()
                                } else {
                                    AppUpdates.checkManually(
                                        currentVersionName = BuildConfig.VERSION_NAME,
                                        onUpToDate = { showNotice(tr("about.update_latest")) },
                                        onFailed = { showNotice(tr("about.update_failed_summary")) },
                                    )
                                }
                            },
                            onIconClick = {
                                if (developerMode) {
                                    showNotice(tr("developer.already_enabled"))
                                } else {
                                    devTapCount++
                                    val left = 10 - devTapCount
                                    if (left <= 0) {
                                        devTapCount = 0
                                        onSetDeveloperMode(true)
                                        showNotice(tr("developer.enabled"))
                                    } else if (left <= 4) {
                                        showNotice(tr("developer.countdown", left))
                                    }
                                }
                            },
                            onLanguageChange = onLanguageChange,
                            onOpenCredits = { backStack.add(StarroadRoute.Credits) },
                            onBack = { backStack.removeLastOrNull() },
                        )
                    }

                    entry<StarroadRoute.Credits> {
                        CreditsPage(onBack = { backStack.removeLastOrNull() })
                    }

                    entry<StarroadRoute.AppLock> {
                        AppLockSettingsPage(
                            settings = lockSettings,
                            biometricAvailable = biometricAvailable,
                            onUpdateSettings = onUpdateLockSettings,
                            onSavePassword = onSaveLockPassword,
                            onVerifyPassword = onVerifyLockPassword,
                            onDisableAndClearPassword = onDisableAndClearLock,
                            onLockNow = onLockNow,
                            onOpenBackup = { backStack.add(StarroadRoute.Backup) },
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.Backup> {
                        BackupPage(
                            importRepository = importRepository,
                            importLogs = importLogs,
                            onBack = { backStack.removeLastOrNull() },
                            onOpenLocalBackup = { backStack.add(StarroadRoute.LocalBackup) },
                            onOpenWebDavBackup = { backStack.add(StarroadRoute.WebDavBackup) },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.LocalBackup> {
                        LocalBackupPage(
                            database = database,
                            prefs = prefs,
                            onRestored = onReloadAllSettings,
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.WebDavBackup> {
                        WebDavBackupPage(
                            database = database,
                            prefs = prefs,
                            onRestored = onReloadAllSettings,
                            onBack = { backStack.removeLastOrNull() },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.AutoAccounting> {
                        AutoAccountingPage(onBack = { backStack.removeLastOrNull() })
                    }
                }
            }

            BookPickerSheet(
                show = showHomeBookPicker,
                books = books,
                currentBookId = effectiveBookId,
                onSelect = { target ->
                    scope.launch { detailRepository.switchCurrentBook(target.id) }
                },
                onDismiss = { showHomeBookPicker = false },
            )

            UpdateAvailableDialog(
                release = updateDialogRelease,
                download = updateDownload,
                onDismiss = { AppUpdates.dismissDialog() },
                onShowNotice = ::showNotice,
            )

            QuickSyncConflictDialog(
                show = quickSyncConflict != null,
                remoteName = quickSyncConflict?.name.orEmpty(),
                onUseCloud = {
                    val remote = quickSyncConflict ?: return@QuickSyncConflictDialog
                    onClearQuickSyncConflict()
                    scope.launch {
                        runCatching {
                            WebDavBackupLock.withLock {
                                val service = WebDavBackupService(context, database, prefs)
                                val payload = service.restore(remote, null)
                                try {
                                    BackupArchive.applyPayload(context, database, prefs, payload)
                                    prefs.recordSync(remote.name, prefs.lastLocalChangeAt())
                                } finally {
                                    payload.close()
                                }
                            }
                        }.onSuccess {
                            onReloadAllSettings()
                            showNotice(tr("backup.restore_done"))
                        }.onFailure {
                            backStack.add(StarroadRoute.WebDavBackup)
                            showNotice(tr("backup.restore_failed", it.message ?: ""))
                        }
                    }
                },
                onOverwriteCloud = {
                    onClearQuickSyncConflict()
                    scope.launch {
                        runCatching { QuickSync.overwriteCloud(context, database, prefs) }
                            .onSuccess { showNotice(tr("backup.export_success", it.name)) }
                            .onFailure { showNotice(tr("backup.export_failed", it.message ?: "")) }
                    }
                },
                onDefer = {
                    quickSyncConflict?.let { QuickSync.defer(prefs, it) }
                    onClearQuickSyncConflict()
                },
            )
        }
    }
}
