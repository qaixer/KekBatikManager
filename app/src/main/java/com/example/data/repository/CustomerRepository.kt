package com.example.data.repository

import com.example.data.local.dao.CustomerDao
import com.example.data.local.entity.CustomerEntity
import kotlinx.coroutines.flow.Flow

class CustomerRepository(private val customerDao: CustomerDao) {
  fun observeActiveCustomers(): Flow<List<CustomerEntity>> = customerDao.observeActiveCustomers()
  fun observeActiveCount(): Flow<Int> = customerDao.observeActiveCount()
  suspend fun getById(customerId: Long): CustomerEntity? = customerDao.getById(customerId)

  suspend fun createCustomer(
    name: String,
    phone: String? = null,
    address: String? = null,
    notes: String? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long {
    require(name.isNotBlank()) { "Customer name is required" }
    return customerDao.insert(
      CustomerEntity(
        name = name.trim(),
        phone = phone?.trim()?.takeIf { it.isNotEmpty() },
        address = address?.trim()?.takeIf { it.isNotEmpty() },
        notes = notes?.trim()?.takeIf { it.isNotEmpty() },
        isActive = true,
        createdAt = nowEpochMs,
        updatedAt = nowEpochMs,
      )
    )
  }

  suspend fun setActive(customerId: Long, isActive: Boolean, nowEpochMs: Long = System.currentTimeMillis()) {
    customerDao.setActive(customerId, isActive, nowEpochMs)
  }
}
