package com.example.ui.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.validation.SupplierValidationResult
import com.example.domain.validation.SupplierValidator

sealed class ContactIntentResult {
  data class Launched(val uri: String) : ContactIntentResult()

  data object Unavailable : ContactIntentResult()

  data object InvalidInput : ContactIntentResult()
}

object ContactIntentLauncher {
  private val STRIP_FORMATTING_REGEX = Regex("[\\s\\-()]")
  private val DIALABLE_FALLBACK_REGEX = Regex("^\\+?\\d{5,15}$")

  fun openDialer(context: Context, phone: String?): ContactIntentResult {
    val dialable = normalizeDialablePhone(phone) ?: return ContactIntentResult.InvalidInput
    val uri = Uri.parse("tel:$dialable")
    val intent = Intent(Intent.ACTION_DIAL, uri)
    return launchIntent(context, intent, uri.toString())
  }

  fun openEmail(context: Context, email: String?): ContactIntentResult {
    val validatedEmail =
      when (val r = SupplierValidator.validateOptionalEmail(email)) {
        is SupplierValidationResult.Valid -> r.value
        is SupplierValidationResult.Invalid -> null
      } ?: return ContactIntentResult.InvalidInput

    val uri = Uri.fromParts("mailto", validatedEmail, null)
    val intent =
      Intent(Intent.ACTION_SENDTO, uri).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(validatedEmail))
      }
    return launchIntent(context, intent, uri.toString())
  }

  internal fun normalizeDialablePhone(phone: String?): String? {
    val trimmed = phone?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (SupplierValidator.isValidStrictE164(trimmed)) return trimmed
    val legacyNormalized = SupplierValidator.normalizeLegacyPhoneForMigration(trimmed)
    if (legacyNormalized != null) return legacyNormalized
    val stripped = trimmed.replace(STRIP_FORMATTING_REGEX, "")
    if (DIALABLE_FALLBACK_REGEX.matches(stripped)) return stripped
    // Try PhoneNumberNormalizer with Malaysia default if local number has spaces/punctuation
    val normalized =
      (PhoneNumberNormalizer.normalizeLegacyForMigration(trimmed)
        ?: return null)
    return normalized
  }

  private fun launchIntent(
    context: Context,
    intent: Intent,
    uriString: String,
  ): ContactIntentResult {
    if (intent.resolveActivity(context.packageManager) == null) {
      return ContactIntentResult.Unavailable
    }
    if (context !is Activity) {
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
      context.startActivity(intent)
      ContactIntentResult.Launched(uriString)
    } catch (_: ActivityNotFoundException) {
      ContactIntentResult.Unavailable
    } catch (_: SecurityException) {
      ContactIntentResult.Unavailable
    }
  }
}
