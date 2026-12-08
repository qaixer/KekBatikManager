package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.ui.components.StatusBadge
import com.example.ui.components.SupplierAvatarBadge
import com.example.ui.components.WhatsAppMessageBottomSheet
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.SupplierListItemUi
import com.example.ui.viewmodel.SupplierSortOption
import com.example.ui.viewmodel.SupplierStatusFilter
import com.example.ui.viewmodel.SuppliersViewModel
import kotlinx.coroutines.launch

@Composable
fun SuppliersScreen(
  viewModel: SuppliersViewModel,
  onSupplierClick: (Long) -> Unit,
  onCreateSupplierClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = KekBatikThemeTokens.extended
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  var whatsAppTarget by remember { mutableStateOf<SupplierListItemUi?>(null) }

  Box(modifier = modifier.fillMaxSize()) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 840.dp).testTag("suppliers_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Card(
            modifier = Modifier.fillMaxWidth().testTag("suppliers_summary_card"),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, extended.cardBorder),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 12.dp),
              horizontalArrangement = Arrangement.SpaceEvenly,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              SupplierMetricColumn(
                label = stringResource(R.string.suppliers_metric_active),
                value = state.activeSupplierCount.toString(),
                modifier = Modifier.weight(1f).testTag("suppliers_active_count"),
              )
              SupplierMetricColumn(
                label = stringResource(R.string.suppliers_metric_archived),
                value = state.archivedSupplierCount.toString(),
                modifier = Modifier.weight(1f).testTag("suppliers_archived_count"),
              )
            }
          }
        }

        item {
          OutlinedTextField(
            value = state.searchQuery,
            onValueChange = viewModel::onSearchQueryChange,
            modifier = Modifier.fillMaxWidth().testTag("suppliers_search_input"),
            placeholder = { Text(stringResource(R.string.suppliers_search_placeholder)) },
            leadingIcon = {
              Icon(imageVector = Icons.Filled.Search, contentDescription = null)
            },
            trailingIcon = {
              if (state.searchQuery.isNotEmpty()) {
                IconButton(
                  onClick = { viewModel.onSearchQueryChange("") },
                  modifier = Modifier.testTag("suppliers_search_clear_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Clear,
                    contentDescription = stringResource(R.string.action_clear_search),
                  )
                }
              }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
          )
        }

        item {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              FilterChip(
                selected = state.statusFilter == SupplierStatusFilter.ACTIVE,
                onClick = { viewModel.onStatusFilterChange(SupplierStatusFilter.ACTIVE) },
                label = { Text(stringResource(R.string.status_active)) },
                modifier = Modifier.testTag("suppliers_filter_active"),
              )
              FilterChip(
                selected = state.statusFilter == SupplierStatusFilter.ARCHIVED,
                onClick = { viewModel.onStatusFilterChange(SupplierStatusFilter.ARCHIVED) },
                label = { Text(stringResource(R.string.status_archived)) },
                modifier = Modifier.testTag("suppliers_filter_archived"),
              )
              FilterChip(
                selected = state.statusFilter == SupplierStatusFilter.ALL,
                onClick = { viewModel.onStatusFilterChange(SupplierStatusFilter.ALL) },
                label = { Text(stringResource(R.string.filter_all)) },
                modifier = Modifier.testTag("suppliers_filter_all"),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              FilterChip(
                selected = state.sortOption == SupplierSortOption.NAME_ASC,
                onClick = { viewModel.onSortOptionChange(SupplierSortOption.NAME_ASC) },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Filled.SortByAlpha,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                label = { Text(stringResource(R.string.suppliers_sort_name)) },
                modifier = Modifier.testTag("suppliers_sort_name"),
              )
              FilterChip(
                selected = state.sortOption == SupplierSortOption.RECENTLY_UPDATED,
                onClick = { viewModel.onSortOptionChange(SupplierSortOption.RECENTLY_UPDATED) },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Filled.Update,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                },
                label = { Text(stringResource(R.string.suppliers_sort_recent)) },
                modifier = Modifier.testTag("suppliers_sort_recent"),
              )
            }
          }
        }

        if (state.isLoading) {
          item {
            Box(
              modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator()
            }
          }
        } else if (state.totalSupplierCount == 0) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              EmptyStateCard(
                icon = Icons.Filled.LocalShipping,
                title = stringResource(R.string.suppliers_empty_title),
                message = stringResource(R.string.suppliers_empty_message),
                testTag = "suppliers_empty_state",
              )
              Button(
                onClick = onCreateSupplierClick,
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("suppliers_empty_create_button"),
              ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.suppliers_action_add_first))
              }
            }
          }
        } else if (
          state.statusFilter == SupplierStatusFilter.ARCHIVED &&
            state.archivedSupplierCount == 0 &&
            state.searchQuery.isBlank()
        ) {
          item {
            EmptyStateCard(
              icon = Icons.Filled.LocalShipping,
              title = stringResource(R.string.suppliers_archived_empty_title),
              message = stringResource(R.string.suppliers_archived_empty_message),
              testTag = "suppliers_archived_empty_state",
            )
          }
        } else if (state.items.isEmpty()) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              EmptyStateCard(
                icon = Icons.Filled.Search,
                title = stringResource(R.string.suppliers_filtered_empty_title),
                message = stringResource(R.string.suppliers_filtered_empty_message),
                testTag = "suppliers_filtered_empty_state",
              )
              OutlinedButton(
                onClick = viewModel::resetFilters,
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("suppliers_reset_filters_button"),
              ) {
                Text(stringResource(R.string.action_reset_filters))
              }
            }
          }
        } else {
          items(items = state.items, key = { it.supplier.id }) { item ->
            SupplierDirectoryCard(
              item = item,
              onClick = { onSupplierClick(item.supplier.id) },
              onWhatsAppClick = {
                if (item.hasValidWhatsAppNumber) {
                  whatsAppTarget = item
                } else {
                  scope.launch {
                    snackbarHostState.showSnackbar(
                      context.getString(R.string.supplier_whatsapp_unavailable_notice)
                    )
                  }
                }
              },
            )
          }
        }
      }
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp),
    )

    ExtendedFloatingActionButton(
      onClick = onCreateSupplierClick,
      icon = { Icon(imageVector = Icons.Filled.Add, contentDescription = null) },
      text = { Text(stringResource(R.string.suppliers_action_add)) },
      containerColor = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .padding(16.dp)
          .minimumInteractiveComponentSize()
          .testTag("add_supplier_fab"),
    )
  }

  val target = whatsAppTarget
  val targetE164 = target?.whatsAppTargetE164
  if (target != null && targetE164 != null) {
    WhatsAppMessageBottomSheet(
      customerName = target.supplier.name,
      targetE164Phone = targetE164,
      defaultTemplate = state.defaultWhatsAppTemplate,
      onSaveDefaultTemplate = viewModel::saveDefaultWhatsAppTemplate,
      onResetDefaultTemplate = viewModel::resetDefaultWhatsAppTemplate,
      onDismiss = { whatsAppTarget = null },
      onFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
      defaultTemplateResetValue = WhatsAppLinkBuilder.DEFAULT_SUPPLIER_MESSAGE_TEMPLATE,
    )
  }
}

@Composable
private fun SupplierMetricColumn(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.padding(horizontal = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = value,
      style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
      color = MaterialTheme.colorScheme.onSurface,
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
private fun SupplierDirectoryCard(
  item: SupplierListItemUi,
  onClick: () -> Unit,
  onWhatsAppClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = KekBatikThemeTokens.extended
  val supplier = item.supplier
  val containerColor =
    if (supplier.isActive) MaterialTheme.colorScheme.surface
    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)

  Card(
    onClick = onClick,
    modifier =
      modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("supplier_card_${supplier.id}"),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = containerColor),
    border = BorderStroke(1.dp, extended.cardBorder),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      SupplierAvatarBadge(name = supplier.name, isActive = supplier.isActive)
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = supplier.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          if (!supplier.isActive) {
            Spacer(modifier = Modifier.width(8.dp))
            StatusBadge(
              label = stringResource(R.string.status_archived),
              tone = BadgeTone.NEUTRAL,
            )
          }
        }

        if (!supplier.contactPerson.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(2.dp))
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Filled.Person,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = supplier.contactPerson,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        if (item.hasValidPrimaryPhone) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Filled.Phone,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = item.formattedPrimaryPhone,
              style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        } else {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Warning,
              contentDescription = null,
              tint = extended.warning,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text =
                item.formattedPrimaryPhone.ifBlank {
                  stringResource(R.string.supplier_invalid_phone_badge)
                },
              style = MaterialTheme.typography.bodySmall,
              color = extended.warning,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (item.hasDistinctWhatsApp && item.formattedWhatsAppPhone != null) {
          Spacer(modifier = Modifier.height(4.dp))
          Surface(
            color = extended.successContainer.copy(alpha = 0.7f),
            shape = MaterialTheme.shapes.extraSmall,
          ) {
            Text(
              text = "WA: ${item.formattedWhatsAppPhone}",
              style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
              color = extended.success,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      Spacer(modifier = Modifier.width(6.dp))

      IconButton(
        onClick = onWhatsAppClick,
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .testTag("supplier_whatsapp_button_${supplier.id}"),
      ) {
        Icon(
          imageVector = Icons.Filled.Forum,
          contentDescription = "WhatsApp ${supplier.name}",
          tint =
            if (item.hasValidWhatsAppNumber) extended.success
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
        )
      }
    }
  }
}
