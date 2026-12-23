package com.kelsuita.starroad.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kelsuita.starroad.data.BackupArchive
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.tr
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.withLock

internal class WebDavBackupWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val prefs = PreferencesStore(ctx)
        val db = StarroadDatabase.getInstance(ctx)
        return WebDavBackupLock.withLock {
            if (!prefs.webDavBackupDue()) return@withLock Result.success()
            if (prefs.webDavBackupWifiOnly() && !isOnWifi(ctx)) return@withLock Result.retry()
            try {
                val service = WebDavBackupService(ctx, db, prefs)
                if (prefs.quickSyncEnabled()) {
                    val decision = QuickSync.decision(prefs, service.list())
                    if (decision == null || decision is QuickSyncDecision.UseCloud) return@withLock Result.success()
                }
                service.backupAutomatic()
                Result.success()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val (key, arg) = webDavFailure(error)
                prefs.setWebDavBackupFailure(key, arg)
                if (isPermanentWebDavError(error)) Result.failure() else Result.retry()
            }
        }
    }
}

internal object WebDavBackupScheduler {
    private const val PERIODIC_WORK = "starroad-webdav-periodic"
    private const val CATCH_UP_WORK = "starroad-webdav-catch-up"

    private fun constraints(): Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun ensure(context: Context, prefs: PreferencesStore) {
        if (!prefs.webDavBackupEnabled() || !prefs.webDavBackupConfigured()) {
            cancel(context)
            return
        }
        val wm = WorkManager.getInstance(context)
        val interval = prefs.webDavBackupIntervalHours().toLong().coerceAtLeast(1L)
        wm.enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<WebDavBackupWorker>(interval, TimeUnit.HOURS)
                .setConstraints(constraints())
                .build(),
        )
        if (prefs.webDavBackupDue()) {
            wm.enqueueUniqueWork(
                CATCH_UP_WORK,
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<WebDavBackupWorker>()
                    .setConstraints(constraints())
                    .build(),
            )
        }
    }

    fun cancel(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork(PERIODIC_WORK)
        wm.cancelUniqueWork(CATCH_UP_WORK)
    }
}

internal fun webDavFailure(error: Exception): Pair<String, String?> = when (error) {
    is SyncError -> error.key to error.arg
    is BackupArchive.BackupPasswordException,
    is BackupArchive.BackupPasswordRequiredException,
    -> "backup.webdav_decrypt_failed" to null
    is IOException -> "backup.webdav_connection_failed" to null
    is IllegalArgumentException -> "backup.error_operation_failed" to error.message
    else -> "backup.error_operation_failed" to (error.message ?: tr("backup.error_operation_failed"))
}

internal fun isPermanentWebDavError(error: Exception): Boolean = when (error) {
    is BackupArchive.BackupPasswordException,
    is BackupArchive.BackupPasswordRequiredException,
    is IllegalArgumentException,
    -> true
    is SyncError -> error.key in setOf(
        "webdav.error_auth",
        "webdav.error_https",
        "webdav.error_url",
        "webdav.error_host",
    )
    else -> false
}
