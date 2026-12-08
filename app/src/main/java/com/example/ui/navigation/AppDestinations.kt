package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable object DashboardRoute

@Serializable object OrdersRoute

@Serializable object ProductsRoute

@Serializable data class ProductDetailRoute(val productId: Long)

@Serializable data class ProductFormRoute(val productId: Long? = null)

@Serializable object InventoryRoute

@Serializable object MoreRoute

@Serializable object ProductionRoute

@Serializable object ReportsRoute

@Serializable object SettingsRoute
