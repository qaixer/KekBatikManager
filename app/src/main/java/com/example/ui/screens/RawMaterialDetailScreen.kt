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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RawMaterialStockBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.StockMovementBottomSheet
import com.example.ui.components.SurfaceInfoRow
import com.example.ui.components.dimensionDisplayLabel
import com.example.ui.components.formatInventoryTimestamp
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.MovementSheetMode
import com.example.ui.viewmodel.RawMaterialDetailViewModel
import com.example.ui.viewmodel.RawMaterialMovementItemUi
import com.example.ui.viewmodel.RawMaterialStockStatus

@Composable
fun RawMaterialDetailScreen(
  viewModel: RawMaterialDetailViewModel,
  onEditMaterialClick: (Long) -> Unit,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = KekBatikThemeTokens.extended
  val snackbarHostState = remember { SnackbarHostState() }
  var showArchiveDialog by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(state.feedbackMessage) {
    val msg = state.feedbackMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearFeedback()
  }

  Box(modifier = modifier.fillMaxSize()) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      when {
        state.isLoading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }

        state.material == null -> {
          Column(
            modifier =
              Modifier.fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(16.dp)
                .testTag("raw_material_not_found_container"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            EmptyStateCard(
              icon = Icons.Filled.Inventory2,
              title = stringResource(R.string.raw_material_not_found_title),
              message = stringResource(R.string.raw_material_not_found_message),
              testTag = "raw_material_not_found_state",
            )
            OutlinedButton(
              onClick = onNavigateBack,
              modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
            ) {
              Text(stringResource(R.string.action_back))
            }
          }
        }

        else -> {
          val material = state.material!!
          val onHandColor =
            when (state.stockStatus) {
              RawMaterialStockStatus.OUT_OF_STOCK -> extended.danger
              RawMaterialStockStatus.LOW_STOCK -> extended.warning
              RawMaterialStockStatus.HEALTHY -> extended.success
              RawMaterialStockStatus.ARCHIVED -> MaterialTheme.colorScheme.onSurfaceVariant
            }

          LazyColumn(
            modifier =
              Modifier.fillMaxSize()
                .widthIn(max = 840.dp)
                .testTag("raw_material_detail_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            // Stock Hero Card
            item {
              Card(
                modifier = Modifier.fillMaxWidth().testTag("raw_material_detail_header_card"),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, extended.cardBorder),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(18.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                  ) {
                    Column(
                      modifier = Modifier.weight(1f),
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Text(
                        text = material.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("raw_material_detail_name"),
                      )
                      if (!material.category.isNullOrBlank()) {
                        Surface(
                          color = MaterialTheme.colorScheme.secondaryContainer,
                          shape = MaterialTheme.shapes.extraSmall,
                        ) {
                          Text(
                            text = material.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                          )
                        }
                      }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    RawMaterialStockBadge(
                      status = state.stockStatus,
                      modifier = Modifier.testTag("raw_material_detail_status_badge"),
                    )
                  }

                  HorizontalDivider(color = extended.cardBorder)

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                  ) {
                    Column {
                      Text(
                        text = stringResource(R.string.raw_material_detail_on_hand_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      Text(
                        text = state.onHandFormatted,
                        style =
                          MaterialTheme.typography.displaySmall.copy(
                            fontFeatureSettings = "tnum"
                          ),
                        color = onHandColor,
                        modifier = Modifier.testTag("raw_material_detail_on_hand"),
                      )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                      Text(
                        text = stringResource(R.string.raw_material_detail_threshold_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      Text(
                        text = state.thresholdFormatted,
                        style =
                          MaterialTheme.typography.titleMedium.copy(
                            fontFeatureSettings = "tnum"
                          ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("raw_material_detail_threshold"),
                      )
                    }
                  }

                  HorizontalDivider(color = extended.cardBorder)

                  SurfaceInfoRow(
                    label = stringResource(R.string.raw_material_detail_unit_dimension),
                    value =
                      "${material.displayUnit.symbol} (${dimensionDisplayLabel(material.dimension)})",
                  )
                  SurfaceInfoRow(
                    label = stringResource(R.string.raw_material_detail_ref_cost),
                    value = state.referenceCostFormatted,
                  )
                  SurfaceInfoRow(
                    label = stringResource(R.string.raw_material_detail_supplier),
                    value =
                      material.defaultSupplierName
                        ?: stringResource(R.string.raw_material_supplier_none),
                  )
                }
              }
            }

            // Movement & Edit Actions
            item {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!material.isActive) {
                  Card(
                    modifier = Modifier.fillMaxWidth().testTag("raw_material_archived_notice"),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = extended.warningContainer),
                  ) {
                    Text(
                      text = stringResource(R.string.raw_material_archived_notice),
                      style = MaterialTheme.typography.bodySmall,
                      color = extended.warning,
                      modifier = Modifier.padding(12.dp),
                    )
                  }
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Button(
                    onClick = { viewModel.openMovementSheet(MovementSheetMode.STOCK_IN) },
                    enabled = material.isActive,
                    modifier =
                      Modifier.weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("raw_material_action_stock_in"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.AddCircleOutline,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = stringResource(R.string.raw_material_action_stock_in),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }

                  OutlinedButton(
                    onClick = { viewModel.openMovementSheet(MovementSheetMode.ADJUSTMENT) },
                    enabled = material.isActive,
                    modifier =
                      Modifier.weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("raw_material_action_adjust"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Tune,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = stringResource(R.string.raw_material_action_adjust),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedButton(
                    onClick = { viewModel.openMovementSheet(MovementSheetMode.SUPPLIER_RETURN) },
                    enabled = material.isActive,
                    colors =
                      ButtonDefaults.outlinedButtonColors(
                        contentColor =
                          if (material.isActive) extended.danger
                          else MaterialTheme.colorScheme.onSurfaceVariant
                      ),
                    modifier =
                      Modifier.weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("raw_material_action_supplier_return"),
                  ) {
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.Undo,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = stringResource(R.string.raw_material_action_supplier_return),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }

                  OutlinedButton(
                    onClick = { onEditMaterialClick(material.rawMaterialId) },
                    modifier =
                      Modifier.weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("raw_material_detail_edit_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Edit,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = stringResource(R.string.action_edit),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }

            // Stock Movement Ledger History
            item {
              SectionHeader(
                title =
                  stringResource(
                    R.string.raw_material_movement_history_title,
                    state.movements.size,
                  ),
                modifier = Modifier.padding(top = 4.dp).testTag("raw_material_movement_history_header"),
              )
            }

            if (state.movements.isEmpty()) {
              item {
                EmptyStateCard(
                  icon = Icons.Filled.History,
                  title = stringResource(R.string.raw_material_movements_empty_title),
                  message = stringResource(R.string.raw_material_movements_empty_message),
                  testTag = "raw_material_movements_empty",
                )
              }
            } else {
              items(items = state.movements, key = { it.id }) { movement ->
                RawMaterialMovementCard(movement = movement)
              }
            }

            // Archive / Restore Lifecycle Section
            item {
              if (material.isActive) {
                OutlinedButton(
                  onClick = { showArchiveDialog = true },
                  enabled = !state.isProcessingLifecycle,
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.danger),
                  border = BorderStroke(1.dp, extended.danger.copy(alpha = 0.6f)),
                  modifier =
                    Modifier.fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .testTag("raw_material_detail_archive_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Archive,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(stringResource(R.string.raw_material_action_archive))
                }
              } else {
                Button(
                  onClick = viewModel::restoreMaterial,
                  enabled = !state.isProcessingLifecycle,
                  modifier =
                    Modifier.fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .testTag("raw_material_detail_restore_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Restore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(stringResource(R.string.raw_material_action_restore))
                }
              }
            }

            item {
              Spacer(
                modifier = Modifier.height(72.dp).testTag("raw_material_detail_bottom_spacer")
              )
            }
          }
        }
      }
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
    )
  }

  val material = state.material
  val sheetMode = state.activeSheet
  if (sheetMode != null && material != null) {
    StockMovementBottomSheet(
      mode = sheetMode,
      materialName = material.name,
      availableFormatted = state.onHandFormatted,
      compatibleUnits = state.compatibleUnits,
      selectableSuppliers = state.selectableSuppliers,
      draft = state.movementDraft,
      onQuantityChange = viewModel::onDraftQuantityChange,
      onUnitSelected = viewModel::onDraftUnitSelected,
      onAdjustmentDirectionChange = viewModel::onDraftAdjustmentDirectionChange,
      onCostChange = viewModel::onDraftCostChange,
      onSupplierSelected = viewModel::onDraftSupplierSelected,
      onNotesChange = viewModel::onDraftNotesChange,
      onSubmit = viewModel::submitMovement,
      onDismiss = viewModel::dismissMovementSheet,
    )
  }

  if (showArchiveDialog && material != null) {
    AlertDialog(
      onDismissRequest = { showArchiveDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Filled.Archive,
          contentDescription = null,
          tint = extended.danger,
        )
      },
      title = { Text(stringResource(R.string.archive_raw_material_dialog_title)) },
      text = {
        Text(stringResource(R.string.archive_raw_material_dialog_message, material.name))
      },
      confirmButton = {
        Button(
          onClick = {
            showArchiveDialog = false
            viewModel.archiveMaterial()
          },
          colors = ButtonDefaults.buttonColors(containerColor = extended.danger),
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .testTag("archive_raw_material_confirm_button"),
        ) {
          Text(stringResource(R.string.action_archive))
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showArchiveDialog = false },
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }
}

@Composable
private fun RawMaterialMovementCard(
  movement: RawMaterialMovementItemUi,
  modifier: Modifier = Modifier,
) {
  val extended = KekBatikThemeTokens.extended
  val isInbound = movement.signedQuantityDisplay.startsWith("+")
  val qtyColor = if (isInbound) extended.success else extended.danger

  Card(
    modifier =
      modifier.fillMaxWidth().testTag("raw_material_movement_item_${movement.id}"),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, extended.cardBorder),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        StatusBadge(
          label = movement.titleLabel,
          tone = movement.badgeTone,
          modifier = Modifier.testTag("raw_material_movement_type_${movement.id}"),
        )
        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = movement.signedQuantityDisplay,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            color = qtyColor,
            modifier = Modifier.testTag("raw_material_movement_qty_${movement.id}"),
          )
          if (movement.baseDeltaDisplay != null) {
            Text(
              text = "(${movement.baseDeltaDisplay})",
              style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = formatInventoryTimestamp(movement.createdAt),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (movement.costFormatted != null) {
          Text(
            text = movement.costFormatted,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }

      if (!movement.supplierAttributionLabel.isNullOrBlank()) {
        Text(
          text = movement.supplierAttributionLabel,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.testTag("raw_material_movement_supplier_${movement.id}"),
        )
      }

      if (!movement.notes.isNullOrBlank()) {
        Text(
          text = movement.notes,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.testTag("raw_material_movement_notes_${movement.id}"),
        )
      }
    }
  }
}
