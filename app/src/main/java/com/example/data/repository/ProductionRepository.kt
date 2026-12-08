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
import com.example.data.local.model.ProductionBatchWithUsage
import com.example.domain.model.FinishedMovementType
import com.example.domain.model.ProductionBatchStatus
import com.example.domain.model.ProductionMethod
import com.example.domain.model.RawMovementType
import com.example.domain.model.SourceReferenceType
import com.example.domain.util.CostAllocator
import com.example.domain.util.UnitConverter
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class ProductionRepository(
  private val database: KekBatikDatabase,
  private val productionDao: ProductionDao,
  private val productDao: ProductDao,
  private val recipeDao: RecipeDao,
  private val inventoryDao: InventoryDao,
  private val orderDao: OrderDao,
) {
  fun observeAllBatches(): Flow<List<ProductionBatchWithUsage>> =
    productionDao.observeAllBatchesWithUsage()

  fun observeBatch(batchId: Long): Flow<ProductionBatchWithUsage?> =
    productionDao.observeBatchWithUsage(batchId)

  suspend fun createBatch(
    batchCode: String,
    productVariantId: Long,
    recipeVersionId: Long?,
    productionMethod: ProductionMethod,
    orderId: Long?,
    plannedUnits: Int,
    notes: String? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long =
    database.withTransaction {
      require(batchCode.isNotBlank()) { "batchCode is required" }
      require(plannedUnits > 0) { "plannedUnits must be > 0" }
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
      } else {
        require(orderId != null) { "MADE_TO_ORDER batches must link to an orderId" }
        val linkedOrder =
          orderDao.getOrderById(orderId)
            ?: throw IllegalArgumentException("Linked order $orderId not found")
        require(
          linkedOrder.status != com.example.domain.model.OrderStatus.CANCELLED &&
            linkedOrder.status != com.example.domain.model.OrderStatus.DELIVERED
        ) {
          "Cannot create MADE_TO_ORDER batch for order in status ${linkedOrder.status}"
        }
        val orderItems = orderDao.getItemsForOrder(orderId)
        require(orderItems.any { it.productVariantId == productVariantId }) {
          "Linked order $orderId does not contain variant $productVariantId"
        }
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
              ?: throw IllegalArgumentException("Recipe ${versionWithItems.version.recipeId} not found")
          require(foundRecipe.productVariantId == productVariantId) {
            "RecipeVersion ${versionWithItems.version.id} belongs to variant ${foundRecipe.productVariantId}, not batch variant $productVariantId"
          }
          foundRecipe
        }

      val batchId =
        productionDao.insertBatch(
          ProductionBatchEntity(
            batchCode = batchCode.trim(),
            transactionRef = "BATCH:${batchCode.trim()}:${UUID.randomUUID()}",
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

      if (recipeVersionWithItems != null && recipeVersionWithItems.items.isNotEmpty()) {
        val yieldUnits = recipeVersionWithItems.version.yieldUnits.toLong()
        val usageSnapshots =
          recipeVersionWithItems.items.map { item ->
            val material =
              inventoryDao.getRawMaterialById(item.rawMaterialId)
                ?: throw IllegalArgumentException("Raw material ${item.rawMaterialId} not found")
            val scaledPlanned =
              (item.quantityRequiredBase * plannedUnits.toLong() + yieldUnits - 1L) / yieldUnits
            ProductionMaterialUsageEntity(
              productionBatchId = batchId,
              rawMaterialId = material.id,
              materialNameSnapshot = material.name,
              plannedQuantityBase = scaledPlanned.coerceAtLeast(1L),
              actualQuantityUsedBase = scaledPlanned.coerceAtLeast(1L),
              unitSnapshot = item.displayUnit,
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
      var totalBatchCostSen = 0L

      for (usage in usages) {
        val actualQtyBase = actualUsageOverridesBase[usage.rawMaterialId] ?: usage.actualQuantityUsedBase
        require(actualQtyBase > 0L) {
          "Actual quantity for ${usage.materialNameSnapshot} must be > 0"
        }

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
}
