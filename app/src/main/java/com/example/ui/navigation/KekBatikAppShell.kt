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
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.BakeryDining
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreHoriz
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
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ProductFormScreen
import com.example.ui.screens.ProductionScreen
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.InventoryViewModel
import com.example.ui.viewmodel.OrdersViewModel
import com.example.ui.viewmodel.ProductDetailViewModel
import com.example.ui.viewmodel.ProductFormViewModel
import com.example.ui.viewmodel.ProductionViewModel
import com.example.ui.viewmodel.ProductsViewModel
import com.example.ui.viewmodel.ReportsViewModel
import com.example.ui.viewmodel.SettingsViewModel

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
    )

  val isSubHubDestination =
    currentDestination?.hasRoute<ProductionRoute>() == true ||
      currentDestination?.hasRoute<ReportsRoute>() == true ||
      currentDestination?.hasRoute<SettingsRoute>() == true

  val isProductSubDestination =
    currentDestination?.hasRoute<ProductDetailRoute>() == true ||
      currentDestination?.hasRoute<ProductFormRoute>() == true

  val isEditProductForm =
    if (currentDestination?.hasRoute<ProductFormRoute>() == true) {
      runCatching { backStackEntry?.toRoute<ProductFormRoute>()?.productId != null }.getOrDefault(false)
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
      currentDestination?.hasRoute<MoreRoute>() == true -> "More"
      currentDestination?.hasRoute<ProductionRoute>() == true -> "Production"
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
            if (isProductSubDestination || (!useRail && isSubHubDestination)) {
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
        if (!useRail && !isProductSubDestination) {
          NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            bottomTabItems.forEach { item ->
              val isSelected =
                when (item.route) {
                  MoreRoute ->
                    currentDestination?.hasRoute<MoreRoute>() == true || isSubHubDestination
                  ProductsRoute ->
                    currentDestination?.hasRoute<ProductsRoute>() == true || isProductSubDestination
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
              InventoryScreen(viewModel = vm)
            }
            composable<MoreRoute> {
              MoreHubScreen(
                onNavigateToProduction = { navController.navigate(ProductionRoute) },
                onNavigateToReports = { navController.navigate(ReportsRoute) },
                onNavigateToSettings = { navController.navigate(SettingsRoute) },
              )
            }
            composable<ProductionRoute> {
              val vm: ProductionViewModel = viewModel(factory = appContainer.viewModelFactory)
              ProductionScreen(viewModel = vm)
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
