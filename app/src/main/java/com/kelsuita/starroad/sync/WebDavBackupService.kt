package com.kelsuita.starroad.sync

import android.content.Context
import com.kelsuita.starroad.data.BackupArchive
import com.kelsuita.starroad.data.BackupOptions
import com.kelsuita.starroad.data.BackupPayload
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.tr
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

internal object WebDavBackupRemote {
    const val FOLDER = "Starroad/"
    const val EXTENSION = ".swenc"
    const val MAX_FILES = 30
    const val MAX_BYTES = BackupArchive.MAX_ARCHIVE_BYTES

    fun fileName(now: Long): String =
        "starroad-backup-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date(now))}-${UUID.randomUUID()}$EXTENSION"
}

/** Shared lock serializing manual, periodic worker, and QuickSync cloud operations. */
internal val WebDavBackupLock = Mutex()

internal fun webDavBackupFilesToDelete(
    backups: List<WebDavBackup>,
    keep: Int = WebDavBackupRemote.MAX_FILES,
): List<WebDavBackup> =
    backups.sortedWith(compareByDescending<WebDavBackup> { it.modified }.thenByDescending { it.name }).drop(keep)

internal fun safeRetention(files: List<WebDavBackup>, keep: Int, uploaded: String): List<WebDavBackup> {
    val pattern = Regex("starroad-backup-[0-9]{8}-[0-9]{6}(-[a-f0-9-]{36})?[.]swenc")
    val managed = files.filter { it.name.matches(pattern) }.distinctBy { it.name }
    if (managed.none { it.name == uploaded } || managed.any { it.modified <= 0L }) return emptyList()
    return webDavBackupFilesToDelete(managed, keep.coerceAtLeast(1)).filterNot { it.name == uploaded }
}

internal class WebDavBackupService(
    private val context: Context,
    private val database: StarroadDatabase,
    private val prefs: PreferencesStore,
) {
    suspend fun backup(
        now: Long = System.currentTimeMillis(),
        password: String? = null,
        options: BackupOptions = BackupOptions.AUTOMATIC,
    ): WebDavBackup = withContext(Dispatchers.IO) {
        requireConfigured()
        val client = client()
        val revision = prefs.lastLocalChangeAt()
        val archive = BackupArchive.createFile(
            context,
            database,
            prefs,
            options,
            password?.takeIf { it.isNotEmpty() },
            now,
        )
        val size = archive.length()
        val name = WebDavBackupRemote.fileName(now)
        try {
            prefs.recordPendingSync(name, revision, size)
            try {
                client.upload(WebDavBackupRemote.FOLDER, name, archive)
            } catch (error: SyncError) {
                prefs.clearPendingSync()
                throw error
            }
            withContext(NonCancellable) {
                prefs.recordSync(name, revision, now)
            }
        } finally {
            archive.delete()
        }
        try {
            safeRetention(
                client.listBackups(WebDavBackupRemote.FOLDER, WebDavBackupRemote.EXTENSION),
                prefs.webDavBackupKeep(),
                name,
            ).forEach { client.delete(it) }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
        }
        WebDavBackup(name, now, size, WebDavBackupRemote.FOLDER + name)
    }

    suspend fun backupAutomatic(now: Long = System.currentTimeMillis()): WebDavBackup =
        backup(now = now, password = storedSecretOrNull(), options = BackupOptions.AUTOMATIC)

    suspend fun list(): List<WebDavBackup> = withContext(Dispatchers.IO) {
        requireConfigured()
        try {
            client().listBackups(WebDavBackupRemote.FOLDER, WebDavBackupRemote.EXTENSION)
        } catch (error: SyncError) {
            if (error.key == "webdav.error_http" && error.arg == "404") emptyList() else throw error
        }
    }

    suspend fun delete(backup: WebDavBackup) = withContext(Dispatchers.IO) {
        requireConfigured()
        client().delete(backup)
    }

    suspend fun testConnection(url: String, account: String, plainPassword: String) = withContext(Dispatchers.IO) {
        val client = WebDavClient(url, account, plainPassword)
        try {
            client.ensureFolder(WebDavBackupRemote.FOLDER)
        } finally {
            client.close()
        }
    }

    suspend fun restore(backup: WebDavBackup, password: String? = null): BackupPayload = withContext(Dispatchers.IO) {
        requireConfigured()
        val file = File.createTempFile("starroad-dav-", ".swenc", context.cacheDir)
        try {
            client().download(backup, file, WebDavBackupRemote.MAX_BYTES)
            val explicit = password?.takeIf { it.isNotEmpty() }
            val candidate = explicit ?: storedSecretOrNull()
            try {
                BackupArchive.read(file, candidate)
            } catch (error: BackupArchive.BackupPasswordRequiredException) {
                if (explicit == null) throw error
                throw BackupArchive.BackupPasswordException().also { it.initCause(error) }
            } catch (error: BackupArchive.BackupPasswordException) {
                if (explicit == null) throw BackupArchive.BackupPasswordRequiredException().also { it.initCause(error) }
                throw error
            }
        } finally {
            file.delete()
        }
    }

    private fun client(): WebDavClient {
        val password = WebDavSettings.decryptPassword(prefs.encryptedWebDavBackupPassword())
        return WebDavClient(prefs.webDavBackupUrl(), prefs.webDavBackupAccount(), password)
    }

    private fun storedSecretOrNull(): String? {
        val encrypted = prefs.encryptedWebDavBackupSecret()
        if (encrypted.isBlank()) return null
        return runCatching { WebDavSettings.decryptPassword(encrypted) }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun requireConfigured() {
        require(prefs.webDavBackupConfigured()) { tr("backup.webdav_error_not_configured") }
    }
}
