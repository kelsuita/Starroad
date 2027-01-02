package com.kelsuita.starroad

import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.height
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.AccountingSettings
import com.kelsuita.starroad.data.AppLanguage
import com.kelsuita.starroad.data.AppLockSettings
import com.kelsuita.starroad.data.AppUpdates
import com.kelsuita.starroad.data.Appearance
import com.kelsuita.starroad.data.effectiveFloatingNavBarStyle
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
import com.kelsuita.starroad.domain.AccountLinkRules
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
import com.kelsuita.starroad.ui.AccountDetailPage
import com.kelsuita.starroad.ui.AccountBankSelectPage
import com.kelsuita.starroad.ui.AccountEditPage
import com.kelsuita.starroad.ui.AccountIconRegistry
import com.kelsuita.starroad.ui.AccountTypeSelectPage
import com.kelsuita.starroad.ui.AccountSortPage
import com.kelsuita.starroad.ui.AccountsPage
import com.kelsuita.starroad.ui.AssetReportPage
import com.kelsuita.starroad.ui.AppDialog
import com.kelsuita.starroad.ui.AutoDraftBoxPage
import com.kelsuita.starroad.ui.AutoKeepAliveGuidePage
import com.kelsuita.starroad.ui.DialogActionRow
import com.kelsuita.starroad.ui.DialogTextButton
import com.kelsuita.starroad.ui.BookPickerSheet
import com.kelsuita.starroad.ui.BudgetEditPage
import com.kelsuita.starroad.ui.BudgetListPage
import com.kelsuita.starroad.ui.CalendarPage
import com.kelsuita.starroad.ui.ChartPage
import com.kelsuita.starroad.ui.ChartRankPage
import com.kelsuita.starroad.ui.CycleEditPage
import com.kelsuita.starroad.ui.CycleListPage
import com.kelsuita.starroad.ui.DetailCreatePage
import com.kelsuita.starroad.ui.DetailLinkPage
import com.kelsuita.starroad.ui.DetailListPage
import com.kelsuita.starroad.ui.DetailSearchPage
import com.kelsuita.starroad.ui.HomePage
import com.kelsuita.starroad.ui.LocalAccountNames
import com.kelsuita.starroad.ui.LocalBlurActive
import com.kelsuita.starroad.ui.LocalDividerConfig
import com.kelsuita.starroad.ui.LocalGlassRailState
import com.kelsuita.starroad.ui.LocalModalBackdrop
import com.kelsuita.starroad.ui.LocalRailInset
import com.kelsuita.starroad.ui.CategoryIconRegistry
import com.kelsuita.starroad.ui.LocalCategoryIconRegistry
import com.kelsuita.starroad.ui.LocalTagColorRegistry
import com.kelsuita.starroad.ui.searchLayer
import com.kelsuita.starroad.ui.TagColorRegistry
import com.kelsuita.starroad.ui.MochiSideNavigationRail
import com.kelsuita.starroad.ui.PreferenceFlash
import com.kelsuita.starroad.ui.QuickSyncConflictDialog
import com.kelsuita.starroad.ui.ReceivablePayablePage
import com.kelsuita.starroad.ui.ReimbursementPage
import com.kelsuita.starroad.ui.SETTINGS_SECONDARY_ROOTS
import com.kelsuita.starroad.ui.SettingsDetailDependencies
import com.kelsuita.starroad.ui.SettingsHomeScreen
import com.kelsuita.starroad.ui.StarroadNavigationBar
import com.kelsuita.starroad.ui.TabletSettingsScreen
import com.kelsuita.starroad.ui.TemplateEditPage
import com.kelsuita.starroad.ui.TemplateListPage
import com.kelsuita.starroad.ui.UpdateAvailableDialog
import com.kelsuita.starroad.ui.iconAccounts
import com.kelsuita.starroad.ui.iconChart
import com.kelsuita.starroad.ui.iconHome
import com.kelsuita.starroad.ui.iconAppSettings
import com.kelsuita.starroad.ui.isMiuixWideWindow
import com.kelsuita.starroad.ui.isSettingsDetailRoute
import com.kelsuita.starroad.ui.registerSettingsDetailEntries
import com.kelsuita.starroad.ui.settingsRouteChain
import com.kyant.backdrop.backdrops.layerBackdrop as liquidLayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop as rememberLiquidLayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.NavigationRailValue
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.VerticalDivider
import top.yukonga.miuix.kmp.basic.rememberNavigationRailState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.theme.MiuixTheme
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.navigation.MochiNavigationRailDefaults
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
        val initialAccount2Id: Long? = null,
        val initialDetailType: Int? = null,
        val initialSmallTypeName: String? = null,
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
    @Serializable data class CycleList(
        val accountId: Long? = null,
        val initialTab: Int = 0,
    ) : StarroadRoute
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
        val memberId: Long = 0L,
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
        val memberIds: List<Long> = emptyList(),
        val bookIds: List<Long> = emptyList(),
        val allBooks: Boolean = false,
    ) : StarroadRoute
    @Serializable data object ChartSettings : StarroadRoute
    @Serializable data object CustomChartHome : StarroadRoute
    @Serializable data class ChartRank(
        val mode: Int,
        val title: String,
        val dimensionId: Int = 0,
        val startMs: Long? = null,
        val endMs: Long? = null,
        val periodLabel: String = "",
        val allBooks: Boolean = false,
        val bookIds: List<Long> = emptyList(),
    ) : StarroadRoute
    @Serializable data class DetailSearch(val initialAccountId: Long? = null) : StarroadRoute
    @Serializable data class DetailLink(
        val linkId: Long,
        val fromDetailId: Long? = null,
    ) : StarroadRoute
    @Serializable data object Calendar : StarroadRoute
    @Serializable data object AssetReport : StarroadRoute
    @Serializable data object AccountSort : StarroadRoute
    @Serializable data class AccountDetail(val accountId: Long) : StarroadRoute
    @Serializable data object AccountCreateFlow : StarroadRoute
    @Serializable data object AccountTypeSelect : StarroadRoute
    @Serializable data class AccountBankSelect(val accountType: Int) : StarroadRoute
    @Serializable data class AccountEdit(
        val accountId: Long? = null,
        val initialType: Int = 0,
        val initialName: String = "",
        val initialIcon: String = "",
        val initialIconRes: Int = 0,
    ) : StarroadRoute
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
    @Serializable data object CustomFont : StarroadRoute
    @Serializable data object NavBarSettings : StarroadRoute
    @Serializable data object MochiRailSettings : StarroadRoute
    @Serializable data object CustomHome : StarroadRoute
    @Serializable data object DetailListStyle : StarroadRoute
    @Serializable data object DividerSettings : StarroadRoute
    @Serializable data object FeatureSwitches : StarroadRoute
    @Serializable data object DeveloperOptions : StarroadRoute
    @Serializable data object Notifications : StarroadRoute
    @Serializable data object Extension : StarroadRoute
    @Serializable data object UrlSchemeDocs : StarroadRoute
    @Serializable data object RecycleBin : StarroadRoute
    @Serializable data object About : StarroadRoute
    @Serializable data object Contributors : StarroadRoute
    @Serializable data object Credits : StarroadRoute
    @Serializable data object AppLock : StarroadRoute
    @Serializable data object Backup : StarroadRoute
    @Serializable data object LocalBackup : StarroadRoute
    @Serializable data object WebDavBackup : StarroadRoute
    @Serializable data object AutoAccounting : StarroadRoute
    @Serializable data object DraftBox : StarroadRoute
    @Serializable data object AutoKeepAliveGuide : StarroadRoute
}

@Serializable
internal sealed interface AccountCreateStep : NavKey {
    @Serializable data object TypeSelect : AccountCreateStep
    @Serializable data class BankSelect(val accountType: Int) : AccountCreateStep
    @Serializable data class Edit(
        val initialType: Int = 0,
        val initialName: String = "",
        val initialIcon: String = "",
        val initialIconRes: Int = 0,
    ) : AccountCreateStep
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
    appLocked: Boolean = false,
    resumeTick: Int = 0,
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
    onBookThemeChange: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val effectiveNavStyle = effectiveFloatingNavBarStyle(appearance.floatingNavBarStyle, blurActive)
    val useGlassBar = effectiveNavStyle == 1 && blurActive
    val useLiquidBar = effectiveNavStyle == 2 && blurActive
    val useMochiBar = effectiveNavStyle == 3
    val modalBackdrop = if (blurActive) rememberLayerBackdrop(backgroundColor = pageBackground) else null
    val navBackdrop = if (blurActive && (useGlassBar || useLiquidBar)) {
        rememberLayerBackdrop(backgroundColor = pageBackground)
    } else {
        null
    }
    val liquidNavBackdrop = if (blurActive && useLiquidBar) {
        rememberLiquidLayerBackdrop {
            drawRect(pageBackground)
            drawContent()
        }
    } else {
        null
    }
    val backInterceptor = remember { BackInterceptor() }
    val snackbarHostState = remember { SnackbarHostState() }
    val useSystemToastLatest by rememberUpdatedState(appearance.useSystemToast)
    var activeToast by remember { mutableStateOf<Toast?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            activeToast?.cancel()
            activeToast = null
        }
    }
    val scope = rememberCoroutineScope()

    val backStack = rememberNavBackStack<StarroadRoute>(StarroadRoute.Root)
    val settingsPaneStack = rememberNavBackStack<StarroadRoute>(StarroadRoute.BookData)
    fun pushRoute(route: StarroadRoute) {
        if (route !in backStack) backStack.add(route)
    }
    fun popRoute() {
        if (backStack.size > 1) backStack.removeLastOrNull()
    }
    var settingsSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var moreSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var homeSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var homeBatchSelection by remember { mutableStateOf(false) }
    var accountCreateWizardAtRoot by remember { mutableStateOf(true) }
    var settingsRootFromFlattenedTab by rememberSaveable { mutableStateOf(false) }
    val pagerState = rememberPagerState(pageCount = { 4 })
    val pagerFlingBehavior = PagerDefaults.flingBehavior(
        pagerState,
        snapAnimationSpec = PagerNavigationSpringSpec,
    )
    var selectedTab by remember { mutableIntStateOf(pagerState.currentPage) }
    var tabGeneration by remember { mutableIntStateOf(0) }
    var isNavigatingTab by remember { mutableStateOf(false) }
    var navJob by remember { mutableStateOf<Job?>(null) }
    var navBarInteracting by remember { mutableStateOf(false) }
    var showHomeBookPicker by remember { mutableStateOf(false) }
    var devTapCount by remember { mutableIntStateOf(0) }
    val updateState by AppUpdates.state.collectAsState()
    val updateDownload by AppUpdates.download.collectAsState()
    val updateDialogRelease by AppUpdates.dialogRelease.collectAsState()
    val wideLayout = isMiuixWideWindow()

    LaunchedEffect(pendingDeepRoute) {
        val target = pendingDeepRoute ?: return@LaunchedEffect
        when {
            target == "detail_create" -> pushRoute(StarroadRoute.DetailCreate())
            target == "template_list" -> pushRoute(StarroadRoute.TemplateList)
            target == "detail_search" -> {
                val targetHomeIdx = navTabOrderForPreset(displaySettings.dataDisplay.navOrderPreset)
                    .indexOf(0)
                    .coerceAtLeast(0)
                while (backStack.size > 1) backStack.removeLastOrNull()
                moreSearchExpanded = false
                selectedTab = targetHomeIdx
                pagerState.scrollToPage(targetHomeIdx)
                homeSearchExpanded = true
            }
            target == "custom_font" -> {
                if (wideLayout) {
                    Snapshot.withMutableSnapshot {
                        settingsPaneStack.clear()
                        settingsPaneStack.add(StarroadRoute.ThemeSettings)
                        settingsPaneStack.add(StarroadRoute.CustomFont)
                    }
                    settingsRootFromFlattenedTab = false
                    pushRoute(StarroadRoute.SettingsRoot)
                } else {
                    settingsRootFromFlattenedTab = false
                    pushRoute(StarroadRoute.SettingsRoot)
                    pushRoute(StarroadRoute.ThemeSettings)
                    pushRoute(StarroadRoute.CustomFont)
                }
            }
            target.startsWith("account_detail:") -> target.removePrefix("account_detail:").toLongOrNull()?.let {
                pushRoute(StarroadRoute.AccountDetail(it))
            }
            target.startsWith("detail_edit:") -> target.removePrefix("detail_edit:").toLongOrNull()?.let {
                pushRoute(StarroadRoute.DetailCreate(editDetailId = it))
            }
            target == "draft_box" -> pushRoute(StarroadRoute.DraftBox)
            target == "auto_keepalive_guide" -> pushRoute(StarroadRoute.AutoKeepAliveGuide)
        }
        onClearDeepRoute()
    }

    var unreadDraftCount by remember { mutableIntStateOf(0) }
    var showA11yStoppedDialog by remember { mutableStateOf(false) }
    var lastA11yPromptMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(resumeTick, backStack.size) {
        unreadDraftCount = com.kelsuita.starroad.auto.AutoDraftManager.unreadCount(context)
    }
    LaunchedEffect(resumeTick, appLocked) {
        val currentTop = backStack.lastOrNull() as? StarroadRoute
        val onAutoSettings = currentTop == StarroadRoute.AutoAccounting || currentTop == StarroadRoute.AutoKeepAliveGuide
        if (!appLocked &&
            !onAutoSettings &&
            com.kelsuita.starroad.auto.AutoTrackConfig.isEnabled(context) &&
            com.kelsuita.starroad.auto.AutoTrackConfig.isStartupA11yCheckEnabled(context) &&
            !com.kelsuita.starroad.auto.AutoTrackConfig.isAccessibilityServiceEnabled(context)
        ) {
            val now = System.currentTimeMillis()
            if (lastA11yPromptMs == 0L || now - lastA11yPromptMs > 30 * 60_000L) {
                lastA11yPromptMs = now
                showA11yStoppedDialog = true
            }
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            if (!isNavigatingTab) selectedTab = page
        }
    }

    fun pushSettingsTarget(route: StarroadRoute) {
        // Jump directly to the target settings page instead of pushing intermediate ancestor pages.
        pushRoute(route)
    }
    fun openSettingsEntry(route: StarroadRoute) {
        if (wideLayout && isSettingsDetailRoute(route)) {
            Snapshot.withMutableSnapshot {
                settingsPaneStack.clear()
                settingsPaneStack.add(route)
            }
            settingsRootFromFlattenedTab = true
            pushRoute(StarroadRoute.SettingsRoot)
        } else {
            pushSettingsTarget(route)
        }
    }
    val windowWidthDp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val expandedRail = windowWidthDp >= 1200.dp
    val useGlassRail = wideLayout && (effectiveNavStyle == 1 || effectiveNavStyle == 2)
    val useFloatingMochiRail = wideLayout && useMochiBar && appearance.mochiRailStyle == 1
    val useDockedMochiRail = wideLayout && useMochiBar && appearance.mochiRailStyle == 0
    val mochiNavBackdrop = if (useMochiBar && blurActive && !wideLayout) {
        rememberMochiBackdrop(background = pageBackground)
    } else {
        null
    }
    val mochiRailBackdrop = if (useFloatingMochiRail && blurActive) {
        rememberMochiBackdrop(background = pageBackground)
    } else {
        null
    }
    val hasDockedStartRail = wideLayout && !useGlassRail && !useFloatingMochiRail
    val railState = rememberNavigationRailState(
        initialValue = if (expandedRail) NavigationRailValue.Expanded else NavigationRailValue.Collapsed,
    )
    val glassRailState = rememberGlassNavigationRailState(initialExpanded = expandedRail)
    // Only crossing the breakpoint overrides a restored manual choice (matches Miuix OS4 SettingsShell).
    var previousExpandRail by rememberSaveable { mutableStateOf(expandedRail) }
    LaunchedEffect(expandedRail) {
        if (previousExpandRail != expandedRail) {
            if (expandedRail) railState.expand() else railState.collapse()
            glassRailState.expanded = expandedRail
            previousExpandRail = expandedRail
        }
    }
    val targetGlassRailInset = if (useGlassRail && glassRailState.expanded) {
        GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth
    } else 0.dp
    val floatingMochiRailInset = if (useFloatingMochiRail) MochiNavigationRailDefaults.Width else 0.dp
    val effectiveTargetRailInset = if (useGlassRail) targetGlassRailInset else floatingMochiRailInset
    val contentPaneWidth = (windowWidthDp - effectiveTargetRailInset).coerceAtLeast(0.dp)
    val layoutDirection = LocalLayoutDirection.current
    val cutoutInsets = WindowInsets.displayCutout.asPaddingValues()
    val cutoutStart = cutoutInsets.calculateStartPadding(layoutDirection)
    val cutoutEnd = cutoutInsets.calculateEndPadding(layoutDirection)
    val contentRailInset = floatingMochiRailInset

    // Preserve active settings stack and search state across compact <-> wide window resizes.
    var lastWideLayout by rememberSaveable { mutableStateOf(wideLayout) }
    LaunchedEffect(wideLayout) {
        if (lastWideLayout == wideLayout) return@LaunchedEffect
        lastWideLayout = wideLayout
        if (wideLayout) {
            val rootIdx = backStack.indexOfLast { it == StarroadRoute.SettingsRoot }
            if (rootIdx >= 0 && rootIdx < backStack.lastIndex) {
                val trailing = backStack.subList(rootIdx + 1, backStack.size).toList()
                val typedTrailing = trailing.filterIsInstance<StarroadRoute>()
                if (typedTrailing.size == trailing.size && typedTrailing.all { isSettingsDetailRoute(it) }) {
                    val normalized = if (typedTrailing.first() in SETTINGS_SECONDARY_ROOTS) {
                        typedTrailing
                    } else {
                        settingsRouteChain(typedTrailing.last())
                    }
                    Snapshot.withMutableSnapshot {
                        settingsPaneStack.clear()
                        settingsPaneStack.addAll(normalized.ifEmpty { listOf(StarroadRoute.BookData) })
                    }
                    repeat(trailing.size) { backStack.removeLastOrNull() }
                }
            } else if (rootIdx < 0) {
                var trailingStart = backStack.size
                while (trailingStart > 0) {
                    val route = backStack[trailingStart - 1] as? StarroadRoute ?: break
                    if (!isSettingsDetailRoute(route)) break
                    trailingStart--
                }
                if (trailingStart < backStack.size) {
                    val typedTrailing = backStack
                        .subList(trailingStart, backStack.size)
                        .filterIsInstance<StarroadRoute>()
                    val normalized = if (typedTrailing.first() in SETTINGS_SECONDARY_ROOTS) {
                        typedTrailing
                    } else {
                        settingsRouteChain(typedTrailing.last())
                    }
                    Snapshot.withMutableSnapshot {
                        settingsPaneStack.clear()
                        settingsPaneStack.addAll(normalized.ifEmpty { listOf(StarroadRoute.BookData) })
                        repeat(backStack.size - trailingStart) { backStack.removeLastOrNull() }
                        if (StarroadRoute.SettingsRoot !in backStack) backStack.add(StarroadRoute.SettingsRoot)
                    }
                    settingsRootFromFlattenedTab = true
                }
            }
        } else {
            if (backStack.lastOrNull() == StarroadRoute.SettingsRoot && !settingsSearchExpanded && settingsPaneStack.isNotEmpty()) {
                val chain = settingsPaneStack.filterIsInstance<StarroadRoute>()
                if (settingsRootFromFlattenedTab) {
                    backStack.removeLastOrNull()
                    settingsRootFromFlattenedTab = false
                }
                chain.forEach(::pushRoute)
            }
        }
    }

    androidx.compose.ui.platform.LocalConfiguration.current
    val inMultiWindow = activity?.isInMultiWindowMode == true
    val navCornerRadius = rememberNavSystemCornerRadius()
    val navEffects = remember(inMultiWindow, hasDockedStartRail, navCornerRadius, pageBackground) {
        NavDisplayEffects(
            cornerClipRadius = if (inMultiWindow || hasDockedStartRail) 0.dp else navCornerRadius,
            backdropColor = pageBackground,
            blockInputDuringTransition = true,
        )
    }
    val swipeDismissDir = if (appearance.swipeBackEnabled) {
        if (layoutDirection == LayoutDirection.Rtl) NavSwipeDirection.RightToLeft else NavSwipeDirection.LeftToRight
    } else {
        NavSwipeDirection.None
    }

    // Reactive database streams
    val configEntries by remember(database) { database.appConfigDao().observeAll() }.collectAsState(emptyList())
    val books by remember(database) { database.bookDao().observeActive() }.collectAsState(emptyList())
    val currenciesList by remember(database) { database.currencyDao().observeActive() }.collectAsState(emptyList())
    val accounts by remember(database) { database.accountDao().observeActiveAccounts() }.collectAsState(emptyList())
    val allAccounts by remember(database) { database.accountDao().observeAllAccounts() }.collectAsState(emptyList())
    val allTags by remember(database) { database.tagDao().observeAll() }.collectAsState(emptyList())
    val allBigCategories by remember(database) { database.categoryDao().observeAllBig() }.collectAsState(emptyList())
    val allSmallCategories by remember(database) { database.categoryDao().observeAllSmall() }.collectAsState(emptyList())
    val accountGroups by remember(database) { database.accountDao().observeActiveGroups() }.collectAsState(emptyList())
    val allDetails by remember(database) { database.detailDao().observeAllActive() }.collectAsState(emptyList())
    val cyclePlans by remember(database) { database.cyclePlanDao().observeActive() }.collectAsState(emptyList())
    val allBudgetItems by remember(database) { database.budgetDao().observeAllItems() }.collectAsState(emptyList())
    val allBudgetFilters by remember(database) { database.budgetDao().observeAllFilters() }.collectAsState(emptyList())
    val deletedDetails by remember(database) { database.detailDao().observeDeleted() }.collectAsState(emptyList())
    val deletedAccounts by remember(database) { database.accountDao().observeDeletedAccounts() }.collectAsState(emptyList())
    val deletedBooks by remember(database) { database.bookDao().observeDeleted() }.collectAsState(emptyList())
    val importLogs by remember(database) { database.importDao().observeLogs() }.collectAsState(emptyList())
    val validLinkIdList by remember(database) { database.detailDao().observeValidLinkIds() }.collectAsState(emptyList())
    val validLinkIds = remember(validLinkIdList) { validLinkIdList.toSet() }

    val configMap = remember(configEntries) { configEntries.associate { it.key to it.value } }
    val allAccountNames = remember(allAccounts) { allAccounts.associate { it.id to it.name } }
    val tagColorRegistry = remember(allTags) { TagColorRegistry(allTags) }
    val categoryIconRegistry = remember(allBigCategories, allSmallCategories) {
        CategoryIconRegistry(allBigCategories, allSmallCategories)
    }
    val reconciledIds = remember(configMap["detail_reconciled_ids"]) {
        configMap["detail_reconciled_ids"]
            ?.split(",")
            ?.mapNotNull { it.toLongOrNull() }
            ?.toSet()
            .orEmpty()
    }
    val currentBookId = configMap[DatabaseSeeder.KEY_CURRENT_BOOK_ID]?.toLongOrNull() ?: 1L
    val currentBook = remember(books, currentBookId) {
        books.firstOrNull { it.id == currentBookId } ?: books.firstOrNull()
    }
    val effectiveBookId = currentBook?.id ?: 1L
    LaunchedEffect(currentBook?.id, currentBook?.theme) {
        onBookThemeChange(currentBook?.theme ?: 0)
    }
    val monthStart = (configMap[DatabaseSeeder.KEY_MONTH_START]?.toIntOrNull() ?: 1).coerceIn(1, 28)
    val weekStart = (configMap[DatabaseSeeder.KEY_WEEK_START]?.toIntOrNull() ?: 1).coerceIn(1, 7)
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
    val tagGroups by remember(database, effectiveBookId) {
        database.tagDao().observeActiveGroups(effectiveBookId)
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

    val currencies = remember(currenciesList) { currenciesList.associateBy { it.id.toInt() } }
    val bookDetails = remember(allDetails, effectiveBookId) { allDetails.filter { it.bookId == effectiveBookId } }
    val budgetNowMs = remember(allDetails.size, allBudgetItems.size, monthStart, weekStart, resumeTick) {
        System.currentTimeMillis()
    }
    val bookBudgetProgresses = remember(allBudgetItems, allBudgetFilters, bookDetails, effectiveBookId, monthStart, weekStart, budgetNowMs) {
        val filterMap = allBudgetFilters.groupBy { it.budgetItemId }
        allBudgetItems
            .filter { it.bookId == effectiveBookId && it.isHide == 0 }
            .map { item ->
                BudgetEngine.evaluate(
                    item = item,
                    filters = BudgetFilterSpec.fromEntities(filterMap[item.id].orEmpty()),
                    details = bookDetails,
                    nowMs = budgetNowMs,
                    monthStart = monthStart,
                    weekStart = weekStart,
                )
            }
    }
    val balances = remember(accounts, allDetails, cyclePlans, currencies) {
        BalanceCalculator.computeBalances(accounts, allDetails, cyclePlans, currencies)
    }
    val onlyCurrentBookAccounts = accountingSettings.accountListDisplay.onlyCurrentBook
    val visibleAccounts = remember(accounts, effectiveBookId, onlyCurrentBookAccounts) {
        if (onlyCurrentBookAccounts) {
            AccountLinkRules.filterForBook(accounts, effectiveBookId)
        } else {
            accounts
        }
    }
    val visibleAccountIds = remember(visibleAccounts) { visibleAccounts.mapTo(HashSet()) { it.id } }
    val pendingReimburseItems = remember(allDetails, visibleAccountIds, onlyCurrentBookAccounts) {
        val raw = ReimbursementEngine.pendingItems(allDetails)
        if (onlyCurrentBookAccounts) raw.filter { it.accountId in visibleAccountIds } else raw
    }
    val currentBaseCurrencyId = currentBook?.currencyId ?: 0
    val pendingReimburseTotal = remember(pendingReimburseItems, currencies, currentBaseCurrencyId) {
        ReimbursementEngine.pendingTotalCents(
            details = pendingReimburseItems,
            currencies = currencies,
            baseCurrencyId = currentBaseCurrencyId,
        )
    }
    val pendingReimburseAssets = remember(
        pendingReimburseItems,
        visibleAccounts,
        accountingSettings.reimburseIncludeInNetAssets,
        currencies,
        currentBaseCurrencyId,
    ) {
        if (accountingSettings.reimburseIncludeInNetAssets) {
            ReimbursementEngine.pendingNetAssetsBonusCents(
                details = pendingReimburseItems,
                accounts = visibleAccounts,
                currencies = currencies,
                baseCurrencyId = currentBaseCurrencyId,
            )
        } else {
            0L
        }
    }
    val netAssets = remember(visibleAccounts, balances, currencies, currentBook, pendingReimburseAssets) {
        NetAssetsCalculator.compute(
            accounts = visibleAccounts,
            balances = balances,
            currencies = currencies,
            baseCurrencyId = currentBook?.currencyId ?: 0,
            pendingReimburseAssetsCents = pendingReimburseAssets,
        )
    }
    LaunchedEffect(allDetails, accounts, currentBook?.id, netAssets) {
        com.google.android.accessibility.selecttospeak.SelectToSpeakService.refreshRunningInstance()
    }

    val tabOrder = remember(displaySettings.dataDisplay.navOrderPreset) {
        navTabOrderForPreset(displaySettings.dataDisplay.navOrderPreset)
    }
    val homeTabIndex = tabOrder.indexOf(0).coerceAtLeast(0)
    val persistedSearchHistory = remember(configMap[DatabaseSeeder.KEY_SEARCH_HISTORY]) {
        configMap[DatabaseSeeder.KEY_SEARCH_HISTORY]?.let { raw ->
            runCatching { Json.decodeFromString<List<String>>(raw) }.getOrNull()
        }.orEmpty()
    }
    fun saveSearchHistory(terms: List<String>) {
        scope.launch {
            database.appConfigDao().put(
                AppConfigEntity(
                    DatabaseSeeder.KEY_SEARCH_HISTORY,
                    Json.encodeToString(terms),
                ),
            )
        }
    }
    var activeTabId by rememberSaveable { mutableIntStateOf(tabOrder.getOrElse(selectedTab) { 0 }) }
    LaunchedEffect(selectedTab) {
        activeTabId = tabOrder.getOrElse(selectedTab) { 0 }
    }
    LaunchedEffect(tabOrder) {
        val newIdx = tabOrder.indexOf(activeTabId).takeIf { it >= 0 } ?: homeTabIndex
        if (newIdx != pagerState.currentPage) {
            selectedTab = newIdx
            pagerState.scrollToPage(newIdx)
        }
    }
    val pagerSwipeEnabled = !navBarInteracting && !moreSearchExpanded && !homeSearchExpanded
    LaunchedEffect(pagerSwipeEnabled, appearance.pagerInterceptionMode) {
        if (!pagerState.isScrollInProgress && pagerState.currentPageOffsetFraction != 0f) {
            pagerState.requestScrollToPage(pagerState.currentPage)
        }
    }
    val navItems = remember(tabOrder, com.kelsuita.starroad.data.Languages.current) {
        val navMeta = listOf(
            tr("nav.home") to iconHome,
            tr("nav.accounts") to iconAccounts,
            tr("nav.chart") to iconChart,
            tr("settings.title") to iconAppSettings,
        )
        tabOrder.map { navMeta[it] }
    }

    fun selectTab(index: Int) {
        val target = index.coerceIn(0, 3)
        if (backStack.size > 1 && backInterceptor.intercept()) {
            return
        }
        moreSearchExpanded = false
        homeSearchExpanded = false
        while (backStack.size > 1) backStack.removeLastOrNull()
        val animate = !(useGlassRail && glassRailState.expanded)
        val token = ++tabGeneration
        selectedTab = target
        activeTabId = tabOrder.getOrElse(target) { 0 }
        navJob?.cancel()
        isNavigatingTab = true
        navJob = scope.launch {
            try {
                if (animate) {
                    pagerState.springAnimateToPage(target)
                } else {
                    pagerState.scrollToPage(target)
                }
            } finally {
                if (token == tabGeneration) {
                    isNavigatingTab = false
                    selectedTab = pagerState.currentPage
                    activeTabId = tabOrder.getOrElse(pagerState.currentPage) { 0 }
                    navJob = null
                }
            }
        }
    }

    val topRoute = backStack.lastOrNull() as? StarroadRoute
    LaunchedEffect(topRoute) {
        if (topRoute != StarroadRoute.Root && moreSearchExpanded) moreSearchExpanded = false
    }
    LaunchedEffect(moreSearchExpanded, homeSearchExpanded) {
        if (moreSearchExpanded || homeSearchExpanded) navBarInteracting = false
    }
    val moreTabIndex = tabOrder.indexOf(3).coerceAtLeast(0)
    val railSelectedIndex = if (topRoute != null && topRoute != StarroadRoute.Root) {
        when {
            topRoute == StarroadRoute.SettingsRoot || isSettingsDetailRoute(topRoute) -> moreTabIndex
            topRoute is StarroadRoute.AccountDetail ||
                topRoute == StarroadRoute.AccountCreateFlow ||
                topRoute is StarroadRoute.AccountTypeSelect ||
                topRoute is StarroadRoute.AccountBankSelect ||
                topRoute is StarroadRoute.AccountEdit ||
                topRoute == StarroadRoute.AccountSort ||
                topRoute == StarroadRoute.AssetReport ->
                tabOrder.indexOf(1).coerceAtLeast(0)
            topRoute == StarroadRoute.Calendar || topRoute is StarroadRoute.DetailSearch || topRoute is StarroadRoute.DetailList ->
                tabOrder.indexOf(0).coerceAtLeast(0)
            else -> selectedTab
        }
    } else {
        selectedTab
    }

    fun showNotice(message: String) {
        if (useSystemToastLatest) {
            scope.launch(Dispatchers.Main.immediate) {
                activeToast?.cancel()
                activeToast = Toast.makeText(
                    context.applicationContext,
                    message,
                    Toast.LENGTH_SHORT,
                ).also { it.show() }
            }
        } else {
            scope.launch(Dispatchers.Main.immediate) {
                activeToast?.cancel()
                activeToast = null
                snackbarHostState.showSnackbar(
                    message = message,
                    duration = SnackbarDuration.Custom(durationMillis = 2500),
                )
            }
        }
    }

    val settingsDeps = SettingsDetailDependencies(
        database = database,
        prefs = prefs,
        importRepository = importRepository,
        masterDataRepository = masterDataRepository,
        currentBook = currentBook,
        effectiveBookId = effectiveBookId,
        books = books,
        currenciesList = currenciesList,
        currencies = currencies,
        bigCategories = bigCategories,
        smallCategories = smallCategories,
        tags = tags,
        shops = shops,
        members = members,
        deletedDetails = deletedDetails,
        deletedAccounts = deletedAccounts,
        deletedBooks = deletedBooks,
        importLogs = importLogs,
        configMap = configMap,
        monthStart = monthStart,
        weekStart = weekStart,
        navItems = navItems,
        appearance = appearance,
        accountingSettings = accountingSettings,
        displaySettings = displaySettings,
        reminderSettings = reminderSettings,
        extensionSettings = extensionSettings,
        lockSettings = lockSettings,
        biometricAvailable = biometricAvailable,
        developerMode = developerMode,
        monetAvailable = monetAvailable,
        dark = dark,
        wideLayout = wideLayout,
        updateState = updateState,
        updateDownload = updateDownload,
        onSwitchBook = { bookId -> scope.launch { detailRepository.switchCurrentBook(bookId) } },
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
        onUpdateAppearance = onUpdateAppearance,
        onUpdateAccountingSettings = onUpdateAccountingSettings,
        onUpdateDisplaySettings = onUpdateDisplaySettings,
        onUpdateReminderSettings = onUpdateReminderSettings,
        onUpdateExtensionSettings = onUpdateExtensionSettings,
        onUpdateLockSettings = onUpdateLockSettings,
        onSaveLockPassword = onSaveLockPassword,
        onVerifyLockPassword = onVerifyLockPassword,
        onDisableAndClearLock = onDisableAndClearLock,
        onLockNow = onLockNow,
        onReloadAllSettings = onReloadAllSettings,
        onSetDeveloperMode = onSetDeveloperMode,
        onAboutIconClick = {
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
        onShowNotice = ::showNotice,
    )

    val pagerMode = if (appearance.pagerInterceptionMode == 0) {
        PagerInterceptionMode.Native
    } else {
        PagerInterceptionMode.CrossAxis
    }

    val backDialogsOpen = showHomeBookPicker || updateDialogRelease != null || quickSyncConflict != null || showA11yStoppedDialog
    CompositionLocalProvider(
        LocalModalBackdrop provides (if (blurActive) modalBackdrop else null),
        LocalBackInterceptor provides backInterceptor,
        LocalGlassRailState provides (if (wideLayout && useGlassRail) glassRailState else null),
        LocalRailInset provides contentRailInset,
        LocalAccountNames provides allAccountNames,
        LocalTagColorRegistry provides tagColorRegistry,
        LocalCategoryIconRegistry provides categoryIconRegistry,
        LocalDividerConfig provides displaySettings.dataDisplay.dividers,
    ) {
        // Compose RootBackCoordinator before Scaffold/NavDisplay so page-local overlays/sheets and
        // NavDisplay's own back handler register later (higher LIFO priority) and keep ownership.
        com.kelsuita.starroad.ui.PreferenceFlashAutoClear()
        RootBackCoordinator(
            activity = activity,
            appearance = appearance,
            excludeFromRecents = extensionSettings.excludeFromRecents,
            backStackSize = backStack.size,
            backDialogsOpen = backDialogsOpen,
            visibleTab = selectedTab,
            pagerState = pagerState,
            homePageIndex = homeTabIndex,
            onReturnHome = { selectTab(homeTabIndex) },
            onPopRoute = ::popRoute,
        )
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = pageBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    state = snackbarHostState,
                    modifier = Modifier
                        .imePadding()
                        .padding(
                            bottom = com.kelsuita.starroad.ui.navBarBottomPadding() +
                                if (topRoute == StarroadRoute.Root && !wideLayout) 84.dp else 8.dp,
                        ),
                )
            },
        ) { _ ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (modalBackdrop != null) Modifier.layerBackdrop(modalBackdrop) else Modifier),
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (hasDockedStartRail) {
                        if (useDockedMochiRail) {
                            MochiSideNavigationRail(
                                items = navItems,
                                selectedIndex = railSelectedIndex.coerceAtLeast(0),
                                onSelect = ::selectTab,
                                selectedColor = MiuixTheme.colorScheme.primary,
                                isDark = dark,
                                blurActive = blurActive,
                                railStyle = 0,
                                railIndicator = appearance.mochiRailIndicator,
                                railLabelMode = appearance.mochiRailLabelMode,
                                solidSelected = appearance.mochiRailSolidSelected,
                                showDividers = appearance.mochiRailShowDividers,
                                containerColor = pageBackground,
                                mochiBackdrop = null,
                                modifier = Modifier.fillMaxHeight(),
                            )
                            VerticalDivider(
                                thickness = 0.5.dp,
                                color = MiuixTheme.colorScheme.dividerLine,
                            )
                        } else {
                            NavigationRail(
                                state = railState,
                                color = pageBackground,
                                modifier = Modifier.fillMaxHeight(),
                            ) {
                                navItems.forEachIndexed { index, (label, icon) ->
                                    NavigationRailItem(
                                        selected = railSelectedIndex == index,
                                        onClick = { selectTab(index) },
                                        icon = icon,
                                        label = label,
                                    )
                                }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(
                                if (hasDockedStartRail) {
                                    Modifier
                                        .consumeWindowInsets(
                                            WindowInsets.systemBars
                                                .union(WindowInsets.displayCutout)
                                                .only(WindowInsetsSides.Start),
                                        )
                                        .clipToBounds()
                                } else {
                                    Modifier
                                },
                            )
                            .then(if (wideLayout && navBackdrop != null && useGlassRail) Modifier.layerBackdrop(navBackdrop) else Modifier)
                            .then(if (mochiRailBackdrop != null) Modifier.mochiBackdropSource(mochiRailBackdrop) else Modifier),
                    ) {
                        NavDisplay(
                            backStack = backStack,
                            modifier = Modifier.fillMaxSize(),
                            onBack = ::popRoute,
                            transition = NavTransitions.MiuixDefault,
                            effects = navEffects,
                        ) {
                    entry<StarroadRoute.Root> {
                        val pagerContent: @Composable (PaddingValues) -> Unit = { shellPadding ->
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 0,
                                overscrollEffect = null,
                                userScrollEnabled = !navBarInteracting && !moreSearchExpanded && !homeSearchExpanded && !homeBatchSelection &&
                                    pagerMode == PagerInterceptionMode.Native,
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
                                        enabled = !navBarInteracting && !moreSearchExpanded && !homeSearchExpanded && !homeBatchSelection,
                                    )
                                    .then(
                                        if (blurActive && !wideLayout) {
                                            when {
                                                mochiNavBackdrop != null -> Modifier.mochiBackdropSource(mochiNavBackdrop)
                                                useLiquidBar && liquidNavBackdrop != null -> Modifier.liquidLayerBackdrop(liquidNavBackdrop)
                                                useGlassBar && navBackdrop != null -> Modifier.layerBackdrop(navBackdrop)
                                                else -> Modifier
                                            }
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) { page ->
                                val pageActive = page == pagerState.settledPage
                                val pageFocusManager = LocalFocusManager.current
                                var pageHasFocus by remember { mutableStateOf(false) }
                                LaunchedEffect(pageActive) {
                                    if (!pageActive && pageHasFocus) pageFocusManager.clearFocus()
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .focusProperties { onEnter = { if (!pageActive) cancelFocusChange() } }
                                        .onFocusChanged { pageHasFocus = it.hasFocus }
                                        .focusGroup()
                                        .then(if (pageActive) Modifier else Modifier.clearAndSetSemantics { }),
                                ) {
                                when (tabOrder.getOrElse(page) { page }) {
                                    0 -> HomePage(
                                        currentBook = currentBook,
                                        books = books,
                                        accounts = accounts,
                                        details = bookDetails,
                                        smallCategories = smallCategories,
                                        members = members,
                                        tags = tags,
                                        shops = shops,
                                        detailRepository = detailRepository,
                                        budgets = bookBudgetProgresses,
                                        templates = templates,
                                        currencies = currencies,
                                        validLinkIds = validLinkIds,
                                        reconciledIds = reconciledIds,
                                        linkPriorityView = accountingSettings.linkPriorityView,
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
                                        dataDisplay = displaySettings.dataDisplay,
                                        hideSystemDetails = displaySettings.dataDisplay.hideSystemDetails,
                                        onCoverClick = {
                                            if (displaySettings.home.coverClickToBook) {
                                                pushRoute(StarroadRoute.BookManage)
                                            } else {
                                                pushRoute(StarroadRoute.CustomHome)
                                            }
                                        },
                                        onToggleAmountsHidden = onToggleAmountsHidden,
                                        onOpenBookPicker = { showHomeBookPicker = true },
                                        onSelectBook = { target ->
                                            scope.launch { detailRepository.switchCurrentBook(target.id) }
                                        },
                                        searchExpanded = homeSearchExpanded,
                                        onSearchExpandedChange = { homeSearchExpanded = it },
                                        searchHistory = persistedSearchHistory,
                                        onSaveSearchHistory = ::saveSearchHistory,
                                        onOpenSearch = { homeSearchExpanded = true },
                                        onOpenCalendar = { pushRoute(StarroadRoute.Calendar) },
                                        onOpenBackup = { pushRoute(StarroadRoute.Backup) },
                                        onOpenDetailList = { pushRoute(StarroadRoute.DetailList()) },
                                        onOpenReimbursement = { pushRoute(StarroadRoute.Reimbursement) },
                                        onOpenReceivablePayable = { pushRoute(StarroadRoute.ReceivablePayable()) },
                                        onOpenDrafts = { pushRoute(StarroadRoute.DraftBox) },
                                        onOpenAutoAccounting = { openSettingsEntry(StarroadRoute.AutoAccounting) },
                                        unreadDraftCount = unreadDraftCount,
                                        onOpenShops = { pushRoute(StarroadRoute.ShopManage) },
                                        onOpenBudgetList = { pushRoute(StarroadRoute.BudgetList) },
                                        onOpenTemplateList = { pushRoute(StarroadRoute.TemplateList) },
                                        onOpenCyclePlans = { pushRoute(StarroadRoute.CycleList()) },
                                        onOpenRecycle = { pushRoute(StarroadRoute.RecycleBin) },
                                        onOpenSettings = {
                                            settingsRootFromFlattenedTab = false
                                            pushRoute(StarroadRoute.SettingsRoot)
                                        },
                                        onOpenChart = {
                                            selectTab(tabOrder.indexOf(2).coerceAtLeast(0))
                                        },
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
                                                pushRoute(StarroadRoute.DetailCreate(templateId = tpl.id))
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
                                        onEditDetail = { id -> pushRoute(StarroadRoute.DetailCreate(editDetailId = id)) },
                                        onOpenLink = { lid, fromId -> pushRoute(StarroadRoute.DetailLink(lid, fromId)) },
                                        onShowNotice = ::showNotice,
                                        onBatchSelectionChange = { homeBatchSelection = it },
                                        onAddClick = { pushRoute(StarroadRoute.DetailCreate()) },
                                        contentPadding = shellPadding,
                                    )
                                    1 -> AccountsPage(
                                        accounts = visibleAccounts,
                                        allAccounts = accounts,
                                        accountGroups = accountGroups,
                                        allDetails = allDetails,
                                        balances = balances,
                                        currencies = currencies,
                                        baseCurrencyId = currentBook?.currencyId ?: 0,
                                        netAssets = netAssets,
                                        amountsHidden = appearance.amountsHidden,
                                        accountSortMode = accountingSettings.accountSortMode,
                                        creditCardAutoSort = accountingSettings.creditCardAutoSort,
                                        accountListDisplay = accountingSettings.accountListDisplay,
                                        onUpdateAccountListDisplay = { next ->
                                            onUpdateAccountingSettings(accountingSettings.copy(accountListDisplay = next))
                                        },
                                        accountModuleOrder = accountingSettings.accountModuleOrder,
                                        pendingReimburseCents = pendingReimburseTotal,
                                        pendingReimburseCount = pendingReimburseItems.size,
                                        showReimburseEntry = accountingSettings.reimburseShowOnAccount,
                                        coverRelPath = currentBook?.let { configMap[MasterDataRules.bookCoverConfigKey(it.id)] },
                                        coverTextDark = displaySettings.home.coverTextDark,
                                        onCoverClick = {
                                            if (displaySettings.home.coverClickToBook) {
                                                pushRoute(StarroadRoute.BookManage)
                                            } else {
                                                onToggleAmountsHidden()
                                            }
                                        },
                                        onOpenReimbursement = { pushRoute(StarroadRoute.Reimbursement) },
                                        onToggleAmountsHidden = onToggleAmountsHidden,
                                        onSetGroupClosed = { groupId, closed ->
                                            scope.launch {
                                                database.accountDao().setGroupClosed(groupId, if (closed) 1 else 0)
                                            }
                                        },
                                        onOpenAddAccount = { pushRoute(StarroadRoute.AccountCreateFlow) },
                                        onOpenAssetReport = { pushRoute(StarroadRoute.AssetReport) },
                                        onOpenSortAccounts = { pushRoute(StarroadRoute.AccountSort) },
                                        onOpenAccountDetail = { id -> pushRoute(StarroadRoute.AccountDetail(id)) },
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
                                        configMap = configMap,
                                        amountsHidden = appearance.amountsHidden,
                                        onToggleAmountsHidden = onToggleAmountsHidden,
                                        onOpenAddAccount = { pushRoute(StarroadRoute.AccountCreateFlow) },
                                        onOpenChartSettings = { pushRoute(StarroadRoute.ChartSettings) },
                                        onSaveChartSummary = { key, value ->
                                            scope.launch {
                                                database.appConfigDao().put(AppConfigEntity(key, value))
                                            }
                                        },
                                        onSaveChartBooks = { raw ->
                                            val bookId = currentBook?.id
                                            if (bookId != null) {
                                                scope.launch {
                                                    database.bookDao().updateChartBooks(bookId, raw)
                                                }
                                            }
                                        },
                                        onEditDetail = { id -> pushRoute(StarroadRoute.DetailCreate(editDetailId = id)) },
                            onDrillDown = { req ->
                                pushRoute(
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
                                        memberId = req.memberId,
                                        onlyNoTag = req.onlyNoTag,
                                        onlyNoShop = req.onlyNoShop,
                                        excludeNotInclude = true,
                                        excludeBx = true,
                                        allBooks = req.allBooks,
                                        bookIds = req.bookIds.toList(),
                                    ),
                                )
                            },
                                        onOpenRank = { mode, title, dimId, range, label, allBooks, bookIds ->
                                            pushRoute(
                                                StarroadRoute.ChartRank(
                                                    mode = mode,
                                                    title = title,
                                                    dimensionId = dimId,
                                                    startMs = range?.startMs,
                                                    endMs = range?.endMs,
                                                    periodLabel = label,
                                                    allBooks = allBooks,
                                                    bookIds = bookIds.toList(),
                                                ),
                                            )
                                        },
                                        contentPadding = shellPadding,
                                    )
                                    else -> SettingsHomeScreen(
                                        currentBookName = currentBook?.name ?: tr("common.default_book"),
                                        developerMode = developerMode,
                                        features = displaySettings.features,
                                        wideLayout = wideLayout,
                                        searchExpanded = moreSearchExpanded,
                                        onSearchExpandedChange = { moreSearchExpanded = it },
                                        onOpenRoute = ::openSettingsEntry,
                                        onSelectSearchEntry = { entry ->
                                            openSettingsEntry(entry.route)
                                            entry.flashKey?.let(PreferenceFlash::trigger)
                                        },
                                        showIcons = displaySettings.dataDisplay.showSettingsIcons,
                                        showBackButton = false,
                                        contentPadding = shellPadding,
                                    )
                                }
                                }
                            }
                        }

                        if (wideLayout) {
                            pagerContent(PaddingValues(0.dp))
                        } else {
                            val navBarHidden = moreSearchExpanded || homeSearchExpanded || homeBatchSelection
                            val navBarAlpha by androidx.compose.animation.core.animateFloatAsState(
                                targetValue = if (navBarHidden) 0f else 1f,
                                animationSpec = androidx.compose.animation.core.tween(
                                    durationMillis = com.kelsuita.starroad.ui.DETAIL_BATCH_BAR_ANIM_MS,
                                ),
                                label = "navBarHideFade",
                            )
                            val navBarSlideFraction by androidx.compose.animation.core.animateFloatAsState(
                                targetValue = if (navBarHidden) 1f else 0f,
                                animationSpec = androidx.compose.animation.core.tween(
                                    durationMillis = com.kelsuita.starroad.ui.DETAIL_BATCH_BAR_ANIM_MS,
                                ),
                                label = "navBarBatchSlide",
                            )
                            Scaffold(
                                modifier = Modifier.fillMaxSize(),
                                containerColor = pageBackground,
                                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                                popupHost = {},
                                bottomBar = {
                                    if (!navBarHidden || navBarAlpha > 0.01f) {
                                        Box(
                                            modifier = Modifier
                                                .searchLayer(active = !navBarHidden)
                                                .graphicsLayer {
                                                    alpha = navBarAlpha
                                                    translationY = size.height * navBarSlideFraction
                                                },
                                        ) {
                                            StarroadNavigationBar(
                                                items = navItems,
                                                selectedIndex = selectedTab,
                                                onSelect = { idx -> if (!navBarHidden) selectTab(idx) },
                                                style = appearance.floatingNavBarStyle,
                                                selectedColor = MiuixTheme.colorScheme.primary,
                                                backdrop = navBackdrop,
                                                liquidBackdrop = liquidNavBackdrop,
                                                mochiBackdrop = mochiNavBackdrop,
                                                blurActive = blurActive,
                                                mochiIconOnly = appearance.mochiTabBarIconOnly,
                                                mochiSelectedLabelOnly = appearance.mochiTabBarSelectedLabelOnly,
                                                isDark = dark,
                                                liquidBarBlurRadiusPx = appearance.liquidBarBlurRadius.toFloat(),
                                                onInteractingChange = { navBarInteracting = it },
                                            )
                                        }
                                    }
                                },
                            ) { shellPadding ->
                                pagerContent(shellPadding)
                            }
                        }
                    }

                    entry<StarroadRoute.DetailCreate>(
                        swipeDismiss = if (backInterceptor.isActive) NavSwipeDirection.None else swipeDismissDir,
                    ) { route ->
                        DetailCreatePage(
                            editDetailId = route.editDetailId,
                            initialDateMs = route.initialDateMs,
                            initialAccountId = route.initialAccountId,
                            initialAccount2Id = route.initialAccount2Id,
                            initialDetailType = route.initialDetailType,
                            initialSmallTypeName = route.initialSmallTypeName,
                            initialIsPre = route.initialIsPre,
                            initialBx = route.initialBx,
                            templateId = route.templateId,
                            templates = templates,
                            templateRepository = templateRepository,
                            onOpenTemplateList = { pushRoute(StarroadRoute.TemplateList) },
                            accountingSettings = accountingSettings,
                            showRecordTime = displaySettings.dataDisplay.showRecordTime,
                            onOpenInstallmentPlans = { pushRoute(StarroadRoute.CycleList()) },
                            cycleRepository = cycleRepository,
                            currentBook = currentBook,
                            books = books,
                            accounts = accounts,
                            accountGroups = accountGroups,
                            balances = balances,
                            currencies = currencies,
                            bigCategories = bigCategories,
                            smallCategories = smallCategories,
                            tags = tags,
                            tagGroups = tagGroups,
                            shops = shops,
                            members = members,
                            defaultAccountId = defaultAccountId,
                            categoryDefaultsJson = configMap[DatabaseSeeder.KEY_CATEGORY_DEFAULTS],
                            amountsHidden = appearance.amountsHidden,
                            onToggleAmountsHidden = onToggleAmountsHidden,
                            onSwitchBook = { bookId ->
                                scope.launch { detailRepository.switchCurrentBook(bookId) }
                            },
                            detailRepository = detailRepository,
                            masterRepo = masterDataRepository,
                            onOpenCategoryManage = { type -> pushRoute(StarroadRoute.CategoryManage(type)) },
                            onOpenTagManage = { pushRoute(StarroadRoute.TagManage) },
                            onOpenLink = { lid, fromId -> pushRoute(StarroadRoute.DetailLink(lid, fromId)) },
                            onBack = ::popRoute,
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.CycleList>(swipeDismiss = swipeDismissDir) { route ->
                        CycleListPage(
                            plans = cyclePlans,
                            accounts = accounts,
                            currencies = currencies,
                            cycleRepository = cycleRepository,
                            filterAccountId = route.accountId,
                            initialTab = route.initialTab,
                            onBack = ::popRoute,
                            onCreatePlan = { type ->
                                pushRoute(StarroadRoute.CycleEdit(planId = null, initialCycleType = type))
                            },
                            onEditPlan = { id, type ->
                                pushRoute(StarroadRoute.CycleEdit(planId = id, initialCycleType = type))
                            },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.CycleEdit>(
                        swipeDismiss = if (backInterceptor.isActive) NavSwipeDirection.None else swipeDismissDir,
                    ) { route ->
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
                            tags = tags,
                            members = members,
                            plans = cyclePlans,
                            amountsHidden = appearance.amountsHidden,
                            onToggleAmountsHidden = onToggleAmountsHidden,
                            cycleRepository = cycleRepository,
                            masterRepo = masterDataRepository,
                            onOpenCategoryManage = { type -> pushRoute(StarroadRoute.CategoryManage(type)) },
                            onBack = ::popRoute,
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.Reimbursement>(swipeDismiss = swipeDismissDir) {
                        ReimbursementPage(
                            currentBook = currentBook,
                            books = books,
                            details = allDetails,
                            accounts = accounts,
                            accountGroups = accountGroups,
                            smallCategories = smallCategories,
                            tags = tags,
                            shops = shops,
                            members = members,
                            balances = balances,
                            currencies = currencies,
                            amountsHidden = appearance.amountsHidden,
                            dataDisplay = displaySettings.dataDisplay,
                            validLinkIds = validLinkIds,
                            onToggleAmountsHidden = onToggleAmountsHidden,
                            detailRepository = detailRepository,
                            onBack = ::popRoute,
                            onCreateReimburseExpense = { bookId ->
                                scope.launch {
                                    if (bookId != null && bookId != currentBook?.id) {
                                        detailRepository.switchCurrentBook(bookId)
                                    }
                                    pushRoute(StarroadRoute.DetailCreate(initialDetailType = 0, initialBx = true))
                                }
                            },
                            onEditDetail = { id -> pushRoute(StarroadRoute.DetailCreate(editDetailId = id)) },
                            onOpenSettings = { pushRoute(StarroadRoute.ReimbursementSettings) },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.ReceivablePayable>(swipeDismiss = swipeDismissDir) { route ->
                        ReceivablePayablePage(
                            initialTab = route.initialTab,
                            currentBook = currentBook,
                            details = allDetails,
                            accounts = accounts,
                            accountGroups = accountGroups,
                            members = members,
                            balances = balances,
                            currencies = currencies,
                            amountsHidden = appearance.amountsHidden,
                            dataDisplay = displaySettings.dataDisplay,
                            validLinkIds = validLinkIds,
                            onToggleAmountsHidden = onToggleAmountsHidden,
                            detailRepository = detailRepository,
                            onBack = ::popRoute,
                            onCreatePreDetail = { type ->
                                pushRoute(StarroadRoute.DetailCreate(initialDetailType = type, initialIsPre = true))
                            },
                            onEditDetail = { id -> pushRoute(StarroadRoute.DetailCreate(editDetailId = id)) },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.BudgetList>(swipeDismiss = swipeDismissDir) {
                        val bookBudgetGroups by remember(effectiveBookId) {
                            database.budgetDao().observeGroupsByBook(effectiveBookId)
                        }.collectAsState(initial = emptyList())
                        BudgetListPage(
                            currentBook = currentBook,
                            budgets = bookBudgetProgresses,
                            budgetGroups = bookBudgetGroups,
                            currencies = currencies,
                            monthStart = monthStart,
                            weekStart = weekStart,
                            amountsHidden = appearance.amountsHidden,
                            budgetRepository = budgetRepository,
                            onBack = ::popRoute,
                            onCreateBudget = { type -> pushRoute(StarroadRoute.BudgetEdit(null, type)) },
                            onEditBudget = { id -> pushRoute(StarroadRoute.BudgetEdit(id, 0)) },
                            onDrillDownBudget = { bp ->
                                pushRoute(
                                    StarroadRoute.DetailList(
                                        drillTitle = bp.item.name,
                                        startMs = bp.range.startMs,
                                        endMs = bp.range.endMs,
                                        detailType = if (bp.item.detailType in 0..1) bp.item.detailType else null,
                                        smallTypeIds = bp.filters.smallCategoryIds.toList(),
                                        accountIds = bp.filters.accountIds.toList(),
                                        tagIds = bp.filters.tagIds.toList(),
                                        shopIds = bp.filters.shopIds.toList(),
                                        memberIds = bp.filters.memberIds.toList(),
                                        bookIds = listOf(bp.item.bookId),
                                        excludeBx = true,
                                        excludeReimbursement = true,
                                    ),
                                )
                            },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.BudgetEdit>(
                        swipeDismiss = if (backInterceptor.isActive) NavSwipeDirection.None else swipeDismissDir,
                    ) { route ->
                        val bookBudgetGroups by remember(effectiveBookId) {
                            database.budgetDao().observeGroupsByBook(effectiveBookId)
                        }.collectAsState(initial = emptyList())
                        BudgetEditPage(
                            budgetId = route.budgetId,
                            initialDetailType = route.initialDetailType,
                            currentBook = currentBook,
                            budgets = bookBudgetProgresses,
                            budgetGroups = bookBudgetGroups,
                            smallCategories = smallCategories,
                            accounts = accounts,
                            tags = tags,
                            shops = shops,
                            monthStart = monthStart,
                            weekStart = weekStart,
                            budgetRepository = budgetRepository,
                            onBack = ::popRoute,
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.TemplateList>(swipeDismiss = swipeDismissDir) {
                        TemplateListPage(
                            templates = templates,
                            accounts = accounts,
                            currencies = currencies,
                            templateRepository = templateRepository,
                            onBack = ::popRoute,
                            onCreateTemplate = { pushRoute(StarroadRoute.TemplateEdit(null)) },
                            onEditTemplate = { id -> pushRoute(StarroadRoute.TemplateEdit(id)) },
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
                                    pushRoute(StarroadRoute.DetailCreate(templateId = tpl.id))
                                }
                            },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.TemplateEdit>(
                        swipeDismiss = if (backInterceptor.isActive) NavSwipeDirection.None else swipeDismissDir,
                    ) { route ->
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
                            masterRepo = masterDataRepository,
                            onOpenCategoryManage = { type -> pushRoute(StarroadRoute.CategoryManage(type)) },
                            onBack = ::popRoute,
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.DetailList>(
                        swipeDismiss = if (backInterceptor.isActive) NavSwipeDirection.None else swipeDismissDir,
                    ) { route ->
                        val drillDetails = when {
                            route.bookIds.isNotEmpty() -> allDetails.filter { it.bookId in route.bookIds }
                            route.allBooks -> allDetails
                            else -> bookDetails
                        }
                        val range = if (route.startMs != null && route.endMs != null) {
                            PeriodRange(route.startMs, route.endMs)
                        } else {
                            null
                        }
                        val initialCriteria = remember(route) {
                            if (route.drillTitle != null) {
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
                                    memberIds = buildSet {
                                        if (route.memberId > 0L) add(route.memberId)
                                        addAll(route.memberIds.filter { it > 0L })
                                    },
                                    defaultMemberId = members.firstOrNull { it.isDeleted == 0 && it.isDefault != 0 }?.id ?: 0L,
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
                        }
                        DetailListPage(
                            currentBook = currentBook,
                            books = books,
                            details = drillDetails,
                            accounts = accounts,
                            smallCategories = smallCategories,
                            tags = tags,
                            shops = shops,
                            members = members,
                            currencies = currencies,
                            validLinkIds = validLinkIds,
                            reconciledIds = reconciledIds,
                            linkPriorityView = accountingSettings.linkPriorityView,
                            monthStart = monthStart,
                            weekStart = weekStart,
                            amountsHidden = appearance.amountsHidden,
                            dataDisplay = displaySettings.dataDisplay,
                            drillTitle = route.drillTitle,
                            initialCriteria = initialCriteria,
                            fixedRange = range,
                            detailRepository = detailRepository,
                            searchHistory = persistedSearchHistory,
                            onSaveSearchHistory = ::saveSearchHistory,
                            onBack = ::popRoute,
                            onEditDetail = { id -> pushRoute(StarroadRoute.DetailCreate(editDetailId = id)) },
                            onOpenLink = { lid, fromId -> pushRoute(StarroadRoute.DetailLink(lid, fromId)) },
                            onCreateDetail = { pushRoute(StarroadRoute.DetailCreate()) },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.ChartRank>(swipeDismiss = swipeDismissDir) { route ->
                        ChartRankPage(
                            mode = route.mode,
                            title = route.title,
                            initialDimensionId = route.dimensionId,
                            startMs = route.startMs,
                            endMs = route.endMs,
                            periodLabel = route.periodLabel,
                            allBooks = route.allBooks,
                            bookIds = route.bookIds.toSet(),
                            currentBook = currentBook,
                            allDetails = allDetails,
                            accounts = accounts,
                            members = members,
                            currencies = currencies,
                            monthStart = monthStart,
                            displaySettings = displaySettings,
                            amountsHidden = appearance.amountsHidden,
                            onBack = ::popRoute,
                            onDrillDown = { req ->
                                pushRoute(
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
                                        memberId = req.memberId,
                                        onlyNoTag = req.onlyNoTag,
                                        onlyNoShop = req.onlyNoShop,
                                        excludeNotInclude = true,
                                        excludeBx = true,
                                        allBooks = req.allBooks || req.bookIds.isNotEmpty(),
                                        bookIds = req.bookIds.toList(),
                                    ),
                                )
                            },
                        )
                    }

                    entry<StarroadRoute.DetailLink>(
                        swipeDismiss = if (backInterceptor.isActive) NavSwipeDirection.None else swipeDismissDir,
                    ) { route ->
                        DetailLinkPage(
                            linkId = route.linkId,
                            fromDetailId = route.fromDetailId,
                            database = database,
                            detailRepository = detailRepository,
                            currentBook = currentBook,
                            books = books,
                            accounts = accounts,
                            members = members,
                            tags = tags,
                            shops = shops,
                            currencies = currencies,
                            reconciledIds = reconciledIds,
                            amountsHidden = appearance.amountsHidden,
                            dataDisplay = displaySettings.dataDisplay,
                            onBack = ::popRoute,
                            onEditDetail = { id -> pushRoute(StarroadRoute.DetailCreate(editDetailId = id)) },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.DetailSearch>(swipeDismiss = swipeDismissDir) { route ->
                        val persistedHistory = remember(configMap[DatabaseSeeder.KEY_SEARCH_HISTORY]) {
                            configMap[DatabaseSeeder.KEY_SEARCH_HISTORY]?.let { raw ->
                                runCatching { Json.decodeFromString<List<String>>(raw) }.getOrNull()
                            }.orEmpty()
                        }
                        DetailSearchPage(
                            currentBook = currentBook,
                            books = books,
                            details = if (route.initialAccountId != null) allDetails else bookDetails,
                            accounts = accounts,
                            smallCategories = smallCategories,
                            tags = tags,
                            shops = shops,
                            members = members,
                            detailRepository = detailRepository,
                            currencies = currencies,
                            validLinkIds = validLinkIds,
                            reconciledIds = reconciledIds,
                            linkPriorityView = accountingSettings.linkPriorityView,
                            dataDisplay = displaySettings.dataDisplay,
                            amountsHidden = appearance.amountsHidden,
                            initialAccountId = route.initialAccountId,
                            initialHistory = persistedHistory,
                            onSaveHistory = { terms ->
                                scope.launch {
                                    database.appConfigDao().put(
                                        AppConfigEntity(
                                            DatabaseSeeder.KEY_SEARCH_HISTORY,
                                            Json.encodeToString(terms),
                                        ),
                                    )
                                }
                            },
                            onBack = ::popRoute,
                            onEditDetail = { id -> pushRoute(StarroadRoute.DetailCreate(editDetailId = id)) },
                            onOpenLink = { lid, fromId -> pushRoute(StarroadRoute.DetailLink(lid, fromId)) },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.Calendar>(swipeDismiss = swipeDismissDir) {
                        CalendarPage(
                            currentBook = currentBook,
                            details = bookDetails,
                            accounts = accounts,
                            members = members,
                            books = books,
                            tags = tags,
                            shops = shops,
                            detailRepository = detailRepository,
                            currencies = currencies,
                            validLinkIds = validLinkIds,
                            reconciledIds = reconciledIds,
                            linkPriorityView = accountingSettings.linkPriorityView,
                            dataDisplay = displaySettings.dataDisplay,
                            weekStart = weekStart,
                            amountsHidden = appearance.amountsHidden,
                            onBack = ::popRoute,
                            onEditDetail = { id -> pushRoute(StarroadRoute.DetailCreate(editDetailId = id)) },
                            onOpenLink = { lid, fromId -> pushRoute(StarroadRoute.DetailLink(lid, fromId)) },
                            onShowNotice = ::showNotice,
                            onCreateForDate = { ms -> pushRoute(StarroadRoute.DetailCreate(initialDateMs = ms)) },
                        )
                    }

                    entry<StarroadRoute.DraftBox>(swipeDismiss = swipeDismissDir) {
                        AutoDraftBoxPage(
                            onBack = ::popRoute,
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.AutoKeepAliveGuide>(swipeDismiss = swipeDismissDir) {
                        AutoKeepAliveGuidePage(
                            onBack = ::popRoute,
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.AccountDetail>(
                        swipeDismiss = if (backInterceptor.isActive) NavSwipeDirection.None else swipeDismissDir,
                    ) { route ->
                        val acc = accounts.firstOrNull { it.id == route.accountId }
                        AccountDetailPage(
                            account = acc,
                            accountGroups = accountGroups,
                            allAccounts = accounts,
                            balances = balances,
                            reconciledIds = reconciledIds,
                            allDetails = allDetails,
                            currentBook = currentBook,
                            books = books,
                            smallCategories = smallCategories,
                            tags = tags,
                            shops = shops,
                            members = members,
                            currencies = currencies,
                            cyclePlans = cyclePlans,
                            validLinkIds = validLinkIds,
                            linkPriorityView = accountingSettings.linkPriorityView,
                            dataDisplay = displaySettings.dataDisplay,
                            balanceCents = balances[route.accountId] ?: 0L,
                            currentBookId = effectiveBookId,
                            monthStart = monthStart,
                            amountsHidden = appearance.amountsHidden,
                            masterRepo = masterDataRepository,
                            detailRepository = detailRepository,
                            searchHistory = persistedSearchHistory,
                            onSaveSearchHistory = ::saveSearchHistory,
                            onBack = ::popRoute,
                            onEditAccount = { id -> pushRoute(StarroadRoute.AccountEdit(id)) },
                            onOpenInstallments = { id -> pushRoute(StarroadRoute.CycleList(accountId = id, initialTab = 2)) },
                            onCreateInstallment = { pushRoute(StarroadRoute.CycleEdit(initialCycleType = 1)) },
                            onQuickRecord = { detailType, accId, acc2Id, smallName ->
                                pushRoute(
                                    StarroadRoute.DetailCreate(
                                        initialAccountId = accId,
                                        initialAccount2Id = acc2Id,
                                        initialDetailType = detailType,
                                        initialSmallTypeName = smallName,
                                    ),
                                )
                            },
                            onEditDetail = { id -> pushRoute(StarroadRoute.DetailCreate(editDetailId = id)) },
                            onOpenLink = { lid, fromId -> pushRoute(StarroadRoute.DetailLink(lid, fromId)) },
                            onAddRecord = { id -> pushRoute(StarroadRoute.DetailCreate(initialAccountId = id)) },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.AccountCreateFlow>(
                        swipeDismiss = if (accountCreateWizardAtRoot && !backInterceptor.isActive) {
                            swipeDismissDir
                        } else {
                            NavSwipeDirection.None
                        },
                    ) {
                        val wizardStack = rememberNavBackStack<AccountCreateStep>(AccountCreateStep.TypeSelect)
                        LaunchedEffect(wizardStack.size) {
                            accountCreateWizardAtRoot = wizardStack.size <= 1
                        }
                        DisposableEffect(Unit) {
                            onDispose { accountCreateWizardAtRoot = true }
                        }
                        NavDisplay(
                            backStack = wizardStack,
                            modifier = Modifier.fillMaxSize(),
                            onBack = {
                                if (wizardStack.size > 1) {
                                    wizardStack.removeLastOrNull()
                                } else if (backStack.size > 1 && backStack.lastOrNull() == StarroadRoute.AccountCreateFlow) {
                                    backStack.removeLastOrNull()
                                }
                            },
                            transition = NavTransitions.MiuixDefault,
                            effects = navEffects,
                        ) {
                            entry<AccountCreateStep.TypeSelect>(swipeDismiss = NavSwipeDirection.None) {
                                AccountTypeSelectPage(
                                    groups = accountGroups,
                                    masterRepo = masterDataRepository,
                                    onSelectType = { type ->
                                        if (type in 1..3) {
                                            wizardStack.add(AccountCreateStep.BankSelect(type))
                                        } else {
                                            val defIcon = AccountIconRegistry.defaultForType(type)
                                            wizardStack.add(
                                                AccountCreateStep.Edit(
                                                    initialType = type,
                                                    initialIcon = defIcon.name,
                                                    initialIconRes = defIcon.iconResCode ?: 0,
                                                ),
                                            )
                                        }
                                    },
                                    onBack = {
                                        if (backStack.size > 1 && backStack.lastOrNull() == StarroadRoute.AccountCreateFlow) {
                                            backStack.removeLastOrNull()
                                        }
                                    },
                                    onShowNotice = ::showNotice,
                                )
                            }
                            entry<AccountCreateStep.BankSelect>(swipeDismiss = swipeDismissDir) { step ->
                                AccountBankSelectPage(
                                    accountType = step.accountType,
                                    onSelectPreset = { prefillName, iconName, iconRes ->
                                        wizardStack.add(
                                            AccountCreateStep.Edit(
                                                initialType = step.accountType,
                                                initialName = prefillName,
                                                initialIcon = iconName,
                                                initialIconRes = iconRes,
                                            ),
                                        )
                                    },
                                    onBack = {
                                        if (wizardStack.size > 1 && wizardStack.lastOrNull() == step) {
                                            wizardStack.removeLastOrNull()
                                        }
                                    },
                                )
                            }
                            entry<AccountCreateStep.Edit>(
                                swipeDismiss = if (backInterceptor.isActive) NavSwipeDirection.None else swipeDismissDir,
                            ) { step ->
                                AccountEditPage(
                                    existing = null,
                                    currentBalanceCents = 0L,
                                    initialType = step.initialType,
                                    initialName = step.initialName,
                                    initialIcon = step.initialIcon,
                                    initialIconRes = step.initialIconRes,
                                    currencies = currenciesList,
                                    groups = accountGroups,
                                    accounts = accounts,
                                    books = books,
                                    currentBookId = effectiveBookId,
                                    masterRepo = masterDataRepository,
                                    accountingSettings = accountingSettings,
                                    onBack = {
                                        if (wizardStack.size > 1 && wizardStack.lastOrNull() == step) {
                                            wizardStack.removeLastOrNull()
                                        }
                                    },
                                    onSaved = {
                                        if (backStack.size > 1 && backStack.lastOrNull() == StarroadRoute.AccountCreateFlow) {
                                            backStack.removeLastOrNull()
                                        }
                                    },
                                    onShowNotice = ::showNotice,
                                )
                            }
                        }
                    }

                    entry<StarroadRoute.AccountTypeSelect>(swipeDismiss = swipeDismissDir) {
                        AccountTypeSelectPage(
                            groups = accountGroups,
                            masterRepo = masterDataRepository,
                            onSelectType = { type ->
                                if (type in 1..3) {
                                    pushRoute(StarroadRoute.AccountBankSelect(type))
                                } else {
                                    val defIcon = AccountIconRegistry.defaultForType(type)
                                    pushRoute(
                                        StarroadRoute.AccountEdit(
                                            accountId = null,
                                            initialType = type,
                                            initialIcon = defIcon.name,
                                            initialIconRes = defIcon.iconResCode ?: 0,
                                        ),
                                    )
                                }
                            },
                            onBack = ::popRoute,
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.AccountBankSelect>(swipeDismiss = swipeDismissDir) { route ->
                        AccountBankSelectPage(
                            accountType = route.accountType,
                            onSelectPreset = { prefillName, iconName, iconRes ->
                                pushRoute(
                                    StarroadRoute.AccountEdit(
                                        accountId = null,
                                        initialType = route.accountType,
                                        initialName = prefillName,
                                        initialIcon = iconName,
                                        initialIconRes = iconRes,
                                    ),
                                )
                            },
                            onBack = ::popRoute,
                        )
                    }

                    entry<StarroadRoute.AccountEdit>(
                        swipeDismiss = if (backInterceptor.isActive) NavSwipeDirection.None else swipeDismissDir,
                    ) { route ->
                        val existing = route.accountId?.let { id -> accounts.firstOrNull { it.id == id } }
                        AccountEditPage(
                            existing = existing,
                            currentBalanceCents = existing?.let { balances[it.id] ?: 0L } ?: 0L,
                            initialType = route.initialType,
                            initialName = route.initialName,
                            initialIcon = route.initialIcon,
                            initialIconRes = route.initialIconRes,
                            currencies = currenciesList,
                            groups = accountGroups,
                            accounts = accounts,
                            books = books,
                            currentBookId = effectiveBookId,
                            masterRepo = masterDataRepository,
                            accountingSettings = accountingSettings,
                            onBack = ::popRoute,
                            onSaved = {
                                if (existing == null) {
                                    while (backStack.size > 1 && (
                                        backStack.last() is StarroadRoute.AccountEdit ||
                                            backStack.last() is StarroadRoute.AccountBankSelect ||
                                            backStack.last() is StarroadRoute.AccountTypeSelect
                                        )
                                    ) {
                                        backStack.removeLastOrNull()
                                    }
                                } else {
                                    backStack.removeLastOrNull()
                                }
                            },
                            onShowNotice = ::showNotice,
                        )
                    }

                    entry<StarroadRoute.AssetReport>(swipeDismiss = swipeDismissDir) {
                        AssetReportPage(
                            accounts = visibleAccounts,
                            allDetails = allDetails,
                            balances = balances,
                            currencies = currencies,
                            baseCurrencyId = currentBook?.currencyId ?: 0,
                            netAssets = netAssets,
                            pendingReimburseAssetsCents = pendingReimburseAssets,
                            includePendingReimbursement = accountingSettings.reimburseIncludeInNetAssets,
                            cyclePlans = cyclePlans,
                            amountsHidden = appearance.amountsHidden,
                            onBack = ::popRoute,
                        )
                    }

                    entry<StarroadRoute.AccountSort>(swipeDismiss = swipeDismissDir) {
                        AccountSortPage(
                            accounts = visibleAccounts,
                            groups = accountGroups,
                            settings = accountingSettings,
                            onUpdateSettings = onUpdateAccountingSettings,
                            masterRepo = masterDataRepository,
                            onBack = ::popRoute,
                        )
                    }

                    entry<StarroadRoute.SettingsRoot>(
                        swipeDismiss = if (wideLayout || settingsSearchExpanded) NavSwipeDirection.None else swipeDismissDir,
                    ) {
                        if (wideLayout) {
                            TabletSettingsScreen(
                                currentBookName = currentBook?.name ?: tr("common.default_book"),
                                developerMode = developerMode,
                                features = displaySettings.features,
                                showIcons = displaySettings.dataDisplay.showSettingsIcons,
                                paneStack = settingsPaneStack,
                                swipeBackEnabled = appearance.swipeBackEnabled,
                                searchExpanded = settingsSearchExpanded,
                                onSearchExpandedChange = { settingsSearchExpanded = it },
                                deps = settingsDeps,
                                onExitSettings = {
                                    settingsRootFromFlattenedTab = false
                                    popRoute()
                                },
                                onOpenExternalRoute = ::pushRoute,
                                railInset = effectiveTargetRailInset,
                                contentPaneWidth = contentPaneWidth,
                                cutoutStart = if (hasDockedStartRail) 0.dp else cutoutStart,
                                outerPadding = PaddingValues(0.dp),
                            )
                        } else {
                            SettingsHomeScreen(
                                currentBookName = currentBook?.name ?: tr("common.default_book"),
                                developerMode = developerMode,
                                features = displaySettings.features,
                                wideLayout = false,
                                searchExpanded = settingsSearchExpanded,
                                onSearchExpandedChange = { settingsSearchExpanded = it },
                                onOpenRoute = ::pushSettingsTarget,
                                onSelectSearchEntry = { entry ->
                                    pushSettingsTarget(entry.route)
                                    entry.flashKey?.let(PreferenceFlash::trigger)
                                },
                                showIcons = displaySettings.dataDisplay.showSettingsIcons,
                                showBackButton = true,
                                onBack = ::popRoute,
                            )
                        }
                    }

                    registerSettingsDetailEntries(
                        deps = settingsDeps,
                        swipeDismiss = swipeDismissDir,
                        onNavigate = ::pushRoute,
                        onBack = ::popRoute,
                    )
                        }
                    }
                }
                if (wideLayout && useGlassRail) {
                    val glassRailItems = remember(navItems) {
                        navItems.map { (label, icon) ->
                            GlassNavigationItem(icon, label, label)
                        }
                    }
                    val safeRailInsets = WindowInsets.systemBars
                        .union(WindowInsets.captionBar)
                        .union(WindowInsets.displayCutout)
                    val alignedRailInsets = remember(safeRailInsets) {
                        safeRailInsets.union(WindowInsets(top = GlassNavigationRailDefaults.MinTopInset))
                    }
                    GlassNavigationRail(
                        items = glassRailItems,
                        selectedIndex = railSelectedIndex,
                        onSelect = ::selectTab,
                        backdrop = if (blurActive) navBackdrop else null,
                        state = glassRailState,
                        selectedColor = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.windowInsetsPadding(
                            alignedRailInsets.exclude(WindowInsets(bottom = GlassNavigationRailDefaults.Margin)),
                        ),
                        defaultWindowInsetsPadding = false,
                    )
                }
                if (useFloatingMochiRail) {
                    MochiSideNavigationRail(
                        items = navItems,
                        selectedIndex = railSelectedIndex.coerceAtLeast(0),
                        onSelect = ::selectTab,
                        selectedColor = MiuixTheme.colorScheme.primary,
                        isDark = dark,
                        blurActive = blurActive,
                        railStyle = 1,
                        railIndicator = appearance.mochiRailIndicator,
                        railLabelMode = appearance.mochiRailLabelMode,
                        solidSelected = appearance.mochiRailSolidSelected,
                        showDividers = appearance.mochiRailShowDividers,
                        containerColor = if (dark) {
                            MiuixTheme.colorScheme.surfaceContainerHigh
                        } else {
                            MiuixTheme.colorScheme.surfaceContainer
                        },
                        mochiBackdrop = mochiRailBackdrop,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxHeight(),
                    )
                }
            }

            BookPickerSheet(
                show = showHomeBookPicker,
                books = books,
                currentBookId = effectiveBookId,
                onSelect = { target ->
                    showHomeBookPicker = false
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

            AppDialog(
                show = showA11yStoppedDialog,
                title = tr("auto.startup_check_title"),
                summary = tr("auto.startup_check_body"),
                onDismissRequest = { showA11yStoppedDialog = false },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DialogActionRow(
                        onDismiss = {
                            showA11yStoppedDialog = false
                            pushRoute(StarroadRoute.AutoKeepAliveGuide)
                        },
                        onConfirm = {
                            showA11yStoppedDialog = false
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS),
                                )
                            }.onFailure { showNotice(tr("auto.open_a11y_failed")) }
                        },
                        dismissText = tr("auto.guide.short_button"),
                        confirmText = tr("auto.startup_check_enable"),
                    )
                    DialogTextButton(
                        text = tr("auto.startup_check_later"),
                        onClick = { showA11yStoppedDialog = false },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            var lastConflictName by remember { mutableStateOf("") }
            var quickSyncBusy by remember { mutableStateOf(false) }
            LaunchedEffect(quickSyncConflict) {
                if (quickSyncConflict != null) {
                    lastConflictName = quickSyncConflict.name
                }
            }
            QuickSyncConflictDialog(
                show = quickSyncConflict != null,
                remoteName = quickSyncConflict?.name ?: lastConflictName,
                onUseCloud = {
                    if (quickSyncBusy) return@QuickSyncConflictDialog
                    val remote = quickSyncConflict ?: return@QuickSyncConflictDialog
                    quickSyncBusy = true
                    onClearQuickSyncConflict()
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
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
                            }
                        }.onSuccess {
                            onReloadAllSettings()
                            showNotice(tr("backup.restore_done"))
                        }.onFailure {
                            pushRoute(StarroadRoute.WebDavBackup)
                            showNotice(tr("backup.restore_failed", it.message ?: ""))
                        }
                        quickSyncBusy = false
                    }
                },
                onOverwriteCloud = {
                    if (quickSyncBusy) return@QuickSyncConflictDialog
                    quickSyncBusy = true
                    onClearQuickSyncConflict()
                    scope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) { QuickSync.overwriteCloud(context, database, prefs) }
                        }.onSuccess { showNotice(tr("backup.export_success", it.name)) }
                            .onFailure { showNotice(tr("backup.export_failed", it.message ?: "")) }
                        quickSyncBusy = false
                    }
                },
                onDefer = {
                    quickSyncConflict?.let { QuickSync.defer(prefs, it) }
                    onClearQuickSyncConflict()
                },
            )
        }

        if (android.os.Build.VERSION.SDK_INT >= 34 && appearance.predictiveBackEnabled && appearance.predictiveBackFix && activity != null) {
            com.kelsuita.starroad.ui.StarroadBackPreview(
                activity = activity,
                enabled = !appLocked && (
                    backStack.size > 1 ||
                        selectedTab != homeTabIndex ||
                        moreSearchExpanded ||
                        homeSearchExpanded ||
                        homeBatchSelection ||
                        settingsSearchExpanded ||
                        extensionSettings.excludeFromRecents ||
                        backDialogsOpen ||
                        backInterceptor.isActive
                    ),
            )
        }
    }
}
