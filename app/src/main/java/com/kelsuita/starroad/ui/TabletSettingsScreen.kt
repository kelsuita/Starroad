package com.kelsuita.starroad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.StarroadRoute
import com.kelsuita.starroad.data.FeatureSwitches
import com.kelsuita.starroad.data.tr
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.VerticalDivider
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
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
    paneStack: NavBackStack,
    swipeBackEnabled: Boolean,
    searchExpanded: Boolean,
    onSearchExpandedChange: (Boolean) -> Unit,
    deps: SettingsDetailDependencies,
    onExitSettings: () -> Unit,
    modifier: Modifier = Modifier,
    railInset: Dp = 0.dp,
    contentPaneWidth: Dp = 0.dp,
    cutoutStart: Dp = 0.dp,
    cutoutEnd: Dp = 0.dp,
    outerPadding: PaddingValues = PaddingValues(0.dp),
    useGlassRail: Boolean = false,
    glassRailExpanded: Boolean = false,
    glassRailProgress: Float = 0f,
    glassRailCollapsedWidth: Dp = 0.dp,
    glassRailCollapsedStart: Dp = 0.dp,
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
    val quickEntries = remember(developerMode, com.kelsuita.starroad.data.Languages.current) {
        buildSettingsQuickJumpEntries(developerMode)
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
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackground),
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Left pane: rail inset + cutout + fixed directory column
            Box(
                modifier = Modifier
                    .width(railInset + cutoutStart + leftPaneWidth)
                    .fillMaxHeight()
                    .clipToBounds()
                    .consumeWindowInsets(WindowInsets.displayCutout.only(WindowInsetsSides.End)),
            ) {
                CompositionLocalProvider(LocalRailInset provides railInset) {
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
                        val sideStart = railInset + maxOf(16.dp, innerPadding.calculateStartPadding(layoutDirection), cutoutStart)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (leftBackdrop != null) Modifier.layerBackdrop(leftBackdrop) else Modifier),
                        ) {
                            LazyColumn(
                                state = leftListState,
                                modifier = Modifier
                                    .fillMaxSize()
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
                                    developerMode = developerMode,
                                    selectedRoot = activeRoot,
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
                                    if (next in SETTINGS_SECONDARY_ROOTS) {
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

        // Compose overlay AFTER right pane so its back handling wins when expanded.
        SettingsSearchOverlay(
            expanded = searchExpanded,
            onDismiss = { onSearchExpandedChange(false) },
            entries = searchEntries,
            quickEntries = quickEntries,
            blurActive = blurActive,
            onSelect = { entry ->
                val chain = settingsRouteChain(entry.route)
                replacePaneStack(chain)
                onSearchExpandedChange(false)
                entry.flashKey?.let(PreferenceFlash::trigger)
            },
        )
    }
}
