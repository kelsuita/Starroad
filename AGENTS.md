# Starroad（星程）— Agent 接手指南

> 本文件供新接手的 AI Agent 快速了解项目架构、UI 规范、历史决策、构建与发布流程。修改代码前请先通读本文件。

---

## 1. 项目概况

- **应用名称**：星程（Starroad），本地优先的 Android 记账应用（参考小星记账功能与星愿 UI 工程风格）
- **包名**：`com.kelsuita.starroad`
- **构建环境**：Windows / PowerShell 5.1，`compileSdk = 37`（minor 2），`minSdk = 26`，`targetSdk = 37`，Java 21，`abiFilters = ["arm64-v8a"]`
- **核心依赖**：
  - **UI 主框架**：Miuix `0.9.5-rc06`（`miuix-ui` / `miuix-preference` / `miuix-nav` / `miuix-blur` / `miuix-glass` / `miuix-icons-symbol`）+ `backdrop:2.0.2` + `shapes:1.2.1`
  - **日期选择器**：COUI `2.3.0`（`io.github.suqi8.coui.kmp:coui-ui`，用于 `DateTimePickerSheet` 中的日历选择）
  - **报表图表**：MPAndroidChart `v3.1.0`（`ChartPage.kt` 饼图与趋势折线图）
  - **本地数据库**：Room `2.8.5`（当前 schema **v4**，`MIGRATION_3_4` 引入 `CategoryVectorEntity`）
  - **自动记账向量模型**：ONNX Runtime Android `1.19.2`，打包资产位于 `app/src/main/assets/vector/{bge-small-zh-v1.5-int8.onnx, preset_head_v1.bin, vocab.txt}`（已配置 `noCompress += listOf("onnx", "bin")`）
- **多语言文案**：集中存放于 `app/src/main/assets/i18n/zh-CN.json` 与 `en.json`，通过 `tr("key", ...)` 读取；`I18nTest` 会校验所有 key 在中英文包中完整对齐，**新增任何文案必须同步补齐中英文 JSON**。

### 本地参考仓库（只读参考）
- **星愿（Starswish，UI/组件/关于页/开发者模式参考）**：`C:\Users\28644\Documents\项目\软件`
- **小星原版逆向重建（业务功能与报表参考）**：`C:\Users\28644\Documents\项目\xiaoxing-original-rebuild`
- **Tally（自动记账规则、无障碍服务、向量分类与页面参考）**：`https://github.com/cypressincloud/Tally`（本地 fork：`C:\Users\28644\Documents\项目\tally`）

---

## 2. 目录结构

```
app/src/main/java/com/kelsuita/starroad/
├── MainActivity.kt               # 入口 Activity、edge-to-edge、预测性返回配置
├── StarroadApplication.kt        # Application 初始化
├── StarroadApp.kt                # 根组合：主题、Backdrop 层次、NavDisplay、底栏/侧边栏
├── RootBackCoordinator.kt        # 根返回调度（Android 14+ NavigationBackHandler）
├── data/                         # Room DB (v4)、Repository、Preferences、LCH 导入、备份、i18n
├── domain/                       # 纯业务引擎（Money、ChartEngine、CycleEngine、DetailFilterEngine 等）
├── auto/                         # 自动记账模块（移植自 Tally）
│   ├── StarroadAccessibilityService.kt  # 无障碍监听 + 300/900/1500ms 防饥饿防抖 + 5min 去重
│   ├── AutoOverlayHost.kt        # WindowManager ComposeView 悬浮 BottomSheet（绕过 ColorOS BAL）
│   ├── AutoConfirmActivity.kt    # 记账确认 Activity / AutoConfirmSheetHost
│   ├── A11yRuleEngine.kt / A11yRuleRepository.kt / A11yRuleModels.kt
│   ├── AutoAssetManager.kt / AutoTrackLogManager.kt
│   └── vector/                   # BGE-small-zh-v1.5 ONNX 推理与分类向量库
└── ui/                           # 全部 Compose 页面与共享组件
    ├── Cards.kt                  # CardSection、Card、AppCardRadius(20.dp)、Insets/FAB/AppBackHandler
    ├── Dialogs.kt                # AppDialog、DialogActionRow、DialogTextButton、AppConfirmDialog 等
    ├── GlassComponents.kt        # AppBottomSheet、SegmentedTypeRow、sheetMaxHeight、SheetTextAction
    ├── StarroadTopAppBar.kt      # GlassTopAppBar / TopAppBar / SmallTopAppBar 统一封装
    ├── Pickers.kt                # 账本/分类/账户(单账户+组合付款)/日期时间等选择器
    └── *Page.kt                  # 业务页面与设置二级页
```

---

## 3. 必须遵守的 UI 与架构规范（防回归红线）

> **Miuix 0.9.5-rc06 严格对齐**：任何 UI 改动必须对照 Miuix `0.9.5-rc06` 官方代码、文档、Demo 及 `miuix-guidelines` / `miuix-components` 技能；遇到规范矛盾或拿不准的设计取舍时，**先问用户再改**。

1. **分组小标题一律用 `CardSection`**（`ui/Cards.kt`）
   - 使用 `CardSection(title) { Card(...) { ... } }`，其内部直接组合 `SmallTitle(title, SectionTitlePadding)` 与卡片。
   - **禁止**引入负高度测量或负偏移 hack（历史上的 `SectionTitle` + `sectionSpacingReduction` 已彻底删除，曾反复引发标题与卡片重叠）。

2. **弹窗与 BottomSheet 必须统一走共享封装，且始终保持在组合树中**
   - BottomSheet 一律用 `AppBottomSheet(show = ..., ...)`（`ui/GlassComponents.kt`）；Dialog 一律用 `AppDialog` / `AppConfirmDialog` / `AppMessageDialog` / `AppLoadingDialog`（`ui/Dialogs.kt`），按钮行用 `DialogActionRow` / `DialogTextButton`。
   - **禁止**用 `if (show) AppBottomSheet(...)` 或 `if (show) AppDialog(...)` 条件包裹，必须常驻组合树靠 `show` 切换，确保进出场动画与 OverlayHost 生命周期正常。
   - **禁止**在各页面复制粘贴 `if (blurActive && modalBackdrop != null) GlassDialog else OverlayDialog`。

3. **BottomSheet 高度必须响应式，禁止写死绝对 dp 上限**
   - 统一使用 `Modifier.sheetMaxHeight(fraction = 0.66f)`（自动读取窗口高度并减去当前 IME 键盘高度），禁止写死 `heightIn(max = 520.dp)` 等在横屏或弹键盘时会截断的值。

4. **全站统一 Miuix 原生 G2 连续圆角，卡片内不画分割线**
   - 卡片圆角统一 `AppCardRadius`（`20.dp`）；局部容器/徽章/胶囊/日历格/拖拽浮起态使用 `squircleClip` / `squircleSurface` / `squircleBorder` / `squircleBackground`（Miuix 0.9.5 无 `SquircleShape` 类），不要随意混用普通 `RoundedCornerShape`。
   - 卡片内用留白与分组区分内容，不要手绘水平分割线。

5. **分段切换器规范**
   - 一律使用 `SegmentedTypeRow`（模糊开 -> `GlassSegmentedTabRow`；模糊关 -> 经典 `TabRowWithContour`）。
   - 特例：账户选择页“单账户 / 组合付款”使用 `SegmentedTypeRow(..., primaryFallback = true)`，保持**模糊开为玻璃分段、模糊关回归主色填充胶囊**。

6. **安全区与 Edge-to-Edge 沉浸**
   - 顶栏统一用 `StarroadTopAppBar`（内置 `horizontalCutoutPadding()`）；页面主内容用 `CenteredContentBox`（内置横屏挖孔避让与大屏居中限宽）。
   - 二级页滚动列表底部留白统一用 `pageBottomPadding(innerPadding, extra)`；二级页右下角 FAB 统一用 `Modifier.fabSafePadding()`。
   - 报销管理、周期记账、应收应付等列表页只保留右下角一个添加 FAB，不在右上角重复放添加按钮。

7. **返回键与预测性返回**
   - 页面内返回拦截一律使用 `AppBackHandler(enabled) { ... }`（底层为 `NavigationBackHandler`），与 `RootBackCoordinator` 共用分发栈；**禁止**在子页面混用旧版 `androidx.activity.compose.BackHandler`。

8. **列表与表单状态**
   - 所有 `LazyColumn` / `LazyRow` 的 `items(...)` 必须提供稳定 `key`。
   - 记账编辑页（`DetailCreatePage`）的核心草稿字段保持使用 `rememberSaveable` / `rememberTextFieldState`；系统输入法弹出时自动隐藏自绘 `NumericKeypad`；日期滚轮采用 `yyyy / MM / dd` 斜杠样式。

9. **自动记账与 LCH 导入约定**
   - ColorOS / Android 10+ 后台 `AccessibilityService` 调 `startActivity()` 会被 BAL 拦截，因此悬浮记账窗必须走 `AutoOverlayHost`（`WindowManager` `ComposeView`，优先 `TYPE_APPLICATION_OVERLAY`，回退 `TYPE_ACCESSIBILITY_OVERLAY`）。
   - `LchMapper` 导入小星 `.lch` 备份时，**跳过旧版自动记账规则表**，但保留通用设置项（如默认成员等）。
   - 主题设置页中的“自定义字体”当前按用户要求暂时禁用，“收支配色”已启用；不得残留“即将上线”占位文案。

10. **合规与文案红线**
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

1. **原子化提交（强制）**：每个独立改动（单个功能、单个修复或单个重构点）必须分开单独 commit，禁止把多个不相关或可拆分的改动打包进同一个大 commit。
2. **双仓库同步推送**：每次提交后同时推送到 GitHub (`origin`) 与 Gitee (`gitee`)。GitHub 需要本地代理 `http://127.0.0.1:7897`，Gitee 直连：

```powershell
$env:HTTPS_PROXY='http://127.0.0.1:7897'
git push origin main
Remove-Item Env:HTTPS_PROXY -ErrorAction SilentlyContinue
git push gitee main
```
