package com.kelsuita.starroad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.AccountGroupEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.db.TagGroupEntity
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.repo.MasterDataRules
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.Money
import com.kelsuita.starroad.domain.RefundDraft
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun DetailCurrencySheet(
    show: Boolean,
    detailType: Int,
    currentCurrencyId: Int,
    currentAmountCents: Long,
    bookCurrencyId: Int,
    account1CurrencyId: Int,
    account2CurrencyId: Int,
    currencies: Map<Int, CurrencyEntity>,
    initialBookAmountCents: Long?,
    initialAccount1AmountCents: Long?,
    initialAccount2AmountCents: Long?,
    onSave: (Int, Long, Long?, Long?, Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val curList = remember(currencies, currentCurrencyId) {
        MasterDataRules.selectableCurrencies(currencies.values, currentCurrencyId)
    }
    var draftCurId by remember(show, currentCurrencyId) { mutableIntStateOf(currentCurrencyId) }
    val curAmtState = rememberTextFieldState()
    val bookAmtState = rememberTextFieldState()
    val acc1AmtState = rememberTextFieldState()
    val acc2AmtState = rememberTextFieldState()
    var lastAutoBookText by remember { mutableStateOf("") }
    var lastAutoAcc1Text by remember { mutableStateOf("") }
    var lastAutoAcc2Text by remember { mutableStateOf("") }

    fun autoStrings(fromCurId: Int, amtCents: Long): Triple<String, String, String> {
        val fromRate = currencies[fromCurId]?.rate?.takeIf { it > 0.0 } ?: 1.0
        val bookRate = currencies[bookCurrencyId]?.rate?.takeIf { it > 0.0 } ?: 1.0
        val acc1Rate = currencies[account1CurrencyId]?.rate?.takeIf { it > 0.0 } ?: 1.0
        val acc2Rate = currencies[account2CurrencyId]?.rate?.takeIf { it > 0.0 } ?: 1.0
        val b = if (amtCents > 0L) Money.format(Money.convert(amtCents, fromRate, bookRate), showSymbol = false, grouping = false) else ""
        val a1 = if (amtCents > 0L) Money.format(Money.convert(amtCents, fromRate, acc1Rate), showSymbol = false, grouping = false) else ""
        val a2 = if (amtCents > 0L) Money.format(Money.convert(amtCents, fromRate, acc2Rate), showSymbol = false, grouping = false) else ""
        return Triple(b, a1, a2)
    }

    fun recalcConverted(fromCurId: Int, amtCents: Long, forceOverwrite: Boolean = true) {
        val (b, a1, a2) = autoStrings(fromCurId, amtCents)
        if (forceOverwrite || bookAmtState.text.toString() == lastAutoBookText) {
            bookAmtState.setTextAndPlaceCursorAtEnd(b)
        }
        if (forceOverwrite || acc1AmtState.text.toString() == lastAutoAcc1Text) {
            acc1AmtState.setTextAndPlaceCursorAtEnd(a1)
        }
        if (forceOverwrite || acc2AmtState.text.toString() == lastAutoAcc2Text) {
            acc2AmtState.setTextAndPlaceCursorAtEnd(a2)
        }
        lastAutoBookText = b
        lastAutoAcc1Text = a1
        lastAutoAcc2Text = a2
    }

    LaunchedEffect(show) {
        if (show) {
            draftCurId = currentCurrencyId
            curAmtState.setTextAndPlaceCursorAtEnd(
                if (currentAmountCents > 0L) Money.format(currentAmountCents, showSymbol = false, grouping = false) else "",
            )
            recalcConverted(currentCurrencyId, currentAmountCents, forceOverwrite = true)
            initialBookAmountCents?.takeIf { it > 0L }?.let {
                bookAmtState.setTextAndPlaceCursorAtEnd(Money.format(it, showSymbol = false, grouping = false))
            }
            initialAccount1AmountCents?.takeIf { it > 0L }?.let {
                acc1AmtState.setTextAndPlaceCursorAtEnd(Money.format(it, showSymbol = false, grouping = false))
            }
            initialAccount2AmountCents?.takeIf { it > 0L }?.let {
                acc2AmtState.setTextAndPlaceCursorAtEnd(Money.format(it, showSymbol = false, grouping = false))
            }
        }
    }
    LaunchedEffect(show, curAmtState.text, draftCurId) {
        if (!show) return@LaunchedEffect
        val typedCents = Money.yuanStringToCents(curAmtState.text.toString()) ?: 0L
        recalcConverted(draftCurId, typedCents, forceOverwrite = false)
    }

    val draftCurCode = currencies[draftCurId]?.code ?: "CNY"
    val bookCurCode = currencies[bookCurrencyId]?.code ?: "CNY"
    val acc1CurCode = currencies[account1CurrencyId]?.code ?: "CNY"
    val acc2CurCode = currencies[account2CurrencyId]?.code ?: "CNY"
    val showBookRow = draftCurId != bookCurrencyId
    val showAcc1Row = draftCurId != account1CurrencyId && account1CurrencyId != bookCurrencyId
    val showAcc2Row = detailType in 2..3 && draftCurId != account2CurrencyId && account2CurrencyId != bookCurrencyId

    AppBottomSheet(
        show = show,
        title = tr("detail.create.currency_sheet_title"),
        onDismissRequest = onDismiss,
    ) { p ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.76f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = p.calculateTopPadding() + 8.dp,
                    bottom = p.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                if (curList.isNotEmpty()) {
                    val curIdx = curList.indexOfFirst { it.id.toInt() == draftCurId }.coerceAtLeast(0)
                    AppDropdownPreference(
                        title = tr("detail.create.currency_label"),
                        items = curList.map { "${it.name} (${it.code})" },
                        selectedIndex = curIdx,
                        onSelectedIndexChange = { idx ->
                            val picked = curList.getOrNull(idx)?.id?.toInt() ?: return@AppDropdownPreference
                            draftCurId = picked
                            val curCents = Money.yuanStringToCents(curAmtState.text.toString()) ?: currentAmountCents
                            recalcConverted(picked, curCents)
                        },
                    )
                }
            }
            SheetTextField(
                state = curAmtState,
                label = tr("detail.create.amount_label", draftCurCode),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            if (showBookRow) {
                SheetTextField(
                    state = bookAmtState,
                    label = tr("detail.create.book_amount_label", bookCurCode),
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (showAcc1Row) {
                SheetTextField(
                    state = acc1AmtState,
                    label = tr("detail.create.acc1_amount_label", acc1CurCode),
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (showAcc2Row) {
                SheetTextField(
                    state = acc2AmtState,
                    label = tr("detail.create.acc2_amount_label", acc2CurCode),
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (showBookRow || showAcc1Row || showAcc2Row) {
                Text(
                    text = tr("detail.create.currency_hint"),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Button(
                onClick = {
                    val nextCurAmt = Money.yuanStringToCents(curAmtState.text.toString()) ?: currentAmountCents
                    val (autoBook, autoAcc1, autoAcc2) = autoStrings(draftCurId, nextCurAmt)
                    val bookText = bookAmtState.text.toString().trim()
                    val acc1Text = acc1AmtState.text.toString().trim()
                    val acc2Text = acc2AmtState.text.toString().trim()
                    val nextBook = if (showBookRow && bookText != autoBook) Money.yuanStringToCents(bookText) else null
                    val nextAcc1 = if (showAcc1Row && acc1Text != autoAcc1) Money.yuanStringToCents(acc1Text) else null
                    val nextAcc2 = if (showAcc2Row && acc2Text != autoAcc2) Money.yuanStringToCents(acc2Text) else null
                    onSave(draftCurId, nextCurAmt, nextBook, nextAcc1, nextAcc2)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
            }
        }
    }
}

@Composable
internal fun XiaoxingPreferentialDialog(
    show: Boolean,
    actualAmountCents: Long,
    initialPreferentialCents: Long,
    currencyCode: String,
    onConfirm: (Long) -> Unit,
    onInvalidRaw: () -> Unit,
    onDismiss: () -> Unit,
) {
    var inputMode by remember(show) { mutableIntStateOf(0) } // 0 = 优惠金额, 1 = 原价
    val inputState = rememberTextFieldState()

    LaunchedEffect(show, inputMode) {
        if (show) {
            val initVal = if (inputMode == 0) {
                initialPreferentialCents.takeIf { it > 0L }
            } else {
                (actualAmountCents + initialPreferentialCents).takeIf { it > 0L }
            }
            inputState.setTextAndPlaceCursorAtEnd(
                initVal?.let { Money.format(it, showSymbol = false, grouping = false) }.orEmpty(),
            )
        }
    }

    val typedCents = Money.yuanStringToCents(inputState.text.toString()) ?: 0L
    val computedPref = if (inputMode == 0) {
        typedCents.coerceAtLeast(0L)
    } else {
        (typedCents - actualAmountCents).coerceAtLeast(0L)
    }
    val computedRaw = actualAmountCents + computedPref

    AppDialog(
        show = show,
        title = tr("detail.create.preferential_title"),
        summary = tr("detail.create.preferential_summary"),
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SegmentedTypeRow(
                tabs = listOf(tr("detail.create.preferential_tab_discount"), tr("detail.create.preferential_tab_raw")),
                selectedIndex = inputMode,
                onSelect = { inputMode = it },
                insideCard = true,
            )
            SheetTextField(
                state = inputState,
                label = if (inputMode == 0) {
                    tr("detail.create.preferential_input_discount", currencyCode)
                } else {
                    tr("detail.create.preferential_input_raw")
                },
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            if (computedPref > 0L || actualAmountCents > 0L) {
                Text(
                    text = tr(
                        "detail.create.preferential_formula",
                        Money.format(computedPref, currencyCode),
                        Money.format(computedRaw, currencyCode),
                        Money.format(actualAmountCents, currencyCode),
                    ),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.primary,
                )
            }
            DialogActionRow(
                onDismiss = { onConfirm(0L) },
                dismissText = tr("detail.create.no_discount"),
                onConfirm = {
                    if (inputMode == 1 && typedCents > 0L && typedCents < actualAmountCents) {
                        onInvalidRaw()
                    } else {
                        onConfirm(computedPref)
                    }
                },
            )
        }
    }
}

@Composable
internal fun DetailRefundListSheet(
    show: Boolean,
    detailType: Int,
    mainAmountCents: Long,
    mainCurrencyId: Int = 0,
    currencyCode: String,
    currencies: Map<Int, CurrencyEntity>,
    refunds: List<RefundDraft>,
    accounts: List<AccountEntity>,
    onAddNew: () -> Unit,
    onEdit: (Int) -> Unit,
    onDelete: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val accountMap = remember(accounts) { accounts.associateBy { it.id } }
    val dtFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    val inputRate = currencies[mainCurrencyId]?.rate?.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
    val sumCents = remember(refunds, currencies, inputRate) {
        refunds.sumOf { r ->
            val rRate = currencies[r.currencyId]?.rate?.takeIf { it.isFinite() && it > 0.0 } ?: inputRate
            Money.convert(r.amountCents, rRate, inputRate)
        }
    }
    val remainCents = (mainAmountCents - sumCents).coerceAtLeast(0L)
    val isIncomeRefund = detailType == 1
    val subtitle = when {
        sumCents <= 0L -> tr("detail.create.refund_empty")
        remainCents == 0L -> tr("detail.create.refund_full", Money.format(sumCents, currencyCode))
        else -> tr(
            "detail.create.refund_partial",
            Money.format(sumCents, currencyCode),
            Money.format(remainCents, currencyCode),
        )
    }

    AppBottomSheet(
        show = show,
        title = tr("detail.create.refund_list_title"),
        onDismissRequest = onDismiss,
    ) { p ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.75f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = p.calculateTopPadding() + 8.dp,
                    bottom = p.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = subtitle,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            if (refunds.isNotEmpty()) {
                SheetCard(insideMargin = PaddingValues(0.dp)) {
                    refunds.forEachIndexed { idx, r ->
                        val accObj = accountMap[r.accountId]
                        val accName = accObj?.name ?: tr("detail.create.account")
                        val timeText = dtFmt.format(Date(r.timeMs))
                        val summaryLine = buildString {
                            append(accName)
                            append(" · ")
                            append(timeText)
                            if (r.remark.isNotBlank()) {
                                append("  ")
                                append(r.remark)
                            }
                            val accAmt = r.accountAmountCents ?: 0L
                            if (accAmt > 0L) {
                                val accCurCode = currencies[accObj?.currencyId ?: 0]?.code ?: currencyCode
                                append(tr("detail.create.refund_account_amount", Money.format(accAmt, accCurCode)))
                            }
                        }
                        val sign = if (isIncomeRefund) "-" else "+"
                        val amtColor = if (isIncomeRefund) expenseColor() else incomeColor()
                        val refundCode = currencies[r.currencyId]?.code ?: currencyCode
                        BasicComponent(
                            title = "$sign${Money.format(r.amountCents, refundCode)}",
                            summary = summaryLine,
                            endActions = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = tr("detail.create.edit"),
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = amtColor,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    IconButton(onClick = { onDelete(idx) }) {
                                        Icon(iconClose, tr("common.delete"), modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            onClick = { onEdit(idx) },
                        )
                    }
                }
            }
            if (remainCents > 0L) {
                Button(
                    onClick = onAddNew,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(tr("detail.create.add_refund"), color = MiuixTheme.colorScheme.onPrimary)
                }
            }
        }
    }
}

@Composable
internal fun DetailRefundEditorSheet(
    show: Boolean,
    detailType: Int,
    mainAmountCents: Long,
    existingOtherRefundsCents: Long,
    initialDraft: RefundDraft?,
    defaultAccountId: Long,
    currencyId: Int,
    currencyCode: String,
    currencies: Map<Int, CurrencyEntity>,
    accounts: List<AccountEntity>,
    accountGroups: List<AccountGroupEntity>,
    balances: Map<Long, Long>,
    amountsHidden: Boolean,
    onToggleAmountsHidden: () -> Unit,
    masterRepo: MasterDataRepository?,
    bookId: Long,
    isEditMode: Boolean,
    onSave: (RefundDraft, Boolean) -> Unit,
    onDelete: () -> Unit,
    onError: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val activeAccounts = remember(accounts) { accounts.filter { it.isDeleted == 0 && it.isHidden == 0 } }
    val maxAllowedCents = (mainAmountCents - existingOtherRefundsCents).coerceAtLeast(0L)
    val amountState = rememberTextFieldState()
    val remarkState = rememberTextFieldState()
    val accountAmountState = rememberTextFieldState()
    var accountId by remember { mutableLongStateOf(defaultAccountId) }
    var refundTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var rememberAccount by remember { mutableStateOf(false) }
    var showAccountPicker by remember { mutableStateOf(false) }
    var showRefundDatePicker by remember { mutableStateOf(false) }
    val dtFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    LaunchedEffect(show, initialDraft, defaultAccountId, maxAllowedCents) {
        if (show) {
            val initAmt = initialDraft?.amountCents ?: maxAllowedCents
            amountState.setTextAndPlaceCursorAtEnd(
                if (initAmt > 0L) Money.format(initAmt, showSymbol = false, grouping = false) else "",
            )
            remarkState.setTextAndPlaceCursorAtEnd(initialDraft?.remark.orEmpty())
            accountId = initialDraft?.accountId?.takeIf { it > 0L }
                ?: defaultAccountId.takeIf { it > 0L }
                ?: activeAccounts.firstOrNull()?.id
                ?: 0L
            accountAmountState.setTextAndPlaceCursorAtEnd(
                initialDraft?.accountAmountCents?.takeIf { it > 0L }?.let {
                    Money.format(it, showSymbol = false, grouping = false)
                }.orEmpty(),
            )
            refundTimeMs = initialDraft?.timeMs ?: System.currentTimeMillis()
            rememberAccount = false
            showAccountPicker = false
            showRefundDatePicker = false
        }
    }

    val selectedAcc = remember(accounts, accountId) { accounts.firstOrNull { it.id == accountId } }
    val selectedAccountName = selectedAcc?.name ?: tr("detail.refund.select_account")
    val isIncomeRefund = detailType == 1
    val accountCurCode = currencies[selectedAcc?.currencyId ?: 0]?.code ?: currencyCode
    val crossCurrency = (selectedAcc?.currencyId ?: 0) != currencyId

    LaunchedEffect(show, accountId, crossCurrency) {
        if (show && crossCurrency) {
            val stored = initialDraft?.accountAmountCents?.takeIf { it > 0L }
            if (stored != null) {
                accountAmountState.setTextAndPlaceCursorAtEnd(
                    Money.format(stored, showSymbol = false, grouping = false),
                )
            } else if (accountAmountState.text.isEmpty()) {
                val amt = Money.yuanStringToCents(amountState.text.toString()) ?: 0L
                if (amt > 0L) {
                    val fromRate = currencies[currencyId]?.rate?.takeIf { it > 0.0 } ?: 1.0
                    val toRate = currencies[selectedAcc?.currencyId ?: 0]?.rate?.takeIf { it > 0.0 } ?: 1.0
                    val conv = Money.convert(amt, fromRate, toRate)
                    accountAmountState.setTextAndPlaceCursorAtEnd(
                        Money.format(conv, showSymbol = false, grouping = false),
                    )
                }
            }
        }
    }

    AppBottomSheet(
        show = show,
        title = if (isEditMode) tr("detail.refund.edit_title") else tr("detail.refund.new_title"),
        onDismissRequest = onDismiss,
    ) { p ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.8f)
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = p.calculateTopPadding() + 8.dp,
                    bottom = p.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetTextField(
                    state = amountState,
                    label = tr("detail.refund.amount_label", currencyCode, Money.format(maxAllowedCents, currencyCode)),
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (crossCurrency) {
                    SheetTextField(
                        state = accountAmountState,
                        label = tr("detail.refund.account_amount_label", accountCurCode),
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            SheetCard(insideMargin = PaddingValues(0.dp)) {
                BasicComponent(
                    title = if (isIncomeRefund) tr("detail.refund.pay_account") else tr("detail.refund.refund_account"),
                    endActions = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(selectedAccountName, color = MiuixTheme.colorScheme.onSurfaceVariantActions)
                            Icon(iconChevronForward, null, modifier = Modifier.size(16.dp), tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
                        }
                    },
                    onClick = { showAccountPicker = true },
                )
                BasicComponent(
                    title = tr("detail.refund.time"),
                    endActions = {
                        Text(dtFmt.format(Date(refundTimeMs)), color = MiuixTheme.colorScheme.onSurfaceVariantActions)
                    },
                    onClick = { showRefundDatePicker = true },
                )
            }
            SheetTextField(
                state = remarkState,
                label = tr("detail.refund.remark"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!isEditMode) {
                SheetCard(insideMargin = PaddingValues(0.dp)) {
                    BasicComponent(
                        title = if (isIncomeRefund) tr("detail.refund.remember_pay") else tr("detail.refund.remember_refund"),
                        summary = tr("detail.refund.remember_summary"),
                        endActions = {
                            Switch(
                                checked = rememberAccount,
                                onCheckedChange = { rememberAccount = it },
                            )
                        },
                        onClick = { rememberAccount = !rememberAccount },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (isEditMode) {
                    TextButton(
                        text = tr("common.delete"),
                        onClick = onDelete,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    TextButton(
                        text = tr("common.cancel"),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                }
                Button(
                    onClick = {
                        val cents = Money.yuanStringToCents(amountState.text.toString())
                        val accAmtCents = if (crossCurrency) {
                            Money.yuanStringToCents(accountAmountState.text.toString())
                        } else {
                            null
                        }
                        when {
                            cents == null || cents <= 0L -> onError(tr("detail.error.invalid_refund"))
                            cents > maxAllowedCents -> onError(tr("detail.error.refund_exceeds"))
                            accountId <= 0L -> onError(tr("detail.refund.error_account"))
                            crossCurrency && (accAmtCents == null || accAmtCents <= 0L) -> onError(tr("detail.refund.error_account_amount"))
                            else -> onSave(
                                RefundDraft(
                                    amountCents = cents,
                                    accountId = accountId,
                                    timeMs = refundTimeMs,
                                    remark = remarkState.text.toString().trim(),
                                    currencyId = currencyId,
                                    accountAmountCents = accAmtCents,
                                ),
                                rememberAccount,
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                }
            }
        }
    }

    AccountPickerSheet(
        show = showAccountPicker,
        accounts = accounts,
        accountGroups = accountGroups,
        balances = balances,
        currencies = currencies,
        selectedAccountId = accountId,
        amountsHidden = amountsHidden,
        onToggleAmountsHidden = onToggleAmountsHidden,
        canMulti = false,
        masterRepo = masterRepo,
        bookId = bookId,
        defaultCurrencyId = currencyId,
        onShowNotice = onError,
        onSelectSingle = { acc ->
            accountId = acc.id
            accountAmountState.setTextAndPlaceCursorAtEnd("")
            showAccountPicker = false
        },
        onDismiss = { showAccountPicker = false },
    )

    DateTimePickerSheet(
        show = showRefundDatePicker,
        initialTimeMs = refundTimeMs,
        initialTab = 0,
        onConfirm = { picked ->
            refundTimeMs = picked
            showRefundDatePicker = false
        },
        onDismiss = { showRefundDatePicker = false },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DetailTagPickerSheet(
    show: Boolean,
    tags: List<TagEntity>,
    tagGroups: List<TagGroupEntity> = emptyList(),
    selectedIds: List<Long>,
    multiSelect: Boolean,
    masterRepo: MasterDataRepository? = null,
    bookId: Long = 1L,
    onOpenTagManage: (() -> Unit)? = null,
    onShowNotice: (String) -> Unit = {},
    onConfirm: (List<Long>) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val searchState = rememberTextFieldState()
    val activeTagIds = remember(tags) { tags.mapTo(HashSet()) { it.id } }
    var isMulti by remember { mutableStateOf(multiSelect || selectedIds.count { it in activeTagIds } >= 2) }
    var draftIds by remember { mutableStateOf(selectedIds.filter { it in activeTagIds }) }
    var newlyCreatedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    LaunchedEffect(show) {
        if (show) {
            val validSelected = selectedIds.filter { it in activeTagIds }
            draftIds = validSelected
            isMulti = multiSelect || validSelected.size >= 2
            newlyCreatedIds = emptySet()
            searchState.setTextAndPlaceCursorAtEnd("")
        }
    }
    LaunchedEffect(activeTagIds) {
        val stillPending = newlyCreatedIds.filterTo(HashSet()) { it !in activeTagIds }
        if (stillPending.size != newlyCreatedIds.size) {
            newlyCreatedIds = stillPending
        }
        if (draftIds.any { it !in activeTagIds && it !in newlyCreatedIds }) {
            draftIds = draftIds.filter { it in activeTagIds || it in newlyCreatedIds }
        }
    }

    val effectiveGroups = remember(tagGroups, bookId, com.kelsuita.starroad.data.Languages.current) {
        if (tagGroups.isNotEmpty()) tagGroups
        else listOf(TagGroupEntity(id = 0L, bookId = bookId, name = tr("master.group.default_name")))
    }
    val groupIds = remember(effectiveGroups) { effectiveGroups.mapTo(HashSet()) { it.id } }
    val defaultGroupId = effectiveGroups.first().id

    val query = searchState.text.toString().trim()
    val filteredTags = remember(tags, query) {
        if (query.isEmpty()) tags
        else tags.filter { it.name.contains(query, ignoreCase = true) }
    }
    val groupedSections = remember(effectiveGroups, filteredTags, groupIds, defaultGroupId) {
        val bucketMap = linkedMapOf<Long, MutableList<TagEntity>>()
        effectiveGroups.forEach { bucketMap[it.id] = mutableListOf() }
        filteredTags.forEach { tag ->
            val targetGroupId = if (tag.groupId in groupIds) tag.groupId else defaultGroupId
            bucketMap.getOrPut(targetGroupId) { mutableListOf() }.add(tag)
        }
        effectiveGroups.mapNotNull { group ->
            val items = bucketMap[group.id].orEmpty()
            if (items.isEmpty()) null else group to items
        }
    }

    var showAddDialog by remember { mutableStateOf(false) }
    val newNameState = rememberTextFieldState()
    var newTagColor by remember { mutableIntStateOf(1) }
    var newTagGroupId by remember { mutableLongStateOf(defaultGroupId) }

    val activeSelected = draftIds

    AppBottomSheet(
        show = show,
        title = tr("picker.tag.title"),
        onDismissRequest = onDismiss,
        startAction = if (onOpenTagManage != null) {
            {
                SheetIconAction(
                    icon = iconSettings,
                    contentDescription = tr("picker.tag.manage"),
                    onClick = {
                        onDismiss()
                        onOpenTagManage()
                    },
                )
            }
        } else {
            null
        },
        endAction = if (masterRepo != null) {
            {
                SheetIconAction(
                    icon = iconAdd,
                    contentDescription = tr("detail.picker.add_tag"),
                    onClick = {
                        newNameState.setTextAndPlaceCursorAtEnd(query)
                        newTagColor = 1
                        newTagGroupId = defaultGroupId
                        showAddDialog = true
                    },
                )
            }
        } else {
            null
        },
    ) { p ->
        val chipUnselectedBg = MiuixTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.72f)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = p.calculateTopPadding() + 6.dp,
                    bottom = p.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SegmentedTypeRow(
                tabs = listOf(tr("picker.tag.mode_single"), tr("picker.tag.mode_multi")),
                selectedIndex = if (isMulti) 1 else 0,
                onSelect = { idx ->
                    val nextMulti = idx == 1
                    if (!nextMulti && draftIds.size > 1) {
                        draftIds = draftIds.take(1)
                    }
                    isMulti = nextMulti
                },
            )
            if (tags.isNotEmpty()) {
                SheetTextField(
                    state = searchState,
                    label = tr("picker.tag.search_hint"),
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(
                                onClick = { searchState.setTextAndPlaceCursorAtEnd("") },
                            ) {
                                Icon(
                                    imageVector = iconClose,
                                    contentDescription = tr("detail.tag.clear"),
                                    modifier = Modifier.size(16.dp),
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Grouped pill-chip sections (Xiaoxing-aligned, Miuix squircle style)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .overScrollVertical()
                    .verticalScroll(rememberScrollState(), overscrollEffect = null),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (groupedSections.isEmpty()) {
                    SheetCard(insideMargin = PaddingValues(vertical = 28.dp, horizontal = 16.dp)) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tr(if (tags.isEmpty()) "picker.tag.empty" else "picker.tag.search_empty"),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                } else {
                    groupedSections.forEach { (group, groupTags) ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = group.name,
                                style = MiuixTheme.textStyles.footnote1,
                                fontWeight = FontWeight.Medium,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                            SheetCard(insideMargin = PaddingValues(14.dp)) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    groupTags.forEach { tag ->
                                        val checked = tag.id in activeSelected
                                        val tagColor = TagColorPalette.resolve(tag.color)
                                        val onTagColor = TagColorPalette.onColor(tag.color)
                                        Row(
                                            modifier = Modifier
                                                .squircleClip(12.dp)
                                                .background(if (checked) tagColor else chipUnselectedBg)
                                                .clickable {
                                                    if (isMulti) {
                                                        draftIds = if (tag.id in draftIds) draftIds - tag.id else draftIds + tag.id
                                                    } else {
                                                        onConfirm(if (tag.id in activeSelected) emptyList() else listOf(tag.id))
                                                        onDismiss()
                                                    }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            if (checked) {
                                                Icon(
                                                    imageVector = iconOk,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                    tint = onTagColor,
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(tagColor),
                                                )
                                            }
                                            Text(
                                                text = tag.name,
                                                style = MiuixTheme.textStyles.body2,
                                                fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
                                                color = if (checked) onTagColor else MiuixTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isMulti) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextButton(
                        text = tr("detail.tag.clear"),
                        enabled = draftIds.isNotEmpty(),
                        onClick = { draftIds = emptyList() },
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            onConfirm(draftIds)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = if (draftIds.isNotEmpty()) {
                                tr("picker.tag.confirm_count", draftIds.size)
                            } else {
                                tr("common.confirm")
                            },
                            color = MiuixTheme.colorScheme.onPrimary,
                        )
                    }
                }
            } else if (activeSelected.isNotEmpty()) {
                TextButton(
                    text = tr("detail.tag.none"),
                    onClick = {
                        onConfirm(emptyList())
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    AppDialog(
        show = showAddDialog,
        title = tr("detail.picker.add_tag"),
        onDismissRequest = { showAddDialog = false },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetTextField(
                state = newNameState,
                label = tr("detail.picker.tag_name"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            if (tagGroups.isNotEmpty()) {
                Text(
                    text = tr("master.tag.group"),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tagGroups.forEach { group ->
                        val selected = group.id == newTagGroupId
                        Row(
                            modifier = Modifier
                                .squircleClip(12.dp)
                                .background(
                                    if (selected) MiuixTheme.colorScheme.primary
                                    else MiuixTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
                                )
                                .clickable { newTagGroupId = group.id }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = group.name,
                                style = MiuixTheme.textStyles.body2,
                                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                color = if (selected) MiuixTheme.colorScheme.onPrimary
                                else MiuixTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Text(
                text = tr("master.tag.color"),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            TagColorPickerGrid(
                selectedColor = newTagColor,
                onSelect = { newTagColor = it },
            )
        }
        Spacer(Modifier.height(12.dp))
        DialogActionRow(
            onDismiss = { showAddDialog = false },
            onConfirm = {
                val name = newNameState.text.toString().trim()
                val repo = masterRepo ?: return@DialogActionRow
                if (name.isEmpty()) return@DialogActionRow
                val targetGroupId = if (tagGroups.isNotEmpty() && newTagGroupId in groupIds) {
                    newTagGroupId
                } else if (tagGroups.isNotEmpty()) {
                    tagGroups.first().id
                } else {
                    0L
                }
                scope.launch {
                    val newId = repo.saveTag(
                        TagEntity(
                            bookId = bookId,
                            groupId = targetGroupId,
                            name = name,
                            color = newTagColor,
                        ),
                    )
                    showAddDialog = false
                    if (newId > 0L) {
                        onShowNotice(tr("common.saved"))
                        if (isMulti) {
                            newlyCreatedIds = newlyCreatedIds + newId
                            draftIds = (draftIds + newId).distinct()
                        } else {
                            onConfirm(listOf(newId))
                            onDismiss()
                        }
                    }
                }
            },
        )
    }
}

@Composable
internal fun DetailMemberPickerSheet(
    show: Boolean,
    members: List<MemberEntity>,
    selectedMemberId: Long,
    memberSplits: List<Pair<Long, Long>>,
    totalCents: Long,
    currencyCode: String,
    onSelectSingle: (Long) -> Unit,
    onSaveMultiSplit: (List<Pair<Long, Long>>) -> Unit,
    onCreateMember: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val activeMembers = remember(members) { members.filter { it.isDeleted == 0 } }
    var mode by remember(show) { mutableIntStateOf(if (memberSplits.size >= 2) 1 else 0) }
    var pickedIds by remember(show, memberSplits, selectedMemberId) {
        mutableStateOf(
            if (memberSplits.size >= 2) {
                memberSplits.map { it.first }.toSet()
            } else if (selectedMemberId > 0L) {
                setOf(selectedMemberId)
            } else {
                activeMembers.firstOrNull { it.isDefault != 0 }?.let { setOf(it.id) } ?: emptySet()
            },
        )
    }
    var customAmounts by remember(show, memberSplits) {
        mutableStateOf(
            if (memberSplits.size >= 2) memberSplits.toMap() else emptyMap(),
        )
    }
    var editingAmountMember by remember { mutableStateOf<MemberEntity?>(null) }
    var lastEditingMemberName by remember { mutableStateOf("") }
    val editAmountState = rememberTextFieldState()
    var showCreateDialog by remember { mutableStateOf(false) }
    val newMemberNameState = rememberTextFieldState()

    fun computeSplits(ids: Set<Long>, custom: Map<Long, Long>): Map<Long, Long> {
        val ordered = activeMembers.map { it.id }.filter { it in ids }
        if (ordered.isEmpty()) return emptyMap()
        if (totalCents <= 0L) return ordered.associateWith { custom[it] ?: 0L }
        val locked = ordered.filter { it in custom }
        val unlocked = ordered.filter { it !in custom }
        if (unlocked.isEmpty()) {
            return ordered.associateWith { (custom[it] ?: 0L).coerceAtLeast(0L) }
        }
        val lockedSum = locked.sumOf { (custom[it] ?: 0L).coerceAtLeast(0L) }
        val remain = (totalCents - lockedSum).coerceAtLeast(0L)
        val each = remain / unlocked.size
        val extra = remain - each * unlocked.size
        val result = LinkedHashMap<Long, Long>(ordered.size)
        for (id in locked) result[id] = (custom[id] ?: 0L).coerceAtLeast(0L)
        unlocked.forEachIndexed { idx, id ->
            result[id] = each + if (idx == 0) extra else 0L
        }
        return result
    }

    val splitMap = remember(pickedIds, customAmounts, totalCents, activeMembers) {
        computeSplits(pickedIds, customAmounts)
    }
    val allSelected = activeMembers.isNotEmpty() && activeMembers.all { it.id in pickedIds }
    val anySelected = activeMembers.any { it.id in pickedIds }

    AppBottomSheet(
        show = show,
        title = tr("picker.member.title"),
        onDismissRequest = onDismiss,
    ) { p ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.72f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = p.calculateTopPadding() + 8.dp,
                    bottom = p.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (activeMembers.size >= 2) {
                SegmentedTypeRow(
                    tabs = listOf(tr("detail.member.single"), tr("detail.member.multi")),
                    selectedIndex = mode,
                    onSelect = { next ->
                        mode = next
                        if (next == 1 && pickedIds.isEmpty()) {
                            val fallback = selectedMemberId.takeIf { it > 0L }
                                ?: activeMembers.firstOrNull { it.isDefault != 0 }?.id
                                ?: activeMembers.firstOrNull()?.id
                            if (fallback != null) pickedIds = setOf(fallback)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (mode == 1 && activeMembers.size >= 2) {
                SheetCard(insideMargin = PaddingValues(0.dp)) {
                    BasicComponent(
                        title = tr("detail.member.select_all"),
                        summary = if (totalCents > 0L) {
                            tr("detail.member.total_amount", Money.format(totalCents, currencyCode))
                        } else {
                            null
                        },
                        startAction = {
                            Checkbox(
                                state = when {
                                    allSelected -> ToggleableState.On
                                    anySelected -> ToggleableState.Indeterminate
                                    else -> ToggleableState.Off
                                },
                                onClick = {
                                    pickedIds = if (allSelected) emptySet() else activeMembers.map { it.id }.toSet()
                                    customAmounts = emptyMap()
                                },
                            )
                        },
                        onClick = {
                            pickedIds = if (allSelected) emptySet() else activeMembers.map { it.id }.toSet()
                            customAmounts = emptyMap()
                        },
                    )
                }
            }

            SheetCard(insideMargin = PaddingValues(0.dp)) {
                activeMembers.forEach { m ->
                    if (mode == 0 || activeMembers.size < 2) {
                        BasicComponent(
                            title = m.name,
                            summary = if (m.isDefault != 0) tr("master.member.default_badge") else null,
                            startAction = {
                                MemberAvatarBadge(member = m, sizeDp = 32)
                            },
                            endActions = {
                                if (memberSplits.size < 2 && m.id == selectedMemberId) {
                                    Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary)
                                }
                            },
                            onClick = {
                                onSelectSingle(m.id)
                                onDismiss()
                            },
                        )
                    } else {
                        val checked = m.id in pickedIds
                        val amt = splitMap[m.id] ?: 0L
                        BasicComponent(
                            title = m.name,
                            summary = if (m.isDefault != 0) tr("master.member.default_badge") else null,
                            startAction = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = {
                                            pickedIds = if (checked) pickedIds - m.id else pickedIds + m.id
                                            customAmounts = customAmounts - m.id
                                        },
                                    )
                                    MemberAvatarBadge(member = m, sizeDp = 32)
                                }
                            },
                            endActions = {
                                if (checked) {
                                    Row(
                                        modifier = Modifier
                                            .clickable {
                                                editingAmountMember = m
                                                lastEditingMemberName = m.name
                                                editAmountState.setTextAndPlaceCursorAtEnd(
                                                    if (amt > 0L) "%.2f".format(Locale.US, amt / 100.0) else "",
                                                )
                                            }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = Money.format(amt, currencyCode),
                                            style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                            color = MiuixTheme.colorScheme.primary,
                                        )
                                        Icon(
                                            iconEdit,
                                            contentDescription = tr("common.edit"),
                                            modifier = Modifier.size(14.dp),
                                            tint = MiuixTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            },
                            onClick = {
                                pickedIds = if (checked) pickedIds - m.id else pickedIds + m.id
                                customAmounts = customAmounts - m.id
                            },
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (onCreateMember != null) {
                    TextButton(
                        text = tr("master.member.new"),
                        onClick = {
                            newMemberNameState.setTextAndPlaceCursorAtEnd("")
                            showCreateDialog = true
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (mode == 1 && activeMembers.size >= 2) {
                    val ordered = activeMembers.map { it.id }.filter { it in pickedIds }
                    val splitSum = ordered.sumOf { id -> splitMap[id] ?: 0L }
                    val splitsValid = ordered.size < 2 || totalCents <= 0L || splitSum == totalCents
                    Button(
                        enabled = splitsValid,
                        onClick = {
                            when {
                                ordered.size >= 2 -> {
                                    val splits = ordered.map { id -> id to (splitMap[id] ?: 0L) }
                                    onSaveMultiSplit(splits)
                                    onDismiss()
                                }
                                ordered.size == 1 -> {
                                    onSelectSingle(ordered.first())
                                    onDismiss()
                                }
                                else -> {
                                    val defId = activeMembers.firstOrNull { it.isDefault != 0 }?.id
                                        ?: activeMembers.firstOrNull()?.id
                                    if (defId != null) onSelectSingle(defId)
                                    onDismiss()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text(tr("common.confirm"), color = MiuixTheme.colorScheme.onPrimary)
                    }
                }
            }
        }
    }

    AppDialog(
        show = editingAmountMember != null,
        title = tr("detail.member.edit_amount_title", editingAmountMember?.name ?: lastEditingMemberName),
        onDismissRequest = { editingAmountMember = null },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTextField(
                state = editAmountState,
                label = tr("detail.member.edit_amount_hint"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            DialogActionRow(
                onDismiss = { editingAmountMember = null },
                onConfirm = {
                    val m = editingAmountMember
                    val parsedCents = Money.yuanStringToCents(editAmountState.text.toString())
                    if (m != null && parsedCents != null && parsedCents >= 0L) {
                        customAmounts = customAmounts + (m.id to parsedCents)
                    }
                    editingAmountMember = null
                },
            )
        }
    }

    AppDialog(
        show = showCreateDialog,
        title = tr("master.member.new"),
        onDismissRequest = { showCreateDialog = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTextField(
                state = newMemberNameState,
                label = tr("master.member.name"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            DialogActionRow(
                onDismiss = { showCreateDialog = false },
                confirmText = tr("common.save"),
                confirmEnabled = newMemberNameState.text.toString().trim().isNotEmpty(),
                onConfirm = {
                    val name = newMemberNameState.text.toString().trim()
                    if (name.isNotEmpty()) {
                        onCreateMember?.invoke(name)
                        showCreateDialog = false
                    }
                },
            )
        }
    }
}

internal data class CategoryDefaultEntry(
    val accountId: Long = 0L,
    val memberId: Long = 0L,
    val shopId: Long = 0L,
)

private val DetailSheetsJson = Json { ignoreUnknownKeys = true }

internal fun parseCategoryDefaultsMap(raw: String?): Map<Long, CategoryDefaultEntry> {
    if (raw.isNullOrBlank()) return emptyMap()
    return runCatching {
        val root = DetailSheetsJson.parseToJsonElement(raw) as? JsonObject ?: return emptyMap()
        val out = LinkedHashMap<Long, CategoryDefaultEntry>(root.size)
        for ((k, v) in root) {
            val catId = k.toLongOrNull() ?: continue
            val obj = v as? JsonObject ?: continue
            val accId = (obj["accountId"] as? JsonPrimitive)?.longOrNull ?: 0L
            val shopId = (obj["shopId"] as? JsonPrimitive)?.longOrNull ?: 0L
            val memberId = (obj["memberIds"] as? JsonArray)
                ?.firstOrNull()
                ?.let { (it as? JsonPrimitive)?.longOrNull }
                ?: 0L
            out[catId] = CategoryDefaultEntry(accountId = accId, memberId = memberId, shopId = shopId)
        }
        out
    }.getOrDefault(emptyMap())
}

/** Parses `DetailEntity.memberAmount` JSON (`{"data":[...]}` or legacy `[...]`) into `(memberId, cents)` pairs. */
internal fun parseMemberAmountSplits(raw: String?): List<Pair<Long, Long>> {
    val text = raw?.trim().orEmpty()
    if (!text.startsWith("{") && !text.startsWith("[")) return emptyList()
    return runCatching {
        val arr = when (val root = DetailSheetsJson.parseToJsonElement(text)) {
            is JsonArray -> root
            is JsonObject -> root["data"] as? JsonArray
            else -> null
        } ?: return@runCatching emptyList()
        arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val mid = (obj["memberId"] as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null
            if (mid <= 0L) return@mapNotNull null
            val amt = (obj["amount"] as? JsonPrimitive)?.doubleOrNull ?: 0.0
            mid to Money.yuanToCents(amt)
        }
    }.getOrDefault(emptyList())
}
