package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.util.CountrySelection
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.util.WhatsAppLinkBuilder
import com.example.domain.validation.CustomerDuplicateMatch
import com.example.domain.validation.DuplicateMatchReason
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.util.WhatsAppLaunchResult
import com.example.ui.util.WhatsAppLauncher
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CustomerAvatarBadge(
  name: String,
  isActive: Boolean,
  modifier: Modifier = Modifier,
  size: Dp = 48.dp,
) {
  val initials = remember(name) { extractCustomerInitials(name) }
  val bgColor =
    if (isActive) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.surfaceVariant
  val fgColor =
    if (isActive) MaterialTheme.colorScheme.onPrimaryContainer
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

private fun extractCustomerInitials(name: String): String {
  val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
  if (words.isEmpty()) return "?"
  if (words.size == 1) return words.first().take(2).uppercase(Locale.ROOT)
  val first = words.first().firstOrNull()?.uppercaseChar() ?: '?'
  val second = words[1].firstOrNull()?.uppercaseChar() ?: '?'
  return "$first$second"
}

fun formatCustomerTimestamp(epochMillis: Long): String {
  val formatter = SimpleDateFormat("dd MMM yyyy, h:mm a", Locale.getDefault())
  return formatter.format(Date(epochMillis))
}

@Composable
fun CountryCodePickerField(
  selectedCountry: CountrySelection,
  onCountrySelected: (CountrySelection) -> Unit,
  testTagPrefix: String,
  modifier: Modifier = Modifier,
) {
  var showDialog by rememberSaveable { mutableStateOf(false) }

  val buttonLabel =
    when (selectedCountry) {
      is CountrySelection.Supported ->
        "${selectedCountry.rule.flag} ${selectedCountry.rule.displayPrefix}"
      CountrySelection.OtherInternational -> "🌐 +…"
    }

  OutlinedButton(
    onClick = { showDialog = true },
    modifier = modifier.heightIn(min = 56.dp).minimumInteractiveComponentSize().testTag("${testTagPrefix}_country_button"),
    shape = MaterialTheme.shapes.medium,
  ) {
    Text(
      text = buttonLabel,
      style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
      maxLines = 1,
    )
    Spacer(modifier = Modifier.width(2.dp))
    Icon(
      imageVector = Icons.Filled.ArrowDropDown,
      contentDescription = stringResource(R.string.customer_country_picker_title),
      modifier = Modifier.size(18.dp),
    )
  }

  if (showDialog) {
    AlertDialog(
      onDismissRequest = { showDialog = false },
      title = { Text(stringResource(R.string.customer_country_picker_title)) },
      text = {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          items(
            items = PhoneNumberNormalizer.SUPPORTED_COUNTRIES,
            key = { it.isoCode },
          ) { rule ->
            val isSelected =
              selectedCountry is CountrySelection.Supported &&
                selectedCountry.rule.isoCode == rule.isoCode
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .clickable {
                    onCountrySelected(CountrySelection.Supported(rule))
                    showDialog = false
                  }
                  .padding(horizontal = 8.dp, vertical = 10.dp)
                  .testTag("${testTagPrefix}_country_${rule.isoCode}"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = rule.flag,
                style = MaterialTheme.typography.titleMedium,
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = rule.name,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Text(
                text = rule.displayPrefix,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary,
              )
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

          item(key = "other_international") {
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
            val isOtherSelected = selectedCountry is CountrySelection.OtherInternational
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .clickable {
                    onCountrySelected(CountrySelection.OtherInternational)
                    showDialog = false
                  }
                  .padding(horizontal = 8.dp, vertical = 10.dp)
                  .testTag("${testTagPrefix}_country_OTHER"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.Language,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.customer_country_other_label),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = stringResource(R.string.customer_country_other_desc),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (isOtherSelected) {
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
      },
      confirmButton = {
        TextButton(
          onClick = { showDialog = false },
          modifier = Modifier.testTag("${testTagPrefix}_country_cancel"),
        ) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsAppMessageBottomSheet(
  customerName: String,
  targetE164Phone: String,
  defaultTemplate: String,
  onSaveDefaultTemplate: (String) -> Unit,
  onResetDefaultTemplate: () -> Unit,
  onDismiss: () -> Unit,
  onFeedback: ((String) -> Unit)? = null,
  defaultTemplateResetValue: String = WhatsAppLinkBuilder.DEFAULT_MESSAGE_TEMPLATE,
) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val extended = KekBatikThemeTokens.extended

  val formattedNumber = remember(targetE164Phone) {
    PhoneNumberNormalizer.formatForDisplay(targetE164Phone)
  }

  var messageText by rememberSaveable(customerName, targetE164Phone) {
    mutableStateOf(WhatsAppLinkBuilder.renderMessage(defaultTemplate, customerName))
  }
  var isEditingTemplate by rememberSaveable { mutableStateOf(false) }
  var templateDraft by rememberSaveable(defaultTemplate) { mutableStateOf(defaultTemplate) }
  var unavailableNotice by remember { mutableStateOf<String?>(null) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp)
          .testTag("whatsapp_message_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(40.dp)
              .clip(CircleShape)
              .background(extended.successContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Forum,
            contentDescription = null,
            tint = extended.success,
            modifier = Modifier.size(22.dp),
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.whatsapp_sheet_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = customerName,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Text(
        text = stringResource(R.string.whatsapp_sheet_subtitle),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, extended.cardBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Text(
            text = stringResource(R.string.whatsapp_sheet_number_label),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = formattedNumber,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("whatsapp_sheet_phone_display"),
          )
        }
      }

      OutlinedTextField(
        value = messageText,
        onValueChange = { messageText = it },
        modifier = Modifier.fillMaxWidth().testTag("whatsapp_message_input"),
        label = { Text(stringResource(R.string.whatsapp_sheet_message_label)) },
        minLines = 3,
        maxLines = 6,
        shape = MaterialTheme.shapes.medium,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(
          onClick = {
            isEditingTemplate = !isEditingTemplate
            if (isEditingTemplate) {
              templateDraft = defaultTemplate
            }
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("whatsapp_toggle_template_editor"),
        ) {
          Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.whatsapp_sheet_edit_template))
        }

        TextButton(
          onClick = {
            onResetDefaultTemplate()
            val resetText = defaultTemplateResetValue
            templateDraft = resetText
            messageText = WhatsAppLinkBuilder.renderMessage(resetText, customerName)
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("whatsapp_reset_template_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(stringResource(R.string.whatsapp_sheet_reset_template))
        }
      }

      if (isEditingTemplate) {
        Card(
          modifier = Modifier.fillMaxWidth().testTag("whatsapp_template_editor_card"),
          shape = MaterialTheme.shapes.medium,
          colors =
            CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
            ),
          border = BorderStroke(1.dp, extended.cardBorder),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = templateDraft,
              onValueChange = { templateDraft = it },
              modifier = Modifier.fillMaxWidth().testTag("whatsapp_template_input"),
              label = { Text(stringResource(R.string.whatsapp_sheet_edit_template)) },
              minLines = 2,
              maxLines = 4,
              shape = MaterialTheme.shapes.medium,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              AssistChip(
                onClick = {
                  if (!templateDraft.contains(WhatsAppLinkBuilder.NAME_PLACEHOLDER)) {
                    templateDraft =
                      if (templateDraft.isBlank()) {
                        "Hi ${WhatsAppLinkBuilder.NAME_PLACEHOLDER}, "
                      } else {
                        "$templateDraft ${WhatsAppLinkBuilder.NAME_PLACEHOLDER}"
                      }
                  }
                },
                label = { Text(stringResource(R.string.whatsapp_sheet_insert_name_chip)) },
                modifier = Modifier.testTag("whatsapp_insert_name_chip"),
              )
              Button(
                onClick = {
                  val sanitized = templateDraft.trim()
                  if (sanitized.isNotEmpty()) {
                    onSaveDefaultTemplate(sanitized)
                    messageText = WhatsAppLinkBuilder.renderMessage(sanitized, customerName)
                    isEditingTemplate = false
                  }
                },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("whatsapp_save_template_button"),
              ) {
                Text(stringResource(R.string.whatsapp_sheet_save_template))
              }
            }
          }
        }
      }

      val fallbackText = unavailableNotice
      if (fallbackText != null) {
        Card(
          modifier = Modifier.fillMaxWidth().testTag("whatsapp_unavailable_card"),
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = extended.warningContainer),
          border = BorderStroke(1.dp, extended.warning.copy(alpha = 0.45f)),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = extended.warning,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.whatsapp_unavailable_title),
                style = MaterialTheme.typography.titleSmall,
                color = extended.warning,
              )
            }
            Text(
              text = fallbackText,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = {
                  clipboardManager.setText(AnnotatedString(targetE164Phone))
                  onFeedback?.invoke("Phone number copied")
                },
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("whatsapp_copy_number_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.ContentCopy,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = stringResource(R.string.whatsapp_action_copy_number),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              OutlinedButton(
                onClick = {
                  clipboardManager.setText(AnnotatedString(messageText))
                  onFeedback?.invoke("Message copied")
                },
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("whatsapp_copy_message_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.ContentCopy,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = stringResource(R.string.whatsapp_action_copy_message),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }

      Button(
        onClick = {
          when (
            val result =
              WhatsAppLauncher.openChat(
                context = context,
                e164Phone = targetE164Phone,
                message = messageText,
              )
          ) {
            is WhatsAppLaunchResult.Launched -> {
              onDismiss()
            }
            is WhatsAppLaunchResult.WhatsAppUnavailable -> {
              unavailableNotice =
                context.getString(R.string.whatsapp_unavailable_message)
            }
            WhatsAppLaunchResult.InvalidPhoneNumber -> {
              unavailableNotice =
                context.getString(R.string.customer_whatsapp_invalid_notice)
            }
          }
        },
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("whatsapp_open_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Forum,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.whatsapp_sheet_open_action))
      }

      TextButton(
        onClick = onDismiss,
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("whatsapp_sheet_close_button"),
      ) {
        Text(stringResource(R.string.action_cancel))
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@Composable
fun DuplicateCustomerWarningDialog(
  matches: List<CustomerDuplicateMatch>,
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
    title = { Text(stringResource(R.string.customer_duplicate_dialog_title)) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = stringResource(R.string.customer_duplicate_dialog_message),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        matches.forEach { match ->
          val reasonText =
            match.reasons.joinToString(" • ") { reason ->
              when (reason) {
                DuplicateMatchReason.PRIMARY_PHONE -> "Same phone"
                DuplicateMatchReason.WHATSAPP_PHONE -> "Same WhatsApp"
                DuplicateMatchReason.NAME -> "Same name"
              }
            }
          val displayPhone =
            if (PhoneNumberNormalizer.isCanonicalE164(match.customer.phone)) {
              PhoneNumberNormalizer.formatForDisplay(match.customer.phone)
            } else {
              match.customer.phone ?: "No phone"
            }

          Card(
            modifier =
              Modifier.fillMaxWidth().testTag("duplicate_match_card_${match.customer.id}"),
            shape = MaterialTheme.shapes.small,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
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
                  text = match.customer.name,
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
                      if (match.customer.isActive) R.string.status_active
                      else R.string.status_archived
                    ),
                  tone = if (match.customer.isActive) BadgeTone.SUCCESS else BadgeTone.NEUTRAL,
                )
              }
              Text(
                text = displayPhone,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = reasonText,
                style = MaterialTheme.typography.labelSmall,
                color = extended.warning,
              )
              TextButton(
                onClick = { onViewExisting(match.customer.id) },
                modifier =
                  Modifier.align(Alignment.End)
                    .minimumInteractiveComponentSize()
                    .testTag("duplicate_view_existing_${match.customer.id}"),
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
        modifier = Modifier.minimumInteractiveComponentSize().testTag("duplicate_save_anyway_button"),
      ) {
        Text(stringResource(R.string.customer_duplicate_save_anyway))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onKeepEditing,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("duplicate_keep_editing_button"),
      ) {
        Text(stringResource(R.string.customer_duplicate_keep_editing))
      }
    },
  )
}
