package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.KekBatikThemeTokens

@Composable
fun MoreHubScreen(
  onNavigateToCustomers: () -> Unit,
  onNavigateToSuppliers: () -> Unit,
  onNavigateToProduction: () -> Unit,
  onNavigateToReports: () -> Unit,
  onNavigateToSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp).testTag("more_hub_list"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Text(
          text = "Bakery Operations Hub",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "Manage customers, suppliers, kitchen production, RM financial reports, and offline backup settings.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
      }

      item {
        MoreDestinationCard(
          title = "Customers",
          subtitle = "Manage customer directory, international phone numbers, and pre-filled WhatsApp chats",
          icon = Icons.Filled.People,
          testTag = "more_nav_customers",
          onClick = onNavigateToCustomers,
        )
      }

      item {
        MoreDestinationCard(
          title = "Suppliers",
          subtitle = "Manage ingredient & packaging suppliers, contact channels, and linked raw materials",
          icon = Icons.Filled.LocalShipping,
          testTag = "more_nav_suppliers",
          onClick = onNavigateToSuppliers,
        )
      }

      item {
        MoreDestinationCard(
          title = "Production",
          subtitle = "Track made-to-order and ready-stock baking batches & ingredient usage",
          icon = Icons.Filled.BakeryDining,
          testTag = "more_nav_production",
          onClick = onNavigateToProduction,
        )
      }

      item {
        MoreDestinationCard(
          title = "Reports",
          subtitle = "View revenue, cash received, outstanding receivables, refunds, and wastage",
          icon = Icons.Filled.Assessment,
          testTag = "more_nav_reports",
          onClick = onNavigateToReports,
        )
      }

      item {
        MoreDestinationCard(
          title = "Settings",
          subtitle = "Offline database diagnostics, schema version, and backup/restore readiness",
          icon = Icons.Filled.Settings,
          testTag = "more_nav_settings",
          onClick = onNavigateToSettings,
        )
      }
    }
  }
}

@Composable
private fun MoreDestinationCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  testTag: String,
  onClick: () -> Unit,
) {
  val extended = KekBatikThemeTokens.extended
  Card(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag(testTag),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, extended.cardBorder),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.size(24.dp),
        )
      }
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      Icon(
        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
        contentDescription = "Open $title",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
