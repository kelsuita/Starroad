package com.kelsuita.starroad

import android.os.Build
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.kelsuita.starroad.data.Appearance

@Composable
internal fun RootBackCoordinator(
    activity: ComponentActivity?,
    appearance: Appearance,
    backStackSize: Int,
    backDialogsOpen: Boolean,
    visibleTab: Int,
    pagerState: PagerState,
    onReturnHome: () -> Unit,
    onPopRoute: () -> Unit,
) {
    val pagerBackState = rememberNavigationEventState(NavigationEventInfo.None)
    val rootBackEnabled = backStackSize == 1 && !backDialogsOpen
    val interceptor = LocalBackInterceptor.current
    val interceptActive = interceptor?.isActive == true

    fun handleRootBack() {
        if (pagerState.settledPage != 0 || pagerState.targetPage != 0) onReturnHome()
        else activity?.finish()
    }

    val systemPredictiveBack = PredictiveBack.isAvailable
    if (systemPredictiveBack || appearance.predictiveBackEnabled) {
        NavigationBackHandler(
            state = pagerBackState,
            isBackEnabled = interceptActive || (rootBackEnabled && visibleTab != 0),
            onBackCompleted = { if (interceptor?.intercept() != true) onReturnHome() },
        )
    } else {
        BackHandler(enabled = interceptActive || rootBackEnabled) {
            if (interceptor?.intercept() != true) handleRootBack()
        }
    }

    if (!systemPredictiveBack && !appearance.predictiveBackEnabled && !backDialogsOpen && activity != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    ) {
        val onBack by rememberUpdatedState<() -> Unit> {
            if (backStackSize > 1) onPopRoute() else handleRootBack()
        }
        DisposableEffect(activity, backStackSize, pagerState.settledPage) {
            val dispatcher = activity.onBackInvokedDispatcher
            val callback = OnBackInvokedCallback {
                if (interceptor?.intercept() != true) onBack()
            }
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY, callback)
            onDispose { dispatcher.unregisterOnBackInvokedCallback(callback) }
        }
    }
}
