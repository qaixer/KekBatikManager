package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.OrderEntity
import com.example.data.local.entity.OrderItemEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.StockReservationEntity
import com.example.data.local.model.OrderPaymentSummary
import com.example.data.local.model.OrderWithItemsAndPayments
import com.example.domain.model.OrderStatus
import com.example.domain.model.ReservationStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface OrderDao {
  @Transaction
  @Query("SELECT * FROM orders ORDER BY order_date DESC, id DESC")
  fun observeAllOrdersWithDetails(): Flow<List<OrderWithItemsAndPayments>>

  @Transaction
  @Query(
    """
    SELECT * FROM orders
    WHERE status NOT IN ('DELIVERED', 'CANCELLED')
    ORDER BY order_date DESC, id DESC
    """
  )
  fun observeEligibleOrdersForProduction(): Flow<List<OrderWithItemsAndPayments>>

  @Transaction
  @Query("SELECT * FROM orders WHERE id = :orderId")
  fun observeOrderWithDetails(orderId: Long): Flow<OrderWithItemsAndPayments?>

  @Query("SELECT * FROM orders WHERE id = :orderId")
  suspend fun getOrderById(orderId: Long): OrderEntity?

  @Query("SELECT * FROM order_items WHERE order_id = :orderId ORDER BY id ASC")
  suspend fun getItemsForOrder(orderId: Long): List<OrderItemEntity>

  @Query("SELECT * FROM order_items WHERE id = :orderItemId")
  suspend fun getOrderItemById(orderItemId: Long): OrderItemEntity?

  @Query(
    """
    SELECT
      o.id AS orderId,
      o.total_amount_sen AS totalAmountSen,
      COALESCE(SUM(CASE WHEN p.entry_type = 'PAYMENT' THEN p.amount_sen ELSE -p.amount_sen END), 0) AS netPaidSen
    FROM orders o
    LEFT JOIN payments p ON p.order_id = o.id
    WHERE o.id = :orderId
    GROUP BY o.id
    """
  )
  fun observeOrderPaymentSummary(orderId: Long): Flow<OrderPaymentSummary?>

  @Query(
    """
    SELECT COALESCE(SUM(CASE WHEN entry_type = 'PAYMENT' THEN amount_sen ELSE -amount_sen END), 0)
    FROM payments
    WHERE order_id = :orderId
    """
  )
  suspend fun getNetPaidSenForOrder(orderId: Long): Long

  @Query("SELECT * FROM payments WHERE order_id = :orderId ORDER BY paid_at DESC, id DESC")
  fun observePaymentsForOrder(orderId: Long): Flow<List<PaymentEntity>>

  @Query("SELECT * FROM stock_reservations WHERE order_item_id = :orderItemId AND status = 'ACTIVE' LIMIT 1")
  suspend fun getActiveReservationForItem(orderItemId: Long): StockReservationEntity?

  @Query("SELECT * FROM stock_reservations WHERE order_item_id = :orderItemId ORDER BY reserved_at DESC")
  fun observeReservationsForItem(orderItemId: Long): Flow<List<StockReservationEntity>>

  @Query(
    """
    SELECT sr.* FROM stock_reservations sr
    INNER JOIN order_items oi ON oi.id = sr.order_item_id
    WHERE oi.order_id = :orderId AND sr.status = 'ACTIVE'
    """
  )
  suspend fun getActiveReservationsForOrder(orderId: Long): List<StockReservationEntity>

  @Query("SELECT COUNT(*) FROM stock_reservations WHERE status = 'ACTIVE'")
  fun observeActiveReservationCount(): Flow<Int>

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertOrder(order: OrderEntity): Long

  @Update
  suspend fun updateOrder(order: OrderEntity)

  @Query("UPDATE orders SET status = :status, fulfilled_at = :fulfilledAt, updated_at = :updatedAt WHERE id = :orderId")
  suspend fun updateOrderStatus(orderId: Long, status: OrderStatus, fulfilledAt: Long?, updatedAt: Long)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertOrderItems(items: List<OrderItemEntity>): List<Long>

  @Update
  suspend fun updateOrderItem(item: OrderItemEntity)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertPayment(payment: PaymentEntity): Long

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertReservation(reservation: StockReservationEntity): Long

  @Update
  suspend fun updateReservation(reservation: StockReservationEntity)

  @Query(
    """
    UPDATE stock_reservations
    SET status = :newStatus, released_at = :releasedAt, fulfilled_at = :fulfilledAt, updated_at = :updatedAt
    WHERE id = :reservationId AND status = 'ACTIVE'
    """
  )
  suspend fun transitionActiveReservation(
    reservationId: Long,
    newStatus: ReservationStatus,
    releasedAt: Long?,
    fulfilledAt: Long?,
    updatedAt: Long,
  ): Int
}
