package com.kelsuita.starroad.data

import kotlinx.serialization.Serializable

object HomeModuleIds {
    const val DETAIL_LIST = "detail_list"
    const val BUDGET = "budget"
    const val QUICK_ENTRY = "quick_entry"
    const val EXPENSE_CHART = "expense_chart"
    const val INCOME_CHART = "income_chart"
    const val COMPARE_CHART = "compare_chart"
    const val REPORT_SUMMARY = "report_summary"
    const val TODAY_CALENDAR = "today_calendar"
    const val OTHER = "other"

    val activeModules: List<String> = listOf(
        TODAY_CALENDAR,
        QUICK_ENTRY,
        BUDGET,
        EXPENSE_CHART,
        INCOME_CHART,
        COMPARE_CHART,
        REPORT_SUMMARY,
        DETAIL_LIST,
    )

    val defaultOrder: List<String> = activeModules
}

object HomeQuickEntryIds {
    const val BUDGET = "budget"
    const val TEMPLATE = "template"
    const val CYCLE = "cycle"
    const val REIMBURSE = "reimburse"
    const val PRE = "pre"
    const val SEARCH = "search"
    const val CALENDAR = "calendar"
    const val DETAIL_LIST = "detail_list"
    const val ACCOUNT_CHART = "account_chart"
    const val BACKUP = "backup"
    const val ADD_DETAIL = "add_detail"
    const val RECYCLE = "recycle"
    const val SETTINGS = "settings"
    const val DRAFT = "draft"
    const val SHOP = "shop"

    /** Old default list used before pending-reimburse / receivable entries were merged into quick entries. */
    val legacyDefaultEntries: List<String> = listOf(BUDGET, TEMPLATE, CYCLE, REIMBURSE, PRE)
    val defaultEntries: List<String> = listOf(REIMBURSE, PRE, DRAFT, SHOP)
    val all: List<String> = listOf(
        REIMBURSE, PRE, DRAFT, SHOP, BUDGET, TEMPLATE, CYCLE, SEARCH, CALENDAR,
        DETAIL_LIST, ACCOUNT_CHART, BACKUP, ADD_DETAIL, RECYCLE, SETTINGS,
    )
}

@Serializable
data class HomeCustomConfig(
    val coverTextDark: Boolean = false,
    val metric1Id: Int = 5, // MONTH_BALANCE
    val metric2Id: Int = 4, // MONTH_INCOME
    val metric3Id: Int = 3, // MONTH_EXPENSE
    val recentCount: Int = 4, // 4, 5, 6
    val pullRefreshAction: Int = 0, // 0 refresh, 1 backup, 2 auto backup, 3 create, 4 detail list
    val showQuickEntry: Boolean = true,
    val showBudgetCard: Boolean = true,
    val showExpenseChart: Boolean = false,
    val showIncomeChart: Boolean = false,
    val showCompareChart: Boolean = false,
    val showReportSummary: Boolean = false,
    val hideBudgetMore: Boolean = false,
    val coverClickToBook: Boolean = false,
    val etaBookPicker: Boolean = false,
    val etaLargeTitle: Boolean = false,
    val moduleOrder: List<String> = HomeModuleIds.defaultOrder,
    val quickEntries: List<String> = HomeQuickEntryIds.defaultEntries,
)

@Serializable
data class DetailListStyleConfig(
    val showCheckState: Boolean = false,
    val showAccount: Boolean = true,
    val showRemark: Boolean = true,
    val remarkSingleLine: Boolean = false,
    val showTag: Boolean = true,
    val useThousandSeparator: Boolean = true,
    val showBigCategory: Boolean = false,
    val showMember: Boolean = false,
    val showShop: Boolean = true,
    val showImage: Boolean = true,
)

@Serializable
data class DividerConfig(
    val enabled: Boolean = false,
    val detailDividers: Boolean = false,
    val budgetDividers: Boolean = false,
    val accountDividers: Boolean = false,
    val reportDividers: Boolean = false,
    val otherOptionDividers: Boolean = false,
    /** When true, horizontal dividers span the full container width instead of inset 16.dp on both sides. */
    val fullWidth: Boolean = false,
) {
    val showDetail: Boolean get() = enabled && detailDividers
    val showBudget: Boolean get() = enabled && budgetDividers
    val showAccount: Boolean get() = enabled && accountDividers
    val showReport: Boolean get() = enabled && reportDividers
    val showOtherOption: Boolean get() = enabled && otherOptionDividers
}

@Serializable
data class DataDisplayConfig(
    val detailStyle: DetailListStyleConfig = DetailListStyleConfig(),
    val dividers: DividerConfig = DividerConfig(),
    val hideSystemDetails: Boolean = true,
    val showRecordTime: Boolean = true,
    val shortDate: Boolean = true,
    val showSettingsIcons: Boolean = true,
    val calendarWeekStart: Int = 1, // 1=Mon .. 7=Sun
    val navOrderPreset: Int = 0, // 0: home-accounts-chart, 1: home-chart-accounts, 2: accounts-home-chart
)

@Serializable
data class FeatureSwitches(
    val budget: Boolean = true,
    val tag: Boolean = true,
    val member: Boolean = true,
    val shop: Boolean = true,
    val multiBook: Boolean = true,
    val multiCurrency: Boolean = true,
    val expenseDiscount: Boolean = true,
    val incomeBigCategory: Boolean = false,
)

object ChartCardIds {
    const val EXPENSE = "expense"
    const val INCOME = "income"
    const val COMPARE = "compare"
    const val SUMMARY = "summary"

    val defaultOrder: List<String> = listOf(EXPENSE, INCOME, COMPARE, SUMMARY)
}

@Serializable
data class ChartHomeConfig(
    val showSummary: Boolean = false,
    val showTagNone: Boolean = true,
    val showShopNone: Boolean = true,
    val cardOrder: List<String> = ChartCardIds.defaultOrder,
    /** Fold report-page amounts of 1000.00+ into k/w; false keeps the full grouped number. */
    val compactLargeAmounts: Boolean = true,
)

@Serializable
data class DisplaySettings(
    val home: HomeCustomConfig = HomeCustomConfig(),
    val dataDisplay: DataDisplayConfig = DataDisplayConfig(),
    val features: FeatureSwitches = FeatureSwitches(),
    val chart: ChartHomeConfig = ChartHomeConfig(),
)

@Serializable
data class ReminderSettings(
    val dailyEnabled: Boolean = false,
    val dailyHour: Int = 20,
    val creditRepayEnabled: Boolean = true,
    val creditRepayHour: Int = 6,
    val borrowDueEnabled: Boolean = true,
    val borrowDueHour: Int = 6,
    val updateNotifications: Boolean = true,
    val persistentQuickBarEnabled: Boolean = false,
    val persistentQuickBarMode: Int = 0, // 0: today, 1: month, 2: simple
)

@Serializable
data class ExtensionSettings(
    val urlSchemeEnabled: Boolean = false,
    val excludeFromRecents: Boolean = false,
)

/** Reorders base tabs 0(home), 1(accounts), 2(chart) while keeping 3(more) fixed rightmost. */
fun navTabOrderForPreset(preset: Int): List<Int> = when (preset) {
    1 -> listOf(0, 2, 1, 3)
    2 -> listOf(1, 0, 2, 3)
    else -> listOf(0, 1, 2, 3)
}
