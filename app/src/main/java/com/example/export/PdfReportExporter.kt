package com.example.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.example.model.DashboardMetrics
import com.example.model.DeliveryOrder
import com.example.model.Formatters
import com.example.model.QuestBonus
import com.example.model.ShiftSummary
import com.example.model.VaultSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class PdfReportData(
    val riderLabel: String,
    val filterSummary: String,
    val platformFilter: String,
    val generatedAtMillis: Long,
    val metrics: DashboardMetrics,
    val shiftSummaries: List<ShiftSummary>,
    val orders: List<DeliveryOrder>,
    val quests: List<QuestBonus>,
    val vaultSummary: VaultSummary? = null
)

object PdfReportExporter {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 32f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2f)
    private const val TOP_Y = 36f
    private const val BOTTOM_Y = PAGE_HEIGHT - 40f

    suspend fun generatePdfBytes(report: PdfReportData): ByteArray = withContext(Dispatchers.IO) {
        val document = PdfDocument()
        try {
            val renderer = PdfRenderer(document, report)
            renderer.render()
            ByteArrayOutputStream().use { out ->
                document.writeTo(out)
                out.toByteArray()
            }
        } finally {
            document.close()
        }
    }

    suspend fun writePdfToUri(context: Context, uri: Uri, report: PdfReportData): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bytes = generatePdfBytes(report)
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(bytes)
                    stream.flush()
                } ?: error("Could not open output destination")
                Unit
            }
        }

    suspend fun writePdfToShareUri(context: Context, fileName: String, report: PdfReportData): Result<Uri> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bytes = generatePdfBytes(report)
                val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
                reportsDir.listFiles()?.forEach { old ->
                    if (System.currentTimeMillis() - old.lastModified() > 86_400_000L) {
                        old.delete()
                    }
                }
                val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val outFile = File(reportsDir, safeName)
                FileOutputStream(outFile).use { stream ->
                    stream.write(bytes)
                    stream.flush()
                }
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
            }
        }

    private class PdfRenderer(
        private val document: PdfDocument,
        private val report: PdfReportData
    ) {
        private val bgWhite = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
        private val headerBannerPaint = Paint().apply { color = Color.parseColor("#0F172A"); style = Paint.Style.FILL }
        private val accentStripePaint = Paint().apply { color = Color.parseColor("#E11D48"); style = Paint.Style.FILL }
        private val cardFillPaint = Paint().apply { color = Color.parseColor("#F8FAFC"); style = Paint.Style.FILL }
        private val cardBorderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        private val tableHeaderPaint = Paint().apply { color = Color.parseColor("#1E293B"); style = Paint.Style.FILL }
        private val zebraRowPaint = Paint().apply { color = Color.parseColor("#F8FAFC"); style = Paint.Style.FILL }
        private val totalRowPaint = Paint().apply { color = Color.parseColor("#EEF2F7"); style = Paint.Style.FILL }
        private val gridLinePaint = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
        }

        private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val subtitleWhitePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val kpiLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val kpiValuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 12.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val kpiSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val thPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val cellBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val emeraldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#059669")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        private var pageNumber = 0
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas = Canvas()
        private var cursorY = TOP_Y

        fun render() {
            startNewPage()
            drawHeaderBanner()
            drawKpiSummaryGrid()
            drawShiftsTable()
            drawQuestsTable()
            drawOrdersTable()
            drawVaultTable()
            finishCurrentPage()
        }

        private fun startNewPage() {
            finishCurrentPage()
            pageNumber += 1
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = document.startPage(pageInfo)
            currentPage = page
            canvas = page.canvas
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgWhite)
            cursorY = TOP_Y
        }

        private fun finishCurrentPage() {
            val page = currentPage ?: return
            drawFooter()
            document.finishPage(page)
            currentPage = null
        }

        private fun drawFooter() {
            val y = PAGE_HEIGHT - 20f
            canvas.drawLine(MARGIN_X, y - 10f, MARGIN_X + CONTENT_WIDTH, y - 10f, gridLinePaint)
            canvas.drawText(
                "ShiftPulse Foodi BD • Generated ${Formatters.formatDateTime(report.generatedAtMillis)}",
                MARGIN_X,
                y,
                footerPaint
            )
            val pageLabel = "Page $pageNumber"
            val w = footerPaint.measureText(pageLabel)
            canvas.drawText(pageLabel, MARGIN_X + CONTENT_WIDTH - w, y, footerPaint)
        }

        private fun ensureSpace(requiredHeight: Float, onPageBreak: (() -> Unit)? = null) {
            if (cursorY + requiredHeight > BOTTOM_Y) {
                startNewPage()
                onPageBreak?.invoke()
            }
        }

        private fun drawHeaderBanner() {
            val bannerH = 68f
            val rect = RectF(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + bannerH)
            canvas.drawRoundRect(rect, 8f, 8f, headerBannerPaint)
            val stripe = RectF(MARGIN_X, cursorY, MARGIN_X + 6f, cursorY + bannerH)
            canvas.drawRoundRect(stripe, 4f, 4f, accentStripePaint)

            canvas.drawText("ShiftPulse • Foodi BD Earnings Report", MARGIN_X + 16f, cursorY + 23f, titlePaint)
            canvas.drawText(
                "Period: ${report.filterSummary}  •  Platform: ${report.platformFilter}",
                MARGIN_X + 16f,
                cursorY + 40f,
                subtitleWhitePaint
            )
            canvas.drawText(
                "Rider: ${report.riderLabel}  •  Generated ${Formatters.formatDateTime(report.generatedAtMillis)}",
                MARGIN_X + 16f,
                cursorY + 55f,
                subtitleWhitePaint
            )
            cursorY += bannerH + 14f
        }

        private fun drawKpiSummaryGrid() {
            val gap = 8f
            val cardW = (CONTENT_WIDTH - gap * 3f) / 4f
            val cardH = 50f
            val m = report.metrics
            val items = listOf(
                Triple("TOTAL EARNINGS", Formatters.formatCents(m.totalEarningsCents), "Base ${Formatters.formatCents(m.totalBasePayCents)}"),
                Triple("HOURLY AVG", Formatters.formatHourlyCents(m.hourlyAverageCents), "${Formatters.formatHoursDecimal(m.totalHoursWorked)} worked"),
                Triple("TIPS + QUESTS", Formatters.formatCents(m.totalTipsCents + m.totalQuestBonusCents), "Tips ${Formatters.formatCents(m.totalTipsCents)} • Q ${Formatters.formatCents(m.totalQuestBonusCents)}"),
                Triple("ACTIVITY", "${m.totalOrders} Drops", "${m.totalShifts} shifts in range")
            )
            items.forEachIndexed { idx, (label, value, sub) ->
                val left = MARGIN_X + idx * (cardW + gap)
                val rect = RectF(left, cursorY, left + cardW, cursorY + cardH)
                canvas.drawRoundRect(rect, 6f, 6f, cardFillPaint)
                canvas.drawRoundRect(rect, 6f, 6f, cardBorderPaint)
                canvas.drawText(label, left + 8f, cursorY + 14f, kpiLabelPaint)
                drawEllipsized(value, left + 8f, cursorY + 30f, cardW - 14f, kpiValuePaint)
                drawEllipsized(sub, left + 8f, cursorY + 42f, cardW - 14f, kpiSubPaint)
            }
            cursorY += cardH + 18f
        }

        private fun drawShiftsTable() {
            ensureSpace(56f)
            canvas.drawText("Shifts Summary (${report.shiftSummaries.size})", MARGIN_X, cursorY, sectionPaint)
            cursorY += 8f

            val cols = floatArrayOf(130f, 70f, 52f, 40f, 58f, 55f, 63f, 63f) // sum = 531f
            val headers = listOf("Shift Window", "Platform", "Time", "Drops", "Base", "Tips", "Total", "Rate")
            val rightAlign = booleanArrayOf(false, false, true, true, true, true, true, true)

            drawTableHeader(headers, cols, rightAlign)

            if (report.shiftSummaries.isEmpty()) {
                drawEmptyTableRow("No shifts recorded in selected filter window.")
                cursorY += 14f
                return
            }

            report.shiftSummaries.forEachIndexed { index, summary ->
                ensureSpace(22f) {
                    canvas.drawText("Shifts Summary (cont.)", MARGIN_X, cursorY, sectionPaint)
                    cursorY += 8f
                    drawTableHeader(headers, cols, rightAlign)
                }
                val shift = summary.shift
                val durationMs = shift.durationMillis(report.generatedAtMillis)
                val window = "${Formatters.formatDateShort(shift.startedAtMillis)} • ${Formatters.formatShiftWindow(shift)}"
                val values = listOf(
                    window,
                    shift.platform,
                    Formatters.formatDurationCompact(durationMs),
                    summary.orders.size.toString(),
                    Formatters.formatCents(summary.totalBasePayCents),
                    Formatters.formatCents(summary.totalTipCents),
                    Formatters.formatCents(summary.totalEarnedCents),
                    Formatters.formatHourlyCents(summary.hourlyRateCents(report.generatedAtMillis))
                )
                drawTableRow(values, cols, rightAlign, isZebra = index % 2 == 1, highlightColIndex = 6)
            }

            ensureSpace(22f)
            val totalBase = report.shiftSummaries.sumOf { it.totalBasePayCents }
            val totalTip = report.shiftSummaries.sumOf { it.totalTipCents }
            val totalEarned = totalBase + totalTip
            val totalDur = report.shiftSummaries.sumOf { it.shift.durationMillis(report.generatedAtMillis) }
            val totalDrops = report.shiftSummaries.sumOf { it.orders.size }
            drawTableTotalRow(
                listOf(
                    "Shift Totals (${report.shiftSummaries.size})",
                    "",
                    Formatters.formatDurationCompact(totalDur),
                    totalDrops.toString(),
                    Formatters.formatCents(totalBase),
                    Formatters.formatCents(totalTip),
                    Formatters.formatCents(totalEarned),
                    ""
                ),
                cols,
                rightAlign
            )
            cursorY += 16f
        }

        private fun drawQuestsTable() {
            if (report.quests.isEmpty()) return
            ensureSpace(56f)
            canvas.drawText("Quest Bonuses (${report.quests.size})", MARGIN_X, cursorY, sectionPaint)
            cursorY += 8f

            val cols = floatArrayOf(90f, 195f, 80f, 76f, 90f) // sum = 531f
            val headers = listOf("Date", "Quest Milestone", "Platform", "Drops", "Bonus Earned")
            val rightAlign = booleanArrayOf(false, false, false, true, true)

            drawTableHeader(headers, cols, rightAlign)

            report.quests.forEachIndexed { index, quest ->
                ensureSpace(22f) {
                    canvas.drawText("Quest Bonuses (cont.)", MARGIN_X, cursorY, sectionPaint)
                    cursorY += 8f
                    drawTableHeader(headers, cols, rightAlign)
                }
                val dateLabel = quest.earnedAtMillis?.let { Formatters.formatDateShort(it) }
                    ?: quest.dayKey.ifBlank { "In Progress" }
                val values = listOf(
                    dateLabel,
                    quest.title,
                    quest.platform,
                    "${quest.completedDeliveries}/${quest.targetDeliveries}",
                    Formatters.formatCents(quest.bonusAmountCents)
                )
                drawTableRow(values, cols, rightAlign, isZebra = index % 2 == 1, highlightColIndex = 4)
            }
            val questSum = report.quests.sumOf { it.bonusAmountCents }
            ensureSpace(22f)
            drawTableTotalRow(
                listOf("Quest Totals", "", "", "", Formatters.formatCents(questSum)),
                cols,
                rightAlign
            )
            cursorY += 16f
        }

        private fun drawOrdersTable() {
            ensureSpace(56f)
            canvas.drawText("Delivery Orders & Tips (${report.orders.size})", MARGIN_X, cursorY, sectionPaint)
            cursorY += 8f

            val cols = floatArrayOf(108f, 75f, 158f, 63f, 60f, 67f) // sum = 531f
            val headers = listOf("Date & Time", "Platform", "Restaurant / Store", "Base Pay", "Tip", "Total")
            val rightAlign = booleanArrayOf(false, false, false, true, true, true)

            drawTableHeader(headers, cols, rightAlign)

            if (report.orders.isEmpty()) {
                drawEmptyTableRow("No delivery orders recorded in selected filter window.")
                return
            }

            report.orders.forEachIndexed { index, order ->
                ensureSpace(20f) {
                    canvas.drawText("Delivery Orders (cont.)", MARGIN_X, cursorY, sectionPaint)
                    cursorY += 8f
                    drawTableHeader(headers, cols, rightAlign)
                }
                val values = listOf(
                    Formatters.formatDateTime(order.completedAtMillis),
                    order.platform,
                    order.merchantName,
                    Formatters.formatCents(order.basePayCents),
                    Formatters.formatCents(order.tipCents),
                    Formatters.formatCents(order.totalCents)
                )
                drawTableRow(values, cols, rightAlign, isZebra = index % 2 == 1, highlightColIndex = 5)
            }

            ensureSpace(22f)
            val baseSum = report.orders.sumOf { it.basePayCents }
            val tipSum = report.orders.sumOf { it.tipCents }
            drawTableTotalRow(
                listOf(
                    "Order Totals (${report.orders.size})",
                    "",
                    "",
                    Formatters.formatCents(baseSum),
                    Formatters.formatCents(tipSum),
                    Formatters.formatCents(baseSum + tipSum)
                ),
                cols,
                rightAlign
            )
            cursorY += 16f
        }

        private fun drawVaultTable() {
            val vault = report.vaultSummary ?: return
            if (vault.transactions.isEmpty()) return
            ensureSpace(64f)
            canvas.drawText(
                "Savings Reserve Vault • Available ${Formatters.formatCents(vault.currentBalanceCents)}",
                MARGIN_X,
                cursorY,
                sectionPaint
            )
            cursorY += 8f

            val cols = floatArrayOf(115f, 90f, 226f, 100f) // sum = 531f
            val headers = listOf("Date & Time", "Action", "Note", "Amount")
            val rightAlign = booleanArrayOf(false, false, false, true)
            drawTableHeader(headers, cols, rightAlign)

            vault.transactions.take(40).forEachIndexed { index, tx ->
                ensureSpace(20f) {
                    canvas.drawText("Savings Reserve Vault (cont.)", MARGIN_X, cursorY, sectionPaint)
                    cursorY += 8f
                    drawTableHeader(headers, cols, rightAlign)
                }
                val isDep = tx.isDepositEntry()
                val baseNote = tx.note.ifBlank { if (isDep) "Daily reserve" else "Disbursement" }
                val noteWithExp = if (tx.hasExpenseBreakdown()) {
                    "$baseNote (Exp ${Formatters.formatCents(tx.expenseAmountCents)})"
                } else {
                    baseNote
                }
                val values = listOf(
                    Formatters.formatDateTime(tx.occurredAtMillis),
                    if (isDep) "Stored" else "Disbursed",
                    noteWithExp,
                    "${if (isDep) "+" else "-"}${Formatters.formatCents(tx.amountCents)}"
                )
                drawTableRow(values, cols, rightAlign, isZebra = index % 2 == 1, highlightColIndex = 3)
            }

            ensureSpace(22f)
            val footerRightLabel = if (vault.pendingLentCents > 0L) {
                "Net (-${Formatters.formatCents(vault.pendingLentCents)} lent)"
            } else {
                "Available Cash"
            }
            drawTableTotalRow(
                listOf(
                    "Stored ${Formatters.formatCents(vault.totalStoredCents)}",
                    "Out ${Formatters.formatCents(vault.totalDisbursedCents)}",
                    footerRightLabel,
                    Formatters.formatCents(vault.currentBalanceCents)
                ),
                cols,
                rightAlign
            )
        }

        private fun drawTableHeader(headers: List<String>, cols: FloatArray, rightAlign: BooleanArray) {
            val rowH = 21f
            canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + rowH, tableHeaderPaint)
            var x = MARGIN_X
            headers.forEachIndexed { idx, title ->
                val w = cols[idx]
                drawAlignedCell(title, x, cursorY + 13.5f, w, rightAlign[idx], thPaint)
                x += w
            }
            cursorY += rowH
        }

        private fun drawTableRow(
            values: List<String>,
            cols: FloatArray,
            rightAlign: BooleanArray,
            isZebra: Boolean,
            highlightColIndex: Int
        ) {
            val rowH = 19f
            if (isZebra) {
                canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + rowH, zebraRowPaint)
            }
            var x = MARGIN_X
            values.forEachIndexed { idx, value ->
                val w = cols[idx]
                val paint = if (idx == highlightColIndex) emeraldPaint else cellPaint
                drawAlignedCell(value, x, cursorY + 12.5f, w, rightAlign[idx], paint)
                x += w
            }
            canvas.drawLine(MARGIN_X, cursorY + rowH, MARGIN_X + CONTENT_WIDTH, cursorY + rowH, gridLinePaint)
            cursorY += rowH
        }

        private fun drawTableTotalRow(values: List<String>, cols: FloatArray, rightAlign: BooleanArray) {
            val rowH = 21f
            canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + rowH, totalRowPaint)
            var x = MARGIN_X
            values.forEachIndexed { idx, value ->
                val w = cols[idx]
                drawAlignedCell(value, x, cursorY + 13.5f, w, rightAlign[idx], cellBoldPaint)
                x += w
            }
            canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + rowH, cardBorderPaint)
            cursorY += rowH
        }

        private fun drawEmptyTableRow(message: String) {
            val rowH = 24f
            canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + rowH, cardFillPaint)
            canvas.drawRect(MARGIN_X, cursorY, MARGIN_X + CONTENT_WIDTH, cursorY + rowH, gridLinePaint)
            canvas.drawText(message, MARGIN_X + 8f, cursorY + 15f, kpiSubPaint)
            cursorY += rowH
        }

        private fun drawAlignedCell(
            text: String,
            colLeft: Float,
            baselineY: Float,
            colWidth: Float,
            isRightAligned: Boolean,
            paint: TextPaint
        ) {
            val pad = 5f
            val avail = (colWidth - pad * 2f).coerceAtLeast(8f)
            val clipped = TextUtils.ellipsize(text, paint, avail, TextUtils.TruncateAt.END).toString()
            if (isRightAligned) {
                val tw = paint.measureText(clipped)
                canvas.drawText(clipped, colLeft + colWidth - pad - tw, baselineY, paint)
            } else {
                canvas.drawText(clipped, colLeft + pad, baselineY, paint)
            }
        }

        private fun drawEllipsized(
            text: String,
            x: Float,
            baselineY: Float,
            maxWidth: Float,
            paint: TextPaint
        ) {
            val clipped = TextUtils.ellipsize(text, paint, maxWidth.coerceAtLeast(8f), TextUtils.TruncateAt.END).toString()
            canvas.drawText(clipped, x, baselineY, paint)
        }
    }
}
