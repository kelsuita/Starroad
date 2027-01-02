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
    val onlyCurrentBook: Boolean = true,
    val showCover: Boolean = true,
    val showRemark: Boolean = true,
    val showCardNum: Boolean = true,
    val showCreditAvailable: Boolean = true,
    val showExpire: Boolean = true,
    val showNotInNetAssets: Boolean = true,
)

/**
 * Page-level module ids that can be interleaved with account groups on the accounts page and
 * reordered from the account sort page.
 */
object AccountPageModuleIds {
    const val COVER = "cover"
    const val REIMBURSE = "reimburse"
    const val GROUP_PREFIX = "group:"

    val leading: List<String> = listOf(COVER, REIMBURSE)

    fun group(groupId: Long): String = "$GROUP_PREFIX$groupId"

    fun groupId(id: String): Long? =
        if (id.startsWith(GROUP_PREFIX)) id.removePrefix(GROUP_PREFIX).toLongOrNull() else null

    /**
     * Keeps saved positions, prepends cover / pending reimbursement before groups for legacy
     * settings, drops unknown ids and appends newly added groups at the end.
     */
    fun normalize(order: List<String>, groupIds: List<Long>): List<String> {
        val groupTokens = groupIds.map(::group)
        val valid = (leading + groupTokens).toSet()
        val known = order.filter { it in valid }.distinct()
        val missingLeading = leading.filter { it !in known }
        return (missingLeading + known + groupTokens).distinct()
    }

    /**
     * Applies a reorder of the currently visible subset while keeping unseen persisted `group:*`
     * entries from [previousOrder] at their existing slots so temporarily empty/hidden groups
     * retain their positions when they reappear.
     */
    fun mergeVisibleReorder(
        previousOrder: List<String>,
        reorderedVisible: List<String>,
    ): List<String> {
        val visibleSet = reorderedVisible.toSet()
        val merged = mutableListOf<String>()
        var visibleIdx = 0
        previousOrder.distinct().forEach { id ->
            if (id in visibleSet) {
                if (visibleIdx < reorderedVisible.size) {
                    merged += reorderedVisible[visibleIdx++]
                }
            } else if (groupId(id) != null) {
                merged += id
            }
        }
        while (visibleIdx < reorderedVisible.size) {
            merged += reorderedVisible[visibleIdx++]
        }
        return merged.distinct()
    }
}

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
    /** Order of accounts page cover / pending reimbursement / groups; see [AccountPageModuleIds]. */
    val accountModuleOrder: List<String> = AccountPageModuleIds.leading,
)
