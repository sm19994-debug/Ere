package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.util.DraftLineItem
import com.example.util.Formatters
import com.example.util.GstCalculator
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class RolePermissions(
    val role: StaffRole = StaffRole.ADMIN,
    val canView: Boolean = true,
    val canCreate: Boolean = true,
    val canEdit: Boolean = true,
    val canDelete: Boolean = true
)

data class DashboardMetrics(
    val totalSales: Double = 0.0,
    val totalPurchases: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val receivables: Double = 0.0,
    val payables: Double = 0.0,
    val netProfit: Double = 0.0,
    val lowStockCount: Int = 0,
    val unpaidInvoicesCount: Int = 0
)

class BillingViewModel(
    private val repository: BillingRepository,
    val currentUserId: String
) : ViewModel() {

    private val _feedbackMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedbackMessage: SharedFlow<String> = _feedbackMessage.asSharedFlow()

    private val _activePermissions = MutableStateFlow(RolePermissions())
    val activePermissions: StateFlow<RolePermissions> = _activePermissions.asStateFlow()

    private fun <T> Flow<T>.toUiStateFlow(tag: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Stream error in $tag", rootError)
                emit(UiState.Error(rootError.message ?: "Unable to sync $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private fun <T> Flow<List<T>>.toSafeListFlow(tag: String): StateFlow<List<T>> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "List stream error in $tag", rootError)
            _streamError.value = rootError.message ?: "Error loading $tag"
            emit(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _streamError = MutableStateFlow<String?>(null)
    val streamError: StateFlow<String?> = _streamError.asStateFlow()

    val businessProfile: StateFlow<BusinessProfile?> = repository.observeBusinessProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Profile stream error", firestoreError ?: error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val customers: StateFlow<List<Customer>> = repository.observeCustomers(currentUserId).toSafeListFlow("customers")
    val suppliers: StateFlow<List<Supplier>> = repository.observeSuppliers(currentUserId).toSafeListFlow("suppliers")
    val categories: StateFlow<List<Category>> = repository.observeCategories(currentUserId).toSafeListFlow("categories")
    val products: StateFlow<List<Product>> = repository.observeProducts(currentUserId).toSafeListFlow("products")
    val invoices: StateFlow<List<Invoice>> = repository.observeInvoices(currentUserId).toSafeListFlow("invoices")
    val purchases: StateFlow<List<Purchase>> = repository.observePurchases(currentUserId).toSafeListFlow("purchases")
    val payments: StateFlow<List<PaymentRecord>> = repository.observePayments(currentUserId).toSafeListFlow("payments")
    val expenses: StateFlow<List<Expense>> = repository.observeExpenses(currentUserId).toSafeListFlow("expenses")
    val journalEntries: StateFlow<List<JournalEntry>> = repository.observeJournalEntries(currentUserId).toSafeListFlow("journal")
    val reminders: StateFlow<List<PaymentReminder>> = repository.observeReminders(currentUserId).toSafeListFlow("reminders")
    val staffUsers: StateFlow<List<StaffUser>> = repository.observeStaffUsers(currentUserId).toSafeListFlow("staff")

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        invoices, purchases, expenses, customers, suppliers, products
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val invList = arr[0] as List<Invoice>
        @Suppress("UNCHECKED_CAST")
        val purList = arr[1] as List<Purchase>
        @Suppress("UNCHECKED_CAST")
        val expList = arr[2] as List<Expense>
        @Suppress("UNCHECKED_CAST")
        val custList = arr[3] as List<Customer>
        @Suppress("UNCHECKED_CAST")
        val supList = arr[4] as List<Supplier>
        @Suppress("UNCHECKED_CAST")
        val prodList = arr[5] as List<Product>

        val salesInv = invList.filter { it.docTypeEnum() == SalesDocType.SALE_INVOICE }
        val salesRet = invList.filter {
            it.docTypeEnum() == SalesDocType.SALE_RETURN || it.docTypeEnum() == SalesDocType.CREDIT_NOTE
        }
        val totalSales = Formatters.round2(
            salesInv.sumOf { it.grandTotal } - salesRet.sumOf { it.grandTotal }
        )

        val purBills = purList.filter { it.docTypeEnum() == PurchaseDocType.PURCHASE_BILL }
        val purRet = purList.filter { it.docTypeEnum() == PurchaseDocType.PURCHASE_RETURN }
        val totalPurchases = Formatters.round2(
            purBills.sumOf { it.grandTotal } - purRet.sumOf { it.grandTotal }
        )

        val totalExpenses = Formatters.round2(expList.sumOf { it.amount })
        val receivables = Formatters.round2(custList.sumOf { it.outstandingAmount.coerceAtLeast(0.0) })
        val payables = Formatters.round2(supList.sumOf { it.outstandingDues.coerceAtLeast(0.0) })
        val netProfit = Formatters.round2(totalSales - totalPurchases - totalExpenses)
        val lowStock = prodList.count { it.isLowStock() }
        val unpaid = salesInv.count { it.statusEnum() != PaymentStatus.PAID }

        DashboardMetrics(
            totalSales = totalSales,
            totalPurchases = totalPurchases,
            totalExpenses = totalExpenses,
            receivables = receivables,
            payables = payables,
            netProfit = netProfit,
            lowStockCount = lowStock,
            unpaidInvoicesCount = unpaid
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DashboardMetrics())

    fun clearStreamError() {
        _streamError.value = null
    }

    fun setActiveRole(role: StaffRole) {
        _activePermissions.value = when (role) {
            StaffRole.ADMIN -> RolePermissions(StaffRole.ADMIN, true, true, true, true)
            StaffRole.MANAGER -> RolePermissions(StaffRole.MANAGER, true, true, true, false)
            StaffRole.STAFF -> RolePermissions(StaffRole.STAFF, true, true, false, false)
        }
        _feedbackMessage.tryEmit("Active role switched to ${role.label}")
    }

    fun setActivePermissionsFromStaff(staff: StaffUser) {
        _activePermissions.value = RolePermissions(
            role = staff.roleEnum(),
            canView = staff.canView,
            canCreate = staff.canCreate,
            canEdit = staff.canEdit,
            canDelete = staff.canDelete
        )
        _feedbackMessage.tryEmit("Switched session to ${staff.name} (${staff.roleEnum().label})")
    }

    fun nextInvoiceNumber(docType: SalesDocType): String {
        val count = invoices.value.count { it.docTypeEnum() == docType } + 1
        return "${docType.prefix}-${count.toString().padStart(4, '0')}"
    }

    fun nextPurchaseNumber(docType: PurchaseDocType): String {
        val count = purchases.value.count { it.docTypeEnum() == docType } + 1
        return "${docType.prefix}-${count.toString().padStart(4, '0')}"
    }

    fun saveBusinessProfile(profile: BusinessProfile, onDone: (Boolean) -> Unit = {}) {
        if (!_activePermissions.value.canEdit) {
            _feedbackMessage.tryEmit("Permission denied: Edit access required")
            onDone(false)
            return
        }
        viewModelScope.launch {
            val res = repository.saveBusinessProfile(profile)
            res.onSuccess {
                _feedbackMessage.tryEmit("Business profile saved")
                onDone(true)
            }.onFailure {
                _feedbackMessage.tryEmit(it.localizedMessage ?: "Failed to save business profile")
                onDone(false)
            }
        }
    }

    fun saveCustomer(customer: Customer, onDone: (Boolean) -> Unit = {}) {
        val allowed = if (customer.id.isBlank()) _activePermissions.value.canCreate else _activePermissions.value.canEdit
        if (!allowed) {
            _feedbackMessage.tryEmit("Permission denied for this role")
            onDone(false)
            return
        }
        viewModelScope.launch {
            repository.saveCustomer(customer)
                .onSuccess {
                    _feedbackMessage.tryEmit(if (customer.id.isBlank()) "Customer added" else "Customer updated")
                    onDone(true)
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.localizedMessage ?: "Unable to save customer")
                    onDone(false)
                }
        }
    }

    fun deleteCustomer(customerId: String) {
        if (!_activePermissions.value.canDelete) {
            _feedbackMessage.tryEmit("Delete permission restricted to Admin")
            return
        }
        viewModelScope.launch {
            repository.deleteCustomer(customerId)
                .onSuccess { _feedbackMessage.tryEmit("Customer deleted") }
                .onFailure { _feedbackMessage.tryEmit(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun saveSupplier(supplier: Supplier, onDone: (Boolean) -> Unit = {}) {
        val allowed = if (supplier.id.isBlank()) _activePermissions.value.canCreate else _activePermissions.value.canEdit
        if (!allowed) {
            _feedbackMessage.tryEmit("Permission denied for this role")
            onDone(false)
            return
        }
        viewModelScope.launch {
            repository.saveSupplier(supplier)
                .onSuccess {
                    _feedbackMessage.tryEmit(if (supplier.id.isBlank()) "Supplier added" else "Supplier updated")
                    onDone(true)
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.localizedMessage ?: "Unable to save supplier")
                    onDone(false)
                }
        }
    }

    fun deleteSupplier(supplierId: String) {
        if (!_activePermissions.value.canDelete) {
            _feedbackMessage.tryEmit("Delete permission restricted to Admin")
            return
        }
        viewModelScope.launch {
            repository.deleteSupplier(supplierId)
                .onSuccess { _feedbackMessage.tryEmit("Supplier deleted") }
                .onFailure { _feedbackMessage.tryEmit(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun saveCategory(name: String, description: String = "", onDone: (Boolean) -> Unit = {}) {
        if (!_activePermissions.value.canCreate) {
            _feedbackMessage.tryEmit("Permission denied")
            onDone(false)
            return
        }
        viewModelScope.launch {
            repository.saveCategory(name, description)
                .onSuccess {
                    _feedbackMessage.tryEmit("Category added")
                    onDone(true)
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.localizedMessage ?: "Failed to add category")
                    onDone(false)
                }
        }
    }

    fun saveProduct(product: Product, onDone: (Boolean) -> Unit = {}) {
        val allowed = if (product.id.isBlank()) _activePermissions.value.canCreate else _activePermissions.value.canEdit
        if (!allowed) {
            _feedbackMessage.tryEmit("Permission denied for this role")
            onDone(false)
            return
        }
        viewModelScope.launch {
            repository.saveProduct(product)
                .onSuccess {
                    _feedbackMessage.tryEmit(if (product.id.isBlank()) "Product added" else "Product updated")
                    onDone(true)
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.localizedMessage ?: "Unable to save product")
                    onDone(false)
                }
        }
    }

    fun deleteProduct(productId: String) {
        if (!_activePermissions.value.canDelete) {
            _feedbackMessage.tryEmit("Delete permission restricted to Admin")
            return
        }
        viewModelScope.launch {
            repository.deleteProduct(productId)
                .onSuccess { _feedbackMessage.tryEmit("Product removed") }
                .onFailure { _feedbackMessage.tryEmit(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun createSalesDocument(
        docType: SalesDocType,
        invoiceNumber: String,
        customer: Customer?,
        manualCustomerName: String,
        invoiceDateEpochMs: Long,
        dueDateEpochMs: Long,
        isInterState: Boolean,
        items: List<DraftLineItem>,
        paidAmountInput: Double,
        notes: String,
        onCreated: (String) -> Unit
    ) {
        if (!_activePermissions.value.canCreate) {
            _feedbackMessage.tryEmit("Permission denied")
            return
        }
        val summary = GstCalculator.calculate(items, isInterState)
        val paid = paidAmountInput.coerceIn(0.0, summary.grandTotal)
        val balanceDue = Formatters.round2((summary.grandTotal - paid).coerceAtLeast(0.0))
        val status = when {
            balanceDue <= 0.01 -> PaymentStatus.PAID
            paid > 0.0 -> PaymentStatus.PARTIAL
            else -> PaymentStatus.UNPAID
        }
        val inv = Invoice(
            docType = docType.name,
            invoiceNumber = invoiceNumber.ifBlank { nextInvoiceNumber(docType) },
            customerId = customer?.id ?: "",
            customerName = (customer?.name ?: manualCustomerName).ifBlank { "Walk-in Customer" },
            customerPhone = customer?.phone ?: "",
            customerGstin = customer?.gstNumber ?: "",
            customerAddress = customer?.address ?: "",
            customerState = customer?.state ?: (businessProfile.value?.state ?: ""),
            invoiceDateEpochMs = invoiceDateEpochMs,
            dueDateEpochMs = dueDateEpochMs,
            interState = isInterState,
            subtotal = summary.subtotal,
            totalDiscount = summary.totalDiscount,
            cgstTotal = summary.cgstTotal,
            sgstTotal = summary.sgstTotal,
            igstTotal = summary.igstTotal,
            roundOff = summary.roundOff,
            grandTotal = summary.grandTotal,
            paidAmount = Formatters.round2(paid),
            balanceDue = balanceDue,
            status = status.name,
            notes = notes,
            itemCount = items.size.toLong()
        )
        viewModelScope.launch {
            repository.createInvoice(inv, items, customer, products.value)
                .onSuccess { newId ->
                    _feedbackMessage.tryEmit("${docType.label} ${inv.invoiceNumber} saved")
                    onCreated(newId)
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.localizedMessage ?: "Failed to save ${docType.label}")
                }
        }
    }

    fun createPurchaseDocument(
        docType: PurchaseDocType,
        billNumber: String,
        supplier: Supplier?,
        manualSupplierName: String,
        billDateEpochMs: Long,
        dueDateEpochMs: Long,
        isInterState: Boolean,
        items: List<DraftLineItem>,
        paidAmountInput: Double,
        notes: String,
        onCreated: (String) -> Unit
    ) {
        if (!_activePermissions.value.canCreate) {
            _feedbackMessage.tryEmit("Permission denied")
            return
        }
        val summary = GstCalculator.calculate(items, isInterState)
        val paid = paidAmountInput.coerceIn(0.0, summary.grandTotal)
        val balanceDue = Formatters.round2((summary.grandTotal - paid).coerceAtLeast(0.0))
        val status = when {
            balanceDue <= 0.01 -> PaymentStatus.PAID
            paid > 0.0 -> PaymentStatus.PARTIAL
            else -> PaymentStatus.UNPAID
        }
        val purchase = Purchase(
            docType = docType.name,
            billNumber = billNumber.ifBlank { nextPurchaseNumber(docType) },
            supplierId = supplier?.id ?: "",
            supplierName = (supplier?.name ?: manualSupplierName).ifBlank { "Supplier" },
            supplierGstin = supplier?.gstNumber ?: "",
            billDateEpochMs = billDateEpochMs,
            dueDateEpochMs = dueDateEpochMs,
            interState = isInterState,
            subtotal = summary.subtotal,
            totalDiscount = summary.totalDiscount,
            cgstTotal = summary.cgstTotal,
            sgstTotal = summary.sgstTotal,
            igstTotal = summary.igstTotal,
            grandTotal = summary.grandTotal,
            paidAmount = Formatters.round2(paid),
            balanceDue = balanceDue,
            status = status.name,
            notes = notes,
            itemCount = items.size.toLong()
        )
        viewModelScope.launch {
            repository.createPurchase(purchase, items, supplier, products.value)
                .onSuccess { newId ->
                    _feedbackMessage.tryEmit("${docType.label} ${purchase.billNumber} saved")
                    onCreated(newId)
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.localizedMessage ?: "Failed to save ${docType.label}")
                }
        }
    }

    suspend fun loadInvoiceItems(invoiceId: String): List<InvoiceLineItem> =
        repository.getInvoiceItems(invoiceId).getOrElse { emptyList() }

    suspend fun loadPurchaseItems(purchaseId: String): List<PurchaseLineItem> =
        repository.getPurchaseItems(purchaseId).getOrElse { emptyList() }

    fun recordCustomerPayment(
        customer: Customer,
        amount: Double,
        mode: PaymentMode,
        notes: String,
        linkedInvoice: Invoice? = null,
        onDone: (Boolean) -> Unit = {}
    ) {
        if (!_activePermissions.value.canCreate) {
            _feedbackMessage.tryEmit("Permission denied")
            onDone(false)
            return
        }
        viewModelScope.launch {
            repository.recordPayment(
                partyType = PartyType.CUSTOMER,
                partyId = customer.id,
                partyName = customer.name,
                amount = amount,
                mode = mode,
                notes = notes,
                linkedInvoice = linkedInvoice,
                currentPartyBalance = customer.outstandingAmount
            ).onSuccess {
                _feedbackMessage.tryEmit("Payment of ${Formatters.formatInr(amount)} recorded")
                onDone(true)
            }.onFailure {
                _feedbackMessage.tryEmit(it.localizedMessage ?: "Payment failed")
                onDone(false)
            }
        }
    }

    fun recordSupplierPayment(
        supplier: Supplier,
        amount: Double,
        mode: PaymentMode,
        notes: String,
        linkedPurchase: Purchase? = null,
        onDone: (Boolean) -> Unit = {}
    ) {
        if (!_activePermissions.value.canCreate) {
            _feedbackMessage.tryEmit("Permission denied")
            onDone(false)
            return
        }
        viewModelScope.launch {
            repository.recordPayment(
                partyType = PartyType.SUPPLIER,
                partyId = supplier.id,
                partyName = supplier.name,
                amount = amount,
                mode = mode,
                notes = notes,
                linkedPurchase = linkedPurchase,
                currentPartyBalance = supplier.outstandingDues
            ).onSuccess {
                _feedbackMessage.tryEmit("Supplier payment recorded")
                onDone(true)
            }.onFailure {
                _feedbackMessage.tryEmit(it.localizedMessage ?: "Payment failed")
                onDone(false)
            }
        }
    }

    fun saveExpense(expense: Expense, onDone: (Boolean) -> Unit = {}) {
        if (!_activePermissions.value.canCreate) {
            _feedbackMessage.tryEmit("Permission denied")
            onDone(false)
            return
        }
        viewModelScope.launch {
            repository.saveExpense(expense)
                .onSuccess {
                    _feedbackMessage.tryEmit("Expense recorded")
                    onDone(true)
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.localizedMessage ?: "Unable to record expense")
                    onDone(false)
                }
        }
    }

    fun deleteExpense(expenseId: String) {
        if (!_activePermissions.value.canDelete) {
            _feedbackMessage.tryEmit("Delete restricted to Admin")
            return
        }
        viewModelScope.launch {
            repository.deleteExpense(expenseId)
                .onSuccess { _feedbackMessage.tryEmit("Expense deleted") }
        }
    }

    fun saveJournalEntry(entry: JournalEntry, onDone: (Boolean) -> Unit = {}) {
        if (!_activePermissions.value.canCreate) {
            _feedbackMessage.tryEmit("Permission denied")
            onDone(false)
            return
        }
        viewModelScope.launch {
            repository.saveJournalEntry(entry)
                .onSuccess {
                    _feedbackMessage.tryEmit("Journal entry posted")
                    onDone(true)
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.localizedMessage ?: "Failed to post entry")
                    onDone(false)
                }
        }
    }

    fun logReminder(reminder: PaymentReminder) {
        viewModelScope.launch {
            repository.logReminder(reminder)
                .onSuccess { _feedbackMessage.tryEmit("Reminder logged in history") }
        }
    }

    fun saveStaffUser(staff: StaffUser, onDone: (Boolean) -> Unit = {}) {
        if (_activePermissions.value.role != StaffRole.ADMIN) {
            _feedbackMessage.tryEmit("Only Admin can manage team users")
            onDone(false)
            return
        }
        viewModelScope.launch {
            repository.saveStaffUser(staff)
                .onSuccess {
                    _feedbackMessage.tryEmit("Team member saved")
                    onDone(true)
                }
                .onFailure {
                    _feedbackMessage.tryEmit(it.localizedMessage ?: "Failed to save team member")
                    onDone(false)
                }
        }
    }

    fun deleteStaffUser(staffId: String) {
        if (_activePermissions.value.role != StaffRole.ADMIN) {
            _feedbackMessage.tryEmit("Only Admin can remove team users")
            return
        }
        viewModelScope.launch {
            repository.deleteStaffUser(staffId)
                .onSuccess { _feedbackMessage.tryEmit("Staff user removed") }
        }
    }

    fun deleteInvoice(invoiceId: String) {
        if (!_activePermissions.value.canDelete) {
            _feedbackMessage.tryEmit("Delete restricted to Admin")
            return
        }
        viewModelScope.launch {
            repository.deleteInvoice(invoiceId)
                .onSuccess { _feedbackMessage.tryEmit("Document deleted") }
        }
    }

    fun deletePurchase(purchaseId: String) {
        if (!_activePermissions.value.canDelete) {
            _feedbackMessage.tryEmit("Delete restricted to Admin")
            return
        }
        viewModelScope.launch {
            repository.deletePurchase(purchaseId)
                .onSuccess { _feedbackMessage.tryEmit("Purchase deleted") }
        }
    }

    fun isSameDay(epochMs: Long, referenceMs: Long = System.currentTimeMillis()): Boolean {
        val c1 = Calendar.getInstance().apply { timeInMillis = epochMs }
        val c2 = Calendar.getInstance().apply { timeInMillis = referenceMs }
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
            c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
    }

    fun isSameMonth(epochMs: Long, referenceMs: Long = System.currentTimeMillis()): Boolean {
        val c1 = Calendar.getInstance().apply { timeInMillis = epochMs }
        val c2 = Calendar.getInstance().apply { timeInMillis = referenceMs }
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
            c1.get(Calendar.MONTH) == c2.get(Calendar.MONTH)
    }

    private companion object {
        const val TAG = "BillingVM"
    }
}
