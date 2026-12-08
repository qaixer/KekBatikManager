package com.example.domain.validation

import com.example.domain.model.MeasurementUnit
import com.example.domain.model.UnitDimension
import com.example.domain.util.UnitConverter
import java.math.BigDecimal

enum class RecipeValidationField {
  VARIANT,
  NAME,
  YIELD_UNITS,
  YIELD_WEIGHT,
  INGREDIENTS,
  GENERAL,
}

class RecipeValidationException(
  val field: RecipeValidationField,
  override val message: String,
) : IllegalArgumentException(message)

sealed class RecipeValidationResult<out T> {
  data class Valid<T>(val value: T) : RecipeValidationResult<T>()

  data class Invalid(
    val field: RecipeValidationField,
    val message: String,
  ) : RecipeValidationResult<Nothing>()
}

object RecipeValidator {
  const val ERROR_VARIANT_REQUIRED = "Select a product variant for this recipe"
  const val ERROR_NAME_REQUIRED = "Recipe name is required"
  const val ERROR_YIELD_UNITS_INVALID = "Standard yield must be a whole number greater than 0"
  const val ERROR_YIELD_WEIGHT_INVALID = "Yield weight must be a whole number greater than 0 g"
  const val ERROR_INGREDIENTS_EMPTY = "Add at least one raw material ingredient"
  const val ERROR_DUPLICATE_INGREDIENT =
    "Each raw material can only be added once per recipe version"
  const val ERROR_INGREDIENT_QTY_REQUIRED = "Ingredient quantity is required"
  const val ERROR_INGREDIENT_QTY_INVALID = "Enter a valid quantity greater than 0"
  const val ERROR_FRACTIONAL_COUNT_NOT_ALLOWED =
    "Whole numbers only for pieces, packs, and tins"
  const val ERROR_UNIT_INCOMPATIBLE =
    "Selected unit is incompatible with this raw material's measurement dimension"

  fun normalizeOptionalText(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

  fun validateName(rawName: String): RecipeValidationResult<String> {
    val trimmed = rawName.trim()
    if (trimmed.isEmpty()) {
      return RecipeValidationResult.Invalid(
        field = RecipeValidationField.NAME,
        message = ERROR_NAME_REQUIRED,
      )
    }
    return RecipeValidationResult.Valid(trimmed)
  }

  fun validateYieldUnits(rawInput: String): RecipeValidationResult<Int> {
    val trimmed = rawInput.trim()
    val parsed = trimmed.toIntOrNull()
    if (parsed == null || parsed <= 0) {
      return RecipeValidationResult.Invalid(
        field = RecipeValidationField.YIELD_UNITS,
        message = ERROR_YIELD_UNITS_INVALID,
      )
    }
    return RecipeValidationResult.Valid(parsed)
  }

  fun validateOptionalYieldWeightGrams(rawInput: String): RecipeValidationResult<Int?> {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) {
      return RecipeValidationResult.Valid(null)
    }
    val parsed = trimmed.toIntOrNull()
    if (parsed == null || parsed <= 0) {
      return RecipeValidationResult.Invalid(
        field = RecipeValidationField.YIELD_WEIGHT,
        message = ERROR_YIELD_WEIGHT_INVALID,
      )
    }
    return RecipeValidationResult.Valid(parsed)
  }

  fun validateIngredientQuantity(
    rawInput: String,
    unit: MeasurementUnit,
    expectedDimension: UnitDimension,
  ): RecipeValidationResult<Long> {
    if (unit.dimension != expectedDimension) {
      return RecipeValidationResult.Invalid(
        field = RecipeValidationField.INGREDIENTS,
        message = ERROR_UNIT_INCOMPATIBLE,
      )
    }
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) {
      return RecipeValidationResult.Invalid(
        field = RecipeValidationField.INGREDIENTS,
        message = ERROR_INGREDIENT_QTY_REQUIRED,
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
            ERROR_INGREDIENT_QTY_INVALID
          }
        return RecipeValidationResult.Invalid(
          field = RecipeValidationField.INGREDIENTS,
          message = message,
        )
      }
    if (baseUnits <= 0L) {
      return RecipeValidationResult.Invalid(
        field = RecipeValidationField.INGREDIENTS,
        message = ERROR_INGREDIENT_QTY_INVALID,
      )
    }
    return RecipeValidationResult.Valid(baseUnits)
  }

  fun validateNoDuplicateMaterials(rawMaterialIds: List<Long>): RecipeValidationResult<Unit> {
    if (rawMaterialIds.isEmpty()) {
      return RecipeValidationResult.Invalid(
        field = RecipeValidationField.INGREDIENTS,
        message = ERROR_INGREDIENTS_EMPTY,
      )
    }
    if (rawMaterialIds.toSet().size != rawMaterialIds.size) {
      return RecipeValidationResult.Invalid(
        field = RecipeValidationField.INGREDIENTS,
        message = ERROR_DUPLICATE_INGREDIENT,
      )
    }
    return RecipeValidationResult.Valid(Unit)
  }

  fun compatibleUnitsFor(dimension: UnitDimension): List<MeasurementUnit> =
    MeasurementUnit.entries.filter { it.dimension == dimension }

  private fun looksLikeFractionalNumber(raw: String): Boolean {
    return try {
      val decimal = BigDecimal(raw)
      decimal >= BigDecimal.ZERO && decimal.stripTrailingZeros().scale() > 0
    } catch (_: Exception) {
      false
    }
  }
}
