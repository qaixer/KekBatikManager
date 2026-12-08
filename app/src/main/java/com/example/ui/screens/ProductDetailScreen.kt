package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Unarchive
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.entity.ProductVariantEntity
import com.example.domain.util.MoneyFormatter
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProductHeroImageCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KekBatikThemeTokens
import com.example.ui.viewmodel.ProductDetailViewModel
import com.example.ui.viewmodel.VariantFormSheetState

@Composable
fun ProductDetailScreen(
  viewModel: ProductDetailViewModel,
  onEditProductClick: (Long) -> Unit,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }
  val extended = KekBatikThemeTokens.extended

  val photoPickerLauncher =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        viewModel.onPhotoPicked(uri)
      }
    }

  LaunchedEffect(state.snackbarMessage) {
    val msg = state.snackbarMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearSnackbar()
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    when {
      state.isLoading -> {
        Box(
          modifier = Modifier.fillMaxSize().padding(innerPadding),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator()
        }
      }
      state.productNotFound || state.product == null -> {
        Box(
          modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            modifier = Modifier.widthIn(max = 480.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            EmptyStateCard(
              icon = Icons.Filled.Layers,
              title = stringResource(R.string.product_not_found_title),
              message = stringResource(R.string.product_not_found_message),
              testTag = "product_not_found_state",
            )
            OutlinedButton(onClick = onNavigateBack) {
              Text(stringResource(R.string.action_back))
            }
          }
        }
      }
      else -> {
        val product = state.product!!
        Box(
          modifier = Modifier.fillMaxSize().padding(innerPadding),
          contentAlignment = Alignment.TopCenter,
        ) {
          LazyColumn(
            modifier =
              Modifier.fillMaxSize().widthIn(max = 840.dp).testTag("product_detail_screen_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            item {
              ProductHeroImageCard(
                imageFile = state.primaryImageFile,
                previewUri = null,
                isMissingFile = state.isImageFileMissing,
                hasImageOrPreview = state.primaryImageRecord != null,
                isBusy = state.isMutatingImage,
                productName = product.name,
                onPickImage = {
                  photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                },
                onRemoveImage = viewModel::removePrimaryPhoto,
              )
            }

            item {
              Card(
                modifier = Modifier.fillMaxWidth().testTag("product_detail_info_card"),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, extended.cardBorder),
              ) {
                Column(modifier = Modifier.padding(18.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = product.name,
                      style = MaterialTheme.typography.headlineMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                      modifier = Modifier.weight(1f).testTag("product_detail_name"),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusBadge(
                      label =
                        stringResource(
                          if (product.isActive) R.string.status_active else R.string.status_archived
                        ),
                      tone = if (product.isActive) BadgeTone.SUCCESS else BadgeTone.NEUTRAL,
                      modifier = Modifier.testTag("product_detail_status_badge"),
                    )
                  }

                  if (!product.category.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                      color = MaterialTheme.colorScheme.secondaryContainer,
                      shape = MaterialTheme.shapes.extraSmall,
                    ) {
                      Text(
                        text = product.category,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier =
                          Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("product_detail_category"),
                      )
                    }
                  }

                  Spacer(modifier = Modifier.height(10.dp))
                  Text(
                    text =
                      product.description?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.product_no_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color =
                      if (product.description.isNullOrBlank())
                        MaterialTheme.colorScheme.onSurfaceVariant
                      else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("product_detail_description"),
                  )

                  Spacer(modifier = Modifier.height(16.dp))
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    OutlinedButton(
                      onClick = { onEditProductClick(product.id) },
                      modifier =
                        Modifier.weight(1f)
                          .minimumInteractiveComponentSize()
                          .testTag("edit_product_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(stringResource(R.string.product_action_edit))
                    }

                    if (product.isActive) {
                      OutlinedButton(
                        onClick = viewModel::requestArchiveProduct,
                        colors =
                          ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                          ),
                        modifier =
                          Modifier.weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("archive_product_button"),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.Archive,
                          contentDescription = null,
                          modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.product_action_archive))
                      }
                    } else {
                      Button(
                        onClick = viewModel::restoreProduct,
                        modifier =
                          Modifier.weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("restore_product_button"),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.Unarchive,
                          contentDescription = null,
                          modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.product_action_restore))
                      }
                    }
                  }
                }
              }
            }

            item {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = stringResource(R.string.variants_section_title, state.variants.size),
                  style = MaterialTheme.typography.titleLarge,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Button(
                  onClick = viewModel::openCreateVariantSheet,
                  enabled = product.isActive,
                  modifier =
                    Modifier.minimumInteractiveComponentSize().testTag("add_variant_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(stringResource(R.string.variant_action_add))
                }
              }
              if (!product.isActive) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = stringResource(R.string.product_archived_variant_notice),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.testTag("product_archived_variant_notice"),
                )
              }
            }

            if (state.variants.isEmpty()) {
              item {
                EmptyStateCard(
                  icon = Icons.Filled.Layers,
                  title = stringResource(R.string.variants_empty_title),
                  message = stringResource(R.string.variants_empty_message),
                  testTag = "variants_empty_state",
                )
              }
            } else {
              items(items = state.variants, key = { it.id }) { variant ->
                VariantItemCard(
                  variant = variant,
                  isParentActive = product.isActive,
                  onEdit = { viewModel.openEditVariantSheet(variant) },
                  onArchive = { viewModel.archiveVariant(variant.id) },
                  onRestore = { viewModel.restoreVariant(variant.id) },
                )
              }
            }
          }
        }
      }
    }
  }

  if (state.showArchiveProductDialog && state.product != null) {
    val activeVariantsCount = state.variants.count { it.isActive }
    AlertDialog(
      onDismissRequest = viewModel::dismissArchiveProductDialog,
      modifier = Modifier.testTag("archive_product_confirm_dialog"),
      title = { Text(stringResource(R.string.archive_product_dialog_title)) },
      text = {
        Text(
          stringResource(
            R.string.archive_product_dialog_message,
            state.product!!.name,
            activeVariantsCount,
          )
        )
      },
      confirmButton = {
        Button(
          onClick = viewModel::confirmArchiveProduct,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          modifier = Modifier.testTag("confirm_archive_product_button"),
        ) {
          Text(stringResource(R.string.product_action_archive))
        }
      },
      dismissButton = {
        TextButton(
          onClick = viewModel::dismissArchiveProductDialog,
          modifier = Modifier.testTag("cancel_archive_product_button"),
        ) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }

  state.variantSheet?.let { sheetState ->
    VariantEditorDialog(
      state = sheetState,
      onNameChanged = viewModel::onVariantNameChanged,
      onPriceChanged = viewModel::onVariantPriceChanged,
      onWeightChanged = viewModel::onVariantWeightChanged,
      onSkuChanged = viewModel::onVariantSkuChanged,
      onToggleAdvanced = viewModel::toggleAdvancedDetails,
      onSave = viewModel::saveVariant,
      onDismiss = viewModel::dismissVariantSheet,
    )
  }
}

@Composable
private fun VariantItemCard(
  variant: ProductVariantEntity,
  isParentActive: Boolean,
  onEdit: () -> Unit,
  onArchive: () -> Unit,
  onRestore: () -> Unit,
) {
  val extended = KekBatikThemeTokens.extended
  val containerColor =
    if (variant.isActive) MaterialTheme.colorScheme.surface
    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)

  Card(
    modifier = Modifier.fillMaxWidth().testTag("variant_card_${variant.id}"),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = containerColor),
    border = BorderStroke(1.dp, extended.cardBorder),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = variant.variantName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = MoneyFormatter.formatSen(variant.sellingPriceSen),
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.primary,
          )
        }
        StatusBadge(
          label =
            stringResource(
              if (variant.isActive) R.string.status_active else R.string.status_archived
            ),
          tone = if (variant.isActive) BadgeTone.SUCCESS else BadgeTone.NEUTRAL,
        )
      }

      if (variant.weightGrams != null || !variant.sku.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          variant.weightGrams?.let { grams ->
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer,
              shape = MaterialTheme.shapes.extraSmall,
            ) {
              Text(
                text = stringResource(R.string.variant_weight_badge, grams),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }
          variant.sku?.takeIf { it.isNotBlank() }?.let { sku ->
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant,
              shape = MaterialTheme.shapes.extraSmall,
            ) {
              Text(
                text = stringResource(R.string.variant_sku_badge, sku),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(
          onClick = onEdit,
          modifier =
            Modifier.minimumInteractiveComponentSize().testTag("edit_variant_button_${variant.id}"),
        ) {
          Icon(imageVector = Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(stringResource(R.string.action_edit))
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (variant.isActive) {
          TextButton(
            onClick = onArchive,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("archive_variant_button_${variant.id}"),
          ) {
            Icon(imageVector = Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.action_archive))
          }
        } else {
          TextButton(
            onClick = onRestore,
            enabled = isParentActive,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("restore_variant_button_${variant.id}"),
          ) {
            Icon(imageVector = Icons.Filled.Unarchive, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.action_restore))
          }
        }
      }
    }
  }
}

@Composable
private fun VariantEditorDialog(
  state: VariantFormSheetState,
  onNameChanged: (String) -> Unit,
  onPriceChanged: (String) -> Unit,
  onWeightChanged: (String) -> Unit,
  onSkuChanged: (String) -> Unit,
  onToggleAdvanced: () -> Unit,
  onSave: () -> Unit,
  onDismiss: () -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 24.dp)
          .widthIn(max = 520.dp)
          .testTag("variant_editor_dialog"),
      shape = MaterialTheme.shapes.large,
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 4.dp,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text =
            stringResource(
              if (state.isEditMode) R.string.variant_dialog_title_edit
              else R.string.variant_dialog_title_add
            ),
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )

        OutlinedTextField(
          value = state.variantName,
          onValueChange = onNameChanged,
          label = { Text(stringResource(R.string.variant_field_name_label)) },
          placeholder = { Text(stringResource(R.string.variant_field_name_placeholder)) },
          isError = state.nameError != null,
          supportingText =
            state.nameError?.let { err ->
              { Text(text = err, modifier = Modifier.testTag("variant_name_error")) }
            },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("variant_name_input"),
        )

        OutlinedTextField(
          value = state.priceRmInput,
          onValueChange = onPriceChanged,
          label = { Text(stringResource(R.string.variant_field_price_label)) },
          prefix = { Text("RM ") },
          placeholder = { Text("28.00") },
          isError = state.priceError != null,
          supportingText =
            state.priceError?.let { err ->
              { Text(text = err, modifier = Modifier.testTag("variant_price_error")) }
            }
              ?: { Text(stringResource(R.string.variant_field_price_helper)) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("variant_price_input"),
        )

        OutlinedTextField(
          value = state.weightGramsInput,
          onValueChange = onWeightChanged,
          label = { Text(stringResource(R.string.variant_field_weight_label)) },
          suffix = { Text("g") },
          placeholder = { Text("500") },
          isError = state.weightError != null,
          supportingText =
            state.weightError?.let { err ->
              { Text(text = err, modifier = Modifier.testTag("variant_weight_error")) }
            },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.fillMaxWidth().testTag("variant_weight_input"),
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clickable(onClick = onToggleAdvanced)
              .padding(vertical = 4.dp)
              .testTag("variant_advanced_toggle"),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.variant_advanced_details_title),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = stringResource(R.string.variant_advanced_details_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Icon(
            imageVector =
              if (state.advancedExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = stringResource(R.string.variant_advanced_details_title),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        AnimatedVisibility(visible = state.advancedExpanded) {
          OutlinedTextField(
            value = state.skuInput,
            onValueChange = onSkuChanged,
            label = { Text(stringResource(R.string.variant_field_sku_label)) },
            placeholder = { Text("KB-CLS-500") },
            isError = state.skuError != null,
            supportingText =
              state.skuError?.let { err ->
                { Text(text = err, modifier = Modifier.testTag("variant_sku_error")) }
              }
                ?: { Text(stringResource(R.string.variant_field_sku_helper)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("variant_sku_input"),
          )
        }

        if (state.generalError != null) {
          Text(
            text = state.generalError,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("variant_general_error"),
          )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(
            onClick = onDismiss,
            enabled = !state.isSaving,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("variant_cancel_button"),
          ) {
            Text(stringResource(R.string.action_cancel))
          }
          Spacer(modifier = Modifier.width(8.dp))
          Button(
            onClick = onSave,
            enabled = !state.isSaving,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("variant_save_button"),
          ) {
            Text(
              stringResource(
                if (state.isEditMode) R.string.action_save_changes else R.string.variant_action_save
              )
            )
          }
        }
      }
    }
  }
}
