package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.BakeryDining
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.di.AppContainer
import com.example.ui.screens.CustomerDetailScreen
import com.example.ui.screens.CustomerFormScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ProductFormScreen
import com.example.ui.screens.ProductionBatchDetailScreen
import com.example.ui.screens.ProductionBatchFormScreen
import com.example.ui.screens.ProductionScreen
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.RawMaterialDetailScreen
import com.example.ui.screens.RawMaterialFormScreen
import com.example.ui.screens.RecipeDetailScreen
import com.example.ui.screens.RecipeFormScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SupplierDetailScreen
import com.example.ui.screens.SupplierFormScreen
import com.example.ui.screens.SuppliersScreen
import com.example.ui.viewmodel.CustomerDetailViewModel
import com.example.ui.viewmodel.CustomerFormViewModel
import com.example.ui.viewmodel.CustomersViewModel
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.InventoryViewModel
import com.example.ui.viewmodel.OrdersViewModel
import com.example.ui.viewmodel.ProductDetailViewModel
import com.example.ui.viewmodel.ProductFormViewModel
import com.example.ui.viewmodel.ProductionBatchDetailViewModel
import com.example.ui.viewmodel.ProductionBatchFormViewModel
import com.example.ui.viewmodel.ProductionViewModel
import com.example.ui.viewmodel.ProductsViewModel
import com.example.ui.viewmodel.RawMaterialDetailViewModel
import com.example.ui.viewmodel.RawMaterialFormViewModel
import com.example.ui.viewmodel.RecipeDetailViewModel
import com.example.ui.viewmodel.RecipeFormViewModel
import com.example.ui.viewmodel.ReportsViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.SupplierDetailViewModel
import com.example.ui.viewmodel.SupplierFormViewModel
import com.example.ui.viewmodel.SuppliersViewModel

private data class NavItemSpec(
  val route: Any,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KekBatikAppShell(
  appContainer: AppContainer,
  navController: NavHostController = rememberNavController(),
) {
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = backStackEntry?.destination

  val bottomTabItems =
    listOf(
      NavItemSpec(
        route = DashboardRoute,
        label = "Dashboard",
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_tab_dashboard",
      ),
      NavItemSpec(
        route = OrdersRoute,
        label = "Orders",
        selectedIcon = Icons.Filled.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong,
        testTag = "nav_tab_orders",
      ),
      NavItemSpec(
        route = ProductsRoute,
        label = "Products",
        selectedIcon = Icons.Filled.Cake,
        unselectedIcon = Icons.Outlined.Cake,
        testTag = "nav_tab_products",
      ),
      NavItemSpec(
        route = InventoryRoute,
        label = "Inventory",
        selectedIcon = Icons.Filled.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        testTag = "nav_tab_inventory",
      ),
      NavItemSpec(
        route = MoreRoute,
        label = "More",
        selectedIcon = Icons.Filled.MoreHoriz,
        unselectedIcon = Icons.Outlined.MoreHoriz,
        testTag = "nav_tab_more",
      ),
    )

  val railItems =
    listOf(
      bottomTabItems[0],
      bottomTabItems[1],
      bottomTabItems[2],
      bottomTabItems[3],
      NavItemSpec(
        route = CustomersRoute,
        label = "Customers",
        selectedIcon = Icons.Filled.People,
        unselectedIcon = Icons.Outlined.People,
        testTag = "nav_rail_customers",
      ),
      NavItemSpec(
        route = ProductionRoute,
        label = "Production",
        selectedIcon = Icons.Filled.BakeryDining,
        unselectedIcon = Icons.Outlined.BakeryDining,
        testTag = "nav_rail_production",
      ),
      NavItemSpec(
        route = ReportsRoute,
        label = "Reports",
        selectedIcon = Icons.Filled.Assessment,
        unselectedIcon = Icons.Outlined.Assessment,
        testTag = "nav_rail_reports",
      ),
      NavItemSpec(
        route = SettingsRoute,
        label = "Settings",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_rail_settings",
      ),
      bottomTabItems[4].copy(testTag = "nav_rail_more"),
    )

  val isSubHubDestination =
    currentDestination?.hasRoute<CustomersRoute>() == true ||
      currentDestination?.hasRoute<SuppliersRoute>() == true ||
      currentDestination?.hasRoute<ProductionRoute>() == true ||
      currentDestination?.hasRoute<ReportsRoute>() == true ||
      currentDestination?.hasRoute<SettingsRoute>() == true

  val isProductSubDestination =
    currentDestination?.hasRoute<ProductDetailRoute>() == true ||
      currentDestination?.hasRoute<ProductFormRoute>() == true

  val isCustomerSubDestination =
    currentDestination?.hasRoute<CustomerDetailRoute>() == true ||
      currentDestination?.hasRoute<CustomerFormRoute>() == true

  val isSupplierSubDestination =
    currentDestination?.hasRoute<SupplierDetailRoute>() == true ||
      currentDestination?.hasRoute<SupplierFormRoute>() == true

  val isSupplierRoute =
    currentDestination?.hasRoute<SuppliersRoute>() == true || isSupplierSubDestination

  val isInventorySubDestination =
    currentDestination?.hasRoute<RawMaterialDetailRoute>() == true ||
      currentDestination?.hasRoute<RawMaterialFormRoute>() == true

  val isProductionSubDestination =
    currentDestination?.hasRoute<ProductionBatchFormRoute>() == true ||
      currentDestination?.hasRoute<ProductionBatchDetailRoute>() == true ||
      currentDestination?.hasRoute<RecipeDetailRoute>() == true ||
      currentDestination?.hasRoute<RecipeFormRoute>() == true

  val isDetailOrFormSubDestination =
    isProductSubDestination ||
      isCustomerSubDestination ||
      isSupplierSubDestination ||
      isInventorySubDestination ||
      isProductionSubDestination

  val isEditProductForm =
    if (currentDestination?.hasRoute<ProductFormRoute>() == true) {
      runCatching { backStackEntry?.toRoute<ProductFormRoute>()?.productId != null }.getOrDefault(false)
    } else {
      false
    }

  val isEditCustomerForm =
    if (currentDestination?.hasRoute<CustomerFormRoute>() == true) {
      runCatching { backStackEntry?.toRoute<CustomerFormRoute>()?.customerId != null }.getOrDefault(false)
    } else {
      false
    }

  val isEditSupplierForm =
    if (currentDestination?.hasRoute<SupplierFormRoute>() == true) {
      runCatching { backStackEntry?.toRoute<SupplierFormRoute>()?.supplierId != null }.getOrDefault(false)
    } else {
      false
    }

  val isEditRawMaterialForm =
    if (currentDestination?.hasRoute<RawMaterialFormRoute>() == true) {
      runCatching { backStackEntry?.toRoute<RawMaterialFormRoute>()?.rawMaterialId != null }.getOrDefault(false)
    } else {
      false
    }

  val isEditRecipeForm =
    if (currentDestination?.hasRoute<RecipeFormRoute>() == true) {
      runCatching { backStackEntry?.toRoute<RecipeFormRoute>()?.recipeId != null }.getOrDefault(false)
    } else {
      false
    }

  val topBarTitle =
    when {
      currentDestination?.hasRoute<OrdersRoute>() == true -> "Orders"
      currentDestination?.hasRoute<ProductsRoute>() == true -> "Products"
      currentDestination?.hasRoute<ProductDetailRoute>() == true -> "Product Details"
      currentDestination?.hasRoute<ProductFormRoute>() == true ->
        if (isEditProductForm) "Edit Product" else "New Product"
      currentDestination?.hasRoute<InventoryRoute>() == true -> "Inventory"
      currentDestination?.hasRoute<RawMaterialDetailRoute>() == true -> "Raw Material Details"
      currentDestination?.hasRoute<RawMaterialFormRoute>() == true ->
        if (isEditRawMaterialForm) "Edit Raw Material" else "New Raw Material"
      currentDestination?.hasRoute<MoreRoute>() == true -> "More"
      currentDestination?.hasRoute<CustomersRoute>() == true -> "Customers"
      currentDestination?.hasRoute<CustomerDetailRoute>() == true -> "Customer Details"
      currentDestination?.hasRoute<CustomerFormRoute>() == true ->
        if (isEditCustomerForm) "Edit Customer" else "New Customer"
      currentDestination?.hasRoute<SuppliersRoute>() == true -> "Suppliers"
      currentDestination?.hasRoute<SupplierDetailRoute>() == true -> "Supplier Details"
      currentDestination?.hasRoute<SupplierFormRoute>() == true ->
        if (isEditSupplierForm) "Edit Supplier" else "New Supplier"
      currentDestination?.hasRoute<ProductionRoute>() == true -> "Production"
      currentDestination?.hasRoute<ProductionBatchFormRoute>() == true -> "New Production Batch"
      currentDestination?.hasRoute<ProductionBatchDetailRoute>() == true -> "Batch Details"
      currentDestination?.hasRoute<RecipeDetailRoute>() == true -> "Recipe Details"
      currentDestination?.hasRoute<RecipeFormRoute>() == true ->
        if (isEditRecipeForm) "Edit Recipe" else "New Recipe"
      currentDestination?.hasRoute<ReportsRoute>() == true -> "Reports"
      currentDestination?.hasRoute<SettingsRoute>() == true -> "Settings"
      else -> "Kek Batik Manager"
    }

  fun navigateTopLevel(route: Any) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      topBar = {
        TopAppBar(
          title = { Text(text = topBarTitle, style = MaterialTheme.typography.titleLarge) },
          navigationIcon = {
            val showBackButton =
              isDetailOrFormSubDestination ||
                currentDestination?.hasRoute<SuppliersRoute>() == true ||
                (!useRail && isSubHubDestination)
            if (showBackButton) {
              IconButton(
                onClick = { navController.popBackStack() },
                modifier = Modifier.testTag("top_bar_back_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                  contentDescription = "Back",
                )
              }
            }
          },
          colors =
            TopAppBarDefaults.topAppBarColors(
              containerColor = MaterialTheme.colorScheme.background,
              titleContentColor = MaterialTheme.colorScheme.onBackground,
            ),
        )
      },
      bottomBar = {
        if (!useRail && !isDetailOrFormSubDestination) {
          NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            bottomTabItems.forEach { item ->
              val isSelected =
                when (item.route) {
                  MoreRoute ->
                    currentDestination?.hasRoute<MoreRoute>() == true || isSubHubDestination
                  ProductsRoute ->
                    currentDestination?.hasRoute<ProductsRoute>() == true || isProductSubDestination
                  InventoryRoute ->
                    currentDestination?.hasRoute<InventoryRoute>() == true || isInventorySubDestination
                  else -> currentDestination?.hasRoute(item.route::class) == true
                }
              NavigationBarItem(
                selected = isSelected,
                onClick = { navigateTopLevel(item.route) },
                icon = {
                  Icon(
                    imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = item.label,
                  )
                },
                label = { Text(text = item.label, maxLines = 1) },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          NavigationRail(
            modifier = Modifier.fillMaxHeight(),
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            railItems.forEach { item ->
              val isSelected =
                when (item.route) {
                  ProductsRoute ->
                    currentDestination?.hasRoute<ProductsRoute>() == true || isProductSubDestination
                  InventoryRoute ->
                    currentDestination?.hasRoute<InventoryRoute>() == true || isInventorySubDestination
                  CustomersRoute ->
                    currentDestination?.hasRoute<CustomersRoute>() == true || isCustomerSubDestination
                  ProductionRoute ->
                    currentDestination?.hasRoute<ProductionRoute>() == true || isProductionSubDestination
                  MoreRoute ->
                    currentDestination?.hasRoute<MoreRoute>() == true || isSupplierRoute
                  else -> currentDestination?.hasRoute(item.route::class) == true
                }
              NavigationRailItem(
                selected = isSelected,
                onClick = { navigateTopLevel(item.route) },
                icon = {
                  Icon(
                    imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = item.label,
                  )
                },
                label = { Text(text = item.label, maxLines = 1) },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
          NavHost(
            navController = navController,
            startDestination = DashboardRoute,
            modifier = Modifier.fillMaxSize(),
          ) {
            composable<DashboardRoute> {
              val vm: DashboardViewModel = viewModel(factory = appContainer.viewModelFactory)
              DashboardScreen(
                viewModel = vm,
                onNavigateToOrders = { navigateTopLevel(OrdersRoute) },
                onNavigateToInventory = { navigateTopLevel(InventoryRoute) },
                onNavigateToProduction = { navController.navigate(ProductionRoute) },
                onNavigateToReports = { navController.navigate(ReportsRoute) },
              )
            }
            composable<OrdersRoute> {
              val vm: OrdersViewModel = viewModel(factory = appContainer.viewModelFactory)
              OrdersScreen(viewModel = vm)
            }
            composable<ProductsRoute> {
              val vm: ProductsViewModel = viewModel(factory = appContainer.viewModelFactory)
              ProductsScreen(
                viewModel = vm,
                onProductClick = { productId ->
                  navController.navigate(ProductDetailRoute(productId))
                },
                onCreateProductClick = {
                  navController.navigate(ProductFormRoute(productId = null))
                },
              )
            }
            composable<ProductDetailRoute> { entry ->
              val route = entry.toRoute<ProductDetailRoute>()
              val vm: ProductDetailViewModel =
                viewModel(
                  key = "product_detail_${route.productId}",
                  factory = appContainer.productDetailViewModelFactory(route.productId),
                )
              ProductDetailScreen(
                viewModel = vm,
                onEditProductClick = { productId ->
                  navController.navigate(ProductFormRoute(productId = productId))
                },
                onNavigateBack = { navController.popBackStack() },
              )
            }
            composable<ProductFormRoute> { entry ->
              val route = entry.toRoute<ProductFormRoute>()
              val vm: ProductFormViewModel =
                viewModel(
                  key = "product_form_${route.productId ?: "new"}",
                  factory = appContainer.productFormViewModelFactory(route.productId),
                )
              ProductFormScreen(
                viewModel = vm,
                onSaved = { savedId ->
                  if (route.productId == null) {
                    navController.navigate(ProductDetailRoute(savedId)) {
                      popUpTo<ProductFormRoute> { inclusive = true }
                    }
                  } else {
                    navController.popBackStack()
                  }
                },
                onCancel = { navController.popBackStack() },
              )
            }
            composable<InventoryRoute> {
              val vm: InventoryViewModel = viewModel(factory = appContainer.viewModelFactory)
              InventoryScreen(
                viewModel = vm,
                onRawMaterialClick = { rawMaterialId ->
                  navController.navigate(RawMaterialDetailRoute(rawMaterialId))
                },
                onCreateRawMaterialClick = {
                  navController.navigate(RawMaterialFormRoute(rawMaterialId = null))
                },
              )
            }
            composable<RawMaterialDetailRoute> { entry ->
              val route = entry.toRoute<RawMaterialDetailRoute>()
              val vm: RawMaterialDetailViewModel =
                viewModel(
                  key = "raw_material_detail_${route.rawMaterialId}",
                  factory = appContainer.rawMaterialDetailViewModelFactory(route.rawMaterialId),
                )
              RawMaterialDetailScreen(
                viewModel = vm,
                onEditMaterialClick = { rawMaterialId ->
                  navController.navigate(RawMaterialFormRoute(rawMaterialId = rawMaterialId))
                },
                onNavigateBack = { navController.popBackStack() },
              )
            }
            composable<RawMaterialFormRoute> { entry ->
              val route = entry.toRoute<RawMaterialFormRoute>()
              val vm: RawMaterialFormViewModel =
                viewModel(
                  key = "raw_material_form_${route.rawMaterialId ?: "new"}",
                  factory = appContainer.rawMaterialFormViewModelFactory(route.rawMaterialId),
                )
              RawMaterialFormScreen(
                viewModel = vm,
                onSaved = { savedId ->
                  if (route.rawMaterialId == null) {
                    navController.navigate(RawMaterialDetailRoute(savedId)) {
                      popUpTo<RawMaterialFormRoute> { inclusive = true }
                    }
                  } else {
                    navController.popBackStack()
                  }
                },
                onCancel = { navController.popBackStack() },
                onViewExistingMaterial = { existingId ->
                  navController.navigate(RawMaterialDetailRoute(existingId)) {
                    popUpTo<RawMaterialFormRoute> { inclusive = true }
                  }
                },
              )
            }
            composable<MoreRoute> {
              MoreHubScreen(
                onNavigateToCustomers = { navController.navigate(CustomersRoute) },
                onNavigateToSuppliers = { navController.navigate(SuppliersRoute) },
                onNavigateToProduction = { navController.navigate(ProductionRoute) },
                onNavigateToReports = { navController.navigate(ReportsRoute) },
                onNavigateToSettings = { navController.navigate(SettingsRoute) },
              )
            }
            composable<CustomersRoute> {
              val vm: CustomersViewModel = viewModel(factory = appContainer.viewModelFactory)
              CustomersScreen(
                viewModel = vm,
                onCustomerClick = { customerId ->
                  navController.navigate(CustomerDetailRoute(customerId))
                },
                onCreateCustomerClick = {
                  navController.navigate(CustomerFormRoute(customerId = null))
                },
              )
            }
            composable<CustomerDetailRoute> { entry ->
              val route = entry.toRoute<CustomerDetailRoute>()
              val vm: CustomerDetailViewModel =
                viewModel(
                  key = "customer_detail_${route.customerId}",
                  factory = appContainer.customerDetailViewModelFactory(route.customerId),
                )
              CustomerDetailScreen(
                viewModel = vm,
                onEditCustomerClick = { customerId ->
                  navController.navigate(CustomerFormRoute(customerId = customerId))
                },
                onNavigateBack = { navController.popBackStack() },
              )
            }
            composable<CustomerFormRoute> { entry ->
              val route = entry.toRoute<CustomerFormRoute>()
              val vm: CustomerFormViewModel =
                viewModel(
                  key = "customer_form_${route.customerId ?: "new"}",
                  factory = appContainer.customerFormViewModelFactory(route.customerId),
                )
              CustomerFormScreen(
                viewModel = vm,
                onSaved = { savedId ->
                  if (route.customerId == null) {
                    navController.navigate(CustomerDetailRoute(savedId)) {
                      popUpTo<CustomerFormRoute> { inclusive = true }
                    }
                  } else {
                    navController.popBackStack()
                  }
                },
                onCancel = { navController.popBackStack() },
                onViewExistingCustomer = { existingId ->
                  navController.navigate(CustomerDetailRoute(existingId)) {
                    popUpTo<CustomerFormRoute> { inclusive = true }
                  }
                },
              )
            }
            composable<SuppliersRoute> {
              val vm: SuppliersViewModel = viewModel(factory = appContainer.viewModelFactory)
              SuppliersScreen(
                viewModel = vm,
                onSupplierClick = { supplierId ->
                  navController.navigate(SupplierDetailRoute(supplierId))
                },
                onCreateSupplierClick = {
                  navController.navigate(SupplierFormRoute(supplierId = null))
                },
              )
            }
            composable<SupplierDetailRoute> { entry ->
              val route = entry.toRoute<SupplierDetailRoute>()
              val vm: SupplierDetailViewModel =
                viewModel(
                  key = "supplier_detail_${route.supplierId}",
                  factory = appContainer.supplierDetailViewModelFactory(route.supplierId),
                )
              SupplierDetailScreen(
                viewModel = vm,
                onEditSupplierClick = { supplierId ->
                  navController.navigate(SupplierFormRoute(supplierId = supplierId))
                },
                onNavigateBack = { navController.popBackStack() },
              )
            }
            composable<SupplierFormRoute> { entry ->
              val route = entry.toRoute<SupplierFormRoute>()
              val vm: SupplierFormViewModel =
                viewModel(
                  key = "supplier_form_${route.supplierId ?: "new"}",
                  factory = appContainer.supplierFormViewModelFactory(route.supplierId),
                )
              SupplierFormScreen(
                viewModel = vm,
                onSaved = { savedId ->
                  if (route.supplierId == null) {
                    navController.navigate(SupplierDetailRoute(savedId)) {
                      popUpTo<SupplierFormRoute> { inclusive = true }
                    }
                  } else {
                    navController.popBackStack()
                  }
                },
                onCancel = { navController.popBackStack() },
                onViewExistingSupplier = { existingId ->
                  navController.navigate(SupplierDetailRoute(existingId)) {
                    popUpTo<SupplierFormRoute> { inclusive = true }
                  }
                },
              )
            }
            composable<ProductionRoute> {
              val vm: ProductionViewModel = viewModel(factory = appContainer.viewModelFactory)
              ProductionScreen(
                viewModel = vm,
                onBatchClick = { batchId ->
                  navController.navigate(ProductionBatchDetailRoute(batchId))
                },
                onCreateBatchClick = {
                  navController.navigate(ProductionBatchFormRoute())
                },
                onRecipeClick = { recipeId ->
                  navController.navigate(RecipeDetailRoute(recipeId))
                },
                onCreateRecipeClick = {
                  navController.navigate(RecipeFormRoute())
                },
              )
            }
            composable<ProductionBatchFormRoute> { entry ->
              val route = entry.toRoute<ProductionBatchFormRoute>()
              val vm: ProductionBatchFormViewModel =
                viewModel(
                  key =
                    "batch_form_${route.preselectedVariantId ?: "none"}_${route.preselectedRecipeVersionId ?: "none"}",
                  factory =
                    appContainer.productionBatchFormViewModelFactory(
                      preselectedVariantId = route.preselectedVariantId,
                      preselectedRecipeVersionId = route.preselectedRecipeVersionId,
                    ),
                )
              ProductionBatchFormScreen(
                viewModel = vm,
                onBatchSaved = { savedBatchId ->
                  navController.navigate(ProductionBatchDetailRoute(savedBatchId)) {
                    popUpTo<ProductionBatchFormRoute> { inclusive = true }
                  }
                },
                onCreateRecipeShortcut = { variantId ->
                  navController.navigate(RecipeFormRoute(recipeId = null, preselectedVariantId = variantId))
                },
                onCancel = { navController.popBackStack() },
              )
            }
            composable<ProductionBatchDetailRoute> { entry ->
              val route = entry.toRoute<ProductionBatchDetailRoute>()
              val vm: ProductionBatchDetailViewModel =
                viewModel(
                  key = "batch_detail_${route.batchId}",
                  factory = appContainer.productionBatchDetailViewModelFactory(route.batchId),
                )
              ProductionBatchDetailScreen(viewModel = vm)
            }
            composable<RecipeDetailRoute> { entry ->
              val route = entry.toRoute<RecipeDetailRoute>()
              val vm: RecipeDetailViewModel =
                viewModel(
                  key = "recipe_detail_${route.recipeId}",
                  factory = appContainer.recipeDetailViewModelFactory(route.recipeId),
                )
              RecipeDetailScreen(
                viewModel = vm,
                onEditRecipeClick = { recipeId ->
                  navController.navigate(RecipeFormRoute(recipeId = recipeId))
                },
                onPlanBatchClick = { variantId, recipeVersionId ->
                  navController.navigate(
                    ProductionBatchFormRoute(
                      preselectedVariantId = variantId,
                      preselectedRecipeVersionId = recipeVersionId,
                    )
                  )
                },
              )
            }
            composable<RecipeFormRoute> { entry ->
              val route = entry.toRoute<RecipeFormRoute>()
              val vm: RecipeFormViewModel =
                viewModel(
                  key =
                    "recipe_form_${route.recipeId ?: "new"}_${route.preselectedVariantId ?: "none"}",
                  factory =
                    appContainer.recipeFormViewModelFactory(
                      recipeId = route.recipeId,
                      preselectedVariantId = route.preselectedVariantId,
                    ),
                )
              RecipeFormScreen(
                viewModel = vm,
                onSaved = { savedRecipeId ->
                  if (route.recipeId == null) {
                    navController.navigate(RecipeDetailRoute(savedRecipeId)) {
                      popUpTo<RecipeFormRoute> { inclusive = true }
                    }
                  } else {
                    navController.popBackStack()
                  }
                },
                onCancel = { navController.popBackStack() },
              )
            }
            composable<ReportsRoute> {
              val vm: ReportsViewModel = viewModel(factory = appContainer.viewModelFactory)
              ReportsScreen(viewModel = vm)
            }
            composable<SettingsRoute> {
              val vm: SettingsViewModel = viewModel(factory = appContainer.viewModelFactory)
              SettingsScreen(viewModel = vm)
            }
          }
        }
      }
    }
  }
}
