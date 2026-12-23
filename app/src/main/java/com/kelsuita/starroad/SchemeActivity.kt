package com.kelsuita.starroad

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import com.kelsuita.starroad.data.Languages
import com.kelsuita.starroad.data.SchemeRouter
import com.kelsuita.starroad.data.db.DatabaseSeeder
import com.kelsuita.starroad.data.repo.SaveDetailResult
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.DetailForm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Transparent relay Activity for `starroad://api/create` and compatible `xxjz://api/create`.
 * Disabled by default (`urlSchemeEnabled = false`) and silently exits when disabled without
 * leaking app data.
 */
class SchemeActivity : ComponentActivity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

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
        if (lock.enabled) {
            val bootCount = runCatching {
                android.provider.Settings.Global.getInt(contentResolver, android.provider.Settings.Global.BOOT_COUNT, -1)
            }.getOrDefault(-1)
            val elapsed = android.os.SystemClock.elapsedRealtime()
            val unlocked = lock.persistUnlocked &&
                app.preferences.hasValidPersistedUnlock(bootCount, elapsed, lock.lockAfterReboot)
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
        val req = SchemeRouter.parseCreateRequest(uri.path, params)
        if (req == null) {
            Toast.makeText(this, tr("scheme.error_param"), Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        scope.launch {
            val message = withContext(Dispatchers.IO) {
                runCatching {
                    val db = app.database
                    val books = db.bookDao().getActive()
                    val currentBookId = db.appConfigDao().get(DatabaseSeeder.KEY_CURRENT_BOOK_ID)?.toLongOrNull() ?: 1L
                    val book = req.bookName?.let { n ->
                        books.firstOrNull { it.name.equals(n, ignoreCase = true) }
                    } ?: books.firstOrNull { it.id == currentBookId } ?: books.firstOrNull()
                        ?: return@withContext tr("scheme.error_param")

                    val accounts = db.accountDao().getActiveAccounts()
                    val acc1 = req.accountName?.let { n ->
                        accounts.firstOrNull { it.name.equals(n, ignoreCase = true) }
                    } ?: accounts.firstOrNull() ?: return@withContext tr("scheme.error_no_account")
                    val acc2 = req.account2Name?.let { n ->
                        accounts.firstOrNull { it.name.equals(n, ignoreCase = true) }
                    }

                    val bigs = db.categoryDao().observeBig(book.id).first()
                    val smalls = db.categoryDao().observeSmall(book.id).first()
                    val matchedSmall = if (req.detailType in 0..1) {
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
