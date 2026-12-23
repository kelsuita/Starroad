package com.kelsuita.starroad.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.ExtensionSettings
import com.kelsuita.starroad.data.tr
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
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun ExtensionPage(
    settings: ExtensionSettings,
    onUpdate: (ExtensionSettings) -> Unit,
    onOpenUrlSchemeDocs: () -> Unit,
    onOpenAutoAccounting: () -> Unit,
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
                title = tr("settings.extension"),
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
                            title = tr("ext.url_scheme"),
                            modifier = Modifier.preferenceFlashTarget("ext.url_scheme"),
                            summary = tr("ext.url_scheme_summary"),
                            checked = settings.urlSchemeEnabled,
                            onCheckedChange = { onUpdate(settings.copy(urlSchemeEnabled = it)) },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        ArrowPreference(
                            title = tr("ext.url_scheme_docs"),
                            modifier = Modifier.preferenceFlashTarget("ext.url_scheme_docs"),
                            onClick = onOpenUrlSchemeDocs,
                        )
                    }
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        SwitchPreference(
                            title = tr("ext.exclude_from_recents"),
                            modifier = Modifier.preferenceFlashTarget("ext.exclude_from_recents"),
                            summary = tr("ext.exclude_from_recents_summary"),
                            checked = settings.excludeFromRecents,
                            onCheckedChange = { onUpdate(settings.copy(excludeFromRecents = it)) },
                        )
                    }
                    Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                        ArrowPreference(
                            title = tr("more.auto_accounting"),
                            modifier = Modifier.preferenceFlashTarget("ext.auto_accounting"),
                            summary = tr("ext.auto_accounting_summary"),
                            onClick = onOpenAutoAccounting,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun UrlSchemeDocsPage(
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()
    val exampleUrl = "starroad://api/create?type=支出&amount=18.50&remark=午餐"

    val params = listOf(
        "type" to tr("scheme_docs.param_type"),
        "amount" to tr("scheme_docs.param_amount"),
        "parent / child" to tr("scheme_docs.param_category"),
        "account / account2" to tr("scheme_docs.param_account"),
        "time" to tr("scheme_docs.param_time"),
        "remark" to tr("scheme_docs.param_remark"),
        "tag / shop / member" to tr("scheme_docs.param_meta"),
        "currency / book" to tr("scheme_docs.param_book_currency"),
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("ext.url_scheme_docs"),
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
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(16.dp)) {
                            Text(
                                text = tr("scheme_docs.intro"),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                    item { SmallTitle(tr("scheme_docs.section_params")) }
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(0.dp)) {
                            params.forEachIndexed { idx, (key, desc) ->
                                BasicComponent(title = key, summary = desc)
                                if (idx < params.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                            }
                        }
                    }
                    item { SmallTitle(tr("scheme_docs.section_example")) }
                    item {
                        Card(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius, insideMargin = PaddingValues(16.dp)) {
                            Text(
                                text = exampleUrl,
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(bottom = 12.dp),
                            )
                            Button(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("starroad-url", exampleUrl))
                                    onShowNotice(tr("scheme_docs.copied"))
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColorsPrimary(),
                            ) {
                                Text(tr("scheme_docs.copy_example"), color = MiuixTheme.colorScheme.onPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}
