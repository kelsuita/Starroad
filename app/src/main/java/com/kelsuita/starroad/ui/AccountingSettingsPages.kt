package com.kelsuita.starroad.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.kelsuita.starroad.data.AccountingSettings
import com.kelsuita.starroad.data.DetailActionIds
import com.kelsuita.starroad.data.DetailActionOption
import com.kelsuita.starroad.data.RestartResetKeys
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.kelsuita.starroad.data.tr
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun AccountingSettingsPage(
    settings: AccountingSettings,
    onUpdate: (AccountingSettings) -> Unit,
    onBack: () -> Unit,
    onOpenPreferences: () -> Unit,
    onOpenReimbursement: () -> Unit,
    onOpenLink: () -> Unit,
    onOpenCurrencies: () -> Unit,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()

    val longPressItems = listOf(
        tr("acct_set.fab_long_press_unset"),
        tr("acct_set.fab_long_press_voice"),
        tr("acct_set.fab_long_press_template"),
    )
    val fabPosItems = listOf(
        tr("acct_set.fab_pos_right"),
        tr("acct_set.fab_pos_center"),
        tr("acct_set.fab_pos_left"),
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("acct_set.title"),
                expandable = false,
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
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .navigationBarsPadding(),
        ) {
            CenteredContentBox {
                SettingsScrollColumn(
                    scrollState = scrollController.scrollState,
                    scrollBehavior = scrollController.scrollBehavior,
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp,
                    ),
                ) {
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        AppDropdownPreference(
                            title = tr("acct_set.fab_long_press"),
                            modifier = Modifier.preferenceFlashTarget("acct.fab_long_press"),
                            items = longPressItems,
                            selectedIndex = (settings.fabLongPressAction + 1).coerceIn(0, 2),
                            onSelectedIndexChange = { onUpdate(settings.copy(fabLongPressAction = it - 1)) },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        AppDropdownPreference(
                            title = tr("acct_set.fab_position"),
                            modifier = Modifier.preferenceFlashTarget("acct.fab_position"),
                            items = fabPosItems,
                            selectedIndex = settings.fabPosition.coerceIn(0, 2),
                            onSelectedIndexChange = { onUpdate(settings.copy(fabPosition = it)) },
                        )
                    }

                    SmallTitle(tr("acct_set.section_accounting"))
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        ArrowPreference(
                            title = tr("acct_set.preferences"),
                            modifier = Modifier.preferenceFlashTarget("acct.preferences"),
                            onClick = onOpenPreferences,
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        ArrowPreference(
                            title = tr("acct_set.reimbursement"),
                            modifier = Modifier.preferenceFlashTarget("acct.reimbursement"),
                            onClick = onOpenReimbursement,
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        ArrowPreference(
                            title = tr("acct_set.link"),
                            modifier = Modifier.preferenceFlashTarget("acct.link"),
                            onClick = onOpenLink,
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        ArrowPreference(title = tr("acct_set.currency_manage"), onClick = onOpenCurrencies)
                    }

                    SmallTitle(tr("acct_set.section_voice"))
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        SwitchPreference(
                            title = tr("acct_set.voice_remark"),
                            modifier = Modifier.preferenceFlashTarget("acct.voice_remark"),
                            checked = settings.voiceAsDefaultRemark,
                            onCheckedChange = { onUpdate(settings.copy(voiceAsDefaultRemark = it)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CreatePreferencesPage(
    settings: AccountingSettings,
    onUpdate: (AccountingSettings) -> Unit,
    onBack: () -> Unit,
    onOpenRemarks: () -> Unit,
    onOpenActionOptions: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()
    var showResetSheet by remember { mutableStateOf(false) }

    val locLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onUpdate(settings.copy(saveLocation = true))
        } else {
            onUpdate(settings.copy(saveLocation = false))
            onShowNotice(tr("acct_pref.location_denied"))
        }
    }

    val typeItems = listOf(
        tr("detail.type.expense"),
        tr("detail.type.income"),
        tr("detail.type.transfer"),
        tr("detail.type.borrow"),
    )
    val catCountOptions = listOf(8, 12, 16)
    val catCountLabels = catCountOptions.map { it.toString() }
    val qualityLabels = listOf(tr("acct_pref.image_quality_std"), tr("acct_pref.image_quality_hd"))
    val keySizeLabels = listOf(tr("acct_pref.keypad_size_default"), tr("acct_pref.keypad_size_large"))
    val resetSummary = remember(settings.restartResetItems) {
        RestartResetKeys.all.filter { it in settings.restartResetItems }.joinToString("、") { resetItemLabel(it) }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("acct_pref.title"),
                expandable = false,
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
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .navigationBarsPadding(),
        ) {
            CenteredContentBox {
                SettingsScrollColumn(
                    scrollState = scrollController.scrollState,
                    scrollBehavior = scrollController.scrollBehavior,
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp,
                    ),
                ) {
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        AppDropdownPreference(
                            title = tr("acct_pref.initial_type"),
                            modifier = Modifier.preferenceFlashTarget("acct_pref.initial_type"),
                            items = typeItems,
                            selectedIndex = settings.initialDetailType.coerceIn(0, 3),
                            onSelectedIndexChange = { onUpdate(settings.copy(initialDetailType = it)) },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        AppDropdownPreference(
                            title = tr("acct_pref.common_cat_count"),
                            items = catCountLabels,
                            selectedIndex = catCountOptions.indexOf(settings.commonCategoryCount).coerceAtLeast(0),
                            onSelectedIndexChange = { onUpdate(settings.copy(commonCategoryCount = catCountOptions[it])) },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        ArrowPreference(title = tr("acct_pref.remarks"), onClick = onOpenRemarks)
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        ArrowPreference(title = tr("acct_pref.action_options"), onClick = onOpenActionOptions)
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        ArrowPreference(
                            title = tr("acct_pref.restart_reset"),
                            summary = resetSummary.ifEmpty { null },
                            onClick = { showResetSheet = true },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("acct_pref.copy_keep_time"),
                            checked = settings.copyKeepTime,
                            onCheckedChange = { onUpdate(settings.copy(copyKeepTime = it)) },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("acct_pref.tag_default_multi"),
                            checked = settings.tagDefaultMulti,
                            onCheckedChange = { onUpdate(settings.copy(tagDefaultMulti = it)) },
                        )
                    }

                    SmallTitle(tr("acct_pref.section_image"))
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        AppDropdownPreference(
                            title = tr("acct_pref.image_quality"),
                            modifier = Modifier.preferenceFlashTarget("acct_pref.image_quality"),
                            items = qualityLabels,
                            selectedIndex = settings.billImageQuality.coerceIn(0, 1),
                            onSelectedIndexChange = { onUpdate(settings.copy(billImageQuality = it)) },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("acct_pref.auto_delete_album"),
                            checked = settings.autoDeleteAlbumPhoto,
                            onCheckedChange = { onUpdate(settings.copy(autoDeleteAlbumPhoto = it)) },
                        )
                    }

                    SmallTitle(tr("acct_pref.section_memory"))
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        SwitchPreference(
                            title = tr("acct_pref.auto_remember_account"),
                            checked = settings.autoRememberAccount,
                            onCheckedChange = { onUpdate(settings.copy(autoRememberAccount = it)) },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("acct_pref.auto_remember_member"),
                            checked = settings.autoRememberMember,
                            onCheckedChange = { onUpdate(settings.copy(autoRememberMember = it)) },
                        )
                    }

                    SmallTitle(tr("acct_pref.section_keyboard"))
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        SwitchPreference(
                            title = tr("acct_pref.keypad_haptic"),
                            checked = settings.keypadHaptic,
                            onCheckedChange = { onUpdate(settings.copy(keypadHaptic = it)) },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("acct_pref.keypad_show_ops"),
                            checked = settings.keypadShowOperatorsByDefault,
                            onCheckedChange = { onUpdate(settings.copy(keypadShowOperatorsByDefault = it)) },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("acct_pref.keypad_reverse"),
                            checked = settings.keypadReverseDigits,
                            onCheckedChange = { onUpdate(settings.copy(keypadReverseDigits = it)) },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        AppDropdownPreference(
                            title = tr("acct_pref.keypad_size"),
                            items = keySizeLabels,
                            selectedIndex = if (settings.keypadSizeLarge) 1 else 0,
                            onSelectedIndexChange = { onUpdate(settings.copy(keypadSizeLarge = it == 1)) },
                        )
                    }

                    SmallTitle(tr("acct_pref.section_location"))
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        SwitchPreference(
                            title = tr("acct_pref.save_location"),
                            modifier = Modifier.preferenceFlashTarget("acct_pref.save_location"),
                            checked = settings.saveLocation,
                            onCheckedChange = { enable ->
                                if (!enable) {
                                    onUpdate(settings.copy(saveLocation = false))
                                } else {
                                    val fineOk = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    val coarseOk = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (fineOk || coarseOk) {
                                        onUpdate(settings.copy(saveLocation = true))
                                    } else {
                                        locLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                            ),
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    AppBottomSheet(
        show = showResetSheet,
        title = tr("acct_pref.restart_reset"),
        onDismissRequest = { showResetSheet = false },
        endAction = {
            SheetTextAction(text = tr("common.done"), icon = iconOk, onClick = { showResetSheet = false })
        },
    ) { insets ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = insets.calculateTopPadding() + 8.dp, bottom = insets.calculateBottomPadding() + 16.dp),
        ) {
            RestartResetKeys.all.forEachIndexed { idx, key ->
                val checked = key in settings.restartResetItems
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val next = if (checked) settings.restartResetItems - key else settings.restartResetItems + key
                            onUpdate(settings.copy(restartResetItems = next))
                        }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(resetItemLabel(key), style = MiuixTheme.textStyles.body1, color = MiuixTheme.colorScheme.onSurface)
                    Checkbox(
                        state = ToggleableState(checked),
                        onClick = {
                            val next = if (checked) settings.restartResetItems - key else settings.restartResetItems + key
                            onUpdate(settings.copy(restartResetItems = next))
                        },
                    )
                }
                if (idx < RestartResetKeys.all.lastIndex) {
                    HorizontalDivider(Modifier.padding(horizontal = 20.dp))
                }
            }
        }
    }
}

private fun resetItemLabel(key: String): String = when (key) {
    RestartResetKeys.AMOUNT -> tr("acct_pref.reset_amount")
    RestartResetKeys.REMARK -> tr("acct_pref.reset_remark")
    RestartResetKeys.IMAGE -> tr("acct_pref.reset_image")
    RestartResetKeys.DATE -> tr("acct_pref.reset_date")
    RestartResetKeys.TAG -> tr("acct_pref.reset_tag")
    RestartResetKeys.MEMBER -> tr("acct_pref.reset_member")
    RestartResetKeys.SHOP -> tr("acct_pref.reset_shop")
    else -> key
}

@Composable
internal fun RemarkSettingsPage(
    settings: AccountingSettings,
    onUpdate: (AccountingSettings) -> Unit,
    onBack: () -> Unit,
    onOpenCommonRemarks: () -> Unit,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("acct_remark.title"),
                expandable = false,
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
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .navigationBarsPadding(),
        ) {
            CenteredContentBox {
                LazyColumn(
                    state = scrollController.listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SwitchPreference(
                                title = tr("acct_remark.show_history"),
                                checked = settings.showHistoryRemark,
                                onCheckedChange = { onUpdate(settings.copy(showHistoryRemark = it)) },
                            )
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            SwitchPreference(
                                title = tr("acct_remark.only_after_input"),
                                checked = settings.showHistoryOnlyAfterInput,
                                onCheckedChange = { onUpdate(settings.copy(showHistoryOnlyAfterInput = it)) },
                            )
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            SwitchPreference(
                                title = tr("acct_remark.show_common"),
                                checked = settings.showCommonRemark,
                                onCheckedChange = { onUpdate(settings.copy(showCommonRemark = it)) },
                            )
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            ArrowPreference(
                                title = tr("acct_remark.manage_common"),
                                endActions = {
                                    Text(
                                        tr("book_data.count_suffix", settings.commonRemarks.size),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                    )
                                },
                                onClick = onOpenCommonRemarks,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CommonRemarkManagePage(
    settings: AccountingSettings,
    onUpdate: (AccountingSettings) -> Unit,
    onBack: () -> Unit,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()
    var showAdd by remember { mutableStateOf(false) }
    val input = rememberTextFieldState()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("acct_remark.manage_common"),
                expandable = false,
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
                            input.setTextAndPlaceCursorAtEnd("")
                            showAdd = true
                        },
                        icon = iconAdd,
                        contentDescription = tr("acct_remark.add_common"),
                    )
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .navigationBarsPadding(),
        ) {
            CenteredContentBox {
                LazyColumn(
                    state = scrollController.listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (settings.commonRemarks.isEmpty()) {
                        item {
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                                Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        tr("acct_remark.empty_common"),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    } else {
                        item {
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                settings.commonRemarks.forEachIndexed { idx, text ->
                                    BasicComponent(
                                        title = text,
                                        endActions = {
                                            IconButton(onClick = {
                                                val next = settings.commonRemarks.filterIndexed { i, _ -> i != idx }
                                                onUpdate(settings.copy(commonRemarks = next))
                                            }) {
                                                Icon(iconDelete, tr("common.delete"), modifier = Modifier.size(18.dp), tint = MiuixTheme.colorScheme.error)
                                            }
                                        },
                                    )
                                    if (idx < settings.commonRemarks.lastIndex) {
                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    AppBottomSheet(
        show = showAdd,
        title = tr("acct_remark.add_common"),
        onDismissRequest = { showAdd = false },
        startAction = { SheetTextAction(text = tr("common.cancel"), icon = iconClose, onClick = { showAdd = false }) },
    ) { insets ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = insets.calculateTopPadding() + 8.dp, bottom = insets.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetCard {
                SheetTextField(
                    state = input,
                    label = tr("acct_remark.add_common"),
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    val value = input.text.toString().trim()
                    if (value.isNotEmpty() && value !in settings.commonRemarks) {
                        onUpdate(settings.copy(commonRemarks = settings.commonRemarks + value))
                    }
                    showAdd = false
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
internal fun ActionOptionsPage(
    settings: AccountingSettings,
    onUpdate: (AccountingSettings) -> Unit,
    onBack: () -> Unit,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("acct_action.title"),
                expandable = false,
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
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .navigationBarsPadding(),
        ) {
            CenteredContentBox {
                LazyColumn(
                    state = scrollController.listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Text(
                            text = tr("acct_action.hint"),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    item { SmallTitle(tr("acct_action.row1")) }
                    item {
                        ActionOptionsReorderCard(
                            options = settings.actionOptionsRow1,
                            onReorder = { onUpdate(settings.copy(actionOptionsRow1 = it)) },
                            onToggle = { id ->
                                val next = settings.actionOptionsRow1.map {
                                    if (it.id == id) it.copy(visible = !it.visible) else it
                                }
                                onUpdate(settings.copy(actionOptionsRow1 = next))
                            },
                        )
                    }
                    item { SmallTitle(tr("acct_action.row2")) }
                    item {
                        ActionOptionsReorderCard(
                            options = settings.actionOptionsRow2,
                            onReorder = { onUpdate(settings.copy(actionOptionsRow2 = it)) },
                            onToggle = { id ->
                                val next = settings.actionOptionsRow2.map {
                                    if (it.id == id) it.copy(visible = !it.visible) else it
                                }
                                onUpdate(settings.copy(actionOptionsRow2 = next))
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionOptionsReorderCard(
    options: List<DetailActionOption>,
    onReorder: (List<DetailActionOption>) -> Unit,
    onToggle: (String) -> Unit,
) {
    DragReorderCard(
        items = options,
        itemKey = { it.id },
        onReorder = onReorder,
    ) { opt, _ ->
        BasicComponent(
            title = actionOptionLabel(opt.id),
            startAction = {
                Icon(
                    imageVector = iconDragHandle,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(end = 6.dp).size(18.dp),
                )
            },
            endActions = {
                Checkbox(
                    state = ToggleableState(opt.visible),
                    onClick = { onToggle(opt.id) },
                )
            },
            onClick = { onToggle(opt.id) },
        )
    }
}

private fun actionOptionLabel(id: String): String = when (id) {
    DetailActionIds.DATE -> tr("acct_action.date")
    DetailActionIds.TIME -> tr("acct_action.time")
    DetailActionIds.MEMBER -> tr("acct_action.member")
    DetailActionIds.TAG -> tr("acct_action.tag")
    DetailActionIds.SHOP -> tr("acct_action.shop")
    DetailActionIds.DISCOUNT -> tr("acct_action.discount")
    DetailActionIds.BORROW_DATE -> tr("acct_action.borrow_date")
    DetailActionIds.CURRENCY -> tr("acct_action.currency")
    DetailActionIds.REIMBURSE -> tr("acct_action.reimburse")
    DetailActionIds.REFUND -> tr("acct_action.refund")
    DetailActionIds.INSTALLMENT -> tr("acct_action.installment")
    DetailActionIds.RECEIVABLE -> tr("acct_action.receivable")
    DetailActionIds.NOT_INCLUDE -> tr("acct_action.not_include")
    else -> id
}

@Composable
internal fun ReimbursementSettingsPage(
    settings: AccountingSettings,
    onUpdate: (AccountingSettings) -> Unit,
    onBack: () -> Unit,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("acct_reimburse.title"),
                expandable = false,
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
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .navigationBarsPadding(),
        ) {
            CenteredContentBox {
                SettingsScrollColumn(
                    scrollState = scrollController.scrollState,
                    scrollBehavior = scrollController.scrollBehavior,
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp,
                    ),
                ) {
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        SwitchPreference(
                            title = tr("acct_reimburse.show_on_account"),
                            modifier = Modifier.preferenceFlashTarget("reimburse.show_on_account"),
                            checked = settings.reimburseShowOnAccount,
                            onCheckedChange = { onUpdate(settings.copy(reimburseShowOnAccount = it)) },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        SwitchPreference(
                            title = tr("acct_reimburse.include_net_assets"),
                            modifier = Modifier.preferenceFlashTarget("reimburse.include_net_assets"),
                            checked = settings.reimburseIncludeInNetAssets,
                            onCheckedChange = { onUpdate(settings.copy(reimburseIncludeInNetAssets = it)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LinkSettingsPage(
    settings: AccountingSettings,
    onUpdate: (AccountingSettings) -> Unit,
    onBack: () -> Unit,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("acct_link.title"),
                expandable = false,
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
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .navigationBarsPadding(),
        ) {
            CenteredContentBox {
                LazyColumn(
                    state = scrollController.listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp,
                    ),
                ) {
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SwitchPreference(
                                title = tr("acct_link.auto_group"),
                                summary = tr("acct_link.auto_group_summary"),
                                checked = settings.linkAutoGroup,
                                onCheckedChange = { onUpdate(settings.copy(linkAutoGroup = it)) },
                            )
                        }
                    }
                }
            }
        }
    }
}
