package com.kelsuita.starroad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.StarroadRoute
import com.kelsuita.starroad.data.FeatureSwitches
import com.kelsuita.starroad.data.Languages
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.SettingsSearchEntry
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.VerticalDivider
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.rememberGlassSearchBarAlpha
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * Wide-screen dual-pane settings shell (§5.6), following Miuix's adaptive two-pane layout:
 * - Left pane width follows `(contentPaneWidth * 0.36).coerceIn(216..360)`.
 * - Search is a [TopBarIconButton] action opening [SettingsSearchOverlay] (no disabled input).
 * - Accepts the overlaid glass rail inset, display-cutout insets and outer padding.
 */
@Composable
internal fun TabletSettingsScreen(
    currentBookName: String,
    developerMode: Boolean,
    features: FeatureSwitches,
    showIcons: Boolean = true,
    paneStack: NavBackStack,
    swipeBackEnabled: Boolean,
    searchExpanded: Boolean,
    onSearchExpandedChange: (Boolean) -> Unit,
    deps: SettingsDetailDependencies,
    onExitSettings: () -> Unit,
    onOpenExternalRoute: (StarroadRoute) -> Unit = {},
    modifier: Modifier = Modifier,
    railInset: Dp = 0.dp,
    contentPaneWidth: Dp = 0.dp,
    cutoutStart: Dp = 0.dp,
    outerPadding: PaddingValues = PaddingValues(0.dp),
) {
    val pageBackground = pageSurfaceColor()
    val blurActive = LocalBlurActive.current
    val leftBackdrop: LayerBackdrop? = if (blurActive) {
        rememberLayerBackdrop(backgroundColor = pageBackground)
    } else null
    val leftListState = rememberLazyListState()
    val leftScrollBehavior = MiuixScrollBehavior()
    val leftTopBarState = leftScrollBehavior.state
    val leftUnderTopBar by remember(leftListState, leftTopBarState) {
        derivedStateOf {
            leftListState.canScrollBackward || leftTopBarState.overscrollOffset < -1f
        }
    }
    val windowWidthDp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val resolvedPaneWidth = if (contentPaneWidth > 0.dp) contentPaneWidth else (windowWidthDp - railInset).coerceAtLeast(0.dp)
    val leftPaneWidth = (resolvedPaneWidth * 0.36f)
        .coerceIn(216.dp, 360.dp)
        .coerceAtMost((resolvedPaneWidth - 320.dp).coerceAtLeast(216.dp))
    val layoutDirection = LocalLayoutDirection.current

    fun replacePaneStack(routes: List<StarroadRoute>) {
        val target = routes.ifEmpty { listOf(StarroadRoute.BookData) }
        Snapshot.withMutableSnapshot {
            paneStack.clear()
            paneStack.addAll(target)
        }
    }

    // Guard against empty stack or disabled developer options.
    LaunchedEffect(developerMode, paneStack.size) {
        if (paneStack.isEmpty()) {
            paneStack.add(StarroadRoute.BookData)
        } else if (!developerMode && paneStack.any { it == StarroadRoute.DeveloperOptions }) {
            replacePaneStack(listOf(StarroadRoute.BookData))
        }
    }

    val topRoute = (paneStack.lastOrNull() as? StarroadRoute) ?: StarroadRoute.BookData
    val rootRoute = (paneStack.firstOrNull() as? StarroadRoute) ?: topRoute
    val activeRoot = settingsEffectiveRoot(rootRoute) ?: StarroadRoute.BookData

    val searchEntries = remember(developerMode, features, com.kelsuita.starroad.data.Languages.current) {
        buildSettingsSearchIndex(developerMode, features)
    }

    val paneSwipeDir = if (swipeBackEnabled) {
        if (layoutDirection == LayoutDirection.Rtl) NavSwipeDirection.RightToLeft else NavSwipeDirection.LeftToRight
    } else {
        NavSwipeDirection.None
    }
    val paneEffects = remember(pageBackground) {
        NavDisplayEffects(
            enableCornerClip = false,
            cornerClipRadius = 0.dp,
            backdropColor = pageBackground,
            blockInputDuringTransition = true,
        )
    }

    val autoAccountingStatus = rememberAutoAccountingStatusText()
    val glassRail = LocalGlassRailState.current
    val staticRailInset = LocalRailInset.current
    val leftPaneWidthModifier = if (glassRail != null) {
        Modifier.layout { measurable, constraints ->
            val extraPx = ((GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth) *
                glassRail.progress).roundToPx()
            val w = ((cutoutStart + leftPaneWidth).roundToPx() + extraPx)
                .coerceIn(constraints.minWidth, constraints.maxWidth)
            val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
            layout(w, placeable.height) { placeable.placeRelative(0, 0) }
        }
    } else {
        Modifier.width(staticRailInset + cutoutStart + leftPaneWidth)
    }

    val pageAlpha = rememberGlassSearchBarAlpha(searchExpanded)
    var pendingSearchEntry by remember { mutableStateOf<SettingsSearchEntry<StarroadRoute>?>(null) }
    val latestOnOpenExternal by rememberUpdatedState(onOpenExternalRoute)
    LaunchedEffect(pendingSearchEntry) {
        val entry = pendingSearchEntry ?: return@LaunchedEffect
        withFrameNanos { }
        pendingSearchEntry = null
        if (!isSettingsDetailRoute(entry.route)) {
            latestOnOpenExternal(entry.route)
        } else {
            replacePaneStack(listOf(entry.route))
            entry.flashKey?.let(PreferenceFlash::trigger)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackground),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = pageAlpha.value }
                .searchLayer(active = !searchExpanded),
        ) {
            // Left pane: animated rail inset + cutout + fixed directory column
            Box(
                modifier = leftPaneWidthModifier
                    .fillMaxHeight()
                    .clipToBounds()
                    .consumeWindowInsets(WindowInsets.displayCutout.only(WindowInsetsSides.End)),
            ) {
                CompositionLocalProvider(
                    LocalOptionCardDividers provides LocalDividerConfig.current.showOtherOption,
                ) {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = pageBackground,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        topBar = {
                            StarroadTopAppBar(
                                title = tr("settings.title"),
                                expandable = false,
                                glass = blurActive,
                                pageBackground = pageBackground,
                                backdrop = leftBackdrop,
                                isContentScrolled = leftUnderTopBar,
                                scrollBehavior = leftScrollBehavior,
                                searchExpanded = searchExpanded,
                                navigationIcon = {
                                    TopBarIconButton(
                                        onClick = onExitSettings,
                                        icon = iconBack,
                                        contentDescription = tr("common.back"),
                                    )
                                },
                                actions = {
                                    TopBarIconButton(
                                        onClick = { onSearchExpandedChange(true) },
                                        icon = iconSearch,
                                        contentDescription = tr("settings.search_hint"),
                                    )
                                },
                            )
                        },
                    ) { innerPadding ->
                        val systemStart = WindowInsets.systemBars
                            .union(WindowInsets.displayCutout)
                            .asPaddingValues()
                            .calculateStartPadding(layoutDirection)
                        val sideStart = maxOf(16.dp, innerPadding.calculateStartPadding(layoutDirection), cutoutStart, systemStart)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (leftBackdrop != null) Modifier.layerBackdrop(leftBackdrop) else Modifier),
                        ) {
                            LazyColumn(
                                state = leftListState,
                                overscrollEffect = null,
                                userScrollEnabled = !searchExpanded,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .railStartPadding()
                                    .scrollEndHaptic()
                                    .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(leftScrollBehavior))
                                    .nestedScroll(leftScrollBehavior.nestedScrollConnection),
                                contentPadding = PaddingValues(
                                    start = sideStart,
                                    end = 16.dp,
                                    top = innerPadding.calculateTopPadding() + 8.dp,
                                    bottom = maxOf(outerPadding.calculateBottomPadding(), 24.dp + navBarBottomPadding()),
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                settingsDirectoryItems(
                                    currentBookName = currentBookName,
                                    autoAccountingStatus = autoAccountingStatus,
                                    developerMode = developerMode,
                                    features = features,
                                    selectedRoot = activeRoot,
                                    showIcons = showIcons,
                                    onSelectRoot = { root ->
                                        if (paneStack.size != 1 || paneStack.firstOrNull() != root) {
                                            replacePaneStack(listOf(root))
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            VerticalDivider(color = MiuixTheme.colorScheme.dividerLine)

            // Right pane: active secondary root or deeper page with full Miuix NavDisplay transitions
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clipToBounds()
                    .consumeWindowInsets(WindowInsets.displayCutout.only(WindowInsetsSides.Start)),
            ) {
                CompositionLocalProvider(
                    LocalHideTopBarBack provides (paneStack.size <= 1),
                    LocalGlassRailState provides null,
                    LocalRailInset provides 0.dp,
                ) {
                    if (paneStack.isNotEmpty()) {
                        NavDisplay(
                            backStack = paneStack,
                            modifier = Modifier.fillMaxSize(),
                            onBack = {
                                if (paneStack.size > 1) paneStack.removeLastOrNull()
                                else onExitSettings()
                            },
                            effects = paneEffects,
                        ) {
                            registerSettingsDetailEntries(
                                deps = deps,
                                swipeDismiss = paneSwipeDir,
                                onNavigate = { next ->
                                    if (!isSettingsDetailRoute(next)) {
                                        onOpenExternalRoute(next)
                                    } else if (next in SETTINGS_SECONDARY_ROOTS) {
                                        replacePaneStack(listOf(next))
                                    } else if (next !in paneStack) {
                                        paneStack.add(next)
                                    }
                                },
                                onBack = {
                                    if (paneStack.size > 1) paneStack.removeLastOrNull()
                                    else onExitSettings()
                                },
                            )
                        }
                    }
                }
            }
        }

        val quickJumpEntries = remember(developerMode, Languages.current) {
            buildSettingsQuickJumpEntries(developerMode)
        }
        // Compose overlay AFTER right pane so its back handling wins when expanded.
        SettingsSearchOverlay(
            expanded = searchExpanded,
            onDismiss = { onSearchExpandedChange(false) },
            entries = searchEntries,
            quickJumpEntries = quickJumpEntries,
            blurActive = blurActive,
            wideLayout = true,
            showIcons = showIcons,
            onSelect = { entry ->
                pendingSearchEntry = entry
                onSearchExpandedChange(false)
            },
        )
    }
}
