package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.model.RawMaterialStockSummary
import com.example.data.local.model.VariantStockSummary
import com.example.data.repository.InventoryRepository
import com.example.domain.util.MoneyFormatter
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class InventoryUiState(
  val rawMaterials: List<RawMaterialStockSummary> = emptyList(),
  val finishedGoods: List<VariantStockSummary> = emptyList(),
  val activeSupplierCount: Int = 0,
  val totalWastageLossFormatted: String = "RM 0.00",
)

class InventoryViewModel(inventoryRepository: InventoryRepository) : ViewModel() {
  val uiState: StateFlow<InventoryUiState> =
    combine(
        inventoryRepository.observeRawMaterialStockSummaries(),
        inventoryRepository.observeVariantStockSummaries(),
        inventoryRepository.observeActiveSupplierCount(),
        inventoryRepository.observeTotalWastageLossSen(),
      ) { raw, finished, supplierCount, wastageSen ->
        InventoryUiState(
          rawMaterials = raw,
          finishedGoods = finished,
          activeSupplierCount = supplierCount,
          totalWastageLossFormatted = MoneyFormatter.formatSen(wastageSen),
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InventoryUiState(),
      )
}
