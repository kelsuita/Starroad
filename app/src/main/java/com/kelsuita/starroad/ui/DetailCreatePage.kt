package com.kelsuita.starroad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelsuita.starroad.auto.vector.CategoryVectorEngine
import com.kelsuita.starroad.auto.vector.VectorConfig
import com.kelsuita.starroad.data.AccountingSettings
import com.kelsuita.starroad.data.DetailActionIds
import android.Manifest
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.kelsuita.starroad.data.DetailActionOption
import com.kelsuita.starroad.data.DetailMediaAndFilterStore
import com.kelsuita.starroad.data.RestartResetKeys
import java.io.File
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.AccountGroupEntity
import com.kelsuita.starroad.data.db.AppConfigEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CategoryVectorEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.CyclePlanEntity
import com.kelsuita.starroad.data.db.DetailEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.db.TagGroupEntity
import com.kelsuita.starroad.data.db.TemplateEntity
import com.kelsuita.starroad.data.repo.CycleRepository
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.repo.MasterDataRules
import com.kelsuita.starroad.data.repo.SaveDetailResult
import com.kelsuita.starroad.data.repo.SplitDetailResult
import com.kelsuita.starroad.data.repo.TemplateRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.AccountAllocation
import com.kelsuita.starroad.domain.AccountLinkRules
import com.kelsuita.starroad.domain.CalculatorEngine
import com.kelsuita.starroad.domain.CycleEngine
import com.kelsuita.starroad.domain.CalculatorState
import com.kelsuita.starroad.domain.DetailForm
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.TagCodec
import com.kelsuita.starroad.domain.RefundDraft
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.glassPress
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.material.GlassCapsule
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

private data class DetailCreateFormSnapshot(
    val bookId: Long,
    val detailType: Int,
    val amountExpression: String,
    val selectedBigId: Long,
    val selectedSmallId: Long,
    val selectedAccountId: Long,
    val selectedAccount2Id: Long,
    val multiAccounts: List<AccountAllocation>,
    val currencyId: Int,
    val overrideBookAmountCents: Long?,
    val overrideAccountAmountCents: Long?,
    val overrideAccount2AmountCents: Long?,
    val timeMs: Long,
    val borrowDateMs: Long,
    val selectedTagIds: List<Long>,
    val selectedShopId: Long,
    val selectedMemberId: Long,
    val memberSplits: List<Pair<Long, Long>>,
    val attachedImagePath: String?,
    val locationId: Long,
    val preferentialCents: Long,
    val handlingFeeCents: Long,
    val outIncludeHandlingFee: Boolean,
    val interestCents: Long,
    val isPre: Boolean,
    val bx: Int,
    val isReimbursement: Boolean,
    val isNotInclude: Boolean,
    val refunds: List<RefundDraft>,
    val remark: String,
)

@Composable
internal fun DetailCreatePage(
    editDetailId: Long?,
    initialDateMs: Long?,
    initialAccountId: Long? = null,
    initialAccount2Id: Long? = null,
    initialDetailType: Int? = null,
    initialSmallTypeName: String? = null,
    initialIsPre: Boolean = false,
    initialBx: Boolean = false,
    templateId: Long? = null,
    templates: List<TemplateEntity> = emptyList(),
    templateRepository: TemplateRepository? = null,
    onOpenTemplateList: () -> Unit = {},
    accountingSettings: AccountingSettings = AccountingSettings(),
    showRecordTime: Boolean = true,
    onOpenInstallmentPlans: () -> Unit = {},
    cycleRepository: CycleRepository? = null,
    currentBook: BookEntity?,
    books: List<BookEntity>,
    accounts: List<AccountEntity>,
    accountGroups: List<AccountGroupEntity>,
    balances: Map<Long, Long>,
    currencies: Map<Int, CurrencyEntity>,
    bigCategories: List<CategoryBigEntity>,
    smallCategories: List<CategorySmallEntity>,
    tags: List<TagEntity>,
    tagGroups: List<TagGroupEntity> = emptyList(),
    shops: List<ShopEntity>,
    members: List<MemberEntity>,
    defaultAccountId: Long,
    categoryDefaultsJson: String? = null,
    amountsHidden: Boolean,
    onToggleAmountsHidden: () -> Unit,
    onSwitchBook: (Long) -> Unit,
    detailRepository: DetailRepository,
    masterRepo: MasterDataRepository? = null,
    onOpenCategoryManage: ((Int) -> Unit)? = null,
    onOpenTagManage: (() -> Unit)? = null,
    onOpenLink: ((Long, Long?) -> Unit)? = null,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val appContext = LocalContext.current.applicationContext
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val contentBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()
    val bookPopupAnchor = rememberGlassPopupAnchor()
    val bookPillInteraction = remember { MutableInteractionSource() }
    var showBookPopup by remember(blurActive) { mutableStateOf(false) }
    var pendingBookId by remember { mutableStateOf<Long?>(null) }

    var loadedSystemDetail by remember { mutableStateOf<DetailEntity?>(null) }
    var isEditingLoaded by remember { mutableStateOf(editDetailId == null) }

    var selectedBookId by rememberSaveable(editDetailId) {
        mutableLongStateOf(currentBook?.id ?: books.firstOrNull()?.id ?: 1L)
    }
    val activeBook = remember(books, selectedBookId, currentBook) {
        books.firstOrNull { it.id == selectedBookId } ?: currentBook ?: books.firstOrNull()
    }
    val activeBookId = activeBook?.id ?: selectedBookId.takeIf { it > 0L } ?: 1L
    val activeBookName = activeBook?.name ?: tr("common.default_book")
    val db = remember(appContext) { StarroadDatabase.getInstance(appContext) }
    val usesExternalBookStreams = activeBookId == (currentBook?.id ?: 0L)
    val localBigCategories by remember(db, activeBookId, usesExternalBookStreams) {
        if (usesExternalBookStreams) flowOf(emptyList()) else db.categoryDao().observeBig(activeBookId)
    }.collectAsState(emptyList())
    val localSmallCategories by remember(db, activeBookId, usesExternalBookStreams) {
        if (usesExternalBookStreams) flowOf(emptyList()) else db.categoryDao().observeSmall(activeBookId)
    }.collectAsState(emptyList())
    val localTags by remember(db, activeBookId, usesExternalBookStreams) {
        if (usesExternalBookStreams) flowOf(emptyList()) else db.tagDao().observeActive(activeBookId)
    }.collectAsState(emptyList())
    val localTagGroups by remember(db, activeBookId, usesExternalBookStreams) {
        if (usesExternalBookStreams) flowOf(emptyList()) else db.tagDao().observeActiveGroups(activeBookId)
    }.collectAsState(emptyList())
    val localShops by remember(db, activeBookId, usesExternalBookStreams) {
        if (usesExternalBookStreams) flowOf(emptyList()) else db.shopDao().observeActive(activeBookId)
    }.collectAsState(emptyList())
    val localMembers by remember(db, activeBookId, usesExternalBookStreams) {
        if (usesExternalBookStreams) flowOf(emptyList()) else db.memberDao().observeActive(activeBookId)
    }.collectAsState(emptyList())
    val localTemplates by remember(db, activeBookId, usesExternalBookStreams) {
        if (usesExternalBookStreams) flowOf(emptyList()) else db.templateDao().observeByBook(activeBookId)
    }.collectAsState(emptyList())

    val activeBigCategories = if (usesExternalBookStreams) bigCategories else localBigCategories
    val activeSmallCategories = if (usesExternalBookStreams) smallCategories else localSmallCategories
    val activeTags = if (usesExternalBookStreams) tags else localTags
    val activeTagGroups = if (usesExternalBookStreams) tagGroups else localTagGroups
    val activeShops = if (usesExternalBookStreams) shops else localShops
    val activeMembers = if (usesExternalBookStreams) members else localMembers
    val activeTemplates = if (usesExternalBookStreams) templates else localTemplates

    var detailType by rememberSaveable {
        mutableIntStateOf(
            if (editDetailId == null) (initialDetailType ?: accountingSettings.initialDetailType).coerceIn(0, 3) else 0,
        )
    } // 0..3
    var calcState by rememberSaveable(
        stateSaver = androidx.compose.runtime.saveable.Saver(
            save = { it.expression },
            restore = { CalculatorState(it) },
        ),
    ) { mutableStateOf(CalculatorState("0")) }
    var showOperators by rememberSaveable { mutableStateOf(accountingSettings.keypadShowOperatorsByDefault) }
    var calcMode by rememberSaveable { mutableStateOf(false) }

    var selectedBigId by rememberSaveable { mutableLongStateOf(0L) }
    var selectedSmallId by rememberSaveable { mutableLongStateOf(0L) }
    var selectedAccountId by rememberSaveable { mutableLongStateOf(0L) }
    var selectedAccount2Id by rememberSaveable { mutableLongStateOf(0L) }
    var multiAccounts by remember { mutableStateOf<List<AccountAllocation>>(emptyList()) }
    var currencyId by rememberSaveable { mutableIntStateOf(activeBook?.currencyId ?: 0) }
    var overrideBookAmountCents by remember { mutableStateOf<Long?>(null) }
    var overrideAccountAmountCents by remember { mutableStateOf<Long?>(null) }
    var overrideAccount2AmountCents by remember { mutableStateOf<Long?>(null) }
    var timeMs by rememberSaveable { mutableLongStateOf(initialDateMs ?: System.currentTimeMillis()) }
    var borrowDateMs by rememberSaveable { mutableLongStateOf(0L) }
    var selectedTagIds by rememberSaveable { mutableStateOf<List<Long>>(emptyList()) }
    var selectedShopId by rememberSaveable { mutableLongStateOf(0L) }
    var selectedMemberId by rememberSaveable { mutableLongStateOf(0L) }
    var memberSplits by remember { mutableStateOf<List<Pair<Long, Long>>>(emptyList()) }
    var attachedImagePath by rememberSaveable { mutableStateOf<String?>(null) }
    var locationId by rememberSaveable { mutableLongStateOf(0L) }
    var locationAddress by rememberSaveable { mutableStateOf<String?>(null) }
    var loadedLinkId by remember { mutableLongStateOf(0L) }
    var isInstallmentDetail by remember { mutableStateOf(false) }
    var linkedGroupItems by remember { mutableStateOf<List<DetailEntity>>(emptyList()) }
    var showLinkedGroupSheet by remember { mutableStateOf(false) }
    var showLocationMenu by remember { mutableStateOf(false) }
    var showSplitDialog by remember { mutableStateOf(false) }
    var splitTargetCents by remember { mutableLongStateOf(0L) }
    var splitSubmitting by remember { mutableStateOf(false) }
    val splitRows = remember { List(6) { TextFieldState("") to TextFieldState("") } }
    var splitRowCount by remember { mutableIntStateOf(2) }
    var showInstallmentSheet by remember { mutableStateOf(false) }
    val instCountState = rememberTextFieldState("12")
    val instFeeState = rememberTextFieldState()
    var instBillType by remember { mutableStateOf(false) }
    var preferentialCents by rememberSaveable { mutableLongStateOf(0L) }
    var handlingFeeCents by rememberSaveable { mutableLongStateOf(0L) }
    var outIncludeHandlingFee by rememberSaveable { mutableStateOf(true) }
    var interestCents by rememberSaveable { mutableLongStateOf(0L) }
    var showHandlingFeeDialog by remember { mutableStateOf(false) }
    var showInterestDialog by remember { mutableStateOf(false) }
    var showBorrowDateMenu by remember { mutableStateOf(false) }
    var rememberedRefundAccountId by remember { mutableLongStateOf(0L) }
    LaunchedEffect(detailType) {
        if (detailType in 0..1) {
            val key = if (detailType == 1) "refund_account_income" else "refund_account_speeding"
            val raw = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                StarroadDatabase.getInstance(appContext).appConfigDao().get(key)
            }
            rememberedRefundAccountId = raw?.toLongOrNull() ?: 0L
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = DetailMediaAndFilterStore.copyAndCompressBillImage(
                context = appContext,
                uri = uri,
                qualityMode = accountingSettings.billImageQuality,
            )
            if (saved != null) {
                attachedImagePath = saved
                onShowNotice(tr("detail.create.image_added"))
            } else {
                onShowNotice(tr("detail.create.image_failed"))
            }
        }
    }

    fun fetchAndSaveLocation() {
        scope.launch {
            val loc = DetailMediaAndFilterStore.resolveCurrentLocation(appContext)
            if (loc == null) {
                onShowNotice(tr("detail.create.location_unavailable"))
                return@launch
            }
            val savedLocId = detailRepository.saveLocation(loc.latitude, loc.longitude, loc.address)
            locationId = savedLocId
            locationAddress = loc.address
            onShowNotice(tr("detail.create.location_saved", loc.address))
        }
    }

    val locationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) fetchAndSaveLocation() else onShowNotice(tr("detail.create.location_denied"))
    }
    var isPre by rememberSaveable { mutableStateOf(if (editDetailId == null) initialIsPre else false) }
    var bx by rememberSaveable {
        mutableIntStateOf(
            if (editDetailId == null && initialBx && !initialIsPre && (initialDetailType ?: accountingSettings.initialDetailType) == 0) 1 else 0,
        )
    }
    var isReimbursement by rememberSaveable { mutableStateOf(false) }
    var isNotInclude by rememberSaveable { mutableStateOf(false) }
    var refunds by remember { mutableStateOf<List<RefundDraft>>(emptyList()) }
    val remarkState = rememberTextFieldState()

    // Picker dialog states
    var showBookPicker by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showAccountPicker by remember { mutableStateOf(false) }
    var pickingAccount2 by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var datePickerInitialTab by remember { mutableIntStateOf(0) }
    var pickingBorrowDate by remember { mutableStateOf(false) }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var showTagPicker by remember { mutableStateOf(false) }
    var showShopPicker by remember { mutableStateOf(false) }
    var showMemberPicker by remember { mutableStateOf(false) }
    var showDiscountDialog by remember { mutableStateOf(false) }
    var showIncludeDialog by remember { mutableStateOf(false) }
    var showCancelBxConfirm by remember { mutableStateOf(false) }
    val handlingFeeInput = rememberTextFieldState()
    val interestInput = rememberTextFieldState()
    var handlingFeeDiscount by remember { mutableStateOf(false) }
    var inclHandlingFee by remember { mutableStateOf(true) }
    var showRefundListSheet by remember { mutableStateOf(false) }
    var showRefundEditorSheet by remember { mutableStateOf(false) }
    var editingRefundIndex by remember { mutableIntStateOf(-1) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showTemplateSheet by remember { mutableStateOf(false) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    val templateNameInput = rememberTextFieldState()

    fun applyTemplate(tpl: TemplateEntity) {
        detailType = tpl.detailType.coerceIn(0, 3)
        if (tpl.amountCents > 0L) calcState = CalculatorEngine.fromCents(tpl.amountCents)
        currencyId = tpl.currencyId
        if (tpl.bigTypeId > 0L) selectedBigId = tpl.bigTypeId
        if (tpl.smallTypeId > 0L) selectedSmallId = tpl.smallTypeId
        if (tpl.accountId > 0L) selectedAccountId = tpl.accountId
        if (tpl.account2Id > 0L) selectedAccount2Id = tpl.account2Id
        selectedTagIds = TagCodec.parseTagIds(tpl.tagIds, tpl.tagId).ifEmpty {
            TagCodec.splitTagNames(tpl.tagName).mapNotNull { n -> activeTags.firstOrNull { it.name == n }?.id }
        }
        if (tpl.shopId > 0L) selectedShopId = tpl.shopId
        if (tpl.memberId > 0L) selectedMemberId = tpl.memberId
        if (!tpl.remark.isNullOrBlank()) remarkState.setTextAndPlaceCursorAtEnd(tpl.remark)
        preferentialCents = tpl.preferentialCents
        handlingFeeCents = tpl.handlingFeeCents
        outIncludeHandlingFee = tpl.outIncludeHandlingFee != 0
        interestCents = tpl.interestCents
        isPre = tpl.isPre != 0
        bx = if (detailType == 0 && !isPre) tpl.bx else 0
        isReimbursement = tpl.isReimbursement != 0
        isNotInclude = tpl.isNotInclude != 0
    }

    var appliedInitialTemplate by remember(templateId) { mutableStateOf(false) }
    LaunchedEffect(templateId, activeTemplates) {
        if (!appliedInitialTemplate && editDetailId == null && templateId != null) {
            val tpl = activeTemplates.firstOrNull { it.id == templateId }
            if (tpl != null) {
                appliedInitialTemplate = true
                applyTemplate(tpl)
            }
        }
    }

    // Load existing record when editing
    LaunchedEffect(editDetailId) {
        if (editDetailId != null) {
            val loaded = detailRepository.loadDetailWithRefunds(editDetailId)
            if (loaded != null) {
                val (d, children) = loaded
                if (d.bookId > 0L) {
                    selectedBookId = d.bookId
                }
                if (d.detailType == 4) {
                    loadedSystemDetail = d
                } else {
                    detailType = d.detailType.coerceIn(0, 3)
                    val multiSiblings = detailRepository.loadMultiAccountSiblings(d)
                    val companion = if (d.detailType == 2 || d.detailType == 3) {
                        detailRepository.loadCompanionDetail(d)
                    } else {
                        null
                    }
                    if (multiSiblings.size >= 2) {
                        val allocations = multiSiblings.map { AccountAllocation(it.accountId, it.currencyAmountCents) }
                        multiAccounts = allocations
                        calcState = CalculatorEngine.fromCents(allocations.sumOf { it.amountCents })
                    } else {
                        multiAccounts = emptyList()
                        val effectiveCur = if (d.currencyAmountCents > 0L) d.currencyAmountCents else d.amountCents
                        val rawCur = when {
                            d.detailType == 2 && companion != null -> {
                                val fee = if (companion.detailType == 1) -companion.currencyAmountCents else companion.currencyAmountCents
                                handlingFeeCents = fee
                                outIncludeHandlingFee = d.outIncludeHandlingFee != 0
                                val adjustment = when {
                                    fee > 0L && !outIncludeHandlingFee -> -fee
                                    fee < 0L && outIncludeHandlingFee -> fee
                                    else -> 0L
                                }
                                (effectiveCur - adjustment).coerceAtLeast(0L)
                            }
                            d.detailType == 3 && companion != null -> {
                                val interest = companion.currencyAmountCents
                                interestCents = interest
                                (effectiveCur + interest).coerceAtLeast(0L)
                            }
                            else -> {
                                handlingFeeCents = 0L
                                interestCents = 0L
                                effectiveCur
                            }
                        }
                        calcState = CalculatorEngine.fromCents(rawCur)
                    }
                    selectedBigId = d.bigTypeId
                    selectedSmallId = d.smallTypeId
                    selectedAccountId = d.accountId
                    selectedAccount2Id = d.account2Id
                    currencyId = d.currencyId
                    timeMs = d.timeMs
                    borrowDateMs = d.borrowDateMs
                    val parsedTagIds = TagCodec.parseTagIds(d.tagIds, d.tagId)
                    selectedTagIds = if (!d.tagIds.isNullOrBlank() && parsedTagIds.isNotEmpty()) {
                        parsedTagIds
                    } else {
                        val bookTags = withContext(Dispatchers.IO) { db.tagDao().getActiveByBook(d.bookId) }
                        val nameMatchedIds = TagCodec.splitTagNames(d.tagName)
                            .mapNotNull { n -> bookTags.firstOrNull { it.name == n }?.id }
                        if (nameMatchedIds.size > parsedTagIds.size) {
                            (parsedTagIds + nameMatchedIds).distinct()
                        } else {
                            parsedTagIds.ifEmpty { nameMatchedIds }
                        }
                    }
                    selectedShopId = d.shopId
                    val parsedMembers = parseMemberAmountSplits(d.memberAmount)
                    if (parsedMembers.size >= 2) {
                        selectedMemberId = 0L
                        memberSplits = parsedMembers
                    } else if (parsedMembers.size == 1) {
                        selectedMemberId = parsedMembers.first().first
                        memberSplits = emptyList()
                    } else {
                        val bookMembers = withContext(Dispatchers.IO) { db.memberDao().getActiveByBook(d.bookId) }
                        selectedMemberId = bookMembers.firstOrNull { it.isDefault != 0 }?.id
                            ?: bookMembers.firstOrNull()?.id
                            ?: 0L
                        memberSplits = emptyList()
                    }
                    attachedImagePath = d.img
                    locationId = d.locationId
                    if (d.locationId > 0L) {
                        locationAddress = detailRepository.loadLocation(d.locationId)?.address
                    }
                    loadedLinkId = d.linkId
                    isInstallmentDetail = d.installment > 0
                    if (d.linkId > 0L) {
                        linkedGroupItems = detailRepository.loadLinkedGroup(d.linkId)
                    }
                    preferentialCents = d.preferentialAmountCents
                    isPre = d.isPre != 0
                    bx = d.bx
                    isReimbursement = d.isReimbursement != 0
                    isNotInclude = d.isNotInclude != 0
                    remarkState.setTextAndPlaceCursorAtEnd(d.remark.orEmpty())
                    refunds = children.map { c ->
                        RefundDraft(
                            amountCents = abs(if (c.currencyAmountCents != 0L) c.currencyAmountCents else c.amountCents),
                            accountId = c.accountId,
                            timeMs = c.timeMs,
                            remark = c.remark.orEmpty(),
                            currencyId = c.currencyId,
                        )
                    }
                }
            }
            isEditingLoaded = true
        }
    }

    // Seed sensible defaults for new records
    val typedBigs = remember(activeBigCategories, detailType) {
        activeBigCategories.filter { it.detailType == detailType && it.isDeleted == 0 }
    }
    val typedSmalls = remember(activeSmallCategories, detailType) {
        activeSmallCategories.filter { it.detailType == detailType && it.isDeleted == 0 }
    }
    val quickSmalls = remember(typedSmalls, accountingSettings.commonCategoryCount) {
        val cap = accountingSettings.commonCategoryCount.coerceIn(4, 16)
        val pinned = typedSmalls
            .filter { it.commonlyOrder > 0 }
            .sortedBy { it.commonlyOrder }
            .take(cap)
        val remain = cap - pinned.size
        if (remain <= 0) {
            pinned
        } else {
            val pinnedIds = pinned.mapTo(HashSet()) { it.id }
            val fallback = typedSmalls
                .filter { it.id !in pinnedIds }
                .sortedWith(compareByDescending<CategorySmallEntity> { it.useCount }.thenBy { it.sortOrder })
                .take(remain)
            pinned + fallback
        }
    }

    val bookAccounts = remember(accounts, activeBookId) {
        AccountLinkRules.filterForBook(accounts, activeBookId)
    }

    val categoryDefaults = remember(categoryDefaultsJson) {
        parseCategoryDefaultsMap(categoryDefaultsJson)
    }

    fun applyCategoryDefaults(smallId: Long) {
        if (editDetailId != null || smallId <= 0L) return
        val def = categoryDefaults[smallId] ?: return
        if (accountingSettings.autoRememberAccount && def.accountId > 0L && bookAccounts.any { it.id == def.accountId }) {
            selectedAccountId = def.accountId
            multiAccounts = emptyList()
        }
        if (accountingSettings.autoRememberMember && def.memberId > 0L && activeMembers.any { it.id == def.memberId }) {
            selectedMemberId = def.memberId
        }
        if (def.shopId > 0L && selectedShopId == 0L && activeShops.any { it.id == def.shopId }) {
            selectedShopId = def.shopId
        }
    }

    var appliedInitialSmallName by remember(editDetailId, initialSmallTypeName) { mutableStateOf(false) }
    LaunchedEffect(detailType, typedSmalls, editDetailId, initialSmallTypeName, isEditingLoaded) {
        if (!isEditingLoaded || detailType !in 0..3) return@LaunchedEffect
        if (editDetailId == null) {
            if (!appliedInitialSmallName && !initialSmallTypeName.isNullOrBlank()) {
                val matched = typedSmalls.firstOrNull { it.name == initialSmallTypeName }
                if (matched != null) {
                    selectedSmallId = matched.id
                    selectedBigId = matched.bigTypeId
                    appliedInitialSmallName = true
                    return@LaunchedEffect
                }
            }
            if (typedSmalls.none { it.id == selectedSmallId }) {
                val first = quickSmalls.firstOrNull()
                selectedSmallId = first?.id ?: 0L
                selectedBigId = first?.bigTypeId ?: 0L
            }
        } else if (detailType in 0..1 && typedSmalls.isNotEmpty() && typedSmalls.none { it.id == selectedSmallId }) {
            val first = quickSmalls.firstOrNull()
            selectedSmallId = first?.id ?: 0L
            selectedBigId = first?.bigTypeId ?: 0L
        }
    }
    val defaultMemberId = remember(activeMembers) {
        activeMembers.firstOrNull { it.isDeleted == 0 && it.isDefault != 0 }?.id
            ?: activeMembers.firstOrNull { it.isDeleted == 0 }?.id
            ?: 0L
    }
    LaunchedEffect(defaultMemberId, editDetailId) {
        if (editDetailId == null && selectedMemberId == 0L && defaultMemberId > 0L) {
            selectedMemberId = defaultMemberId
        }
    }
    LaunchedEffect(bookAccounts, accounts, editDetailId, defaultAccountId, initialAccountId, initialAccount2Id) {
        val pool = bookAccounts.ifEmpty { accounts }
        if (editDetailId == null && pool.isNotEmpty()) {
            if (initialAccount2Id != null && selectedAccount2Id == 0L) {
                val target2 = pool.firstOrNull { it.id == initialAccount2Id }
                    ?: accounts.firstOrNull { it.id == initialAccount2Id }
                if (target2 != null) {
                    selectedAccount2Id = target2.id
                }
            }
            if (selectedAccountId == 0L || pool.none { it.id == selectedAccountId }) {
                val avoidId = initialAccount2Id ?: selectedAccount2Id
                selectedAccountId = initialAccountId?.let { id -> pool.firstOrNull { it.id == id }?.id }
                    ?: pool.firstOrNull { it.id == defaultAccountId && it.id != avoidId }?.id
                    ?: pool.firstOrNull { it.isHidden == 0 && it.id != avoidId }?.id
                    ?: pool.firstOrNull { it.id != avoidId }?.id
                    ?: pool.first().id
            }
        }
    }

    val selectedSmall = activeSmallCategories.firstOrNull { it.id == selectedSmallId }
    val selectedBig = activeBigCategories.firstOrNull { it.id == selectedBigId }
    val selectedAcc1 = accounts.firstOrNull { it.id == selectedAccountId }
    val selectedAcc2 = accounts.firstOrNull { it.id == selectedAccount2Id }
    val selectedCurrency = currencies[currencyId]
    fun refundInInputCents(): Long {
        val inputRate = selectedCurrency?.rate?.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
        return refunds.sumOf { r ->
            val rRate = currencies[r.currencyId]?.rate?.takeIf { it.isFinite() && it > 0.0 } ?: inputRate
            Money.convert(r.amountCents, rRate, inputRate)
        }
    }
    fun netInputAmountCents(): Long = ((calcState.amountCentsOrNull() ?: 0L) - refundInInputCents()).coerceAtLeast(0L)
    val baseCurrency = currencies[activeBook?.currencyId ?: 0]
    val dateFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    val dateOnlyFmt = remember { SimpleDateFormat("MM-dd", Locale.getDefault()) }
    val timeOnlyFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dayFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }

    var baselineVersion by remember(editDetailId) { mutableIntStateOf(0) }
    var savingDetail by remember { mutableStateOf(false) }

    fun evaluateCalcIfValid(): CalculatorState? {
        if (calcState.error) {
            onShowNotice(tr("detail.create.keypad_error"))
            return null
        }
        val evaluated = CalculatorEngine.equals(calcState)
        if (evaluated.error) {
            calcState = evaluated
            onShowNotice(tr("detail.create.keypad_error"))
            return null
        }
        return if (evaluated.expression.isEmpty()) CalculatorState("0") else evaluated
    }

    fun submit(saveAndAgain: Boolean) {
        if (savingDetail) return
        if (calcState.error) {
            onShowNotice(tr("detail.create.keypad_error"))
            return
        }
        if (calcState.hasPendingOperator) {
            val evaluated = evaluateCalcIfValid() ?: return
            calcState = evaluated
        }
        val cents = calcState.amountCentsOrNull() ?: 0L
        val form = DetailForm(
            editId = editDetailId,
            bookId = activeBookId,
            detailType = detailType,
            amountCents = cents,
            currencyId = currencyId,
            overrideBookAmountCents = overrideBookAmountCents,
            overrideAccountAmountCents = overrideAccountAmountCents,
            overrideAccount2AmountCents = overrideAccount2AmountCents,
            timeMs = timeMs,
            bigTypeId = selectedBigId,
            smallTypeId = selectedSmallId,
            smallTypeDetailType = selectedSmall?.detailType,
            accountId = selectedAccountId,
            account2Id = selectedAccount2Id,
            multiAccounts = if (detailType == 0 || detailType == 1) multiAccounts else emptyList(),
            tagId = selectedTagIds.firstOrNull() ?: 0L,
            tagIds = selectedTagIds,
            shopId = if (detailType in 0..1) selectedShopId else 0L,
            memberId = if (detailType in 0..1) selectedMemberId else 0L,
            memberSplits = if (detailType in 0..1) memberSplits else emptyList(),
            img = attachedImagePath,
            locationId = locationId,
            remark = remarkState.text.toString(),
            preferentialCents = if (detailType == 0) preferentialCents else 0L,
            handlingFeeCents = if (detailType == 2) handlingFeeCents else 0L,
            outIncludeHandlingFee = outIncludeHandlingFee,
            interestCents = if (detailType == 3) interestCents else 0L,
            isPre = isPre,
            bx = if (detailType == 0 && !isPre) bx else 0,
            isReimbursement = isReimbursement,
            isNotInclude = isNotInclude,
            borrowDateMs = borrowDateMs,
            refunds = refunds,
            activeAccountIds = accounts.filter { it.isDeleted == 0 }.map { it.id }.toSet(),
            memberSplitSumCents = if (memberSplits.size >= 2) memberSplits.sumOf { it.second } else null,
            smallTypeName = selectedSmall?.name,
        )
        savingDetail = true
        scope.launch {
            try {
            when (val res = detailRepository.saveDetail(form)) {
                is SaveDetailResult.ValidationFailed -> onShowNotice(tr(res.error.messageKey))
                is SaveDetailResult.Success -> {
                    onShowNotice(tr("common.saved"))
                    if (VectorConfig.isEnabled(appContext) && VectorConfig.learnLocalTx(appContext) && detailType in 0..1) {
                        val bigName = activeBigCategories.firstOrNull { it.id == selectedBigId }?.name.orEmpty()
                        val smallName = activeSmallCategories.firstOrNull { it.id == selectedSmallId }?.name.orEmpty()
                        val shopName = activeShops.firstOrNull { it.id == selectedShopId }?.name.orEmpty()
                        val learnText = listOf(shopName, form.remark).filter { it.isNotBlank() }.joinToString(" ")
                        if (learnText.isNotBlank() && bigName.isNotBlank()) {
                            val learnScope = (appContext as? com.kelsuita.starroad.StarroadApplication)?.appScope
                            learnScope?.launch(kotlinx.coroutines.Dispatchers.IO) {
                                runCatching {
                                    CategoryVectorEngine.learnSample(
                                        context = appContext,
                                        database = StarroadDatabase.getInstance(appContext),
                                        rawText = learnText,
                                        detailType = detailType,
                                        bigName = bigName,
                                        smallName = smallName,
                                        source = if (editDetailId != null) {
                                            CategoryVectorEntity.SOURCE_MANUAL_FIX
                                        } else {
                                            CategoryVectorEntity.SOURCE_LOCAL_TX
                                        },
                                        detailId = res.primaryId,
                                    )
                                }
                            }
                        }
                    }
                    if (saveAndAgain && editDetailId == null) {
                        val resets = accountingSettings.restartResetItems
                        if (RestartResetKeys.AMOUNT in resets) {
                            calcState = CalculatorState("0")
                            preferentialCents = 0L
                            handlingFeeCents = 0L
                            interestCents = 0L
                            overrideBookAmountCents = null
                            overrideAccountAmountCents = null
                            overrideAccount2AmountCents = null
                            multiAccounts = emptyList()
                            refunds = emptyList()
                        }
                        if (RestartResetKeys.REMARK in resets) {
                            remarkState.setTextAndPlaceCursorAtEnd("")
                        }
                        if (RestartResetKeys.IMAGE in resets) {
                            attachedImagePath = null
                        }
                        if (RestartResetKeys.DATE in resets) {
                            timeMs = System.currentTimeMillis()
                        } else {
                            timeMs = timeMs + 1L
                        }
                        if (RestartResetKeys.TAG in resets) {
                            selectedTagIds = emptyList()
                        }
                        if (RestartResetKeys.MEMBER in resets) {
                            selectedMemberId = defaultMemberId
                            memberSplits = emptyList()
                        }
                        if (RestartResetKeys.SHOP in resets) {
                            selectedShopId = 0L
                        }
                        baselineVersion++
                    } else {
                        onBack()
                    }
                }
            }
            } finally {
                savingDetail = false
            }
        }
    }

    fun formSnapshot() = DetailCreateFormSnapshot(
        bookId = activeBookId,
        detailType = detailType,
        amountExpression = calcState.expression,
        selectedBigId = selectedBigId,
        selectedSmallId = selectedSmallId,
        selectedAccountId = selectedAccountId,
        selectedAccount2Id = selectedAccount2Id,
        multiAccounts = multiAccounts,
        currencyId = currencyId,
        overrideBookAmountCents = overrideBookAmountCents,
        overrideAccountAmountCents = overrideAccountAmountCents,
        overrideAccount2AmountCents = overrideAccount2AmountCents,
        timeMs = timeMs,
        borrowDateMs = borrowDateMs,
        selectedTagIds = selectedTagIds,
        selectedShopId = selectedShopId,
        selectedMemberId = selectedMemberId,
        memberSplits = memberSplits,
        attachedImagePath = attachedImagePath,
        locationId = locationId,
        preferentialCents = preferentialCents,
        handlingFeeCents = handlingFeeCents,
        outIncludeHandlingFee = outIncludeHandlingFee,
        interestCents = interestCents,
        isPre = isPre,
        bx = bx,
        isReimbursement = isReimbursement,
        isNotInclude = isNotInclude,
        refunds = refunds,
        remark = remarkState.text.toString(),
    )
    var initialFormSnapshot by remember(editDetailId, baselineVersion) {
        mutableStateOf<DetailCreateFormSnapshot?>(null)
    }
    val detailBaselineReady = isEditingLoaded && (
        editDetailId != null ||
            ((selectedSmallId != 0L || typedSmalls.isEmpty()) &&
                (selectedAccountId != 0L || accounts.isEmpty()) &&
                (selectedMemberId != 0L || defaultMemberId == 0L))
        )
    LaunchedEffect(detailBaselineReady, editDetailId, baselineVersion) {
        if (detailBaselineReady && initialFormSnapshot == null) {
            withFrameNanos { }
            initialFormSnapshot = formSnapshot()
        }
    }
    val hasUnsavedChanges = isEditingLoaded && initialFormSnapshot != null && formSnapshot() != initialFormSnapshot
    val requestExit = rememberUnsavedChangesExitGuard(
        hasUnsavedChanges = hasUnsavedChanges,
        onExit = onBack,
    )

    // System read-only view for detail_type == 4
    val sys = loadedSystemDetail
    if (sys != null) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = pageBackground,
            topBar = {
                StarroadTopAppBar(
                    title = tr("detail.create.title_system"),
                    expandable = false,
                    glass = blurActive,
                    pageBackground = pageBackground,
                    backdrop = pageBackdrop,
                    isContentScrolled = false,
                    scrollBehavior = scrollController.scrollBehavior,
                    navigationIcon = {
                        TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                    },
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier),
            ) {
                CenteredContentBox {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .overScrollVertical()
                            .verticalScroll(rememberScrollState(), overscrollEffect = null)
                            .padding(
                                start = 12.dp,
                                end = 12.dp,
                                top = innerPadding.calculateTopPadding() + 16.dp,
                                bottom = pageBottomPadding(innerPadding, 28.dp),
                            ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(16.dp)) {
                            Text(
                                text = tr("detail.create.system_readonly_tip"),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            BasicComponent(
                                title = sys.smallTypeName ?: sys.bigTypeName ?: tr("detail.type.system"),
                                summary = sys.remark,
                                endActions = {
                                    Text(
                                        text = Money.format(sys.amountCents, currencies[sys.currencyId]?.code ?: "CNY"),
                                        style = MiuixTheme.textStyles.headline2,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                },
                            )
                            BasicComponent(
                                title = tr("detail.create.chip_date"),
                                endActions = { Text(dateFmt.format(Date(sys.timeMs)), color = MiuixTheme.colorScheme.onSurfaceVariantSummary) },
                            )
                            accounts.firstOrNull { it.id == sys.accountId }?.let { acc ->
                                BasicComponent(
                                    title = tr("detail.create.account"),
                                    endActions = { Text(acc.name, color = MiuixTheme.colorScheme.onSurfaceVariantSummary) },
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    val bxForColor = if (detailType == 0 && !isPre) bx else 0
    val notIncludeForColor = if (detailType in 0..1) isNotInclude else false
    val isMutedLive = bxForColor != 0 || notIncludeForColor
    val amountColor = if (isMutedLive) {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    } else {
        when (detailType) {
            0 -> expenseColor()
            1 -> incomeColor()
            else -> MiuixTheme.colorScheme.onSurface
        }
    }
    val typeTabs = listOf(
        tr("detail.type.expense"),
        tr("detail.type.income"),
        tr("detail.type.transfer"),
        tr("detail.type.borrow"),
    )

    val canSwitchBook = books.isNotEmpty()

    val triggerBookPicker: () -> Unit = {
        if (books.size > HOME_BOOK_POPUP_LIMIT) {
            showBookPicker = true
        } else {
            showBookPopup = true
        }
    }
    val confirmBookPick: (BookEntity) -> Unit = { target ->
        if (pendingBookId == null) {
            if (target.id == activeBookId) {
                showBookPopup = false
                showBookPicker = false
            } else {
                val prevSmallName = activeSmallCategories.firstOrNull { it.id == selectedSmallId }?.name
                val prevTagNames = selectedTagIds.mapNotNull { id -> activeTags.firstOrNull { it.id == id }?.name }
                val prevShopName = activeShops.firstOrNull { it.id == selectedShopId }?.name
                val prevMemberNames = activeMembers.associate { it.id to it.name }
                pendingBookId = target.id
                scope.launch {
                    delay(180L)
                    showBookPopup = false
                    showBookPicker = false
                    pendingBookId = null
                    selectedBookId = target.id
                    if (editDetailId == null) {
                        selectedBigId = 0L
                        selectedSmallId = 0L
                        selectedTagIds = emptyList()
                        selectedShopId = 0L
                        selectedMemberId = 0L
                        memberSplits = emptyList()
                        multiAccounts = emptyList()
                        refunds = emptyList()
                        selectedAccount2Id = 0L
                        currencyId = target.currencyId
                        overrideBookAmountCents = null
                        overrideAccountAmountCents = null
                        overrideAccount2AmountCents = null
                        preferentialCents = 0L
                        handlingFeeCents = 0L
                        interestCents = 0L
                    } else {
                        overrideBookAmountCents = null
                        val targetBookId = target.id
                        val targetSmalls = withContext(Dispatchers.IO) {
                            db.categoryDao().getActiveSmallByBookAndType(targetBookId, detailType)
                        }
                        val targetTags = withContext(Dispatchers.IO) {
                            db.tagDao().getActiveByBook(targetBookId)
                        }
                        val targetShops = withContext(Dispatchers.IO) {
                            db.shopDao().getActiveByBook(targetBookId)
                        }
                        val targetMembers = withContext(Dispatchers.IO) {
                            db.memberDao().getActiveByBook(targetBookId)
                        }
                        if (detailType in 0..3 && targetSmalls.none { it.id == selectedSmallId }) {
                            val matched = prevSmallName?.let { prev -> targetSmalls.firstOrNull { it.name == prev } }
                                ?: targetSmalls.firstOrNull()
                            selectedSmallId = matched?.id ?: 0L
                            selectedBigId = matched?.bigTypeId ?: 0L
                        }
                        selectedTagIds = prevTagNames
                            .mapNotNull { name -> targetTags.firstOrNull { it.name == name }?.id }
                            .distinct()
                        selectedShopId = prevShopName
                            ?.let { name -> targetShops.firstOrNull { it.name == name }?.id }
                            ?: 0L
                        val targetDefaultMemberId = targetMembers.firstOrNull { it.isDefault != 0 }?.id
                            ?: targetMembers.firstOrNull()?.id
                            ?: 0L
                        if (memberSplits.size >= 2) {
                            val remapped = memberSplits.mapNotNull { (mid, cents) ->
                                val name = prevMemberNames[mid] ?: return@mapNotNull null
                                val mappedId = targetMembers.firstOrNull { it.name == name }?.id ?: return@mapNotNull null
                                mappedId to cents
                            }
                            if (remapped.size == memberSplits.size && remapped.map { it.first }.distinct().size == remapped.size) {
                                memberSplits = remapped
                                selectedMemberId = 0L
                            } else {
                                memberSplits = emptyList()
                                selectedMemberId = targetDefaultMemberId
                            }
                        } else if (selectedMemberId > 0L && targetMembers.none { it.id == selectedMemberId }) {
                            val prevName = prevMemberNames[selectedMemberId]
                            selectedMemberId = prevName?.let { n -> targetMembers.firstOrNull { it.name == n }?.id }
                                ?: targetDefaultMemberId
                        }
                        val targetAccounts = AccountLinkRules.filterForBook(accounts, targetBookId)
                        if (multiAccounts.size >= 2 && multiAccounts.any { alloc -> targetAccounts.none { it.id == alloc.accountId } }) {
                            multiAccounts = emptyList()
                            selectedAccountId = targetAccounts.firstOrNull { it.id == defaultAccountId }?.id
                                ?: targetAccounts.firstOrNull { it.isHidden == 0 }?.id
                                ?: targetAccounts.firstOrNull()?.id
                                ?: selectedAccountId
                        } else if (selectedAccountId > 0L && targetAccounts.none { it.id == selectedAccountId }) {
                            val avoidId = if (detailType in 2..3) selectedAccount2Id else 0L
                            selectedAccountId = targetAccounts.firstOrNull { it.id == defaultAccountId && it.id != avoidId }?.id
                                ?: targetAccounts.firstOrNull { it.isHidden == 0 && it.id != avoidId }?.id
                                ?: targetAccounts.firstOrNull { it.id != avoidId }?.id
                                ?: targetAccounts.firstOrNull()?.id
                                ?: selectedAccountId
                        }
                        if (detailType in 2..3 && selectedAccount2Id > 0L && targetAccounts.none { it.id == selectedAccount2Id }) {
                            selectedAccount2Id = targetAccounts.firstOrNull { it.isHidden == 0 && it.id != selectedAccountId }?.id
                                ?: targetAccounts.firstOrNull { it.id != selectedAccountId }?.id
                                ?: 0L
                        }
                    }
                }
            }
        }
    }
    fun openSplitDialog() {
        val total = netInputAmountCents()
        splitTargetCents = total
        splitSubmitting = false
        val half = total / 2L
        splitRowCount = 2
        splitRows[0].first.setTextAndPlaceCursorAtEnd(Money.format(half, showSymbol = false, grouping = false))
        splitRows[0].second.setTextAndPlaceCursorAtEnd(remarkState.text.toString())
        splitRows[1].first.setTextAndPlaceCursorAtEnd(Money.format(total - half, showSymbol = false, grouping = false))
        splitRows[1].second.setTextAndPlaceCursorAtEnd(remarkState.text.toString())
        for (i in 2 until splitRows.size) {
            splitRows[i].first.setTextAndPlaceCursorAtEnd("")
            splitRows[i].second.setTextAndPlaceCursorAtEnd("")
        }
        showSplitDialog = true
    }

    Box(modifier = modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .then(if (blurActive && canSwitchBook) Modifier.layerBackdrop(pageBackdrop) else Modifier),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = if (canSwitchBook) "" else activeBookName,
                expandable = false,
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = if (canSwitchBook) contentBackdrop else pageBackdrop,
                isContentScrolled = scrollController.isScrolled,
                scrollBehavior = scrollController.scrollBehavior,
                navigationIcon = {
                    if (canSwitchBook) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TopBarIconButton(onClick = requestExit, icon = iconBack, contentDescription = tr("common.back"))
                            if (blurActive) {
                                val pillWidth = rememberHomeBookPillWidth(activeBookName, maxTextWidth = 156.dp)
                                GlassIconButton(
                                    onClick = triggerBookPicker,
                                    modifier = Modifier
                                        .width(pillWidth)
                                        .height(44.dp)
                                        .glassPopupAnchor(
                                            anchor = bookPopupAnchor,
                                            cornerRadius = 20.dp,
                                            floating = true,
                                        )
                                        .semantics { contentDescription = tr("picker.book.title") },
                                    shape = GlassCapsule,
                                    content = {
                                        HomeBookPillContent(
                                            name = activeBookName,
                                            maxTextWidth = 156.dp,
                                            modifier = Modifier.glassPopupAnchorContent(bookPopupAnchor),
                                        )
                                    },
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .glassPress(bookPillInteraction, enabled = true)
                                        .clickable(
                                            interactionSource = bookPillInteraction,
                                            indication = null,
                                            role = Role.Button,
                                            onClick = triggerBookPicker,
                                        )
                                        .semantics { contentDescription = tr("picker.book.title") },
                                ) {
                                    HomeBookPill(name = activeBookName, maxTextWidth = 156.dp)
                                    HomeBookDropdownPopup(
                                        show = showBookPopup,
                                        books = books,
                                        currentBookId = activeBookId,
                                        pendingBookId = pendingBookId,
                                        onDismiss = { showBookPopup = false },
                                        onSelect = confirmBookPick,
                                    )
                                }
                            }
                        }
                    } else {
                        TopBarIconButton(onClick = requestExit, icon = iconBack, contentDescription = tr("common.back"))
                    }
                },
                actions = {
                    if (editDetailId == null) {
                        if (templateRepository != null) {
                            TopBarIconButton(
                                onClick = { showTemplateSheet = true },
                                icon = iconNotes,
                                contentDescription = tr("template.title"),
                            )
                        }
                    } else {
                        if (detailType in 0..1) {
                            TopBarIconButton(
                                onClick = ::openSplitDialog,
                                icon = iconSplit,
                                contentDescription = tr("detail.split.entry_title"),
                            )
                        }
                        if (loadedLinkId > 0L && linkedGroupItems.size >= 2) {
                            TopBarIconButton(
                                onClick = {
                                    if (onOpenLink != null) {
                                        onOpenLink(loadedLinkId, editDetailId)
                                    } else {
                                        showLinkedGroupSheet = true
                                    }
                                },
                                icon = iconLink,
                                contentDescription = tr("detail.create.linked_group_entry", linkedGroupItems.size),
                            )
                        }
                        TopBarIconButton(
                            onClick = { showDeleteConfirm = true },
                            icon = iconDelete,
                            contentDescription = tr("detail.create.delete_entry"),
                            tint = MiuixTheme.colorScheme.error,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        val winSize = LocalWindowInfo.current.containerSize
        val density = LocalDensity.current
        val winWidthDp = with(density) { winSize.width.toDp() }
        val winHeightDp = with(density) { winSize.height.toDp() }
        val isLandscapeSplit = winWidthDp > winHeightDp && winHeightDp < 600.dp
        val formBottomInset = if (isLandscapeSplit && !imeVisible()) navBarBottomPadding() else 0.dp

        val formArea: @Composable (Modifier) -> Unit = { areaModifier ->
            Box(modifier = areaModifier, contentAlignment = Alignment.TopCenter) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection)
                        .verticalScroll(scrollController.scrollState, overscrollEffect = null)
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = innerPadding.calculateTopPadding() + 10.dp,
                            bottom = 10.dp + formBottomInset,
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SegmentedTypeRow(
                        tabs = typeTabs,
                        selectedIndex = detailType,
                        onSelect = { idx ->
                            if (editDetailId == null || (detailType in 0..1 && idx in 0..1)) {
                                detailType = idx
                                if (idx != 0) {
                                    bx = 0
                                    preferentialCents = 0L
                                }
                                if (idx !in 0..1) {
                                    isPre = false
                                    multiAccounts = emptyList()
                                    refunds = emptyList()
                                }
                            }
                        },
                    )

                    // Category/type + Big amount display card
                    Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.clickable(enabled = detailType in 0..1) {
                                    showCategoryPicker = true
                                },
                            ) {
                                CategoryIconBadge(
                                    icon = selectedSmall?.icon?.takeIf { it.isNotBlank() } ?: selectedBig?.icon,
                                    name = selectedSmall?.name ?: selectedBig?.name.orEmpty(),
                                    bigName = selectedBig?.name,
                                    detailType = detailType,
                                    tint = selectedSmall?.tint?.takeIf { it != 0 } ?: selectedBig?.tint ?: 0,
                                    sizeDp = 38,
                                    iconSizeDp = 20,
                                    cornerDp = 11,
                                    isMuted = isMutedLive,
                                )
                                Text(
                                    text = selectedSmall?.name ?: if (detailType in 0..1) {
                                        tr("detail.error.missing_category")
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
                            Column(horizontalAlignment = Alignment.End) {
                                val sym = Money.currencySymbol(selectedCurrency?.code ?: "CNY")
                                Text(
                                    text = if (calcState.error) tr("detail.create.keypad_error") else "$sym${calcState.expression.ifEmpty { "0" }}",
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = amountColor,
                                    maxLines = 1,
                                )
                                val baseId = activeBook?.currencyId ?: 0
                                if (currencyId != baseId) {
                                    val c = calcState.amountCentsOrNull() ?: 0L
                                    val converted = overrideBookAmountCents?.takeIf { it > 0L }
                                        ?: Money.convert(c, selectedCurrency?.rate ?: 1.0, baseCurrency?.rate ?: 1.0)
                                    Text(
                                        text = tr("detail.create.converted_hint", Money.format(converted, baseCurrency?.code ?: "CNY")),
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    }

                    // Quick category capsules grid (4-col pill grid for expense/income/transfer/borrow)
                    if (detailType in 0..3 && quickSmalls.isNotEmpty()) {
                        Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val items = quickSmalls.chunked(4)
                                items.forEach { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        row.forEach { sm ->
                                            val sel = sm.id == selectedSmallId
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
                                                        applyCategoryDefaults(sm.id)
                                                    }
                                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = sm.name,
                                                    style = MiuixTheme.textStyles.footnote1.copy(
                                                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                                    ),
                                                    color = if (sel) MiuixTheme.colorScheme.onTertiaryContainer else MiuixTheme.colorScheme.onSurface,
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

                    // Account row (single / multi or dual for transfer/borrow)
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        val acc1Label = if (multiAccounts.size >= 2) {
                            tr("detail.create.account_multi_summary", multiAccounts.size)
                        } else {
                            selectedAcc1?.name ?: tr("detail.create.account_pick")
                        }
                        BasicComponent(
                            title = if (detailType in 2..3) tr("detail.create.account_from") else tr("detail.create.account"),
                            startAction = {
                                ColoredSymbolBadge(iconWallet, SettingsAccents.Blue, sizeDp = 30, iconSizeDp = 16, cornerDp = 8)
                            },
                            endActions = {
                                Text(acc1Label, color = MiuixTheme.colorScheme.onSurfaceVariantActions)
                            },
                            onClick = {
                                pickingAccount2 = false
                                showAccountPicker = true
                            },
                        )
                        if (detailType in 2..3) {
                            BasicComponent(
                                title = tr("detail.create.account_to"),
                                startAction = {
                                    ColoredSymbolBadge(iconBankCard, SettingsAccents.Teal, sizeDp = 30, iconSizeDp = 16, cornerDp = 8)
                                },
                                endActions = {
                                    Text(
                                        selectedAcc2?.name ?: tr("detail.create.account_pick"),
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

                    // Remark input with inline photo attachment button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextField(
                            state = remarkState,
                            label = tr("detail.create.remark_hint"),
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { imagePicker.launch("image/*") }) {
                            Icon(
                                imageVector = if (attachedImagePath != null) iconOk else iconAdd,
                                contentDescription = tr("detail.create.add_image"),
                                tint = if (attachedImagePath != null) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantActions,
                            )
                        }
                    }

                    // Configurable ActionChip horizontal rows (Row 1 & Row 2 order + visibility from AccountingSettings)
                    val row1Options = remember(accountingSettings.actionOptionsRow1) {
                        accountingSettings.actionOptionsRow1.filter { it.visible }
                    }
                    val row2Options = remember(accountingSettings.actionOptionsRow2) {
                        accountingSettings.actionOptionsRow2.filter { it.visible }
                    }
                    val timeChipVisible = remember(row1Options, row2Options, showRecordTime) {
                        showRecordTime && (row1Options.any { it.id == DetailActionIds.TIME } ||
                            row2Options.any { it.id == DetailActionIds.TIME })
                    }

                    @Composable
                    fun ActionOptionChipsRow(options: List<DetailActionOption>) {
                        val activeForType = options.filter { opt ->
                            when (opt.id) {
                                DetailActionIds.TIME -> showRecordTime
                                DetailActionIds.BORROW_DATE -> detailType == 3
                                DetailActionIds.DISCOUNT -> when (detailType) {
                                    0 -> !isPre
                                    2 -> true
                                    3 -> true
                                    else -> false
                                }
                                DetailActionIds.REIMBURSE -> detailType == 0
                                DetailActionIds.INSTALLMENT -> detailType == 0 && selectedAcc1?.type == 2 && multiAccounts.size < 2 && !isPre
                                DetailActionIds.RECEIVABLE -> detailType in 0..1
                                DetailActionIds.REFUND -> detailType in 0..1 && !isPre && multiAccounts.size < 2
                                DetailActionIds.MEMBER, DetailActionIds.SHOP -> detailType in 0..1
                                else -> true
                            }
                        }
                        if (activeForType.isEmpty()) return
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            activeForType.forEach { opt ->
                                when (opt.id) {
                                    DetailActionIds.DATE -> ActionCapsule(
                                        label = if (timeChipVisible) dateOnlyFmt.format(Date(timeMs)) else dateFmt.format(Date(timeMs)),
                                        icon = iconDate,
                                        selected = true,
                                        onClick = {
                                            pickingBorrowDate = false
                                            datePickerInitialTab = 0
                                            showDatePicker = true
                                        },
                                    )
                                    DetailActionIds.TIME -> ActionCapsule(
                                        label = timeOnlyFmt.format(Date(timeMs)),
                                        icon = iconDate,
                                        selected = true,
                                        onClick = {
                                            pickingBorrowDate = false
                                            datePickerInitialTab = 1
                                            showDatePicker = true
                                        },
                                    )
                                    DetailActionIds.BORROW_DATE -> ActionCapsule(
                                        label = if (borrowDateMs > 0L) "${tr("detail.create.chip_borrow_date")} ${dayFmt.format(Date(borrowDateMs))}" else tr("detail.create.chip_borrow_date"),
                                        icon = iconDate,
                                        selected = borrowDateMs > 0L,
                                        onClick = {
                                            if (borrowDateMs > 0L) {
                                                showBorrowDateMenu = true
                                            } else {
                                                pickingBorrowDate = true
                                                datePickerInitialTab = 0
                                                showDatePicker = true
                                            }
                                        },
                                    )
                                    DetailActionIds.CURRENCY -> ActionCapsule(
                                        label = selectedCurrency?.code ?: "CNY",
                                        icon = iconCurrency,
                                        selected = currencyId != (activeBook?.currencyId ?: 0),
                                        onClick = { showCurrencyPicker = true },
                                    )
                                    DetailActionIds.TAG -> {
                                        val tagNames = selectedTagIds.mapNotNull { id -> activeTags.firstOrNull { it.id == id }?.name }
                                        ActionCapsule(
                                            label = if (tagNames.isNotEmpty()) tagNames.joinToString(",") else tr("detail.create.chip_tag"),
                                            icon = iconTags,
                                            selected = selectedTagIds.isNotEmpty(),
                                            onClick = { showTagPicker = true },
                                        )
                                    }
                                    DetailActionIds.SHOP -> ActionCapsule(
                                        label = activeShops.firstOrNull { it.id == selectedShopId }?.name ?: tr("detail.create.chip_shop"),
                                        icon = iconStore,
                                        selected = selectedShopId != 0L,
                                        onClick = { showShopPicker = true },
                                    )
                                    DetailActionIds.MEMBER -> {
                                        val memberLabel = if (memberSplits.size >= 2) {
                                            tr("detail.create.member_split_label", memberSplits.size)
                                        } else {
                                            activeMembers.firstOrNull { it.id == selectedMemberId }?.name ?: tr("detail.create.chip_member")
                                        }
                                        ActionCapsule(
                                            label = memberLabel,
                                            icon = iconMembers,
                                            selected = memberSplits.size >= 2 || selectedMemberId != 0L,
                                            onClick = { showMemberPicker = true },
                                        )
                                    }
                                    DetailActionIds.DISCOUNT -> when (detailType) {
                                        0 -> ActionCapsule(
                                            label = if (preferentialCents > 0L) "${tr("detail.create.chip_discount")} ${Money.format(preferentialCents, selectedCurrency?.code ?: "CNY")}" else tr("detail.create.chip_discount"),
                                            selected = preferentialCents > 0L,
                                            onClick = { showDiscountDialog = true },
                                        )
                                        2 -> {
                                            val curCode = selectedCurrency?.code ?: "CNY"
                                            val feeLabel = when {
                                                handlingFeeCents > 0L -> tr("detail.create.fee_label", Money.format(handlingFeeCents, curCode))
                                                handlingFeeCents < 0L -> tr("detail.create.fee_label_neg", Money.format(-handlingFeeCents, curCode))
                                                else -> tr("detail.create.fee_title")
                                            }
                                            ActionCapsule(
                                                label = feeLabel,
                                                selected = handlingFeeCents != 0L,
                                                onClick = {
                                                    val mainAmt = calcState.amountCentsOrNull() ?: 0L
                                                    if (mainAmt <= 0L) {
                                                        onShowNotice(tr("detail.create.need_amount"))
                                                    } else {
                                                        handlingFeeInput.setTextAndPlaceCursorAtEnd(
                                                            if (handlingFeeCents != 0L) Money.format(abs(handlingFeeCents), showSymbol = false, grouping = false) else "",
                                                        )
                                                        handlingFeeDiscount = handlingFeeCents < 0L
                                                        inclHandlingFee = outIncludeHandlingFee
                                                        showHandlingFeeDialog = true
                                                    }
                                                },
                                            )
                                        }
                                        3 -> {
                                            val curCode = selectedCurrency?.code ?: "CNY"
                                            ActionCapsule(
                                                label = if (interestCents > 0L) tr("detail.create.interest_label", Money.format(interestCents, curCode)) else tr("detail.create.interest_title"),
                                                selected = interestCents > 0L,
                                                onClick = {
                                                    val mainAmt = calcState.amountCentsOrNull() ?: 0L
                                                    if (mainAmt <= 0L) {
                                                        onShowNotice(tr("detail.create.need_amount"))
                                                    } else {
                                                        interestInput.setTextAndPlaceCursorAtEnd(
                                                            if (interestCents > 0L) Money.format(interestCents, showSymbol = false, grouping = false) else "",
                                                        )
                                                        showInterestDialog = true
                                                    }
                                                },
                                            )
                                        }
                                        else -> Unit
                                    }
                                    DetailActionIds.REIMBURSE -> ActionCapsule(
                                        label = when (bx) {
                                            1 -> tr("detail.create.chip_bx_pending")
                                            2 -> tr("detail.create.chip_bx_done")
                                            else -> tr("detail.create.chip_bx")
                                        },
                                        selected = bx != 0,
                                        onClick = {
                                            if (bx == 2) {
                                                showCancelBxConfirm = true
                                            } else {
                                                val next = if (bx == 1) 0 else 1
                                                bx = next
                                                if (next == 1) isPre = false
                                            }
                                        },
                                    )
                                    DetailActionIds.RECEIVABLE -> ActionCapsule(
                                        label = tr(if (detailType == 1) "detail.create.chip_receivable" else "detail.create.chip_payable"),
                                        selected = isPre,
                                        onClick = {
                                            val next = !isPre
                                            isPre = next
                                            if (next) {
                                                bx = 0
                                                refunds = emptyList()
                                            }
                                        },
                                    )
                                    DetailActionIds.REFUND -> {
                                        val rTotal = refundInInputCents()
                                        ActionCapsule(
                                            label = if (rTotal > 0L) tr("detail.create.refund_total", Money.format(rTotal, selectedCurrency?.code ?: "CNY")) else tr("detail.create.chip_refund"),
                                            selected = rTotal > 0L,
                                            onClick = {
                                                val mainAmt = calcState.amountCentsOrNull() ?: 0L
                                                if (mainAmt <= 0L) {
                                                    onShowNotice(tr("detail.create.need_amount"))
                                                } else if (refunds.isEmpty()) {
                                                    editingRefundIndex = -1
                                                    showRefundEditorSheet = true
                                                } else {
                                                    showRefundListSheet = true
                                                }
                                            },
                                        )
                                    }
                                    DetailActionIds.NOT_INCLUDE -> {
                                        if (detailType in 0..1) {
                                            val includeLabel = when {
                                                isNotInclude && isReimbursement -> tr("detail.create.include_not_both")
                                                isNotInclude -> tr("detail.create.include_not_income")
                                                isReimbursement -> tr("detail.create.include_not_budget")
                                                else -> tr("detail.create.include_all")
                                            }
                                            ActionCapsule(
                                                label = includeLabel,
                                                selected = isNotInclude || isReimbursement,
                                                onClick = { showIncludeDialog = true },
                                            )
                                        }
                                    }
                                    DetailActionIds.INSTALLMENT -> ActionCapsule(
                                        label = if (isInstallmentDetail) tr("detail.create.installment_plans_chip") else tr("detail.create.installment_chip"),
                                        icon = iconBankCard,
                                        selected = isInstallmentDetail,
                                        onClick = {
                                            if (isPre) {
                                                onShowNotice(tr("detail.create.pre_no_installment"))
                                            } else if (isInstallmentDetail) {
                                                onOpenInstallmentPlans()
                                            } else if ((calcState.amountCentsOrNull() ?: 0L) <= 0L) {
                                                onShowNotice(tr("detail.create.need_amount"))
                                            } else {
                                                instCountState.setTextAndPlaceCursorAtEnd("12")
                                                instFeeState.setTextAndPlaceCursorAtEnd("")
                                                instBillType = selectedAcc1?.type == 2 && detailType == 0
                                                showInstallmentSheet = true
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }

                    ActionOptionChipsRow(row1Options)
                    ActionOptionChipsRow(row2Options)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val locLabel = locationAddress
                            ?.takeIf { it.isNotBlank() }
                            ?.let { if (it.length > 14) it.take(14) + "…" else it }
                            ?: tr("detail.create.location")
                        ActionCapsule(
                            label = locLabel,
                            icon = iconLocation,
                            selected = locationId > 0L,
                            onClick = {
                                if (locationId > 0L) {
                                    showLocationMenu = true
                                } else if (DetailMediaAndFilterStore.hasLocationPermission(appContext)) {
                                    fetchAndSaveLocation()
                                } else {
                                    locationPermLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            },
                        )
                    }

                    // Attached bill photo preview (async downsampled off UI thread)
                    val imgRel = attachedImagePath
                    if (!imgRel.isNullOrBlank()) {
                        val bmp by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, imgRel) {
                            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                val f = File(appContext.filesDir, imgRel)
                                if (!f.exists()) return@withContext null
                                runCatching {
                                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                    BitmapFactory.decodeFile(f.absolutePath, bounds)
                                    val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                                    var sample = 1
                                    while (maxDim / (sample * 2) >= 192) sample *= 2
                                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                                    BitmapFactory.decodeFile(f.absolutePath, opts)?.asImageBitmap()
                                }.getOrNull()
                            }
                        }
                        val loadedBmp = bmp
                        if (loadedBmp != null) {
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Image(
                                        bitmap = loadedBmp,
                                        contentDescription = tr("detail.create.bill_image"),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(64.dp).squircleClip(10.dp),
                                    )
                                    TextButton(
                                        text = tr("detail.create.remove_image"),
                                        onClick = { attachedImagePath = null },
                                    )
                                }
                            }
                        }
                    }

                    // Active refunds list (when present)
                    if (refunds.isNotEmpty() && detailType in 0..1) {
                        val refundAmtColor = if (detailType == 1) expenseColor() else incomeColor()
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            refunds.forEachIndexed { idx, r ->
                                val refundCode = currencies[r.currencyId]?.code ?: selectedCurrency?.code ?: "CNY"
                                BasicComponent(
                                    title = tr("detail.create.refund_title"),
                                    summary = "${dayFmt.format(Date(r.timeMs))} · ${accounts.firstOrNull { it.id == r.accountId }?.name.orEmpty()}",
                                    endActions = {
                                        Text(Money.format(r.amountCents, refundCode), color = refundAmtColor)
                                        Spacer(Modifier.width(8.dp))
                                        IconButton(onClick = { refunds = refunds.filterIndexed { i, _ -> i != idx } }) {
                                            Icon(iconClose, tr("common.delete"), modifier = Modifier.size(16.dp))
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        val keypadArea: @Composable () -> Unit = {
            if (isEditingLoaded) {
                NumericKeypad(
                    showOperators = showOperators,
                    calcMode = calcMode,
                    expression = calcState.expression,
                    error = calcState.error,
                    hapticEnabled = accountingSettings.keypadHaptic,
                    reverseDigits = accountingSettings.keypadReverseDigits,
                    largeSize = if (isLandscapeSplit) false else accountingSettings.keypadSizeLarge,
                    onToggleCalculator = {
                        if (calcMode) {
                            if (calcState.hasPendingOperator) {
                                evaluateCalcIfValid()?.let { calcState = it }
                            } else if (calcState.expression.isEmpty()) {
                                calcState = CalculatorState("0")
                            }
                            calcMode = false
                            showOperators = false
                        } else if (showOperators) {
                            showOperators = false
                        } else {
                            calcMode = true
                            showOperators = true
                        }
                    },
                    onDigit = {
                        calcState = CalculatorEngine.inputDigit(calcState, it)
                        overrideBookAmountCents = null
                        overrideAccountAmountCents = null
                        overrideAccount2AmountCents = null
                    },
                    onDecimal = {
                        calcState = CalculatorEngine.inputDecimal(calcState)
                        overrideBookAmountCents = null
                        overrideAccountAmountCents = null
                        overrideAccount2AmountCents = null
                    },
                    onOperator = { op ->
                        if (!calcMode) calcMode = true
                        if (!showOperators) showOperators = true
                        calcState = CalculatorEngine.inputOperator(calcState, op)
                        overrideBookAmountCents = null
                        overrideAccountAmountCents = null
                        overrideAccount2AmountCents = null
                    },
                    onBackspace = {
                        calcState = CalculatorEngine.backspace(calcState)
                        overrideBookAmountCents = null
                        overrideAccountAmountCents = null
                        overrideAccount2AmountCents = null
                    },
                    onClear = {
                        calcState = if (calcMode) CalculatorState("") else CalculatorEngine.clear()
                        overrideBookAmountCents = null
                        overrideAccountAmountCents = null
                        overrideAccount2AmountCents = null
                    },
                    onSaveAgain = { submit(saveAndAgain = true) },
                    onEquals = {
                        evaluateCalcIfValid()?.let { evaluated ->
                            calcState = evaluated
                            calcMode = false
                            showOperators = false
                            overrideBookAmountCents = null
                            overrideAccountAmountCents = null
                            overrideAccount2AmountCents = null
                        }
                    },
                    onPrimaryAction = {
                        if (calcMode) {
                            evaluateCalcIfValid()?.let { evaluated ->
                                calcState = evaluated
                                calcMode = false
                                showOperators = false
                                submit(saveAndAgain = false)
                            }
                        } else {
                            submit(saveAndAgain = false)
                        }
                    },
                )
            }
        }

        val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        val rootContentModifier = Modifier
            .fillMaxSize()
            .then(
                if (blurActive) {
                    Modifier.layerBackdrop(if (canSwitchBook) contentBackdrop else pageBackdrop)
                } else {
                    Modifier
                },
            )
            .horizontalCutoutPadding()
            .imePadding()

        if (isLandscapeSplit) {
            Row(
                modifier = rootContentModifier,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                formArea(Modifier.weight(1f).fillMaxHeight())
                if (!imeVisible) {
                    Box(
                        modifier = Modifier
                            .widthIn(min = 270.dp, max = 360.dp)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        keypadArea()
                    }
                }
            }
        } else {
            Column(modifier = rootContentModifier) {
                formArea(Modifier.weight(1f).fillMaxWidth())
                if (!imeVisible) {
                    keypadArea()
                }
            }
        }
    }
    HomeBookPopup(
        show = showBookPopup && canSwitchBook && blurActive,
        books = books,
        currentBookId = activeBookId,
        pendingBookId = pendingBookId,
        anchor = bookPopupAnchor,
        backdrop = pageBackdrop,
        anchorContent = {
            HomeBookPillContent(name = activeBookName, maxTextWidth = 156.dp)
        },
        onDismiss = { showBookPopup = false },
        onSelect = confirmBookPick,
    )
    }

    // Glass Pickers (kept composed outside lazy containers)
    BookPickerSheet(
        show = showBookPicker,
        books = books,
        currentBookId = activeBookId,
        onSelect = confirmBookPick,
        onDismiss = { showBookPicker = false },
    )
    CategoryPickerSheet(
        show = showCategoryPicker,
        bigCategories = typedBigs,
        smallCategories = typedSmalls,
        selectedSmallId = selectedSmallId,
        detailType = detailType,
        bookId = activeBookId,
        masterRepo = masterRepo,
        heightFraction = 0.80f,
        onSelect = { big, small ->
            selectedBigId = big.id
            selectedSmallId = small.id
            applyCategoryDefaults(small.id)
        },
        onManageCategories = onOpenCategoryManage?.let { open -> { open(detailType) } },
        onShowNotice = onShowNotice,
        onDismiss = { showCategoryPicker = false },
    )
    AccountPickerSheet(
        show = showAccountPicker,
        accounts = AccountLinkRules.filterForBook(
            accounts = accounts,
            bookId = activeBookId,
            includeAccountId = (if (pickingAccount2) selectedAccount2Id else selectedAccountId).takeIf { it > 0L },
        ),
        accountGroups = accountGroups,
        balances = balances,
        currencies = currencies,
        selectedAccountId = if (pickingAccount2) selectedAccount2Id else selectedAccountId,
        amountsHidden = amountsHidden,
        onToggleAmountsHidden = onToggleAmountsHidden,
        canMulti = !pickingAccount2 && detailType in 0..1,
        totalAmountCents = calcState.amountCentsOrNull() ?: 0L,
        initialMulti = multiAccounts,
        fixedHeightFraction = 0.80f,
        onSelectSingle = { acc ->
            if (pickingAccount2) {
                selectedAccount2Id = acc.id
                overrideAccount2AmountCents = null
            } else {
                selectedAccountId = acc.id
                multiAccounts = emptyList()
                overrideAccountAmountCents = null
            }
        },
        onConfirmMulti = { list ->
            multiAccounts = list
            if (list.isNotEmpty()) {
                selectedAccountId = list.first().accountId
                calcState = CalculatorEngine.fromCents(list.sumOf { it.amountCents })
                refunds = emptyList()
            }
        },
        masterRepo = masterRepo,
        bookId = activeBookId,
        defaultCurrencyId = activeBook?.currencyId ?: 0,
        onAccountCreated = { acc ->
            if (pickingAccount2) {
                selectedAccount2Id = acc.id
            } else {
                selectedAccountId = acc.id
                multiAccounts = emptyList()
            }
        },
        onShowNotice = onShowNotice,
        onDismiss = { showAccountPicker = false },
    )
    DateTimePickerSheet(
        show = showDatePicker,
        initialTimeMs = if (pickingBorrowDate) (borrowDateMs.takeIf { it > 0L } ?: timeMs) else timeMs,
        initialTab = datePickerInitialTab,
        onConfirm = { picked ->
            if (pickingBorrowDate) borrowDateMs = picked else timeMs = picked
        },
        onDismiss = { showDatePicker = false },
    )
    // Detail Currency Page Sheet (mirrors Xiaoxing DetailCurrencyActivity)
    DetailCurrencySheet(
        show = showCurrencyPicker,
        detailType = detailType,
        currentCurrencyId = currencyId,
        currentAmountCents = calcState.amountCentsOrNull() ?: 0L,
        bookCurrencyId = activeBook?.currencyId ?: 0,
        account1CurrencyId = selectedAcc1?.currencyId ?: 0,
        account2CurrencyId = selectedAcc2?.currencyId ?: 0,
        currencies = currencies,
        initialBookAmountCents = overrideBookAmountCents,
        initialAccount1AmountCents = overrideAccountAmountCents,
        initialAccount2AmountCents = overrideAccount2AmountCents,
        onSave = { nextCurId, nextCurAmt, nextBookAmt, nextAcc1Amt, nextAcc2Amt ->
            currencyId = nextCurId
            if (nextCurAmt > 0L) {
                calcState = CalculatorEngine.fromCents(nextCurAmt)
            }
            overrideBookAmountCents = nextBookAmt
            overrideAccountAmountCents = nextAcc1Amt
            overrideAccount2AmountCents = nextAcc2Amt
            showCurrencyPicker = false
        },
        onDismiss = { showCurrencyPicker = false },
    )
    DetailTagPickerSheet(
        show = showTagPicker,
        tags = activeTags,
        tagGroups = activeTagGroups,
        selectedIds = selectedTagIds,
        multiSelect = accountingSettings.tagDefaultMulti,
        masterRepo = masterRepo,
        bookId = activeBookId,
        onOpenTagManage = onOpenTagManage,
        onShowNotice = onShowNotice,
        onConfirm = { selectedTagIds = it },
        onDismiss = { showTagPicker = false },
    )
    SimpleItemPickerSheet(
        show = showShopPicker,
        title = tr("picker.shop.title"),
        items = activeShops.map { Triple(it.id, it.name, null) },
        selectedId = selectedShopId,
        addNewLabel = tr("picker.shop.add_new"),
        onAddNew = { name ->
            val repo = masterRepo ?: return@SimpleItemPickerSheet
            scope.launch {
                val id = repo.saveShop(ShopEntity(bookId = activeBookId, name = name))
                if (id > 0L) {
                    selectedShopId = id
                    onShowNotice(tr("common.saved"))
                }
            }
        },
        onSelect = { selectedShopId = it },
        onDismiss = { showShopPicker = false },
    )
    DetailMemberPickerSheet(
        show = showMemberPicker,
        members = activeMembers,
        selectedMemberId = selectedMemberId,
        memberSplits = memberSplits,
        totalCents = netInputAmountCents(),
        currencyCode = selectedCurrency?.code ?: "CNY",
        onSelectSingle = { mid ->
            selectedMemberId = mid
            memberSplits = emptyList()
        },
        onSaveMultiSplit = { splits ->
            memberSplits = splits
            selectedMemberId = splits.firstOrNull()?.first ?: selectedMemberId
        },
        onCreateMember = { name ->
            val repo = masterRepo ?: return@DetailMemberPickerSheet
            scope.launch {
                val id = repo.saveMember(
                    MemberEntity(
                        bookId = activeBookId,
                        name = name,
                        icon = MemberAvatarRegistry.randomCode(),
                    ),
                )
                if (id > 0L) {
                    selectedMemberId = id
                    memberSplits = emptyList()
                    onShowNotice(tr("common.saved"))
                }
            }
        },
        onDismiss = { showMemberPicker = false },
    )

    // Xiaoxing-style Preferential / Discount dialog (supports both "优惠" and "原价" input modes)
    XiaoxingPreferentialDialog(
        show = showDiscountDialog,
        actualAmountCents = calcState.amountCentsOrNull() ?: 0L,
        initialPreferentialCents = preferentialCents,
        currencyCode = selectedCurrency?.code ?: "CNY",
        onConfirm = { cents ->
            preferentialCents = cents.coerceAtLeast(0L)
            showDiscountDialog = false
        },
        onInvalidRaw = { onShowNotice(tr("detail.create.raw_too_low")) },
        onDismiss = { showDiscountDialog = false },
    )

    // Xiaoxing-style refund list & editor sheets
    DetailRefundListSheet(
        show = showRefundListSheet,
        detailType = detailType,
        mainAmountCents = calcState.amountCentsOrNull() ?: 0L,
        mainCurrencyId = currencyId,
        currencyCode = selectedCurrency?.code ?: "CNY",
        currencies = currencies,
        refunds = refunds,
        accounts = accounts,
        onAddNew = {
            showRefundListSheet = false
            editingRefundIndex = -1
            showRefundEditorSheet = true
        },
        onEdit = { idx ->
            showRefundListSheet = false
            editingRefundIndex = idx
            showRefundEditorSheet = true
        },
        onDelete = { idx ->
            refunds = refunds.filterIndexed { i, _ -> i != idx }
        },
        onDismiss = { showRefundListSheet = false },
    )

    DetailRefundEditorSheet(
        show = showRefundEditorSheet,
        detailType = detailType,
        mainAmountCents = calcState.amountCentsOrNull() ?: 0L,
        existingOtherRefundsCents = remember(refunds, editingRefundIndex, currencies, currencyId) {
            val inputRate = currencies[currencyId]?.rate?.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
            refunds.filterIndexed { i, _ -> i != editingRefundIndex }.sumOf { r ->
                val rRate = currencies[r.currencyId]?.rate?.takeIf { it.isFinite() && it > 0.0 } ?: inputRate
                Money.convert(r.amountCents, rRate, inputRate)
            }
        },
        initialDraft = refunds.getOrNull(editingRefundIndex),
        defaultAccountId = (if (editingRefundIndex < 0) rememberedRefundAccountId.takeIf { it > 0L } else null) ?: selectedAccountId,
        currencyId = currencyId,
        currencyCode = selectedCurrency?.code ?: "CNY",
        currencies = currencies,
        accounts = accounts,
        accountGroups = accountGroups,
        balances = balances,
        amountsHidden = amountsHidden,
        onToggleAmountsHidden = onToggleAmountsHidden,
        masterRepo = masterRepo,
        bookId = activeBookId,
        isEditMode = editingRefundIndex in refunds.indices,
        onSave = { draft, rememberAccount ->
            val isNewRefund = editingRefundIndex !in refunds.indices
            refunds = if (!isNewRefund) {
                refunds.mapIndexed { i, old -> if (i == editingRefundIndex) draft else old }
            } else {
                refunds + draft
            }
            if (rememberAccount && isNewRefund) {
                val key = if (detailType == 1) "refund_account_income" else "refund_account_speeding"
                rememberedRefundAccountId = draft.accountId
                scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    StarroadDatabase.getInstance(appContext).appConfigDao().put(
                        AppConfigEntity(key, draft.accountId.toString()),
                    )
                }
            }
            showRefundEditorSheet = false
        },
        onDelete = {
            if (editingRefundIndex in refunds.indices) {
                refunds = refunds.filterIndexed { i, _ -> i != editingRefundIndex }
            }
            showRefundEditorSheet = false
        },
        onError = onShowNotice,
        onDismiss = { showRefundEditorSheet = false },
    )

    // Transfer handling fee dialog (Xiaoxing DetailUtilBag.r)
    AppDialog(
        show = showHandlingFeeDialog,
        title = tr("detail.create.fee_dialog_title"),
        summary = tr("detail.create.fee_dialog_summary"),
        onDismissRequest = { showHandlingFeeDialog = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetTextField(
                state = handlingFeeInput,
                label = tr("detail.create.fee_dialog_label", selectedCurrency?.code ?: "CNY"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            SheetCard(insideMargin = PaddingValues(0.dp)) {
                BasicComponent(
                    title = tr("detail.create.fee_discount"),
                    endActions = {
                        Switch(
                            checked = handlingFeeDiscount,
                            onCheckedChange = { handlingFeeDiscount = it },
                        )
                    },
                    onClick = { handlingFeeDiscount = !handlingFeeDiscount },
                )
                BasicComponent(
                    title = tr("detail.create.fee_included"),
                    endActions = {
                        Switch(
                            checked = inclHandlingFee,
                            onCheckedChange = { inclHandlingFee = it },
                        )
                    },
                    onClick = { inclHandlingFee = !inclHandlingFee },
                )
            }
            DialogActionRow(
                onDismiss = { showHandlingFeeDialog = false },
                onConfirm = {
                    val cents = (Money.yuanStringToCents(handlingFeeInput.text.toString()) ?: 0L).coerceAtLeast(0L)
                    handlingFeeCents = if (handlingFeeDiscount) -cents else cents
                    outIncludeHandlingFee = inclHandlingFee
                    showHandlingFeeDialog = false
                },
            )
        }
    }

    // Borrow interest dialog (Xiaoxing glide.d.k)
    AppDialog(
        show = showInterestDialog,
        title = tr("detail.create.interest_title"),
        summary = tr("detail.create.interest_dialog_summary"),
        onDismissRequest = { showInterestDialog = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetTextField(
                state = interestInput,
                label = tr("detail.create.interest_dialog_label", selectedCurrency?.code ?: "CNY"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            DialogActionRow(
                onDismiss = { showInterestDialog = false },
                onConfirm = {
                    interestCents = (Money.yuanStringToCents(interestInput.text.toString()) ?: 0L).coerceAtLeast(0L)
                    showInterestDialog = false
                },
            )
        }
    }

    // Borrow date edit/clear menu (Xiaoxing detail_borrow_date)
    AppBottomSheet(
        show = showBorrowDateMenu,
        title = tr("detail.create.chip_borrow_date"),
        onDismissRequest = { showBorrowDateMenu = false },
    ) { p ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 16.dp),
        ) {
            BasicComponent(
                title = tr("detail.create.edit_date"),
                startAction = {
                    ColoredSymbolBadge(iconDate, SettingsAccents.Blue, sizeDp = 30, iconSizeDp = 16, cornerDp = 8)
                },
                onClick = {
                    showBorrowDateMenu = false
                    pickingBorrowDate = true
                    datePickerInitialTab = 0
                    showDatePicker = true
                },
            )
            BasicComponent(
                title = tr("detail.create.clear_date"),
                startAction = {
                    ColoredSymbolBadge(iconClose, SettingsAccents.Gray, sizeDp = 30, iconSizeDp = 16, cornerDp = 8)
                },
                onClick = {
                    showBorrowDateMenu = false
                    borrowDateMs = 0L
                },
            )
        }
    }

    // Location edit/clear menu
    AppBottomSheet(
        show = showLocationMenu,
        title = tr("detail.create.location"),
        onDismissRequest = { showLocationMenu = false },
    ) { p ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 16.dp),
        ) {
            BasicComponent(
                title = tr("detail.create.update_location"),
                summary = locationAddress,
                onClick = {
                    showLocationMenu = false
                    if (DetailMediaAndFilterStore.hasLocationPermission(appContext)) {
                        fetchAndSaveLocation()
                    } else {
                        locationPermLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                },
            )
            BasicComponent(
                title = tr("detail.create.clear_location"),
                onClick = {
                    showLocationMenu = false
                    locationId = 0L
                    locationAddress = null
                },
            )
        }
    }

    AppDialog(
        show = showSplitDialog,
        title = tr("detail.split.title"),
        summary = tr("detail.split.summary"),
        onDismissRequest = { if (!splitSubmitting) showSplitDialog = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .sheetMaxHeight(0.50f)
                    .overScrollVertical()
                    .verticalScroll(rememberScrollState(), overscrollEffect = null),
            ) {
                for (i in 0 until splitRowCount) {
                    val (amtState, rmkState) = splitRows[i]
                    SheetTextField(
                        state = amtState,
                        label = tr("detail.split.amount_label", i + 1),
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SheetTextField(
                        state = rmkState,
                        label = tr("detail.split.remark_label", i + 1),
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (splitRowCount < splitRows.size) {
                    TextButton(
                        text = tr("detail.split.add_part"),
                        onClick = { splitRowCount++ },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            DialogActionRow(
                onDismiss = { if (!splitSubmitting) showSplitDialog = false },
                confirmEnabled = !splitSubmitting,
                onConfirm = {
                    if (splitSubmitting) return@DialogActionRow
                    val id = editDetailId ?: return@DialogActionRow
                    val parts = (0 until splitRowCount).map { i ->
                        val amt = Money.yuanStringToCents(splitRows[i].first.text.toString()) ?: 0L
                        amt to splitRows[i].second.text.toString()
                    }
                    if (parts.size < 2) {
                        onShowNotice(tr("detail.split.error_min_parts"))
                        return@DialogActionRow
                    }
                    if (parts.any { it.first <= 0L }) {
                        onShowNotice(tr("detail.error.invalid_amount"))
                        return@DialogActionRow
                    }
                    val sum = parts.sumOf { it.first }
                    if (sum != splitTargetCents) {
                        onShowNotice(
                            tr(
                                "detail.split.error_sum_mismatch_detail",
                                Money.format(sum, showSymbol = false, grouping = false),
                                Money.format(splitTargetCents, showSymbol = false, grouping = false),
                            ),
                        )
                        return@DialogActionRow
                    }
                    splitSubmitting = true
                    scope.launch {
                        when (val res = detailRepository.splitDetail(detailId = id, parts = parts)) {
                            is SplitDetailResult.Success -> {
                                splitSubmitting = false
                                showSplitDialog = false
                                onShowNotice(tr("detail.split.done", parts.size))
                                onBack()
                            }
                            is SplitDetailResult.Failed -> {
                                splitSubmitting = false
                                val message = if (res.partIndex > 0) {
                                    tr("detail.split.part_error", res.partIndex, tr(res.messageKey))
                                } else {
                                    tr(res.messageKey)
                                }
                                onShowNotice(message)
                            }
                        }
                    }
                },
            )
        }
    }

    AppBottomSheet(
        show = showLinkedGroupSheet,
        title = tr("detail.create.linked_group_sheet", linkedGroupItems.size),
        onDismissRequest = { showLinkedGroupSheet = false },
    ) { p ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.68f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(start = 12.dp, end = 12.dp, top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                linkedGroupItems.forEach { item ->
                    BasicComponent(
                        title = item.smallTypeName.orEmpty().ifBlank { tr("common.uncategorized") },
                        summary = listOfNotNull(
                            dayFmt.format(Date(item.timeMs)),
                            item.remark?.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        endActions = {
                            Text(
                                text = Money.format(item.amountCents, baseCurrency?.code ?: "CNY", hidden = amountsHidden),
                                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                            )
                        },
                    )
                }
            }
            Button(
                onClick = {
                    val lid = loadedLinkId
                    if (lid > 0L) {
                        scope.launch {
                            val n = detailRepository.duplicateLinkedGroup(lid)
                            showLinkedGroupSheet = false
                            if (n > 0) onShowNotice(tr("detail.create.linked_group_copied", n))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(tr("detail.create.copy_group"), color = MiuixTheme.colorScheme.onPrimary)
            }
        }
    }

    AppDialog(
        show = showIncludeDialog,
        title = tr("detail.create.include_dialog_title"),
        onDismissRequest = { showIncludeDialog = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                BasicComponent(
                    title = tr("detail.create.include_not_income"),
                    summary = tr("detail.create.include_not_income_summary"),
                    endActions = {
                        if (isNotInclude) Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary)
                    },
                    onClick = { isNotInclude = !isNotInclude },
                )
                BasicComponent(
                    title = tr("detail.create.include_not_budget"),
                    summary = tr("detail.create.include_not_budget_summary"),
                    endActions = {
                        if (isReimbursement) Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary)
                    },
                    onClick = { isReimbursement = !isReimbursement },
                )
            }
            DialogTextButton(
                text = tr("common.confirm"),
                onClick = { showIncludeDialog = false },
                role = top.yukonga.miuix.kmp.glass.GlassDialogButtonRole.Primary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    AppConfirmDialog(
        show = showCancelBxConfirm,
        title = tr("detail.create.cancel_bx_title"),
        summary = tr("detail.create.cancel_bx_summary"),
        confirmText = tr("common.confirm"),
        onConfirm = {
            bx = 0
            showCancelBxConfirm = false
        },
        onDismissRequest = { showCancelBxConfirm = false },
    )

    AppConfirmDialog(
        show = showDeleteConfirm,
        title = tr("detail.create.delete_entry"),
        summary = tr("detail.create.delete_entry_confirm"),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            showDeleteConfirm = false
            val id = editDetailId ?: return@AppConfirmDialog
            scope.launch {
                detailRepository.softDeleteDetails(listOf(id))
                onShowNotice(tr("common.deleted"))
                onBack()
            }
        },
        onDismissRequest = { showDeleteConfirm = false },
    )

    AppBottomSheet(
        show = showTemplateSheet,
        title = tr("template.title"),
        onDismissRequest = { showTemplateSheet = false },
        endAction = {
            SheetTextAction(
                text = tr("template.manage"),
                icon = iconEdit,
                onClick = { showTemplateSheet = false; onOpenTemplateList() },
            )
        },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.65f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(top = sheetPadding.calculateTopPadding() + 8.dp, bottom = sheetPadding.calculateBottomPadding() + 16.dp),
        ) {
            BasicComponent(
                title = tr("template.save_current"),
                startAction = {
                    ColoredSymbolBadge(iconAdd, SettingsAccents.Blue, sizeDp = 30, iconSizeDp = 16, cornerDp = 8)
                },
                onClick = {
                    showTemplateSheet = false
                    templateNameInput.setTextAndPlaceCursorAtEnd(selectedSmall?.name.orEmpty())
                    showSaveTemplateDialog = true
                },
            )
            if (activeTemplates.isNotEmpty()) {
                activeTemplates.forEachIndexed { idx, tpl ->
                    BasicComponent(
                        title = tpl.name,
                        summary = listOfNotNull(
                            tpl.smallTypeName,
                            if (tpl.amountCents > 0L) Money.format(tpl.amountCents, currencies[tpl.currencyId]?.code ?: "CNY") else null,
                        ).joinToString(" · "),
                        onClick = {
                            showTemplateSheet = false
                            applyTemplate(tpl)
                        },
                    )
                }
            }
        }
    }

    AppDialog(
        show = showSaveTemplateDialog,
        title = tr("template.save_current"),
        onDismissRequest = { showSaveTemplateDialog = false },
    ) {
        SheetTextField(
            state = templateNameInput,
            label = tr("template.field_name"),
            useLabelAsPlaceholder = true,
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        DialogActionRow(
            onDismiss = { showSaveTemplateDialog = false },
            confirmText = tr("common.save"),
            onConfirm = {
                val name = templateNameInput.text.toString().trim()
                val repo = templateRepository
                if (name.isEmpty()) {
                    onShowNotice(tr("template.error_name"))
                } else if (repo != null) {
                    showSaveTemplateDialog = false
                    val tpl = TemplateEntity(
                        bookId = activeBookId,
                        name = name,
                        detailType = detailType,
                        amountCents = calcState.amountCentsOrNull() ?: 0L,
                        currencyId = currencyId,
                        bigTypeId = if (detailType in 0..1) selectedBigId else 0L,
                        bigTypeName = activeBigCategories.firstOrNull { it.id == selectedBigId }?.name,
                        smallTypeId = if (detailType in 0..1) selectedSmallId else 0L,
                        smallTypeName = selectedSmall?.name,
                        accountId = selectedAccountId,
                        account2Id = if (detailType in 2..3) selectedAccount2Id else 0L,
                        tagId = selectedTagIds.firstOrNull() ?: 0L,
                        tagName = selectedTagIds.mapNotNull { id -> activeTags.firstOrNull { it.id == id }?.name }.joinToString(",").ifEmpty { null },
                        tagIds = TagCodec.encodeTagIds(selectedTagIds),
                        shopId = selectedShopId,
                        shopName = activeShops.firstOrNull { it.id == selectedShopId }?.name,
                        memberId = selectedMemberId,
                        remark = remarkState.text.toString().trim().ifEmpty { null },
                        preferentialCents = preferentialCents,
                        handlingFeeCents = if (detailType == 2) handlingFeeCents else 0L,
                        outIncludeHandlingFee = if (outIncludeHandlingFee) 1 else 0,
                        interestCents = if (detailType == 3) interestCents else 0L,
                        isPre = if (isPre) 1 else 0,
                        bx = if (detailType == 0 && !isPre) bx else 0,
                        isReimbursement = if (isReimbursement) 1 else 0,
                        isNotInclude = if (isNotInclude) 1 else 0,
                    )
                    scope.launch {
                        repo.saveTemplate(tpl)
                        onShowNotice(tr("template.saved_done"))
                    }
                }
            },
        )
    }

    AppBottomSheet(
        show = showInstallmentSheet,
        title = tr("detail.installment.title"),
        onDismissRequest = { showInstallmentSheet = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.75f)
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (selectedAcc1?.type == 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionCapsule(
                        label = tr("detail.installment.consume"),
                        selected = !instBillType,
                        onClick = { instBillType = false },
                    )
                    ActionCapsule(
                        label = tr("detail.installment.bill"),
                        selected = instBillType,
                        onClick = { instBillType = true },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(3, 6, 12, 24).forEach { p ->
                    ActionCapsule(
                        label = tr("cycle.period_chip", p),
                        selected = instCountState.text.toString().toIntOrNull() == p,
                        onClick = { instCountState.setTextAndPlaceCursorAtEnd(p.toString()) },
                    )
                }
            }
            SheetTextField(
                state = instCountState,
                label = tr("cycle.field.total_count"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            SheetTextField(
                state = instFeeState,
                label = tr("cycle.field.handling_fee"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    val amt = calcState.amountCentsOrNull() ?: 0L
                    val periods = instCountState.text.toString().toIntOrNull()?.coerceIn(1, 360) ?: 12
                    val fee = Money.yuanStringToCents(instFeeState.text.toString())?.coerceAtLeast(0L) ?: 0L
                    val repo = cycleRepository
                    if (amt <= 0L || selectedAccountId <= 0L || repo == null) {
                        onShowNotice(tr("detail.error.invalid_amount"))
                        return@Button
                    }
                    val resolvedTagName = selectedTagIds
                        .mapNotNull { id -> activeTags.firstOrNull { it.id == id }?.name }
                        .joinToString(",")
                        .ifEmpty { null }
                    val plan = CyclePlanEntity(
                        bookId = activeBookId,
                        cycleType = if (instBillType) {
                            CycleEngine.CYCLE_BILL_INSTALLMENT
                        } else {
                            CycleEngine.CYCLE_CONSUME_INSTALLMENT
                        },
                        name = selectedSmall?.name ?: if (instBillType) {
                            tr("cycle.type.bill_installment")
                        } else {
                            tr("cycle.type.consume_installment")
                        },
                        detailType = if (instBillType) 4 else 0,
                        isNotInclude = if (isNotInclude) 1 else 0,
                        isReimbursement = if (isReimbursement) 1 else 0,
                        amountCents = amt,
                        currencyId = currencyId,
                        bigTypeId = selectedBigId,
                        bigTypeName = selectedBig?.name,
                        smallTypeId = selectedSmallId,
                        smallTypeName = selectedSmall?.name,
                        accountId = selectedAccountId,
                        tagId = selectedTagIds.firstOrNull() ?: 0L,
                        tagName = resolvedTagName,
                        tagIds = TagCodec.encodeTagIds(selectedTagIds),
                        remark = remarkState.text.toString().trim().ifEmpty { null },
                        frequencyType = CycleEngine.FREQ_MONTHLY,
                        startTimeMs = timeMs,
                        nextRunTimeMs = timeMs,
                        endMode = CycleEngine.END_BY_COUNT,
                        totalCount = periods,
                        handlingFeeCents = fee,
                        handlingFeeMode = 0,
                        outIncludeHandlingFee = if (outIncludeHandlingFee) 1 else 0,
                    )
                    showInstallmentSheet = false
                    scope.launch {
                        runCatching { repo.savePlan(plan, executeImmediately = false) }
                            .onSuccess {
                                onShowNotice(tr("common.saved"))
                                onBack()
                            }
                            .onFailure { onShowNotice(it.message ?: tr("cycle.save_failed")) }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
            }
        }
    }
}

