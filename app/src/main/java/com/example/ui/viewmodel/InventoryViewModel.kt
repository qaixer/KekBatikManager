package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.model.RawMaterialListProjection
import com.example.data.local.model.VariantStockSummary
import com.example.data.repository.InventoryRepository
import com.example.domain.model.UnitDimension
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.UnitConverter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

enum class RawMaterialStatusFilter {
  ACTIVE,
  ARCHIVED,
  ALL,
}

enum class RawMaterialSortOption {
  NAME_ASC,
  LOW_STOCK_FIRST,
  ON_HAND_ASC,
  ON_HAND_DESC,
  RECENTLY_UPDATED,
}

enum class RawMaterialStockStatus {
  HEALTHY,
  LOW_STOCK,
  OUT_OF_STOCK,
  ARCHIVED,
}

data class RawMaterialListItemUi(
  val projection: RawMaterialListProjection,
  val onHandFormatted: String,
  val thresholdFormatted: String,
  val referenceUnitCostFormatted: String?,
  val stockStatus: RawMaterialStockStatus,
)

data class InventoryUiState(
  val isLoading: Boolean = true,
  val rawMaterials: List<RawMaterialListItemUi> = emptyList(),
  val totalRawMaterialCount: Int = 0,
  val activeRawMaterialCount: Int = 0,
  val lowStockCount: Int = 0,
  val outOfStockCount: Int = 0,
  val archivedRawMaterialCount: Int = 0,
  val searchQuery: String = "",
  val statusFilter: RawMaterialStatusFilter = RawMaterialStatusFilter.ACTIVE,
  val lowStockOnly: Boolean = false,
  val dimensionFilter: UnitDimension? = null,
  val sortOption: RawMaterialSortOption = RawMaterialSortOption.NAME_ASC,
  val finishedGoods: List<VariantStockSummary> = emptyList(),
  val finishedGoodsPhysicalTotal: Int = 0,
  val finishedGoodsReservedTotal: Int = 0,
  val finishedGoodsAvailableTotal: Int = 0,
  val wastageCount: Int = 0,
  val totalWastageLossFormatted: String = "RM 0.00",
)

private data class InventoryFilterCriteria(
  val searchQuery: String = "",
  val statusFilter: RawMaterialStatusFilter = RawMaterialStatusFilter.ACTIVE,
  val lowStockOnly: Boolean = false,
  val dimensionFilter: UnitDimension? = null,
  val sortOption: RawMaterialSortOption = RawMaterialSortOption.NAME_ASC,
)

class InventoryViewModel(inventoryRepository: InventoryRepository) : ViewModel() {
  private val filterCriteria = MutableStateFlow(InventoryFilterCriteria())

  val uiState: StateFlow<InventoryUiState> =
    combine(
        inventoryRepository.observeRawMaterialListProjections(),
        inventoryRepository.observeVariantStockSummaries(),
        inventoryRepository.observeWastageCount(),
        inventoryRepository.observeTotalWastageLossSen(),
        filterCriteria,
      ) { allMaterials, finishedGoods, wastageCount, wastageSen, criteria ->
        val activeMaterials = allMaterials.filter { it.isActive }
        val archivedCount = allMaterials.size - activeMaterials.size
        val outOfStockCount = activeMaterials.count { it.isOutOfStock }
        val lowStockCount = activeMaterials.count { it.isLowStock }

        val statusFiltered =
          when (criteria.statusFilter) {
            RawMaterialStatusFilter.ACTIVE -> allMaterials.filter { it.isActive }
            RawMaterialStatusFilter.ARCHIVED -> allMaterials.filter { !it.isActive }
            RawMaterialStatusFilter.ALL -> allMaterials
          }

        val lowStockFiltered =
          if (criteria.lowStockOnly) statusFiltered.filter { it.isLowStock }
          else statusFiltered

        val dimensionFiltered =
          if (criteria.dimensionFilter != null) {
            lowStockFiltered.filter { it.dimension == criteria.dimensionFilter }
          } else {
            lowStockFiltered
          }

        val searched = filterByQuery(dimensionFiltered, criteria.searchQuery)
        val sorted = sortMaterials(searched, criteria.sortOption)

        val physicalTotal = finishedGoods.sumOf { it.physicalUnits }
        val reservedTotal = finishedGoods.sumOf { it.reservedUnits }
        val availableTotal = finishedGoods.sumOf { it.availableUnits }

        InventoryUiState(
          isLoading = false,
          rawMaterials = sorted.map { toListItemUi(it) },
          totalRawMaterialCount = allMaterials.size,
          activeRawMaterialCount = activeMaterials.size,
          lowStockCount = lowStockCount,
          outOfStockCount = outOfStockCount,
          archivedRawMaterialCount = archivedCount,
          searchQuery = criteria.searchQuery,
          statusFilter = criteria.statusFilter,
          lowStockOnly = criteria.lowStockOnly,
          dimensionFilter = criteria.dimensionFilter,
          sortOption = criteria.sortOption,
          finishedGoods = finishedGoods,
          finishedGoodsPhysicalTotal = physicalTotal,
          finishedGoodsReservedTotal = reservedTotal,
          finishedGoodsAvailableTotal = availableTotal,
          wastageCount = wastageCount,
          totalWastageLossFormatted = MoneyFormatter.formatSen(wastageSen),
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InventoryUiState(),
      )

  fun onSearchQueryChange(query: String) {
    filterCriteria.value = filterCriteria.value.copy(searchQuery = query)
  }

  fun onStatusFilterChange(filter: RawMaterialStatusFilter) {
    filterCriteria.value = filterCriteria.value.copy(statusFilter = filter)
  }

  fun onLowStockOnlyToggle() {
    filterCriteria.value =
      filterCriteria.value.copy(lowStockOnly = !filterCriteria.value.lowStockOnly)
  }

  fun onDimensionFilterChange(dimension: UnitDimension?) {
    filterCriteria.value = filterCriteria.value.copy(dimensionFilter = dimension)
  }

  fun onSortOptionChange(sortOption: RawMaterialSortOption) {
    filterCriteria.value = filterCriteria.value.copy(sortOption = sortOption)
  }

  fun resetFilters() {
    filterCriteria.value = InventoryFilterCriteria()
  }

  companion object {
    fun resolveStockStatus(projection: RawMaterialListProjection): RawMaterialStockStatus {
      return when {
        !projection.isActive -> RawMaterialStockStatus.ARCHIVED
        projection.onHandBase <= 0L -> RawMaterialStockStatus.OUT_OF_STOCK
        projection.onHandBase <= projection.reorderThresholdBase -> RawMaterialStockStatus.LOW_STOCK
        else -> RawMaterialStockStatus.HEALTHY
      }
    }

    fun formatReferenceCost(projection: RawMaterialListProjection): String? {
      if (projection.referenceCostSen <= 0L || projection.referenceQtyBase <= 0L) return null
      val perDisplayUnit =
        BigDecimal.valueOf(projection.referenceCostSen)
          .multiply(BigDecimal.valueOf(projection.displayUnit.factorToBase))
          .divide(BigDecimal.valueOf(projection.referenceQtyBase), 0, RoundingMode.HALF_UP)
          .toLong()
      return "${MoneyFormatter.formatSen(perDisplayUnit)} / ${projection.displayUnit.symbol}"
    }

    private fun toListItemUi(projection: RawMaterialListProjection): RawMaterialListItemUi {
      return RawMaterialListItemUi(
        projection = projection,
        onHandFormatted =
          UnitConverter.formatBaseQuantity(projection.onHandBase, projection.displayUnit),
        thresholdFormatted =
          UnitConverter.formatBaseQuantity(
            projection.reorderThresholdBase,
            projection.displayUnit,
          ),
        referenceUnitCostFormatted = formatReferenceCost(projection),
        stockStatus = resolveStockStatus(projection),
      )
    }

    private fun filterByQuery(
      materials: List<RawMaterialListProjection>,
      rawQuery: String,
    ): List<RawMaterialListProjection> {
      val trimmed = rawQuery.trim()
      if (trimmed.isEmpty()) return materials
      val q = trimmed.lowercase(Locale.ROOT)
      return materials.filter { item ->
        item.name.lowercase(Locale.ROOT).contains(q) ||
          item.category?.lowercase(Locale.ROOT)?.contains(q) == true ||
          item.defaultSupplierName?.lowercase(Locale.ROOT)?.contains(q) == true
      }
    }

    private fun sortMaterials(
      materials: List<RawMaterialListProjection>,
      sortOption: RawMaterialSortOption,
    ): List<RawMaterialListProjection> {
      return when (sortOption) {
        RawMaterialSortOption.NAME_ASC ->
          materials.sortedWith(
            compareBy<RawMaterialListProjection> { it.name.lowercase(Locale.ROOT) }
              .thenBy { it.rawMaterialId }
          )
        RawMaterialSortOption.LOW_STOCK_FIRST ->
          materials.sortedWith(
            compareBy<RawMaterialListProjection> {
                when (resolveStockStatus(it)) {
                  RawMaterialStockStatus.OUT_OF_STOCK -> 0
                  RawMaterialStockStatus.LOW_STOCK -> 1
                  RawMaterialStockStatus.HEALTHY -> 2
                  RawMaterialStockStatus.ARCHIVED -> 3
                }
              }
              .thenBy { it.onHandBase - it.reorderThresholdBase }
              .thenBy { it.name.lowercase(Locale.ROOT) }
          )
        RawMaterialSortOption.ON_HAND_ASC ->
          materials.sortedWith(
            compareBy<RawMaterialListProjection> { it.onHandBase }
              .thenBy { it.name.lowercase(Locale.ROOT) }
          )
        RawMaterialSortOption.ON_HAND_DESC ->
          materials.sortedWith(
            compareByDescending<RawMaterialListProjection> { it.onHandBase }
              .thenBy { it.name.lowercase(Locale.ROOT) }
          )
        RawMaterialSortOption.RECENTLY_UPDATED ->
          materials.sortedWith(
            compareByDescending<RawMaterialListProjection> { it.updatedAt }
              .thenByDescending { it.rawMaterialId }
          )
      }
    }
  }
}
