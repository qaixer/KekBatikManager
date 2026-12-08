package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.UnitConverter
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.SurfaceInfoRow
import com.example.ui.components.formatProductionDateTime
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.RecipeDetailViewModel
import com.example.ui.viewmodel.RecipeVersionDetailUi

@Composable
fun RecipeDetailScreen(
  viewModel: RecipeDetailViewModel,
  onEditRecipeClick: (Long) -> Unit,
  onPlanBatchClick: (variantId: Long, recipeVersionId: Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = KekBatikThemeTokens.extended
  val expandedVersions = remember { mutableStateMapOf<Long, Boolean>() }

  if (state.notFound) {
    Box(modifier = modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.TopCenter) {
      EmptyStateCard(
        icon = Icons.AutoMirrored.Filled.MenuBook,
        title = stringResource(R.string.recipe_not_found_title),
        message = stringResource(R.string.recipe_not_found_message),
        testTag = "recipe_detail_not_found",
      )
    }
    return
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).testTag("recipe_detail_list"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Feedback / Error Banner
      state.feedbackMessage?.let { msg ->
        item(key = "feedback_banner") {
          Surface(
            color = extended.successContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().testTag("recipe_detail_feedback"),
          ) {
            Text(text = msg, color = extended.success, modifier = Modifier.padding(12.dp))
          }
        }
      }
      state.errorMessage?.let { msg ->
        item(key = "error_banner") {
          Surface(
            color = extended.dangerContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().testTag("recipe_detail_error"),
          ) {
            Text(text = msg, color = extended.danger, modifier = Modifier.padding(12.dp))
          }
        }
      }

      if (!state.isActive) {
        item(key = "archived_notice") {
          Surface(
            color = extended.warningContainer,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().testTag("recipe_archived_notice"),
          ) {
            Text(
              text = stringResource(R.string.recipe_archived_notice),
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.padding(14.dp),
            )
          }
        }
      }

      // Header Summary Card
      item(key = "header_card") {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, extended.cardBorder),
          modifier = Modifier.fillMaxWidth().testTag("recipe_header_card"),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = state.name,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
              )
              StatusBadge(
                label =
                  if (state.isActive) stringResource(R.string.status_active)
                  else stringResource(R.string.status_archived),
                tone = if (state.isActive) BadgeTone.SUCCESS else BadgeTone.WARNING,
              )
            }

            Text(
              text = "${state.productName} — ${state.variantName}",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.primary,
            )

            state.description?.let { desc ->
              Text(
                text = desc,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            state.currentVersion?.let { current ->
              HorizontalDivider(color = extended.cardBorder)
              SurfaceInfoRow(label = "Current Version", value = "v${current.versionNumber}")
              SurfaceInfoRow(label = "Standard Yield", value = "${current.yieldUnits} units")
              current.yieldWeightGrams?.let { grams ->
                SurfaceInfoRow(label = "Yield Weight", value = "$grams g")
              }
              SurfaceInfoRow(
                label = "Est. Batch Ingredient Cost",
                value = MoneyFormatter.formatSen(current.estimatedBatchCostSen),
              )
              SurfaceInfoRow(
                label = "Est. Unit Cost",
                value = MoneyFormatter.formatSen(current.estimatedUnitCostSen),
                valueColor = MaterialTheme.colorScheme.primary,
              )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Primary Actions
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = { onEditRecipeClick(state.recipeId) },
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("recipe_detail_edit_button"),
              ) {
                Icon(Icons.Filled.Edit, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_edit))
              }
              Button(
                onClick = {
                  state.currentVersion?.let { current ->
                    onPlanBatchClick(state.productVariantId, current.versionId)
                  }
                },
                enabled = state.canPlanReadyStockBatch,
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("recipe_detail_plan_batch_button"),
              ) {
                Icon(Icons.Filled.BakeryDining, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.recipe_action_plan_batch))
              }
            }

            OutlinedButton(
              onClick = {
                if (state.isActive) viewModel.archiveRecipe() else viewModel.restoreRecipe()
              },
              enabled = !state.isUpdatingStatus,
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag(
                    if (state.isActive) "recipe_detail_archive_button"
                    else "recipe_detail_restore_button"
                  ),
            ) {
              Icon(
                imageVector = if (state.isActive) Icons.Filled.Archive else Icons.Filled.Restore,
                contentDescription = null,
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                if (state.isActive) stringResource(R.string.action_archive)
                else stringResource(R.string.action_restore)
              )
            }
          }
        }
      }

      // Version History Timeline
      item(key = "versions_header") {
        SectionHeader(
          title = stringResource(R.string.recipe_version_history_title, state.versions.size)
        )
      }

      items(state.versions, key = { "ver_${it.versionId}" }) { version ->
        val isExpanded = expandedVersions[version.versionId] ?: version.isCurrent
        RecipeVersionHistoryCard(
          version = version,
          isExpanded = isExpanded,
          onToggleExpand = { expandedVersions[version.versionId] = !isExpanded },
        )
      }
    }
  }
}

@Composable
private fun RecipeVersionHistoryCard(
  version: RecipeVersionDetailUi,
  isExpanded: Boolean,
  onToggleExpand: () -> Unit,
) {
  val extended = KekBatikThemeTokens.extended
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, extended.cardBorder),
    modifier =
      Modifier.fillMaxWidth().testTag("recipe_version_card_${version.versionNumber}"),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onToggleExpand)
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Version v${version.versionNumber}",
              style = MaterialTheme.typography.titleMedium,
            )
            if (version.isCurrent) {
              StatusBadge(
                label = stringResource(R.string.recipe_version_current_badge),
                tone = BadgeTone.SUCCESS,
              )
            }
            if (version.referencingBatchCount > 0) {
              StatusBadge(
                label =
                  stringResource(
                    R.string.recipe_version_batch_count,
                    version.referencingBatchCount,
                  ),
                tone = BadgeTone.GOLD,
              )
            }
          }
          Text(
            text =
              "Yield: ${version.yieldUnits} units • ${version.ingredients.size} ingredient(s) • ${formatProductionDateTime(version.createdAt)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Icon(
          imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
          contentDescription = if (isExpanded) "Collapse version" else "Expand version",
        )
      }

      if (isExpanded) {
        HorizontalDivider(color = extended.cardBorder)
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          version.ingredients.forEach { ing ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = ing.materialName,
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                )
                ing.notes?.let { note ->
                  Text(
                    text = note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = UnitConverter.formatBaseQuantity(ing.quantityRequiredBase, ing.displayUnit),
                  style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                )
                Text(
                  text = MoneyFormatter.formatSen(ing.estimatedCostSen),
                  style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
          version.instructions?.let { instr ->
            HorizontalDivider(color = extended.cardBorder)
            Text(
              text = "Instructions",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(text = instr, style = MaterialTheme.typography.bodySmall)
          }
        }
      }
    }
  }
}
