package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.DashboardMetrics
import com.example.ui.RolePermissions
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.Formatters

@Composable
fun DashboardScreen(
    profile: BusinessProfile?,
    metrics: DashboardMetrics,
    invoices: List<Invoice>,
    purchases: List<Purchase>,
    expenses: List<Expense>,
    products: List<Product>,
    permissions: RolePermissions,
    onCreateInvoice: () -> Unit,
    onOpenParties: () -> Unit,
    onOpenStock: () -> Unit,
    onOpenBusinessProfile: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenAccounting: () -> Unit,
    onSelectInvoice: (Invoice) -> Unit
) {
    val companyName = profile?.companyName?.ifBlank { "My Shop Enterprise" } ?: "My Shop Enterprise"
    val lowStockItems = products.filter { it.isLowStock() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GradientBannerCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                                text = "BILLING MY SHOP",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFFEDD5),
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = companyName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (profile?.gstNumber.isNullOrBlank()) {
                                    "Tap Business Profile to add GSTIN & UPI"
                                } else {
                                    "GSTIN: ${profile?.gstNumber}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFFEE2E2)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = Color.White.copy(alpha = 0.2f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = permissions.role.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenBusinessProfile,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.18f))
                                .testTag("dashboard_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Storefront,
                                contentDescription = "Business Profile",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Net Profit Summary",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFFEDD5)
                        )
                        Text(
                            text = Formatters.formatInr(metrics.netProfit),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        onClick = onCreateInvoice,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = CrimsonPrimary
                        ),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.testTag("dashboard_new_invoice_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New GST Bill", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Quick Actions strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    QuickActionChip("GST Invoice", Icons.Filled.ReceiptLong, onCreateInvoice)
                }
                item {
                    QuickActionChip("Customers & Dues", Icons.Filled.People, onOpenParties)
                }
                item {
                    QuickActionChip("Stock & Items", Icons.Filled.Inventory2, onOpenStock)
                }
                item {
                    QuickActionChip("Books & P&L", Icons.Filled.AccountBalanceWallet, onOpenAccounting)
                }
                item {
                    QuickActionChip("GSTR Reports", Icons.Filled.Assessment, onOpenReports)
                }
            }
        }

        // 2-column KPI grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricKpiCard(
                        title = "Total Sales",
                        value = Formatters.formatInrCompact(metrics.totalSales),
                        subtitle = "${invoices.count { it.docTypeEnum() == SalesDocType.SALE_INVOICE }} bills",
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        accentColor = EmeraldSuccess,
                        modifier = Modifier.weight(1f)
                    )
                    MetricKpiCard(
                        title = "Total Purchases",
                        value = Formatters.formatInrCompact(metrics.totalPurchases),
                        subtitle = "${purchases.size} bills",
                        icon = Icons.Filled.ShoppingCart,
                        accentColor = CobaltInfo,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricKpiCard(
                        title = "Receivables",
                        value = Formatters.formatInrCompact(metrics.receivables),
                        subtitle = "${metrics.unpaidInvoicesCount} due",
                        icon = Icons.Filled.CallReceived,
                        accentColor = SaffronOrange,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenParties
                    )
                    MetricKpiCard(
                        title = "Payables",
                        value = Formatters.formatInrCompact(metrics.payables),
                        subtitle = "To suppliers",
                        icon = Icons.Filled.CallMade,
                        accentColor = RoseDanger,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenParties
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricKpiCard(
                        title = "Total Expenses",
                        value = Formatters.formatInrCompact(metrics.totalExpenses),
                        subtitle = "${expenses.size} entries",
                        icon = Icons.Filled.Payments,
                        accentColor = AmberWarning,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenAccounting
                    )
                    MetricKpiCard(
                        title = "Low Stock Alerts",
                        value = "${metrics.lowStockCount} items",
                        subtitle = "${products.size} total SKUs",
                        icon = Icons.Filled.WarningAmber,
                        accentColor = if (metrics.lowStockCount > 0) RoseDanger else EmeraldSuccess,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenStock
                    )
                }
            }
        }

        // Analytics Chart (Sales vs Purchases vs Expenses)
        item {
            ShopCard {
                Text(
                    text = "Sales, Purchase & Expense Analytics",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Live comparison across active ledger totals",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                FinancialBarChart(
                    sales = metrics.totalSales,
                    purchases = metrics.totalPurchases,
                    expenses = metrics.totalExpenses,
                    profit = metrics.netProfit.coerceAtLeast(0.0)
                )
            }
        }

        // Low Stock Alert list
        if (lowStockItems.isNotEmpty()) {
            item {
                SectionHeader("Low Stock Alerts (${lowStockItems.size})", "Manage", onOpenStock)
            }
            items(lowStockItems.take(4), key = { "low_${it.id}" }) { product ->
                ShopCard(onClick = onOpenStock) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = product.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "SKU: ${product.sku.ifBlank { "-" }} • Alert ≤ ${Formatters.formatQty(product.lowStockAlert)} ${product.unit}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(color = RoseSurface, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "${Formatters.formatQty(product.currentStock)} ${product.unit}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = RoseDanger,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // Recent Invoices
        item {
            SectionHeader("Recent Invoices & Bills", "View All", onCreateInvoice)
        }
        if (invoices.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.ReceiptLong,
                    title = "No GST invoices yet",
                    subtitle = "Create your first GST invoice with automatic CGST/SGST/IGST & PDF templates.",
                    actionLabel = "Create First Invoice",
                    onAction = onCreateInvoice
                )
            }
        } else {
            items(invoices.sortedByDescending { it.invoiceDateEpochMs }.take(5), key = { "rec_${it.id}" }) { inv ->
                ShopCard(onClick = { onSelectInvoice(inv) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${inv.invoiceNumber} • ${inv.customerName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${inv.docTypeEnum().label} • ${Formatters.formatDate(inv.invoiceDateEpochMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Formatters.formatInr(inv.grandTotal),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            StatusPill(inv.statusEnum())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    ElevatedAssistChip(
        onClick = onClick,
        label = { Text(label, fontWeight = FontWeight.SemiBold) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = CrimsonPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    )
}

@Composable
private fun FinancialBarChart(
    sales: Double,
    purchases: Double,
    expenses: Double,
    profit: Double
) {
    val entries = listOf(
        Triple("Sales", sales, CrimsonVibrant),
        Triple("Purchase", purchases, SaffronOrange),
        Triple("Expense", expenses, AmberGold),
        Triple("Profit", profit, EmeraldSuccess)
    )
    val maxVal = entries.maxOf { it.second }.coerceAtLeast(1.0)

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val slotWidth = size.width / entries.size
            val barWidth = (slotWidth * 0.48f).coerceAtMost(56.dp.toPx())
            entries.forEachIndexed { idx, (_, amount, color) ->
                val ratio = (amount / maxVal).toFloat().coerceIn(0f, 1f)
                val barHeight = (size.height - 16f) * ratio
                val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                val top = size.height - barHeight

                // Track background
                drawRoundRect(
                    color = Color(0xFFF3EAE6),
                    topLeft = Offset(left, 8f),
                    size = Size(barWidth, size.height - 8f),
                    cornerRadius = CornerRadius(14f, 14f)
                )
                if (barHeight > 4f) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(14f, 14f)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            entries.forEach { (label, amount, color) ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = Formatters.formatInrCompact(amount),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
