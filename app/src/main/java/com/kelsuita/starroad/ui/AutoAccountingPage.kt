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
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()

    val activeAccounts by accounts.collectAsState(initial = emptyList())
    val learnedCount by remember(database) {
        database.categoryVectorDao().observeCount(VectorConfig.MODEL_VERSION)
    }.collectAsState(initial = 0)

    var a11yRunning by remember { mutableStateOf(AutoTrackConfig.isAccessibilityServiceEnabled(context)) }
    var overlayGranted by remember { mutableStateOf(AutoTrackConfig.isOverlayPermissionGranted(context)) }
    var autoEnabled by remember { mutableStateOf(AutoTrackConfig.isEnabled(context)) }
    var silentDefault by remember { mutableStateOf(AutoTrackConfig.isSilentSaveDefault(context)) }
    var autoAssetEnabled by remember { mutableStateOf(AutoTrackConfig.isAutoAssetEnabled(context)) }
    var dedupEnabled by remember { mutableStateOf(AutoTrackConfig.isDedupEnabled(context)) }
    var dedupWindowMin by remember { mutableIntStateOf(AutoTrackConfig.dedupWindowMinutes(context)) }
    var repeatShowEdit by remember { mutableStateOf(AutoTrackConfig.isRepeatShowEditEnabled(context)) }
    var logEnabled by remember { mutableStateOf(AutoTrackConfig.isLogEnabled(context)) }
    var keepAliveNotif by remember { mutableStateOf(AutoTrackConfig.isKeepAliveNotificationEnabled(context)) }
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

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                a11yRunning = AutoTrackConfig.isAccessibilityServiceEnabled(context)
                overlayGranted = AutoTrackConfig.isOverlayPermissionGranted(context)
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
                                            color = if (a11yRunning) SettingsAccents.Green else MiuixTheme.colorScheme.error,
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
                                            color = if (overlayGranted) SettingsAccents.Green else MiuixTheme.colorScheme.error,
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
                                val unreadDrafts = drafts.count { !it.isRead }
                                ArrowPreference(
                                    title = tr("auto.draft_box"),
                                    summary = if (unreadDrafts > 0) {
                                        tr("auto.draft_box_unread_summary", drafts.size, unreadDrafts)
                                    } else {
                                        tr("auto.draft_box_summary", drafts.size)
                                    },
                                    onClick = {
                                        drafts = AutoDraftManager.loadAll(context)
                                        showDraftsSheet = true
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
                                if (dedupEnabled) {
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

    // 1. Rules Manager BottomSheet (kept composed per Miuix 0.9.5 popup exit animation rule)
    A11yRulesSheet(
        show = showRulesSheet,
        rules = rules,
        onToggleRule = { rule, enabled ->
            rules = A11yRuleRepository.upsertRule(context, rule.copy(enabled = enabled))
        },
        onDeleteRule = { rule ->
            rules = A11yRuleRepository.deleteRule(context, rule.id)
        },
        onResetBuiltIn = {
            rules = A11yRuleRepository.resetToDefaults(context)
            onShowNotice(tr("auto.rules_reset_done"))
        },
        onAddCustom = { showAddRuleSheet = true },
        onDismiss = { showRulesSheet = false },
    )

    // 0. Auto-Accounting Draft Box BottomSheet
    AutoDraftBoxSheet(
        show = showDraftsSheet,
        drafts = drafts,
        onOpenDraft = { d ->
            showDraftsSheet = false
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
                    putExtra(AutoConfirmActivity.EXTRA_TAG_ID, d.tagId)
                    putExtra(AutoConfirmActivity.EXTRA_SHOP_ID, d.shopId)
                    putExtra(AutoConfirmActivity.EXTRA_MEMBER_ID, d.memberId)
                    putExtra(AutoConfirmActivity.EXTRA_BX, d.bx)
                    putExtra(AutoConfirmActivity.EXTRA_IS_NOT_INCLUDE, d.isNotInclude)
                    putExtra(AutoConfirmActivity.EXTRA_REMARK, d.remark)
                    putExtra(AutoConfirmActivity.EXTRA_IMG, d.img)
                    putExtra(AutoConfirmActivity.EXTRA_RULE_NAME, d.ruleName)
                    putExtra(AutoConfirmActivity.EXTRA_DRAFT_ID, d.id)
                },
            )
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
            AutoDraftManager.clear(context)
            drafts = emptyList()
            onShowNotice(tr("auto.draft_cleared"))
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
                    text = "${snap.appName} (${snap.packageName}) · ${snap.nodes.size} 节点\n$preview",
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
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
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
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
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
            AutoMemoryStore.clearAll(context)
            memories = emptyList()
            onShowNotice(tr("auto.memory_cleared"))
        },
        onDismiss = { showMemoriesSheet = false },
    )

    // 6. Auto-saved details quick sheet (source == 1)
    AutoSavedDetailsSheet(
        show = showAutoSavedSheet,
        details = autoSavedDetails,
        accounts = activeAccounts,
        onDismiss = { showAutoSavedSheet = false },
    )
}

@Composable
private fun A11yRulesSheet(
    show: Boolean,
    rules: List<A11yRule>,
    onToggleRule: (A11yRule, Boolean) -> Unit,
    onDeleteRule: (A11yRule) -> Unit,
    onResetBuiltIn: () -> Unit,
    onAddCustom: () -> Unit,
    onDismiss: () -> Unit,
) {
    val searchState = rememberTextFieldState()
    val query = searchState.text.toString().trim().lowercase()
    val filtered = remember(rules, query) {
        if (query.isEmpty()) rules
        else rules.filter {
            it.name.lowercase().contains(query) ||
                it.packageName.lowercase().contains(query) ||
                it.mustContainTexts.any { t -> t.lowercase().contains(query) }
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
                .sheetMaxHeight(0.68f)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetTextField(
                state = searchState,
                label = tr("auto.rules_search"),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.id }) { rule ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = AppCardRadius,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        SwitchPreference(
                            title = rule.name,
                            summary = "${rule.packageName}${if (rule.isBuiltIn) " · 内置" else " · 自定义"}",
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
                                )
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
                .verticalScroll(rememberScrollState())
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
    val accNames = remember(accounts) { accounts.associate { it.id to it.name } }
    val appPresets = remember {
        listOf(
            "" to "全部应用",
            "com.tencent.mm" to "微信",
            "com.eg.android.AlipayGphone" to "支付宝",
            "com.unionpay" to "云闪付",
            "com.sankuai.meituan" to "美团",
            "com.jingdong.app.mall" to "京东",
        )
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
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(rules, key = { "${it.packageName}|${it.keyword}|${it.accountId}" }) { r ->
                    val pkgLabel = appPresets.firstOrNull { it.first == r.packageName }?.second
                        ?: r.packageName.ifBlank { tr("common.all") }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = AppCardRadius,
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

    AppBottomSheet(
        show = show,
        title = tr("auto.vector_manage"),
        onDismissRequest = onDismiss,
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.66f)
                .verticalScroll(rememberScrollState())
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
                            progressText = "$done / $total"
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
                onClick = {
                    scope.launch(Dispatchers.IO) {
                        database.categoryVectorDao().deleteAll()
                    }
                    onShowNotice(tr("auto.vector_cleared"))
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AutoDraftBoxSheet(
    show: Boolean,
    drafts: List<AutoDraftEntry>,
    onOpenDraft: (AutoDraftEntry) -> Unit,
    onMarkAllRead: () -> Unit,
    onDeleteDraft: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val dateFmt = remember { java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA) }
    val hasUnread = drafts.any { !it.isRead }
    AppBottomSheet(
        show = show,
        title = tr("auto.draft_box"),
        onDismissRequest = onDismiss,
        endAction = if (drafts.isNotEmpty()) {
            {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (hasUnread) {
                        TextButton(
                            text = tr("auto.draft_mark_read"),
                            onClick = onMarkAllRead,
                        )
                    }
                    TextButton(
                        text = tr("auto.draft_clear"),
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
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(drafts, key = { it.id }) { d ->
                        val typeLabel = when (d.detailType) {
                            1 -> tr("detail.type.income")
                            2 -> tr("detail.type.transfer")
                            3 -> tr("detail.type.borrow")
                            else -> tr("detail.type.expense")
                        }
                        SheetCard(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            BasicComponent(
                                title = (if (!d.isRead) "● " else "") + "$typeLabel ¥${"%.2f".format(d.amountCents / 100.0)}",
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
            { TextButton(text = tr("auto.memory_clear"), onClick = onClearAll) }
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
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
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
    onDismiss: () -> Unit,
) {
    val accountNames = remember(accounts) { accounts.associate { it.id to it.name } }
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
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                            details.forEach { d ->
                                DetailListRow(
                                    detail = d,
                                    accountName = accountNames[d.accountId],
                                    account2Name = accountNames[d.account2Id],
                                    currencyCode = "CNY",
                                    amountsHidden = false,
                                    showDateInRow = true,
                                    onClick = {},
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
