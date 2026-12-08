package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.ProductionBatchEntity
import com.example.data.local.entity.ProductionMaterialUsageEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.model.ProductionBatchWithUsage
import com.example.data.local.model.RecipeVersionBatchCount
import com.example.domain.model.ProductionBatchStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductionDao {
  @Transaction
  @Query("SELECT * FROM production_batches ORDER BY created_at DESC, id DESC")
  fun observeAllBatchesWithUsage(): Flow<List<ProductionBatchWithUsage>>

  @Transaction
  @Query("SELECT * FROM production_batches WHERE id = :batchId")
  fun observeBatchWithUsage(batchId: Long): Flow<ProductionBatchWithUsage?>

  @Query("SELECT * FROM production_batches WHERE id = :batchId")
  suspend fun getBatchById(batchId: Long): ProductionBatchEntity?

  @Query("SELECT * FROM production_batches WHERE transaction_ref = :transactionRef LIMIT 1")
  suspend fun getBatchByTransactionRef(transactionRef: String): ProductionBatchEntity?

  @Query("SELECT * FROM production_batches WHERE LOWER(TRIM(batch_code)) = LOWER(TRIM(:batchCode)) LIMIT 1")
  suspend fun getBatchByCode(batchCode: String): ProductionBatchEntity?

  @Query("SELECT COUNT(*) FROM production_batches WHERE created_at >= :startEpochMs AND created_at < :endEpochMs")
  suspend fun countBatchesCreatedInRange(startEpochMs: Long, endEpochMs: Long): Int

  @Query("SELECT COUNT(*) FROM production_batches WHERE recipe_version_id = :recipeVersionId")
  suspend fun countBatchesReferencingRecipeVersion(recipeVersionId: Long): Int

  @Query(
    """
    SELECT
      pb.recipe_version_id AS recipeVersionId,
      COUNT(*) AS batchCount
    FROM production_batches pb
    INNER JOIN recipe_versions rv ON rv.id = pb.recipe_version_id
    WHERE rv.recipe_id = :recipeId
      AND pb.recipe_version_id IS NOT NULL
    GROUP BY pb.recipe_version_id
    """
  )
  fun observeBatchCountsForRecipeVersions(recipeId: Long): Flow<List<RecipeVersionBatchCount>>

  @Query("SELECT * FROM production_batches WHERE order_id = :orderId ORDER BY created_at DESC")
  fun observeBatchesForOrder(orderId: Long): Flow<List<ProductionBatchEntity>>

  @Query("SELECT * FROM production_batches WHERE order_id = :orderId AND status = :status")
  suspend fun getBatchesForOrderByStatus(orderId: Long, status: ProductionBatchStatus): List<ProductionBatchEntity>

  @Query("SELECT * FROM production_material_usage WHERE production_batch_id = :batchId ORDER BY id ASC")
  suspend fun getMaterialUsagesForBatch(batchId: Long): List<ProductionMaterialUsageEntity>

  @Query(
    """
    SELECT * FROM stock_movements
    WHERE (source_type = 'PRODUCTION_BATCH' AND source_id = :batchId)
       OR (source_type = 'WASTAGE_RECORD' AND source_id IN (
            SELECT id FROM wastage_records WHERE production_batch_id = :batchId
          ))
    ORDER BY created_at DESC, id DESC
    """
  )
  fun observeBatchRawStockMovements(batchId: Long): Flow<List<StockMovementEntity>>

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertBatch(batch: ProductionBatchEntity): Long

  @Update
  suspend fun updateBatch(batch: ProductionBatchEntity)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertMaterialUsages(usages: List<ProductionMaterialUsageEntity>): List<Long>

  @Update
  suspend fun updateMaterialUsage(usage: ProductionMaterialUsageEntity)
}
