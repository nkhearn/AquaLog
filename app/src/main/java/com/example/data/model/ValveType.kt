package com.example.data.model

enum class ValveType(
  val label: String,
  val shortLabel: String,
) {
  TWO_TAP_TMV("2-Tap TMV", "2-Tap TMV"),
  SINGLE_TMT("Single TMT", "Single TMT"),
  NONE("None", "None");

  companion object {
    fun fromWireName(value: String?): ValveType {
      return entries.firstOrNull {
        it.name.equals(value, ignoreCase = true) ||
          it.label.equals(value, ignoreCase = true)
      } ?: TWO_TAP_TMV
    }
  }
}
