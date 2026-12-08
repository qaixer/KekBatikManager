package com.example.data.local

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Installs and maintains database-level integrity constraints that SQLite/Room annotations
 * alone cannot express:
 * - Foreign key enforcement (`PRAGMA foreign_keys = ON`) on create and open.
 * - Partial unique indexes (SKU non-null uniqueness, single primary product/variant image,
 *   single current recipe version, single ACTIVE reservation per order item, single full
 *   ORDER_OUT fulfillment per order item).
 * - BEFORE INSERT / BEFORE UPDATE validation triggers enforcing positive/non-negative
 *   values, movement sign directions, recipe-to-variant ownership, wastage target exclusivity
 *   and batch consistency, reservation bounds/variant ownership, and order fulfillment caps.
 *
 * Maintenance contract: Every Room Migration registered in [DatabaseMigrations] that alters
 * or recreates any constrained table must invoke [recreateAllConstraints] (or use
 * [DatabaseMigrations.migration]) so all documented indexes and triggers remain active.
 */
class DatabaseConstraintsCallback : RoomDatabase.Callback() {

  override fun onCreate(db: SupportSQLiteDatabase) {
    super.onCreate(db)
    db.execSQL("PRAGMA foreign_keys = ON")
    applyPartialIndicesAndTriggers(db)
  }

  override fun onOpen(db: SupportSQLiteDatabase) {
    super.onOpen(db)
    if (!db.inTransaction()) {
      db.setForeignKeyConstraintsEnabled(true)
    }
    db.execSQL("PRAGMA foreign_keys = ON")
    // Re-ensures all 6 custom partial unique indexes (dropped during Room onMigrate before
    // TableInfo schema validation) and all 29 triggers are active before any query executes.
    applyPartialIndicesAndTriggers(db)
  }

  companion object {
    val REQUIRED_PARTIAL_INDEX_NAMES: List<String> =
      listOf(
        "idx_unique_variant_sku_nonnull",
        "idx_unique_primary_product_image",
        "idx_unique_primary_variant_image",
        "idx_unique_current_recipe_version",
        "idx_unique_active_reservation_per_item",
        "idx_unique_order_item_fulfillment_out",
      )

    val REQUIRED_TRIGGER_NAMES: List<String> =
      listOf(
        "trg_customers_validate_ins",
        "trg_customers_validate_upd",
        "trg_suppliers_validate_ins",
        "trg_suppliers_validate_upd",
        "trg_product_variants_validate_ins",
        "trg_product_variants_validate_upd",
        "trg_product_images_validate_ins",
        "trg_product_images_validate_upd",
        "trg_orders_validate_ins",
        "trg_orders_validate_upd",
        "trg_order_items_validate_ins",
        "trg_order_items_validate_upd",
        "trg_payments_validate_ins",
        "trg_payments_validate_upd",
        "trg_raw_materials_validate_ins",
        "trg_raw_materials_validate_upd",
        "trg_stock_movements_validate_ins",
        "trg_stock_movements_validate_upd",
        "trg_recipes_validate_upd",
        "trg_recipe_versions_validate_ins",
        "trg_recipe_versions_validate_upd",
        "trg_recipe_items_validate_ins",
        "trg_recipe_items_validate_upd",
        "trg_production_batches_validate_ins",
        "trg_production_batches_validate_upd",
        "trg_production_usage_validate_ins",
        "trg_production_usage_validate_upd",
        "trg_finished_goods_movements_validate_ins",
        "trg_finished_goods_movements_validate_upd",
        "trg_stock_reservations_validate_ins",
        "trg_stock_reservations_validate_upd",
        "trg_wastage_records_validate_ins",
        "trg_wastage_records_validate_upd",
      )

    /**
     * Drops custom partial unique indexes (which cannot be declared in Room's @Index annotation)
     * so Room's post-migration TableInfo schema validation succeeds. [onOpen] immediately
     * recreates them after validation completes.
     */
    fun dropPartialIndicesForRoomMigration(db: SupportSQLiteDatabase) {
      REQUIRED_PARTIAL_INDEX_NAMES.forEach { indexName ->
        db.execSQL("DROP INDEX IF EXISTS $indexName")
      }
    }

    /**
     * Drops and recreates all documented validation triggers without adding partial indexes
     * (safe to run inside Room's Migration.migrate prior to TableInfo schema validation).
     */
    fun recreateTriggersOnly(db: SupportSQLiteDatabase) {
      REQUIRED_TRIGGER_NAMES.forEach { triggerName ->
        db.execSQL("DROP TRIGGER IF EXISTS $triggerName")
      }
      applyValidationTriggers(db)
    }

    /**
     * Drops and recreates all documented partial indexes and validation triggers.
     * Call this at the end of future Room migrations that modify constrained tables.
     */
    fun recreateAllConstraints(db: SupportSQLiteDatabase) {
      REQUIRED_TRIGGER_NAMES.forEach { triggerName ->
        db.execSQL("DROP TRIGGER IF EXISTS $triggerName")
      }
      REQUIRED_PARTIAL_INDEX_NAMES.forEach { indexName ->
        db.execSQL("DROP INDEX IF EXISTS $indexName")
      }
      applyPartialIndicesAndTriggers(db)
    }

    fun applyPartialIndicesAndTriggers(db: SupportSQLiteDatabase) {
      applyPartialIndices(db)
      applyValidationTriggers(db)
    }

    fun applyPartialIndices(db: SupportSQLiteDatabase) {
      // Partial unique indexes
      db.execSQL(
        """
        CREATE UNIQUE INDEX IF NOT EXISTS idx_unique_variant_sku_nonnull
        ON product_variants(sku)
        WHERE sku IS NOT NULL AND sku != ''
        """.trimIndent()
      )
      db.execSQL(
        """
        CREATE UNIQUE INDEX IF NOT EXISTS idx_unique_primary_product_image
        ON product_images(product_id)
        WHERE product_variant_id IS NULL AND is_primary = 1
        """.trimIndent()
      )
      db.execSQL(
        """
        CREATE UNIQUE INDEX IF NOT EXISTS idx_unique_primary_variant_image
        ON product_images(product_variant_id)
        WHERE product_variant_id IS NOT NULL AND is_primary = 1
        """.trimIndent()
      )
      db.execSQL(
        """
        CREATE UNIQUE INDEX IF NOT EXISTS idx_unique_current_recipe_version
        ON recipe_versions(recipe_id)
        WHERE is_current = 1
        """.trimIndent()
      )
      db.execSQL(
        """
        CREATE UNIQUE INDEX IF NOT EXISTS idx_unique_active_reservation_per_item
        ON stock_reservations(order_item_id)
        WHERE status = 'ACTIVE'
        """.trimIndent()
      )
      db.execSQL(
        """
        CREATE UNIQUE INDEX IF NOT EXISTS idx_unique_order_item_fulfillment_out
        ON finished_goods_movements(order_id, source_id)
        WHERE movement_type = 'ORDER_OUT'
          AND source_type = 'ORDER_ITEM'
          AND order_id IS NOT NULL
          AND source_id IS NOT NULL
        """.trimIndent()
      )
    }

    private fun isInvalidE164Sql(col: String): String =
      "($col IS NULL OR LENGTH($col) NOT BETWEEN 8 AND 16 OR SUBSTR($col, 1, 1) != '+' OR SUBSTR($col, 2, 1) NOT GLOB '[1-9]' OR SUBSTR($col, 2) GLOB '*[^0-9]*')"

    fun applyValidationTriggers(db: SupportSQLiteDatabase) {
      // Canonical E.164 & non-blank name validation on customers
      db.execSQL(
        """
        CREATE TRIGGER IF NOT EXISTS trg_customers_validate_ins
        BEFORE INSERT ON customers
        FOR EACH ROW
        WHEN TRIM(NEW.name) = ''
          OR ${isInvalidE164Sql("NEW.phone")}
          OR (NEW.whatsapp_phone IS NOT NULL AND ${isInvalidE164Sql("NEW.whatsapp_phone")})
        BEGIN
          SELECT RAISE(ABORT, 'Invalid customers values: non-blank name and canonical E.164 phone/whatsapp_phone required');
        END;
        """.trimIndent()
      )

      db.execSQL(
        """
        CREATE TRIGGER IF NOT EXISTS trg_customers_validate_upd
        BEFORE UPDATE ON customers
        FOR EACH ROW
        WHEN TRIM(NEW.name) = ''
          OR (NEW.whatsapp_phone IS NOT NULL AND ${isInvalidE164Sql("NEW.whatsapp_phone")})
          OR (
            ${isInvalidE164Sql("NEW.phone")}
            AND NOT (
              ${isInvalidE164Sql("OLD.phone")}
              AND NEW.is_active != OLD.is_active
              AND NEW.phone IS OLD.phone
              AND NEW.name = OLD.name
              AND NEW.whatsapp_phone IS OLD.whatsapp_phone
              AND NEW.address IS OLD.address
              AND NEW.notes IS OLD.notes
            )
          )
        BEGIN
          SELECT RAISE(ABORT, 'Invalid customers update: non-blank name and canonical E.164 phone/whatsapp_phone required');
        END;
        """.trimIndent()
      )

      // Safe structural validation on suppliers (full E.164 & email rules enforced by PhoneNumberNormalizer + SupplierValidator)
      db.execSQL(
        """
        CREATE TRIGGER IF NOT EXISTS trg_suppliers_validate_ins
        BEFORE INSERT ON suppliers
        FOR EACH ROW
        WHEN TRIM(NEW.name) = ''
          OR NEW.phone IS NULL
          OR TRIM(NEW.phone) = ''
          OR (NEW.whatsapp_phone IS NOT NULL AND TRIM(NEW.whatsapp_phone) = '')
          OR (NEW.email IS NOT NULL AND TRIM(NEW.email) = '')
        BEGIN
          SELECT RAISE(ABORT, 'Invalid suppliers values: non-blank name, non-blank phone, and non-blank optional fields required');
        END;
        """.trimIndent()
      )

      db.execSQL(
        """
        CREATE TRIGGER IF NOT EXISTS trg_suppliers_validate_upd
        BEFORE UPDATE ON suppliers
        FOR EACH ROW
        WHEN TRIM(NEW.name) = ''
          OR (NEW.whatsapp_phone IS NOT NULL AND TRIM(NEW.whatsapp_phone) = '')
          OR (NEW.email IS NOT NULL AND TRIM(NEW.email) = '')
          OR (
            (NEW.phone IS NULL OR TRIM(NEW.phone) = '')
            AND NOT (
              (OLD.phone IS NULL OR TRIM(OLD.phone) = '')
              AND NEW.is_active != OLD.is_active
              AND NEW.phone IS OLD.phone
              AND NEW.name = OLD.name
              AND NEW.contact_person IS OLD.contact_person
              AND NEW.whatsapp_phone IS OLD.whatsapp_phone
              AND NEW.email IS OLD.email
              AND NEW.address IS OLD.address
              AND NEW.notes IS OLD.notes
            )
          )
        BEGIN
          SELECT RAISE(ABORT, 'Invalid suppliers update: non-blank name and phone required');
        END;
        """.trimIndent()
      )

      // Guard against reassigning a Recipe to another ProductVariant once ProductionBatches reference its versions
      db.execSQL(
        """
        CREATE TRIGGER IF NOT EXISTS trg_recipes_validate_upd
        BEFORE UPDATE ON recipes
        FOR EACH ROW
        WHEN NEW.product_variant_id != OLD.product_variant_id
          AND EXISTS (
            SELECT 1 FROM production_batches pb
            INNER JOIN recipe_versions rv ON rv.id = pb.recipe_version_id
            WHERE rv.recipe_id = NEW.id
          )
        BEGIN
          SELECT RAISE(ABORT, 'Cannot change recipe product_variant_id while production_batches reference it');
        END;
        """.trimIndent()
      )

      // Validation triggers (BEFORE INSERT and BEFORE UPDATE)
      listOf("INSERT", "UPDATE").forEach { op ->
        val suffix = if (op == "INSERT") "ins" else "upd"
        val excludeSelfClause = if (op == "INSERT") "" else "AND id != OLD.id"

        db.execSQL(
          """
          CREATE TRIGGER IF NOT EXISTS trg_product_variants_validate_$suffix
          BEFORE $op ON product_variants
          FOR EACH ROW
          WHEN NEW.selling_price_sen <= 0
            OR TRIM(NEW.variant_name) = ''
            OR (NEW.weight_grams IS NOT NULL AND NEW.weight_grams <= 0)
            OR EXISTS (
              SELECT 1 FROM product_variants
              WHERE product_id = NEW.product_id
                AND LOWER(TRIM(variant_name)) = LOWER(TRIM(NEW.variant_name))
                $excludeSelfClause
            )
          BEGIN
            SELECT RAISE(ABORT, 'Invalid product_variants values: positive price, non-blank unique variant name, and positive optional weight required');
          END;
          """.trimIndent()
        )

        db.execSQL(
          """
          CREATE TRIGGER IF NOT EXISTS trg_product_images_validate_$suffix
          BEFORE $op ON product_images
          FOR EACH ROW
          WHEN NEW.file_size_bytes <= 0 OR (
            NEW.product_variant_id IS NOT NULL AND
            COALESCE((SELECT product_id FROM product_variants WHERE id = NEW.product_variant_id), -1) != NEW.product_id
          )
          BEGIN
            SELECT RAISE(ABORT, 'Invalid product_images: file_size_bytes > 0 and variant must belong to product');
          END;
          """.trimIndent()
        )

        val archivedCustomerGuard =
          if (op == "INSERT") {
            "OR (NEW.customer_id IS NOT NULL AND COALESCE((SELECT is_active FROM customers WHERE id = NEW.customer_id), 0) != 1)"
          } else {
            "OR (COALESCE(NEW.customer_id, -1) != COALESCE(OLD.customer_id, -1) AND NEW.customer_id IS NOT NULL AND COALESCE((SELECT is_active FROM customers WHERE id = NEW.customer_id), 0) != 1)"
          }

        db.execSQL(
          """
          CREATE TRIGGER IF NOT EXISTS trg_orders_validate_$suffix
          BEFORE $op ON orders
          FOR EACH ROW
          WHEN NEW.subtotal_sen < 0
            OR NEW.discount_sen < 0
            OR NEW.delivery_fee_sen < 0
            OR NEW.total_amount_sen < 0
            $archivedCustomerGuard
          BEGIN
            SELECT RAISE(ABORT, 'Invalid orders monetary values or archived customer linkage');
          END;
          """.trimIndent()
        )

        if (op == "INSERT") {
          db.execSQL(
            """
            CREATE TRIGGER IF NOT EXISTS trg_order_items_validate_ins
            BEFORE INSERT ON order_items
            FOR EACH ROW
            WHEN NEW.quantity <= 0 OR NEW.unit_price_sen < 0 OR NEW.discount_sen < 0 OR NEW.subtotal_sen < 0
            BEGIN
              SELECT RAISE(ABORT, 'Invalid order_items quantity or monetary values');
            END;
            """.trimIndent()
          )
        } else {
          db.execSQL(
            """
            CREATE TRIGGER IF NOT EXISTS trg_order_items_validate_upd
            BEFORE UPDATE ON order_items
            FOR EACH ROW
            WHEN NEW.quantity <= 0
              OR NEW.unit_price_sen < 0
              OR NEW.discount_sen < 0
              OR NEW.subtotal_sen < 0
              OR COALESCE(
                (SELECT SUM(reserved_units) FROM stock_reservations WHERE order_item_id = NEW.id AND status = 'ACTIVE'),
                0
              ) > NEW.quantity
              OR (
                COALESCE(NEW.product_variant_id, -1) != COALESCE(OLD.product_variant_id, -1)
                AND EXISTS (SELECT 1 FROM stock_reservations WHERE order_item_id = NEW.id)
              )
            BEGIN
              SELECT RAISE(ABORT, 'Invalid order_items update: quantity below active reservation or variant mismatch');
            END;
            """.trimIndent()
          )
        }

        db.execSQL(
          """
          CREATE TRIGGER IF NOT EXISTS trg_payments_validate_$suffix
          BEFORE $op ON payments
          FOR EACH ROW
          WHEN NEW.amount_sen <= 0
          BEGIN
            SELECT RAISE(ABORT, 'Invalid payments amount_sen: must be > 0');
          END;
          """.trimIndent()
        )

        val supplierGuard =
          if (op == "INSERT") {
            """
            OR (
              NEW.default_supplier_id IS NOT NULL
              AND (
                COALESCE((SELECT is_active FROM suppliers WHERE id = NEW.default_supplier_id), 0) != 1
                OR TRIM(COALESCE((SELECT phone FROM suppliers WHERE id = NEW.default_supplier_id), '')) = ''
              )
            )
            """.trimIndent()
          } else {
            """
            OR (
              COALESCE(NEW.default_supplier_id, -1) != COALESCE(OLD.default_supplier_id, -1)
              AND NEW.default_supplier_id IS NOT NULL
              AND (
                COALESCE((SELECT is_active FROM suppliers WHERE id = NEW.default_supplier_id), 0) != 1
                OR TRIM(COALESCE((SELECT phone FROM suppliers WHERE id = NEW.default_supplier_id), '')) = ''
              )
            )
            """.trimIndent()
          }

        db.execSQL(
          """
          CREATE TRIGGER IF NOT EXISTS trg_raw_materials_validate_$suffix
          BEFORE $op ON raw_materials
          FOR EACH ROW
          WHEN NEW.reorder_threshold_base < 0
            OR NEW.reference_cost_sen < 0
            OR NEW.reference_qty_base <= 0
            $supplierGuard
          BEGIN
            SELECT RAISE(ABORT, 'Invalid raw_materials thresholds, cost basis, or supplier linkage');
          END;
          """.trimIndent()
        )

        // P0: Raw material movement direction sign rules
        db.execSQL(
          """
          CREATE TRIGGER IF NOT EXISTS trg_stock_movements_validate_$suffix
          BEFORE $op ON stock_movements
          FOR EACH ROW
          WHEN NEW.quantity_delta_base = 0
            OR NEW.total_cost_sen < 0
            OR (NEW.movement_type = 'PURCHASE_IN' AND NEW.quantity_delta_base <= 0)
            OR (NEW.movement_type IN ('PRODUCTION_OUT', 'WASTAGE_OUT', 'SUPPLIER_RETURN_OUT') AND NEW.quantity_delta_base >= 0)
            OR (NEW.movement_type NOT IN ('PURCHASE_IN', 'PRODUCTION_OUT', 'WASTAGE_OUT', 'SUPPLIER_RETURN_OUT', 'ADJUSTMENT'))
          BEGIN
            SELECT RAISE(ABORT, 'Invalid stock_movements direction, delta, or cost');
          END;
          """.trimIndent()
        )

        db.execSQL(
          """
          CREATE TRIGGER IF NOT EXISTS trg_recipe_versions_validate_$suffix
          BEFORE $op ON recipe_versions
          FOR EACH ROW
          WHEN NEW.version_number <= 0 OR NEW.yield_units <= 0 OR (NEW.yield_weight_grams IS NOT NULL AND NEW.yield_weight_grams <= 0)
          BEGIN
            SELECT RAISE(ABORT, 'Invalid recipe_versions values');
          END;
          """.trimIndent()
        )

        db.execSQL(
          """
          CREATE TRIGGER IF NOT EXISTS trg_recipe_items_validate_$suffix
          BEFORE $op ON recipe_items
          FOR EACH ROW
          WHEN NEW.quantity_required_base <= 0
          BEGIN
            SELECT RAISE(ABORT, 'Invalid recipe_items quantity_required_base');
          END;
          """.trimIndent()
        )

        // P0: Production batch validation including RecipeVersion -> Recipe -> product_variant_id ownership
        db.execSQL(
          """
          CREATE TRIGGER IF NOT EXISTS trg_production_batches_validate_$suffix
          BEFORE $op ON production_batches
          FOR EACH ROW
          WHEN NEW.planned_units <= 0
            OR NEW.actual_units_produced < 0
            OR NEW.total_production_cost_sen < 0
            OR (NEW.production_method = 'MADE_TO_ORDER' AND NEW.order_id IS NULL)
            OR (NEW.status = 'COMPLETED' AND NEW.actual_units_produced <= 0)
            OR (
              NEW.recipe_version_id IS NOT NULL AND
              COALESCE(
                (SELECT r.product_variant_id
                 FROM recipe_versions rv
                 INNER JOIN recipes r ON r.id = rv.recipe_id
                 WHERE rv.id = NEW.recipe_version_id),
                -1
              ) != NEW.product_variant_id
            )
          BEGIN
            SELECT RAISE(ABORT, 'Invalid production_batches state, quantities, order linkage, or recipe ownership');
          END;
          """.trimIndent()
        )

        db.execSQL(
          """
          CREATE TRIGGER IF NOT EXISTS trg_production_usage_validate_$suffix
          BEFORE $op ON production_material_usage
          FOR EACH ROW
          WHEN NEW.planned_quantity_base <= 0
            OR NEW.actual_quantity_used_base < 0
            OR NEW.cost_basis_sen < 0
            OR NEW.cost_basis_qty_base <= 0
            OR NEW.total_cost_sen < 0
          BEGIN
            SELECT RAISE(ABORT, 'Invalid production_material_usage quantities or cost basis');
          END;
          """.trimIndent()
        )

        // P1: Finished goods movement direction + order fulfillment deduplication/quantity cap
        db.execSQL(
          """
          CREATE TRIGGER IF NOT EXISTS trg_finished_goods_movements_validate_$suffix
          BEFORE $op ON finished_goods_movements
          FOR EACH ROW
          WHEN NEW.quantity_delta = 0
            OR (NEW.movement_type IN ('PRODUCTION_IN', 'CUSTOMER_RETURN_IN') AND NEW.quantity_delta <= 0)
            OR (NEW.movement_type IN ('ORDER_OUT', 'WASTAGE_OUT') AND NEW.quantity_delta >= 0)
            OR (NEW.movement_type NOT IN ('PRODUCTION_IN', 'CUSTOMER_RETURN_IN', 'ORDER_OUT', 'WASTAGE_OUT', 'ADJUSTMENT'))
            OR (
              NEW.movement_type = 'ORDER_OUT'
              AND NEW.source_type = 'ORDER_ITEM'
              AND NEW.source_id IS NOT NULL
              AND (
                COALESCE((SELECT order_id FROM order_items WHERE id = NEW.source_id), -1) != COALESCE(NEW.order_id, -2)
                OR COALESCE((SELECT product_variant_id FROM order_items WHERE id = NEW.source_id), -1) != NEW.product_variant_id
                OR (
                  COALESCE(
                    (SELECT SUM(-quantity_delta)
                     FROM finished_goods_movements
                     WHERE movement_type = 'ORDER_OUT'
                       AND source_type = 'ORDER_ITEM'
                       AND source_id = NEW.source_id
                       $excludeSelfClause),
                    0
                  ) + (-NEW.quantity_delta)
                ) > COALESCE((SELECT quantity FROM order_items WHERE id = NEW.source_id), 0)
              )
            )
          BEGIN
            SELECT RAISE(ABORT, 'Invalid finished_goods_movements direction or order fulfillment bounds');
          END;
          """.trimIndent()
        )

        // P1: Reservation bounds (<= OrderItem.quantity) and variant ownership
        db.execSQL(
          """
          CREATE TRIGGER IF NOT EXISTS trg_stock_reservations_validate_$suffix
          BEFORE $op ON stock_reservations
          FOR EACH ROW
          WHEN NEW.reserved_units <= 0
            OR COALESCE((SELECT quantity FROM order_items WHERE id = NEW.order_item_id), 0) < NEW.reserved_units
            OR COALESCE((SELECT product_variant_id FROM order_items WHERE id = NEW.order_item_id), -1) != NEW.product_variant_id
          BEGIN
            SELECT RAISE(ABORT, 'Invalid stock_reservations: reserved_units exceeds OrderItem quantity or variant mismatch');
          END;
          """.trimIndent()
        )

        // P0: Wastage target exclusivity and productionBatchId consistency
        db.execSQL(
          """
          CREATE TRIGGER IF NOT EXISTS trg_wastage_records_validate_$suffix
          BEFORE $op ON wastage_records
          FOR EACH ROW
          WHEN NEW.quantity_base_or_units <= 0
            OR NEW.estimated_loss_sen < 0
            OR NEW.target_type NOT IN ('RAW_MATERIAL', 'FINISHED_GOOD')
            OR (NEW.target_type = 'RAW_MATERIAL' AND (NEW.raw_material_id IS NULL OR NEW.product_variant_id IS NOT NULL))
            OR (NEW.target_type = 'FINISHED_GOOD' AND (NEW.product_variant_id IS NULL OR NEW.raw_material_id IS NOT NULL))
            OR (
              NEW.target_type = 'FINISHED_GOOD'
              AND NEW.production_batch_id IS NOT NULL
              AND COALESCE((SELECT product_variant_id FROM production_batches WHERE id = NEW.production_batch_id), -1) != NEW.product_variant_id
            )
            OR (
              NEW.target_type = 'RAW_MATERIAL'
              AND NEW.production_batch_id IS NOT NULL
              AND EXISTS (SELECT 1 FROM production_material_usage WHERE production_batch_id = NEW.production_batch_id)
              AND NOT EXISTS (
                SELECT 1 FROM production_material_usage
                WHERE production_batch_id = NEW.production_batch_id
                  AND raw_material_id = NEW.raw_material_id
              )
            )
          BEGIN
            SELECT RAISE(ABORT, 'Invalid wastage_records target exclusivity, batch consistency, quantity, or loss');
          END;
          """.trimIndent()
        )
      }
    }
  }
}
