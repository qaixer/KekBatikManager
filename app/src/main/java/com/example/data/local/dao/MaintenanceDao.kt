package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Query

@Dao
interface MaintenanceDao {
  @Query("SELECT COUNT(*) FROM customers")
  suspend fun countCustomers(): Int

  @Query("SELECT COUNT(*) FROM products")
  suspend fun countProducts(): Int

  @Query("SELECT COUNT(*) FROM product_variants")
  suspend fun countProductVariants(): Int

  @Query("SELECT COUNT(*) FROM product_images")
  suspend fun countProductImages(): Int

  @Query("SELECT COUNT(*) FROM orders")
  suspend fun countOrders(): Int

  @Query("SELECT COUNT(*) FROM order_items")
  suspend fun countOrderItems(): Int

  @Query("SELECT COUNT(*) FROM payments")
  suspend fun countPayments(): Int

  @Query("SELECT COUNT(*) FROM suppliers")
  suspend fun countSuppliers(): Int

  @Query("SELECT COUNT(*) FROM raw_materials")
  suspend fun countRawMaterials(): Int

  @Query("SELECT COUNT(*) FROM stock_movements")
  suspend fun countStockMovements(): Int

  @Query("SELECT COUNT(*) FROM recipes")
  suspend fun countRecipes(): Int

  @Query("SELECT COUNT(*) FROM recipe_versions")
  suspend fun countRecipeVersions(): Int

  @Query("SELECT COUNT(*) FROM recipe_items")
  suspend fun countRecipeItems(): Int

  @Query("SELECT COUNT(*) FROM production_batches")
  suspend fun countProductionBatches(): Int

  @Query("SELECT COUNT(*) FROM production_material_usage")
  suspend fun countProductionMaterialUsages(): Int

  @Query("SELECT COUNT(*) FROM finished_goods_movements")
  suspend fun countFinishedGoodsMovements(): Int

  @Query("SELECT COUNT(*) FROM stock_reservations")
  suspend fun countStockReservations(): Int

  @Query("SELECT COUNT(*) FROM wastage_records")
  suspend fun countWastageRecords(): Int
}
