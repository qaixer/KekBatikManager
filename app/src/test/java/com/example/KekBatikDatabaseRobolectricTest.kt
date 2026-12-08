package com.example

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.KekBatikDatabase
import com.example.data.local.entity.ProductImageEntity
import com.example.data.local.entity.ProductionBatchEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RecipeVersionEntity
import com.example.data.local.entity.StockReservationEntity
import com.example.data.repository.CustomerRepository
import com.example.data.repository.DashboardRepository
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OrderLineDraft
import com.example.data.repository.OrderRepository
import com.example.data.repository.ProductImageRepository
import com.example.data.repository.ProductRepository
import com.example.data.repository.ProductionRepository
import com.example.data.repository.RecipeIngredientDraft
import com.example.data.repository.RecipeRepository
import com.example.data.storage.LocalBackupManager
import com.example.data.storage.LocalImageStorageManager
import com.example.data.storage.StoredProductImage
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.PaymentEntryType
import com.example.domain.model.PaymentMethod
import com.example.domain.model.ProductionBatchStatus
import com.example.domain.model.ProductionMethod
import com.example.domain.model.RawMovementType
import com.example.domain.model.ReservationStatus
import com.example.domain.model.SourceReferenceType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KekBatikDatabaseRobolectricTest {

  private lateinit var context: Context
  private lateinit var db: KekBatikDatabase
  private lateinit var customerRepo: CustomerRepository
  private lateinit var productRepo: ProductRepository
  private lateinit var imageStorage: LocalImageStorageManager
  private lateinit var productImageRepo: ProductImageRepository
  private lateinit var inventoryRepo: InventoryRepository
  private lateinit var recipeRepo: RecipeRepository
  private lateinit var orderRepo: OrderRepository
  private lateinit var productionRepo: ProductionRepository
  private lateinit var dashboardRepo: DashboardRepository
  private lateinit var backupManager: LocalBackupManager

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    db = KekBatikDatabase.buildInMemoryDatabase(context, allowMainThreadQueries = true)
    customerRepo = CustomerRepository(db.customerDao())
    productRepo = ProductRepository(db.productDao())
    imageStorage = LocalImageStorageManager(context)
    productImageRepo = ProductImageRepository(db, db.productDao(), imageStorage)
    inventoryRepo = InventoryRepository(db, db.inventoryDao())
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
    dashboardRepo = DashboardRepository(db.dashboardDao())
    backupManager =
      LocalBackupManager(
        context = context,
        databaseProvider = { db },
        closeDatabase = { db.close() },
        imageStorageManager = imageStorage,
      )
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun foreignKeysRestrictDeletesAndIntegrityCheckPasses() = runBlocking {
    val customerId = customerRepo.createCustomer(name = "Aisyah", phone = "0123456789")
    val productId = productRepo.createProduct(name = "Kek Batik Classic")
    val variantId = productRepo.createVariant(productId, "Medium 500g", sellingPriceSen = 2800L, weightGrams = 500)
    orderRepo.createOrder(
      orderNumber = "ORD-001",
      customerId = customerId,
      customerName = "Aisyah",
      customerPhone = "0123456789",
      deliveryDate = null,
      lines = listOf(OrderLineDraft(productVariantId = variantId, quantity = 2)),
    )

    try {
      db.openHelper.writableDatabase.execSQL("DELETE FROM customers WHERE id = $customerId")
      fail("Expected RESTRICT foreign key failure deleting customer with orders")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }

    try {
      db.openHelper.writableDatabase.execSQL("DELETE FROM product_variants WHERE id = $variantId")
      fail("Expected RESTRICT foreign key failure deleting ordered variant")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }

    assertTrue(backupManager.verifyDatabaseIntegrity())
  }

  @Test
  fun productImageTriggersAndPrimaryIndicesEnforceIntegrity() = runBlocking {
    val p1 = productRepo.createProduct("Classic")
    val p2 = productRepo.createProduct("Indulgence")
    val v2 = productRepo.createVariant(p2, "Large", sellingPriceSen = 4500L)

    // Mismatched variant belonging to p2 attached to p1 must fail trigger
    try {
      db.productDao()
        .insertImage(
          ProductImageEntity(
            productId = p1,
            productVariantId = v2,
            relativePath = "product_images/full/a.jpg",
            thumbnailRelativePath = "product_images/thumbs/a.jpg",
            isPrimary = true,
            sortOrder = 0,
            fileSizeBytes = 1024L,
            checksumSha256 = "abc",
            createdAt = 1L,
          )
        )
      fail("Expected trigger rejection for variant belonging to another product")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }

    val img1 =
      productImageRepo.persistStoredImage(
        productId = p1,
        variantId = null,
        stored = StoredProductImage("product_images/full/1.jpg", "product_images/thumbs/1.jpg", 100L, "sha1"),
        makePrimary = true,
      )
    val img2 =
      productImageRepo.persistStoredImage(
        productId = p1,
        variantId = null,
        stored = StoredProductImage("product_images/full/2.jpg", "product_images/thumbs/2.jpg", 120L, "sha2"),
        makePrimary = false,
      )

    // Raw duplicate primary insert must fail partial unique index
    try {
      db.productDao()
        .insertImage(
          ProductImageEntity(
            productId = p1,
            productVariantId = null,
            relativePath = "product_images/full/3.jpg",
            thumbnailRelativePath = "product_images/thumbs/3.jpg",
            isPrimary = true,
            sortOrder = 2,
            fileSizeBytes = 100L,
            checksumSha256 = "sha3",
            createdAt = 2L,
          )
        )
      fail("Expected partial unique index failure for duplicate primary product image")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }

    // Repository atomic switch updates primary cleanly
    productImageRepo.setPrimaryImage(img2)
    val resolved = productImageRepo.resolveDisplayImage(p1, null)
    assertEquals(img2, resolved?.id)
    assertFalse(db.productDao().getImageById(img1)?.isPrimary == true)
  }

  @Test
  fun productionCompletionAndOrderFulfillmentReconcileLedgersAndBlockDuplicates() = runBlocking {
    val butterId =
      inventoryRepo.createRawMaterial(
        name = "Pure Butter",
        displayUnit = MeasurementUnit.G,
        reorderThresholdBase = 250_000L, // 250g
        referenceCostSen = 1_800L, // RM18.00
        referenceQtyBase = 1_000_000L, // per 1kg
      )
    // Stock in 2 kg (2,000,000 mg)
    inventoryRepo.recordRawMaterialMovement(
      rawMaterialId = butterId,
      movementType = RawMovementType.PURCHASE_IN,
      inputQuantityText = "2",
      inputUnit = MeasurementUnit.KG,
      isOutbound = false,
      totalCostSen = 3_600L,
      sourceType = SourceReferenceType.SUPPLIER_PURCHASE,
    )

    val productId = productRepo.createProduct("Kek Batik Moist")
    val variantId = productRepo.createVariant(productId, "Small", sellingPriceSen = 1500L)
    val recipeId =
      recipeRepo.createRecipeWithInitialVersion(
        productVariantId = variantId,
        name = "Moist Small v1",
        description = null,
        yieldUnits = 2,
        yieldWeightGrams = null,
        instructions = null,
        items = listOf(RecipeIngredientDraft(butterId, 500_000L, MeasurementUnit.G)),
      )
    val versionId = db.recipeDao().getCurrentVersionWithItems(recipeId)!!.version.id

    // MADE_TO_ORDER without orderId must be rejected
    try {
      db.productionDao()
        .insertBatch(
          ProductionBatchEntity(
            batchCode = "BAD-1",
            transactionRef = "TX-BAD-1",
            productVariantId = variantId,
            recipeVersionId = versionId,
            orderId = null,
            productionMethod = ProductionMethod.MADE_TO_ORDER,
            productNameSnapshot = "Kek Batik Moist",
            variantNameSnapshot = "Small",
            plannedUnits = 2,
            status = ProductionBatchStatus.PLANNED,
            createdAt = 1L,
            updatedAt = 1L,
          )
        )
      fail("Expected MADE_TO_ORDER without orderId to fail")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }

    // Complete READY_STOCK batch producing 4 units (uses 1kg = 1,000,000 mg butter -> RM18.00 = 1800 sen)
    val batchId =
      productionRepo.createBatch(
        batchCode = "BATCH-001",
        productVariantId = variantId,
        recipeVersionId = versionId,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 4,
      )
    productionRepo.completeBatch(batchId, actualUnitsProduced = 4)

    // Duplicate completion must fail without double-deducting or double-crediting
    try {
      productionRepo.completeBatch(batchId, actualUnitsProduced = 4)
      fail("Expected second batch completion to fail")
    } catch (_: IllegalArgumentException) {
      // Expected status guard
    }

    assertEquals(1_000_000L, db.inventoryDao().getRawMaterialOnHandBase(butterId))
    assertEquals(4, db.inventoryDao().getFinishedGoodsPhysicalUnits(variantId))
    assertEquals(1_800L, db.productionDao().getBatchById(batchId)!!.totalProductionCostSen)

    // Create order, reserve 2, release, re-reserve 2, pay partially, fulfill, and verify snapshot
    val orderId =
      orderRepo.createOrder(
        orderNumber = "ORD-100",
        customerId = null,
        customerName = "Hana",
        customerPhone = null,
        deliveryDate = System.currentTimeMillis() + 86_400_000L,
        lines = listOf(OrderLineDraft(productVariantId = variantId, quantity = 2)),
      )
    val orderItemId = db.orderDao().getItemsForOrder(orderId).first().id

    assertEquals(2, orderRepo.reserveAvailableForItem(orderItemId))
    assertEquals(2, db.inventoryDao().getVariantReservedUnits(variantId))
    assertEquals(4, db.inventoryDao().getFinishedGoodsPhysicalUnits(variantId))

    // Duplicate active reservation directly via DAO must fail partial unique index
    try {
      db.orderDao()
        .insertReservation(
          StockReservationEntity(
            reservationRef = "RES:DUP",
            orderItemId = orderItemId,
            productVariantId = variantId,
            reservedUnits = 1,
            status = ReservationStatus.ACTIVE,
            sourceType = SourceReferenceType.ORDER_ITEM,
            sourceId = orderItemId,
            reservedAt = 10L,
            updatedAt = 10L,
          )
        )
      fail("Expected partial unique index failure for duplicate ACTIVE reservation")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }

    // Release and re-reserve cleanly
    assertTrue(orderRepo.releaseReservationForItem(orderItemId))
    assertEquals(0, db.inventoryDao().getVariantReservedUnits(variantId))
    assertEquals(2, orderRepo.reserveAvailableForItem(orderItemId))

    // Partial payment RM10.00 (1000 sen) on RM30.00 (3000 sen) order -> RM20.00 outstanding
    orderRepo.recordPaymentEntry(
      orderId = orderId,
      entryType = PaymentEntryType.PAYMENT,
      amountSen = 1_000L,
      paymentMethod = PaymentMethod.QR_PAY,
    )

    // Over-refund must be rejected
    try {
      orderRepo.recordPaymentEntry(
        orderId = orderId,
        entryType = PaymentEntryType.REFUND,
        amountSen = 1_500L,
        paymentMethod = PaymentMethod.CASH,
      )
      fail("Expected over-refund to fail")
    } catch (_: IllegalArgumentException) {
      // Expected
    }

    // Fulfill order atomically: reservation -> FULFILLED, physical stock 4 -> 2
    orderRepo.fulfillOrder(orderId)
    assertEquals(0, db.inventoryDao().getVariantReservedUnits(variantId))
    assertEquals(2, db.inventoryDao().getFinishedGoodsPhysicalUnits(variantId))

    // Mutate catalogue variant price & name; historical OrderItem snapshot must stay untouched
    val updatedVariant = db.productDao().getVariantById(variantId)!!.copy(variantName = "Mini Renamed", sellingPriceSen = 9999L)
    db.productDao().updateVariant(updatedVariant)
    val historicalItem = db.orderDao().getOrderItemById(orderItemId)!!
    assertEquals("Small", historicalItem.variantNameSnapshot)
    assertEquals(1500L, historicalItem.unitPriceSen)

    // Verify Dashboard live projections match ledger exactness
    val metrics = dashboardRepo.observeDashboardMetrics(0L).first()
    assertEquals(1, metrics.totalOrders)
    assertEquals(0, metrics.pendingOrders)
    assertEquals(2_000L, metrics.outstandingPayments.totalOutstandingSen)
    assertEquals(1_000L, metrics.netCashReceivedSen)
    assertEquals(2, metrics.finishedGoods.physicalUnits)
  }

  @Test
  fun recipeVersionPartialUniqueIndexAndBackupZipSlipGuard() = runBlocking {
    val pId = productRepo.createProduct("Gula Melaka")
    val vId = productRepo.createVariant(pId, "250g", 1800L, weightGrams = 250)
    val rId =
      db.recipeDao()
        .insertRecipe(
          RecipeEntity(
            productVariantId = vId,
            name = "GM 250g",
            createdAt = 1L,
            updatedAt = 1L,
          )
        )
    db.recipeDao().insertRecipeVersion(RecipeVersionEntity(recipeId = rId, versionNumber = 1, yieldUnits = 1, isCurrent = true, createdAt = 1L))
    try {
      db.recipeDao().insertRecipeVersion(RecipeVersionEntity(recipeId = rId, versionNumber = 2, yieldUnits = 1, isCurrent = true, createdAt = 2L))
      fail("Expected partial unique index failure for two current recipe versions")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }

    val staging = File(context.cacheDir, "zip_test").apply { mkdirs() }
    try {
      backupManager.resolveZipTarget("../../etc/passwd", staging)
      fail("Expected Zip-Slip traversal to be rejected")
    } catch (_: IllegalArgumentException) {
      // Expected
    } finally {
      staging.deleteRecursively()
    }
  }
}
