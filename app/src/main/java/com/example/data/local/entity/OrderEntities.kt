package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.OrderStatus
import com.example.domain.model.PaymentEntryType
import com.example.domain.model.PaymentMethod
import com.example.domain.model.ReservationStatus
import com.example.domain.model.SourceReferenceType

@Entity(
  tableName = "orders",
  foreignKeys =
    [
      ForeignKey(
        entity = CustomerEntity::class,
        parentColumns = ["id"],
        childColumns = ["customer_id"],
        onDelete = ForeignKey.RESTRICT,
      )
    ],
  indices =
    [
      Index(value = ["order_number"], unique = true),
      Index(value = ["customer_id"]),
      Index(value = ["status"]),
      Index(value = ["delivery_date"]),
    ],
)
data class OrderEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "order_number") val orderNumber: String,
  @ColumnInfo(name = "customer_id") val customerId: Long? = null,
  @ColumnInfo(name = "customer_name_snapshot") val customerNameSnapshot: String,
  @ColumnInfo(name = "customer_phone_snapshot") val customerPhoneSnapshot: String? = null,
  @ColumnInfo(name = "order_date") val orderDate: Long,
  @ColumnInfo(name = "delivery_date") val deliveryDate: Long? = null,
  @ColumnInfo(name = "status") val status: OrderStatus,
  @ColumnInfo(name = "subtotal_sen") val subtotalSen: Long,
  @ColumnInfo(name = "discount_sen") val discountSen: Long = 0L,
  @ColumnInfo(name = "delivery_fee_sen") val deliveryFeeSen: Long = 0L,
  @ColumnInfo(name = "total_amount_sen") val totalAmountSen: Long,
  @ColumnInfo(name = "notes") val notes: String? = null,
  @ColumnInfo(name = "fulfilled_at") val fulfilledAt: Long? = null,
  @ColumnInfo(name = "created_at") val createdAt: Long,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
  tableName = "order_items",
  foreignKeys =
    [
      ForeignKey(
        entity = OrderEntity::class,
        parentColumns = ["id"],
        childColumns = ["order_id"],
        onDelete = ForeignKey.RESTRICT,
      ),
      ForeignKey(
        entity = ProductVariantEntity::class,
        parentColumns = ["id"],
        childColumns = ["product_variant_id"],
        onDelete = ForeignKey.RESTRICT,
      ),
    ],
  indices = [Index(value = ["order_id"]), Index(value = ["product_variant_id"])],
)
data class OrderItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "order_id") val orderId: Long,
  @ColumnInfo(name = "product_variant_id") val productVariantId: Long? = null,
  @ColumnInfo(name = "product_name_snapshot") val productNameSnapshot: String,
  @ColumnInfo(name = "variant_name_snapshot") val variantNameSnapshot: String,
  @ColumnInfo(name = "unit_price_sen") val unitPriceSen: Long,
  @ColumnInfo(name = "quantity") val quantity: Int,
  @ColumnInfo(name = "discount_sen") val discountSen: Long = 0L,
  @ColumnInfo(name = "subtotal_sen") val subtotalSen: Long,
  @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
  tableName = "payments",
  foreignKeys =
    [
      ForeignKey(
        entity = OrderEntity::class,
        parentColumns = ["id"],
        childColumns = ["order_id"],
        onDelete = ForeignKey.RESTRICT,
      )
    ],
  indices =
    [
      Index(value = ["order_id"]),
      Index(value = ["transaction_ref"], unique = true),
      Index(value = ["paid_at"]),
    ],
)
data class PaymentEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "order_id") val orderId: Long,
  @ColumnInfo(name = "transaction_ref") val transactionRef: String,
  @ColumnInfo(name = "entry_type") val entryType: PaymentEntryType,
  @ColumnInfo(name = "amount_sen") val amountSen: Long,
  @ColumnInfo(name = "payment_method") val paymentMethod: PaymentMethod,
  @ColumnInfo(name = "paid_at") val paidAt: Long,
  @ColumnInfo(name = "reference_no") val referenceNo: String? = null,
  @ColumnInfo(name = "notes") val notes: String? = null,
  @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
  tableName = "stock_reservations",
  foreignKeys =
    [
      ForeignKey(
        entity = OrderItemEntity::class,
        parentColumns = ["id"],
        childColumns = ["order_item_id"],
        onDelete = ForeignKey.RESTRICT,
      ),
      ForeignKey(
        entity = ProductVariantEntity::class,
        parentColumns = ["id"],
        childColumns = ["product_variant_id"],
        onDelete = ForeignKey.RESTRICT,
      ),
    ],
  indices =
    [
      Index(value = ["reservation_ref"], unique = true),
      Index(value = ["order_item_id"]),
      Index(value = ["product_variant_id"]),
      Index(value = ["status"]),
    ],
)
data class StockReservationEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "reservation_ref") val reservationRef: String,
  @ColumnInfo(name = "order_item_id") val orderItemId: Long,
  @ColumnInfo(name = "product_variant_id") val productVariantId: Long,
  @ColumnInfo(name = "reserved_units") val reservedUnits: Int,
  @ColumnInfo(name = "status") val status: ReservationStatus,
  @ColumnInfo(name = "source_type") val sourceType: SourceReferenceType,
  @ColumnInfo(name = "source_id") val sourceId: Long? = null,
  @ColumnInfo(name = "reserved_at") val reservedAt: Long,
  @ColumnInfo(name = "released_at") val releasedAt: Long? = null,
  @ColumnInfo(name = "fulfilled_at") val fulfilledAt: Long? = null,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
