package com.example

import com.example.data.local.entity.RecipeItemEntity
import com.example.data.local.model.RawMaterialListProjection
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.UnitDimension
import com.example.domain.validation.ManualMaterialInputDraft
import com.example.domain.validation.MaterialRequirementCalculator
import com.example.domain.validation.ProductionValidationField
import com.example.domain.validation.ProductionValidationResult
import com.example.domain.validation.ProductionValidator
import com.example.domain.validation.RecipeValidationField
import com.example.domain.validation.RecipeValidationResult
import com.example.domain.validation.RecipeValidator
import com.example.domain.validation.WastageReasonOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductionDomainUnitTest {

  @Test
  fun recipeValidatorValidatesNameYieldWeightAndIngredients() {
    assertTrue(RecipeValidator.validateName("  Classic Ganache  ") is RecipeValidationResult.Valid)
    val emptyName = RecipeValidator.validateName("   ")
    assertTrue(emptyName is RecipeValidationResult.Invalid)
    assertEquals(RecipeValidationField.NAME, (emptyName as RecipeValidationResult.Invalid).field)

    assertEquals(4, (RecipeValidator.validateYieldUnits("4") as RecipeValidationResult.Valid).value)
    assertTrue(RecipeValidator.validateYieldUnits("0") is RecipeValidationResult.Invalid)
    assertTrue(RecipeValidator.validateYieldUnits("-2") is RecipeValidationResult.Invalid)

    assertNull((RecipeValidator.validateOptionalYieldWeightGrams("") as RecipeValidationResult.Valid).value)
    assertEquals(
      500,
      (RecipeValidator.validateOptionalYieldWeightGrams("500") as RecipeValidationResult.Valid).value,
    )
    assertTrue(RecipeValidator.validateOptionalYieldWeightGrams("0") is RecipeValidationResult.Invalid)

    assertTrue(RecipeValidator.validateNoDuplicateMaterials(listOf(1L, 2L, 3L)) is RecipeValidationResult.Valid)
    assertTrue(RecipeValidator.validateNoDuplicateMaterials(emptyList()) is RecipeValidationResult.Invalid)
    val dup = RecipeValidator.validateNoDuplicateMaterials(listOf(1L, 2L, 1L))
    assertTrue(dup is RecipeValidationResult.Invalid)
    assertEquals(RecipeValidator.ERROR_DUPLICATE_INGREDIENT, (dup as RecipeValidationResult.Invalid).message)
  }

  @Test
  fun recipeValidatorEnforcesDimensionCompatibilityAndCountFractions() {
    val okMass =
      RecipeValidator.validateIngredientQuantity(
        rawInput = "250.5",
        unit = MeasurementUnit.G,
        expectedDimension = UnitDimension.MASS,
      )
    assertTrue(okMass is RecipeValidationResult.Valid)
    assertEquals(250_500L, (okMass as RecipeValidationResult.Valid).value)

    val mismatch =
      RecipeValidator.validateIngredientQuantity(
        rawInput = "100",
        unit = MeasurementUnit.ML,
        expectedDimension = UnitDimension.MASS,
      )
    assertTrue(mismatch is RecipeValidationResult.Invalid)
    assertEquals(RecipeValidator.ERROR_UNIT_INCOMPATIBLE, (mismatch as RecipeValidationResult.Invalid).message)

    val fractionalPack =
      RecipeValidator.validateIngredientQuantity(
        rawInput = "1.5",
        unit = MeasurementUnit.PACK,
        expectedDimension = UnitDimension.PACK,
      )
    assertTrue(fractionalPack is RecipeValidationResult.Invalid)
    assertEquals(
      RecipeValidator.ERROR_FRACTIONAL_COUNT_NOT_ALLOWED,
      (fractionalPack as RecipeValidationResult.Invalid).message,
    )
  }

  @Test
  fun materialRequirementCalculatorScalesRecipeWithCeilingAndComputesShortagesAndCost() {
    // 250g butter per yield of 3 units -> for 4 planned units: ceil(250_000 * 4 / 3) = 333_334 mg
    assertEquals(
      333_334L,
      MaterialRequirementCalculator.scaleRecipeQuantity(
        quantityRequiredBase = 250_000L,
        plannedUnits = 4,
        yieldUnits = 3,
      ),
    )

    val butter =
      RawMaterialListProjection(
        rawMaterialId = 10L,
        name = "Pure Butter",
        category = "Dairy",
        dimension = UnitDimension.MASS,
        displayUnit = MeasurementUnit.G,
        reorderThresholdBase = 200_000L,
        referenceCostSen = 2_000L, // RM 20.00 per 1 kg
        referenceQtyBase = 1_000_000L,
        defaultSupplierId = null,
        defaultSupplierName = null,
        isActive = true,
        createdAt = 1L,
        updatedAt = 1L,
        onHandBase = 500_000L, // 500g available
        movementCount = 1,
      )
    val biscuits =
      RawMaterialListProjection(
        rawMaterialId = 11L,
        name = "Marie Biscuits",
        category = "Dry",
        dimension = UnitDimension.PACK,
        displayUnit = MeasurementUnit.PACK,
        reorderThresholdBase = 2L,
        referenceCostSen = 450L, // RM 4.50 per 1 pack
        referenceQtyBase = 1L,
        defaultSupplierId = null,
        defaultSupplierName = null,
        isActive = true,
        createdAt = 1L,
        updatedAt = 1L,
        onHandBase = 2L, // 2 packs available
        movementCount = 1,
      )

    val summary =
      MaterialRequirementCalculator.calculateForRecipeItems(
        items =
          listOf(
            RecipeItemEntity(1L, 100L, 10L, 250_000L, MeasurementUnit.G, null),
            RecipeItemEntity(2L, 100L, 11L, 2L, MeasurementUnit.PACK, null),
          ),
        yieldUnits = 2,
        plannedUnits = 4,
        materialsById = mapOf(10L to butter, 11L to biscuits),
      )

    assertEquals(2, summary.items.size)
    // Butter needs 500g, 500g available -> sufficient, cost RM 10.00 (1000 sen)
    assertTrue(summary.items[0].isSufficient)
    assertEquals(500_000L, summary.items[0].requiredBase)
    assertEquals(0L, summary.items[0].shortageBase)
    assertEquals(1_000L, summary.items[0].estimatedCostSen)

    // Biscuits need 4 packs, 2 available -> short 2 packs, cost RM 18.00 (1800 sen)
    assertFalse(summary.items[1].isSufficient)
    assertEquals(4L, summary.items[1].requiredBase)
    assertEquals(2L, summary.items[1].shortageBase)
    assertEquals(1_800L, summary.items[1].estimatedCostSen)

    assertTrue(summary.hasShortages)
    assertEquals(1, summary.shortageCount)
    assertEquals(2_800L, summary.totalEstimatedCostSen)
    assertEquals(700L, summary.estimatedUnitCostSen)
  }

  @Test
  fun materialRequirementCalculatorComputesManualInputsCorrectly() {
    val milo =
      RawMaterialListProjection(
        rawMaterialId = 20L,
        name = "Milo Powder",
        category = "Dry",
        dimension = UnitDimension.MASS,
        displayUnit = MeasurementUnit.G,
        reorderThresholdBase = 100_000L,
        referenceCostSen = 1_500L,
        referenceQtyBase = 500_000L,
        defaultSupplierId = null,
        defaultSupplierName = null,
        isActive = true,
        createdAt = 1L,
        updatedAt = 1L,
        onHandBase = 200_000L,
        movementCount = 1,
      )
    val summary =
      MaterialRequirementCalculator.calculateForManualInputs(
        inputs = listOf(ManualMaterialInputDraft(20L, 250_000L, MeasurementUnit.G)),
        plannedUnits = 5,
        materialsById = mapOf(20L to milo),
      )
    assertEquals(1, summary.items.size)
    assertTrue(summary.hasShortages)
    assertEquals(50_000L, summary.items[0].shortageBase)
    assertEquals(750L, summary.totalEstimatedCostSen)
    assertEquals(150L, summary.estimatedUnitCostSen)
  }

  @Test
  fun productionValidatorGuardsActualOutputManualMaterialsAndWastageFormatting() {
    val zeroUnits = ProductionValidator.validateActualUnitsProduced("0")
    assertTrue(zeroUnits is ProductionValidationResult.Invalid)
    assertEquals(
      ProductionValidator.ERROR_ACTUAL_UNITS_ZERO,
      (zeroUnits as ProductionValidationResult.Invalid).message,
    )

    assertEquals(
      3,
      (ProductionValidator.validateActualUnitsProduced("3") as ProductionValidationResult.Valid).value,
    )

    val emptyManual = ProductionValidator.validateManualMaterialInputs(emptyList())
    assertTrue(emptyManual is ProductionValidationResult.Invalid)
    assertEquals(
      ProductionValidationField.MANUAL_MATERIALS,
      (emptyManual as ProductionValidationResult.Invalid).field,
    )

    val duplicateManual =
      ProductionValidator.validateManualMaterialInputs(
        listOf(
          ManualMaterialInputDraft(1L, 100_000L, MeasurementUnit.G),
          ManualMaterialInputDraft(1L, 200_000L, MeasurementUnit.G),
        )
      )
    assertTrue(duplicateManual is ProductionValidationResult.Invalid)
    assertEquals(
      ProductionValidator.ERROR_MANUAL_MATERIALS_DUPLICATE,
      (duplicateManual as ProductionValidationResult.Invalid).message,
    )

    assertEquals(
      "Burnt — Top layer scorched",
      ProductionValidator.formatWastageReason(WastageReasonOption.BURNT, "  Top layer scorched "),
    )
    assertEquals(
      "Damaged",
      ProductionValidator.formatWastageReason(WastageReasonOption.DAMAGED, "   "),
    )
    assertEquals(
      "[Total Loss] Burnt — Oven fault",
      ProductionValidator.formatTotalLossNotes(null, "Burnt — Oven fault"),
    )
  }
}
