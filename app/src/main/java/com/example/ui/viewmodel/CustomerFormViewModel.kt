package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.CustomerRepository
import com.example.domain.util.CountrySelection
import com.example.domain.util.PhoneNormalizationResult
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.validation.CustomerDuplicateMatch
import com.example.domain.validation.CustomerValidationException
import com.example.domain.validation.CustomerValidationField
import com.example.domain.validation.CustomerValidationResult
import com.example.domain.validation.CustomerValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CustomerFormUiState(
  val isEditMode: Boolean = false,
  val isLoading: Boolean = false,
  val isSaving: Boolean = false,
  val notFound: Boolean = false,
  val hasLegacyInvalidPhone: Boolean = false,
  val name: String = "",
  val nameError: String? = null,
  val primaryCountry: CountrySelection = PhoneNumberNormalizer.DEFAULT_COUNTRY,
  val primaryPhoneInput: String = "",
  val primaryPhoneError: String? = null,
  val primaryPhonePreview: String? = null,
  val whatsappCountry: CountrySelection = PhoneNumberNormalizer.DEFAULT_COUNTRY,
  val whatsappPhoneInput: String = "",
  val whatsappPhoneError: String? = null,
  val whatsappPhonePreview: String? = null,
  val isWhatsAppManuallyEdited: Boolean = false,
  val address: String = "",
  val notes: String = "",
  val duplicateMatches: List<CustomerDuplicateMatch> = emptyList(),
  val generalError: String? = null,
  val savedCustomerId: Long? = null,
)

class CustomerFormViewModel(
  private val customerId: Long?,
  private val customerRepository: CustomerRepository,
) : ViewModel() {

  private val _uiState =
    MutableStateFlow(
      CustomerFormUiState(
        isEditMode = customerId != null,
        isLoading = customerId != null,
      )
    )
  val uiState: StateFlow<CustomerFormUiState> = _uiState.asStateFlow()

  init {
    if (customerId != null) {
      loadExistingCustomer(customerId)
    }
  }

  private fun loadExistingCustomer(id: Long) {
    viewModelScope.launch {
      val existing = customerRepository.getById(id)
      if (existing == null) {
        _uiState.update { it.copy(isLoading = false, notFound = true) }
        return@launch
      }

      val hasLegacyInvalid = !PhoneNumberNormalizer.isCanonicalE164(existing.phone)
      val (primaryCountry, primaryInput) = PhoneNumberNormalizer.splitForFormInput(existing.phone)
      val hasSavedWhatsApp = !existing.whatsappPhone.isNullOrBlank()
      val (whatsappCountry, whatsappInput) =
        if (hasSavedWhatsApp) {
          PhoneNumberNormalizer.splitForFormInput(existing.whatsappPhone)
        } else {
          primaryCountry to ""
        }

      _uiState.update {
        it.copy(
          isLoading = false,
          notFound = false,
          hasLegacyInvalidPhone = hasLegacyInvalid,
          name = existing.name,
          primaryCountry = primaryCountry,
          primaryPhoneInput = primaryInput,
          primaryPhonePreview = previewNormalizedPhone(primaryInput, primaryCountry),
          whatsappCountry = whatsappCountry,
          whatsappPhoneInput = whatsappInput,
          whatsappPhonePreview = previewNormalizedPhone(whatsappInput, whatsappCountry),
          // Treat saved WhatsApp number as manually confirmed; keep auto-copy active if legacy NULL
          isWhatsAppManuallyEdited = hasSavedWhatsApp,
          address = existing.address.orEmpty(),
          notes = existing.notes.orEmpty(),
        )
      }
    }
  }

  fun onNameChange(value: String) {
    _uiState.update {
      it.copy(name = value, nameError = null, generalError = null)
    }
  }

  fun onPrimaryCountryChange(country: CountrySelection) {
    _uiState.update { current ->
      val nextPrimaryPreview = previewNormalizedPhone(current.primaryPhoneInput, country)
      if (!current.isWhatsAppManuallyEdited) {
        current.copy(
          primaryCountry = country,
          primaryPhoneError = null,
          primaryPhonePreview = nextPrimaryPreview,
          whatsappCountry = country,
          whatsappPhoneError = null,
          whatsappPhonePreview = previewNormalizedPhone(current.whatsappPhoneInput, country),
          generalError = null,
        )
      } else {
        current.copy(
          primaryCountry = country,
          primaryPhoneError = null,
          primaryPhonePreview = nextPrimaryPreview,
          generalError = null,
        )
      }
    }
  }

  fun onPrimaryPhoneChange(value: String) {
    _uiState.update { current ->
      val nextPrimaryPreview = previewNormalizedPhone(value, current.primaryCountry)
      if (!current.isWhatsAppManuallyEdited) {
        current.copy(
          primaryPhoneInput = value,
          primaryPhoneError = null,
          primaryPhonePreview = nextPrimaryPreview,
          whatsappCountry = current.primaryCountry,
          whatsappPhoneInput = value,
          whatsappPhoneError = null,
          whatsappPhonePreview = nextPrimaryPreview,
          generalError = null,
        )
      } else {
        current.copy(
          primaryPhoneInput = value,
          primaryPhoneError = null,
          primaryPhonePreview = nextPrimaryPreview,
          generalError = null,
        )
      }
    }
  }

  fun onWhatsAppCountryChange(country: CountrySelection) {
    _uiState.update { current ->
      current.copy(
        whatsappCountry = country,
        whatsappPhoneError = null,
        whatsappPhonePreview = previewNormalizedPhone(current.whatsappPhoneInput, country),
        isWhatsAppManuallyEdited = true,
        generalError = null,
      )
    }
  }

  fun onWhatsAppPhoneChange(value: String) {
    _uiState.update { current ->
      current.copy(
        whatsappPhoneInput = value,
        whatsappPhoneError = null,
        whatsappPhonePreview = previewNormalizedPhone(value, current.whatsappCountry),
        isWhatsAppManuallyEdited = true,
        generalError = null,
      )
    }
  }

  fun syncWhatsAppWithPrimary() {
    _uiState.update { current ->
      val syncedPreview = previewNormalizedPhone(current.primaryPhoneInput, current.primaryCountry)
      current.copy(
        whatsappCountry = current.primaryCountry,
        whatsappPhoneInput = current.primaryPhoneInput,
        whatsappPhoneError = null,
        whatsappPhonePreview = syncedPreview,
        isWhatsAppManuallyEdited = false,
        generalError = null,
      )
    }
  }

  fun onAddressChange(value: String) {
    _uiState.update { it.copy(address = value, generalError = null) }
  }

  fun onNotesChange(value: String) {
    _uiState.update { it.copy(notes = value, generalError = null) }
  }

  fun dismissDuplicateWarning() {
    _uiState.update { it.copy(duplicateMatches = emptyList()) }
  }

  fun onSaveClicked() {
    saveCustomer(allowDuplicates = false)
  }

  fun confirmSaveDespiteDuplicates() {
    _uiState.update { it.copy(duplicateMatches = emptyList()) }
    saveCustomer(allowDuplicates = true)
  }

  private fun saveCustomer(allowDuplicates: Boolean) {
    val snapshot = _uiState.value
    if (snapshot.isSaving || snapshot.isLoading) return

    val nameResult = CustomerValidator.validateName(snapshot.name)
    val primaryPhoneResult =
      CustomerValidator.validatePrimaryPhone(snapshot.primaryPhoneInput, snapshot.primaryCountry)
    val whatsAppPhoneResult =
      CustomerValidator.validateOptionalWhatsAppPhone(
        snapshot.whatsappPhoneInput,
        snapshot.whatsappCountry,
      )

    val nameError = (nameResult as? CustomerValidationResult.Invalid)?.message
    val primaryPhoneError = (primaryPhoneResult as? CustomerValidationResult.Invalid)?.message
    val whatsAppPhoneError = (whatsAppPhoneResult as? CustomerValidationResult.Invalid)?.message

    if (nameError != null || primaryPhoneError != null || whatsAppPhoneError != null) {
      _uiState.update {
        it.copy(
          nameError = nameError,
          primaryPhoneError = primaryPhoneError,
          whatsappPhoneError = whatsAppPhoneError,
          generalError = null,
        )
      }
      return
    }

    val validName = (nameResult as CustomerValidationResult.Valid).value
    val validPrimaryE164 = (primaryPhoneResult as CustomerValidationResult.Valid).value
    val validWhatsAppE164 = (whatsAppPhoneResult as CustomerValidationResult.Valid).value

    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, generalError = null) }
      try {
        if (!allowDuplicates) {
          val matches =
            customerRepository.findPotentialDuplicates(
              name = validName,
              normalizedPrimaryPhone = validPrimaryE164,
              normalizedWhatsAppPhone = validWhatsAppE164,
              excludeCustomerId = customerId,
            )
          if (matches.isNotEmpty()) {
            _uiState.update { it.copy(isSaving = false, duplicateMatches = matches) }
            return@launch
          }
        }

        val savedId =
          if (customerId == null) {
            customerRepository.createCustomer(
              name = validName,
              phone = validPrimaryE164,
              primaryCountry = snapshot.primaryCountry,
              whatsappPhone = validWhatsAppE164,
              whatsappCountry = snapshot.whatsappCountry,
              copyPhoneToWhatsAppIfBlank = false,
              address = snapshot.address,
              notes = snapshot.notes,
            )
          } else {
            customerRepository.updateCustomer(
              customerId = customerId,
              name = validName,
              phone = validPrimaryE164,
              primaryCountry = snapshot.primaryCountry,
              whatsappPhone = validWhatsAppE164,
              whatsappCountry = snapshot.whatsappCountry,
              address = snapshot.address,
              notes = snapshot.notes,
            )
            customerId
          }

        _uiState.update {
          it.copy(
            isSaving = false,
            duplicateMatches = emptyList(),
            savedCustomerId = savedId,
          )
        }
      } catch (e: CustomerValidationException) {
        _uiState.update {
          it.copy(
            isSaving = false,
            nameError = if (e.field == CustomerValidationField.NAME) e.message else it.nameError,
            primaryPhoneError =
              if (e.field == CustomerValidationField.PRIMARY_PHONE) e.message
              else it.primaryPhoneError,
            whatsappPhoneError =
              if (e.field == CustomerValidationField.WHATSAPP_PHONE) e.message
              else it.whatsappPhoneError,
            generalError = if (e.field == CustomerValidationField.GENERAL) e.message else null,
          )
        }
      } catch (e: Exception) {
        _uiState.update {
          it.copy(
            isSaving = false,
            generalError = e.message ?: "Unable to save customer profile",
          )
        }
      }
    }
  }

  private fun previewNormalizedPhone(rawInput: String, country: CountrySelection): String? {
    if (rawInput.isBlank()) return null
    val result = PhoneNumberNormalizer.normalize(rawInput, country)
    return (result as? PhoneNormalizationResult.Valid)?.let {
      PhoneNumberNormalizer.formatForDisplay(it.e164)
    }
  }
}
