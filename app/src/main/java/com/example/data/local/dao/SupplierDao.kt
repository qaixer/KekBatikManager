package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.model.SupplierRawMaterialSummary
import kotlinx.coroutines.flow.Flow

@Dao
interface SupplierDao {
  @Query("SELECT * FROM suppliers WHERE is_active = 1 ORDER BY LOWER(name) ASC, id ASC")
  fun observeActiveSuppliers(): Flow<List<SupplierEntity>>

  @Query("SELECT * FROM suppliers ORDER BY LOWER(name) ASC, id ASC")
  fun observeAllSuppliers(): Flow<List<SupplierEntity>>

  @Query("SELECT * FROM suppliers WHERE id = :supplierId")
  fun observeById(supplierId: Long): Flow<SupplierEntity?>

  @Query("SELECT * FROM suppliers WHERE id = :supplierId")
  suspend fun getById(supplierId: Long): SupplierEntity?

  @Query("SELECT * FROM suppliers ORDER BY id ASC")
  suspend fun getAllSnapshot(): List<SupplierEntity>

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(supplier: SupplierEntity): Long

  @Update
  suspend fun update(supplier: SupplierEntity)

  @Query("UPDATE suppliers SET is_active = :isActive, updated_at = :updatedAt WHERE id = :supplierId")
  suspend fun setActive(supplierId: Long, isActive: Boolean, updatedAt: Long)

  @Query("SELECT COUNT(*) FROM suppliers WHERE is_active = 1")
  fun observeActiveCount(): Flow<Int>

  @Query("SELECT COUNT(*) FROM suppliers WHERE is_active = 0")
  fun observeArchivedCount(): Flow<Int>

  @Query(
    """
    SELECT
      id AS rawMaterialId,
      name AS name,
      NULL AS skuOrCode,
      category AS category,
      display_unit AS displayUnit,
      is_active AS isActive
    FROM raw_materials
    WHERE default_supplier_id = :supplierId
    ORDER BY is_active DESC, LOWER(name) ASC, id ASC
    """
  )
  fun observeLinkedRawMaterials(supplierId: Long): Flow<List<SupplierRawMaterialSummary>>

  @Query("SELECT COUNT(*) FROM raw_materials WHERE default_supplier_id = :supplierId")
  suspend fun getLinkedRawMaterialCount(supplierId: Long): Int
}
