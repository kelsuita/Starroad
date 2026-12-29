package com.kelsuita.starroad.data

import kotlinx.serialization.Serializable

/**
 * Action chip identifiers for the Detail Create horizontal bar (13 options from original
 * `detail_action_name`; auto-accounting 3 options remain hidden while auto-accounting is a shell).
 */
@Serializable
data class DetailActionOption(
    val id: String,
    val visible: Boolean = true,
)

object DetailActionIds {
    const val DATE = "date"
    const val TIME = "time"
    const val MEMBER = "member"
    const val TAG = "tag"
    const val SHOP = "shop"
    const val DISCOUNT = "discount"
    const val BORROW_DATE = "borrow_date"
    const val CURRENCY = "currency"
    const val REIMBURSE = "reimburse"
    const val REFUND = "refund"
    const val INSTALLMENT = "installment"
    const val RECEIVABLE = "receivable"
    const val NOT_INCLUDE = "not_include"

    val defaultRow1: List<DetailActionOption> = listOf(
        DetailActionOption(DATE, true),
        DetailActionOption(TIME, true),
        DetailActionOption(MEMBER, true),
        DetailActionOption(TAG, true),
        DetailActionOption(SHOP, true),
        DetailActionOption(DISCOUNT, true),
        DetailActionOption(CURRENCY, true),
    )

    val defaultRow2: List<DetailActionOption> = listOf(
        DetailActionOption(BORROW_DATE, true),
        DetailActionOption(REIMBURSE, true),
        DetailActionOption(REFUND, true),
        DetailActionOption(INSTALLMENT, true),
        DetailActionOption(RECEIVABLE, false),
        DetailActionOption(NOT_INCLUDE, true),
    )
}

object RestartResetKeys {
    const val AMOUNT = "amount"
    const val REMARK = "remark"
    const val IMAGE = "image"
    const val DATE = "date"
    const val TAG = "tag"
    const val MEMBER = "member"
    const val SHOP = "shop"

    val all: List<String> = listOf(AMOUNT, REMARK, IMAGE, DATE, TAG, MEMBER, SHOP)
    val defaultSelected: Set<String> = setOf(AMOUNT, REMARK, IMAGE)
}

/**
 * 账户列表卡片中可自定义显示的附加信息项。
 */
@Serializable
data class AccountListDisplayOptions(
    val showRemark: Boolean = true,
    val showCardNum: Boolean = true,
    val showCreditAvailable: Boolean = true,
    val showNotInNetAssets: Boolean = true,
)

/**
 * Full §5.6 Accounting Settings & §5.5 Account Sort settings with exact specified defaults.
 */
@Serializable
data class AccountingSettings(
    val fabLongPressAction: Int = -1, // -1 unset, 1 template
    val fabPosition: Int = 0, // 0 right, 1 center, 2 left
    val reimburseShowOnAccount: Boolean = true,
    val reimburseIncludeInNetAssets: Boolean = true,
    val linkAutoGroup: Boolean = true,
    val linkPriorityView: Boolean = true,
    val initialDetailType: Int = 0, // 0 expense, 1 income, 2 transfer, 3 borrow
    val commonCategoryCount: Int = 12, // 8, 12, 16 (default 3 rows x 4 cols)
    val restartResetItems: Set<String> = RestartResetKeys.defaultSelected,
    val copyKeepTime: Boolean = false,
    val tagDefaultMulti: Boolean = false,
    val showHistoryRemark: Boolean = true,
    val showHistoryOnlyAfterInput: Boolean = false,
    val showCommonRemark: Boolean = false,
    val commonRemarks: List<String> = emptyList(),
    val actionOptionsRow1: List<DetailActionOption> = DetailActionIds.defaultRow1,
    val actionOptionsRow2: List<DetailActionOption> = DetailActionIds.defaultRow2,
    val billImageQuality: Int = 1, // 0 standard, 1 high
    val autoDeleteAlbumPhoto: Boolean = false,
    val autoRememberAccount: Boolean = true,
    val autoRememberMember: Boolean = true,
    val keypadHaptic: Boolean = true,
    val keypadShowOperatorsByDefault: Boolean = false,
    val keypadReverseDigits: Boolean = false,
    val keypadSizeLarge: Boolean = false,
    val saveLocation: Boolean = false,
    val accountSortMode: Int = 0, // 0 custom, 1 balance desc, 2 balance asc
    val creditCardAutoSort: Boolean = false,
    val accountListDisplay: AccountListDisplayOptions = AccountListDisplayOptions(),
)
