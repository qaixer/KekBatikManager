package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.KekBatikDatabase
import com.example.data.local.dao.InventoryDao
import com.example.data.local.dao.ProductDao
import com.example.data.local.dao.ProductionDao
import com.example.data.local.entity.FinishedGoodsMovementEntity
import com.example.data.local.entity.RawMaterialEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.entity.WastageRecordEntity
import com.example.data.local.model.RawMaterialStockSummary
import com.example.data.local.model.VariantStockSummary
import com.example.domain.model.FinishedMovementType
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.RawMovementType
import com.example.domain.model.SourceReferenceType
import com.example.domain.model.WastageTargetType
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.util.UnitConverter
import com.example.domain.validation.SupplierValidationException
import com.example.domain.validation.SupplierValidationResult
import com.example.domain.validation.SupplierValidator
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class InventoryRepository(
  private val database: KekBatikDatabase,
  private val inventoryDao: InventoryDao,
  private val productDao: ProductDao = database.productDao(),
  private val productionDao: ProductionDao = database.productionDao(),
) {
  fun observeActiveSuppliers(): Flow<List<SupplierEntity>> = inventoryDao.observeActiveSuppliers()
  fun observeActiveSupplierCount(): Flow<Int> = inventoryDao.observeActiveSupplierCount()

  fun observeRawMaterialStockSummaries(): Flow<List<RawMaterialStockSummary>> =
    inventoryDao.observeRawMaterialStockSummaries()

  fun observeVariantStockSummaries(): Flow<List<VariantStockSummary>> =
    inventoryDao.observeVariantStockSummaries()

  fun observeAllWastageRecords(): Flow<List<WastageRecordEntity>> =
    inventoryDao.observeAllWastageRecords()

  fun observeTotalWastageLossSen(): Flow<Long> = inventoryDao.observeTotalWastageLossSen()

  suspend fun createSupplier(
    name: String,
    contactPerson: String? = null,
    phone: String? = null,
    whatsappPhone: String? = null,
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
    val validatedPhone =
      when (
        val r =
          SupplierValidator.validatePrimaryPhone(phone, PhoneNumberNormalizer.DEFAULT_COUNTRY)
      ) {
        is SupplierValidationResult.Valid -> r.value
        is SupplierValidationResult.Invalid -> throw SupplierValidationException(r.field, r.message)
      }
    val validatedWhatsApp =
      when (
        val r =
          SupplierValidator.validateOptionalWhatsAppPhone(
            whatsappPhone,
            PhoneNumberNormalizer.DEFAULT_COUNTRY,
          )
      ) {
        is SupplierValidationResult.Valid -> r.value
        is SupplierValidationResult.Invalid -> throw SupplierValidationException(r.field, r.message)
      }
    val validatedEmail =
      when (val r = SupplierValidator.validateOptionalEmail(email)) {
        is SupplierValidationResult.Valid -> r.value
        is SupplierValidationResult.Invalid -> throw SupplierValidationException(r.field, r.message)
      }
    return inventoryDao.insertSupplier(
      SupplierEntity(
        name = validatedName,
        contactPerson = SupplierValidator.normalizeOptionalText(contactPerson),
        phone = validatedPhone,
        whatsappPhone = validatedWhatsApp,
        email = validatedEmail,
        address = SupplierValidator.normalizeOptionalText(address),
        notes = SupplierValidator.normalizeOptionalText(notes),
        isActive = true,
        createdAt = nowEpochMs,
        updatedAt = nowEpochMs,
      )
    )
  }

  suspend fun createRawMaterial(
    name: String,
    displayUnit: MeasurementUnit,
    reorderThresholdBase: Long,
    referenceCostSen: Long,
    referenceQtyBase: Long,
    category: String? = null,
    defaultSupplierId: Long? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long {
    require(name.isNotBlank()) { "Raw material name is required" }
    require(reorderThresholdBase >= 0L) { "Reorder threshold must be >= 0" }
    require(referenceCostSen >= 0L && referenceQtyBase > 0L) {
      "Invalid reference cost basis"
    }
    return inventoryDao.insertRawMaterial(
      RawMaterialEntity(
        name = name.trim(),
        category = category?.trim()?.takeIf { it.isNotEmpty() },
        dimension = displayUnit.dimension,
        displayUnit = displayUnit,
        reorderThresholdBase = reorderThresholdBase,
        referenceCostSen = referenceCostSen,
        referenceQtyBase = referenceQtyBase,
        defaultSupplierId = defaultSupplierId,
        isActive = true,
        createdAt = nowEpochMs,
        updatedAt = nowEpochMs,
      )
    )
  }

  suspend fun recordRawMaterialMovement(
    rawMaterialId: Long,
    movementType: RawMovementType,
    inputQuantityText: String,
    inputUnit: MeasurementUnit,
    isOutbound: Boolean,
    totalCostSen: Long = 0L,
    sourceType: SourceReferenceType,
    sourceId: Long? = null,
    transactionRef: String = "RAW:${rawMaterialId}:${UUID.randomUUID()}",
    notes: String? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long =
    database.withTransaction {
      require(totalCostSen >= 0L) { "totalCostSen must be >= 0" }
      val material =
        inventoryDao.getRawMaterialById(rawMaterialId)
          ?: throw IllegalArgumentException("Raw material $rawMaterialId not found")
      require(inputUnit.dimension == material.dimension) {
        "Incompatible unit ${inputUnit.symbol} (${inputUnit.dimension}) for material '${material.name}' (${material.dimension})"
      }
      val magnitudeBase = UnitConverter.toBaseUnitsFromDecimal(inputQuantityText, inputUnit)
      require(magnitudeBase > 0L) { "Movement quantity must be > 0" }
      val deltaBase = if (isOutbound) -magnitudeBase else magnitudeBase
      validateRawMovementDirection(movementType, deltaBase)

      val movementId =
        inventoryDao.insertStockMovement(
          StockMovementEntity(
            rawMaterialId = rawMaterialId,
            transactionRef = transactionRef,
            movementType = movementType,
            quantityDeltaBase = deltaBase,
            inputQuantityDisplay = "${inputQuantityText.trim()} ${inputUnit.symbol}",
            inputUnit = inputUnit,
            totalCostSen = totalCostSen,
            sourceType = sourceType,
            sourceId = sourceId,
            notes = notes,
            createdAt = nowEpochMs,
          )
        )

      if (movementType == RawMovementType.PURCHASE_IN && totalCostSen > 0L) {
        inventoryDao.updateRawMaterial(
          material.copy(
            referenceCostSen = totalCostSen,
            referenceQtyBase = magnitudeBase,
            updatedAt = nowEpochMs,
          )
        )
      }
      movementId
    }

  suspend fun recordFinishedGoodsAdjustment(
    productVariantId: Long,
    movementType: FinishedMovementType,
    quantityDelta: Int,
    sourceType: SourceReferenceType,
    sourceId: Long? = null,
    transactionRef: String = "FGM:${productVariantId}:${UUID.randomUUID()}",
    notes: String? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long {
    validateFinishedMovementDirection(movementType, quantityDelta)
    return inventoryDao.insertFinishedGoodsMovement(
      FinishedGoodsMovementEntity(
        productVariantId = productVariantId,
        transactionRef = transactionRef,
        movementType = movementType,
        quantityDelta = quantityDelta,
        sourceType = sourceType,
        sourceId = sourceId,
        productionBatchId = null,
        orderId = null,
        notes = notes,
        createdAt = nowEpochMs,
      )
    )
  }

  suspend fun recordRawMaterialWastage(
    rawMaterialId: Long,
    inputQuantityText: String,
    inputUnit: MeasurementUnit,
    estimatedLossSen: Long,
    reason: String,
    productionBatchId: Long? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long =
    database.withTransaction {
      require(estimatedLossSen >= 0L) { "Wastage loss must be >= 0" }
      require(reason.isNotBlank()) { "Wastage reason is required" }
      val material =
        inventoryDao.getRawMaterialById(rawMaterialId)
          ?: throw IllegalArgumentException("Raw material $rawMaterialId not found")
      require(inputUnit.dimension == material.dimension) {
        "Incompatible wastage unit ${inputUnit.symbol} for ${material.dimension}"
      }
      val magnitudeBase = UnitConverter.toBaseUnitsFromDecimal(inputQuantityText, inputUnit)
      require(magnitudeBase > 0L) { "Wastage quantity must be > 0" }

      if (productionBatchId != null) {
        productionDao.getBatchById(productionBatchId)
          ?: throw IllegalArgumentException("ProductionBatch $productionBatchId not found")
        val batchUsages = productionDao.getMaterialUsagesForBatch(productionBatchId)
        if (batchUsages.isNotEmpty()) {
          require(batchUsages.any { it.rawMaterialId == rawMaterialId }) {
            "Raw material $rawMaterialId is not associated with production batch $productionBatchId"
          }
        }
      }

      val txRef = "WASTAGE_RAW:${rawMaterialId}:${UUID.randomUUID()}"
      val wastageId =
        inventoryDao.insertWastageRecord(
          WastageRecordEntity(
            transactionRef = txRef,
            targetType = WastageTargetType.RAW_MATERIAL,
            rawMaterialId = rawMaterialId,
            productVariantId = null,
            productionBatchId = productionBatchId,
            quantityBaseOrUnits = magnitudeBase,
            unitLabel = inputUnit.symbol,
            estimatedLossSen = estimatedLossSen,
            reason = reason.trim(),
            sourceType = SourceReferenceType.WASTAGE_RECORD,
            sourceId = productionBatchId,
            recordedAt = nowEpochMs,
          )
        )

      inventoryDao.insertStockMovement(
        StockMovementEntity(
          rawMaterialId = rawMaterialId,
          transactionRef = "RAW_OUT:${txRef}",
          movementType = RawMovementType.WASTAGE_OUT,
          quantityDeltaBase = -magnitudeBase,
          inputQuantityDisplay = "${inputQuantityText.trim()} ${inputUnit.symbol}",
          inputUnit = inputUnit,
          totalCostSen = estimatedLossSen,
          sourceType = SourceReferenceType.WASTAGE_RECORD,
          sourceId = wastageId,
          notes = reason.trim(),
          createdAt = nowEpochMs,
        )
      )
      wastageId
    }

  suspend fun recordFinishedGoodsWastage(
    productVariantId: Long,
    quantityUnits: Int,
    estimatedLossSen: Long,
    reason: String,
    productionBatchId: Long? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long =
    database.withTransaction {
      require(quantityUnits > 0) { "Finished goods wastage units must be > 0" }
      require(estimatedLossSen >= 0L) { "Wastage loss must be >= 0" }
      require(reason.isNotBlank()) { "Wastage reason is required" }

      productDao.getVariantById(productVariantId)
        ?: throw IllegalArgumentException("ProductVariant $productVariantId not found")

      if (productionBatchId != null) {
        val batch =
          productionDao.getBatchById(productionBatchId)
            ?: throw IllegalArgumentException("ProductionBatch $productionBatchId not found")
        require(batch.productVariantId == productVariantId) {
          "ProductionBatch $productionBatchId produces variant ${batch.productVariantId}, not $productVariantId"
        }
      }

      val txRef = "WASTAGE_FG:${productVariantId}:${UUID.randomUUID()}"
      val wastageId =
        inventoryDao.insertWastageRecord(
          WastageRecordEntity(
            transactionRef = txRef,
            targetType = WastageTargetType.FINISHED_GOOD,
            rawMaterialId = null,
            productVariantId = productVariantId,
            productionBatchId = productionBatchId,
            quantityBaseOrUnits = quantityUnits.toLong(),
            unitLabel = "units",
            estimatedLossSen = estimatedLossSen,
            reason = reason.trim(),
            sourceType = SourceReferenceType.WASTAGE_RECORD,
            sourceId = productionBatchId,
            recordedAt = nowEpochMs,
          )
        )

      inventoryDao.insertFinishedGoodsMovement(
        FinishedGoodsMovementEntity(
          productVariantId = productVariantId,
          transactionRef = "FG_OUT:${txRef}",
          movementType = FinishedMovementType.WASTAGE_OUT,
          quantityDelta = -quantityUnits,
          sourceType = SourceReferenceType.WASTAGE_RECORD,
          sourceId = wastageId,
          productionBatchId = productionBatchId,
          orderId = null,
          notes = reason.trim(),
          createdAt = nowEpochMs,
        )
      )
      wastageId
    }

  companion object {
    fun validateRawMovementDirection(movementType: RawMovementType, quantityDeltaBase: Long) {
      require(quantityDeltaBase != 0L) { "Raw material movement delta cannot be 0" }
      when (movementType) {
        RawMovementType.PURCHASE_IN ->
          require(quantityDeltaBase > 0L) { "PURCHASE_IN movement must have a positive delta" }
        RawMovementType.PRODUCTION_OUT ->
          require(quantityDeltaBase < 0L) { "PRODUCTION_OUT movement must have a negative delta" }
        RawMovementType.WASTAGE_OUT ->
          require(quantityDeltaBase < 0L) { "WASTAGE_OUT movement must have a negative delta" }
        RawMovementType.SUPPLIER_RETURN_OUT ->
          require(quantityDeltaBase < 0L) {
            "SUPPLIER_RETURN_OUT movement must have a negative delta"
          }
        RawMovementType.ADJUSTMENT -> {
          // Both positive (surplus) and negative (shortage) adjustments are permitted as long as != 0
        }
      }
    }

    fun validateFinishedMovementDirection(movementType: FinishedMovementType, quantityDelta: Int) {
      require(quantityDelta != 0) { "Finished goods movement delta cannot be 0" }
      when (movementType) {
        FinishedMovementType.PRODUCTION_IN,
        FinishedMovementType.CUSTOMER_RETURN_IN ->
          require(quantityDelta > 0) { "$movementType movement must have a positive delta" }
        FinishedMovementType.ORDER_OUT,
        FinishedMovementType.WASTAGE_OUT ->
          require(quantityDelta < 0) { "$movementType movement must have a negative delta" }
        FinishedMovementType.ADJUSTMENT -> {
          // Non-zero adjustments allowed in either direction
        }
      }
    }
  }
}
