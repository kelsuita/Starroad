package com.kelsuita.starroad.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelsuita.starroad.auto.AutoAssetManager
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.CurrencyEntity
import com.kelsuita.starroad.data.db.ImportLogEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.sync.bill.ExternalAccountMapStore
import com.kelsuita.starroad.sync.bill.ExternalBillImporter
import com.kelsuita.starroad.sync.bill.ExternalBillSource
import com.kelsuita.starroad.sync.bill.ParsedExternalBill
import com.kelsuita.starroad.sync.lch.LchImportException
import com.kelsuita.starroad.sync.lch.LchImportRepository
import com.kelsuita.starroad.sync.lch.LchImportStage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun BackupPage(
    importRepository: LchImportRepository,
    importLogs: List<ImportLogEntity>,
    database: StarroadDatabase? = null,
    currentBookId: Long = 1L,
    accounts: List<AccountEntity> = emptyList(),
    currencies: Map<Int, CurrencyEntity> = emptyMap(),
    smallCategories: List<CategorySmallEntity> = emptyList(),
    onImported: () -> Unit = {},
    onBack: () -> Unit,
    onOpenLocalBackup: () -> Unit,
    onOpenWebDavBackup: () -> Unit,
    onShowNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val isScrolled by remember(listState, scrollBehavior) {
        derivedStateOf { listState.canScrollBackward || scrollBehavior.state.overscrollOffset < -1f }
    }

    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var pendingName by remember { mutableStateOf("") }
    var showConfirm by remember { mutableStateOf(false) }

    var importing by remember { mutableStateOf(false) }
    var progressText by remember { mutableStateOf("") }

    var resultTitle by remember { mutableStateOf("") }
    var resultBody by remember { mutableStateOf("") }
    var showResult by remember { mutableStateOf(false) }

    // External CSV bill import (WeChat / Alipay / CSV) with Xiaoxing-style account linking
    var parsedBill by remember { mutableStateOf<ParsedExternalBill?>(null) }
    var showExternalLinkSheet by remember { mutableStateOf(false) }
    var pickingExtAccountName by remember { mutableStateOf<String?>(null) }
    val externalAccountMap = remember { mutableStateMapOf<String, Long>() }
    val activeAccounts = remember(accounts) { accounts.filter { it.isDeleted == 0 } }
    val accountNameMap = remember(activeAccounts) { activeAccounts.associate { it.id to it.name } }

    val csvPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            importing = true
            progressText = tr("backup.import_progress_reading")
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: ByteArray(0)
                    ExternalBillImporter.parseBytes(bytes)
                }.getOrNull()
            }
            importing = false
            if (parsed == null || parsed.records.isEmpty()) {
                onShowNotice(tr("backup.import_bill_empty"))
                return@launch
            }
            val saved = ExternalAccountMapStore.loadMappings(context)
            val suggested = ExternalBillImporter.suggestAccountMappings(
                externalAccountNames = parsed.externalAccountNames,
                accounts = activeAccounts,
                savedMappings = saved,
            )
            externalAccountMap.clear()
            externalAccountMap.putAll(suggested)
            parsedBill = parsed
            showExternalLinkSheet = true
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val displayName = queryDisplayName(context, uri) ?: "backup.lch"
        if (!displayName.lowercase(Locale.ROOT).endsWith(".lch")) {
            resultTitle = tr("backup.import_failed_title")
            resultBody = tr("backup.import_failed_body", tr("backup.error.stage.read"), tr("backup.error.not_lch"))
            showResult = true
            return@rememberLauncherForActivityResult
        }
        pendingUri = uri
        pendingName = displayName
        showConfirm = true
    }

    fun startImport(uri: Uri, name: String) {
        importing = true
        progressText = tr("backup.import_progress_reading")
        scope.launch {
            var tempFile: File? = null
            try {
                tempFile = withContext(Dispatchers.IO) {
                    val out = File(context.cacheDir, "lch_import_${System.currentTimeMillis()}.lch")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        out.outputStream().use { output -> input.copyTo(output) }
                    } ?: throw LchImportException(
                        stage = LchImportStage.READ,
                        detail = "Cannot open selected URI",
                        messageKey = "backup.error.empty_file",
                    )
                    out
                }
                val mapped = importRepository.importFromFile(
                    file = tempFile,
                    displayName = name,
                    onStage = { stage ->
                        progressText = when (stage) {
                            LchImportStage.READ -> tr("backup.import_progress_reading")
                            LchImportStage.DECRYPT, LchImportStage.VERSION -> tr("backup.import_progress_decrypting")
                            LchImportStage.PARSE, LchImportStage.VALIDATE -> tr("backup.import_progress_parsing")
                            LchImportStage.WRITE -> tr("backup.import_progress_writing")
                        }
                    },
                )
                if (mapped.autoAccountMaps.isNotEmpty()) {
                    AutoAssetManager.importFromXiaoxing(context, mapped.autoAccountMaps)
                }
                onImported()
                resultTitle = tr("backup.import_success_title")
                resultBody = tr(
                    "backup.import_success_body",
                    mapped.importLog.sourceVersion ?: "4.0.8",
                    name,
                    mapped.totalRecords,
                    mapped.mappedRecords,
                    mapped.detailTotal,
                    mapped.detailActive,
                    mapped.relationPairCount,
                    mapped.templates.size,
                    mapped.cyclePlans.size,
                    mapped.chartSummaryCount,
                    mapped.importedSettings.syncedSettingCount,
                    mapped.autoRuleRecords,
                    mapped.warningCount,
                )
                showResult = true
                if (mapped.legacyLockDiscarded) {
                    onShowNotice(tr("backup.import_legacy_lock_discarded"))
                }
            } catch (e: LchImportException) {
                val reason = e.messageKey?.let { key ->
                    if (e.messageArgs.isEmpty()) tr(key) else tr(key, *e.messageArgs)
                } ?: e.detail
                resultTitle = tr("backup.import_failed_title")
                resultBody = tr("backup.import_failed_body", tr(e.stage.labelKey), reason)
                showResult = true
            } catch (e: Exception) {
                resultTitle = tr("backup.import_failed_title")
                resultBody = tr("backup.import_failed_body", tr("backup.error.stage.read"), e.message ?: "unknown")
                showResult = true
            } finally {
                tempFile?.delete()
                importing = false
                pendingUri = null
            }
        }
    }

    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("backup.title"),
                expandable = true,
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = isScrolled,
                scrollBehavior = scrollBehavior,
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
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollBehavior))
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 24.dp + navBarBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "backup_hint") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            Text(
                                text = tr("backup.hint"),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }

                    item(key = "backup_starroad_entries") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            ArrowPreference(
                                title = tr("backup.local_title"),
                                modifier = Modifier.preferenceFlashTarget("backup.local"),
                                summary = tr("backup.local_summary"),
                                startAction = {
                                    Icon(
                                        imageVector = iconBackup,
                                        contentDescription = null,
                                        modifier = Modifier.padding(end = 16.dp),
                                        tint = MiuixTheme.colorScheme.onSurface,
                                    )
                                },
                                onClick = onOpenLocalBackup,
                            )
                            ArrowPreference(
                                title = tr("backup.cloud_title"),
                                modifier = Modifier.preferenceFlashTarget("backup.webdav"),
                                summary = tr("backup.cloud_summary"),
                                startAction = {
                                    Icon(
                                        imageVector = iconBackup,
                                        contentDescription = null,
                                        modifier = Modifier.padding(end = 16.dp),
                                        tint = MiuixTheme.colorScheme.onSurface,
                                    )
                                },
                                onClick = onOpenWebDavBackup,
                            )
                        }
                    }

                    item(key = "backup_import_lch") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            ArrowPreference(
                                title = tr("backup.import_lch_title"),
                                modifier = Modifier.preferenceFlashTarget("backup.lch_import"),
                                summary = tr("backup.import_lch_summary"),
                                startAction = {
                                    Icon(
                                        imageVector = iconImport,
                                        contentDescription = null,
                                        modifier = Modifier.padding(end = 16.dp),
                                        tint = MiuixTheme.colorScheme.onSurface,
                                    )
                                },
                                onClick = { filePicker.launch(arrayOf("*/*")) },
                            )
                            if (database != null) {
                                ArrowPreference(
                                    title = tr("backup.import_bill_title"),
                                    summary = tr("backup.import_bill_summary"),
                                    startAction = {
                                        Icon(
                                            imageVector = iconImport,
                                            contentDescription = null,
                                            modifier = Modifier.padding(end = 16.dp),
                                            tint = MiuixTheme.colorScheme.onSurface,
                                        )
                                    },
                                    onClick = { csvPicker.launch(arrayOf("text/*", "application/csv", "*/*")) },
                                )
                            }
                        }
                    }

                    item(key = "backup_logs") {
                        CardSection(tr("backup.last_import_section")) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                if (importLogs.isEmpty()) {
                                    BasicComponent(title = tr("backup.last_import_empty"))
                                } else {
                                    importLogs.forEach { log ->
                                        BasicComponent(
                                            title = log.fileName.orEmpty(),
                                            summary = tr(
                                                "backup.last_import_item",
                                                log.sourceVersion.orEmpty(),
                                                dateFmt.format(Date(log.importedAtMs)),
                                            ),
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

    // Keep dialogs composed outside lazy items so exit animations complete cleanly.
    AppConfirmDialog(
        show = showConfirm,
        title = tr("backup.import_confirm_title"),
        summary = tr("backup.import_confirm_message", pendingName),
        confirmText = tr("backup.import_confirm_action"),
        destructive = true,
        onConfirm = {
            val uri = pendingUri
            val name = pendingName
            showConfirm = false
            if (uri != null) startImport(uri, name)
        },
        onDismissRequest = {
            showConfirm = false
            pendingUri = null
        },
    )

    AppLoadingDialog(
        show = importing,
        title = tr("backup.import_progress_title"),
        message = progressText,
    )

    AppMessageDialog(
        show = showResult,
        title = resultTitle,
        summary = resultBody,
        onDismiss = { showResult = false },
    )

    // External CSV bill account linking sheet (mirrors Xiaoxing ImportAccountActivity)
    AppBottomSheet(
        show = showExternalLinkSheet,
        title = tr("backup.import_bill_link_title"),
        onDismissRequest = { showExternalLinkSheet = false },
    ) { sheetPadding ->
        val bill = parsedBill
        val sourceLabel = when (bill?.source) {
            ExternalBillSource.WECHAT -> tr("backup.import_bill_source_wechat")
            ExternalBillSource.ALIPAY -> tr("backup.import_bill_source_alipay")
            else -> tr("backup.import_bill_source_csv")
        }
        val unlinkedCount = bill?.externalAccountNames?.count { (externalAccountMap[it] ?: 0L) <= 0L } ?: 0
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
            if (bill != null) {
                Text(
                    text = tr(
                        "backup.import_bill_link_summary",
                        sourceLabel,
                        bill.records.size,
                        bill.externalAccountNames.size,
                    ),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(bill.externalAccountNames, key = { it }) { extName ->
                        val mappedId = externalAccountMap[extName] ?: 0L
                        val mappedName = accountNameMap[mappedId]
                        SheetCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
                            ArrowPreference(
                                title = extName,
                                endActions = {
                                    Text(
                                        text = mappedName ?: tr("backup.import_bill_need_link"),
                                        style = MiuixTheme.textStyles.body2,
                                        color = if (mappedName != null) {
                                            MiuixTheme.colorScheme.primary
                                        } else {
                                            SettingsAccents.Orange
                                        },
                                    )
                                },
                                onClick = { pickingExtAccountName = extName },
                            )
                        }
                    }
                }
                Button(
                    onClick = {
                        val db = database ?: return@Button
                        if (activeAccounts.isEmpty()) {
                            onShowNotice(tr("backup.import_bill_no_account"))
                            return@Button
                        }
                        if (unlinkedCount > 0) {
                            onShowNotice(tr("backup.import_bill_unlinked_tip", unlinkedCount))
                            return@Button
                        }
                        showExternalLinkSheet = false
                        val mappingsCopy = externalAccountMap.toMap()
                        scope.launch {
                            importing = true
                            progressText = tr("backup.import_progress_writing")
                            try {
                                ExternalAccountMapStore.saveMappings(context, mappingsCopy)
                                val res = ExternalBillImporter.importIntoDatabase(
                                    database = db,
                                    bookId = currentBookId,
                                    records = bill.records,
                                    accountMappings = mappingsCopy,
                                    fallbackAccountId = activeAccounts.first().id,
                                    accounts = activeAccounts,
                                    currencies = currencies,
                                    smallCategories = smallCategories,
                                )
                                onShowNotice(tr("backup.import_bill_done", res.importedCount, res.skippedCount + bill.skippedRows))
                            } catch (e: Exception) {
                                onShowNotice(tr("backup.import_failed", e.message ?: ""))
                            } finally {
                                importing = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(
                        text = tr("backup.import_bill_confirm", bill.records.size),
                        color = MiuixTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }

    AppDialog(
        show = pickingExtAccountName != null,
        title = tr("backup.import_bill_pick_account"),
        summary = pickingExtAccountName,
        onDismissRequest = { pickingExtAccountName = null },
    ) {
        val currentExt = pickingExtAccountName
        val currentMappedId = currentExt?.let { externalAccountMap[it] } ?: 0L
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SheetCard(modifier = Modifier.fillMaxWidth()) {
                activeAccounts.forEach { acc ->
                    BasicComponent(
                        title = acc.name,
                        summary = acc.cardNum?.takeIf { it.isNotBlank() } ?: acc.remark?.takeIf { it.isNotBlank() },
                        endActions = {
                            if (currentMappedId == acc.id) {
                                Icon(iconOk, contentDescription = null, tint = MiuixTheme.colorScheme.primary)
                            }
                        },
                        onClick = {
                            if (currentExt != null) {
                                externalAccountMap[currentExt] = acc.id
                            }
                            pickingExtAccountName = null
                        },
                    )
                }
            }
        }
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}.getOrNull()
