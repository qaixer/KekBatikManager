package com.example

import com.example.data.local.entity.SupplierEntity
import com.example.domain.util.CountrySelection
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.util.WhatsAppLinkBuilder
import com.example.domain.validation.SupplierDuplicateMatchReason
import com.example.domain.validation.SupplierValidationField
import com.example.domain.validation.SupplierValidationResult
import com.example.domain.validation.SupplierValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SupplierDomainUnitTest {

  @Test
  fun supplierNameAndPrimaryPhoneValidationRejectInvalidInputs() {
    val blankName = SupplierValidator.validateName("   ")
    assertTrue(blankName is SupplierValidationResult.Invalid)
    assertEquals(SupplierValidationField.NAME, (blankName as SupplierValidationResult.Invalid).field)
    assertEquals(SupplierValidationResult.Valid("Harmoni Bakery Supply"), SupplierValidator.validateName("  Harmoni Bakery Supply  "))

    // Required blank primary phone
    val blankPhone = SupplierValidator.validatePrimaryPhone("  ")
    assertTrue(blankPhone is SupplierValidationResult.Invalid)
    assertEquals(SupplierValidationField.PRIMARY_PHONE, (blankPhone as SupplierValidationResult.Invalid).field)

    // Required invalid test cases: +60ABC123, +600123456789, insufficient digits, missing/invalid country code
    val invalidInputs =
      listOf(
        "+60ABC123" to PhoneNumberNormalizer.DEFAULT_COUNTRY,
        "+600123456789" to PhoneNumberNormalizer.DEFAULT_COUNTRY,
        "+60 0123456789" to PhoneNumberNormalizer.DEFAULT_COUNTRY,
        "0060 0123456789" to PhoneNumberNormalizer.DEFAULT_COUNTRY,
        "01234" to PhoneNumberNormalizer.DEFAULT_COUNTRY,
        "012345" to PhoneNumberNormalizer.DEFAULT_COUNTRY,
        "+6012345" to PhoneNumberNormalizer.DEFAULT_COUNTRY,
        "+123456" to CountrySelection.OtherInternational,
        "0123456789" to CountrySelection.OtherInternational,
        "+0123456789" to PhoneNumberNormalizer.DEFAULT_COUNTRY,
        "91234567" to null,
      )
    invalidInputs.forEach { (raw, country) ->
      val result = SupplierValidator.validatePrimaryPhone(raw, country)
      assertTrue("Expected invalid primary phone for '$raw' ($country) but got $result", result is SupplierValidationResult.Invalid)
      assertEquals(SupplierValidationField.PRIMARY_PHONE, (result as SupplierValidationResult.Invalid).field)
    }

    // Valid inputs normalize cleanly to E.164
    assertEquals(
      SupplierValidationResult.Valid("+60123456789"),
      SupplierValidator.validatePrimaryPhone("012-345 6789", CountrySelection.Supported(PhoneNumberNormalizer.MALAYSIA)),
    )
    assertEquals(
      SupplierValidationResult.Valid("+601112345678"),
      SupplierValidator.validatePrimaryPhone("011-1234 5678", CountrySelection.Supported(PhoneNumberNormalizer.MALAYSIA)),
    )
    assertEquals(
      SupplierValidationResult.Valid("+6591234567"),
      SupplierValidator.validatePrimaryPhone("9123 4567", CountrySelection.Supported(PhoneNumberNormalizer.SINGAPORE)),
    )
    assertEquals(
      SupplierValidationResult.Valid("+447700900077"),
      SupplierValidator.validatePrimaryPhone("07700 900077", CountrySelection.Supported(PhoneNumberNormalizer.UNITED_KINGDOM)),
    )
    assertEquals(
      SupplierValidationResult.Valid("+39021234567"),
      SupplierValidator.validatePrimaryPhone("+39 02 1234567", CountrySelection.OtherInternational),
    )
  }

  @Test
  fun optionalWhatsAppAndEmailValidationEnforceFormatWhenProvided() {
    assertEquals(SupplierValidationResult.Valid(null), SupplierValidator.validateOptionalWhatsAppPhone(null))
    assertEquals(SupplierValidationResult.Valid(null), SupplierValidator.validateOptionalWhatsAppPhone("   "))

    listOf("+60ABC123", "+600123456789", "012345", "+6012345", "+01234567").forEach { badWa ->
      val res = SupplierValidator.validateOptionalWhatsAppPhone(badWa)
      assertTrue("Expected invalid WhatsApp for '$badWa'", res is SupplierValidationResult.Invalid)
      assertEquals(SupplierValidationField.WHATSAPP_PHONE, (res as SupplierValidationResult.Invalid).field)
    }

    assertEquals(
      SupplierValidationResult.Valid("+60198887777"),
      SupplierValidator.validateOptionalWhatsAppPhone("019-888 7777"),
    )

    // Email optionality and strict structure checks
    assertEquals(SupplierValidationResult.Valid(null), SupplierValidator.validateOptionalEmail(null))
    assertEquals(SupplierValidationResult.Valid(null), SupplierValidator.validateOptionalEmail("   "))
    assertEquals(
      SupplierValidationResult.Valid("sales@supplier.com.my"),
      SupplierValidator.validateOptionalEmail("  sales@supplier.com.my  "),
    )

    listOf(
      "plainaddress",
      "user@",
      "@domain.com",
      "user@domain",
      "user@.com",
      "user@domain..com",
      ".user@domain.com",
      "user@-domain.com",
      "user name@domain.com",
    ).forEach { badEmail ->
      val res = SupplierValidator.validateOptionalEmail(badEmail)
      assertTrue("Expected invalid email for '$badEmail'", res is SupplierValidationResult.Invalid)
      assertEquals(SupplierValidationField.EMAIL, (res as SupplierValidationResult.Invalid).field)
    }
  }

  @Test
  fun strictE164LegacyMigrationAndTransactionSelectabilityRulesHold() {
    assertTrue(SupplierValidator.isValidStrictE164("+60123456789"))
    assertTrue(SupplierValidator.isValidStrictE164("+6591234567"))
    assertFalse(SupplierValidator.isValidStrictE164(null))
    assertFalse(SupplierValidator.isValidStrictE164("+60ABC123"))
    assertFalse(SupplierValidator.isValidStrictE164("+600123456789"))
    assertFalse(SupplierValidator.isValidStrictE164("+6012345"))
    assertFalse(SupplierValidator.isValidStrictE164("+123456"))

    // Legacy migration normalizer only converts unambiguously valid numbers
    assertEquals("+60123456789", SupplierValidator.normalizeLegacyPhoneForMigration("012-345 6789"))
    assertEquals("+6591234567", SupplierValidator.normalizeLegacyPhoneForMigration("+65 9123 4567"))
    assertNull(SupplierValidator.normalizeLegacyPhoneForMigration(null))
    assertNull(SupplierValidator.normalizeLegacyPhoneForMigration("   "))
    assertNull(SupplierValidator.normalizeLegacyPhoneForMigration("call office"))
    assertNull(SupplierValidator.normalizeLegacyPhoneForMigration("+60ABC123"))
    assertNull(SupplierValidator.normalizeLegacyPhoneForMigration("+600123456789"))
    assertNull(SupplierValidator.normalizeLegacyPhoneForMigration("012345"))
    assertNull(SupplierValidator.normalizeLegacyPhoneForMigration("91234567"))
    assertNull(SupplierValidator.normalizeLegacyPhoneForMigration("+012345678"))

    val activeValid = SupplierEntity(id = 1L, name = "Valid", phone = "+60123456789", isActive = true, createdAt = 1L, updatedAt = 1L)
    val activeNull = SupplierEntity(id = 2L, name = "Legacy Null", phone = null, isActive = true, createdAt = 1L, updatedAt = 1L)
    val activeInvalid = SupplierEntity(id = 3L, name = "Legacy Bad", phone = "+600123456789", isActive = true, createdAt = 1L, updatedAt = 1L)
    val archivedValid = SupplierEntity(id = 4L, name = "Archived", phone = "+60123456789", isActive = false, createdAt = 1L, updatedAt = 1L)

    assertTrue(SupplierValidator.isSelectableForNewTransaction(activeValid))
    assertFalse(SupplierValidator.isSelectableForNewTransaction(activeNull))
    assertFalse(SupplierValidator.isSelectableForNewTransaction(activeInvalid))
    assertFalse(SupplierValidator.isSelectableForNewTransaction(archivedValid))
  }

  @Test
  fun duplicateDetectionAndSupplierWhatsAppTemplateRenderProperly() {
    val existing =
      listOf(
        SupplierEntity(
          id = 1L,
          name = "Harmoni Supply Sdn Bhd",
          phone = "+60123456789",
          whatsappPhone = "+60198887777",
          email = "Sales@Harmoni.my",
          isActive = true,
          createdAt = 1L,
          updatedAt = 1L,
        ),
        SupplierEntity(
          id = 2L,
          name = "Cahaya Packaging",
          phone = "+6591234567",
          whatsappPhone = null,
          email = "hello@cahaya.sg",
          isActive = false,
          createdAt = 2L,
          updatedAt = 2L,
        ),
      )

    val matchesAll =
      SupplierValidator.findDuplicateMatches(
        candidateName = "harmoni supply sdn bhd",
        normalizedPrimaryPhone = "+60123456789",
        normalizedWhatsAppPhone = "+60198887777",
        normalizedEmail = "sales@harmoni.my",
        existingSuppliers = existing,
      )
    assertEquals(1, matchesAll.size)
    assertEquals(
      setOf(
        SupplierDuplicateMatchReason.PRIMARY_PHONE,
        SupplierDuplicateMatchReason.WHATSAPP_PHONE,
        SupplierDuplicateMatchReason.EMAIL,
        SupplierDuplicateMatchReason.NAME,
      ),
      matchesAll.first().reasons,
    )

    // Email match against archived supplier
    val emailMatch =
      SupplierValidator.findDuplicateMatches(
        candidateName = "Other Name",
        normalizedPrimaryPhone = "+60171112222",
        normalizedWhatsAppPhone = null,
        normalizedEmail = "HELLO@cahaya.sg",
        existingSuppliers = existing,
      )
    assertEquals(1, emailMatch.size)
    assertEquals(2L, emailMatch.first().supplier.id)
    assertEquals(setOf(SupplierDuplicateMatchReason.EMAIL), emailMatch.first().reasons)

    // Self-exclusion during edit
    val selfMatch =
      SupplierValidator.findDuplicateMatches(
        candidateName = "Harmoni Supply Sdn Bhd",
        normalizedPrimaryPhone = "+60123456789",
        normalizedWhatsAppPhone = "+60198887777",
        normalizedEmail = "sales@harmoni.my",
        existingSuppliers = existing,
        excludeSupplierId = 1L,
      )
    assertTrue(selfMatch.isEmpty())

    // Approved Malay supplier WhatsApp template
    assertEquals(
      "Hi {name}, kami dari pihak pengurusan. Ingin menghubungi pihak tuan/puan berkenaan urusan pembekalan. Terima kasih.",
      WhatsAppLinkBuilder.DEFAULT_SUPPLIER_MESSAGE_TEMPLATE,
    )
    val rendered =
      WhatsAppLinkBuilder.renderMessage(
        WhatsAppLinkBuilder.DEFAULT_SUPPLIER_MESSAGE_TEMPLATE,
        "Pembekal Harmoni",
      )
    assertEquals(
      "Hi Pembekal Harmoni, kami dari pihak pengurusan. Ingin menghubungi pihak tuan/puan berkenaan urusan pembekalan. Terima kasih.",
      rendered,
    )
    val link = WhatsAppLinkBuilder.buildDeepLink("+60198887777", rendered)
    assertNotNull(link)
    assertTrue(link!!.startsWith("https://wa.me/60198887777?text="))
  }
}
