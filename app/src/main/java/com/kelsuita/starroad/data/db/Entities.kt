package com.kelsuita.starroad.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "app_config")
data class AppConfigEntity(
    @PrimaryKey
    @ColumnInfo(name = "key")
    val key: String,
    @ColumnInfo(name = "value")
    val value: String,
)

@Serializable
@Entity(tableName = "book")
data class BookEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "icon")
    val icon: String? = null,
    @ColumnInfo(name = "currency_id")
    val currencyId: Int = 0,
    @ColumnInfo(name = "month_start")
    val monthStart: Int = 0,
    @ColumnInfo(name = "use_count")
    val useCount: Long = 0,
    @ColumnInfo(name = "theme")
    val theme: Int = 0,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Long = 0,
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Int = 0,
    @ColumnInfo(name = "is_hidden")
    val isHidden: Int = 0,
    @ColumnInfo(name = "chart_books")
    val chartBooks: String? = null,
    @ColumnInfo(name = "data_config")
    val dataConfig: String? = null,
    @ColumnInfo(name = "def_speeding_id")
    val defSpeedingId: Long = 0,
    @ColumnInfo(name = "def_income_id")
    val defIncomeId: Long = 0,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long = 0,
)

@Serializable
@Entity(tableName = "currency")
data class CurrencyEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "code")
    val code: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "rate")
    val rate: Double = 1.0,
    @ColumnInfo(name = "is_auto")
    val isAuto: Int = 0,
    @ColumnInfo(name = "is_custom")
    val isCustom: Int = 0,
    @ColumnInfo(name = "is_used")
    val isUsed: Int = 1,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Long = 0,
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Int = 0,
)

@Serializable
@Entity(tableName = "account_group")
data class AccountGroupEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Long = 0,
    @ColumnInfo(name = "is_closed")
    val isClosed: Int = 0,
    @ColumnInfo(name = "remark")
    val remark: String? = null,
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Int = 0,
)

@Serializable
@Entity(
    tableName = "account",
    indices = [Index(value = ["currency_id"], name = "idx_account_currency")],
)
data class AccountEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "type")
    val type: Int = 0,
    @ColumnInfo(name = "currency_id")
    val currencyId: Int = 0,
    @ColumnInfo(name = "is_record_net_assets")
    val isRecordNetAssets: Int = 1,
    @ColumnInfo(name = "is_hidden")
    val isHidden: Int = 0,
    @ColumnInfo(name = "hide_type")
    val hideType: Int = 0,
    @ColumnInfo(name = "remark")
    val remark: String? = null,
    @ColumnInfo(name = "card_num")
    val cardNum: String? = null,
    @ColumnInfo(name = "other_info")
    val otherInfo: String? = null,
    @ColumnInfo(name = "credit_limit_cents")
    val creditLimitCents: Long = 0,
    @ColumnInfo(name = "billing_date")
    val billingDate: Int = 0,
    @ColumnInfo(name = "repay_date")
    val repayDate: Int = 0,
    @ColumnInfo(name = "repay_day_type")
    val repayDayType: Int = 0,
    @ColumnInfo(name = "is_include")
    val isInclude: Int = 1,
    @ColumnInfo(name = "icon")
    val icon: String? = null,
    @ColumnInfo(name = "icon_res")
    val iconRes: Int = 0,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Long = 0,
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Int = 0,
    @ColumnInfo(name = "delete_state")
    val deleteState: Int = 0,
    @ColumnInfo(name = "recent_use_at_ms")
    val recentUseAtMs: Long = 0,
    @ColumnInfo(name = "can_delete")
    val canDelete: Int = 1,
    @ColumnInfo(name = "notify_type")
    val notifyType: Int = 0,
    @ColumnInfo(name = "repay_mark")
    val repayMark: Int = 0,
    @ColumnInfo(name = "is_not_ranking")
    val isNotRanking: Int = 0,
    @ColumnInfo(name = "share_id")
    val shareId: Long = 0,
    @ColumnInfo(name = "books")
    val books: String? = null,
    @ColumnInfo(name = "expire_date_ms")
    val expireDateMs: Long = 0,
    @ColumnInfo(name = "expire_show_only")
    val expireShowOnly: Int = 0,
    @ColumnInfo(name = "max_limit_cents")
    val maxLimitCents: Long = 0,
    @ColumnInfo(name = "show_credit_fee_mark")
    val showCreditFeeMark: Int = 0,
)

@Serializable
@Entity(
    tableName = "category_big",
    indices = [Index(value = ["book_id", "detail_type", "is_deleted"], name = "idx_category_big_book")],
)
data class CategoryBigEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "book_id")
    val bookId: Long,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "icon")
    val icon: String? = null,
    @ColumnInfo(name = "tint")
    val tint: Int = 0,
    @ColumnInfo(name = "detail_type")
    val detailType: Int,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Long = 0,
    @ColumnInfo(name = "is_system")
    val isSystem: Int = 0,
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Int = 0,
)

@Serializable
@Entity(
    tableName = "category_small",
    indices = [Index(value = ["book_id", "big_type_id", "is_deleted"], name = "idx_category_small_book")],
)
data class CategorySmallEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "book_id")
    val bookId: Long,
    @ColumnInfo(name = "big_type_id")
    val bigTypeId: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "icon")
    val icon: String? = null,
    @ColumnInfo(name = "tint")
    val tint: Int = 0,
    @ColumnInfo(name = "detail_type")
    val detailType: Int,
    @ColumnInfo(name = "use_count")
    val useCount: Long = 0,
    @ColumnInfo(name = "commonly_order")
    val commonlyOrder: Long = 0,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Long = 0,
    @ColumnInfo(name = "is_system")
    val isSystem: Int = 0,
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Int = 0,
)

@Serializable
@Entity(tableName = "tag_group")
data class TagGroupEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "book_id")
    val bookId: Long,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Long = 0,
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Int = 0,
)

@Serializable
@Entity(
    tableName = "tag",
    indices = [Index(value = ["book_id", "is_deleted"], name = "idx_tag_book")],
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "book_id")
    val bookId: Long,
    @ColumnInfo(name = "group_id")
    val groupId: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "color")
    val color: Int = 0,
    @ColumnInfo(name = "is_mark")
    val isMark: Int = 0,
    @ColumnInfo(name = "mark_order")
    val markOrder: Long = 0,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Long = 0,
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Int = 0,
)

@Serializable
@Entity(tableName = "shop_group")
data class ShopGroupEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "book_id")
    val bookId: Long,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Long = 0,
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Int = 0,
)

@Serializable
@Entity(
    tableName = "shop",
    indices = [Index(value = ["book_id", "is_deleted"], name = "idx_shop_book")],
)
data class ShopEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "book_id")
    val bookId: Long,
    @ColumnInfo(name = "group_id")
    val groupId: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "icon")
    val icon: String? = null,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Long = 0,
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Int = 0,
)

@Serializable
@Entity(
    tableName = "member",
    indices = [Index(value = ["book_id", "is_deleted"], name = "idx_member_book")],
)
data class MemberEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "book_id")
    val bookId: Long,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "icon")
    val icon: String? = null,
    @ColumnInfo(name = "is_default")
    val isDefault: Int = 0,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Long = 0,
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Int = 0,
)

@Serializable
@Entity(tableName = "detail_link")
data class DetailLinkEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "name")
    val name: String? = null,
)

@Serializable
@Entity(tableName = "location")
data class LocationEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "latitude")
    val latitude: Double = 0.0,
    @ColumnInfo(name = "longitude")
    val longitude: Double = 0.0,
    @ColumnInfo(name = "address")
    val address: String? = null,
    @ColumnInfo(name = "address_detail")
    val addressDetail: String? = null,
)

@Serializable
@Entity(
    tableName = "detail",
    indices = [
        Index(value = ["book_id", "time_ms", "is_deleted"], name = "idx_detail_book_time"),
        Index(value = ["account_id", "is_deleted"], name = "idx_detail_account1"),
        Index(value = ["account2_id", "is_deleted"], name = "idx_detail_account2"),
        Index(value = ["small_type_id"], name = "idx_detail_small"),
        Index(value = ["big_type_id"], name = "idx_detail_big"),
        Index(value = ["shop_id"], name = "idx_detail_shop"),
        Index(value = ["cycle_id", "source", "detail_type"], name = "idx_detail_cycle"),
        Index(value = ["book_id", "detail_type", "time_ms", "is_deleted"], name = "idx_detail_type_time"),
    ],
)
data class DetailEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "book_id")
    val bookId: Long,
    @ColumnInfo(name = "time_ms")
    val timeMs: Long,
    @ColumnInfo(name = "detail_type")
    val detailType: Int,
    @ColumnInfo(name = "source")
    val source: Int = 0,
    @ColumnInfo(name = "amount_cents")
    val amountCents: Long,
    @ColumnInfo(name = "base_currency_id")
    val baseCurrencyId: Int = 0,
    @ColumnInfo(name = "currency_id")
    val currencyId: Int = 0,
    @ColumnInfo(name = "currency_amount_cents")
    val currencyAmountCents: Long = 0,
    @ColumnInfo(name = "account_amount_cents")
    val accountAmountCents: Long = 0,
    @ColumnInfo(name = "account_amount2_cents")
    val accountAmount2Cents: Long = 0,
    @ColumnInfo(name = "base_currency_amount_cents")
    val baseCurrencyAmountCents: Long = 0,
    @ColumnInfo(name = "currency_rate")
    val currencyRate: Double = 0.0,
    @ColumnInfo(name = "is_reimbursement")
    val isReimbursement: Int = 0,
    @ColumnInfo(name = "bx")
    val bx: Int = 0,
    @ColumnInfo(name = "remark")
    val remark: String? = null,
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Int = 0,
    @ColumnInfo(name = "amount_display")
    val amountDisplay: String? = null,
    @ColumnInfo(name = "amount_raw_display")
    val amountRawDisplay: String? = null,
    @ColumnInfo(name = "big_type_id")
    val bigTypeId: Long = 0,
    @ColumnInfo(name = "big_type_name")
    val bigTypeName: String? = null,
    @ColumnInfo(name = "small_type_id")
    val smallTypeId: Long = 0,
    @ColumnInfo(name = "small_type_name")
    val smallTypeName: String? = null,
    @ColumnInfo(name = "tag_id")
    val tagId: Long = 0,
    @ColumnInfo(name = "tag_name")
    val tagName: String? = null,
    @ColumnInfo(name = "tag_ids")
    val tagIds: String? = null,
    @ColumnInfo(name = "shop_id")
    val shopId: Long = 0,
    @ColumnInfo(name = "shop_name")
    val shopName: String? = null,
    @ColumnInfo(name = "account_id")
    val accountId: Long = 0,
    @ColumnInfo(name = "account2_id")
    val account2Id: Long = 0,
    @ColumnInfo(name = "cycle_id")
    val cycleId: Long = 0,
    @ColumnInfo(name = "installment")
    val installment: Int = 0,
    @ColumnInfo(name = "refund_amount_cents")
    val refundAmountCents: Long = 0,
    @ColumnInfo(name = "refund_currency_amount_cents")
    val refundCurrencyAmountCents: Long = 0,
    @ColumnInfo(name = "refund_account_id")
    val refundAccountId: Long = 0,
    @ColumnInfo(name = "img")
    val img: String? = null,
    @ColumnInfo(name = "is_pre")
    val isPre: Int = 0,
    @ColumnInfo(name = "is_not_include")
    val isNotInclude: Int = 0,
    @ColumnInfo(name = "preferential_amount_cents")
    val preferentialAmountCents: Long = 0,
    @ColumnInfo(name = "out_include_handling_fee")
    val outIncludeHandlingFee: Int = 1,
    @ColumnInfo(name = "bx_amount_cents")
    val bxAmountCents: Long = 0,
    @ColumnInfo(name = "bx_currency_amount_cents")
    val bxCurrencyAmountCents: Long = 0,
    @ColumnInfo(name = "borrow_date_ms")
    val borrowDateMs: Long = 0,
    @ColumnInfo(name = "last_update_time_ms")
    val lastUpdateTimeMs: Long = 0,
    @ColumnInfo(name = "member_amount")
    val memberAmount: String? = null,
    @ColumnInfo(name = "link_id")
    val linkId: Long = 0,
    @ColumnInfo(name = "location_id")
    val locationId: Long = 0,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long = 0,
)

@Serializable
@Entity(tableName = "budget_group")
data class BudgetGroupEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "book_id")
    val bookId: Long,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Long = 0,
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Int = 0,
)

@Serializable
@Entity(
    tableName = "budget_item",
    indices = [Index(value = ["book_id", "detail_type"], name = "idx_budget_item_book")],
)
data class BudgetItemEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "book_id")
    val bookId: Long,
    @ColumnInfo(name = "group_id")
    val groupId: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "icon")
    val icon: String? = null,
    @ColumnInfo(name = "amount_cents")
    val amountCents: Long = 0,
    @ColumnInfo(name = "detail_type")
    val detailType: Int = 0,
    @ColumnInfo(name = "type")
    val type: Int = 0,
    @ColumnInfo(name = "is_repeat")
    val isRepeat: Int = 1,
    @ColumnInfo(name = "start_date_ms")
    val startDateMs: Long = 0,
    @ColumnInfo(name = "end_date_ms")
    val endDateMs: Long = 0,
    @ColumnInfo(name = "is_carry_over")
    val isCarryOver: Int = 0,
    @ColumnInfo(name = "next_carry_over_time_ms")
    val nextCarryOverTimeMs: Long = 0,
    @ColumnInfo(name = "carry_over_amount_cents")
    val carryOverAmountCents: Long = 0,
    @ColumnInfo(name = "transfer_amount_cents")
    val transferAmountCents: Long = 0,
    @ColumnInfo(name = "transfer_valid_time_ms")
    val transferValidTimeMs: Long = 0,
    @ColumnInfo(name = "is_default")
    val isDefault: Int = 0,
    @ColumnInfo(name = "show_home")
    val showHome: Int = 1,
    @ColumnInfo(name = "is_hide")
    val isHide: Int = 0,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Long = 0,
    @ColumnInfo(name = "filters_raw")
    val filtersRaw: String? = null,
)

@Serializable
@Entity(
    tableName = "budget_item_filter",
    foreignKeys = [
        ForeignKey(
            entity = BudgetItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["budget_item_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["budget_item_id"], name = "idx_budget_filter_item")],
)
data class BudgetItemFilterEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "budget_item_id")
    val budgetItemId: Long,
    @ColumnInfo(name = "kind")
    val kind: String,
    @ColumnInfo(name = "ref_id")
    val refId: Long,
)

@Serializable
@Entity(tableName = "import_log")
data class ImportLogEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "file_name")
    val fileName: String? = null,
    @ColumnInfo(name = "source_version")
    val sourceVersion: String? = null,
    @ColumnInfo(name = "imported_at_ms")
    val importedAtMs: Long = 0,
    @ColumnInfo(name = "stats_json")
    val statsJson: String = "{}",
)

@Serializable
@Entity(
    tableName = "import_residual",
    indices = [Index(value = ["entity_name"], name = "idx_residual_entity")],
)
data class ImportResidualEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "entity_name")
    val entityName: String,
    @ColumnInfo(name = "record_id")
    val recordId: Long = 0,
    @ColumnInfo(name = "payload_json")
    val payloadJson: String,
    @ColumnInfo(name = "imported_at_ms")
    val importedAtMs: Long = 0,
)

@Serializable
@Entity(
    tableName = "cycle_plan",
    indices = [Index(value = ["book_id", "is_deleted"], name = "idx_cycle_plan_book")],
)
data class CyclePlanEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "book_id")
    val bookId: Long,
    @ColumnInfo(name = "cycle_type")
    val cycleType: Int = 0,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "detail_type")
    val detailType: Int = 0,
    @ColumnInfo(name = "is_not_include")
    val isNotInclude: Int = 0,
    @ColumnInfo(name = "amount_cents")
    val amountCents: Long = 0,
    @ColumnInfo(name = "currency_id")
    val currencyId: Int = 0,
    @ColumnInfo(name = "big_type_id")
    val bigTypeId: Long = 0,
    @ColumnInfo(name = "big_type_name")
    val bigTypeName: String? = null,
    @ColumnInfo(name = "small_type_id")
    val smallTypeId: Long = 0,
    @ColumnInfo(name = "small_type_name")
    val smallTypeName: String? = null,
    @ColumnInfo(name = "account_id")
    val accountId: Long = 0,
    @ColumnInfo(name = "account2_id")
    val account2Id: Long = 0,
    @ColumnInfo(name = "tag_id")
    val tagId: Long = 0,
    @ColumnInfo(name = "tag_name")
    val tagName: String? = null,
    @ColumnInfo(name = "tag_ids")
    val tagIds: String? = null,
    @ColumnInfo(name = "shop_id")
    val shopId: Long = 0,
    @ColumnInfo(name = "shop_name")
    val shopName: String? = null,
    @ColumnInfo(name = "remark")
    val remark: String? = null,
    @ColumnInfo(name = "frequency_type")
    val frequencyType: Int = 2,
    @ColumnInfo(name = "custom_interval_days")
    val customIntervalDays: Int = 1,
    @ColumnInfo(name = "start_time_ms")
    val startTimeMs: Long = 0,
    @ColumnInfo(name = "next_run_time_ms")
    val nextRunTimeMs: Long = 0,
    @ColumnInfo(name = "end_mode")
    val endMode: Int = 0,
    @ColumnInfo(name = "end_time_ms")
    val endTimeMs: Long = 0,
    @ColumnInfo(name = "total_count")
    val totalCount: Int = 0,
    @ColumnInfo(name = "executed_count")
    val executedCount: Int = 0,
    @ColumnInfo(name = "handling_fee_cents")
    val handlingFeeCents: Long = 0,
    @ColumnInfo(name = "handling_fee_mode")
    val handlingFeeMode: Int = 0,
    @ColumnInfo(name = "fee_in_credit_limit")
    val feeInCreditLimit: Int = 1,
    @ColumnInfo(name = "include_remaining_in_account")
    val includeRemainingInAccount: Int = 1,
    @ColumnInfo(name = "remainder_mode")
    val remainderMode: Int = 0,
    @ColumnInfo(name = "is_paused")
    val isPaused: Int = 0,
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Int = 0,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long = 0,
    @ColumnInfo(name = "updated_at_ms")
    val updatedAtMs: Long = 0,
    @ColumnInfo(name = "is_reimbursement")
    val isReimbursement: Int = 0,
    @ColumnInfo(name = "bx")
    val bx: Int = 0,
    @ColumnInfo(name = "is_pre")
    val isPre: Int = 0,
    @ColumnInfo(name = "interest_cents")
    val interestCents: Long = 0,
    @ColumnInfo(name = "preferential_cents")
    val preferentialCents: Long = 0,
    @ColumnInfo(name = "member_amount")
    val memberAmount: String? = null,
    @ColumnInfo(name = "override_account_amount_cents")
    val overrideAccountAmountCents: Long = 0,
    @ColumnInfo(name = "override_account2_amount_cents")
    val overrideAccount2AmountCents: Long = 0,
    @ColumnInfo(name = "out_include_handling_fee")
    val outIncludeHandlingFee: Int = 1,
    @ColumnInfo(name = "custom_schedule_json")
    val customScheduleJson: String? = null,
)

@Serializable
@Entity(
    tableName = "template",
    indices = [Index(value = ["book_id", "sort_order"], name = "idx_template_book")],
)
data class TemplateEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "book_id")
    val bookId: Long,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "detail_type")
    val detailType: Int = 0,
    @ColumnInfo(name = "amount_cents")
    val amountCents: Long = 0,
    @ColumnInfo(name = "currency_id")
    val currencyId: Int = 0,
    @ColumnInfo(name = "big_type_id")
    val bigTypeId: Long = 0,
    @ColumnInfo(name = "big_type_name")
    val bigTypeName: String? = null,
    @ColumnInfo(name = "small_type_id")
    val smallTypeId: Long = 0,
    @ColumnInfo(name = "small_type_name")
    val smallTypeName: String? = null,
    @ColumnInfo(name = "account_id")
    val accountId: Long = 0,
    @ColumnInfo(name = "account2_id")
    val account2Id: Long = 0,
    @ColumnInfo(name = "tag_id")
    val tagId: Long = 0,
    @ColumnInfo(name = "tag_name")
    val tagName: String? = null,
    @ColumnInfo(name = "tag_ids")
    val tagIds: String? = null,
    @ColumnInfo(name = "shop_id")
    val shopId: Long = 0,
    @ColumnInfo(name = "shop_name")
    val shopName: String? = null,
    @ColumnInfo(name = "member_id")
    val memberId: Long = 0,
    @ColumnInfo(name = "remark")
    val remark: String? = null,
    @ColumnInfo(name = "preferential_cents")
    val preferentialCents: Long = 0,
    @ColumnInfo(name = "is_pre")
    val isPre: Int = 0,
    @ColumnInfo(name = "bx")
    val bx: Int = 0,
    @ColumnInfo(name = "is_reimbursement")
    val isReimbursement: Int = 0,
    @ColumnInfo(name = "is_not_include")
    val isNotInclude: Int = 0,
    @ColumnInfo(name = "is_auto_save")
    val isAutoSave: Int = 0,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Long = 0,
    @ColumnInfo(name = "created_at_ms")
    val createdAtMs: Long = 0,
    @ColumnInfo(name = "handling_fee_cents")
    val handlingFeeCents: Long = 0,
    @ColumnInfo(name = "out_include_handling_fee")
    val outIncludeHandlingFee: Int = 1,
    @ColumnInfo(name = "interest_cents")
    val interestCents: Long = 0,
)
