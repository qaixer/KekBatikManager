package com.example.domain.util

import java.math.BigInteger

object CostAllocator {

  /**
   * Allocates bulk purchase/reference cost to a specific ingredient usage quantity using
   * overflow-safe BigInteger arithmetic and consistent HALF_UP rounding to integer Malaysian sen.
   */
  fun allocateLineCostSen(
    quantityUsedBase: Long,
    costBasisSen: Long,
    costBasisQtyBase: Long,
  ): Long {
    require(quantityUsedBase >= 0L) { "quantityUsedBase must be >= 0" }
    require(costBasisSen >= 0L) { "costBasisSen must be >= 0" }
    require(costBasisQtyBase > 0L) { "costBasisQtyBase must be > 0" }

    if (quantityUsedBase == 0L || costBasisSen == 0L) return 0L

    val numerator = BigInteger.valueOf(quantityUsedBase).multiply(BigInteger.valueOf(costBasisSen))
    val denominator = BigInteger.valueOf(costBasisQtyBase)
    val two = BigInteger.valueOf(2L)
    val rounded = numerator.multiply(two).add(denominator).divide(denominator.multiply(two))
    return rounded.longValueExact()
  }

  /**
   * Computes per-unit cost in integer sen with HALF_UP rounding for reporting displays.
   */
  fun allocateUnitCostSen(totalCostSen: Long, unitsProduced: Int): Long {
    require(totalCostSen >= 0L) { "totalCostSen must be >= 0" }
    require(unitsProduced > 0) { "unitsProduced must be > 0" }

    if (totalCostSen == 0L) return 0L
    val numerator = BigInteger.valueOf(totalCostSen)
    val denominator = BigInteger.valueOf(unitsProduced.toLong())
    val two = BigInteger.valueOf(2L)
    return numerator.multiply(two).add(denominator).divide(denominator.multiply(two)).longValueExact()
  }
}
