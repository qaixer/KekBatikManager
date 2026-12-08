package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.model.ProductWithVariantsAndImages
import com.example.data.repository.ProductImageRepository
import com.example.data.repository.ProductRepository
import com.example.data.repository.RecipeRepository
import com.example.data.storage.LocalImageStorageManager
import com.example.domain.util.MoneyFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.io.File

enum class ProductStatusFilter {
  ACTIVE,
  ARCHIVED,
  ALL,
}

data class ProductListItemUi(
  val productId: Long,
  val name: String,
  val description: String?,
  val category: String?,
  val isActive: Boolean,
  val activeVariantCount: Int,
  val totalVariantCount: Int,
  val priceSummary: String,
  val thumbnailFile: File?,
  val hasImageRecord: Boolean,
  val isImageFileMissing: Boolean,
)

data class ProductsUiState(
  val items: List<ProductListItemUi> = emptyList(),
  val totalProductCount: Int = 0,
  val activeProductCount: Int = 0,
  val archivedProductCount: Int = 0,
  val activeVariantCount: Int = 0,
  val storedImageCount: Int = 0,
  val activeRecipeCount: Int = 0,
  val searchQuery: String = "",
  val statusFilter: ProductStatusFilter = ProductStatusFilter.ACTIVE,
)

class ProductsViewModel(
  productRepository: ProductRepository,
  productImageRepository: ProductImageRepository,
  recipeRepository: RecipeRepository,
  private val imageStorageManager: LocalImageStorageManager,
) : ViewModel() {

  private val searchQueryFlow = MutableStateFlow("")
  private val statusFilterFlow = MutableStateFlow(ProductStatusFilter.ACTIVE)

  private val filterStateFlow =
    combine(searchQueryFlow, statusFilterFlow) { query, filter -> query to filter }

  val uiState: StateFlow<ProductsUiState> =
    combine(
        productRepository.observeAllProducts(),
        productRepository.observeActiveVariantCount(),
        productImageRepository.observeImageCount(),
        recipeRepository.observeActiveRecipeCount(),
        filterStateFlow,
      ) { allProducts, activeVariantCount, imageCount, recipeCount, (query, filter) ->
        val activeCount = allProducts.count { it.product.isActive }
        val archivedCount = allProducts.size - activeCount
        val trimmedQuery = query.trim()

        val filtered =
          allProducts
            .asSequence()
            .filter { entry ->
              when (filter) {
                ProductStatusFilter.ACTIVE -> entry.product.isActive
                ProductStatusFilter.ARCHIVED -> !entry.product.isActive
                ProductStatusFilter.ALL -> true
              }
            }
            .filter { entry ->
              if (trimmedQuery.isEmpty()) {
                true
              } else {
                entry.product.name.contains(trimmedQuery, ignoreCase = true) ||
                  entry.product.category?.contains(trimmedQuery, ignoreCase = true) == true ||
                  entry.product.description?.contains(trimmedQuery, ignoreCase = true) == true ||
                  entry.variants.any { it.variantName.contains(trimmedQuery, ignoreCase = true) }
              }
            }
            .map { entry -> mapToListItem(entry) }
            .toList()

        ProductsUiState(
          items = filtered,
          totalProductCount = allProducts.size,
          activeProductCount = activeCount,
          archivedProductCount = archivedCount,
          activeVariantCount = activeVariantCount,
          storedImageCount = imageCount,
          activeRecipeCount = recipeCount,
          searchQuery = query,
          statusFilter = filter,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProductsUiState(),
      )

  fun onSearchQueryChange(query: String) {
    searchQueryFlow.value = query
  }

  fun onStatusFilterSelected(filter: ProductStatusFilter) {
    statusFilterFlow.value = filter
  }

  fun resetFilters() {
    searchQueryFlow.value = ""
    statusFilterFlow.value = ProductStatusFilter.ACTIVE
  }

  private fun mapToListItem(entry: ProductWithVariantsAndImages): ProductListItemUi {
    val activeVariants = entry.variants.filter { it.isActive }
    val priceSummary =
      when {
        activeVariants.isEmpty() && entry.variants.isEmpty() -> "No variants yet"
        activeVariants.isEmpty() -> "No active variants"
        activeVariants.size == 1 -> MoneyFormatter.formatSen(activeVariants.first().sellingPriceSen)
        else -> {
          val minPrice = activeVariants.minOf { it.sellingPriceSen }
          val maxPrice = activeVariants.maxOf { it.sellingPriceSen }
          if (minPrice == maxPrice) {
            MoneyFormatter.formatSen(minPrice)
          } else {
            "${MoneyFormatter.formatSen(minPrice)} – ${MoneyFormatter.formatSen(maxPrice)}"
          }
        }
      }

    val productLevelImage =
      entry.images
        .filter { it.productVariantId == null }
        .sortedWith(compareByDescending<com.example.data.local.entity.ProductImageEntity> { it.isPrimary }.thenBy { it.sortOrder }.thenBy { it.id })
        .firstOrNull()

    val resolvedThumb =
      productLevelImage?.let { img ->
        imageStorageManager.resolveExistingFileOrNull(img.thumbnailRelativePath)
          ?: imageStorageManager.resolveExistingFileOrNull(img.relativePath)
      }

    return ProductListItemUi(
      productId = entry.product.id,
      name = entry.product.name,
      description = entry.product.description,
      category = entry.product.category,
      isActive = entry.product.isActive,
      activeVariantCount = activeVariants.size,
      totalVariantCount = entry.variants.size,
      priceSummary = priceSummary,
      thumbnailFile = resolvedThumb,
      hasImageRecord = productLevelImage != null,
      isImageFileMissing = productLevelImage != null && resolvedThumb == null,
    )
  }
}
