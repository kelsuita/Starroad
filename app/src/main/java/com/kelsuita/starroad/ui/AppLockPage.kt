package com.kelsuita.starroad.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import top.yukonga.miuix.kmp.utils.overScrollVertical
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.AppLock
import com.kelsuita.starroad.data.AppLockSettings
import com.kelsuita.starroad.data.Biometrics
import com.kelsuita.starroad.data.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.RadioButton
import top.yukonga.miuix.kmp.basic.Scaffold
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
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val StarroadPasswordMask = OutputTransformation {
    replace(0, length, "•".repeat(length))
}

@Composable
internal fun AppLockSettingsPage(
    settings: AppLockSettings,
    biometricAvailable: Boolean,
    onUpdateSettings: (AppLockSettings) -> Unit,
    onSavePassword: suspend (password: String, enableLock: Boolean) -> Boolean,
    onVerifyPassword: (String) -> Boolean,
    onDisableAndClearPassword: () -> Unit,
    onLockNow: () -> Unit,
    onOpenBackup: () -> Unit,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()

    var showCreateOrChangeDialog by remember { mutableStateOf(false) }
    var dialogEnablePending by remember { mutableStateOf(false) }
    var dialogRequiresCurrent by remember { mutableStateOf(false) }
    var showDisableDialog by remember { mutableStateOf(false) }
    var showAutoLockSheet by remember { mutableStateOf(false) }
    var showBioTimeoutSheet by remember { mutableStateOf(false) }
    var showAutoBioSheet by remember { mutableStateOf(false) }
    var bioVerifying by remember { mutableStateOf(false) }
    val latestSettings by rememberUpdatedState(settings)

    fun requestBiometricEnable(enable: Boolean) {
        if (!enable) {
            onUpdateSettings(latestSettings.copy(biometricEnabled = false))
            return
        }
        if (bioVerifying) return
        val activity = context.findActivity()
        if (!biometricAvailable || activity == null) {
            onShowNotice(tr("app_lock.biometric_verify_failed"))
            return
        }
        bioVerifying = true
        val started = Biometrics.authenticate(
            activity = activity,
            title = tr("app_lock.biometric_verify_title"),
            negativeText = tr("common.cancel"),
        ) { ok ->
            bioVerifying = false
            if (ok) {
                onUpdateSettings(latestSettings.copy(biometricEnabled = true))
            } else {
                onShowNotice(tr("app_lock.biometric_verify_failed"))
            }
        }
        if (!started) {
            bioVerifying = false
            onShowNotice(tr("app_lock.biometric_verify_failed"))
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("settings.security"),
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
                    CardSection(tr("app_lock.section_security")) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SwitchPreference(
                                title = tr("app_lock.title"),
                                modifier = Modifier.preferenceFlashTarget("app_lock.toggle"),
                                summary = tr("app_lock.summary"),
                                checked = settings.enabled,
                                onCheckedChange = { enable ->
                                    if (enable) {
                                        dialogEnablePending = true
                                        dialogRequiresCurrent = settings.hasPin
                                        showCreateOrChangeDialog = true
                                    } else {
                                        showDisableDialog = true
                                    }
                                },
                            )
                            AnimatedVisibility(
                                visible = settings.enabled,
                                enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
                            ) {
                                OptionDividerColumn {
                                    ArrowPreference(
                                        title = tr("app_lock.lock_now"),
                                        summary = tr("app_lock.lock_now_summary"),
                                        onClick = onLockNow,
                                    )
                                    SwitchPreference(
                                        title = tr("app_lock.screen_off"),
                                        summary = tr("app_lock.screen_off_summary"),
                                        checked = settings.lockOnScreenOff,
                                        onCheckedChange = { onUpdateSettings(settings.copy(lockOnScreenOff = it)) },
                                    )
                                    SwitchPreference(
                                        title = tr("app_lock.persist"),
                                        summary = tr("app_lock.persist_summary"),
                                        checked = settings.persistUnlocked,
                                        onCheckedChange = { onUpdateSettings(settings.copy(persistUnlocked = it)) },
                                    )
                                    AnimatedVisibility(
                                        visible = settings.persistUnlocked,
                                        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                                        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
                                    ) {
                                        OptionDividerColumn {
                                            SwitchPreference(
                                                title = tr("app_lock.lock_after_reboot"),
                                                summary = tr("app_lock.lock_after_reboot_summary"),
                                                checked = settings.lockAfterReboot,
                                                onCheckedChange = { onUpdateSettings(settings.copy(lockAfterReboot = it)) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MiuixExpandableContent(expanded = settings.enabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CardSection(tr("app_lock.section_auto")) {
                                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                    ArrowPreference(
                                        title = autoLockLabel(settings.autoLockSeconds),
                                        modifier = Modifier.preferenceFlashTarget("app_lock.auto_lock"),
                                        summary = tr("app_lock.auto_summary"),
                                        onClick = { showAutoLockSheet = true },
                                    )
                                }
                            }

                            CardSection(tr("app_lock.section_biometric")) {
                                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                    SwitchPreference(
                                        title = tr("app_lock.biometric"),
                                        modifier = Modifier.preferenceFlashTarget("app_lock.biometric"),
                                        summary = if (biometricAvailable || settings.biometricEnabled) {
                                            tr("app_lock.biometric_summary")
                                        } else {
                                            tr("app_lock.biometric_unavailable")
                                        },
                                        checked = settings.biometricEnabled,
                                        enabled = (biometricAvailable || settings.biometricEnabled) && !bioVerifying,
                                        onCheckedChange = ::requestBiometricEnable,
                                    )
                                    AnimatedVisibility(
                                        visible = settings.biometricEnabled,
                                        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                                        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
                                    ) {
                                        OptionDividerColumn {
                                            SwitchPreference(
                                                title = tr("app_lock.biometric_confirm"),
                                                summary = tr("app_lock.biometric_confirm_summary"),
                                                checked = settings.biometricRequireConfirmation,
                                                onCheckedChange = { onUpdateSettings(settings.copy(biometricRequireConfirmation = it)) },
                                            )
                                            ArrowPreference(
                                                title = tr("app_lock.auto_biometric"),
                                                summary = tr(if (settings.autoUnlockBiometric) "app_lock.auto_biometric_on" else "app_lock.auto_biometric_off"),
                                                onClick = { showAutoBioSheet = true },
                                            )
                                            ArrowPreference(
                                                title = tr("app_lock.biometric_timeout"),
                                                summary = biometricTimeoutLabel(settings.biometricTimeoutSeconds),
                                                onClick = { showBioTimeoutSheet = true },
                                            )
                                        }
                                    }
                                }
                            }

                            CardSection(tr("app_lock.section_password")) {
                                Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                                    ArrowPreference(
                                        title = tr("app_lock.change_password"),
                                        onClick = {
                                            dialogEnablePending = false
                                            dialogRequiresCurrent = true
                                            showCreateOrChangeDialog = true
                                        },
                                    )
                                    ArrowPreference(
                                        title = tr("app_lock.backup_before_forgot"),
                                        summary = tr("app_lock.backup_before_forgot_summary"),
                                        onClick = onOpenBackup,
                                    )
                                }
                            }
                        }
                    }

                    // Privacy section is ALWAYS visible regardless of whether AppLock is enabled.
                    CardSection(tr("app_lock.section_privacy")) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            SwitchPreference(
                                title = tr("app_lock.allow_screenshots"),
                                modifier = Modifier.preferenceFlashTarget("app_lock.screenshot"),
                                summary = tr("app_lock.allow_screenshots_summary"),
                                checked = settings.allowScreenshots,
                                onCheckedChange = { onUpdateSettings(settings.copy(allowScreenshots = it)) },
                            )
                        }
                    }
                }
            }
        }
    }

    PasswordSetupDialog(
        show = showCreateOrChangeDialog,
        requireCurrent = dialogRequiresCurrent,
        onVerifyCurrent = onVerifyPassword,
        onConfirm = { pw ->
            val ok = onSavePassword(pw, dialogEnablePending)
            if (ok) {
                showCreateOrChangeDialog = false
                onShowNotice(tr("common.saved"))
            }
        },
        onDismiss = { showCreateOrChangeDialog = false },
    )

    PasswordVerifyDisableDialog(
        show = showDisableDialog,
        onVerify = onVerifyPassword,
        onConfirmed = {
            showDisableDialog = false
            onDisableAndClearPassword()
            onShowNotice(tr("app_lock.disabled_notice"))
        },
        onDismiss = { showDisableDialog = false },
    )

    RadioSheet(
        show = showAutoLockSheet,
        title = tr("app_lock.section_auto"),
        items = AppLock.AutoLockChoices.map { it to autoLockLabel(it) },
        selected = settings.autoLockSeconds,
        onSelect = { sec ->
            onUpdateSettings(settings.copy(autoLockSeconds = sec))
            showAutoLockSheet = false
        },
        onDismiss = { showAutoLockSheet = false },
    )

    RadioSheet(
        show = showBioTimeoutSheet,
        title = tr("app_lock.biometric_timeout"),
        items = AppLock.BiometricTimeoutChoices.map { it to biometricTimeoutLabel(it) },
        selected = settings.biometricTimeoutSeconds,
        onSelect = { sec ->
            onUpdateSettings(settings.copy(biometricTimeoutSeconds = sec))
            showBioTimeoutSheet = false
        },
        onDismiss = { showBioTimeoutSheet = false },
    )

    RadioSheet(
        show = showAutoBioSheet,
        title = tr("app_lock.auto_biometric"),
        items = listOf(
            true to tr("app_lock.auto_biometric_on"),
            false to tr("app_lock.auto_biometric_off"),
        ),
        selected = settings.autoUnlockBiometric,
        onSelect = { v ->
            onUpdateSettings(settings.copy(autoUnlockBiometric = v))
            showAutoBioSheet = false
        },
        onDismiss = { showAutoBioSheet = false },
    )
}

@Composable
private fun <T> RadioSheet(
    show: Boolean,
    title: String,
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AppBottomSheet(
        show = show,
        title = title,
        onDismissRequest = onDismiss,
        endAction = { SheetTextAction(text = tr("common.close"), icon = iconClose, onClick = onDismiss) },
    ) { insets ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.68f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .selectableGroup()
                .padding(top = insets.calculateTopPadding() + 8.dp, bottom = insets.calculateBottomPadding() + 16.dp),
        ) {
            SheetCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                insideMargin = PaddingValues(0.dp),
            ) {
                items.forEach { (value, label) ->
                    RadioButtonPreference(
                        title = label,
                        selected = value == selected,
                        onClick = { onSelect(value) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PasswordSetupDialog(
    show: Boolean,
    requireCurrent: Boolean,
    onVerifyCurrent: (String) -> Boolean,
    onConfirm: suspend (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val currentState = remember { TextFieldState("") }
    val newState = remember { TextFieldState("") }
    val confirmState = remember { TextFieldState("") }
    var currentVisible by remember { mutableStateOf(false) }
    var newVisible by remember { mutableStateOf(false) }
    var confirmVisible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(show) {
        if (show) {
            currentState.setTextAndPlaceCursorAtEnd("")
            newState.setTextAndPlaceCursorAtEnd("")
            confirmState.setTextAndPlaceCursorAtEnd("")
            currentVisible = false
            newVisible = false
            confirmVisible = false
            error = ""
            busy = false
        }
    }

    fun submit() {
        if (busy) return
        val pw = AppLock.normalizePassword(newState.text.toString())
        if (pw == null) {
            error = tr("app_lock.password_length_error")
            return
        }
        if (pw != confirmState.text.toString()) {
            error = tr("app_lock.password_mismatch")
            return
        }
        if (!requireCurrent) {
            error = ""
            busy = true
            scope.launch {
                try { onConfirm(pw) } finally { busy = false }
            }
            return
        }
        val curText = currentState.text.toString()
        busy = true
        scope.launch {
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                onVerifyCurrent(curText)
            }
            busy = false
            if (!ok) {
                error = tr("app_lock.password_wrong")
            } else {
                error = ""
                busy = true
                try { onConfirm(pw) } finally { busy = false }
            }
        }
    }

    val title = tr(if (requireCurrent) "app_lock.change_password" else "app_lock.create_password")
    val body: @Composable (Boolean) -> Unit = { glass ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight(0.65f)
                .overScrollVertical()
                .verticalScroll(rememberScrollState(), overscrollEffect = null),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (requireCurrent) {
                PasswordField(currentState, tr("app_lock.current_password"), currentVisible, glass) { currentVisible = !currentVisible }
            }
            PasswordField(newState, tr("app_lock.new_password"), newVisible, glass) { newVisible = !newVisible }
            PasswordField(confirmState, tr("app_lock.confirm_password"), confirmVisible, glass) { confirmVisible = !confirmVisible }
            if (error.isNotEmpty()) {
                Text(error, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.error)
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (glass) 12.dp else 20.dp)) {
                DialogTextButton(text = tr("common.cancel"), onClick = onDismiss, glass = glass, enabled = !busy, modifier = Modifier.weight(1f))
                DialogTextButton(
                    text = tr("common.confirm"),
                    onClick = ::submit,
                    glass = glass,
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                )
            }
        }
    }

    AppDialog(show = show, title = title, onDismissRequest = { if (!busy) onDismiss() }) {
        body(LocalSheetGlass.current)
    }
}

@Composable
private fun PasswordVerifyDisableDialog(
    show: Boolean,
    onVerify: (String) -> Boolean,
    onConfirmed: () -> Unit,
    onDismiss: () -> Unit,
) {
    val blurActive = LocalBlurActive.current
    val modalBackdrop = LocalModalBackdrop.current
    val scope = rememberCoroutineScope()
    val input = remember { TextFieldState("") }
    var visible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(show) {
        if (show) {
            input.setTextAndPlaceCursorAtEnd("")
            visible = false
            error = ""
            busy = false
        }
    }

    fun submit() {
        if (busy) return
        busy = true
        val candidate = input.text.toString()
        scope.launch {
            val ok = withContext(Dispatchers.Default) { onVerify(candidate) }
            busy = false
            if (ok) {
                error = ""
                onConfirmed()
            } else {
                error = tr("app_lock.password_wrong")
            }
        }
    }

    val body: @Composable (Boolean) -> Unit = { glass ->
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PasswordField(input, tr("app_lock.current_password"), visible, glass) { visible = !visible }
            if (error.isNotEmpty()) {
                Text(error, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.error)
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (glass) 12.dp else 20.dp)) {
                DialogTextButton(
                    text = tr("common.cancel"),
                    onClick = onDismiss,
                    glass = glass,
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                )
                DialogTextButton(
                    text = tr("app_lock.disable_confirm"),
                    onClick = ::submit,
                    glass = glass,
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    destructive = true,
                )
            }
        }
    }

    val title = tr("app_lock.disable_title")
    val summary = tr("app_lock.disable_summary")
    AppDialog(show = show, title = title, summary = summary, onDismissRequest = { if (!busy) onDismiss() }) {
        body(LocalSheetGlass.current)
    }
}

@Composable
private fun PasswordField(
    state: TextFieldState,
    label: String,
    visible: Boolean,
    glass: Boolean,
    onToggleVisible: () -> Unit,
) {
    val eye: @Composable () -> Unit = {
        IconButton(onClick = onToggleVisible, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = if (visible) iconHide else iconShow,
                contentDescription = tr(if (visible) "common.hide_password" else "common.show_password"),
                modifier = Modifier.size(18.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
    if (glass) {
        GlassTextField(
            state = state,
            label = label,
            useLabelAsPlaceholder = true,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            outputTransformation = if (visible) null else StarroadPasswordMask,
            trailingIcon = eye,
            modifier = Modifier.fillMaxWidth(),
        )
    } else {
        TextField(
            state = state,
            label = label,
            useLabelAsPlaceholder = true,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            outputTransformation = if (visible) null else StarroadPasswordMask,
            trailingIcon = eye,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun AppLockGate(
    settings: AppLockSettings,
    onVerifyPassword: (String) -> Boolean,
    retryAfterMillis: () -> Long,
    failedAttempts: () -> Int,
    biometricAllowed: () -> Boolean,
    onUnlocked: (usedBiometric: Boolean) -> Unit,
    onExit: () -> Unit,
    interactive: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val passwordState = remember { TextFieldState("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var verifying by remember { mutableStateOf(false) }
    var unlockError by remember { mutableStateOf("") }
    var shakeTick by remember { mutableIntStateOf(0) }
    val shake = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    val focusRequester = remember { FocusRequester() }
    var retryAfter by remember { mutableLongStateOf(retryAfterMillis()) }
    var attempts by remember { mutableIntStateOf(failedAttempts()) }
    var bioBusy by remember { mutableStateOf(false) }
    var bioReady by remember { mutableStateOf(false) }
    var bioMessage by remember { mutableStateOf("") }
    val interactiveNow by rememberUpdatedState(interactive)
    val unlockNow by rememberUpdatedState(onUnlocked)
    val blurActive = LocalBlurActive.current

    fun startBiometric() {
        if (!interactiveNow || bioBusy) return
        bioMessage = ""
        if (!biometricAllowed()) {
            bioMessage = tr("app_lock.biometric_password_required")
            return
        }
        val activity = context.findActivity() ?: run {
            bioMessage = tr("app_lock.biometric_verify_failed")
            return
        }
        bioBusy = true
        val started = Biometrics.authenticate(
            activity = activity,
            title = tr("app_lock.biometric_prompt_title"),
            negativeText = tr("app_lock.use_password"),
        ) { ok ->
            bioBusy = false
            if (!interactiveNow) return@authenticate
            if (ok) {
                if (settings.biometricRequireConfirmation) bioReady = true
                else unlockNow(true)
            }
        }
        if (!started) {
            bioBusy = false
            bioMessage = tr("app_lock.biometric_verify_failed")
        }
    }

    var autoPrompted by remember { mutableStateOf(false) }
    LaunchedEffect(interactive, settings.biometricEnabled, settings.autoUnlockBiometric) {
        if (interactive && !autoPrompted && settings.biometricEnabled && settings.autoUnlockBiometric && biometricAllowed()) {
            autoPrompted = true
            startBiometric()
        }
    }

    LaunchedEffect(interactive) {
        if (!interactive) {
            verifying = false
            autoPrompted = false
            bioReady = false
            unlockError = ""
            bioMessage = ""
            return@LaunchedEffect
        }
        if (retryAfter <= 0L && !(settings.biometricEnabled && settings.autoUnlockBiometric && biometricAllowed())) {
            withFrameNanos { }
            if (interactiveNow) {
                try {
                    focusRequester.requestFocus()
                } catch (_: IllegalStateException) {
                }
            }
        }
    }

    LaunchedEffect(retryAfter > 0L) {
        while (retryAfter > 0L) {
            delay(1_000)
            retryAfter = retryAfterMillis()
        }
    }

    AppBackHandler(enabled = interactive) { onExit() }

    LaunchedEffect(shakeTick) {
        if (shakeTick == 0) return@LaunchedEffect
        shake.snapTo(0f)
        shake.animateTo(
            0f,
            keyframes {
                durationMillis = 360
                0f at 0
                -10f at 60
                10f at 120
                -6f at 180
                6f at 240
                0f at 360
            },
        )
    }

    fun submit() {
        if (!interactiveNow || verifying || retryAfter > 0L) return
        val candidate = passwordState.text.toString()
        if (candidate.isEmpty()) return
        verifying = true
        unlockError = ""
        scope.launch {
            try {
                val ok = withContext(Dispatchers.Default) { onVerifyPassword(candidate) }
                if (!interactiveNow) return@launch
                if (ok) {
                    passwordState.setTextAndPlaceCursorAtEnd("")
                    passwordVisible = false
                    unlockNow(false)
                } else {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    shakeTick++
                    passwordState.setTextAndPlaceCursorAtEnd("")
                    retryAfter = retryAfterMillis()
                    attempts = failedAttempts()
                    unlockError = if (retryAfter > 0L) "" else tr("app_lock.password_wrong")
                }
            } finally {
                verifying = false
            }
        }
    }

    val sysBars = WindowInsets.systemBars.asPaddingValues()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .overScrollVertical()
                .padding(
                    start = 24.dp,
                    end = 24.dp,
                    top = sysBars.calculateTopPadding() + 32.dp,
                    bottom = (if (imeVisible()) 0.dp else sysBars.calculateBottomPadding()) + 32.dp,
                ),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .squircleSurface(color = MiuixTheme.colorScheme.tertiaryContainer, cornerRadius = 26.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = iconSecurity,
                        contentDescription = null,
                        modifier = Modifier.size(38.dp),
                        tint = MiuixTheme.colorScheme.onTertiaryContainer,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = tr("app_lock.locked_title"),
                        style = MiuixTheme.textStyles.title2,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = tr("app_lock.locked_summary"),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val gateFieldModifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { translationX = shake.value.dp.toPx() }
                        .focusRequester(focusRequester)
                    val gateTrailingIcon: @Composable () -> Unit = {
                        IconButton(
                            onClick = { passwordVisible = !passwordVisible },
                            enabled = interactive && !verifying,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = if (passwordVisible) iconHide else iconShow,
                                contentDescription = tr(if (passwordVisible) "common.hide_password" else "common.show_password"),
                                modifier = Modifier.size(18.dp),
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                    TextField(
                        state = passwordState,
                        modifier = gateFieldModifier,
                        enabled = interactive && !verifying && retryAfter <= 0L,
                        label = tr("app_lock.password_label"),
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        onKeyboardAction = { submit() },
                        outputTransformation = if (passwordVisible) null else StarroadPasswordMask,
                        trailingIcon = gateTrailingIcon,
                    )
                    if (unlockError.isNotEmpty() && retryAfter <= 0L) {
                        Text(unlockError, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.error)
                    }
                    AnimatedVisibility(visible = AppLock.warnsAttemptsLeft(attempts, retryAfter)) {
                        Text(
                            tr("app_lock.attempts_left", AppLock.remainingFreeAttempts(attempts)),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    AnimatedVisibility(visible = retryAfter > 0L) {
                        Text(
                            tr("app_lock.cooldown", (retryAfter + 999L) / 1000L),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.error,
                        )
                    }

                    Button(
                        onClick = ::submit,
                        enabled = interactive && !verifying && retryAfter <= 0L && passwordState.text.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text(tr("app_lock.unlock_button"), color = MiuixTheme.colorScheme.onPrimary)
                    }

                    if (bioReady) {
                        Button(
                            onClick = { if (interactive) onUnlocked(true) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Text(tr("app_lock.biometric_confirm_button"), color = MiuixTheme.colorScheme.onPrimary)
                        }
                    } else if (settings.biometricEnabled) {
                        val allowed = biometricAllowed()
                        if (!allowed) {
                            Text(
                                tr("app_lock.biometric_password_required"),
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        TextButton(
                            text = tr("app_lock.biometric_unlock_button"),
                            onClick = { if (interactive) startBiometric() },
                            enabled = interactive && !bioBusy && allowed,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (bioMessage.isNotEmpty()) {
                        Text(bioMessage, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

private fun autoLockLabel(seconds: Int): String = when (seconds) {
    0 -> tr("app_lock.delay_immediate")
    60 -> tr("app_lock.delay_1m")
    300 -> tr("app_lock.delay_5m")
    900 -> tr("app_lock.delay_15m")
    1800 -> tr("app_lock.delay_30m")
    3600 -> tr("app_lock.delay_1h")
    14400 -> tr("app_lock.delay_4h")
    else -> tr("app_lock.delay_never")
}

private fun biometricTimeoutLabel(seconds: Long): String = when (seconds) {
    0L -> tr("app_lock.bio_every_time")
    8L * 60 * 60 -> tr("app_lock.bio_8h")
    24L * 60 * 60 -> tr("app_lock.bio_1d")
    7L * 24 * 60 * 60 -> tr("app_lock.bio_7d")
    14L * 24 * 60 * 60 -> tr("app_lock.bio_14d")
    else -> tr("app_lock.delay_never")
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
