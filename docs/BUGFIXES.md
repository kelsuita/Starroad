# 逆向参考 Bug 修复记录

本文件记录在独立重写星程（Starroad）过程中发现并修复的原版逻辑缺陷或边界问题。

| 编号 | 模块 | 现象 / 问题 | 星程修复方案 | 引入提交 |
| --- | --- | --- | --- | --- |
| BF-001 | 金额计算 | 浮点（Float/Double）直接累加容易导致分位尾差 | 全库与全计算链路统一采用 `Long` 整数分，导入时用 `BigDecimal(x.toString())` `HALF_UP` 转分 | `f4e6a17` |
| BF-002 | 导入映射 | 备份条目名若硬编码单个文件名，版本/后缀微调即失效 | `LchDecryptor` 按 `v4.0.8_*` 模式匹配并给出带版本号的明确错误提示 | `614b824` |
| BF-003 | 应用锁导入 | 旧版九宫格手势锁与新版密码锁不兼容 | 导入 `.lch` 时主动丢弃旧九宫格锁与旧指纹开关并给出 Snackbar 提示，避免锁定无法解锁 | `614b824` |
| BF-004 | WebDAV 端口 | 服务器返回显式默认端口（如 `:443`）时可能误判不同源 | 统一使用 `effectivePort(url)`（`-1` 回退 `defaultPort`）比较同源 | 节点 C |
| BF-005 | 周期月末锚定 | 1 月 31 日创建的月周期在 2 月被截为 28 日后，后续月份可能永久漂移到 28 日 | `CycleEngine` 记录原始锚定日 `anchorDay`，3 月自动恢复为 31 日 | `f938042` |
| BF-006 | 图表「无标签/无商家」 | 隐藏「无标签/无商家」桶时若顺便重算分母，会导致占比与总支出失真 | `ChartEngine` 过滤显示桶但始终保留原始 `grandTotalCents` | `c713569` |
| BF-007 | 预算结转与统计口径 | 预算周期误排除了「不计入收支」明细或错误扣除了报销/预报账 | `BudgetEngine` 计入 `isNotInclude=1` 并严格排除报销/预报账与未结算项 | `b9e7ec3` |
| BF-008 | 备份恢复孤儿图片 | 备份不包含任何封面/明细图或仅含部分图片时，旧实现只清理 `covers/` 且在 `keptCovers` 为空时跳过 | 抽离 `ImageStorageCleaner` 统一覆盖 `covers/` 与 `images/`，恢复后及进程启动时执行安全清理（保留回收站引用） | 阶段 3 |
| BF-009 | 主题 / LCH 导入 | 小星默认账本 `AccountBookEntity.theme = 1` 被导入后，即使关闭莫奈取色仍由 `bookThemeIndex > 0` 强制走 `MonetLight`/`MonetDark`，导致关闭莫奈无效；主题预览卡未传 `bookThemeIndex` | `LchMapper` 导入账本时归一化 `theme = 0`；`StarroadThemeHost` 在 `monetEnabled == false` 时强制使用原生 Miuix `Light`/`Dark`（`stockPalette = true`）并忽略 `bookThemeIndex`；主动选择全局主题色时清空当前账本 `theme = 0`；`ThemeModePicker` 同步传入 `bookThemeIndex` 并补充提示文案 | `efe449c` |
| BF-010 | LCH 导入与设置同步 | 小星账本 `monthStart` 覆盖全局 `KEY_MONTH_START` 导致预算/保活不遵循设置页；`calendar_week_start` 映射错误且缺 `ConfigEntity` 时未补齐 `KEY_WEEK_START`；`hide_time`/`theme_amount` 未同步；导入后提醒与无障碍实例未刷新；自动记账标签多选忽略 `tagDefaultMulti` | 导入账本 `monthStart` 归一化为 `0`，`StarroadApp`/`AutoKeepAliveHelper` 统一走全局 `KEY_MONTH_START`；修正 `calendar_week_start`（ISO `1..7` 保留，`0 -> 7`）并在 `configRow == null` 时回退写入 `KEY_WEEK_START`；同步 `hide_time -> !showRecordTime` 与 `theme_amount -> expenseRedIncomeGreen`；导入后调用 `ReminderScheduler.sync` 与 `StarroadAccessibilityService.refreshRunningInstance()`；`AutoConfirmActivity` 遵循 `tagDefaultMulti` | `dd969f5` |
| BF-011 | 自动记账 / 微信无障碍抓取 | `com.tencent.mm.ui.LauncherUI` 被忽略导致叠在其上的支付/红包弹层不触发；ColorOS 动态改写 `serviceInfo.packageNames` 易导致无障碍异常；`rootInActiveWindow` 为空/系统/IME 时未回退 `windows`；微信兜底解析器覆盖不全；部分规则不支持千分位且将「收款方」「申请退款」误判为收入（另：微信对未白名单无障碍服务返回 `childCount=0`，不得伪装服务类名绕过） | 移除 `LauncherUI` 忽略项并扩充支付提示词；`AutoKeepAliveHelper` 保持 `serviceInfo.packageNames = null` 由 `onAccessibilityEvent` 动态过滤；`StarroadAccessibilityService` 增加 `resolveTargetRoot()` 窗口回退、对齐「自定义 > 专用 > 内置」优先级并接入错误日志；无障碍配置启用 `feedbackAllMask`、`canRequestEnhancedWebAccessibility="true"` 与 `notificationTimeout="100"`，调试日志镜像至 Logcat `StarroadA11y`；`WeChatFallbackParser` 覆盖红包/支付确认/商家转账与提现/小程序支付成功，修复规则千分位与收入关键词误判；微信主端合规补齐方向为 `NotificationListenerService` 通知监听 | `08ce02a` / `8159e2f` |
