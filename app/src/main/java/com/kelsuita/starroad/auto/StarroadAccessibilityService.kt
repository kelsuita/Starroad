package com.kelsuita.starroad.auto

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.kelsuita.starroad.auto.vector.CategoryVectorEngine
import com.kelsuita.starroad.auto.vector.VectorConfig
import com.kelsuita.starroad.data.db.CategoryVectorEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.repo.SaveDetailResult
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
class StarroadAccessibilityService : AccessibilityService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ruleCooldownMap = ConcurrentHashMap<String, Long>()
    private val windowLogCooldownMap = ConcurrentHashMap<String, Long>()
    private val globalThrottle = AutoDedupPipeline.GlobalThrottle(500L)

    private lateinit var overlayHost: AutoOverlayHost
    private var keepAlivePixelView: View? = null

    @Volatile
    private var currentActivityName: String = ""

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

    private val scanRunnable = Runnable {
        pendingScanFirstEventMs = 0L
        runScanOnMain()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        runningInstance = WeakReference(this)
        overlayHost = AutoOverlayHost(this)
        refreshRuntimeConfig()
        AutoTrackLogManager.log(this, "A11y", "无障碍自动记账服务已连接")
    }

    internal fun refreshRuntimeConfig() {
        mainHandler.post {
            AutoKeepAliveHelper.updateDynamicPackageNames(this, SUPPORTED_FALLBACK_PACKAGES)
            AutoKeepAliveHelper.updateForegroundNotification(this)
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
            }
        }

        val logEnabled = AutoTrackConfig.isLogEnabled(this)
        val assistantEnabled = AutoTrackConfig.isEnabled(this)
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
            }
        }

        val isSupportedTarget = A11yRuleRepository.hasEnabledRuleForPackage(this, pkg) ||
            pkg in SUPPORTED_FALLBACK_PACKAGES
        if (!logEnabled && !isSupportedTarget) {
            return
        }

        if (::overlayHost.isInitialized && overlayHost.isShowing) return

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

    private fun runScanOnMain() {
        val assistantEnabled = AutoTrackConfig.isEnabled(this)
        val logEnabled = AutoTrackConfig.isLogEnabled(this)
        if (!assistantEnabled && !logEnabled) return
        if (::overlayHost.isInitialized && overlayHost.isShowing) return

        val root: AccessibilityNodeInfo = rootInActiveWindow
            ?: windows?.firstOrNull { w ->
                val p = w.root?.packageName?.toString().orEmpty()
                p.isNotEmpty() && p != packageName
            }?.root
            ?: return

        val pkg = root.packageName?.toString().orEmpty()
        if (pkg.isEmpty() || pkg == packageName) return

        val hasRule = assistantEnabled && (
            A11yRuleRepository.hasEnabledRuleForPackage(this, pkg) ||
                pkg in SUPPORTED_FALLBACK_PACKAGES
            )
        if (!logEnabled && !hasRule) return

        val appName = runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg)

        val snapshot = A11yRuleEngine.captureSnapshot(root, pkg, appName, currentActivityName)
        if (snapshot.nodes.isEmpty()) return

        AutoTrackLogManager.lastSnapshot = snapshot

        val now = System.currentTimeMillis()
        if (logEnabled) {
            val windowKey = "$pkg|$currentActivityName"
            val lastLog = windowLogCooldownMap[windowKey] ?: 0L
            if (now - lastLog >= 2_500L) {
                windowLogCooldownMap[windowKey] = now
                val preview = snapshot.nodes.mapNotNull { it.displayText.takeIf(String::isNotBlank) }
                    .take(5)
                    .joinToString(" / ")
                AutoTrackLogManager.log(
                    this,
                    "Scan",
                    "捕获 [$appName] (${snapshot.nodes.size} 节点): $preview",
                )
            }
        }

        if (!assistantEnabled || !hasRule) return

        // Layer 1: Reset screen fingerprint & result signature ONLY when the active foreground app changes.
        if (pkg != lastPackageName) {
            lastPackageName = pkg
            lastScreenFingerprint = ""
            lastResultSignature = ""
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
        val rules = if (ruleEngineOn) {
            A11yRuleRepository.loadRules(this).filter { it.enabled && it.packageName == pkg }
        } else {
            emptyList()
        }
        val fallbackMatch = {
            if (fallbackOn) {
                AlipayFallbackParser.parse(snapshot)
                    ?: WeChatFallbackParser.parse(snapshot)
                    ?: OtherAppsFallbackParser.parse(snapshot)
            } else {
                null
            }
        }
        val match = (if (rules.isNotEmpty()) {
            A11yRuleEngine.matchAndExtract(snapshot, rules) { rule, amount ->
                val key = "${rule.id}|${(amount * 100.0).roundToLong()}"
                val last = ruleCooldownMap[key]
                val blocked = last != null && (now - last) < (rule.cooldownSeconds.coerceAtLeast(2) * 1000L)
                if (blocked) {
                    AutoTrackLogManager.log(this, "Cooldown", "规则冷却跳过「${rule.name}」 ¥${"%.2f".format(amount)}")
                }
                blocked
            }
        } else null) ?: fallbackMatch()?.takeIf { fb ->
            val key = "${fb.rule.id}|${(fb.amount * 100.0).roundToLong()}"
            val last = ruleCooldownMap[key]
            val blocked = last != null && (now - last) < (fb.rule.cooldownSeconds.coerceAtLeast(2) * 1000L)
            if (blocked) {
                AutoTrackLogManager.log(this, "Cooldown", "兜底冷却跳过「${fb.rule.name}」 ¥${"%.2f".format(fb.amount)}")
            }
            !blocked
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
            else -> 0
        }

        // Layer 2: Same-screen result signature check — silently skip repeated scans of the same result.
        val resultSig = AutoDedupPipeline.buildResultSignature(
            pkg = pkg,
            detailType = detailType,
            amountCents = amountCents,
            assetText = match.assetText,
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
            handleMatchedTransaction(match, detailType, amountCents, txTime, hasParsedTime, pkg, screenTexts)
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
        val rawAssetText = match.assetText.ifBlank { match.remark }
        val preMatchedAccountId = AutoAssetManager.matchAccountId(applicationContext, pkg, rawAssetText, accounts)
        val transferEnhanced = AutoTransferEnhancer.enhance(
            context = applicationContext,
            pkg = pkg,
            initialDetailType = initialDetailType,
            remark = match.remark,
            assetText = rawAssetText,
            initialTargetAssetText = match.targetAssetText,
            screenTexts = screenTexts,
            accounts = accounts,
            sourceAccountId = preMatchedAccountId,
        )
        val detailType = transferEnhanced.detailType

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
                            Toast.makeText(applicationContext, "该笔账单已记录", Toast.LENGTH_SHORT).show()
                        }
                    }
                    return
                }
                val existing = db.detailDao().getById(dedup.existingId)
                val existingMemberId = existing?.memberAmount?.let { raw ->
                    Regex("\"memberId\"\\s*:\\s*(\\d+)").find(raw)?.groupValues?.getOrNull(1)?.toLongOrNull()
                } ?: 0L
                if (!::overlayHost.isInitialized) {
                    overlayHost = AutoOverlayHost(this)
                }
                overlayHost.show(
                    AutoConfirmPayload(
                        bookId = existing?.bookId ?: 1L,
                        detailType = existing?.detailType ?: detailType,
                        amountCents = existing?.amountCents ?: amountCents,
                        timeMs = existing?.timeMs ?: txTime,
                        bigId = existing?.bigTypeId ?: 0L,
                        smallId = existing?.smallTypeId ?: 0L,
                        accountId = existing?.accountId ?: 0L,
                        account2Id = existing?.account2Id ?: 0L,
                        tagId = existing?.tagId ?: 0L,
                        shopId = existing?.shopId ?: 0L,
                        memberId = existingMemberId,
                        bx = existing?.bx ?: 0,
                        isNotInclude = (existing?.isNotInclude ?: 0) != 0,
                        remark = existing?.remark ?: match.remark,
                        ruleName = match.rule.name,
                        existingDetailId = dedup.existingId,
                    ),
                    onDismissed = {
                        lastWindowDismissTime = System.currentTimeMillis()
                    },
                )
                return
            }

            AutoDedupResult.None -> Unit
        }

        val memory = AutoMemoryStore.find(applicationContext, match.remark, detailType)
        val activeBooks = db.bookDao().getActive()
        val bookId = memory?.bookId?.takeIf { id -> id > 0L && activeBooks.any { it.id == id } }
            ?: db.appConfigDao().get("current_book_id")?.toLongOrNull()?.takeIf { it > 0L }
            ?: activeBooks.firstOrNull()?.id
            ?: 1L
        val bigs = db.categoryDao().getAllBig().filter { it.bookId == bookId && it.isDeleted == 0 }
        val smalls = db.categoryDao().getAllSmall().filter { it.bookId == bookId && it.isDeleted == 0 }

        val configDefaultAccountId = AutoTrackConfig.defaultAccountId(applicationContext)
            .takeIf { id -> id > 0L && accounts.any { it.id == id } }
        val memoryAccountId = memory?.accountId?.takeIf { id -> id > 0L && accounts.any { it.id == id } }
        val matchedAccountId = preMatchedAccountId.takeIf { it > 0L }
            ?: memoryAccountId
            ?: configDefaultAccountId
            ?: accounts.firstOrNull { it.isHidden == 0 }?.id
            ?: 0L

        val matchedTargetAccountId = if (detailType == 2) {
            transferEnhanced.matchedTargetAccountId.takeIf { it > 0L && it != matchedAccountId } ?: 0L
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
        }

        val members = db.memberDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
        val shops = db.shopDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
        val tags = db.tagDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
        val resolvedMemberId = memory?.memberId?.takeIf { id -> id > 0L && members.any { it.id == id } }
            ?: members.firstOrNull { it.isDefault != 0 }?.id
            ?: 0L
        val resolvedShopId = memory?.shopId?.takeIf { id -> id > 0L && shops.any { it.id == id } } ?: 0L
        var resolvedTagId = memory?.tagId?.takeIf { id -> id > 0L && tags.any { it.id == id } } ?: 0L
        if (resolvedTagId == 0L && AutoTrackConfig.isAutoChannelTagEnabled(applicationContext)) {
            val channelName = AutoTransferEnhancer.channelNameForPackage(pkg)
            if (!channelName.isNullOrBlank()) {
                resolvedTagId = tags.firstOrNull { it.name == channelName }?.id
                    ?: db.tagDao().insertTag(TagEntity(bookId = bookId, name = channelName))
            }
        }

        val silentSave = when (match.rule.triggerMode) {
            2 -> true
            1 -> false
            else -> AutoTrackConfig.isSilentSaveDefault(applicationContext)
        }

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
                tagId = resolvedTagId,
                shopId = resolvedShopId,
                memberId = resolvedMemberId,
                remark = match.remark,
            )
            when (val res = DetailRepository(db).saveDetail(form)) {
                is SaveDetailResult.Success -> {
                    AutoTrackLogManager.log(applicationContext, "Save", "静默入库成功 #${res.primaryId}")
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
                    AutoTrackLogManager.log(applicationContext, "Save", "静默入库校验失败: ${res.error}", "WARN")
                }
            }
        } else {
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
                    tagId = resolvedTagId,
                    shopId = resolvedShopId,
                    memberId = resolvedMemberId,
                    remark = match.remark,
                    ruleName = match.rule.name,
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
        mainHandler.removeCallbacks(scanRunnable)
        AutoKeepAliveHelper.removeKeepAlivePixel(this, keepAlivePixelView)
        keepAlivePixelView = null
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        if (::overlayHost.isInitialized) overlayHost.dismiss()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var runningInstance: WeakReference<StarroadAccessibilityService>? = null

        fun refreshRunningInstance() {
            runningInstance?.get()?.refreshRuntimeConfig()
        }

        private val SUPPORTED_FALLBACK_PACKAGES = setOf(
            "com.tencent.mm",
            "com.eg.android.AlipayGphone",
            "com.xunmeng.pinduoduo",
            "com.jingdong.app.mall",
            "com.sankuai.meituan",
            "com.ss.android.ugc.aweme",
            "com.ss.android.ugc.lifeservices",
            "com.unionpay",
            "com.aliyun.tongyi",
        )
    }
}
