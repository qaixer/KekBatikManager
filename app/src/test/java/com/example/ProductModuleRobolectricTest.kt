package com.example

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DatabaseConstraintsCallback
import com.example.data.local.DatabaseMigrations
import com.example.data.local.KekBatikDatabase
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OrderLineDraft
import com.example.data.repository.OrderRepository
import com.example.data.repository.ProductImageRepository
import com.example.data.repository.ProductRepository
import com.example.data.repository.ProductionRepository
import com.example.data.storage.LocalImageStorageManager
import com.example.domain.model.FinishedMovementType
import com.example.domain.model.OrderStatus
import com.example.domain.model.ProductionBatchStatus
import com.example.domain.model.ProductionMethod
import com.example.domain.model.SourceReferenceType
import com.example.domain.validation.ProductValidationException
import com.example.domain.validation.ProductValidationField
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductModuleRobolectricTest {

  private lateinit var context: Context
  private lateinit var db: KekBatikDatabase
  private lateinit var productRepo: ProductRepository
  private lateinit var imageStorage: LocalImageStorageManager
  private lateinit var productImageRepo: ProductImageRepository
  private lateinit var inventoryRepo: InventoryRepository
  private lateinit var orderRepo: OrderRepository
  private lateinit var productionRepo: ProductionRepository

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    db = KekBatikDatabase.buildInMemoryDatabase(context, allowMainThreadQueries = true)
    productRepo = ProductRepository(db.productDao())
    imageStorage = LocalImageStorageManager(context)
    productImageRepo = ProductImageRepository(db, db.productDao(), imageStorage)
    inventoryRepo =
      InventoryRepository(
        database = db,
        inventoryDao = db.inventoryDao(),
        productDao = db.productDao(),
        productionDao = db.productionDao(),
      )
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
    File(context.filesDir, LocalImageStorageManager.IMAGE_ROOT_DIR).deleteRecursively()
  }

  @Test
  fun t1_t2_productCreateEditAndOptionalFieldsWorkCleanly() = runBlocking {
    val productId =
      productRepo.createProduct(
        name = "  Kek Batik Classic  ",
        description = "  Rich chocolate ganache with Marie biscuits  ",
        category = "  Signature  ",
        nowEpochMs = 1_000L,
      )

    val created = productRepo.getProductById(productId)!!
    assertEquals("Kek Batik Classic", created.name)
    assertEquals("Rich chocolate ganache with Marie biscuits", created.description)
    assertEquals("Signature", created.category)
    assertTrue(created.isActive)
    assertEquals(1_000L, created.createdAt)
    assertEquals(1_000L, created.updatedAt)

    // Edit clearing optional category/description to blank -> stored as null
    productRepo.updateProduct(
      productId = productId,
      name = "Kek Batik Classic Premium",
      description = "   ",
      category = "",
      nowEpochMs = 2_000L,
    )

    val updated = productRepo.getProductById(productId)!!
    assertEquals("Kek Batik Classic Premium", updated.name)
    assertNull(updated.description)
    assertNull(updated.category)
    assertEquals(1_000L, updated.createdAt)
    assertEquals(2_000L, updated.updatedAt)
    assertTrue(updated.isActive)

    try {
      productRepo.createProduct(name = "   ")
      fail("Expected blank product name to be rejected")
    } catch (e: ProductValidationException) {
      assertEquals(ProductValidationField.PRODUCT_NAME, e.field)
    }
  }

  @Test
  fun t3_t4_archiveProductCascadesToActiveVariantsAndRestoreKeepsVariantsArchived() = runBlocking {
    val productId = productRepo.createProduct(name = "Kek Batik Indulgence")
    val vSmall = productRepo.createVariant(productId, "Small 250g", sellingPriceSen = 1_800L)
    val vMedium = productRepo.createVariant(productId, "Medium 500g", sellingPriceSen = 3_200L)
    val vLarge = productRepo.createVariant(productId, "Whole 1kg", sellingPriceSen = 6_000L)

    // Pre-archive one variant before archiving product
    productRepo.archiveVariant(vLarge)
    assertFalse(productRepo.getVariantById(vLarge)!!.isActive)

    // Archive product -> cascades to all active variants
    productRepo.archiveProduct(productId)
    assertFalse(productRepo.getProductById(productId)!!.isActive)
    assertFalse(productRepo.getVariantById(vSmall)!!.isActive)
    assertFalse(productRepo.getVariantById(vMedium)!!.isActive)
    assertFalse(productRepo.getVariantById(vLarge)!!.isActive)

    // Attempting to restore a variant while parent product is archived must fail
    try {
      productRepo.restoreVariant(vSmall)
      fail("Expected restoreVariant on archived product to fail")
    } catch (e: ProductValidationException) {
      assertEquals(ProductValidationField.GENERAL, e.field)
    }

    // Attempting to add a new variant to an archived product must fail
    try {
      productRepo.createVariant(productId, "Mini Pack", sellingPriceSen = 900L)
      fail("Expected createVariant on archived product to fail")
    } catch (e: ProductValidationException) {
      assertEquals(ProductValidationField.GENERAL, e.field)
    }

    // Restore product -> ONLY product becomes active; variants remain archived!
    productRepo.restoreProduct(productId)
    assertTrue(productRepo.getProductById(productId)!!.isActive)
    assertFalse(productRepo.getVariantById(vSmall)!!.isActive)
    assertFalse(productRepo.getVariantById(vMedium)!!.isActive)
    assertFalse(productRepo.getVariantById(vLarge)!!.isActive)

    // Manual variant restoration succeeds once product is active
    productRepo.restoreVariant(vMedium)
    assertTrue(productRepo.getVariantById(vMedium)!!.isActive)
    assertFalse(productRepo.getVariantById(vSmall)!!.isActive)
  }

  @Test
  fun t5_t6_t7_archivedOrderAndProductionGuardsPreserveExistingOrderFulfillment() = runBlocking {
    val productId = productRepo.createProduct("Kek Batik Oreo")
    val variantId = productRepo.createVariant(productId, "Medium 500g", sellingPriceSen = 3_000L)
    val otherActiveProductId = productRepo.createProduct("Kek Batik Milo")
    val otherActiveVariantId =
      productRepo.createVariant(otherActiveProductId, "Small 250g", sellingPriceSen = 1_500L)

    // Place a valid customer order BEFORE archiving
    val existingOrderId =
      orderRepo.createOrder(
        orderNumber = "ORD-PRE-ARCHIVE",
        customerId = null,
        customerName = "Aina",
        customerPhone = "0123456789",
        deliveryDate = null,
        lines = listOf(OrderLineDraft(productVariantId = variantId, quantity = 3)),
      )
    val existingOrderItemId = db.orderDao().getItemsForOrder(existingOrderId).first().id

    // Now archive the product (cascades to variantId)
    productRepo.archiveProduct(productId)
    assertFalse(productRepo.getProductById(productId)!!.isActive)
    assertFalse(productRepo.getVariantById(variantId)!!.isActive)

    // Selectable active variants query must exclude archived product/variant
    val selectableIds = productRepo.observeSelectableActiveVariants().first().map { it.id }
    assertFalse(variantId in selectableIds)
    assertTrue(otherActiveVariantId in selectableIds)

    // 1. New order MUST REJECT archived product/variant
    try {
      orderRepo.createOrder(
        orderNumber = "ORD-NEW-REJECTED",
        customerId = null,
        customerName = "Budi",
        customerPhone = null,
        deliveryDate = null,
        lines = listOf(OrderLineDraft(productVariantId = variantId, quantity = 1)),
      )
      fail("Expected new order to reject archived product/variant")
    } catch (_: IllegalArgumentException) {
      // Expected
    }

    // 2. New READY_STOCK production MUST REJECT archived product/variant
    try {
      productionRepo.createBatch(
        batchCode = "RS-REJECTED",
        productVariantId = variantId,
        recipeVersionId = null,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 5,
      )
      fail("Expected READY_STOCK batch to reject archived product/variant")
    } catch (_: IllegalArgumentException) {
      // Expected
    }

    // 3. MADE_TO_ORDER linked to valid pre-existing open order MUST BE ALLOWED even after archiving
    //    (Module 5 requires recorded material inputs for recipe-less MADE_TO_ORDER completion)
    val mtoButterId =
      inventoryRepo.createRawMaterial(
        name = "MTO Butter",
        displayUnit = com.example.domain.model.MeasurementUnit.G,
        reorderThresholdBase = 100_000L,
        referenceCostSen = 2_000L,
        referenceQtyBase = 1_000_000L,
      )
    inventoryRepo.recordStockIn(
      rawMaterialId = mtoButterId,
      inputQuantityText = "500",
      inputUnit = com.example.domain.model.MeasurementUnit.G,
      totalCostSen = 1_000L,
    )
    val mtoBatchId =
      productionRepo.createBatch(
        batchCode = "MTO-ALLOWED-1",
        productVariantId = variantId,
        recipeVersionId = null,
        productionMethod = ProductionMethod.MADE_TO_ORDER,
        orderId = existingOrderId,
        plannedUnits = 3,
        manualMaterialInputs =
          listOf(
            com.example.domain.validation.ManualMaterialInputDraft(
              rawMaterialId = mtoButterId,
              plannedQuantityBase = 200_000L,
              displayUnit = com.example.domain.model.MeasurementUnit.G,
            )
          ),
      )
    productionRepo.completeBatch(mtoBatchId, actualUnitsProduced = 3)
    assertEquals(
      ProductionBatchStatus.COMPLETED,
      db.productionDao().getBatchById(mtoBatchId)!!.status,
    )
    assertEquals(3, db.inventoryDao().getFinishedGoodsPhysicalUnits(variantId))

    // 4. Existing valid order remains reservable and fulfillable after archiving
    assertEquals(3, orderRepo.reserveAvailableForItem(existingOrderItemId))
    orderRepo.fulfillOrder(existingOrderId)

    val fulfilledOrder = db.orderDao().getOrderById(existingOrderId)!!
    val historicalItem = db.orderDao().getOrderItemById(existingOrderItemId)!!
    assertEquals(OrderStatus.DELIVERED, fulfilledOrder.status)
    assertEquals("Kek Batik Oreo", historicalItem.productNameSnapshot)
    assertEquals("Medium 500g", historicalItem.variantNameSnapshot)
    assertEquals(3_000L, historicalItem.unitPriceSen)
    assertEquals(0, db.inventoryDao().getFinishedGoodsPhysicalUnits(variantId))

    // 5. MADE_TO_ORDER linked to an already DELIVERED order must be rejected
    try {
      productionRepo.createBatch(
        batchCode = "MTO-DELIVERED-REJECT",
        productVariantId = variantId,
        recipeVersionId = null,
        productionMethod = ProductionMethod.MADE_TO_ORDER,
        orderId = existingOrderId,
        plannedUnits = 1,
      )
      fail("Expected MADE_TO_ORDER on DELIVERED order to be rejected")
    } catch (_: IllegalArgumentException) {
      // Expected
    }

    // 6. Archiving ONLY a variant under an active product also blocks new orders & READY_STOCK
    productRepo.archiveVariant(otherActiveVariantId)
    try {
      orderRepo.createOrder(
        orderNumber = "ORD-ARCHIVED-VAR",
        customerId = null,
        customerName = "Citra",
        customerPhone = null,
        deliveryDate = null,
        lines = listOf(OrderLineDraft(productVariantId = otherActiveVariantId, quantity = 1)),
      )
      fail("Expected new order to reject archived variant under active product")
    } catch (_: IllegalArgumentException) {
      // Expected
    }
    try {
      productionRepo.createBatch(
        batchCode = "RS-ARCHIVED-VAR",
        productVariantId = otherActiveVariantId,
        recipeVersionId = null,
        productionMethod = ProductionMethod.READY_STOCK,
        orderId = null,
        plannedUnits = 2,
      )
      fail("Expected READY_STOCK to reject archived variant under active product")
    } catch (_: IllegalArgumentException) {
      // Expected
    }
  }

  @Test
  fun t8_t9_t10_multipleVariantsExactLongSenAndZeroNegativePriceRejection() = runBlocking {
    val productId = productRepo.createProduct("Kek Batik Nutella")
    val v1 = productRepo.createVariant(productId, "Small 250g", sellingPriceSen = 1_990L, weightGrams = 250)
    val v2 = productRepo.createVariant(productId, "Medium 500g", sellingPriceSen = 3_550L, weightGrams = 500)
    val v3 = productRepo.createVariant(productId, "Whole 1kg", sellingPriceSen = 6_800L, weightGrams = 1000)

    val details = productRepo.observeProductWithDetails(productId).first()!!
    assertEquals(3, details.variants.size)
    assertEquals(1_990L, db.productDao().getVariantById(v1)!!.sellingPriceSen)
    assertEquals(3_550L, db.productDao().getVariantById(v2)!!.sellingPriceSen)
    assertEquals(6_800L, db.productDao().getVariantById(v3)!!.sellingPriceSen)

    // Repository rejects 0 sen and negative sen on create and update
    listOf(0L, -1L, -2_500L).forEach { invalidPrice ->
      try {
        productRepo.createVariant(productId, "Bad $invalidPrice", sellingPriceSen = invalidPrice)
        fail("Expected repository to reject sellingPriceSen=$invalidPrice")
      } catch (e: ProductValidationException) {
        assertEquals(ProductValidationField.SELLING_PRICE, e.field)
      }
      try {
        productRepo.updateVariant(v1, "Small 250g", sellingPriceSen = invalidPrice)
        fail("Expected repository update to reject sellingPriceSen=$invalidPrice")
      } catch (e: ProductValidationException) {
        assertEquals(ProductValidationField.SELLING_PRICE, e.field)
      }
    }

    // Raw SQLite triggers MUST ALSO reject 0 sen and negative sen on INSERT and UPDATE
    try {
      db.productDao()
        .insertVariant(
          ProductVariantEntity(
            productId = productId,
            variantName = "Raw Zero",
            sellingPriceSen = 0L,
            createdAt = 1L,
            updatedAt = 1L,
          )
        )
      fail("Expected SQLite INSERT trigger to reject selling_price_sen = 0")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }

    try {
      db.openHelper.writableDatabase.execSQL(
        "UPDATE product_variants SET selling_price_sen = 0 WHERE id = $v1"
      )
      fail("Expected SQLite UPDATE trigger to reject selling_price_sen = 0")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }
  }

  @Test
  fun t11_t12_duplicateVariantNamesCaseInsensitiveAndOptionalSkuRules() = runBlocking {
    val p1 = productRepo.createProduct("Kek Batik Classic")
    val p2 = productRepo.createProduct("Kek Batik Matcha")

    // Create without SKU (SKU is strictly optional)
    val v1 = productRepo.createVariant(p1, "Medium 500g", sellingPriceSen = 2_800L, sku = null)
    assertNull(productRepo.getVariantById(v1)!!.sku)

    // Same variant name under DIFFERENT product MUST succeed (and also without SKU)
    val v2 = productRepo.createVariant(p2, "  medium 500g  ", sellingPriceSen = 3_200L, sku = "   ")
    assertEquals("medium 500g", productRepo.getVariantById(v2)!!.variantName)
    assertNull(productRepo.getVariantById(v2)!!.sku)

    // Duplicate variant name under SAME product (different case & whitespace) rejected by Repository
    try {
      productRepo.createVariant(p1, "  MEDIUM 500G ", sellingPriceSen = 3_000L)
      fail("Expected repository to reject case-insensitive trimmed duplicate variant name")
    } catch (e: ProductValidationException) {
      assertEquals(ProductValidationField.VARIANT_NAME, e.field)
    }

    // Duplicate variant name rejected by SQLite BEFORE INSERT trigger directly
    try {
      db.productDao()
        .insertVariant(
          ProductVariantEntity(
            productId = p1,
            variantName = "  medium 500g",
            sellingPriceSen = 2_900L,
            createdAt = 1L,
            updatedAt = 1L,
          )
        )
      fail("Expected SQLite trigger to reject duplicate trimmed case-insensitive variant name")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }

    // Editing the same variant without changing its name (or changing only case) succeeds
    productRepo.updateVariant(v1, "MEDIUM 500g", sellingPriceSen = 2_950L, sku = "KB-CLS-500", weightGrams = 500)
    assertEquals("MEDIUM 500g", productRepo.getVariantById(v1)!!.variantName)
    assertEquals(2_950L, productRepo.getVariantById(v1)!!.sellingPriceSen)
    assertEquals("KB-CLS-500", productRepo.getVariantById(v1)!!.sku)

    // Duplicate non-blank SKU across DIFFERENT product rejected globally
    try {
      productRepo.updateVariant(v2, "Medium 500g", sellingPriceSen = 3_200L, sku = "KB-CLS-500")
      fail("Expected global SKU uniqueness rejection across products")
    } catch (e: ProductValidationException) {
      assertEquals(ProductValidationField.SKU, e.field)
    }

    // Weight <= 0 rejected
    try {
      productRepo.createVariant(p1, "Small 250g", sellingPriceSen = 1_600L, weightGrams = 0)
      fail("Expected weightGrams = 0 to be rejected")
    } catch (e: ProductValidationException) {
      assertEquals(ProductValidationField.WEIGHT_GRAMS, e.field)
    }
  }

  @Test
  fun t13_t14_productImageSelectionReplacementRemovalAndMissingFileHandling() = runBlocking {
    val productId = productRepo.createProduct("Kek Batik Biscoff")

    // Generate two distinct synthetic JPEGs and save via LocalImageStorageManager
    val imgBytes1 = createTestJpegBytes(width = 1600, height = 1000, color = Color.rgb(120, 70, 40))
    val stored1 = imageStorage.saveImageBytes(imgBytes1)
    val imgId1 = productImageRepo.replacePrimaryProductImageFromStored(productId, stored1)

    val row1 = db.productDao().getImageById(imgId1)!!
    assertTrue(row1.isPrimary)
    assertNull(row1.productVariantId)
    val fullFile1 = imageStorage.resolveExistingFileOrNull(row1.relativePath)
    val thumbFile1 = imageStorage.resolveExistingFileOrNull(row1.thumbnailRelativePath)
    assertNotNull(fullFile1)
    assertNotNull(thumbFile1)
    assertTrue(fullFile1!!.exists() && fullFile1.length() > 0L)
    assertTrue(thumbFile1!!.exists() && thumbFile1.length() > 0L)

    // Replace primary image via URI (tests saveImageFromUri + atomic swap + old file cleanup)
    val tempSourceFile = File(context.cacheDir, "picker_source.jpg")
    tempSourceFile.writeBytes(createTestJpegBytes(width = 800, height = 600, color = Color.rgb(198, 139, 60)))
    val imgId2 =
      productImageRepo.replacePrimaryProductImage(productId, Uri.fromFile(tempSourceFile))
    tempSourceFile.delete()

    val imagesAfterReplace = db.productDao().getProductLevelImages(productId)
    assertEquals(1, imagesAfterReplace.size)
    assertEquals(imgId2, imagesAfterReplace.first().id)
    assertTrue(imagesAfterReplace.first().isPrimary)
    // Old image files must be deleted after replacement commit
    assertFalse(fullFile1.exists())
    assertFalse(thumbFile1.exists())

    val row2 = imagesAfterReplace.first()
    val fullFile2 = imageStorage.resolveExistingFileOrNull(row2.relativePath)!!
    val thumbFile2 = imageStorage.resolveExistingFileOrNull(row2.thumbnailRelativePath)!!
    assertTrue(fullFile2.exists())
    assertTrue(thumbFile2.exists())

    // Simulate missing/deleted image files on disk while DB record remains
    assertTrue(fullFile2.delete())
    assertTrue(thumbFile2.delete())
    assertNull(imageStorage.resolveExistingFileOrNull(row2.relativePath))
    assertNull(imageStorage.resolveExistingFileOrNull(row2.thumbnailRelativePath))

    // Safe removal of missing-file image record must succeed without crashing
    productImageRepo.removePrimaryProductImage(productId)
    assertTrue(db.productDao().getProductLevelImages(productId).isEmpty())
  }

  @Test
  fun t15_diskDatabasePersistsProductsVariantsAndImagesAcrossAppRestart() = runBlocking {
    val dbName = "test_restart_kek_batik.db"
    context.deleteDatabase(dbName)
    var diskDb1: KekBatikDatabase? = null
    var diskDb2: KekBatikDatabase? = null
    try {
      diskDb1 =
        Room.databaseBuilder(context, KekBatikDatabase::class.java, dbName)
          .addCallback(DatabaseConstraintsCallback())
          .addMigrations(*DatabaseMigrations.ALL)
          .allowMainThreadQueries()
          .build()

      val repo1 = ProductRepository(diskDb1.productDao())
      val imgRepo1 = ProductImageRepository(diskDb1, diskDb1.productDao(), imageStorage)
      val productId = repo1.createProduct("Kek Batik Horlicks", description = "Creamy malt", category = "Classic")
      val variantId = repo1.createVariant(productId, "Medium 500g", sellingPriceSen = 3_450L, weightGrams = 500)
      val stored = imageStorage.saveImageBytes(createTestJpegBytes(400, 300, Color.DKGRAY))
      imgRepo1.replacePrimaryProductImageFromStored(productId, stored)

      // Simulate app process shutdown
      diskDb1.close()
      diskDb1 = null

      // Reopen fresh Room instance on same disk DB file
      diskDb2 =
        Room.databaseBuilder(context, KekBatikDatabase::class.java, dbName)
          .addCallback(DatabaseConstraintsCallback())
          .addMigrations(*DatabaseMigrations.ALL)
          .allowMainThreadQueries()
          .build()

      val details = diskDb2.productDao().getProductWithDetails(productId)
      assertNotNull(details)
      assertEquals("Kek Batik Horlicks", details!!.product.name)
      assertEquals("Creamy malt", details.product.description)
      assertEquals("Classic", details.product.category)
      assertEquals(1, details.variants.size)
      assertEquals(variantId, details.variants.first().id)
      assertEquals(3_450L, details.variants.first().sellingPriceSen)
      assertEquals(1, details.images.size)
      assertNotNull(imageStorage.resolveExistingFileOrNull(details.images.first().relativePath))
      assertNotNull(imageStorage.resolveExistingFileOrNull(details.images.first().thumbnailRelativePath))
    } finally {
      diskDb1?.close()
      diskDb2?.close()
      context.deleteDatabase(dbName)
    }
  }

  @Test
  fun t16_genuineRoomMigration1To2FromPhase1SchemaPreservesDataAndInstallsV2Constraints() = runBlocking {
    val dbName = "test_genuine_v1_to_v2_migration.db"
    context.deleteDatabase(dbName)
    val dbFile = context.getDatabasePath(dbName)
    dbFile.parentFile?.mkdirs()

    // 1. Parse the real exported Phase 1 Room schema (1.json) and verify exported 2.json exists
    val schemaV1Json =
      requireNotNull(
          javaClass.classLoader?.getResourceAsStream(
            "com.example.data.local.KekBatikDatabase/1.json"
          )
        ) {
          "Missing exported Phase 1 Room schema 1.json on test classpath"
        }
        .bufferedReader()
        .use { it.readText() }
    val schemaV1Root = Json.parseToJsonElement(schemaV1Json).jsonObject
    val schemaV1Db = schemaV1Root.getValue("database").jsonObject
    assertEquals(1, schemaV1Db.getValue("version").jsonPrimitive.int)
    val v1Entities = schemaV1Db.getValue("entities").jsonArray
    assertEquals(18, v1Entities.size)

    val schemaV2Json =
      requireNotNull(
          javaClass.classLoader?.getResourceAsStream(
            "com.example.data.local.KekBatikDatabase/2.json"
          )
        ) {
          "Missing exported Phase 2 Room schema 2.json on test classpath"
        }
        .bufferedReader()
        .use { it.readText() }
    val schemaV2Root = Json.parseToJsonElement(schemaV2Json).jsonObject
    val schemaV2Db = schemaV2Root.getValue("database").jsonObject
    assertEquals(2, schemaV2Db.getValue("version").jsonPrimitive.int)
    assertEquals(18, schemaV2Db.getValue("entities").jsonArray.size)

    // 2. Construct an authentic Phase 1 v1 SQLite database on disk from 1.json
    val v1Sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
    try {
      v1Sqlite.execSQL("PRAGMA foreign_keys = ON")

      v1Entities.forEach { entityElem ->
        val entityObj = entityElem.jsonObject
        val tableName = entityObj.getValue("tableName").jsonPrimitive.content
        val createTableSql =
          entityObj.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", tableName)
        v1Sqlite.execSQL(createTableSql)

        entityObj["indices"]?.jsonArray?.forEach { idxElem ->
          val createIndexSql =
            idxElem.jsonObject
              .getValue("createSql")
              .jsonPrimitive
              .content
              .replace("\${TABLE_NAME}", tableName)
          v1Sqlite.execSQL(createIndexSql)
        }
      }

      schemaV1Db.getValue("setupQueries").jsonArray.forEach { setupQuery ->
        v1Sqlite.execSQL(setupQuery.jsonPrimitive.content)
      }

      // Install original Phase 1 v1 partial unique indexes & variant triggers (just like a real Phase 1 install)
      v1Sqlite.execSQL(
        """
        CREATE UNIQUE INDEX IF NOT EXISTS idx_unique_variant_sku_nonnull
        ON product_variants(sku) WHERE sku IS NOT NULL AND sku != ''
        """.trimIndent()
      )
      v1Sqlite.execSQL(
        """
        CREATE UNIQUE INDEX IF NOT EXISTS idx_unique_primary_product_image
        ON product_images(product_id) WHERE product_variant_id IS NULL AND is_primary = 1
        """.trimIndent()
      )
      v1Sqlite.execSQL(
        """
        CREATE UNIQUE INDEX IF NOT EXISTS idx_unique_primary_variant_image
        ON product_images(product_variant_id) WHERE product_variant_id IS NOT NULL AND is_primary = 1
        """.trimIndent()
      )
      v1Sqlite.execSQL(
        """
        CREATE UNIQUE INDEX IF NOT EXISTS idx_unique_current_recipe_version
        ON recipe_versions(recipe_id) WHERE is_current = 1
        """.trimIndent()
      )
      v1Sqlite.execSQL(
        """
        CREATE UNIQUE INDEX IF NOT EXISTS idx_unique_active_reservation_per_item
        ON stock_reservations(order_item_id) WHERE status = 'ACTIVE'
        """.trimIndent()
      )
      v1Sqlite.execSQL(
        """
        CREATE UNIQUE INDEX IF NOT EXISTS idx_unique_order_item_fulfillment_out
        ON finished_goods_movements(order_id, source_id)
        WHERE movement_type = 'ORDER_OUT'
          AND source_type = 'ORDER_ITEM'
          AND order_id IS NOT NULL
          AND source_id IS NOT NULL
        """.trimIndent()
      )
      v1Sqlite.execSQL(
        """
        CREATE TRIGGER trg_product_variants_validate_ins
        BEFORE INSERT ON product_variants
        FOR EACH ROW
        WHEN NEW.selling_price_sen < 0 OR (NEW.weight_grams IS NOT NULL AND NEW.weight_grams <= 0)
        BEGIN
          SELECT RAISE(ABORT, 'Invalid product_variants values');
        END;
        """.trimIndent()
      )
      v1Sqlite.execSQL(
        """
        CREATE TRIGGER trg_product_variants_validate_upd
        BEFORE UPDATE ON product_variants
        FOR EACH ROW
        WHEN NEW.selling_price_sen < 0 OR (NEW.weight_grams IS NOT NULL AND NEW.weight_grams <= 0)
        BEGIN
          SELECT RAISE(ABORT, 'Invalid product_variants values');
        END;
        """.trimIndent()
      )

      // Set database user_version to Phase 1 version 1
      v1Sqlite.version = 1
      assertEquals(1, v1Sqlite.version)

      // 3. Insert representative Phase 1 v1 records (active + archived products, variants, historical order)
      v1Sqlite.execSQL(
        """
        INSERT INTO products (id, name, description, category, is_active, created_at, updated_at)
        VALUES
          (1, 'Kek Batik Classic', 'Rich chocolate ganache', 'Signature', 1, 1000, 1000),
          (2, 'Kek Batik Pandan', NULL, NULL, 0, 1500, 1600)
        """.trimIndent()
      )
      v1Sqlite.execSQL(
        """
        INSERT INTO product_variants (id, product_id, variant_name, sku, weight_grams, selling_price_sen, is_active, created_at, updated_at)
        VALUES
          (10, 1, 'Small 250g', NULL, 250, 1800, 1, 1000, 1000),
          (11, 1, 'Medium 500g', 'KB-CLS-500', 500, 3200, 1, 1000, 1000),
          (12, 2, 'Whole 1kg', NULL, NULL, 5800, 0, 1500, 1600)
        """.trimIndent()
      )
      v1Sqlite.execSQL(
        """
        INSERT INTO orders (
          id, order_number, customer_id, customer_name_snapshot, customer_phone_snapshot,
          order_date, delivery_date, status, subtotal_sen, discount_sen, delivery_fee_sen,
          total_amount_sen, notes, fulfilled_at, created_at, updated_at
        )
        VALUES (
          100, 'ORD-V1-HIST-001', NULL, 'Siti', '0191112222',
          1550, NULL, 'CONFIRMED', 11600, 0, 0,
          11600, 'Pre-migration order', NULL, 1550, 1550
        )
        """.trimIndent()
      )
      v1Sqlite.execSQL(
        """
        INSERT INTO order_items (
          id, order_id, product_variant_id, product_name_snapshot, variant_name_snapshot,
          unit_price_sen, quantity, discount_sen, subtotal_sen, created_at
        )
        VALUES (
          200, 100, 12, 'Kek Batik Pandan', 'Whole 1kg',
          5800, 2, 0, 11600, 1550
        )
        """.trimIndent()
      )
    } finally {
      v1Sqlite.close()
    }

    // 4. Open the v1 database with the actual Room database configuration so Room executes v1 -> v2 migration
    var migratedDb: KekBatikDatabase? = null
    try {
      migratedDb =
        Room.databaseBuilder(context.applicationContext, KekBatikDatabase::class.java, dbName)
          .addCallback(DatabaseConstraintsCallback())
          .addMigrations(*DatabaseMigrations.ALL)
          .allowMainThreadQueries()
          .build()

      // Accessing DAO triggers Room's genuine v1 -> v2 migration path
      val p1 = migratedDb.productDao().getProductById(1L)
      val p2 = migratedDb.productDao().getProductById(2L)
      assertNotNull(p1)
      assertNotNull(p2)
      assertEquals("Kek Batik Classic", p1!!.name)
      assertEquals("Rich chocolate ganache", p1.description)
      assertEquals("Signature", p1.category)
      assertTrue(p1.isActive)
      assertEquals("Kek Batik Pandan", p2!!.name)
      assertNull(p2.description)
      assertNull(p2.category)
      assertFalse(p2.isActive)

      // 5. Verify all existing v1 variant and historical order records survived migration intact
      val v10 = migratedDb.productDao().getVariantById(10L)!!
      val v11 = migratedDb.productDao().getVariantById(11L)!!
      val v12 = migratedDb.productDao().getVariantById(12L)!!
      assertEquals("Small 250g", v10.variantName)
      assertNull(v10.sku)
      assertEquals(250, v10.weightGrams)
      assertEquals(1_800L, v10.sellingPriceSen)
      assertTrue(v10.isActive)
      assertEquals("Medium 500g", v11.variantName)
      assertEquals("KB-CLS-500", v11.sku)
      assertEquals(500, v11.weightGrams)
      assertEquals(3_200L, v11.sellingPriceSen)
      assertTrue(v11.isActive)
      assertEquals("Whole 1kg", v12.variantName)
      assertNull(v12.sku)
      assertNull(v12.weightGrams)
      assertEquals(5_800L, v12.sellingPriceSen)
      assertFalse(v12.isActive)

      val historicalOrder = migratedDb.orderDao().getOrderById(100L)!!
      val historicalItem = migratedDb.orderDao().getOrderItemById(200L)!!
      assertEquals("ORD-V1-HIST-001", historicalOrder.orderNumber)
      assertEquals(11_600L, historicalOrder.totalAmountSen)
      assertEquals(12L, historicalItem.productVariantId)
      assertEquals(5_800L, historicalItem.unitPriceSen)
      assertEquals(2, historicalItem.quantity)

      // 6. Verify SQLite version, PRAGMAs, required partial indexes, and all required triggers
      val migratedSqlite = migratedDb.openHelper.writableDatabase
      assertEquals(DatabaseMigrations.CURRENT_VERSION, migratedSqlite.version)

      migratedSqlite.query("PRAGMA foreign_keys").use { cursor ->
        assertTrue(cursor.moveToFirst())
        assertEquals(1, cursor.getInt(0))
      }
      migratedSqlite.query("PRAGMA integrity_check").use { cursor ->
        assertTrue(cursor.moveToFirst())
        assertEquals("ok", cursor.getString(0))
      }

      val installedIndexes = mutableSetOf<String>()
      migratedSqlite.query("SELECT name FROM sqlite_master WHERE type = 'index'").use { cursor ->
        while (cursor.moveToNext()) {
          installedIndexes += cursor.getString(0)
        }
      }
      DatabaseConstraintsCallback.REQUIRED_PARTIAL_INDEX_NAMES.forEach { expectedIndex ->
        assertTrue("Missing required partial index after v1->v2 migration: $expectedIndex", expectedIndex in installedIndexes)
      }

      val installedTriggers = mutableMapOf<String, String>()
      migratedSqlite.query("SELECT name, sql FROM sqlite_master WHERE type = 'trigger'").use { cursor ->
        while (cursor.moveToNext()) {
          installedTriggers[cursor.getString(0)] = cursor.getString(1) ?: ""
        }
      }
      DatabaseConstraintsCallback.REQUIRED_TRIGGER_NAMES.forEach { expectedTrigger ->
        assertTrue("Missing required trigger after v1->v2 migration: $expectedTrigger", expectedTrigger in installedTriggers)
      }
      assertTrue(installedTriggers.getValue("trg_product_variants_validate_ins").contains("selling_price_sen <= 0"))
      assertTrue(installedTriggers.getValue("trg_product_variants_validate_ins").contains("LOWER(TRIM(variant_name))"))
      assertTrue(installedTriggers.getValue("trg_product_variants_validate_upd").contains("selling_price_sen <= 0"))
      assertTrue(installedTriggers.getValue("trg_product_variants_validate_upd").contains("LOWER(TRIM(variant_name))"))

      // 7. Behavioral verification: tightened v2 triggers enforce rules on the migrated database
      try {
        migratedDb.productDao()
          .insertVariant(
            ProductVariantEntity(
              productId = 1L,
              variantName = "Zero Price Box",
              sellingPriceSen = 0L,
              createdAt = 2_000L,
              updatedAt = 2_000L,
            )
          )
        fail("Expected migrated v2 INSERT trigger to reject selling_price_sen = 0")
      } catch (_: SQLiteConstraintException) {
        // Expected
      }

      try {
        migratedSqlite.execSQL("UPDATE product_variants SET selling_price_sen = 0 WHERE id = 10")
        fail("Expected migrated v2 UPDATE trigger to reject selling_price_sen = 0")
      } catch (_: SQLiteConstraintException) {
        // Expected
      }

      try {
        migratedDb.productDao()
          .insertVariant(
            ProductVariantEntity(
              productId = 1L,
              variantName = "  small 250G  ",
              sellingPriceSen = 1_900L,
              createdAt = 2_000L,
              updatedAt = 2_000L,
            )
          )
        fail("Expected migrated v2 INSERT trigger to reject case-insensitive trimmed duplicate variant name")
      } catch (_: SQLiteConstraintException) {
        // Expected
      }

      // Same variant name under a DIFFERENT product must succeed on migrated DB
      val crossProductVariantId =
        migratedDb.productDao()
          .insertVariant(
            ProductVariantEntity(
              productId = 2L,
              variantName = "Small 250g",
              sellingPriceSen = 2_000L,
              createdAt = 2_000L,
              updatedAt = 2_000L,
            )
          )
      assertTrue(crossProductVariantId > 0L)

      // Restored partial unique index idx_unique_variant_sku_nonnull rejects duplicate SKU post-migration
      try {
        migratedDb.productDao()
          .insertVariant(
            ProductVariantEntity(
              productId = 2L,
              variantName = "Mini 150g",
              sku = "KB-CLS-500",
              sellingPriceSen = 1_200L,
              createdAt = 2_000L,
              updatedAt = 2_000L,
            )
          )
        fail("Expected restored partial unique index to reject duplicate non-null SKU")
      } catch (_: SQLiteConstraintException) {
        // Expected
      }
    } finally {
      migratedDb?.close()
      context.deleteDatabase(dbName)
    }
  }

  private fun createTestJpegBytes(width: Int, height: Int, color: Int): ByteArray {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    bitmap.eraseColor(color)
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
    bitmap.recycle()
    return out.toByteArray()
  }
}
