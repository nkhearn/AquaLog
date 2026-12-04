package com.example.domain

import com.example.data.model.ValveType

data class RuleEvaluation(
  val coldStatus: RuleStatus,
  val hotStatus: RuleStatus,
  val timeToHotStatus: RuleStatus,
  val blendedStatus: RuleStatus,
  val autoPass: Boolean,
  val failureReasons: List<String>,
)

enum class RuleStatus {
  PASS,
  FAIL,
  NOT_RECORDED,
  NOT_APPLICABLE,
}

object Hsg274Evaluator {
  const val COLD_MAX_EXCLUSIVE_C = 20.0
  const val HOT_MIN_INCLUSIVE_C = 50.0
  const val TIME_TO_HOT_MAX_SEC = 60
  const val BLENDED_MIN_INCLUSIVE_C = 38.0
  const val DEFAULT_BLENDED_MAX_C = 46.0
  const val CARE_WASHBASIN_BLENDED_MAX_C = 41.0

  fun evaluate(
    valveType: ValveType,
    coldTempC: Double?,
    hotSupplyC: Double?,
    timeToHotSec: Int?,
    blendedOutletC: Double?,
    blendedMaxCelsius: Double = DEFAULT_BLENDED_MAX_C,
  ): RuleEvaluation {
    val failures = mutableListOf<String>()

    val coldStatus = when {
      coldTempC == null -> RuleStatus.NOT_RECORDED
      coldTempC < COLD_MAX_EXCLUSIVE_C -> RuleStatus.PASS
      else -> {
        failures.add("Cold temp ${formatTemp(coldTempC)}°C ≥ 20.0°C")
        RuleStatus.FAIL
      }
    }

    val hotStatus = when {
      hotSupplyC == null -> RuleStatus.NOT_RECORDED
      hotSupplyC >= HOT_MIN_INCLUSIVE_C -> RuleStatus.PASS
      else -> {
        failures.add("Hot supply ${formatTemp(hotSupplyC)}°C < 50.0°C")
        RuleStatus.FAIL
      }
    }

    val timeStatus = when {
      timeToHotSec == null -> RuleStatus.NOT_RECORDED
      timeToHotSec <= TIME_TO_HOT_MAX_SEC -> RuleStatus.PASS
      else -> {
        failures.add("Time to hot ${timeToHotSec}s > 60s")
        RuleStatus.FAIL
      }
    }

    val blendedStatus = when {
      blendedOutletC == null && valveType == ValveType.NONE -> RuleStatus.NOT_APPLICABLE
      blendedOutletC == null -> RuleStatus.NOT_RECORDED
      blendedOutletC in BLENDED_MIN_INCLUSIVE_C..blendedMaxCelsius -> RuleStatus.PASS
      else -> {
        failures.add(
          "Blended outlet ${formatTemp(blendedOutletC)}°C outside 38.0–${formatTemp(blendedMaxCelsius)}°C"
        )
        RuleStatus.FAIL
      }
    }

    val hasAnyReading = coldTempC != null || hotSupplyC != null || timeToHotSec != null || blendedOutletC != null
    val autoPass = hasAnyReading && failures.isEmpty()

    return RuleEvaluation(
      coldStatus = coldStatus,
      hotStatus = hotStatus,
      timeToHotStatus = timeStatus,
      blendedStatus = blendedStatus,
      autoPass = autoPass,
      failureReasons = failures,
    )
  }

  private fun formatTemp(value: Double): String = String.format(java.util.Locale.US, "%.1f", value)
}
