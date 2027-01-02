package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.BackupArchive
import com.kelsuita.starroad.data.BackupOptions
import com.kelsuita.starroad.data.BackupPayload
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.sync.WebDavBackup
import com.kelsuita.starroad.sync.WebDavBackupLock
import com.kelsuita.starroad.sync.WebDavBackupScheduler
import com.kelsuita.starroad.sync.WebDavBackupService
import com.kelsuita.starroad.sync.WebDavSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun WebDavBackupPage(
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
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    val initUrl = remember { prefs.webDavBackupUrl().ifBlank { WebDavSettings.DEFAULT_URL } }
    val initAccount = remember { prefs.webDavBackupAccount() }
    val initPassword = remember {
        runCatching { WebDavSettings.decryptPassword(prefs.encryptedWebDavBackupPassword()) }.getOrDefault("")
    }
    val initSecret = remember {
        runCatching { WebDavSettings.decryptPassword(prefs.encryptedWebDavBackupSecret()) }.getOrDefault("")
    }
    val urlState = rememberTextFieldState(initUrl)
    val accountState = rememberTextFieldState(initAccount)
    val passwordState = rememberTextFieldState(initPassword)
    val secretState = rememberTextFieldState(initSecret)

    var autoEnabled by remember { mutableStateOf(prefs.webDavBackupEnabled()) }
    var intervalHours by remember { mutableIntStateOf(prefs.webDavBackupIntervalHours()) }
    var keepCount by remember { mutableIntStateOf(prefs.webDavBackupKeep()) }
    var wifiOnly by remember { mutableStateOf(prefs.webDavBackupWifiOnly()) }
    var quickSyncEnabled by remember { mutableStateOf(prefs.quickSyncEnabled()) }
    var lastAt by remember { mutableStateOf(prefs.webDavBackupLastAt()) }
    var failure by remember { mutableStateOf(prefs.webDavBackupFailure()) }
    var remoteList by remember { mutableStateOf<List<WebDavBackup>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    var showOptionsSheet by remember { mutableStateOf(false) }
    var pendingOptions by remember { mutableStateOf(BackupOptions()) }
    var showExportPassword by remember { mutableStateOf(false) }
    var showQuickSyncNotice by remember { mutableStateOf(false) }

    var restoreTarget by remember { mutableStateOf<WebDavBackup?>(null) }
    var showRestorePassword by remember { mutableStateOf(false) }
    var restorePwError by remember { mutableStateOf("") }
    var pendingPayload by remember { mutableStateOf<BackupPayload?>(null) }
    var deleteTarget by remember { mutableStateOf<WebDavBackup?>(null) }

    val service = remember(context, database, prefs) { WebDavBackupService(context, database, prefs) }

    fun refreshRemote() {
        if (!prefs.webDavBackupConfigured()) return
        scope.launch {
            runCatching { service.list() }
                .onSuccess { remoteList = it }
                .onFailure { onShowNotice(tr("webdav.list_failed", it.message ?: "")) }
        }
    }

    LaunchedEffect(Unit) { refreshRemote() }

    fun saveAndTest() {
        if (busy) return
        val url = urlState.text.toString().trim()
        val account = accountState.text.toString().trim()
        val pw = passwordState.text.toString()
        val sec = secretState.text.toString()
        if (url.isBlank() || account.isBlank() || pw.isBlank()) {
            onShowNotice(tr("webdav.config_incomplete"))
            return
        }
        busy = true
        scope.launch {
            val res = runCatching { service.testConnection(url, account, pw) }
            busy = false
            res.onSuccess {
                prefs.saveWebDavConfig(
                    url = url,
                    account = account,
                    encryptedPassword = WebDavSettings.encryptPassword(pw),
                    encryptedSecret = WebDavSettings.encryptPassword(sec),
                )
                WebDavBackupScheduler.ensure(context, prefs)
                onShowNotice(tr("webdav.test_ok"))
                refreshRemote()
            }.onFailure {
                onShowNotice(tr("webdav.test_failed", it.message ?: ""))
            }
        }
    }

    fun runManualBackup(options: BackupOptions, password: String?) {
        if (busy) return
        busy = true
        scope.launch {
            val res = runCatching {
                WebDavBackupLock.withLock {
                    service.backup(options = options, password = password)
                }
            }
            busy = false
            res.onSuccess {
                lastAt = prefs.webDavBackupLastAt()
                failure = null
                refreshRemote()
                onShowNotice(tr("backup.export_success", it.name))
            }.onFailure {
                onShowNotice(tr("backup.backup_failed", it.message ?: ""))
            }
        }
    }

    fun tryRestore(target: WebDavBackup, password: String?) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val payload = WebDavBackupLock.withLock {
                    service.restore(target, password)
                }
                busy = false
                showRestorePassword = false
                restorePwError = ""
                val oldPayload = pendingPayload
                pendingPayload = payload
                if (oldPayload != null) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching { oldPayload.close() }
                    }
                }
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
                title = tr("backup.cloud_title"),
                glass = blurActive,
                pageBackground = pageBackground,
                backdrop = pageBackdrop,
                isContentScrolled = scrollController.isScrolled,
                scrollBehavior = scrollController.scrollBehavior,
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                },
                actions = {
                    TopBarIconButton(onClick = { refreshRemote() }, icon = iconRefresh, contentDescription = tr("common.retry"), tint = MiuixTheme.colorScheme.onSurface)
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .imePadding(),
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
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        CardSection(tr("webdav.section_config")) {
                            Card(
                                Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                androidx.compose.foundation.layout.Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    TextField(
                                        state = urlState,
                                        label = tr("webdav.url"),
                                        useLabelAsPlaceholder = true,
                                        lineLimits = TextFieldLineLimits.SingleLine,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    TextField(
                                        state = accountState,
                                        label = tr("webdav.account"),
                                        useLabelAsPlaceholder = true,
                                        lineLimits = TextFieldLineLimits.SingleLine,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    TextField(
                                        state = passwordState,
                                        label = tr("webdav.password"),
                                        useLabelAsPlaceholder = true,
                                        lineLimits = TextFieldLineLimits.SingleLine,
                                        outputTransformation = StarroadPasswordMask,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    TextField(
                                        state = secretState,
                                        label = tr("webdav.auto_secret"),
                                        useLabelAsPlaceholder = true,
                                        lineLimits = TextFieldLineLimits.SingleLine,
                                        outputTransformation = StarroadPasswordMask,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Text(
                                        text = tr("webdav.auto_secret_hint"),
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    Button(
                                        onClick = ::saveAndTest,
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColorsPrimary(),
                                    ) {
                                        Text(tr("webdav.save_and_test"), color = MiuixTheme.colorScheme.onPrimary)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            ArrowPreference(
                                title = tr("backup.backup_now"),
                                startAction = {
                                    Icon(
                                        imageVector = iconBackup,
                                        contentDescription = null,
                                        tint = MiuixTheme.colorScheme.onSurface,
                                    )
                                },
                                onClick = {
                                    if (!prefs.webDavBackupConfigured()) onShowNotice(tr("webdav.config_incomplete"))
                                    else showOptionsSheet = true
                                },
                            )
                        }
                    }

                    item {
                        CardSection(tr("backup.section_auto")) {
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
                                        prefs.setWebDavBackupEnabled(it)
                                        WebDavBackupScheduler.ensure(context, prefs)
                                    },
                                )
                                AppDropdownPreference(
                                    title = tr("backup.interval"),
                                    items = intervalLabels,
                                    selectedIndex = intervalOptions.indexOf(intervalHours).coerceAtLeast(0),
                                    onSelectedIndexChange = { idx ->
                                        intervalHours = intervalOptions[idx]
                                        prefs.setWebDavBackupIntervalHours(intervalHours)
                                        WebDavBackupScheduler.ensure(context, prefs)
                                    },
                                )
                                AppDropdownPreference(
                                    title = tr("backup.keep"),
                                    items = keepLabels,
                                    selectedIndex = keepOptions.indexOf(keepCount).coerceAtLeast(0),
                                    onSelectedIndexChange = { idx ->
                                        keepCount = keepOptions[idx]
                                        prefs.setWebDavBackupKeep(keepCount)
                                    },
                                )
                                SwitchPreference(
                                    title = tr("backup.wifi_only"),
                                    checked = wifiOnly,
                                    onCheckedChange = {
                                        wifiOnly = it
                                        prefs.setWebDavBackupWifiOnly(it)
                                        WebDavBackupScheduler.ensure(context, prefs)
                                    },
                                )
                                SwitchPreference(
                                    title = tr("quicksync.title"),
                                    summary = tr("quicksync.summary"),
                                    checked = quickSyncEnabled,
                                    onCheckedChange = { enable ->
                                        if (enable && !prefs.quickSyncNoticeShown()) {
                                            showQuickSyncNotice = true
                                        } else {
                                            quickSyncEnabled = enable
                                            prefs.setQuickSyncEnabled(enable)
                                        }
                                    },
                                )
                            }
                        }
                    }

                    item {
                        CardSection(tr("webdav.remote_files")) {
                            Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                if (remoteList.isEmpty()) {
                                    BasicComponent(title = tr("backup.files_empty"))
                                } else {
                                    remoteList.forEachIndexed { idx, file ->
                                        BasicComponent(
                                            title = file.name,
                                            summary = "${if (file.modified > 0L) dateFmt.format(Date(file.modified)) else "--"} · ${formatBytes(file.length)}",
                                            onClick = {
                                                restoreTarget = file
                                                tryRestore(file, null)
                                            },
                                            endActions = {
                                                IconButton(onClick = { deleteTarget = file }) {
                                                    Icon(iconDelete, tr("common.delete"), modifier = Modifier.size(18.dp), tint = MiuixTheme.colorScheme.error)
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
            runManualBackup(pendingOptions, pw.takeIf { it.isNotEmpty() })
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
            tryRestore(target, pw)
        },
        onDismiss = {
            showRestorePassword = false
            restoreTarget = null
        },
    )

    AppConfirmDialog(
        show = showQuickSyncNotice,
        title = tr("quicksync.title"),
        summary = tr("quicksync.notice_body"),
        confirmText = tr("common.confirm"),
        onConfirm = {
            showQuickSyncNotice = false
            prefs.setQuickSyncNoticeShown()
            quickSyncEnabled = true
            prefs.setQuickSyncEnabled(true)
        },
        onDismissRequest = { showQuickSyncNotice = false },
    )

    AppConfirmDialog(
        show = pendingPayload != null,
        title = tr("backup.restore_confirm_title"),
        summary = tr("backup.restore_confirm_summary"),
        confirmText = tr("backup.restore_action"),
        destructive = true,
        onConfirm = {
            val payload = pendingPayload ?: return@AppConfirmDialog
            val src = restoreTarget
            pendingPayload = null
            restoreTarget = null
            busy = true
            scope.launch {
                val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        WebDavBackupLock.withLock {
                            val r = BackupArchive.applyPayload(context, database, prefs, payload)
                            if (src != null) prefs.recordSync(src.name, prefs.lastLocalChangeAt())
                            r
                        }
                    }.also { payload.close() }
                }
                busy = false
                res.onSuccess {
                    lastAt = prefs.webDavBackupLastAt()
                    failure = prefs.webDavBackupFailure()
                    refreshRemote()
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
            val p = pendingPayload
            pendingPayload = null
            restoreTarget = null
            if (p != null) {
                scope.launch(kotlinx.coroutines.Dispatchers.IO) { p.close() }
            }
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
                runCatching { service.delete(target) }
                    .onSuccess {
                        refreshRemote()
                        onShowNotice(tr("common.deleted"))
                    }
                    .onFailure { onShowNotice(tr("webdav.delete_failed", it.message ?: "")) }
            }
        },
        onDismissRequest = { deleteTarget = null },
    )

    AppLoadingDialog(show = busy, title = tr("backup.working_title"), message = tr("backup.working_message"))
}
