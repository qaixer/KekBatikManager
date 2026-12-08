package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.model.ProductWithVariantsAndImages
import com.example.data.local.model.ProductionBatchWithUsage
import com.example.data.local.model.RawMaterialListProjection
import com.example.data.local.model.RecipeWithVersions
import com.example.data.repository.InventoryRepository
import com.example.data.repository.ProductRepository
import com.example.data.repository.ProductionRepository
import com.example.data.repository.RecipeRepository
import com.example.domain.model.ProductionBatchStatus
import com.example.domain.model.ProductionMethod
import com.example.domain.model.WastageTargetType
import com.example.domain.util.CostAllocator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class ProductionHubTab {
  BATCHES,
  RECIPES,
}

enum class BatchStatusFilter {
  ALL,
  PLANNED,
  IN_PROGRESS,
  COMPLETED,
  CANCELLED,
}

enum class BatchMethodFilter {
  ALL,
  READY_STOCK,
  MADE_TO_ORDER,
}

enum class RecipeStatusFilter {
  ACTIVE,
  ARCHIVED,
  ALL,
}

data class ProductionBatchListItem(
  val batchId: Long,
  val batchCode: String,
  val productVariantId: Long,
  val productName: String,
  val variantName: String,
  val recipeName: String?,
  val recipeVersionNumber: Int?,
  val productionMethod: ProductionMethod,
  val orderId: Long?,
  val plannedUnits: Int,
  val actualUnitsProduced: Int,
  val totalProductionCostSen: Long,
  val status: ProductionBatchStatus,
  val materialCount: Int,
  val hasRawWastage: Boolean,
  val hasAnyWastage: Boolean,
  val createdAt: Long,
  val startedAt: Long?,
  val completedAt: Long?,
  val notes: String?,
) {
  val isTotalLossCancelled: Boolean
    get() = status == ProductionBatchStatus.CANCELLED && hasRawWastage
}

data class RecipeListItem(
  val recipeId: Long,
  val name: String,
  val description: String?,
  val productVariantId: Long,
  val productName: String,
  val variantName: String,
  val isProductActive: Boolean,
  val isVariantActive: Boolean,
  val isActive: Boolean,
  val currentVersionId: Long?,
  val currentVersionNumber: Int,
  val versionCount: Int,
  val yieldUnits: Int,
  val ingredientCount: Int,
  val estimatedBatchCostSen: Long,
  val estimatedUnitCostSen: Long,
  val updatedAt: Long,
)

data class ProductionUiState(
  val isLoading: Boolean = true,
  val activeTab: ProductionHubTab = ProductionHubTab.BATCHES,
  val searchQuery: String = "",
  val batchStatusFilter: BatchStatusFilter = BatchStatusFilter.ALL,
  val batchMethodFilter: BatchMethodFilter = BatchMethodFilter.ALL,
  val recipeStatusFilter: RecipeStatusFilter = RecipeStatusFilter.ACTIVE,
  val plannedCount: Int = 0,
  val inProgressCount: Int = 0,
  val completedCount: Int = 0,
  val activeRecipeCount: Int = 0,
  val hasAnyBatches: Boolean = false,
  val hasAnyRecipes: Boolean = false,
  val batches: List<ProductionBatchListItem> = emptyList(),
  val recipes: List<RecipeListItem> = emptyList(),
)

private data class ProductionFilterState(
  val activeTab: ProductionHubTab = ProductionHubTab.BATCHES,
  val searchQuery: String = "",
  val batchStatusFilter: BatchStatusFilter = BatchStatusFilter.ALL,
  val batchMethodFilter: BatchMethodFilter = BatchMethodFilter.ALL,
  val recipeStatusFilter: RecipeStatusFilter = RecipeStatusFilter.ACTIVE,
)

class ProductionViewModel(
  productionRepository: ProductionRepository,
  recipeRepository: RecipeRepository,
  productRepository: ProductRepository,
  inventoryRepository: InventoryRepository,
) : ViewModel() {

  private val filterState = MutableStateFlow(ProductionFilterState())

  private val rawDataFlow =
    combine(
      productionRepository.observeAllBatches(),
      recipeRepository.observeAllRecipes(),
      productRepository.observeAllProducts(),
      inventoryRepository.observeRawMaterialListProjections(),
      inventoryRepository.observeAllWastageRecords(),
    ) { batches, recipes, products, rawMaterials, wastageRecords ->
      HubRawSnapshot(
        batches = batches,
        recipes = recipes,
        products = products,
        rawMaterials = rawMaterials,
        wastageByBatchId = wastageRecords.filter { it.productionBatchId != null }.groupBy { it.productionBatchId!! },
      )
    }

  val uiState: StateFlow<ProductionUiState> =
    combine(rawDataFlow, filterState) { snapshot, filters ->
        val productsByVariantId =
          buildMap {
            snapshot.products.forEach { productWithVariants ->
              productWithVariants.variants.forEach { variant ->
                put(variant.id, productWithVariants.product to variant)
              }
            }
          }
        val materialsById = snapshot.rawMaterials.associateBy { it.rawMaterialId }

        val allBatchItems =
          snapshot.batches.map { bw ->
            val batch = bw.batch
            val batchWastages = snapshot.wastageByBatchId[batch.id].orEmpty()
            ProductionBatchListItem(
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
              status = batch.status,
              materialCount = bw.materialUsages.size,
              hasRawWastage = batchWastages.any { it.targetType == WastageTargetType.RAW_MATERIAL },
              hasAnyWastage = batchWastages.isNotEmpty(),
              createdAt = batch.createdAt,
              startedAt = batch.startedAt,
              completedAt = batch.completedAt,
              notes = batch.notes,
            )
          }

        val allRecipeItems =
          snapshot.recipes.map { r ->
            val pair = productsByVariantId[r.recipe.productVariantId]
            val currentVersion =
              r.versions.firstOrNull { it.version.isCurrent }
                ?: r.versions.maxByOrNull { it.version.versionNumber }
            val estBatchCostSen =
              currentVersion?.items?.sumOf { item ->
                val mat = materialsById[item.rawMaterialId]
                if (mat != null) {
                  CostAllocator.allocateLineCostSen(
                    quantityUsedBase = item.quantityRequiredBase,
                    costBasisSen = mat.referenceCostSen,
                    costBasisQtyBase = mat.referenceQtyBase,
                  )
                } else {
                  0L
                }
              } ?: 0L
            val yieldUnits = currentVersion?.version?.yieldUnits ?: 1
            RecipeListItem(
              recipeId = r.recipe.id,
              name = r.recipe.name,
              description = r.recipe.description,
              productVariantId = r.recipe.productVariantId,
              productName = pair?.first?.name ?: "Unknown Product",
              variantName = pair?.second?.variantName ?: "Variant #${r.recipe.productVariantId}",
              isProductActive = pair?.first?.isActive ?: false,
              isVariantActive = pair?.second?.isActive ?: false,
              isActive = r.recipe.isActive,
              currentVersionId = currentVersion?.version?.id,
              currentVersionNumber = currentVersion?.version?.versionNumber ?: 1,
              versionCount = r.versions.size,
              yieldUnits = yieldUnits,
              ingredientCount = currentVersion?.items?.size ?: 0,
              estimatedBatchCostSen = estBatchCostSen,
              estimatedUnitCostSen =
                if (yieldUnits > 0) CostAllocator.allocateUnitCostSen(estBatchCostSen, yieldUnits)
                else 0L,
              updatedAt = r.recipe.updatedAt,
            )
          }

        val query = filters.searchQuery.trim().lowercase()

        val filteredBatches =
          allBatchItems.filter { item ->
            val matchesStatus =
              when (filters.batchStatusFilter) {
                BatchStatusFilter.ALL -> true
                BatchStatusFilter.PLANNED -> item.status == ProductionBatchStatus.PLANNED
                BatchStatusFilter.IN_PROGRESS -> item.status == ProductionBatchStatus.IN_PROGRESS
                BatchStatusFilter.COMPLETED -> item.status == ProductionBatchStatus.COMPLETED
                BatchStatusFilter.CANCELLED -> item.status == ProductionBatchStatus.CANCELLED
              }
            val matchesMethod =
              when (filters.batchMethodFilter) {
                BatchMethodFilter.ALL -> true
                BatchMethodFilter.READY_STOCK -> item.productionMethod == ProductionMethod.READY_STOCK
                BatchMethodFilter.MADE_TO_ORDER -> item.productionMethod == ProductionMethod.MADE_TO_ORDER
              }
            val matchesQuery =
              query.isEmpty() ||
                item.batchCode.lowercase().contains(query) ||
                item.productName.lowercase().contains(query) ||
                item.variantName.lowercase().contains(query) ||
                (item.recipeName?.lowercase()?.contains(query) == true)
            matchesStatus && matchesMethod && matchesQuery
          }

        val filteredRecipes =
          allRecipeItems.filter { item ->
            val matchesStatus =
              when (filters.recipeStatusFilter) {
                RecipeStatusFilter.ACTIVE -> item.isActive
                RecipeStatusFilter.ARCHIVED -> !item.isActive
                RecipeStatusFilter.ALL -> true
              }
            val matchesQuery =
              query.isEmpty() ||
                item.name.lowercase().contains(query) ||
                item.productName.lowercase().contains(query) ||
                item.variantName.lowercase().contains(query) ||
                (item.description?.lowercase()?.contains(query) == true)
            matchesStatus && matchesQuery
          }

        ProductionUiState(
          isLoading = false,
          activeTab = filters.activeTab,
          searchQuery = filters.searchQuery,
          batchStatusFilter = filters.batchStatusFilter,
          batchMethodFilter = filters.batchMethodFilter,
          recipeStatusFilter = filters.recipeStatusFilter,
          plannedCount = allBatchItems.count { it.status == ProductionBatchStatus.PLANNED },
          inProgressCount = allBatchItems.count { it.status == ProductionBatchStatus.IN_PROGRESS },
          completedCount = allBatchItems.count { it.status == ProductionBatchStatus.COMPLETED },
          activeRecipeCount = allRecipeItems.count { it.isActive },
          hasAnyBatches = allBatchItems.isNotEmpty(),
          hasAnyRecipes = allRecipeItems.isNotEmpty(),
          batches = filteredBatches,
          recipes = filteredRecipes,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProductionUiState(),
      )

  fun selectTab(tab: ProductionHubTab) {
    filterState.value = filterState.value.copy(activeTab = tab)
  }

  fun updateSearchQuery(query: String) {
    filterState.value = filterState.value.copy(searchQuery = query)
  }

  fun selectBatchStatusFilter(filter: BatchStatusFilter) {
    filterState.value = filterState.value.copy(batchStatusFilter = filter)
  }

  fun selectBatchMethodFilter(filter: BatchMethodFilter) {
    filterState.value = filterState.value.copy(batchMethodFilter = filter)
  }

  fun selectRecipeStatusFilter(filter: RecipeStatusFilter) {
    filterState.value = filterState.value.copy(recipeStatusFilter = filter)
  }

  fun resetFilters() {
    filterState.value =
      filterState.value.copy(
        searchQuery = "",
        batchStatusFilter = BatchStatusFilter.ALL,
        batchMethodFilter = BatchMethodFilter.ALL,
        recipeStatusFilter = RecipeStatusFilter.ACTIVE,
      )
  }
}

private data class HubRawSnapshot(
  val batches: List<ProductionBatchWithUsage>,
  val recipes: List<RecipeWithVersions>,
  val products: List<ProductWithVariantsAndImages>,
  val rawMaterials: List<RawMaterialListProjection>,
  val wastageByBatchId: Map<Long, List<com.example.data.local.entity.WastageRecordEntity>>,
)
