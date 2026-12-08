package com.example.domain.validation

import com.example.domain.util.MoneyFormatter
import java.util.Locale

enum class ProductValidationField {
  PRODUCT_NAME,
  VARIANT_NAME,
  SELLING_PRICE,
  WEIGHT_GRAMS,
  SKU,
  GENERAL,
}

class ProductValidationException(
  val field: ProductValidationField,
  override val message: String,
) : IllegalArgumentException(message)

sealed class ValidationResult<out T> {
  data class Valid<T>(val value: T) : ValidationResult<T>()

  data class Invalid(
    val field: ProductValidationField,
    val message: String,
  ) : ValidationResult<Nothing>()
}

object ProductValidator {
  const val ERROR_PRODUCT_NAME_REQUIRED = "Product name is required"
  const val ERROR_VARIANT_NAME_REQUIRED = "Variant name is required"
  const val ERROR_VARIANT_NAME_DUPLICATE = "A variant with this name already exists for this product"
  const val ERROR_PRICE_FORMAT_INVALID = "Enter a valid price (e.g. 25.50)"
  const val ERROR_PRICE_MUST_BE_POSITIVE = "Selling price must be greater than RM 0.00"
  const val ERROR_WEIGHT_INVALID = "Weight must be greater than 0 g"
  const val ERROR_SKU_DUPLICATE = "This SKU is already used by another variant"

  fun validateProductName(rawName: String): ValidationResult<String> {
    val trimmed = rawName.trim()
    if (trimmed.isEmpty()) {
      return ValidationResult.Invalid(
        field = ProductValidationField.PRODUCT_NAME,
        message = ERROR_PRODUCT_NAME_REQUIRED,
      )
    }
    return ValidationResult.Valid(trimmed)
  }

  fun normalizeOptionalText(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

  fun normalizeOptionalSku(rawSku: String?): String? = rawSku?.trim()?.takeIf { it.isNotEmpty() }

  fun validateVariantName(rawName: String): ValidationResult<String> {
    val trimmed = rawName.trim()
    if (trimmed.isEmpty()) {
      return ValidationResult.Invalid(
        field = ProductValidationField.VARIANT_NAME,
        message = ERROR_VARIANT_NAME_REQUIRED,
      )
    }
    return ValidationResult.Valid(trimmed)
  }

  fun normalizeVariantNameKey(rawName: String): String = rawName.trim().lowercase(Locale.ROOT)

  fun isDuplicateVariantName(
    candidateName: String,
    existingNames: Collection<String>,
  ): Boolean {
    val normalizedCandidate = normalizeVariantNameKey(candidateName)
    if (normalizedCandidate.isEmpty()) return false
    return existingNames.any { normalizeVariantNameKey(it) == normalizedCandidate }
  }

  fun validateSellingPriceInput(rawRmInput: String): ValidationResult<Long> {
    val parsedSen = MoneyFormatter.parseRmToSen(rawRmInput)
      ?: return ValidationResult.Invalid(
        field = ProductValidationField.SELLING_PRICE,
        message = ERROR_PRICE_FORMAT_INVALID,
      )
    return validateSellingPriceSen(parsedSen)
  }

  fun validateSellingPriceSen(sellingPriceSen: Long): ValidationResult<Long> {
    if (sellingPriceSen <= 0L) {
      return ValidationResult.Invalid(
        field = ProductValidationField.SELLING_PRICE,
        message = ERROR_PRICE_MUST_BE_POSITIVE,
      )
    }
    return ValidationResult.Valid(sellingPriceSen)
  }

  fun validateOptionalWeightInput(rawWeight: String?): ValidationResult<Int?> {
    val trimmed = rawWeight?.trim().orEmpty()
    if (trimmed.isEmpty()) {
      return ValidationResult.Valid(null)
    }
    val parsed = trimmed.toIntOrNull()
    if (parsed == null || parsed <= 0) {
      return ValidationResult.Invalid(
        field = ProductValidationField.WEIGHT_GRAMS,
        message = ERROR_WEIGHT_INVALID,
      )
    }
    return ValidationResult.Valid(parsed)
  }

  fun validateOptionalWeightGrams(weightGrams: Int?): ValidationResult<Int?> {
    if (weightGrams == null) return ValidationResult.Valid(null)
    if (weightGrams <= 0) {
      return ValidationResult.Invalid(
        field = ProductValidationField.WEIGHT_GRAMS,
        message = ERROR_WEIGHT_INVALID,
      )
    }
    return ValidationResult.Valid(weightGrams)
  }
}
