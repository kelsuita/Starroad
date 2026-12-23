package com.kelsuita.starroad.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.StarroadDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal fun isOnWifi(context: Context): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
}

internal sealed interface QuickSyncDecision {
    data object UpToDate : QuickSyncDecision
    data object UploadLocal : QuickSyncDecision
    data class UseCloud(val backup: WebDavBackup) : QuickSyncDecision
}

internal enum class CloudConflictReason { NEWER, DIVERGED, UNKNOWN }

private const val CLOCK_TOLERANCE_MS = 5_000L

internal fun cloudConflictReason(
    backup: WebDavBackup,
    remote: List<WebDavBackup>,
    knownRemoteName: String?,
    localChangedAt: Long,
    lastSyncAt: Long,
): CloudConflictReason {
    if (backup.modified <= 0L) return CloudConflictReason.UNKNOWN
    val known = remote.firstOrNull { it.name == knownRemoteName }
    val baseline = maxOf(localChangedAt, lastSyncAt, known?.modified ?: 0L)
    if ((!knownRemoteName.isNullOrBlank() && (known == null || known.modified <= 0L)) ||
        baseline <= 0L || backup.modified - baseline <= CLOCK_TOLERANCE_MS ||
        remote.any { it.name != backup.name && (it.modified <= 0L || it.modified >= backup.modified) }
    ) return CloudConflictReason.DIVERGED
    return CloudConflictReason.NEWER
}

internal fun decideQuickSync(
    remote: List<WebDavBackup>,
    localChangedAt: Long,
    lastBackupAt: Long,
    knownRemoteName: String?,
): QuickSyncDecision {
    if (remote.isEmpty()) return QuickSyncDecision.UploadLocal
    val known = remote.firstOrNull { it.name == knownRemoteName }
    val others = remote.filter { it.name != known?.name }
    val order = compareBy<WebDavBackup> { it.modified }.thenBy { it.name }
    val latest = others.maxWithOrNull(order)
    val undated = others.filter { it.modified <= 0L }.maxWithOrNull(order)
    if (known != null) {
        if (undated != null) return QuickSyncDecision.UseCloud(undated)
        if (latest != null && (known.modified <= 0L || latest.modified > known.modified)) {
            return if (latest.modified > 0L && localChangedAt > latest.modified) {
                QuickSyncDecision.UploadLocal
            } else {
                QuickSyncDecision.UseCloud(latest)
            }
        }
        return if (localChangedAt > lastBackupAt) QuickSyncDecision.UploadLocal
        else QuickSyncDecision.UpToDate
    }
    if (undated != null) return QuickSyncDecision.UseCloud(undated)
    val candidate = requireNotNull(latest)
    return if (candidate.modified > 0L && localChangedAt > candidate.modified) {
        QuickSyncDecision.UploadLocal
    } else {
        QuickSyncDecision.UseCloud(candidate)
    }
}

private fun claimPendingIfPresent(prefs: PreferencesStore, remote: List<WebDavBackup>) {
    val pending = prefs.quickSyncPending() ?: return
    val match = remote.firstOrNull { it.name == pending.name } ?: return
    if (pending.size <= 0L || match.length <= 0L || match.length == pending.size) {
        prefs.recordSync(
            name = pending.name,
            revision = pending.revision,
            at = match.modified.takeIf { it > 0L } ?: System.currentTimeMillis(),
        )
    }
}

internal sealed interface QuickSyncOutcome {
    data object Skipped : QuickSyncOutcome
    data object UpToDate : QuickSyncOutcome
    data object AutoBackedUp : QuickSyncOutcome
    data class CloudConflict(val backup: WebDavBackup, val reason: CloudConflictReason) : QuickSyncOutcome
}

internal object QuickSync {
    private val syncLock = Mutex()
    private val deferredKeys = HashSet<String>()

    private fun keyFor(url: String, account: String, backup: WebDavBackup) =
        "$url|$account|${backup.name}|${backup.modified}"

    fun defer(prefs: PreferencesStore, backup: WebDavBackup) {
        synchronized(deferredKeys) {
            deferredKeys += keyFor(prefs.webDavBackupUrl(), prefs.webDavBackupAccount(), backup)
        }
    }

    fun isDeferred(prefs: PreferencesStore, backup: WebDavBackup): Boolean =
        synchronized(deferredKeys) {
            keyFor(prefs.webDavBackupUrl(), prefs.webDavBackupAccount(), backup) in deferredKeys
        }

    fun decision(prefs: PreferencesStore, remote: List<WebDavBackup>): QuickSyncDecision? {
        claimPendingIfPresent(prefs, remote)
        val known = prefs.quickSyncKnownRemoteName()
        if (remote.isEmpty() && known.isNotBlank()) return null
        val decision = decideQuickSync(remote, prefs.lastLocalChangeAt(), prefs.syncedChangeAt(), known)
        val candidate = (decision as? QuickSyncDecision.UseCloud)?.backup
            ?: remote.maxWithOrNull(compareBy<WebDavBackup> { it.modified }.thenBy { it.name })
        if (candidate != null && candidate.name != known && isDeferred(prefs, candidate)) return null
        return decision
    }

    suspend fun check(
        context: Context,
        database: StarroadDatabase,
        prefs: PreferencesStore,
    ): QuickSyncOutcome = withContext(Dispatchers.IO) {
        if (!prefs.quickSyncEnabled() || !prefs.webDavBackupConfigured()) return@withContext QuickSyncOutcome.Skipped
        if (prefs.webDavBackupWifiOnly() && !isOnWifi(context)) return@withContext QuickSyncOutcome.Skipped
        syncLock.withLock {
            WebDavBackupLock.withLock {
                val service = WebDavBackupService(context, database, prefs)
                val remote = service.list()
                if (!prefs.quickSyncEnabled() || (prefs.webDavBackupWifiOnly() && !isOnWifi(context))) {
                    return@withContext QuickSyncOutcome.Skipped
                }
                when (val d = decision(prefs, remote)) {
                    null -> QuickSyncOutcome.Skipped
                    QuickSyncDecision.UpToDate -> QuickSyncOutcome.UpToDate
                    QuickSyncDecision.UploadLocal -> {
                        service.backupAutomatic()
                        QuickSyncOutcome.AutoBackedUp
                    }
                    is QuickSyncDecision.UseCloud -> QuickSyncOutcome.CloudConflict(
                        d.backup,
                        cloudConflictReason(
                            d.backup,
                            remote,
                            prefs.quickSyncKnownRemoteName(),
                            prefs.lastLocalChangeAt(),
                            prefs.webDavBackupLastAt(),
                        ),
                    )
                }
            }
        }
    }

    suspend fun overwriteCloud(
        context: Context,
        database: StarroadDatabase,
        prefs: PreferencesStore,
    ): WebDavBackup = withContext(Dispatchers.IO) {
        syncLock.withLock {
            WebDavBackupLock.withLock {
                withContext(NonCancellable) {
                    WebDavBackupService(context, database, prefs).backupAutomatic()
                }
            }
        }
    }
}
