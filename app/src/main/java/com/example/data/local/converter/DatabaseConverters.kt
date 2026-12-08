package com.example.data.local.converter

import androidx.room.TypeConverter
import com.example.domain.model.FinishedMovementType
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.OrderStatus
import com.example.domain.model.PaymentEntryType
import com.example.domain.model.PaymentMethod
import com.example.domain.model.ProductionBatchStatus
import com.example.domain.model.ProductionMethod
import com.example.domain.model.RawMovementType
import com.example.domain.model.ReservationStatus
import com.example.domain.model.SourceReferenceType
import com.example.domain.model.UnitDimension
import com.example.domain.model.WastageTargetType

class DatabaseConverters {
  @TypeConverter fun fromUnitDimension(value: UnitDimension): String = value.name
  @TypeConverter fun toUnitDimension(value: String): UnitDimension = UnitDimension.valueOf(value)

  @TypeConverter fun fromMeasurementUnit(value: MeasurementUnit): String = value.name
  @TypeConverter fun toMeasurementUnit(value: String): MeasurementUnit = MeasurementUnit.valueOf(value)

  @TypeConverter fun fromOrderStatus(value: OrderStatus): String = value.name
  @TypeConverter fun toOrderStatus(value: String): OrderStatus = OrderStatus.valueOf(value)

  @TypeConverter fun fromPaymentEntryType(value: PaymentEntryType): String = value.name
  @TypeConverter fun toPaymentEntryType(value: String): PaymentEntryType = PaymentEntryType.valueOf(value)

  @TypeConverter fun fromPaymentMethod(value: PaymentMethod): String = value.name
  @TypeConverter fun toPaymentMethod(value: String): PaymentMethod = PaymentMethod.valueOf(value)

  @TypeConverter fun fromRawMovementType(value: RawMovementType): String = value.name
  @TypeConverter fun toRawMovementType(value: String): RawMovementType = RawMovementType.valueOf(value)

  @TypeConverter fun fromFinishedMovementType(value: FinishedMovementType): String = value.name
  @TypeConverter fun toFinishedMovementType(value: String): FinishedMovementType = FinishedMovementType.valueOf(value)

  @TypeConverter fun fromProductionMethod(value: ProductionMethod): String = value.name
  @TypeConverter fun toProductionMethod(value: String): ProductionMethod = ProductionMethod.valueOf(value)

  @TypeConverter fun fromProductionBatchStatus(value: ProductionBatchStatus): String = value.name
  @TypeConverter fun toProductionBatchStatus(value: String): ProductionBatchStatus = ProductionBatchStatus.valueOf(value)

  @TypeConverter fun fromReservationStatus(value: ReservationStatus): String = value.name
  @TypeConverter fun toReservationStatus(value: String): ReservationStatus = ReservationStatus.valueOf(value)

  @TypeConverter fun fromWastageTargetType(value: WastageTargetType): String = value.name
  @TypeConverter fun toWastageTargetType(value: String): WastageTargetType = WastageTargetType.valueOf(value)

  @TypeConverter fun fromSourceReferenceType(value: SourceReferenceType): String = value.name
  @TypeConverter fun toSourceReferenceType(value: String): SourceReferenceType = SourceReferenceType.valueOf(value)
}
