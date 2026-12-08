package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.UnitDimension
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InventoryFinishedGoodsPreviewCard
import com.example.ui.components.InventoryWastagePreviewCard
import com.example.ui.components.RawMaterialMetricColumn
import com.example.ui.components.RawMaterialStockBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.dimensionDisplayLabel
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.InventoryViewModel
import com.example.ui.viewmodel.RawMaterialListItemUi
import com.example.ui.viewmodel.RawMaterialSortOption
import com.example.ui.viewmodel.RawMaterialStatusFilter
import com.example.ui.viewmodel.RawMaterialStockStatus

@Composable
fun InventoryScreen(
  viewModel: InventoryViewModel,
  onRawMaterialClick: (Long) -> Unit,
  onCreateRawMaterialClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = KekBatikThemeTokens.extended

  Box(modifier = modifier.fillMaxSize()) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).testTag("inventory_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Raw Materials Stock Summary Card
        item {
          Card(
            modifier = Modifier.fillMaxWidth().testTag("inventory_summary_card"),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, extended.cardBorder),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 12.dp),
              horizontalArrangement = Arrangement.SpaceEvenly,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RawMaterialMetricColumn(
                label = stringResource(R.string.inventory_metric_active),
                value = state.activeRawMaterialCount.toString(),
                modifier = Modifier.weight(1f).testTag("inventory_active_count"),
              )
              RawMaterialMetricColumn(
                label = stringResource(R.string.inventory_metric_low_stock),
                value = state.lowStockCount.toString(),
                valueColor =
                  if (state.lowStockCount > 0) extended.warning
                  else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).testTag("inventory_low_stock_count"),
              )
              RawMaterialMetricColumn(
                label = stringResource(R.string.inventory_metric_archived),
                value = state.archivedRawMaterialCount.toString(),
                modifier = Modifier.weight(1f).testTag("inventory_archived_count"),
              )
            }
          }
        }

        // Search Bar
        item {
          OutlinedTextField(
            value = state.searchQuery,
            onValueChange = viewModel::onSearchQueryChange,
            modifier = Modifier.fillMaxWidth().testTag("inventory_search_input"),
            placeholder = { Text(stringResource(R.string.inventory_search_placeholder)) },
            leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
              if (state.searchQuery.isNotEmpty()) {
                IconButton(
                  onClick = { viewModel.onSearchQueryChange("") },
                  modifier = Modifier.testTag("inventory_search_clear_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Clear,
                    contentDescription = stringResource(R.string.action_clear_search),
                  )
                }
              }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
          )
        }

        // Status, Low-Stock & Unit Dimension Filters + Sorting
        item {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              FilterChip(
                selected = state.statusFilter == RawMaterialStatusFilter.ACTIVE,
                onClick = { viewModel.onStatusFilterChange(RawMaterialStatusFilter.ACTIVE) },
                label = { Text(stringResource(R.string.status_active)) },
                modifier = Modifier.testTag("inventory_filter_active"),
              )
              FilterChip(
                selected = state.statusFilter == RawMaterialStatusFilter.ARCHIVED,
                onClick = { viewModel.onStatusFilterChange(RawMaterialStatusFilter.ARCHIVED) },
                label = { Text(stringResource(R.string.status_archived)) },
                modifier = Modifier.testTag("inventory_filter_archived"),
              )
              FilterChip(
                selected = state.statusFilter == RawMaterialStatusFilter.ALL,
                onClick = { viewModel.onStatusFilterChange(RawMaterialStatusFilter.ALL) },
                label = { Text(stringResource(R.string.filter_all)) },
                modifier = Modifier.testTag("inventory_filter_all"),
              )
              FilterChip(
                selected = state.lowStockOnly,
                onClick = viewModel::onLowStockOnlyToggle,
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                label = { Text(stringResource(R.string.inventory_filter_low_stock)) },
                modifier = Modifier.testTag("inventory_filter_low_stock"),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              FilterChip(
                selected = state.sortOption == RawMaterialSortOption.NAME_ASC,
                onClick = { viewModel.onSortOptionChange(RawMaterialSortOption.NAME_ASC) },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Filled.SortByAlpha,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                label = { Text(stringResource(R.string.inventory_sort_name)) },
                modifier = Modifier.testTag("inventory_sort_name"),
              )
              FilterChip(
                selected = state.sortOption == RawMaterialSortOption.LOW_STOCK_FIRST,
                onClick = { viewModel.onSortOptionChange(RawMaterialSortOption.LOW_STOCK_FIRST) },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                label = { Text(stringResource(R.string.inventory_sort_low_stock)) },
                modifier = Modifier.testTag("inventory_sort_low_stock"),
              )
              FilterChip(
                selected = state.sortOption == RawMaterialSortOption.ON_HAND_ASC,
                onClick = { viewModel.onSortOptionChange(RawMaterialSortOption.ON_HAND_ASC) },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.AutoMirrored.Filled.TrendingDown,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                label = { Text(stringResource(R.string.inventory_sort_on_hand_asc)) },
                modifier = Modifier.testTag("inventory_sort_on_hand_asc"),
              )
              FilterChip(
                selected = state.sortOption == RawMaterialSortOption.RECENTLY_UPDATED,
                onClick = { viewModel.onSortOptionChange(RawMaterialSortOption.RECENTLY_UPDATED) },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Filled.Update,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                label = { Text(stringResource(R.string.inventory_sort_recent)) },
                modifier = Modifier.testTag("inventory_sort_recent"),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              FilterChip(
                selected = state.dimensionFilter == null,
                onClick = { viewModel.onDimensionFilterChange(null) },
                label = { Text(stringResource(R.string.inventory_dimension_all)) },
                modifier = Modifier.testTag("inventory_dimension_all"),
              )
              UnitDimension.entries.forEach { dim ->
                FilterChip(
                  selected = state.dimensionFilter == dim,
                  onClick = {
                    viewModel.onDimensionFilterChange(
                      if (state.dimensionFilter == dim) null else dim
                    )
                  },
                  label = { Text(dimensionDisplayLabel(dim)) },
                  modifier = Modifier.testTag("inventory_dimension_${dim.name}"),
                )
              }
            }
          }
        }

        item {
          SectionHeader(
            title = stringResource(R.string.inventory_section_raw_materials),
            modifier = Modifier.padding(top = 4.dp),
          )
        }

        when {
          state.isLoading -> {
            item {
              Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                contentAlignment = Alignment.Center,
              ) {
                CircularProgressIndicator(modifier = Modifier.testTag("inventory_loading_indicator"))
              }
            }
          }

          state.totalRawMaterialCount == 0 -> {
            item {
              Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EmptyStateCard(
                  icon = Icons.Filled.Inventory2,
                  title = stringResource(R.string.inventory_empty_title),
                  message = stringResource(R.string.inventory_empty_message),
                  testTag = "inventory_empty_state",
                )
                Button(
                  onClick = onCreateRawMaterialClick,
                  modifier =
                    Modifier.fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .testTag("inventory_empty_create_button"),
                ) {
                  Icon(imageVector = Icons.Filled.Add, contentDescription = null)
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(stringResource(R.string.inventory_action_add_first))
                }
              }
            }
          }

          state.statusFilter == RawMaterialStatusFilter.ARCHIVED &&
            state.archivedRawMaterialCount == 0 &&
            state.searchQuery.isBlank() &&
            !state.lowStockOnly &&
            state.dimensionFilter == null -> {
            item {
              EmptyStateCard(
                icon = Icons.Filled.Inventory2,
                title = stringResource(R.string.inventory_archived_empty_title),
                message = stringResource(R.string.inventory_archived_empty_message),
                testTag = "inventory_archived_empty_state",
              )
            }
          }

          state.rawMaterials.isEmpty() -> {
            item {
              Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EmptyStateCard(
                  icon = Icons.Filled.Search,
                  title = stringResource(R.string.inventory_filtered_empty_title),
                  message = stringResource(R.string.inventory_filtered_empty_message),
                  testTag = "inventory_filtered_empty_state",
                )
                OutlinedButton(
                  onClick = viewModel::resetFilters,
                  modifier =
                    Modifier.fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .testTag("inventory_reset_filters_button"),
                ) {
                  Text(stringResource(R.string.action_reset_filters))
                }
              }
            }
          }

          else -> {
            items(
              items = state.rawMaterials,
              key = { it.projection.rawMaterialId },
            ) { item ->
              RawMaterialDirectoryCard(
                item = item,
                onClick = { onRawMaterialClick(item.projection.rawMaterialId) },
              )
            }
          }
        }

        // Separate Read-Only Previews for Future Modules
        item {
          Spacer(modifier = Modifier.height(6.dp))
          SectionHeader(title = stringResource(R.string.inventory_section_future_previews))
        }

        item {
          InventoryFinishedGoodsPreviewCard(
            finishedGoods = state.finishedGoods,
            physicalTotal = state.finishedGoodsPhysicalTotal,
            reservedTotal = state.finishedGoodsReservedTotal,
            availableTotal = state.finishedGoodsAvailableTotal,
          )
        }

        item {
          InventoryWastagePreviewCard(
            wastageCount = state.wastageCount,
            totalWastageLossFormatted = state.totalWastageLossFormatted,
          )
        }
      }
    }

    ExtendedFloatingActionButton(
      onClick = onCreateRawMaterialClick,
      icon = { Icon(imageVector = Icons.Filled.Add, contentDescription = null) },
      text = { Text(stringResource(R.string.inventory_action_add)) },
      containerColor = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .padding(16.dp)
          .minimumInteractiveComponentSize()
          .testTag("add_raw_material_fab"),
    )
  }
}

@Composable
private fun RawMaterialDirectoryCard(
  item: RawMaterialListItemUi,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = KekBatikThemeTokens.extended
  val projection = item.projection
  val containerColor =
    if (projection.isActive) MaterialTheme.colorScheme.surface
    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)

  val onHandColor =
    when (item.stockStatus) {
      RawMaterialStockStatus.OUT_OF_STOCK -> extended.danger
      RawMaterialStockStatus.LOW_STOCK -> extended.warning
      RawMaterialStockStatus.HEALTHY -> MaterialTheme.colorScheme.onSurface
      RawMaterialStockStatus.ARCHIVED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

  Card(
    onClick = onClick,
    modifier =
      modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .testTag("raw_material_card_${projection.rawMaterialId}"),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = containerColor),
    border = BorderStroke(1.dp, extended.cardBorder),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = projection.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (!projection.category.isNullOrBlank()) {
              Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                shape = MaterialTheme.shapes.extraSmall,
              ) {
                Text(
                  text = projection.category,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant,
              shape = MaterialTheme.shapes.extraSmall,
            ) {
              Text(
                text = projection.displayUnit.symbol,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
        }

        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = item.onHandFormatted,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            color = onHandColor,
            modifier = Modifier.testTag("raw_material_on_hand_${projection.rawMaterialId}"),
          )
          Spacer(modifier = Modifier.height(4.dp))
          RawMaterialStockBadge(
            status = item.stockStatus,
            modifier = Modifier.testTag("raw_material_badge_${projection.rawMaterialId}"),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.raw_material_min_level_inline, item.thresholdFormatted),
          style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!projection.defaultSupplierName.isNullOrBlank()) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Filled.LocalShipping,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = projection.defaultSupplierName,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      if (item.referenceUnitCostFormatted != null) {
        Text(
          text =
            stringResource(
              R.string.raw_material_ref_cost_inline,
              item.referenceUnitCostFormatted,
            ),
          style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
