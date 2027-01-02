package com.kelsuita.starroad.sync

import android.content.Context
import androidx.core.content.edit
import androidx.room.withTransaction
import com.kelsuita.starroad.data.db.StarroadDatabase
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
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
        fun fromId(id: Int): CurrencyRateSource = entries.firstOrNull { it.id == id } ?: MASTERCARD
    }
}

data class CurrencyRateConfig(
    val source: CurrencyRateSource = CurrencyRateSource.MASTERCARD,
    val autoUpdateEnabled: Boolean = true,
    val lastUpdatedMs: Long = 0L,
)

data class CurrencyRateSyncResult(
    val updatedCount: Int,
    val source: CurrencyRateSource,
    val errorMessage: String? = null,
)

/**
 * Fetches live currency exchange rates (normalized to CNY: `1 foreign = rate CNY`) from:
 * 1. Mastercard rates JSON (`starwish-rates` — default; Gitee mirror for zh-CN, GitHub Raw otherwise)
 * 2. Free no-key `open.er-api.com` (optional alternative)
 */
object CurrencyRateService {
    private const val PREFS = "starroad_currency_rate_prefs"
    private const val KEY_SOURCE = "source_v2"
    private const val KEY_AUTO = "auto_update_v2"
    private const val KEY_LAST_MS = "last_updated_ms"
    private const val AUTO_INTERVAL_MS = 12L * 3600L * 1000L

    const val MASTERCARD_URL_GITHUB = "https://raw.githubusercontent.com/kelsuita/starwish-rates/main/rates.json"
    const val MASTERCARD_URL_GITEE = "https://gitee.com/kelsuita/starwish-rates/raw/master/rates.json"
    private const val OPEN_ER_URL = "https://open.er-api.com/v6/latest/CNY"

    private val json = Json { ignoreUnknownKeys = true }

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun loadConfig(ctx: Context): CurrencyRateConfig {
        val p = prefs(ctx)
        return CurrencyRateConfig(
            source = CurrencyRateSource.fromId(p.getInt(KEY_SOURCE, CurrencyRateSource.MASTERCARD.id)),
            autoUpdateEnabled = p.getBoolean(KEY_AUTO, true),
            lastUpdatedMs = p.getLong(KEY_LAST_MS, 0L),
        )
    }

    fun saveConfig(ctx: Context, config: CurrencyRateConfig) {
        prefs(ctx).edit {
            putInt(KEY_SOURCE, config.source.id)
            putBoolean(KEY_AUTO, config.autoUpdateEnabled)
            putLong(KEY_LAST_MS, config.lastUpdatedMs)
        }
    }

    fun exportPrefs(ctx: Context): Map<String, String> {
        val cfg = loadConfig(ctx)
        return mapOf(
            KEY_SOURCE to cfg.source.id.toString(),
            KEY_AUTO to cfg.autoUpdateEnabled.toString(),
            KEY_LAST_MS to cfg.lastUpdatedMs.toString(),
        )
    }

    fun importPrefs(ctx: Context, values: Map<String, String>) {
        if (values.isEmpty()) return
        val source = values[KEY_SOURCE]?.toIntOrNull()
        val auto = values[KEY_AUTO]?.toBooleanStrictOrNull()
        val last = values[KEY_LAST_MS]?.toLongOrNull()
        prefs(ctx).edit {
            if (source != null) putInt(KEY_SOURCE, source)
            if (auto != null) putBoolean(KEY_AUTO, auto)
            if (last != null) putLong(KEY_LAST_MS, last)
        }
    }

    internal fun mastercardUrlsForLocale(locale: Locale = Locale.getDefault()): List<String> {
        val isZhCn = locale.language.equals("zh", ignoreCase = true) &&
            (locale.country.equals("CN", ignoreCase = true) || locale.script.equals("Hans", ignoreCase = true) || locale.country.isBlank())
        return if (isZhCn) {
            listOf(MASTERCARD_URL_GITEE, MASTERCARD_URL_GITHUB)
        } else {
            listOf(MASTERCARD_URL_GITHUB, MASTERCARD_URL_GITEE)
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
        if (allCurrencies.isEmpty()) {
            return@withContext CurrencyRateSyncResult(0, config.source)
        }

        val fetched = runCatching {
            when (config.source) {
                CurrencyRateSource.MASTERCARD -> fetchFromMastercardMirror()
                CurrencyRateSource.OPEN_ER_API -> fetchFromOpenErApi()
            }
        }.getOrElse { e ->
            return@withContext CurrencyRateSyncResult(0, config.source, e.message ?: "Network error")
        }

        var updated = 0
        database.withTransaction {
            for (cur in allCurrencies) {
                val newRate = fetched[cur.code.uppercase()] ?: continue
                if (newRate > 0.0 && newRate.isFinite()) {
                    val rounded = java.math.BigDecimal.valueOf(newRate)
                        .round(java.math.MathContext(6, java.math.RoundingMode.HALF_UP))
                        .toDouble()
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

    /**
     * Parses `starwish-rates` JSON:
     * `{"base":"CNY","updatedAt":"...","rates":{"USD":{"rate":6.7072,"fxDate":"..."}, ...}}`
     */
    internal fun parseMastercardRatesJson(raw: String): Map<String, Double> {
        val root = json.parseToJsonElement(raw) as? JsonObject ?: return emptyMap()
        val ratesObj = root["rates"] as? JsonObject ?: return emptyMap()
        val out = LinkedHashMap<String, Double>()
        for ((k, v) in ratesObj) {
            val code = k.uppercase()
            val rate = when (v) {
                is JsonObject -> (v["rate"] as? JsonPrimitive)?.doubleOrNull
                is JsonPrimitive -> v.doubleOrNull
                else -> null
            } ?: continue
            if (rate > 0.0 && rate.isFinite()) {
                out[code] = rate
            }
        }
        return out
    }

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

    private fun fetchFromMastercardMirror(): Map<String, Double> {
        var lastError: Throwable? = null
        for (url in mastercardUrlsForLocale()) {
            val parsed = runCatching { parseMastercardRatesJson(httpGet(url)) }
                .onFailure { lastError = it }
                .getOrNull()
            if (!parsed.isNullOrEmpty()) return parsed
        }
        throw (lastError ?: IllegalStateException("万事达汇率拉取失败"))
    }

    private fun fetchFromOpenErApi(): Map<String, Double> = parseOpenErApiJson(httpGet(OPEN_ER_URL))

    private fun httpGet(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Starroad/1.0")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
