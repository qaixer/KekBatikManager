package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.SupplierRepository
import com.example.domain.util.CountrySelection
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.validation.SupplierDuplicateMatch
import com.example.domain.validation.SupplierValidationException
import com.example.domain.validation.SupplierValidationField
import com.example.domain.validation.SupplierValidationResult
import com.example.domain.validation.SupplierValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SupplierFormUiState(
  val isEditMode: Boolean = false,
  val isLoading: Boolean = false,
  val isSaving: Boolean = false,
  val notFound: Boolean = false,
  val hasLegacyInvalidPhone: Boolean = false,
  val name: String = "",
  val nameError: String? = null,
  val contactPerson: String = "",
  val primaryCountry: CountrySelection = PhoneNumberNormalizer.DEFAULT_COUNTRY,
  val primaryPhoneInput: String = "",
  val primaryPhoneError: String? = null,
  val primaryPhonePreview: String? = null,
  val whatsappCountry: CountrySelection = PhoneNumberNormalizer.DEFAULT_COUNTRY,
  val whatsappPhoneInput: String = "",
  val whatsappPhoneError: String? = null,
  val whatsappPhonePreview: String? = null,
  val isWhatsAppManuallyEdited: Boolean = false,
  val email: String = "",
  val emailError: String? = null,
  val address: String = "",
  val notes: String = "",
  val duplicateMatches: List<SupplierDuplicateMatch> = emptyList(),
  val generalError: String? = null,
  val savedSupplierId: Long? = null,
)

class SupplierFormViewModel(
  private val supplierId: Long?,
  private val supplierRepository: SupplierRepository,
) : ViewModel() {

  private val _uiState =
    MutableStateFlow(
      SupplierFormUiState(
        isEditMode = supplierId != null,
        isLoading = supplierId != null,
      )
    )
  val uiState: StateFlow<SupplierFormUiState> = _uiState.asStateFlow()

  init {
    if (supplierId != null) {
      loadExistingSupplier(supplierId)
    }
  }

  private fun loadExistingSupplier(id: Long) {
    viewModelScope.launch {
      val existing = supplierRepository.getById(id)
      if (existing == null) {
        _uiState.update { it.copy(isLoading = false, notFound = true) }
        return@launch
      }

      val hasLegacyInvalid = !SupplierValidator.isValidStrictE164(existing.phone)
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
          contactPerson = existing.contactPerson.orEmpty(),
          primaryCountry = primaryCountry,
          primaryPhoneInput = primaryInput,
          primaryPhonePreview = previewNormalizedPhone(primaryInput, primaryCountry),
          whatsappCountry = whatsappCountry,
          whatsappPhoneInput = whatsappInput,
          whatsappPhonePreview = previewNormalizedPhone(whatsappInput, whatsappCountry),
          // Preserve existing WhatsApp choice (whether custom number or intentionally blank)
          isWhatsAppManuallyEdited = true,
          email = existing.email.orEmpty(),
          address = existing.address.orEmpty(),
          notes = existing.notes.orEmpty(),
        )
      }
    }
  }

  fun onNameChange(value: String) {
    _uiState.update { it.copy(name = value, nameError = null, generalError = null) }
  }

  fun onContactPersonChange(value: String) {
    _uiState.update { it.copy(contactPerson = value, generalError = null) }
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

  fun onEmailChange(value: String) {
    _uiState.update { it.copy(email = value, emailError = null, generalError = null) }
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
    saveSupplier(allowDuplicates = false)
  }

  fun confirmSaveDespiteDuplicates() {
    _uiState.update { it.copy(duplicateMatches = emptyList()) }
    saveSupplier(allowDuplicates = true)
  }

  private fun saveSupplier(allowDuplicates: Boolean) {
    val snapshot = _uiState.value
    if (snapshot.isSaving || snapshot.isLoading) return

    val nameResult = SupplierValidator.validateName(snapshot.name)
    val primaryPhoneResult =
      SupplierValidator.validatePrimaryPhone(snapshot.primaryPhoneInput, snapshot.primaryCountry)
    val whatsAppPhoneResult =
      SupplierValidator.validateOptionalWhatsAppPhone(
        snapshot.whatsappPhoneInput,
        snapshot.whatsappCountry,
      )
    val emailResult = SupplierValidator.validateOptionalEmail(snapshot.email)

    val nameError = (nameResult as? SupplierValidationResult.Invalid)?.message
    val primaryPhoneError = (primaryPhoneResult as? SupplierValidationResult.Invalid)?.message
    val whatsAppPhoneError = (whatsAppPhoneResult as? SupplierValidationResult.Invalid)?.message
    val emailError = (emailResult as? SupplierValidationResult.Invalid)?.message

    if (
      nameError != null ||
        primaryPhoneError != null ||
        whatsAppPhoneError != null ||
        emailError != null
    ) {
      _uiState.update {
        it.copy(
          nameError = nameError,
          primaryPhoneError = primaryPhoneError,
          whatsappPhoneError = whatsAppPhoneError,
          emailError = emailError,
          generalError = null,
        )
      }
      return
    }

    val validName = (nameResult as SupplierValidationResult.Valid).value
    val validPrimaryE164 = (primaryPhoneResult as SupplierValidationResult.Valid).value
    val validWhatsAppE164 = (whatsAppPhoneResult as SupplierValidationResult.Valid).value
    val validEmail = (emailResult as SupplierValidationResult.Valid).value

    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, generalError = null) }
      try {
        if (!allowDuplicates) {
          val matches =
            supplierRepository.findPotentialDuplicates(
              name = validName,
              normalizedPrimaryPhone = validPrimaryE164,
              normalizedWhatsAppPhone = validWhatsAppE164,
              normalizedEmail = validEmail,
              excludeSupplierId = supplierId,
            )
          if (matches.isNotEmpty()) {
            _uiState.update { it.copy(isSaving = false, duplicateMatches = matches) }
            return@launch
          }
        }

        val savedId =
          if (supplierId == null) {
            supplierRepository.createSupplier(
              name = validName,
              phone = validPrimaryE164,
              primaryCountry = snapshot.primaryCountry,
              contactPerson = snapshot.contactPerson,
              whatsappPhone = validWhatsAppE164,
              whatsappCountry = snapshot.whatsappCountry,
              email = validEmail,
              address = snapshot.address,
              notes = snapshot.notes,
            )
          } else {
            supplierRepository.updateSupplier(
              supplierId = supplierId,
              name = validName,
              phone = validPrimaryE164,
              primaryCountry = snapshot.primaryCountry,
              contactPerson = snapshot.contactPerson,
              whatsappPhone = validWhatsAppE164,
              whatsappCountry = snapshot.whatsappCountry,
              email = validEmail,
              address = snapshot.address,
              notes = snapshot.notes,
            )
            supplierId
          }

        _uiState.update {
          it.copy(
            isSaving = false,
            duplicateMatches = emptyList(),
            savedSupplierId = savedId,
          )
        }
      } catch (e: SupplierValidationException) {
        _uiState.update {
          it.copy(
            isSaving = false,
            nameError = if (e.field == SupplierValidationField.NAME) e.message else it.nameError,
            primaryPhoneError =
              if (e.field == SupplierValidationField.PRIMARY_PHONE) e.message
              else it.primaryPhoneError,
            whatsappPhoneError =
              if (e.field == SupplierValidationField.WHATSAPP_PHONE) e.message
              else it.whatsappPhoneError,
            emailError = if (e.field == SupplierValidationField.EMAIL) e.message else it.emailError,
            generalError = if (e.field == SupplierValidationField.GENERAL) e.message else null,
          )
        }
      } catch (e: Exception) {
        _uiState.update {
          it.copy(
            isSaving = false,
            generalError = e.message ?: "Unable to save supplier profile",
          )
        }
      }
    }
  }

  private fun previewNormalizedPhone(rawInput: String, country: CountrySelection): String? {
    if (rawInput.isBlank()) return null
    val result = SupplierValidator.validatePrimaryPhone(rawInput, country)
    return (result as? SupplierValidationResult.Valid)?.let {
      PhoneNumberNormalizer.formatForDisplay(it.value)
    }
  }
}
