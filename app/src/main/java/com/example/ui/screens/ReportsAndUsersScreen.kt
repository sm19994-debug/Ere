package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.example.pdf.PdfGenerator
import com.example.pdf.ShareAndPrintHelper
import com.example.ui.DashboardMetrics
import com.example.ui.RolePermissions
import com.example.ui.components.ShopCard
import com.example.ui.theme.*
import com.example.util.Formatters

@Composable
fun MoreHubScreen(
    profile: BusinessProfile?,
    permissions: RolePermissions,
    metrics: DashboardMetrics,
    userEmail: String?,
    onOpenBusinessProfile: () -> Unit,
    onOpenAccounting: () -> Unit,
    onOpenGstReports: () -> Unit,
    onOpenBusinessReports: () -> Unit,
    onOpenUsers: () -> Unit,
    onSignOut: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ShopCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.app_brand_logo),
                        contentDescription = "Billing My Shop Logo",
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            profile?.companyName?.ifBlank { "My Shop Enterprise" } ?: "My Shop Enterprise",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = CrimsonPrimary
                        )
                        Text(
                            "Signed in: ${userEmail ?: "Google Account"} • Active Role: ${permissions.role.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item {
            MoreMenuTile(
                icon = Icons.Filled.Storefront,
                title = "Business Profile & GST Settings",
                subtitle = "Company details, GSTIN, PAN, Logo, Signature, Bank & UPI QR",
                onClick = onOpenBusinessProfile
            )
        }
        item {
            MoreMenuTile(
                icon = Icons.Filled.AccountBalanceWallet,
                title = "Expenses & Accounting Books",
                subtitle = "Daily/Monthly Expenses, Cashbook, Daybook, P&L, Balance Sheet, Journal",
                onClick = onOpenAccounting
            )
        }
        item {
            MoreMenuTile(
                icon = Icons.Filled.Receipt,
                title = "GST Reports (GSTR-1 / GSTR-3B)",
                subtitle = "GSTR-1, GSTR-3B, GST Summary, Sales & Purchase GST • PDF & Excel CSV",
                onClick = onOpenGstReports
            )
        }
        item {
            MoreMenuTile(
                icon = Icons.Filled.Assessment,
                title = "Business Reports & Analytics",
                subtitle = "Sales, Purchase, Inventory, Profit, Expense & Party Outstanding",
                onClick = onOpenBusinessReports
            )
        }
        item {
            MoreMenuTile(
                icon = Icons.Filled.AdminPanelSettings,
                title = "User Management & Roles",
                subtitle = "Admin, Manager, Staff roles & View/Create/Edit/Delete permissions",
                onClick = onOpenUsers
            )
        }
        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_btn"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseDanger)
            ) {
                Icon(Icons.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MoreMenuTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    ShopCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = title, tint = CrimsonPrimary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    isGstMode: Boolean,
    invoices: List<Invoice>,
    purchases: List<Purchase>,
    products: List<Product>,
    expenses: List<Expense>,
    customers: List<Customer>,
    suppliers: List<Supplier>,
    metrics: DashboardMetrics,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current

    val gstReportTypes = listOf("GSTR-1", "GSTR-3B", "GST Summary", "GST Sales", "GST Purchase")
    val bizReportTypes = listOf(
        "Sales Report", "Purchase Report", "Inventory Report",
        "Profit Report", "Expense Report", "Customer Outstanding", "Supplier Outstanding"
    )
    val tabs = if (isGstMode) gstReportTypes else bizReportTypes
    var selectedReport by remember(isGstMode) { mutableStateOf(tabs.first()) }

    val (headers, rows) = remember(selectedReport, invoices, purchases, products, expenses, customers, suppliers, metrics) {
        buildReportTable(selectedReport, invoices, purchases, products, expenses, customers, suppliers, metrics)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isGstMode) "GST Reports" else "Business Reports", fontWeight = FontWeight.Bold) },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tabs) { tab ->
                    FilterChip(
                        selected = selectedReport == tab,
                        onClick = { selectedReport = tab },
                        label = { Text(tab) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        val file = PdfGenerator.generateReportPdf(
                            context,
                            selectedReport,
                            "Billing My Shop • Generated ${Formatters.formatDate(System.currentTimeMillis())}",
                            headers,
                            rows
                        )
                        ShareAndPrintHelper.shareFile(context, file, "application/pdf", "$selectedReport PDF")
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export PDF")
                }
                OutlinedButton(
                    onClick = {
                        val csv = ShareAndPrintHelper.exportCsvReport(
                            context,
                            selectedReport.lowercase().replace(" ", "_"),
                            headers,
                            rows
                        )
                        ShareAndPrintHelper.shareFile(context, csv, "text/csv", "$selectedReport Excel CSV")
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.TableView, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export Excel (CSV)")
                }
            }

            ShopCard {
                Text(selectedReport, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = CrimsonPrimary)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth()) {
                    headers.forEach { h ->
                        Text(
                            h,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                if (rows.isEmpty()) {
                    Text("No records available for $selectedReport yet.", style = MaterialTheme.typography.bodySmall)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(rows) { r ->
                            Row(Modifier.fillMaxWidth()) {
                                r.forEach { cell ->
                                    Text(
                                        cell,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

private fun buildReportTable(
    report: String,
    invoices: List<Invoice>,
    purchases: List<Purchase>,
    products: List<Product>,
    expenses: List<Expense>,
    customers: List<Customer>,
    suppliers: List<Supplier>,
    metrics: DashboardMetrics
): Pair<List<String>, List<List<String>>> {
    val salesInv = invoices.filter { it.docTypeEnum() == SalesDocType.SALE_INVOICE }
    val purBills = purchases.filter { it.docTypeEnum() == PurchaseDocType.PURCHASE_BILL }

    return when (report) {
        "GSTR-1", "GST Sales" -> {
            listOf("Inv #", "Party / GSTIN", "Taxable", "GST", "Total") to salesInv.map {
                val gst = it.cgstTotal + it.sgstTotal + it.igstTotal
                listOf(
                    it.invoiceNumber,
                    "${it.customerName} (${it.customerGstin.ifBlank { "B2C" }})",
                    Formatters.round2(it.subtotal - it.totalDiscount).toString(),
                    Formatters.round2(gst).toString(),
                    Formatters.round2(it.grandTotal).toString()
                )
            }
        }
        "GSTR-3B", "GST Summary" -> {
            val outCgst = salesInv.sumOf { it.cgstTotal }
            val outSgst = salesInv.sumOf { it.sgstTotal }
            val outIgst = salesInv.sumOf { it.igstTotal }
            val inCgst = purBills.sumOf { it.cgstTotal }
            val inSgst = purBills.sumOf { it.sgstTotal }
            val inIgst = purBills.sumOf { it.igstTotal }
            listOf("Tax Head", "Output GST", "Input ITC", "Net Payable") to listOf(
                listOf("CGST", Formatters.round2(outCgst).toString(), Formatters.round2(inCgst).toString(), Formatters.round2((outCgst - inCgst).coerceAtLeast(0.0)).toString()),
                listOf("SGST", Formatters.round2(outSgst).toString(), Formatters.round2(inSgst).toString(), Formatters.round2((outSgst - inSgst).coerceAtLeast(0.0)).toString()),
                listOf("IGST", Formatters.round2(outIgst).toString(), Formatters.round2(inIgst).toString(), Formatters.round2((outIgst - inIgst).coerceAtLeast(0.0)).toString())
            )
        }
        "GST Purchase", "Purchase Report" -> {
            listOf("Bill #", "Supplier", "Taxable", "GST", "Total") to purBills.map {
                val gst = it.cgstTotal + it.sgstTotal + it.igstTotal
                listOf(it.billNumber, it.supplierName, Formatters.round2(it.subtotal).toString(), Formatters.round2(gst).toString(), Formatters.round2(it.grandTotal).toString())
            }
        }
        "Sales Report" -> {
            listOf("Inv #", "Customer", "Date", "Status", "Total") to salesInv.map {
                listOf(it.invoiceNumber, it.customerName, Formatters.formatShortDate(it.invoiceDateEpochMs), it.statusEnum().label, Formatters.formatInr(it.grandTotal))
            }
        }
        "Inventory Report" -> {
            listOf("Item", "HSN", "Stock", "Buy ₹", "Sell ₹") to products.map {
                listOf(it.name, it.hsnCode.ifBlank { "-" }, "${Formatters.formatQty(it.currentStock)} ${it.unit}", it.purchasePrice.toString(), it.sellingPrice.toString())
            }
        }
        "Profit Report" -> {
            listOf("Metric", "Amount ₹") to listOf(
                listOf("Total Sales", Formatters.formatInr(metrics.totalSales)),
                listOf("Total Purchases", Formatters.formatInr(metrics.totalPurchases)),
                listOf("Total Expenses", Formatters.formatInr(metrics.totalExpenses)),
                listOf("Net Profit", Formatters.formatInr(metrics.netProfit))
            )
        }
        "Expense Report" -> {
            listOf("Title", "Category", "Mode", "Amount ₹") to expenses.map {
                listOf(it.title, it.category, it.modeEnum().label, Formatters.formatInr(it.amount))
            }
        }
        "Customer Outstanding" -> {
            listOf("Customer", "Phone", "Credit Limit", "Due ₹") to customers.filter { it.outstandingAmount > 0 }.map {
                listOf(it.name, it.phone, Formatters.formatInr(it.creditLimit), Formatters.formatInr(it.outstandingAmount))
            }
        }
        else -> {
            listOf("Supplier", "Phone", "Payable ₹") to suppliers.filter { it.outstandingDues > 0 }.map {
                listOf(it.name, it.phone, Formatters.formatInr(it.outstandingDues))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserManagementScreen(
    staffUsers: List<StaffUser>,
    activePermissions: RolePermissions,
    onSwitchRole: (StaffRole) -> Unit,
    onActivateStaff: (StaffUser) -> Unit,
    onSaveStaff: (StaffUser, (Boolean) -> Unit) -> Unit,
    onDeleteStaff: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingStaff by remember { mutableStateOf<StaffUser?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("User Management & RBAC", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (activePermissions.role == StaffRole.ADMIN) {
                        Button(
                            onClick = { editingStaff = null; showAddDialog = true },
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Staff")
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ShopCard {
                    Text("Active Role Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Test or enforce role-based access across the shop counter",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StaffRole.entries.forEach { r ->
                            FilterChip(
                                selected = activePermissions.role == r,
                                onClick = { onSwitchRole(r) },
                                label = { Text(r.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Permissions: View=${activePermissions.canView} | Create=${activePermissions.canCreate} | Edit=${activePermissions.canEdit} | Delete=${activePermissions.canDelete}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CrimsonPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            item {
                Text("Team Members (${staffUsers.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            items(staffUsers, key = { it.id }) { staff ->
                ShopCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${staff.name} • ${staff.roleEnum().label}", fontWeight = FontWeight.Bold)
                            Text("${staff.email.ifBlank { staff.phone }}", style = MaterialTheme.typography.bodySmall)
                            Text(
                                buildString {
                                    if (staff.canView) append("View ")
                                    if (staff.canCreate) append("• Create ")
                                    if (staff.canEdit) append("• Edit ")
                                    if (staff.canDelete) append("• Delete")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldSuccess
                            )
                        }
                        Row {
                            TextButton(onClick = { onActivateStaff(staff) }) { Text("Use") }
                            if (activePermissions.role == StaffRole.ADMIN) {
                                IconButton(onClick = { editingStaff = staff; showAddDialog = true }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit Staff")
                                }
                                IconButton(onClick = { onDeleteStaff(staff.id) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Staff", tint = RoseDanger)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf(editingStaff?.name ?: "") }
        var email by remember { mutableStateOf(editingStaff?.email ?: "") }
        var phone by remember { mutableStateOf(editingStaff?.phone ?: "") }
        var role by remember { mutableStateOf(editingStaff?.roleEnum() ?: StaffRole.STAFF) }
        var canView by remember { mutableStateOf(editingStaff?.canView ?: true) }
        var canCreate by remember { mutableStateOf(editingStaff?.canCreate ?: true) }
        var canEdit by remember { mutableStateOf(editingStaff?.canEdit ?: false) }
        var canDelete by remember { mutableStateOf(editingStaff?.canDelete ?: false) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (editingStaff == null) "Add Team Member" else "Edit Team Member") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name *") }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StaffRole.entries.forEach { r ->
                            FilterChip(
                                selected = role == r,
                                onClick = {
                                    role = r
                                    when (r) {
                                        StaffRole.ADMIN -> { canView = true; canCreate = true; canEdit = true; canDelete = true }
                                        StaffRole.MANAGER -> { canView = true; canCreate = true; canEdit = true; canDelete = false }
                                        StaffRole.STAFF -> { canView = true; canCreate = true; canEdit = false; canDelete = false }
                                    }
                                },
                                label = { Text(r.label) }
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = canView, onCheckedChange = { canView = it })
                            Text("View", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = canCreate, onCheckedChange = { canCreate = it })
                            Text("Create", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = canEdit, onCheckedChange = { canEdit = it })
                            Text("Edit", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = canDelete, onCheckedChange = { canDelete = it })
                            Text("Delete", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveStaff(
                            StaffUser(
                                id = editingStaff?.id ?: "",
                                name = name,
                                email = email,
                                phone = phone,
                                role = role.name,
                                canView = canView,
                                canCreate = canCreate,
                                canEdit = canEdit,
                                canDelete = canDelete,
                                active = true
                            )
                        ) { ok -> if (ok) showAddDialog = false }
                    },
                    enabled = name.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}
