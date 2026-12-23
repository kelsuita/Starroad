package com.kelsuita.starroad.domain

import com.kelsuita.starroad.data.db.DetailEntity
import java.time.ZoneId

/**
 * All 24 configurable header metrics for the Home cover card (matching original `DataConfig`).
 * Default trio: [MONTH_BALANCE] (5), [MONTH_INCOME] (4), [MONTH_EXPENSE] (3).
 */
enum class HomeMetric(val id: Int, val labelKey: String) {
    TODAY_EXPENSE(0, "home.metric.today_expense"),
    TODAY_INCOME(1, "home.metric.today_income"),
    TODAY_BALANCE(2, "home.metric.today_balance"),
    MONTH_EXPENSE(3, "home.metric.month_expense"),
    MONTH_INCOME(4, "home.metric.month_income"),
    MONTH_BALANCE(5, "home.metric.month_balance"),
    YEAR_EXPENSE(6, "home.metric.year_expense"),
    YEAR_INCOME(7, "home.metric.year_income"),
    YEAR_BALANCE(8, "home.metric.year_balance"),
    WEEK_EXPENSE(9, "home.metric.week_expense"),
    WEEK_INCOME(10, "home.metric.week_income"),
    WEEK_BALANCE(11, "home.metric.week_balance"),
    TODAY_BUDGET(12, "home.metric.today_budget"),
    REMAINING_BUDGET(13, "home.metric.remaining_budget"),
    REMAINING_DAILY_BUDGET(14, "home.metric.remaining_daily_budget"),
    DAILY_AVG_EXPENSE(15, "home.metric.daily_avg_expense"),
    DAILY_AVG_INCOME(16, "home.metric.daily_avg_income"),
    DAILY_AVG_BALANCE(17, "home.metric.daily_avg_balance"),
    NET_ASSETS(18, "home.metric.net_assets"),
    TOTAL_ASSETS(19, "home.metric.total_assets"),
    TOTAL_LIABILITIES(20, "home.metric.total_liabilities"),
    ALL_EXPENSE(21, "home.metric.all_expense"),
    ALL_INCOME(22, "home.metric.all_income"),
    ALL_BALANCE(23, "home.metric.all_balance"),
    ;

    companion object {
        fun fromId(id: Int): HomeMetric = entries.firstOrNull { it.id == id } ?: MONTH_BALANCE
    }
}

data class HomePeriodTotals(
    val incomeCents: Long = 0L,
    val expenseCents: Long = 0L,
) {
    val balanceCents: Long get() = incomeCents - expenseCents
}

object HomeSummaryCalculator {
    private fun countsForSummary(d: DetailEntity): Boolean =
        d.isDeleted == 0 &&
            d.isPre == 0 &&
            d.isNotInclude == 0 &&
            d.bx == 0 &&
            (d.detailType == 0 || d.detailType == 1)

    private fun netAmountCents(d: DetailEntity): Long =
        d.amountCents - d.refundAmountCents

    fun sumRange(details: List<DetailEntity>, range: PeriodRange?): HomePeriodTotals {
        var income = 0L
        var expense = 0L
        for (d in details) {
            if (!countsForSummary(d)) continue
            if (range != null && !range.contains(d.timeMs)) continue
            val net = netAmountCents(d)
            if (d.detailType == 0) expense += net else income += net
        }
        return HomePeriodTotals(incomeCents = income, expenseCents = expense)
    }

    fun metricValue(
        metric: HomeMetric,
        bookDetails: List<DetailEntity>,
        netAssets: NetAssetsSummary,
        nowMs: Long,
        monthStart: Int = 1,
        weekStart: Int = 1,
        zoneId: ZoneId = ZoneId.systemDefault(),
        defaultBudget: BudgetProgress? = null,
    ): Long {
        return when (metric) {
            HomeMetric.TODAY_EXPENSE -> sumRange(bookDetails, DatePeriods.dayRange(nowMs, zoneId)).expenseCents
            HomeMetric.TODAY_INCOME -> sumRange(bookDetails, DatePeriods.dayRange(nowMs, zoneId)).incomeCents
            HomeMetric.TODAY_BALANCE -> sumRange(bookDetails, DatePeriods.dayRange(nowMs, zoneId)).balanceCents
            HomeMetric.WEEK_EXPENSE -> sumRange(bookDetails, DatePeriods.weekRange(nowMs, weekStart, zoneId)).expenseCents
            HomeMetric.WEEK_INCOME -> sumRange(bookDetails, DatePeriods.weekRange(nowMs, weekStart, zoneId)).incomeCents
            HomeMetric.WEEK_BALANCE -> sumRange(bookDetails, DatePeriods.weekRange(nowMs, weekStart, zoneId)).balanceCents
            HomeMetric.MONTH_EXPENSE -> sumRange(bookDetails, DatePeriods.monthRange(nowMs, monthStart, zoneId)).expenseCents
            HomeMetric.MONTH_INCOME -> sumRange(bookDetails, DatePeriods.monthRange(nowMs, monthStart, zoneId)).incomeCents
            HomeMetric.MONTH_BALANCE -> sumRange(bookDetails, DatePeriods.monthRange(nowMs, monthStart, zoneId)).balanceCents
            HomeMetric.YEAR_EXPENSE -> sumRange(bookDetails, DatePeriods.yearRange(nowMs, monthStart, zoneId)).expenseCents
            HomeMetric.YEAR_INCOME -> sumRange(bookDetails, DatePeriods.yearRange(nowMs, monthStart, zoneId)).incomeCents
            HomeMetric.YEAR_BALANCE -> sumRange(bookDetails, DatePeriods.yearRange(nowMs, monthStart, zoneId)).balanceCents
            HomeMetric.TODAY_BUDGET -> defaultBudget?.todayUsedCents ?: 0L
            HomeMetric.REMAINING_BUDGET -> defaultBudget?.remainingCents ?: 0L
            HomeMetric.REMAINING_DAILY_BUDGET -> defaultBudget?.dailyAvailableCents ?: 0L
            HomeMetric.DAILY_AVG_EXPENSE -> {
                val range = DatePeriods.monthRange(nowMs, monthStart, zoneId)
                val days = DatePeriods.elapsedDaysInPeriod(range, nowMs, zoneId)
                sumRange(bookDetails, range).expenseCents / days
            }
            HomeMetric.DAILY_AVG_INCOME -> {
                val range = DatePeriods.monthRange(nowMs, monthStart, zoneId)
                val days = DatePeriods.elapsedDaysInPeriod(range, nowMs, zoneId)
                sumRange(bookDetails, range).incomeCents / days
            }
            HomeMetric.DAILY_AVG_BALANCE -> {
                val range = DatePeriods.monthRange(nowMs, monthStart, zoneId)
                val days = DatePeriods.elapsedDaysInPeriod(range, nowMs, zoneId)
                sumRange(bookDetails, range).balanceCents / days
            }
            HomeMetric.NET_ASSETS -> netAssets.netAssetsCents
            HomeMetric.TOTAL_ASSETS -> netAssets.totalAssetsCents
            HomeMetric.TOTAL_LIABILITIES -> netAssets.totalLiabilitiesCents
            HomeMetric.ALL_EXPENSE -> sumRange(bookDetails, null).expenseCents
            HomeMetric.ALL_INCOME -> sumRange(bookDetails, null).incomeCents
            HomeMetric.ALL_BALANCE -> sumRange(bookDetails, null).balanceCents
        }
    }
}
