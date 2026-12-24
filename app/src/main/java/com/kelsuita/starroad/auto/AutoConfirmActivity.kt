package com.kelsuita.starroad.auto

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kelsuita.starroad.auto.vector.CategoryVectorEngine
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.CategoryVectorEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.repo.SaveDetailResult
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.DetailForm
import com.kelsuita.starroad.ui.ActionCapsule
import com.kelsuita.starroad.ui.AppCardRadius
import com.kelsuita.starroad.ui.Card
import com.kelsuita.starroad.ui.CategoryIcons
import com.kelsuita.starroad.ui.ColoredSymbolBadge
import com.kelsuita.starroad.ui.LocalBlurActive
import com.kelsuita.starroad.ui.LocalModalBackdrop
import com.kelsuita.starroad.ui.SegmentedTypeRow
import com.kelsuita.starroad.ui.SettingsAccents
import com.kelsuita.starroad.ui.SheetTextField
import com.kelsuita.starroad.ui.expenseColor
import com.kelsuita.starroad.ui.iconBack
import com.kelsuita.starroad.ui.iconBankCard
import com.kelsuita.starroad.ui.iconChevronForward
import com.kelsuita.starroad.ui.iconClose
import com.kelsuita.starroad.ui.iconWallet
import com.kelsuita.starroad.ui.incomeColor
import com.kelsuita.starroad.ui.sheetMaxHeight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.squircle.absoluteSquircleSurface
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/**
 * Translucent host Activity presenting [AutoConfirmSheetHost] when launched directly, sharing the
 * exact same bottom-docked Miuix BottomSheet UI as [AutoOverlayHost].
 */
class AutoConfirmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val bookId = intent.getLongExtra(EXTRA_BOOK_ID, 1L)
        val initType = intent.getIntExtra(EXTRA_DETAIL_TYPE, 0).coerceIn(0, 3)
        val initAmountCents = intent.getLongExtra(EXTRA_AMOUNT_CENTS, 0L)
        val initTimeMs = intent.getLongExtra(EXTRA_TIME_MS, System.currentTimeMillis())
        val initBigId = intent.getLongExtra(EXTRA_BIG_ID, 0L)
        val initSmallId = intent.getLongExtra(EXTRA_SMALL_ID, 0L)
        val initAccountId = intent.getLongExtra(EXTRA_ACCOUNT_ID, 0L)
        val initAccount2Id = intent.getLongExtra(EXTRA_ACCOUNT2_ID, 0L)
        val initRemark = intent.getStringExtra(EXTRA_REMARK).orEmpty()
        val ruleName = intent.getStringExtra(EXTRA_RULE_NAME).orEmpty()

        val prefs = PreferencesStore(this)
        val appearance = prefs.appearance()
        val database = StarroadDatabase.getInstance(this)

        setContent {
            val dark = when (appearance.themeMode) {
                1 -> true
                2 -> false
                else -> isSystemInDarkTheme()
            }
            val controller = remember(dark) {
                ThemeController(colorSchemeMode = if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light)
            }
            MiuixTheme(controller = controller) {
                CompositionLocalProvider(
                    LocalBlurActive provides false,
                    LocalModalBackdrop provides null,
                ) {
                    AutoConfirmSheetHost(
                        database = database,
                        bookId = bookId,
                        initType = initType,
                        initAmountCents = initAmountCents,
                        initTimeMs = initTimeMs,
                        initBigId = initBigId,
                        initSmallId = initSmallId,
                        initAccountId = initAccountId,
                        initAccount2Id = initAccount2Id,
                        initRemark = initRemark,
                        ruleName = ruleName,
                        onClose = { finish() },
                        onSaved = { msg ->
                            Toast.makeText(this@AutoConfirmActivity, msg, Toast.LENGTH_SHORT).show()
                            finish()
                        },
                    )
                }
            }
        }
    }

    companion object {
        const val EXTRA_BOOK_ID = "book_id"
        const val EXTRA_DETAIL_TYPE = "detail_type"
        const val EXTRA_AMOUNT_CENTS = "amount_cents"
        const val EXTRA_TIME_MS = "time_ms"
        const val EXTRA_BIG_ID = "big_id"
        const val EXTRA_SMALL_ID = "small_id"
        const val EXTRA_ACCOUNT_ID = "account_id"
        const val EXTRA_ACCOUNT2_ID = "account2_id"
        const val EXTRA_REMARK = "remark"
        const val EXTRA_RULE_NAME = "rule_name"
    }
}

private enum class OverlaySubView { FORM, CATEGORY, ACCOUNT, MEMBER, TAG, SHOP, DATE }

/**
 * Bottom-docked Miuix BottomSheet showing the full DetailCreate form (without the custom keypad)
 * for auto-accounting confirmation. Self-contained (zero `OverlayHost` dependency) so it renders
 * immediately and reliably inside `WindowManager` overlays.
 */
@Composable
internal fun AutoConfirmSheetHost(
    database: StarroadDatabase,
    bookId: Long,
    initType: Int,
    initAmountCents: Long,
    initTimeMs: Long,
    initBigId: Long,
    initSmallId: Long,
    initAccountId: Long,
    initAccount2Id: Long,
    initRemark: String,
    ruleName: String,
    existingDetailId: Long = 0L,
    onCollapsedChanged: (Boolean) -> Unit = {},
    onClose: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accounts by remember { database.accountDao().observeActiveAccounts() }.collectAsState(initial = emptyList())
    val bigCategories by remember(bookId) { database.categoryDao().observeBig(bookId) }.collectAsState(initial = emptyList())
    val smallCategories by remember(bookId) { database.categoryDao().observeSmall(bookId) }.collectAsState(initial = emptyList())
    val members by remember(bookId) { database.memberDao().observeActive(bookId) }.collectAsState(initial = emptyList())
    val tags by remember(bookId) { database.tagDao().observeActive(bookId) }.collectAsState(initial = emptyList())
    val shops by remember(bookId) { database.shopDao().observeActive(bookId) }.collectAsState(initial = emptyList())

    var detailType by remember { mutableIntStateOf(initType.coerceIn(0, 3)) }
    val amountState = rememberTextFieldState(initialText = "%.2f".format(initAmountCents / 100.0))
    val remarkState = rememberTextFieldState(initialText = initRemark)
    var selectedBigId by remember { mutableLongStateOf(initBigId) }
    var selectedSmallId by remember { mutableLongStateOf(initSmallId) }
    var selectedAccountId by remember { mutableLongStateOf(initAccountId) }
    var selectedAccount2Id by remember { mutableLongStateOf(initAccount2Id) }
    var selectedMemberId by remember { mutableLongStateOf(0L) }
    var selectedTagId by remember { mutableLongStateOf(0L) }
    var selectedShopId by remember { mutableLongStateOf(0L) }
    var timeMs by remember { mutableLongStateOf(initTimeMs) }
    var bx by remember { mutableIntStateOf(0) }
    var isNotInclude by remember { mutableStateOf(false) }
    var userChangedCategory by remember { mutableStateOf(false) }

    LaunchedEffect(members) {
        if (selectedMemberId == 0L) {
            selectedMemberId = members.firstOrNull { it.isDefault != 0 }?.id
                ?: members.firstOrNull()?.id
                ?: 0L
        }
    }

    var subView by remember { mutableStateOf(OverlaySubView.FORM) }
    var pickingAccount2 by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    var collapsed by remember { mutableStateOf(false) }

    LaunchedEffect(collapsed) { onCollapsedChanged(collapsed) }
    LaunchedEffect(Unit) { visible = true }

    fun requestClose() {
        if (closing) return
        closing = true
        visible = false
    }

    LaunchedEffect(closing) {
        if (closing) {
            delay(180L)
            onClose()
        }
    }

    BackHandler(enabled = true) {
        if (subView != OverlaySubView.FORM) {
            subView = OverlaySubView.FORM
        } else {
            requestClose()
        }
    }

    val typedBigs = remember(bigCategories, detailType) { bigCategories.filter { it.detailType == detailType } }
    val typedSmalls = remember(smallCategories, detailType) { smallCategories.filter { it.detailType == detailType } }
    val quickSmalls = remember(typedSmalls) { typedSmalls.take(12) }
    val currentSmall = typedSmalls.firstOrNull { it.id == selectedSmallId } ?: typedSmalls.firstOrNull()
    val currentBig = typedBigs.firstOrNull { it.id == (currentSmall?.bigTypeId ?: selectedBigId) } ?: typedBigs.firstOrNull()
    val currentAcc = accounts.firstOrNull { it.id == selectedAccountId } ?: accounts.firstOrNull()
    val currentAcc2 = accounts.firstOrNull { it.id == selectedAccount2Id }
    val currentMember = members.firstOrNull { it.id == selectedMemberId }
    val currentTag = tags.firstOrNull { it.id == selectedTagId }
    val currentShop = shops.firstOrNull { it.id == selectedShopId }

    val typeTabs = listOf(
        tr("detail.type.expense"),
        tr("detail.type.income"),
        tr("detail.type.transfer"),
        tr("detail.type.borrow"),
    )
    val amountColor = when (detailType) {
        0 -> expenseColor()
        1 -> incomeColor()
        else -> MiuixTheme.colorScheme.onSurface
    }
    val dateFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.CHINA) }

    fun doSave() {
        val yuan = amountState.text.toString().replace(",", "").trim().toDoubleOrNull() ?: 0.0
        val cents = (yuan * 100.0).roundToLong()
        if (cents <= 0L) return
        scope.launch {
            val book = database.bookDao().getById(bookId)
            val form = DetailForm(
                editId = existingDetailId.takeIf { it > 0L },
                bookId = bookId,
                detailType = detailType,
                source = 1,
                amountCents = cents,
                currencyId = book?.currencyId ?: 0,
                timeMs = timeMs,
                bigTypeId = if (detailType in 0..1) (currentBig?.id ?: 0L) else 0L,
                smallTypeId = if (detailType in 0..1) (currentSmall?.id ?: 0L) else 0L,
                smallTypeDetailType = detailType,
                accountId = currentAcc?.id ?: 0L,
                account2Id = if (detailType in 2..3) (currentAcc2?.id ?: 0L) else 0L,
                tagId = selectedTagId,
                shopId = selectedShopId,
                memberId = selectedMemberId,
                bx = if (detailType == 0) bx else 0,
                isNotInclude = isNotInclude,
                remark = remarkState.text.toString().trim(),
            )
            val res = DetailRepository(database).saveDetail(form)
            if (res is SaveDetailResult.Success) {
                if (detailType in 0..1 && currentBig != null) {
                    CategoryVectorEngine.learnSample(
                        context = context,
                        database = database,
                        rawText = form.remark,
                        detailType = detailType,
                        bigName = currentBig.name,
                        smallName = currentSmall?.name.orEmpty(),
                        source = if (userChangedCategory) {
                            CategoryVectorEntity.SOURCE_A11Y_STRONG
                        } else {
                            CategoryVectorEntity.SOURCE_A11Y_WEAK
                        },
                        detailId = res.primaryId,
                    )
                }
                onSaved(tr("common.saved"))
            }
        }
    }

    if (collapsed) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .absoluteSquircleSurface(
                    color = MiuixTheme.colorScheme.surface,
                    topLeft = 20.dp,
                    topRight = 20.dp,
                    bottomRight = 0.dp,
                    bottomLeft = 0.dp,
                )
                .clickable { collapsed = false }
                .navigationBarsPadding()
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MiuixTheme.colorScheme.onSurfaceVariantActions.copy(alpha = 0.35f)),
                )
                Text(
                    text = "轻触重新展开记账面板",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (visible) 0.28f else 0f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { requestClose() },
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
            ),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it }),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .absoluteSquircleSurface(
                        color = MiuixTheme.colorScheme.surface,
                        topLeft = 28.dp,
                        topRight = 28.dp,
                        bottomRight = 0.dp,
                        bottomLeft = 0.dp,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .navigationBarsPadding()
                    .imePadding()
                    .animateContentSize(
                        animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
                    )
                    .padding(horizontal = 16.dp)
                    .padding(top = 10.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // BottomSheet drag handle (swipe down to collapse like Xiaoxing)
                var dragAccum by remember { mutableIntStateOf(0) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = { dragAccum = 0 },
                                onVerticalDrag = { _, dragAmount ->
                                    dragAccum += dragAmount.toInt()
                                    if (dragAccum > 80) {
                                        collapsed = true
                                        dragAccum = 0
                                    }
                                },
                            )
                        }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MiuixTheme.colorScheme.onSurfaceVariantActions.copy(alpha = 0.35f)),
                    )
                }

                // Standard Miuix BottomSheet header: Close/Back | Title | Save
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (subView != OverlaySubView.FORM) {
                        IconButton(onClick = { subView = OverlaySubView.FORM }) {
                            Icon(iconBack, tr("common.back"), tint = MiuixTheme.colorScheme.onSurface)
                        }
                    } else {
                        IconButton(onClick = { requestClose() }) {
                            Icon(iconClose, tr("common.close"), tint = MiuixTheme.colorScheme.onSurface)
                        }
                    }

                    Text(
                        text = when (subView) {
                            OverlaySubView.FORM -> if (ruleName.isNotBlank()) ruleName else tr("more.auto_accounting")
                            OverlaySubView.CATEGORY -> tr("detail.create.category")
                            OverlaySubView.ACCOUNT -> if (pickingAccount2) tr("detail.create.account_to") else tr("detail.create.account")
                            OverlaySubView.MEMBER -> tr("detail.create.chip_member")
                            OverlaySubView.TAG -> tr("detail.create.chip_tag")
                            OverlaySubView.SHOP -> tr("detail.create.chip_shop")
                            OverlaySubView.DATE -> tr("detail.create.chip_date")
                        },
                        style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        textAlign = TextAlign.Center,
                    )

                    if (subView == OverlaySubView.FORM) {
                        TextButton(
                            text = tr("common.save"),
                            onClick = { doSave() },
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    } else {
                        Spacer(Modifier.width(40.dp))
                    }
                }

                when (subView) {
                    OverlaySubView.FORM -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sheetMaxHeight(0.68f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            // 0. Duplicate record banner (Layer 5 auto_repeat edit mode)
                            if (existingDetailId > 0L) {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = AppCardRadius,
                                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Text(
                                        text = tr("auto.repeat_banner"),
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.error,
                                    )
                                }
                            }

                            // 1. Type segmented bar (Expense / Income / Transfer / Borrow)
                            SegmentedTypeRow(
                                tabs = typeTabs,
                                selectedIndex = detailType,
                                onSelect = { detailType = it },
                                insideCard = true,
                            )

                            // 2. Category + direct system-keyboard Amount card (matches DetailCreatePage)
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(CircleShape)
                                            .clickable(enabled = detailType in 0..1) {
                                                subView = OverlaySubView.CATEGORY
                                            }
                                            .padding(end = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        ColoredSymbolBadge(
                                            icon = if (detailType in 0..1) {
                                                CategoryIcons.resolve(
                                                    iconKey = currentSmall?.icon ?: currentBig?.icon,
                                                    smallName = currentSmall?.name,
                                                    bigName = currentBig?.name,
                                                    detailType = detailType,
                                                )
                                            } else {
                                                iconWallet
                                            },
                                            color = when (detailType) {
                                                0 -> expenseColor()
                                                1 -> incomeColor()
                                                2 -> SettingsAccents.Blue
                                                else -> SettingsAccents.Purple
                                            },
                                            sizeDp = 38,
                                            iconSizeDp = 20,
                                            cornerDp = 11,
                                        )
                                        Text(
                                            text = if (detailType in 0..1) {
                                                currentSmall?.name ?: currentBig?.name ?: tr("detail.create.category")
                                            } else {
                                                typeTabs[detailType]
                                            },
                                            style = MiuixTheme.textStyles.headline2,
                                            color = MiuixTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (detailType in 0..1) {
                                            Icon(
                                                imageVector = iconChevronForward,
                                                contentDescription = tr("detail.create.more_category"),
                                                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        Text(
                                            text = "¥",
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = amountColor,
                                        )
                                        BasicTextField(
                                            state = amountState,
                                            textStyle = MiuixTheme.textStyles.title2.copy(
                                                fontSize = 26.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = amountColor,
                                                textAlign = TextAlign.End,
                                            ),
                                            lineLimits = TextFieldLineLimits.SingleLine,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            cursorBrush = SolidColor(MiuixTheme.colorScheme.primary),
                                            modifier = Modifier.width(124.dp),
                                        )
                                    }
                                }
                            }

                            // 3. Quick category capsules grid (3 rows x 4 cols, matches DetailCreatePage)
                            if (detailType in 0..1 && quickSmalls.isNotEmpty()) {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = AppCardRadius,
                                    insideMargin = PaddingValues(12.dp),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        quickSmalls.chunked(4).forEach { row ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                row.forEach { sm ->
                                                    val sel = sm.id == currentSmall?.id
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (sel) MiuixTheme.colorScheme.tertiaryContainer
                                                                else MiuixTheme.colorScheme.surfaceContainerHigh,
                                                            )
                                                            .clickable {
                                                                selectedSmallId = sm.id
                                                                selectedBigId = sm.bigTypeId
                                                                userChangedCategory = true
                                                            }
                                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Text(
                                                            text = sm.name,
                                                            style = MiuixTheme.textStyles.footnote1.copy(
                                                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                                            ),
                                                            color = if (sel) {
                                                                MiuixTheme.colorScheme.onTertiaryContainer
                                                            } else {
                                                                MiuixTheme.colorScheme.onSurface
                                                            },
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                                if (row.size < 4) {
                                                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 4. Account card (single or dual for transfer/borrow)
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                BasicComponent(
                                    title = if (detailType in 2..3) tr("detail.create.account_from") else tr("detail.create.account"),
                                    startAction = {
                                        ColoredSymbolBadge(iconWallet, SettingsAccents.Blue, sizeDp = 30, iconSizeDp = 16, cornerDp = 8)
                                    },
                                    endActions = {
                                        Text(
                                            text = currentAcc?.name ?: tr("detail.create.account_pick"),
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                        )
                                    },
                                    onClick = {
                                        pickingAccount2 = false
                                        subView = OverlaySubView.ACCOUNT
                                    },
                                )
                                if (detailType in 2..3) {
                                    BasicComponent(
                                        title = tr("detail.create.account_to"),
                                        startAction = {
                                            ColoredSymbolBadge(iconBankCard, SettingsAccents.Teal, sizeDp = 30, iconSizeDp = 16, cornerDp = 8)
                                        },
                                        endActions = {
                                            Text(
                                                text = currentAcc2?.name ?: tr("detail.create.account_pick"),
                                                style = MiuixTheme.textStyles.body2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                            )
                                        },
                                        onClick = {
                                            pickingAccount2 = true
                                            subView = OverlaySubView.ACCOUNT
                                        },
                                    )
                                }
                            }

                            // 5. Remark input
                            SheetTextField(
                                state = remarkState,
                                label = tr("detail.create.remark_hint"),
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            // 6. Attribute capsules row (Date / Member / Tag / Shop / Reimburse / Not-include)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ActionCapsule(
                                    label = dateFmt.format(Date(timeMs)),
                                    selected = true,
                                    onClick = { subView = OverlaySubView.DATE },
                                )
                                if (members.isNotEmpty()) {
                                    ActionCapsule(
                                        label = currentMember?.name ?: tr("detail.create.chip_member"),
                                        selected = selectedMemberId > 0L,
                                        onClick = { subView = OverlaySubView.MEMBER },
                                    )
                                }
                                if (tags.isNotEmpty()) {
                                    ActionCapsule(
                                        label = currentTag?.name ?: tr("detail.create.chip_tag"),
                                        selected = selectedTagId > 0L,
                                        onClick = { subView = OverlaySubView.TAG },
                                    )
                                }
                                if (shops.isNotEmpty()) {
                                    ActionCapsule(
                                        label = currentShop?.name ?: tr("detail.create.chip_shop"),
                                        selected = selectedShopId > 0L,
                                        onClick = { subView = OverlaySubView.SHOP },
                                    )
                                }
                                if (detailType == 0) {
                                    ActionCapsule(
                                        label = tr(if (bx == 1) "detail.create.chip_bx_pending" else "detail.create.chip_bx"),
                                        selected = bx == 1,
                                        onClick = { bx = if (bx == 1) 0 else 1 },
                                    )
                                }
                                ActionCapsule(
                                    label = tr("detail.create.chip_not_include"),
                                    selected = isNotInclude,
                                    onClick = { isNotInclude = !isNotInclude },
                                )
                            }
                        }

                        // 7. Bottom primary Save button
                        Button(
                            onClick = { doSave() },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                        }
                    }

                    OverlaySubView.CATEGORY -> {
                        val bigMap = remember(typedBigs) { typedBigs.associateBy { it.id } }
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().sheetMaxHeight(0.55f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(typedSmalls, key = { it.id }) { small ->
                                val big = bigMap[small.bigTypeId]
                                val isSel = small.id == currentSmall?.id
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = AppCardRadius,
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                    BasicComponent(
                                        title = small.name,
                                        summary = big?.name,
                                        endActions = {
                                            if (isSel) {
                                                Text(
                                                    text = "✓",
                                                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Bold),
                                                    color = MiuixTheme.colorScheme.primary,
                                                )
                                            }
                                        },
                                        onClick = {
                                            selectedBigId = small.bigTypeId
                                            selectedSmallId = small.id
                                            userChangedCategory = true
                                            subView = OverlaySubView.FORM
                                        },
                                    )
                                }
                            }
                        }
                    }

                    OverlaySubView.ACCOUNT -> {
                        val activeId = if (pickingAccount2) selectedAccount2Id else selectedAccountId
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().sheetMaxHeight(0.55f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(accounts, key = { it.id }) { acc ->
                                val isSel = acc.id == activeId
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = AppCardRadius,
                                    insideMargin = PaddingValues(0.dp),
                                ) {
                                    BasicComponent(
                                        title = acc.name,
                                        summary = acc.remark?.takeIf { it.isNotBlank() },
                                        endActions = {
                                            if (isSel) {
                                                Text(
                                                    text = "✓",
                                                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Bold),
                                                    color = MiuixTheme.colorScheme.primary,
                                                )
                                            }
                                        },
                                        onClick = {
                                            if (pickingAccount2) selectedAccount2Id = acc.id else selectedAccountId = acc.id
                                            subView = OverlaySubView.FORM
                                        },
                                    )
                                }
                            }
                        }
                    }

                    OverlaySubView.MEMBER -> {
                        SimpleIdPickerList(
                            items = members.map { it.id to it.name },
                            selectedId = selectedMemberId,
                            allowClear = true,
                            onSelect = { selectedMemberId = it; subView = OverlaySubView.FORM },
                        )
                    }

                    OverlaySubView.TAG -> {
                        SimpleIdPickerList(
                            items = tags.map { it.id to it.name },
                            selectedId = selectedTagId,
                            allowClear = true,
                            onSelect = { selectedTagId = it; subView = OverlaySubView.FORM },
                        )
                    }

                    OverlaySubView.SHOP -> {
                        SimpleIdPickerList(
                            items = shops.map { it.id to it.name },
                            selectedId = selectedShopId,
                            allowClear = true,
                            onSelect = { selectedShopId = it; subView = OverlaySubView.FORM },
                        )
                    }

                    OverlaySubView.DATE -> {
                        val nowMs = System.currentTimeMillis()
                        val yesterdayMs = nowMs - 86_400_000L
                        val options = listOf(
                            initTimeMs to "账单识别时间 (${dateFmt.format(Date(initTimeMs))})",
                            nowMs to "${tr("common.now")} (${dateFmt.format(Date(nowMs))})",
                            yesterdayMs to "${tr("common.yesterday")} (${dateFmt.format(Date(yesterdayMs))})",
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                options.forEach { (ts, label) ->
                                    BasicComponent(
                                        title = label,
                                        onClick = {
                                            timeMs = ts
                                            subView = OverlaySubView.FORM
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

@Composable
private fun SimpleIdPickerList(
    items: List<Pair<Long, String>>,
    selectedId: Long,
    allowClear: Boolean,
    onSelect: (Long) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth().sheetMaxHeight(0.50f),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (allowClear) {
            item(key = "clear") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = AppCardRadius,
                    insideMargin = PaddingValues(0.dp),
                ) {
                    BasicComponent(
                        title = tr("common.none"),
                        endActions = {
                            if (selectedId == 0L) {
                                Text(
                                    text = "✓",
                                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Bold),
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            }
                        },
                        onClick = { onSelect(0L) },
                    )
                }
            }
        }
        items(items, key = { it.first }) { (id, name) ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = AppCardRadius,
                insideMargin = PaddingValues(0.dp),
            ) {
                BasicComponent(
                    title = name,
                    endActions = {
                        if (id == selectedId) {
                            Text(
                                text = "✓",
                                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Bold),
                                color = MiuixTheme.colorScheme.primary,
                            )
                        }
                    },
                    onClick = { onSelect(id) },
                )
            }
        }
    }
}
