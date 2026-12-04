package com.example.domain

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.local.ReportRowEntity
import com.example.data.local.ReportWithRows
import com.example.utils.DateFormatters
import java.io.OutputStream
import java.util.Locale

object PdfReportGenerator {
  // Landscape A4 in points (72 dpi)
  private const val PAGE_WIDTH = 842
  private const val PAGE_HEIGHT = 595
  private const val MARGIN_X = 36f
  private const val MARGIN_TOP = 34f
  private const val FOOTER_Y = 572f
  private const val TABLE_BOTTOM_LIMIT = 534f

  // Column widths summing to 770f (842 - 72)
  private val COL_WIDTHS = floatArrayOf(138f, 84f, 84f, 86f, 72f, 88f, 56f, 162f)

  private val COLOR_COBALT = Color.rgb(27, 77, 126)
  private val COLOR_TEXT_DARK = Color.rgb(15, 23, 42)
  private val COLOR_TEXT_MUTED = Color.rgb(71, 85, 105)
  private val COLOR_ALT_ROW = Color.rgb(244, 247, 252)
  private val COLOR_BORDER = Color.rgb(148, 163, 184)
  private val COLOR_PASS = Color.rgb(21, 122, 76)
  private val COLOR_FAIL = Color.rgb(179, 38, 30)

  fun writeReportPdf(reportWithRows: ReportWithRows, outputStream: OutputStream) {
    val pdf = PdfDocument()
    try {
      val report = reportWithRows.report
      val rows = reportWithRows.rows

      val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_TEXT_DARK
        textSize = 9.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
      }
      val assetPaint = TextPaint(cellPaint).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      }

      // Pre-paginate rows so we know exact Page X of Y on every page
      val tablePages = paginateRows(rows, assetPaint, cellPaint)
      val totalPages = tablePages.size + 1 // +1 for Page 2 Recording Notes

      tablePages.forEachIndexed { index, pageRows ->
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 1).create()
        val page = pdf.startPage(pageInfo)
        drawTablePage(
          canvas = page.canvas,
          reportWithRows = reportWithRows,
          pageRows = pageRows,
          pageNumber = index + 1,
          totalPages = totalPages,
          isFirstPage = index == 0,
          isLastTablePage = index == tablePages.lastIndex,
          assetPaint = assetPaint,
          cellPaint = cellPaint,
        )
        pdf.finishPage(page)
      }

      // Final Page: Recording Notes for Mixed Valve Setups (HSG274 Part 2)
      val notesPageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, totalPages).create()
      val notesPage = pdf.startPage(notesPageInfo)
      drawNotesPage(
        canvas = notesPage.canvas,
        blendedMaxCelsius = report.blendedMaxCelsius,
        pageNumber = totalPages,
        totalPages = totalPages,
      )
      pdf.finishPage(notesPage)

      pdf.writeTo(outputStream)
      outputStream.flush()
    } finally {
      pdf.close()
    }
  }

  private fun paginateRows(
    rows: List<ReportRowEntity>,
    assetPaint: TextPaint,
    cellPaint: TextPaint,
  ): List<List<MeasuredRow>> {
    if (rows.isEmpty()) return listOf(emptyList())

    val pages = mutableListOf<List<MeasuredRow>>()
    var currentPage = mutableListOf<MeasuredRow>()
    val headerHeightFirstPage = 86f
    val headerHeightContPage = 44f
    val tableHeaderHeight = 46f

    var currentY = MARGIN_TOP + headerHeightFirstPage + tableHeaderHeight

    for (row in rows) {
      val measured = measureRow(row, assetPaint, cellPaint)
      if (currentPage.isNotEmpty() && currentY + measured.height > TABLE_BOTTOM_LIMIT) {
        pages.add(currentPage)
        currentPage = mutableListOf()
        currentY = MARGIN_TOP + headerHeightContPage + tableHeaderHeight
      }
      currentPage.add(measured)
      currentY += measured.height
    }

    if (currentPage.isNotEmpty()) {
      pages.add(currentPage)
    }
    return pages
  }

  private data class MeasuredRow(
    val row: ReportRowEntity,
    val assetLayout: StaticLayout,
    val notesLayout: StaticLayout,
    val height: Float,
  )

  private fun measureRow(
    row: ReportRowEntity,
    assetPaint: TextPaint,
    cellPaint: TextPaint,
  ): MeasuredRow {
    val assetWidth = (COL_WIDTHS[0] - 10f).toInt()
    val notesWidth = (COL_WIDTHS[7] - 10f).toInt()
    val assetLayout = StaticLayout.Builder
      .obtain(row.assetLabel, 0, row.assetLabel.length, assetPaint, assetWidth)
      .setAlignment(Layout.Alignment.ALIGN_NORMAL)
      .setLineSpacing(1.5f, 1.0f)
      .build()
    val notesText = row.correctiveNotes.ifBlank { "—" }
    val notesLayout = StaticLayout.Builder
      .obtain(notesText, 0, notesText.length, cellPaint, notesWidth)
      .setAlignment(Layout.Alignment.ALIGN_NORMAL)
      .setLineSpacing(1.5f, 1.0f)
      .build()
    val maxTextH = maxOf(assetLayout.height.toFloat(), notesLayout.height.toFloat())
    val rowHeight = maxOf(24f, maxTextH + 10f)
    return MeasuredRow(row, assetLayout, notesLayout, rowHeight)
  }

  private fun drawTablePage(
    canvas: Canvas,
    reportWithRows: ReportWithRows,
    pageRows: List<MeasuredRow>,
    pageNumber: Int,
    totalPages: Int,
    isFirstPage: Boolean,
    isLastTablePage: Boolean,
    assetPaint: TextPaint,
    cellPaint: TextPaint,
  ) {
    val report = reportWithRows.report
    var y = MARGIN_TOP

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = COLOR_COBALT
      textSize = if (isFirstPage) 16f else 12.5f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    canvas.drawText(
      "Legionella Monthly Sentinel & Outlet Temperature Log",
      MARGIN_X,
      y + titlePaint.textSize,
      titlePaint,
    )
    y += if (isFirstPage) 26f else 20f

    val metaLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = COLOR_TEXT_DARK
      textSize = 9.5f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val metaValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = COLOR_TEXT_DARK
      textSize = 9.5f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }

    if (isFirstPage) {
      val buildingAndSite = buildString {
        append(report.buildingName)
        if (report.siteLocation.isNotBlank()) {
          append(" — ")
          append(report.siteLocation)
        }
      }
      val monthYear = DateFormatters.monthYearLabel(report.year, report.month)
      val finalizedDate = DateFormatters.shortDate(report.finalizedAt)

      // Row 1 of metadata: Building/Site and Month/Year
      drawMetaField(canvas, MARGIN_X, y, "Building / Site:", buildingAndSite, 380f, metaLabelPaint, metaValuePaint)
      drawMetaField(canvas, MARGIN_X + 395f, y, "Month / Year:", monthYear, 165f, metaLabelPaint, metaValuePaint)
      drawMetaField(canvas, MARGIN_X + 575f, y, "Date:", finalizedDate, 195f, metaLabelPaint, metaValuePaint)
      y += 18f

      // Row 2 of metadata: Checked By and Summary
      val summary = "Checked: ${report.checkedCount}/${report.totalSinks}  |  Pass: ${report.passCount}  |  Fail: ${report.failCount}"
      drawMetaField(canvas, MARGIN_X, y, "Checked By:", report.inspectorName, 380f, metaLabelPaint, metaValuePaint)
      drawMetaField(canvas, MARGIN_X + 395f, y, "Summary:", summary, 375f, metaLabelPaint, metaValuePaint)
      y += 16f
    } else {
      val contText = "${report.buildingName} (${report.siteLocation})  •  ${DateFormatters.monthYearLabel(report.year, report.month)}  •  Checked By: ${report.inspectorName}"
      canvas.drawText(contText, MARGIN_X, y + 4f, metaValuePaint)
      y += 12f
    }

    // Thick cobalt separator line
    val rulePaint = Paint().apply {
      color = COLOR_COBALT
      strokeWidth = 2f
    }
    canvas.drawLine(MARGIN_X, y, MARGIN_X + COL_WIDTHS.sum(), y, rulePaint)
    y += 8f

    // Table Header
    val headerHeight = 46f
    drawTableHeader(canvas, y, headerHeight, report.blendedMaxCelsius)
    y += headerHeight

    // Table Rows
    val bgPaint = Paint()
    val borderPaint = Paint().apply {
      color = COLOR_BORDER
      strokeWidth = 0.75f
      style = Paint.Style.STROKE
    }
    val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      textSize = 9.5f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    pageRows.forEachIndexed { idx, measured ->
      val r = measured.row
      val rowH = measured.height
      val totalW = COL_WIDTHS.sum()

      bgPaint.color = if (idx % 2 == 1) COLOR_ALT_ROW else Color.WHITE
      canvas.drawRect(MARGIN_X, y, MARGIN_X + totalW, y + rowH, bgPaint)

      var x = MARGIN_X

      // Col 0: Asset / Room ID
      canvas.save()
      canvas.translate(x + 5f, y + 5f)
      measured.assetLayout.draw(canvas)
      canvas.restore()
      x += COL_WIDTHS[0]

      val textCenterY = y + (rowH / 2f) + 3.5f

      // Col 1: Valve Type
      canvas.drawText(r.valveType.label, x + 5f, textCenterY, cellPaint)
      x += COL_WIDTHS[1]

      // Col 2: Cold Temp
      canvas.drawText(formatTempCell(r.coldTempC), x + 5f, textCenterY, cellPaint)
      x += COL_WIDTHS[2]

      // Col 3: Hot Supply
      canvas.drawText(formatTempCell(r.hotSupplyC), x + 5f, textCenterY, cellPaint)
      x += COL_WIDTHS[3]

      // Col 4: Time to Hot
      val timeText = r.timeToHotSec?.let { "${it}s" } ?: "—"
      canvas.drawText(timeText, x + 5f, textCenterY, cellPaint)
      x += COL_WIDTHS[4]

      // Col 5: Blended Outlet
      canvas.drawText(formatTempCell(r.blendedOutletC), x + 5f, textCenterY, cellPaint)
      x += COL_WIDTHS[5]

      // Col 6: Pass / Fail
      val (statusText, statusColor) = when {
        !r.isChecked -> "—" to COLOR_TEXT_MUTED
        r.isPass -> "Pass" to COLOR_PASS
        else -> "Fail" to COLOR_FAIL
      }
      statusPaint.color = statusColor
      canvas.drawText(statusText, x + 5f, textCenterY, statusPaint)
      x += COL_WIDTHS[6]

      // Col 7: Corrective Action / Notes
      canvas.save()
      canvas.translate(x + 5f, y + 5f)
      measured.notesLayout.draw(canvas)
      canvas.restore()

      // Draw row borders & vertical column dividers
      canvas.drawRect(MARGIN_X, y, MARGIN_X + totalW, y + rowH, borderPaint)
      var colX = MARGIN_X
      for (i in 0 until COL_WIDTHS.size - 1) {
        colX += COL_WIDTHS[i]
        canvas.drawLine(colX, y, colX, y + rowH, borderPaint)
      }

      y += rowH
    }

    if (isLastTablePage && y + 28f < FOOTER_Y) {
      val noteCaptionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_COBALT
        textSize = 9.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      }
      canvas.drawText(
        "Recording Notes for Mixed Valve Setups (HSG274 Part 2) — see final page",
        MARGIN_X,
        y + 18f,
        noteCaptionPaint,
      )
    }

    drawFooter(canvas, pageNumber, totalPages)
  }

  private fun drawMetaField(
    canvas: Canvas,
    x: Float,
    y: Float,
    label: String,
    value: String,
    maxWidth: Float,
    labelPaint: Paint,
    valuePaint: Paint,
  ) {
    canvas.drawText(label, x, y, labelPaint)
    val labelW = labelPaint.measureText(label) + 5f
    val avail = (maxWidth - labelW).coerceAtLeast(30f)
    val ellipsized = ellipsize(value, valuePaint, avail)
    canvas.drawText(ellipsized, x + labelW, y, valuePaint)
  }

  private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
    if (paint.measureText(text) <= maxWidth) return text
    var end = text.length
    while (end > 0 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
      end--
    }
    return if (end > 0) text.substring(0, end) + "…" else ""
  }

  private fun drawTableHeader(
    canvas: Canvas,
    startY: Float,
    headerHeight: Float,
    blendedMaxCelsius: Double,
  ) {
    val totalW = COL_WIDTHS.sum()
    val headerBg = Paint().apply { color = COLOR_COBALT }
    canvas.drawRect(MARGIN_X, startY, MARGIN_X + totalW, startY + headerHeight, headerBg)

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 9f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.rgb(219, 234, 254)
      textSize = 7.5f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    val dividerPaint = Paint().apply {
      color = Color.argb(90, 255, 255, 255)
      strokeWidth = 0.75f
    }

    val maxStr = String.format(Locale.US, "%.0f", blendedMaxCelsius)
    val headers = listOf(
      "Asset / Room ID" to "",
      "Valve Type" to "2-Tap TMV / Single TMT / None",
      "Cold Temp (°C)" to "Target: < 20 °C within 2 min",
      "Hot Supply (°C)" to "Pre-TMV/TMT: ≥ 50 °C",
      "Time to Hot" to "Target: ≤ 60 sec",
      "Blended Outlet (°C)" to "Target: 38–$maxStr °C",
      "Pass / Fail" to "",
      "Corrective Action / Notes" to "",
    )

    var x = MARGIN_X
    headers.forEachIndexed { index, (title, sub) ->
      val colW = COL_WIDTHS[index]
      val textW = (colW - 10f).toInt()
      val titleLayout = StaticLayout.Builder
        .obtain(title, 0, title.length, titlePaint, textW)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .build()

      canvas.save()
      canvas.translate(x + 5f, startY + 6f)
      titleLayout.draw(canvas)
      if (sub.isNotEmpty()) {
        canvas.translate(0f, titleLayout.height.toFloat() + 2f)
        val subLayout = StaticLayout.Builder
          .obtain(sub, 0, sub.length, subPaint, textW)
          .setAlignment(Layout.Alignment.ALIGN_NORMAL)
          .build()
        subLayout.draw(canvas)
      }
      canvas.restore()

      if (index < headers.lastIndex) {
        canvas.drawLine(x + colW, startY, x + colW, startY + headerHeight, dividerPaint)
      }
      x += colW
    }
  }

  private fun drawNotesPage(
    canvas: Canvas,
    blendedMaxCelsius: Double,
    pageNumber: Int,
    totalPages: Int,
  ) {
    var y = MARGIN_TOP
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = COLOR_COBALT
      textSize = 15f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    canvas.drawText(
      "Recording Notes for Mixed Valve Setups (HSG274 Part 2)",
      MARGIN_X,
      y + 15f,
      titlePaint,
    )
    y += 30f

    val rulePaint = Paint().apply {
      color = COLOR_COBALT
      strokeWidth = 2f
    }
    canvas.drawLine(MARGIN_X, y, MARGIN_X + COL_WIDTHS.sum(), y, rulePaint)
    y += 22f

    val bulletTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = COLOR_TEXT_DARK
      textSize = 11f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val bulletBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = COLOR_TEXT_DARK
      textSize = 10.5f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }

    val maxStr = String.format(Locale.US, "%.1f", blendedMaxCelsius)
    val notes = listOf(
      "• Cold Water (Both setups):" to
        "Run the cold tap (or turn a single TMT fully to cold) and record the temperature once stabilised, within 2 minutes of opening. Target is below 20 °C.",
      "• Hot Supply vs. Blended Outlet (2-Tap TMV):" to
        "Because the TMV caps the hot tap at ~38–43 °C, measure the Hot Supply Temp on the hot inlet pipe or isolation valve upstream of the valve (using a surface contact probe or infrared thermometer) to confirm it reaches ≥ 50 °C within 1 minute, then record the Blended Outlet Temp from the hot tap spout.",
      "• Hot Supply vs. Blended Outlet (Single TMT):" to
        "Measure the Hot Supply Temp at the hot inlet feed before the TMT, time how long it takes to reach ≥ 50 °C, and record the maximum spout discharge temperature under Blended Outlet Temp.",
      "• Sign-Off & Escalation:" to
        "Flag any cold reading ≥ 20 °C, hot supply < 50 °C after 1 minute, or blended outlet exceeding its set maximum (configured max: $maxStr °C; typically 41 °C for washbasins in schools/care settings) as a Fail and log flushing, strainer cleaning, or valve recalibration in the final column.",
    )

    val textWidth = (COL_WIDTHS.sum() - 18f).toInt()
    for ((heading, body) in notes) {
      val combined = "$heading $body"
      val layout = StaticLayout.Builder
        .obtain(combined, 0, combined.length, bulletBodyPaint, textWidth)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(3f, 1.0f)
        .build()
      // Draw heading slightly bolder by overlaying heading substring? Keep crisp single-block StaticLayout or draw heading on top line
      canvas.drawText(heading, MARGIN_X, y + 11f, bulletTitlePaint)
      val bodyLayout = StaticLayout.Builder
        .obtain(body, 0, body.length, bulletBodyPaint, textWidth - 14)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(3f, 1.0f)
        .build()
      canvas.save()
      canvas.translate(MARGIN_X + 14f, y + 17f)
      bodyLayout.draw(canvas)
      canvas.restore()
      y += 24f + bodyLayout.height + 14f
    }

    drawFooter(canvas, pageNumber, totalPages)
  }

  private fun drawFooter(canvas: Canvas, pageNumber: Int, totalPages: Int) {
    val linePaint = Paint().apply {
      color = COLOR_BORDER
      strokeWidth = 0.75f
    }
    canvas.drawLine(MARGIN_X, FOOTER_Y - 12f, MARGIN_X + COL_WIDTHS.sum(), FOOTER_Y - 12f, linePaint)

    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = COLOR_TEXT_MUTED
      textSize = 8.5f
      typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    canvas.drawText(
      "Legionella Monthly Sentinel & Outlet Temperature Log (HSG274 Part 2)",
      MARGIN_X,
      FOOTER_Y,
      footerPaint,
    )
    val pageText = "Page $pageNumber of $totalPages"
    val pageW = footerPaint.measureText(pageText)
    canvas.drawText(pageText, MARGIN_X + COL_WIDTHS.sum() - pageW, FOOTER_Y, footerPaint)
  }

  private fun formatTempCell(value: Double?): String {
    return value?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
  }
}
