package com.example.data.repository

import com.example.data.local.dao.ProductDao
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.model.ProductWithVariantsAndImages
import com.example.domain.validation.ProductValidationException
import com.example.domain.validation.ProductValidationField
import com.example.domain.validation.ProductValidator
import com.example.domain.validation.ValidationResult
import kotlinx.coroutines.flow.Flow

class ProductRepository(private val productDao: ProductDao) {
  fun observeActiveProducts(): Flow<List<ProductWithVariantsAndImages>> =
    productDao.observeActiveProductsWithDetails()

  fun observeAllProducts(): Flow<List<ProductWithVariantsAndImages>> =
    productDao.observeAllProductsWithDetails()

  fun observeProductWithDetails(productId: Long): Flow<ProductWithVariantsAndImages?> =
    productDao.observeProductWithDetails(productId)

  fun observeActiveProductCount(): Flow<Int> = productDao.observeActiveProductCount()

  fun observeActiveVariantCount(): Flow<Int> = productDao.observeActiveVariantCount()

  fun observeSelectableActiveVariants(): Flow<List<ProductVariantEntity>> =
    productDao.observeSelectableActiveVariants()

  suspend fun getProductById(productId: Long): ProductEntity? = productDao.getProductById(productId)

  suspend fun getProductWithDetails(productId: Long): ProductWithVariantsAndImages? =
    productDao.getProductWithDetails(productId)

  suspend fun getVariantById(variantId: Long): ProductVariantEntity? =
    productDao.getVariantById(variantId)

  suspend fun createProduct(
    name: String,
    description: String? = null,
    category: String? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long {
    val validName = requireValid(ProductValidator.validateProductName(name))
    return productDao.insertProduct(
      ProductEntity(
        name = validName,
        description = ProductValidator.normalizeOptionalText(description),
        category = ProductValidator.normalizeOptionalText(category),
        isActive = true,
        createdAt = nowEpochMs,
        updatedAt = nowEpochMs,
      )
    )
  }

  suspend fun updateProduct(
    productId: Long,
    name: String,
    description: String? = null,
    category: String? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    val existing =
      productDao.getProductById(productId)
        ?: throw ProductValidationException(
          ProductValidationField.GENERAL,
          "Product $productId not found",
        )
    val validName = requireValid(ProductValidator.validateProductName(name))
    productDao.updateProduct(
      existing.copy(
        name = validName,
        description = ProductValidator.normalizeOptionalText(description),
        category = ProductValidator.normalizeOptionalText(category),
        updatedAt = nowEpochMs,
      )
    )
  }

  suspend fun archiveProduct(
    productId: Long,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    productDao.getProductById(productId)
      ?: throw ProductValidationException(
        ProductValidationField.GENERAL,
        "Product $productId not found",
      )
    productDao.archiveProductAndActiveVariants(productId = productId, updatedAt = nowEpochMs)
  }

  suspend fun restoreProduct(
    productId: Long,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    productDao.getProductById(productId)
      ?: throw ProductValidationException(
        ProductValidationField.GENERAL,
        "Product $productId not found",
      )
    // Restoring a product intentionally activates ONLY the product; variants stay archived for manual restoration.
    productDao.setProductActive(productId = productId, isActive = true, updatedAt = nowEpochMs)
  }

  suspend fun createVariant(
    productId: Long,
    variantName: String,
    sellingPriceSen: Long,
    sku: String? = null,
    weightGrams: Int? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long {
    val product =
      productDao.getProductById(productId)
        ?: throw ProductValidationException(
          ProductValidationField.GENERAL,
          "Product $productId not found",
        )
    if (!product.isActive) {
      throw ProductValidationException(
        ProductValidationField.GENERAL,
        "Restore the product before adding variants",
      )
    }

    val validName = requireValid(ProductValidator.validateVariantName(variantName))
    val validPrice = requireValid(ProductValidator.validateSellingPriceSen(sellingPriceSen))
    val validWeight = requireValid(ProductValidator.validateOptionalWeightGrams(weightGrams))
    val normalizedSku = ProductValidator.normalizeOptionalSku(sku)

    ensureVariantUniqueness(
      productId = productId,
      variantName = validName,
      sku = normalizedSku,
      excludeVariantId = null,
    )

    return productDao.insertVariant(
      ProductVariantEntity(
        productId = productId,
        variantName = validName,
        sku = normalizedSku,
        weightGrams = validWeight,
        sellingPriceSen = validPrice,
        isActive = true,
        createdAt = nowEpochMs,
        updatedAt = nowEpochMs,
      )
    )
  }

  suspend fun updateVariant(
    variantId: Long,
    variantName: String,
    sellingPriceSen: Long,
    sku: String? = null,
    weightGrams: Int? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    val existing =
      productDao.getVariantById(variantId)
        ?: throw ProductValidationException(
          ProductValidationField.GENERAL,
          "Variant $variantId not found",
        )

    val validName = requireValid(ProductValidator.validateVariantName(variantName))
    val validPrice = requireValid(ProductValidator.validateSellingPriceSen(sellingPriceSen))
    val validWeight = requireValid(ProductValidator.validateOptionalWeightGrams(weightGrams))
    val normalizedSku = ProductValidator.normalizeOptionalSku(sku)

    ensureVariantUniqueness(
      productId = existing.productId,
      variantName = validName,
      sku = normalizedSku,
      excludeVariantId = variantId,
    )

    productDao.updateVariant(
      existing.copy(
        variantName = validName,
        sku = normalizedSku,
        weightGrams = validWeight,
        sellingPriceSen = validPrice,
        updatedAt = nowEpochMs,
      )
    )
  }

  suspend fun archiveVariant(
    variantId: Long,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    productDao.getVariantById(variantId)
      ?: throw ProductValidationException(
        ProductValidationField.GENERAL,
        "Variant $variantId not found",
      )
    productDao.setVariantActive(variantId = variantId, isActive = false, updatedAt = nowEpochMs)
  }

  suspend fun restoreVariant(
    variantId: Long,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    val variant =
      productDao.getVariantById(variantId)
        ?: throw ProductValidationException(
          ProductValidationField.GENERAL,
          "Variant $variantId not found",
        )
    val parentProduct =
      productDao.getProductById(variant.productId)
        ?: throw ProductValidationException(
          ProductValidationField.GENERAL,
          "Product ${variant.productId} not found",
        )
    if (!parentProduct.isActive) {
      throw ProductValidationException(
        ProductValidationField.GENERAL,
        "Restore the product before restoring this variant",
      )
    }
    productDao.setVariantActive(variantId = variantId, isActive = true, updatedAt = nowEpochMs)
  }

  suspend fun setProductActive(
    productId: Long,
    isActive: Boolean,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    if (isActive) {
      restoreProduct(productId, nowEpochMs)
    } else {
      archiveProduct(productId, nowEpochMs)
    }
  }

  suspend fun setVariantActive(
    variantId: Long,
    isActive: Boolean,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    if (isActive) {
      restoreVariant(variantId, nowEpochMs)
    } else {
      archiveVariant(variantId, nowEpochMs)
    }
  }

  private suspend fun ensureVariantUniqueness(
    productId: Long,
    variantName: String,
    sku: String?,
    excludeVariantId: Long?,
  ) {
    val duplicateNameCount =
      productDao.countMatchingVariantName(
        productId = productId,
        candidateName = variantName,
        excludeVariantId = excludeVariantId,
      )
    if (duplicateNameCount > 0) {
      throw ProductValidationException(
        field = ProductValidationField.VARIANT_NAME,
        message = ProductValidator.ERROR_VARIANT_NAME_DUPLICATE,
      )
    }

    if (sku != null) {
      val duplicateSkuCount =
        productDao.countMatchingSku(sku = sku, excludeVariantId = excludeVariantId)
      if (duplicateSkuCount > 0) {
        throw ProductValidationException(
          field = ProductValidationField.SKU,
          message = ProductValidator.ERROR_SKU_DUPLICATE,
        )
      }
    }
  }

  private fun <T> requireValid(result: ValidationResult<T>): T =
    when (result) {
      is ValidationResult.Valid -> result.value
      is ValidationResult.Invalid -> throw ProductValidationException(result.field, result.message)
    }
}
