package com.kelsuita.starroad.sync

import java.net.URI
import java.security.KeyPairGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrencyRateServiceTest {
    @Test
    fun parsesOpenErApiRatesNormalizedToCny() {
        val sample = """{"result":"success","base_code":"CNY","rates":{"CNY":1,"USD":0.137931,"JPY":20.0}}"""
        val map = CurrencyRateService.parseOpenErApiJson(sample)
        assertEquals(1.0, map["CNY"]!!, 0.0001)
        assertEquals(7.25, map["USD"]!!, 0.01)
        assertEquals(0.05, map["JPY"]!!, 0.0001)
    }

    @Test
    fun parsesMastercardConversionResponseAndSignsOAuth1Header() {
        val sample = """{"data":{"conversionRate":7.2345,"crdhldBillAmt":7.2345}}"""
        val rate = CurrencyRateService.parseMastercardConversionJson(sample)
        assertNotNull(rate)
        assertEquals(7.2345, rate!!, 0.0001)

        val keyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val header = CurrencyRateService.buildMastercardOAuthHeader(
            uri = URI.create("https://api.mastercard.com/settlement/currencyrate/conversion-rate?fxDate=0000-00-00&transCurr=USD&crdhldBillCurr=CNY&bankFee=0&transAmt=1"),
            method = "GET",
            consumerKey = "test-consumer-key",
            privateKey = keyPair.private,
            timestampSec = 1700000000L,
            nonce = "abcdef123456",
        )
        assertTrue(header.startsWith("OAuth "))
        assertTrue(header.contains("oauth_consumer_key=\"test-consumer-key\""))
        assertTrue(header.contains("oauth_signature_method=\"RSA-SHA256\""))
        assertTrue(header.contains("oauth_signature=\""))
    }
}
