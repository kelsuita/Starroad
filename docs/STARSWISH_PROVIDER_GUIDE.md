# 星愿（Starswish）读取星程（Starroad）账户余额接入文档

星程通过只读 `ContentProvider` 向星愿安全暴露实时账户余额与净资产汇总，无需无障碍抓屏、无需 WebDAV 中转、无需切界面，且**星程与星愿各自保留原有签名证书即可通信**（Android 12+ 使用 `knownSigner` + `knownCerts`，Android 8–11 由服务端 `Binder.getCallingUid()` 证书白名单兜底校验）。

---

## 1. 权限与白名单

星程已在 `AndroidManifest.xml` 中声明自定义只读权限：

```xml
<permission
    android:name="com.kelsuita.starroad.permission.READ_ACCOUNTS"
    android:protectionLevel="signature|knownSigner"
    android:knownCerts="@array/starswish_known_certs" />
```

已内置信任的星愿公钥 SHA-256（位于 `app/src/main/res/values/starswish_certs.xml`）：
- **Release**：`F318144965BEF289B7A257438263EC7A4B9DCEC9A837D2BEA304FFA57A6F7A63`
- **Debug**：`10890B74CCF2860334878C3C9AB2BD03BC2DC5FF431CAD024DE4D8D00D867FFA`

> 如果将来星愿更换了签名证书，只需把新证书的 SHA-256（无冒号大写）补充进 `starswish_certs.xml` 即可。

---

## 2. 星愿侧 `AndroidManifest.xml` 配置

在星愿的 `app/src/main/AndroidManifest.xml` 中添加两项配置：

```xml
<!-- 1. 申请星程只读账户权限（signature|knownSigner 自动授予，无弹窗） -->
<uses-permission android:name="com.kelsuita.starroad.permission.READ_ACCOUNTS" />

<!-- 2. Android 11+ 包可见性声明 -->
<queries>
    <package android:name="com.kelsuita.starroad" />
    <provider android:authorities="com.kelsuita.starroad.provider.accounts" />
</queries>
```

---

## 3. URI 与返回字段

**Authority**：`com.kelsuita.starroad.provider.accounts`

### 3.1 查询全部有效账户及实时余额

- **URI**：`content://com.kelsuita.starroad.provider.accounts/accounts`
- **单账户查询**：`content://com.kelsuita.starroad.provider.accounts/accounts/{accountId}`

返回 `Cursor` 列定义：

| 列名 | 类型 | 说明 |
|---|---|---|
| `id` | `LONG` | 星程账户 ID |
| `name` | `STRING` | 账户名称（可用于与星愿账户按名称匹配） |
| `type` | `INT` | 账户类型（0现金/1储蓄卡/2信用卡/3网络账户/4投资/5储值/6虚拟/7借贷） |
| `currency_id` | `INT` | 星程币种 ID |
| `currency_code` | `STRING` | ISO 币种代码（如 `CNY`、`USD`、`JPY`） |
| `balance_cents` | `LONG` | 账户实时余额（单位：**分**，信用卡负债为负） |
| `balance_yuan` | `DOUBLE` | 账户实时余额（单位：**元**） |
| `is_include` | `INT` | 是否计入净资产（`1` 计入 / `0` 不计入） |
| `is_hidden` | `INT` | 是否隐藏账户（`1` 隐藏 / `0` 显示） |
| `updated_at_ms` | `LONG` | 查询时间戳（毫秒） |

### 3.2 查询净资产汇总

- **URI**：`content://com.kelsuita.starroad.provider.accounts/summary`

返回单行 `Cursor` 列定义：

| 列名 | 类型 | 说明 |
|---|---|---|
| `total_assets_cents` | `LONG` | 总资产（分） |
| `total_liabilities_cents` | `LONG` | 总负债（分） |
| `net_assets_cents` | `LONG` | 净资产（分） |
| `currency_code` | `STRING` | 基准币种代码（`CNY`） |
| `updated_at_ms` | `LONG` | 查询时间戳（毫秒） |

---

## 4. 星愿侧 Kotlin 读取示例（可直接复制使用）

```kotlin
package com.kelsuita.starswish.sync

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class StarroadAccountBalance(
    val id: Long,
    val name: String,
    val type: Int,
    val currencyCode: String,
    val balanceCents: Long,
    val isInclude: Boolean,
    val isHidden: Boolean,
    val updatedAtMs: Long,
)

object StarroadBalanceReader {
    private val ACCOUNTS_URI: Uri =
        Uri.parse("content://com.kelsuita.starroad.provider.accounts/accounts")

    suspend fun readAccounts(context: Context): Result<List<StarroadAccountBalance>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val list = mutableListOf<StarroadAccountBalance>()
                context.contentResolver.query(ACCOUNTS_URI, null, null, null, null)?.use { c ->
                    val idxId = c.getColumnIndexOrThrow("id")
                    val idxName = c.getColumnIndexOrThrow("name")
                    val idxType = c.getColumnIndexOrThrow("type")
                    val idxCode = c.getColumnIndexOrThrow("currency_code")
                    val idxCents = c.getColumnIndexOrThrow("balance_cents")
                    val idxInclude = c.getColumnIndexOrThrow("is_include")
                    val idxHidden = c.getColumnIndexOrThrow("is_hidden")
                    val idxUpdated = c.getColumnIndexOrThrow("updated_at_ms")
                    while (c.moveToNext()) {
                        list += StarroadAccountBalance(
                            id = c.getLong(idxId),
                            name = c.getString(idxName),
                            type = c.getInt(idxType),
                            currencyCode = c.getString(idxCode),
                            balanceCents = c.getLong(idxCents),
                            isInclude = c.getInt(idxInclude) != 0,
                            isHidden = c.getInt(idxHidden) != 0,
                            updatedAtMs = c.getLong(idxUpdated),
                        )
                    }
                } ?: error("未安装星程或星程版本过旧")
                list
            }
        }
}
```

---

## 5. 注意事项

1. **安装顺序**：在 Android 12+ 上，如果星愿先于星程安装，首次安装星程后系统可能需要在星愿下次冷启动（或重新安装一次）后授予 `knownSigner` 权限；若遇到 `SecurityException`，引导用户重装/更新星愿即可。
2. **只读保护**：`insert` / `update` / `delete` 均抛出 `UnsupportedOperationException`，保证星程账本数据绝对安全。
3. **后台线程调用**：`ContentProvider.query()` 内部会计算账户余额，请务必在 `Dispatchers.IO` 调用，避免阻塞主线程。
