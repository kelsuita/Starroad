package com.kelsuita.starroad.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.AccountGroupEntity
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.repo.MasterDataRules
import com.kelsuita.starroad.data.tr
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.menu.OverlayIconDropdownMenu
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * Xiaoxing Step 1 (`AccountTypeSelectActivity`): choose account type before creating an account.
 * Built-in types 1 (debit), 2 (credit), 3 (network) proceed to [AccountBankSelectPage];
 * all other types proceed straight to [AccountEditPage].
 */
@Composable
internal fun AccountTypeSelectPage(
    groups: List<AccountGroupEntity>,
    masterRepo: MasterDataRepository,
    onSelectType: (type: Int) -> Unit,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()

    var showGroupEditor by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<AccountGroupEntity?>(null) }
    var actionTargetGroup by remember { mutableStateOf<AccountGroupEntity?>(null) }
    var showActionSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deleteTargetGroup by remember { mutableStateOf<AccountGroupEntity?>(null) }
    var showDeleteBlocked by remember { mutableStateOf(false) }
    var deleteBlockedMessage by remember { mutableStateOf("") }
    val groupNameState = rememberTextFieldState()
    val groupRemarkState = rememberTextFieldState()

    val builtInTypes = remember(com.kelsuita.starroad.data.Languages.current) {
        listOf(
            Triple(0, tr("accounts.group.cash"), tr("account.type_sub.cash")),
            Triple(1, tr("accounts.group.debit"), tr("account.type_sub.debit")),
            Triple(2, tr("accounts.group.credit"), tr("account.type_sub.credit")),
            Triple(3, tr("accounts.group.network"), tr("account.type_sub.network")),
            Triple(4, tr("accounts.group.investment"), tr("account.type_sub.investment")),
            Triple(5, tr("accounts.group.prepaid"), tr("account.type_sub.prepaid")),
            Triple(6, tr("accounts.group.virtual"), tr("account.type_sub.virtual")),
            Triple(7, tr("accounts.group.borrow"), tr("account.type_sub.borrow")),
        )
    }
    val customGroups = remember(groups) {
        groups.filter { it.id >= 100L && it.isDeleted == 0 }.sortedBy { it.sortOrder }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("account.create.select_type_title"),
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = scrollController.isScrolled,
                scrollBehavior = scrollController.scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                },
                actions = {
                    TopBarIconButton(
                        onClick = {
                            editingGroup = null
                            groupNameState.setTextAndPlaceCursorAtEnd("")
                            groupRemarkState.setTextAndPlaceCursorAtEnd("")
                            showGroupEditor = true
                        },
                        icon = iconAdd,
                        contentDescription = tr("account.edit.custom_type_title"),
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
                        bottom = pageBottomPadding(innerPadding, 24.dp),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "account_type_builtin") {
                        CardSection(title = tr("account.create.builtin_types")) {
                            Card(
                                Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                                showDividers = LocalDividerConfig.current.showAccount,
                            ) {
                                builtInTypes.forEach { (typeId, name, sub) ->
                                    val spec = remember(typeId) { AccountIconRegistry.defaultForType(typeId) }
                                    BasicComponent(
                                        title = name,
                                        summary = sub,
                                        startAction = {
                                            AccountIconSpecBadge(spec = spec, sizeDp = 34, cornerDp = 10)
                                        },
                                        endActions = {
                                            Icon(
                                                imageVector = iconChevronForward,
                                                contentDescription = null,
                                                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                            )
                                        },
                                        onClick = { onSelectType(typeId) },
                                    )
                                }
                            }
                        }
                    }

                    if (customGroups.isNotEmpty()) {
                        item(key = "account_type_custom") {
                            CardSection(title = tr("account.create.custom_types")) {
                                Card(
                                    Modifier.fillMaxWidth(),
                                    cornerRadius = AppCardRadius,
                                    insideMargin = PaddingValues(0.dp),
                                    showDividers = LocalDividerConfig.current.showAccount,
                                ) {
                                    customGroups.forEach { group ->
                                        val spec = remember { AccountIconRegistry.defaultForType(100) }
                                        BasicComponent(
                                            title = group.name,
                                            summary = group.remark?.takeIf { it.isNotBlank() } ?: tr("account.type_sub.custom"),
                                            startAction = {
                                                AccountIconSpecBadge(spec = spec, sizeDp = 34, cornerDp = 10)
                                            },
                                            endActions = {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                ) {
                                                    IconButton(
                                                        onClick = {
                                                            actionTargetGroup = group
                                                            showActionSheet = true
                                                        },
                                                        modifier = Modifier.size(36.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = iconMore,
                                                            contentDescription = tr("common.more"),
                                                            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                                            modifier = Modifier.size(20.dp),
                                                        )
                                                    }
                                                    Icon(
                                                        imageVector = iconChevronForward,
                                                        contentDescription = null,
                                                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                                    )
                                                }
                                            },
                                            onClick = { onSelectType(group.id.toInt()) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    AppBottomSheet(
        show = showActionSheet,
        title = actionTargetGroup?.name ?: tr("account.create.custom_types"),
        onDismissRequest = { showActionSheet = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                BasicComponent(
                    title = tr("common.edit"),
                    startAction = { Icon(iconEdit, null, tint = MiuixTheme.colorScheme.onSurface) },
                    onClick = {
                        val g = actionTargetGroup
                        showActionSheet = false
                        if (g != null) {
                            editingGroup = g
                            groupNameState.setTextAndPlaceCursorAtEnd(g.name)
                            groupRemarkState.setTextAndPlaceCursorAtEnd(g.remark.orEmpty())
                            showGroupEditor = true
                        }
                    },
                )
                BasicComponent(
                    title = tr("common.delete"),
                    startAction = { Icon(iconDelete, null, tint = MiuixTheme.colorScheme.error) },
                    onClick = {
                        val g = actionTargetGroup
                        showActionSheet = false
                        if (g != null) {
                            scope.launch {
                                val using = masterRepo.getAccountsUsingCustomGroup(g.id)
                                if (using.isNotEmpty()) {
                                    deleteBlockedMessage = MasterDataRules.formatBlockingAccounts(using.map { it.name })
                                    showDeleteBlocked = true
                                } else {
                                    deleteTargetGroup = g
                                    showDeleteConfirm = true
                                }
                            }
                        }
                    },
                )
            }
        }
    }

    var savingGroup by remember(showGroupEditor) { mutableStateOf(false) }
    var lastDeleteGroupName by remember { mutableStateOf("") }
    deleteTargetGroup?.let { lastDeleteGroupName = it.name }

    AppDialog(
        show = showGroupEditor,
        title = tr(if (editingGroup == null) "account.edit.custom_type_title" else "account.create.edit_custom_type"),
        onDismissRequest = { if (!savingGroup) showGroupEditor = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTextField(
                state = groupNameState,
                label = tr("account.edit.type_name"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            SheetTextField(
                state = groupRemarkState,
                label = tr("account.edit.remark"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            DialogActionRow(
                onDismiss = { if (!savingGroup) showGroupEditor = false },
                confirmEnabled = !savingGroup,
                onConfirm = {
                    if (savingGroup) return@DialogActionRow
                    val clean = groupNameState.text.toString().trim()
                    val remark = groupRemarkState.text.toString().trim().ifEmpty { null }
                    if (clean.isNotEmpty()) {
                        val target = editingGroup
                        savingGroup = true
                        scope.launch {
                            try {
                                if (target == null) {
                                    val newId = masterRepo.createCustomAccountGroup(clean, remark)
                                    showGroupEditor = false
                                    onShowNotice(tr("common.saved"))
                                    onSelectType(newId.toInt())
                                } else {
                                    masterRepo.updateCustomAccountGroup(target.id, clean, remark)
                                    showGroupEditor = false
                                    onShowNotice(tr("common.saved"))
                                }
                            } finally {
                                savingGroup = false
                            }
                        }
                    }
                },
            )
        }
    }

    AppConfirmDialog(
        show = showDeleteConfirm,
        title = tr("common.delete"),
        summary = tr("account.create.delete_custom_type_confirm", lastDeleteGroupName),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            val target = deleteTargetGroup
            showDeleteConfirm = false
            if (target != null) {
                scope.launch {
                    val blocking = masterRepo.deleteCustomAccountGroup(target.id)
                    if (blocking != null) {
                        deleteBlockedMessage = blocking
                        showDeleteBlocked = true
                    } else {
                        onShowNotice(tr("common.deleted"))
                    }
                }
            }
        },
        onDismissRequest = { showDeleteConfirm = false },
    )

    AppDialog(
        show = showDeleteBlocked,
        title = tr("account.create.delete_custom_type_blocked_title"),
        onDismissRequest = { showDeleteBlocked = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = tr("account.create.delete_custom_type_in_use", deleteBlockedMessage),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 240.dp)
                    .verticalScroll(rememberScrollState()),
            )
            DialogTextButton(
                text = tr("common.ok"),
                onClick = { showDeleteBlocked = false },
                modifier = Modifier.fillMaxWidth(),
                role = GlassDialogButtonRole.Primary,
            )
        }
    }
}

private data class AccountPresetEntry(
    val displayName: String,
    val prefillName: String,
    val iconName: String,
    val iconRes: Int,
    val searchTerms: List<String> = emptyList(),
)

private fun formatBankPresetName(
    bank: String,
    isCredit: Boolean,
    debitSuffix: String,
    creditCardSuffix: String,
): String {
    val prefix = if (bank == "邮政储蓄") "邮储银行" else bank
    val suffix = if (isCredit) creditCardSuffix else debitSuffix
    return "$prefix$suffix"
}

private const val BANK_SORT_PREFS_NAME = "starroad_prefs"
private const val KEY_BANK_SORT_MODE = "bank_preset_sort_mode"
private const val KEY_BANK_SORT_REVERSE = "bank_preset_sort_reverse"
private const val BANK_SORT_MODE_DEFAULT = 0
private const val BANK_SORT_MODE_AZ = 1

private data class PresetSection(
    val key: String,
    val title: String?,
    val items: List<AccountPresetEntry>,
)

/**
 * Xiaoxing Step 2 (`AccountBankSelectActivity`): searchable list of banks or internet platforms
 * for debit (1), credit (2), and network (3) account creation.
 */
@Composable
internal fun AccountBankSelectPage(
    accountType: Int,
    onSelectPreset: (prefillName: String, iconName: String, iconRes: Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val contentBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()
    val searchState = rememberTextFieldState()

    val supportsBankSort = accountType == 1 || accountType == 2
    val sortPrefs = remember(context) {
        context.applicationContext.getSharedPreferences(BANK_SORT_PREFS_NAME, Context.MODE_PRIVATE)
    }
    var sortMode by remember(sortPrefs) {
        mutableIntStateOf(sortPrefs.getInt(KEY_BANK_SORT_MODE, BANK_SORT_MODE_DEFAULT).coerceIn(0, 1))
    }
    var sortReverse by remember(sortPrefs) {
        mutableStateOf(sortPrefs.getBoolean(KEY_BANK_SORT_REVERSE, false))
    }
    var showSortMenu by remember { mutableStateOf(false) }
    val sortAnchor = rememberGlassPopupAnchor()

    val updateSortMode: (Int) -> Unit = { mode ->
        sortMode = mode
        sortPrefs.edit().putInt(KEY_BANK_SORT_MODE, mode).apply()
    }
    val toggleSortReverse: () -> Unit = {
        val next = !sortReverse
        sortReverse = next
        sortPrefs.edit().putBoolean(KEY_BANK_SORT_REVERSE, next).apply()
    }

    val sortEntries = remember(
        com.kelsuita.starroad.data.Languages.current,
        sortMode,
        sortReverse,
    ) {
        listOf(
            DropdownEntry(
                items = listOf(
                    DropdownItem(
                        text = tr("account.create.sort_default"),
                        selected = sortMode == BANK_SORT_MODE_DEFAULT,
                        onClick = { updateSortMode(BANK_SORT_MODE_DEFAULT) },
                    ),
                    DropdownItem(
                        text = tr("account.create.sort_az"),
                        selected = sortMode == BANK_SORT_MODE_AZ,
                        onClick = { updateSortMode(BANK_SORT_MODE_AZ) },
                    ),
                ),
            ),
            DropdownEntry(
                items = listOf(
                    DropdownItem(
                        text = tr("account.create.sort_reverse"),
                        selected = sortReverse,
                        onClick = toggleSortReverse,
                    ),
                ),
            ),
        )
    }

    val typeLabel = remember(accountType, com.kelsuita.starroad.data.Languages.current) {
        when (accountType) {
            1 -> tr("accounts.group.debit")
            2 -> tr("accounts.group.credit")
            3 -> tr("accounts.group.network")
            else -> tr("accounts.group.custom")
        }
    }
    val debitSuffix = tr("accounts.group.debit")
    val creditCardSuffix = tr("account.create.credit_card_suffix")
    val defaultSpec = remember(accountType) { AccountIconRegistry.defaultForType(accountType) }

    val query = searchState.text.toString().trim()
    val matchesQuery: (AccountPresetEntry) -> Boolean = { preset ->
        query.isEmpty() ||
            preset.displayName.contains(query, ignoreCase = true) ||
            preset.iconName.contains(query, ignoreCase = true) ||
            preset.searchTerms.any { it.contains(query, ignoreCase = true) }
    }

    val sections = remember(
        accountType,
        debitSuffix,
        creditCardSuffix,
        sortMode,
        sortReverse,
        query,
        com.kelsuita.starroad.data.Languages.current,
    ) {
        fun buildBankEntry(bank: String, code: Int, isCredit: Boolean): AccountPresetEntry {
            val fullName = formatBankPresetName(bank, isCredit = isCredit, debitSuffix = debitSuffix, creditCardSuffix = creditCardSuffix)
            val spec = AccountIconRegistry.resolveSpec(bank, code, if (isCredit) 2 else 1)
            return AccountPresetEntry(fullName, fullName, bank, code, spec.aliases)
        }

        fun buildBankSections(isCredit: Boolean): List<PresetSection> {
            val allBanks = AccountIconRegistry.bankPresets
            return if (sortMode == BANK_SORT_MODE_AZ) {
                val ordered = allBanks
                    .sortedBy { AccountIconRegistry.bankPinyinKey(it.first) }
                    .let { if (sortReverse) it.reversed() else it }
                    .map { (bank, code) -> buildBankEntry(bank, code, isCredit) }
                    .filter(matchesQuery)
                if (ordered.isEmpty()) emptyList()
                else listOf(
                    PresetSection(
                        key = "banks_az",
                        title = if (isCredit) tr("account.create.section_all_banks") else null,
                        items = ordered,
                    ),
                )
            } else {
                val popularRank = AccountIconRegistry.popularBankOrder
                    .withIndex()
                    .associate { (idx, name) -> name to idx }
                val popular = allBanks
                    .filter { it.first in popularRank }
                    .sortedBy { popularRank[it.first] ?: Int.MAX_VALUE }
                    .let { if (sortReverse) it.reversed() else it }
                    .map { (bank, code) -> buildBankEntry(bank, code, isCredit) }
                    .filter(matchesQuery)
                val others = allBanks
                    .filter { it.first !in popularRank }
                    .sortedBy { AccountIconRegistry.bankPinyinKey(it.first) }
                    .let { if (sortReverse) it.reversed() else it }
                    .map { (bank, code) -> buildBankEntry(bank, code, isCredit) }
                    .filter(matchesQuery)
                buildList {
                    if (popular.isNotEmpty()) {
                        add(PresetSection("banks_popular", tr("account.create.section_popular_banks"), popular))
                    }
                    if (others.isNotEmpty()) {
                        add(PresetSection("banks_other", tr("account.create.section_other_banks"), others))
                    }
                }
            }
        }

        when (accountType) {
            1 -> buildBankSections(isCredit = false)
            2 -> buildList {
                val creditInternet = AccountIconRegistry.creditTopPresets
                    .map { (label, code) ->
                        val spec = AccountIconRegistry.resolveSpec(label, code, 2)
                        AccountPresetEntry(label, label, spec.name, code, spec.aliases)
                    }
                    .filter(matchesQuery)
                if (creditInternet.isNotEmpty()) {
                    add(PresetSection("credit_internet", tr("account.create.section_credit_internet"), creditInternet))
                }
                addAll(buildBankSections(isCredit = true))
            }
            3 -> {
                val items = AccountIconRegistry.internetPresets
                    .map { (label, code) ->
                        val spec = AccountIconRegistry.resolveSpec(label, code, 3)
                        AccountPresetEntry(label, label, spec.name, code, spec.aliases)
                    }
                    .filter(matchesQuery)
                if (items.isEmpty()) emptyList()
                else listOf(PresetSection("internet_presets", null, items))
            }
            else -> emptyList()
        }
    }

    val hasAnyPresetMatch = sections.any { it.items.isNotEmpty() }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier),
            containerColor = pageBackground,
            topBar = {
                StarroadTopAppBar(
                    title = tr("account.create.select_preset_title", typeLabel),
                    glass = blurActive,
                    pageBackground = pageBackground,
                    backdrop = contentBackdrop,
                    isContentScrolled = scrollController.isScrolled,
                    scrollBehavior = scrollController.scrollBehavior,
                    navigationIcon = {
                        TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                    },
                    actions = {
                        if (supportsBankSort) {
                            val isTopBarGlass = LocalTopBarGlass.current
                            if (isTopBarGlass) {
                                GlassIconButton(
                                    onClick = { showSortMenu = !showSortMenu },
                                    modifier = Modifier.glassPopupAnchor(
                                        anchor = sortAnchor,
                                        cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                                        floating = true,
                                    ),
                                    content = {
                                        Icon(
                                            imageVector = iconSort,
                                            contentDescription = tr("account.create.sort_menu"),
                                            tint = MiuixTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(28.dp).glassPopupAnchorContent(sortAnchor),
                                        )
                                    },
                                )
                            } else {
                                OverlayIconDropdownMenu(
                                    entries = sortEntries,
                                    collapseOnSelection = false,
                                ) {
                                    Icon(
                                        imageVector = iconSort,
                                        contentDescription = tr("account.create.sort_menu"),
                                        tint = MiuixTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }
                    },
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (blurActive) Modifier.layerBackdrop(contentBackdrop) else Modifier),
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
                            bottom = pageBottomPadding(innerPadding, 24.dp),
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "preset_search") {
                            TextField(
                                state = searchState,
                                label = tr("account.create.search_bank_hint"),
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        item(key = "preset_custom_top") {
                            val useQueryPrefill = query.isNotEmpty() && !hasAnyPresetMatch
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                BasicComponent(
                                    title = if (useQueryPrefill) {
                                        tr("account.create.custom_preset_with_query", query)
                                    } else {
                                        tr("account.create.custom_preset")
                                    },
                                    summary = tr(
                                        if (useQueryPrefill) "account.create.custom_preset_query_sub"
                                        else "account.create.custom_preset_sub",
                                    ),
                                    startAction = {
                                        AccountIconSpecBadge(spec = defaultSpec, sizeDp = 34, cornerDp = 10)
                                    },
                                    endActions = {
                                        Icon(
                                            imageVector = iconChevronForward,
                                            contentDescription = null,
                                            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                        )
                                    },
                                    onClick = {
                                        onSelectPreset(
                                            if (useQueryPrefill) query else "",
                                            defaultSpec.name,
                                            defaultSpec.iconResCode ?: 0,
                                        )
                                    },
                                )
                            }
                        }

                        sections.forEach { section ->
                            item(key = section.key) {
                                val cardContent: @Composable () -> Unit = {
                                    Card(
                                        Modifier.fillMaxWidth(),
                                        cornerRadius = AppCardRadius,
                                        insideMargin = PaddingValues(0.dp),
                                        showDividers = LocalDividerConfig.current.showAccount,
                                    ) {
                                        section.items.forEach { preset ->
                                            val spec = remember(preset.iconName, preset.iconRes, accountType) {
                                                AccountIconRegistry.resolveSpec(preset.iconName, preset.iconRes, accountType)
                                            }
                                            BasicComponent(
                                                title = preset.displayName,
                                                startAction = {
                                                    AccountIconSpecBadge(spec = spec, sizeDp = 34, cornerDp = 10)
                                                },
                                                endActions = {
                                                    Icon(
                                                        imageVector = iconChevronForward,
                                                        contentDescription = null,
                                                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                                    )
                                                },
                                                onClick = {
                                                    onSelectPreset(preset.prefillName, preset.iconName, preset.iconRes)
                                                },
                                            )
                                        }
                                    }
                                }
                                if (section.title != null) {
                                    CardSection(title = section.title) {
                                        cardContent()
                                    }
                                } else {
                                    cardContent()
                                }
                            }
                        }
                    }
                }
            }
        }

        if (blurActive && supportsBankSort) {
            GlassIconDropdownMenu(
                show = showSortMenu,
                onDismissRequest = { showSortMenu = false },
                anchor = sortAnchor,
                anchorContent = {
                    Icon(iconSort, contentDescription = null, modifier = Modifier.size(28.dp))
                },
                entries = sortEntries,
                backdrop = pageBackdrop,
                collapseOnSelection = false,
            )
        }
    }
}

/**
 * Miuix bottom sheet matching Xiaoxing `AccountIconActivity`:
 * 3 grouped tabs (通用 / 互联网 / 银行) in a 5-column icon grid + gallery custom image picker.
 */
@Composable
internal fun AccountIconPickerSheet(
    show: Boolean,
    selectedIconName: String?,
    selectedIconRes: Int,
    accountType: Int,
    onSelectPreset: (iconName: String, iconRes: Int) -> Unit,
    onSelectCustomFile: (fileName: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val groups = AccountIconGroup.entries
    val currentResolved = remember(selectedIconName, selectedIconRes, accountType) {
        if (AccountIconRegistry.isCustomImagePath(selectedIconName)) null
        else AccountIconRegistry.resolveSpec(selectedIconName, selectedIconRes, accountType)
    }
    var groupIndex by remember(show) {
        mutableIntStateOf(currentResolved?.group?.ordinal ?: 0)
    }
    val activeGroup = groups.getOrElse(groupIndex) { AccountIconGroup.GENERAL }
    val groupSpecs = remember(activeGroup) { AccountIconRegistry.byGroup[activeGroup].orEmpty() }

    val imagePicker = rememberSquareImageCropPicker(outputSizePx = 200) { uri: Uri ->
        scope.launch {
            val saved = saveCustomAccountIcon(context, uri)
            if (saved != null) {
                onSelectCustomFile(saved)
                onDismiss()
            }
        }
    }

    val gridListState = rememberLazyListState()
    LaunchedEffect(groupIndex, show) {
        if (show) gridListState.scrollToItem(0)
    }

    AppBottomSheet(
        show = show,
        title = tr("account.edit.icon_picker_title"),
        progressiveBlur = false,
        onDismissRequest = onDismiss,
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.76f)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SegmentedTypeRow(
                tabs = groups.map { tr(it.labelKey) },
                selectedIndex = groupIndex,
                onSelect = { groupIndex = it },
                insideCard = false,
            )

            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                BasicComponent(
                    title = tr("account.edit.icon_pick_gallery"),
                    summary = tr("account.edit.icon_pick_gallery_sub"),
                    startAction = {
                        ColoredSymbolBadge(
                            icon = iconImage,
                            color = MiuixTheme.colorScheme.tertiaryContainer,
                            tint = MiuixTheme.colorScheme.onTertiaryContainer,
                            sizeDp = 32,
                            iconSizeDp = 18,
                            cornerDp = 9,
                        )
                    },
                    onClick = { imagePicker.launch("image/*") },
                )
            }

            val rows = remember(groupSpecs) { groupSpecs.chunked(5) }
            LazyColumn(
                state = gridListState,
                overscrollEffect = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .overScrollVertical(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(rows, key = { it.first().resName }) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowItems.forEach { spec ->
                            val isSelected = currentResolved?.resName == spec.resName
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .then(
                                        if (isSelected) {
                                            Modifier
                                                .squircleSurface(MiuixTheme.colorScheme.tertiaryContainer, 12.dp)
                                                .squircleBorder(1.2.dp, MiuixTheme.colorScheme.primary, 12.dp)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .squircleClip(12.dp)
                                    .clickable {
                                        onSelectPreset(spec.name, spec.iconResCode ?: 0)
                                        onDismiss()
                                    }
                                    .padding(vertical = 8.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                AccountIconSpecBadge(spec = spec, sizeDp = 38, cornerDp = 11)
                                Text(
                                    text = spec.name,
                                    style = MiuixTheme.textStyles.footnote2.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = if (isSelected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        repeat(5 - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
                item(key = "icon_grid_spacer") {
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

private suspend fun saveCustomAccountIcon(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxEdge = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (maxEdge > 0 && maxEdge / sample > 512) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            ?: return@runCatching null
        val size = 144
        val minEdge = minOf(raw.width, raw.height).coerceAtLeast(1)
        val xOff = (raw.width - minEdge) / 2
        val yOff = (raw.height - minEdge) / 2
        val square = Bitmap.createBitmap(raw, xOff, yOff, minEdge, minEdge)
        val scaled = Bitmap.createScaledBitmap(square, size, size, true)
        if (square !== raw) square.recycle()
        raw.recycle()
        val dir = File(context.filesDir, "account_icons").apply { mkdirs() }
        val fileName = "acc_${System.currentTimeMillis()}.png"
        val out = File(dir, fileName)
        FileOutputStream(out).use { fos ->
            scaled.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        scaled.recycle()
        if (uri.scheme == "file") {
            uri.path?.let { path ->
                val src = File(path)
                if (src.parentFile?.name == "cover_crop") src.delete()
            }
        }
        fileName
    }.getOrNull()
}
