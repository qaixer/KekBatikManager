package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable object DashboardRoute

@Serializable object OrdersRoute

@Serializable object ProductsRoute

@Serializable data class ProductDetailRoute(val productId: Long)

@Serializable data class ProductFormRoute(val productId: Long? = null)

@Serializable object InventoryRoute

@Serializable object MoreRoute

@Serializable object CustomersRoute

@Serializable data class CustomerDetailRoute(val customerId: Long)

@Serializable data class CustomerFormRoute(val customerId: Long? = null)

@Serializable object SuppliersRoute

@Serializable data class SupplierDetailRoute(val supplierId: Long)

@Serializable data class SupplierFormRoute(val supplierId: Long? = null)

@Serializable object ProductionRoute

@Serializable object ReportsRoute

@Serializable object SettingsRoute
