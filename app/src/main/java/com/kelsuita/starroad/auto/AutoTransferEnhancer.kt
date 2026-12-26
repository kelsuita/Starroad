package com.kelsuita.starroad.auto

import com.kelsuita.starroad.data.db.AccountEntity

/**
 * Isolated transfer / repayment / dual-account enhancer layered AFTER Tally-ported rules & fallback
 * parsers so upstream Tally parser files remain clean and easy to sync.
 */
object AutoTransferEnhancer {
    data class EnhancedResult(
        val detailType: Int,
        val targetAssetText: String,
        val matchedTargetAccountId: Long,
    )

    private val TRANSFER_KEYWORDS = listOf(
        "信用卡还款", "还信用卡", "还花呗", "花呗还款", "还白条", "白条还款",
        "零钱提现", "提现到银行卡", "余额提现", "提现成功",
        "零钱充值", "充值到零钱", "余额充值",
        "转入余额宝", "余额宝转入", "转出余额宝", "余额宝转出",
        "转入零钱通", "零钱通转入", "转出零钱通", "零钱通转出",
        "资金转入", "资金转出",
    )

    private val BANK_CARD_REGEX = Regex(
        """([\u4e00-\u9fa5]{2,8}(?:银行|信用卡|储蓄卡|借记卡)(?:[\(（]\d{4}[\)）])?|花呗|白条|余额宝|零钱通|零钱|支付宝余额)""",
    )

    fun enhance(
        context: android.content.Context,
        pkg: String,
        initialDetailType: Int,
        remark: String,
        assetText: String,
        initialTargetAssetText: String,
        screenTexts: List<String>,
        accounts: List<AccountEntity>,
        sourceAccountId: Long,
    ): EnhancedResult {
        val combined = buildString {
            append(remark)
            append(' ')
            append(assetText)
            append(' ')
            append(initialTargetAssetText)
        }
        val isTransferByKeyword = initialDetailType == 2 ||
            TRANSFER_KEYWORDS.any { combined.contains(it) } ||
            screenTexts.any { t -> TRANSFER_KEYWORDS.any { kw -> t.contains(kw) } }

        if (!isTransferByKeyword) {
            return EnhancedResult(
                detailType = initialDetailType,
                targetAssetText = initialTargetAssetText,
                matchedTargetAccountId = 0L,
            )
        }

        val candidates = buildList {
            if (initialTargetAssetText.isNotBlank()) add(initialTargetAssetText)
            // Specific wallet targets first
            when {
                combined.contains("还花呗") || combined.contains("花呗还款") -> add("花呗")
                combined.contains("还白条") || combined.contains("白条还款") -> add("白条")
                combined.contains("转入余额宝") || combined.contains("余额宝转入") -> add("余额宝")
                combined.contains("转入零钱通") || combined.contains("零钱通转入") -> add("零钱通")
                combined.contains("零钱充值") || combined.contains("充值到零钱") -> add("微信零钱")
            }
            // Extract bank/card names from remark or screen texts
            BANK_CARD_REGEX.findAll(remark).forEach { add(it.value) }
            screenTexts.forEach { t ->
                if (t.length <= 36) {
                    BANK_CARD_REGEX.findAll(t).forEach { add(it.value) }
                }
            }
        }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()

        val otherAccounts = accounts.filter { it.isDeleted == 0 && it.id != sourceAccountId }
        var resolvedTargetText = initialTargetAssetText
        var resolvedTargetId = 0L
        for (cand in candidates) {
            if (cand.equals(assetText.trim(), ignoreCase = true)) continue
            val matched = AutoAssetManager.matchAccountId(context, pkg, cand, otherAccounts)
            if (matched > 0L && matched != sourceAccountId) {
                resolvedTargetId = matched
                resolvedTargetText = cand
                break
            }
        }
        return EnhancedResult(
            detailType = 2,
            targetAssetText = resolvedTargetText,
            matchedTargetAccountId = resolvedTargetId,
        )
    }

    fun channelNameForPackage(pkg: String): String? = when (pkg) {
        "com.tencent.mm" -> "微信"
        "com.eg.android.AlipayGphone" -> "支付宝"
        "com.unionpay" -> "云闪付"
        "com.xunmeng.pinduoduo" -> "拼多多"
        "com.jingdong.app.mall" -> "京东"
        "com.sankuai.meituan" -> "美团"
        "com.ss.android.ugc.aweme" -> "抖音"
        "com.ss.android.ugc.lifeservices" -> "抖省省"
        "com.aliyun.tongyi" -> "通义千问"
        else -> null
    }
}
