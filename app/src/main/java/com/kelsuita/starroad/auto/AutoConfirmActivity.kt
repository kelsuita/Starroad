package com.kelsuita.starroad.auto

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelsuita.starroad.auto.vector.CategoryVectorEngine
import com.kelsuita.starroad.data.DetailMediaAndFilterStore
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.CategoryVectorEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.repo.SaveDetailResult
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.BalanceCalculator
import com.kelsuita.starroad.domain.DetailForm
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.ui.AccountPickerSheet
import com.kelsuita.starroad.ui.ActionCapsule
import com.kelsuita.starroad.ui.AppCardRadius
import com.kelsuita.starroad.ui.BookPickerSheet
import com.kelsuita.starroad.ui.Card
import com.kelsuita.starroad.ui.CategoryIcons
import com.kelsuita.starroad.ui.CategoryPickerSheet
import com.kelsuita.starroad.ui.ColoredSymbolBadge
import com.kelsuita.starroad.ui.DateTimePickerSheet
import com.kelsuita.starroad.ui.LocalBlurActive
import com.kelsuita.starroad.ui.LocalModalBackdrop
import com.kelsuita.starroad.ui.SegmentedTypeRow
import com.kelsuita.starroad.ui.SettingsAccents
import com.kelsuita.starroad.ui.SheetTextField
import com.kelsuita.starroad.ui.SimpleItemPickerSheet
import com.kelsuita.starroad.ui.expenseColor
import com.kelsuita.starroad.ui.iconBankCard
import com.kelsuita.starroad.ui.iconBook
import com.kelsuita.starroad.ui.iconChevronForward
import com.kelsuita.starroad.ui.iconClose
import com.kelsuita.starroad.ui.iconWallet
import com.kelsuita.starroad.ui.incomeColor
import com.kelsuita.starroad.ui.sheetMaxHeight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.QuickNotes
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.squircle.absoluteSquircleSurface
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/**
 * Translucent host Activity presenting [AutoConfirmSheetHost] when launched directly, sharing the
 * exact same bottom-docked Miuix BottomSheet UI as [AutoOverlayHost].
 */
class AutoConfirmActivity : ComponentActivity() {
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val bookId = intent.getLongExtra(EXTRA_BOOK_ID, 1L)
        val initType = intent.getIntExtra(EXTRA_DETAIL_TYPE, 0).coerceIn(0, 3)
        val initAmountCents = intent.getLongExtra(EXTRA_AMOUNT_CENTS, 0L)
        val initTimeMs = intent.getLongExtra(EXTRA_TIME_MS, System.currentTimeMillis())
        val initBigId = intent.getLongExtra(EXTRA_BIG_ID, 0L)
        val initSmallId = intent.getLongExtra(EXTRA_SMALL_ID, 0L)
        val initAccountId = intent.getLongExtra(EXTRA_ACCOUNT_ID, 0L)
        val initAccount2Id = intent.getLongExtra(EXTRA_ACCOUNT2_ID, 0L)
        val initTagId = intent.getLongExtra(EXTRA_TAG_ID, 0L)
        val initShopId = intent.getLongExtra(EXTRA_SHOP_ID, 0L)
        val initMemberId = intent.getLongExtra(EXTRA_MEMBER_ID, 0L)
        val initBx = intent.getIntExtra(EXTRA_BX, 0)
        val initIsNotInclude = intent.getBooleanExtra(EXTRA_IS_NOT_INCLUDE, false)
        val initRemark = intent.getStringExtra(EXTRA_REMARK).orEmpty()
        val initImg = intent.getStringExtra(EXTRA_IMG).orEmpty()
        val ruleName = intent.getStringExtra(EXTRA_RULE_NAME).orEmpty()
        val draftId = intent.getStringExtra(EXTRA_DRAFT_ID).orEmpty()
        if (draftId.isNotBlank()) {
            AutoDraftManager.markRead(this, draftId)
        }

        val prefs = PreferencesStore(this)
        val appearance = prefs.appearance()
        val database = StarroadDatabase.getInstance(this)

        setContent {
            val dark = when (appearance.themeMode) {
                1 -> true
                2 -> false
                else -> isSystemInDarkTheme()
            }
            val controller = remember(dark) {
                ThemeController(colorSchemeMode = if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light)
            }
            MiuixTheme(controller = controller) {
                CompositionLocalProvider(
                    LocalBlurActive provides false,
                    LocalModalBackdrop provides null,
                ) {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = Color.Transparent,
                    ) { _ ->
                        AutoConfirmSheetHost(
                            database = database,
                            bookId = bookId,
                            initType = initType,
                            initAmountCents = initAmountCents,
                            initTimeMs = initTimeMs,
                            initBigId = initBigId,
                            initSmallId = initSmallId,
                            initAccountId = initAccountId,
                            initAccount2Id = initAccount2Id,
                            initTagId = initTagId,
                            initShopId = initShopId,
                            initMemberId = initMemberId,
                            initBx = initBx,
                            initIsNotInclude = initIsNotInclude,
                            initRemark = initRemark,
                            initImg = initImg,
                            ruleName = ruleName,
                            draftId = draftId,
                            enableCollapseBar = false,
                            onClose = { finish() },
                            onSaved = { msg ->
                                Toast.makeText(this@AutoConfirmActivity, msg, Toast.LENGTH_SHORT).show()
                                finish()
                            },
                        )
                    }
                }
            }
        }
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
        const val EXTRA_TAG_ID = "tag_id"
        const val EXTRA_SHOP_ID = "shop_id"
        const val EXTRA_MEMBER_ID = "member_id"
        const val EXTRA_BX = "bx"
        const val EXTRA_IS_NOT_INCLUDE = "is_not_include"
        const val EXTRA_REMARK = "remark"
        const val EXTRA_IMG = "img"
        const val EXTRA_RULE_NAME = "rule_name"
        const val EXTRA_DRAFT_ID = "draft_id"
    }
}

private enum class SheetDismissAction { CLOSE, COLLAPSE, SAVED }

/**
 * Official Miuix [OverlayBottomSheet] hosted inside a `Scaffold` (in [AutoOverlayHost] or
 * [AutoConfirmActivity]) for auto-accounting confirmation. Supports native Miuix spring animations,
 * overscroll stretch, drag handle, and Xiaoxing-style collapse-to-bar on drag/outside tap.
 */
@Composable
internal fun AutoConfirmSheetHost(
    database: StarroadDatabase,
    bookId: Long,
    initType: Int,
    initAmountCents: Long,
    initTimeMs: Long,
    initBigId: Long,
    initSmallId: Long,
    initAccountId: Long,
    initAccount2Id: Long,
    initTagId: Long = 0L,
    initShopId: Long = 0L,
    initMemberId: Long = 0L,
    initBx: Int = 0,
    initIsNotInclude: Boolean = false,
    initRemark: String,
    initImg: String = "",
    ruleName: String,
    existingDetailId: Long = 0L,
    draftId: String = "",
    enableCollapseBar: Boolean = false,
    outsideTouchSignal: Int = 0,
    externalCloseSignal: Int = 0,
    onCollapsedChanged: (Boolean) -> Unit = {},
    onClose: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val masterRepo = remember(database) { MasterDataRepository(database) }
    var selectedBookId by remember { mutableLongStateOf(bookId) }
    val books by remember(database) { database.bookDao().observeActive() }.collectAsState(initial = emptyList())
    val accounts by remember(database) { database.accountDao().observeActiveAccounts() }.collectAsState(initial = emptyList())
    val accountGroups by remember(database) { database.accountDao().observeActiveGroups() }.collectAsState(initial = emptyList())
    val currencyList by remember(database) { database.currencyDao().observeActive() }.collectAsState(initial = emptyList())
    val currencies = remember(currencyList) { currencyList.associateBy { it.id.toInt() } }
    val bigCategories by remember(database, selectedBookId) { database.categoryDao().observeBig(selectedBookId) }.collectAsState(initial = emptyList())
    val smallCategories by remember(database, selectedBookId) { database.categoryDao().observeSmall(selectedBookId) }.collectAsState(initial = emptyList())
    val members by remember(database, selectedBookId) { database.memberDao().observeActive(selectedBookId) }.collectAsState(initial = emptyList())
    val tags by remember(database, selectedBookId) { database.tagDao().observeActive(selectedBookId) }.collectAsState(initial = emptyList())
    val shops by remember(database, selectedBookId) { database.shopDao().observeActive(selectedBookId) }.collectAsState(initial = emptyList())
    val historyRemarks = remember { AutoMemoryStore.loadHistoryRemarks(context) }

    var detailType by remember { mutableIntStateOf(initType.coerceIn(0, 3)) }
    val initAmountText = remember(initAmountCents) {
        String.format(Locale.ROOT, "%.2f", initAmountCents / 100.0)
    }
    val amountState = rememberTextFieldState(initialText = initAmountText)
    val remarkState = rememberTextFieldState(initialText = initRemark)
    var attachedImg by remember { mutableStateOf(initImg) }
    var saving by remember { mutableStateOf(false) }
    var selectedBigId by remember { mutableLongStateOf(initBigId) }
    var selectedSmallId by remember { mutableLongStateOf(initSmallId) }
    var selectedAccountId by remember { mutableLongStateOf(initAccountId) }
    var selectedAccount2Id by remember { mutableLongStateOf(initAccount2Id) }
    var selectedMemberId by remember { mutableLongStateOf(initMemberId) }
    var selectedTagId by remember { mutableLongStateOf(initTagId) }
    var selectedShopId by remember { mutableLongStateOf(initShopId) }
    var timeMs by remember { mutableLongStateOf(initTimeMs) }
    var bx by remember { mutableIntStateOf(initBx) }
    var isNotInclude by remember { mutableStateOf(initIsNotInclude) }
    var userChangedCategory by remember { mutableStateOf(false) }
    var showBookPicker by remember { mutableStateOf(false) }

    val imagePickerLauncher = if (!enableCollapseBar) {
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                scope.launch {
                    val rel = DetailMediaAndFilterStore.copyAndCompressBillImage(context, uri)
                    if (!rel.isNullOrBlank()) {
                        attachedImg = rel
                        Toast.makeText(context, tr("auto.photo_attached"), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    } else {
        null
    }

    LaunchedEffect(members) {
        if (selectedMemberId == 0L) {
            selectedMemberId = members.firstOrNull { it.isDefault != 0 }?.id
                ?: members.firstOrNull()?.id
                ?: 0L
        }
    }

    var showCategoryPicker by remember { mutableStateOf(false) }
    var showAccountPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showMemberPicker by remember { mutableStateOf(false) }
    var showTagPicker by remember { mutableStateOf(false) }
    var showShopPicker by remember { mutableStateOf(false) }
    var pickingAccount2 by remember { mutableStateOf(false) }
    var amountsHidden by remember { mutableStateOf(false) }
    var showSheet by remember { mutableStateOf(false) }
    var collapsed by remember { mutableStateOf(false) }
    var dismissAction by remember { mutableStateOf(SheetDismissAction.CLOSE) }
    var savedMessage by remember { mutableStateOf("") }

    fun hasNestedPickerOpen(): Boolean =
        showCategoryPicker || showAccountPicker || showDatePicker ||
            showMemberPicker || showTagPicker || showShopPicker || showBookPicker

    fun dismissNestedPickers() {
        showCategoryPicker = false
        showAccountPicker = false
        showDatePicker = false
        showMemberPicker = false
        showTagPicker = false
        showShopPicker = false
        showBookPicker = false
    }

    LaunchedEffect(collapsed) { onCollapsedChanged(collapsed) }

    // Trigger official Miuix OverlayBottomSheet enter animation after initial attach
    LaunchedEffect(Unit) {
        withFrameNanos { }
        showSheet = true
    }

    fun requestClose() {
        dismissAction = SheetDismissAction.CLOSE
        if (collapsed) {
            onClose()
        } else {
            showSheet = false
        }
    }

    fun requestExpand() {
        if (!collapsed) return
        collapsed = false
        scope.launch {
            withFrameNanos { }
            showSheet = true
        }
    }

    LaunchedEffect(outsideTouchSignal) {
        if (outsideTouchSignal > 0 && enableCollapseBar && !collapsed && showSheet) {
            if (hasNestedPickerOpen()) {
                dismissNestedPickers()
            } else {
                dismissAction = SheetDismissAction.COLLAPSE
                showSheet = false
            }
        }
    }

    LaunchedEffect(externalCloseSignal) {
        if (externalCloseSignal > 0) {
            if (hasNestedPickerOpen()) {
                dismissNestedPickers()
            } else {
                requestClose()
            }
        }
    }

    BackHandler(enabled = hasNestedPickerOpen()) {
        dismissNestedPickers()
    }

    val typedBigs = remember(bigCategories, detailType) { bigCategories.filter { it.detailType == detailType } }
    val typedSmalls = remember(smallCategories, detailType) { smallCategories.filter { it.detailType == detailType } }
    val quickSmalls = remember(typedSmalls) { typedSmalls.take(12) }
    val currentSmall = typedSmalls.firstOrNull { it.id == selectedSmallId } ?: typedSmalls.firstOrNull()
    val currentBig = typedBigs.firstOrNull { it.id == (currentSmall?.bigTypeId ?: selectedBigId) } ?: typedBigs.firstOrNull()
    val currentBook = books.firstOrNull { it.id == selectedBookId } ?: books.firstOrNull()
    val currentAcc = accounts.firstOrNull { it.id == selectedAccountId } ?: accounts.firstOrNull()
    val currentAcc2 = accounts.firstOrNull { it.id == selectedAccount2Id }
    val currentMember = members.firstOrNull { it.id == selectedMemberId }
    val currentTag = tags.firstOrNull { it.id == selectedTagId }
    val currentShop = shops.firstOrNull { it.id == selectedShopId }
    val accountBalances by androidx.compose.runtime.produceState<Map<Long, Long>>(emptyMap(), accounts, database) {
        if (accounts.isNotEmpty()) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val all = database.detailDao().getAllActive()
                BalanceCalculator.computeBalances(accounts, all, emptyList())
            }
        }
    }
    val parsedAmountCents = ((amountState.text.toString().replace(",", "").trim().toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
    val showInsufficientBalance = (detailType == 0 || detailType == 2) &&
        currentAcc != null &&
        currentAcc.type != 2 &&
        parsedAmountCents > 0L &&
        accountBalances.containsKey(currentAcc.id) &&
        (accountBalances[currentAcc.id] ?: 0L) < parsedAmountCents

    val typeTabs = listOf(
        tr("detail.type.expense"),
        tr("detail.type.income"),
        tr("detail.type.transfer"),
        tr("detail.type.borrow"),
    )
    val amountColor = when (detailType) {
        0 -> expenseColor()
        1 -> incomeColor()
        else -> MiuixTheme.colorScheme.onSurface
    }
    val dateFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.CHINA) }

    fun doSave() {
        val yuan = amountState.text.toString().replace(",", "").trim().toDoubleOrNull() ?: 0.0
        val cents = (yuan * 100.0).roundToLong()
        if (saving) return
        if (cents <= 0L) {
            Toast.makeText(context, tr("detail.error.invalid_amount"), Toast.LENGTH_SHORT).show()
            return
        }
        saving = true
        scope.launch {
            try {
                val book = database.bookDao().getById(selectedBookId)
                val form = DetailForm(
                    editId = existingDetailId.takeIf { it > 0L },
                    bookId = selectedBookId,
                    detailType = detailType,
                    source = 1,
                    amountCents = cents,
                    currencyId = book?.currencyId ?: 0,
                    timeMs = timeMs,
                    bigTypeId = if (detailType in 0..1) (currentBig?.id ?: 0L) else 0L,
                    smallTypeId = if (detailType in 0..1) (currentSmall?.id ?: 0L) else 0L,
                    smallTypeDetailType = detailType,
                    accountId = currentAcc?.id ?: 0L,
                    account2Id = if (detailType in 2..3) (currentAcc2?.id ?: 0L) else 0L,
                    tagId = selectedTagId,
                    shopId = selectedShopId,
                    memberId = selectedMemberId,
                    bx = if (detailType == 0) bx else 0,
                    isNotInclude = isNotInclude,
                    img = attachedImg.ifBlank { null },
                    remark = remarkState.text.toString().trim(),
                )
                when (val res = DetailRepository(database).saveDetail(form)) {
                    is SaveDetailResult.Success -> {
                        AutoMemoryStore.recordAndSyncVector(
                            ctx = context,
                            database = database,
                            rawText = form.remark,
                            detailType = detailType,
                            bookId = selectedBookId,
                            bigId = currentBig?.id ?: 0L,
                            smallId = currentSmall?.id ?: 0L,
                            bigName = currentBig?.name.orEmpty(),
                            smallName = currentSmall?.name.orEmpty(),
                            accountId = currentAcc?.id ?: 0L,
                            shopId = selectedShopId,
                            memberId = selectedMemberId,
                            tagId = selectedTagId,
                            userChangedCategory = userChangedCategory,
                            detailId = res.primaryId,
                        )
                        if (draftId.isNotBlank()) {
                            AutoDraftManager.remove(context, draftId)
                        }
                        savedMessage = tr("common.saved")
                        dismissAction = SheetDismissAction.SAVED
                        showSheet = false
                    }
                    is SaveDetailResult.ValidationFailed -> {
                        saving = false
                        Toast.makeText(context, tr(res.error.messageKey), Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (t: Throwable) {
                saving = false
                Toast.makeText(context, t.message ?: tr("common.error"), Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun doSaveDraft() {
        val yuan = amountState.text.toString().replace(",", "").trim().toDoubleOrNull() ?: 0.0
        val cents = (yuan * 100.0).roundToLong().coerceAtLeast(0L)
        AutoDraftManager.add(
            context,
            AutoDraftEntry(
                id = draftId.ifBlank { java.util.UUID.randomUUID().toString() },
                bookId = selectedBookId,
                detailType = detailType,
                amountCents = cents,
                timeMs = timeMs,
                bigId = if (detailType in 0..1) (currentBig?.id ?: 0L) else 0L,
                smallId = if (detailType in 0..1) (currentSmall?.id ?: 0L) else 0L,
                accountId = currentAcc?.id ?: 0L,
                account2Id = if (detailType in 2..3) (currentAcc2?.id ?: 0L) else 0L,
                tagId = selectedTagId,
                shopId = selectedShopId,
                memberId = selectedMemberId,
                bx = if (detailType == 0) bx else 0,
                isNotInclude = isNotInclude,
                remark = remarkState.text.toString().trim(),
                ruleName = ruleName,
                img = attachedImg,
                isRead = false,
            ),
        )
        savedMessage = tr("auto.draft_saved")
        dismissAction = SheetDismissAction.SAVED
        showSheet = false
    }

    if (collapsed) {
        var dragUpAccum by remember { mutableFloatStateOf(0f) }
        val collapsedDragState = rememberDraggableState { delta ->
            dragUpAccum += delta
            if (dragUpAccum < -36f) {
                dragUpAccum = 0f
                requestExpand()
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .absoluteSquircleSurface(
                    color = MiuixTheme.colorScheme.surface,
                    topLeft = 20.dp,
                    topRight = 20.dp,
                    bottomRight = 0.dp,
                    bottomLeft = 0.dp,
                )
                .draggable(
                    state = collapsedDragState,
                    orientation = Orientation.Vertical,
                    onDragStarted = { dragUpAccum = 0f },
                    onDragStopped = { velocity ->
                        if (velocity < -300f) requestExpand()
                        dragUpAccum = 0f
                    },
                )
                .clickable { requestExpand() }
                .navigationBarsPadding()
                .padding(top = 12.dp, bottom = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MiuixTheme.colorScheme.onSurfaceVariantActions.copy(alpha = 0.35f)),
                )
                Text(
                    text = "轻触或上滑重新展开记账面板",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }

    val sheetTitle = if (ruleName.isNotBlank()) ruleName else tr("more.auto_accounting")

    // Official Miuix OverlayBottomSheet — always kept composed so enter/exit animations & onDismissFinished complete!
    OverlayBottomSheet(
        show = showSheet,
        title = sheetTitle,
        dimColor = if (enableCollapseBar) Color.Transparent else Color.Black.copy(alpha = 0.35f),
        startAction = {
            IconButton(onClick = { requestClose() }) {
                Icon(iconClose, tr("common.close"), tint = MiuixTheme.colorScheme.onSurface)
            }
        },
        endAction = {
            if (existingDetailId <= 0L) {
                IconButton(onClick = { doSaveDraft() }) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.QuickNotes),
                        contentDescription = tr("auto.save_draft"),
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        onDismissRequest = {
            if (hasNestedPickerOpen()) {
                dismissNestedPickers()
            } else if (enableCollapseBar) {
                dismissAction = SheetDismissAction.COLLAPSE
                showSheet = false
            } else {
                requestClose()
            }
        },
        onDismissFinished = {
            when (dismissAction) {
                SheetDismissAction.COLLAPSE -> collapsed = true
                SheetDismissAction.SAVED -> onSaved(savedMessage.ifBlank { tr("common.saved") })
                SheetDismissAction.CLOSE -> onClose()
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
                )
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .sheetMaxHeight(0.62f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                            // 0. Duplicate record banner (Layer 5 auto_repeat edit mode)
                            if (existingDetailId > 0L) {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = AppCardRadius,
                                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = tr("auto.repeat_banner"),
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.error,
                                    )
                                }
                            }

                            // 0.5 Book switcher when multiple books exist (matches Xiaoxing AutoWidget tv_book)
                            if (books.size > 1 && currentBook != null) {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = AppCardRadius,
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                    BasicComponent(
                                        title = tr("picker.book.title"),
                                        startAction = {
                                            ColoredSymbolBadge(iconBook, SettingsAccents.Purple, sizeDp = 30, iconSizeDp = 16, cornerDp = 8)
                                        },
                                        endActions = {
                                            Text(
                                                text = currentBook.name,
                                                style = MiuixTheme.textStyles.body2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                            )
                                        },
                                        onClick = { showBookPicker = true },
                                    )
                                }
                            }

                            // 1. Type segmented bar (Expense / Income / Transfer / Borrow)
                            SegmentedTypeRow(
                                tabs = typeTabs,
                                selectedIndex = detailType,
                                onSelect = { detailType = it },
                                insideCard = true,
                            )

                            // 2. Category + direct system-keyboard Amount card (matches DetailCreatePage)
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(CircleShape)
                                            .clickable(enabled = detailType in 0..1) {
                                                showCategoryPicker = true
                                            }
                                            .padding(end = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        ColoredSymbolBadge(
                                            icon = if (detailType in 0..1) {
                                                CategoryIcons.resolve(
                                                    iconKey = currentSmall?.icon ?: currentBig?.icon,
                                                    smallName = currentSmall?.name,
                                                    bigName = currentBig?.name,
                                                    detailType = detailType,
                                                )
                                            } else {
                                                iconWallet
                                            },
                                            color = when (detailType) {
                                                0 -> expenseColor()
                                                1 -> incomeColor()
                                                2 -> SettingsAccents.Blue
                                                else -> SettingsAccents.Purple
                                            },
                                            sizeDp = 38,
                                            iconSizeDp = 20,
                                            cornerDp = 11,
                                        )
                                        Text(
                                            text = if (detailType in 0..1) {
                                                currentSmall?.name ?: currentBig?.name ?: tr("detail.create.category")
                                            } else {
                                                typeTabs[detailType]
                                            },
                                            style = MiuixTheme.textStyles.headline2,
                                            color = MiuixTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (detailType in 0..1) {
                                            Icon(
                                                imageVector = iconChevronForward,
                                                contentDescription = tr("detail.create.more_category"),
                                                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        Text(
                                            text = "¥",
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = amountColor,
                                        )
                                        BasicTextField(
                                            state = amountState,
                                            textStyle = MiuixTheme.textStyles.title2.copy(
                                                fontSize = 26.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = amountColor,
                                                textAlign = TextAlign.End,
                                            ),
                                            lineLimits = TextFieldLineLimits.SingleLine,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
                                            modifier = Modifier.width(124.dp),
                                        )
                                    }
                                }
                            }

                            // 3. Quick category capsules grid (3 rows x 4 cols, matches DetailCreatePage)
                            if (detailType in 0..1 && quickSmalls.isNotEmpty()) {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = AppCardRadius,
                                    insideMargin = PaddingValues(12.dp),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        quickSmalls.chunked(4).forEach { row ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                row.forEach { sm ->
                                                    val sel = sm.id == currentSmall?.id
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (sel) MiuixTheme.colorScheme.tertiaryContainer
                                                                else MiuixTheme.colorScheme.surfaceContainerHigh,
                                                            )
                                                            .clickable {
                                                                selectedSmallId = sm.id
                                                                selectedBigId = sm.bigTypeId
                                                                userChangedCategory = true
                                                            }
                                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Text(
                                                            text = sm.name,
                                                            style = MiuixTheme.textStyles.footnote1.copy(
                                                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                                            ),
                                                            color = if (sel) {
                                                                MiuixTheme.colorScheme.onTertiaryContainer
                                                            } else {
                                                                MiuixTheme.colorScheme.onSurface
                                                            },
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                                if (row.size < 4) {
                                                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 4. Account card (single or dual for transfer/borrow)
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                BasicComponent(
                                    title = if (detailType in 2..3) tr("detail.create.account_from") else tr("detail.create.account"),
                                    startAction = {
                                        ColoredSymbolBadge(iconWallet, SettingsAccents.Blue, sizeDp = 30, iconSizeDp = 16, cornerDp = 8)
                                    },
                                    endActions = {
                                        Text(
                                            text = currentAcc?.name ?: tr("detail.create.account_pick"),
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                        )
                                    },
                                    onClick = {
                                        pickingAccount2 = false
                                        showAccountPicker = true
                                    },
                                )
                                if (showInsufficientBalance && currentAcc != null) {
                                    val accCode = currencies[currentAcc.currencyId]?.code ?: "CNY"
                                    val balStr = Money.format(accountBalances[currentAcc.id] ?: 0L, accCode)
                                    Text(
                                        text = tr("auto.balance_insufficient", balStr),
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = SettingsAccents.Orange,
                                        modifier = Modifier.padding(start = 56.dp, end = 16.dp, bottom = 10.dp),
                                    )
                                }
                                if (detailType in 2..3) {
                                    BasicComponent(
                                        title = tr("detail.create.account_to"),
                                        startAction = {
                                            ColoredSymbolBadge(iconBankCard, SettingsAccents.Teal, sizeDp = 30, iconSizeDp = 16, cornerDp = 8)
                                        },
                                        endActions = {
                                            Text(
                                                text = currentAcc2?.name ?: tr("detail.create.account_pick"),
                                                style = MiuixTheme.textStyles.body2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                            )
                                        },
                                        onClick = {
                                            pickingAccount2 = true
                                            showAccountPicker = true
                                        },
                                    )
                                }
                            }

                            // 5. Remark input + history remark quick chips (matches Xiaoxing img_history)
                            SheetTextField(
                                state = remarkState,
                                label = tr("detail.create.remark_hint"),
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (historyRemarks.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    historyRemarks.take(8).forEach { rmk ->
                                        ActionCapsule(
                                            label = rmk,
                                            selected = remarkState.text.toString() == rmk,
                                            onClick = { remarkState.setTextAndPlaceCursorAtEnd(rmk) },
                                        )
                                    }
                                }
                            }

                            // 6. Attribute capsules row (Date / Member / Tag / Shop / Reimburse / Not-include)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ActionCapsule(
                                    label = dateFmt.format(Date(timeMs)),
                                    selected = true,
                                    onClick = { showDatePicker = true },
                                )
                                if (members.isNotEmpty()) {
                                    ActionCapsule(
                                        label = currentMember?.name ?: tr("detail.create.chip_member"),
                                        selected = selectedMemberId > 0L,
                                        onClick = { showMemberPicker = true },
                                    )
                                }
                                if (tags.isNotEmpty()) {
                                    ActionCapsule(
                                        label = currentTag?.name ?: tr("detail.create.chip_tag"),
                                        selected = selectedTagId > 0L,
                                        onClick = { showTagPicker = true },
                                    )
                                }
                                if (shops.isNotEmpty()) {
                                    ActionCapsule(
                                        label = currentShop?.name ?: tr("detail.create.chip_shop"),
                                        selected = selectedShopId > 0L,
                                        onClick = { showShopPicker = true },
                                    )
                                }
                                if (detailType == 0) {
                                    ActionCapsule(
                                        label = tr(if (bx == 1) "detail.create.chip_bx_pending" else "detail.create.chip_bx"),
                                        selected = bx == 1,
                                        onClick = { bx = if (bx == 1) 0 else 1 },
                                    )
                                }
                                ActionCapsule(
                                    label = tr("detail.create.chip_not_include"),
                                    selected = isNotInclude,
                                    onClick = { isNotInclude = !isNotInclude },
                                )
                                if (imagePickerLauncher != null) {
                                    ActionCapsule(
                                        label = if (attachedImg.isNotBlank()) tr("auto.photo_clear") else tr("auto.photo_add"),
                                        selected = attachedImg.isNotBlank(),
                                        onClick = {
                                            if (attachedImg.isNotBlank()) {
                                                attachedImg = ""
                                            } else {
                                                imagePickerLauncher.launch("image/*")
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        // 7. Bottom primary Save button
                        Button(
                            onClick = { doSave() },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                        }
        }
    }

    // Stacked normal picker sheets (matching DetailCreatePage & Xiaoxing AutoWidget secondary popups)
    CategoryPickerSheet(
        show = showCategoryPicker,
        bigCategories = typedBigs,
        smallCategories = typedSmalls,
        selectedSmallId = currentSmall?.id ?: selectedSmallId,
        detailType = detailType,
        bookId = selectedBookId,
        masterRepo = masterRepo,
        onSelect = { big, small ->
            selectedBigId = big.id
            selectedSmallId = small.id
            userChangedCategory = true
        },
        onShowNotice = { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        },
        onDismiss = { showCategoryPicker = false },
    )
    BookPickerSheet(
        show = showBookPicker,
        books = books,
        currentBookId = selectedBookId,
        title = tr("picker.book.title"),
        onSelect = { picked ->
            selectedBookId = picked.id
            showBookPicker = false
        },
        onDismiss = { showBookPicker = false },
    )
    AccountPickerSheet(
        show = showAccountPicker,
        accounts = accounts,
        accountGroups = accountGroups,
        balances = accountBalances,
        currencies = currencies,
        selectedAccountId = if (pickingAccount2) selectedAccount2Id else (currentAcc?.id ?: selectedAccountId),
        amountsHidden = amountsHidden,
        onToggleAmountsHidden = { amountsHidden = !amountsHidden },
        canMulti = false,
        onSelectSingle = { acc ->
            if (pickingAccount2) selectedAccount2Id = acc.id else selectedAccountId = acc.id
        },
        onDismiss = { showAccountPicker = false },
    )
    DateTimePickerSheet(
        show = showDatePicker,
        initialTimeMs = timeMs,
        onConfirm = { picked -> timeMs = picked },
        onDismiss = { showDatePicker = false },
    )
    SimpleItemPickerSheet(
        show = showTagPicker,
        title = tr("picker.tag.title"),
        items = tags.map { Triple(it.id, it.name, null) },
        selectedId = selectedTagId,
        onSelect = { selectedTagId = it },
        onDismiss = { showTagPicker = false },
    )
    SimpleItemPickerSheet(
        show = showShopPicker,
        title = tr("picker.shop.title"),
        items = shops.map { Triple(it.id, it.name, null) },
        selectedId = selectedShopId,
        onSelect = { selectedShopId = it },
        onDismiss = { showShopPicker = false },
    )
    SimpleItemPickerSheet(
        show = showMemberPicker,
        title = tr("picker.member.title"),
        items = members.map { Triple(it.id, it.name, null) },
        selectedId = selectedMemberId,
        onSelect = { selectedMemberId = it },
        onDismiss = { showMemberPicker = false },
    )
}
