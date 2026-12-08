package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.ui.viewmodel.ProductionViewModel
import com.example.ui.viewmodel.ReportsViewModel
import com.example.ui.viewmodel.SettingsViewModel

@Composable
fun ProductionScreen(viewModel: ProductionViewModel, modifier: Modifier = Modifier) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = KekBatikThemeTokens.extended

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).testTag("production_screen_list"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        ModuleFoundationBanner(
          moduleName = "Production & Recipes",
          phase1Status =
            "Atomic Room transaction engine ready for MADE_TO_ORDER and READY_STOCK batches with BigInteger sen costing.",
          upcomingRoadmap =
            "Phase 2 adds variant recipe version builders; Phase 3 adds batch scheduling, actual ingredient entry, and completion.",
          icon = Icons.Filled.BakeryDining,
          testTag = "production_foundation_banner",
        )
      }

      item {
        Card(
          modifier = Modifier.fillMaxWidth().testTag("production_live_counts_card"),
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, extended.cardBorder),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            SurfaceInfoRow(label = "Production Batches", value = state.batches.size.toString())
            SurfaceInfoRow(label = "Active Variant Recipes", value = state.activeRecipes.size.toString())
          }
        }
      }

      if (state.batches.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Filled.BakeryDining,
            title = "No production batches logged",
            message =
              "Completed batches will atomically deduct raw materials (PROD_OUT) and credit finished Kek Batik units (PROD_IN) once enabled.",
            testTag = "production_empty_state",
          )
        }
      }
    }
  }
}

@Composable
fun ReportsScreen(viewModel: ReportsViewModel, modifier: Modifier = Modifier) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = KekBatikThemeTokens.extended

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).testTag("reports_screen_list"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        ModuleFoundationBanner(
          moduleName = "Financial & Stock Reports",
          phase1Status =
            "Live SQLite RM aggregations active using Long integer sen and PaymentEntity net ledger queries.",
          upcomingRoadmap =
            "Phase 3 adds date-range filters, batch COGS/gross margin breakdowns, and product profitability charts.",
          icon = Icons.Filled.Assessment,
          testTag = "reports_foundation_banner",
        )
      }

      item {
        Card(
          modifier = Modifier.fillMaxWidth().testTag("reports_live_summary_card"),
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, extended.cardBorder),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            SurfaceInfoRow(
              label = "Confirmed Order Value",
              value = state.confirmedOrderValueFormatted,
            )
            SurfaceInfoRow(
              label = "Delivered Revenue",
              value = state.deliveredRevenueFormatted,
            )
            SurfaceInfoRow(
              label = "Net Cash Received",
              value = state.netCashReceivedFormatted,
              valueColor = extended.success,
            )
            SurfaceInfoRow(
              label = "Outstanding Receivables",
              value = state.outstandingReceivablesFormatted,
              valueColor = extended.warning,
            )
            SurfaceInfoRow(
              label = "Refunds Issued",
              value = state.totalRefundsFormatted,
            )
            SurfaceInfoRow(
              label = "Wastage Loss",
              value = state.totalWastageLossFormatted,
              valueColor = extended.danger,
            )
          }
        }
      }
    }
  }
}

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, modifier: Modifier = Modifier) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = KekBatikThemeTokens.extended

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).testTag("settings_screen_list"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        ModuleFoundationBanner(
          moduleName = "Settings & Data Safety",
          phase1Status =
            "Offline-first Room database (v${state.schemaVersion}), Zip-Slip-safe backup contract, and local image storage active.",
          upcomingRoadmap =
            "Phase 3 exposes full Storage Access Framework (.kbbackup) ZIP export and rollback-safe restore buttons here.",
          icon = Icons.Filled.Settings,
          testTag = "settings_foundation_banner",
        )
      }

      item {
        Card(
          modifier = Modifier.fillMaxWidth().testTag("settings_diagnostics_card"),
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, extended.cardBorder),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            SurfaceInfoRow(label = "Default Currency", value = "Malaysian Ringgit (RM)")
            SurfaceInfoRow(label = "Measurement System", value = "Metric (mg, µL, pcs/pack/tin)")
            SurfaceInfoRow(label = "Room Schema Version", value = "v${state.schemaVersion}")
            SurfaceInfoRow(label = "Offline Product Images", value = state.storedImageCount.toString())
            val integrityText =
              when (state.lastIntegrityCheckPassed) {
                null -> "Not run yet"
                true -> "Passed (OK)"
                false -> "Failed"
              }
            SurfaceInfoRow(
              label = "SQLite Integrity Check",
              value = integrityText,
              valueColor =
                when (state.lastIntegrityCheckPassed) {
                  true -> extended.success
                  false -> extended.danger
                  null -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
              onClick = { viewModel.runIntegrityCheck() },
              enabled = !state.isVerifyingIntegrity,
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("verify_integrity_button"),
            ) {
              Text(
                text =
                  if (state.isVerifyingIntegrity) "Verifying SQLite..."
                  else "Run Database Integrity Check",
              )
            }
          }
        }
      }
    }
  }
}
