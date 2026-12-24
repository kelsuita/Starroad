package com.kelsuita.starroad.auto

import android.os.Bundle
import androidx.activity.ComponentActivity
import com.kelsuita.starroad.xx.XxDetailCreateActivity

/**
 * Compatibility launcher activity forwarding to [XxDetailCreateActivity].
 * Live background auto-accounting popups are rendered directly by [AutoOverlayHost].
 */
class AutoConfirmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        XxDetailCreateActivity.start(
            context = this,
            bookId = intent.getLongExtra(EXTRA_BOOK_ID, 1L),
            initialDetailType = intent.getIntExtra(EXTRA_DETAIL_TYPE, 0).coerceIn(0, 3),
            initialDateMs = intent.getLongExtra(EXTRA_TIME_MS, System.currentTimeMillis()),
        )
        finish()
    }

    companion object {
        const val EXTRA_BOOK_ID = "book_id"
        const val EXTRA_DETAIL_TYPE = "detail_type"
        const val EXTRA_AMOUNT_CENTS = "amount_cents"
        const val EXTRA_TIME_MS = "time_ms"
        const val EXTRA_BIG_ID = "big_id"
        const val EXTRA_SMALL_ID = "small_id"
        const val EXTRA_ACCOUNT_ID = "account_id"
        const val EXTRA_ACCOUNT2_ID = "account2_id"
        const val EXTRA_REMARK = "remark"
        const val EXTRA_RULE_NAME = "rule_name"
    }
}
