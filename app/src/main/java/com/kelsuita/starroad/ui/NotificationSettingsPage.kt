package com.kelsuita.starroad.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.StarroadApplication
import com.kelsuita.starroad.data.ReminderSettings
import com.kelsuita.starroad.data.notificationsAllowed
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.sync.QuickRecordNotification
import com.kelsuita.starroad.sync.ReminderScheduler
import java.util.Locale
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun NotificationSettingsPage(
    settings: ReminderSettings,
    onUpdate: (ReminderSettings) -> Unit,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()
    var allowed by remember { mutableStateOf(notificationsAllowed(context)) }
    var pendingUpdate by remember { mutableStateOf<ReminderSettings?>(null) }
    var editingHourTarget by remember { mutableStateOf<String?>(null) }
    var draftHour by remember { mutableIntStateOf(20) }

    val quickBarApp = context.applicationContext as? StarroadApplication
    fun syncQuickBarNow(next: ReminderSettings) {
        if (quickBarApp != null) {
            QuickRecordNotification.syncAsync(quickBarApp.appScope, context, quickBarApp.database, next)
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                val nowAllowed = notificationsAllowed(context)
                allowed = nowAllowed
                val pending = pendingUpdate
                if (nowAllowed && pending != null) {
                    pendingUpdate = null
                    onUpdate(pending)
                    ReminderScheduler.sync(context, pending)
                    syncQuickBarNow(pending)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun openSystemNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        allowed = notificationsAllowed(context)
        val pending = pendingUpdate
        if (granted && pending != null) {
            pendingUpdate = null
            onUpdate(pending)
            ReminderScheduler.sync(context, pending)
            syncQuickBarNow(pending)
        } else if (!granted) {
            val activity = context as? Activity
            val permanentlyDenied = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
            if (permanentlyDenied) {
                openSystemNotificationSettings()
            } else {
                pendingUpdate = null
            }
            onShowNotice(tr("notify.permission_denied"))
        }
    }

    fun applyUpdate(next: ReminderSettings) {
        onUpdate(next)
        ReminderScheduler.sync(context, next)
        syncQuickBarNow(next)
    }

    fun ensurePermissionAndUpdate(next: ReminderSettings) {
        if (!notificationsAllowed(context)) {
            pendingUpdate = next
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                openSystemNotificationSettings()
            }
            onShowNotice(tr("notify.permission_needed"))
            return
        }
        applyUpdate(next)
    }

    fun formatHour(h: Int): String = String.format(Locale.ROOT, "%02d:00", h.coerceIn(0, 23))

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("settings.notifications"),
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
                SettingsScrollColumn(
                    scrollState = scrollController.scrollState,
                    scrollBehavior = scrollController.scrollBehavior,
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp + navBarBottomPadding(),
                    ),
                ) {
                    CardSection(tr("notify.section_system")) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            ArrowPreference(
                                title = tr("notify.system_entry"),
                                modifier = Modifier.preferenceFlashTarget("notify.system"),
                                summary = tr(if (allowed) "notify.permission_granted" else "notify.permission_denied"),
                                onClick = { openSystemNotificationSettings() },
                            )
                        }
                    }

                    CardSection(tr("notify.section_reminders")) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            ReminderRow(
                                title = tr("notify.daily_title"),
                                modifier = Modifier.preferenceFlashTarget("notify.daily"),
                                summary = tr("notify.time_summary", formatHour(settings.dailyHour)),
                                checked = settings.dailyEnabled,
                                onCheckedChange = { enable ->
                                    val next = settings.copy(dailyEnabled = enable)
                                    if (enable) ensurePermissionAndUpdate(next) else applyUpdate(next)
                                },
                                onPickTime = {
                                    draftHour = settings.dailyHour
                                    editingHourTarget = "daily"
                                },
                            )
                            ReminderRow(
                                title = tr("notify.credit_setting_title"),
                                modifier = Modifier.preferenceFlashTarget("notify.credit"),
                                summary = tr("notify.time_summary", formatHour(settings.creditRepayHour)),
                                checked = settings.creditRepayEnabled,
                                onCheckedChange = { enable ->
                                    val next = settings.copy(creditRepayEnabled = enable)
                                    if (enable) ensurePermissionAndUpdate(next) else applyUpdate(next)
                                },
                                onPickTime = {
                                    draftHour = settings.creditRepayHour
                                    editingHourTarget = "credit"
                                },
                            )
                            ReminderRow(
                                title = tr("notify.borrow_setting_title"),
                                modifier = Modifier.preferenceFlashTarget("notify.borrow"),
                                summary = tr("notify.time_summary", formatHour(settings.borrowDueHour)),
                                checked = settings.borrowDueEnabled,
                                onCheckedChange = { enable ->
                                    val next = settings.copy(borrowDueEnabled = enable)
                                    if (enable) ensurePermissionAndUpdate(next) else applyUpdate(next)
                                },
                                onPickTime = {
                                    draftHour = settings.borrowDueHour
                                    editingHourTarget = "borrow"
                                },
                            )
                            SwitchPreference(
                                title = tr("notify.update_setting_title"),
                                modifier = Modifier.preferenceFlashTarget("notify.update"),
                                summary = tr("notify.update_setting_summary"),
                                checked = settings.updateNotifications,
                                onCheckedChange = { enable ->
                                    val next = settings.copy(updateNotifications = enable)
                                    if (enable) ensurePermissionAndUpdate(next) else applyUpdate(next)
                                },
                            )
                        }
                    }

                    CardSection(tr("notify.section_quick_bar")) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SwitchPreference(
                                title = tr("notify.quick_bar_title"),
                                summary = tr("notify.quick_bar_summary"),
                                checked = settings.persistentQuickBarEnabled,
                                onCheckedChange = { enable ->
                                    val next = settings.copy(persistentQuickBarEnabled = enable)
                                    if (enable) ensurePermissionAndUpdate(next) else applyUpdate(next)
                                },
                            )
                            MiuixExpandableContent(expanded = settings.persistentQuickBarEnabled) {
                                val modeLabels = listOf(
                                    tr("notify.quick_bar_mode_today"),
                                    tr("notify.quick_bar_mode_month"),
                                    tr("notify.quick_bar_mode_simple"),
                                )
                                AppDropdownPreference(
                                    title = tr("notify.quick_bar_mode"),
                                    items = modeLabels,
                                    selectedIndex = settings.persistentQuickBarMode.coerceIn(0, modeLabels.lastIndex),
                                    onSelectedIndexChange = { idx ->
                                        val next = settings.copy(persistentQuickBarMode = idx)
                                        applyUpdate(next)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    AppBottomSheet(
        show = editingHourTarget != null,
        title = tr("notify.pick_hour_title"),
        onDismissRequest = { editingHourTarget = null },
        startAction = { SheetTextAction(text = tr("common.cancel"), icon = iconClose, onClick = { editingHourTarget = null }) },
    ) { insets ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = insets.calculateTopPadding() + 8.dp, bottom = insets.calculateBottomPadding() + 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NumberPicker(
                value = draftHour.coerceIn(0, 23),
                onValueChange = { draftHour = it },
                range = 0..23,
                visibleItemCount = 5,
                wrapAround = true,
                label = { h -> formatHour(h) },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    val h = draftHour.coerceIn(0, 23)
                    val next = when (editingHourTarget) {
                        "daily" -> settings.copy(dailyHour = h)
                        "credit" -> settings.copy(creditRepayHour = h)
                        "borrow" -> settings.copy(borrowDueHour = h)
                        else -> settings
                    }
                    applyUpdate(next)
                    editingHourTarget = null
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
private fun ReminderRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onPickTime: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BasicComponent(
        title = title,
        modifier = modifier,
        summary = summary,
        onClick = onPickTime,
        endActions = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                )
            }
        },
    )
}
