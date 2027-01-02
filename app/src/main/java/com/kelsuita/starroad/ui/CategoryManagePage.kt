package com.kelsuita.starroad.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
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
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.repo.CategoryDefaultsRules
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.AccountLinkRules
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SearchBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

private val LOCKED_TRANSFER_NAMES = setOf("账户互转", "信用还款")

@Composable
internal fun CategoryManagePage(
    detailType: Int,
    bookId: Long,
    books: List<BookEntity> = emptyList(),
    incomeBigCategoryEnabled: Boolean = true,
    bigCategories: List<CategoryBigEntity>,
    smallCategories: List<CategorySmallEntity>,
    accounts: List<AccountEntity> = emptyList(),
    categoryDefaultsJson: String? = null,
    masterRepo: MasterDataRepository,
    onViewDetails: (title: String, bigTypeId: Long, smallTypeId: Long) -> Unit = { _, _, _ -> },
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()

    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var pickedIcon by remember { mutableStateOf<String?>(null) }

    val onlyIcon = detailType == 3 || detailType == 4
    val showBigPane = detailType == 0 || (detailType == 1 && incomeBigCategoryEnabled)

    val filteredBigs = remember(bigCategories, detailType) {
        bigCategories.filter { it.isDeleted == 0 && (if (detailType == 4) it.isSystem != 0 else it.detailType == detailType) }
    }
    val allTypedSmalls = remember(smallCategories, detailType) {
        smallCategories.filter {
            it.isDeleted == 0 && (if (detailType == 4) it.isSystem != 0 else it.detailType == detailType)
        }
    }
    val bigMap = remember(bigCategories) { bigCategories.associateBy { it.id } }
    var activeBigId by remember { mutableLongStateOf(0L) }
    LaunchedEffect(filteredBigs) {
        if (filteredBigs.isEmpty()) {
            activeBigId = 0L
        } else if (filteredBigs.none { it.id == activeBigId }) {
            activeBigId = filteredBigs.first().id
        }
    }
    val activeSmalls = remember(allTypedSmalls, activeBigId, showBigPane) {
        if (!showBigPane) allTypedSmalls
        else allTypedSmalls.filter { it.bigTypeId == activeBigId }
    }
    val searchSmalls = remember(allTypedSmalls, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else allTypedSmalls.filter { it.name.contains(searchQuery.trim(), ignoreCase = true) }
    }
    val activeBig = filteredBigs.firstOrNull { it.id == activeBigId }

    var batchMode by remember { mutableStateOf(false) }
    var selectedSmallIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showCopyBookSheet by remember { mutableStateOf(false) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }

    var migrateSource by remember { mutableStateOf<CategorySmallEntity?>(null) }
    var migrateTarget by remember { mutableStateOf<CategorySmallEntity?>(null) }
    var migrateDeleteSource by remember { mutableStateOf(false) }

    var actionBig by remember { mutableStateOf<CategoryBigEntity?>(null) }
    var showBigActionSheet by remember { mutableStateOf(false) }
    var actionSmall by remember { mutableStateOf<CategorySmallEntity?>(null) }
    var showSmallActionSheet by remember { mutableStateOf(false) }
    var deleteSmallTarget by remember { mutableStateOf<CategorySmallEntity?>(null) }
    var showDeleteSmallDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    var showBigEditor by remember { mutableStateOf(false) }
    var editingBig by remember { mutableStateOf<CategoryBigEntity?>(null) }
    var showSmallEditor by remember { mutableStateOf(false) }
    var editingSmall by remember { mutableStateOf<CategorySmallEntity?>(null) }
    val nameState = rememberTextFieldState()
    var pickedTint by remember { mutableIntStateOf(0) }
    var pickedParentBigId by remember { mutableLongStateOf(0L) }
    var syncTint by remember { mutableStateOf(false) }
    var pickedDefaultAccountId by remember { mutableLongStateOf(0L) }
    var isCommonlyPinned by remember { mutableStateOf(false) }
    var showAccountLinkDialog by remember { mutableStateOf(false) }
    var showDeleteBigConfirm by remember { mutableStateOf(false) }
    var showCommonSort by remember { mutableStateOf(false) }

    val customIconCropper = rememberSquareImageCropPicker(outputSizePx = 144) { uri: Uri ->
        scope.launch {
            val saved = saveCustomSquareImage(
                context = context,
                uri = uri,
                dirName = "category_icons",
                prefix = "cat",
                outputSizePx = 128,
            )
            if (saved != null) pickedIcon = saved
        }
    }

    val linkedAccountIds = remember(categoryDefaultsJson) {
        CategoryDefaultsRules.parseAccountIds(categoryDefaultsJson)
    }
    val selectableAccounts = remember(accounts, bookId) {
        AccountLinkRules.filterForBook(accounts.filter { it.isDeleted == 0 }, bookId)
    }
    val accountById = remember(accounts) { accounts.filter { it.isDeleted == 0 }.associateBy { it.id } }
    val canCopyToOtherBook = remember(books, bookId) {
        books.any { it.isDeleted == 0 && it.id != bookId }
    }

    fun isSmallLocked(sm: CategorySmallEntity?): Boolean {
        if (sm == null) return onlyIcon
        return onlyIcon || sm.isSystem != 0 || (sm.detailType == 2 && sm.name in LOCKED_TRANSFER_NAMES)
    }

    val typeTitle = when (detailType) {
        0 -> tr("category.manage.title_expense")
        1 -> tr("category.manage.title_income")
        2 -> tr("category.manage.title_transfer")
        3 -> tr("category.manage.title_borrow")
        else -> tr("category.manage.title_system")
    }

    fun openBigEditor(big: CategoryBigEntity?) {
        editingBig = big
        nameState.setTextAndPlaceCursorAtEnd(big?.name.orEmpty())
        pickedTint = (big?.tint ?: 0).coerceIn(0, 14)
        pickedIcon = big?.icon
        syncTint = false
        showBigEditor = true
    }

    fun openSmallEditor(small: CategorySmallEntity?) {
        editingSmall = small
        nameState.setTextAndPlaceCursorAtEnd(small?.name.orEmpty())
        pickedTint = (small?.tint ?: activeBig?.tint ?: 0).coerceIn(0, 14)
        pickedIcon = small?.icon
        pickedParentBigId = small?.bigTypeId ?: activeBigId.takeIf { it > 0L } ?: filteredBigs.firstOrNull()?.id ?: 0L
        pickedDefaultAccountId = small?.id?.let { linkedAccountIds[it] } ?: 0L
        isCommonlyPinned = (small?.commonlyOrder ?: 0L) > 0L
        showSmallEditor = true
    }

    fun handleSmallTap(sm: CategorySmallEntity) {
        if (migrateSource != null) {
            if (sm.id == migrateSource!!.id) return
            migrateTarget = sm
            return
        }
        if (batchMode) {
            if (isSmallLocked(sm)) return
            selectedSmallIds = if (sm.id in selectedSmallIds) selectedSmallIds - sm.id else selectedSmallIds + sm.id
            return
        }
        if (onlyIcon) {
            openSmallEditor(sm)
        } else {
            actionSmall = sm
            showSmallActionSheet = true
        }
    }

    AppBackHandler(enabled = batchMode || migrateSource != null || showSearch) {
        when {
            migrateSource != null -> migrateSource = null
            batchMode -> {
                batchMode = false
                selectedSmallIds = emptySet()
            }
            showSearch -> {
                showSearch = false
                searchQuery = ""
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = typeTitle,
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
                        val scopeList = (if (searchQuery.isNotBlank()) searchSmalls else activeSmalls)
                            .filterNot { isSmallLocked(it) }
                        val allSel = scopeList.isNotEmpty() && scopeList.all { it.id in selectedSmallIds }
                        TopBarIconButton(
                            onClick = {
                                selectedSmallIds = if (allSel) selectedSmallIds - scopeList.map { it.id }.toSet()
                                else selectedSmallIds + scopeList.map { it.id }
                            },
                            icon = iconSelectAll,
                            contentDescription = tr("detail.member.select_all"),
                            tint = if (allSel) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                        )
                    } else {
                        if (!onlyIcon && detailType in 0..1) {
                            TopBarIconButton(
                                onClick = { showCommonSort = true },
                                icon = iconSort,
                                contentDescription = tr("category.manage.common_sort_title"),
                            )
                            TopBarIconButton(
                                onClick = { showResetConfirm = true },
                                icon = iconRefresh,
                                contentDescription = tr("category.manage.reset_default"),
                            )
                        }
                        TopBarIconButton(
                            onClick = {
                                showSearch = !showSearch
                                if (!showSearch) searchQuery = ""
                            },
                            icon = iconSearch,
                            contentDescription = tr("common.search"),
                        )
                    }
                },
            )
        },
        bottomBar = {
            if (batchMode) {
                Box(modifier = Modifier.padding(bottom = navBarBottomPadding())) {
                    MasterBatchActionBar(
                        selectedCount = selectedSmallIds.size,
                        canCopyToBook = canCopyToOtherBook,
                        onCopyToBook = { showCopyBookSheet = true },
                        onDelete = { showBatchDeleteConfirm = true },
                        onExit = {
                            batchMode = false
                            selectedSmallIds = emptySet()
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
        val listBottomPad = (if (batchMode) 112.dp else 16.dp) + if (imeVisible()) 0.dp else navBottom
        val listTopPad = if (hasTopBanner) 12.dp else topPad + 12.dp
        Box(
            modifier = Modifier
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
                        if (showBigPane && searchQuery.isBlank()) {
                            // Left 108dp big category rail with drag-reorder & tap active actions
                            LazyColumn(
                                overscrollEffect = null,
                                modifier = Modifier
                                    .width(108.dp)
                                    .fillMaxHeight()
                                    .padding(top = listTopPad)
                                    .squircleSurface(MiuixTheme.colorScheme.surfaceContainerHigh, 14.dp)
                                    .squircleClip(14.dp)
                                    .overScrollVertical(),
                                contentPadding = PaddingValues(bottom = listBottomPad),
                            ) {
                                if (!onlyIcon && !batchMode && migrateSource == null && filteredBigs.isNotEmpty()) {
                                    item(key = "big_drag_list") {
                                        DragReorderCard(
                                            items = filteredBigs,
                                            itemKey = { it.id },
                                            wrapInCard = false,
                                            onReorder = { ordered ->
                                                scope.launch { masterRepo.reorderBigCategories(ordered.map { it.id }) }
                                            },
                                        ) { big, _ ->
                                            val active = big.id == activeBigId
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(if (active) MiuixTheme.colorScheme.tertiaryContainer else Color.Transparent)
                                                    .clickable {
                                                        if (active) {
                                                            actionBig = big
                                                            showBigActionSheet = true
                                                        } else {
                                                            activeBigId = big.id
                                                        }
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                            ) {
                                                Text(
                                                    text = big.name,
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
                                    items(filteredBigs, key = { it.id }) { big ->
                                        val active = big.id == activeBigId
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(if (active) MiuixTheme.colorScheme.tertiaryContainer else Color.Transparent)
                                                .clickable { activeBigId = big.id }
                                                .padding(horizontal = 12.dp, vertical = 14.dp),
                                        ) {
                                            Text(
                                                text = big.name,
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
                                if (!onlyIcon && !batchMode && migrateSource == null) {
                                    item(key = "add_big") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { openBigEditor(null) }
                                                .padding(horizontal = 10.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(iconAdd, null, modifier = Modifier.size(16.dp), tint = MiuixTheme.colorScheme.primary)
                                            Text(
                                                text = tr("category.manage.add_big"),
                                                style = MiuixTheme.textStyles.footnote1,
                                                color = MiuixTheme.colorScheme.primary,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Right small categories list
                        LazyColumn(
                            state = scrollController.listState,
                            overscrollEffect = null,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                                .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                            contentPadding = PaddingValues(top = listTopPad, bottom = listBottomPad),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val listToDisplay = if (searchQuery.isNotBlank()) searchSmalls else activeSmalls
                            if (listToDisplay.isEmpty()) {
                                item(key = "empty") {
                                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(16.dp)) {
                                        Text(tr("picker.empty"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                    }
                                }
                            } else if (!onlyIcon && !batchMode && migrateSource == null && searchQuery.isBlank()) {
                                item(key = "small_list") {
                                    DragReorderCard(
                                        items = listToDisplay,
                                        itemKey = { it.id },
                                        onReorder = { ordered ->
                                            scope.launch { masterRepo.reorderSmallCategories(ordered.map { it.id }) }
                                        },
                                    ) { sm, _ ->
                                        val linkedAccName = linkedAccountIds[sm.id]?.let { accountById[it]?.name }
                                        val rowSummary = listOfNotNull(
                                            if (sm.commonlyOrder > 0L) tr("category.manage.common_tag") else null,
                                            linkedAccName?.let { tr("category.manage.default_account_tag", it) },
                                        ).joinToString(" · ").ifEmpty { null }
                                        BasicComponent(
                                            title = sm.name,
                                            summary = rowSummary,
                                            startAction = {
                                                CategoryIconBadge(
                                                    icon = sm.icon,
                                                    name = sm.name,
                                                    bigName = bigMap[sm.bigTypeId]?.name,
                                                    detailType = sm.detailType,
                                                    tint = sm.tint,
                                                )
                                            },
                                            endActions = {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                ) {
                                                    if (detailType in 0..1) {
                                                        val starred = sm.commonlyOrder > 0L
                                                        IconButton(
                                                            onClick = {
                                                                val nextOrder = if (starred) 0L else System.currentTimeMillis()
                                                                scope.launch {
                                                                    masterRepo.saveSmallCategory(sm.copy(commonlyOrder = nextOrder))
                                                                }
                                                            },
                                                            modifier = Modifier.size(32.dp),
                                                        ) {
                                                            Text(
                                                                text = if (starred) "★" else "☆",
                                                                style = MiuixTheme.textStyles.body1,
                                                                color = if (starred) SettingsAccents.Orange else MiuixTheme.colorScheme.onSurfaceVariantActions,
                                                            )
                                                        }
                                                    }
                                                    Icon(iconDragHandle, null, tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                                }
                                            },
                                            onClick = { handleSmallTap(sm) },
                                        )
                                    }
                                }
                            } else {
                                item(key = "small_flat_list") {
                                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                        listToDisplay.forEach { sm ->
                                            val isSrc = migrateSource?.id == sm.id
                                            val checked = sm.id in selectedSmallIds
                                            val linkedAccName = linkedAccountIds[sm.id]?.let { accountById[it]?.name }
                                            val summaryParts = listOfNotNull(
                                                if (searchQuery.isNotBlank() && showBigPane) bigMap[sm.bigTypeId]?.name else null,
                                                linkedAccName?.let { tr("category.manage.default_account_tag", it) },
                                            )
                                            BasicComponent(
                                                title = sm.name,
                                                summary = summaryParts.joinToString(" · ").ifEmpty { null },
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
                                                                enabled = !isSmallLocked(sm),
                                                            )
                                                        }
                                                        CategoryIconBadge(
                                                            icon = sm.icon,
                                                            name = sm.name,
                                                            bigName = bigMap[sm.bigTypeId]?.name,
                                                            detailType = sm.detailType,
                                                            tint = sm.tint,
                                                        )
                                                    }
                                                },
                                                onClick = { handleSmallTap(sm) },
                                            )
                                        }
                                    }
                                }
                            }
                            if (!onlyIcon && !batchMode && migrateSource == null && searchQuery.isBlank()) {
                                item(key = "add_small") {
                                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                        BasicComponent(
                                            title = tr("category.manage.add_small"),
                                            startAction = {
                                                Icon(iconAdd, null, tint = MiuixTheme.colorScheme.primary)
                                            },
                                            onClick = {
                                                val targetBig = if (showBigPane) activeBigId else (filteredBigs.firstOrNull()?.id ?: 0L)
                                                if (showBigPane && targetBig <= 0L) {
                                                    onShowNotice(tr("category.manage.select_big_first"))
                                                } else {
                                                    openSmallEditor(null)
                                                }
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

    // Big category action sheet
    AppBottomSheet(
        show = showBigActionSheet,
        title = actionBig?.name ?: typeTitle,
        onDismissRequest = { showBigActionSheet = false },
    ) { p ->
        val big = actionBig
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
                        showBigActionSheet = false
                        if (big != null) onViewDetails(big.name, big.id, 0L)
                    },
                )
                BasicComponent(
                    title = tr("common.edit"),
                    startAction = { Icon(iconEdit, null, tint = MiuixTheme.colorScheme.onSurface) },
                    onClick = {
                        showBigActionSheet = false
                        if (big != null) openBigEditor(big)
                    },
                )
                if (big != null && big.isSystem == 0) {
                    BasicComponent(
                        title = tr("common.delete"),
                        startAction = { Icon(iconDelete, null, tint = MiuixTheme.colorScheme.error) },
                        onClick = {
                            showBigActionSheet = false
                            editingBig = big
                            showDeleteBigConfirm = true
                        },
                    )
                }
            }
        }
    }

    // Small category action sheet
    AppBottomSheet(
        show = showSmallActionSheet,
        title = actionSmall?.name ?: typeTitle,
        onDismissRequest = { showSmallActionSheet = false },
    ) { p ->
        val sm = actionSmall
        val locked = isSmallLocked(sm)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                if (!locked) {
                    BasicComponent(
                        title = tr("master.action.batch"),
                        startAction = { Icon(iconSelectAll, null, tint = MiuixTheme.colorScheme.onSurface) },
                        onClick = {
                            showSmallActionSheet = false
                            if (sm != null) {
                                batchMode = true
                                selectedSmallIds = setOf(sm.id)
                            }
                        },
                    )
                }
                BasicComponent(
                    title = tr("master.action.view_details"),
                    startAction = { Icon(iconListView, null, tint = MiuixTheme.colorScheme.onSurface) },
                    onClick = {
                        showSmallActionSheet = false
                        if (sm != null) onViewDetails(sm.name, 0L, sm.id)
                    },
                )
                if (allTypedSmalls.size >= 2) {
                    BasicComponent(
                        title = tr("master.action.migrate_details"),
                        startAction = { Icon(iconMoveBook, null, tint = MiuixTheme.colorScheme.onSurface) },
                        onClick = {
                            showSmallActionSheet = false
                            if (sm != null) {
                                migrateSource = sm
                                migrateDeleteSource = false
                            }
                        },
                    )
                }
                BasicComponent(
                    title = tr("common.edit"),
                    startAction = { Icon(iconEdit, null, tint = MiuixTheme.colorScheme.onSurface) },
                    onClick = {
                        showSmallActionSheet = false
                        if (sm != null) openSmallEditor(sm)
                    },
                )
                if (!locked && sm != null) {
                    BasicComponent(
                        title = tr("common.delete"),
                        startAction = { Icon(iconDelete, null, tint = MiuixTheme.colorScheme.error) },
                        onClick = {
                            showSmallActionSheet = false
                            deleteSmallTarget = sm
                            showDeleteSmallDialog = true
                        },
                    )
                }
            }
        }
    }

    // Big category editor
    AppBottomSheet(
        show = showBigEditor,
        title = tr(if (editingBig == null) "category.manage.new_big" else "category.manage.edit_big"),
        onDismissRequest = { showBigEditor = false },
    ) { innerPadding ->
        val isSys = (editingBig?.isSystem ?: 0) != 0 || onlyIcon
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.74f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(start = 16.dp, end = 16.dp, top = innerPadding.calculateTopPadding() + 8.dp, bottom = innerPadding.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isSys) {
                Text(tr("category.manage.system_readonly"), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
            SheetTextField(
                state = nameState,
                label = tr("category.manage.name"),
                useLabelAsPlaceholder = true,
                enabled = !isSys,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            SheetCard(insideMargin = PaddingValues(0.dp)) {
                BasicComponent(
                    title = tr("category.manage.pick_custom_icon"),
                    startAction = {
                        CategoryIconBadge(
                            icon = pickedIcon,
                            name = nameState.text.toString(),
                            bigName = null,
                            detailType = detailType,
                            tint = pickedTint,
                            sizeDp = 30,
                            iconSizeDp = 16,
                            cornerDp = 8,
                        )
                    },
                    onClick = { customIconCropper.launch("image/*") },
                )
                if (MemberAvatarRegistry.isCustomImage(pickedIcon)) {
                    BasicComponent(
                        title = tr("category.manage.clear_custom_icon"),
                        onClick = { pickedIcon = null },
                    )
                }
            }
            Text(tr("category.manage.icon"), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            CategoryIconGrid(selectedIcon = pickedIcon, onSelect = { pickedIcon = it })
            Text(tr("category.manage.color"), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            ColorSwatchRow(selectedTint = pickedTint, detailType = detailType, onSelect = { pickedTint = it })
            if (editingBig != null) {
                SheetCard(insideMargin = PaddingValues(0.dp)) {
                    SwitchPreference(title = tr("category.manage.sync_tint"), checked = syncTint, onCheckedChange = { syncTint = it })
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (editingBig != null && !isSys) {
                    TextButton(
                        text = tr("common.delete"),
                        onClick = { showDeleteBigConfirm = true },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error),
                    )
                }
                Button(
                    onClick = {
                        val name = nameState.text.toString().trim()
                        val currentBig = editingBig
                        if (name.isEmpty() && (!isSys || currentBig == null)) return@Button
                        val entity = (currentBig ?: CategoryBigEntity(bookId = bookId, name = name, detailType = detailType))
                            .copy(name = if (isSys && currentBig != null) currentBig.name else name, tint = pickedTint, icon = pickedIcon)
                        scope.launch {
                            val savedId = masterRepo.saveBigCategory(entity, syncChildrenTint = syncTint)
                            if (editingBig == null && savedId > 0L) activeBigId = savedId
                            showBigEditor = false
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

    // Small category editor
    AppBottomSheet(
        show = showSmallEditor,
        title = tr(if (editingSmall == null) "category.manage.new_small" else "category.manage.edit_small"),
        onDismissRequest = { showSmallEditor = false },
    ) { innerPadding ->
        val isSys = isSmallLocked(editingSmall)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.76f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(start = 16.dp, end = 16.dp, top = innerPadding.calculateTopPadding() + 8.dp, bottom = innerPadding.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isSys) {
                Text(tr("category.manage.system_readonly"), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
            SheetTextField(
                state = nameState,
                label = tr("category.manage.name"),
                useLabelAsPlaceholder = true,
                enabled = !isSys,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            if (showBigPane && filteredBigs.size > 1 && !isSys) {
                SheetCard(insideMargin = PaddingValues(0.dp)) {
                    val parentIdx = filteredBigs.indexOfFirst { it.id == pickedParentBigId }.coerceAtLeast(0)
                    AppDropdownPreference(
                        title = tr("category.manage.parent_big"),
                        items = filteredBigs.map { it.name },
                        selectedIndex = parentIdx,
                        onSelectedIndexChange = { idx ->
                            filteredBigs.getOrNull(idx)?.let { pickedParentBigId = it.id }
                        },
                    )
                }
            }
            SheetCard(insideMargin = PaddingValues(0.dp)) {
                BasicComponent(
                    title = tr("category.manage.pick_custom_icon"),
                    startAction = {
                        CategoryIconBadge(
                            icon = pickedIcon,
                            name = nameState.text.toString(),
                            bigName = bigMap[pickedParentBigId]?.name,
                            detailType = detailType,
                            tint = pickedTint,
                            sizeDp = 30,
                            iconSizeDp = 16,
                            cornerDp = 8,
                        )
                    },
                    onClick = { customIconCropper.launch("image/*") },
                )
                if (MemberAvatarRegistry.isCustomImage(pickedIcon)) {
                    BasicComponent(
                        title = tr("category.manage.clear_custom_icon"),
                        onClick = { pickedIcon = null },
                    )
                }
            }
            Text(tr("category.manage.icon"), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            CategoryIconGrid(selectedIcon = pickedIcon, onSelect = { pickedIcon = it })
            Text(tr("category.manage.color"), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            ColorSwatchRow(selectedTint = pickedTint, detailType = detailType, onSelect = { pickedTint = it })
            if (detailType in 0..3) {
                SheetCard(insideMargin = PaddingValues(0.dp)) {
                    if (detailType in 0..1) {
                        SwitchPreference(
                            title = tr("category.manage.star_common"),
                            summary = tr("category.manage.star_common_summary"),
                            checked = isCommonlyPinned,
                            onCheckedChange = { isCommonlyPinned = it },
                        )
                    }
                    if (selectableAccounts.isNotEmpty()) {
                        val linkedName = accountById[pickedDefaultAccountId]?.name ?: tr("category.manage.default_account_none")
                        ArrowPreference(
                            title = tr("category.manage.default_account"),
                            summary = tr("category.manage.default_account_sub"),
                            endActions = {
                                Text(
                                    text = linkedName,
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            },
                            onClick = { showAccountLinkDialog = true },
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val cur = editingSmall
                if (cur != null && !isSys) {
                    TextButton(
                        text = tr("common.delete"),
                        onClick = {
                            showSmallEditor = false
                            deleteSmallTarget = cur
                            showDeleteSmallDialog = true
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error),
                    )
                }
                Button(
                    onClick = {
                        val name = nameState.text.toString().trim()
                        val currentSmall = editingSmall
                        if (name.isEmpty() && (!isSys || currentSmall == null)) return@Button
                        val nextCommonly = if (isCommonlyPinned) {
                            currentSmall?.commonlyOrder?.takeIf { it > 0L } ?: System.currentTimeMillis()
                        } else {
                            0L
                        }
                        val targetBigId = pickedParentBigId.takeIf { it > 0L }
                            ?: activeBigId.takeIf { it > 0L }
                            ?: filteredBigs.firstOrNull()?.id
                            ?: 0L
                        val parentChanged = currentSmall != null && !isSys && showBigPane && currentSmall.bigTypeId != targetBigId && targetBigId > 0L
                        val entity = (currentSmall ?: CategorySmallEntity(bookId = bookId, bigTypeId = targetBigId, name = name, detailType = detailType))
                            .copy(
                                bigTypeId = if (currentSmall == null) targetBigId else currentSmall.bigTypeId,
                                name = if (isSys && currentSmall != null) currentSmall.name else name,
                                tint = pickedTint,
                                icon = pickedIcon,
                                commonlyOrder = nextCommonly,
                            )
                        scope.launch {
                            val savedId = masterRepo.saveSmallCategory(entity)
                            if (parentChanged) {
                                masterRepo.moveSmallCategoryToBig(savedId, targetBigId)
                                activeBigId = targetBigId
                            }
                            if (detailType in 0..3 && savedId > 0L) {
                                masterRepo.saveCategoryDefaultAccount(savedId, pickedDefaultAccountId)
                            }
                            showSmallEditor = false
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

    AppBottomSheet(
        show = showCommonSort,
        title = tr("category.manage.common_sort_title"),
        onDismissRequest = { showCommonSort = false },
    ) { innerPadding ->
        val commonSmalls = allTypedSmalls
            .filter { it.commonlyOrder > 0L }
            .sortedBy { it.commonlyOrder }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.7f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (commonSmalls.isEmpty()) {
                Text(
                    text = tr("category.manage.common_sort_empty"),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                Text(
                    text = tr("category.manage.common_sort_summary", commonSmalls.size),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                DragReorderCard(
                    items = commonSmalls,
                    itemKey = { it.id },
                    onReorder = { ordered ->
                        scope.launch {
                            masterRepo.reorderCommonSmallCategories(ordered.map { it.id })
                        }
                    },
                ) { sm, _ ->
                    BasicComponent(
                        title = sm.name,
                        summary = bigMap[sm.bigTypeId]?.name,
                        startAction = {
                            CategoryIconBadge(
                                icon = sm.icon,
                                name = sm.name,
                                bigName = bigMap[sm.bigTypeId]?.name,
                                detailType = sm.detailType,
                                tint = sm.tint,
                            )
                        },
                        endActions = {
                            Icon(iconDragHandle, null, tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
                        },
                        onClick = {},
                    )
                }
            }
        }
    }

    AppDialog(
        show = showAccountLinkDialog,
        title = tr("category.manage.default_account"),
        summary = tr("category.manage.default_account_sub"),
        onDismissRequest = { showAccountLinkDialog = false },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.50f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth()) {
                BasicComponent(
                    title = tr("category.manage.default_account_none"),
                    endActions = {
                        if (pickedDefaultAccountId == 0L) {
                            Icon(iconOk, contentDescription = null, tint = MiuixTheme.colorScheme.primary)
                        }
                    },
                    onClick = {
                        pickedDefaultAccountId = 0L
                        showAccountLinkDialog = false
                    },
                )
                selectableAccounts.forEach { acc ->
                    BasicComponent(
                        title = acc.name,
                        summary = acc.remark?.takeIf { it.isNotBlank() },
                        startAction = { AccountIconBadge(account = acc, sizeDp = 28, cornerDp = 8) },
                        endActions = {
                            if (pickedDefaultAccountId == acc.id) {
                                Icon(iconOk, contentDescription = null, tint = MiuixTheme.colorScheme.primary)
                            }
                        },
                        onClick = {
                            pickedDefaultAccountId = acc.id
                            showAccountLinkDialog = false
                        },
                    )
                }
            }
        }
    }

    AppConfirmDialog(
        show = showDeleteBigConfirm,
        title = tr("common.delete"),
        summary = tr("category.manage.delete_big_confirm"),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            showDeleteBigConfirm = false
            val id = editingBig?.id ?: return@AppConfirmDialog
            scope.launch {
                masterRepo.softDeleteBigCategory(id)
                showBigEditor = false
                onShowNotice(tr("common.deleted"))
            }
        },
        onDismissRequest = { showDeleteBigConfirm = false },
    )

    AppDialog(
        show = showDeleteSmallDialog,
        title = tr("common.delete"),
        summary = tr("master.delete.confirm_summary", deleteSmallTarget?.name.orEmpty()),
        onDismissRequest = { showDeleteSmallDialog = false },
    ) {
        val target = deleteSmallTarget
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (allTypedSmalls.size >= 2 && target != null) {
                DialogTextButton(
                    text = tr("master.delete.migrate_first"),
                    onClick = {
                        showDeleteSmallDialog = false
                        migrateSource = target
                        migrateDeleteSource = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            DialogActionRow(
                onDismiss = { showDeleteSmallDialog = false },
                onConfirm = {
                    showDeleteSmallDialog = false
                    if (target != null) {
                        scope.launch {
                            masterRepo.softDeleteSmallCategory(target.id)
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
        canDeleteSource = !isSmallLocked(migrateSource),
        onDeleteSourceChange = { migrateDeleteSource = it },
        onConfirm = {
            val from = migrateSource
            val to = migrateTarget
            val del = migrateDeleteSource
            migrateTarget = null
            migrateSource = null
            if (from != null && to != null) {
                scope.launch {
                    masterRepo.migrateSmallCategoryDetails(from.id, to.id, del)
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
            val ids = selectedSmallIds.toList()
            scope.launch {
                val count = masterRepo.copySmallCategoriesToBook(ids, targetBook.id)
                batchMode = false
                selectedSmallIds = emptySet()
                onShowNotice(tr("master.batch.copy_done", count, targetBook.name))
            }
        },
        onDismiss = { showCopyBookSheet = false },
    )

    AppConfirmDialog(
        show = showBatchDeleteConfirm,
        title = tr("common.delete"),
        summary = tr("master.batch.delete_confirm", selectedSmallIds.size),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            val ids = selectedSmallIds.toList()
            showBatchDeleteConfirm = false
            scope.launch {
                masterRepo.batchSoftDeleteSmallCategories(ids)
                batchMode = false
                selectedSmallIds = emptySet()
                onShowNotice(tr("common.deleted"))
            }
        },
        onDismissRequest = { showBatchDeleteConfirm = false },
    )

    AppConfirmDialog(
        show = showResetConfirm,
        title = tr("category.manage.reset_default"),
        summary = tr("category.manage.reset_confirm"),
        confirmText = tr("common.confirm"),
        destructive = true,
        onConfirm = {
            showResetConfirm = false
            scope.launch {
                masterRepo.resetDefaultCategoriesForType(bookId, detailType)
                onShowNotice(tr("category.manage.reset_done"))
            }
        },
        onDismissRequest = { showResetConfirm = false },
    )
}

@Composable
internal fun ColorSwatchRow(
    selectedTint: Int,
    detailType: Int = 0,
    onSelect: (Int) -> Unit,
) {
    val indices = remember { (0..14).toList() }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        indices.chunked(8).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { idx ->
                    val pair = CategoryTintPalette.resolve(idx, detailType)
                    val sel = selectedTint.coerceIn(0, 14) == idx
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(pair.background)
                            .then(
                                if (sel) Modifier.border(2.5.dp, MiuixTheme.colorScheme.onSurface, CircleShape)
                                else Modifier.border(1.dp, pair.foreground.copy(alpha = 0.45f), CircleShape),
                            )
                            .clickable { onSelect(idx) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(pair.foreground),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CategoryIconGrid(selectedIcon: String?, onSelect: (String) -> Unit) {
    val resolvedSelected = remember(selectedIcon) {
        if (selectedIcon.isNullOrBlank() || MemberAvatarRegistry.isCustomImage(selectedIcon)) null
        else CategoryIcons.resolve(selectedIcon)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .sheetMaxHeight(0.30f, minHeight = 140.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CategoryIcons.pickerChoices.chunked(6).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { (id, icon) ->
                    val selected = selectedIcon == id || (resolvedSelected != null && icon === resolvedSelected)
                    val tint = if (selected) {
                        MiuixTheme.colorScheme.onTertiaryContainer
                    } else {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .size(44.dp)
                            .squircleSurface(
                                color = if (selected) MiuixTheme.colorScheme.tertiaryContainer
                                else MiuixTheme.colorScheme.surfaceContainerHigh,
                                cornerRadius = 12.dp,
                            )
                            .clickable { onSelect(id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                            tint = tint,
                        )
                    }
                }
                repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
