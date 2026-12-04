package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.ValveType

class Converters {
  @TypeConverter
  fun fromValveType(value: ValveType): String = value.name

  @TypeConverter
  fun toValveType(value: String): ValveType = ValveType.fromWireName(value)
}
