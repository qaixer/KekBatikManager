package com.example.data.storage

import android.content.Context
import com.example.domain.util.WhatsAppLinkBuilder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists the user-editable default WhatsApp greeting template locally using SharedPreferences.
 * Defaults to the approved Malay template without customer-facing app branding.
 */
class WhatsAppTemplatePreferences(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _defaultTemplate = MutableStateFlow(readStoredTemplate())
  val defaultTemplate: StateFlow<String> = _defaultTemplate.asStateFlow()

  private val _supplierDefaultTemplate = MutableStateFlow(readStoredSupplierTemplate())
  val supplierDefaultTemplate: StateFlow<String> = _supplierDefaultTemplate.asStateFlow()

  fun getDefaultTemplate(): String = _defaultTemplate.value

  fun getSupplierDefaultTemplate(): String = _supplierDefaultTemplate.value

  fun saveDefaultTemplate(rawTemplate: String): String {
    val sanitized = rawTemplate.trim().ifEmpty { WhatsAppLinkBuilder.DEFAULT_MESSAGE_TEMPLATE }
    prefs.edit().putString(KEY_DEFAULT_TEMPLATE, sanitized).apply()
    _defaultTemplate.value = sanitized
    return sanitized
  }

  fun saveSupplierDefaultTemplate(rawTemplate: String): String {
    val sanitized =
      rawTemplate.trim().ifEmpty { WhatsAppLinkBuilder.DEFAULT_SUPPLIER_MESSAGE_TEMPLATE }
    prefs.edit().putString(KEY_SUPPLIER_DEFAULT_TEMPLATE, sanitized).apply()
    _supplierDefaultTemplate.value = sanitized
    return sanitized
  }

  fun resetToDefault(): String {
    prefs.edit().remove(KEY_DEFAULT_TEMPLATE).apply()
    _defaultTemplate.value = WhatsAppLinkBuilder.DEFAULT_MESSAGE_TEMPLATE
    return WhatsAppLinkBuilder.DEFAULT_MESSAGE_TEMPLATE
  }

  fun resetSupplierToDefault(): String {
    prefs.edit().remove(KEY_SUPPLIER_DEFAULT_TEMPLATE).apply()
    _supplierDefaultTemplate.value = WhatsAppLinkBuilder.DEFAULT_SUPPLIER_MESSAGE_TEMPLATE
    return WhatsAppLinkBuilder.DEFAULT_SUPPLIER_MESSAGE_TEMPLATE
  }

  private fun readStoredTemplate(): String {
    val stored = prefs.getString(KEY_DEFAULT_TEMPLATE, null)?.trim()
    return if (stored.isNullOrEmpty()) {
      WhatsAppLinkBuilder.DEFAULT_MESSAGE_TEMPLATE
    } else {
      stored
    }
  }

  private fun readStoredSupplierTemplate(): String {
    val stored = prefs.getString(KEY_SUPPLIER_DEFAULT_TEMPLATE, null)?.trim()
    return if (stored.isNullOrEmpty()) {
      WhatsAppLinkBuilder.DEFAULT_SUPPLIER_MESSAGE_TEMPLATE
    } else {
      stored
    }
  }

  companion object {
    const val PREFS_NAME = "kek_batik_customer_prefs"
    const val KEY_DEFAULT_TEMPLATE = "whatsapp_default_message_template"
    const val KEY_SUPPLIER_DEFAULT_TEMPLATE = "whatsapp_supplier_default_message_template"
  }
}
