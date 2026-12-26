# 星程（Starroad）开发进度

## 阶段 1（核心 MVP）

### 节点 A（已完成）
- [x] 更新 COUI skill 与离线参考文档
- [x] 初始化 Git 仓库、Apache-2.0 许可证、独立 Release keystore、GitHub/Gitee 双远端
- [x] Gradle 工程骨架（AGP 9.5.3 / Kotlin 2.5.0 / KSP 2.3.16 / Room 2.8.5 / Miuix 0.9.5-rc06 / COUI 2.3.0 / LiquidGlass）
- [x] 品牌与启动图标资源接入、i18n (`assets/i18n/zh-CN.json`)
- [x] Room 数据库（20 张表）、首次启动种子数据、纯 Kotlin 计算器
- [x] `.lch` 小星 4.0.8 备份完整导入链路（zip4j + LMDB + ObjectBox + Mapper + 黄金单测）
- [x] Miuix 壳层（4 Tab + HorizontalPager + 宽屏 NavigationRail + 液态玻璃底栏）与节点 A 页面（首页、账户页、图表占位、更多页、设置首页、数据备份与恢复 `.lch` 导入、自动记账占位）
- [x] 单测、Debug 构建通过；待下方 Release 签名校验与双远端推送收尾

### 节点 B1（已完成）
- [x] 扩展 Room DAO、`DetailRepository` 事务层（退款子单重建/级联软删、多账户拆分、迁账本）
- [x] `CalculatorEngine`、`DetailValidator`（全部 9 条规则）、`DetailFilterEngine` 及单测
- [x] 玻璃组件与选择器（账本/分类/账户双布局+多选分配/标签/商家/成员/币种/`NumberPicker` 日期时间）
- [x] 记一笔 / 编辑 / 只读系统单 + 自绘数字键盘（含 `+ - × ÷` 连续计算、长按清空、再记/保存）
- [x] 明细列表（按月日分组、按年/全部 COUI 可展开分组、长按多选 + `FloatingToolbar` 迁账本/删除、无导出）、搜索页、筛选弹层、热力图日历（宽屏左右分栏）
- [x] 接通首页账本切换、搜索、日历、更多明细、编辑明细与记一笔入口

### 节点 B2（已完成）
- [x] 扩展 Room DAO、`MasterDataRepository`（账本/账户/分类/标签/商家/角色/币种事务 CRUD 与纯规则守护）、`AccountingSettings` 与 `MasterDataRulesTest`
- [x] 新增 `GlassMenuPreference` / `AppDropdownPreference`（模糊时走 `GlassDropdownPopup`，关闭回退 `OverlayDropdownPreference`）与长按 `DragReorderCard`
- [x] 账户详情（余额调整系统单、按月汇总、COUI 可展开年月明细、带账户上下文记一笔）、账户新建/编辑、账户拖动排序与排序方式切换
- [x] 基础资料管理（多账本管理与自定义封面、分类左右双栏管理、标签/商家/角色/币种管理）
- [x] 记账设置全部子页（偏好设置、备注与常用备注管理、13 项记账选项排序显隐、再记重置项多选、报销设置、关联设置、定位权限请求）
- [x] 实时接线首页 FAB 位置与账本自定义封面、记账页初始类型/常用分类数/再记重置项与数字键盘参数

### 节点 C1（已完成）
- [x] 新增 `DisplaySettings` / `ReminderSettings` / `ExtensionSettings`、`Appearance.withMonet` 与纯黑模式、回收站 DAO 与 `MasterDataRepository` 恢复/彻底删除方法及 `NodeC1RulesTest`
- [x] 移植 `AppUpdates` / `UpdateNotifications` / `UpdateDownloadService`（发布源指向 `kelsuita/Starroad`，SHA-256 + 包名 + 签名证书校验）
- [x] 新增 WorkManager `ReminderWorker` / `ReminderPlanner` / `BootReceiver`（每日记账提醒、信用账户还款日 7/3/0 天提醒、借贷到期提醒）
- [x] 新增 `SchemeRouter` / `SchemeActivity`（`starroad://api/create` 与兼容 `xxjz://api/create`，默认关闭）与接口文档页
- [x] 主题与显示全部 5 组设置、`ThemeModePicker`、`PageScalePreference`、`StarroadBackPreview`、自定义首页（封面/文字颜色/三指标/模块拖动排序）、底栏实时预览、明细列表样式、功能开关、开发者选项（`LiquidBarBlurPreference`）
- [x] 关于页（Hero 三段淡出、连点 10 次开开发者模式、更新状态机、语言下拉、Starroad 链接）、鸣谢页（含「致敬小星记账」说明，无字体/句子服务）、通知与提醒页、回收站（明细/账户/账本三栏还原与彻底删除）、扩展功能页
- [x] 实时接线纯黑背景、主页导航顺序预设（更多固定最右）、首页/账户封面点击逻辑与明细样式

### 节点 C2（已完成，阶段 1 收官）
- [x] 20 张 Room 实体接入 `@Serializable`，扩展 DAO 全表读取，`AppLock` / `Biometrics` / `LocalBackupPolicy` / `WebDavSettings`（Android Keystore AES-GCM + 设备绑定 pepper）与 `NodeC2RulesTest`
- [x] 星程自有 ZIP 备份归档 `BackupArchive`（明文剥离 WebDAV 凭据、AES-256 加密含凭据、永不包含应用锁、附件失败不回滚核心数据、单事务全表恢复）
- [x] 本地 SAF 自动备份 `LocalBackupService`（目录授权/设备名/间隔/保留份数/仅 Wi-Fi/列表恢复删除）与坚果云/WebDAV 云盘 `WebDavClient` / `WebDavBackupService` / `WebDavBackupWorker` / `QuickSync`（远端目录 `Starroad/`、后缀 `.swenc`）
- [x] 备份内容选择弹层、可选密码弹窗、快速同步冲突弹窗、`LocalBackupPage`、`WebDavBackupPage`
- [x] 安全与隐私 `AppLockSettingsPage` 与全屏锁屏门 `AppLockGate`（4–128 位密码、抖动与持久化冷却、生物识别开启前实测校验与超时、独立截图保护 `FLAG_SECURE`、熄屏锁定、`SchemeActivity` 锁校验）
- [x] 实时接线 `MainActivity` 生命周期、全量设置重载、`StarroadApp` 路由与 872 条中文文案

## 阶段 2（完整功能）

### 节点 2A（已完成）
- [x] Room v1 → v2 迁移：新增 `cycle_plan` 表与 `MIGRATION_1_2`、`CyclePlanDao`，导出并核对 `2.json`；备份升级至 v2（兼容恢复 v1 备份），`.lch` 导入清空旧周期计划
- [x] 纯领域引擎：`CycleEngine`（4 类周期/分期、7 种频率含月末锚定、3 种结束条件、暂停跳过不补账、分期均摊与信用承诺扣减）、`ReimbursementEngine`（分批/全额结算与差额收支）、`ReceivablePayableEngine`（单笔拆分/多笔合并物理删源/逐条确认 +1ms）、`BalanceCalculator` / `NetAssetsCalculator` / `DetailValidator` 联动
- [x] `CycleRepository` 与 `DetailRepository` 事务扩展（申请账单分期记录、消费/账单分期本金与手续费入账、提前结清、亲情卡余额重置、报销关联与差额单、预报账确认与物理删）
- [x] 新增 `CycleListPage` / `CycleEditPage`、`ReimbursementPage`、`ReceivablePayablePage`，扩展 `DetailCreatePage` 报销/应收应付/不计入预算胶囊，解锁「更多」页卡 1 全部 4 项入口，接线首页/账户页非空摘要卡及前台 `onResume` 补生成
- [x] `zh-CN.json` 增至 1006 条，`Stage2ARulesTest` 及全部 43/43 单测通过

### 节点 2B（已完成）
- [x] 引入 Vico `3.4.0`（`com.patrykandpatrick.vico:compose:3.4.0`，无 Material 3 包装），经 `javap` 核对精确 API 并在鸣谢页补充 Vico 条目
- [x] 新增 `ChartHomeConfig` / `ChartCardIds`、`DetailFilterCriteria` 下钻过滤字段与纯领域 `ChartEngine`（6 维度、净额、排除不计入/报销待处理/预报账、保留 `isReimbursement`、「无标签/无商家」显隐保持总额不变、趋势与周期小结）
- [x] 新增 `ChartPage`（替换 `ChartPlaceholderPage`）：Vico 圆环图 + 柱状/折线收支对比 + 报表小结、6 维度切换、单账本/全部账本切换、点击排行/柱点下钻至 `DetailListPage`
- [x] 新增 `ChartSettingsPage`（`每月起始日` 1–28、`每周起始日` 周一–周日）与 `CustomChartHomePage`（3 项开关 + 长按拖动排序），解锁设置页卡 2「报表与统计」入口
- [x] `zh-CN.json` 增至 1062 条，`Stage2BRulesTest` 及全部 47/47 单测通过

### 节点 2C（已完成）
- [x] Room v2 → v3 迁移：新增 `template` 表与 `MIGRATION_2_3`、`TemplateDao`，扩展 `BudgetDao`，导出并核对 `3.json`；备份升级至 v3（兼容恢复 v1/v2 备份），`.lch` 导入清空旧模板
- [x] 新增纯领域 `BudgetEngine`（月/年/周/自定义、计入 `isNotInclude` 排除报销与预报账、多维筛选含 `tag=0` 无标签哨兵、结余自动结转与过期转移清理）并接线 `HomeSummaryCalculator` 三项预算指标；新增 `BudgetRepository` 与 `TemplateRepository`（含一键自动入账 `source = 6`）
- [x] 新增 `BudgetListPage` / `BudgetEditPage`（含预算转移与明细下钻）与 `TemplateListPage` / `TemplateEditPage` / `TemplatePickerSheet`（长按拖动排序、记一笔一键套用/存为模板）
- [x] 首页接线预算进度卡、可自定义快捷入口胶囊栏、FAB 长按动作（首次弹选择并记住：模板 / 语音记账）；更多页卡 1 补充预算管理与记账模板；`MainActivity.onResume` 补齐预算结转结算
- [x] `zh-CN.json` 增至 1138 条，`Stage2CRulesTest` 及全部 50/50 单测离线通过

### 节点 2D（已完成，阶段 2 收官）
- [x] 纯领域搜索引擎 `SettingsSearchEngine`（多词 AND 匹配、同义词/旧称关键词、确定性相关性排序）
- [x] 统一设置路由登记表 `SettingsRegistry`（`SETTINGS_SECONDARY_ROOTS`、`settingsParentRoot`、`settingsEffectiveRoot`、`settingsRouteChain`、`settingsPageTitle`、动态显隐 `buildSettingsSearchIndex` 与单双栏共用 `SettingsDetailContent`）
- [x] 新增 `SettingsScrollColumn` 与 `LocalHideTopBarBack`，在主题/导航/自定义首页/明细样式/功能开关/开发者选项/记账设置/偏好设置/报销设置/报表设置/通知与提醒/应用锁/扩展功能/备份与恢复/关于页补齐 `preferenceFlashTarget` 滚动高亮定位
- [x] 单栏 `SettingsPage` 接入顶栏搜索与 Miuix `GlassSearchOverlay`（含 `InterceptBack` 收起与常用设置快捷跳转）；新增宽屏双栏 `TabletSettingsScreen`（共享 5 组目录、`holdDownState` 父模块高亮、内联搜索触发、`settingsPaneStack` 子栈及二级根隐藏返回键）
- [x] `StarroadApp` 托管 `settingsPaneStack` 与搜索态，支持窄屏 ↔ 宽屏尺寸变化时无损保留当前设置页与子栈
- [x] `zh-CN.json` 增至 1142 条，`Stage2DRulesTest` 及全部 53/53 单测离线通过

## 阶段 3（收尾与后置项）
- [x] 「移除最近任务」开关与实现（`ExtensionSettings.excludeFromRecents`、扩展功能开关、设置搜索索引、`MainActivity` `AppTask.setExcludeFromRecents` 实时生效）
- [x] 孤儿图片清理 `ImageStorageCleaner`（覆盖 `covers/` 与 `images/`，保留回收站引用；备份恢复后与启动时执行一次）
- [x] 清理全工程 Kotlin 编译警告（Release 编译 0 警告）
- [x] `zh-CN.json` 增至 1144 条，补齐 `Stage3RulesTest`（全部 56/56 单测通过）与 `docs/BUGFIXES.md`
- [x] 全面 UI/Miuix 0.9.5 合规修复：页面底色统一 `surface`、单一 `MiuixTheme` 根与纯黑模式、`GlassTopAppBar` 官方 `bandBrush` 与 `TopBarIconButton`、全部顶栏滚动状态接线、`AppBottomSheet` 顶部 `innerPadding` 与 `SheetCard`/`SheetTextField`/`SheetTextAction` 回退、`DialogTextButton` 与对话框间距、`GlassSearchOverlay` 顶部预留、宽屏 `GlassNavigationRail` `railInset` 与双栏参数、关于页 `AboutBackground`、分类搜索与图标网格、明细多选工具栏（编辑/合并/关联/对账）、图表主题色与日期胶囊、`MorePage` 严格卡 1 顺序、首页官方 `FloatingActionButton`
- [ ] 自动记账后续完善（按 §6 保持占位壳子，后续按需推进）
- [ ] 模拟器/真机 UI、深浅色、宽屏旋转与无障碍实测回归
