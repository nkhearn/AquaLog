package com.example.utils

import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateFormatters {
  fun currentYearMonth(): Pair<Int, Int> {
    val cal = Calendar.getInstance()
    return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
  }

  fun shiftYearMonth(year: Int, month: Int, deltaMonths: Int): Pair<Int, Int> {
    val cal = Calendar.getInstance()
    cal.set(Calendar.YEAR, year)
    cal.set(Calendar.MONTH, month - 1)
    cal.set(Calendar.DAY_OF_MONTH, 1)
    cal.add(Calendar.MONTH, deltaMonths)
    return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
  }

  fun monthYearLabel(year: Int, month: Int): String {
    val months = DateFormatSymbols(Locale.ENGLISH).months
    val monthName = months.getOrElse((month - 1).coerceIn(0, 11)) { "Month $month" }
    return "$monthName $year"
  }

  fun shortDate(epochMillis: Long): String {
    val fmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
    return fmt.format(Date(epochMillis))
  }

  fun dateTime(epochMillis: Long): String {
    val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.ENGLISH)
    return fmt.format(Date(epochMillis))
  }

  fun fileSafeSlug(value: String): String {
    val cleaned = value.trim().replace(Regex("[^A-Za-z0-9_-]+"), "_").trim('_')
    return cleaned.ifBlank { "AquaLog" }
  }
}
