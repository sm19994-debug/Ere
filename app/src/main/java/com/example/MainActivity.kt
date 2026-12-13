package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.*
import com.example.ui.BillingViewModel
import com.example.ui.screens.*
import com.example.ui.theme.BillingMyShopTheme
import com.example.ui.theme.CrimsonPrimary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BillingMyShopTheme {
                AppContent()
            }
        }
    }
}

enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("Home", Icons.Filled.Home, Icons.Outlined.Home),
    PARTIES("Parties", Icons.Filled.People, Icons.Outlined.People),
    BILLING("Billing", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
    STOCK("Stock", Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    MORE("More", Icons.Filled.GridView, Icons.Outlined.GridView)
}

sealed interface SubRoute {
    data object None : SubRoute
    data object BusinessProfile : SubRoute
    data object Accounting : SubRoute
    data class Reports(val gstMode: Boolean) : SubRoute
    data object Users : SubRoute
    data class InvoiceEditor(
        val purchaseMode: Boolean,
        val saleType: SalesDocType = SalesDocType.SALE_INVOICE,
        val purchaseType: PurchaseDocType = PurchaseDocType.PURCHASE_BILL
    ) : SubRoute
    data class InvoicePreview(val invoice: Invoice) : SubRoute
}

@Composable
fun AppContent(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            BillingShopShell(
                currentUserId = user.uid,
                userEmail = user.email
            )
        }
    }
}

@Composable
fun BillingShopShell(
    currentUserId: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: BillingViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                BillingViewModel(BillingRepository(db), currentUserId)
            }
        }
    )

    val profile by vm.businessProfile.collectAsStateWithLifecycle()
    val customers by vm.customers.collectAsStateWithLifecycle()
    val suppliers by vm.suppliers.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val products by vm.products.collectAsStateWithLifecycle()
    val invoices by vm.invoices.collectAsStateWithLifecycle()
    val purchases by vm.purchases.collectAsStateWithLifecycle()
    val payments by vm.payments.collectAsStateWithLifecycle()
    val expenses by vm.expenses.collectAsStateWithLifecycle()
    val journalEntries by vm.journalEntries.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val staffUsers by vm.staffUsers.collectAsStateWithLifecycle()
    val metrics by vm.dashboardMetrics.collectAsStateWithLifecycle()
    val permissions by vm.activePermissions.collectAsStateWithLifecycle()
    val streamError by vm.streamError.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(MainTab.DASHBOARD) }
    var subRoute by remember { mutableStateOf<SubRoute>(SubRoute.None) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(vm) {
        vm.feedbackMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(streamError) {
        if (streamError != null) {
            snackbarHostState.showSnackbar(streamError ?: "Sync error")
            vm.clearStreamError()
        }
    }

    when (val route = subRoute) {
        is SubRoute.BusinessProfile -> {
            BusinessProfileScreen(
                existing = profile,
                onSave = { updated ->
                    vm.saveBusinessProfile(updated) { ok -> if (ok) subRoute = SubRoute.None }
                },
                onBack = { subRoute = SubRoute.None }
            )
            return
        }
        is SubRoute.Accounting -> {
            AccountingAndExpensesScreen(
                expenses = expenses,
                invoices = invoices,
                purchases = purchases,
                payments = payments,
                products = products,
                journalEntries = journalEntries,
                metrics = metrics,
                permissions = permissions,
                isSameDay = vm::isSameDay,
                isSameMonth = vm::isSameMonth,
                onSaveExpense = vm::saveExpense,
                onDeleteExpense = vm::deleteExpense,
                onSaveJournal = vm::saveJournalEntry,
                onBack = { subRoute = SubRoute.None }
            )
            return
        }
        is SubRoute.Reports -> {
            ReportsScreen(
                isGstMode = route.gstMode,
                invoices = invoices,
                purchases = purchases,
                products = products,
                expenses = expenses,
                customers = customers,
                suppliers = suppliers,
                metrics = metrics,
                onBack = { subRoute = SubRoute.None }
            )
            return
        }
        is SubRoute.Users -> {
            UserManagementScreen(
                staffUsers = staffUsers,
                activePermissions = permissions,
                onSwitchRole = vm::setActiveRole,
                onActivateStaff = vm::setActivePermissionsFromStaff,
                onSaveStaff = vm::saveStaffUser,
                onDeleteStaff = vm::deleteStaffUser,
                onBack = { subRoute = SubRoute.None }
            )
            return
        }
        is SubRoute.InvoiceEditor -> {
            InvoiceEditorSheet(
                isPurchaseMode = route.purchaseMode,
                initialSaleType = route.saleType,
                initialPurchaseType = route.purchaseType,
                defaultNumber = if (route.purchaseMode) vm.nextPurchaseNumber(route.purchaseType)
                else vm.nextInvoiceNumber(route.saleType),
                businessProfile = profile,
                customers = customers,
                suppliers = suppliers,
                products = products,
                onBack = { subRoute = SubRoute.None },
                onSaveSale = { docType, invNo, customer, manualName, dateMs, dueMs, interState, items, paidAmt, notes ->
                    vm.createSalesDocument(
                        docType, invNo, customer, manualName, dateMs, dueMs, interState, items, paidAmt, notes
                    ) { _ ->
                        subRoute = SubRoute.None
                        selectedTab = MainTab.BILLING
                    }
                },
                onSavePurchase = { docType, billNo, supplier, manualName, dateMs, dueMs, interState, items, paidAmt, notes ->
                    vm.createPurchaseDocument(
                        docType, billNo, supplier, manualName, dateMs, dueMs, interState, items, paidAmt, notes
                    ) { _ ->
                        subRoute = SubRoute.None
                        selectedTab = MainTab.BILLING
                    }
                }
            )
            return
        }
        is SubRoute.InvoicePreview -> {
            InvoicePreviewSheet(
                invoice = route.invoice,
                businessProfile = profile,
                loadItems = vm::loadInvoiceItems,
                onBack = { subRoute = SubRoute.None }
            )
            return
        }
        SubRoute.None -> Unit
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(Modifier.height(12.dp))
                        MainTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    when (selectedTab) {
                        MainTab.DASHBOARD -> DashboardScreen(
                            profile = profile,
                            metrics = metrics,
                            invoices = invoices,
                            purchases = purchases,
                            expenses = expenses,
                            products = products,
                            permissions = permissions,
                            onCreateInvoice = {
                                subRoute = SubRoute.InvoiceEditor(purchaseMode = false, saleType = SalesDocType.SALE_INVOICE)
                            },
                            onOpenParties = { selectedTab = MainTab.PARTIES },
                            onOpenStock = { selectedTab = MainTab.STOCK },
                            onOpenBusinessProfile = { subRoute = SubRoute.BusinessProfile },
                            onOpenReports = { subRoute = SubRoute.Reports(gstMode = true) },
                            onOpenAccounting = { subRoute = SubRoute.Accounting },
                            onSelectInvoice = { inv -> subRoute = SubRoute.InvoicePreview(inv) }
                        )

                        MainTab.PARTIES -> PartiesScreen(
                            customers = customers,
                            suppliers = suppliers,
                            invoices = invoices,
                            purchases = purchases,
                            payments = payments,
                            reminders = reminders,
                            businessProfile = profile,
                            permissions = permissions,
                            onSaveCustomer = vm::saveCustomer,
                            onDeleteCustomer = vm::deleteCustomer,
                            onSaveSupplier = vm::saveSupplier,
                            onDeleteSupplier = vm::deleteSupplier,
                            onRecordCustomerPayment = { c, amt, mode, notes, inv ->
                                vm.recordCustomerPayment(c, amt, mode, notes, inv)
                            },
                            onRecordSupplierPayment = { s, amt, mode, notes, pur ->
                                vm.recordSupplierPayment(s, amt, mode, notes, pur)
                            },
                            onLogReminder = vm::logReminder
                        )

                        MainTab.BILLING -> BillingScreen(
                            invoices = invoices,
                            purchases = purchases,
                            permissions = permissions,
                            onCreateSaleDoc = { type ->
                                subRoute = SubRoute.InvoiceEditor(purchaseMode = false, saleType = type)
                            },
                            onCreatePurchaseDoc = { type ->
                                subRoute = SubRoute.InvoiceEditor(purchaseMode = true, purchaseType = type)
                            },
                            onOpenInvoicePreview = { inv -> subRoute = SubRoute.InvoicePreview(inv) },
                            onDeleteInvoice = vm::deleteInvoice,
                            onDeletePurchase = vm::deletePurchase
                        )

                        MainTab.STOCK -> InventoryScreen(
                            products = products,
                            categories = categories,
                            permissions = permissions,
                            onSaveProduct = vm::saveProduct,
                            onDeleteProduct = vm::deleteProduct,
                            onSaveCategory = vm::saveCategory
                        )

                        MainTab.MORE -> MoreHubScreen(
                            profile = profile,
                            permissions = permissions,
                            metrics = metrics,
                            userEmail = userEmail,
                            onOpenBusinessProfile = { subRoute = SubRoute.BusinessProfile },
                            onOpenAccounting = { subRoute = SubRoute.Accounting },
                            onOpenGstReports = { subRoute = SubRoute.Reports(gstMode = true) },
                            onOpenBusinessReports = { subRoute = SubRoute.Reports(gstMode = false) },
                            onOpenUsers = { subRoute = SubRoute.Users },
                            onSignOut = {
                                signOutUser(credentialManager, scope)
                            }
                        )
                    }
                }
            }
        }
    }
}
