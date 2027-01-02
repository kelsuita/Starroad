package com.kelsuita.starroad.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.KEY_COLOR_LABELS
import com.kelsuita.starroad.data.KEY_COLOR_VALUES
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.repo.MasterDataRules
import com.kelsuita.starroad.data.tr
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun BookManagePage(
    books: List<BookEntity>,
    currentBookId: Long,
    detailCountsByBook: Map<Long, Int> = emptyMap(),
    currencies: List<CurrencyEntity>,
    configMap: Map<String, String>,
    masterRepo: MasterDataRepository,
    onSwitchBook: (Long) -> Unit,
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
    val allCurrencyById = remember(currencies) { currencies.associateBy { it.id.toInt() } }
    var editingBookId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Long?>(null) }
    var editingBook by remember { mutableStateOf<BookEntity?>(null) }
    androidx.compose.runtime.LaunchedEffect(editingBook) {
        if (editingBook != null) editingBookId = editingBook?.id
    }
    val curList = remember(currencies, editingBook?.currencyId) {
        MasterDataRules.selectableCurrencies(currencies, editingBook?.currencyId)
    }
    var showEditor by remember { mutableStateOf(false) }
    val nameState = rememberTextFieldState()
    var currencyIndex by remember { mutableIntStateOf(0) }
    var templateIndex by remember { mutableIntStateOf(0) }
    var bookTheme by remember { mutableIntStateOf(0) }
    var isHidden by remember { mutableStateOf(false) }
    var showHiddenSheet by remember { mutableStateOf(false) }
    var showClearDetailsConfirm by remember { mutableStateOf(false) }
    var showClearCoverConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showCurrencyChangeConfirm by remember { mutableStateOf(false) }

    val visibleBooks = remember(books, currentBookId) {
        books.filter { it.isHidden == 0 || it.id == currentBookId }
    }
    val hiddenBooks = remember(books, currentBookId) {
        books.filter { it.isHidden != 0 && it.id != currentBookId }
    }

    val coverPicker = rememberCoverCropPicker { uri ->
        val bookId = editingBook?.id ?: editingBookId
        if (bookId != null) {
            scope.launch {
                val savedPath = copyCoverToPrivateStorage(context, uri, bookId)
                if (savedPath != null) {
                    masterRepo.setBookCoverPath(bookId, savedPath)
                    onShowNotice(tr("common.saved"))
                }
            }
        }
    }

    fun openEditor(book: BookEntity?) {
        editingBook = book
        nameState.setTextAndPlaceCursorAtEnd(book?.name.orEmpty())
        val pickerList = MasterDataRules.selectableCurrencies(currencies, book?.currencyId)
        currencyIndex = pickerList.indexOfFirst { it.id.toInt() == (book?.currencyId ?: 0) }.coerceAtLeast(0)
        templateIndex = 0
        bookTheme = book?.theme ?: 0
        isHidden = (book?.isHidden ?: 0) != 0
        showEditor = true
    }

    var savingBook by remember { mutableStateOf(false) }

    fun commitSave() {
        if (savingBook) return
        val name = nameState.text.toString().trim()
        if (name.isEmpty()) {
            onShowNotice(tr("book.manage.name"))
            return
        }
        val curId = curList.getOrNull(currencyIndex)?.id?.toInt() ?: 0
        val existing = editingBook
        savingBook = true
        scope.launch {
            try {
                if (existing == null) {
                    masterRepo.createBook(
                        name = name,
                        currencyId = curId,
                        theme = bookTheme,
                        templateId = templateIndex,
                    )
                } else {
                    masterRepo.updateBook(
                        book = existing.copy(
                            name = name,
                            currencyId = curId,
                            theme = bookTheme,
                            isHidden = if (isHidden) 1 else 0,
                        ),
                        convertDetailsIfCurrencyChanged = true,
                    )
                }
                showEditor = false
                onShowNotice(tr("common.saved"))
            } finally {
                savingBook = false
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("book.manage.title"),
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = scrollController.isScrolled,
                scrollBehavior = scrollController.scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                },
                actions = {
                    if (hiddenBooks.isNotEmpty()) {
                        TopBarIconButton(
                            onClick = { showHiddenSheet = true },
                            icon = iconHide,
                            contentDescription = tr("book.manage.hidden_entry"),
                        )
                    }
                    TopBarIconButton(
                        onClick = { openEditor(null) },
                        icon = iconAdd,
                        contentDescription = tr("book.manage.new"),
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
                        bottom = 28.dp + navBarBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        CardSection(tr("book.manage.drag_hint")) {
                            DragReorderCard(
                                items = visibleBooks,
                                itemKey = { it.id },
                                onReorder = { ordered ->
                                    scope.launch { masterRepo.reorderBooks((ordered + hiddenBooks).map { it.id }) }
                                },
                            ) { book, _ ->
                                val isCurrent = book.id == currentBookId
                                val curCode = allCurrencyById[book.currencyId]?.code ?: "CNY"
                                val count = detailCountsByBook[book.id] ?: 0
                                val summaryText = buildList {
                                    add(curCode)
                                    add(tr("book.manage.detail_count", count))
                                    if (isCurrent) add(tr("book.manage.current_badge"))
                                }.joinToString(" · ")
                                BasicComponent(
                                    title = book.name,
                                    summary = summaryText,
                                    startAction = {
                                        val keyColor = if (book.theme > 0) {
                                            KEY_COLOR_VALUES.getOrNull(book.theme - 1)?.let { Color(it) }
                                        } else {
                                            null
                                        }
                                        val usesPrimary = keyColor == null && (book.theme > 0 || isCurrent)
                                        val badgeTint = keyColor ?: if (usesPrimary) {
                                            MiuixTheme.colorScheme.primary
                                        } else {
                                            SettingsAccents.Gray
                                        }
                                        val badgeFg = when {
                                            keyColor != null -> readableOnColor(keyColor)
                                            usesPrimary -> MiuixTheme.colorScheme.onPrimary
                                            else -> Color.White
                                        }
                                        ColoredSymbolBadge(
                                            icon = iconBook,
                                            color = badgeTint,
                                            sizeDp = 34,
                                            iconSizeDp = 18,
                                            cornerDp = 10,
                                            tint = badgeFg,
                                        )
                                    },
                                    endActions = {
                                        if (isCurrent) {
                                            Icon(iconOk, null, tint = MiuixTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { openEditor(book) }) {
                                            Icon(iconEdit, tr("book.manage.edit"), modifier = Modifier.size(18.dp))
                                        }
                                    },
                                    onClick = { onSwitchBook(book.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    AppBottomSheet(
        show = showEditor,
        title = tr(if (editingBook == null) "book.manage.new" else "book.manage.edit"),
        onDismissRequest = { showEditor = false },
    ) { innerPadding ->
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.76f)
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
                state = nameState,
                label = tr("book.manage.name"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            SheetCard(insideMargin = PaddingValues(0.dp)) {
                if (curList.isNotEmpty()) {
                    AppDropdownPreference(
                        title = tr("book.manage.currency"),
                        items = curList.map { "${it.name} (${it.code})" },
                        selectedIndex = currencyIndex,
                        onSelectedIndexChange = { currencyIndex = it },
                    )
                }
                if (editingBook == null) {
                    val templateLabels = MasterDataRules.bookTemplateLabels
                    AppDropdownPreference(
                        title = tr("book.manage.template"),
                        items = templateLabels,
                        selectedIndex = templateIndex.coerceIn(0, templateLabels.lastIndex),
                        onSelectedIndexChange = { templateIndex = it },
                    )
                }
                val themeLabels = remember(com.kelsuita.starroad.data.Languages.current) {
                    listOf(tr("settings.follow_system")) + KEY_COLOR_LABELS.map { tr(it) }
                }
                AppDropdownPreference(
                    title = tr("book.manage.theme_color"),
                    items = themeLabels,
                    selectedIndex = bookTheme.coerceIn(0, themeLabels.lastIndex),
                    onSelectedIndexChange = { bookTheme = it },
                )
                if (editingBook != null) {
                    SwitchPreference(
                        title = tr("book.manage.hidden"),
                        checked = isHidden,
                        onCheckedChange = { isHidden = it },
                    )
                    BasicComponent(
                        title = tr("book.manage.cover_pick"),
                        onClick = { coverPicker.launch("image/*") },
                    )
                    val coverRel = configMap[MasterDataRules.bookCoverConfigKey(editingBook!!.id)]
                    if (!coverRel.isNullOrBlank()) {
                        BasicComponent(
                            title = tr("book.manage.cover_clear"),
                            onClick = { showClearCoverConfirm = true },
                        )
                    }
                    if ((detailCountsByBook[editingBook!!.id] ?: 0) > 0) {
                        BasicComponent(
                            title = tr("book.manage.clear_details"),
                            onClick = { showClearDetailsConfirm = true },
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (editingBook != null) {
                    TextButton(
                        text = tr("book.manage.delete"),
                        onClick = {
                            if (!MasterDataRules.canDeleteBook(books.size)) {
                                onShowNotice(tr("book.manage.cannot_delete_last"))
                            } else {
                                showDeleteConfirm = true
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error),
                    )
                }
                Button(
                    onClick = {
                        if (savingBook) return@Button
                        val name = nameState.text.toString().trim()
                        if (name.isEmpty()) {
                            onShowNotice(tr("book.manage.name"))
                            return@Button
                        }
                        val existing = editingBook
                        val newCurId = curList.getOrNull(currencyIndex)?.id?.toInt() ?: 0
                        if (existing != null && existing.currencyId != newCurId) {
                            showCurrencyChangeConfirm = true
                        } else {
                            commitSave()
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
        show = showCurrencyChangeConfirm,
        title = tr("book.manage.currency_change_title"),
        summary = tr("book.manage.currency_change_msg"),
        onConfirm = {
            showCurrencyChangeConfirm = false
            commitSave()
        },
        onDismissRequest = { showCurrencyChangeConfirm = false },
    )

    AppBottomSheet(
        show = showHiddenSheet,
        title = tr("book.manage.hidden_entry"),
        onDismissRequest = { showHiddenSheet = false },
    ) { p ->
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.56f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = p.calculateTopPadding() + 8.dp,
                    bottom = p.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (hiddenBooks.isEmpty()) {
                Text(
                    text = tr("book.manage.hidden_empty"),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                    hiddenBooks.forEach { book ->
                        val curCode = allCurrencyById[book.currencyId]?.code ?: "CNY"
                        val count = detailCountsByBook[book.id] ?: 0
                        BasicComponent(
                            title = book.name,
                            summary = "$curCode · ${tr("book.manage.detail_count", count)}",
                            startAction = {
                                ColoredSymbolBadge(iconBook, SettingsAccents.Gray, sizeDp = 32, iconSizeDp = 17, cornerDp = 9)
                            },
                            onClick = {
                                showHiddenSheet = false
                                openEditor(book)
                            },
                        )
                    }
                }
            }
        }
    }

    AppConfirmDialog(
        show = showClearCoverConfirm,
        title = tr("book.manage.cover_clear"),
        summary = tr("book.manage.cover_clear_confirm"),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            showClearCoverConfirm = false
            val book = editingBook ?: return@AppConfirmDialog
            scope.launch {
                masterRepo.setBookCoverPath(book.id, null)
                onShowNotice(tr("common.saved"))
            }
        },
        onDismissRequest = { showClearCoverConfirm = false },
    )

    AppConfirmDialog(
        show = showClearDetailsConfirm,
        title = tr("book.manage.clear_details"),
        summary = tr("book.manage.clear_details_confirm", editingBook?.name.orEmpty()),
        confirmText = tr("common.confirm"),
        destructive = true,
        onConfirm = {
            showClearDetailsConfirm = false
            val id = editingBook?.id ?: return@AppConfirmDialog
            scope.launch {
                masterRepo.clearBookDetails(id)
                onShowNotice(tr("book.manage.clear_details_done"))
            }
        },
        onDismissRequest = { showClearDetailsConfirm = false },
    )

    AppConfirmDialog(
        show = showDeleteConfirm,
        title = tr("book.manage.delete"),
        summary = tr("book.manage.delete_confirm"),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            showDeleteConfirm = false
            val id = editingBook?.id ?: return@AppConfirmDialog
            scope.launch {
                val ok = masterRepo.softDeleteBook(id)
                if (!ok) {
                    onShowNotice(tr("book.manage.cannot_delete_last"))
                } else {
                    showEditor = false
                    onShowNotice(tr("common.deleted"))
                }
            }
        },
        onDismissRequest = { showDeleteConfirm = false },
    )
}

internal suspend fun copyCoverToPrivateStorage(context: Context, uri: Uri, bookId: Long): String? =
    withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "covers").apply { mkdirs() }
            val file = File(dir, "book_${bookId}_${System.currentTimeMillis()}.jpg")
            val input = if (uri.scheme == "file") {
                uri.path?.let { File(it).inputStream() }
            } else {
                context.contentResolver.openInputStream(uri)
            }
            input?.use { stream ->
                file.outputStream().use { output -> stream.copyTo(output) }
            } ?: return@withContext null
            if (uri.scheme == "file") {
                uri.path?.let { path ->
                    val source = File(path)
                    if (source.parentFile?.name == "cover_crop") source.delete()
                }
            }
            "covers/${file.name}"
        }.getOrNull()
    }
