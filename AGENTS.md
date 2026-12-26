# Starroad（星程）— Agent 接手指南

> 本文件供新接手的 AI Agent 快速了解项目架构、UI 规范、历史决策、构建与发布流程。修改代码前请先通读本文件。

---

## 1. 项目概况

- **应用名称**：星程（Starroad），本地优先的 Android 个人记账应用（独立重写，参考小星记账业务体验、星愿 UI 工程风格与 Tally 自动记账能力）
- **包名**：`com.kelsuita.starroad`
- **许可证**：Apache License 2.0（SPDX：`Apache-2.0`，全文见根目录 `LICENSE`）
- **构建环境**：Windows / PowerShell 5.1，Gradle `9.9.4`，`compileSdk = 37`（minor 2），`minSdk = 26`，`targetSdk = 37`，Java 21，`abiFilters = ["arm64-v8a"]`
- **核心依赖**：
  - **UI 主框架**：Miuix `0.9.5-rc06`（`miuix-ui` / `miuix-preference` / `miuix-nav` / `miuix-blur` / `miuix-glass` / `miuix-icons-symbol`）+ `backdrop:2.0.2` + `shapes:1.2.1` + Compose `1.13.1` / `activity-compose:1.13.1`
  - **日期选择器**：COUI `2.3.0`（`io.github.suqi8.coui.kmp:coui-ui`，用于 `DateTimePickerSheet` 中的日历选择）
  - **报表图表**：MPAndroidChart `v3.1.0`（`ChartPage.kt` 饼图/趋势图、`AccountDetailPage.kt` 资产走势图）
  - **本地数据库**：Room `2.8.5`（当前 schema **v6**，含 `MIGRATION_1_2` ~ `MIGRATION_5_6`，支持多标签 `tagIds`、交易关联 `DetailLinkEntity`、周期/分期与模板扩展字段、成员图标、常用分类排序、图表多账本范围、信用卡扩展与 `CategoryVectorEntity`）
  - **应用锁密码哈希**：BouncyCastle `bcprov-jdk18on:1.86`（Keyguard 风格 **Argon2id**：`argon2id$v=19$m=19456,t=3,p=1$<salt>$<hash>`，不绑定 Android Keystore，支持跨设备恢复备份后正常验证）
  - **自动记账向量模型**：ONNX Runtime Android `1.32.0`，打包资产位于 `app/src/main/assets/vector/{bge-small-zh-v1.5-int8.onnx, preset_head_v1.bin, vocab.txt}`（已配置 `noCompress += listOf("onnx", "bin")`）
- **多语言文案**：集中存放于 `app/src/main/assets/i18n/zh-CN.json`，通过 `tr("key", ...)` 读取；`I18nTest` 会静态扫描所有字面量 `tr(...)` 调用并校验完整性，**新增任何文案必须同步补齐 `zh-CN.json`**。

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
├── domain/                       # 纯业务引擎（Money、ChartEngine、CycleEngine、BudgetEngine、DetailFilterEngine、ReimbursementEngine 等）
├── provider/                     # StarswishAccountProvider（signature|knownSigner + knownCerts 只读账户余额 ContentProvider，接入文档见 docs/STARSWISH_PROVIDER_GUIDE.md）
├── sync/                         # 万事达汇率自动更新、中国法定节假日更新、本地/WebDAV 备份、LCH 导入、提醒调度
├── auto/                         # 自动记账模块（Tally 规则内核 + 独立隔离增强层）
│   ├── StarroadAccessibilityService.kt  # 无障碍监听 + 防饥饿防抖 + 5 层去重
│   ├── AutoKeepAliveHelper.kt    # 独立保活层：前台保活通知 + 1×1 透明视图（默认关闭）+ 动态 serviceInfo.packageNames
│   ├── AutoMemoryStore.kt        # 独立记忆映射层：账本/分类/账户/商家/成员/标签/历史备注，分类映射双向同步 BGE 向量库
│   ├── AutoTransferEnhancer.kt   # 独立转账/还款双账户识别增强器（不侵入 Tally 兜底解析器）
│   ├── AutoOverlayHost.kt        # WindowManager ComposeView 悬浮 BottomSheet（绕过 ColorOS BAL）
│   ├── AutoConfirmActivity.kt    # 记账确认 Activity / AutoConfirmSheetHost（账本切换/余额不足提醒/历史备注/附图片）
│   ├── A11yRuleEngine.kt / A11yRuleRepository.kt / A11yRuleModels.kt
│   ├── AutoAssetManager.kt / AutoTrackLogManager.kt / AutoDraftManager.kt
│   └── vector/                   # BGE-small-zh-v1.5 ONNX 推理、预设头开关与 KNN 纠错学习
└── ui/                           # 全部 Compose 页面与共享组件
    ├── Cards.kt                  # CardSection、Card、AppCardRadius(20.dp)、Insets/FAB/AppBackHandler、深浅色收支语义色
    ├── Dialogs.kt                # AppDialog、DialogActionRow、DialogTextButton、AppConfirmDialog 等（会话内锁定宿主）
    ├── GlassComponents.kt        # AppBottomSheet（内置 imePadding & 宿主锁定）、SegmentedTypeRow、sheetMaxHeight、SheetTextAction
    ├── PreferenceFlash.kt        # LazyScrollController / SettingsScrollController（derivedStateOf isScrolled）与搜索闪烁定位
    ├── StarroadTopAppBar.kt      # GlassTopAppBar / TopAppBar / SmallTopAppBar 统一封装
    ├── Pickers.kt                # 账本/分类/账户(单账户+组合付款+快速新建)/日期时间等选择器
    ├── DetailCreatePage.kt       # 记一笔主页面
    ├── DetailCreateSheets.kt     # 记一笔独立弹窗（币种、优惠、退款列表/编辑、标签/成员选择器、memberAmount 解析）
    ├── DetailListPage.kt         # 统一 DetailListRow（全应用复用）与双层多选批处理栏（含批量编辑）
    ├── DetailLinkPage.kt         # 交易关联详情页（汇总/重命名/复制/取消关联/批量移出）
    ├── ChartPage.kt / ChartRankPage.kt  # 报表首页（关闭 MPAndroidChart 触摸拦截、顶栏滑切）与完整图表排行详情页
    ├── CustomFontSettingsPage.kt # 对齐星愿的自定义字体页（跟随系统/梦源宋体下载/本地导入/fvar 字重，无作用范围）
    └── *Page.kt                  # 其余业务页面与设置二级页
```

---

## 3. 必须遵守的 UI 与架构规范（防回归红线）

> **Miuix 0.9.5-rc06 严格对齐**：任何 UI 改动必须对照 Miuix `0.9.5-rc06` 官方代码、文档、Demo 及 `miuix-guidelines` / `miuix-components` 技能；遇到规范矛盾或拿不准的设计取舍时，**先问用户再改**。

1. **分组小标题一律用 `CardSection`**（`ui/Cards.kt`）
   - 使用 `CardSection(title) { Card(...) { ... } }`，其内部直接组合 `SmallTitle(title, SectionTitlePadding)` 与卡片。
   - **禁止**引入负高度测量或负偏移 hack（历史上的 `SectionTitle` + `sectionSpacingReduction` 已彻底删除）。

2. **弹窗与 BottomSheet 必须统一走共享封装，且始终保持在组合树中**
   - BottomSheet 一律用 `AppBottomSheet(show = ..., ...)`（`ui/GlassComponents.kt`，已内置 `.imePadding()` 与打开期间 `Glass`/`Overlay` 宿主锁定）；Dialog 一律用 `AppDialog` / `AppConfirmDialog` / `AppMessageDialog` / `AppLoadingDialog`（`ui/Dialogs.kt`），按钮行用 `DialogActionRow` / `DialogTextButton`。
   - **禁止**用 `if (show) AppBottomSheet(...)` 或 `if (show) AppDialog(...)` 条件包裹，必须常驻组合树靠 `show` 切换，且关闭期间用 `LaunchedEffect` 保留最后非空状态避免退场动画中途塌陷。
   - 底部弹窗内需要卡片或输入框时，统一使用 `SheetCard` / `SheetTextField`（自动适配玻璃与非玻璃态）；选择账户统一弹出 `AccountPickerSheet`（包括退款编辑弹窗）。

3. **BottomSheet 高度必须响应式，禁止写死绝对 dp 上限**
   - 统一使用 `Modifier.sheetMaxHeight(fraction = ...)`（自动扣减顶部状态栏与底部导航栏/IME 高度），禁止写死 `heightIn(max = 520.dp)` 等在横屏或弹键盘时会截断的值。

4. **全站统一 Miuix 原生 G2 连续圆角，卡片内不画分割线**
   - 卡片圆角统一 `AppCardRadius`（`20.dp`）；局部容器/徽章/胶囊/日历格/拖拽浮起态使用 `squircleClip` / `squircleSurface` / `squircleBorder` / `squircleBackground`。
   - 卡片内用留白与分组区分内容，不要手绘水平分割线。

5. **分段切换器与滚动性能规范**
   - 分段切换统一使用 `SegmentedTypeRow`（账户选择器“单账户 / 组合付款”保持 `primaryFallback = true`）。
   - 列表/页面滚动状态 `isScrolled` 必须通过 `derivedStateOf`（或 `rememberLazyScrollController()` / `rememberSettingsScrollController()`）读取，**禁止**在组合体顶层裸读 `scrollBehavior.state.overscrollOffset`；配合 `overScrollVertical` 的 `LazyColumn` 需传 `overscrollEffect = null`。

6. **安全区、单双栏与 Edge-to-Edge 沉浸**
   - 顶栏统一用 `StarroadTopAppBar`（内置 `horizontalCutoutPadding()`）；页面主内容用 `CenteredContentBox`；二级页底部留白用 `pageBottomPadding(innerPadding, extra)`，右下角 FAB 用 `Modifier.fabSafePadding()`。
   - `StarroadApp.kt` 的单双栏设置栈迁移必须以 `rememberSaveable` 的 `lastWideLayout` 判断真实布局变化，避免切换系统深色模式等配置重建时误将 `BookData` 压栈。

7. **返回键与预测性返回**
   - 页面内返回拦截一律使用 `AppBackHandler(enabled) { ... }`（底层 `NavigationBackHandler`），**禁止**混用旧版 `androidx.activity.compose.BackHandler`。
   - `StarroadBackPreview` 仅在应用内存在可返回目标时注册，不得在根首页拦截系统返回桌面动画。

8. **列表、表单状态与主题设置约定**
   - 所有 `LazyColumn` / `LazyRow` 的 `items(...)` 必须提供稳定 `key`；主线程禁止同步解码原图、加解密或执行大文件磁盘 IO。
   - `DetailCreatePage` 的金额 `calcState` 及核心草稿字段使用 `rememberSaveable`；编辑明细必须完整回填 `memberAmount`（单成员与多人分摊）。
   - **主题设置页约定**：
     - 「深色模式纯黑背景」开关保留在 `monetEnabled` 折叠区内（用户明确要求）。
     - 「自定义字体」入口位于「外观」卡片内（模糊效果与收支配色之间），完整对齐星愿（跟随系统 / 梦源宋体 Full VF 前台服务下载 / 本地导入 / `fvar` 字重滑块），**不提供作用范围选项**（始终全局生效）。

9. **自动记账、汇率、图表交互与跨应用数据约定**
   - 自动记账新增能力（`AutoKeepAliveHelper`、`AutoMemoryStore`、`AutoTransferEnhancer`）必须保持独立文件隔离，不破坏 Tally 规则 JSON `version = 1` 协议；保活通知与 1×1 透明视图均默认关闭。
   - 悬浮记账窗必须走 `AutoOverlayHost`（绕过 ColorOS BAL），且 `AutoConfirmActivity` 金额格式化必须使用 `Locale.ROOT` 防止逗号小数 Locale 放大 100 倍；重复账单编辑态隐藏「存为草稿」按钮。
   - 图表首页的 `PieChart` / `LineChart` 必须 `setTouchEnabled(false)`，避免拦截外层卡片点击跳转 `ChartRankPage`；封面图自定义图片遮罩统一采用浅色 `#26000000` / 深色 `#55000000` 均匀暗罩。
   - 默认汇率接口为万事达汇率（GitHub / 简中优先 Gitee `starwish-rates`），默认开启自动联网更新；中国法定工作日支持联网更新节假日数据。
   - 星愿只读余额查询通过 `StarswishAccountProvider`（`signature|knownSigner` + `res/values/starswish_certs.xml` + 运行时 UID 证书校验）提供，接入规范见 `docs/STARSWISH_PROVIDER_GUIDE.md`。
   - `LchMapper` 导入小星 `.lch` 备份时跳过旧版自动记账规则表，保留通用设置项。

10. **合规、许可与文案红线**
    - 项目采用 Apache-2.0（SPDX：`Apache-2.0`）；分发或修改时须保留版权与许可证声明、提供协议全文并标注修改过的文件。
    - 移植自 Tally、AndroidLiquidGlass 等 Apache-2.0 项目的代码须保留原版权/许可证声明（文件头注明来源与修改），不得移除原有 SPDX 标识；新增依赖或打包资产须确认许可证兼容。
    - **禁止**在 App 的任何用户可见文案（`assets/i18n/*.json`、关于页、鸣谢页、更新日志、应用描述等）中出现“抄袭小星记账”“照搬小星”“复刻小星”或任何暗示抄袭/侵权的表述，规避版权与法律风险。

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
2. **双仓库同步推送**：每次提交后同时推送到 GitHub (`origin`) 与 Gitee (`gitee`)。GitHub 需要本地代理 `http://127.0.0.1:7897`，Gitee 直连：

```powershell
$env:HTTPS_PROXY='http://127.0.0.1:7897'
git push origin main
Remove-Item Env:HTTPS_PROXY -ErrorAction SilentlyContinue
git push gitee main
```
