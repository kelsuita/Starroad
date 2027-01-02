package com.kelsuita.starroad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.AccountGroupEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CategoryBigEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.AccountAllocation
import com.kelsuita.starroad.domain.Money
import io.github.suqi8.coui.kmp.basic.CalendarPicker
import io.github.suqi8.coui.kmp.basic.CalendarPickerColors
import io.github.suqi8.coui.kmp.basic.DateValue
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode as CouiColorSchemeMode
import io.github.suqi8.coui.kmp.theme.ThemeController as CouiThemeController
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollHorizontal
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
internal fun BookPickerSheet(
    show: Boolean,
    books: List<BookEntity>,
    currentBookId: Long,
    title: String = tr("picker.book.title"),
    onSelect: (BookEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    AppBottomSheet(
        show = show,
        title = title,
        progressiveBlur = false,
        onDismissRequest = onDismiss,
    ) { innerPadding ->
        LazyColumn(
            overscrollEffect = null,
            modifier = Modifier.fillMaxWidth().sheetMaxHeight(0.55f).overScrollVertical(),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                SheetCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    books.forEachIndexed { idx, book ->
                        val selected = book.id == currentBookId
                        BasicComponent(
                            title = book.name,
                            startAction = {
                                ColoredSymbolBadge(
                                    icon = iconBook,
                                    color = if (selected) MiuixTheme.colorScheme.primary else SettingsAccents.Gray,
                                    sizeDp = 32,
                                    iconSizeDp = 18,
                                    cornerDp = 9,
                                    tint = if (selected) MiuixTheme.colorScheme.onPrimary else Color.White,
                                )
                            },
                            endActions = {
                                if (selected) {
                                    Icon(
                                        imageVector = iconOk,
                                        contentDescription = null,
                                        tint = MiuixTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            },
                            onClick = {
                                onSelect(book)
                                onDismiss()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CategoryPickerSheet(
    show: Boolean,
    bigCategories: List<CategoryBigEntity>,
    smallCategories: List<CategorySmallEntity>,
    selectedSmallId: Long,
    detailType: Int = bigCategories.firstOrNull()?.detailType ?: 0,
    bookId: Long = bigCategories.firstOrNull()?.bookId ?: 1L,
    masterRepo: MasterDataRepository? = null,
    heightFraction: Float? = null,
    onSelect: (CategoryBigEntity, CategorySmallEntity) -> Unit,
    onManageCategories: (() -> Unit)? = null,
    onShowNotice: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val searchState = rememberTextFieldState()
    val searchFocus = remember { FocusRequester() }
    var showSearch by remember { mutableStateOf(false) }
    var activeBigId by remember { mutableLongStateOf(0L) }
    var showBigEditor by remember { mutableStateOf(false) }
    var showSmallEditor by remember { mutableStateOf(false) }
    val editorName = rememberTextFieldState()
    var editorIcon by remember { mutableStateOf<String?>(null) }
    var editorTint by remember { mutableIntStateOf(1) }

    val onlyIcon = detailType == 3 || detailType == 4
    val canEditCategories = !onlyIcon && masterRepo != null
    val density = LocalDensity.current
    val rawHeight = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
    val statusTop = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val imeBottom = with(density) { WindowInsets.ime.getBottom(density).toDp() }
    val screenHeight = (rawHeight - imeBottom).coerceAtLeast(240.dp)
    val sheetBodyHeight = if (heightFraction != null) {
        val maxBody = (screenHeight - statusTop - 44.dp).coerceAtLeast(180.dp)
        (screenHeight * heightFraction - 44.dp).coerceIn(180.dp, maxBody)
    } else if (screenHeight < 520.dp) {
        (screenHeight * 0.72f - 44.dp).coerceAtLeast(180.dp)
    } else {
        (screenHeight * 2f / 3f - 44.dp).coerceAtLeast(260.dp)
    }

    LaunchedEffect(show) {
        if (show) {
            searchState.setTextAndPlaceCursorAtEnd("")
            showSearch = false
            activeBigId = smallCategories.firstOrNull { it.id == selectedSmallId }?.bigTypeId
                ?: bigCategories.firstOrNull()?.id
                ?: 0L
        } else {
            showBigEditor = false
            showSmallEditor = false
        }
    }
    LaunchedEffect(bigCategories) {
        if (bigCategories.isNotEmpty() && bigCategories.none { it.id == activeBigId }) {
            activeBigId = bigCategories.first().id
        }
    }
    LaunchedEffect(showSearch) {
        if (showSearch) {
            try {
                searchFocus.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    val query = searchState.text.toString().trim().lowercase()
    val bigMap = remember(bigCategories) { bigCategories.associateBy { it.id } }
    val filteredSmalls = remember(query, activeBigId, smallCategories) {
        if (query.isNotEmpty()) {
            smallCategories.filter { it.name.lowercase().contains(query) }
        } else {
            smallCategories.filter { it.bigTypeId == activeBigId }
        }
    }
    val activeBig = bigMap[activeBigId]

    val endAction: (@Composable () -> Unit)? = if (onlyIcon) {
        null
    } else {
        {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (LocalSheetGlass.current) 8.dp else 0.dp),
            ) {
                SheetIconAction(
                    icon = if (showSearch) iconClose else iconSearch,
                    contentDescription = tr("picker.category.search"),
                    onClick = {
                        showSearch = !showSearch
                        if (!showSearch) searchState.setTextAndPlaceCursorAtEnd("")
                    },
                )
                if (canEditCategories) {
                    SheetIconAction(
                        icon = iconAdd,
                        contentDescription = tr("category.manage.add_small"),
                        onClick = {
                            if (activeBigId <= 0L) {
                                onShowNotice(tr("category.manage.select_big_first"))
                            } else {
                                focusManager.clearFocus()
                                editorName.setTextAndPlaceCursorAtEnd("")
                                editorIcon = null
                                editorTint = activeBig?.tint ?: 1
                                showSmallEditor = true
                            }
                        },
                    )
                }
                if (onManageCategories != null) {
                    SheetIconAction(
                        icon = iconMoreSettings,
                        contentDescription = tr("picker.category.manage"),
                        onClick = {
                            onDismiss()
                            onManageCategories()
                        },
                    )
                }
            }
        }
    }

    AppBottomSheet(
        show = show,
        title = tr("picker.category.title"),
        progressiveBlur = false,
        onDismissRequest = onDismiss,
        endAction = endAction,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetBodyHeight)
                .padding(
                    top = innerPadding.calculateTopPadding() + 4.dp,
                    bottom = innerPadding.calculateBottomPadding() + 12.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showSearch) {
                SheetTextField(
                    state = searchState,
                    label = tr("picker.category.search"),
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth().focusRequester(searchFocus),
                )
            }

            if (query.isNotEmpty()) {
                LazyColumn(overscrollEffect = null, modifier = Modifier.fillMaxWidth().weight(1f).overScrollVertical()) {
                    items(filteredSmalls, key = { it.id }) { small ->
                        val big = bigMap[small.bigTypeId] ?: return@items
                        CategoryPickerRow(
                            small = small,
                            bigName = big.name,
                            selected = small.id == selectedSmallId,
                            onClick = {
                                onSelect(big, small)
                                onDismiss()
                            },
                        )
                    }
                    if (filteredSmalls.isEmpty()) {
                        item(key = "empty") {
                            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text(tr("picker.empty"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Left 108dp big category rail
                    LazyColumn(
                        overscrollEffect = null,
                        modifier = Modifier
                            .width(108.dp)
                            .squircleSurface(MiuixTheme.colorScheme.surfaceContainerHigh, 14.dp)
                            .squircleClip(14.dp)
                            .overScrollVertical(),
                    ) {
                        items(bigCategories, key = { it.id }) { big ->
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
                        if (canEditCategories) {
                            item(key = "add_big") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            focusManager.clearFocus()
                                            editorName.setTextAndPlaceCursorAtEnd("")
                                            editorIcon = null
                                            editorTint = 1
                                            showBigEditor = true
                                        }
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
                    // Right small category list
                    LazyColumn(overscrollEffect = null, modifier = Modifier.weight(1f).overScrollVertical()) {
                        items(filteredSmalls, key = { it.id }) { small ->
                            val big = bigMap[small.bigTypeId] ?: return@items
                            CategoryPickerRow(
                                small = small,
                                bigName = null,
                                selected = small.id == selectedSmallId,
                                onClick = {
                                    onSelect(big, small)
                                    onDismiss()
                                },
                            )
                        }
                        if (canEditCategories) {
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
                                            focusManager.clearFocus()
                                            editorName.setTextAndPlaceCursorAtEnd("")
                                            editorIcon = null
                                            editorTint = activeBig?.tint ?: 1
                                            showSmallEditor = true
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

    // Add big category editor
    AppBottomSheet(
        show = showBigEditor,
        title = tr("category.manage.new_big"),
        onDismissRequest = { showBigEditor = false },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.66f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetTextField(
                state = editorName,
                label = tr("category.manage.name"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(tr("category.manage.icon"), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            CategoryIconGrid(selectedIcon = editorIcon, onSelect = { editorIcon = it })
            Text(tr("category.manage.color"), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            ColorSwatchRow(selectedTint = editorTint, onSelect = { editorTint = it })
            Button(
                onClick = {
                    val name = editorName.text.toString().trim()
                    val repo = masterRepo ?: return@Button
                    if (name.isEmpty()) return@Button
                    scope.launch {
                        val newId = repo.saveBigCategory(
                            CategoryBigEntity(
                                bookId = bookId,
                                name = name,
                                detailType = detailType,
                                tint = editorTint,
                                icon = editorIcon,
                            ),
                        )
                        activeBigId = newId
                        showBigEditor = false
                        onShowNotice(tr("common.saved"))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
            }
        }
    }

    // Add small category editor
    AppBottomSheet(
        show = showSmallEditor,
        title = tr("category.manage.new_small"),
        onDismissRequest = { showSmallEditor = false },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.66f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetTextField(
                state = editorName,
                label = tr("category.manage.name"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(tr("category.manage.icon"), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            CategoryIconGrid(selectedIcon = editorIcon, onSelect = { editorIcon = it })
            Text(tr("category.manage.color"), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            ColorSwatchRow(selectedTint = editorTint, onSelect = { editorTint = it })
            Button(
                onClick = {
                    val name = editorName.text.toString().trim()
                    val repo = masterRepo ?: return@Button
                    val bigId = activeBigId
                    if (name.isEmpty()) return@Button
                    if (bigId <= 0L) {
                        onShowNotice(tr("category.manage.select_big_first"))
                        return@Button
                    }
                    scope.launch {
                        repo.saveSmallCategory(
                            CategorySmallEntity(
                                bookId = bookId,
                                bigTypeId = bigId,
                                name = name,
                                detailType = detailType,
                                tint = editorTint,
                                icon = editorIcon,
                            ),
                        )
                        showSmallEditor = false
                        onShowNotice(tr("common.saved"))
                    }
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
private fun CategoryPickerRow(
    small: CategorySmallEntity,
    bigName: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    BasicComponent(
        title = small.name,
        summary = bigName,
        startAction = {
            CategoryIconBadge(
                icon = small.icon,
                name = small.name,
                bigName = bigName,
                detailType = small.detailType,
                tint = small.tint,
                sizeDp = 32,
                iconSizeDp = 17,
                cornerDp = 9,
            )
        },
        endActions = {
            if (selected) {
                Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            }
        },
        onClick = onClick,
    )
}


private data class PickerAccountGroup(
    val key: Long,
    val title: String,
    val accounts: List<AccountEntity>,
    val defaultClosed: Boolean,
)

/**
 * Full §5.3 Account Picker:
 * - Search box (auto-switches back to STYLE_SINGLE) + eye toggle + single/group layout switcher.
 * - STYLE_SINGLE: expandable Miuix groups (`Card(insideMargin = 0)` + `BasicComponent` + no group total).
 * - STYLE_GROUP: 108dp left group rail + flat right account list (no fold arrows).
 * - Optional `canMulti` GlassTabRow (primary colors, `LocalModalBackdrop.current`) with allocation dialog.
 */
@Composable
internal fun AccountPickerSheet(
    show: Boolean,
    accounts: List<AccountEntity>,
    accountGroups: List<AccountGroupEntity>,
    balances: Map<Long, Long>,
    currencies: Map<Int, CurrencyEntity>,
    selectedAccountId: Long,
    amountsHidden: Boolean,
    onToggleAmountsHidden: () -> Unit,
    canMulti: Boolean = false,
    totalAmountCents: Long = 0L,
    initialMulti: List<AccountAllocation> = emptyList(),
    masterRepo: MasterDataRepository? = null,
    bookId: Long = 1L,
    defaultCurrencyId: Int = 0,
    fixedHeightFraction: Float? = null,
    onAccountCreated: ((AccountEntity) -> Unit)? = null,
    onShowNotice: (String) -> Unit = {},
    onSelectSingle: (AccountEntity) -> Unit,
    onConfirmMulti: (List<AccountAllocation>) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val searchState = rememberTextFieldState()
    val newAccNameState = rememberTextFieldState()
    var newAccType by rememberSaveable { mutableIntStateOf(0) }
    var newAccCurrencyId by rememberSaveable { mutableIntStateOf(defaultCurrencyId) }
    var showAddAccount by rememberSaveable { mutableStateOf(false) }
    var creatingAccount by remember { mutableStateOf(false) }
    var layoutStyle by rememberSaveable { mutableIntStateOf(0) } // 0 = STYLE_SINGLE, 1 = STYLE_GROUP
    var multiModeIndex by rememberSaveable { mutableIntStateOf(0) } // 0 = Single, 1 = Multi
    var activeGroupKey by rememberSaveable { mutableLongStateOf(0L) }
    val expandedMap = remember { mutableStateMapOf<Long, Boolean>() }
    var multiSelected by remember { mutableStateOf(initialMulti) }
    var multiError by remember { mutableStateOf("") }
    var allocationTarget by remember { mutableStateOf<AccountEntity?>(null) }
    val allocInput = rememberTextFieldState()
    var allocError by remember { mutableStateOf("") }
    LaunchedEffect(allocationTarget) { allocError = "" }

    val multiCurrencyCode = currencies[defaultCurrencyId]?.code ?: "CNY"
    var wasShown by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(show) {
        if (show && !wasShown) {
            searchState.setTextAndPlaceCursorAtEnd("")
            multiModeIndex = if (canMulti && initialMulti.size >= 2) 1 else 0
            multiSelected = initialMulti
            multiError = ""
            showAddAccount = false
            newAccCurrencyId = defaultCurrencyId
        }
        wasShown = show
    }

    val query = searchState.text.toString().trim().lowercase()
    val effectiveStyle = if (query.isNotEmpty()) 0 else layoutStyle

    val grouped = remember(accounts, accountGroups, query, com.kelsuita.starroad.data.Languages.current) {
        val filtered = accounts.filter { acc ->
            acc.isDeleted == 0 && (
                query.isEmpty() ||
                    acc.name.lowercase().contains(query) ||
                    acc.remark.orEmpty().lowercase().contains(query)
                )
        }
        val metaMap = accountGroups.associateBy { it.id }
        val visible = filtered.filter { it.isHidden == 0 }
        val hidden = filtered.filter { it.isHidden != 0 }
        val out = mutableListOf<PickerAccountGroup>()
        visible.groupBy { it.type }.entries
            .sortedBy { (type, _) -> metaMap[accountGroupKeyForType(type)]?.sortOrder ?: (type.toLong() + 1000L) }
            .forEach { (type, list) ->
                val meta = metaMap[accountGroupKeyForType(type)]
                out += PickerAccountGroup(
                    key = type.toLong(),
                    title = meta?.name?.takeIf { it.isNotBlank() } ?: accountTypeLabel(type),
                    accounts = list,
                    defaultClosed = (meta?.isClosed ?: 0) != 0,
                )
            }
        if (hidden.isNotEmpty()) {
            out += PickerAccountGroup(
                key = -999L,
                title = tr("accounts.group.hidden"),
                accounts = hidden,
                defaultClosed = false,
            )
        }
        out
    }

    LaunchedEffect(grouped) {
        if (grouped.isNotEmpty() && grouped.none { it.key == activeGroupKey }) {
            activeGroupKey = grouped.first().key
        }
    }

    fun handleAccountClick(acc: AccountEntity) {
        if (canMulti && multiModeIndex == 1) {
            val existing = multiSelected.firstOrNull { it.accountId == acc.id }
            val remaining = (totalAmountCents - multiSelected.filter { it.accountId != acc.id }.sumOf { it.amountCents })
                .coerceAtLeast(0L)
            val prefill = existing?.amountCents ?: remaining
            allocInput.setTextAndPlaceCursorAtEnd(if (prefill > 0L) Money.format(prefill, showSymbol = false, grouping = false) else "")
            allocationTarget = acc
        } else {
            onSelectSingle(acc)
            onDismiss()
        }
    }

    AppBottomSheet(
        show = show,
        title = tr("picker.account.title"),
        onDismissRequest = onDismiss,
        endAction = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (LocalSheetGlass.current) 8.dp else 0.dp),
            ) {
                SheetIconAction(
                    icon = if (layoutStyle == 0) iconGridView else iconListView,
                    contentDescription = tr(if (layoutStyle == 0) "picker.account.layout_split" else "picker.account.layout_single"),
                    onClick = { layoutStyle = if (layoutStyle == 0) 1 else 0 },
                )
                SheetIconAction(
                    icon = if (amountsHidden) iconHide else iconShow,
                    contentDescription = tr(if (amountsHidden) "common.show_amount" else "common.hide_amount"),
                    onClick = onToggleAmountsHidden,
                )
            }
        },
    ) { innerPadding ->
        val accountSheetFraction = if (LocalOverlaySheetNoDim.current) 0.62f else 0.68f
        val density = LocalDensity.current
        val heightModifier = if (fixedHeightFraction != null) {
            val rawHeight = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
            val statusTop = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
            val imeBottom = with(density) { WindowInsets.ime.getBottom(density).toDp() }
            val screenHeight = (rawHeight - imeBottom).coerceAtLeast(240.dp)
            val maxBody = (screenHeight - statusTop - 44.dp).coerceAtLeast(180.dp)
            Modifier.height((screenHeight * fixedHeightFraction - 44.dp).coerceIn(180.dp, maxBody))
        } else {
            Modifier.sheetMaxHeight(accountSheetFraction)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(heightModifier)
                .padding(
                    top = innerPadding.calculateTopPadding() + 4.dp,
                    bottom = innerPadding.calculateBottomPadding() + 16.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (canMulti) {
                SegmentedTypeRow(
                    tabs = listOf(tr("picker.account.mode_single"), tr("picker.account.mode_multi")),
                    selectedIndex = multiModeIndex,
                    onSelect = { multiModeIndex = it; multiError = "" },
                    insideCard = true,
                    primaryFallback = true,
                )
            }
            if (canMulti && multiModeIndex == 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .overScrollHorizontal()
                        .horizontalScroll(rememberScrollState(), overscrollEffect = null),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (multiSelected.isEmpty()) {
                        Text(
                            text = tr("picker.account.multi_empty"),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    } else {
                        multiSelected.forEach { alloc ->
                            val acc = accounts.firstOrNull { it.id == alloc.accountId } ?: return@forEach
                            ActionCapsule(
                                label = "${acc.name} ${Money.format(alloc.amountCents, multiCurrencyCode)}",
                                selected = true,
                                trailingIcon = iconClose,
                                onClick = {
                                    multiSelected = multiSelected.filterNot { it.accountId == alloc.accountId }
                                    multiError = ""
                                },
                            )
                        }
                    }
                }
            }
            SheetTextField(
                state = searchState,
                label = tr("picker.account.search"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            if (masterRepo != null) {
                SheetCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(0.dp),
                ) {
                    BasicComponent(
                        title = tr("picker.account.add_new"),
                        startAction = {
                            Icon(iconAdd, null, tint = MiuixTheme.colorScheme.primary)
                        },
                        onClick = {
                            newAccNameState.setTextAndPlaceCursorAtEnd(searchState.text.toString().trim())
                            newAccType = 0
                            newAccCurrencyId = defaultCurrencyId
                            showAddAccount = true
                        },
                    )
                }
            }

            if (grouped.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(tr("picker.account.empty"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            } else if (effectiveStyle == 0) {
                // STYLE_SINGLE: Expandable Miuix groups (no group total inside picker per §5.3)
                LazyColumn(
                    overscrollEffect = null,
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).overScrollVertical(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(grouped, key = { it.key }) { group ->
                        val expanded = expandedMap[group.key] ?: !group.defaultClosed
                        val headerTitle = if (expanded) {
                            group.title
                        } else {
                            tr("accounts.group.collapsed_count", group.title, group.accounts.size)
                        }
                        val showAccountDividers = LocalDividerConfig.current.showAccount
                        SheetCard(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(0.dp),
                            showDividers = showAccountDividers,
                        ) {
                            BasicComponent(
                                modifier = Modifier.semantics {
                                    if (expanded) {
                                        collapse { expandedMap[group.key] = false; true }
                                    } else {
                                        expand { expandedMap[group.key] = true; true }
                                    }
                                },
                                title = headerTitle,
                                onClick = { expandedMap[group.key] = !expanded },
                                endActions = {
                                    MiuixExpandArrow(
                                        expanded = expanded,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                },
                            )
                            MiuixExpandableContent(expanded = expanded, showDividers = showAccountDividers) {
                                group.accounts.forEachIndexed { idx, acc ->
                                    PickerAccountRow(
                                        account = acc,
                                        balanceCents = balances[acc.id] ?: 0L,
                                        currencyCode = currencies[acc.currencyId]?.code ?: "CNY",
                                        amountsHidden = amountsHidden,
                                        selected = if (canMulti && multiModeIndex == 1) {
                                            multiSelected.any { it.accountId == acc.id }
                                        } else {
                                            acc.id == selectedAccountId
                                        },
                                        onClick = { handleAccountClick(acc) },
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // STYLE_GROUP: 108dp left group rail + flat right account list
                val currentGroup = grouped.firstOrNull { it.key == activeGroupKey } ?: grouped.first()
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = fixedHeightFraction != null),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LazyColumn(
                        overscrollEffect = null,
                        modifier = Modifier
                            .width(108.dp)
                            .squircleClip(14.dp)
                            .squircleSurface(MiuixTheme.colorScheme.surfaceContainerHigh, 14.dp)
                            .overScrollVertical(),
                    ) {
                        items(grouped, key = { it.key }) { g ->
                            val active = g.key == currentGroup.key
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (active) MiuixTheme.colorScheme.tertiaryContainer else Color.Transparent)
                                    .clickable { activeGroupKey = g.key }
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                            ) {
                                Text(
                                    text = g.title,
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
                    LazyColumn(overscrollEffect = null, modifier = Modifier.weight(1f).overScrollVertical()) {
                        itemsIndexed(currentGroup.accounts, key = { _, it -> it.id }) { idx, acc ->
                            val showAccountDividers = LocalDividerConfig.current.showAccount
                            Column(Modifier.fillMaxWidth()) {
                                PickerAccountRow(
                                    account = acc,
                                    balanceCents = balances[acc.id] ?: 0L,
                                    currencyCode = currencies[acc.currencyId]?.code ?: "CNY",
                                    amountsHidden = amountsHidden,
                                    selected = if (canMulti && multiModeIndex == 1) {
                                        multiSelected.any { it.accountId == acc.id }
                                    } else {
                                        acc.id == selectedAccountId
                                    },
                                    onClick = { handleAccountClick(acc) },
                                )
                                if (showAccountDividers && idx < currentGroup.accounts.lastIndex) {
                                    ItemDivider()
                                }
                            }
                        }
                    }
                }
            }

            if (canMulti && multiModeIndex == 1) {
                if (multiError.isNotEmpty()) {
                    Text(
                        text = multiError,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.error,
                    )
                }
                Button(
                    onClick = {
                        when {
                            multiSelected.size < 2 -> multiError = tr("picker.account.multi_empty")
                            multiSelected.sumOf { it.amountCents } != totalAmountCents ->
                                multiError = tr("picker.account.multi_sum_mismatch")
                            else -> {
                                multiError = ""
                                onConfirmMulti(multiSelected)
                                onDismiss()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(tr("common.confirm"), color = MiuixTheme.colorScheme.onPrimary)
                }
            }
        }
    }

    // Allocation amount dialog for multi-account mode
    val targetAcc = allocationTarget
    var lastTargetAcc by remember { mutableStateOf<AccountEntity?>(null) }
    LaunchedEffect(targetAcc) {
        if (targetAcc != null) lastTargetAcc = targetAcc
    }
    val displayTargetAcc = targetAcc ?: lastTargetAcc
    AppDialog(
        show = targetAcc != null,
        title = tr("picker.account.multi_amount_title"),
        summary = if (displayTargetAcc != null) {
            val remaining = (totalAmountCents - multiSelected.filter { it.accountId != displayTargetAcc.id }.sumOf { it.amountCents })
                .coerceAtLeast(0L)
            tr("picker.account.multi_amount_hint", displayTargetAcc.name, Money.format(remaining, multiCurrencyCode))
        } else {
            null
        },
        onDismissRequest = { allocationTarget = null },
    ) {
        SheetTextField(
            state = allocInput,
            label = "0.00",
            useLabelAsPlaceholder = true,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        if (allocError.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(allocError, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.error)
        }
        Spacer(Modifier.height(12.dp))
        DialogActionRow(
            onDismiss = { allocationTarget = null },
            onConfirm = {
                val target = targetAcc ?: return@DialogActionRow
                val cents = Money.yuanStringToCents(allocInput.text.toString())
                if (cents != null && cents > 0L) {
                    multiSelected = multiSelected.filterNot { it.accountId == target.id } +
                        AccountAllocation(target.id, cents)
                    allocError = ""
                    multiError = ""
                    allocationTarget = null
                } else {
                    allocError = tr("detail.error.invalid_amount")
                }
            },
        )
    }

    // Quick-create account dialog
    val addTypeOptions = remember(accountGroups) {
        (0..7).map { it to accountTypeLabel(it, accountGroups) }
    }
    val addCurrencyOptions = remember(currencies) {
        currencies.values.sortedBy { it.id }
    }
    AppDialog(
        show = showAddAccount,
        title = tr("picker.account.add_new"),
        onDismissRequest = { showAddAccount = false },
    ) {
        SheetTextField(
            state = newAccNameState,
            label = tr("picker.account.add_name"),
            useLabelAsPlaceholder = true,
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        SheetCard(insideMargin = PaddingValues(0.dp)) {
            CompositionLocalProvider(LocalModalBackdrop provides null) {
                AppDropdownPreference(
                    title = tr("picker.account.add_type"),
                    items = addTypeOptions.map { it.second },
                    selectedIndex = addTypeOptions.indexOfFirst { it.first == newAccType }.coerceAtLeast(0),
                    onSelectedIndexChange = { idx ->
                        addTypeOptions.getOrNull(idx)?.let { newAccType = it.first }
                    },
                )
                if (addCurrencyOptions.isNotEmpty()) {
                    AppDropdownPreference(
                        title = tr("picker.account.add_currency"),
                        items = addCurrencyOptions.map { "${it.name} (${it.code})" },
                        selectedIndex = addCurrencyOptions.indexOfFirst { it.id.toInt() == newAccCurrencyId }.coerceAtLeast(0),
                        onSelectedIndexChange = { idx ->
                            addCurrencyOptions.getOrNull(idx)?.let { newAccCurrencyId = it.id.toInt() }
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        DialogActionRow(
            onDismiss = { showAddAccount = false },
            confirmEnabled = !creatingAccount,
            onConfirm = {
                if (creatingAccount) return@DialogActionRow
                val name = newAccNameState.text.toString().trim()
                val repo = masterRepo ?: return@DialogActionRow
                if (name.isEmpty()) {
                    onShowNotice(tr("account.edit.name_required"))
                    return@DialogActionRow
                }
                creatingAccount = true
                scope.launch {
                    try {
                        val base = AccountEntity(
                            name = name,
                            type = newAccType,
                            currencyId = newAccCurrencyId,
                        )
                        val id = repo.saveAccount(base, 0L, bookId)
                        if (id > 0L) {
                            val saved = base.copy(id = id)
                            showAddAccount = false
                            onShowNotice(tr("common.saved"))
                            if (onAccountCreated != null) {
                                onAccountCreated(saved)
                                onDismiss()
                            } else {
                                handleAccountClick(saved)
                            }
                        }
                    } finally {
                        creatingAccount = false
                    }
                }
            },
        )
    }
}

@Composable
private fun PickerAccountRow(
    account: AccountEntity,
    balanceCents: Long,
    currencyCode: String,
    amountsHidden: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val sub = listOfNotNull(account.remark?.takeIf { it.isNotBlank() }, account.cardNum?.takeIf { it.isNotBlank() })
        .joinToString(" · ")
    BasicComponent(
        title = account.name,
        summary = sub.ifEmpty { null },
        startAction = {
            AccountIconBadge(
                account = account,
                sizeDp = 32,
                cornerDp = 9,
            )
        },
        endActions = {
            Text(
                text = Money.format(balanceCents, currencyCode = currencyCode, hidden = amountsHidden),
                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
        },
        onClick = onClick,
    )
}

@Composable
internal fun SimpleItemPickerSheet(
    show: Boolean,
    title: String,
    items: List<Triple<Long, String, String?>>,
    selectedId: Long,
    allowClear: Boolean = true,
    addNewLabel: String = tr("picker.add_new"),
    onAddNew: ((String) -> Unit)? = null,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val searchState = rememberTextFieldState()
    val newNameState = rememberTextFieldState()
    var showAddDialog by remember { mutableStateOf(false) }
    LaunchedEffect(show) {
        if (show) {
            searchState.setTextAndPlaceCursorAtEnd("")
            showAddDialog = false
        }
    }

    AppBottomSheet(
        show = show,
        title = title,
        progressiveBlur = false,
        onDismissRequest = onDismiss,
    ) { innerPadding ->
        val q = searchState.text.toString().trim().lowercase()
        val filtered = remember(items, q) {
            if (q.isEmpty()) items else items.filter { it.second.lowercase().contains(q) }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.58f)
                .padding(
                    top = innerPadding.calculateTopPadding() + 4.dp,
                    bottom = innerPadding.calculateBottomPadding() + 16.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetTextField(
                state = searchState,
                label = tr("picker.search_hint"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(overscrollEffect = null, modifier = Modifier.fillMaxWidth().weight(1f, fill = false).overScrollVertical()) {
                if (onAddNew != null) {
                    item(key = "add_new") {
                        BasicComponent(
                            title = addNewLabel,
                            startAction = {
                                Icon(iconAdd, null, tint = MiuixTheme.colorScheme.primary)
                            },
                            onClick = {
                                newNameState.setTextAndPlaceCursorAtEnd(searchState.text.toString().trim())
                                showAddDialog = true
                            },
                        )
                    }
                }
                if (allowClear && selectedId != 0L) {
                    item(key = "clear") {
                        BasicComponent(
                            title = tr("picker.clear_selection"),
                            onClick = { onSelect(0L); onDismiss() },
                        )
                    }
                }
                if (filtered.isEmpty()) {
                    item(key = "empty") {
                        Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                            Text(tr("picker.empty"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                    }
                } else {
                    items(filtered, key = { it.first }) { (id, name, summary) ->
                        BasicComponent(
                            title = name,
                            summary = summary,
                            endActions = {
                                if (id == selectedId) {
                                    Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                }
                            },
                            onClick = { onSelect(id); onDismiss() },
                        )
                    }
                }
            }
        }
    }

    if (onAddNew != null) {
        AppDialog(
            show = showAddDialog,
            title = addNewLabel,
            onDismissRequest = { showAddDialog = false },
        ) {
            SheetTextField(
                state = newNameState,
                label = tr("picker.new_name"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            DialogActionRow(
                onDismiss = { showAddDialog = false },
                onConfirm = {
                    val name = newNameState.text.toString().trim()
                    if (name.isEmpty()) return@DialogActionRow
                    onAddNew(name)
                    showAddDialog = false
                },
            )
        }
    }
}

@Composable
internal fun DateTimePickerSheet(
    show: Boolean,
    initialTimeMs: Long,
    initialTab: Int = 0,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val zone = remember { ZoneId.systemDefault() }
    var tab by remember { mutableIntStateOf(0) }
    var year by remember { mutableIntStateOf(2026) }
    var month by remember { mutableIntStateOf(1) }
    var day by remember { mutableIntStateOf(1) }
    var hour by remember { mutableIntStateOf(12) }
    var minute by remember { mutableIntStateOf(0) }

    LaunchedEffect(show, initialTimeMs) {
        if (show) {
            val ldt = Instant.ofEpochMilli(if (initialTimeMs > 0L) initialTimeMs else System.currentTimeMillis())
                .atZone(zone)
                .toLocalDateTime()
            year = ldt.year
            month = ldt.monthValue
            day = ldt.dayOfMonth
            hour = ldt.hour
            minute = ldt.minute
            tab = initialTab.coerceIn(0, 1)
        }
    }

    val maxDay = remember(year, month) { YearMonth.of(year.coerceIn(1900, 2100), month.coerceIn(1, 12)).lengthOfMonth() }
    LaunchedEffect(maxDay) {
        if (day > maxDay) day = maxDay
    }

    AppBottomSheet(
        show = show,
        title = tr("picker.datetime.title"),
        onDismissRequest = onDismiss,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.85f)
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val today = LocalDate.now(zone)

            SegmentedTypeRow(
                tabs = listOf(tr("picker.datetime.tab_date"), tr("picker.datetime.tab_time")),
                selectedIndex = tab,
                onSelect = { tab = it },
                insideCard = true,
            )

            if (tab == 0) {
                val miuixColors = MiuixTheme.colorScheme
                val isDark = miuixColors.surface.luminance() < 0.5f
                val couiController = remember(isDark, miuixColors.primary) {
                    CouiThemeController(
                        colorSchemeMode = if (isDark) CouiColorSchemeMode.Dark else CouiColorSchemeMode.Light,
                        keyColor = miuixColors.primary,
                    )
                }
                COUITheme(controller = couiController) {
                    val calendarColors = CalendarPickerColors(
                        headerColor = miuixColors.onSurface,
                        expandedHeaderColor = miuixColors.primary,
                        arrowColor = miuixColors.onSurfaceVariantActions,
                        expandedArrowColor = miuixColors.primary,
                        weekdayColor = miuixColors.onSurfaceVariantSummary,
                        dayColor = miuixColors.onSurface,
                        disabledDayColor = miuixColors.disabledOnSecondaryVariant,
                        selectedColor = miuixColors.primary,
                        onSelectedColor = miuixColors.onPrimary,
                        todayColor = miuixColors.primary,
                        pressedColor = miuixColors.primary.copy(alpha = 0.12f),
                    )
                    val weekdayLabels = remember(com.kelsuita.starroad.data.Languages.current) {
                        listOf(
                            tr("picker.weekday.sun"),
                            tr("picker.weekday.mon"),
                            tr("picker.weekday.tue"),
                            tr("picker.weekday.wed"),
                            tr("picker.weekday.thu"),
                            tr("picker.weekday.fri"),
                            tr("picker.weekday.sat"),
                        )
                    }
                    CalendarPicker(
                        value = DateValue(year.coerceIn(1900, 2100), month.coerceIn(1, 12), day.coerceIn(1, maxDay)),
                        onValueChange = { picked ->
                            year = picked.year
                            month = picked.month
                            day = picked.day
                        },
                        modifier = Modifier.fillMaxWidth(),
                        minDate = DateValue(1900, 1, 1),
                        maxDate = DateValue(2100, 12, 31),
                        today = DateValue(today.year, today.monthValue, today.dayOfMonth),
                        monthYearLabel = { y, m -> tr("detail.list.month_title", y, m) },
                        weekdayLabel = { dow -> weekdayLabels[(dow - 1).coerceIn(0, 6)] },
                        colors = calendarColors,
                        insideMargin = PaddingValues(0.dp),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NumberPicker(
                        value = hour.coerceIn(0, 23),
                        onValueChange = { hour = it },
                        range = 0..23,
                        visibleItemCount = 5,
                        wrapAround = true,
                        label = { it.toString().padStart(2, '0') },
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = ":",
                        style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.Bold),
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    NumberPicker(
                        value = minute.coerceIn(0, 59),
                        onValueChange = { minute = it },
                        range = 0..59,
                        visibleItemCount = 5,
                        wrapAround = true,
                        label = { it.toString().padStart(2, '0') },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Button(
                onClick = {
                    val date = LocalDate.of(year.coerceIn(1900, 2100), month.coerceIn(1, 12), day.coerceIn(1, maxDay))
                    val time = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
                    onConfirm(LocalDateTime.of(date, time).atZone(zone).toInstant().toEpochMilli())
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(tr("common.confirm"), color = MiuixTheme.colorScheme.onPrimary)
            }
        }
    }
}

@Composable
internal fun DateWheelPickerSheet(
    show: Boolean,
    initialDate: LocalDate,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    var year by remember { mutableIntStateOf(initialDate.year.coerceIn(1970, 2099)) }
    var month by remember { mutableIntStateOf(initialDate.monthValue.coerceIn(1, 12)) }
    var day by remember { mutableIntStateOf(initialDate.dayOfMonth) }

    LaunchedEffect(show, initialDate) {
        if (show) {
            year = initialDate.year.coerceIn(1970, 2099)
            month = initialDate.monthValue.coerceIn(1, 12)
            day = initialDate.dayOfMonth
        }
    }

    val maxDay = remember(year, month) {
        YearMonth.of(year.coerceIn(1970, 2099), month.coerceIn(1, 12)).lengthOfMonth()
    }
    LaunchedEffect(maxDay) {
        if (day > maxDay) day = maxDay
    }

    AppBottomSheet(
        show = show,
        title = tr("picker.datetime.tab_date"),
        onDismissRequest = onDismiss,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.75f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NumberPicker(
                    value = year.coerceIn(1970, 2099),
                    onValueChange = { year = it },
                    range = 1970..2099,
                    visibleItemCount = 5,
                    label = { it.toString() },
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "/",
                    style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.Medium),
                    color = MiuixTheme.colorScheme.onSurface,
                )
                NumberPicker(
                    value = month.coerceIn(1, 12),
                    onValueChange = { month = it },
                    range = 1..12,
                    visibleItemCount = 5,
                    wrapAround = true,
                    label = { it.toString().padStart(2, '0') },
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "/",
                    style = MiuixTheme.textStyles.title3.copy(fontWeight = FontWeight.Medium),
                    color = MiuixTheme.colorScheme.onSurface,
                )
                NumberPicker(
                    value = day.coerceIn(1, maxDay),
                    onValueChange = { day = it },
                    range = 1..maxDay,
                    visibleItemCount = 5,
                    wrapAround = true,
                    label = { it.toString().padStart(2, '0') },
                    modifier = Modifier.weight(1f),
                )
            }
            Button(
                onClick = {
                    onConfirm(LocalDate.of(year.coerceIn(1970, 2099), month.coerceIn(1, 12), day.coerceIn(1, maxDay)))
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(tr("common.confirm"), color = MiuixTheme.colorScheme.onPrimary)
            }
        }
    }
}

internal fun categoryBadgeColor(tint: Int): Color = when (tint.mod(14)) {
    1 -> Color(0xFFE53935) // Red
    2 -> Color(0xFF2F6BFF) // Blue
    3 -> Color(0xFF8E24AA) // Purple
    4 -> Color(0xFF00897B) // Teal
    5 -> Color(0xFF1E9F4E) // Green
    6 -> Color(0xFFFB8C00) // Orange
    7 -> Color(0xFF5C6BC0) // Indigo
    8 -> Color(0xFFD81B60) // Pink
    9 -> Color(0xFF039BE5) // Sky
    10 -> Color(0xFF6D4C41) // Brown
    11 -> Color(0xFF43A047) // Emerald
    12 -> Color(0xFFF4511E) // Deep Orange
    13 -> Color(0xFF3949AB) // Cobalt
    else -> Color(0xFF78909C) // Neutral Slate (0)
}

internal fun accountGroupKeyForType(type: Int): Long = if (type in 0..7) (type + 1).toLong() else type.toLong()

internal fun accountTypeLabel(type: Int, groups: List<AccountGroupEntity>): String = when (type) {
    in 0..7 -> accountTypeLabel(type)
    else -> groups.firstOrNull { it.id == type.toLong() }?.name?.takeIf { it.isNotBlank() }
        ?: tr("accounts.group.custom")
}

internal fun accountTypeLabel(type: Int): String = when (type) {
    0 -> tr("accounts.group.cash")
    1 -> tr("accounts.group.debit")
    2 -> tr("accounts.group.credit")
    3 -> tr("accounts.group.network")
    4 -> tr("accounts.group.investment")
    5 -> tr("accounts.group.prepaid")
    6 -> tr("accounts.group.virtual")
    7 -> tr("accounts.group.borrow")
    else -> tr("accounts.group.custom")
}
