package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.ProductListItemUi
import com.example.ui.viewmodel.ProductStatusFilter
import com.example.ui.viewmodel.ProductsViewModel

@Composable
fun ProductsScreen(
  viewModel: ProductsViewModel,
  onProductClick: (Long) -> Unit,
  onCreateProductClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = KekBatikThemeTokens.extended

  Box(modifier = modifier.fillMaxSize()) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).testTag("products_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Card(
            modifier = Modifier.fillMaxWidth().testTag("products_summary_card"),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, extended.cardBorder),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 12.dp),
              horizontalArrangement = Arrangement.SpaceEvenly,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CatalogueMetricColumn(
                label = stringResource(R.string.products_metric_active),
                value = state.activeProductCount.toString(),
                modifier = Modifier.weight(1f).testTag("products_active_count"),
              )
              CatalogueMetricColumn(
                label = stringResource(R.string.products_metric_variants),
                value = state.activeVariantCount.toString(),
                modifier = Modifier.weight(1f).testTag("products_variant_count"),
              )
              CatalogueMetricColumn(
                label = stringResource(R.string.products_metric_archived),
                value = state.archivedProductCount.toString(),
                modifier = Modifier.weight(1f).testTag("products_archived_count"),
              )
            }
          }
        }

        item {
          OutlinedTextField(
            value = state.searchQuery,
            onValueChange = viewModel::onSearchQueryChange,
            modifier = Modifier.fillMaxWidth().testTag("products_search_input"),
            placeholder = { Text(stringResource(R.string.products_search_placeholder)) },
            leadingIcon = {
              Icon(imageVector = Icons.Filled.Search, contentDescription = null)
            },
            trailingIcon = {
              if (state.searchQuery.isNotEmpty()) {
                IconButton(
                  onClick = { viewModel.onSearchQueryChange("") },
                  modifier = Modifier.testTag("products_search_clear_button"),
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

        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            FilterChip(
              selected = state.statusFilter == ProductStatusFilter.ACTIVE,
              onClick = { viewModel.onStatusFilterSelected(ProductStatusFilter.ACTIVE) },
              label = { Text(stringResource(R.string.status_active)) },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("filter_chip_active"),
            )
            FilterChip(
              selected = state.statusFilter == ProductStatusFilter.ARCHIVED,
              onClick = { viewModel.onStatusFilterSelected(ProductStatusFilter.ARCHIVED) },
              label = { Text(stringResource(R.string.status_archived)) },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("filter_chip_archived"),
            )
            FilterChip(
              selected = state.statusFilter == ProductStatusFilter.ALL,
              onClick = { viewModel.onStatusFilterSelected(ProductStatusFilter.ALL) },
              label = { Text(stringResource(R.string.filter_all)) },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("filter_chip_all"),
            )
          }
        }

        if (state.totalProductCount == 0) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              EmptyStateCard(
                icon = Icons.Filled.Cake,
                title = stringResource(R.string.products_empty_title),
                message = stringResource(R.string.products_empty_message),
                testTag = "products_empty_state",
              )
              Button(
                onClick = onCreateProductClick,
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("products_empty_create_button"),
              ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.products_action_add_first))
              }
            }
          }
        } else if (state.items.isEmpty()) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              EmptyStateCard(
                icon = Icons.Filled.Search,
                title = stringResource(R.string.products_filtered_empty_title),
                message = stringResource(R.string.products_filtered_empty_message),
                testTag = "products_filtered_empty_state",
              )
              OutlinedButton(
                onClick = viewModel::resetFilters,
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("products_reset_filters_button"),
              ) {
                Text(stringResource(R.string.action_reset_filters))
              }
            }
          }
        } else {
          items(items = state.items, key = { it.productId }) { item ->
            ProductCatalogueCard(
              item = item,
              onClick = { onProductClick(item.productId) },
            )
          }
        }
      }
    }

    ExtendedFloatingActionButton(
      onClick = onCreateProductClick,
      icon = { Icon(imageVector = Icons.Filled.Add, contentDescription = null) },
      text = { Text(stringResource(R.string.products_action_new)) },
      containerColor = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .padding(16.dp)
          .minimumInteractiveComponentSize()
          .testTag("add_product_fab"),
    )
  }
}

@Composable
private fun CatalogueMetricColumn(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.padding(horizontal = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = value,
      style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun ProductCatalogueCard(
  item: ProductListItemUi,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = KekBatikThemeTokens.extended
  val containerColor =
    if (item.isActive) MaterialTheme.colorScheme.surface
    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)

  Card(
    onClick = onClick,
    modifier =
      modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("product_card_${item.productId}"),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = containerColor),
    border = BorderStroke(1.dp, extended.cardBorder),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ProductThumbnail(
        imageFile = item.thumbnailFile,
        isMissingFile = item.isImageFileMissing,
        productName = item.name,
      )
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = item.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Spacer(modifier = Modifier.width(8.dp))
          StatusBadge(
            label =
              stringResource(
                if (item.isActive) R.string.status_active else R.string.status_archived
              ),
            tone = if (item.isActive) BadgeTone.SUCCESS else BadgeTone.NEUTRAL,
          )
        }

        if (!item.category.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(4.dp))
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = MaterialTheme.shapes.extraSmall,
          ) {
            Text(
              text = item.category,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (!item.description.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = item.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text =
              stringResource(
                R.string.products_variant_count_summary,
                item.activeVariantCount,
                item.totalVariantCount,
              ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = item.priceSummary,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}
