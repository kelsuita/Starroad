package com.kelsuita.starroad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.data.db.AccountEntity
import com.kelsuita.starroad.data.db.BookEntity
import com.kelsuita.starroad.data.db.CategorySmallEntity
import com.kelsuita.starroad.data.db.ImportResidualEntity
import com.kelsuita.starroad.data.db.ShopEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.sync.lch.LchMapper
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private data class AutoRuleDisplay(
    val id: String,
    val filterGroup: Int, // 1=account, 2=category, 3=remark, 4=book, 5=shop, 6=draft/sms
    val badge: String,
    val title: String,
    val summary: String,
)

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun AutoAccountingPage(
    database: StarroadDatabase,
    books: List<BookEntity>,
    accounts: Flow<List<AccountEntity>>,
    smallCategories: List<CategorySmallEntity>,
    shops: List<ShopEntity>,
    onBack: () -> Unit,
    onShowNotice: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val pageBackground = MiuixTheme.colorScheme.surface
    val blurActive = LocalBlurActive.current
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val scrollController = rememberLazyScrollController()

    val residuals by remember(database) { database.importDao().observeResiduals() }
        .collectAsState(initial = emptyList())
    val activeAccounts by accounts.collectAsState(initial = emptyList())

    val accountNames = remember(activeAccounts) { activeAccounts.associate { it.id to it.name } }
    val categoryNames = remember(smallCategories) { smallCategories.associate { it.id to it.name } }
    val bookNames = remember(books) { books.associate { it.id to it.name } }
    val shopNames = remember(shops) { shops.associate { it.id to it.name } }

    var selectedFilter by remember { mutableIntStateOf(0) }
    val searchState = rememberTextFieldState()
    val query = searchState.text.toString().trim()

    val allRules = remember(residuals, accountNames, categoryNames, bookNames, shopNames) {
        residuals
            .filter { it.entityName in LchMapper.AUTO_ACCOUNTING_ENTITIES }
            .mapNotNull { row -> parseAutoRule(row, accountNames, categoryNames, bookNames, shopNames) }
    }

    val filteredRules = remember(allRules, selectedFilter, query) {
        allRules.filter { item ->
            val matchGroup = selectedFilter == 0 || item.filterGroup == selectedFilter
            val matchQuery = query.isEmpty() ||
                item.title.contains(query, ignoreCase = true) ||
                item.summary.contains(query, ignoreCase = true) ||
                item.badge.contains(query, ignoreCase = true)
            matchGroup && matchQuery
        }
    }

    val filterTabs = listOf(
        0 to tr("auto_accounting.filter_all"),
        1 to tr("auto_accounting.filter_account"),
        2 to tr("auto_accounting.filter_category"),
        3 to tr("auto_accounting.filter_remark"),
        4 to tr("auto_accounting.filter_book"),
        5 to tr("auto_accounting.filter_shop"),
        6 to tr("auto_accounting.filter_draft_sms"),
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = pageBackground,
        topBar = {
            StarroadTopAppBar(
                title = tr("auto_accounting.title"),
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
                LazyColumn(
                    state = scrollController.listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetHandler(scrollController.scrollBehavior))
                        .nestedScroll(scrollController.scrollBehavior.nestedScrollConnection)
                        .imePadding(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = 28.dp + navBarBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "auto_banner") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppCardRadius,
                            insideMargin = PaddingValues(18.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ColoredSymbolBadge(
                                    icon = iconExtension,
                                    color = MiuixTheme.colorScheme.tertiaryContainer,
                                    tint = MiuixTheme.colorScheme.onTertiaryContainer,
                                    sizeDp = 46,
                                    iconSizeDp = 24,
                                    cornerDp = 13,
                                )
                                Text(
                                    text = tr("auto_accounting.placeholder_title"),
                                    style = MiuixTheme.textStyles.headline2,
                                    color = MiuixTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = if (allRules.isNotEmpty()) {
                                        tr("auto_accounting.imported_summary", allRules.size)
                                    } else {
                                        tr("auto_accounting.placeholder_summary")
                                    },
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    if (allRules.isNotEmpty()) {
                        item(key = "auto_filters") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                TextField(
                                    state = searchState,
                                    label = tr("auto_accounting.search_hint"),
                                    useLabelAsPlaceholder = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    filterTabs.forEach { (group, label) ->
                                        val count = if (group == 0) allRules.size else allRules.count { it.filterGroup == group }
                                        val selected = selectedFilter == group
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(
                                                    if (selected) selectedContainerColor() else MiuixTheme.colorScheme.surfaceContainer,
                                                )
                                                .clickable { selectedFilter = group },
                                        ) {
                                            Text(
                                                text = "$label ($count)",
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                style = MiuixTheme.textStyles.footnote1.copy(
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                ),
                                                color = if (selected) selectedContentColor() else MiuixTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "auto_rules_title") {
                            SectionTitle(
                                text = tr("auto_accounting.section_rules", filteredRules.size),
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }

                        if (filteredRules.isEmpty()) {
                            item(key = "auto_empty_filter") {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = AppCardRadius,
                                    insideMargin = PaddingValues(20.dp),
                                ) {
                                    Text(
                                        text = tr("auto_accounting.empty_filter"),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        } else {
                            items(
                                items = filteredRules.take(200),
                                key = { it.id },
                            ) { rule ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = AppCardRadius,
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                    BasicComponent(
                                        title = rule.title,
                                        summary = rule.summary,
                                        endActions = {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                                            ) {
                                                Text(
                                                    text = rule.badge,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    style = MiuixTheme.textStyles.footnote2,
                                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                )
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

private val AutoRuleJson = Json { ignoreUnknownKeys = true }

private fun parseAutoRule(
    row: ImportResidualEntity,
    accountNames: Map<Long, String>,
    categoryNames: Map<Long, String>,
    bookNames: Map<Long, String>,
    shopNames: Map<Long, String>,
): AutoRuleDisplay? {
    val obj = runCatching { AutoRuleJson.parseToJsonElement(row.payloadJson) as? JsonObject }.getOrNull()
        ?: return null

    fun str(k: String): String = (obj[k] as? JsonPrimitive)?.content.orEmpty().trim()
    fun long(k: String): Long = (obj[k] as? JsonPrimitive)?.longOrNull ?: 0L

    return when (row.entityName) {
        "AutoAccountMapEntity" -> {
            val text = str("text").ifEmpty { "#${row.recordId}" }
            val aid = long("accountId")
            val target = accountNames[aid] ?: "账户 #$aid"
            AutoRuleDisplay("acc_${row.id}", 1, "账户", text, "→ $target")
        }
        "AutoTypeMapEntity" -> {
            val text = str("text").ifEmpty { "#${row.recordId}" }
            val cid = long("itemTypeId")
            val target = categoryNames[cid] ?: "分类 #$cid"
            AutoRuleDisplay("cat_${row.id}", 2, "分类", text, "→ $target")
        }
        "AutoRemarkMapEntity" -> {
            val text = str("text").ifEmpty { "#${row.recordId}" }
            val remark = str("remark")
            AutoRuleDisplay("rem_${row.id}", 3, "备注", text, if (remark.isNotEmpty()) "→ $remark" else "保持空备注")
        }
        "AutoBookMapEntity" -> {
            val text = str("text").ifEmpty { "#${row.recordId}" }
            val bid = long("bookId")
            val target = bookNames[bid] ?: "账本 #$bid"
            AutoRuleDisplay("book_${row.id}", 4, "账本", text, "→ $target")
        }
        "AutoShopMapEntity" -> {
            val text = str("text").ifEmpty { "#${row.recordId}" }
            val sid = long("shopId")
            val target = shopNames[sid] ?: "商家 #$sid"
            AutoRuleDisplay("shop_${row.id}", 5, "商家", text, "→ $target")
        }
        "AutoTagMapEntity" -> {
            val text = str("text").ifEmpty { "#${row.recordId}" }
            AutoRuleDisplay("tag_${row.id}", 3, "标签", text, obj["_tagIds"]?.toString().orEmpty())
        }
        "AutoMemberMapEntity" -> {
            val text = str("text").ifEmpty { "#${row.recordId}" }
            AutoRuleDisplay("mem_${row.id}", 3, "成员", text, obj["_memberIds"]?.toString().orEmpty())
        }
        "AutoDraftEntity" -> {
            val pkg = str("packageName").ifEmpty { "自动记账草稿" }
            val modelRaw = str("model")
            val summary = runCatching {
                val m = AutoRuleJson.parseToJsonElement(modelRaw) as? JsonObject
                val amt = (m?.get("amount") as? JsonPrimitive)?.content.orEmpty()
                val data = m?.get("data") as? JsonObject
                val shop = (data?.get("shop") as? JsonPrimitive)?.content.orEmpty()
                val acc = (data?.get("account") as? JsonPrimitive)?.content.orEmpty()
                listOfNotNull(
                    amt.takeIf { it.isNotEmpty() }?.let { "¥$it" },
                    acc.takeIf { it.isNotEmpty() },
                    shop.takeIf { it.isNotEmpty() },
                ).joinToString(" · ")
            }.getOrNull().orEmpty().ifEmpty { modelRaw.take(80) }
            AutoRuleDisplay("draft_${row.id}", 6, "草稿", pkg, summary)
        }
        "SmsEntity" -> {
            val content = str("content")
            AutoRuleDisplay("sms_${row.id}", 6, "短信", content.take(28).ifEmpty { "短信 #${row.recordId}" }, content)
        }
        else -> null
    }
}
