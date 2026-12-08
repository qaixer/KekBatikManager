package com.example.domain.util

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object WhatsAppLinkBuilder {
  const val NAME_PLACEHOLDER = "{name}"
  const val DEFAULT_MESSAGE_TEMPLATE =
    "Hi {name}, terima kasih kerana menghubungi kami. Ada apa yang boleh kami bantu? 😊"
  const val DEFAULT_SUPPLIER_MESSAGE_TEMPLATE =
    "Hi {name}, kami dari pihak pengurusan. Ingin menghubungi pihak tuan/puan berkenaan urusan pembekalan. Terima kasih."

  private val BLANK_NAME_GREETING_REGEX =
    Regex("(?i)(hi|hai|hello|salam)\\s+\\{name\\}\\s*,")

  /**
   * Renders a WhatsApp message template by interpolating [customerName] into `{name}`.
   * When [customerName] is blank or null, collapses greeting commas cleanly without leaving
   * awkward whitespace or inserting any app branding.
   */
  fun renderMessage(template: String, customerName: String?): String {
    val base = template.trim()
    if (base.isEmpty()) return ""
    val trimmedName = customerName?.trim().orEmpty()
    if (trimmedName.isNotEmpty()) {
      return base.replace(NAME_PLACEHOLDER, trimmedName)
    }

    val collapsedGreeting =
      BLANK_NAME_GREETING_REGEX.replace(base) { match -> "${match.groupValues[1]}," }
    return collapsedGreeting
      .replace(NAME_PLACEHOLDER, "")
      .replace(Regex(" {2,}"), " ")
      .replace(Regex("\\s+,"), ",")
      .trim()
  }

  /**
   * Builds a `https://wa.me/<digits>?text=<encoded>` deep link.
   * Returns null if [e164Phone] is not a valid canonical E.164 phone number.
   */
  fun buildDeepLink(e164Phone: String?, message: String): String? {
    val digits = PhoneNumberNormalizer.toWhatsAppDigits(e164Phone) ?: return null
    val trimmedMessage = message.trim()
    if (trimmedMessage.isEmpty()) {
      return "https://wa.me/$digits"
    }
    val encodedMessage =
      URLEncoder.encode(trimmedMessage, StandardCharsets.UTF_8.name()).replace("+", "%20")
    return "https://wa.me/$digits?text=$encodedMessage"
  }
}
