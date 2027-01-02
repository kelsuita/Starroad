package com.kelsuita.starroad

import com.kelsuita.starroad.data.AppLock
import com.kelsuita.starroad.data.BackupArchive
import com.kelsuita.starroad.data.BackupData
import com.kelsuita.starroad.data.BackupExtras
import com.kelsuita.starroad.data.LocalBackupPolicy
import com.kelsuita.starroad.data.LocalBackupStamp
import com.kelsuita.starroad.data.WebDavCredentialsBackup
import com.kelsuita.starroad.sync.QuickSyncDecision
import com.kelsuita.starroad.sync.WebDavBackup
import com.kelsuita.starroad.sync.decideQuickSync
import com.kelsuita.starroad.sync.safeRetention
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NodeC2RulesTest {
    @Test
    fun localBackupPolicySanitizesMatchesAndRetains() {
        assertEquals("Pixel-9-Pro", LocalBackupPolicy.sanitizeDeviceName("Pixel/9:Pro*?"))
        assertEquals("Starroad", LocalBackupPolicy.sanitizeDeviceName("///"))
        assertTrue(LocalBackupPolicy.isManagedName("starroad-backup-Pixel9-20261223-120000.zip"))
        assertFalse(LocalBackupPolicy.isManagedName("starroad-backup-20261223-120000.zip"))
        assertFalse(LocalBackupPolicy.isManagedName("other.zip"))

        val toDelete = LocalBackupPolicy.stampsToDelete(
            listOf(
                LocalBackupStamp("a", 10L),
                LocalBackupStamp("b", 30L),
                LocalBackupStamp("c", 20L),
            ),
            keep = 2,
        )
        assertEquals(listOf("a"), toDelete.map { it.name })
        assertTrue(LocalBackupPolicy.due(enabled = true, hasFolder = true, lastAt = 0L, intervalHours = 24, now = 1000L))
        assertFalse(LocalBackupPolicy.due(enabled = false, hasFolder = true, lastAt = 0L, intervalHours = 24, now = 1000L))
    }

    @Test
    fun backupArchiveRoundTripsPlaintextAndEncryptedAndStripsCredsWhenPlaintext() {
        val dir = Files.createTempDirectory("starroad-test").toFile()
        try {
            val data = BackupData(exportedAtMs = 12345L)
            val extras = BackupExtras(
                webDavBackup = WebDavCredentialsBackup(
                    url = "https://dav.jianguoyun.com/dav/",
                    account = "u@example.com",
                    password = "secret-password",
                ),
            )

            // Plaintext strips credentials
            val plainFile = File(dir, "plain.zip")
            BackupArchive.writeArchive(plainFile, data, extras, emptyMap(), password = null)
            val plainPayload = BackupArchive.read(plainFile, password = null)
            assertEquals(12345L, plainPayload.backup.exportedAtMs)
            assertNull(plainPayload.extras?.webDavBackup)
            plainPayload.close()

            // Encrypted keeps credentials and rejects missing/wrong password
            val encFile = File(dir, "enc.zip")
            BackupArchive.writeArchive(encFile, data, extras, emptyMap(), password = "my-zip-pass")

            var sawRequired = false
            try {
                BackupArchive.read(encFile, password = null)
            } catch (_: BackupArchive.BackupPasswordRequiredException) {
                sawRequired = true
            }
            assertTrue("Expected BackupPasswordRequiredException", sawRequired)

            var sawWrong = false
            try {
                BackupArchive.read(encFile, password = "wrong")
            } catch (_: BackupArchive.BackupPasswordException) {
                sawWrong = true
            }
            assertTrue("Expected BackupPasswordException", sawWrong)

            val encPayload = BackupArchive.read(encFile, password = "my-zip-pass")
            assertNotNull(encPayload.extras?.webDavBackup)
            assertEquals("u@example.com", encPayload.extras?.webDavBackup?.account)
            encPayload.close()
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun quickSyncDecisionAndSafeRetention() {
        val uploaded = "starroad-backup-20261223-120000-11111111-1111-1111-1111-111111111111.swenc"
        val old1 = "starroad-backup-20261220-120000-22222222-2222-2222-2222-222222222222.swenc"
        val old2 = "starroad-backup-20261221-120000-33333333-3333-3333-3333-333333333333.swenc"
        val foreign = "keep-me.swenc"

        val list = listOf(
            WebDavBackup(uploaded, 3000L, 100L, uploaded),
            WebDavBackup(old2, 2000L, 100L, old2),
            WebDavBackup(old1, 1000L, 100L, old1),
            WebDavBackup(foreign, 500L, 100L, foreign),
        )
        val deleted = safeRetention(list, keep = 2, uploaded = uploaded)
        assertEquals(listOf(old1), deleted.map { it.name })

        val decision = decideQuickSync(
            remote = listOf(WebDavBackup(uploaded, 5000L, 100L, uploaded)),
            localChangedAt = 1000L,
            lastBackupAt = 500L,
            knownRemoteName = null,
        )
        assertTrue(decision is QuickSyncDecision.UseCloud)

        val localNewer = decideQuickSync(
            remote = listOf(WebDavBackup(uploaded, 5000L, 100L, uploaded)),
            localChangedAt = 9000L,
            lastBackupAt = 5000L,
            knownRemoteName = uploaded,
        )
        assertEquals(QuickSyncDecision.UploadLocal, localNewer)

        val diverged = decideQuickSync(
            remote = listOf(
                WebDavBackup(old1, 1000L, 100L, old1),
                WebDavBackup(uploaded, 5000L, 100L, uploaded),
            ),
            localChangedAt = 9000L,
            lastBackupAt = 1000L,
            knownRemoteName = old1,
        )
        assertTrue(diverged is QuickSyncDecision.UseCloud)
    }

    @Test
    fun appLockPasswordArgon2idLockoutAndTimeouts() {
        assertNull(AppLock.normalizePassword("123"))
        assertEquals("a b! 9", AppLock.normalizePassword("a b! 9"))
        val hash1 = AppLock.hashPin("starroad!2026")
        val hash2 = AppLock.hashPin("starroad!2026")
        assertTrue(hash1.startsWith("argon2id\$v=19\$"))
        assertTrue(hash1 != hash2)
        assertTrue(AppLock.verifyPin("starroad!2026", hash1))
        assertTrue(AppLock.verifyPin("starroad!2026", hash2))
        assertFalse(AppLock.verifyPin("wrong-pass", hash1))
        assertFalse(AppLock.verifyPin("starroad!2026", "v2\$120000\$abc\$def"))

        assertEquals(0L, AppLock.pinLockoutMillis(4))
        assertEquals(30_000L, AppLock.pinLockoutMillis(5))
        assertEquals(60_000L, AppLock.pinLockoutMillis(6))
        assertTrue(AppLock.biometricExpired(lastPinUnlockAt = 1000L, now = 10_000L, timeoutSeconds = 5L))
        assertFalse(AppLock.biometricExpired(lastPinUnlockAt = 1000L, now = 10_000L, timeoutSeconds = -1L))
        assertTrue(AppLock.rebootedSinceUnlock(storedBootCount = 1, currentBootCount = 2, storedElapsedMs = 5000L, currentElapsedMs = 9000L))
        assertTrue(AppLock.shouldLock(enabled = true, autoLockSeconds = 0, backgroundedForMillis = 1L))
        assertFalse(AppLock.shouldLock(enabled = true, autoLockSeconds = -1, backgroundedForMillis = 999_999L))
    }
}
