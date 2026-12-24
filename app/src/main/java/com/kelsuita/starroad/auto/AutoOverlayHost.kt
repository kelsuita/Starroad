package com.kelsuita.starroad.auto

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.setViewTreeOnBackPressedDispatcherOwner
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.ui.LocalBlurActive
import com.kelsuita.starroad.ui.LocalModalBackdrop
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

internal data class AutoConfirmPayload(
    val bookId: Long,
    val detailType: Int,
    val amountCents: Long,
    val timeMs: Long,
    val bigId: Long,
    val smallId: Long,
    val accountId: Long,
    val account2Id: Long,
    val remark: String,
    val ruleName: String,
)

/**
 * Displays Starroad's Miuix [AutoConfirmSheetHost] directly as a floating overlay window via
 * [WindowManager] (just like Tally's `SelectToSpeakService`), completely avoiding Android 10+ /
 * ColorOS Background Activity Launch (BAL) restrictions.
 */
internal class AutoOverlayHost(private val serviceContext: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeRoot: FrameLayout? = null
    private var activeOwner: OverlayLifecycleOwner? = null

    @Volatile
    var isShowing: Boolean = false
        private set

    fun show(payload: AutoConfirmPayload, onDismissed: () -> Unit) {
        mainHandler.post {
            if (isShowing) return@post
            try {
                val wm = serviceContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val owner = OverlayLifecycleOwner { dismiss(onDismissed) }
                owner.onCreate()
                owner.onResume()

                val prefs = PreferencesStore(serviceContext)
                val appearance = prefs.appearance()
                val database = StarroadDatabase.getInstance(serviceContext)

                val composeView = ComposeView(serviceContext).apply {
                    setViewTreeLifecycleOwner(owner)
                    setViewTreeSavedStateRegistryOwner(owner)
                    setViewTreeViewModelStoreOwner(owner)
                    setViewTreeOnBackPressedDispatcherOwner(owner)
                    setContent {
                        val dark = when (appearance.themeMode) {
                            1 -> true
                            2 -> false
                            else -> isSystemInDarkTheme()
                        }
                        val controller = remember(dark) {
                            ThemeController(colorSchemeMode = if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light)
                        }
                        MiuixTheme(controller = controller) {
                            CompositionLocalProvider(
                                LocalBlurActive provides false,
                                LocalModalBackdrop provides null,
                            ) {
                                // Scaffold provides Miuix's OverlayHost so OverlayBottomSheet and
                                // Category/Account picker sheets actually render inside this window.
                                Scaffold(
                                    modifier = Modifier.fillMaxSize(),
                                    containerColor = Color.Transparent,
                                ) {
                                    AutoConfirmSheetHost(
                                        database = database,
                                        bookId = payload.bookId,
                                        initType = payload.detailType,
                                        initAmountCents = payload.amountCents,
                                        initTimeMs = payload.timeMs,
                                        initBigId = payload.bigId,
                                        initSmallId = payload.smallId,
                                        initAccountId = payload.accountId,
                                        initAccount2Id = payload.account2Id,
                                        initRemark = payload.remark,
                                        ruleName = payload.ruleName,
                                        onClose = { dismiss(onDismissed) },
                                        onSaved = { msg ->
                                            Toast.makeText(serviceContext, msg, Toast.LENGTH_SHORT).show()
                                            dismiss(onDismissed)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // Native key-event safety net: pressing Back dispatches to Compose first (closing
                // any nested picker), and falls back to dismissing the overlay so it can never stuck.
                val root = object : FrameLayout(serviceContext) {
                    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                            if (owner.onBackPressedDispatcher.hasEnabledCallbacks()) {
                                owner.onBackPressedDispatcher.onBackPressed()
                            } else {
                                dismiss(onDismissed)
                            }
                            return true
                        }
                        return super.dispatchKeyEvent(event)
                    }
                }.apply {
                    setViewTreeLifecycleOwner(owner)
                    setViewTreeSavedStateRegistryOwner(owner)
                    setViewTreeViewModelStoreOwner(owner)
                    setViewTreeOnBackPressedDispatcherOwner(owner)
                    addView(
                        composeView,
                        FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT,
                        ),
                    )
                }

                val windowType = if (AutoTrackConfig.isOverlayPermissionGranted(serviceContext)) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                }

                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    windowType,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                }

                wm.addView(root, params)
                activeRoot = root
                activeOwner = owner
                isShowing = true
                AutoTrackLogManager.log(
                    serviceContext,
                    "Overlay",
                    "已弹出记账确认窗 (${if (windowType == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY) "APPLICATION_OVERLAY" else "ACCESSIBILITY_OVERLAY"})",
                )
            } catch (t: Throwable) {
                AutoTrackLogManager.log(serviceContext, "Overlay", "悬浮窗弹出失败: ${t.message}", "ERROR")
                isShowing = false
                onDismissed()
            }
        }
    }

    fun dismiss(onDismissed: (() -> Unit)? = null) {
        mainHandler.post {
            val view = activeRoot
            val owner = activeOwner
            activeRoot = null
            activeOwner = null
            isShowing = false
            if (view != null) {
                runCatching {
                    val wm = serviceContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                    wm.removeViewImmediate(view)
                }
            }
            owner?.onDestroy()
            onDismissed?.invoke()
        }
    }

    private class OverlayLifecycleOwner(
        fallbackOnBack: () -> Unit,
    ) : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner, OnBackPressedDispatcherOwner {
        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)
        private val store = ViewModelStore()
        override val onBackPressedDispatcher = OnBackPressedDispatcher(fallbackOnBack)

        override val lifecycle: Lifecycle get() = lifecycleRegistry
        override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
        override val viewModelStore: ViewModelStore get() = store

        fun onCreate() {
            savedStateController.performAttach()
            savedStateController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }

        fun onResume() {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun onDestroy() {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            store.clear()
        }
    }
}
