package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.FinishedGoodsMovementEntity
import com.example.data.local.entity.ProductionMaterialUsageEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.entity.WastageRecordEntity
import com.example.data.local.model.ProductionBatchWithUsage
import com.example.data.local.model.RawMaterialListProjection
import com.example.data.repository.InventoryRepository
import com.example.data.repository.ProductionRepository
import com.example.data.repository.VariantFinishedStockSnapshot
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.ProductionBatchStatus
import com.example.domain.model.ProductionMethod
import com.example.domain.model.UnitDimension
import com.example.domain.model.WastageTargetType
import com.example.domain.util.CostAllocator
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.UnitConverter
import com.example.domain.validation.InsufficientFinishedStockException
import com.example.domain.validation.InsufficientStockException
import com.example.domain.validation.ProductionValidationException
import com.example.domain.validation.ProductionValidationField
import com.example.domain.validation.ProductionValidationResult
import com.example.domain.validation.ProductionValidator
import com.example.domain.validation.RecipeValidator
import com.example.domain.validation.WastageReasonOption
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID

data class BatchMaterialUsageUi(
  val usageId: Long,
  val rawMaterialId: Long,
  val materialName: String,
  val dimension: UnitDimension,
  val unitSnapshot: MeasurementUnit,
  val displayUnit: MeasurementUnit,
  val plannedQuantityBase: Long,
  val actualQuantityUsedBase: Long,
  val liveOnHandBase: Long,
  val costBasisSen: Long,
  val costBasisQtyBase: Long,
  val totalCostSen: Long,
)

data class CompleteMaterialInputUi(
  val rawMaterialId: Long,
  val materialName: String,
  val dimension: UnitDimension,
  val unit: MeasurementUnit,
  val plannedQuantityBase: Long,
  val actualQtyText: String,
  val liveOnHandBase: Long,
  val displayUnit: MeasurementUnit,
  val errorMessage: String? = null,
)

data class CompleteBatchSheetState(
  val isOpen: Boolean = false,
  val actualUnitsText: String = "",
  val actualUnitsError: String? = null,
  val showZeroOutputTotalLossHint: Boolean = false,
  val materialInputs: List<CompleteMaterialInputUi> = emptyList(),
  val generalError: String? = null,
  val isSubmitting: Boolean = false,
)

data class TotalLossMaterialInputUi(
  val rawMaterialId: Long,
  val materialName: String,
  val dimension: UnitDimension,
  val unit: MeasurementUnit,
  val plannedQuantityBase: Long,
  val lossQtyText: String,
  val liveOnHandBase: Long,
  val displayUnit: MeasurementUnit,
  val costBasisSen: Long,
  val costBasisQtyBase: Long,
  val errorMessage: String? = null,
)

data class TotalLossSheetState(
  val isOpen: Boolean = false,
  val materialInputs: List<TotalLossMaterialInputUi> = emptyList(),
  val selectedReason: WastageReasonOption = WastageReasonOption.BURNT,
  val reasonNote: String = "",
  val generalError: String? = null,
  val isSubmitting: Boolean = false,
)

data class WastageSheetState(
  val isOpen: Boolean = false,
  val targetType: WastageTargetType = WastageTargetType.RAW_MATERIAL,
  val selectedRawMaterialId: Long? = null,
  val selectedUnit: MeasurementUnit = MeasurementUnit.G,
  val quantityText: String = "",
  val estimatedLossRmText: String = "",
  val hasManuallyEditedLoss: Boolean = false,
  val selectedReason: WastageReasonOption = WastageReasonOption.DAMAGED,
  val reasonNote: String = "",
  val submissionTransactionRef: String = "",
  val quantityError: String? = null,
  val lossError: String? = null,
  val generalError: String? = null,
  val isSubmitting: Boolean = false,
)

data class CancelBatchDialogState(
  val isOpen: Boolean = false,
  val note: String = "",
  val isSubmitting: Boolean = false,
  val errorMessage: String? = null,
)

data class ProductionBatchDetailUiState(
  val isLoading: Boolean = true,
  val notFound: Boolean = false,
  val batchId: Long = 0L,
  val batchCode: String = "",
  val productVariantId: Long = 0L,
  val productName: String = "",
  val variantName: String = "",
  val recipeName: String? = null,
  val recipeVersionNumber: Int? = null,
  val productionMethod: ProductionMethod = ProductionMethod.READY_STOCK,
  val orderId: Long? = null,
  val plannedUnits: Int = 0,
  val actualUnitsProduced: Int = 0,
  val totalProductionCostSen: Long = 0L,
  val unitProductionCostSen: Long = 0L,
  val status: ProductionBatchStatus = ProductionBatchStatus.PLANNED,
  val startedAt: Long? = null,
  val completedAt: Long? = null,
  val createdAt: Long = 0L,
  val notes: String? = null,
  val materialUsages: List<BatchMaterialUsageUi> = emptyList(),
  val rawMovements: List<StockMovementEntity> = emptyList(),
  val finishedMovements: List<FinishedGoodsMovementEntity> = emptyList(),
  val wastageRecords: List<WastageRecordEntity> = emptyList(),
  val variantFinishedStock: VariantFinishedStockSnapshot = VariantFinishedStockSnapshot(),
  val materialNamesById: Map<Long, String> = emptyMap(),
  val isTotalLossCancelled: Boolean = false,
  val canStart: Boolean = false,
  val canComplete: Boolean = false,
  val canCancel: Boolean = false,
  val canRecordTotalLossCancel: Boolean = false,
  val canRecordRawWastage: Boolean = false,
  val canRecordFinishedWastage: Boolean = false,
  val isStarting: Boolean = false,
  val completeSheet: CompleteBatchSheetState = CompleteBatchSheetState(),
  val totalLossSheet: TotalLossSheetState = TotalLossSheetState(),
  val wastageSheet: WastageSheetState = WastageSheetState(),
  val cancelDialog: CancelBatchDialogState = CancelBatchDialogState(),
  val feedbackMessage: String? = null,
  val errorMessage: String? = null,
)

private data class BatchDetailInteractiveState(
  val isStarting: Boolean = false,
  val completeSheet: CompleteBatchSheetState = CompleteBatchSheetState(),
  val totalLossSheet: TotalLossSheetState = TotalLossSheetState(),
  val wastageSheet: WastageSheetState = WastageSheetState(),
  val cancelDialog: CancelBatchDialogState = CancelBatchDialogState(),
  val feedbackMessage: String? = null,
  val errorMessage: String? = null,
)

private data class BatchLedgerBundle(
  val batchWithUsage: ProductionBatchWithUsage?,
  val rawMaterials: List<RawMaterialListProjection>,
  val rawMovements: List<StockMovementEntity>,
  val finishedMovements: List<FinishedGoodsMovementEntity>,
  val wastageRecords: List<WastageRecordEntity>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ProductionBatchDetailViewModel(
  private val batchId: Long,
  private val productionRepository: ProductionRepository,
  inventoryRepository: InventoryRepository,
) : ViewModel() {

  private val interactiveState = MutableStateFlow(BatchDetailInteractiveState())

  private val batchFlow = productionRepository.observeBatch(batchId)

  private val variantStockFlow =
    batchFlow.flatMapLatest { bw ->
      val variantId = bw?.batch?.productVariantId
      if (variantId != null) {
        productionRepository.observeVariantFinishedStock(variantId)
      } else {
        flowOf(VariantFinishedStockSnapshot())
      }
    }

  private val ledgerBundleFlow =
    combine(
      batchFlow,
      inventoryRepository.observeRawMaterialListProjections(),
      productionRepository.observeBatchRawStockMovements(batchId),
      productionRepository.observeBatchFinishedGoodsMovements(batchId),
      productionRepository.observeBatchWastageRecords(batchId),
    ) { bw, rawMaterials, rawMovements, finishedMovements, wastageRecords ->
      BatchLedgerBundle(
        batchWithUsage = bw,
        rawMaterials = rawMaterials,
        rawMovements = rawMovements,
        finishedMovements = finishedMovements,
        wastageRecords = wastageRecords,
      )
    }

  val uiState: StateFlow<ProductionBatchDetailUiState> =
    combine(ledgerBundleFlow, variantStockFlow, interactiveState) { bundle, variantStock, interactive ->
        val bw = bundle.batchWithUsage
        if (bw == null) {
          return@combine ProductionBatchDetailUiState(
            isLoading = false,
            notFound = true,
            batchId = batchId,
            errorMessage = interactive.errorMessage,
          )
        }
        val batch = bw.batch
        val materialsById = bundle.rawMaterials.associateBy { it.rawMaterialId }

        val usagesUi =
          bw.materialUsages.map { usage ->
            val mat = materialsById[usage.rawMaterialId]
            BatchMaterialUsageUi(
              usageId = usage.id,
              rawMaterialId = usage.rawMaterialId,
              materialName = mat?.name ?: usage.materialNameSnapshot,
              dimension = mat?.dimension ?: usage.unitSnapshot.dimension,
              unitSnapshot = usage.unitSnapshot,
              displayUnit = mat?.displayUnit ?: usage.unitSnapshot,
              plannedQuantityBase = usage.plannedQuantityBase,
              actualQuantityUsedBase = usage.actualQuantityUsedBase,
              liveOnHandBase = mat?.onHandBase ?: 0L,
              costBasisSen = usage.costBasisSen,
              costBasisQtyBase = usage.costBasisQtyBase,
              totalCostSen = usage.totalCostSen,
            )
          }

        val unitCostSen =
          if (batch.actualUnitsProduced > 0) {
            CostAllocator.allocateUnitCostSen(batch.totalProductionCostSen, batch.actualUnitsProduced)
          } else {
            0L
          }

        val isTotalLossCancelled =
          batch.status == ProductionBatchStatus.CANCELLED &&
            bundle.wastageRecords.any { it.targetType == WastageTargetType.RAW_MATERIAL }

        // Keep live stock values fresh inside open complete/total-loss sheets
        val refreshedCompleteSheet =
          if (interactive.completeSheet.isOpen) {
            interactive.completeSheet.copy(
              materialInputs =
                interactive.completeSheet.materialInputs.map { row ->
                  val liveMat = materialsById[row.rawMaterialId]
                  row.copy(
                    liveOnHandBase = liveMat?.onHandBase ?: row.liveOnHandBase,
                    displayUnit = liveMat?.displayUnit ?: row.displayUnit,
                  )
                }
            )
          } else {
            interactive.completeSheet
          }

        val refreshedTotalLossSheet =
          if (interactive.totalLossSheet.isOpen) {
            interactive.totalLossSheet.copy(
              materialInputs =
                interactive.totalLossSheet.materialInputs.map { row ->
                  val liveMat = materialsById[row.rawMaterialId]
                  row.copy(
                    liveOnHandBase = liveMat?.onHandBase ?: row.liveOnHandBase,
                    displayUnit = liveMat?.displayUnit ?: row.displayUnit,
                  )
                }
            )
          } else {
            interactive.totalLossSheet
          }

        ProductionBatchDetailUiState(
          isLoading = false,
          notFound = false,
          batchId = batch.id,
          batchCode = batch.batchCode,
          productVariantId = batch.productVariantId,
          productName = batch.productNameSnapshot,
          variantName = batch.variantNameSnapshot,
          recipeName = batch.recipeNameSnapshot,
          recipeVersionNumber = batch.recipeVersionNumberSnapshot,
          productionMethod = batch.productionMethod,
          orderId = batch.orderId,
          plannedUnits = batch.plannedUnits,
          actualUnitsProduced = batch.actualUnitsProduced,
          totalProductionCostSen = batch.totalProductionCostSen,
          unitProductionCostSen = unitCostSen,
          status = batch.status,
          startedAt = batch.startedAt,
          completedAt = batch.completedAt,
          createdAt = batch.createdAt,
          notes = batch.notes,
          materialUsages = usagesUi,
          rawMovements = bundle.rawMovements,
          finishedMovements = bundle.finishedMovements,
          wastageRecords = bundle.wastageRecords,
          variantFinishedStock = variantStock,
          materialNamesById = bundle.rawMaterials.associate { it.rawMaterialId to it.name },
          isTotalLossCancelled = isTotalLossCancelled,
          canStart = batch.status == ProductionBatchStatus.PLANNED,
          canComplete =
            batch.status == ProductionBatchStatus.PLANNED ||
              batch.status == ProductionBatchStatus.IN_PROGRESS,
          canCancel =
            batch.status == ProductionBatchStatus.PLANNED ||
              batch.status == ProductionBatchStatus.IN_PROGRESS,
          canRecordTotalLossCancel =
            batch.status == ProductionBatchStatus.PLANNED ||
              batch.status == ProductionBatchStatus.IN_PROGRESS,
          canRecordRawWastage =
            (batch.status == ProductionBatchStatus.IN_PROGRESS ||
              batch.status == ProductionBatchStatus.COMPLETED) && usagesUi.isNotEmpty(),
          canRecordFinishedWastage = batch.status == ProductionBatchStatus.COMPLETED,
          isStarting = interactive.isStarting,
          completeSheet = refreshedCompleteSheet,
          totalLossSheet = refreshedTotalLossSheet,
          wastageSheet = interactive.wastageSheet,
          cancelDialog = interactive.cancelDialog,
          feedbackMessage = interactive.feedbackMessage,
          errorMessage = interactive.errorMessage,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProductionBatchDetailUiState(batchId = batchId),
      )

  fun clearMessages() {
    interactiveState.update { it.copy(feedbackMessage = null, errorMessage = null) }
  }

  // --- Lifecycle: Start Production ---

  fun startBatch() {
    if (interactiveState.value.isStarting) return
    interactiveState.update { it.copy(isStarting = true, feedbackMessage = null, errorMessage = null) }
    viewModelScope.launch {
      try {
        productionRepository.startBatch(batchId)
        interactiveState.update {
          it.copy(isStarting = false, feedbackMessage = "Production started")
        }
      } catch (e: Exception) {
        interactiveState.update {
          it.copy(isStarting = false, errorMessage = e.message ?: "Unable to start batch")
        }
      }
    }
  }

  // --- Lifecycle: Standard Cancel ---

  fun openCancelDialog() {
    interactiveState.update {
      it.copy(cancelDialog = CancelBatchDialogState(isOpen = true), feedbackMessage = null, errorMessage = null)
    }
  }

  fun dismissCancelDialog() {
    interactiveState.update { it.copy(cancelDialog = CancelBatchDialogState()) }
  }

  fun updateCancelNote(note: String) {
    interactiveState.update { it.copy(cancelDialog = it.cancelDialog.copy(note = note)) }
  }

  fun confirmCancelBatch() {
    val dialog = interactiveState.value.cancelDialog
    if (!dialog.isOpen || dialog.isSubmitting) return
    interactiveState.update { it.copy(cancelDialog = dialog.copy(isSubmitting = true, errorMessage = null)) }
    viewModelScope.launch {
      try {
        productionRepository.cancelBatch(batchId = batchId, cancellationNote = dialog.note)
        interactiveState.update {
          it.copy(
            cancelDialog = CancelBatchDialogState(),
            feedbackMessage = "Production batch cancelled",
          )
        }
      } catch (e: Exception) {
        interactiveState.update {
          it.copy(
            cancelDialog =
              it.cancelDialog.copy(
                isSubmitting = false,
                errorMessage = e.message ?: "Unable to cancel batch",
              )
          )
        }
      }
    }
  }

  // --- Stage B: Complete Production ---

  fun openCompleteSheet() {
    val current = uiState.value
    if (!current.canComplete) return
    val inputs =
      current.materialUsages.map { usage ->
        CompleteMaterialInputUi(
          rawMaterialId = usage.rawMaterialId,
          materialName = usage.materialName,
          dimension = usage.dimension,
          unit = usage.unitSnapshot,
          plannedQuantityBase = usage.plannedQuantityBase,
          actualQtyText = formatNumericForInput(usage.plannedQuantityBase, usage.unitSnapshot),
          liveOnHandBase = usage.liveOnHandBase,
          displayUnit = usage.displayUnit,
        )
      }
    interactiveState.update {
      it.copy(
        completeSheet =
          CompleteBatchSheetState(
            isOpen = true,
            actualUnitsText = current.plannedUnits.coerceAtLeast(1).toString(),
            materialInputs = inputs,
            generalError =
              if (inputs.isEmpty()) {
                "Cannot complete batch: no raw material inputs are recorded for this batch."
              } else {
                null
              },
          ),
        feedbackMessage = null,
        errorMessage = null,
      )
    }
  }

  fun dismissCompleteSheet() {
    interactiveState.update { it.copy(completeSheet = CompleteBatchSheetState()) }
  }

  fun updateCompleteActualUnits(value: String) {
    val parsed = value.trim().toIntOrNull()
    interactiveState.update {
      it.copy(
        completeSheet =
          it.completeSheet.copy(
            actualUnitsText = value,
            actualUnitsError = if (parsed == 0) ProductionValidator.ERROR_ACTUAL_UNITS_ZERO else null,
            showZeroOutputTotalLossHint = parsed == 0,
            generalError = null,
          )
      )
    }
  }

  fun updateCompleteMaterialQty(rawMaterialId: Long, qtyText: String) {
    interactiveState.update { state ->
      state.copy(
        completeSheet =
          state.completeSheet.copy(
            materialInputs =
              state.completeSheet.materialInputs.map { row ->
                if (row.rawMaterialId == rawMaterialId) {
                  row.copy(actualQtyText = qtyText, errorMessage = null)
                } else {
                  row
                }
              },
            generalError = null,
          )
      )
    }
  }

  fun switchCompleteToTotalLoss() {
    dismissCompleteSheet()
    openTotalLossSheet()
  }

  fun confirmCompleteBatch() {
    val sheet = interactiveState.value.completeSheet
    if (!sheet.isOpen || sheet.isSubmitting) return

    var hasError = false
    val unitsResult = ProductionValidator.validateActualUnitsProduced(sheet.actualUnitsText)
    var actualUnitsError: String? = null
    var showZeroHint = false
    if (unitsResult is ProductionValidationResult.Invalid) {
      hasError = true
      actualUnitsError = unitsResult.message
      showZeroHint = sheet.actualUnitsText.trim().toIntOrNull() == 0
    }

    if (sheet.materialInputs.isEmpty()) {
      interactiveState.update {
        it.copy(
          completeSheet =
            sheet.copy(
              actualUnitsError = actualUnitsError,
              showZeroOutputTotalLossHint = showZeroHint,
              generalError =
                "Cannot complete batch: no raw material inputs are recorded for this batch.",
            )
        )
      }
      return
    }

    val overrides = mutableMapOf<Long, Long>()
    val validatedRows =
      sheet.materialInputs.map { row ->
        when (
          val qtyRes =
            ProductionValidator.validatePositiveMaterialQuantity(
              rawInput = row.actualQtyText,
              unit = row.unit,
              expectedDimension = row.dimension,
              field = ProductionValidationField.ACTUAL_USAGE,
            )
        ) {
          is ProductionValidationResult.Valid -> {
            overrides[row.rawMaterialId] = qtyRes.value
            row.copy(errorMessage = null)
          }
          is ProductionValidationResult.Invalid -> {
            hasError = true
            row.copy(errorMessage = qtyRes.message)
          }
        }
      }

    if (hasError) {
      interactiveState.update {
        it.copy(
          completeSheet =
            sheet.copy(
              actualUnitsError = actualUnitsError,
              showZeroOutputTotalLossHint = showZeroHint,
              materialInputs = validatedRows,
            )
        )
      }
      return
    }

    val validUnits = (unitsResult as ProductionValidationResult.Valid).value
    interactiveState.update {
      it.copy(completeSheet = sheet.copy(isSubmitting = true, generalError = null))
    }

    viewModelScope.launch {
      try {
        productionRepository.completeBatch(
          batchId = batchId,
          actualUnitsProduced = validUnits,
          actualUsageOverridesBase = overrides,
        )
        interactiveState.update {
          it.copy(
            completeSheet = CompleteBatchSheetState(),
            feedbackMessage = "Production completed: +$validUnits units added to finished stock",
          )
        }
      } catch (e: InsufficientStockException) {
        interactiveState.update { state ->
          state.copy(
            completeSheet =
              state.completeSheet.copy(
                isSubmitting = false,
                generalError = e.message,
              )
          )
        }
      } catch (e: ProductionValidationException) {
        interactiveState.update { state ->
          state.copy(
            completeSheet =
              state.completeSheet.copy(
                isSubmitting = false,
                generalError = e.message,
              )
          )
        }
      } catch (e: Exception) {
        interactiveState.update { state ->
          state.copy(
            completeSheet =
              state.completeSheet.copy(
                isSubmitting = false,
                generalError = e.message ?: "Unable to complete production batch",
              )
          )
        }
      }
    }
  }

  // --- Total-Loss Cancellation ---

  fun openTotalLossSheet() {
    val current = uiState.value
    if (!current.canRecordTotalLossCancel) return
    val inputs =
      current.materialUsages.map { usage ->
        val suggestedBase =
          if (usage.liveOnHandBase >= usage.plannedQuantityBase) usage.plannedQuantityBase
          else usage.liveOnHandBase.coerceAtLeast(0L)
        TotalLossMaterialInputUi(
          rawMaterialId = usage.rawMaterialId,
          materialName = usage.materialName,
          dimension = usage.dimension,
          unit = usage.unitSnapshot,
          plannedQuantityBase = usage.plannedQuantityBase,
          lossQtyText =
            if (suggestedBase > 0L) formatNumericForInput(suggestedBase, usage.unitSnapshot)
            else "0",
          liveOnHandBase = usage.liveOnHandBase,
          displayUnit = usage.displayUnit,
          costBasisSen = usage.costBasisSen,
          costBasisQtyBase = usage.costBasisQtyBase,
        )
      }
    interactiveState.update {
      it.copy(
        totalLossSheet =
          TotalLossSheetState(
            isOpen = true,
            materialInputs = inputs,
            selectedReason = WastageReasonOption.BURNT,
            reasonNote = "",
          ),
        feedbackMessage = null,
        errorMessage = null,
      )
    }
  }

  fun dismissTotalLossSheet() {
    interactiveState.update { it.copy(totalLossSheet = TotalLossSheetState()) }
  }

  fun updateTotalLossMaterialQty(rawMaterialId: Long, qtyText: String) {
    interactiveState.update { state ->
      state.copy(
        totalLossSheet =
          state.totalLossSheet.copy(
            materialInputs =
              state.totalLossSheet.materialInputs.map { row ->
                if (row.rawMaterialId == rawMaterialId) {
                  row.copy(lossQtyText = qtyText, errorMessage = null)
                } else {
                  row
                }
              },
            generalError = null,
          )
      )
    }
  }

  fun selectTotalLossReason(option: WastageReasonOption) {
    interactiveState.update {
      it.copy(totalLossSheet = it.totalLossSheet.copy(selectedReason = option, generalError = null))
    }
  }

  fun updateTotalLossReasonNote(note: String) {
    interactiveState.update {
      it.copy(totalLossSheet = it.totalLossSheet.copy(reasonNote = note, generalError = null))
    }
  }

  fun confirmTotalLossCancellation() {
    val sheet = interactiveState.value.totalLossSheet
    if (!sheet.isOpen || sheet.isSubmitting) return

    var hasError = false
    val lossMap = mutableMapOf<Long, Long>()
    val validatedRows =
      sheet.materialInputs.map { row ->
        when (
          val qtyRes =
            ProductionValidator.validateNonNegativeMaterialQuantity(
              rawInput = row.lossQtyText,
              unit = row.unit,
              expectedDimension = row.dimension,
              field = ProductionValidationField.WASTAGE_QUANTITY,
            )
        ) {
          is ProductionValidationResult.Valid -> {
            lossMap[row.rawMaterialId] = qtyRes.value
            row.copy(errorMessage = null)
          }
          is ProductionValidationResult.Invalid -> {
            hasError = true
            row.copy(errorMessage = qtyRes.message)
          }
        }
      }

    val hasPriorRawWastage =
      uiState.value.wastageRecords.any { it.targetType == WastageTargetType.RAW_MATERIAL }
    val hasPositiveLoss = lossMap.values.any { it > 0L }
    if (!hasError && !hasPositiveLoss && !hasPriorRawWastage) {
      hasError = true
      interactiveState.update {
        it.copy(
          totalLossSheet =
            sheet.copy(
              materialInputs = validatedRows,
              generalError =
                "Enter a wasted quantity greater than 0 for at least one raw material.",
            )
        )
      }
      return
    }

    if (hasError) {
      interactiveState.update { it.copy(totalLossSheet = sheet.copy(materialInputs = validatedRows)) }
      return
    }

    val formattedReason =
      ProductionValidator.formatWastageReason(sheet.selectedReason, sheet.reasonNote)

    interactiveState.update {
      it.copy(totalLossSheet = sheet.copy(isSubmitting = true, generalError = null))
    }

    viewModelScope.launch {
      try {
        productionRepository.cancelBatchWithTotalLoss(
          batchId = batchId,
          materialLossQuantitiesBase = lossMap,
          reason = formattedReason,
        )
        interactiveState.update {
          it.copy(
            totalLossSheet = TotalLossSheetState(),
            feedbackMessage = "Total loss recorded and batch cancelled",
          )
        }
      } catch (e: Exception) {
        interactiveState.update { state ->
          state.copy(
            totalLossSheet =
              state.totalLossSheet.copy(
                isSubmitting = false,
                generalError = e.message ?: "Unable to record total loss",
              )
          )
        }
      }
    }
  }

  // --- Two-Category Wastage Sheet ---

  fun openWastageSheet(initialTarget: WastageTargetType? = null) {
    val current = uiState.value
    val target =
      when {
        initialTarget == WastageTargetType.FINISHED_GOOD && current.canRecordFinishedWastage ->
          WastageTargetType.FINISHED_GOOD
        initialTarget == WastageTargetType.RAW_MATERIAL && current.canRecordRawWastage ->
          WastageTargetType.RAW_MATERIAL
        current.canRecordRawWastage -> WastageTargetType.RAW_MATERIAL
        current.canRecordFinishedWastage -> WastageTargetType.FINISHED_GOOD
        else -> return
      }

    val defaultUsage = current.materialUsages.firstOrNull()
    interactiveState.update {
      it.copy(
        wastageSheet =
          WastageSheetState(
            isOpen = true,
            targetType = target,
            selectedRawMaterialId = defaultUsage?.rawMaterialId,
            selectedUnit = defaultUsage?.unitSnapshot ?: MeasurementUnit.G,
            quantityText = "",
            estimatedLossRmText = "0.00",
            hasManuallyEditedLoss = false,
            selectedReason = WastageReasonOption.DAMAGED,
            reasonNote = "",
            submissionTransactionRef = "WASTAGE_UI:batch_${batchId}:${UUID.randomUUID()}",
          ),
        feedbackMessage = null,
        errorMessage = null,
      )
    }
  }

  fun dismissWastageSheet() {
    interactiveState.update { it.copy(wastageSheet = WastageSheetState()) }
  }

  fun selectWastageTarget(target: WastageTargetType) {
    val current = uiState.value
    if (target == WastageTargetType.FINISHED_GOOD && !current.canRecordFinishedWastage) return
    if (target == WastageTargetType.RAW_MATERIAL && !current.canRecordRawWastage) return
    val defaultUsage = current.materialUsages.firstOrNull()
    interactiveState.update {
      it.copy(
        wastageSheet =
          it.wastageSheet.copy(
            targetType = target,
            selectedRawMaterialId =
              if (target == WastageTargetType.RAW_MATERIAL) {
                it.wastageSheet.selectedRawMaterialId ?: defaultUsage?.rawMaterialId
              } else {
                it.wastageSheet.selectedRawMaterialId
              },
            selectedUnit =
              if (target == WastageTargetType.RAW_MATERIAL) {
                defaultUsage?.unitSnapshot ?: it.wastageSheet.selectedUnit
              } else {
                it.wastageSheet.selectedUnit
              },
            quantityText = "",
            estimatedLossRmText = "0.00",
            hasManuallyEditedLoss = false,
            quantityError = null,
            lossError = null,
            generalError = null,
            submissionTransactionRef = "WASTAGE_UI:batch_${batchId}:${UUID.randomUUID()}",
          )
      )
    }
  }

  fun selectWastageRawMaterial(rawMaterialId: Long) {
    val usage = uiState.value.materialUsages.firstOrNull { it.rawMaterialId == rawMaterialId } ?: return
    interactiveState.update { state ->
      val updated =
        state.wastageSheet.copy(
          selectedRawMaterialId = rawMaterialId,
          selectedUnit = usage.unitSnapshot,
          quantityError = null,
          generalError = null,
        )
      state.copy(wastageSheet = recalculateAutoLoss(updated))
    }
  }

  fun selectWastageUnit(unit: MeasurementUnit) {
    interactiveState.update { state ->
      val updated =
        state.wastageSheet.copy(
          selectedUnit = unit,
          quantityError = null,
          generalError = null,
        )
      state.copy(wastageSheet = recalculateAutoLoss(updated))
    }
  }

  fun updateWastageQuantity(text: String) {
    interactiveState.update { state ->
      val updated =
        state.wastageSheet.copy(
          quantityText = text,
          quantityError = null,
          generalError = null,
        )
      state.copy(wastageSheet = recalculateAutoLoss(updated))
    }
  }

  fun updateWastageEstimatedLossRm(text: String) {
    interactiveState.update {
      it.copy(
        wastageSheet =
          it.wastageSheet.copy(
            estimatedLossRmText = text,
            hasManuallyEditedLoss = true,
            lossError = null,
            generalError = null,
          )
      )
    }
  }

  fun selectWastageReason(option: WastageReasonOption) {
    interactiveState.update {
      it.copy(wastageSheet = it.wastageSheet.copy(selectedReason = option, generalError = null))
    }
  }

  fun updateWastageReasonNote(note: String) {
    interactiveState.update {
      it.copy(wastageSheet = it.wastageSheet.copy(reasonNote = note, generalError = null))
    }
  }

  fun confirmRecordWastage() {
    val sheet = interactiveState.value.wastageSheet
    val currentUi = uiState.value
    if (!sheet.isOpen || sheet.isSubmitting) return

    val lossRes = ProductionValidator.validateOptionalLossRmToSen(sheet.estimatedLossRmText)
    val lossError = if (lossRes is ProductionValidationResult.Invalid) lossRes.message else null
    val formattedReason =
      ProductionValidator.formatWastageReason(sheet.selectedReason, sheet.reasonNote)

    if (sheet.targetType == WastageTargetType.RAW_MATERIAL) {
      val usage = currentUi.materialUsages.firstOrNull { it.rawMaterialId == sheet.selectedRawMaterialId }
      if (usage == null) {
        interactiveState.update {
          it.copy(wastageSheet = sheet.copy(generalError = "Select a raw material from this batch"))
        }
        return
      }
      val qtyRes =
        ProductionValidator.validatePositiveMaterialQuantity(
          rawInput = sheet.quantityText,
          unit = sheet.selectedUnit,
          expectedDimension = usage.dimension,
          field = ProductionValidationField.WASTAGE_QUANTITY,
        )
      if (qtyRes is ProductionValidationResult.Invalid || lossError != null) {
        interactiveState.update {
          it.copy(
            wastageSheet =
              sheet.copy(
                quantityError = (qtyRes as? ProductionValidationResult.Invalid)?.message,
                lossError = lossError,
              )
          )
        }
        return
      }
      val validLossSen = (lossRes as ProductionValidationResult.Valid).value
      interactiveState.update {
        it.copy(wastageSheet = sheet.copy(isSubmitting = true, generalError = null))
      }
      viewModelScope.launch {
        try {
          productionRepository.recordProductionRawMaterialWastage(
            batchId = batchId,
            rawMaterialId = usage.rawMaterialId,
            inputQuantityText = sheet.quantityText.trim(),
            inputUnit = sheet.selectedUnit,
            estimatedLossSen = validLossSen,
            reason = formattedReason,
            transactionRef = sheet.submissionTransactionRef,
          )
          interactiveState.update {
            it.copy(
              wastageSheet = WastageSheetState(),
              feedbackMessage = "Raw material wastage recorded",
            )
          }
        } catch (e: InsufficientStockException) {
          interactiveState.update { state ->
            state.copy(
              wastageSheet = state.wastageSheet.copy(isSubmitting = false, generalError = e.message)
            )
          }
        } catch (e: Exception) {
          interactiveState.update { state ->
            state.copy(
              wastageSheet =
                state.wastageSheet.copy(
                  isSubmitting = false,
                  generalError = e.message ?: "Unable to record raw material wastage",
                )
            )
          }
        }
      }
    } else {
      val unitsRes = ProductionValidator.validateWastageUnits(sheet.quantityText)
      if (unitsRes is ProductionValidationResult.Invalid || lossError != null) {
        interactiveState.update {
          it.copy(
            wastageSheet =
              sheet.copy(
                quantityError = (unitsRes as? ProductionValidationResult.Invalid)?.message,
                lossError = lossError,
              )
          )
        }
        return
      }
      val validUnits = (unitsRes as ProductionValidationResult.Valid).value
      val validLossSen = (lossRes as ProductionValidationResult.Valid).value
      interactiveState.update {
        it.copy(wastageSheet = sheet.copy(isSubmitting = true, generalError = null))
      }
      viewModelScope.launch {
        try {
          productionRepository.recordProductionFinishedGoodsWastage(
            batchId = batchId,
            quantityUnits = validUnits,
            estimatedLossSen = validLossSen,
            reason = formattedReason,
            transactionRef = sheet.submissionTransactionRef,
          )
          interactiveState.update {
            it.copy(
              wastageSheet = WastageSheetState(),
              feedbackMessage = "Finished goods wastage recorded (-$validUnits units)",
            )
          }
        } catch (e: InsufficientFinishedStockException) {
          interactiveState.update { state ->
            state.copy(
              wastageSheet = state.wastageSheet.copy(isSubmitting = false, generalError = e.message)
            )
          }
        } catch (e: Exception) {
          interactiveState.update { state ->
            state.copy(
              wastageSheet =
                state.wastageSheet.copy(
                  isSubmitting = false,
                  generalError = e.message ?: "Unable to record finished goods wastage",
                )
            )
          }
        }
      }
    }
  }

  private fun recalculateAutoLoss(sheet: WastageSheetState): WastageSheetState {
    if (sheet.hasManuallyEditedLoss) return sheet
    val currentUi = uiState.value
    val estimatedSen =
      if (sheet.targetType == WastageTargetType.RAW_MATERIAL) {
        val usage = currentUi.materialUsages.firstOrNull { it.rawMaterialId == sheet.selectedRawMaterialId }
        val baseQty =
          runCatching {
            val trimmed = sheet.quantityText.trim()
            if (trimmed.isEmpty()) 0L
            else UnitConverter.toBaseUnitsFromDecimal(trimmed, sheet.selectedUnit)
          }.getOrDefault(0L)
        if (usage != null && baseQty > 0L) {
          CostAllocator.allocateLineCostSen(
            quantityUsedBase = baseQty,
            costBasisSen = usage.costBasisSen,
            costBasisQtyBase = usage.costBasisQtyBase,
          )
        } else {
          0L
        }
      } else {
        val units = sheet.quantityText.trim().toIntOrNull()?.takeIf { it > 0 } ?: 0
        if (units > 0 && currentUi.unitProductionCostSen > 0L) {
          currentUi.unitProductionCostSen * units.toLong()
        } else {
          0L
        }
      }
    return sheet.copy(
      estimatedLossRmText = MoneyFormatter.formatSen(estimatedSen, includePrefix = false)
    )
  }

  fun compatibleUnitsForSelectedWastageMaterial(): List<MeasurementUnit> {
    val selectedId = uiState.value.wastageSheet.selectedRawMaterialId
    val usage = uiState.value.materialUsages.firstOrNull { it.rawMaterialId == selectedId }
    return usage?.let { RecipeValidator.compatibleUnitsFor(it.dimension) }.orEmpty()
  }

  private fun formatNumericForInput(baseQty: Long, unit: MeasurementUnit): String {
    return when (unit.dimension) {
      UnitDimension.MASS,
      UnitDimension.VOLUME ->
        BigDecimal.valueOf(baseQty)
          .divide(BigDecimal.valueOf(unit.factorToBase), 3, RoundingMode.HALF_UP)
          .stripTrailingZeros()
          .toPlainString()
      UnitDimension.PIECE,
      UnitDimension.PACK,
      UnitDimension.TIN -> baseQty.toString()
    }
  }
}
