package com.example

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.KekBatikDatabase
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OrderLineDraft
import com.example.data.repository.OrderRepository
import com.example.data.repository.ProductRepository
import com.example.data.repository.ProductionRepository
import com.example.data.repository.RecipeIngredientDraft
import com.example.data.repository.RecipeRepository
import com.example.domain.model.FinishedMovementType
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.ProductionBatchStatus
import com.example.domain.model.ProductionMethod
import com.example.domain.model.RawMovementType
import com.example.domain.model.WastageTargetType
import com.example.domain.validation.InsufficientFinishedStockException
import com.example.domain.validation.InsufficientStockException
import com.example.domain.validation.ManualMaterialInputDraft
import com.example.domain.validation.ProductionValidationException
import com.example.domain.validation.RecipeValidationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductionModuleRobolectricTest {

  private lateinit var context: Context
  private lateinit var db: KekBatikDatabase
  private lateinit var productRepo: ProductRepository
  private lateinit var inventoryRepo: InventoryRepository
  private lateinit var recipeRepo: RecipeRepository
  private lateinit var orderRepo: OrderRepository
  private lateinit var productionRepo: ProductionRepository

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    db = KekBatikDatabase.buildInMemoryDatabase(context)
    productRepo = ProductRepository(db.productDao())
    inventoryRepo = InventoryRepository(db, db.inventoryDao(), db.productDao(), db.productionDao())
    recipeRepo = RecipeRepository(db, db.recipeDao(), db.inventoryDao(), db.productDao(), db.productionDao())
    orderRepo = OrderRepository(db, db.orderDao(), db.productDao(), db.inventoryDao(), db.productionDao(), db.customerDao())
    productionRepo =
      ProductionRepository(
        database = db,
        productionDao = db.productionDao(),
        productDao = db.productDao(),
        recipeDao = db.recipeDao(),
        inventoryDao = db.inventoryDao(),
        orderDao = db.orderDao(),
        inventoryRepository = inventoryRepo,
      )
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun t1_recipeVersioningImmutabilityUnreferencedDraftEditAndArchiveGuards() = runBlocking {
    val productId = productRepo.createProduct("Kek Batik Classic")
    val variantId = productRepo.createVariant(productId, "Medium 500g", sellingPriceSen = 2_800L)
    val otherVariantId = productRepo.createVariant(productId, "Large 1kg", sellingPriceSen = 5_200L)

    val butterId =
      inventoryRepo.createRawMaterial(
        name = "Pure Butter",
        displayUnit = MeasurementUnit.G,
        reorderThresholdBase = 200_000L,
        referenceCostSen = 2_000L,
        referenceQtyBase = 1_000_000L,
      )
    val biscuitId =
      inventoryRepo.createRawMaterial(
        name = "Marie Biscuits",
        displayUnit = MeasurementUnit.PACK,
        reorderThresholdBase = 2L,
        referenceCostSen = 400L,
        referenceQtyBase = 1L,
      )

    // Duplicate ingredient rejected
    try {
      recipeRepo.createRecipeWithInitialVersion(
        productVariantId = variantId,
        name = "Dup Recipe",
        description = null,
        yieldUnits = 2,
        yieldWeightGrams = null,
        instructions = null,
        items =
          listOf(
            RecipeIngredientDraft(butterId, 200_000L, MeasurementUnit.G),
            RecipeIngredientDraft(butterId, 100_000L, MeasurementUnit.G),
          ),
      )
      fail("Expected duplicate ingredients to be rejected")
    } catch (_: RecipeValidationException) {
      // Expected
    }

    val recipeId =
      recipeRepo.createRecipeWithInitialVersion(
        productVariantId = variantId,
        name = "Signature Classic",
        description = "Rich chocolate ganache",
        yieldUnits = 2,
        yieldWeightGrams = 1_000,
        instructions = "Melt butter and fold biscuits",
        items = listOf(RecipeIngredientDraft(butterId, 250_000L, MeasurementUnit.G)),
      )
    val v1Id = recipeRepo.getRecipeWithVersions(recipeId)!!.versions.single().version.id

    // Unreferenced draft edit updates v1 in place
    val inPlace =
      recipeRepo.saveRecipeRevision(
        recipeId = recipeId,
        name = "Signature Classic",
        description = "Rich Belgian ganache",
        yieldUnits = 2,
        yieldWeightGrams = 1_000,
        instructions = "Melt butter slowly",
        items =
          listOf(
            RecipeIngredientDraft(butterId, 300_000L, MeasurementUnit.G),
            RecipeIngredientDraft(biscuitId, 2L, MeasurementUnit.PACK),
          ),
      )
    assertFalse(inPlace.createdNewVersion)
    assertEquals(1, inPlace.versionNumber)
    assertEquals(v1Id, inPlace.versionId)

    // Reference v1 in a production batch -> v1 becomes strictly immutable
    val batchId =
      productionRepo.createBatch(
        batchCode = "PB-IMMUT-001",
        productVariantId = variantId,
        recipeVersionId = v1Id,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 2,
      )
    assertEquals(1, recipeRepo.countBatchesReferencingVersion(v1Id))

    // Editing now MUST auto-publish v2 without mutating v1
    val v2Result =
      recipeRepo.saveRecipeRevision(
        recipeId = recipeId,
        name = "Signature Classic",
        description = "Updated ganache ratio",
        yieldUnits = 4,
        yieldWeightGrams = 2_000,
        instructions = "Double chill time",
        items = listOf(RecipeIngredientDraft(butterId, 500_000L, MeasurementUnit.G)),
      )
    assertTrue(v2Result.createdNewVersion)
    assertEquals(2, v2Result.versionNumber)
    assertTrue(v2Result.versionId != v1Id)

    val loaded = recipeRepo.getRecipeWithVersions(recipeId)!!
    assertEquals(2, loaded.versions.size)
    val v1Reloaded = loaded.versions.first { it.version.id == v1Id }
    val v2Reloaded = loaded.versions.first { it.version.id == v2Result.versionId }
    assertFalse(v1Reloaded.version.isCurrent)
    assertEquals(2, v1Reloaded.version.yieldUnits)
    assertEquals(2, v1Reloaded.items.size)
    assertEquals(300_000L, v1Reloaded.items.first { it.rawMaterialId == butterId }.quantityRequiredBase)

    assertTrue(v2Reloaded.version.isCurrent)
    assertEquals(4, v2Reloaded.version.yieldUnits)
    assertEquals(1, v2Reloaded.items.size)
    assertEquals(500_000L, v2Reloaded.items.single().quantityRequiredBase)

    // Cross-variant recipe usage strictly rejected
    try {
      productionRepo.createBatch(
        batchCode = "PB-WRONG-VAR",
        productVariantId = otherVariantId,
        recipeVersionId = v2Result.versionId,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 2,
      )
      fail("Expected cross-variant recipe to be rejected")
    } catch (_: IllegalArgumentException) {
      // Expected
    }

    // Archiving recipe blocks new READY_STOCK batches but preserves existing batch
    recipeRepo.archiveRecipe(recipeId)
    try {
      productionRepo.createBatch(
        batchCode = "PB-ARCHIVED-REC",
        productVariantId = variantId,
        recipeVersionId = v2Result.versionId,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 2,
      )
      fail("Expected READY_STOCK to reject archived recipe")
    } catch (_: IllegalArgumentException) {
      // Expected
    }
    assertNotNull(db.productionDao().getBatchById(batchId))
  }

  @Test
  fun t2_twoStageStockValidationAtomicRollbackActualOverridesAndIdempotency() = runBlocking {
    val productId = productRepo.createProduct("Kek Batik Milo")
    val variantId = productRepo.createVariant(productId, "Regular 500g", sellingPriceSen = 2_600L)
    val butterId =
      inventoryRepo.createRawMaterial("Butter", MeasurementUnit.G, 100_000L, 2_000L, 1_000_000L)
    val miloId =
      inventoryRepo.createRawMaterial("Milo", MeasurementUnit.G, 100_000L, 1_600L, 1_000_000L)

    // Stock ONLY butter (1 kg), leaving Milo at 0g
    inventoryRepo.recordStockIn(butterId, "1000", MeasurementUnit.G, totalCostSen = 2_000L)

    val recipeId =
      recipeRepo.createRecipeWithInitialVersion(
        productVariantId = variantId,
        name = "Milo Crunch",
        description = null,
        yieldUnits = 2,
        yieldWeightGrams = null,
        instructions = null,
        items =
          listOf(
            RecipeIngredientDraft(butterId, 250_000L, MeasurementUnit.G),
            RecipeIngredientDraft(miloId, 200_000L, MeasurementUnit.G),
          ),
      )
    val versionId = db.recipeDao().getCurrentVersionWithItems(recipeId)!!.version.id

    // Stage A: Draft creation succeeds despite Milo shortage and deducts ZERO stock
    val txRef = "BATCH_IDEMP_001"
    val batchId =
      productionRepo.createBatch(
        batchCode = "PB-STAGE-001",
        productVariantId = variantId,
        recipeVersionId = versionId,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 4, // needs 500g butter, 400g milo
        transactionRef = txRef,
      )
    // Duplicate submission with same transactionRef returns existing batchId idempotently
    assertEquals(
      batchId,
      productionRepo.createBatch(
        batchCode = "PB-STAGE-001",
        productVariantId = variantId,
        recipeVersionId = versionId,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 4,
        transactionRef = txRef,
      ),
    )
    assertEquals(1_000_000L, inventoryRepo.getRawMaterialOnHandBase(butterId))
    assertEquals(0L, inventoryRepo.getRawMaterialOnHandBase(miloId))
    assertEquals(0, db.inventoryDao().getFinishedGoodsPhysicalUnits(variantId))

    // Start production -> IN_PROGRESS (still zero stock deductions)
    productionRepo.startBatch(batchId)
    val startedBatch = db.productionDao().getBatchById(batchId)!!
    assertEquals(ProductionBatchStatus.IN_PROGRESS, startedBatch.status)
    assertNotNull(startedBatch.startedAt)

    // Stage B: Attempt completion while Milo is short -> MUST fail & roll back ALL movements (including butter!)
    try {
      productionRepo.completeBatch(batchId = batchId, actualUnitsProduced = 4)
      fail("Expected Stage B completion to reject insufficient Milo stock")
    } catch (_: InsufficientStockException) {
      // Expected
    }
    assertEquals(ProductionBatchStatus.IN_PROGRESS, db.productionDao().getBatchById(batchId)!!.status)
    assertEquals(1_000_000L, inventoryRepo.getRawMaterialOnHandBase(butterId)) // Rolled back!
    assertEquals(0L, inventoryRepo.getRawMaterialOnHandBase(miloId))
    assertEquals(0, db.inventoryDao().getFinishedGoodsPhysicalUnits(variantId))
    assertTrue(productionRepo.observeBatchRawStockMovements(batchId).first().isEmpty())

    // Restock Milo (500g) and complete with modified actual usage (600g butter, 350g milo, 5 actual units)
    inventoryRepo.recordStockIn(miloId, "500", MeasurementUnit.G, totalCostSen = 800L)
    productionRepo.completeBatch(
      batchId = batchId,
      actualUnitsProduced = 5,
      actualUsageOverridesBase = mapOf(butterId to 600_000L, miloId to 350_000L),
    )

    val completed = db.productionDao().getBatchById(batchId)!!
    assertEquals(ProductionBatchStatus.COMPLETED, completed.status)
    assertEquals(5, completed.actualUnitsProduced)
    assertNotNull(completed.completedAt)
    // Butter: 1000g - 600g = 400g; Milo: 500g - 350g = 150g; Finished: +5 units
    assertEquals(400_000L, inventoryRepo.getRawMaterialOnHandBase(butterId))
    assertEquals(150_000L, inventoryRepo.getRawMaterialOnHandBase(miloId))
    assertEquals(5, db.inventoryDao().getFinishedGoodsPhysicalUnits(variantId))

    // Duplicate completion is rejected idempotently
    try {
      productionRepo.completeBatch(batchId = batchId, actualUnitsProduced = 5)
      fail("Expected duplicate completion to be rejected")
    } catch (_: IllegalArgumentException) {
      // Expected
    }
    assertEquals(5, db.inventoryDao().getFinishedGoodsPhysicalUnits(variantId))
  }

  @Test
  fun t3_totalLossCancellationRecordsLinkedRawWastageWithZeroFinishedOutputAndRollback() = runBlocking {
    val productId = productRepo.createProduct("Kek Batik Indulgence")
    val variantId = productRepo.createVariant(productId, "Whole 1kg", sellingPriceSen = 6_000L)
    val butterId =
      inventoryRepo.createRawMaterial("Butter", MeasurementUnit.G, 100_000L, 3_000L, 1_000_000L)
    val cocoaId =
      inventoryRepo.createRawMaterial("Cocoa", MeasurementUnit.G, 50_000L, 4_000L, 1_000_000L)
    inventoryRepo.recordStockIn(butterId, "500", MeasurementUnit.G, totalCostSen = 1_500L)
    inventoryRepo.recordStockIn(cocoaId, "200", MeasurementUnit.G, totalCostSen = 800L)

    val recipeId =
      recipeRepo.createRecipeWithInitialVersion(
        productVariantId = variantId,
        name = "Indulgence Ganache",
        description = null,
        yieldUnits = 2,
        yieldWeightGrams = null,
        instructions = null,
        items =
          listOf(
            RecipeIngredientDraft(butterId, 250_000L, MeasurementUnit.G),
            RecipeIngredientDraft(cocoaId, 100_000L, MeasurementUnit.G),
          ),
      )
    val versionId = db.recipeDao().getCurrentVersionWithItems(recipeId)!!.version.id

    val batchId =
      productionRepo.createBatch(
        batchCode = "PB-LOSS-001",
        productVariantId = variantId,
        recipeVersionId = versionId,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 2,
      )
    productionRepo.startBatch(batchId)

    // 1. Completing with 0 sellable units MUST be rejected
    try {
      productionRepo.completeBatch(batchId = batchId, actualUnitsProduced = 0)
      fail("Expected actualUnitsProduced = 0 to be rejected on COMPLETED")
    } catch (_: IllegalArgumentException) {
      // Expected
    }

    // 2. Total-loss cancellation exceeding live stock MUST fail atomically without deducting butter
    try {
      productionRepo.cancelBatchWithTotalLoss(
        batchId = batchId,
        materialLossQuantitiesBase = mapOf(butterId to 250_000L, cocoaId to 900_000L),
        reason = "Burnt",
      )
      fail("Expected insufficient cocoa stock to reject total-loss cancellation atomically")
    } catch (_: InsufficientStockException) {
      // Expected
    }
    assertEquals(ProductionBatchStatus.IN_PROGRESS, db.productionDao().getBatchById(batchId)!!.status)
    assertEquals(500_000L, inventoryRepo.getRawMaterialOnHandBase(butterId))
    assertEquals(200_000L, inventoryRepo.getRawMaterialOnHandBase(cocoaId))
    assertTrue(productionRepo.observeBatchWastageRecords(batchId).first().isEmpty())

    // 3. Valid total-loss cancellation deducts WASTAGE_OUT, writes 0 PROD_OUT / 0 PROD_IN, marks CANCELLED
    productionRepo.cancelBatchWithTotalLoss(
      batchId = batchId,
      materialLossQuantitiesBase = mapOf(butterId to 250_000L, cocoaId to 100_000L),
      reason = "Burnt — Oven thermostat spike",
    )

    val cancelled = db.productionDao().getBatchById(batchId)!!
    assertEquals(ProductionBatchStatus.CANCELLED, cancelled.status)
    assertEquals(0, cancelled.actualUnitsProduced)
    assertNull(cancelled.completedAt)
    assertNotNull(cancelled.startedAt)
    assertTrue(cancelled.notes!!.contains("[Total Loss] Burnt — Oven thermostat spike"))

    // Stock deducted via WASTAGE_OUT only; zero PRODUCTION_OUT and zero PRODUCTION_IN
    assertEquals(250_000L, inventoryRepo.getRawMaterialOnHandBase(butterId))
    assertEquals(100_000L, inventoryRepo.getRawMaterialOnHandBase(cocoaId))
    assertEquals(0, db.inventoryDao().getFinishedGoodsPhysicalUnits(variantId))
    assertTrue(productionRepo.observeBatchFinishedGoodsMovements(batchId).first().isEmpty())

    val rawMovements = productionRepo.observeBatchRawStockMovements(batchId).first()
    assertEquals(2, rawMovements.size)
    assertTrue(rawMovements.all { it.movementType == RawMovementType.WASTAGE_OUT })

    val wastages = productionRepo.observeBatchWastageRecords(batchId).first()
    assertEquals(2, wastages.size)
    assertTrue(wastages.all { it.targetType == WastageTargetType.RAW_MATERIAL && it.productionBatchId == batchId })

    // ProductionMaterialUsageEntity actuals zeroed so nothing is double counted
    val usages = db.productionDao().getMaterialUsagesForBatch(batchId)
    assertTrue(usages.all { it.actualQuantityUsedBase == 0L && it.totalCostSen == 0L })

    // 4. Duplicate total-loss call is rejected (already CANCELLED)
    try {
      productionRepo.cancelBatchWithTotalLoss(
        batchId = batchId,
        materialLossQuantitiesBase = mapOf(butterId to 50_000L),
        reason = "Duplicate",
      )
      fail("Expected duplicate total-loss cancellation on CANCELLED batch to fail")
    } catch (_: IllegalArgumentException) {
      // Expected
    }
  }

  @Test
  fun t4_historicalArchivedMadeToOrderAndRecipeLessManualMaterialInputs() = runBlocking {
    val productId = productRepo.createProduct("Kek Batik Heritage")
    val variantId = productRepo.createVariant(productId, "Tin 600g", sellingPriceSen = 3_800L)
    val unrelatedVariantId = productRepo.createVariant(productId, "Slice", sellingPriceSen = 900L)

    val butterId =
      inventoryRepo.createRawMaterial("Butter", MeasurementUnit.G, 100_000L, 2_000L, 1_000_000L)
    val biscuitId =
      inventoryRepo.createRawMaterial("Biscuits", MeasurementUnit.PACK, 1L, 500L, 1L)
    val unrelatedMatId =
      inventoryRepo.createRawMaterial("Sprinkles", MeasurementUnit.G, 50_000L, 1_000L, 100_000L)
    val archivedMatId =
      inventoryRepo.createRawMaterial("Old Cocoa", MeasurementUnit.G, 50_000L, 1_000L, 500_000L)
    inventoryRepo.archiveRawMaterial(archivedMatId)

    inventoryRepo.recordStockIn(butterId, "1000", MeasurementUnit.G, totalCostSen = 2_000L)
    inventoryRepo.recordStockIn(biscuitId, "5", MeasurementUnit.PACK, totalCostSen = 2_500L)
    inventoryRepo.recordStockIn(unrelatedMatId, "500", MeasurementUnit.G, totalCostSen = 5_000L)

    // Create a valid recipe and an open order BEFORE archiving
    val recipeId =
      recipeRepo.createRecipeWithInitialVersion(
        productVariantId = variantId,
        name = "Heritage v1",
        description = null,
        yieldUnits = 2,
        yieldWeightGrams = null,
        instructions = null,
        items = listOf(RecipeIngredientDraft(butterId, 200_000L, MeasurementUnit.G)),
      )
    val archivedRecipeVersionId = db.recipeDao().getCurrentVersionWithItems(recipeId)!!.version.id

    val orderId =
      orderRepo.createOrder(
        orderNumber = "ORD-HIST-001",
        customerId = null,
        customerName = "Nadia",
        customerPhone = "+60123456789",
        deliveryDate = null,
        lines = listOf(OrderLineDraft(productVariantId = variantId, quantity = 3)),
      )

    // Archive product (auto-archives variant) AND archive recipe
    productRepo.archiveProduct(productId)
    recipeRepo.archiveRecipe(recipeId)

    // 1. READY_STOCK strictly blocked for archived product/variant/recipe
    try {
      productionRepo.createBatch(
        batchCode = "RS-BLOCK",
        productVariantId = variantId,
        recipeVersionId = archivedRecipeVersionId,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 2,
      )
      fail("Expected READY_STOCK to reject archived product/variant/recipe")
    } catch (_: IllegalArgumentException) {
      // Expected
    }

    // 2. MADE_TO_ORDER with unrelated variant blocked
    try {
      productionRepo.createBatch(
        batchCode = "MTO-WRONG-VAR",
        productVariantId = unrelatedVariantId,
        recipeVersionId = null,
        productionMethod = ProductionMethod.MADE_TO_ORDER,
        orderId = orderId,
        plannedUnits = 1,
      )
      fail("Expected MADE_TO_ORDER to reject variant not in linked order")
    } catch (_: IllegalArgumentException) {
      // Expected
    }

    // 3. MADE_TO_ORDER referencing archived variant + archived historical recipe succeeds read-only
    val archivedRecipeBatchId =
      productionRepo.createBatch(
        batchCode = "MTO-ARCH-REC",
        productVariantId = variantId,
        recipeVersionId = archivedRecipeVersionId,
        productionMethod = ProductionMethod.MADE_TO_ORDER,
        orderId = orderId,
        plannedUnits = 2,
      )
    productionRepo.completeBatch(archivedRecipeBatchId, actualUnitsProduced = 2)
    assertEquals(ProductionBatchStatus.COMPLETED, db.productionDao().getBatchById(archivedRecipeBatchId)!!.status)
    assertEquals(800_000L, inventoryRepo.getRawMaterialOnHandBase(butterId))

    // 4. Recipe-less MADE_TO_ORDER rejects duplicate or archived manual materials
    try {
      productionRepo.createBatch(
        batchCode = "MTO-DUP-MAT",
        productVariantId = variantId,
        recipeVersionId = null,
        productionMethod = ProductionMethod.MADE_TO_ORDER,
        orderId = orderId,
        plannedUnits = 2,
        manualMaterialInputs =
          listOf(
            ManualMaterialInputDraft(butterId, 100_000L, MeasurementUnit.G),
            ManualMaterialInputDraft(butterId, 50_000L, MeasurementUnit.G),
          ),
      )
      fail("Expected duplicate manual materials to be rejected")
    } catch (_: ProductionValidationException) {
      // Expected
    }

    try {
      productionRepo.createBatch(
        batchCode = "MTO-ARCH-MAT",
        productVariantId = variantId,
        recipeVersionId = null,
        productionMethod = ProductionMethod.MADE_TO_ORDER,
        orderId = orderId,
        plannedUnits = 2,
        manualMaterialInputs = listOf(ManualMaterialInputDraft(archivedMatId, 100_000L, MeasurementUnit.G)),
      )
      fail("Expected archived raw material in manual inputs to be rejected")
    } catch (_: IllegalArgumentException) {
      // Expected
    }

    // 5. Recipe-less MADE_TO_ORDER with NO material inputs cannot be completed
    val emptyManualBatchId =
      productionRepo.createBatch(
        batchCode = "MTO-EMPTY-MAT",
        productVariantId = variantId,
        recipeVersionId = null,
        productionMethod = ProductionMethod.MADE_TO_ORDER,
        orderId = orderId,
        plannedUnits = 2,
        manualMaterialInputs = emptyList(),
      )
    try {
      productionRepo.completeBatch(emptyManualBatchId, actualUnitsProduced = 2)
      fail("Expected completion without material inputs to be rejected")
    } catch (_: ProductionValidationException) {
      // Expected
    }

    // 6. Recipe-less MADE_TO_ORDER with valid Manual Material Inputs -> actual != planned, rollback on shortage, wastage on manual material
    val manualBatchId =
      productionRepo.createBatch(
        batchCode = "MTO-MANUAL-001",
        productVariantId = variantId,
        recipeVersionId = null,
        productionMethod = ProductionMethod.MADE_TO_ORDER,
        orderId = orderId,
        plannedUnits = 2,
        manualMaterialInputs =
          listOf(
            ManualMaterialInputDraft(butterId, 200_000L, MeasurementUnit.G),
            ManualMaterialInputDraft(biscuitId, 2L, MeasurementUnit.PACK),
          ),
      )
    assertEquals(2, db.productionDao().getMaterialUsagesForBatch(manualBatchId).size)
    productionRepo.startBatch(manualBatchId)

    // Insufficient stock on 2nd material rolls back everything atomically
    try {
      productionRepo.completeBatch(
        batchId = manualBatchId,
        actualUnitsProduced = 2,
        actualUsageOverridesBase = mapOf(butterId to 250_000L, biscuitId to 99L),
      )
      fail("Expected insufficient biscuits to roll back manual batch completion")
    } catch (_: InsufficientStockException) {
      // Expected
    }
    assertEquals(800_000L, inventoryRepo.getRawMaterialOnHandBase(butterId)) // Unchanged!
    assertEquals(5L, inventoryRepo.getRawMaterialOnHandBase(biscuitId))

    // Complete with actuals different from planned (250g butter vs 200g planned, 3 packs biscuits vs 2 planned)
    productionRepo.completeBatch(
      batchId = manualBatchId,
      actualUnitsProduced = 2,
      actualUsageOverridesBase = mapOf(butterId to 250_000L, biscuitId to 3L),
    )
    assertEquals(550_000L, inventoryRepo.getRawMaterialOnHandBase(butterId))
    assertEquals(2L, inventoryRepo.getRawMaterialOnHandBase(biscuitId))
    assertEquals(4, db.inventoryDao().getFinishedGoodsPhysicalUnits(variantId))

    // Manual material is eligible for batch-linked raw wastage; unrelated material is strictly rejected!
    val manualWastageId =
      productionRepo.recordProductionRawMaterialWastage(
        batchId = manualBatchId,
        rawMaterialId = butterId,
        inputQuantityText = "50",
        inputUnit = MeasurementUnit.G,
        estimatedLossSen = 100L,
        reason = "Spilled",
        transactionRef = "WASTAGE_MANUAL_OK",
      )
    assertTrue(manualWastageId > 0L)
    assertEquals(500_000L, inventoryRepo.getRawMaterialOnHandBase(butterId))

    try {
      productionRepo.recordProductionRawMaterialWastage(
        batchId = manualBatchId,
        rawMaterialId = unrelatedMatId,
        inputQuantityText = "20",
        inputUnit = MeasurementUnit.G,
        estimatedLossSen = 200L,
        reason = "Wrong material",
      )
      fail("Expected unrelated raw material wastage to be rejected")
    } catch (_: IllegalArgumentException) {
      // Expected
    }
  }

  @Test
  fun t5_twoCategoryWastageStatusEligibilityUnreservedFinishedStockAndIdempotency() = runBlocking {
    val productId = productRepo.createProduct("Kek Batik Premium")
    val variantId = productRepo.createVariant(productId, "Box 500g", sellingPriceSen = 3_500L)
    val butterId =
      inventoryRepo.createRawMaterial("Butter", MeasurementUnit.G, 100_000L, 2_000L, 1_000_000L)
    inventoryRepo.recordStockIn(butterId, "1000", MeasurementUnit.G, totalCostSen = 2_000L)

    val recipeId =
      recipeRepo.createRecipeWithInitialVersion(
        productVariantId = variantId,
        name = "Premium v1",
        description = null,
        yieldUnits = 5,
        yieldWeightGrams = null,
        instructions = null,
        items = listOf(RecipeIngredientDraft(butterId, 200_000L, MeasurementUnit.G)),
      )
    val versionId = db.recipeDao().getCurrentVersionWithItems(recipeId)!!.version.id

    val batchId =
      productionRepo.createBatch(
        batchCode = "PB-WASTE-001",
        productVariantId = variantId,
        recipeVersionId = versionId,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 5,
      )

    // 1. In PLANNED status: BOTH raw and finished wastage blocked
    try {
      productionRepo.recordProductionRawMaterialWastage(
        batchId, butterId, "50", MeasurementUnit.G, 100L, "Premature"
      )
      fail("Expected raw wastage to be blocked in PLANNED status")
    } catch (_: IllegalArgumentException) {
      // Expected
    }
    try {
      productionRepo.recordProductionFinishedGoodsWastage(batchId, 1, 500L, "Premature FG")
      fail("Expected finished wastage to be blocked in PLANNED status")
    } catch (_: IllegalArgumentException) {
      // Expected
    }

    // 2. In IN_PROGRESS: raw wastage allowed, finished wastage STILL blocked
    productionRepo.startBatch(batchId)
    val rawTxRef = "WASTAGE_RAW_IDEMP_1"
    val w1 =
      productionRepo.recordProductionRawMaterialWastage(
        batchId = batchId,
        rawMaterialId = butterId,
        inputQuantityText = "100",
        inputUnit = MeasurementUnit.G,
        estimatedLossSen = 200L,
        reason = "Contamination",
        transactionRef = rawTxRef,
      )
    // Duplicate transactionRef returns same ID without double deducting!
    assertEquals(
      w1,
      productionRepo.recordProductionRawMaterialWastage(
        batchId = batchId,
        rawMaterialId = butterId,
        inputQuantityText = "100",
        inputUnit = MeasurementUnit.G,
        estimatedLossSen = 200L,
        reason = "Contamination",
        transactionRef = rawTxRef,
      ),
    )
    assertEquals(900_000L, inventoryRepo.getRawMaterialOnHandBase(butterId))

    try {
      productionRepo.recordProductionFinishedGoodsWastage(batchId, 1, 500L, "Not completed yet")
      fail("Expected finished wastage to be blocked in IN_PROGRESS status")
    } catch (_: IllegalArgumentException) {
      // Expected
    }

    // 3. Complete batch (+5 units), then reserve 3 units for an open order -> only 2 unreserved available!
    productionRepo.completeBatch(batchId, actualUnitsProduced = 5)
    val orderId =
      orderRepo.createOrder(
        orderNumber = "ORD-RES-001",
        customerId = null,
        customerName = "Amir",
        customerPhone = "+60129998888",
        deliveryDate = null,
        lines = listOf(OrderLineDraft(productVariantId = variantId, quantity = 3)),
      )
    val itemId = db.orderDao().getItemsForOrder(orderId).single().id
    assertEquals(3, orderRepo.reserveAvailableForItem(itemId))

    // Attempting finished wastage of 3 units (> 2 unreserved available) MUST fail atomically!
    try {
      productionRepo.recordProductionFinishedGoodsWastage(
        batchId = batchId,
        quantityUnits = 3,
        estimatedLossSen = 1_200L,
        reason = "Damaged",
      )
      fail("Expected finished goods wastage exceeding unreserved available stock to fail")
    } catch (e: InsufficientFinishedStockException) {
      assertEquals(2, e.availableUnits)
      assertEquals(5, e.physicalUnits)
      assertEquals(3, e.reservedUnits)
    }

    // Recording 2 units finished wastage succeeds & is idempotent on duplicate transactionRef
    val fgTxRef = "WASTAGE_FG_IDEMP_1"
    val fgWastageId =
      productionRepo.recordProductionFinishedGoodsWastage(
        batchId = batchId,
        quantityUnits = 2,
        estimatedLossSen = 800L,
        reason = "Damaged — Crushed corners",
        transactionRef = fgTxRef,
      )
    assertEquals(
      fgWastageId,
      productionRepo.recordProductionFinishedGoodsWastage(
        batchId = batchId,
        quantityUnits = 2,
        estimatedLossSen = 800L,
        reason = "Damaged — Crushed corners",
        transactionRef = fgTxRef,
      ),
    )

    assertEquals(3, db.inventoryDao().getFinishedGoodsPhysicalUnits(variantId))
    assertEquals(3, db.inventoryDao().getVariantReservedUnits(variantId))
    val fgMoves = productionRepo.observeBatchFinishedGoodsMovements(batchId).first()
    assertEquals(2, fgMoves.size)
    assertTrue(fgMoves.any { it.movementType == FinishedMovementType.PRODUCTION_IN && it.quantityDelta == 5 })
    assertTrue(fgMoves.any { it.movementType == FinishedMovementType.WASTAGE_OUT && it.quantityDelta == -2 })
  }

  @Test
  fun t6_roomV4SchemaPartialIndexesAndAll33TriggersStrictlyPreserved() {
    val sqliteDb = db.openHelper.readableDatabase
    assertEquals(4, com.example.data.local.DatabaseMigrations.CURRENT_VERSION)
    assertEquals(4, sqliteDb.version)

    val tables = mutableListOf<String>()
    sqliteDb.query(
      "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT IN ('android_metadata', 'room_master_table')"
    ).use { c -> while (c.moveToNext()) tables += c.getString(0) }
    assertEquals(18, tables.size)

    val triggers = mutableListOf<String>()
    sqliteDb.query("SELECT name FROM sqlite_master WHERE type='trigger'").use { c ->
      while (c.moveToNext()) triggers += c.getString(0)
    }
    assertEquals(33, triggers.size)

    val partialIndexes = mutableListOf<String>()
    sqliteDb.query(
      "SELECT name FROM sqlite_master WHERE type='index' AND sql LIKE '%WHERE%'"
    ).use { c -> while (c.moveToNext()) partialIndexes += c.getString(0) }
    assertEquals(6, partialIndexes.size)
  }

  @Test
  fun t7_readyStockRequiresRecipeVersionInRepositoryWhilePreservingManualMto() = runBlocking {
    val productId = productRepo.createProduct("Kek Batik Classic")
    val variantId = productRepo.createVariant(productId, "Medium 500g", sellingPriceSen = 2_800L)
    val butterId =
      inventoryRepo.createRawMaterial("Pure Butter", MeasurementUnit.G, 100_000L, 2_000L, 1_000_000L)
    inventoryRepo.recordStockIn(butterId, "1000", MeasurementUnit.G, totalCostSen = 2_000L)

    // 1. READY_STOCK with recipeVersionId = null MUST be rejected in ProductionRepository.createBatch()
    try {
      productionRepo.createBatch(
        batchCode = "RS-NO-RECIPE",
        productVariantId = variantId,
        recipeVersionId = null,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 2,
      )
      fail("Expected READY_STOCK batch creation with null recipeVersionId to be rejected")
    } catch (e: ProductionValidationException) {
      assertEquals(
        com.example.domain.validation.ProductionValidationField.RECIPE,
        e.field,
      )
      assertTrue(e.message.contains("recipe", ignoreCase = true))
    }
    assertNull(db.productionDao().getBatchByCode("RS-NO-RECIPE"))

    // 2. Recipe-less MADE_TO_ORDER with Manual Material Inputs remains fully preserved
    val orderId =
      orderRepo.createOrder(
        orderNumber = "ORD-MTO-COMPAT-1",
        customerId = null,
        customerName = "Aina",
        customerPhone = "+60123339999",
        deliveryDate = null,
        lines = listOf(OrderLineDraft(productVariantId = variantId, quantity = 2)),
      )
    val mtoBatchId =
      productionRepo.createBatch(
        batchCode = "MTO-MANUAL-OK",
        productVariantId = variantId,
        recipeVersionId = null,
        productionMethod = ProductionMethod.MADE_TO_ORDER,
        orderId = orderId,
        plannedUnits = 2,
        manualMaterialInputs =
          listOf(ManualMaterialInputDraft(butterId, 200_000L, MeasurementUnit.G)),
      )
    assertTrue(mtoBatchId > 0L)
    assertNull(db.productionDao().getBatchById(mtoBatchId)!!.recipeVersionId)
    assertEquals(1, db.productionDao().getMaterialUsagesForBatch(mtoBatchId).size)
  }

  @Test
  fun t8_archivedRecipeIngredientsRejectedForBothProductionMethodsWithoutMutatingHistory() = runBlocking {
    val productId = productRepo.createProduct("Kek Batik Belgian")
    val variantId = productRepo.createVariant(productId, "Whole 1kg", sellingPriceSen = 5_800L)
    val butterId =
      inventoryRepo.createRawMaterial("Pure Butter", MeasurementUnit.G, 100_000L, 2_500L, 1_000_000L)
    val cocoaId =
      inventoryRepo.createRawMaterial("Belgian Cocoa", MeasurementUnit.G, 50_000L, 4_000L, 1_000_000L)

    val recipeId =
      recipeRepo.createRecipeWithInitialVersion(
        productVariantId = variantId,
        name = "Belgian Ganache",
        description = null,
        yieldUnits = 2,
        yieldWeightGrams = null,
        instructions = null,
        items =
          listOf(
            RecipeIngredientDraft(butterId, 250_000L, MeasurementUnit.G),
            RecipeIngredientDraft(cocoaId, 120_000L, MeasurementUnit.G),
          ),
      )
    val versionId = db.recipeDao().getCurrentVersionWithItems(recipeId)!!.version.id
    val orderId =
      orderRepo.createOrder(
        orderNumber = "ORD-BELGIAN-1",
        customerId = null,
        customerName = "Hafiz",
        customerPhone = "+60198887777",
        deliveryDate = null,
        lines = listOf(OrderLineDraft(productVariantId = variantId, quantity = 2)),
      )

    // 1. Active recipe ingredients succeed for BOTH READY_STOCK and MADE_TO_ORDER
    val activeRsBatchId =
      productionRepo.createBatch(
        batchCode = "RS-ACTIVE-ING",
        productVariantId = variantId,
        recipeVersionId = versionId,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 2,
      )
    val activeMtoBatchId =
      productionRepo.createBatch(
        batchCode = "MTO-ACTIVE-ING",
        productVariantId = variantId,
        recipeVersionId = versionId,
        productionMethod = ProductionMethod.MADE_TO_ORDER,
        orderId = orderId,
        plannedUnits = 2,
      )
    assertTrue(activeRsBatchId > 0L)
    assertTrue(activeMtoBatchId > 0L)

    // 2. Archive one referenced recipe raw material ("Belgian Cocoa")
    inventoryRepo.archiveRawMaterial(cocoaId)

    // READY_STOCK MUST reject batch creation and name the archived material + restoration guidance
    try {
      productionRepo.createBatch(
        batchCode = "RS-ARCHIVED-ING",
        productVariantId = variantId,
        recipeVersionId = versionId,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 2,
      )
      fail("Expected READY_STOCK to reject recipe containing archived raw material")
    } catch (e: ProductionValidationException) {
      assertEquals(com.example.domain.validation.ProductionValidationField.RECIPE, e.field)
      assertTrue(e.message.contains("Belgian Cocoa"))
      assertTrue(e.message.contains("Restore", ignoreCase = true))
    }
    assertNull(db.productionDao().getBatchByCode("RS-ARCHIVED-ING"))

    // MADE_TO_ORDER MUST ALSO reject batch creation with archived recipe ingredient
    try {
      productionRepo.createBatch(
        batchCode = "MTO-ARCHIVED-ING",
        productVariantId = variantId,
        recipeVersionId = versionId,
        productionMethod = ProductionMethod.MADE_TO_ORDER,
        orderId = orderId,
        plannedUnits = 2,
      )
      fail("Expected MADE_TO_ORDER to reject recipe containing archived raw material")
    } catch (e: ProductionValidationException) {
      assertEquals(com.example.domain.validation.ProductionValidationField.RECIPE, e.field)
      assertTrue(e.message.contains("Belgian Cocoa"))
      assertTrue(e.message.contains("Restore", ignoreCase = true))
    }
    assertNull(db.productionDao().getBatchByCode("MTO-ARCHIVED-ING"))

    // Historical recipe version and recipe items MUST remain completely unmodified
    val preservedVersion = db.recipeDao().getRecipeVersionWithItems(versionId)!!
    assertEquals(2, preservedVersion.items.size)
    assertTrue(preservedVersion.items.any { it.rawMaterialId == cocoaId && it.quantityRequiredBase == 120_000L })
    assertTrue(preservedVersion.items.any { it.rawMaterialId == butterId && it.quantityRequiredBase == 250_000L })

    // 3. Restoring the archived raw material allows both READY_STOCK and MADE_TO_ORDER again
    inventoryRepo.restoreRawMaterial(cocoaId)
    val restoredRsBatchId =
      productionRepo.createBatch(
        batchCode = "RS-RESTORED-ING",
        productVariantId = variantId,
        recipeVersionId = versionId,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 2,
      )
    val restoredMtoBatchId =
      productionRepo.createBatch(
        batchCode = "MTO-RESTORED-ING",
        productVariantId = variantId,
        recipeVersionId = versionId,
        productionMethod = ProductionMethod.MADE_TO_ORDER,
        orderId = orderId,
        plannedUnits = 2,
      )
    assertTrue(restoredRsBatchId > 0L)
    assertTrue(restoredMtoBatchId > 0L)
  }
}
