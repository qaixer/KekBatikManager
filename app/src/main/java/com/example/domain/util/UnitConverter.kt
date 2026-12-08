package com.example.domain.util

import com.example.domain.model.MeasurementUnit
import com.example.domain.model.UnitDimension
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

object UnitConverter {

  fun areCompatible(first: MeasurementUnit, second: MeasurementUnit): Boolean =
    first.dimension == second.dimension

  fun toBaseUnits(quantity: Long, unit: MeasurementUnit): Long {
    require(quantity >= 0L) { "Quantity cannot be negative" }
    return Math.multiplyExact(quantity, unit.factorToBase)
  }

  fun toBaseUnitsFromDecimal(quantityText: String, unit: MeasurementUnit): Long {
    val decimal =
      try {
        BigDecimal(quantityText.trim())
      } catch (e: NumberFormatException) {
        throw IllegalArgumentException("Invalid numeric quantity: '$quantityText'", e)
      }
    require(decimal >= BigDecimal.ZERO) { "Quantity cannot be negative" }
    if (!unit.isFractionalAllowed && decimal.stripTrailingZeros().scale() > 0) {
      throw IllegalArgumentException(
        "Unit '${unit.symbol}' does not allow fractional values: '$quantityText'"
      )
    }
    val scaled = decimal.multiply(BigDecimal.valueOf(unit.factorToBase))
    return try {
      scaled.setScale(0, RoundingMode.UNNECESSARY).longValueExact()
    } catch (e: ArithmeticException) {
      throw IllegalArgumentException(
        "Quantity '$quantityText ${unit.symbol}' exceeds canonical unit precision",
        e,
      )
    }
  }

  fun convert(amount: Long, from: MeasurementUnit, to: MeasurementUnit): Long {
    require(from.dimension == to.dimension) {
      "Incompatible unit conversion from ${from.symbol} (${from.dimension}) to ${to.symbol} (${to.dimension})"
    }
    if (from == to) return amount
    val baseAmount = BigInteger.valueOf(amount).multiply(BigInteger.valueOf(from.factorToBase))
    val targetFactor = BigInteger.valueOf(to.factorToBase)
    val (quotient, remainder) = baseAmount.divideAndRemainder(targetFactor)
    require(remainder == BigInteger.ZERO) {
      "Lossy conversion from $amount ${from.symbol} to ${to.symbol}"
    }
    return quotient.longValueExact()
  }

  fun formatBaseQuantity(baseQuantity: Long, displayUnit: MeasurementUnit): String {
    val prefix = if (baseQuantity < 0L) "-" else ""
    val absQty = if (baseQuantity == Long.MIN_VALUE) BigDecimal.valueOf(Long.MAX_VALUE) else BigDecimal.valueOf(kotlin.math.abs(baseQuantity))
    val display =
      when (displayUnit.dimension) {
        UnitDimension.MASS,
        UnitDimension.VOLUME ->
          absQty
            .divide(BigDecimal.valueOf(displayUnit.factorToBase), 3, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
        UnitDimension.PIECE,
        UnitDimension.PACK,
        UnitDimension.TIN -> absQty.toBigInteger().toString()
      }
    return "$prefix$display ${displayUnit.symbol}"
  }
}
