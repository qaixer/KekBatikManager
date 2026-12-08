package com.example.data.repository

import com.example.data.local.dao.DashboardDao
import com.example.data.local.model.FinishedGoodsTotalsProjection
import com.example.data.local.model.LowStockMaterialProjection
import com.example.data.local.model.OutstandingPaymentsProjection
import com.example.data.local.model.ProductionStatusCounts
import com.example.data.local.model.UpcomingDeliveryProjection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class DashboardMetricsSnapshot(
  val totalOrders: Int = 0,
  val pendingOrders: Int = 0,
  val productionStatus: ProductionStatusCounts = ProductionStatusCounts(0, 0, 0),
  val finishedGoods: FinishedGoodsTotalsProjection = FinishedGoodsTotalsProjection(0, 0),
  val lowStockMaterials: List<LowStockMaterialProjection> = emptyList(),
  val upcomingDeliveries: List<UpcomingDeliveryProjection> = emptyList(),
  val outstandingPayments: OutstandingPaymentsProjection = OutstandingPaymentsProjection(0, 0L),
  val confirmedOrderValueSen: Long = 0L,
  val deliveredRevenueSen: Long = 0L,
  val netCashReceivedSen: Long = 0L,
  val totalRefundsSen: Long = 0L,
)

class DashboardRepository(private val dashboardDao: DashboardDao) {

  fun observeDashboardMetrics(deliveriesFromEpochMs: Long): Flow<DashboardMetricsSnapshot> {
    val coreCountsFlow =
      combine(
        dashboardDao.observeTotalOrdersCount(),
        dashboardDao.observePendingOrdersCount(),
        dashboardDao.observeProductionStatusCounts(),
        dashboardDao.observeFinishedGoodsTotals(),
      ) { totalOrders, pendingOrders, productionCounts, finishedGoods ->
        CoreCounts(totalOrders, pendingOrders, productionCounts, finishedGoods)
      }

    val alertsAndPaymentsFlow =
      combine(
        dashboardDao.observeLowStockMaterials(),
        dashboardDao.observeUpcomingDeliveries(deliveriesFromEpochMs),
        dashboardDao.observeOutstandingPayments(),
      ) { lowStock, deliveries, outstanding ->
        AlertsAndPayments(lowStock, deliveries, outstanding)
      }

    val financialsFlow =
      combine(
        dashboardDao.observeConfirmedOrderValueSen(),
        dashboardDao.observeDeliveredRevenueSen(),
        dashboardDao.observeNetCashReceivedSen(),
        dashboardDao.observeTotalRefundsSen(),
      ) { confirmedValue, deliveredRev, netCash, refunds ->
        FinancialSummary(confirmedValue, deliveredRev, netCash, refunds)
      }

    return combine(coreCountsFlow, alertsAndPaymentsFlow, financialsFlow) { core, alerts, fin ->
      DashboardMetricsSnapshot(
        totalOrders = core.totalOrders,
        pendingOrders = core.pendingOrders,
        productionStatus = core.productionCounts,
        finishedGoods = core.finishedGoods,
        lowStockMaterials = alerts.lowStock,
        upcomingDeliveries = alerts.deliveries,
        outstandingPayments = alerts.outstanding,
        confirmedOrderValueSen = fin.confirmedOrderValueSen,
        deliveredRevenueSen = fin.deliveredRevenueSen,
        netCashReceivedSen = fin.netCashReceivedSen,
        totalRefundsSen = fin.totalRefundsSen,
      )
    }
  }

  private data class CoreCounts(
    val totalOrders: Int,
    val pendingOrders: Int,
    val productionCounts: ProductionStatusCounts,
    val finishedGoods: FinishedGoodsTotalsProjection,
  )

  private data class AlertsAndPayments(
    val lowStock: List<LowStockMaterialProjection>,
    val deliveries: List<UpcomingDeliveryProjection>,
    val outstanding: OutstandingPaymentsProjection,
  )

  private data class FinancialSummary(
    val confirmedOrderValueSen: Long,
    val deliveredRevenueSen: Long,
    val netCashReceivedSen: Long,
    val totalRefundsSen: Long,
  )
}
