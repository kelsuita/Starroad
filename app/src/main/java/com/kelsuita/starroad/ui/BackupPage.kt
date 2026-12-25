package com.kelsuita.starroad.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.auto.AutoAssetManager
import com.kelsuita.starroad.data.db.ImportLogEntity
import com.kelsuita.starroad.data.tr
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
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun BackupPage(
    importRepository: LchImportRepository,
    importLogs: List<ImportLogEntity>,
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
    val isScrolled = listState.canScrollBackward || scrollBehavior.state.overscrollOffset < -1f

    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var pendingName by remember { mutableStateOf("") }
    var showConfirm by remember { mutableStateOf(false) }

    var importing by remember { mutableStateOf(false) }
    var progressText by remember { mutableStateOf("") }

    var resultTitle by remember { mutableStateOf("") }
    var resultBody by remember { mutableStateOf("") }
    var showResult by remember { mutableStateOf(false) }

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
                    item(key = "backup_import_lch") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            SettingsEntryRow(
                                title = tr("backup.import_lch_title"),
                                modifier = Modifier.preferenceFlashTarget("backup.lch_import"),
                                summary = tr("backup.import_lch_summary"),
                                icon = { SettingsEntryIcon(SettingsAccents.Orange, iconImport) },
                                onClick = { filePicker.launch(arrayOf("*/*")) },
                            )
                        }
                    }

                    item(key = "backup_starroad_entries") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            SettingsEntryRow(
                                title = tr("backup.local_title"),
                                modifier = Modifier.preferenceFlashTarget("backup.local"),
                                summary = tr("backup.local_summary"),
                                icon = { SettingsEntryIcon(SettingsAccents.Blue, iconBackupData) },
                                onClick = onOpenLocalBackup,
                            )
                            SettingsEntryRow(
                                title = tr("backup.cloud_title"),
                                modifier = Modifier.preferenceFlashTarget("backup.webdav"),
                                summary = tr("backup.cloud_summary"),
                                icon = { SettingsEntryIcon(SettingsAccents.Teal, iconCloud) },
                                onClick = onOpenWebDavBackup,
                            )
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
}

private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}.getOrNull()
