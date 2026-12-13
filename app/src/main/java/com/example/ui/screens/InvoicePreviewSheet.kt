package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BusinessProfile
import com.example.data.Invoice
import com.example.data.InvoiceLineItem
import com.example.data.InvoiceTemplate
import com.example.pdf.PdfGenerator
import com.example.pdf.ShareAndPrintHelper
import com.example.ui.components.GradientBannerCard
import com.example.ui.components.ShopCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.Formatters
import com.example.util.QrCodeGenerator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoicePreviewSheet(
    invoice: Invoice,
    businessProfile: BusinessProfile?,
    loadItems: suspend (String) -> List<InvoiceLineItem>,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val profile = businessProfile ?: BusinessProfile()
    var items by remember(invoice.id) { mutableStateOf<List<InvoiceLineItem>>(emptyList()) }
    var isLoading by remember(invoice.id) { mutableStateOf(true) }
    var selectedTemplate by remember { mutableStateOf(InvoiceTemplate.MODERN) }
    var savedPdfPath by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(invoice.id) {
        isLoading = true
        items = loadItems(invoice.id)
        isLoading = false
    }

    val shareLink = remember(invoice) { ShareAndPrintHelper.buildPublicInvoiceLink(invoice) }
    val qrBitmap = remember(invoice.id, profile.upiId) {
        val payload = if (profile.upiId.isNotBlank()) {
            "upi://pay?pa=${profile.upiId}&pn=${profile.companyName}&am=${invoice.balanceDue}&cu=INR"
        } else shareLink
        QrCodeGenerator.generateMatrixBitmap(payload, 160)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${invoice.invoiceNumber} • Preview", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Template Selector (5 templates)
            Text("Choose PDF Invoice Template", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(InvoiceTemplate.entries) { tpl ->
                    FilterChip(
                        selected = selectedTemplate == tpl,
                        onClick = { selectedTemplate = tpl },
                        label = { Text(tpl.title) }
                    )
                }
            }
            Text(
                selectedTemplate.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // PDF & Print Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val file = PdfGenerator.generateInvoicePdf(context, profile, invoice, items, selectedTemplate)
                        savedPdfPath = file.absolutePath
                        Toast.makeText(context, "Saved PDF: ${file.name}", Toast.LENGTH_SHORT).show()
                        ShareAndPrintHelper.shareFile(context, file, "application/pdf", "Invoice ${invoice.invoiceNumber}")
                    },
                    modifier = Modifier.weight(1f).testTag("download_pdf_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Download PDF")
                }
                OutlinedButton(
                    onClick = {
                        val file = PdfGenerator.generateInvoicePdf(context, profile, invoice, items, selectedTemplate)
                        savedPdfPath = file.absolutePath
                        ShareAndPrintHelper.printPdfFile(context, file, "Invoice-${invoice.invoiceNumber}")
                    },
                    modifier = Modifier.weight(1f).testTag("print_pdf_btn")
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Print")
                }
            }

            if (savedPdfPath != null) {
                Text(
                    "Saved locally for re-download in Saved PDFs",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Online Sharing Actions (Module 7)
            ShopCard {
                Text("Online Invoice Sharing", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(shareLink, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { ShareAndPrintHelper.copyInvoiceLink(context, invoice) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy Link")
                    }
                    Button(
                        onClick = {
                            val file = PdfGenerator.generateInvoicePdf(context, profile, invoice, items, selectedTemplate)
                            val msg = ShareAndPrintHelper.buildInvoiceShareMessage(profile, invoice)
                            ShareAndPrintHelper.shareViaWhatsApp(context, invoice.customerPhone, msg, file)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("WhatsApp")
                    }
                    OutlinedButton(
                        onClick = {
                            val file = PdfGenerator.generateInvoicePdf(context, profile, invoice, items, selectedTemplate)
                            val msg = ShareAndPrintHelper.buildInvoiceShareMessage(profile, invoice)
                            ShareAndPrintHelper.shareViaEmail(
                                context,
                                "",
                                "${invoice.docTypeEnum().label} ${invoice.invoiceNumber} - ${profile.companyName}",
                                msg,
                                file
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Email")
                    }
                }
            }

            // Live Visual Invoice Preview
            GradientBannerCard {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        if (profile.logoUri.isNotBlank()) {
                            AsyncImage(
                                model = profile.logoUri,
                                contentDescription = "Shop Logo",
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.app_brand_logo),
                                contentDescription = "Brand Logo",
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(profile.companyName, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("GSTIN: ${profile.gstNumber.ifBlank { "N/A" }}", style = MaterialTheme.typography.bodySmall, color = Color(0xFFFFEDD5))
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(invoice.docTypeEnum().label.uppercase(), style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("#${invoice.invoiceNumber}", style = MaterialTheme.typography.bodySmall, color = Color(0xFFFFEDD5))
                    }
                }
            }

            ShopCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("BILL TO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(invoice.customerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (invoice.customerPhone.isNotBlank()) Text("Ph: ${invoice.customerPhone}", style = MaterialTheme.typography.bodySmall)
                        if (invoice.customerGstin.isNotBlank()) Text("GSTIN: ${invoice.customerGstin}", style = MaterialTheme.typography.bodySmall)
                    }
                    StatusPill(invoice.statusEnum())
                }

                HorizontalDivider(Modifier.padding(vertical = 10.dp))

                if (isLoading) {
                    CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                } else {
                    items.forEachIndexed { idx, line ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("${idx + 1}. ${line.itemName}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "HSN ${line.hsnCode.ifBlank { "-" }} • ${Formatters.formatQty(line.quantity)} ${line.unit} × ${Formatters.formatInr(line.price)} (GST ${line.gstRate.toInt()}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                Formatters.formatInr(line.totalAmount),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                HorizontalDivider(Modifier.padding(vertical = 10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Subtotal")
                    Text(Formatters.formatInr(invoice.subtotal), fontFamily = JetBrainsMonoFamily)
                }
                if (invoice.interState) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("IGST")
                        Text(Formatters.formatInr(invoice.igstTotal), fontFamily = JetBrainsMonoFamily)
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("CGST + SGST")
                        Text(Formatters.formatInr(invoice.cgstTotal + invoice.sgstTotal), fontFamily = JetBrainsMonoFamily)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Grand Total", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(
                        Formatters.formatInr(invoice.grandTotal),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = CrimsonPrimary
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "UPI / Verification QR Code",
                        modifier = Modifier.size(72.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Bank & UPI Payment", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text("Bank: ${profile.bankName.ifBlank { "-" }} (${profile.ifscCode.ifBlank { "-" }})", style = MaterialTheme.typography.bodySmall)
                        Text("UPI: ${profile.upiId.ifBlank { "Scan QR to verify" }}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
