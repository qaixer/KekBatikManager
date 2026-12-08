package com.example.data.local.model

import androidx.room.Embedded
import androidx.room.Relation
import com.example.data.local.entity.FinishedGoodsMovementEntity
import com.example.data.local.entity.OrderEntity
import com.example.data.local.entity.OrderItemEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductImageEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.ProductionBatchEntity
import com.example.data.local.entity.ProductionMaterialUsageEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RecipeItemEntity
import com.example.data.local.entity.RecipeVersionEntity
import com.example.domain.model.ComputedPaymentStatus
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.OrderStatus
import com.example.domain.model.RawMovementType
import com.example.domain.model.SourceReferenceType
import com.example.domain.model.UnitDimension

data class ProductWithVariantsAndImages(
  @Embedded val product: ProductEntity,
  @Relation(parentColumn = "id", entityColumn = "product_id")
  val variants: List<ProductVariantEntity>,
  @Relation(parentColumn = "id", entityColumn = "product_id")
  val images: List<ProductImageEntity>,
)

data class OrderWithItemsAndPayments(
  @Embedded val order: OrderEntity,
  @Relation(parentColumn = "id", entityColumn = "order_id")
  val items: List<OrderItemEntity>,
  @Relation(parentColumn = "id", entityColumn = "order_id")
  val payments: List<PaymentEntity>,
)

data class RecipeVersionWithItems(
  @Embedded val version: RecipeVersionEntity,
  @Relation(parentColumn = "id", entityColumn = "recipe_version_id")
  val items: List<RecipeItemEntity>,
)

data class RecipeWithVersions(
  @Embedded val recipe: RecipeEntity,
  @Relation(entity = RecipeVersionEntity::class, parentColumn = "id", entityColumn = "recipe_id")
  val versions: List<RecipeVersionWithItems>,
)

data class ProductionBatchWithUsage(
  @Embedded val batch: ProductionBatchEntity,
  @Relation(parentColumn = "id", entityColumn = "production_batch_id")
  val materialUsages: List<ProductionMaterialUsageEntity>,
  @Relation(parentColumn = "id", entityColumn = "production_batch_id")
  val finishedGoodsMovements: List<FinishedGoodsMovementEntity>,
)

data class OrderPaymentSummary(
  val orderId: Long,
  val totalAmountSen: Long,
  val netPaidSen: Long,
) {
  val outstandingSen: Long
    get() = (totalAmountSen - netPaidSen).coerceAtLeast(0L)

  val paymentStatus: ComputedPaymentStatus
    get() =
      when {
        netPaidSen <= 0L -> ComputedPaymentStatus.UNPAID
        netPaidSen < totalAmountSen -> ComputedPaymentStatus.PARTIAL
        netPaidSen == totalAmountSen -> ComputedPaymentStatus.PAID
        else -> ComputedPaymentStatus.OVERPAID
      }
}

data class VariantStockSummary(
  val variantId: Long,
  val productId: Long,
  val productName: String,
  val variantName: String,
  val sellingPriceSen: Long,
  val physicalUnits: Int,
  val reservedUnits: Int,
) {
  val availableUnits: Int
    get() = physicalUnits - reservedUnits
}

data class RawMaterialStockSummary(
  val rawMaterialId: Long,
  val name: String,
  val dimension: UnitDimension,
  val displayUnit: MeasurementUnit,
  val reorderThresholdBase: Long,
  val onHandBase: Long,
) {
  val isLowStock: Boolean
    get() = onHandBase <= reorderThresholdBase
}

data class RawMaterialListProjection(
  val rawMaterialId: Long,
  val name: String,
  val category: String?,
  val dimension: UnitDimension,
  val displayUnit: MeasurementUnit,
  val reorderThresholdBase: Long,
  val referenceCostSen: Long,
  val referenceQtyBase: Long,
  val defaultSupplierId: Long?,
  val defaultSupplierName: String?,
  val isActive: Boolean,
  val createdAt: Long,
  val updatedAt: Long,
  val onHandBase: Long,
  val movementCount: Int,
) {
  val isOutOfStock: Boolean
    get() = onHandBase <= 0L

  val isLowStock: Boolean
    get() = onHandBase <= reorderThresholdBase
}

data class StockMovementWithSupplierProjection(
  val id: Long,
  val rawMaterialId: Long,
  val transactionRef: String,
  val movementType: RawMovementType,
  val quantityDeltaBase: Long,
  val inputQuantityDisplay: String,
  val inputUnit: MeasurementUnit,
  val totalCostSen: Long,
  val sourceType: SourceReferenceType,
  val sourceId: Long?,
  val supplierName: String?,
  val notes: String?,
  val createdAt: Long,
)

data class LowStockMaterialProjection(
  val rawMaterialId: Long,
  val name: String,
  val displayUnit: MeasurementUnit,
  val reorderThresholdBase: Long,
  val onHandBase: Long,
)

data class UpcomingDeliveryProjection(
  val orderId: Long,
  val orderNumber: String,
  val customerName: String,
  val deliveryDate: Long,
  val status: OrderStatus,
  val totalAmountSen: Long,
  val netPaidSen: Long,
) {
  val outstandingSen: Long
    get() = (totalAmountSen - netPaidSen).coerceAtLeast(0L)
}

data class ProductionStatusCounts(
  val plannedCount: Int,
  val inProgressCount: Int,
  val completedCount: Int,
)

data class FinishedGoodsTotalsProjection(
  val physicalUnits: Int,
  val reservedUnits: Int,
) {
  val availableUnits: Int
    get() = physicalUnits - reservedUnits
}

data class OutstandingPaymentsProjection(
  val unpaidOrderCount: Int,
  val totalOutstandingSen: Long,
)

data class CustomerOrderSummaryProjection(
  val orderId: Long,
  val orderNumber: String,
  val orderDate: Long,
  val status: OrderStatus,
  val totalAmountSen: Long,
)

data class SupplierRawMaterialSummary(
  val rawMaterialId: Long,
  val name: String,
  val skuOrCode: String? = null,
  val category: String?,
  val displayUnit: MeasurementUnit,
  val isActive: Boolean,
)

data class RecipeVersionBatchCount(
  val recipeVersionId: Long,
  val batchCount: Int,
)

