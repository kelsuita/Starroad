# Starroad（星程）— Agent 接手指南

> 本文件供新接手的 AI Agent 快速了解项目架构、UI 规范、历史决策、构建与发布流程。修改代码前请先通读本文件。

---

## 1. 项目概况

- **应用名称**：星程（Starroad），本地优先的 Android 个人记账应用（独立重写，参考小星记账业务体验、星愿 UI 工程风格与 Tally 自动记账能力）
- **包名**：`com.kelsuita.starroad`
- **许可证**：Apache License 2.0（SPDX：`Apache-2.0`，全文见根目录 `LICENSE`）
- **构建环境**：Windows / PowerShell 5.1，Gradle `9.9.4`，`compileSdk = 37`（minor 2），`minSdk = 26`，`targetSdk = 37`，Java 21，`abiFilters = ["arm64-v8a"]`
- **核心依赖**：
  - **UI 主框架**：Miuix `0.9.5-rc08`（`miuix-ui` / `miuix-preference` / `miuix-nav` / `miuix-blur` / `miuix-glass` / `miuix-icons-symbol`）+ `backdrop:2.0.2` + `shapes:1.2.1` + Compose `1.13.1` / `activity-compose:1.13.1`
  - **可选 Mochi 导航**：Mochi Compose `0.8.5`（`io.github.feice11:mochi-compose:0.8.5`，Apache-2.0，仅用于可选 Mochi 悬浮底栏与常驻侧栏；通过 `MochiNavThemeBridge` 隔离主题避免 `materialkolor 4.x/6.x` 冲突，模糊开启时使用 Mochi 原生 `MochiBackdrop` + `mochiGlassMaterials` AGSL 液态玻璃）
  - **日期选择器**：COUI `2.3.0`（`io.github.suqi8.coui.kmp:coui-ui`，用于 `DateTimePickerSheet` 中的日历选择）
  - **报表图表**：MPAndroidChart `v3.1.0`（`ChartPage.kt` 饼图/趋势图、`AccountDetailPage.kt` 资产走势图）
  - **本地数据库**：Room `2.8.5`（当前 schema **v6**，含 `MIGRATION_1_2` ~ `MIGRATION_5_6`，支持多标签 `tagIds`、交易关联 `DetailLinkEntity`、周期/分期与模板扩展字段、成员图标、常用分类排序、图表多账本范围、信用卡扩展与 `CategoryVectorEntity`）
  - **应用锁密码哈希**：BouncyCastle `bcprov-jdk18on:1.86`（Keyguard 风格 **Argon2id**：`argon2id$v=19$m=19456,t=3,p=1$<salt>$<hash>`，不绑定 Android Keystore，支持跨设备恢复备份后正常验证）
  - **自动记账向量模型**：ONNX Runtime Android `1.32.0`，打包资产位于 `app/src/main/assets/vector/{bge-small-zh-v1.5-int8.onnx, preset_head_v1.bin, vocab.txt}`（已配置 `noCompress += listOf("onnx", "bin")`）
- **多语言文案**：集中存放于 `app/src/main/assets/i18n/zh-CN.json`，通过 `tr("key", ...)` 读取；`I18nTest` 会静态扫描所有字面量 `tr(...)` 调用并校验完整性，**新增任何文案必须同步补齐 `zh-CN.json`**。`GenerateI18nSystemResources` 仅从 JSON 生成 `app_name`，系统级服务标签（如无障碍名称 `starroad_a11y_label`）单独维护在 `app/src/main/res/values/auto_strings.xml`（值为 `星程 · 自动记账`）。

### 本地参考仓库（只读参考）
- **星愿（Starswish，UI/组件/自定义字体/关于页/开发者模式参考）**：`C:\Users\28644\Documents\项目\软件`
- **小星原版逆向重建（业务功能与报表参考）**：`C:\Users\28644\Documents\项目\xiaoxing-original-rebuild`
- **Tally（自动记账规则、无障碍服务、向量分类与页面参考）**：`https://github.com/cypressincloud/Tally`（本地 fork：`C:\Users\28644\Documents\项目\tally`）

---

## 2. 目录结构

```
app/src/main/java/com/kelsuita/starroad/
├── MainActivity.kt               # 入口 Activity、edge-to-edge、主题与全局自定义字体、前台同步
├── StarroadApplication.kt        # Application 初始化与 appScope
├── StarroadApp.kt                # 根组合：Backdrop 层次、NavDisplay、底栏/侧边栏、单双栏迁移
├── RootBackCoordinator.kt        # 根返回调度（Android 14+ NavigationBackHandler）
├── data/                         # Room DB (v6)、Repository、Preferences、AppLock (Argon2id)、SchemeRouter (/create & /dialog)、CustomFontManager、FontDownloads、BackupArchive、i18n
├── domain/                       # 纯业务引擎（Money、ChartEngine、AssetReportEngine、CycleEngine、BudgetEngine（含日/法定工作日/法定节假日周期）、DetailFilterEngine、ReimbursementEngine、HomeSummaryCalculator、DetailImageCodec、MemberSplitCodec、AccountCurrencyRules、RecycleBinRules、CreditRecommendationEngine 等）
├── provider/                     # StarswishAccountProvider（signature|knownSigner + knownCerts 只读账户余额 ContentProvider，接入文档见 docs/STARSWISH_PROVIDER_GUIDE.md）
├── sync/                         # 万事达汇率自动更新、中国法定节假日更新、本地/WebDAV 备份、纯 Kotlin 账单导出/Excel 导入（sync/bill/{XlsxReader,BillExportWriter,ExternalBillImporter}）、LCH 导入与自定义图片恢复（sync/lch/{LchImportRepository,LchImageImporter}）、提醒调度（ReminderWorker：含信用卡还款与独立余额阈值通知渠道）
├── auto/                         # 自动记账模块（Tally 规则内核 + 独立隔离增强层）
│   ├── StarroadAccessibilityService.kt  # 无障碍监听（服务名「星程 · 自动记账」，feedbackAllMask + canRequestEnhancedWebAccessibility + 100ms 超时）+ resolveTargetRoot() 窗口回退 + 自定义/专用/内置优先级 + 防饥饿防抖 + 5 层去重
│   ├── AutoKeepAliveHelper.kt    # 独立保活层：前台保活通知（系统标准通知模板，依赖系统自带应用图标 + 记一笔/模板开关 + 账本范围 + 数据一/二四种内容 + 点击通知四种操作）+ 1×1 透明视图（默认关闭）；保持 serviceInfo.packageNames = null，由 onAccessibilityEvent 动态过滤包名；账本 monthStart 统一走全局 KEY_MONTH_START
│   ├── AutoPackageBridge.kt / StarroadExtraRules.kt / WeChatFallbackParser.kt  # 微信分身包名桥接、隔离扩展内置规则与对齐 Tally 的微信兜底解析器
│   ├── AutoMemoryStore.kt        # 独立记忆映射层：账本/分类/账户/商家/成员/标签/历史备注，分类映射双向同步 BGE 向量库
│   ├── AutoTransferEnhancer.kt   # 独立转账/还款双账户识别增强器（不侵入 Tally 兜底解析器）
│   ├── AutoOverlayHost.kt        # WindowManager ComposeView 悬浮 BottomSheet（绕过 ColorOS BAL）
│   ├── AutoConfirmActivity.kt / AutoImagePickerActivity.kt  # 记账确认 Activity / AutoConfirmSheetHost（账本切换/余额不足提醒/历史备注/附图片/标签多选遵循 tagDefaultMulti）与相册选图桥接
│   ├── A11yRuleEngine.kt / A11yRuleRepository.kt / A11yRuleModels.kt
│   ├── AutoAssetManager.kt / AutoTrackLogManager.kt / AutoDraftManager.kt  # 调试日志同步镜像至 Logcat tag `StarroadA11y`
│   └── vector/                   # BGE-small-zh-v1.5 ONNX 推理、预设头开关与 KNN 纠错学习
└── ui/                           # 全部 Compose 页面与共享组件
    ├── Cards.kt                  # CardSection、Card、AppCardRadius(20.dp)、Insets/FAB/AppBackHandler、深浅色收支语义色
    ├── Dialogs.kt                # AppDialog、DialogActionRow、DialogTextButton、AppConfirmDialog、rememberUnsavedChangesExitGuard（未保存修改退出确认，同时接 InterceptBack 与 AppBackHandler）
    ├── GlassComponents.kt        # AppBottomSheet（内置 imePadding、宿主锁定与 progressiveBlur 开关）、SegmentedTypeRow、ScrollableDimensionTabRow、sheetMaxHeight、SheetTextAction
    ├── PreferenceFlash.kt        # LazyScrollController / SettingsScrollController（derivedStateOf isScrolled）与搜索闪烁定位
    ├── StarroadTheme.kt          # StarroadThemeHost 共享主题宿主（全量继承主题模式/莫奈/纯黑/界面缩放/自定义字体与字重/收支色，供 MainActivity、AutoConfirmActivity 与 AutoOverlayHost 复用）
    ├── StarroadTopAppBar.kt      # GlassTopAppBar / TopAppBar / SmallTopAppBar 统一封装
    ├── StarroadNavigationBar.kt / MochiNavigationComponents.kt  # 悬浮底栏与横屏侧栏统一入口（底栏永久悬浮，已移除固定底栏；Miuix 普通/玻璃、Backdrop 2.0 液态玻璃、Mochi 底栏与常驻侧栏；lockBarGestures/lockMochiCapsuleGestures 防穿透；Mochi 模糊开启走原生 MochiBackdrop + mochiGlassMaterials，通过 MochiNavThemeBridge 隔离主题）
    ├── HomePage.kt / HomeBookPicker.kt / CoverBannerComponents.kt  # 首页、Eta 风格账本胶囊/玻璃弹层（超 8 本回落搜索弹窗）、1152:403 首页/账户自适应横幅与无预算空态卡
    ├── AccountsPage.kt / AccountDetailPage.kt / AssetReportPage.kt / AccountIcons.kt / AccountNameLocals.kt / AccountCreateFlowPages.kt / AccountEditPage.kt  # 账户页（含自定义显示项 AccountListDisplayOptions、hideType==1 零余额自动隐藏）、账户详情页（原生 Miuix 卡片横幅、右上角编辑+更多菜单、调整余额「将差额补记为收支」、提示条与还款/到期/年费状态卡、长按明细操作 BottomSheet 与批量多选栏）、独立资产报表页、126 项账户图标注册表（112 个一类一文件独立矢量品牌图标 + 14 个 Miuix 矢量符号，100% 补齐，方案 A 去套娃微染圆角底板，深色模式非满铺标统一柔和深灰底 #2B2D33，清单见 docs/ACCOUNT_ICONS_TODO.md）、小星三步新建账户流（含自定义类型编辑/删除、银行分组下拉排序菜单与 1:1 裁剪自定义图标）与四分组账户编辑页（含单阈值余额提醒与内置金额键盘）
    ├── MasterAvatars.kt / MasterManageComponents.kt / MasterListPages.kt / TagShopManagePages.kt / CategoryManagePage.kt / BookManagePage.kt / CoverPicker.kt  # 角色/标签/商家/分类/账本/币种管理（对齐小星：角色 9 内置头像+相册裁剪、商家分组+首字/相册圆头像、标签分组+8预设/ARGB色、分类大类排序/改大类/收入大类联动/tint 0..14/自定义图标、全局统一 1:1 裁剪器、搜索/批量跨账本复制&删&改分组/查看明细/转移明细）
    ├── CalendarPage.kt           # 日历页（对齐小星模式胶囊、数字格式、红绿颜色与 5 档热力图；支持左右横滑切月；顶栏不放日历图标，非今日时在添加明细 FAB 左侧显示「跳转今天」悬浮按钮）
    ├── BudgetPages.kt / AccountSortPage.kt  # 预算管理（含日/法定工作日/法定节假日）与分组内拖拽排序
    ├── SettingsDirectory.kt / SettingsEntryComponents.kt / SettingsPage.kt / TabletSettingsScreen.kt / SettingsRegistry.kt  # 声明式唯一目录树、星愿风格彩色图标（随莫奈统一，内部图形占比 22dp）、SettingsScaffold、统一根页 SettingsHomeScreen、GlassSearchOverlay 搜索与单双栏复用；全部设置搜索关键词通过 keywordsKey 存于 zh-CN.json（settings.search.*）
    ├── Pickers.kt                # 账本/分类/账户(单账户+组合付款+快速新建)/日期时间等选择器
    ├── DetailCreatePage.kt / DetailCreateSheets.kt / NumericKeypad.kt  # 记一笔主页面（点击顶栏标题弹出账本切换菜单；编辑页仅一项操作直接外提，拆分明细图标用 MiuixIcons.Symbol.SplitScreenVertical）、独立弹窗（币种、优惠、退款列表/编辑、分组胶囊 DetailTagPickerSheet 去放大镜并支持单/多选切换与管理入口、memberAmount `{"data":[...]}` 解析）与对齐小星的记账计算器键盘
    ├── DetailListPage.kt / DetailSearchPage.kt / RecycleBinPage.kt  # 统一 DetailListRow（全站复用，含设置页预览卡与 iconCenterVertical 图标上下居中开关）、更多明细自定义日期范围、多选批处理栏（长按 ActionSheet、选择态返回优先退出、复用 BatchEditSheet）、与设置页统一 Miuix GlassSearchOverlay 动画的明细搜索页、与回收站成组还原/彻底删除多选
    ├── DividerSettingsPage / ItemDivider / DividedVerticalLayout（data/DisplaySettings.kt DividerConfig） # 全局分隔线开关（总开关默认关；开启后含明细分隔线/预算分隔线/账户分隔线/报表分隔线/其他选项分隔线 5 个子开关与「分隔线占满宽度」开关，均默认关）
    ├── DetailLinkPage.kt         # 交易关联详情页（汇总/重命名/复制/取消关联/批量移出）
    ├── BackupPage.kt / BackupSheets.kt  # 本地/WebDAV 备份、账单导出（Excel .xlsx / CSV）、外部账单导入（含 .xlsx）与小星自定义图片恢复（SAF 目录/zip）
    ├── ChartPage.kt / ChartComponents.kt / ChartRankPage.kt  # 报表首页（标准折叠顶栏「报表」+ Eta 账本胶囊 + 顶部周期卡片 + 小星 3 Tab 周期选择器 + ScrollableDimensionTabRow + 关闭 MPAndroidChart 触摸拦截）与完整图表排行详情页
    ├── CustomFontSettingsPage.kt # 对齐星愿的自定义字体页（跟随系统/梦源宋体下载/本地导入/fvar 字重，无作用范围，硬编码预览文案）
    ├── ContributorsPage.kt       # 关于页 HyperCeiler 风格作者卡 + 贡献者二级页
    ├── AutoAccountingPage.kt / AutoKeepAliveGuidePage.kt  # 自动记账设置页（含健康卡片、启动无障碍检测、独立草稿箱 AutoDraftBoxPage）与保活引导页
    └── *Page.kt                  # 其余业务页面与设置二级页
```

---

## 3. 必须遵守的 UI 与架构规范（防回归红线）

> **Miuix 0.9.5-rc08 严格对齐**：任何 UI 改动必须对照 Miuix `0.9.5-rc08` 官方代码、文档、Demo 及官方 `miuix` 技能（`compose-miuix-ui/miuix-skills`）；遇到规范矛盾或拿不准的设计取舍时，**先问用户再改**。

1. **分组小标题一律用 `CardSection`**（`ui/Cards.kt`）
   - 使用 `CardSection(title) { Card(...) { ... } }`，其内部直接组合 `SmallTitle(title, SectionTitlePadding)` 与卡片。
   - **禁止**引入负高度测量或负偏移 hack（历史上的 `SectionTitle` + `sectionSpacingReduction` 已彻底删除）。

2. **弹窗与 BottomSheet 必须统一走共享封装，且始终保持在组合树中**
   - BottomSheet 一律用 `AppBottomSheet(show = ..., ...)`（`ui/GlassComponents.kt`，已内置 `.imePadding()` 与打开期间 `Glass`/`Overlay` 宿主锁定）；Dialog 一律用 `AppDialog` / `AppConfirmDialog` / `AppMessageDialog` / `AppLoadingDialog`（`ui/Dialogs.kt`），按钮行用 `DialogActionRow` / `DialogTextButton`。
   - **禁止**用 `if (show) AppBottomSheet(...)` 或 `if (show) AppDialog(...)` 条件包裹，必须常驻组合树靠 `show` 切换，且关闭期间用 `LaunchedEffect` 保留最后非空状态避免退场动画中途塌陷。
   - 底部弹窗内需要卡片或输入框时，统一使用 `SheetCard` / `SheetTextField`（自动适配玻璃与非玻璃态）；选择账户统一弹出 `AccountPickerSheet`（包括退款编辑弹窗）。
   - **输入框圆角与焦点描边红线**：`SheetTextField` / `GlassTextField` / `TextField` 自身已带 `16.dp` 圆角背景与聚焦主色描边，**禁止**再外包零内边距的 `SheetCard`（外层 `20.dp` 卡片会裁切内层 `16.dp` 焦点描边导致圆角不对应）；自定义聚焦描边（如账户余额键盘框）必须画在顶层覆盖层，使用 `TextFieldDefaults.CornerRadius` 与 `2.dp` 描边宽度。
   - 固定顶栏或图标选择等不需要顶部渐进模糊的 `AppBottomSheet` 应传 `progressiveBlur = false`；新建/编辑明细页的分类与账户选择 BottomSheet 高度为屏幕 `4/5`（`sheetMaxHeight(0.8f)`）。
   - 明细/周期/预算/模板/账户编辑页存在未保存修改时，统一使用 `Dialogs.kt` 的 `rememberUnsavedChangesExitGuard` 弹出退出确认，并在 `StarroadApp.kt` 对应路由联动 `swipeDismiss = if (backInterceptor.isActive) NavSwipeDirection.None else swipeDismissDir`。

3. **BottomSheet 高度必须响应式，禁止写死绝对 dp 上限**
   - 统一使用 `Modifier.sheetMaxHeight(fraction = ...)`（自动扣减顶部状态栏、底部导航栏/IME 与 `16.dp` 边距；当可用高度 `< 480.dp`（短屏/横屏/弹键盘）时自动按 `1f` 展开避免列表被压成 0），禁止写死 `heightIn(max = 520.dp)` 等绝对上限。

4. **全站统一 Miuix 原生 G2 连续圆角，卡片分隔线统一受 `DividerConfig` 控制**
   - 卡片圆角统一 `AppCardRadius`（`20.dp`）；局部容器/徽章/胶囊/日历格/拖拽浮起态使用 `squircleClip` / `squircleSurface` / `squircleBorder` / `squircleBackground`。
   - 卡片内不手绘孤立分割线：全站分隔线统一由 `LocalDividerConfig`（`data/DisplaySettings.kt` 的 `DividerConfig`）+ `ItemDivider` / `DividedVerticalLayout` 控制，设置页入口位于「外观与交互 → 明细列表样式」下方的 `DividerSettingsPage`（总开关默认关，开启后显示明细/预算/账户/报表/其他选项 5 个分项开关及「分隔线占满宽度」开关，均默认关）。

5. **分段切换器、维度 TabRow 与滚动性能规范**
   - 少量等宽分段切换统一使用 `SegmentedTypeRow`（账户选择器“单账户 / 组合付款”保持 `primaryFallback = true`）；多维度横向滚动切换（如报表/排行榜维度栏）统一使用 `ScrollableDimensionTabRow`（模糊开启走 `GlassScrollableTabRow` + 独立同级 `LayerBackdrop` + `shadow = null` + `GlassTabRowDefaults.primaryColors()`，模糊关闭回退 `TabRowWithContour`）。
   - 列表/页面滚动状态 `isScrolled` 必须通过 `derivedStateOf`（或 `rememberLazyScrollController()` / `rememberSettingsScrollController()`）读取，**禁止**在组合体顶层裸读 `scrollBehavior.state.overscrollOffset`；配合 `overScrollVertical` 的 `LazyColumn` 需传 `overscrollEffect = null`。首页在 `PullToRefresh` 下按官方 Miuix 规范不传 `topAppBarScrollBehavior`，而由内层 `LazyColumn` 顺序挂 `overScrollVertical -> nestedScroll(scrollBehavior)`，确保越界回弹与下拉刷新协同且不重复嵌套。
   - 卡片内部的多维度切换胶囊（如报表卡片内维度切换）关闭玻璃管线，直接使用 Miuix 普通标签栏（`TabRowWithContour`）。

6. **安全区、单双栏、横屏导航与 Edge-to-Edge 沉浸**
   - 顶栏统一用 `StarroadTopAppBar`（内置 `horizontalCutoutPadding()`）；页面主内容用 `CenteredContentBox`；二级页底部留白用 `pageBottomPadding(innerPadding, extra)`，右下角 FAB 用 `Modifier.fabSafePadding()`。
   - 小白条（系统导航条）全站沉浸：`AutoConfirmActivity`、`AutoOverlayHost` 与透明主题 `Theme.Starroad.Translucent` 均需保持 edge-to-edge 沉浸，页面与 `AppBottomSheet` 底部需为导航条预留安全留白。
   - `StarroadApp.kt` 的单双栏设置栈迁移必须以 `rememberSaveable` 的 `lastWideLayout` 判断真实布局变化，避免切换系统深色模式等配置重建时误将 `BookData` 压栈。
   - 顶栏存在多个操作按钮时，对照 Miuix 0.9.5 官方 Demo `MainPageTopBarActions`：相邻操作之间加 `Spacer(Modifier.width(8.dp))`；玻璃态图标 28dp，非玻璃态图标 24dp（如账户页搜索与「更多」）；编辑页顶栏保存图标统一使用 `MiuixTheme.colorScheme.onSurface`（禁止硬编码 `Color.Black`）。
   - 横屏导航栏：Miuix `GlassNavigationRail` 展开/收起动画按官方 OS4 `GlassRailWindowInsets` 实现；Mochi 悬浮侧栏在模糊开启时走原生 MochiBackdrop 玻璃采样（与悬浮底栏一致），停靠侧栏使用底色与 `0.5.dp` 分隔线；悬浮底栏/侧栏手势通过 `lockBarGestures` / `lockMochiCapsuleGestures` 锁定防止拖动穿透页面。

7. **返回键与预测性返回**
   - 页面内返回拦截一律使用 `AppBackHandler(enabled) { ... }`（底层 `NavigationBackHandler`），**禁止**混用旧版 `androidx.activity.compose.BackHandler`（仅 `RootBackCoordinator.kt` 保留一处兼容低版本/关闭预测性返回时的回退分支作为明确例外），且不得在同一页面同时注册 `InterceptBack` 与 `AppBackHandler` 造成双 pop。
   - `RootBackCoordinator` 必须置于 `NavDisplay` 之前组合（保证页面内弹窗/覆盖层具备更高 LIFO 返回优先级），且其 `homePageIndex` 需适配用户自定义导航顺序；`StarroadBackPreview` 仅在应用内存在可返回目标时注册，不得在根首页拦截系统返回桌面动画。

8. **列表、表单状态与主题设置约定**
   - 所有 `LazyColumn` / `LazyRow` 的 `items(...)` 必须提供稳定 `key`；主线程禁止同步解码原图、加解密或执行大文件磁盘 IO。
   - `DetailCreatePage` 的金额 `calcState` 及核心草稿字段使用 `rememberSaveable`；切换账本时需重置旧账本关联状态，编辑明细必须完整回填 `memberAmount`（单成员与多人分摊），记账键盘与计算器模式对齐小星原版（错误态确认不重置）。
   - **全站明细卡片、回收站与多选约定**：
     - 首页、明细页、关联页、报销管理、应收应付、回收站及设置页列表样式预览卡一律复用 `DetailListRow`（`DetailListPage.kt`）；`linkPriorityView` 开启且 `linkId` 指向有效关联时点击优先进入 `DetailLinkPage`；更多明细支持自定义日期范围（顶栏不放日历按钮）。
     - 回收站隐藏伴随行并随主单成组还原/彻底删除（`RecycleBinRules`），支持 Miuix 多选批量还原与彻底删除，并通过 `AccountNameLocals` 保留已删除账户名称。
     - 明细页与账户详情页长按明细均弹出与小星对齐的操作 `AppBottomSheet`（批量操作、复制、退款、取消关联、编辑、删除等）；进入选择模式后右上角「全选」已足够，底部不再重复放「全选」按钮；`BatchEditSheet` 在 `DetailListPage.kt` 中声明为 `internal` 供两页复用。
     - 选择模式/多选模式与存在未保存修改的编辑页（明细/周期/预算/模板/账户）按系统返回键必须先退出选择模式/收起键盘/弹出退出确认而不是直接退出页面（`AppBackHandler` 同步在 `StarroadApp.kt` 中拦截侧滑 `swipeDismiss`）。
     - 周期记账图标徽章使用 `MiuixIcons.Symbol.Replace`；已彻底删除语音记账功能。
   - **角色（Member）、基础资料类别管理与图片裁剪（对齐小星）**：
     - 角色统一称「角色」，默认角色切换、筛选与分摊共用统一选择器（内置新建按钮）；多人分摊 JSON 使用 `{"data":[...]}`，由 `ChartEngine`、`DetailFilterEngine` 与 `DetailCreateSheets` 统一解析（默认角色查看明细时同时匹配 `memberAmount == null` 的历史/LCH 明细）。
     - **角色头像**：`MemberAvatarRegistry`（`ui/MasterAvatars.kt`）完整映射小星 9 个内置头像编码（`m3, m2, m8, m7, m1, m6, m5, m4, m9` → `res/drawable/ic_member_1..9`，`res/raw/keep.xml` 声明 `tools:keep="@drawable/ic_acc_*,@drawable/ic_member_*"` 防止 R8 资源压缩误删）；默认全部使用原生 Miuix `Symbol` 柔和圆形徽章（`Profile / Child / FamilyGuardian / SharedMembers / Smile / HomeScreen / Woman / Pet / Man`），头像选择弹窗直接展示图标网格不显示 `Mx` 编码文字，详情见 `docs/MEMBER_AVATARS_TODO.md`。
     - **自定义图片统一裁剪**：所有自定义图片导入均经过系统裁剪（`CoverPicker.kt` 的 `rememberCoverCropPicker` 与 `rememberSquareImageCropPicker` 1:1 裁剪），账户/角色/商家/分类自定义图分别保存至 `filesDir/{account_icons,member_avatars,shop_icons,category_icons}/`，并已全部纳入 `BackupArchive` 备份与 `ImageStorageCleaner` 孤儿清理。
     - **类别管理统一能力（角色 / 标签 / 商家 / 分类）**：均支持搜索、拖拽排序（左栏分组 `DragReorderCard(wrapInCard = false)` 避免嵌套圆角卡片）、查看明细、转移明细（可选同时删除原项）、批量操作（跨账本复制、批量删除、标签/商家批量改分组）与删除前快捷转移。
       - 标签管理（`TagShopManagePages.kt`）：双栏分组（`TagGroupEntity`）+ 8 预设色（`1..8`）与任意 ARGB 自定义色（完整保留 LCH 导入色不截断）。
       - 商家管理（`TagShopManagePages.kt`）：双栏分组（`ShopGroupEntity`）+ 圆形首字头像 / 相册裁剪头像，禁止命名为「无商家」。
       - 分类管理（`CategoryManagePage.kt`）：支出常显大类、收入按 `features.incomeBigCategory` 联动显隐左栏大类；支持大类拖拽排序与操作菜单、小类改所属大类并同步更新明细、行内一键星标常用、相册自定义图标、`tint` 完整 `0..14`（不做 `.mod(14)` 截断）、恢复默认分类并自动按同名小类迁移明细、转账仅锁定「账户互转」「信用还款」。
       - 账本管理与币种管理：账本列表展示各账本明细数与「当前使用」标识、支持隐藏账本独立弹窗与清空账本明细；币种管理支持搜索与已启用币种拖拽排序。
     - 预算周期支持 每年 / 每月 / 每周 / 每日 / 法定工作日 / 法定节假日 / 自定义，周期切换在下方弹出底部选择菜单；按全局月份起始日（`KEY_MONTH_START`，不再被 `currentBook?.monthStart` 覆盖）计算，进度条展示当前应到达的时间进度点，日/法定工作日/法定节假日支持基准重置周期与剩余日均额度计算（`budget.daily_available` 文案为「剩余日均 %1$s」）；全站徽章图标通过 `UiComponents.kt` 的 `readableOnColor`（亮度阈值 `0.38f`）自动适配深浅色对比度。
   - **日历（对齐小星）**：
     - 模式胶囊为 `收支 / 支出 / 收入 / 结余`（默认 `收支`，索引 `0..3`）。
     - 金额固定两位小数（`HALF_UP`，不去掉 `.00`，无千分位），满 `100 万` 用 `万`、满 `1 亿` 用 `亿`，`9.sp` 等宽 `tnum`，格高 `60.dp`。
     - 收支模式无热力底色并同时展示绿色收入与红色支出（最多 2 行）；支出/收入/结余模式按当月均值 5 档透明度（`0.10..0.50`）显示热力背景及单行红/绿金额，结余正数带 `+` 且为绿、负数为红。
   - **账户页与资产报表（对齐小星）**：
     - 账户页顶栏右侧按钮顺序为 `添加账户 (iconAdd)` + `8.dp` + `资产报表 (iconChart)` + `8.dp` + `更多`（收纳搜索账户、隐藏账户、账户排序、展开/收起所有）；支持 `hideType == 1`（余额为 0 时自动归入隐藏账户）。
     - **账户图标与新建/编辑流（对齐小星）**：
       - 新建账户走三步流：`AccountTypeSelect`（选类型/新建与编辑删除自定义类型，自定义 ID 从 `101` 起且若仍有活跃或回收站账户使用则拦截删除，空类型物理删除；基础类型 `type=7` 统一命名为「借贷」并保留「债务」别名）→ 储蓄卡/信用账户/网络账户经 `AccountBankSelect`（顶部置顶「自定义」入口且无匹配时自动预填搜索关键词；信用账户预设包含花呗/京东白条/美团月付/抖音月付/分付/借呗/微粒贷/网商贷/百度有钱花/小鹅花钱及「XX银行信用卡」；邮储自动格式化为「邮储银行储蓄卡/信用卡」；华融湘江银行已更名为「湖南银行」并保留别名；储蓄卡/信用账户页右上角提供 `iconSort` 分组下拉菜单 `GlassIconDropdownMenu` / `OverlayIconDropdownMenu`，第一组单选「默认设置（常用银行 + 其他银行）/ 按 A-Z 排序」、第二组「倒序」开关并持久化偏好）→ `AccountEdit`（四组 `CardSection`：基础信息含图标与余额/信用卡欠款编辑、信用卡设置、账户设置含零余额自动隐藏与到期提醒、其他信息含备注/卡号/`otherInfo`）。修改已有账户币种时需提示并重算明细账户金额。
       - **余额阈值、内置金额键盘与未保存退出确认**：余额阈值提醒（`AccountExtrasStore` / `AccountDetailPage` / `ReminderWorker`）对齐小星单阈值 + 大于/小于（`thresholdCents` + `isGreater`，信用账户按欠款比较），使用独立通知渠道 `CHANNEL_BALANCE` 且不依赖信用卡还款提醒开关；信用卡还款提醒支持账单日后 N 天并统一按目标币种换算。`AccountEditPage` 余额输入采用内置金额键盘（支持表达式计算与一元负号 `-`），系统返回优先收起键盘（`AppBackHandler(enabled = keypadVisible)` 注册在退出守卫之后），激活态主色描边画在顶层且对齐 `TextFieldDefaults.CornerRadius`（`16.dp`）；编辑页退出统一经 `rememberUnsavedChangesExitGuard` 确认。
       - `AccountIconRegistry`（`ui/AccountIcons.kt`）映射全部 126 个内置账户图标（兼容 `.lch` 导入的中文 `icon` 名称、别名与历史整数 `iconRes` 编码；饿了么更名淘宝闪购保留别名、Dou分期更名抖音月付保留别名、新增渣打银行与卡组织银联、移除 360借条与挖财），**每个内置类型独立对应唯一 `res/drawable-nodpi/ic_acc_*.xml` 文件（不共享文件）**，现已 100% 补齐（112 个独立矢量品牌图标 + 14 个原生 Miuix 矢量符号；`res/raw/keep.xml` 声明 `tools:keep="@drawable/ic_acc_*,@drawable/ic_member_*"` 防止 R8 资源压缩误删）。`AccountIconSpecBadge` 采用统一满尺寸 G2 圆角容器：8 个实心方形 App 图标（`FULL_BLEED_SQUARE_RES_NAMES`，含京东小金库等）满版裁剪零套娃；其余 104 个品牌标按实际填充率光学归一化至视口 `59%–73%` 留白居中，浅色落品牌色 `8.5%` 微染底，深色统一落柔和深灰底 `#2B2D33`（已移除浅灰白底分支）；14 个通用类型（含公积金 `RealEstateAgency`、医保 `MedicalIdCard`）采用与 `CategoryIconBadge` 同风格的 Miuix 柔和浅底圆角徽章（`0.58f` 矢量符号），自定义相册图标经 1:1 裁剪满版铺入圆角槽并保存至 `filesDir/account_icons/`，已纳入 `BackupArchive` 备份与 `ImageStorageCleaner` 孤儿清理；清单见 `docs/ACCOUNT_ICONS_TODO.md`。
       - **账户详情页与自定义显示项**：`AccountDetailPage` 顶部余额横幅采用原生 Miuix `Card` 风格（`surfaceContainer` / `onSurface` / `onSurfaceVariantSummary` / `secondaryContainer`，不再使用蓝色渐变），右上角提供编辑与更多菜单（搜索明细、退出对账、到期提醒、年费管理、分期管理、标记已还、隐藏/显示、删除），对账模式图标统一为 `MiuixIcons.Symbol.BillBankStatement`；`AccountsPage` 提供「自定义显示项」`AppBottomSheet`（`AccountListDisplayOptions`）。
     - 资产报表为独立二级页（`StarroadRoute.AssetReport` / `AssetReportPage.kt` + `AssetReportEngine.kt`）：包含资产构成饼图、负债构成饼图（中心切换占比/金额）、净资产趋势折线图（可点击查点）、历期净资产变化明细表（默认展示最近 12 期并按需展开更多）与右上角报表设置弹窗（显示开关与 5–10 切片数）；三张大卡片的标题统一外提为 Miuix `CardSection(SmallTitle)`，卡片内部顶部的 `SegmentedTypeRow`（`insideCard = true`）置于图表上方，历期表头（截止日期 / 本期变化 / 净资产）合入历期卡片内部。
     - **资产报表统计口径**：资产/负债饼图按净资产账户实际正负分流（正余额进资产、负余额取绝对值进负债，确保总额等于分项之和）；外币历史变动与当前净资产统一采用「当前汇率重述」；历史趋势扣除未入账分期承诺以与当前余额口径一致；开启「待报销计入净资产」时，历史趋势按待报销支出入账日与关联报销回款日建模变动（支持批量合并报销不重复扣减，待报销资产统一按目标账本本位币换算）。
   - **报表页与图表排行（Miuix 化与小星对齐）**：
     - 底栏标签与页面标题统一为「报表」；`ChartPage.kt` 使用标准可折叠 `StarroadTopAppBar(title = "报表", expandable = true)` + 双 `LayerBackdrop` + `MiuixScrollBehavior` + `overScrollVertical` 滚动联动，右侧操作为规范 `TopBarIconButton`（隐藏金额 + `8.dp` + 报表设置）。
     - 多账本时顶栏左侧放置 Eta 风格玻璃账本范围胶囊（模糊开启走 `ChartScopePopup` / `GlassTransformPopup`，关闭走 `ChartScopeDropdownPopup` / `OverlayListPopup`），不再在列表中重复放置账本卡片，支持全部账本 / 单账本 / 多账本组合。
     - 列表首项为紧凑 Miuix 周期控制卡 `ChartPeriodControlCard`（左箭头 / 周期胶囊 / 右箭头，支持横滑切期并用 `rememberUpdatedState` 防闭包过期；模糊开启时卡片内部整行记录 `LayerBackdrop`，仅中间周期胶囊在独立背景层使用 `glassPanel(shading = false, shadow = GlassShadows.Float)` + `GlassTabRowDefaults.shape(36.dp)` 半圆胶囊 + `glassPress`，左右箭头保持普通 `IconButton`），点击弹出对齐小星的 `ChartPeriodPickerSheet`（按月 3×4 + 本月、按年 5×3 + 今年、自定义含全部/今日/本周/近7~365天及起止日期滚轮）；按月/按年切换必须按 `DatePeriods.clampMonthStart(monthStart)` 构造锚点，自定义区间需按实际区间重算 `ChartSummary`。
     - 报表主页各卡片（支出/收入/对比/小结）外层统一使用 `CardSection(SmallTitle)` 分区，内部摘要行使用 `squircleSurface(surfaceContainerHigh, 14.dp)` 柔和横幅与 `tnum` 等宽数字，支持图表金额折叠为 `k/w`（可在报表设置中开关），下钻列表透传成员与多账本子集筛选；底部弹窗均用 `SheetCard` 包裹；`ChartPage` 与 `ChartRankPage` 统一使用 `ScrollableDimensionTabRow`（旧 `ChartDimensionTabBar` 已移除）。
   - **声明式设置架构、星愿风格图标、账本主题色与首页约定**：
     - 「深色模式纯黑背景」开关保留在 `monetEnabled` 折叠区内（用户明确要求）；界面缩放默认值 `UI_SCALE_DEFAULT = 1.0f`（100%）；账本独立主题色通过 `bookThemeIndex` 应用到 `StarroadThemeHost` 全局配色，但**仅当 `appearance.monetEnabled == true` 时生效**：关闭莫奈取色时必须强制使用原生 Miuix `Light`/`Dark`（`stockPalette = true`），严禁被 `bookThemeIndex > 0` 覆盖；用户主动选择全局主题色时自动将当前账本 `BookEntity.theme` 清空为 `0`，`ThemeModePicker` 预览同步传入 `bookThemeIndex`。「使用系统标准 Toast」开关（`Appearance.useSystemToast`，默认关闭）位于「外观与交互 → 数据显示 → 设置页图标」正下方；开启后由 `StarroadApp.showNotice` 在 `Dispatchers.Main.immediate` 上触发系统 Toast 并在连续触发或退出时 `cancel()` 旧实例，同时保持 `SnackbarHost` 常驻组合树不卸载。
     - 导航栏设置（`NavBarSettingsPage`）：底栏永久悬浮（已移除「悬浮底栏」开关与固定底栏），仅保留悬浮样式切换（Miuix 普通、Miuix 玻璃、液态玻璃 Backdrop 2.0、Mochi 标签栏）；Mochi 标签栏布局（仅图标/标准）与「仅选中显示标签」选项直接展示在导航栏设置页，Mochi 悬浮样式默认「仅图标」+「仅选中显示标签」开；模糊关闭时液态玻璃自动回退到 Miuix 玻璃（模糊重新开启且用户未手动改过样式时自动切回）；开发者选项中的「液态玻璃模糊半径」（默认 `25/40px`）仅管辖 Backdrop 2.0 液态玻璃底栏的采样模糊强度。
     - 自定义首页在开启「Eta 风格账本选择」时下方折叠展开「大标题显示」开关（默认关闭），开启后首页在保留 Eta 账本胶囊的同时展开大标题「首页」；首页与账户横幅统一采用 `1152:403` 比例与最小高度自适应（`CoverBannerComponents.kt`）；首页快捷入口合并待报销/应收并包含草稿箱与商家。
     - 设置搜索空查询时展示 `buildSettingsQuickJumpEntries` 常用设置快捷入口；搜索跳转直接进入目标页（紧凑/双栏均按 `settingsRouteChain` 直接构建并截断父级返回栈，不再逐层闪跳），搜索过渡与明细搜索 `DetailSearchPage` 统一复用 Miuix `GlassSearchOverlay` 动画。
     - 「自定义字体」入口位于「外观与交互 → 主题」卡片内（模糊效果与收支配色之间），完整对齐星愿（跟随系统 / 梦源宋体 Full VF 前台服务下载 / 本地导入 / `fvar` 字重滑块），**不提供作用范围选项**（始终全局生效），预览文案硬编码为中文 `睡起觉微寒 梅花鬓上残`、英文 `The Quick Brown Fox Jumps`、数字 `0123456789 !@#$%&`。
     - 设置架构由 `SettingsDirectory.kt` 的 `SETTINGS_DIRECTORY_ROOTS` 作为**唯一数据源**驱动：`SETTINGS_SECONDARY_ROOTS`、父子归属、单双栏 `settingsRouteChain`、标题与 `buildSettingsSearchIndex` 全部自动派生，禁止再手写平行映射或搜索表；`MorePage.kt` 已移除，底栏第 4 项、入栈 `SettingsRoot` 与平板左栏统一复用 `SettingsHomeScreen` + `settingsDirectoryItems`。**全部设置项与子项的搜索关键词统一存于 `zh-CN.json`（`settings.search.<key>`，由 `keywordsKey` 引用），禁止在 Kotlin 中硬编码搜索关键词或用户可见文案**。
     - 外观与交互布局约定：`DisplaySettings` 中「显示记账时间」改名「时间」并连同「日期简写」移入「明细列表样式」二级页；「隐藏系统明细」紧跟在「明细列表格式」下方；「明细列表样式」新增「图标上下居中」开关（`DetailListStyleConfig.iconCenterVertical`，默认关）并重排开关顺序；深浅色预览卡同步 Miuix `0.9.5-rc08` 莫奈色板与平滑圆角。
     - 设置根页卡片排布为：① `账本与基础资料`（含账本管理、预算管理、5 类分类、标签/角色/商家、唯一币种与汇率入口）；② `自动记账`（独立大卡片，位于「账本与基础资料」正下方，不融进其他大卡片）；③ `记账`（直接铺偏好 section，并收入周期/报销/应收应付/模板工具卡与功能开关，不再套「偏好设置」中间层）/ `报表与统计` / `外观与交互`（主题 / 显示与格式 / 导航与首页 / 交互，含「明细列表样式」下的 `DividerSettingsPage`）/ `通知`；④ `扩展与工具`（URL Scheme 与最近任务隐藏）/ `安全与隐私`；⑤ `数据管理`（备份、导入与回收站）；⑥ `通用与关于`（语言 + 作者卡/贡献者/鸣谢，版本号移至右侧仅显示版本号并和星愿对齐）+ `开发者选项`（仅开发者模式显示）。全设置树最多两级，仅「备注设置 → 常用备注」为第三级列表管理。
     - 设置图标完全对齐星愿（`SettingsEntryComponents.kt` 的 `SettingsAccentResolver` + `SettingsEntryIcon`）：`28.dp` G2 圆角方块 + `22.dp` 内部符号（对齐小米设置占比），默认配色下各模块彩色，开启莫奈或自定义主题色时自动统一为 `primary` / `onPrimary`；仅设置根页与搜索分组首行显示图标块（可在设置中开关图标显示，默认开启），二级设置页保持纯文字。
     - 首页预算卡只要 `showBudgetFeature && homeConfig.showBudgetCard` 就显示，无预算时展示空态卡（`home.budget_empty` = `暂无显示在首页的预算或目标`），点击卡片或右上角「更多预算」（`home.more_budget`）跳转预算管理。
     - 折叠区、开关与新增项应使用 `AnimatedVisibility` 或 `MiuixExpandableContent` 提供展开/收起动画，避免死开关（如已移除的 `hideBudgetMore`）或快捷入口重复胶囊（如重复的「日历」）。
     - 账户排序页（`AccountSortPage.kt`）按分组各自独立拖拽重排并持久化顺序，不再使用混乱的全局自定义排序。
   - **关于页与贡献者（HyperCeiler 风格）**：
     - 关于页语言卡片下方放置 HyperCeiler 风格作者卡（`Kelsuita` + `drawable-nodpi/avatar_kelsuita.jpg`），同卡片内不分割追加「贡献者」入口（`StarroadRoute.Contributors`，归 `About` 子路由）；贡献者页包含 `jyfyge`（`drawable-nodpi/avatar_jyfyge.jpg`）与主页链接。该改动已同步至星愿 `Miuix_0.9.5` 分支。

9. **自动记账、汇率、图表交互与跨应用数据约定**
   - 自动记账新增能力（`AutoKeepAliveHelper`、`AutoMemoryStore`、`AutoTransferEnhancer`、`AutoPackageBridge`、`StarroadExtraRules`）必须保持独立文件隔离，不破坏 Tally 规则 JSON `version = 1` 协议；保活通知与 1×1 透明视图均默认关闭。保活常驻通知与普通快捷记账通知（`QuickRecordNotification`）相互独立，开启后使用系统标准通知模板（`NotificationCompat`，不调用 `setLargeIcon`，应用图标由系统自带）展示实时数据，支持：`显示记一笔按钮`、`显示模板按钮` 开关；`账本`（当前账本或指定账本）；`数据一` / `数据二` 四选一（`显示统计数据` 可再选 13 项指标、`显示账户余额` 可再选账户、`今日支付推荐（免息最长的信用账户）` 由 `CreditRecommendationEngine` 计算、`不显示`）；`点击通知操作` 四选一（点通知打开应用、点通知暂停/恢复、仅打开应用、记一笔，旧配置自动迁移；标准模板不支持单独点击左侧图标，暂停/恢复始终保留为通知快捷操作）。通知始终保留 `暂停/开启` 快捷操作，数据变更与跨日时自动刷新。
    - 无障碍服务标签由 `res/values/auto_strings.xml` 的 `starroad_a11y_label` 控制（当前为 `星程 · 自动记账`），在 `AndroidManifest.xml` 中引用；`starroad_accessibility_config.xml` 使用 `accessibilityFeedbackType="feedbackAllMask"`、`canRequestEnhancedWebAccessibility="true"` 与 `notificationTimeout="100"`。
   - **微信主端无障碍限制与合规边界**：实测微信（`com.tencent.mm`）对未在白名单内的无障碍服务返回 `childCount=0`（0 可读节点）。**严禁**将 `StarroadAccessibilityService` 类名伪装/改名为 `com.google.android.accessibility.selecttospeak.SelectToSpeakService` 或任何系统/第三方应用服务以绕过微信限制；必须保持真实类名。若需补齐微信支付/转账/收款提醒，走合规的系统 `NotificationListenerService` 通知监听路径。
   - **无障碍抓取与解析对齐 Tally**：`AutoPackageBridge` 不忽略 `com.tencent.mm.ui.LauncherUI`（确保叠在 `LauncherUI` 上的弹窗/小程序支付页不被跳过）并支持微信分身包名复用全部微信规则；`StarroadAccessibilityService` 在 `rootInActiveWindow` 为空或系统/输入法窗口时通过 `resolveTargetRoot()` 回退优先选择目标应用窗口，按「自定义规则 > 专用兜底解析器 > 内置规则」优先并尊重分组单应用禁用开关，调试模式下空节点抓取记录 `0 可读节点` 警告并同步写入 Logcat tag `StarroadA11y`；`WeChatFallbackParser` 覆盖对齐 Tally 的微信红包/支付确认/商家转账与提现/小程序支付成功等模式，`A11yRuleRepository` 微信账单正则支持千分位且避免「收款方」「申请退款」误判为收入。
   - `AutoKeepAliveHelper` 保持 `serviceInfo.packageNames = null`，包名过滤统一在 `onAccessibilityEvent` 中完成，避免 ColorOS 下动态改写 `serviceInfo` 导致无障碍失效。
   - 悬浮记账窗必须走 `AutoOverlayHost`（绕过 ColorOS BAL），且 `AutoConfirmActivity` 金额格式化必须使用 `Locale.ROOT` 防止逗号小数 Locale 放大 100 倍；重复账单编辑态隐藏「存为草稿」按钮；确认悬浮窗支持三态去重、信息芯片与 `AutoImagePickerActivity` 相册选图桥接，首页提供未读草稿箱横幅，自动记账页提供健康卡片与启动无障碍检测，`AutoKeepAliveGuidePage` 提供保活引导。
   - 图表首页的 `PieChart` / `LineChart` 必须 `setTouchEnabled(false)`，避免拦截外层卡片点击跳转 `ChartRankPage`；封面图自定义图片遮罩统一采用浅色 `#26000000` / 深色 `#55000000` 均匀暗罩；图表数值统一两位小数。
   - 默认汇率接口为万事达汇率（GitHub / 简中优先 Gitee `starwish-rates`），默认开启自动联网更新；中国法定工作日支持联网更新节假日数据。
   - 星愿只读余额查询通过 `StarswishAccountProvider`（`signature|knownSigner` + `res/values/starswish_certs.xml` + 运行时 UID 证书校验）提供，接入规范见 `docs/STARSWISH_PROVIDER_GUIDE.md`。
   - `LchMapper` 导入小星 `.lch` 备份时严格对齐 `C:\Users\28644\Documents\项目\小星解密\lch_标准输出_2026-12-19\小星lch标准输出规范.md`（含 `weekStart` 0=周日转 7、`accountSort` 1/2 修正、默认角色保留、`home_quick_entry` 裸数组与 `313`、`click_detail_to_link -> linkPriorityView`、缺失 `AppConfigEntity` 键补齐、跳过旧版自动记账规则表等）；同时归一化小星默认账本 `BookEntity.theme = 0` 与 `monthStart = 0`，补齐 `hide_time -> showRecordTime`、`theme_amount -> expenseRedIncomeGreen` 与 `calendar_week_start`（ISO `1..7` / `0 -> 7`，缺 `ConfigEntity` 时回退写入 `KEY_WEEK_START`）同步；`LchImportRepository` 导入完成后触发 `ReminderScheduler.sync` 与 `StarroadAccessibilityService.refreshRunningInstance()`，`AutoConfirmActivity` 标签选择器遵循 `tagDefaultMulti`。备份页同时支持通过 `LchImageImporter` 从 SAF 目录或 zip 恢复小星自定义图片，并支持纯 Kotlin 账单导出（Excel `.xlsx` / CSV）与 Excel `.xlsx` / CSV 账单导入；`BackupArchive` 与 `ImageStorageCleaner` 已纳入分类向量（`CategoryVectorEntity`）与多图账单附图（`DetailImageCodec`）。
   - 首次启动在 `DatabaseSeeder` 等待建库完成后再对外提供数据，且不再重建用户已删除的默认账本。

10. **合规、许可与文案红线**
    - 项目采用 Apache-2.0（SPDX：`Apache-2.0`）；分发或修改时须保留版权与许可证声明、提供协议全文并标注修改过的文件。
    - 移植自 Tally、AndroidLiquidGlass 等 Apache-2.0 项目的代码须保留原版权/许可证声明（文件头注明来源与修改），不得移除原有 SPDX 标识；新增依赖或打包资产须确认许可证兼容。
    - **禁止**在 App 的任何用户可见文案（`assets/i18n/*.json`、关于页、鸣谢页、更新日志、应用描述等）中出现“抄袭小星记账”“照搬小星”“复刻小星”或任何暗示抄袭/侵权的表述，规避版权与法律风险。
    - **禁止**伪装或冒用系统/第三方应用的包名、无障碍服务类名（如 `com.google.android.accessibility.selecttospeak.SelectToSpeakService`）或权限身份来绕过微信等应用的无障碍访问控制。

---

## 4. 构建、测试与真机安装

在项目根目录 `C:\Users\28644\Documents\projects\starroad` 执行（PowerShell 5.1，不使用 `&&`）：

```powershell
# 运行全部单元测试 + 构建 Release APK（离线加速）
.\gradlew.bat :app:testDebugUnitTest :app:assembleRelease --offline

# Release APK 输出路径
# app\build\outputs\apk\release\app-release.apk

# 真机安装（ADB 路径）
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb devices
& $adb install -r .\app\build\outputs\apk\release\app-release.apk
```

---

## 5. Git 提交与推送规范

1. **原子化提交（强制）**：每个独立改动（单个功能、单个修复或单个重构点）必须分开单独 commit，禁止将多个不相关或可拆分的改动打包进同一个大 commit。
   - **禁止用 PowerShell heredoc 管道写中文**：PowerShell 5.1 的 `@'...'@ | python -` 会按系统 ANSI 代码页转换标准输入，中文字面量会变成 `????` 写入源码/i18n/文档。含中文的文件必须使用 UTF-8 安全的 `write` / `edit` 工具，或先用 `write` 写出 UTF-8 脚本文件再执行；提交前用 `git grep -n '????'` 检查确认没有乱码。
2. **默认仅本地提交，不推远端**：除非用户明确要求推送，否则只做本地 `git commit`，不要推送到 GitHub (`origin`) 或 Gitee (`gitee`)。用户明确要求推送时，再同步推送双远端：GitHub 需要本地代理 `http://127.0.0.1:7897`，Gitee 直连：

```powershell
$env:HTTPS_PROXY='http://127.0.0.1:7897'
git push origin main
Remove-Item Env:HTTPS_PROXY -ErrorAction SilentlyContinue
git push gitee main
```
