package com.kelsuita.starroad.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/**
 * Integer-cent money helpers. All amounts across Starroad are stored and aggregated as [Long]
 * cents; floating-point values are only accepted when importing legacy snapshots or multiplying
 * by an exchange rate, always converting via [BigDecimal] with [RoundingMode.HALF_UP].
 */
object Money {
    const val MASKED = "****"

    private val MIN_LONG_BD = BigDecimal.valueOf(Long.MIN_VALUE)
    private val MAX_LONG_BD = BigDecimal.valueOf(Long.MAX_VALUE)

    private fun BigDecimal.toClampedLong(): Long = when {
        this > MAX_LONG_BD -> Long.MAX_VALUE
        this < MIN_LONG_BD -> Long.MIN_VALUE
        else -> longValueExact()
    }

    fun yuanToCents(yuan: Double?): Long {
        if (yuan == null || !yuan.isFinite()) return 0L
        return BigDecimal(yuan.toString())
            .setScale(2, RoundingMode.HALF_UP)
            .movePointRight(2)
            .toClampedLong()
    }

    fun yuanStringToCents(text: String?): Long? {
        if (text.isNullOrBlank()) return null
        return runCatching {
            BigDecimal(text.trim())
                .setScale(2, RoundingMode.HALF_UP)
                .movePointRight(2)
                .longValueExact()
        }.getOrNull()
    }

    /** Converts [amountCents] in a currency whose rate is [rateToCny] into CNY cents. */
    fun convertToBaseCents(amountCents: Long, rateToCny: Double): Long {
        if (amountCents == 0L) return 0L
        if (!rateToCny.isFinite() || rateToCny <= 0.0) return amountCents
        return BigDecimal.valueOf(amountCents)
            .multiply(BigDecimal(rateToCny.toString()))
            .setScale(0, RoundingMode.HALF_UP)
            .toClampedLong()
    }

    /** Converts [amountCents] between two currencies via CNY reference rates. */
    fun convert(amountCents: Long, fromRate: Double, toRate: Double): Long {
        if (amountCents == 0L) return 0L
        if (!fromRate.isFinite() || !toRate.isFinite() || fromRate <= 0.0 || toRate <= 0.0) return amountCents
        return BigDecimal.valueOf(amountCents)
            .multiply(BigDecimal(fromRate.toString()))
            .divide(BigDecimal(toRate.toString()), 0, RoundingMode.HALF_UP)
            .toClampedLong()
    }

    fun currencySymbol(code: String?): String = when (code?.uppercase(Locale.ROOT)) {
        null, "", "CNY", "RMB" -> "¥"
        "USD" -> "$"
        "HKD" -> "HK$"
        "EUR" -> "€"
        "JPY" -> "JP¥"
        "GBP" -> "£"
        "TWD" -> "NT$"
        "SGD" -> "S$"
        "AUD" -> "A$"
        "CAD" -> "C$"
        "KRW" -> "₩"
        else -> "$code "
    }

    fun format(
        cents: Long,
        currencyCode: String = "CNY",
        showSymbol: Boolean = true,
        grouping: Boolean = true,
        showPlus: Boolean = false,
        hidden: Boolean = false,
    ): String {
        if (hidden) return MASKED
        val pattern = if (grouping) "#,##0.00" else "0.00"
        val df = DecimalFormat(pattern, DecimalFormatSymbols(Locale.ROOT))
        val value = BigDecimal.valueOf(abs(cents)).movePointLeft(2)
        val sign = when {
            cents < 0L -> "-"
            showPlus && cents > 0L -> "+"
            else -> ""
        }
        val symbol = if (showSymbol) currencySymbol(currencyCode) else ""
        return "$sign$symbol${df.format(value)}"
    }
}
