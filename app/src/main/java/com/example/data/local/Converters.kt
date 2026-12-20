package com.example.data.local

import androidx.room.TypeConverter
import java.math.BigDecimal
import java.math.RoundingMode

class Converters {
    @TypeConverter
    fun fromBigDecimal(value: BigDecimal?): String? {
        return value?.stripTrailingZeros()?.toPlainString()
    }

    @TypeConverter
    fun toBigDecimal(value: String?): BigDecimal? {
        return value?.toBigDecimalOrNull() ?: value?.let { BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) }
    }
}
