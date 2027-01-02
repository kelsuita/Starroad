package com.kelsuita.starroad.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kelsuita.starroad.auto.A11yRule
import com.kelsuita.starroad.auto.A11yRuleRepository
import com.kelsuita.starroad.auto.AutoAssetManager
import com.kelsuita.starroad.auto.AutoAssetRule
import com.kelsuita.starroad.auto.AutoConfirmActivity
import com.kelsuita.starroad.auto.AutoDraftEntry
import com.kelsuita.starroad.auto.AutoDraftManager
import com.kelsuita.starroad.auto.AutoLogEntry
import com.kelsuita.starroad.auto.AutoMemoryRecord
import com.kelsuita.starroad.auto.AutoMemoryStore
import com.kelsuita.starroad.auto.AutoPackageBridge
import com.kelsuita.starroad.auto.AutoTrackConfig
import com.kelsuita.starroad.auto.AutoTrackLogManager
import com.kelsuita.starroad.auto.FieldSelector
import com.kelsuita.starroad.auto.vector.BgeEmbedder
import com.kelsuita.starroad.auto.vector.CategoryPrediction
import com.kelsuita.starroad.auto.vector.CategoryVectorEngine
import com.kelsuita.starroad.auto.vector.PresetHeadClassifier
import com.kelsuita.starroad.auto.vector.VectorConfig
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.HomeMetric
import com.kelsuita.starroad.domain.Money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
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
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollHorizontal
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun AutoAccountingPage(
    database: StarroadDatabase,
    books: List<BookEntity>,
    accounts: Flow<List<AccountEntity>>,
    smallCategories: List<CategorySmallEntity>,
    shops: List<ShopEntity>,
    onOpenDraftBox: (() -> Unit)? = null,
    onOpenKeepAliveGuide: (() -> Unit)? = null,
    onEditDetail: ((Long) -> Unit)? = null,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val statusGreen = if (pageBackground.luminance() < 0.5f) Color(0xFF4CD97B) else Color(0xFF15803D)
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()

    val activeAccounts by accounts.collectAsState(initial = emptyList())
    val allCurrencies by remember(database) {
        database.currencyDao().observeActive()
    }.collectAsState(initial = emptyList())
    val currencyCodes = remember(allCurrencies) {
        allCurrencies.associate { it.id.toInt() to it.code }
    }
    val learnedCount by remember(database) {
        database.categoryVectorDao().observeCount(VectorConfig.MODEL_VERSION)
    }.collectAsState(initial = 0)

    var a11yRunning by remember { mutableStateOf(AutoTrackConfig.isAccessibilityServiceEnabled(context)) }
    var overlayGranted by remember { mutableStateOf(AutoTrackConfig.isOverlayPermissionGranted(context)) }
    var batteryIgnored by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }
    var autoEnabled by remember { mutableStateOf(AutoTrackConfig.isEnabled(context)) }
    var silentDefault by remember { mutableStateOf(AutoTrackConfig.isSilentSaveDefault(context)) }
    var startupCheck by remember { mutableStateOf(AutoTrackConfig.isStartupA11yCheckEnabled(context)) }
    var showCommonCategory by remember { mutableStateOf(AutoTrackConfig.isShowCommonCategoryEnabled(context)) }
    var smallDiscountTolerance by remember { mutableStateOf(AutoTrackConfig.isSmallDiscountToleranceEnabled(context)) }
    var wechatClones by remember { mutableStateOf(AutoTrackConfig.wechatClonePackages(context)) }
    var autoAssetEnabled by remember { mutableStateOf(AutoTrackConfig.isAutoAssetEnabled(context)) }
    var dedupEnabled by remember { mutableStateOf(AutoTrackConfig.isDedupEnabled(context)) }
    var dedupWindowMin by remember { mutableIntStateOf(AutoTrackConfig.dedupWindowMinutes(context)) }
    var repeatShowEdit by remember { mutableStateOf(AutoTrackConfig.isRepeatShowEditEnabled(context)) }
    var logEnabled by remember { mutableStateOf(AutoTrackConfig.isLogEnabled(context)) }
    var keepAliveNotif by remember { mutableStateOf(AutoTrackConfig.isKeepAliveNotificationEnabled(context)) }
    var keepAliveSlot1 by remember { mutableIntStateOf(AutoTrackConfig.keepAliveNotifSlot1(context)) }
    var keepAliveSlot2 by remember { mutableIntStateOf(AutoTrackConfig.keepAliveNotifSlot2(context)) }
    var keepAliveClickAction by remember { mutableIntStateOf(AutoTrackConfig.keepAliveNotifClickAction(context)) }
    var keepAliveShowRecord by remember { mutableStateOf(AutoTrackConfig.isKeepAliveShowRecordButton(context)) }
    var keepAliveShowTemplate by remember { mutableStateOf(AutoTrackConfig.isKeepAliveShowTemplateButton(context)) }
    var keepAliveBookId by remember { mutableLongStateOf(AutoTrackConfig.keepAliveNotifBookId(context)) }
    var keepAlivePixel by remember { mutableStateOf(AutoTrackConfig.isKeepAlivePixelEnabled(context)) }
    var autoChannelTag by remember { mutableStateOf(AutoTrackConfig.isAutoChannelTagEnabled(context)) }
    var defaultAccountId by remember { mutableLongStateOf(AutoTrackConfig.defaultAccountId(context)) }
    var defaultExpenseSmallId by remember { mutableLongStateOf(AutoTrackConfig.defaultExpenseSmallId(context)) }
    var defaultIncomeSmallId by remember { mutableLongStateOf(AutoTrackConfig.defaultIncomeSmallId(context)) }

    var vecEnabled by remember { mutableStateOf(VectorConfig.isEnabled(context)) }
    var vecSub by remember { mutableStateOf(VectorConfig.predictSubEnabled(context)) }
    var vecPreset by remember { mutableStateOf(VectorConfig.isPresetSeedEnabled(context)) }
    var vecLearnLocal by remember { mutableStateOf(VectorConfig.learnLocalTx(context)) }
    var vecLearnBg by remember { mutableStateOf(VectorConfig.learnBackgroundSave(context)) }
    var vecReady by remember { mutableStateOf(VectorConfig.isModelReady(context)) }

    var rules by remember { mutableStateOf(A11yRuleRepository.loadRules(context)) }
    var assetRules by remember { mutableStateOf(AutoAssetManager.getRules(context)) }
    var logs by remember { mutableStateOf<List<AutoLogEntry>>(emptyList()) }
    var drafts by remember { mutableStateOf(AutoDraftManager.loadAll(context)) }
    var memories by remember { mutableStateOf(AutoMemoryStore.loadAll(context)) }
    var autoSavedDetails by remember { mutableStateOf<List<com.kelsuita.starroad.data.db.DetailEntity>>(emptyList()) }

    var showRulesSheet by remember { mutableStateOf(false) }
    var showAddRuleSheet by remember { mutableStateOf(false) }
    var showAssetRulesSheet by remember { mutableStateOf(false) }
    var showLogsSheet by remember { mutableStateOf(false) }
    var showVectorSheet by remember { mutableStateOf(false) }
    var showDraftsSheet by remember { mutableStateOf(false) }
    var showMemoriesSheet by remember { mutableStateOf(false) }
    var showAutoSavedSheet by remember { mutableStateOf(false) }
    var showWeChatCloneSheet by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                a11yRunning = AutoTrackConfig.isAccessibilityServiceEnabled(context)
                overlayGranted = AutoTrackConfig.isOverlayPermissionGranted(context)
                batteryIgnored = isIgnoringBatteryOptimizations(context)
                vecReady = VectorConfig.isModelReady(context)
                drafts = AutoDraftManager.loadAll(context)
                memories = AutoMemoryStore.loadAll(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val dedupOptions = remember { listOf(1, 3, 5, 10, 15, 30) }
    val enabledRuleCount = remember(rules) { rules.count { it.enabled } }
    val builtInRuleCount = remember(rules) { rules.count { it.isBuiltIn } }
    val customRuleCount = remember(rules) { rules.count { !it.isBuiltIn } }

    fun openAccessibilitySettings() {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }.onFailure {
            onShowNotice(tr("auto.open_a11y_failed"))
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("more.auto_accounting"),
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = scrollController.isScrolled,
                scrollBehavior = scrollController.scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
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
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection)
                        .imePadding(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp + navBarBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "sec_health") {
                        CardSection(tr("auto.health.section")) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    AutoHealthPill(
                                        label = tr("auto.health.a11y"),
                                        ok = a11yRunning,
                                        okColor = statusGreen,
                                        onClick = ::openAccessibilitySettings,
                                        modifier = Modifier.weight(1f),
                                    )
                                    AutoHealthPill(
                                        label = tr("auto.health.overlay"),
                                        ok = overlayGranted,
                                        okColor = statusGreen,
                                        onClick = {
                                            if (!AutoTrackConfig.openOverlayPermissionSettings(context)) {
                                                onShowNotice(tr("auto.open_overlay_failed"))
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    AutoHealthPill(
                                        label = tr("auto.health.battery"),
                                        ok = batteryIgnored,
                                        okColor = statusGreen,
                                        onClick = { openBatteryOptimizationSettings(context) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    AutoHealthPill(
                                        label = tr("auto.health.notif"),
                                        ok = keepAliveNotif,
                                        okColor = statusGreen,
                                        onClick = {
                                            val next = !keepAliveNotif
                                            AutoTrackConfig.setKeepAliveNotificationEnabled(context, next)
                                            keepAliveNotif = next
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (onOpenKeepAliveGuide != null) {
                                    ArrowPreference(
                                        title = tr("auto.guide.entry_title"),
                                        summary = tr("auto.guide.entry_summary"),
                                        onClick = onOpenKeepAliveGuide,
                                    )
                                }
                            }
                        }
                    }

                    item(key = "sec_a11y") {
                        CardSection(tr("auto.section_a11y")) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                ArrowPreference(
                                    title = tr("auto.a11y_status"),
                                    summary = if (a11yRunning) tr("auto.a11y_running") else tr("auto.a11y_stopped"),
                                    endActions = {
                                        Text(
                                            text = if (a11yRunning) tr("auto.status_on") else tr("auto.status_off"),
                                            style = MiuixTheme.textStyles.body2,
                                            color = if (a11yRunning) statusGreen else MiuixTheme.colorScheme.error,
                                        )
                                    },
                                    onClick = ::openAccessibilitySettings,
                                )
                                ArrowPreference(
                                    title = tr("auto.overlay_permission"),
                                    summary = if (overlayGranted) tr("auto.overlay_granted") else tr("auto.overlay_denied"),
                                    endActions = {
                                        Text(
                                            text = if (overlayGranted) tr("auto.status_granted") else tr("auto.status_denied"),
                                            style = MiuixTheme.textStyles.body2,
                                            color = if (overlayGranted) statusGreen else MiuixTheme.colorScheme.error,
                                        )
                                    },
                                    onClick = {
                                        if (!AutoTrackConfig.openOverlayPermissionSettings(context)) {
                                            onShowNotice(tr("auto.open_overlay_failed"))
                                        }
                                    },
                                )
                                SwitchPreference(
                                    title = tr("auto.enable_master"),
                                    summary = tr("auto.enable_master_summary"),
                                    checked = autoEnabled,
                                    onCheckedChange = { checked ->
                                        AutoTrackConfig.setEnabled(context, checked)
                                        autoEnabled = checked
                                        if (checked) {
                                            if (!a11yRunning) {
                                                openAccessibilitySettings()
                                            } else if (!overlayGranted) {
                                                AutoTrackConfig.openOverlayPermissionSettings(context)
                                            }
                                        }
                                    },
                                )
                                SwitchPreference(
                                    title = tr("auto.silent_save"),
                                    summary = tr("auto.silent_save_summary"),
                                    checked = silentDefault,
                                    onCheckedChange = {
                                        AutoTrackConfig.setSilentSaveDefault(context, it)
                                        silentDefault = it
                                    },
                                )
                                SwitchPreference(
                                    title = tr("auto.startup_check_pref"),
                                    summary = tr("auto.startup_check_pref_summary"),
                                    checked = startupCheck,
                                    onCheckedChange = {
                                        AutoTrackConfig.setStartupA11yCheckEnabled(context, it)
                                        startupCheck = it
                                    },
                                )
                                SwitchPreference(
                                    title = tr("auto.show_common_category"),
                                    summary = tr("auto.show_common_category_summary"),
                                    checked = showCommonCategory,
                                    onCheckedChange = {
                                        AutoTrackConfig.setShowCommonCategoryEnabled(context, it)
                                        showCommonCategory = it
                                    },
                                )
                                val unreadDrafts = drafts.count { !it.isRead }
                                ArrowPreference(
                                    title = tr("auto.draft_box"),
                                    summary = if (unreadDrafts > 0) {
                                        tr("auto.draft_box_unread_summary", drafts.size, unreadDrafts)
                                    } else {
                                        tr("auto.draft_box_summary", drafts.size)
                                    },
                                    onClick = {
                                        if (onOpenDraftBox != null) {
                                            onOpenDraftBox()
                                        } else {
                                            drafts = AutoDraftManager.loadAll(context)
                                            showDraftsSheet = true
                                        }
                                    },
                                )
                                ArrowPreference(
                                    title = tr("auto.saved_details"),
                                    summary = tr("auto.saved_details_summary"),
                                    onClick = {
                                        scope.launch(Dispatchers.IO) {
                                            val list = database.detailDao().getAllActive()
                                                .filter { it.source == 1 }
                                                .sortedByDescending { it.timeMs }
                                                .take(50)
                                            withContext(Dispatchers.Main) {
                                                autoSavedDetails = list
                                                showAutoSavedSheet = true
                                            }
                                        }
                                    },
                                )
                                SwitchPreference(
                                    title = tr("auto.keepalive_notif"),
                                    summary = tr("auto.keepalive_notif_summary"),
                                    checked = keepAliveNotif,
                                    onCheckedChange = {
                                        AutoTrackConfig.setKeepAliveNotificationEnabled(context, it)
                                        keepAliveNotif = it
                                    },
                                )
                                MiuixExpandableContent(
                                    expanded = keepAliveNotif,
                                    showDividers = LocalOptionCardDividers.current,
                                ) {
                                    SwitchPreference(
                                        title = tr("auto.keepalive_show_record"),
                                        checked = keepAliveShowRecord,
                                        onCheckedChange = {
                                            AutoTrackConfig.setKeepAliveShowRecordButton(context, it)
                                            keepAliveShowRecord = it
                                        },
                                    )
                                    SwitchPreference(
                                        title = tr("auto.keepalive_show_template"),
                                        checked = keepAliveShowTemplate,
                                        onCheckedChange = {
                                            AutoTrackConfig.setKeepAliveShowTemplateButton(context, it)
                                            keepAliveShowTemplate = it
                                        },
                                    )
                                    val keepAliveBooks = remember(books) { books.filter { it.isDeleted == 0 } }
                                    val keepAliveBookChoices = remember(keepAliveBooks, com.kelsuita.starroad.data.Languages.current) {
                                        buildList {
                                            add(AutoTrackConfig.NOTIFY_BOOK_CURRENT to tr("auto.keepalive_book_current"))
                                            keepAliveBooks.forEach { add(it.id to it.name) }
                                        }
                                    }
                                    AppDropdownPreference(
                                        title = tr("auto.keepalive_book"),
                                        summary = tr("auto.keepalive_book_summary"),
                                        items = keepAliveBookChoices.map { it.second },
                                        selectedIndex = keepAliveBookChoices
                                            .indexOfFirst { it.first == keepAliveBookId }
                                            .coerceAtLeast(0),
                                        onSelectedIndexChange = { idx ->
                                            val chosen = keepAliveBookChoices.getOrNull(idx)?.first
                                                ?: AutoTrackConfig.NOTIFY_BOOK_CURRENT
                                            keepAliveBookId = chosen
                                            AutoTrackConfig.setKeepAliveNotifBookId(context, chosen)
                                        },
                                    )
                                    val visibleNotifAccounts = remember(activeAccounts) {
                                        activeAccounts.filter { it.isDeleted == 0 }
                                    }
                                    KeepAliveSlotPreference(
                                        title = tr("auto.keepalive_slot1"),
                                        slot = keepAliveSlot1,
                                        accounts = visibleNotifAccounts,
                                        onSlotChange = { chosen ->
                                            keepAliveSlot1 = chosen
                                            AutoTrackConfig.setKeepAliveNotifSlot1(context, chosen)
                                        },
                                        onShowNotice = onShowNotice,
                                    )
                                    KeepAliveSlotPreference(
                                        title = tr("auto.keepalive_slot2"),
                                        slot = keepAliveSlot2,
                                        accounts = visibleNotifAccounts,
                                        onSlotChange = { chosen ->
                                            keepAliveSlot2 = chosen
                                            AutoTrackConfig.setKeepAliveNotifSlot2(context, chosen)
                                        },
                                        onShowNotice = onShowNotice,
                                    )
                                    val clickActionLabels = listOf(
                                        tr("auto.keepalive_click_tap_open_icon_toggle"),
                                        tr("auto.keepalive_click_tap_toggle_icon_open"),
                                        tr("auto.keepalive_click_open_only"),
                                        tr("auto.keepalive_click_record"),
                                    )
                                    AppDropdownPreference(
                                        title = tr("auto.keepalive_click_action"),
                                        items = clickActionLabels,
                                        selectedIndex = keepAliveClickAction
                                            .coerceIn(0, AutoTrackConfig.NOTIFY_CLICK_RECORD),
                                        onSelectedIndexChange = { idx ->
                                            keepAliveClickAction = idx
                                            AutoTrackConfig.setKeepAliveNotifClickAction(context, idx)
                                        },
                                    )
                                }
                                SwitchPreference(
                                    title = tr("auto.keepalive_pixel"),
                                    summary = tr("auto.keepalive_pixel_summary"),
                                    checked = keepAlivePixel,
                                    onCheckedChange = {
                                        AutoTrackConfig.setKeepAlivePixelEnabled(context, it)
                                        keepAlivePixel = it
                                    },
                                )
                                ArrowPreference(
                                    title = tr("auto.rules_manage"),
                                    summary = tr("auto.rules_summary", builtInRuleCount, customRuleCount, enabledRuleCount),
                                    onClick = {
                                        rules = A11yRuleRepository.loadRules(context)
                                        showRulesSheet = true
                                    },
                                )
                                ArrowPreference(
                                    title = tr("auto.wechat_clones_title"),
                                    summary = if (wechatClones.isEmpty()) {
                                        tr("auto.wechat_clones_empty")
                                    } else {
                                        tr("auto.wechat_clones_count", wechatClones.size)
                                    },
                                    onClick = { showWeChatCloneSheet = true },
                                )
                                SwitchPreference(
                                    title = tr("auto.asset_match"),
                                    summary = tr("auto.asset_match_summary"),
                                    checked = autoAssetEnabled,
                                    onCheckedChange = {
                                        AutoTrackConfig.setAutoAssetEnabled(context, it)
                                        autoAssetEnabled = it
                                    },
                                )
                                ArrowPreference(
                                    title = tr("auto.asset_rules"),
                                    summary = tr("auto.asset_rules_count", assetRules.size),
                                    onClick = {
                                        assetRules = AutoAssetManager.getRules(context)
                                        showAssetRulesSheet = true
                                    },
                                )
                                SwitchPreference(
                                    title = tr("auto.dedup"),
                                    summary = tr("auto.dedup_summary"),
                                    checked = dedupEnabled,
                                    onCheckedChange = {
                                        AutoTrackConfig.setDedupEnabled(context, it)
                                        dedupEnabled = it
                                    },
                                )
                                MiuixExpandableContent(
                                    expanded = dedupEnabled,
                                    showDividers = LocalOptionCardDividers.current,
                                ) {
                                    AppDropdownPreference(
                                        title = tr("auto.dedup_window"),
                                        items = dedupOptions.map { tr("auto.dedup_minutes", it) },
                                        selectedIndex = dedupOptions.indexOf(dedupWindowMin).coerceAtLeast(0),
                                        onSelectedIndexChange = { idx ->
                                            val m = dedupOptions[idx]
                                            AutoTrackConfig.setDedupWindowMinutes(context, m)
                                            dedupWindowMin = m
                                        },
                                    )
                                    SwitchPreference(
                                        title = tr("auto.repeat_edit"),
                                        summary = tr("auto.repeat_edit_summary"),
                                        checked = repeatShowEdit,
                                        onCheckedChange = {
                                            AutoTrackConfig.setRepeatShowEditEnabled(context, it)
                                            repeatShowEdit = it
                                        },
                                    )
                                    SwitchPreference(
                                        title = tr("auto.small_discount_tolerance"),
                                        summary = tr("auto.small_discount_tolerance_summary"),
                                        checked = smallDiscountTolerance,
                                        onCheckedChange = {
                                            AutoTrackConfig.setSmallDiscountToleranceEnabled(context, it)
                                            smallDiscountTolerance = it
                                        },
                                    )
                                }
                                SwitchPreference(
                                    title = tr("auto.node_log"),
                                    summary = tr("auto.node_log_summary"),
                                    checked = logEnabled,
                                    onCheckedChange = {
                                        AutoTrackConfig.setLogEnabled(context, it)
                                        logEnabled = it
                                    },
                                )
                                ArrowPreference(
                                    title = tr("auto.logs_view"),
                                    summary = tr("auto.logs_summary"),
                                    onClick = {
                                        logs = AutoTrackLogManager.getLogs(context)
                                        showLogsSheet = true
                                    },
                                )
                            }
                        }
                    }

                    item(key = "sec_defaults_memory") {
                        val visibleAccounts = remember(activeAccounts) { activeAccounts.filter { it.isDeleted == 0 } }
                        val expSmalls = remember(smallCategories) { smallCategories.filter { it.detailType == 0 && it.isDeleted == 0 } }
                        val incSmalls = remember(smallCategories) { smallCategories.filter { it.detailType == 1 && it.isDeleted == 0 } }
                        CardSection(tr("auto.section_memory")) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                AppDropdownPreference(
                                    title = tr("auto.default_account"),
                                    items = listOf(tr("auto.default_none")) + visibleAccounts.map { it.name },
                                    selectedIndex = (visibleAccounts.indexOfFirst { it.id == defaultAccountId } + 1).coerceAtLeast(0),
                                    onSelectedIndexChange = { idx ->
                                        val id = if (idx <= 0) 0L else visibleAccounts.getOrNull(idx - 1)?.id ?: 0L
                                        AutoTrackConfig.setDefaultAccountId(context, id)
                                        defaultAccountId = id
                                    },
                                )
                                AppDropdownPreference(
                                    title = tr("auto.default_expense_cat"),
                                    items = listOf(tr("auto.default_none")) + expSmalls.map { it.name },
                                    selectedIndex = (expSmalls.indexOfFirst { it.id == defaultExpenseSmallId } + 1).coerceAtLeast(0),
                                    onSelectedIndexChange = { idx ->
                                        val id = if (idx <= 0) 0L else expSmalls.getOrNull(idx - 1)?.id ?: 0L
                                        AutoTrackConfig.setDefaultExpenseSmallId(context, id)
                                        defaultExpenseSmallId = id
                                    },
                                )
                                AppDropdownPreference(
                                    title = tr("auto.default_income_cat"),
                                    items = listOf(tr("auto.default_none")) + incSmalls.map { it.name },
                                    selectedIndex = (incSmalls.indexOfFirst { it.id == defaultIncomeSmallId } + 1).coerceAtLeast(0),
                                    onSelectedIndexChange = { idx ->
                                        val id = if (idx <= 0) 0L else incSmalls.getOrNull(idx - 1)?.id ?: 0L
                                        AutoTrackConfig.setDefaultIncomeSmallId(context, id)
                                        defaultIncomeSmallId = id
                                    },
                                )
                                SwitchPreference(
                                    title = tr("auto.channel_tag"),
                                    summary = tr("auto.channel_tag_summary"),
                                    checked = autoChannelTag,
                                    onCheckedChange = {
                                        AutoTrackConfig.setAutoChannelTagEnabled(context, it)
                                        autoChannelTag = it
                                    },
                                )
                                ArrowPreference(
                                    title = tr("auto.memory_manage"),
                                    summary = tr("auto.memory_manage_summary", memories.size),
                                    onClick = {
                                        memories = AutoMemoryStore.loadAll(context)
                                        showMemoriesSheet = true
                                    },
                                )
                            }
                        }
                    }

                    item(key = "sec_vector") {
                        CardSection(tr("auto.section_vector")) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                SwitchPreference(
                                    title = tr("auto.vector_enable"),
                                    summary = tr("auto.vector_enable_summary"),
                                    checked = vecEnabled,
                                    onCheckedChange = { checked ->
                                        VectorConfig.setEnabled(context, checked)
                                        vecEnabled = checked
                                        if (checked) {
                                            scope.launch(Dispatchers.IO) {
                                                val ok = BgeEmbedder.get(context).ensureLoaded()
                                                PresetHeadClassifier.get(context)
                                                withContext(Dispatchers.Main) {
                                                    vecReady = ok
                                                }
                                            }
                                        }
                                    },
                                )
                                SwitchPreference(
                                    title = tr("auto.vector_sub"),
                                    summary = tr("auto.vector_sub_summary"),
                                    checked = vecSub,
                                    onCheckedChange = {
                                        VectorConfig.setPredictSubEnabled(context, it)
                                        vecSub = it
                                    },
                                )
                                SwitchPreference(
                                    title = tr("auto.vector_preset"),
                                    summary = tr("auto.vector_preset_summary"),
                                    checked = vecPreset,
                                    onCheckedChange = {
                                        VectorConfig.setPresetSeedEnabled(context, it)
                                        vecPreset = it
                                    },
                                )
                                SwitchPreference(
                                    title = tr("auto.vector_learn_local"),
                                    summary = tr("auto.vector_learn_local_summary"),
                                    checked = vecLearnLocal,
                                    onCheckedChange = {
                                        VectorConfig.setLearnLocalTx(context, it)
                                        vecLearnLocal = it
                                    },
                                )
                                SwitchPreference(
                                    title = tr("auto.vector_learn_bg"),
                                    summary = tr("auto.vector_learn_bg_summary"),
                                    checked = vecLearnBg,
                                    onCheckedChange = {
                                        VectorConfig.setLearnBackgroundSave(context, it)
                                        vecLearnBg = it
                                    },
                                )
                                ArrowPreference(
                                    title = tr("auto.vector_manage"),
                                    summary = tr("auto.vector_manage_summary", learnedCount),
                                    onClick = { showVectorSheet = true },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    var showConfirmResetRules by remember { mutableStateOf(false) }
    var pendingDeleteRule by remember { mutableStateOf<A11yRule?>(null) }
    var lastDeleteRuleName by remember { mutableStateOf("") }
    pendingDeleteRule?.let { lastDeleteRuleName = it.name }
    var showConfirmClearDrafts by remember { mutableStateOf(false) }
    var showConfirmClearMemories by remember { mutableStateOf(false) }

    // 1. Rules Manager BottomSheet (kept composed per Miuix 0.9.5 popup exit animation rule)
    A11yRulesSheet(
        show = showRulesSheet,
        rules = rules,
        onToggleRule = { rule, enabled ->
            rules = A11yRuleRepository.upsertRule(context, rule.copy(enabled = enabled))
        },
        onTogglePackage = { pkg, enabled ->
            val updated = rules.map { r -> if (r.packageName == pkg) r.copy(enabled = enabled) else r }
            A11yRuleRepository.saveRules(context, updated)
            rules = updated
        },
        onDeleteRule = { rule ->
            pendingDeleteRule = rule
        },
        onResetBuiltIn = {
            showConfirmResetRules = true
        },
        onAddCustom = { showAddRuleSheet = true },
        onDismiss = { showRulesSheet = false },
    )

    WeChatClonePackagesSheet(
        show = showWeChatCloneSheet,
        initialPackages = wechatClones,
        onSave = { next ->
            AutoTrackConfig.setWeChatClonePackages(context, next)
            wechatClones = next
            showWeChatCloneSheet = false
            onShowNotice(tr("common.saved"))
        },
        onDismiss = { showWeChatCloneSheet = false },
    )

    // 0. Auto-Accounting Draft Box BottomSheet
    AutoDraftBoxSheet(
        show = showDraftsSheet,
        drafts = drafts,
        currencyCodes = currencyCodes,
        onOpenDraft = { d ->
            showDraftsSheet = false
            AutoDraftManager.markRead(context, d.id)
            drafts = AutoDraftManager.loadAll(context)
            launchAutoDraftConfirm(context, d)
        },
        onMarkAllRead = {
            AutoDraftManager.markAllRead(context)
            drafts = AutoDraftManager.loadAll(context)
        },
        onDeleteDraft = { id ->
            AutoDraftManager.remove(context, id)
            drafts = AutoDraftManager.loadAll(context)
        },
        onClearAll = {
            showConfirmClearDrafts = true
        },
        onDismiss = { showDraftsSheet = false },
    )

    // 1b. Add Custom Rule BottomSheet
    AddCustomRuleSheet(
        show = showAddRuleSheet,
        onSave = { newRule ->
            rules = A11yRuleRepository.upsertRule(context, newRule)
            showAddRuleSheet = false
            onShowNotice(tr("common.saved"))
        },
        onDismiss = { showAddRuleSheet = false },
    )

    // 2. Auto Asset Rules BottomSheet
    AutoAssetRulesSheet(
        show = showAssetRulesSheet,
        rules = assetRules,
        accounts = activeAccounts.filter { it.isDeleted == 0 },
        onAdd = { rule ->
            AutoAssetManager.addRule(context, rule)
            assetRules = AutoAssetManager.getRules(context)
        },
        onUpdate = { oldRule, newRule ->
            AutoAssetManager.updateRule(context, oldRule, newRule)
            assetRules = AutoAssetManager.getRules(context)
        },
        onDelete = { rule ->
            AutoAssetManager.removeRule(context, rule)
            assetRules = AutoAssetManager.getRules(context)
        },
        onDismiss = { showAssetRulesSheet = false },
    )

    // 3. Logs & Node Snapshot BottomSheet
    AppBottomSheet(
        show = showLogsSheet,
        title = tr("auto.logs_view"),
        onDismissRequest = { showLogsSheet = false },
    ) { sheetPadding ->
        val snap = AutoTrackLogManager.lastSnapshot
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.64f)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (snap != null) {
                val preview = snap.nodes.mapNotNull { it.text.takeIf(String::isNotBlank) }.take(12).joinToString(" · ")
                Text(
                    text = "${tr("auto.snapshot_header", snap.appName, snap.packageName, snap.nodes.size)}\n$preview",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            TextButton(
                text = tr("auto.logs_clear"),
                onClick = {
                    AutoTrackLogManager.clearLogs(context)
                    logs = emptyList()
                },
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(
                overscrollEffect = null,
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).overScrollVertical(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (logs.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                            Text(tr("auto.logs_empty"), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                    }
                } else {
                    items(logs.size, key = { idx -> "${logs[idx].time}_${logs[idx].module}_$idx" }) { idx ->
                        val entry = logs[idx]
                        SheetCard(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(12.dp),
                        ) {
                            Text(
                                text = "${entry.time} · ${entry.level} · ${entry.module}",
                                style = MiuixTheme.textStyles.footnote2,
                                color = if (entry.level == "WARN" || entry.level == "ERROR") {
                                    MiuixTheme.colorScheme.error
                                } else {
                                    MiuixTheme.colorScheme.primary
                                },
                            )
                            Text(
                                text = entry.message,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }

    // 4. Vector Model Learning & Test BottomSheet (kept composed)
    VectorLearningSheet(
        show = showVectorSheet,
        database = database,
        learnedCount = learnedCount,
        modelReady = vecReady,
        onModelReadyChange = { vecReady = it },
        onShowNotice = onShowNotice,
        onDismiss = { showVectorSheet = false },
    )

    // 5. Memory Mapping Management BottomSheet (bidirectional sync with BGE vector model)
    AutoMemoryManageSheet(
        show = showMemoriesSheet,
        memories = memories,
        onDelete = { record ->
            scope.launch(Dispatchers.IO) {
                AutoMemoryStore.removeAndSyncVector(context, database, record.key, record.detailType)
                val updated = AutoMemoryStore.loadAll(context)
                withContext(Dispatchers.Main) { memories = updated }
            }
        },
        onClearAll = {
            showConfirmClearMemories = true
        },
        onDismiss = { showMemoriesSheet = false },
    )

    // 6. Auto-saved details quick sheet (source == 1, tap any item to edit in DetailCreatePage)
    AutoSavedDetailsSheet(
        show = showAutoSavedSheet,
        details = autoSavedDetails,
        accounts = activeAccounts,
        currencyCodes = currencyCodes,
        onEditDetail = onEditDetail,
        onDismiss = { showAutoSavedSheet = false },
    )

    AppConfirmDialog(
        show = showConfirmResetRules,
        title = tr("auto.rules_reset_builtin"),
        summary = tr("auto.confirm_reset_rules_summary"),
        confirmText = tr("common.confirm"),
        destructive = true,
        onConfirm = {
            showConfirmResetRules = false
            rules = A11yRuleRepository.resetToDefaults(context)
            onShowNotice(tr("auto.rules_reset_done"))
        },
        onDismissRequest = { showConfirmResetRules = false },
    )

    AppConfirmDialog(
        show = pendingDeleteRule != null,
        title = tr("common.delete"),
        summary = tr("auto.confirm_delete_rule_summary", lastDeleteRuleName),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            val target = pendingDeleteRule
            pendingDeleteRule = null
            if (target != null) {
                rules = A11yRuleRepository.deleteRule(context, target.id)
                onShowNotice(tr("common.deleted"))
            }
        },
        onDismissRequest = { pendingDeleteRule = null },
    )

    AppConfirmDialog(
        show = showConfirmClearDrafts,
        title = tr("auto.draft_clear"),
        summary = tr("auto.confirm_clear_summary"),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            showConfirmClearDrafts = false
            AutoDraftManager.clear(context)
            drafts = emptyList()
            onShowNotice(tr("auto.draft_cleared"))
        },
        onDismissRequest = { showConfirmClearDrafts = false },
    )

    AppConfirmDialog(
        show = showConfirmClearMemories,
        title = tr("auto.memory_clear"),
        summary = tr("auto.confirm_clear_summary"),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            showConfirmClearMemories = false
            AutoMemoryStore.clearAll(context)
            memories = emptyList()
            scope.launch(Dispatchers.IO) { database.categoryVectorDao().deleteAll() }
            onShowNotice(tr("auto.memory_cleared"))
        },
        onDismissRequest = { showConfirmClearMemories = false },
    )
}

@Composable
private fun AutoHealthPill(
    label: String,
    ok: Boolean,
    okColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (ok) okColor else SettingsAccents.Orange),
        )
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Medium),
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun WeChatClonePackagesSheet(
    show: Boolean,
    initialPackages: Set<String>,
    onSave: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val inputState = rememberTextFieldState()
    var detectedClones by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(show) {
        if (!show) return@LaunchedEffect
        detectedClones = withContext(Dispatchers.IO) {
            runCatching {
                val pm = context.packageManager
                pm.getInstalledApplications(0)
                    .mapNotNull { app ->
                        val pkg = app.packageName ?: return@mapNotNull null
                        if (pkg == AutoPackageBridge.WECHAT_PACKAGE) return@mapNotNull null
                        val label = runCatching { pm.getApplicationLabel(app).toString() }.getOrDefault("")
                        val looksLikeWeChat = label.contains("微信") ||
                            pkg.contains("tencent.mm", ignoreCase = true) ||
                            pkg.contains("wechat", ignoreCase = true)
                        if (looksLikeWeChat) pkg to label else null
                    }
                    .distinctBy { it.first }
                    .take(10)
            }.getOrDefault(emptyList())
        }
    }
    LaunchedEffect(show, initialPackages) {
        if (show) {
            inputState.setTextAndPlaceCursorAtEnd(initialPackages.joinToString("\n"))
        }
    }

    AppBottomSheet(
        show = show,
        title = tr("auto.wechat_clones_title"),
        onDismissRequest = onDismiss,
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.66f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = tr("auto.wechat_clones_hint"),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            SheetTextField(
                state = inputState,
                label = tr("auto.wechat_clones_input_label"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 6),
                modifier = Modifier.fillMaxWidth(),
            )
            if (detectedClones.isNotEmpty()) {
                Text(
                    text = tr("auto.wechat_clones_detected"),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    detectedClones.forEach { (pkg, label) ->
                        val currentSet = AutoPackageBridge.parsePackageList(inputState.text.toString())
                        val added = pkg in currentSet
                        ActionCapsule(
                            label = if (label.isNotBlank()) "$label ($pkg)" else pkg,
                            selected = added,
                            onClick = {
                                val next = currentSet.toMutableSet()
                                if (added) next.remove(pkg) else next.add(pkg)
                                inputState.setTextAndPlaceCursorAtEnd(next.joinToString("\n"))
                            },
                        )
                    }
                }
            }
            Button(
                onClick = {
                    onSave(AutoPackageBridge.parsePackageList(inputState.text.toString()))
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
private fun A11yRulesSheet(
    show: Boolean,
    rules: List<A11yRule>,
    onToggleRule: (A11yRule, Boolean) -> Unit,
    onTogglePackage: (String, Boolean) -> Unit,
    onDeleteRule: (A11yRule) -> Unit,
    onResetBuiltIn: () -> Unit,
    onAddCustom: () -> Unit,
    onDismiss: () -> Unit,
) {
    val searchState = rememberTextFieldState()
    var viewMode by remember { mutableIntStateOf(0) } // 0 = grouped by App, 1 = all rules
    val query = searchState.text.toString().trim().lowercase()
    val filtered = remember(rules, query) {
        if (query.isEmpty()) rules
        else rules.filter {
            it.name.lowercase().contains(query) ||
                it.packageName.lowercase().contains(query) ||
                AutoPackageBridge.appDisplayName(it.packageName).lowercase().contains(query) ||
                it.mustContainTexts.any { t -> t.lowercase().contains(query) }
        }
    }
    val groupedApps = remember(filtered) {
        filtered.groupBy { it.packageName }.entries.map { (pkg, list) ->
            Triple(pkg, AutoPackageBridge.appDisplayName(pkg), list)
        }
    }

    AppBottomSheet(
        show = show,
        title = tr("auto.rules_manage"),
        onDismissRequest = onDismiss,
        endAction = {
            SheetIconAction(icon = iconAdd, contentDescription = tr("common.add"), onClick = onAddCustom)
        },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.72f)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SegmentedTypeRow(
                tabs = listOf(tr("auto.rules_tab_apps"), tr("auto.rules_tab_all")),
                selectedIndex = viewMode,
                onSelect = { viewMode = it },
                insideCard = true,
            )
            SheetTextField(
                state = searchState,
                label = tr("auto.rules_search"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(
                overscrollEffect = null,
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).overScrollVertical(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (viewMode == 0) {
                    items(groupedApps, key = { it.first }) { (pkg, appLabel, appRules) ->
                        val enabledCount = appRules.count { it.enabled }
                        SheetCard(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            SwitchPreference(
                                title = appLabel,
                                summary = tr("auto.rules_app_group_summary", enabledCount, appRules.size, pkg),
                                checked = enabledCount > 0,
                                onCheckedChange = { checked -> onTogglePackage(pkg, checked) },
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { rule ->
                        SheetCard(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            val srcLabel = tr(if (rule.isBuiltIn) "auto.rule_source_builtin" else "auto.rule_source_custom")
                            SwitchPreference(
                                title = rule.name,
                                summary = "${rule.packageName} · $srcLabel",
                                checked = rule.enabled,
                                onCheckedChange = { onToggleRule(rule, it) },
                            )
                            if (!rule.isBuiltIn) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(
                                        text = tr("common.delete"),
                                        onClick = { onDeleteRule(rule) },
                                        colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            TextButton(
                text = tr("auto.rules_reset_builtin"),
                onClick = onResetBuiltIn,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AddCustomRuleSheet(
    show: Boolean,
    onSave: (A11yRule) -> Unit,
    onDismiss: () -> Unit,
) {
    val nameState = rememberTextFieldState()
    val pkgState = rememberTextFieldState()
    val mustState = rememberTextFieldState()
    var txType by remember { mutableIntStateOf(0) }

    LaunchedEffect(show) {
        if (show) {
            nameState.setTextAndPlaceCursorAtEnd("")
            pkgState.setTextAndPlaceCursorAtEnd("")
            mustState.setTextAndPlaceCursorAtEnd("")
            txType = 0
        }
    }

    AppBottomSheet(
        show = show,
        title = tr("auto.rule_add_title"),
        onDismissRequest = onDismiss,
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.66f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetTextField(
                state = nameState,
                label = tr("auto.rule_name"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            SheetTextField(
                state = pkgState,
                label = tr("auto.rule_package"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            SheetTextField(
                state = mustState,
                label = tr("auto.rule_keywords"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            SegmentedTypeRow(
                tabs = listOf(tr("detail.type.expense"), tr("detail.type.income"), tr("auto.rule_type_auto")),
                selectedIndex = txType,
                onSelect = { txType = it },
                insideCard = true,
            )
            Button(
                onClick = {
                    val name = nameState.text.toString().trim()
                    val pkg = pkgState.text.toString().trim()
                    if (name.isBlank() || pkg.isBlank()) return@Button
                    val must = mustState.text.toString().split(",", "，", " ").map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(
                        A11yRule(
                            name = name,
                            packageName = pkg,
                            mustContainTexts = must,
                            txTypeMode = txType,
                            amountSelector = FieldSelector(FieldSelector.MODE_SMART_AMOUNT),
                        ),
                    )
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
private fun AutoAssetRulesSheet(
    show: Boolean,
    rules: List<AutoAssetRule>,
    accounts: List<AccountEntity>,
    onAdd: (AutoAssetRule) -> Unit,
    onUpdate: (AutoAssetRule, AutoAssetRule) -> Unit,
    onDelete: (AutoAssetRule) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val pkgState = rememberTextFieldState()
    val kwState = rememberTextFieldState()
    val testState = rememberTextFieldState()
    var selectedAccountId by remember { mutableLongStateOf(accounts.firstOrNull()?.id ?: 0L) }
    var editingRule by remember { mutableStateOf<AutoAssetRule?>(null) }
    val accNames = rememberAccountNames(accounts)
    val appPresets = remember(com.kelsuita.starroad.data.Languages.current) {
        listOf("" to tr("auto.all_apps")) + AutoPackageBridge.knownAppPackages()
    }

    LaunchedEffect(accounts, show) {
        if (selectedAccountId == 0L || accounts.none { it.id == selectedAccountId }) {
            selectedAccountId = accounts.firstOrNull()?.id ?: 0L
        }
        if (!show) editingRule = null
    }

    val testText = testState.text.toString().trim()
    val testMatchedId = remember(testText, pkgState.text.toString(), rules, accounts) {
        if (testText.isBlank()) 0L
        else AutoAssetManager.testMatchAccountId(context, pkgState.text.toString().trim(), testText, accounts)
    }

    AppBottomSheet(
        show = show,
        title = tr("auto.asset_rules"),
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
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetTextField(
                state = kwState,
                label = tr("auto.asset_keyword_hint"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth().overScrollHorizontal().horizontalScroll(rememberScrollState(), overscrollEffect = null),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val currentPkg = pkgState.text.toString().trim()
                appPresets.forEach { (pkg, label) ->
                    val selected = currentPkg == pkg
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) selectedContainerColor() else MiuixTheme.colorScheme.surfaceContainerHigh)
                            .clickable { pkgState.setTextAndPlaceCursorAtEnd(pkg) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = label,
                            style = MiuixTheme.textStyles.footnote2.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (selected) selectedContentColor() else MiuixTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            SheetTextField(
                state = pkgState,
                label = tr("auto.asset_pkg_hint"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            if (accounts.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().overScrollHorizontal().horizontalScroll(rememberScrollState(), overscrollEffect = null),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    accounts.take(30).forEach { acc ->
                        val selected = acc.id == selectedAccountId
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) selectedContainerColor() else MiuixTheme.colorScheme.surfaceContainerHigh)
                                .clickable { selectedAccountId = acc.id }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = acc.name,
                                style = MiuixTheme.textStyles.footnote1.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (selected) selectedContentColor() else MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (editingRule != null) {
                    TextButton(
                        text = tr("common.cancel"),
                        onClick = {
                            editingRule = null
                            kwState.setTextAndPlaceCursorAtEnd("")
                            pkgState.setTextAndPlaceCursorAtEnd("")
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Button(
                    onClick = {
                        val kw = kwState.text.toString().trim()
                        if (kw.isBlank() || selectedAccountId <= 0L) return@Button
                        val nextRule = AutoAssetRule(pkgState.text.toString().trim(), kw, selectedAccountId)
                        val old = editingRule
                        if (old != null) {
                            onUpdate(old, nextRule)
                            editingRule = null
                        } else {
                            onAdd(nextRule)
                        }
                        kwState.setTextAndPlaceCursorAtEnd("")
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(
                        text = tr(if (editingRule != null) "common.save" else "common.add"),
                        color = MiuixTheme.colorScheme.onPrimary,
                    )
                }
            }

            SheetTextField(
                state = testState,
                label = tr("auto.asset_test_hint"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            if (testText.isNotBlank()) {
                Text(
                    text = if (testMatchedId > 0L) {
                        tr("auto.asset_test_matched", accNames[testMatchedId] ?: "#$testMatchedId")
                    } else {
                        tr("auto.asset_test_none")
                    },
                    style = MiuixTheme.textStyles.footnote1,
                    color = if (testMatchedId > 0L) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            LazyColumn(
                overscrollEffect = null,
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).overScrollVertical(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(rules, key = { "${it.packageName}|${it.keyword}|${it.accountId}" }) { r ->
                    val pkgLabel = appPresets.firstOrNull { it.first == r.packageName }?.second
                        ?: r.packageName.ifBlank { tr("common.all") }
                    SheetCard(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        BasicComponent(
                            title = "${r.keyword} → ${accNames[r.accountId] ?: "#${r.accountId}"}",
                            summary = pkgLabel,
                            endActions = {
                                IconButton(onClick = { onDelete(r) }) {
                                    Icon(iconDelete, tr("common.delete"), tint = MiuixTheme.colorScheme.error)
                                }
                            },
                            onClick = {
                                editingRule = r
                                kwState.setTextAndPlaceCursorAtEnd(r.keyword)
                                pkgState.setTextAndPlaceCursorAtEnd(r.packageName)
                                selectedAccountId = r.accountId
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VectorLearningSheet(
    show: Boolean,
    database: StarroadDatabase,
    learnedCount: Int,
    modelReady: Boolean,
    onModelReadyChange: (Boolean) -> Unit,
    onShowNotice: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var learning by remember { mutableStateOf(false) }
    var progressText by remember { mutableStateOf("") }
    val testInput = rememberTextFieldState()
    var testType by remember { mutableIntStateOf(0) }
    var testResult by remember { mutableStateOf<CategoryPrediction?>(null) }
    var tested by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    AppBottomSheet(
        show = show,
        title = tr("auto.vector_manage"),
        onDismissRequest = onDismiss,
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.66f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetCard(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(0.dp),
            ) {
                BasicComponent(
                    title = tr("auto.vector_model_status"),
                    summary = "${VectorConfig.MODEL_VERSION} · preset_head_v1",
                    endActions = {
                        Text(
                            text = if (modelReady) tr("auto.vector_ready") else tr("auto.vector_unloaded"),
                            style = MiuixTheme.textStyles.body2,
                            color = if (modelReady) SettingsAccents.Green else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    },
                )
                BasicComponent(
                    title = tr("auto.vector_sample_count"),
                    endActions = {
                        Text(
                            text = learnedCount.toString(),
                            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                            color = MiuixTheme.colorScheme.primary,
                        )
                    },
                )
            }

            Button(
                onClick = {
                    if (learning) return@Button
                    learning = true
                    progressText = tr("auto.vector_learning_running")
                    scope.launch {
                        val n = CategoryVectorEngine.batchLearnFromHistory(context, database) { done, total ->
                            scope.launch(Dispatchers.Main) {
                                progressText = "$done / $total"
                            }
                        }
                        onModelReadyChange(BgeEmbedder.get(context).isReady)
                        learning = false
                        progressText = ""
                        onShowNotice(tr("auto.vector_learning_done", n))
                    }
                },
                enabled = !learning,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(
                    text = if (learning) progressText else tr("auto.vector_learn_now"),
                    color = MiuixTheme.colorScheme.onPrimary,
                )
            }

            // Interactive prediction tester
            SegmentedTypeRow(
                tabs = listOf(tr("detail.type.expense"), tr("detail.type.income")),
                selectedIndex = testType,
                onSelect = { testType = it },
                insideCard = true,
            )
            SheetTextField(
                state = testInput,
                label = tr("auto.vector_test_hint"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    val q = testInput.text.toString().trim()
                    if (q.isBlank()) return@Button
                    scope.launch {
                        withContext(Dispatchers.IO) { BgeEmbedder.get(context).ensureLoaded() }
                        val bigs = withContext(Dispatchers.IO) { database.categoryDao().getAllBig() }
                        val smalls = withContext(Dispatchers.IO) { database.categoryDao().getAllSmall() }
                        val pred = CategoryVectorEngine.predict(context, database, q, testType, bigs, smalls)
                        onModelReadyChange(BgeEmbedder.get(context).isReady)
                        testResult = pred
                        tested = true
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(tr("auto.vector_test_btn"))
            }
            if (tested) {
                val res = testResult
                Text(
                    text = if (res != null) {
                        val cat = listOf(res.bigName, res.smallName).filter { it.isNotBlank() }.joinToString(" / ")
                        val src = if (res.fromPresetHead) tr("auto.vector_src_preset") else tr("auto.vector_src_local")
                        tr("auto.vector_test_result", cat, (res.score * 100).toInt(), src)
                    } else {
                        tr("auto.vector_test_none")
                    },
                    style = MiuixTheme.textStyles.body2,
                    color = if (res != null) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            Spacer(Modifier.height(4.dp))
            TextButton(
                text = tr("auto.vector_clear"),
                onClick = { showClearConfirm = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error),
            )
        }
    }

    AppConfirmDialog(
        show = showClearConfirm,
        title = tr("auto.vector_clear"),
        summary = tr("auto.confirm_clear_summary"),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            showClearConfirm = false
            scope.launch(Dispatchers.IO) {
                database.categoryVectorDao().deleteAll()
            }
            onShowNotice(tr("auto.vector_cleared"))
        },
        onDismissRequest = { showClearConfirm = false },
    )
}

@Composable
internal fun AutoDraftBoxPage(
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()
    val dateFmt = remember { java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()) }
    var drafts by remember { mutableStateOf(AutoDraftManager.loadAll(context)) }
    var showClearConfirm by remember { mutableStateOf(false) }
    val hasUnread = drafts.any { !it.isRead }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                drafts = AutoDraftManager.loadAll(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("auto.draft_box"),
                expandable = true,
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = scrollController.isScrolled,
                scrollBehavior = scrollController.scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                },
                actions = {
                    if (hasUnread) {
                        TopBarIconButton(
                            onClick = {
                                AutoDraftManager.markAllRead(context)
                                drafts = AutoDraftManager.loadAll(context)
                            },
                            icon = iconOk,
                            contentDescription = tr("auto.draft_mark_read"),
                        )
                    }
                    if (drafts.isNotEmpty()) {
                        TopBarIconButton(
                            onClick = { showClearConfirm = true },
                            icon = iconDelete,
                            contentDescription = tr("auto.draft_clear"),
                            tint = MiuixTheme.colorScheme.error,
                        )
                    }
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
                        bottom = 24.dp + navBarBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (drafts.isEmpty()) {
                        item(key = "draft_empty") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(vertical = 32.dp, horizontal = 20.dp),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    ColoredSymbolBadge(
                                        icon = iconNotes,
                                        color = MiuixTheme.colorScheme.tertiaryContainer,
                                        tint = MiuixTheme.colorScheme.onTertiaryContainer,
                                        sizeDp = 44,
                                        iconSizeDp = 24,
                                        cornerDp = 12,
                                    )
                                    Text(
                                        text = tr("auto.draft_empty"),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "draft_list_card") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                                showDividers = LocalDividerConfig.current.showOtherOption,
                            ) {
                                drafts.forEach { d ->
                                    val typeLabel = when (d.detailType) {
                                        1 -> tr("detail.type.income")
                                        2 -> tr("detail.type.transfer")
                                        3 -> tr("detail.type.borrow")
                                        else -> tr("detail.type.expense")
                                    }
                                    BasicComponent(
                                        title = (if (!d.isRead) "● " else "") + "$typeLabel ${Money.format(d.amountCents)}",
                                        summary = listOf(
                                            d.remark.ifBlank { d.ruleName },
                                            dateFmt.format(java.util.Date(d.timeMs)),
                                        ).filter { it.isNotBlank() }.joinToString(" · "),
                                        endActions = {
                                            IconButton(
                                                onClick = {
                                                    AutoDraftManager.remove(context, d.id)
                                                    drafts = AutoDraftManager.loadAll(context)
                                                },
                                            ) {
                                                Icon(
                                                    imageVector = iconDelete,
                                                    contentDescription = tr("common.delete"),
                                                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                                )
                                            }
                                        },
                                        onClick = {
                                            AutoDraftManager.markRead(context, d.id)
                                            drafts = AutoDraftManager.loadAll(context)
                                            launchAutoDraftConfirm(context, d)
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

    AppConfirmDialog(
        show = showClearConfirm,
        title = tr("auto.draft_clear"),
        summary = tr("auto.confirm_clear_summary"),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            showClearConfirm = false
            AutoDraftManager.clear(context)
            drafts = emptyList()
            onShowNotice(tr("auto.draft_cleared"))
        },
        onDismissRequest = { showClearConfirm = false },
    )
}

private fun launchAutoDraftConfirm(context: android.content.Context, d: AutoDraftEntry) {
    context.startActivity(
        Intent(context, AutoConfirmActivity::class.java).apply {
            putExtra(AutoConfirmActivity.EXTRA_BOOK_ID, d.bookId)
            putExtra(AutoConfirmActivity.EXTRA_DETAIL_TYPE, d.detailType)
            putExtra(AutoConfirmActivity.EXTRA_AMOUNT_CENTS, d.amountCents)
            putExtra(AutoConfirmActivity.EXTRA_TIME_MS, d.timeMs)
            putExtra(AutoConfirmActivity.EXTRA_BIG_ID, d.bigId)
            putExtra(AutoConfirmActivity.EXTRA_SMALL_ID, d.smallId)
            putExtra(AutoConfirmActivity.EXTRA_ACCOUNT_ID, d.accountId)
            putExtra(AutoConfirmActivity.EXTRA_ACCOUNT2_ID, d.account2Id)
            if (d.multiAccounts.size >= 2) {
                putExtra(
                    AutoConfirmActivity.EXTRA_MULTI_ACCOUNT_IDS,
                    d.multiAccounts.map { it.accountId }.toLongArray(),
                )
                putExtra(
                    AutoConfirmActivity.EXTRA_MULTI_ACCOUNT_AMOUNTS,
                    d.multiAccounts.map { it.amountCents }.toLongArray(),
                )
            }
            val effTags = d.effectiveTagIds
            putExtra(AutoConfirmActivity.EXTRA_TAG_ID, effTags.firstOrNull() ?: 0L)
            putExtra(AutoConfirmActivity.EXTRA_TAG_IDS, effTags.toLongArray())
            putExtra(AutoConfirmActivity.EXTRA_SHOP_ID, d.shopId)
            putExtra(AutoConfirmActivity.EXTRA_MEMBER_ID, d.memberId)
            putExtra(AutoConfirmActivity.EXTRA_BX, d.bx)
            putExtra(AutoConfirmActivity.EXTRA_IS_NOT_INCLUDE, d.isNotInclude)
            putExtra(AutoConfirmActivity.EXTRA_IS_REIMBURSEMENT, d.isReimbursement)
            putExtra(AutoConfirmActivity.EXTRA_IS_PRE, d.isPre)
            putExtra(AutoConfirmActivity.EXTRA_CURRENCY_ID, d.currencyId)
            putExtra(AutoConfirmActivity.EXTRA_PREFERENTIAL_CENTS, d.preferentialCents)
            putExtra(AutoConfirmActivity.EXTRA_HANDLING_FEE_CENTS, d.handlingFeeCents)
            putExtra(AutoConfirmActivity.EXTRA_OUT_INCLUDE_FEE, d.outIncludeHandlingFee)
            putExtra(AutoConfirmActivity.EXTRA_INTEREST_CENTS, d.interestCents)
            putExtra(AutoConfirmActivity.EXTRA_BORROW_DATE_MS, d.borrowDateMs)
            putExtra(AutoConfirmActivity.EXTRA_REMARK, d.remark)
            putExtra(AutoConfirmActivity.EXTRA_IMG, d.img)
            putExtra(AutoConfirmActivity.EXTRA_RULE_NAME, d.ruleName)
            putExtra(AutoConfirmActivity.EXTRA_DRAFT_ID, d.id)
        },
    )
}

@Composable
private fun AutoDraftBoxSheet(
    show: Boolean,
    drafts: List<AutoDraftEntry>,
    currencyCodes: Map<Int, String> = emptyMap(),
    onOpenDraft: (AutoDraftEntry) -> Unit,
    onMarkAllRead: () -> Unit,
    onDeleteDraft: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val dateFmt = remember { java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()) }
    val hasUnread = drafts.any { !it.isRead }
    AppBottomSheet(
        show = show,
        title = tr("auto.draft_box"),
        onDismissRequest = onDismiss,
        endAction = if (drafts.isNotEmpty()) {
            {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (hasUnread) {
                        SheetIconAction(
                            icon = iconOk,
                            contentDescription = tr("auto.draft_mark_read"),
                            onClick = onMarkAllRead,
                        )
                    }
                    SheetIconAction(
                        icon = iconDelete,
                        contentDescription = tr("auto.draft_clear"),
                        onClick = onClearAll,
                    )
                }
            }
        } else {
            null
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.65f)
                .padding(
                    top = innerPadding.calculateTopPadding() + 4.dp,
                    bottom = innerPadding.calculateBottomPadding() + 16.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (drafts.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tr("auto.draft_empty"),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            } else {
                LazyColumn(
                    overscrollEffect = null,
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).overScrollVertical(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(drafts, key = { it.id }) { d ->
                        val typeLabel = when (d.detailType) {
                            1 -> tr("detail.type.income")
                            2 -> tr("detail.type.transfer")
                            3 -> tr("detail.type.borrow")
                            else -> tr("detail.type.expense")
                        }
                        val code = currencyCodes[d.currencyId] ?: "CNY"
                        SheetCard(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            BasicComponent(
                                title = (if (!d.isRead) "● " else "") + "$typeLabel ${Money.format(d.amountCents, code)}",
                                summary = listOf(
                                    d.remark.ifBlank { d.ruleName },
                                    dateFmt.format(java.util.Date(d.timeMs)),
                                ).filter { it.isNotBlank() }.joinToString(" · "),
                                endActions = {
                                    IconButton(onClick = { onDeleteDraft(d.id) }) {
                                        Icon(
                                            imageVector = iconDelete,
                                            contentDescription = tr("common.delete"),
                                            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                        )
                                    }
                                },
                                onClick = { onOpenDraft(d) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoMemoryManageSheet(
    show: Boolean,
    memories: List<AutoMemoryRecord>,
    onDelete: (AutoMemoryRecord) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppBottomSheet(
        show = show,
        title = tr("auto.memory_manage"),
        onDismissRequest = onDismiss,
        endAction = if (memories.isNotEmpty()) {
            { SheetTextAction(text = tr("auto.memory_clear"), icon = iconDelete, onClick = onClearAll) }
        } else {
            null
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.65f)
                .padding(
                    top = innerPadding.calculateTopPadding() + 4.dp,
                    bottom = innerPadding.calculateBottomPadding() + 16.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (memories.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tr("auto.memory_empty"),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            } else {
                LazyColumn(
                    overscrollEffect = null,
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).overScrollVertical(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(memories, key = { "${it.detailType}|${it.key}" }) { rec ->
                        val cat = listOf(rec.bigName, rec.smallName).filter { it.isNotBlank() }.joinToString(" - ")
                        SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                            BasicComponent(
                                title = rec.rawText,
                                summary = cat.ifBlank { tr("auto.memory_other_fields") },
                                endActions = {
                                    IconButton(onClick = { onDelete(rec) }) {
                                        Icon(
                                            imageVector = iconDelete,
                                            contentDescription = tr("common.delete"),
                                            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                        )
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

@Composable
private fun AutoSavedDetailsSheet(
    show: Boolean,
    details: List<com.kelsuita.starroad.data.db.DetailEntity>,
    accounts: List<AccountEntity>,
    currencyCodes: Map<Int, String> = emptyMap(),
    onEditDetail: ((Long) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val accountNames = rememberAccountNames(accounts)
    AppBottomSheet(
        show = show,
        title = tr("auto.saved_details"),
        onDismissRequest = onDismiss,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.68f)
                .padding(
                    top = innerPadding.calculateTopPadding() + 4.dp,
                    bottom = innerPadding.calculateBottomPadding() + 16.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
        ) {
            if (details.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tr("auto.saved_details_empty"),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            } else {
                LazyColumn(
                    overscrollEffect = null,
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).overScrollVertical(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        SheetCard(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(0.dp),
                            showDividers = LocalDividerConfig.current.showDetail,
                        ) {
                            details.forEach { d ->
                                DetailListRow(
                                    detail = d,
                                    accountName = accountNames[d.accountId],
                                    account2Name = accountNames[d.account2Id],
                                    currencyCode = currencyCodes[d.currencyId] ?: "CNY",
                                    amountsHidden = false,
                                    showDateInRow = true,
                                    onClick = {
                                        onDismiss()
                                        onEditDetail?.invoke(d.id)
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

private val KEEP_ALIVE_METRICS = listOf(
    HomeMetric.REMAINING_BUDGET,
    HomeMetric.TODAY_EXPENSE,
    HomeMetric.TODAY_INCOME,
    HomeMetric.TODAY_BALANCE,
    HomeMetric.MONTH_EXPENSE,
    HomeMetric.MONTH_INCOME,
    HomeMetric.MONTH_BALANCE,
    HomeMetric.WEEK_EXPENSE,
    HomeMetric.YEAR_EXPENSE,
    HomeMetric.REMAINING_DAILY_BUDGET,
    HomeMetric.NET_ASSETS,
    HomeMetric.TOTAL_ASSETS,
    HomeMetric.TOTAL_LIABILITIES,
)

@Composable
private fun KeepAliveSlotPreference(
    title: String,
    slot: Int,
    accounts: List<AccountEntity>,
    onSlotChange: (Int) -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val slotType = AutoTrackConfig.keepAliveSlotType(slot)
    val typeLabels = listOf(
        tr("auto.keepalive_slot_type_stats"),
        tr("auto.keepalive_slot_type_account"),
        tr("auto.keepalive_slot_type_credit"),
        tr("auto.keepalive_slot_none"),
    )
    AppDropdownPreference(
        title = title,
        items = typeLabels,
        selectedIndex = slotType,
        onSelectedIndexChange = { idx ->
            when (idx) {
                AutoTrackConfig.NOTIFY_SLOT_TYPE_STATS -> {
                    if (slotType != AutoTrackConfig.NOTIFY_SLOT_TYPE_STATS) {
                        onSlotChange(HomeMetric.REMAINING_BUDGET.id)
                    }
                }
                AutoTrackConfig.NOTIFY_SLOT_TYPE_ACCOUNT -> {
                    if (slotType != AutoTrackConfig.NOTIFY_SLOT_TYPE_ACCOUNT) {
                        val first = accounts.firstOrNull()
                        if (first == null) {
                            onShowNotice(tr("auto.keepalive_no_account"))
                        } else {
                            onSlotChange(-(first.id.toInt() + AutoTrackConfig.NOTIFY_SLOT_ACCOUNT_OFFSET))
                        }
                    }
                }
                AutoTrackConfig.NOTIFY_SLOT_TYPE_CREDIT ->
                    onSlotChange(AutoTrackConfig.NOTIFY_SLOT_CREDIT_RECOMMEND)
                else -> onSlotChange(AutoTrackConfig.NOTIFY_SLOT_NONE)
            }
        },
    )
    when (slotType) {
        AutoTrackConfig.NOTIFY_SLOT_TYPE_STATS -> {
            AppDropdownPreference(
                title = tr("auto.keepalive_slot_stats_item"),
                items = KEEP_ALIVE_METRICS.map { tr(it.labelKey) },
                selectedIndex = KEEP_ALIVE_METRICS.indexOfFirst { it.id == slot }.coerceAtLeast(0),
                onSelectedIndexChange = { idx ->
                    KEEP_ALIVE_METRICS.getOrNull(idx)?.let { onSlotChange(it.id) }
                },
            )
        }
        AutoTrackConfig.NOTIFY_SLOT_TYPE_ACCOUNT -> {
            if (accounts.isNotEmpty()) {
                AppDropdownPreference(
                    title = tr("auto.keepalive_slot_account_item"),
                    items = accounts.map { it.name },
                    selectedIndex = accounts.indexOfFirst {
                        -(it.id.toInt() + AutoTrackConfig.NOTIFY_SLOT_ACCOUNT_OFFSET) == slot
                    }.coerceAtLeast(0),
                    onSelectedIndexChange = { idx ->
                        accounts.getOrNull(idx)?.let {
                            onSlotChange(-(it.id.toInt() + AutoTrackConfig.NOTIFY_SLOT_ACCOUNT_OFFSET))
                        }
                    },
                )
            }
        }
    }
}