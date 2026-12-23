package com.kelsuita.starroad.ui

import android.net.Uri
import android.provider.DocumentsContract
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.BackupArchive
import com.kelsuita.starroad.data.BackupOptions
import com.kelsuita.starroad.data.BackupPayload
import com.kelsuita.starroad.data.LocalBackupPolicy
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.sync.LocalBackupFile
import com.kelsuita.starroad.sync.LocalBackupService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun LocalBackupPage(
    database: StarroadDatabase,
    prefs: PreferencesStore,
    onRestored: () -> Unit,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val modalBackdrop = LocalModalBackdrop.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    var treeUriStr by remember { mutableStateOf(prefs.localBackupTreeUri()) }
    var folderLabel by remember { mutableStateOf("") }
    var deviceName by remember { mutableStateOf(LocalBackupService.deviceName(context, prefs)) }
    var autoEnabled by remember { mutableStateOf(prefs.localBackupEnabled()) }
    var intervalHours by remember { mutableIntStateOf(prefs.localBackupIntervalHours()) }
    var keepCount by remember { mutableIntStateOf(prefs.localBackupKeep()) }
    var wifiOnly by remember { mutableStateOf(prefs.localBackupWifiOnly()) }
    var lastAt by remember { mutableStateOf(prefs.localBackupLastAt()) }
    var failure by remember { mutableStateOf(prefs.localBackupFailure()) }
    var files by remember { mutableStateOf<List<LocalBackupFile>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    var showOptionsSheet by remember { mutableStateOf(false) }
    var pendingOptions by remember { mutableStateOf(BackupOptions()) }
    var showExportPassword by remember { mutableStateOf(false) }
    var showDeviceDialog by remember { mutableStateOf(false) }
    val deviceInput = rememberTextFieldState()

    var restoreTarget by remember { mutableStateOf<LocalBackupFile?>(null) }
    var showRestorePassword by remember { mutableStateOf(false) }
    var restorePwError by remember { mutableStateOf("") }
    var pendingPayload by remember { mutableStateOf<BackupPayload?>(null) }
    var deleteTarget by remember { mutableStateOf<LocalBackupFile?>(null) }

    fun refreshList() {
        val uri = LocalBackupService.treeUri(treeUriStr) ?: return
        scope.launch {
            folderLabel = withContext(Dispatchers.IO) { LocalBackupService.folderName(context, uri).orEmpty() }
            files = withContext(Dispatchers.IO) { runCatching { LocalBackupService.list(context, uri) }.getOrDefault(emptyList()) }
        }
    }

    LaunchedEffect(treeUriStr) { refreshList() }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (LocalBackupService.takePersistablePermission(context, uri)) {
            prefs.setLocalBackupTreeUri(uri.toString())
            treeUriStr = uri.toString()
            onShowNotice(tr("backup.folder_selected"))
        } else {
            onShowNotice(tr("backup.local_backup_permission"))
        }
    }

    fun executeExport(options: BackupOptions, password: String?) {
        val uri = LocalBackupService.treeUri(treeUriStr) ?: run {
            onShowNotice(tr("backup.pick_folder_first"))
            return
        }
        busy = true
        scope.launch {
            val result = runCatching {
                LocalBackupService.backupNow(context, database, prefs, uri, options, password)
            }
            busy = false
            result.onSuccess {
                lastAt = prefs.localBackupLastAt()
                failure = null
                refreshList()
                onShowNotice(tr("backup.export_success", it.name))
            }.onFailure {
                onShowNotice(tr("backup.export_failed", it.message ?: ""))
            }
        }
    }

    fun tryReadForRestore(target: LocalBackupFile, password: String?) {
        busy = true
        scope.launch {
            try {
                val payload = withContext(Dispatchers.IO) {
                    LocalBackupService.read(context, target.uri, password)
                }
                busy = false
                showRestorePassword = false
                restorePwError = ""
                pendingPayload = payload
            } catch (_: BackupArchive.BackupPasswordRequiredException) {
                busy = false
                restorePwError = ""
                showRestorePassword = true
            } catch (_: BackupArchive.BackupPasswordException) {
                busy = false
                restorePwError = tr("backup.error_wrong_password")
                showRestorePassword = true
            } catch (e: Exception) {
                busy = false
                showRestorePassword = false
                restoreTarget = null
                onShowNotice(tr("backup.restore_failed", e.message ?: ""))
            }
        }
    }

    val intervalOptions = listOf(1, 3, 6, 12, 24, 72)
    val intervalLabels = intervalOptions.map { tr("backup.interval_hours", it) }
    val keepOptions = listOf(10, 20, 30, 50, 100, 200)
    val keepLabels = keepOptions.map { tr("backup.keep_count", it) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("backup.local_title"),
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
                    TopBarIconButton(onClick = { refreshList() }, icon = iconRefresh, contentDescription = tr("common.retry"), tint = MiuixTheme.colorScheme.onSurface)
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
                            ArrowPreference(
                                title = tr("backup.local_folder"),
                                summary = folderLabel.ifBlank { tr("backup.local_folder_hint") },
                                onClick = { folderPicker.launch(LocalBackupService.defaultFolderUri()) },
                            )
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            ArrowPreference(
                                title = tr("backup.device_name"),
                                summary = LocalBackupPolicy.sanitizeDeviceName(deviceName),
                                onClick = {
                                    deviceInput.setTextAndPlaceCursorAtEnd(deviceName)
                                    showDeviceDialog = true
                                },
                            )
                        }
                    }

                    item {
                        Button(
                            onClick = {
                                if (treeUriStr.isBlank()) onShowNotice(tr("backup.pick_folder_first"))
                                else showOptionsSheet = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Text(tr("backup.backup_now"), color = MiuixTheme.colorScheme.onPrimary)
                        }
                    }

                    item { SmallTitle(tr("backup.section_auto")) }
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SwitchPreference(
                                title = tr("backup.auto_enabled"),
                                summary = when {
                                    failure != null -> tr(failure!!.first)
                                    lastAt > 0L -> tr("backup.last_time", dateFmt.format(Date(lastAt)))
                                    else -> tr("backup.last_never")
                                },
                                checked = autoEnabled,
                                onCheckedChange = {
                                    autoEnabled = it
                                    prefs.setLocalBackupEnabled(it)
                                },
                            )
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            AppDropdownPreference(
                                title = tr("backup.interval"),
                                items = intervalLabels,
                                selectedIndex = intervalOptions.indexOf(intervalHours).coerceAtLeast(0),
                                onSelectedIndexChange = { idx ->
                                    intervalHours = intervalOptions[idx]
                                    prefs.setLocalBackupIntervalHours(intervalHours)
                                },
                            )
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            AppDropdownPreference(
                                title = tr("backup.keep"),
                                items = keepLabels,
                                selectedIndex = keepOptions.indexOf(keepCount).coerceAtLeast(0),
                                onSelectedIndexChange = { idx ->
                                    keepCount = keepOptions[idx]
                                    prefs.setLocalBackupKeep(keepCount)
                                },
                            )
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            SwitchPreference(
                                title = tr("backup.wifi_only"),
                                checked = wifiOnly,
                                onCheckedChange = {
                                    wifiOnly = it
                                    prefs.setLocalBackupWifiOnly(it)
                                },
                            )
                        }
                    }

                    item { SmallTitle(tr("backup.local_files_section")) }
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            if (files.isEmpty()) {
                                BasicComponent(title = tr("backup.files_empty"))
                            } else {
                                files.forEachIndexed { idx, file ->
                                    BasicComponent(
                                        title = file.name,
                                        summary = "${dateFmt.format(Date(file.modified))} · ${formatBytes(file.size)}",
                                        onClick = {
                                            restoreTarget = file
                                            tryReadForRestore(file, null)
                                        },
                                        endActions = {
                                            IconButton(onClick = { deleteTarget = file }) {
                                                Icon(iconDelete, tr("common.delete"), modifier = Modifier.size(18.dp), tint = MiuixTheme.colorScheme.error)
                                            }
                                        },
                                    )
                                    if (idx < files.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    BackupOptionsSheet(
        show = showOptionsSheet,
        onConfirm = { opts ->
            pendingOptions = opts
            showExportPassword = true
        },
        onDismiss = { showOptionsSheet = false },
    )

    BackupPasswordDialog(
        show = showExportPassword,
        title = tr("backup.export_password_title"),
        summary = tr("backup.export_password_summary"),
        allowEmpty = true,
        onConfirm = { pw ->
            showExportPassword = false
            executeExport(pendingOptions, pw.takeIf { it.isNotEmpty() })
        },
        onDismiss = { showExportPassword = false },
    )

    BackupPasswordDialog(
        show = showRestorePassword,
        title = tr("backup.restore_password_title"),
        summary = tr("backup.restore_password_summary"),
        allowEmpty = false,
        errorText = restorePwError,
        onConfirm = { pw ->
            val target = restoreTarget ?: return@BackupPasswordDialog
            tryReadForRestore(target, pw)
        },
        onDismiss = {
            showRestorePassword = false
            restoreTarget = null
        },
    )

    AppConfirmDialog(
        show = pendingPayload != null,
        title = tr("backup.restore_confirm_title"),
        summary = tr("backup.restore_confirm_summary"),
        confirmText = tr("backup.restore_action"),
        destructive = true,
        onConfirm = {
            val payload = pendingPayload ?: return@AppConfirmDialog
            pendingPayload = null
            restoreTarget = null
            busy = true
            scope.launch {
                val res = runCatching {
                    BackupArchive.applyPayload(context, database, prefs, payload)
                }.also { payload.close() }
                busy = false
                res.onSuccess {
                    onRestored()
                    if (it.attachmentFailures > 0) {
                        onShowNotice(tr("backup.restore_done_with_failures", it.attachmentFailures))
                    } else {
                        onShowNotice(tr("backup.restore_done"))
                    }
                }.onFailure {
                    onShowNotice(tr("backup.restore_failed", it.message ?: ""))
                }
            }
        },
        onDismissRequest = {
            pendingPayload?.close()
            pendingPayload = null
            restoreTarget = null
        },
    )

    AppConfirmDialog(
        show = deleteTarget != null,
        title = tr("backup.delete_file_title"),
        summary = deleteTarget?.name.orEmpty(),
        confirmText = tr("common.delete"),
        destructive = true,
        onConfirm = {
            val target = deleteTarget ?: return@AppConfirmDialog
            deleteTarget = null
            scope.launch {
                withContext(Dispatchers.IO) { runCatching { LocalBackupService.delete(context, target) } }
                refreshList()
                onShowNotice(tr("common.deleted"))
            }
        },
        onDismissRequest = { deleteTarget = null },
    )

    if (blurActive && modalBackdrop != null) {
        AppGlassDialog(show = showDeviceDialog, backdrop = modalBackdrop, title = tr("backup.device_name"), onDismissRequest = { showDeviceDialog = false }) {
            SheetTextField(deviceInput, label = tr("backup.device_name"), useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogTextButton(text = tr("common.cancel"), onClick = { showDeviceDialog = false }, glass = true, modifier = Modifier.weight(1f))
                DialogTextButton(
                    text = tr("common.save"),
                    onClick = {
                        val cleaned = LocalBackupPolicy.sanitizeDeviceName(deviceInput.text.toString())
                        prefs.setDeviceNameOverride(cleaned)
                        deviceName = cleaned
                        showDeviceDialog = false
                    },
                    glass = true,
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                )
            }
        }
    } else {
        OverlayDialog(show = showDeviceDialog, title = tr("backup.device_name"), onDismissRequest = { showDeviceDialog = false }) {
            TextField(deviceInput, label = tr("backup.device_name"), useLabelAsPlaceholder = true, lineLimits = TextFieldLineLimits.SingleLine, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                DialogTextButton(text = tr("common.cancel"), onClick = { showDeviceDialog = false }, glass = false, modifier = Modifier.weight(1f))
                DialogTextButton(
                    text = tr("common.save"),
                    onClick = {
                        val cleaned = LocalBackupPolicy.sanitizeDeviceName(deviceInput.text.toString())
                        prefs.setDeviceNameOverride(cleaned)
                        deviceName = cleaned
                        showDeviceDialog = false
                    },
                    glass = false,
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                )
            }
        }
    }

    AppLoadingDialog(show = busy, title = tr("backup.working_title"), message = tr("backup.working_message"))
}

internal fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.ROOT, "%.2f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}
