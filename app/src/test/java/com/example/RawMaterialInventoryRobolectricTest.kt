package com.example

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DatabaseConstraintsCallback
import com.example.data.local.DatabaseMigrations
import com.example.data.local.KekBatikDatabase
import com.example.data.repository.InventoryRepository
import com.example.data.repository.ProductRepository
import com.example.data.repository.ProductionRepository
import com.example.data.repository.RecipeIngredientDraft
import com.example.data.repository.RecipeRepository
import com.example.data.repository.SupplierRepository
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.ProductionMethod
import com.example.domain.model.RawMovementType
import com.example.domain.model.SourceReferenceType
import com.example.domain.model.UnitDimension
import com.example.domain.validation.InsufficientStockException
import com.example.domain.validation.RawMaterialValidationException
import com.example.domain.validation.RawMaterialValidationField
import com.example.domain.validation.RawMaterialValidator
import com.example.ui.components.BadgeTone
import com.example.ui.viewmodel.InventoryViewModel
import com.example.ui.viewmodel.MovementSheetMode
import com.example.ui.viewmodel.RawMaterialDetailViewModel
import com.example.ui.viewmodel.RawMaterialFormViewModel
import com.example.ui.viewmodel.RawMaterialSortOption
import com.example.ui.viewmodel.RawMaterialStatusFilter
import com.example.ui.viewmodel.RawMaterialStockStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RawMaterialInventoryRobolectricTest {

  private lateinit var context: Context
  private lateinit var db: KekBatikDatabase
  private lateinit var inventoryRepo: InventoryRepository
  private lateinit var supplierRepo: SupplierRepository
  private lateinit var productRepo: ProductRepository
  private lateinit var recipeRepo: RecipeRepository
  private lateinit var productionRepo: ProductionRepository

  @OptIn(ExperimentalCoroutinesApi::class)
  @Before
  fun setUp() {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    context = ApplicationProvider.getApplicationContext()
    db = KekBatikDatabase.buildInMemoryDatabase(context, allowMainThreadQueries = true)
    inventoryRepo =
      InventoryRepository(
        database = db,
        inventoryDao = db.inventoryDao(),
        productDao = db.productDao(),
        productionDao = db.productionDao(),
      )
    supplierRepo = SupplierRepository(db.supplierDao())
    productRepo = ProductRepository(db.productDao())
    recipeRepo = RecipeRepository(db, db.recipeDao(), db.inventoryDao())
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

  @OptIn(ExperimentalCoroutinesApi::class)
  @After
  fun tearDown() {
    db.close()
    Dispatchers.resetMain()
  }

  @Test
  fun m4_t1_rawMaterialCrudSameDimensionUnitSwitchDimensionLockAndArchiveRestore() = runBlocking {
    val supplierId = supplierRepo.createSupplier(name = "Harmoni Dairy", phone = "012-345 6789")
    val materialId =
      inventoryRepo.createRawMaterial(
        name = "  Pure Butter  ",
        displayUnit = MeasurementUnit.KG,
        reorderThresholdBase = 2_000_000L,
        referenceCostSen = 3_500L,
        referenceQtyBase = 1_000_000L,
        category = "  Dairy  ",
        defaultSupplierId = supplierId,
      )

    val created = inventoryRepo.getRawMaterialById(materialId)!!
    assertEquals("Pure Butter", created.name)
    assertEquals("Dairy", created.category)
    assertEquals(UnitDimension.MASS, created.dimension)
    assertEquals(MeasurementUnit.KG, created.displayUnit)
    assertEquals(supplierId, created.defaultSupplierId)
    assertFalse(inventoryRepo.isRawMaterialDimensionLocked(materialId))

    // Before movements or recipes exist, switching across dimensions (MASS -> VOLUME) is permitted
    inventoryRepo.updateRawMaterial(
      rawMaterialId = materialId,
      name = "Butter Oil",
      displayUnit = MeasurementUnit.L,
      reorderThresholdBase = 1_000_000L,
      referenceCostSen = 2_500L,
      referenceQtyBase = 1_000_000L,
      category = "Fats",
      defaultSupplierId = supplierId,
    )
    assertEquals(UnitDimension.VOLUME, inventoryRepo.getRawMaterialById(materialId)!!.dimension)

    // Switch back to MASS KG and record a stock-in movement -> dimension becomes locked
    inventoryRepo.updateRawMaterial(
      rawMaterialId = materialId,
      name = "Pure Butter",
      displayUnit = MeasurementUnit.KG,
      reorderThresholdBase = 2_000_000L,
      referenceCostSen = 3_500L,
      referenceQtyBase = 1_000_000L,
      category = "Dairy",
      defaultSupplierId = supplierId,
    )
    inventoryRepo.recordStockIn(
      rawMaterialId = materialId,
      inputQuantityText = "4",
      inputUnit = MeasurementUnit.KG,
      totalCostSen = 14_000L,
      supplierId = supplierId,
    )
    assertTrue(inventoryRepo.isRawMaterialDimensionLocked(materialId))

    // Same-dimension display unit switch (KG -> G) succeeds even when dimension is locked
    inventoryRepo.updateRawMaterial(
      rawMaterialId = materialId,
      name = "Pure Butter",
      displayUnit = MeasurementUnit.G,
      reorderThresholdBase = 2_000_000L,
      referenceCostSen = 3_500L,
      referenceQtyBase = 1_000_000L,
      category = "Dairy",
      defaultSupplierId = supplierId,
    )
    assertEquals(MeasurementUnit.G, inventoryRepo.getRawMaterialById(materialId)!!.displayUnit)

    // Cross-dimension edit (G -> L) is rejected once movements exist
    try {
      inventoryRepo.updateRawMaterial(
        rawMaterialId = materialId,
        name = "Pure Butter",
        displayUnit = MeasurementUnit.L,
        reorderThresholdBase = 2_000_000L,
        referenceCostSen = 3_500L,
        referenceQtyBase = 1_000_000L,
        category = "Dairy",
        defaultSupplierId = supplierId,
      )
      fail("Expected dimension lock to reject MASS -> VOLUME change")
    } catch (e: RawMaterialValidationException) {
      assertEquals(RawMaterialValidationField.UNIT, e.field)
      assertEquals(RawMaterialValidator.ERROR_DIMENSION_LOCKED, e.message)
    }

    // Recipe reference also locks dimension even with zero movements
    val recipeMaterialId =
      inventoryRepo.createRawMaterial(
        name = "Marie Biscuits",
        displayUnit = MeasurementUnit.PACK,
        reorderThresholdBase = 3L,
        referenceCostSen = 400L,
        referenceQtyBase = 1L,
      )
    val productId = productRepo.createProduct("Classic Batik")
    val variantId = productRepo.createVariant(productId, "Regular", 2_000L)
    recipeRepo.createRecipeWithInitialVersion(
      productVariantId = variantId,
      name = "Classic Batik Recipe",
      description = null,
      yieldUnits = 10,
      yieldWeightGrams = null,
      instructions = null,
      items = listOf(RecipeIngredientDraft(recipeMaterialId, 2L, MeasurementUnit.PACK)),
    )
    assertTrue(inventoryRepo.isRawMaterialDimensionLocked(recipeMaterialId))

    // Archive and restore preserve historical movements & supplier link, and block new movements while archived
    inventoryRepo.archiveRawMaterial(materialId)
    val archived = inventoryRepo.getRawMaterialById(materialId)!!
    assertFalse(archived.isActive)
    assertEquals(supplierId, archived.defaultSupplierId)
    assertEquals(4_000_000L, inventoryRepo.getRawMaterialOnHandBase(materialId))

    try {
      inventoryRepo.recordStockIn(
        rawMaterialId = materialId,
        inputQuantityText = "1",
        inputUnit = MeasurementUnit.G,
      )
      fail("Expected archived material to reject stock-in")
    } catch (_: IllegalArgumentException) {
      // Expected
    }

    inventoryRepo.restoreRawMaterial(materialId)
    assertTrue(inventoryRepo.getRawMaterialById(materialId)!!.isActive)
    assertEquals(4_000_000L, inventoryRepo.getRawMaterialOnHandBase(materialId))
  }

  @Test
  fun m4_t2_ledgerDerivedBalancesMixedUnitsAndCostIsolation() = runBlocking {
    val supplierId = supplierRepo.createSupplier(name = "Cahaya Supply", phone = "012-777 8888")
    val cocoaId =
      inventoryRepo.createRawMaterial(
        name = "Cocoa Powder",
        displayUnit = MeasurementUnit.KG,
        reorderThresholdBase = 1_000_000L,
        referenceCostSen = 2_000L,
        referenceQtyBase = 1_000_000L,
        defaultSupplierId = supplierId,
      )

    // Initial balance is derived as 0 with zero movements
    assertEquals(0L, inventoryRepo.getRawMaterialOnHandBase(cocoaId))

    // Stock-in 5 kg with cost RM 180.00 -> updates reference cost basis
    inventoryRepo.recordStockIn(
      rawMaterialId = cocoaId,
      inputQuantityText = "5",
      inputUnit = MeasurementUnit.KG,
      totalCostSen = 18_000L,
      supplierId = supplierId,
      notes = "Batch 1",
    )
    assertEquals(5_000_000L, inventoryRepo.getRawMaterialOnHandBase(cocoaId))
    val afterStockIn = inventoryRepo.getRawMaterialById(cocoaId)!!
    assertEquals(18_000L, afterStockIn.referenceCostSen)
    assertEquals(5_000_000L, afterStockIn.referenceQtyBase)

    // Compatible sub-unit movements: +500 g, -250 g, +1.25 kg
    inventoryRepo.recordStockIn(
      rawMaterialId = cocoaId,
      inputQuantityText = "500",
      inputUnit = MeasurementUnit.G,
      totalCostSen = 0L,
      notes = "Top up",
    )
    inventoryRepo.recordManualAdjustment(
      rawMaterialId = cocoaId,
      inputQuantityText = "250",
      inputUnit = MeasurementUnit.G,
      isOutbound = true,
      notes = "Scale check",
    )
    inventoryRepo.recordManualAdjustment(
      rawMaterialId = cocoaId,
      inputQuantityText = "1.25",
      inputUnit = MeasurementUnit.KG,
      isOutbound = false,
      notes = "Found bag",
    )
    // 5_000_000 + 500_000 - 250_000 + 1_250_000 = 6_500_000 mg (6.5 kg)
    assertEquals(6_500_000L, inventoryRepo.getRawMaterialOnHandBase(cocoaId))

    // Supplier return 1 kg leaves 5.5 kg and preserves referenceCostSen / referenceQtyBase
    inventoryRepo.recordSupplierReturn(
      rawMaterialId = cocoaId,
      inputQuantityText = "1",
      inputUnit = MeasurementUnit.KG,
      supplierId = supplierId,
      notes = "Opened seal",
    )
    assertEquals(5_500_000L, inventoryRepo.getRawMaterialOnHandBase(cocoaId))
    val afterReturn = inventoryRepo.getRawMaterialById(cocoaId)!!
    assertEquals(18_000L, afterReturn.referenceCostSen)
    assertEquals(5_000_000L, afterReturn.referenceQtyBase)
  }

  @Test
  fun m4_t3_supplierReturnUsesAuthoritativeMovementTypeAndDisplaysSupplierReturnNotPurchase() =
    runBlocking {
      val supplierId =
        supplierRepo.createSupplier(name = "Pembekal Harmoni", phone = "012-345 6789")
      val butterId =
        inventoryRepo.createRawMaterial(
          name = "Pure Butter",
          displayUnit = MeasurementUnit.KG,
          reorderThresholdBase = 1_000_000L,
          referenceCostSen = 3_500L,
          referenceQtyBase = 1_000_000L,
          defaultSupplierId = supplierId,
        )

      inventoryRepo.recordStockIn(
        rawMaterialId = butterId,
        inputQuantityText = "5",
        inputUnit = MeasurementUnit.KG,
        totalCostSen = 17_500L,
        supplierId = supplierId,
        notes = "Restock",
      )
      val returnMovementId =
        inventoryRepo.recordSupplierReturn(
          rawMaterialId = butterId,
          inputQuantityText = "2",
          inputUnit = MeasurementUnit.KG,
          supplierId = supplierId,
          notes = "Damaged carton",
        )

      val movements = inventoryRepo.observeStockMovementsWithSupplier(butterId).first()
      val returnRow = movements.first { it.id == returnMovementId }
      assertEquals(RawMovementType.SUPPLIER_RETURN_OUT, returnRow.movementType)
      assertEquals(SourceReferenceType.SUPPLIER_PURCHASE, returnRow.sourceType)
      assertEquals(supplierId, returnRow.sourceId)
      assertEquals(-2_000_000L, returnRow.quantityDeltaBase)
      assertEquals(0L, returnRow.totalCostSen)
      assertEquals("Pembekal Harmoni", returnRow.supplierName)

      val uiItem = RawMaterialDetailViewModel.toMovementItemUi(returnRow, MeasurementUnit.KG)
      assertEquals("Supplier Return", uiItem.titleLabel)
      assertEquals(BadgeTone.DANGER, uiItem.badgeTone)
      assertEquals("-2 kg", uiItem.signedQuantityDisplay)
      assertEquals("Returned to Pembekal Harmoni", uiItem.supplierAttributionLabel)
      assertFalse(uiItem.titleLabel.contains("Purchase", ignoreCase = true))

      val detailVm = RawMaterialDetailViewModel(butterId, inventoryRepo, supplierRepo)
      val detailState = withTimeout(5_000) { detailVm.uiState.first { !it.isLoading } }
      assertEquals("3 kg", detailState.onHandFormatted)
      val vmReturnItem = detailState.movements.first { it.id == returnMovementId }
      assertEquals("Supplier Return", vmReturnItem.titleLabel)
      assertEquals("Returned to Pembekal Harmoni", vmReturnItem.supplierAttributionLabel)
    }

  @Test
  fun m4_t4_scopedAtomicNonNegativeStockGuardAndDuplicateSubmissionProtection() = runBlocking {
    val supplierId = supplierRepo.createSupplier(name = "Harmoni", phone = "012-111 2222")
    val butterId =
      inventoryRepo.createRawMaterial(
        name = "Pure Butter",
        displayUnit = MeasurementUnit.KG,
        reorderThresholdBase = 1_000_000L,
        referenceCostSen = 3_500L,
        referenceQtyBase = 1_000_000L,
        defaultSupplierId = supplierId,
      )
    inventoryRepo.recordStockIn(
      rawMaterialId = butterId,
      inputQuantityText = "5",
      inputUnit = MeasurementUnit.KG,
      supplierId = supplierId,
    )
    assertEquals(1, db.inventoryDao().getRawMaterialMovementCount(butterId))

    // 1. Outbound supplier return exceeding 5 kg is rejected atomically
    try {
      inventoryRepo.recordSupplierReturn(
        rawMaterialId = butterId,
        inputQuantityText = "7",
        inputUnit = MeasurementUnit.KG,
        supplierId = supplierId,
        notes = "Over-return",
      )
      fail("Expected InsufficientStockException for 7 kg return when 5 kg available")
    } catch (e: InsufficientStockException) {
      assertEquals(5_000_000L, e.availableBase)
      assertEquals(7_000_000L, e.requestedBase)
      assertTrue(e.message.contains("5 kg"))
    }
    assertEquals(1, db.inventoryDao().getRawMaterialMovementCount(butterId))
    assertEquals(5_000_000L, inventoryRepo.getRawMaterialOnHandBase(butterId))

    // 2. Outbound manual adjustment exceeding 5 kg is rejected atomically (even via sub-unit g)
    try {
      inventoryRepo.recordManualAdjustment(
        rawMaterialId = butterId,
        inputQuantityText = "5001",
        inputUnit = MeasurementUnit.G,
        isOutbound = true,
        notes = "Over-deduct",
      )
      fail("Expected InsufficientStockException for 5001 g outbound adjustment when 5 kg available")
    } catch (e: InsufficientStockException) {
      assertTrue(e.message.contains("5 kg"))
    }
    assertEquals(1, db.inventoryDao().getRawMaterialMovementCount(butterId))
    assertEquals(5_000_000L, inventoryRepo.getRawMaterialOnHandBase(butterId))

    // 3. Exact remaining balance (5 kg) succeeds and brings balance to 0
    inventoryRepo.recordManualAdjustment(
      rawMaterialId = butterId,
      inputQuantityText = "5",
      inputUnit = MeasurementUnit.KG,
      isOutbound = true,
      notes = "Clear stock",
    )
    assertEquals(0L, inventoryRepo.getRawMaterialOnHandBase(butterId))

    // 4. Duplicate transactionRef is rejected at SQLite level (idempotency / double-submit guard)
    inventoryRepo.recordStockIn(
      rawMaterialId = butterId,
      inputQuantityText = "2",
      inputUnit = MeasurementUnit.KG,
      transactionRef = "FIXED_TX_REF_1",
    )
    try {
      inventoryRepo.recordStockIn(
        rawMaterialId = butterId,
        inputQuantityText = "2",
        inputUnit = MeasurementUnit.KG,
        transactionRef = "FIXED_TX_REF_1",
      )
      fail("Expected SQLiteConstraintException on duplicate transaction_ref")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }
    assertEquals(2_000_000L, inventoryRepo.getRawMaterialOnHandBase(butterId))

    // 5. ViewModel sheet double-tap protection & error surfacing
    val detailVm = RawMaterialDetailViewModel(butterId, inventoryRepo, supplierRepo)
    withTimeout(5_000) { detailVm.uiState.first { !it.isLoading } }
    detailVm.openMovementSheet(MovementSheetMode.SUPPLIER_RETURN)
    detailVm.onDraftQuantityChange("4")
    detailVm.submitMovement()
    val rejectedState =
      withTimeout(5_000) {
        detailVm.uiState.first { it.movementDraft.generalError != null }
      }
    assertTrue(rejectedState.movementDraft.generalError!!.contains("2 kg"))
    assertFalse(rejectedState.movementDraft.isSubmitting)
    assertEquals(2_000_000L, inventoryRepo.getRawMaterialOnHandBase(butterId))
  }

  @Test
  fun m4_t5_supplierValidationAndArchivedSupplierPreservation() = runBlocking {
    val activeSupplierId = supplierRepo.createSupplier(name = "Active Supply", phone = "012-333 4444")
    val archivedSupplierId =
      supplierRepo.createSupplier(name = "Archived Supply", phone = "012-555 6666")
    supplierRepo.archiveSupplier(archivedSupplierId)

    // Creating a raw material with archived default supplier is rejected
    try {
      inventoryRepo.createRawMaterial(
        name = "Sugar",
        displayUnit = MeasurementUnit.KG,
        reorderThresholdBase = 1_000_000L,
        referenceCostSen = 300L,
        referenceQtyBase = 1_000_000L,
        defaultSupplierId = archivedSupplierId,
      )
      fail("Expected archived supplier to be rejected as defaultSupplierId")
    } catch (e: RawMaterialValidationException) {
      assertEquals(RawMaterialValidationField.SUPPLIER, e.field)
    }

    // Create material with active supplier, then archive the supplier -> link remains preserved
    val sugarId =
      inventoryRepo.createRawMaterial(
        name = "Sugar",
        displayUnit = MeasurementUnit.KG,
        reorderThresholdBase = 1_000_000L,
        referenceCostSen = 300L,
        referenceQtyBase = 1_000_000L,
        defaultSupplierId = activeSupplierId,
      )
    supplierRepo.archiveSupplier(activeSupplierId)
    assertEquals(activeSupplierId, inventoryRepo.getRawMaterialById(sugarId)!!.defaultSupplierId)

    // FormViewModel retains legacy archived label when editing unrelated fields
    val formVm = RawMaterialFormViewModel(sugarId, inventoryRepo, supplierRepo)
    val loaded = withTimeout(5_000) { formVm.uiState.first { !it.isLoading } }
    assertEquals("Active Supply (Archived)", loaded.preservedLegacySupplierLabel)
    formVm.onNameChange("Castor Sugar")
    formVm.onSaveClicked()
    val saved = withTimeout(5_000) { formVm.uiState.first { it.savedMaterialId != null } }
    assertEquals(sugarId, saved.savedMaterialId)
    assertEquals("Castor Sugar", inventoryRepo.getRawMaterialById(sugarId)!!.name)
    assertEquals(activeSupplierId, inventoryRepo.getRawMaterialById(sugarId)!!.defaultSupplierId)
  }

  @Test
  fun m4_t6_schemaV4PreservedMigrationPreservesRawMaterialsAndPhase1PathsRemainUnguarded() =
    runBlocking {
      // 1. Verify schema stays strictly v4 with all 33 triggers and zero negative-stock SQLite triggers
      assertEquals(4, DatabaseMigrations.CURRENT_VERSION)
      assertEquals(33, DatabaseConstraintsCallback.REQUIRED_TRIGGER_NAMES.size)
      val schemaV4Stream =
        requireNotNull(
          javaClass.classLoader?.getResourceAsStream(
            "com.example.data.local.KekBatikDatabase/4.json"
          )
        )
      val schemaV4Json =
        Json.parseToJsonElement(schemaV4Stream.bufferedReader().use { it.readText() }).jsonObject
      val schemaV4Db = schemaV4Json.getValue("database").jsonObject
      assertEquals(4, schemaV4Db.getValue("version").jsonPrimitive.content.toInt())
      assertEquals(18, schemaV4Db.getValue("entities").jsonArray.size)

      // 2. Verify Phase 1 boundary: recordRawMaterialWastage on 0-stock material still succeeds
      val zeroStockButterId =
        inventoryRepo.createRawMaterial(
          name = "Zero Stock Butter",
          displayUnit = MeasurementUnit.KG,
          reorderThresholdBase = 500_000L,
          referenceCostSen = 3_500L,
          referenceQtyBase = 1_000_000L,
        )
      val wastageId =
        inventoryRepo.recordRawMaterialWastage(
          rawMaterialId = zeroStockButterId,
          inputQuantityText = "200",
          inputUnit = MeasurementUnit.G,
          estimatedLossSen = 700L,
          reason = "Spoiled sample",
        )
      assertTrue(wastageId > 0L)
      assertEquals(-200_000L, inventoryRepo.getRawMaterialOnHandBase(zeroStockButterId))

      // Verify Module 5 Stage B ProductionRepository.completeBatch enforces atomic stock check
      // (while Phase 1 standalone recordRawMaterialWastage boundary above remains preserved)
      val productId = productRepo.createProduct("Kek Batik")
      val variantId = productRepo.createVariant(productId, "Medium", 2_500L)
      val recipeId =
        recipeRepo.createRecipeWithInitialVersion(
          productVariantId = variantId,
          name = "Standard Batik",
          description = null,
          yieldUnits = 5,
          yieldWeightGrams = null,
          instructions = null,
          items = listOf(RecipeIngredientDraft(zeroStockButterId, 100_000L, MeasurementUnit.G)),
        )
      val versionId = db.recipeDao().getCurrentVersionWithItems(recipeId)!!.version.id
      val batchId =
        productionRepo.createBatch(
          batchCode = "B-PHASE1-TEST",
          productVariantId = variantId,
          recipeVersionId = versionId,
          productionMethod = ProductionMethod.READY_STOCK,
          orderId = null,
          plannedUnits = 5,
        )
      try {
        productionRepo.completeBatch(batchId = batchId, actualUnitsProduced = 5)
        fail("Expected Module 5 Stage B stock validation to reject insufficient stock on completeBatch")
      } catch (_: InsufficientStockException) {
        // Expected under Module 5 Stage B atomic stock validation
      }
      assertTrue(batchId > 0L)
      assertEquals(-200_000L, inventoryRepo.getRawMaterialOnHandBase(zeroStockButterId))

      // 3. Genuine v3 -> v4 migration preserves raw_materials + stock_movements & allows Module 4 operations afterward
      val dbName = "m4_migration_v3_v4_raw_material_test.db"
      context.deleteDatabase(dbName)
      val dbFile: File = context.getDatabasePath(dbName)
      dbFile.parentFile?.mkdirs()

      val schemaV3Stream =
        requireNotNull(
          javaClass.classLoader?.getResourceAsStream(
            "com.example.data.local.KekBatikDatabase/3.json"
          )
        )
      val schemaV3Db =
        Json.parseToJsonElement(schemaV3Stream.bufferedReader().use { it.readText() })
          .jsonObject
          .getValue("database")
          .jsonObject

      val v3Sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
      try {
        v3Sqlite.execSQL("PRAGMA foreign_keys = ON")
        schemaV3Db.getValue("entities").jsonArray.forEach { entityElem ->
          val entityObj = entityElem.jsonObject
          val tableName = entityObj.getValue("tableName").jsonPrimitive.content
          v3Sqlite.execSQL(
            entityObj.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", tableName)
          )
          entityObj.getValue("indices").jsonArray.forEach { idxElem ->
            v3Sqlite.execSQL(
              idxElem.jsonObject
                .getValue("createSql")
                .jsonPrimitive
                .content
                .replace("\${TABLE_NAME}", tableName)
            )
          }
        }
        v3Sqlite.version = 3
        v3Sqlite.execSQL(
          """
          INSERT INTO suppliers (id, name, contact_person, phone, address, notes, is_active, created_at, updated_at)
          VALUES (1, 'Harmoni MY', 'Hafiz', '012-345 6789', 'KL', NULL, 1, 1000, 1000)
          """.trimIndent()
        )
        v3Sqlite.execSQL(
          """
          INSERT INTO raw_materials (
            id, name, category, dimension, display_unit, reorder_threshold_base,
            reference_cost_sen, reference_qty_base, default_supplier_id, is_active, created_at, updated_at
          )
          VALUES (50, 'Milo Powder', 'Beverage', 'MASS', 'KG', 2000000, 3200, 1000000, 1, 1, 1000, 1000)
          """.trimIndent()
        )
        v3Sqlite.execSQL(
          """
          INSERT INTO stock_movements (
            id, raw_material_id, transaction_ref, movement_type, quantity_delta_base,
            input_quantity_display, input_unit, total_cost_sen, source_type, source_id, notes, created_at
          )
          VALUES (500, 50, 'MIG_IN_50', 'PURCHASE_IN', 5000000, '5 kg', 'KG', 16000, 'SUPPLIER_PURCHASE', 1, 'Legacy stock', 1100)
          """.trimIndent()
        )
      } finally {
        v3Sqlite.close()
      }

      var migratedDb: KekBatikDatabase? = null
      try {
        migratedDb =
          Room.databaseBuilder(context.applicationContext, KekBatikDatabase::class.java, dbName)
            .addCallback(DatabaseConstraintsCallback())
            .addMigrations(*DatabaseMigrations.ALL)
            .allowMainThreadQueries()
            .build()
        val migratedRepo = InventoryRepository(migratedDb, migratedDb.inventoryDao())
        assertEquals(4, migratedDb.openHelper.writableDatabase.version)
        assertEquals(5_000_000L, migratedRepo.getRawMaterialOnHandBase(50L))
        migratedRepo.recordSupplierReturn(
          rawMaterialId = 50L,
          inputQuantityText = "1",
          inputUnit = MeasurementUnit.KG,
          supplierId = 1L,
          notes = "Post-migration return",
        )
        assertEquals(4_000_000L, migratedRepo.getRawMaterialOnHandBase(50L))
      } finally {
        migratedDb?.close()
        context.deleteDatabase(dbName)
      }
    }

  @Test
  fun m4_t7_inventoryViewModelSearchFilterSortAndReadOnlyPreviews() = runBlocking {
    val supplierId = supplierRepo.createSupplier(name = "Seri Bakery Mart", phone = "012-222 3333")
    val butterId =
      inventoryRepo.createRawMaterial(
        name = "Pure Butter",
        displayUnit = MeasurementUnit.KG,
        reorderThresholdBase = 2_000_000L,
        referenceCostSen = 3_500L,
        referenceQtyBase = 1_000_000L,
        category = "Dairy",
        defaultSupplierId = supplierId,
        nowEpochMs = 1_000L,
      )
    val milkId =
      inventoryRepo.createRawMaterial(
        name = "Condensed Milk",
        displayUnit = MeasurementUnit.L,
        reorderThresholdBase = 2_000_000L,
        referenceCostSen = 900L,
        referenceQtyBase = 1_000_000L,
        category = "Dairy",
        nowEpochMs = 2_000L,
      )
    val archivedCocoaId =
      inventoryRepo.createRawMaterial(
        name = "Old Cocoa",
        displayUnit = MeasurementUnit.KG,
        reorderThresholdBase = 1_000_000L,
        referenceCostSen = 2_000L,
        referenceQtyBase = 1_000_000L,
        nowEpochMs = 3_000L,
      )
    inventoryRepo.archiveRawMaterial(archivedCocoaId, nowEpochMs = 3_500L)

    // Butter: 5 kg (HEALTHY); Milk: 1 L <= 2 L threshold (LOW_STOCK); Old Cocoa: archived
    inventoryRepo.recordStockIn(butterId, "5", MeasurementUnit.KG, nowEpochMs = 1_100L)
    inventoryRepo.recordStockIn(milkId, "1", MeasurementUnit.L, nowEpochMs = 2_100L)

    val vm = InventoryViewModel(inventoryRepo)
    val initial = withTimeout(5_000) { vm.uiState.first { !it.isLoading } }
    assertEquals(2, initial.activeRawMaterialCount)
    assertEquals(1, initial.archivedRawMaterialCount)
    assertEquals(1, initial.lowStockCount)
    assertEquals(0, initial.outOfStockCount)
    assertEquals(listOf("Condensed Milk", "Pure Butter"), initial.rawMaterials.map { it.projection.name })
    assertEquals(RawMaterialStockStatus.LOW_STOCK, initial.rawMaterials[0].stockStatus)
    assertEquals(RawMaterialStockStatus.HEALTHY, initial.rawMaterials[1].stockStatus)

    // Search by supplier name finds Butter
    vm.onSearchQueryChange("Seri Bakery")
    val bySupplier =
      withTimeout(5_000) { vm.uiState.first { it.searchQuery == "Seri Bakery" } }
    assertEquals(listOf(butterId), bySupplier.rawMaterials.map { it.projection.rawMaterialId })
    vm.onSearchQueryChange("")

    // Dimension filter (VOLUME) shows Condensed Milk only
    vm.onDimensionFilterChange(UnitDimension.VOLUME)
    val volumeOnly =
      withTimeout(5_000) { vm.uiState.first { it.dimensionFilter == UnitDimension.VOLUME } }
    assertEquals(listOf(milkId), volumeOnly.rawMaterials.map { it.projection.rawMaterialId })
    vm.onDimensionFilterChange(null)

    // Archived filter shows Old Cocoa
    vm.onStatusFilterChange(RawMaterialStatusFilter.ARCHIVED)
    val archivedState =
      withTimeout(5_000) { vm.uiState.first { it.statusFilter == RawMaterialStatusFilter.ARCHIVED } }
    assertEquals(listOf(archivedCocoaId), archivedState.rawMaterials.map { it.projection.rawMaterialId })

    // All + RECENTLY_UPDATED sorts descending
    vm.onStatusFilterChange(RawMaterialStatusFilter.ALL)
    vm.onSortOptionChange(RawMaterialSortOption.RECENTLY_UPDATED)
    val sortedRecent =
      withTimeout(5_000) {
        vm.uiState.first {
          it.statusFilter == RawMaterialStatusFilter.ALL &&
            it.sortOption == RawMaterialSortOption.RECENTLY_UPDATED
        }
      }
    assertEquals(listOf(archivedCocoaId, milkId, butterId), sortedRecent.rawMaterials.map { it.projection.rawMaterialId })
  }
}
