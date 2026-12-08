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
import com.example.data.local.model.RawMaterialListProjection
import com.example.data.local.model.RawMaterialStockSummary
import com.example.data.local.model.StockMovementWithSupplierProjection
import com.example.data.local.model.VariantStockSummary
import com.example.domain.model.FinishedMovementType
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.RawMovementType
import com.example.domain.model.SourceReferenceType
import com.example.domain.model.WastageTargetType
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.util.UnitConverter
import com.example.domain.validation.InsufficientStockException
import com.example.domain.validation.RawMaterialValidationException
import com.example.domain.validation.RawMaterialValidationField
import com.example.domain.validation.RawMaterialValidationResult
import com.example.domain.validation.RawMaterialValidator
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

  fun observeRawMaterialListProjections(): Flow<List<RawMaterialListProjection>> =
    inventoryDao.observeRawMaterialListProjections()

  fun observeRawMaterialDetailProjection(rawMaterialId: Long): Flow<RawMaterialListProjection?> =
    inventoryDao.observeRawMaterialDetailProjection(rawMaterialId)

  fun observeStockMovementsWithSupplier(
    rawMaterialId: Long
  ): Flow<List<StockMovementWithSupplierProjection>> =
    inventoryDao.observeStockMovementsWithSupplier(rawMaterialId)

  fun observeVariantStockSummaries(): Flow<List<VariantStockSummary>> =
    inventoryDao.observeVariantStockSummaries()

  fun observeAllWastageRecords(): Flow<List<WastageRecordEntity>> =
    inventoryDao.observeAllWastageRecords()

  fun observeWastageCount(): Flow<Int> = inventoryDao.observeWastageCount()

  fun observeTotalWastageLossSen(): Flow<Long> = inventoryDao.observeTotalWastageLossSen()

  suspend fun getRawMaterialById(rawMaterialId: Long): RawMaterialEntity? =
    inventoryDao.getRawMaterialById(rawMaterialId)

  suspend fun getRawMaterialOnHandBase(rawMaterialId: Long): Long =
    inventoryDao.getRawMaterialOnHandBase(rawMaterialId)

  suspend fun isRawMaterialDimensionLocked(rawMaterialId: Long): Boolean {
    return inventoryDao.getRawMaterialMovementCount(rawMaterialId) > 0 ||
      inventoryDao.getRawMaterialRecipeItemCount(rawMaterialId) > 0
  }

  suspend fun findPotentialDuplicateRawMaterials(
    candidateName: String,
    excludeMaterialId: Long? = null,
  ): List<RawMaterialEntity> {
    val existing = inventoryDao.getAllRawMaterialsSnapshot()
    return RawMaterialValidator.findDuplicateNameMatches(
      candidateName = candidateName,
      existingMaterials = existing,
      excludeMaterialId = excludeMaterialId,
    )
  }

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
    val validatedName =
      when (val r = RawMaterialValidator.validateName(name)) {
        is RawMaterialValidationResult.Valid -> r.value
        is RawMaterialValidationResult.Invalid ->
          throw RawMaterialValidationException(r.field, r.message)
      }
    require(reorderThresholdBase >= 0L) { "Reorder threshold must be >= 0" }
    require(referenceCostSen >= 0L && referenceQtyBase > 0L) {
      "Invalid reference cost basis"
    }
    if (defaultSupplierId != null) {
      val supplier =
        inventoryDao.getSupplierById(defaultSupplierId)
          ?: throw RawMaterialValidationException(
            RawMaterialValidationField.SUPPLIER,
            RawMaterialValidator.ERROR_SUPPLIER_INACTIVE_OR_INVALID,
          )
      if (!SupplierValidator.isSelectableForNewTransaction(supplier)) {
        throw RawMaterialValidationException(
          RawMaterialValidationField.SUPPLIER,
          RawMaterialValidator.ERROR_SUPPLIER_INACTIVE_OR_INVALID,
        )
      }
    }
    return inventoryDao.insertRawMaterial(
      RawMaterialEntity(
        name = validatedName,
        category = RawMaterialValidator.normalizeOptionalText(category),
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

  suspend fun updateRawMaterial(
    rawMaterialId: Long,
    name: String,
    displayUnit: MeasurementUnit,
    reorderThresholdBase: Long,
    referenceCostSen: Long,
    referenceQtyBase: Long,
    category: String? = null,
    defaultSupplierId: Long? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) =
    database.withTransaction {
      val existing =
        inventoryDao.getRawMaterialById(rawMaterialId)
          ?: throw IllegalArgumentException("Raw material $rawMaterialId not found")
      val validatedName =
        when (val r = RawMaterialValidator.validateName(name)) {
          is RawMaterialValidationResult.Valid -> r.value
          is RawMaterialValidationResult.Invalid ->
            throw RawMaterialValidationException(r.field, r.message)
        }
      if (reorderThresholdBase < 0L) {
        throw RawMaterialValidationException(
          RawMaterialValidationField.REORDER_THRESHOLD,
          RawMaterialValidator.ERROR_THRESHOLD_INVALID,
        )
      }
      if (referenceCostSen < 0L) {
        throw RawMaterialValidationException(
          RawMaterialValidationField.REFERENCE_COST,
          RawMaterialValidator.ERROR_COST_NEGATIVE,
        )
      }
      if (referenceQtyBase <= 0L) {
        throw RawMaterialValidationException(
          RawMaterialValidationField.REFERENCE_QTY,
          RawMaterialValidator.ERROR_REFERENCE_QTY_INVALID,
        )
      }
      if (displayUnit.dimension != existing.dimension && isRawMaterialDimensionLocked(rawMaterialId)) {
        throw RawMaterialValidationException(
          RawMaterialValidationField.UNIT,
          RawMaterialValidator.ERROR_DIMENSION_LOCKED,
        )
      }
      if (defaultSupplierId != existing.defaultSupplierId && defaultSupplierId != null) {
        val supplier =
          inventoryDao.getSupplierById(defaultSupplierId)
            ?: throw RawMaterialValidationException(
              RawMaterialValidationField.SUPPLIER,
              RawMaterialValidator.ERROR_SUPPLIER_INACTIVE_OR_INVALID,
            )
        if (!SupplierValidator.isSelectableForNewTransaction(supplier)) {
          throw RawMaterialValidationException(
            RawMaterialValidationField.SUPPLIER,
            RawMaterialValidator.ERROR_SUPPLIER_INACTIVE_OR_INVALID,
          )
        }
      }

      inventoryDao.updateRawMaterial(
        existing.copy(
          name = validatedName,
          category = RawMaterialValidator.normalizeOptionalText(category),
          dimension = displayUnit.dimension,
          displayUnit = displayUnit,
          reorderThresholdBase = reorderThresholdBase,
          referenceCostSen = referenceCostSen,
          referenceQtyBase = referenceQtyBase,
          defaultSupplierId = defaultSupplierId,
          updatedAt = nowEpochMs,
        )
      )
    }

  suspend fun archiveRawMaterial(
    rawMaterialId: Long,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    setRawMaterialActive(rawMaterialId = rawMaterialId, isActive = false, nowEpochMs = nowEpochMs)
  }

  suspend fun restoreRawMaterial(
    rawMaterialId: Long,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    setRawMaterialActive(rawMaterialId = rawMaterialId, isActive = true, nowEpochMs = nowEpochMs)
  }

  suspend fun setRawMaterialActive(
    rawMaterialId: Long,
    isActive: Boolean,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    val existing =
      inventoryDao.getRawMaterialById(rawMaterialId)
        ?: throw IllegalArgumentException("Raw material $rawMaterialId not found")
    if (existing.isActive == isActive) return
    inventoryDao.setRawMaterialActive(rawMaterialId, isActive, nowEpochMs)
  }

  suspend fun recordStockIn(
    rawMaterialId: Long,
    inputQuantityText: String,
    inputUnit: MeasurementUnit,
    totalCostSen: Long = 0L,
    supplierId: Long? = null,
    transactionRef: String = "RAW_IN:${rawMaterialId}:${UUID.randomUUID()}",
    notes: String? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long =
    database.withTransaction {
      val material =
        inventoryDao.getRawMaterialById(rawMaterialId)
          ?: throw IllegalArgumentException("Raw material $rawMaterialId not found")
      require(material.isActive) { "Archived raw material cannot record new stock-in movements" }
      if (supplierId != null) {
        val supplier =
          inventoryDao.getSupplierById(supplierId)
            ?: throw RawMaterialValidationException(
              RawMaterialValidationField.SUPPLIER,
              RawMaterialValidator.ERROR_SUPPLIER_INACTIVE_OR_INVALID,
            )
        if (!SupplierValidator.isSelectableForNewTransaction(supplier)) {
          throw RawMaterialValidationException(
            RawMaterialValidationField.SUPPLIER,
            RawMaterialValidator.ERROR_SUPPLIER_INACTIVE_OR_INVALID,
          )
        }
      }
      recordRawMaterialMovement(
        rawMaterialId = rawMaterialId,
        movementType = RawMovementType.PURCHASE_IN,
        inputQuantityText = inputQuantityText,
        inputUnit = inputUnit,
        isOutbound = false,
        totalCostSen = totalCostSen,
        // Generic supplier reference on schema v4; sourceId stores SupplierEntity.id (not a PO ID).
        sourceType = SourceReferenceType.SUPPLIER_PURCHASE,
        sourceId = supplierId,
        transactionRef = transactionRef,
        notes = RawMaterialValidator.normalizeOptionalText(notes),
        nowEpochMs = nowEpochMs,
      )
    }

  suspend fun recordManualAdjustment(
    rawMaterialId: Long,
    inputQuantityText: String,
    inputUnit: MeasurementUnit,
    isOutbound: Boolean,
    transactionRef: String = "RAW_ADJ:${rawMaterialId}:${UUID.randomUUID()}",
    notes: String? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long =
    database.withTransaction {
      val material =
        inventoryDao.getRawMaterialById(rawMaterialId)
          ?: throw IllegalArgumentException("Raw material $rawMaterialId not found")
      require(material.isActive) { "Archived raw material cannot record manual adjustments" }
      recordRawMaterialMovement(
        rawMaterialId = rawMaterialId,
        movementType = RawMovementType.ADJUSTMENT,
        inputQuantityText = inputQuantityText,
        inputUnit = inputUnit,
        isOutbound = isOutbound,
        totalCostSen = 0L,
        sourceType = SourceReferenceType.MANUAL_ADJUSTMENT,
        sourceId = null,
        transactionRef = transactionRef,
        notes = RawMaterialValidator.normalizeOptionalText(notes),
        nowEpochMs = nowEpochMs,
      )
    }

  /**
   * Records a supplier return using [RawMovementType.SUPPLIER_RETURN_OUT] as the authoritative
   * movement classification.
   *
   * On Room schema v4, [SourceReferenceType.SUPPLIER_PURCHASE] is used strictly as the existing
   * generic supplier reference type and [sourceId] stores the selected [SupplierEntity.id]
   * (never a purchase order ID). A supplier return never updates [RawMaterialEntity.referenceCostSen]
   * or [RawMaterialEntity.referenceQtyBase].
   */
  suspend fun recordSupplierReturn(
    rawMaterialId: Long,
    inputQuantityText: String,
    inputUnit: MeasurementUnit,
    supplierId: Long? = null,
    transactionRef: String = "RAW_RET:${rawMaterialId}:${UUID.randomUUID()}",
    notes: String? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long =
    database.withTransaction {
      val material =
        inventoryDao.getRawMaterialById(rawMaterialId)
          ?: throw IllegalArgumentException("Raw material $rawMaterialId not found")
      require(material.isActive) { "Archived raw material cannot record supplier returns" }
      if (supplierId != null) {
        val supplier =
          inventoryDao.getSupplierById(supplierId)
            ?: throw RawMaterialValidationException(
              RawMaterialValidationField.SUPPLIER,
              RawMaterialValidator.ERROR_SUPPLIER_INACTIVE_OR_INVALID,
            )
        if (!SupplierValidator.isSelectableForNewTransaction(supplier)) {
          throw RawMaterialValidationException(
            RawMaterialValidationField.SUPPLIER,
            RawMaterialValidator.ERROR_SUPPLIER_INACTIVE_OR_INVALID,
          )
        }
      }
      recordRawMaterialMovement(
        rawMaterialId = rawMaterialId,
        movementType = RawMovementType.SUPPLIER_RETURN_OUT,
        inputQuantityText = inputQuantityText,
        inputUnit = inputUnit,
        isOutbound = true,
        totalCostSen = 0L,
        sourceType = SourceReferenceType.SUPPLIER_PURCHASE,
        sourceId = supplierId,
        transactionRef = transactionRef,
        notes = RawMaterialValidator.normalizeOptionalText(notes),
        nowEpochMs = nowEpochMs,
      )
    }

  /**
   * Inserts a validated raw material ledger movement inside a single database transaction.
   *
   * Scoped Module 4 non-negative stock guard: atomically rejects outbound manual [RawMovementType.ADJUSTMENT]
   * (`isOutbound = true`) and [RawMovementType.SUPPLIER_RETURN_OUT] movements exceeding current
   * ledger-derived on-hand stock. Existing Phase 1 [recordRawMaterialWastage] and
   * [ProductionRepository] (`PRODUCTION_OUT`) paths are intentionally not covered by this guard.
   */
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

      // Scoped atomic non-negative stock enforcement for Module 4 outbound paths only
      if (
        isOutbound &&
          (movementType == RawMovementType.ADJUSTMENT ||
            movementType == RawMovementType.SUPPLIER_RETURN_OUT)
      ) {
        val availableBase = inventoryDao.getRawMaterialOnHandBase(rawMaterialId)
        if (magnitudeBase > availableBase) {
          throw InsufficientStockException(
            availableBase = availableBase,
            requestedBase = magnitudeBase,
            displayUnit = material.displayUnit,
            materialName = material.name,
            message =
              RawMaterialValidator.formatInsufficientStockMessage(
                materialName = material.name,
                requestedBase = magnitudeBase,
                requestedUnit = inputUnit,
                availableBase = availableBase,
                displayUnit = material.displayUnit,
              ),
          )
        }
      }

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
    transactionRef: String = "WASTAGE_RAW:${rawMaterialId}:${UUID.randomUUID()}",
    enforceAvailableStock: Boolean = false,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long =
    database.withTransaction {
      inventoryDao.getWastageByTransactionRef(transactionRef)?.let { existing ->
        return@withTransaction existing.id
      }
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

      if (enforceAvailableStock) {
        val availableBase = inventoryDao.getRawMaterialOnHandBase(rawMaterialId)
        if (magnitudeBase > availableBase) {
          throw InsufficientStockException(
            availableBase = availableBase,
            requestedBase = magnitudeBase,
            displayUnit = material.displayUnit,
            materialName = material.name,
            message =
              RawMaterialValidator.formatInsufficientStockMessage(
                materialName = material.name,
                requestedBase = magnitudeBase,
                requestedUnit = inputUnit,
                availableBase = availableBase,
                displayUnit = material.displayUnit,
              ),
          )
        }
      }

      val wastageId =
        inventoryDao.insertWastageRecord(
          WastageRecordEntity(
            transactionRef = transactionRef,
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
          transactionRef = "RAW_OUT:${transactionRef}",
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
    transactionRef: String = "WASTAGE_FG:${productVariantId}:${UUID.randomUUID()}",
    enforceAvailableStock: Boolean = false,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long =
    database.withTransaction {
      inventoryDao.getWastageByTransactionRef(transactionRef)?.let { existing ->
        return@withTransaction existing.id
      }
      require(quantityUnits > 0) { "Finished goods wastage units must be > 0" }
      require(estimatedLossSen >= 0L) { "Wastage loss must be >= 0" }
      require(reason.isNotBlank()) { "Wastage reason is required" }

      val variant =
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

      if (enforceAvailableStock) {
        val physicalUnits = inventoryDao.getFinishedGoodsPhysicalUnits(productVariantId)
        val reservedUnits = inventoryDao.getVariantReservedUnits(productVariantId)
        val availableUnits = (physicalUnits - reservedUnits).coerceAtLeast(0)
        if (quantityUnits > availableUnits) {
          val product = productDao.getProductById(variant.productId)
          val variantLabel =
            if (product != null) "${product.name} (${variant.variantName})" else variant.variantName
          throw com.example.domain.validation.InsufficientFinishedStockException(
            availableUnits = availableUnits,
            physicalUnits = physicalUnits,
            reservedUnits = reservedUnits,
            requestedUnits = quantityUnits,
            variantLabel = variantLabel,
            message =
              com.example.domain.validation.ProductionValidator.formatInsufficientFinishedStockMessage(
                variantLabel = variantLabel,
                requestedUnits = quantityUnits,
                availableUnits = availableUnits,
                physicalUnits = physicalUnits,
                reservedUnits = reservedUnits,
              ),
          )
        }
      }

      val wastageId =
        inventoryDao.insertWastageRecord(
          WastageRecordEntity(
            transactionRef = transactionRef,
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
          transactionRef = "FG_OUT:${transactionRef}",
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
