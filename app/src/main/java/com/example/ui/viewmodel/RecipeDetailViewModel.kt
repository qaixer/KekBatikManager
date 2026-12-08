package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.InventoryRepository
import com.example.data.repository.ProductRepository
import com.example.data.repository.RecipeRepository
import com.example.domain.model.MeasurementUnit
import com.example.domain.util.CostAllocator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RecipeIngredientDetailUi(
  val rawMaterialId: Long,
  val materialName: String,
  val quantityRequiredBase: Long,
  val displayUnit: MeasurementUnit,
  val notes: String?,
  val currentOnHandBase: Long,
  val estimatedCostSen: Long,
)

data class RecipeVersionDetailUi(
  val versionId: Long,
  val versionNumber: Int,
  val isCurrent: Boolean,
  val yieldUnits: Int,
  val yieldWeightGrams: Int?,
  val instructions: String?,
  val createdAt: Long,
  val referencingBatchCount: Int,
  val ingredients: List<RecipeIngredientDetailUi>,
  val estimatedBatchCostSen: Long,
  val estimatedUnitCostSen: Long,
)

data class RecipeDetailUiState(
  val isLoading: Boolean = true,
  val notFound: Boolean = false,
  val recipeId: Long = 0L,
  val name: String = "",
  val description: String? = null,
  val isActive: Boolean = true,
  val productVariantId: Long = 0L,
  val productName: String = "",
  val variantName: String = "",
  val isProductActive: Boolean = true,
  val isVariantActive: Boolean = true,
  val currentVersion: RecipeVersionDetailUi? = null,
  val versions: List<RecipeVersionDetailUi> = emptyList(),
  val canPlanReadyStockBatch: Boolean = false,
  val isUpdatingStatus: Boolean = false,
  val feedbackMessage: String? = null,
  val errorMessage: String? = null,
)

private data class RecipeDetailActionState(
  val isUpdatingStatus: Boolean = false,
  val feedbackMessage: String? = null,
  val errorMessage: String? = null,
)

class RecipeDetailViewModel(
  private val recipeId: Long,
  private val recipeRepository: RecipeRepository,
  productRepository: ProductRepository,
  inventoryRepository: InventoryRepository,
) : ViewModel() {

  private val actionState = MutableStateFlow(RecipeDetailActionState())

  val uiState: StateFlow<RecipeDetailUiState> =
    combine(
      recipeRepository.observeRecipe(recipeId),
      recipeRepository.observeBatchCountsForRecipe(recipeId),
      productRepository.observeAllProducts(),
      inventoryRepository.observeRawMaterialListProjections(),
      actionState,
    ) { recipeWithVersions, batchCounts, allProducts, allMaterials, actions ->
      if (recipeWithVersions == null) {
        return@combine RecipeDetailUiState(
          isLoading = false,
          notFound = true,
          recipeId = recipeId,
          errorMessage = actions.errorMessage,
        )
      }

      val productVariantPair =
        allProducts.firstNotNullOfOrNull { p ->
          p.variants.firstOrNull { it.id == recipeWithVersions.recipe.productVariantId }?.let { v ->
            p.product to v
          }
        }
      val materialsById = allMaterials.associateBy { it.rawMaterialId }
      val batchCountByVersionId = batchCounts.associate { it.recipeVersionId to it.batchCount }

      val versionModels =
        recipeWithVersions.versions
          .sortedByDescending { it.version.versionNumber }
          .map { versionWithItems ->
            val v = versionWithItems.version
            var batchCostSen = 0L
            val ingredientModels =
              versionWithItems.items.map { item ->
                val mat = materialsById[item.rawMaterialId]
                val lineCost =
                  if (mat != null) {
                    CostAllocator.allocateLineCostSen(
                      quantityUsedBase = item.quantityRequiredBase,
                      costBasisSen = mat.referenceCostSen,
                      costBasisQtyBase = mat.referenceQtyBase,
                    )
                  } else {
                    0L
                  }
                batchCostSen += lineCost
                RecipeIngredientDetailUi(
                  rawMaterialId = item.rawMaterialId,
                  materialName = mat?.name ?: "Material #${item.rawMaterialId}",
                  quantityRequiredBase = item.quantityRequiredBase,
                  displayUnit = item.displayUnit,
                  notes = item.notes,
                  currentOnHandBase = mat?.onHandBase ?: 0L,
                  estimatedCostSen = lineCost,
                )
              }
            val unitCost =
              if (v.yieldUnits > 0) CostAllocator.allocateUnitCostSen(batchCostSen, v.yieldUnits)
              else 0L
            RecipeVersionDetailUi(
              versionId = v.id,
              versionNumber = v.versionNumber,
              isCurrent = v.isCurrent,
              yieldUnits = v.yieldUnits,
              yieldWeightGrams = v.yieldWeightGrams,
              instructions = v.instructions,
              createdAt = v.createdAt,
              referencingBatchCount = batchCountByVersionId[v.id] ?: 0,
              ingredients = ingredientModels,
              estimatedBatchCostSen = batchCostSen,
              estimatedUnitCostSen = unitCost,
            )
          }

      val currentVersion = versionModels.firstOrNull { it.isCurrent } ?: versionModels.firstOrNull()
      val isProductActive = productVariantPair?.first?.isActive ?: false
      val isVariantActive = productVariantPair?.second?.isActive ?: false

      RecipeDetailUiState(
        isLoading = false,
        notFound = false,
        recipeId = recipeWithVersions.recipe.id,
        name = recipeWithVersions.recipe.name,
        description = recipeWithVersions.recipe.description,
        isActive = recipeWithVersions.recipe.isActive,
        productVariantId = recipeWithVersions.recipe.productVariantId,
        productName = productVariantPair?.first?.name ?: "Unknown Product",
        variantName = productVariantPair?.second?.variantName ?: "Variant #${recipeWithVersions.recipe.productVariantId}",
        isProductActive = isProductActive,
        isVariantActive = isVariantActive,
        currentVersion = currentVersion,
        versions = versionModels,
        canPlanReadyStockBatch =
          recipeWithVersions.recipe.isActive && isProductActive && isVariantActive && currentVersion != null,
        isUpdatingStatus = actions.isUpdatingStatus,
        feedbackMessage = actions.feedbackMessage,
        errorMessage = actions.errorMessage,
      )
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = RecipeDetailUiState(recipeId = recipeId),
    )

  fun archiveRecipe() {
    updateActiveStatus(isActive = false, successMessage = "Recipe archived")
  }

  fun restoreRecipe() {
    updateActiveStatus(isActive = true, successMessage = "Recipe restored")
  }

  fun clearMessages() {
    actionState.update { it.copy(feedbackMessage = null, errorMessage = null) }
  }

  private fun updateActiveStatus(isActive: Boolean, successMessage: String) {
    if (actionState.value.isUpdatingStatus) return
    actionState.update { it.copy(isUpdatingStatus = true, feedbackMessage = null, errorMessage = null) }
    viewModelScope.launch {
      try {
        recipeRepository.setRecipeActive(recipeId = recipeId, isActive = isActive)
        actionState.update { it.copy(isUpdatingStatus = false, feedbackMessage = successMessage) }
      } catch (e: Exception) {
        actionState.update {
          it.copy(
            isUpdatingStatus = false,
            errorMessage = e.message ?: "Unable to update recipe status",
          )
        }
      }
    }
  }
}
