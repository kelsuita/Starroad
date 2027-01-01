package com.google.android.accessibility.selecttospeak

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.kelsuita.starroad.auto.*
import com.kelsuita.starroad.auto.vector.CategoryVectorEngine
import com.kelsuita.starroad.auto.vector.VectorConfig
import com.kelsuita.starroad.data.db.CategoryVectorEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.db.TagGroupEntity
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.repo.SaveDetailResult
import com.kelsuita.starroad.domain.AccountLinkRules
import com.kelsuita.starroad.domain.DetailForm
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Accessibility auto-accounting service modeled directly on upstream Tally's `SelectToSpeakService`:
 * - Anti-starvation 300ms/900ms debounce so animated payment screens never starve scans.
 * - Unconditional node log capture when log switch is ON (even if master switch is OFF).
 * - Per-(ruleId, amount) cooldown + 2.5s post-dismiss guard + 5min page-text fingerprint dedup.
 * - Native [AutoOverlayHost] Compose BottomSheet overlay via WindowManager (no BAL blocking on ColorOS).
 */
class SelectToSpeakService : AccessibilityService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ruleCooldownMap = ConcurrentHashMap<String, Long>()
    private val windowLogCooldownMap = ConcurrentHashMap<String, Long>()
    private val globalThrottle = AutoDedupPipeline.GlobalThrottle(500L)
    private val weChatSession = WeChatFlowSession()
    private val alipaySession = AlipayFlowSession()
    private val taobaoSession = TaobaoFlowSession()

    private fun resetStatefulSessions(keepNormalizedPkg: String? = null) {
        if (keepNormalizedPkg != AutoPackageBridge.WECHAT_PACKAGE) {
            weChatSession.reset()
        }
        if (keepNormalizedPkg == null || !AlipayFallbackParser.isSupportedPackage(keepNormalizedPkg)) {
            alipaySession.reset()
            mainHandler.removeCallbacks(touchPayRescanRunnable)
        }
        if (keepNormalizedPkg == null || keepNormalizedPkg !in OtherAppsFallbackParser.TAOBAO_PACKAGES) {
            taobaoSession.reset()
        }
    }

    private fun resetStatefulSessionForPackage(normalizedPkg: String) {
        if (normalizedPkg == AutoPackageBridge.WECHAT_PACKAGE) {
            weChatSession.reset()
        }
        if (AlipayFallbackParser.isSupportedPackage(normalizedPkg)) {
            alipaySession.reset()
            mainHandler.removeCallbacks(touchPayRescanRunnable)
        }
        if (normalizedPkg in OtherAppsFallbackParser.TAOBAO_PACKAGES) {
            taobaoSession.reset()
        }
    }

    @Volatile
    private var pendingEvent: AccessibilityEvent? = null

    private lateinit var overlayHost: AutoOverlayHost
    private var keepAlivePixelView: View? = null
    private var keepAliveReceiver: BroadcastReceiver? = null

    @Volatile
    private var isAutoPaused: Boolean = false

    @Volatile
    private var lastPauseToggleMs: Long = 0L

    @Volatile
    private var currentActivityName: String = ""

    @Volatile
    private var currentActivityPackage: String = ""

    @Volatile
    private var lastEventPackage: String = ""

    @Volatile
    private var pendingScanFirstEventMs: Long = 0L

    @Volatile
    private var lastWindowDismissTime: Long = 0L

    @Volatile
    private var lastPackageName: String = ""

    @Volatile
    private var lastScreenFingerprint: String = ""

    @Volatile
    private var lastResultSignature: String = ""

    @Volatile
    private var lastDuplicateToastTime: Long = 0L

    @Volatile
    private var lastTouchPayRescanMs: Long = 0L

    private val scanRunnable = Runnable {
        pendingScanFirstEventMs = 0L
        runScanOnMain()
    }

    private val touchPayRescanRunnable = Runnable {
        runScanOnMain()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        runningInstance = WeakReference(this)
        overlayHost = AutoOverlayHost(this)
        registerKeepAliveReceiver()
        refreshRuntimeConfig()
        AutoTrackLogManager.log(this, "A11y", "无障碍自动记账服务已连接")
    }

    private fun registerKeepAliveReceiver() {
        if (keepAliveReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    AutoKeepAliveHelper.ACTION_TOGGLE_PAUSE -> {
                        val now = System.currentTimeMillis()
                        if (now - lastPauseToggleMs < 250L) return
                        lastPauseToggleMs = now
                        isAutoPaused = !isAutoPaused
                        if (isAutoPaused) {
                            mainHandler.removeCallbacks(scanRunnable)
                            mainHandler.removeCallbacks(touchPayRescanRunnable)
                            pendingScanFirstEventMs = 0L
                            lastScreenFingerprint = ""
                            lastResultSignature = ""
                            resetStatefulSessions()
                            if (::overlayHost.isInitialized && overlayHost.isShowing) {
                                overlayHost.dismiss()
                            }
                            AutoTrackLogManager.log(this@SelectToSpeakService, "KeepAlive", "用户通过常驻通知暂停自动记账")
                        } else {
                            AutoTrackLogManager.log(this@SelectToSpeakService, "KeepAlive", "用户通过常驻通知恢复自动记账")
                        }
                        AutoKeepAliveHelper.updateForegroundNotification(this@SelectToSpeakService, serviceScope, isAutoPaused)
                    }
                    AutoKeepAliveHelper.ACTION_REFRESH_NOTIFICATION,
                    Intent.ACTION_DATE_CHANGED,
                    Intent.ACTION_TIME_CHANGED,
                    -> {
                        AutoKeepAliveHelper.updateForegroundNotification(this@SelectToSpeakService, serviceScope, isAutoPaused)
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(AutoKeepAliveHelper.ACTION_TOGGLE_PAUSE)
            addAction(AutoKeepAliveHelper.ACTION_REFRESH_NOTIFICATION)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            keepAliveReceiver = receiver
        }
    }

    internal fun refreshRuntimeConfig() {
        mainHandler.post {
            if (!AutoTrackConfig.isEnabled(this)) {
                isAutoPaused = false
            }
            AutoKeepAliveHelper.updateDynamicPackageNames(this, SUPPORTED_FALLBACK_PACKAGES)
            AutoKeepAliveHelper.updateForegroundNotification(this, serviceScope, isAutoPaused)
            keepAlivePixelView = AutoKeepAliveHelper.updateKeepAlivePixel(this, keepAlivePixelView)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isEmpty() || pkg == packageName) return

        // Auto-dismiss overlay ONLY when user pulls down SystemUI Control Center / Notification Shade
        // (never on heads-up notification banners, volume sliders, or Fluid Cloud capsules).
        if (pkg == "com.android.systemui" &&
            event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            ::overlayHost.isInitialized &&
            overlayHost.isShowing
        ) {
            val cls = event.className?.toString().orEmpty()
            val isShadeOrControlCenter = (
                cls.contains("ControlCenter", ignoreCase = true) ||
                    cls.contains("NotificationShade", ignoreCase = true) ||
                    cls.contains("QuickSettings", ignoreCase = true)
                ) && !cls.contains("HeadsUp", ignoreCase = true) &&
                !cls.contains("Banner", ignoreCase = true)
            if (isShadeOrControlCenter) {
                AutoTrackLogManager.log(this, "Overlay", "检测到控制中心/通知栏拉下 ($cls)，自动关闭悬浮窗")
                overlayHost.dismiss {
                    lastWindowDismissTime = System.currentTimeMillis()
                }
            }
            return
        }

        // Ignore transient SystemUI / Android system / IME events so status bar clock/net-speed,
        // notifications, toasts, and keyboards never reset Layer-1/Layer-2 same-screen dedup state.
        if (pkg == "com.android.systemui" ||
            pkg == "android" ||
            pkg.contains("inputmethod", ignoreCase = true) ||
            pkg.contains("keyboard", ignoreCase = true)
        ) {
            return
        }

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val cls = event.className?.toString().orEmpty()
            val isRealWindow = cls.isNotEmpty() &&
                !cls.startsWith("android.widget.") &&
                !cls.startsWith("android.view.") &&
                !cls.startsWith("android.app.Dialog") &&
                !cls.startsWith("android.app.AlertDialog") &&
                !cls.startsWith("androidx.") &&
                !cls.startsWith("com.android.internal.")
            if (isRealWindow && pkg != lastPackageName) {
                lastPackageName = pkg
                lastScreenFingerprint = ""
                lastResultSignature = ""
                resetStatefulSessions(AutoPackageBridge.normalizePackage(this, pkg))
            }
        }

        val logEnabled = AutoTrackConfig.isLogEnabled(this)
        val assistantEnabled = AutoTrackConfig.isEnabled(this) && !isAutoPaused
        if (!assistantEnabled && !logEnabled) return

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val cls = event.className?.toString().orEmpty()
            if (cls.isNotEmpty() &&
                !cls.startsWith("android.widget.") &&
                !cls.startsWith("android.view.") &&
                !cls.startsWith("android.app.Dialog") &&
                !cls.startsWith("android.app.AlertDialog") &&
                !cls.startsWith("androidx.") &&
                !cls.startsWith("com.android.internal.")
            ) {
                currentActivityName = cls
                currentActivityPackage = pkg
            }
        }

        val normalizedPkg = AutoPackageBridge.normalizePackage(this, pkg)
        val isSupportedTarget = isPackageMonitored(normalizedPkg)
        if (!logEnabled && !isSupportedTarget) {
            return
        }
        lastEventPackage = pkg

        if (::overlayHost.isInitialized && overlayHost.isShowing) return

        // Keep a copy of the latest event so WeChat WebView pages (MMWebViewUI) can be read
        // through event.source even when rootInActiveWindow / window roots report childCount=0.
        pendingEvent?.recycle()
        pendingEvent = AccessibilityEvent.obtain(event)

        // Tally's anti-starvation debounce: 300ms delay, capped at 900ms window, 1500ms self-heal.
        val now = System.currentTimeMillis()
        if (pendingScanFirstEventMs == 0L || (now - pendingScanFirstEventMs) > 1500L) {
            pendingScanFirstEventMs = now
            mainHandler.removeCallbacks(scanRunnable)
            mainHandler.postDelayed(scanRunnable, 300L)
        } else if (now - pendingScanFirstEventMs < 900L) {
            mainHandler.removeCallbacks(scanRunnable)
            mainHandler.postDelayed(scanRunnable, 300L)
        }
    }

    private fun isIgnoredSystemPackage(pkg: String): Boolean =
        pkg.isEmpty() ||
            pkg == packageName ||
            pkg == "com.android.systemui" ||
            pkg == "android" ||
            pkg.contains("inputmethod", ignoreCase = true) ||
            pkg.contains("keyboard", ignoreCase = true)

    private fun isPackageMonitored(normalizedPkg: String): Boolean {
        val ruleEngineOn = A11yRuleRepository.isRuleEngineEnabled(this)
        val fallbackOn = A11yRuleRepository.isLegacyFallbackEnabled(this)
        if (ruleEngineOn) {
            val allForPkg = A11yRuleRepository.loadRules(this).filter { it.packageName == normalizedPkg }
            if (allForPkg.isNotEmpty()) {
                return allForPkg.any { it.enabled }
            }
        }
        return fallbackOn && normalizedPkg in SUPPORTED_FALLBACK_PACKAGES
    }

    private fun hasReadableContent(node: AccessibilityNodeInfo): Boolean =
        node.childCount > 0 ||
            !node.text.isNullOrBlank() ||
            !node.contentDescription.isNullOrBlank()

    private fun resolveTargetRoot(): AccessibilityNodeInfo? {
        // Consume the buffered event once per scan so stale events are never re-read or leaked.
        val event = pendingEvent
        pendingEvent = null
        try {
            val active = rootInActiveWindow
            if (active != null) {
                val activePkg = active.packageName?.toString().orEmpty()
                if (!isIgnoredSystemPackage(activePkg) && active.childCount > 0) {
                    return active
                }
            }

            val preferredPkg = lastEventPackage
            val candidateWindows = windows.orEmpty()
                .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
                .sortedWith(
                    compareBy<AccessibilityWindowInfo> { w ->
                        val p = w.root?.packageName?.toString().orEmpty()
                        if (preferredPkg.isNotEmpty() && p == preferredPkg) 0 else 1
                    }.thenByDescending { it.layer },
                )
            for (w in candidateWindows) {
                val r = w.root ?: continue
                val p = r.packageName?.toString().orEmpty()
                if (!isIgnoredSystemPackage(p) && r.childCount > 0) {
                    return r
                }
            }

            // Fallback when window roots expose childCount == 0 (e.g. WebView screens):
            // inspect event.source and climb to the highest readable ancestor within the same package.
            if (event != null) {
                val eventPkg = event.packageName?.toString().orEmpty()
                val source = runCatching { event.source }.getOrNull()
                if (source != null) {
                    val sourcePkg = source.packageName?.toString().orEmpty()
                    if (sourcePkg == eventPkg &&
                        !isIgnoredSystemPackage(sourcePkg) &&
                        hasReadableContent(source)
                    ) {
                        var top: AccessibilityNodeInfo = source
                        var steps = 0
                        while (steps < 24) {
                            val parent = runCatching { top.parent }.getOrNull() ?: break
                            val parentPkg = parent.packageName?.toString().orEmpty()
                            if (parentPkg != sourcePkg || parent.childCount <= 0) break
                            top = parent
                            steps++
                        }
                        return top
                    }
                }
            }

            if (active != null) {
                val activePkg = active.packageName?.toString().orEmpty()
                if (!isIgnoredSystemPackage(activePkg) && hasReadableContent(active)) {
                    return active
                }
            }
            for (w in candidateWindows) {
                val r = w.root ?: continue
                val p = r.packageName?.toString().orEmpty()
                if (!isIgnoredSystemPackage(p) && hasReadableContent(r)) {
                    return r
                }
            }
            return active?.takeIf { !isIgnoredSystemPackage(it.packageName?.toString().orEmpty()) }
        } finally {
            event?.recycle()
        }
    }

    private fun runScanOnMain() {
        val assistantEnabled = AutoTrackConfig.isEnabled(this) && !isAutoPaused
        val logEnabled = AutoTrackConfig.isLogEnabled(this)
        if (!assistantEnabled && !logEnabled) return
        if (::overlayHost.isInitialized && overlayHost.isShowing) return

        val root: AccessibilityNodeInfo = resolveTargetRoot() ?: return

        val rawPkg = root.packageName?.toString().orEmpty()
        if (isIgnoredSystemPackage(rawPkg)) return
        val pkg = AutoPackageBridge.normalizePackage(this, rawPkg)

        val hasRule = assistantEnabled && isPackageMonitored(pkg)
        if (!logEnabled && !hasRule) return

        val appName = runCatching {
            val info = packageManager.getApplicationInfo(rawPkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(rawPkg)

        val activeActivity = if (rawPkg == currentActivityPackage) currentActivityName else ""
        val snapshot = A11yRuleEngine.captureSnapshot(root, pkg, appName, activeActivity)
        val now = System.currentTimeMillis()
        if (snapshot.nodes.isEmpty()) {
            if (logEnabled) {
                val windowKey = "$rawPkg|$activeActivity|empty"
                val lastLog = windowLogCooldownMap[windowKey] ?: 0L
                if (now - lastLog >= 2_500L) {
                    windowLogCooldownMap[windowKey] = now
                    AutoTrackLogManager.log(
                        this,
                        "Scan",
                        "捕获 [$appName] (0 可读节点) [$activeActivity] childCount=${root.childCount}",
                        "WARN",
                    )
                }
            }
            return
        }

        AutoTrackLogManager.lastSnapshot = snapshot

        if (logEnabled) {
            val windowKey = "$rawPkg|$activeActivity"
            val lastLog = windowLogCooldownMap[windowKey] ?: 0L
            if (now - lastLog >= 2_500L) {
                windowLogCooldownMap[windowKey] = now
                val preview = snapshot.nodes.mapNotNull { it.displayText.takeIf(String::isNotBlank) }
                    .take(5)
                    .joinToString(" / ")
                val cloneNote = if (rawPkg != pkg) " [分身->$pkg]" else ""
                AutoTrackLogManager.log(
                    this,
                    "Scan",
                    "捕获 [$appName$cloneNote] (${snapshot.nodes.size} 节点): $preview",
                )
            }
        }

        if (!assistantEnabled || !hasRule) return

        val rawScreenTexts = snapshot.nodes.map { it.displayText }
        if (AutoPackageBridge.isIgnoredNonPaymentScreen(pkg, activeActivity, rawScreenTexts)) {
            resetStatefulSessionForPackage(pkg)
            if (logEnabled) {
                AutoTrackLogManager.log(this, "Guard", "非支付页守卫跳过 [$appName] ($activeActivity)")
            }
            return
        }

        // Layer 1: Reset screen fingerprint & result signature ONLY when the active foreground app changes.
        if (rawPkg != lastPackageName) {
            lastPackageName = rawPkg
            lastScreenFingerprint = ""
            lastResultSignature = ""
            resetStatefulSessions(pkg)
        }

        // Layer 1: Noise-resistant screen text fingerprint & >=50% common-prefix stability check.
        val currFingerprint = AutoDedupPipeline.buildScreenFingerprint(
            snapshot.nodes.map { it.displayText },
        )
        if (lastScreenFingerprint.isEmpty()) {
            lastScreenFingerprint = currFingerprint
        } else if (!AutoDedupPipeline.isSameScreen(lastScreenFingerprint, currFingerprint)) {
            lastScreenFingerprint = currFingerprint
            lastResultSignature = ""
        }

        if (ruleCooldownMap.size > 64) {
            ruleCooldownMap.entries.removeIf { now - it.value > 120_000L }
        }
        if (windowLogCooldownMap.size > 64) {
            windowLogCooldownMap.entries.removeIf { now - it.value > 30_000L }
        }

        val ruleEngineOn = A11yRuleRepository.isRuleEngineEnabled(this)
        val fallbackOn = A11yRuleRepository.isLegacyFallbackEnabled(this)
        val allPkgRules = if (ruleEngineOn) {
            A11yRuleRepository.loadRules(this).filter { it.packageName == pkg }
        } else {
            emptyList()
        }
        val enabledRules = allPkgRules.filter { it.enabled }
        // Respect user disabling every rule for an app in the grouped app toggle.
        val allowFallback = fallbackOn && (allPkgRules.isEmpty() || enabledRules.isNotEmpty())
        val customRules = enabledRules.filter { !it.isBuiltIn }
        val builtInRules = enabledRules.filter { it.isBuiltIn }

        fun matchRules(candidateRules: List<A11yRule>): A11yRuleEngine.MatchResult? {
            if (candidateRules.isEmpty()) return null
            return A11yRuleEngine.matchAndExtract(snapshot, candidateRules) { rule, amount ->
                val key = "${rule.id}|${(amount * 100.0).roundToLong()}"
                val last = ruleCooldownMap[key]
                val blocked = last != null && (now - last) < (rule.cooldownSeconds.coerceAtLeast(2) * 1000L)
                if (blocked) {
                    AutoTrackLogManager.log(this, "Cooldown", "规则冷却跳过「${rule.name}」 ¥${"%.2f".format(amount)}")
                }
                blocked
            }
        }

        val appEnabled = allPkgRules.isEmpty() || enabledRules.isNotEmpty()
        fun filterCooldown(fb: A11yRuleEngine.MatchResult?, label: String): A11yRuleEngine.MatchResult? =
            fb?.takeIf { item ->
                val key = "${item.rule.id}|${(item.amount * 100.0).roundToLong()}"
                val last = ruleCooldownMap[key]
                val blocked = last != null && (now - last) < (item.rule.cooldownSeconds.coerceAtLeast(2) * 1000L)
                if (blocked) {
                    AutoTrackLogManager.log(this, "Cooldown", "${label}冷却跳过「${item.rule.name}」 ¥${"%.2f".format(item.amount)}")
                }
                !blocked
            }

        val xiaoxingMatch = {
            if (appEnabled) {
                val parsed: A11yRuleEngine.MatchResult? = when {
                    pkg == AutoPackageBridge.WECHAT_PACKAGE -> {
                        val prev = weChatSession.cachedPaymentMethod
                        val res = WeChatFallbackParser.parse(snapshot, weChatSession)
                        val next = weChatSession.cachedPaymentMethod
                        if (res == null && logEnabled && !next.isNullOrBlank() && next != prev) {
                            AutoTrackLogManager.log(this, "WeChat", "已缓存支付方式=$next，等待支付成功页")
                        }
                        res
                    }

                    AlipayFallbackParser.isSupportedPackage(pkg) -> {
                        val prev = alipaySession.cachedPaymentMethod
                        val res = AlipayFallbackParser.parse(snapshot, alipaySession)
                        val next = alipaySession.cachedPaymentMethod
                        if (res == null && logEnabled && !next.isNullOrBlank() && next != prev) {
                            AutoTrackLogManager.log(this, "Alipay", "已缓存支付方式=$next，等待支付成功页")
                        }
                        if (res == null &&
                            AlipayFallbackParser.needsTouchPayRescan(snapshot) &&
                            now - lastTouchPayRescanMs >= 3_000L
                        ) {
                            lastTouchPayRescanMs = now
                            mainHandler.removeCallbacks(touchPayRescanRunnable)
                            mainHandler.postDelayed(touchPayRescanRunnable, 1_500L)
                            if (logEnabled) {
                                AutoTrackLogManager.log(this, "Alipay", "检测到支付宝「碰一下」处理中，1.5s 后主动重抓")
                            }
                        }
                        res
                    }

                    pkg == UnionPayFallbackParser.UNIONPAY_PACKAGE -> {
                        UnionPayFallbackParser.parse(snapshot)
                    }

                    else -> {
                        val prevTb = taobaoSession.cachedTotalAmount
                        val res = OtherAppsFallbackParser.parse(snapshot, taobaoSession)
                        val nextTb = taobaoSession.cachedTotalAmount
                        if (res == null && logEnabled && !nextTb.isNullOrBlank() && nextTb != prevTb) {
                            AutoTrackLogManager.log(this, "Taobao", "已缓存确认页快照 (合计=$nextTb)，等待支付完成")
                        }
                        res
                    }
                }
                filterCooldown(parsed, "规则")
            } else {
                null
            }
        }

        val legacyFallbackMatch = {
            if (allowFallback) {
                filterCooldown(OtherAppsFallbackParser.parse(snapshot, taobaoSession), "兜底")
            } else {
                null
            }
        }

        // All migrated Xiaoxing apps: user custom rules keep highest priority, followed directly by
        // the dedicated branch-by-branch parser (bypassing legacy built-in rules so confirm sheets
        // never fire prematurely). Non-migrated apps keep legacy precedence.
        val match = if (pkg in XIAOXING_MIGRATED_PACKAGES) {
            matchRules(customRules) ?: xiaoxingMatch()
        } else {
            matchRules(enabledRules) ?: legacyFallbackMatch()
        }
        if (match == null) {
            return
        }

        // 1) 1.5s guard after dismissing overlay so closing doesn't immediately re-pop on the same frame
        if (now - lastWindowDismissTime < 1_500L) {
            AutoTrackLogManager.log(this, "Guard", "关闭后保护期内跳过「${match.rule.name}」")
            return
        }

        val amountCents = (match.amount * 100.0).roundToLong()
        if (amountCents <= 0L) return

        val detailType = when (match.txType) {
            A11yRule.TX_TYPE_INCOME -> 1
            2, A11yRule.TX_TYPE_TRANSFER -> 2
            A11yRule.TX_TYPE_BORROW -> 3
            else -> 0
        }

        // Layer 2: Same-screen result signature check — silently skip repeated scans of the same result.
        // For stateful pay-success flows (WeChat flow-1 / Alipay flow-2), omit cached assetText from
        // the same-screen signature so resetting session state cannot cause a re-popup on the next frame.
        val sigAssetText = if (
            match.rule.id == WeChatFallbackParser.RULE_ID_PAY ||
            match.rule.id == AlipayFallbackParser.RULE_ID_PAY
        ) {
            ""
        } else {
            match.assetText
        }
        val resultSig = AutoDedupPipeline.buildResultSignature(
            pkg = pkg,
            detailType = detailType,
            amountCents = amountCents,
            assetText = sigAssetText,
            remark = match.remark,
            timeRaw = match.timeRaw,
        )
        if (resultSig == lastResultSignature) {
            return
        }

        // Layer 5: 500ms global throttle preventing overlapping popup dispatches.
        if (!globalThrottle.tryAcquire(now)) {
            return
        }

        lastResultSignature = resultSig
        ruleCooldownMap["${match.rule.id}|$amountCents"] = now

        val hasParsedTime = match.timeRaw.isNotBlank() && match.timeMillis > 0L
        val txTime = if (hasParsedTime) match.timeMillis else now

        AutoTrackLogManager.log(
            this,
            "Rule",
            "命中「${match.rule.name}」 ¥${"%.2f".format(match.amount)} 备注=${match.remark.ifBlank { "(空)" }}",
        )

        val screenTexts = snapshot.nodes.map { it.displayText }
        serviceScope.launch {
            try {
                handleMatchedTransaction(match, detailType, amountCents, txTime, hasParsedTime, pkg, screenTexts)
            } catch (t: Throwable) {
                AutoTrackLogManager.log(
                    applicationContext,
                    "Error",
                    "自动记账处理异常 (${match.rule.name}): ${t.message}",
                    "ERROR",
                )
            }
        }
    }

    private suspend fun handleMatchedTransaction(
        match: A11yRuleEngine.MatchResult,
        initialDetailType: Int,
        amountCents: Long,
        txTime: Long,
        hasParsedTime: Boolean,
        pkg: String,
        screenTexts: List<String>,
    ) {
        val db = StarroadDatabase.getInstance(applicationContext)
        val accounts = db.accountDao().getActiveAccounts()
        val activeBooks = db.bookDao().getActive()
        val initialMemory = AutoMemoryStore.find(applicationContext, match.remark, initialDetailType)
            ?: match.shopName.takeIf { it.isNotBlank() && it != match.remark }
                ?.let { AutoMemoryStore.find(applicationContext, it, initialDetailType) }
        val initialBookId = initialMemory?.bookId?.takeIf { id -> id > 0L && activeBooks.any { it.id == id } }
            ?: db.appConfigDao().get("current_book_id")?.toLongOrNull()?.takeIf { it > 0L }
            ?: activeBooks.firstOrNull()?.id
            ?: 1L
        val initialBookAccounts = AccountLinkRules.filterForBook(accounts, initialBookId)

        val rawAssetText = if (initialDetailType == 2 || initialDetailType == 3) match.assetText else match.assetText.ifBlank { match.remark }
        val allowScreenTransferPromotion = pkg !in XIAOXING_MIGRATED_PACKAGES
        val preMatchedInitialAccountId = AutoAssetManager.matchAccountId(
            applicationContext,
            pkg,
            rawAssetText,
            initialBookAccounts,
        )
        val transferEnhanced = AutoTransferEnhancer.enhance(
            context = applicationContext,
            pkg = pkg,
            initialDetailType = initialDetailType,
            remark = match.remark,
            assetText = rawAssetText,
            initialTargetAssetText = match.targetAssetText,
            screenTexts = screenTexts,
            accounts = initialBookAccounts,
            sourceAccountId = preMatchedInitialAccountId,
            allowScreenKeywordPromotion = allowScreenTransferPromotion,
        )
        val detailType = transferEnhanced.detailType

        var duplicateExistingId = 0L
        var duplicateReason = ""
        when (val dedup = AutoDedupEngine.check(applicationContext, db, pkg, detailType, amountCents, txTime, hasParsedTime)) {
            is AutoDedupResult.ShortCircuit -> {
                AutoTrackLogManager.log(
                    applicationContext,
                    "Dedup",
                    "Layer3 平台短时间同金额静默跳过 ¥${"%.2f".format(match.amount)} (#${dedup.existingId})",
                    "INFO",
                )
                return
            }

            is AutoDedupResult.Duplicate -> {
                AutoTrackLogManager.log(
                    applicationContext,
                    "Dedup",
                    "拦截重复账单 ¥${"%.2f".format(match.amount)} (${dedup.reason})",
                    "WARN",
                )
                if (!AutoTrackConfig.isRepeatShowEditEnabled(applicationContext)) {
                    val nowMs = System.currentTimeMillis()
                    if (nowMs - lastDuplicateToastTime > 3_000L) {
                        lastDuplicateToastTime = nowMs
                        mainHandler.post {
                            Toast.makeText(applicationContext, tr("auto.duplicate_recorded"), Toast.LENGTH_SHORT).show()
                        }
                    }
                    return
                }
                duplicateExistingId = dedup.existingId
                duplicateReason = dedup.reason
            }

            AutoDedupResult.None -> Unit
        }

        val memory = if (detailType == initialDetailType) {
            initialMemory
        } else {
            AutoMemoryStore.find(applicationContext, match.remark, detailType)
                ?: match.shopName.takeIf { it.isNotBlank() && it != match.remark }
                    ?.let { AutoMemoryStore.find(applicationContext, it, detailType) }
        }
        val bookId = memory?.bookId?.takeIf { id -> id > 0L && activeBooks.any { it.id == id } }
            ?: initialBookId
        val bigs = db.categoryDao().getAllBig().filter { it.bookId == bookId && it.isDeleted == 0 }
        val smalls = db.categoryDao().getAllSmall().filter { it.bookId == bookId && it.isDeleted == 0 }

        val bookAccounts = if (bookId == initialBookId) {
            initialBookAccounts
        } else {
            AccountLinkRules.filterForBook(accounts, bookId)
        }
        val preMatchedAccountId = if (bookId == initialBookId) {
            preMatchedInitialAccountId
        } else {
            AutoAssetManager.matchAccountId(applicationContext, pkg, rawAssetText, bookAccounts)
        }
        val resolvedMultiAccounts = if (detailType in 0..1 && match.multiAccountParts.size >= 2) {
            AutoParserCommon.resolveMultiAccountAllocations(
                parts = match.multiAccountParts,
                totalAmountCents = amountCents,
            ) { name ->
                AutoAssetManager.matchAccountId(applicationContext, pkg, name, bookAccounts)
            }
        } else {
            emptyList()
        }

        val configDefaultAccountId = AutoTrackConfig.defaultAccountId(applicationContext)
            .takeIf { id -> id > 0L && bookAccounts.any { it.id == id } }
        val memoryAccountId = memory?.accountId?.takeIf { id -> id > 0L && bookAccounts.any { it.id == id } }
        val matchedAccountId = resolvedMultiAccounts.firstOrNull()?.accountId
            ?: preMatchedAccountId.takeIf { it > 0L }
            ?: memoryAccountId
            ?: configDefaultAccountId
            ?: bookAccounts.firstOrNull { it.isHidden == 0 }?.id
            ?: bookAccounts.firstOrNull()?.id
            ?: 0L

        val matchedTargetAccountId = if (detailType == 2 || detailType == 3) {
            val candidateTargetId = if (bookId == initialBookId) {
                transferEnhanced.matchedTargetAccountId
            } else {
                AutoTransferEnhancer.enhance(
                    context = applicationContext,
                    pkg = pkg,
                    initialDetailType = detailType,
                    remark = match.remark,
                    assetText = rawAssetText,
                    initialTargetAssetText = match.targetAssetText,
                    screenTexts = screenTexts,
                    accounts = bookAccounts,
                    sourceAccountId = matchedAccountId,
                    allowScreenKeywordPromotion = false,
                ).matchedTargetAccountId
            }
            candidateTargetId.takeIf { id -> id > 0L && id != matchedAccountId && bookAccounts.any { it.id == id } } ?: 0L
        } else {
            0L
        }

        var bigId = 0L
        var smallId = 0L
        var bigName = ""
        var smallName = ""

        if (match.fixedCategory.isNotBlank() && detailType in 0..1) {
            val s = smalls.firstOrNull { it.detailType == detailType && it.name == match.fixedCategory }
            if (s != null) {
                smallId = s.id
                bigId = s.bigTypeId
                smallName = s.name
                bigName = bigs.firstOrNull { it.id == bigId }?.name.orEmpty()
            } else {
                val b = bigs.firstOrNull { it.detailType == detailType && it.name == match.fixedCategory }
                if (b != null) {
                    bigId = b.id
                    bigName = b.name
                    val firstS = smalls.firstOrNull { it.bigTypeId == b.id }
                    smallId = firstS?.id ?: 0L
                    smallName = firstS?.name.orEmpty()
                }
            }
        }

        // Priority: explicit rule fixedCategory > exact merchant memory > BGE vector model > default category
        if (smallId == 0L && detailType in 0..1 && memory != null && memory.smallId > 0L) {
            val memSmall = smalls.firstOrNull { it.id == memory.smallId && it.detailType == detailType }
                ?: smalls.firstOrNull { it.detailType == detailType && it.name == memory.smallName }
            if (memSmall != null) {
                smallId = memSmall.id
                bigId = memSmall.bigTypeId
                smallName = memSmall.name
                bigName = bigs.firstOrNull { it.id == bigId }?.name.orEmpty()
                AutoTrackLogManager.log(applicationContext, "Memory", "命中记忆分类=${bigName}/${smallName}")
            }
        }

        if (smallId == 0L && detailType in 0..1) {
            val pred = CategoryVectorEngine.predict(
                context = applicationContext,
                database = db,
                rawText = match.remark,
                detailType = detailType,
                bigCategories = bigs,
                smallCategories = smalls,
            )
            if (pred != null) {
                bigId = pred.matchedBigId
                smallId = pred.matchedSmallId
                bigName = pred.bigName
                smallName = pred.smallName
                AutoTrackLogManager.log(
                    applicationContext,
                    "Vector",
                    "预测分类=${pred.bigName}/${pred.smallName} 置信度=${"%.2f".format(pred.score)} sim=${"%.2f".format(pred.rawSim)} (${if (pred.fromPresetHead) "预置头" else "本地样本"})",
                )
            }
        }

        if (bigId == 0L && detailType in 0..1) {
            val defaultSmallId = if (detailType == 0) {
                AutoTrackConfig.defaultExpenseSmallId(applicationContext)
            } else {
                AutoTrackConfig.defaultIncomeSmallId(applicationContext)
            }
            val fallbackSmall = smalls.firstOrNull { it.id == defaultSmallId && it.detailType == detailType }
                ?: smalls.firstOrNull { it.detailType == detailType }
            smallId = fallbackSmall?.id ?: 0L
            bigId = fallbackSmall?.bigTypeId ?: 0L
            smallName = fallbackSmall?.name.orEmpty()
            bigName = bigs.firstOrNull { it.id == bigId }?.name.orEmpty()
        } else if (bigId == 0L && detailType in 2..3) {
            val typed = smalls.filter { it.detailType == detailType }
            val fallbackSmall = when (detailType) {
                2 -> typed.firstOrNull { it.name == "账户互转" } ?: typed.firstOrNull()
                else -> {
                    val cue = "${match.shopName} ${match.remark}"
                    when {
                        cue.contains("还款") -> typed.firstOrNull { it.name == "还款" }
                        cue.contains("放款") || cue.contains("借入") -> typed.firstOrNull { it.name == "借入" }
                        else -> null
                    } ?: typed.firstOrNull { it.name == "借出" || it.name == "借入" } ?: typed.firstOrNull()
                }
            }
            smallId = fallbackSmall?.id ?: 0L
            bigId = fallbackSmall?.bigTypeId ?: 0L
            smallName = fallbackSmall?.name.orEmpty()
            bigName = bigs.firstOrNull { it.id == bigId }?.name.orEmpty()
        }

        val members = db.memberDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
        val shops = db.shopDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
        val tags = db.tagDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
        val resolvedMemberId = memory?.memberId?.takeIf { id -> id > 0L && members.any { it.id == id } }
            ?: members.firstOrNull { it.isDefault != 0 }?.id
            ?: 0L
        val resolvedShopId = memory?.shopId?.takeIf { id -> id > 0L && shops.any { it.id == id } }
            ?: match.shopName.takeIf { it.isNotBlank() }?.let { shopKey ->
                shops.firstOrNull { it.name == shopKey }?.id
                    ?: shops.firstOrNull { it.name.equals(shopKey, ignoreCase = true) }?.id
            }
            ?: 0L
        val activeTagIds = tags.mapTo(HashSet()) { it.id }
        val resolvedTagIds = (memory?.effectiveTagIds.orEmpty().filter { it in activeTagIds }).toMutableList()
        var channelTagId = 0L
        if (AutoTrackConfig.isAutoChannelTagEnabled(applicationContext)) {
            val channelName = AutoTransferEnhancer.channelNameForPackage(pkg)
            if (!channelName.isNullOrBlank()) {
                val existingTag = tags.firstOrNull { it.name == channelName }
                channelTagId = if (existingTag != null) {
                    existingTag.id
                } else {
                    val channelGroupName = tr("auto.channel_tag_group")
                    val groups = db.tagDao().getActiveGroups(bookId)
                    val groupId = groups.firstOrNull { it.name == channelGroupName }?.id
                        ?: db.tagDao().insertGroup(
                            TagGroupEntity(
                                bookId = bookId,
                                name = channelGroupName,
                                sortOrder = db.tagDao().maxGroupSortOrder(bookId) + 1L,
                            ),
                        )
                    db.tagDao().insertTag(
                        TagEntity(
                            bookId = bookId,
                            groupId = groupId,
                            name = channelName,
                            sortOrder = db.tagDao().maxSortOrder(bookId) + 1L,
                        ),
                    )
                }
                if (channelTagId > 0L && channelTagId !in resolvedTagIds) {
                    resolvedTagIds.add(channelTagId)
                }
            }
        }
        val resolvedTagId = resolvedTagIds.firstOrNull() ?: 0L

        val silentSave = duplicateExistingId <= 0L && when (match.rule.triggerMode) {
            2 -> true
            1 -> false
            else -> AutoTrackConfig.isSilentSaveDefault(applicationContext)
        }

        var showOverlay = !silentSave
        if (silentSave) {
            val book = db.bookDao().getById(bookId)
            val form = DetailForm(
                bookId = bookId,
                detailType = detailType,
                source = 1,
                amountCents = amountCents,
                currencyId = book?.currencyId ?: 0,
                timeMs = txTime,
                bigTypeId = bigId,
                smallTypeId = smallId,
                smallTypeDetailType = detailType,
                accountId = matchedAccountId,
                account2Id = matchedTargetAccountId,
                multiAccounts = resolvedMultiAccounts,
                tagId = resolvedTagId,
                tagIds = resolvedTagIds,
                shopId = resolvedShopId,
                memberId = resolvedMemberId,
                preferentialCents = if (detailType == 0) match.preferentialCents else 0L,
                handlingFeeCents = if (detailType == 2) match.handlingFeeCents else 0L,
                outIncludeHandlingFee = match.outIncludeHandlingFee,
                interestCents = if (detailType == 3) match.interestCents else 0L,
                remark = match.remark,
            )
            when (val res = DetailRepository(db).saveDetail(form)) {
                is SaveDetailResult.Success -> {
                    AutoTrackLogManager.log(applicationContext, "Save", "静默入库成功 #${res.primaryId}")
                    refreshRuntimeConfig()
                    if (VectorConfig.learnBackgroundSave(applicationContext) && detailType in 0..1) {
                        CategoryVectorEngine.learnSample(
                            context = applicationContext,
                            database = db,
                            rawText = match.remark,
                            detailType = detailType,
                            bigName = bigName,
                            smallName = smallName,
                            source = CategoryVectorEntity.SOURCE_BACKGROUND,
                            detailId = res.primaryId,
                        )
                    }
                }
                is SaveDetailResult.ValidationFailed -> {
                    AutoTrackLogManager.log(
                        applicationContext,
                        "Save",
                        "静默入库校验失败 (${res.error})，已自动转为确认弹窗",
                        "WARN",
                    )
                    showOverlay = true
                }
            }
        }
        if (showOverlay) {
            if (!::overlayHost.isInitialized) {
                overlayHost = AutoOverlayHost(this)
            }
            overlayHost.show(
                AutoConfirmPayload(
                    bookId = bookId,
                    detailType = detailType,
                    amountCents = amountCents,
                    timeMs = txTime,
                    bigId = bigId,
                    smallId = smallId,
                    accountId = matchedAccountId,
                    account2Id = matchedTargetAccountId,
                    multiAccounts = resolvedMultiAccounts,
                    tagId = resolvedTagId,
                    tagIds = resolvedTagIds,
                    channelTagId = channelTagId,
                    shopId = resolvedShopId,
                    memberId = resolvedMemberId,
                    preferentialCents = if (detailType == 0) match.preferentialCents else 0L,
                    handlingFeeCents = if (detailType == 2) match.handlingFeeCents else 0L,
                    outIncludeHandlingFee = match.outIncludeHandlingFee,
                    interestCents = if (detailType == 3) match.interestCents else 0L,
                    remark = match.remark,
                    ruleName = match.rule.name,
                    existingDetailId = duplicateExistingId,
                    duplicateReason = duplicateReason,
                ),
                onDismissed = {
                    lastWindowDismissTime = System.currentTimeMillis()
                },
            )
        }
    }

    override fun onInterrupt() {
        AutoTrackLogManager.log(this, "A11y", "无障碍服务被系统中断", "WARN")
    }

    override fun onDestroy() {
        runningInstance = null
        pendingEvent?.recycle()
        pendingEvent = null
        resetStatefulSessions()
        keepAliveReceiver?.let { r -> runCatching { unregisterReceiver(r) } }
        keepAliveReceiver = null
        mainHandler.removeCallbacks(scanRunnable)
        mainHandler.removeCallbacks(touchPayRescanRunnable)
        AutoKeepAliveHelper.removeKeepAlivePixel(this, keepAlivePixelView)
        keepAlivePixelView = null
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        if (::overlayHost.isInitialized) overlayHost.dismiss()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var runningInstance: WeakReference<SelectToSpeakService>? = null

        fun refreshRunningInstance() {
            runningInstance?.get()?.refreshRuntimeConfig()
        }

        private val XIAOXING_MIGRATED_PACKAGES: Set<String> = buildSet {
            add(AutoPackageBridge.WECHAT_PACKAGE)
            add(AlipayFallbackParser.ALIPAY_PACKAGE)
            add(AlipayFallbackParser.MYBANK_PACKAGE)
            add(UnionPayFallbackParser.UNIONPAY_PACKAGE)
            addAll(OtherAppsFallbackParser.DOUYIN_PACKAGES)
            addAll(OtherAppsFallbackParser.JD_PACKAGES)
            addAll(OtherAppsFallbackParser.MEITUAN_PACKAGES)
            add(OtherAppsFallbackParser.PDD_PACKAGE)
            add(OtherAppsFallbackParser.ECNY_PACKAGE)
            addAll(OtherAppsFallbackParser.TAOBAO_PACKAGES)
        }

        private val SUPPORTED_FALLBACK_PACKAGES: Set<String> =
            XIAOXING_MIGRATED_PACKAGES + OtherAppsFallbackParser.QWEN_PACKAGE
    }
}
