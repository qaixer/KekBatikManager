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
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.ProductionMethod
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.UnitConverter
import com.example.ui.components.BadgeTone
import com.example.ui.components.MaterialAvailabilityRow
import com.example.ui.components.OrderPickerDialog
import com.example.ui.components.RawMaterialPickerDialog
import com.example.ui.components.RecipeVersionPickerDialog
import com.example.ui.components.StatusBadge
import com.example.ui.components.SurfaceInfoRow
import com.example.ui.components.VariantPickerDialog
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.ManualMaterialRowUi
import com.example.ui.viewmodel.ProductionBatchFormViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductionBatchFormScreen(
  viewModel: ProductionBatchFormViewModel,
  onBatchSaved: (Long) -> Unit,
  onCreateRecipeShortcut: (Long) -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = KekBatikThemeTokens.extended

  var showOrderPicker by remember { mutableStateOf(false) }
  var showVariantPicker by remember { mutableStateOf(false) }
  var showRecipePicker by remember { mutableStateOf(false) }
  var showManualMaterialPicker by remember { mutableStateOf(false) }

  LaunchedEffect(state.savedBatchId) {
    state.savedBatchId?.let { onBatchSaved(it) }
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).testTag("batch_form_list"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Production Method Selector
      item(key = "method_section") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(R.string.batch_field_method_label),
            style = MaterialTheme.typography.labelLarge,
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(
              selected = state.productionMethod == ProductionMethod.READY_STOCK,
              onClick = { viewModel.selectProductionMethod(ProductionMethod.READY_STOCK) },
              label = { Text(stringResource(R.string.batch_method_ready_stock)) },
              modifier = Modifier.weight(1f).testTag("batch_method_ready_stock"),
            )
            FilterChip(
              selected = state.productionMethod == ProductionMethod.MADE_TO_ORDER,
              onClick = { viewModel.selectProductionMethod(ProductionMethod.MADE_TO_ORDER) },
              enabled = state.isMadeToOrderEnabled,
              label = { Text(stringResource(R.string.batch_method_made_to_order)) },
              modifier = Modifier.weight(1f).testTag("batch_method_made_to_order"),
            )
          }
          if (!state.isMadeToOrderEnabled) {
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
              shape = MaterialTheme.shapes.small,
              modifier = Modifier.fillMaxWidth().testTag("batch_mto_disabled_notice"),
            ) {
              Text(
                text = stringResource(R.string.batch_mto_unavailable_message),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(10.dp),
              )
            }
          }
        }
      }

      // Open Order Picker (MADE_TO_ORDER only)
      if (state.productionMethod == ProductionMethod.MADE_TO_ORDER) {
        item(key = "order_section") {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = stringResource(R.string.batch_field_order_label),
              style = MaterialTheme.typography.labelLarge,
            )
            OutlinedButton(
              onClick = { showOrderPicker = true },
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("batch_order_picker_button"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text =
                    state.selectedOrder?.let { "${it.orderNumber} — ${it.customerName}" }
                      ?: stringResource(R.string.batch_field_order_placeholder)
                )
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
              }
            }
            state.orderError?.let { err ->
              Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
          }
        }
      }

      // Product Variant Selector
      item(key = "variant_section") {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = stringResource(R.string.batch_field_variant_label),
            style = MaterialTheme.typography.labelLarge,
          )
          OutlinedButton(
            onClick = { showVariantPicker = true },
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("batch_variant_picker_button"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Text(
                  text =
                    state.selectedVariant?.fullLabel
                      ?: stringResource(R.string.batch_field_variant_placeholder)
                )
                val isVariantArchived =
                  state.selectedVariant?.let { !it.isProductActive || !it.isVariantActive } == true
                if (isVariantArchived) {
                  StatusBadge(
                    label = stringResource(R.string.status_archived),
                    tone = BadgeTone.WARNING,
                  )
                }
              }
              Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
            }
          }
          state.variantError?.let { err ->
            Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
          }
        }
      }

      // Recipe Version Selector
      if (state.selectedVariant != null) {
        item(key = "recipe_section") {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = stringResource(R.string.batch_field_recipe_label),
              style = MaterialTheme.typography.labelLarge,
            )
            if (
              state.productionMethod == ProductionMethod.READY_STOCK &&
                state.selectableRecipeVersions.isEmpty()
            ) {
              Surface(
                color = extended.warningContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().testTag("batch_no_active_recipe_banner"),
              ) {
                Column(
                  modifier = Modifier.padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Text(
                    text = stringResource(R.string.batch_no_active_recipe_notice),
                    style = MaterialTheme.typography.bodySmall,
                  )
                  OutlinedButton(
                    onClick = { onCreateRecipeShortcut(state.selectedVariant!!.variantId) },
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .testTag("batch_create_recipe_shortcut_button"),
                  ) {
                    Text(stringResource(R.string.batch_action_create_recipe_shortcut))
                  }
                }
              }
            } else {
              OutlinedButton(
                onClick = { showRecipePicker = true },
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("batch_recipe_picker_button"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                  ) {
                    Text(
                      text =
                        state.selectedRecipeVersion?.let {
                          "${it.recipeName} (v${it.versionNumber})"
                        }
                          ?: if (state.isManualMaterialsMode) {
                            stringResource(R.string.batch_no_recipe_manual_option)
                          } else {
                            stringResource(R.string.batch_field_recipe_placeholder)
                          }
                    )
                    if (state.selectedRecipeVersion?.isRecipeActive == false) {
                      StatusBadge(
                        label = stringResource(R.string.status_archived),
                        tone = BadgeTone.WARNING,
                      )
                    }
                  }
                  Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
                }
              }
            }
            state.archivedRecipeMaterialsMessage?.let { archivedMsg ->
              Surface(
                color = extended.dangerContainer,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, extended.danger.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().testTag("batch_archived_recipe_materials_banner"),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = extended.danger,
                  )
                  Text(
                    text = archivedMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.danger,
                  )
                }
              }
            }
            state.recipeError?.takeIf { it != state.archivedRecipeMaterialsMessage }?.let { err ->
              Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
          }
        }
      }

      // Batch Code, Planned Quantity, Notes
      item(key = "batch_fields") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          OutlinedTextField(
            value = state.batchCode,
            onValueChange = viewModel::updateBatchCode,
            label = { Text(stringResource(R.string.batch_field_code_label)) },
            singleLine = true,
            isError = state.batchCodeError != null,
            supportingText = state.batchCodeError?.let { err -> { Text(err) } },
            modifier = Modifier.fillMaxWidth().testTag("batch_code_input"),
          )

          OutlinedTextField(
            value = state.plannedUnitsText,
            onValueChange = viewModel::updatePlannedUnits,
            label = { Text(stringResource(R.string.batch_field_planned_units_label)) },
            singleLine = true,
            isError = state.plannedUnitsError != null,
            supportingText = state.plannedUnitsError?.let { err -> { Text(err) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().testTag("batch_planned_units_input"),
          )

          OutlinedTextField(
            value = state.notes,
            onValueChange = viewModel::updateNotes,
            label = { Text(stringResource(R.string.batch_field_notes_label)) },
            placeholder = { Text(stringResource(R.string.batch_field_notes_placeholder)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("batch_notes_input"),
          )
        }
      }

      // Manual Material Inputs Section (Recipe-less MADE_TO_ORDER)
      if (state.isManualMaterialsMode) {
        item(key = "manual_materials_header") {
          Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, extended.cardBorder),
            modifier = Modifier.fillMaxWidth().testTag("batch_manual_materials_section"),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text =
                    stringResource(
                      R.string.batch_manual_materials_title,
                      state.manualMaterials.size,
                    ),
                  style = MaterialTheme.typography.titleMedium,
                )
                OutlinedButton(
                  onClick = { showManualMaterialPicker = true },
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .testTag("batch_add_manual_material_button"),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null)
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(stringResource(R.string.batch_action_add_manual_material))
                }
              }
              Text(
                text = stringResource(R.string.batch_manual_materials_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              state.manualMaterialsError?.let { err ->
                Text(
                  text = err,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                  modifier = Modifier.testTag("batch_manual_materials_error"),
                )
              }
            }
          }
        }

        items(state.manualMaterials, key = { "manual_${it.rawMaterialId}" }) { row ->
          ManualMaterialInputCard(
            row = row,
            onQuantityChange = { viewModel.updateManualMaterialQuantity(row.rawMaterialId, it) },
            onUnitChange = { viewModel.updateManualMaterialUnit(row.rawMaterialId, it) },
            onRemove = { viewModel.removeManualMaterial(row.rawMaterialId) },
          )
        }
      }

      // Stage A — Required Raw Materials & Stock Availability Preview
      if (state.requirementSummary.items.isNotEmpty()) {
        item(key = "stage_a_summary") {
          Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, extended.cardBorder),
            modifier = Modifier.fillMaxWidth().testTag("batch_stage_a_summary_card"),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = stringResource(R.string.batch_stage_a_title),
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = stringResource(R.string.batch_stage_a_helper),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              if (state.requirementSummary.hasShortages) {
                Surface(
                  color = extended.warningContainer,
                  shape = MaterialTheme.shapes.small,
                  border = BorderStroke(1.dp, extended.warning.copy(alpha = 0.5f)),
                  modifier = Modifier.fillMaxWidth().testTag("batch_shortage_warning_banner"),
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.WarningAmber,
                      contentDescription = null,
                      tint = extended.warning,
                    )
                    Text(
                      text =
                        stringResource(
                          R.string.batch_stage_a_shortage_warning,
                          state.requirementSummary.shortageCount,
                        ),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
              }

              state.requirementSummary.items.forEach { item ->
                MaterialAvailabilityRow(item = item)
              }

              HorizontalDivider(color = extended.cardBorder)
              SurfaceInfoRow(
                label = "Estimated Batch RM Cost",
                value = MoneyFormatter.formatSen(state.requirementSummary.totalEstimatedCostSen),
              )
              SurfaceInfoRow(
                label = "Estimated Unit Cost",
                value = MoneyFormatter.formatSen(state.requirementSummary.estimatedUnitCostSen),
                valueColor = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }

      state.generalError?.let { err ->
        item(key = "general_error") {
          Surface(
            color = extended.dangerContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().testTag("batch_form_general_error"),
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

      // Save / Cancel Buttons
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
            onClick = viewModel::saveDraftBatch,
            enabled = !state.isSaving,
            modifier =
              Modifier.weight(1.4f)
                .minimumInteractiveComponentSize()
                .testTag("batch_save_draft_button"),
          ) {
            Text(
              if (state.isSaving) "Saving..." else stringResource(R.string.batch_action_save_draft)
            )
          }
        }
      }
    }
  }

  if (showOrderPicker) {
    OrderPickerDialog(
      orders = state.eligibleOrders,
      selectedOrderId = state.selectedOrderId,
      onSelect = viewModel::selectOrder,
      onDismiss = { showOrderPicker = false },
    )
  }

  if (showVariantPicker) {
    VariantPickerDialog(
      title =
        if (state.productionMethod == ProductionMethod.MADE_TO_ORDER) "Select Order Variant"
        else "Select Active Product Variant",
      variants = state.selectableVariants,
      selectedVariantId = state.selectedVariantId,
      onSelect = viewModel::selectVariant,
      onDismiss = { showVariantPicker = false },
    )
  }

  if (showRecipePicker) {
    RecipeVersionPickerDialog(
      versions = state.selectableRecipeVersions,
      selectedVersionId = state.selectedRecipeVersionId,
      allowNoRecipeOption = state.productionMethod == ProductionMethod.MADE_TO_ORDER,
      isNoRecipeSelected = state.isManualMaterialsMode,
      onSelectVersion = viewModel::selectRecipeVersion,
      onSelectNoRecipe = viewModel::selectNoRecipeManualMode,
      onDismiss = { showRecipePicker = false },
    )
  }

  if (showManualMaterialPicker) {
    RawMaterialPickerDialog(
      title = "Add Active Raw Material",
      materials = state.availableActiveRawMaterials,
      onSelect = viewModel::addManualMaterial,
      onDismiss = { showManualMaterialPicker = false },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualMaterialInputCard(
  row: ManualMaterialRowUi,
  onQuantityChange: (String) -> Unit,
  onUnitChange: (com.example.domain.model.MeasurementUnit) -> Unit,
  onRemove: () -> Unit,
) {
  val extended = KekBatikThemeTokens.extended
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, extended.cardBorder),
    modifier = Modifier.fillMaxWidth().testTag("batch_manual_row_${row.rawMaterialId}"),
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
            text = "On hand: ${UnitConverter.formatBaseQuantity(row.onHandBase, row.displayUnit)}",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = onRemove,
          modifier = Modifier.testTag("batch_remove_manual_${row.rawMaterialId}"),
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
        label = { Text("Planned Qty (${row.selectedUnit.symbol}) *") },
        singleLine = true,
        isError = row.errorMessage != null,
        supportingText = row.errorMessage?.let { err -> { Text(err) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth().testTag("batch_manual_qty_${row.rawMaterialId}"),
      )

      if (row.compatibleUnits.size > 1) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          row.compatibleUnits.forEach { unit ->
            FilterChip(
              selected = row.selectedUnit == unit,
              onClick = { onUnitChange(unit) },
              label = { Text(unit.symbol) },
              modifier =
                Modifier.testTag("batch_manual_unit_${row.rawMaterialId}_${unit.name.lowercase()}"),
            )
          }
        }
      }
    }
  }
}
