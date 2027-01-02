package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.StarroadApplication
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.repo.MasterDataRules
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.sync.CurrencyRateService
import com.kelsuita.starroad.sync.CurrencyRateSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SearchBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun MemberManagePage(
    bookId: Long,
    books: List<BookEntity> = emptyList(),
    members: List<MemberEntity>,
    masterRepo: MasterDataRepository,
    onViewDetails: (MemberEntity) -> Unit = {},
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()

    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var batchMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showCopyBookSheet by remember { mutableStateOf(false) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }

    var migrateSource by remember { mutableStateOf<MemberEntity?>(null) }
    var migrateTarget by remember { mutableStateOf<MemberEntity?>(null) }
    var migrateDeleteSource by remember { mutableStateOf(false) }

    var actionMember by remember { mutableStateOf<MemberEntity?>(null) }
    var showActionSheet by remember { mutableStateOf(false) }
    var deleteMember by remember { mutableStateOf<MemberEntity?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MemberEntity?>(null) }
    val nameState = rememberTextFieldState()
    var pickedIcon by remember { mutableStateOf<String?>(null) }
    var isDefaultMember by remember { mutableStateOf(false) }
    var showAvatarPicker by remember { mutableStateOf(false) }

    val filteredMembers = remember(members, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) members
        else members.filter { it.name.contains(q, ignoreCase = true) }
    }
    val canCopyToOtherBook = remember(books, bookId) {
        books.any { it.isDeleted == 0 && it.id != bookId }
    }

    fun openEdit(m: MemberEntity?) {
        editing = m
        nameState.setTextAndPlaceCursorAtEnd(m?.name.orEmpty())
        pickedIcon = m?.icon ?: MemberAvatarRegistry.randomCode()
        isDefaultMember = (m?.isDefault ?: 0) != 0
        showEditor = true
    }

    fun handleMemberTap(member: MemberEntity) {
        if (migrateSource != null) {
            if (member.id == migrateSource!!.id) return
            migrateTarget = member
            return
        }
        if (batchMode) {
            selectedIds = if (member.id in selectedIds) selectedIds - member.id else selectedIds + member.id
            return
        }
        actionMember = member
        showActionSheet = true
    }

    AppBackHandler(enabled = batchMode || migrateSource != null || showSearch) {
        when {
            migrateSource != null -> migrateSource = null
            batchMode -> {
                batchMode = false
                selectedIds = emptySet()
            }
            showSearch -> {
                showSearch = false
                searchQuery = ""
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("book_data.members"),
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = scrollController.isScrolled,
                scrollBehavior = scrollController.scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                },
                actions = {
                    if (batchMode) {
                        val selectableMembers = filteredMembers.filter { it.isDefault == 0 }
                        val allSel = selectableMembers.isNotEmpty() && selectableMembers.all { it.id in selectedIds }
                        TopBarIconButton(
                            onClick = {
                                selectedIds = if (allSel) emptySet() else selectableMembers.mapTo(LinkedHashSet()) { it.id }
                            },
                            icon = iconSelectAll,
                            contentDescription = tr("detail.member.select_all"),
                            tint = if (allSel) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                        )
                    } else {
                        TopBarIconButton(
                            onClick = {
                                showSearch = !showSearch
                                if (!showSearch) searchQuery = ""
                            },
                            icon = iconSearch,
                            contentDescription = tr("common.search"),
                        )
                        TopBarIconButton(
                            onClick = { openEdit(null) },
                            icon = iconAdd,
                            contentDescription = tr("master.member.new"),
                        )
                    }
                },
            )
        },
        bottomBar = {
            if (batchMode) {
                Box(modifier = Modifier.padding(bottom = navBarBottomPadding())) {
                    MasterBatchActionBar(
                        selectedCount = selectedIds.size,
                        canCopyToBook = canCopyToOtherBook,
                        onCopyToBook = { showCopyBookSheet = true },
                        onDelete = { showBatchDeleteConfirm = true },
                        onExit = {
                            batchMode = false
                            selectedIds = emptySet()
                        },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            Modifier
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
                        bottom = pageBottomPadding(innerPadding, if (batchMode) 120.dp else 28.dp),
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (showSearch) {
                        item(key = "member_search") {
                            SearchBar(
                                inputField = {
                                    InputField(
                                        query = searchQuery,
                                        onQueryChange = { searchQuery = it },
                                        onSearch = {},
                                        expanded = false,
                                        onExpandedChange = {},
                                        label = tr("common.search"),
                                    )
                                },
                                expanded = false,
                                onExpandedChange = {},
                            ) {}
                        }
                    }

                    val migSrc = migrateSource
                    if (migSrc != null) {
                        item(key = "member_migrate_banner") {
                            MasterMigrateBanner(
                                sourceName = migSrc.name,
                                onCancel = { migrateSource = null },
                            )
                        }
                    }

                    if (filteredMembers.isEmpty()) {
                        item(key = "member_empty") {
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(16.dp)) {
                                Text(tr("picker.empty"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                            }
                        }
                    } else if (!batchMode && migrateSource == null && searchQuery.isBlank()) {
                        item(key = "member_drag_list") {
                            CardSection(tr("master.drag_hint")) {
                                DragReorderCard(
                                    items = filteredMembers,
                                    itemKey = { it.id },
                                    onReorder = { ordered ->
                                        scope.launch { masterRepo.reorderMembers(ordered.map { it.id }) }
                                    },
                                ) { member, _ ->
                                    BasicComponent(
                                        title = member.name,
                                        summary = if (member.isDefault != 0) tr("master.member.default_badge") else null,
                                        startAction = { MemberAvatarBadge(member = member, sizeDp = 36) },
                                        endActions = {
                                            Icon(iconDragHandle, null, tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                        },
                                        onClick = { handleMemberTap(member) },
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "member_flat_list") {
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                filteredMembers.forEach { member ->
                                    val isSource = migrateSource?.id == member.id
                                    val checked = member.id in selectedIds
                                    BasicComponent(
                                        title = member.name,
                                        summary = if (member.isDefault != 0) tr("master.member.default_badge") else null,
                                        enabled = !isSource,
                                        startAction = {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                            ) {
                                                if (batchMode) {
                                                    Checkbox(
                                                        checked = checked,
                                                        onCheckedChange = null,
                                                    )
                                                }
                                                MemberAvatarBadge(member = member, sizeDp = 36)
                                            }
                                        },
                                        onClick = { handleMemberTap(member) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Member action sheet (matching Xiaoxing detail_member_action)
    AppBottomSheet(
        show = showActionSheet,
        title = actionMember?.name ?: tr("book_data.members"),
        onDismissRequest = { showActionSheet = false },
    ) { p ->
        val target = actionMember
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = p.calculateTopPadding() + 8.dp,
                    bottom = p.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                BasicComponent(
                    title = tr("master.action.batch"),
                    startAction = { Icon(iconSelectAll, null, tint = MiuixTheme.colorScheme.onSurface) },
                    onClick = {
                        showActionSheet = false
                        if (target != null) {
                            batchMode = true
                            selectedIds = setOf(target.id)
                        }
                    },
                )
                if (target != null && target.isDefault == 0) {
                    BasicComponent(
                        title = tr("master.action.set_default"),
                        startAction = { Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary) },
                        onClick = {
                            showActionSheet = false
                            scope.launch {
                                masterRepo.setDefaultMember(bookId, target.id)
                                onShowNotice(tr("common.saved"))
                            }
                        },
                    )
                }
                BasicComponent(
                    title = tr("master.action.view_details"),
                    startAction = { Icon(iconListView, null, tint = MiuixTheme.colorScheme.onSurface) },
                    onClick = {
                        showActionSheet = false
                        if (target != null) onViewDetails(target)
                    },
                )
                if (members.size >= 2) {
                    BasicComponent(
                        title = tr("master.action.migrate_details"),
                        startAction = { Icon(iconMoveBook, null, tint = MiuixTheme.colorScheme.onSurface) },
                        onClick = {
                            showActionSheet = false
                            if (target != null) {
                                migrateSource = target
                                migrateDeleteSource = false
                            }
                        },
                    )
                }
                BasicComponent(
                    title = tr("common.edit"),
                    startAction = { Icon(iconEdit, null, tint = MiuixTheme.colorScheme.onSurface) },
                    onClick = {
                        showActionSheet = false
                        if (target != null) openEdit(target)
                    },
                )
                BasicComponent(
                    title = tr("common.delete"),
                    startAction = { Icon(iconDelete, null, tint = MiuixTheme.colorScheme.error) },
                    onClick = {
                        showActionSheet = false
                        if (target != null) {
                            if (!MasterDataRules.canDeleteMember(target)) {
                                onShowNotice(tr("master.member.cannot_delete_default"))
                            } else {
                                deleteMember = target
                                showDeleteDialog = true
                            }
                        }
                    },
                )
            }
        }
    }

    // Member editor sheet
    AppBottomSheet(
        show = showEditor,
        title = tr(if (editing == null) "master.member.new" else "master.member.edit"),
        onDismissRequest = { showEditor = false },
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
                    bottom = p.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetTextField(
                state = nameState,
                label = tr("master.member.name"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            SheetCard(insideMargin = PaddingValues(0.dp)) {
                ArrowPreference(
                    title = tr("master.member.avatar"),
                    endActions = {
                        MemberAvatarBadge(
                            icon = pickedIcon,
                            name = nameState.text.toString().ifBlank { editing?.name.orEmpty() },
                            sizeDp = 34,
                        )
                    },
                    onClick = { showAvatarPicker = true },
                )
                val alreadyDefault = (editing?.isDefault ?: 0) != 0
                SwitchPreference(
                    title = tr("master.member.set_default"),
                    summary = tr(if (alreadyDefault) "master.member.default_locked" else "master.member.set_default_summary"),
                    checked = isDefaultMember,
                    onCheckedChange = { if (!alreadyDefault) isDefaultMember = it },
                    enabled = !alreadyDefault,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val m = editing
                if (m != null && MasterDataRules.canDeleteMember(m)) {
                    TextButton(
                        text = tr("common.delete"),
                        onClick = {
                            showEditor = false
                            deleteMember = m
                            showDeleteDialog = true
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error),
                    )
                }
                Button(
                    onClick = {
                        val name = nameState.text.toString().trim()
                        if (name.isEmpty()) return@Button
                        val entity = (editing ?: MemberEntity(bookId = bookId, name = name)).copy(
                            name = name,
                            icon = pickedIcon ?: MemberAvatarRegistry.defaultSpec.code,
                            isDefault = if (isDefaultMember) 1 else 0,
                        )
                        scope.launch {
                            masterRepo.saveMember(entity)
                            showEditor = false
                            onShowNotice(tr("common.saved"))
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                }
            }
        }
    }

    MemberAvatarPickerSheet(
        show = showAvatarPicker,
        selectedIcon = pickedIcon,
        memberName = nameState.text.toString().ifBlank { editing?.name.orEmpty() },
        onSelectAvatar = { pickedIcon = it },
        onDismiss = { showAvatarPicker = false },
    )

    // Delete confirm dialog with Xiaoxing-style "转移明细" option
    AppDialog(
        show = showDeleteDialog,
        title = tr("common.delete"),
        summary = tr("master.delete.confirm_summary", deleteMember?.name.orEmpty()),
        onDismissRequest = { showDeleteDialog = false },
    ) {
        val target = deleteMember
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (members.size >= 2 && target != null) {
                DialogTextButton(
                    text = tr("master.delete.migrate_first"),
                    onClick = {
                        showDeleteDialog = false
                        migrateSource = target
                        migrateDeleteSource = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            DialogActionRow(
                onDismiss = { showDeleteDialog = false },
                onConfirm = {
                    showDeleteDialog = false
                    if (target != null) {
                        scope.launch {
                            masterRepo.softDeleteMember(target.id)
                            onShowNotice(tr("common.deleted"))
                        }
                    }
                },
                confirmText = tr("common.delete"),
                destructive = true,
            )
        }
    }

    MasterMigrateConfirmDialog(
        show = migrateSource != null && migrateTarget != null,
        fromName = migrateSource?.name.orEmpty(),
        toName = migrateTarget?.name.orEmpty(),
        deleteSource = migrateDeleteSource,
        canDeleteSource = migrateSource?.let { MasterDataRules.canDeleteMember(it) } ?: false,
        onDeleteSourceChange = { migrateDeleteSource = it },
        onConfirm = {
            val from = migrateSource
            val to = migrateTarget
            val del = migrateDeleteSource
            migrateTarget = null
            migrateSource = null
            if (from != null && to != null) {
                scope.launch {
                    masterRepo.migrateMemberDetails(from.id, to.id, del)
                    onShowNotice(tr("master.migrate.done"))
                }
            }
        },
        onDismiss = { migrateTarget = null },
    )

    MasterCopyBookPickerSheet(
        show = showCopyBookSheet,
        books = books,
        currentBookId = bookId,
        onSelectBook = { targetBook ->
            val ids = selectedIds.toList()
            scope.launch {
                val count = masterRepo.copyMembersToBook(ids, targetBook.id)
                batchMode = false
                selectedIds = emptySet()
                onShowNotice(tr("master.batch.copy_done", count, targetBook.name))
            }
        },
        onDismiss = { showCopyBookSheet = false },
    )

    AppConfirmDialog(
        show = showBatchDeleteConfirm,
        title = tr("common.delete"),
        summary = tr("master.batch.delete_confirm", selectedIds.size),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            val ids = selectedIds.toList()
            showBatchDeleteConfirm = false
            scope.launch {
                masterRepo.batchSoftDeleteMembers(ids)
                batchMode = false
                selectedIds = emptySet()
                onShowNotice(tr("common.deleted"))
            }
        },
        onDismissRequest = { showBatchDeleteConfirm = false },
    )
}

@Composable
internal fun CurrencyManagePage(
    currencies: List<CurrencyEntity>,
    masterRepo: MasterDataRepository,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as? StarroadApplication
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()

    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CurrencyEntity?>(null) }
    val codeState = rememberTextFieldState()
    val nameState = rememberTextFieldState()
    val rateState = rememberTextFieldState()
    var enabledInPicker by remember { mutableStateOf(true) }

    var rateConfig by remember { mutableStateOf(CurrencyRateService.loadConfig(context)) }
    var syncingRates by remember { mutableStateOf(false) }
    val rateTimeFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    fun syncNow() {
        val db = app?.database ?: return
        if (syncingRates) return
        syncingRates = true
        scope.launch {
            val res = CurrencyRateService.syncDatabaseRates(context, db, force = true)
            rateConfig = CurrencyRateService.loadConfig(context)
            syncingRates = false
            if (res.errorMessage != null) {
                onShowNotice(tr("currency.sync_failed", res.errorMessage))
            } else {
                onShowNotice(tr("currency.sync_done", res.updatedCount))
            }
        }
    }

    val q = searchQuery.trim()
    val enabledCurrencies = remember(currencies, q) {
        currencies.filter { cur ->
            (cur.id == 0L || cur.isUsed != 0) && (
                q.isEmpty() ||
                    cur.name.contains(q, ignoreCase = true) ||
                    cur.code.contains(q, ignoreCase = true)
                )
        }
    }
    val disabledCurrencies = remember(currencies, q) {
        currencies.filter { cur ->
            (cur.id != 0L && cur.isUsed == 0) && (
                q.isEmpty() ||
                    cur.name.contains(q, ignoreCase = true) ||
                    cur.code.contains(q, ignoreCase = true)
                )
        }
    }

    fun openEdit(cur: CurrencyEntity?) {
        editing = cur
        codeState.setTextAndPlaceCursorAtEnd(cur?.code.orEmpty())
        nameState.setTextAndPlaceCursorAtEnd(cur?.name.orEmpty())
        rateState.setTextAndPlaceCursorAtEnd(cur?.rate?.toString().orEmpty())
        enabledInPicker = cur == null || cur.id == 0L || cur.isUsed != 0
        showEditor = true
    }

    AppBackHandler(enabled = showSearch) {
        showSearch = false
        searchQuery = ""
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("book_data.currency_manage"),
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
                            showSearch = !showSearch
                            if (!showSearch) searchQuery = ""
                        },
                        icon = iconSearch,
                        contentDescription = tr("common.search"),
                    )
                    TopBarIconButton(
                        onClick = ::syncNow,
                        icon = iconRefresh,
                        contentDescription = tr("currency.sync_now"),
                    )
                    TopBarIconButton(
                        onClick = { openEdit(null) },
                        icon = iconAdd,
                        contentDescription = tr("master.currency.new"),
                    )
                },
            )
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)) {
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (showSearch) {
                        item(key = "currency_search") {
                            SearchBar(
                                inputField = {
                                    InputField(
                                        query = searchQuery,
                                        onQueryChange = { searchQuery = it },
                                        onSearch = {},
                                        expanded = false,
                                        onExpandedChange = {},
                                        label = tr("common.search"),
                                    )
                                },
                                expanded = false,
                                onExpandedChange = {},
                            ) {}
                        }
                    }

                    if (q.isEmpty()) {
                        item(key = "currency_auto_card") {
                            CardSection(tr("currency.auto_section")) {
                                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                    SwitchPreference(
                                        title = tr("currency.auto_title"),
                                        summary = tr("currency.auto_summary"),
                                        checked = rateConfig.autoUpdateEnabled,
                                        onCheckedChange = { checked ->
                                            val next = rateConfig.copy(autoUpdateEnabled = checked)
                                            CurrencyRateService.saveConfig(context, next)
                                            rateConfig = next
                                        },
                                    )
                                    val sourceOptions = listOf(
                                        CurrencyRateSource.MASTERCARD to tr("currency.source_mastercard"),
                                        CurrencyRateSource.OPEN_ER_API to tr("currency.source_open_er"),
                                    )
                                    AppDropdownPreference(
                                        title = tr("currency.source_title"),
                                        items = sourceOptions.map { it.second },
                                        selectedIndex = sourceOptions.indexOfFirst { it.first == rateConfig.source }.coerceAtLeast(0),
                                        onSelectedIndexChange = { idx ->
                                            val next = rateConfig.copy(source = sourceOptions[idx].first)
                                            CurrencyRateService.saveConfig(context, next)
                                            rateConfig = next
                                        },
                                    )
                                    BasicComponent(
                                        title = if (syncingRates) tr("currency.syncing") else tr("currency.sync_now"),
                                        summary = if (rateConfig.lastUpdatedMs > 0L) {
                                            tr("currency.last_sync", rateTimeFmt.format(Date(rateConfig.lastUpdatedMs)))
                                        } else {
                                            tr("currency.never_synced")
                                        },
                                        onClick = ::syncNow,
                                    )
                                }
                            }
                        }
                    }

                    if (enabledCurrencies.isNotEmpty()) {
                        item(key = "currency_enabled_section") {
                            val title = if (q.isEmpty()) {
                                "${tr("master.currency.enabled_section")} · ${tr("master.drag_hint")}"
                            } else {
                                tr("master.currency.enabled_section")
                            }
                            CardSection(title) {
                                if (q.isEmpty()) {
                                    DragReorderCard(
                                        items = enabledCurrencies,
                                        itemKey = { it.id },
                                        onReorder = { ordered ->
                                            scope.launch { masterRepo.reorderCurrencies(ordered.map { it.id }) }
                                        },
                                    ) { cur, _ ->
                                        BasicComponent(
                                            title = "${cur.name} (${cur.code})",
                                            summary = if (cur.isCustom == 0) tr("master.currency.builtin") else null,
                                            endActions = {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = "${cur.rate}",
                                                        style = MiuixTheme.textStyles.body2,
                                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                    )
                                                    Icon(iconDragHandle, null, tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                                }
                                            },
                                            onClick = { openEdit(cur) },
                                        )
                                    }
                                } else {
                                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                        enabledCurrencies.forEach { cur ->
                                            BasicComponent(
                                                title = "${cur.name} (${cur.code})",
                                                summary = if (cur.isCustom == 0) tr("master.currency.builtin") else null,
                                                endActions = {
                                                    Text(
                                                        text = "${cur.rate}",
                                                        style = MiuixTheme.textStyles.body2,
                                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                    )
                                                },
                                                onClick = { openEdit(cur) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (disabledCurrencies.isNotEmpty()) {
                        item(key = "currency_disabled_section") {
                            CardSection(tr("master.currency.other_section")) {
                                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                    disabledCurrencies.forEach { cur ->
                                        SwitchPreference(
                                            title = "${cur.name} (${cur.code})",
                                            summary = "${cur.rate}",
                                            checked = false,
                                            onCheckedChange = { checked ->
                                                scope.launch { masterRepo.setCurrencyUsed(cur.id, checked) }
                                            },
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

    var deleteCurrencyTarget by remember { mutableStateOf<CurrencyEntity?>(null) }
    var lastDeleteCurrencyName by remember { mutableStateOf("") }
    deleteCurrencyTarget?.let { lastDeleteCurrencyName = "${it.name} (${it.code})" }

    AppBottomSheet(
        show = showEditor,
        title = tr(if (editing == null) "master.currency.new" else "master.currency.edit"),
        onDismissRequest = { showEditor = false },
    ) { p ->
        val builtIn = editing?.isCustom == 0
        val isCny = editing?.id == 0L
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
                    bottom = p.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetTextField(codeState, label = tr("master.currency.code"), enabled = !builtIn, useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth())
            SheetTextField(nameState, label = tr("master.currency.name"), enabled = !builtIn, useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth())
            SheetTextField(
                rateState,
                label = tr("master.currency.rate"),
                enabled = !isCny,
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            if (!isCny) {
                SheetCard(insideMargin = PaddingValues(0.dp)) {
                    SwitchPreference(
                        title = tr("master.currency.enabled"),
                        checked = enabledInPicker,
                        onCheckedChange = { enabledInPicker = it },
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val c = editing
                if (c != null && MasterDataRules.canDeleteCurrency(c)) {
                    TextButton(
                        text = tr("common.delete"),
                        onClick = {
                            showEditor = false
                            deleteCurrencyTarget = c
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error),
                    )
                }
                Button(
                    onClick = {
                        val code = codeState.text.toString().trim()
                        val name = nameState.text.toString().trim()
                        val parsedRate = if (isCny) 1.0 else rateState.text.toString().trim().toDoubleOrNull()
                        if ((code.isEmpty() || name.isEmpty()) && !builtIn) return@Button
                        if (parsedRate == null || !parsedRate.isFinite() || parsedRate <= 0.0) {
                            onShowNotice(tr("detail.error.invalid_amount"))
                            return@Button
                        }
                        scope.launch {
                            masterRepo.saveCurrency(code, name, parsedRate, editing, isUsed = if (isCny) true else enabledInPicker)
                            showEditor = false
                            onShowNotice(tr("common.saved"))
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                }
            }
        }
    }

    AppConfirmDialog(
        show = deleteCurrencyTarget != null,
        title = tr("common.delete"),
        summary = tr("master.delete.confirm_summary", lastDeleteCurrencyName),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            val target = deleteCurrencyTarget
            deleteCurrencyTarget = null
            if (target != null) {
                scope.launch {
                    masterRepo.softDeleteCurrency(target.id)
                    onShowNotice(tr("common.deleted"))
                }
            }
        },
        onDismissRequest = { deleteCurrencyTarget = null },
    )
}
