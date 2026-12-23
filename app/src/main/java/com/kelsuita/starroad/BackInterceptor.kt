package com.kelsuita.starroad

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberUpdatedState

@Stable
internal class BackInterceptor {
    private val handlers = mutableStateListOf<() -> Unit>()

    val isActive: Boolean get() = handlers.isNotEmpty()

    fun push(handler: () -> Unit) {
        handlers.add(handler)
    }

    fun remove(handler: () -> Unit) {
        handlers.remove(handler)
    }

    fun intercept(): Boolean {
        val handler = handlers.lastOrNull() ?: return false
        handler()
        return true
    }
}

internal val LocalBackInterceptor = compositionLocalOf<BackInterceptor?> { null }

@Composable
internal fun InterceptBack(enabled: Boolean, onBack: () -> Unit) {
    val interceptor = LocalBackInterceptor.current ?: return
    val latestOnBack by rememberUpdatedState(onBack)
    DisposableEffect(interceptor, enabled) {
        if (!enabled) return@DisposableEffect onDispose {}
        val handler: () -> Unit = { latestOnBack() }
        interceptor.push(handler)
        onDispose { interceptor.remove(handler) }
    }
}
