package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DatabaseConstraintsCallback
import com.example.data.local.DatabaseMigrations
import com.example.data.local.KekBatikDatabase
import com.example.data.local.entity.CustomerEntity
import com.example.data.repository.CustomerRepository
import com.example.data.repository.OrderLineDraft
import com.example.data.repository.OrderRepository
import com.example.data.repository.ProductRepository
import com.example.data.storage.WhatsAppTemplatePreferences
import com.example.di.AppContainer
import com.example.domain.model.PaymentEntryType
import com.example.domain.model.PaymentMethod
import com.example.domain.util.CountrySelection
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.util.WhatsAppLinkBuilder
import com.example.domain.validation.CustomerValidationException
import com.example.ui.util.WhatsAppLaunchResult
import com.example.ui.util.WhatsAppLauncher
import com.example.ui.viewmodel.CustomerFormViewModel
import com.example.ui.viewmodel.CustomerSortOption
import com.example.ui.viewmodel.CustomerStatusFilter
import com.example.ui.viewmodel.CustomersViewModel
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
class CustomerModuleRobolectricTest {

  private lateinit var context: Context
  private lateinit var db: KekBatikDatabase
  private lateinit var customerRepo: CustomerRepository
  private lateinit var productRepo: ProductRepository
  private lateinit var orderRepo: OrderRepository
  private lateinit var templatePrefs: WhatsAppTemplatePreferences

  @OptIn(ExperimentalCoroutinesApi::class)
  @Before
  fun setUp() {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    context = ApplicationProvider.getApplicationContext()
    db = KekBatikDatabase.buildInMemoryDatabase(context, allowMainThreadQueries = true)
    customerRepo = CustomerRepository(db.customerDao())
    productRepo = ProductRepository(db.productDao())
    orderRepo =
      OrderRepository(
        database = db,
        orderDao = db.orderDao(),
        productDao = db.productDao(),
        inventoryDao = db.inventoryDao(),
        productionDao = db.productionDao(),
        customerDao = db.customerDao(),
      )
    templatePrefs = WhatsAppTemplatePreferences(context)
    templatePrefs.resetToDefault()
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @After
  fun tearDown() {
    db.close()
    Dispatchers.resetMain()
  }

  @Test
  fun t1_customerCrudOptionalFieldsTimestampsArchiveAndRestore() = runBlocking {
    val createdId =
      customerRepo.createCustomer(
        name = "  Aisyah Rahman  ",
        phone = "012-345 6789",
        primaryCountry = CountrySelection.Supported(PhoneNumberNormalizer.MALAYSIA),
        copyPhoneToWhatsAppIfBlank = true,
        address = "  12 Jalan Damai, KL  ",
        notes = "  Prefers less sweet  ",
      )
    val created = customerRepo.getById(createdId)!!
    assertEquals("Aisyah Rahman", created.name)
    assertEquals("+60123456789", created.phone)
    assertEquals("+60123456789", created.whatsappPhone)
    assertEquals("12 Jalan Damai, KL", created.address)
    assertEquals("Prefers less sweet", created.notes)
    assertTrue(created.isActive)
    assertTrue(created.createdAt > 0L)
    assertEquals(created.createdAt, created.updatedAt)

    Thread.sleep(5L)

    // Update profile, set independent UK WhatsApp number, and clear optional fields
    customerRepo.updateCustomer(
      customerId = createdId,
      name = "Aisyah Binti Rahman",
      phone = "012-345 6789",
      primaryCountry = CountrySelection.Supported(PhoneNumberNormalizer.MALAYSIA),
      whatsappPhone = "07700 900077",
      whatsappCountry = CountrySelection.Supported(PhoneNumberNormalizer.UNITED_KINGDOM),
      address = "   ",
      notes = "",
    )
    val updated = customerRepo.getById(createdId)!!
    assertEquals("Aisyah Binti Rahman", updated.name)
    assertEquals("+60123456789", updated.phone)
    assertEquals("+447700900077", updated.whatsappPhone)
    assertNull(updated.address)
    assertNull(updated.notes)
    assertEquals(created.createdAt, updated.createdAt)
    assertTrue(updated.updatedAt >= created.updatedAt)

    // Archive and restore
    customerRepo.archiveCustomer(createdId)
    val archived = customerRepo.getById(createdId)!!
    assertFalse(archived.isActive)
    assertEquals(1, customerRepo.observeArchivedCount().first())

    customerRepo.restoreCustomer(createdId)
    val restored = customerRepo.getById(createdId)!!
    assertTrue(restored.isActive)
    assertEquals(0, customerRepo.observeArchivedCount().first())
  }

  @Test
  fun t2_e164ConsistencyEnforcedInRepositoryAndSqliteTriggers() = runBlocking {
    // Repository rejects blank name, invalid phone, +0..., non-E.164 WhatsApp, and country-less OtherInternational
    val invalidRepoCalls =
      listOf<suspend () -> Unit>(
        { customerRepo.createCustomer(name = "  ", phone = "0123456789") },
        { customerRepo.createCustomer(name = "Test", phone = "   ") },
        { customerRepo.createCustomer(name = "Test", phone = "+0123456789") },
        { customerRepo.createCustomer(name = "Test", phone = "+123456") },
        { customerRepo.createCustomer(name = "Test", phone = "call office") },
        {
          customerRepo.createCustomer(
            name = "Test",
            phone = "0123456789",
            primaryCountry = CountrySelection.OtherInternational,
          )
        },
        {
          customerRepo.createCustomer(
            name = "Test",
            phone = "0123456789",
            whatsappPhone = "+01234567",
            copyPhoneToWhatsAppIfBlank = false,
          )
        },
      )
    invalidRepoCalls.forEachIndexed { idx, block ->
      try {
        block()
        fail("Expected CustomerValidationException for invalid repository call #$idx")
      } catch (_: CustomerValidationException) {
        // Expected
      }
    }

    // Direct SQLite / DAO INSERT trigger rejects NULL, blank, non-E.164, +0..., spaces, and invalid whatsapp_phone
    val invalidInsertEntities =
      listOf(
        CustomerEntity(name = "No Phone", phone = null, createdAt = 1L, updatedAt = 1L),
        CustomerEntity(name = "Blank Phone", phone = "   ", createdAt = 1L, updatedAt = 1L),
        CustomerEntity(name = "Local Unnormalized", phone = "0123456789", createdAt = 1L, updatedAt = 1L),
        CustomerEntity(name = "Leading Zero", phone = "+012345678", createdAt = 1L, updatedAt = 1L),
        CustomerEntity(name = "Too Short", phone = "+123456", createdAt = 1L, updatedAt = 1L),
        CustomerEntity(name = "Too Long", phone = "+1234567890123456", createdAt = 1L, updatedAt = 1L),
        CustomerEntity(name = "Has Spaces", phone = "+60 123456789", createdAt = 1L, updatedAt = 1L),
        CustomerEntity(
          name = "Bad WhatsApp",
          phone = "+60123456789",
          whatsappPhone = "0123456789",
          createdAt = 1L,
          updatedAt = 1L,
        ),
        CustomerEntity(
          name = "Blank Name",
          phone = "+60123456789",
          whatsappPhone = "+60123456789",
          createdAt = 1L,
          updatedAt = 1L,
        ).copy(name = "   "),
      )
    invalidInsertEntities.forEach { bad ->
      try {
        db.customerDao().insert(bad)
        fail("Expected SQLite trigger rejection on INSERT for ${bad.name} / ${bad.phone}")
      } catch (_: SQLiteConstraintException) {
        // Expected
      }
    }

    // Valid canonical E.164 succeeds, then invalid direct SQL UPDATE fails trigger
    val validId = customerRepo.createCustomer(name = "Nadia", phone = "+60123456789")
    val sqlite = db.openHelper.writableDatabase
    val invalidUpdates =
      listOf(
        "UPDATE customers SET phone = NULL WHERE id = $validId",
        "UPDATE customers SET phone = '0123456789' WHERE id = $validId",
        "UPDATE customers SET phone = '+0123456789' WHERE id = $validId",
        "UPDATE customers SET whatsapp_phone = 'not-a-phone' WHERE id = $validId",
        "UPDATE customers SET name = '   ' WHERE id = $validId",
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
  fun t4_formViewModelWhatsAppAutoCopyAndManualEditIndependence() = runBlocking {
    val formVm = CustomerFormViewModel(customerId = null, customerRepository = customerRepo)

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

    // Manually editing WhatsApp latches independence
    formVm.onWhatsAppCountryChange(CountrySelection.Supported(PhoneNumberNormalizer.UNITED_KINGDOM))
    formVm.onWhatsAppPhoneChange("07700 900077")
    assertTrue(formVm.uiState.value.isWhatsAppManuallyEdited)

    // Subsequent primary phone or country changes MUST NOT overwrite manually edited WhatsApp
    formVm.onPrimaryCountryChange(CountrySelection.Supported(PhoneNumberNormalizer.MALAYSIA))
    formVm.onPrimaryPhoneChange("019-999 8888")
    assertEquals("07700 900077", formVm.uiState.value.whatsappPhoneInput)
    assertEquals(
      CountrySelection.Supported(PhoneNumberNormalizer.UNITED_KINGDOM),
      formVm.uiState.value.whatsappCountry,
    )

    // Save persists both independently
    formVm.onNameChange("Hana")
    formVm.onSaveClicked()
    val savedId =
      withTimeout(5_000) { formVm.uiState.first { it.savedCustomerId != null } }.savedCustomerId!!
    val saved = customerRepo.getById(savedId)!!
    assertEquals("+60199998888", saved.phone)
    assertEquals("+447700900077", saved.whatsappPhone)

    // One-tap sync restores link cleanly
    val editVm = CustomerFormViewModel(customerId = savedId, customerRepository = customerRepo)
    withTimeout(5_000) { editVm.uiState.first { !it.isLoading } }
    assertTrue(editVm.uiState.value.isWhatsAppManuallyEdited)
    editVm.syncWhatsAppWithPrimary()
    assertFalse(editVm.uiState.value.isWhatsAppManuallyEdited)
    assertEquals(editVm.uiState.value.primaryPhoneInput, editVm.uiState.value.whatsappPhoneInput)
  }

  @Test
  fun t5_t6_searchFilterSortAndDuplicateHandlingWithoutSilentMerge() = runBlocking {
    val idZara =
      customerRepo.createCustomer(
        name = "Zara Lim",
        phone = "012-111 2222",
        whatsappPhone = "019-555 6666",
        copyPhoneToWhatsAppIfBlank = false,
      )
    Thread.sleep(5L)
    val idAmir =
      customerRepo.createCustomer(
        name = "Amir Hassan",
        phone = "+65 9123 4567",
      )
    Thread.sleep(5L)
    val idBala =
      customerRepo.createCustomer(
        name = "Bala Subramaniam",
        phone = "013-888 9999",
      )
    customerRepo.archiveCustomer(idBala)

    val listVm = CustomersViewModel(customerRepo, templatePrefs)

    // Default: ACTIVE + NAME_ASC -> Amir, Zara
    val initial = withTimeout(5_000) { listVm.uiState.first { !it.isLoading } }
    assertEquals(2, initial.activeCustomerCount)
    assertEquals(1, initial.archivedCustomerCount)
    assertEquals(listOf("Amir Hassan", "Zara Lim"), initial.items.map { it.customer.name })

    // Sort by RECENTLY_UPDATED -> Amir was created after Zara
    listVm.onSortOptionChange(CustomerSortOption.RECENTLY_UPDATED)
    val byRecent =
      withTimeout(5_000) {
        listVm.uiState.first { !it.isLoading && it.sortOption == CustomerSortOption.RECENTLY_UPDATED }
      }
    assertEquals(listOf(idAmir, idZara), byRecent.items.map { it.customer.id })

    // Filter ARCHIVED -> Bala
    listVm.onStatusFilterChange(CustomerStatusFilter.ARCHIVED)
    val archivedState =
      withTimeout(5_000) {
        listVm.uiState.first { !it.isLoading && it.statusFilter == CustomerStatusFilter.ARCHIVED }
      }
    assertEquals(listOf(idBala), archivedState.items.map { it.customer.id })

    // Filter ALL + search by local MY format "012-111" matches stored "+60121112222"
    listVm.onStatusFilterChange(CustomerStatusFilter.ALL)
    listVm.onSearchQueryChange("012-111")
    val searchLocal =
      withTimeout(5_000) {
        listVm.uiState.first {
          !it.isLoading &&
            it.statusFilter == CustomerStatusFilter.ALL &&
            it.searchQuery == "012-111"
        }
      }
    assertEquals(listOf(idZara), searchLocal.items.map { it.customer.id })

    // Search by separate WhatsApp digits "0195556666" matches Zara
    listVm.onSearchQueryChange("0195556666")
    val searchWa =
      withTimeout(5_000) {
        listVm.uiState.first { !it.isLoading && it.searchQuery == "0195556666" }
      }
    assertEquals(listOf(idZara), searchWa.items.map { it.customer.id })

    // Duplicate warning flow: Save Anyway creates separate record without merging
    val dupFormVm = CustomerFormViewModel(customerId = null, customerRepository = customerRepo)
    dupFormVm.onNameChange("Zara Family")
    dupFormVm.onPrimaryPhoneChange("012-111 2222")
    dupFormVm.onSaveClicked()
    val warned = withTimeout(5_000) { dupFormVm.uiState.first { it.duplicateMatches.isNotEmpty() } }
    assertEquals(idZara, warned.duplicateMatches.first().customer.id)

    dupFormVm.confirmSaveDespiteDuplicates()
    val secondId =
      withTimeout(5_000) { dupFormVm.uiState.first { it.savedCustomerId != null } }.savedCustomerId!!
    assertTrue(secondId != idZara)
    assertEquals(4, customerRepo.observeAllCustomers().first().size)
  }

  @Test
  fun t7_t8_whatsAppTemplatePersistenceAndLauncherBehavior() {
    assertEquals(
      WhatsAppLinkBuilder.DEFAULT_MESSAGE_TEMPLATE,
      templatePrefs.getDefaultTemplate(),
    )
    val customTemplate = "Salam {name}, kek batik anda sudah siap!"
    templatePrefs.saveDefaultTemplate(customTemplate)

    // Verify persistence across new WhatsAppTemplatePreferences instance
    val reloadedPrefs = WhatsAppTemplatePreferences(context)
    assertEquals(customTemplate, reloadedPrefs.getDefaultTemplate())

    // Reset restores exact Malay default without app branding
    reloadedPrefs.resetToDefault()
    assertEquals(
      "Hi {name}, terima kasih kerana menghubungi kami. Ada apa yang boleh kami bantu? 😊",
      reloadedPrefs.getDefaultTemplate(),
    )

    val shadowPm = shadowOf(context.packageManager)

    // 1. Neither WhatsApp nor WhatsApp Business installed -> graceful WhatsAppUnavailable
    val unavailable =
      WhatsAppLauncher.openChat(context, "+60123456789", "Hi Aisyah")
    assertTrue(unavailable is WhatsAppLaunchResult.WhatsAppUnavailable)

    // 2. Invalid/legacy phone -> InvalidPhoneNumber
    val invalid =
      WhatsAppLauncher.openChat(context, "call office", "Hi Aisyah")
    assertEquals(WhatsAppLaunchResult.InvalidPhoneNumber, invalid)

    // 3. Single installed com.whatsapp -> launches ACTION_VIEW targeting com.whatsapp
    shadowPm.installPackage(PackageInfo().apply { packageName = WhatsAppLauncher.PACKAGE_WHATSAPP })
    val launched =
      WhatsAppLauncher.openChat(
        context = context,
        e164Phone = "+60123456789",
        message = WhatsAppLinkBuilder.renderMessage(WhatsAppLinkBuilder.DEFAULT_MESSAGE_TEMPLATE, "Aisyah"),
      )
    assertTrue(launched is WhatsAppLaunchResult.Launched)
    val launchedResult = launched as WhatsAppLaunchResult.Launched
    assertEquals(WhatsAppLauncher.PACKAGE_WHATSAPP, launchedResult.targetPackage)
    assertTrue(launchedResult.deepLink.startsWith("https://wa.me/60123456789?text="))

    val startedIntent = shadowOf(context as android.app.Application).nextStartedActivity
    assertNotNull(startedIntent)
    assertEquals(Intent.ACTION_VIEW, startedIntent.action)
    assertEquals(WhatsAppLauncher.PACKAGE_WHATSAPP, startedIntent.`package`)
    assertEquals(launchedResult.deepLink, startedIntent.dataString)

    // 4. Both com.whatsapp and com.whatsapp.w4b installed -> launches ACTION_CHOOSER
    shadowPm.installPackage(
      PackageInfo().apply { packageName = WhatsAppLauncher.PACKAGE_WHATSAPP_BUSINESS }
    )
    val dualLaunched =
      WhatsAppLauncher.openChat(context, "+60123456789", "Hi Aisyah")
    assertTrue(dualLaunched is WhatsAppLaunchResult.Launched)
    assertNull((dualLaunched as WhatsAppLaunchResult.Launched).targetPackage)
    val chooserIntent = shadowOf(context as android.app.Application).nextStartedActivity
    assertEquals(Intent.ACTION_CHOOSER, chooserIntent.action)
  }

  @Test
  fun t9_t10_archivedCustomerBlockedForNewOrdersWhileHistoricalOrdersRemainIntact() = runBlocking {
    val customerId = customerRepo.createCustomer(name = "Siti Aminah", phone = "012-777 8888")
    val productId = productRepo.createProduct("Kek Batik Classic")
    val variantId = productRepo.createVariant(productId, "Medium 500g", sellingPriceSen = 2_800L)

    // Create order while customer is active
    val historicalOrderId =
      orderRepo.createOrder(
        orderNumber = "ORD-CUST-001",
        customerId = customerId,
        customerName = "Siti Aminah",
        customerPhone = "+60127778888",
        deliveryDate = null,
        lines = listOf(OrderLineDraft(productVariantId = variantId, quantity = 2)),
      )
    orderRepo.recordPaymentEntry(
      orderId = historicalOrderId,
      entryType = PaymentEntryType.PAYMENT,
      amountSen = 2_000L,
      paymentMethod = PaymentMethod.QR_PAY,
    )

    // Archive customer -> historical order and payment remain intact
    customerRepo.archiveCustomer(customerId)
    assertEquals(1, customerRepo.observeOrderSummariesForCustomer(customerId).first().size)
    assertEquals(1, db.orderDao().observePaymentsForOrder(historicalOrderId).first().size)

    // Repository blocks linking archived customer to new order
    try {
      orderRepo.createOrder(
        orderNumber = "ORD-CUST-BLOCKED",
        customerId = customerId,
        customerName = "Siti Aminah",
        customerPhone = "+60127778888",
        deliveryDate = null,
        lines = listOf(OrderLineDraft(productVariantId = variantId, quantity = 1)),
      )
      fail("Expected OrderRepository to block creating order for archived customer")
    } catch (_: IllegalArgumentException) {
      // Expected
    }

    // Raw SQL INSERT trigger ALSO blocks linking archived customer to a new order
    try {
      db.openHelper.writableDatabase.execSQL(
        """
        INSERT INTO orders (
          order_number, customer_id, customer_name_snapshot, customer_phone_snapshot,
          order_date, delivery_date, status, subtotal_sen, discount_sen, delivery_fee_sen,
          total_amount_sen, notes, fulfilled_at, created_at, updated_at
        )
        VALUES (
          'ORD-RAW-BLOCKED', $customerId, 'Siti Aminah', '+60127778888',
          1000, NULL, 'PENDING', 2800, 0, 0,
          2800, NULL, NULL, 1000, 1000
        )
        """.trimIndent()
      )
      fail("Expected SQLite trg_orders_validate_ins to reject archived customer_id")
    } catch (_: SQLiteConstraintException) {
      // Expected
    }

    // Historical order can still receive remaining payment even while customer is archived
    orderRepo.recordPaymentEntry(
      orderId = historicalOrderId,
      entryType = PaymentEntryType.PAYMENT,
      amountSen = 3_600L,
      paymentMethod = PaymentMethod.BANK_TRANSFER,
    )
    assertEquals(2, db.orderDao().observePaymentsForOrder(historicalOrderId).first().size)

    // Restoring customer re-enables new order creation
    customerRepo.restoreCustomer(customerId)
    val newOrderId =
      orderRepo.createOrder(
        orderNumber = "ORD-CUST-002",
        customerId = customerId,
        customerName = "Siti Aminah",
        customerPhone = "+60127778888",
        deliveryDate = null,
        lines = listOf(OrderLineDraft(productVariantId = variantId, quantity = 1)),
      )
    assertTrue(newOrderId > 0L)
  }

  @Test
  fun t11_diskBackedPersistenceSurvivesDatabaseCloseAndReopen() = runBlocking {
    val dbFile = context.getDatabasePath(KekBatikDatabase.DATABASE_NAME)
    context.deleteDatabase(KekBatikDatabase.DATABASE_NAME)
    val container1 = AppContainer(context)
    val createdId: Long
    try {
      createdId =
        container1.customerRepository.createCustomer(
          name = "Persistent Customer",
          phone = "012-900 1122",
          whatsappPhone = "019-900 3344",
          copyPhoneToWhatsAppIfBlank = false,
          address = "Shah Alam",
          notes = "Weekend pickup",
        )
      container1.whatsAppTemplatePreferences.saveDefaultTemplate("Hi {name}, pesanan sedia!")
    } finally {
      container1.closeDatabase()
    }

    assertTrue(dbFile.exists())

    val container2 = AppContainer(context)
    try {
      val reloaded = container2.customerRepository.getById(createdId)!!
      assertEquals("Persistent Customer", reloaded.name)
      assertEquals("+60129001122", reloaded.phone)
      assertEquals("+60199003344", reloaded.whatsappPhone)
      assertEquals("Shah Alam", reloaded.address)
      assertEquals("Weekend pickup", reloaded.notes)
      assertEquals(
        "Hi {name}, pesanan sedia!",
        container2.whatsAppTemplatePreferences.getDefaultTemplate(),
      )
    } finally {
      container2.closeDatabase()
      context.deleteDatabase(KekBatikDatabase.DATABASE_NAME)
    }
  }

  @Test
  fun t12_genuineRoomMigrationV2ToV3ValidatesTableInfoNormalizesSafelyAndPreservesLegacyAndHistory() =
    runBlocking {
      val dbName = "genuine_migration_v2_to_v3_test.db"
      context.deleteDatabase(dbName)
      val dbFile: File = context.getDatabasePath(dbName)
      dbFile.parentFile?.mkdirs()

      // 1. Verify test resources expose schemas 1.json, 2.json, and 3.json, and load authentic v2 schema
      listOf("1.json", "2.json", "3.json").forEach { schemaFile ->
        val stream =
          javaClass.classLoader?.getResourceAsStream(
            "com.example.data.local.KekBatikDatabase/$schemaFile"
          )
        assertNotNull("Missing exported Room schema $schemaFile in test resources", stream)
        stream?.close()
      }
      val schemaStream =
        requireNotNull(
          javaClass.classLoader?.getResourceAsStream(
            "com.example.data.local.KekBatikDatabase/2.json"
          )
        ) { "Missing exported Room v2 schema 2.json in test resources" }
      val schemaV2Json =
        Json.parseToJsonElement(schemaStream.bufferedReader().use { it.readText() }).jsonObject
      val schemaV2Db = schemaV2Json.getValue("database").jsonObject
      assertEquals(2, schemaV2Db.getValue("version").jsonPrimitive.content.toInt())
      val v2CustomersTable =
        schemaV2Db
          .getValue("entities")
          .jsonArray
          .first { it.jsonObject.getValue("tableName").jsonPrimitive.content == "customers" }
          .jsonObject
      val v2CustomerColumns =
        v2CustomersTable
          .getValue("fields")
          .jsonArray
          .map { it.jsonObject.getValue("columnName").jsonPrimitive.content }
      assertFalse("Schema v2 must not contain whatsapp_phone", "whatsapp_phone" in v2CustomerColumns)

      // 2. Build a real SQLite v2 database from 2.json
      val v2Sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
      try {
        v2Sqlite.execSQL("PRAGMA foreign_keys = ON")
        schemaV2Db.getValue("entities").jsonArray.forEach { entityElem ->
          val entityObj = entityElem.jsonObject
          val tableName = entityObj.getValue("tableName").jsonPrimitive.content
          val createSql =
            entityObj.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", tableName)
          v2Sqlite.execSQL(createSql)
          entityObj.getValue("indices").jsonArray.forEach { idxElem ->
            val createIndexSql =
              idxElem.jsonObject
                .getValue("createSql")
                .jsonPrimitive
                .content
                .replace("\${TABLE_NAME}", tableName)
            v2Sqlite.execSQL(createIndexSql)
          }
        }
        schemaV2Db.getValue("setupQueries").jsonArray.forEach { setupQuery ->
          v2Sqlite.execSQL(setupQuery.jsonPrimitive.content)
        }
        v2Sqlite.version = 2
        assertEquals(2, v2Sqlite.version)

        // 3. Seed representative v2 customers, products, variants, historical order, and payment
        v2Sqlite.execSQL(
          """
          INSERT INTO customers (id, name, phone, address, notes, is_active, created_at, updated_at)
          VALUES
            (1, 'Aisyah MY', '012-345 6789', 'KL', 'Regular', 1, 1000, 1050),
            (2, 'Ben SG', '+65 9123 4567', 'JB', NULL, 1, 1100, 1150),
            (3, 'Chloe UK', '+44 07700 900077', NULL, 'UK visitor', 1, 1200, 1250),
            (4, 'Legacy Null Phone', NULL, 'Penang', 'Imported v1', 1, 1300, 1350),
            (5, 'Legacy Unparseable', 'call office', NULL, 'Ask reception', 1, 1400, 1450),
            (6, 'Legacy Ambiguous', '91234567', NULL, NULL, 1, 1500, 1550)
          """.trimIndent()
        )
        v2Sqlite.execSQL(
          """
          INSERT INTO products (id, name, description, category, is_active, created_at, updated_at)
          VALUES (10, 'Kek Batik Classic', 'Rich cocoa', 'Signature', 1, 1000, 1000)
          """.trimIndent()
        )
        v2Sqlite.execSQL(
          """
          INSERT INTO product_variants (id, product_id, variant_name, sku, weight_grams, selling_price_sen, is_active, created_at, updated_at)
          VALUES (100, 10, 'Medium 500g', 'KB-500', 500, 2800, 1, 1000, 1000)
          """.trimIndent()
        )
        v2Sqlite.execSQL(
          """
          INSERT INTO orders (
            id, order_number, customer_id, customer_name_snapshot, customer_phone_snapshot,
            order_date, delivery_date, status, subtotal_sen, discount_sen, delivery_fee_sen,
            total_amount_sen, notes, fulfilled_at, created_at, updated_at
          )
          VALUES (
            500, 'ORD-V2-HIST-001', 4, 'Legacy Null Phone', NULL,
            1600, NULL, 'CONFIRMED', 5600, 0, 0,
            5600, 'Historical order linked to legacy customer', NULL, 1600, 1600
          )
          """.trimIndent()
        )
        v2Sqlite.execSQL(
          """
          INSERT INTO order_items (
            id, order_id, product_variant_id, product_name_snapshot, variant_name_snapshot,
            unit_price_sen, quantity, discount_sen, subtotal_sen, created_at
          )
          VALUES (600, 500, 100, 'Kek Batik Classic', 'Medium 500g', 2800, 2, 0, 5600, 1600)
          """.trimIndent()
        )
        v2Sqlite.execSQL(
          """
          INSERT INTO payments (
            id, order_id, transaction_ref, entry_type, amount_sen, payment_method,
            paid_at, reference_no, notes, created_at
          )
          VALUES (700, 500, 'PAY-V2-001', 'PAYMENT', 2000, 'CASH', 1650, 'REF-001', 'Deposit', 1650)
          """.trimIndent()
        )
      } finally {
        v2Sqlite.close()
      }

      // 4. Open with Room -> executes MIGRATION_2_3 AND Room's TableInfo validation against schema v3
      var migratedDb: KekBatikDatabase? = null
      try {
        migratedDb =
          Room.databaseBuilder(context.applicationContext, KekBatikDatabase::class.java, dbName)
            .addCallback(DatabaseConstraintsCallback())
            .addMigrations(*DatabaseMigrations.ALL)
            .allowMainThreadQueries()
            .build()

        // Valid legacy rows normalized & whatsapp_phone backfilled; IDs and timestamps preserved
        val c1 = migratedDb.customerDao().getById(1L)!!
        assertEquals("+60123456789", c1.phone)
        assertEquals("+60123456789", c1.whatsappPhone)
        assertEquals(1000L, c1.createdAt)
        assertEquals(1050L, c1.updatedAt)

        val c2 = migratedDb.customerDao().getById(2L)!!
        assertEquals("+6591234567", c2.phone)
        assertEquals("+6591234567", c2.whatsappPhone)

        val c3 = migratedDb.customerDao().getById(3L)!!
        assertEquals("+447700900077", c3.phone)
        assertEquals("+447700900077", c3.whatsappPhone)

        // Legacy NULL, unparseable, and ambiguous rows preserved verbatim with whatsapp_phone = NULL
        val c4 = migratedDb.customerDao().getById(4L)!!
        assertNull(c4.phone)
        assertNull(c4.whatsappPhone)
        assertEquals(1300L, c4.createdAt)
        assertEquals(1350L, c4.updatedAt)

        val c5 = migratedDb.customerDao().getById(5L)!!
        assertEquals("call office", c5.phone)
        assertNull(c5.whatsappPhone)

        val c6 = migratedDb.customerDao().getById(6L)!!
        assertEquals("91234567", c6.phone)
        assertNull(c6.whatsappPhone)

        // Historical order, order item, and payment remain completely intact
        val histOrder = migratedDb.orderDao().getOrderById(500L)!!
        assertEquals(4L, histOrder.customerId)
        assertEquals("ORD-V2-HIST-001", histOrder.orderNumber)
        assertEquals(5_600L, histOrder.totalAmountSen)
        assertEquals(1, migratedDb.orderDao().getItemsForOrder(500L).size)
        assertEquals(1, migratedDb.orderDao().observePaymentsForOrder(500L).first().size)

        // Verify PRAGMA table_info(customers) matches ALTER TABLE customers ADD COLUMN whatsapp_phone TEXT (dflt_value = NULL)
        val migratedSqlite = migratedDb.openHelper.writableDatabase
        assertEquals(DatabaseMigrations.CURRENT_VERSION, migratedSqlite.version)

        var foundWhatsAppColumn = false
        migratedSqlite.query("PRAGMA table_info(customers)").use { cursor ->
          val nameIdx = cursor.getColumnIndexOrThrow("name")
          val typeIdx = cursor.getColumnIndexOrThrow("type")
          val notNullIdx = cursor.getColumnIndexOrThrow("notnull")
          val dfltIdx = cursor.getColumnIndexOrThrow("dflt_value")
          while (cursor.moveToNext()) {
            if (cursor.getString(nameIdx) == "whatsapp_phone") {
              foundWhatsAppColumn = true
              assertEquals("TEXT", cursor.getString(typeIdx))
              assertEquals(0, cursor.getInt(notNullIdx))
              assertTrue("Expected whatsapp_phone dflt_value to be SQL NULL", cursor.isNull(dfltIdx))
            }
          }
        }
        assertTrue("Missing whatsapp_phone column after v2->v3 migration", foundWhatsAppColumn)

        // Verify PRAGMAs, all 6 partial indexes, and all 31 triggers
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
          assertTrue("Missing index after v2->v3 migration: $it", it in indexes)
        }

        val triggers = mutableSetOf<String>()
        migratedSqlite.query("SELECT name FROM sqlite_master WHERE type = 'trigger'").use { cursor ->
          while (cursor.moveToNext()) triggers += cursor.getString(0)
        }
        DatabaseConstraintsCallback.REQUIRED_TRIGGER_NAMES.forEach {
          assertTrue("Missing trigger after v2->v3 migration: $it", it in triggers)
        }

        // Narrowly scoped archive/restore exception works on untouched legacy NULL & unparseable rows
        val migratedCustomerRepo = CustomerRepository(migratedDb.customerDao())
        migratedCustomerRepo.archiveCustomer(4L)
        assertFalse(migratedDb.customerDao().getById(4L)!!.isActive)
        migratedCustomerRepo.restoreCustomer(4L)
        assertTrue(migratedDb.customerDao().getById(4L)!!.isActive)

        migratedCustomerRepo.archiveCustomer(5L)
        assertFalse(migratedDb.customerDao().getById(5L)!!.isActive)

        // But editing name on legacy NULL row without fixing phone MUST fail SQLite trigger
        try {
          migratedSqlite.execSQL("UPDATE customers SET name = 'Edited Without Phone' WHERE id = 4")
          fail("Expected trigger to block profile edit on legacy NULL phone row without valid E.164 phone")
        } catch (_: SQLiteConstraintException) {
          // Expected
        }

        // And inserting a new invalid phone post-migration MUST fail SQLite trigger
        try {
          migratedDb.customerDao()
            .insert(CustomerEntity(name = "Invalid New", phone = "0123456789", createdAt = 2000L, updatedAt = 2000L))
          fail("Expected post-migration INSERT trigger to reject non-E.164 phone")
        } catch (_: SQLiteConstraintException) {
          // Expected
        }
      } finally {
        migratedDb?.close()
        context.deleteDatabase(dbName)
      }
    }
}
