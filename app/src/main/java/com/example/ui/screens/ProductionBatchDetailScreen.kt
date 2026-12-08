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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.ProductionBatchStatus
import com.example.domain.model.WastageTargetType
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.UnitConverter
import com.example.ui.components.BadgeTone
import com.example.ui.components.CancelBatchConfirmDialog
import com.example.ui.components.CompleteProductionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProductionMethodBadge
import com.example.ui.components.ProductionStatusBadge
import com.example.ui.components.RecordWastageDialog
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.SurfaceInfoRow
import com.example.ui.components.TotalLossCancelDialog
import com.example.ui.components.formatProductionDateTime
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.ProductionBatchDetailViewModel

@Composable
fun ProductionBatchDetailScreen(
  viewModel: ProductionBatchDetailViewModel,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = KekBatikThemeTokens.extended

  if (state.notFound) {
    Box(modifier = modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.TopCenter) {
      EmptyStateCard(
        icon = Icons.Filled.BakeryDining,
        title = stringResource(R.string.batch_not_found_title),
        message = stringResource(R.string.batch_not_found_message),
        testTag = "batch_detail_not_found",
      )
    }
    return
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).testTag("batch_detail_list"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      state.feedbackMessage?.let { msg ->
        item(key = "feedback_banner") {
          Surface(
            color = extended.successContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().testTag("batch_detail_feedback"),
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
            modifier = Modifier.fillMaxWidth().testTag("batch_detail_error"),
          ) {
            Text(text = msg, color = extended.danger, modifier = Modifier.padding(12.dp))
          }
        }
      }

      // Header & Summary Card
      item(key = "header_card") {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, extended.cardBorder),
          modifier = Modifier.fillMaxWidth().testTag("batch_header_card"),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = state.batchCode,
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
              )
              ProductionStatusBadge(
                status = state.status,
                isTotalLossCancelled = state.isTotalLossCancelled,
                modifier = Modifier.testTag("batch_detail_status_badge"),
              )
            }

            Text(
              text = "${state.productName} — ${state.variantName}",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.primary,
            )

            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              ProductionMethodBadge(method = state.productionMethod)
              val recipeText =
                if (state.recipeName != null && state.recipeVersionNumber != null) {
                  "${state.recipeName} (v${state.recipeVersionNumber})"
                } else {
                  "Manual Material Inputs"
                }
              StatusBadge(label = recipeText, tone = BadgeTone.NEUTRAL)
            }

            HorizontalDivider(color = extended.cardBorder)

            SurfaceInfoRow(label = "Planned Quantity", value = "${state.plannedUnits} units")
            SurfaceInfoRow(
              label = "Actual Output",
              value = "${state.actualUnitsProduced} units",
              valueColor =
                if (state.status == ProductionBatchStatus.COMPLETED) extended.success
                else MaterialTheme.colorScheme.onSurface,
            )
            if (state.totalProductionCostSen > 0L) {
              SurfaceInfoRow(
                label = "Total Production Cost",
                value = MoneyFormatter.formatSen(state.totalProductionCostSen),
              )
              SurfaceInfoRow(
                label = "Actual Unit Cost",
                value = MoneyFormatter.formatSen(state.unitProductionCostSen),
                valueColor = MaterialTheme.colorScheme.primary,
              )
            }
            SurfaceInfoRow(label = "Created", value = formatProductionDateTime(state.createdAt))
            state.startedAt?.let {
              SurfaceInfoRow(label = "Started", value = formatProductionDateTime(it))
            }
            state.completedAt?.let {
              SurfaceInfoRow(label = "Completed", value = formatProductionDateTime(it))
            }
            state.notes?.let { notes ->
              HorizontalDivider(color = extended.cardBorder)
              Text(
                text = "Notes",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = notes,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("batch_detail_notes"),
              )
            }
          }
        }
      }

      // Lifecycle Action Controls
      item(key = "actions_card") {
        Card(
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, extended.cardBorder),
          modifier = Modifier.fillMaxWidth().testTag("batch_actions_card"),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (state.canStart) {
              Button(
                onClick = viewModel::startBatch,
                enabled = !state.isStarting,
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("batch_start_button"),
              ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.batch_action_start))
              }
            }

            if (state.canComplete) {
              Button(
                onClick = viewModel::openCompleteSheet,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = extended.success,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                  ),
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("batch_complete_button"),
              ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.batch_action_complete))
              }
            }

            if (state.canRecordRawWastage || state.canRecordFinishedWastage) {
              OutlinedButton(
                onClick = { viewModel.openWastageSheet() },
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("batch_record_wastage_button"),
              ) {
                Icon(Icons.Filled.ReportProblem, contentDescription = null, tint = extended.warning)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.batch_action_record_wastage))
              }
            }

            if (state.canRecordTotalLossCancel) {
              OutlinedButton(
                onClick = viewModel::openTotalLossSheet,
                border = BorderStroke(1.dp, extended.danger.copy(alpha = 0.6f)),
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("batch_total_loss_button"),
              ) {
                Icon(Icons.Filled.ReportProblem, contentDescription = null, tint = extended.danger)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.batch_action_total_loss),
                  color = extended.danger,
                )
              }
            }

            if (state.canCancel) {
              OutlinedButton(
                onClick = viewModel::openCancelDialog,
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("batch_cancel_button"),
              ) {
                Icon(Icons.Filled.Cancel, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.batch_action_cancel))
              }
            }

            if (state.status == ProductionBatchStatus.CANCELLED) {
              Text(
                text =
                  if (state.isTotalLossCancelled) {
                    "This batch was cancelled as a total loss. Wasted raw materials are recorded in the ledger and audit history below."
                  } else {
                    "This batch is cancelled. No production output was credited."
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("batch_cancelled_notice"),
              )
            }
          }
        }
      }

      // Material Usage Section
      item(key = "materials_header") {
        SectionHeader(
          title = stringResource(R.string.batch_section_materials, state.materialUsages.size)
        )
      }

      if (state.materialUsages.isEmpty()) {
        item(key = "materials_empty") {
          EmptyStateCard(
            icon = Icons.Filled.BakeryDining,
            title = "No raw material inputs recorded",
            message = "This batch has no raw material inputs and cannot be completed.",
            testTag = "batch_materials_empty",
          )
        }
      } else {
        items(state.materialUsages, key = { "usage_${it.usageId}" }) { usage ->
          Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, extended.cardBorder),
            modifier = Modifier.fillMaxWidth().testTag("batch_usage_row_${usage.rawMaterialId}"),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(text = usage.materialName, style = MaterialTheme.typography.titleSmall)
                if (usage.totalCostSen > 0L) {
                  Text(
                    text = MoneyFormatter.formatSen(usage.totalCostSen),
                    style =
                      MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                      ),
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text =
                    "Planned: ${UnitConverter.formatBaseQuantity(usage.plannedQuantityBase, usage.unitSnapshot)}",
                  style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text =
                    "Actual: ${UnitConverter.formatBaseQuantity(usage.actualQuantityUsedBase, usage.unitSnapshot)}",
                  style =
                    MaterialTheme.typography.bodySmall.copy(
                      fontWeight = FontWeight.Medium,
                      fontFeatureSettings = "tnum",
                    ),
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              Text(
                text =
                  "Live on-hand: ${UnitConverter.formatBaseQuantity(usage.liveOnHandBase, usage.displayUnit)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Linked Stock Movements
      val totalMovements = state.rawMovements.size + state.finishedMovements.size
      item(key = "movements_header") {
        SectionHeader(title = stringResource(R.string.batch_section_movements, totalMovements))
      }

      if (totalMovements == 0) {
        item(key = "movements_empty") {
          Text(
            text = "No stock movements posted for this batch yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        items(state.finishedMovements, key = { "fg_mov_${it.id}" }) { fg ->
          Card(
            shape = MaterialTheme.shapes.small,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, extended.cardBorder),
            modifier = Modifier.fillMaxWidth().testTag("batch_fg_movement_${fg.id}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = fg.movementType.name.replace('_', ' '),
                  style = MaterialTheme.typography.labelLarge,
                )
                Text(
                  text = "${state.productName} — ${state.variantName}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              val sign = if (fg.quantityDelta > 0) "+" else ""
              Text(
                text = "$sign${fg.quantityDelta} units",
                style =
                  MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = if (fg.quantityDelta > 0) extended.success else extended.danger,
              )
            }
          }
        }

        items(state.rawMovements, key = { "raw_mov_${it.id}" }) { raw ->
          val matName = state.materialNamesById[raw.rawMaterialId] ?: "Material #${raw.rawMaterialId}"
          Card(
            shape = MaterialTheme.shapes.small,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, extended.cardBorder),
            modifier = Modifier.fillMaxWidth().testTag("batch_raw_movement_${raw.id}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "${raw.movementType.name.replace('_', ' ')} • $matName",
                  style = MaterialTheme.typography.labelLarge,
                )
                raw.notes?.let { note ->
                  Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = "-${raw.inputQuantityDisplay}",
                  style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                  color = extended.danger,
                )
                if (raw.totalCostSen > 0L) {
                  Text(
                    text = MoneyFormatter.formatSen(raw.totalCostSen),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }

      // Batch Wastage History
      item(key = "wastage_header") {
        SectionHeader(
          title = stringResource(R.string.batch_section_wastage, state.wastageRecords.size)
        )
      }

      if (state.wastageRecords.isEmpty()) {
        item(key = "wastage_empty") {
          Text(
            text = "No wastage records linked to this batch.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        items(state.wastageRecords, key = { "wastage_${it.id}" }) { record ->
          val targetLabel =
            if (record.targetType == WastageTargetType.RAW_MATERIAL) {
              val matName =
                record.rawMaterialId?.let { state.materialNamesById[it] } ?: "Raw Material"
              "Raw Material • $matName"
            } else {
              "Finished Goods (Audit Link) • ${state.variantName}"
            }
          Card(
            shape = MaterialTheme.shapes.small,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, extended.danger.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().testTag("batch_wastage_record_${record.id}"),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(text = targetLabel, style = MaterialTheme.typography.titleSmall)
                Text(
                  text = MoneyFormatter.formatSen(record.estimatedLossSen),
                  style =
                    MaterialTheme.typography.labelLarge.copy(
                      fontWeight = FontWeight.SemiBold,
                      fontFeatureSettings = "tnum",
                    ),
                  color = extended.danger,
                )
              }
              Text(text = record.reason, style = MaterialTheme.typography.bodySmall)
              Text(
                text = formatProductionDateTime(record.recordedAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }

  // Action Dialogs
  CompleteProductionDialog(
    state = state.completeSheet,
    onUpdateActualUnits = viewModel::updateCompleteActualUnits,
    onUpdateMaterialQty = viewModel::updateCompleteMaterialQty,
    onSwitchToTotalLoss = viewModel::switchCompleteToTotalLoss,
    onConfirm = viewModel::confirmCompleteBatch,
    onDismiss = viewModel::dismissCompleteSheet,
  )

  TotalLossCancelDialog(
    state = state.totalLossSheet,
    onUpdateMaterialLossQty = viewModel::updateTotalLossMaterialQty,
    onSelectReason = viewModel::selectTotalLossReason,
    onUpdateReasonNote = viewModel::updateTotalLossReasonNote,
    onConfirm = viewModel::confirmTotalLossCancellation,
    onDismiss = viewModel::dismissTotalLossSheet,
  )

  RecordWastageDialog(
    batchCode = state.batchCode,
    productVariantLabel = "${state.productName} — ${state.variantName}",
    state = state.wastageSheet,
    materialUsages = state.materialUsages,
    compatibleUnits = viewModel.compatibleUnitsForSelectedWastageMaterial(),
    variantFinishedStock = state.variantFinishedStock,
    canRecordRawWastage = state.canRecordRawWastage,
    canRecordFinishedWastage = state.canRecordFinishedWastage,
    onSelectTarget = viewModel::selectWastageTarget,
    onSelectRawMaterial = viewModel::selectWastageRawMaterial,
    onSelectUnit = viewModel::selectWastageUnit,
    onUpdateQuantity = viewModel::updateWastageQuantity,
    onUpdateLossRm = viewModel::updateWastageEstimatedLossRm,
    onSelectReason = viewModel::selectWastageReason,
    onUpdateReasonNote = viewModel::updateWastageReasonNote,
    onConfirm = viewModel::confirmRecordWastage,
    onDismiss = viewModel::dismissWastageSheet,
  )

  CancelBatchConfirmDialog(
    state = state.cancelDialog,
    onUpdateNote = viewModel::updateCancelNote,
    onConfirm = viewModel::confirmCancelBatch,
    onDismiss = viewModel::dismissCancelDialog,
  )
}
