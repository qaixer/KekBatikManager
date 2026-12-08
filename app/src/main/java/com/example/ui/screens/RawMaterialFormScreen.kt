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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.UnitDimension
import com.example.ui.components.ActiveSupplierPickerDialog
import com.example.ui.components.DuplicateRawMaterialWarningDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.dimensionDisplayLabel
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.RawMaterialFormViewModel

@Composable
fun RawMaterialFormScreen(
  viewModel: RawMaterialFormViewModel,
  onSaved: (Long) -> Unit,
  onCancel: () -> Unit,
  onViewExistingMaterial: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = KekBatikThemeTokens.extended
  var showSupplierPicker by remember { mutableStateOf(false) }

  LaunchedEffect(state.savedMaterialId) {
    val savedId = state.savedMaterialId ?: return@LaunchedEffect
    onSaved(savedId)
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    when {
      state.isLoading -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }

      state.notFound -> {
        Column(
          modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          EmptyStateCard(
            icon = Icons.Filled.Inventory2,
            title = stringResource(R.string.raw_material_not_found_title),
            message = stringResource(R.string.raw_material_not_found_message),
            testTag = "raw_material_form_not_found",
          )
          OutlinedButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
          ) {
            Text(stringResource(R.string.action_back))
          }
        }
      }

      else -> {
        LazyColumn(
          modifier =
            Modifier.fillMaxSize()
              .widthIn(max = 720.dp)
              .testTag("raw_material_form_list"),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          item {
            OutlinedTextField(
              value = state.name,
              onValueChange = viewModel::onNameChange,
              modifier = Modifier.fillMaxWidth().testTag("raw_material_name_input"),
              label = { Text(stringResource(R.string.raw_material_field_name_label)) },
              placeholder = { Text(stringResource(R.string.raw_material_field_name_placeholder)) },
              isError = state.nameError != null,
              supportingText = state.nameError?.let { err -> { Text(err) } },
              singleLine = true,
              keyboardOptions =
                KeyboardOptions(capitalization = KeyboardCapitalization.Words),
              shape = MaterialTheme.shapes.medium,
            )
          }

          item {
            OutlinedTextField(
              value = state.category,
              onValueChange = viewModel::onCategoryChange,
              modifier = Modifier.fillMaxWidth().testTag("raw_material_category_input"),
              label = { Text(stringResource(R.string.raw_material_field_category_label)) },
              placeholder = {
                Text(stringResource(R.string.raw_material_field_category_placeholder))
              },
              singleLine = true,
              keyboardOptions =
                KeyboardOptions(capitalization = KeyboardCapitalization.Words),
              shape = MaterialTheme.shapes.medium,
            )
          }

          // Measurement Unit Picker grouped by Dimension
          item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = stringResource(R.string.raw_material_field_unit_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )

              if (state.isDimensionLocked && state.lockedDimension != null) {
                Card(
                  modifier =
                    Modifier.fillMaxWidth().testTag("raw_material_dimension_locked_banner"),
                  shape = MaterialTheme.shapes.medium,
                  colors = CardDefaults.cardColors(containerColor = extended.warningContainer),
                  border = BorderStroke(1.dp, extended.warning.copy(alpha = 0.4f)),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Lock,
                      contentDescription = null,
                      tint = extended.warning,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text =
                        stringResource(
                          R.string.raw_material_dimension_locked_notice,
                          dimensionDisplayLabel(state.lockedDimension!!),
                        ),
                      style = MaterialTheme.typography.bodySmall,
                      color = extended.warning,
                    )
                  }
                }
              }

              UnitDimension.entries.forEach { dimension ->
                val units = MeasurementUnit.entries.filter { it.dimension == dimension }
                val dimensionEnabled =
                  !state.isDimensionLocked || state.lockedDimension == dimension
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(
                    text = dimensionDisplayLabel(dimension),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    units.forEach { unit ->
                      FilterChip(
                        selected = state.selectedUnit == unit,
                        onClick = { viewModel.onUnitSelected(unit) },
                        enabled = dimensionEnabled,
                        label = { Text(unit.symbol) },
                        modifier = Modifier.testTag("raw_material_unit_chip_${unit.name}"),
                      )
                    }
                  }
                }
              }

              if (state.unitError != null) {
                Text(
                  text = state.unitError!!,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }
          }

          // Minimum Stock Threshold
          item {
            OutlinedTextField(
              value = state.reorderThresholdInput,
              onValueChange = viewModel::onReorderThresholdChange,
              modifier = Modifier.fillMaxWidth().testTag("raw_material_threshold_input"),
              label = { Text(stringResource(R.string.raw_material_field_threshold_label)) },
              placeholder = { Text("e.g. 2") },
              suffix = { Text(state.selectedUnit.symbol) },
              isError = state.reorderThresholdError != null,
              supportingText =
                state.reorderThresholdError?.let { err -> { Text(err) } }
                  ?: { Text(stringResource(R.string.raw_material_field_threshold_helper)) },
              singleLine = true,
              keyboardOptions =
                KeyboardOptions(
                  keyboardType =
                    if (state.selectedUnit.isFractionalAllowed) KeyboardType.Decimal
                    else KeyboardType.Number
                ),
              shape = MaterialTheme.shapes.medium,
            )
          }

          // Optional Reference Cost Basis
          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedTextField(
                value = state.referenceCostRmInput,
                onValueChange = viewModel::onReferenceCostChange,
                modifier = Modifier.weight(1f).testTag("raw_material_cost_input"),
                label = { Text(stringResource(R.string.raw_material_field_cost_label)) },
                placeholder = { Text("0.00") },
                prefix = { Text("RM ") },
                isError = state.referenceCostError != null,
                supportingText = state.referenceCostError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = MaterialTheme.shapes.medium,
              )
              OutlinedTextField(
                value = state.referenceQtyInput,
                onValueChange = viewModel::onReferenceQtyChange,
                modifier = Modifier.weight(1f).testTag("raw_material_ref_qty_input"),
                label = { Text(stringResource(R.string.raw_material_field_ref_qty_label)) },
                placeholder = { Text("1") },
                suffix = { Text(state.selectedUnit.symbol) },
                isError = state.referenceQtyError != null,
                supportingText = state.referenceQtyError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions =
                  KeyboardOptions(
                    keyboardType =
                      if (state.selectedUnit.isFractionalAllowed) KeyboardType.Decimal
                      else KeyboardType.Number
                  ),
                shape = MaterialTheme.shapes.medium,
              )
            }
          }

          // Optional Default Supplier Selector
          item {
            val activeSelectedName =
              state.selectedSupplierId?.let { id ->
                state.selectableSuppliers.firstOrNull { it.id == id }?.name
                  ?: state.preservedLegacySupplierLabel
              }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = stringResource(R.string.raw_material_field_supplier_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              OutlinedButton(
                onClick = { showSupplierPicker = true },
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("raw_material_supplier_selector"),
              ) {
                Icon(
                  imageVector = Icons.Filled.LocalShipping,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text =
                    activeSelectedName ?: stringResource(R.string.raw_material_supplier_none),
                  modifier = Modifier.weight(1f),
                )
              }
              if (state.supplierError != null) {
                Text(
                  text = state.supplierError!!,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }
          }

          if (state.generalError != null) {
            item {
              Card(
                modifier = Modifier.fillMaxWidth().testTag("raw_material_form_general_error"),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = extended.dangerContainer),
              ) {
                Text(
                  text = state.generalError!!,
                  style = MaterialTheme.typography.bodySmall,
                  color = extended.danger,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }
          }

          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              OutlinedButton(
                onClick = onCancel,
                enabled = !state.isSaving,
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("raw_material_form_cancel_button"),
              ) {
                Text(stringResource(R.string.action_cancel))
              }
              Button(
                onClick = viewModel::onSaveClicked,
                enabled = !state.isSaving,
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("raw_material_form_save_button"),
              ) {
                Text(
                  stringResource(
                    if (state.isEditMode) R.string.action_save_changes
                    else R.string.raw_material_action_create
                  )
                )
              }
            }
            Spacer(modifier = Modifier.height(16.dp))
          }
        }
      }
    }
  }

  if (showSupplierPicker) {
    ActiveSupplierPickerDialog(
      title = stringResource(R.string.raw_material_field_supplier_label),
      suppliers = state.selectableSuppliers,
      selectedSupplierId = state.selectedSupplierId,
      onSelectSupplier = viewModel::onSupplierSelected,
      onDismiss = { showSupplierPicker = false },
    )
  }

  if (state.duplicateMatches.isNotEmpty()) {
    DuplicateRawMaterialWarningDialog(
      matches = state.duplicateMatches,
      onViewExisting = { existingId ->
        viewModel.dismissDuplicateWarning()
        onViewExistingMaterial(existingId)
      },
      onKeepEditing = viewModel::dismissDuplicateWarning,
      onSaveAnyway = viewModel::confirmSaveDespiteDuplicates,
    )
  }
}
