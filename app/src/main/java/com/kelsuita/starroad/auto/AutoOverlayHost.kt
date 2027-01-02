package com.kelsuita.starroad.auto

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentDialog
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.setViewTreeOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import android.content.Intent
import com.kelsuita.starroad.MainActivity
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.domain.AccountAllocation
import com.kelsuita.starroad.sync.ReminderNotifications
import com.kelsuita.starroad.ui.LocalModalBackdrop
import com.kelsuita.starroad.ui.LocalOverlaySheetNoDim
import com.kelsuita.starroad.ui.StarroadThemeHost
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.utils.WindowNavigationEventScope

internal data class AutoConfirmPayload(
    val bookId: Long,
    val detailType: Int,
    val amountCents: Long,
    val timeMs: Long,
    val bigId: Long,
    val smallId: Long,
    val accountId: Long,
    val account2Id: Long,
    val multiAccounts: List<AccountAllocation> = emptyList(),
    val tagId: Long = 0L,
    val tagIds: List<Long> = emptyList(),
    val channelTagId: Long = 0L,
    val shopId: Long = 0L,
    val memberId: Long = 0L,
    val bx: Int = 0,
    val isNotInclude: Boolean = false,
    val preferentialCents: Long = 0L,
    val handlingFeeCents: Long = 0L,
    val outIncludeHandlingFee: Boolean = true,
    val interestCents: Long = 0L,
    val remark: String,
    val ruleName: String,
    val existingDetailId: Long = 0L,
    val duplicateReason: String = "",
) {
    val effectiveTagIds: List<Long>
        get() = tagIds.filter { it > 0L }.distinct().ifEmpty {
            if (tagId > 0L) listOf(tagId) else emptyList()
        }
}

/**
 * Displays Starroad's Miuix [AutoConfirmSheetHost] inside a native Android [Dialog] with
 * `WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY` (matching Xiaoxing's `AutoWidget`
 * architecture):
 * - Clears `FLAG_DIM_BEHIND` and avoids `FLAG_LAYOUT_IN_SCREEN` so status bar / Control Center
 *   remain unobstructed.
 * - Supports collapsing into a compact bottom bar (`WRAP_CONTENT`, `FLAG_NOT_TOUCH_MODAL`) so
 *   the underlying payment screen stays fully interactive when swiped down.
 */
internal class AutoOverlayHost(private val serviceContext: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeDialog: ComponentDialog? = null
    private var activeOwner: OverlayLifecycleOwner? = null

    @Volatile
    var isShowing: Boolean = false
        private set

    fun show(payload: AutoConfirmPayload, onDismissed: () -> Unit) {
        mainHandler.post {
            if (isShowing) {
                onDismissed()
                return@post
            }
            var createdOwner: OverlayLifecycleOwner? = null
            val dismissedOnce = java.util.concurrent.atomic.AtomicBoolean(false)
            val notifyDismissedOnce: () -> Unit = {
                if (dismissedOnce.compareAndSet(false, true)) {
                    onDismissed()
                }
            }
            try {
                val owner = OverlayLifecycleOwner { dismiss(notifyDismissedOnce) }
                createdOwner = owner
                owner.onCreate()
                owner.onResume()

                val prefs = PreferencesStore(serviceContext)
                val appearance = prefs.appearance()
                val database = StarroadDatabase.getInstance(serviceContext)
                val outsideTouchSignal = mutableIntStateOf(0)
                val backCloseSignal = mutableIntStateOf(0)
                val dm = serviceContext.resources.displayMetrics
                val screenHeight = dm.heightPixels
                // Strictly non-fullscreen (78% bottom region) so ColorOS FraudRiskReportUtil
                // never flags it as a full-screen tapjacking overlay over banking/payment apps,
                // while leaving headroom above 2/3-screen nested pickers for Miuix upward overscroll.
                val expandedHeightPx = (screenHeight * 0.78f).toInt().coerceAtLeast(1)
                // Explicit pixel height for collapsed bar so Scaffold(fillMaxSize) cannot expand
                // WRAP_CONTENT back to full screen and block touches on the underlying app.
                val collapsedHeightPx = (84f * dm.density).toInt().coerceAtLeast(1)

                val dialog = object : ComponentDialog(serviceContext, android.R.style.Theme_Translucent_NoTitleBar) {
                    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                            if (owner.onBackPressedDispatcher.hasEnabledCallbacks()) {
                                owner.onBackPressedDispatcher.onBackPressed()
                            } else {
                                backCloseSignal.intValue += 1
                            }
                            return true
                        }
                        return super.dispatchKeyEvent(event)
                    }

                    override fun onTouchEvent(event: MotionEvent): Boolean {
                        if (event.action == MotionEvent.ACTION_OUTSIDE) {
                            outsideTouchSignal.intValue += 1
                            return true
                        }
                        return super.onTouchEvent(event)
                    }
                }
                dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
                dialog.setCancelable(false)
                dialog.setCanceledOnTouchOutside(false)

                fun applyWindowMode(collapsed: Boolean) {
                    val w = dialog.window ?: return
                    val lp = w.attributes
                    val targetHeight = if (collapsed) collapsedHeightPx else expandedHeightPx
                    lp.width = WindowManager.LayoutParams.MATCH_PARENT
                    lp.height = targetHeight
                    lp.gravity = Gravity.BOTTOM
                    if (collapsed) {
                        lp.flags = (lp.flags or
                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL) and
                            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH.inv() and
                            WindowManager.LayoutParams.FLAG_DIM_BEHIND.inv() and
                            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN.inv()
                    } else {
                        lp.flags = (lp.flags or
                            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH) and
                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv() and
                            WindowManager.LayoutParams.FLAG_DIM_BEHIND.inv() and
                            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN.inv()
                    }
                    w.attributes = lp
                    w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, targetHeight)
                }

                val composeView = ComposeView(serviceContext).apply {
                    setViewTreeLifecycleOwner(owner)
                    setViewTreeSavedStateRegistryOwner(owner)
                    setViewTreeViewModelStoreOwner(owner)
                    setViewTreeOnBackPressedDispatcherOwner(owner)
                    setContent {
                        StarroadThemeHost(
                            appearance = appearance,
                            forceBlurOff = true,
                        ) { _, _ ->
                            CompositionLocalProvider(
                                LocalNavigationEventDispatcherOwner provides dialog,
                                LocalModalBackdrop provides null,
                                LocalOverlaySheetNoDim provides true,
                            ) {
                                WindowNavigationEventScope {
                                    Scaffold(
                                        modifier = Modifier.fillMaxSize(),
                                        containerColor = ComposeColor.Transparent,
                                    ) { _ ->
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.BottomCenter,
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
                                                initMultiAccounts = payload.multiAccounts,
                                                initTagId = payload.tagId,
                                                initTagIds = payload.effectiveTagIds,
                                                channelTagId = payload.channelTagId,
                                                initShopId = payload.shopId,
                                                initMemberId = payload.memberId,
                                                initBx = payload.bx,
                                                initIsNotInclude = payload.isNotInclude,
                                                initPreferentialCents = payload.preferentialCents,
                                                initHandlingFeeCents = payload.handlingFeeCents,
                                                initOutIncludeHandlingFee = payload.outIncludeHandlingFee,
                                                initInterestCents = payload.interestCents,
                                                initRemark = payload.remark,
                                                ruleName = payload.ruleName,
                                                existingDetailId = payload.existingDetailId,
                                                duplicateReason = payload.duplicateReason,
                                                enableCollapseBar = true,
                                                outsideTouchSignal = outsideTouchSignal.intValue,
                                                externalCloseSignal = backCloseSignal.intValue,
                                                onCollapsedChanged = { collapsed ->
                                                    mainHandler.post {
                                                        if (activeDialog === dialog && dialog.isShowing) {
                                                            applyWindowMode(collapsed)
                                                        }
                                                    }
                                                },
                                                onOpenDetailInApp = { detailId ->
                                                    dismiss(onDismissed)
                                                    val intent = Intent(serviceContext, MainActivity::class.java).apply {
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                                        putExtra(ReminderNotifications.EXTRA_OPEN_ROUTE, "detail_edit:$detailId")
                                                    }
                                                    runCatching { serviceContext.startActivity(intent) }
                                                },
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
                    }
                }

                val root = FrameLayout(serviceContext).apply {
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

                dialog.setContentView(root)

                val windowType = if (AutoTrackConfig.isOverlayPermissionGranted(serviceContext)) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                }

                dialog.window?.apply {
                    setType(windowType)
                    setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                    @Suppress("DEPRECATION")
                    navigationBarColor = Color.TRANSPARENT
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        isNavigationBarContrastEnforced = false
                    }
                    clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    clearFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
                    clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
                    addFlags(
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                    )
                    setWindowAnimations(0)
                    setLayout(WindowManager.LayoutParams.MATCH_PARENT, expandedHeightPx)
                    setGravity(Gravity.BOTTOM)
                    @Suppress("DEPRECATION")
                    setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                    decorView.setViewTreeLifecycleOwner(owner)
                    decorView.setViewTreeSavedStateRegistryOwner(owner)
                    decorView.setViewTreeViewModelStoreOwner(owner)
                    decorView.setViewTreeOnBackPressedDispatcherOwner(owner)
                }

                dialog.setOnDismissListener {
                    if (activeDialog === dialog) {
                        dismiss(notifyDismissedOnce)
                    } else {
                        notifyDismissedOnce()
                    }
                }
                dialog.show()
                activeDialog = dialog
                activeOwner = owner
                isShowing = true
                AutoTrackLogManager.log(
                    serviceContext,
                    "Overlay",
                    "已弹出记账确认窗 (Dialog/${if (windowType == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY) "APPLICATION_OVERLAY" else "ACCESSIBILITY_OVERLAY"})",
                )
            } catch (t: Throwable) {
                AutoTrackLogManager.log(serviceContext, "Overlay", "悬浮窗弹出失败: ${t.message}", "ERROR")
                runCatching { createdOwner?.onDestroy() }
                isShowing = false
                notifyDismissedOnce()
            }
        }
    }

    fun dismiss(onDismissed: (() -> Unit)? = null) {
        val action = {
            val dialog = activeDialog
            val owner = activeOwner
            if (dialog != null || owner != null || isShowing) {
                activeDialog = null
                activeOwner = null
                isShowing = false
                if (dialog != null) {
                    runCatching { dialog.dismiss() }.getOrNull()
                }
                owner?.onDestroy()
                onDismissed?.invoke()
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            mainHandler.post(action)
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
