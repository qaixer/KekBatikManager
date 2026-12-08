package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.KekBatikDatabase
import com.example.data.local.dao.CustomerDao
import com.example.data.local.dao.InventoryDao
import com.example.data.local.dao.OrderDao
import com.example.data.local.dao.ProductDao
import com.example.data.local.dao.ProductionDao
import com.example.data.local.entity.FinishedGoodsMovementEntity
import com.example.data.local.entity.OrderEntity
import com.example.data.local.entity.OrderItemEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.StockReservationEntity
import com.example.data.local.model.OrderPaymentSummary
import com.example.data.local.model.OrderWithItemsAndPayments
import com.example.domain.model.FinishedMovementType
import com.example.domain.model.OrderStatus
import com.example.domain.model.PaymentEntryType
import com.example.domain.model.PaymentMethod
import com.example.domain.model.ProductionBatchStatus
import com.example.domain.model.ReservationStatus
import com.example.domain.model.SourceReferenceType
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class OrderLineDraft(
  val productVariantId: Long,
  val quantity: Int,
  val discountSen: Long = 0L,
)

class OrderRepository(
  private val database: KekBatikDatabase,
  private val orderDao: OrderDao,
  private val productDao: ProductDao,
  private val inventoryDao: InventoryDao,
  private val productionDao: ProductionDao,
  private val customerDao: CustomerDao = database.customerDao(),
) {
  fun observeAllOrders(): Flow<List<OrderWithItemsAndPayments>> =
    orderDao.observeAllOrdersWithDetails()

  fun observeEligibleOrdersForProduction(): Flow<List<OrderWithItemsAndPayments>> =
    orderDao.observeEligibleOrdersForProduction()

  fun observeOrder(orderId: Long): Flow<OrderWithItemsAndPayments?> =
    orderDao.observeOrderWithDetails(orderId)

  fun observeOrderPaymentSummary(orderId: Long): Flow<OrderPaymentSummary?> =
    orderDao.observeOrderPaymentSummary(orderId)

  fun observeActiveReservationCount(): Flow<Int> = orderDao.observeActiveReservationCount()

  suspend fun createOrder(
    orderNumber: String,
    customerId: Long?,
    customerName: String,
    customerPhone: String?,
    deliveryDate: Long?,
    lines: List<OrderLineDraft>,
    orderDiscountSen: Long = 0L,
    deliveryFeeSen: Long = 0L,
    notes: String? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long =
    database.withTransaction {
      require(orderNumber.isNotBlank()) { "orderNumber is required" }
      require(customerName.isNotBlank()) { "customerName is required" }
      require(lines.isNotEmpty()) { "Order must contain at least one item" }
      require(orderDiscountSen >= 0L && deliveryFeeSen >= 0L) { "Fees/discounts must be >= 0" }

      if (customerId != null) {
        val customer =
          customerDao.getById(customerId)
            ?: throw IllegalArgumentException("Customer $customerId not found")
        require(customer.isActive) {
          "Cannot create order: customer '${customer.name}' is archived"
        }
      }

      val builtItems = mutableListOf<OrderItemEntity>()
      var subtotalSen = 0L

      for (line in lines) {
        require(line.quantity > 0) { "Item quantity must be > 0" }
        require(line.discountSen >= 0L) { "Item discount must be >= 0" }
        val variant =
          productDao.getVariantById(line.productVariantId)
            ?: throw IllegalArgumentException("Variant ${line.productVariantId} not found")
        val product =
          productDao.getProductById(variant.productId)
            ?: throw IllegalArgumentException("Product ${variant.productId} not found")
        require(product.isActive) {
          "Cannot create order: product '${product.name}' is archived"
        }
        require(variant.isActive) {
          "Cannot create order: variant '${variant.variantName}' is archived"
        }
        val grossLine = Math.multiplyExact(variant.sellingPriceSen, line.quantity.toLong())
        val lineSubtotal = grossLine - line.discountSen
        require(lineSubtotal >= 0L) { "Line subtotal cannot be negative" }
        subtotalSen = Math.addExact(subtotalSen, lineSubtotal)

        builtItems +=
          OrderItemEntity(
            orderId = 0L,
            productVariantId = variant.id,
            productNameSnapshot = product.name,
            variantNameSnapshot = variant.variantName,
            unitPriceSen = variant.sellingPriceSen,
            quantity = line.quantity,
            discountSen = line.discountSen,
            subtotalSen = lineSubtotal,
            createdAt = nowEpochMs,
          )
      }

      val totalAmountSen = subtotalSen - orderDiscountSen + deliveryFeeSen
      require(totalAmountSen >= 0L) { "Order total cannot be negative" }

      val orderId =
        orderDao.insertOrder(
          OrderEntity(
            orderNumber = orderNumber.trim(),
            customerId = customerId,
            customerNameSnapshot = customerName.trim(),
            customerPhoneSnapshot = customerPhone?.trim()?.takeIf { it.isNotEmpty() },
            orderDate = nowEpochMs,
            deliveryDate = deliveryDate,
            status = OrderStatus.PENDING,
            subtotalSen = subtotalSen,
            discountSen = orderDiscountSen,
            deliveryFeeSen = deliveryFeeSen,
            totalAmountSen = totalAmountSen,
            notes = notes?.trim()?.takeIf { it.isNotEmpty() },
            fulfilledAt = null,
            createdAt = nowEpochMs,
            updatedAt = nowEpochMs,
          )
        )

      orderDao.insertOrderItems(builtItems.map { it.copy(orderId = orderId) })
      orderId
    }

  suspend fun recordPaymentEntry(
    orderId: Long,
    entryType: PaymentEntryType,
    amountSen: Long,
    paymentMethod: PaymentMethod,
    transactionRef: String = "PAY:${orderId}:${UUID.randomUUID()}",
    referenceNo: String? = null,
    notes: String? = null,
    paidAtEpochMs: Long = System.currentTimeMillis(),
  ): Long =
    database.withTransaction {
      require(amountSen > 0L) { "Payment or refund amountSen must be > 0" }
      val order =
        orderDao.getOrderById(orderId) ?: throw IllegalArgumentException("Order $orderId not found")
      require(order.status != OrderStatus.CANCELLED || entryType == PaymentEntryType.REFUND) {
        "Cannot record new payment on a cancelled order"
      }
      val currentNetPaid = orderDao.getNetPaidSenForOrder(orderId)
      if (entryType == PaymentEntryType.REFUND) {
        require(currentNetPaid - amountSen >= 0L) {
          "Refund of $amountSen sen exceeds net paid balance $currentNetPaid sen"
        }
      }
      orderDao.insertPayment(
        PaymentEntity(
          orderId = orderId,
          transactionRef = transactionRef,
          entryType = entryType,
          amountSen = amountSen,
          paymentMethod = paymentMethod,
          paidAt = paidAtEpochMs,
          referenceNo = referenceNo,
          notes = notes,
          createdAt = paidAtEpochMs,
        )
      )
    }

  suspend fun reserveAvailableForItem(
    orderItemId: Long,
    requestedUnits: Int? = null,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Int =
    database.withTransaction {
      val item =
        orderDao.getOrderItemById(orderItemId)
          ?: throw IllegalArgumentException("OrderItem $orderItemId not found")
      val order =
        orderDao.getOrderById(item.orderId)
          ?: throw IllegalArgumentException("Order ${item.orderId} not found")
      require(order.status != OrderStatus.DELIVERED && order.status != OrderStatus.CANCELLED) {
        "Cannot reserve stock for order in status ${order.status}"
      }
      if (requestedUnits != null) {
        require(requestedUnits > 0) { "requestedUnits must be > 0" }
      }
      val variantId =
        item.productVariantId ?: throw IllegalStateException("OrderItem $orderItemId has no variant")
      val physical = inventoryDao.getFinishedGoodsPhysicalUnits(variantId)
      val reserved = inventoryDao.getVariantReservedUnits(variantId)
      val available = (physical - reserved).coerceAtLeast(0)

      val existingActive = orderDao.getActiveReservationForItem(orderItemId)
      val alreadyReserved = existingActive?.reservedUnits ?: 0
      val targetTotal = (requestedUnits ?: item.quantity).coerceIn(0, item.quantity)
      val additionalNeeded = (targetTotal - alreadyReserved).coerceAtLeast(0)
      val toAdd = minOf(additionalNeeded, available)
      if (toAdd == 0) return@withTransaction alreadyReserved

      if (existingActive == null) {
        orderDao.insertReservation(
          StockReservationEntity(
            reservationRef = "RES:item_${orderItemId}:${UUID.randomUUID()}",
            orderItemId = orderItemId,
            productVariantId = variantId,
            reservedUnits = toAdd,
            status = ReservationStatus.ACTIVE,
            sourceType = SourceReferenceType.ORDER_ITEM,
            sourceId = orderItemId,
            reservedAt = nowEpochMs,
            releasedAt = null,
            fulfilledAt = null,
            updatedAt = nowEpochMs,
          )
        )
      } else {
        orderDao.updateReservation(
          existingActive.copy(
            reservedUnits = existingActive.reservedUnits + toAdd,
            updatedAt = nowEpochMs,
          )
        )
      }
      alreadyReserved + toAdd
    }

  suspend fun releaseReservationForItem(
    orderItemId: Long,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Boolean =
    database.withTransaction {
      val active = orderDao.getActiveReservationForItem(orderItemId) ?: return@withTransaction false
      orderDao.transitionActiveReservation(
        reservationId = active.id,
        newStatus = ReservationStatus.RELEASED,
        releasedAt = nowEpochMs,
        fulfilledAt = null,
        updatedAt = nowEpochMs,
      ) > 0
    }

  suspend fun updateOrderItemQuantity(
    orderItemId: Long,
    newQuantity: Int,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) =
    database.withTransaction {
      require(newQuantity > 0) { "Order item quantity must be > 0" }
      val item =
        orderDao.getOrderItemById(orderItemId)
          ?: throw IllegalArgumentException("OrderItem $orderItemId not found")
      val order =
        orderDao.getOrderById(item.orderId)
          ?: throw IllegalArgumentException("Order ${item.orderId} not found")
      require(order.status != OrderStatus.DELIVERED && order.status != OrderStatus.CANCELLED) {
        "Cannot edit quantities after order is ${order.status}"
      }

      val activeRes = orderDao.getActiveReservationForItem(orderItemId)
      if (activeRes != null && newQuantity < activeRes.reservedUnits) {
        orderDao.updateReservation(
          activeRes.copy(reservedUnits = newQuantity, updatedAt = nowEpochMs)
        )
      }

      val newLineSubtotal =
        Math.multiplyExact(item.unitPriceSen, newQuantity.toLong()) - item.discountSen
      require(newLineSubtotal >= 0L) { "Line subtotal cannot be negative" }
      orderDao.updateOrderItem(item.copy(quantity = newQuantity, subtotalSen = newLineSubtotal))

      val allItems = orderDao.getItemsForOrder(order.id)
      val newOrderSubtotal = allItems.sumOf { it.subtotalSen }
      val newTotal = newOrderSubtotal - order.discountSen + order.deliveryFeeSen
      require(newTotal >= 0L) { "Order total cannot be negative" }
      orderDao.updateOrder(
        order.copy(
          subtotalSen = newOrderSubtotal,
          totalAmountSen = newTotal,
          updatedAt = nowEpochMs,
        )
      )
    }

  suspend fun cancelOrder(orderId: Long, nowEpochMs: Long = System.currentTimeMillis()) =
    database.withTransaction {
      val order =
        orderDao.getOrderById(orderId) ?: throw IllegalArgumentException("Order $orderId not found")
      require(order.status != OrderStatus.DELIVERED && order.status != OrderStatus.CANCELLED) {
        "Cannot cancel order in status ${order.status}"
      }
      val activeReservations = orderDao.getActiveReservationsForOrder(orderId)
      activeReservations.forEach { res ->
        orderDao.transitionActiveReservation(
          reservationId = res.id,
          newStatus = ReservationStatus.RELEASED,
          releasedAt = nowEpochMs,
          fulfilledAt = null,
          updatedAt = nowEpochMs,
        )
      }
      val plannedBatches =
        productionDao.getBatchesForOrderByStatus(orderId, ProductionBatchStatus.PLANNED)
      plannedBatches.forEach { batch ->
        productionDao.updateBatch(
          batch.copy(status = ProductionBatchStatus.CANCELLED, updatedAt = nowEpochMs)
        )
      }
      orderDao.updateOrderStatus(
        orderId = orderId,
        status = OrderStatus.CANCELLED,
        fulfilledAt = null,
        updatedAt = nowEpochMs,
      )
    }

  suspend fun fulfillOrder(orderId: Long, nowEpochMs: Long = System.currentTimeMillis()) =
    database.withTransaction {
      val order =
        orderDao.getOrderById(orderId) ?: throw IllegalArgumentException("Order $orderId not found")
      require(order.status != OrderStatus.DELIVERED && order.status != OrderStatus.CANCELLED) {
        "Order $orderId is already ${order.status}"
      }
      val items = orderDao.getItemsForOrder(orderId)
      require(items.isNotEmpty()) { "Cannot fulfill an empty order" }

      for (item in items) {
        val variantId =
          item.productVariantId ?: throw IllegalStateException("OrderItem ${item.id} missing variant")
        val activeRes = orderDao.getActiveReservationForItem(item.id)
        if (activeRes != null) {
          orderDao.transitionActiveReservation(
            reservationId = activeRes.id,
            newStatus = ReservationStatus.FULFILLED,
            releasedAt = null,
            fulfilledAt = nowEpochMs,
            updatedAt = nowEpochMs,
          )
        }
        val physical = inventoryDao.getFinishedGoodsPhysicalUnits(variantId)
        val otherReserved = inventoryDao.getVariantReservedUnits(variantId)
        val availableForFulfill = physical - otherReserved
        require(availableForFulfill >= item.quantity) {
          "Insufficient physical stock for ${item.productNameSnapshot} (${item.variantNameSnapshot}): need ${item.quantity}, available $availableForFulfill"
        }

        inventoryDao.insertFinishedGoodsMovement(
          FinishedGoodsMovementEntity(
            productVariantId = variantId,
            transactionRef = "ORDER_OUT:order_${orderId}:item_${item.id}",
            movementType = FinishedMovementType.ORDER_OUT,
            quantityDelta = -item.quantity,
            sourceType = SourceReferenceType.ORDER_ITEM,
            sourceId = item.id,
            productionBatchId = null,
            orderId = orderId,
            notes = "Fulfilled order ${order.orderNumber}",
            createdAt = nowEpochMs,
          )
        )
      }

      orderDao.updateOrderStatus(
        orderId = orderId,
        status = OrderStatus.DELIVERED,
        fulfilledAt = nowEpochMs,
        updatedAt = nowEpochMs,
      )
    }
}
