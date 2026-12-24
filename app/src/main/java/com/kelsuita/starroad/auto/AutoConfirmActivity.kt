package com.kelsuita.starroad.auto

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.basic.Scaffold
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kelsuita.starroad.auto.vector.CategoryVectorEngine
import com.kelsuita.starroad.data.Languages
import com.kelsuita.starroad.data.PreferencesStore
import com.kelsuita.starroad.data.db.CategoryVectorEntity
import com.kelsuita.starroad.data.db.StarroadDatabase
import com.kelsuita.starroad.data.repo.DetailRepository
import com.kelsuita.starroad.data.repo.SaveDetailResult
import com.kelsuita.starroad.data.tr
import com.kelsuita.starroad.domain.DetailForm
import com.kelsuita.starroad.ui.AccountPickerSheet
import com.kelsuita.starroad.ui.AppBottomSheet
import com.kelsuita.starroad.ui.CategoryPickerSheet
import com.kelsuita.starroad.ui.LocalBlurActive
import com.kelsuita.starroad.ui.LocalModalBackdrop
import com.kelsuita.starroad.ui.SegmentedTypeRow
import com.kelsuita.starroad.ui.SheetTextField
import kotlin.math.roundToLong
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/**
 * Translucent host Activity that presents a Starroad Miuix BottomSheet when
 * [StarroadAccessibilityService] captures a payment, matching Xiaoxing's quick-confirm UX.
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
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = Color.Transparent,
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
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val accounts by remember { database.accountDao().observeActiveAccounts() }.collectAsState(initial = emptyList())
    val accountGroups by remember { database.accountDao().observeActiveGroups() }.collectAsState(initial = emptyList())
    val currenciesList by remember { database.currencyDao().observeActive() }.collectAsState(initial = emptyList())
    val currencies = remember(currenciesList) { currenciesList.associateBy { it.id.toInt() } }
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

    var showCategoryPicker by remember { mutableStateOf(false) }
    var showAccountPicker by remember { mutableStateOf(false) }
    var pickingAccount2 by remember { mutableStateOf(false) }
    var sheetVisible by remember { mutableStateOf(true) }

    androidx.compose.runtime.LaunchedEffect(sheetVisible) {
        if (!sheetVisible) {
            delay(220L)
            onClose()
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
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { sheetVisible = false },
            ),
    ) {
        AppBottomSheet(
            show = sheetVisible,
            title = if (ruleName.isNotBlank()) "自动记账 · $ruleName" else tr("more.auto_accounting"),
            onDismissRequest = { sheetVisible = false },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 8.dp,
                        bottom = innerPadding.calculateBottomPadding() + 20.dp,
                    ),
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

                if (detailType in 0..1) {
                    BasicComponent(
                        title = tr("detail.create.category"),
                        endActions = {
                            Text(
                                text = listOfNotNull(currentBig?.name, currentSmall?.name).joinToString(" · ").ifBlank { tr("common.none") },
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        },
                        onClick = { showCategoryPicker = true },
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
                        showAccountPicker = true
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
                            showAccountPicker = true
                        },
                    )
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
                        onClick = { sheetVisible = false },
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

        CategoryPickerSheet(
            show = showCategoryPicker,
            bigCategories = typedBigs,
            smallCategories = typedSmalls,
            selectedSmallId = currentSmall?.id ?: 0L,
            detailType = detailType,
            bookId = bookId,
            onSelect = { big, small ->
                selectedBigId = big.id
                selectedSmallId = small.id
                userChangedCategory = true
            },
            onDismiss = { showCategoryPicker = false },
        )

        AccountPickerSheet(
            show = showAccountPicker,
            accounts = accounts,
            accountGroups = accountGroups,
            balances = emptyMap(),
            currencies = currencies,
            selectedAccountId = if (pickingAccount2) selectedAccount2Id else selectedAccountId,
            amountsHidden = false,
            onToggleAmountsHidden = {},
            canMulti = false,
            onSelectSingle = { acc ->
                if (pickingAccount2) selectedAccount2Id = acc.id else selectedAccountId = acc.id
            },
            onDismiss = { showAccountPicker = false },
        )
    }
}
