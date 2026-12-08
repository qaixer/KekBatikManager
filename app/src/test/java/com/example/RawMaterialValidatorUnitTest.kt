package com.example

import com.example.data.local.entity.RawMaterialEntity
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.UnitDimension
import com.example.domain.util.UnitConverter
import com.example.domain.validation.RawMaterialValidationField
import com.example.domain.validation.RawMaterialValidationResult
import com.example.domain.validation.RawMaterialValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RawMaterialValidatorUnitTest {

  @Test
  fun validateNameTrimsWhitespaceAndRejectsBlank() {
    val blank = RawMaterialValidator.validateName("   ")
    assertTrue(blank is RawMaterialValidationResult.Invalid)
    assertEquals(RawMaterialValidationField.NAME, (blank as RawMaterialValidationResult.Invalid).field)
    assertEquals(RawMaterialValidator.ERROR_NAME_REQUIRED, blank.message)

    assertEquals(
      RawMaterialValidationResult.Valid("Pure Butter"),
      RawMaterialValidator.validateName("  Pure Butter  "),
    )
  }

  @Test
  fun validateReorderThresholdRespectsZeroDecimalsAndWholeCountUnits() {
    assertEquals(
      RawMaterialValidationResult.Valid(0L),
      RawMaterialValidator.validateReorderThreshold("0", MeasurementUnit.KG),
    )
    assertEquals(
      RawMaterialValidationResult.Valid(1_500_000L),
      RawMaterialValidator.validateReorderThreshold("1.5", MeasurementUnit.KG),
    )
    assertEquals(
      RawMaterialValidationResult.Valid(250_000L),
      RawMaterialValidator.validateReorderThreshold("250", MeasurementUnit.G),
    )
    assertEquals(
      RawMaterialValidationResult.Valid(5L),
      RawMaterialValidator.validateReorderThreshold("5", MeasurementUnit.TIN),
    )

    val blank = RawMaterialValidator.validateReorderThreshold("  ", MeasurementUnit.KG)
    assertTrue(blank is RawMaterialValidationResult.Invalid)
    assertEquals(
      RawMaterialValidationField.REORDER_THRESHOLD,
      (blank as RawMaterialValidationResult.Invalid).field,
    )

    val negative = RawMaterialValidator.validateReorderThreshold("-1", MeasurementUnit.KG)
    assertTrue(negative is RawMaterialValidationResult.Invalid)

    val fractionalTin = RawMaterialValidator.validateReorderThreshold("2.5", MeasurementUnit.TIN)
    assertTrue(fractionalTin is RawMaterialValidationResult.Invalid)
    assertEquals(
      RawMaterialValidator.ERROR_FRACTIONAL_COUNT_NOT_ALLOWED,
      (fractionalTin as RawMaterialValidationResult.Invalid).message,
    )
  }

  @Test
  fun validatePositiveQuantityAndUnitConverterEdgeCases() {
    assertEquals(
      RawMaterialValidationResult.Valid(1_000L),
      RawMaterialValidator.validatePositiveQuantity("0.001", MeasurementUnit.KG),
    )
    assertEquals(
      RawMaterialValidationResult.Valid(1_000L),
      RawMaterialValidator.validatePositiveQuantity("1", MeasurementUnit.G),
    )
    assertEquals(
      RawMaterialValidationResult.Valid(1_500_000L),
      RawMaterialValidator.validatePositiveQuantity("1.5", MeasurementUnit.L),
    )

    listOf("", "   ", "0", "0.00", "-2").forEach { bad ->
      val res = RawMaterialValidator.validatePositiveQuantity(bad, MeasurementUnit.KG)
      assertTrue("Expected invalid for '$bad'", res is RawMaterialValidationResult.Invalid)
    }

    val fractionalPack = RawMaterialValidator.validatePositiveQuantity("1.5", MeasurementUnit.PACK)
    assertTrue(fractionalPack is RawMaterialValidationResult.Invalid)
    assertEquals(
      RawMaterialValidator.ERROR_FRACTIONAL_COUNT_NOT_ALLOWED,
      (fractionalPack as RawMaterialValidationResult.Invalid).message,
    )

    val excessPrecision = RawMaterialValidator.validatePositiveQuantity("0.5", MeasurementUnit.MG)
    assertTrue(excessPrecision is RawMaterialValidationResult.Invalid)

    assertFalse(UnitConverter.areCompatible(MeasurementUnit.KG, MeasurementUnit.L))
    assertTrue(UnitConverter.areCompatible(MeasurementUnit.KG, MeasurementUnit.G))
    assertEquals("0.001 kg", UnitConverter.formatBaseQuantity(1_000L, MeasurementUnit.KG))
    assertEquals("3 tin", UnitConverter.formatBaseQuantity(3L, MeasurementUnit.TIN))
  }

  @Test
  fun validateReferenceCostBasisAndInsufficientStockFormatting() {
    assertEquals(
      RawMaterialValidationResult.Valid(0L to MeasurementUnit.KG.factorToBase),
      RawMaterialValidator.validateReferenceBasis("", "", MeasurementUnit.KG),
    )
    assertEquals(
      RawMaterialValidationResult.Valid(3_550L to 1_000_000L),
      RawMaterialValidator.validateReferenceBasis("35.50", "1", MeasurementUnit.KG),
    )

    val negativeCost = RawMaterialValidator.validateReferenceBasis("-5.00", "1", MeasurementUnit.KG)
    assertTrue(negativeCost is RawMaterialValidationResult.Invalid)
    assertEquals(
      RawMaterialValidationField.REFERENCE_COST,
      (negativeCost as RawMaterialValidationResult.Invalid).field,
    )

    val zeroRefQty = RawMaterialValidator.validateReferenceBasis("12.00", "0", MeasurementUnit.KG)
    assertTrue(zeroRefQty is RawMaterialValidationResult.Invalid)
    assertEquals(
      RawMaterialValidationField.REFERENCE_QTY,
      (zeroRefQty as RawMaterialValidationResult.Invalid).field,
    )

    val msg =
      RawMaterialValidator.formatInsufficientStockMessage(
        materialName = "Pure Butter",
        requestedBase = 7_000_000L,
        requestedUnit = MeasurementUnit.KG,
        availableBase = 5_000_000L,
        displayUnit = MeasurementUnit.KG,
      )
    assertEquals(
      "Insufficient stock for Pure Butter: requested 7 kg, but only 5 kg is available.",
      msg,
    )
  }

  @Test
  fun duplicateNameMatchesAreCaseInsensitiveAndExcludeSelf() {
    val existing =
      listOf(
        RawMaterialEntity(
          id = 1L,
          name = "Marie Biscuits",
          category = "Dry Goods",
          dimension = UnitDimension.PACK,
          displayUnit = MeasurementUnit.PACK,
          reorderThresholdBase = 5L,
          referenceCostSen = 450L,
          referenceQtyBase = 1L,
          defaultSupplierId = null,
          isActive = true,
          createdAt = 1L,
          updatedAt = 1L,
        ),
        RawMaterialEntity(
          id = 2L,
          name = "Pure Butter",
          category = "Dairy",
          dimension = UnitDimension.MASS,
          displayUnit = MeasurementUnit.KG,
          reorderThresholdBase = 2_000_000L,
          referenceCostSen = 3_500L,
          referenceQtyBase = 1_000_000L,
          defaultSupplierId = null,
          isActive = false,
          createdAt = 2L,
          updatedAt = 2L,
        ),
      )

    val matches = RawMaterialValidator.findDuplicateNameMatches("  pure butter ", existing)
    assertEquals(listOf(2L), matches.map { it.id })

    val selfExcluded =
      RawMaterialValidator.findDuplicateNameMatches(
        candidateName = "Pure Butter",
        existingMaterials = existing,
        excludeMaterialId = 2L,
      )
    assertTrue(selfExcluded.isEmpty())
  }
}
