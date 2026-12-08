package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.model.RawMaterialListProjection
import com.example.data.repository.InventoryRepository
import com.example.data.repository.ProductRepository
import com.example.data.repository.RecipeIngredientDraft
import com.example.data.repository.RecipeRepository
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.UnitDimension
import com.example.domain.util.CostAllocator
import com.example.domain.util.UnitConverter
import com.example.domain.validation.RecipeValidationException
import com.example.domain.validation.RecipeValidationField
import com.example.domain.validation.RecipeValidationResult
import com.example.domain.validation.RecipeValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode

data class SelectableVariantOption(
  val variantId: Long,
  val productId: Long,
  val productName: String,
  val variantName: String,
  val sellingPriceSen: Long,
  val isProductActive: Boolean,
  val isVariantActive: Boolean,
) {
  val fullLabel: String
    get() = "$productName — $variantName"
}

data class RecipeIngredientRowUi(
  val rawMaterialId: Long,
  val materialName: String,
  val dimension: UnitDimension,
  val quantityText: String,
  val selectedUnit: MeasurementUnit,
  val compatibleUnits: List<MeasurementUnit>,
  val notes: String,
  val referenceCostSen: Long,
  val referenceQtyBase: Long,
  val estimatedLineCostSen: Long,
  val errorMessage: String? = null,
)

data class RecipeFormUiState(
  val isEditMode: Boolean = false,
  val isLoading: Boolean = true,
  val isSaving: Boolean = false,
  val notFound: Boolean = false,
  val recipeId: Long? = null,
  val currentVersionNumber: Int = 1,
  val referencingBatchCount: Int = 0,
  val isCurrentVersionLockedByBatches: Boolean = false,
  val forceNewVersion: Boolean = false,
  val selectedVariantId: Long? = null,
  val selectedVariantLabel: String = "",
  val selectableVariants: List<SelectableVariantOption> = emptyList(),
  val availableRawMaterials: List<RawMaterialListProjection> = emptyList(),
  val name: String = "",
  val description: String = "",
  val yieldUnitsText: String = "1",
  val yieldWeightGramsText: String = "",
  val instructions: String = "",
  val ingredients: List<RecipeIngredientRowUi> = emptyList(),
  val estimatedBatchCostSen: Long = 0L,
  val estimatedUnitCostSen: Long = 0L,
  val variantError: String? = null,
  val nameError: String? = null,
  val yieldUnitsError: String? = null,
  val yieldWeightError: String? = null,
  val ingredientsError: String? = null,
  val generalError: String? = null,
  val savedRecipeId: Long? = null,
  val savedVersionNumber: Int? = null,
  val createdNewVersion: Boolean = false,
)

private data class RecipeFormDraft(
  val isInitialized: Boolean = false,
  val notFound: Boolean = false,
  val currentVersionNumber: Int = 1,
  val referencingBatchCount: Int = 0,
  val forceNewVersion: Boolean = false,
  val selectedVariantId: Long? = null,
  val name: String = "",
  val description: String = "",
  val yieldUnitsText: String = "1",
  val yieldWeightGramsText: String = "",
  val instructions: String = "",
  val ingredientInputs: List<RecipeIngredientInput> = emptyList(),
  val isSaving: Boolean = false,
  val variantError: String? = null,
  val nameError: String? = null,
  val yieldUnitsError: String? = null,
  val yieldWeightError: String? = null,
  val ingredientsError: String? = null,
  val generalError: String? = null,
  val savedRecipeId: Long? = null,
  val savedVersionNumber: Int? = null,
  val createdNewVersion: Boolean = false,
)

private data class RecipeIngredientInput(
  val rawMaterialId: Long,
  val quantityText: String,
  val selectedUnit: MeasurementUnit,
  val notes: String = "",
  val errorMessage: String? = null,
)

class RecipeFormViewModel(
  private val recipeId: Long?,
  private val preselectedVariantId: Long?,
  private val recipeRepository: RecipeRepository,
  productRepository: ProductRepository,
  inventoryRepository: InventoryRepository,
) : ViewModel() {

  private val draftState =
    MutableStateFlow(
      RecipeFormDraft(
        isInitialized = recipeId == null,
        selectedVariantId = preselectedVariantId,
      )
    )

  init {
    if (recipeId != null) {
      viewModelScope.launch {
        val loaded = recipeRepository.getRecipeWithVersions(recipeId)
        if (loaded == null) {
          draftState.update { it.copy(isInitialized = true, notFound = true) }
        } else {
          val currentVersion =
            loaded.versions.firstOrNull { it.version.isCurrent }
              ?: loaded.versions.maxByOrNull { it.version.versionNumber }
          val batchRefs =
            if (currentVersion != null) {
              recipeRepository.countBatchesReferencingVersion(currentVersion.version.id)
            } else {
              0
            }
          val initialIngredients =
            currentVersion?.items?.map { item ->
              RecipeIngredientInput(
                rawMaterialId = item.rawMaterialId,
                quantityText = formatNumericForInput(item.quantityRequiredBase, item.displayUnit),
                selectedUnit = item.displayUnit,
                notes = item.notes.orEmpty(),
              )
            }.orEmpty()
          draftState.update {
            it.copy(
              isInitialized = true,
              notFound = false,
              currentVersionNumber = currentVersion?.version?.versionNumber ?: 1,
              referencingBatchCount = batchRefs,
              selectedVariantId = loaded.recipe.productVariantId,
              name = loaded.recipe.name,
              description = loaded.recipe.description.orEmpty(),
              yieldUnitsText = (currentVersion?.version?.yieldUnits ?: 1).toString(),
              yieldWeightGramsText = currentVersion?.version?.yieldWeightGrams?.toString().orEmpty(),
              instructions = currentVersion?.version?.instructions.orEmpty(),
              ingredientInputs = initialIngredients,
            )
          }
        }
      }
    }
  }

  val uiState: StateFlow<RecipeFormUiState> =
    combine(
      draftState,
      productRepository.observeAllProducts(),
      inventoryRepository.observeRawMaterialListProjections(),
    ) { draft, allProducts, allMaterials ->
      val activeVariantOptions =
        allProducts
          .filter { it.product.isActive }
          .flatMap { p ->
            p.variants
              .filter { it.isActive }
              .map { v ->
                SelectableVariantOption(
                  variantId = v.id,
                  productId = p.product.id,
                  productName = p.product.name,
                  variantName = v.variantName,
                  sellingPriceSen = v.sellingPriceSen,
                  isProductActive = p.product.isActive,
                  isVariantActive = v.isActive,
                )
              }
          }
          .sortedBy { it.fullLabel.lowercase() }

      val allVariantMap =
        buildMap {
          allProducts.forEach { p ->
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

      val selectedVariantLabel =
        draft.selectedVariantId?.let { allVariantMap[it]?.fullLabel ?: "Variant #$it" }.orEmpty()

      val materialsById = allMaterials.associateBy { it.rawMaterialId }
      val selectedMaterialIds = draft.ingredientInputs.map { it.rawMaterialId }.toSet()
      val availableActiveMaterials =
        allMaterials
          .filter { it.isActive && it.rawMaterialId !in selectedMaterialIds }
          .sortedBy { it.name.lowercase() }

      var estBatchCostSen = 0L
      val rows =
        draft.ingredientInputs.map { input ->
          val mat = materialsById[input.rawMaterialId]
          val dimension = mat?.dimension ?: input.selectedUnit.dimension
          val parsedBase =
            runCatching {
              val trimmed = input.quantityText.trim()
              if (trimmed.isEmpty()) 0L
              else UnitConverter.toBaseUnitsFromDecimal(trimmed, input.selectedUnit)
            }.getOrDefault(0L)
          val lineCostSen =
            if (mat != null && parsedBase > 0L) {
              CostAllocator.allocateLineCostSen(
                quantityUsedBase = parsedBase,
                costBasisSen = mat.referenceCostSen,
                costBasisQtyBase = mat.referenceQtyBase,
              )
            } else {
              0L
            }
          estBatchCostSen += lineCostSen
          RecipeIngredientRowUi(
            rawMaterialId = input.rawMaterialId,
            materialName = mat?.name ?: "Material #${input.rawMaterialId}",
            dimension = dimension,
            quantityText = input.quantityText,
            selectedUnit = input.selectedUnit,
            compatibleUnits = RecipeValidator.compatibleUnitsFor(dimension),
            notes = input.notes,
            referenceCostSen = mat?.referenceCostSen ?: 0L,
            referenceQtyBase = mat?.referenceQtyBase ?: 1L,
            estimatedLineCostSen = lineCostSen,
            errorMessage = input.errorMessage,
          )
        }

      val parsedYield = draft.yieldUnitsText.trim().toIntOrNull()?.takeIf { it > 0 } ?: 1
      val estUnitCostSen =
        if (estBatchCostSen > 0L) CostAllocator.allocateUnitCostSen(estBatchCostSen, parsedYield)
        else 0L

      RecipeFormUiState(
        isEditMode = recipeId != null,
        isLoading = !draft.isInitialized,
        isSaving = draft.isSaving,
        notFound = draft.notFound,
        recipeId = recipeId,
        currentVersionNumber = draft.currentVersionNumber,
        referencingBatchCount = draft.referencingBatchCount,
        isCurrentVersionLockedByBatches = draft.referencingBatchCount > 0,
        forceNewVersion = draft.forceNewVersion,
        selectedVariantId = draft.selectedVariantId,
        selectedVariantLabel = selectedVariantLabel,
        selectableVariants = activeVariantOptions,
        availableRawMaterials = availableActiveMaterials,
        name = draft.name,
        description = draft.description,
        yieldUnitsText = draft.yieldUnitsText,
        yieldWeightGramsText = draft.yieldWeightGramsText,
        instructions = draft.instructions,
        ingredients = rows,
        estimatedBatchCostSen = estBatchCostSen,
        estimatedUnitCostSen = estUnitCostSen,
        variantError = draft.variantError,
        nameError = draft.nameError,
        yieldUnitsError = draft.yieldUnitsError,
        yieldWeightError = draft.yieldWeightError,
        ingredientsError = draft.ingredientsError,
        generalError = draft.generalError,
        savedRecipeId = draft.savedRecipeId,
        savedVersionNumber = draft.savedVersionNumber,
        createdNewVersion = draft.createdNewVersion,
      )
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = RecipeFormUiState(isEditMode = recipeId != null, recipeId = recipeId),
    )

  fun selectVariant(variantId: Long) {
    if (recipeId != null) return // Variant ownership is immutable on existing recipes
    draftState.update { it.copy(selectedVariantId = variantId, variantError = null, generalError = null) }
  }

  fun updateName(value: String) {
    draftState.update { it.copy(name = value, nameError = null, generalError = null) }
  }

  fun updateDescription(value: String) {
    draftState.update { it.copy(description = value, generalError = null) }
  }

  fun updateYieldUnits(value: String) {
    draftState.update { it.copy(yieldUnitsText = value, yieldUnitsError = null, generalError = null) }
  }

  fun updateYieldWeightGrams(value: String) {
    draftState.update { it.copy(yieldWeightGramsText = value, yieldWeightError = null, generalError = null) }
  }

  fun updateInstructions(value: String) {
    draftState.update { it.copy(instructions = value, generalError = null) }
  }

  fun setForceNewVersion(enabled: Boolean) {
    draftState.update { it.copy(forceNewVersion = enabled) }
  }

  fun addIngredient(material: RawMaterialListProjection) {
    draftState.update { current ->
      if (current.ingredientInputs.any { it.rawMaterialId == material.rawMaterialId }) {
        return@update current.copy(ingredientsError = RecipeValidator.ERROR_DUPLICATE_INGREDIENT)
      }
      current.copy(
        ingredientInputs =
          current.ingredientInputs +
            RecipeIngredientInput(
              rawMaterialId = material.rawMaterialId,
              quantityText = "",
              selectedUnit = material.displayUnit,
            ),
        ingredientsError = null,
        generalError = null,
      )
    }
  }

  fun updateIngredientQuantity(rawMaterialId: Long, quantityText: String) {
    draftState.update { current ->
      current.copy(
        ingredientInputs =
          current.ingredientInputs.map { row ->
            if (row.rawMaterialId == rawMaterialId) {
              row.copy(quantityText = quantityText, errorMessage = null)
            } else {
              row
            }
          },
        ingredientsError = null,
        generalError = null,
      )
    }
  }

  fun updateIngredientUnit(rawMaterialId: Long, unit: MeasurementUnit) {
    draftState.update { current ->
      current.copy(
        ingredientInputs =
          current.ingredientInputs.map { row ->
            if (row.rawMaterialId == rawMaterialId) {
              row.copy(selectedUnit = unit, errorMessage = null)
            } else {
              row
            }
          },
        ingredientsError = null,
        generalError = null,
      )
    }
  }

  fun updateIngredientNotes(rawMaterialId: Long, notes: String) {
    draftState.update { current ->
      current.copy(
        ingredientInputs =
          current.ingredientInputs.map { row ->
            if (row.rawMaterialId == rawMaterialId) row.copy(notes = notes) else row
          }
      )
    }
  }

  fun removeIngredient(rawMaterialId: Long) {
    draftState.update { current ->
      current.copy(
        ingredientInputs = current.ingredientInputs.filterNot { it.rawMaterialId == rawMaterialId },
        ingredientsError = null,
      )
    }
  }

  fun saveRecipe() {
    val current = draftState.value
    if (current.isSaving) return

    var hasError = false
    val variantId = current.selectedVariantId
    val variantError =
      if (variantId == null) {
        hasError = true
        RecipeValidator.ERROR_VARIANT_REQUIRED
      } else {
        null
      }

    val nameResult = RecipeValidator.validateName(current.name)
    val nameError =
      if (nameResult is RecipeValidationResult.Invalid) {
        hasError = true
        nameResult.message
      } else {
        null
      }

    val yieldResult = RecipeValidator.validateYieldUnits(current.yieldUnitsText)
    val yieldError =
      if (yieldResult is RecipeValidationResult.Invalid) {
        hasError = true
        yieldResult.message
      } else {
        null
      }

    val weightResult = RecipeValidator.validateOptionalYieldWeightGrams(current.yieldWeightGramsText)
    val weightError =
      if (weightResult is RecipeValidationResult.Invalid) {
        hasError = true
        weightResult.message
      } else {
        null
      }

    val dupResult =
      RecipeValidator.validateNoDuplicateMaterials(current.ingredientInputs.map { it.rawMaterialId })
    var ingredientsError: String? =
      if (dupResult is RecipeValidationResult.Invalid) {
        hasError = true
        dupResult.message
      } else {
        null
      }

    val currentUiIngredients = uiState.value.ingredients.associateBy { it.rawMaterialId }
    val ingredientDrafts = mutableListOf<RecipeIngredientDraft>()
    val validatedInputs =
      current.ingredientInputs.map { input ->
        val expectedDim = currentUiIngredients[input.rawMaterialId]?.dimension ?: input.selectedUnit.dimension
        when (
          val qtyRes =
            RecipeValidator.validateIngredientQuantity(
              rawInput = input.quantityText,
              unit = input.selectedUnit,
              expectedDimension = expectedDim,
            )
        ) {
          is RecipeValidationResult.Valid -> {
            ingredientDrafts +=
              RecipeIngredientDraft(
                rawMaterialId = input.rawMaterialId,
                quantityRequiredBase = qtyRes.value,
                displayUnit = input.selectedUnit,
                notes = input.notes,
              )
            input.copy(errorMessage = null)
          }
          is RecipeValidationResult.Invalid -> {
            hasError = true
            if (ingredientsError == null) ingredientsError = qtyRes.message
            input.copy(errorMessage = qtyRes.message)
          }
        }
      }

    if (hasError) {
      draftState.update {
        it.copy(
          variantError = variantError,
          nameError = nameError,
          yieldUnitsError = yieldError,
          yieldWeightError = weightError,
          ingredientsError = ingredientsError,
          ingredientInputs = validatedInputs,
        )
      }
      return
    }

    val validName = (nameResult as RecipeValidationResult.Valid).value
    val validYield = (yieldResult as RecipeValidationResult.Valid).value
    val validWeight = (weightResult as RecipeValidationResult.Valid).value

    draftState.update { it.copy(isSaving = true, generalError = null) }
    viewModelScope.launch {
      try {
        if (recipeId == null) {
          val createdId =
            recipeRepository.createRecipeWithInitialVersion(
              productVariantId = variantId!!,
              name = validName,
              description = current.description,
              yieldUnits = validYield,
              yieldWeightGrams = validWeight,
              instructions = current.instructions,
              items = ingredientDrafts,
            )
          draftState.update {
            it.copy(
              isSaving = false,
              savedRecipeId = createdId,
              savedVersionNumber = 1,
              createdNewVersion = true,
            )
          }
        } else {
          val revision =
            recipeRepository.saveRecipeRevision(
              recipeId = recipeId,
              name = validName,
              description = current.description,
              yieldUnits = validYield,
              yieldWeightGrams = validWeight,
              instructions = current.instructions,
              items = ingredientDrafts,
              forceNewVersion = current.forceNewVersion,
            )
          draftState.update {
            it.copy(
              isSaving = false,
              savedRecipeId = revision.recipeId,
              savedVersionNumber = revision.versionNumber,
              createdNewVersion = revision.createdNewVersion,
            )
          }
        }
      } catch (e: RecipeValidationException) {
        draftState.update { state ->
          state.copy(
            isSaving = false,
            variantError = if (e.field == RecipeValidationField.VARIANT) e.message else state.variantError,
            nameError = if (e.field == RecipeValidationField.NAME) e.message else state.nameError,
            yieldUnitsError = if (e.field == RecipeValidationField.YIELD_UNITS) e.message else state.yieldUnitsError,
            yieldWeightError = if (e.field == RecipeValidationField.YIELD_WEIGHT) e.message else state.yieldWeightError,
            ingredientsError = if (e.field == RecipeValidationField.INGREDIENTS) e.message else state.ingredientsError,
            generalError = if (e.field == RecipeValidationField.GENERAL) e.message else state.generalError,
          )
        }
      } catch (e: Exception) {
        draftState.update {
          it.copy(isSaving = false, generalError = e.message ?: "Unable to save recipe")
        }
      }
    }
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
