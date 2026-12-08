package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "products",
  indices = [Index(value = ["name"]), Index(value = ["is_active"])],
)
data class ProductEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "name") val name: String,
  @ColumnInfo(name = "description") val description: String? = null,
  @ColumnInfo(name = "category") val category: String? = null,
  @ColumnInfo(name = "is_active") val isActive: Boolean = true,
  @ColumnInfo(name = "created_at") val createdAt: Long,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
  tableName = "product_variants",
  foreignKeys =
    [
      ForeignKey(
        entity = ProductEntity::class,
        parentColumns = ["id"],
        childColumns = ["product_id"],
        onDelete = ForeignKey.RESTRICT,
      )
    ],
  indices = [Index(value = ["product_id"]), Index(value = ["is_active"])],
)
data class ProductVariantEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "product_id") val productId: Long,
  @ColumnInfo(name = "variant_name") val variantName: String,
  @ColumnInfo(name = "sku") val sku: String? = null,
  @ColumnInfo(name = "weight_grams") val weightGrams: Int? = null,
  @ColumnInfo(name = "selling_price_sen") val sellingPriceSen: Long,
  @ColumnInfo(name = "is_active") val isActive: Boolean = true,
  @ColumnInfo(name = "created_at") val createdAt: Long,
  @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
  tableName = "product_images",
  foreignKeys =
    [
      ForeignKey(
        entity = ProductEntity::class,
        parentColumns = ["id"],
        childColumns = ["product_id"],
        onDelete = ForeignKey.RESTRICT,
      ),
      ForeignKey(
        entity = ProductVariantEntity::class,
        parentColumns = ["id"],
        childColumns = ["product_variant_id"],
        onDelete = ForeignKey.RESTRICT,
      ),
    ],
  indices =
    [
      Index(value = ["product_id"]),
      Index(value = ["product_variant_id"]),
      Index(value = ["sort_order"]),
    ],
)
data class ProductImageEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  @ColumnInfo(name = "product_id") val productId: Long,
  @ColumnInfo(name = "product_variant_id") val productVariantId: Long? = null,
  @ColumnInfo(name = "relative_path") val relativePath: String,
  @ColumnInfo(name = "thumbnail_relative_path") val thumbnailRelativePath: String,
  @ColumnInfo(name = "is_primary") val isPrimary: Boolean = false,
  @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
  @ColumnInfo(name = "file_size_bytes") val fileSizeBytes: Long,
  @ColumnInfo(name = "checksum_sha256") val checksumSha256: String,
  @ColumnInfo(name = "created_at") val createdAt: Long,
)
