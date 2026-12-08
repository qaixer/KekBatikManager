package com.example.data.repository

import android.net.Uri
import androidx.room.withTransaction
import com.example.data.local.KekBatikDatabase
import com.example.data.local.dao.ProductDao
import com.example.data.local.entity.ProductImageEntity
import com.example.data.storage.LocalImageStorageManager
import com.example.data.storage.StoredProductImage
import kotlinx.coroutines.flow.Flow

class ProductImageRepository(
  private val database: KekBatikDatabase,
  private val productDao: ProductDao,
  private val storageManager: LocalImageStorageManager,
) {
  fun observeImageCount(): Flow<Int> = productDao.observeImageCount()

  fun observeImagesForProduct(productId: Long): Flow<List<ProductImageEntity>> =
    productDao.observeImagesForProduct(productId)

  suspend fun resolveDisplayImage(productId: Long, variantId: Long?): ProductImageEntity? =
    productDao.resolveDisplayImage(productId, variantId)

  suspend fun addImageFromUri(
    productId: Long,
    variantId: Long?,
    uri: Uri,
    makePrimary: Boolean = false,
    sortOrder: Int = 0,
  ): Long {
    val stored = storageManager.saveImageFromUri(uri)
    return try {
      persistStoredImage(productId, variantId, stored, makePrimary, sortOrder)
    } catch (e: Exception) {
      storageManager.deleteImageFiles(stored.relativePath, stored.thumbnailRelativePath)
      throw e
    }
  }

  suspend fun persistStoredImage(
    productId: Long,
    variantId: Long?,
    stored: StoredProductImage,
    makePrimary: Boolean = false,
    sortOrder: Int = 0,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long =
    database.withTransaction {
      val product =
        productDao.getProductById(productId)
          ?: throw IllegalArgumentException("Product $productId not found")
      if (variantId != null) {
        val variant =
          productDao.getVariantById(variantId)
            ?: throw IllegalArgumentException("Variant $variantId not found")
        require(variant.productId == product.id) {
          "Variant $variantId belongs to product ${variant.productId}, not $productId"
        }
      }

      if (makePrimary) {
        if (variantId == null) {
          productDao.clearProductPrimaryImage(productId)
        } else {
          productDao.clearVariantPrimaryImage(variantId)
        }
      }

      productDao.insertImage(
        ProductImageEntity(
          productId = productId,
          productVariantId = variantId,
          relativePath = stored.relativePath,
          thumbnailRelativePath = stored.thumbnailRelativePath,
          isPrimary = makePrimary,
          sortOrder = sortOrder,
          fileSizeBytes = stored.fileSizeBytes,
          checksumSha256 = stored.checksumSha256,
          createdAt = nowEpochMs,
        )
      )
    }

  suspend fun setPrimaryImage(imageId: Long) =
    database.withTransaction {
      val image =
        productDao.getImageById(imageId)
          ?: throw IllegalArgumentException("Image $imageId not found")
      val variantId = image.productVariantId
      if (variantId == null) {
        productDao.clearProductPrimaryImage(image.productId)
      } else {
        productDao.clearVariantPrimaryImage(variantId)
      }
      productDao.markImagePrimary(imageId)
    }

  suspend fun deleteImage(imageId: Long) {
    val existing = productDao.getImageById(imageId) ?: return
    productDao.deleteImageById(imageId)
    storageManager.deleteImageFiles(existing.relativePath, existing.thumbnailRelativePath)
  }

  suspend fun replacePrimaryProductImage(
    productId: Long,
    uri: Uri,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long {
    val stored = storageManager.saveImageFromUri(uri)
    return try {
      replacePrimaryProductImageFromStored(
        productId = productId,
        stored = stored,
        nowEpochMs = nowEpochMs,
      )
    } catch (e: Exception) {
      storageManager.deleteImageFiles(stored.relativePath, stored.thumbnailRelativePath)
      throw e
    }
  }

  suspend fun replacePrimaryProductImageFromStored(
    productId: Long,
    stored: StoredProductImage,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long {
    val (insertedId, previousImages) =
      database.withTransaction {
        productDao.getProductById(productId)
          ?: throw IllegalArgumentException("Product $productId not found")
        val existing = productDao.getProductLevelImages(productId)
        productDao.deleteProductLevelImages(productId)
        val newId =
          productDao.insertImage(
            ProductImageEntity(
              productId = productId,
              productVariantId = null,
              relativePath = stored.relativePath,
              thumbnailRelativePath = stored.thumbnailRelativePath,
              isPrimary = true,
              sortOrder = 0,
              fileSizeBytes = stored.fileSizeBytes,
              checksumSha256 = stored.checksumSha256,
              createdAt = nowEpochMs,
            )
          )
        newId to existing
      }
    previousImages.forEach { old ->
      storageManager.deleteImageFiles(old.relativePath, old.thumbnailRelativePath)
    }
    return insertedId
  }

  suspend fun removePrimaryProductImage(productId: Long) {
    val existingImages =
      database.withTransaction {
        val current = productDao.getProductLevelImages(productId)
        if (current.isNotEmpty()) {
          productDao.deleteProductLevelImages(productId)
        }
        current
      }
    existingImages.forEach { old ->
      storageManager.deleteImageFiles(old.relativePath, old.thumbnailRelativePath)
    }
  }
}
