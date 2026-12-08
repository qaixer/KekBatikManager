package com.example

import com.example.domain.validation.ProductValidationField
import com.example.domain.validation.ProductValidator
import com.example.domain.validation.ValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductValidatorUnitTest {

  @Test
  fun validatesProductNameAndOptionalText() {
    val valid = ProductValidator.validateProductName("  Kek Batik Classic  ")
    assertEquals(ValidationResult.Valid("Kek Batik Classic"), valid)

    val blank = ProductValidator.validateProductName("   ")
    assertTrue(blank is ValidationResult.Invalid)
    assertEquals(ProductValidationField.PRODUCT_NAME, (blank as ValidationResult.Invalid).field)

    assertNull(ProductValidator.normalizeOptionalText(null))
    assertNull(ProductValidator.normalizeOptionalText("   "))
    assertEquals("Signature", ProductValidator.normalizeOptionalText("  Signature  "))
  }

  @Test
  fun parsesSellingPriceAsExactLongSenAndRejectsZeroNegativeOrMalformed() {
    assertEquals(ValidationResult.Valid(1L), ProductValidator.validateSellingPriceInput("0.01"))
    assertEquals(ValidationResult.Valid(2850L), ProductValidator.validateSellingPriceInput("28.50"))
    assertEquals(ValidationResult.Valid(2850L), ProductValidator.validateSellingPriceInput("RM 28.5"))
    assertEquals(
      ValidationResult.Valid(123405L),
      ProductValidator.validateSellingPriceInput("1,234.05"),
    )

    val zeroCases = listOf("0", "0.00", "RM 0.00", "0.0")
    zeroCases.forEach { input ->
      val result = ProductValidator.validateSellingPriceInput(input)
      assertTrue("Expected zero input '$input' to be invalid", result is ValidationResult.Invalid)
      val invalid = result as ValidationResult.Invalid
      assertEquals(ProductValidationField.SELLING_PRICE, invalid.field)
      assertEquals(ProductValidator.ERROR_PRICE_MUST_BE_POSITIVE, invalid.message)
    }

    val negative = ProductValidator.validateSellingPriceInput("-15.00")
    assertTrue(negative is ValidationResult.Invalid)
    assertEquals(
      ProductValidator.ERROR_PRICE_MUST_BE_POSITIVE,
      (negative as ValidationResult.Invalid).message,
    )

    val malformedCases = listOf("", "   ", "abc", "12.345", "RM ")
    malformedCases.forEach { input ->
      val result = ProductValidator.validateSellingPriceInput(input)
      assertTrue("Expected malformed '$input' to be invalid", result is ValidationResult.Invalid)
      val invalid = result as ValidationResult.Invalid
      assertEquals(ProductValidationField.SELLING_PRICE, invalid.field)
      assertEquals(ProductValidator.ERROR_PRICE_FORMAT_INVALID, invalid.message)
    }

    assertTrue(ProductValidator.validateSellingPriceSen(0L) is ValidationResult.Invalid)
    assertTrue(ProductValidator.validateSellingPriceSen(-100L) is ValidationResult.Invalid)
    assertEquals(ValidationResult.Valid(1500L), ProductValidator.validateSellingPriceSen(1500L))
  }

  @Test
  fun detectsCaseInsensitiveAndWhitespaceTrimmedDuplicateVariantNames() {
    val existing = listOf("Small 250g", "Medium 500g", "Whole 1kg")

    assertTrue(ProductValidator.isDuplicateVariantName("medium 500g", existing))
    assertTrue(ProductValidator.isDuplicateVariantName("  MEDIUM 500G  ", existing))
    assertTrue(ProductValidator.isDuplicateVariantName("SMALL 250g", existing))
    assertFalse(ProductValidator.isDuplicateVariantName("Large 750g", existing))
    assertFalse(ProductValidator.isDuplicateVariantName("   ", existing))

    val blankVariant = ProductValidator.validateVariantName("  ")
    assertTrue(blankVariant is ValidationResult.Invalid)
    assertEquals(
      ProductValidationField.VARIANT_NAME,
      (blankVariant as ValidationResult.Invalid).field,
    )
  }

  @Test
  fun validatesOptionalWeightAndOptionalSku() {
    assertEquals(ValidationResult.Valid(null), ProductValidator.validateOptionalWeightInput(""))
    assertEquals(ValidationResult.Valid(null), ProductValidator.validateOptionalWeightInput("   "))
    assertEquals(ValidationResult.Valid(500), ProductValidator.validateOptionalWeightInput(" 500 "))

    listOf("0", "-250", "12.5", "abc").forEach { badWeight ->
      val result = ProductValidator.validateOptionalWeightInput(badWeight)
      assertTrue("Expected '$badWeight' to fail weight check", result is ValidationResult.Invalid)
      assertEquals(ProductValidationField.WEIGHT_GRAMS, (result as ValidationResult.Invalid).field)
    }

    assertNull(ProductValidator.normalizeOptionalSku(null))
    assertNull(ProductValidator.normalizeOptionalSku(""))
    assertNull(ProductValidator.normalizeOptionalSku("   "))
    assertEquals("KB-CLS-500", ProductValidator.normalizeOptionalSku("  KB-CLS-500  "))
  }
}
