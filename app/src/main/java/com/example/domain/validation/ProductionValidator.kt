package com.example.domain.validation

import com.example.data.local.entity.RecipeItemEntity
import com.example.data.local.model.RawMaterialListProjection
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.UnitDimension
import com.example.domain.util.CostAllocator
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.UnitConverter
import java.math.BigDecimal
import java.math.BigInteger
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ProductionValidationField {
  METHOD,
  ORDER,
  VARIANT,
  RECIPE,
  BATCH_CODE,
  PLANNED_UNITS,
  ACTUAL_UNITS,
  MANUAL_MATERIALS,
  ACTUAL_USAGE,
  WASTAGE_QUANTITY,
  WASTAGE_REASON,
  WASTAGE_LOSS,
  GENERAL,
}

class ProductionValidationException(
  val field: ProductionValidationField,
  override val message: String,
) : IllegalArgumentException(message)

class InsufficientFinishedStockException(
  val availableUnits: Int,
  val physicalUnits: Int,
  val reservedUnits: Int,
  val requestedUnits: Int,
  val variantLabel: String,
  override val message: String,
) : IllegalArgumentException(message)

sealed class ProductionValidationResult<out T> {
  data class Valid<T>(val value: T) : ProductionValidationResult<T>()

  data class Invalid(
    val field: ProductionValidationField,
    val message: String,
  ) : ProductionValidationResult<Nothing>()
}

enum class WastageReasonOption(val label: String) {
  DAMAGED("Damaged"),
  BURNT("Burnt"),
  INCORRECT_PREPARATION("Incorrect preparation"),
  CONTAMINATION("Contamination"),
  OTHER("Other"),
}

data class ManualMaterialInputDraft(
  val rawMaterialId: Long,
  val plannedQuantityBase: Long,
  val displayUnit: MeasurementUnit,
)

data class MaterialRequirementItem(
  val rawMaterialId: Long,
  val materialName: String,
  val displayUnit: MeasurementUnit,
  val requiredBase: Long,
  val availableBase: Long,
  val shortageBase: Long,
  val isSufficient: Boolean,
  val estimatedCostSen: Long,
  val costBasisSen: Long,
  val costBasisQtyBase: Long,
)

data class MaterialRequirementSummary(
  val items: List<MaterialRequirementItem> = emptyList(),
  val totalEstimatedCostSen: Long = 0L,
  val estimatedUnitCostSen: Long = 0L,
) {
  val shortageCount: Int
    get() = items.count { !it.isSufficient }

  val hasShortages: Boolean
    get() = shortageCount > 0
}

object MaterialRequirementCalculator {

  /**
   * Scales a single recipe ingredient quantity to [plannedUnits] using overflow-safe
   * ceiling division matching [ProductionRepository.createBatch].
   */
  fun scaleRecipeQuantity(
    quantityRequiredBase: Long,
    plannedUnits: Int,
    yieldUnits: Int,
  ): Long {
    require(quantityRequiredBase > 0L) { "quantityRequiredBase must be > 0" }
    require(plannedUnits > 0) { "plannedUnits must be > 0" }
    require(yieldUnits > 0) { "yieldUnits must be > 0" }

    val qty = BigInteger.valueOf(quantityRequiredBase)
    val planned = BigInteger.valueOf(plannedUnits.toLong())
    val yieldBig = BigInteger.valueOf(yieldUnits.toLong())
    val scaled = qty.multiply(planned).add(yieldBig.subtract(BigInteger.ONE)).divide(yieldBig)
    return scaled.longValueExact().coerceAtLeast(1L)
  }

  fun calculateForRecipeItems(
    items: List<RecipeItemEntity>,
    yieldUnits: Int,
    plannedUnits: Int,
    materialsById: Map<Long, RawMaterialListProjection>,
  ): MaterialRequirementSummary {
    if (items.isEmpty() || yieldUnits <= 0 || plannedUnits <= 0) {
      return MaterialRequirementSummary()
    }
    var totalCostSen = 0L
    val computed =
      items.map { item ->
        val material = materialsById[item.rawMaterialId]
        val requiredBase =
          scaleRecipeQuantity(
            quantityRequiredBase = item.quantityRequiredBase,
            plannedUnits = plannedUnits,
            yieldUnits = yieldUnits,
          )
        val availableBase = material?.onHandBase ?: 0L
        val shortageBase = (requiredBase - availableBase).coerceAtLeast(0L)
        val costBasisSen = material?.referenceCostSen ?: 0L
        val costBasisQtyBase = (material?.referenceQtyBase ?: 1L).coerceAtLeast(1L)
        val lineCostSen =
          CostAllocator.allocateLineCostSen(
            quantityUsedBase = requiredBase,
            costBasisSen = costBasisSen,
            costBasisQtyBase = costBasisQtyBase,
          )
        totalCostSen = Math.addExact(totalCostSen, lineCostSen)
        MaterialRequirementItem(
          rawMaterialId = item.rawMaterialId,
          materialName = material?.name ?: "Material #${item.rawMaterialId}",
          displayUnit = item.displayUnit,
          requiredBase = requiredBase,
          availableBase = availableBase,
          shortageBase = shortageBase,
          isSufficient = shortageBase == 0L,
          estimatedCostSen = lineCostSen,
          costBasisSen = costBasisSen,
          costBasisQtyBase = costBasisQtyBase,
        )
      }
    val unitCost = CostAllocator.allocateUnitCostSen(totalCostSen, plannedUnits)
    return MaterialRequirementSummary(
      items = computed,
      totalEstimatedCostSen = totalCostSen,
      estimatedUnitCostSen = unitCost,
    )
  }

  fun calculateForManualInputs(
    inputs: List<ManualMaterialInputDraft>,
    plannedUnits: Int,
    materialsById: Map<Long, RawMaterialListProjection>,
  ): MaterialRequirementSummary {
    if (inputs.isEmpty() || plannedUnits <= 0) {
      return MaterialRequirementSummary()
    }
    var totalCostSen = 0L
    val computed =
      inputs.map { input ->
        val material = materialsById[input.rawMaterialId]
        val requiredBase = input.plannedQuantityBase.coerceAtLeast(1L)
        val availableBase = material?.onHandBase ?: 0L
        val shortageBase = (requiredBase - availableBase).coerceAtLeast(0L)
        val costBasisSen = material?.referenceCostSen ?: 0L
        val costBasisQtyBase = (material?.referenceQtyBase ?: 1L).coerceAtLeast(1L)
        val lineCostSen =
          CostAllocator.allocateLineCostSen(
            quantityUsedBase = requiredBase,
            costBasisSen = costBasisSen,
            costBasisQtyBase = costBasisQtyBase,
          )
        totalCostSen = Math.addExact(totalCostSen, lineCostSen)
        MaterialRequirementItem(
          rawMaterialId = input.rawMaterialId,
          materialName = material?.name ?: "Material #${input.rawMaterialId}",
          displayUnit = input.displayUnit,
          requiredBase = requiredBase,
          availableBase = availableBase,
          shortageBase = shortageBase,
          isSufficient = shortageBase == 0L,
          estimatedCostSen = lineCostSen,
          costBasisSen = costBasisSen,
          costBasisQtyBase = costBasisQtyBase,
        )
      }
    val unitCost = CostAllocator.allocateUnitCostSen(totalCostSen, plannedUnits)
    return MaterialRequirementSummary(
      items = computed,
      totalEstimatedCostSen = totalCostSen,
      estimatedUnitCostSen = unitCost,
    )
  }
}

object ProductionValidator {
  const val ERROR_BATCH_CODE_REQUIRED = "Batch code is required"
  const val ERROR_PLANNED_UNITS_INVALID = "Planned quantity must be a whole number greater than 0"
  const val ERROR_ACTUAL_UNITS_ZERO =
    "Completed batches require at least 1 sellable unit. For zero output, use Record Total Loss & Cancel."
  const val ERROR_ACTUAL_UNITS_INVALID = "Actual output must be a whole number greater than 0"
  const val ERROR_MANUAL_MATERIALS_REQUIRED =
    "Add at least one raw material input for a recipe-less Made-to-Order batch"
  const val ERROR_MANUAL_MATERIALS_DUPLICATE =
    "Duplicate raw material detected. Each raw material can only be listed once per batch."
  const val ERROR_QUANTITY_REQUIRED = "Quantity is required"
  const val ERROR_QUANTITY_INVALID = "Enter a valid quantity greater than 0"
  const val ERROR_NON_NEGATIVE_QUANTITY_INVALID = "Enter a valid quantity (0 or more)"
  const val ERROR_FRACTIONAL_COUNT_NOT_ALLOWED =
    "Whole numbers only for pieces, packs, and tins"
  const val ERROR_UNIT_INCOMPATIBLE =
    "Selected unit is incompatible with this raw material's dimension"
  const val ERROR_READY_STOCK_RECIPE_REQUIRED =
    "Ready Stock production batches require an active recipe version"
  const val ERROR_WASTAGE_UNITS_INVALID = "Wasted units must be a whole number greater than 0"
  const val ERROR_LOSS_INVALID = "Enter a valid non-negative RM loss amount"

  fun formatArchivedRecipeMaterialsMessage(archivedMaterialNames: List<String>): String {
    val names = archivedMaterialNames.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    return when (names.size) {
      0 ->
        "Cannot create production batch: this recipe references an archived raw material. " +
          "Restore the archived raw material before new production can proceed."
      1 -> {
        val name = names.single()
        "Cannot create production batch: recipe ingredient '$name' is archived. " +
          "Restore '$name' before new production can proceed."
      }
      else -> {
        val joined = names.joinToString(", ")
        "Cannot create production batch: recipe ingredients $joined are archived. " +
          "Restore these raw materials before new production can proceed."
      }
    }
  }

  fun normalizeOptionalText(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

  fun validateBatchCode(rawCode: String): ProductionValidationResult<String> {
    val trimmed = rawCode.trim()
    if (trimmed.isEmpty()) {
      return ProductionValidationResult.Invalid(
        field = ProductionValidationField.BATCH_CODE,
        message = ERROR_BATCH_CODE_REQUIRED,
      )
    }
    return ProductionValidationResult.Valid(trimmed)
  }

  fun validatePlannedUnits(rawInput: String): ProductionValidationResult<Int> {
    val parsed = rawInput.trim().toIntOrNull()
    if (parsed == null || parsed <= 0) {
      return ProductionValidationResult.Invalid(
        field = ProductionValidationField.PLANNED_UNITS,
        message = ERROR_PLANNED_UNITS_INVALID,
      )
    }
    return ProductionValidationResult.Valid(parsed)
  }

  fun validateActualUnitsProduced(rawInput: String): ProductionValidationResult<Int> {
    val parsed = rawInput.trim().toIntOrNull()
    if (parsed == 0) {
      return ProductionValidationResult.Invalid(
        field = ProductionValidationField.ACTUAL_UNITS,
        message = ERROR_ACTUAL_UNITS_ZERO,
      )
    }
    if (parsed == null || parsed < 0) {
      return ProductionValidationResult.Invalid(
        field = ProductionValidationField.ACTUAL_UNITS,
        message = ERROR_ACTUAL_UNITS_INVALID,
      )
    }
    return ProductionValidationResult.Valid(parsed)
  }

  fun validatePositiveMaterialQuantity(
    rawInput: String,
    unit: MeasurementUnit,
    expectedDimension: UnitDimension,
    field: ProductionValidationField = ProductionValidationField.MANUAL_MATERIALS,
  ): ProductionValidationResult<Long> {
    if (unit.dimension != expectedDimension) {
      return ProductionValidationResult.Invalid(field = field, message = ERROR_UNIT_INCOMPATIBLE)
    }
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) {
      return ProductionValidationResult.Invalid(field = field, message = ERROR_QUANTITY_REQUIRED)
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
        return ProductionValidationResult.Invalid(field = field, message = message)
      }
    if (baseUnits <= 0L) {
      return ProductionValidationResult.Invalid(field = field, message = ERROR_QUANTITY_INVALID)
    }
    return ProductionValidationResult.Valid(baseUnits)
  }

  fun validateNonNegativeMaterialQuantity(
    rawInput: String,
    unit: MeasurementUnit,
    expectedDimension: UnitDimension,
    field: ProductionValidationField = ProductionValidationField.WASTAGE_QUANTITY,
  ): ProductionValidationResult<Long> {
    if (unit.dimension != expectedDimension) {
      return ProductionValidationResult.Invalid(field = field, message = ERROR_UNIT_INCOMPATIBLE)
    }
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) {
      return ProductionValidationResult.Valid(0L)
    }
    val baseUnits =
      try {
        UnitConverter.toBaseUnitsFromDecimal(trimmed, unit)
      } catch (_: IllegalArgumentException) {
        val message =
          if (!unit.isFractionalAllowed && looksLikeFractionalNumber(trimmed)) {
            ERROR_FRACTIONAL_COUNT_NOT_ALLOWED
          } else {
            ERROR_NON_NEGATIVE_QUANTITY_INVALID
          }
        return ProductionValidationResult.Invalid(field = field, message = message)
      }
    if (baseUnits < 0L) {
      return ProductionValidationResult.Invalid(
        field = field,
        message = ERROR_NON_NEGATIVE_QUANTITY_INVALID,
      )
    }
    return ProductionValidationResult.Valid(baseUnits)
  }

  fun validateWastageUnits(rawInput: String): ProductionValidationResult<Int> {
    val parsed = rawInput.trim().toIntOrNull()
    if (parsed == null || parsed <= 0) {
      return ProductionValidationResult.Invalid(
        field = ProductionValidationField.WASTAGE_QUANTITY,
        message = ERROR_WASTAGE_UNITS_INVALID,
      )
    }
    return ProductionValidationResult.Valid(parsed)
  }

  fun validateOptionalLossRmToSen(rawRmInput: String): ProductionValidationResult<Long> {
    val trimmed = rawRmInput.trim()
    if (trimmed.isEmpty()) {
      return ProductionValidationResult.Valid(0L)
    }
    val parsed = MoneyFormatter.parseRmToSen(trimmed)
    if (parsed == null || parsed < 0L) {
      return ProductionValidationResult.Invalid(
        field = ProductionValidationField.WASTAGE_LOSS,
        message = ERROR_LOSS_INVALID,
      )
    }
    return ProductionValidationResult.Valid(parsed)
  }

  fun validateManualMaterialInputs(
    inputs: List<ManualMaterialInputDraft>
  ): ProductionValidationResult<List<ManualMaterialInputDraft>> {
    if (inputs.isEmpty()) {
      return ProductionValidationResult.Invalid(
        field = ProductionValidationField.MANUAL_MATERIALS,
        message = ERROR_MANUAL_MATERIALS_REQUIRED,
      )
    }
    if (inputs.map { it.rawMaterialId }.toSet().size != inputs.size) {
      return ProductionValidationResult.Invalid(
        field = ProductionValidationField.MANUAL_MATERIALS,
        message = ERROR_MANUAL_MATERIALS_DUPLICATE,
      )
    }
    if (inputs.any { it.plannedQuantityBase <= 0L }) {
      return ProductionValidationResult.Invalid(
        field = ProductionValidationField.MANUAL_MATERIALS,
        message = ERROR_QUANTITY_INVALID,
      )
    }
    return ProductionValidationResult.Valid(inputs)
  }

  fun formatWastageReason(reasonOption: WastageReasonOption, optionalNote: String?): String {
    val cleanNote = normalizeOptionalText(optionalNote)
    return if (cleanNote != null) {
      "${reasonOption.label} — $cleanNote"
    } else {
      reasonOption.label
    }
  }

  fun formatBatchCode(dateEpochMs: Long, sequenceNumber: Int): String {
    val formatter = SimpleDateFormat("yyyyMMdd", Locale.US)
    val dateToken = formatter.format(Date(dateEpochMs))
    val seq = sequenceNumber.coerceAtLeast(1).toString().padStart(3, '0')
    return "PB-$dateToken-$seq"
  }

  fun formatTotalLossNotes(existingNotes: String?, reasonText: String): String {
    val entry = "[Total Loss] $reasonText"
    val existing = normalizeOptionalText(existingNotes)
    return if (existing == null) entry else "$existing\n$entry"
  }

  fun formatInsufficientFinishedStockMessage(
    variantLabel: String,
    requestedUnits: Int,
    availableUnits: Int,
    physicalUnits: Int,
    reservedUnits: Int,
  ): String {
    return "Insufficient available finished stock for $variantLabel: requested $requestedUnits units, " +
      "but only $availableUnits unreserved units are available (Physical: $physicalUnits, Reserved: $reservedUnits)."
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
