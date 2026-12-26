package com.kelsuita.starroad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.liquidglass.LiquidGlassNavigationBar
import com.kyant.backdrop.Backdrop as LiquidBackdrop
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarDefaults
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem

@Composable
internal fun StarroadNavigationBar(
    items: List<Pair<String, ImageVector>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    floating: Boolean,
    style: Int,
    selectedColor: Color,
    background: Color,
    backdrop: LayerBackdrop?,
    liquidBackdrop: LiquidBackdrop? = null,
    isDark: Boolean,
    liquidBarBlurRadiusPx: Float,
    modifier: Modifier = Modifier,
    defaultWindowInsetsPadding: Boolean = true,
) {
    val barColor = if (backdrop != null) Color.Transparent else background
    val badges = remember(items.size) { List<(@Composable () -> Unit)?>(items.size) { null } }
    val glassItems = remember(items) {
        items.map { (label, icon) -> GlassNavigationItem(icon, label, label) }
    }
    when {
        !floating -> Box(
            modifier = modifier
                .fillMaxWidth()
                .then(
                    if (backdrop != null) {
                        Modifier.textureBlur(
                            backdrop,
                            RectangleShape,
                            BlurDefaults.BlurRadius,
                            colors = BlurDefaults.blurColors(
                                blendColors = listOf(BlendColorEntry(background.copy(alpha = 0.8f))),
                            ),
                        )
                    } else {
                        Modifier
                    },
                )
                .background(barColor),
        ) {
            NavigationBar(
                color = barColor,
                defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            ) {
                items.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = selectedIndex == index,
                        onClick = { onSelect(index) },
                        icon = item.second,
                        label = item.first,
                        colors = NavigationBarDefaults.navigationBarItemColors(
                            selectedContentColor = selectedColor,
                        ),
                    )
                }
            }
        }

        style == 0 || (backdrop == null && liquidBackdrop == null) -> Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            FloatingNavigationBar(defaultWindowInsetsPadding = defaultWindowInsetsPadding) {
                items.forEachIndexed { index, item ->
                    FloatingNavigationBarItem(
                        selected = selectedIndex == index,
                        onClick = { onSelect(index) },
                        icon = item.second,
                        label = item.first,
                        colors = NavigationBarDefaults.navigationBarItemColors(
                            selectedContentColor = selectedColor,
                        ),
                    )
                }
            }
        }

        style == 2 -> LiquidGlassNavigationBar(
            items = items,
            badges = badges,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            selectedColor = selectedColor,
            backdrop = liquidBackdrop,
            isDark = isDark,
            blurRadiusPx = liquidBarBlurRadiusPx,
            defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            modifier = modifier.fillMaxWidth(),
        )

        else -> BoxWithConstraints(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            GlassNavigationBar(
                items = glassItems,
                selectedIndex = selectedIndex,
                onSelect = onSelect,
                backdrop = backdrop,
                selectedColor = selectedColor,
                defaultWindowInsetsPadding = defaultWindowInsetsPadding,
                modifier = Modifier.width(floatingGlassBarWidth(maxWidth)),
            )
        }
    }
}

internal fun floatingGlassBarWidth(availableWidth: Dp): Dp =
    (availableWidth - 40.dp).coerceIn(0.dp, 356.dp)

@Composable
internal fun Modifier.lockBarGestures(
    onInteractingChange: (Boolean) -> Unit,
): Modifier {
    val onInteractingUpdated by rememberUpdatedState(onInteractingChange)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onInteractingUpdated(true)
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    if (change.position != change.previousPosition) {
                        change.consume()
                    }
                }
            } finally {
                onInteractingUpdated(false)
            }
        }
    }
}
