package com.example.data.repository

import com.example.data.local.dao.CustomerDao
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.model.CustomerOrderSummaryProjection
import com.example.domain.util.CountrySelection
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.validation.CustomerDuplicateMatch
import com.example.domain.validation.CustomerValidationException
import com.example.domain.validation.CustomerValidationResult
import com.example.domain.validation.CustomerValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

class CustomerRepository(private val customerDao: CustomerDao) {
  fun observeActiveCustomers(): Flow<List<CustomerEntity>> = customerDao.observeActiveCustomers()

  fun observeAllCustomers(): Flow<List<CustomerEntity>> = customerDao.observeAllCustomers()

  fun observeCustomerById(customerId: Long): Flow<CustomerEntity?> =
    customerDao.observeById(customerId)

  fun observeOrderSummariesForCustomer(
    customerId: Long
  ): Flow<List<CustomerOrderSummaryProjection>> =
    customerDao.observeOrderSummariesForCustomer(customerId)

  fun observeActiveCount(): Flow<Int> = customerDao.observeActiveCount()

  fun observeArchivedCount(): Flow<Int> = customerDao.observeArchivedCount()

  /** Reusable active-only customer search stream prepared for future Order Form selection. */
  fun observeActiveCustomersForPicker(query: String): Flow<List<CustomerEntity>> {
    return customerDao.observeActiveCustomers().map { customers ->
      filterCustomersByQuery(customers, query)
    }
  }

  suspend fun getById(customerId: Long): CustomerEntity? = customerDao.getById(customerId)

  suspend fun getOrderCountForCustomer(customerId: Long): Int =
    customerDao.getOrderCountForCustomer(customerId)

  suspend fun findPotentialDuplicates(
    name: String,
    normalizedPrimaryPhone: String,
    normalizedWhatsAppPhone: String?,
    excludeCustomerId: Long? = null,
  ): List<CustomerDuplicateMatch> {
    val existing = customerDao.getAllSnapshot()
    return CustomerValidator.findDuplicateMatches(
      candidateName = name,
      normalizedPrimaryPhone = normalizedPrimaryPhone,
      normalizedWhatsAppPhone = normalizedWhatsAppPhone,
      existingCustomers = existing,
      excludeCustomerId = excludeCustomerId,
    )
  }

  suspend fun createCustomer(
    name: String,
    phone: String,
    primaryCountry: CountrySelection? = PhoneNumberNormalizer.DEFAULT_COUNTRY,
    whatsappPhone: String? = null,
    whatsappCountry: CountrySelection? = primaryCountry,
    copyPhoneToWhatsAppIfBlank: Boolean = false,
    address: String? = null,
    notes: String? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long {
    val validatedName =
      when (val r = CustomerValidator.validateName(name)) {
        is CustomerValidationResult.Valid -> r.value
        is CustomerValidationResult.Invalid -> throw CustomerValidationException(r.field, r.message)
      }
    val validatedPrimaryPhone =
      when (val r = CustomerValidator.validatePrimaryPhone(phone, primaryCountry)) {
        is CustomerValidationResult.Valid -> r.value
        is CustomerValidationResult.Invalid -> throw CustomerValidationException(r.field, r.message)
      }
    val validatedWhatsAppPhone =
      if (whatsappPhone.isNullOrBlank()) {
        if (copyPhoneToWhatsAppIfBlank) validatedPrimaryPhone else null
      } else {
        when (val r = CustomerValidator.validateOptionalWhatsAppPhone(whatsappPhone, whatsappCountry)) {
          is CustomerValidationResult.Valid -> r.value
          is CustomerValidationResult.Invalid ->
            throw CustomerValidationException(r.field, r.message)
        }
      }

    require(PhoneNumberNormalizer.isCanonicalE164(validatedPrimaryPhone)) {
      CustomerValidator.ERROR_PHONE_INVALID_E164
    }
    if (validatedWhatsAppPhone != null) {
      require(PhoneNumberNormalizer.isCanonicalE164(validatedWhatsAppPhone)) {
        CustomerValidator.ERROR_WHATSAPP_INVALID_E164
      }
    }

    return customerDao.insert(
      CustomerEntity(
        name = validatedName,
        phone = validatedPrimaryPhone,
        whatsappPhone = validatedWhatsAppPhone,
        address = CustomerValidator.normalizeOptionalText(address),
        notes = CustomerValidator.normalizeOptionalText(notes),
        isActive = true,
        createdAt = nowEpochMs,
        updatedAt = nowEpochMs,
      )
    )
  }

  suspend fun updateCustomer(
    customerId: Long,
    name: String,
    phone: String,
    primaryCountry: CountrySelection? = PhoneNumberNormalizer.DEFAULT_COUNTRY,
    whatsappPhone: String? = null,
    whatsappCountry: CountrySelection? = primaryCountry,
    address: String? = null,
    notes: String? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    val existing =
      customerDao.getById(customerId)
        ?: throw IllegalArgumentException("Customer $customerId not found")

    val validatedName =
      when (val r = CustomerValidator.validateName(name)) {
        is CustomerValidationResult.Valid -> r.value
        is CustomerValidationResult.Invalid -> throw CustomerValidationException(r.field, r.message)
      }
    val validatedPrimaryPhone =
      when (val r = CustomerValidator.validatePrimaryPhone(phone, primaryCountry)) {
        is CustomerValidationResult.Valid -> r.value
        is CustomerValidationResult.Invalid -> throw CustomerValidationException(r.field, r.message)
      }
    val validatedWhatsAppPhone =
      when (val r = CustomerValidator.validateOptionalWhatsAppPhone(whatsappPhone, whatsappCountry)) {
        is CustomerValidationResult.Valid -> r.value
        is CustomerValidationResult.Invalid -> throw CustomerValidationException(r.field, r.message)
      }

    require(PhoneNumberNormalizer.isCanonicalE164(validatedPrimaryPhone)) {
      CustomerValidator.ERROR_PHONE_INVALID_E164
    }
    if (validatedWhatsAppPhone != null) {
      require(PhoneNumberNormalizer.isCanonicalE164(validatedWhatsAppPhone)) {
        CustomerValidator.ERROR_WHATSAPP_INVALID_E164
      }
    }

    customerDao.update(
      existing.copy(
        name = validatedName,
        phone = validatedPrimaryPhone,
        whatsappPhone = validatedWhatsAppPhone,
        address = CustomerValidator.normalizeOptionalText(address),
        notes = CustomerValidator.normalizeOptionalText(notes),
        updatedAt = nowEpochMs,
      )
    )
  }

  suspend fun archiveCustomer(customerId: Long, nowEpochMs: Long = System.currentTimeMillis()) {
    setActive(customerId = customerId, isActive = false, nowEpochMs = nowEpochMs)
  }

  suspend fun restoreCustomer(customerId: Long, nowEpochMs: Long = System.currentTimeMillis()) {
    setActive(customerId = customerId, isActive = true, nowEpochMs = nowEpochMs)
  }

  suspend fun setActive(
    customerId: Long,
    isActive: Boolean,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    val existing =
      customerDao.getById(customerId)
        ?: throw IllegalArgumentException("Customer $customerId not found")
    if (existing.isActive == isActive) return
    customerDao.setActive(customerId, isActive, nowEpochMs)
  }

  companion object {
    fun filterCustomersByQuery(
      customers: List<CustomerEntity>,
      rawQuery: String,
    ): List<CustomerEntity> {
      val trimmedQuery = rawQuery.trim()
      if (trimmedQuery.isEmpty()) return customers

      val loweredQuery = trimmedQuery.lowercase(Locale.ROOT)
      val phoneTokens = PhoneNumberNormalizer.extractSearchTokens(trimmedQuery)

      return customers.filter { customer ->
        val nameMatches = customer.name.lowercase(Locale.ROOT).contains(loweredQuery)
        if (nameMatches) return@filter true

        val phones = listOfNotNull(customer.phone, customer.whatsappPhone)
        phones.any { storedPhone ->
          val loweredPhone = storedPhone.lowercase(Locale.ROOT)
          val phoneDigits = storedPhone.filter { it.isDigit() }
          loweredPhone.contains(loweredQuery) ||
            (phoneTokens.digitsOnly.isNotEmpty() && phoneDigits.contains(phoneTokens.digitsOnly)) ||
            (phoneTokens.withoutLeadingZeros.length >= 3 &&
              phoneDigits.contains(phoneTokens.withoutLeadingZeros)) ||
            (phoneTokens.e164Candidate != null && storedPhone == phoneTokens.e164Candidate)
        }
      }
    }
  }
}
