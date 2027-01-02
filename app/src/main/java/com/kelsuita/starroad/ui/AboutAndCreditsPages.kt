package com.kelsuita.starroad.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelsuita.starroad.R
import com.kelsuita.starroad.data.AppLanguage
import com.kelsuita.starroad.data.AppUpdates
import com.kelsuita.starroad.data.Languages
import com.kelsuita.starroad.data.tr
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
internal fun AboutPage(
    versionName: String,
    updateState: AppUpdates.State,
    updateDownload: AppUpdates.Download,
    onCheckUpdate: () -> Unit,
    onIconClick: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onOpenContributors: () -> Unit,
    onOpenCredits: () -> Unit,
    onBack: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val density = LocalDensity.current
    val scheme = MiuixTheme.colorScheme
    val pageBackground = scheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val aboutBackdrop = if (blurActive) rememberLayerBackdrop(backgroundColor = pageBackground) else null
    val scrollState = rememberScrollState()
    val isWide = isMiuixWideWindow()
    var headerHeight by remember { mutableIntStateOf(0) }
    var cardHeight by remember { mutableIntStateOf(0) }
    var viewportHeight by remember { mutableIntStateOf(0) }
    var viewportTopY by remember { mutableFloatStateOf(0f) }

    val fadeDistance = headerHeight + with(density) { 126.dp.roundToPx() }
    fun fade(start: Float, end: Float): Float {
        if (fadeDistance <= 0) return 0f
        val progress = scrollState.value.toFloat() / fadeDistance
        return ((progress - start) / (end - start)).coerceIn(0f, 1f)
    }

    fun titleAlphaNow(): Float {
        val startPx = with(density) { 144.dp.toPx() }
        val spanPx = with(density) { 48.dp.toPx() }
        return ((scrollState.value - startPx) / spanPx).coerceIn(0f, 1f)
    }

    val isDarkScheme = scheme.surface.luminance() < 0.5f
    val titleBlend = remember(isDarkScheme) {
        if (isDarkScheme) {
            listOf(
                BlendColorEntry(Color(0xe6a1a1a1), BlurBlendMode.ColorDodge),
                BlendColorEntry(Color(0x4de6e6e6), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af500), BlurBlendMode.Lab),
            )
        } else {
            listOf(
                BlendColorEntry(Color(0xcc4a4a4a), BlurBlendMode.ColorBurn),
                BlendColorEntry(Color(0xff4f4f4f), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af200), BlurBlendMode.Lab),
            )
        }
    }
    val titleColors = BlurDefaults.blurColors(blendColors = titleBlend)
    val gradientGone by remember(fadeDistance) {
        derivedStateOf { fadeDistance > 0 && scrollState.value >= fadeDistance }
    }
    val titleVisible by remember {
        derivedStateOf { titleAlphaNow() > 0.05f }
    }
    val topBarBackground = if (gradientGone) pageBackground else Color.Transparent

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("about.title"),
                expandable = false,
                glass = blurActive,
                pageBackground = topBarBackground,
                backdrop = pageBackdrop,
                isContentScrolled = titleVisible,
                titleAlpha = { titleAlphaNow() },
                navigationIcon = {
                    TopBarIconButton(onClick = onBack, icon = iconBack, contentDescription = tr("common.back"))
                },
            )
        },
    ) { innerPadding ->
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    viewportTopY = coords.positionInWindow().y
                    viewportHeight = coords.size.height
                }
                .then(if (blurActive) Modifier.layerBackdrop(pageBackdrop) else Modifier),
        ) {
            AboutBackground(
                dynamicBackground = blurActive,
                isDarkTheme = isDarkScheme,
                isWide = isWide,
                surface = pageBackground,
                alpha = {
                    if (fadeDistance <= 0) 1f
                    else 1f - (scrollState.value.toFloat() / fadeDistance).coerceIn(0f, 1f)
                },
                modifier = if (aboutBackdrop != null) Modifier.layerBackdrop(aboutBackdrop) else Modifier,
            )
            val aboutViewportGeometry = remember { ViewportGeometryHolder() }
            aboutViewportGeometry.top = viewportTopY
            aboutViewportGeometry.height = viewportHeight.toFloat()
            CompositionLocalProvider(
                LocalSettingsScrollState provides scrollState,
                LocalSettingsViewportGeometry provides aboutViewportGeometry,
            ) {
            CenteredContentBox {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .overScrollVertical()
                        .verticalScroll(scrollState, overscrollEffect = null)
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            top = innerPadding.calculateTopPadding(),
                            bottom = 24.dp + navBottom,
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { translationY = scrollState.value.toFloat() }
                            .onSizeChanged { headerHeight = it.height }
                            .padding(top = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .graphicsLayer {
                                    val progress = fade(0.35f, 0.50f)
                                    clip = true
                                    shape = RoundedCornerShape(24.dp)
                                    alpha = 1f - progress
                                    scaleX = 1f - progress * 0.05f
                                    scaleY = 1f - progress * 0.05f
                                }
                                .clickable { if (fade(0.35f, 0.50f) < 1f) onIconClick() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painterResource(R.drawable.ic_launcher_background),
                                contentDescription = null,
                                modifier = Modifier.requiredSize(132.dp),
                            )
                            Image(
                                painterResource(R.drawable.ic_launcher_foreground),
                                contentDescription = null,
                                modifier = Modifier.requiredSize(132.dp),
                            )
                        }
                        Text(
                            text = tr("app.name"),
                            modifier = Modifier
                                .padding(top = 12.dp, bottom = 5.dp)
                                .graphicsLayer {
                                    val progress = fade(0.20f, 0.35f)
                                    alpha = 1f - progress
                                    scaleX = 1f - progress * 0.05f
                                    scaleY = 1f - progress * 0.05f
                                }
                                .then(
                                    if (aboutBackdrop != null) {
                                        Modifier.textureBlur(
                                            backdrop = aboutBackdrop,
                                            shape = RoundedCornerShape(16.dp),
                                            blurRadius = 100f,
                                            colors = titleColors,
                                            contentBlendMode = BlendMode.DstIn,
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                            color = scheme.onBackground,
                            fontWeight = FontWeight.Bold,
                            fontSize = 35.sp,
                        )
                        Text(
                            text = versionName,
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    val progress = fade(0.05f, 0.20f)
                                    alpha = 1f - progress
                                    scaleX = 1f - progress * 0.05f
                                    scaleY = 1f - progress * 0.05f
                                },
                            color = scheme.onSurfaceVariantSummary,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                        )
                    }

                    Spacer(Modifier.height(126.dp))

                    Box(Modifier.onSizeChanged { cardHeight = it.height }) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AboutSurfaceCard(
                                blurActive = blurActive,
                                modifier = Modifier.preferenceFlashTarget("about.check_update"),
                                onClick = onCheckUpdate,
                            ) {
                                UpdateCheckCardRow(state = updateState, download = updateDownload)
                            }

                            AboutSurfaceCard(blurActive = blurActive) {
                                AppDropdownPreference(
                                    title = tr("settings.language"),
                                    modifier = Modifier.preferenceFlashTarget("settings.language"),
                                    summary = if (Languages.choice == AppLanguage.FollowSystem) {
                                        tr("settings.follow_system_language", Languages.current.nativeName)
                                    } else {
                                        tr("settings.choose_language")
                                    },
                                    items = AppLanguage.selectable.map {
                                        if (it == AppLanguage.FollowSystem) tr("settings.follow_system") else it.nativeName
                                    },
                                    selectedIndex = AppLanguage.selectable.indexOf(Languages.choice).coerceAtLeast(0),
                                    onSelectedIndexChange = { index ->
                                        AppLanguage.selectable.getOrNull(index)?.let(onLanguageChange)
                                    },
                                )
                            }

                            AboutSurfaceCard(blurActive = blurActive) {
                                ArrowPreference(
                                    title = "Kelsuita",
                                    summary = "@kelsuita",
                                    startAction = {
                                        Image(
                                            painter = painterResource(R.drawable.avatar_kelsuita),
                                            contentDescription = "Kelsuita",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(60.dp)
                                                .clip(CircleShape),
                                        )
                                    },
                                    onClick = { uriHandler.openUri("https://github.com/kelsuita") },
                                )
                                ArrowPreference(
                                    title = tr("about.contributors"),
                                    modifier = Modifier.preferenceFlashTarget("about.contributors"),
                                    onClick = onOpenContributors,
                                )
                            }

                            AboutSurfaceCard(blurActive = blurActive) {
                                ArrowPreference(
                                    title = tr("about.github_link"),
                                    modifier = Modifier.preferenceFlashTarget("about.github_link"),
                                    endActions = { AboutEndLabel("GitHub") },
                                    onClick = { uriHandler.openUri("https://github.com/kelsuita/Starroad") },
                                )
                                ArrowPreference(
                                    title = tr("about.gitee_link"),
                                    modifier = Modifier.preferenceFlashTarget("about.gitee_link"),
                                    endActions = { AboutEndLabel("Gitee") },
                                    onClick = { uriHandler.openUri("https://gitee.com/kelsuita/Starroad") },
                                )
                                ArrowPreference(
                                    title = tr("about.donate"),
                                    modifier = Modifier.preferenceFlashTarget("about.donate"),
                                    endActions = { AboutEndLabel("Afdian") },
                                    onClick = { uriHandler.openUri("https://afdian.com/a/kelsuita") },
                                )
                            }

                            AboutSurfaceCard(blurActive = blurActive) {
                                ArrowPreference(
                                    title = tr("about.credits"),
                                    summary = tr("about.credits_summary"),
                                    onClick = onOpenCredits,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    val tailPx = with(density) { 48.dp.toPx() }
                    val travelPx = (viewportHeight - cardHeight - tailPx).toInt().coerceAtLeast(0)
                    Spacer(Modifier.height(with(density) { travelPx.toDp() }))
                }
            }
            }
        }
    }
}

@Composable
private fun AboutSurfaceCard(
    blurActive: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    if (blurActive) {
        if (onClick != null) {
            GlassCard(
                modifier = modifier.fillMaxWidth(),
                cornerRadius = AppCardRadius,
                pressFeedbackType = PressFeedbackType.Sink,
                showIndication = true,
                onClick = onClick,
                content = content,
            )
        } else {
            GlassCard(
                modifier = modifier.fillMaxWidth(),
                cornerRadius = AppCardRadius,
                insideMargin = PaddingValues(0.dp),
                content = content,
            )
        }
    } else {
        if (onClick != null) {
            Card(
                modifier = modifier.fillMaxWidth(),
                cornerRadius = AppCardRadius,
                insideMargin = PaddingValues(0.dp),
                colors = CardDefaults.defaultColors(),
                pressFeedbackType = PressFeedbackType.Sink,
                showIndication = true,
                onClick = onClick,
                content = content,
            )
        } else {
            Card(
                modifier = modifier.fillMaxWidth(),
                cornerRadius = AppCardRadius,
                insideMargin = PaddingValues(0.dp),
                colors = CardDefaults.defaultColors(),
                content = content,
            )
        }
    }
}

@Composable
private fun AboutUpdateIcon() {
    Box(
        modifier = Modifier
            .size(44.dp)
            .squircleSurface(MiuixTheme.colorScheme.tertiaryContainer, 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = iconSystemUpdate,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MiuixTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun UpdateCheckCardRow(
    state: AppUpdates.State,
    download: AppUpdates.Download,
) {
    val summary = when {
        download is AppUpdates.Download.Running ->
            tr("about.update_downloading_summary", (download.progress * 100).toInt())
        download is AppUpdates.Download.Done -> tr("about.update_downloaded_summary")
        download is AppUpdates.Download.Failed -> tr("about.update_download_failed_summary")
        else -> when (state) {
            AppUpdates.State.Idle -> tr("about.update_idle")
            AppUpdates.State.Checking -> tr("about.update_checking")
            is AppUpdates.State.UpToDate -> tr("about.update_latest")
            is AppUpdates.State.Available -> tr("about.update_available_summary", state.release.versionName)
            AppUpdates.State.Failed -> tr("about.update_failed_summary")
        }
    }
    val startTile: @Composable () -> Unit = {
        Box(Modifier.padding(end = 4.dp)) {
            AboutUpdateIcon()
        }
    }
    when {
        download is AppUpdates.Download.Running -> {
            BasicComponent(
                title = tr("about.check_update"),
                summary = summary,
                startAction = startTile,
                endActions = { CircularProgressIndicator(progress = download.progress) },
            )
        }
        state is AppUpdates.State.Checking -> {
            BasicComponent(
                title = tr("about.check_update"),
                summary = summary,
                startAction = startTile,
                endActions = { InfiniteProgressIndicator() },
            )
        }
        state is AppUpdates.State.Available && download is AppUpdates.Download.Idle -> {
            ArrowPreference(
                title = tr("about.check_update"),
                summary = summary,
                startAction = startTile,
                endActions = {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MiuixTheme.colorScheme.tertiaryContainer),
                    ) {
                        Text(
                            text = state.release.tagName,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                            color = MiuixTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                },
            )
        }
        else -> {
            ArrowPreference(
                title = tr("about.check_update"),
                summary = summary,
                startAction = startTile,
            )
        }
    }
}

@Composable
internal fun UpdateAvailableDialog(
    release: AppUpdates.ReleaseInfo?,
    download: AppUpdates.Download,
    onDismiss: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val blurActive = LocalBlurActive.current
    val modalBackdrop = LocalModalBackdrop.current
    val show = release != null
    var lastRelease by remember { mutableStateOf<AppUpdates.ReleaseInfo?>(null) }
    androidx.compose.runtime.LaunchedEffect(release) {
        if (release != null) lastRelease = release
    }
    val displayRelease = release ?: lastRelease
    val changelog = remember(displayRelease?.body, com.kelsuita.starroad.data.Languages.current) {
        displayRelease?.let {
            AppUpdates.extractChangelog(
                it.body,
                chinese = com.kelsuita.starroad.data.Languages.current == com.kelsuita.starroad.data.AppLanguage.SimplifiedChinese,
            )
        }
    }
    val summary = buildString {
        displayRelease?.let {
            append(it.tagName)
            if (changelog?.headline != null) {
                append("\n")
                append(changelog.headline)
            }
            val paragraphs = changelog?.paragraphs
            if (!paragraphs.isNullOrEmpty()) {
                append("\n\n")
                append(paragraphs.joinToString("\n"))
            }
        }
    }

    val isGlassDialog = blurActive && modalBackdrop != null
    val actions: @Composable () -> Unit = {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (isGlassDialog) 12.dp else 20.dp)) {
            when (download) {
                is AppUpdates.Download.Running -> {
                    DialogTextButton(
                        text = tr("about.update_background"),
                        onClick = onDismiss,
                        glass = isGlassDialog,
                        modifier = Modifier.weight(1f),
                    )
                    DialogTextButton(
                        text = tr("common.cancel"),
                        onClick = { AppUpdates.cancelDownload(context) },
                        glass = isGlassDialog,
                        modifier = Modifier.weight(1f),
                        destructive = true,
                    )
                }
                is AppUpdates.Download.Done -> {
                    DialogTextButton(
                        text = tr("common.cancel"),
                        onClick = onDismiss,
                        glass = isGlassDialog,
                        modifier = Modifier.weight(1f),
                    )
                    DialogTextButton(
                        text = tr("about.update_install"),
                        onClick = {
                            when (AppUpdates.install(context)) {
                                AppUpdates.InstallResult.NeedsPermission -> onShowNotice(tr("about.update_needs_permission"))
                                AppUpdates.InstallResult.Missing, AppUpdates.InstallResult.Failed -> onShowNotice(tr("about.update_install_failed"))
                                AppUpdates.InstallResult.Launched -> onDismiss()
                            }
                        },
                        glass = isGlassDialog,
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Primary,
                    )
                }
                else -> {
                    DialogTextButton(
                        text = tr("common.cancel"),
                        onClick = onDismiss,
                        glass = isGlassDialog,
                        modifier = Modifier.weight(1f),
                    )
                    DialogTextButton(
                        text = if (displayRelease?.canDownloadInApp == true) tr("about.update_download") else tr("about.update_open_page"),
                        onClick = {
                            val r = release ?: return@DialogTextButton
                            if (r.canDownloadInApp) {
                                AppUpdates.startDownload(context, r)
                            } else {
                                uriHandler.openUri(r.downloadUrl)
                                onDismiss()
                            }
                        },
                        glass = isGlassDialog,
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Primary,
                    )
                }
            }
        }
    }

    AppDialog(
        show = show,
        title = tr("about.update_dialog_title", displayRelease?.versionName.orEmpty()),
        onDismissRequest = onDismiss,
    ) {
        if (summary.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .overScrollVertical()
                    .verticalScroll(rememberScrollState(), overscrollEffect = null)
                    .padding(bottom = 14.dp),
            ) {
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        if (download is AppUpdates.Download.Running) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(progress = download.progress)
                Text(
                    tr("about.update_downloading_summary", (download.progress * 100).toInt()),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        actions()
    }
}

@Composable
internal fun ContributorsPage(
    onBack: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("about.contributors"),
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
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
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
                        bottom = 28.dp + navBottom,
                    ),
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = AppCardRadius,
                        insideMargin = PaddingValues(16.dp),
                    ) {
                        Text(
                            text = tr("about.contributors_desc"),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }

                    CardSection(tr("about.contributors_list_title")) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            ArrowPreference(
                                title = "jyfyge",
                                summary = tr("about.contributor_jyfyge_summary"),
                                startAction = {
                                    Image(
                                        painter = painterResource(R.drawable.avatar_jyfyge),
                                        contentDescription = "jyfyge",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape),
                                    )
                                },
                                endActions = { AboutEndLabel(tr("about.platform_coolapk")) },
                                onClick = { uriHandler.openUri("https://www.coolapk.com/u/3222917") },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CreditsPage(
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
                title = tr("about.credits"),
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
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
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
                        bottom = 28.dp + navBottom,
                    ),
                ) {
                    CardSection(tr("about.credits_group_ui")) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            CreditRow("Miuix", tr("about.credits_miuix"), "GitHub", "https://github.com/compose-miuix-ui/miuix")
                            CreditRow("Mochi Compose", tr("about.credits_mochi"), "GitHub", "https://github.com/feice11/mochi-compose")
                            CreditRow("AndroidLiquidGlass", tr("about.credits_liquid_glass"), "GitHub", "https://github.com/Kyant0/AndroidLiquidGlass")
                            CreditRow("kyant0:backdrop", tr("about.credits_backdrop"), "GitHub", "https://github.com/Kyant0/AndroidLiquidGlass")
                            CreditRow("kyant0:shapes", tr("about.credits_shapes"), "GitHub", "https://github.com/Kyant0/Shapes")
                            CreditRow("Jetpack Compose", tr("about.credits_compose"), "Android", "https://developer.android.com/jetpack/compose")
                            CreditRow("MPAndroidChart", tr("about.credits_mpchart"), "GitHub", "https://github.com/PhilJay/MPAndroidChart")
                            CreditRow("SVGLOGO", tr("about.credits_svglogo"), "GitHub", "https://github.com/HeyHuazi/SVGLOGO")
                            CreditRow("HiddenApiBypass", tr("about.credits_hiddenapi"), "GitHub", "https://github.com/LSPosed/AndroidHiddenApiBypass")
                        }
                    }

                    CardSection(tr("about.credits_group_data")) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            CreditRow("Room", tr("about.credits_room"), "Android", "https://developer.android.com/training/data-storage/room")
                            CreditRow("kotlinx.serialization", tr("about.credits_serialization"), "GitHub", "https://github.com/Kotlin/kotlinx.serialization")
                            CreditRow("OkHttp", tr("about.credits_okhttp"), "GitHub", "https://github.com/square/okhttp")
                            CreditRow("Zip4j", tr("about.credits_zip4j"), "GitHub", "https://github.com/srikanth-lingala/zip4j")
                            CreditRow("AndroidX WorkManager", tr("about.credits_workmanager"), "Android", "https://developer.android.com/topic/libraries/architecture/workmanager")
                            CreditRow("ONNX Runtime", tr("about.credits_onnx"), "GitHub", "https://github.com/microsoft/onnxruntime")
                            CreditRow("BGE-small-zh-v1.5", tr("about.credits_bge"), "HuggingFace", "https://huggingface.co/BAAI/bge-small-zh-v1.5")
                        }
                    }

                    CardSection(tr("about.credits_group_tribute")) {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            CreditRow("Tally（柏芸记账）", tr("about.credits_tally"), "GitHub", "https://github.com/cypressincloud/Tally")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreditRow(title: String, summary: String, endLabel: String, url: String) {
    val uriHandler = LocalUriHandler.current
    ArrowPreference(
        title = title,
        summary = summary,
        endActions = { AboutEndLabel(endLabel) },
        onClick = { uriHandler.openUri(url) },
    )
}

@Composable
private fun AboutEndLabel(text: String) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
    )
}
