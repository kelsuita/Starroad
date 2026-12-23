# 星程（Starroad）开发进度

## 阶段 1（核心 MVP）

### 节点 A（进行中）
- [x] 更新 COUI skill 与离线参考文档
- [ ] 初始化 Git 仓库、MITNC-1.0 许可证、独立 Release keystore、GitHub/Gitee 双远端
- [ ] Gradle 工程骨架（AGP 9.5.3 / Kotlin 2.5.0 / KSP 2.3.16 / Room 2.8.5 / Miuix 0.9.5-rc06 / COUI 2.3.0 / LiquidGlass）
- [ ] 品牌与启动图标资源接入、i18n (`assets/i18n/zh-CN.json`)
- [ ] Room 数据库（20 张表）、首次启动种子数据、纯 Kotlin 计算器
- [ ] `.lch` 小星 4.0.8 备份完整导入链路（zip4j + LMDB + ObjectBox + Mapper + 黄金单测）
- [ ] Miuix 壳层（4 Tab + HorizontalPager + 宽屏 NavigationRail + 液态玻璃底栏）与节点 A 页面（首页、账户页、图表占位、更多页、设置首页、数据备份与恢复 `.lch` 导入、自动记账占位）
- [ ] 单测、Debug/Release 构建、`apksigner` 校验、双远端推送与模拟器截图验证

### 节点 B（待开始）
- [ ] 记一笔全流程 + 自绘数字键盘 + 各玻璃选择器 + 记账设置全部子页
- [ ] 明细列表 / 搜索 / 筛选 / 多选 / 日历
- [ ] 基础资料管理（多账本、分类、标签、成员、商家、币种）与账户新建/编辑/详情/拖动排序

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
