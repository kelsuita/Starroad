package com.kelsuita.starroad

import android.app.Application
import androidx.room.InvalidationTracker
import com.kelsuita.starroad.data.CustomFontManager
import com.kelsuita.starroad.data.ImageStorageCleaner
import com.kelsuita.starroad.data.Languages
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.DatabaseSeeder
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.repo.BudgetRepository
import com.kelsuita.starroad.data.repo.CycleRepository
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.repo.TemplateRepository
import com.kelsuita.starroad.sync.ChinaHolidayService
import com.kelsuita.starroad.sync.CurrencyRateService
import com.kelsuita.starroad.sync.LocalBackupService
import com.kelsuita.starroad.sync.QuickRecordNotification
import com.kelsuita.starroad.sync.QuickSync
import com.kelsuita.starroad.sync.QuickSyncOutcome
import com.kelsuita.starroad.sync.WebDavBackup
import com.kelsuita.starroad.sync.lch.LchImportRepository
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class StarroadApplication : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var database: StarroadDatabase
        private set
    lateinit var preferences: PreferencesStore
        private set
    lateinit var importRepository: LchImportRepository
        private set
    lateinit var detailRepository: DetailRepository
        private set
    lateinit var cycleRepository: CycleRepository
        private set
    lateinit var budgetRepository: BudgetRepository
        private set
    lateinit var templateRepository: TemplateRepository
        private set
    lateinit var masterDataRepository: MasterDataRepository
        private set
    lateinit var seedDeferred: Deferred<Unit>
        private set

    private var localChangeObserver: InvalidationTracker.Observer? = null
    private val orphanCleanupDone = AtomicBoolean(false)
    private val foregroundSyncRunning = AtomicBoolean(false)
    private val _quickSyncConflict = MutableStateFlow<WebDavBackup?>(null)
    internal val quickSyncConflict: StateFlow<WebDavBackup?> = _quickSyncConflict.asStateFlow()

    internal fun clearQuickSyncConflict() {
        _quickSyncConflict.value = null
    }

    internal fun triggerForegroundSync() {
        if (!foregroundSyncRunning.compareAndSet(false, true)) return
        val ctx = applicationContext
        val prefs = preferences
        appScope.launch {
            try {
                runCatching { seedDeferred.await() }
                if (orphanCleanupDone.compareAndSet(false, true)) {
                    runCatching { ImageStorageCleaner.cleanupOrphans(ctx, database) }
                    runCatching {
                        CustomFontManager.clearPartials(ctx)
                        CustomFontManager.repairSerif(ctx)
                    }
                }
                runCatching { cycleRepository.runDueCycles() }
                runCatching {
                    val monthStart = database.appConfigDao().get(DatabaseSeeder.KEY_MONTH_START)?.toIntOrNull() ?: 1
                    val weekStart = database.appConfigDao().get(DatabaseSeeder.KEY_WEEK_START)?.toIntOrNull() ?: 1
                    budgetRepository.runDueCarryOvers(monthStart, weekStart)
                }
                runCatching {
                    QuickRecordNotification.sync(ctx, database, prefs.reminderSettings())
                    com.google.android.accessibility.selecttospeak.SelectToSpeakService.refreshRunningInstance()
                }
                runCatching { ChinaHolidayService.syncIfNeeded(ctx, force = false) }
                runCatching { CurrencyRateService.syncDatabaseRates(ctx, database, force = false) }
                runCatching { LocalBackupService.autoBackupIfDue(ctx, database, prefs) }
                if (prefs.quickSyncEnabled() && prefs.webDavBackupConfigured()) {
                    val outcome = runCatching { QuickSync.check(ctx, database, prefs) }.getOrNull()
                    if (outcome is QuickSyncOutcome.CloudConflict) {
                        _quickSyncConflict.value = outcome.backup
                    }
                }
            } finally {
                foregroundSyncRunning.set(false)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Languages.attach(this)
        preferences = PreferencesStore(this)
        Languages.set(preferences.language())
        PredictiveBack.apply(applicationInfo, preferences.appearance().predictiveBackEnabled)
        database = StarroadDatabase.getInstance(this)
        importRepository = LchImportRepository(database, preferences, applicationContext)
        detailRepository = DetailRepository(database)
        cycleRepository = CycleRepository(database)
        budgetRepository = BudgetRepository(database)
        templateRepository = TemplateRepository(database)
        masterDataRepository = MasterDataRepository(database)
        seedDeferred = appScope.async {
            PreferencesStore.withLocalChangeTrackingSuppressed {
                DatabaseSeeder.seedIfNeeded(database)
                database.invalidationTracker.refreshVersionsSync()
            }
            registerLocalChangeObserver()
        }
    }

    private fun registerLocalChangeObserver() {
        if (localChangeObserver != null) return
        val observer = object : InvalidationTracker.Observer(SYNCED_TABLES) {
            override fun onInvalidated(tables: Set<String>) {
                if (!PreferencesStore.isLocalChangeTrackingSuppressed()) {
                    preferences.touchLocalDataChange()
                }
            }
        }
        localChangeObserver = observer
        database.invalidationTracker.addObserver(observer)
    }

    companion object {
        private val SYNCED_TABLES = arrayOf(
            "app_config",
            "book",
            "currency",
            "account_group",
            "account",
            "category_big",
            "category_small",
            "tag_group",
            "tag",
            "shop_group",
            "shop",
            "member",
            "detail_link",
            "location",
            "detail",
            "budget_group",
            "budget_item",
            "budget_item_filter",
            "cycle_plan",
            "template",
        )
    }
}
