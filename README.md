# 星程（Starroad）

**星程（Starroad）** 是一款使用 Kotlin + Jetpack Compose + Miuix 独立重写的本地优先 Android 个人记账应用。

## 核心特性

- **多账本与多币种**：支持多账本独立管理、自定义封面与收支配色；内置万事达汇率自动联网更新与多币种折算。
- **完整记账流**：支持支出 / 收入 / 转账 / 借贷、多账户组合付款、多人分摊、优惠/原价对照、多笔退款、分期与周期记账、记账模板、位置与账单图片附件。
- **资产与财务管理**：支持多账户分组与信用卡账单/免年费扩展、净资产与资产走势、报销管理、应收应付、多维度预算与结转。
- **统计与视图**：支持按月/按年/自定义区间多维饼图与趋势图、明细按日/按月折叠、日历热力视图、多条件组合筛选与搜索方案。
- **本地离线自动记账**：基于无障碍服务与本地 BGE-small-zh-v1.5（ONNX Runtime）向量分类 + 预设头 + KNN 纠错学习，支持悬浮记账确认窗与草稿箱。
- **备份与迁移**：支持本地加密备份、WebDAV 云备份/快速同步、小星 `.lch` 备份导入、微信/支付宝账单 CSV 导入与回收站。
- **现代 Miuix 界面与个性化**：全面适配 Miuix `0.9.5-rc06`（毛玻璃 / 液态玻璃 / Monet 取色 / 预测性返回 / 平板双栏布局）、应用锁与生物识别、自定义字体（支持梦源宋体 Full VF 按需下载、本地字体导入与可变字重调节）。

## 技术栈

- **包名**：`com.kelsuita.starroad`
- **UI 框架**：[Miuix](https://github.com/compose-miuix-ui/miuix) `0.9.5-rc06` + Jetpack Compose `1.13.1`（辅以 COUI `2.3.0` 日历选择器与 MPAndroidChart `v3.1.0` 图表）
- **数据存储**：Room `2.8.5` / SQLite（Schema v6，金额统一使用 `Long` 整数分）
- **本地推理**：ONNX Runtime Android `1.32.0`（BGE-small-zh-v1.5 int8）
- **最低版本**：Android 8.0（API 26），`targetSdk = 37`（`arm64-v8a`）

## 致敬说明

**致敬小星记账**：星程向小星记账的记账体验致敬，本项目为完全独立重写的应用，与厦门承星创想科技有限公司及小星记账无隶属关系。本项目不复制原版商标、图标、字体、截图等品牌资源，界面与代码均为独立实现。

## 仓库地址

- GitHub：<https://github.com/kelsuita/Starroad>
- Gitee：<https://gitee.com/kelsuita/Starroad>

## License

本项目采用 **MIT + No Capture License（MITNC-1.1，SPDX：`LicenseRef-MITNC-1.1`）** 源码可见许可协议（非 OSI 开源协议）。

详情请见仓库根目录的 [LICENSE](LICENSE) 文件以及上游协议说明：<https://github.com/the-shop/mitnc>。
