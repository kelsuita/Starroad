package com.kelsuita.starroad.sync.lch

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.room.withTransaction
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.AppConfigEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.repo.MasterDataRules
import com.kelsuita.starroad.domain.DetailImageCodec
import com.kelsuita.starroad.sync.SyncError
import com.kelsuita.starroad.sync.WebDavBackup
import com.kelsuita.starroad.sync.WebDavClient
import com.kelsuita.starroad.sync.WebDavSettings
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LchImageImportResult(
    val copiedFiles: Int,
    val updatedDetails: Int,
    val updatedIcons: Int,
    val missingFiles: Int,
)

private data class SourceImage(
    val name: String,
    val openStream: () -> InputStream?,
)

/** Imports user's Xiaoxing custom images (bill photos / icons) from a zip or SAF folder tree. */
object LchImageImporter {
    private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")
    const val XIAOXING_IMAGES_FOLDER = "小星记账备份/账单图片/"
    private const val MAX_FILE_BYTES = 30 * 1024 * 1024
    private const val MAX_ZIP_ENTRIES = 10_000

    /**
     * Collects every referenced custom image basename (lowercased) mapped to the target private
     * directories (`bill_images`, `covers`, `account_icons`, `member_avatars`, `shop_icons`,
     * `category_icons`, `budget_icons`), covering both active and recycle-bin details.
     */
    internal suspend fun collectNeededDirsByBase(
        database: StarroadDatabase,
    ): Map<String, Set<String>> {
        val neededDirsByBase = HashMap<String, MutableSet<String>>()
        fun markNeeded(dirName: String, raw: String?) {
            val clean = raw?.trim().orEmpty()
            if (!isImageName(clean)) return
            val base = sanitizeFileName(basename(clean)).lowercase()
            if (base.isEmpty()) return
            neededDirsByBase.getOrPut(base) { LinkedHashSet() }.add(dirName)
        }
        for (d in database.detailDao().getAllDetails()) {
            DetailImageCodec.parse(d.img).forEach { token ->
                val base = sanitizeFileName(basename(token)).lowercase()
                if (base.isNotEmpty()) {
                    neededDirsByBase.getOrPut(base) { LinkedHashSet() }.add("bill_images")
                }
            }
        }
        for (book in database.bookDao().getAll()) markNeeded("covers", book.icon)
        for (cfg in database.appConfigDao().getAll()) {
            if (cfg.key.startsWith("book_cover_")) markNeeded("covers", cfg.value)
        }
        for (acc in database.accountDao().getAllAccounts()) markNeeded("account_icons", acc.icon)
        for (m in database.memberDao().getAll()) markNeeded("member_avatars", m.icon)
        for (shop in database.shopDao().getAll()) markNeeded("shop_icons", shop.icon)
        for (big in database.categoryDao().getAllBig()) markNeeded("category_icons", big.icon)
        for (small in database.categoryDao().getAllSmall()) markNeeded("category_icons", small.icon)
        for (budget in database.budgetDao().getAllItems()) markNeeded("budget_icons", budget.icon)
        return neededDirsByBase
    }

    /**
     * Counts referenced custom image files (bill photos incl. recycle bin, book covers,
     * shop logos, member avatars, account icons, category & budget custom icons) that are
     * not yet present in app-private storage.
     */
    suspend fun countMissingImages(
        context: Context,
        database: StarroadDatabase,
    ): Int = withContext(Dispatchers.IO) {
        val checked = HashSet<String>()
        var missing = 0
        fun checkOne(dirName: String, raw: String?) {
            val clean = raw?.trim().orEmpty()
            if (!isImageName(clean)) return
            val base = sanitizeFileName(basename(clean))
            if (base.isEmpty()) return
            val key = "$dirName/${base.lowercase()}"
            if (!checked.add(key)) return
            val inDir = File(File(context.filesDir, dirName), base)
            val inFiles = File(context.filesDir, clean)
            val present = (inDir.isFile && inDir.length() > 0L) || (inFiles.isFile && inFiles.length() > 0L)
            if (!present) missing++
        }
        for (d in database.detailDao().getAllDetails()) {
            DetailImageCodec.parse(d.img).forEach { checkOne("bill_images", it) }
        }
        for (book in database.bookDao().getAll()) checkOne("covers", book.icon)
        for (cfg in database.appConfigDao().getAll()) {
            if (cfg.key.startsWith("book_cover_")) checkOne("covers", cfg.value)
        }
        for (acc in database.accountDao().getAllAccounts()) checkOne("account_icons", acc.icon)
        for (m in database.memberDao().getAll()) checkOne("member_avatars", m.icon)
        for (shop in database.shopDao().getAll()) checkOne("shop_icons", shop.icon)
        for (big in database.categoryDao().getAllBig()) checkOne("category_icons", big.icon)
        for (small in database.categoryDao().getAllSmall()) checkOne("category_icons", small.icon)
        for (budget in database.budgetDao().getAllItems()) checkOne("budget_icons", budget.icon)
        missing
    }

    suspend fun importFromZip(
        context: Context,
        database: StarroadDatabase,
        zipBytes: ByteArray,
    ): LchImageImportResult = importFromZipStream(context, database) {
        ByteArrayInputStream(zipBytes)
    }

    suspend fun importFromZipUri(
        context: Context,
        database: StarroadDatabase,
        zipUri: Uri,
    ): LchImageImportResult = importFromZipStream(context, database) {
        context.contentResolver.openInputStream(zipUri)
    }

    suspend fun importFromZipStream(
        context: Context,
        database: StarroadDatabase,
        openStream: () -> InputStream?,
    ): LchImageImportResult = withContext(Dispatchers.IO) {
        // 1. Collect all referenced image basenames -> target dirs from Room first so we only
        //    stream-extract files that are actually referenced, avoiding OOM on large zips.
        val neededDirsByBase = collectNeededDirsByBase(database)

        var copied = 0
        val extractedPaths = HashMap<String, String>() // "$dirName/$baseLower" -> "$dirName/$sanitizedBase"
        val buffer = ByteArray(16 * 1024)

        if (neededDirsByBase.isNotEmpty()) {
            openStream()?.buffered()?.use { rawIn ->
                ZipInputStream(rawIn).use { zis ->
                    var count = 0
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        count++
                        if (count > MAX_ZIP_ENTRIES) {
                            zis.closeEntry()
                            break
                        }
                        if (!entry.isDirectory && isImageName(entry.name)) {
                            val base = sanitizeFileName(basename(entry.name))
                            val lower = base.lowercase()
                            val dirs = neededDirsByBase[lower]
                            if (dirs != null) {
                                val pendingDirs = dirs.filter { dirName ->
                                    val key = "$dirName/$lower"
                                    if (extractedPaths.containsKey(key)) return@filter false
                                    val existing = File(File(context.filesDir, dirName), base)
                                    if (existing.isFile && existing.length() > 0L) {
                                        extractedPaths[key] = "$dirName/$base"
                                        false
                                    } else {
                                        true
                                    }
                                }
                                if (pendingDirs.isNotEmpty()) {
                                    val primaryDir = File(context.filesDir, pendingDirs.first()).apply { mkdirs() }
                                    val primaryOut = File(primaryDir, base)
                                    val tmpFile = File(primaryDir, ".tmp_${System.nanoTime()}_$base")
                                    var totalRead = 0L
                                    var ok = true
                                    try {
                                        FileOutputStream(tmpFile).use { fos ->
                                            while (true) {
                                                val r = zis.read(buffer)
                                                if (r <= 0) break
                                                totalRead += r
                                                if (totalRead > MAX_FILE_BYTES) {
                                                    ok = false
                                                    break
                                                }
                                                fos.write(buffer, 0, r)
                                            }
                                        }
                                        if (ok && totalRead > 0L) {
                                            if (primaryOut.exists()) primaryOut.delete()
                                            val moved = tmpFile.renameTo(primaryOut) || run {
                                                tmpFile.copyTo(primaryOut, overwrite = true)
                                                tmpFile.delete()
                                                true
                                            }
                                            if (moved) {
                                                copied++
                                                extractedPaths["${pendingDirs.first()}/$lower"] = "${pendingDirs.first()}/$base"
                                                for (extraDirName in pendingDirs.drop(1)) {
                                                    val extraDir = File(context.filesDir, extraDirName).apply { mkdirs() }
                                                    val extraOut = File(extraDir, base)
                                                    primaryOut.copyTo(extraOut, overwrite = true)
                                                    copied++
                                                    extractedPaths["$extraDirName/$lower"] = "$extraDirName/$base"
                                                }
                                            }
                                        }
                                    } finally {
                                        if (tmpFile.exists()) tmpFile.delete()
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                    }
                }
            }
        }

        fun resolveExtracted(dirName: String, token: String): String? {
            val base = sanitizeFileName(basename(token))
            if (base.isEmpty()) return null
            val key = "$dirName/${base.lowercase()}"
            extractedPaths[key]?.let { return it }
            val existing = File(File(context.filesDir, dirName), base)
            if (existing.isFile && existing.length() > 0L) {
                val rel = "$dirName/$base"
                extractedPaths[key] = rel
                return rel
            }
            return null
        }

        updateDatabaseReferences(database, copied, ::resolveExtracted)
    }

    suspend fun importFromTree(
        context: Context,
        database: StarroadDatabase,
        treeUri: Uri,
    ): LchImageImportResult = withContext(Dispatchers.IO) {
        val sources = mutableListOf<SourceImage>()
        val resolver = context.contentResolver

        fun walk(parentDocumentId: String, depth: Int) {
            if (depth > 12) return
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val docId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val mime = cursor.getString(2).orEmpty()
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        walk(docId, depth + 1)
                    } else if (isImageName(name)) {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        sources += SourceImage(name) {
                            runCatching { resolver.openInputStream(docUri) }.getOrNull()
                        }
                    }
                }
            }
        }

        val rootDocId = runCatching {
            DocumentsContract.getTreeDocumentId(treeUri)
        }.getOrNull()
        if (rootDocId != null) walk(rootDocId, 0)
        importSources(context, database, sources)
    }

    /**
     * Pulls missing referenced Xiaoxing images on demand from WebDAV `小星记账备份/账单图片/`
     * (mirroring Xiaoxing's `g4/i.java` + `g4/d.java` selective download flow).
     */
    suspend fun importFromWebDav(
        context: Context,
        database: StarroadDatabase,
        prefs: PreferencesStore,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): LchImageImportResult = withContext(Dispatchers.IO) {
        if (!prefs.webDavBackupConfigured()) {
            throw SyncError("backup.webdav_error_not_configured")
        }
        val neededDirsByBase = collectNeededDirsByBase(database)
        val extractedPaths = HashMap<String, String>()
        val pendingByBase = LinkedHashMap<String, List<String>>()

        for ((lowerBase, dirs) in neededDirsByBase) {
            val missingDirs = ArrayList<String>()
            for (dirName in dirs) {
                val existingDir = File(context.filesDir, dirName)
                val existingFile = existingDir.listFiles()
                    ?.firstOrNull { it.isFile && it.length() > 0L && it.name.equals(lowerBase, ignoreCase = true) }
                if (existingFile != null) {
                    extractedPaths["$dirName/$lowerBase"] = "$dirName/${existingFile.name}"
                } else {
                    missingDirs += dirName
                }
            }
            if (missingDirs.isNotEmpty()) {
                pendingByBase[lowerBase] = missingDirs
            }
        }

        var copied = 0
        if (pendingByBase.isNotEmpty()) {
            val password = WebDavSettings.decryptPassword(prefs.encryptedWebDavBackupPassword())
            val client = WebDavClient(
                root = prefs.webDavBackupUrl(),
                username = prefs.webDavBackupAccount(),
                password = password,
            )
            try {
                val remoteFiles = try {
                    client.listFiles(XIAOXING_IMAGES_FOLDER) { isImageName(it) }
                } catch (e: SyncError) {
                    if (e.key == "webdav.error_http" && e.arg == "404") emptyList() else throw e
                }
                val toDownload = LinkedHashMap<String, WebDavBackup>()
                for (remote in remoteFiles) {
                    val base = sanitizeFileName(basename(remote.name))
                    val lower = base.lowercase()
                    if (lower in pendingByBase && lower !in toDownload) {
                        toDownload[lower] = remote
                    }
                }
                val total = toDownload.size
                var idx = 0
                for ((lower, remote) in toDownload) {
                    idx++
                    onProgress(idx, total)
                    val targetDirs = pendingByBase[lower].orEmpty()
                    if (targetDirs.isEmpty()) continue
                    val base = sanitizeFileName(basename(remote.name))
                    if (base.isEmpty()) continue
                    val primaryDirName = targetDirs.first()
                    val primaryDir = File(context.filesDir, primaryDirName).apply { mkdirs() }
                    val primaryOut = File(primaryDir, base)
                    val tmpFile = File(primaryDir, ".tmp_${System.nanoTime()}_$base")
                    try {
                        client.download(remote, tmpFile, MAX_FILE_BYTES.toLong())
                        if (tmpFile.isFile && tmpFile.length() > 0L) {
                            if (primaryOut.exists()) primaryOut.delete()
                            val moved = tmpFile.renameTo(primaryOut) || run {
                                tmpFile.copyTo(primaryOut, overwrite = true)
                                tmpFile.delete()
                                true
                            }
                            if (moved) {
                                copied++
                                extractedPaths["$primaryDirName/$lower"] = "$primaryDirName/$base"
                                for (extraDirName in targetDirs.drop(1)) {
                                    val extraDir = File(context.filesDir, extraDirName).apply { mkdirs() }
                                    val extraOut = File(extraDir, base)
                                    primaryOut.copyTo(extraOut, overwrite = true)
                                    copied++
                                    extractedPaths["$extraDirName/$lower"] = "$extraDirName/$base"
                                }
                            }
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: SyncError) {
                        if (e.key == "webdav.error_auth" || e.key == "webdav.error_host") throw e
                    } catch (_: Exception) {
                        // Skip single corrupted/unreachable image so remaining files continue importing.
                    } finally {
                        if (tmpFile.exists()) tmpFile.delete()
                    }
                }
            } finally {
                client.close()
            }
        }

        fun resolveExtracted(dirName: String, token: String): String? {
            val base = sanitizeFileName(basename(token))
            if (base.isEmpty()) return null
            val key = "$dirName/${base.lowercase()}"
            extractedPaths[key]?.let { return it }
            val existing = File(File(context.filesDir, dirName), base)
            if (existing.isFile && existing.length() > 0L) {
                val rel = "$dirName/$base"
                extractedPaths[key] = rel
                return rel
            }
            return null
        }

        updateDatabaseReferences(database, copied, ::resolveExtracted)
    }

    private suspend fun importSources(
        context: Context,
        database: StarroadDatabase,
        sources: List<SourceImage>,
    ): LchImageImportResult {
        val byName = LinkedHashMap<String, SourceImage>()
        for (s in sources) {
            val base = sanitizeFileName(basename(s.name))
            if (base.isNotEmpty()) byName.putIfAbsent(base.lowercase(), s)
        }
        var copied = 0
        var updatedDetails = 0
        var updatedIcons = 0
        var missing = 0
        val cachedCopied = HashMap<String, String?>()

        fun copyTo(dirName: String, token: String): String? {
            val base = sanitizeFileName(basename(token))
            if (base.isEmpty()) return null
            val cacheKey = "$dirName/${base.lowercase()}"
            if (cachedCopied.containsKey(cacheKey)) return cachedCopied[cacheKey]
            val src = byName[base.lowercase()]
            if (src == null) {
                cachedCopied[cacheKey] = null
                return null
            }
            val dir = File(context.filesDir, dirName).apply { mkdirs() }
            val outFile = File(dir, base)
            if (!outFile.isFile || outFile.length() <= 0L) {
                val tmp = File(dir, "$base.tmp")
                var ok = false
                runCatching {
                    src.openStream()?.use { input ->
                        var total = 0L
                        val buf = ByteArray(16 * 1024)
                        FileOutputStream(tmp).use { fos ->
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                total += read
                                if (total > MAX_FILE_BYTES) {
                                    total = -1L
                                    break
                                }
                                fos.write(buf, 0, read)
                            }
                        }
                        if (total > 0L) {
                            if (outFile.exists()) outFile.delete()
                            ok = tmp.renameTo(outFile) || runCatching {
                                tmp.copyTo(outFile, overwrite = true)
                                true
                            }.getOrDefault(false)
                        }
                    }
                }
                if (tmp.exists()) tmp.delete()
                if (!ok) {
                    cachedCopied[cacheKey] = null
                    return null
                }
                copied++
            }
            val rel = "$dirName/$base"
            cachedCopied[cacheKey] = rel
            return rel
        }

        val res = updateDatabaseReferences(database, copied = 0, resolve = ::copyTo)
        return res.copy(copiedFiles = copied)
    }

    private suspend fun updateDatabaseReferences(
        database: StarroadDatabase,
        copied: Int,
        resolve: (dirName: String, token: String) -> String?,
    ): LchImageImportResult {
        var updatedDetails = 0
        var updatedIcons = 0
        var missing = 0
        database.withTransaction {
            for (d in database.detailDao().getAllDetails()) {
                val tokens = DetailImageCodec.parse(d.img)
                if (tokens.isEmpty()) continue
                val mapped = ArrayList<String>(tokens.size)
                var anyResolved = false
                for (t in tokens) {
                    val rel = resolve("bill_images", t)
                    if (rel != null) {
                        mapped += rel
                        anyResolved = true
                    } else {
                        mapped += t
                        missing++
                    }
                }
                if (anyResolved) {
                    val encoded = DetailImageCodec.encode(mapped)
                    if (d.img != encoded) {
                        database.detailDao().updateDetail(d.copy(img = encoded))
                        updatedDetails++
                    }
                }
            }

            for (book in database.bookDao().getAll()) {
                val coverKey = MasterDataRules.bookCoverConfigKey(book.id)
                val cfgVal = database.appConfigDao().get(coverKey)?.trim().orEmpty()
                val rawToken = when {
                    isImageName(book.icon?.trim().orEmpty()) -> book.icon!!.trim()
                    isImageName(cfgVal) -> cfgVal
                    else -> ""
                }
                if (rawToken.isEmpty()) continue
                val rel = resolve("covers", rawToken) ?: continue
                var touched = false
                if (book.icon != rel) {
                    database.bookDao().updateBook(book.copy(icon = rel))
                    touched = true
                }
                if (cfgVal != rel) {
                    database.appConfigDao().put(AppConfigEntity(coverKey, rel))
                    touched = true
                }
                if (touched) updatedIcons++
            }
            for (acc in database.accountDao().getAllAccounts()) {
                val icon = acc.icon?.trim().orEmpty()
                if (!isImageName(icon)) continue
                val rel = resolve("account_icons", icon) ?: continue
                if (acc.icon != rel) {
                    database.accountDao().updateAccount(acc.copy(icon = rel))
                    updatedIcons++
                }
            }
            for (m in database.memberDao().getAll()) {
                val icon = m.icon?.trim().orEmpty()
                if (!isImageName(icon)) continue
                val rel = resolve("member_avatars", icon) ?: continue
                if (m.icon != rel) {
                    database.memberDao().updateMember(m.copy(icon = rel))
                    updatedIcons++
                }
            }
            for (shop in database.shopDao().getAll()) {
                val icon = shop.icon?.trim().orEmpty()
                if (!isImageName(icon)) continue
                val rel = resolve("shop_icons", icon) ?: continue
                if (shop.icon != rel) {
                    database.shopDao().updateShop(shop.copy(icon = rel))
                    updatedIcons++
                }
            }
            for (big in database.categoryDao().getAllBig()) {
                val icon = big.icon?.trim().orEmpty()
                if (!isImageName(icon)) continue
                val rel = resolve("category_icons", icon) ?: continue
                if (big.icon != rel) {
                    database.categoryDao().updateBig(big.copy(icon = rel))
                    updatedIcons++
                }
            }
            for (small in database.categoryDao().getAllSmall()) {
                val icon = small.icon?.trim().orEmpty()
                if (!isImageName(icon)) continue
                val rel = resolve("category_icons", icon) ?: continue
                if (small.icon != rel) {
                    database.categoryDao().updateSmall(small.copy(icon = rel))
                    updatedIcons++
                }
            }
            for (budget in database.budgetDao().getAllItems()) {
                val icon = budget.icon?.trim().orEmpty()
                if (!isImageName(icon)) continue
                val rel = resolve("budget_icons", icon) ?: continue
                if (budget.icon != rel) {
                    database.budgetDao().updateItem(budget.copy(icon = rel))
                    updatedIcons++
                }
            }
        }
        return LchImageImportResult(
            copiedFiles = copied,
            updatedDetails = updatedDetails,
            updatedIcons = updatedIcons,
            missingFiles = missing,
        )
    }

    private fun basename(path: String): String {
        val clean = path.trim().substringBefore('?').substringBefore('#')
        return clean.substringAfterLast('/').substringAfterLast('\\')
    }

    private fun sanitizeFileName(name: String): String {
        val base = name.trim()
        if (base.isEmpty() || base == "." || base == "..") return ""
        return base.replace(Regex("[\\\\/:*?\"<>|\\x00-\\x1F]"), "_")
    }

    private fun isImageName(raw: String): Boolean {
        val ext = raw.substringAfterLast('.', "").lowercase()
        return ext in IMAGE_EXTS
    }
}
