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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.util.WhatsAppLinkBuilder
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RawMaterialsSuppliedCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.SupplierAvatarBadge
import com.example.ui.components.SurfaceInfoRow
import com.example.ui.components.WhatsAppMessageBottomSheet
import com.example.ui.components.formatSupplierTimestamp
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.util.ContactIntentLauncher
import com.example.ui.util.ContactIntentResult
import com.example.ui.viewmodel.SupplierDetailViewModel
import kotlinx.coroutines.launch

@Composable
fun SupplierDetailScreen(
  viewModel: SupplierDetailViewModel,
  onEditSupplierClick: (Long) -> Unit,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = KekBatikThemeTokens.extended
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  var showWhatsAppSheet by rememberSaveable { mutableStateOf(false) }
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

        state.supplier == null -> {
          Column(
            modifier =
              Modifier.fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(16.dp)
                .testTag("supplier_not_found_container"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            EmptyStateCard(
              icon = Icons.Filled.LocalShipping,
              title = stringResource(R.string.supplier_not_found_title),
              message = stringResource(R.string.supplier_not_found_message),
              testTag = "supplier_not_found_state",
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
          val supplier = state.supplier!!
          LazyColumn(
            modifier =
              Modifier.fillMaxSize()
                .widthIn(max = 840.dp)
                .testTag("supplier_detail_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            // Profile Header Card
            item {
              Card(
                modifier = Modifier.fillMaxWidth().testTag("supplier_detail_header_card"),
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
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    SupplierAvatarBadge(
                      name = supplier.name,
                      isActive = supplier.isActive,
                      size = 58.dp,
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = supplier.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("supplier_detail_name"),
                      )
                      if (!supplier.contactPerson.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                          Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                          )
                          Spacer(modifier = Modifier.width(6.dp))
                          Text(
                            text = supplier.contactPerson,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("supplier_detail_contact_person"),
                          )
                        }
                      }
                      Spacer(modifier = Modifier.height(6.dp))
                      StatusBadge(
                        label =
                          stringResource(
                            if (supplier.isActive) R.string.status_active
                            else R.string.status_archived
                          ),
                        tone = if (supplier.isActive) BadgeTone.SUCCESS else BadgeTone.NEUTRAL,
                        modifier = Modifier.testTag("supplier_detail_status_badge"),
                      )
                    }
                  }

                  HorizontalDivider(color = extended.cardBorder)

                  // Primary Phone
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector =
                        if (state.hasValidPrimaryPhone) Icons.Filled.Phone else Icons.Filled.Warning,
                      contentDescription = null,
                      tint =
                        if (state.hasValidPrimaryPhone) MaterialTheme.colorScheme.primary
                        else extended.warning,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = stringResource(R.string.supplier_field_phone_label).removeSuffix(" *"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      Text(
                        text =
                          if (state.formattedPrimaryPhone.isNotBlank()) state.formattedPrimaryPhone
                          else stringResource(R.string.supplier_invalid_phone_badge),
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        color =
                          if (state.hasValidPrimaryPhone) MaterialTheme.colorScheme.onSurface
                          else extended.warning,
                        modifier = Modifier.testTag("supplier_detail_primary_phone"),
                      )
                      if (!state.hasValidPrimaryPhone) {
                        Text(
                          text = stringResource(R.string.supplier_phone_needs_update),
                          style = MaterialTheme.typography.bodySmall,
                          color = extended.warning,
                        )
                      }
                    }
                  }

                  // WhatsApp Number (strictly reflects suppliers.whatsapp_phone)
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Forum,
                      contentDescription = null,
                      tint =
                        if (state.hasValidWhatsAppNumber) extended.success
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = stringResource(R.string.supplier_field_whatsapp_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      val whatsAppLabel =
                        when {
                          state.isSameWhatsAppAsPrimary && state.formattedWhatsAppPhone != null ->
                            "${state.formattedWhatsAppPhone} (${stringResource(R.string.supplier_phone_same_whatsapp)})"
                          state.formattedWhatsAppPhone != null -> state.formattedWhatsAppPhone!!
                          else -> stringResource(R.string.supplier_whatsapp_empty)
                        }
                      Text(
                        text = whatsAppLabel,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color =
                          if (state.hasValidWhatsAppNumber) MaterialTheme.colorScheme.onSurface
                          else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("supplier_detail_whatsapp_phone"),
                      )
                    }
                  }

                  // Email Address
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Email,
                      contentDescription = null,
                      tint =
                        if (state.hasEmail) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = stringResource(R.string.supplier_field_email_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      Text(
                        text =
                          supplier.email?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.supplier_email_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color =
                          if (state.hasEmail) MaterialTheme.colorScheme.onSurface
                          else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("supplier_detail_email"),
                      )
                    }
                  }
                }
              }
            }

            // Primary Actions Bar: Call, WhatsApp, Email + Edit Profile
            item {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedButton(
                    onClick = {
                      when (ContactIntentLauncher.openDialer(context, supplier.phone)) {
                        is ContactIntentResult.Launched -> Unit
                        ContactIntentResult.Unavailable ->
                          viewModel.showFeedback(
                            context.getString(R.string.supplier_dialer_app_unavailable)
                          )
                        ContactIntentResult.InvalidInput ->
                          viewModel.showFeedback(
                            context.getString(R.string.supplier_call_unavailable_notice)
                          )
                      }
                    },
                    modifier =
                      Modifier.weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("supplier_detail_call_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Call,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = stringResource(R.string.supplier_action_call),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }

                  Button(
                    onClick = {
                      if (state.hasValidWhatsAppNumber && state.whatsAppTargetE164 != null) {
                        showWhatsAppSheet = true
                      } else {
                        viewModel.showFeedback(
                          context.getString(R.string.supplier_whatsapp_unavailable_notice)
                        )
                      }
                    },
                    modifier =
                      Modifier.weight(1.2f)
                        .minimumInteractiveComponentSize()
                        .testTag("supplier_detail_whatsapp_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Forum,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = stringResource(R.string.supplier_action_whatsapp),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }

                  OutlinedButton(
                    onClick = {
                      when (ContactIntentLauncher.openEmail(context, supplier.email)) {
                        is ContactIntentResult.Launched -> Unit
                        ContactIntentResult.Unavailable ->
                          viewModel.showFeedback(
                            context.getString(R.string.supplier_email_app_unavailable)
                          )
                        ContactIntentResult.InvalidInput ->
                          viewModel.showFeedback(
                            context.getString(R.string.supplier_email_empty)
                          )
                      }
                    },
                    enabled = state.hasEmail,
                    modifier =
                      Modifier.weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("supplier_detail_email_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Email,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = stringResource(R.string.supplier_action_email),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }

                OutlinedButton(
                  onClick = { onEditSupplierClick(supplier.id) },
                  modifier =
                    Modifier.fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .testTag("supplier_detail_edit_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.supplier_action_edit))
                }

                if (!state.hasValidWhatsAppNumber) {
                  Card(
                    modifier = Modifier.fillMaxWidth().testTag("supplier_whatsapp_unavailable_banner"),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = extended.warningContainer),
                  ) {
                    Text(
                      text = stringResource(R.string.supplier_whatsapp_unavailable_notice),
                      style = MaterialTheme.typography.bodySmall,
                      color = extended.warning,
                      modifier = Modifier.padding(12.dp),
                    )
                  }
                }
              }
            }

            // Business Details & Notes Card
            item {
              Card(
                modifier = Modifier.fillMaxWidth().testTag("supplier_detail_contact_card"),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, extended.cardBorder),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Text(
                    text = stringResource(R.string.supplier_section_contact),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )

                  Row(verticalAlignment = Alignment.Top) {
                    Icon(
                      imageVector = Icons.Filled.LocationOn,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.padding(top = 2.dp).size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "Business Address",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      Text(
                        text =
                          supplier.address?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.supplier_address_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color =
                          if (!supplier.address.isNullOrBlank()) MaterialTheme.colorScheme.onSurface
                          else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("supplier_detail_address"),
                      )
                    }
                  }

                  Row(verticalAlignment = Alignment.Top) {
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.Notes,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.padding(top = 2.dp).size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "Notes",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      Text(
                        text =
                          supplier.notes?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.supplier_notes_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color =
                          if (!supplier.notes.isNullOrBlank()) MaterialTheme.colorScheme.onSurface
                          else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("supplier_detail_notes"),
                      )
                    }
                  }

                  HorizontalDivider(color = extended.cardBorder)

                  SurfaceInfoRow(
                    label = "Created",
                    value = formatSupplierTimestamp(supplier.createdAt),
                  )
                  SurfaceInfoRow(
                    label = "Last Updated",
                    value = formatSupplierTimestamp(supplier.updatedAt),
                  )
                }
              }
            }

            // Read-Only Raw Materials Supplied Section
            item {
              RawMaterialsSuppliedCard(materials = state.linkedRawMaterials)
            }

            // Archive / Restore Lifecycle Section
            item {
              if (supplier.isActive) {
                OutlinedButton(
                  onClick = { showArchiveDialog = true },
                  enabled = !state.isProcessingAction,
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.danger),
                  border = BorderStroke(1.dp, extended.danger.copy(alpha = 0.6f)),
                  modifier =
                    Modifier.fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .testTag("supplier_detail_archive_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Archive,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(stringResource(R.string.supplier_action_archive))
                }
              } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Card(
                    modifier = Modifier.fillMaxWidth().testTag("supplier_archived_notice"),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = extended.warningContainer),
                  ) {
                    Text(
                      text = stringResource(R.string.supplier_archived_notice),
                      style = MaterialTheme.typography.bodySmall,
                      color = extended.warning,
                      modifier = Modifier.padding(12.dp),
                    )
                  }
                  Button(
                    onClick = viewModel::restoreSupplier,
                    enabled = !state.isProcessingAction,
                    modifier =
                      Modifier.fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("supplier_detail_restore_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Restore,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.supplier_action_restore))
                  }
                }
              }
            }

            item {
              Spacer(
                modifier = Modifier.height(96.dp).testTag("supplier_detail_bottom_spacer")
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

  val supplier = state.supplier
  val targetE164 = state.whatsAppTargetE164
  if (showWhatsAppSheet && supplier != null && targetE164 != null) {
    WhatsAppMessageBottomSheet(
      customerName = supplier.name,
      targetE164Phone = targetE164,
      defaultTemplate = state.defaultWhatsAppTemplate,
      onSaveDefaultTemplate = viewModel::saveDefaultWhatsAppTemplate,
      onResetDefaultTemplate = viewModel::resetDefaultWhatsAppTemplate,
      onDismiss = { showWhatsAppSheet = false },
      onFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
      defaultTemplateResetValue = WhatsAppLinkBuilder.DEFAULT_SUPPLIER_MESSAGE_TEMPLATE,
    )
  }

  if (showArchiveDialog && supplier != null) {
    AlertDialog(
      onDismissRequest = { showArchiveDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Filled.Archive,
          contentDescription = null,
          tint = extended.danger,
        )
      },
      title = { Text(stringResource(R.string.archive_supplier_dialog_title)) },
      text = {
        Text(stringResource(R.string.archive_supplier_dialog_message, supplier.name))
      },
      confirmButton = {
        Button(
          onClick = {
            showArchiveDialog = false
            viewModel.archiveSupplier()
          },
          colors = ButtonDefaults.buttonColors(containerColor = extended.danger),
          modifier =
            Modifier.minimumInteractiveComponentSize().testTag("archive_supplier_confirm_button"),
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
