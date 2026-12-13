package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.DashboardMetrics
import com.example.ui.RolePermissions
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ShopCard
import com.example.ui.theme.*
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountingAndExpensesScreen(
    expenses: List<Expense>,
    invoices: List<Invoice>,
    purchases: List<Purchase>,
    payments: List<PaymentRecord>,
    products: List<Product>,
    journalEntries: List<JournalEntry>,
    metrics: DashboardMetrics,
    permissions: RolePermissions,
    isSameDay: (Long) -> Boolean,
    isSameMonth: (Long) -> Boolean,
    onSaveExpense: (Expense, (Boolean) -> Unit) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onSaveJournal: (JournalEntry, (Boolean) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Expenses, 1=Cash/Daybook, 2=P&L/Balance, 3=Journal
    var showAddExpense by remember { mutableStateOf(false) }
    var showAddJournal by remember { mutableStateOf(false) }

    val dailyExpense = expenses.filter { isSameDay(it.expenseDateEpochMs) }.sumOf { it.amount }
    val monthlyExpense = expenses.filter { isSameMonth(it.expenseDateEpochMs) }.sumOf { it.amount }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Expenses & Accounting Books", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (permissions.canCreate && (selectedTab == 0 || selectedTab == 3)) {
                        Button(
                            onClick = {
                                if (selectedTab == 0) showAddExpense = true else showAddJournal = true
                            },
                            modifier = Modifier.padding(end = 8.dp).testTag("add_accounting_entry_btn")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (selectedTab == 0) "Expense" else "Journal")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Expenses") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Cash & Daybook") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("P&L & Balance Sheet") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Journal (${journalEntries.size})") })
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ShopCard(modifier = Modifier.weight(1f)) {
                                    Text("Today's Expense", style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        Formatters.formatInr(dailyExpense),
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                        fontWeight = FontWeight.Bold,
                                        color = RoseDanger
                                    )
                                }
                                ShopCard(modifier = Modifier.weight(1f)) {
                                    Text("This Month", style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        Formatters.formatInr(monthlyExpense),
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                        fontWeight = FontWeight.Bold,
                                        color = SaffronOrange
                                    )
                                }
                            }
                        }
                        if (expenses.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Filled.Payments,
                                    title = "No expenses logged",
                                    subtitle = "Track shop rent, electricity, salary, and transport costs.",
                                    actionLabel = if (permissions.canCreate) "Add Expense" else null,
                                    onAction = { showAddExpense = true }
                                )
                            }
                        } else {
                            items(expenses.sortedByDescending { it.expenseDateEpochMs }, key = { it.id }) { exp ->
                                ShopCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(exp.title, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${exp.category} • ${exp.modeEnum().label} • ${Formatters.formatDate(exp.expenseDateEpochMs)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                Formatters.formatInr(exp.amount),
                                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                fontWeight = FontWeight.Bold,
                                                color = RoseDanger
                                            )
                                            if (permissions.canDelete) {
                                                IconButton(onClick = { onDeleteExpense(exp.id) }) {
                                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = RoseDanger)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        val cashIn = invoices.sumOf { it.paidAmount } +
                            payments.filter { it.partyTypeEnum() == PartyType.CUSTOMER }.sumOf { it.amount }
                        val cashOut = purchases.sumOf { it.paidAmount } +
                            payments.filter { it.partyTypeEnum() == PartyType.SUPPLIER }.sumOf { it.amount } +
                            expenses.sumOf { it.amount }
                        val netCash = Formatters.round2(cashIn - cashOut)

                        item {
                            ShopCard {
                                Text("Cashbook Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                LedgerLine("Cash / Bank Inflow", Formatters.formatInr(cashIn), EmeraldSuccess)
                                LedgerLine("Cash / Bank Outflow", Formatters.formatInr(cashOut), RoseDanger)
                                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                                LedgerLine("Closing Cash & Bank Balance", Formatters.formatInr(netCash), CrimsonPrimary)
                            }
                        }
                        item {
                            Text("Daybook (Recent Vouchers)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        items(invoices.sortedByDescending { it.invoiceDateEpochMs }.take(8), key = { "db_inv_${it.id}" }) { inv ->
                            ShopCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${inv.invoiceNumber} • ${inv.customerName}", fontWeight = FontWeight.SemiBold)
                                    Text("+${Formatters.formatInr(inv.grandTotal)}", color = EmeraldSuccess, fontFamily = JetBrainsMonoFamily)
                                }
                                Text("${inv.docTypeEnum().label} • ${Formatters.formatDate(inv.invoiceDateEpochMs)}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        items(expenses.sortedByDescending { it.expenseDateEpochMs }.take(6), key = { "db_exp_${it.id}" }) { exp ->
                            ShopCard {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${exp.title} (${exp.category})", fontWeight = FontWeight.SemiBold)
                                    Text("-${Formatters.formatInr(exp.amount)}", color = RoseDanger, fontFamily = JetBrainsMonoFamily)
                                }
                                Text("Expense • ${Formatters.formatDate(exp.expenseDateEpochMs)}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    2 -> {
                        val stockValue = products.sumOf { it.currentStock * it.purchasePrice }
                        val outputGst = invoices.filter { it.docTypeEnum() == SalesDocType.SALE_INVOICE }
                            .sumOf { it.cgstTotal + it.sgstTotal + it.igstTotal }
                        val inputGst = purchases.filter { it.docTypeEnum() == PurchaseDocType.PURCHASE_BILL }
                            .sumOf { it.cgstTotal + it.sgstTotal + it.igstTotal }
                        val netGstPayable = Formatters.round2((outputGst - inputGst).coerceAtLeast(0.0))

                        val cashIn = invoices.sumOf { it.paidAmount } +
                            payments.filter { it.partyTypeEnum() == PartyType.CUSTOMER }.sumOf { it.amount }
                        val cashOut = purchases.sumOf { it.paidAmount } +
                            payments.filter { it.partyTypeEnum() == PartyType.SUPPLIER }.sumOf { it.amount } +
                            expenses.sumOf { it.amount }
                        val closingCash = Formatters.round2((cashIn - cashOut).coerceAtLeast(0.0))

                        item {
                            ShopCard {
                                Text("Profit & Loss Statement", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                LedgerLine("Revenue (Sales)", Formatters.formatInr(metrics.totalSales), EmeraldSuccess)
                                LedgerLine("Less: Purchases", Formatters.formatInr(metrics.totalPurchases), SaffronOrange)
                                LedgerLine("Gross Profit", Formatters.formatInr(metrics.totalSales - metrics.totalPurchases), CrimsonPrimary)
                                LedgerLine("Less: Operating Expenses", Formatters.formatInr(metrics.totalExpenses), RoseDanger)
                                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                                LedgerLine("Net Profit / (Loss)", Formatters.formatInr(metrics.netProfit), if (metrics.netProfit >= 0) EmeraldSuccess else RoseDanger)
                            }
                        }
                        item {
                            ShopCard {
                                Text("Trial Balance Overview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                LedgerLine("Sundry Debtors (Dr)", Formatters.formatInr(metrics.receivables))
                                LedgerLine("Purchases & Expenses (Dr)", Formatters.formatInr(metrics.totalPurchases + metrics.totalExpenses))
                                LedgerLine("Closing Inventory (Dr)", Formatters.formatInr(stockValue))
                                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                LedgerLine("Sundry Creditors (Cr)", Formatters.formatInr(metrics.payables))
                                LedgerLine("Sales Revenue (Cr)", Formatters.formatInr(metrics.totalSales))
                                LedgerLine("Net GST Output (Cr)", Formatters.formatInr(netGstPayable))
                            }
                        }
                        item {
                            val totalAssets = Formatters.round2(closingCash + metrics.receivables + stockValue)
                            val totalLiabilities = Formatters.round2(metrics.payables + netGstPayable)
                            val ownerEquity = Formatters.round2(totalAssets - totalLiabilities)
                            ShopCard {
                                Text("Balance Sheet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                Text("ASSETS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                LedgerLine("Cash & Bank", Formatters.formatInr(closingCash))
                                LedgerLine("Accounts Receivable", Formatters.formatInr(metrics.receivables))
                                LedgerLine("Closing Stock", Formatters.formatInr(stockValue))
                                LedgerLine("Total Assets", Formatters.formatInr(totalAssets), EmeraldSuccess)
                                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                                Text("LIABILITIES & EQUITY", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                LedgerLine("Accounts Payable", Formatters.formatInr(metrics.payables))
                                LedgerLine("GST Payable", Formatters.formatInr(netGstPayable))
                                LedgerLine("Owner Capital & Reserves", Formatters.formatInr(ownerEquity), CrimsonPrimary)
                            }
                        }
                    }

                    else -> {
                        if (journalEntries.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Filled.Payments,
                                    title = "No manual journal entries",
                                    subtitle = "Post double-entry debit/credit journal vouchers for capital, depreciation, or adjustments.",
                                    actionLabel = if (permissions.canCreate) "Post Journal Entry" else null,
                                    onAction = { showAddJournal = true }
                                )
                            }
                        } else {
                            items(journalEntries.sortedByDescending { it.entryDateEpochMs }, key = { it.id }) { jv ->
                                ShopCard {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${jv.voucherNumber} • ${Formatters.formatDate(jv.entryDateEpochMs)}", fontWeight = FontWeight.Bold)
                                        Text(Formatters.formatInr(jv.amount), fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = CrimsonPrimary)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text("Dr: ${jv.debitAccount}   ->   Cr: ${jv.creditAccount}", style = MaterialTheme.typography.bodySmall)
                                    if (jv.narration.isNotBlank()) {
                                        Text(jv.narration, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddExpense) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Rent") }
        var amount by remember { mutableStateOf("") }
        var mode by remember { mutableStateOf(PaymentMode.UPI) }
        var notes by remember { mutableStateOf("") }
        val expenseCats = listOf("Rent", "Electricity", "Salary", "Transport", "Packaging", "Marketing", "General")

        AlertDialog(
            onDismissRequest = { showAddExpense = false },
            title = { Text("Add Shop Expense") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Expense Title *") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(expenseCats) { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount ₹ *") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PaymentMode.CASH, PaymentMode.UPI, PaymentMode.BANK).forEach { m ->
                            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.label) })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true)
                }
            },
            confirmButton = {
                val amt = amount.toDoubleOrNull() ?: 0.0
                Button(
                    onClick = {
                        onSaveExpense(
                            Expense(title = title, category = category, amount = amt, paymentMode = mode.name, notes = notes)
                        ) { ok -> if (ok) showAddExpense = false }
                    },
                    enabled = title.isNotBlank() && amt > 0.0
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddExpense = false }) { Text("Cancel") } }
        )
    }

    if (showAddJournal) {
        var voucher by remember { mutableStateOf("JV-${(journalEntries.size + 1).toString().padStart(3, '0')}") }
        var debitAcc by remember { mutableStateOf("Cash A/c") }
        var creditAcc by remember { mutableStateOf("Capital A/c") }
        var amount by remember { mutableStateOf("") }
        var narration by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddJournal = false },
            title = { Text("New Journal Voucher") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = voucher, onValueChange = { voucher = it }, label = { Text("Voucher No.") }, singleLine = true)
                    OutlinedTextField(value = debitAcc, onValueChange = { debitAcc = it }, label = { Text("Debit Account *") }, singleLine = true)
                    OutlinedTextField(value = creditAcc, onValueChange = { creditAcc = it }, label = { Text("Credit Account *") }, singleLine = true)
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount ₹ *") }, singleLine = true)
                    OutlinedTextField(value = narration, onValueChange = { narration = it }, label = { Text("Narration") }, singleLine = true)
                }
            },
            confirmButton = {
                val amt = amount.toDoubleOrNull() ?: 0.0
                Button(
                    onClick = {
                        onSaveJournal(
                            JournalEntry(
                                voucherNumber = voucher,
                                debitAccount = debitAcc,
                                creditAccount = creditAcc,
                                amount = amt,
                                narration = narration
                            )
                        ) { ok -> if (ok) showAddJournal = false }
                    },
                    enabled = debitAcc.isNotBlank() && creditAcc.isNotBlank() && amt > 0.0
                ) { Text("Post Entry") }
            },
            dismissButton = { TextButton(onClick = { showAddJournal = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun LedgerLine(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}
