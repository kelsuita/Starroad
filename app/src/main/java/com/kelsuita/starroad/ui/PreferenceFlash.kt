package com.kelsuita.starroad.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

internal object PreferenceFlash {
    var targetKey by mutableStateOf<String?>(null)
    var nonce by mutableIntStateOf(0)

    fun trigger(key: String) {
        targetKey = key
        nonce++
    }

    fun consumeIfMatching(key: String): Boolean {
        if (targetKey != key) return false
        targetKey = null
        return true
    }

    fun clearIfNonce(expectedNonce: Int) {
        if (nonce == expectedNonce) {
            targetKey = null
        }
    }
}

internal class ViewportGeometryHolder {
    var top: Float = 0f
    var height: Float = 0f
}

private class NodeGeometryHolder {
    var topY: Float = Float.NaN
    var heightPx: Float = 0f
}

internal val LocalSettingsScrollState = compositionLocalOf<ScrollState?> { null }
internal val LocalSettingsViewportGeometry = compositionLocalOf<ViewportGeometryHolder?> { null }

internal class LazyScrollController(
    val listState: LazyListState,
    val scrollBehavior: ScrollBehavior,
) {
    private val isScrolledState = derivedStateOf {
        listState.canScrollBackward || scrollBehavior.state.overscrollOffset < -1f
    }
    val isScrolled: Boolean
        get() = isScrolledState.value
}

@Composable
internal fun PreferenceFlashAutoClear() {
    val activeKey = PreferenceFlash.targetKey
    val activeNonce = PreferenceFlash.nonce
    LaunchedEffect(activeKey, activeNonce) {
        if (activeKey != null) {
            delay(1500L)
            PreferenceFlash.clearIfNonce(activeNonce)
        }
    }
}

@Composable
internal fun rememberLazyScrollController(
    canScroll: () -> Boolean = { true },
): LazyScrollController {
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior(canScroll = canScroll)
    return remember(listState, scrollBehavior) { LazyScrollController(listState, scrollBehavior) }
}

internal class SettingsScrollController(
    val scrollState: ScrollState,
    val scrollBehavior: ScrollBehavior,
) {
    private val isScrolledState = derivedStateOf {
        scrollState.canScrollBackward || scrollBehavior.state.overscrollOffset < -1f
    }
    val isScrolled: Boolean
        get() = isScrolledState.value
}

@Composable
internal fun rememberSettingsScrollController(
    canScroll: () -> Boolean = { true },
): SettingsScrollController {
    val scrollState = rememberScrollState()
    val scrollBehavior = MiuixScrollBehavior(canScroll = canScroll)
    return remember(scrollState, scrollBehavior) { SettingsScrollController(scrollState, scrollBehavior) }
}

/**
 * Scrollable settings container that wires [LocalSettingsScrollState] and viewport geometry
 * so [Modifier.preferenceFlashTarget] can smoothly scroll to and highlight search hits.
 */
@Composable
internal fun SettingsScrollColumn(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    scrollState: ScrollState? = null,
    scrollBehavior: ScrollBehavior? = null,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(12.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val resolvedScrollState = scrollState ?: rememberScrollState()
    val fallbackBehavior = if (scrollBehavior == null) MiuixScrollBehavior() else null
    val resolvedBehavior = scrollBehavior ?: fallbackBehavior!!
    val overscrollHandler = rememberOverscrollOffsetHandler(resolvedBehavior)
    val viewportGeometry = remember { ViewportGeometryHolder() }

    CompositionLocalProvider(
        LocalSettingsScrollState provides resolvedScrollState,
        LocalSettingsViewportGeometry provides viewportGeometry,
    ) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    viewportGeometry.top = coords.positionInWindow().y
                    viewportGeometry.height = coords.size.height.toFloat()
                }
                .scrollEndHaptic()
                .overScrollVertical(onOffsetChanged = overscrollHandler)
                .then(
                    if (scrollBehavior != null) {
                        Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                    } else {
                        Modifier
                    },
                )
                .verticalScroll(resolvedScrollState, overscrollEffect = null)
                .consumeWindowInsets(contentPadding)
                .padding(contentPadding),
            verticalArrangement = verticalArrangement,
            content = content,
        )
    }
}

internal fun Modifier.preferenceFlashTarget(key: String): Modifier = composed {
    val scrollState = LocalSettingsScrollState.current
    val viewportGeometry = LocalSettingsViewportGeometry.current
    val nodeGeometry = remember { NodeGeometryHolder() }
    val flashAlpha = remember { Animatable(0f) }
    val highlightColor = MiuixTheme.colorScheme.primary

    val activeNonce = remember(PreferenceFlash.nonce, key) {
        if (PreferenceFlash.targetKey == key) PreferenceFlash.nonce else -1
    }
    LaunchedEffect(activeNonce) {
        if (activeNonce < 0) return@LaunchedEffect
        try {
            delay(180)
            if (!PreferenceFlash.consumeIfMatching(key)) return@LaunchedEffect
            val viewportHeight = viewportGeometry?.height ?: 0f
            val viewportTop = viewportGeometry?.top ?: 0f
            if (scrollState != null && viewportHeight > 0f && !nodeGeometry.topY.isNaN()) {
                val desiredWindowTop = viewportTop + viewportHeight * 0.28f
                val delta = nodeGeometry.topY - desiredWindowTop
                if (abs(delta) > maxOf(nodeGeometry.heightPx * 0.25f, 12f)) {
                    val next = (scrollState.value + delta.roundToInt()).coerceIn(0, scrollState.maxValue)
                    scrollState.animateScrollTo(next)
                }
            }
            flashAlpha.snapTo(0f)
            flashAlpha.animateTo(0.22f, animationSpec = tween(150))
            flashAlpha.animateTo(0.04f, animationSpec = tween(180))
            flashAlpha.animateTo(0.18f, animationSpec = tween(150))
            flashAlpha.animateTo(0f, animationSpec = tween(320))
        } finally {
            flashAlpha.snapTo(0f)
        }
    }

    onGloballyPositioned { coordinates ->
        nodeGeometry.topY = coordinates.positionInWindow().y
        nodeGeometry.heightPx = coordinates.size.height.toFloat()
    }.drawWithContent {
        drawContent()
        val alpha = flashAlpha.value
        if (alpha > 0.001f) {
            drawRect(highlightColor.copy(alpha = alpha))
        }
    }
}
