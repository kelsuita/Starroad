package com.kelsuita.starroad.provider

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Binder
import android.os.Build
import com.kelsuita.starroad.R
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.domain.BalanceCalculator
import com.kelsuita.starroad.domain.NetAssetsCalculator
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking

/**
 * Read-only ContentProvider for Starswish (and Starroad itself) to query real-time account
 * balances and net assets summary silently without accessibility scraping or WebDAV polling.
 *
 * Protected at manifest level by `com.kelsuita.starroad.permission.READ_ACCOUNTS`
 * (`signature|knownSigner` with `@array/starswish_known_certs`), plus defense-in-depth runtime
 * calling-UID certificate verification for Android 8-11 compatibility.
 */
class StarswishAccountProvider : ContentProvider() {

    private val uriMatcher = UriMatcher(UriMatcher.NO_MATCH).apply {
        addURI(AUTHORITY, "accounts", CODE_ACCOUNTS)
        addURI(AUTHORITY, "accounts/#", CODE_ACCOUNT_BY_ID)
        addURI(AUTHORITY, "summary", CODE_SUMMARY)
    }

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor {
        val ctx = context ?: throw SecurityException("Provider context unavailable")
        verifyTrustedCaller(ctx)

        val db = StarroadDatabase.getInstance(ctx)
        val snapshot = runBlocking {
            val accounts = db.accountDao().getActiveAccounts()
            val details = db.detailDao().getAllActive()
            val plans = db.cyclePlanDao().getActive()
            val currencies = db.currencyDao().getActive().associateBy { it.id.toInt() }
            val balances = BalanceCalculator.computeBalances(accounts, details, plans, currencies)
            val includeReimburse = com.kelsuita.starroad.data.PreferencesStore(ctx).accountingSettings().reimburseIncludeInNetAssets
            val pendingReimburse = if (includeReimburse) {
                com.kelsuita.starroad.domain.ReimbursementEngine.pendingNetAssetsBonusCents(details, accounts, currencies)
            } else {
                0L
            }
            val net = NetAssetsCalculator.compute(
                accounts = accounts,
                balances = balances,
                currencies = currencies,
                pendingReimburseAssetsCents = pendingReimburse,
            )
            Snapshot(accounts, currencies, balances, net, System.currentTimeMillis())
        }

        return when (uriMatcher.match(uri)) {
            CODE_ACCOUNTS -> buildAccountsCursor(snapshot, filterId = null)
            CODE_ACCOUNT_BY_ID -> {
                val id = uri.lastPathSegment?.toLongOrNull() ?: -1L
                buildAccountsCursor(snapshot, filterId = id)
            }
            CODE_SUMMARY -> MatrixCursor(SUMMARY_COLUMNS).apply {
                addRow(
                    arrayOf<Any>(
                        snapshot.net.totalAssetsCents,
                        snapshot.net.totalLiabilitiesCents,
                        snapshot.net.netAssetsCents,
                        "CNY",
                        snapshot.nowMs,
                    ),
                )
            }
            else -> throw IllegalArgumentException("Unsupported URI: $uri")
        }
    }

    private fun buildAccountsCursor(snapshot: Snapshot, filterId: Long?): Cursor {
        val cursor = MatrixCursor(ACCOUNT_COLUMNS)
        val list = if (filterId != null) {
            snapshot.accounts.filter { it.id == filterId }
        } else {
            snapshot.accounts
        }
        for (acc in list) {
            val balCents = snapshot.balances[acc.id] ?: 0L
            val code = snapshot.currencies[acc.currencyId]?.code ?: "CNY"
            cursor.addRow(
                arrayOf<Any>(
                    acc.id,
                    acc.name,
                    acc.type,
                    acc.currencyId,
                    code,
                    balCents,
                    balCents / 100.0,
                    acc.isRecordNetAssets,
                    acc.isHidden,
                    snapshot.nowMs,
                ),
            )
        }
        return cursor
    }

    private fun verifyTrustedCaller(ctx: android.content.Context) {
        val callingUid = Binder.getCallingUid()
        if (callingUid == android.os.Process.myUid()) return
        val pm = ctx.packageManager
        val packages = pm.getPackagesForUid(callingUid)
            ?: throw SecurityException("Unknown calling UID: $callingUid")
        val trustedCerts = ctx.resources.getStringArray(R.array.starswish_known_certs)
            .map { it.replace(":", "").uppercase() }
            .toMutableSet()
        // Also allow apps sharing Starroad's own signature
        extractCertSha256s(pm, ctx.packageName).forEach { trustedCerts.add(it) }

        val allowed = packages.any { pkg ->
            extractCertSha256s(pm, pkg).any { digest -> digest in trustedCerts }
        }
        if (!allowed) {
            throw SecurityException("Caller not in trusted certificate allowlist")
        }
    }

    private fun extractCertSha256s(pm: PackageManager, pkg: String): List<String> = runCatching {
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
            val si = info.signingInfo
            if (si == null) emptyArray()
            else if (si.hasMultipleSigners()) si.apkContentsSigners
            else si.signingCertificateHistory
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures ?: emptyArray()
        }
        val md = MessageDigest.getInstance("SHA-256")
        sigs.map { sig ->
            md.digest(sig.toByteArray()).joinToString("") { "%02X".format(it) }
        }
    }.getOrDefault(emptyList())

    override fun getType(uri: Uri): String = when (uriMatcher.match(uri)) {
        CODE_ACCOUNTS -> "vnd.android.cursor.dir/vnd.$AUTHORITY.accounts"
        CODE_ACCOUNT_BY_ID -> "vnd.android.cursor.item/vnd.$AUTHORITY.accounts"
        CODE_SUMMARY -> "vnd.android.cursor.item/vnd.$AUTHORITY.summary"
        else -> throw IllegalArgumentException("Unsupported URI: $uri")
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("Read-only provider")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Read-only provider")

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Read-only provider")

    private data class Snapshot(
        val accounts: List<com.kelsuita.starroad.data.db.AccountEntity>,
        val currencies: Map<Int, com.kelsuita.starroad.data.db.CurrencyEntity>,
        val balances: Map<Long, Long>,
        val net: com.kelsuita.starroad.domain.NetAssetsSummary,
        val nowMs: Long,
    )

    companion object {
        const val AUTHORITY = "com.kelsuita.starroad.provider.accounts"
        private const val CODE_ACCOUNTS = 1
        private const val CODE_ACCOUNT_BY_ID = 2
        private const val CODE_SUMMARY = 3

        val ACCOUNT_COLUMNS = arrayOf(
            "id",
            "name",
            "type",
            "currency_id",
            "currency_code",
            "balance_cents",
            "balance_yuan",
            "is_include",
            "is_hidden",
            "updated_at_ms",
        )

        val SUMMARY_COLUMNS = arrayOf(
            "total_assets_cents",
            "total_liabilities_cents",
            "net_assets_cents",
            "currency_code",
            "updated_at_ms",
        )
    }
}
