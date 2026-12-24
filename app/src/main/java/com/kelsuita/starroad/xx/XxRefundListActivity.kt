package com.kelsuita.starroad.xx

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.kelsuita.starroad.R
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.domain.DetailForm
import com.kelsuita.starroad.domain.Money
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Native Material 3 Refund List Activity modeled after Xiaoxing's `DetailRefundListActivity`.
 */
class XxRefundListActivity : AppCompatActivity() {

    private lateinit var db: StarroadDatabase
    private lateinit var detailRepo: DetailRepository
    private var parentDetailId: Long = 0L
    private var bookId: Long = 1L
    private var parentDetail: DetailEntity? = null
    private var refunds: List<DetailEntity> = emptyList()
    private lateinit var rv: RecyclerView
    private val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)

    override fun onCreate(savedInstanceState: Bundle?) {
        applyTheme()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        db = StarroadDatabase.getInstance(applicationContext)
        detailRepo = DetailRepository(db)
        parentDetailId = intent.getLongExtra(EXTRA_DETAIL_ID, 0L)
        bookId = intent.getLongExtra(EXTRA_BOOK_ID, 1L)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val appBar = AppBarLayout(this).apply { fitsSystemWindows = true }
        val toolbar = MaterialToolbar(this).apply {
            title = "退款记录"
            setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material)
            setNavigationOnClickListener { finish() }
        }
        appBar.addView(toolbar)

        rv = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@XxRefundListActivity)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        val btnAdd = MaterialButton(this).apply {
            text = "添加退款"
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                setMargins(32, 16, 32, 24)
            }
            setOnClickListener { showAddRefundDialog() }
        }

        root.addView(appBar)
        root.addView(rv)
        root.addView(btnAdd)
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val navBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.ime()).bottom
            v.setPadding(0, 0, 0, navBottom)
            insets
        }
        reload()
    }

    private fun applyTheme() {
        val appearance = PreferencesStore(this).appearance()
        val isDark = when (appearance.themeMode) {
            1 -> true
            2 -> false
            else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
        setTheme(if (isDark) R.style.Theme_Starroad_Xiaoxing_Dark else R.style.Theme_Starroad_Xiaoxing_Light)
    }

    private fun reload() {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                val pair = detailRepo.loadDetailWithRefunds(parentDetailId)
                parentDetail = pair?.first
                refunds = pair?.second.orEmpty()
            }
            rv.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                    val tv = TextView(parent.context).apply {
                        layoutParams = RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT)
                        setPadding(44, 36, 44, 36)
                        textSize = 15f
                    }
                    return object : RecyclerView.ViewHolder(tv) {}
                }
                override fun getItemCount(): Int = refunds.size
                override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                    val r = refunds[position]
                    (holder.itemView as TextView).text = "退款 ¥${Money.format(r.amountCents)}  ·  ${fmt.format(Date(r.timeMs))}  ${r.remark.orEmpty()}"
                    holder.itemView.setOnLongClickListener {
                        MaterialAlertDialogBuilder(this@XxRefundListActivity)
                            .setTitle("删除该笔退款？")
                            .setNegativeButton("取消", null)
                            .setPositiveButton("删除") { _, _ ->
                                lifecycleScope.launch {
                                    withContext(Dispatchers.IO) { detailRepo.softDeleteDetails(listOf(r.id)) }
                                    reload()
                                }
                            }
                            .show()
                        true
                    }
                }
            }
        }
    }

    private fun showAddRefundDialog() {
        val parent = parentDetail ?: return
        val input = EditText(this).apply {
            hint = "退款金额（元）"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("添加退款")
            .setView(input)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存") { _, _ ->
                val cents = Money.yuanStringToCents(input.text.toString())
                if (cents == null || cents <= 0L) {
                    Toast.makeText(this, "请输入有效金额", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        val form = DetailForm(
                            bookId = parent.bookId,
                            detailType = 1,
                            amountCents = cents,
                            currencyId = parent.currencyId,
                            timeMs = System.currentTimeMillis(),
                            accountId = parent.accountId,
                            remark = "退款",
                        )
                        detailRepo.saveDetail(form)
                    }
                    reload()
                }
            }
            .show()
    }

    companion object {
        private const val EXTRA_DETAIL_ID = "detail_id"
        private const val EXTRA_BOOK_ID = "book_id"

        fun start(context: Context, detailId: Long, bookId: Long) {
            context.startActivity(
                Intent(context, XxRefundListActivity::class.java).apply {
                    putExtra(EXTRA_DETAIL_ID, detailId)
                    putExtra(EXTRA_BOOK_ID, bookId)
                },
            )
        }
    }
}
