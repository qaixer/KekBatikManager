package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "customers",
  indices =
    [
      Index(value = ["name"]),
      Index(value = ["is_active"]),
      Index(value = ["phone"]),
      Index(value = ["whatsapp_phone"]),
      Index(value = ["updated_at"]),
    ],
)
data class CustomerEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "name") val name: String,
  @ColumnInfo(name = "phone") val phone: String? = null,
  @ColumnInfo(name = "whatsapp_phone") val whatsappPhone: String? = null,
  @ColumnInfo(name = "address") val address: String? = null,
  @ColumnInfo(name = "notes") val notes: String? = null,
  @ColumnInfo(name = "is_active") val isActive: Boolean = true,
  @ColumnInfo(name = "created_at") val createdAt: Long,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
  tableName = "suppliers",
  indices =
    [
      Index(value = ["name"]),
      Index(value = ["is_active"]),
      Index(value = ["phone"]),
      Index(value = ["whatsapp_phone"]),
      Index(value = ["updated_at"]),
    ],
)
data class SupplierEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "name") val name: String,
  @ColumnInfo(name = "contact_person") val contactPerson: String? = null,
  @ColumnInfo(name = "phone") val phone: String? = null,
  @ColumnInfo(name = "whatsapp_phone") val whatsappPhone: String? = null,
  @ColumnInfo(name = "email") val email: String? = null,
  @ColumnInfo(name = "address") val address: String? = null,
  @ColumnInfo(name = "notes") val notes: String? = null,
  @ColumnInfo(name = "is_active") val isActive: Boolean = true,
  @ColumnInfo(name = "created_at") val createdAt: Long,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
