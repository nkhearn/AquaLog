package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AddHomeWork
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SiteProfileEntity
import com.example.data.repository.RoomChecklistGroup
import com.example.data.repository.SinkCheckItem
import com.example.ui.components.CheckBadgeState
import com.example.ui.components.PassFailBadge
import com.example.ui.components.StatusDot
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.MonoMetricStyle
import com.example.utils.DateFormatters
import java.util.Locale

@Composable
fun CheckScreen(
  siteProfile: SiteProfileEntity,
  yearMonth: Pair<Int, Int>,
  groups: List<RoomChecklistGroup>,
  onShiftMonth: (Int) -> Unit,
  onSelectSink: (SinkCheckItem) -> Unit,
  onFinalizeReport: () -> Unit,
  onClearMonthDrafts: () -> Unit,
  onNavigateToSettings: () -> Unit,
  onLaunchImportSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val totalSinks = groups.sumOf { it.totalCount }
  val checkedSinks = groups.sumOf { it.checkedCount }
  val passCount = groups.sumOf { it.passCount }
  val failCount = groups.sumOf { it.failCount }

  val expandedRooms = remember { mutableStateMapOf<Long, Boolean>() }
  var showFinalizeDialog by remember { mutableStateOf(false) }
  var showClearConfirmDialog by remember { mutableStateOf(false) }

  val statusColors = LocalStatusColors.current

  Column(modifier = modifier.fillMaxSize()) {
    LazyColumn(
      modifier = Modifier.weight(1f),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Hero Site & Month Header Card
      item {
        SiteMonthHeaderCard(
          siteProfile = siteProfile,
          yearMonth = yearMonth,
          totalSinks = totalSinks,
          checkedSinks = checkedSinks,
          passCount = passCount,
          failCount = failCount,
          onShiftMonth = onShiftMonth,
          onEditSiteClick = onNavigateToSettings,
          onClearDraftClick = if (checkedSinks > 0) {
            { showClearConfirmDialog = true }
          } else {
            null
          },
        )
      }

      if (groups.isEmpty() || totalSinks == 0) {
        item {
          EmptyChecklistGuideCard(
            hasRoomsWithoutSinks = groups.isNotEmpty() && totalSinks == 0,
            onSetupClick = onNavigateToSettings,
            onImportClick = onLaunchImportSettings,
          )
        }
      } else {
        items(groups, key = { it.room.id }) { group ->
          val isExpanded = expandedRooms[group.room.id] ?: true
          RoomChecklistCard(
            group = group,
            isExpanded = isExpanded,
            onToggleExpand = { expandedRooms[group.room.id] = !isExpanded },
            onSelectSink = onSelectSink,
          )
        }
      }
    }

    // Sticky Bottom Finalize Bar when sinks are configured
    if (totalSinks > 0) {
      Surface(
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "$checkedSinks of $totalSinks sinks checked",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = if (checkedSinks == 0) {
                "Tap any sink above to record temperatures"
              } else {
                "$passCount pass • $failCount fail"
              },
              style = MaterialTheme.typography.bodySmall,
              color = if (failCount > 0) statusColors.fail else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Spacer(Modifier.width(12.dp))
          Button(
            onClick = { showFinalizeDialog = true },
            enabled = checkedSinks > 0,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("finalize_report_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.AssignmentTurnedIn,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("Finalize")
          }
        }
      }
    }
  }

  if (showFinalizeDialog) {
    val unchecked = (totalSinks - checkedSinks).coerceAtLeast(0)
    AlertDialog(
      onDismissRequest = { showFinalizeDialog = false },
      title = { Text("Finalize Monthly Report?") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Creates an immutable ${DateFormatters.monthYearLabel(yearMonth.first, yearMonth.second)} report ready for PDF export.",
            style = MaterialTheme.typography.bodyMedium,
          )
          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = "Building: ${siteProfile.buildingName.ifBlank { "Unnamed Building" }}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = "Location: ${siteProfile.siteLocation.ifBlank { "Unspecified Location" }}",
                style = MaterialTheme.typography.bodySmall,
              )
              Text(
                text = "Inspector: ${siteProfile.inspectorName.ifBlank { "Unspecified Inspector" }}",
                style = MaterialTheme.typography.bodySmall,
              )
              Text(
                text = "Checked: $checkedSinks / $totalSinks  •  Pass: $passCount  •  Fail: $failCount",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
              )
            }
          }
          if (unchecked > 0) {
            Text(
              text = "Note: $unchecked sink(s) have not been checked this month and will appear as Not Checked in the PDF.",
              style = MaterialTheme.typography.bodySmall,
              color = statusColors.warn,
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showFinalizeDialog = false
            onFinalizeReport()
          },
          modifier = Modifier.testTag("confirm_finalize_button"),
        ) {
          Text("Generate Report")
        }
      },
      dismissButton = {
        TextButton(onClick = { showFinalizeDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }

  if (showClearConfirmDialog) {
    AlertDialog(
      onDismissRequest = { showClearConfirmDialog = false },
      title = { Text("Clear Month Drafts?") },
      text = {
        Text(
          "Clear all logged readings for ${DateFormatters.monthYearLabel(yearMonth.first, yearMonth.second)}? Finalized reports in the Reports tab will not be affected."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showClearConfirmDialog = false
            onClearMonthDrafts()
          },
        ) {
          Text("Clear Drafts")
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirmDialog = false }) {
          Text("Keep")
        }
      },
    )
  }
}

@Composable
private fun SiteMonthHeaderCard(
  siteProfile: SiteProfileEntity,
  yearMonth: Pair<Int, Int>,
  totalSinks: Int,
  checkedSinks: Int,
  passCount: Int,
  failCount: Int,
  onShiftMonth: (Int) -> Unit,
  onEditSiteClick: () -> Unit,
  onClearDraftClick: (() -> Unit)?,
) {
  val statusColors = LocalStatusColors.current
  val gradientBrush = Brush.linearGradient(
    colors = listOf(
      MaterialTheme.colorScheme.primary,
      MaterialTheme.colorScheme.secondary,
    )
  )

  Card(
    shape = MaterialTheme.shapes.large,
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(gradientBrush)
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Month switcher row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        IconButton(
          onClick = { onShiftMonth(-1) },
          modifier = Modifier
            .size(48.dp)
            .testTag("previous_month_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = "Previous month",
            tint = MaterialTheme.colorScheme.onPrimary,
          )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = "MONTHLY CHECK LOG",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
          )
          Text(
            text = DateFormatters.monthYearLabel(yearMonth.first, yearMonth.second),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onPrimary,
          )
        }
        IconButton(
          onClick = { onShiftMonth(1) },
          modifier = Modifier
            .size(48.dp)
            .testTag("next_month_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Next month",
            tint = MaterialTheme.colorScheme.onPrimary,
          )
        }
      }

      // Building, Location, Inspector strip
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.14f),
        modifier = Modifier
          .fillMaxWidth()
          .clip(MaterialTheme.shapes.medium)
          .clickable(onClick = onEditSiteClick),
      ) {
        Column(
          modifier = Modifier.padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = siteProfile.buildingName.ifBlank { "Tap to set Building Name in Settings" },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Rounded.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                modifier = Modifier.size(14.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text(
                text = siteProfile.siteLocation.ifBlank { "Set site location" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                modifier = Modifier.size(14.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text(
                text = siteProfile.inspectorName.ifBlank { "Set inspector" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      if (totalSinks > 0) {
        val progress = checkedSinks.toFloat() / totalSinks.toFloat()
        LinearProgressIndicator(
          progress = { progress },
          modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(999.dp)),
          color = MaterialTheme.colorScheme.onPrimary,
          trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
              text = "$checkedSinks/$totalSinks Checked",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Text(
              text = "$passCount Pass",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            if (failCount > 0) {
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = statusColors.failContainer,
              ) {
                Text(
                  text = "$failCount Fail",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = statusColors.fail,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
            }
          }

          if (onClearDraftClick != null) {
            IconButton(
              onClick = onClearDraftClick,
              modifier = Modifier.size(48.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = "Clear month draft checks",
                tint = MaterialTheme.colorScheme.onPrimary,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun EmptyChecklistGuideCard(
  hasRoomsWithoutSinks: Boolean,
  onSetupClick: () -> Unit,
  onImportClick: () -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Icon(
            imageVector = Icons.Rounded.AddHomeWork,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
              .padding(12.dp)
              .size(28.dp),
          )
        }
        Column {
          Text(
            text = if (hasRoomsWithoutSinks) {
              "Add Sinks to Your Rooms"
            } else {
              "Quick Setup Guide"
            },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "100% offline HSG274 Part 2 temperature logging",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SetupStepRow("1", "Enter Building Name, Site Location & Inspector Name in Settings.")
        SetupStepRow("2", "Add Rooms and the Sinks inside each room with their valve type.")
        SetupStepRow("3", "Log monthly readings, then tap Finalize to generate & export PDFs.")
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          onClick = onSetupClick,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("empty_setup_settings_button"),
        ) {
          Text("Set Up Building & Rooms")
        }
        OutlinedButton(
          onClick = onImportClick,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("empty_import_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.FileUpload,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text("Import Settings From Another Device")
        }
      }
    }
  }
}

@Composable
private fun SetupStepRow(number: String, text: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(999.dp),
      color = MaterialTheme.colorScheme.primaryContainer,
      modifier = Modifier.size(24.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Text(
          text = number,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }
    }
    Text(
      text = text,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun RoomChecklistCard(
  group: RoomChecklistGroup,
  isExpanded: Boolean,
  onToggleExpand: () -> Unit,
  onSelectSink: (SinkCheckItem) -> Unit,
) {
  val statusColors = LocalStatusColors.current

  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Room Header Row
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable(onClick = onToggleExpand)
          .heightIn(min = 56.dp)
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = group.room.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "${group.checkedCount}/${group.totalCount} checked",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (group.passCount > 0) {
              StatusDot(color = statusColors.pass, label = "${group.passCount} pass")
            }
            if (group.failCount > 0) {
              StatusDot(color = statusColors.fail, label = "${group.failCount} fail")
            }
          }
        }
        Icon(
          imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = if (isExpanded) "Collapse room" else "Expand room",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      AnimatedVisibility(visible = isExpanded) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (group.items.isEmpty()) {
            Text(
              text = "No sinks in this room yet. Add sinks in Settings.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            )
          } else {
            group.items.forEach { item ->
              SinkRowCard(
                item = item,
                onClick = { onSelectSink(item) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SinkRowCard(
  item: SinkCheckItem,
  onClick: () -> Unit,
) {
  val check = item.check
  val badgeState = when {
    check == null -> CheckBadgeState.PENDING
    check.isPass -> CheckBadgeState.PASS
    else -> CheckBadgeState.FAIL
  }

  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
    modifier = Modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.medium)
      .clickable(onClick = onClick)
      .testTag("sink_item_${item.sink.id}"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = if (check != null) Icons.Rounded.CheckCircleOutline else Icons.Rounded.WaterDrop,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Column {
            Text(
              text = item.sink.name,
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = (check?.valveType ?: item.sink.defaultValveType).label,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        PassFailBadge(state = badgeState, compact = true)
      }

      if (check != null) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          MiniReading("Cold", check.coldTempC?.let { formatTemp(it) } ?: "—")
          MiniReading("Hot", check.hotSupplyC?.let { formatTemp(it) } ?: "—")
          MiniReading("Time", check.timeToHotSec?.let { "${it}s" } ?: "—")
          MiniReading("Blend", check.blendedOutletC?.let { formatTemp(it) } ?: "—")
        }
        if (check.correctiveNotes.isNotBlank()) {
          Text(
            text = check.correctiveNotes,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun MiniReading(label: String, value: String) {
  Column {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MonoMetricStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

private fun formatTemp(value: Double): String = String.format(Locale.US, "%.1f°", value)
