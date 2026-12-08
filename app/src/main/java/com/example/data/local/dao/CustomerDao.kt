package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.CustomerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {
  @Query("SELECT * FROM customers WHERE is_active = 1 ORDER BY name ASC")
  fun observeActiveCustomers(): Flow<List<CustomerEntity>>

  @Query("SELECT * FROM customers ORDER BY name ASC")
  fun observeAllCustomers(): Flow<List<CustomerEntity>>

  @Query("SELECT * FROM customers WHERE id = :customerId")
  suspend fun getById(customerId: Long): CustomerEntity?

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(customer: CustomerEntity): Long

  @Update
  suspend fun update(customer: CustomerEntity)

  @Query("UPDATE customers SET is_active = :isActive, updated_at = :updatedAt WHERE id = :customerId")
  suspend fun setActive(customerId: Long, isActive: Boolean, updatedAt: Long)

  @Query("SELECT COUNT(*) FROM customers WHERE is_active = 1")
  fun observeActiveCount(): Flow<Int>
}
