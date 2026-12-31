package com.kelsuita.starroad.sync.lch

import android.content.Context
import androidx.room.withTransaction
import com.kelsuita.starroad.auto.AutoTrackConfig
import com.google.android.accessibility.selecttospeak.SelectToSpeakService
import com.kelsuita.starroad.data.AccountExtrasStore
import com.kelsuita.starroad.data.DetailMediaAndFilterStore
import com.kelsuita.starroad.data.ImageStorageCleaner
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.sync.ReminderScheduler
import com.kelsuita.starroad.sync.bill.ExternalAccountMapStore
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Coordinates end-to-end `.lch` import into Room inside a single atomic transaction,
 * then synchronizes imported user preferences into [PreferencesStore] (when provided).
 * Any failure at read/decrypt/parse/validate/write leaves the existing database untouched.
 */
class LchImportRepository(
    private val database: StarroadDatabase,
    private val prefs: PreferencesStore? = null,
    private val appContext: Context? = null,
) {
    suspend fun importFromFile(
        file: File,
        displayName: String = file.name,
        onStage: (LchImportStage) -> Unit = {},
    ): MappedLchData = withContext(Dispatchers.IO) {
        if (!displayName.lowercase().endsWith(".lch") && !file.name.lowercase().endsWith(".lch")) {
            throw LchImportException(
                stage = LchImportStage.READ,
                detail = "File extension is not .lch: $displayName",
                messageKey = "backup.error.not_lch",
            )
        }

        onStage(LchImportStage.DECRYPT)
        val decrypted = LchDecryptor.decrypt(file)

        onStage(LchImportStage.PARSE)
        val snapshot = ObjectBoxReader.read(decrypted.databaseBytes)

        onStage(LchImportStage.VALIDATE)
        val mapped = LchMapper.map(
            snapshot = snapshot,
            fileName = displayName,
            sourceVersion = decrypted.sourceVersion,
        )

        onStage(LchImportStage.WRITE)
        try {
            replaceAllAtomic(mapped)
            prefs?.let { store ->
                mapped.importedSettings.applyTo(store)
                store.touchLocalDataChange()
            }
            appContext?.let { ctx ->
                mapped.importedSettings.autoChannelTag?.let { enabled ->
                    runCatching { AutoTrackConfig.setAutoChannelTagEnabled(ctx, enabled) }
                }
                prefs?.let { store ->
                    runCatching { ReminderScheduler.sync(ctx, store.reminderSettings()) }
                }
                runCatching { SelectToSpeakService.refreshRunningInstance() }
                runCatching { AccountExtrasStore.clearAll(ctx) }
                runCatching { DetailMediaAndFilterStore.clearFilterPresets(ctx) }
                runCatching { ExternalAccountMapStore.clearMappings(ctx) }
                runCatching { ImageStorageCleaner.cleanupOrphans(ctx, database) }
            }
        } catch (e: Exception) {
            throw LchImportException(
                stage = LchImportStage.WRITE,
                detail = e.message ?: "Database transaction failed",
                cause = e,
            )
        }
        mapped
    }

    suspend fun replaceAllAtomic(data: MappedLchData) {
        database.withTransaction {
            // Clear in reverse dependency order
            database.detailDao().clearDetails()
            database.cyclePlanDao().clearAll()
            database.templateDao().clearAll()
            database.budgetDao().clearFilters()
            database.budgetDao().clearItems()
            database.budgetDao().clearGroups()
            database.detailDao().clearLinks()
            database.detailDao().clearLocations()
            database.categoryDao().clearSmall()
            database.categoryDao().clearBig()
            database.tagDao().clearAll()
            database.tagDao().clearGroups()
            database.shopDao().clearAll()
            database.shopDao().clearGroups()
            database.memberDao().clearAll()
            database.accountDao().clearAccounts()
            database.accountDao().clearGroups()
            database.bookDao().clearAll()
            database.currencyDao().clearAll()
            database.importDao().clearResiduals()
            database.importDao().clearLogs()
            database.appConfigDao().clearAll()
            database.categoryVectorDao().deleteAll()

            // Insert in dependency order preserving original IDs
            database.currencyDao().insertAllPreservingIds(data.currencies)
            database.bookDao().insertAll(data.books)
            database.accountDao().insertGroups(data.accountGroups)
            database.accountDao().insertAccounts(data.accounts)
            database.categoryDao().insertBigAll(data.categoryBigs)
            database.categoryDao().insertSmallAll(data.categorySmalls)
            database.tagDao().insertGroups(data.tagGroups)
            database.tagDao().insertAll(data.tags)
            database.shopDao().insertGroups(data.shopGroups)
            database.shopDao().insertAll(data.shops)
            database.memberDao().insertAll(data.members)
            database.detailDao().insertLinks(data.detailLinks)
            database.detailDao().insertLocations(data.locations)
            database.detailDao().insertDetails(data.details)
            database.budgetDao().insertGroups(data.budgetGroups)
            database.budgetDao().insertItems(data.budgetItems)
            database.budgetDao().insertFilters(data.budgetFilters)
            database.templateDao().insertAll(data.templates)
            database.cyclePlanDao().insertAll(data.cyclePlans)
            database.importDao().insertResiduals(data.residuals)
            database.appConfigDao().putAll(data.configEntries)
            database.importDao().insertLog(data.importLog)
        }
    }
}
