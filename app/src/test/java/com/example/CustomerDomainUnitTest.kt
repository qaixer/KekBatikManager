package com.example

import com.example.data.local.entity.CustomerEntity
import com.example.domain.util.CountrySelection
import com.example.domain.util.PhoneNormalizationResult
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.util.PhoneValidationError
import com.example.domain.util.WhatsAppLinkBuilder
import com.example.domain.validation.CustomerValidationField
import com.example.domain.validation.CustomerValidationResult
import com.example.domain.validation.CustomerValidator
import com.example.domain.validation.DuplicateMatchReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerDomainUnitTest {

  @Test
  fun canonicalE164ValidationEnforcesExactLengthAndLeadingDigitRules() {
    // Valid canonical E.164 (7 to 15 digits, first digit 1-9)
    assertTrue(PhoneNumberNormalizer.isCanonicalE164("+1234567")) // 7 digits
    assertTrue(PhoneNumberNormalizer.isCanonicalE164("+60123456789")) // 11 digits
    assertTrue(PhoneNumberNormalizer.isCanonicalE164("+123456789012345")) // 15 digits

    // Invalid canonical E.164
    assertFalse(PhoneNumberNormalizer.isCanonicalE164(null))
    assertFalse(PhoneNumberNormalizer.isCanonicalE164(""))
    assertFalse(PhoneNumberNormalizer.isCanonicalE164("60123456789")) // missing +
    assertFalse(PhoneNumberNormalizer.isCanonicalE164("+0123456789")) // starts with +0
    assertFalse(PhoneNumberNormalizer.isCanonicalE164("+123456")) // 6 digits (too short)
    assertFalse(PhoneNumberNormalizer.isCanonicalE164("+1234567890123456")) // 16 digits (too long)
    assertFalse(PhoneNumberNormalizer.isCanonicalE164("+60 123456789")) // whitespace
    assertFalse(PhoneNumberNormalizer.isCanonicalE164("+60-123456789")) // hyphen
    assertFalse(PhoneNumberNormalizer.isCanonicalE164("+60abc456789")) // letters
  }

  @Test
  fun countrySpecificNormalizationHandlesTrunkZeroOnlyForSupportedCountries() {
    // Malaysia (+60, strips trunk 0)
    assertEquals(
      PhoneNormalizationResult.Valid("+60123456789"),
      PhoneNumberNormalizer.normalize("012-345 6789", CountrySelection.Supported(PhoneNumberNormalizer.MALAYSIA)),
    )
    assertEquals(
      PhoneNormalizationResult.Valid("+601112345678"),
      PhoneNumberNormalizer.normalize("011-1234 5678", CountrySelection.Supported(PhoneNumberNormalizer.MALAYSIA)),
    )
    assertEquals(
      PhoneNormalizationResult.Valid("+60123456789"),
      PhoneNumberNormalizer.normalize("60123456789", CountrySelection.Supported(PhoneNumberNormalizer.MALAYSIA)),
    )

    // UK (+44, strips trunk 0 so 07700... becomes +447700..., NEVER +4407700...)
    assertEquals(
      PhoneNormalizationResult.Valid("+447700900077"),
      PhoneNumberNormalizer.normalize("07700 900077", CountrySelection.Supported(PhoneNumberNormalizer.UNITED_KINGDOM)),
    )
    assertEquals(
      PhoneNormalizationResult.Valid("+447700900077"),
      PhoneNumberNormalizer.normalize("+44 07700 900077", CountrySelection.Supported(PhoneNumberNormalizer.MALAYSIA)),
    )

    // Australia (+61, strips trunk 0)
    assertEquals(
      PhoneNormalizationResult.Valid("+61412345678"),
      PhoneNumberNormalizer.normalize("0412 345 678", CountrySelection.Supported(PhoneNumberNormalizer.AUSTRALIA)),
    )

    // Indonesia (+62, strips trunk 0)
    assertEquals(
      PhoneNormalizationResult.Valid("+6281234567890"),
      PhoneNumberNormalizer.normalize("0812-3456-7890", CountrySelection.Supported(PhoneNumberNormalizer.INDONESIA)),
    )

    // Singapore (+65, NO trunk 0)
    assertEquals(
      PhoneNormalizationResult.Valid("+6591234567"),
      PhoneNumberNormalizer.normalize("9123 4567", CountrySelection.Supported(PhoneNumberNormalizer.SINGAPORE)),
    )
    assertEquals(
      PhoneNormalizationResult.Invalid(PhoneValidationError.INVALID_E164_FORMAT),
      PhoneNumberNormalizer.normalize("091234567", CountrySelection.Supported(PhoneNumberNormalizer.SINGAPORE)),
    )

    // US/Canada (+1, NO trunk 0)
    assertEquals(
      PhoneNormalizationResult.Valid("+14155550199"),
      PhoneNumberNormalizer.normalize("(415) 555-0199", CountrySelection.Supported(PhoneNumberNormalizer.UNITED_STATES_CANADA)),
    )

    // Explicit international ignores default Malaysia selection
    assertEquals(
      PhoneNormalizationResult.Valid("+6591234567"),
      PhoneNumberNormalizer.normalize("+65 9123 4567", PhoneNumberNormalizer.DEFAULT_COUNTRY),
    )
    assertEquals(
      PhoneNormalizationResult.Valid("+447700900077"),
      PhoneNumberNormalizer.normalize("0044 07700 900077", PhoneNumberNormalizer.DEFAULT_COUNTRY),
    )

    // Unsupported country (Italy +39) preserves geographic leading 0 in OtherInternational mode
    assertEquals(
      PhoneNormalizationResult.Valid("+39021234567"),
      PhoneNumberNormalizer.normalize("+39 02 1234567", CountrySelection.OtherInternational),
    )

    // OtherInternational mode rejects country-less local digits without guessing a country code
    assertEquals(
      PhoneNormalizationResult.Invalid(PhoneValidationError.INTERNATIONAL_PREFIX_REQUIRED),
      PhoneNumberNormalizer.normalize("0123456789", CountrySelection.OtherInternational),
    )
    assertEquals(
      PhoneNormalizationResult.Invalid(PhoneValidationError.INTERNATIONAL_PREFIX_REQUIRED),
      PhoneNumberNormalizer.normalize("91234567", null),
    )
  }

  @Test
  fun displayFormattingAndFormSplitWorkAcrossSupportedAndOtherCountries() {
    assertEquals("+60 12-345 6789", PhoneNumberNormalizer.formatForDisplay("+60123456789"))
    assertEquals("+60 11-1234 5678", PhoneNumberNormalizer.formatForDisplay("+601112345678"))
    assertEquals("+65 9123 4567", PhoneNumberNormalizer.formatForDisplay("+6591234567"))
    assertEquals("+44 7700 900077", PhoneNumberNormalizer.formatForDisplay("+447700900077"))
    assertEquals("+1 (415) 555-0199", PhoneNumberNormalizer.formatForDisplay("+14155550199"))

    // Legacy unparseable value is preserved verbatim for display (not silently fabricated)
    assertEquals("call office", PhoneNumberNormalizer.formatForDisplay("call office"))

    val (myCountry, myLocal) = PhoneNumberNormalizer.splitForFormInput("+60123456789")
    assertEquals(CountrySelection.Supported(PhoneNumberNormalizer.MALAYSIA), myCountry)
    assertEquals("123456789", myLocal)

    val (otherCountry, otherRaw) = PhoneNumberNormalizer.splitForFormInput("+39021234567")
    assertEquals(CountrySelection.OtherInternational, otherCountry)
    assertEquals("+39021234567", otherRaw)
  }

  @Test
  fun legacyMigrationNormalizerIsConservativeAndNeverInventsNumbers() {
    assertEquals("+60123456789", PhoneNumberNormalizer.normalizeLegacyForMigration("012-345 6789"))
    assertEquals("+6591234567", PhoneNumberNormalizer.normalizeLegacyForMigration("+65 9123 4567"))
    assertEquals("+447700900077", PhoneNumberNormalizer.normalizeLegacyForMigration("+44 07700 900077"))
    assertEquals("+60123456789", PhoneNumberNormalizer.normalizeLegacyForMigration("0060 123456789"))

    // Ambiguous, NULL, blank, or unparseable values return null so migration preserves original verbatim
    assertNull(PhoneNumberNormalizer.normalizeLegacyForMigration(null))
    assertNull(PhoneNumberNormalizer.normalizeLegacyForMigration("   "))
    assertNull(PhoneNumberNormalizer.normalizeLegacyForMigration("call office"))
    assertNull(PhoneNumberNormalizer.normalizeLegacyForMigration("91234567")) // ambiguous country
    assertNull(PhoneNumberNormalizer.normalizeLegacyForMigration("+012345678")) // invalid E.164
  }

  @Test
  fun whatsAppLinkBuilderUsesApprovedMalayDefaultTemplateWithoutAppBranding() {
    val expectedDefault =
      "Hi {name}, terima kasih kerana menghubungi kami. Ada apa yang boleh kami bantu? 😊"
    assertEquals(expectedDefault, WhatsAppLinkBuilder.DEFAULT_MESSAGE_TEMPLATE)
    assertFalse(
      WhatsAppLinkBuilder.DEFAULT_MESSAGE_TEMPLATE.contains("Kek Batik Manager", ignoreCase = true)
    )

    val rendered =
      WhatsAppLinkBuilder.renderMessage(WhatsAppLinkBuilder.DEFAULT_MESSAGE_TEMPLATE, "Aisyah")
    assertEquals(
      "Hi Aisyah, terima kasih kerana menghubungi kami. Ada apa yang boleh kami bantu? 😊",
      rendered,
    )

    // Blank name collapses greeting comma cleanly without awkward extra space
    val blankRendered =
      WhatsAppLinkBuilder.renderMessage(WhatsAppLinkBuilder.DEFAULT_MESSAGE_TEMPLATE, "   ")
    assertEquals(
      "Hi, terima kasih kerana menghubungi kami. Ada apa yang boleh kami bantu? 😊",
      blankRendered,
    )

    // Deep link builds valid https://wa.me/<digits>?text=... with UTF-8 encoding
    val link = WhatsAppLinkBuilder.buildDeepLink("+60123456789", rendered)
    assertNotNull(link)
    assertTrue(link!!.startsWith("https://wa.me/60123456789?text="))
    assertTrue(link.contains("Hi%20Aisyah"))
    assertTrue(link.contains("%F0%9F%98%8A")) // UTF-8 encoded 😊

    // Invalid or non-E.164 phone returns null deep link
    assertNull(WhatsAppLinkBuilder.buildDeepLink("0123456789", rendered))
    assertNull(WhatsAppLinkBuilder.buildDeepLink("call office", rendered))
    assertNull(WhatsAppLinkBuilder.buildDeepLink(null, rendered))
  }

  @Test
  fun customerValidatorValidatesFieldsAndDetectsDuplicatesCorrectly() {
    val blankName = CustomerValidator.validateName("   ")
    assertTrue(blankName is CustomerValidationResult.Invalid)
    assertEquals(CustomerValidationField.NAME, (blankName as CustomerValidationResult.Invalid).field)

    val blankPhone = CustomerValidator.validatePrimaryPhone("  ")
    assertTrue(blankPhone is CustomerValidationResult.Invalid)
    assertEquals(CustomerValidationField.PRIMARY_PHONE, (blankPhone as CustomerValidationResult.Invalid).field)

    val validOptionalBlankWa = CustomerValidator.validateOptionalWhatsAppPhone("  ")
    assertEquals(CustomerValidationResult.Valid(null), validOptionalBlankWa)

    val invalidWa = CustomerValidator.validateOptionalWhatsAppPhone("+01234567")
    assertTrue(invalidWa is CustomerValidationResult.Invalid)
    assertEquals(CustomerValidationField.WHATSAPP_PHONE, (invalidWa as CustomerValidationResult.Invalid).field)

    val existing =
      listOf(
        CustomerEntity(
          id = 1L,
          name = "Aisyah Rahman",
          phone = "+60123456789",
          whatsappPhone = "+60198887777",
          isActive = true,
          createdAt = 100L,
          updatedAt = 100L,
        ),
        CustomerEntity(
          id = 2L,
          name = "Farah Nadia",
          phone = "+6591234567",
          whatsappPhone = "+6591234567",
          isActive = false,
          createdAt = 200L,
          updatedAt = 200L,
        ),
      )

    // Matches primary phone + name (case-insensitive)
    val dupPhoneAndName =
      CustomerValidator.findDuplicateMatches(
        candidateName = "  aisyah rahman ",
        normalizedPrimaryPhone = "+60123456789",
        normalizedWhatsAppPhone = "+60123456789",
        existingCustomers = existing,
      )
    assertEquals(1, dupPhoneAndName.size)
    assertEquals(1L, dupPhoneAndName.first().customer.id)
    assertEquals(
      setOf(DuplicateMatchReason.PRIMARY_PHONE, DuplicateMatchReason.NAME),
      dupPhoneAndName.first().reasons,
    )

    // Matches existing customer's separate WhatsApp number
    val dupWhatsApp =
      CustomerValidator.findDuplicateMatches(
        candidateName = "New Person",
        normalizedPrimaryPhone = "+60198887777",
        normalizedWhatsAppPhone = null,
        existingCustomers = existing,
      )
    assertEquals(1, dupWhatsApp.size)
    assertEquals(setOf(DuplicateMatchReason.WHATSAPP_PHONE), dupWhatsApp.first().reasons)

    // Matches archived customer as well
    val dupArchived =
      CustomerValidator.findDuplicateMatches(
        candidateName = "FARAH NADIA",
        normalizedPrimaryPhone = "+60171112222",
        normalizedWhatsAppPhone = null,
        existingCustomers = existing,
      )
    assertEquals(1, dupArchived.size)
    assertEquals(2L, dupArchived.first().customer.id)
    assertFalse(dupArchived.first().customer.isActive)

    // Self-exclusion during edit returns no duplicate
    val selfEdit =
      CustomerValidator.findDuplicateMatches(
        candidateName = "Aisyah Rahman",
        normalizedPrimaryPhone = "+60123456789",
        normalizedWhatsAppPhone = "+60198887777",
        existingCustomers = existing,
        excludeCustomerId = 1L,
      )
    assertTrue(selfEdit.isEmpty())
  }
}
