package com.kelsuita.starroad.data.repo

import com.kelsuita.starroad.data.AccountingSettings
import com.kelsuita.starroad.data.DetailActionIds
import com.kelsuita.starroad.data.RestartResetKeys
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.MemberEntity
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MasterDataRulesTest {
    @Test
    fun enforcesCustomCurrencyIdAndBuiltInProtection() {
        assertEquals(10_000L, MasterDataRules.nextCustomCurrencyId(0L))
        assertEquals(10_000L, MasterDataRules.nextCustomCurrencyId(50L))
        assertEquals(10_005L, MasterDataRules.nextCustomCurrencyId(10_004L))

        val cny = CurrencyEntity(id = 0L, code = "CNY", name = "人民币", rate = 1.0, isCustom = 0)
        val usd = CurrencyEntity(id = 1L, code = "USD", name = "美元", rate = 7.2, isCustom = 0)
        val custom = CurrencyEntity(id = 10_000L, code = "XYZ", name = "自定义", rate = 1.5, isCustom = 1)
        assertFalse(MasterDataRules.canDeleteCurrency(cny))
        assertFalse(MasterDataRules.canDeleteCurrency(usd))
        assertTrue(MasterDataRules.canDeleteCurrency(custom))
    }

    @Test
    fun protectsLastBookDefaultMemberAndSystemCategories() {
        assertFalse(MasterDataRules.canDeleteBook(1))
        assertTrue(MasterDataRules.canDeleteBook(2))

        assertFalse(MasterDataRules.canDeleteMember(MemberEntity(id = 1, bookId = 1, name = "我", isDefault = 1)))
        assertTrue(MasterDataRules.canDeleteMember(MemberEntity(id = 2, bookId = 1, name = "朋友", isDefault = 0)))

        assertFalse(MasterDataRules.canDeleteOrRenameCategory(1))
        assertTrue(MasterDataRules.canDeleteOrRenameCategory(0))

        assertEquals(5000L, MasterDataRules.balanceAdjustmentDelta(15000L, 10000L))
        assertEquals(-2500L, MasterDataRules.balanceAdjustmentDelta(7500L, 10000L))
    }

    @Test
    fun accountingSettingsDefaultsAndSerializationRoundTrip() {
        val defaults = AccountingSettings()
        assertEquals(-1, defaults.fabLongPressAction)
        assertEquals(0, defaults.fabPosition)
        assertTrue(defaults.voiceAsDefaultRemark)
        assertTrue(defaults.reimburseShowOnAccount)
        assertTrue(defaults.reimburseIncludeInNetAssets)
        assertEquals(12, defaults.commonCategoryCount)
        assertEquals(RestartResetKeys.defaultSelected, defaults.restartResetItems)
        assertFalse(defaults.keypadShowOperatorsByDefault)
        assertTrue(defaults.keypadHaptic)
        assertEquals(13, DetailActionIds.defaultRow1.size + DetailActionIds.defaultRow2.size)

        val encoded = Json.encodeToString(defaults.copy(commonCategoryCount = 12, keypadReverseDigits = true))
        val decoded = Json.decodeFromString<AccountingSettings>(encoded)
        assertEquals(12, decoded.commonCategoryCount)
        assertTrue(decoded.keypadReverseDigits)
    }
}
