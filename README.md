# 星程（Starroad）

> 清晰、克制、本地优先的 Android 个人记账应用。

一个使用 Kotlin + Jetpack Compose 独立重写的 Android 记账应用。界面基于 **Miuix 0.9.5-rc08**，采用 HyperOS 风格的大标题折叠、G2 连续圆角、莫奈取色、毛玻璃与液态玻璃底栏，并支持大屏/平板双栏自适应布局。

[下载安装](https://github.com/kelsuita/Starroad/releases/latest) · [反馈问题](https://github.com/kelsuita/Starroad/issues) · [Gitee 镜像](https://gitee.com/kelsuita/Starroad)

---

## 简介

星程专注做好本机记账：不强制注册账号、不放广告、不接入统计与行为追踪 SDK，所有账目与附件都保存在设备私有存储中。

金额底层统一采用 `Long` 整数分存储与运算，避免浮点精度误差；数据库基于 Room（SQLite），兼顾多账本、多币种、多账户组合付款、多人分摊、退款、分期与周期记账、预算、报销、应收应付以及本地离线自动记账。

---

## 功能一览

### 记账与明细

- **四种记账类型**：支出、收入、转账（含手续费与扣费方式）、借贷（含利息与约定还款日）
- **组合付款与多人分摊**：单笔收支支持多账户按金额拆分付款、多成员按金额分摊，编辑时完整保留分摊记录
- **优惠与多笔退款**：支持按「优惠金额」或「原价」录入优惠，列表以删除线展示原价对照；支持多笔部分/全额退款，退款账户支持独立选择与跨币种换算
- **附件与快捷能力**：支持账单图片压缩保存、地理位置记录、多标签与商家管理、记账模板（含一键自动保存模板）、自定义快捷键盘与常用分类置顶
- **明细列表、交易关联、筛选与日历**：全应用统一的明细行布局（标题旁优惠标签与周期/图片/关联状态图标、原价删除线对照、右侧账户名、独立 `#标签`/报销/退款/不计入标签行与行内图片缩略图）；支持按月（按天折叠）/ 按年（按月折叠）浏览、双层多选批处理栏（全选与实时选中净额、迁移/批量编辑/合并/关联/对账/删除）、交易关联汇总管理页与「优先查看关联明细」开关、多条件筛选方案与日历热力视图

### 账户与资产

- **多账户分组**：现金、储蓄卡、信用卡、网络账户、投资理财、储值卡、虚拟账户、借贷账户及自定义分组，支持长按拖拽排序与隐藏账户
- **信用卡与扩展能力**：支持额度/共享额度、账单日/还款日、年费免除刷卡次数/金额统计、余额预警、对账勾选与近 12 个月资产走势折线图
- **净资产计算**：支持多币种按汇率折算至账本本位币、可选将待报销金额计入净资产

### 图表与统计

- **多维报表与排行详情**：支持按周 / 按月 / 按年 / 全部 / 自定义日期区间统计（顶栏支持左右滑切周期），支持单账本、全部账本及自定义多账本范围；按小类、大类、标签、商家、账户、成员维度展示环形饼图、月度趋势面积图与收支对比柱状图，点击卡片进入完整图表排行详情页（支持前 5~10 项饼图显示、全部项占比进度条、按月趋势排行与每日收支排行）并逐级下钻至对应明细
- **收支摘要**：支持记录并展示每期收支总结

### 预算、周期、报销与应收应付

- **多维度预算**：支持总预算与按分类/账户/标签/商家组合筛选的细粒度预算、预算分组、预算结转与预算调拨
- **周期与分期记账**：支持按日/周/月/年及「中国法定工作日」（联网更新节假日与调休补班日）自动入账；支持消费分期与账单分期，可逐期自定义本金与手续费
- **报销与应收应付**：独立的待报销/已报销管理（支持多笔合并报销与部分报销）、应收/应付管理（支持自定义实收/实付金额核销）

### 本地离线自动记账与外部集成

- **无障碍识别与规则引擎**：支持微信、支付宝、云闪付、美团、京东等常见消费场景的内置与自定义无障碍规则、微信分身包名配置、事件级动态包名过滤、可选前台保活通知与 1×1 透明保活视图（均默认关闭）、账户资产映射、转账/还款双账户识别与 5 层去重管道
- **记忆映射与离线向量分类**：内置量化版 `BGE-small-zh-v1.5`（ONNX Runtime 本地推理）+ 预设分类头 + 商户/文本记忆映射（账本、分类、账户、商家、成员、标签与默认项），分类记忆与向量模型双向同步学习，全程离线不上传账单文本
- **悬浮确认窗与草稿箱**：基于 `WindowManager` Compose 悬浮窗（绕过后台启动限制），支持收起/展开胶囊、顶部账本切换、账户余额不足提醒、历史备注快选与附账单图片；草稿箱支持未读提醒与已保存自动记账明细查看
- **URL Scheme 与星愿生态**：支持 `starroad://api/create` 直接记账与 `starroad://api/dialog` 拉起确认弹窗（同时兼容 `xxjz://`）；提供受 `signature|knownSigner` 保护的只读 `ContentProvider` 供星愿直接读取实时账户余额（详见 [星愿接入文档](docs/STARSWISH_PROVIDER_GUIDE.md)）

### 备份、导入与数据安全

- **本地加密备份**：支持定时自动备份与手动导出加密压缩包（含数据库、设置与附件），可自定义保留份数
- **WebDAV 云备份**：支持加密上传至任意 WebDAV 服务、定时同步、前台快速冲突检测与一键恢复
- **多来源迁移**：支持导入小星记账 `.lch` 备份文件，以及微信/支付宝导出的账单 CSV（支持外部账户映射记忆）
- **回收站与应用锁**：误删账单、账户、账本可在回收站恢复；支持基于 Argon2id 的 PIN 密码（跨设备恢复可验证）与生物识别应用锁、切后台/锁屏自动上锁、防截屏与最近任务隐藏

### 主题、字体与交互

- **Miuix 0.9.5-rc08 视觉体系**：浅色 / 深色 / 跟随系统、莫奈取色（含 7 种自定义种子色、Material 3 调色板风格与 2021/2025 色彩规范、深色模式纯黑背景）、顶栏与底栏实时毛玻璃 / 液态玻璃效果
- **自定义字体**：内置「跟随系统 / 梦源宋体 Full VF（按需约 60 MB 前台服务下载，支持后台进度通知与长按删除）/ 本地导入 TTF·OTF」，自动解析 OpenType `fvar`/`name` 表提供可变字重与实例磁吸滑块，全局生效
- **大屏与系统体验**：支持平板/折叠屏双栏设置与侧边导航栏、首页模块排序与快捷入口自定义、预测性返回手势与横移返回、桌面快捷方式与控制中心磁贴

---

## 隐私与联网说明

星程坚持**本地优先**，无账号系统、无广告、无第三方统计 SDK。应用仅在以下明确场景发起网络请求，其余所有记账与自动分类均在本地完成：

| 功能 | 触发条件 | 说明 |
| --- | --- | --- |
| 万事达汇率更新 | 默认开启自动更新，或手动刷新 | 从 GitHub / Gitee（简中优先）拉取公开汇率 JSON，不上传任何个人数据 |
| 中国法定节假日更新 | 周期记账使用法定工作日或前台同步 | 获取公开节假日与调休数据，仅用于周期排期计算 |
| 梦源宋体 Full VF 下载 | 仅在用户主动点击下载时触发 | 从 Gitee / GitHub Release 下载约 60 MB 字体文件至应用私有目录 |
| WebDAV 备份与同步 | 仅在用户主动配置服务器后触发 | 加密后上传至用户自己配置的 WebDAV 地址，凭据仅存本机 |
| 版本更新检查 | 打开应用或关于页手动检查 | 查询 GitHub Releases 最新版本信息 |

Android 系统自动备份与设备迁移已关闭（`allowBackup="false"`），卸载应用会删除本机私有数据，换机或重装前请先使用应用内本地备份或 WebDAV 备份导出数据。

---

## 构建与安装

### 环境要求

- JDK 21
- Android SDK Platform 37（minor 2）
- Gradle `9.9.4`（仓库已内置 Gradle Wrapper）
- 目标设备：Android 8.0（API 26）及以上，`arm64-v8a`

### 本地编译与测试

在项目根目录执行（Windows PowerShell）：

```powershell
# 运行全部单元测试
.\gradlew.bat :app:testDebugUnitTest

# 构建 Debug APK
.\gradlew.bat :app:assembleDebug

# 构建 Release APK（已配置 keystore.properties 时自动签名）
.\gradlew.bat :app:assembleRelease
```

输出路径：
- Debug APK：`app/build/outputs/apk/debug/app-debug.apk`
- Release APK：`app/build/outputs/apk/release/app-release.apk`

使用 ADB 安装到设备：

```powershell
adb install -r app/build/outputs/apk/release/app-release.apk
```

### Release 签名配置

正式 Release 包不会回退到调试签名。如需本地打正式签名包，可参考根目录的 `keystore.properties.example` 创建 `keystore.properties`（已被 `.gitignore` 忽略，切勿提交到仓库）：

```properties
storeFile=path/to/your-release.keystore
storePassword=YOUR_STORE_PASSWORD
keyAlias=your_alias
keyPassword=YOUR_KEY_PASSWORD
```

---

## 技术栈与项目结构

- **语言与框架**：Kotlin、Jetpack Compose `1.13.1`、Room `2.8.5`（Schema v6）、WorkManager、OkHttp 5、Zip4j
- **UI 组件**：[Miuix](https://github.com/compose-miuix-ui/miuix) `0.9.5-rc08`、[COUI](https://github.com/suqi8/coui) `2.3.0`、[AndroidLiquidGlass / backdrop](https://github.com/Kyant0/AndroidLiquidGlass)、[MPAndroidChart](https://github.com/PhilJay/MPAndroidChart) `v3.1.0`
- **本地推理**：ONNX Runtime Android `1.32.0` + `BGE-small-zh-v1.5` int8

```text
app/src/main/java/com/kelsuita/starroad/
├── MainActivity.kt               # 入口 Activity、主题与全局自定义字体、前台同步
├── StarroadApp.kt                # 根导航、底栏/侧边栏、Backdrop 层次与单双栏适配
├── data/                         # Room DB (v6)、Repository、偏好设置、自定义字体、备份归档、i18n
├── domain/                       # 纯业务引擎（金额、余额、净资产、图表、预算、周期、报销、筛选）
├── provider/                     # 星愿只读账户余额 ContentProvider（signature|knownSigner）
├── sync/                         # 汇率、节假日、本地/WebDAV 备份、LCH 导入、账单 CSV 导入与提醒
├── auto/                         # 无障碍自动记账、保活、记忆映射、转账增强、悬浮确认窗与 ONNX 向量分类
└── ui/                           # 全部 Compose 页面、弹窗与共享组件
docs/
└── STARSWISH_PROVIDER_GUIDE.md   # 星愿读取星程账户余额接入文档
app/src/main/assets/
├── i18n/zh-CN.json               # 集中式文案包
└── vector/                       # 本地离线 BGE-small-zh-v1.5 量化模型与词表
app/src/test/                     # 核心规则、导入与文案单元测试
```

---

## 致敬与鸣谢

- **致敬小星记账**：星程向小星记账的记账体验致敬，本项目为完全独立重写的应用，与厦门承星创想科技有限公司及小星记账无隶属关系。本项目不复制原版商标、图标、字体、截图等品牌资源，界面与代码均为独立实现。
- **自动记账参考**：自动记账规则与本地向量分类思路参考自开源项目 [Tally（柏芸记账）](https://github.com/cypressincloud/Tally)。
- **开源项目**：感谢 [Miuix](https://github.com/compose-miuix-ui/miuix)、[AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)、[MPAndroidChart](https://github.com/PhilJay/MPAndroidChart)、[ONNX Runtime](https://github.com/microsoft/onnxruntime)、[BGE-small-zh-v1.5](https://huggingface.co/BAAI/bge-small-zh-v1.5) 等优秀项目。

## 仓库地址

- GitHub：<https://github.com/kelsuita/Starroad>
- Gitee：<https://gitee.com/kelsuita/Starroad>

## License

本项目采用 **[Apache License 2.0](LICENSE)**（SPDX：`Apache-2.0`）许可证。

你可以自由使用、修改与分发本项目（包括商业用途），分发时须保留版权与许可证声明、提供 Apache-2.0 协议全文，并对修改过的文件作出说明；软件按「现状」提供，不附带任何担保。第三方依赖与打包资产各自遵循其原有许可协议，详情请见根目录 [LICENSE](LICENSE)。
