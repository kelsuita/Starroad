package com.kelsuita.starroad

import com.kelsuita.starroad.data.DataDisplayConfig
import com.kelsuita.starroad.data.DisplaySettings
import com.kelsuita.starroad.data.DividerConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DividerConfigTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun defaultsAreAllOff() {
        val cfg = DividerConfig()
        assertFalse(cfg.enabled)
        assertFalse(cfg.detailDividers)
        assertFalse(cfg.budgetDividers)
        assertFalse(cfg.accountDividers)
        assertFalse(cfg.reportDividers)
        assertFalse(cfg.otherOptionDividers)
        assertFalse(cfg.fullWidth)
        assertFalse(cfg.showDetail)
        assertFalse(cfg.showBudget)
        assertFalse(cfg.showAccount)
        assertFalse(cfg.showReport)
        assertFalse(cfg.showOtherOption)
    }

    @Test
    fun masterSwitchGatesAllSubSwitches() {
        val allSubOnMasterOff = DividerConfig(
            enabled = false,
            detailDividers = true,
            budgetDividers = true,
            accountDividers = true,
            reportDividers = true,
            otherOptionDividers = true,
        )
        assertFalse(allSubOnMasterOff.showDetail)
        assertFalse(allSubOnMasterOff.showBudget)
        assertFalse(allSubOnMasterOff.showAccount)
        assertFalse(allSubOnMasterOff.showReport)
        assertFalse(allSubOnMasterOff.showOtherOption)

        val selective = DividerConfig(
            enabled = true,
            detailDividers = true,
            budgetDividers = false,
            accountDividers = true,
            reportDividers = true,
            otherOptionDividers = false,
        )
        assertTrue(selective.showDetail)
        assertFalse(selective.showBudget)
        assertTrue(selective.showAccount)
        assertTrue(selective.showReport)
        assertFalse(selective.showOtherOption)
    }

    @Test
    fun legacyJsonWithoutDividersDecodesSafelyAndRoundTrips() {
        val legacyJson = """{"dataDisplay":{"hideSystemDetails":true,"showSettingsIcons":true}}"""
        val decoded = json.decodeFromString<DisplaySettings>(legacyJson)
        assertEquals(DividerConfig(), decoded.dataDisplay.dividers)

        val updated = decoded.copy(
            dataDisplay = DataDisplayConfig(
                dividers = DividerConfig(
                    enabled = true,
                    detailDividers = true,
                    budgetDividers = false,
                    accountDividers = true,
                    reportDividers = true,
                    otherOptionDividers = true,
                    fullWidth = true,
                ),
            ),
        )
        val encoded = json.encodeToString(updated)
        val roundTripped = json.decodeFromString<DisplaySettings>(encoded)
        assertEquals(updated.dataDisplay.dividers, roundTripped.dataDisplay.dividers)
    }
}
