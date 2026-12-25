package com.kelsuita.starroad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.ChartCardIds
import com.kelsuita.starroad.data.ChartHomeConfig
import com.kelsuita.starroad.data.tr
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ChartSettingsPage(
    monthStart: Int,
    weekStart: Int,
    onUpdateMonthStart: (Int) -> Unit,
    onUpdateWeekStart: (Int) -> Unit,
    onOpenCustomChartHome: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()
    var showMonthPicker by remember { mutableStateOf(false) }
    var draftMonthStart by remember(monthStart) { mutableIntStateOf(monthStart.coerceIn(1, 28)) }
    var showWeekPicker by remember { mutableStateOf(false) }
    var draftWeekStart by remember(weekStart) { mutableIntStateOf(weekStart.coerceIn(1, 7)) }

    val weekNames = listOf(
        tr("chart.weekday.1"),
        tr("chart.weekday.2"),
        tr("chart.weekday.3"),
        tr("chart.weekday.4"),
        tr("chart.weekday.5"),
        tr("chart.weekday.6"),
        tr("chart.weekday.7"),
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("settings.chart"),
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
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = AppCardRadius,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        ArrowPreference(
                            title = tr("chart.settings.home"),
                            modifier = Modifier.preferenceFlashTarget("chart.home"),
                            summary = tr("chart.settings.home_summary"),
                            onClick = onOpenCustomChartHome,
                        )
                    }

                    CardSection(tr("chart.settings.section_period")) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            BasicComponent(
                                title = tr("chart.settings.month_start"),
                                modifier = Modifier.preferenceFlashTarget("chart.month_start"),
                                endActions = {
                                    Text(
                                        tr("chart.settings.month_start_value", monthStart.coerceIn(1, 28)),
                                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                    )
                                },
                                onClick = {
                                    draftMonthStart = monthStart.coerceIn(1, 28)
                                    showMonthPicker = true
                                },
                            )
                            BasicComponent(
                                title = tr("chart.settings.week_start"),
                                modifier = Modifier.preferenceFlashTarget("chart.week_start"),
                                endActions = {
                                    Text(
                                        weekNames[(weekStart.coerceIn(1, 7)) - 1],
                                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                    )
                                },
                                onClick = {
                                    draftWeekStart = weekStart.coerceIn(1, 7)
                                    showWeekPicker = true
                                },
                            )
                        }
                    }

                    Text(
                        text = tr("chart.settings.period_hint"),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }
    }

    AppBottomSheet(
        show = showMonthPicker,
        title = tr("chart.settings.month_start"),
        onDismissRequest = { showMonthPicker = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = sheetPadding.calculateTopPadding() + 8.dp, bottom = sheetPadding.calculateBottomPadding() + 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NumberPicker(
                value = draftMonthStart,
                onValueChange = { draftMonthStart = it },
                range = 1..28,
                visibleItemCount = 5,
                wrapAround = true,
                label = { tr("picker.datetime.unit_day", it) },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    onUpdateMonthStart(draftMonthStart.coerceIn(1, 28))
                    showMonthPicker = false
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                Text(tr("common.confirm"), color = MiuixTheme.colorScheme.onPrimary)
            }
        }
    }

    AppBottomSheet(
        show = showWeekPicker,
        title = tr("chart.settings.week_start"),
        onDismissRequest = { showWeekPicker = false },
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = sheetPadding.calculateTopPadding() + 8.dp, bottom = sheetPadding.calculateBottomPadding() + 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NumberPicker(
                value = draftWeekStart,
                onValueChange = { draftWeekStart = it },
                range = 1..7,
                visibleItemCount = 5,
                wrapAround = true,
                label = { weekNames[(it - 1).coerceIn(0, 6)] },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    onUpdateWeekStart(draftWeekStart.coerceIn(1, 7))
                    showWeekPicker = false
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
internal fun CustomChartHomePage(
    config: ChartHomeConfig,
    onUpdate: (ChartHomeConfig) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberSettingsScrollController()
    val order = remember(config.cardOrder) {
        val merged = (config.cardOrder.filter { it in ChartCardIds.defaultOrder } + ChartCardIds.defaultOrder).distinct()
        merged
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("chart.settings.home"),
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
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = AppCardRadius,
                        insideMargin = PaddingValues(0.dp),
                    ) {
                        SwitchPreference(
                            title = tr("chart.settings.show_summary"),
                            modifier = Modifier.preferenceFlashTarget("chart.show_summary"),
                            checked = config.showSummary,
                            onCheckedChange = { onUpdate(config.copy(showSummary = it)) },
                        )
                        SwitchPreference(
                            title = tr("chart.settings.show_tag_none"),
                            checked = config.showTagNone,
                            onCheckedChange = { onUpdate(config.copy(showTagNone = it)) },
                        )
                        SwitchPreference(
                            title = tr("chart.settings.show_shop_none"),
                            checked = config.showShopNone,
                            onCheckedChange = { onUpdate(config.copy(showShopNone = it)) },
                        )
                    }

                    CardSection(tr("chart.settings.card_order")) {
                        DragReorderCard(
                            items = order,
                            itemKey = { it },
                            onReorder = { next -> onUpdate(config.copy(cardOrder = next)) },
                        ) { cardId, _ ->
                            BasicComponent(
                                title = chartCardLabel(cardId),
                                startAction = {
                                    Icon(iconDragHandle, null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                },
                            )
                        }
                    }
                    Text(
                        text = tr("chart.settings.card_order_hint"),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }
    }
}

private fun chartCardLabel(id: String): String = when (id) {
    ChartCardIds.EXPENSE -> tr("chart.card.expense")
    ChartCardIds.INCOME -> tr("chart.card.income")
    ChartCardIds.COMPARE -> tr("chart.card.compare")
    ChartCardIds.SUMMARY -> tr("chart.card.summary")
    else -> id
}
