package com.example.domain.validation

import com.example.data.local.entity.CustomerEntity
import com.example.domain.util.CountrySelection
import com.example.domain.util.PhoneNormalizationResult
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.util.PhoneValidationError
import java.util.Locale

enum class CustomerValidationField {
  NAME,
  PRIMARY_PHONE,
  WHATSAPP_PHONE,
  GENERAL,
}

class CustomerValidationException(
  val field: CustomerValidationField,
  override val message: String,
) : IllegalArgumentException(message)

sealed class CustomerValidationResult<out T> {
  data class Valid<T>(val value: T) : CustomerValidationResult<T>()

  data class Invalid(
    val field: CustomerValidationField,
    val message: String,
  ) : CustomerValidationResult<Nothing>()
}

enum class DuplicateMatchReason {
  PRIMARY_PHONE,
  WHATSAPP_PHONE,
  NAME,
}

data class CustomerDuplicateMatch(
  val customer: CustomerEntity,
  val reasons: Set<DuplicateMatchReason>,
)

object CustomerValidator {
  const val ERROR_NAME_REQUIRED = "Customer name is required"
  const val ERROR_PHONE_REQUIRED = "Phone number is required"
  const val ERROR_PHONE_INVALID_CHARS = "Use digits only (with optional leading + and spaces/hyphens)"
  const val ERROR_PHONE_COUNTRY_CODE_REQUIRED =
    "Enter full international number starting with + (e.g. +39021234567)"
  const val ERROR_PHONE_INVALID_E164 =
    "Enter a valid international phone number (7–15 digits, cannot start with +0)"
  const val ERROR_WHATSAPP_INVALID_CHARS =
    "WhatsApp number must contain digits only (with optional leading +)"
  const val ERROR_WHATSAPP_COUNTRY_CODE_REQUIRED =
    "Enter full international WhatsApp number starting with +"
  const val ERROR_WHATSAPP_INVALID_E164 =
    "Enter a valid international WhatsApp number (7–15 digits, cannot start with +0)"

  fun validateName(rawName: String): CustomerValidationResult<String> {
    val trimmed = rawName.trim()
    if (trimmed.isEmpty()) {
      return CustomerValidationResult.Invalid(
        field = CustomerValidationField.NAME,
        message = ERROR_NAME_REQUIRED,
      )
    }
    return CustomerValidationResult.Valid(trimmed)
  }

  fun validatePrimaryPhone(
    rawPhone: String?,
    country: CountrySelection? = PhoneNumberNormalizer.DEFAULT_COUNTRY,
  ): CustomerValidationResult<String> {
    return when (val result = PhoneNumberNormalizer.normalize(rawPhone, country)) {
      is PhoneNormalizationResult.Valid -> CustomerValidationResult.Valid(result.e164)
      is PhoneNormalizationResult.Invalid ->
        CustomerValidationResult.Invalid(
          field = CustomerValidationField.PRIMARY_PHONE,
          message =
            when (result.error) {
              PhoneValidationError.BLANK -> ERROR_PHONE_REQUIRED
              PhoneValidationError.INVALID_CHARACTERS -> ERROR_PHONE_INVALID_CHARS
              PhoneValidationError.INTERNATIONAL_PREFIX_REQUIRED -> ERROR_PHONE_COUNTRY_CODE_REQUIRED
              PhoneValidationError.INVALID_E164_FORMAT -> ERROR_PHONE_INVALID_E164
            },
        )
    }
  }

  /**
   * Validates an already-canonical E.164 phone number string directly (used when repositories
   * receive pre-normalized international numbers).
   */
  fun validateCanonicalPrimaryPhone(phone: String?): CustomerValidationResult<String> {
    if (phone.isNullOrBlank()) {
      return CustomerValidationResult.Invalid(
        field = CustomerValidationField.PRIMARY_PHONE,
        message = ERROR_PHONE_REQUIRED,
      )
    }
    val trimmed = phone.trim()
    if (!PhoneNumberNormalizer.isCanonicalE164(trimmed)) {
      return CustomerValidationResult.Invalid(
        field = CustomerValidationField.PRIMARY_PHONE,
        message = ERROR_PHONE_INVALID_E164,
      )
    }
    return CustomerValidationResult.Valid(trimmed)
  }

  /**
   * Validates an optional WhatsApp phone input. Blank input yields Valid(null); non-blank input
   * must normalize to canonical E.164.
   */
  fun validateOptionalWhatsAppPhone(
    rawWhatsAppPhone: String?,
    country: CountrySelection? = PhoneNumberNormalizer.DEFAULT_COUNTRY,
  ): CustomerValidationResult<String?> {
    if (rawWhatsAppPhone.isNullOrBlank()) {
      return CustomerValidationResult.Valid(null)
    }
    return when (val result = PhoneNumberNormalizer.normalize(rawWhatsAppPhone, country)) {
      is PhoneNormalizationResult.Valid -> CustomerValidationResult.Valid(result.e164)
      is PhoneNormalizationResult.Invalid ->
        CustomerValidationResult.Invalid(
          field = CustomerValidationField.WHATSAPP_PHONE,
          message =
            when (result.error) {
              PhoneValidationError.BLANK -> ERROR_WHATSAPP_INVALID_E164
              PhoneValidationError.INVALID_CHARACTERS -> ERROR_WHATSAPP_INVALID_CHARS
              PhoneValidationError.INTERNATIONAL_PREFIX_REQUIRED ->
                ERROR_WHATSAPP_COUNTRY_CODE_REQUIRED
              PhoneValidationError.INVALID_E164_FORMAT -> ERROR_WHATSAPP_INVALID_E164
            },
        )
    }
  }

  fun normalizeOptionalText(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

  fun normalizeNameKey(rawName: String): String = rawName.trim().lowercase(Locale.ROOT)

  /**
   * Evaluates potential duplicate customer matches across primary phone, WhatsApp phone, and
   * trimmed case-insensitive name. Excludes [excludeCustomerId] when editing an existing record.
   */
  fun findDuplicateMatches(
    candidateName: String,
    normalizedPrimaryPhone: String,
    normalizedWhatsAppPhone: String?,
    existingCustomers: List<CustomerEntity>,
    excludeCustomerId: Long? = null,
  ): List<CustomerDuplicateMatch> {
    val nameKey = normalizeNameKey(candidateName)
    val candidatePhones = setOfNotNull(normalizedPrimaryPhone, normalizedWhatsAppPhone)

    return existingCustomers
      .asSequence()
      .filter { excludeCustomerId == null || it.id != excludeCustomerId }
      .mapNotNull { existing ->
        val reasons = linkedSetOf<DuplicateMatchReason>()
        if (existing.phone != null && existing.phone in candidatePhones) {
          reasons += DuplicateMatchReason.PRIMARY_PHONE
        }
        if (existing.whatsappPhone != null && existing.whatsappPhone in candidatePhones) {
          reasons += DuplicateMatchReason.WHATSAPP_PHONE
        }
        if (nameKey.isNotEmpty() && normalizeNameKey(existing.name) == nameKey) {
          reasons += DuplicateMatchReason.NAME
        }
        if (reasons.isEmpty()) null else CustomerDuplicateMatch(existing, reasons)
      }
      .sortedWith(
        compareByDescending<CustomerDuplicateMatch> {
          DuplicateMatchReason.PRIMARY_PHONE in it.reasons ||
            DuplicateMatchReason.WHATSAPP_PHONE in it.reasons
        }
          .thenByDescending { it.customer.isActive }
          .thenBy { it.customer.name.lowercase(Locale.ROOT) }
      )
      .toList()
  }
}
