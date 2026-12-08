package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DatabaseConstraintsCallback
import com.example.data.local.DatabaseMigrations
import com.example.data.local.KekBatikDatabase
import com.example.data.local.entity.RawMaterialEntity
import com.example.data.local.entity.SupplierEntity
import com.example.data.repository.InventoryRepository
import com.example.data.repository.SupplierRepository
import com.example.data.storage.WhatsAppTemplatePreferences
import com.example.di.AppContainer
import com.example.domain.model.MeasurementUnit
import com.example.domain.util.CountrySelection
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.util.WhatsAppLinkBuilder
import com.example.domain.validation.SupplierValidationException
import com.example.ui.util.ContactIntentLauncher
import com.example.ui.util.ContactIntentResult
import com.example.ui.util.WhatsAppLaunchResult
import com.example.ui.util.WhatsAppLauncher
import com.example.ui.viewmodel.SupplierDetailViewModel
import com.example.ui.viewmodel.SupplierFormViewModel
import com.example.ui.viewmodel.SupplierSortOption
import com.example.ui.viewmodel.SupplierStatusFilter
import com.example.ui.viewmodel.SuppliersViewModel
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SupplierModuleRobolectricTest {

  private lateinit var context: Context
  private lateinit var db: KekBatikDatabase
  private lateinit var supplierRepo: SupplierRepository
  private lateinit var inventoryRepo: InventoryRepository
  private lateinit var templatePrefs: WhatsAppTemplatePreferences

  @OptIn(ExperimentalCoroutinesApi::class)
  @Before
  fun setUp() {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    context = ApplicationProvider.getApplicationContext()
    db = KekBatikDatabase.buildInMemoryDatabase(context, allowMainThreadQueries = true)
    supplierRepo = SupplierRepository(db.supplierDao())
    inventoryRepo =
      InventoryRepository(
        database = db,
        inventoryDao = db.inventoryDao(),
        productDao = db.productDao(),
        productionDao = db.productionDao(),
      )
    templatePrefs = WhatsAppTemplatePreferences(context)
    templatePrefs.resetSupplierToDefault()
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @After
  fun tearDown() {
    db.close()
    Dispatchers.resetMain()
  }

  @Test
  fun t1_supplierCrudOptionalFieldsTimestampsArchiveAndRestore() = runBlocking {
    val createdId =
      supplierRepo.createSupplier(
        name = "  Harmoni Baking Supply  ",
        phone = "012-345 6789",
        primaryCountry = CountrySelection.Supported(PhoneNumberNormalizer.MALAYSIA),
        contactPerson = "  Encik Hafiz  ",
        whatsappPhone = "019-222 3333",
        whatsappCountry = CountrySelection.Supported(PhoneNumberNormalizer.MALAYSIA),
        email = "  sales@harmoni.com.my  ",
        address = "  88 Jalan Industri, Shah Alam  ",
        notes = "  Deliveries every Tuesday  ",
      )
    val created = supplierRepo.getById(createdId)!!
    assertEquals("Harmoni Baking Supply", created.name)
    assertEquals("Encik Hafiz", created.contactPerson)
    assertEquals("+60123456789", created.phone)
    assertEquals("+60192223333", created.whatsappPhone)
    assertEquals("sales@harmoni.com.my", created.email)
    assertEquals("88 Jalan Industri, Shah Alam", created.address)
    assertEquals("Deliveries every Tuesday", created.notes)
    assertTrue(created.isActive)
    assertTrue(created.createdAt > 0L)
    assertEquals(created.createdAt, created.updatedAt)

    Thread.sleep(5L)

    // Update profile, set independent UK WhatsApp, and clear optional fields
    supplierRepo.updateSupplier(
      supplierId = createdId,
      name = "Harmoni Ingredient Sdn Bhd",
      phone = "012-345 6789",
      primaryCountry = CountrySelection.Supported(PhoneNumberNormalizer.MALAYSIA),
      contactPerson = "   ",
      whatsappPhone = "07700 900077",
      whatsappCountry = CountrySelection.Supported(PhoneNumberNormalizer.UNITED_KINGDOM),
      email = "",
      address = "   ",
      notes = "",
    )
    val updated = supplierRepo.getById(createdId)!!
    assertEquals("Harmoni Ingredient Sdn Bhd", updated.name)
    assertNull(updated.contactPerson)
    assertEquals("+60123456789", updated.phone)
    assertEquals("+447700900077", updated.whatsappPhone)
    assertNull(updated.email)
    assertNull(updated.address)
    assertNull(updated.notes)
    assertEquals(created.createdAt, updated.createdAt)
    assertTrue(updated.updatedAt >= created.updatedAt)

    // Archive and restore
    supplierRepo.archiveSupplier(createdId)
    assertFalse(supplierRepo.getById(createdId)!!.isActive)
    assertEquals(1, supplierRepo.observeArchivedCount().first())

    supplierRepo.restoreSupplier(createdId)
    assertTrue(supplierRepo.getById(createdId)!!.isActive)
    assertEquals(0, supplierRepo.observeArchivedCount().first())
  }

  @Test
  fun t2_applicationValidationAndSafeSqliteTriggersEnforceIntegrity() = runBlocking {
    val invalidRepoCalls =
      listOf<suspend () -> Unit>(
        { supplierRepo.createSupplier(name = "  ", phone = "0123456789") },
        { supplierRepo.createSupplier(name = "Test", phone = "   ") },
        { supplierRepo.createSupplier(name = "Test", phone = "+60ABC123") },
        { supplierRepo.createSupplier(name = "Test", phone = "+600123456789") },
        { supplierRepo.createSupplier(name = "Test", phone = "012345") },
        { supplierRepo.createSupplier(name = "Test", phone = "+6012345") },
        { supplierRepo.createSupplier(name = "Test", phone = "+123456") },
        {
          supplierRepo.createSupplier(
            name = "Test",
            phone = "0123456789",
            primaryCountry = CountrySelection.OtherInternational,
          )
        },
        {
          supplierRepo.createSupplier(
            name = "Test",
            phone = "0123456789",
            whatsappPhone = "+600123456789",
          )
        },
        {
          supplierRepo.createSupplier(
            name = "Test",
            phone = "0123456789",
            email = "invalid-email@",
          )
        },
      )
    invalidRepoCalls.forEachIndexed { idx, block ->
      try {
        block()
        fail("Expected SupplierValidationException for invalid repository call #$idx")
      } catch (_: SupplierValidationException) {
        // Expected
      }
    }

    // Safe structural SQLite triggers reject blank name, NULL/blank phone on new rows, and blank optional fields
    val invalidInsertEntities =
      listOf(
        SupplierEntity(name = "No Phone", phone = null, createdAt = 1L, updatedAt = 1L),
        SupplierEntity(name = "Blank Phone", phone = "   ", createdAt = 1L, updatedAt = 1L),
        SupplierEntity(name = "   ", phone = "+60123456789", createdAt = 1L, updatedAt = 1L),
        SupplierEntity(
          name = "Blank WA",
          phone = "+60123456789",
          whatsappPhone = "   ",
          createdAt = 1L,
          updatedAt = 1L,
        ),
        SupplierEntity(
          name = "Blank Email",
          phone = "+60123456789",
          email = "  ",
          createdAt = 1L,
          updatedAt = 1L,
        ),
      )
    invalidInsertEntities.forEach { bad ->
      try {
        db.supplierDao().insert(bad)
        fail("Expected SQLite trigger rejection on INSERT for ${bad.name}")
      } catch (_: SQLiteConstraintException) {
        // Expected
      }
    }

    // Valid supplier can be created, then invalid structural SQL UPDATE fails trigger
    val validId = supplierRepo.createSupplier(name = "Cahaya Cocoa", phone = "+60123456789")
    val sqlite = db.openHelper.writableDatabase
    val invalidUpdates =
      listOf(
        "UPDATE suppliers SET name = '   ' WHERE id = $validId",
        "UPDATE suppliers SET phone = NULL WHERE id = $validId",
        "UPDATE suppliers SET phone = '   ' WHERE id = $validId",
        "UPDATE suppliers SET whatsapp_phone = '  ' WHERE id = $validId",
        "UPDATE suppliers SET email = '' WHERE id = $validId",
      )
    invalidUpdates.forEach { sql ->
      try {
        sqlite.execSQL(sql)
        fail("Expected SQLite BEFORE UPDATE trigger rejection for: $sql")
      } catch (_: SQLiteConstraintException) {
        // Expected
      }
    }
  }

  @Test
  fun t3_legacyNullAndInvalidPhoneAllowArchiveRestoreAndBlockTransactionSelection() =
    runBlocking {
      val sqlite = db.openHelper.writableDatabase
      // Simulate migrated legacy rows directly (bypassing INSERT trigger via temporary trigger drop or v3 migration path)
      sqlite.execSQL("DROP TRIGGER IF EXISTS trg_suppliers_validate_ins")
      sqlite.execSQL(
        """
        INSERT INTO suppliers (id, name, contact_person, phone, whatsapp_phone, email, address, notes, is_active, created_at, updated_at)
        VALUES
          (10, 'Legacy Null Supplier', NULL, NULL, NULL, NULL, 'Old KL', NULL, 1, 1000, 1000),
          (11, 'Legacy Bad Phone Supplier', 'Encik Ali', 'call office', NULL, NULL, NULL, NULL, 1, 1100, 1100)
        """.trimIndent()
      )
      DatabaseConstraintsCallback.recreateTriggersOnly(sqlite)

      val validActiveId =
        supplierRepo.createSupplier(name = "Valid Active Supplier", phone = "012-777 8888")

      // Legacy incomplete records excluded from selectable active suppliers for new transactions
      val selectableIds = supplierRepo.observeSelectableActiveSuppliers().first().map { it.id }
      assertEquals(listOf(validActiveId), selectableIds)

      // Legacy NULL and invalid phone records STILL support archive & restore cleanly
      supplierRepo.archiveSupplier(10L)
      assertFalse(supplierRepo.getById(10L)!!.isActive)
      supplierRepo.restoreSupplier(10L)
      assertTrue(supplierRepo.getById(10L)!!.isActive)

      supplierRepo.archiveSupplier(11L)
      assertFalse(supplierRepo.getById(11L)!!.isActive)
      supplierRepo.restoreSupplier(11L)
      assertTrue(supplierRepo.getById(11L)!!.isActive)

      // Linking raw_materials.default_supplier_id to archived or blank-phone supplier is blocked by trigger
      try {
        sqlite.execSQL(
          """
          INSERT INTO raw_materials (
            name, category, dimension, display_unit, reorder_threshold_base,
            reference_cost_sen, reference_qty_base, default_supplier_id, is_active, created_at, updated_at
          )
          VALUES ('Butter', 'Dairy', 'MASS', 'KG', 1000, 3500, 1000, 10, 1, 2000, 2000)
          """.trimIndent()
        )
        fail("Expected trg_raw_materials_validate_ins to reject NULL-phone supplier 10")
      } catch (_: SQLiteConstraintException) {
        // Expected
      }

      // Editing profile of legacy NULL row without providing a valid E.164 phone fails trigger & validator
      try {
        sqlite.execSQL("UPDATE suppliers SET name = 'Edited Without Phone' WHERE id = 10")
        fail("Expected trg_suppliers_validate_upd to block profile edit on NULL-phone row")
      } catch (_: SQLiteConstraintException) {
        // Expected
      }
      try {
        supplierRepo.updateSupplier(supplierId = 10L, name = "Edited", phone = "call office")
        fail("Expected SupplierValidator to reject invalid phone on edit")
      } catch (_: SupplierValidationException) {
        // Expected
      }
    }

  @Test
  fun t4_formViewModelWhatsAppAutoCopyManualIndependenceAndBlankNullableSave() = runBlocking {
    val formVm = SupplierFormViewModel(supplierId = null, supplierRepository = supplierRepo)

    // Typing primary phone auto-copies into WhatsApp
    formVm.onPrimaryPhoneChange("012-345 6789")
    assertEquals("012-345 6789", formVm.uiState.value.whatsappPhoneInput)
    assertFalse(formVm.uiState.value.isWhatsAppManuallyEdited)

    // Changing primary country before manual edit updates WhatsApp country too
    formVm.onPrimaryCountryChange(CountrySelection.Supported(PhoneNumberNormalizer.SINGAPORE))
    assertEquals(
      CountrySelection.Supported(PhoneNumberNormalizer.SINGAPORE),
      formVm.uiState.value.whatsappCountry,
    )

    // Manually clearing WhatsApp latches independence -> primary edits must NOT refill it
    formVm.onWhatsAppPhoneChange("")
    assertTrue(formVm.uiState.value.isWhatsAppManuallyEdited)
    formVm.onPrimaryCountryChange(CountrySelection.Supported(PhoneNumberNormalizer.MALAYSIA))
    formVm.onPrimaryPhoneChange("019-999 8888")
    assertEquals("", formVm.uiState.value.whatsappPhoneInput)

    // Save persists whatsappPhone = null when left empty
    formVm.onNameChange("Pembekal Utama")
    formVm.onEmailChange("orders@utama.my")
    formVm.onSaveClicked()
    val savedId =
      withTimeout(5_000) { formVm.uiState.first { it.savedSupplierId != null } }.savedSupplierId!!
    val saved = supplierRepo.getById(savedId)!!
    assertEquals("+60199998888", saved.phone)
    assertNull(saved.whatsappPhone)
    assertEquals("orders@utama.my", saved.email)

    // Independent manual WhatsApp edit also stays immune to later primary edits
    val formVm2 = SupplierFormViewModel(supplierId = null, supplierRepository = supplierRepo)
    formVm2.onNameChange("Pembekal Kedua")
    formVm2.onPrimaryPhoneChange("012-111 2222")
    formVm2.onWhatsAppCountryChange(CountrySelection.Supported(PhoneNumberNormalizer.UNITED_KINGDOM))
    formVm2.onWhatsAppPhoneChange("07700 900077")
    formVm2.onPrimaryPhoneChange("012-333 4444")
    assertEquals("07700 900077", formVm2.uiState.value.whatsappPhoneInput)

    // Sync restores auto-copy
    formVm2.syncWhatsAppWithPrimary()
    assertFalse(formVm2.uiState.value.isWhatsAppManuallyEdited)
    assertEquals("012-333 4444", formVm2.uiState.value.whatsappPhoneInput)
  }

  @Test
  fun t5_searchByNameContactPersonPhoneFilterSortAndDuplicateDialog() = runBlocking {
    val idZara =
      supplierRepo.createSupplier(
        name = "Zara Packaging",
        phone = "012-111 2222",
        contactPerson = "Encik Daniel",
        whatsappPhone = "019-555 6666",
        email = "zara@pack.my",
      )
    Thread.sleep(5L)
    val idAmir =
      supplierRepo.createSupplier(
        name = "Amir Dairy Supply",
        phone = "+65 9123 4567",
        contactPerson = "Puan Mei Ling",
      )
    Thread.sleep(5L)
    val idBala =
      supplierRepo.createSupplier(
        name = "Bala Cocoa Trading",
        phone = "013-888 9999",
      )
    supplierRepo.archiveSupplier(idBala)

    val listVm = SuppliersViewModel(supplierRepo, templatePrefs)
    val initial = withTimeout(5_000) { listVm.uiState.first { !it.isLoading } }
    assertEquals(2, initial.activeSupplierCount)
    assertEquals(1, initial.archivedSupplierCount)
    assertEquals(listOf("Amir Dairy Supply", "Zara Packaging"), initial.items.map { it.supplier.name })

    // Sort by RECENTLY_UPDATED
    listVm.onSortOptionChange(SupplierSortOption.RECENTLY_UPDATED)
    val byRecent =
      withTimeout(5_000) {
        listVm.uiState.first { !it.isLoading && it.sortOption == SupplierSortOption.RECENTLY_UPDATED }
      }
    assertEquals(listOf(idAmir, idZara), byRecent.items.map { it.supplier.id })

    // Filter ARCHIVED -> Bala
    listVm.onStatusFilterChange(SupplierStatusFilter.ARCHIVED)
    val archivedState =
      withTimeout(5_000) {
        listVm.uiState.first { !it.isLoading && it.statusFilter == SupplierStatusFilter.ARCHIVED }
      }
    assertEquals(listOf(idBala), archivedState.items.map { it.supplier.id })

    // Search by contact person ("Mei Ling")
    listVm.onStatusFilterChange(SupplierStatusFilter.ALL)
    listVm.onSearchQueryChange("Mei Ling")
    val contactSearch =
      withTimeout(5_000) {
        listVm.uiState.first {
          !it.isLoading && it.statusFilter == SupplierStatusFilter.ALL && it.searchQuery == "Mei Ling"
        }
      }
    assertEquals(listOf(idAmir), contactSearch.items.map { it.supplier.id })

    // Search by phone digits ("0195556666") matches Zara's WhatsApp
    listVm.onSearchQueryChange("0195556666")
    val phoneSearch =
      withTimeout(5_000) { listVm.uiState.first { !it.isLoading && it.searchQuery == "0195556666" } }
    assertEquals(listOf(idZara), phoneSearch.items.map { it.supplier.id })

    // Duplicate check triggers warning dialog -> Save Anyway creates separate row
    val dupFormVm = SupplierFormViewModel(supplierId = null, supplierRepository = supplierRepo)
    dupFormVm.onNameChange("Zara Branch 2")
    dupFormVm.onPrimaryPhoneChange("012-111 2222")
    dupFormVm.onSaveClicked()
    val warned = withTimeout(5_000) { dupFormVm.uiState.first { it.duplicateMatches.isNotEmpty() } }
    assertEquals(idZara, warned.duplicateMatches.first().supplier.id)

    dupFormVm.confirmSaveDespiteDuplicates()
    val secondId =
      withTimeout(5_000) { dupFormVm.uiState.first { it.savedSupplierId != null } }.savedSupplierId!!
    assertTrue(secondId != idZara)
    assertEquals(4, supplierRepo.observeAllSuppliers().first().size)
  }

  @Test
  fun t6_whatsAppTemplateDialerAndEmailIntentLauncherBehavior() = runBlocking {
    // Supplier template is independent of customer template
    assertEquals(
      WhatsAppLinkBuilder.DEFAULT_SUPPLIER_MESSAGE_TEMPLATE,
      templatePrefs.getSupplierDefaultTemplate(),
    )
    templatePrefs.saveDefaultTemplate("Customer only template")
    assertEquals(
      WhatsAppLinkBuilder.DEFAULT_SUPPLIER_MESSAGE_TEMPLATE,
      templatePrefs.getSupplierDefaultTemplate(),
    )

    val customSupplierTemplate = "Salam {name}, mohon sebut harga stok."
    templatePrefs.saveSupplierDefaultTemplate(customSupplierTemplate)
    assertEquals(customSupplierTemplate, WhatsAppTemplatePreferences(context).getSupplierDefaultTemplate())
    templatePrefs.resetSupplierToDefault()
    assertEquals(
      WhatsAppLinkBuilder.DEFAULT_SUPPLIER_MESSAGE_TEMPLATE,
      WhatsAppTemplatePreferences(context).getSupplierDefaultTemplate(),
    )

    // Supplier without WhatsApp number MUST NOT fall back silently to primary phone
    val noWaId =
      supplierRepo.createSupplier(
        name = "No WhatsApp Co",
        phone = "012-555 6666",
        whatsappPhone = null,
        email = "sales@nowa.my",
      )
    val detailVm = SupplierDetailViewModel(noWaId, supplierRepo, templatePrefs)
    val detailState = withTimeout(5_000) { detailVm.uiState.first { !it.isLoading } }
    assertTrue(detailState.hasValidPrimaryPhone)
    assertFalse(detailState.hasValidWhatsAppNumber)
    assertNull(detailState.whatsAppTargetE164)
    assertTrue(detailState.hasEmail)

    val shadowPm = shadowOf(context.packageManager)

    // Dialer & Email unavailable without registered app handlers
    assertEquals(
      ContactIntentResult.Unavailable,
      ContactIntentLauncher.openDialer(context, "+60125556666"),
    )
    assertEquals(
      ContactIntentResult.InvalidInput,
      ContactIntentLauncher.openDialer(context, "call office"),
    )
    assertEquals(
      ContactIntentResult.Unavailable,
      ContactIntentLauncher.openEmail(context, "sales@nowa.my"),
    )
    assertEquals(
      ContactIntentResult.InvalidInput,
      ContactIntentLauncher.openEmail(context, null),
    )

    // Register Dialer & Email ResolveInfo -> verify ACTION_DIAL & ACTION_SENDTO launch cleanly
    val dialUri = Uri.parse("tel:+60125556666")
    shadowPm.addResolveInfoForIntent(
      Intent(Intent.ACTION_DIAL, dialUri),
      ResolveInfo().apply {
        activityInfo = ActivityInfo().apply {
          packageName = "com.example.dialer"
          name = "DialerActivity"
        }
      },
    )
    val dialResult = ContactIntentLauncher.openDialer(context, "+60125556666")
    assertEquals(ContactIntentResult.Launched("tel:+60125556666"), dialResult)
    val dialStarted = shadowOf(context as android.app.Application).nextStartedActivity
    assertEquals(Intent.ACTION_DIAL, dialStarted.action)
    assertEquals("tel:+60125556666", dialStarted.dataString)

    val mailUri = Uri.fromParts("mailto", "sales@nowa.my", null)
    shadowPm.addResolveInfoForIntent(
      Intent(Intent.ACTION_SENDTO, mailUri),
      ResolveInfo().apply {
        activityInfo = ActivityInfo().apply {
          packageName = "com.example.mail"
          name = "ComposeActivity"
        }
      },
    )
    val emailResult = ContactIntentLauncher.openEmail(context, "sales@nowa.my")
    assertEquals(ContactIntentResult.Launched(mailUri.toString()), emailResult)
    val mailStarted = shadowOf(context as android.app.Application).nextStartedActivity
    assertEquals(Intent.ACTION_SENDTO, mailStarted.action)
    assertEquals(mailUri.toString(), mailStarted.dataString)

    // WhatsApp launcher test
    shadowPm.installPackage(PackageInfo().apply { packageName = WhatsAppLauncher.PACKAGE_WHATSAPP })
    val rendered =
      WhatsAppLinkBuilder.renderMessage(
        WhatsAppLinkBuilder.DEFAULT_SUPPLIER_MESSAGE_TEMPLATE,
        "Harmoni",
      )
    val waRes = WhatsAppLauncher.openChat(context, "+60125556666", rendered)
    assertTrue(waRes is WhatsAppLaunchResult.Launched)
  }

  @Test
  fun t7_linkedRawMaterialsObserveAndArchivePreservesHistoricalReferences() = runBlocking {
    val supplierId =
      supplierRepo.createSupplier(name = "Bakery Essentials", phone = "012-888 9999")
    val butterId =
      inventoryRepo.createRawMaterial(
        name = "Pure Butter",
        displayUnit = MeasurementUnit.KG,
        reorderThresholdBase = 2_000L,
        referenceCostSen = 4_200L,
        referenceQtyBase = 1_000L,
        category = "Dairy",
        defaultSupplierId = supplierId,
      )
    val legacyInactiveSugarId =
      db.inventoryDao().insertRawMaterial(
        RawMaterialEntity(
          name = "Brown Sugar",
          category = "Sweetener",
          dimension = MeasurementUnit.KG.dimension,
          displayUnit = MeasurementUnit.KG,
          reorderThresholdBase = 1_000L,
          referenceCostSen = 600L,
          referenceQtyBase = 1_000L,
          defaultSupplierId = supplierId,
          isActive = false,
          createdAt = 100L,
          updatedAt = 100L,
        )
      )

    val linkedBeforeArchive = supplierRepo.observeLinkedRawMaterials(supplierId).first()
    assertEquals(2, linkedBeforeArchive.size)
    // Sorted active first, then alphabetical
    assertEquals(butterId, linkedBeforeArchive[0].rawMaterialId)
    assertEquals("Pure Butter", linkedBeforeArchive[0].name)
    assertEquals("Dairy", linkedBeforeArchive[0].category)
    assertEquals(MeasurementUnit.KG, linkedBeforeArchive[0].displayUnit)
    assertTrue(linkedBeforeArchive[0].isActive)
    assertNull(linkedBeforeArchive[0].skuOrCode)

    assertEquals(legacyInactiveSugarId, linkedBeforeArchive[1].rawMaterialId)
    assertFalse(linkedBeforeArchive[1].isActive)

    // Archive supplier -> raw_materials.default_supplier_id remains completely intact
    supplierRepo.archiveSupplier(supplierId)
    val linkedAfterArchive = supplierRepo.observeLinkedRawMaterials(supplierId).first()
    assertEquals(2, linkedAfterArchive.size)
    assertEquals(supplierId, db.inventoryDao().getRawMaterialById(butterId)!!.defaultSupplierId)
    assertEquals(
      supplierId,
      db.inventoryDao().getRawMaterialById(legacyInactiveSugarId)!!.defaultSupplierId,
    )
  }

  @Test
  fun t8_diskBackedPersistenceSurvivesDatabaseCloseAndReopen() = runBlocking {
    val dbFile = context.getDatabasePath(KekBatikDatabase.DATABASE_NAME)
    context.deleteDatabase(KekBatikDatabase.DATABASE_NAME)
    val container1 = AppContainer(context)
    val createdId: Long
    try {
      createdId =
        container1.supplierRepository.createSupplier(
          name = "Persistent Supplier",
          phone = "012-900 1122",
          contactPerson = "Encik Farid",
          whatsappPhone = "019-900 3344",
          email = "farid@persistent.my",
          address = "Subang Jaya",
          notes = "COD available",
        )
      container1.whatsAppTemplatePreferences.saveSupplierDefaultTemplate(
        "Hi {name}, stok baru diperlukan."
      )
    } finally {
      container1.closeDatabase()
    }

    assertTrue(dbFile.exists())

    val container2 = AppContainer(context)
    try {
      val reloaded = container2.supplierRepository.getById(createdId)!!
      assertEquals("Persistent Supplier", reloaded.name)
      assertEquals("Encik Farid", reloaded.contactPerson)
      assertEquals("+60129001122", reloaded.phone)
      assertEquals("+60199003344", reloaded.whatsappPhone)
      assertEquals("farid@persistent.my", reloaded.email)
      assertEquals("Subang Jaya", reloaded.address)
      assertEquals("COD available", reloaded.notes)
      assertEquals(
        "Hi {name}, stok baru diperlukan.",
        container2.whatsAppTemplatePreferences.getSupplierDefaultTemplate(),
      )
    } finally {
      container2.closeDatabase()
      context.deleteDatabase(KekBatikDatabase.DATABASE_NAME)
    }
  }

  @Test
  fun t9_genuineRoomMigrationV3ToV4ValidatesTableInfoPreservesLegacyDataAndRawMaterials() =
    runBlocking {
      val dbName = "genuine_migration_v3_to_v4_test.db"
      context.deleteDatabase(dbName)
      val dbFile: File = context.getDatabasePath(dbName)
      dbFile.parentFile?.mkdirs()

      // 1. Verify exported Room schemas 1.json..4.json are present and inspect 3.json
      listOf("1.json", "2.json", "3.json", "4.json").forEach { schemaFile ->
        val stream =
          javaClass.classLoader?.getResourceAsStream(
            "com.example.data.local.KekBatikDatabase/$schemaFile"
          )
        assertNotNull("Missing exported Room schema $schemaFile in test resources", stream)
        stream?.close()
      }
      val schemaV3Stream =
        requireNotNull(
          javaClass.classLoader?.getResourceAsStream(
            "com.example.data.local.KekBatikDatabase/3.json"
          )
        )
      val schemaV3Json =
        Json.parseToJsonElement(schemaV3Stream.bufferedReader().use { it.readText() }).jsonObject
      val schemaV3Db = schemaV3Json.getValue("database").jsonObject
      assertEquals(3, schemaV3Db.getValue("version").jsonPrimitive.content.toInt())
      val v3SuppliersTable =
        schemaV3Db
          .getValue("entities")
          .jsonArray
          .first { it.jsonObject.getValue("tableName").jsonPrimitive.content == "suppliers" }
          .jsonObject
      val v3SupplierColumns =
        v3SuppliersTable
          .getValue("fields")
          .jsonArray
          .map { it.jsonObject.getValue("columnName").jsonPrimitive.content }
      assertFalse("Schema v3 must not contain whatsapp_phone", "whatsapp_phone" in v3SupplierColumns)
      assertFalse("Schema v3 must not contain email", "email" in v3SupplierColumns)

      // 2. Build an authentic SQLite v3 database from 3.json
      val v3Sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
      try {
        v3Sqlite.execSQL("PRAGMA foreign_keys = ON")
        schemaV3Db.getValue("entities").jsonArray.forEach { entityElem ->
          val entityObj = entityElem.jsonObject
          val tableName = entityObj.getValue("tableName").jsonPrimitive.content
          val createSql =
            entityObj.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", tableName)
          v3Sqlite.execSQL(createSql)
          entityObj.getValue("indices").jsonArray.forEach { idxElem ->
            val createIndexSql =
              idxElem.jsonObject
                .getValue("createSql")
                .jsonPrimitive
                .content
                .replace("\${TABLE_NAME}", tableName)
            v3Sqlite.execSQL(createIndexSql)
          }
        }
        schemaV3Db.getValue("setupQueries").jsonArray.forEach { setupQuery ->
          v3Sqlite.execSQL(setupQuery.jsonPrimitive.content)
        }
        v3Sqlite.version = 3
        assertEquals(3, v3Sqlite.version)

        // 3. Seed legacy suppliers (valid, invalid, and NULL phones) + linked raw_materials
        v3Sqlite.execSQL(
          """
          INSERT INTO suppliers (id, name, contact_person, phone, address, notes, is_active, created_at, updated_at)
          VALUES
            (1, 'Harmoni MY', 'En. Hafiz', '012-345 6789', 'KL', 'Valid MY', 1, 1000, 1050),
            (2, 'Merlion SG', 'Ms. Tan', '+65 9123 4567', 'JB', NULL, 1, 1100, 1150),
            (3, 'Legacy Null Supplier', NULL, NULL, 'Penang', 'No phone in v3', 1, 1200, 1250),
            (4, 'Legacy Call Office', 'Reception', 'call office', NULL, 'Invalid text', 1, 1300, 1350),
            (5, 'Legacy Bad Chars', NULL, '+60ABC123', NULL, NULL, 1, 1400, 1450),
            (6, 'Legacy Trunk Zero', NULL, '+600123456789', NULL, NULL, 1, 1500, 1550),
            (7, 'Legacy Ambiguous', NULL, '91234567', NULL, NULL, 0, 1600, 1650)
          """.trimIndent()
        )
        v3Sqlite.execSQL(
          """
          INSERT INTO raw_materials (
            id, name, category, dimension, display_unit, reorder_threshold_base,
            reference_cost_sen, reference_qty_base, default_supplier_id, is_active, created_at, updated_at
          )
          VALUES
            (101, 'Dark Cocoa Powder', 'Dry Goods', 'MASS', 'KG', 2000, 3200, 1000, 1, 1, 1700, 1700),
            (102, 'Condensed Milk', 'Dairy', 'VOLUME', 'ML', 5000, 450, 500, 3, 1, 1800, 1800)
          """.trimIndent()
        )
      } finally {
        v3Sqlite.close()
      }

      // 4. Open with Room -> runs MIGRATION_3_4 AND Room TableInfo schema validation for v4
      var migratedDb: KekBatikDatabase? = null
      try {
        migratedDb =
          Room.databaseBuilder(context.applicationContext, KekBatikDatabase::class.java, dbName)
            .addCallback(DatabaseConstraintsCallback())
            .addMigrations(*DatabaseMigrations.ALL)
            .allowMainThreadQueries()
            .build()

        // Valid legacy phones normalized; all new whatsapp_phone & email columns are NULL
        val s1 = migratedDb.supplierDao().getById(1L)!!
        assertEquals("+60123456789", s1.phone)
        assertNull(s1.whatsappPhone)
        assertNull(s1.email)
        assertEquals("En. Hafiz", s1.contactPerson)
        assertEquals(1000L, s1.createdAt)
        assertEquals(1050L, s1.updatedAt)

        val s2 = migratedDb.supplierDao().getById(2L)!!
        assertEquals("+6591234567", s2.phone)
        assertNull(s2.whatsappPhone)
        assertNull(s2.email)

        // NULL, invalid, and ambiguous legacy phones preserved verbatim without replacement
        val s3 = migratedDb.supplierDao().getById(3L)!!
        assertNull(s3.phone)
        assertNull(s3.whatsappPhone)
        assertNull(s3.email)
        assertTrue(s3.isActive)

        val s4 = migratedDb.supplierDao().getById(4L)!!
        assertEquals("call office", s4.phone)
        assertNull(s4.whatsappPhone)
        assertNull(s4.email)

        val s5 = migratedDb.supplierDao().getById(5L)!!
        assertEquals("+60ABC123", s5.phone)
        assertNull(s5.whatsappPhone)

        val s6 = migratedDb.supplierDao().getById(6L)!!
        assertEquals("+600123456789", s6.phone)
        assertNull(s6.whatsappPhone)

        val s7 = migratedDb.supplierDao().getById(7L)!!
        assertEquals("91234567", s7.phone)
        assertFalse(s7.isActive)
        assertNull(s7.whatsappPhone)

        // Raw materials and default_supplier_id FKs remain intact
        val rm101 = migratedDb.inventoryDao().getRawMaterialById(101L)!!
        assertEquals(1L, rm101.defaultSupplierId)
        assertEquals("Dark Cocoa Powder", rm101.name)
        val rm102 = migratedDb.inventoryDao().getRawMaterialById(102L)!!
        assertEquals(3L, rm102.defaultSupplierId)
        assertEquals("Condensed Milk", rm102.name)

        // Verify PRAGMA table_info(suppliers) nullable columns & defaults
        val migratedSqlite = migratedDb.openHelper.writableDatabase
        assertEquals(4, migratedSqlite.version)

        val supplierColumns = mutableMapOf<String, Pair<Int, Boolean>>()
        migratedSqlite.query("PRAGMA table_info(suppliers)").use { cursor ->
          val nameIdx = cursor.getColumnIndexOrThrow("name")
          val notNullIdx = cursor.getColumnIndexOrThrow("notnull")
          val dfltIdx = cursor.getColumnIndexOrThrow("dflt_value")
          while (cursor.moveToNext()) {
            supplierColumns[cursor.getString(nameIdx)] =
              cursor.getInt(notNullIdx) to cursor.isNull(dfltIdx)
          }
        }
        assertEquals(0 to true, supplierColumns["phone"])
        assertEquals(0 to true, supplierColumns["whatsapp_phone"])
        assertEquals(0 to true, supplierColumns["email"])

        // Verify PRAGMAs, all 6 partial indexes, suppliers indexes, and all 33 triggers
        migratedSqlite.query("PRAGMA foreign_keys").use { cursor ->
          assertTrue(cursor.moveToFirst())
          assertEquals(1, cursor.getInt(0))
        }
        migratedSqlite.query("PRAGMA integrity_check").use { cursor ->
          assertTrue(cursor.moveToFirst())
          assertEquals("ok", cursor.getString(0))
        }

        val indexes = mutableSetOf<String>()
        migratedSqlite.query("SELECT name FROM sqlite_master WHERE type = 'index'").use { cursor ->
          while (cursor.moveToNext()) indexes += cursor.getString(0)
        }
        DatabaseConstraintsCallback.REQUIRED_PARTIAL_INDEX_NAMES.forEach {
          assertTrue("Missing partial index after v3->v4 migration: $it", it in indexes)
        }
        assertTrue("index_suppliers_phone" in indexes)
        assertTrue("index_suppliers_whatsapp_phone" in indexes)
        assertTrue("index_suppliers_updated_at" in indexes)

        val triggers = mutableSetOf<String>()
        migratedSqlite.query("SELECT name FROM sqlite_master WHERE type = 'trigger'").use { cursor ->
          while (cursor.moveToNext()) triggers += cursor.getString(0)
        }
        DatabaseConstraintsCallback.REQUIRED_TRIGGER_NAMES.forEach {
          assertTrue("Missing trigger after v3->v4 migration: $it", it in triggers)
        }

        // Legacy incomplete rows support archive/restore AND are excluded from new transaction picker
        val migratedRepo = SupplierRepository(migratedDb.supplierDao())
        val selectableIds = migratedRepo.observeSelectableActiveSuppliers().first().map { it.id }
        assertEquals(listOf(1L, 2L), selectableIds)

        migratedRepo.archiveSupplier(3L)
        assertFalse(migratedDb.supplierDao().getById(3L)!!.isActive)
        migratedRepo.restoreSupplier(3L)
        assertTrue(migratedDb.supplierDao().getById(3L)!!.isActive)

        migratedRepo.archiveSupplier(4L)
        assertFalse(migratedDb.supplierDao().getById(4L)!!.isActive)
        migratedRepo.restoreSupplier(4L)
        assertTrue(migratedDb.supplierDao().getById(4L)!!.isActive)
      } finally {
        migratedDb?.close()
        context.deleteDatabase(dbName)
      }
    }
}
