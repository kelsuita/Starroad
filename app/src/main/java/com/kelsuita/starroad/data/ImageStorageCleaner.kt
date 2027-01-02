package com.kelsuita.starroad.data

import android.content.Context
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.AppConfigEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.BudgetItemEntity
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Manages orphan cleanup for private image directories (`covers/` and `images/`) per §5.8.
 * Pure path-matching helpers are kept JVM-testable with zero Android dependencies.
 */
internal object ImageStorageCleaner {
    private val MANAGED_DIRS = listOf(
        "covers",
        "images",
        "bill_images",
        "account_icons",
        "member_avatars",
        "shop_icons",
        "category_icons",
        "budget_icons",
    )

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
        accounts: List<AccountEntity> = emptyList(),
        members: List<MemberEntity> = emptyList(),
        shops: List<ShopEntity> = emptyList(),
        bigCategories: List<CategoryBigEntity> = emptyList(),
        smallCategories: List<CategorySmallEntity> = emptyList(),
        books: List<BookEntity> = emptyList(),
        budgetItems: List<BudgetItemEntity> = emptyList(),
    ): Set<String> {
        val refs = LinkedHashSet<String>()
        for (entry in appConfigs) {
            if (!entry.key.startsWith("book_cover_")) continue
            val value = entry.value.trim()
            if (isManagedImagePath(value)) refs += value
        }
        for (detail in details) {
            com.kelsuita.starroad.domain.DetailImageCodec.parse(detail.img).forEach { raw ->
                val img = raw.trim()
                val candidate = if (img.contains('/')) img else "bill_images/$img"
                if (isManagedImagePath(candidate)) refs += candidate
            }
        }
        fun addIcon(dir: String, raw: String?) {
            val clean = raw?.trim().orEmpty()
            val lower = clean.lowercase()
            if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".gif") || lower.endsWith(".bmp")) {
                val candidate = if (clean.startsWith("$dir/")) clean else "$dir/$clean"
                if (isManagedImagePath(candidate)) refs += candidate
            }
        }
        books.forEach { addIcon("covers", it.icon) }
        accounts.forEach { addIcon("account_icons", it.icon) }
        members.forEach { addIcon("member_avatars", it.icon) }
        shops.forEach { addIcon("shop_icons", it.icon) }
        bigCategories.forEach { addIcon("category_icons", it.icon) }
        smallCategories.forEach { addIcon("category_icons", it.icon) }
        budgetItems.forEach { addIcon("budget_icons", it.icon) }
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
        val books = database.bookDao().getAll()
        val accounts = database.accountDao().getAllAccounts()
        val members = database.memberDao().getAll()
        val shops = database.shopDao().getAll()
        val bigs = database.categoryDao().getAllBig()
        val smalls = database.categoryDao().getAllSmall()
        val budgets = database.budgetDao().getAllItems()
        val referenced = collectReferencedPaths(configs, details, accounts, members, shops, bigs, smalls, books, budgets)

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
