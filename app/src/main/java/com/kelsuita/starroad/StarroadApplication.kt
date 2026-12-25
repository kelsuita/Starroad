package com.kelsuita.starroad

import android.app.Application
import com.kelsuita.starroad.data.Languages
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.DatabaseSeeder
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.repo.BudgetRepository
import com.kelsuita.starroad.data.repo.CycleRepository
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.repo.TemplateRepository
import com.kelsuita.starroad.sync.lch.LchImportRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
        appScope.launch {
            DatabaseSeeder.seedIfNeeded(database)
        }
    }
}
