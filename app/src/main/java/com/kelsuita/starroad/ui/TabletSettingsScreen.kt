package com.kelsuita.starroad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.InterceptBack
import com.kelsuita.starroad.StarroadRoute
import com.kelsuita.starroad.data.FeatureSwitches
import com.kelsuita.starroad.data.tr
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SearchBar
import top.yukonga.miuix.kmp.basic.VerticalDivider
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * Wide-screen dual-pane settings shell (§5.6).
 * Left pane reuses [settingsDirectoryItems] with an inline search trigger and `holdDownState`
 * highlighting; right pane hosts [paneStack] via shared [SettingsDetailContent].
 */
@Composable
internal fun TabletSettingsScreen(
    currentBookName: String,
    developerMode: Boolean,
    features: FeatureSwitches,
    paneStack: SnapshotStateList<StarroadRoute>,
    searchExpanded: Boolean,
    onSearchExpandedChange: (Boolean) -> Unit,
    deps: SettingsDetailDependencies,
    onExitSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pageBackground = MiuixTheme.colorScheme.background
    val blurActive = LocalBlurActive.current
    val leftBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val leftListState = rememberLazyListState()
    val isLeftScrolled by remember {
        derivedStateOf { leftListState.firstVisibleItemIndex > 0 || leftListState.firstVisibleItemScrollOffset > 0 }
    }
    val windowWidthDp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val leftPaneWidth = if (windowWidthDp >= 1000.dp) 360.dp else 312.dp

    // Guard against empty stack or disabled developer options.
    LaunchedEffect(developerMode, paneStack.size) {
        if (paneStack.isEmpty()) {
            paneStack.add(StarroadRoute.BookData)
        } else if (!developerMode && paneStack.any { it == StarroadRoute.DeveloperOptions }) {
            paneStack.clear()
            paneStack.add(StarroadRoute.BookData)
        }
    }

    val topRoute = paneStack.lastOrNull() ?: StarroadRoute.BookData
    val activeRoot = settingsEffectiveRoot(topRoute) ?: StarroadRoute.BookData

    val searchEntries = remember(developerMode, features) {
        buildSettingsSearchIndex(developerMode, features)
    }
    val quickEntries = remember(developerMode) {
        buildSettingsQuickJumpEntries(developerMode)
    }

    InterceptBack(enabled = !searchExpanded && paneStack.size > 1) {
        paneStack.removeLastOrNull()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackground),
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Left pane: shared directory + inline SearchBar trigger
            Scaffold(
                modifier = Modifier
                    .width(leftPaneWidth)
                    .fillMaxHeight(),
                containerColor = pageBackground,
                topBar = {
                    StarroadTopAppBar(
                        title = tr("settings.title"),
                        expandable = false,
                        glass = blurActive,
                        pageBackground = pageBackground,
                        backdrop = leftBackdrop,
                        isContentScrolled = isLeftScrolled,
                        navigationIcon = {
                            IconButton(onClick = onExitSettings) {
                                Icon(
                                    imageVector = iconBack,
                                    contentDescription = tr("common.back"),
                                    tint = MiuixTheme.colorScheme.onSurface,
                                )
                            }
                        },
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (blurActive) Modifier.layerBackdrop(leftBackdrop) else Modifier),
                ) {
                    LazyColumn(
                        state = leftListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .scrollEndHaptic()
                            .overScrollVertical()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = innerPadding.calculateTopPadding() + 8.dp,
                            bottom = 24.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "tablet_search_trigger") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSearchExpandedChange(true) },
                            ) {
                                SearchBar(
                                    inputField = {
                                        InputField(
                                            query = "",
                                            onQueryChange = {},
                                            onSearch = {},
                                            expanded = false,
                                            onExpandedChange = { if (it) onSearchExpandedChange(true) },
                                            enabled = false,
                                            label = tr("settings.search_hint"),
                                        )
                                    },
                                    expanded = false,
                                    onExpandedChange = { if (it) onSearchExpandedChange(true) },
                                ) {}
                            }
                        }

                        settingsDirectoryItems(
                            currentBookName = currentBookName,
                            developerMode = developerMode,
                            selectedRoot = activeRoot,
                            onSelectRoot = { root ->
                                if (paneStack.size != 1 || paneStack.first() != root) {
                                    paneStack.clear()
                                    paneStack.add(root)
                                }
                            },
                        )
                    }
                }
            }

            VerticalDivider(color = MiuixTheme.colorScheme.dividerLine)

            // Right pane: active secondary root or tertiary/deeper page
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                CompositionLocalProvider(LocalHideTopBarBack provides (paneStack.size <= 1)) {
                    key(topRoute) {
                        SettingsDetailContent(
                            route = topRoute,
                            deps = deps,
                            onNavigate = { next ->
                                if (next in SETTINGS_SECONDARY_ROOTS) {
                                    paneStack.clear()
                                    paneStack.add(next)
                                } else {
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

        // Compose overlay AFTER right pane so its InterceptBack wins when expanded.
        SettingsSearchOverlay(
            expanded = searchExpanded,
            onDismiss = { onSearchExpandedChange(false) },
            entries = searchEntries,
            quickEntries = quickEntries,
            blurActive = blurActive,
            onSelect = { entry ->
                val chain = settingsRouteChain(entry.route)
                paneStack.clear()
                paneStack.addAll(chain)
                onSearchExpandedChange(false)
                entry.flashKey?.let(PreferenceFlash::trigger)
            },
        )
    }
}
