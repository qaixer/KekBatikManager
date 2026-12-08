package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable object DashboardRoute

@Serializable object OrdersRoute

@Serializable object ProductsRoute

@Serializable data class ProductDetailRoute(val productId: Long)

@Serializable data class ProductFormRoute(val productId: Long? = null)

@Serializable object InventoryRoute

@Serializable data class RawMaterialDetailRoute(val rawMaterialId: Long)

@Serializable data class RawMaterialFormRoute(val rawMaterialId: Long? = null)

@Serializable object MoreRoute

@Serializable object CustomersRoute

@Serializable data class CustomerDetailRoute(val customerId: Long)

@Serializable data class CustomerFormRoute(val customerId: Long? = null)

@Serializable object SuppliersRoute

@Serializable data class SupplierDetailRoute(val supplierId: Long)

@Serializable data class SupplierFormRoute(val supplierId: Long? = null)

@Serializable object ProductionRoute

@Serializable
data class ProductionBatchFormRoute(
  val preselectedVariantId: Long? = null,
  val preselectedRecipeVersionId: Long? = null,
)

@Serializable data class ProductionBatchDetailRoute(val batchId: Long)

@Serializable data class RecipeDetailRoute(val recipeId: Long)

@Serializable
data class RecipeFormRoute(
  val recipeId: Long? = null,
  val preselectedVariantId: Long? = null,
)

@Serializable object ReportsRoute

@Serializable object SettingsRoute
