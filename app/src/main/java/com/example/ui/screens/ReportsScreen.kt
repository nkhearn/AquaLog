package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FinalizedReportEntity
import com.example.data.local.ReportRowEntity
import com.example.data.local.ReportWithRows
import com.example.ui.components.CheckBadgeState
import com.example.ui.components.MetricPill
import com.example.ui.components.PassFailBadge
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.MonoMetricStyle
import com.example.utils.DateFormatters
import java.util.Locale

@Composable
fun ReportsScreen(
  reports: List<FinalizedReportEntity>,
  selectedReportDetail: ReportWithRows?,
  onOpenReport: (Long) -> Unit,
  onCloseReport: () -> Unit,
  onSavePdf: (FinalizedReportEntity) -> Unit,
  onSharePdf: (FinalizedReportEntity) -> Unit,
  onDeleteReport: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (selectedReportDetail != null) {
    BackHandler(onBack = onCloseReport)
    ReportDetailView(
      reportWithRows = selectedReportDetail,
      onBack = onCloseReport,
      onSavePdf = { onSavePdf(selectedReportDetail.report) },
      onSharePdf = { onSharePdf(selectedReportDetail.report) },
      onDelete = { onDeleteReport(selectedReportDetail.report.id) },
      modifier = modifier,
    )
  } else {
    ReportsArchiveList(
      reports = reports,
      onOpenReport = onOpenReport,
      onSavePdf = onSavePdf,
      onSharePdf = onSharePdf,
      modifier = modifier,
    )
  }
}

@Composable
private fun ReportsArchiveList(
  reports: List<FinalizedReportEntity>,
  onOpenReport: (Long) -> Unit,
  onSavePdf: (FinalizedReportEntity) -> Unit,
  onSharePdf: (FinalizedReportEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  val statusColors = LocalStatusColors.current

  if (reports.isEmpty()) {
    Column(
      modifier = modifier
        .fillMaxSize()
        .padding(24.dp),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
      ) {
        Icon(
          imageVector = Icons.Rounded.Description,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier
            .padding(18.dp)
            .size(40.dp),
        )
      }
      Spacer(Modifier.size(16.dp))
      Text(
        text = "No Finalized Reports Yet",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(Modifier.size(6.dp))
      Text(
        text = "Record sink temperatures in the Check tab and press Finalize to generate an audit-ready PDF report.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    return
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Finalized Reports",
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "${reports.size} archived monthly log(s) • Tap to view or export PDF",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    items(reports, key = { it.id }) { report ->
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
          .fillMaxWidth()
          .clip(MaterialTheme.shapes.large)
          .clickable { onOpenReport(report.id) }
          .testTag("report_card_${report.id}"),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = DateFormatters.monthYearLabel(report.year, report.month),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "${report.buildingName} • ${report.siteLocation}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            PassFailBadge(
              state = if (report.failCount > 0) CheckBadgeState.FAIL else CheckBadgeState.PASS,
              compact = true,
            )
          }

          Text(
            text = "Checked by ${report.inspectorName} • Finalized ${DateFormatters.dateTime(report.finalizedAt)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            MetricPill(
              label = "Checked",
              value = "${report.checkedCount}/${report.totalSinks}",
              modifier = Modifier.weight(1f),
            )
            MetricPill(
              label = "Pass",
              value = report.passCount.toString(),
              accentColor = statusColors.pass,
              modifier = Modifier.weight(1f),
            )
            MetricPill(
              label = "Fail",
              value = report.failCount.toString(),
              accentColor = if (report.failCount > 0) statusColors.fail else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = { onSavePdf(report) },
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("export_pdf_button_${report.id}"),
            ) {
              Icon(
                imageVector = Icons.Rounded.PictureAsPdf,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text("Save PDF")
            }
            Button(
              onClick = { onSharePdf(report) },
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("share_pdf_button_${report.id}"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text("Share PDF")
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ReportDetailView(
  reportWithRows: ReportWithRows,
  onBack: () -> Unit,
  onSavePdf: () -> Unit,
  onSharePdf: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val report = reportWithRows.report
  val statusColors = LocalStatusColors.current
  var showDeleteDialog by remember { mutableStateOf(false) }

  Column(modifier = modifier.fillMaxSize()) {
    // Top bar
    Surface(
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier
            .size(48.dp)
            .testTag("report_detail_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back to reports",
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = DateFormatters.monthYearLabel(report.year, report.month),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = report.buildingName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = { showDeleteDialog = true },
          modifier = Modifier.size(48.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Delete report",
            tint = MaterialTheme.colorScheme.error,
          )
        }
      }
    }

    LazyColumn(
      modifier = Modifier.weight(1f),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Metadata Summary Card
      item {
        Card(
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "Legionella Monthly Sentinel & Outlet Temperature Log",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            HorizontalDivider()
            MetaRow("Building", report.buildingName)
            MetaRow("Site Location", report.siteLocation)
            MetaRow("Checked By", report.inspectorName)
            MetaRow("Finalized Date", DateFormatters.dateTime(report.finalizedAt))
            MetaRow("Blended Max Cap", "${String.format(Locale.US, "%.1f", report.blendedMaxCelsius)} °C")

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              MetricPill("Checked", "${report.checkedCount}/${report.totalSinks}", modifier = Modifier.weight(1f))
              MetricPill("Pass", "${report.passCount}", statusColors.pass, modifier = Modifier.weight(1f))
              MetricPill(
                "Fail",
                "${report.failCount}",
                if (report.failCount > 0) statusColors.fail else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
            }

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = onSavePdf,
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("detail_save_pdf_button"),
              ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save PDF")
              }
              Button(
                onClick = onSharePdf,
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("detail_share_pdf_button"),
              ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share PDF")
              }
            }
          }
        }
      }

      item {
        Text(
          text = "Outlet Readings (${reportWithRows.rows.size})",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      items(reportWithRows.rows, key = { it.id }) { row ->
        ReportRowCard(row = row)
      }
    }
  }

  if (showDeleteDialog) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      title = { Text("Delete Finalized Report?") },
      text = {
        Text(
          "Delete the ${DateFormatters.monthYearLabel(report.year, report.month)} report for ${report.buildingName}? This cannot be undone."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showDeleteDialog = false
            onDelete()
          },
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }
}

@Composable
private fun MetaRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
private fun ReportRowCard(row: ReportRowEntity) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = row.assetLabel,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = row.valveType.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        PassFailBadge(
          state = when {
            !row.isChecked -> CheckBadgeState.PENDING
            row.isPass -> CheckBadgeState.PASS
            else -> CheckBadgeState.FAIL
          },
          compact = true,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        CellReading("Cold", row.coldTempC?.let { formatTempC(it) } ?: "—")
        CellReading("Hot", row.hotSupplyC?.let { formatTempC(it) } ?: "—")
        CellReading("Time", row.timeToHotSec?.let { "${it}s" } ?: "—")
        CellReading("Blended", row.blendedOutletC?.let { formatTempC(it) } ?: "—")
      }

      if (row.correctiveNotes.isNotBlank()) {
        Text(
          text = "Notes: ${row.correctiveNotes}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun CellReading(label: String, value: String) {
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

private fun formatTempC(value: Double): String = String.format(Locale.US, "%.1f°C", value)
