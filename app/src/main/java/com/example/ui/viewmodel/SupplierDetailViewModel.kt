package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.model.SupplierRawMaterialSummary
import com.example.data.repository.SupplierRepository
import com.example.data.storage.WhatsAppTemplatePreferences
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.validation.SupplierValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SupplierDetailUiState(
  val isLoading: Boolean = true,
  val supplier: SupplierEntity? = null,
  val formattedPrimaryPhone: String = "",
  val formattedWhatsAppPhone: String? = null,
  val hasValidPrimaryPhone: Boolean = false,
  val hasValidWhatsAppNumber: Boolean = false,
  val whatsAppTargetE164: String? = null,
  val isSameWhatsAppAsPrimary: Boolean = false,
  val hasEmail: Boolean = false,
  val linkedRawMaterials: List<SupplierRawMaterialSummary> = emptyList(),
  val defaultWhatsAppTemplate: String = "",
  val isProcessingAction: Boolean = false,
  val feedbackMessage: String? = null,
)

class SupplierDetailViewModel(
  private val supplierId: Long,
  private val supplierRepository: SupplierRepository,
  private val whatsAppTemplatePreferences: WhatsAppTemplatePreferences,
) : ViewModel() {

  private val isProcessing = MutableStateFlow(false)
  private val feedbackMessage = MutableStateFlow<String?>(null)

  val uiState: StateFlow<SupplierDetailUiState> =
    combine(
        supplierRepository.observeSupplierById(supplierId),
        supplierRepository.observeLinkedRawMaterials(supplierId),
        whatsAppTemplatePreferences.supplierDefaultTemplate,
        isProcessing,
        feedbackMessage,
      ) { supplier, rawMaterials, template, processing, feedback ->
        if (supplier == null) {
          SupplierDetailUiState(
            isLoading = false,
            supplier = null,
            linkedRawMaterials = rawMaterials,
            defaultWhatsAppTemplate = template,
            isProcessingAction = processing,
            feedbackMessage = feedback,
          )
        } else {
          val validPrimary = SupplierValidator.isValidStrictE164(supplier.phone)
          val validWhatsApp = SupplierValidator.isValidStrictE164(supplier.whatsappPhone)
          val whatsAppTarget = supplier.whatsappPhone.takeIf { validWhatsApp }
          val isSame =
            validPrimary &&
              validWhatsApp &&
              supplier.phone != null &&
              supplier.phone == supplier.whatsappPhone

          SupplierDetailUiState(
            isLoading = false,
            supplier = supplier,
            formattedPrimaryPhone =
              if (validPrimary) {
                PhoneNumberNormalizer.formatForDisplay(supplier.phone)
              } else {
                supplier.phone.orEmpty()
              },
            formattedWhatsAppPhone =
              if (validWhatsApp) {
                PhoneNumberNormalizer.formatForDisplay(supplier.whatsappPhone)
              } else {
                null
              },
            hasValidPrimaryPhone = validPrimary,
            hasValidWhatsAppNumber = validWhatsApp,
            whatsAppTargetE164 = whatsAppTarget,
            isSameWhatsAppAsPrimary = isSame,
            hasEmail = !supplier.email.isNullOrBlank(),
            linkedRawMaterials = rawMaterials,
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
          SupplierDetailUiState(
            isLoading = true,
            defaultWhatsAppTemplate = whatsAppTemplatePreferences.getSupplierDefaultTemplate(),
          ),
      )

  fun archiveSupplier() {
    if (isProcessing.value) return
    viewModelScope.launch {
      isProcessing.value = true
      try {
        supplierRepository.archiveSupplier(supplierId)
        feedbackMessage.value =
          "Supplier archived. Existing raw material references remain preserved."
      } catch (e: Exception) {
        feedbackMessage.value = e.message ?: "Unable to archive supplier"
      } finally {
        isProcessing.value = false
      }
    }
  }

  fun restoreSupplier() {
    if (isProcessing.value) return
    viewModelScope.launch {
      isProcessing.value = true
      try {
        supplierRepository.restoreSupplier(supplierId)
        feedbackMessage.value = "Supplier restored to active list."
      } catch (e: Exception) {
        feedbackMessage.value = e.message ?: "Unable to restore supplier"
      } finally {
        isProcessing.value = false
      }
    }
  }

  fun saveDefaultWhatsAppTemplate(template: String) {
    whatsAppTemplatePreferences.saveSupplierDefaultTemplate(template)
    feedbackMessage.value = "Default WhatsApp template saved."
  }

  fun resetDefaultWhatsAppTemplate() {
    whatsAppTemplatePreferences.resetSupplierToDefault()
    feedbackMessage.value = "Default WhatsApp template restored."
  }

  fun showFeedback(message: String) {
    feedbackMessage.value = message
  }

  fun clearFeedback() {
    feedbackMessage.value = null
  }
}
