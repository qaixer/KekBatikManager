package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.ProductionBatchEntity
import com.example.data.local.entity.ProductionMaterialUsageEntity
import com.example.data.local.model.ProductionBatchWithUsage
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

  @Query("SELECT * FROM production_batches WHERE order_id = :orderId ORDER BY created_at DESC")
  fun observeBatchesForOrder(orderId: Long): Flow<List<ProductionBatchEntity>>

  @Query("SELECT * FROM production_batches WHERE order_id = :orderId AND status = :status")
  suspend fun getBatchesForOrderByStatus(orderId: Long, status: ProductionBatchStatus): List<ProductionBatchEntity>

  @Query("SELECT * FROM production_material_usage WHERE production_batch_id = :batchId ORDER BY id ASC")
  suspend fun getMaterialUsagesForBatch(batchId: Long): List<ProductionMaterialUsageEntity>

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertBatch(batch: ProductionBatchEntity): Long

  @Update
  suspend fun updateBatch(batch: ProductionBatchEntity)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertMaterialUsages(usages: List<ProductionMaterialUsageEntity>): List<Long>

  @Update
  suspend fun updateMaterialUsage(usage: ProductionMaterialUsageEntity)
}
