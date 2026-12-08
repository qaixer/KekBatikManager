package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductImageEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.repository.ProductImageRepository
import com.example.data.repository.ProductRepository
import com.example.data.storage.LocalImageStorageManager
import com.example.domain.util.MoneyFormatter
import com.example.domain.validation.ProductValidationException
import com.example.domain.validation.ProductValidationField
import com.example.domain.validation.ProductValidator
import com.example.domain.validation.ValidationResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class VariantFormSheetState(
  val editingVariantId: Long? = null,
  val variantName: String = "",
  val priceRmInput: String = "",
  val weightGramsInput: String = "",
  val skuInput: String = "",
  val advancedExpanded: Boolean = false,
  val nameError: String? = null,
  val priceError: String? = null,
  val weightError: String? = null,
  val skuError: String? = null,
  val generalError: String? = null,
  val isSaving: Boolean = false,
) {
  val isEditMode: Boolean
    get() = editingVariantId != null
}

data class ProductDetailUiState(
  val isLoading: Boolean = true,
  val productNotFound: Boolean = false,
  val product: ProductEntity? = null,
  val variants: List<ProductVariantEntity> = emptyList(),
  val primaryImageRecord: ProductImageEntity? = null,
  val primaryImageFile: File? = null,
  val isImageFileMissing: Boolean = false,
  val isMutatingImage: Boolean = false,
  val showArchiveProductDialog: Boolean = false,
  val variantSheet: VariantFormSheetState? = null,
  val snackbarMessage: String? = null,
)

private data class DetailInteractionState(
  val isMutatingImage: Boolean = false,
  val showArchiveProductDialog: Boolean = false,
  val variantSheet: VariantFormSheetState? = null,
  val snackbarMessage: String? = null,
  val fileCheckTick: Int = 0,
)

class ProductDetailViewModel(
  private val productId: Long,
  private val productRepository: ProductRepository,
  private val productImageRepository: ProductImageRepository,
  private val imageStorageManager: LocalImageStorageManager,
) : ViewModel() {

  private val interactionState = MutableStateFlow(DetailInteractionState())

  val uiState: StateFlow<ProductDetailUiState> =
    combine(
        productRepository.observeProductWithDetails(productId),
        interactionState,
      ) { details, interaction ->
        if (details == null) {
          ProductDetailUiState(
            isLoading = false,
            productNotFound = true,
            snackbarMessage = interaction.snackbarMessage,
          )
        } else {
          val sortedVariants =
            details.variants.sortedWith(
              compareByDescending<ProductVariantEntity> { it.isActive }
                .thenBy { it.variantName.lowercase() }
            )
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

          ProductDetailUiState(
            isLoading = false,
            productNotFound = false,
            product = details.product,
            variants = sortedVariants,
            primaryImageRecord = primaryImage,
            primaryImageFile = resolvedFile,
            isImageFileMissing = primaryImage != null && resolvedFile == null,
            isMutatingImage = interaction.isMutatingImage,
            showArchiveProductDialog = interaction.showArchiveProductDialog,
            variantSheet = interaction.variantSheet,
            snackbarMessage = interaction.snackbarMessage,
          )
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProductDetailUiState(),
      )

  fun requestArchiveProduct() {
    interactionState.update { it.copy(showArchiveProductDialog = true) }
  }

  fun dismissArchiveProductDialog() {
    interactionState.update { it.copy(showArchiveProductDialog = false) }
  }

  fun confirmArchiveProduct() {
    viewModelScope.launch {
      try {
        productRepository.archiveProduct(productId)
        interactionState.update {
          it.copy(
            showArchiveProductDialog = false,
            snackbarMessage = "Product and its active variants were archived.",
          )
        }
      } catch (e: Exception) {
        interactionState.update {
          it.copy(
            showArchiveProductDialog = false,
            snackbarMessage = e.message ?: "Unable to archive product.",
          )
        }
      }
    }
  }

  fun restoreProduct() {
    viewModelScope.launch {
      try {
        productRepository.restoreProduct(productId)
        interactionState.update {
          it.copy(
            snackbarMessage =
              "Product restored. Archived variants remain archived until manually restored.",
          )
        }
      } catch (e: Exception) {
        interactionState.update {
          it.copy(snackbarMessage = e.message ?: "Unable to restore product.")
        }
      }
    }
  }

  fun openCreateVariantSheet() {
    val currentProduct = uiState.value.product
    if (currentProduct == null || !currentProduct.isActive) {
      interactionState.update {
        it.copy(snackbarMessage = "Restore the product before adding variants.")
      }
      return
    }
    interactionState.update { it.copy(variantSheet = VariantFormSheetState()) }
  }

  fun openEditVariantSheet(variant: ProductVariantEntity) {
    interactionState.update {
      it.copy(
        variantSheet =
          VariantFormSheetState(
            editingVariantId = variant.id,
            variantName = variant.variantName,
            priceRmInput = MoneyFormatter.formatSen(variant.sellingPriceSen, includePrefix = false),
            weightGramsInput = variant.weightGrams?.toString().orEmpty(),
            skuInput = variant.sku.orEmpty(),
            advancedExpanded = !variant.sku.isNullOrBlank(),
          )
      )
    }
  }

  fun dismissVariantSheet() {
    interactionState.update { it.copy(variantSheet = null) }
  }

  fun onVariantNameChanged(value: String) {
    interactionState.update { state ->
      state.copy(
        variantSheet =
          state.variantSheet?.copy(
            variantName = value,
            nameError = null,
            generalError = null,
          )
      )
    }
  }

  fun onVariantPriceChanged(value: String) {
    interactionState.update { state ->
      state.copy(
        variantSheet =
          state.variantSheet?.copy(
            priceRmInput = value,
            priceError = null,
            generalError = null,
          )
      )
    }
  }

  fun onVariantWeightChanged(value: String) {
    interactionState.update { state ->
      state.copy(
        variantSheet =
          state.variantSheet?.copy(
            weightGramsInput = value,
            weightError = null,
            generalError = null,
          )
      )
    }
  }

  fun onVariantSkuChanged(value: String) {
    interactionState.update { state ->
      state.copy(
        variantSheet =
          state.variantSheet?.copy(
            skuInput = value,
            skuError = null,
            generalError = null,
          )
      )
    }
  }

  fun toggleAdvancedDetails() {
    interactionState.update { state ->
      val sheet = state.variantSheet ?: return@update state
      state.copy(variantSheet = sheet.copy(advancedExpanded = !sheet.advancedExpanded))
    }
  }

  fun saveVariant() {
    val sheet = interactionState.value.variantSheet ?: return
    if (sheet.isSaving) return

    val nameResult = ProductValidator.validateVariantName(sheet.variantName)
    val priceResult = ProductValidator.validateSellingPriceInput(sheet.priceRmInput)
    val weightResult = ProductValidator.validateOptionalWeightInput(sheet.weightGramsInput)

    val nameError = (nameResult as? ValidationResult.Invalid)?.message
    val priceError = (priceResult as? ValidationResult.Invalid)?.message
    val weightError = (weightResult as? ValidationResult.Invalid)?.message

    if (nameError != null || priceError != null || weightError != null) {
      interactionState.update { state ->
        state.copy(
          variantSheet =
            sheet.copy(
              nameError = nameError,
              priceError = priceError,
              weightError = weightError,
              generalError = null,
            )
        )
      }
      return
    }

    val validName = (nameResult as ValidationResult.Valid).value
    val validPriceSen = (priceResult as ValidationResult.Valid).value
    val validWeight = (weightResult as ValidationResult.Valid).value
    val normalizedSku = ProductValidator.normalizeOptionalSku(sheet.skuInput)

    interactionState.update { state ->
      state.copy(variantSheet = sheet.copy(isSaving = true, generalError = null))
    }

    viewModelScope.launch {
      try {
        if (sheet.editingVariantId == null) {
          productRepository.createVariant(
            productId = productId,
            variantName = validName,
            sellingPriceSen = validPriceSen,
            sku = normalizedSku,
            weightGrams = validWeight,
          )
          interactionState.update {
            it.copy(
              variantSheet = null,
              snackbarMessage = "Variant '$validName' added.",
            )
          }
        } else {
          productRepository.updateVariant(
            variantId = sheet.editingVariantId,
            variantName = validName,
            sellingPriceSen = validPriceSen,
            sku = normalizedSku,
            weightGrams = validWeight,
          )
          interactionState.update {
            it.copy(
              variantSheet = null,
              snackbarMessage = "Variant '$validName' updated.",
            )
          }
        }
      } catch (e: ProductValidationException) {
        interactionState.update { state ->
          val currentSheet = state.variantSheet ?: return@update state
          state.copy(
            variantSheet =
              when (e.field) {
                ProductValidationField.VARIANT_NAME ->
                  currentSheet.copy(isSaving = false, nameError = e.message)
                ProductValidationField.SELLING_PRICE ->
                  currentSheet.copy(isSaving = false, priceError = e.message)
                ProductValidationField.WEIGHT_GRAMS ->
                  currentSheet.copy(isSaving = false, weightError = e.message)
                ProductValidationField.SKU ->
                  currentSheet.copy(
                    isSaving = false,
                    skuError = e.message,
                    advancedExpanded = true,
                  )
                else -> currentSheet.copy(isSaving = false, generalError = e.message)
              }
          )
        }
      } catch (e: Exception) {
        interactionState.update { state ->
          val currentSheet = state.variantSheet ?: return@update state
          state.copy(
            variantSheet =
              currentSheet.copy(
                isSaving = false,
                generalError = e.message ?: "Unable to save variant.",
              )
          )
        }
      }
    }
  }

  fun archiveVariant(variantId: Long) {
    viewModelScope.launch {
      try {
        productRepository.archiveVariant(variantId)
        interactionState.update { it.copy(snackbarMessage = "Variant archived.") }
      } catch (e: Exception) {
        interactionState.update {
          it.copy(snackbarMessage = e.message ?: "Unable to archive variant.")
        }
      }
    }
  }

  fun restoreVariant(variantId: Long) {
    viewModelScope.launch {
      try {
        productRepository.restoreVariant(variantId)
        interactionState.update { it.copy(snackbarMessage = "Variant restored.") }
      } catch (e: Exception) {
        interactionState.update {
          it.copy(snackbarMessage = e.message ?: "Unable to restore variant.")
        }
      }
    }
  }

  fun onPhotoPicked(uri: Uri) {
    if (interactionState.value.isMutatingImage) return
    interactionState.update { it.copy(isMutatingImage = true) }
    viewModelScope.launch {
      try {
        productImageRepository.replacePrimaryProductImage(productId = productId, uri = uri)
        interactionState.update {
          it.copy(
            isMutatingImage = false,
            fileCheckTick = it.fileCheckTick + 1,
            snackbarMessage = "Product photo updated.",
          )
        }
      } catch (e: Exception) {
        interactionState.update {
          it.copy(
            isMutatingImage = false,
            snackbarMessage = e.message ?: "Unable to save selected image.",
          )
        }
      }
    }
  }

  fun removePrimaryPhoto() {
    if (interactionState.value.isMutatingImage) return
    interactionState.update { it.copy(isMutatingImage = true) }
    viewModelScope.launch {
      try {
        productImageRepository.removePrimaryProductImage(productId = productId)
        interactionState.update {
          it.copy(
            isMutatingImage = false,
            fileCheckTick = it.fileCheckTick + 1,
            snackbarMessage = "Product photo removed.",
          )
        }
      } catch (e: Exception) {
        interactionState.update {
          it.copy(
            isMutatingImage = false,
            snackbarMessage = e.message ?: "Unable to remove product photo.",
          )
        }
      }
    }
  }

  fun refreshImageStatus() {
    interactionState.update { it.copy(fileCheckTick = it.fileCheckTick + 1) }
  }

  fun clearSnackbar() {
    interactionState.update { it.copy(snackbarMessage = null) }
  }
}
