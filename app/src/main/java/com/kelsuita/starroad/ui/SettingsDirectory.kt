package com.kelsuita.starroad.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.kelsuita.starroad.StarroadRoute
import com.kelsuita.starroad.data.FeatureSwitches
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.SettingsSearchEntry

/** Searchable preference/switch leaf located inside a settings page. */
internal data class SettingsItemSpec(
    val key: String,
    val titleKey: String,
    val keywords: List<String>,
    val flashKey: String,
    val visibleWhen: (developerMode: Boolean, features: FeatureSwitches) -> Boolean = { _, _ -> true },
)

/**
 * Single source of truth for the entire Settings hierarchy.
 * Root card grouping, Starswish icon tiles, parent/root lookup, canonical dual-pane route chains,
 * localized titles, and the dynamic search index are all derived automatically from this tree.
 */
internal data class SettingsNode(
    val key: String,
    val route: StarroadRoute,
    val titleKey: String,
    val keywords: List<String> = emptyList(),
    val flashKey: String? = null,
    val cardGroup: Int = -1,
    val iconAccent: Color? = null,
    val icon: ImageVector? = null,
    /**
     * External business routes (e.g. BudgetList, CycleList) live on the main app backStack
     * rather than inside the dual-pane right Settings NavDisplay.
     */
    val isExternalRoute: Boolean = false,
    val visibleWhen: (developerMode: Boolean, features: FeatureSwitches) -> Boolean = { _, _ -> true },
    val items: List<SettingsItemSpec> = emptyList(),
    val children: List<SettingsNode> = emptyList(),
)

/**
 * Declarative 5-card Settings root directory aligned with the Settings refactor spec:
 * - Card 0: 账本与基础资料
 * - Card 1: 记账 / 报表与统计 / 外观与交互 / 通知
 * - Card 2: 扩展与自动化 / 安全与隐私
 * - Card 3: 数据管理
 * - Card 4: 通用与关于 (+ 开发者选项 when developerMode)
 */
internal val SETTINGS_DIRECTORY_ROOTS: List<SettingsNode> = listOf(
    // Card 0: 账本与基础资料
    SettingsNode(
        key = "dir.book_data",
        route = StarroadRoute.BookData,
        titleKey = "settings.book_data",
        keywords = listOf("账本", "基础资料", "分类", "标签", "角色", "成员", "商家", "币种", "预算", "book"),
        cardGroup = 0,
        iconAccent = SettingsAccents.Blue,
        icon = iconBook,
        children = listOf(
            SettingsNode(
                key = "book.manage",
                route = StarroadRoute.BookManage,
                titleKey = "book.manage.title",
                keywords = listOf("新建账本", "切换账本", "本位币", "封面", "多账本", "排序", "book"),
            ),
            SettingsNode(
                key = "book_data.budget",
                route = StarroadRoute.BudgetList,
                titleKey = "more.budget",
                keywords = listOf("预算", "预算管理", "添加预算", "新建预算", "支出预算", "收入目标", "budget"),
                isExternalRoute = true,
                visibleWhen = { _, f -> f.budget },
            ),
            SettingsNode(
                key = "book_data.category_expense",
                route = StarroadRoute.CategoryManage(0),
                titleKey = "category.manage.title_expense",
                keywords = listOf("分类", "支出", "大类", "小类", "类别", "category"),
            ),
            SettingsNode(
                key = "book_data.category_income",
                route = StarroadRoute.CategoryManage(1),
                titleKey = "category.manage.title_income",
                keywords = listOf("分类", "收入", "工资", "类别", "category"),
            ),
            SettingsNode(
                key = "book_data.category_transfer",
                route = StarroadRoute.CategoryManage(2),
                titleKey = "category.manage.title_transfer",
                keywords = listOf("分类", "转账", "还款", "类别"),
            ),
            SettingsNode(
                key = "book_data.category_borrow",
                route = StarroadRoute.CategoryManage(3),
                titleKey = "category.manage.title_borrow",
                keywords = listOf("分类", "借贷", "借入", "借出", "类别"),
            ),
            SettingsNode(
                key = "book_data.category_system",
                route = StarroadRoute.CategoryManage(4),
                titleKey = "category.manage.title_system",
                keywords = listOf("分类", "系统", "余额变更", "类别"),
            ),
            SettingsNode(
                key = "book_data.tags",
                route = StarroadRoute.TagManage,
                titleKey = "book_data.tags",
                keywords = listOf("标签", "tag", "分组"),
                visibleWhen = { _, f -> f.tag },
            ),
            SettingsNode(
                key = "book_data.members",
                route = StarroadRoute.MemberManage,
                titleKey = "book_data.members",
                keywords = listOf("角色", "成员", "家人", "分摊", "member"),
                visibleWhen = { _, f -> f.member },
            ),
            SettingsNode(
                key = "book_data.shops",
                route = StarroadRoute.ShopManage,
                titleKey = "book_data.shops",
                keywords = listOf("商家", "商户", "店铺", "shop"),
                visibleWhen = { _, f -> f.shop },
            ),
            SettingsNode(
                key = "book_data.currency_manage",
                route = StarroadRoute.CurrencyManage,
                titleKey = "book_data.currency_manage",
                keywords = listOf("币种", "货币", "汇率", "外币", "万事达", "currency", "CNY", "USD"),
                visibleWhen = { _, f -> f.multiCurrency },
            ),
        ),
    ),

    // Card 1: 记账 / 报表与统计 / 外观与交互 / 通知
    SettingsNode(
        key = "dir.accounting",
        route = StarroadRoute.AccountingSettings,
        titleKey = "settings.accounting",
        keywords = listOf("记账", "偏好", "键盘", "备注", "报销", "关联", "周期", "模板", "应收应付", "功能开关", "fab"),
        cardGroup = 1,
        iconAccent = SettingsAccents.Orange,
        icon = iconAccounting,
        items = listOf(
            SettingsItemSpec(
                key = "acct.fab_long_press",
                titleKey = "acct_set.fab_long_press",
                keywords = listOf("长按", "加号", "fab", "模板"),
                flashKey = "acct.fab_long_press",
            ),
            SettingsItemSpec(
                key = "acct.fab_position",
                titleKey = "acct_set.fab_position",
                keywords = listOf("按钮位置", "加号位置", "fab", "左", "中", "右"),
                flashKey = "acct.fab_position",
            ),
            SettingsItemSpec(
                key = "acct_pref.initial_type",
                titleKey = "acct_pref.initial_type",
                keywords = listOf("记账偏好", "初始类型", "默认类型", "再记重置", "记住账户", "键盘震动", "反转键盘"),
                flashKey = "acct_pref.initial_type",
            ),
            SettingsItemSpec(
                key = "acct_pref.image_quality",
                titleKey = "acct_pref.image_quality",
                keywords = listOf("图片质量", "标清", "高清", "压缩", "相册"),
                flashKey = "acct_pref.image_quality",
            ),
            SettingsItemSpec(
                key = "acct_pref.save_location",
                titleKey = "acct_pref.save_location",
                keywords = listOf("定位", "位置", "gps", "权限"),
                flashKey = "acct_pref.save_location",
            ),
        ),
        children = listOf(
            SettingsNode(
                key = "acct.cycle",
                route = StarroadRoute.CycleList,
                titleKey = "more.cycle",
                keywords = listOf("周期", "周期记账", "分期", "定投", "定期", "cycle"),
                isExternalRoute = true,
            ),
            SettingsNode(
                key = "acct.reimburse_manage",
                route = StarroadRoute.Reimbursement,
                titleKey = "more.reimburse",
                keywords = listOf("报销", "报销管理", "待报销", "已报销", "reimburse"),
                isExternalRoute = true,
            ),
            SettingsNode(
                key = "acct.receivable_payable",
                route = StarroadRoute.ReceivablePayable(),
                titleKey = "more.receivable_payable",
                keywords = listOf("应收", "应付", "应收应付", "待收", "待付", "预记账"),
                isExternalRoute = true,
            ),
            SettingsNode(
                key = "acct.templates",
                route = StarroadRoute.TemplateList,
                titleKey = "home.quick.template",
                keywords = listOf("模板", "记账模板", "快捷模板", "template"),
                isExternalRoute = true,
            ),
            SettingsNode(
                key = "acct.remarks",
                route = StarroadRoute.RemarkSettings,
                titleKey = "acct_remark.title",
                keywords = listOf("备注", "历史备注", "常用备注"),
                children = listOf(
                    SettingsNode(
                        key = "acct.common_remarks",
                        route = StarroadRoute.CommonRemarkManage,
                        titleKey = "acct_remark.manage_common",
                        keywords = listOf("常用备注", "备注模板", "快捷备注"),
                    ),
                ),
            ),
            SettingsNode(
                key = "acct.action_options",
                route = StarroadRoute.ActionOptions,
                titleKey = "acct_action.title",
                keywords = listOf("记账选项", "排序", "日期", "优惠", "退款", "分期", "应收"),
            ),
            SettingsNode(
                key = "acct.reimbursement",
                route = StarroadRoute.ReimbursementSettings,
                titleKey = "acct_reimburse.title",
                keywords = listOf("报销设置", "待报销", "净资产", "账户页"),
                flashKey = "reimburse.show_on_account",
            ),
            SettingsNode(
                key = "acct.link",
                route = StarroadRoute.LinkSettings,
                titleKey = "acct_link.title",
                keywords = listOf("关联", "关联设置", "分组", "自动分组"),
            ),
            SettingsNode(
                key = "features.entry",
                route = StarroadRoute.FeatureSwitches,
                titleKey = "features.title",
                keywords = listOf("功能展示", "功能开关", "标签开关", "角色开关", "成员开关", "商家开关", "多币种", "优惠", "收入大类"),
            ),
        ),
    ),

    SettingsNode(
        key = "dir.chart",
        route = StarroadRoute.ChartSettings,
        titleKey = "settings.chart",
        keywords = listOf("报表", "统计", "图表", "月起始日", "周起始日", "chart"),
        cardGroup = 1,
        iconAccent = SettingsAccents.Blue,
        icon = iconChart,
        items = listOf(
            SettingsItemSpec(
                key = "chart.month_start",
                titleKey = "chart.settings.month_start",
                keywords = listOf("月起始日", "账单月", "发薪日", "月初", "统计周期"),
                flashKey = "chart.month_start",
            ),
            SettingsItemSpec(
                key = "chart.week_start",
                titleKey = "chart.settings.week_start",
                keywords = listOf("周起始日", "每周第一天", "周一", "周日"),
                flashKey = "chart.week_start",
            ),
        ),
        children = listOf(
            SettingsNode(
                key = "chart.home",
                route = StarroadRoute.CustomChartHome,
                titleKey = "chart.settings.home",
                keywords = listOf("自定义报表", "卡片顺序", "报表首页", "收支汇总"),
                flashKey = "chart.show_summary",
            ),
        ),
    ),

    SettingsNode(
        key = "dir.theme",
        route = StarroadRoute.ThemeSettings,
        titleKey = "settings.theme",
        keywords = listOf("主题", "外观", "交互", "深色", "浅色", "莫奈", "字体", "模糊", "导航栏", "缩放", "首页", "明细样式", "theme"),
        cardGroup = 1,
        iconAccent = SettingsAccents.Purple,
        icon = iconTheme,
        items = listOf(
            SettingsItemSpec(
                key = "theme.monet",
                titleKey = "theme.monet",
                keywords = listOf("莫奈", "动态取色", "壁纸取色", "monet", "material you"),
                flashKey = "theme.monet",
            ),
            SettingsItemSpec(
                key = "theme.key_color",
                titleKey = "theme.key_color",
                keywords = listOf("主题色", "配色", "颜色", "seed", "color"),
                flashKey = "theme.key_color",
            ),
            SettingsItemSpec(
                key = "theme.pure_black",
                titleKey = "theme.pure_black",
                keywords = listOf("纯黑", "oled", "深色背景", "暗黑"),
                flashKey = "theme.pure_black",
            ),
            SettingsItemSpec(
                key = "theme.palette_style",
                titleKey = "theme.palette_style",
                keywords = listOf("调色板", "palette", "风格", "vibrant", "neutral"),
                flashKey = "theme.palette_style",
            ),
            SettingsItemSpec(
                key = "theme.color_spec",
                titleKey = "theme.color_spec",
                keywords = listOf("色彩规范", "spec2025", "spec2021", "material3"),
                flashKey = "theme.color_spec",
            ),
            SettingsItemSpec(
                key = "theme.blur",
                titleKey = "theme.blur",
                keywords = listOf("模糊", "高斯模糊", "毛玻璃", "液态玻璃", "blur", "glass"),
                flashKey = "theme.blur",
            ),
            SettingsItemSpec(
                key = "theme.expense_income_color",
                titleKey = "theme.expense_income_color",
                keywords = listOf("收支配色", "红绿", "绿红", "支出颜色", "收入颜色"),
                flashKey = "theme.expense_income_color",
            ),
            SettingsItemSpec(
                key = "theme.hide_system_details",
                titleKey = "theme.hide_system_details",
                keywords = listOf("系统明细", "余额变更", "隐藏"),
                flashKey = "theme.hide_system_details",
            ),
            SettingsItemSpec(
                key = "theme.show_record_time",
                titleKey = "theme.show_record_time",
                keywords = listOf("记录时间", "时间", "日期"),
                flashKey = "theme.show_record_time",
            ),
            SettingsItemSpec(
                key = "theme.short_date",
                titleKey = "theme.short_date",
                keywords = listOf("短日期", "日期格式"),
                flashKey = "theme.short_date",
            ),
            SettingsItemSpec(
                key = "theme.settings_icons",
                titleKey = "theme.settings_icons",
                keywords = listOf("设置页图标", "图标", "icon"),
                flashKey = "theme.settings_icons",
            ),
            SettingsItemSpec(
                key = "theme.use_system_toast",
                titleKey = "theme.use_system_toast",
                keywords = listOf("Toast", "轻提示", "提示", "Snackbar", "系统提示"),
                flashKey = "theme.use_system_toast",
            ),
            SettingsItemSpec(
                key = "theme.nav_order",
                titleKey = "theme.nav_order",
                keywords = listOf("导航顺序", "底栏顺序", "首页", "账户", "图表"),
                flashKey = "theme.nav_order",
            ),
            SettingsItemSpec(
                key = "settings.predictive_back",
                titleKey = "settings.predictive_back",
                keywords = listOf("预测性返回", "返回手势", "动画", "back"),
                flashKey = "settings.predictive_back",
            ),
            SettingsItemSpec(
                key = "settings.swipe_back",
                titleKey = "settings.swipe_back",
                keywords = listOf("横移返回", "侧滑返回", "边缘滑动", "swipe"),
                flashKey = "settings.swipe_back",
            ),
            SettingsItemSpec(
                key = "settings.pager_gesture",
                titleKey = "settings.pager_gesture",
                keywords = listOf("页面切换手势", "跨轴拦截", "滑动", "pager"),
                flashKey = "settings.pager_gesture",
            ),
            SettingsItemSpec(
                key = "settings.page_scale",
                titleKey = "settings.page_scale",
                keywords = listOf("界面缩放", "缩放", "比例", "dpi", "大小"),
                flashKey = "settings.page_scale",
            ),
        ),
        children = listOf(
            SettingsNode(
                key = "theme.font",
                route = StarroadRoute.CustomFont,
                titleKey = "theme.font",
                keywords = listOf("字体", "自定义字体", "梦源宋体", "otf", "ttf", "字重", "font"),
                flashKey = "theme.font",
            ),
            SettingsNode(
                key = "detail_style.entry",
                route = StarroadRoute.DetailListStyle,
                titleKey = "detail_style.title",
                keywords = listOf("明细样式", "千分位", "备注换行", "对账", "账单列表"),
                flashKey = "detail_style.big_category",
            ),
            SettingsNode(
                key = "divider_settings.entry",
                route = StarroadRoute.DividerSettings,
                titleKey = "divider_settings.title",
                keywords = listOf("分隔线", "分割线", "线条", "divider"),
                flashKey = "divider_settings.show",
                items = listOf(
                    SettingsItemSpec(
                        key = "divider_settings.show",
                        titleKey = "divider_settings.show",
                        keywords = listOf("显示分隔线", "分隔线", "分割线", "divider"),
                        flashKey = "divider_settings.show",
                    ),
                    SettingsItemSpec(
                        key = "divider_settings.detail",
                        titleKey = "divider_settings.detail",
                        keywords = listOf("明细分隔线", "账单分隔线", "分隔线"),
                        flashKey = "divider_settings.detail",
                    ),
                    SettingsItemSpec(
                        key = "divider_settings.budget",
                        titleKey = "divider_settings.budget",
                        keywords = listOf("预算分隔线", "分隔线"),
                        flashKey = "divider_settings.budget",
                    ),
                    SettingsItemSpec(
                        key = "divider_settings.account",
                        titleKey = "divider_settings.account",
                        keywords = listOf("账户分隔线", "分隔线"),
                        flashKey = "divider_settings.account",
                    ),
                    SettingsItemSpec(
                        key = "divider_settings.report",
                        titleKey = "divider_settings.report",
                        keywords = listOf("报表分隔线", "图表分隔线", "统计分隔线", "分隔线"),
                        flashKey = "divider_settings.report",
                    ),
                    SettingsItemSpec(
                        key = "divider_settings.other_options",
                        titleKey = "divider_settings.other_options",
                        keywords = listOf("其他选项分隔线", "设置分隔线", "选项分隔线", "分隔线"),
                        flashKey = "divider_settings.other_options",
                    ),
                    SettingsItemSpec(
                        key = "divider_settings.full_width",
                        titleKey = "divider_settings.full_width",
                        keywords = listOf("分割线占满宽度", "分隔线占满宽度", "占满宽度", "满宽", "通栏", "full width", "divider"),
                        flashKey = "divider_settings.full_width",
                    ),
                ),
            ),
            SettingsNode(
                key = "settings.navigation",
                route = StarroadRoute.NavBarSettings,
                titleKey = "settings.navigation",
                keywords = listOf("底部导航栏", "悬浮底栏", "玻璃", "液态玻璃", "navigation"),
            ),
            SettingsNode(
                key = "custom_home.entry",
                route = StarroadRoute.CustomHome,
                titleKey = "custom_home.title",
                keywords = listOf("首页", "自定义首页", "封面", "指标", "模块排序", "下拉", "账本选择"),
                flashKey = "custom_home.cover",
                items = listOf(
                    SettingsItemSpec(
                        key = "custom_home.budget_card",
                        titleKey = "custom_home.show_budget_card",
                        keywords = listOf("预算", "预算卡片", "首页预算", "budget"),
                        flashKey = "custom_home.budget_card",
                        visibleWhen = { _, f -> f.budget },
                    ),
                ),
            ),
        ),
    ),

    SettingsNode(
        key = "dir.notifications",
        route = StarroadRoute.Notifications,
        titleKey = "settings.notifications",
        keywords = listOf("通知", "提醒", "每日记账", "还款提醒", "借贷提醒", "常驻快捷栏", "notification"),
        cardGroup = 1,
        iconAccent = SettingsAccents.Red,
        icon = iconNotifications,
        items = listOf(
            SettingsItemSpec(
                key = "notify.daily",
                titleKey = "notify.daily_title",
                keywords = listOf("每日提醒", "记账提醒", "定时提醒"),
                flashKey = "notify.daily",
            ),
            SettingsItemSpec(
                key = "notify.credit",
                titleKey = "notify.credit_setting_title",
                keywords = listOf("信用卡", "还款提醒", "到期"),
                flashKey = "notify.credit",
            ),
            SettingsItemSpec(
                key = "notify.borrow",
                titleKey = "notify.borrow_setting_title",
                keywords = listOf("借贷", "应收应付", "到期提醒"),
                flashKey = "notify.borrow",
            ),
            SettingsItemSpec(
                key = "notify.update",
                titleKey = "notify.update_setting_title",
                keywords = listOf("更新通知", "版本提醒", "升级"),
                flashKey = "notify.update",
            ),
        ),
    ),

    // Card 2: 扩展与自动化 / 安全与隐私
    SettingsNode(
        key = "dir.extension",
        route = StarroadRoute.Extension,
        titleKey = "settings.extension",
        keywords = listOf("扩展", "自动化", "url scheme", "自动记账", "快捷指令", "scheme"),
        flashKey = "ext.url_scheme",
        cardGroup = 2,
        iconAccent = SettingsAccents.Teal,
        icon = iconExtension,
        items = listOf(
            SettingsItemSpec(
                key = "ext.exclude_from_recents",
                titleKey = "ext.exclude_from_recents",
                keywords = listOf("最近任务", "后台", "多任务", "隐藏任务", "recents", "exclude"),
                flashKey = "ext.exclude_from_recents",
            ),
        ),
        children = listOf(
            SettingsNode(
                key = "ext.url_scheme_docs",
                route = StarroadRoute.UrlSchemeDocs,
                titleKey = "ext.url_scheme_docs",
                keywords = listOf("url scheme", "文档", "api", "starroad://", "xxjz://"),
            ),
            SettingsNode(
                key = "ext.auto_accounting",
                route = StarroadRoute.AutoAccounting,
                titleKey = "more.auto_accounting",
                keywords = listOf("自动记账", "无障碍", "通知识别", "草稿箱", "规则"),
            ),
        ),
    ),

    SettingsNode(
        key = "dir.security",
        route = StarroadRoute.AppLock,
        titleKey = "settings.security",
        keywords = listOf("安全", "隐私", "应用锁", "密码", "指纹", "面容", "锁屏", "security"),
        flashKey = "app_lock.toggle",
        cardGroup = 2,
        iconAccent = SettingsAccents.Green,
        icon = iconSecurity,
        items = listOf(
            SettingsItemSpec(
                key = "app_lock.biometric",
                titleKey = "app_lock.biometric",
                keywords = listOf("指纹", "面容", "生物识别", "biometric", "face"),
                flashKey = "app_lock.biometric",
            ),
            SettingsItemSpec(
                key = "app_lock.auto_lock",
                titleKey = "app_lock.section_auto",
                keywords = listOf("自动锁定", "息屏锁定", "超时锁定"),
                flashKey = "app_lock.auto_lock",
            ),
            SettingsItemSpec(
                key = "app_lock.screenshot",
                titleKey = "app_lock.allow_screenshots",
                keywords = listOf("截屏", "截图", "防截屏", "隐私保护", "screenshot"),
                flashKey = "app_lock.screenshot",
            ),
        ),
    ),

    // Card 3: 数据管理 (备份与恢复 + 回收站)
    SettingsNode(
        key = "dir.backup",
        route = StarroadRoute.Backup,
        titleKey = "settings.backup",
        keywords = listOf("数据管理", "备份", "恢复", "导入", "导出", "云盘", "webdav", "坚果云", "lch", "回收站"),
        cardGroup = 3,
        iconAccent = SettingsAccents.Blue,
        icon = iconBackupData,
        items = listOf(
            SettingsItemSpec(
                key = "backup.lch_import",
                titleKey = "backup.import_lch_title",
                keywords = listOf(".lch", "lch", "小星记账", "小星", "迁移", "导入"),
                flashKey = "backup.lch_import",
            ),
        ),
        children = listOf(
            SettingsNode(
                key = "backup.local",
                route = StarroadRoute.LocalBackup,
                titleKey = "backup.local_title",
                keywords = listOf("本地备份", "saf", "zip", "导出", "自动备份", "密码"),
            ),
            SettingsNode(
                key = "backup.webdav",
                route = StarroadRoute.WebDavBackup,
                titleKey = "backup.cloud_title",
                keywords = listOf("坚果云", "webdav", "云盘", "云端备份", "快速同步", "同步"),
            ),
            SettingsNode(
                key = "dir.recycle",
                route = StarroadRoute.RecycleBin,
                titleKey = "settings.recycle",
                keywords = listOf("回收站", "已删除", "还原", "彻底删除", "recycle"),
            ),
        ),
    ),

    // Card 4: 通用与关于 (+ 开发者选项)
    SettingsNode(
        key = "dir.about",
        route = StarroadRoute.About,
        titleKey = "settings.about",
        keywords = listOf("通用", "关于", "版本", "更新", "语言", "鸣谢", "贡献者", "github", "gitee", "捐助"),
        cardGroup = 4,
        iconAccent = SettingsAccents.Gray,
        icon = iconAbout,
        items = listOf(
            SettingsItemSpec(
                key = "about.check_update",
                titleKey = "about.check_update",
                keywords = listOf("检查更新", "新版本", "升级", "update"),
                flashKey = "about.check_update",
            ),
            SettingsItemSpec(
                key = "settings.language",
                titleKey = "settings.language",
                keywords = listOf("语言", "简体中文", "language", "i18n"),
                flashKey = "settings.language",
            ),
        ),
        children = listOf(
            SettingsNode(
                key = "about.contributors",
                route = StarroadRoute.Contributors,
                titleKey = "about.contributors",
                keywords = listOf("贡献者", "作者", "致谢", "jyfyge", "kelsuita", "contributor"),
                flashKey = "about.contributors",
            ),
            SettingsNode(
                key = "about.credits",
                route = StarroadRoute.Credits,
                titleKey = "about.credits",
                keywords = listOf("鸣谢", "开源", "许可", "miuix", "room", "致敬"),
            ),
        ),
    ),

    SettingsNode(
        key = "dir.developer",
        route = StarroadRoute.DeveloperOptions,
        titleKey = "settings.developer_options",
        keywords = listOf("开发者", "调试", "液态玻璃", "模糊半径", "developer"),
        cardGroup = 4,
        iconAccent = SettingsAccents.Teal,
        icon = iconSettings,
        visibleWhen = { dev, _ -> dev },
        items = listOf(
            SettingsItemSpec(
                key = "settings.liquid_bar_blur",
                titleKey = "settings.liquid_bar_blur",
                keywords = listOf("液态玻璃", "模糊半径", "底栏", "liquid", "blur"),
                flashKey = "settings.liquid_bar_blur",
            ),
        ),
    ),
)

/** Secondary root routes rendered inside the right pane of [TabletSettingsScreen] and compact NavDisplay. */
internal val SETTINGS_SECONDARY_ROOTS: Set<StarroadRoute> =
    SETTINGS_DIRECTORY_ROOTS.mapTo(LinkedHashSet()) { it.route }

/** Groups visible root nodes into the 5 root directory cards in declared order. */
internal fun settingsDirectoryCardGroups(
    developerMode: Boolean,
    features: FeatureSwitches,
): List<List<SettingsNode>> = SETTINGS_DIRECTORY_ROOTS
    .filter { it.visibleWhen(developerMode, features) }
    .groupBy { it.cardGroup }
    .entries
    .sortedBy { it.key }
    .map { it.value }

/** Finds the node path from a top-level root down to [target], matching either internal or external routes. */
private fun findNodePath(
    nodes: List<SettingsNode>,
    target: StarroadRoute,
    includeExternal: Boolean,
): List<SettingsNode>? {
    for (node in nodes) {
        if (!includeExternal && node.isExternalRoute) continue
        if (node.route == target) return listOf(node)
        val sub = findNodePath(node.children, target, includeExternal)
        if (sub != null) return listOf(node) + sub
    }
    return null
}

/** Returns the secondary root module that owns [route], or null if [route] is itself a secondary root or external. */
internal fun settingsParentRoot(route: StarroadRoute): StarroadRoute? {
    if (route == StarroadRoute.CreatePreferences) return StarroadRoute.AccountingSettings
    if (route in SETTINGS_SECONDARY_ROOTS) return null
    val path = findNodePath(SETTINGS_DIRECTORY_ROOTS, route, includeExternal = false) ?: return null
    return path.firstOrNull()?.route
}

/** Resolves the top-level directory entry to highlight for any settings detail route. */
internal fun settingsEffectiveRoot(route: StarroadRoute): StarroadRoute? =
    if (route in SETTINGS_SECONDARY_ROOTS) route else settingsParentRoot(route)

/** Resolves the visual group root (for search result grouping & icons), including external routes linked from settings. */
internal fun settingsDisplayRoot(route: StarroadRoute): StarroadRoute =
    findNodePath(SETTINGS_DIRECTORY_ROOTS, route, includeExternal = true)?.firstOrNull()?.route
        ?: StarroadRoute.BookData

/** Returns the root [SettingsNode] carrying the Starswish icon & accent for [root]. */
internal fun settingsRootNodeFor(root: StarroadRoute): SettingsNode? =
    SETTINGS_DIRECTORY_ROOTS.firstOrNull { it.route == root }

/** True iff [route] belongs to the settings detail hierarchy rendered inside the settings pane/stack. */
internal fun isSettingsDetailRoute(route: StarroadRoute): Boolean =
    settingsEffectiveRoot(route) != null

/**
 * Canonical navigation stack from a secondary root down to [target], auto-derived from [SETTINGS_DIRECTORY_ROOTS].
 */
internal fun settingsRouteChain(target: StarroadRoute): List<StarroadRoute> {
    if (target == StarroadRoute.CreatePreferences) return listOf(StarroadRoute.AccountingSettings)
    val path = findNodePath(SETTINGS_DIRECTORY_ROOTS, target, includeExternal = false)
    return path?.map { it.route } ?: listOf(target)
}

/** Localized page title for every route in the settings hierarchy, auto-derived from [SETTINGS_DIRECTORY_ROOTS]. */
internal fun settingsPageTitle(route: StarroadRoute): String {
    if (route == StarroadRoute.SettingsRoot) return tr("settings.title")
    if (route == StarroadRoute.CreatePreferences) return tr("settings.accounting")
    val node = findNodePath(SETTINGS_DIRECTORY_ROOTS, route, includeExternal = true)?.lastOrNull()
    return node?.let { tr(it.titleKey) } ?: tr("settings.title")
}

/**
 * Dynamic settings search index auto-derived from [SETTINGS_DIRECTORY_ROOTS], gated by [developerMode] and [features].
 */
internal fun buildSettingsSearchIndex(
    developerMode: Boolean,
    features: FeatureSwitches,
): List<SettingsSearchEntry<StarroadRoute>> = buildList {
    val rootTitle = tr("settings.title")

    fun visit(node: SettingsNode, parentTitle: String) {
        if (!node.visibleWhen(developerMode, features)) return
        val title = tr(node.titleKey)
        add(
            SettingsSearchEntry(
                key = node.key,
                title = title,
                subtitle = parentTitle,
                keywords = node.keywords,
                route = node.route,
                flashKey = node.flashKey,
            ),
        )
        for (item in node.items) {
            if (!item.visibleWhen(developerMode, features)) continue
            add(
                SettingsSearchEntry(
                    key = item.key,
                    title = tr(item.titleKey),
                    subtitle = title,
                    keywords = item.keywords,
                    route = node.route,
                    flashKey = item.flashKey,
                ),
            )
        }
        for (child in node.children) {
            visit(child, title)
        }
    }

    for (root in SETTINGS_DIRECTORY_ROOTS) {
        visit(root, rootTitle)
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
