package com.example.domain.model

enum class UnitDimension {
  MASS,
  VOLUME,
  PIECE,
  PACK,
  TIN,
}

enum class MeasurementUnit(
  val symbol: String,
  val dimension: UnitDimension,
  val factorToBase: Long,
  val isFractionalAllowed: Boolean,
) {
  MG(symbol = "mg", dimension = UnitDimension.MASS, factorToBase = 1L, isFractionalAllowed = false),
  G(symbol = "g", dimension = UnitDimension.MASS, factorToBase = 1_000L, isFractionalAllowed = true),
  KG(symbol = "kg", dimension = UnitDimension.MASS, factorToBase = 1_000_000L, isFractionalAllowed = true),
  UL(symbol = "µL", dimension = UnitDimension.VOLUME, factorToBase = 1L, isFractionalAllowed = false),
  ML(symbol = "mL", dimension = UnitDimension.VOLUME, factorToBase = 1_000L, isFractionalAllowed = true),
  L(symbol = "L", dimension = UnitDimension.VOLUME, factorToBase = 1_000_000L, isFractionalAllowed = true),
  PCS(symbol = "pcs", dimension = UnitDimension.PIECE, factorToBase = 1L, isFractionalAllowed = false),
  PACK(symbol = "pack", dimension = UnitDimension.PACK, factorToBase = 1L, isFractionalAllowed = false),
  TIN(symbol = "tin", dimension = UnitDimension.TIN, factorToBase = 1L, isFractionalAllowed = false),
}

enum class OrderStatus {
  PENDING,
  CONFIRMED,
  IN_PRODUCTION,
  READY,
  DELIVERED,
  CANCELLED,
}

enum class ComputedPaymentStatus {
  UNPAID,
  PARTIAL,
  PAID,
  OVERPAID,
}

enum class PaymentEntryType {
  PAYMENT,
  REFUND,
}

enum class PaymentMethod {
  CASH,
  BANK_TRANSFER,
  QR_PAY,
  OTHER,
}

/**
 * Raw material stock ledger movement directions:
 * - PURCHASE_IN: strictly positive (> 0)
 * - PRODUCTION_OUT: strictly negative (< 0)
 * - WASTAGE_OUT: strictly negative (< 0)
 * - SUPPLIER_RETURN_OUT: strictly negative (< 0, return of purchased raw material to supplier)
 * - ADJUSTMENT: non-zero (!= 0, positive surplus or negative shortage)
 */
enum class RawMovementType {
  PURCHASE_IN,
  PRODUCTION_OUT,
  ADJUSTMENT,
  WASTAGE_OUT,
  SUPPLIER_RETURN_OUT,
}

/**
 * Finished goods stock ledger movement directions:
 * - PRODUCTION_IN: strictly positive (> 0)
 * - CUSTOMER_RETURN_IN: strictly positive (> 0, customer return of finished product into stock)
 * - ORDER_OUT: strictly negative (< 0)
 * - WASTAGE_OUT: strictly negative (< 0)
 * - ADJUSTMENT: non-zero (!= 0)
 */
enum class FinishedMovementType {
  PRODUCTION_IN,
  ORDER_OUT,
  WASTAGE_OUT,
  ADJUSTMENT,
  CUSTOMER_RETURN_IN,
}

enum class ProductionMethod {
  MADE_TO_ORDER,
  READY_STOCK,
}

enum class ProductionBatchStatus {
  PLANNED,
  IN_PROGRESS,
  COMPLETED,
  CANCELLED,
}

enum class ReservationStatus {
  ACTIVE,
  FULFILLED,
  RELEASED,
}

enum class WastageTargetType {
  RAW_MATERIAL,
  FINISHED_GOOD,
}

enum class SourceReferenceType {
  SUPPLIER_PURCHASE,
  PRODUCTION_BATCH,
  ORDER,
  ORDER_ITEM,
  WASTAGE_RECORD,
  MANUAL_ADJUSTMENT,
  INITIAL_OPENING,
}
