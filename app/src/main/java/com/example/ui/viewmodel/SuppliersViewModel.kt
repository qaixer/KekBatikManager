package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.SupplierEntity
import com.example.data.repository.SupplierRepository
import com.example.data.storage.WhatsAppTemplatePreferences
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.validation.SupplierValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Locale

enum class SupplierStatusFilter {
  ACTIVE,
  ARCHIVED,
  ALL,
}

enum class SupplierSortOption {
  NAME_ASC,
  RECENTLY_UPDATED,
}

data class SupplierListItemUi(
  val supplier: SupplierEntity,
  val formattedPrimaryPhone: String,
  val formattedWhatsAppPhone: String?,
  val hasValidPrimaryPhone: Boolean,
  val hasValidWhatsAppNumber: Boolean,
  val whatsAppTargetE164: String?,
  val hasDistinctWhatsApp: Boolean,
)

data class SuppliersUiState(
  val isLoading: Boolean = true,
  val items: List<SupplierListItemUi> = emptyList(),
  val totalSupplierCount: Int = 0,
  val activeSupplierCount: Int = 0,
  val archivedSupplierCount: Int = 0,
  val searchQuery: String = "",
  val statusFilter: SupplierStatusFilter = SupplierStatusFilter.ACTIVE,
  val sortOption: SupplierSortOption = SupplierSortOption.NAME_ASC,
  val defaultWhatsAppTemplate: String = "",
)

class SuppliersViewModel(
  supplierRepository: SupplierRepository,
  private val whatsAppTemplatePreferences: WhatsAppTemplatePreferences,
) : ViewModel() {

  private val searchQuery = MutableStateFlow("")
  private val statusFilter = MutableStateFlow(SupplierStatusFilter.ACTIVE)
  private val sortOption = MutableStateFlow(SupplierSortOption.NAME_ASC)

  val uiState: StateFlow<SuppliersUiState> =
    combine(
        supplierRepository.observeAllSuppliers(),
        searchQuery,
        statusFilter,
        sortOption,
        whatsAppTemplatePreferences.supplierDefaultTemplate,
      ) { allSuppliers, query, filter, sort, template ->
        val activeCount = allSuppliers.count { it.isActive }
        val archivedCount = allSuppliers.size - activeCount

        val statusFiltered =
          when (filter) {
            SupplierStatusFilter.ACTIVE -> allSuppliers.filter { it.isActive }
            SupplierStatusFilter.ARCHIVED -> allSuppliers.filter { !it.isActive }
            SupplierStatusFilter.ALL -> allSuppliers
          }

        val queryFiltered = SupplierRepository.filterSuppliersByQuery(statusFiltered, query)

        val sorted =
          when (sort) {
            SupplierSortOption.NAME_ASC ->
              queryFiltered.sortedWith(
                compareBy<SupplierEntity> { it.name.lowercase(Locale.ROOT) }.thenBy { it.id }
              )
            SupplierSortOption.RECENTLY_UPDATED ->
              queryFiltered.sortedWith(
                compareByDescending<SupplierEntity> { it.updatedAt }
                  .thenBy { it.name.lowercase(Locale.ROOT) }
              )
          }

        SuppliersUiState(
          isLoading = false,
          items = sorted.map { it.toListItemUi() },
          totalSupplierCount = allSuppliers.size,
          activeSupplierCount = activeCount,
          archivedSupplierCount = archivedCount,
          searchQuery = query,
          statusFilter = filter,
          sortOption = sort,
          defaultWhatsAppTemplate = template,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue =
          SuppliersUiState(
            isLoading = true,
            defaultWhatsAppTemplate = whatsAppTemplatePreferences.getSupplierDefaultTemplate(),
          ),
      )

  fun onSearchQueryChange(query: String) {
    searchQuery.value = query
  }

  fun onStatusFilterChange(filter: SupplierStatusFilter) {
    statusFilter.value = filter
  }

  fun onSortOptionChange(option: SupplierSortOption) {
    sortOption.value = option
  }

  fun resetFilters() {
    searchQuery.value = ""
    statusFilter.value = SupplierStatusFilter.ACTIVE
    sortOption.value = SupplierSortOption.NAME_ASC
  }

  fun saveDefaultWhatsAppTemplate(template: String) {
    whatsAppTemplatePreferences.saveSupplierDefaultTemplate(template)
  }

  fun resetDefaultWhatsAppTemplate() {
    whatsAppTemplatePreferences.resetSupplierToDefault()
  }

  private fun SupplierEntity.toListItemUi(): SupplierListItemUi {
    val validPrimary = SupplierValidator.isValidStrictE164(phone)
    val validWhatsApp = SupplierValidator.isValidStrictE164(whatsappPhone)
    val whatsAppTarget = whatsappPhone.takeIf { validWhatsApp }
    val distinctWhatsApp = validWhatsApp && whatsappPhone != null && whatsappPhone != phone

    return SupplierListItemUi(
      supplier = this,
      formattedPrimaryPhone =
        if (validPrimary) PhoneNumberNormalizer.formatForDisplay(phone) else phone.orEmpty(),
      formattedWhatsAppPhone =
        if (validWhatsApp) PhoneNumberNormalizer.formatForDisplay(whatsappPhone) else null,
      hasValidPrimaryPhone = validPrimary,
      hasValidWhatsAppNumber = validWhatsApp,
      whatsAppTargetE164 = whatsAppTarget,
      hasDistinctWhatsApp = distinctWhatsApp,
    )
  }
}
