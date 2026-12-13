package com.example.pdf

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.BusinessProfile
import com.example.data.Invoice
import com.example.util.Formatters
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object ShareAndPrintHelper {

    fun getUriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = getUriForFile(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun printPdfFile(context: Context, file: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    fun buildPublicInvoiceLink(invoice: Invoice): String {
        val token = invoice.publicShareToken.ifBlank { invoice.id }
        return "https://billingmyshop.app/invoice/${invoice.invoiceNumber}?token=$token"
    }

    fun copyInvoiceLink(context: Context, invoice: Invoice) {
        val link = buildPublicInvoiceLink(invoice)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Invoice Link", link))
        Toast.makeText(context, "Invoice link copied", Toast.LENGTH_SHORT).show()
    }

    fun shareViaWhatsApp(
        context: Context,
        phone: String,
        message: String,
        attachment: File? = null
    ) {
        val cleanDigits = phone.filter { it.isDigit() }
        if (attachment != null) {
            val uri = getUriForFile(context, attachment)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                setPackage("com.whatsapp")
            }
            try {
                context.startActivity(intent)
                return
            } catch (_: Exception) {
                // Fallback to general share chooser
                val fallback = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, message)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(fallback, "Share via WhatsApp / Apps"))
                return
            }
        }

        val url = if (cleanDigits.length >= 10) {
            val intl = if (cleanDigits.length == 10) "91$cleanDigits" else cleanDigits
            "https://wa.me/$intl?text=${Uri.encode(message)}"
        } else {
            "https://wa.me/?text=${Uri.encode(message)}"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Send Message"))
        }
    }

    fun shareViaEmail(
        context: Context,
        email: String,
        subject: String,
        body: String,
        attachment: File? = null
    ) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = if (attachment != null) "application/pdf" else "text/plain"
            if (email.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            if (attachment != null) {
                putExtra(Intent.EXTRA_STREAM, getUriForFile(context, attachment))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        context.startActivity(Intent.createChooser(intent, "Send Email"))
    }

    fun buildInvoiceShareMessage(profile: BusinessProfile, invoice: Invoice): String {
        val link = buildPublicInvoiceLink(invoice)
        return buildString {
            appendLine("*${profile.companyName}*")
            appendLine("${invoice.docTypeEnum().label}: *${invoice.invoiceNumber}*")
            appendLine("Date: ${Formatters.formatDate(invoice.invoiceDateEpochMs)}")
            appendLine("Customer: ${invoice.customerName}")
            appendLine("Grand Total: ${Formatters.formatInr(invoice.grandTotal)}")
            if (invoice.balanceDue > 0.0) {
                appendLine("Balance Due: *${Formatters.formatInr(invoice.balanceDue)}*")
            } else {
                appendLine("Status: PAID")
            }
            if (profile.upiId.isNotBlank() && invoice.balanceDue > 0.0) {
                appendLine("Pay via UPI: ${profile.upiId}")
            }
            appendLine("View Online: $link")
        }
    }

    fun exportCsvReport(
        context: Context,
        fileNamePrefix: String,
        headers: List<String>,
        rows: List<List<String>>
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "${fileNamePrefix}.csv")
        val sb = StringBuilder()
        sb.appendLine(headers.joinToString(",") { escapeCsv(it) })
        rows.forEach { row ->
            sb.appendLine(row.joinToString(",") { escapeCsv(it) })
        }
        file.writeText(sb.toString())
        return file
    }

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
