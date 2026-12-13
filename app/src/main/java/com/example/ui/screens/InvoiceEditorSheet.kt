package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.ShopCard
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RoseDanger
import com.example.util.DraftLineItem
import com.example.util.Formatters
import com.example.util.GstCalculator
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceEditorSheet(
    isPurchaseMode: Boolean,
    initialSaleType: SalesDocType,
    initialPurchaseType: PurchaseDocType,
    defaultNumber: String,
    businessProfile: BusinessProfile?,
    customers: List<Customer>,
    suppliers: List<Supplier>,
    products: List<Product>,
    onBack: () -> Unit,
    onSaveSale: (
        docType: SalesDocType,
        invoiceNumber: String,
        customer: Customer?,
        manualName: String,
        dateMs: Long,
        dueMs: Long,
        interState: Boolean,
        items: List<DraftLineItem>,
        paidAmount: Double,
        notes: String
    ) -> Unit,
    onSavePurchase: (
        docType: PurchaseDocType,
        billNumber: String,
        supplier: Supplier?,
        manualName: String,
        dateMs: Long,
        dueMs: Long,
        interState: Boolean,
        items: List<DraftLineItem>,
        paidAmount: Double,
        notes: String
    ) -> Unit
) {
    BackHandler { onBack() }

    var saleType by remember { mutableStateOf(initialSaleType) }
    var purchaseType by remember { mutableStateOf(initialPurchaseType) }
    var docNumber by remember { mutableStateOf(defaultNumber) }
    var selectedCustomer by remember { mutableStateOf<Customer?>(customers.firstOrNull()) }
    var selectedSupplier by remember { mutableStateOf<Supplier?>(suppliers.firstOrNull()) }
    var manualPartyName by remember { mutableStateOf("") }
    var isInterState by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }
    var paidAmountText by remember { mutableStateOf("0") }
    var markFullyPaid by remember { mutableStateOf(true) }

    val now = remember { System.currentTimeMillis() }
    val dueDefault = remember { now + 7L * 24 * 60 * 60 * 1000 }

    val items = remember {
        mutableStateListOf(
            DraftLineItem(
                localKey = UUID.randomUUID().toString(),
                itemName = products.firstOrNull()?.name ?: "",
                productId = products.firstOrNull()?.id ?: "",
                hsnCode = products.firstOrNull()?.hsnCode ?: "",
                unit = products.firstOrNull()?.unit ?: "PCS",
                price = if (isPurchaseMode) products.firstOrNull()?.purchasePrice ?: 100.0
                else products.firstOrNull()?.sellingPrice ?: 100.0,
                gstRate = products.firstOrNull()?.gstRate ?: 18.0
            )
        )
    }

    var showProductPickerForIndex by remember { mutableStateOf<Int?>(null) }

    val summary = remember(items.toList(), isInterState) {
        GstCalculator.calculate(items, isInterState)
    }

    val effectivePaid = if (markFullyPaid) summary.grandTotal else (paidAmountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, summary.grandTotal)
    val balanceDue = Formatters.round2((summary.grandTotal - effectivePaid).coerceAtLeast(0.0))

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (isPurchaseMode) "New ${purchaseType.label}" else "New ${saleType.label}",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Button(
                        onClick = {
                            val validItems = items.filter { it.itemName.isNotBlank() && it.quantity > 0 }
                            if (validItems.isEmpty()) return@Button
                            if (isPurchaseMode) {
                                onSavePurchase(
                                    purchaseType,
                                    docNumber,
                                    selectedSupplier,
                                    manualPartyName,
                                    now,
                                    dueDefault,
                                    isInterState,
                                    validItems,
                                    effectivePaid,
                                    notes
                                )
                            } else {
                                onSaveSale(
                                    saleType,
                                    docNumber,
                                    selectedCustomer,
                                    manualPartyName,
                                    now,
                                    dueDefault,
                                    isInterState,
                                    validItems,
                                    effectivePaid,
                                    notes
                                )
                            }
                        },
                        enabled = items.any { it.itemName.isNotBlank() && it.quantity > 0 },
                        modifier = Modifier.padding(end = 8.dp).testTag("save_invoice_btn")
                    ) {
                        Text("Save Bill")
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
            // Document Type Switcher
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isPurchaseMode) {
                    items(PurchaseDocType.entries) { type ->
                        FilterChip(
                            selected = purchaseType == type,
                            onClick = { purchaseType = type },
                            label = { Text(type.label) }
                        )
                    }
                } else {
                    items(SalesDocType.entries) { type ->
                        FilterChip(
                            selected = saleType == type,
                            onClick = { saleType = type },
                            label = { Text(type.label) }
                        )
                    }
                }
            }

            // Company & Document Header
            ShopCard {
                Text(
                    businessProfile?.companyName?.ifBlank { "My Shop Enterprise" } ?: "My Shop Enterprise",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = CrimsonPrimary
                )
                Text(
                    "GSTIN: ${businessProfile?.gstNumber?.ifBlank { "Not Configured" } ?: "Not Configured"} • Date: ${Formatters.formatDate(now)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = docNumber,
                    onValueChange = { docNumber = it },
                    label = { Text(if (isPurchaseMode) "Bill / PO Number" else "Invoice Number") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))

                // Party selection
                if (isPurchaseMode) {
                    if (suppliers.isNotEmpty()) {
                        Text("Select Supplier", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(suppliers) { sup ->
                                FilterChip(
                                    selected = selectedSupplier?.id == sup.id,
                                    onClick = { selectedSupplier = sup; manualPartyName = "" },
                                    label = { Text(sup.name) }
                                )
                            }
                        }
                    }
                    if (selectedSupplier == null) {
                        OutlinedTextField(
                            value = manualPartyName,
                            onValueChange = { manualPartyName = it },
                            label = { Text("Supplier Name *") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                } else {
                    if (customers.isNotEmpty()) {
                        Text("Bill To (Customer)", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedCustomer == null,
                                    onClick = { selectedCustomer = null },
                                    label = { Text("Walk-in / Custom") }
                                )
                            }
                            items(customers) { cust ->
                                FilterChip(
                                    selected = selectedCustomer?.id == cust.id,
                                    onClick = {
                                        selectedCustomer = cust
                                        manualPartyName = ""
                                        if (!businessProfile?.state.isNullOrBlank() && cust.state.isNotBlank()) {
                                            isInterState = !cust.state.equals(businessProfile?.state, ignoreCase = true)
                                        }
                                    },
                                    label = { Text(cust.name) }
                                )
                            }
                        }
                    }
                    if (selectedCustomer == null) {
                        OutlinedTextField(
                            value = manualPartyName,
                            onValueChange = { manualPartyName = it },
                            label = { Text("Customer Name *") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (isInterState) "Inter-State Supply (IGST)" else "Intra-State Supply (CGST + SGST)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Switch(checked = isInterState, onCheckedChange = { isInterState = it })
                }
            }

            // Dynamic Item Rows
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Line Items (${items.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                FilledTonalButton(
                    onClick = {
                        items.add(DraftLineItem(localKey = UUID.randomUUID().toString()))
                    },
                    modifier = Modifier.testTag("add_item_row_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Item")
                }
            }

            items.forEachIndexed { idx, row ->
                ShopCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Item #${idx + 1}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row {
                            if (products.isNotEmpty()) {
                                TextButton(onClick = { showProductPickerForIndex = idx }) {
                                    Icon(Icons.Filled.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pick Stock")
                                }
                            }
                            if (items.size > 1) {
                                IconButton(onClick = { items.removeAt(idx) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove Item", tint = RoseDanger)
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = row.itemName,
                        onValueChange = { items[idx] = row.copy(itemName = it) },
                        label = { Text("Item Name *") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = row.hsnCode,
                            onValueChange = { items[idx] = row.copy(hsnCode = it) },
                            label = { Text("HSN") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = row.unit,
                            onValueChange = { items[idx] = row.copy(unit = it.uppercase()) },
                            label = { Text("Unit") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = if (row.quantity == 0.0) "" else Formatters.formatQty(row.quantity),
                            onValueChange = { items[idx] = row.copy(quantity = it.toDoubleOrNull() ?: 1.0) },
                            label = { Text("Qty") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = if (row.price == 0.0) "" else row.price.toString(),
                            onValueChange = { items[idx] = row.copy(price = it.toDoubleOrNull() ?: 0.0) },
                            label = { Text("Price ₹") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = row.discountPercent.toInt().toString(),
                            onValueChange = { items[idx] = row.copy(discountPercent = it.toDoubleOrNull() ?: 0.0) },
                            label = { Text("Disc %") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = row.gstRate.toInt().toString(),
                            onValueChange = { items[idx] = row.copy(gstRate = it.toDoubleOrNull() ?: 0.0) },
                            label = { Text("GST %") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "Taxable: ${Formatters.formatInr(row.taxableAmount)}  |  GST: ${Formatters.formatInr(row.gstAmount)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Total: ${Formatters.formatInr(row.totalAmount)}",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.Bold,
                            color = CrimsonPrimary
                        )
                    }
                }
            }

            // Auto Calculation Summary
            ShopCard {
                Text("Tax & Payment Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                SummaryRow("Subtotal", Formatters.formatInr(summary.subtotal))
                SummaryRow("Discount", "-${Formatters.formatInr(summary.totalDiscount)}")
                if (isInterState) {
                    SummaryRow("IGST", Formatters.formatInr(summary.igstTotal))
                } else {
                    SummaryRow("CGST", Formatters.formatInr(summary.cgstTotal))
                    SummaryRow("SGST", Formatters.formatInr(summary.sgstTotal))
                }
                SummaryRow("Round Off", Formatters.formatInr(summary.roundOff))
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Grand Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        Formatters.formatInr(summary.grandTotal),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.Bold,
                        color = CrimsonPrimary
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Paid in Full", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Switch(checked = markFullyPaid, onCheckedChange = { markFullyPaid = it })
                }
                if (!markFullyPaid) {
                    OutlinedTextField(
                        value = paidAmountText,
                        onValueChange = { paidAmountText = it },
                        label = { Text("Paid Amount ₹") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                Spacer(Modifier.height(6.dp))
                SummaryRow("Balance Due", Formatters.formatInr(balanceDue))
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Terms") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        }
    }

    if (showProductPickerForIndex != null) {
        val targetIdx = showProductPickerForIndex!!
        AlertDialog(
            onDismissRequest = { showProductPickerForIndex = null },
            title = { Text("Pick Product from Inventory") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    products.take(12).forEach { prod ->
                        ShopCard(
                            onClick = {
                                val current = items[targetIdx]
                                items[targetIdx] = current.copy(
                                    productId = prod.id,
                                    itemName = prod.name,
                                    hsnCode = prod.hsnCode,
                                    unit = prod.unit,
                                    price = if (isPurchaseMode) prod.purchasePrice else prod.sellingPrice,
                                    gstRate = prod.gstRate
                                )
                                showProductPickerForIndex = null
                            }
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(prod.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    Formatters.formatInr(if (isPurchaseMode) prod.purchasePrice else prod.sellingPrice),
                                    fontFamily = JetBrainsMonoFamily
                                )
                            }
                            Text(
                                "Stock: ${Formatters.formatQty(prod.currentStock)} ${prod.unit} • GST ${prod.gstRate.toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showProductPickerForIndex = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily), fontWeight = FontWeight.Medium)
    }
}
