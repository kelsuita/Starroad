package com.kelsuita.starroad

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowInsetsControllerCompat
import com.kelsuita.starroad.data.AppLock
import com.kelsuita.starroad.data.AppLockSettings
import com.kelsuita.starroad.data.AppUpdates
import com.kelsuita.starroad.data.Biometrics
import com.kelsuita.starroad.data.CustomFontManager
import com.kelsuita.starroad.data.FontDownloads
import com.kelsuita.starroad.data.ImageStorageCleaner
import com.kelsuita.starroad.data.UpdateNotifications
import com.kelsuita.starroad.sync.ChinaHolidayService
import com.kelsuita.starroad.sync.CurrencyRateService
import com.kelsuita.starroad.sync.LocalBackupService
import com.kelsuita.starroad.sync.QuickRecordNotification
import com.kelsuita.starroad.sync.QuickSync
import com.kelsuita.starroad.sync.QuickSyncOutcome
import com.kelsuita.starroad.sync.ReminderNotifications
import com.kelsuita.starroad.sync.ReminderScheduler
import com.kelsuita.starroad.sync.WebDavBackup
import com.kelsuita.starroad.sync.WebDavBackupScheduler
import com.kelsuita.starroad.ui.AppLockGate
import com.kelsuita.starroad.ui.StarroadTheme
import com.kelsuita.starroad.ui.searchLayerHost
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme

class MainActivity : ComponentActivity() {
    private var resumeTick by mutableIntStateOf(0)
    private var pendingDeepRoute by mutableStateOf<String?>(null)
    private var appLocked by mutableStateOf(false)
    private var lockSettings by mutableStateOf(AppLockSettings())
    private var pausedAt = 0L

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_SCREEN_OFF) return
            val prefs = (application as StarroadApplication).preferences
            val settings = prefs.appLockSettings()
            if (!settings.enabled || !settings.lockOnScreenOff) return
            prefs.clearAppLockPersistedUnlock()
            lockSettings = settings
            appLocked = true
            pausedAt = 0L
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        val app = application as StarroadApplication
        val prefs = app.preferences
        ContextCompat.registerReceiver(
            this,
            screenOffReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        UpdateNotifications.ensureChannel(this)
        ReminderNotifications.ensureChannels(this)
        if (savedInstanceState != null) {
            appLocked = savedInstanceState.getBoolean(STATE_APP_LOCKED, false)
            pausedAt = savedInstanceState.getLong(STATE_PAUSED_AT, 0L)
        } else {
            handleLaunchIntent(intent)
        }
        refreshAppLock(initial = savedInstanceState == null)

        setContent {
            var seeded by remember { mutableStateOf(app.seedDeferred.isCompleted) }
            LaunchedEffect(Unit) {
                app.seedDeferred.await()
                seeded = true
            }
            var appearance by remember { mutableStateOf(prefs.appearance()) }
            var accountingSettings by remember { mutableStateOf(prefs.accountingSettings()) }
            var displaySettings by remember { mutableStateOf(prefs.displaySettings()) }
            var reminderSettings by remember { mutableStateOf(prefs.reminderSettings()) }
            var extensionSettings by remember { mutableStateOf(prefs.extensionSettings()) }
            var developerMode by remember { mutableStateOf(prefs.developerMode()) }
            var bookThemeIndex by remember { mutableIntStateOf(0) }

            val blockCapture = appLocked || !lockSettings.allowScreenshots
            LaunchedEffect(blockCapture) {
                if (blockCapture) {
                    window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    setRecentsScreenshotEnabled(!blockCapture)
                }
            }
            val biometricAvailable = remember(resumeTick) { Biometrics.isAvailable(this@MainActivity) }
            val quickSyncConflict by app.quickSyncConflict.collectAsState()

            StarroadThemeHost(
                appearance = appearance,
                forceBlurOff = false,
                monetSeedTick = resumeTick,
                bookThemeIndex = bookThemeIndex,
            ) { dark, monetAvailable ->
                LaunchedEffect(dark) {
                    WindowInsetsControllerCompat(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
                val surfaceArgb = MiuixTheme.colorScheme.surface.toArgb()
                LaunchedEffect(surfaceArgb) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        setTaskDescription(
                            ActivityManager.TaskDescription.Builder()
                                .setPrimaryColor(surfaceArgb)
                                .setBackgroundColor(surfaceArgb)
                                .setStatusBarColor(surfaceArgb)
                                .setNavigationBarColor(surfaceArgb)
                                .build(),
                        )
                    }
                }
                val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
                LaunchedEffect(appLocked) {
                    if (appLocked) focusManager.clearFocus(force = true)
                }
                Box(Modifier.fillMaxSize()) {
                    if (seeded) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .searchLayer(active = !appLocked),
                        ) {
                            StarroadApp(
                                activity = this@MainActivity,
                                database = app.database,
                                prefs = prefs,
                                importRepository = app.importRepository,
                                detailRepository = app.detailRepository,
                                cycleRepository = app.cycleRepository,
                                budgetRepository = app.budgetRepository,
                                templateRepository = app.templateRepository,
                                masterDataRepository = app.masterDataRepository,
                                appearance = appearance,
                                accountingSettings = accountingSettings,
                                displaySettings = displaySettings,
                                reminderSettings = reminderSettings,
                                extensionSettings = extensionSettings,
                                lockSettings = lockSettings,
                                biometricAvailable = biometricAvailable,
                                developerMode = developerMode,
                                monetAvailable = monetAvailable,
                                dark = dark,
                                appLocked = appLocked,
                                resumeTick = resumeTick,
                                pendingDeepRoute = pendingDeepRoute,
                                quickSyncConflict = quickSyncConflict,
                                onClearDeepRoute = { pendingDeepRoute = null },
                                onClearQuickSyncConflict = { app.clearQuickSyncConflict() },
                                onReloadAllSettings = {
                                    appearance = prefs.appearance()
                                    accountingSettings = prefs.accountingSettings()
                                    displaySettings = prefs.displaySettings()
                                    reminderSettings = prefs.reminderSettings()
                                    extensionSettings = prefs.extensionSettings()
                                    developerMode = prefs.developerMode()
                                },
                                onToggleAmountsHidden = {
                                    val next = appearance.copy(amountsHidden = !appearance.amountsHidden)
                                    prefs.setAppearance(next)
                                    appearance = next
                                },
                                onUpdateAppearance = { next ->
                                    prefs.setAppearance(next)
                                    appearance = next
                                },
                                onUpdateAccountingSettings = { next ->
                                    prefs.setAccountingSettings(next)
                                    accountingSettings = next
                                },
                                onUpdateDisplaySettings = { next ->
                                    prefs.setDisplaySettings(next)
                                    displaySettings = next
                                },
                                onUpdateReminderSettings = { next ->
                                    prefs.setReminderSettings(next)
                                    reminderSettings = next
                                },
                                onUpdateExtensionSettings = { next ->
                                    prefs.setExtensionSettings(next)
                                    extensionSettings = next
                                },
                                onUpdateLockSettings = { next ->
                                    prefs.setAppLockAutoSeconds(next.autoLockSeconds)
                                    prefs.setAppLockOnScreenOff(next.lockOnScreenOff)
                                    prefs.setAppLockAllowScreenshots(next.allowScreenshots)
                                    prefs.setAppLockPersistUnlocked(next.persistUnlocked)
                                    prefs.setAppLockAfterReboot(next.lockAfterReboot)
                                    prefs.setAppLockBiometric(next.biometricEnabled)
                                    prefs.setAppLockBioConfirm(next.biometricRequireConfirmation)
                                    prefs.setAppLockBioTimeout(next.biometricTimeoutSeconds)
                                    prefs.setAppLockBioAuto(next.autoUnlockBiometric)
                                    lockSettings = prefs.appLockSettings()
                                },
                                onSaveLockPassword = { pw, enable ->
                                    val hash = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                        AppLock.hashPin(pw)
                                    }
                                    prefs.savePinHash(hash, pw.length, enable)
                                    if (enable) {
                                        prefs.recordUnlock(false, System.currentTimeMillis(), deviceBootCount(), SystemClock.elapsedRealtime())
                                    }
                                    lockSettings = prefs.appLockSettings()
                                    true
                                },
                                onVerifyLockPassword = { pw -> verifyStoredPassword(prefs, pw) },
                                onDisableAndClearLock = {
                                    prefs.clearPinAndDisableLock()
                                    lockSettings = prefs.appLockSettings()
                                    appLocked = false
                                },
                                onLockNow = {
                                    if (lockSettings.enabled) {
                                        prefs.clearAppLockPersistedUnlock()
                                        appLocked = true
                                    }
                                },
                                onSetDeveloperMode = { enabled ->
                                    prefs.setDeveloperMode(enabled)
                                    developerMode = enabled
                                    if (!enabled) appearance = prefs.appearance()
                                },
                                onLanguageChange = { lang ->
                                    prefs.setLanguage(lang)
                                },
                                onBookThemeChange = { bookThemeIndex = it },
                            )
                        }
                    }

                            AnimatedVisibility(
                                visible = appLocked,
                                enter = EnterTransition.None,
                                exit = fadeOut(tween(260)),
                            ) {
                                AppLockGate(
                                    settings = lockSettings,
                                    interactive = appLocked,
                                    onVerifyPassword = { candidate ->
                                        val ok = verifyStoredPassword(prefs, candidate)
                                        if (ok) prefs.clearPinFailures() else prefs.recordPinFailure()
                                        ok
                                    },
                                    retryAfterMillis = { prefs.pinRetryAfterMillis() },
                                    failedAttempts = { prefs.pinFailedAttempts() },
                                    biometricAllowed = {
                                        !AppLock.biometricExpired(
                                            prefs.lastPinUnlockAt(),
                                            System.currentTimeMillis(),
                                            lockSettings.biometricTimeoutSeconds,
                                        )
                                    },
                                    onUnlocked = { usedBiometric ->
                                        prefs.recordUnlock(
                                            usedBiometric = usedBiometric,
                                            now = System.currentTimeMillis(),
                                            bootCount = deviceBootCount(),
                                            elapsedMs = SystemClock.elapsedRealtime(),
                                        )
                                        appLocked = false
                                        app.triggerForegroundSync()
                                    },
                                    onExit = { finish() },
                                )
                            }
                }
            }
        }
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (_: IllegalArgumentException) {
        }
        super.onDestroy()
    }

    override fun onPause() {
        val prefs = (application as StarroadApplication).preferences
        if (!isChangingConfigurations) {
            val now = System.currentTimeMillis()
            pausedAt = now
            val settings = prefs.appLockSettings()
            if (settings.enabled && settings.persistUnlocked && !appLocked) {
                prefs.setAppLockBackgroundAt(now)
            }
            com.kelsuita.starroad.auto.vector.BgeEmbedder.releaseIfLoadedAsync(120_000L)
        }
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        val app = application as StarroadApplication
        val prefs = app.preferences
        refreshAppLock()
        // Matches Xiaoxing MainActivity: always restore visibility in recents on resume;
        // excludeFromRecents only takes effect when exiting via Back gesture/button.
        applyExcludeFromRecents(false)
        AppUpdates.checkOnOpen(this, BuildConfig.VERSION_NAME)
        ReminderScheduler.sync(this, prefs.reminderSettings())
        WebDavBackupScheduler.ensure(this, prefs)
        if (!appLocked) {
            app.triggerForegroundSync()
        }
        resumeTick++
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_APP_LOCKED, appLocked)
        outState.putLong(STATE_PAUSED_AT, pausedAt)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun verifyStoredPassword(prefs: com.kelsuita.starroad.data.PreferencesStore, candidate: String): Boolean {
        val stored = prefs.pinHash()
        if (stored.isBlank()) return false
        return AppLock.verifyPin(candidate, stored)
    }

    private fun deviceBootCount(): Int = runCatching {
        Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, -1)
    }.getOrDefault(-1)

    private fun refreshAppLock(initial: Boolean = false) {
        val prefs = (application as StarroadApplication).preferences
        val settings = prefs.appLockSettings()
        lockSettings = settings
        if (!settings.enabled || !AppLock.usable(settings)) {
            appLocked = false
            return
        }
        val now = System.currentTimeMillis()
        if (initial) {
            val persisted = settings.persistUnlocked &&
                prefs.hasValidPersistedUnlock(deviceBootCount(), SystemClock.elapsedRealtime(), settings.lockAfterReboot)
            if (!persisted) {
                appLocked = true
            } else {
                val bgAt = prefs.appLockBackgroundAt()
                val elapsed = if (bgAt > 0L) now - bgAt else -1L
                appLocked = AppLock.shouldLock(true, settings.autoLockSeconds, elapsed)
            }
        } else if (!appLocked && pausedAt > 0L) {
            if (AppLock.shouldLock(true, settings.autoLockSeconds, now - pausedAt)) {
                appLocked = true
            }
            pausedAt = 0L
        }
    }

    internal fun exitToBackgroundByBack() {
        val exclude = (application as StarroadApplication).preferences.extensionSettings().excludeFromRecents
        applyExcludeFromRecents(exclude)
        if (!moveTaskToBack(true)) {
            finish()
        }
    }

    private fun applyExcludeFromRecents(exclude: Boolean) {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        am.appTasks?.forEach { task ->
            try {
                task.setExcludeFromRecents(exclude)
            } catch (_: Exception) {
            }
        }
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(AppUpdates.EXTRA_INSTALL_UPDATE, false)) {
            intent.removeExtra(AppUpdates.EXTRA_INSTALL_UPDATE)
            AppUpdates.install(this)
        } else if (intent.getBooleanExtra(AppUpdates.EXTRA_OPEN_UPDATE, false)) {
            intent.removeExtra(AppUpdates.EXTRA_OPEN_UPDATE)
            AppUpdates.reopenDialog()
        }
        if (intent.getBooleanExtra(FontDownloads.EXTRA_OPEN_FONT_SETTINGS, false)) {
            intent.removeExtra(FontDownloads.EXTRA_OPEN_FONT_SETTINGS)
            pendingDeepRoute = "custom_font"
        }
        intent.getStringExtra(ReminderNotifications.EXTRA_OPEN_ROUTE)?.let { route ->
            pendingDeepRoute = route
            intent.removeExtra(ReminderNotifications.EXTRA_OPEN_ROUTE)
        }
    }

    private companion object {
        const val STATE_APP_LOCKED = "starroad_app_locked"
        const val STATE_PAUSED_AT = "starroad_paused_at"
    }
}
