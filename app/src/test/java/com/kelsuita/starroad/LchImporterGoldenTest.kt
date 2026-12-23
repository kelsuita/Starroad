package com.kelsuita.starroad.sync.lch

import com.kelsuita.starroad.domain.BalanceCalculator
import com.kelsuita.starroad.domain.NetAssetsCalculator
import java.io.File
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LchImporterGoldenTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun parsesSample1112AndMatchesGoldenNumbers() {
        val dbFile = File("""C:\Users\28644\Documents\项目\小星解密\decrypted\v4.0.8_一加15t_2026-11-12_224611_d1504b2__v4.0.8_db2""")
        assumeTrue("11-12 decrypted sample missing", dbFile.exists())

        // Wrap into an AES-256 .lch to exercise the full decrypt -> LMDB -> ObjectBox -> Mapper pipeline
        val lchFile = tempFolder.newFile("sample_1112.lch")
        lchFile.delete()
        val params = ZipParameters().apply {
            fileNameInZip = "v4.0.8_db2"
            isEncryptFiles = true
            encryptionMethod = EncryptionMethod.AES
            aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
        }
        ZipFile(lchFile, "EuIDl^FFs29x1sw@".toCharArray()).addFile(dbFile, params)

        val decrypted = LchDecryptor.decrypt(lchFile)
        assertEquals("4.0.8", decrypted.sourceVersion)

        val snapshot = ObjectBoxReader.read(decrypted.databaseBytes)
        assertEquals(46, snapshot.schema.size)
        assertEquals(3438, snapshot.totalRecords)

        val mapped = LchMapper.map(snapshot, lchFile.name, decrypted.sourceVersion)
        assertEquals(3438, mapped.totalRecords)
        assertEquals(2306, mapped.mappedRecords)
        assertEquals(1133, mapped.residualRecords)
        assertEquals(2, mapped.books.size)
        assertEquals(35, mapped.accounts.size)
        assertEquals(23, mapped.accounts.count { it.isDeleted == 0 })
        assertEquals(30, mapped.categoryBigs.size)
        assertEquals(348, mapped.categorySmalls.size)
        assertEquals(4, mapped.tags.size)
        assertEquals(3, mapped.tagGroups.size)
        assertEquals(22, mapped.shops.size)
        assertEquals(6, mapped.shopGroups.size)
        assertEquals(12, mapped.members.size)
        assertEquals(50, mapped.currencies.size)
        assertEquals(1606, mapped.detailTotal)
        assertEquals(1504, mapped.detailActive)
        assertEquals(98, mapped.detailLinks.size)
        assertEquals(75, mapped.locations.size)
        assertEquals(3, mapped.budgetItems.size)
        assertEquals(2, mapped.budgetGroups.size)
        assertEquals(9, mapped.accountGroups.size)
        assertFalse(mapped.legacyLockDiscarded)

        val activeTypes = mapped.details.filter { it.isDeleted == 0 }
            .groupingBy { it.detailType }.eachCount()
        assertEquals(mapOf(0 to 829, 1 to 383, 2 to 175, 3 to 4, 4 to 113), activeTypes)

        val cfg = mapped.configEntries.associate { it.key to it.value }
        assertEquals("1", cfg["week_start"]) // Xiaoxing weekStart=0 (Mon) -> Starroad 1

        val balances = BalanceCalculator.computeBalances(mapped.accounts, mapped.details)
        val byCur = BalanceCalculator.sumByCurrency(mapped.accounts, balances)
        assertEquals(1562768L, byCur[0])
        assertEquals(190L, byCur[1])

        val net = NetAssetsCalculator.compute(mapped.accounts, balances)
        assertEquals(23622L, net.netAssetsCents)
    }

    @Test
    fun parsesSample1219EndToEndAndMatchesGoldenNumbers() {
        val lchFile = File("""C:\Users\28644\AppData\Local\Temp\opencode\xxjz\bk\latest_1219.lch""")
        assumeTrue("12-19 .lch sample missing", lchFile.exists())

        val decrypted = LchDecryptor.decrypt(lchFile)
        assertEquals("4.0.8", decrypted.sourceVersion)

        val snapshot = ObjectBoxReader.read(decrypted.databaseBytes)
        assertEquals(46, snapshot.schema.size)
        assertEquals(3962, snapshot.totalRecords)

        val mapped = LchMapper.map(snapshot, lchFile.name, decrypted.sourceVersion)
        assertEquals(2705, mapped.mappedRecords)
        assertEquals(1258, mapped.residualRecords)
        assertEquals(1992, mapped.detailTotal)
        assertEquals(1884, mapped.detailActive)

        val activeTypes = mapped.details.filter { it.isDeleted == 0 }
            .groupingBy { it.detailType }.eachCount()
        assertEquals(mapOf(0 to 1037, 1 to 474, 2 to 232, 3 to 4, 4 to 137), activeTypes)

        val balances = BalanceCalculator.computeBalances(mapped.accounts, mapped.details)
        val byCur = BalanceCalculator.sumByCurrency(mapped.accounts, balances)
        assertEquals(1698553L, byCur[0])
        assertEquals(190L, byCur[1])

        val net = NetAssetsCalculator.compute(mapped.accounts, balances)
        assertEquals(2000L, net.netAssetsCents)
    }

    @Test
    fun parsesBudgetFilterIdsAndSentinelZero() {
        assertEquals(emptyList<Long>(), LchMapper.parseBudgetFilterIds(null))
        assertEquals(emptyList<Long>(), LchMapper.parseBudgetFilterIds(""))
        assertEquals(listOf(10L, 11L), LchMapper.parseBudgetFilterIds("[10]#[11]"))
        assertEquals(listOf(0L, 3L), LchMapper.parseBudgetFilterIds("[0]#[3]"))
        assertNull(LchMapper.parseBudgetFilterIds("10#11"))
        assertNull(LchMapper.parseBudgetFilterIds("[abc]"))
    }

    @Test
    fun rejectsUnsupportedVersionAndCorruptFile() {
        val fake = tempFolder.newFile("bad.lch")
        fake.writeText("not a zip archive")
        try {
            LchDecryptor.decrypt(fake)
            fail("Expected LchImportException for corrupt archive")
        } catch (e: LchImportException) {
            assertEquals(LchImportStage.READ, e.stage)
        }

        val dummy = tempFolder.newFile("payload.bin").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val wrongVer = tempFolder.newFile("v3.9.0.lch")
        wrongVer.delete()
        val params = ZipParameters().apply { fileNameInZip = "v3.9.0_db2" }
        ZipFile(wrongVer).addFile(dummy, params)
        try {
            LchDecryptor.decrypt(wrongVer)
            fail("Expected LchImportException for unsupported version")
        } catch (e: LchImportException) {
            assertEquals(LchImportStage.VERSION, e.stage)
            assertTrue(e.detail.contains("3.9.0"))
        }
    }

    @Test
    fun detectsAndDiscardsLegacyGestureLock() {
        val schema = emptyMap<Int, ObjectBoxEntitySchema>()
        val records = mapOf(
            "AppConfigEntity" to listOf(
                JsonObject(mapOf("key" to JsonPrimitive("gesture_lock_pwd"), "value" to JsonPrimitive("1234"))),
            ),
        )
        val mapped = LchMapper.map(ObjectBoxSnapshot(schema, records, 1), "test.lch", "4.0.8")
        assertTrue(mapped.legacyLockDiscarded)
        assertTrue(mapped.configEntries.none { it.key.contains("lock", ignoreCase = true) })
    }
}
