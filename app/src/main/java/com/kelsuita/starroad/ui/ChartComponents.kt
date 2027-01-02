package com.kelsuita.starroad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.ChartPeriodMode
import com.kelsuita.starroad.domain.PeriodRange
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassPopupAnchor
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.utils.overScrollHorizontal
import top.yukonga.miuix.kmp.glass.glassPress
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Whether chart point labels should fold 4+ digit yuan values into k/w. */
internal val LocalChartCompactAmounts = compositionLocalOf { true }

/**
 * Eta-style anchored glass popup for switching chart book scope (All books / single book / multi-book).
 */
@Composable
internal fun BoxScope.ChartScopePopup(
    show: Boolean,
    books: List<BookEntity>,
    currentBookId: Long,
    allBooksScope: Boolean,
    customBookIds: Set<Long>,
    anchor: GlassPopupAnchor,
    backdrop: Backdrop?,
    anchorContent: @Composable () -> Unit,
    onDismiss: () -> Unit,
    onSelectAllBooks: () -> Unit,
    onSelectSingleBook: (BookEntity) -> Unit,
    onOpenMultiBookSheet: () -> Unit,
) {
    GlassTransformPopup(
        show = show,
        onDismissRequest = onDismiss,
        anchor = anchor,
        backdrop = backdrop,
        anchorContent = anchorContent,
        sizing = GlassPopupSizing(
            minWidth = 248.dp,
            maxWidth = 300.dp,
            maxHeight = 400.dp,
        ),
        horizontalAlignment = Alignment.Start,
        cornerRadius = GlassPopupDefaults.CornerRadius,
        gap = 0.dp,
    ) {
        BookPopupRow(
            name = tr("chart.scope_all_books"),
            selected = allBooksScope && customBookIds.isEmpty(),
            onClick = {
                onSelectAllBooks()
                onDismiss()
            },
        )
        books.forEach { book ->
            val selected = !allBooksScope && (
                (customBookIds.isEmpty() && book.id == currentBookId) ||
                    (customBookIds.size == 1 && book.id in customBookIds)
                )
            BookPopupRow(
                name = book.name,
                selected = selected,
                onClick = {
                    onSelectSingleBook(book)
                    onDismiss()
                },
            )
        }
        BookPopupRow(
            name = tr("chart.scope_multi_entry"),
            selected = customBookIds.size > 1,
            onClick = {
                onDismiss()
                onOpenMultiBookSheet()
            },
        )
    }
}

/** Non-glass [OverlayListPopup] counterpart to [ChartScopePopup] when blur is off. */
@Composable
internal fun ChartScopeDropdownPopup(
    show: Boolean,
    books: List<BookEntity>,
    currentBookId: Long,
    allBooksScope: Boolean,
    customBookIds: Set<Long>,
    onDismiss: () -> Unit,
    onSelectAllBooks: () -> Unit,
    onSelectSingleBook: (BookEntity) -> Unit,
    onOpenMultiBookSheet: () -> Unit,
) {
    val entries = buildList<Triple<String, Boolean, () -> Unit>> {
        add(
            Triple(
                tr("chart.scope_all_books"),
                allBooksScope && customBookIds.isEmpty(),
            ) {
                onSelectAllBooks()
                onDismiss()
            },
        )
        books.forEach { book ->
            val selected = !allBooksScope && (
                (customBookIds.isEmpty() && book.id == currentBookId) ||
                    (customBookIds.size == 1 && book.id in customBookIds)
                )
            add(
                Triple(book.name, selected) {
                    onSelectSingleBook(book)
                    onDismiss()
                },
            )
        }
        add(
            Triple(tr("chart.scope_multi_entry"), customBookIds.size > 1) {
                onDismiss()
                onOpenMultiBookSheet()
            },
        )
    }
    OverlayListPopup(
        show = show,
        onDismissRequest = onDismiss,
        maxHeight = 400.dp,
    ) {
        ListPopupColumn {
            entries.forEachIndexed { index, (label, selected, action) ->
                key("scope_$index") {
                    DropdownImpl(
                        item = DropdownItem(
                            text = label,
                            icon = { iconModifier ->
                                Box(
                                    modifier = iconModifier,
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    BookPickerBadge(
                                        selected = selected,
                                        sizeDp = 22,
                                        iconSizeDp = 13,
                                        cornerDp = 7,
                                    )
                                }
                            },
                        ),
                        optionSize = entries.size,
                        isSelected = selected,
                        index = index,
                        onSelectedIndexChange = { action() },
                    )
                }
            }
        }
    }
}

/**
 * Compact Miuix card sitting at the top of the Report list:
 * left arrow / center tappable period capsule (also swipeable left-right) / right arrow.
 */
@Composable
internal fun ChartPeriodControlCard(
    periodLabel: String,
    arrowsEnabled: Boolean,
    expanded: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnPrev by rememberUpdatedState(onPrev)
    val latestOnNext by rememberUpdatedState(onNext)

    Card(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = AppCardRadius,
        insideMargin = PaddingValues(0.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(arrowsEnabled) {
                        if (!arrowsEnabled) return@pointerInput
                        var dragTotal = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dragTotal = 0f },
                            onHorizontalDrag = { _, dragAmount -> dragTotal += dragAmount },
                            onDragEnd = {
                                if (dragTotal > 48f) latestOnPrev()
                                else if (dragTotal < -48f) latestOnNext()
                            },
                        )
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (arrowsEnabled) {
                    IconButton(
                        onClick = onPrev,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = iconBack,
                            contentDescription = tr("common.back"),
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else {
                    Spacer(Modifier.width(40.dp))
                }

                val pillHeight = 36.dp
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = 6.dp)
                        .height(pillHeight)
                        .clip(CircleShape)
                        .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                        .clickable(onClick = onOpenPicker)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = periodLabel,
                        style = MiuixTheme.textStyles.body1.copy(
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    MiuixExpandArrow(
                        expanded = expanded,
                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    )
                }

                if (arrowsEnabled) {
                    IconButton(
                        onClick = onNext,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = iconChevronForward,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else {
                    Spacer(Modifier.width(40.dp))
                }
            }
        }
    }
}

/**
 * Xiaoxing `DetailDatePickerDialog`-aligned period selector sheet:
 * - Tab 0 (按月): `< year >` + 本月 shortcut + 3x4 month grid.
 * - Tab 1 (按年): `< year range >` + 今年 shortcut + 5x3 year grid.
 * - Tab 2 (自定义): quick preset chips (全部 / 今日 / 本周 / 近7天 / 近30天 / 近90天 / 近180天 / 近365天)
 *   + custom start/end date pickers + Confirm button.
 */
@Composable
internal fun ChartPeriodPickerSheet(
    show: Boolean,
    periodMode: ChartPeriodMode,
    anchorDate: LocalDate,
    customRange: PeriodRange?,
    today: LocalDate,
    zone: ZoneId,
    title: String = tr("chart.period.title"),
    /** When true only the custom-range section is shown (no month/year tabs). */
    hidePeriodTabs: Boolean = false,
    onSelectMonth: (year: Int, month: Int) -> Unit,
    onSelectYear: (year: Int) -> Unit,
    onSelectWeek: () -> Unit,
    onSelectAll: () -> Unit,
    onSelectCustomRange: (PeriodRange) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialTab = when {
        hidePeriodTabs -> 2
        customRange != null || periodMode == ChartPeriodMode.ALL || periodMode == ChartPeriodMode.WEEK -> 2
        periodMode == ChartPeriodMode.YEAR -> 1
        else -> 0
    }
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var browsingYear by remember { mutableIntStateOf(anchorDate.year) }
    var yearPageStart by remember { mutableIntStateOf(((anchorDate.year / 15) * 15).coerceAtLeast(1970)) }
    var draftStartDate by remember {
        mutableStateOf(
            customRange?.let { Instant.ofEpochMilli(it.startMs).atZone(zone).toLocalDate() }
                ?: today.minusDays(29),
        )
    }
    var draftEndDate by remember {
        mutableStateOf(
            customRange?.let { Instant.ofEpochMilli(it.endMs - 1L).atZone(zone).toLocalDate() }
                ?: today,
        )
    }
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    LaunchedEffect(show, hidePeriodTabs) {
        if (show) {
            selectedTab = initialTab
            browsingYear = anchorDate.year
            yearPageStart = (anchorDate.year - 7).coerceAtLeast(1970)
            draftStartDate = customRange?.let { Instant.ofEpochMilli(it.startMs).atZone(zone).toLocalDate() }
                ?: today.minusDays(29)
            draftEndDate = customRange?.let { Instant.ofEpochMilli(it.endMs - 1L).atZone(zone).toLocalDate() }
                ?: today
        }
    }

    fun applyLastNDays(days: Long) {
        val start = today.minusDays((days - 1L).coerceAtLeast(0L))
        val startMs = start.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMs = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        onSelectCustomRange(PeriodRange(startMs, endMs))
        onDismiss()
    }

    fun isLastNDaysSelected(days: Long): Boolean {
        val range = customRange ?: return false
        val start = today.minusDays((days - 1L).coerceAtLeast(0L))
        val expectedStart = start.atStartOfDay(zone).toInstant().toEpochMilli()
        val expectedEnd = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return range.startMs == expectedStart && range.endMs == expectedEnd
    }

    AppBottomSheet(
        show = show,
        title = title,
        onDismissRequest = onDismiss,
    ) { sheetPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = sheetPadding.calculateTopPadding() + 8.dp,
                    bottom = sheetPadding.calculateBottomPadding() + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!hidePeriodTabs) {
                SegmentedTypeRow(
                    tabs = listOf(
                        tr("chart.period.tab_month"),
                        tr("chart.period.tab_year"),
                        tr("chart.period.tab_custom"),
                    ),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                    insideCard = false,
                )
            }

            when (if (hidePeriodTabs) 2 else selectedTab) {
                0 -> {
                    SheetCard(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { browsingYear = (browsingYear - 1).coerceAtLeast(1970) },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(iconBack, tr("common.back"), tint = MiuixTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                                    }
                                    Text(
                                        text = tr("chart.period.year_cell", browsingYear),
                                        style = MiuixTheme.textStyles.headline2.copy(fontFeatureSettings = "tnum"),
                                        color = MiuixTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                    )
                                    IconButton(
                                        onClick = { browsingYear = (browsingYear + 1).coerceAtMost(2100) },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(iconChevronForward, null, tint = MiuixTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                                    }
                                }
                                ActionCapsule(
                                    label = tr("chart.period.this_month"),
                                    selected = customRange == null && periodMode == ChartPeriodMode.MONTH &&
                                        anchorDate.year == today.year && anchorDate.monthValue == today.monthValue,
                                    onClick = {
                                        onSelectMonth(today.year, today.monthValue)
                                        onDismiss()
                                    },
                                )
                            }

                            for (row in 0 until 3) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    for (col in 0 until 4) {
                                        val month = row * 4 + col + 1
                                        val isSelected = customRange == null &&
                                            periodMode == ChartPeriodMode.MONTH &&
                                            browsingYear == anchorDate.year &&
                                            month == anchorDate.monthValue
                                        val isCurrent = browsingYear == today.year && month == today.monthValue
                                        PeriodGridCell(
                                            label = tr("chart.period.month_cell", month),
                                            selected = isSelected,
                                            highlighted = isCurrent,
                                            onClick = {
                                                onSelectMonth(browsingYear, month)
                                                onDismiss()
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    SheetCard(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { yearPageStart = (yearPageStart - 15).coerceAtLeast(1970) },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(iconBack, tr("common.back"), tint = MiuixTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                                    }
                                    Text(
                                        text = "$yearPageStart - ${yearPageStart + 14}",
                                        style = MiuixTheme.textStyles.headline2.copy(fontFeatureSettings = "tnum"),
                                        color = MiuixTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                    )
                                    IconButton(
                                        onClick = { yearPageStart = (yearPageStart + 15).coerceAtMost(2085) },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(iconChevronForward, null, tint = MiuixTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                                    }
                                }
                                ActionCapsule(
                                    label = tr("chart.period.this_year"),
                                    selected = customRange == null && periodMode == ChartPeriodMode.YEAR &&
                                        anchorDate.year == today.year,
                                    onClick = {
                                        onSelectYear(today.year)
                                        onDismiss()
                                    },
                                )
                            }

                            for (row in 0 until 3) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    for (col in 0 until 5) {
                                        val yr = yearPageStart + row * 5 + col
                                        val isSelected = customRange == null &&
                                            periodMode == ChartPeriodMode.YEAR &&
                                            yr == anchorDate.year
                                        val isCurrent = yr == today.year
                                        PeriodGridCell(
                                            label = yr.toString(),
                                            selected = isSelected,
                                            highlighted = isCurrent,
                                            onClick = {
                                                onSelectYear(yr)
                                                onDismiss()
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    SheetCard(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .overScrollHorizontal()
                                    .horizontalScroll(rememberScrollState(), overscrollEffect = null),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ActionCapsule(
                                    label = tr("chart.period.all"),
                                    selected = customRange == null && periodMode == ChartPeriodMode.ALL,
                                    onClick = {
                                        onSelectAll()
                                        onDismiss()
                                    },
                                )
                                ActionCapsule(
                                    label = tr("chart.period.today"),
                                    selected = isLastNDaysSelected(1L),
                                    onClick = { applyLastNDays(1L) },
                                )
                                ActionCapsule(
                                    label = tr("chart.period.this_week"),
                                    selected = customRange == null && periodMode == ChartPeriodMode.WEEK,
                                    onClick = {
                                        onSelectWeek()
                                        onDismiss()
                                    },
                                )
                                ActionCapsule(
                                    label = tr("chart.period.last_7"),
                                    selected = isLastNDaysSelected(7L),
                                    onClick = { applyLastNDays(7L) },
                                )
                                ActionCapsule(
                                    label = tr("chart.period.last_30"),
                                    selected = isLastNDaysSelected(30L),
                                    onClick = { applyLastNDays(30L) },
                                )
                                ActionCapsule(
                                    label = tr("chart.period.last_90"),
                                    selected = isLastNDaysSelected(90L),
                                    onClick = { applyLastNDays(90L) },
                                )
                                ActionCapsule(
                                    label = tr("chart.period.last_180"),
                                    selected = isLastNDaysSelected(180L),
                                    onClick = { applyLastNDays(180L) },
                                )
                                ActionCapsule(
                                    label = tr("chart.period.last_365"),
                                    selected = isLastNDaysSelected(365L),
                                    onClick = { applyLastNDays(365L) },
                                )
                            }

                            Text(
                                text = tr("chart.period.custom_range"),
                                style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DateRangeChip(
                                    caption = tr("chart.period.start_date"),
                                    label = "${draftStartDate.year}-${draftStartDate.monthValue.toString().padStart(2, '0')}-${draftStartDate.dayOfMonth.toString().padStart(2, '0')}",
                                    onClick = { pickingStartDate = true },
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "-",
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                DateRangeChip(
                                    caption = tr("chart.period.end_date"),
                                    label = "${draftEndDate.year}-${draftEndDate.monthValue.toString().padStart(2, '0')}-${draftEndDate.dayOfMonth.toString().padStart(2, '0')}",
                                    onClick = { pickingEndDate = true },
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            Button(
                                onClick = {
                                    val s = minOf(draftStartDate, draftEndDate)
                                    val e = maxOf(draftStartDate, draftEndDate)
                                    val startMs = s.atStartOfDay(zone).toInstant().toEpochMilli()
                                    val endMs = e.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                                    onSelectCustomRange(PeriodRange(startMs, endMs))
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColorsPrimary(),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(tr("common.confirm"), color = MiuixTheme.colorScheme.onPrimary)
                            }
                        }
                    }
                }
            }
        }
    }

    DateWheelPickerSheet(
        show = pickingStartDate,
        initialDate = draftStartDate,
        onConfirm = { picked ->
            draftStartDate = picked
            if (draftEndDate.isBefore(picked)) draftEndDate = picked
        },
        onDismiss = { pickingStartDate = false },
    )

    DateWheelPickerSheet(
        show = pickingEndDate,
        initialDate = draftEndDate,
        onConfirm = { picked ->
            draftEndDate = picked
            if (draftStartDate.isAfter(picked)) draftStartDate = picked
        },
        onDismiss = { pickingEndDate = false },
    )
}

@Composable
private fun PeriodGridCell(
    label: String,
    selected: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = when {
        selected -> MiuixTheme.colorScheme.primary
        else -> MiuixTheme.colorScheme.surfaceContainerHigh
    }
    val fg = when {
        selected -> MiuixTheme.colorScheme.onPrimary
        highlighted -> MiuixTheme.colorScheme.primary
        else -> MiuixTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .height(42.dp)
            .squircleSurface(bg, 12.dp)
            .then(
                if (highlighted && !selected) {
                    Modifier.squircleBorder(1.2.dp, MiuixTheme.colorScheme.primary, 12.dp)
                } else {
                    Modifier
                },
            )
            .squircleClip(12.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2.copy(
                fontWeight = if (selected || highlighted) FontWeight.SemiBold else FontWeight.Normal,
                fontFeatureSettings = "tnum",
            ),
            color = fg,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun DateRangeChip(
    caption: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .squircleSurface(MiuixTheme.colorScheme.surfaceContainerHigh, 12.dp)
            .squircleClip(12.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = caption,
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MiuixTheme.textStyles.body2.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
