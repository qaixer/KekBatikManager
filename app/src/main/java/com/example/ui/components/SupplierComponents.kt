package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.model.SupplierRawMaterialSummary
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.validation.SupplierDuplicateMatch
import com.example.domain.validation.SupplierDuplicateMatchReason
import com.example.domain.validation.SupplierValidator
import com.example.ui.theme.KekBatikThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SupplierAvatarBadge(
  name: String,
  isActive: Boolean,
  modifier: Modifier = Modifier,
  size: Dp = 48.dp,
) {
  val initials = remember(name) { extractSupplierInitials(name) }
  val bgColor =
    if (isActive) MaterialTheme.colorScheme.secondaryContainer
    else MaterialTheme.colorScheme.surfaceVariant
  val fgColor =
    if (isActive) MaterialTheme.colorScheme.onSecondaryContainer
    else MaterialTheme.colorScheme.onSurfaceVariant

  Box(
    modifier = modifier.size(size).clip(CircleShape).background(bgColor),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = initials,
      style =
        if (size >= 56.dp) MaterialTheme.typography.titleLarge
        else MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
      color = fgColor,
      maxLines = 1,
    )
  }
}

private fun extractSupplierInitials(name: String): String {
  val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
  if (words.isEmpty()) return "?"
  if (words.size == 1) return words.first().take(2).uppercase(Locale.ROOT)
  val first = words.first().firstOrNull()?.uppercaseChar() ?: '?'
  val second = words[1].firstOrNull()?.uppercaseChar() ?: '?'
  return "$first$second"
}

fun formatSupplierTimestamp(epochMillis: Long): String {
  val formatter = SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault())
  return formatter.format(Date(epochMillis))
}

@Composable
fun RawMaterialsSuppliedCard(
  materials: List<SupplierRawMaterialSummary>,
  modifier: Modifier = Modifier,
) {
  val extended = KekBatikThemeTokens.extended

  Card(
    modifier = modifier.fillMaxWidth().testTag("supplier_detail_raw_materials_card"),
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
            imageVector = Icons.Filled.Inventory2,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.supplier_section_raw_materials),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        StatusBadge(
          label = stringResource(R.string.supplier_raw_materials_count, materials.size),
          tone = BadgeTone.GOLD,
        )
      }

      if (materials.isEmpty()) {
        Text(
          text = stringResource(R.string.supplier_raw_materials_empty),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.testTag("supplier_raw_materials_empty"),
        )
      } else {
        materials.forEachIndexed { index, material ->
          if (index > 0) {
            HorizontalDivider(color = extended.cardBorder)
          }
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .padding(vertical = 4.dp)
                .testTag("supplier_raw_material_item_${material.rawMaterialId}"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = material.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                if (!material.skuOrCode.isNullOrBlank()) {
                  Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.extraSmall,
                  ) {
                    Text(
                      text = material.skuOrCode,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
                if (!material.category.isNullOrBlank()) {
                  Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    shape = MaterialTheme.shapes.extraSmall,
                  ) {
                    Text(
                      text = material.category,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
                Surface(
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                  shape = MaterialTheme.shapes.extraSmall,
                ) {
                  Text(
                    text = material.displayUnit.symbol,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusBadge(
              label =
                stringResource(
                  if (material.isActive) R.string.status_active
                  else R.string.status_inactive
                ),
              tone = if (material.isActive) BadgeTone.SUCCESS else BadgeTone.NEUTRAL,
            )
          }
        }
      }
    }
  }
}

@Composable
fun DuplicateSupplierWarningDialog(
  matches: List<SupplierDuplicateMatch>,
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
    title = { Text(stringResource(R.string.supplier_duplicate_dialog_title)) },
    text = {
      Column(
        modifier =
          Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = stringResource(R.string.supplier_duplicate_dialog_message),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        matches.forEach { match ->
          val reasonText =
            match.reasons.joinToString(" • ") { reason ->
              when (reason) {
                SupplierDuplicateMatchReason.PRIMARY_PHONE -> "Same phone"
                SupplierDuplicateMatchReason.WHATSAPP_PHONE -> "Same WhatsApp"
                SupplierDuplicateMatchReason.EMAIL -> "Same email"
                SupplierDuplicateMatchReason.NAME -> "Same name"
              }
            }
          val displayPhone =
            if (SupplierValidator.isValidStrictE164(match.supplier.phone)) {
              PhoneNumberNormalizer.formatForDisplay(match.supplier.phone)
            } else {
              match.supplier.phone ?: "No phone"
            }

          Card(
            modifier =
              Modifier.fillMaxWidth().testTag("supplier_duplicate_match_card_${match.supplier.id}"),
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
                  text = match.supplier.name,
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.weight(1f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.width(6.dp))
                StatusBadge(
                  label =
                    stringResource(
                      if (match.supplier.isActive) R.string.status_active
                      else R.string.status_archived
                    ),
                  tone = if (match.supplier.isActive) BadgeTone.SUCCESS else BadgeTone.NEUTRAL,
                )
              }
              Text(
                text = displayPhone,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (!match.supplier.email.isNullOrBlank()) {
                Text(
                  text = match.supplier.email,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Text(
                text = reasonText,
                style = MaterialTheme.typography.labelSmall,
                color = extended.warning,
              )
              TextButton(
                onClick = { onViewExisting(match.supplier.id) },
                modifier =
                  Modifier.align(Alignment.End)
                    .minimumInteractiveComponentSize()
                    .testTag("supplier_duplicate_view_existing_${match.supplier.id}"),
              ) {
                Text(stringResource(R.string.supplier_duplicate_view_existing))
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
            .testTag("supplier_duplicate_save_anyway_button"),
      ) {
        Text(stringResource(R.string.supplier_duplicate_save_anyway))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onKeepEditing,
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .testTag("supplier_duplicate_keep_editing_button"),
      ) {
        Text(stringResource(R.string.supplier_duplicate_keep_editing))
      }
    },
  )
}
