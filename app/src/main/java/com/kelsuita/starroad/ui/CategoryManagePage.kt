package com.kelsuita.starroad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.tr
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun CategoryManagePage(
    detailType: Int,
    bookId: Long,
    bigCategories: List<CategoryBigEntity>,
    smallCategories: List<CategorySmallEntity>,
    masterRepo: MasterDataRepository,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.background
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)

    val filteredBigs = remember(bigCategories, detailType) {
        bigCategories.filter { it.isDeleted == 0 && (if (detailType == 4) it.isSystem != 0 else it.detailType == detailType) }
    }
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

    var showBigEditor by remember { mutableStateOf(false) }
    var editingBig by remember { mutableStateOf<CategoryBigEntity?>(null) }
    var showSmallEditor by remember { mutableStateOf(false) }
    var editingSmall by remember { mutableStateOf<CategorySmallEntity?>(null) }
    val nameState = rememberTextFieldState()
    var pickedTint by remember { mutableIntStateOf(1) }
    var syncTint by remember { mutableStateOf(false) }
    var showDeleteBigConfirm by remember { mutableStateOf(false) }
    var showDeleteSmallConfirm by remember { mutableStateOf(false) }

    val typeTitle = when (detailType) {
        0 -> tr("book_data.expense_types")
        1 -> tr("book_data.income_types")
        2 -> tr("book_data.transfer_types")
        3 -> tr("book_data.borrow_types")
        else -> tr("book_data.system_types")
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = typeTitle,
                expandable = false,
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(iconBack, tr("common.back"), tint = MiuixTheme.colorScheme.onSurface)
                    }
                },
                actions = {
                    if (detailType != 4) {
                        TextButton(
                            text = tr("category.manage.new_big"),
                            onClick = {
                                editingBig = null
                                nameState.setTextAndPlaceCursorAtEnd("")
                                pickedTint = 1
                                syncTint = false
                                showBigEditor = true
                            },
                        )
                        IconButton(
                            onClick = {
                                editingSmall = null
                                nameState.setTextAndPlaceCursorAtEnd("")
                                pickedTint = filteredBigs.firstOrNull { it.id == activeBigId }?.tint ?: 1
                                showSmallEditor = true
                            },
                        ) {
                            Icon(iconAdd, tr("category.manage.new_small"), tint = MiuixTheme.colorScheme.onSurface)
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .padding(top = innerPadding.calculateTopPadding())
                .navigationBarsPadding(),
        ) {
            CenteredContentBox {
                Row(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Left 108dp big category rail
                    LazyColumn(
                        modifier = Modifier
                            .width(108.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                    ) {
                        items(filteredBigs, key = { it.id }) { big ->
                            val active = big.id == activeBigId
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (active) MiuixTheme.colorScheme.primaryContainer else Color.Transparent)
                                    .clickable {
                                        if (active) {
                                            editingBig = big
                                            nameState.setTextAndPlaceCursorAtEnd(big.name)
                                            pickedTint = big.tint
                                            syncTint = false
                                            showBigEditor = true
                                        } else {
                                            activeBigId = big.id
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                            ) {
                                Text(
                                    text = big.name,
                                    style = MiuixTheme.textStyles.body2.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal),
                                    color = if (active) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Right draggable small categories list
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        if (activeSmalls.isNotEmpty()) {
                            item {
                                DragReorderCard(
                                    items = activeSmalls,
                                    itemKey = { it.id },
                                    onReorder = { ordered ->
                                        scope.launch { masterRepo.reorderSmallCategories(ordered.map { it.id }) }
                                    },
                                ) { sm, _ ->
                                    BasicComponent(
                                        title = sm.name,
                                        startAction = {
                                            ColoredSymbolBadge(
                                                icon = iconAccounting,
                                                color = categoryBadgeColor(sm.tint),
                                                sizeDp = 30,
                                                iconSizeDp = 16,
                                                cornerDp = 8,
                                            )
                                        },
                                        endActions = {
                                            Icon(iconDragHandle, null, tint = MiuixTheme.colorScheme.onSurfaceVariantActions)
                                        },
                                        onClick = {
                                            editingSmall = sm
                                            nameState.setTextAndPlaceCursorAtEnd(sm.name)
                                            pickedTint = sm.tint
                                            showSmallEditor = true
                                        },
                                    )
                                }
                            }
                        } else {
                            item {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    Text(tr("picker.empty"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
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
        val isSys = (editingBig?.isSystem ?: 0) != 0
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = innerPadding.calculateTopPadding() + 8.dp, bottom = innerPadding.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isSys) {
                Text(tr("category.manage.system_readonly"), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
            GlassTextField(
                state = nameState,
                label = tr("category.manage.name"),
                useLabelAsPlaceholder = true,
                enabled = !isSys,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            ColorSwatchRow(selectedTint = pickedTint, onSelect = { pickedTint = it })
            if (editingBig != null) {
                GlassCard(insideMargin = PaddingValues(0.dp)) {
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
                        if (name.isEmpty() && !isSys) return@Button
                        val entity = (editingBig ?: CategoryBigEntity(bookId = bookId, name = name, detailType = detailType))
                            .copy(name = if (isSys) editingBig!!.name else name, tint = pickedTint)
                        scope.launch {
                            masterRepo.saveBigCategory(entity, syncChildrenTint = syncTint)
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
        val isSys = (editingSmall?.isSystem ?: 0) != 0
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = innerPadding.calculateTopPadding() + 8.dp, bottom = innerPadding.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isSys) {
                Text(tr("category.manage.system_readonly"), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
            GlassTextField(
                state = nameState,
                label = tr("category.manage.name"),
                useLabelAsPlaceholder = true,
                enabled = !isSys,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            ColorSwatchRow(selectedTint = pickedTint, onSelect = { pickedTint = it })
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
                        if (name.isEmpty() && !isSys) return@Button
                        val entity = (editingSmall ?: CategorySmallEntity(bookId = bookId, bigTypeId = activeBigId, name = name, detailType = detailType))
                            .copy(name = if (isSys) editingSmall!!.name else name, tint = pickedTint)
                        scope.launch {
                            masterRepo.saveSmallCategory(entity)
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
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        (0..7).forEach { idx ->
            val color = categoryBadgeColor(idx)
            val sel = selectedTint == idx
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
