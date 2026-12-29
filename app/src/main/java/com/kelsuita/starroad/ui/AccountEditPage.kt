package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.AccountingSettings
import com.kelsuita.starroad.data.Languages
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.AccountGroupEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.repo.MasterDataRules
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.AccountLinkRules
import com.kelsuita.starroad.domain.CalculatorEngine
import com.kelsuita.starroad.domain.CalculatorState
import com.kelsuita.starroad.domain.Money
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private fun balanceCalculatorStateFromText(raw: String): CalculatorState {
    val trimmed = raw.trim()
    return if (trimmed.isEmpty()) CalculatorState("0") else CalculatorState(trimmed)
}

/**
 * Xiaoxing-aligned account creation & editing page (`AccountEditActivity`) styled with Miuix:
 * - Basic info: name, type (editable in edit mode except borrow type 7), icon picker, currency,
 *   balance / credit current debt (reconciles via balance adjustment on edit).
 * - Credit settings (when type == 2): credit limit, max limit, share limit, billing day,
 *   include spending in bill (`isInclude`), repay day type/date, repayment reminder,
 *   participate in spending rank (`!isNotRanking`), credit fee mark.
 * - Account settings: applicable books, include in net assets, hide account, auto-hide on zero
 *   balance (`hideType == 1`), expiration reminder date.
 * - Other info: remark, card number (hidden for cash type 0), bank/other info (`otherInfo`).
 */
@Composable
internal fun AccountEditPage(
    existing: AccountEntity?,
    currentBalanceCents: Long = 0L,
    initialType: Int = 0,
    initialName: String = "",
    initialIcon: String = "",
    initialIconRes: Int = 0,
    currencies: List<CurrencyEntity>,
    groups: List<AccountGroupEntity> = emptyList(),
    accounts: List<AccountEntity> = emptyList(),
    books: List<BookEntity> = emptyList(),
    currentBookId: Long,
    masterRepo: MasterDataRepository,
    accountingSettings: AccountingSettings = AccountingSettings(),
    onBack: () -> Unit,
    onSaved: () -> Unit = onBack,
    onShowNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val isEditMode = existing != null
    val resolvedInitType = existing?.type ?: initialType
    val resolvedInitIcon = existing?.icon ?: initialIcon.ifBlank { AccountIconRegistry.defaultForType(resolvedInitType).name }
    val resolvedInitIconRes = existing?.iconRes ?: initialIconRes
    val initialDisplayedBalance = remember(existing?.id, currentBalanceCents, resolvedInitType) {
        if (existing == null) {
            ""
        } else {
            val shown = if (resolvedInitType == 2) -currentBalanceCents else currentBalanceCents
            Money.format(shown, showSymbol = false, grouping = false)
        }
    }

    val nameState = rememberTextFieldState(existing?.name ?: initialName)
    val balanceState = rememberTextFieldState(initialDisplayedBalance)
    var balanceCalcState by remember(existing?.id) {
        mutableStateOf(balanceCalculatorStateFromText(initialDisplayedBalance))
    }
    var balanceKeypadActive by remember(existing?.id) { mutableStateOf(false) }
    var balanceCalcMode by remember { mutableStateOf(false) }
    var balanceShowOperators by remember { mutableStateOf(true) }
    val creditLimitState = rememberTextFieldState(
        existing?.creditLimitCents?.takeIf { it > 0L }?.let { Money.format(it, showSymbol = false, grouping = false) }.orEmpty(),
    )
    val maxLimitState = rememberTextFieldState(
        existing?.maxLimitCents?.takeIf { it > 0L }?.let { Money.format(it, showSymbol = false, grouping = false) }.orEmpty(),
    )
    val billingState = rememberTextFieldState(existing?.billingDate?.takeIf { it > 0 }?.toString().orEmpty())
    val repayState = rememberTextFieldState(existing?.repayDate?.takeIf { it > 0 }?.toString().orEmpty())
    val cardNumState = rememberTextFieldState(existing?.cardNum.orEmpty())
    val remarkState = rememberTextFieldState(existing?.remark.orEmpty())
    val otherInfoState = rememberTextFieldState(existing?.otherInfo.orEmpty())

    LaunchedEffect(existing?.id) {
        if (existing != null) {
            nameState.setTextAndPlaceCursorAtEnd(existing.name)
            val shown = if (existing.type == 2) -currentBalanceCents else currentBalanceCents
            val shownText = Money.format(shown, showSymbol = false, grouping = false)
            balanceState.setTextAndPlaceCursorAtEnd(shownText)
            balanceCalcState = balanceCalculatorStateFromText(shownText)
            balanceCalcMode = false
            balanceShowOperators = true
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
            otherInfoState.setTextAndPlaceCursorAtEnd(existing.otherInfo.orEmpty())
        }
    }

    var selectedType by remember(existing?.id, resolvedInitType) { mutableIntStateOf(resolvedInitType) }
    var selectedIcon by remember(existing?.id, resolvedInitIcon) { mutableStateOf(resolvedInitIcon) }
    var selectedIconRes by remember(existing?.id, resolvedInitIconRes) { mutableIntStateOf(resolvedInitIconRes) }
    var showIconPicker by remember { mutableStateOf(false) }

    val activeCustomTypes = remember(accounts, existing?.type, selectedType, groups) {
        buildSet {
            groups.filter { it.id >= 100L && it.isDeleted == 0 }.forEach { add(it.id.toInt()) }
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
            addAll((0..6).toList())
            if (existing?.type == 7 || selectedType == 7) add(7)
            addAll(customTypes)
            existing?.type?.takeIf { it > 0 && it !in this }?.let { add(it) }
            selectedType.takeIf { it >= 100 && it !in this }?.let { add(it) }
        }.distinct()
    }
    val typeLabels = remember(typeOptions, groups, Languages.current) {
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
    var hideWhenZero by remember(existing?.id) { mutableStateOf((existing?.hideType ?: 0) == 1) }
    var isIncludeBill by remember(existing?.id) { mutableStateOf((existing?.isInclude ?: 1) != 0) }
    var participateRanking by remember(existing?.id) { mutableStateOf((existing?.isNotRanking ?: 0) == 0) }
    var showCreditFeeMark by remember(existing?.id) { mutableStateOf((existing?.showCreditFeeMark ?: 0) != 0) }
    var repayDayType by remember(existing?.id, existing?.repayDayType) { mutableIntStateOf(existing?.repayDayType ?: 0) }
    var notifyType by remember(existing?.id, existing?.notifyType) { mutableIntStateOf(existing?.notifyType ?: 2) }
    var expireDateMs by remember(existing?.id, existing?.expireDateMs) { mutableLongStateOf(existing?.expireDateMs ?: 0L) }
    var showExpirePicker by remember { mutableStateOf(false) }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    val newGroupNameState = rememberTextFieldState()
    val dayFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }

    var shareId by remember(existing?.id, existing?.shareId) { mutableLongStateOf(existing?.shareId ?: 0L) }
    var showShareDialog by remember { mutableStateOf(false) }
    var selectedBookIds by remember(existing?.id, existing?.books) {
        mutableStateOf(AccountLinkRules.parseApplicableBookIds(existing?.books))
    }
    var showBooksDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCurrencyConfirm by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val activeBooks = remember(books) { books.filter { it.isDeleted == 0 } }
    val booksDisplayLabel = remember(selectedBookIds, activeBooks, Languages.current) {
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
    val shareDisplayLabel = remember(shareId, isSharedByOthers, accounts, Languages.current) {
        when {
            shareId > 0L -> accounts.firstOrNull { it.id == shareId && it.isDeleted == 0 }?.name
                ?: tr("account.edit.credit_share_none")
            isSharedByOthers -> tr("account.edit.credit_share_linked")
            else -> tr("account.edit.credit_share_none")
        }
    }

    val topBarTitle = remember(isEditMode, selectedType, groups, Languages.current) {
        if (isEditMode) {
            tr("account.title_edit")
        } else {
            tr("account.create.title_with_type", accountTypeLabel(selectedType, groups))
        }
    }

    fun applyBalanceCalcState(next: CalculatorState) {
        balanceCalcState = next
        balanceState.setTextAndPlaceCursorAtEnd(next.expression)
    }

    fun activateBalanceKeypad() {
        if (!balanceKeypadActive) {
            balanceCalcState = balanceCalculatorStateFromText(balanceState.text.toString())
            balanceCalcMode = false
            balanceShowOperators = true
            balanceKeypadActive = true
        }
    }

    fun collapseBalanceKeypad() {
        if (!balanceKeypadActive) return
        val evaluated = if (balanceCalcState.error) CalculatorState("0") else CalculatorEngine.equals(balanceCalcState)
        val resolved = if (evaluated.error || evaluated.expression.isEmpty()) CalculatorState("0") else evaluated
        balanceCalcState = resolved
        balanceState.setTextAndPlaceCursorAtEnd(resolved.expression)
        balanceKeypadActive = false
        balanceCalcMode = false
        balanceShowOperators = false
    }

    fun confirmBalanceKeypad(): Boolean {
        if (!balanceKeypadActive) return true
        if (balanceCalcState.error) {
            onShowNotice(tr("detail.create.keypad_error"))
            return false
        }
        val evaluated = CalculatorEngine.equals(balanceCalcState)
        if (evaluated.error) {
            balanceCalcState = evaluated
            onShowNotice(tr("detail.create.keypad_error"))
            return false
        }
        val resolved = if (evaluated.expression.isEmpty()) CalculatorState("0") else evaluated
        balanceCalcState = resolved
        balanceState.setTextAndPlaceCursorAtEnd(resolved.expression)
        balanceKeypadActive = false
        balanceCalcMode = false
        balanceShowOperators = false
        return true
    }

    fun hideBalanceKeypadOnFocus() {
        if (balanceKeypadActive) collapseBalanceKeypad()
    }

    fun performSave() {
        if (saving) return
        val name = nameState.text.toString().trim()
        if (name.isEmpty()) {
            onShowNotice(tr("account.edit.name_required"))
            return
        }
        if (!confirmBalanceKeypad()) return
        val limitCents = Money.yuanStringToCents(creditLimitState.text.toString()) ?: 0L
        val maxLimitCents = Money.yuanStringToCents(maxLimitState.text.toString()) ?: 0L
        val billing = billingState.text.toString().toIntOrNull()?.coerceIn(0, 31) ?: 0
        val repay = repayState.text.toString().toIntOrNull()?.coerceIn(0, if (repayDayType == 1) 60 else 31) ?: 0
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
            icon = selectedIcon.takeIf { it.isNotBlank() },
            iconRes = selectedIconRes,
            isRecordNetAssets = if (recordNetAssets) 1 else 0,
            isHidden = if (isHidden) 1 else 0,
            hideType = if (hideWhenZero) 1 else 0,
            isInclude = if (selectedType == 2 && !isIncludeBill) 0 else 1,
            isNotRanking = if (participateRanking) 0 else 1,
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
            cardNum = if (selectedType == 0) null else cardNumState.text.toString().trim().ifEmpty { null },
            remark = remarkState.text.toString().trim().ifEmpty { null },
            otherInfo = otherInfoState.text.toString().trim().ifEmpty { null },
        )
        val inputRawCents = Money.yuanStringToCents(balanceState.text.toString())
        val targetBalanceCents = if (inputRawCents != null) {
            if (selectedType == 2) -inputRawCents else inputRawCents
        } else {
            if (existing == null) 0L else currentBalanceCents
        }
        saving = true
        scope.launch {
            try {
                masterRepo.saveAccount(
                    account = entity,
                    initialBalanceCents = if (existing == null) targetBalanceCents else 0L,
                    currentBookId = currentBookId,
                    balanceAdjustment = if (existing != null) {
                        MasterDataRepository.AccountBalanceAdjustment(
                            currentBalanceCents = currentBalanceCents,
                            targetBalanceCents = targetBalanceCents,
                            balanceFieldEdited = targetBalanceCents != currentBalanceCents,
                        )
                    } else {
                        null
                    },
                )
                onShowNotice(tr("common.saved"))
                onSaved()
            } catch (e: Exception) {
                onShowNotice(e.message ?: tr("common.save"))
            } finally {
                saving = false
            }
        }
    }

    fun save() {
        if (saving) return
        val name = nameState.text.toString().trim()
        if (name.isEmpty()) {
            onShowNotice(tr("account.edit.name_required"))
            return
        }
        val currencyChanged = existing != null && existing.currencyId != selectedCurId
        if (currencyChanged) {
            val accountId = existing?.id ?: return
            saving = true
            scope.launch {
                val hasDetails = runCatching { masterRepo.accountHasDetails(accountId) }.getOrDefault(false)
                saving = false
                if (hasDetails) {
                    showCurrencyConfirm = true
                } else {
                    performSave()
                }
            }
        } else {
            performSave()
        }
    }

    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val keypadVisible = balanceKeypadActive && !imeVisible
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = topBarTitle,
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
                        TopBarIconButton(
                            onClick = { collapseBalanceKeypad(); showDeleteConfirm = true },
                            icon = iconDelete,
                            contentDescription = tr("account.edit.delete"),
                            tint = MiuixTheme.colorScheme.error,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .imePadding(),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                CenteredContentBox {
                    LazyColumn(
                    state = scrollController.listState,
                    overscrollEffect = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = pageBottomPadding(innerPadding, 28.dp),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 1. 基础信息 (aligned with Xiaoxing account_create_normal)
                    item(key = "section_basic") {
                        CardSection(title = tr("account.edit.section_basic")) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(12.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        TextField(
                                            state = nameState,
                                            label = if (selectedType == 7) tr("account.edit.name_borrow") else tr("account.edit.name"),
                                            useLabelAsPlaceholder = true,
                                            lineLimits = TextFieldLineLimits.SingleLine,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onFocusChanged { if (it.isFocused) hideBalanceKeypadOnFocus() },
                                        )
                                        TextField(
                                            state = balanceState,
                                            label = when {
                                                selectedType == 2 -> tr("account.edit.credit_debt")
                                                isEditMode -> tr("account.edit.current_balance")
                                                else -> tr("account.edit.initial_balance")
                                            },
                                            useLabelAsPlaceholder = true,
                                            readOnly = true,
                                            lineLimits = TextFieldLineLimits.SingleLine,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onFocusChanged { focusState ->
                                                    if (focusState.isFocused) {
                                                        focusManager.clearFocus()
                                                        keyboardController?.hide()
                                                        activateBalanceKeypad()
                                                    }
                                                },
                                        )
                                        if (selectedType == 2 || selectedType == 7) {
                                            Text(
                                                text = tr(if (selectedType == 2) "account.edit.credit_debt_tip" else "account.edit.borrow_balance_tip"),
                                                style = MiuixTheme.textStyles.footnote1,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        }
                                    }
                                }

                                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                    ArrowPreference(
                                        title = tr("account.edit.icon"),
                                        endActions = {
                                            AccountIconBadge(
                                                iconName = selectedIcon,
                                                iconRes = selectedIconRes,
                                                accountType = selectedType,
                                                sizeDp = 30,
                                                cornerDp = 9,
                                            )
                                        },
                                        onClick = { collapseBalanceKeypad(); showIconPicker = true },
                                    )
                                    if (isEditMode && selectedType != 7) {
                                        AppDropdownPreference(
                                            title = tr("account.edit.type"),
                                            items = typeLabels,
                                            selectedIndex = selectedTypeIndex,
                                            onSelectedIndexChange = { idx ->
                                                typeOptions.getOrNull(idx)?.let { nextType ->
                                                    val prevType = selectedType
                                                    selectedType = nextType
                                                    if (isEditMode && (prevType == 2) != (nextType == 2)) {
                                                        val shown = if (nextType == 2) -currentBalanceCents else currentBalanceCents
                                                        val shownText = Money.format(shown, showSymbol = false, grouping = false)
                                                        balanceState.setTextAndPlaceCursorAtEnd(shownText)
                                                        balanceCalcState = balanceCalculatorStateFromText(shownText)
                                                        balanceCalcMode = false
                                                        balanceShowOperators = true
                                                    }
                                                }
                                            },
                                        )
                                        BasicComponent(
                                            title = tr("account.edit.custom_type_title"),
                                            summary = tr("account.edit.custom_type_summary"),
                                            onClick = {
                                                collapseBalanceKeypad()
                                                newGroupNameState.setTextAndPlaceCursorAtEnd("")
                                                showNewGroupDialog = true
                                            },
                                        )
                                    }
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
                                }
                            }
                        }
                    }

                    // 2. 信用卡设置 (aligned with Xiaoxing layout_credit)
                    item(key = "section_credit") {
                        MiuixExpandableContent(expanded = selectedType == 2) {
                            CardSection(title = tr("account.edit.section_credit")) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(12.dp)) {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            TextField(
                                                state = creditLimitState,
                                                label = tr("account.edit.credit_limit"),
                                                useLabelAsPlaceholder = true,
                                                lineLimits = TextFieldLineLimits.SingleLine,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .onFocusChanged { if (it.isFocused) hideBalanceKeypadOnFocus() },
                                            )
                                            TextField(
                                                state = maxLimitState,
                                                label = tr("account.edit.max_limit"),
                                                useLabelAsPlaceholder = true,
                                                lineLimits = TextFieldLineLimits.SingleLine,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .onFocusChanged { if (it.isFocused) hideBalanceKeypadOnFocus() },
                                            )
                                            TextField(
                                                state = billingState,
                                                label = tr("account.edit.billing_date"),
                                                useLabelAsPlaceholder = true,
                                                lineLimits = TextFieldLineLimits.SingleLine,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .onFocusChanged { if (it.isFocused) hideBalanceKeypadOnFocus() },
                                            )
                                            TextField(
                                                state = repayState,
                                                label = if (repayDayType == 1) tr("account.edit.repay_after_billing") else tr("account.edit.repay_date"),
                                                useLabelAsPlaceholder = true,
                                                lineLimits = TextFieldLineLimits.SingleLine,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .onFocusChanged { if (it.isFocused) hideBalanceKeypadOnFocus() },
                                            )
                                        }
                                    }
                                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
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
                                                    collapseBalanceKeypad()
                                                    showShareDialog = true
                                                }
                                            },
                                        )
                                        SwitchPreference(
                                            title = tr("account.edit.credit_include_bill"),
                                            summary = tr("account.edit.credit_include_bill_sub"),
                                            checked = isIncludeBill,
                                            onCheckedChange = { isIncludeBill = it },
                                        )
                                        AppDropdownPreference(
                                            title = tr("account.edit.repay_day_type"),
                                            items = listOf(
                                                tr("account.edit.repay_day_fixed"),
                                                tr("account.edit.repay_day_after_billing"),
                                            ),
                                            selectedIndex = repayDayType.coerceIn(0, 1),
                                            onSelectedIndexChange = { repayDayType = it },
                                        )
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
                                        SwitchPreference(
                                            title = tr("account.edit.participate_ranking"),
                                            summary = tr("account.edit.not_ranking_summary"),
                                            checked = participateRanking,
                                            onCheckedChange = { participateRanking = it },
                                        )
                                        SwitchPreference(
                                            title = tr("account.edit.show_credit_fee_mark"),
                                            checked = showCreditFeeMark,
                                            onCheckedChange = { showCreditFeeMark = it },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. 账户设置 (aligned with Xiaoxing account_create_setting)
                    item(key = "section_settings") {
                        CardSection(title = tr("account.edit.section_settings")) {
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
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
                                        onClick = { collapseBalanceKeypad(); showBooksDialog = true },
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
                                    title = tr("account.edit.hide_when_zero"),
                                    summary = tr("account.edit.hide_when_zero_sub"),
                                    checked = hideWhenZero,
                                    onCheckedChange = { hideWhenZero = it },
                                )
                                ArrowPreference(
                                    title = tr("account.edit.expire_date"),
                                    summary = tr("account.edit.expire_date_summary"),
                                    endActions = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = if (expireDateMs > 0L) dayFmt.format(Date(expireDateMs)) else tr("account.edit.not_set"),
                                                style = MiuixTheme.textStyles.body2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                            if (expireDateMs > 0L) {
                                                TextButton(
                                                    text = tr("common.clear"),
                                                    onClick = { expireDateMs = 0L },
                                                )
                                            }
                                        }
                                    },
                                    onClick = { collapseBalanceKeypad(); showExpirePicker = true },
                                )
                                MiuixExpandableContent(expanded = expireDateMs > 0L && selectedType != 2) {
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
                    }

                    // 4. 其他信息 (aligned with Xiaoxing account_create_other)
                    item(key = "section_other") {
                        CardSection(title = tr("account.edit.section_other")) {
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(12.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    TextField(
                                        state = remarkState,
                                        label = tr("account.edit.remark"),
                                        useLabelAsPlaceholder = true,
                                        lineLimits = TextFieldLineLimits.SingleLine,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { if (it.isFocused) hideBalanceKeypadOnFocus() },
                                    )
                                    if (selectedType != 0) {
                                        TextField(
                                            state = cardNumState,
                                            label = tr("account.edit.card_num"),
                                            useLabelAsPlaceholder = true,
                                            lineLimits = TextFieldLineLimits.SingleLine,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onFocusChanged { if (it.isFocused) hideBalanceKeypadOnFocus() },
                                        )
                                    }
                                    TextField(
                                        state = otherInfoState,
                                        label = tr("account.edit.other_info"),
                                        useLabelAsPlaceholder = true,
                                        lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 3),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { if (it.isFocused) hideBalanceKeypadOnFocus() },
                                    )
                                }
                            }
                        }
                    }

                    item(key = "save_button") {
                        Button(
                            onClick = ::save,
                            enabled = !saving,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                        }
                    }
                    }
                }
            }
            if (keypadVisible) {
                NumericKeypad(
                    showOperators = balanceShowOperators,
                    calcMode = balanceCalcMode,
                    expression = balanceCalcState.expression,
                    error = balanceCalcState.error,
                    hapticEnabled = accountingSettings.keypadHaptic,
                    reverseDigits = accountingSettings.keypadReverseDigits,
                    largeSize = accountingSettings.keypadSizeLarge,
                    onToggleCalculator = {
                        if (balanceCalcMode) {
                            if (balanceCalcState.hasPendingOperator) {
                                if (!balanceCalcState.error) {
                                    val evaluated = CalculatorEngine.equals(balanceCalcState)
                                    if (!evaluated.error) {
                                        applyBalanceCalcState(
                                            if (evaluated.expression.isEmpty()) CalculatorState("0") else evaluated,
                                        )
                                    }
                                }
                            } else if (balanceCalcState.expression.isEmpty()) {
                                applyBalanceCalcState(CalculatorState("0"))
                            }
                            balanceCalcMode = false
                            balanceShowOperators = false
                        } else if (balanceShowOperators) {
                            balanceShowOperators = false
                        } else {
                            balanceCalcMode = true
                            balanceShowOperators = true
                        }
                    },
                    onDigit = { digit ->
                        applyBalanceCalcState(CalculatorEngine.inputDigit(balanceCalcState, digit))
                    },
                    onDecimal = {
                        applyBalanceCalcState(CalculatorEngine.inputDecimal(balanceCalcState))
                    },
                    onOperator = { op ->
                        if (!balanceCalcMode) balanceCalcMode = true
                        if (!balanceShowOperators) balanceShowOperators = true
                        applyBalanceCalcState(CalculatorEngine.inputOperator(balanceCalcState, op))
                    },
                    onBackspace = {
                        applyBalanceCalcState(CalculatorEngine.backspace(balanceCalcState))
                    },
                    onClear = {
                        applyBalanceCalcState(if (balanceCalcMode) CalculatorState("") else CalculatorEngine.clear())
                    },
                    onSaveAgain = {},
                    onEquals = {
                        if (balanceCalcState.error) {
                            onShowNotice(tr("detail.create.keypad_error"))
                        } else {
                            val evaluated = CalculatorEngine.equals(balanceCalcState)
                            if (evaluated.error) {
                                balanceCalcState = evaluated
                                onShowNotice(tr("detail.create.keypad_error"))
                            } else {
                                applyBalanceCalcState(
                                    if (evaluated.expression.isEmpty()) CalculatorState("0") else evaluated,
                                )
                                balanceCalcMode = false
                                balanceShowOperators = true
                            }
                        }
                    },
                    onPrimaryAction = { confirmBalanceKeypad() },
                    showSaveAgain = false,
                    primaryActionLabel = tr("common.confirm"),
                )
            }
        }
    }

    AccountIconPickerSheet(
        show = showIconPicker,
        selectedIconName = selectedIcon,
        selectedIconRes = selectedIconRes,
        accountType = selectedType,
        onSelectPreset = { iconName, iconRes ->
            selectedIcon = iconName
            selectedIconRes = iconRes
        },
        onSelectCustomFile = { fileName ->
            selectedIcon = fileName
            selectedIconRes = 0
        },
        onDismiss = { showIconPicker = false },
    )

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
                .sheetMaxHeight(0.50f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth()) {
                BasicComponent(
                    title = tr("account.edit.books_all"),
                    endActions = {
                        Checkbox(
                            checked = selectedBookIds.isEmpty(),
                            onCheckedChange = { selectedBookIds = emptySet() },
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
                                checked = checked,
                                onCheckedChange = {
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
                .sheetMaxHeight(0.50f)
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

    AppConfirmDialog(
        show = showCurrencyConfirm,
        title = tr("account.edit.currency_change_title"),
        summary = tr("account.edit.currency_change_message"),
        confirmText = tr("account.edit.currency_change_confirm"),
        onConfirm = {
            showCurrencyConfirm = false
            performSave()
        },
        onDismissRequest = { showCurrencyConfirm = false },
    )
}
