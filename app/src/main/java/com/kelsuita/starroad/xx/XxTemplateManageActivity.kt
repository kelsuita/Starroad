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
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.db.TemplateEntity
import com.kelsuita.starroad.data.repo.TemplateRepository
import com.kelsuita.starroad.domain.Money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Native Material 3 Template Manage Activity modeled after Xiaoxing's template list.
 */
class XxTemplateManageActivity : AppCompatActivity() {

    private lateinit var db: StarroadDatabase
    private lateinit var templateRepo: TemplateRepository
    private var bookId: Long = 1L
    private var templates: List<TemplateEntity> = emptyList()
    private lateinit var rv: RecyclerView

    override fun onCreate(savedInstanceState: Bundle?) {
        applyTheme()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        db = StarroadDatabase.getInstance(applicationContext)
        templateRepo = TemplateRepository(db)
        bookId = intent.getLongExtra(EXTRA_BOOK_ID, 1L)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val appBar = AppBarLayout(this).apply { fitsSystemWindows = true }
        val toolbar = MaterialToolbar(this).apply {
            title = "记账模板"
            setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material)
            setNavigationOnClickListener { finish() }
        }
        appBar.addView(toolbar)

        rv = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@XxTemplateManageActivity)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        val btnAdd = MaterialButton(this).apply {
            text = "新建模板"
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                setMargins(32, 16, 32, 24)
            }
            setOnClickListener { showTemplateEditor(null) }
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
                templates = db.templateDao().getAll().filter { it.bookId == bookId }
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
                override fun getItemCount(): Int = templates.size
                override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                    val tpl = templates[position]
                    val typeLabel = when (tpl.detailType) {
                        1 -> "收入"
                        2 -> "转账"
                        3 -> "借贷"
                        else -> "支出"
                    }
                    (holder.itemView as TextView).text = "${tpl.name}  ·  $typeLabel  ¥${Money.format(tpl.amountCents)}"
                    holder.itemView.setOnClickListener {
                        XxDetailCreateActivity.start(this@XxTemplateManageActivity, bookId = bookId, templateId = tpl.id)
                    }
                    holder.itemView.setOnLongClickListener {
                        showTemplateEditor(tpl)
                        true
                    }
                }
            }
        }
    }

    private fun showTemplateEditor(existing: TemplateEntity?) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val etName = EditText(this).apply {
            hint = "模板名称"
            if (existing != null) setText(existing.name)
        }
        val etAmount = EditText(this).apply {
            hint = "默认金额（可选）"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            if (existing != null && existing.amountCents > 0L) {
                setText(String.format(java.util.Locale.US, "%.2f", existing.amountCents / 100.0))
            }
        }
        box.addView(etName)
        box.addView(etAmount)

        val builder = MaterialAlertDialogBuilder(this)
            .setTitle(if (existing == null) "新建模板" else "编辑模板")
            .setView(box)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存") { _, _ ->
                val name = etName.text.toString().trim()
                if (name.isEmpty()) {
                    Toast.makeText(this, "请输入模板名称", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val cents = Money.yuanStringToCents(etAmount.text.toString()) ?: 0L
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        val entity = existing?.copy(name = name, amountCents = cents)
                            ?: TemplateEntity(bookId = bookId, name = name, detailType = 0, amountCents = cents)
                        templateRepo.saveTemplate(entity)
                    }
                    reload()
                }
            }
        if (existing != null) {
            builder.setNeutralButton("删除") { _, _ ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { templateRepo.deleteTemplate(existing.id) }
                    reload()
                }
            }
        }
        builder.show()
    }

    companion object {
        private const val EXTRA_BOOK_ID = "book_id"

        fun start(context: Context, bookId: Long = 1L) {
            context.startActivity(
                Intent(context, XxTemplateManageActivity::class.java).apply {
                    putExtra(EXTRA_BOOK_ID, bookId)
                },
            )
        }
    }
}
