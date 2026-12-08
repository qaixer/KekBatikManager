package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import com.example.data.local.model.FinishedGoodsTotalsProjection
import com.example.data.local.model.LowStockMaterialProjection
import com.example.data.local.model.OutstandingPaymentsProjection
import com.example.data.local.model.ProductionStatusCounts
import com.example.data.local.model.UpcomingDeliveryProjection
import kotlinx.coroutines.flow.Flow

@Dao
interface DashboardDao {
  @Query("SELECT COUNT(*) FROM orders WHERE status != 'CANCELLED'")
  fun observeTotalOrdersCount(): Flow<Int>

  @Query("SELECT COUNT(*) FROM orders WHERE status IN ('PENDING', 'CONFIRMED', 'IN_PRODUCTION', 'READY')")
  fun observePendingOrdersCount(): Flow<Int>

  @Query(
    """
    SELECT
      COALESCE(SUM(CASE WHEN status = 'PLANNED' THEN 1 ELSE 0 END), 0) AS plannedCount,
      COALESCE(SUM(CASE WHEN status = 'IN_PROGRESS' THEN 1 ELSE 0 END), 0) AS inProgressCount,
      COALESCE(SUM(CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END), 0) AS completedCount
    FROM production_batches
    """
  )
  fun observeProductionStatusCounts(): Flow<ProductionStatusCounts>

  @Query(
    """
    SELECT
      (SELECT COALESCE(SUM(quantity_delta), 0) FROM finished_goods_movements) AS physicalUnits,
      (SELECT COALESCE(SUM(reserved_units), 0) FROM stock_reservations WHERE status = 'ACTIVE') AS reservedUnits
    """
  )
  fun observeFinishedGoodsTotals(): Flow<FinishedGoodsTotalsProjection>

  @Query(
    """
    SELECT
      rm.id AS rawMaterialId,
      rm.name AS name,
      rm.display_unit AS displayUnit,
      rm.reorder_threshold_base AS reorderThresholdBase,
      COALESCE(SUM(sm.quantity_delta_base), 0) AS onHandBase
    FROM raw_materials rm
    LEFT JOIN stock_movements sm ON sm.raw_material_id = rm.id
    WHERE rm.is_active = 1
    GROUP BY rm.id
    HAVING onHandBase <= rm.reorder_threshold_base
    ORDER BY (onHandBase - rm.reorder_threshold_base) ASC, rm.name ASC
    """
  )
  fun observeLowStockMaterials(): Flow<List<LowStockMaterialProjection>>

  @Query(
    """
    SELECT
      o.id AS orderId,
      o.order_number AS orderNumber,
      o.customer_name_snapshot AS customerName,
      o.delivery_date AS deliveryDate,
      o.status AS status,
      o.total_amount_sen AS totalAmountSen,
      COALESCE(
        (SELECT SUM(CASE WHEN p.entry_type = 'PAYMENT' THEN p.amount_sen ELSE -p.amount_sen END)
         FROM payments p WHERE p.order_id = o.id),
        0
      ) AS netPaidSen
    FROM orders o
    WHERE o.delivery_date IS NOT NULL
      AND o.delivery_date >= :fromEpochMs
      AND o.status NOT IN ('DELIVERED', 'CANCELLED')
    ORDER BY o.delivery_date ASC
    LIMIT 10
    """
  )
  fun observeUpcomingDeliveries(fromEpochMs: Long): Flow<List<UpcomingDeliveryProjection>>

  @Query(
    """
    SELECT
      COUNT(*) AS unpaidOrderCount,
      COALESCE(SUM(total_amount_sen - net_paid_sen), 0) AS totalOutstandingSen
    FROM (
      SELECT
        o.id,
        o.total_amount_sen,
        COALESCE(SUM(CASE WHEN p.entry_type = 'PAYMENT' THEN p.amount_sen ELSE -p.amount_sen END), 0) AS net_paid_sen
      FROM orders o
      LEFT JOIN payments p ON p.order_id = o.id
      WHERE o.status != 'CANCELLED'
      GROUP BY o.id
      HAVING net_paid_sen < o.total_amount_sen
    )
    """
  )
  fun observeOutstandingPayments(): Flow<OutstandingPaymentsProjection>

  @Query("SELECT COALESCE(SUM(total_amount_sen), 0) FROM orders WHERE status != 'CANCELLED'")
  fun observeConfirmedOrderValueSen(): Flow<Long>

  @Query("SELECT COALESCE(SUM(total_amount_sen), 0) FROM orders WHERE status = 'DELIVERED'")
  fun observeDeliveredRevenueSen(): Flow<Long>

  @Query(
    """
    SELECT COALESCE(SUM(CASE WHEN entry_type = 'PAYMENT' THEN amount_sen ELSE -amount_sen END), 0)
    FROM payments
    """
  )
  fun observeNetCashReceivedSen(): Flow<Long>

  @Query("SELECT COALESCE(SUM(amount_sen), 0) FROM payments WHERE entry_type = 'REFUND'")
  fun observeTotalRefundsSen(): Flow<Long>
}
