package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.SupplierEntity
import com.example.domain.model.MeasurementUnit
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.MovementSheetDraft
import com.example.ui.viewmodel.MovementSheetMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockMovementBottomSheet(
  mode: MovementSheetMode,
  materialName: String,
  availableFormatted: String,
  compatibleUnits: List<MeasurementUnit>,
  selectableSuppliers: List<SupplierEntity>,
  draft: MovementSheetDraft,
  onQuantityChange: (String) -> Unit,
  onUnitSelected: (MeasurementUnit) -> Unit,
  onAdjustmentDirectionChange: (Boolean) -> Unit,
  onCostChange: (String) -> Unit,
  onSupplierSelected: (Long?) -> Unit,
  onNotesChange: (String) -> Unit,
  onSubmit: () -> Unit,
  onDismiss: () -> Unit,
) {
  val extended = KekBatikThemeTokens.extended
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var showSupplierPicker by remember { mutableStateOf(false) }

  val (sheetTitle, sheetIcon, submitLabel) =
    when (mode) {
      MovementSheetMode.STOCK_IN ->
        Triple(
          stringResource(R.string.movement_sheet_stock_in_title),
          Icons.Filled.AddCircleOutline,
          stringResource(R.string.movement_action_record_stock_in),
        )
      MovementSheetMode.ADJUSTMENT ->
        Triple(
          stringResource(R.string.movement_sheet_adjustment_title),
          Icons.Filled.Tune,
          stringResource(R.string.movement_action_record_adjustment),
        )
      MovementSheetMode.SUPPLIER_RETURN ->
        Triple(
          stringResource(R.string.movement_sheet_supplier_return_title),
          Icons.AutoMirrored.Filled.Undo,
          stringResource(R.string.movement_action_record_supplier_return),
        )
    }

  val selectedSupplierName =
    draft.selectedSupplierId?.let { id ->
      selectableSuppliers.firstOrNull { it.id == id }?.name
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    modifier = Modifier.testTag("stock_movement_bottom_sheet"),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Sheet header + available stock readout
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = sheetIcon,
            contentDescription = null,
            tint =
              if (mode == MovementSheetMode.SUPPLIER_RETURN) extended.danger
              else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text(
              text = sheetTitle,
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = materialName,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.testTag("movement_sheet_available_stock"),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.End,
          ) {
            Text(
              text = stringResource(R.string.movement_available_label),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
              text = availableFormatted,
              style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }
      }

      if (mode == MovementSheetMode.ADJUSTMENT) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = stringResource(R.string.movement_adjustment_type_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            FilterChip(
              selected = !draft.isOutboundAdjustment,
              onClick = { onAdjustmentDirectionChange(false) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.AddCircleOutline,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              label = { Text(stringResource(R.string.movement_adjustment_increase)) },
              modifier = Modifier.weight(1f).testTag("movement_adjustment_increase_chip"),
            )
            FilterChip(
              selected = draft.isOutboundAdjustment,
              onClick = { onAdjustmentDirectionChange(true) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.RemoveCircleOutline,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              label = { Text(stringResource(R.string.movement_adjustment_decrease)) },
              modifier = Modifier.weight(1f).testTag("movement_adjustment_decrease_chip"),
            )
          }
        }
      }

      // Quantity input + compatible unit chips
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = draft.quantityInput,
          onValueChange = onQuantityChange,
          modifier = Modifier.fillMaxWidth().testTag("movement_quantity_input"),
          label = { Text(stringResource(R.string.movement_field_quantity_label)) },
          placeholder = {
            Text(
              if (draft.selectedUnit.isFractionalAllowed) "e.g. 2.5" else "e.g. 5"
            )
          },
          suffix = { Text(draft.selectedUnit.symbol) },
          isError = draft.quantityError != null,
          supportingText = draft.quantityError?.let { err -> { Text(err) } },
          singleLine = true,
          keyboardOptions =
            KeyboardOptions(
              keyboardType =
                if (draft.selectedUnit.isFractionalAllowed) KeyboardType.Decimal
                else KeyboardType.Number
            ),
          shape = MaterialTheme.shapes.medium,
        )

        if (compatibleUnits.size > 1) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            compatibleUnits.forEach { unit ->
              FilterChip(
                selected = draft.selectedUnit == unit,
                onClick = { onUnitSelected(unit) },
                label = { Text(unit.symbol) },
                modifier = Modifier.testTag("movement_unit_chip_${unit.name}"),
              )
            }
          }
        }
      }

      if (mode == MovementSheetMode.STOCK_IN) {
        OutlinedTextField(
          value = draft.costRmInput,
          onValueChange = onCostChange,
          modifier = Modifier.fillMaxWidth().testTag("movement_cost_input"),
          label = { Text(stringResource(R.string.movement_field_cost_label)) },
          placeholder = { Text("e.g. 38.50") },
          prefix = { Text("RM ") },
          isError = draft.costError != null,
          supportingText =
            draft.costError?.let { err -> { Text(err) } }
              ?: { Text(stringResource(R.string.movement_field_cost_helper)) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          shape = MaterialTheme.shapes.medium,
        )
      }

      if (mode == MovementSheetMode.STOCK_IN || mode == MovementSheetMode.SUPPLIER_RETURN) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text =
              stringResource(
                if (mode == MovementSheetMode.SUPPLIER_RETURN) {
                  R.string.movement_field_return_supplier_label
                } else {
                  R.string.movement_field_stock_in_supplier_label
                }
              ),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          OutlinedButton(
            onClick = { showSupplierPicker = true },
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("movement_supplier_selector"),
          ) {
            Icon(
              imageVector = Icons.Filled.LocalShipping,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text =
                selectedSupplierName ?: stringResource(R.string.raw_material_supplier_none),
              modifier = Modifier.weight(1f),
            )
          }
          if (draft.supplierError != null) {
            Text(
              text = draft.supplierError,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      }

      OutlinedTextField(
        value = draft.notes,
        onValueChange = onNotesChange,
        modifier = Modifier.fillMaxWidth().testTag("movement_notes_input"),
        label = { Text(stringResource(R.string.movement_field_notes_label)) },
        placeholder = {
          Text(
            when (mode) {
              MovementSheetMode.STOCK_IN -> "e.g. Restock batch from supplier"
              MovementSheetMode.ADJUSTMENT -> "e.g. Pantry stock count correction"
              MovementSheetMode.SUPPLIER_RETURN -> "e.g. Damaged packaging returned to supplier"
            }
          )
        },
        minLines = 2,
        maxLines = 3,
        keyboardOptions =
          KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        shape = MaterialTheme.shapes.medium,
      )

      AnimatedVisibility(visible = draft.generalError != null) {
        draft.generalError?.let { errorMsg ->
          Card(
            modifier =
              Modifier.fillMaxWidth()
                .semantics(mergeDescendants = true) {}
                .testTag("movement_error_banner"),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = extended.dangerContainer),
            border = BorderStroke(1.dp, extended.danger.copy(alpha = 0.4f)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.Top,
            ) {
              Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = extended.danger,
                modifier = Modifier.padding(top = 2.dp).size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = errorMsg,
                style = MaterialTheme.typography.bodySmall,
                color = extended.danger,
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedButton(
          onClick = onDismiss,
          enabled = !draft.isSubmitting,
          modifier =
            Modifier.weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("movement_cancel_button"),
        ) {
          Text(stringResource(R.string.action_cancel))
        }
        Button(
          onClick = onSubmit,
          enabled = !draft.isSubmitting,
          colors =
            if (mode == MovementSheetMode.SUPPLIER_RETURN) {
              ButtonDefaults.buttonColors(containerColor = extended.danger)
            } else {
              ButtonDefaults.buttonColors()
            },
          modifier =
            Modifier.weight(1.2f)
              .minimumInteractiveComponentSize()
              .testTag("movement_submit_button"),
        ) {
          Text(submitLabel)
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
    }
  }

  if (showSupplierPicker) {
    ActiveSupplierPickerDialog(
      title =
        stringResource(
          if (mode == MovementSheetMode.SUPPLIER_RETURN) {
            R.string.movement_field_return_supplier_label
          } else {
            R.string.movement_field_stock_in_supplier_label
          }
        ),
      suppliers = selectableSuppliers,
      selectedSupplierId = draft.selectedSupplierId,
      onSelectSupplier = onSupplierSelected,
      onDismiss = { showSupplierPicker = false },
    )
  }
}
