package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.model.RawMaterialListProjection
import com.example.domain.model.ProductionBatchStatus
import com.example.domain.model.ProductionMethod
import com.example.domain.util.MoneyFormatter
import com.example.domain.util.UnitConverter
import com.example.domain.validation.MaterialRequirementItem
import com.example.domain.validation.WastageReasonOption
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.EligibleOrderOption
import com.example.ui.viewmodel.SelectableRecipeVersionOption
import com.example.ui.viewmodel.SelectableVariantOption
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProductionStatusBadge(
  status: ProductionBatchStatus,
  isTotalLossCancelled: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val (label, tone) =
    when {
      status == ProductionBatchStatus.CANCELLED && isTotalLossCancelled ->
        stringResource(R.string.batch_status_cancelled_total_loss) to BadgeTone.DANGER
      status == ProductionBatchStatus.PLANNED ->
        stringResource(R.string.batch_status_planned) to BadgeTone.NEUTRAL
      status == ProductionBatchStatus.IN_PROGRESS ->
        stringResource(R.string.batch_status_in_progress) to BadgeTone.WARNING
      status == ProductionBatchStatus.COMPLETED ->
        stringResource(R.string.batch_status_completed) to BadgeTone.SUCCESS
      else -> stringResource(R.string.batch_status_cancelled) to BadgeTone.NEUTRAL
    }
  StatusBadge(
    label = label,
    tone = tone,
    modifier = modifier.semantics(mergeDescendants = true) {},
  )
}

@Composable
fun ProductionMethodBadge(
  method: ProductionMethod,
  modifier: Modifier = Modifier,
) {
  val (label, tone) =
    when (method) {
      ProductionMethod.READY_STOCK ->
        stringResource(R.string.batch_method_ready_stock) to BadgeTone.GOLD
      ProductionMethod.MADE_TO_ORDER ->
        stringResource(R.string.batch_method_made_to_order) to BadgeTone.NEUTRAL
    }
  StatusBadge(
    label = label,
    tone = tone,
    modifier = modifier.semantics(mergeDescendants = true) {},
  )
}

@Composable
fun MaterialAvailabilityRow(
  item: MaterialRequirementItem,
  modifier: Modifier = Modifier,
) {
  val extended = KekBatikThemeTokens.extended
  Surface(
    modifier = modifier.fillMaxWidth().testTag("stage_a_material_row_${item.rawMaterialId}"),
    shape = MaterialTheme.shapes.small,
    color =
      if (item.isSufficient) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
      else extended.dangerContainer.copy(alpha = 0.45f),
    border =
      BorderStroke(
        1.dp,
        if (item.isSufficient) extended.cardBorder else extended.danger.copy(alpha = 0.4f),
      ),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = item.materialName,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(8.dp))
        StatusBadge(
          label =
            if (item.isSufficient) {
              "Sufficient"
            } else {
              "Short ${UnitConverter.formatBaseQuantity(item.shortageBase, item.displayUnit)}"
            },
          tone = if (item.isSufficient) BadgeTone.SUCCESS else BadgeTone.DANGER,
        )
      }
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Req: ${UnitConverter.formatBaseQuantity(item.requiredBase, item.displayUnit)}",
          style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "Avail: ${UnitConverter.formatBaseQuantity(item.availableBase, item.displayUnit)}",
          style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
          color =
            if (item.isSufficient) MaterialTheme.colorScheme.onSurfaceVariant
            else extended.danger,
        )
        Text(
          text = MoneyFormatter.formatSen(item.estimatedCostSen),
          style =
            MaterialTheme.typography.bodySmall.copy(
              fontWeight = FontWeight.SemiBold,
              fontFeatureSettings = "tnum",
            ),
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WastageReasonChipGroup(
  selectedReason: WastageReasonOption,
  onSelectReason: (WastageReasonOption) -> Unit,
  testTagPrefix: String,
  modifier: Modifier = Modifier,
) {
  FlowRow(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    WastageReasonOption.entries.forEach { option ->
      FilterChip(
        selected = selectedReason == option,
        onClick = { onSelectReason(option) },
        label = { Text(option.label) },
        modifier = Modifier.testTag("${testTagPrefix}_${option.name.lowercase()}"),
      )
    }
  }
}

@Composable
fun VariantPickerDialog(
  title: String,
  variants: List<SelectableVariantOption>,
  selectedVariantId: Long?,
  onSelect: (Long) -> Unit,
  onDismiss: () -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  val filtered =
    remember(variants, searchQuery) {
      val q = searchQuery.trim().lowercase()
      if (q.isEmpty()) variants
      else
        variants.filter {
          it.productName.lowercase().contains(q) || it.variantName.lowercase().contains(q)
        }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search product or variant") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("variant_picker_search"),
        )
        Spacer(modifier = Modifier.height(10.dp))
        if (filtered.isEmpty()) {
          Text(
            text = "No matching variants available.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
            items(filtered, key = { it.variantId }) { option ->
              val isArchived = !option.isProductActive || !option.isVariantActive
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable {
                      onSelect(option.variantId)
                      onDismiss()
                    }
                    .padding(vertical = 10.dp, horizontal = 4.dp)
                    .testTag("variant_picker_item_${option.variantId}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = option.productName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = option.variantName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = MoneyFormatter.formatSen(option.sellingPriceSen),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  if (isArchived) {
                    StatusBadge(
                      label = stringResource(R.string.status_archived),
                      tone = BadgeTone.WARNING,
                    )
                  }
                  if (option.variantId == selectedVariantId) {
                    Icon(
                      imageVector = Icons.Filled.Check,
                      contentDescription = "Selected",
                      tint = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
              }
              HorizontalDivider(color = KekBatikThemeTokens.extended.cardBorder)
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    },
  )
}

@Composable
fun OrderPickerDialog(
  orders: List<EligibleOrderOption>,
  selectedOrderId: Long?,
  onSelect: (Long) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Select Open Order", style = MaterialTheme.typography.titleLarge) },
    text = {
      LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
        items(orders, key = { it.orderId }) { order ->
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable {
                  onSelect(order.orderId)
                  onDismiss()
                }
                .padding(vertical = 10.dp, horizontal = 4.dp)
                .testTag("order_picker_item_${order.orderId}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = order.orderNumber,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "${order.customerName} • ${order.status.name.replace('_', ' ')}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (order.orderId == selectedOrderId) {
              Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
          HorizontalDivider(color = KekBatikThemeTokens.extended.cardBorder)
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    },
  )
}

@Composable
fun RecipeVersionPickerDialog(
  versions: List<SelectableRecipeVersionOption>,
  selectedVersionId: Long?,
  allowNoRecipeOption: Boolean,
  isNoRecipeSelected: Boolean,
  onSelectVersion: (Long) -> Unit,
  onSelectNoRecipe: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Select Recipe Version", style = MaterialTheme.typography.titleLarge) },
    text = {
      LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
        if (allowNoRecipeOption) {
          item(key = "no_recipe_manual") {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .clickable {
                    onSelectNoRecipe()
                    onDismiss()
                  }
                  .padding(vertical = 10.dp, horizontal = 4.dp)
                  .testTag("recipe_picker_no_recipe_option"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.batch_no_recipe_manual_option),
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "Enter active raw materials and planned quantities manually",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (isNoRecipeSelected) {
                Icon(
                  imageVector = Icons.Filled.Check,
                  contentDescription = "Selected",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
            HorizontalDivider(color = KekBatikThemeTokens.extended.cardBorder)
          }
        }
        items(versions, key = { it.recipeVersionId }) { option ->
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable {
                  onSelectVersion(option.recipeVersionId)
                  onDismiss()
                }
                .padding(vertical = 10.dp, horizontal = 4.dp)
                .testTag("recipe_picker_version_${option.recipeVersionId}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${option.recipeName} (v${option.versionNumber})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Yield: ${option.yieldUnits} units • ${option.ingredientCount} ingredient(s)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              if (!option.isRecipeActive) {
                StatusBadge(
                  label = stringResource(R.string.status_archived),
                  tone = BadgeTone.WARNING,
                )
              } else if (option.isCurrent) {
                StatusBadge(
                  label = stringResource(R.string.recipe_version_current_badge),
                  tone = BadgeTone.SUCCESS,
                )
              }
              if (option.recipeVersionId == selectedVersionId && !isNoRecipeSelected) {
                Icon(
                  imageVector = Icons.Filled.Check,
                  contentDescription = "Selected",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
          HorizontalDivider(color = KekBatikThemeTokens.extended.cardBorder)
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    },
  )
}

@Composable
fun RawMaterialPickerDialog(
  title: String,
  materials: List<RawMaterialListProjection>,
  onSelect: (RawMaterialListProjection) -> Unit,
  onDismiss: () -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  val filtered =
    remember(materials, searchQuery) {
      val q = searchQuery.trim().lowercase()
      if (q.isEmpty()) materials
      else
        materials.filter {
          it.name.lowercase().contains(q) || (it.category?.lowercase()?.contains(q) == true)
        }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search active raw materials") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("raw_material_picker_search"),
        )
        Spacer(modifier = Modifier.height(10.dp))
        if (filtered.isEmpty()) {
          Text(
            text = "No active raw materials available to add.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
            items(filtered, key = { it.rawMaterialId }) { mat ->
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable {
                      onSelect(mat)
                      onDismiss()
                    }
                    .padding(vertical = 10.dp, horizontal = 4.dp)
                    .testTag("raw_material_picker_item_${mat.rawMaterialId}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = mat.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text =
                      "On hand: ${UnitConverter.formatBaseQuantity(mat.onHandBase, mat.displayUnit)} • ${mat.dimension.name.lowercase().replaceFirstChar { it.uppercase() }}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                StatusBadge(label = mat.displayUnit.symbol, tone = BadgeTone.NEUTRAL)
              }
              HorizontalDivider(color = KekBatikThemeTokens.extended.cardBorder)
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    },
  )
}

fun formatProductionDateTime(epochMs: Long): String {
  val formatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
  return formatter.format(Date(epochMs))
}
