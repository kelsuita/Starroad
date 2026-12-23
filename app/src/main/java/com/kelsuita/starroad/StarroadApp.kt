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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.Appearance
import com.kelsuita.starroad.data.db.DatabaseSeeder
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.BalanceCalculator
import com.kelsuita.starroad.domain.NetAssetsCalculator
import com.kelsuita.starroad.sync.lch.LchImportRepository
import com.kelsuita.starroad.ui.AccountsPage
import com.kelsuita.starroad.ui.AutoAccountingPage
import com.kelsuita.starroad.ui.BackupPage
import com.kelsuita.starroad.ui.ChartPlaceholderPage
import com.kelsuita.starroad.ui.HomePage
import com.kelsuita.starroad.ui.LocalBlurActive
import com.kelsuita.starroad.ui.LocalModalBackdrop
import com.kelsuita.starroad.ui.MorePage
import com.kelsuita.starroad.ui.SettingsPage
import com.kelsuita.starroad.ui.StarroadNavigationBar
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
    @Serializable data object SettingsRoot : StarroadRoute
    @Serializable data object Backup : StarroadRoute
    @Serializable data object AutoAccounting : StarroadRoute
}

@Composable
internal fun StarroadApp(
    activity: ComponentActivity?,
    database: StarroadDatabase,
    importRepository: LchImportRepository,
    appearance: Appearance,
    dark: Boolean,
    onToggleAmountsHidden: () -> Unit,
) {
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

    val currencies = remember(currenciesList) { currenciesList.associateBy { it.id.toInt() } }
    val bookDetails = remember(allDetails, effectiveBookId) { allDetails.filter { it.bookId == effectiveBookId } }
    val balances = remember(accounts, allDetails) { BalanceCalculator.computeBalances(accounts, allDetails) }
    val netAssets = remember(accounts, balances, currencies, currentBook) {
        NetAssetsCalculator.compute(
            accounts = accounts,
            balances = balances,
            currencies = currencies,
            baseCurrencyId = currentBook?.currencyId ?: 0,
        )
    }

    val navItems = listOf(
        tr("nav.home") to iconHome,
        tr("nav.accounts") to iconAccounts,
        tr("nav.chart") to iconChart,
        tr("nav.more") to iconMore,
    )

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
            backDialogsOpen = false,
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
                                when (page) {
                                    0 -> HomePage(
                                        currentBook = currentBook,
                                        accounts = accounts,
                                        details = bookDetails,
                                        currencies = currencies,
                                        netAssets = netAssets,
                                        monthStart = monthStart,
                                        weekStart = weekStart,
                                        recentCount = recentCount,
                                        amountsHidden = appearance.amountsHidden,
                                        onToggleAmountsHidden = onToggleAmountsHidden,
                                        onOpenBackup = { backStack.add(StarroadRoute.Backup) },
                                        onAddClick = { showNotice(tr("home.record_coming_soon")) },
                                        contentPadding = shellPadding,
                                    )
                                    1 -> AccountsPage(
                                        accounts = accounts,
                                        accountGroups = accountGroups,
                                        balances = balances,
                                        currencies = currencies,
                                        netAssets = netAssets,
                                        amountsHidden = appearance.amountsHidden,
                                        onToggleAmountsHidden = onToggleAmountsHidden,
                                        onSetGroupClosed = { groupId, closed ->
                                            scope.launch {
                                                database.accountDao().setGroupClosed(groupId, if (closed) 1 else 0)
                                            }
                                        },
                                        contentPadding = shellPadding,
                                    )
                                    2 -> ChartPlaceholderPage(contentPadding = shellPadding)
                                    else -> MorePage(
                                        onOpenAutoAccounting = { backStack.add(StarroadRoute.AutoAccounting) },
                                        onOpenBackup = { backStack.add(StarroadRoute.Backup) },
                                        onOpenRecycle = { showNotice(tr("more.recycle_coming_soon")) },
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

                    entry<StarroadRoute.SettingsRoot> {
                        SettingsPage(
                            currentBookName = currentBook?.name ?: tr("common.default_book"),
                            onBack = { backStack.removeLastOrNull() },
                            onOpenBackup = { backStack.add(StarroadRoute.Backup) },
                            onPendingItemClick = { showNotice(tr("settings.node_pending")) },
                        )
                    }

                    entry<StarroadRoute.Backup> {
                        BackupPage(
                            importRepository = importRepository,
                            importLogs = importLogs,
                            onBack = { backStack.removeLastOrNull() },
                            onPendingItemClick = { showNotice(tr("settings.node_pending")) },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.AutoAccounting> {
                        AutoAccountingPage(onBack = { backStack.removeLastOrNull() })
                    }
                }
            }
        }
    }
}
