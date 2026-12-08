package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.ProductImageEntity
import com.example.data.repository.ProductImageRepository
import com.example.data.repository.ProductRepository
import com.example.data.storage.LocalImageStorageManager
import com.example.domain.validation.ProductValidationException
import com.example.domain.validation.ProductValidationField
import com.example.domain.validation.ProductValidator
import com.example.domain.validation.ValidationResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class ProductFormUiState(
  val isEditMode: Boolean = false,
  val isLoading: Boolean = false,
  val productNotFound: Boolean = false,
  val name: String = "",
  val category: String = "",
  val description: String = "",
  val nameError: String? = null,
  val existingImageRecord: ProductImageEntity? = null,
  val existingImageFile: File? = null,
  val isExistingImageMissing: Boolean = false,
  val stagedNewImageUri: Uri? = null,
  val removeExistingImageOnSave: Boolean = false,
  val isSaving: Boolean = false,
  val savedProductId: Long? = null,
  val errorMessage: String? = null,
)

class ProductFormViewModel(
  private val productId: Long?,
  private val productRepository: ProductRepository,
  private val productImageRepository: ProductImageRepository,
  private val imageStorageManager: LocalImageStorageManager,
) : ViewModel() {

  private val _uiState =
    MutableStateFlow(
      ProductFormUiState(
        isEditMode = productId != null,
        isLoading = productId != null,
      )
    )
  val uiState: StateFlow<ProductFormUiState> = _uiState.asStateFlow()

  init {
    if (productId != null) {
      loadExistingProduct(productId)
    }
  }

  private fun loadExistingProduct(id: Long) {
    viewModelScope.launch {
      val details = productRepository.getProductWithDetails(id)
      if (details == null) {
        _uiState.update { it.copy(isLoading = false, productNotFound = true) }
        return@launch
      }
      val primaryImage =
        details.images
          .filter { it.productVariantId == null }
          .sortedWith(
            compareByDescending<ProductImageEntity> { it.isPrimary }
              .thenBy { it.sortOrder }
              .thenBy { it.id }
          )
          .firstOrNull()
      val resolvedFile =
        primaryImage?.let { img ->
          imageStorageManager.resolveExistingFileOrNull(img.relativePath)
            ?: imageStorageManager.resolveExistingFileOrNull(img.thumbnailRelativePath)
        }
      _uiState.update {
        it.copy(
          isLoading = false,
          productNotFound = false,
          name = details.product.name,
          category = details.product.category.orEmpty(),
          description = details.product.description.orEmpty(),
          existingImageRecord = primaryImage,
          existingImageFile = resolvedFile,
          isExistingImageMissing = primaryImage != null && resolvedFile == null,
        )
      }
    }
  }

  fun onNameChanged(value: String) {
    _uiState.update { it.copy(name = value, nameError = null, errorMessage = null) }
  }

  fun onCategoryChanged(value: String) {
    _uiState.update { it.copy(category = value, errorMessage = null) }
  }

  fun onDescriptionChanged(value: String) {
    _uiState.update { it.copy(description = value, errorMessage = null) }
  }

  fun onImagePicked(uri: Uri) {
    _uiState.update {
      it.copy(
        stagedNewImageUri = uri,
        removeExistingImageOnSave = false,
        errorMessage = null,
      )
    }
  }

  fun onRemoveImage() {
    _uiState.update { state ->
      if (state.stagedNewImageUri != null) {
        state.copy(stagedNewImageUri = null)
      } else if (state.existingImageRecord != null) {
        state.copy(removeExistingImageOnSave = true)
      } else {
        state
      }
    }
  }

  fun saveProduct() {
    val current = _uiState.value
    if (current.isSaving) return

    when (val nameResult = ProductValidator.validateProductName(current.name)) {
      is ValidationResult.Invalid -> {
        _uiState.update { it.copy(nameError = nameResult.message) }
        return
      }
      is ValidationResult.Valid -> {
        _uiState.update { it.copy(isSaving = true, nameError = null, errorMessage = null) }
        viewModelScope.launch {
          try {
            val targetProductId =
              if (productId == null) {
                productRepository.createProduct(
                  name = nameResult.value,
                  description = current.description,
                  category = current.category,
                )
              } else {
                productRepository.updateProduct(
                  productId = productId,
                  name = nameResult.value,
                  description = current.description,
                  category = current.category,
                )
                productId
              }

            var imageWarning: String? = null
            if (current.stagedNewImageUri != null) {
              try {
                productImageRepository.replacePrimaryProductImage(
                  productId = targetProductId,
                  uri = current.stagedNewImageUri,
                )
              } catch (imgErr: Exception) {
                imageWarning = imgErr.message ?: "Product saved, but photo could not be stored."
              }
            } else if (current.removeExistingImageOnSave) {
              productImageRepository.removePrimaryProductImage(productId = targetProductId)
            }

            _uiState.update {
              it.copy(
                isSaving = false,
                savedProductId = targetProductId,
                errorMessage = imageWarning,
              )
            }
          } catch (e: ProductValidationException) {
            _uiState.update {
              it.copy(
                isSaving = false,
                nameError =
                  if (e.field == ProductValidationField.PRODUCT_NAME) e.message else null,
                errorMessage =
                  if (e.field != ProductValidationField.PRODUCT_NAME) e.message else null,
              )
            }
          } catch (e: Exception) {
            _uiState.update {
              it.copy(
                isSaving = false,
                errorMessage = e.message ?: "Unable to save product.",
              )
            }
          }
        }
      }
    }
  }

  fun consumeSavedNavigation() {
    _uiState.update { it.copy(savedProductId = null) }
  }

  fun clearError() {
    _uiState.update { it.copy(errorMessage = null) }
  }
}
