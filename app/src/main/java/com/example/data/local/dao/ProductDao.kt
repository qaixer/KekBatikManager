package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductImageEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.model.ProductWithVariantsAndImages
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
  @Transaction
  @Query("SELECT * FROM products WHERE is_active = 1 ORDER BY name ASC")
  fun observeActiveProductsWithDetails(): Flow<List<ProductWithVariantsAndImages>>

  @Transaction
  @Query("SELECT * FROM products ORDER BY is_active DESC, name ASC")
  fun observeAllProductsWithDetails(): Flow<List<ProductWithVariantsAndImages>>

  @Transaction
  @Query("SELECT * FROM products WHERE id = :productId")
  fun observeProductWithDetails(productId: Long): Flow<ProductWithVariantsAndImages?>

  @Transaction
  @Query("SELECT * FROM products WHERE id = :productId")
  suspend fun getProductWithDetails(productId: Long): ProductWithVariantsAndImages?

  @Query("SELECT COUNT(*) FROM products WHERE is_active = 1")
  fun observeActiveProductCount(): Flow<Int>

  @Query("SELECT COUNT(*) FROM product_variants WHERE is_active = 1")
  fun observeActiveVariantCount(): Flow<Int>

  @Query(
    """
    SELECT pv.* FROM product_variants pv
    INNER JOIN products p ON p.id = pv.product_id
    WHERE p.is_active = 1 AND pv.is_active = 1
    ORDER BY p.name ASC, pv.variant_name ASC
    """
  )
  fun observeSelectableActiveVariants(): Flow<List<ProductVariantEntity>>

  @Query("SELECT * FROM products WHERE id = :productId")
  suspend fun getProductById(productId: Long): ProductEntity?

  @Query("SELECT * FROM product_variants WHERE id = :variantId")
  suspend fun getVariantById(variantId: Long): ProductVariantEntity?

  @Query("SELECT * FROM product_variants WHERE product_id = :productId ORDER BY is_active DESC, variant_name ASC")
  fun observeVariantsForProduct(productId: Long): Flow<List<ProductVariantEntity>>

  @Query(
    """
    SELECT COUNT(*) FROM product_variants
    WHERE product_id = :productId
      AND LOWER(TRIM(variant_name)) = LOWER(TRIM(:candidateName))
      AND (:excludeVariantId IS NULL OR id != :excludeVariantId)
    """
  )
  suspend fun countMatchingVariantName(
    productId: Long,
    candidateName: String,
    excludeVariantId: Long? = null,
  ): Int

  @Query(
    """
    SELECT COUNT(*) FROM product_variants
    WHERE sku IS NOT NULL
      AND sku != ''
      AND sku = :sku
      AND (:excludeVariantId IS NULL OR id != :excludeVariantId)
    """
  )
  suspend fun countMatchingSku(sku: String, excludeVariantId: Long? = null): Int

  @Query(
    """
    SELECT * FROM product_images
    WHERE product_id = :productId
    ORDER BY is_primary DESC, sort_order ASC, id ASC
    """
  )
  fun observeImagesForProduct(productId: Long): Flow<List<ProductImageEntity>>

  @Query(
    """
    SELECT * FROM product_images
    WHERE product_id = :productId AND product_variant_id IS NULL
    ORDER BY is_primary DESC, sort_order ASC, id ASC
    """
  )
  suspend fun getProductLevelImages(productId: Long): List<ProductImageEntity>

  @Query("SELECT * FROM product_images WHERE id = :imageId")
  suspend fun getImageById(imageId: Long): ProductImageEntity?

  @Query(
    """
    SELECT * FROM product_images
    WHERE (:variantId IS NOT NULL AND product_variant_id = :variantId)
       OR (product_id = :productId AND product_variant_id IS NULL)
    ORDER BY
      CASE WHEN product_variant_id = :variantId THEN 0 ELSE 1 END ASC,
      is_primary DESC,
      sort_order ASC,
      id ASC
    LIMIT 1
    """
  )
  suspend fun resolveDisplayImage(productId: Long, variantId: Long?): ProductImageEntity?

  @Query("SELECT COUNT(*) FROM product_images")
  fun observeImageCount(): Flow<Int>

  @Query("SELECT relative_path FROM product_images UNION SELECT thumbnail_relative_path FROM product_images")
  suspend fun getAllReferencedImagePaths(): List<String>

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertProduct(product: ProductEntity): Long

  @Update
  suspend fun updateProduct(product: ProductEntity)

  @Query("UPDATE products SET is_active = :isActive, updated_at = :updatedAt WHERE id = :productId")
  suspend fun setProductActive(productId: Long, isActive: Boolean, updatedAt: Long)

  @Query(
    """
    UPDATE product_variants
    SET is_active = 0, updated_at = :updatedAt
    WHERE product_id = :productId AND is_active = 1
    """
  )
  suspend fun archiveActiveVariantsForProduct(productId: Long, updatedAt: Long)

  @Transaction
  suspend fun archiveProductAndActiveVariants(productId: Long, updatedAt: Long) {
    setProductActive(productId = productId, isActive = false, updatedAt = updatedAt)
    archiveActiveVariantsForProduct(productId = productId, updatedAt = updatedAt)
  }

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertVariant(variant: ProductVariantEntity): Long

  @Update
  suspend fun updateVariant(variant: ProductVariantEntity)

  @Query("UPDATE product_variants SET is_active = :isActive, updated_at = :updatedAt WHERE id = :variantId")
  suspend fun setVariantActive(variantId: Long, isActive: Boolean, updatedAt: Long)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertImage(image: ProductImageEntity): Long

  @Query("UPDATE product_images SET is_primary = 0 WHERE product_id = :productId AND product_variant_id IS NULL")
  suspend fun clearProductPrimaryImage(productId: Long)

  @Query("UPDATE product_images SET is_primary = 0 WHERE product_variant_id = :variantId")
  suspend fun clearVariantPrimaryImage(variantId: Long)

  @Query("UPDATE product_images SET is_primary = 1 WHERE id = :imageId")
  suspend fun markImagePrimary(imageId: Long)

  @Query("DELETE FROM product_images WHERE id = :imageId")
  suspend fun deleteImageById(imageId: Long)

  @Query("DELETE FROM product_images WHERE product_id = :productId AND product_variant_id IS NULL")
  suspend fun deleteProductLevelImages(productId: Long)
}
