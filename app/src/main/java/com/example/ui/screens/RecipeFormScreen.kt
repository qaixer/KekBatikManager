package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RawMaterialPickerDialog
import com.example.ui.components.SurfaceInfoRow
import com.example.ui.components.VariantPickerDialog
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.RecipeFormViewModel
import com.example.ui.viewmodel.RecipeIngredientRowUi

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecipeFormScreen(
  viewModel: RecipeFormViewModel,
  onSaved: (Long) -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = KekBatikThemeTokens.extended

  var showVariantPicker by remember { mutableStateOf(false) }
  var showMaterialPicker by remember { mutableStateOf(false) }

  LaunchedEffect(state.savedRecipeId) {
    state.savedRecipeId?.let { onSaved(it) }
  }

  if (state.notFound) {
    Box(modifier = modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.TopCenter) {
      EmptyStateCard(
        icon = Icons.Filled.Lock,
        title = stringResource(R.string.recipe_not_found_title),
        message = stringResource(R.string.recipe_not_found_message),
        testTag = "recipe_form_not_found",
      )
    }
    return
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).testTag("recipe_form_list"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Immutability Banner when editing a batch-referenced version
      if (state.isEditMode && state.isCurrentVersionLockedByBatches) {
        item(key = "immutability_banner") {
          Surface(
            color = extended.warningContainer,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, extended.warning.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("recipe_immutability_banner"),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = extended.warning,
              )
              Text(
                text =
                  stringResource(
                    R.string.recipe_immutability_banner_message,
                    state.currentVersionNumber,
                    state.referencingBatchCount,
                    state.currentVersionNumber + 1,
                  ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      } else if (state.isEditMode) {
        item(key = "force_new_version_toggle") {
          Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, extended.cardBorder),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text =
                    stringResource(
                      R.string.recipe_force_new_version_label,
                      state.currentVersionNumber + 1,
                    ),
                  style = MaterialTheme.typography.titleSmall,
                )
                Text(
                  text =
                    stringResource(
                      R.string.recipe_force_new_version_subtitle,
                      state.currentVersionNumber,
                    ),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              Switch(
                checked = state.forceNewVersion,
                onCheckedChange = viewModel::setForceNewVersion,
                modifier = Modifier.testTag("recipe_force_new_version_switch"),
              )
            }
          }
        }
      }

      // Product Variant Selector
      item(key = "variant_selector") {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = stringResource(R.string.recipe_field_variant_label),
            style = MaterialTheme.typography.labelLarge,
          )
          OutlinedButton(
            onClick = { if (!state.isEditMode) showVariantPicker = true },
            enabled = !state.isEditMode,
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("recipe_variant_picker_button"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text =
                  state.selectedVariantLabel.ifBlank {
                    stringResource(R.string.recipe_field_variant_placeholder)
                  }
              )
              if (!state.isEditMode) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
              }
            }
          }
          state.variantError?.let { err ->
            Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
          }
        }
      }

      // Basic Details
      item(key = "basic_fields") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          OutlinedTextField(
            value = state.name,
            onValueChange = viewModel::updateName,
            label = { Text(stringResource(R.string.recipe_field_name_label)) },
            placeholder = { Text(stringResource(R.string.recipe_field_name_placeholder)) },
            singleLine = true,
            isError = state.nameError != null,
            supportingText = state.nameError?.let { err -> { Text(err) } },
            modifier = Modifier.fillMaxWidth().testTag("recipe_name_input"),
          )

          OutlinedTextField(
            value = state.description,
            onValueChange = viewModel::updateDescription,
            label = { Text(stringResource(R.string.recipe_field_description_label)) },
            placeholder = { Text(stringResource(R.string.recipe_field_description_placeholder)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("recipe_description_input"),
          )

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = state.yieldUnitsText,
              onValueChange = viewModel::updateYieldUnits,
              label = { Text(stringResource(R.string.recipe_field_yield_units_label)) },
              singleLine = true,
              isError = state.yieldUnitsError != null,
              supportingText = state.yieldUnitsError?.let { err -> { Text(err) } },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f).testTag("recipe_yield_units_input"),
            )
            OutlinedTextField(
              value = state.yieldWeightGramsText,
              onValueChange = viewModel::updateYieldWeightGrams,
              label = { Text(stringResource(R.string.recipe_field_yield_weight_label)) },
              singleLine = true,
              isError = state.yieldWeightError != null,
              supportingText = state.yieldWeightError?.let { err -> { Text(err) } },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(1f).testTag("recipe_yield_weight_input"),
            )
          }

          OutlinedTextField(
            value = state.instructions,
            onValueChange = viewModel::updateInstructions,
            label = { Text(stringResource(R.string.recipe_field_instructions_label)) },
            placeholder = { Text(stringResource(R.string.recipe_field_instructions_placeholder)) },
            minLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("recipe_instructions_input"),
          )
        }
      }

      // Ingredients Header + Add Button
      item(key = "ingredients_header") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.recipe_ingredients_section_title, state.ingredients.size),
              style = MaterialTheme.typography.titleMedium,
            )
            OutlinedButton(
              onClick = { showMaterialPicker = true },
              modifier =
                Modifier.minimumInteractiveComponentSize().testTag("recipe_add_ingredient_button"),
            ) {
              Icon(Icons.Filled.Add, contentDescription = null)
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.recipe_action_add_ingredient))
            }
          }
          state.ingredientsError?.let { err ->
            Text(
              text = err,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
              modifier = Modifier.testTag("recipe_ingredients_error"),
            )
          }
        }
      }

      items(state.ingredients, key = { "ing_${it.rawMaterialId}" }) { row ->
        RecipeIngredientEditorCard(
          row = row,
          onQuantityChange = { viewModel.updateIngredientQuantity(row.rawMaterialId, it) },
          onUnitChange = { viewModel.updateIngredientUnit(row.rawMaterialId, it) },
          onNotesChange = { viewModel.updateIngredientNotes(row.rawMaterialId, it) },
          onRemove = { viewModel.removeIngredient(row.rawMaterialId) },
        )
      }

      // Live RM Cost Preview
      item(key = "cost_preview") {
        Card(
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, extended.cardBorder),
          modifier = Modifier.fillMaxWidth().testTag("recipe_cost_preview_card"),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Text(
              text = stringResource(R.string.recipe_cost_preview_title),
              style = MaterialTheme.typography.titleSmall,
            )
            Spacer(modifier = Modifier.height(6.dp))
            SurfaceInfoRow(
              label = "Est. Recipe Batch Cost",
              value = MoneyFormatter.formatSen(state.estimatedBatchCostSen),
            )
            SurfaceInfoRow(
              label = "Est. Cost per Unit",
              value = MoneyFormatter.formatSen(state.estimatedUnitCostSen),
              valueColor = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      state.generalError?.let { err ->
        item(key = "general_error") {
          Surface(
            color = extended.dangerContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().testTag("recipe_form_general_error"),
          ) {
            Text(
              text = err,
              style = MaterialTheme.typography.bodySmall,
              color = extended.danger,
              modifier = Modifier.padding(12.dp),
            )
          }
        }
      }

      // Action Buttons
      item(key = "actions") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          OutlinedButton(
            onClick = onCancel,
            enabled = !state.isSaving,
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
          ) {
            Text(stringResource(R.string.action_cancel))
          }
          Button(
            onClick = viewModel::saveRecipe,
            enabled = !state.isSaving,
            modifier =
              Modifier.weight(1.4f)
                .minimumInteractiveComponentSize()
                .testTag("recipe_save_button"),
          ) {
            val saveLabel =
              when {
                !state.isEditMode -> stringResource(R.string.recipe_action_save_new)
                state.isCurrentVersionLockedByBatches || state.forceNewVersion ->
                  stringResource(R.string.recipe_action_save_revision, state.currentVersionNumber + 1)
                else ->
                  stringResource(R.string.recipe_action_save_draft_update, state.currentVersionNumber)
              }
            Text(if (state.isSaving) "Saving..." else saveLabel)
          }
        }
      }
    }
  }

  if (showVariantPicker) {
    VariantPickerDialog(
      title = "Select Active Product Variant",
      variants = state.selectableVariants,
      selectedVariantId = state.selectedVariantId,
      onSelect = viewModel::selectVariant,
      onDismiss = { showVariantPicker = false },
    )
  }

  if (showMaterialPicker) {
    RawMaterialPickerDialog(
      title = "Add Raw Material Ingredient",
      materials = state.availableRawMaterials,
      onSelect = viewModel::addIngredient,
      onDismiss = { showMaterialPicker = false },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipeIngredientEditorCard(
  row: RecipeIngredientRowUi,
  onQuantityChange: (String) -> Unit,
  onUnitChange: (com.example.domain.model.MeasurementUnit) -> Unit,
  onNotesChange: (String) -> Unit,
  onRemove: () -> Unit,
) {
  val extended = KekBatikThemeTokens.extended
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, extended.cardBorder),
    modifier = Modifier.fillMaxWidth().testTag("recipe_ingredient_row_${row.rawMaterialId}"),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(text = row.materialName, style = MaterialTheme.typography.titleSmall)
          Text(
            text = "Est. line cost: ${MoneyFormatter.formatSen(row.estimatedLineCostSen)}",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = onRemove,
          modifier = Modifier.testTag("recipe_remove_ingredient_${row.rawMaterialId}"),
        ) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = "Remove ${row.materialName}",
            tint = extended.danger,
          )
        }
      }

      OutlinedTextField(
        value = row.quantityText,
        onValueChange = onQuantityChange,
        label = { Text("Quantity (${row.selectedUnit.symbol}) *") },
        singleLine = true,
        isError = row.errorMessage != null,
        supportingText = row.errorMessage?.let { err -> { Text(err) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().testTag("recipe_ingredient_qty_${row.rawMaterialId}"),
      )

      if (row.compatibleUnits.size > 1) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          row.compatibleUnits.forEach { unit ->
            FilterChip(
              selected = row.selectedUnit == unit,
              onClick = { onUnitChange(unit) },
              label = { Text(unit.symbol) },
              modifier =
                Modifier.testTag(
                  "recipe_ingredient_unit_${row.rawMaterialId}_${unit.name.lowercase()}"
                ),
            )
          }
        }
      }

      OutlinedTextField(
        value = row.notes,
        onValueChange = onNotesChange,
        label = { Text("Ingredient Note (Optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}
