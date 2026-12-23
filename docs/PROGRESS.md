# 星程（Starroad）开发进度

## 阶段 1（核心 MVP）

### 节点 A（已完成）
- [x] 更新 COUI skill 与离线参考文档
- [x] 初始化 Git 仓库、MITNC-1.0 许可证、独立 Release keystore、GitHub/Gitee 双远端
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

### 节点 C（待开始）
- [ ] 主题与显示全部设置 + 自定义首页 + 底部导航栏实时预览与液态玻璃模糊半径开发者选项
- [ ] 本地 SAF 自动备份与云盘（坚果云/WebDAV + 快速同步）+ 星程自有 ZIP 备份归档
- [ ] 安全与隐私（应用锁密码/生物识别/锁屏门/截图保护）
- [ ] 通知与提醒、回收站、URL Scheme、关于页与鸣谢页（AppUpdates）

## 阶段 2（完整功能）
- [ ] Vico 统计图表 + 图表下钻 + 图表设置 / 自定义报表首页
- [ ] 预算、周期/分期、模板/快捷入口、报销/应收应付
- [ ] 设置搜索（`GlassSearchOverlay`）与宽屏双栏设置（`TabletSettingsScreen`）

## 阶段 3（收尾与后置项）
- [ ] 「移除最近任务」开关与实现
- [ ] 自动记账后续完善
- [ ] 性能、交互、无障碍、回归与 Bug 修复
