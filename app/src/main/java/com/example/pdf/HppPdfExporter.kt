package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.HppReportPayload
import com.example.domain.InteraFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object HppPdfExporter {
    private const val PAGE_WIDTH = 595 // A4 width in points (72 DPI)
    private const val PAGE_HEIGHT = 842 // A4 height in points
    private const val MARGIN_X = 42f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2)

    suspend fun generatePdfFile(
        context: Context,
        report: HppReportPayload,
        businessOwnerName: String = ""
    ): Result<File> = withContext(Dispatchers.IO) {
        val document = PdfDocument()
        try {
            val greenPrimary = Color.parseColor("#236636")
            val greenBg = Color.parseColor("#EAF4EC")
            val textPrimary = Color.parseColor("#141A16")
            val textSecondary = Color.parseColor("#5A655E")
            val dividerColor = Color.parseColor("#DDE3DF")
            val rowAltBg = Color.parseColor("#F8FAF9")

            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = greenPrimary
                textSize = 18f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textSecondary
                textSize = 10f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val sectionHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textPrimary
                textSize = 12f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textPrimary
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textPrimary
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val rightBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textPrimary
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val rightGreenBigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = greenPrimary
                textSize = 16f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            val dividerPaint = Paint().apply {
                color = dividerColor
                strokeWidth = 1f
            }
            val accentFillPaint = Paint().apply {
                color = greenPrimary
                style = Paint.Style.FILL
            }
            val greenCardPaint = Paint().apply {
                color = greenBg
                style = Paint.Style.FILL
            }
            val altRowPaint = Paint().apply {
                color = rowAltBg
                style = Paint.Style.FILL
            }

            var pageNumber = 1
            var page = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            var canvas = page.canvas

            // Top botanical accent bar
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 8f, accentFillPaint)

            var y = 46f
            canvas.drawText("INTERA HPP Calculator", MARGIN_X, y, brandPaint)
            val dateLabel = "Tanggal: ${InteraFormatters.formatDateTime(report.createdAtMillis)}"
            val rightSubPaint = Paint(subtitlePaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(dateLabel, PAGE_WIDTH - MARGIN_X, y - 2f, rightSubPaint)

            y += 16f
            canvas.drawText("Laporan Rincian Biaya Produksi (HPP)", MARGIN_X, y, subtitlePaint)
            if (businessOwnerName.isNotBlank()) {
                canvas.drawText("Disiapkan oleh: $businessOwnerName", PAGE_WIDTH - MARGIN_X, y, rightSubPaint)
            }

            y += 14f
            canvas.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, dividerPaint)

            // Product Summary Header Card
            y += 18f
            val headerCardHeight = if (report.subCategoryLabel.isNotBlank()) 78f else 64f
            canvas.drawRoundRect(
                MARGIN_X,
                y,
                PAGE_WIDTH - MARGIN_X,
                y + headerCardHeight,
                10f,
                10f,
                altRowPaint
            )

            var cardY = y + 22f
            canvas.drawText(report.title, MARGIN_X + 14f, cardY, sectionHeaderPaint)
            val categoryText = buildString {
                append(report.calculatorType.label)
                if (report.subCategoryLabel.isNotBlank()) {
                    append(" • ")
                    append(report.subCategoryLabel)
                }
            }
            cardY += 16f
            canvas.drawText(categoryText, MARGIN_X + 14f, cardY, subtitlePaint)
            if (report.summarySubtitle.isNotBlank()) {
                cardY += 15f
                canvas.drawText(
                    truncateText(report.summarySubtitle, 78),
                    MARGIN_X + 14f,
                    cardY,
                    subtitlePaint
                )
            }
            canvas.drawText(
                "Produksi: ${report.batchQuantity} unit",
                PAGE_WIDTH - MARGIN_X - 14f,
                y + 22f,
                rightBoldPaint
            )

            y += headerCardHeight + 24f

            // Breakdown Table Header
            canvas.drawText("Rincian Komponen Biaya per Unit", MARGIN_X, y, sectionHeaderPaint)
            y += 14f

            fun drawTableHeader(targetCanvas: android.graphics.Canvas, startY: Float): Float {
                targetCanvas.drawRect(
                    MARGIN_X,
                    startY,
                    PAGE_WIDTH - MARGIN_X,
                    startY + 24f,
                    greenCardPaint
                )
                val headerTextY = startY + 16f
                targetCanvas.drawText("Komponen / Bahan", MARGIN_X + 10f, headerTextY, bodyBoldPaint)
                targetCanvas.drawText("Pemakaian", MARGIN_X + 245f, headerTextY, bodyBoldPaint)
                targetCanvas.drawText(
                    "Biaya / Unit",
                    PAGE_WIDTH - MARGIN_X - 10f,
                    headerTextY,
                    rightBoldPaint
                )
                return startY + 24f
            }

            y = drawTableHeader(canvas, y)

            // Breakdown Rows with pagination
            report.breakdown.forEachIndexed { index, item ->
                val rowHeight = if (item.note.isNotBlank()) 36f else 26f
                if (y + rowHeight > PAGE_HEIGHT - 165f) {
                    document.finishPage(page)
                    pageNumber += 1
                    page = document.startPage(
                        PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                    )
                    canvas = page.canvas
                    canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 6f, accentFillPaint)
                    y = 42f
                    y = drawTableHeader(canvas, y)
                }

                if (index % 2 == 1) {
                    canvas.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + rowHeight, altRowPaint)
                }

                val textY = y + 17f
                canvas.drawText(truncateText(item.name, 34), MARGIN_X + 10f, textY, bodyPaint)
                canvas.drawText(truncateText(item.usageLabel, 24), MARGIN_X + 245f, textY, subtitlePaint)
                canvas.drawText(
                    InteraFormatters.formatRupiah(item.costPerUnit),
                    PAGE_WIDTH - MARGIN_X - 10f,
                    textY,
                    rightBoldPaint
                )

                if (item.note.isNotBlank()) {
                    canvas.drawText(
                        truncateText(item.note, 56),
                        MARGIN_X + 10f,
                        textY + 12f,
                        subtitlePaint
                    )
                }

                y += rowHeight
                canvas.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, dividerPaint)
            }

            // Summary Box
            if (y + 130f > PAGE_HEIGHT - 48f) {
                document.finishPage(page)
                pageNumber += 1
                page = document.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                )
                canvas = page.canvas
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 6f, accentFillPaint)
                y = 48f
            } else {
                y += 22f
            }

            val summaryHeight = if (report.profitMarginPercent > 0.0) 114f else 78f
            canvas.drawRoundRect(
                MARGIN_X,
                y,
                PAGE_WIDTH - MARGIN_X,
                y + summaryHeight,
                10f,
                10f,
                greenCardPaint
            )

            var sumY = y + 26f
            canvas.drawText("Total HPP per Unit", MARGIN_X + 14f, sumY, sectionHeaderPaint)
            canvas.drawText(
                InteraFormatters.formatRupiah(report.unitCost),
                PAGE_WIDTH - MARGIN_X - 14f,
                sumY + 2f,
                rightGreenBigPaint
            )

            sumY += 24f
            canvas.drawText(
                "Total Biaya Produksi (${report.batchQuantity} unit)",
                MARGIN_X + 14f,
                sumY,
                bodyPaint
            )
            canvas.drawText(
                InteraFormatters.formatRupiah(report.totalBatchCost),
                PAGE_WIDTH - MARGIN_X - 14f,
                sumY,
                rightBoldPaint
            )

            if (report.profitMarginPercent > 0.0) {
                sumY += 14f
                canvas.drawLine(MARGIN_X + 14f, sumY, PAGE_WIDTH - MARGIN_X - 14f, sumY, dividerPaint)
                sumY += 20f
                val marginStr = InteraFormatters.formatNumber(report.profitMarginPercent)
                canvas.drawText(
                    "Estimasi Harga Jual (Margin $marginStr%)",
                    MARGIN_X + 14f,
                    sumY,
                    bodyBoldPaint
                )
                canvas.drawText(
                    InteraFormatters.formatRupiah(report.suggestedSellingPrice),
                    PAGE_WIDTH - MARGIN_X - 14f,
                    sumY,
                    rightBoldPaint
                )
                sumY += 16f
                val profitPerUnit = (report.suggestedSellingPrice - report.unitCost).coerceAtLeast(0.0)
                canvas.drawText(
                    "Estimasi Laba per Unit",
                    MARGIN_X + 14f,
                    sumY,
                    subtitlePaint
                )
                canvas.drawText(
                    InteraFormatters.formatRupiah(profitPerUnit),
                    PAGE_WIDTH - MARGIN_X - 14f,
                    sumY,
                    rightSubPaint
                )
            }

            // Footer
            val footerY = PAGE_HEIGHT - 32f
            canvas.drawLine(MARGIN_X, footerY - 12f, PAGE_WIDTH - MARGIN_X, footerY - 12f, dividerPaint)
            canvas.drawText(
                "Dibuat dengan INTERA HPP Calculator • Dokumen rincian biaya produksi",
                MARGIN_X,
                footerY,
                subtitlePaint
            )
            canvas.drawText(
                "Halaman $pageNumber",
                PAGE_WIDTH - MARGIN_X,
                footerY,
                rightSubPaint
            )

            document.finishPage(page)

            val reportsDir = File(context.cacheDir, "pdf_reports").apply { mkdirs() }
            val safeTitle = report.title
                .replace(Regex("[^a-zA-Z0-9\\-_ ]"), "")
                .trim()
                .replace(" ", "_")
                .take(28)
                .ifBlank { "Laporan" }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val outputFile = File(reportsDir, "INTERA_HPP_${safeTitle}_$stamp.pdf")

            FileOutputStream(outputFile).use { stream ->
                document.writeTo(stream)
            }
            Result.success(outputFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            document.close()
        }
    }

    fun sharePdf(context: Context, file: File, reportTitle: String): Result<Unit> {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Laporan HPP - $reportTitle")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Berikut terlampir laporan rincian biaya produksi (HPP) untuk $reportTitle dari INTERA HPP Calculator."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Bagikan Laporan HPP (PDF)").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun truncateText(text: String, maxChars: Int): String {
        return if (text.length <= maxChars) text else text.take(maxChars - 1) + "…"
    }
}
