package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.model.RawMaterialListProjection
import com.example.data.local.model.StockMovementWithSupplierProjection
import com.example.data.repository.InventoryRepository
import com.example.data.repository.SupplierRepository
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.RawMovementType
import com.example.domain.model.SourceReferenceType
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.UnitConverter
import com.example.domain.validation.InsufficientStockException
import com.example.domain.validation.RawMaterialValidationException
import com.example.domain.validation.RawMaterialValidationField
import com.example.domain.validation.RawMaterialValidationResult
import com.example.domain.validation.RawMaterialValidator
import com.example.ui.components.BadgeTone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

enum class MovementSheetMode {
  STOCK_IN,
  ADJUSTMENT,
  SUPPLIER_RETURN,
}

data class MovementSheetDraft(
  val quantityInput: String = "",
  val selectedUnit: MeasurementUnit = MeasurementUnit.KG,
  val isOutboundAdjustment: Boolean = false,
  val costRmInput: String = "",
  val selectedSupplierId: Long? = null,
  val notes: String = "",
  val quantityError: String? = null,
  val costError: String? = null,
  val supplierError: String? = null,
  val generalError: String? = null,
  val isSubmitting: Boolean = false,
  val pendingTransactionRef: String = "",
)

data class RawMaterialMovementItemUi(
  val id: Long,
  val movementType: RawMovementType,
  val sourceType: SourceReferenceType,
  val sourceId: Long?,
  val titleLabel: String,
  val badgeTone: BadgeTone,
  val signedQuantityDisplay: String,
  val baseDeltaDisplay: String?,
  val costFormatted: String?,
  val supplierAttributionLabel: String?,
  val notes: String?,
  val createdAt: Long,
)

data class RawMaterialDetailUiState(
  val isLoading: Boolean = true,
  val material: RawMaterialListProjection? = null,
  val onHandFormatted: String = "0",
  val thresholdFormatted: String = "0",
  val referenceCostFormatted: String = "Not set",
  val stockStatus: RawMaterialStockStatus = RawMaterialStockStatus.OUT_OF_STOCK,
  val movements: List<RawMaterialMovementItemUi> = emptyList(),
  val selectableSuppliers: List<SupplierEntity> = emptyList(),
  val compatibleUnits: List<MeasurementUnit> = emptyList(),
  val activeSheet: MovementSheetMode? = null,
  val movementDraft: MovementSheetDraft = MovementSheetDraft(),
  val isProcessingLifecycle: Boolean = false,
  val feedbackMessage: String? = null,
)

private data class RawMaterialDetailInteractionState(
  val activeSheet: MovementSheetMode? = null,
  val movementDraft: MovementSheetDraft = MovementSheetDraft(),
  val isProcessingLifecycle: Boolean = false,
  val feedbackMessage: String? = null,
)

class RawMaterialDetailViewModel(
  private val rawMaterialId: Long,
  private val inventoryRepository: InventoryRepository,
  supplierRepository: SupplierRepository,
) : ViewModel() {

  private val interactionState = MutableStateFlow(RawMaterialDetailInteractionState())

  val uiState: StateFlow<RawMaterialDetailUiState> =
    combine(
        inventoryRepository.observeRawMaterialDetailProjection(rawMaterialId),
        inventoryRepository.observeStockMovementsWithSupplier(rawMaterialId),
        supplierRepository.observeSelectableActiveSuppliers(),
        interactionState,
      ) { material, movements, suppliers, interaction ->
        if (material == null) {
          RawMaterialDetailUiState(
            isLoading = false,
            material = null,
            selectableSuppliers = suppliers,
            activeSheet = interaction.activeSheet,
            movementDraft = interaction.movementDraft,
            isProcessingLifecycle = interaction.isProcessingLifecycle,
            feedbackMessage = interaction.feedbackMessage,
          )
        } else {
          val compatibleUnits = MeasurementUnit.entries.filter { it.dimension == material.dimension }
          RawMaterialDetailUiState(
            isLoading = false,
            material = material,
            onHandFormatted =
              UnitConverter.formatBaseQuantity(material.onHandBase, material.displayUnit),
            thresholdFormatted =
              UnitConverter.formatBaseQuantity(material.reorderThresholdBase, material.displayUnit),
            referenceCostFormatted =
              InventoryViewModel.formatReferenceCost(material) ?: "Not set",
            stockStatus = InventoryViewModel.resolveStockStatus(material),
            movements = movements.map { toMovementItemUi(it, material.displayUnit) },
            selectableSuppliers = suppliers,
            compatibleUnits = compatibleUnits,
            activeSheet = interaction.activeSheet,
            movementDraft = interaction.movementDraft,
            isProcessingLifecycle = interaction.isProcessingLifecycle,
            feedbackMessage = interaction.feedbackMessage,
          )
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RawMaterialDetailUiState(),
      )

  fun openMovementSheet(mode: MovementSheetMode) {
    val current = uiState.value
    val material = current.material ?: return
    if (!material.isActive) {
      interactionState.value =
        interactionState.value.copy(
          feedbackMessage = "Restore this archived material before recording stock movements."
        )
      return
    }
    val preselectedSupplierId =
      material.defaultSupplierId?.takeIf { defaultId ->
        current.selectableSuppliers.any { it.id == defaultId }
      }
    val txPrefix =
      when (mode) {
        MovementSheetMode.STOCK_IN -> "RAW_IN"
        MovementSheetMode.ADJUSTMENT -> "RAW_ADJ"
        MovementSheetMode.SUPPLIER_RETURN -> "RAW_RET"
      }
    interactionState.value =
      interactionState.value.copy(
        activeSheet = mode,
        movementDraft =
          MovementSheetDraft(
            selectedUnit = material.displayUnit,
            isOutboundAdjustment = false,
            selectedSupplierId =
              if (mode == MovementSheetMode.ADJUSTMENT) null else preselectedSupplierId,
            pendingTransactionRef = "$txPrefix:$rawMaterialId:${UUID.randomUUID()}",
          ),
      )
  }

  fun dismissMovementSheet() {
    interactionState.value =
      interactionState.value.copy(
        activeSheet = null,
        movementDraft = MovementSheetDraft(),
      )
  }

  fun onDraftQuantityChange(value: String) {
    updateDraft { it.copy(quantityInput = value, quantityError = null, generalError = null) }
  }

  fun onDraftUnitSelected(unit: MeasurementUnit) {
    updateDraft { it.copy(selectedUnit = unit, quantityError = null, generalError = null) }
  }

  fun onDraftAdjustmentDirectionChange(isOutbound: Boolean) {
    updateDraft {
      it.copy(
        isOutboundAdjustment = isOutbound,
        quantityError = null,
        generalError = null,
      )
    }
  }

  fun onDraftCostChange(value: String) {
    updateDraft { it.copy(costRmInput = value, costError = null, generalError = null) }
  }

  fun onDraftSupplierSelected(supplierId: Long?) {
    updateDraft { it.copy(selectedSupplierId = supplierId, supplierError = null, generalError = null) }
  }

  fun onDraftNotesChange(value: String) {
    updateDraft { it.copy(notes = value, generalError = null) }
  }

  fun submitMovement() {
    val currentUi = uiState.value
    val mode = currentUi.activeSheet ?: return
    val material = currentUi.material ?: return
    val draft = currentUi.movementDraft
    if (draft.isSubmitting) return

    val qtyResult =
      RawMaterialValidator.validatePositiveQuantity(
        rawInput = draft.quantityInput,
        unit = draft.selectedUnit,
        field = RawMaterialValidationField.MOVEMENT_QUANTITY,
      )
    val costResult =
      if (mode == MovementSheetMode.STOCK_IN) {
        RawMaterialValidator.validateOptionalNonNegativeRmToSen(
          rawRmInput = draft.costRmInput,
          field = RawMaterialValidationField.MOVEMENT_COST,
        )
      } else {
        RawMaterialValidationResult.Valid(0L)
      }

    var qtyError: String? = null
    var costError: String? = null
    if (qtyResult is RawMaterialValidationResult.Invalid) qtyError = qtyResult.message
    if (costResult is RawMaterialValidationResult.Invalid) costError = costResult.message

    if (qtyError != null || costError != null) {
      updateDraft { it.copy(quantityError = qtyError, costError = costError) }
      return
    }

    val validCostSen = (costResult as RawMaterialValidationResult.Valid).value
    val txRef =
      draft.pendingTransactionRef.ifBlank {
        "RAW:${rawMaterialId}:${UUID.randomUUID()}"
      }

    updateDraft {
      it.copy(
        isSubmitting = true,
        quantityError = null,
        costError = null,
        supplierError = null,
        generalError = null,
        pendingTransactionRef = txRef,
      )
    }

    viewModelScope.launch {
      try {
        when (mode) {
          MovementSheetMode.STOCK_IN -> {
            inventoryRepository.recordStockIn(
              rawMaterialId = rawMaterialId,
              inputQuantityText = draft.quantityInput,
              inputUnit = draft.selectedUnit,
              totalCostSen = validCostSen,
              supplierId = draft.selectedSupplierId,
              transactionRef = txRef,
              notes = draft.notes,
            )
          }
          MovementSheetMode.ADJUSTMENT -> {
            inventoryRepository.recordManualAdjustment(
              rawMaterialId = rawMaterialId,
              inputQuantityText = draft.quantityInput,
              inputUnit = draft.selectedUnit,
              isOutbound = draft.isOutboundAdjustment,
              transactionRef = txRef,
              notes = draft.notes,
            )
          }
          MovementSheetMode.SUPPLIER_RETURN -> {
            inventoryRepository.recordSupplierReturn(
              rawMaterialId = rawMaterialId,
              inputQuantityText = draft.quantityInput,
              inputUnit = draft.selectedUnit,
              supplierId = draft.selectedSupplierId,
              transactionRef = txRef,
              notes = draft.notes,
            )
          }
        }

        val successMessage =
          when (mode) {
            MovementSheetMode.STOCK_IN -> "Stock-in recorded for ${material.name}."
            MovementSheetMode.ADJUSTMENT ->
              if (draft.isOutboundAdjustment) "Stock decrease recorded for ${material.name}."
              else "Stock increase recorded for ${material.name}."
            MovementSheetMode.SUPPLIER_RETURN ->
              "Supplier return recorded for ${material.name}."
          }
        interactionState.value =
          interactionState.value.copy(
            activeSheet = null,
            movementDraft = MovementSheetDraft(),
            feedbackMessage = successMessage,
          )
      } catch (e: InsufficientStockException) {
        updateDraft {
          it.copy(
            isSubmitting = false,
            quantityError = e.message,
            generalError = e.message,
          )
        }
      } catch (e: RawMaterialValidationException) {
        updateDraft {
          it.copy(
            isSubmitting = false,
            supplierError = if (e.field == RawMaterialValidationField.SUPPLIER) e.message else null,
            quantityError =
              if (e.field == RawMaterialValidationField.MOVEMENT_QUANTITY) e.message else null,
            generalError = e.message,
          )
        }
      } catch (e: Exception) {
        updateDraft {
          it.copy(
            isSubmitting = false,
            generalError = e.message ?: "Unable to record stock movement",
          )
        }
      }
    }
  }

  fun archiveMaterial() {
    val material = uiState.value.material ?: return
    if (interactionState.value.isProcessingLifecycle) return
    interactionState.value = interactionState.value.copy(isProcessingLifecycle = true)
    viewModelScope.launch {
      try {
        inventoryRepository.archiveRawMaterial(material.rawMaterialId)
        interactionState.value =
          interactionState.value.copy(
            isProcessingLifecycle = false,
            feedbackMessage = "Archived ${material.name}. Historical movements remain preserved.",
          )
      } catch (e: Exception) {
        interactionState.value =
          interactionState.value.copy(
            isProcessingLifecycle = false,
            feedbackMessage = e.message ?: "Unable to archive raw material",
          )
      }
    }
  }

  fun restoreMaterial() {
    val material = uiState.value.material ?: return
    if (interactionState.value.isProcessingLifecycle) return
    interactionState.value = interactionState.value.copy(isProcessingLifecycle = true)
    viewModelScope.launch {
      try {
        inventoryRepository.restoreRawMaterial(material.rawMaterialId)
        interactionState.value =
          interactionState.value.copy(
            isProcessingLifecycle = false,
            feedbackMessage = "Restored ${material.name}.",
          )
      } catch (e: Exception) {
        interactionState.value =
          interactionState.value.copy(
            isProcessingLifecycle = false,
            feedbackMessage = e.message ?: "Unable to restore raw material",
          )
      }
    }
  }

  fun clearFeedback() {
    interactionState.value = interactionState.value.copy(feedbackMessage = null)
  }

  private fun updateDraft(transform: (MovementSheetDraft) -> MovementSheetDraft) {
    interactionState.value =
      interactionState.value.copy(movementDraft = transform(interactionState.value.movementDraft))
  }

  companion object {
    fun toMovementItemUi(
      movement: StockMovementWithSupplierProjection,
      materialDisplayUnit: MeasurementUnit,
    ): RawMaterialMovementItemUi {
      // Authoritatively derive display classification strictly from movementType (and sign for ADJUSTMENT),
      // never inferring "Purchase" from sourceType = SUPPLIER_PURCHASE.
      val (titleLabel, badgeTone) =
        when (movement.movementType) {
          RawMovementType.PURCHASE_IN -> "Stock In" to BadgeTone.SUCCESS
          RawMovementType.ADJUSTMENT ->
            if (movement.quantityDeltaBase >= 0L) "Adjustment (+)" to BadgeTone.GOLD
            else "Adjustment (-)" to BadgeTone.WARNING
          RawMovementType.SUPPLIER_RETURN_OUT -> "Supplier Return" to BadgeTone.DANGER
          RawMovementType.PRODUCTION_OUT -> "Production Out" to BadgeTone.NEUTRAL
          RawMovementType.WASTAGE_OUT -> "Wastage Out" to BadgeTone.DANGER
        }

      val signPrefix = if (movement.quantityDeltaBase >= 0L) "+" else "-"
      val signedQuantityDisplay = "$signPrefix${movement.inputQuantityDisplay}"
      val baseDeltaDisplay =
        if (movement.inputUnit != materialDisplayUnit) {
          val formatted =
            UnitConverter.formatBaseQuantity(movement.quantityDeltaBase, materialDisplayUnit)
          if (movement.quantityDeltaBase > 0L && !formatted.startsWith("+")) "+$formatted" else formatted
        } else {
          null
        }

      val supplierAttributionLabel =
        when (movement.movementType) {
          RawMovementType.SUPPLIER_RETURN_OUT ->
            movement.supplierName?.let { "Returned to $it" }
          RawMovementType.PURCHASE_IN ->
            movement.supplierName?.let { "From $it" }
          else -> null
        }

      return RawMaterialMovementItemUi(
        id = movement.id,
        movementType = movement.movementType,
        sourceType = movement.sourceType,
        sourceId = movement.sourceId,
        titleLabel = titleLabel,
        badgeTone = badgeTone,
        signedQuantityDisplay = signedQuantityDisplay,
        baseDeltaDisplay = baseDeltaDisplay,
        costFormatted =
          if (movement.totalCostSen > 0L) MoneyFormatter.formatSen(movement.totalCostSen) else null,
        supplierAttributionLabel = supplierAttributionLabel,
        notes = movement.notes,
        createdAt = movement.createdAt,
      )
    }
  }
}
