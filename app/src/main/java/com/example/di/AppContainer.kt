package com.example.di

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.data.local.KekBatikDatabase
import com.example.data.repository.BackupRepository
import com.example.data.repository.CustomerRepository
import com.example.data.repository.DashboardRepository
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OrderRepository
import com.example.data.repository.ProductImageRepository
import com.example.data.repository.ProductRepository
import com.example.data.repository.ProductionRepository
import com.example.data.repository.RecipeRepository
import com.example.data.repository.SupplierRepository
import com.example.data.storage.LocalBackupManager
import com.example.data.storage.LocalImageStorageManager
import com.example.data.storage.WhatsAppTemplatePreferences
import com.example.ui.viewmodel.CustomerDetailViewModel
import com.example.ui.viewmodel.CustomerFormViewModel
import com.example.ui.viewmodel.CustomersViewModel
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.InventoryViewModel
import com.example.ui.viewmodel.OrdersViewModel
import com.example.ui.viewmodel.ProductDetailViewModel
import com.example.ui.viewmodel.ProductFormViewModel
import com.example.ui.viewmodel.ProductionViewModel
import com.example.ui.viewmodel.ProductsViewModel
import com.example.ui.viewmodel.ReportsViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.SupplierDetailViewModel
import com.example.ui.viewmodel.SupplierFormViewModel
import com.example.ui.viewmodel.SuppliersViewModel

class AppContainer(context: Context) {
  private val appContext = context.applicationContext

  @Volatile private var databaseInstance: KekBatikDatabase? = null

  val database: KekBatikDatabase
    get() =
      databaseInstance
        ?: synchronized(this) {
          databaseInstance ?: KekBatikDatabase.buildDiskDatabase(appContext).also {
            databaseInstance = it
          }
        }

  fun closeDatabase() {
    synchronized(this) {
      databaseInstance?.close()
      databaseInstance = null
    }
  }

  val imageStorageManager: LocalImageStorageManager by lazy {
    LocalImageStorageManager(appContext)
  }

  val backupManager: LocalBackupManager by lazy {
    LocalBackupManager(
      context = appContext,
      databaseProvider = { database },
      closeDatabase = { closeDatabase() },
      imageStorageManager = imageStorageManager,
    )
  }

  val dashboardRepository: DashboardRepository by lazy {
    DashboardRepository(database.dashboardDao())
  }

  val whatsAppTemplatePreferences: WhatsAppTemplatePreferences by lazy {
    WhatsAppTemplatePreferences(appContext)
  }

  val customerRepository: CustomerRepository by lazy {
    CustomerRepository(database.customerDao())
  }

  val supplierRepository: SupplierRepository by lazy {
    SupplierRepository(database.supplierDao())
  }

  val productRepository: ProductRepository by lazy {
    ProductRepository(database.productDao())
  }

  val productImageRepository: ProductImageRepository by lazy {
    ProductImageRepository(database, database.productDao(), imageStorageManager)
  }

  val orderRepository: OrderRepository by lazy {
    OrderRepository(
      database = database,
      orderDao = database.orderDao(),
      productDao = database.productDao(),
      inventoryDao = database.inventoryDao(),
      productionDao = database.productionDao(),
      customerDao = database.customerDao(),
    )
  }

  val inventoryRepository: InventoryRepository by lazy {
    InventoryRepository(
      database = database,
      inventoryDao = database.inventoryDao(),
      productDao = database.productDao(),
      productionDao = database.productionDao(),
    )
  }

  val recipeRepository: RecipeRepository by lazy {
    RecipeRepository(database, database.recipeDao(), database.inventoryDao())
  }

  val productionRepository: ProductionRepository by lazy {
    ProductionRepository(
      database = database,
      productionDao = database.productionDao(),
      productDao = database.productDao(),
      recipeDao = database.recipeDao(),
      inventoryDao = database.inventoryDao(),
      orderDao = database.orderDao(),
    )
  }

  val backupRepository: BackupRepository by lazy {
    BackupRepository(backupManager, database.productDao(), imageStorageManager)
  }

  val viewModelFactory: ViewModelProvider.Factory by lazy {
    object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
          modelClass.isAssignableFrom(DashboardViewModel::class.java) ->
            DashboardViewModel(dashboardRepository) as T
          modelClass.isAssignableFrom(OrdersViewModel::class.java) ->
            OrdersViewModel(orderRepository, customerRepository) as T
          modelClass.isAssignableFrom(ProductsViewModel::class.java) ->
            ProductsViewModel(
              productRepository = productRepository,
              productImageRepository = productImageRepository,
              recipeRepository = recipeRepository,
              imageStorageManager = imageStorageManager,
            ) as T
          modelClass.isAssignableFrom(InventoryViewModel::class.java) ->
            InventoryViewModel(inventoryRepository) as T
          modelClass.isAssignableFrom(ProductionViewModel::class.java) ->
            ProductionViewModel(productionRepository, recipeRepository) as T
          modelClass.isAssignableFrom(ReportsViewModel::class.java) ->
            ReportsViewModel(dashboardRepository, inventoryRepository) as T
          modelClass.isAssignableFrom(CustomersViewModel::class.java) ->
            CustomersViewModel(customerRepository, whatsAppTemplatePreferences) as T
          modelClass.isAssignableFrom(SuppliersViewModel::class.java) ->
            SuppliersViewModel(supplierRepository, whatsAppTemplatePreferences) as T
          modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
            SettingsViewModel(backupRepository, productImageRepository) as T
          else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
      }
    }
  }

  fun customerDetailViewModelFactory(customerId: Long): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CustomerDetailViewModel::class.java)) {
          return CustomerDetailViewModel(
            customerId = customerId,
            customerRepository = customerRepository,
            whatsAppTemplatePreferences = whatsAppTemplatePreferences,
          ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
      }
    }

  fun customerFormViewModelFactory(customerId: Long?): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CustomerFormViewModel::class.java)) {
          return CustomerFormViewModel(
            customerId = customerId,
            customerRepository = customerRepository,
          ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
      }
    }

  fun supplierDetailViewModelFactory(supplierId: Long): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SupplierDetailViewModel::class.java)) {
          return SupplierDetailViewModel(
            supplierId = supplierId,
            supplierRepository = supplierRepository,
            whatsAppTemplatePreferences = whatsAppTemplatePreferences,
          ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
      }
    }

  fun supplierFormViewModelFactory(supplierId: Long?): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SupplierFormViewModel::class.java)) {
          return SupplierFormViewModel(
            supplierId = supplierId,
            supplierRepository = supplierRepository,
          ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
      }
    }

  fun productDetailViewModelFactory(productId: Long): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ProductDetailViewModel::class.java)) {
          return ProductDetailViewModel(
            productId = productId,
            productRepository = productRepository,
            productImageRepository = productImageRepository,
            imageStorageManager = imageStorageManager,
          ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
      }
    }

  fun productFormViewModelFactory(productId: Long?): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ProductFormViewModel::class.java)) {
          return ProductFormViewModel(
            productId = productId,
            productRepository = productRepository,
            productImageRepository = productImageRepository,
            imageStorageManager = imageStorageManager,
          ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
      }
    }
}
