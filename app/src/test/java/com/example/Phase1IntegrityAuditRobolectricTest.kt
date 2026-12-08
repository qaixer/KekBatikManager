package com.example

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DatabaseConstraintsCallback
import com.example.data.local.DatabaseMigrations
import com.example.data.local.KekBatikDatabase
import com.example.data.local.entity.FinishedGoodsMovementEntity
import com.example.data.local.entity.ProductionBatchEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.entity.StockReservationEntity
import com.example.data.local.entity.WastageRecordEntity
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OrderLineDraft
import com.example.data.repository.OrderRepository
import com.example.data.repository.ProductRepository
import com.example.data.repository.ProductionRepository
import com.example.data.repository.RecipeIngredientDraft
import com.example.data.repository.RecipeRepository
import com.example.di.AppContainer
import com.example.domain.model.FinishedMovementType
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.OrderStatus
import com.example.domain.model.ProductionBatchStatus
import com.example.domain.model.ProductionMethod
import com.example.domain.model.RawMovementType
import com.example.domain.model.ReservationStatus
import com.example.domain.model.SourceReferenceType
import com.example.domain.model.WastageTargetType
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.InventoryViewModel
import com.example.ui.viewmodel.OrdersViewModel
import com.example.ui.viewmodel.ProductionViewModel
import com.example.ui.viewmodel.ProductsViewModel
import com.example.ui.viewmodel.ReportsViewModel
import com.example.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase1IntegrityAuditRobolectricTest {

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
    db = KekBatikDatabase.buildInMemoryDatabase(context, allowMainThreadQueries = true)
    productRepo = ProductRepository(db.productDao())
    inventoryRepo =
      InventoryRepository(
        database = db,
        inventoryDao = db.inventoryDao(),
        productDao = db.productDao(),
        productionDao = db.productionDao(),
      )
    recipeRepo = RecipeRepository(db, db.recipeDao(), db.inventoryDao())
    orderRepo =
      OrderRepository(
        database = db,
        orderDao = db.orderDao(),
        productDao = db.productDao(),
        inventoryDao = db.inventoryDao(),
        productionDao = db.productionDao(),
      )
    productionRepo =
      ProductionRepository(
        database = db,
        productionDao = db.productionDao(),
        productDao = db.productDao(),
        recipeDao = db.recipeDao(),
        inventoryDao = db.inventoryDao(),
        orderDao = db.orderDao(),
      )
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun p0_rawMaterialMovementDirectionEnforcedInRepositoryAndSqliteTriggers() = runBlocking {
    val cocoaId =
      inventoryRepo.createRawMaterial(
        name = "Cocoa Powder",
        displayUnit = MeasurementUnit.G,
        reorderThresholdBase = 100_000L,
        referenceCostSen = 1_500L,
        referenceQtyBase = 500_000L,
      )

    // Valid repository directions
    inventoryRepo.recordRawMaterialMovement(
      rawMaterialId = cocoaId,
      movementType = RawMovementType.PURCHASE_IN,
      inputQuantityText = "500",
      inputUnit = MeasurementUnit.G,
      isOutbound = false,
      totalCostSen = 1_500L,
      sourceType = SourceReferenceType.SUPPLIER_PURCHASE,
    )
    inventoryRepo.recordRawMaterialMovement(
      rawMaterialId = cocoaId,
      movementType = RawMovementType.PRODUCTION_OUT,
      inputQuantityText = "100",
      inputUnit = MeasurementUnit.G,
      isOutbound = true,
      sourceType = SourceReferenceType.PRODUCTION_BATCH,
    )
    inventoryRepo.recordRawMaterialMovement(
      rawMaterialId = cocoaId,
      movementType = RawMovementType.WASTAGE_OUT,
      inputQuantityText = "20",
      inputUnit = MeasurementUnit.G,
      isOutbound = true,
      sourceType = SourceReferenceType.WASTAGE_RECORD,
    )
    inventoryRepo.recordRawMaterialMovement(
      rawMaterialId = cocoaId,
      movementType = RawMovementType.SUPPLIER_RETURN_OUT,
      inputQuantityText = "30",
      inputUnit = MeasurementUnit.G,
      isOutbound = true,
      sourceType = SourceReferenceType.SUPPLIER_PURCHASE,
    )
    inventoryRepo.recordRawMaterialMovement(
      rawMaterialId = cocoaId,
      movementType = RawMovementType.ADJUSTMENT,
      inputQuantityText = "15",
      inputUnit = MeasurementUnit.G,
      isOutbound = false,
      sourceType = SourceReferenceType.MANUAL_ADJUSTMENT,
    )
    inventoryRepo.recordRawMaterialMovement(
      rawMaterialId = cocoaId,
      movementType = RawMovementType.ADJUSTMENT,
      inputQuantityText = "5",
      inputUnit = MeasurementUnit.G,
      isOutbound = true,
      sourceType = SourceReferenceType.MANUAL_ADJUSTMENT,
    )
    // 500 - 100 - 20 - 30 + 15 - 5 = 360g = 360_000 mg
    assertEquals(360_000L, db.inventoryDao().getRawMaterialOnHandBase(cocoaId))

    // Invalid repository directions must fail with IllegalArgumentException
    val invalidRepoCases =
      listOf(
        RawMovementType.PURCHASE_IN to true,
        RawMovementType.PRODUCTION_OUT to false,
        RawMovementType.WASTAGE_OUT to false,
        RawMovementType.SUPPLIER_RETURN_OUT to false,
      )
    invalidRepoCases.forEach { (type, outbound) ->
      try {
        inventoryRepo.recordRawMaterialMovement(
          rawMaterialId = cocoaId,
          movementType = type,
          inputQuantityText = "10",
          inputUnit = MeasurementUnit.G,
          isOutbound = outbound,
          sourceType = SourceReferenceType.MANUAL_ADJUSTMENT,
        )
        fail("Expected repository to reject $type with isOutbound=$outbound")
      } catch (_: IllegalArgumentException) {
        // Expected
      }
    }

    // Invalid direct DAO inserts must fail SQLite BEFORE INSERT trigger
    val invalidSqlCases =
      listOf(
        RawMovementType.PURCHASE_IN to -10_000L,
        RawMovementType.PRODUCTION_OUT to 10_000L,
        RawMovementType.WASTAGE_OUT to 10_000L,
        RawMovementType.SUPPLIER_RETURN_OUT to 10_000L,
        RawMovementType.ADJUSTMENT to 0L,
      )
    invalidSqlCases.forEachIndexed { idx, (type, delta) ->
      try {
        db.inventoryDao()
          .insertStockMovement(
            StockMovementEntity(
              rawMaterialId = cocoaId,
              transactionRef = "BAD_RAW_$idx",
              movementType = type,
              quantityDeltaBase = delta,
              inputQuantityDisplay = "10 g",
              inputUnit = MeasurementUnit.G,
              totalCostSen = 0L,
              sourceType = SourceReferenceType.MANUAL_ADJUSTMENT,
              createdAt = 100L + idx,
            )
          )
        fail("Expected SQLite trigger to reject $type with delta=$delta")
      } catch (_: SQLiteConstraintException) {
        // Expected
      }
    }

    // Invalid direct SQL UPDATE flipping PURCHASE_IN delta negative must fail BEFORE UPDATE trigger
    try {
      db.openHelper.writableDatabase.execSQL(
        "UPDATE stock_movements SET quantity_delta_base = -5000 WHERE movement_type = 'PURCHASE_IN'"
      )
      fail("Expected SQLite BEFORE UPDATE trigger to reject negative PURCHASE_IN delta")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }

    // Invalid direct SQL UPDATE flipping SUPPLIER_RETURN_OUT delta positive must fail BEFORE UPDATE trigger
    try {
      db.openHelper.writableDatabase.execSQL(
        "UPDATE stock_movements SET quantity_delta_base = 5000 WHERE movement_type = 'SUPPLIER_RETURN_OUT'"
      )
      fail("Expected SQLite BEFORE UPDATE trigger to reject positive SUPPLIER_RETURN_OUT delta")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }
  }

  @Test
  fun p0_finishedGoodsMovementDirectionAndCustomerReturnEnforced() = runBlocking {
    val productId = productRepo.createProduct("Kek Batik Classic")
    val variantId = productRepo.createVariant(productId, "Medium", sellingPriceSen = 2_500L)

    // Valid repository directions
    inventoryRepo.recordFinishedGoodsAdjustment(
      productVariantId = variantId,
      movementType = FinishedMovementType.PRODUCTION_IN,
      quantityDelta = 10,
      sourceType = SourceReferenceType.INITIAL_OPENING,
    )
    inventoryRepo.recordFinishedGoodsAdjustment(
      productVariantId = variantId,
      movementType = FinishedMovementType.CUSTOMER_RETURN_IN,
      quantityDelta = 2,
      sourceType = SourceReferenceType.MANUAL_ADJUSTMENT,
      notes = "Unopened box returned by customer",
    )
    inventoryRepo.recordFinishedGoodsAdjustment(
      productVariantId = variantId,
      movementType = FinishedMovementType.ORDER_OUT,
      quantityDelta = -3,
      sourceType = SourceReferenceType.MANUAL_ADJUSTMENT,
    )
    inventoryRepo.recordFinishedGoodsAdjustment(
      productVariantId = variantId,
      movementType = FinishedMovementType.WASTAGE_OUT,
      quantityDelta = -1,
      sourceType = SourceReferenceType.WASTAGE_RECORD,
    )
    inventoryRepo.recordFinishedGoodsAdjustment(
      productVariantId = variantId,
      movementType = FinishedMovementType.ADJUSTMENT,
      quantityDelta = 4,
      sourceType = SourceReferenceType.MANUAL_ADJUSTMENT,
    )
    inventoryRepo.recordFinishedGoodsAdjustment(
      productVariantId = variantId,
      movementType = FinishedMovementType.ADJUSTMENT,
      quantityDelta = -2,
      sourceType = SourceReferenceType.MANUAL_ADJUSTMENT,
    )
    // 10 + 2 - 3 - 1 + 4 - 2 = 10 units
    assertEquals(10, db.inventoryDao().getFinishedGoodsPhysicalUnits(variantId))

    // Invalid repository directions must fail with IllegalArgumentException
    val invalidRepoCases =
      listOf(
        FinishedMovementType.PRODUCTION_IN to -2,
        FinishedMovementType.CUSTOMER_RETURN_IN to -2,
        FinishedMovementType.ORDER_OUT to 2,
        FinishedMovementType.WASTAGE_OUT to 2,
        FinishedMovementType.ADJUSTMENT to 0,
      )
    invalidRepoCases.forEach { (type, delta) ->
      try {
        inventoryRepo.recordFinishedGoodsAdjustment(
          productVariantId = variantId,
          movementType = type,
          quantityDelta = delta,
          sourceType = SourceReferenceType.MANUAL_ADJUSTMENT,
        )
        fail("Expected repository to reject $type with delta=$delta")
      } catch (_: IllegalArgumentException) {
        // Expected
      }
    }

    // Invalid direct DAO inserts must fail SQLite BEFORE INSERT trigger
    val invalidSqlCases =
      listOf(
        FinishedMovementType.PRODUCTION_IN to -1,
        FinishedMovementType.CUSTOMER_RETURN_IN to -1,
        FinishedMovementType.CUSTOMER_RETURN_IN to 0,
        FinishedMovementType.ORDER_OUT to 1,
        FinishedMovementType.WASTAGE_OUT to 1,
        FinishedMovementType.ADJUSTMENT to 0,
      )
    invalidSqlCases.forEachIndexed { idx, (type, delta) ->
      try {
        db.inventoryDao()
          .insertFinishedGoodsMovement(
            FinishedGoodsMovementEntity(
              productVariantId = variantId,
              transactionRef = "BAD_FG_$idx",
              movementType = type,
              quantityDelta = delta,
              sourceType = SourceReferenceType.MANUAL_ADJUSTMENT,
              createdAt = 200L + idx,
            )
          )
        fail("Expected SQLite trigger to reject $type with delta=$delta")
      } catch (_: SQLiteConstraintException) {
        // Expected
      }
    }

    // Invalid direct SQL UPDATE flipping CUSTOMER_RETURN_IN delta negative must fail BEFORE UPDATE trigger
    try {
      db.openHelper.writableDatabase.execSQL(
        "UPDATE finished_goods_movements SET quantity_delta = -2 WHERE movement_type = 'CUSTOMER_RETURN_IN'"
      )
      fail("Expected SQLite BEFORE UPDATE trigger to reject negative CUSTOMER_RETURN_IN delta")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }
  }

  @Test
  fun p0_productionRecipeOwnershipEnforcedInRepositoryAndSqliteTriggers() = runBlocking {
    val butterId =
      inventoryRepo.createRawMaterial(
        name = "Butter",
        displayUnit = MeasurementUnit.G,
        reorderThresholdBase = 100_000L,
        referenceCostSen = 1_500L,
        referenceQtyBase = 500_000L,
      )
    val productId = productRepo.createProduct("Kek Batik Signature")
    val smallVariantId = productRepo.createVariant(productId, "Small", sellingPriceSen = 1_500L)
    val largeVariantId = productRepo.createVariant(productId, "Large", sellingPriceSen = 3_000L)

    val smallRecipeId =
      recipeRepo.createRecipeWithInitialVersion(
        productVariantId = smallVariantId,
        name = "Small Recipe",
        description = null,
        yieldUnits = 2,
        yieldWeightGrams = null,
        instructions = null,
        items = listOf(RecipeIngredientDraft(butterId, 200_000L, MeasurementUnit.G)),
      )
    val smallVersionId = db.recipeDao().getCurrentVersionWithItems(smallRecipeId)!!.version.id

    // Repository: creating Large batch with Small's recipe version must fail
    try {
      productionRepo.createBatch(
        batchCode = "MISMATCH-REPO",
        productVariantId = largeVariantId,
        recipeVersionId = smallVersionId,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 2,
      )
      fail("Expected ProductionRepository.createBatch to reject recipe from another variant")
    } catch (_: IllegalArgumentException) {
      // Expected
    }

    // SQLite BEFORE INSERT trigger: inserting Large batch with Small's recipe version must fail
    try {
      db.productionDao()
        .insertBatch(
          ProductionBatchEntity(
            batchCode = "MISMATCH-SQL-INS",
            transactionRef = "TX-MISMATCH-INS",
            productVariantId = largeVariantId,
            recipeVersionId = smallVersionId,
            orderId = null,
            productionMethod = ProductionMethod.READY_STOCK,
            productNameSnapshot = "Kek Batik Signature",
            variantNameSnapshot = "Large",
            plannedUnits = 2,
            status = ProductionBatchStatus.PLANNED,
            createdAt = 1L,
            updatedAt = 1L,
          )
        )
      fail("Expected SQLite INSERT trigger to reject recipe from another variant")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }

    // Valid batch for Small variant succeeds
    val validBatchId =
      productionRepo.createBatch(
        batchCode = "VALID-SMALL",
        productVariantId = smallVariantId,
        recipeVersionId = smallVersionId,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 2,
      )

    // SQLite BEFORE UPDATE trigger: changing batch product_variant_id to Large while pointing to Small recipe must fail
    try {
      db.openHelper.writableDatabase.execSQL(
        "UPDATE production_batches SET product_variant_id = $largeVariantId WHERE id = $validBatchId"
      )
      fail("Expected SQLite UPDATE trigger to reject mismatched variant/recipe ownership")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }

    // SQLite BEFORE UPDATE trigger on recipes: reassigning recipe to Large while Small batch references it must fail
    try {
      db.openHelper.writableDatabase.execSQL(
        "UPDATE recipes SET product_variant_id = $largeVariantId WHERE id = $smallRecipeId"
      )
      fail("Expected SQLite recipes UPDATE trigger to protect referenced recipe variant ownership")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }
  }

  @Test
  fun p0_wastageTargetExclusivityAndBatchConsistencyEnforced() = runBlocking {
    val butterId =
      inventoryRepo.createRawMaterial(
        name = "Butter",
        displayUnit = MeasurementUnit.G,
        reorderThresholdBase = 50_000L,
        referenceCostSen = 1_500L,
        referenceQtyBase = 500_000L,
      )
    val miloId =
      inventoryRepo.createRawMaterial(
        name = "Milo",
        displayUnit = MeasurementUnit.G,
        reorderThresholdBase = 50_000L,
        referenceCostSen = 2_000L,
        referenceQtyBase = 1_000_000L,
      )

    val productId = productRepo.createProduct("Kek Batik Classic")
    val smallId = productRepo.createVariant(productId, "Small", 1_500L)
    val largeId = productRepo.createVariant(productId, "Large", 3_000L)

    val smallRecipeId =
      recipeRepo.createRecipeWithInitialVersion(
        productVariantId = smallId,
        name = "Small Butter Only",
        description = null,
        yieldUnits = 2,
        yieldWeightGrams = null,
        instructions = null,
        items = listOf(RecipeIngredientDraft(butterId, 200_000L, MeasurementUnit.G)),
      )
    val smallVersionId = db.recipeDao().getCurrentVersionWithItems(smallRecipeId)!!.version.id
    val smallBatchId =
      productionRepo.createBatch(
        batchCode = "WASTAGE-BATCH-1",
        productVariantId = smallId,
        recipeVersionId = smallVersionId,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 2,
      )

    // Valid raw material wastage linked to batch that uses butter
    inventoryRepo.recordRawMaterialWastage(
      rawMaterialId = butterId,
      inputQuantityText = "25",
      inputUnit = MeasurementUnit.G,
      estimatedLossSen = 75L,
      reason = "Melted butter spilled",
      productionBatchId = smallBatchId,
    )

    // Valid finished goods wastage linked to batch producing smallId
    inventoryRepo.recordFinishedGoodsWastage(
      productVariantId = smallId,
      quantityUnits = 1,
      estimatedLossSen = 800L,
      reason = "Crumbled edge",
      productionBatchId = smallBatchId,
    )

    // Invalid repository: raw material wastage linked to batch that does NOT use milo
    try {
      inventoryRepo.recordRawMaterialWastage(
        rawMaterialId = miloId,
        inputQuantityText = "20",
        inputUnit = MeasurementUnit.G,
        estimatedLossSen = 40L,
        reason = "Wrong batch link",
        productionBatchId = smallBatchId,
      )
      fail("Expected repository to reject raw material wastage linked to unrelated batch")
    } catch (_: IllegalArgumentException) {
      // Expected
    }

    // Invalid repository: finished good wastage for largeId linked to smallId batch
    try {
      inventoryRepo.recordFinishedGoodsWastage(
        productVariantId = largeId,
        quantityUnits = 1,
        estimatedLossSen = 1_200L,
        reason = "Wrong variant batch",
        productionBatchId = smallBatchId,
      )
      fail("Expected repository to reject finished good wastage linked to batch of another variant")
    } catch (_: IllegalArgumentException) {
      // Expected
    }

    // Invalid direct SQLite inserts: target exclusivity and batch consistency triggers
    val invalidWastageRows =
      listOf(
        // RAW_MATERIAL missing rawMaterialId
        WastageRecordEntity(
          transactionRef = "W_BAD_1",
          targetType = WastageTargetType.RAW_MATERIAL,
          rawMaterialId = null,
          productVariantId = null,
          productionBatchId = null,
          quantityBaseOrUnits = 100L,
          unitLabel = "g",
          estimatedLossSen = 10L,
          reason = "Missing raw id",
          sourceType = SourceReferenceType.WASTAGE_RECORD,
          recordedAt = 1L,
        ),
        // RAW_MATERIAL with productVariantId set
        WastageRecordEntity(
          transactionRef = "W_BAD_2",
          targetType = WastageTargetType.RAW_MATERIAL,
          rawMaterialId = butterId,
          productVariantId = smallId,
          productionBatchId = null,
          quantityBaseOrUnits = 100L,
          unitLabel = "g",
          estimatedLossSen = 10L,
          reason = "Both targets set",
          sourceType = SourceReferenceType.WASTAGE_RECORD,
          recordedAt = 2L,
        ),
        // FINISHED_GOOD missing productVariantId
        WastageRecordEntity(
          transactionRef = "W_BAD_3",
          targetType = WastageTargetType.FINISHED_GOOD,
          rawMaterialId = null,
          productVariantId = null,
          productionBatchId = null,
          quantityBaseOrUnits = 1L,
          unitLabel = "units",
          estimatedLossSen = 10L,
          reason = "Missing variant id",
          sourceType = SourceReferenceType.WASTAGE_RECORD,
          recordedAt = 3L,
        ),
        // FINISHED_GOOD with rawMaterialId set
        WastageRecordEntity(
          transactionRef = "W_BAD_4",
          targetType = WastageTargetType.FINISHED_GOOD,
          rawMaterialId = butterId,
          productVariantId = smallId,
          productionBatchId = null,
          quantityBaseOrUnits = 1L,
          unitLabel = "units",
          estimatedLossSen = 10L,
          reason = "Both targets set",
          sourceType = SourceReferenceType.WASTAGE_RECORD,
          recordedAt = 4L,
        ),
        // FINISHED_GOOD with mismatched productionBatchId variant
        WastageRecordEntity(
          transactionRef = "W_BAD_5",
          targetType = WastageTargetType.FINISHED_GOOD,
          rawMaterialId = null,
          productVariantId = largeId,
          productionBatchId = smallBatchId,
          quantityBaseOrUnits = 1L,
          unitLabel = "units",
          estimatedLossSen = 10L,
          reason = "Mismatched batch variant",
          sourceType = SourceReferenceType.WASTAGE_RECORD,
          recordedAt = 5L,
        ),
        // RAW_MATERIAL with batch whose usages do not include miloId
        WastageRecordEntity(
          transactionRef = "W_BAD_6",
          targetType = WastageTargetType.RAW_MATERIAL,
          rawMaterialId = miloId,
          productVariantId = null,
          productionBatchId = smallBatchId,
          quantityBaseOrUnits = 1000L,
          unitLabel = "g",
          estimatedLossSen = 10L,
          reason = "Material not in batch",
          sourceType = SourceReferenceType.WASTAGE_RECORD,
          recordedAt = 6L,
        ),
      )

    invalidWastageRows.forEach { badRow ->
      try {
        db.inventoryDao().insertWastageRecord(badRow)
        fail("Expected SQLite trigger to reject invalid wastage row ${badRow.transactionRef}")
      } catch (_: SQLiteConstraintException) {
        // Expected
      }
    }
  }

  @Test
  fun p1_reservationBoundsVariantMatchQuantityReductionCancellationAndDuplicateFulfillment() =
    runBlocking {
      val productId = productRepo.createProduct("Kek Batik Indulgence")
      val smallId = productRepo.createVariant(productId, "Small", 2_000L)
      val largeId = productRepo.createVariant(productId, "Large", 4_000L)

      // Stock 10 units of Small
      inventoryRepo.recordFinishedGoodsAdjustment(
        productVariantId = smallId,
        movementType = FinishedMovementType.PRODUCTION_IN,
        quantityDelta = 10,
        sourceType = SourceReferenceType.INITIAL_OPENING,
      )

      val order1Id =
        orderRepo.createOrder(
          orderNumber = "ORD-RES-1",
          customerId = null,
          customerName = "Nadia",
          customerPhone = null,
          deliveryDate = null,
          lines = listOf(OrderLineDraft(productVariantId = smallId, quantity = 3)),
        )
      val item1Id = db.orderDao().getItemsForOrder(order1Id).first().id

      // Direct DAO insert with mismatched variant must fail SQLite trigger
      try {
        db.orderDao()
          .insertReservation(
            StockReservationEntity(
              reservationRef = "RES:MISMATCH_VAR",
              orderItemId = item1Id,
              productVariantId = largeId,
              reservedUnits = 1,
              status = ReservationStatus.ACTIVE,
              sourceType = SourceReferenceType.ORDER_ITEM,
              sourceId = item1Id,
              reservedAt = 1L,
              updatedAt = 1L,
            )
          )
        fail("Expected SQLite trigger to reject reservation with mismatched productVariantId")
      } catch (_: SQLiteConstraintException) {
        // Expected
      }

      // Direct DAO insert exceeding OrderItem.quantity (4 > 3) must fail SQLite trigger
      try {
        db.orderDao()
          .insertReservation(
            StockReservationEntity(
              reservationRef = "RES:EXCEEDS_QTY",
              orderItemId = item1Id,
              productVariantId = smallId,
              reservedUnits = 4,
              status = ReservationStatus.ACTIVE,
              sourceType = SourceReferenceType.ORDER_ITEM,
              sourceId = item1Id,
              reservedAt = 1L,
              updatedAt = 1L,
            )
          )
        fail("Expected SQLite trigger to reject reservedUnits > OrderItem.quantity")
      } catch (_: SQLiteConstraintException) {
        // Expected
      }

      // Reserve full 3 units, then test quantity reduction from 3 -> 2
      assertEquals(3, orderRepo.reserveAvailableForItem(item1Id))
      assertEquals(3, db.inventoryDao().getVariantReservedUnits(smallId))

      // Direct SQL attempt to drop order_items.quantity below ACTIVE reservation without clamping must fail
      try {
        db.openHelper.writableDatabase.execSQL(
          "UPDATE order_items SET quantity = 1 WHERE id = $item1Id"
        )
        fail("Expected SQLite trigger to reject order_items.quantity < active reserved_units")
      } catch (_: SQLiteConstraintException) {
        // Expected
      }

      // Repository updateOrderItemQuantity clamps ACTIVE reservation cleanly from 3 -> 2
      orderRepo.updateOrderItemQuantity(orderItemId = item1Id, newQuantity = 2)
      assertEquals(2, db.orderDao().getOrderItemById(item1Id)!!.quantity)
      assertEquals(2, db.inventoryDao().getVariantReservedUnits(smallId))

      // Fulfill order1 -> physical drops 10 -> 8, reserved drops 2 -> 0
      orderRepo.fulfillOrder(order1Id)
      assertEquals(8, db.inventoryDao().getFinishedGoodsPhysicalUnits(smallId))
      assertEquals(0, db.inventoryDao().getVariantReservedUnits(smallId))

      // Duplicate fulfillment via repository must fail
      try {
        orderRepo.fulfillOrder(order1Id)
        fail("Expected duplicate fulfillOrder to fail")
      } catch (_: IllegalArgumentException) {
        // Expected
      }

      // Duplicate fulfillment via raw DAO with DIFFERENT transactionRef must ALSO fail DB index/trigger
      try {
        db.inventoryDao()
          .insertFinishedGoodsMovement(
            FinishedGoodsMovementEntity(
              productVariantId = smallId,
              transactionRef = "ORDER_OUT:BYPASS_DUP_REF",
              movementType = FinishedMovementType.ORDER_OUT,
              quantityDelta = -2,
              sourceType = SourceReferenceType.ORDER_ITEM,
              sourceId = item1Id,
              orderId = order1Id,
              createdAt = 999L,
            )
          )
        fail("Expected DB index/trigger to block second ORDER_OUT deduction for fulfilled item")
      } catch (_: SQLiteConstraintException) {
        // Expected
      }
      assertEquals(8, db.inventoryDao().getFinishedGoodsPhysicalUnits(smallId))

      // Order cancellation releases ACTIVE reservations and cancels PLANNED MADE_TO_ORDER batch
      val order2Id =
        orderRepo.createOrder(
          orderNumber = "ORD-CANCEL-2",
          customerId = null,
          customerName = "Farah",
          customerPhone = null,
          deliveryDate = null,
          lines = listOf(OrderLineDraft(productVariantId = smallId, quantity = 3)),
        )
      val item2Id = db.orderDao().getItemsForOrder(order2Id).first().id
      assertEquals(3, orderRepo.reserveAvailableForItem(item2Id))
      val mtoBatchId =
        productionRepo.createBatch(
          batchCode = "MTO-CANCEL-1",
          productVariantId = smallId,
          recipeVersionId = null,
          productionMethod = ProductionMethod.MADE_TO_ORDER,
          orderId = order2Id,
          plannedUnits = 3,
        )

      orderRepo.cancelOrder(order2Id)
      assertEquals(OrderStatus.CANCELLED, db.orderDao().getOrderById(order2Id)!!.status)
      assertEquals(0, db.inventoryDao().getVariantReservedUnits(smallId))
      assertEquals(
        ProductionBatchStatus.CANCELLED,
        db.productionDao().getBatchById(mtoBatchId)!!.status,
      )

      // Attempting to reserve stock on a cancelled order must fail
      try {
        orderRepo.reserveAvailableForItem(item2Id)
        fail("Expected reserveAvailableForItem on cancelled order to fail")
      } catch (_: IllegalArgumentException) {
        // Expected
      }
    }

  @Test
  fun p1_databaseMaintenanceInspectsRequiredIndexesAndTriggersAndReappliesOnMigration() {
    val sqliteDb = db.openHelper.writableDatabase

    fun queryObjectNames(type: String): Set<String> {
      val names = mutableSetOf<String>()
      sqliteDb.query("SELECT name FROM sqlite_master WHERE type = ?", arrayOf(type)).use { cursor ->
        while (cursor.moveToNext()) {
          names.add(cursor.getString(0))
        }
      }
      return names
    }

    val initialIndexes = queryObjectNames("index")
    val initialTriggers = queryObjectNames("trigger")

    DatabaseConstraintsCallback.REQUIRED_PARTIAL_INDEX_NAMES.forEach { expectedIndex ->
      assertTrue("Missing required partial index: $expectedIndex", expectedIndex in initialIndexes)
    }
    DatabaseConstraintsCallback.REQUIRED_TRIGGER_NAMES.forEach { expectedTrigger ->
      assertTrue("Missing required validation trigger: $expectedTrigger", expectedTrigger in initialTriggers)
    }

    // Simulate a migration that drops an index and a trigger, then verifies DatabaseMigrations.migration restores them
    val simulatedMigration =
      DatabaseMigrations.migration(startVersion = 1, endVersion = 2) { migrationDb ->
        migrationDb.execSQL("DROP INDEX IF EXISTS idx_unique_order_item_fulfillment_out")
        migrationDb.execSQL("DROP TRIGGER IF EXISTS trg_wastage_records_validate_ins")
      }
    simulatedMigration.migrate(sqliteDb)

    val restoredIndexes = queryObjectNames("index")
    val restoredTriggers = queryObjectNames("trigger")
    DatabaseConstraintsCallback.REQUIRED_PARTIAL_INDEX_NAMES.forEach { expectedIndex ->
      assertTrue("Index not reapplied by migration: $expectedIndex", expectedIndex in restoredIndexes)
    }
    DatabaseConstraintsCallback.REQUIRED_TRIGGER_NAMES.forEach { expectedTrigger ->
      assertTrue("Trigger not reapplied by migration: $expectedTrigger", expectedTrigger in restoredTriggers)
    }

    val foreignKeysEnabled =
      sqliteDb.query("PRAGMA foreign_keys").use { cursor ->
        cursor.moveToFirst() && cursor.getInt(0) == 1
      }
    assertTrue("PRAGMA foreign_keys must remain ON after migration", foreignKeysEnabled)
  }

  @Test
  fun p1_architectureInventoryVerifies18Entities8Daos9Repositories7ViewModelsAndConstraints() {
    val expectedTables =
      setOf(
        "customers",
        "suppliers",
        "products",
        "product_variants",
        "product_images",
        "orders",
        "order_items",
        "payments",
        "stock_reservations",
        "raw_materials",
        "stock_movements",
        "finished_goods_movements",
        "wastage_records",
        "recipes",
        "recipe_versions",
        "recipe_items",
        "production_batches",
        "production_material_usage",
      )
    assertEquals(18, expectedTables.size)

    val sqliteDb = db.openHelper.writableDatabase
    val actualTables = mutableSetOf<String>()
    sqliteDb
      .query(
        "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name NOT IN ('android_metadata', 'room_master_table')"
      )
      .use { cursor ->
        while (cursor.moveToNext()) {
          actualTables.add(cursor.getString(0))
        }
      }
    assertEquals("Expected exact 18 Room entity tables", expectedTables, actualTables)

    // Verify all 9 DAOs exist on KekBatikDatabase
    val daos =
      listOf(
        db.customerDao(),
        db.supplierDao(),
        db.productDao(),
        db.orderDao(),
        db.inventoryDao(),
        db.recipeDao(),
        db.productionDao(),
        db.dashboardDao(),
        db.maintenanceDao(),
      )
    assertEquals(9, daos.size)
    daos.forEach { assertNotNull(it) }

    // Verify all 10 Repositories and 7 ViewModels instantiate cleanly via AppContainer
    val container = AppContainer(context)
    try {
      val repositories =
        listOf(
          container.dashboardRepository,
          container.customerRepository,
          container.supplierRepository,
          container.productRepository,
          container.productImageRepository,
          container.orderRepository,
          container.inventoryRepository,
          container.recipeRepository,
          container.productionRepository,
          container.backupRepository,
        )
      assertEquals(10, repositories.size)
      repositories.forEach { assertNotNull(it) }

      val viewModels =
        listOf(
          container.viewModelFactory.create(DashboardViewModel::class.java),
          container.viewModelFactory.create(OrdersViewModel::class.java),
          container.viewModelFactory.create(ProductsViewModel::class.java),
          container.viewModelFactory.create(InventoryViewModel::class.java),
          container.viewModelFactory.create(ProductionViewModel::class.java),
          container.viewModelFactory.create(ReportsViewModel::class.java),
          container.viewModelFactory.create(SettingsViewModel::class.java),
        )
      assertEquals(7, viewModels.size)
      viewModels.forEach { assertNotNull(it) }

      // Verify exact count of required partial unique indexes (6) and validation triggers (33)
      assertEquals(6, DatabaseConstraintsCallback.REQUIRED_PARTIAL_INDEX_NAMES.size)
      assertEquals(33, DatabaseConstraintsCallback.REQUIRED_TRIGGER_NAMES.size)
    } finally {
      container.closeDatabase()
    }
  }
}
