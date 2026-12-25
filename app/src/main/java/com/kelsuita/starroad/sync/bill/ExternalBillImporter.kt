package com.kelsuita.starroad.sync.bill

import android.content.Context
import androidx.core.content.edit
import androidx.room.withTransaction
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.domain.Money
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class ExternalBillSource {
    WECHAT,
    ALIPAY,
    GENERIC_CSV,
}

data class ParsedExternalBillRecord(
    val timeMs: Long,
    val detailType: Int, // 0 = expense, 1 = income
    val amountCents: Long,
    val externalAccountName: String,
    val categoryName: String,
    val counterparty: String,
    val remark: String,
)

data class ParsedExternalBill(
    val source: ExternalBillSource,
    val records: List<ParsedExternalBillRecord>,
    val externalAccountNames: List<String>,
    val skippedRows: Int,
)

data class ExternalBillImportResult(
    val importedCount: Int,
    val skippedCount: Int,
)

object ExternalAccountMapStore {
    private const val PREFS = "starroad_import_account_map_prefs"
    private const val KEY_MAP = "external_account_map_json"

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadMappings(ctx: Context): Map<String, Long> {
        val raw = prefs(ctx).getString(KEY_MAP, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val id = obj.optLong(k, 0L)
                    if (k.isNotBlank() && id > 0L) put(k, id)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun saveMappings(ctx: Context, additions: Map<String, Long>) {
        if (additions.isEmpty()) return
        val merged = loadMappings(ctx).toMutableMap()
        additions.forEach { (k, v) ->
            if (k.isNotBlank() && v > 0L) merged[k] = v
        }
        val obj = JSONObject()
        merged.forEach { (k, v) -> obj.put(k, v) }
        prefs(ctx).edit { putString(KEY_MAP, obj.toString()) }
    }

    fun exportRaw(ctx: Context): String? = prefs(ctx).getString(KEY_MAP, null)

    fun importRaw(ctx: Context, raw: String?) {
        prefs(ctx).edit {
            if (raw.isNullOrBlank()) remove(KEY_MAP) else putString(KEY_MAP, raw)
        }
    }

    fun clearMappings(ctx: Context) {
        prefs(ctx).edit { remove(KEY_MAP) }
    }
}

/**
 * Pure parser and Room importer for external CSV bills (WeChat Pay, Alipay, Generic CSV),
 * mirroring Xiaoxing's `ImportAccountActivity` external-account linking workflow.
 */
object ExternalBillImporter {
    private val datePatterns = listOf(
        "yyyy-MM-dd HH:mm:ss",
        "yyyy/MM/dd HH:mm:ss",
        "yyyy-MM-dd HH:mm",
        "yyyy/MM/dd HH:mm",
        "yyyy-MM-dd",
        "yyyy/MM/dd",
    )

    fun decodeText(bytes: ByteArray): String {
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        val utf8 = String(bytes, Charsets.UTF_8)
        // If UTF-8 decoding produces replacement chars, fall back to GBK (standard for Alipay CSV exports)
        if (!utf8.contains('\uFFFD')) return utf8
        val gbk = runCatching { Charset.forName("GB18030") }
            .recoverCatching { Charset.forName("GBK") }
            .getOrDefault(Charsets.UTF_8)
        return String(bytes, gbk)
    }

    fun parseBytes(bytes: ByteArray): ParsedExternalBill = parseCsv(decodeText(bytes))

    fun parseCsv(rawText: String): ParsedExternalBill {
        val lines = rawText.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        var headerIndex = -1
        var headers: List<String> = emptyList()
        var source = ExternalBillSource.GENERIC_CSV

        for (i in lines.indices) {
            val line = lines[i].trim()
            if (line.isEmpty()) continue
            val cols = parseCsvLine(line).map { it.trim().removePrefix("\uFEFF") }
            if (cols.size < 3) continue
            val hasTime = cols.any { it.contains("交易时间") || it.contains("日期") || it.equals("时间", true) }
            val hasAmount = cols.any { it.contains("金额") }
            if (hasTime && hasAmount) {
                headerIndex = i
                headers = cols
                source = when {
                    cols.any { it == "支付方式" } && cols.any { it == "交易类型" } -> ExternalBillSource.WECHAT
                    cols.any { it.contains("收/付款方式") || it.contains("交易分类") } -> ExternalBillSource.ALIPAY
                    else -> ExternalBillSource.GENERIC_CSV
                }
                break
            }
        }

        if (headerIndex < 0) {
            return ParsedExternalBill(
                source = ExternalBillSource.GENERIC_CSV,
                records = emptyList(),
                externalAccountNames = emptyList(),
                skippedRows = 0,
            )
        }

        fun colIdx(vararg names: String): Int {
            for (n in names) {
                val exact = headers.indexOfFirst { it.equals(n, ignoreCase = true) }
                if (exact >= 0) return exact
                val partial = headers.indexOfFirst { it.contains(n, ignoreCase = true) }
                if (partial >= 0) return partial
            }
            return -1
        }

        val timeCol = colIdx("交易时间", "日期", "时间")
        val dirCol = colIdx("收/支", "收支", "类型")
        val amountCol = colIdx("金额")
        val accountCol = colIdx("支付方式", "收/付款方式", "账户", "付款方式")
        val categoryCol = colIdx("交易分类", "分类", "类别", "交易类型")
        val counterpartyCol = colIdx("交易对方", "商家", "商户")
        val goodsCol = colIdx("商品说明", "商品", "备注")
        val statusCol = colIdx("交易状态", "当前状态", "状态")

        val records = mutableListOf<ParsedExternalBillRecord>()
        val accountFreq = LinkedHashMap<String, Int>()
        var skipped = 0

        for (i in (headerIndex + 1) until lines.size) {
            val rawLine = lines[i].trim()
            if (rawLine.isEmpty()) continue
            val cols = parseCsvLine(rawLine).map { it.trim() }
            if (cols.size <= maxOf(timeCol, amountCol)) {
                skipped++
                continue
            }
            if (statusCol in cols.indices) {
                val st = cols[statusCol]
                if (st.contains("关闭") || st.contains("失败") || st.contains("已撤销")) {
                    skipped++
                    continue
                }
            }
            val timeMs = parseTimeMs(cols.getOrNull(timeCol).orEmpty())
            val amountStr = cols.getOrNull(amountCol).orEmpty()
                .replace("¥", "")
                .replace("￥", "")
                .replace(",", "")
                .trim()
            val rawCents = Money.yuanStringToCents(amountStr)
            if (timeMs == null || rawCents == null || rawCents == 0L) {
                skipped++
                continue
            }
            val dirText = cols.getOrNull(dirCol).orEmpty()
            val detailType = when {
                dirText.contains("收入") || dirText.equals("in", true) -> 1
                dirText.contains("支出") || dirText.equals("out", true) -> 0
                dirText.contains("不计收支") || dirText == "/" -> {
                    skipped++
                    continue
                }
                rawCents < 0L -> 0
                else -> 0
            }

            val extAcc = cols.getOrNull(accountCol).orEmpty()
                .ifBlank { if (source == ExternalBillSource.WECHAT) "微信零钱" else if (source == ExternalBillSource.ALIPAY) "支付宝余额" else "默认账户" }
                .let { if (it == "/") "默认账户" else it }
            val cat = cols.getOrNull(categoryCol).orEmpty()
            val counterparty = cols.getOrNull(counterpartyCol).orEmpty().takeIf { it != "/" }.orEmpty()
            val goods = cols.getOrNull(goodsCol).orEmpty().takeIf { it != "/" }.orEmpty()
            val remark = listOf(counterparty, goods)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(" - ")

            accountFreq[extAcc] = (accountFreq[extAcc] ?: 0) + 1
            records += ParsedExternalBillRecord(
                timeMs = timeMs,
                detailType = detailType,
                amountCents = abs(rawCents),
                externalAccountName = extAcc,
                categoryName = cat,
                counterparty = counterparty,
                remark = remark,
            )
        }

        val orderedAccounts = accountFreq.entries
            .sortedByDescending { it.value }
            .map { it.key }

        return ParsedExternalBill(
            source = source,
            records = records,
            externalAccountNames = orderedAccounts,
            skippedRows = skipped,
        )
    }

    /**
     * Suggests local Starroad account IDs for each external account name.
     * Priority: saved user mapping -> card tail 4 digits -> local account name match -> 0L (unlinked).
     */
    fun suggestAccountMappings(
        externalAccountNames: List<String>,
        accounts: List<AccountEntity>,
        savedMappings: Map<String, Long> = emptyMap(),
    ): Map<String, Long> {
        val active = accounts.filter { it.isDeleted == 0 }
        val activeIds = active.mapTo(HashSet()) { it.id }
        val sortedByNameLen = active.sortedByDescending { it.name.length }

        return buildMap {
            for (extName in externalAccountNames) {
                val saved = savedMappings[extName]
                if (saved != null && saved in activeIds) {
                    put(extName, saved)
                    continue
                }
                val byCard = active.firstOrNull { acc ->
                    val tail = acc.cardNum?.trim().orEmpty()
                    tail.length >= 4 && extName.contains(tail.takeLast(4))
                }
                if (byCard != null) {
                    put(extName, byCard.id)
                    continue
                }
                val byName = sortedByNameLen.firstOrNull { acc ->
                    acc.name.length >= 2 && (
                        extName.contains(acc.name, ignoreCase = true) ||
                            acc.name.contains(extName, ignoreCase = true)
                        )
                }
                put(extName, byName?.id ?: 0L)
            }
        }
    }

    suspend fun importIntoDatabase(
        database: StarroadDatabase,
        bookId: Long,
        records: List<ParsedExternalBillRecord>,
        accountMappings: Map<String, Long>,
        fallbackAccountId: Long,
        accounts: List<AccountEntity>,
        currencies: Map<Int, CurrencyEntity>,
        smallCategories: List<CategorySmallEntity>,
        nowMs: Long = System.currentTimeMillis(),
    ): ExternalBillImportResult = withContext(Dispatchers.IO) {
        val book = database.bookDao().getById(bookId)
        val bookCurrencyId = book?.currencyId ?: 0
        val bookRate = currencies[bookCurrencyId]?.rate?.takeIf { it > 0.0 } ?: 1.0
        val accountMap = accounts.associateBy { it.id }

        val expenseSmalls = smallCategories.filter { it.isDeleted == 0 && it.detailType == 0 && it.bookId == bookId }
            .ifEmpty { smallCategories.filter { it.isDeleted == 0 && it.detailType == 0 } }
        val incomeSmalls = smallCategories.filter { it.isDeleted == 0 && it.detailType == 1 && it.bookId == bookId }
            .ifEmpty { smallCategories.filter { it.isDeleted == 0 && it.detailType == 1 } }
        val fallbackExpense = expenseSmalls.firstOrNull()
        val fallbackIncome = incomeSmalls.firstOrNull()
        val bigNameMap = database.categoryDao().getAllBig().associate { it.id to it.name }

        var imported = 0
        var skipped = 0
        val toInsert = mutableListOf<DetailEntity>()

        for (rec in records) {
            val accId = accountMappings[rec.externalAccountName]?.takeIf { it > 0L } ?: fallbackAccountId
            if (accId <= 0L) {
                skipped++
                continue
            }
            val acc = accountMap[accId]
            val accRate = currencies[acc?.currencyId ?: 0]?.rate?.takeIf { it > 0.0 } ?: 1.0
            val catPool = if (rec.detailType == 1) incomeSmalls else expenseSmalls
            val matchedSmall = rec.categoryName.takeIf { it.isNotBlank() }?.let { cn ->
                catPool.firstOrNull { it.name.equals(cn, ignoreCase = true) }
                    ?: catPool.firstOrNull { cn.contains(it.name, ignoreCase = true) || it.name.contains(cn, ignoreCase = true) }
            } ?: if (rec.detailType == 1) fallbackIncome else fallbackExpense

            val baseCents = if (bookCurrencyId == 0) rec.amountCents else Money.convert(rec.amountCents, 1.0, bookRate)
            val accCents = if ((acc?.currencyId ?: 0) == 0) rec.amountCents else Money.convert(rec.amountCents, 1.0, accRate)

            toInsert += DetailEntity(
                bookId = bookId,
                detailType = rec.detailType,
                timeMs = rec.timeMs,
                amountCents = rec.amountCents,
                currencyId = 0,
                currencyAmountCents = rec.amountCents,
                accountAmountCents = accCents,
                accountAmount2Cents = 0L,
                baseCurrencyAmountCents = baseCents,
                bigTypeId = matchedSmall?.bigTypeId ?: 0L,
                bigTypeName = matchedSmall?.let { bigNameMap[it.bigTypeId] }.orEmpty(),
                smallTypeId = matchedSmall?.id ?: 0L,
                smallTypeName = matchedSmall?.name ?: rec.categoryName,
                accountId = accId,
                remark = rec.remark.ifBlank { null },
                lastUpdateTimeMs = nowMs,
                createdAtMs = nowMs,
            )
            imported++
        }

        if (toInsert.isNotEmpty()) {
            database.withTransaction {
                database.detailDao().insertDetails(toInsert)
            }
        }
        ExternalBillImportResult(importedCount = imported, skippedCount = skipped)
    }

    internal fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                c == ',' && !inQuotes -> {
                    out += sb.toString()
                    sb.setLength(0)
                }
                else -> sb.append(c)
            }
            i++
        }
        out += sb.toString()
        return out
    }

    private fun parseTimeMs(raw: String): Long? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        for (pattern in datePatterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.CHINA).apply { isLenient = false }.parse(clean)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }
}
