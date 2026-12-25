package com.kelsuita.starroad.sync

import android.content.Context
import androidx.core.content.edit
import androidx.room.withTransaction
import com.kelsuita.starroad.data.db.StarroadDatabase
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import java.util.TreeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

enum class CurrencyRateSource(val id: Int) {
    OPEN_ER_API(0),
    MASTERCARD(1),
    ;

    companion object {
        fun fromId(id: Int): CurrencyRateSource = entries.firstOrNull { it.id == id } ?: OPEN_ER_API
    }
}

data class CurrencyRateConfig(
    val source: CurrencyRateSource = CurrencyRateSource.OPEN_ER_API,
    val autoUpdateEnabled: Boolean = false,
    val lastUpdatedMs: Long = 0L,
    val mastercardConsumerKey: String = "",
    val mastercardPrivateKeyPem: String = "",
    val mastercardSandbox: Boolean = false,
)

data class CurrencyRateSyncResult(
    val updatedCount: Int,
    val source: CurrencyRateSource,
    val errorMessage: String? = null,
)

/**
 * Fetches live currency exchange rates (normalized to CNY: `1 foreign = rate CNY`) from:
 * 1. Free no-key `open.er-api.com` (default)
 * 2. Official Mastercard Currency Conversion Calculator API with OAuth 1.0a RSA-SHA256 signing
 */
object CurrencyRateService {
    private const val PREFS = "starroad_currency_rate_prefs"
    private const val KEY_SOURCE = "source"
    private const val KEY_AUTO = "auto_update"
    private const val KEY_LAST_MS = "last_updated_ms"
    private const val KEY_MC_KEY = "mc_consumer_key"
    private const val KEY_MC_PEM = "mc_private_key_pem"
    private const val KEY_MC_SANDBOX = "mc_sandbox"
    private const val AUTO_INTERVAL_MS = 12L * 3600L * 1000L

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadConfig(ctx: Context): CurrencyRateConfig {
        val p = prefs(ctx)
        return CurrencyRateConfig(
            source = CurrencyRateSource.fromId(p.getInt(KEY_SOURCE, 0)),
            autoUpdateEnabled = p.getBoolean(KEY_AUTO, false),
            lastUpdatedMs = p.getLong(KEY_LAST_MS, 0L),
            mastercardConsumerKey = p.getString(KEY_MC_KEY, "").orEmpty(),
            mastercardPrivateKeyPem = p.getString(KEY_MC_PEM, "").orEmpty(),
            mastercardSandbox = p.getBoolean(KEY_MC_SANDBOX, false),
        )
    }

    fun saveConfig(ctx: Context, config: CurrencyRateConfig) {
        prefs(ctx).edit {
            putInt(KEY_SOURCE, config.source.id)
            putBoolean(KEY_AUTO, config.autoUpdateEnabled)
            putLong(KEY_LAST_MS, config.lastUpdatedMs)
            putString(KEY_MC_KEY, config.mastercardConsumerKey.trim())
            putString(KEY_MC_PEM, config.mastercardPrivateKeyPem.trim())
            putBoolean(KEY_MC_SANDBOX, config.mastercardSandbox)
        }
    }

    suspend fun syncDatabaseRates(
        ctx: Context,
        database: StarroadDatabase,
        force: Boolean,
        nowMs: Long = System.currentTimeMillis(),
    ): CurrencyRateSyncResult = withContext(Dispatchers.IO) {
        val config = loadConfig(ctx)
        if (!force) {
            if (!config.autoUpdateEnabled) return@withContext CurrencyRateSyncResult(0, config.source)
            if (nowMs - config.lastUpdatedMs < AUTO_INTERVAL_MS) {
                return@withContext CurrencyRateSyncResult(0, config.source)
            }
        }

        val allCurrencies = database.currencyDao().getAll().filter { it.isDeleted == 0 && it.id != 0L }
        val targetCodes = allCurrencies
            .filter { it.isUsed != 0 || force }
            .map { it.code.uppercase() }
            .distinct()
        if (targetCodes.isEmpty()) {
            return@withContext CurrencyRateSyncResult(0, config.source)
        }

        val fetched = runCatching {
            when (config.source) {
                CurrencyRateSource.OPEN_ER_API -> fetchFromOpenErApi()
                CurrencyRateSource.MASTERCARD -> fetchFromMastercard(config, targetCodes)
            }
        }.getOrElse { e ->
            return@withContext CurrencyRateSyncResult(0, config.source, e.message ?: "Network error")
        }

        var updated = 0
        database.withTransaction {
            for (cur in allCurrencies) {
                val newRate = fetched[cur.code.uppercase()] ?: continue
                if (newRate > 0.0 && newRate.isFinite()) {
                    val rounded = Math.round(newRate * 10000.0) / 10000.0
                    if (rounded > 0.0 && rounded != cur.rate) {
                        database.currencyDao().updateCurrency(cur.copy(rate = rounded))
                        updated++
                    }
                }
            }
        }
        saveConfig(ctx, config.copy(lastUpdatedMs = nowMs))
        CurrencyRateSyncResult(updatedCount = updated, source = config.source)
    }

    private val json = Json { ignoreUnknownKeys = true }

    internal fun parseOpenErApiJson(raw: String): Map<String, Double> {
        val root = json.parseToJsonElement(raw) as? JsonObject ?: return emptyMap()
        val ratesObj = root["rates"] as? JsonObject ?: return emptyMap()
        val out = LinkedHashMap<String, Double>()
        for ((k, v) in ratesObj) {
            val code = k.uppercase()
            val cnyToForeign = (v as? JsonPrimitive)?.doubleOrNull ?: continue
            if (cnyToForeign > 0.0 && cnyToForeign.isFinite()) {
                out[code] = 1.0 / cnyToForeign
            }
        }
        return out
    }

    internal fun parseMastercardConversionJson(raw: String): Double? {
        val root = json.parseToJsonElement(raw) as? JsonObject ?: return null
        val data = (root["data"] as? JsonObject) ?: root
        val rate = (data["conversionRate"] as? JsonPrimitive)?.doubleOrNull ?: return null
        return rate.takeIf { it.isFinite() && it > 0.0 }
    }

    private fun fetchFromOpenErApi(): Map<String, Double> {
        val conn = (URL("https://open.er-api.com/v6/latest/CNY").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            return parseOpenErApiJson(body)
        } finally {
            conn.disconnect()
        }
    }

    private fun fetchFromMastercard(
        config: CurrencyRateConfig,
        codes: List<String>,
    ): Map<String, Double> {
        require(config.mastercardConsumerKey.isNotBlank() && config.mastercardPrivateKeyPem.isNotBlank()) {
            "请先配置万事达 Consumer Key 与 RSA 私钥（PEM）"
        }
        val privateKey = parsePkcs8PrivateKey(config.mastercardPrivateKeyPem)
        val host = if (config.mastercardSandbox) "sandbox.api.mastercard.com" else "api.mastercard.com"
        val out = LinkedHashMap<String, Double>()
        for (curr in codes) {
            if (curr == "CNY") continue
            val uriStr = "https://$host/settlement/currencyrate/conversion-rate" +
                "?fxDate=0000-00-00&transCurr=$curr&crdhldBillCurr=CNY&bankFee=0&transAmt=1"
            val authHeader = buildMastercardOAuthHeader(
                uri = URI.create(uriStr),
                method = "GET",
                consumerKey = config.mastercardConsumerKey.trim(),
                privateKey = privateKey,
            )
            val conn = (URL(uriStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 12_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", authHeader)
            }
            try {
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    parseMastercardConversionJson(body)?.let { out[curr] = it }
                }
            } finally {
                conn.disconnect()
            }
        }
        if (out.isEmpty()) error("万事达接口未返回有效汇率，请检查 Consumer Key / 私钥与网络")
        return out
    }

    internal fun parsePkcs8PrivateKey(pem: String): PrivateKey {
        val clean = pem
            .replace("-----BEGIN PRIVATE KEY-----", "")
            .replace("-----END PRIVATE KEY-----", "")
            .replace("\\s+".toRegex(), "")
        val decoded = Base64.getDecoder().decode(clean)
        return KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(decoded))
    }

    internal fun buildMastercardOAuthHeader(
        uri: URI,
        method: String,
        consumerKey: String,
        privateKey: PrivateKey,
        timestampSec: Long = System.currentTimeMillis() / 1000L,
        nonce: String = randomNonce(),
    ): String {
        val bodyHash = Base64.getEncoder().encodeToString(
            MessageDigest.getInstance("SHA-256").digest(ByteArray(0)),
        )
        val oauthParams = TreeMap<String, String>().apply {
            put("oauth_body_hash", bodyHash)
            put("oauth_consumer_key", consumerKey)
            put("oauth_nonce", nonce)
            put("oauth_signature_method", "RSA-SHA256")
            put("oauth_timestamp", timestampSec.toString())
            put("oauth_version", "1.0")
        }
        val allParams = TreeMap<String, String>(oauthParams)
        uri.rawQuery?.split('&')?.forEach { pair ->
            if (pair.isBlank()) return@forEach
            val idx = pair.indexOf('=')
            if (idx > 0) {
                allParams[pair.substring(0, idx)] = pair.substring(idx + 1)
            }
        }
        val paramString = allParams.entries.joinToString("&") { (k, v) ->
            "${percentEncode(k)}=${percentEncode(v)}"
        }
        val baseUri = "${uri.scheme.lowercase()}://${uri.host.lowercase()}${uri.rawPath}"
        val baseString = "${method.uppercase()}&${percentEncode(baseUri)}&${percentEncode(paramString)}"

        val sig = Signature.getInstance("SHA256withRSA").apply {
            initSign(privateKey)
            update(baseString.toByteArray(Charsets.UTF_8))
        }.sign()
        val encodedSig = Base64.getEncoder().encodeToString(sig)

        val headerParams = LinkedHashMap<String, String>(oauthParams).apply {
            put("oauth_signature", encodedSig)
        }
        return "OAuth " + headerParams.entries.joinToString(",") { (k, v) ->
            "$k=\"${percentEncode(v)}\""
        }
    }

    private fun percentEncode(s: String): String =
        URLEncoder.encode(s, "UTF-8")
            .replace("+", "%20")
            .replace("*", "%2A")
            .replace("%7E", "~")

    private fun randomNonce(): String {
        val bytes = ByteArray(12)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
