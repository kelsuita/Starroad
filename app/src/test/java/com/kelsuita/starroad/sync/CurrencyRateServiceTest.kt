package com.kelsuita.starroad.sync

import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrencyRateServiceTest {
    @Test
    fun parsesStarwishMastercardRatesJsonAndUsesGiteeForZhCn() {
        val sample = """
            {
              "base": "CNY",
              "updatedAt": "2026-12-25T03:34:06Z",
              "rates": {
                "USD": { "rate": 6.7072, "fxDate": "2026-12-23" },
                "JPY": { "rate": 0.0415332, "fxDate": "2026-12-23" }
              }
            }
        """.trimIndent()
        val map = CurrencyRateService.parseMastercardRatesJson(sample)
        assertEquals(6.7072, map["USD"]!!, 0.0001)
        assertEquals(0.0415332, map["JPY"]!!, 0.00001)

        assertEquals(
            CurrencyRateService.MASTERCARD_URL_GITEE,
            CurrencyRateService.mastercardUrlsForLocale(Locale.SIMPLIFIED_CHINESE).first(),
        )
        assertEquals(
            CurrencyRateService.MASTERCARD_URL_GITHUB,
            CurrencyRateService.mastercardUrlsForLocale(Locale.US).first(),
        )
    }

    @Test
    fun parsesOpenErApiRatesNormalizedToCny() {
        val sample = """{"result":"success","base_code":"CNY","rates":{"CNY":1,"USD":0.137931,"JPY":20.0}}"""
        val map = CurrencyRateService.parseOpenErApiJson(sample)
        assertEquals(1.0, map["CNY"]!!, 0.0001)
        assertEquals(7.25, map["USD"]!!, 0.01)
        assertEquals(0.05, map["JPY"]!!, 0.0001)
    }

    @Test
    fun defaultConfigUsesMastercardWithAutoUpdateEnabled() {
        val cfg = CurrencyRateConfig()
        assertEquals(CurrencyRateSource.MASTERCARD, cfg.source)
        assertTrue(cfg.autoUpdateEnabled)
    }

    @Test
    fun parsesTimorAndHolidayCnJson() {
        val timorSample = """
            {
              "code": 0,
              "holiday": {
                "01-01": {"holiday": true, "name": "元旦", "date": "2027-01-01"},
                "01-03": {"holiday": false, "name": "元旦后补班", "date": "2027-01-03"}
              }
            }
        """.trimIndent()
        val t = ChinaHolidayService.parseTimorJson(timorSample)
        assertTrue(LocalDate.of(2027, 1, 1) in t.holidays)
        assertTrue(LocalDate.of(2027, 1, 3) in t.makeupWorkdays)

        val cnSample = """
            {
              "year": 2027,
              "days": [
                {"name": "春节", "date": "2027-02-06", "isOffDay": true},
                {"name": "春节", "date": "2027-02-14", "isOffDay": false}
              ]
            }
        """.trimIndent()
        val c = ChinaHolidayService.parseHolidayCnJson(cnSample)
        assertTrue(LocalDate.of(2027, 2, 6) in c.holidays)
        assertTrue(LocalDate.of(2027, 2, 14) in c.makeupWorkdays)
    }
}
