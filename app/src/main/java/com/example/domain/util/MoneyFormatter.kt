package com.example.domain.util

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

object MoneyFormatter {
  fun formatSen(sen: Long, includePrefix: Boolean = true): String {
    val isNegative = sen < 0L
    val absSen = if (sen == Long.MIN_VALUE) Long.MAX_VALUE else abs(sen)
    val ringgit = absSen / 100L
    val senPart = (absSen % 100L).toInt()
    val ringgitFormatted = formatGroupedInteger(ringgit)
    val senFormatted = senPart.toString().padStart(2, '0')
    val sign = if (isNegative) "-" else ""
    val prefix = if (includePrefix) "RM " else ""
    return "$sign$prefix$ringgitFormatted.$senFormatted"
  }

  fun parseRmToSen(rawInput: String): Long? {
    val cleaned = rawInput.trim().removePrefix("RM").removePrefix("rm").replace(",", "").trim()
    if (cleaned.isEmpty()) return null
    return try {
      val decimal = BigDecimal(cleaned)
      if (decimal.scale() > 2) return null
      decimal.movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact()
    } catch (_: Exception) {
      null
    }
  }

  private fun formatGroupedInteger(value: Long): String {
    val digits = value.toString()
    if (digits.length <= 3) return digits
    val sb = StringBuilder(digits.length + digits.length / 3)
    var count = 0
    for (i in digits.length - 1 downTo 0) {
      sb.append(digits[i])
      count++
      if (count % 3 == 0 && i > 0) {
        sb.append(',')
      }
    }
    return sb.reverse().toString()
  }
}
