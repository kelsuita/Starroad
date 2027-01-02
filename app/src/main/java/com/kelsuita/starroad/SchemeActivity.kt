package com.kelsuita.starroad

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.kelsuita.starroad.auto.AutoConfirmActivity
import com.kelsuita.starroad.data.AppLock
import com.kelsuita.starroad.data.Languages
import com.kelsuita.starroad.data.SchemeRouter
import com.kelsuita.starroad.data.db.DatabaseSeeder
import com.kelsuita.starroad.data.repo.SaveDetailResult
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.AccountLinkRules
import com.kelsuita.starroad.domain.DetailForm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Transparent relay Activity for `starroad://api/create` and compatible `xxjz://api/create`.
 * Disabled by default (`urlSchemeEnabled = false`) and silently exits when disabled without
 * leaking app data.
 */
class SchemeActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as StarroadApplication
        Languages.attach(app)
        Languages.set(app.preferences.language())
        if (!app.preferences.extensionSettings().urlSchemeEnabled) {
            finish()
            return
        }
        val lock = app.preferences.appLockSettings()
        if (lock.enabled && AppLock.usable(lock)) {
            val bootCount = runCatching {
                android.provider.Settings.Global.getInt(contentResolver, android.provider.Settings.Global.BOOT_COUNT, -1)
            }.getOrDefault(-1)
            val elapsed = android.os.SystemClock.elapsedRealtime()
            val bgAt = app.preferences.appLockBackgroundAt()
            val bgElapsed = if (bgAt > 0L) System.currentTimeMillis() - bgAt else 0L
            val timedOut = bgAt > 0L && AppLock.shouldLock(lock.enabled, lock.autoLockSeconds, bgElapsed)
            val unlocked = lock.persistUnlocked &&
                app.preferences.hasValidPersistedUnlock(bootCount, elapsed, lock.lockAfterReboot) &&
                !timedOut
            if (!unlocked) {
                Toast.makeText(this, tr("scheme.error_locked"), Toast.LENGTH_SHORT).show()
                finish()
                return
            }
        }
        val uri = intent?.data
        if (uri == null) {
            Toast.makeText(this, tr("scheme.error_param"), Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        val params = buildMap<String, String?> {
            for (name in uri.queryParameterNames) {
                put(name, uri.getQueryParameter(name))
            }
        }
        val isBrowsable = intent?.hasCategory(Intent.CATEGORY_BROWSABLE) == true
        val isDialog = uri.path == "/dialog" || isBrowsable
        val req = if (uri.path == "/dialog") {
            SchemeRouter.parseDialogRequest(uri.path, params)
        } else {
            SchemeRouter.parseCreateRequest(uri.path, params)
        }
        if (req == null) {
            Toast.makeText(this, tr("scheme.error_param"), Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        lifecycleScope.launch {
            app.seedDeferred.await()
            if (isDialog) {
                val intent = withContext(Dispatchers.IO) {
                    runCatching {
                        val db = app.database
                        val books = db.bookDao().getActive()
                        val currentBookId = db.appConfigDao().get(DatabaseSeeder.KEY_CURRENT_BOOK_ID)?.toLongOrNull() ?: 1L
                        val book = req.bookName?.let { n ->
                            books.firstOrNull { it.name.equals(n, ignoreCase = true) }
                        } ?: books.firstOrNull { it.id == currentBookId } ?: books.firstOrNull()
                        val bookId = book?.id ?: 1L
                        val accounts = AccountLinkRules.filterForBook(db.accountDao().getActiveAccounts(), bookId)
                        val acc1 = req.accountName?.let { n ->
                            accounts.firstOrNull { it.name.equals(n, ignoreCase = true) }
                        } ?: accounts.firstOrNull()
                        val acc2 = req.account2Name?.let { n ->
                            accounts.firstOrNull { it.name.equals(n, ignoreCase = true) }
                        }
                        val bigs = db.categoryDao().observeBig(bookId).first()
                        val smalls = db.categoryDao().observeSmall(bookId).first()
                        val matchedSmall = if (req.detailType in 0..3) {
                            val typed = smalls.filter { it.detailType == req.detailType && it.isDeleted == 0 }
                            req.childName?.let { c -> typed.firstOrNull { it.name.equals(c, ignoreCase = true) } }
                                ?: req.parentName?.let { p ->
                                    val big = bigs.firstOrNull { it.detailType == req.detailType && it.name.equals(p, ignoreCase = true) }
                                    big?.let { b -> typed.firstOrNull { it.bigTypeId == b.id } }
                                }
                                ?: typed.firstOrNull()
                        } else null
                        val tags = db.tagDao().observeActive(bookId).first()
                        val shops = db.shopDao().observeActive(bookId).first()
                        val members = db.memberDao().observeActive(bookId).first()

                        Intent(this@SchemeActivity, AutoConfirmActivity::class.java).apply {
                            putExtra(AutoConfirmActivity.EXTRA_BOOK_ID, bookId)
                            putExtra(AutoConfirmActivity.EXTRA_DETAIL_TYPE, req.detailType)
                            putExtra(AutoConfirmActivity.EXTRA_AMOUNT_CENTS, req.amountCents)
                            putExtra(AutoConfirmActivity.EXTRA_TIME_MS, req.timeMs)
                            putExtra(AutoConfirmActivity.EXTRA_BIG_ID, matchedSmall?.bigTypeId ?: 0L)
                            putExtra(AutoConfirmActivity.EXTRA_SMALL_ID, matchedSmall?.id ?: 0L)
                            putExtra(AutoConfirmActivity.EXTRA_ACCOUNT_ID, acc1?.id ?: 0L)
                            putExtra(AutoConfirmActivity.EXTRA_ACCOUNT2_ID, acc2?.id ?: 0L)
                            putExtra(AutoConfirmActivity.EXTRA_TAG_ID, req.tagName?.let { n -> tags.firstOrNull { it.name.equals(n, ignoreCase = true) }?.id } ?: 0L)
                            putExtra(AutoConfirmActivity.EXTRA_SHOP_ID, req.shopName?.let { n -> shops.firstOrNull { it.name.equals(n, ignoreCase = true) }?.id } ?: 0L)
                            putExtra(AutoConfirmActivity.EXTRA_MEMBER_ID, req.memberName?.let { n -> members.firstOrNull { it.name.equals(n, ignoreCase = true) }?.id } ?: 0L)
                            putExtra(AutoConfirmActivity.EXTRA_REMARK, req.remark.orEmpty())
                            putExtra(AutoConfirmActivity.EXTRA_RULE_NAME, "URL Scheme")
                        }
                    }.getOrNull()
                }
                if (intent != null) {
                    startActivity(intent)
                } else {
                    Toast.makeText(this@SchemeActivity, tr("scheme.error_param"), Toast.LENGTH_SHORT).show()
                }
                finish()
                return@launch
            }
            val message = withContext(Dispatchers.IO) {
                runCatching {
                    val db = app.database
                    val books = db.bookDao().getActive()
                    val currentBookId = db.appConfigDao().get(DatabaseSeeder.KEY_CURRENT_BOOK_ID)?.toLongOrNull() ?: 1L
                    val book = req.bookName?.let { n ->
                        books.firstOrNull { it.name.equals(n, ignoreCase = true) }
                    } ?: books.firstOrNull { it.id == currentBookId } ?: books.firstOrNull()
                        ?: return@withContext tr("scheme.error_param")

                    val accounts = AccountLinkRules.filterForBook(db.accountDao().getActiveAccounts(), book.id)
                    val acc1 = req.accountName?.let { n ->
                        accounts.firstOrNull { it.name.equals(n, ignoreCase = true) }
                    } ?: accounts.firstOrNull() ?: return@withContext tr("scheme.error_no_account")
                    val acc2 = req.account2Name?.let { n ->
                        accounts.firstOrNull { it.name.equals(n, ignoreCase = true) }
                    }

                    val bigs = db.categoryDao().observeBig(book.id).first()
                    val smalls = db.categoryDao().observeSmall(book.id).first()
                    val matchedSmall = if (req.detailType in 0..3) {
                        val typed = smalls.filter { it.detailType == req.detailType && it.isDeleted == 0 }
                        req.childName?.let { c -> typed.firstOrNull { it.name.equals(c, ignoreCase = true) } }
                            ?: req.parentName?.let { p ->
                                val big = bigs.firstOrNull { it.detailType == req.detailType && it.name.equals(p, ignoreCase = true) }
                                big?.let { b -> typed.firstOrNull { it.bigTypeId == b.id } }
                            }
                            ?: typed.firstOrNull()
                    } else null

                    val currencies = db.currencyDao().getActive()
                    val currencyId = req.currencyCode?.let { c ->
                        currencies.firstOrNull { it.code.equals(c, ignoreCase = true) || it.name.equals(c, ignoreCase = true) }?.id?.toInt()
                    } ?: book.currencyId

                    val tags = db.tagDao().observeActive(book.id).first()
                    val shops = db.shopDao().observeActive(book.id).first()
                    val members = db.memberDao().observeActive(book.id).first()

                    val form = DetailForm(
                        editId = null,
                        bookId = book.id,
                        detailType = req.detailType,
                        amountCents = req.amountCents,
                        currencyId = currencyId,
                        timeMs = req.timeMs,
                        bigTypeId = matchedSmall?.bigTypeId ?: 0L,
                        smallTypeId = matchedSmall?.id ?: 0L,
                        smallTypeDetailType = matchedSmall?.detailType,
                        accountId = acc1.id,
                        account2Id = acc2?.id ?: 0L,
                        tagId = req.tagName?.let { n -> tags.firstOrNull { it.name.equals(n, ignoreCase = true) }?.id } ?: 0L,
                        shopId = req.shopName?.let { n -> shops.firstOrNull { it.name.equals(n, ignoreCase = true) }?.id } ?: 0L,
                        memberId = req.memberName?.let { n -> members.firstOrNull { it.name.equals(n, ignoreCase = true) }?.id } ?: 0L,
                        borrowDateMs = if (req.detailType == 3) req.timeMs else 0L,
                        remark = req.remark.orEmpty(),
                        activeAccountIds = accounts.map { it.id }.toSet(),
                    )
                    when (val res = app.detailRepository.saveDetail(form)) {
                        is SaveDetailResult.Success -> tr("scheme.created")
                        is SaveDetailResult.ValidationFailed -> tr(res.error.messageKey)
                    }
                }.getOrElse { tr("scheme.error_param") }
            }
            Toast.makeText(this@SchemeActivity, message, Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
