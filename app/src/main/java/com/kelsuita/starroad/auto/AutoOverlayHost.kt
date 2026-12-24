package com.kelsuita.starroad.auto

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.tabs.TabLayout
import com.kelsuita.starroad.R
import com.kelsuita.starroad.auto.vector.CategoryVectorEngine
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CategoryVectorEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.repo.SaveDetailResult
import com.kelsuita.starroad.domain.DetailForm
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class AutoConfirmPayload(
    val bookId: Long,
    val detailType: Int,
    val amountCents: Long,
    val timeMs: Long,
    val bigId: Long,
    val smallId: Long,
    val accountId: Long,
    val account2Id: Long,
    val remark: String,
    val ruleName: String,
)

/**
 * Native XML View floating bottom sheet modeled directly after Xiaoxing's `AutoWidget`
 * (`xx_auto_widget_layout.xml`), powered by Starroad's Room database and Tally's A11y/BGE engine.
 */
internal class AutoOverlayHost(private val serviceContext: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeRoot: FrameLayout? = null
    private var activeScope: CoroutineScope? = null

    @Volatile
    var isShowing: Boolean = false
        private set

    fun show(payload: AutoConfirmPayload, onDismissed: () -> Unit) {
        mainHandler.post {
            if (isShowing) return@post
            try {
                val wm = serviceContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val prefs = PreferencesStore(serviceContext)
                val appearance = prefs.appearance()
                val isDark = when (appearance.themeMode) {
                    1 -> true
                    2 -> false
                    else -> (serviceContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                        Configuration.UI_MODE_NIGHT_YES
                }
                val themeRes = if (isDark) R.style.Theme_Starroad_Xiaoxing_Dark else R.style.Theme_Starroad_Xiaoxing_Light
                val themedCtx = ContextThemeWrapper(serviceContext, themeRes)
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

                val cardView = LayoutInflater.from(themedCtx).inflate(R.layout.xx_auto_widget_layout, null)
                val layoutCreate = cardView.findViewById<View>(R.id.layout_create)
                val layoutPicker = cardView.findViewById<View>(R.id.layout_picker)
                val btnLayout = cardView.findViewById<View>(R.id.btn_layout)

                fun isPickerOpen(): Boolean = layoutPicker.visibility == View.VISIBLE
                fun closePicker() {
                    layoutPicker.visibility = View.GONE
                    layoutCreate.visibility = View.VISIBLE
                    btnLayout.visibility = View.VISIBLE
                }

                val root = object : FrameLayout(themedCtx) {
                    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                            if (isPickerOpen()) closePicker() else dismiss(onDismissed)
                            return true
                        }
                        return super.dispatchKeyEvent(event)
                    }
                }.apply {
                    setBackgroundColor(Color.argb(100, 0, 0, 0))
                    setOnClickListener { dismiss(onDismissed) }
                    addView(
                        cardView,
                        FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.WRAP_CONTENT,
                            Gravity.BOTTOM,
                        ),
                    )
                }

                ViewCompat.setOnApplyWindowInsetsListener(cardView) { v, insets ->
                    val sysBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.ime()).bottom
                    v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, sysBottom)
                    insets
                }

                bindForm(
                    themedCtx = themedCtx,
                    cardView = cardView,
                    payload = payload,
                    scope = scope,
                    onCancel = { dismiss(onDismissed) },
                    onSaved = { msg ->
                        Toast.makeText(serviceContext, msg, Toast.LENGTH_SHORT).show()
                        dismiss(onDismissed)
                    },
                )

                val windowType = if (AutoTrackConfig.isOverlayPermissionGranted(serviceContext)) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                }

                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    windowType,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_DIM_BEHIND,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    dimAmount = 0.45f
                    @Suppress("DEPRECATION")
                    softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                }

                wm.addView(root, params)
                activeRoot = root
                activeScope = scope
                isShowing = true
                AutoTrackLogManager.log(
                    serviceContext,
                    "Overlay",
                    "已弹出小星原版记账悬浮窗 (${if (windowType == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY) "APPLICATION_OVERLAY" else "ACCESSIBILITY_OVERLAY"})",
                )
            } catch (t: Throwable) {
                AutoTrackLogManager.log(serviceContext, "Overlay", "悬浮窗弹出失败: ${t.message}", "ERROR")
                isShowing = false
                onDismissed()
            }
        }
    }

    private fun bindForm(
        themedCtx: Context,
        cardView: View,
        payload: AutoConfirmPayload,
        scope: CoroutineScope,
        onCancel: () -> Unit,
        onSaved: (String) -> Unit,
    ) {
        val db = StarroadDatabase.getInstance(serviceContext)
        val dateFmt = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)

        val tvBook = cardView.findViewById<TextView>(R.id.tv_book)
        val tvTip = cardView.findViewById<TextView>(R.id.tv_tip)
        val tab = cardView.findViewById<TabLayout>(R.id.tab)
        val layoutType = cardView.findViewById<View>(R.id.layout_type)
        val tvType = cardView.findViewById<TextView>(R.id.tv_type)
        val etAmount = cardView.findViewById<EditText>(R.id.tv_amount)
        val rvQuick = cardView.findViewById<RecyclerView>(R.id.rv_list)
        val layoutAccount = cardView.findViewById<View>(R.id.layout_account)
        val tvAccountTitle = cardView.findViewById<TextView>(R.id.tv_account_title)
        val tvAccount = cardView.findViewById<TextView>(R.id.tv_account)
        val imgTransfer = cardView.findViewById<View>(R.id.img_transfer)
        val layoutAccount2 = cardView.findViewById<View>(R.id.layout_account2)
        val tvAccount2 = cardView.findViewById<TextView>(R.id.tv_account2)
        val etRemark = cardView.findViewById<EditText>(R.id.et_remark)
        val chipDate = cardView.findViewById<Chip>(R.id.chip_date)
        val chipMember = cardView.findViewById<Chip>(R.id.chip_member)
        val chipTag = cardView.findViewById<Chip>(R.id.chip_tag)
        val chipShop = cardView.findViewById<Chip>(R.id.chip_shop)
        val chipBx = cardView.findViewById<Chip>(R.id.chip_bx)
        val chipNotInclude = cardView.findViewById<Chip>(R.id.chip_not_include)
        val btnCancel = cardView.findViewById<MaterialButton>(R.id.btn_cancel)
        val btnSave = cardView.findViewById<MaterialButton>(R.id.btn_save)

        val layoutCreate = cardView.findViewById<View>(R.id.layout_create)
        val layoutPicker = cardView.findViewById<View>(R.id.layout_picker)
        val btnLayout = cardView.findViewById<View>(R.id.btn_layout)
        val btnPickerBack = cardView.findViewById<MaterialButton>(R.id.btn_picker_back)
        val tvPickerTitle = cardView.findViewById<TextView>(R.id.tv_picker_title)
        val rvPicker = cardView.findViewById<RecyclerView>(R.id.rv_picker)

        var bookId = payload.bookId
        var detailType = payload.detailType.coerceIn(0, 3)
        var selectedBigId = payload.bigId
        var selectedSmallId = payload.smallId
        var selectedAccountId = payload.accountId
        var selectedAccount2Id = payload.account2Id
        var selectedMemberId = 0L
        var selectedTagId = 0L
        var selectedShopId = 0L
        var timeMs = payload.timeMs
        var bx = 0
        var isNotInclude = false
        var userChangedCategory = false

        var books: List<BookEntity> = emptyList()
        var accounts: List<AccountEntity> = emptyList()
        var bigs: List<CategoryBigEntity> = emptyList()
        var smalls: List<CategorySmallEntity> = emptyList()
        var members: List<MemberEntity> = emptyList()
        var tags: List<TagEntity> = emptyList()
        var shops: List<ShopEntity> = emptyList()

        tvTip.text = payload.ruleName
        etAmount.setText(String.format(Locale.US, "%.2f", payload.amountCents / 100.0))
        etRemark.setText(payload.remark)
        rvQuick.layoutManager = GridLayoutManager(themedCtx, 4)
        rvPicker.layoutManager = LinearLayoutManager(themedCtx)

        fun showPicker(title: String, items: List<Pair<String, () -> Unit>>) {
            tvPickerTitle.text = title
            rvPicker.adapter = SimpleOptionAdapter(items) {
                layoutPicker.visibility = View.GONE
                layoutCreate.visibility = View.VISIBLE
                btnLayout.visibility = View.VISIBLE
            }
            layoutCreate.visibility = View.GONE
            btnLayout.visibility = View.GONE
            layoutPicker.visibility = View.VISIBLE
        }

        btnPickerBack.setOnClickListener {
            layoutPicker.visibility = View.GONE
            layoutCreate.visibility = View.VISIBLE
            btnLayout.visibility = View.VISIBLE
        }

        fun refreshUi() {
            val curBook = books.firstOrNull { it.id == bookId } ?: books.firstOrNull()
            tvBook.text = curBook?.name ?: themedCtx.getString(R.string.app_name)

            val typedSmalls = smalls.filter { it.detailType == detailType }
            val typedBigs = bigs.filter { it.detailType == detailType }
            val curSmall = typedSmalls.firstOrNull { it.id == selectedSmallId } ?: typedSmalls.firstOrNull()
            val curBig = typedBigs.firstOrNull { it.id == (curSmall?.bigTypeId ?: selectedBigId) } ?: typedBigs.firstOrNull()

            if (detailType in 0..1) {
                layoutType.visibility = View.VISIBLE
                tvType.text = curSmall?.name ?: curBig?.name ?: "选择分类"
                rvQuick.visibility = View.VISIBLE
                rvQuick.adapter = QuickCatAdapter(typedSmalls.take(12), curSmall?.id ?: 0L) { sm ->
                    selectedSmallId = sm.id
                    selectedBigId = sm.bigTypeId
                    userChangedCategory = true
                    refreshUi()
                }
            } else {
                layoutType.visibility = View.VISIBLE
                tvType.text = if (detailType == 2) "转账" else "借贷"
                rvQuick.visibility = View.GONE
            }

            val acc1 = accounts.firstOrNull { it.id == selectedAccountId } ?: accounts.firstOrNull()
            val acc2 = accounts.firstOrNull { it.id == selectedAccount2Id }
            tvAccountTitle.text = if (detailType in 2..3) "转出" else "账户"
            tvAccount.text = acc1?.name ?: "选择账户"
            if (detailType in 2..3) {
                imgTransfer.visibility = View.VISIBLE
                layoutAccount2.visibility = View.VISIBLE
                tvAccount2.text = acc2?.name ?: "转入账户"
            } else {
                imgTransfer.visibility = View.GONE
                layoutAccount2.visibility = View.GONE
            }

            chipDate.text = dateFmt.format(Date(timeMs))
            val curMember = members.firstOrNull { it.id == selectedMemberId }
            chipMember.text = curMember?.name ?: "成员"
            chipMember.isChecked = curMember != null

            val curTag = tags.firstOrNull { it.id == selectedTagId }
            chipTag.text = curTag?.name ?: "标签"
            chipTag.isChecked = curTag != null

            val curShop = shops.firstOrNull { it.id == selectedShopId }
            chipShop.text = curShop?.name ?: "商家"
            chipShop.isChecked = curShop != null

            chipBx.visibility = if (detailType == 0) View.VISIBLE else View.GONE
            chipBx.isChecked = bx == 1
            chipBx.text = if (bx == 1) "待报销" else "报销"
            chipNotInclude.isChecked = isNotInclude
        }

        tab.getTabAt(detailType)?.select()
        tab.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(t: TabLayout.Tab) {
                detailType = t.position.coerceIn(0, 3)
                refreshUi()
            }
            override fun onTabUnselected(t: TabLayout.Tab) = Unit
            override fun onTabReselected(t: TabLayout.Tab) = Unit
        })

        tvBook.setOnClickListener {
            showPicker("选择账本", books.map { b -> b.name to {
                bookId = b.id
                scope.launch {
                    withContext(Dispatchers.IO) {
                        bigs = db.categoryDao().getAllBig().filter { it.bookId == bookId && it.isDeleted == 0 }
                        smalls = db.categoryDao().getAllSmall().filter { it.bookId == bookId && it.isDeleted == 0 }
                        members = db.memberDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
                        tags = db.tagDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
                        shops = db.shopDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
                    }
                    refreshUi()
                }
            } })
        }

        layoutType.setOnClickListener {
            if (detailType !in 0..1) return@setOnClickListener
            val bigMap = bigs.associateBy { it.id }
            val typed = smalls.filter { it.detailType == detailType }
            showPicker("选择分类", typed.map { sm ->
                val label = listOfNotNull(bigMap[sm.bigTypeId]?.name, sm.name).joinToString(" · ")
                label to {
                    selectedSmallId = sm.id
                    selectedBigId = sm.bigTypeId
                    userChangedCategory = true
                    refreshUi()
                }
            })
        }

        layoutAccount.setOnClickListener {
            showPicker(if (detailType in 2..3) "选择转出账户" else "选择账户", accounts.map { acc ->
                acc.name to {
                    selectedAccountId = acc.id
                    refreshUi()
                }
            })
        }

        layoutAccount2.setOnClickListener {
            showPicker("选择转入账户", accounts.map { acc ->
                acc.name to {
                    selectedAccount2Id = acc.id
                    refreshUi()
                }
            })
        }

        imgTransfer.setOnClickListener {
            val tmp = selectedAccountId
            selectedAccountId = selectedAccount2Id
            selectedAccount2Id = tmp
            refreshUi()
        }

        chipDate.setOnClickListener {
            val nowMs = System.currentTimeMillis()
            val yestMs = nowMs - 86_400_000L
            showPicker("选择时间", listOf(
                "账单识别时间 (${dateFmt.format(Date(payload.timeMs))})" to { timeMs = payload.timeMs; refreshUi() },
                "现在 (${dateFmt.format(Date(nowMs))})" to { timeMs = nowMs; refreshUi() },
                "昨天 (${dateFmt.format(Date(yestMs))})" to { timeMs = yestMs; refreshUi() },
            ))
        }

        chipMember.setOnClickListener {
            val opts = buildList {
                add("不选成员" to { selectedMemberId = 0L; refreshUi() })
                members.forEach { m -> add(m.name to { selectedMemberId = m.id; refreshUi() }) }
            }
            showPicker("选择成员", opts)
        }

        chipTag.setOnClickListener {
            val opts = buildList {
                add("不选标签" to { selectedTagId = 0L; refreshUi() })
                tags.forEach { t -> add(t.name to { selectedTagId = t.id; refreshUi() }) }
            }
            showPicker("选择标签", opts)
        }

        chipShop.setOnClickListener {
            val opts = buildList {
                add("不选商家" to { selectedShopId = 0L; refreshUi() })
                shops.forEach { s -> add(s.name to { selectedShopId = s.id; refreshUi() }) }
            }
            showPicker("选择商家", opts)
        }

        chipBx.setOnClickListener {
            bx = if (bx == 1) 0 else 1
            refreshUi()
        }

        chipNotInclude.setOnClickListener {
            isNotInclude = !isNotInclude
            refreshUi()
        }

        btnCancel.setOnClickListener { onCancel() }

        btnSave.setOnClickListener {
            val yuan = etAmount.text?.toString()?.replace(",", "")?.trim()?.toDoubleOrNull() ?: 0.0
            val cents = (yuan * 100.0).roundToLong()
            if (cents <= 0L) {
                Toast.makeText(serviceContext, "请输入有效金额", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val typedSmalls = smalls.filter { it.detailType == detailType }
            val typedBigs = bigs.filter { it.detailType == detailType }
            val curSmall = typedSmalls.firstOrNull { it.id == selectedSmallId } ?: typedSmalls.firstOrNull()
            val curBig = typedBigs.firstOrNull { it.id == (curSmall?.bigTypeId ?: selectedBigId) } ?: typedBigs.firstOrNull()
            val acc1 = accounts.firstOrNull { it.id == selectedAccountId } ?: accounts.firstOrNull()
            val acc2 = accounts.firstOrNull { it.id == selectedAccount2Id }
            val remarkText = etRemark.text?.toString()?.trim().orEmpty()

            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    val book = db.bookDao().getById(bookId)
                    val form = DetailForm(
                        bookId = bookId,
                        detailType = detailType,
                        source = 1,
                        amountCents = cents,
                        currencyId = book?.currencyId ?: 0,
                        timeMs = timeMs,
                        bigTypeId = if (detailType in 0..1) (curBig?.id ?: 0L) else 0L,
                        smallTypeId = if (detailType in 0..1) (curSmall?.id ?: 0L) else 0L,
                        smallTypeDetailType = detailType,
                        accountId = acc1?.id ?: 0L,
                        account2Id = if (detailType in 2..3) (acc2?.id ?: 0L) else 0L,
                        tagId = selectedTagId,
                        shopId = selectedShopId,
                        memberId = selectedMemberId,
                        bx = if (detailType == 0) bx else 0,
                        isNotInclude = isNotInclude,
                        remark = remarkText,
                    )
                    val res = DetailRepository(db).saveDetail(form)
                    if (res is SaveDetailResult.Success && detailType in 0..1 && curBig != null) {
                        CategoryVectorEngine.learnSample(
                            context = serviceContext,
                            database = db,
                            rawText = remarkText,
                            detailType = detailType,
                            bigName = curBig.name,
                            smallName = curSmall?.name.orEmpty(),
                            source = if (userChangedCategory) {
                                CategoryVectorEntity.SOURCE_A11Y_STRONG
                            } else {
                                CategoryVectorEntity.SOURCE_A11Y_WEAK
                            },
                            detailId = res.primaryId,
                        )
                    }
                    res is SaveDetailResult.Success
                }
                if (saved) onSaved("已保存")
            }
        }

        // Load DB data asynchronously and populate UI
        scope.launch {
            withContext(Dispatchers.IO) {
                books = db.bookDao().getActive()
                accounts = db.accountDao().getActiveAccounts()
                bigs = db.categoryDao().getAllBig().filter { it.bookId == bookId && it.isDeleted == 0 }
                smalls = db.categoryDao().getAllSmall().filter { it.bookId == bookId && it.isDeleted == 0 }
                members = db.memberDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
                tags = db.tagDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
                shops = db.shopDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
                selectedMemberId = members.firstOrNull { it.isDefault != 0 }?.id ?: 0L
            }
            refreshUi()
        }
    }

    fun dismiss(onDismissed: (() -> Unit)? = null) {
        mainHandler.post {
            val view = activeRoot
            val scope = activeScope
            activeRoot = null
            activeScope = null
            isShowing = false
            scope?.cancel()
            if (view != null) {
                runCatching {
                    val wm = serviceContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                    wm.removeViewImmediate(view)
                }
            }
            onDismissed?.invoke()
        }
    }

    private class QuickCatAdapter(
        private val items: List<CategorySmallEntity>,
        private val selectedId: Long,
        private val onClick: (CategorySmallEntity) -> Unit,
    ) : RecyclerView.Adapter<QuickCatAdapter.VH>() {
        class VH(val tv: TextView) : RecyclerView.ViewHolder(tv)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val tv = LayoutInflater.from(parent.context)
                .inflate(R.layout.xx_item_quick_category, parent, false) as TextView
            return VH(tv)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.tv.text = item.name
            holder.tv.alpha = if (item.id == selectedId) 1.0f else 0.72f
            holder.tv.setTypeface(null, if (item.id == selectedId) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
            holder.tv.setOnClickListener { onClick(item) }
        }
    }

    private class SimpleOptionAdapter(
        private val items: List<Pair<String, () -> Unit>>,
        private val onPicked: () -> Unit,
    ) : RecyclerView.Adapter<SimpleOptionAdapter.VH>() {
        class VH(val tv: TextView) : RecyclerView.ViewHolder(tv)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val tv = TextView(parent.context).apply {
                layoutParams = RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
                setPadding(24, 32, 24, 32)
                textSize = 15f
            }
            return VH(tv)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val (label, action) = items[position]
            holder.tv.text = label
            holder.tv.setOnClickListener {
                action()
                onPicked()
            }
        }
    }
}
