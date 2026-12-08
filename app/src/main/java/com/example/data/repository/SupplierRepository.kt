package com.example.data.repository

import com.example.data.local.dao.SupplierDao
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.model.SupplierRawMaterialSummary
import com.example.domain.util.CountrySelection
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.validation.SupplierDuplicateMatch
import com.example.domain.validation.SupplierValidationException
import com.example.domain.validation.SupplierValidationResult
import com.example.domain.validation.SupplierValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

class SupplierRepository(private val supplierDao: SupplierDao) {
  fun observeActiveSuppliers(): Flow<List<SupplierEntity>> = supplierDao.observeActiveSuppliers()

  fun observeAllSuppliers(): Flow<List<SupplierEntity>> = supplierDao.observeAllSuppliers()

  fun observeSupplierById(supplierId: Long): Flow<SupplierEntity?> =
    supplierDao.observeById(supplierId)

  fun observeLinkedRawMaterials(supplierId: Long): Flow<List<SupplierRawMaterialSummary>> =
    supplierDao.observeLinkedRawMaterials(supplierId)

  fun observeActiveCount(): Flow<Int> = supplierDao.observeActiveCount()

  fun observeArchivedCount(): Flow<Int> = supplierDao.observeArchivedCount()

  /**
   * Reusable active-only supplier stream for future procurement/material selection.
   * Excludes legacy records whose primary phone is NULL or invalid E.164.
   */
  fun observeSelectableActiveSuppliers(query: String = ""): Flow<List<SupplierEntity>> {
    return supplierDao.observeActiveSuppliers().map { suppliers ->
      val selectable = suppliers.filter { SupplierValidator.isSelectableForNewTransaction(it) }
      filterSuppliersByQuery(selectable, query)
    }
  }

  suspend fun getById(supplierId: Long): SupplierEntity? = supplierDao.getById(supplierId)

  suspend fun getLinkedRawMaterialCount(supplierId: Long): Int =
    supplierDao.getLinkedRawMaterialCount(supplierId)

  suspend fun findPotentialDuplicates(
    name: String,
    normalizedPrimaryPhone: String,
    normalizedWhatsAppPhone: String?,
    normalizedEmail: String?,
    excludeSupplierId: Long? = null,
  ): List<SupplierDuplicateMatch> {
    val existing = supplierDao.getAllSnapshot()
    return SupplierValidator.findDuplicateMatches(
      candidateName = name,
      normalizedPrimaryPhone = normalizedPrimaryPhone,
      normalizedWhatsAppPhone = normalizedWhatsAppPhone,
      normalizedEmail = normalizedEmail,
      existingSuppliers = existing,
      excludeSupplierId = excludeSupplierId,
    )
  }

  suspend fun createSupplier(
    name: String,
    phone: String,
    primaryCountry: CountrySelection? = PhoneNumberNormalizer.DEFAULT_COUNTRY,
    contactPerson: String? = null,
    whatsappPhone: String? = null,
    whatsappCountry: CountrySelection? = primaryCountry,
    email: String? = null,
    address: String? = null,
    notes: String? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long {
    val validatedName =
      when (val r = SupplierValidator.validateName(name)) {
        is SupplierValidationResult.Valid -> r.value
        is SupplierValidationResult.Invalid -> throw SupplierValidationException(r.field, r.message)
      }
    val validatedPrimaryPhone =
      when (val r = SupplierValidator.validatePrimaryPhone(phone, primaryCountry)) {
        is SupplierValidationResult.Valid -> r.value
        is SupplierValidationResult.Invalid -> throw SupplierValidationException(r.field, r.message)
      }
    val validatedWhatsAppPhone =
      when (val r = SupplierValidator.validateOptionalWhatsAppPhone(whatsappPhone, whatsappCountry)) {
        is SupplierValidationResult.Valid -> r.value
        is SupplierValidationResult.Invalid -> throw SupplierValidationException(r.field, r.message)
      }
    val validatedEmail =
      when (val r = SupplierValidator.validateOptionalEmail(email)) {
        is SupplierValidationResult.Valid -> r.value
        is SupplierValidationResult.Invalid -> throw SupplierValidationException(r.field, r.message)
      }

    require(SupplierValidator.isValidStrictE164(validatedPrimaryPhone)) {
      SupplierValidator.ERROR_PHONE_INVALID_E164
    }
    if (validatedWhatsAppPhone != null) {
      require(SupplierValidator.isValidStrictE164(validatedWhatsAppPhone)) {
        SupplierValidator.ERROR_WHATSAPP_INVALID_E164
      }
    }

    return supplierDao.insert(
      SupplierEntity(
        name = validatedName,
        contactPerson = SupplierValidator.normalizeOptionalText(contactPerson),
        phone = validatedPrimaryPhone,
        whatsappPhone = validatedWhatsAppPhone,
        email = validatedEmail,
        address = SupplierValidator.normalizeOptionalText(address),
        notes = SupplierValidator.normalizeOptionalText(notes),
        isActive = true,
        createdAt = nowEpochMs,
        updatedAt = nowEpochMs,
      )
    )
  }

  suspend fun updateSupplier(
    supplierId: Long,
    name: String,
    phone: String,
    primaryCountry: CountrySelection? = PhoneNumberNormalizer.DEFAULT_COUNTRY,
    contactPerson: String? = null,
    whatsappPhone: String? = null,
    whatsappCountry: CountrySelection? = primaryCountry,
    email: String? = null,
    address: String? = null,
    notes: String? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    val existing =
      supplierDao.getById(supplierId)
        ?: throw IllegalArgumentException("Supplier $supplierId not found")

    val validatedName =
      when (val r = SupplierValidator.validateName(name)) {
        is SupplierValidationResult.Valid -> r.value
        is SupplierValidationResult.Invalid -> throw SupplierValidationException(r.field, r.message)
      }
    val validatedPrimaryPhone =
      when (val r = SupplierValidator.validatePrimaryPhone(phone, primaryCountry)) {
        is SupplierValidationResult.Valid -> r.value
        is SupplierValidationResult.Invalid -> throw SupplierValidationException(r.field, r.message)
      }
    val validatedWhatsAppPhone =
      when (val r = SupplierValidator.validateOptionalWhatsAppPhone(whatsappPhone, whatsappCountry)) {
        is SupplierValidationResult.Valid -> r.value
        is SupplierValidationResult.Invalid -> throw SupplierValidationException(r.field, r.message)
      }
    val validatedEmail =
      when (val r = SupplierValidator.validateOptionalEmail(email)) {
        is SupplierValidationResult.Valid -> r.value
        is SupplierValidationResult.Invalid -> throw SupplierValidationException(r.field, r.message)
      }

    require(SupplierValidator.isValidStrictE164(validatedPrimaryPhone)) {
      SupplierValidator.ERROR_PHONE_INVALID_E164
    }
    if (validatedWhatsAppPhone != null) {
      require(SupplierValidator.isValidStrictE164(validatedWhatsAppPhone)) {
        SupplierValidator.ERROR_WHATSAPP_INVALID_E164
      }
    }

    supplierDao.update(
      existing.copy(
        name = validatedName,
        contactPerson = SupplierValidator.normalizeOptionalText(contactPerson),
        phone = validatedPrimaryPhone,
        whatsappPhone = validatedWhatsAppPhone,
        email = validatedEmail,
        address = SupplierValidator.normalizeOptionalText(address),
        notes = SupplierValidator.normalizeOptionalText(notes),
        updatedAt = nowEpochMs,
      )
    )
  }

  suspend fun archiveSupplier(supplierId: Long, nowEpochMs: Long = System.currentTimeMillis()) {
    setActive(supplierId = supplierId, isActive = false, nowEpochMs = nowEpochMs)
  }

  suspend fun restoreSupplier(supplierId: Long, nowEpochMs: Long = System.currentTimeMillis()) {
    setActive(supplierId = supplierId, isActive = true, nowEpochMs = nowEpochMs)
  }

  suspend fun setActive(
    supplierId: Long,
    isActive: Boolean,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    val existing =
      supplierDao.getById(supplierId)
        ?: throw IllegalArgumentException("Supplier $supplierId not found")
    if (existing.isActive == isActive) return
    supplierDao.setActive(supplierId, isActive, nowEpochMs)
  }

  companion object {
    fun filterSuppliersByQuery(
      suppliers: List<SupplierEntity>,
      rawQuery: String,
    ): List<SupplierEntity> {
      val trimmedQuery = rawQuery.trim()
      if (trimmedQuery.isEmpty()) return suppliers

      val loweredQuery = trimmedQuery.lowercase(Locale.ROOT)
      val phoneTokens = PhoneNumberNormalizer.extractSearchTokens(trimmedQuery)

      return suppliers.filter { supplier ->
        val nameMatches = supplier.name.lowercase(Locale.ROOT).contains(loweredQuery)
        if (nameMatches) return@filter true

        val contactMatches =
          supplier.contactPerson?.lowercase(Locale.ROOT)?.contains(loweredQuery) == true
        if (contactMatches) return@filter true

        val phones = listOfNotNull(supplier.phone, supplier.whatsappPhone)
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
