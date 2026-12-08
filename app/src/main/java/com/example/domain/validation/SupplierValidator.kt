package com.example.domain.validation

import com.example.data.local.entity.SupplierEntity
import com.example.domain.util.CountrySelection
import com.example.domain.util.PhoneNormalizationResult
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.util.PhoneValidationError
import java.util.Locale

enum class SupplierValidationField {
  NAME,
  PRIMARY_PHONE,
  WHATSAPP_PHONE,
  EMAIL,
  GENERAL,
}

class SupplierValidationException(
  val field: SupplierValidationField,
  override val message: String,
) : IllegalArgumentException(message)

sealed class SupplierValidationResult<out T> {
  data class Valid<T>(val value: T) : SupplierValidationResult<T>()

  data class Invalid(
    val field: SupplierValidationField,
    val message: String,
  ) : SupplierValidationResult<Nothing>()
}

enum class SupplierDuplicateMatchReason {
  PRIMARY_PHONE,
  WHATSAPP_PHONE,
  EMAIL,
  NAME,
}

data class SupplierDuplicateMatch(
  val supplier: SupplierEntity,
  val reasons: Set<SupplierDuplicateMatchReason>,
)

object SupplierValidator {
  const val ERROR_NAME_REQUIRED = "Supplier name is required"
  const val ERROR_PHONE_REQUIRED = "Primary phone number is required"
  const val ERROR_PHONE_INVALID_CHARS =
    "Use digits only (with optional leading + and spaces/hyphens)"
  const val ERROR_PHONE_COUNTRY_CODE_REQUIRED =
    "Enter full international number starting with + (e.g. +39021234567)"
  const val ERROR_PHONE_INVALID_E164 =
    "Enter a valid phone number with country code (e.g. +60123456789 or 012-345 6789)"
  const val ERROR_WHATSAPP_INVALID_CHARS =
    "WhatsApp number must contain digits only (with optional leading +)"
  const val ERROR_WHATSAPP_COUNTRY_CODE_REQUIRED =
    "Enter full international WhatsApp number starting with +"
  const val ERROR_WHATSAPP_INVALID_E164 =
    "Enter a valid international WhatsApp number (e.g. +60123456789 or 012-345 6789)"
  const val ERROR_EMAIL_INVALID = "Enter a valid email address (e.g. sales@supplier.com)"

  private val STRIPPABLE_FORMATTING_REGEX =
    Regex("[\\s\\-().\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069\\uFEFF]")
  private val EMAIL_REGEX =
    Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,63}$")

  private val rulesByDialCodeLongestFirst =
    PhoneNumberNormalizer.SUPPORTED_COUNTRIES.sortedByDescending { it.dialCode.length }

  fun validateName(rawName: String): SupplierValidationResult<String> {
    val trimmed = rawName.trim()
    if (trimmed.isEmpty()) {
      return SupplierValidationResult.Invalid(
        field = SupplierValidationField.NAME,
        message = ERROR_NAME_REQUIRED,
      )
    }
    return SupplierValidationResult.Valid(trimmed)
  }

  fun validatePrimaryPhone(
    rawPhone: String?,
    country: CountrySelection? = PhoneNumberNormalizer.DEFAULT_COUNTRY,
  ): SupplierValidationResult<String> {
    if (hasExplicitInternationalTrunkZero(rawPhone)) {
      return SupplierValidationResult.Invalid(
        field = SupplierValidationField.PRIMARY_PHONE,
        message = ERROR_PHONE_INVALID_E164,
      )
    }
    return when (val result = PhoneNumberNormalizer.normalize(rawPhone, country)) {
      is PhoneNormalizationResult.Valid -> {
        if (!isValidStrictE164(result.e164)) {
          SupplierValidationResult.Invalid(
            field = SupplierValidationField.PRIMARY_PHONE,
            message = ERROR_PHONE_INVALID_E164,
          )
        } else {
          SupplierValidationResult.Valid(result.e164)
        }
      }
      is PhoneNormalizationResult.Invalid ->
        SupplierValidationResult.Invalid(
          field = SupplierValidationField.PRIMARY_PHONE,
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

  fun validateCanonicalPrimaryPhone(phone: String?): SupplierValidationResult<String> {
    if (phone.isNullOrBlank()) {
      return SupplierValidationResult.Invalid(
        field = SupplierValidationField.PRIMARY_PHONE,
        message = ERROR_PHONE_REQUIRED,
      )
    }
    val trimmed = phone.trim()
    if (!isValidStrictE164(trimmed)) {
      return SupplierValidationResult.Invalid(
        field = SupplierValidationField.PRIMARY_PHONE,
        message = ERROR_PHONE_INVALID_E164,
      )
    }
    return SupplierValidationResult.Valid(trimmed)
  }

  fun validateOptionalWhatsAppPhone(
    rawWhatsAppPhone: String?,
    country: CountrySelection? = PhoneNumberNormalizer.DEFAULT_COUNTRY,
  ): SupplierValidationResult<String?> {
    if (rawWhatsAppPhone.isNullOrBlank()) {
      return SupplierValidationResult.Valid(null)
    }
    if (hasExplicitInternationalTrunkZero(rawWhatsAppPhone)) {
      return SupplierValidationResult.Invalid(
        field = SupplierValidationField.WHATSAPP_PHONE,
        message = ERROR_WHATSAPP_INVALID_E164,
      )
    }
    return when (val result = PhoneNumberNormalizer.normalize(rawWhatsAppPhone, country)) {
      is PhoneNormalizationResult.Valid -> {
        if (!isValidStrictE164(result.e164)) {
          SupplierValidationResult.Invalid(
            field = SupplierValidationField.WHATSAPP_PHONE,
            message = ERROR_WHATSAPP_INVALID_E164,
          )
        } else {
          SupplierValidationResult.Valid(result.e164)
        }
      }
      is PhoneNormalizationResult.Invalid ->
        SupplierValidationResult.Invalid(
          field = SupplierValidationField.WHATSAPP_PHONE,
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

  fun validateOptionalEmail(rawEmail: String?): SupplierValidationResult<String?> {
    val trimmed = rawEmail?.trim()?.takeIf { it.isNotEmpty() }
      ?: return SupplierValidationResult.Valid(null)

    if (trimmed.length > 254 || !EMAIL_REGEX.matches(trimmed)) {
      return SupplierValidationResult.Invalid(
        field = SupplierValidationField.EMAIL,
        message = ERROR_EMAIL_INVALID,
      )
    }
    val atIndex = trimmed.indexOf('@')
    val localPart = trimmed.substring(0, atIndex)
    val domainPart = trimmed.substring(atIndex + 1)
    val isInvalidStructure =
      localPart.startsWith(".") ||
        localPart.endsWith(".") ||
        localPart.contains("..") ||
        domainPart.startsWith(".") ||
        domainPart.endsWith(".") ||
        domainPart.startsWith("-") ||
        domainPart.endsWith("-") ||
        domainPart.contains("..")
    if (isInvalidStructure) {
      return SupplierValidationResult.Invalid(
        field = SupplierValidationField.EMAIL,
        message = ERROR_EMAIL_INVALID,
      )
    }
    return SupplierValidationResult.Valid(trimmed)
  }

  /**
   * Checks strict canonical E.164 validity in Kotlin, combining [PhoneNumberNormalizer.isCanonicalE164]
   * with supported country length and trunk-zero checks (rejecting e.g. `+600123456789` or `+6012345`).
   */
  fun isValidStrictE164(phone: String?): Boolean {
    if (!PhoneNumberNormalizer.isCanonicalE164(phone)) return false
    val digits = phone!!.substring(1)
    val matchedRule = rulesByDialCodeLongestFirst.firstOrNull { digits.startsWith(it.dialCode) }
      ?: return true
    val national = digits.substring(matchedRule.dialCode.length)
    if (matchedRule.stripLeadingZeroTrunk && national.startsWith("0")) {
      return false
    }
    return national.length in matchedRule.nationalLengthRange
  }

  /**
   * Returns true only when [supplier] is active and has a valid canonical E.164 primary phone
   * eligible for selection in new supplier transactions.
   */
  fun isSelectableForNewTransaction(supplier: SupplierEntity): Boolean =
    supplier.isActive && isValidStrictE164(supplier.phone)

  fun normalizeLegacyPhoneForMigration(rawPhone: String?): String? {
    if (hasExplicitInternationalTrunkZero(rawPhone)) return null
    val normalized = PhoneNumberNormalizer.normalizeLegacyForMigration(rawPhone) ?: return null
    return normalized.takeIf { isValidStrictE164(it) }
  }

  fun normalizeOptionalText(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

  fun normalizeKey(raw: String): String = raw.trim().lowercase(Locale.ROOT)

  fun findDuplicateMatches(
    candidateName: String,
    normalizedPrimaryPhone: String,
    normalizedWhatsAppPhone: String?,
    normalizedEmail: String?,
    existingSuppliers: List<SupplierEntity>,
    excludeSupplierId: Long? = null,
  ): List<SupplierDuplicateMatch> {
    val nameKey = normalizeKey(candidateName)
    val emailKey = normalizedEmail?.let(::normalizeKey)
    val candidatePhones = setOfNotNull(normalizedPrimaryPhone, normalizedWhatsAppPhone)

    return existingSuppliers
      .asSequence()
      .filter { excludeSupplierId == null || it.id != excludeSupplierId }
      .mapNotNull { existing ->
        val reasons = linkedSetOf<SupplierDuplicateMatchReason>()
        if (existing.phone != null && existing.phone in candidatePhones) {
          reasons += SupplierDuplicateMatchReason.PRIMARY_PHONE
        }
        if (existing.whatsappPhone != null && existing.whatsappPhone in candidatePhones) {
          reasons += SupplierDuplicateMatchReason.WHATSAPP_PHONE
        }
        if (emailKey != null && existing.email != null && normalizeKey(existing.email) == emailKey) {
          reasons += SupplierDuplicateMatchReason.EMAIL
        }
        if (nameKey.isNotEmpty() && normalizeKey(existing.name) == nameKey) {
          reasons += SupplierDuplicateMatchReason.NAME
        }
        if (reasons.isEmpty()) null else SupplierDuplicateMatch(existing, reasons)
      }
      .sortedWith(
        compareByDescending<SupplierDuplicateMatch> {
          SupplierDuplicateMatchReason.PRIMARY_PHONE in it.reasons ||
            SupplierDuplicateMatchReason.WHATSAPP_PHONE in it.reasons
        }
          .thenByDescending { SupplierDuplicateMatchReason.EMAIL in it.reasons }
          .thenByDescending { it.supplier.isActive }
          .thenBy { it.supplier.name.lowercase(Locale.ROOT) }
      )
      .toList()
  }

  private fun hasExplicitInternationalTrunkZero(rawInput: String?): Boolean {
    if (rawInput == null) return false
    val cleaned = rawInput.trim().replace(STRIPPABLE_FORMATTING_REGEX, "")
    val digitsAfterInternational =
      when {
        cleaned.startsWith("+") -> cleaned.substring(1)
        cleaned.startsWith("00") -> cleaned.substring(2)
        else -> null
      }
    if (digitsAfterInternational != null) {
      val matchedRule =
        rulesByDialCodeLongestFirst.firstOrNull { rule ->
          rule.stripLeadingZeroTrunk && digitsAfterInternational.startsWith(rule.dialCode)
        }
      if (matchedRule != null) {
        val remainder = digitsAfterInternational.substring(matchedRule.dialCode.length)
        if (remainder.startsWith("0")) return true
      }
    } else {
      val matchedMalaysiaPrefix =
        cleaned.startsWith(PhoneNumberNormalizer.MALAYSIA.dialCode) &&
          cleaned.substring(PhoneNumberNormalizer.MALAYSIA.dialCode.length).startsWith("0")
      if (matchedMalaysiaPrefix) return true
    }
    return false
  }
}
