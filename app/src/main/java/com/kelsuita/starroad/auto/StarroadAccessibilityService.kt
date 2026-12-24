package com.kelsuita.starroad.auto

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.kelsuita.starroad.auto.vector.CategoryVectorEngine
import com.kelsuita.starroad.auto.vector.VectorConfig
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.CategoryVectorEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.repo.SaveDetailResult
import com.kelsuita.starroad.domain.DetailForm
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class StarroadAccessibilityService : AccessibilityService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val ruleCooldownMap = ConcurrentHashMap<String, Long>()

    @Volatile
    private var lastActivityName: String = ""

    @Volatile
    private var lastEvalAtMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        AutoTrackLogManager.log(this, "A11y", "无障碍自动记账服务已连接")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!AutoTrackConfig.isEnabled(this)) return

        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isEmpty() || pkg == packageName) return

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val cls = event.className?.toString().orEmpty()
            if (cls.isNotEmpty() && !cls.startsWith("android.widget.")) {
                lastActivityName = cls
            }
        }

        val now = System.currentTimeMillis()
        if (now - lastEvalAtMs < 250L) return
        lastEvalAtMs = now

        val allRules = A11yRuleRepository.loadRules(this).filter { it.enabled && it.packageName == pkg }
        if (allRules.isEmpty()) return

        val root = rootInActiveWindow ?: return
        val appName = runCatching {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(pkg)
        val snapshot = A11yRuleEngine.captureSnapshot(root, pkg, appName, lastActivityName)
        if (snapshot.nodes.isEmpty()) return

        AutoTrackLogManager.lastSnapshot = snapshot
        val match = A11yRuleEngine.matchAndExtract(snapshot, allRules) ?: return

        val cooldownMs = match.rule.cooldownSeconds.coerceAtLeast(2) * 1000L
        val lastFire = ruleCooldownMap[match.rule.id] ?: 0L
        if (now - lastFire < cooldownMs) return
        ruleCooldownMap[match.rule.id] = now

        val amountCents = (match.amount * 100.0).roundToLong()
        if (amountCents <= 0L) return

        val detailType = when (match.txType) {
            A11yRule.TX_TYPE_INCOME -> 1
            A11yRule.TX_TYPE_TRANSFER -> 2
            else -> 0
        }
        val txTime = if (match.timeMillis > 0L) match.timeMillis else now

        AutoTrackLogManager.log(
            this,
            "Rule",
            "命中「${match.rule.name}」 ¥${"%.2f".format(match.amount)} 备注=${match.remark.ifBlank { "(空)" }}",
        )

        serviceScope.launch {
            handleMatchedTransaction(match, detailType, amountCents, txTime, pkg)
        }
    }

    private suspend fun handleMatchedTransaction(
        match: A11yRuleEngine.MatchResult,
        detailType: Int,
        amountCents: Long,
        txTime: Long,
        pkg: String,
    ) {
        val db = StarroadDatabase.getInstance(applicationContext)
        if (AutoDedupEngine.isDuplicate(applicationContext, db, detailType, amountCents, txTime)) {
            AutoTrackLogManager.log(applicationContext, "Dedup", "拦截重复账单 ¥${"%.2f".format(match.amount)}", "WARN")
            return
        }

        val bookId = db.appConfigDao().get("current_book_id")?.toLongOrNull()?.takeIf { it > 0L }
            ?: db.bookDao().getActive().firstOrNull()?.id
            ?: 1L
        val accounts = db.accountDao().getActiveAccounts()
        val bigs = db.categoryDao().getAllBig().filter { it.bookId == bookId && it.isDeleted == 0 }
        val smalls = db.categoryDao().getAllSmall().filter { it.bookId == bookId && it.isDeleted == 0 }

        val assetText = match.assetText.ifBlank { match.remark }
        val matchedAccountId = AutoAssetManager.matchAccountId(applicationContext, pkg, assetText, accounts)
            .takeIf { it > 0L }
            ?: accounts.firstOrNull { it.isHidden == 0 }?.id
            ?: 0L

        val matchedTargetAccountId = if (detailType == 2 && match.targetAssetText.isNotBlank()) {
            AutoAssetManager.matchAccountId(applicationContext, pkg, match.targetAssetText, accounts)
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
                    "预测分类=${pred.bigName}/${pred.smallName} 置信度=${"%.2f".format(pred.score)} (${if (pred.fromPresetHead) "预置头" else "本地样本"})",
                )
            }
        }

        if (smallId == 0L && detailType in 0..1) {
            val fallbackSmall = smalls.firstOrNull { it.detailType == detailType }
            smallId = fallbackSmall?.id ?: 0L
            bigId = fallbackSmall?.bigTypeId ?: 0L
            smallName = fallbackSmall?.name.orEmpty()
            bigName = bigs.firstOrNull { it.id == bigId }?.name.orEmpty()
        }

        val silentSave = when (match.rule.triggerMode) {
            2 -> true
            1 -> false
            else -> AutoTrackConfig.isSilentSaveDefault(applicationContext)
        }

        if (silentSave) {
            val book = db.bookDao().getById(bookId)
            val members = db.memberDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
            val defaultMemberId = members.firstOrNull { it.isDefault != 0 }?.id ?: 0L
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
                memberId = defaultMemberId,
                remark = match.remark,
            )
            val res = DetailRepository(db).saveDetail(form)
            if (res is SaveDetailResult.Success) {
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
        } else {
            val intent = Intent(applicationContext, AutoConfirmActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(AutoConfirmActivity.EXTRA_BOOK_ID, bookId)
                putExtra(AutoConfirmActivity.EXTRA_DETAIL_TYPE, detailType)
                putExtra(AutoConfirmActivity.EXTRA_AMOUNT_CENTS, amountCents)
                putExtra(AutoConfirmActivity.EXTRA_TIME_MS, txTime)
                putExtra(AutoConfirmActivity.EXTRA_BIG_ID, bigId)
                putExtra(AutoConfirmActivity.EXTRA_SMALL_ID, smallId)
                putExtra(AutoConfirmActivity.EXTRA_ACCOUNT_ID, matchedAccountId)
                putExtra(AutoConfirmActivity.EXTRA_ACCOUNT2_ID, matchedTargetAccountId)
                putExtra(AutoConfirmActivity.EXTRA_REMARK, match.remark)
                putExtra(AutoConfirmActivity.EXTRA_RULE_NAME, match.rule.name)
            }
            try {
                startActivity(intent)
            } catch (t: Throwable) {
                AutoTrackLogManager.log(applicationContext, "Confirm", "弹出确认窗失败: ${t.message}", "ERROR")
            }
        }
    }

    override fun onInterrupt() {
        AutoTrackLogManager.log(this, "A11y", "无障碍服务被系统中断", "WARN")
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
