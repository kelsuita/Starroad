package com.kelsuita.starroad.auto

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.regex.Pattern
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max

/**
 * 无障碍规则匹配与字段提取引擎（同时驱动实时无障碍服务与规则编辑器沙盒试跑）。
 */
object A11yRuleEngine {

    private const val MAX_CAPTURED_NODES = 260
    private const val MAX_LEAF_TEXTS = 200
    private const val MAX_LEAF_VISITS = 2000
    private val AMOUNT_CLEAN_REGEX = Pattern.compile("([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
    private val TWO_DECIMAL_PATTERN = Pattern.compile(".*\\.[0-9]{2}$")
    private val REGEX_CACHE = ConcurrentHashMap<String, Pattern>()

    private fun compileCached(regex: String): Pattern {
        REGEX_CACHE[regex]?.let { return it }
        if (REGEX_CACHE.size > 256) REGEX_CACHE.clear()
        val compiled = Pattern.compile(regex)
        REGEX_CACHE[regex] = compiled
        return compiled
    }

    data class MatchResult(
        val rule: A11yRule,
        val amount: Double,
        val txType: Int,
        val remark: String,
        val assetText: String,
        val targetAssetText: String = "",
        val timeMillis: Long,
        val timeRaw: String,
        val fixedCategory: String,
        val shopName: String = "",
        val preferentialCents: Long = 0L,
        val handlingFeeCents: Long = 0L,
        val outIncludeHandlingFee: Boolean = true,
        val interestCents: Long = 0L,
        val multiAccountParts: List<Pair<String, Long>> = emptyList()
    )

    data class TestResult(
        val matched: Boolean,
        val reason: String,
        val result: MatchResult? = null
    )

    /**
     * 将 AccessibilityNodeInfo 树扁平化为结构化快照（只保留含文本/描述/viewId的有效节点）。
     */
    @JvmStatic
    fun captureSnapshot(
        root: AccessibilityNodeInfo?,
        packageName: String,
        appName: String,
        activityName: String
    ): A11yNodeSnapshot {
        val list = ArrayList<CapturedNode>(64)
        val leafTexts = ArrayList<String>(64)
        val visitCounter = IntArray(1)
        if (root != null) {
            traverse(root, 0, list, leafTexts, visitCounter)
        }
        return A11yNodeSnapshot(
            timestamp = System.currentTimeMillis(),
            packageName = packageName,
            appName = appName,
            activityName = activityName,
            nodes = list,
            leafTexts = leafTexts
        )
    }

    private fun traverse(
        node: AccessibilityNodeInfo?,
        depth: Int,
        out: MutableList<CapturedNode>,
        leafTexts: MutableList<String>,
        visitCounter: IntArray
    ) {
        if (node == null || depth > 32) return
        val captureNodes = out.size < MAX_CAPTURED_NODES
        val captureLeaves = leafTexts.size < MAX_LEAF_TEXTS && visitCounter[0] < MAX_LEAF_VISITS
        if (!captureNodes && !captureLeaves) return
        visitCounter[0]++

        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val viewId = node.viewIdResourceName?.trim().orEmpty()
        val cls = node.className?.toString()?.substringAfterLast('.') ?: ""

        // 仅保留含可读文本或无障碍描述的有效节点，过滤纯空布局容器（防止占用配额和干扰点选）
        if (captureNodes && (text.isNotEmpty() || desc.isNotEmpty())) {
            val rect = Rect()
            try {
                node.getBoundsInScreen(rect)
            } catch (_: Throwable) {
            }
            out.add(
                CapturedNode(
                    index = out.size,
                    depth = depth,
                    viewId = viewId,
                    text = text,
                    desc = desc,
                    className = cls,
                    left = rect.left,
                    top = rect.top,
                    right = rect.right,
                    bottom = rect.bottom
                )
            )
        }
        val childCount = node.childCount
        val leavesBefore = leafTexts.size
        if (childCount == 0) {
            if (leafTexts.size < MAX_LEAF_TEXTS) {
                val leaf = text.ifEmpty { desc }
                if (leaf.isNotEmpty()) {
                    leafTexts.add(leaf)
                }
            }
            return
        }
        for (i in 0 until childCount) {
            if (out.size >= MAX_CAPTURED_NODES && (leafTexts.size >= MAX_LEAF_TEXTS || visitCounter[0] >= MAX_LEAF_VISITS)) break
            val child = try {
                node.getChild(i)
            } catch (_: Throwable) {
                null
            }
            if (child != null) {
                traverse(child, depth + 1, out, leafTexts, visitCounter)
            }
        }
        // Preserve accessible opaque containers (e.g. WeChat payment-method button whose
        // children are icon/empty Views while the container itself carries contentDescription).
        if (leafTexts.size == leavesBefore && leafTexts.size < MAX_LEAF_TEXTS) {
            val fallbackLeaf = text.ifEmpty { desc }
            if (fallbackLeaf.isNotEmpty()) {
                leafTexts.add(fallbackLeaf)
            }
        }
    }

    /**
     * 按「优先级降序 → 条件精细度降序」匹配规则集，避免后建的宽泛规则抢占更具体的规则。
     */
    @JvmStatic
    fun matchAndExtract(snapshot: A11yNodeSnapshot, rules: List<A11yRule>): MatchResult? {
        return matchAndExtract(snapshot, rules, null)
    }

    @JvmStatic
    fun matchAndExtract(
        snapshot: A11yNodeSnapshot,
        rules: List<A11yRule>,
        isInCooldown: ((A11yRule, Double) -> Boolean)?
    ): MatchResult? {
        if (snapshot.nodes.isEmpty() || rules.isEmpty()) return null
        val sorted = rules
            .filter { it.enabled && it.packageName.isNotBlank() }
            .sortedWith(
                compareByDescending<A11yRule> { it.priority }
                    .thenByDescending { computeRuleSpecificity(it) }
            )

        for (rule in sorted) {
            val test = testSingleRule(snapshot, rule)
            val res = test.result
            if (test.matched && res != null) {
                if (isInCooldown != null && isInCooldown(rule, res.amount)) {
                    continue
                }
                return res
            }
        }
        return null
    }

    private fun computeRuleSpecificity(rule: A11yRule): Int {
        var score = 0
        if (rule.activityContains.isNotBlank()) score += 30
        score += rule.mustContainTexts.size * 20
        score += rule.mustNotContainTexts.size * 5
        score += when (rule.amountSelector.mode) {
            FieldSelector.MODE_VIEW_ID -> 25
            FieldSelector.MODE_ANCHOR_NEXT -> 20
            FieldSelector.MODE_INDEX -> 15
            else -> 0
        }
        if (rule.remarkSelector.isConfigured()) score += 5
        if (rule.assetSelector.isConfigured()) score += 5
        if (rule.targetAssetSelector.isConfigured()) score += 5
        if (rule.timeSelector.isConfigured()) score += 5
        return score
    }

    /**
     * 单条规则测试（供实时匹配和编辑器沙盒试跑复用，返回详细诊断信息）。
     */
    @JvmStatic
    fun testSingleRule(snapshot: A11yNodeSnapshot, rule: A11yRule): TestResult {
        if (rule.packageName.isBlank()) {
            return TestResult(false, "规则未配置应用包名")
        }
        if (snapshot.packageName != rule.packageName) {
            return TestResult(false, "包名不匹配（快照为 ${snapshot.packageName}）")
        }
        if (rule.activityContains.isNotBlank() &&
            !snapshot.activityName.contains(rule.activityContains, ignoreCase = true)
        ) {
            return TestResult(
                false,
                "页面类名不匹配（需包含「${rule.activityContains}」，当前为「${snapshot.activityName.ifBlank { "未知" }}」）"
            )
        }

        val fullText = buildString {
            for (n in snapshot.nodes) {
                if (n.text.isNotEmpty()) append(n.text).append('\n')
                if (n.desc.isNotEmpty() && n.desc != n.text) append(n.desc).append('\n')
            }
        }

        for (must in rule.mustContainTexts) {
            if (must.isNotBlank() && !fullText.contains(must, ignoreCase = true)) {
                return TestResult(false, "缺少必含文本「$must」")
            }
        }
        for (exclude in rule.mustNotContainTexts) {
            if (exclude.isNotBlank() && fullText.contains(exclude, ignoreCase = true)) {
                return TestResult(false, "命中排除文本「$exclude」")
            }
        }

        // 1. 提取金额（必填）
        val rawAmount = extractField(snapshot.nodes, fullText, rule.amountSelector)
        val parsedAmount = parseAmount(rawAmount)
        if (parsedAmount == null || parsedAmount <= 0.0) {
            return TestResult(
                false,
                "未能提取有效金额（原始匹配：${rawAmount.ifBlank { "空" }}）"
            )
        }

        // 2. 判断交易类型（支出=0 / 收入=1 / 转账=2）
        val txType = when (rule.txTypeMode) {
            A11yRule.TX_TYPE_INCOME -> 1
            A11yRule.TX_TYPE_TRANSFER -> 2
            A11yRule.TX_TYPE_AUTO -> {
                val fullHasTransferKw = rule.transferKeywords.any { kw ->
                    kw.isNotBlank() && fullText.contains(kw, ignoreCase = true)
                }
                val rawHasPlus = rawAmount.trim().startsWith("+")
                val fullHasIncomeKw = rule.incomeKeywords.any { kw ->
                    kw.isNotBlank() && fullText.contains(kw, ignoreCase = true)
                }
                when {
                    fullHasTransferKw -> 2
                    rawHasPlus || fullHasIncomeKw -> 1
                    else -> 0
                }
            }
            else -> 0
        }

        // 3. 提取可选字段：备注、转出/支付资产、转入资产、时间
        val remark = extractField(snapshot.nodes, fullText, rule.remarkSelector).trim()
        val assetText = extractField(snapshot.nodes, fullText, rule.assetSelector).trim()
        val targetAssetText = extractField(snapshot.nodes, fullText, rule.targetAssetSelector).trim()
        val timeRaw = extractField(snapshot.nodes, fullText, rule.timeSelector).trim()
        val timeMillis = parseTimeMillis(timeRaw) ?: snapshot.timestamp

        return TestResult(
            matched = true,
            reason = "匹配成功",
            result = MatchResult(
                rule = rule,
                amount = parsedAmount,
                txType = txType,
                remark = remark,
                assetText = assetText,
                targetAssetText = targetAssetText,
                timeMillis = timeMillis,
                timeRaw = timeRaw,
                fixedCategory = rule.fixedCategory
            )
        )
    }

    private fun extractField(
        nodes: List<CapturedNode>,
        fullText: String,
        selector: FieldSelector
    ): String {
        if (!selector.isConfigured()) return ""
        val raw = when (selector.mode) {
            FieldSelector.MODE_VIEW_ID -> {
                val targetId = selector.value.trim()
                nodes.firstOrNull { n ->
                    n.viewId.isNotEmpty() &&
                        (n.viewId == targetId || n.viewId.endsWith(":id/$targetId") || n.viewId.endsWith(targetId)) &&
                        n.displayText.isNotEmpty()
                }?.displayText.orEmpty()
            }
            FieldSelector.MODE_ANCHOR_NEXT -> extractByAnchor(nodes, selector)
            FieldSelector.MODE_SMART_AMOUNT -> extractSmartAmount(nodes)
            FieldSelector.MODE_SMART_TIME -> extractSmartTime(nodes)
            FieldSelector.MODE_REGEX -> {
                try {
                    val m = compileCached(selector.value).matcher(fullText)
                    if (m.find()) {
                        if (m.groupCount() >= 1) (m.group(1) ?: m.group(0) ?: "") else (m.group(0) ?: "")
                    } else ""
                } catch (_: Throwable) {
                    ""
                }
            }
            FieldSelector.MODE_INDEX -> {
                val idx = selector.value.trim().toIntOrNull()
                if (idx != null && idx in nodes.indices) nodes[idx].displayText else ""
            }
            else -> ""
        }

        if (raw.isEmpty() || selector.extractRegex.isBlank()) return raw.trim()
        return try {
            val m = compileCached(selector.extractRegex).matcher(raw)
            if (m.find()) {
                val extracted = if (m.groupCount() >= 1) (m.group(1) ?: m.group(0)) else m.group(0)
                extracted?.trim().orEmpty()
            } else raw.trim()
        } catch (_: Throwable) {
            raw.trim()
        }
    }

    private fun parseAmount(raw: String): Double? {
        if (raw.isBlank()) return null
        val m = AMOUNT_CLEAN_REGEX.matcher(raw)
        if (!m.find()) return null
        val cleaned = m.group(1)?.replace(",", "") ?: return null
        return cleaned.toDoubleOrNull()
    }

    private fun parseTimeMillis(raw: String): Long? {
        if (raw.isBlank()) return null
        val clean = raw.trim()
        val patterns = listOf(
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "yyyy/MM/dd HH:mm:ss",
            "yyyy/MM/dd HH:mm",
            "yyyy年M月d日 HH:mm:ss",
            "yyyy年M月d日 HH:mm",
            "MM-dd HH:mm:ss",
            "MM-dd HH:mm",
            "M月d日 HH:mm"
        )
        val curYear = Calendar.getInstance().get(Calendar.YEAR)
        val nowMs = System.currentTimeMillis()
        val futureToleranceMs = 24L * 60L * 60L * 1000L
        for (p in patterns) {
            try {
                if (p.contains("yyyy")) {
                    val sdf = SimpleDateFormat(p, Locale.CHINA).apply { isLenient = false }
                    val d = sdf.parse(clean) ?: continue
                    return d.time
                }
                val fmtPattern = if (p.startsWith("M月")) "yyyy年$p" else "yyyy-$p"
                fun parseWithYear(year: Int): Long? {
                    val candidate = if (p.startsWith("M月")) "${year}年$clean" else "$year-$clean"
                    val sdf = SimpleDateFormat(fmtPattern, Locale.CHINA).apply { isLenient = false }
                    return sdf.parse(candidate)?.time
                }
                var parsed = parseWithYear(curYear) ?: continue
                // Yearless timestamps just after New Year belong to the previous year.
                if (parsed > nowMs + futureToleranceMs) {
                    parsed = parseWithYear(curYear - 1) ?: parsed
                }
                return parsed
            } catch (_: Throwable) {
            }
        }
        return null
    }

    /**
     * 增强版锚点定位：
     * 1) 支持用 `|` 分隔多个别名锚点（如 `付款方式|支付方式|付款卡`）；
     * 2) 精确/前缀匹配优先，避免被顶部无关广告文案误截胡；
     * 3) offset == 1 时：优先提取同节点冒号/空格后的值（如 `实付：18.50`）→ 其次按屏幕坐标找同行右侧节点 → 最后按顺序后移；
     * 4) 支持负偏移（如 offset = -1 取锚点上方的大字金额）。
     */
    private fun extractByAnchor(nodes: List<CapturedNode>, selector: FieldSelector): String {
        val aliases = selector.value.split("|", "｜").map { it.trim() }.filter { it.isNotEmpty() }
        if (aliases.isEmpty()) return ""
        val offset = selector.offset.coerceIn(-5, 15).let { if (it == 0) 1 else it }

        for (alias in aliases) {
            val anchorIdx = findBestAnchorIndex(nodes, alias)
            if (anchorIdx < 0) continue
            val anchorNode = nodes[anchorIdx]

            // 1. 同节点合并文本（仅 offset == 1 时启用，如 "付款方式：招商银行" 或 "实付 ¥18.50"）
            if (offset == 1) {
                val inlineVal = extractInlineValueAfterAnchor(anchorNode.displayText, alias)
                if (inlineVal.isNotEmpty()) return inlineVal

                // 2. 屏幕坐标同行右侧匹配（免疫 Compose/ConstraintLayout 布局树乱序）
                if (anchorNode.hasBounds()) {
                    val toleranceY = max(anchorNode.height * 0.85f, 36f)
                    val minLeft = anchorNode.left + (anchorNode.width * 0.4f).toInt()
                    val sameRowRight = nodes
                        .filter { cand ->
                            cand.index != anchorNode.index &&
                                cand.hasBounds() &&
                                cand.displayText.isNotBlank() &&
                                abs(cand.centerY - anchorNode.centerY) <= toleranceY &&
                                cand.left >= minLeft
                        }
                        .minByOrNull { it.left }
                    if (sameRowRight != null) {
                        return sameRowRight.displayText.trim()
                    }
                }
            }

            // 3. 节点顺序前后偏移（支持正偏移与负偏移）
            if (offset > 0) {
                var step = 0
                for (i in (anchorIdx + 1) until nodes.size) {
                    val t = nodes[i].displayText.trim()
                    if (t.isNotEmpty()) {
                        step++
                        if (step == offset) return t
                    }
                }
            } else {
                var step = 0
                val target = -offset
                for (i in (anchorIdx - 1) downTo 0) {
                    val t = nodes[i].displayText.trim()
                    if (t.isNotEmpty()) {
                        step++
                        if (step == target) return t
                    }
                }
            }
        }
        return ""
    }

    private fun findBestAnchorIndex(nodes: List<CapturedNode>, alias: String): Int {
        // 1. 精确匹配（忽略末尾冒号）
        val exact = nodes.indexOfFirst { n ->
            val t = n.displayText.trim().trimEnd(':', '：')
            t.equals(alias, ignoreCase = true)
        }
        if (exact >= 0) return exact

        // 2. 前缀匹配（如 "付款方式：招行"）
        val prefix = nodes.indexOfFirst { n ->
            n.displayText.trim().startsWith(alias, ignoreCase = true)
        }
        if (prefix >= 0) return prefix

        // 3. 包含匹配兜底
        return nodes.indexOfFirst { n ->
            n.displayText.contains(alias, ignoreCase = true)
        }
    }

    private fun extractInlineValueAfterAnchor(text: String, alias: String): String {
        val trimmed = text.trim()
        val idx = trimmed.indexOf(alias, ignoreCase = true)
        if (idx < 0) return ""
        val after = trimmed.substring(idx + alias.length)
            .trimStart(' ', '\t', ':', '：', '-', '—')
            .trim()
        return after
    }

    private val NOISE_AMOUNT_WORDS = listOf(
        "满", "立减", "优惠", "折扣", "已省", "共省", "省", "券", "积分",
        "可用额度", "余额", "预期", "最高", "最低", "起", "折", "返现", "红包可抵"
    )
    private val SMART_AMOUNT_PATTERN = Pattern.compile("([+-]?\\s*[¥￥$]?\\s*[0-9][0-9,]*(?:\\.[0-9]{1,2})?)")
    private val TIME_COLON_PATTERN = Pattern.compile("\\d{1,2}:\\d{2}")

    /**
     * 智能主金额提取：结合货币符号、两位小数、屏幕节点高度（大字号优先）综合打分，
     * 自动屏蔽满减优惠、年份、手机号和订单号。
     */
    private fun extractSmartAmount(nodes: List<CapturedNode>): String {
        var bestRaw = ""
        var bestScore = Int.MIN_VALUE
        val maxH = nodes.maxOfOrNull { it.height }.takeIf { (it ?: 0) > 0 } ?: 1

        for (n in nodes) {
            val txt = n.displayText.trim()
            if (txt.isEmpty() || txt.length > 32) continue
            if (NOISE_AMOUNT_WORDS.any { txt.contains(it) }) continue
            // 排除日期时间格式（如 2026-12-18 10:05），但保留「实付：¥88.50」这类含冒号的金额文本
            if (TIME_COLON_PATTERN.matcher(txt).find() || txt.contains("年") || txt.contains("/")) continue

            val m = SMART_AMOUNT_PATTERN.matcher(txt)
            while (m.find()) {
                val raw = m.group(1)?.trim().orEmpty()
                val num = parseAmount(raw) ?: continue
                if (num <= 0.0 || num >= 500_000.0) continue
                // 排除年份整数
                if (num in 2020.0..2035.0 && num % 1.0 == 0.0 && !raw.contains("¥") && !raw.contains("￥")) continue

                var score = 0
                if (raw.contains("¥") || raw.contains("￥") || raw.contains("$")) score += 40
                if (TWO_DECIMAL_PATTERN.matcher(raw).matches()) score += 28
                else if (raw.contains(".")) score += 12
                if (raw.startsWith("-") || raw.startsWith("+")) score += 10
                if (n.hasBounds()) {
                    // 字号越大（节点越高）得分越高
                    score += ((n.height.toFloat() / maxH.toFloat()) * 45f).toInt()
                }
                if (txt.length <= 12) score += 8

                if (score > bestScore) {
                    bestScore = score
                    bestRaw = raw
                }
            }
        }
        return bestRaw
    }

    private val SMART_TIME_PATTERNS = listOf(
        Pattern.compile("(20[0-9]{2}[-/年][0-9]{1,2}[-/月][0-9]{1,2}日?\\s+[0-9]{1,2}:[0-9]{2}(?::[0-9]{2})?)"),
        Pattern.compile("([0-9]{1,2}[-/月][0-9]{1,2}日?\\s+[0-9]{1,2}:[0-9]{2}(?::[0-9]{2})?)")
    )

    /**
     * 智能交易时间提取：自动扫描全文提取标准日期时间字符串。
     */
    private fun extractSmartTime(nodes: List<CapturedNode>): String {
        for (n in nodes) {
            val txt = n.displayText.trim()
            if (txt.length < 10) continue
            for (p in SMART_TIME_PATTERNS) {
                val m = p.matcher(txt)
                if (m.find()) {
                    return m.group(1)?.trim().orEmpty()
                }
            }
        }
        return ""
    }
}
