package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.FinishedMovementType
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.RawMovementType
import com.example.domain.model.SourceReferenceType
import com.example.domain.model.UnitDimension
import com.example.domain.model.WastageTargetType

@Entity(
  tableName = "raw_materials",
  foreignKeys =
    [
      ForeignKey(
        entity = SupplierEntity::class,
        parentColumns = ["id"],
        childColumns = ["default_supplier_id"],
        onDelete = ForeignKey.RESTRICT,
      )
    ],
  indices =
    [
      Index(value = ["name"]),
      Index(value = ["default_supplier_id"]),
      Index(value = ["is_active"]),
    ],
)
data class RawMaterialEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "name") val name: String,
  @ColumnInfo(name = "category") val category: String? = null,
  @ColumnInfo(name = "dimension") val dimension: UnitDimension,
  @ColumnInfo(name = "display_unit") val displayUnit: MeasurementUnit,
  @ColumnInfo(name = "reorder_threshold_base") val reorderThresholdBase: Long,
  @ColumnInfo(name = "reference_cost_sen") val referenceCostSen: Long,
  @ColumnInfo(name = "reference_qty_base") val referenceQtyBase: Long,
  @ColumnInfo(name = "default_supplier_id") val defaultSupplierId: Long? = null,
  @ColumnInfo(name = "is_active") val isActive: Boolean = true,
  @ColumnInfo(name = "created_at") val createdAt: Long,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
  tableName = "stock_movements",
  foreignKeys =
    [
      ForeignKey(
        entity = RawMaterialEntity::class,
        parentColumns = ["id"],
        childColumns = ["raw_material_id"],
        onDelete = ForeignKey.RESTRICT,
      )
    ],
  indices =
    [
      Index(value = ["raw_material_id"]),
      Index(value = ["transaction_ref"], unique = true),
      Index(value = ["created_at"]),
    ],
)
data class StockMovementEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "raw_material_id") val rawMaterialId: Long,
  @ColumnInfo(name = "transaction_ref") val transactionRef: String,
  @ColumnInfo(name = "movement_type") val movementType: RawMovementType,
  @ColumnInfo(name = "quantity_delta_base") val quantityDeltaBase: Long,
  @ColumnInfo(name = "input_quantity_display") val inputQuantityDisplay: String,
  @ColumnInfo(name = "input_unit") val inputUnit: MeasurementUnit,
  @ColumnInfo(name = "total_cost_sen") val totalCostSen: Long = 0L,
  @ColumnInfo(name = "source_type") val sourceType: SourceReferenceType,
  @ColumnInfo(name = "source_id") val sourceId: Long? = null,
  @ColumnInfo(name = "notes") val notes: String? = null,
  @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
  tableName = "finished_goods_movements",
  foreignKeys =
    [
      ForeignKey(
        entity = ProductVariantEntity::class,
        parentColumns = ["id"],
        childColumns = ["product_variant_id"],
        onDelete = ForeignKey.RESTRICT,
      ),
      ForeignKey(
        entity = ProductionBatchEntity::class,
        parentColumns = ["id"],
        childColumns = ["production_batch_id"],
        onDelete = ForeignKey.RESTRICT,
      ),
      ForeignKey(
        entity = OrderEntity::class,
        parentColumns = ["id"],
        childColumns = ["order_id"],
        onDelete = ForeignKey.RESTRICT,
      ),
    ],
  indices =
    [
      Index(value = ["product_variant_id"]),
      Index(value = ["transaction_ref"], unique = true),
      Index(value = ["production_batch_id"]),
      Index(value = ["order_id"]),
      Index(value = ["created_at"]),
    ],
)
data class FinishedGoodsMovementEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "product_variant_id") val productVariantId: Long,
  @ColumnInfo(name = "transaction_ref") val transactionRef: String,
  @ColumnInfo(name = "movement_type") val movementType: FinishedMovementType,
  @ColumnInfo(name = "quantity_delta") val quantityDelta: Int,
  @ColumnInfo(name = "source_type") val sourceType: SourceReferenceType,
  @ColumnInfo(name = "source_id") val sourceId: Long? = null,
  @ColumnInfo(name = "production_batch_id") val productionBatchId: Long? = null,
  @ColumnInfo(name = "order_id") val orderId: Long? = null,
  @ColumnInfo(name = "notes") val notes: String? = null,
  @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
  tableName = "wastage_records",
  foreignKeys =
    [
      ForeignKey(
        entity = RawMaterialEntity::class,
        parentColumns = ["id"],
        childColumns = ["raw_material_id"],
        onDelete = ForeignKey.RESTRICT,
      ),
      ForeignKey(
        entity = ProductVariantEntity::class,
        parentColumns = ["id"],
        childColumns = ["product_variant_id"],
        onDelete = ForeignKey.RESTRICT,
      ),
      ForeignKey(
        entity = ProductionBatchEntity::class,
        parentColumns = ["id"],
        childColumns = ["production_batch_id"],
        onDelete = ForeignKey.RESTRICT,
      ),
    ],
  indices =
    [
      Index(value = ["transaction_ref"], unique = true),
      Index(value = ["raw_material_id"]),
      Index(value = ["product_variant_id"]),
      Index(value = ["production_batch_id"]),
      Index(value = ["recorded_at"]),
    ],
)
data class WastageRecordEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "transaction_ref") val transactionRef: String,
  @ColumnInfo(name = "target_type") val targetType: WastageTargetType,
  @ColumnInfo(name = "raw_material_id") val rawMaterialId: Long? = null,
  @ColumnInfo(name = "product_variant_id") val productVariantId: Long? = null,
  @ColumnInfo(name = "production_batch_id") val productionBatchId: Long? = null,
  @ColumnInfo(name = "quantity_base_or_units") val quantityBaseOrUnits: Long,
  @ColumnInfo(name = "unit_label") val unitLabel: String,
  @ColumnInfo(name = "estimated_loss_sen") val estimatedLossSen: Long,
  @ColumnInfo(name = "reason") val reason: String,
  @ColumnInfo(name = "source_type") val sourceType: SourceReferenceType,
  @ColumnInfo(name = "source_id") val sourceId: Long? = null,
  @ColumnInfo(name = "recorded_at") val recordedAt: Long,
)
