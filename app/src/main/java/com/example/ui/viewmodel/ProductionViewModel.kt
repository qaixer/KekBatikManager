package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.model.ProductionBatchWithUsage
import com.example.data.local.model.RecipeWithVersions
import com.example.data.repository.ProductionRepository
import com.example.data.repository.RecipeRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ProductionUiState(
  val batches: List<ProductionBatchWithUsage> = emptyList(),
  val activeRecipes: List<RecipeWithVersions> = emptyList(),
)

class ProductionViewModel(
  productionRepository: ProductionRepository,
  recipeRepository: RecipeRepository,
) : ViewModel() {
  val uiState: StateFlow<ProductionUiState> =
    combine(
        productionRepository.observeAllBatches(),
        recipeRepository.observeAllActiveRecipes(),
      ) { batches, recipes ->
        ProductionUiState(batches = batches, activeRecipes = recipes)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProductionUiState(),
      )
}
