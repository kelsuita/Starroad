package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.Money
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun AccountEditPage(
    existing: AccountEntity?,
    currencies: List<CurrencyEntity>,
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
    val billingState = rememberTextFieldState(existing?.billingDate?.takeIf { it > 0 }?.toString().orEmpty())
    val repayState = rememberTextFieldState(existing?.repayDate?.takeIf { it > 0 }?.toString().orEmpty())
    val cardNumState = rememberTextFieldState(existing?.cardNum.orEmpty())
    val remarkState = rememberTextFieldState(existing?.remark.orEmpty())

    var typeIndex by remember { mutableIntStateOf((existing?.type ?: 0).coerceIn(0, 7)) }
    val curList = remember(currencies) { currencies.sortedBy { it.sortOrder } }
    var currencyIndex by remember(curList) {
        mutableIntStateOf(curList.indexOfFirst { it.id.toInt() == (existing?.currencyId ?: 0) }.coerceAtLeast(0))
    }
    var recordNetAssets by remember { mutableStateOf((existing?.isRecordNetAssets ?: 1) != 0) }
    var isHidden by remember { mutableStateOf((existing?.isHidden ?: 0) != 0) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val typeLabels = (0..7).map { accountTypeLabel(it) }

    fun save() {
        val name = nameState.text.toString().trim()
        if (name.isEmpty()) {
            onShowNotice(tr("account.edit.name_required"))
            return
        }
        val selectedCurId = curList.getOrNull(currencyIndex)?.id?.toInt() ?: 0
        val limitCents = Money.yuanStringToCents(creditLimitState.text.toString()) ?: 0L
        val billing = billingState.text.toString().toIntOrNull()?.coerceIn(0, 28) ?: 0
        val repay = repayState.text.toString().toIntOrNull()?.coerceIn(0, 28) ?: 0
        val entity = (existing ?: AccountEntity(name = name)).copy(
            name = name,
            type = typeIndex,
            currencyId = selectedCurId,
            isRecordNetAssets = if (recordNetAssets) 1 else 0,
            isHidden = if (isHidden) 1 else 0,
            creditLimitCents = if (typeIndex == 2) limitCents else 0L,
            billingDate = if (typeIndex == 2) billing else 0,
            repayDate = if (typeIndex == 2) repay else 0,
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
                expandable = false,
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
                .imePadding()
                .navigationBarsPadding(),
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
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(12.dp)) {
                            TextField(
                                state = nameState,
                                label = tr("account.edit.name"),
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            AppDropdownPreference(
                                title = tr("account.edit.type"),
                                items = typeLabels,
                                selectedIndex = typeIndex,
                                onSelectedIndexChange = { typeIndex = it },
                            )
                            if (curList.isNotEmpty()) {
                                AppDropdownPreference(
                                    title = tr("account.edit.currency"),
                                    items = curList.map { "${it.name} (${it.code})" },
                                    selectedIndex = currencyIndex,
                                    onSelectedIndexChange = { currencyIndex = it },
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
                    if (typeIndex == 2) {
                        item {
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(12.dp)) {
                                androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    TextField(
                                        state = creditLimitState,
                                        label = tr("account.edit.credit_limit"),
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
                                        label = tr("account.edit.repay_date"),
                                        useLabelAsPlaceholder = true,
                                        lineLimits = TextFieldLineLimits.SingleLine,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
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
