package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.model.CustomerOrderSummaryProjection
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {
  @Query("SELECT * FROM customers WHERE is_active = 1 ORDER BY LOWER(name) ASC, id ASC")
  fun observeActiveCustomers(): Flow<List<CustomerEntity>>

  @Query("SELECT * FROM customers ORDER BY LOWER(name) ASC, id ASC")
  fun observeAllCustomers(): Flow<List<CustomerEntity>>

  @Query("SELECT * FROM customers WHERE id = :customerId")
  fun observeById(customerId: Long): Flow<CustomerEntity?>

  @Query("SELECT * FROM customers WHERE id = :customerId")
  suspend fun getById(customerId: Long): CustomerEntity?

  @Query("SELECT * FROM customers ORDER BY id ASC")
  suspend fun getAllSnapshot(): List<CustomerEntity>

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insert(customer: CustomerEntity): Long

  @Update
  suspend fun update(customer: CustomerEntity)

  @Query("UPDATE customers SET is_active = :isActive, updated_at = :updatedAt WHERE id = :customerId")
  suspend fun setActive(customerId: Long, isActive: Boolean, updatedAt: Long)

  @Query("SELECT COUNT(*) FROM customers WHERE is_active = 1")
  fun observeActiveCount(): Flow<Int>

  @Query("SELECT COUNT(*) FROM customers WHERE is_active = 0")
  fun observeArchivedCount(): Flow<Int>

  @Query(
    """
    SELECT
      id AS orderId,
      order_number AS orderNumber,
      order_date AS orderDate,
      status AS status,
      total_amount_sen AS totalAmountSen
    FROM orders
    WHERE customer_id = :customerId
    ORDER BY order_date DESC, id DESC
    """
  )
  fun observeOrderSummariesForCustomer(customerId: Long): Flow<List<CustomerOrderSummaryProjection>>

  @Query("SELECT COUNT(*) FROM orders WHERE customer_id = :customerId")
  suspend fun getOrderCountForCustomer(customerId: Long): Int
}
