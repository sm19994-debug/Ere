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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Category
import com.example.data.Product
import com.example.ui.RolePermissions
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ShopCard
import com.example.ui.theme.*
import com.example.util.Formatters
import com.example.util.GstCalculator

@Composable
fun InventoryScreen(
    products: List<Product>,
    categories: List<Category>,
    permissions: RolePermissions,
    onSaveProduct: (Product, (Boolean) -> Unit) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onSaveCategory: (String, String, (Boolean) -> Unit) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var lowStockOnly by remember { mutableStateOf(false) }

    var showProductDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }

    val allCategoryNames = remember(categories, products) {
        (listOf("All", "General") + categories.map { it.name } + products.map { it.categoryName }).distinct()
    }

    val filtered = products.filter { p ->
        val matchesSearch = p.name.contains(search, true) ||
            p.sku.contains(search, true) ||
            p.barcode.contains(search, true) ||
            p.hsnCode.contains(search, true)
        val matchesCat = selectedCategory == "All" || p.categoryName.equals(selectedCategory, true)
        val matchesStock = !lowStockOnly || p.isLowStock()
        matchesSearch && matchesCat && matchesStock
    }

    val totalStockValue = products.sumOf { it.currentStock * it.purchasePrice }
    val lowStockCount = products.count { it.isLowStock() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Inventory Valuation Summary strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ShopCard(modifier = Modifier.weight(1f)) {
                Text("Stock Valuation", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    Formatters.formatInrCompact(totalStockValue),
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                    fontWeight = FontWeight.Bold,
                    color = CrimsonPrimary
                )
            }
            ShopCard(
                modifier = Modifier.weight(1f),
                onClick = { lowStockOnly = !lowStockOnly }
            ) {
                Text("Low Stock Items", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "$lowStockCount SKUs",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                    fontWeight = FontWeight.Bold,
                    color = if (lowStockCount > 0) RoseDanger else EmeraldSuccess
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search name, SKU, barcode, HSN...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("inventory_search_input")
            )
            if (permissions.canCreate) {
                IconButton(onClick = { showCategoryDialog = true }) {
                    Icon(Icons.Filled.Category, contentDescription = "Add Category", tint = SaffronOrange)
                }
                FloatingActionButton(
                    onClick = { editingProduct = null; showProductDialog = true },
                    modifier = Modifier.size(48.dp).testTag("add_product_fab"),
                    containerColor = CrimsonPrimary,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add Product")
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = lowStockOnly,
                    onClick = { lowStockOnly = !lowStockOnly },
                    label = { Text("Low Stock ($lowStockCount)") },
                    leadingIcon = { Icon(Icons.Filled.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
            items(allCategoryNames) { cat ->
                FilterChip(
                    selected = selectedCategory == cat && !lowStockOnly,
                    onClick = { selectedCategory = cat; lowStockOnly = false },
                    label = { Text(cat) }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Filled.Inventory2,
                title = "No products in inventory",
                subtitle = "Add products with HSN codes, GST rates, SKU, and low stock alerts.",
                actionLabel = if (permissions.canCreate) "Add Product" else null,
                onAction = { editingProduct = null; showProductDialog = true }
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { prod ->
                    ShopCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(prod.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${prod.categoryName} • HSN: ${prod.hsnCode.ifBlank { "-" }} • GST ${prod.gstRate.toInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (prod.sku.isNotBlank() || prod.barcode.isNotBlank()) {
                                    Text(
                                        "SKU: ${prod.sku.ifBlank { "-" }}  |  Barcode: ${prod.barcode.ifBlank { "-" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    Formatters.formatInr(prod.sellingPrice),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = CrimsonPrimary
                                )
                                Text(
                                    "Buy: ${Formatters.formatInr(prod.purchasePrice)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = if (prod.isLowStock()) RoseSurface else EmeraldSurface,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "Stock: ${Formatters.formatQty(prod.currentStock)} ${prod.unit}" +
                                        if (prod.isLowStock()) " (LOW)" else "",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    color = if (prod.isLowStock()) RoseDanger else EmeraldSuccess,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Row {
                                if (permissions.canEdit) {
                                    IconButton(onClick = { editingProduct = prod; showProductDialog = true }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit Product")
                                    }
                                }
                                if (permissions.canDelete) {
                                    IconButton(onClick = { onDeleteProduct(prod.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Product", tint = RoseDanger)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProductDialog) {
        ProductEditDialog(
            initial = editingProduct,
            categories = allCategoryNames.filter { it != "All" },
            onDismiss = { showProductDialog = false },
            onSave = { prod ->
                onSaveProduct(prod) { ok -> if (ok) showProductDialog = false }
            }
        )
    }

    if (showCategoryDialog) {
        var catName by remember { mutableStateOf("") }
        var catDesc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCategoryDialog = false },
            title = { Text("Add Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = catName, onValueChange = { catName = it }, label = { Text("Category Name *") }, singleLine = true)
                    OutlinedTextField(value = catDesc, onValueChange = { catDesc = it }, label = { Text("Description") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = { onSaveCategory(catName, catDesc) { ok -> if (ok) showCategoryDialog = false } },
                    enabled = catName.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showCategoryDialog = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductEditDialog(
    initial: Product?,
    categories: List<String>,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.categoryName ?: "General") }
    var sku by remember { mutableStateOf(initial?.sku ?: "") }
    var barcode by remember { mutableStateOf(initial?.barcode ?: "") }
    var hsnCode by remember { mutableStateOf(initial?.hsnCode ?: "") }
    var unit by remember { mutableStateOf(initial?.unit ?: "PCS") }
    var gstRate by remember { mutableStateOf(initial?.gstRate ?: 18.0) }
    var purchasePrice by remember { mutableStateOf(initial?.purchasePrice?.toString() ?: "") }
    var sellingPrice by remember { mutableStateOf(initial?.sellingPrice?.toString() ?: "") }
    var openingStock by remember { mutableStateOf(initial?.openingStock?.toString() ?: "10") }
    var currentStock by remember { mutableStateOf(initial?.currentStock?.toString() ?: "10") }
    var lowStockAlert by remember { mutableStateOf(initial?.lowStockAlert?.toString() ?: "5") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Product" else "Edit Product") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name *") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = unit, onValueChange = { unit = it.uppercase() }, label = { Text("Unit (PCS/KG)") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("SKU") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = barcode, onValueChange = { barcode = it }, label = { Text("Barcode") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(value = hsnCode, onValueChange = { hsnCode = it }, label = { Text("HSN Code") }, singleLine = true)
                Text("GST Rate", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GstCalculator.gstSlabs) { slab ->
                        FilterChip(
                            selected = gstRate == slab,
                            onClick = { gstRate = slab },
                            label = { Text("${slab.toInt()}%") }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = purchasePrice, onValueChange = { purchasePrice = it }, label = { Text("Buy ₹") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = sellingPrice, onValueChange = { sellingPrice = it }, label = { Text("Sell ₹") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = if (initial == null) openingStock else currentStock,
                        onValueChange = {
                            if (initial == null) {
                                openingStock = it
                                currentStock = it
                            } else {
                                currentStock = it
                            }
                        },
                        label = { Text(if (initial == null) "Opening Stock" else "Current Stock") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(value = lowStockAlert, onValueChange = { lowStockAlert = it }, label = { Text("Low Alert") }, modifier = Modifier.weight(1f), singleLine = true)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val open = openingStock.toDoubleOrNull() ?: 0.0
                    val curr = currentStock.toDoubleOrNull() ?: open
                    onSave(
                        Product(
                            id = initial?.id ?: "",
                            name = name,
                            categoryName = category.ifBlank { categories.firstOrNull() ?: "General" },
                            sku = sku,
                            barcode = barcode,
                            hsnCode = hsnCode,
                            unit = unit.ifBlank { "PCS" },
                            gstRate = gstRate,
                            purchasePrice = purchasePrice.toDoubleOrNull() ?: 0.0,
                            sellingPrice = sellingPrice.toDoubleOrNull() ?: 0.0,
                            openingStock = open,
                            currentStock = curr,
                            lowStockAlert = lowStockAlert.toDoubleOrNull() ?: 5.0
                        )
                    )
                },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
