package com.kelsuita.starroad.sync

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.Settings
import com.kelsuita.starroad.data.BackupArchive
import com.kelsuita.starroad.data.BackupOptions
import com.kelsuita.starroad.data.BackupPayload
import com.kelsuita.starroad.data.LocalBackupPolicy
import com.kelsuita.starroad.data.LocalBackupStamp
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.tr
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class LocalBackupFile(val name: String, val modified: Long, val size: Long, val uri: Uri)

internal object LocalBackupService {
    private val localMutex = Mutex()

    fun defaultFolderUri(): Uri? = runCatching {
        DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents",
            "primary:Documents",
        )
    }.getOrNull()

    fun treeUri(value: String): Uri? =
        value.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }

    fun takePersistablePermission(context: Context, treeUri: Uri): Boolean = runCatching {
        context.contentResolver.takePersistableUriPermission(
            treeUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
    }.isSuccess

    fun folderName(context: Context, treeUri: Uri): String? = runCatching {
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        context.contentResolver.query(
            docUri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()

    fun deviceName(context: Context, prefs: PreferencesStore): String {
        val override = prefs.deviceNameOverride()
        if (override.isNotBlank()) return override
        val global = runCatching {
            Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
        }.getOrNull()
        return global?.takeIf { it.isNotBlank() } ?: Build.MODEL.orEmpty().ifBlank { "Starroad" }
    }

    private fun treeDocumentUri(treeUri: Uri): Uri {
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
    }

    fun list(context: Context, treeUri: Uri): List<LocalBackupFile> {
        val resolver = context.contentResolver
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
        val files = ArrayList<LocalBackupFile>()
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            if (idIdx < 0 || nameIdx < 0) return@use
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIdx) ?: continue
                if (!LocalBackupPolicy.isBackupName(name)) continue
                val id = cursor.getString(idIdx) ?: continue
                files += LocalBackupFile(
                    name = name,
                    modified = if (modIdx < 0 || cursor.isNull(modIdx)) 0L else cursor.getLong(modIdx),
                    size = if (sizeIdx < 0 || cursor.isNull(sizeIdx)) 0L else cursor.getLong(sizeIdx),
                    uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id),
                )
            }
        } ?: throw IOException("cannot list backups")
        return files.sortedWith(compareByDescending<LocalBackupFile> { it.modified }.thenByDescending { it.name })
    }

    fun write(
        context: Context,
        treeUri: Uri,
        fileName: String,
        archive: File,
        modifiedFallback: Long = System.currentTimeMillis(),
    ): LocalBackupFile {
        val resolver = context.contentResolver
        val created = DocumentsContract.createDocument(
            resolver,
            treeDocumentUri(treeUri),
            BackupArchive.MIME_TYPE,
            fileName,
        ) ?: throw IOException("cannot create backup file")
        try {
            val out = resolver.openOutputStream(created, "wt") ?: throw IOException("cannot open backup file")
            out.use { target -> archive.inputStream().use { it.copyTo(target) } }
        } catch (error: Exception) {
            runCatching { DocumentsContract.deleteDocument(resolver, created) }
            throw error
        }
        val modified = runCatching {
            resolver.query(
                created,
                arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED),
                null,
                null,
                null,
            )?.use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else 0L } ?: 0L
        }.getOrDefault(0L).takeIf { it > 0L } ?: modifiedFallback
        return LocalBackupFile(fileName, modified, archive.length(), created)
    }

    fun read(context: Context, uri: Uri, password: String?): BackupPayload {
        val file = File.createTempFile("starroad-import-", ".zip", context.cacheDir)
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IOException(tr("backup.error_read_selected"))
            input.use { src ->
                file.outputStream().use { out ->
                    var total = 0L
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = src.read(buffer)
                        if (read < 0) break
                        total += read
                        require(total <= BackupArchive.MAX_ARCHIVE_BYTES) { tr("backup.error_too_large") }
                        out.write(buffer, 0, read)
                    }
                }
            }
            return BackupArchive.read(file, password)
        } finally {
            file.delete()
        }
    }

    fun delete(context: Context, file: LocalBackupFile) {
        DocumentsContract.deleteDocument(context.contentResolver, file.uri)
    }

    suspend fun backupNow(
        context: Context,
        database: StarroadDatabase,
        prefs: PreferencesStore,
        treeUri: Uri,
        options: BackupOptions = BackupOptions.AUTOMATIC,
        password: String? = null,
        now: Long = System.currentTimeMillis(),
    ): LocalBackupFile = withContext(Dispatchers.IO) {
        localMutex.withLock {
            val name = LocalBackupPolicy.fileName(deviceName(context, prefs), now)
            val archive = BackupArchive.createFile(
                context,
                database,
                prefs,
                options,
                password?.takeIf { it.isNotEmpty() },
                now,
            )
            val file = try {
                write(context, treeUri, name, archive, now)
            } finally {
                archive.delete()
            }
            if (prefs.localBackupTreeUri() != treeUri.toString()) return@withLock file
            prefs.setLocalBackupLastAt(now)
            prefs.clearLocalBackupFailure()
            runCatching {
                val files = list(context, treeUri)
                if (files.none { it.uri == file.uri } || files.any { it.modified <= 0L }) return@runCatching
                val stale = LocalBackupPolicy.stampsToDelete(
                    files.filter { LocalBackupPolicy.isManagedName(it.name) }
                        .map { LocalBackupStamp(it.name, it.modified) },
                    prefs.localBackupKeep(),
                ).mapTo(HashSet()) { it.name }
                if (stale.isNotEmpty()) {
                    files.filter { it.uri != file.uri && it.name in stale }
                        .forEach { runCatching { delete(context, it) } }
                }
            }
            file
        }
    }

    suspend fun autoBackupIfDue(
        context: Context,
        database: StarroadDatabase,
        prefs: PreferencesStore,
        now: Long = System.currentTimeMillis(),
    ): Boolean = withContext(Dispatchers.IO) {
        val treeUri = treeUri(prefs.localBackupTreeUri()) ?: return@withContext false
        if (!LocalBackupPolicy.due(
                prefs.localBackupEnabled(),
                true,
                prefs.localBackupLastAt(),
                prefs.localBackupIntervalHours(),
                now,
            )
        ) return@withContext false
        if (prefs.localBackupWifiOnly() && !isOnWifi(context)) return@withContext false
        try {
            backupNow(context, database, prefs, treeUri, BackupOptions.AUTOMATIC, password = null, now = now)
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val (key, arg) = when (error) {
                is SecurityException -> "backup.local_backup_permission" to null
                is IOException -> "backup.local_backup_io_failed" to null
                else -> "backup.error_operation_failed" to error.message
            }
            prefs.setLocalBackupFailure(key, arg)
            false
        }
    }
}
