package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.pdf.ShareAndPrintHelper
import com.example.ui.RolePermissions
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ShopCard
import com.example.ui.theme.*
import com.example.util.Formatters

@Composable
fun PartiesScreen(
    customers: List<Customer>,
    suppliers: List<Supplier>,
    invoices: List<Invoice>,
    purchases: List<Purchase>,
    payments: List<PaymentRecord>,
    reminders: List<PaymentReminder>,
    businessProfile: BusinessProfile?,
    permissions: RolePermissions,
    onSaveCustomer: (Customer, (Boolean) -> Unit) -> Unit,
    onDeleteCustomer: (String) -> Unit,
    onSaveSupplier: (Supplier, (Boolean) -> Unit) -> Unit,
    onDeleteSupplier: (String) -> Unit,
    onRecordCustomerPayment: (Customer, Double, PaymentMode, String, Invoice?) -> Unit,
    onRecordSupplierPayment: (Supplier, Double, PaymentMode, String, Purchase?) -> Unit,
    onLogReminder: (PaymentReminder) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Customers, 1=Suppliers, 2=Reminders
    var searchQuery by remember { mutableStateOf("") }

    var showCustomerDialog by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var ledgerCustomer by remember { mutableStateOf<Customer?>(null) }

    var showSupplierDialog by remember { mutableStateOf(false) }
    var editingSupplier by remember { mutableStateOf<Supplier?>(null) }
    var ledgerSupplier by remember { mutableStateOf<Supplier?>(null) }

    var payTargetCustomer by remember { mutableStateOf<Customer?>(null) }
    var payTargetSupplier by remember { mutableStateOf<Supplier?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Customers (${customers.size})") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Suppliers (${suppliers.size})") }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Reminders") }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            if (selectedTab < 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(if (selectedTab == 0) "Search customer..." else "Search supplier...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("party_search_input")
                    )
                    if (permissions.canCreate) {
                        FloatingActionButton(
                            onClick = {
                                if (selectedTab == 0) {
                                    editingCustomer = null
                                    showCustomerDialog = true
                                } else {
                                    editingSupplier = null
                                    showSupplierDialog = true
                                }
                            },
                            modifier = Modifier.size(48.dp).testTag("add_party_fab"),
                            containerColor = CrimsonPrimary,
                            contentColor = androidx.compose.ui.graphics.Color.White
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add Party")
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            when (selectedTab) {
                0 -> {
                    val filtered = customers.filter {
                        it.name.contains(searchQuery, true) || it.phone.contains(searchQuery, true)
                    }
                    if (filtered.isEmpty()) {
                        EmptyStatePanel(
                            icon = Icons.Filled.People,
                            title = "No customers found",
                            subtitle = "Add customers to track credit limits, ledgers, and GST bills.",
                            actionLabel = if (permissions.canCreate) "Add Customer" else null,
                            onAction = { editingCustomer = null; showCustomerDialog = true }
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(filtered, key = { it.id }) { cust ->
                                ShopCard(onClick = { ledgerCustomer = cust }) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cust.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                "Ph: ${cust.phone.ifBlank { "-" }} • Limit: ${Formatters.formatInrCompact(cust.creditLimit)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (cust.gstNumber.isNotBlank()) {
                                                Text(
                                                    "GSTIN: ${cust.gstNumber}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = Formatters.formatInr(cust.outstandingAmount),
                                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                fontWeight = FontWeight.Bold,
                                                color = if (cust.outstandingAmount > 0) RoseDanger else EmeraldSuccess
                                            )
                                            Text(
                                                if (cust.outstandingAmount > 0) "To Receive" else "Settled",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { ledgerCustomer = cust },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                        ) { Text("Ledger") }
                                        if (cust.outstandingAmount > 0 && permissions.canCreate) {
                                            Button(
                                                onClick = { payTargetCustomer = cust },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                            ) { Text("Receive ₹") }
                                        }
                                        if (permissions.canEdit) {
                                            IconButton(onClick = { editingCustomer = cust; showCustomerDialog = true }) {
                                                Icon(Icons.Filled.Edit, contentDescription = "Edit Customer")
                                            }
                                        }
                                        if (permissions.canDelete) {
                                            IconButton(onClick = { onDeleteCustomer(cust.id) }) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Customer", tint = RoseDanger)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    val filtered = suppliers.filter {
                        it.name.contains(searchQuery, true) || it.phone.contains(searchQuery, true)
                    }
                    if (filtered.isEmpty()) {
                        EmptyStatePanel(
                            icon = Icons.Filled.LocalShipping,
                            title = "No suppliers found",
                            subtitle = "Add suppliers to manage purchase bills, payables, and supplier statements.",
                            actionLabel = if (permissions.canCreate) "Add Supplier" else null,
                            onAction = { editingSupplier = null; showSupplierDialog = true }
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(filtered, key = { it.id }) { sup ->
                                ShopCard(onClick = { ledgerSupplier = sup }) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sup.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                "Ph: ${sup.phone.ifBlank { "-" }} • ${sup.state}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = Formatters.formatInr(sup.outstandingDues),
                                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                fontWeight = FontWeight.Bold,
                                                color = if (sup.outstandingDues > 0) SaffronOrange else EmeraldSuccess
                                            )
                                            Text("Payable", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { ledgerSupplier = sup }) { Text("Ledger") }
                                        if (sup.outstandingDues > 0 && permissions.canCreate) {
                                            Button(onClick = { payTargetSupplier = sup }) { Text("Pay ₹") }
                                        }
                                        if (permissions.canEdit) {
                                            IconButton(onClick = { editingSupplier = sup; showSupplierDialog = true }) {
                                                Icon(Icons.Filled.Edit, contentDescription = "Edit Supplier")
                                            }
                                        }
                                        if (permissions.canDelete) {
                                            IconButton(onClick = { onDeleteSupplier(sup.id) }) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Supplier", tint = RoseDanger)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    val dueCustomers = customers.filter { it.outstandingAmount > 0.0 }
                    val shopName = businessProfile?.companyName ?: "My Shop"
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Text(
                                "Due Payment Reminders (${dueCustomers.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (dueCustomers.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Filled.NotificationsActive,
                                    title = "All payments settled",
                                    subtitle = "No customer outstanding dues right now."
                                )
                            }
                        } else {
                            items(dueCustomers, key = { "due_${it.id}" }) { cust ->
                                val msg = "Dear ${cust.name}, gentle reminder from $shopName: your pending balance is ${Formatters.formatInr(cust.outstandingAmount)}. UPI: ${businessProfile?.upiId ?: "Pay at shop"}."
                                ShopCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cust.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("Ph: ${cust.phone}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        Text(
                                            Formatters.formatInr(cust.outstandingAmount),
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            fontWeight = FontWeight.Bold,
                                            color = RoseDanger
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                onLogReminder(
                                                    PaymentReminder(
                                                        customerId = cust.id,
                                                        customerName = cust.name,
                                                        customerPhone = cust.phone,
                                                        amountDue = cust.outstandingAmount,
                                                        channel = ReminderChannel.WHATSAPP.name,
                                                        message = msg
                                                    )
                                                )
                                                ShareAndPrintHelper.shareViaWhatsApp(context, cust.phone, msg)
                                            }
                                        ) {
                                            Icon(Icons.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("WhatsApp")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onLogReminder(
                                                    PaymentReminder(
                                                        customerId = cust.id,
                                                        customerName = cust.name,
                                                        customerPhone = cust.phone,
                                                        amountDue = cust.outstandingAmount,
                                                        channel = ReminderChannel.EMAIL.name,
                                                        message = msg
                                                    )
                                                )
                                                ShareAndPrintHelper.shareViaEmail(
                                                    context,
                                                    cust.email,
                                                    "Payment Reminder - $shopName",
                                                    msg
                                                )
                                            }
                                        ) {
                                            Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Email")
                                        }
                                    }
                                }
                            }
                        }

                        if (reminders.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Reminder History (${reminders.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            items(reminders.sortedByDescending { it.sentAtEpochMs }, key = { it.id }) { rem ->
                                ShopCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${rem.customerName} (${rem.channelEnum().label})", fontWeight = FontWeight.SemiBold)
                                        Text(Formatters.formatDate(rem.sentAtEpochMs), style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text(rem.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomerDialog) {
        CustomerEditDialog(
            initial = editingCustomer,
            onDismiss = { showCustomerDialog = false },
            onSave = { cust ->
                onSaveCustomer(cust) { ok -> if (ok) showCustomerDialog = false }
            }
        )
    }

    if (showSupplierDialog) {
        SupplierEditDialog(
            initial = editingSupplier,
            onDismiss = { showSupplierDialog = false },
            onSave = { sup ->
                onSaveSupplier(sup) { ok -> if (ok) showSupplierDialog = false }
            }
        )
    }

    if (ledgerCustomer != null) {
        val cust = ledgerCustomer!!
        val custInvoices = invoices.filter { it.customerId == cust.id || it.customerName == cust.name }
        val custPayments = payments.filter { it.partyTypeEnum() == PartyType.CUSTOMER && it.partyId == cust.id }
        PartyLedgerDialog(
            title = "${cust.name} • Statement",
            subtitle = "Outstanding: ${Formatters.formatInr(cust.outstandingAmount)} | Credit Limit: ${Formatters.formatInr(cust.creditLimit)}",
            docs = custInvoices.map { "${it.invoiceNumber} (${it.docTypeEnum().label})" to "${Formatters.formatDate(it.invoiceDateEpochMs)} • ${Formatters.formatInr(it.grandTotal)}" },
            paymentRows = custPayments.map { "${it.modeEnum().label} ${it.referenceNumber}" to "${Formatters.formatDate(it.paymentDateEpochMs)} • ${Formatters.formatInr(it.amount)}" },
            onDismiss = { ledgerCustomer = null }
        )
    }

    if (ledgerSupplier != null) {
        val sup = ledgerSupplier!!
        val supPurchases = purchases.filter { it.supplierId == sup.id || it.supplierName == sup.name }
        val supPayments = payments.filter { it.partyTypeEnum() == PartyType.SUPPLIER && it.partyId == sup.id }
        PartyLedgerDialog(
            title = "${sup.name} • Ledger",
            subtitle = "Payable Dues: ${Formatters.formatInr(sup.outstandingDues)}",
            docs = supPurchases.map { "${it.billNumber} (${it.docTypeEnum().label})" to "${Formatters.formatDate(it.billDateEpochMs)} • ${Formatters.formatInr(it.grandTotal)}" },
            paymentRows = supPayments.map { "${it.modeEnum().label} ${it.referenceNumber}" to "${Formatters.formatDate(it.paymentDateEpochMs)} • ${Formatters.formatInr(it.amount)}" },
            onDismiss = { ledgerSupplier = null }
        )
    }

    if (payTargetCustomer != null) {
        val cust = payTargetCustomer!!
        RecordPaymentDialog(
            title = "Receive Payment from ${cust.name}",
            maxDue = cust.outstandingAmount,
            onDismiss = { payTargetCustomer = null },
            onConfirm = { amt, mode, notes ->
                onRecordCustomerPayment(cust, amt, mode, notes, null)
                payTargetCustomer = null
            }
        )
    }

    if (payTargetSupplier != null) {
        val sup = payTargetSupplier!!
        RecordPaymentDialog(
            title = "Pay Supplier ${sup.name}",
            maxDue = sup.outstandingDues,
            onDismiss = { payTargetSupplier = null },
            onConfirm = { amt, mode, notes ->
                onRecordSupplierPayment(sup, amt, mode, notes, null)
                payTargetSupplier = null
            }
        )
    }
}

@Composable
private fun CustomerEditDialog(
    initial: Customer?,
    onDismiss: () -> Unit,
    onSave: (Customer) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var gstin by remember { mutableStateOf(initial?.gstNumber ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var state by remember { mutableStateOf(initial?.state ?: "Maharashtra") }
    var creditLimit by remember { mutableStateOf(initial?.creditLimit?.toString() ?: "50000") }
    var opening by remember { mutableStateOf(initial?.openingBalance?.toString() ?: "0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Customer" else "Edit Customer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name *") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Mobile Number") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
                OutlinedTextField(value = gstin, onValueChange = { gstin = it.uppercase() }, label = { Text("GSTIN (Optional)") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = creditLimit,
                        onValueChange = { creditLimit = it },
                        label = { Text("Credit Limit ₹") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = opening,
                        onValueChange = { opening = it },
                        label = { Text("Opening Bal ₹") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ob = opening.toDoubleOrNull() ?: 0.0
                    onSave(
                        Customer(
                            id = initial?.id ?: "",
                            name = name,
                            phone = phone,
                            email = email,
                            gstNumber = gstin,
                            address = address,
                            state = state,
                            creditLimit = creditLimit.toDoubleOrNull() ?: 0.0,
                            openingBalance = ob,
                            outstandingAmount = initial?.outstandingAmount ?: ob
                        )
                    )
                },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SupplierEditDialog(
    initial: Supplier?,
    onDismiss: () -> Unit,
    onSave: (Supplier) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var gstin by remember { mutableStateOf(initial?.gstNumber ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var opening by remember { mutableStateOf(initial?.openingBalance?.toString() ?: "0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Supplier" else "Edit Supplier") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Supplier Name *") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Mobile Number") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
                OutlinedTextField(value = gstin, onValueChange = { gstin = it.uppercase() }, label = { Text("GSTIN") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true)
                OutlinedTextField(value = opening, onValueChange = { opening = it }, label = { Text("Opening Dues ₹") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val ob = opening.toDoubleOrNull() ?: 0.0
                    onSave(
                        Supplier(
                            id = initial?.id ?: "",
                            name = name,
                            phone = phone,
                            email = email,
                            gstNumber = gstin,
                            address = address,
                            openingBalance = ob,
                            outstandingDues = initial?.outstandingDues ?: ob
                        )
                    )
                },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PartyLedgerDialog(
    title: String,
    subtitle: String,
    docs: List<Pair<String, String>>,
    paymentRows: List<Pair<String, String>>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                HorizontalDivider()
                Text("Invoices / Bills (${docs.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                if (docs.isEmpty()) Text("No bills recorded", style = MaterialTheme.typography.bodySmall)
                docs.take(6).forEach { (k, v) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(k, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(v, style = MaterialTheme.typography.labelSmall)
                    }
                }
                HorizontalDivider()
                Text("Payment History (${paymentRows.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                if (paymentRows.isEmpty()) Text("No payments recorded", style = MaterialTheme.typography.bodySmall)
                paymentRows.take(6).forEach { (k, v) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(k, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(v, style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun RecordPaymentDialog(
    title: String,
    maxDue: Double,
    onDismiss: () -> Unit,
    onConfirm: (Double, PaymentMode, String) -> Unit
) {
    var amountText by remember { mutableStateOf(Formatters.round2(maxDue).toString()) }
    var selectedMode by remember { mutableStateOf(PaymentMode.UPI) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ₹") },
                    singleLine = true
                )
                Text("Payment Mode", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(PaymentMode.CASH, PaymentMode.UPI, PaymentMode.BANK).forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Reference / Notes") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            val amt = amountText.toDoubleOrNull() ?: 0.0
            Button(
                onClick = { onConfirm(amt, selectedMode, notes) },
                enabled = amt > 0.0
            ) { Text("Record Payment") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
