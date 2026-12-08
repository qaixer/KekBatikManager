package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.KekBatikDatabase
import com.example.data.local.dao.InventoryDao
import com.example.data.local.dao.OrderDao
import com.example.data.local.dao.ProductDao
import com.example.data.local.dao.ProductionDao
import com.example.data.local.dao.RecipeDao
import com.example.data.local.entity.FinishedGoodsMovementEntity
import com.example.data.local.entity.ProductionBatchEntity
import com.example.data.local.entity.ProductionMaterialUsageEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.entity.WastageRecordEntity
import com.example.data.local.model.ProductionBatchWithUsage
import com.example.domain.model.FinishedMovementType
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.OrderStatus
import com.example.domain.model.ProductionBatchStatus
import com.example.domain.model.ProductionMethod
import com.example.domain.model.RawMovementType
import com.example.domain.model.SourceReferenceType
import com.example.domain.model.WastageTargetType
import com.example.domain.util.CostAllocator
import com.example.domain.util.UnitConverter
import com.example.domain.validation.InsufficientStockException
import com.example.domain.validation.ManualMaterialInputDraft
import com.example.domain.validation.MaterialRequirementCalculator
import com.example.domain.validation.ProductionValidationException
import com.example.domain.validation.ProductionValidationField
import com.example.domain.validation.ProductionValidator
import com.example.domain.validation.RawMaterialValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.Calendar
import java.util.UUID

data class VariantFinishedStockSnapshot(
  val physicalUnits: Int = 0,
  val reservedUnits: Int = 0,
) {
  val availableUnits: Int
    get() = (physicalUnits - reservedUnits).coerceAtLeast(0)
}

class ProductionRepository(
  private val database: KekBatikDatabase,
  private val productionDao: ProductionDao,
  private val productDao: ProductDao,
  private val recipeDao: RecipeDao,
  private val inventoryDao: InventoryDao,
  private val orderDao: OrderDao,
  private val inventoryRepository: InventoryRepository =
    InventoryRepository(
      database = database,
      inventoryDao = inventoryDao,
      productDao = productDao,
      productionDao = productionDao,
    ),
) {
  fun observeAllBatches(): Flow<List<ProductionBatchWithUsage>> =
    productionDao.observeAllBatchesWithUsage()

  fun observeBatch(batchId: Long): Flow<ProductionBatchWithUsage?> =
    productionDao.observeBatchWithUsage(batchId)

  fun observeBatchRawStockMovements(batchId: Long): Flow<List<StockMovementEntity>> =
    productionDao.observeBatchRawStockMovements(batchId)

  fun observeBatchFinishedGoodsMovements(batchId: Long): Flow<List<FinishedGoodsMovementEntity>> =
    inventoryDao.observeFinishedGoodsMovementsForBatch(batchId)

  fun observeBatchWastageRecords(batchId: Long): Flow<List<WastageRecordEntity>> =
    inventoryDao.observeWastageRecordsForBatch(batchId)

  fun observeVariantFinishedStock(variantId: Long): Flow<VariantFinishedStockSnapshot> =
    combine(
      inventoryDao.observeFinishedGoodsPhysicalUnits(variantId),
      inventoryDao.observeVariantReservedUnits(variantId),
    ) { physical, reserved ->
      VariantFinishedStockSnapshot(physicalUnits = physical, reservedUnits = reserved)
    }

  suspend fun generateNextBatchCode(nowEpochMs: Long = System.currentTimeMillis()): String {
    val calendar =
      Calendar.getInstance().apply {
        timeInMillis = nowEpochMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
    val dayStartMs = calendar.timeInMillis
    calendar.add(Calendar.DAY_OF_YEAR, 1)
    val dayEndMs = calendar.timeInMillis

    var sequence = productionDao.countBatchesCreatedInRange(dayStartMs, dayEndMs) + 1
    var candidate = ProductionValidator.formatBatchCode(nowEpochMs, sequence)
    while (productionDao.getBatchByCode(candidate) != null) {
      sequence += 1
      candidate = ProductionValidator.formatBatchCode(nowEpochMs, sequence)
    }
    return candidate
  }

  /**
   * Stage A — Batch Planning:
   * Creates a [ProductionBatchStatus.PLANNED] batch and snapshots material usage requirements
   * from either the selected [recipeVersionId] OR [manualMaterialInputs] (for recipe-less
   * historical [ProductionMethod.MADE_TO_ORDER] batches). Never deducts or reserves stock.
   */
  suspend fun createBatch(
    batchCode: String,
    productVariantId: Long,
    recipeVersionId: Long?,
    productionMethod: ProductionMethod,
    orderId: Long?,
    plannedUnits: Int,
    notes: String? = null,
    manualMaterialInputs: List<ManualMaterialInputDraft> = emptyList(),
    transactionRef: String? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long =
    database.withTransaction {
      val trimmedCode = batchCode.trim()
      require(trimmedCode.isNotBlank()) { "batchCode is required" }
      require(plannedUnits > 0) { "plannedUnits must be > 0" }

      // Idempotency check if caller supplied a deterministic/submission-scoped transactionRef
      val resolvedTxRef =
        transactionRef?.trim()?.takeIf { it.isNotEmpty() }
          ?: "BATCH:$trimmedCode:${UUID.randomUUID()}"
      productionDao.getBatchByTransactionRef(resolvedTxRef)?.let { existing ->
        return@withTransaction existing.id
      }

      if (productionDao.getBatchByCode(trimmedCode) != null) {
        throw ProductionValidationException(
          field = ProductionValidationField.BATCH_CODE,
          message = "Batch code '$trimmedCode' already exists. Choose a unique code.",
        )
      }

      val variant =
        productDao.getVariantById(productVariantId)
          ?: throw IllegalArgumentException("Variant $productVariantId not found")
      val product =
        productDao.getProductById(variant.productId)
          ?: throw IllegalArgumentException("Product ${variant.productId} not found")

      if (productionMethod == ProductionMethod.READY_STOCK) {
        require(product.isActive) {
          "Cannot create READY_STOCK production batch: product '${product.name}' is archived"
        }
        require(variant.isActive) {
          "Cannot create READY_STOCK production batch: variant '${variant.variantName}' is archived"
        }
        if (recipeVersionId == null) {
          throw ProductionValidationException(
            field = ProductionValidationField.RECIPE,
            message = ProductionValidator.ERROR_READY_STOCK_RECIPE_REQUIRED,
          )
        }
        if (manualMaterialInputs.isNotEmpty()) {
          throw ProductionValidationException(
            field = ProductionValidationField.MANUAL_MATERIALS,
            message = "Manual material inputs are only supported for recipe-less Made-to-Order batches",
          )
        }
      } else {
        require(orderId != null) { "MADE_TO_ORDER batches must link to an orderId" }
        val linkedOrder =
          orderDao.getOrderById(orderId)
            ?: throw IllegalArgumentException("Linked order $orderId not found")
        require(
          linkedOrder.status != OrderStatus.CANCELLED && linkedOrder.status != OrderStatus.DELIVERED
        ) {
          "Cannot create MADE_TO_ORDER batch for order in status ${linkedOrder.status}"
        }
        val orderItems = orderDao.getItemsForOrder(orderId)
        require(orderItems.any { it.productVariantId == productVariantId }) {
          "Linked order $orderId does not contain variant $productVariantId"
        }
      }

      if (recipeVersionId != null && manualMaterialInputs.isNotEmpty()) {
        throw ProductionValidationException(
          field = ProductionValidationField.MANUAL_MATERIALS,
          message = "Cannot combine a recipe version with manual material inputs on the same batch",
        )
      }

      val recipeVersionWithItems =
        recipeVersionId?.let {
          recipeDao.getRecipeVersionWithItems(it)
            ?: throw IllegalArgumentException("RecipeVersion $it not found")
        }
      val recipe =
        recipeVersionWithItems?.let { versionWithItems ->
          val foundRecipe =
            recipeDao.getRecipeById(versionWithItems.version.recipeId)
              ?: throw IllegalArgumentException(
                "Recipe ${versionWithItems.version.recipeId} not found"
              )
          require(foundRecipe.productVariantId == productVariantId) {
            "RecipeVersion ${versionWithItems.version.id} belongs to variant ${foundRecipe.productVariantId}, not batch variant $productVariantId"
          }
          if (productionMethod == ProductionMethod.READY_STOCK) {
            require(foundRecipe.isActive) {
              "Cannot create READY_STOCK production batch: recipe '${foundRecipe.name}' is archived"
            }
          }
          // For MADE_TO_ORDER, archived recipes belonging to this exact variant are allowed read-only.
          foundRecipe
        }

      // Validate every recipe ingredient against its live RawMaterialEntity for BOTH production
      // methods without modifying historical recipe versions or recipe items.
      val resolvedRecipeUsages =
        if (recipeVersionWithItems != null) {
          val resolved =
            recipeVersionWithItems.items.map { item ->
              val material =
                inventoryDao.getRawMaterialById(item.rawMaterialId)
                  ?: throw IllegalArgumentException("Raw material ${item.rawMaterialId} not found")
              item to material
            }
          val archivedMaterialNames =
            resolved
              .filter { (_, material) -> !material.isActive }
              .map { (_, material) -> material.name }
              .distinct()
          if (archivedMaterialNames.isNotEmpty()) {
            throw ProductionValidationException(
              field = ProductionValidationField.RECIPE,
              message = ProductionValidator.formatArchivedRecipeMaterialsMessage(archivedMaterialNames),
            )
          }
          resolved
        } else {
          emptyList()
        }

      // Validate manual material inputs before inserting batch so everything is atomic
      val resolvedManualUsages =
        if (recipeVersionId == null && manualMaterialInputs.isNotEmpty()) {
          if (manualMaterialInputs.map { it.rawMaterialId }.toSet().size != manualMaterialInputs.size) {
            throw ProductionValidationException(
              field = ProductionValidationField.MANUAL_MATERIALS,
              message = ProductionValidator.ERROR_MANUAL_MATERIALS_DUPLICATE,
            )
          }
          manualMaterialInputs.map { input ->
            require(input.plannedQuantityBase > 0L) {
              "Manual material planned quantity must be > 0"
            }
            val material =
              inventoryDao.getRawMaterialById(input.rawMaterialId)
                ?: throw IllegalArgumentException("Raw material ${input.rawMaterialId} not found")
            require(material.isActive) {
              "Manual material '${material.name}' is archived; select an active raw material"
            }
            require(input.displayUnit.dimension == material.dimension) {
              "Unit ${input.displayUnit.symbol} is incompatible with '${material.name}' (${material.dimension})"
            }
            Triple(material, input.plannedQuantityBase, input.displayUnit)
          }
        } else {
          emptyList()
        }

      val batchId =
        productionDao.insertBatch(
          ProductionBatchEntity(
            batchCode = trimmedCode,
            transactionRef = resolvedTxRef,
            productVariantId = productVariantId,
            recipeVersionId = recipeVersionId,
            orderId = orderId,
            productionMethod = productionMethod,
            productNameSnapshot = product.name,
            variantNameSnapshot = variant.variantName,
            recipeNameSnapshot = recipe?.name,
            recipeVersionNumberSnapshot = recipeVersionWithItems?.version?.versionNumber,
            plannedUnits = plannedUnits,
            actualUnitsProduced = 0,
            totalProductionCostSen = 0L,
            status = ProductionBatchStatus.PLANNED,
            startedAt = null,
            completedAt = null,
            notes = notes?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = nowEpochMs,
            updatedAt = nowEpochMs,
          )
        )

      if (recipeVersionWithItems != null && resolvedRecipeUsages.isNotEmpty()) {
        val yieldUnits = recipeVersionWithItems.version.yieldUnits
        val usageSnapshots =
          resolvedRecipeUsages.map { (item, material) ->
            val scaledPlanned =
              MaterialRequirementCalculator.scaleRecipeQuantity(
                quantityRequiredBase = item.quantityRequiredBase,
                plannedUnits = plannedUnits,
                yieldUnits = yieldUnits,
              )
            ProductionMaterialUsageEntity(
              productionBatchId = batchId,
              rawMaterialId = material.id,
              materialNameSnapshot = material.name,
              plannedQuantityBase = scaledPlanned,
              actualQuantityUsedBase = scaledPlanned,
              unitSnapshot = item.displayUnit,
              costBasisSen = material.referenceCostSen,
              costBasisQtyBase = material.referenceQtyBase,
              totalCostSen = 0L,
              recordedAt = nowEpochMs,
            )
          }
        productionDao.insertMaterialUsages(usageSnapshots)
      } else if (resolvedManualUsages.isNotEmpty()) {
        val usageSnapshots =
          resolvedManualUsages.map { (material, plannedBase, displayUnit) ->
            ProductionMaterialUsageEntity(
              productionBatchId = batchId,
              rawMaterialId = material.id,
              materialNameSnapshot = material.name,
              plannedQuantityBase = plannedBase,
              actualQuantityUsedBase = plannedBase,
              unitSnapshot = displayUnit,
              costBasisSen = material.referenceCostSen,
              costBasisQtyBase = material.referenceQtyBase,
              totalCostSen = 0L,
              recordedAt = nowEpochMs,
            )
          }
        productionDao.insertMaterialUsages(usageSnapshots)
      }

      batchId
    }

  suspend fun startBatch(
    batchId: Long,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) =
    database.withTransaction {
      val batch =
        productionDao.getBatchById(batchId)
          ?: throw IllegalArgumentException("ProductionBatch $batchId not found")
      if (batch.status == ProductionBatchStatus.IN_PROGRESS) {
        return@withTransaction
      }
      require(batch.status == ProductionBatchStatus.PLANNED) {
        "Batch ${batch.batchCode} cannot be started from status ${batch.status}"
      }
      productionDao.updateBatch(
        batch.copy(
          status = ProductionBatchStatus.IN_PROGRESS,
          startedAt = batch.startedAt ?: nowEpochMs,
          updatedAt = nowEpochMs,
        )
      )
    }

  /**
   * Standard cancellation when no new materials are wasted.
   * Transitions PLANNED or IN_PROGRESS -> CANCELLED with zero PRODUCTION_OUT / PRODUCTION_IN.
   */
  suspend fun cancelBatch(
    batchId: Long,
    cancellationNote: String? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) =
    database.withTransaction {
      val batch =
        productionDao.getBatchById(batchId)
          ?: throw IllegalArgumentException("ProductionBatch $batchId not found")
      require(
        batch.status == ProductionBatchStatus.PLANNED ||
          batch.status == ProductionBatchStatus.IN_PROGRESS
      ) {
        "Batch ${batch.batchCode} cannot be cancelled from status ${batch.status}"
      }
      require(batch.completedAt == null) { "Batch ${batch.batchCode} is already completed" }

      val usages = productionDao.getMaterialUsagesForBatch(batchId)
      usages.forEach { usage ->
        productionDao.updateMaterialUsage(
          usage.copy(
            actualQuantityUsedBase = 0L,
            totalCostSen = 0L,
            recordedAt = nowEpochMs,
          )
        )
      }

      val cleanNote = ProductionValidator.normalizeOptionalText(cancellationNote)
      val mergedNotes =
        when {
          cleanNote == null -> batch.notes
          batch.notes.isNullOrBlank() -> "[Cancelled] $cleanNote"
          else -> "${batch.notes}\n[Cancelled] $cleanNote"
        }

      productionDao.updateBatch(
        batch.copy(
          actualUnitsProduced = 0,
          totalProductionCostSen = 0L,
          status = ProductionBatchStatus.CANCELLED,
          completedAt = null,
          notes = mergedNotes,
          updatedAt = nowEpochMs,
        )
      )
    }

  /**
   * Total-loss cancellation workflow for batches that produce 0 sellable units:
   * - Never marks the batch COMPLETED (preserving `actual_units_produced > 0` invariant).
   * - Atomically validates all wasted raw material quantities against live on-hand stock.
   * - Records separate [WastageRecordEntity] (RAW_MATERIAL) + [StockMovementEntity] (WASTAGE_OUT)
   *   rows linked to this batch with deterministic idempotent transaction references.
   * - Writes ZERO PRODUCTION_OUT and ZERO PRODUCTION_IN movements.
   * - Resets [ProductionMaterialUsageEntity.actualQuantityUsedBase] to 0 to prevent double counting.
   * - Transitions batch to [ProductionBatchStatus.CANCELLED] preserving startedAt and audit notes.
   */
  suspend fun cancelBatchWithTotalLoss(
    batchId: Long,
    materialLossQuantitiesBase: Map<Long, Long>,
    reason: String,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) =
    database.withTransaction {
      val batch =
        productionDao.getBatchById(batchId)
          ?: throw IllegalArgumentException("ProductionBatch $batchId not found")
      require(
        batch.status == ProductionBatchStatus.PLANNED ||
          batch.status == ProductionBatchStatus.IN_PROGRESS
      ) {
        "Batch ${batch.batchCode} cannot record total-loss cancellation from status ${batch.status}"
      }
      require(batch.completedAt == null) { "Batch ${batch.batchCode} is already completed" }
      val cleanReason = reason.trim()
      require(cleanReason.isNotEmpty()) { "Total-loss wastage reason is required" }

      val usages = productionDao.getMaterialUsagesForBatch(batchId)
      val usagesByMaterialId = usages.associateBy { it.rawMaterialId }

      for ((rawMaterialId, qty) in materialLossQuantitiesBase) {
        require(qty >= 0L) { "Wasted quantity cannot be negative" }
        if (qty > 0L) {
          require(rawMaterialId in usagesByMaterialId) {
            "Raw material $rawMaterialId is not associated with batch ${batch.batchCode}"
          }
        }
      }

      val positiveLosses =
        usages.mapNotNull { usage ->
          val lossBase = materialLossQuantitiesBase[usage.rawMaterialId] ?: 0L
          if (lossBase > 0L) usage to lossBase else null
        }

      val priorRawWastages =
        inventoryDao.getWastageRecordsForBatch(batchId).filter {
          it.targetType == WastageTargetType.RAW_MATERIAL
        }
      require(positiveLosses.isNotEmpty() || priorRawWastages.isNotEmpty()) {
        "Record at least one wasted raw material quantity before cancelling as total loss"
      }

      // Atomic stock availability check BEFORE writing any wastage or status update
      for ((usage, lossBase) in positiveLosses) {
        val material =
          inventoryDao.getRawMaterialById(usage.rawMaterialId)
            ?: throw IllegalArgumentException("Raw material ${usage.rawMaterialId} not found")
        val availableBase = inventoryDao.getRawMaterialOnHandBase(usage.rawMaterialId)
        if (lossBase > availableBase) {
          throw InsufficientStockException(
            availableBase = availableBase,
            requestedBase = lossBase,
            displayUnit = material.displayUnit,
            materialName = material.name,
            message =
              RawMaterialValidator.formatInsufficientStockMessage(
                materialName = material.name,
                requestedBase = lossBase,
                requestedUnit = usage.unitSnapshot,
                availableBase = availableBase,
                displayUnit = material.displayUnit,
              ),
          )
        }
      }

      // Insert deterministic, idempotent batch-linked raw material wastage + WASTAGE_OUT movements
      for ((usage, lossBase) in positiveLosses) {
        val txRef = "WASTAGE_TOTAL_LOSS:batch_${batchId}:mat_${usage.rawMaterialId}"
        if (inventoryDao.getWastageByTransactionRef(txRef) != null) {
          continue
        }
        val lossCostSen =
          CostAllocator.allocateLineCostSen(
            quantityUsedBase = lossBase,
            costBasisSen = usage.costBasisSen,
            costBasisQtyBase = usage.costBasisQtyBase,
          )
        val wastageId =
          inventoryDao.insertWastageRecord(
            WastageRecordEntity(
              transactionRef = txRef,
              targetType = WastageTargetType.RAW_MATERIAL,
              rawMaterialId = usage.rawMaterialId,
              productVariantId = null,
              productionBatchId = batchId,
              quantityBaseOrUnits = lossBase,
              unitLabel = usage.unitSnapshot.symbol,
              estimatedLossSen = lossCostSen,
              reason = cleanReason,
              sourceType = SourceReferenceType.WASTAGE_RECORD,
              sourceId = batchId,
              recordedAt = nowEpochMs,
            )
          )
        inventoryDao.insertStockMovement(
          StockMovementEntity(
            rawMaterialId = usage.rawMaterialId,
            transactionRef = "RAW_OUT:$txRef",
            movementType = RawMovementType.WASTAGE_OUT,
            quantityDeltaBase = -lossBase,
            inputQuantityDisplay = UnitConverter.formatBaseQuantity(lossBase, usage.unitSnapshot),
            inputUnit = usage.unitSnapshot,
            totalCostSen = lossCostSen,
            sourceType = SourceReferenceType.WASTAGE_RECORD,
            sourceId = wastageId,
            notes = cleanReason,
            createdAt = nowEpochMs,
          )
        )
      }

      // Reset actual production usage to 0 so WASTAGE_OUT is not double-counted as PRODUCTION_OUT
      usages.forEach { usage ->
        productionDao.updateMaterialUsage(
          usage.copy(
            actualQuantityUsedBase = 0L,
            totalCostSen = 0L,
            recordedAt = nowEpochMs,
          )
        )
      }

      productionDao.updateBatch(
        batch.copy(
          actualUnitsProduced = 0,
          totalProductionCostSen = 0L,
          status = ProductionBatchStatus.CANCELLED,
          startedAt = batch.startedAt ?: nowEpochMs,
          completedAt = null,
          notes = ProductionValidator.formatTotalLossNotes(batch.notes, cleanReason),
          updatedAt = nowEpochMs,
        )
      )
    }

  /**
   * Stage B — Atomic Production Completion:
   * - Requires status PLANNED or IN_PROGRESS, `completedAt == null`, `actualUnitsProduced > 0`,
   *   and non-empty material inputs (`usages.isNotEmpty()`).
   * - Validates EVERY material's actual consumption against live ledger-derived raw material
   *   on-hand stock inside this transaction BEFORE writing any ledger row.
   * - Atomically writes PRODUCTION_OUT movements, PRODUCTION_IN movement, updated material usages,
   *   and COMPLETED batch status, rolling back everything if any validation fails.
   */
  suspend fun completeBatch(
    batchId: Long,
    actualUnitsProduced: Int,
    actualUsageOverridesBase: Map<Long, Long> = emptyMap(),
    nowEpochMs: Long = System.currentTimeMillis(),
  ) =
    database.withTransaction {
      val batch =
        productionDao.getBatchById(batchId)
          ?: throw IllegalArgumentException("ProductionBatch $batchId not found")
      require(
        batch.status == ProductionBatchStatus.PLANNED ||
          batch.status == ProductionBatchStatus.IN_PROGRESS
      ) {
        "Batch ${batch.batchCode} cannot be completed from status ${batch.status}"
      }
      require(batch.completedAt == null) { "Batch ${batch.batchCode} already completed" }
      require(actualUnitsProduced > 0) {
        "actualUnitsProduced must be > 0 to complete production batch"
      }

      val usages = productionDao.getMaterialUsagesForBatch(batchId)
      if (usages.isEmpty()) {
        throw ProductionValidationException(
          field = ProductionValidationField.MANUAL_MATERIALS,
          message =
            "Cannot complete batch ${batch.batchCode}: no raw material inputs are recorded for this batch.",
        )
      }

      val usageMaterialIds = usages.map { it.rawMaterialId }.toSet()
      for (overrideMaterialId in actualUsageOverridesBase.keys) {
        require(overrideMaterialId in usageMaterialIds) {
          "Override raw material $overrideMaterialId does not belong to batch ${batch.batchCode}"
        }
      }

      // Stage B Pass 1: Validate ALL actual quantities and live ledger stock BEFORE any write
      val resolvedUsages =
        usages.map { usage ->
          val actualQtyBase =
            actualUsageOverridesBase[usage.rawMaterialId] ?: usage.actualQuantityUsedBase
          require(actualQtyBase > 0L) {
            "Actual quantity for ${usage.materialNameSnapshot} must be > 0"
          }
          val material =
            inventoryDao.getRawMaterialById(usage.rawMaterialId)
              ?: throw IllegalArgumentException("Raw material ${usage.rawMaterialId} not found")
          val availableBase = inventoryDao.getRawMaterialOnHandBase(usage.rawMaterialId)
          if (actualQtyBase > availableBase) {
            throw InsufficientStockException(
              availableBase = availableBase,
              requestedBase = actualQtyBase,
              displayUnit = material.displayUnit,
              materialName = material.name,
              message =
                RawMaterialValidator.formatInsufficientStockMessage(
                  materialName = material.name,
                  requestedBase = actualQtyBase,
                  requestedUnit = usage.unitSnapshot,
                  availableBase = availableBase,
                  displayUnit = material.displayUnit,
                ),
            )
          }
          usage to actualQtyBase
        }

      // Stage B Pass 2: Atomically commit usage updates, PRODUCTION_OUT, PRODUCTION_IN, and COMPLETED
      var totalBatchCostSen = 0L
      for ((usage, actualQtyBase) in resolvedUsages) {
        val lineCostSen =
          CostAllocator.allocateLineCostSen(
            quantityUsedBase = actualQtyBase,
            costBasisSen = usage.costBasisSen,
            costBasisQtyBase = usage.costBasisQtyBase,
          )
        totalBatchCostSen = Math.addExact(totalBatchCostSen, lineCostSen)

        productionDao.updateMaterialUsage(
          usage.copy(
            actualQuantityUsedBase = actualQtyBase,
            totalCostSen = lineCostSen,
            recordedAt = nowEpochMs,
          )
        )

        inventoryDao.insertStockMovement(
          StockMovementEntity(
            rawMaterialId = usage.rawMaterialId,
            transactionRef = "PROD_OUT:batch_${batchId}:mat_${usage.rawMaterialId}",
            movementType = RawMovementType.PRODUCTION_OUT,
            quantityDeltaBase = -actualQtyBase,
            inputQuantityDisplay = UnitConverter.formatBaseQuantity(actualQtyBase, usage.unitSnapshot),
            inputUnit = usage.unitSnapshot,
            totalCostSen = lineCostSen,
            sourceType = SourceReferenceType.PRODUCTION_BATCH,
            sourceId = batchId,
            notes = "Consumed in batch ${batch.batchCode}",
            createdAt = nowEpochMs,
          )
        )
      }

      inventoryDao.insertFinishedGoodsMovement(
        FinishedGoodsMovementEntity(
          productVariantId = batch.productVariantId,
          transactionRef = "PROD_IN:batch_${batchId}",
          movementType = FinishedMovementType.PRODUCTION_IN,
          quantityDelta = actualUnitsProduced,
          sourceType = SourceReferenceType.PRODUCTION_BATCH,
          sourceId = batchId,
          productionBatchId = batchId,
          orderId = batch.orderId,
          notes = "Produced in batch ${batch.batchCode}",
          createdAt = nowEpochMs,
        )
      )

      productionDao.updateBatch(
        batch.copy(
          actualUnitsProduced = actualUnitsProduced,
          totalProductionCostSen = totalBatchCostSen,
          status = ProductionBatchStatus.COMPLETED,
          startedAt = batch.startedAt ?: nowEpochMs,
          completedAt = nowEpochMs,
          updatedAt = nowEpochMs,
        )
      )
    }

  /**
   * Records batch-linked Raw Material Wastage.
   * Permitted ONLY for batches in [ProductionBatchStatus.IN_PROGRESS] or [ProductionBatchStatus.COMPLETED].
   * Strictly enforces live raw material on-hand stock, batch material linkage (including manual inputs),
   * separate WASTAGE_OUT movement, and idempotency via [transactionRef].
   */
  suspend fun recordProductionRawMaterialWastage(
    batchId: Long,
    rawMaterialId: Long,
    inputQuantityText: String,
    inputUnit: MeasurementUnit,
    estimatedLossSen: Long,
    reason: String,
    transactionRef: String = "WASTAGE_RAW:batch_${batchId}:mat_${rawMaterialId}:${UUID.randomUUID()}",
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long =
    database.withTransaction {
      val batch =
        productionDao.getBatchById(batchId)
          ?: throw IllegalArgumentException("ProductionBatch $batchId not found")
      require(
        batch.status == ProductionBatchStatus.IN_PROGRESS ||
          batch.status == ProductionBatchStatus.COMPLETED
      ) {
        "Raw material wastage can only be recorded for IN_PROGRESS or COMPLETED batches (current: ${batch.status})"
      }
      val batchUsages = productionDao.getMaterialUsagesForBatch(batchId)
      require(batchUsages.any { it.rawMaterialId == rawMaterialId }) {
        "Raw material $rawMaterialId is not associated with batch ${batch.batchCode}"
      }
      inventoryRepository.recordRawMaterialWastage(
        rawMaterialId = rawMaterialId,
        inputQuantityText = inputQuantityText,
        inputUnit = inputUnit,
        estimatedLossSen = estimatedLossSen,
        reason = reason,
        productionBatchId = batchId,
        transactionRef = transactionRef,
        enforceAvailableStock = true,
        nowEpochMs = nowEpochMs,
      )
    }

  /**
   * Records batch-linked Finished Goods Wastage.
   * Permitted ONLY after the batch reaches [ProductionBatchStatus.COMPLETED].
   * Atomically validates current available UNRESERVED finished goods stock (`physical - reserved`)
   * for the batch's variant. Note: `production_batch_id` is an audit association, not lot-level tracking.
   */
  suspend fun recordProductionFinishedGoodsWastage(
    batchId: Long,
    quantityUnits: Int,
    estimatedLossSen: Long,
    reason: String,
    transactionRef: String = "WASTAGE_FG:batch_${batchId}:${UUID.randomUUID()}",
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long =
    database.withTransaction {
      val batch =
        productionDao.getBatchById(batchId)
          ?: throw IllegalArgumentException("ProductionBatch $batchId not found")
      require(batch.status == ProductionBatchStatus.COMPLETED) {
        "Finished goods wastage can only be recorded after a batch is COMPLETED (current: ${batch.status})"
      }
      inventoryRepository.recordFinishedGoodsWastage(
        productVariantId = batch.productVariantId,
        quantityUnits = quantityUnits,
        estimatedLossSen = estimatedLossSen,
        reason = reason,
        productionBatchId = batchId,
        transactionRef = transactionRef,
        enforceAvailableStock = true,
        nowEpochMs = nowEpochMs,
      )
    }
}
