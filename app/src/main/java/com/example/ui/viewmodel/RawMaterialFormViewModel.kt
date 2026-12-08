package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.RawMaterialEntity
import com.example.data.local.entity.SupplierEntity
import com.example.data.repository.InventoryRepository
import com.example.data.repository.SupplierRepository
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.UnitDimension
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.UnitConverter
import com.example.domain.validation.RawMaterialValidationException
import com.example.domain.validation.RawMaterialValidationField
import com.example.domain.validation.RawMaterialValidationResult
import com.example.domain.validation.RawMaterialValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

data class RawMaterialFormUiState(
  val isLoading: Boolean = false,
  val notFound: Boolean = false,
  val isEditMode: Boolean = false,
  val isDimensionLocked: Boolean = false,
  val lockedDimension: UnitDimension? = null,
  val name: String = "",
  val category: String = "",
  val selectedUnit: MeasurementUnit = MeasurementUnit.KG,
  val reorderThresholdInput: String = "0",
  val referenceCostRmInput: String = "",
  val referenceQtyInput: String = "1",
  val selectedSupplierId: Long? = null,
  val preservedLegacySupplierLabel: String? = null,
  val selectableSuppliers: List<SupplierEntity> = emptyList(),
  val nameError: String? = null,
  val unitError: String? = null,
  val reorderThresholdError: String? = null,
  val referenceCostError: String? = null,
  val referenceQtyError: String? = null,
  val supplierError: String? = null,
  val generalError: String? = null,
  val duplicateMatches: List<RawMaterialEntity> = emptyList(),
  val isSaving: Boolean = false,
  val savedMaterialId: Long? = null,
)

class RawMaterialFormViewModel(
  private val rawMaterialId: Long?,
  private val inventoryRepository: InventoryRepository,
  private val supplierRepository: SupplierRepository,
) : ViewModel() {

  private val _uiState =
    MutableStateFlow(
      RawMaterialFormUiState(
        isLoading = rawMaterialId != null,
        isEditMode = rawMaterialId != null,
      )
    )
  val uiState: StateFlow<RawMaterialFormUiState> = _uiState.asStateFlow()

  private var existingDefaultSupplierId: Long? = null

  init {
    observeSuppliers()
    if (rawMaterialId != null) {
      loadExistingMaterial(rawMaterialId)
    }
  }

  private fun observeSuppliers() {
    viewModelScope.launch {
      supplierRepository.observeSelectableActiveSuppliers().collectLatest { suppliers ->
        _uiState.value = _uiState.value.copy(selectableSuppliers = suppliers)
      }
    }
  }

  private fun loadExistingMaterial(id: Long) {
    viewModelScope.launch {
      val existing = inventoryRepository.getRawMaterialById(id)
      if (existing == null) {
        _uiState.value = _uiState.value.copy(isLoading = false, notFound = true)
        return@launch
      }
      val dimensionLocked = inventoryRepository.isRawMaterialDimensionLocked(id)
      existingDefaultSupplierId = existing.defaultSupplierId
      val linkedSupplier =
        existing.defaultSupplierId?.let { supplierRepository.getById(it) }
      val legacySupplierLabel =
        if (linkedSupplier != null && !linkedSupplier.isActive) {
          "${linkedSupplier.name} (Archived)"
        } else {
          linkedSupplier?.name
        }

      _uiState.value =
        _uiState.value.copy(
          isLoading = false,
          notFound = false,
          isEditMode = true,
          isDimensionLocked = dimensionLocked,
          lockedDimension = if (dimensionLocked) existing.dimension else null,
          name = existing.name,
          category = existing.category.orEmpty(),
          selectedUnit = existing.displayUnit,
          reorderThresholdInput = formatEditableQuantity(existing.reorderThresholdBase, existing.displayUnit),
          referenceCostRmInput =
            if (existing.referenceCostSen > 0L) {
              MoneyFormatter.formatSen(existing.referenceCostSen, includePrefix = false).replace(",", "")
            } else {
              ""
            },
          referenceQtyInput = formatEditableQuantity(existing.referenceQtyBase, existing.displayUnit),
          selectedSupplierId = existing.defaultSupplierId,
          preservedLegacySupplierLabel = legacySupplierLabel,
        )
    }
  }

  fun onNameChange(value: String) {
    _uiState.value =
      _uiState.value.copy(
        name = value,
        nameError = null,
        generalError = null,
      )
  }

  fun onCategoryChange(value: String) {
    _uiState.value = _uiState.value.copy(category = value, generalError = null)
  }

  fun onUnitSelected(unit: MeasurementUnit) {
    val current = _uiState.value
    if (current.isDimensionLocked && current.lockedDimension != null && unit.dimension != current.lockedDimension) {
      _uiState.value = current.copy(unitError = RawMaterialValidator.ERROR_DIMENSION_LOCKED)
      return
    }
    _uiState.value =
      current.copy(
        selectedUnit = unit,
        unitError = null,
        reorderThresholdError = null,
        referenceQtyError = null,
        generalError = null,
      )
  }

  fun onReorderThresholdChange(value: String) {
    _uiState.value =
      _uiState.value.copy(
        reorderThresholdInput = value,
        reorderThresholdError = null,
        generalError = null,
      )
  }

  fun onReferenceCostChange(value: String) {
    _uiState.value =
      _uiState.value.copy(
        referenceCostRmInput = value,
        referenceCostError = null,
        generalError = null,
      )
  }

  fun onReferenceQtyChange(value: String) {
    _uiState.value =
      _uiState.value.copy(
        referenceQtyInput = value,
        referenceQtyError = null,
        generalError = null,
      )
  }

  fun onSupplierSelected(supplierId: Long?) {
    val selectedName =
      supplierId?.let { id ->
        _uiState.value.selectableSuppliers.firstOrNull { it.id == id }?.name
      }
    _uiState.value =
      _uiState.value.copy(
        selectedSupplierId = supplierId,
        preservedLegacySupplierLabel = selectedName,
        supplierError = null,
        generalError = null,
      )
  }

  fun onSaveClicked() {
    submit(skipDuplicateCheck = false)
  }

  fun confirmSaveDespiteDuplicates() {
    _uiState.value = _uiState.value.copy(duplicateMatches = emptyList())
    submit(skipDuplicateCheck = true)
  }

  fun dismissDuplicateWarning() {
    _uiState.value = _uiState.value.copy(duplicateMatches = emptyList())
  }

  private fun submit(skipDuplicateCheck: Boolean) {
    val snapshot = _uiState.value
    if (snapshot.isSaving) return

    val nameResult = RawMaterialValidator.validateName(snapshot.name)
    val thresholdResult =
      RawMaterialValidator.validateReorderThreshold(
        rawInput = snapshot.reorderThresholdInput,
        unit = snapshot.selectedUnit,
      )
    val refBasisResult =
      RawMaterialValidator.validateReferenceBasis(
        rawCostRmInput = snapshot.referenceCostRmInput,
        rawReferenceQtyInput = snapshot.referenceQtyInput,
        unit = snapshot.selectedUnit,
      )

    var nameErr: String? = null
    var thresholdErr: String? = null
    var costErr: String? = null
    var qtyErr: String? = null
    var unitErr: String? = null

    if (nameResult is RawMaterialValidationResult.Invalid) nameErr = nameResult.message
    if (thresholdResult is RawMaterialValidationResult.Invalid) thresholdErr = thresholdResult.message
    if (refBasisResult is RawMaterialValidationResult.Invalid) {
      when (refBasisResult.field) {
        RawMaterialValidationField.REFERENCE_COST -> costErr = refBasisResult.message
        RawMaterialValidationField.REFERENCE_QTY -> qtyErr = refBasisResult.message
        else -> costErr = refBasisResult.message
      }
    }
    if (
      snapshot.isDimensionLocked &&
        snapshot.lockedDimension != null &&
        snapshot.selectedUnit.dimension != snapshot.lockedDimension
    ) {
      unitErr = RawMaterialValidator.ERROR_DIMENSION_LOCKED
    }

    if (
      nameErr != null ||
        thresholdErr != null ||
        costErr != null ||
        qtyErr != null ||
        unitErr != null
    ) {
      _uiState.value =
        snapshot.copy(
          nameError = nameErr,
          reorderThresholdError = thresholdErr,
          referenceCostError = costErr,
          referenceQtyError = qtyErr,
          unitError = unitErr,
        )
      return
    }

    val validName = (nameResult as RawMaterialValidationResult.Valid).value
    val validThresholdBase = (thresholdResult as RawMaterialValidationResult.Valid).value
    val (validCostSen, validRefQtyBase) = (refBasisResult as RawMaterialValidationResult.Valid).value

    _uiState.value = snapshot.copy(isSaving = true, generalError = null)

    viewModelScope.launch {
      try {
        if (!skipDuplicateCheck) {
          val duplicates =
            inventoryRepository.findPotentialDuplicateRawMaterials(
              candidateName = validName,
              excludeMaterialId = rawMaterialId,
            )
          if (duplicates.isNotEmpty()) {
            _uiState.value =
              _uiState.value.copy(
                isSaving = false,
                duplicateMatches = duplicates,
              )
            return@launch
          }
        }

        val savedId =
          if (rawMaterialId == null) {
            inventoryRepository.createRawMaterial(
              name = validName,
              displayUnit = snapshot.selectedUnit,
              reorderThresholdBase = validThresholdBase,
              referenceCostSen = validCostSen,
              referenceQtyBase = validRefQtyBase,
              category = snapshot.category,
              defaultSupplierId = snapshot.selectedSupplierId,
            )
          } else {
            inventoryRepository.updateRawMaterial(
              rawMaterialId = rawMaterialId,
              name = validName,
              displayUnit = snapshot.selectedUnit,
              reorderThresholdBase = validThresholdBase,
              referenceCostSen = validCostSen,
              referenceQtyBase = validRefQtyBase,
              category = snapshot.category,
              defaultSupplierId = snapshot.selectedSupplierId,
            )
            rawMaterialId
          }

        _uiState.value =
          _uiState.value.copy(
            isSaving = false,
            savedMaterialId = savedId,
          )
      } catch (e: RawMaterialValidationException) {
        _uiState.value =
          _uiState.value.copy(
            isSaving = false,
            nameError = if (e.field == RawMaterialValidationField.NAME) e.message else null,
            unitError = if (e.field == RawMaterialValidationField.UNIT) e.message else null,
            reorderThresholdError =
              if (e.field == RawMaterialValidationField.REORDER_THRESHOLD) e.message else null,
            referenceCostError =
              if (e.field == RawMaterialValidationField.REFERENCE_COST) e.message else null,
            referenceQtyError =
              if (e.field == RawMaterialValidationField.REFERENCE_QTY) e.message else null,
            supplierError = if (e.field == RawMaterialValidationField.SUPPLIER) e.message else null,
            generalError = if (e.field == RawMaterialValidationField.GENERAL) e.message else null,
          )
      } catch (e: Exception) {
        _uiState.value =
          _uiState.value.copy(
            isSaving = false,
            generalError = e.message ?: "Unable to save raw material",
          )
      }
    }
  }

  companion object {
    fun formatEditableQuantity(baseQuantity: Long, unit: MeasurementUnit): String {
      val formatted = UnitConverter.formatBaseQuantity(baseQuantity, unit)
      return formatted.substringBefore(" ")
    }
  }
}
