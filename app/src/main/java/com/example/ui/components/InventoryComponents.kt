package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.RawMaterialEntity
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.model.VariantStockSummary
import com.example.domain.model.UnitDimension
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.validation.SupplierValidator
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.RawMaterialStockStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatInventoryTimestamp(epochMillis: Long): String {
  val formatter = SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault())
  return formatter.format(Date(epochMillis))
}

fun dimensionDisplayLabel(dimension: UnitDimension): String {
  return when (dimension) {
    UnitDimension.MASS -> "Mass"
    UnitDimension.VOLUME -> "Volume"
    UnitDimension.PIECE -> "Pieces"
    UnitDimension.PACK -> "Packs"
    UnitDimension.TIN -> "Tins"
  }
}

@Composable
fun RawMaterialStockBadge(
  status: RawMaterialStockStatus,
  modifier: Modifier = Modifier,
) {
  val (label, tone) =
    when (status) {
      RawMaterialStockStatus.HEALTHY -> stringResource(R.string.raw_material_status_in_stock) to BadgeTone.SUCCESS
      RawMaterialStockStatus.LOW_STOCK -> stringResource(R.string.raw_material_status_low_stock) to BadgeTone.WARNING
      RawMaterialStockStatus.OUT_OF_STOCK -> stringResource(R.string.raw_material_status_out_of_stock) to BadgeTone.DANGER
      RawMaterialStockStatus.ARCHIVED -> stringResource(R.string.status_archived) to BadgeTone.NEUTRAL
    }
  StatusBadge(
    label = label,
    tone = tone,
    modifier = modifier.semantics(mergeDescendants = true) {},
  )
}

@Composable
fun RawMaterialMetricColumn(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
  valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
  Column(
    modifier = modifier.semantics(mergeDescendants = true) {}.padding(horizontal = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = value,
      style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
      color = valueColor,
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
fun InventoryFinishedGoodsPreviewCard(
  finishedGoods: List<VariantStockSummary>,
  physicalTotal: Int,
  reservedTotal: Int,
  availableTotal: Int,
  modifier: Modifier = Modifier,
) {
  val extended = KekBatikThemeTokens.extended

  Card(
    modifier = modifier.fillMaxWidth().testTag("inventory_finished_goods_preview_card"),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, extended.cardBorder),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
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
            imageVector = Icons.Filled.Cake,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.inventory_fg_preview_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        StatusBadge(
          label = stringResource(R.string.inventory_future_module_badge),
          tone = BadgeTone.GOLD,
        )
      }

      if (finishedGoods.isEmpty()) {
        Text(
          text = stringResource(R.string.inventory_fg_preview_empty),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.testTag("inventory_fg_preview_empty_text"),
        )
      } else {
        SurfaceInfoRow(
          label = stringResource(R.string.inventory_fg_preview_skus),
          value = finishedGoods.size.toString(),
        )
        SurfaceInfoRow(
          label = stringResource(R.string.inventory_fg_preview_physical),
          value = "$physicalTotal units",
        )
        SurfaceInfoRow(
          label = stringResource(R.string.inventory_fg_preview_reserved),
          value = "$reservedTotal units",
        )
        SurfaceInfoRow(
          label = stringResource(R.string.inventory_fg_preview_available),
          value = "$availableTotal units",
          valueColor = if (availableTotal > 0) extended.success else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = stringResource(R.string.inventory_fg_preview_footer),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
fun InventoryWastagePreviewCard(
  wastageCount: Int,
  totalWastageLossFormatted: String,
  modifier: Modifier = Modifier,
) {
  val extended = KekBatikThemeTokens.extended

  Card(
    modifier = modifier.fillMaxWidth().testTag("inventory_wastage_preview_card"),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, extended.cardBorder),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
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
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.inventory_wastage_preview_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        StatusBadge(
          label = stringResource(R.string.inventory_future_module_badge),
          tone = BadgeTone.GOLD,
        )
      }

      if (wastageCount == 0) {
        Text(
          text = stringResource(R.string.inventory_wastage_preview_empty),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.testTag("inventory_wastage_preview_empty_text"),
        )
      } else {
        SurfaceInfoRow(
          label = stringResource(R.string.inventory_wastage_preview_entries),
          value = wastageCount.toString(),
        )
        SurfaceInfoRow(
          label = stringResource(R.string.inventory_wastage_preview_loss),
          value = totalWastageLossFormatted,
          valueColor = extended.danger,
        )
        Text(
          text = stringResource(R.string.inventory_wastage_preview_footer),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
fun ActiveSupplierPickerDialog(
  title: String,
  suppliers: List<SupplierEntity>,
  selectedSupplierId: Long?,
  onSelectSupplier: (Long?) -> Unit,
  onDismiss: () -> Unit,
) {
  var searchText by remember { mutableStateOf("") }
  val filteredSuppliers =
    remember(suppliers, searchText) {
      val trimmed = searchText.trim().lowercase(Locale.ROOT)
      if (trimmed.isEmpty()) suppliers
      else {
        suppliers.filter { supplier ->
          supplier.name.lowercase(Locale.ROOT).contains(trimmed) ||
            supplier.contactPerson?.lowercase(Locale.ROOT)?.contains(trimmed) == true ||
            supplier.phone?.lowercase(Locale.ROOT)?.contains(trimmed) == true
        }
      }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Filled.LocalShipping,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = { Text(title) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = searchText,
          onValueChange = { searchText = it },
          modifier = Modifier.fillMaxWidth().testTag("supplier_picker_search_input"),
          placeholder = { Text(stringResource(R.string.raw_material_supplier_search_placeholder)) },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          shape = MaterialTheme.shapes.medium,
        )

        Column(
          modifier =
            Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(
            color =
              if (selectedSupplierId == null) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            shape = MaterialTheme.shapes.small,
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable {
                  onSelectSupplier(null)
                  onDismiss()
                }
                .testTag("supplier_picker_none"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(R.string.raw_material_supplier_none),
                style = MaterialTheme.typography.bodyMedium,
              )
              if (selectedSupplierId == null) {
                Icon(
                  imageVector = Icons.Filled.Check,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }

          if (filteredSuppliers.isEmpty()) {
            Text(
              text = stringResource(R.string.raw_material_supplier_picker_empty),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 8.dp),
            )
          } else {
            filteredSuppliers.forEach { supplier ->
              val isSelected = supplier.id == selectedSupplierId
              val displayPhone =
                if (SupplierValidator.isValidStrictE164(supplier.phone)) {
                  PhoneNumberNormalizer.formatForDisplay(supplier.phone)
                } else {
                  supplier.phone.orEmpty()
                }
              Surface(
                color =
                  if (isSelected) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                shape = MaterialTheme.shapes.small,
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable {
                      onSelectSupplier(supplier.id)
                      onDismiss()
                    }
                    .testTag("supplier_picker_option_${supplier.id}"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = supplier.name,
                      style = MaterialTheme.typography.titleSmall,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    if (displayPhone.isNotBlank()) {
                      Text(
                        text = displayPhone,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  if (isSelected) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                      imageVector = Icons.Filled.Check,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
fun DuplicateRawMaterialWarningDialog(
  matches: List<RawMaterialEntity>,
  onViewExisting: (Long) -> Unit,
  onKeepEditing: () -> Unit,
  onSaveAnyway: () -> Unit,
) {
  val extended = KekBatikThemeTokens.extended

  AlertDialog(
    onDismissRequest = onKeepEditing,
    icon = {
      Icon(
        imageVector = Icons.Filled.Warning,
        contentDescription = null,
        tint = extended.warning,
      )
    },
    title = { Text(stringResource(R.string.raw_material_duplicate_dialog_title)) },
    text = {
      Column(
        modifier =
          Modifier.fillMaxWidth().heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = stringResource(R.string.raw_material_duplicate_dialog_message),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        matches.forEach { existing ->
          Card(
            modifier =
              Modifier.fillMaxWidth().testTag("raw_material_duplicate_card_${existing.id}"),
            shape = MaterialTheme.shapes.small,
            colors =
              CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
              ),
            border = BorderStroke(1.dp, extended.cardBorder),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = existing.name,
                  style = MaterialTheme.typography.titleSmall,
                  modifier = Modifier.weight(1f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.width(6.dp))
                StatusBadge(
                  label =
                    stringResource(
                      if (existing.isActive) R.string.status_active
                      else R.string.status_archived
                    ),
                  tone = if (existing.isActive) BadgeTone.SUCCESS else BadgeTone.NEUTRAL,
                )
              }
              Text(
                text = "Unit: ${existing.displayUnit.symbol} • ${dimensionDisplayLabel(existing.dimension)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              TextButton(
                onClick = { onViewExisting(existing.id) },
                modifier =
                  Modifier.align(Alignment.End)
                    .minimumInteractiveComponentSize()
                    .testTag("raw_material_duplicate_view_${existing.id}"),
              ) {
                Text(stringResource(R.string.customer_duplicate_view_existing))
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onSaveAnyway,
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .testTag("raw_material_duplicate_save_anyway_button"),
      ) {
        Text(stringResource(R.string.customer_duplicate_save_anyway))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onKeepEditing,
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .testTag("raw_material_duplicate_keep_editing_button"),
      ) {
        Text(stringResource(R.string.customer_duplicate_keep_editing))
      }
    },
  )
}
