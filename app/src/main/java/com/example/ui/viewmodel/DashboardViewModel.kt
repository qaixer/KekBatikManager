package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.model.LowStockMaterialProjection
import com.example.data.local.model.UpcomingDeliveryProjection
import com.example.data.repository.DashboardMetricsSnapshot
import com.example.data.repository.DashboardRepository
import com.example.domain.util.MoneyFormatter
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar

sealed interface DashboardUiState {
  data object Loading : DashboardUiState

  data class Ready(
    val totalOrders: Int,
    val pendingOrders: Int,
    val plannedBatches: Int,
    val inProgressBatches: Int,
    val completedBatches: Int,
    val physicalFinishedUnits: Int,
    val reservedFinishedUnits: Int,
    val availableFinishedUnits: Int,
    val lowStockMaterials: List<LowStockMaterialProjection>,
    val upcomingDeliveries: List<UpcomingDeliveryProjection>,
    val unpaidOrderCount: Int,
    val outstandingPaymentsFormatted: String,
    val outstandingPaymentsSen: Long,
    val netCashReceivedFormatted: String,
    val confirmedOrderValueFormatted: String,
  ) : DashboardUiState
}

class DashboardViewModel(
  dashboardRepository: DashboardRepository,
  startOfTodayEpochMs: Long = defaultStartOfTodayEpochMs(),
) : ViewModel() {

  val uiState: StateFlow<DashboardUiState> =
    dashboardRepository
      .observeDashboardMetrics(deliveriesFromEpochMs = startOfTodayEpochMs)
      .map { snapshot -> snapshot.toUiState() }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState.Loading,
      )

  private fun DashboardMetricsSnapshot.toUiState(): DashboardUiState.Ready {
    return DashboardUiState.Ready(
      totalOrders = totalOrders,
      pendingOrders = pendingOrders,
      plannedBatches = productionStatus.plannedCount,
      inProgressBatches = productionStatus.inProgressCount,
      completedBatches = productionStatus.completedCount,
      physicalFinishedUnits = finishedGoods.physicalUnits,
      reservedFinishedUnits = finishedGoods.reservedUnits,
      availableFinishedUnits = finishedGoods.availableUnits,
      lowStockMaterials = lowStockMaterials,
      upcomingDeliveries = upcomingDeliveries,
      unpaidOrderCount = outstandingPayments.unpaidOrderCount,
      outstandingPaymentsFormatted = MoneyFormatter.formatSen(outstandingPayments.totalOutstandingSen),
      outstandingPaymentsSen = outstandingPayments.totalOutstandingSen,
      netCashReceivedFormatted = MoneyFormatter.formatSen(netCashReceivedSen),
      confirmedOrderValueFormatted = MoneyFormatter.formatSen(confirmedOrderValueSen),
    )
  }

  companion object {
    fun defaultStartOfTodayEpochMs(): Long {
      val cal = Calendar.getInstance()
      cal.set(Calendar.HOUR_OF_DAY, 0)
      cal.set(Calendar.MINUTE, 0)
      cal.set(Calendar.SECOND, 0)
      cal.set(Calendar.MILLISECOND, 0)
      return cal.timeInMillis
    }
  }
}
