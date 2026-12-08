package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DatabaseMigrations
import com.example.data.repository.BackupRepository
import com.example.data.repository.ProductImageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
  val schemaVersion: Int = DatabaseMigrations.CURRENT_VERSION,
  val storedImageCount: Int = 0,
  val lastIntegrityCheckPassed: Boolean? = null,
  val isVerifyingIntegrity: Boolean = false,
)

class SettingsViewModel(
  private val backupRepository: BackupRepository,
  productImageRepository: ProductImageRepository,
) : ViewModel() {
  private val integrityCheckState = MutableStateFlow<Pair<Boolean, Boolean?>>(false to null)

  val uiState: StateFlow<SettingsUiState> =
    combine(productImageRepository.observeImageCount(), integrityCheckState) { imageCount, check ->
        SettingsUiState(
          schemaVersion = DatabaseMigrations.CURRENT_VERSION,
          storedImageCount = imageCount,
          isVerifyingIntegrity = check.first,
          lastIntegrityCheckPassed = check.second,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
      )

  fun runIntegrityCheck() {
    viewModelScope.launch {
      integrityCheckState.value = true to integrityCheckState.value.second
      val passed = runCatching { backupRepository.verifyDatabaseIntegrity() }.getOrDefault(false)
      integrityCheckState.value = false to passed
    }
  }
}
