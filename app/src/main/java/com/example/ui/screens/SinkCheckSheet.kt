package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.SinkEntity
import com.example.data.model.ValveType
import com.example.data.repository.SinkCheckItem
import com.example.domain.Hsg274Evaluator
import com.example.domain.RuleStatus
import com.example.ui.FlushTimerState
import com.example.ui.FlushTimerTarget
import com.example.ui.components.CheckBadgeState
import com.example.ui.components.PassFailBadge
import com.example.ui.components.ValveTypeSelector
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.MonoTimerStyle
import java.util.Locale

private val CORRECTIVE_PRESETS = listOf(
  "Flushing performed",
  "Strainer cleaned",
  "Valve recalibrated",
  "Pipe surface temp upstream of TMV",
  "Measured at hot isolator feed",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SinkCheckSheet(
  item: SinkCheckItem,
  blendedMaxCelsius: Double,
  flushTimer: FlushTimerState,
  hasNextSink: Boolean,
  onToggleTimer: () -> Unit,
  onResetTimer: () -> Unit,
  onSelectTimerTarget: (FlushTimerTarget) -> Unit,
  onSave: (
    sink: SinkEntity,
    valveType: ValveType,
    coldTempC: Double?,
    hotSupplyC: Double?,
    timeToHotSec: Int?,
    blendedOutletC: Double?,
    isPass: Boolean,
    isManualOverride: Boolean,
    correctiveNotes: String,
  ) -> Unit,
  onSaveAndNext: (
    sink: SinkEntity,
    valveType: ValveType,
    coldTempC: Double?,
    hotSupplyC: Double?,
    timeToHotSec: Int?,
    blendedOutletC: Double?,
    isPass: Boolean,
    isManualOverride: Boolean,
    correctiveNotes: String,
  ) -> Unit,
  onClear: (SinkEntity) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  BackHandler(onBack = onDismiss)

  var valveType by remember(item.sink.id) {
    mutableStateOf(item.check?.valveType ?: item.sink.defaultValveType)
  }
  var coldInput by remember(item.sink.id) {
    mutableStateOf(item.check?.coldTempC?.let { formatNum(it) } ?: "")
  }
  var hotInput by remember(item.sink.id) {
    mutableStateOf(item.check?.hotSupplyC?.let { formatNum(it) } ?: "")
  }
  var timeInput by remember(item.sink.id) {
    mutableStateOf(item.check?.timeToHotSec?.toString() ?: "")
  }
  var blendedInput by remember(item.sink.id) {
    mutableStateOf(item.check?.blendedOutletC?.let { formatNum(it) } ?: "")
  }
  var notesInput by remember(item.sink.id) {
    mutableStateOf(item.check?.correctiveNotes ?: item.sink.notes)
  }
  var manualOverrideEnabled by remember(item.sink.id) {
    mutableStateOf(item.check?.isManualOverride ?: false)
  }
  var manualPassValue by remember(item.sink.id) {
    mutableStateOf(item.check?.isPass ?: true)
  }
  var showTimerCard by remember { mutableStateOf(false) }

  val coldVal = coldInput.toDoubleOrNull()
  val hotVal = hotInput.toDoubleOrNull()
  val timeVal = timeInput.toIntOrNull()
  val blendedVal = blendedInput.toDoubleOrNull()

  val evaluation = remember(valveType, coldVal, hotVal, timeVal, blendedVal, blendedMaxCelsius) {
    Hsg274Evaluator.evaluate(
      valveType = valveType,
      coldTempC = coldVal,
      hotSupplyC = hotVal,
      timeToHotSec = timeVal,
      blendedOutletC = blendedVal,
      blendedMaxCelsius = blendedMaxCelsius,
    )
  }

  val hasAnyInput = coldVal != null || hotVal != null || timeVal != null || blendedVal != null
  val effectivePass = if (manualOverrideEnabled) manualPassValue else evaluation.autoPass
  val statusColors = LocalStatusColors.current

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .imePadding()
        .navigationBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Sheet Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = item.roomName,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = item.sink.name,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        PassFailBadge(
          state = when {
            !hasAnyInput && !manualOverrideEnabled -> CheckBadgeState.PENDING
            effectivePass -> CheckBadgeState.PASS
            else -> CheckBadgeState.FAIL
          },
        )
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.size(48.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close check sheet",
          )
        }
      }

      // Valve Type Selector
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Valve Type",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ValveTypeSelector(
          selected = valveType,
          onSelect = { valveType = it },
        )
      }

      // Optional Built-in Flush Timer Card
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          TextButton(
            onClick = { showTimerCard = !showTimerCard },
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("toggle_flush_timer_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Timer,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            val timerPreview = if (flushTimer.elapsedSeconds > 0 || flushTimer.isRunning) {
              "Flush Timer (${formatSecondsClock(flushTimer.elapsedSeconds)})"
            } else {
              "Optional Flush Timer (1 min / 2 min)"
            }
            Text(
              text = timerPreview,
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            Icon(
              imageVector = if (showTimerCard) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          AnimatedVisibility(visible = showTimerCard) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                FlushTimerTarget.entries.forEach { target ->
                  FilterChip(
                    selected = flushTimer.target == target,
                    onClick = { onSelectTimerTarget(target) },
                    label = { Text(target.label) },
                    modifier = Modifier.weight(1f),
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column {
                  Text(
                    text = formatSecondsClock(flushTimer.elapsedSeconds),
                    style = MonoTimerStyle,
                    color = MaterialTheme.colorScheme.secondary,
                  )
                  val targetSec = flushTimer.target.targetSeconds
                  val remaining = (targetSec - flushTimer.elapsedSeconds).coerceAtLeast(0)
                  Text(
                    text = if (flushTimer.elapsedSeconds >= targetSec) {
                      "Target ${targetSec}s reached"
                    } else {
                      "${remaining}s to ${targetSec}s target"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  OutlinedButton(
                    onClick = onResetTimer,
                    modifier = Modifier.heightIn(min = 48.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Refresh,
                      contentDescription = "Reset timer",
                      modifier = Modifier.size(18.dp),
                    )
                  }
                  Button(
                    onClick = onToggleTimer,
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("start_pause_timer_button"),
                  ) {
                    Icon(
                      imageVector = if (flushTimer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (flushTimer.isRunning) "Pause" else "Start")
                  }
                }
              }

              LinearProgressIndicator(
                progress = {
                  (flushTimer.elapsedSeconds.toFloat() / flushTimer.target.targetSeconds.toFloat())
                    .coerceIn(0f, 1f)
                },
                modifier = Modifier.fillMaxWidth(),
              )

              OutlinedButton(
                onClick = { timeInput = flushTimer.elapsedSeconds.toString() },
                enabled = flushTimer.elapsedSeconds > 0,
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("apply_timer_button"),
              ) {
                Text("Use ${flushTimer.elapsedSeconds}s as Time to Hot")
              }
            }
          }
        }
      }

      // Numeric Temperature & Time Inputs (2x2 Grid)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        TemperatureField(
          value = coldInput,
          onValueChange = { coldInput = sanitizeDecimalInput(it) },
          label = "Cold Temp (°C)",
          supportingText = "Target: < 20.0 °C (2m)",
          status = evaluation.coldStatus,
          modifier = Modifier
            .weight(1f)
            .testTag("cold_temp_input"),
        )
        TemperatureField(
          value = hotInput,
          onValueChange = { hotInput = sanitizeDecimalInput(it) },
          label = "Hot Supply (°C)",
          supportingText = "Pre-TMV: ≥ 50.0 °C",
          status = evaluation.hotStatus,
          modifier = Modifier
            .weight(1f)
            .testTag("hot_supply_input"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        TemperatureField(
          value = timeInput,
          onValueChange = { timeInput = it.filter { ch -> ch.isDigit() }.take(4) },
          label = "Time to Hot (sec)",
          supportingText = "Target: ≤ 60 sec",
          status = evaluation.timeToHotStatus,
          isInteger = true,
          modifier = Modifier
            .weight(1f)
            .testTag("time_to_hot_input"),
        )
        val maxStr = String.format(Locale.US, "%.0f", blendedMaxCelsius)
        TemperatureField(
          value = blendedInput,
          onValueChange = { blendedInput = sanitizeDecimalInput(it) },
          label = "Blended Outlet (°C)",
          supportingText = if (valveType == ValveType.NONE) {
            "Optional (no TMV)"
          } else {
            "Target: 38–$maxStr °C"
          },
          status = evaluation.blendedStatus,
          modifier = Modifier
            .weight(1f)
            .testTag("blended_outlet_input"),
        )
      }

      // Auto Pass/Fail & Manual Override Card
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = when {
          !hasAnyInput && !manualOverrideEnabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
          effectivePass -> statusColors.passContainer.copy(alpha = 0.65f)
          else -> statusColors.failContainer.copy(alpha = 0.75f)
        },
        border = BorderStroke(
          1.dp,
          when {
            !hasAnyInput && !manualOverrideEnabled -> MaterialTheme.colorScheme.outline
            effectivePass -> statusColors.pass.copy(alpha = 0.4f)
            else -> statusColors.fail.copy(alpha = 0.4f)
          },
        ),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = when {
                  manualOverrideEnabled -> "Manual Override: ${if (manualPassValue) "PASS" else "FAIL"}"
                  !hasAnyInput -> "Enter temperature readings to auto-evaluate"
                  evaluation.autoPass -> "All entered readings meet HSG274 targets"
                  else -> "Threshold alert detected"
                },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (!manualOverrideEnabled && evaluation.failureReasons.isNotEmpty()) {
                Text(
                  text = evaluation.failureReasons.joinToString(" • "),
                  style = MaterialTheme.typography.bodySmall,
                  color = statusColors.fail,
                )
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Manual Pass/Fail Override",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Switch(
              checked = manualOverrideEnabled,
              onCheckedChange = { enabled ->
                manualOverrideEnabled = enabled
                if (enabled) manualPassValue = evaluation.autoPass
              },
              modifier = Modifier.testTag("manual_override_switch"),
            )
          }

          AnimatedVisibility(visible = manualOverrideEnabled) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FilterChip(
                selected = manualPassValue,
                onClick = { manualPassValue = true },
                label = { Text("Force Pass") },
                modifier = Modifier.weight(1f),
              )
              FilterChip(
                selected = !manualPassValue,
                onClick = { manualPassValue = false },
                label = { Text("Force Fail") },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }

      // Corrective Action / Notes
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Corrective Action / Notes",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          CORRECTIVE_PRESETS.forEach { preset ->
            SuggestionChip(
              onClick = {
                notesInput = if (notesInput.isBlank()) {
                  preset
                } else if (notesInput.contains(preset, ignoreCase = true)) {
                  notesInput
                } else {
                  "$notesInput; $preset"
                }
              },
              label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
        OutlinedTextField(
          value = notesInput,
          onValueChange = { notesInput = it },
          label = { Text("Notes / escalation actions") },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("corrective_notes_input"),
        )
      }

      // Action Buttons
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (item.check != null) {
          OutlinedButton(
            onClick = { onClear(item.sink) },
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = "Clear entry",
              modifier = Modifier.size(18.dp),
            )
          }
        }
        OutlinedButton(
          onClick = {
            onSave(
              item.sink,
              valveType,
              coldVal,
              hotVal,
              timeVal,
              blendedVal,
              effectivePass,
              manualOverrideEnabled,
              notesInput,
            )
          },
          enabled = hasAnyInput || manualOverrideEnabled,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("save_check_button"),
        ) {
          Text("Save")
        }
        if (hasNextSink) {
          Button(
            onClick = {
              onSaveAndNext(
                item.sink,
                valveType,
                coldVal,
                hotVal,
                timeVal,
                blendedVal,
                effectivePass,
                manualOverrideEnabled,
                notesInput,
              )
            },
            enabled = hasAnyInput || manualOverrideEnabled,
            modifier = Modifier
              .weight(1.3f)
              .heightIn(min = 48.dp)
              .testTag("save_next_check_button"),
          ) {
            Text("Save & Next")
          }
        }
      }
      Spacer(Modifier.height(8.dp))
    }
  }
}

@Composable
private fun TemperatureField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  supportingText: String,
  status: RuleStatus,
  isInteger: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val statusColors = LocalStatusColors.current
  val trailingIcon: @Composable (() -> Unit)? = when (status) {
    RuleStatus.PASS -> {
      {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = "Within target",
          tint = statusColors.pass,
          modifier = Modifier.size(18.dp),
        )
      }
    }
    RuleStatus.FAIL -> {
      {
        Icon(
          imageVector = Icons.Rounded.Error,
          contentDescription = "Outside target",
          tint = statusColors.fail,
          modifier = Modifier.size(18.dp),
        )
      }
    }
    else -> null
  }

  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    label = { Text(label, maxLines = 1) },
    supportingText = { Text(supportingText, maxLines = 1) },
    singleLine = true,
    isError = status == RuleStatus.FAIL,
    trailingIcon = trailingIcon,
    keyboardOptions = KeyboardOptions(
      keyboardType = if (isInteger) KeyboardType.Number else KeyboardType.Decimal,
      imeAction = ImeAction.Next,
    ),
    modifier = modifier,
  )
}

private fun sanitizeDecimalInput(raw: String): String {
  val filtered = raw.filter { it.isDigit() || it == '.' }
  val firstDot = filtered.indexOf('.')
  return if (firstDot == -1) {
    filtered.take(5)
  } else {
    val before = filtered.substring(0, firstDot + 1)
    val after = filtered.substring(firstDot + 1).replace(".", "").take(2)
    (before + after).take(6)
  }
}

private fun formatNum(value: Double): String = String.format(Locale.US, "%.1f", value)

private fun formatSecondsClock(totalSeconds: Int): String {
  val mins = totalSeconds / 60
  val secs = totalSeconds % 60
  return String.format(Locale.US, "%02d:%02d", mins, secs)
}
