package com.kelsuita.starroad.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import com.kelsuita.starroad.BuildConfig
import com.kelsuita.starroad.StarroadRoute
import com.kelsuita.starroad.data.AccountingSettings
import com.kelsuita.starroad.data.AppLanguage
import com.kelsuita.starroad.data.AppLockSettings
import com.kelsuita.starroad.data.AppUpdates
import com.kelsuita.starroad.data.Appearance
import com.kelsuita.starroad.data.DisplaySettings
import com.kelsuita.starroad.data.ExtensionSettings
import com.kelsuita.starroad.data.FeatureSwitches
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.ReminderSettings
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.ImportLogEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.SettingsSearchEntry
import com.kelsuita.starroad.sync.lch.LchImportRepository
import top.yukonga.miuix.kmp.nav.core.NavEntryBuilder
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection

/**
 * Secondary root routes rendered inside the right pane of [TabletSettingsScreen]
 * and directly pushed onto the compact NavDisplay back stack (§5.6).
 */
internal val SETTINGS_SECONDARY_ROOTS: Set<StarroadRoute> = setOf(
    StarroadRoute.BookData,
    StarroadRoute.ThemeSettings,
    StarroadRoute.AccountingSettings,
    StarroadRoute.ChartSettings,
    StarroadRoute.Notifications,
    StarroadRoute.AppLock,
    StarroadRoute.Extension,
    StarroadRoute.Backup,
    StarroadRoute.RecycleBin,
    StarroadRoute.About,
    StarroadRoute.DeveloperOptions,
)

/**
 * Returns the secondary root module that owns [route], or null if [route] is itself
 * a secondary root or not a settings detail route.
 */
internal fun settingsParentRoot(route: StarroadRoute): StarroadRoute? = when (route) {
    StarroadRoute.BookManage,
    is StarroadRoute.CategoryManage,
    StarroadRoute.TagManage,
    StarroadRoute.ShopManage,
    StarroadRoute.MemberManage,
    StarroadRoute.CurrencyManage,
    -> StarroadRoute.BookData

    StarroadRoute.CustomFont,
    StarroadRoute.NavBarSettings,
    StarroadRoute.CustomHome,
    StarroadRoute.DetailListStyle,
    StarroadRoute.FeatureSwitches,
    -> StarroadRoute.ThemeSettings

    StarroadRoute.CreatePreferences,
    StarroadRoute.RemarkSettings,
    StarroadRoute.CommonRemarkManage,
    StarroadRoute.ActionOptions,
    StarroadRoute.ReimbursementSettings,
    StarroadRoute.LinkSettings,
    -> StarroadRoute.AccountingSettings

    StarroadRoute.CustomChartHome,
    -> StarroadRoute.ChartSettings

    StarroadRoute.LocalBackup,
    StarroadRoute.WebDavBackup,
    -> StarroadRoute.Backup

    StarroadRoute.UrlSchemeDocs,
    StarroadRoute.AutoAccounting,
    -> StarroadRoute.Extension

    StarroadRoute.Contributors,
    StarroadRoute.Credits,
    -> StarroadRoute.About

    else -> null
}

/** Resolves the top-level directory entry to highlight for any settings route. */
internal fun settingsEffectiveRoot(route: StarroadRoute): StarroadRoute? =
    if (route in SETTINGS_SECONDARY_ROOTS) route else settingsParentRoot(route)

/** True iff [route] belongs to the settings detail hierarchy (secondary or deeper). */
internal fun isSettingsDetailRoute(route: StarroadRoute): Boolean =
    settingsEffectiveRoot(route) != null

/**
 * Canonical navigation stack from a secondary root down to [target].
 * Used by settings search and compact/wide pane-stack synchronization.
 */
internal fun settingsRouteChain(target: StarroadRoute): List<StarroadRoute> = when (target) {
    in SETTINGS_SECONDARY_ROOTS -> listOf(target)
    StarroadRoute.RemarkSettings -> listOf(
        StarroadRoute.AccountingSettings,
        StarroadRoute.CreatePreferences,
        StarroadRoute.RemarkSettings,
    )
    StarroadRoute.CommonRemarkManage -> listOf(
        StarroadRoute.AccountingSettings,
        StarroadRoute.CreatePreferences,
        StarroadRoute.RemarkSettings,
        StarroadRoute.CommonRemarkManage,
    )
    StarroadRoute.ActionOptions -> listOf(
        StarroadRoute.AccountingSettings,
        StarroadRoute.CreatePreferences,
        StarroadRoute.ActionOptions,
    )
    else -> {
        val parent = settingsParentRoot(target)
        if (parent != null) listOf(parent, target) else listOf(target)
    }
}

/** Localized page title for every route in the settings hierarchy. */
internal fun settingsPageTitle(route: StarroadRoute): String = when (route) {
    StarroadRoute.SettingsRoot -> tr("settings.title")
    StarroadRoute.BookData -> tr("settings.book_data")
    StarroadRoute.BookManage -> tr("book.manage.title")
    is StarroadRoute.CategoryManage -> tr("settings.book_data")
    StarroadRoute.TagManage -> tr("book_data.tags")
    StarroadRoute.ShopManage -> tr("book_data.shops")
    StarroadRoute.MemberManage -> tr("book_data.members")
    StarroadRoute.CurrencyManage -> tr("book_data.currency_manage")
    StarroadRoute.ThemeSettings -> tr("settings.theme")
    StarroadRoute.CustomFont -> tr("theme.font")
    StarroadRoute.NavBarSettings -> tr("settings.navigation")
    StarroadRoute.CustomHome -> tr("custom_home.title")
    StarroadRoute.DetailListStyle -> tr("detail_style.title")
    StarroadRoute.FeatureSwitches -> tr("features.title")
    StarroadRoute.AccountingSettings -> tr("settings.accounting")
    StarroadRoute.CreatePreferences -> tr("acct_pref.title")
    StarroadRoute.RemarkSettings -> tr("acct_remark.title")
    StarroadRoute.CommonRemarkManage -> tr("acct_remark.manage_common")
    StarroadRoute.ActionOptions -> tr("acct_action.title")
    StarroadRoute.ReimbursementSettings -> tr("acct_reimburse.title")
    StarroadRoute.LinkSettings -> tr("acct_link.title")
    StarroadRoute.ChartSettings -> tr("settings.chart")
    StarroadRoute.CustomChartHome -> tr("chart.settings.home")
    StarroadRoute.Notifications -> tr("settings.notifications")
    StarroadRoute.AppLock -> tr("settings.security")
    StarroadRoute.Extension -> tr("settings.extension")
    StarroadRoute.UrlSchemeDocs -> tr("ext.url_scheme_docs")
    StarroadRoute.AutoAccounting -> tr("more.auto_accounting")
    StarroadRoute.Backup -> tr("settings.backup")
    StarroadRoute.LocalBackup -> tr("backup.local_title")
    StarroadRoute.WebDavBackup -> tr("backup.cloud_title")
    StarroadRoute.RecycleBin -> tr("settings.recycle")
    StarroadRoute.About -> tr("settings.about")
    StarroadRoute.Contributors -> tr("about.contributors")
    StarroadRoute.Credits -> tr("about.credits")
    StarroadRoute.DeveloperOptions -> tr("settings.developer_options")
    else -> tr("settings.title")
}

/**
 * Dynamic settings search index gated by [developerMode] and [features].
 * Never includes Stage 3 unimplemented items (e.g. exclude-from-recents).
 */
internal fun buildSettingsSearchIndex(
    developerMode: Boolean,
    features: FeatureSwitches,
): List<SettingsSearchEntry<StarroadRoute>> = buildList {
    val rootTitle = tr("settings.title")
    val bookDataTitle = tr("settings.book_data")
    val themeTitle = tr("settings.theme")
    val navTitle = tr("settings.navigation")
    val customHomeTitle = tr("custom_home.title")
    val acctTitle = tr("settings.accounting")
    val acctPrefTitle = tr("acct_pref.title")
    val chartTitle = tr("settings.chart")
    val notifyTitle = tr("settings.notifications")
    val securityTitle = tr("settings.security")
    val extTitle = tr("settings.extension")
    val backupTitle = tr("settings.backup")
    val aboutTitle = tr("settings.about")

    // Book & master data
    add(
        SettingsSearchEntry(
            key = "dir.book_data",
            title = bookDataTitle,
            subtitle = rootTitle,
            keywords = listOf("账本", "基础资料", "分类", "标签", "成员", "商家", "币种", "book"),
            route = StarroadRoute.BookData,
        ),
    )
    if (features.budget) {
        add(
            SettingsSearchEntry(
                key = "dir.budget_manage",
                title = tr("more.budget"),
                subtitle = rootTitle,
                keywords = listOf("预算", "预算管理", "添加预算", "新建预算", "支出预算", "收入目标", "budget"),
                route = StarroadRoute.BudgetList,
            ),
        )
    }
    add(
        SettingsSearchEntry(
            key = "book.manage",
            title = tr("book.manage.title"),
            subtitle = bookDataTitle,
            keywords = listOf("新建账本", "切换账本", "本位币", "封面", "多账本", "book"),
            route = StarroadRoute.BookManage,
        ),
    )
    add(
        SettingsSearchEntry(
            key = "book_data.category_expense",
            title = tr("book_data.expense_types"),
            subtitle = bookDataTitle,
            keywords = listOf("分类", "支出", "大类", "小类", "类别", "category"),
            route = StarroadRoute.CategoryManage(0),
        ),
    )
    add(
        SettingsSearchEntry(
            key = "book_data.category_income",
            title = tr("book_data.income_types"),
            subtitle = bookDataTitle,
            keywords = listOf("分类", "收入", "工资", "类别", "category"),
            route = StarroadRoute.CategoryManage(1),
        ),
    )
    if (features.tag) {
        add(
            SettingsSearchEntry(
                key = "book_data.tags",
                title = tr("book_data.tags"),
                subtitle = bookDataTitle,
                keywords = listOf("标签", "tag", "标记"),
                route = StarroadRoute.TagManage,
            ),
        )
    }
    if (features.member) {
        add(
            SettingsSearchEntry(
                key = "book_data.members",
                title = tr("book_data.members"),
                subtitle = bookDataTitle,
                keywords = listOf("成员", "角色", "家人", "member"),
                route = StarroadRoute.MemberManage,
            ),
        )
    }
    if (features.shop) {
        add(
            SettingsSearchEntry(
                key = "book_data.shops",
                title = tr("book_data.shops"),
                subtitle = bookDataTitle,
                keywords = listOf("商家", "商户", "店铺", "shop"),
                route = StarroadRoute.ShopManage,
            ),
        )
    }
    if (features.multiCurrency) {
        add(
            SettingsSearchEntry(
                key = "book_data.currencies",
                title = tr("book_data.currency_manage"),
                subtitle = bookDataTitle,
                keywords = listOf("币种", "货币", "汇率", "外币", "currency", "CNY", "USD"),
                route = StarroadRoute.CurrencyManage,
            ),
        )
    }

    // Theme & Display
    add(
        SettingsSearchEntry(
            key = "dir.theme",
            title = themeTitle,
            subtitle = rootTitle,
            keywords = listOf("主题", "外观", "显示", "浅色", "深色", "暗黑", "theme"),
            route = StarroadRoute.ThemeSettings,
            flashKey = "settings.follow_system",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "theme.follow_system",
            title = tr("settings.follow_system"),
            subtitle = themeTitle,
            keywords = listOf("深色", "暗黑", "浅色", "夜间", "外观", "dark", "light"),
            route = StarroadRoute.ThemeSettings,
            flashKey = "settings.follow_system",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "theme.monet",
            title = tr("theme.monet"),
            subtitle = themeTitle,
            keywords = listOf("莫奈", "monet", "动态取色", "壁纸取色", "主题色", "调色板"),
            route = StarroadRoute.ThemeSettings,
            flashKey = "theme.monet",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "theme.pure_black",
            title = tr("theme.pure_black"),
            subtitle = themeTitle,
            keywords = listOf("纯黑", "oled", "amoled", "暗黑背景", "省电"),
            route = StarroadRoute.ThemeSettings,
            flashKey = "theme.pure_black",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "theme.blur",
            title = tr("theme.blur"),
            subtitle = themeTitle,
            keywords = listOf("模糊", "高斯模糊", "毛玻璃", "玻璃", "blur"),
            route = StarroadRoute.ThemeSettings,
            flashKey = "theme.blur",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "theme.font",
            title = tr("theme.font"),
            subtitle = themeTitle,
            keywords = listOf("字体", "自定义字体", "梦源宋体", "字重", "ttf", "otf", "font"),
            route = StarroadRoute.CustomFont,
            flashKey = "theme.font_select",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "theme.expense_income_color",
            title = tr("theme.expense_income_color"),
            subtitle = themeTitle,
            keywords = listOf("红涨绿跌", "绿红", "支出红", "收入绿", "配色", "颜色"),
            route = StarroadRoute.ThemeSettings,
            flashKey = "theme.expense_income_color",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "settings.navigation",
            title = navTitle,
            subtitle = themeTitle,
            keywords = listOf("底栏", "导航栏", "悬浮底栏", "液态玻璃", "liquid glass", "tab"),
            route = StarroadRoute.NavBarSettings,
            flashKey = "nav.floating_bar",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "nav.floating_style",
            title = tr("settings.floating_bar_style"),
            subtitle = navTitle,
            keywords = listOf("悬浮样式", "玻璃底栏", "液态玻璃", "miuix", "glass"),
            route = StarroadRoute.NavBarSettings,
            flashKey = "nav.floating_style",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "settings.predictive_back",
            title = tr("settings.predictive_back"),
            subtitle = themeTitle,
            keywords = listOf("预测性返回", "返回动画", "手势"),
            route = StarroadRoute.ThemeSettings,
            flashKey = "settings.predictive_back",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "settings.swipe_back",
            title = tr("settings.swipe_back"),
            subtitle = themeTitle,
            keywords = listOf("横移返回", "边缘返回", "滑动返回", "手势"),
            route = StarroadRoute.ThemeSettings,
            flashKey = "settings.swipe_back",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "settings.pager_gesture",
            title = tr("settings.pager_gesture"),
            subtitle = themeTitle,
            keywords = listOf("页面切换手势", "跨轴拦截", "滑动", "pager"),
            route = StarroadRoute.ThemeSettings,
            flashKey = "settings.pager_gesture",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "settings.page_scale",
            title = tr("settings.page_scale"),
            subtitle = themeTitle,
            keywords = listOf("界面缩放", "缩放", "比例", "dpi", "大小"),
            route = StarroadRoute.ThemeSettings,
            flashKey = "settings.page_scale",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "custom_home.entry",
            title = customHomeTitle,
            subtitle = themeTitle,
            keywords = listOf("首页", "自定义首页", "封面", "指标", "模块排序", "下拉"),
            route = StarroadRoute.CustomHome,
            flashKey = "custom_home.cover",
        ),
    )
    if (features.budget) {
        add(
            SettingsSearchEntry(
                key = "custom_home.budget_card",
                title = tr("custom_home.show_budget_card"),
                subtitle = customHomeTitle,
                keywords = listOf("预算", "预算卡片", "首页预算", "budget"),
                route = StarroadRoute.CustomHome,
                flashKey = "custom_home.budget_card",
            ),
        )
    }
    add(
        SettingsSearchEntry(
            key = "theme.nav_order",
            title = tr("theme.nav_order"),
            subtitle = themeTitle,
            keywords = listOf("导航顺序", "底栏顺序", "首页", "账户", "图表"),
            route = StarroadRoute.ThemeSettings,
            flashKey = "theme.nav_order",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "detail_style.entry",
            title = tr("detail_style.title"),
            subtitle = themeTitle,
            keywords = listOf("明细样式", "千分位", "备注换行", "对账", "账单列表"),
            route = StarroadRoute.DetailListStyle,
            flashKey = "detail_style.big_category",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "theme.hide_system_details",
            title = tr("theme.hide_system_details"),
            subtitle = themeTitle,
            keywords = listOf("系统明细", "余额变更", "隐藏"),
            route = StarroadRoute.ThemeSettings,
            flashKey = "theme.hide_system_details",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "theme.show_record_time",
            title = tr("theme.show_record_time"),
            subtitle = themeTitle,
            keywords = listOf("记录时间", "时间", "日期"),
            route = StarroadRoute.ThemeSettings,
            flashKey = "theme.show_record_time",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "theme.short_date",
            title = tr("theme.short_date"),
            subtitle = themeTitle,
            keywords = listOf("短日期", "日期格式"),
            route = StarroadRoute.ThemeSettings,
            flashKey = "theme.short_date",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "features.entry",
            title = tr("features.title"),
            subtitle = themeTitle,
            keywords = listOf("功能展示", "功能开关", "标签开关", "成员开关", "商家开关", "多币种", "优惠"),
            route = StarroadRoute.FeatureSwitches,
        ),
    )

    // Accounting settings
    add(
        SettingsSearchEntry(
            key = "dir.accounting",
            title = acctTitle,
            subtitle = rootTitle,
            keywords = listOf("记账", "偏好", "键盘", "备注", "报销", "关联", "fab"),
            route = StarroadRoute.AccountingSettings,
        ),
    )
    add(
        SettingsSearchEntry(
            key = "acct.fab_long_press",
            title = tr("acct_set.fab_long_press"),
            subtitle = acctTitle,
            keywords = listOf("长按", "加号", "fab", "模板"),
            route = StarroadRoute.AccountingSettings,
            flashKey = "acct.fab_long_press",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "acct.fab_position",
            title = tr("acct_set.fab_position"),
            subtitle = acctTitle,
            keywords = listOf("按钮位置", "加号位置", "fab", "左", "中", "右"),
            route = StarroadRoute.AccountingSettings,
            flashKey = "acct.fab_position",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "acct.preferences",
            title = acctPrefTitle,
            subtitle = acctTitle,
            keywords = listOf("记账偏好", "初始类型", "再记重置", "记住账户", "键盘震动", "反转键盘"),
            route = StarroadRoute.CreatePreferences,
            flashKey = "acct_pref.initial_type",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "acct_pref.image_quality",
            title = tr("acct_pref.image_quality"),
            subtitle = acctPrefTitle,
            keywords = listOf("图片质量", "标清", "高清", "压缩", "相册"),
            route = StarroadRoute.CreatePreferences,
            flashKey = "acct_pref.image_quality",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "acct_pref.save_location",
            title = tr("acct_pref.save_location"),
            subtitle = acctPrefTitle,
            keywords = listOf("定位", "位置", "gps", "权限"),
            route = StarroadRoute.CreatePreferences,
            flashKey = "acct_pref.save_location",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "acct.remarks",
            title = tr("acct_remark.title"),
            subtitle = acctPrefTitle,
            keywords = listOf("备注", "历史备注", "常用备注"),
            route = StarroadRoute.RemarkSettings,
        ),
    )
    add(
        SettingsSearchEntry(
            key = "acct.action_options",
            title = tr("acct_action.title"),
            subtitle = acctPrefTitle,
            keywords = listOf("记账选项", "排序", "日期", "优惠", "退款", "分期", "应收"),
            route = StarroadRoute.ActionOptions,
        ),
    )
    add(
        SettingsSearchEntry(
            key = "acct.reimbursement",
            title = tr("acct_reimburse.title"),
            subtitle = acctTitle,
            keywords = listOf("报销", "待报销", "净资产", "账户页"),
            route = StarroadRoute.ReimbursementSettings,
            flashKey = "reimburse.show_on_account",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "acct.link",
            title = tr("acct_link.title"),
            subtitle = acctTitle,
            keywords = listOf("关联", "分组", "自动分组"),
            route = StarroadRoute.LinkSettings,
        ),
    )

    // Chart settings
    add(
        SettingsSearchEntry(
            key = "dir.chart",
            title = chartTitle,
            subtitle = rootTitle,
            keywords = listOf("报表", "统计", "图表", "月起始日", "周起始日", "chart"),
            route = StarroadRoute.ChartSettings,
        ),
    )
    add(
        SettingsSearchEntry(
            key = "chart.home",
            title = tr("chart.settings.home"),
            subtitle = chartTitle,
            keywords = listOf("自定义报表", "卡片顺序", "报表首页", "收支汇总"),
            route = StarroadRoute.CustomChartHome,
            flashKey = "chart.show_summary",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "chart.month_start",
            title = tr("chart.settings.month_start"),
            subtitle = chartTitle,
            keywords = listOf("月起始日", "账单月", "发薪日", "月初", "统计周期"),
            route = StarroadRoute.ChartSettings,
            flashKey = "chart.month_start",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "chart.week_start",
            title = tr("chart.settings.week_start"),
            subtitle = chartTitle,
            keywords = listOf("周起始日", "每周第一天", "周一", "周日"),
            route = StarroadRoute.ChartSettings,
            flashKey = "chart.week_start",
        ),
    )

    // Notifications
    add(
        SettingsSearchEntry(
            key = "dir.notifications",
            title = notifyTitle,
            subtitle = rootTitle,
            keywords = listOf("通知", "提醒", "每日记账", "还款提醒", "借贷提醒", "notification"),
            route = StarroadRoute.Notifications,
        ),
    )
    add(
        SettingsSearchEntry(
            key = "notify.daily",
            title = tr("notify.daily_title"),
            subtitle = notifyTitle,
            keywords = listOf("每日提醒", "记账提醒", "定时提醒"),
            route = StarroadRoute.Notifications,
            flashKey = "notify.daily",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "notify.credit",
            title = tr("notify.credit_setting_title"),
            subtitle = notifyTitle,
            keywords = listOf("信用卡", "还款提醒", "到期"),
            route = StarroadRoute.Notifications,
            flashKey = "notify.credit",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "notify.borrow",
            title = tr("notify.borrow_setting_title"),
            subtitle = notifyTitle,
            keywords = listOf("借贷", "应收应付", "到期提醒"),
            route = StarroadRoute.Notifications,
            flashKey = "notify.borrow",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "notify.update",
            title = tr("notify.update_setting_title"),
            subtitle = notifyTitle,
            keywords = listOf("更新通知", "版本提醒", "升级"),
            route = StarroadRoute.Notifications,
            flashKey = "notify.update",
        ),
    )

    // Security & App Lock
    add(
        SettingsSearchEntry(
            key = "dir.security",
            title = securityTitle,
            subtitle = rootTitle,
            keywords = listOf("安全", "隐私", "应用锁", "密码", "指纹", "面容", "锁屏", "security"),
            route = StarroadRoute.AppLock,
            flashKey = "app_lock.toggle",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "app_lock.biometric",
            title = tr("app_lock.biometric"),
            subtitle = securityTitle,
            keywords = listOf("指纹", "面容", "生物识别", "biometric", "face"),
            route = StarroadRoute.AppLock,
            flashKey = "app_lock.biometric",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "app_lock.auto_lock",
            title = tr("app_lock.section_auto"),
            subtitle = securityTitle,
            keywords = listOf("自动锁定", "息屏锁定", "超时锁定"),
            route = StarroadRoute.AppLock,
            flashKey = "app_lock.auto_lock",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "app_lock.screenshot",
            title = tr("app_lock.allow_screenshots"),
            subtitle = securityTitle,
            keywords = listOf("截屏", "截图", "防截屏", "隐私保护", "screenshot"),
            route = StarroadRoute.AppLock,
            flashKey = "app_lock.screenshot",
        ),
    )

    // Extensions
    add(
        SettingsSearchEntry(
            key = "dir.extension",
            title = extTitle,
            subtitle = rootTitle,
            keywords = listOf("扩展", "url scheme", "自动记账", "快捷指令", "scheme"),
            route = StarroadRoute.Extension,
            flashKey = "ext.url_scheme",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "ext.url_scheme_docs",
            title = tr("ext.url_scheme_docs"),
            subtitle = extTitle,
            keywords = listOf("url scheme", "文档", "api", "starroad://", "xxjz://"),
            route = StarroadRoute.UrlSchemeDocs,
        ),
    )
    add(
        SettingsSearchEntry(
            key = "ext.exclude_from_recents",
            title = tr("ext.exclude_from_recents"),
            subtitle = extTitle,
            keywords = listOf("最近任务", "后台", "多任务", "隐藏任务", "recents", "exclude"),
            route = StarroadRoute.Extension,
            flashKey = "ext.exclude_from_recents",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "ext.auto_accounting",
            title = tr("more.auto_accounting"),
            subtitle = extTitle,
            keywords = listOf("自动记账", "无障碍", "通知识别"),
            route = StarroadRoute.AutoAccounting,
        ),
    )

    // Backup & Restore
    add(
        SettingsSearchEntry(
            key = "dir.backup",
            title = backupTitle,
            subtitle = rootTitle,
            keywords = listOf("备份", "恢复", "导入", "导出", "云盘", "webdav", "坚果云", "lch"),
            route = StarroadRoute.Backup,
        ),
    )
    add(
        SettingsSearchEntry(
            key = "backup.lch_import",
            title = tr("backup.import_lch_title"),
            subtitle = backupTitle,
            keywords = listOf(".lch", "lch", "小星记账", "小星", "迁移", "导入"),
            route = StarroadRoute.Backup,
            flashKey = "backup.lch_import",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "backup.local",
            title = tr("backup.local_title"),
            subtitle = backupTitle,
            keywords = listOf("本地备份", "saf", "zip", "导出", "自动备份", "密码"),
            route = StarroadRoute.LocalBackup,
        ),
    )
    add(
        SettingsSearchEntry(
            key = "backup.webdav",
            title = tr("backup.cloud_title"),
            subtitle = backupTitle,
            keywords = listOf("坚果云", "webdav", "云盘", "云端备份", "快速同步", "同步"),
            route = StarroadRoute.WebDavBackup,
        ),
    )

    // About & Credits
    add(
        SettingsSearchEntry(
            key = "dir.about",
            title = aboutTitle,
            subtitle = rootTitle,
            keywords = listOf("关于", "版本", "更新", "语言", "鸣谢", "github", "gitee", "捐助"),
            route = StarroadRoute.About,
        ),
    )
    add(
        SettingsSearchEntry(
            key = "about.check_update",
            title = tr("about.check_update"),
            subtitle = aboutTitle,
            keywords = listOf("检查更新", "新版本", "升级", "update"),
            route = StarroadRoute.About,
            flashKey = "about.check_update",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "settings.language",
            title = tr("settings.language"),
            subtitle = aboutTitle,
            keywords = listOf("语言", "简体中文", "language", "i18n"),
            route = StarroadRoute.About,
            flashKey = "settings.language",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "about.contributors",
            title = tr("about.contributors"),
            subtitle = aboutTitle,
            keywords = listOf("贡献者", "作者", "致谢", "jyfyge", "kelsuita", "contributor"),
            route = StarroadRoute.Contributors,
            flashKey = "about.contributors",
        ),
    )
    add(
        SettingsSearchEntry(
            key = "about.credits",
            title = tr("about.credits"),
            subtitle = aboutTitle,
            keywords = listOf("鸣谢", "开源", "许可", "miuix", "room", "致敬"),
            route = StarroadRoute.Credits,
        ),
    )

    // Developer options
    if (developerMode) {
        add(
            SettingsSearchEntry(
                key = "dir.developer",
                title = tr("settings.developer_options"),
                subtitle = rootTitle,
                keywords = listOf("开发者", "调试", "液态玻璃", "模糊半径", "developer"),
                route = StarroadRoute.DeveloperOptions,
            ),
        )
        add(
            SettingsSearchEntry(
                key = "settings.liquid_bar_blur",
                title = tr("settings.liquid_bar_blur"),
                subtitle = tr("settings.developer_options"),
                keywords = listOf("液态玻璃", "模糊半径", "底栏", "liquid", "blur"),
                route = StarroadRoute.DeveloperOptions,
                flashKey = "settings.liquid_bar_blur",
            ),
        )
    }
}

/** Concise quick-jump entries shown when the settings search field is empty. */
internal fun buildSettingsQuickJumpEntries(
    developerMode: Boolean,
): List<SettingsSearchEntry<StarroadRoute>> = buildList {
    val rootTitle = tr("settings.title")
    add(SettingsSearchEntry("quick.theme", tr("settings.theme"), rootTitle, emptyList(), StarroadRoute.ThemeSettings))
    add(SettingsSearchEntry("quick.accounting", tr("settings.accounting"), rootTitle, emptyList(), StarroadRoute.AccountingSettings))
    add(SettingsSearchEntry("quick.chart", tr("settings.chart"), rootTitle, emptyList(), StarroadRoute.ChartSettings))
    add(SettingsSearchEntry("quick.backup", tr("settings.backup"), rootTitle, emptyList(), StarroadRoute.Backup))
    add(SettingsSearchEntry("quick.security", tr("settings.security"), rootTitle, emptyList(), StarroadRoute.AppLock))
    if (developerMode) {
        add(SettingsSearchEntry("quick.developer", tr("settings.developer_options"), rootTitle, emptyList(), StarroadRoute.DeveloperOptions))
    }
}

/** Shared state and callbacks consumed by [SettingsDetailContent] in both single- and dual-pane modes. */
@androidx.compose.runtime.Stable
internal class SettingsDetailDependencies(
    val database: StarroadDatabase,
    val prefs: PreferencesStore,
    val importRepository: LchImportRepository,
    val masterDataRepository: MasterDataRepository,
    val currentBook: BookEntity?,
    val effectiveBookId: Long,
    val books: List<BookEntity>,
    val currenciesList: List<CurrencyEntity>,
    val currencies: Map<Int, CurrencyEntity>,
    val bigCategories: List<CategoryBigEntity>,
    val smallCategories: List<CategorySmallEntity>,
    val tags: List<TagEntity>,
    val shops: List<ShopEntity>,
    val members: List<MemberEntity>,
    val deletedDetails: List<DetailEntity>,
    val deletedAccounts: List<AccountEntity>,
    val deletedBooks: List<BookEntity>,
    val importLogs: List<ImportLogEntity>,
    val configMap: Map<String, String>,
    val monthStart: Int,
    val weekStart: Int,
    val navItems: List<Pair<String, ImageVector>>,
    val appearance: Appearance,
    val accountingSettings: AccountingSettings,
    val displaySettings: DisplaySettings,
    val reminderSettings: ReminderSettings,
    val extensionSettings: ExtensionSettings,
    val lockSettings: AppLockSettings,
    val biometricAvailable: Boolean,
    val developerMode: Boolean,
    val monetAvailable: Boolean,
    val dark: Boolean,
    val wideLayout: Boolean,
    val updateState: AppUpdates.State,
    val updateDownload: AppUpdates.Download,
    val onSwitchBook: (Long) -> Unit,
    val onUpdateMonthStart: (Int) -> Unit,
    val onUpdateWeekStart: (Int) -> Unit,
    val onUpdateAppearance: (Appearance) -> Unit,
    val onUpdateAccountingSettings: (AccountingSettings) -> Unit,
    val onUpdateDisplaySettings: (DisplaySettings) -> Unit,
    val onUpdateReminderSettings: (ReminderSettings) -> Unit,
    val onUpdateExtensionSettings: (ExtensionSettings) -> Unit,
    val onUpdateLockSettings: (AppLockSettings) -> Unit,
    val onSaveLockPassword: suspend (String, Boolean) -> Boolean,
    val onVerifyLockPassword: (String) -> Boolean,
    val onDisableAndClearLock: () -> Unit,
    val onLockNow: () -> Unit,
    val onReloadAllSettings: () -> Unit,
    val onSetDeveloperMode: (Boolean) -> Unit,
    val onAboutIconClick: () -> Unit,
    val onLanguageChange: (AppLanguage) -> Unit,
    val onShowNotice: (String) -> Unit,
)

/**
 * Single source of truth rendering every secondary and deeper settings page.
 * Reused verbatim by single-pane [NavDisplay] entries and dual-pane [TabletSettingsScreen].
 */
@Composable
internal fun SettingsDetailContent(
    route: StarroadRoute,
    deps: SettingsDetailDependencies,
    onNavigate: (StarroadRoute) -> Unit,
    onBack: () -> Unit,
) {
    when (route) {
        StarroadRoute.BookData -> BookDataSettingsPage(
            currentBook = deps.currentBook,
            smallCategories = deps.smallCategories,
            tags = deps.tags,
            members = deps.members,
            shops = deps.shops,
            currencies = deps.currenciesList,
            onBack = onBack,
            onOpenCategories = { type -> onNavigate(StarroadRoute.CategoryManage(type)) },
            onOpenTags = { onNavigate(StarroadRoute.TagManage) },
            onOpenMembers = { onNavigate(StarroadRoute.MemberManage) },
            onOpenShops = { onNavigate(StarroadRoute.ShopManage) },
            onOpenCurrencies = { onNavigate(StarroadRoute.CurrencyManage) },
            onOpenBookManage = { onNavigate(StarroadRoute.BookManage) },
        )

        StarroadRoute.BookManage -> BookManagePage(
            books = deps.books,
            currentBookId = deps.effectiveBookId,
            currencies = deps.currenciesList,
            configMap = deps.configMap,
            masterRepo = deps.masterDataRepository,
            onSwitchBook = deps.onSwitchBook,
            onBack = onBack,
            onShowNotice = deps.onShowNotice,
        )

        is StarroadRoute.CategoryManage -> {
            val activeAccounts by remember(deps.database) {
                deps.database.accountDao().observeActiveAccounts()
            }.collectAsState(initial = emptyList())
            CategoryManagePage(
                detailType = route.detailType,
                bookId = deps.effectiveBookId,
                bigCategories = deps.bigCategories,
                smallCategories = deps.smallCategories,
                accounts = activeAccounts,
                categoryDefaultsJson = deps.configMap[com.kelsuita.starroad.data.db.DatabaseSeeder.KEY_CATEGORY_DEFAULTS],
                masterRepo = deps.masterDataRepository,
                onBack = onBack,
                onShowNotice = deps.onShowNotice,
            )
        }

        StarroadRoute.TagManage -> TagManagePage(
            bookId = deps.effectiveBookId,
            tags = deps.tags,
            masterRepo = deps.masterDataRepository,
            onBack = onBack,
            onShowNotice = deps.onShowNotice,
        )

        StarroadRoute.ShopManage -> ShopManagePage(
            bookId = deps.effectiveBookId,
            shops = deps.shops,
            masterRepo = deps.masterDataRepository,
            onBack = onBack,
            onShowNotice = deps.onShowNotice,
        )

        StarroadRoute.MemberManage -> MemberManagePage(
            bookId = deps.effectiveBookId,
            members = deps.members,
            masterRepo = deps.masterDataRepository,
            onBack = onBack,
            onShowNotice = deps.onShowNotice,
        )

        StarroadRoute.CurrencyManage -> CurrencyManagePage(
            currencies = deps.currenciesList,
            masterRepo = deps.masterDataRepository,
            onBack = onBack,
            onShowNotice = deps.onShowNotice,
        )

        StarroadRoute.AccountingSettings -> AccountingSettingsPage(
            settings = deps.accountingSettings,
            onUpdate = deps.onUpdateAccountingSettings,
            onBack = onBack,
            onOpenPreferences = { onNavigate(StarroadRoute.CreatePreferences) },
            onOpenReimbursement = { onNavigate(StarroadRoute.ReimbursementSettings) },
            onOpenLink = { onNavigate(StarroadRoute.LinkSettings) },
            onOpenCurrencies = { onNavigate(StarroadRoute.CurrencyManage) },
        )

        StarroadRoute.CreatePreferences -> CreatePreferencesPage(
            settings = deps.accountingSettings,
            onUpdate = deps.onUpdateAccountingSettings,
            onBack = onBack,
            onOpenRemarks = { onNavigate(StarroadRoute.RemarkSettings) },
            onOpenActionOptions = { onNavigate(StarroadRoute.ActionOptions) },
            onShowNotice = deps.onShowNotice,
        )

        StarroadRoute.RemarkSettings -> RemarkSettingsPage(
            settings = deps.accountingSettings,
            onUpdate = deps.onUpdateAccountingSettings,
            onBack = onBack,
            onOpenCommonRemarks = { onNavigate(StarroadRoute.CommonRemarkManage) },
        )

        StarroadRoute.CommonRemarkManage -> CommonRemarkManagePage(
            settings = deps.accountingSettings,
            onUpdate = deps.onUpdateAccountingSettings,
            onBack = onBack,
        )

        StarroadRoute.ActionOptions -> ActionOptionsPage(
            settings = deps.accountingSettings,
            onUpdate = deps.onUpdateAccountingSettings,
            onBack = onBack,
        )

        StarroadRoute.ReimbursementSettings -> ReimbursementSettingsPage(
            settings = deps.accountingSettings,
            onUpdate = deps.onUpdateAccountingSettings,
            onBack = onBack,
        )

        StarroadRoute.LinkSettings -> LinkSettingsPage(
            settings = deps.accountingSettings,
            onUpdate = deps.onUpdateAccountingSettings,
            onBack = onBack,
        )

        StarroadRoute.ChartSettings -> ChartSettingsPage(
            monthStart = deps.monthStart,
            weekStart = deps.weekStart,
            onUpdateMonthStart = deps.onUpdateMonthStart,
            onUpdateWeekStart = deps.onUpdateWeekStart,
            onOpenCustomChartHome = { onNavigate(StarroadRoute.CustomChartHome) },
            onBack = onBack,
        )

        StarroadRoute.CustomChartHome -> CustomChartHomePage(
            config = deps.displaySettings.chart,
            onUpdate = { next ->
                deps.onUpdateDisplaySettings(deps.displaySettings.copy(chart = next))
            },
            onBack = onBack,
        )

        StarroadRoute.ThemeSettings -> ThemeSettingsPage(
            appearance = deps.appearance,
            displaySettings = deps.displaySettings,
            dark = deps.dark,
            monetAvailable = deps.monetAvailable,
            wideLayout = deps.wideLayout,
            onUpdateAppearance = deps.onUpdateAppearance,
            onUpdateDisplay = deps.onUpdateDisplaySettings,
            onBack = onBack,
            onOpenCustomFont = { onNavigate(StarroadRoute.CustomFont) },
            onOpenNavBar = { onNavigate(StarroadRoute.NavBarSettings) },
            onOpenCustomHome = { onNavigate(StarroadRoute.CustomHome) },
            onOpenDetailStyle = { onNavigate(StarroadRoute.DetailListStyle) },
            onOpenFeatureSwitches = { onNavigate(StarroadRoute.FeatureSwitches) },
        )

        StarroadRoute.CustomFont -> CustomFontSettingsPage(
            appearance = deps.appearance,
            onUpdateAppearance = deps.onUpdateAppearance,
            onBack = onBack,
            onShowNotice = deps.onShowNotice,
        )

        StarroadRoute.NavBarSettings -> NavigationBarSettingsPage(
            appearance = deps.appearance,
            navItems = deps.navItems,
            dark = deps.dark,
            onUpdateAppearance = deps.onUpdateAppearance,
            onBack = onBack,
        )

        StarroadRoute.CustomHome -> CustomHomeSettingsPage(
            currentBook = deps.currentBook,
            configMap = deps.configMap,
            displaySettings = deps.displaySettings,
            masterRepo = deps.masterDataRepository,
            onUpdateDisplay = deps.onUpdateDisplaySettings,
            onBack = onBack,
            onShowNotice = deps.onShowNotice,
        )

        StarroadRoute.DetailListStyle -> DetailListStylePage(
            displaySettings = deps.displaySettings,
            onUpdateDisplay = deps.onUpdateDisplaySettings,
            onBack = onBack,
        )

        StarroadRoute.FeatureSwitches -> FeatureSwitchesPage(
            displaySettings = deps.displaySettings,
            onUpdateDisplay = deps.onUpdateDisplaySettings,
            onBack = onBack,
        )

        StarroadRoute.DeveloperOptions -> DeveloperOptionsPage(
            developerMode = deps.developerMode,
            appearance = deps.appearance,
            onUpdateAppearance = deps.onUpdateAppearance,
            onDeveloperModeChange = { enabled ->
                if (!enabled) {
                    deps.onUpdateAppearance(deps.appearance.copy(liquidBarBlurRadius = Appearance().liquidBarBlurRadius))
                }
                deps.onSetDeveloperMode(enabled)
            },
            onBack = onBack,
        )

        StarroadRoute.Notifications -> NotificationSettingsPage(
            settings = deps.reminderSettings,
            onUpdate = deps.onUpdateReminderSettings,
            onBack = onBack,
            onShowNotice = deps.onShowNotice,
        )

        StarroadRoute.Extension -> ExtensionPage(
            settings = deps.extensionSettings,
            onUpdate = deps.onUpdateExtensionSettings,
            onOpenUrlSchemeDocs = { onNavigate(StarroadRoute.UrlSchemeDocs) },
            onOpenAutoAccounting = { onNavigate(StarroadRoute.AutoAccounting) },
            onBack = onBack,
        )

        StarroadRoute.UrlSchemeDocs -> UrlSchemeDocsPage(
            onBack = onBack,
            onShowNotice = deps.onShowNotice,
        )

        StarroadRoute.AutoAccounting -> AutoAccountingPage(
            database = deps.database,
            books = deps.books,
            accounts = remember(deps.database) { deps.database.accountDao().observeActiveAccounts() },
            smallCategories = deps.smallCategories,
            shops = deps.shops,
            onBack = onBack,
            onShowNotice = deps.onShowNotice,
        )

        StarroadRoute.RecycleBin -> {
            val activeAccounts by remember(deps.database) {
                deps.database.accountDao().observeActiveAccounts()
            }.collectAsState(initial = emptyList())
            RecycleBinPage(
                deletedDetails = deps.deletedDetails,
                deletedAccounts = deps.deletedAccounts,
                deletedBooks = deps.deletedBooks,
                accounts = activeAccounts,
                members = deps.members,
                currencies = deps.currencies,
                dataDisplay = deps.displaySettings.dataDisplay,
                masterRepo = deps.masterDataRepository,
                onBack = onBack,
                onShowNotice = deps.onShowNotice,
            )
        }

        StarroadRoute.About -> AboutPage(
            versionName = BuildConfig.VERSION_NAME,
            updateState = deps.updateState,
            updateDownload = deps.updateDownload,
            onCheckUpdate = {
                if (deps.updateState is AppUpdates.State.Available || deps.updateDownload !is AppUpdates.Download.Idle) {
                    AppUpdates.reopenDialog()
                } else {
                    AppUpdates.checkManually(
                        currentVersionName = BuildConfig.VERSION_NAME,
                        onUpToDate = { deps.onShowNotice(tr("about.update_latest")) },
                        onFailed = { deps.onShowNotice(tr("about.update_failed_summary")) },
                    )
                }
            },
            onIconClick = deps.onAboutIconClick,
            onLanguageChange = deps.onLanguageChange,
            onOpenContributors = { onNavigate(StarroadRoute.Contributors) },
            onOpenCredits = { onNavigate(StarroadRoute.Credits) },
            onBack = onBack,
        )

        StarroadRoute.Contributors -> ContributorsPage(onBack = onBack)

        StarroadRoute.Credits -> CreditsPage(onBack = onBack)

        StarroadRoute.AppLock -> AppLockSettingsPage(
            settings = deps.lockSettings,
            biometricAvailable = deps.biometricAvailable,
            onUpdateSettings = deps.onUpdateLockSettings,
            onSavePassword = deps.onSaveLockPassword,
            onVerifyPassword = deps.onVerifyLockPassword,
            onDisableAndClearPassword = deps.onDisableAndClearLock,
            onLockNow = deps.onLockNow,
            onOpenBackup = { onNavigate(StarroadRoute.Backup) },
            onBack = onBack,
            onShowNotice = deps.onShowNotice,
        )

        StarroadRoute.Backup -> {
            val activeAccounts by remember(deps.database) {
                deps.database.accountDao().observeActiveAccounts()
            }.collectAsState(initial = emptyList())
            BackupPage(
                importRepository = deps.importRepository,
                importLogs = deps.importLogs,
                database = deps.database,
                currentBookId = deps.effectiveBookId,
                accounts = activeAccounts,
                currencies = deps.currencies,
                smallCategories = deps.smallCategories,
                onImported = deps.onReloadAllSettings,
                onBack = onBack,
                onOpenLocalBackup = { onNavigate(StarroadRoute.LocalBackup) },
                onOpenWebDavBackup = { onNavigate(StarroadRoute.WebDavBackup) },
                onShowNotice = deps.onShowNotice,
            )
        }

        StarroadRoute.LocalBackup -> LocalBackupPage(
            database = deps.database,
            prefs = deps.prefs,
            onRestored = deps.onReloadAllSettings,
            onBack = onBack,
            onShowNotice = deps.onShowNotice,
        )

        StarroadRoute.WebDavBackup -> WebDavBackupPage(
            database = deps.database,
            prefs = deps.prefs,
            onRestored = deps.onReloadAllSettings,
            onBack = onBack,
            onShowNotice = deps.onShowNotice,
        )

        else -> Unit
    }
}

/**
 * Registers all secondary and deeper settings [NavEntryBuilder] routes in one place so both the
 * main full-screen [NavDisplay] and the wide-screen right-pane [NavDisplay] stay 100% in sync.
 */
internal fun NavEntryBuilder.registerSettingsDetailEntries(
    deps: SettingsDetailDependencies,
    swipeDismiss: NavSwipeDirection,
    onNavigate: (StarroadRoute) -> Unit,
    onBack: () -> Unit,
) {
    entry<StarroadRoute.BookData>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.BookManage>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.CategoryManage>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.TagManage>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.ShopManage>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.MemberManage>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.CurrencyManage>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.AccountingSettings>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.CreatePreferences>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.RemarkSettings>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.CommonRemarkManage>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.ActionOptions>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.ReimbursementSettings>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.LinkSettings>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.ChartSettings>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.CustomChartHome>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.ThemeSettings>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.CustomFont>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.NavBarSettings>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.CustomHome>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.DetailListStyle>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.FeatureSwitches>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.DeveloperOptions>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.Notifications>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.Extension>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.UrlSchemeDocs>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.AutoAccounting>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.RecycleBin>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.About>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.Contributors>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.Credits>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.AppLock>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.Backup>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.LocalBackup>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
    entry<StarroadRoute.WebDavBackup>(swipeDismiss = swipeDismiss) { route ->
        SettingsDetailContent(route, deps, onNavigate, onBack)
    }
}
