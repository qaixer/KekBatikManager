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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.util.CountrySelection
import com.example.ui.components.CountryCodePickerField
import com.example.ui.components.DuplicateSupplierWarningDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.SupplierFormViewModel

@Composable
fun SupplierFormScreen(
  viewModel: SupplierFormViewModel,
  onSaved: (Long) -> Unit,
  onCancel: () -> Unit,
  onViewExistingSupplier: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = KekBatikThemeTokens.extended

  LaunchedEffect(state.savedSupplierId) {
    val savedId = state.savedSupplierId ?: return@LaunchedEffect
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
            icon = Icons.Filled.LocalShipping,
            title = stringResource(R.string.supplier_not_found_title),
            message = stringResource(R.string.supplier_not_found_message),
            testTag = "supplier_form_not_found",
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
              .testTag("supplier_form_list"),
          contentPadding = PaddingValues(16.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          if (state.hasLegacyInvalidPhone) {
            item {
              Card(
                modifier = Modifier.fillMaxWidth().testTag("supplier_legacy_phone_warning"),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = extended.warningContainer),
                border = BorderStroke(1.dp, extended.warning.copy(alpha = 0.4f)),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = extended.warning,
                    modifier = Modifier.padding(top = 2.dp).size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  Text(
                    text = stringResource(R.string.supplier_legacy_phone_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.warning,
                  )
                }
              }
            }
          }

          // Supplier / Company Name
          item {
            OutlinedTextField(
              value = state.name,
              onValueChange = viewModel::onNameChange,
              modifier = Modifier.fillMaxWidth().testTag("supplier_name_input"),
              label = { Text(stringResource(R.string.supplier_field_name_label)) },
              placeholder = { Text(stringResource(R.string.supplier_field_name_placeholder)) },
              isError = state.nameError != null,
              supportingText = state.nameError?.let { error -> { Text(error) } },
              singleLine = true,
              keyboardOptions =
                KeyboardOptions(capitalization = KeyboardCapitalization.Words),
              shape = MaterialTheme.shapes.medium,
            )
          }

          // Contact Person (Optional)
          item {
            OutlinedTextField(
              value = state.contactPerson,
              onValueChange = viewModel::onContactPersonChange,
              modifier = Modifier.fillMaxWidth().testTag("supplier_contact_person_input"),
              label = { Text(stringResource(R.string.supplier_field_contact_person_label)) },
              placeholder = {
                Text(stringResource(R.string.supplier_field_contact_person_placeholder))
              },
              singleLine = true,
              keyboardOptions =
                KeyboardOptions(capitalization = KeyboardCapitalization.Words),
              shape = MaterialTheme.shapes.medium,
            )
          }

          // Primary Phone Number
          item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = stringResource(R.string.supplier_field_phone_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
              ) {
                CountryCodePickerField(
                  selectedCountry = state.primaryCountry,
                  onCountrySelected = viewModel::onPrimaryCountryChange,
                  testTagPrefix = "supplier_primary_phone",
                )
                OutlinedTextField(
                  value = state.primaryPhoneInput,
                  onValueChange = viewModel::onPrimaryPhoneChange,
                  modifier = Modifier.weight(1f).testTag("supplier_primary_phone_input"),
                  placeholder = {
                    Text(
                      stringResource(
                        if (state.primaryCountry is CountrySelection.OtherInternational) {
                          R.string.customer_field_phone_intl_placeholder
                        } else {
                          R.string.customer_field_phone_placeholder
                        }
                      )
                    )
                  },
                  isError = state.primaryPhoneError != null,
                  supportingText = {
                    when {
                      state.primaryPhoneError != null -> Text(state.primaryPhoneError!!)
                      state.primaryPhonePreview != null ->
                        Text(
                          text =
                            stringResource(
                              R.string.customer_phone_format_preview,
                              state.primaryPhonePreview!!,
                            ),
                          color = extended.success,
                          modifier = Modifier.testTag("supplier_primary_phone_preview"),
                        )
                    }
                  },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                  shape = MaterialTheme.shapes.medium,
                )
              }
              Text(
                text = stringResource(R.string.customer_phone_format_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("supplier_phone_format_disclaimer"),
              )
            }
          }

          // Optional Independent WhatsApp Number
          item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = stringResource(R.string.supplier_field_whatsapp_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text =
                      stringResource(
                        if (state.isWhatsAppManuallyEdited) R.string.customer_whatsapp_custom_label
                        else R.string.customer_whatsapp_autocopy_label
                      ),
                    style = MaterialTheme.typography.labelSmall,
                    color =
                      if (state.isWhatsAppManuallyEdited) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("supplier_whatsapp_sync_status_label"),
                  )
                }
                if (state.isWhatsAppManuallyEdited) {
                  TextButton(
                    onClick = viewModel::syncWhatsAppWithPrimary,
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .testTag("supplier_whatsapp_sync_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.ContentCopy,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.customer_whatsapp_sync_action))
                  }
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
              ) {
                CountryCodePickerField(
                  selectedCountry = state.whatsappCountry,
                  onCountrySelected = viewModel::onWhatsAppCountryChange,
                  testTagPrefix = "supplier_whatsapp_phone",
                )
                OutlinedTextField(
                  value = state.whatsappPhoneInput,
                  onValueChange = viewModel::onWhatsAppPhoneChange,
                  modifier = Modifier.weight(1f).testTag("supplier_whatsapp_phone_input"),
                  placeholder = {
                    Text(
                      stringResource(
                        if (state.whatsappCountry is CountrySelection.OtherInternational) {
                          R.string.customer_field_phone_intl_placeholder
                        } else {
                          R.string.supplier_field_whatsapp_placeholder
                        }
                      )
                    )
                  },
                  isError = state.whatsappPhoneError != null,
                  supportingText = {
                    when {
                      state.whatsappPhoneError != null -> Text(state.whatsappPhoneError!!)
                      state.whatsappPhonePreview != null ->
                        Text(
                          text =
                            stringResource(
                              R.string.customer_phone_format_preview,
                              state.whatsappPhonePreview!!,
                            ),
                          color = extended.success,
                          modifier = Modifier.testTag("supplier_whatsapp_phone_preview"),
                        )
                    }
                  },
                  singleLine = true,
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                  shape = MaterialTheme.shapes.medium,
                )
              }
            }
          }

          // Email Address (Optional)
          item {
            OutlinedTextField(
              value = state.email,
              onValueChange = viewModel::onEmailChange,
              modifier = Modifier.fillMaxWidth().testTag("supplier_email_input"),
              label = { Text(stringResource(R.string.supplier_field_email_label)) },
              placeholder = { Text(stringResource(R.string.supplier_field_email_placeholder)) },
              isError = state.emailError != null,
              supportingText = state.emailError?.let { error -> { Text(error) } },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
              shape = MaterialTheme.shapes.medium,
            )
          }

          // Business Address (Optional)
          item {
            OutlinedTextField(
              value = state.address,
              onValueChange = viewModel::onAddressChange,
              modifier = Modifier.fillMaxWidth().testTag("supplier_address_input"),
              label = { Text(stringResource(R.string.supplier_field_address_label)) },
              placeholder = { Text(stringResource(R.string.supplier_field_address_placeholder)) },
              minLines = 2,
              maxLines = 4,
              keyboardOptions =
                KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
              shape = MaterialTheme.shapes.medium,
            )
          }

          // Notes (Optional)
          item {
            OutlinedTextField(
              value = state.notes,
              onValueChange = viewModel::onNotesChange,
              modifier = Modifier.fillMaxWidth().testTag("supplier_notes_input"),
              label = { Text(stringResource(R.string.supplier_field_notes_label)) },
              placeholder = { Text(stringResource(R.string.supplier_field_notes_placeholder)) },
              minLines = 2,
              maxLines = 4,
              keyboardOptions =
                KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
              shape = MaterialTheme.shapes.medium,
            )
          }

          if (state.generalError != null) {
            item {
              Card(
                modifier = Modifier.fillMaxWidth().testTag("supplier_form_general_error"),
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

          // Action buttons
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
                    .testTag("supplier_form_cancel_button"),
              ) {
                Text(stringResource(R.string.action_cancel))
              }
              Button(
                onClick = viewModel::onSaveClicked,
                enabled = !state.isSaving,
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("supplier_form_save_button"),
              ) {
                Text(
                  stringResource(
                    if (state.isEditMode) R.string.action_save_changes
                    else R.string.supplier_action_create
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

  if (state.duplicateMatches.isNotEmpty()) {
    DuplicateSupplierWarningDialog(
      matches = state.duplicateMatches,
      onViewExisting = { existingId ->
        viewModel.dismissDuplicateWarning()
        onViewExistingSupplier(existingId)
      },
      onKeepEditing = viewModel::dismissDuplicateWarning,
      onSaveAnyway = viewModel::confirmSaveDespiteDuplicates,
    )
  }
}
