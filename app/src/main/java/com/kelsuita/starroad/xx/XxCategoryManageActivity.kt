package com.kelsuita.starroad.xx

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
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
import com.google.android.material.tabs.TabLayout
import com.kelsuita.starroad.R
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.repo.MasterDataRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Native Material 3 Category Manage Activity modeled after Xiaoxing's `TypeManageActivity`:
 * Expense/Income tabs, search bar, left big-category rail, right small-category list, add/edit/delete.
 */
class XxCategoryManageActivity : AppCompatActivity() {

    private lateinit var db: StarroadDatabase
    private lateinit var masterRepo: MasterDataRepository

    private var bookId: Long = 1L
    private var detailType: Int = 0
    private var selectedBigId: Long = 0L
    private var searchQuery: String = ""
    private var bigs: List<CategoryBigEntity> = emptyList()
    private var smalls: List<CategorySmallEntity> = emptyList()

    private lateinit var rvBig: RecyclerView
    private lateinit var rvSmall: RecyclerView

    override fun onCreate(savedInstanceState: Bundle?) {
        applyTheme()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        db = StarroadDatabase.getInstance(applicationContext)
        masterRepo = MasterDataRepository(db)
        bookId = intent.getLongExtra(EXTRA_BOOK_ID, 1L)
        detailType = intent.getIntExtra(EXTRA_DETAIL_TYPE, 0).coerceIn(0, 1)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val appBar = AppBarLayout(this).apply { fitsSystemWindows = true }
        val toolbar = MaterialToolbar(this).apply {
            title = "分类管理"
            setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material)
            setNavigationOnClickListener { finish() }
        }
        val tabs = TabLayout(this).apply {
            addTab(newTab().setText("支出分类"))
            addTab(newTab().setText("收入分类"))
            getTabAt(detailType)?.select()
            addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
                override fun onTabSelected(t: TabLayout.Tab) {
                    detailType = t.position.coerceIn(0, 1)
                    selectedBigId = 0L
                    refreshLists()
                }
                override fun onTabUnselected(t: TabLayout.Tab) = Unit
                override fun onTabReselected(t: TabLayout.Tab) = Unit
            })
        }
        appBar.addView(toolbar)
        appBar.addView(tabs)

        val searchInput = EditText(this).apply {
            hint = "搜索分类..."
            setPadding(40, 28, 40, 28)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    searchQuery = s?.toString()?.trim().orEmpty()
                    refreshLists()
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }

        val split = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        rvBig = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@XxCategoryManageActivity)
            layoutParams = LinearLayout.LayoutParams((resources.displayMetrics.density * 116).toInt(), LinearLayout.LayoutParams.MATCH_PARENT)
        }
        rvSmall = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@XxCategoryManageActivity)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        }
        split.addView(rvBig)
        split.addView(rvSmall)

        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(32, 16, 32, 24)
        }
        val btnAddBig = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "新建大类"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { showBigEditor(null) }
        }
        val btnAddSmall = MaterialButton(this).apply {
            text = "新建小类"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = 20 }
            setOnClickListener { showSmallEditor(null) }
        }
        bottomBar.addView(btnAddBig)
        bottomBar.addView(btnAddSmall)

        root.addView(appBar)
        root.addView(searchInput)
        root.addView(split)
        root.addView(bottomBar)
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
                bigs = db.categoryDao().getAllBig().filter { it.bookId == bookId && it.isDeleted == 0 }
                smalls = db.categoryDao().getAllSmall().filter { it.bookId == bookId && it.isDeleted == 0 }
            }
            refreshLists()
        }
    }

    private fun refreshLists() {
        val typedBigs = bigs.filter { it.detailType == detailType }
        if (typedBigs.none { it.id == selectedBigId }) {
            selectedBigId = typedBigs.firstOrNull()?.id ?: 0L
        }
        val q = searchQuery.lowercase()
        val typedSmalls = if (q.isEmpty()) {
            smalls.filter { it.detailType == detailType && it.bigTypeId == selectedBigId }
        } else {
            smalls.filter { it.detailType == detailType && it.name.lowercase().contains(q) }
        }

        rvBig.adapter = TextListAdapter(
            items = typedBigs.map { it.name },
            selectedIndex = typedBigs.indexOfFirst { it.id == selectedBigId },
            onClick = { idx ->
                val b = typedBigs[idx]
                if (b.id == selectedBigId) showBigEditor(b) else {
                    selectedBigId = b.id
                    refreshLists()
                }
            },
        )
        rvSmall.adapter = TextListAdapter(
            items = typedSmalls.map { it.name },
            selectedIndex = -1,
            onClick = { idx -> showSmallEditor(typedSmalls[idx]) },
        )
    }

    private fun showBigEditor(existing: CategoryBigEntity?) {
        val input = EditText(this).apply {
            hint = "大类名称"
            if (existing != null) setText(existing.name)
        }
        val builder = MaterialAlertDialogBuilder(this)
            .setTitle(if (existing == null) "新建大类" else "编辑大类")
            .setView(input)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isEmpty()) return@setPositiveButton
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        val entity = existing?.copy(name = name)
                            ?: CategoryBigEntity(bookId = bookId, name = name, detailType = detailType)
                        masterRepo.saveBigCategory(entity)
                    }
                    reload()
                }
            }
        if (existing != null) {
            builder.setNeutralButton("删除") { _, _ ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { masterRepo.softDeleteBigCategory(existing.id) }
                    reload()
                }
            }
        }
        builder.show()
    }

    private fun showSmallEditor(existing: CategorySmallEntity?) {
        val targetBigId = existing?.bigTypeId ?: selectedBigId
        if (targetBigId <= 0L) {
            Toast.makeText(this, "请先新建或选择一个大类", Toast.LENGTH_SHORT).show()
            return
        }
        val input = EditText(this).apply {
            hint = "小类名称"
            if (existing != null) setText(existing.name)
        }
        val builder = MaterialAlertDialogBuilder(this)
            .setTitle(if (existing == null) "新建小类" else "编辑小类")
            .setView(input)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isEmpty()) return@setPositiveButton
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        val entity = existing?.copy(name = name)
                            ?: CategorySmallEntity(
                                bookId = bookId,
                                bigTypeId = targetBigId,
                                name = name,
                                detailType = detailType,
                            )
                        masterRepo.saveSmallCategory(entity)
                    }
                    reload()
                }
            }
        if (existing != null) {
            builder.setNeutralButton("删除") { _, _ ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { masterRepo.softDeleteSmallCategory(existing.id) }
                    reload()
                }
            }
        }
        builder.show()
    }

    private class TextListAdapter(
        private val items: List<String>,
        private val selectedIndex: Int,
        private val onClick: (Int) -> Unit,
    ) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val tv = TextView(parent.context).apply {
                layoutParams = RecyclerView.LayoutParams(RecyclerView.LayoutParams.MATCH_PARENT, RecyclerView.LayoutParams.WRAP_CONTENT)
                setPadding(36, 36, 36, 36)
                textSize = 15f
            }
            return object : RecyclerView.ViewHolder(tv) {}
        }
        override fun getItemCount(): Int = items.size
        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val tv = holder.itemView as TextView
            tv.text = items[position]
            val sel = position == selectedIndex
            tv.setTypeface(null, if (sel) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
            tv.alpha = if (selectedIndex < 0 || sel) 1f else 0.7f
            tv.setOnClickListener { onClick(position) }
        }
    }

    companion object {
        private const val EXTRA_DETAIL_TYPE = "detail_type"
        private const val EXTRA_BOOK_ID = "book_id"

        fun start(context: Context, detailType: Int = 0, bookId: Long = 1L) {
            context.startActivity(
                Intent(context, XxCategoryManageActivity::class.java).apply {
                    putExtra(EXTRA_DETAIL_TYPE, detailType)
                    putExtra(EXTRA_BOOK_ID, bookId)
                },
            )
        }
    }
}
