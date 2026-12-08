package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.model.CustomerOrderSummaryProjection
import com.example.data.repository.CustomerRepository
import com.example.data.storage.WhatsAppTemplatePreferences
import com.example.domain.util.PhoneNumberNormalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CustomerDetailUiState(
  val isLoading: Boolean = true,
  val customer: CustomerEntity? = null,
  val formattedPrimaryPhone: String = "",
  val formattedWhatsAppPhone: String? = null,
  val hasValidPrimaryPhone: Boolean = false,
  val hasValidWhatsAppTarget: Boolean = false,
  val effectiveWhatsAppE164: String? = null,
  val isSameWhatsAppAsPrimary: Boolean = false,
  val orderSummaries: List<CustomerOrderSummaryProjection> = emptyList(),
  val defaultWhatsAppTemplate: String = "",
  val isProcessingAction: Boolean = false,
  val feedbackMessage: String? = null,
)

class CustomerDetailViewModel(
  private val customerId: Long,
  private val customerRepository: CustomerRepository,
  private val whatsAppTemplatePreferences: WhatsAppTemplatePreferences,
) : ViewModel() {

  private val isProcessing = MutableStateFlow(false)
  private val feedbackMessage = MutableStateFlow<String?>(null)

  val uiState: StateFlow<CustomerDetailUiState> =
    combine(
        customerRepository.observeCustomerById(customerId),
        customerRepository.observeOrderSummariesForCustomer(customerId),
        whatsAppTemplatePreferences.defaultTemplate,
        isProcessing,
        feedbackMessage,
      ) { customer, orders, template, processing, feedback ->
        if (customer == null) {
          CustomerDetailUiState(
            isLoading = false,
            customer = null,
            orderSummaries = orders,
            defaultWhatsAppTemplate = template,
            isProcessingAction = processing,
            feedbackMessage = feedback,
          )
        } else {
          val validPrimary = PhoneNumberNormalizer.isCanonicalE164(customer.phone)
          val validWhatsApp = PhoneNumberNormalizer.isCanonicalE164(customer.whatsappPhone)
          val effectiveWhatsApp =
            when {
              validWhatsApp -> customer.whatsappPhone
              validPrimary -> customer.phone
              else -> null
            }
          val isSame =
            validPrimary &&
              validWhatsApp &&
              customer.phone != null &&
              customer.phone == customer.whatsappPhone

          CustomerDetailUiState(
            isLoading = false,
            customer = customer,
            formattedPrimaryPhone =
              if (validPrimary) {
                PhoneNumberNormalizer.formatForDisplay(customer.phone)
              } else {
                customer.phone.orEmpty()
              },
            formattedWhatsAppPhone =
              if (validWhatsApp) {
                PhoneNumberNormalizer.formatForDisplay(customer.whatsappPhone)
              } else {
                null
              },
            hasValidPrimaryPhone = validPrimary,
            hasValidWhatsAppTarget = effectiveWhatsApp != null,
            effectiveWhatsAppE164 = effectiveWhatsApp,
            isSameWhatsAppAsPrimary = isSame,
            orderSummaries = orders,
            defaultWhatsAppTemplate = template,
            isProcessingAction = processing,
            feedbackMessage = feedback,
          )
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue =
          CustomerDetailUiState(
            isLoading = true,
            defaultWhatsAppTemplate = whatsAppTemplatePreferences.getDefaultTemplate(),
          ),
      )

  fun archiveCustomer() {
    if (isProcessing.value) return
    viewModelScope.launch {
      isProcessing.value = true
      try {
        customerRepository.archiveCustomer(customerId)
        feedbackMessage.value = "Customer archived. Existing order history remains preserved."
      } catch (e: Exception) {
        feedbackMessage.value = e.message ?: "Unable to archive customer"
      } finally {
        isProcessing.value = false
      }
    }
  }

  fun restoreCustomer() {
    if (isProcessing.value) return
    viewModelScope.launch {
      isProcessing.value = true
      try {
        customerRepository.restoreCustomer(customerId)
        feedbackMessage.value = "Customer restored to active list."
      } catch (e: Exception) {
        feedbackMessage.value = e.message ?: "Unable to restore customer"
      } finally {
        isProcessing.value = false
      }
    }
  }

  fun saveDefaultWhatsAppTemplate(template: String) {
    whatsAppTemplatePreferences.saveDefaultTemplate(template)
    feedbackMessage.value = "Default WhatsApp template saved."
  }

  fun resetDefaultWhatsAppTemplate() {
    whatsAppTemplatePreferences.resetToDefault()
    feedbackMessage.value = "Default WhatsApp template restored."
  }

  fun clearFeedback() {
    feedbackMessage.value = null
  }
}
