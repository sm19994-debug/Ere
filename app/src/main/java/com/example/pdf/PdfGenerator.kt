package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.R
import com.example.data.BusinessProfile
import com.example.data.Invoice
import com.example.data.InvoiceLineItem
import com.example.data.InvoiceTemplate
import com.example.util.Formatters
import com.example.util.QrCodeGenerator
import java.io.File
import java.io.FileOutputStream

object PdfGenerator {

    fun listSavedInvoicePdfs(context: Context): List<File> {
        val dir = File(context.filesDir, "pdfs")
        if (!dir.exists()) return emptyList()
        return dir.listFiles { f -> f.extension.equals("pdf", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun generateInvoicePdf(
        context: Context,
        profile: BusinessProfile,
        invoice: Invoice,
        items: List<InvoiceLineItem>,
        template: InvoiceTemplate
    ): File {
        val dir = File(context.filesDir, "pdfs").apply { mkdirs() }
        val safeNumber = invoice.invoiceNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "${safeNumber}_${template.name.lowercase()}.pdf")

        val pdf = PdfDocument()
        if (template == InvoiceTemplate.THERMAL_RECEIPT) {
            drawThermalReceiptPage(context, pdf, profile, invoice, items)
        } else {
            drawA4InvoicePage(context, pdf, profile, invoice, items, template)
        }

        FileOutputStream(file).use { out ->
            pdf.writeTo(out)
        }
        pdf.close()
        return file
    }

    private fun drawA4InvoicePage(
        context: Context,
        pdf: PdfDocument,
        profile: BusinessProfile,
        invoice: Invoice,
        items: List<InvoiceLineItem>,
        template: InvoiceTemplate
    ) {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 32f
        val contentWidth = pageWidth - margin * 2

        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1C1917")
            textSize = 9.5f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1C1917")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#57534E")
            textSize = 8.5f
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D6CFCB")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        val accentRed = Color.parseColor("#C62828")
        val accentOrange = Color.parseColor("#EA580C")

        var y = margin

        // Header block based on template
        when (template) {
            InvoiceTemplate.MODERN -> {
                val headerRect = RectF(margin, y, pageWidth - margin, y + 84f)
                val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        headerRect.left, headerRect.top, headerRect.right, headerRect.bottom,
                        accentRed, accentOrange, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRoundRect(headerRect, 10f, 10f, headerPaint)
                val logoBitmap = loadLogoBitmap(context, profile.logoUri, 54, 54)
                if (logoBitmap != null) {
                    canvas.drawBitmap(logoBitmap, margin + 12f, y + 15f, null)
                }
                val textX = if (logoBitmap != null) margin + 78f else margin + 16f
                canvas.drawText(profile.companyName, textX, y + 28f, titlePaint)
                val subWhite = Paint(mutedPaint).apply { color = Color.parseColor("#FFEDD5"); textSize = 8.5f }
                canvas.drawText(
                    "GSTIN: ${profile.gstNumber.ifBlank { "N/A" }}  |  PAN: ${profile.panNumber.ifBlank { "N/A" }}",
                    textX, y + 45f, subWhite
                )
                canvas.drawText(
                    "${profile.address.take(55)} • ${profile.mobile}",
                    textX, y + 60f, subWhite
                )
                val badgePaint = Paint(titlePaint).apply { textSize = 13f; textAlign = Paint.Align.RIGHT }
                canvas.drawText(invoice.docTypeEnum().label.uppercase(), pageWidth - margin - 14f, y + 32f, badgePaint)
                val numWhite = Paint(subWhite).apply { textAlign = Paint.Align.RIGHT }
                canvas.drawText("#${invoice.invoiceNumber}", pageWidth - margin - 14f, y + 48f, numWhite)
                canvas.drawText(Formatters.formatDate(invoice.invoiceDateEpochMs), pageWidth - margin - 14f, y + 64f, numWhite)
                y += 96f
            }

            InvoiceTemplate.CLASSIC, InvoiceTemplate.GST_PROFESSIONAL, InvoiceTemplate.RETAIL_INVOICE -> {
                val topBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (template == InvoiceTemplate.RETAIL_INVOICE) Color.parseColor("#FFF4ED") else Color.parseColor("#FAFAFA")
                }
                val box = RectF(margin, y, pageWidth - margin, y + 84f)
                canvas.drawRect(box, topBg)
                canvas.drawRect(box, borderPaint)

                if (template == InvoiceTemplate.RETAIL_INVOICE) {
                    val stripe = Paint().apply { color = accentOrange }
                    canvas.drawRect(margin, y, pageWidth - margin, y + 5f, stripe)
                }

                val logoBitmap = loadLogoBitmap(context, profile.logoUri, 50, 50)
                if (logoBitmap != null) {
                    canvas.drawBitmap(logoBitmap, margin + 10f, y + 16f, null)
                }
                val textX = if (logoBitmap != null) margin + 70f else margin + 12f
                val companyPaint = Paint(boldPaint).apply {
                    textSize = 15f
                    color = if (template == InvoiceTemplate.CLASSIC) Color.BLACK else accentRed
                }
                canvas.drawText(profile.companyName, textX, y + 26f, companyPaint)
                canvas.drawText(
                    "GSTIN: ${profile.gstNumber.ifBlank { "Unregistered" }}   PAN: ${profile.panNumber.ifBlank { "-" }}",
                    textX, y + 42f, bodyPaint
                )
                canvas.drawText(profile.address.take(65), textX, y + 56f, mutedPaint)
                canvas.drawText("Ph: ${profile.mobile}  |  ${profile.email}", textX, y + 70f, mutedPaint)

                val rightBold = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT; textSize = 12f; color = accentRed }
                val rightMuted = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
                canvas.drawText(
                    if (template == InvoiceTemplate.GST_PROFESSIONAL) "TAX INVOICE" else invoice.docTypeEnum().label.uppercase(),
                    pageWidth - margin - 12f, y + 26f, rightBold
                )
                canvas.drawText("No: ${invoice.invoiceNumber}", pageWidth - margin - 12f, y + 42f, rightMuted)
                canvas.drawText("Date: ${Formatters.formatDate(invoice.invoiceDateEpochMs)}", pageWidth - margin - 12f, y + 56f, rightMuted)
                canvas.drawText("Due: ${Formatters.formatDate(invoice.dueDateEpochMs)}", pageWidth - margin - 12f, y + 70f, rightMuted)
                y += 94f
            }

            InvoiceTemplate.THERMAL_RECEIPT -> Unit
        }

        // Bill To + Status Strip
        val partyRect = RectF(margin, y, pageWidth - margin, y + 66f)
        canvas.drawRect(partyRect, borderPaint)
        canvas.drawText("BILL TO:", margin + 10f, y + 16f, boldPaint)
        canvas.drawText(invoice.customerName, margin + 10f, y + 31f, boldPaint)
        canvas.drawText(
            "Phone: ${invoice.customerPhone.ifBlank { "-" }}   GSTIN: ${invoice.customerGstin.ifBlank { "Consumer" }}",
            margin + 10f, y + 45f, mutedPaint
        )
        canvas.drawText(
            "${invoice.customerAddress.take(58)} (${invoice.customerState.ifBlank { profile.state }})",
            margin + 10f, y + 58f, mutedPaint
        )
        val statusRight = Paint(boldPaint).apply {
            textAlign = Paint.Align.RIGHT
            color = when (invoice.statusEnum()) {
                com.example.data.PaymentStatus.PAID -> Color.parseColor("#15803D")
                com.example.data.PaymentStatus.PARTIAL -> Color.parseColor("#B45309")
                com.example.data.PaymentStatus.UNPAID -> Color.parseColor("#BE123C")
            }
        }
        canvas.drawText("STATUS: ${invoice.statusEnum().label.uppercase()}", pageWidth - margin - 10f, y + 18f, statusRight)
        canvas.drawText(
            if (invoice.interState) "Supply: Inter-State (IGST)" else "Supply: Intra-State (CGST+SGST)",
            pageWidth - margin - 10f, y + 36f, Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
        )
        y += 78f

        // Table Header
        val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (template == InvoiceTemplate.CLASSIC) Color.parseColor("#EFECE9") else Color.parseColor("#FCE7E4")
        }
        canvas.drawRect(margin, y, pageWidth - margin, y + 22f, tableHeaderPaint)
        canvas.drawRect(margin, y, pageWidth - margin, y + 22f, borderPaint)

        val colX = floatArrayOf(
            margin + 6f,        // #
            margin + 24f,       // Item
            margin + 205f,      // HSN
            margin + 255f,      // Qty
            margin + 305f,      // Rate
            margin + 365f,      // Disc
            margin + 410f,      // GST%
            pageWidth - margin - 6f // Total (right aligned)
        )
        val headerTextPaint = Paint(boldPaint).apply { textSize = 8.5f }
        canvas.drawText("#", colX[0], y + 15f, headerTextPaint)
        canvas.drawText("ITEM DESCRIPTION", colX[1], y + 15f, headerTextPaint)
        canvas.drawText("HSN", colX[2], y + 15f, headerTextPaint)
        canvas.drawText("QTY", colX[3], y + 15f, headerTextPaint)
        canvas.drawText("RATE", colX[4], y + 15f, headerTextPaint)
        canvas.drawText("DISC", colX[5], y + 15f, headerTextPaint)
        canvas.drawText("GST", colX[6], y + 15f, headerTextPaint)
        canvas.drawText("AMOUNT", colX[7], y + 15f, Paint(headerTextPaint).apply { textAlign = Paint.Align.RIGHT })
        y += 22f

        val rowRightPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT; textSize = 8.5f }
        val rowTextPaint = Paint(bodyPaint).apply { textSize = 8.5f }

        items.take(18).forEachIndexed { index, item ->
            val rowHeight = 21f
            if (index % 2 == 1) {
                val zebra = Paint().apply { color = Color.parseColor("#FCFAF9") }
                canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, zebra)
            }
            canvas.drawLine(margin, y + rowHeight, pageWidth - margin, y + rowHeight, borderPaint)
            canvas.drawText("${index + 1}", colX[0], y + 14f, rowTextPaint)
            canvas.drawText(item.itemName.take(28), colX[1], y + 14f, rowTextPaint)
            canvas.drawText(item.hsnCode.ifBlank { "-" }, colX[2], y + 14f, rowTextPaint)
            canvas.drawText("${Formatters.formatQty(item.quantity)} ${item.unit}", colX[3], y + 14f, rowTextPaint)
            canvas.drawText(Formatters.round2(item.price).toString(), colX[4], y + 14f, rowTextPaint)
            canvas.drawText("${item.discountPercent.toInt()}%", colX[5], y + 14f, rowTextPaint)
            canvas.drawText("${item.gstRate.toInt()}%", colX[6], y + 14f, rowTextPaint)
            canvas.drawText(Formatters.formatInr(item.totalAmount), colX[7], y + 14f, rowRightPaint)
            y += rowHeight
        }

        // Totals + QR & Bank Footer
        y += 14f
        val leftColWidth = contentWidth * 0.52f
        val totalsX = margin + leftColWidth + 14f
        val totalsRight = pageWidth - margin - 8f

        val upiPayload = if (profile.upiId.isNotBlank()) {
            "upi://pay?pa=${profile.upiId}&pn=${Uri.encode(profile.companyName)}&am=${invoice.balanceDue.coerceAtLeast(0.0)}&cu=INR&tn=${Uri.encode(invoice.invoiceNumber)}"
        } else {
            "BMS|${profile.companyName}|${invoice.invoiceNumber}|${invoice.grandTotal}|${invoice.publicShareToken}"
        }
        val qrBitmap = loadBitmapFromUri(context, profile.upiQrUri, 84, 84)
            ?: QrCodeGenerator.generateMatrixBitmap(upiPayload, 84)

        canvas.drawBitmap(qrBitmap, margin, y, null)
        canvas.drawText("Bank & UPI Details", margin + 94f, y + 12f, boldPaint)
        canvas.drawText("Bank: ${profile.bankName.ifBlank { "-" }}", margin + 94f, y + 26f, mutedPaint)
        canvas.drawText("A/C: ${profile.accountNumber.ifBlank { "-" }}", margin + 94f, y + 39f, mutedPaint)
        canvas.drawText("IFSC: ${profile.ifscCode.ifBlank { "-" }}", margin + 94f, y + 52f, mutedPaint)
        canvas.drawText("UPI: ${profile.upiId.ifBlank { "Scan QR" }}", margin + 94f, y + 65f, mutedPaint)

        // Summary box on right
        val summaryLines = buildList {
            add("Subtotal" to Formatters.formatInr(invoice.subtotal))
            add("Discount" to "-${Formatters.formatInr(invoice.totalDiscount)}")
            if (invoice.interState) {
                add("IGST" to Formatters.formatInr(invoice.igstTotal))
            } else {
                add("CGST" to Formatters.formatInr(invoice.cgstTotal))
                add("SGST" to Formatters.formatInr(invoice.sgstTotal))
            }
            add("Round Off" to Formatters.formatInr(invoice.roundOff))
        }
        var sy = y + 12f
        val rightValPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        summaryLines.forEach { (label, value) ->
            canvas.drawText(label, totalsX, sy, mutedPaint)
            canvas.drawText(value, totalsRight, sy, rightValPaint)
            sy += 15f
        }
        val totalBar = RectF(totalsX - 6f, sy, pageWidth - margin, sy + 24f)
        val totalBg = Paint().apply { color = accentRed }
        canvas.drawRoundRect(totalBar, 6f, 6f, totalBg)
        val whiteBold = Paint(boldPaint).apply { color = Color.WHITE; textSize = 10.5f }
        val whiteBoldRight = Paint(whiteBold).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("GRAND TOTAL", totalsX + 2f, sy + 16f, whiteBold)
        canvas.drawText(Formatters.formatInr(invoice.grandTotal), totalsRight - 2f, sy + 16f, whiteBoldRight)
        sy += 36f
        canvas.drawText("Paid: ${Formatters.formatInr(invoice.paidAmount)}", totalsX, sy, mutedPaint)
        canvas.drawText("Due: ${Formatters.formatInr(invoice.balanceDue)}", totalsRight, sy, Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT; color = accentRed })

        // Terms & Signature at bottom
        val bottomY = pageHeight - margin - 74f
        canvas.drawLine(margin, bottomY - 8f, pageWidth - margin, bottomY - 8f, borderPaint)
        canvas.drawText("Terms & Conditions:", margin, bottomY + 6f, boldPaint)
        profile.termsAndConditions.lines().take(3).forEachIndexed { idx, line ->
            canvas.drawText(line.take(65), margin, bottomY + 20f + idx * 13f, mutedPaint)
        }

        val sigX = pageWidth - margin - 130f
        loadBitmapFromUri(context, profile.signatureUri, 110, 38)?.let { sig ->
            canvas.drawBitmap(sig, sigX, bottomY + 6f, null)
        }
        canvas.drawLine(sigX, bottomY + 50f, pageWidth - margin, bottomY + 50f, borderPaint)
        canvas.drawText("Authorized Signatory", sigX + 12f, bottomY + 62f, boldPaint)

        pdf.finishPage(page)
    }

    private fun drawThermalReceiptPage(
        context: Context,
        pdf: PdfDocument,
        profile: BusinessProfile,
        invoice: Invoice,
        items: List<InvoiceLineItem>
    ) {
        val pageWidth = 226
        val pageHeight = (360 + items.size * 26).coerceAtLeast(420)
        val margin = 12f

        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val centerBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val mono = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 7.5f
            typeface = Typeface.MONOSPACE
        }
        val monoBold = Paint(mono).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val monoRight = Paint(mono).apply { textAlign = Paint.Align.RIGHT }
        val cx = pageWidth / 2f
        var y = 20f

        canvas.drawText(profile.companyName.take(22), cx, y, centerBold)
        y += 13f
        canvas.drawText("GSTIN: ${profile.gstNumber.ifBlank { "N/A" }}", cx, y, Paint(mono).apply { textAlign = Paint.Align.CENTER })
        y += 11f
        canvas.drawText("Ph: ${profile.mobile}", cx, y, Paint(mono).apply { textAlign = Paint.Align.CENTER })
        y += 12f
        canvas.drawText("----------------------------------", margin, y, mono)
        y += 12f
        canvas.drawText("${invoice.docTypeEnum().prefix}: ${invoice.invoiceNumber}", margin, y, monoBold)
        canvas.drawText(Formatters.formatShortDate(invoice.invoiceDateEpochMs), pageWidth - margin, y, monoRight)
        y += 11f
        canvas.drawText("To: ${invoice.customerName.take(26)}", margin, y, mono)
        y += 11f
        canvas.drawText("----------------------------------", margin, y, mono)
        y += 12f
        canvas.drawText("ITEM           QTYxRATE      TOTAL", margin, y, monoBold)
        y += 11f
        items.forEach { item ->
            canvas.drawText(item.itemName.take(28), margin, y, mono)
            y += 10f
            val qtyRate = "${Formatters.formatQty(item.quantity)} x ${item.price.toInt()} (${item.gstRate.toInt()}%)"
            canvas.drawText(qtyRate, margin + 4f, y, mono)
            canvas.drawText(Formatters.formatInr(item.totalAmount), pageWidth - margin, y, monoRight)
            y += 12f
        }
        canvas.drawText("----------------------------------", margin, y, mono)
        y += 12f
        canvas.drawText("Subtotal", margin, y, mono)
        canvas.drawText(Formatters.formatInr(invoice.subtotal), pageWidth - margin, y, monoRight)
        y += 11f
        canvas.drawText("GST Tax", margin, y, mono)
        canvas.drawText(Formatters.formatInr(invoice.cgstTotal + invoice.sgstTotal + invoice.igstTotal), pageWidth - margin, y, monoRight)
        y += 13f
        canvas.drawText("GRAND TOTAL", margin, y, monoBold)
        canvas.drawText(Formatters.formatInr(invoice.grandTotal), pageWidth - margin, y, Paint(monoBold).apply { textAlign = Paint.Align.RIGHT })
        y += 12f
        canvas.drawText("Paid: ${Formatters.formatInr(invoice.paidAmount)}  Due: ${Formatters.formatInr(invoice.balanceDue)}", margin, y, mono)
        y += 16f

        val qr = loadBitmapFromUri(context, profile.upiQrUri, 86, 86)
            ?: QrCodeGenerator.generateMatrixBitmap("upi://pay?pa=${profile.upiId}&am=${invoice.balanceDue}", 86)
        canvas.drawBitmap(qr, cx - 43f, y, null)
        y += 98f
        canvas.drawText("Thank you for shopping!", cx, y, Paint(monoBold).apply { textAlign = Paint.Align.CENTER })

        pdf.finishPage(page)
    }

    fun generateReportPdf(
        context: Context,
        title: String,
        subtitle: String,
        headers: List<String>,
        rows: List<List<String>>
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = title.lowercase().replace(Regex("[^a-z0-9]+"), "_")
        val file = File(dir, "${safeName}.pdf")

        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 30f

        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                margin, margin, pageWidth - margin, margin + 52f,
                Color.parseColor("#C62828"), Color.parseColor("#EA580C"), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(margin, margin, pageWidth - margin, margin + 52f), 8f, 8f, headerPaint)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFEDD5")
            textSize = 9f
        }
        canvas.drawText(title, margin + 14f, margin + 23f, titlePaint)
        canvas.drawText(subtitle, margin + 14f, margin + 40f, subPaint)

        var y = margin + 74f
        val colCount = headers.size.coerceAtLeast(1)
        val colW = (pageWidth - margin * 2) / colCount
        val hText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1C1917")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#292524")
            textSize = 8f
        }
        val linePaint = Paint().apply { color = Color.parseColor("#E7D4CD"); strokeWidth = 1f }

        canvas.drawRect(margin, y - 14f, pageWidth - margin, y + 6f, Paint().apply { color = Color.parseColor("#FCE7E4") })
        headers.forEachIndexed { idx, h ->
            canvas.drawText(h.take(18), margin + idx * colW + 4f, y, hText)
        }
        y += 18f

        rows.take(32).forEach { row ->
            row.forEachIndexed { idx, cell ->
                if (idx < colCount) {
                    canvas.drawText(cell.take(20), margin + idx * colW + 4f, y, bText)
                }
            }
            canvas.drawLine(margin, y + 5f, pageWidth - margin, y + 5f, linePaint)
            y += 18f
        }

        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    private fun loadLogoBitmap(context: Context, uriString: String, w: Int, h: Int): Bitmap? {
        return loadBitmapFromUri(context, uriString, w, h) ?: try {
            val raw = BitmapFactory.decodeResource(context.resources, R.drawable.app_brand_logo) ?: return null
            Bitmap.createScaledBitmap(raw, w, h, true)
        } catch (_: Exception) {
            null
        }
    }

    private fun loadBitmapFromUri(context: Context, uriString: String, w: Int, h: Int): Bitmap? {
        if (uriString.isBlank()) return null
        return try {
            val uri = Uri.parse(uriString)
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream) ?: return null
                Bitmap.createScaledBitmap(raw, w, h, true)
            }
        } catch (_: Exception) {
            null
        }
    }
}
