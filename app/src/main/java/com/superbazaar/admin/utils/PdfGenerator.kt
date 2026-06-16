package com.superbazaar.admin.utils

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.superbazaar.admin.viewmodel.AnalyticsState
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfGenerator {

    fun generateAndShare(context: Context, state: AnalyticsState, period: String) {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 size
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas
        val paint = Paint()
        val titlePaint = Paint()

        // Set Title
        titlePaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        titlePaint.textSize = 24f
        titlePaint.color = Color.BLACK
        canvas.drawText("Executive Financial Report", 50f, 50f, titlePaint)

        // Date & Period
        paint.textSize = 12f
        paint.color = Color.GRAY
        val dateStr = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()).format(Date())
        canvas.drawText("Generated on: $dateStr", 50f, 75f, paint)
        canvas.drawText("Report Period: $period", 50f, 95f, paint)

        // Summary Section Header
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 18f
        paint.color = Color.BLACK
        canvas.drawText("Financial Summary", 50f, 140f, paint)

        // Breakdown Logic
        paint.typeface = Typeface.DEFAULT
        paint.textSize = 14f
        canvas.drawText("Gross Platform Revenue: PKR ${String.format(Locale.US, "%.2f", state.grossRevenue)}", 50f, 170f, paint)
        canvas.drawText("Platform Commission (3%): PKR ${String.format(Locale.US, "%.2f", state.platformCommission)}", 50f, 195f, paint)
        canvas.drawText("KYC Registration Revenue: PKR ${String.format(Locale.US, "%.2f", state.kycRevenue)}", 50f, 220f, paint)
        
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("NET ADMIN PROFIT: PKR ${String.format(Locale.US, "%.2f", state.netAdminProfit)}", 50f, 255f, paint)

        // Top Stores Header
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 18f
        canvas.drawText("Vendor Performance Ranking", 50f, 305f, paint)

        // Top Stores List
        paint.typeface = Typeface.DEFAULT
        paint.textSize = 14f
        var yPos = 335f
        if (state.topStores.isEmpty()) {
            canvas.drawText("No transaction data available.", 50f, yPos, paint)
        } else {
            state.topStores.forEach { store ->
                canvas.drawText("${store.rank}. ${store.name} - Gross Revenue: ${store.formattedValue}", 50f, yPos, paint)
                yPos += 25f
            }
        }

        // Footer
        paint.color = Color.LTGRAY
        paint.textSize = 10f
        canvas.drawText("Confidential Executive Report - SuperBazaar Command Center", 50f, 800f, paint)

        pdfDocument.finishPage(page)

        val fileName = "SuperBazaar_Financial_${System.currentTimeMillis()}.pdf"
        val file = File(context.cacheDir, fileName)
        try {
            pdfDocument.writeTo(FileOutputStream(file))
            sharePdf(context, file)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Failed to generate PDF: ${e.message}", Toast.LENGTH_SHORT).show()
        } finally {
            pdfDocument.close()
        }
    }

    private fun sharePdf(context: Context, file: File) {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND)
        intent.type = "application/pdf"
        intent.putExtra(Intent.EXTRA_SUBJECT, "SuperBazaar Financial Report")
        intent.putExtra(Intent.EXTRA_STREAM, uri)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, "Share Executive Report"))
    }
}
