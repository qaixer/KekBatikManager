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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.ProductionBatchStatus
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProductionMethodBadge
import com.example.ui.components.ProductionStatusBadge
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatProductionDateTime
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.BatchMethodFilter
import com.example.ui.viewmodel.BatchStatusFilter
import com.example.ui.viewmodel.ProductionBatchListItem
import com.example.ui.viewmodel.ProductionHubTab
import com.example.ui.viewmodel.ProductionViewModel
import com.example.ui.viewmodel.RecipeListItem
import com.example.ui.viewmodel.RecipeStatusFilter

@Composable
fun ProductionScreen(
  viewModel: ProductionViewModel,
  onBatchClick: (Long) -> Unit,
  onCreateBatchClick: () -> Unit,
  onRecipeClick: (Long) -> Unit,
  onCreateRecipeClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).testTag("production_screen_list"),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Compact 4-Metric KPI Strip
      item(key = "kpi_strip") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          CompactProductionMetric(
            label = stringResource(R.string.production_metric_planned),
            value = state.plannedCount.toString(),
            tone = BadgeTone.NEUTRAL,
            modifier = Modifier.weight(1f).testTag("production_metric_planned"),
          )
          CompactProductionMetric(
            label = stringResource(R.string.production_metric_in_progress),
            value = state.inProgressCount.toString(),
            tone = BadgeTone.WARNING,
            modifier = Modifier.weight(1f).testTag("production_metric_in_progress"),
          )
          CompactProductionMetric(
            label = stringResource(R.string.production_metric_completed),
            value = state.completedCount.toString(),
            tone = BadgeTone.SUCCESS,
            modifier = Modifier.weight(1f).testTag("production_metric_completed"),
          )
          CompactProductionMetric(
            label = stringResource(R.string.production_metric_recipes),
            value = state.activeRecipeCount.toString(),
            tone = BadgeTone.GOLD,
            modifier = Modifier.weight(1f).testTag("production_metric_recipes"),
          )
        }
      }

      // Segmented Tab Switcher (Batches | Recipes)
      item(key = "hub_tabs") {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          SegmentedButton(
            selected = state.activeTab == ProductionHubTab.BATCHES,
            onClick = { viewModel.selectTab(ProductionHubTab.BATCHES) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            modifier = Modifier.testTag("production_tab_batches"),
          ) {
            Text(stringResource(R.string.production_tab_batches))
          }
          SegmentedButton(
            selected = state.activeTab == ProductionHubTab.RECIPES,
            onClick = { viewModel.selectTab(ProductionHubTab.RECIPES) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            modifier = Modifier.testTag("production_tab_recipes"),
          ) {
            Text(stringResource(R.string.production_tab_recipes))
          }
        }
      }

      // Search Bar
      item(key = "search_bar") {
        OutlinedTextField(
          value = state.searchQuery,
          onValueChange = viewModel::updateSearchQuery,
          placeholder = {
            Text(
              if (state.activeTab == ProductionHubTab.BATCHES) {
                stringResource(R.string.production_search_batches_placeholder)
              } else {
                stringResource(R.string.production_search_recipes_placeholder)
              }
            )
          },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          trailingIcon = {
            if (state.searchQuery.isNotEmpty()) {
              IconButton(
                onClick = { viewModel.updateSearchQuery("") },
                modifier = Modifier.testTag("production_clear_search"),
              ) {
                Icon(
                  Icons.Filled.Clear,
                  contentDescription = stringResource(R.string.action_clear_search),
                )
              }
            }
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("production_search_input"),
        )
      }

      // Contextual Filters
      if (state.activeTab == ProductionHubTab.BATCHES) {
        item(key = "batch_filters") {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              BatchStatusFilter.entries.forEach { statusFilter ->
                FilterChip(
                  selected = state.batchStatusFilter == statusFilter,
                  onClick = { viewModel.selectBatchStatusFilter(statusFilter) },
                  label = {
                    Text(
                      when (statusFilter) {
                        BatchStatusFilter.ALL -> stringResource(R.string.filter_all)
                        BatchStatusFilter.PLANNED -> stringResource(R.string.batch_status_planned)
                        BatchStatusFilter.IN_PROGRESS -> stringResource(R.string.batch_status_in_progress)
                        BatchStatusFilter.COMPLETED -> stringResource(R.string.batch_status_completed)
                        BatchStatusFilter.CANCELLED -> stringResource(R.string.batch_status_cancelled)
                      }
                    )
                  },
                  modifier = Modifier.testTag("batch_filter_status_${statusFilter.name.lowercase()}"),
                )
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              BatchMethodFilter.entries.forEach { methodFilter ->
                FilterChip(
                  selected = state.batchMethodFilter == methodFilter,
                  onClick = { viewModel.selectBatchMethodFilter(methodFilter) },
                  label = {
                    Text(
                      when (methodFilter) {
                        BatchMethodFilter.ALL -> "All Methods"
                        BatchMethodFilter.READY_STOCK -> stringResource(R.string.batch_method_ready_stock)
                        BatchMethodFilter.MADE_TO_ORDER -> stringResource(R.string.batch_method_made_to_order)
                      }
                    )
                  },
                  modifier = Modifier.testTag("batch_filter_method_${methodFilter.name.lowercase()}"),
                )
              }
            }
          }
        }

        if (state.batches.isEmpty()) {
          item(key = "batches_empty") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              EmptyStateCard(
                icon = Icons.Filled.BakeryDining,
                title =
                  if (state.hasAnyBatches) {
                    stringResource(R.string.production_batches_filtered_empty_title)
                  } else {
                    stringResource(R.string.production_batches_empty_title)
                  },
                message =
                  if (state.hasAnyBatches) {
                    stringResource(R.string.production_batches_filtered_empty_message)
                  } else {
                    stringResource(R.string.production_batches_empty_message)
                  },
                testTag = "production_batches_empty_state",
              )
              if (state.hasAnyBatches) {
                OutlinedButton(
                  onClick = viewModel::resetFilters,
                  modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                ) {
                  Text(stringResource(R.string.action_reset_filters))
                }
              }
            }
          }
        } else {
          items(state.batches, key = { "batch_${it.batchId}" }) { batch ->
            ProductionBatchCard(item = batch, onClick = { onBatchClick(batch.batchId) })
          }
        }
      } else {
        item(key = "recipe_filters") {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            RecipeStatusFilter.entries.forEach { filter ->
              FilterChip(
                selected = state.recipeStatusFilter == filter,
                onClick = { viewModel.selectRecipeStatusFilter(filter) },
                label = {
                  Text(
                    when (filter) {
                      RecipeStatusFilter.ACTIVE -> stringResource(R.string.status_active)
                      RecipeStatusFilter.ARCHIVED -> stringResource(R.string.status_archived)
                      RecipeStatusFilter.ALL -> stringResource(R.string.filter_all)
                    }
                  )
                },
                modifier = Modifier.testTag("recipe_filter_${filter.name.lowercase()}"),
              )
            }
          }
        }

        if (state.recipes.isEmpty()) {
          item(key = "recipes_empty") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              EmptyStateCard(
                icon = Icons.AutoMirrored.Filled.MenuBook,
                title =
                  if (state.hasAnyRecipes) {
                    stringResource(R.string.production_recipes_filtered_empty_title)
                  } else {
                    stringResource(R.string.production_recipes_empty_title)
                  },
                message =
                  if (state.hasAnyRecipes) {
                    stringResource(R.string.production_recipes_filtered_empty_message)
                  } else {
                    stringResource(R.string.production_recipes_empty_message)
                  },
                testTag = "production_recipes_empty_state",
              )
              if (state.hasAnyRecipes) {
                OutlinedButton(
                  onClick = viewModel::resetFilters,
                  modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
                ) {
                  Text(stringResource(R.string.action_reset_filters))
                }
              }
            }
          }
        } else {
          items(state.recipes, key = { "recipe_${it.recipeId}" }) { recipe ->
            RecipeSummaryCard(item = recipe, onClick = { onRecipeClick(recipe.recipeId) })
          }
        }
      }
    }

    // Contextual Extended FAB
    ExtendedFloatingActionButton(
      onClick = {
        if (state.activeTab == ProductionHubTab.BATCHES) onCreateBatchClick()
        else onCreateRecipeClick()
      },
      icon = { Icon(Icons.Filled.Add, contentDescription = null) },
      text = {
        Text(
          if (state.activeTab == ProductionHubTab.BATCHES) {
            stringResource(R.string.production_action_new_batch)
          } else {
            stringResource(R.string.production_action_new_recipe)
          }
        )
      },
      containerColor = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .padding(16.dp)
          .testTag(
            if (state.activeTab == ProductionHubTab.BATCHES) "production_fab_new_batch"
            else "production_fab_new_recipe"
          ),
    )
  }
}

@Composable
private fun CompactProductionMetric(
  label: String,
  value: String,
  tone: BadgeTone,
  modifier: Modifier = Modifier,
) {
  val extended = KekBatikThemeTokens.extended
  val accentColor =
    when (tone) {
      BadgeTone.SUCCESS -> extended.success
      BadgeTone.WARNING -> extended.warning
      BadgeTone.DANGER -> extended.danger
      BadgeTone.GOLD -> extended.goldAccent
      BadgeTone.NEUTRAL -> MaterialTheme.colorScheme.primary
    }
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, extended.cardBorder),
  ) {
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
        color = accentColor,
        maxLines = 1,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun ProductionBatchCard(
  item: ProductionBatchListItem,
  onClick: () -> Unit,
) {
  val extended = KekBatikThemeTokens.extended
  Card(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("batch_card_${item.batchId}"),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, extended.cardBorder),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = item.batchCode,
          style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
          color = MaterialTheme.colorScheme.onSurface,
        )
        ProductionStatusBadge(
          status = item.status,
          isTotalLossCancelled = item.isTotalLossCancelled,
        )
      }

      Text(
        text = "${item.productName} — ${item.variantName}",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ProductionMethodBadge(method = item.productionMethod)
        val recipeLabel =
          if (item.recipeName != null && item.recipeVersionNumber != null) {
            "${item.recipeName} v${item.recipeVersionNumber}"
          } else {
            "Manual Inputs (${item.materialCount})"
          }
        Text(
          text = recipeLabel,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val qtySummary =
          if (item.status == ProductionBatchStatus.COMPLETED) {
            "Produced ${item.actualUnitsProduced} / ${item.plannedUnits} units"
          } else {
            "Planned: ${item.plannedUnits} units"
          }
        Text(
          text = qtySummary,
          style =
            MaterialTheme.typography.bodySmall.copy(
              fontWeight = FontWeight.Medium,
              fontFeatureSettings = "tnum",
            ),
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (item.totalProductionCostSen > 0L) {
          Text(
            text = MoneyFormatter.formatSen(item.totalProductionCostSen),
            style =
              MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
              ),
            color = MaterialTheme.colorScheme.primary,
          )
        } else {
          Text(
            text = formatProductionDateTime(item.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun RecipeSummaryCard(
  item: RecipeListItem,
  onClick: () -> Unit,
) {
  val extended = KekBatikThemeTokens.extended
  Card(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("recipe_card_${item.recipeId}"),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, extended.cardBorder),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          StatusBadge(label = "v${item.currentVersionNumber}", tone = BadgeTone.GOLD)
          if (!item.isActive) {
            StatusBadge(label = stringResource(R.string.status_archived), tone = BadgeTone.WARNING)
          }
        }
      }

      Text(
        text = "${item.productName} — ${item.variantName}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text =
            "Yield: ${item.yieldUnits} units • ${item.ingredientCount} ingredient(s) • ${item.versionCount} ver.",
          style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "${MoneyFormatter.formatSen(item.estimatedUnitCostSen)}/unit",
          style =
            MaterialTheme.typography.labelMedium.copy(
              fontWeight = FontWeight.SemiBold,
              fontFeatureSettings = "tnum",
            ),
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}
