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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.BadgeTone
import com.example.ui.components.CustomerAvatarBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.SurfaceInfoRow
import com.example.ui.components.WhatsAppMessageBottomSheet
import com.example.ui.components.formatCustomerTimestamp
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.CustomerDetailViewModel
import kotlinx.coroutines.launch

@Composable
fun CustomerDetailScreen(
  viewModel: CustomerDetailViewModel,
  onEditCustomerClick: (Long) -> Unit,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = KekBatikThemeTokens.extended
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

        state.customer == null -> {
          Column(
            modifier =
              Modifier.fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(16.dp)
                .testTag("customer_not_found_container"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            EmptyStateCard(
              icon = Icons.Filled.People,
              title = stringResource(R.string.customer_not_found_title),
              message = stringResource(R.string.customer_not_found_message),
              testTag = "customer_not_found_state",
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
          val customer = state.customer!!
          LazyColumn(
            modifier =
              Modifier.fillMaxSize()
                .widthIn(max = 840.dp)
                .testTag("customer_detail_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            // Profile Header Card
            item {
              Card(
                modifier = Modifier.fillMaxWidth().testTag("customer_detail_header_card"),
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
                    CustomerAvatarBadge(
                      name = customer.name,
                      isActive = customer.isActive,
                      size = 58.dp,
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = customer.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("customer_detail_name"),
                      )
                      Spacer(modifier = Modifier.height(6.dp))
                      StatusBadge(
                        label =
                          stringResource(
                            if (customer.isActive) R.string.status_active
                            else R.string.status_archived
                          ),
                        tone = if (customer.isActive) BadgeTone.SUCCESS else BadgeTone.NEUTRAL,
                        modifier = Modifier.testTag("customer_detail_status_badge"),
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
                        text = stringResource(R.string.customer_field_phone_label).removeSuffix(" *"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      Text(
                        text =
                          if (state.formattedPrimaryPhone.isNotBlank()) state.formattedPrimaryPhone
                          else stringResource(R.string.customer_invalid_phone_badge),
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        color =
                          if (state.hasValidPrimaryPhone) MaterialTheme.colorScheme.onSurface
                          else extended.warning,
                        modifier = Modifier.testTag("customer_detail_primary_phone"),
                      )
                      if (!state.hasValidPrimaryPhone) {
                        Text(
                          text = stringResource(R.string.customer_phone_needs_update),
                          style = MaterialTheme.typography.bodySmall,
                          color = extended.warning,
                        )
                      }
                    }
                  }

                  // WhatsApp Number
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Forum,
                      contentDescription = null,
                      tint =
                        if (state.hasValidWhatsAppTarget) extended.success
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = stringResource(R.string.customer_field_whatsapp_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      val whatsAppLabel =
                        when {
                          state.isSameWhatsAppAsPrimary ->
                            "${state.formattedWhatsAppPhone} (${stringResource(R.string.customer_phone_same_whatsapp)})"
                          state.formattedWhatsAppPhone != null -> state.formattedWhatsAppPhone!!
                          state.hasValidPrimaryPhone ->
                            "${state.formattedPrimaryPhone} (${stringResource(R.string.customer_phone_same_whatsapp)})"
                          else -> stringResource(R.string.customer_invalid_phone_badge)
                        }
                      Text(
                        text = whatsAppLabel,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("customer_detail_whatsapp_phone"),
                      )
                    }
                  }
                }
              }
            }

            // Primary Actions Bar
            item {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Button(
                    onClick = { showWhatsAppSheet = true },
                    enabled = state.hasValidWhatsAppTarget,
                    modifier =
                      Modifier.weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("customer_detail_whatsapp_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Forum,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = stringResource(R.string.customer_action_whatsapp),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }

                  OutlinedButton(
                    onClick = { onEditCustomerClick(customer.id) },
                    modifier =
                      Modifier.weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("customer_detail_edit_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Edit,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = stringResource(R.string.customer_action_edit),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }

                if (!state.hasValidWhatsAppTarget) {
                  Card(
                    modifier = Modifier.fillMaxWidth().testTag("customer_whatsapp_invalid_banner"),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = extended.warningContainer),
                  ) {
                    Text(
                      text = stringResource(R.string.customer_whatsapp_invalid_notice),
                      style = MaterialTheme.typography.bodySmall,
                      color = extended.warning,
                      modifier = Modifier.padding(12.dp),
                    )
                  }
                }
              }
            }

            // Contact & Notes Card
            item {
              Card(
                modifier = Modifier.fillMaxWidth().testTag("customer_detail_contact_card"),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, extended.cardBorder),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Text(
                    text = stringResource(R.string.customer_section_contact),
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
                        text = "Address",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      Text(
                        text =
                          customer.address?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.customer_address_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color =
                          if (!customer.address.isNullOrBlank()) MaterialTheme.colorScheme.onSurface
                          else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("customer_detail_address"),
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
                          customer.notes?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.customer_notes_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color =
                          if (!customer.notes.isNullOrBlank()) MaterialTheme.colorScheme.onSurface
                          else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("customer_detail_notes"),
                      )
                    }
                  }

                  HorizontalDivider(color = extended.cardBorder)

                  SurfaceInfoRow(
                    label = "Created",
                    value = formatCustomerTimestamp(customer.createdAt),
                  )
                  SurfaceInfoRow(
                    label = "Last Updated",
                    value = formatCustomerTimestamp(customer.updatedAt),
                  )
                }
              }
            }

            // Read-Only Order History Reference Card
            item {
              Card(
                modifier = Modifier.fillMaxWidth().testTag("customer_detail_order_history_card"),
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Icon(
                        imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(8.dp))
                      Text(
                        text = stringResource(R.string.customer_section_history),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                    }
                    StatusBadge(
                      label = "${state.orderSummaries.size} orders",
                      tone = BadgeTone.GOLD,
                    )
                  }

                  if (state.orderSummaries.isEmpty()) {
                    Text(
                      text = stringResource(R.string.customer_history_empty),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  } else {
                    state.orderSummaries.take(5).forEachIndexed { index, order ->
                      if (index > 0) {
                        HorizontalDivider(color = extended.cardBorder)
                      }
                      Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Column(modifier = Modifier.weight(1f)) {
                          Text(
                            text = order.orderNumber,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                          )
                          Text(
                            text = order.status.name.replace('_', ' '),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                        Text(
                          text = MoneyFormatter.formatSen(order.totalAmountSen),
                          style =
                            MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                          color = MaterialTheme.colorScheme.primary,
                        )
                      }
                    }
                  }
                }
              }
            }

            // Archive / Restore Lifecycle Section
            item {
              if (customer.isActive) {
                OutlinedButton(
                  onClick = { showArchiveDialog = true },
                  enabled = !state.isProcessingAction,
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = extended.danger),
                  border = BorderStroke(1.dp, extended.danger.copy(alpha = 0.6f)),
                  modifier =
                    Modifier.fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .testTag("customer_detail_archive_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Archive,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(stringResource(R.string.customer_action_archive))
                }
              } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = extended.warningContainer),
                  ) {
                    Text(
                      text = stringResource(R.string.customer_archived_notice),
                      style = MaterialTheme.typography.bodySmall,
                      color = extended.warning,
                      modifier = Modifier.padding(12.dp),
                    )
                  }
                  Button(
                    onClick = viewModel::restoreCustomer,
                    enabled = !state.isProcessingAction,
                    modifier =
                      Modifier.fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("customer_detail_restore_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Restore,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.customer_action_restore))
                  }
                }
              }
            }

            item {
              Spacer(
                modifier = Modifier.height(96.dp).testTag("customer_detail_bottom_spacer")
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

  val customer = state.customer
  val targetE164 = state.effectiveWhatsAppE164
  if (showWhatsAppSheet && customer != null && targetE164 != null) {
    WhatsAppMessageBottomSheet(
      customerName = customer.name,
      targetE164Phone = targetE164,
      defaultTemplate = state.defaultWhatsAppTemplate,
      onSaveDefaultTemplate = viewModel::saveDefaultWhatsAppTemplate,
      onResetDefaultTemplate = viewModel::resetDefaultWhatsAppTemplate,
      onDismiss = { showWhatsAppSheet = false },
      onFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
    )
  }

  if (showArchiveDialog && customer != null) {
    AlertDialog(
      onDismissRequest = { showArchiveDialog = false },
      icon = {
        Icon(
          imageVector = Icons.Filled.Archive,
          contentDescription = null,
          tint = extended.danger,
        )
      },
      title = { Text(stringResource(R.string.archive_customer_dialog_title)) },
      text = {
        Text(stringResource(R.string.archive_customer_dialog_message, customer.name))
      },
      confirmButton = {
        Button(
          onClick = {
            showArchiveDialog = false
            viewModel.archiveCustomer()
          },
          colors = ButtonDefaults.buttonColors(containerColor = extended.danger),
          modifier =
            Modifier.minimumInteractiveComponentSize().testTag("archive_customer_confirm_button"),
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
