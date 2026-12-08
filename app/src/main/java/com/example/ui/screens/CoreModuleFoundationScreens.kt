package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ModuleFoundationBanner
import com.example.ui.components.SurfaceInfoRow
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.InventoryViewModel
import com.example.ui.viewmodel.OrdersViewModel

@Composable
fun OrdersScreen(viewModel: OrdersViewModel, modifier: Modifier = Modifier) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = KekBatikThemeTokens.extended

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).testTag("orders_screen_list"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        ModuleFoundationBanner(
          moduleName = "Orders & Customers",
          phase1Status =
            "Room ledger connected: orders, immutable order item snapshots, PaymentEntity ledger, and stock reservations are active.",
          upcomingRoadmap =
            "Phase 3 adds visual order creation, partial/full stock reservation controls, cancellations, and RM payment recording.",
          icon = Icons.Filled.ReceiptLong,
          testTag = "orders_foundation_banner",
        )
      }

      item {
        Card(
          modifier = Modifier.fillMaxWidth().testTag("orders_live_counts_card"),
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, extended.cardBorder),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            SurfaceInfoRow(label = "Recorded Orders", value = state.orders.size.toString())
            SurfaceInfoRow(
              label = "Active Customers",
              value = state.activeCustomersCount.toString(),
            )
            SurfaceInfoRow(
              label = "Active Stock Reservations",
              value = state.activeReservationsCount.toString(),
            )
          }
        }
      }

      if (state.orders.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Filled.ReceiptLong,
            title = "No customer orders yet",
            message =
              "The database contains zero orders on fresh install. Real orders created in later phases will appear here with payment balances.",
            testTag = "orders_empty_state",
          )
        }
      }
    }
  }
}

@Composable
fun InventoryScreen(viewModel: InventoryViewModel, modifier: Modifier = Modifier) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = KekBatikThemeTokens.extended

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).testTag("inventory_screen_list"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        ModuleFoundationBanner(
          moduleName = "Inventory & Ledgers",
          phase1Status =
            "Single-source-of-truth stock ledgers active: raw materials normalized to mg / µL / integer counts; finished goods derived from movements & reservations.",
          upcomingRoadmap =
            "Phase 2 adds supplier & ingredient CRUD plus purchase stock-in; Phase 3 completes wastage and reservation adjustments.",
          icon = Icons.Filled.Inventory2,
          testTag = "inventory_foundation_banner",
        )
      }

      item {
        Card(
          modifier = Modifier.fillMaxWidth().testTag("inventory_live_counts_card"),
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, extended.cardBorder),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            SurfaceInfoRow(
              label = "Tracked Raw Materials",
              value = state.rawMaterials.size.toString(),
            )
            SurfaceInfoRow(
              label = "Finished Variant SKUs",
              value = state.finishedGoods.size.toString(),
            )
            SurfaceInfoRow(
              label = "Active Suppliers",
              value = state.activeSupplierCount.toString(),
            )
            SurfaceInfoRow(
              label = "Recorded Wastage Loss",
              value = state.totalWastageLossFormatted,
            )
          }
        }
      }

      if (state.rawMaterials.isEmpty() && state.finishedGoods.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Filled.Inventory2,
            title = "Inventory ledgers are empty",
            message =
              "Physical and reserved stock totals are computed dynamically from movements and reservations with zero duplicate counters.",
            testTag = "inventory_empty_state",
          )
        }
      }
    }
  }
}
