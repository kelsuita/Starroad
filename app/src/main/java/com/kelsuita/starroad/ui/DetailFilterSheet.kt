package com.kelsuita.starroad.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.TagEntity
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.DetailFilterCriteria
import com.kelsuita.starroad.domain.Money
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollHorizontal
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
internal fun DetailFilterSheet(
    show: Boolean,
    initial: DetailFilterCriteria,
    accounts: List<AccountEntity>,
    smallCategories: List<CategorySmallEntity>,
    tags: List<TagEntity>,
    shops: List<ShopEntity>,
    onApply: (DetailFilterCriteria) -> Unit,
    onDismiss: () -> Unit,
) {
    var types by remember { mutableStateOf(initial.detailTypes) }
    var accountIds by remember { mutableStateOf(initial.accountIds) }
    var smallIds by remember { mutableStateOf(initial.smallTypeIds) }
    var tagIds by remember { mutableStateOf(initial.tagIds) }
    var shopIds by remember { mutableStateOf(initial.shopIds) }
    var onlyPre by remember { mutableStateOf(initial.onlyPre) }
    var hideSystem by remember { mutableStateOf(initial.hideSystem) }
    var clearHiddenDrillPredicates by remember { mutableStateOf(false) }
    val minState = rememberTextFieldState()
    val maxState = rememberTextFieldState()

    LaunchedEffect(show) {
        if (show) {
            types = initial.detailTypes
            accountIds = initial.accountIds
            smallIds = initial.smallTypeIds
            tagIds = initial.tagIds
            shopIds = initial.shopIds
            onlyPre = initial.onlyPre
            hideSystem = initial.hideSystem
            clearHiddenDrillPredicates = false
            minState.setTextAndPlaceCursorAtEnd(
                initial.minAmountCents?.let { Money.format(it, showSymbol = false, grouping = false) }.orEmpty(),
            )
            maxState.setTextAndPlaceCursorAtEnd(
                initial.maxAmountCents?.let { Money.format(it, showSymbol = false, grouping = false) }.orEmpty(),
            )
        }
    }

    AppBottomSheet(
        show = show,
        title = tr("detail.filter.title"),
        onDismissRequest = onDismiss,
    ) { innerPadding ->
        LazyColumn(
            overscrollEffect = null,
            modifier = Modifier.fillMaxWidth().sheetMaxHeight(0.68f).overScrollVertical(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                CardSection(title = tr("detail.filter.types")) {
                    Row(
                        modifier = Modifier.fillMaxWidth().overScrollHorizontal().horizontalScroll(rememberScrollState(), overscrollEffect = null),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            0 to tr("detail.type.expense"),
                            1 to tr("detail.type.income"),
                            2 to tr("detail.type.transfer"),
                            3 to tr("detail.type.borrow"),
                            4 to tr("detail.type.system"),
                        ).forEach { (id, label) ->
                            val sel = id in types
                            ActionCapsule(
                                label = label,
                                selected = sel,
                                onClick = {
                                    if (sel) {
                                        types = types - id
                                    } else {
                                        types = types + id
                                        if (id == 4) hideSystem = false
                                    }
                                },
                            )
                        }
                    }
                }
            }
            item {
                CardSection(title = tr("detail.filter.amount_range")) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SheetTextField(
                            state = minState,
                            label = tr("detail.filter.amount_min"),
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                        SheetTextField(
                            state = maxState,
                            label = tr("detail.filter.amount_max"),
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (accounts.isNotEmpty()) {
                item {
                    CardSection(title = tr("detail.filter.accounts")) {
                        androidx.compose.foundation.lazy.LazyRow(
                            overscrollEffect = null,
                            modifier = Modifier.fillMaxWidth().overScrollHorizontal(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(accounts.size, key = { accounts[it].id }) { idx ->
                                val acc = accounts[idx]
                                val sel = acc.id in accountIds
                                ActionCapsule(
                                    label = acc.name,
                                    selected = sel,
                                    onClick = { accountIds = if (sel) accountIds - acc.id else accountIds + acc.id },
                                )
                            }
                        }
                    }
                }
            }
            if (smallCategories.isNotEmpty()) {
                item {
                    CardSection(title = tr("detail.filter.categories")) {
                        androidx.compose.foundation.lazy.LazyRow(
                            overscrollEffect = null,
                            modifier = Modifier.fillMaxWidth().overScrollHorizontal(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(smallCategories.size, key = { smallCategories[it].id }) { idx ->
                                val cat = smallCategories[idx]
                                val sel = cat.id in smallIds
                                ActionCapsule(
                                    label = cat.name,
                                    selected = sel,
                                    onClick = {
                                        smallIds = if (sel) smallIds - cat.id else smallIds + cat.id
                                        clearHiddenDrillPredicates = true
                                    },
                                )
                            }
                        }
                    }
                }
            }
            if (tags.isNotEmpty()) {
                item {
                    CardSection(title = tr("detail.filter.tags")) {
                        Row(
                            modifier = Modifier.fillMaxWidth().overScrollHorizontal().horizontalScroll(rememberScrollState(), overscrollEffect = null),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            tags.forEach { t ->
                                val sel = t.id in tagIds
                                ActionCapsule(
                                    label = t.name,
                                    selected = sel,
                                    onClick = { tagIds = if (sel) tagIds - t.id else tagIds + t.id },
                                )
                            }
                        }
                    }
                }
            }
            if (shops.isNotEmpty()) {
                item {
                    CardSection(title = tr("detail.filter.shops")) {
                        Row(
                            modifier = Modifier.fillMaxWidth().overScrollHorizontal().horizontalScroll(rememberScrollState(), overscrollEffect = null),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            shops.forEach { s ->
                                val sel = s.id in shopIds
                                ActionCapsule(
                                    label = s.name,
                                    selected = sel,
                                    onClick = { shopIds = if (sel) shopIds - s.id else shopIds + s.id },
                                )
                            }
                        }
                    }
                }
            }
            item {
                SheetCard(insideMargin = PaddingValues(0.dp)) {
                    SwitchPreference(
                        title = tr("detail.filter.hide_system"),
                        checked = hideSystem,
                        onCheckedChange = {
                            hideSystem = it
                            if (it && 4 in types) types = types - 4
                        },
                    )
                    SwitchPreference(
                        title = tr("detail.filter.only_pre"),
                        checked = onlyPre,
                        onCheckedChange = { onlyPre = it },
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextButton(
                        text = tr("common.reset"),
                        onClick = {
                            types = emptySet()
                            accountIds = emptySet()
                            smallIds = emptySet()
                            tagIds = emptySet()
                            shopIds = emptySet()
                            onlyPre = false
                            hideSystem = true
                            clearHiddenDrillPredicates = true
                            minState.setTextAndPlaceCursorAtEnd("")
                            maxState.setTextAndPlaceCursorAtEnd("")
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val rawMin = Money.yuanStringToCents(minState.text.toString())
                            val rawMax = Money.yuanStringToCents(maxState.text.toString())
                            val (minCents, maxCents) = if (rawMin != null && rawMax != null && rawMin > rawMax) {
                                rawMax to rawMin
                            } else {
                                rawMin to rawMax
                            }
                            onApply(
                                initial.copy(
                                    detailTypes = types,
                                    accountIds = accountIds,
                                    bigTypeIds = if (clearHiddenDrillPredicates) emptySet() else initial.bigTypeIds,
                                    smallTypeIds = smallIds,
                                    tagIds = tagIds,
                                    shopIds = shopIds,
                                    memberIds = if (clearHiddenDrillPredicates) emptySet() else initial.memberIds,
                                    onlyNoTag = if (clearHiddenDrillPredicates) false else initial.onlyNoTag,
                                    onlyNoShop = if (clearHiddenDrillPredicates) false else initial.onlyNoShop,
                                    excludeNotInclude = if (clearHiddenDrillPredicates) false else initial.excludeNotInclude,
                                    excludeBx = if (clearHiddenDrillPredicates) false else initial.excludeBx,
                                    excludeReimbursement = if (clearHiddenDrillPredicates) false else initial.excludeReimbursement,
                                    minAmountCents = minCents,
                                    maxAmountCents = maxCents,
                                    onlyPre = onlyPre,
                                    hideSystem = hideSystem,
                                ),
                            )
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text(tr("detail.filter.apply"), color = MiuixTheme.colorScheme.onPrimary)
                    }
                }
            }
        }
    }
}
