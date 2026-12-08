package com.example.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.util.PhoneNumberNormalizer
import com.example.domain.validation.SupplierValidator

object DatabaseMigrations {
  const val CURRENT_VERSION = 4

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
   * Version 2 -> 3: Adds nullable `whatsapp_phone TEXT` (no explicit default value, matching
   * Room's nullable `CustomerEntity.whatsappPhone`) and non-unique lookup/sort indices on
   * `customers`. Conservatively normalizes valid legacy phone records and backfills
   * `whatsapp_phone` ONLY when normalization produces canonical E.164; preserves legacy NULL
   * and unparseable values verbatim with `whatsapp_phone = NULL`, leaving all customer IDs,
   * timestamps, orders, payments, and unrelated tables intact.
   */
  val MIGRATION_2_3: Migration =
    object : Migration(2, 3) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("PRAGMA foreign_keys = ON")
        DatabaseConstraintsCallback.dropPartialIndicesForRoomMigration(db)
        db.execSQL("ALTER TABLE customers ADD COLUMN whatsapp_phone TEXT")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_customers_phone ON customers(phone)")
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS index_customers_whatsapp_phone ON customers(whatsapp_phone)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_customers_updated_at ON customers(updated_at)")

        val normalizedBackfills = mutableListOf<Pair<Long, String>>()
        db.query("SELECT id, phone FROM customers WHERE phone IS NOT NULL").use { cursor ->
          while (cursor.moveToNext()) {
            val id = cursor.getLong(0)
            val rawPhone = cursor.getString(1)
            val normalizedE164 = PhoneNumberNormalizer.normalizeLegacyForMigration(rawPhone)
            if (normalizedE164 != null) {
              normalizedBackfills += id to normalizedE164
            }
          }
        }
        normalizedBackfills.forEach { (id, normalizedE164) ->
          db.execSQL(
            "UPDATE customers SET phone = ?, whatsapp_phone = ? WHERE id = ?",
            arrayOf<Any>(normalizedE164, normalizedE164, id),
          )
        }

        DatabaseConstraintsCallback.recreateTriggersOnly(db)
      }
    }

  /**
   * Version 3 -> 4: Adds nullable `whatsapp_phone TEXT` and `email TEXT` (no explicit default
   * value, matching Room's nullable `SupplierEntity` fields) and non-unique lookup/sort indices
   * on `suppliers`. Conservatively normalizes unambiguously valid legacy `phone` records while
   * preserving legacy NULL and unparseable values verbatim, leaving `whatsapp_phone = NULL`,
   * `email = NULL`, and all supplier IDs, timestamps, and `raw_materials` links intact.
   */
  val MIGRATION_3_4: Migration =
    object : Migration(3, 4) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("PRAGMA foreign_keys = ON")
        DatabaseConstraintsCallback.dropPartialIndicesForRoomMigration(db)
        db.execSQL("ALTER TABLE suppliers ADD COLUMN whatsapp_phone TEXT")
        db.execSQL("ALTER TABLE suppliers ADD COLUMN email TEXT")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_suppliers_phone ON suppliers(phone)")
        db.execSQL(
          "CREATE INDEX IF NOT EXISTS index_suppliers_whatsapp_phone ON suppliers(whatsapp_phone)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_suppliers_updated_at ON suppliers(updated_at)")

        val normalizedBackfills = mutableListOf<Pair<Long, String>>()
        db.query("SELECT id, phone FROM suppliers WHERE phone IS NOT NULL").use { cursor ->
          while (cursor.moveToNext()) {
            val id = cursor.getLong(0)
            val rawPhone = cursor.getString(1)
            val normalizedE164 = SupplierValidator.normalizeLegacyPhoneForMigration(rawPhone)
            if (normalizedE164 != null) {
              normalizedBackfills += id to normalizedE164
            }
          }
        }
        normalizedBackfills.forEach { (id, normalizedE164) ->
          db.execSQL(
            "UPDATE suppliers SET phone = ? WHERE id = ?",
            arrayOf<Any>(normalizedE164, id),
          )
        }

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
  val ALL: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)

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
