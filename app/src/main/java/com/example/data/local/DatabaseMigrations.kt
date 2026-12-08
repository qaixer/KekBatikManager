package com.example.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseMigrations {
  const val CURRENT_VERSION = 2

  /**
   * Version 1 -> 2: Tightens `product_variants` validation triggers to enforce
   * strictly positive `selling_price_sen > 0`, non-blank `variant_name`, and
   * case-insensitive trimmed variant name uniqueness within the same product.
   * No table or column DDL changes; existing historical rows are preserved.
   *
   * Drops custom partial unique indexes before Room's post-migration `TableInfo` schema
   * validation runs; [DatabaseConstraintsCallback.onOpen] immediately restores all 6 partial
   * unique indexes once validation succeeds and before any DAO query executes.
   */
  val MIGRATION_1_2: Migration =
    object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("PRAGMA foreign_keys = ON")
        DatabaseConstraintsCallback.dropPartialIndicesForRoomMigration(db)
        DatabaseConstraintsCallback.recreateTriggersOnly(db)
      }
    }

  /**
   * Central registry for Room schema migrations.
   *
   * Maintenance policy:
   * - Define every future schema upgrade using [migration] below so that after schema DDL
   *   completes, all documented partial unique indexes and validation triggers in
   *   [DatabaseConstraintsCallback] are automatically reapplied and verified.
   */
  val ALL: Array<Migration> = arrayOf(MIGRATION_1_2)

  /**
   * Builder for future Room migrations that guarantees [PRAGMA foreign_keys = ON] and
   * reapplies all partial unique indexes and triggers after schema changes.
   */
  fun migration(
    startVersion: Int,
    endVersion: Int,
    migrateSchema: (SupportSQLiteDatabase) -> Unit,
  ): Migration =
    object : Migration(startVersion, endVersion) {
      override fun migrate(db: SupportSQLiteDatabase) {
        migrateSchema(db)
        reapplyConstraintsAfterMigration(db)
      }
    }

  fun reapplyConstraintsAfterMigration(db: SupportSQLiteDatabase) {
    db.execSQL("PRAGMA foreign_keys = ON")
    DatabaseConstraintsCallback.recreateAllConstraints(db)
  }
}
