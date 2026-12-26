package com.kelsuita.starroad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.AccountGroupEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.repo.MasterDataRules
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.AccountLinkRules
import com.kelsuita.starroad.domain.Money
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun AccountEditPage(
    existing: AccountEntity?,
    currencies: List<CurrencyEntity>,
    groups: List<AccountGroupEntity> = emptyList(),
    accounts: List<AccountEntity> = emptyList(),
    books: List<BookEntity> = emptyList(),
    currentBookId: Long,
    masterRepo: MasterDataRepository,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()

    val nameState = rememberTextFieldState(existing?.name.orEmpty())
    val initBalState = rememberTextFieldState("")
    val creditLimitState = rememberTextFieldState(
        existing?.creditLimitCents?.takeIf { it > 0L }?.let { Money.format(it, showSymbol = false, grouping = false) }.orEmpty(),
    )
    val maxLimitState = rememberTextFieldState(
        existing?.maxLimitCents?.takeIf { it > 0L }?.let { Money.format(it, showSymbol = false, grouping = false) }.orEmpty(),
    )
    var showCreditFeeMark by remember(existing?.id) { mutableStateOf((existing?.showCreditFeeMark ?: 0) != 0) }
    val billingState = rememberTextFieldState(existing?.billingDate?.takeIf { it > 0 }?.toString().orEmpty())
    val repayState = rememberTextFieldState(existing?.repayDate?.takeIf { it > 0 }?.toString().orEmpty())
    val cardNumState = rememberTextFieldState(existing?.cardNum.orEmpty())
    val remarkState = rememberTextFieldState(existing?.remark.orEmpty())

    androidx.compose.runtime.LaunchedEffect(existing?.id) {
        if (existing != null) {
            nameState.setTextAndPlaceCursorAtEnd(existing.name)
            creditLimitState.setTextAndPlaceCursorAtEnd(
                existing.creditLimitCents.takeIf { it > 0L }?.let { Money.format(it, showSymbol = false, grouping = false) }.orEmpty(),
            )
            maxLimitState.setTextAndPlaceCursorAtEnd(
                existing.maxLimitCents.takeIf { it > 0L }?.let { Money.format(it, showSymbol = false, grouping = false) }.orEmpty(),
            )
            billingState.setTextAndPlaceCursorAtEnd(existing.billingDate.takeIf { it > 0 }?.toString().orEmpty())
            repayState.setTextAndPlaceCursorAtEnd(existing.repayDate.takeIf { it > 0 }?.toString().orEmpty())
            cardNumState.setTextAndPlaceCursorAtEnd(existing.cardNum.orEmpty())
            remarkState.setTextAndPlaceCursorAtEnd(existing.remark.orEmpty())
        }
    }

    var selectedType by remember(existing?.id, existing?.type) { mutableIntStateOf(existing?.type ?: 0) }
    val activeCustomTypes = remember(accounts, existing?.type, selectedType) {
        buildSet {
            accounts.filter { it.isDeleted == 0 && it.type >= 100 }.forEach { add(it.type) }
            existing?.type?.takeIf { it >= 100 }?.let { add(it) }
            selectedType.takeIf { it >= 100 }?.let { add(it) }
        }
    }
    val typeOptions = remember(groups, activeCustomTypes, existing?.type, selectedType) {
        val customTypes = groups
            .filter { it.id >= 100L && it.isDeleted == 0 && it.id.toInt() in activeCustomTypes }
            .sortedBy { it.sortOrder }
            .map { it.id.toInt() }
        buildList {
            addAll((0..7).toList())
            addAll(customTypes)
            existing?.type?.takeIf { it > 0 && it !in this }?.let { add(it) }
            selectedType.takeIf { it >= 100 && it !in this }?.let { add(it) }
        }.distinct()
    }
    val typeLabels = remember(typeOptions, groups, com.kelsuita.starroad.data.Languages.current) {
        typeOptions.map { type -> accountTypeLabel(type, groups) }
    }
    val selectedTypeIndex = typeOptions.indexOf(selectedType).coerceAtLeast(0)
    val curList = remember(currencies, existing?.currencyId) {
        MasterDataRules.selectableCurrencies(currencies, existing?.currencyId)
    }
    var currencyIndex by remember(curList, existing?.id) {
        mutableIntStateOf(curList.indexOfFirst { it.id.toInt() == (existing?.currencyId ?: 0) }.coerceAtLeast(0))
    }
    var recordNetAssets by remember(existing?.id) { mutableStateOf((existing?.isRecordNetAssets ?: 1) != 0) }
    var isHidden by remember(existing?.id) { mutableStateOf((existing?.isHidden ?: 0) != 0) }
    var isNotRanking by remember(existing?.id) { mutableStateOf((existing?.isNotRanking ?: 0) != 0) }
    var repayDayType by remember(existing?.id, existing?.repayDayType) { mutableIntStateOf(existing?.repayDayType ?: 0) }
    var notifyType by remember(existing?.id, existing?.notifyType) { mutableIntStateOf(existing?.notifyType ?: 2) }
    var expireDateMs by remember(existing?.id, existing?.expireDateMs) { mutableLongStateOf(existing?.expireDateMs ?: 0L) }
    var showExpirePicker by remember { mutableStateOf(false) }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    val newGroupNameState = rememberTextFieldState()
    val dayFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
    val bankPresets = remember {
        listOf("招商银行", "工商银行", "建设银行", "农业银行", "中国银行", "交通银行", "浦发银行", "广发银行", "中信银行", "平安银行", "兴业银行", "邮储银行")
    }
    var shareId by remember(existing?.id, existing?.shareId) { mutableLongStateOf(existing?.shareId ?: 0L) }
    var showShareDialog by remember { mutableStateOf(false) }
    var selectedBookIds by remember(existing?.id, existing?.books) {
        mutableStateOf(AccountLinkRules.parseApplicableBookIds(existing?.books))
    }
    var showBooksDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val activeBooks = remember(books) { books.filter { it.isDeleted == 0 } }
    val booksDisplayLabel = remember(selectedBookIds, activeBooks) {
        val matched = activeBooks.filter { it.id in selectedBookIds }
        when {
            matched.isEmpty() -> tr("account.edit.books_all")
            matched.size <= 2 -> matched.joinToString("、") { it.name }
            else -> tr("account.edit.books_selected_more", matched.take(2).joinToString("、") { it.name }, matched.size)
        }
    }

    val selectedCurId = curList.getOrNull(currencyIndex)?.id?.toInt() ?: 0
    val isSharedByOthers = remember(existing?.id, shareId, accounts) {
        existing != null && shareId == 0L && AccountLinkRules.isSharedByOthers(existing.id, accounts)
    }
    val shareCandidates = remember(existing?.id, accounts) {
        AccountLinkRules.creditShareCandidates(existing?.id, accounts)
    }
    val shareDisplayLabel = remember(shareId, isSharedByOthers, accounts) {
        when {
            shareId > 0L -> accounts.firstOrNull { it.id == shareId && it.isDeleted == 0 }?.name
                ?: tr("account.edit.credit_share_none")
            isSharedByOthers -> tr("account.edit.credit_share_linked")
            else -> tr("account.edit.credit_share_none")
        }
    }

    fun save() {
        val name = nameState.text.toString().trim()
        if (name.isEmpty()) {
            onShowNotice(tr("account.edit.name_required"))
            return
        }
        val limitCents = Money.yuanStringToCents(creditLimitState.text.toString()) ?: 0L
        val maxLimitCents = Money.yuanStringToCents(maxLimitState.text.toString()) ?: 0L
        val billing = billingState.text.toString().toIntOrNull()?.coerceIn(0, 28) ?: 0
        val repay = repayState.text.toString().toIntOrNull()?.coerceIn(0, if (repayDayType == 1) 60 else 28) ?: 0
        val effectiveShareId = if (selectedType == 2 && shareId > 0L) {
            val target = accounts.firstOrNull { it.id == shareId && it.isDeleted == 0 && it.type == 2 }
            if (target != null && target.currencyId == selectedCurId) shareId else 0L
        } else {
            0L
        }
        val entity = (existing ?: AccountEntity(name = name)).copy(
            name = name,
            type = selectedType,
            currencyId = selectedCurId,
            isRecordNetAssets = if (recordNetAssets) 1 else 0,
            isHidden = if (isHidden) 1 else 0,
            isNotRanking = if (isNotRanking) 1 else 0,
            creditLimitCents = if (selectedType == 2) limitCents else 0L,
            maxLimitCents = if (selectedType == 2) maxLimitCents else 0L,
            showCreditFeeMark = if (selectedType == 2 && showCreditFeeMark) 1 else 0,
            billingDate = if (selectedType == 2) billing else 0,
            repayDate = if (selectedType == 2) repay else 0,
            repayDayType = if (selectedType == 2) repayDayType else 0,
            notifyType = notifyType,
            expireDateMs = expireDateMs,
            shareId = effectiveShareId,
            books = AccountLinkRules.formatApplicableBookIds(selectedBookIds),
            cardNum = cardNumState.text.toString().trim().ifEmpty { null },
            remark = remarkState.text.toString().trim().ifEmpty { null },
        )
        val initCents = if (existing == null) Money.yuanStringToCents(initBalState.text.toString()) ?: 0L else 0L
        scope.launch {
            masterRepo.saveAccount(entity, initCents, currentBookId)
            onShowNotice(tr("common.saved"))
            onBack()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr(if (existing == null) "account.title_new" else "account.title_edit"),
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = scrollController.isScrolled,
                scrollBehavior = scrollController.scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                },
                actions = {
                    if (existing != null) {
                        TopBarIconButton(onClick = { showDeleteConfirm = true }, icon = iconDelete, contentDescription = tr("account.edit.delete"), tint = MiuixTheme.colorScheme.error)
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .imePadding(),
        ) {
            CenteredContentBox {
                LazyColumn(
                    state = scrollController.listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp + navBarBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                TextField(
                                    state = nameState,
                                    label = tr("account.edit.name"),
                                    useLabelAsPlaceholder = true,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (existing == null && (selectedType == 1 || selectedType == 2)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        bankPresets.forEach { bank ->
                                            val suffix = if (selectedType == 2) tr("account.edit.card_credit") else tr("account.edit.card_debit")
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                                                    .clickable { nameState.setTextAndPlaceCursorAtEnd("$bank$suffix") }
                                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                            ) {
                                                Text(
                                                    text = bank,
                                                    style = MiuixTheme.textStyles.footnote2,
                                                    color = MiuixTheme.colorScheme.onSurface,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            AppDropdownPreference(
                                title = tr("account.edit.type"),
                                items = typeLabels,
                                selectedIndex = selectedTypeIndex,
                                onSelectedIndexChange = { idx ->
                                    typeOptions.getOrNull(idx)?.let { selectedType = it }
                                },
                            )
                            BasicComponent(
                                title = tr("account.edit.custom_type_title"),
                                summary = tr("account.edit.custom_type_summary"),
                                onClick = {
                                    newGroupNameState.setTextAndPlaceCursorAtEnd("")
                                    showNewGroupDialog = true
                                },
                            )
                            if (curList.isNotEmpty()) {
                                AppDropdownPreference(
                                    title = tr("account.edit.currency"),
                                    items = curList.map { "${it.name} (${it.code})" },
                                    selectedIndex = currencyIndex,
                                    onSelectedIndexChange = { newIdx ->
                                        currencyIndex = newIdx
                                        val newCurId = curList.getOrNull(newIdx)?.id?.toInt() ?: 0
                                        if (shareId > 0L) {
                                            val target = accounts.firstOrNull { it.id == shareId && it.isDeleted == 0 }
                                            if (target != null && target.currencyId != newCurId) {
                                                shareId = 0L
                                                onShowNotice(tr("account.edit.credit_share_currency_mismatch"))
                                            }
                                        }
                                    },
                                )
                            }
                            if (activeBooks.size > 1) {
                                ArrowPreference(
                                    title = tr("account.edit.books"),
                                    summary = tr("account.edit.books_sub"),
                                    endActions = {
                                        Text(
                                            text = booksDisplayLabel,
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    },
                                    onClick = { showBooksDialog = true },
                                )
                            }
                            SwitchPreference(
                                title = tr("account.edit.record_net_assets"),
                                checked = recordNetAssets,
                                onCheckedChange = { recordNetAssets = it },
                            )
                            SwitchPreference(
                                title = tr("account.edit.hidden"),
                                checked = isHidden,
                                onCheckedChange = { isHidden = it },
                            )
                            SwitchPreference(
                                title = tr("account.edit.not_ranking"),
                                summary = tr("account.edit.not_ranking_summary"),
                                checked = isNotRanking,
                                onCheckedChange = { isNotRanking = it },
                            )
                            ArrowPreference(
                                title = tr("account.edit.expire_date"),
                                summary = tr("account.edit.expire_date_summary"),
                                endActions = {
                                    Text(
                                        text = if (expireDateMs > 0L) dayFmt.format(Date(expireDateMs)) else tr("account.edit.not_set"),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                },
                                onClick = { showExpirePicker = true },
                            )
                            if (expireDateMs > 0L || selectedType == 2) {
                                AppDropdownPreference(
                                    title = tr("account.edit.remind_timing"),
                                    items = listOf(
                                        tr("account.edit.remind_none"),
                                        tr("account.edit.remind_same_day"),
                                        tr("account.edit.remind_3_days"),
                                        tr("account.edit.remind_7_days"),
                                    ),
                                    selectedIndex = notifyType.coerceIn(0, 3),
                                    onSelectedIndexChange = { notifyType = it },
                                )
                            }
                        }
                    }
                    if (existing == null) {
                        item {
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(12.dp)) {
                                TextField(
                                    state = initBalState,
                                    label = tr("account.edit.initial_balance"),
                                    useLabelAsPlaceholder = true,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    if (selectedType == 2) {
                        item {
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(12.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    TextField(
                                        state = creditLimitState,
                                        label = tr("account.edit.credit_limit"),
                                        useLabelAsPlaceholder = true,
                                        lineLimits = TextFieldLineLimits.SingleLine,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    TextField(
                                        state = maxLimitState,
                                        label = tr("account.edit.max_limit"),
                                        useLabelAsPlaceholder = true,
                                        lineLimits = TextFieldLineLimits.SingleLine,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    TextField(
                                        state = billingState,
                                        label = tr("account.edit.billing_date"),
                                        useLabelAsPlaceholder = true,
                                        lineLimits = TextFieldLineLimits.SingleLine,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    TextField(
                                        state = repayState,
                                        label = if (repayDayType == 1) tr("account.edit.repay_after_billing") else tr("account.edit.repay_date"),
                                        useLabelAsPlaceholder = true,
                                        lineLimits = TextFieldLineLimits.SingleLine,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    SwitchPreference(
                                        title = tr("account.edit.show_credit_fee_mark"),
                                        checked = showCreditFeeMark,
                                        onCheckedChange = { showCreditFeeMark = it },
                                    )
                                }
                            }
                        }
                        item {
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                AppDropdownPreference(
                                    title = tr("account.edit.repay_day_type"),
                                    items = listOf(
                                        tr("account.edit.repay_day_fixed"),
                                        tr("account.edit.repay_day_after_billing"),
                                    ),
                                    selectedIndex = repayDayType.coerceIn(0, 1),
                                    onSelectedIndexChange = { repayDayType = it },
                                )
                                ArrowPreference(
                                    title = tr("account.edit.credit_share"),
                                    summary = tr("account.edit.credit_share_sub"),
                                    endActions = {
                                        Text(
                                            text = shareDisplayLabel,
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    },
                                    onClick = {
                                        if (isSharedByOthers) {
                                            onShowNotice(tr("account.edit.credit_share_locked_tip"))
                                        } else if (shareCandidates.isEmpty() && shareId == 0L) {
                                            onShowNotice(tr("account.edit.credit_share_empty"))
                                        } else {
                                            showShareDialog = true
                                        }
                                    },
                                )
                            }
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(12.dp)) {
                            androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                TextField(
                                    state = cardNumState,
                                    label = tr("account.edit.card_num"),
                                    useLabelAsPlaceholder = true,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                TextField(
                                    state = remarkState,
                                    label = tr("account.edit.remark"),
                                    useLabelAsPlaceholder = true,
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    item {
                        Button(
                            onClick = ::save,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                        }
                    }
                }
            }
        }
    }

    DateTimePickerSheet(
        show = showExpirePicker,
        initialTimeMs = if (expireDateMs > 0L) expireDateMs else System.currentTimeMillis(),
        initialTab = 0,
        onConfirm = { picked -> expireDateMs = picked },
        onDismiss = { showExpirePicker = false },
    )

    AppDialog(
        show = showNewGroupDialog,
        title = tr("account.edit.custom_type_title"),
        onDismissRequest = { showNewGroupDialog = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTextField(
                state = newGroupNameState,
                label = tr("account.edit.type_name"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            DialogActionRow(
                onDismiss = { showNewGroupDialog = false },
                onConfirm = {
                    val clean = newGroupNameState.text.toString().trim()
                    if (clean.isNotEmpty()) {
                        scope.launch {
                            val newId = masterRepo.createCustomAccountGroup(clean)
                            selectedType = newId.toInt()
                            showNewGroupDialog = false
                            onShowNotice(tr("common.saved"))
                        }
                    }
                },
            )
        }
    }

    AppDialog(
        show = showBooksDialog,
        title = tr("account.edit.books"),
        summary = tr("account.edit.books_sub"),
        onDismissRequest = { showBooksDialog = false },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth()) {
                BasicComponent(
                    title = tr("account.edit.books_all"),
                    endActions = {
                        Checkbox(
                            state = ToggleableState(selectedBookIds.isEmpty()),
                            onClick = { selectedBookIds = emptySet() },
                        )
                    },
                    onClick = { selectedBookIds = emptySet() },
                )
                activeBooks.forEach { book ->
                    val checked = book.id in selectedBookIds
                    BasicComponent(
                        title = book.name,
                        endActions = {
                            Checkbox(
                                state = ToggleableState(checked),
                                onClick = {
                                    selectedBookIds = if (checked) {
                                        selectedBookIds - book.id
                                    } else {
                                        val next = selectedBookIds + book.id
                                        if (next.size >= activeBooks.size) emptySet() else next
                                    }
                                },
                            )
                        },
                        onClick = {
                            selectedBookIds = if (checked) {
                                selectedBookIds - book.id
                            } else {
                                val next = selectedBookIds + book.id
                                if (next.size >= activeBooks.size) emptySet() else next
                            }
                        },
                    )
                }
            }
            DialogTextButton(
                text = tr("common.confirm"),
                onClick = { showBooksDialog = false },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    AppDialog(
        show = showShareDialog,
        title = tr("account.edit.credit_share"),
        summary = tr("account.edit.credit_share_sub"),
        onDismissRequest = { showShareDialog = false },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth()) {
                BasicComponent(
                    title = tr("account.edit.credit_share_none"),
                    endActions = {
                        if (shareId == 0L) {
                            Icon(iconOk, contentDescription = null, tint = MiuixTheme.colorScheme.primary)
                        }
                    },
                    onClick = {
                        shareId = 0L
                        showShareDialog = false
                    },
                )
                shareCandidates.forEach { cand ->
                    val candCur = currencies.firstOrNull { it.id.toInt() == cand.currencyId }?.code ?: "CNY"
                    val limitLabel = if (cand.creditLimitCents > 0L) {
                        tr("accounts.credit_limit", Money.format(cand.creditLimitCents, candCur))
                    } else {
                        null
                    }
                    BasicComponent(
                        title = cand.name,
                        summary = limitLabel,
                        endActions = {
                            if (shareId == cand.id) {
                                Icon(iconOk, contentDescription = null, tint = MiuixTheme.colorScheme.primary)
                            }
                        },
                        onClick = {
                            if (cand.currencyId != selectedCurId) {
                                onShowNotice(tr("account.edit.credit_share_currency_mismatch"))
                            } else {
                                shareId = cand.id
                                showShareDialog = false
                            }
                        },
                    )
                }
            }
        }
    }

    AppConfirmDialog(
        show = showDeleteConfirm,
        title = tr("account.edit.delete"),
        summary = tr("account.edit.delete_confirm"),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            showDeleteConfirm = false
            val id = existing?.id ?: return@AppConfirmDialog
            scope.launch {
                masterRepo.softDeleteAccount(id)
                onShowNotice(tr("common.deleted"))
                onBack()
            }
        },
        onDismissRequest = { showDeleteConfirm = false },
    )
}
