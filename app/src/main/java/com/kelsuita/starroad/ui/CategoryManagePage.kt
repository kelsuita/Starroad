package com.kelsuita.starroad.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.AccountEntity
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
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SearchBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
internal fun CategoryManagePage(
    detailType: Int,
    bookId: Long,
    bigCategories: List<CategoryBigEntity>,
    smallCategories: List<CategorySmallEntity>,
    accounts: List<AccountEntity> = emptyList(),
    categoryDefaultsJson: String? = null,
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
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var pickedIcon by remember { mutableStateOf<String?>(null) }

    val onlyIcon = detailType == 3 || detailType == 4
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
        if (filteredBigs.isNotEmpty() && filteredBigs.none { it.id == activeBigId }) {
            activeBigId = filteredBigs.first().id
        }
    }
    val activeSmalls = remember(smallCategories, activeBigId, detailType) {
        if (detailType == 4 && activeBigId == 0L) {
            smallCategories.filter { it.isDeleted == 0 && it.isSystem != 0 }
        } else {
            smallCategories.filter { it.isDeleted == 0 && it.bigTypeId == activeBigId }
        }
    }
    val searchSmalls = remember(allTypedSmalls, searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else allTypedSmalls.filter { it.name.contains(searchQuery.trim(), ignoreCase = true) }
    }
    val activeBig = filteredBigs.firstOrNull { it.id == activeBigId }

    var showBigEditor by remember { mutableStateOf(false) }
    var editingBig by remember { mutableStateOf<CategoryBigEntity?>(null) }
    var showSmallEditor by remember { mutableStateOf(false) }
    var editingSmall by remember { mutableStateOf<CategorySmallEntity?>(null) }
    val nameState = rememberTextFieldState()
    var pickedTint by remember { mutableIntStateOf(1) }
    var syncTint by remember { mutableStateOf(false) }
    var pickedDefaultAccountId by remember { mutableLongStateOf(0L) }
    var isCommonlyPinned by remember { mutableStateOf(false) }
    var showAccountLinkDialog by remember { mutableStateOf(false) }
    var showDeleteBigConfirm by remember { mutableStateOf(false) }
    var showDeleteSmallConfirm by remember { mutableStateOf(false) }
    var showCommonSort by remember { mutableStateOf(false) }

    val linkedAccountIds = remember(categoryDefaultsJson) {
        CategoryDefaultsRules.parseAccountIds(categoryDefaultsJson)
    }
    val selectableAccounts = remember(accounts, bookId) {
        AccountLinkRules.filterForBook(accounts.filter { it.isDeleted == 0 }, bookId)
    }
    val accountById = remember(accounts) { accounts.filter { it.isDeleted == 0 }.associateBy { it.id } }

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
        pickedTint = big?.tint ?: 1
        pickedIcon = big?.icon
        syncTint = false
        showBigEditor = true
    }

    fun openSmallEditor(small: CategorySmallEntity?) {
        editingSmall = small
        nameState.setTextAndPlaceCursorAtEnd(small?.name.orEmpty())
        pickedTint = small?.tint ?: activeBig?.tint ?: 1
        pickedIcon = small?.icon
        pickedDefaultAccountId = small?.id?.let { linkedAccountIds[it] } ?: 0L
        isCommonlyPinned = (small?.commonlyOrder ?: 0L) > 0L
        showSmallEditor = true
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
                    if (!onlyIcon && detailType in 0..3) {
                        TopBarIconButton(
                            onClick = { showCommonSort = true },
                            icon = iconSort,
                            contentDescription = tr("category.manage.common_sort_title"),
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
                },
            )
        },
    ) { innerPadding ->
        AppBackHandler(enabled = showSearch) {
            showSearch = false
            searchQuery = ""
        }
        val navBottom = navBarBottomPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .padding(top = innerPadding.calculateTopPadding())
                .imePadding(),
        ) {
            CenteredContentBox {
                Column(modifier = Modifier.fillMaxSize()) {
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
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp + navBottom),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (searchQuery.isBlank()) {
                            // Left 108dp big category rail
                            LazyColumn(
                                modifier = Modifier
                                    .width(108.dp)
                                    .fillMaxHeight()
                                    .squircleSurface(MiuixTheme.colorScheme.surfaceContainerHigh, 14.dp)
                                    .squircleClip(14.dp),
                            ) {
                                items(filteredBigs, key = { it.id }) { big ->
                                    val active = big.id == activeBigId
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (active) MiuixTheme.colorScheme.tertiaryContainer else Color.Transparent)
                                            .clickable {
                                                if (active) {
                                                    openBigEditor(big)
                                                } else {
                                                    activeBigId = big.id
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 14.dp),
                                    ) {
                                        Text(
                                            text = big.name,
                                            style = MiuixTheme.textStyles.body2.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal),
                                            color = if (active) MiuixTheme.colorScheme.onTertiaryContainer else MiuixTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (!onlyIcon) {
                                    item(key = "add_big") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { openBigEditor(null) }
                                                .padding(horizontal = 10.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = iconAdd,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = MiuixTheme.colorScheme.primary,
                                            )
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
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                                .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                        ) {
                            if (searchQuery.isNotBlank()) {
                                if (searchSmalls.isEmpty()) {
                                    item(key = "search_empty") {
                                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                            Text(tr("picker.empty"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                        }
                                    }
                                } else {
                                    items(searchSmalls, key = { it.id }) { sm ->
                                        val linkedAccName = linkedAccountIds[sm.id]?.let { accountById[it]?.name }
                                        val summaryParts = listOfNotNull(
                                            bigMap[sm.bigTypeId]?.name,
                                            linkedAccName?.let { tr("category.manage.default_account_tag", it) },
                                        )
                                        BasicComponent(
                                            title = sm.name,
                                            summary = summaryParts.joinToString(" · ").ifEmpty { null },
                                            startAction = {
                                                ColoredSymbolBadge(
                                                    icon = CategoryIcons.resolve(sm.icon, sm.name, bigMap[sm.bigTypeId]?.name, sm.detailType),
                                                    color = categoryBadgeColor(sm.tint),
                                                    sizeDp = 30,
                                                    iconSizeDp = 16,
                                                    cornerDp = 8,
                                                )
                                            },
                                            onClick = { openSmallEditor(sm) },
                                        )
                                    }
                                }
                            } else {
                                if (activeSmalls.isNotEmpty()) {
                                    item(key = "small_list") {
                                        DragReorderCard(
                                            items = activeSmalls,
                                            itemKey = { it.id },
                                            onReorder = { ordered ->
                                                scope.launch { masterRepo.reorderSmallCategories(ordered.map { it.id }) }
                                            },
                                        ) { sm, _ ->
                                            val linkedAccName = linkedAccountIds[sm.id]?.let { accountById[it]?.name }
                                            val rowSummary = listOfNotNull(
                                                if (sm.commonlyOrder > 0L) "常用" else null,
                                                linkedAccName?.let { tr("category.manage.default_account_tag", it) },
                                            ).joinToString(" · ").ifEmpty { null }
                                            BasicComponent(
                                                title = sm.name,
                                                summary = rowSummary,
                                                startAction = {
                                                    ColoredSymbolBadge(
                                                        icon = CategoryIcons.resolve(sm.icon, sm.name, activeBig?.name, sm.detailType),
                                                        color = categoryBadgeColor(sm.tint),
                                                        sizeDp = 30,
                                                        iconSizeDp = 16,
                                                        cornerDp = 8,
                                                    )
                                                },
                                                endActions = {
                                                    if (!onlyIcon) {
                                                        Icon(iconDragHandle, null, tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                                    }
                                                },
                                                onClick = { openSmallEditor(sm) },
                                            )
                                        }
                                    }
                                } else {
                                    item(key = "empty") {
                                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                            Text(tr("picker.empty"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                        }
                                    }
                                }
                                if (!onlyIcon) {
                                    item(key = "add_small") {
                                        BasicComponent(
                                            title = tr("category.manage.add_small"),
                                            startAction = {
                                                Icon(
                                                    imageVector = iconAdd,
                                                    contentDescription = null,
                                                    tint = MiuixTheme.colorScheme.primary,
                                                )
                                            },
                                            onClick = {
                                                if (activeBigId <= 0L) {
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


    // Big category editor
    AppBottomSheet(
        show = showBigEditor,
        title = tr(if (editingBig == null) "category.manage.new_big" else "category.manage.edit_big"),
        onDismissRequest = { showBigEditor = false },
    ) { innerPadding ->
        val isSys = (editingBig?.isSystem ?: 0) != 0 || onlyIcon
        Column(
            modifier = Modifier.fillMaxWidth().sheetMaxHeight(0.68f).verticalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, top = innerPadding.calculateTopPadding() + 8.dp, bottom = innerPadding.calculateBottomPadding() + 20.dp),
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
            Text(tr("category.manage.icon"), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            CategoryIconGrid(selectedIcon = pickedIcon, onSelect = { pickedIcon = it })
            Text(tr("category.manage.color"), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            ColorSwatchRow(selectedTint = pickedTint, onSelect = { pickedTint = it })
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
        val isSys = (editingSmall?.isSystem ?: 0) != 0 || onlyIcon
        Column(
            modifier = Modifier.fillMaxWidth().sheetMaxHeight(0.68f).verticalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp, top = innerPadding.calculateTopPadding() + 8.dp, bottom = innerPadding.calculateBottomPadding() + 20.dp),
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
            Text(tr("category.manage.icon"), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            CategoryIconGrid(selectedIcon = pickedIcon, onSelect = { pickedIcon = it })
            Text(tr("category.manage.color"), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            ColorSwatchRow(selectedTint = pickedTint, onSelect = { pickedTint = it })
            if (detailType in 0..3) {
                SheetCard(insideMargin = PaddingValues(0.dp)) {
                    SwitchPreference(
                        title = "设为常用分类",
                        summary = "记一笔页面优先置顶显示",
                        checked = isCommonlyPinned,
                        onCheckedChange = { isCommonlyPinned = it },
                    )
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
                if (editingSmall != null && !isSys) {
                    TextButton(
                        text = tr("common.delete"),
                        onClick = { showDeleteSmallConfirm = true },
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
                        val entity = (currentSmall ?: CategorySmallEntity(bookId = bookId, bigTypeId = activeBigId, name = name, detailType = detailType))
                            .copy(
                                name = if (isSys && currentSmall != null) currentSmall.name else name,
                                tint = pickedTint,
                                icon = pickedIcon,
                                commonlyOrder = nextCommonly,
                            )
                        scope.launch {
                            val savedId = masterRepo.saveSmallCategory(entity)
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
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 12.dp,
                    end = 12.dp,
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
                            ColoredSymbolBadge(
                                icon = CategoryIcons.resolve(sm.icon, sm.name, bigMap[sm.bigTypeId]?.name, sm.detailType),
                                color = categoryBadgeColor(sm.tint),
                                sizeDp = 30,
                                iconSizeDp = 16,
                                cornerDp = 8,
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
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState()),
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

    AppConfirmDialog(
        show = showDeleteSmallConfirm,
        title = tr("common.delete"),
        summary = tr("category.manage.delete_small_confirm"),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            showDeleteSmallConfirm = false
            val id = editingSmall?.id ?: return@AppConfirmDialog
            scope.launch {
                masterRepo.softDeleteSmallCategory(id)
                showSmallEditor = false
                onShowNotice(tr("common.deleted"))
            }
        },
        onDismissRequest = { showDeleteSmallConfirm = false },
    )
}

@Composable
internal fun ColorSwatchRow(selectedTint: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        (0..13).chunked(7).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { idx ->
                    val color = categoryBadgeColor(idx)
                    val sel = selectedTint.mod(14) == idx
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
        }
    }
}

@Composable
internal fun CategoryIconGrid(selectedIcon: String?, onSelect: (String) -> Unit) {
    val resolvedSelected = remember(selectedIcon) {
        if (selectedIcon.isNullOrBlank()) null else CategoryIcons.resolve(selectedIcon)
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
