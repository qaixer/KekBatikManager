package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.CustomerEntity
import com.example.data.repository.CustomerRepository
import com.example.data.storage.WhatsAppTemplatePreferences
import com.example.domain.util.PhoneNumberNormalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Locale

enum class CustomerStatusFilter {
  ACTIVE,
  ARCHIVED,
  ALL,
}

enum class CustomerSortOption {
  NAME_ASC,
  RECENTLY_UPDATED,
}

data class CustomerListItemUi(
  val customer: CustomerEntity,
  val formattedPrimaryPhone: String,
  val formattedWhatsAppPhone: String?,
  val hasValidPrimaryPhone: Boolean,
  val hasValidWhatsAppTarget: Boolean,
  val effectiveWhatsAppE164: String?,
  val hasDistinctWhatsApp: Boolean,
)

data class CustomersUiState(
  val isLoading: Boolean = true,
  val items: List<CustomerListItemUi> = emptyList(),
  val totalCustomerCount: Int = 0,
  val activeCustomerCount: Int = 0,
  val archivedCustomerCount: Int = 0,
  val searchQuery: String = "",
  val statusFilter: CustomerStatusFilter = CustomerStatusFilter.ACTIVE,
  val sortOption: CustomerSortOption = CustomerSortOption.NAME_ASC,
  val defaultWhatsAppTemplate: String = "",
)

class CustomersViewModel(
  customerRepository: CustomerRepository,
  private val whatsAppTemplatePreferences: WhatsAppTemplatePreferences,
) : ViewModel() {

  private val searchQuery = MutableStateFlow("")
  private val statusFilter = MutableStateFlow(CustomerStatusFilter.ACTIVE)
  private val sortOption = MutableStateFlow(CustomerSortOption.NAME_ASC)

  val uiState: StateFlow<CustomersUiState> =
    combine(
        customerRepository.observeAllCustomers(),
        searchQuery,
        statusFilter,
        sortOption,
        whatsAppTemplatePreferences.defaultTemplate,
      ) { allCustomers, query, filter, sort, template ->
        val activeCount = allCustomers.count { it.isActive }
        val archivedCount = allCustomers.size - activeCount

        val statusFiltered =
          when (filter) {
            CustomerStatusFilter.ACTIVE -> allCustomers.filter { it.isActive }
            CustomerStatusFilter.ARCHIVED -> allCustomers.filter { !it.isActive }
            CustomerStatusFilter.ALL -> allCustomers
          }

        val queryFiltered = CustomerRepository.filterCustomersByQuery(statusFiltered, query)

        val sorted =
          when (sort) {
            CustomerSortOption.NAME_ASC ->
              queryFiltered.sortedWith(
                compareBy<CustomerEntity> { it.name.lowercase(Locale.ROOT) }.thenBy { it.id }
              )
            CustomerSortOption.RECENTLY_UPDATED ->
              queryFiltered.sortedWith(
                compareByDescending<CustomerEntity> { it.updatedAt }
                  .thenBy { it.name.lowercase(Locale.ROOT) }
              )
          }

        CustomersUiState(
          isLoading = false,
          items = sorted.map { it.toListItemUi() },
          totalCustomerCount = allCustomers.size,
          activeCustomerCount = activeCount,
          archivedCustomerCount = archivedCount,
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
          CustomersUiState(
            isLoading = true,
            defaultWhatsAppTemplate = whatsAppTemplatePreferences.getDefaultTemplate(),
          ),
      )

  fun onSearchQueryChange(query: String) {
    searchQuery.value = query
  }

  fun onStatusFilterChange(filter: CustomerStatusFilter) {
    statusFilter.value = filter
  }

  fun onSortOptionChange(option: CustomerSortOption) {
    sortOption.value = option
  }

  fun resetFilters() {
    searchQuery.value = ""
    statusFilter.value = CustomerStatusFilter.ACTIVE
    sortOption.value = CustomerSortOption.NAME_ASC
  }

  fun saveDefaultWhatsAppTemplate(template: String) {
    whatsAppTemplatePreferences.saveDefaultTemplate(template)
  }

  fun resetDefaultWhatsAppTemplate() {
    whatsAppTemplatePreferences.resetToDefault()
  }

  private fun CustomerEntity.toListItemUi(): CustomerListItemUi {
    val validPrimary = PhoneNumberNormalizer.isCanonicalE164(phone)
    val validWhatsApp = PhoneNumberNormalizer.isCanonicalE164(whatsappPhone)
    val effectiveWhatsApp =
      when {
        validWhatsApp -> whatsappPhone
        validPrimary -> phone
        else -> null
      }
    val distinctWhatsApp =
      validWhatsApp && whatsappPhone != null && whatsappPhone != phone

    return CustomerListItemUi(
      customer = this,
      formattedPrimaryPhone =
        if (validPrimary) PhoneNumberNormalizer.formatForDisplay(phone) else phone.orEmpty(),
      formattedWhatsAppPhone =
        if (validWhatsApp) PhoneNumberNormalizer.formatForDisplay(whatsappPhone) else null,
      hasValidPrimaryPhone = validPrimary,
      hasValidWhatsAppTarget = effectiveWhatsApp != null,
      effectiveWhatsAppE164 = effectiveWhatsApp,
      hasDistinctWhatsApp = distinctWhatsApp,
    )
  }
}
