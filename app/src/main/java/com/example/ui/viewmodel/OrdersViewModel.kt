package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.model.OrderWithItemsAndPayments
import com.example.data.repository.CustomerRepository
import com.example.data.repository.OrderRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class OrdersUiState(
  val orders: List<OrderWithItemsAndPayments> = emptyList(),
  val activeCustomersCount: Int = 0,
  val activeReservationsCount: Int = 0,
)

class OrdersViewModel(
  orderRepository: OrderRepository,
  customerRepository: CustomerRepository,
) : ViewModel() {
  val uiState: StateFlow<OrdersUiState> =
    combine(
        orderRepository.observeAllOrders(),
        customerRepository.observeActiveCount(),
        orderRepository.observeActiveReservationCount(),
      ) { orders, customerCount, reservationCount ->
        OrdersUiState(
          orders = orders,
          activeCustomersCount = customerCount,
          activeReservationsCount = reservationCount,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OrdersUiState(),
      )
}
