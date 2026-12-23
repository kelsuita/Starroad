package com.kelsuita.starroad.data

import android.content.Context
import com.kelsuita.starroad.data.db.AppConfigEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Manages orphan cleanup for private image directories (`covers/` and `images/`) per §5.8.
 * Pure path-matching helpers are kept JVM-testable with zero Android dependencies.
 */
internal object ImageStorageCleaner {
    private val MANAGED_DIRS = listOf("covers", "images")

    fun isManagedImagePath(relPath: String): Boolean {
        if (relPath.isBlank() || relPath.startsWith("/") || relPath.contains("..") || relPath.contains("\\")) {
            return false
        }
        return MANAGED_DIRS.any { dir ->
            relPath.startsWith("$dir/") && relPath.length > dir.length + 1
        }
    }

    /**
     * Collects all referenced private image paths from book covers and both active and
     * recycle-bin details (so restoring a detail from Recycle Bin keeps its image intact).
     */
    fun collectReferencedPaths(
        appConfigs: List<AppConfigEntity>,
        details: List<DetailEntity>,
    ): Set<String> {
        val refs = LinkedHashSet<String>()
        for (entry in appConfigs) {
            if (!entry.key.startsWith("book_cover_")) continue
            val value = entry.value.trim()
            if (isManagedImagePath(value)) refs += value
        }
        for (detail in details) {
            val img = detail.img?.trim().orEmpty()
            if (isManagedImagePath(img)) refs += img
        }
        return refs
    }

    fun findOrphanRelativePaths(
        existingRelPaths: Collection<String>,
        referencedRelPaths: Set<String>,
    ): List<String> = existingRelPaths.filter { rel ->
        isManagedImagePath(rel) && rel !in referencedRelPaths
    }

    /**
     * Deletes unreferenced regular files inside `filesDir/covers` and `filesDir/images`.
     * Never throws; returns the number of deleted files.
     */
    suspend fun cleanupOrphans(
        context: Context,
        database: StarroadDatabase,
    ): Int = withContext(Dispatchers.IO) {
        val configs = database.appConfigDao().getAll()
        val details = database.detailDao().getAllDetails()
        val referenced = collectReferencedPaths(configs, details)

        val existing = ArrayList<String>()
        for (dirName in MANAGED_DIRS) {
            val dir = File(context.filesDir, dirName)
            if (!dir.isDirectory) continue
            dir.listFiles()?.forEach { file ->
                if (file.isFile) {
                    existing += "$dirName/${file.name}"
                }
            }
        }

        val orphans = findOrphanRelativePaths(existing, referenced)
        var deleted = 0
        for (rel in orphans) {
            val ok = runCatching { File(context.filesDir, rel).delete() }.getOrDefault(false)
            if (ok) deleted++
        }
        deleted
    }
}
