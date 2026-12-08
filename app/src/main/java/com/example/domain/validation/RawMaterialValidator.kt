package com.example.domain.validation

import com.example.data.local.entity.RawMaterialEntity
import com.example.domain.model.MeasurementUnit
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.UnitConverter
import java.math.BigDecimal
import java.util.Locale

enum class RawMaterialValidationField {
  NAME,
  CATEGORY,
  UNIT,
  REORDER_THRESHOLD,
  REFERENCE_COST,
  REFERENCE_QTY,
  MOVEMENT_QUANTITY,
  MOVEMENT_COST,
  SUPPLIER,
  GENERAL,
}

class RawMaterialValidationException(
  val field: RawMaterialValidationField,
  override val message: String,
) : IllegalArgumentException(message)

class InsufficientStockException(
  val availableBase: Long,
  val requestedBase: Long,
  val displayUnit: MeasurementUnit,
  val materialName: String,
  override val message: String,
) : IllegalArgumentException(message)

sealed class RawMaterialValidationResult<out T> {
  data class Valid<T>(val value: T) : RawMaterialValidationResult<T>()

  data class Invalid(
    val field: RawMaterialValidationField,
    val message: String,
  ) : RawMaterialValidationResult<Nothing>()
}

object RawMaterialValidator {
  const val ERROR_NAME_REQUIRED = "Raw material name is required"
  const val ERROR_THRESHOLD_REQUIRED = "Minimum stock level is required (enter 0 or more)"
  const val ERROR_THRESHOLD_INVALID = "Enter a valid non-negative minimum stock level"
  const val ERROR_FRACTIONAL_COUNT_NOT_ALLOWED =
    "Whole numbers only for pieces, packs, and tins"
  const val ERROR_QUANTITY_REQUIRED = "Quantity is required"
  const val ERROR_QUANTITY_INVALID = "Enter a valid quantity greater than 0"
  const val ERROR_COST_INVALID = "Enter a valid RM amount (e.g. 12.50)"
  const val ERROR_COST_NEGATIVE = "Cost cannot be negative"
  const val ERROR_REFERENCE_QTY_INVALID = "Reference quantity must be greater than 0"
  const val ERROR_SUPPLIER_INACTIVE_OR_INVALID =
    "Selected supplier must be active with a valid phone number"
  const val ERROR_DIMENSION_LOCKED =
    "Measurement dimension cannot be changed after stock movements or recipes exist"

  fun validateName(rawName: String): RawMaterialValidationResult<String> {
    val trimmed = rawName.trim()
    if (trimmed.isEmpty()) {
      return RawMaterialValidationResult.Invalid(
        field = RawMaterialValidationField.NAME,
        message = ERROR_NAME_REQUIRED,
      )
    }
    return RawMaterialValidationResult.Valid(trimmed)
  }

  fun normalizeOptionalText(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

  fun validateReorderThreshold(
    rawInput: String,
    unit: MeasurementUnit,
  ): RawMaterialValidationResult<Long> {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) {
      return RawMaterialValidationResult.Invalid(
        field = RawMaterialValidationField.REORDER_THRESHOLD,
        message = ERROR_THRESHOLD_REQUIRED,
      )
    }
    val baseUnits =
      try {
        UnitConverter.toBaseUnitsFromDecimal(trimmed, unit)
      } catch (_: IllegalArgumentException) {
        val message =
          if (!unit.isFractionalAllowed && looksLikeFractionalNumber(trimmed)) {
            ERROR_FRACTIONAL_COUNT_NOT_ALLOWED
          } else {
            ERROR_THRESHOLD_INVALID
          }
        return RawMaterialValidationResult.Invalid(
          field = RawMaterialValidationField.REORDER_THRESHOLD,
          message = message,
        )
      }
    if (baseUnits < 0L) {
      return RawMaterialValidationResult.Invalid(
        field = RawMaterialValidationField.REORDER_THRESHOLD,
        message = ERROR_THRESHOLD_INVALID,
      )
    }
    return RawMaterialValidationResult.Valid(baseUnits)
  }

  fun validatePositiveQuantity(
    rawInput: String,
    unit: MeasurementUnit,
    field: RawMaterialValidationField = RawMaterialValidationField.MOVEMENT_QUANTITY,
  ): RawMaterialValidationResult<Long> {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) {
      return RawMaterialValidationResult.Invalid(
        field = field,
        message = ERROR_QUANTITY_REQUIRED,
      )
    }
    val baseUnits =
      try {
        UnitConverter.toBaseUnitsFromDecimal(trimmed, unit)
      } catch (_: IllegalArgumentException) {
        val message =
          if (!unit.isFractionalAllowed && looksLikeFractionalNumber(trimmed)) {
            ERROR_FRACTIONAL_COUNT_NOT_ALLOWED
          } else {
            ERROR_QUANTITY_INVALID
          }
        return RawMaterialValidationResult.Invalid(
          field = field,
          message = message,
        )
      }
    if (baseUnits <= 0L) {
      return RawMaterialValidationResult.Invalid(
        field = field,
        message = ERROR_QUANTITY_INVALID,
      )
    }
    return RawMaterialValidationResult.Valid(baseUnits)
  }

  fun validateOptionalNonNegativeRmToSen(
    rawRmInput: String,
    field: RawMaterialValidationField = RawMaterialValidationField.MOVEMENT_COST,
  ): RawMaterialValidationResult<Long> {
    val trimmed = rawRmInput.trim()
    if (trimmed.isEmpty()) {
      return RawMaterialValidationResult.Valid(0L)
    }
    val sen =
      MoneyFormatter.parseRmToSen(trimmed)
        ?: return RawMaterialValidationResult.Invalid(
          field = field,
          message = ERROR_COST_INVALID,
        )
    if (sen < 0L) {
      return RawMaterialValidationResult.Invalid(
        field = field,
        message = ERROR_COST_NEGATIVE,
      )
    }
    return RawMaterialValidationResult.Valid(sen)
  }

  fun validateReferenceBasis(
    rawCostRmInput: String,
    rawReferenceQtyInput: String,
    unit: MeasurementUnit,
  ): RawMaterialValidationResult<Pair<Long, Long>> {
    val costResult =
      validateOptionalNonNegativeRmToSen(
        rawRmInput = rawCostRmInput,
        field = RawMaterialValidationField.REFERENCE_COST,
      )
    val costSen =
      when (costResult) {
        is RawMaterialValidationResult.Valid -> costResult.value
        is RawMaterialValidationResult.Invalid -> return costResult
      }

    val qtyTrimmed = rawReferenceQtyInput.trim()
    if (qtyTrimmed.isEmpty()) {
      return if (costSen == 0L) {
        RawMaterialValidationResult.Valid(0L to unit.factorToBase)
      } else {
        RawMaterialValidationResult.Invalid(
          field = RawMaterialValidationField.REFERENCE_QTY,
          message = ERROR_REFERENCE_QTY_INVALID,
        )
      }
    }

    val qtyResult =
      validatePositiveQuantity(
        rawInput = qtyTrimmed,
        unit = unit,
        field = RawMaterialValidationField.REFERENCE_QTY,
      )
    return when (qtyResult) {
      is RawMaterialValidationResult.Valid -> RawMaterialValidationResult.Valid(costSen to qtyResult.value)
      is RawMaterialValidationResult.Invalid -> qtyResult
    }
  }

  fun findDuplicateNameMatches(
    candidateName: String,
    existingMaterials: List<RawMaterialEntity>,
    excludeMaterialId: Long? = null,
  ): List<RawMaterialEntity> {
    val normalizedCandidate = candidateName.trim().lowercase(Locale.ROOT)
    if (normalizedCandidate.isEmpty()) return emptyList()
    return existingMaterials.filter { existing ->
      existing.id != excludeMaterialId &&
        existing.name.trim().lowercase(Locale.ROOT) == normalizedCandidate
    }
  }

  fun formatInsufficientStockMessage(
    materialName: String,
    requestedBase: Long,
    requestedUnit: MeasurementUnit,
    availableBase: Long,
    displayUnit: MeasurementUnit,
  ): String {
    val requestedText = UnitConverter.formatBaseQuantity(requestedBase, requestedUnit)
    val availableText = UnitConverter.formatBaseQuantity(availableBase, displayUnit)
    return "Insufficient stock for $materialName: requested $requestedText, but only $availableText is available."
  }

  private fun looksLikeFractionalNumber(raw: String): Boolean {
    return try {
      val decimal = BigDecimal(raw)
      decimal >= BigDecimal.ZERO && decimal.stripTrailingZeros().scale() > 0
    } catch (_: Exception) {
      false
    }
  }
}
