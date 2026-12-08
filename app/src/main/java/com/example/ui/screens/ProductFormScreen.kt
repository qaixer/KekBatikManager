package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ProductHeroImageCard
import com.example.ui.viewmodel.ProductFormViewModel

@Composable
fun ProductFormScreen(
  viewModel: ProductFormViewModel,
  onSaved: (Long) -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()

  val photoPickerLauncher =
    rememberLauncherForActivityResult(contract = ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        viewModel.onImagePicked(uri)
      }
    }

  LaunchedEffect(state.savedProductId) {
    val savedId = state.savedProductId
    if (savedId != null) {
      viewModel.consumeSavedNavigation()
      onSaved(savedId)
    }
  }

  when {
    state.isLoading -> {
      Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    }
    state.productNotFound -> {
      Box(
        modifier = modifier.fillMaxSize().padding(16.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          modifier = Modifier.widthIn(max = 480.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          EmptyStateCard(
            icon = Icons.Filled.Cake,
            title = stringResource(R.string.product_not_found_title),
            message = stringResource(R.string.product_not_found_message),
            testTag = "product_form_not_found_state",
          )
          OutlinedButton(onClick = onCancel) {
            Text(stringResource(R.string.action_back))
          }
        }
      }
    }
    else -> {
      val effectiveExistingFile =
        if (state.removeExistingImageOnSave) null else state.existingImageFile
      val effectiveMissingFlag =
        !state.removeExistingImageOnSave && state.stagedNewImageUri == null && state.isExistingImageMissing
      val hasImageOrPreview =
        state.stagedNewImageUri != null ||
          (!state.removeExistingImageOnSave && state.existingImageRecord != null)

      Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
          modifier =
            Modifier.fillMaxSize()
              .widthIn(max = 840.dp)
              .verticalScroll(rememberScrollState())
              .padding(16.dp)
              .testTag("product_form_screen"),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          ProductHeroImageCard(
            imageFile = effectiveExistingFile,
            previewUri = state.stagedNewImageUri,
            isMissingFile = effectiveMissingFlag,
            hasImageOrPreview = hasImageOrPreview,
            isBusy = state.isSaving,
            productName = state.name.ifBlank { stringResource(R.string.product_default_name) },
            onPickImage = {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            onRemoveImage = viewModel::onRemoveImage,
          )

          OutlinedTextField(
            value = state.name,
            onValueChange = viewModel::onNameChanged,
            label = { Text(stringResource(R.string.product_field_name_label)) },
            placeholder = { Text(stringResource(R.string.product_field_name_placeholder)) },
            isError = state.nameError != null,
            supportingText =
              state.nameError?.let { err ->
                { Text(text = err, modifier = Modifier.testTag("product_name_error")) }
              },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("product_name_input"),
          )

          OutlinedTextField(
            value = state.category,
            onValueChange = viewModel::onCategoryChanged,
            label = { Text(stringResource(R.string.product_field_category_label)) },
            placeholder = { Text(stringResource(R.string.product_field_category_placeholder)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("product_category_input"),
          )

          OutlinedTextField(
            value = state.description,
            onValueChange = viewModel::onDescriptionChanged,
            label = { Text(stringResource(R.string.product_field_description_label)) },
            placeholder = { Text(stringResource(R.string.product_field_description_placeholder)) },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth().testTag("product_description_input"),
          )

          if (state.errorMessage != null) {
            Card(
              colors =
                CardDefaults.cardColors(
                  containerColor = MaterialTheme.colorScheme.errorContainer
                ),
              modifier = Modifier.fillMaxWidth().testTag("product_form_error_banner"),
            ) {
              Text(
                text = state.errorMessage!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(12.dp),
              )
            }
          }

          Spacer(modifier = Modifier.height(4.dp))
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
                  .testTag("cancel_product_button"),
            ) {
              Text(stringResource(R.string.action_cancel))
            }
            Button(
              onClick = viewModel::saveProduct,
              enabled = !state.isSaving,
              modifier =
                Modifier.weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("save_product_button"),
            ) {
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                stringResource(
                  if (state.isEditMode) R.string.action_save_changes
                  else R.string.product_action_create
                )
              )
            }
          }
        }
      }
    }
  }
}
