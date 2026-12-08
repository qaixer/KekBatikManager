package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.DashboardRepository
import com.example.data.repository.InventoryRepository
import com.example.domain.util.MoneyFormatter
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ReportsUiState(
  val confirmedOrderValueFormatted: String = "RM 0.00",
  val deliveredRevenueFormatted: String = "RM 0.00",
  val netCashReceivedFormatted: String = "RM 0.00",
  val outstandingReceivablesFormatted: String = "RM 0.00",
  val totalRefundsFormatted: String = "RM 0.00",
  val totalWastageLossFormatted: String = "RM 0.00",
)

class ReportsViewModel(
  dashboardRepository: DashboardRepository,
  inventoryRepository: InventoryRepository,
) : ViewModel() {
  val uiState: StateFlow<ReportsUiState> =
    combine(
        dashboardRepository.observeDashboardMetrics(0L),
        inventoryRepository.observeTotalWastageLossSen(),
      ) { metrics, wastageSen ->
        ReportsUiState(
          confirmedOrderValueFormatted = MoneyFormatter.formatSen(metrics.confirmedOrderValueSen),
          deliveredRevenueFormatted = MoneyFormatter.formatSen(metrics.deliveredRevenueSen),
          netCashReceivedFormatted = MoneyFormatter.formatSen(metrics.netCashReceivedSen),
          outstandingReceivablesFormatted =
            MoneyFormatter.formatSen(metrics.outstandingPayments.totalOutstandingSen),
          totalRefundsFormatted = MoneyFormatter.formatSen(metrics.totalRefundsSen),
          totalWastageLossFormatted = MoneyFormatter.formatSen(wastageSen),
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReportsUiState(),
      )
}
