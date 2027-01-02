package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.AccountGroupEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.db.TemplateEntity
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.repo.MasterDataRules
import com.kelsuita.starroad.data.repo.TemplateRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.Money
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun TemplateListPage(
    templates: List<TemplateEntity>,
    accounts: List<AccountEntity>,
    currencies: Map<Int, CurrencyEntity>,
    templateRepository: TemplateRepository,
    onBack: () -> Unit,
    onCreateTemplate: () -> Unit,
    onEditTemplate: (Long) -> Unit,
    onUseTemplate: (TemplateEntity) -> Unit,
    onShowNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()
    var deleteTarget by remember { mutableStateOf<TemplateEntity?>(null) }
    val accountNames = rememberAccountNames(accounts)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("template.title"),
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = scrollController.isScrolled,
                scrollBehavior = scrollController.scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateTemplate,
                modifier = Modifier.fabSafePadding(),
            ) {
                Icon(iconAdd, tr("template.create"), tint = MiuixTheme.colorScheme.onPrimary)
            }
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
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection)
                        .verticalScroll(scrollController.scrollState, overscrollEffect = null)
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            top = innerPadding.calculateTopPadding() + 8.dp,
                            bottom = pageBottomPadding(innerPadding, 96.dp),
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (templates.isEmpty()) {
                        Card(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ColoredSymbolBadge(
                                    icon = iconNotes,
                                    color = MiuixTheme.colorScheme.tertiaryContainer,
                                    tint = MiuixTheme.colorScheme.onTertiaryContainer,
                                    sizeDp = 44,
                                    iconSizeDp = 24,
                                    cornerDp = 12,
                                )
                                Text(tr("template.empty_title"), style = MiuixTheme.textStyles.headline2, color = MiuixTheme.colorScheme.onSurface)
                                Text(tr("template.empty_summary"), style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                            }
                        }
                    } else {
                        DragReorderCard(
                            items = templates,
                            itemKey = { it.id },
                            onReorder = { next ->
                                scope.launch { templateRepository.reorderTemplates(next.map { it.id }) }
                            },
                        ) { tpl, _ ->
                            val code = currencies[tpl.currencyId]?.code ?: "CNY"
                            val sub = buildList {
                                add(
                                    when (tpl.detailType) {
                                        1 -> tr("detail.type.income")
                                        2 -> tr("detail.type.transfer")
                                        3 -> tr("detail.type.borrow")
                                        else -> tr("detail.type.expense")
                                    },
                                )
                                tpl.smallTypeName?.takeIf { it.isNotBlank() }?.let { add(it) }
                                accountNames[tpl.accountId]?.let { add(it) }
                                if (tpl.amountCents > 0L) add(Money.format(tpl.amountCents, code))
                                if (tpl.isAutoSave != 0) add(tr("template.badge_auto"))
                            }.joinToString(" · ")
                            BasicComponent(
                                title = tpl.name,
                                summary = sub,
                                startAction = {
                                    Icon(iconDragHandle, null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                },
                                endActions = {
                                    IconButton(onClick = { onEditTemplate(tpl.id) }) {
                                        Icon(iconEdit, tr("common.edit"), modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { deleteTarget = tpl }) {
                                        Icon(iconDelete, tr("common.delete"), tint = MiuixTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                },
                                onClick = { onUseTemplate(tpl) },
                            )
                        }
                    }
                }
            }
        }
    }

    AppConfirmDialog(
        show = deleteTarget != null,
        title = tr("template.delete_title"),
        summary = tr("template.delete_summary"),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            val target = deleteTarget ?: return@AppConfirmDialog
            deleteTarget = null
            scope.launch {
                templateRepository.deleteTemplate(target.id)
                onShowNotice(tr("common.deleted"))
            }
        },
        onDismissRequest = { deleteTarget = null },
    )
}

private data class TemplateEditFormSnapshot(
    val name: String,
    val amount: String,
    val remark: String,
    val fee: String,
    val interest: String,
    val detailType: Int,
    val currencyId: Int,
    val bigTypeId: Long,
    val smallTypeId: Long,
    val accountId: Long,
    val account2Id: Long,
    val tagId: Long,
    val tagIdsCsv: String?,
    val outIncludeHandlingFee: Boolean,
    val shopId: Long,
    val isAutoSave: Boolean,
    val bx: Boolean,
    val isPre: Boolean,
    val isNotInclude: Boolean,
    val isReimbursement: Boolean,
)

@Composable
internal fun TemplateEditPage(
    templateId: Long?,
    currentBook: BookEntity?,
    templates: List<TemplateEntity>,
    accounts: List<AccountEntity>,
    accountGroups: List<AccountGroupEntity>,
    balances: Map<Long, Long>,
    currencies: Map<Int, CurrencyEntity>,
    bigCategories: List<CategoryBigEntity>,
    smallCategories: List<CategorySmallEntity>,
    tags: List<TagEntity>,
    shops: List<ShopEntity>,
    amountsHidden: Boolean,
    onToggleAmountsHidden: () -> Unit,
    templateRepository: TemplateRepository,
    masterRepo: MasterDataRepository? = null,
    onOpenCategoryManage: ((Int) -> Unit)? = null,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()

    val existing = remember(templateId, templates) { templateId?.let { id -> templates.firstOrNull { it.id == id } } }
    val nameState = rememberTextFieldState(existing?.name.orEmpty())
    val amountState = rememberTextFieldState(
        existing?.takeIf { it.amountCents > 0L }
            ?.let { Money.format(it.amountCents, showSymbol = false, grouping = false) }.orEmpty(),
    )
    val remarkState = rememberTextFieldState(existing?.remark.orEmpty())
    val feeState = rememberTextFieldState(
        existing?.takeIf { it.handlingFeeCents > 0L }
            ?.let { Money.format(it.handlingFeeCents, showSymbol = false, grouping = false) }.orEmpty(),
    )
    val interestState = rememberTextFieldState(
        existing?.takeIf { it.interestCents > 0L }
            ?.let { Money.format(it.interestCents, showSymbol = false, grouping = false) }.orEmpty(),
    )

    var detailType by remember { mutableIntStateOf(existing?.detailType ?: 0) }
    var currencyId by remember { mutableIntStateOf(existing?.currencyId ?: currentBook?.currencyId ?: 0) }
    var bigTypeId by remember { mutableLongStateOf(existing?.bigTypeId ?: 0L) }
    var smallTypeId by remember { mutableLongStateOf(existing?.smallTypeId ?: 0L) }
    var accountId by remember { mutableLongStateOf(existing?.accountId ?: 0L) }
    var account2Id by remember { mutableLongStateOf(existing?.account2Id ?: 0L) }
    var tagId by remember { mutableLongStateOf(existing?.tagId ?: 0L) }
    var tagIdsCsv by remember { mutableStateOf(existing?.tagIds) }
    var outIncludeHandlingFee by remember { mutableStateOf((existing?.outIncludeHandlingFee ?: 1) != 0) }
    var shopId by remember { mutableLongStateOf(existing?.shopId ?: 0L) }
    var isAutoSave by remember { mutableStateOf((existing?.isAutoSave ?: 0) != 0) }
    var bx by remember { mutableStateOf((existing?.bx ?: 0) == 1) }
    var isPre by remember { mutableStateOf((existing?.isPre ?: 0) != 0) }
    var isNotInclude by remember { mutableStateOf((existing?.isNotInclude ?: 0) != 0) }
    var isReimbursement by remember { mutableStateOf((existing?.isReimbursement ?: 0) != 0) }

    var showCategoryPicker by remember { mutableStateOf(false) }
    var showAccountPicker by remember { mutableStateOf(false) }
    var pickingAccount2 by remember { mutableStateOf(false) }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var showTagPicker by remember { mutableStateOf(false) }
    var showShopPicker by remember { mutableStateOf(false) }
    var savingTemplate by remember { mutableStateOf(false) }

    val typedBigs = remember(bigCategories, detailType) { bigCategories.filter { it.detailType == detailType && it.isDeleted == 0 } }
    val typedSmalls = remember(smallCategories, detailType) { smallCategories.filter { it.detailType == detailType && it.isDeleted == 0 } }
    LaunchedEffect(existing, accounts) {
        if (existing == null && accountId == 0L && accounts.isNotEmpty()) {
            accountId = accounts.first().id
        }
    }
    LaunchedEffect(typedSmalls, detailType) {
        if (detailType in 0..1 && typedSmalls.none { it.id == smallTypeId }) {
            val first = typedSmalls.firstOrNull()
            smallTypeId = first?.id ?: 0L
            bigTypeId = first?.bigTypeId ?: 0L
        }
    }

    fun formSnapshot() = TemplateEditFormSnapshot(
        name = nameState.text.toString(),
        amount = amountState.text.toString(),
        remark = remarkState.text.toString(),
        fee = feeState.text.toString(),
        interest = interestState.text.toString(),
        detailType = detailType,
        currencyId = currencyId,
        bigTypeId = bigTypeId,
        smallTypeId = smallTypeId,
        accountId = accountId,
        account2Id = account2Id,
        tagId = tagId,
        tagIdsCsv = tagIdsCsv,
        outIncludeHandlingFee = outIncludeHandlingFee,
        shopId = shopId,
        isAutoSave = isAutoSave,
        bx = bx,
        isPre = isPre,
        isNotInclude = isNotInclude,
        isReimbursement = isReimbursement,
    )
    var initialFormSnapshot by remember(templateId) { mutableStateOf<TemplateEditFormSnapshot?>(null) }
    val templateBaselineReady = templateId != null ||
        ((smallTypeId != 0L || smallCategories.isEmpty()) && (accountId != 0L || accounts.isEmpty()))
    LaunchedEffect(templateId, templateBaselineReady) {
        if (templateBaselineReady && initialFormSnapshot == null) {
            withFrameNanos { }
            initialFormSnapshot = formSnapshot()
        }
    }
    val hasUnsavedChanges = initialFormSnapshot != null && formSnapshot() != initialFormSnapshot
    val requestExit = rememberUnsavedChangesExitGuard(hasUnsavedChanges, onBack)

    fun submit() {
        if (savingTemplate) return
        val name = nameState.text.toString().trim()
        if (name.isEmpty()) {
            onShowNotice(tr("template.error_name"))
            return
        }
        val cents = Money.yuanStringToCents(amountState.text.toString()) ?: 0L
        if (isAutoSave && cents <= 0L) {
            onShowNotice(tr("template.error_auto_amount"))
            return
        }
        if (isAutoSave && accountId <= 0L) {
            onShowNotice(tr("detail.error.account_required"))
            return
        }
        if (detailType in 2..3 && (accountId <= 0L || account2Id <= 0L || accountId == account2Id)) {
            onShowNotice(tr("detail.error.transfer_same_account"))
            return
        }
        val big = bigCategories.firstOrNull { it.id == bigTypeId }
        val small = smallCategories.firstOrNull { it.id == smallTypeId }
        val tag = tags.firstOrNull { it.id == tagId }
        val shop = shops.firstOrNull { it.id == shopId }
        val parsedFee = Money.yuanStringToCents(feeState.text.toString())?.coerceAtLeast(0L) ?: 0L
        val parsedInterest = Money.yuanStringToCents(interestState.text.toString())?.coerceAtLeast(0L) ?: 0L
        val entity = TemplateEntity(
            id = existing?.id ?: 0L,
            bookId = existing?.bookId ?: (currentBook?.id ?: 1L),
            name = name,
            detailType = detailType,
            amountCents = cents.coerceAtLeast(0L),
            currencyId = currencyId,
            bigTypeId = if (detailType in 0..1) bigTypeId else 0L,
            bigTypeName = if (detailType in 0..1) big?.name else null,
            smallTypeId = if (detailType in 0..1) smallTypeId else 0L,
            smallTypeName = if (detailType in 0..1) small?.name else null,
            accountId = accountId,
            account2Id = if (detailType in 2..3) account2Id else 0L,
            tagId = tagId,
            tagName = tag?.name,
            tagIds = tagIdsCsv,
            shopId = shopId,
            shopName = shop?.name,
            remark = remarkState.text.toString().trim().ifEmpty { null },
            preferentialCents = existing?.preferentialCents ?: 0L,
            handlingFeeCents = if (detailType == 2) parsedFee else 0L,
            outIncludeHandlingFee = if (outIncludeHandlingFee) 1 else 0,
            interestCents = if (detailType == 3) parsedInterest else 0L,
            isPre = if (detailType in 0..1 && isPre) 1 else 0,
            bx = if (detailType == 0 && !isPre && bx) 1 else 0,
            isReimbursement = if (detailType in 0..1 && isReimbursement) 1 else 0,
            isNotInclude = if (isNotInclude) 1 else 0,
            isAutoSave = if (isAutoSave) 1 else 0,
            sortOrder = existing?.sortOrder ?: 0L,
            createdAtMs = existing?.createdAtMs ?: 0L,
        )
        savingTemplate = true
        scope.launch {
            try {
                runCatching { templateRepository.saveTemplate(entity) }
                    .onSuccess {
                        onShowNotice(tr("common.saved"))
                        onBack()
                    }
                    .onFailure { onShowNotice(it.message ?: tr("template.save_failed")) }
            } finally {
                savingTemplate = false
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr(if (existing == null) "template.create" else "template.edit"),
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = scrollController.isScrolled,
                scrollBehavior = scrollController.scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = requestExit, icon = iconBack, contentDescription = tr("common.back"))
                },
                actions = {
                    TopBarIconButton(
                        onClick = ::submit,
                        icon = iconOk,
                        contentDescription = tr("common.save"),
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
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
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection)
                        .verticalScroll(scrollController.scrollState, overscrollEffect = null)
                        .imePadding()
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            top = innerPadding.calculateTopPadding() + 8.dp,
                            bottom = pageBottomPadding(innerPadding, 32.dp),
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SegmentedTypeRow(
                        tabs = listOf(
                            tr("detail.type.expense"),
                            tr("detail.type.income"),
                            tr("detail.type.transfer"),
                            tr("detail.type.borrow"),
                        ),
                        selectedIndex = detailType,
                        onSelect = { detailType = it },
                    )
                    TextField(
                        state = nameState,
                        label = tr("template.field_name"),
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextField(
                        state = amountState,
                        label = tr("template.field_amount"),
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (detailType == 2) {
                        TextField(
                            state = feeState,
                            label = tr("cycle.field.handling_fee"),
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (detailType == 3) {
                        TextField(
                            state = interestState,
                            label = tr("cycle.field.interest"),
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        if (detailType in 0..1) {
                            BasicComponent(
                                title = tr("cycle.field.category"),
                                endActions = {
                                    Text(smallCategories.firstOrNull { it.id == smallTypeId }?.name ?: tr("detail.error.missing_category"), color = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                },
                                onClick = { showCategoryPicker = true },
                            )
                        }
                        BasicComponent(
                            title = if (detailType in 2..3) tr("detail.create.account_from") else tr("detail.create.account"),
                            endActions = {
                                Text(accounts.firstOrNull { it.id == accountId }?.name ?: tr("detail.create.account_pick"), color = MiuixTheme.colorScheme.onSurfaceVariantActions)
                            },
                            onClick = { pickingAccount2 = false; showAccountPicker = true },
                        )
                        if (detailType in 2..3) {
                            BasicComponent(
                                title = tr("detail.create.account_to"),
                                endActions = {
                                    Text(accounts.firstOrNull { it.id == account2Id }?.name ?: tr("detail.create.account_pick"), color = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                },
                                onClick = { pickingAccount2 = true; showAccountPicker = true },
                            )
                        }
                        BasicComponent(
                            title = tr("picker.currency.title"),
                            endActions = { Text(currencies[currencyId]?.code ?: "CNY", color = MiuixTheme.colorScheme.onSurfaceVariantActions) },
                            onClick = { showCurrencyPicker = true },
                        )
                        BasicComponent(
                            title = tr("detail.create.chip_tag"),
                            endActions = { Text(tags.firstOrNull { it.id == tagId }?.name ?: tr("common.none"), color = MiuixTheme.colorScheme.onSurfaceVariantActions) },
                            onClick = { showTagPicker = true },
                        )
                        BasicComponent(
                            title = tr("detail.create.chip_shop"),
                            endActions = { Text(shops.firstOrNull { it.id == shopId }?.name ?: tr("common.none"), color = MiuixTheme.colorScheme.onSurfaceVariantActions) },
                            onClick = { showShopPicker = true },
                        )
                    }

                    TextField(
                        state = remarkState,
                        label = tr("detail.create.remark_hint"),
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        SwitchPreference(
                            title = tr("template.field_auto_save"),
                            summary = tr("template.field_auto_save_summary"),
                            checked = isAutoSave,
                            onCheckedChange = { isAutoSave = it },
                        )
                        if (detailType == 0) {
                            SwitchPreference(
                                title = tr("detail.create.chip_bx_pending"),
                                checked = bx,
                                onCheckedChange = { bx = it; if (it) isPre = false },
                            )
                        }
                        if (detailType in 0..1) {
                            SwitchPreference(
                                title = tr(if (detailType == 1) "detail.create.chip_receivable" else "detail.create.chip_payable"),
                                checked = isPre,
                                onCheckedChange = { isPre = it; if (it) bx = false },
                            )
                            SwitchPreference(
                                title = tr("detail.create.chip_no_budget"),
                                checked = isReimbursement,
                                onCheckedChange = { isReimbursement = it },
                            )
                        }
                        SwitchPreference(
                            title = tr("detail.create.chip_not_include"),
                            checked = isNotInclude,
                            onCheckedChange = { isNotInclude = it },
                        )
                        if (detailType == 2) {
                            SwitchPreference(
                                title = tr("cycle.switch.fee_outside"),
                                checked = outIncludeHandlingFee,
                                onCheckedChange = { outIncludeHandlingFee = it },
                            )
                        }
                    }

                    Button(
                        onClick = ::submit,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                    }
                }
            }
        }
    }

    CategoryPickerSheet(
        show = showCategoryPicker,
        bigCategories = typedBigs,
        smallCategories = typedSmalls,
        selectedSmallId = smallTypeId,
        detailType = detailType,
        bookId = currentBook?.id ?: 1L,
        masterRepo = masterRepo,
        onSelect = { big, small -> bigTypeId = big.id; smallTypeId = small.id },
        onManageCategories = onOpenCategoryManage?.let { open -> { open(detailType) } },
        onShowNotice = onShowNotice,
        onDismiss = { showCategoryPicker = false },
    )
    AccountPickerSheet(
        show = showAccountPicker,
        accounts = accounts,
        accountGroups = accountGroups,
        balances = balances,
        currencies = currencies,
        selectedAccountId = if (pickingAccount2) account2Id else accountId,
        amountsHidden = amountsHidden,
        onToggleAmountsHidden = onToggleAmountsHidden,
        canMulti = false,
        totalAmountCents = 0L,
        initialMulti = emptyList(),
        masterRepo = masterRepo,
        bookId = currentBook?.id ?: 1L,
        defaultCurrencyId = currentBook?.currencyId ?: 0,
        onAccountCreated = { acc ->
            if (pickingAccount2) account2Id = acc.id else accountId = acc.id
        },
        onShowNotice = onShowNotice,
        onSelectSingle = { acc -> if (pickingAccount2) account2Id = acc.id else accountId = acc.id },
        onConfirmMulti = {},
        onDismiss = { showAccountPicker = false },
    )
    SimpleItemPickerSheet(
        show = showCurrencyPicker,
        title = tr("picker.currency.title"),
        items = MasterDataRules.selectableCurrencies(currencies.values, currencyId).map { Triple(it.id, it.name, it.code) },
        selectedId = currencyId.toLong(),
        allowClear = false,
        onSelect = { currencyId = it.toInt() },
        onDismiss = { showCurrencyPicker = false },
    )
    SimpleItemPickerSheet(
        show = showTagPicker,
        title = tr("picker.tag.title"),
        items = tags.map { Triple(it.id, it.name, null) },
        selectedId = tagId,
        addNewLabel = tr("detail.picker.add_tag"),
        onAddNew = { name ->
            val repo = masterRepo ?: return@SimpleItemPickerSheet
            scope.launch {
                val id = repo.saveTag(TagEntity(bookId = currentBook?.id ?: 1L, name = name))
                if (id > 0L) {
                    tagId = id
                    tagIdsCsv = id.toString()
                    onShowNotice(tr("common.saved"))
                }
            }
        },
        onSelect = {
            tagId = it
            tagIdsCsv = if (it > 0L) it.toString() else null
        },
        onDismiss = { showTagPicker = false },
    )
    SimpleItemPickerSheet(
        show = showShopPicker,
        title = tr("picker.shop.title"),
        items = shops.map { Triple(it.id, it.name, null) },
        selectedId = shopId,
        addNewLabel = tr("picker.shop.add_new"),
        onAddNew = { name ->
            val repo = masterRepo ?: return@SimpleItemPickerSheet
            scope.launch {
                val id = repo.saveShop(ShopEntity(bookId = currentBook?.id ?: 1L, name = name))
                if (id > 0L) {
                    shopId = id
                    onShowNotice(tr("common.saved"))
                }
            }
        },
        onSelect = { shopId = it },
        onDismiss = { showShopPicker = false },
    )
}

@Composable
internal fun TemplatePickerSheet(
    show: Boolean,
    templates: List<TemplateEntity>,
    currencies: Map<Int, CurrencyEntity>,
    onSelect: (TemplateEntity) -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppBottomSheet(
        show = show,
        title = tr("template.picker_title"),
        onDismissRequest = onDismiss,
        endAction = {
            SheetTextAction(text = tr("template.manage"), icon = iconEdit, onClick = { onDismiss(); onManage() })
        },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.65f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
        ) {
            if (templates.isEmpty()) {
                Text(
                    tr("template.empty_title"),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp),
                )
            } else {
                SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    templates.forEach { tpl ->
                        val code = currencies[tpl.currencyId]?.code ?: "CNY"
                        BasicComponent(
                            title = tpl.name,
                            summary = listOfNotNull(
                                tpl.smallTypeName,
                                if (tpl.isAutoSave != 0) tr("template.badge_auto") else null,
                            ).joinToString(" · ").ifEmpty { null },
                            endActions = {
                                if (tpl.amountCents > 0L) {
                                    Text(
                                        Money.format(tpl.amountCents, code),
                                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                }
                            },
                            onClick = {
                                onDismiss()
                                onSelect(tpl)
                            },
                        )
                    }
                }
            }
        }
    }
}
