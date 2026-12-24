package com.kelsuita.starroad.auto

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.auto.vector.CategoryVectorEngine
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.CategoryVectorEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.repo.SaveDetailResult
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.DetailForm
import com.kelsuita.starroad.ui.AppBackHandler
import com.kelsuita.starroad.ui.AppCardRadius
import com.kelsuita.starroad.ui.Card
import com.kelsuita.starroad.ui.LocalBlurActive
import com.kelsuita.starroad.ui.LocalModalBackdrop
import com.kelsuita.starroad.ui.SegmentedTypeRow
import com.kelsuita.starroad.ui.SheetTextField
import com.kelsuita.starroad.ui.iconBack
import com.kelsuita.starroad.ui.iconClose
import com.kelsuita.starroad.ui.sheetMaxHeight
import kotlin.math.roundToLong
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/**
 * Translucent host Activity that presents [AutoConfirmSheetHost] as a fallback when launched
 * directly (foreground/testing), sharing the exact same self-contained bottom sheet UI as
 * [AutoOverlayHost].
 */
class AutoConfirmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val bookId = intent.getLongExtra(EXTRA_BOOK_ID, 1L)
        val initType = intent.getIntExtra(EXTRA_DETAIL_TYPE, 0).coerceIn(0, 2)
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

private enum class OverlaySubView { FORM, CATEGORY, ACCOUNT }

/**
 * Self-contained bottom sheet card (modeled on Tally's direct WindowManager overlay card) with
 * zero dependency on Miuix `OverlayHost` / `OverlayBottomSheet`, guaranteeing immediate visibility
 * and clean dismissal inside an `AccessibilityService` overlay window.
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
    onClose: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accounts by remember { database.accountDao().observeActiveAccounts() }.collectAsState(initial = emptyList())
    val bigCategories by remember(bookId) { database.categoryDao().observeBig(bookId) }.collectAsState(initial = emptyList())
    val smallCategories by remember(bookId) { database.categoryDao().observeSmall(bookId) }.collectAsState(initial = emptyList())
    val members by remember(bookId) { database.memberDao().observeActive(bookId) }.collectAsState(initial = emptyList())

    var detailType by remember { mutableIntStateOf(initType) }
    val amountState = rememberTextFieldState(initialText = "%.2f".format(initAmountCents / 100.0))
    val remarkState = rememberTextFieldState(initialText = initRemark)
    var selectedBigId by remember { mutableLongStateOf(initBigId) }
    var selectedSmallId by remember { mutableLongStateOf(initSmallId) }
    var selectedAccountId by remember { mutableLongStateOf(initAccountId) }
    var selectedAccount2Id by remember { mutableLongStateOf(initAccount2Id) }
    var userChangedCategory by remember { mutableStateOf(false) }

    var subView by remember { mutableStateOf(OverlaySubView.FORM) }
    var pickingAccount2 by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        visible = true
    }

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

    AppBackHandler(enabled = true) {
        if (subView != OverlaySubView.FORM) {
            subView = OverlaySubView.FORM
        } else {
            requestClose()
        }
    }

    val typedBigs = remember(bigCategories, detailType) { bigCategories.filter { it.detailType == detailType } }
    val typedSmalls = remember(smallCategories, detailType) { smallCategories.filter { it.detailType == detailType } }
    val currentSmall = typedSmalls.firstOrNull { it.id == selectedSmallId } ?: typedSmalls.firstOrNull()
    val currentBig = typedBigs.firstOrNull { it.id == (currentSmall?.bigTypeId ?: selectedBigId) } ?: typedBigs.firstOrNull()
    val currentAcc = accounts.firstOrNull { it.id == selectedAccountId } ?: accounts.firstOrNull()
    val currentAcc2 = accounts.firstOrNull { it.id == selectedAccount2Id }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (visible) 0.25f else 0f))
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
                initialOffsetY = { it / 2 },
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
            ),
            exit = fadeOut() + slideOutVertically(
                targetOffsetY = { it / 2 },
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .navigationBarsPadding()
                    .imePadding()
                    .squircleSurface(
                        color = MiuixTheme.colorScheme.surface,
                        cornerRadius = 28.dp,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header row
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
                        Spacer(Modifier.width(40.dp))
                    }
                    Text(
                        text = when (subView) {
                            OverlaySubView.FORM -> if (ruleName.isNotBlank()) "自动记账 · $ruleName" else tr("more.auto_accounting")
                            OverlaySubView.CATEGORY -> tr("detail.create.category")
                            OverlaySubView.ACCOUNT -> if (pickingAccount2) tr("detail.create.account_in") else tr("detail.create.account")
                        },
                        style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    IconButton(onClick = { requestClose() }) {
                        Icon(iconClose, tr("common.close"), tint = MiuixTheme.colorScheme.onSurface)
                    }
                }

                when (subView) {
                    OverlaySubView.FORM -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sheetMaxHeight(0.68f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SegmentedTypeRow(
                                tabs = listOf(tr("detail.type.expense"), tr("detail.type.income"), tr("detail.type.transfer")),
                                selectedIndex = detailType,
                                onSelect = { detailType = it },
                                insideCard = true,
                            )

                            SheetTextField(
                                state = amountState,
                                label = tr("detail.create.amount"),
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = AppCardRadius,
                                insideMargin = PaddingValues(0.dp),
                            ) {
                                if (detailType in 0..1) {
                                    BasicComponent(
                                        title = tr("detail.create.category"),
                                        endActions = {
                                            Text(
                                                text = listOfNotNull(currentBig?.name, currentSmall?.name)
                                                    .joinToString(" · ")
                                                    .ifBlank { tr("common.none") },
                                                style = MiuixTheme.textStyles.body2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        },
                                        onClick = { subView = OverlaySubView.CATEGORY },
                                    )
                                }

                                BasicComponent(
                                    title = if (detailType == 2) tr("detail.create.account_out") else tr("detail.create.account"),
                                    endActions = {
                                        Text(
                                            text = currentAcc?.name ?: tr("common.none"),
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    },
                                    onClick = {
                                        pickingAccount2 = false
                                        subView = OverlaySubView.ACCOUNT
                                    },
                                )

                                if (detailType == 2) {
                                    BasicComponent(
                                        title = tr("detail.create.account_in"),
                                        endActions = {
                                            Text(
                                                text = currentAcc2?.name ?: tr("common.none"),
                                                style = MiuixTheme.textStyles.body2,
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        },
                                        onClick = {
                                            pickingAccount2 = true
                                            subView = OverlaySubView.ACCOUNT
                                        },
                                    )
                                }
                            }

                            SheetTextField(
                                state = remarkState,
                                label = tr("detail.create.remark"),
                                useLabelAsPlaceholder = true,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Button(
                                    onClick = { requestClose() },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(tr("common.cancel"))
                                }
                                Button(
                                    onClick = {
                                        val yuan = amountState.text.toString().trim().toDoubleOrNull() ?: 0.0
                                        val cents = (yuan * 100.0).roundToLong()
                                        if (cents <= 0L) return@Button
                                        scope.launch {
                                            val book = database.bookDao().getById(bookId)
                                            val defaultMemberId = members.firstOrNull { it.isDefault != 0 }?.id ?: 0L
                                            val form = DetailForm(
                                                bookId = bookId,
                                                detailType = detailType,
                                                source = 1,
                                                amountCents = cents,
                                                currencyId = book?.currencyId ?: 0,
                                                timeMs = initTimeMs,
                                                bigTypeId = currentBig?.id ?: 0L,
                                                smallTypeId = currentSmall?.id ?: 0L,
                                                smallTypeDetailType = detailType,
                                                accountId = currentAcc?.id ?: 0L,
                                                account2Id = if (detailType == 2) (currentAcc2?.id ?: 0L) else 0L,
                                                memberId = defaultMemberId,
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
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColorsPrimary(),
                                ) {
                                    Text(tr("common.save"), color = MiuixTheme.colorScheme.onPrimary)
                                }
                            }
                        }
                    }

                    OverlaySubView.CATEGORY -> {
                        val bigMap = remember(typedBigs) { typedBigs.associateBy { it.id } }
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sheetMaxHeight(0.55f),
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
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sheetMaxHeight(0.55f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val activeId = if (pickingAccount2) selectedAccount2Id else selectedAccountId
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
                }
            }
        }
    }
}
