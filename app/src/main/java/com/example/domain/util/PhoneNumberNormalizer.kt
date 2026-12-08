package com.example.domain.util

data class SupportedCountryPhoneRule(
  val isoCode: String,
  val name: String,
  val flag: String,
  val dialCode: String,
  val stripLeadingZeroTrunk: Boolean,
  val nationalLengthRange: IntRange,
) {
  val displayPrefix: String
    get() = "+$dialCode"
}

sealed class CountrySelection {
  data class Supported(val rule: SupportedCountryPhoneRule) : CountrySelection()

  data object OtherInternational : CountrySelection()
}

enum class PhoneValidationError {
  BLANK,
  INVALID_CHARACTERS,
  INTERNATIONAL_PREFIX_REQUIRED,
  INVALID_E164_FORMAT,
}

sealed class PhoneNormalizationResult {
  data class Valid(val e164: String) : PhoneNormalizationResult()

  data class Invalid(val error: PhoneValidationError) : PhoneNormalizationResult()
}

data class PhoneSearchTokens(
  val digitsOnly: String,
  val withoutLeadingZeros: String,
  val e164Candidate: String?,
)

object PhoneNumberNormalizer {
  private val CANONICAL_E164_REGEX = Regex("^\\+[1-9]\\d{6,14}$")
  private val MY_UNAMBIGUOUS_LOCAL_TRUNK_REGEX = Regex("^0[1-9]\\d{7,9}$")
  private val STRIPPABLE_FORMATTING_REGEX =
    Regex("[\\s\\-().\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069\\uFEFF]")

  val MALAYSIA =
    SupportedCountryPhoneRule(
      isoCode = "MY",
      name = "Malaysia",
      flag = "🇲🇾",
      dialCode = "60",
      stripLeadingZeroTrunk = true,
      nationalLengthRange = 8..10,
    )

  val SINGAPORE =
    SupportedCountryPhoneRule(
      isoCode = "SG",
      name = "Singapore",
      flag = "🇸🇬",
      dialCode = "65",
      stripLeadingZeroTrunk = false,
      nationalLengthRange = 8..8,
    )

  val BRUNEI =
    SupportedCountryPhoneRule(
      isoCode = "BN",
      name = "Brunei",
      flag = "🇧🇳",
      dialCode = "673",
      stripLeadingZeroTrunk = false,
      nationalLengthRange = 7..7,
    )

  val INDONESIA =
    SupportedCountryPhoneRule(
      isoCode = "ID",
      name = "Indonesia",
      flag = "🇮🇩",
      dialCode = "62",
      stripLeadingZeroTrunk = true,
      nationalLengthRange = 8..12,
    )

  val THAILAND =
    SupportedCountryPhoneRule(
      isoCode = "TH",
      name = "Thailand",
      flag = "🇹🇭",
      dialCode = "66",
      stripLeadingZeroTrunk = true,
      nationalLengthRange = 8..9,
    )

  val PHILIPPINES =
    SupportedCountryPhoneRule(
      isoCode = "PH",
      name = "Philippines",
      flag = "🇵🇭",
      dialCode = "63",
      stripLeadingZeroTrunk = true,
      nationalLengthRange = 9..10,
    )

  val UNITED_KINGDOM =
    SupportedCountryPhoneRule(
      isoCode = "GB",
      name = "United Kingdom",
      flag = "🇬🇧",
      dialCode = "44",
      stripLeadingZeroTrunk = true,
      nationalLengthRange = 9..10,
    )

  val AUSTRALIA =
    SupportedCountryPhoneRule(
      isoCode = "AU",
      name = "Australia",
      flag = "🇦🇺",
      dialCode = "61",
      stripLeadingZeroTrunk = true,
      nationalLengthRange = 9..9,
    )

  val UNITED_STATES_CANADA =
    SupportedCountryPhoneRule(
      isoCode = "US",
      name = "United States / Canada",
      flag = "🇺🇸",
      dialCode = "1",
      stripLeadingZeroTrunk = false,
      nationalLengthRange = 10..10,
    )

  val INDIA =
    SupportedCountryPhoneRule(
      isoCode = "IN",
      name = "India",
      flag = "🇮🇳",
      dialCode = "91",
      stripLeadingZeroTrunk = true,
      nationalLengthRange = 10..10,
    )

  val JAPAN =
    SupportedCountryPhoneRule(
      isoCode = "JP",
      name = "Japan",
      flag = "🇯🇵",
      dialCode = "81",
      stripLeadingZeroTrunk = true,
      nationalLengthRange = 9..10,
    )

  val CHINA =
    SupportedCountryPhoneRule(
      isoCode = "CN",
      name = "China",
      flag = "🇨🇳",
      dialCode = "86",
      stripLeadingZeroTrunk = true,
      nationalLengthRange = 10..11,
    )

  val SUPPORTED_COUNTRIES: List<SupportedCountryPhoneRule> =
    listOf(
      MALAYSIA,
      SINGAPORE,
      BRUNEI,
      INDONESIA,
      THAILAND,
      PHILIPPINES,
      UNITED_KINGDOM,
      AUSTRALIA,
      UNITED_STATES_CANADA,
      INDIA,
      JAPAN,
      CHINA,
    )

  val DEFAULT_COUNTRY: CountrySelection = CountrySelection.Supported(MALAYSIA)

  private val rulesByDialCodeLongestFirst: List<SupportedCountryPhoneRule> =
    SUPPORTED_COUNTRIES.sortedByDescending { it.dialCode.length }

  /** Strictly checks canonical E.164 syntax (`+` followed by 7-15 digits, first digit non-zero). */
  fun isCanonicalE164(value: String?): Boolean {
    if (value == null) return false
    return CANONICAL_E164_REGEX.matches(value)
  }

  /**
   * Normalizes a user-entered phone number to canonical E.164.
   *
   * - Explicit international inputs (`+...` or `00...`) never prepend [country].
   * - Country-specific trunk-prefix stripping is applied ONLY for explicitly supported countries.
   * - When [country] is null or [CountrySelection.OtherInternational], an explicit `+` or `00`
   *   international prefix is required and no country code is ever guessed.
   */
  fun normalize(
    rawInput: String?,
    country: CountrySelection? = DEFAULT_COUNTRY,
  ): PhoneNormalizationResult {
    val cleaned = cleanFormatting(rawInput)
    if (cleaned.isEmpty()) {
      return PhoneNormalizationResult.Invalid(PhoneValidationError.BLANK)
    }

    if (!hasValidPhoneCharacters(cleaned)) {
      return PhoneNormalizationResult.Invalid(PhoneValidationError.INVALID_CHARACTERS)
    }

    // Explicit international prefix (`+...` or `00...`)
    if (cleaned.startsWith("+") || cleaned.startsWith("00")) {
      val digitsAfterPlus =
        if (cleaned.startsWith("+")) {
          cleaned.substring(1)
        } else {
          cleaned.substring(2)
        }
      if (digitsAfterPlus.isEmpty() || digitsAfterPlus.startsWith("0")) {
        return PhoneNormalizationResult.Invalid(PhoneValidationError.INVALID_E164_FORMAT)
      }

      val normalizedDigits = normalizeInternationalTrunkIfSupported(digitsAfterPlus)
      val candidate = "+$normalizedDigits"
      return if (isCanonicalE164(candidate)) {
        PhoneNormalizationResult.Valid(candidate)
      } else {
        PhoneNormalizationResult.Invalid(PhoneValidationError.INVALID_E164_FORMAT)
      }
    }

    // Local input without explicit international prefix -> require an explicitly supported country
    val rule =
      (country as? CountrySelection.Supported)?.rule
        ?: return PhoneNormalizationResult.Invalid(PhoneValidationError.INTERNATIONAL_PREFIX_REQUIRED)

    val national = normalizeLocalForSupportedCountry(cleaned, rule)
      ?: return PhoneNormalizationResult.Invalid(PhoneValidationError.INVALID_E164_FORMAT)

    val candidate = "+${rule.dialCode}$national"
    return if (isCanonicalE164(candidate)) {
      PhoneNormalizationResult.Valid(candidate)
    } else {
      PhoneNormalizationResult.Invalid(PhoneValidationError.INVALID_E164_FORMAT)
    }
  }

  /**
   * Conservative legacy normalizer used ONLY during Room v2 -> v3 migration.
   *
   * - Normalizes explicit international (`+...` / `00...`) numbers if valid E.164.
   * - Normalizes unambiguous Malaysian trunk-0 local numbers (`0[1-9]\d{7,9}`) under the app's
   *   Malaysia default.
   * - Returns null for NULL, blank, ambiguous country-less digits, or unparseable text so the
   *   migration preserves the exact original value and leaves `whatsapp_phone` NULL.
   */
  fun normalizeLegacyForMigration(rawPhone: String?): String? {
    val cleaned = cleanFormatting(rawPhone)
    if (cleaned.isEmpty() || !hasValidPhoneCharacters(cleaned)) {
      return null
    }
    if (cleaned.startsWith("+") || cleaned.startsWith("00")) {
      return (normalize(cleaned, CountrySelection.OtherInternational) as? PhoneNormalizationResult.Valid)?.e164
    }
    if (MY_UNAMBIGUOUS_LOCAL_TRUNK_REGEX.matches(cleaned)) {
      return (normalize(cleaned, CountrySelection.Supported(MALAYSIA)) as? PhoneNormalizationResult.Valid)?.e164
    }
    return null
  }

  /** Returns WhatsApp-compatible digits (no `+`) ONLY for canonical E.164 numbers. */
  fun toWhatsAppDigits(storedPhone: String?): String? {
    if (!isCanonicalE164(storedPhone)) return null
    return storedPhone!!.substring(1)
  }

  /** Formats a canonical E.164 number for readable UI display; leaves legacy non-E.164 values verbatim. */
  fun formatForDisplay(storedPhone: String?): String {
    if (storedPhone.isNullOrBlank()) return ""
    if (!isCanonicalE164(storedPhone)) return storedPhone

    val digits = storedPhone.substring(1)
    val matchedRule = rulesByDialCodeLongestFirst.firstOrNull { digits.startsWith(it.dialCode) }
      ?: return formatGenericInternational(digits)

    val national = digits.substring(matchedRule.dialCode.length)
    val groupedNational =
      when (matchedRule.isoCode) {
        "MY" -> formatMalaysiaNational(national)
        "SG" -> if (national.length == 8) "${national.substring(0, 4)} ${national.substring(4)}" else groupGeneric(national)
        "BN" -> if (national.length == 7) "${national.substring(0, 3)} ${national.substring(3)}" else groupGeneric(national)
        "US" ->
          if (national.length == 10) {
            "(${national.substring(0, 3)}) ${national.substring(3, 6)}-${national.substring(6)}"
          } else {
            groupGeneric(national)
          }
        "GB" ->
          if (national.length == 10) {
            "${national.substring(0, 4)} ${national.substring(4)}"
          } else {
            groupGeneric(national)
          }
        "AU" ->
          if (national.length == 9) {
            "${national.substring(0, 3)} ${national.substring(3, 6)} ${national.substring(6)}"
          } else {
            groupGeneric(national)
          }
        "ID" ->
          if (national.length >= 9) {
            "${national.substring(0, 3)}-${national.substring(3, 7)}-${national.substring(7)}"
          } else {
            groupGeneric(national)
          }
        else -> groupGeneric(national)
      }
    return "+${matchedRule.dialCode} $groupedNational"
  }

  /** Splits a stored phone value into country selection + form input text for editing. */
  fun splitForFormInput(storedPhone: String?): Pair<CountrySelection, String> {
    if (storedPhone.isNullOrBlank()) {
      return DEFAULT_COUNTRY to ""
    }
    if (!isCanonicalE164(storedPhone)) {
      return DEFAULT_COUNTRY to storedPhone
    }
    val digits = storedPhone.substring(1)
    val matchedRule =
      rulesByDialCodeLongestFirst.firstOrNull { rule ->
        digits.startsWith(rule.dialCode) &&
          (digits.length - rule.dialCode.length) in rule.nationalLengthRange
      }
    return if (matchedRule != null) {
      CountrySelection.Supported(matchedRule) to digits.substring(matchedRule.dialCode.length)
    } else {
      CountrySelection.OtherInternational to storedPhone
    }
  }

  /** Extracts digit search tokens so users can search using local `012...`, stripped digits, or `+60...`. */
  fun extractSearchTokens(rawQuery: String): PhoneSearchTokens {
    val digitsOnly = rawQuery.filter { it.isDigit() }
    val withoutLeadingZeros = digitsOnly.trimStart('0')
    val e164Candidate =
      if (digitsOnly.length >= 6) {
        (normalize(rawQuery, DEFAULT_COUNTRY) as? PhoneNormalizationResult.Valid)?.e164
      } else {
        null
      }
    return PhoneSearchTokens(
      digitsOnly = digitsOnly,
      withoutLeadingZeros = withoutLeadingZeros,
      e164Candidate = e164Candidate,
    )
  }

  private fun cleanFormatting(rawInput: String?): String {
    if (rawInput == null) return ""
    return rawInput.trim().replace(STRIPPABLE_FORMATTING_REGEX, "")
  }

  private fun hasValidPhoneCharacters(cleaned: String): Boolean {
    if (cleaned.isEmpty()) return false
    val startIndex = if (cleaned[0] == '+') 1 else 0
    if (startIndex >= cleaned.length) return false
    for (i in startIndex until cleaned.length) {
      val ch = cleaned[i]
      if (ch !in '0'..'9') return false
    }
    return true
  }

  private fun normalizeInternationalTrunkIfSupported(digitsAfterPlus: String): String {
    val matchedRule =
      rulesByDialCodeLongestFirst.firstOrNull { rule ->
        rule.stripLeadingZeroTrunk && digitsAfterPlus.startsWith(rule.dialCode)
      } ?: return digitsAfterPlus

    val remainder = digitsAfterPlus.substring(matchedRule.dialCode.length)
    if (remainder.startsWith("0") && !remainder.startsWith("00")) {
      val stripped = remainder.substring(1)
      if (stripped.length in matchedRule.nationalLengthRange && stripped.firstOrNull() in '1'..'9') {
        return "${matchedRule.dialCode}$stripped"
      }
    }
    return digitsAfterPlus
  }

  private fun normalizeLocalForSupportedCountry(
    digitsOnly: String,
    rule: SupportedCountryPhoneRule,
  ): String? {
    var national = digitsOnly
    if (national.startsWith("0")) {
      if (!rule.stripLeadingZeroTrunk) {
        return null
      }
      national = national.substring(1)
      if (national.isEmpty() || national.startsWith("0")) {
        return null
      }
      return national
    }

    // Handle pasted full number with selected dial code (e.g., 60123456789 under MY +60)
    if (national.startsWith(rule.dialCode)) {
      val remainder = national.substring(rule.dialCode.length)
      if (remainder.length in rule.nationalLengthRange && remainder.firstOrNull() in '1'..'9') {
        return remainder
      }
      if (rule.stripLeadingZeroTrunk && remainder.startsWith("0") && !remainder.startsWith("00")) {
        val stripped = remainder.substring(1)
        if (stripped.length in rule.nationalLengthRange && stripped.firstOrNull() in '1'..'9') {
          return stripped
        }
      }
    }

    return national.takeIf { it.isNotEmpty() && it[0] in '1'..'9' }
  }

  private fun formatMalaysiaNational(national: String): String =
    when {
      national.length == 10 && national.startsWith("11") ->
        "${national.substring(0, 2)}-${national.substring(2, 6)} ${national.substring(6)}"
      national.length == 9 && national.startsWith("1") ->
        "${national.substring(0, 2)}-${national.substring(2, 5)} ${national.substring(5)}"
      national.length == 8 && national.startsWith("3") ->
        "${national.substring(0, 1)}-${national.substring(1, 5)} ${national.substring(5)}"
      national.length == 8 ->
        "${national.substring(0, 2)}-${national.substring(2, 5)} ${national.substring(5)}"
      else -> groupGeneric(national)
    }

  private fun formatGenericInternational(digits: String): String {
    if (digits.length <= 4) return "+$digits"
    val ccLen = if (digits.length >= 10) 2 else 1
    return "+${digits.substring(0, ccLen)} ${groupGeneric(digits.substring(ccLen))}"
  }

  private fun groupGeneric(digits: String): String {
    if (digits.length <= 4) return digits
    val chunks = mutableListOf<String>()
    var idx = 0
    while (idx < digits.length) {
      val remaining = digits.length - idx
      val step = if (remaining <= 4) remaining else if (remaining == 5) 2 else 3
      chunks += digits.substring(idx, idx + step)
      idx += step
    }
    return chunks.joinToString(" ")
  }
}
