package com.kelsuita.starroad.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.ShopGroupEntity
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.db.TagGroupEntity
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.tr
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
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

/**
 * Xiaoxing-aligned Tag Management (`TagManageActivity`):
 * - Two-pane layout: left TagGroupEntity rail (drag-sort, tap active to manage, add group)
 *   + right TagEntity list (drag-sort, search across all groups).
 * - Tap tag -> action sheet (Batch copy/regroup/delete, View details, Migrate details, Edit, Delete).
 * - Tag colors: Xiaoxing 8 presets (1..8) + custom ARGB palette without truncating LCH custom colors.
 */
@Composable
internal fun TagManagePage(
    bookId: Long,
    books: List<BookEntity> = emptyList(),
    tagGroups: List<TagGroupEntity> = emptyList(),
    tags: List<TagEntity>,
    masterRepo: MasterDataRepository,
    onViewDetails: (title: String, tagIds: List<Long>) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()

    val effectiveGroups = remember(tagGroups, tags, bookId, com.kelsuita.starroad.data.Languages.current) {
        if (tagGroups.isNotEmpty()) tagGroups
        else listOf(TagGroupEntity(id = 0L, bookId = bookId, name = tr("master.group.default_name")))
    }
    val groupIds = remember(effectiveGroups) { effectiveGroups.mapTo(HashSet()) { it.id } }
    val defaultGroupId = effectiveGroups.first().id
    val groupMap = remember(effectiveGroups) { effectiveGroups.associateBy { it.id } }

    var activeGroupId by remember { mutableLongStateOf(defaultGroupId) }
    LaunchedEffect(effectiveGroups) {
        if (effectiveGroups.none { it.id == activeGroupId }) {
            activeGroupId = effectiveGroups.first().id
        }
    }

    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var batchMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showCopyBookSheet by remember { mutableStateOf(false) }
    var showMoveGroupSheet by remember { mutableStateOf(false) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }

    var migrateSource by remember { mutableStateOf<TagEntity?>(null) }
    var migrateTarget by remember { mutableStateOf<TagEntity?>(null) }
    var migrateDeleteSource by remember { mutableStateOf(false) }

    var actionGroup by remember { mutableStateOf<TagGroupEntity?>(null) }
    var showGroupActionSheet by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<TagGroupEntity?>(null) }
    var showGroupEditor by remember { mutableStateOf(false) }
    val groupNameState = rememberTextFieldState()
    var deleteGroupTarget by remember { mutableStateOf<TagGroupEntity?>(null) }
    var showDeleteGroupConfirm by remember { mutableStateOf(false) }

    var actionTag by remember { mutableStateOf<TagEntity?>(null) }
    var showTagActionSheet by remember { mutableStateOf(false) }
    var deleteTagTarget by remember { mutableStateOf<TagEntity?>(null) }
    var showDeleteTagDialog by remember { mutableStateOf(false) }

    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TagEntity?>(null) }
    val nameState = rememberTextFieldState()
    var colorVal by remember { mutableIntStateOf(1) }
    var pickedGroupId by remember { mutableLongStateOf(defaultGroupId) }

    fun resolvedGroupId(tag: TagEntity): Long =
        if (tag.groupId in groupIds) tag.groupId else defaultGroupId

    val activeTags = remember(tags, activeGroupId, groupIds, defaultGroupId) {
        tags.filter { resolvedGroupId(it) == activeGroupId }
    }
    val searchTags = remember(tags, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) emptyList()
        else tags.filter { it.name.contains(q, ignoreCase = true) }
    }
    val canCopyToOtherBook = remember(books, bookId) {
        books.any { it.isDeleted == 0 && it.id != bookId }
    }

    fun openEdit(tag: TagEntity?) {
        editing = tag
        nameState.setTextAndPlaceCursorAtEnd(tag?.name.orEmpty())
        colorVal = tag?.color?.takeIf { it != 0 } ?: 1
        pickedGroupId = tag?.let(::resolvedGroupId) ?: activeGroupId
        showEditor = true
    }

    fun handleTagTap(tag: TagEntity) {
        if (migrateSource != null) {
            if (tag.id == migrateSource!!.id) return
            migrateTarget = tag
            return
        }
        if (batchMode) {
            selectedIds = if (tag.id in selectedIds) selectedIds - tag.id else selectedIds + tag.id
            return
        }
        actionTag = tag
        showTagActionSheet = true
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
                title = tr("book_data.tags"),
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
                        val scopeList = if (searchQuery.isNotBlank()) searchTags else activeTags
                        val allSel = scopeList.isNotEmpty() && scopeList.all { it.id in selectedIds }
                        TopBarIconButton(
                            onClick = {
                                selectedIds = if (allSel) selectedIds - scopeList.map { it.id }.toSet()
                                else selectedIds + scopeList.map { it.id }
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
                            contentDescription = tr("master.tag.new"),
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
                        showMoveGroup = tagGroups.size >= 2,
                        onCopyToBook = { showCopyBookSheet = true },
                        onMoveGroup = { showMoveGroupSheet = true },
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
        val navBottom = navBarBottomPadding()
        val topPad = innerPadding.calculateTopPadding()
        val migSrc = migrateSource
        val hasTopBanner = showSearch || migSrc != null
        val tagListBottomPad = (if (batchMode) 112.dp else 16.dp) + if (imeVisible()) 0.dp else navBottom
        val listTopPad = if (hasTopBanner) 12.dp else topPad + 12.dp
        Box(
            Modifier
                .fillMaxSize()
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .imePadding(),
        ) {
            CenteredContentBox {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (hasTopBanner) Modifier.padding(top = topPad) else Modifier),
                ) {
                    if (showSearch) {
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
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
                        ) {}
                    }
                    if (migSrc != null) {
                        MasterMigrateBanner(
                            sourceName = migSrc.name,
                            onCancel = { migrateSource = null },
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (searchQuery.isBlank()) {
                            // Left TagGroup rail
                            LazyColumn(
                                overscrollEffect = null,
                                modifier = Modifier
                                    .width(108.dp)
                                    .fillMaxHeight()
                                    .padding(top = listTopPad)
                                    .squircleSurface(MiuixTheme.colorScheme.surfaceContainerHigh, 14.dp)
                                    .squircleClip(14.dp)
                                    .overScrollVertical(),
                                contentPadding = PaddingValues(bottom = tagListBottomPad),
                            ) {
                                if (tagGroups.isNotEmpty() && !batchMode && migrateSource == null) {
                                    item(key = "tag_groups_drag") {
                                        DragReorderCard(
                                            items = tagGroups,
                                            itemKey = { it.id },
                                            wrapInCard = false,
                                            onReorder = { ordered ->
                                                scope.launch { masterRepo.reorderTagGroups(ordered.map { it.id }) }
                                            },
                                        ) { group, _ ->
                                            val active = group.id == activeGroupId
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(if (active) MiuixTheme.colorScheme.tertiaryContainer else Color.Transparent)
                                                    .clickable {
                                                        if (active) {
                                                            actionGroup = group
                                                            showGroupActionSheet = true
                                                        } else {
                                                            activeGroupId = group.id
                                                        }
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                            ) {
                                                Text(
                                                    text = group.name,
                                                    style = MiuixTheme.textStyles.body2.copy(
                                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                                    ),
                                                    color = if (active) MiuixTheme.colorScheme.onTertiaryContainer else MiuixTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    items(effectiveGroups.size, key = { effectiveGroups[it].id }) { idx ->
                                        val group = effectiveGroups[idx]
                                        val active = group.id == activeGroupId
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(if (active) MiuixTheme.colorScheme.tertiaryContainer else Color.Transparent)
                                                .clickable { activeGroupId = group.id }
                                                .padding(horizontal = 12.dp, vertical = 14.dp),
                                        ) {
                                            Text(
                                                text = group.name,
                                                style = MiuixTheme.textStyles.body2.copy(
                                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                                ),
                                                color = if (active) MiuixTheme.colorScheme.onTertiaryContainer else MiuixTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                if (!batchMode && migrateSource == null) {
                                    item(key = "add_tag_group") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    editingGroup = null
                                                    groupNameState.setTextAndPlaceCursorAtEnd("")
                                                    showGroupEditor = true
                                                }
                                                .padding(horizontal = 10.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(iconAdd, null, modifier = Modifier.size(16.dp), tint = MiuixTheme.colorScheme.primary)
                                            Text(
                                                text = tr("master.group.add"),
                                                style = MiuixTheme.textStyles.footnote1,
                                                color = MiuixTheme.colorScheme.primary,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Right Tag list
                        LazyColumn(
                            state = scrollController.listState,
                            overscrollEffect = null,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                                .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                            contentPadding = PaddingValues(top = listTopPad, bottom = tagListBottomPad),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val listToDisplay = if (searchQuery.isNotBlank()) searchTags else activeTags
                            if (listToDisplay.isEmpty()) {
                                item(key = "tag_empty") {
                                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(16.dp)) {
                                        Text(tr("picker.empty"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                    }
                                }
                            } else if (!batchMode && migrateSource == null && searchQuery.isBlank()) {
                                item(key = "tag_drag_list") {
                                    DragReorderCard(
                                        items = listToDisplay,
                                        itemKey = { it.id },
                                        onReorder = { ordered ->
                                            scope.launch { masterRepo.reorderTags(ordered.map { it.id }) }
                                        },
                                    ) { tag, _ ->
                                        BasicComponent(
                                            title = tag.name,
                                            startAction = {
                                                ColoredSymbolBadge(iconTags, TagColorPalette.resolve(tag.color), 30, 16, 8, tint = TagColorPalette.onColor(tag.color))
                                            },
                                            endActions = {
                                                Icon(iconDragHandle, null, tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                            },
                                            onClick = { handleTagTap(tag) },
                                        )
                                    }
                                }
                            } else {
                                item(key = "tag_flat_list") {
                                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                        listToDisplay.forEach { tag ->
                                            val isSrc = migrateSource?.id == tag.id
                                            val checked = tag.id in selectedIds
                                            val groupLabel = if (searchQuery.isNotBlank()) groupMap[resolvedGroupId(tag)]?.name else null
                                            BasicComponent(
                                                title = tag.name,
                                                summary = groupLabel,
                                                enabled = !isSrc,
                                                startAction = {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        if (batchMode) {
                                                            Checkbox(
                                                                checked = checked,
                                                                onCheckedChange = null,
                                                            )
                                                        }
                                                        ColoredSymbolBadge(iconTags, TagColorPalette.resolve(tag.color), 30, 16, 8, tint = TagColorPalette.onColor(tag.color))
                                                    }
                                                },
                                                onClick = { handleTagTap(tag) },
                                            )
                                        }
                                    }
                                }
                            }
                            if (!batchMode && migrateSource == null && searchQuery.isBlank()) {
                                item(key = "tag_add_footer") {
                                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                        BasicComponent(
                                            title = tr("master.tag.new"),
                                            startAction = { Icon(iconAdd, null, tint = MiuixTheme.colorScheme.primary) },
                                            onClick = { openEdit(null) },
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

    // Group action sheet
    AppBottomSheet(
        show = showGroupActionSheet,
        title = actionGroup?.name ?: tr("master.group.edit"),
        onDismissRequest = { showGroupActionSheet = false },
    ) { p ->
        val grp = actionGroup
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                BasicComponent(
                    title = tr("master.action.view_details"),
                    startAction = { Icon(iconListView, null, tint = MiuixTheme.colorScheme.onSurface) },
                    onClick = {
                        showGroupActionSheet = false
                        if (grp != null) {
                            val ids = tags.filter { resolvedGroupId(it) == grp.id }.map { it.id }
                            if (ids.isEmpty()) onShowNotice(tr("picker.empty"))
                            else onViewDetails(grp.name, ids)
                        }
                    },
                )
                BasicComponent(
                    title = tr("common.edit"),
                    startAction = { Icon(iconEdit, null, tint = MiuixTheme.colorScheme.onSurface) },
                    onClick = {
                        showGroupActionSheet = false
                        if (grp != null) {
                            editingGroup = grp
                            groupNameState.setTextAndPlaceCursorAtEnd(grp.name)
                            showGroupEditor = true
                        }
                    },
                )
                if (tagGroups.size > 1 && grp != null) {
                    BasicComponent(
                        title = tr("common.delete"),
                        startAction = { Icon(iconDelete, null, tint = MiuixTheme.colorScheme.error) },
                        onClick = {
                            showGroupActionSheet = false
                            deleteGroupTarget = grp
                            showDeleteGroupConfirm = true
                        },
                    )
                }
            }
        }
    }

    // Group create/edit dialog
    AppDialog(
        show = showGroupEditor,
        title = tr(if (editingGroup == null) "master.group.new" else "master.group.edit"),
        onDismissRequest = { showGroupEditor = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTextField(
                state = groupNameState,
                label = tr("master.group.name"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            DialogActionRow(
                onDismiss = { showGroupEditor = false },
                onConfirm = {
                    val clean = groupNameState.text.toString().trim()
                    if (clean.isEmpty()) return@DialogActionRow
                    val entity = (editingGroup ?: TagGroupEntity(bookId = bookId, name = clean)).copy(name = clean)
                    scope.launch {
                        val savedId = masterRepo.saveTagGroup(entity)
                        if (editingGroup == null && savedId > 0L) activeGroupId = savedId
                        showGroupEditor = false
                        onShowNotice(tr("common.saved"))
                    }
                },
            )
        }
    }

    AppConfirmDialog(
        show = showDeleteGroupConfirm,
        title = tr("common.delete"),
        summary = tr("master.group.delete_confirm", deleteGroupTarget?.name.orEmpty()),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            val target = deleteGroupTarget
            showDeleteGroupConfirm = false
            if (target != null) {
                val fallback = tagGroups.firstOrNull { it.id != target.id }?.id ?: 0L
                scope.launch {
                    masterRepo.softDeleteTagGroup(target.id, fallback)
                    if (activeGroupId == target.id) activeGroupId = fallback
                    onShowNotice(tr("common.deleted"))
                }
            }
        },
        onDismissRequest = { showDeleteGroupConfirm = false },
    )

    // Tag action sheet
    AppBottomSheet(
        show = showTagActionSheet,
        title = actionTag?.name ?: tr("book_data.tags"),
        onDismissRequest = { showTagActionSheet = false },
    ) { p ->
        val target = actionTag
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                BasicComponent(
                    title = tr("master.action.batch"),
                    startAction = { Icon(iconSelectAll, null, tint = MiuixTheme.colorScheme.onSurface) },
                    onClick = {
                        showTagActionSheet = false
                        if (target != null) {
                            batchMode = true
                            selectedIds = setOf(target.id)
                        }
                    },
                )
                BasicComponent(
                    title = tr("master.action.view_details"),
                    startAction = { Icon(iconListView, null, tint = MiuixTheme.colorScheme.onSurface) },
                    onClick = {
                        showTagActionSheet = false
                        if (target != null) onViewDetails(target.name, listOf(target.id))
                    },
                )
                if (tags.size >= 2) {
                    BasicComponent(
                        title = tr("master.action.migrate_details"),
                        startAction = { Icon(iconMoveBook, null, tint = MiuixTheme.colorScheme.onSurface) },
                        onClick = {
                            showTagActionSheet = false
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
                        showTagActionSheet = false
                        if (target != null) openEdit(target)
                    },
                )
                BasicComponent(
                    title = tr("common.delete"),
                    startAction = { Icon(iconDelete, null, tint = MiuixTheme.colorScheme.error) },
                    onClick = {
                        showTagActionSheet = false
                        if (target != null) {
                            deleteTagTarget = target
                            showDeleteTagDialog = true
                        }
                    },
                )
            }
        }
    }

    // Tag editor sheet
    AppBottomSheet(
        show = showEditor,
        title = tr(if (editing == null) "master.tag.new" else "master.tag.edit"),
        onDismissRequest = { showEditor = false },
    ) { p ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.72f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(start = 16.dp, end = 16.dp, top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetTextField(
                state = nameState,
                label = tr("master.tag.name"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            if (tagGroups.isNotEmpty()) {
                SheetCard(insideMargin = PaddingValues(0.dp)) {
                    val selIdx = tagGroups.indexOfFirst { it.id == pickedGroupId }.coerceAtLeast(0)
                    AppDropdownPreference(
                        title = tr("master.tag.group"),
                        items = tagGroups.map { it.name },
                        selectedIndex = selIdx,
                        onSelectedIndexChange = { idx ->
                            tagGroups.getOrNull(idx)?.let { pickedGroupId = it.id }
                        },
                    )
                }
            }
            Text(
                text = tr("master.tag.color"),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            TagColorPickerGrid(selectedColor = colorVal, onSelect = { colorVal = it })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val target = editing
                if (target != null) {
                    TextButton(
                        text = tr("common.delete"),
                        onClick = {
                            showEditor = false
                            deleteTagTarget = target
                            showDeleteTagDialog = true
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error),
                    )
                }
                Button(
                    onClick = {
                        val name = nameState.text.toString().trim()
                        if (name.isEmpty()) return@Button
                        val groupIdToSave = if (tagGroups.isNotEmpty()) pickedGroupId else 0L
                        val entity = (editing ?: TagEntity(bookId = bookId, name = name)).copy(
                            name = name,
                            groupId = groupIdToSave,
                            color = colorVal,
                        )
                        scope.launch {
                            masterRepo.saveTag(entity)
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

    AppDialog(
        show = showDeleteTagDialog,
        title = tr("common.delete"),
        summary = tr("master.delete.confirm_summary", deleteTagTarget?.name.orEmpty()),
        onDismissRequest = { showDeleteTagDialog = false },
    ) {
        val target = deleteTagTarget
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (tags.size >= 2 && target != null) {
                DialogTextButton(
                    text = tr("master.delete.migrate_first"),
                    onClick = {
                        showDeleteTagDialog = false
                        migrateSource = target
                        migrateDeleteSource = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            DialogActionRow(
                onDismiss = { showDeleteTagDialog = false },
                onConfirm = {
                    showDeleteTagDialog = false
                    if (target != null) {
                        scope.launch {
                            masterRepo.softDeleteTag(target.id)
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
        onDeleteSourceChange = { migrateDeleteSource = it },
        onConfirm = {
            val from = migrateSource
            val to = migrateTarget
            val del = migrateDeleteSource
            migrateTarget = null
            migrateSource = null
            if (from != null && to != null) {
                scope.launch {
                    masterRepo.migrateTagDetails(from.id, to.id, del)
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
                val count = masterRepo.copyTagsToBook(ids, targetBook.id)
                batchMode = false
                selectedIds = emptySet()
                onShowNotice(tr("master.batch.copy_done", count, targetBook.name))
            }
        },
        onDismiss = { showCopyBookSheet = false },
    )

    AppBottomSheet(
        show = showMoveGroupSheet,
        title = tr("master.batch.move_group_title"),
        onDismissRequest = { showMoveGroupSheet = false },
    ) { p ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.56f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                tagGroups.forEach { group ->
                    BasicComponent(
                        title = group.name,
                        onClick = {
                            val ids = selectedIds.toList()
                            showMoveGroupSheet = false
                            scope.launch {
                                masterRepo.batchMoveTagsToGroup(ids, group.id)
                                batchMode = false
                                selectedIds = emptySet()
                                activeGroupId = group.id
                                onShowNotice(tr("common.saved"))
                            }
                        },
                    )
                }
            }
        }
    }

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
                masterRepo.batchSoftDeleteTags(ids)
                batchMode = false
                selectedIds = emptySet()
                onShowNotice(tr("common.deleted"))
            }
        },
        onDismissRequest = { showBatchDeleteConfirm = false },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TagColorPickerGrid(
    selectedColor: Int,
    onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 8 Xiaoxing preset colors (1..8)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TagColorPalette.presetIndices.forEach { idx ->
                val color = TagColorPalette.resolve(idx)
                val sel = selectedColor == idx || (selectedColor == 0 && idx == 1)
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(color)
                        .then(if (sel) Modifier.border(2.5.dp, MiuixTheme.colorScheme.onSurface, CircleShape) else Modifier)
                        .clickable { onSelect(idx) },
                )
            }
        }
        Text(
            text = tr("master.tag.color_custom"),
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        // Extra ARGB swatches (stored as raw ARGB ints, fully compatible with Xiaoxing LCH custom colors)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TagColorPalette.customSwatches.forEach { argb ->
                val sel = selectedColor == argb
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .then(if (sel) Modifier.border(2.5.dp, MiuixTheme.colorScheme.onSurface, CircleShape) else Modifier)
                        .clickable { onSelect(argb) },
                )
            }
        }
    }
}

/**
 * Xiaoxing-aligned Shop Management (`ShopManageActivity`):
 * - Two-pane layout: left ShopGroupEntity rail + right ShopEntity list.
 * - Circular first-character avatar by default + optional cropped gallery image (`shop_icons/`).
 * - Full batch copy/regroup/delete, detail view, detail migration, search, and drag-sort.
 */
@Composable
internal fun ShopManagePage(
    bookId: Long,
    books: List<BookEntity> = emptyList(),
    shopGroups: List<ShopGroupEntity> = emptyList(),
    shops: List<ShopEntity>,
    masterRepo: MasterDataRepository,
    onViewDetails: (title: String, shopIds: List<Long>) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()

    val effectiveGroups = remember(shopGroups, shops, bookId, com.kelsuita.starroad.data.Languages.current) {
        if (shopGroups.isNotEmpty()) shopGroups
        else listOf(ShopGroupEntity(id = 0L, bookId = bookId, name = tr("master.group.default_name")))
    }
    val groupIds = remember(effectiveGroups) { effectiveGroups.mapTo(HashSet()) { it.id } }
    val defaultGroupId = effectiveGroups.first().id
    val groupMap = remember(effectiveGroups) { effectiveGroups.associateBy { it.id } }

    var activeGroupId by remember { mutableLongStateOf(defaultGroupId) }
    LaunchedEffect(effectiveGroups) {
        if (effectiveGroups.none { it.id == activeGroupId }) {
            activeGroupId = effectiveGroups.first().id
        }
    }

    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var batchMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showCopyBookSheet by remember { mutableStateOf(false) }
    var showMoveGroupSheet by remember { mutableStateOf(false) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }

    var migrateSource by remember { mutableStateOf<ShopEntity?>(null) }
    var migrateTarget by remember { mutableStateOf<ShopEntity?>(null) }
    var migrateDeleteSource by remember { mutableStateOf(false) }

    var actionGroup by remember { mutableStateOf<ShopGroupEntity?>(null) }
    var showGroupActionSheet by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<ShopGroupEntity?>(null) }
    var showGroupEditor by remember { mutableStateOf(false) }
    val groupNameState = rememberTextFieldState()
    var deleteGroupTarget by remember { mutableStateOf<ShopGroupEntity?>(null) }
    var showDeleteGroupConfirm by remember { mutableStateOf(false) }

    var actionShop by remember { mutableStateOf<ShopEntity?>(null) }
    var showShopActionSheet by remember { mutableStateOf(false) }
    var deleteShopTarget by remember { mutableStateOf<ShopEntity?>(null) }
    var showDeleteShopDialog by remember { mutableStateOf(false) }

    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ShopEntity?>(null) }
    val nameState = rememberTextFieldState()
    var pickedGroupId by remember { mutableLongStateOf(defaultGroupId) }
    var pickedIcon by remember { mutableStateOf<String?>(null) }
    var showAvatarActionSheet by remember { mutableStateOf(false) }

    val shopIconCropper = rememberSquareImageCropPicker(outputSizePx = 200) { uri: Uri ->
        scope.launch {
            val saved = saveCustomSquareImage(
                context = context,
                uri = uri,
                dirName = "shop_icons",
                prefix = "shop",
                outputSizePx = 200,
            )
            if (saved != null) {
                pickedIcon = saved
            }
        }
    }

    fun resolvedGroupId(shop: ShopEntity): Long =
        if (shop.groupId in groupIds) shop.groupId else defaultGroupId

    val activeShops = remember(shops, activeGroupId, groupIds, defaultGroupId) {
        shops.filter { resolvedGroupId(it) == activeGroupId }
    }
    val searchShops = remember(shops, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) emptyList()
        else shops.filter { it.name.contains(q, ignoreCase = true) }
    }
    val canCopyToOtherBook = remember(books, bookId) {
        books.any { it.isDeleted == 0 && it.id != bookId }
    }

    fun openEdit(shop: ShopEntity?) {
        editing = shop
        nameState.setTextAndPlaceCursorAtEnd(shop?.name.orEmpty())
        pickedGroupId = shop?.let(::resolvedGroupId) ?: activeGroupId
        pickedIcon = shop?.icon
        showEditor = true
    }

    fun handleShopTap(shop: ShopEntity) {
        if (migrateSource != null) {
            if (shop.id == migrateSource!!.id) return
            migrateTarget = shop
            return
        }
        if (batchMode) {
            selectedIds = if (shop.id in selectedIds) selectedIds - shop.id else selectedIds + shop.id
            return
        }
        actionShop = shop
        showShopActionSheet = true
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
                title = tr("book_data.shops"),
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
                        val scopeList = if (searchQuery.isNotBlank()) searchShops else activeShops
                        val allSel = scopeList.isNotEmpty() && scopeList.all { it.id in selectedIds }
                        TopBarIconButton(
                            onClick = {
                                selectedIds = if (allSel) selectedIds - scopeList.map { it.id }.toSet()
                                else selectedIds + scopeList.map { it.id }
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
                            contentDescription = tr("master.shop.new"),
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
                        showMoveGroup = shopGroups.size >= 2,
                        onCopyToBook = { showCopyBookSheet = true },
                        onMoveGroup = { showMoveGroupSheet = true },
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
        val navBottom = navBarBottomPadding()
        val topPad = innerPadding.calculateTopPadding()
        val migSrc = migrateSource
        val hasTopBanner = showSearch || migSrc != null
        val shopListBottomPad = (if (batchMode) 112.dp else 16.dp) + if (imeVisible()) 0.dp else navBottom
        val listTopPad = if (hasTopBanner) 12.dp else topPad + 12.dp
        Box(
            Modifier
                .fillMaxSize()
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .imePadding(),
        ) {
            CenteredContentBox {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (hasTopBanner) Modifier.padding(top = topPad) else Modifier),
                ) {
                    if (showSearch) {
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
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
                        ) {}
                    }
                    if (migSrc != null) {
                        MasterMigrateBanner(
                            sourceName = migSrc.name,
                            onCancel = { migrateSource = null },
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (searchQuery.isBlank()) {
                            // Left ShopGroup rail
                            LazyColumn(
                                overscrollEffect = null,
                                modifier = Modifier
                                    .width(108.dp)
                                    .fillMaxHeight()
                                    .padding(top = listTopPad)
                                    .squircleSurface(MiuixTheme.colorScheme.surfaceContainerHigh, 14.dp)
                                    .squircleClip(14.dp)
                                    .overScrollVertical(),
                                contentPadding = PaddingValues(bottom = shopListBottomPad),
                            ) {
                                if (shopGroups.isNotEmpty() && !batchMode && migrateSource == null) {
                                    item(key = "shop_groups_drag") {
                                        DragReorderCard(
                                            items = shopGroups,
                                            itemKey = { it.id },
                                            wrapInCard = false,
                                            onReorder = { ordered ->
                                                scope.launch { masterRepo.reorderShopGroups(ordered.map { it.id }) }
                                            },
                                        ) { group, _ ->
                                            val active = group.id == activeGroupId
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(if (active) MiuixTheme.colorScheme.tertiaryContainer else Color.Transparent)
                                                    .clickable {
                                                        if (active) {
                                                            actionGroup = group
                                                            showGroupActionSheet = true
                                                        } else {
                                                            activeGroupId = group.id
                                                        }
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                            ) {
                                                Text(
                                                    text = group.name,
                                                    style = MiuixTheme.textStyles.body2.copy(
                                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                                    ),
                                                    color = if (active) MiuixTheme.colorScheme.onTertiaryContainer else MiuixTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    items(effectiveGroups.size, key = { effectiveGroups[it].id }) { idx ->
                                        val group = effectiveGroups[idx]
                                        val active = group.id == activeGroupId
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(if (active) MiuixTheme.colorScheme.tertiaryContainer else Color.Transparent)
                                                .clickable { activeGroupId = group.id }
                                                .padding(horizontal = 12.dp, vertical = 14.dp),
                                        ) {
                                            Text(
                                                text = group.name,
                                                style = MiuixTheme.textStyles.body2.copy(
                                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                                ),
                                                color = if (active) MiuixTheme.colorScheme.onTertiaryContainer else MiuixTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                if (!batchMode && migrateSource == null) {
                                    item(key = "add_shop_group") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    editingGroup = null
                                                    groupNameState.setTextAndPlaceCursorAtEnd("")
                                                    showGroupEditor = true
                                                }
                                                .padding(horizontal = 10.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(iconAdd, null, modifier = Modifier.size(16.dp), tint = MiuixTheme.colorScheme.primary)
                                            Text(
                                                text = tr("master.group.add"),
                                                style = MiuixTheme.textStyles.footnote1,
                                                color = MiuixTheme.colorScheme.primary,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Right Shop list
                        LazyColumn(
                            state = scrollController.listState,
                            overscrollEffect = null,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                                .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                            contentPadding = PaddingValues(top = listTopPad, bottom = shopListBottomPad),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val listToDisplay = if (searchQuery.isNotBlank()) searchShops else activeShops
                            if (listToDisplay.isEmpty()) {
                                item(key = "shop_empty") {
                                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(16.dp)) {
                                        Text(tr("picker.empty"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                    }
                                }
                            } else if (!batchMode && migrateSource == null && searchQuery.isBlank()) {
                                item(key = "shop_drag_list") {
                                    DragReorderCard(
                                        items = listToDisplay,
                                        itemKey = { it.id },
                                        onReorder = { ordered ->
                                            scope.launch { masterRepo.reorderShops(ordered.map { it.id }) }
                                        },
                                    ) { shop, _ ->
                                        BasicComponent(
                                            title = shop.name,
                                            startAction = { ShopAvatarBadge(shop = shop, sizeDp = 34) },
                                            endActions = {
                                                Icon(iconDragHandle, null, tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                            },
                                            onClick = { handleShopTap(shop) },
                                        )
                                    }
                                }
                            } else {
                                item(key = "shop_flat_list") {
                                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                        listToDisplay.forEach { shop ->
                                            val isSrc = migrateSource?.id == shop.id
                                            val checked = shop.id in selectedIds
                                            val groupLabel = if (searchQuery.isNotBlank()) groupMap[resolvedGroupId(shop)]?.name else null
                                            BasicComponent(
                                                title = shop.name,
                                                summary = groupLabel,
                                                enabled = !isSrc,
                                                startAction = {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        if (batchMode) {
                                                            Checkbox(
                                                                checked = checked,
                                                                onCheckedChange = null,
                                                            )
                                                        }
                                                        ShopAvatarBadge(shop = shop, sizeDp = 34)
                                                    }
                                                },
                                                onClick = { handleShopTap(shop) },
                                            )
                                        }
                                    }
                                }
                            }
                            if (!batchMode && migrateSource == null && searchQuery.isBlank()) {
                                item(key = "shop_add_footer") {
                                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                        BasicComponent(
                                            title = tr("master.shop.new"),
                                            startAction = { Icon(iconAdd, null, tint = MiuixTheme.colorScheme.primary) },
                                            onClick = { openEdit(null) },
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

    // Group action sheet
    AppBottomSheet(
        show = showGroupActionSheet,
        title = actionGroup?.name ?: tr("master.group.edit"),
        onDismissRequest = { showGroupActionSheet = false },
    ) { p ->
        val grp = actionGroup
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                BasicComponent(
                    title = tr("master.action.view_details"),
                    startAction = { Icon(iconListView, null, tint = MiuixTheme.colorScheme.onSurface) },
                    onClick = {
                        showGroupActionSheet = false
                        if (grp != null) {
                            val ids = shops.filter { resolvedGroupId(it) == grp.id }.map { it.id }
                            if (ids.isEmpty()) onShowNotice(tr("picker.empty"))
                            else onViewDetails(grp.name, ids)
                        }
                    },
                )
                BasicComponent(
                    title = tr("common.edit"),
                    startAction = { Icon(iconEdit, null, tint = MiuixTheme.colorScheme.onSurface) },
                    onClick = {
                        showGroupActionSheet = false
                        if (grp != null) {
                            editingGroup = grp
                            groupNameState.setTextAndPlaceCursorAtEnd(grp.name)
                            showGroupEditor = true
                        }
                    },
                )
                if (shopGroups.size > 1 && grp != null) {
                    BasicComponent(
                        title = tr("common.delete"),
                        startAction = { Icon(iconDelete, null, tint = MiuixTheme.colorScheme.error) },
                        onClick = {
                            showGroupActionSheet = false
                            deleteGroupTarget = grp
                            showDeleteGroupConfirm = true
                        },
                    )
                }
            }
        }
    }

    AppDialog(
        show = showGroupEditor,
        title = tr(if (editingGroup == null) "master.group.new" else "master.group.edit"),
        onDismissRequest = { showGroupEditor = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTextField(
                state = groupNameState,
                label = tr("master.group.name"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            DialogActionRow(
                onDismiss = { showGroupEditor = false },
                onConfirm = {
                    val clean = groupNameState.text.toString().trim()
                    if (clean.isEmpty()) return@DialogActionRow
                    val entity = (editingGroup ?: ShopGroupEntity(bookId = bookId, name = clean)).copy(name = clean)
                    scope.launch {
                        val savedId = masterRepo.saveShopGroup(entity)
                        if (editingGroup == null && savedId > 0L) activeGroupId = savedId
                        showGroupEditor = false
                        onShowNotice(tr("common.saved"))
                    }
                },
            )
        }
    }

    AppConfirmDialog(
        show = showDeleteGroupConfirm,
        title = tr("common.delete"),
        summary = tr("master.group.delete_confirm", deleteGroupTarget?.name.orEmpty()),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            val target = deleteGroupTarget
            showDeleteGroupConfirm = false
            if (target != null) {
                val fallback = shopGroups.firstOrNull { it.id != target.id }?.id ?: 0L
                scope.launch {
                    masterRepo.softDeleteShopGroup(target.id, fallback)
                    if (activeGroupId == target.id) activeGroupId = fallback
                    onShowNotice(tr("common.deleted"))
                }
            }
        },
        onDismissRequest = { showDeleteGroupConfirm = false },
    )

    // Shop action sheet
    AppBottomSheet(
        show = showShopActionSheet,
        title = actionShop?.name ?: tr("book_data.shops"),
        onDismissRequest = { showShopActionSheet = false },
    ) { p ->
        val target = actionShop
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                BasicComponent(
                    title = tr("master.action.batch"),
                    startAction = { Icon(iconSelectAll, null, tint = MiuixTheme.colorScheme.onSurface) },
                    onClick = {
                        showShopActionSheet = false
                        if (target != null) {
                            batchMode = true
                            selectedIds = setOf(target.id)
                        }
                    },
                )
                BasicComponent(
                    title = tr("master.action.view_details"),
                    startAction = { Icon(iconListView, null, tint = MiuixTheme.colorScheme.onSurface) },
                    onClick = {
                        showShopActionSheet = false
                        if (target != null) onViewDetails(target.name, listOf(target.id))
                    },
                )
                if (shops.size >= 2) {
                    BasicComponent(
                        title = tr("master.action.migrate_details"),
                        startAction = { Icon(iconMoveBook, null, tint = MiuixTheme.colorScheme.onSurface) },
                        onClick = {
                            showShopActionSheet = false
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
                        showShopActionSheet = false
                        if (target != null) openEdit(target)
                    },
                )
                BasicComponent(
                    title = tr("common.delete"),
                    startAction = { Icon(iconDelete, null, tint = MiuixTheme.colorScheme.error) },
                    onClick = {
                        showShopActionSheet = false
                        if (target != null) {
                            deleteShopTarget = target
                            showDeleteShopDialog = true
                        }
                    },
                )
            }
        }
    }

    // Shop editor sheet
    AppBottomSheet(
        show = showEditor,
        title = tr(if (editing == null) "master.shop.new" else "master.shop.edit"),
        onDismissRequest = { showEditor = false },
    ) { p ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.72f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(start = 16.dp, end = 16.dp, top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetTextField(
                state = nameState,
                label = tr("master.shop.name"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            SheetCard(insideMargin = PaddingValues(0.dp)) {
                ArrowPreference(
                    title = tr("master.shop.avatar"),
                    endActions = {
                        ShopAvatarBadge(
                            icon = pickedIcon,
                            name = nameState.text.toString().ifBlank { editing?.name.orEmpty() },
                            sizeDp = 34,
                        )
                    },
                    onClick = { showAvatarActionSheet = true },
                )
                if (shopGroups.isNotEmpty()) {
                    val selIdx = shopGroups.indexOfFirst { it.id == pickedGroupId }.coerceAtLeast(0)
                    AppDropdownPreference(
                        title = tr("master.shop.group"),
                        items = shopGroups.map { it.name },
                        selectedIndex = selIdx,
                        onSelectedIndexChange = { idx ->
                            shopGroups.getOrNull(idx)?.let { pickedGroupId = it.id }
                        },
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val target = editing
                if (target != null) {
                    TextButton(
                        text = tr("common.delete"),
                        onClick = {
                            showEditor = false
                            deleteShopTarget = target
                            showDeleteShopDialog = true
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error),
                    )
                }
                Button(
                    onClick = {
                        val name = nameState.text.toString().trim()
                        if (name.isEmpty()) return@Button
                        if (name == tr("detail.shop.none")) {
                            onShowNotice(tr("master.shop.name_reserved"))
                            return@Button
                        }
                        val groupIdToSave = if (shopGroups.isNotEmpty()) pickedGroupId else 0L
                        val entity = (editing ?: ShopEntity(bookId = bookId, name = name)).copy(
                            name = name,
                            groupId = groupIdToSave,
                            icon = pickedIcon,
                        )
                        scope.launch {
                            masterRepo.saveShop(entity)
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

    // Shop icon action sheet (aligned with Xiaoxing detail_shop_icon: 首字图标 / 相册选择裁剪)
    AppBottomSheet(
        show = showAvatarActionSheet,
        title = tr("master.shop.avatar"),
        onDismissRequest = { showAvatarActionSheet = false },
    ) { p ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                BasicComponent(
                    title = tr("master.shop.avatar_first_char"),
                    startAction = {
                        ShopAvatarBadge(
                            icon = null,
                            name = nameState.text.toString().ifBlank { editing?.name.orEmpty() },
                            sizeDp = 30,
                        )
                    },
                    onClick = {
                        pickedIcon = null
                        showAvatarActionSheet = false
                    },
                )
                BasicComponent(
                    title = tr("master.shop.avatar_pick_gallery"),
                    summary = tr("master.avatar.pick_gallery_sub"),
                    startAction = {
                        ColoredSymbolBadge(
                            icon = iconImage,
                            color = MiuixTheme.colorScheme.tertiaryContainer,
                            tint = MiuixTheme.colorScheme.onTertiaryContainer,
                            sizeDp = 30,
                            iconSizeDp = 16,
                            cornerDp = 9,
                        )
                    },
                    onClick = {
                        showAvatarActionSheet = false
                        shopIconCropper.launch("image/*")
                    },
                )
            }
        }
    }

    AppDialog(
        show = showDeleteShopDialog,
        title = tr("common.delete"),
        summary = tr("master.delete.confirm_summary", deleteShopTarget?.name.orEmpty()),
        onDismissRequest = { showDeleteShopDialog = false },
    ) {
        val target = deleteShopTarget
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (shops.size >= 2 && target != null) {
                DialogTextButton(
                    text = tr("master.delete.migrate_first"),
                    onClick = {
                        showDeleteShopDialog = false
                        migrateSource = target
                        migrateDeleteSource = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            DialogActionRow(
                onDismiss = { showDeleteShopDialog = false },
                onConfirm = {
                    showDeleteShopDialog = false
                    if (target != null) {
                        scope.launch {
                            masterRepo.softDeleteShop(target.id)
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
        onDeleteSourceChange = { migrateDeleteSource = it },
        onConfirm = {
            val from = migrateSource
            val to = migrateTarget
            val del = migrateDeleteSource
            migrateTarget = null
            migrateSource = null
            if (from != null && to != null) {
                scope.launch {
                    masterRepo.migrateShopDetails(from.id, to.id, del)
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
                val count = masterRepo.copyShopsToBook(ids, targetBook.id)
                batchMode = false
                selectedIds = emptySet()
                onShowNotice(tr("master.batch.copy_done", count, targetBook.name))
            }
        },
        onDismiss = { showCopyBookSheet = false },
    )

    AppBottomSheet(
        show = showMoveGroupSheet,
        title = tr("master.batch.move_group_title"),
        onDismissRequest = { showMoveGroupSheet = false },
    ) { p ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.56f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                shopGroups.forEach { group ->
                    BasicComponent(
                        title = group.name,
                        onClick = {
                            val ids = selectedIds.toList()
                            showMoveGroupSheet = false
                            scope.launch {
                                masterRepo.batchMoveShopsToGroup(ids, group.id)
                                batchMode = false
                                selectedIds = emptySet()
                                activeGroupId = group.id
                                onShowNotice(tr("common.saved"))
                            }
                        },
                    )
                }
            }
        }
    }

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
                masterRepo.batchSoftDeleteShops(ids)
                batchMode = false
                selectedIds = emptySet()
                onShowNotice(tr("common.deleted"))
            }
        },
        onDismissRequest = { showBatchDeleteConfirm = false },
    )
}
