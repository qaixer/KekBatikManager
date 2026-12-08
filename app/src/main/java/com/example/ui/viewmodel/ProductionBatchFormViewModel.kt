package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.model.OrderWithItemsAndPayments
import com.example.data.local.model.ProductWithVariantsAndImages
import com.example.data.local.model.RawMaterialListProjection
import com.example.data.local.model.RecipeWithVersions
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OrderRepository
import com.example.data.repository.ProductRepository
import com.example.data.repository.ProductionRepository
import com.example.data.repository.RecipeRepository
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.OrderStatus
import com.example.domain.model.ProductionMethod
import com.example.domain.model.UnitDimension
import com.example.domain.util.UnitConverter
import com.example.domain.validation.ManualMaterialInputDraft
import com.example.domain.validation.MaterialRequirementCalculator
import com.example.domain.validation.MaterialRequirementSummary
import com.example.domain.validation.ProductionValidationException
import com.example.domain.validation.ProductionValidationField
import com.example.domain.validation.ProductionValidationResult
import com.example.domain.validation.ProductionValidator
import com.example.domain.validation.RecipeValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class EligibleOrderOption(
  val orderId: Long,
  val orderNumber: String,
  val customerName: String,
  val status: OrderStatus,
  val deliveryDate: Long?,
  val itemVariantQuantities: Map<Long, Int>,
)

data class SelectableRecipeVersionOption(
  val recipeId: Long,
  val recipeVersionId: Long,
  val recipeName: String,
  val versionNumber: Int,
  val isCurrent: Boolean,
  val isRecipeActive: Boolean,
  val yieldUnits: Int,
  val ingredientCount: Int,
)

data class ManualMaterialRowUi(
  val rawMaterialId: Long,
  val materialName: String,
  val dimension: UnitDimension,
  val quantityText: String,
  val selectedUnit: MeasurementUnit,
  val compatibleUnits: List<MeasurementUnit>,
  val onHandBase: Long,
  val displayUnit: MeasurementUnit,
  val errorMessage: String? = null,
)

data class ProductionBatchFormUiState(
  val isLoading: Boolean = true,
  val isSaving: Boolean = false,
  val productionMethod: ProductionMethod = ProductionMethod.READY_STOCK,
  val isMadeToOrderEnabled: Boolean = false,
  val eligibleOrders: List<EligibleOrderOption> = emptyList(),
  val selectedOrderId: Long? = null,
  val selectedOrder: EligibleOrderOption? = null,
  val selectableVariants: List<SelectableVariantOption> = emptyList(),
  val selectedVariantId: Long? = null,
  val selectedVariant: SelectableVariantOption? = null,
  val selectableRecipeVersions: List<SelectableRecipeVersionOption> = emptyList(),
  val selectedRecipeVersionId: Long? = null,
  val selectedRecipeVersion: SelectableRecipeVersionOption? = null,
  val isManualMaterialsMode: Boolean = false,
  val manualMaterials: List<ManualMaterialRowUi> = emptyList(),
  val availableActiveRawMaterials: List<RawMaterialListProjection> = emptyList(),
  val batchCode: String = "",
  val plannedUnitsText: String = "1",
  val notes: String = "",
  val requirementSummary: MaterialRequirementSummary = MaterialRequirementSummary(),
  val archivedRecipeMaterialNames: List<String> = emptyList(),
  val archivedRecipeMaterialsMessage: String? = null,
  val batchCodeError: String? = null,
  val orderError: String? = null,
  val variantError: String? = null,
  val recipeError: String? = null,
  val plannedUnitsError: String? = null,
  val manualMaterialsError: String? = null,
  val generalError: String? = null,
  val savedBatchId: Long? = null,
)

private data class ManualMaterialInputState(
  val rawMaterialId: Long,
  val quantityText: String,
  val selectedUnit: MeasurementUnit,
  val errorMessage: String? = null,
)

private data class BatchFormDraft(
  val isInitialized: Boolean = false,
  val productionMethod: ProductionMethod = ProductionMethod.READY_STOCK,
  val selectedOrderId: Long? = null,
  val selectedVariantId: Long? = null,
  val selectedRecipeVersionId: Long? = null,
  val explicitlySelectedNoRecipe: Boolean = false,
  val manualMaterialInputs: List<ManualMaterialInputState> = emptyList(),
  val batchCode: String = "",
  val plannedUnitsText: String = "1",
  val notes: String = "",
  val submissionTransactionRef: String = "BATCH_UI:${UUID.randomUUID()}",
  val isSaving: Boolean = false,
  val batchCodeError: String? = null,
  val orderError: String? = null,
  val variantError: String? = null,
  val recipeError: String? = null,
  val plannedUnitsError: String? = null,
  val manualMaterialsError: String? = null,
  val generalError: String? = null,
  val savedBatchId: Long? = null,
)

private data class BatchFormSources(
  val products: List<ProductWithVariantsAndImages>,
  val recipes: List<RecipeWithVersions>,
  val eligibleOrders: List<OrderWithItemsAndPayments>,
  val rawMaterials: List<RawMaterialListProjection>,
)

class ProductionBatchFormViewModel(
  private val preselectedVariantId: Long?,
  private val preselectedRecipeVersionId: Long?,
  private val productionRepository: ProductionRepository,
  recipeRepository: RecipeRepository,
  productRepository: ProductRepository,
  inventoryRepository: InventoryRepository,
  orderRepository: OrderRepository,
) : ViewModel() {

  private val draftState =
    MutableStateFlow(
      BatchFormDraft(
        selectedVariantId = preselectedVariantId,
        selectedRecipeVersionId = preselectedRecipeVersionId,
      )
    )

  init {
    viewModelScope.launch {
      val generatedCode = productionRepository.generateNextBatchCode()
      draftState.update { it.copy(isInitialized = true, batchCode = generatedCode) }
    }
  }

  private val sourcesFlow =
    combine(
      productRepository.observeAllProducts(),
      recipeRepository.observeAllRecipes(),
      orderRepository.observeEligibleOrdersForProduction(),
      inventoryRepository.observeRawMaterialListProjections(),
    ) { products, recipes, orders, rawMaterials ->
      BatchFormSources(
        products = products,
        recipes = recipes,
        eligibleOrders = orders,
        rawMaterials = rawMaterials,
      )
    }

  val uiState: StateFlow<ProductionBatchFormUiState> =
    combine(draftState, sourcesFlow) { draft, sources ->
      val allVariantMap =
        buildMap {
          sources.products.forEach { p ->
            p.variants.forEach { v ->
              put(
                v.id,
                SelectableVariantOption(
                  variantId = v.id,
                  productId = p.product.id,
                  productName = p.product.name,
                  variantName = v.variantName,
                  sellingPriceSen = v.sellingPriceSen,
                  isProductActive = p.product.isActive,
                  isVariantActive = v.isActive,
                ),
              )
            }
          }
        }

      val eligibleOrders =
        sources.eligibleOrders
          .mapNotNull { o ->
            val variantQtys =
              o.items
                .filter { it.productVariantId != null }
                .groupBy { it.productVariantId!! }
                .mapValues { (_, items) -> items.sumOf { it.quantity } }
            if (variantQtys.isEmpty()) {
              null
            } else {
              EligibleOrderOption(
                orderId = o.order.id,
                orderNumber = o.order.orderNumber,
                customerName = o.order.customerNameSnapshot,
                status = o.order.status,
                deliveryDate = o.order.deliveryDate,
                itemVariantQuantities = variantQtys,
              )
            }
          }

      val isMtoEnabled = eligibleOrders.isNotEmpty()
      val effectiveMethod =
        if (draft.productionMethod == ProductionMethod.MADE_TO_ORDER && !isMtoEnabled) {
          ProductionMethod.READY_STOCK
        } else {
          draft.productionMethod
        }

      val selectedOrder =
        if (effectiveMethod == ProductionMethod.MADE_TO_ORDER) {
          eligibleOrders.firstOrNull { it.orderId == draft.selectedOrderId } ?: eligibleOrders.firstOrNull()
        } else {
          null
        }

      val selectableVariants =
        if (effectiveMethod == ProductionMethod.READY_STOCK) {
          allVariantMap.values
            .filter { it.isProductActive && it.isVariantActive }
            .sortedBy { it.fullLabel.lowercase() }
        } else {
          selectedOrder
            ?.itemVariantQuantities
            ?.keys
            ?.mapNotNull { allVariantMap[it] }
            ?.sortedBy { it.fullLabel.lowercase() }
            .orEmpty()
        }

      val selectedVariant =
        selectableVariants.firstOrNull { it.variantId == draft.selectedVariantId }
          ?: if (effectiveMethod == ProductionMethod.MADE_TO_ORDER) selectableVariants.firstOrNull()
          else null

      // Recipes owned strictly by selectedVariant:
      // READY_STOCK -> active recipes only
      // MADE_TO_ORDER -> all recipes including archived (read-only)
      val variantRecipes =
        if (selectedVariant != null) {
          sources.recipes.filter { r ->
            r.recipe.productVariantId == selectedVariant.variantId &&
              (effectiveMethod == ProductionMethod.MADE_TO_ORDER || r.recipe.isActive)
          }
        } else {
          emptyList()
        }

      val selectableRecipeVersions =
        variantRecipes
          .flatMap { r ->
            r.versions
              .sortedByDescending { it.version.versionNumber }
              .map { v ->
                SelectableRecipeVersionOption(
                  recipeId = r.recipe.id,
                  recipeVersionId = v.version.id,
                  recipeName = r.recipe.name,
                  versionNumber = v.version.versionNumber,
                  isCurrent = v.version.isCurrent,
                  isRecipeActive = r.recipe.isActive,
                  yieldUnits = v.version.yieldUnits,
                  ingredientCount = v.items.size,
                )
              }
          }
          .sortedWith(
            compareByDescending<SelectableRecipeVersionOption> { it.isRecipeActive }
              .thenByDescending { it.isCurrent }
              .thenBy { it.recipeName.lowercase() }
              .thenByDescending { it.versionNumber }
          )

      val resolvedRecipeVersion =
        if (effectiveMethod == ProductionMethod.MADE_TO_ORDER && draft.explicitlySelectedNoRecipe) {
          null
        } else {
          selectableRecipeVersions.firstOrNull { it.recipeVersionId == draft.selectedRecipeVersionId }
            ?: selectableRecipeVersions.firstOrNull { it.isRecipeActive && it.isCurrent }
            ?: selectableRecipeVersions.firstOrNull()
        }

      val isManualMaterialsMode =
        effectiveMethod == ProductionMethod.MADE_TO_ORDER &&
          selectedVariant != null &&
          resolvedRecipeVersion == null

      val materialsById = sources.rawMaterials.associateBy { it.rawMaterialId }
      val selectedManualIds = draft.manualMaterialInputs.map { it.rawMaterialId }.toSet()
      val availableActiveRawMaterials =
        sources.rawMaterials
          .filter { it.isActive && it.rawMaterialId !in selectedManualIds }
          .sortedBy { it.name.lowercase() }

      val manualRows =
        draft.manualMaterialInputs.map { input ->
          val mat = materialsById[input.rawMaterialId]
          val dim = mat?.dimension ?: input.selectedUnit.dimension
          ManualMaterialRowUi(
            rawMaterialId = input.rawMaterialId,
            materialName = mat?.name ?: "Material #${input.rawMaterialId}",
            dimension = dim,
            quantityText = input.quantityText,
            selectedUnit = input.selectedUnit,
            compatibleUnits = RecipeValidator.compatibleUnitsFor(dim),
            onHandBase = mat?.onHandBase ?: 0L,
            displayUnit = mat?.displayUnit ?: input.selectedUnit,
            errorMessage = input.errorMessage,
          )
        }

      val parsedPlannedUnits = draft.plannedUnitsText.trim().toIntOrNull()?.takeIf { it > 0 } ?: 0

      val selectedVersionWithItems =
        if (resolvedRecipeVersion != null) {
          variantRecipes
            .flatMap { it.versions }
            .firstOrNull { it.version.id == resolvedRecipeVersion.recipeVersionId }
        } else {
          null
        }

      val archivedRecipeMaterialNames =
        selectedVersionWithItems
          ?.items
          ?.mapNotNull { item ->
            val mat = materialsById[item.rawMaterialId]
            if (mat != null && !mat.isActive) mat.name else null
          }
          ?.distinct()
          .orEmpty()

      val archivedRecipeMaterialsMessage =
        if (archivedRecipeMaterialNames.isNotEmpty()) {
          ProductionValidator.formatArchivedRecipeMaterialsMessage(archivedRecipeMaterialNames)
        } else {
          null
        }

      val requirementSummary =
        when {
          selectedVersionWithItems != null && parsedPlannedUnits > 0 -> {
            MaterialRequirementCalculator.calculateForRecipeItems(
              items = selectedVersionWithItems.items,
              yieldUnits = selectedVersionWithItems.version.yieldUnits,
              plannedUnits = parsedPlannedUnits,
              materialsById = materialsById,
            )
          }
          isManualMaterialsMode && parsedPlannedUnits > 0 -> {
            val validManualDrafts =
              draft.manualMaterialInputs.mapNotNull { input ->
                val base =
                  runCatching {
                    val trimmed = input.quantityText.trim()
                    if (trimmed.isEmpty()) 0L
                    else UnitConverter.toBaseUnitsFromDecimal(trimmed, input.selectedUnit)
                  }.getOrDefault(0L)
                if (base > 0L) {
                  ManualMaterialInputDraft(
                    rawMaterialId = input.rawMaterialId,
                    plannedQuantityBase = base,
                    displayUnit = input.selectedUnit,
                  )
                } else {
                  null
                }
              }
            MaterialRequirementCalculator.calculateForManualInputs(
              inputs = validManualDrafts,
              plannedUnits = parsedPlannedUnits,
              materialsById = materialsById,
            )
          }
          else -> MaterialRequirementSummary()
        }

      ProductionBatchFormUiState(
        isLoading = !draft.isInitialized,
        isSaving = draft.isSaving,
        productionMethod = effectiveMethod,
        isMadeToOrderEnabled = isMtoEnabled,
        eligibleOrders = eligibleOrders,
        selectedOrderId = selectedOrder?.orderId,
        selectedOrder = selectedOrder,
        selectableVariants = selectableVariants,
        selectedVariantId = selectedVariant?.variantId,
        selectedVariant = selectedVariant,
        selectableRecipeVersions = selectableRecipeVersions,
        selectedRecipeVersionId = resolvedRecipeVersion?.recipeVersionId,
        selectedRecipeVersion = resolvedRecipeVersion,
        isManualMaterialsMode = isManualMaterialsMode,
        manualMaterials = manualRows,
        availableActiveRawMaterials = availableActiveRawMaterials,
        batchCode = draft.batchCode,
        plannedUnitsText = draft.plannedUnitsText,
        notes = draft.notes,
        requirementSummary = requirementSummary,
        archivedRecipeMaterialNames = archivedRecipeMaterialNames,
        archivedRecipeMaterialsMessage = archivedRecipeMaterialsMessage,
        batchCodeError = draft.batchCodeError,
        orderError = draft.orderError,
        variantError = draft.variantError,
        recipeError = draft.recipeError,
        plannedUnitsError = draft.plannedUnitsError,
        manualMaterialsError = draft.manualMaterialsError,
        generalError = draft.generalError,
        savedBatchId = draft.savedBatchId,
      )
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = ProductionBatchFormUiState(),
    )

  fun selectProductionMethod(method: ProductionMethod) {
    val currentUi = uiState.value
    if (method == ProductionMethod.MADE_TO_ORDER && !currentUi.isMadeToOrderEnabled) return
    draftState.update { current ->
      if (method == ProductionMethod.READY_STOCK) {
        current.copy(
          productionMethod = ProductionMethod.READY_STOCK,
          selectedOrderId = null,
          explicitlySelectedNoRecipe = false,
          manualMaterialInputs = emptyList(),
          orderError = null,
          variantError = null,
          recipeError = null,
          manualMaterialsError = null,
          generalError = null,
        )
      } else {
        val defaultOrder = currentUi.eligibleOrders.firstOrNull()
        val defaultVariantId = defaultOrder?.itemVariantQuantities?.keys?.firstOrNull()
        val defaultPlanned =
          defaultVariantId?.let { defaultOrder.itemVariantQuantities[it] }?.takeIf { it > 0 }
        current.copy(
          productionMethod = ProductionMethod.MADE_TO_ORDER,
          selectedOrderId = defaultOrder?.orderId,
          selectedVariantId = defaultVariantId,
          selectedRecipeVersionId = null,
          explicitlySelectedNoRecipe = false,
          plannedUnitsText = defaultPlanned?.toString() ?: current.plannedUnitsText,
          orderError = null,
          variantError = null,
          recipeError = null,
          manualMaterialsError = null,
          generalError = null,
        )
      }
    }
  }

  fun selectOrder(orderId: Long) {
    val order = uiState.value.eligibleOrders.firstOrNull { it.orderId == orderId } ?: return
    val defaultVariantId = order.itemVariantQuantities.keys.firstOrNull()
    val defaultQty = defaultVariantId?.let { order.itemVariantQuantities[it] }?.takeIf { it > 0 }
    draftState.update {
      it.copy(
        selectedOrderId = orderId,
        selectedVariantId = defaultVariantId,
        selectedRecipeVersionId = null,
        explicitlySelectedNoRecipe = false,
        manualMaterialInputs = emptyList(),
        plannedUnitsText = defaultQty?.toString() ?: it.plannedUnitsText,
        orderError = null,
        variantError = null,
        recipeError = null,
        manualMaterialsError = null,
        generalError = null,
      )
    }
  }

  fun selectVariant(variantId: Long) {
    val currentUi = uiState.value
    val orderQty =
      if (currentUi.productionMethod == ProductionMethod.MADE_TO_ORDER) {
        currentUi.selectedOrder?.itemVariantQuantities?.get(variantId)
      } else {
        null
      }
    draftState.update {
      it.copy(
        selectedVariantId = variantId,
        selectedRecipeVersionId = null,
        explicitlySelectedNoRecipe = false,
        manualMaterialInputs = emptyList(),
        plannedUnitsText = orderQty?.toString() ?: it.plannedUnitsText,
        variantError = null,
        recipeError = null,
        manualMaterialsError = null,
        generalError = null,
      )
    }
  }

  fun selectRecipeVersion(recipeVersionId: Long) {
    draftState.update {
      it.copy(
        selectedRecipeVersionId = recipeVersionId,
        explicitlySelectedNoRecipe = false,
        manualMaterialInputs = emptyList(),
        recipeError = null,
        manualMaterialsError = null,
        generalError = null,
      )
    }
  }

  fun selectNoRecipeManualMode() {
    if (uiState.value.productionMethod != ProductionMethod.MADE_TO_ORDER) return
    draftState.update {
      it.copy(
        selectedRecipeVersionId = null,
        explicitlySelectedNoRecipe = true,
        recipeError = null,
        manualMaterialsError = null,
        generalError = null,
      )
    }
  }

  fun updateBatchCode(code: String) {
    draftState.update { it.copy(batchCode = code, batchCodeError = null, generalError = null) }
  }

  fun updatePlannedUnits(units: String) {
    draftState.update { it.copy(plannedUnitsText = units, plannedUnitsError = null, generalError = null) }
  }

  fun updateNotes(notes: String) {
    draftState.update { it.copy(notes = notes, generalError = null) }
  }

  fun addManualMaterial(material: RawMaterialListProjection) {
    draftState.update { current ->
      if (current.manualMaterialInputs.any { it.rawMaterialId == material.rawMaterialId }) {
        return@update current.copy(
          manualMaterialsError = ProductionValidator.ERROR_MANUAL_MATERIALS_DUPLICATE
        )
      }
      current.copy(
        manualMaterialInputs =
          current.manualMaterialInputs +
            ManualMaterialInputState(
              rawMaterialId = material.rawMaterialId,
              quantityText = "",
              selectedUnit = material.displayUnit,
            ),
        manualMaterialsError = null,
        generalError = null,
      )
    }
  }

  fun updateManualMaterialQuantity(rawMaterialId: Long, quantityText: String) {
    draftState.update { current ->
      current.copy(
        manualMaterialInputs =
          current.manualMaterialInputs.map { row ->
            if (row.rawMaterialId == rawMaterialId) {
              row.copy(quantityText = quantityText, errorMessage = null)
            } else {
              row
            }
          },
        manualMaterialsError = null,
        generalError = null,
      )
    }
  }

  fun updateManualMaterialUnit(rawMaterialId: Long, unit: MeasurementUnit) {
    draftState.update { current ->
      current.copy(
        manualMaterialInputs =
          current.manualMaterialInputs.map { row ->
            if (row.rawMaterialId == rawMaterialId) {
              row.copy(selectedUnit = unit, errorMessage = null)
            } else {
              row
            }
          },
        manualMaterialsError = null,
        generalError = null,
      )
    }
  }

  fun removeManualMaterial(rawMaterialId: Long) {
    draftState.update { current ->
      current.copy(
        manualMaterialInputs =
          current.manualMaterialInputs.filterNot { it.rawMaterialId == rawMaterialId },
        manualMaterialsError = null,
      )
    }
  }

  fun saveDraftBatch() {
    val currentDraft = draftState.value
    val currentUi = uiState.value
    if (currentDraft.isSaving) return

    var hasError = false
    val codeResult = ProductionValidator.validateBatchCode(currentDraft.batchCode)
    val codeError =
      if (codeResult is ProductionValidationResult.Invalid) {
        hasError = true
        codeResult.message
      } else {
        null
      }

    val plannedResult = ProductionValidator.validatePlannedUnits(currentDraft.plannedUnitsText)
    val plannedError =
      if (plannedResult is ProductionValidationResult.Invalid) {
        hasError = true
        plannedResult.message
      } else {
        null
      }

    val orderError =
      if (currentUi.productionMethod == ProductionMethod.MADE_TO_ORDER && currentUi.selectedOrderId == null) {
        hasError = true
        "Select an open order for Made-to-Order production"
      } else {
        null
      }

    val variantId = currentUi.selectedVariantId
    val variantError =
      if (variantId == null) {
        hasError = true
        "Select a product variant"
      } else {
        null
      }

    val recipeVersionId = currentUi.selectedRecipeVersionId
    val recipeError =
      when {
        currentUi.productionMethod == ProductionMethod.READY_STOCK && recipeVersionId == null -> {
          hasError = true
          ProductionValidator.ERROR_READY_STOCK_RECIPE_REQUIRED
        }
        currentUi.archivedRecipeMaterialsMessage != null -> {
          hasError = true
          currentUi.archivedRecipeMaterialsMessage
        }
        else -> null
      }

    var manualMaterialsError: String? = null
    val manualDrafts = mutableListOf<ManualMaterialInputDraft>()
    val uiManualRowsById = currentUi.manualMaterials.associateBy { it.rawMaterialId }

    val validatedManualInputs =
      if (currentUi.isManualMaterialsMode) {
        if (currentDraft.manualMaterialInputs.isEmpty()) {
          hasError = true
          manualMaterialsError = ProductionValidator.ERROR_MANUAL_MATERIALS_REQUIRED
          currentDraft.manualMaterialInputs
        } else {
          currentDraft.manualMaterialInputs.map { row ->
            val expectedDim = uiManualRowsById[row.rawMaterialId]?.dimension ?: row.selectedUnit.dimension
            when (
              val qtyRes =
                ProductionValidator.validatePositiveMaterialQuantity(
                  rawInput = row.quantityText,
                  unit = row.selectedUnit,
                  expectedDimension = expectedDim,
                  field = ProductionValidationField.MANUAL_MATERIALS,
                )
            ) {
              is ProductionValidationResult.Valid -> {
                manualDrafts +=
                  ManualMaterialInputDraft(
                    rawMaterialId = row.rawMaterialId,
                    plannedQuantityBase = qtyRes.value,
                    displayUnit = row.selectedUnit,
                  )
                row.copy(errorMessage = null)
              }
              is ProductionValidationResult.Invalid -> {
                hasError = true
                if (manualMaterialsError == null) manualMaterialsError = qtyRes.message
                row.copy(errorMessage = qtyRes.message)
              }
            }
          }
        }
      } else {
        currentDraft.manualMaterialInputs
      }

    if (currentUi.isManualMaterialsMode && !hasError) {
      val listCheck = ProductionValidator.validateManualMaterialInputs(manualDrafts)
      if (listCheck is ProductionValidationResult.Invalid) {
        hasError = true
        manualMaterialsError = listCheck.message
      }
    }

    if (hasError) {
      draftState.update {
        it.copy(
          batchCodeError = codeError,
          plannedUnitsError = plannedError,
          orderError = orderError,
          variantError = variantError,
          recipeError = recipeError,
          manualMaterialsError = manualMaterialsError,
          manualMaterialInputs = validatedManualInputs,
        )
      }
      return
    }

    val validCode = (codeResult as ProductionValidationResult.Valid).value
    val validPlanned = (plannedResult as ProductionValidationResult.Valid).value

    draftState.update { it.copy(isSaving = true, generalError = null) }
    viewModelScope.launch {
      try {
        val batchId =
          productionRepository.createBatch(
            batchCode = validCode,
            productVariantId = variantId!!,
            recipeVersionId = recipeVersionId,
            productionMethod = currentUi.productionMethod,
            orderId = if (currentUi.productionMethod == ProductionMethod.MADE_TO_ORDER) currentUi.selectedOrderId else null,
            plannedUnits = validPlanned,
            notes = currentDraft.notes,
            manualMaterialInputs = if (currentUi.isManualMaterialsMode) manualDrafts else emptyList(),
            transactionRef = currentDraft.submissionTransactionRef,
          )
        draftState.update {
          it.copy(
            isSaving = false,
            savedBatchId = batchId,
          )
        }
      } catch (e: ProductionValidationException) {
        draftState.update { state ->
          state.copy(
            isSaving = false,
            batchCodeError = if (e.field == ProductionValidationField.BATCH_CODE) e.message else state.batchCodeError,
            recipeError = if (e.field == ProductionValidationField.RECIPE) e.message else state.recipeError,
            manualMaterialsError = if (e.field == ProductionValidationField.MANUAL_MATERIALS) e.message else state.manualMaterialsError,
            generalError =
              if (
                e.field != ProductionValidationField.BATCH_CODE &&
                  e.field != ProductionValidationField.RECIPE &&
                  e.field != ProductionValidationField.MANUAL_MATERIALS
              ) {
                e.message
              } else {
                state.generalError
              },
          )
        }
      } catch (e: Exception) {
        draftState.update {
          it.copy(isSaving = false, generalError = e.message ?: "Unable to save production batch")
        }
      }
    }
  }
}
