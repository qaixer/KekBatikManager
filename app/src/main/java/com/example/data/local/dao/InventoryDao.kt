package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.FinishedGoodsMovementEntity
import com.example.data.local.entity.RawMaterialEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.entity.WastageRecordEntity
import com.example.data.local.model.RawMaterialStockSummary
import com.example.data.local.model.VariantStockSummary
import kotlinx.coroutines.flow.Flow

@Dao
interface InventoryDao {
  @Query("SELECT * FROM suppliers WHERE is_active = 1 ORDER BY name ASC")
  fun observeActiveSuppliers(): Flow<List<SupplierEntity>>

  @Query("SELECT COUNT(*) FROM suppliers WHERE is_active = 1")
  fun observeActiveSupplierCount(): Flow<Int>

  @Query("SELECT * FROM suppliers WHERE id = :supplierId")
  suspend fun getSupplierById(supplierId: Long): SupplierEntity?

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertSupplier(supplier: SupplierEntity): Long

  @Update
  suspend fun updateSupplier(supplier: SupplierEntity)

  @Query("UPDATE suppliers SET is_active = :isActive, updated_at = :updatedAt WHERE id = :supplierId")
  suspend fun setSupplierActive(supplierId: Long, isActive: Boolean, updatedAt: Long)

  @Query(
    """
    SELECT
      rm.id AS rawMaterialId,
      rm.name AS name,
      rm.dimension AS dimension,
      rm.display_unit AS displayUnit,
      rm.reorder_threshold_base AS reorderThresholdBase,
      COALESCE(SUM(sm.quantity_delta_base), 0) AS onHandBase
    FROM raw_materials rm
    LEFT JOIN stock_movements sm ON sm.raw_material_id = rm.id
    WHERE rm.is_active = 1
    GROUP BY rm.id
    ORDER BY rm.name ASC
    """
  )
  fun observeRawMaterialStockSummaries(): Flow<List<RawMaterialStockSummary>>

  @Query("SELECT * FROM raw_materials WHERE id = :rawMaterialId")
  suspend fun getRawMaterialById(rawMaterialId: Long): RawMaterialEntity?

  @Query("SELECT COALESCE(SUM(quantity_delta_base), 0) FROM stock_movements WHERE raw_material_id = :rawMaterialId")
  suspend fun getRawMaterialOnHandBase(rawMaterialId: Long): Long

  @Query("SELECT * FROM stock_movements WHERE raw_material_id = :rawMaterialId ORDER BY created_at DESC, id DESC")
  fun observeStockMovementsForMaterial(rawMaterialId: Long): Flow<List<StockMovementEntity>>

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertRawMaterial(material: RawMaterialEntity): Long

  @Update
  suspend fun updateRawMaterial(material: RawMaterialEntity)

  @Query("UPDATE raw_materials SET is_active = :isActive, updated_at = :updatedAt WHERE id = :rawMaterialId")
  suspend fun setRawMaterialActive(rawMaterialId: Long, isActive: Boolean, updatedAt: Long)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertStockMovement(movement: StockMovementEntity): Long

  @Query(
    """
    SELECT
      pv.id AS variantId,
      pv.product_id AS productId,
      p.name AS productName,
      pv.variant_name AS variantName,
      pv.selling_price_sen AS sellingPriceSen,
      COALESCE((SELECT SUM(fgm.quantity_delta) FROM finished_goods_movements fgm WHERE fgm.product_variant_id = pv.id), 0) AS physicalUnits,
      COALESCE((SELECT SUM(sr.reserved_units) FROM stock_reservations sr WHERE sr.product_variant_id = pv.id AND sr.status = 'ACTIVE'), 0) AS reservedUnits
    FROM product_variants pv
    INNER JOIN products p ON p.id = pv.product_id
    WHERE pv.is_active = 1 AND p.is_active = 1
    ORDER BY p.name ASC, pv.variant_name ASC
    """
  )
  fun observeVariantStockSummaries(): Flow<List<VariantStockSummary>>

  @Query("SELECT COALESCE(SUM(quantity_delta), 0) FROM finished_goods_movements WHERE product_variant_id = :variantId")
  suspend fun getFinishedGoodsPhysicalUnits(variantId: Long): Int

  @Query("SELECT COALESCE(SUM(reserved_units), 0) FROM stock_reservations WHERE product_variant_id = :variantId AND status = 'ACTIVE'")
  suspend fun getVariantReservedUnits(variantId: Long): Int

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertFinishedGoodsMovement(movement: FinishedGoodsMovementEntity): Long

  @Query("SELECT * FROM finished_goods_movements WHERE product_variant_id = :variantId ORDER BY created_at DESC, id DESC")
  fun observeFinishedGoodsMovements(variantId: Long): Flow<List<FinishedGoodsMovementEntity>>

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertWastageRecord(record: WastageRecordEntity): Long

  @Query("SELECT * FROM wastage_records ORDER BY recorded_at DESC, id DESC")
  fun observeAllWastageRecords(): Flow<List<WastageRecordEntity>>

  @Query("SELECT COALESCE(SUM(estimated_loss_sen), 0) FROM wastage_records")
  fun observeTotalWastageLossSen(): Flow<Long>
}
