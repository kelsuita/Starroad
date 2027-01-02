package com.kelsuita.starroad.auto

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsControllerCompat
import com.google.android.accessibility.selecttospeak.SelectToSpeakService
import com.kelsuita.starroad.MainActivity
import com.kelsuita.starroad.data.DetailMediaAndFilterStore
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.repo.SaveDetailResult
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.AccountAllocation
import com.kelsuita.starroad.domain.AccountLinkRules
import com.kelsuita.starroad.domain.BalanceCalculator
import com.kelsuita.starroad.domain.DetailForm
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.sync.ReminderNotifications
import com.kelsuita.starroad.ui.AccountPickerSheet
import com.kelsuita.starroad.ui.ActionCapsule
import com.kelsuita.starroad.ui.AppBackHandler
import com.kelsuita.starroad.ui.AppBottomSheet
import com.kelsuita.starroad.ui.AppCardRadius
import com.kelsuita.starroad.ui.AppDialog
import com.kelsuita.starroad.ui.BookPickerSheet
import com.kelsuita.starroad.ui.Card
import com.kelsuita.starroad.ui.CategoryIconBadge
import com.kelsuita.starroad.ui.CategoryIcons
import com.kelsuita.starroad.ui.CategoryPickerSheet
import com.kelsuita.starroad.ui.ColoredSymbolBadge
import com.kelsuita.starroad.ui.DateTimePickerSheet
import com.kelsuita.starroad.ui.DetailCurrencySheet
import com.kelsuita.starroad.ui.DetailMemberPickerSheet
import com.kelsuita.starroad.ui.DetailTagPickerSheet
import com.kelsuita.starroad.ui.DialogActionRow
import com.kelsuita.starroad.ui.DialogTextButton
import com.kelsuita.starroad.ui.LocalModalBackdrop
import com.kelsuita.starroad.ui.SegmentedTypeRow
import com.kelsuita.starroad.ui.SettingsAccents
import com.kelsuita.starroad.ui.SheetTextField
import com.kelsuita.starroad.ui.SimpleItemPickerSheet
import com.kelsuita.starroad.ui.StarroadThemeHost
import com.kelsuita.starroad.ui.XiaoxingPreferentialDialog
import com.kelsuita.starroad.ui.expenseColor
import com.kelsuita.starroad.ui.iconBankCard
import com.kelsuita.starroad.ui.iconBook
import com.kelsuita.starroad.ui.iconChevronForward
import com.kelsuita.starroad.ui.iconClose
import com.kelsuita.starroad.ui.iconCycle
import com.kelsuita.starroad.ui.iconWallet
import com.kelsuita.starroad.ui.incomeColor
import com.kelsuita.starroad.ui.sheetMaxHeight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.QuickNotes
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.absoluteSquircleSurface
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Translucent host Activity presenting [AutoConfirmSheetHost] when launched directly (from Draft
 * Box or URL Scheme `/dialog`), sharing the exact same bottom-docked Miuix BottomSheet UI as
 * [AutoOverlayHost].
 */
class AutoConfirmActivity : ComponentActivity() {
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        val bookId = intent.getLongExtra(EXTRA_BOOK_ID, 1L)
        val initType = intent.getIntExtra(EXTRA_DETAIL_TYPE, 0).coerceIn(0, 3)
        val initAmountCents = intent.getLongExtra(EXTRA_AMOUNT_CENTS, 0L)
        val initTimeMs = intent.getLongExtra(EXTRA_TIME_MS, System.currentTimeMillis())
        val initBigId = intent.getLongExtra(EXTRA_BIG_ID, 0L)
        val initSmallId = intent.getLongExtra(EXTRA_SMALL_ID, 0L)
        val initAccountId = intent.getLongExtra(EXTRA_ACCOUNT_ID, 0L)
        val initAccount2Id = intent.getLongExtra(EXTRA_ACCOUNT2_ID, 0L)
        val initMultiAccounts = run {
            val ids = intent.getLongArrayExtra(EXTRA_MULTI_ACCOUNT_IDS)
            val amts = intent.getLongArrayExtra(EXTRA_MULTI_ACCOUNT_AMOUNTS)
            if (ids != null && amts != null && ids.size == amts.size && ids.size >= 2) {
                ids.indices.mapNotNull { idx ->
                    val aid = ids[idx]
                    val cents = amts[idx]
                    if (aid > 0L && cents > 0L) AccountAllocation(aid, cents) else null
                }
            } else {
                emptyList()
            }
        }
        val initTagId = intent.getLongExtra(EXTRA_TAG_ID, 0L)
        val initTagIds = intent.getLongArrayExtra(EXTRA_TAG_IDS)?.toList().orEmpty()
            .filter { it > 0L }
            .ifEmpty { if (initTagId > 0L) listOf(initTagId) else emptyList() }
        val initShopId = intent.getLongExtra(EXTRA_SHOP_ID, 0L)
        val initMemberId = intent.getLongExtra(EXTRA_MEMBER_ID, 0L)
        val initBx = intent.getIntExtra(EXTRA_BX, 0)
        val initIsNotInclude = intent.getBooleanExtra(EXTRA_IS_NOT_INCLUDE, false)
        val initIsReimbursement = intent.getBooleanExtra(EXTRA_IS_REIMBURSEMENT, false)
        val initIsPre = intent.getBooleanExtra(EXTRA_IS_PRE, false)
        val initCurrencyId = intent.getIntExtra(EXTRA_CURRENCY_ID, -1)
        val initPreferentialCents = intent.getLongExtra(EXTRA_PREFERENTIAL_CENTS, 0L)
        val initHandlingFeeCents = intent.getLongExtra(EXTRA_HANDLING_FEE_CENTS, 0L)
        val initOutIncludeHandlingFee = intent.getBooleanExtra(EXTRA_OUT_INCLUDE_FEE, true)
        val initInterestCents = intent.getLongExtra(EXTRA_INTEREST_CENTS, 0L)
        val initBorrowDateMs = intent.getLongExtra(EXTRA_BORROW_DATE_MS, 0L)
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
            StarroadThemeHost(
                appearance = appearance,
                forceBlurOff = true,
            ) { dark, _ ->
                LaunchedEffect(dark) {
                    WindowInsetsControllerCompat(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
                CompositionLocalProvider(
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
                            initMultiAccounts = initMultiAccounts,
                            initTagId = initTagId,
                            initTagIds = initTagIds,
                            initShopId = initShopId,
                            initMemberId = initMemberId,
                            initBx = initBx,
                            initIsNotInclude = initIsNotInclude,
                            initIsReimbursement = initIsReimbursement,
                            initIsPre = initIsPre,
                            initCurrencyId = initCurrencyId,
                            initPreferentialCents = initPreferentialCents,
                            initHandlingFeeCents = initHandlingFeeCents,
                            initOutIncludeHandlingFee = initOutIncludeHandlingFee,
                            initInterestCents = initInterestCents,
                            initBorrowDateMs = initBorrowDateMs,
                            initRemark = initRemark,
                            initImg = initImg,
                            ruleName = ruleName,
                            draftId = draftId,
                            enableCollapseBar = false,
                            onOpenDetailInApp = { detailId ->
                                val intent = Intent(this@AutoConfirmActivity, MainActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                    putExtra(ReminderNotifications.EXTRA_OPEN_ROUTE, "detail_edit:$detailId")
                                }
                                runCatching { startActivity(intent) }.getOrNull()
                                finish()
                            },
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
        const val EXTRA_MULTI_ACCOUNT_IDS = "multi_account_ids"
        const val EXTRA_MULTI_ACCOUNT_AMOUNTS = "multi_account_amounts"
        const val EXTRA_TAG_ID = "tag_id"
        const val EXTRA_TAG_IDS = "tag_ids"
        const val EXTRA_SHOP_ID = "shop_id"
        const val EXTRA_MEMBER_ID = "member_id"
        const val EXTRA_BX = "bx"
        const val EXTRA_IS_NOT_INCLUDE = "is_not_include"
        const val EXTRA_IS_REIMBURSEMENT = "is_reimbursement"
        const val EXTRA_IS_PRE = "is_pre"
        const val EXTRA_CURRENCY_ID = "currency_id"
        const val EXTRA_PREFERENTIAL_CENTS = "preferential_cents"
        const val EXTRA_HANDLING_FEE_CENTS = "handling_fee_cents"
        const val EXTRA_OUT_INCLUDE_FEE = "out_include_fee"
        const val EXTRA_INTEREST_CENTS = "interest_cents"
        const val EXTRA_BORROW_DATE_MS = "borrow_date_ms"
        const val EXTRA_REMARK = "remark"
        const val EXTRA_IMG = "img"
        const val EXTRA_RULE_NAME = "rule_name"
        const val EXTRA_DRAFT_ID = "draft_id"
    }
}

private enum class SheetDismissAction { CLOSE, COLLAPSE, SAVED }

/**
 * Official Miuix [AppBottomSheet] hosted inside a `Scaffold` (in [AutoOverlayHost] or
 * [AutoConfirmActivity]) for auto-accounting confirmation.
 *
 * Features:
 * - 3-way duplicate resolution gate (open existing detail in Starroad main app / continue fresh /
 *   delete existing & re-record) without losing the newly recognized candidate.
 * - Multi-tag (`DetailTagPickerSheet`), multi-account (`AccountPickerSheet`), multi-member
 *   (`DetailMemberPickerSheet`), swap transfer accounts, currency, discount, handling fee,
 *   borrow interest & due date, 3-state exclude, pre-record, and overlay-safe photo picking via
 *   [AutoImagePickerActivity].
 * - Book switching re-applies per-book merchant memory; validation errors show inline shake + haptic.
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
    initMultiAccounts: List<AccountAllocation> = emptyList(),
    initTagId: Long = 0L,
    initTagIds: List<Long> = emptyList(),
    channelTagId: Long = 0L,
    initShopId: Long = 0L,
    initMemberId: Long = 0L,
    initBx: Int = 0,
    initIsNotInclude: Boolean = false,
    initIsReimbursement: Boolean = false,
    initIsPre: Boolean = false,
    initCurrencyId: Int = -1,
    initPreferentialCents: Long = 0L,
    initHandlingFeeCents: Long = 0L,
    initOutIncludeHandlingFee: Boolean = true,
    initInterestCents: Long = 0L,
    initBorrowDateMs: Long = 0L,
    initRemark: String,
    initImg: String = "",
    ruleName: String,
    existingDetailId: Long = 0L,
    duplicateReason: String = "",
    draftId: String = "",
    enableCollapseBar: Boolean = false,
    outsideTouchSignal: Int = 0,
    externalCloseSignal: Int = 0,
    onCollapsedChanged: (Boolean) -> Unit = {},
    onOpenDetailInApp: (Long) -> Unit = {},
    onClose: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val masterRepo = remember(database) { MasterDataRepository(database) }

    var duplicateGateActive by remember(existingDetailId) { mutableStateOf(existingDetailId > 0L) }
    var existingDetail by remember(existingDetailId) { mutableStateOf<DetailEntity?>(null) }
    var deletingExisting by remember { mutableStateOf(false) }
    LaunchedEffect(existingDetailId, database) {
        if (existingDetailId > 0L) {
            existingDetail = withContext(Dispatchers.IO) { database.detailDao().getById(existingDetailId) }
        }
    }

    var selectedBookId by remember { mutableLongStateOf(bookId) }
    val books by remember(database) { database.bookDao().observeActive() }.collectAsState(initial = emptyList())
    val allAccounts by remember(database) { database.accountDao().observeActiveAccounts() }.collectAsState(initial = emptyList())
    val accounts = remember(allAccounts, selectedBookId) {
        AccountLinkRules.filterForBook(allAccounts, selectedBookId)
    }
    val accountGroups by remember(database) { database.accountDao().observeActiveGroups() }.collectAsState(initial = emptyList())
    val currencyList by remember(database) { database.currencyDao().observeActive() }.collectAsState(initial = emptyList())
    val currencies = remember(currencyList) { currencyList.associateBy { it.id.toInt() } }
    val bigCategories by remember(database, selectedBookId) { database.categoryDao().observeBig(selectedBookId) }.collectAsState(initial = emptyList())
    val smallCategories by remember(database, selectedBookId) { database.categoryDao().observeSmall(selectedBookId) }.collectAsState(initial = emptyList())
    val members by remember(database, selectedBookId) { database.memberDao().observeActive(selectedBookId) }.collectAsState(initial = emptyList())
    val tags by remember(database, selectedBookId) { database.tagDao().observeActive(selectedBookId) }.collectAsState(initial = emptyList())
    val tagGroups by remember(database, selectedBookId) { database.tagDao().observeActiveGroups(selectedBookId) }.collectAsState(initial = emptyList())
    val shops by remember(database, selectedBookId) { database.shopDao().observeActive(selectedBookId) }.collectAsState(initial = emptyList())

    val merchantRemarks = remember(initRemark) { AutoMemoryStore.loadMerchantRemarks(context, initRemark) }
    val showCommonCategories = remember { AutoTrackConfig.isShowCommonCategoryEnabled(context) }
    var collapseTipVisible by remember {
        mutableStateOf(enableCollapseBar && !AutoTrackConfig.isCollapseTipDismissed(context))
    }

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
    var multiAccounts by remember { mutableStateOf(initMultiAccounts) }
    var selectedMemberId by remember { mutableLongStateOf(initMemberId) }
    var memberSplits by remember { mutableStateOf<List<Pair<Long, Long>>>(emptyList()) }
    var selectedTagIds by remember {
        mutableStateOf(
            initTagIds.filter { it > 0L }.distinct().ifEmpty {
                if (initTagId > 0L) listOf(initTagId) else emptyList()
            },
        )
    }
    var selectedShopId by remember { mutableLongStateOf(initShopId) }
    var timeMs by remember { mutableLongStateOf(initTimeMs) }
    var bx by remember { mutableIntStateOf(initBx) }
    var isNotInclude by remember { mutableStateOf(initIsNotInclude) }
    var isReimbursement by remember { mutableStateOf(initIsReimbursement) }
    var isPre by remember { mutableStateOf(initIsPre) }
    var selectedCurrencyId by remember { mutableIntStateOf(initCurrencyId) }
    var activeChannelTagId by remember { mutableLongStateOf(channelTagId) }
    var overrideBookAmt by remember { mutableStateOf<Long?>(null) }
    var overrideAcc1Amt by remember { mutableStateOf<Long?>(null) }
    var overrideAcc2Amt by remember { mutableStateOf<Long?>(null) }
    var preferentialCents by remember { mutableLongStateOf(initPreferentialCents) }
    var handlingFeeCents by remember { mutableLongStateOf(initHandlingFeeCents) }
    var outIncludeHandlingFee by remember { mutableStateOf(initOutIncludeHandlingFee) }
    var interestCents by remember { mutableLongStateOf(initInterestCents) }
    var borrowDateMs by remember { mutableLongStateOf(initBorrowDateMs) }
    var userChangedCategory by remember { mutableStateOf(false) }

    // Inline error shake feedback
    var inlineError by remember { mutableStateOf<String?>(null) }
    var errorTrigger by remember { mutableIntStateOf(0) }
    val errorShakeX = remember { Animatable(0f) }
    LaunchedEffect(errorTrigger) {
        if (errorTrigger > 0) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            val offsets = listOf(-10f, 10f, -7f, 7f, -4f, 0f)
            for (x in offsets) {
                errorShakeX.animateTo(x, spring(stiffness = Spring.StiffnessHigh))
            }
        }
    }
    fun showInlineError(msg: String) {
        inlineError = msg
        errorTrigger += 1
    }

    // Re-apply per-book merchant memory after switching books
    var pendingBookMemorySyncId by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(pendingBookMemorySyncId, selectedBookId, smallCategories, tags, shops, members, accounts) {
        val targetBook = pendingBookMemorySyncId ?: return@LaunchedEffect
        if (selectedBookId != targetBook) return@LaunchedEffect
        if (smallCategories.isNotEmpty() && smallCategories.any { it.bookId != targetBook }) return@LaunchedEffect
        val mem = AutoMemoryStore.find(context, initRemark.ifBlank { remarkState.text.toString() }, detailType, targetBook)
        val typed = smallCategories.filter { it.detailType == detailType && it.isDeleted == 0 }
        val memSmall = mem?.let { m ->
            typed.firstOrNull { it.id == m.smallId } ?: typed.firstOrNull { it.name == m.smallName }
        }
        val fallbackSmall = memSmall ?: typed.firstOrNull()
        selectedSmallId = fallbackSmall?.id ?: 0L
        selectedBigId = fallbackSmall?.bigTypeId ?: 0L
        val activeTagIds = tags.mapTo(HashSet()) { it.id }
        selectedTagIds = mem?.effectiveTagIds.orEmpty().filter { it in activeTagIds }
        activeChannelTagId = 0L
        selectedShopId = mem?.shopId?.takeIf { sid -> shops.any { it.id == sid } } ?: 0L
        selectedMemberId = mem?.memberId?.takeIf { mid -> members.any { it.id == mid } }
            ?: members.firstOrNull { it.isDefault != 0 }?.id
            ?: members.firstOrNull()?.id
            ?: 0L
        memberSplits = emptyList()
        multiAccounts = emptyList()
        overrideBookAmt = null
        overrideAcc1Amt = null
        overrideAcc2Amt = null
        if (accounts.none { it.id == selectedAccountId }) {
            selectedAccountId = mem?.accountId?.takeIf { aid -> accounts.any { it.id == aid } }
                ?: accounts.firstOrNull()?.id
                ?: 0L
        }
        if (selectedAccount2Id > 0L && accounts.none { it.id == selectedAccount2Id }) {
            selectedAccount2Id = 0L
        }
        if (initCurrencyId < 0) selectedCurrencyId = -1
        pendingBookMemorySyncId = null
    }

    val directImagePickerLauncher = if (!enableCollapseBar) {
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
        if (selectedMemberId == 0L && memberSplits.isEmpty()) {
            selectedMemberId = members.firstOrNull { it.isDefault != 0 }?.id
                ?: members.firstOrNull()?.id
                ?: 0L
        }
    }

    var showBookPicker by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showAccountPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showBorrowDatePicker by remember { mutableStateOf(false) }
    var showMemberPicker by remember { mutableStateOf(false) }
    var showTagPicker by remember { mutableStateOf(false) }
    var showShopPicker by remember { mutableStateOf(false) }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var showPreferentialDialog by remember { mutableStateOf(false) }
    var showFeeDialog by remember { mutableStateOf(false) }
    var showInterestDialog by remember { mutableStateOf(false) }
    var showExcludeDialog by remember { mutableStateOf(false) }
    val feeInputState = rememberTextFieldState()
    val interestInputState = rememberTextFieldState()
    var pickingAccount2 by remember { mutableStateOf(false) }
    var amountsHidden by remember { mutableStateOf(false) }
    var showSheet by remember { mutableStateOf(false) }
    var collapsed by remember { mutableStateOf(false) }
    var dismissAction by remember { mutableStateOf(SheetDismissAction.CLOSE) }
    var savedMessage by remember { mutableStateOf("") }

    fun hasNestedPickerOpen(): Boolean =
        showCategoryPicker || showAccountPicker || showDatePicker || showBorrowDatePicker ||
            showMemberPicker || showTagPicker || showShopPicker || showBookPicker ||
            showCurrencyPicker || showPreferentialDialog || showFeeDialog ||
            showInterestDialog || showExcludeDialog

    fun dismissNestedPickers() {
        showCategoryPicker = false
        showAccountPicker = false
        showDatePicker = false
        showBorrowDatePicker = false
        showMemberPicker = false
        showTagPicker = false
        showShopPicker = false
        showBookPicker = false
        showCurrencyPicker = false
        showPreferentialDialog = false
        showFeeDialog = false
        showInterestDialog = false
        showExcludeDialog = false
    }

    LaunchedEffect(collapsed) { onCollapsedChanged(collapsed) }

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

    fun launchPhotoPicker() {
        if (enableCollapseBar) {
            dismissAction = SheetDismissAction.COLLAPSE
            showSheet = false
            AutoImagePickerActivity.launch(context) { rel ->
                scope.launch {
                    if (!rel.isNullOrBlank()) {
                        attachedImg = rel
                        Toast.makeText(context, tr("auto.photo_attached"), Toast.LENGTH_SHORT).show()
                    }
                    dismissAction = SheetDismissAction.CLOSE
                    collapsed = false
                    withFrameNanos { }
                    showSheet = true
                }
            }
        } else {
            directImagePickerLauncher?.launch("image/*")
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

    AppBackHandler(enabled = hasNestedPickerOpen()) {
        dismissNestedPickers()
    }

    val typedBigs = remember(bigCategories, detailType) { bigCategories.filter { it.detailType == detailType } }
    val typedSmalls = remember(smallCategories, detailType) { smallCategories.filter { it.detailType == detailType } }
    // Align with DetailCreatePage: pinned commonlyOrder first, then useCount DESC, sortOrder ASC
    val quickSmalls = remember(typedSmalls) {
        val cap = 12
        val pinned = typedSmalls.filter { it.commonlyOrder > 0 }.sortedBy { it.commonlyOrder }.take(cap)
        val remain = cap - pinned.size
        if (remain <= 0) {
            pinned
        } else {
            val pinnedIds = pinned.mapTo(HashSet()) { it.id }
            pinned + typedSmalls
                .filter { it.id !in pinnedIds }
                .sortedWith(compareByDescending<com.kelsuita.starroad.data.db.CategorySmallEntity> { it.useCount }.thenBy { it.sortOrder })
                .take(remain)
        }
    }
    val currentSmall = typedSmalls.firstOrNull { it.id == selectedSmallId } ?: typedSmalls.firstOrNull()
    val currentBig = typedBigs.firstOrNull { it.id == (currentSmall?.bigTypeId ?: selectedBigId) } ?: typedBigs.firstOrNull()
    val currentBook = books.firstOrNull { it.id == selectedBookId } ?: books.firstOrNull()
    val currentAcc = accounts.firstOrNull { it.id == selectedAccountId } ?: accounts.firstOrNull()
    val currentAcc2 = accounts.firstOrNull { it.id == selectedAccount2Id }
    val currentMember = members.firstOrNull { it.id == selectedMemberId }
    val currentShop = shops.firstOrNull { it.id == selectedShopId }
    val selectedTagNames = remember(tags, selectedTagIds) {
        val map = tags.associateBy { it.id }
        selectedTagIds.mapNotNull { map[it]?.name }
    }

    val effectiveCurrencyId = if (selectedCurrencyId >= 0) selectedCurrencyId else (currentBook?.currencyId ?: 0)
    val activeCurrencyCode = currencies[effectiveCurrencyId]?.code ?: "CNY"
    val activeCurrencySymbol = Money.currencySymbol(activeCurrencyCode)

    val accountBalances by androidx.compose.runtime.produceState<Map<Long, Long>>(emptyMap(), allAccounts, currencies, database) {
        if (allAccounts.isNotEmpty()) {
            value = withContext(Dispatchers.IO) {
                val all = database.detailDao().getAllActive()
                val plans = database.cyclePlanDao().getActive()
                BalanceCalculator.computeBalances(allAccounts, all, plans, currencies)
            }
        }
    }
    val parsedAmountCents = Money.yuanStringToCents(
        amountState.text.toString().replace(",", "").trim(),
    ) ?: 0L
    val requiredAccAmountCents = remember(parsedAmountCents, effectiveCurrencyId, currentAcc?.currencyId, currencies) {
        val accCurId = currentAcc?.currencyId ?: effectiveCurrencyId
        if (parsedAmountCents <= 0L || accCurId == effectiveCurrencyId) {
            parsedAmountCents
        } else {
            val fromRate = currencies[effectiveCurrencyId]?.rate?.takeIf { it > 0.0 } ?: 1.0
            val toRate = currencies[accCurId]?.rate?.takeIf { it > 0.0 } ?: 1.0
            Money.convert(parsedAmountCents, fromRate, toRate)
        }
    }
    val showInsufficientBalance = (detailType == 0 || detailType == 2) &&
        multiAccounts.size < 2 &&
        currentAcc != null &&
        currentAcc.type != 2 &&
        requiredAccAmountCents > 0L &&
        accountBalances.containsKey(currentAcc.id) &&
        (accountBalances[currentAcc.id] ?: 0L) < requiredAccAmountCents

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
    val dayOnlyFmt = remember { SimpleDateFormat("MM-dd", Locale.CHINA) }

    fun doSave() {
        val cents = Money.yuanStringToCents(amountState.text.toString().replace(",", "").trim()) ?: 0L
        if (saving) return
        if (cents <= 0L) {
            showInlineError(tr("detail.error.invalid_amount"))
            return
        }
        if (detailType in 2..3 && (currentAcc == null || currentAcc2 == null)) {
            showInlineError(tr("detail.error.missing_account"))
            return
        }
        inlineError = null
        saving = true
        scope.launch {
            try {
                val activeTagSet = tags.mapTo(HashSet()) { it.id }
                val cleanTagIds = selectedTagIds.filter { it in activeTagSet }.distinct()
                val form = DetailForm(
                    editId = null,
                    bookId = selectedBookId,
                    detailType = detailType,
                    source = 1,
                    amountCents = cents,
                    currencyId = effectiveCurrencyId,
                    overrideBookAmountCents = overrideBookAmt,
                    overrideAccountAmountCents = overrideAcc1Amt,
                    overrideAccount2AmountCents = overrideAcc2Amt,
                    timeMs = timeMs,
                    bigTypeId = currentBig?.id ?: 0L,
                    smallTypeId = currentSmall?.id ?: 0L,
                    smallTypeDetailType = currentSmall?.detailType ?: detailType,
                    accountId = currentAcc?.id ?: 0L,
                    account2Id = if (detailType in 2..3) (currentAcc2?.id ?: 0L) else 0L,
                    multiAccounts = if (detailType in 0..1 && multiAccounts.size >= 2) multiAccounts else emptyList(),
                    tagId = cleanTagIds.firstOrNull() ?: 0L,
                    tagIds = cleanTagIds,
                    shopId = currentShop?.id ?: 0L,
                    memberId = if (memberSplits.size >= 2) 0L else (currentMember?.id ?: 0L),
                    memberSplits = if (memberSplits.size >= 2) memberSplits else emptyList(),
                    preferentialCents = if (detailType == 0) preferentialCents else 0L,
                    handlingFeeCents = if (detailType == 2) handlingFeeCents else 0L,
                    outIncludeHandlingFee = outIncludeHandlingFee,
                    interestCents = if (detailType == 3) interestCents else 0L,
                    borrowDateMs = if (detailType == 3) borrowDateMs else 0L,
                    isPre = detailType in 0..1 && isPre,
                    bx = if (detailType == 0 && !isPre) bx else 0,
                    isReimbursement = isReimbursement,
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
                            tagIds = cleanTagIds,
                            excludedChannelTagId = activeChannelTagId,
                            merchantKeyText = initRemark.ifBlank { form.remark },
                            userChangedCategory = userChangedCategory,
                            detailId = res.primaryId,
                        )
                        if (draftId.isNotBlank()) {
                            AutoDraftManager.remove(context, draftId)
                        }
                        savedMessage = tr("common.saved")
                        SelectToSpeakService.refreshRunningInstance()
                        dismissAction = SheetDismissAction.SAVED
                        showSheet = false
                    }
                    is SaveDetailResult.ValidationFailed -> {
                        saving = false
                        showInlineError(tr(res.error.messageKey))
                    }
                }
            } catch (t: Throwable) {
                saving = false
                showInlineError(t.message ?: tr("common.error"))
            }
        }
    }

    fun doSaveDraft() {
        val cents = (Money.yuanStringToCents(amountState.text.toString().replace(",", "").trim()) ?: 0L)
            .coerceAtLeast(0L)
        val cleanTagIds = selectedTagIds.filter { it > 0L }.distinct()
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
                multiAccounts = if (detailType in 0..1 && multiAccounts.size >= 2) multiAccounts else emptyList(),
                tagId = cleanTagIds.firstOrNull() ?: 0L,
                tagIds = cleanTagIds,
                shopId = selectedShopId,
                memberId = selectedMemberId,
                bx = if (detailType == 0) bx else 0,
                isNotInclude = isNotInclude,
                isReimbursement = isReimbursement,
                isPre = detailType in 0..1 && isPre,
                currencyId = effectiveCurrencyId,
                preferentialCents = if (detailType == 0) preferentialCents else 0L,
                handlingFeeCents = if (detailType == 2) handlingFeeCents else 0L,
                outIncludeHandlingFee = outIncludeHandlingFee,
                interestCents = if (detailType == 3) interestCents else 0L,
                borrowDateMs = if (detailType == 3) borrowDateMs else 0L,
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
                    text = tr("auto.collapsed_hint"),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }

    val sheetTitle = when {
        duplicateGateActive -> tr("auto.duplicate_gate_title")
        ruleName.isNotBlank() -> ruleName
        else -> tr("more.auto_accounting")
    }

    AppBottomSheet(
        show = showSheet,
        title = sheetTitle,
        startAction = {
            IconButton(onClick = { requestClose() }) {
                Icon(iconClose, tr("common.close"), tint = MiuixTheme.colorScheme.onSurface)
            }
        },
        endAction = {
            if (!duplicateGateActive) {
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
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
                )
                .padding(top = inner.calculateTopPadding(), bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (duplicateGateActive) {
                // Dedicated 3-way Duplicate Resolution Gate
                val ex = existingDetail
                val exCurrency = currencies[ex?.currencyId ?: 0]?.code ?: activeCurrencyCode
                val exAmtCents = ex?.let { if (it.currencyAmountCents != 0L) abs(it.currencyAmountCents) else abs(it.amountCents) }
                    ?: initAmountCents
                val exCatLabel = ex?.smallTypeName?.takeIf { it.isNotBlank() }
                    ?: ex?.bigTypeName?.takeIf { it.isNotBlank() }
                    ?: typeTabs.getOrElse(ex?.detailType ?: detailType) { typeTabs[0] }
                val exAccName = ex?.accountId?.let { id -> allAccounts.firstOrNull { it.id == id }?.name }.orEmpty()

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = AppCardRadius,
                    insideMargin = PaddingValues(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = tr("auto.duplicate_gate_summary"),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.error,
                        )
                        if (duplicateReason.isNotBlank()) {
                            Text(
                                text = tr("auto.duplicate_reason_label", duplicateReason),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = exCatLabel,
                                    style = MiuixTheme.textStyles.headline2,
                                    color = MiuixTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = listOfNotNull(
                                        ex?.timeMs?.let { dateFmt.format(Date(it)) },
                                        exAccName.takeIf { it.isNotBlank() },
                                        ex?.remark?.takeIf { it.isNotBlank() },
                                    ).joinToString(" · "),
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = Money.format(exAmtCents, exCurrency),
                                style = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.Bold),
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                // 3-way actions: Primary "打开原明细" (jumps to main app), "继续记一笔", "删除旧单并重记"
                Button(
                    onClick = { onOpenDetailInApp(existingDetailId) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(tr("auto.duplicate_open_detail"), color = MiuixTheme.colorScheme.onPrimary)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(
                        text = tr("auto.duplicate_continue_new"),
                        onClick = { duplicateGateActive = false },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = tr("auto.duplicate_delete_rerecord"),
                        enabled = !deletingExisting,
                        onClick = {
                            if (deletingExisting) return@TextButton
                            deletingExisting = true
                            scope.launch {
                                runCatching {
                                    DetailRepository(database).softDeleteDetails(listOf(existingDetailId))
                                }.onSuccess {
                                    SelectToSpeakService.refreshRunningInstance()
                                    Toast.makeText(context, tr("auto.duplicate_deleted_old"), Toast.LENGTH_SHORT).show()
                                    duplicateGateActive = false
                                }.onFailure {
                                    Toast.makeText(context, it.message ?: tr("common.error"), Toast.LENGTH_SHORT).show()
                                }
                                deletingExisting = false
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                // Normal confirmation form
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sheetMaxHeight(0.62f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // First-time collapse guide tip
                    if (collapseTipVisible) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = tr("auto.collapse_tip"),
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = iconClose,
                                    contentDescription = tr("common.close"),
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            collapseTipVisible = false
                                            AutoTrackConfig.setCollapseTipDismissed(context, true)
                                        },
                                )
                            }
                        }
                    }

                    // Inline validation error with shake animation
                    if (!inlineError.isNullOrBlank()) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset { IntOffset(errorShakeX.value.roundToInt(), 0) },
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = inlineError.orEmpty(),
                                style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                                color = MiuixTheme.colorScheme.error,
                            )
                        }
                    }

                    // 0.5 Book switcher when multiple books exist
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
                        onSelect = { next ->
                            detailType = next
                            inlineError = null
                            if (next !in 0..1) {
                                multiAccounts = emptyList()
                                isPre = false
                                bx = 0
                            }
                        },
                        insideCard = true,
                    )

                    // 2. Category + direct system-keyboard Amount card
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
                                if (detailType in 0..1) {
                                    CategoryIconBadge(
                                        icon = currentSmall?.icon?.takeIf { it.isNotBlank() } ?: currentBig?.icon,
                                        name = currentSmall?.name ?: currentBig?.name.orEmpty(),
                                        bigName = currentBig?.name,
                                        detailType = detailType,
                                        tint = currentSmall?.tint?.takeIf { it != 0 } ?: currentBig?.tint ?: 0,
                                        sizeDp = 38,
                                        iconSizeDp = 20,
                                        cornerDp = 11,
                                    )
                                } else {
                                    ColoredSymbolBadge(
                                        icon = CategoryIcons.resolve(
                                            iconKey = currentSmall?.icon ?: currentBig?.icon,
                                            smallName = currentSmall?.name,
                                            bigName = currentBig?.name,
                                            detailType = detailType,
                                        ),
                                        color = if (detailType == 2) SettingsAccents.Blue else SettingsAccents.Purple,
                                        sizeDp = 38,
                                        iconSizeDp = 20,
                                        cornerDp = 11,
                                    )
                                }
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
                                    text = activeCurrencySymbol,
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

                    // 3. Quick category capsules grid (frequency-sorted, controlled by setting)
                    if (showCommonCategories && detailType in 0..1 && quickSmalls.isNotEmpty()) {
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

                    // 4. Account card (single / multi-account split / dual transfer with swap)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = AppCardRadius,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        val acc1Label = if (detailType in 0..1 && multiAccounts.size >= 2) {
                            tr("detail.create.multi_account_count", multiAccounts.size)
                        } else {
                            currentAcc?.name ?: tr("detail.create.account_pick")
                        }
                        BasicComponent(
                            title = if (detailType in 2..3) tr("detail.create.account_from") else tr("detail.create.account"),
                            startAction = {
                                ColoredSymbolBadge(iconWallet, SettingsAccents.Blue, sizeDp = 30, iconSizeDp = 16, cornerDp = 8)
                            },
                            endActions = {
                                Text(
                                    text = acc1Label,
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                )
                                if (detailType in 2..3) {
                                    Spacer(Modifier.width(4.dp))
                                    IconButton(
                                        onClick = {
                                            val old1 = currentAcc?.id ?: selectedAccountId
                                            val old2 = currentAcc2?.id ?: selectedAccount2Id
                                            selectedAccountId = old2
                                            selectedAccount2Id = old1
                                        },
                                    ) {
                                        Icon(
                                            imageVector = iconCycle,
                                            contentDescription = tr("auto.swap_accounts"),
                                            tint = MiuixTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            },
                            onClick = {
                                pickingAccount2 = false
                                showAccountPicker = true
                            },
                        )
                        if (showInsufficientBalance) {
                            val acc = currentAcc!!
                            val accCode = currencies[acc.currencyId]?.code ?: "CNY"
                            val balStr = Money.format(accountBalances[acc.id] ?: 0L, accCode)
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

                    // 5. Remark input + per-merchant history remark quick chips
                    SheetTextField(
                        state = remarkState,
                        label = tr("detail.create.remark_hint"),
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (merchantRemarks.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            merchantRemarks.take(8).forEach { rmk ->
                                ActionCapsule(
                                    label = rmk,
                                    selected = remarkState.text.toString() == rmk,
                                    onClick = { remarkState.setTextAndPlaceCursorAtEnd(rmk) },
                                )
                            }
                        }
                    }

                    // 6. Rich Attribute & Financial Capsules Row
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
                        if (currencyList.size > 1) {
                            ActionCapsule(
                                label = activeCurrencyCode,
                                selected = effectiveCurrencyId != (currentBook?.currencyId ?: 0),
                                onClick = { showCurrencyPicker = true },
                            )
                        }
                        if (members.isNotEmpty()) {
                            val memberLabel = when {
                                memberSplits.size >= 2 -> tr("detail.member.split_count", memberSplits.size)
                                currentMember != null -> currentMember.name
                                else -> tr("detail.create.chip_member")
                            }
                            ActionCapsule(
                                label = memberLabel,
                                selected = memberSplits.size >= 2 || selectedMemberId > 0L,
                                onClick = { showMemberPicker = true },
                            )
                        }
                        if (tags.isNotEmpty()) {
                            val tagLabel = when {
                                selectedTagNames.size >= 2 -> "${selectedTagNames.first()} +${selectedTagNames.size - 1}"
                                selectedTagNames.size == 1 -> selectedTagNames.first()
                                else -> tr("detail.create.chip_tag")
                            }
                            ActionCapsule(
                                label = tagLabel,
                                selected = selectedTagNames.isNotEmpty(),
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
                                label = if (preferentialCents > 0L) {
                                    tr("detail.create.chip_discount_val", Money.format(preferentialCents, activeCurrencyCode, showSymbol = false))
                                } else {
                                    tr("detail.create.chip_discount")
                                },
                                selected = preferentialCents > 0L,
                                onClick = { showPreferentialDialog = true },
                            )
                            ActionCapsule(
                                label = tr(if (bx == 1) "detail.create.chip_bx_pending" else "detail.create.chip_bx"),
                                selected = bx == 1,
                                onClick = {
                                    if (!isPre) bx = if (bx == 1) 0 else 1
                                },
                            )
                        }
                        if (detailType == 2) {
                            ActionCapsule(
                                label = if (handlingFeeCents != 0L) {
                                    tr("detail.create.chip_fee_val", Money.format(abs(handlingFeeCents), activeCurrencyCode, showSymbol = false))
                                } else {
                                    tr("detail.create.chip_fee")
                                },
                                selected = handlingFeeCents != 0L,
                                onClick = {
                                    feeInputState.setTextAndPlaceCursorAtEnd(
                                        if (handlingFeeCents != 0L) Money.format(abs(handlingFeeCents), showSymbol = false, grouping = false) else "",
                                    )
                                    showFeeDialog = true
                                },
                            )
                        }
                        if (detailType == 3) {
                            ActionCapsule(
                                label = if (interestCents > 0L) {
                                    tr("detail.create.chip_interest_val", Money.format(interestCents, activeCurrencyCode, showSymbol = false))
                                } else {
                                    tr("detail.create.chip_interest")
                                },
                                selected = interestCents > 0L,
                                onClick = {
                                    interestInputState.setTextAndPlaceCursorAtEnd(
                                        if (interestCents > 0L) Money.format(interestCents, showSymbol = false, grouping = false) else "",
                                    )
                                    showInterestDialog = true
                                },
                            )
                            ActionCapsule(
                                label = if (borrowDateMs > 0L) {
                                    dayOnlyFmt.format(Date(borrowDateMs))
                                } else {
                                    tr("detail.create.chip_borrow_date")
                                },
                                selected = borrowDateMs > 0L,
                                onClick = { showBorrowDatePicker = true },
                            )
                        }
                        if (detailType in 0..1) {
                            ActionCapsule(
                                label = tr(if (detailType == 0) "detail.create.chip_payable" else "detail.create.chip_receivable"),
                                selected = isPre,
                                onClick = {
                                    isPre = !isPre
                                    if (isPre) bx = 0
                                },
                            )
                        }
                        val excludeLabel = when {
                            isNotInclude && isReimbursement -> tr("detail.list.pill_not_include_budget")
                            isNotInclude -> tr("detail.list.pill_not_include")
                            isReimbursement -> tr("detail.list.pill_not_budget")
                            else -> tr("detail.create.chip_not_include")
                        }
                        ActionCapsule(
                            label = excludeLabel,
                            selected = isNotInclude || isReimbursement,
                            onClick = { showExcludeDialog = true },
                        )
                        ActionCapsule(
                            label = if (attachedImg.isNotBlank()) tr("auto.photo_clear") else tr("auto.photo_add"),
                            selected = attachedImg.isNotBlank(),
                            onClick = {
                                if (attachedImg.isNotBlank()) {
                                    attachedImg = ""
                                } else {
                                    launchPhotoPicker()
                                }
                            },
                        )
                    }
                }

                // 7. Bottom primary Save button (keeping Starroad's single primary button layout)
                Button(
                    onClick = { doSave() },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                }
            }
        }
    }

    // Stacked Miuix pickers & dialogs (always kept composed outside lazy containers)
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
            if (picked.id != selectedBookId) {
                selectedBookId = picked.id
                pendingBookMemorySyncId = picked.id
            }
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
        canMulti = !pickingAccount2 && detailType in 0..1,
        totalAmountCents = parsedAmountCents,
        initialMulti = multiAccounts,
        onSelectSingle = { acc ->
            if (pickingAccount2) {
                selectedAccount2Id = acc.id
            } else {
                selectedAccountId = acc.id
                multiAccounts = emptyList()
            }
        },
        onConfirmMulti = { list ->
            multiAccounts = list
            if (list.isNotEmpty()) {
                selectedAccountId = list.first().accountId
                amountState.setTextAndPlaceCursorAtEnd(
                    String.format(Locale.ROOT, "%.2f", list.sumOf { it.amountCents } / 100.0),
                )
            }
        },
        onDismiss = { showAccountPicker = false },
    )
    DateTimePickerSheet(
        show = showDatePicker,
        initialTimeMs = timeMs,
        onConfirm = { picked -> timeMs = picked },
        onDismiss = { showDatePicker = false },
    )
    DateTimePickerSheet(
        show = showBorrowDatePicker,
        initialTimeMs = if (borrowDateMs > 0L) borrowDateMs else timeMs,
        onConfirm = { picked -> borrowDateMs = picked },
        onDismiss = { showBorrowDatePicker = false },
    )
    val defaultTagMulti = remember(context) { PreferencesStore(context).accountingSettings().tagDefaultMulti }
    DetailTagPickerSheet(
        show = showTagPicker,
        tags = tags,
        tagGroups = tagGroups,
        selectedIds = selectedTagIds,
        multiSelect = defaultTagMulti || selectedTagIds.size >= 2,
        masterRepo = masterRepo,
        bookId = selectedBookId,
        onShowNotice = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() },
        onConfirm = { picked -> selectedTagIds = picked },
        onDismiss = { showTagPicker = false },
    )
    DetailMemberPickerSheet(
        show = showMemberPicker,
        members = members,
        selectedMemberId = selectedMemberId,
        memberSplits = memberSplits,
        totalCents = parsedAmountCents,
        currencyCode = activeCurrencyCode,
        onSelectSingle = { id ->
            selectedMemberId = id
            memberSplits = emptyList()
        },
        onSaveMultiSplit = { splits ->
            memberSplits = splits
            selectedMemberId = if (splits.size == 1) splits.first().first else 0L
        },
        onDismiss = { showMemberPicker = false },
    )
    SimpleItemPickerSheet(
        show = showShopPicker,
        title = tr("picker.shop.title"),
        items = shops.map { Triple(it.id, it.name, null) },
        selectedId = selectedShopId,
        onSelect = { selectedShopId = it },
        onDismiss = { showShopPicker = false },
    )
    DetailCurrencySheet(
        show = showCurrencyPicker,
        detailType = detailType,
        currentCurrencyId = effectiveCurrencyId,
        currentAmountCents = parsedAmountCents,
        bookCurrencyId = currentBook?.currencyId ?: 0,
        account1CurrencyId = currentAcc?.currencyId ?: 0,
        account2CurrencyId = currentAcc2?.currencyId ?: 0,
        currencies = currencies,
        initialBookAmountCents = overrideBookAmt,
        initialAccount1AmountCents = overrideAcc1Amt,
        initialAccount2AmountCents = overrideAcc2Amt,
        onSave = { curId, amtCents, bOv, a1Ov, a2Ov ->
            selectedCurrencyId = curId
            if (amtCents > 0L) {
                amountState.setTextAndPlaceCursorAtEnd(String.format(Locale.ROOT, "%.2f", amtCents / 100.0))
            }
            overrideBookAmt = bOv
            overrideAcc1Amt = a1Ov
            overrideAcc2Amt = a2Ov
            showCurrencyPicker = false
        },
        onDismiss = { showCurrencyPicker = false },
    )
    XiaoxingPreferentialDialog(
        show = showPreferentialDialog,
        actualAmountCents = parsedAmountCents,
        initialPreferentialCents = preferentialCents,
        currencyCode = activeCurrencyCode,
        onConfirm = { pref ->
            preferentialCents = pref
            showPreferentialDialog = false
        },
        onInvalidRaw = {
            Toast.makeText(context, tr("detail.create.discount_raw_invalid"), Toast.LENGTH_SHORT).show()
        },
        onDismiss = { showPreferentialDialog = false },
    )
    AppDialog(
        show = showFeeDialog,
        title = tr("detail.create.chip_fee"),
        onDismissRequest = { showFeeDialog = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetTextField(
                state = feeInputState,
                label = tr("detail.create.fee_hint"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            SwitchPreference(
                title = tr("detail.create.fee_include_out"),
                checked = outIncludeHandlingFee,
                onCheckedChange = { outIncludeHandlingFee = it },
            )
            DialogActionRow(
                onDismiss = { showFeeDialog = false },
                onConfirm = {
                    handlingFeeCents = Money.yuanStringToCents(feeInputState.text.toString().trim()) ?: 0L
                    showFeeDialog = false
                },
            )
        }
    }
    AppDialog(
        show = showInterestDialog,
        title = tr("detail.create.chip_interest"),
        onDismissRequest = { showInterestDialog = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetTextField(
                state = interestInputState,
                label = tr("detail.create.interest_hint"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            DialogActionRow(
                onDismiss = { showInterestDialog = false },
                onConfirm = {
                    interestCents = (Money.yuanStringToCents(interestInputState.text.toString().trim()) ?: 0L)
                        .coerceAtLeast(0L)
                    showInterestDialog = false
                },
            )
        }
    }
    AppDialog(
        show = showExcludeDialog,
        title = tr("detail.create.chip_not_include"),
        onDismissRequest = { showExcludeDialog = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SwitchPreference(
                title = tr("detail.list.pill_not_include"),
                checked = isNotInclude,
                onCheckedChange = { isNotInclude = it },
            )
            SwitchPreference(
                title = tr("detail.list.pill_not_budget"),
                checked = isReimbursement,
                onCheckedChange = { isReimbursement = it },
            )
            DialogTextButton(
                text = tr("common.confirm"),
                onClick = { showExcludeDialog = false },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
