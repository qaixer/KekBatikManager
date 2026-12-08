package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.ProductionBatchStatus
import com.example.domain.model.ProductionMethod

@Entity(
  tableName = "recipes",
  foreignKeys =
    [
      ForeignKey(
        entity = ProductVariantEntity::class,
        parentColumns = ["id"],
        childColumns = ["product_variant_id"],
        onDelete = ForeignKey.RESTRICT,
      )
    ],
  indices = [Index(value = ["product_variant_id"]), Index(value = ["is_active"])],
)
data class RecipeEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "product_variant_id") val productVariantId: Long,
  @ColumnInfo(name = "name") val name: String,
  @ColumnInfo(name = "description") val description: String? = null,
  @ColumnInfo(name = "is_active") val isActive: Boolean = true,
  @ColumnInfo(name = "created_at") val createdAt: Long,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
  tableName = "recipe_versions",
  foreignKeys =
    [
      ForeignKey(
        entity = RecipeEntity::class,
        parentColumns = ["id"],
        childColumns = ["recipe_id"],
        onDelete = ForeignKey.RESTRICT,
      )
    ],
  indices =
    [
      Index(value = ["recipe_id"]),
      Index(value = ["recipe_id", "version_number"], unique = true),
    ],
)
data class RecipeVersionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "recipe_id") val recipeId: Long,
  @ColumnInfo(name = "version_number") val versionNumber: Int,
  @ColumnInfo(name = "yield_units") val yieldUnits: Int,
  @ColumnInfo(name = "yield_weight_grams") val yieldWeightGrams: Int? = null,
  @ColumnInfo(name = "instructions") val instructions: String? = null,
  @ColumnInfo(name = "is_current") val isCurrent: Boolean = true,
  @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
  tableName = "recipe_items",
  foreignKeys =
    [
      ForeignKey(
        entity = RecipeVersionEntity::class,
        parentColumns = ["id"],
        childColumns = ["recipe_version_id"],
        onDelete = ForeignKey.RESTRICT,
      ),
      ForeignKey(
        entity = RawMaterialEntity::class,
        parentColumns = ["id"],
        childColumns = ["raw_material_id"],
        onDelete = ForeignKey.RESTRICT,
      ),
    ],
  indices = [Index(value = ["recipe_version_id"]), Index(value = ["raw_material_id"])],
)
data class RecipeItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "recipe_version_id") val recipeVersionId: Long,
  @ColumnInfo(name = "raw_material_id") val rawMaterialId: Long,
  @ColumnInfo(name = "quantity_required_base") val quantityRequiredBase: Long,
  @ColumnInfo(name = "display_unit") val displayUnit: MeasurementUnit,
  @ColumnInfo(name = "notes") val notes: String? = null,
)

@Entity(
  tableName = "production_batches",
  foreignKeys =
    [
      ForeignKey(
        entity = ProductVariantEntity::class,
        parentColumns = ["id"],
        childColumns = ["product_variant_id"],
        onDelete = ForeignKey.RESTRICT,
      ),
      ForeignKey(
        entity = RecipeVersionEntity::class,
        parentColumns = ["id"],
        childColumns = ["recipe_version_id"],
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
      Index(value = ["batch_code"], unique = true),
      Index(value = ["transaction_ref"], unique = true),
      Index(value = ["product_variant_id"]),
      Index(value = ["recipe_version_id"]),
      Index(value = ["order_id"]),
      Index(value = ["status"]),
    ],
)
data class ProductionBatchEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "batch_code") val batchCode: String,
  @ColumnInfo(name = "transaction_ref") val transactionRef: String,
  @ColumnInfo(name = "product_variant_id") val productVariantId: Long,
  @ColumnInfo(name = "recipe_version_id") val recipeVersionId: Long? = null,
  @ColumnInfo(name = "order_id") val orderId: Long? = null,
  @ColumnInfo(name = "production_method") val productionMethod: ProductionMethod,
  @ColumnInfo(name = "product_name_snapshot") val productNameSnapshot: String,
  @ColumnInfo(name = "variant_name_snapshot") val variantNameSnapshot: String,
  @ColumnInfo(name = "recipe_name_snapshot") val recipeNameSnapshot: String? = null,
  @ColumnInfo(name = "recipe_version_number_snapshot") val recipeVersionNumberSnapshot: Int? = null,
  @ColumnInfo(name = "planned_units") val plannedUnits: Int,
  @ColumnInfo(name = "actual_units_produced") val actualUnitsProduced: Int = 0,
  @ColumnInfo(name = "total_production_cost_sen") val totalProductionCostSen: Long = 0L,
  @ColumnInfo(name = "status") val status: ProductionBatchStatus,
  @ColumnInfo(name = "started_at") val startedAt: Long? = null,
  @ColumnInfo(name = "completed_at") val completedAt: Long? = null,
  @ColumnInfo(name = "notes") val notes: String? = null,
  @ColumnInfo(name = "created_at") val createdAt: Long,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
  tableName = "production_material_usage",
  foreignKeys =
    [
      ForeignKey(
        entity = ProductionBatchEntity::class,
        parentColumns = ["id"],
        childColumns = ["production_batch_id"],
        onDelete = ForeignKey.RESTRICT,
      ),
      ForeignKey(
        entity = RawMaterialEntity::class,
        parentColumns = ["id"],
        childColumns = ["raw_material_id"],
        onDelete = ForeignKey.RESTRICT,
      ),
    ],
  indices =
    [
      Index(value = ["production_batch_id"]),
      Index(value = ["raw_material_id"]),
      Index(value = ["production_batch_id", "raw_material_id"], unique = true),
    ],
)
data class ProductionMaterialUsageEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "production_batch_id") val productionBatchId: Long,
  @ColumnInfo(name = "raw_material_id") val rawMaterialId: Long,
  @ColumnInfo(name = "material_name_snapshot") val materialNameSnapshot: String,
  @ColumnInfo(name = "planned_quantity_base") val plannedQuantityBase: Long,
  @ColumnInfo(name = "actual_quantity_used_base") val actualQuantityUsedBase: Long = 0L,
  @ColumnInfo(name = "unit_snapshot") val unitSnapshot: MeasurementUnit,
  @ColumnInfo(name = "cost_basis_sen") val costBasisSen: Long,
  @ColumnInfo(name = "cost_basis_qty_base") val costBasisQtyBase: Long,
  @ColumnInfo(name = "total_cost_sen") val totalCostSen: Long = 0L,
  @ColumnInfo(name = "recorded_at") val recordedAt: Long,
)
