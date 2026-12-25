package com.kelsuita.starroad.data

import android.content.Context
import androidx.core.content.edit
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.domain.Money
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class CreditAnnualFeeConfig(
    val annualFeeCents: Long = 0L,
    val waiveTargetCount: Int = 0,
    val waiveTargetAmountCents: Long = 0L,
)

@Serializable
data class AccountBalanceAlertConfig(
    val enabled: Boolean = false,
    val minBalanceCents: Long? = null,
    val maxBalanceCents: Long? = null,
)

/**
 * Local persistence for per-account credit annual-fee tracking and balance threshold alerts,
 * plus pure 12-month balance & net-assets historical trend calculators.
 */
object AccountExtrasStore {
    private const val PREFS = "starroad_account_extras_prefs"
    private const val KEY_FEE_PREFIX = "credit_fee_"
    private const val KEY_ALERT_PREFIX = "balance_alert_"
    private val json = Json { ignoreUnknownKeys = true }

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadCreditFee(ctx: Context, accountId: Long): CreditAnnualFeeConfig {
        val raw = prefs(ctx).getString("$KEY_FEE_PREFIX$accountId", null) ?: return CreditAnnualFeeConfig()
        return runCatching { json.decodeFromString<CreditAnnualFeeConfig>(raw) }.getOrDefault(CreditAnnualFeeConfig())
    }

    fun saveCreditFee(ctx: Context, accountId: Long, config: CreditAnnualFeeConfig) {
        prefs(ctx).edit { putString("$KEY_FEE_PREFIX$accountId", json.encodeToString(config)) }
    }

    fun loadBalanceAlert(ctx: Context, accountId: Long): AccountBalanceAlertConfig {
        val raw = prefs(ctx).getString("$KEY_ALERT_PREFIX$accountId", null) ?: return AccountBalanceAlertConfig()
        return runCatching { json.decodeFromString<AccountBalanceAlertConfig>(raw) }.getOrDefault(AccountBalanceAlertConfig())
    }

    fun saveBalanceAlert(ctx: Context, accountId: Long, config: AccountBalanceAlertConfig) {
        prefs(ctx).edit { putString("$KEY_ALERT_PREFIX$accountId", json.encodeToString(config)) }
    }

    fun exportAll(ctx: Context): Map<String, String> =
        prefs(ctx).all.entries.mapNotNull { (k, v) ->
            (v as? String)?.let { k to it }
        }.toMap()

    fun importAll(ctx: Context, values: Map<String, String>) {
        prefs(ctx).edit {
            clear()
            values.forEach { (k, v) -> putString(k, v) }
        }
    }

    fun clearAll(ctx: Context) {
        prefs(ctx).edit { clear() }
    }

    /**
     * Computes end-of-month balance snapshots for [accountId] over the trailing [months] months
     * by walking backward from [currentBalanceCents].
     */
    fun computeAccountMonthlyTrend(
        accountId: Long,
        currentBalanceCents: Long,
        allDetails: List<DetailEntity>,
        months: Int = 12,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<Pair<String, Long>> {
        val curYm = YearMonth.from(Instant.ofEpochMilli(nowMs).atZone(zoneId))
        val monthList = (months - 1 downTo 0).map { curYm.minusMonths(it.toLong()) }
        val rel = allDetails.filter {
            it.isDeleted == 0 && it.isPre == 0 && (it.accountId == accountId || it.account2Id == accountId)
        }
        // Group net delta per YearMonth
        val deltaByYm = HashMap<YearMonth, Long>()
        for (d in rel) {
            val ym = YearMonth.from(Instant.ofEpochMilli(d.timeMs).atZone(zoneId))
            var delta = 0L
            if (d.accountId == accountId) {
                delta += when (d.detailType) {
                    1, 4 -> d.accountAmountCents
                    0, 2, 3 -> -d.accountAmountCents
                    else -> 0L
                }
            }
            if (d.detailType in 2..3 && d.account2Id == accountId) {
                delta += d.accountAmount2Cents
            }
            deltaByYm[ym] = (deltaByYm[ym] ?: 0L) + delta
        }
        // Walk backwards from current month
        val snapshots = LongArray(monthList.size)
        var running = currentBalanceCents
        for (i in monthList.lastIndex downTo 0) {
            snapshots[i] = running
            running -= (deltaByYm[monthList[i]] ?: 0L)
        }
        return monthList.mapIndexed { idx, ym -> "${ym.monthValue}月" to snapshots[idx] }
    }

    /**
     * Computes trailing [months]-month net-assets trend across all active net-asset accounts.
     */
    fun computeNetAssetsMonthlyTrend(
        accounts: List<AccountEntity>,
        currentNetAssetsCents: Long,
        allDetails: List<DetailEntity>,
        months: Int = 12,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<Pair<String, Long>> {
        val includedIds = accounts.filter { it.isDeleted == 0 && it.isRecordNetAssets != 0 }.mapTo(HashSet()) { it.id }
        val curYm = YearMonth.from(Instant.ofEpochMilli(nowMs).atZone(zoneId))
        val monthList = (months - 1 downTo 0).map { curYm.minusMonths(it.toLong()) }
        val deltaByYm = HashMap<YearMonth, Long>()
        for (d in allDetails) {
            if (d.isDeleted != 0 || d.isPre != 0) continue
            val ym = YearMonth.from(Instant.ofEpochMilli(d.timeMs).atZone(zoneId))
            var delta = 0L
            if (d.accountId in includedIds) {
                delta += when (d.detailType) {
                    1, 4 -> d.baseCurrencyAmountCents
                    0, 2, 3 -> -d.baseCurrencyAmountCents
                    else -> 0L
                }
            }
            if (d.detailType in 2..3 && d.account2Id in includedIds) {
                delta += d.baseCurrencyAmountCents
            }
            deltaByYm[ym] = (deltaByYm[ym] ?: 0L) + delta
        }
        val snapshots = LongArray(monthList.size)
        var running = currentNetAssetsCents
        for (i in monthList.lastIndex downTo 0) {
            snapshots[i] = running
            running -= (deltaByYm[monthList[i]] ?: 0L)
        }
        return monthList.mapIndexed { idx, ym -> "${ym.monthValue}月" to snapshots[idx] }
    }

    fun computeAssetsLiabilitiesMonthlyTrend(
        accounts: List<AccountEntity>,
        balances: Map<Long, Long>,
        currencies: Map<Int, CurrencyEntity>,
        baseCurrencyId: Int,
        allDetails: List<DetailEntity>,
        months: Int = 12,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Triple<List<Pair<String, Long>>, List<Pair<String, Long>>, List<Pair<String, Long>>> {
        val baseRate = currencies[baseCurrencyId]?.rate?.takeIf { it > 0.0 } ?: 1.0
        val curYm = YearMonth.from(Instant.ofEpochMilli(nowMs).atZone(zoneId))
        val monthList = (months - 1 downTo 0).map { curYm.minusMonths(it.toLong()) }
        val assetSums = LongArray(monthList.size)
        val liabilitySums = LongArray(monthList.size)
        val included = accounts.filter { it.isDeleted == 0 && it.isRecordNetAssets != 0 }
        for (a in included) {
            val accRate = currencies[a.currencyId]?.rate?.takeIf { it > 0.0 } ?: 1.0
            val deltaByYm = HashMap<YearMonth, Long>()
            for (d in allDetails) {
                if (d.isDeleted != 0 || d.isPre != 0) continue
                if (d.accountId != a.id && !(d.detailType in 2..3 && d.account2Id == a.id)) continue
                val ym = YearMonth.from(Instant.ofEpochMilli(d.timeMs).atZone(zoneId))
                var delta = 0L
                if (d.accountId == a.id) {
                    delta += when (d.detailType) {
                        1, 4 -> d.accountAmountCents
                        0, 2, 3 -> -d.accountAmountCents
                        else -> 0L
                    }
                }
                if (d.detailType in 2..3 && d.account2Id == a.id) {
                    delta += d.accountAmount2Cents
                }
                deltaByYm[ym] = (deltaByYm[ym] ?: 0L) + delta
            }
            var running = balances[a.id] ?: 0L
            for (i in monthList.lastIndex downTo 0) {
                val baseBal = Money.convert(running, accRate, baseRate)
                if (baseBal >= 0L || (a.type != 2 && a.type != 7)) {
                    assetSums[i] += baseBal
                } else {
                    liabilitySums[i] += -baseBal
                }
                running -= (deltaByYm[monthList[i]] ?: 0L)
            }
        }
        val labels = monthList.map { "${it.monthValue}月" }
        val assets = labels.mapIndexed { idx, label -> label to assetSums[idx] }
        val liabilities = labels.mapIndexed { idx, label -> label to liabilitySums[idx] }
        val net = labels.mapIndexed { idx, label -> label to (assetSums[idx] - liabilitySums[idx]) }
        return Triple(assets, liabilities, net)
    }

    fun currentYearCreditUsage(
        accountId: Long,
        allDetails: List<DetailEntity>,
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Pair<Int, Long> {
        val year = LocalDate.ofInstant(Instant.ofEpochMilli(nowMs), zoneId).year
        var count = 0
        var sum = 0L
        for (d in allDetails) {
            if (d.isDeleted != 0 || d.isPre != 0 || d.detailType != 0 || d.accountId != accountId) continue
            val dYear = LocalDate.ofInstant(Instant.ofEpochMilli(d.timeMs), zoneId).year
            if (dYear == year) {
                count++
                sum += d.accountAmountCents
            }
        }
        return count to sum
    }
}
