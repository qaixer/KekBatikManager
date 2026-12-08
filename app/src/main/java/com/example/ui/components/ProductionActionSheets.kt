package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.VariantFinishedStockSnapshot
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.WastageTargetType
import com.example.domain.util.UnitConverter
import com.example.domain.validation.WastageReasonOption
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.BatchMaterialUsageUi
import com.example.ui.viewmodel.CancelBatchDialogState
import com.example.ui.viewmodel.CompleteBatchSheetState
import com.example.ui.viewmodel.TotalLossSheetState
import com.example.ui.viewmodel.WastageSheetState

@Composable
fun CompleteProductionDialog(
  state: CompleteBatchSheetState,
  onUpdateActualUnits: (String) -> Unit,
  onUpdateMaterialQty: (Long, String) -> Unit,
  onSwitchToTotalLoss: () -> Unit,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  if (!state.isOpen) return
  val extended = KekBatikThemeTokens.extended

  AlertDialog(
    onDismissRequest = { if (!state.isSubmitting) onDismiss() },
    title = { Text(stringResource(R.string.complete_dialog_title), style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = stringResource(R.string.complete_dialog_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
          value = state.actualUnitsText,
          onValueChange = onUpdateActualUnits,
          label = { Text(stringResource(R.string.complete_field_actual_units)) },
          singleLine = true,
          isError = state.actualUnitsError != null,
          supportingText = state.actualUnitsError?.let { msg -> { Text(msg) } },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.fillMaxWidth().testTag("complete_actual_units_input"),
        )

        if (state.showZeroOutputTotalLossHint) {
          Surface(
            color = extended.warningContainer,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, extended.warning.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("complete_zero_output_guidance"),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "Zero sellable output cannot be marked Completed. Use Total Loss Cancellation to deduct wasted ingredients safely.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              OutlinedButton(
                onClick = onSwitchToTotalLoss,
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("complete_switch_to_total_loss_button"),
              ) {
                Text(stringResource(R.string.complete_action_switch_total_loss))
              }
            }
          }
        }

        HorizontalDivider(color = extended.cardBorder)

        Text(
          text = "Actual Raw Material Consumption",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )

        state.materialInputs.forEach { row ->
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = row.materialName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  "Avail: ${UnitConverter.formatBaseQuantity(row.liveOnHandBase, row.displayUnit)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            OutlinedTextField(
              value = row.actualQtyText,
              onValueChange = { onUpdateMaterialQty(row.rawMaterialId, it) },
              label = {
                Text(
                  "Actual (${row.unit.symbol}) • Planned: ${UnitConverter.formatBaseQuantity(row.plannedQuantityBase, row.unit)}"
                )
              },
              singleLine = true,
              isError = row.errorMessage != null,
              supportingText = row.errorMessage?.let { err -> { Text(err) } },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              modifier = Modifier.fillMaxWidth().testTag("complete_material_qty_${row.rawMaterialId}"),
            )
          }
        }

        state.generalError?.let { errorMsg ->
          Surface(
            color = extended.dangerContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().testTag("complete_error_banner"),
          ) {
            Text(
              text = errorMsg,
              style = MaterialTheme.typography.bodySmall,
              color = extended.danger,
              modifier = Modifier.padding(10.dp),
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        enabled = !state.isSubmitting && state.materialInputs.isNotEmpty(),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("complete_confirm_button"),
      ) {
        Text(if (state.isSubmitting) "Completing..." else stringResource(R.string.complete_action_confirm))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !state.isSubmitting) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
fun TotalLossCancelDialog(
  state: TotalLossSheetState,
  onUpdateMaterialLossQty: (Long, String) -> Unit,
  onSelectReason: (WastageReasonOption) -> Unit,
  onUpdateReasonNote: (String) -> Unit,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  if (!state.isOpen) return
  val extended = KekBatikThemeTokens.extended

  AlertDialog(
    onDismissRequest = { if (!state.isSubmitting) onDismiss() },
    title = { Text(stringResource(R.string.total_loss_dialog_title), style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = stringResource(R.string.total_loss_dialog_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (state.materialInputs.isEmpty()) {
          Text(
            text = "No raw materials are associated with this batch.",
            style = MaterialTheme.typography.bodySmall,
            color = extended.danger,
          )
        } else {
          state.materialInputs.forEach { row ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = row.materialName,
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                  text =
                    "Avail: ${UnitConverter.formatBaseQuantity(row.liveOnHandBase, row.displayUnit)}",
                  style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              OutlinedTextField(
                value = row.lossQtyText,
                onValueChange = { onUpdateMaterialLossQty(row.rawMaterialId, it) },
                label = { Text("Wasted Qty (${row.unit.symbol})") },
                singleLine = true,
                isError = row.errorMessage != null,
                supportingText = row.errorMessage?.let { err -> { Text(err) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().testTag("total_loss_qty_${row.rawMaterialId}"),
              )
            }
          }
        }

        HorizontalDivider(color = extended.cardBorder)

        Text(
          text = stringResource(R.string.wastage_field_reason),
          style = MaterialTheme.typography.labelLarge,
        )
        WastageReasonChipGroup(
          selectedReason = state.selectedReason,
          onSelectReason = onSelectReason,
          testTagPrefix = "total_loss_reason",
        )

        OutlinedTextField(
          value = state.reasonNote,
          onValueChange = onUpdateReasonNote,
          label = { Text(stringResource(R.string.wastage_field_note)) },
          placeholder = { Text(stringResource(R.string.wastage_field_note_placeholder)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("total_loss_note_input"),
        )

        state.generalError?.let { errorMsg ->
          Surface(
            color = extended.dangerContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().testTag("total_loss_error_banner"),
          ) {
            Text(
              text = errorMsg,
              style = MaterialTheme.typography.bodySmall,
              color = extended.danger,
              modifier = Modifier.padding(10.dp),
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        enabled = !state.isSubmitting,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = extended.danger,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("total_loss_confirm_button"),
      ) {
        Text(
          if (state.isSubmitting) "Recording..."
          else stringResource(R.string.total_loss_action_confirm)
        )
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !state.isSubmitting) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordWastageDialog(
  batchCode: String,
  productVariantLabel: String,
  state: WastageSheetState,
  materialUsages: List<BatchMaterialUsageUi>,
  compatibleUnits: List<MeasurementUnit>,
  variantFinishedStock: VariantFinishedStockSnapshot,
  canRecordRawWastage: Boolean,
  canRecordFinishedWastage: Boolean,
  onSelectTarget: (WastageTargetType) -> Unit,
  onSelectRawMaterial: (Long) -> Unit,
  onSelectUnit: (MeasurementUnit) -> Unit,
  onUpdateQuantity: (String) -> Unit,
  onUpdateLossRm: (String) -> Unit,
  onSelectReason: (WastageReasonOption) -> Unit,
  onUpdateReasonNote: (String) -> Unit,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  if (!state.isOpen) return
  val extended = KekBatikThemeTokens.extended

  AlertDialog(
    onDismissRequest = { if (!state.isSubmitting) onDismiss() },
    title = { Text(stringResource(R.string.wastage_dialog_title), style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = state.targetType == WastageTargetType.RAW_MATERIAL,
            onClick = { onSelectTarget(WastageTargetType.RAW_MATERIAL) },
            enabled = canRecordRawWastage,
            label = { Text(stringResource(R.string.wastage_category_raw)) },
            modifier = Modifier.weight(1f).testTag("wastage_tab_raw"),
          )
          FilterChip(
            selected = state.targetType == WastageTargetType.FINISHED_GOOD,
            onClick = { onSelectTarget(WastageTargetType.FINISHED_GOOD) },
            enabled = canRecordFinishedWastage,
            label = { Text(stringResource(R.string.wastage_category_finished)) },
            modifier = Modifier.weight(1f).testTag("wastage_tab_finished"),
          )
        }

        if (!canRecordFinishedWastage) {
          Text(
            text = stringResource(R.string.wastage_finished_only_completed_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("wastage_finished_disabled_hint"),
          )
        }

        if (state.targetType == WastageTargetType.RAW_MATERIAL) {
          Text(
            text = "Batch Raw Material",
            style = MaterialTheme.typography.labelLarge,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            materialUsages.forEach { usage ->
              FilterChip(
                selected = state.selectedRawMaterialId == usage.rawMaterialId,
                onClick = { onSelectRawMaterial(usage.rawMaterialId) },
                label = { Text(usage.materialName) },
                modifier = Modifier.testTag("wastage_raw_material_${usage.rawMaterialId}"),
              )
            }
          }
          val selectedUsage = materialUsages.firstOrNull { it.rawMaterialId == state.selectedRawMaterialId }
          if (selectedUsage != null) {
            Text(
              text =
                "Live available stock: ${UnitConverter.formatBaseQuantity(selectedUsage.liveOnHandBase, selectedUsage.displayUnit)}",
              style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          if (compatibleUnits.size > 1) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              compatibleUnits.forEach { unit ->
                FilterChip(
                  selected = state.selectedUnit == unit,
                  onClick = { onSelectUnit(unit) },
                  label = { Text(unit.symbol) },
                  modifier = Modifier.testTag("wastage_unit_${unit.name.lowercase()}"),
                )
              }
            }
          }

          OutlinedTextField(
            value = state.quantityText,
            onValueChange = onUpdateQuantity,
            label = { Text("Wasted Quantity (${state.selectedUnit.symbol}) *") },
            singleLine = true,
            isError = state.quantityError != null,
            supportingText = state.quantityError?.let { err -> { Text(err) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("wastage_qty_input"),
          )
        } else {
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, extended.cardBorder),
            modifier = Modifier.fillMaxWidth().testTag("wastage_finished_stock_info"),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = productVariantLabel,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  "Variant unreserved available stock: ${variantFinishedStock.availableUnits} units " +
                    "(Physical: ${variantFinishedStock.physicalUnits} • Reserved: ${variantFinishedStock.reservedUnits})",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.wastage_finished_audit_notice, batchCode),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          OutlinedTextField(
            value = state.quantityText,
            onValueChange = onUpdateQuantity,
            label = { Text("Wasted Units *") },
            singleLine = true,
            isError = state.quantityError != null,
            supportingText = state.quantityError?.let { err -> { Text(err) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().testTag("wastage_qty_input"),
          )
        }

        OutlinedTextField(
          value = state.estimatedLossRmText,
          onValueChange = onUpdateLossRm,
          label = { Text(stringResource(R.string.wastage_field_loss_rm)) },
          prefix = { Text("RM ") },
          singleLine = true,
          isError = state.lossError != null,
          supportingText = state.lossError?.let { err -> { Text(err) } },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("wastage_loss_input"),
        )

        Text(
          text = stringResource(R.string.wastage_field_reason),
          style = MaterialTheme.typography.labelLarge,
        )
        WastageReasonChipGroup(
          selectedReason = state.selectedReason,
          onSelectReason = onSelectReason,
          testTagPrefix = "wastage_reason",
        )

        OutlinedTextField(
          value = state.reasonNote,
          onValueChange = onUpdateReasonNote,
          label = { Text(stringResource(R.string.wastage_field_note)) },
          placeholder = { Text(stringResource(R.string.wastage_field_note_placeholder)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("wastage_note_input"),
        )

        state.generalError?.let { errorMsg ->
          Surface(
            color = extended.dangerContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().testTag("wastage_error_banner"),
          ) {
            Text(
              text = errorMsg,
              style = MaterialTheme.typography.bodySmall,
              color = extended.danger,
              modifier = Modifier.padding(10.dp),
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        enabled = !state.isSubmitting,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("wastage_confirm_button"),
      ) {
        Text(
          if (state.isSubmitting) "Saving..." else stringResource(R.string.wastage_action_confirm)
        )
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        enabled = !state.isSubmitting,
        modifier = Modifier.testTag("wastage_dismiss_button"),
      ) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
fun CancelBatchConfirmDialog(
  state: CancelBatchDialogState,
  onUpdateNote: (String) -> Unit,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  if (!state.isOpen) return
  AlertDialog(
    onDismissRequest = { if (!state.isSubmitting) onDismiss() },
    title = { Text(stringResource(R.string.cancel_batch_dialog_title), style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = stringResource(R.string.cancel_batch_dialog_message),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = state.note,
          onValueChange = onUpdateNote,
          label = { Text("Cancellation Note (Optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("cancel_batch_note_input"),
        )
        state.errorMessage?.let { err ->
          Text(text = err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        enabled = !state.isSubmitting,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("cancel_batch_confirm_button"),
      ) {
        Text(stringResource(R.string.cancel_batch_action_confirm))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !state.isSubmitting) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}
