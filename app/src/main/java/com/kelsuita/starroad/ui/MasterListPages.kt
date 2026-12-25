package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.StarroadApplication
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.MemberEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.repo.MasterDataRepository
import com.kelsuita.starroad.data.repo.MasterDataRules
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.sync.CurrencyRateConfig
import com.kelsuita.starroad.sync.CurrencyRateService
import com.kelsuita.starroad.sync.CurrencyRateSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.platform.LocalContext
import top.yukonga.miuix.kmp.preference.ArrowPreference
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
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun TagManagePage(
    bookId: Long,
    tags: List<TagEntity>,
    masterRepo: MasterDataRepository,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TagEntity?>(null) }
    val nameState = rememberTextFieldState()
    var colorIdx by remember { mutableIntStateOf(1) }
    var isMark by remember { mutableStateOf(false) }

    fun openEdit(tag: TagEntity?) {
        editing = tag
        nameState.setTextAndPlaceCursorAtEnd(tag?.name.orEmpty())
        colorIdx = (tag?.color ?: 1).coerceIn(0, 7)
        isMark = (tag?.isMark ?: 0) != 0
        showEditor = true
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
                navigationIcon = { TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back")) },
                actions = { TopBarIconButton(onClick = { openEdit(null) }, icon = iconAdd, contentDescription = tr("master.tag.new"), tint = MiuixTheme.colorScheme.onSurface) },
            )
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)) {
            CenteredContentBox {
                LazyColumn(
                    state = scrollController.listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = innerPadding.calculateTopPadding() + 8.dp, bottom = 28.dp + navBarBottomPadding()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (tags.isEmpty()) {
                        item { Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(16.dp)) { Text(tr("picker.empty"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary) } }
                    } else {
                        item {
                            CardSection(tr("master.drag_hint")) {
                                DragReorderCard(tags, { it.id }, { ordered -> scope.launch { masterRepo.reorderTags(ordered.map { it.id }) } }) { tag, _ ->
                                    BasicComponent(
                                        title = tag.name,
                                        startAction = { ColoredSymbolBadge(iconTags, categoryBadgeColor(tag.color), 30, 16, 8) },
                                        endActions = { Icon(iconDragHandle, null, tint = MiuixTheme.colorScheme.onSurfaceVariantActions) },
                                        onClick = { openEdit(tag) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    AppBottomSheet(showEditor, tr(if (editing == null) "master.tag.new" else "master.tag.edit"), { showEditor = false }) { p ->
        Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTextField(nameState, label = tr("master.tag.name"), useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth())
            ColorSwatchRow(colorIdx) { colorIdx = it }
            SheetCard(insideMargin = PaddingValues(0.dp)) {
                SwitchPreference(
                    title = tr("master.tag.star"),
                    checked = isMark,
                    onCheckedChange = { isMark = it },
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (editing != null) {
                    TextButton(tr("common.delete"), {
                        val target = editing ?: return@TextButton
                        scope.launch { masterRepo.softDeleteTag(target.id); showEditor = false; onShowNotice(tr("common.deleted")) }
                    }, Modifier.weight(1f), colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error))
                }
                Button(onClick = {
                    val name = nameState.text.toString().trim()
                    if (name.isEmpty()) return@Button
                    val entity = (editing ?: TagEntity(bookId = bookId, name = name)).copy(name = name, color = colorIdx, isMark = if (isMark) 1 else 0)
                    scope.launch { masterRepo.saveTag(entity); showEditor = false; onShowNotice(tr("common.saved")) }
                }, Modifier.weight(1f), colors = ButtonDefaults.buttonColorsPrimary()) {
                    Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                }
            }
        }
    }
}

@Composable
internal fun ShopManagePage(
    bookId: Long,
    shops: List<ShopEntity>,
    masterRepo: MasterDataRepository,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ShopEntity?>(null) }
    val nameState = rememberTextFieldState()

    fun openEdit(shop: ShopEntity?) {
        editing = shop
        nameState.setTextAndPlaceCursorAtEnd(shop?.name.orEmpty())
        showEditor = true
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
                navigationIcon = { TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back")) },
                actions = { TopBarIconButton(onClick = { openEdit(null) }, icon = iconAdd, contentDescription = tr("master.shop.new"), tint = MiuixTheme.colorScheme.onSurface) },
            )
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)) {
            CenteredContentBox {
                LazyColumn(
                    state = scrollController.listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = innerPadding.calculateTopPadding() + 8.dp, bottom = 28.dp + navBarBottomPadding()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (shops.isEmpty()) {
                        item { Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(16.dp)) { Text(tr("picker.empty"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary) } }
                    } else {
                        item {
                            CardSection(tr("master.drag_hint")) {
                                DragReorderCard(shops, { it.id }, { ordered -> scope.launch { masterRepo.reorderShops(ordered.map { it.id }) } }) { shop, _ ->
                                    BasicComponent(
                                        title = shop.name,
                                        startAction = { ColoredSymbolBadge(iconStore, SettingsAccents.Orange, 30, 16, 8) },
                                        endActions = { Icon(iconDragHandle, null, tint = MiuixTheme.colorScheme.onSurfaceVariantActions) },
                                        onClick = { openEdit(shop) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    AppBottomSheet(showEditor, tr(if (editing == null) "master.shop.new" else "master.shop.edit"), { showEditor = false }) { p ->
        Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTextField(nameState, label = tr("master.shop.name"), useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (editing != null) {
                    TextButton(tr("common.delete"), {
                        val target = editing ?: return@TextButton
                        scope.launch { masterRepo.softDeleteShop(target.id); showEditor = false; onShowNotice(tr("common.deleted")) }
                    }, Modifier.weight(1f), colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error))
                }
                Button(onClick = {
                    val name = nameState.text.toString().trim()
                    if (name.isEmpty()) return@Button
                    val entity = (editing ?: ShopEntity(bookId = bookId, name = name)).copy(name = name)
                    scope.launch { masterRepo.saveShop(entity); showEditor = false; onShowNotice(tr("common.saved")) }
                }, Modifier.weight(1f), colors = ButtonDefaults.buttonColorsPrimary()) {
                    Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                }
            }
        }
    }
}

@Composable
internal fun MemberManagePage(
    bookId: Long,
    members: List<MemberEntity>,
    masterRepo: MasterDataRepository,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MemberEntity?>(null) }
    val nameState = rememberTextFieldState()

    fun openEdit(m: MemberEntity?) {
        editing = m
        nameState.setTextAndPlaceCursorAtEnd(m?.name.orEmpty())
        showEditor = true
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
                navigationIcon = { TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back")) },
                actions = { TopBarIconButton(onClick = { openEdit(null) }, icon = iconAdd, contentDescription = tr("master.member.new"), tint = MiuixTheme.colorScheme.onSurface) },
            )
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)) {
            CenteredContentBox {
                LazyColumn(
                    state = scrollController.listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = innerPadding.calculateTopPadding() + 8.dp, bottom = 28.dp + navBarBottomPadding()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        CardSection(tr("master.drag_hint")) {
                            DragReorderCard(members, { it.id }, { ordered -> scope.launch { masterRepo.reorderMembers(ordered.map { it.id }) } }) { member, _ ->
                                BasicComponent(
                                    title = member.name,
                                    summary = if (member.isDefault != 0) tr("master.member.default_badge") else null,
                                    startAction = { ColoredSymbolBadge(iconMembers, SettingsAccents.Teal, 30, 16, 8) },
                                    endActions = { Icon(iconDragHandle, null, tint = MiuixTheme.colorScheme.onSurfaceVariantActions) },
                                    onClick = { openEdit(member) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    AppBottomSheet(showEditor, tr(if (editing == null) "master.member.new" else "master.member.edit"), { showEditor = false }) { p ->
        Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTextField(nameState, label = tr("master.member.name"), useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val m = editing
                if (m != null && MasterDataRules.canDeleteMember(m)) {
                    TextButton(tr("common.delete"), {
                        scope.launch { masterRepo.softDeleteMember(m.id); showEditor = false; onShowNotice(tr("common.deleted")) }
                    }, Modifier.weight(1f), colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error))
                }
                Button(onClick = {
                    val name = nameState.text.toString().trim()
                    if (name.isEmpty()) return@Button
                    val entity = (editing ?: MemberEntity(bookId = bookId, name = name)).copy(name = name)
                    scope.launch { masterRepo.saveMember(entity); showEditor = false; onShowNotice(tr("common.saved")) }
                }, Modifier.weight(1f), colors = ButtonDefaults.buttonColorsPrimary()) {
                    Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                }
            }
        }
    }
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
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CurrencyEntity?>(null) }
    val codeState = rememberTextFieldState()
    val nameState = rememberTextFieldState()
    val rateState = rememberTextFieldState()
    var enabledInPicker by remember { mutableStateOf(true) }

    var rateConfig by remember { mutableStateOf(CurrencyRateService.loadConfig(context)) }
    var syncingRates by remember { mutableStateOf(false) }
    var showMastercardSheet by remember { mutableStateOf(false) }
    val mcKeyState = rememberTextFieldState(rateConfig.mastercardConsumerKey)
    val mcPemState = rememberTextFieldState(rateConfig.mastercardPrivateKeyPem)
    var mcSandbox by remember { mutableStateOf(rateConfig.mastercardSandbox) }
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
                onShowNotice("更新汇率失败：${res.errorMessage}")
            } else {
                onShowNotice("已更新 ${res.updatedCount} 种币种汇率")
            }
        }
    }

    val enabledCurrencies = remember(currencies) {
        currencies.filter { it.id == 0L || it.isUsed != 0 }
    }
    val disabledCurrencies = remember(currencies) {
        currencies.filter { it.id != 0L && it.isUsed == 0 }
    }

    fun openEdit(cur: CurrencyEntity?) {
        editing = cur
        codeState.setTextAndPlaceCursorAtEnd(cur?.code.orEmpty())
        nameState.setTextAndPlaceCursorAtEnd(cur?.name.orEmpty())
        rateState.setTextAndPlaceCursorAtEnd(cur?.rate?.toString().orEmpty())
        enabledInPicker = cur == null || cur.id == 0L || cur.isUsed != 0
        showEditor = true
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
                navigationIcon = { TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back")) },
                actions = {
                    TopBarIconButton(onClick = ::syncNow, icon = iconRefresh, contentDescription = "更新汇率", tint = MiuixTheme.colorScheme.onSurface)
                    TopBarIconButton(onClick = { openEdit(null) }, icon = iconAdd, contentDescription = tr("master.currency.new"), tint = MiuixTheme.colorScheme.onSurface)
                },
            )
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)) {
            CenteredContentBox {
                LazyColumn(
                    state = scrollController.listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = innerPadding.calculateTopPadding() + 8.dp, bottom = 28.dp + navBarBottomPadding()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        CardSection("联网汇率更新") {
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                SwitchPreference(
                                    title = "自动联网更新汇率",
                                    summary = "开启后每 12 小时自动拉取一次最新汇率",
                                    checked = rateConfig.autoUpdateEnabled,
                                    onCheckedChange = { checked ->
                                        val next = rateConfig.copy(autoUpdateEnabled = checked)
                                        CurrencyRateService.saveConfig(context, next)
                                        rateConfig = next
                                    },
                                )
                                AppDropdownPreference(
                                    title = "汇率数据源",
                                    items = listOf("公开汇率 (open.er-api.com)", "万事达官方 API (Mastercard)"),
                                    selectedIndex = rateConfig.source.id,
                                    onSelectedIndexChange = { idx ->
                                        val next = rateConfig.copy(source = CurrencyRateSource.fromId(idx))
                                        CurrencyRateService.saveConfig(context, next)
                                        rateConfig = next
                                    },
                                )
                                if (rateConfig.source == CurrencyRateSource.MASTERCARD) {
                                    ArrowPreference(
                                        title = "万事达 API 凭据配置",
                                        summary = if (rateConfig.mastercardConsumerKey.isNotBlank() && rateConfig.mastercardPrivateKeyPem.isNotBlank()) {
                                            "已配置 Consumer Key 与 RSA 私钥"
                                        } else {
                                            "需填写 Consumer Key 与 PKCS#8 PEM 私钥"
                                        },
                                        onClick = {
                                            mcKeyState.setTextAndPlaceCursorAtEnd(rateConfig.mastercardConsumerKey)
                                            mcPemState.setTextAndPlaceCursorAtEnd(rateConfig.mastercardPrivateKeyPem)
                                            mcSandbox = rateConfig.mastercardSandbox
                                            showMastercardSheet = true
                                        },
                                    )
                                }
                                BasicComponent(
                                    title = if (syncingRates) "正在更新汇率…" else "立即更新汇率",
                                    summary = if (rateConfig.lastUpdatedMs > 0L) {
                                        "上次更新：${rateTimeFmt.format(Date(rateConfig.lastUpdatedMs))}"
                                    } else {
                                        "尚未联网更新"
                                    },
                                    onClick = ::syncNow,
                                )
                            }
                        }
                    }
                    item {
                        CardSection(tr("master.currency.enabled_section")) {
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                enabledCurrencies.forEach { cur ->
                                    BasicComponent(
                                        title = "${cur.name} (${cur.code})",
                                        summary = if (cur.isCustom == 0) tr("master.currency.builtin") else null,
                                        endActions = {
                                            Text("${cur.rate}", style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                        },
                                        onClick = { openEdit(cur) },
                                    )
                                }
                            }
                        }
                    }
                    if (disabledCurrencies.isNotEmpty()) {
                        item {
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

    AppBottomSheet(showEditor, tr(if (editing == null) "master.currency.new" else "master.currency.edit"), { showEditor = false }) { p ->
        val builtIn = editing?.isCustom == 0
        val isCny = editing?.id == 0L
        Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SheetTextField(codeState, label = tr("master.currency.code"), enabled = !builtIn, useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth())
            SheetTextField(nameState, label = tr("master.currency.name"), enabled = !builtIn, useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth())
            SheetTextField(rateState, label = tr("master.currency.rate"), enabled = !isCny, useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth())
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
                    TextButton(tr("common.delete"), {
                        scope.launch { masterRepo.softDeleteCurrency(c.id); showEditor = false; onShowNotice(tr("common.deleted")) }
                    }, Modifier.weight(1f), colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error))
                }
                Button(onClick = {
                    val code = codeState.text.toString().trim()
                    val name = nameState.text.toString().trim()
                    val rate = rateState.text.toString().toDoubleOrNull() ?: 1.0
                    if ((code.isEmpty() || name.isEmpty()) && !builtIn) return@Button
                    scope.launch {
                        masterRepo.saveCurrency(code, name, rate, editing, isUsed = if (isCny) true else enabledInPicker)
                        showEditor = false
                        onShowNotice(tr("common.saved"))
                    }
                }, Modifier.weight(1f), colors = ButtonDefaults.buttonColorsPrimary()) {
                    Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                }
            }
        }
    }

    AppBottomSheet(
        show = showMastercardSheet,
        title = "万事达官方 API 凭据",
        onDismissRequest = { showMastercardSheet = false },
    ) { p ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = p.calculateTopPadding() + 8.dp, bottom = p.calculateBottomPadding() + 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetTextField(
                state = mcKeyState,
                label = "Consumer Key",
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            SheetTextField(
                state = mcPemState,
                label = "RSA 私钥 (PKCS#8 PEM 内容)",
                useLabelAsPlaceholder = true,
                modifier = Modifier.fillMaxWidth(),
            )
            SheetCard(insideMargin = PaddingValues(0.dp)) {
                SwitchPreference(
                    title = "使用 Sandbox 测试环境",
                    checked = mcSandbox,
                    onCheckedChange = { mcSandbox = it },
                )
            }
            Button(
                onClick = {
                    val next = rateConfig.copy(
                        mastercardConsumerKey = mcKeyState.text.toString().trim(),
                        mastercardPrivateKeyPem = mcPemState.text.toString().trim(),
                        mastercardSandbox = mcSandbox,
                    )
                    CurrencyRateService.saveConfig(context, next)
                    rateConfig = next
                    showMastercardSheet = false
                    onShowNotice(tr("common.saved"))
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
            }
        }
    }
}
