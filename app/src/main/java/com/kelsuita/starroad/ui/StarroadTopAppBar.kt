package com.kelsuita.starroad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * When true (on secondary roots inside wide-screen dual-pane settings),
 * [StarroadTopAppBar] hides its leading back/navigation icon without altering page signatures.
 */
internal val LocalHideTopBarBack = compositionLocalOf { false }

@Composable
internal fun StarroadTopAppBar(
    title: String,
    subtitle: String = "",
    expandable: Boolean = false,
    glass: Boolean,
    pageBackground: Color,
    backdrop: Backdrop?,
    isContentScrolled: Boolean = false,
    scrollBehavior: ScrollBehavior? = null,
    centerObstructionStart: Dp = 0.dp,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val resolvedNavigationIcon: @Composable () -> Unit = if (LocalHideTopBarBack.current) {
        {}
    } else {
        navigationIcon
    }
    if (glass && backdrop != null) {
        GlassTopAppBar(
            title = title,
            subtitle = subtitle,
            expandable = expandable,
            backdrop = backdrop,
            isContentScrolled = isContentScrolled,
            progressiveBlur = true,
            bandBrush = Brush.verticalGradient(
                listOf(pageBackground.copy(alpha = 0.92f), pageBackground.copy(alpha = 0f)),
            ),
            scrollBehavior = scrollBehavior,
            centerObstructionStart = centerObstructionStart,
            navigationIcon = resolvedNavigationIcon,
            actions = actions,
        )
    } else if (expandable) {
        TopAppBar(
            title = title,
            subtitle = subtitle,
            modifier = Modifier.background(pageBackground),
            color = Color.Transparent,
            titleColor = MiuixTheme.colorScheme.onSurface,
            largeTitleColor = MiuixTheme.colorScheme.onSurface,
            scrollBehavior = scrollBehavior,
            navigationIcon = resolvedNavigationIcon,
            actions = actions,
        )
    } else {
        SmallTopAppBar(
            title = title,
            subtitle = subtitle,
            modifier = Modifier.background(pageBackground),
            color = Color.Transparent,
            titleColor = MiuixTheme.colorScheme.onSurface,
            scrollBehavior = scrollBehavior,
            navigationIcon = resolvedNavigationIcon,
            actions = actions,
        )
    }
}
