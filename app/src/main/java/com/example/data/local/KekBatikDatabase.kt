package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.local.converter.DatabaseConverters
import com.example.data.local.dao.CustomerDao
import com.example.data.local.dao.DashboardDao
import com.example.data.local.dao.InventoryDao
import com.example.data.local.dao.MaintenanceDao
import com.example.data.local.dao.OrderDao
import com.example.data.local.dao.ProductDao
import com.example.data.local.dao.ProductionDao
import com.example.data.local.dao.RecipeDao
import com.example.data.local.dao.SupplierDao
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.FinishedGoodsMovementEntity
import com.example.data.local.entity.OrderEntity
import com.example.data.local.entity.OrderItemEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductImageEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.ProductionBatchEntity
import com.example.data.local.entity.ProductionMaterialUsageEntity
import com.example.data.local.entity.RawMaterialEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RecipeItemEntity
import com.example.data.local.entity.RecipeVersionEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.entity.StockReservationEntity
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.entity.WastageRecordEntity

@Database(
  entities =
    [
      CustomerEntity::class,
      ProductEntity::class,
      ProductVariantEntity::class,
      ProductImageEntity::class,
      OrderEntity::class,
      OrderItemEntity::class,
      PaymentEntity::class,
      SupplierEntity::class,
      RawMaterialEntity::class,
      StockMovementEntity::class,
      RecipeEntity::class,
      RecipeVersionEntity::class,
      RecipeItemEntity::class,
      ProductionBatchEntity::class,
      ProductionMaterialUsageEntity::class,
      FinishedGoodsMovementEntity::class,
      StockReservationEntity::class,
      WastageRecordEntity::class,
    ],
  version = DatabaseMigrations.CURRENT_VERSION,
  exportSchema = true,
)
@TypeConverters(DatabaseConverters::class)
abstract class KekBatikDatabase : RoomDatabase() {
  abstract fun customerDao(): CustomerDao
  abstract fun productDao(): ProductDao
  abstract fun orderDao(): OrderDao
  abstract fun inventoryDao(): InventoryDao
  abstract fun recipeDao(): RecipeDao
  abstract fun productionDao(): ProductionDao
  abstract fun dashboardDao(): DashboardDao
  abstract fun maintenanceDao(): MaintenanceDao
  abstract fun supplierDao(): SupplierDao

  companion object {
    const val DATABASE_NAME = "kek_batik_manager.db"

    fun buildDiskDatabase(context: Context): KekBatikDatabase {
      return Room.databaseBuilder(
          context.applicationContext,
          KekBatikDatabase::class.java,
          DATABASE_NAME,
        )
        .addCallback(DatabaseConstraintsCallback())
        .addMigrations(*DatabaseMigrations.ALL)
        .build()
    }

    fun buildInMemoryDatabase(context: Context, allowMainThreadQueries: Boolean = false): KekBatikDatabase {
      val builder =
        Room.inMemoryDatabaseBuilder(context.applicationContext, KekBatikDatabase::class.java)
          .addCallback(DatabaseConstraintsCallback())
      if (allowMainThreadQueries) {
        builder.allowMainThreadQueries()
      }
      return builder.build()
    }
  }
}
