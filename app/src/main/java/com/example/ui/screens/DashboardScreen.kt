package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.OrderStatus
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.UnitConverter
import com.example.ui.components.BadgeTone
import com.example.ui.components.BakeryHeroBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.SurfaceInfoRow
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.DashboardUiState
import com.example.ui.viewmodel.DashboardViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
  viewModel: DashboardViewModel,
  onNavigateToOrders: () -> Unit,
  onNavigateToInventory: () -> Unit,
  onNavigateToProduction: () -> Unit,
  onNavigateToReports: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val todayLabel = remember {
    SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()).format(Date())
  }
  val deliveryFormatter = remember {
    SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
  }

  when (val state = uiState) {
    DashboardUiState.Loading -> {
      Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(modifier = Modifier.testTag("dashboard_loading"))
      }
    }

    is DashboardUiState.Ready -> {
      BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp
        val extended = KekBatikThemeTokens.extended

        LazyColumn(
          modifier =
            Modifier.fillMaxSize()
              .widthIn(max = 1040.dp)
              .align(Alignment.TopCenter)
              .testTag("dashboard_scroll_list"),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          item {
            BakeryHeroBanner(
              title = "Kek Batik Manager",
              subtitle = "Live offline kitchen, stock & order overview in RM",
              dateLabel = todayLabel,
            )
          }

          item {
            SectionHeader(
              title = "Today's Operations",
              actionLabel = "Reports",
              actionTestTag = "dashboard_reports_action",
              onActionClick = onNavigateToReports,
            )
          }

          if (isWide) {
            item {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                KpiMetricCard(
                  title = "Total Orders",
                  value = state.totalOrders.toString(),
                  subtitle = "Confirmed & active orders",
                  icon = Icons.Filled.ReceiptLong,
                  testTag = "kpi_total_orders",
                  tone = BadgeTone.NEUTRAL,
                  onClick = onNavigateToOrders,
                  modifier = Modifier.weight(1f),
                )
                KpiMetricCard(
                  title = "Pending Orders",
                  value = state.pendingOrders.toString(),
                  subtitle = "Awaiting prep or delivery",
                  icon = Icons.Filled.PendingActions,
                  testTag = "kpi_pending_orders",
                  tone = if (state.pendingOrders > 0) BadgeTone.WARNING else BadgeTone.NEUTRAL,
                  onClick = onNavigateToOrders,
                  modifier = Modifier.weight(1f),
                )
                KpiMetricCard(
                  title = "Outstanding Payments",
                  value = state.outstandingPaymentsFormatted,
                  subtitle = "${state.unpaidOrderCount} unpaid/partial orders",
                  icon = Icons.Filled.AccountBalanceWallet,
                  testTag = "kpi_outstanding_payments",
                  tone = if (state.outstandingPaymentsSen > 0L) BadgeTone.GOLD else BadgeTone.SUCCESS,
                  onClick = onNavigateToReports,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          } else {
            item {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                KpiMetricCard(
                  title = "Total Orders",
                  value = state.totalOrders.toString(),
                  subtitle = "Active & delivered",
                  icon = Icons.Filled.ReceiptLong,
                  testTag = "kpi_total_orders",
                  tone = BadgeTone.NEUTRAL,
                  onClick = onNavigateToOrders,
                  modifier = Modifier.weight(1f),
                )
                KpiMetricCard(
                  title = "Pending Orders",
                  value = state.pendingOrders.toString(),
                  subtitle = "In queue or prep",
                  icon = Icons.Filled.PendingActions,
                  testTag = "kpi_pending_orders",
                  tone = if (state.pendingOrders > 0) BadgeTone.WARNING else BadgeTone.NEUTRAL,
                  onClick = onNavigateToOrders,
                  modifier = Modifier.weight(1f),
                )
              }
            }
            item {
              KpiMetricCard(
                title = "Outstanding Payments",
                value = state.outstandingPaymentsFormatted,
                subtitle = "${state.unpaidOrderCount} order(s) with balance due",
                icon = Icons.Filled.AccountBalanceWallet,
                testTag = "kpi_outstanding_payments",
                tone = if (state.outstandingPaymentsSen > 0L) BadgeTone.GOLD else BadgeTone.SUCCESS,
                onClick = onNavigateToReports,
              )
            }
          }

          item {
            val stockAndProdCards: @Composable (Modifier) -> Unit = { cardMod ->
              KpiMetricCard(
                title = "Finished Goods Stock",
                value = "${state.availableFinishedUnits} avail",
                subtitle =
                  "Physical: ${state.physicalFinishedUnits} • Reserved: ${state.reservedFinishedUnits}",
                icon = Icons.Filled.Inventory2,
                testTag = "kpi_finished_goods_stock",
                tone = if (state.availableFinishedUnits > 0) BadgeTone.SUCCESS else BadgeTone.NEUTRAL,
                onClick = onNavigateToInventory,
                modifier = cardMod,
              )
            }

            val prodCard: @Composable (Modifier) -> Unit = { cardMod ->
              KpiMetricCard(
                title = "Production Status",
                value = "${state.inProgressBatches} active",
                subtitle =
                  "Planned: ${state.plannedBatches} • Completed: ${state.completedBatches}",
                icon = Icons.Filled.BakeryDining,
                testTag = "kpi_production_status",
                tone = if (state.inProgressBatches > 0) BadgeTone.GOLD else BadgeTone.NEUTRAL,
                onClick = onNavigateToProduction,
                modifier = cardMod,
              )
            }

            if (isWide) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                stockAndProdCards(Modifier.weight(1f))
                prodCard(Modifier.weight(1f))
              }
            } else {
              Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                stockAndProdCards(Modifier)
                prodCard(Modifier)
              }
            }
          }

          item {
            SectionHeader(
              title = "Low Stock Alerts",
              actionLabel = "Inventory",
              actionTestTag = "dashboard_inventory_action",
              onActionClick = onNavigateToInventory,
            )
          }

          if (state.lowStockMaterials.isEmpty()) {
            item {
              EmptyStateCard(
                icon = Icons.Filled.CheckCircle,
                title = "No low stock alerts",
                message =
                  "Active raw materials at or below their reorder level will appear here automatically.",
                testTag = "empty_low_stock_alerts",
              )
            }
          } else {
            items(state.lowStockMaterials, key = { it.rawMaterialId }) { item ->
              Card(
                modifier = Modifier.fillMaxWidth().testTag("low_stock_card_${item.rawMaterialId}"),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, extended.cardBorder),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = item.name,
                      style = MaterialTheme.typography.titleSmall,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                      text =
                        "On hand: ${UnitConverter.formatBaseQuantity(item.onHandBase, item.displayUnit)} • Reorder at: ${UnitConverter.formatBaseQuantity(item.reorderThresholdBase, item.displayUnit)}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  StatusBadge(
                    label = if (item.onHandBase <= 0L) "Out" else "Low",
                    tone = if (item.onHandBase <= 0L) BadgeTone.DANGER else BadgeTone.WARNING,
                  )
                }
              }
            }
          }

          item {
            SectionHeader(
              title = "Upcoming Deliveries",
              actionLabel = "Orders",
              actionTestTag = "dashboard_orders_action",
              onActionClick = onNavigateToOrders,
            )
          }

          if (state.upcomingDeliveries.isEmpty()) {
            item {
              EmptyStateCard(
                icon = Icons.Filled.LocalShipping,
                title = "No upcoming deliveries",
                message =
                  "Scheduled customer deliveries will be listed here sorted by delivery date.",
                testTag = "empty_upcoming_deliveries",
              )
            }
          } else {
            items(state.upcomingDeliveries, key = { it.orderId }) { delivery ->
              Card(
                modifier = Modifier.fillMaxWidth().testTag("upcoming_delivery_card_${delivery.orderId}"),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, extended.cardBorder),
              ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "${delivery.orderNumber} • ${delivery.customerName}",
                      style = MaterialTheme.typography.titleSmall,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    StatusBadge(
                      label = delivery.status.name.replace('_', ' '),
                      tone =
                        when (delivery.status) {
                          OrderStatus.READY -> BadgeTone.SUCCESS
                          OrderStatus.IN_PRODUCTION -> BadgeTone.GOLD
                          else -> BadgeTone.WARNING
                        },
                    )
                  }
                  Spacer(modifier = Modifier.height(6.dp))
                  HorizontalDivider(color = extended.cardBorder.copy(alpha = 0.6f))
                  SurfaceInfoRow(
                    label = "Delivery",
                    value = deliveryFormatter.format(Date(delivery.deliveryDate)),
                  )
                  SurfaceInfoRow(
                    label = "Balance Due",
                    value = MoneyFormatter.formatSen(delivery.outstandingSen),
                    valueColor =
                      if (delivery.outstandingSen > 0L) extended.warning else extended.success,
                  )
                }
              }
            }
          }

          if (state.lowStockMaterials.isNotEmpty()) {
            item {
              Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                androidx.compose.material3.Icon(
                  imageVector = Icons.Filled.WarningAmber,
                  contentDescription = null,
                  tint = extended.warning,
                )
                Text(
                  text = " Stock figures are calculated strictly from normalized movement ledgers.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}
