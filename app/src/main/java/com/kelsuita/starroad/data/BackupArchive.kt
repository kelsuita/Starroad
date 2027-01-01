package com.kelsuita.starroad.data

import android.content.Context
import androidx.room.withTransaction
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.AccountGroupEntity
import com.kelsuita.starroad.data.db.AppConfigEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.BudgetGroupEntity
import com.kelsuita.starroad.data.db.BudgetItemEntity
import com.kelsuita.starroad.data.db.BudgetItemFilterEntity
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CategoryVectorEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.CyclePlanEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.DetailLinkEntity
import com.kelsuita.starroad.data.db.ImportLogEntity
import com.kelsuita.starroad.data.db.ImportResidualEntity
import com.kelsuita.starroad.data.db.LocationEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.ShopGroupEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.db.TagGroupEntity
import com.kelsuita.starroad.data.db.TemplateEntity
import com.kelsuita.starroad.sync.ChinaHolidayService
import com.kelsuita.starroad.sync.CurrencyRateService
import com.kelsuita.starroad.sync.WebDavSettings
import com.kelsuita.starroad.sync.bill.ExternalAccountMapStore
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.io.inputstream.ZipInputStream
import net.lingala.zip4j.io.outputstream.ZipOutputStream
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod

@Serializable
data class BackupOptions(
    val images: Boolean = true,
    val webDavConfig: Boolean = true,
) {
    companion object {
        val AUTOMATIC = BackupOptions(images = true, webDavConfig = true)
    }
}

@Serializable
data class BackupCategoryVector(
    val textHash: String,
    val rawText: String,
    val coreText: String,
    val type: Int,
    val category: String,
    val subCategory: String = "",
    val vectorBase64: String,
    val weight: Double = 0.8,
    val hitCount: Int = 0,
    val source: Int = CategoryVectorEntity.SOURCE_A11Y_WEAK,
    val detailId: Long = 0L,
    val modelVersion: String,
    val createdAt: Long,
    val lastHitAt: Long = 0L,
) {
    fun toEntity(): CategoryVectorEntity? {
        val bytes = runCatching { Base64.getDecoder().decode(vectorBase64) }.getOrNull()
            ?.takeIf { it.isNotEmpty() } ?: return null
        return CategoryVectorEntity(
            textHash = textHash,
            rawText = rawText,
            coreText = coreText,
            type = type,
            category = category,
            subCategory = subCategory,
            vector = bytes,
            weight = weight,
            hitCount = hitCount,
            source = source,
            detailId = detailId,
            modelVersion = modelVersion,
            createdAt = createdAt,
            lastHitAt = lastHitAt,
        )
    }

    companion object {
        fun fromEntity(entity: CategoryVectorEntity): BackupCategoryVector = BackupCategoryVector(
            textHash = entity.textHash,
            rawText = entity.rawText,
            coreText = entity.coreText,
            type = entity.type,
            category = entity.category,
            subCategory = entity.subCategory,
            vectorBase64 = Base64.getEncoder().encodeToString(entity.vector),
            weight = entity.weight,
            hitCount = entity.hitCount,
            source = entity.source,
            detailId = entity.detailId,
            modelVersion = entity.modelVersion,
            createdAt = entity.createdAt,
            lastHitAt = entity.lastHitAt,
        )
    }
}

@Serializable
data class BackupData(
    val format: String = FORMAT,
    val version: Int = VERSION,
    val exportedAtMs: Long = 0L,
    val appConfig: List<AppConfigEntity> = emptyList(),
    val books: List<BookEntity> = emptyList(),
    val currencies: List<CurrencyEntity> = emptyList(),
    val accountGroups: List<AccountGroupEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val categoryBig: List<CategoryBigEntity> = emptyList(),
    val categorySmall: List<CategorySmallEntity> = emptyList(),
    val tagGroups: List<TagGroupEntity> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val shopGroups: List<ShopGroupEntity> = emptyList(),
    val shops: List<ShopEntity> = emptyList(),
    val members: List<MemberEntity> = emptyList(),
    val detailLinks: List<DetailLinkEntity> = emptyList(),
    val locations: List<LocationEntity> = emptyList(),
    val details: List<DetailEntity> = emptyList(),
    val budgetGroups: List<BudgetGroupEntity> = emptyList(),
    val budgetItems: List<BudgetItemEntity> = emptyList(),
    val budgetItemFilters: List<BudgetItemFilterEntity> = emptyList(),
    val importLogs: List<ImportLogEntity> = emptyList(),
    val importResiduals: List<ImportResidualEntity> = emptyList(),
    val cyclePlans: List<CyclePlanEntity> = emptyList(),
    val templates: List<TemplateEntity> = emptyList(),
    val categoryVectors: List<BackupCategoryVector> = emptyList(),
    val appearance: Appearance = Appearance(),
    val accountingSettings: AccountingSettings = AccountingSettings(),
    val displaySettings: DisplaySettings = DisplaySettings(),
    val reminderSettings: ReminderSettings = ReminderSettings(),
    val extensionSettings: ExtensionSettings = ExtensionSettings(),
    val language: String = AppLanguage.FollowSystem.name,
) {
    companion object {
        const val FORMAT = "starroad-backup"
        const val VERSION = 3
        const val MAX_BYTES = 64 * 1024 * 1024

        private val codec = Json {
            ignoreUnknownKeys = true
            encodeDefaults = false
        }

        fun toJson(data: BackupData): String = codec.encodeToString(data)

        fun fromJson(text: String): BackupData {
            val parsed = codec.decodeFromString<BackupData>(text)
            require(parsed.format == FORMAT) { tr("backup.error_invalid_file") }
            require(parsed.version in 1..VERSION) { tr("backup.error_version_incompatible") }
            return parsed
        }
    }
}

@Serializable
data class WebDavCredentialsBackup(
    val url: String = "",
    val account: String = "",
    val password: String = "",
    val secret: String? = null,
)

@Serializable
data class BackupImageRef(
    val relPath: String,
    val fileName: String,
)

/**
 * Optional metadata stored beside `backup.json`.
 * App lock settings and PIN hashes are intentionally excluded from backups.
 */
@Serializable
data class BackupExtras(
    val webDavBackup: WebDavCredentialsBackup? = null,
    val images: List<BackupImageRef> = emptyList(),
    val accountExtras: Map<String, String> = emptyMap(),
    val savedFiltersJson: String? = null,
    val externalAccountMapJson: String? = null,
    val currencyRatePrefs: Map<String, String> = emptyMap(),
    val chinaHolidayPrefs: Map<String, String> = emptyMap(),
)

class BackupPayload internal constructor(
    val backup: BackupData,
    val extras: BackupExtras? = null,
    val images: Map<String, File> = emptyMap(),
    internal val attachmentFailures: Int = 0,
) : Closeable {
    override fun close() {
        images.values.forEach { it.delete() }
    }
}

object BackupArchive {
    const val MIME_TYPE = "application/zip"
    const val EXTENSION = ".zip"

    const val MAX_ARCHIVE_BYTES = 384L * 1024 * 1024
    private const val MAX_BACKUP_JSON_BYTES = BackupData.MAX_BYTES.toLong()
    private const val MAX_EXTRAS_BYTES = 1024L * 1024
    private const val MAX_IMAGE_BYTES = 16L * 1024 * 1024
    private const val MAX_ENTRIES = 256
    private const val MAX_IMAGES = 200

    private const val ENTRY_BACKUP = "backup.json"
    private const val ENTRY_EXTRAS = "extras.json"
    private const val IMAGES_PREFIX = "images/"

    private val safeName = Regex("[A-Za-z0-9._-]{1,128}")
    private val extrasCodec = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    class BackupPasswordRequiredException : Exception()
    class BackupPasswordException : Exception()

    /** Caller owns and must delete the returned temp file. */
    suspend fun createFile(
        context: Context,
        database: StarroadDatabase,
        prefs: PreferencesStore,
        options: BackupOptions,
        password: String?,
        nowMs: Long = System.currentTimeMillis(),
    ): File {
        val snapshot = database.withTransaction {
            BackupData(
                exportedAtMs = nowMs,
                appConfig = database.appConfigDao().getAll(),
                books = database.bookDao().getAll(),
                currencies = database.currencyDao().getAll(),
                accountGroups = database.accountDao().getAllGroups(),
                accounts = database.accountDao().getAllAccounts(),
                categoryBig = database.categoryDao().getAllBig(),
                categorySmall = database.categoryDao().getAllSmall(),
                tagGroups = database.tagDao().getAllGroups(),
                tags = database.tagDao().getAll(),
                shopGroups = database.shopDao().getAllGroups(),
                shops = database.shopDao().getAll(),
                members = database.memberDao().getAll(),
                detailLinks = database.detailDao().getAllLinks(),
                locations = database.detailDao().getAllLocations(),
                details = database.detailDao().getAllDetails(),
                budgetGroups = database.budgetDao().getAllGroups(),
                budgetItems = database.budgetDao().getAllItems(),
                budgetItemFilters = database.budgetDao().getAllFilters(),
                importLogs = database.importDao().getAllLogs(),
                importResiduals = database.importDao().getAllResiduals(),
                cyclePlans = database.cyclePlanDao().getAll(),
                templates = database.templateDao().getAll(),
                categoryVectors = database.categoryVectorDao().getAll()
                    .map(BackupCategoryVector::fromEntity),
                appearance = prefs.appearance(),
                accountingSettings = prefs.accountingSettings(),
                displaySettings = prefs.displaySettings(),
                reminderSettings = prefs.reminderSettings(),
                extensionSettings = prefs.extensionSettings(),
                language = prefs.language().name,
            )
        }

        val encrypted = !password.isNullOrEmpty()
        var extras = BackupExtras(
            accountExtras = AccountExtrasStore.exportAll(context),
            savedFiltersJson = DetailMediaAndFilterStore.exportRaw(context),
            externalAccountMapJson = ExternalAccountMapStore.exportRaw(context),
            currencyRatePrefs = CurrencyRateService.exportPrefs(context),
            chinaHolidayPrefs = ChinaHolidayService.exportPrefs(context),
        )
        if (encrypted && options.webDavConfig) {
            val url = prefs.webDavBackupUrl()
            val account = prefs.webDavBackupAccount()
            val pw = runCatching { WebDavSettings.decryptPassword(prefs.encryptedWebDavBackupPassword()) }.getOrDefault("")
            val sec = runCatching { WebDavSettings.decryptPassword(prefs.encryptedWebDavBackupSecret()) }.getOrDefault("")
            if (url.isNotBlank() || account.isNotBlank() || pw.isNotBlank() || sec.isNotBlank()) {
                extras = extras.copy(
                    webDavBackup = WebDavCredentialsBackup(
                        url = url,
                        account = account,
                        password = pw.take(2048),
                        secret = sec.takeIf { it.isNotBlank() }?.take(2048),
                    ),
                )
            }
        }

        val assets = linkedMapOf<String, File>()
        if (options.images) {
            val refs = ArrayList<BackupImageRef>()
            val relPaths = LinkedHashSet<String>()
            snapshot.appConfig
                .filter { it.key.startsWith("book_cover_") && it.value.isNotBlank() }
                .forEach { relPaths += it.value.trim() }
            snapshot.details
                .forEach { d ->
                    val img = d.img?.takeIf(String::isNotBlank) ?: return@forEach
                    com.kelsuita.starroad.domain.DetailImageCodec.parse(img).forEach { relPaths += it }
                }
            fun addCustomIcon(dir: String, raw: String?) {
                val clean = raw?.trim().orEmpty()
                val lower = clean.lowercase()
                if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".gif") || lower.endsWith(".bmp")) {
                    val rel = if (clean.startsWith("$dir/")) clean else "$dir/$clean"
                    relPaths += rel
                }
            }
            snapshot.books.forEach { addCustomIcon("covers", it.icon) }
            snapshot.accounts.forEach { addCustomIcon("account_icons", it.icon) }
            snapshot.members.forEach { addCustomIcon("member_avatars", it.icon) }
            snapshot.shops.forEach { addCustomIcon("shop_icons", it.icon) }
            snapshot.categoryBig.forEach { addCustomIcon("category_icons", it.icon) }
            snapshot.categorySmall.forEach { addCustomIcon("category_icons", it.icon) }
            snapshot.budgetItems.forEach { addCustomIcon("budget_icons", it.icon) }

            for (rel in relPaths.take(MAX_IMAGES)) {
                if (!isSafeRelativePath(rel)) continue
                val file = File(context.filesDir, rel)
                if (!file.isFile || file.length() <= 0L || file.length() > MAX_IMAGE_BYTES) continue
                val name = sha256Hex(rel) + extFor(rel)
                refs += BackupImageRef(relPath = rel, fileName = name)
                assets["$IMAGES_PREFIX$name"] = file
            }
            extras = extras.copy(images = refs)
        }

        val outFile = File.createTempFile("starroad-", EXTENSION, context.cacheDir)
        try {
            writeArchive(outFile, snapshot, extras, assets, password)
            return outFile
        } catch (error: Throwable) {
            outFile.delete()
            throw error
        }
    }

    internal fun writeArchive(
        file: File,
        backup: BackupData,
        extras: BackupExtras,
        assets: Map<String, File>,
        password: String?,
    ) {
        // Strip WebDAV credentials unconditionally when writing a plaintext archive.
        val metadata = if (password.isNullOrEmpty()) extras.copy(webDavBackup = null) else extras
        val texts = mapOf(
            ENTRY_BACKUP to BackupData.toJson(backup),
            ENTRY_EXTRAS to extrasCodec.encodeToString(metadata),
        )
        val secret = password?.takeIf { it.isNotEmpty() }?.toCharArray()
        try {
            file.outputStream().buffered().use { out ->
                val zip = if (secret == null) ZipOutputStream(out) else ZipOutputStream(out, secret)
                zip.use {
                    val budget = Budget()
                    fun entry(name: String, source: InputStream) = source.use { input ->
                        zip.putNextEntry(
                            ZipParameters().apply {
                                fileNameInZip = name
                                compressionMethod = CompressionMethod.DEFLATE
                                if (secret != null) {
                                    isEncryptFiles = true
                                    encryptionMethod = EncryptionMethod.AES
                                    aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                                }
                            },
                        )
                        require(budget.transfer(input, zip, entryLimit(name)!!) > 0)
                        zip.closeEntry()
                    }
                    texts.forEach { (name, text) -> entry(name, text.byteInputStream(Charsets.UTF_8)) }
                    assets.forEach { (name, asset) -> entry(name, asset.inputStream()) }
                }
            }
            require(file.length() <= MAX_ARCHIVE_BYTES) { tr("backup.error_too_large") }
        } finally {
            secret?.fill('\u0000')
        }
    }

    fun read(file: File, password: String? = null): BackupPayload {
        require(file.length() in 1..MAX_ARCHIVE_BYTES) { tr("backup.error_too_large") }
        val secret = password?.takeIf { it.isNotEmpty() }?.toCharArray()
        val staged = mutableMapOf<String, File>()
        val seen = hashSetOf<String>()
        val budget = Budget()
        var backup: BackupData? = null
        var extras: BackupExtras? = null
        var sawCoreEntry = false
        var allEncrypted = true
        val stageDir = file.absoluteFile.parentFile ?: error("Missing parent dir")
        try {
            file.inputStream().buffered().use { input ->
                val zip = if (secret == null) ZipInputStream(input) else ZipInputStream(input, secret)
                zip.use {
                    while (true) {
                        val header = zip.nextEntry ?: break
                        val name = header.fileName
                        require(seen.add(name) && seen.size <= MAX_ENTRIES) { tr("backup.error_invalid_file") }
                        val limit = entryLimit(name)
                        when {
                            limit == null -> budget.transfer(zip, null, MAX_ARCHIVE_BYTES)
                            name == ENTRY_BACKUP || name == ENTRY_EXTRAS -> {
                                sawCoreEntry = true
                                allEncrypted = allEncrypted && header.isEncrypted &&
                                    header.encryptionMethod == EncryptionMethod.AES
                                val out = ByteArrayOutputStream()
                                budget.transfer(zip, out, limit)
                                val text = out.toString("UTF-8").removePrefix("\uFEFF")
                                if (name == ENTRY_BACKUP) backup = BackupData.fromJson(text)
                                else extras = extrasCodec.decodeFromString<BackupExtras>(text)
                            }
                            else -> {
                                val temp = File.createTempFile("starroad-", ".stage", stageDir)
                                staged[name] = temp
                                temp.outputStream().use { budget.transfer(zip, it, limit) }
                            }
                        }
                    }
                }
            }
            val core = requireNotNull(backup) { tr("backup.error_invalid_file") }
            val safeExtras = extras?.let {
                validateExtras(if (sawCoreEntry && allEncrypted) it else it.copy(webDavBackup = null))
            }
            val images = linkedMapOf<String, File>()
            safeExtras?.images?.forEach { ref ->
                staged["$IMAGES_PREFIX${ref.fileName}"]?.takeIf { it.length() > 0 }?.let { images[ref.relPath] = it }
            }
            val requestedCount = extras?.images?.distinctBy { it.relPath }?.size ?: 0
            val failures = (requestedCount - images.size).coerceAtLeast(0)
            val payload = BackupPayload(core, safeExtras, images, failures)
            staged.values.removeAll(images.values.toSet())
            return payload
        } catch (error: ZipException) {
            if (error.type == ZipException.Type.WRONG_PASSWORD || error.message?.contains("password", true) == true) {
                if (secret == null) throw BackupPasswordRequiredException().also { it.initCause(error) }
                throw BackupPasswordException().also { it.initCause(error) }
            }
            throw IllegalArgumentException(tr("backup.error_invalid_file"), error)
        } finally {
            staged.values.forEach { it.delete() }
            secret?.fill('\u0000')
        }
    }

    data class RestoreResult(val attachmentFailures: Int)

    /**
     * Transactionally replaces all 20 Room tables and restores settings & images.
     * Device-local AppLock preferences are never touched or overwritten.
     */
    suspend fun applyPayload(
        context: Context,
        database: StarroadDatabase,
        prefs: PreferencesStore,
        payload: BackupPayload,
    ): RestoreResult {
        val data = payload.backup
        PreferencesStore.withLocalChangeTrackingSuppressed {
            database.withTransaction {
                // Clear children before parents for foreign key integrity
                database.budgetDao().clearFilters()
                database.budgetDao().clearItems()
                database.budgetDao().clearGroups()
                database.templateDao().clearAll()
                database.cyclePlanDao().clearAll()
                database.detailDao().clearDetails()
                database.detailDao().clearLinks()
                database.detailDao().clearLocations()
                database.importDao().clearResiduals()
                database.importDao().clearLogs()
                database.categoryVectorDao().deleteAll()
                database.memberDao().clearAll()
                database.shopDao().clearAll()
                database.shopDao().clearGroups()
                database.tagDao().clearAll()
                database.tagDao().clearGroups()
                database.categoryDao().clearSmall()
                database.categoryDao().clearBig()
                database.accountDao().clearAccounts()
                database.accountDao().clearGroups()
                database.currencyDao().clearAll()
                database.bookDao().clearAll()
                database.appConfigDao().clearAll()

                // Insert parents before children
                database.appConfigDao().putAll(data.appConfig)
                database.bookDao().insertAll(data.books)
                database.currencyDao().insertAllPreservingIds(data.currencies)
                database.accountDao().insertGroups(data.accountGroups)
                database.accountDao().insertAccounts(data.accounts)
                database.categoryDao().insertBigAll(data.categoryBig)
                database.categoryDao().insertSmallAll(data.categorySmall)
                database.tagDao().insertGroups(data.tagGroups)
                database.tagDao().insertAll(data.tags)
                database.shopDao().insertGroups(data.shopGroups)
                database.shopDao().insertAll(data.shops)
                database.memberDao().insertAll(data.members)
                database.detailDao().insertLinks(data.detailLinks)
                database.detailDao().insertLocations(data.locations)
                database.detailDao().insertDetails(data.details)
                database.cyclePlanDao().insertAll(data.cyclePlans)
                database.templateDao().insertAll(data.templates)
                database.budgetDao().insertGroups(data.budgetGroups)
                database.budgetDao().insertItems(data.budgetItems)
                database.budgetDao().insertFilters(data.budgetItemFilters)
                data.importLogs.forEach { database.importDao().insertLog(it) }
                database.importDao().insertResiduals(data.importResiduals)
                for (vector in data.categoryVectors) {
                    vector.toEntity()?.let { database.categoryVectorDao().upsert(it) }
                }
            }
            database.invalidationTracker.refreshVersionsSync()
        }

        prefs.setAppearance(data.appearance)
        prefs.setAccountingSettings(data.accountingSettings)
        prefs.setDisplaySettings(data.displaySettings)
        prefs.setReminderSettings(data.reminderSettings)
        prefs.setExtensionSettings(data.extensionSettings)
        AppLanguage.entries.firstOrNull { it.name == data.language }?.let { prefs.setLanguage(it) }

        payload.extras?.webDavBackup?.let { cfg ->
            if (cfg.url.isNotBlank() || cfg.account.isNotBlank()) {
                val encPwd = runCatching { WebDavSettings.encryptPassword(cfg.password) }.getOrDefault("")
                val encSec = runCatching { cfg.secret?.let(WebDavSettings::encryptPassword).orEmpty() }.getOrDefault("")
                prefs.saveWebDavConfig(
                    url = cfg.url,
                    account = cfg.account,
                    encryptedPassword = encPwd,
                    encryptedSecret = encSec,
                )
            }
        }

        var failures = payload.attachmentFailures
        payload.images.forEach { (rel, file) ->
            if (!isSafeRelativePath(rel)) {
                failures++
                return@forEach
            }
            val dest = File(context.filesDir, rel)
            val ok = runCatching {
                dest.parentFile?.mkdirs()
                file.copyTo(dest, overwrite = true)
            }.isSuccess
            if (!ok) {
                failures++
            }
        }
        payload.extras?.let { ex ->
            if (ex.accountExtras.isNotEmpty()) AccountExtrasStore.importAll(context, ex.accountExtras)
            if (ex.savedFiltersJson != null) DetailMediaAndFilterStore.importRaw(context, ex.savedFiltersJson)
            if (ex.externalAccountMapJson != null) ExternalAccountMapStore.importRaw(context, ex.externalAccountMapJson)
            if (ex.currencyRatePrefs.isNotEmpty()) CurrencyRateService.importPrefs(context, ex.currencyRatePrefs)
            if (ex.chinaHolidayPrefs.isNotEmpty()) ChinaHolidayService.importPrefs(context, ex.chinaHolidayPrefs)
        }
        ImageStorageCleaner.cleanupOrphans(context, database)
        prefs.touchLocalDataChange()
        return RestoreResult(attachmentFailures = failures)
    }

    private fun validateExtras(extras: BackupExtras): BackupExtras {
        val images = extras.images
            .filter { isSafeRelativePath(it.relPath) && safeName.matches(it.fileName) }
            .distinctBy { it.relPath }
            .take(MAX_IMAGES)
        val creds = extras.webDavBackup?.let { cfg ->
            if (cfg.url.length > 2048 || cfg.account.length > 512) {
                throw IllegalArgumentException(tr("backup.error_invalid_file"))
            }
            WebDavCredentialsBackup(
                url = cfg.url.trim(),
                account = cfg.account.trim(),
                password = cfg.password.take(2048),
                secret = cfg.secret?.take(2048),
            )
        }
        return extras.copy(webDavBackup = creds, images = images)
    }

    private fun isSafeRelativePath(rel: String): Boolean {
        if (rel.isBlank() || rel.startsWith("/") || rel.contains("..") || rel.contains("\\")) return false
        return rel.startsWith("covers/") ||
            rel.startsWith("images/") ||
            rel.startsWith("bill_images/") ||
            rel.startsWith("account_icons/") ||
            rel.startsWith("member_avatars/") ||
            rel.startsWith("shop_icons/") ||
            rel.startsWith("category_icons/") ||
            rel.startsWith("budget_icons/")
    }

    private fun sha256Hex(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun extFor(rel: String): String {
        val ext = rel.substringAfterLast('.', "").lowercase()
        return if (ext in setOf("jpg", "jpeg", "png", "webp")) ".$ext" else ".bin"
    }

    private fun entryLimit(name: String): Long? = when {
        name == ENTRY_BACKUP -> MAX_BACKUP_JSON_BYTES
        name == ENTRY_EXTRAS -> MAX_EXTRAS_BYTES
        name.startsWith(IMAGES_PREFIX) && safeName.matches(name.removePrefix(IMAGES_PREFIX)) -> MAX_IMAGE_BYTES
        else -> null
    }

    private class Budget {
        private var remaining = MAX_ARCHIVE_BYTES
        private val buffer = ByteArray(64 * 1024)

        fun transfer(input: InputStream, output: OutputStream?, limit: Long): Long {
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) return total
                total += count
                remaining -= count
                require(remaining >= 0 && total <= limit) { tr("backup.error_too_large") }
                output?.write(buffer, 0, count)
            }
        }
    }
}
