package com.example

import com.example.domain.model.MeasurementUnit
import com.example.domain.util.CostAllocator
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.UnitConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainUtilitiesTest {

  @Test
  fun moneyFormatterFormatsAndParsesExactSen() {
    assertEquals("RM 0.00", MoneyFormatter.formatSen(0L))
    assertEquals("RM 25.50", MoneyFormatter.formatSen(2550L))
    assertEquals("RM 1,234.05", MoneyFormatter.formatSen(123405L))
    assertEquals("-RM 12.50", MoneyFormatter.formatSen(-1250L))

    assertEquals(2550L, MoneyFormatter.parseRmToSen("25.50"))
    assertEquals(2550L, MoneyFormatter.parseRmToSen("RM 25.5"))
    assertEquals(123400L, MoneyFormatter.parseRmToSen("1,234"))
    assertNull(MoneyFormatter.parseRmToSen("12.345"))
  }

  @Test
  fun unitConverterNormalizesMassAndVolumeAndRejectsIncompatibleUnits() {
    assertEquals(500L, UnitConverter.toBaseUnitsFromDecimal("0.5", MeasurementUnit.G))
    assertEquals(1_250_000L, UnitConverter.toBaseUnitsFromDecimal("1.25", MeasurementUnit.KG))
    assertEquals(500L, UnitConverter.toBaseUnitsFromDecimal("0.5", MeasurementUnit.ML))
    assertEquals(1_500_000L, UnitConverter.toBaseUnitsFromDecimal("1.5", MeasurementUnit.L))
    assertEquals(3L, UnitConverter.toBaseUnitsFromDecimal("3", MeasurementUnit.PCS))
    assertEquals(2L, UnitConverter.toBaseUnitsFromDecimal("2", MeasurementUnit.PACK))
    assertEquals(4L, UnitConverter.toBaseUnitsFromDecimal("4", MeasurementUnit.TIN))

    assertEquals(2_500_000L, UnitConverter.convert(2_500L, MeasurementUnit.G, MeasurementUnit.MG))
    assertEquals(2L, UnitConverter.convert(2_000_000L, MeasurementUnit.UL, MeasurementUnit.L))

    assertFalse(UnitConverter.areCompatible(MeasurementUnit.KG, MeasurementUnit.L))
    assertFalse(UnitConverter.areCompatible(MeasurementUnit.PCS, MeasurementUnit.PACK))
    assertFalse(UnitConverter.areCompatible(MeasurementUnit.PACK, MeasurementUnit.TIN))
    assertTrue(UnitConverter.areCompatible(MeasurementUnit.G, MeasurementUnit.KG))

    assertThrows(IllegalArgumentException::class.java) {
      UnitConverter.convert(1L, MeasurementUnit.KG, MeasurementUnit.L)
    }
    assertThrows(IllegalArgumentException::class.java) {
      UnitConverter.convert(1L, MeasurementUnit.PACK, MeasurementUnit.PCS)
    }
    assertThrows(IllegalArgumentException::class.java) {
      UnitConverter.convert(1L, MeasurementUnit.TIN, MeasurementUnit.G)
    }
    assertThrows(IllegalArgumentException::class.java) {
      UnitConverter.toBaseUnitsFromDecimal("0.5", MeasurementUnit.PCS)
    }
  }

  @Test
  fun costAllocatorUsesOverflowSafeBigIntegerHalfUpRounding() {
    // 350g (350,000 mg) of Milo at RM22.50 (2250 sen) per 1kg (1,000,000 mg) = 787.5 -> 788 sen
    val miloCost =
      CostAllocator.allocateLineCostSen(
        quantityUsedBase = 350_000L,
        costBasisSen = 2_250L,
        costBasisQtyBase = 1_000_000L,
      )
    assertEquals(788L, miloCost)

    // Large quantities that would overflow standard 64-bit Long (10^13 * 10^8 > Long.MAX_VALUE)
    val hugeCost =
      CostAllocator.allocateLineCostSen(
        quantityUsedBase = 10_000_000_000_000L,
        costBasisSen = 500_000_000L,
        costBasisQtyBase = 10_000_000_000_000L,
      )
    assertEquals(500_000_000L, hugeCost)

    assertEquals(333L, CostAllocator.allocateUnitCostSen(totalCostSen = 1_000L, unitsProduced = 3))
    assertEquals(501L, CostAllocator.allocateUnitCostSen(totalCostSen = 1_001L, unitsProduced = 2))
  }
}
