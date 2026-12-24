package com.kelsuita.starroad.xx

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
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
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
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
import com.kelsuita.starroad.data.db.TemplateEntity
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.repo.SaveDetailResult
import com.kelsuita.starroad.data.repo.TemplateRepository
import com.kelsuita.starroad.domain.AccountAllocation
import com.kelsuita.starroad.domain.CalculatorEngine
import com.kelsuita.starroad.domain.CalculatorState
import com.kelsuita.starroad.domain.DetailForm
import com.kelsuita.starroad.domain.Money
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Native XML View DetailCreateActivity modeled directly after Xiaoxing's
 * `detail_create_activity.xml` + `detail_create_fragment.xml` + `widget_keyboard.xml`,
 * backed by Starroad's Room database.
 */
class XxDetailCreateActivity : AppCompatActivity() {

    private lateinit var db: StarroadDatabase
    private lateinit var detailRepo: DetailRepository
    private lateinit var templateRepo: TemplateRepository

    private var editDetailId: Long = 0L
    private var bookId: Long = 1L
    private var detailType: Int = 0
    private var calcState: CalculatorState = CalculatorState("0")
    private var selectedBigId: Long = 0L
    private var selectedSmallId: Long = 0L
    private var selectedAccountId: Long = 0L
    private var selectedAccount2Id: Long = 0L
    private var multiAccounts: List<AccountAllocation> = emptyList()
    private var selectedMemberId: Long = 0L
    private var selectedTagId: Long = 0L
    private var selectedShopId: Long = 0L
    private var timeMs: Long = System.currentTimeMillis()
    private var preferentialCents: Long = 0L
    private var bx: Int = 0
    private var isPre: Boolean = false
    private var isNotInclude: Boolean = false

    private var books: List<BookEntity> = emptyList()
    private var accounts: List<AccountEntity> = emptyList()
    private var bigs: List<CategoryBigEntity> = emptyList()
    private var smalls: List<CategorySmallEntity> = emptyList()
    private var members: List<MemberEntity> = emptyList()
    private var tags: List<TagEntity> = emptyList()
    private var shops: List<ShopEntity> = emptyList()
    private var templates: List<TemplateEntity> = emptyList()

    private lateinit var tvBookTitle: TextView
    private lateinit var tabs: TabLayout
    private lateinit var tvTypeName: TextView
    private lateinit var tvAmount: TextView
    private lateinit var rvQuick: RecyclerView
    private lateinit var layoutAccount: View
    private lateinit var tvAccountTitle: TextView
    private lateinit var tvAccount: TextView
    private lateinit var layoutAccount2: View
    private lateinit var tvAccountFrom: TextView
    private lateinit var tvAccountTo: TextView
    private lateinit var etRemark: EditText
    private lateinit var chipDate: Chip
    private lateinit var chipMember: Chip
    private lateinit var chipTag: Chip
    private lateinit var chipShop: Chip
    private lateinit var chipDiscount: Chip
    private lateinit var chipBx: Chip
    private lateinit var chipNotInclude: Chip
    private lateinit var chipRefund: Chip
    private lateinit var chipTemplate: Chip
    private lateinit var keyboardRoot: View
    private lateinit var layoutEditBar: View

    private val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)

    override fun onCreate(savedInstanceState: Bundle?) {
        applyXiaoxingTheme()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.xx_detail_create_activity)

        db = StarroadDatabase.getInstance(applicationContext)
        detailRepo = DetailRepository(db)
        templateRepo = TemplateRepository(db)

        editDetailId = intent.getLongExtra(EXTRA_EDIT_ID, 0L)
        bookId = intent.getLongExtra(EXTRA_BOOK_ID, 1L)
        detailType = intent.getIntExtra(EXTRA_DETAIL_TYPE, 0).coerceIn(0, 3)
        timeMs = intent.getLongExtra(EXTRA_DATE_MS, System.currentTimeMillis())
        bx = if (intent.getBooleanExtra(EXTRA_BX, false)) 1 else 0
        isPre = intent.getBooleanExtra(EXTRA_IS_PRE, false)
        val initTemplateId = intent.getLongExtra(EXTRA_TEMPLATE_ID, 0L)

        bindViews()
        setupInsetsAndIme()
        setupKeyboard()
        setupListeners()
        loadInitialData(initTemplateId)
    }

    private fun applyXiaoxingTheme() {
        val appearance = PreferencesStore(this).appearance()
        val isDark = when (appearance.themeMode) {
            1 -> true
            2 -> false
            else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
        setTheme(if (isDark) R.style.Theme_Starroad_Xiaoxing_Dark else R.style.Theme_Starroad_Xiaoxing_Light)
    }

    private fun bindViews() {
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        tvBookTitle = findViewById(R.id.tv_book_title)
        tabs = findViewById(R.id.tabs)
        tvTypeName = findViewById(R.id.tv_type_name)
        tvAmount = findViewById(R.id.tv_amount)
        rvQuick = findViewById(R.id.rv_quick_categories)
        layoutAccount = findViewById(R.id.layout_account)
        tvAccountTitle = findViewById(R.id.tv_account_title)
        tvAccount = findViewById(R.id.tv_account)
        layoutAccount2 = findViewById(R.id.layout_account2)
        tvAccountFrom = findViewById(R.id.tv_account_from)
        tvAccountTo = findViewById(R.id.tv_account_to)
        etRemark = findViewById(R.id.et_remark)
        chipDate = findViewById(R.id.chip_date)
        chipMember = findViewById(R.id.chip_member)
        chipTag = findViewById(R.id.chip_tag)
        chipShop = findViewById(R.id.chip_shop)
        chipDiscount = findViewById(R.id.chip_discount)
        chipBx = findViewById(R.id.chip_bx)
        chipNotInclude = findViewById(R.id.chip_not_include)
        chipRefund = findViewById(R.id.chip_refund)
        chipTemplate = findViewById(R.id.chip_template)
        keyboardRoot = findViewById(R.id.keyboard)
        layoutEditBar = findViewById(R.id.layout_edit_bar)

        rvQuick.layoutManager = GridLayoutManager(this, 4)
        tabs.getTabAt(detailType)?.select()
        if (editDetailId > 0L) {
            layoutEditBar.visibility = View.VISIBLE
            chipRefund.visibility = View.VISIBLE
        }
    }

    private fun setupInsetsAndIme() {
        val root = findViewById<View>(R.id.root_layout)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val navBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            val imeBottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            keyboardRoot.visibility = if (imeVisible) View.GONE else View.VISIBLE
            v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, maxOf(navBottom, imeBottom))
            insets
        }
    }

    private fun setupKeyboard() {
        val digitMap = mapOf(
            R.id.btn_1 to '1', R.id.btn_2 to '2', R.id.btn_3 to '3',
            R.id.btn_4 to '4', R.id.btn_5 to '5', R.id.btn_6 to '6',
            R.id.btn_7 to '7', R.id.btn_8 to '8', R.id.btn_9 to '9',
            R.id.btn_zero to '0', R.id.btn_decimal to '.',
        )
        digitMap.forEach { (id, ch) ->
            findViewById<View>(id).setOnClickListener {
                calcState = if (ch == '.') CalculatorEngine.inputDecimal(calcState) else CalculatorEngine.inputDigit(calcState, ch)
                updateAmountDisplay()
            }
        }
        val opRow = findViewById<View>(R.id.keyboard_layout_calculate)
        findViewById<View>(R.id.btn_calculate).setOnClickListener {
            opRow.visibility = if (opRow.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        findViewById<View>(R.id.btn_op_add).setOnClickListener { calcState = CalculatorEngine.inputOperator(calcState, '+'); updateAmountDisplay() }
        findViewById<View>(R.id.btn_op_sub).setOnClickListener { calcState = CalculatorEngine.inputOperator(calcState, '-'); updateAmountDisplay() }
        findViewById<View>(R.id.btn_op_mul).setOnClickListener { calcState = CalculatorEngine.inputOperator(calcState, '×'); updateAmountDisplay() }
        findViewById<View>(R.id.btn_op_div).setOnClickListener { calcState = CalculatorEngine.inputOperator(calcState, '÷'); updateAmountDisplay() }

        val btnClear = findViewById<View>(R.id.keyboard_btn_clear)
        btnClear.setOnClickListener { calcState = CalculatorEngine.backspace(calcState); updateAmountDisplay() }
        btnClear.setOnLongClickListener { calcState = CalculatorState("0"); updateAmountDisplay(); true }

        findViewById<View>(R.id.keyboard_btn_save).setOnClickListener { doSave(recreate = false) }
        findViewById<View>(R.id.keyboard_btn_save_and_recreate).setOnClickListener { doSave(recreate = true) }

        findViewById<View>(R.id.btn_save_edit).setOnClickListener { doSave(recreate = false) }
        findViewById<View>(R.id.btn_copy).setOnClickListener {
            editDetailId = 0L
            layoutEditBar.visibility = View.GONE
            chipRefund.visibility = View.GONE
            Toast.makeText(this, "已切换为复制新建，点保存即可入账", Toast.LENGTH_SHORT).show()
        }
        findViewById<View>(R.id.btn_delete).setOnClickListener {
            if (editDetailId <= 0L) return@setOnClickListener
            MaterialAlertDialogBuilder(this)
                .setTitle("删除该笔明细？")
                .setMessage("删除后可在回收站中恢复。")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除") { _, _ ->
                    lifecycleScope.launch {
                        withContext(Dispatchers.IO) { detailRepo.softDeleteDetails(listOf(editDetailId)) }
                        Toast.makeText(this@XxDetailCreateActivity, "已删除", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                }
                .show()
        }
    }

    private fun setupListeners() {
        tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(t: TabLayout.Tab) {
                detailType = t.position.coerceIn(0, 3)
                refreshUi()
            }
            override fun onTabUnselected(t: TabLayout.Tab) = Unit
            override fun onTabReselected(t: TabLayout.Tab) = Unit
        })

        tvBookTitle.setOnClickListener {
            showSimpleSheet("选择账本", books.map { b -> b.name to {
                bookId = b.id
                loadBookScopedData()
            } })
        }

        findViewById<View>(R.id.layout_type).setOnClickListener {
            if (detailType !in 0..1) return@setOnClickListener
            showCategorySheet()
        }

        layoutAccount.setOnClickListener { showAccountSheet(pickingSecond = false) }
        findViewById<View>(R.id.layout_account_from).setOnClickListener { showAccountSheet(pickingSecond = false) }
        findViewById<View>(R.id.layout_account_to).setOnClickListener { showAccountSheet(pickingSecond = true) }
        findViewById<View>(R.id.img_transfer).setOnClickListener {
            val tmp = selectedAccountId
            selectedAccountId = selectedAccount2Id
            selectedAccount2Id = tmp
            refreshUi()
        }

        chipDate.setOnClickListener { showDateTimePicker() }
        chipMember.setOnClickListener {
            val opts = buildList {
                add("不选成员" to { selectedMemberId = 0L; refreshUi() })
                members.forEach { m -> add(m.name to { selectedMemberId = m.id; refreshUi() }) }
            }
            showSimpleSheet("选择成员", opts)
        }
        chipTag.setOnClickListener {
            val opts = buildList {
                add("不选标签" to { selectedTagId = 0L; refreshUi() })
                tags.forEach { t -> add(t.name to { selectedTagId = t.id; refreshUi() }) }
            }
            showSimpleSheet("选择标签", opts)
        }
        chipShop.setOnClickListener {
            val opts = buildList {
                add("不选商家" to { selectedShopId = 0L; refreshUi() })
                shops.forEach { s -> add(s.name to { selectedShopId = s.id; refreshUi() }) }
            }
            showSimpleSheet("选择商家", opts)
        }
        chipDiscount.setOnClickListener { showDiscountDialog() }
        chipBx.setOnClickListener {
            bx = if (bx == 1) 0 else 1
            refreshUi()
        }
        chipNotInclude.setOnClickListener {
            isNotInclude = !isNotInclude
            refreshUi()
        }
        chipRefund.setOnClickListener {
            if (editDetailId > 0L) {
                XxRefundListActivity.start(this, editDetailId, bookId)
            }
        }
        chipTemplate.setOnClickListener {
            val opts = buildList {
                templates.forEach { tpl ->
                    add("${tpl.name} (${Money.format(tpl.amountCents)})" to { applyTemplate(tpl) })
                }
                add("管理记账模板..." to { XxTemplateManageActivity.start(this@XxDetailCreateActivity, bookId) })
            }
            showSimpleSheet("记账模板", opts)
        }
    }

    private fun loadInitialData(initTemplateId: Long) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                books = db.bookDao().getActive()
                if (books.none { it.id == bookId }) {
                    bookId = books.firstOrNull()?.id ?: 1L
                }
                accounts = db.accountDao().getActiveAccounts()
                bigs = db.categoryDao().getAllBig().filter { it.bookId == bookId && it.isDeleted == 0 }
                smalls = db.categoryDao().getAllSmall().filter { it.bookId == bookId && it.isDeleted == 0 }
                members = db.memberDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
                tags = db.tagDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
                shops = db.shopDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
                templates = db.templateDao().getAll().filter { it.bookId == bookId }

                if (editDetailId > 0L) {
                    db.detailDao().getById(editDetailId)?.let { d ->
                        bookId = d.bookId
                        detailType = d.detailType.coerceIn(0, 3)
                        calcState = CalculatorEngine.fromCents(d.amountCents)
                        selectedBigId = d.bigTypeId
                        selectedSmallId = d.smallTypeId
                        selectedAccountId = d.accountId
                        selectedAccount2Id = d.account2Id
                        selectedMemberId = members.firstOrNull { it.isDefault != 0 }?.id ?: 0L
                        selectedTagId = d.tagId
                        selectedShopId = d.shopId
                        timeMs = d.timeMs
                        preferentialCents = d.preferentialAmountCents
                        bx = d.bx
                        isPre = d.isPre != 0
                        isNotInclude = d.isNotInclude != 0
                        withContext(Dispatchers.Main) { etRemark.setText(d.remark.orEmpty()) }
                    }
                } else {
                    selectedMemberId = members.firstOrNull { it.isDefault != 0 }?.id ?: 0L
                    selectedAccountId = accounts.firstOrNull()?.id ?: 0L
                    if (initTemplateId > 0L) {
                        templates.firstOrNull { it.id == initTemplateId }?.let { tpl ->
                            withContext(Dispatchers.Main) { applyTemplate(tpl) }
                        }
                    }
                }
            }
            tabs.getTabAt(detailType)?.select()
            refreshUi()
        }
    }

    private fun loadBookScopedData() {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                bigs = db.categoryDao().getAllBig().filter { it.bookId == bookId && it.isDeleted == 0 }
                smalls = db.categoryDao().getAllSmall().filter { it.bookId == bookId && it.isDeleted == 0 }
                members = db.memberDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
                tags = db.tagDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
                shops = db.shopDao().getAll().filter { it.bookId == bookId && it.isDeleted == 0 }
                templates = db.templateDao().getAll().filter { it.bookId == bookId }
            }
            refreshUi()
        }
    }

    private fun applyTemplate(tpl: TemplateEntity) {
        detailType = tpl.detailType.coerceIn(0, 3)
        if (tpl.amountCents > 0L) {
            calcState = CalculatorState(String.format(Locale.US, "%.2f", tpl.amountCents / 100.0))
        }
        selectedBigId = tpl.bigTypeId
        selectedSmallId = tpl.smallTypeId
        if (tpl.accountId > 0L) selectedAccountId = tpl.accountId
        if (tpl.account2Id > 0L) selectedAccount2Id = tpl.account2Id
        selectedMemberId = tpl.memberId
        selectedTagId = tpl.tagId
        selectedShopId = tpl.shopId
        preferentialCents = tpl.preferentialCents
        bx = tpl.bx
        isNotInclude = tpl.isNotInclude != 0
        etRemark.setText(tpl.remark.orEmpty())
        tabs.getTabAt(detailType)?.select()
        refreshUi()
    }

    private fun updateAmountDisplay() {
        tvAmount.text = if (calcState.error) "错误" else "¥${calcState.expression}"
    }

    private fun refreshUi() {
        val curBook = books.firstOrNull { it.id == bookId } ?: books.firstOrNull()
        tvBookTitle.text = curBook?.name ?: "默认账本"
        updateAmountDisplay()

        val typedSmalls = smalls.filter { it.detailType == detailType }
        val typedBigs = bigs.filter { it.detailType == detailType }
        val curSmall = typedSmalls.firstOrNull { it.id == selectedSmallId } ?: typedSmalls.firstOrNull()
        val curBig = typedBigs.firstOrNull { it.id == (curSmall?.bigTypeId ?: selectedBigId) } ?: typedBigs.firstOrNull()

        if (detailType in 0..1) {
            tvTypeName.text = curSmall?.name ?: curBig?.name ?: "选择分类"
            rvQuick.visibility = View.VISIBLE
            rvQuick.adapter = QuickAdapter(typedSmalls.take(12), curSmall?.id ?: 0L) { sm ->
                selectedSmallId = sm.id
                selectedBigId = sm.bigTypeId
                refreshUi()
            }
            layoutAccount.visibility = View.VISIBLE
            layoutAccount2.visibility = View.GONE
            tvAccountTitle.text = if (detailType == 0) "支出账户" else "收入账户"
            tvAccount.text = if (multiAccounts.size >= 2) {
                "组合付款 (${multiAccounts.size}个账户)"
            } else {
                accounts.firstOrNull { it.id == selectedAccountId }?.name ?: "选择账户"
            }
        } else {
            tvTypeName.text = if (detailType == 2) "转账" else "借贷"
            rvQuick.visibility = View.GONE
            layoutAccount.visibility = View.GONE
            layoutAccount2.visibility = View.VISIBLE
            tvAccountFrom.text = accounts.firstOrNull { it.id == selectedAccountId }?.name ?: "转出账户"
            tvAccountTo.text = accounts.firstOrNull { it.id == selectedAccount2Id }?.name ?: "转入账户"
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

        chipDiscount.visibility = if (detailType == 0) View.VISIBLE else View.GONE
        chipDiscount.text = if (preferentialCents > 0L) "优惠 ¥${Money.format(preferentialCents)}" else "优惠"
        chipDiscount.isChecked = preferentialCents > 0L

        chipBx.visibility = if (detailType == 0) View.VISIBLE else View.GONE
        chipBx.isChecked = bx == 1
        chipBx.text = if (bx == 1) "待报销" else "报销"

        chipNotInclude.isChecked = isNotInclude
    }

    private fun showCategorySheet() {
        val bigMap = bigs.associateBy { it.id }
        val typed = smalls.filter { it.detailType == detailType }
        val opts = buildList {
            typed.forEach { sm ->
                val label = listOfNotNull(bigMap[sm.bigTypeId]?.name, sm.name).joinToString(" · ")
                add(label to {
                    selectedSmallId = sm.id
                    selectedBigId = sm.bigTypeId
                    refreshUi()
                })
            }
            add("管理分类..." to { XxCategoryManageActivity.start(this@XxDetailCreateActivity, detailType, bookId) })
        }
        showSimpleSheet("选择分类", opts)
    }

    private fun showAccountSheet(pickingSecond: Boolean) {
        val opts = buildList {
            if (!pickingSecond && detailType == 0) {
                add("组合付款（多账户分摊）..." to { showMultiAccountDialog() })
            }
            accounts.forEach { acc ->
                add(acc.name to {
                    if (pickingSecond) {
                        selectedAccount2Id = acc.id
                    } else {
                        selectedAccountId = acc.id
                        multiAccounts = emptyList()
                    }
                    refreshUi()
                })
            }
        }
        showSimpleSheet(if (pickingSecond) "选择转入账户" else "选择账户", opts)
    }

    private fun showMultiAccountDialog() {
        val total = calcState.amountCentsOrNull() ?: 0L
        if (total <= 0L) {
            Toast.makeText(this, "请先输入总金额", Toast.LENGTH_SHORT).show()
            return
        }
        val names = accounts.map { it.name }.toTypedArray()
        val checked = BooleanArray(accounts.size) { idx -> multiAccounts.any { it.accountId == accounts[idx].id } }
        MaterialAlertDialogBuilder(this)
            .setTitle("选择组合付款账户（均分 ¥${Money.format(total)}）")
            .setMultiChoiceItems(names, checked) { _, which, isChecked -> checked[which] = isChecked }
            .setNegativeButton("取消", null)
            .setPositiveButton("确定") { _, _ ->
                val picked = accounts.filterIndexed { i, _ -> checked[i] }
                if (picked.size < 2) {
                    Toast.makeText(this, "至少选择 2 个账户", Toast.LENGTH_SHORT).show()
                } else {
                    val each = total / picked.size
                    val rem = total - each * picked.size
                    multiAccounts = picked.mapIndexed { idx, acc ->
                        AccountAllocation(acc.id, each + if (idx == 0) rem else 0L)
                    }
                    refreshUi()
                }
            }
            .show()
    }

    private fun showDateTimePicker() {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMs }
        DatePickerDialog(
            this,
            { _, y, m, d ->
                cal.set(y, m, d)
                TimePickerDialog(
                    this,
                    { _, h, min ->
                        cal.set(Calendar.HOUR_OF_DAY, h)
                        cal.set(Calendar.MINUTE, min)
                        timeMs = cal.timeInMillis
                        refreshUi()
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    true,
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH),
        ).show()
    }

    private fun showDiscountDialog() {
        val input = EditText(this).apply {
            hint = "优惠金额（元）"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            if (preferentialCents > 0L) setText(String.format(Locale.US, "%.2f", preferentialCents / 100.0))
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("设置优惠金额")
            .setView(input)
            .setNegativeButton("清除") { _, _ -> preferentialCents = 0L; refreshUi() }
            .setPositiveButton("确定") { _, _ ->
                preferentialCents = Money.yuanStringToCents(input.text.toString()) ?: 0L
                refreshUi()
            }
            .show()
    }

    private fun showSimpleSheet(title: String, items: List<Pair<String, () -> Unit>>) {
        val dialog = BottomSheetDialog(this)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 24, 0, 32)
        }
        val titleTv = TextView(this).apply {
            text = title
            textSize = 16f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(48, 8, 48, 24)
        }
        val rv = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@XxDetailCreateActivity)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (resources.displayMetrics.heightPixels * 0.52f).toInt(),
            )
            adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                override fun onCreateViewHolder(p: ViewGroup, vt: Int): RecyclerView.ViewHolder {
                    val tv = TextView(p.context).apply {
                        layoutParams = RecyclerView.LayoutParams(
                            RecyclerView.LayoutParams.MATCH_PARENT,
                            RecyclerView.LayoutParams.WRAP_CONTENT,
                        )
                        setPadding(48, 34, 48, 34)
                        textSize = 15f
                    }
                    return object : RecyclerView.ViewHolder(tv) {}
                }
                override fun getItemCount(): Int = items.size
                override fun onBindViewHolder(h: RecyclerView.ViewHolder, pos: Int) {
                    val (label, action) = items[pos]
                    (h.itemView as TextView).text = label
                    h.itemView.setOnClickListener {
                        dialog.dismiss()
                        action()
                    }
                }
            }
        }
        container.addView(titleTv)
        container.addView(rv)
        dialog.setContentView(container)
        dialog.show()
    }

    private fun doSave(recreate: Boolean) {
        val cents = calcState.amountCentsOrNull()
        if (cents == null || cents <= 0L) {
            Toast.makeText(this, "请输入有效金额", Toast.LENGTH_SHORT).show()
            return
        }
        calcState = CalculatorEngine.fromCents(cents)
        updateAmountDisplay()
        val typedSmalls = smalls.filter { it.detailType == detailType }
        val typedBigs = bigs.filter { it.detailType == detailType }
        val curSmall = typedSmalls.firstOrNull { it.id == selectedSmallId } ?: typedSmalls.firstOrNull()
        val curBig = typedBigs.firstOrNull { it.id == (curSmall?.bigTypeId ?: selectedBigId) } ?: typedBigs.firstOrNull()
        val acc1 = accounts.firstOrNull { it.id == selectedAccountId } ?: accounts.firstOrNull()
        val acc2 = accounts.firstOrNull { it.id == selectedAccount2Id }
        val remarkText = etRemark.text?.toString()?.trim().orEmpty()

        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                val book = db.bookDao().getById(bookId)
                val form = DetailForm(
                    editId = editDetailId.takeIf { it > 0L },
                    bookId = bookId,
                    detailType = detailType,
                    amountCents = cents,
                    currencyId = book?.currencyId ?: 0,
                    timeMs = timeMs,
                    bigTypeId = if (detailType in 0..1) (curBig?.id ?: 0L) else 0L,
                    smallTypeId = if (detailType in 0..1) (curSmall?.id ?: 0L) else 0L,
                    smallTypeDetailType = detailType,
                    accountId = acc1?.id ?: 0L,
                    account2Id = if (detailType in 2..3) (acc2?.id ?: 0L) else 0L,
                    multiAccounts = if (detailType == 0) multiAccounts else emptyList(),
                    tagId = selectedTagId,
                    shopId = selectedShopId,
                    memberId = selectedMemberId,
                    preferentialCents = if (detailType == 0) preferentialCents else 0L,
                    isPre = isPre,
                    bx = if (detailType == 0) bx else 0,
                    isNotInclude = isNotInclude,
                    remark = remarkText,
                )
                val saved = detailRepo.saveDetail(form)
                if (saved is SaveDetailResult.Success && detailType in 0..1 && curBig != null && remarkText.isNotBlank()) {
                    CategoryVectorEngine.learnSample(
                        context = applicationContext,
                        database = db,
                        rawText = remarkText,
                        detailType = detailType,
                        bigName = curBig.name,
                        smallName = curSmall?.name.orEmpty(),
                        source = CategoryVectorEntity.SOURCE_LOCAL_TX,
                        detailId = saved.primaryId,
                    )
                }
                saved
            }
            if (res is SaveDetailResult.Success) {
                Toast.makeText(this@XxDetailCreateActivity, "已保存", Toast.LENGTH_SHORT).show()
                if (recreate) {
                    editDetailId = 0L
                    calcState = CalculatorState("0")
                    etRemark.setText("")
                    preferentialCents = 0L
                    multiAccounts = emptyList()
                    refreshUi()
                } else {
                    finish()
                }
            } else {
                Toast.makeText(this@XxDetailCreateActivity, "保存失败，请检查账户或分类", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private class QuickAdapter(
        private val items: List<CategorySmallEntity>,
        private val selectedId: Long,
        private val onClick: (CategorySmallEntity) -> Unit,
    ) : RecyclerView.Adapter<QuickAdapter.VH>() {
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

    companion object {
        private const val EXTRA_EDIT_ID = "edit_id"
        private const val EXTRA_BOOK_ID = "book_id"
        private const val EXTRA_DETAIL_TYPE = "detail_type"
        private const val EXTRA_DATE_MS = "date_ms"
        private const val EXTRA_BX = "bx"
        private const val EXTRA_IS_PRE = "is_pre"
        private const val EXTRA_TEMPLATE_ID = "template_id"

        fun start(
            context: Context,
            bookId: Long = 1L,
            editDetailId: Long? = null,
            initialDetailType: Int? = null,
            initialDateMs: Long? = null,
            initialBx: Boolean = false,
            initialIsPre: Boolean = false,
            templateId: Long? = null,
        ) {
            val intent = Intent(context, XxDetailCreateActivity::class.java).apply {
                putExtra(EXTRA_BOOK_ID, bookId)
                if (editDetailId != null) putExtra(EXTRA_EDIT_ID, editDetailId)
                if (initialDetailType != null) putExtra(EXTRA_DETAIL_TYPE, initialDetailType)
                if (initialDateMs != null) putExtra(EXTRA_DATE_MS, initialDateMs)
                putExtra(EXTRA_BX, initialBx)
                putExtra(EXTRA_IS_PRE, initialIsPre)
                if (templateId != null) putExtra(EXTRA_TEMPLATE_ID, templateId)
            }
            context.startActivity(intent)
        }
    }
}
