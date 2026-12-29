package com.kelsuita.starroad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * When true (on secondary roots inside wide-screen dual-pane settings),
 * [StarroadTopAppBar] hides its leading back/navigation icon without altering page signatures.
 */
internal val LocalHideTopBarBack = compositionLocalOf { false }

/**
 * Top bar in either of Miuix 0.9.5's official styles:
 * - [glass] true: OS4 [GlassTopAppBar] using [GlassTopAppBarDefaults.bandBrush] and the same
 *   [MiuixScrollBehavior] / scroll state wiring as the official demo.
 * - otherwise: the plain [TopAppBar] branch with the page color painted behind a transparent bar.
 *
 * Actions inside the bar should use [TopBarIconButton] so they switch to [GlassIconButton] only
 * when the glass bar is actually active.
 */
@Composable
internal fun StarroadTopAppBar(
    title: String,
    subtitle: String = "",
    expandable: Boolean = true,
    forceCompact: Boolean = false,
    glass: Boolean,
    pageBackground: Color,
    backdrop: Backdrop?,
    isContentScrolled: Boolean = false,
    scrollBehavior: ScrollBehavior? = null,
    centerObstructionStart: Dp = Dp.Unspecified,
    titleAlpha: () -> Float = { 1f },
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    showAlternateButtons: Boolean? = null,
    alternateNavigationIcon: (@Composable () -> Unit)? = null,
    alternateActions: (@Composable RowScope.() -> Unit)? = null,
) {
    val effectiveExpandable = expandable && !forceCompact && !isMiuixWideWindow()
    val resolvedNavigationIcon: @Composable () -> Unit = if (LocalHideTopBarBack.current) {
        {}
    } else {
        navigationIcon
    }
    val useAlternatePlain = showAlternateButtons == true
    val plainNavigationIcon: @Composable () -> Unit = if (useAlternatePlain && alternateNavigationIcon != null) {
        alternateNavigationIcon
    } else {
        resolvedNavigationIcon
    }
    val plainActions: @Composable RowScope.() -> Unit = if (useAlternatePlain && alternateActions != null) {
        alternateActions
    } else {
        actions
    }
    val railInset = LocalRailInset.current
    val contentModifier = Modifier
        .horizontalCutoutPadding()
        .then(if (railInset > 0.dp) Modifier.padding(start = railInset) else Modifier)
    if (glass && backdrop != null) {
        val bandBrush = remember(pageBackground) {
            GlassTopAppBarDefaults.bandBrush(pageBackground)
        }
        CompositionLocalProvider(LocalTopBarGlass provides true) {
            GlassTopAppBar(
                title = title,
                subtitle = subtitle,
                expandable = effectiveExpandable,
                backdrop = backdrop,
                isContentScrolled = isContentScrolled,
                progressiveBlur = true,
                bandBrush = bandBrush,
                scrollBehavior = scrollBehavior,
                titleAlpha = titleAlpha,
                centerObstructionStart = centerObstructionStart,
                contentModifier = contentModifier,
                navigationIcon = resolvedNavigationIcon,
                actions = actions,
                showAlternateButtons = showAlternateButtons,
                alternateNavigationIcon = alternateNavigationIcon,
                alternateActions = alternateActions,
            )
        }
    } else if (!effectiveExpandable) {
        val resolvedTitleColor = MiuixTheme.colorScheme.onSurface.copy(alpha = titleAlpha())
        CompositionLocalProvider(LocalTopBarGlass provides false) {
            SmallTopAppBar(
                title = title,
                subtitle = subtitle,
                modifier = Modifier
                    .background(pageBackground)
                    .then(contentModifier),
                color = Color.Transparent,
                titleColor = resolvedTitleColor,
                scrollBehavior = scrollBehavior,
                centerObstructionStart = centerObstructionStart,
                navigationIcon = plainNavigationIcon,
                actions = plainActions,
            )
        }
    } else {
        val resolvedTitleColor = MiuixTheme.colorScheme.onSurface.copy(alpha = titleAlpha())
        CompositionLocalProvider(LocalTopBarGlass provides false) {
            TopAppBar(
                title = title,
                subtitle = subtitle,
                modifier = Modifier
                    .background(pageBackground)
                    .then(contentModifier),
                expandable = true,
                color = Color.Transparent,
                titleColor = resolvedTitleColor,
                largeTitleColor = resolvedTitleColor,
                scrollBehavior = scrollBehavior,
                centerObstructionStart = centerObstructionStart,
                navigationIcon = plainNavigationIcon,
                actions = plainActions,
            )
        }
    }
}

/**
 * Tint for top-bar save/confirm check actions: pure black in light theme,
 * falling back to the theme's onSurface color in dark theme.
 */
@Composable
internal fun topBarSaveTint(): Color {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    return if (isDark) MiuixTheme.colorScheme.onSurface else Color.Black
}

/** Top-bar action: [GlassIconButton] on the OS4 glass bar, standard [IconButton] otherwise. */
@Composable
internal fun TopBarIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = MiuixTheme.colorScheme.onSurface,
) {
    if (LocalTopBarGlass.current) {
        GlassIconButton(onClick = onClick, modifier = modifier) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(28.dp),
                tint = tint,
            )
        }
    } else {
        IconButton(onClick = onClick, modifier = modifier) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
            )
        }
    }
}

/** Remembered `overScrollVertical` offset bridge matching official Miuix demos. */
@Composable
internal fun rememberOverscrollOffsetHandler(scrollBehavior: ScrollBehavior): (Float) -> Unit {
    val state = scrollBehavior.state
    return remember(state) { { state.overscrollOffset = it } }
}
