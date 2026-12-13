package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.pdf.PdfGenerator
import com.example.pdf.ShareAndPrintHelper
import com.example.ui.RolePermissions
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ShopCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.*
import com.example.util.Formatters

@Composable
fun BillingScreen(
    invoices: List<Invoice>,
    purchases: List<Purchase>,
    permissions: RolePermissions,
    onCreateSaleDoc: (SalesDocType) -> Unit,
    onCreatePurchaseDoc: (PurchaseDocType) -> Unit,
    onOpenInvoicePreview: (Invoice) -> Unit,
    onDeleteInvoice: (String) -> Unit,
    onDeletePurchase: (String) -> Unit
) {
    val context = LocalContext.current
    var modeTab by remember { mutableIntStateOf(0) } // 0=Sales Management, 1=Purchase Management
    var selectedSaleFilter by remember { mutableStateOf<SalesDocType?>(null) }
    var selectedPurchaseFilter by remember { mutableStateOf<PurchaseDocType?>(null) }
    var showSavedPdfsDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = modeTab) {
            Tab(
                selected = modeTab == 0,
                onClick = { modeTab = 0 },
                text = { Text("Sales & GST (${invoices.size})") }
            )
            Tab(
                selected = modeTab == 1,
                onClick = { modeTab = 1 },
                text = { Text("Purchases (${purchases.size})") }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = { showSavedPdfsDialog = true }) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Saved PDFs")
                }
                if (permissions.canCreate) {
                    Button(
                        onClick = {
                            if (modeTab == 0) {
                                onCreateSaleDoc(selectedSaleFilter ?: SalesDocType.SALE_INVOICE)
                            } else {
                                onCreatePurchaseDoc(selectedPurchaseFilter ?: PurchaseDocType.PURCHASE_BILL)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                        modifier = Modifier.testTag("billing_create_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (modeTab == 0) {
                                "+ ${selectedSaleFilter?.label ?: "GST Invoice"}"
                            } else {
                                "+ ${selectedPurchaseFilter?.label ?: "Purchase Bill"}"
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (modeTab == 0) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedSaleFilter == null,
                            onClick = { selectedSaleFilter = null },
                            label = { Text("All Sales") }
                        )
                    }
                    items(SalesDocType.entries) { type ->
                        FilterChip(
                            selected = selectedSaleFilter == type,
                            onClick = { selectedSaleFilter = type },
                            label = { Text(type.label) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))

                val list = invoices
                    .filter { selectedSaleFilter == null || it.docTypeEnum() == selectedSaleFilter }
                    .sortedByDescending { it.invoiceDateEpochMs }

                if (list.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Filled.ReceiptLong,
                        title = "No ${selectedSaleFilter?.label ?: "sales documents"} yet",
                        subtitle = "Create GST Invoices, Quotations, Estimates, Delivery Challans, or Credit Notes.",
                        actionLabel = if (permissions.canCreate) "Create Now" else null,
                        onAction = { onCreateSaleDoc(selectedSaleFilter ?: SalesDocType.SALE_INVOICE) }
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(list, key = { it.id }) { inv ->
                            ShopCard(onClick = { onOpenInvoicePreview(inv) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${inv.invoiceNumber} • ${inv.customerName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "${inv.docTypeEnum().label} • ${Formatters.formatDate(inv.invoiceDateEpochMs)} • ${inv.itemCount} items",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            if (inv.interState) "IGST: ${Formatters.formatInr(inv.igstTotal)}"
                                            else "CGST+SGST: ${Formatters.formatInr(inv.cgstTotal + inv.sgstTotal)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            Formatters.formatInr(inv.grandTotal),
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        StatusPill(inv.statusEnum())
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Balance Due: ${Formatters.formatInr(inv.balanceDue)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (inv.balanceDue > 0) RoseDanger else EmeraldSuccess,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row {
                                        TextButton(onClick = { onOpenInvoicePreview(inv) }) {
                                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("PDF & Share")
                                        }
                                        if (permissions.canDelete) {
                                            IconButton(onClick = { onDeleteInvoice(inv.id) }) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = RoseDanger)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedPurchaseFilter == null,
                            onClick = { selectedPurchaseFilter = null },
                            label = { Text("All Purchases") }
                        )
                    }
                    items(PurchaseDocType.entries) { type ->
                        FilterChip(
                            selected = selectedPurchaseFilter == type,
                            onClick = { selectedPurchaseFilter = type },
                            label = { Text(type.label) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))

                val list = purchases
                    .filter { selectedPurchaseFilter == null || it.docTypeEnum() == selectedPurchaseFilter }
                    .sortedByDescending { it.billDateEpochMs }

                if (list.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Filled.ShoppingBag,
                        title = "No ${selectedPurchaseFilter?.label ?: "purchase records"} yet",
                        subtitle = "Log Purchase Bills, Purchase Orders, and Purchase Returns with auto stock updates.",
                        actionLabel = if (permissions.canCreate) "Add Purchase" else null,
                        onAction = { onCreatePurchaseDoc(selectedPurchaseFilter ?: PurchaseDocType.PURCHASE_BILL) }
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(list, key = { it.id }) { pur ->
                            ShopCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${pur.billNumber} • ${pur.supplierName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "${pur.docTypeEnum().label} • ${Formatters.formatDate(pur.billDateEpochMs)} • ${pur.itemCount} items",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            Formatters.formatInr(pur.grandTotal),
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        StatusPill(pur.statusEnum())
                                    }
                                }
                                if (permissions.canDelete) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        IconButton(onClick = { onDeletePurchase(pur.id) }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Purchase", tint = RoseDanger)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSavedPdfsDialog) {
        val savedFiles = remember { PdfGenerator.listSavedInvoicePdfs(context) }
        AlertDialog(
            onDismissRequest = { showSavedPdfsDialog = false },
            title = { Text("Saved Invoice PDFs (${savedFiles.size})") },
            text = {
                if (savedFiles.isEmpty()) {
                    Text("No PDFs saved yet. Open any invoice and tap Save / Download PDF.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        savedFiles.take(10).forEach { file ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(file.name, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    ShareAndPrintHelper.shareFile(context, file, "application/pdf", file.name)
                                }) {
                                    Text("Re-download")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = { showSavedPdfsDialog = false }) { Text("Close") } }
        )
    }
}
