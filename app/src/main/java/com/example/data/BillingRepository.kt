package com.example.data

import android.content.Context
import com.example.R
import com.example.util.DraftLineItem
import com.example.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class BillingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private fun <T> observeCollection(
        uid: String,
        collectionName: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        val path = "users/$uid/$collectionName"
        emitAll(
            userRoot(uid).collection(collectionName)
                .snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBusinessProfile(uid: String): Flow<BusinessProfile?> = flow {
        val path = "users/$uid/business_profile/default"
        emitAll(
            userRoot(uid).collection("business_profile").document("default")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            BusinessProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeCustomers(uid: String) = observeCollection(uid, "customers", Customer::class.java)
    fun observeSuppliers(uid: String) = observeCollection(uid, "suppliers", Supplier::class.java)
    fun observeCategories(uid: String) = observeCollection(uid, "categories", Category::class.java)
    fun observeProducts(uid: String) = observeCollection(uid, "products", Product::class.java)
    fun observeInvoices(uid: String) = observeCollection(uid, "invoices", Invoice::class.java)
    fun observePurchases(uid: String) = observeCollection(uid, "purchases", Purchase::class.java)
    fun observePayments(uid: String) = observeCollection(uid, "payments", PaymentRecord::class.java)
    fun observeExpenses(uid: String) = observeCollection(uid, "expenses", Expense::class.java)
    fun observeJournalEntries(uid: String) = observeCollection(uid, "journal_entries", JournalEntry::class.java)
    fun observeReminders(uid: String) = observeCollection(uid, "reminders", PaymentReminder::class.java)
    fun observeStaffUsers(uid: String) = observeCollection(uid, "staff_users", StaffUser::class.java)

    suspend fun getInvoiceItems(invoiceId: String): Result<List<InvoiceLineItem>> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/invoices/$invoiceId/items"
        return try {
            val snap = userRoot(uid).collection("invoices").document(invoiceId)
                .collection("items").get().await()
            val items = snap.toObjects(
                InvoiceLineItem::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedBy { it.sortOrder }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun getPurchaseItems(purchaseId: String): Result<List<PurchaseLineItem>> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/purchases/$purchaseId/items"
        return try {
            val snap = userRoot(uid).collection("purchases").document(purchaseId)
                .collection("items").get().await()
            val items = snap.toObjects(
                PurchaseLineItem::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedBy { it.sortOrder }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    // --- Business Profile ---
    suspend fun saveBusinessProfile(profile: BusinessProfile): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/business_profile/default"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("business_profile").document("default")
            docPath = docRef.path
            val existing = docRef.get().await()
            val cleanName = profile.companyName.trim().ifBlank { "My Shop Enterprise" }.take(120)
            val cleanType = profile.businessType.trim().ifBlank { "Retail & Wholesale" }.take(60)
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "companyName" to cleanName,
                        "businessType" to cleanType,
                        "gstNumber" to profile.gstNumber.trim().uppercase().take(20),
                        "panNumber" to profile.panNumber.trim().uppercase().take(16),
                        "address" to profile.address.trim().take(300),
                        "state" to profile.state.trim().take(60),
                        "mobile" to profile.mobile.trim().take(25),
                        "email" to profile.email.trim().take(120),
                        "bankName" to profile.bankName.trim().take(100),
                        "accountNumber" to profile.accountNumber.trim().take(40),
                        "ifscCode" to profile.ifscCode.trim().uppercase().take(20),
                        "upiId" to profile.upiId.trim().take(80),
                        "logoUri" to profile.logoUri.take(500),
                        "signatureUri" to profile.signatureUri.take(500),
                        "upiQrUri" to profile.upiQrUri.take(500),
                        "termsAndConditions" to profile.termsAndConditions.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "companyName" to cleanName,
                    "businessType" to cleanType,
                    "gstNumber" to profile.gstNumber.trim().uppercase().take(20),
                    "panNumber" to profile.panNumber.trim().uppercase().take(16),
                    "address" to profile.address.trim().take(300),
                    "state" to profile.state.trim().take(60),
                    "mobile" to profile.mobile.trim().take(25),
                    "email" to profile.email.trim().take(120),
                    "bankName" to profile.bankName.trim().take(100),
                    "accountNumber" to profile.accountNumber.trim().take(40),
                    "ifscCode" to profile.ifscCode.trim().uppercase().take(20),
                    "upiId" to profile.upiId.trim().take(80),
                    "logoUri" to profile.logoUri.take(500),
                    "signatureUri" to profile.signatureUri.take(500),
                    "upiQrUri" to profile.upiQrUri.take(500),
                    "termsAndConditions" to profile.termsAndConditions.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Customer CRUD ---
    suspend fun saveCustomer(customer: Customer): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/customers"
        return try {
            val uid = requireUserId()
            val isUpdate = customer.id.isNotBlank()
            val docRef = if (isUpdate) {
                userRoot(uid).collection("customers").document(customer.id)
            } else {
                userRoot(uid).collection("customers").document()
            }
            docPath = docRef.path
            val name = customer.name.trim().take(120)
            require(name.isNotEmpty()) { "Customer name is required" }
            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "name" to name,
                        "phone" to customer.phone.trim().take(25),
                        "email" to customer.email.trim().take(120),
                        "gstNumber" to customer.gstNumber.trim().uppercase().take(20),
                        "address" to customer.address.trim().take(300),
                        "state" to customer.state.trim().take(60),
                        "creditLimit" to customer.creditLimit.coerceAtLeast(0.0),
                        "openingBalance" to customer.openingBalance,
                        "outstandingAmount" to customer.outstandingAmount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to name,
                        "phone" to customer.phone.trim().take(25),
                        "email" to customer.email.trim().take(120),
                        "gstNumber" to customer.gstNumber.trim().uppercase().take(20),
                        "address" to customer.address.trim().take(300),
                        "state" to customer.state.trim().take(60),
                        "creditLimit" to customer.creditLimit.coerceAtLeast(0.0),
                        "openingBalance" to customer.openingBalance,
                        "outstandingAmount" to customer.openingBalance,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomer(customerId: String): Result<Unit> =
        deleteDoc("customers", customerId)

    // --- Supplier CRUD ---
    suspend fun saveSupplier(supplier: Supplier): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/suppliers"
        return try {
            val uid = requireUserId()
            val isUpdate = supplier.id.isNotBlank()
            val docRef = if (isUpdate) {
                userRoot(uid).collection("suppliers").document(supplier.id)
            } else {
                userRoot(uid).collection("suppliers").document()
            }
            docPath = docRef.path
            val name = supplier.name.trim().take(120)
            require(name.isNotEmpty()) { "Supplier name is required" }
            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "name" to name,
                        "phone" to supplier.phone.trim().take(25),
                        "email" to supplier.email.trim().take(120),
                        "gstNumber" to supplier.gstNumber.trim().uppercase().take(20),
                        "address" to supplier.address.trim().take(300),
                        "state" to supplier.state.trim().take(60),
                        "openingBalance" to supplier.openingBalance,
                        "outstandingDues" to supplier.outstandingDues,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to name,
                        "phone" to supplier.phone.trim().take(25),
                        "email" to supplier.email.trim().take(120),
                        "gstNumber" to supplier.gstNumber.trim().uppercase().take(20),
                        "address" to supplier.address.trim().take(300),
                        "state" to supplier.state.trim().take(60),
                        "openingBalance" to supplier.openingBalance,
                        "outstandingDues" to supplier.openingBalance,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSupplier(supplierId: String): Result<Unit> =
        deleteDoc("suppliers", supplierId)

    // --- Categories & Products ---
    suspend fun saveCategory(name: String, description: String = ""): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/categories"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Category name is required" }
            val docRef = userRoot(uid).collection("categories").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "description" to description.trim().take(240),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveProduct(product: Product): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products"
        return try {
            val uid = requireUserId()
            val isUpdate = product.id.isNotBlank()
            val docRef = if (isUpdate) {
                userRoot(uid).collection("products").document(product.id)
            } else {
                userRoot(uid).collection("products").document()
            }
            docPath = docRef.path
            val name = product.name.trim().take(140)
            require(name.isNotEmpty()) { "Product name is required" }
            val cat = product.categoryName.trim().ifBlank { "General" }.take(80)
            val unit = product.unit.trim().ifBlank { "PCS" }.take(24)
            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "name" to name,
                        "categoryName" to cat,
                        "sku" to product.sku.trim().take(60),
                        "barcode" to product.barcode.trim().take(60),
                        "hsnCode" to product.hsnCode.trim().take(20),
                        "unit" to unit,
                        "gstRate" to product.gstRate.coerceIn(0.0, 40.0),
                        "purchasePrice" to product.purchasePrice.coerceAtLeast(0.0),
                        "sellingPrice" to product.sellingPrice.coerceAtLeast(0.0),
                        "openingStock" to product.openingStock,
                        "currentStock" to product.currentStock,
                        "lowStockAlert" to product.lowStockAlert.coerceAtLeast(0.0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to name,
                        "categoryName" to cat,
                        "sku" to product.sku.trim().take(60),
                        "barcode" to product.barcode.trim().take(60),
                        "hsnCode" to product.hsnCode.trim().take(20),
                        "unit" to unit,
                        "gstRate" to product.gstRate.coerceIn(0.0, 40.0),
                        "purchasePrice" to product.purchasePrice.coerceAtLeast(0.0),
                        "sellingPrice" to product.sellingPrice.coerceAtLeast(0.0),
                        "openingStock" to product.openingStock,
                        "currentStock" to product.openingStock,
                        "lowStockAlert" to product.lowStockAlert.coerceAtLeast(0.0),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> =
        deleteDoc("products", productId)

    // --- Create Sales Invoice / Quotation / Estimate / Challan / Return / Credit Note ---
    suspend fun createInvoice(
        invoice: Invoice,
        items: List<DraftLineItem>,
        currentCustomer: Customer?,
        inventoryProducts: List<Product>
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/invoices"
        return try {
            val uid = requireUserId()
            require(items.isNotEmpty()) { "Add at least one item row" }
            val invRef = userRoot(uid).collection("invoices").document()
            docPath = invRef.path
            val shareToken = invoice.publicShareToken.ifBlank {
                UUID.randomUUID().toString().replace("-", "").take(16)
            }
            val batch = db.batch()
            val invPayload = mapOf(
                "userId" to uid,
                "docType" to invoice.docType,
                "invoiceNumber" to invoice.invoiceNumber.trim().take(40),
                "customerId" to invoice.customerId.take(128),
                "customerName" to invoice.customerName.trim().take(120),
                "customerPhone" to invoice.customerPhone.trim().take(25),
                "customerGstin" to invoice.customerGstin.trim().uppercase().take(20),
                "customerAddress" to invoice.customerAddress.trim().take(300),
                "customerState" to invoice.customerState.trim().take(60),
                "invoiceDateEpochMs" to invoice.invoiceDateEpochMs,
                "dueDateEpochMs" to invoice.dueDateEpochMs,
                "interState" to invoice.interState,
                "subtotal" to invoice.subtotal.coerceAtLeast(0.0),
                "totalDiscount" to invoice.totalDiscount.coerceAtLeast(0.0),
                "cgstTotal" to invoice.cgstTotal.coerceAtLeast(0.0),
                "sgstTotal" to invoice.sgstTotal.coerceAtLeast(0.0),
                "igstTotal" to invoice.igstTotal.coerceAtLeast(0.0),
                "roundOff" to invoice.roundOff,
                "grandTotal" to invoice.grandTotal.coerceAtLeast(0.0),
                "paidAmount" to invoice.paidAmount.coerceAtLeast(0.0),
                "balanceDue" to invoice.balanceDue.coerceAtLeast(0.0),
                "status" to invoice.status,
                "notes" to invoice.notes.trim().take(500),
                "publicShareToken" to shareToken,
                "itemCount" to items.size,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(invRef, invPayload)

            items.forEachIndexed { index, draft ->
                val itemRef = invRef.collection("items").document()
                batch.set(
                    itemRef,
                    mapOf(
                        "userId" to uid,
                        "productId" to draft.productId.take(128),
                        "itemName" to draft.itemName.trim().take(140),
                        "description" to draft.description.trim().take(240),
                        "hsnCode" to draft.hsnCode.trim().take(20),
                        "quantity" to draft.quantity.coerceAtLeast(0.01),
                        "unit" to draft.unit.trim().ifBlank { "PCS" }.take(24),
                        "price" to draft.price.coerceAtLeast(0.0),
                        "discountPercent" to draft.discountPercent.coerceIn(0.0, 100.0),
                        "gstRate" to draft.gstRate.coerceIn(0.0, 40.0),
                        "taxableAmount" to draft.taxableAmount.coerceAtLeast(0.0),
                        "gstAmount" to draft.gstAmount.coerceAtLeast(0.0),
                        "totalAmount" to draft.totalAmount.coerceAtLeast(0.0),
                        "sortOrder" to index,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val docType = invoice.docTypeEnum()
            val affectsLedgerAndStock = docType == SalesDocType.SALE_INVOICE ||
                docType == SalesDocType.SALE_RETURN ||
                docType == SalesDocType.CREDIT_NOTE

            if (affectsLedgerAndStock) {
                if (currentCustomer != null && currentCustomer.id.isNotBlank()) {
                    val delta = if (docType == SalesDocType.SALE_INVOICE) {
                        invoice.balanceDue
                    } else {
                        -invoice.grandTotal
                    }
                    val updatedOutstanding = Formatters.round2(
                        (currentCustomer.outstandingAmount + delta).coerceAtLeast(0.0)
                    )
                    batch.update(
                        userRoot(uid).collection("customers").document(currentCustomer.id),
                        mapOf(
                            "outstandingAmount" to updatedOutstanding,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                // Adjust stock for tracked products
                val stockMultiplier = when (docType) {
                    SalesDocType.SALE_INVOICE -> -1.0
                    SalesDocType.SALE_RETURN, SalesDocType.CREDIT_NOTE -> 1.0
                    else -> 0.0
                }
                if (stockMultiplier != 0.0) {
                    val productDeltas = mutableMapOf<String, Double>()
                    items.filter { it.productId.isNotBlank() }.forEach { item ->
                        productDeltas[item.productId] =
                            (productDeltas[item.productId] ?: 0.0) + (item.quantity * stockMultiplier)
                    }
                    productDeltas.forEach { (prodId, qtyDelta) ->
                        val product = inventoryProducts.firstOrNull { it.id == prodId }
                        if (product != null) {
                            val nextStock = Formatters.round2(product.currentStock + qtyDelta)
                            batch.update(
                                userRoot(uid).collection("products").document(prodId),
                                mapOf(
                                    "currentStock" to nextStock,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                }
            }

            batch.commit().await()
            Result.success(invRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Create Purchase Bill / Order / Return ---
    suspend fun createPurchase(
        purchase: Purchase,
        items: List<DraftLineItem>,
        currentSupplier: Supplier?,
        inventoryProducts: List<Product>
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/purchases"
        return try {
            val uid = requireUserId()
            require(items.isNotEmpty()) { "Add at least one item row" }
            val purRef = userRoot(uid).collection("purchases").document()
            docPath = purRef.path
            val batch = db.batch()
            batch.set(
                purRef,
                mapOf(
                    "userId" to uid,
                    "docType" to purchase.docType,
                    "billNumber" to purchase.billNumber.trim().take(40),
                    "supplierId" to purchase.supplierId.take(128),
                    "supplierName" to purchase.supplierName.trim().take(120),
                    "supplierGstin" to purchase.supplierGstin.trim().uppercase().take(20),
                    "billDateEpochMs" to purchase.billDateEpochMs,
                    "dueDateEpochMs" to purchase.dueDateEpochMs,
                    "interState" to purchase.interState,
                    "subtotal" to purchase.subtotal.coerceAtLeast(0.0),
                    "totalDiscount" to purchase.totalDiscount.coerceAtLeast(0.0),
                    "cgstTotal" to purchase.cgstTotal.coerceAtLeast(0.0),
                    "sgstTotal" to purchase.sgstTotal.coerceAtLeast(0.0),
                    "igstTotal" to purchase.igstTotal.coerceAtLeast(0.0),
                    "grandTotal" to purchase.grandTotal.coerceAtLeast(0.0),
                    "paidAmount" to purchase.paidAmount.coerceAtLeast(0.0),
                    "balanceDue" to purchase.balanceDue.coerceAtLeast(0.0),
                    "status" to purchase.status,
                    "notes" to purchase.notes.trim().take(500),
                    "itemCount" to items.size,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            items.forEachIndexed { index, draft ->
                val itemRef = purRef.collection("items").document()
                batch.set(
                    itemRef,
                    mapOf(
                        "userId" to uid,
                        "productId" to draft.productId.take(128),
                        "itemName" to draft.itemName.trim().take(140),
                        "hsnCode" to draft.hsnCode.trim().take(20),
                        "quantity" to draft.quantity.coerceAtLeast(0.01),
                        "unit" to draft.unit.trim().ifBlank { "PCS" }.take(24),
                        "price" to draft.price.coerceAtLeast(0.0),
                        "discountPercent" to draft.discountPercent.coerceIn(0.0, 100.0),
                        "gstRate" to draft.gstRate.coerceIn(0.0, 40.0),
                        "taxableAmount" to draft.taxableAmount.coerceAtLeast(0.0),
                        "gstAmount" to draft.gstAmount.coerceAtLeast(0.0),
                        "totalAmount" to draft.totalAmount.coerceAtLeast(0.0),
                        "sortOrder" to index,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val docType = purchase.docTypeEnum()
            if (docType != PurchaseDocType.PURCHASE_ORDER) {
                if (currentSupplier != null && currentSupplier.id.isNotBlank()) {
                    val delta = if (docType == PurchaseDocType.PURCHASE_BILL) {
                        purchase.balanceDue
                    } else {
                        -purchase.grandTotal
                    }
                    val nextDues = Formatters.round2(
                        (currentSupplier.outstandingDues + delta).coerceAtLeast(0.0)
                    )
                    batch.update(
                        userRoot(uid).collection("suppliers").document(currentSupplier.id),
                        mapOf(
                            "outstandingDues" to nextDues,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val stockMult = if (docType == PurchaseDocType.PURCHASE_BILL) 1.0 else -1.0
                val productDeltas = mutableMapOf<String, Double>()
                items.filter { it.productId.isNotBlank() }.forEach { item ->
                    productDeltas[item.productId] =
                        (productDeltas[item.productId] ?: 0.0) + (item.quantity * stockMult)
                }
                productDeltas.forEach { (prodId, qtyDelta) ->
                    val product = inventoryProducts.firstOrNull { it.id == prodId }
                    if (product != null) {
                        batch.update(
                            userRoot(uid).collection("products").document(prodId),
                            mapOf(
                                "currentStock" to Formatters.round2(product.currentStock + qtyDelta),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }

            batch.commit().await()
            Result.success(purRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Record Payment & Update Invoice/Customer or Purchase/Supplier ---
    suspend fun recordPayment(
        partyType: PartyType,
        partyId: String,
        partyName: String,
        amount: Double,
        mode: PaymentMode,
        notes: String,
        linkedInvoice: Invoice? = null,
        linkedPurchase: Purchase? = null,
        currentPartyBalance: Double
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/payments"
        return try {
            val uid = requireUserId()
            require(amount > 0.0) { "Payment amount must be greater than zero" }
            val payRef = userRoot(uid).collection("payments").document()
            docPath = payRef.path
            val batch = db.batch()
            val refId = linkedInvoice?.id ?: linkedPurchase?.id ?: ""
            val refNum = linkedInvoice?.invoiceNumber ?: linkedPurchase?.billNumber ?: ""

            batch.set(
                payRef,
                mapOf(
                    "userId" to uid,
                    "partyType" to partyType.name,
                    "partyId" to partyId,
                    "partyName" to partyName.trim().take(120),
                    "referenceId" to refId,
                    "referenceNumber" to refNum,
                    "amount" to Formatters.round2(amount),
                    "mode" to mode.name,
                    "paymentDateEpochMs" to System.currentTimeMillis(),
                    "notes" to notes.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (partyType == PartyType.CUSTOMER) {
                val nextOut = Formatters.round2((currentPartyBalance - amount).coerceAtLeast(0.0))
                batch.update(
                    userRoot(uid).collection("customers").document(partyId),
                    mapOf("outstandingAmount" to nextOut, "updatedAt" to FieldValue.serverTimestamp())
                )
                if (linkedInvoice != null && linkedInvoice.id.isNotBlank()) {
                    val newPaid = Formatters.round2((linkedInvoice.paidAmount + amount).coerceAtMost(linkedInvoice.grandTotal))
                    val newBal = Formatters.round2((linkedInvoice.grandTotal - newPaid).coerceAtLeast(0.0))
                    val newStatus = when {
                        newBal <= 0.01 -> PaymentStatus.PAID.name
                        newPaid > 0.0 -> PaymentStatus.PARTIAL.name
                        else -> PaymentStatus.UNPAID.name
                    }
                    batch.update(
                        userRoot(uid).collection("invoices").document(linkedInvoice.id),
                        mapOf(
                            "paidAmount" to newPaid,
                            "balanceDue" to newBal,
                            "status" to newStatus,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            } else {
                val nextDue = Formatters.round2((currentPartyBalance - amount).coerceAtLeast(0.0))
                batch.update(
                    userRoot(uid).collection("suppliers").document(partyId),
                    mapOf("outstandingDues" to nextDue, "updatedAt" to FieldValue.serverTimestamp())
                )
                if (linkedPurchase != null && linkedPurchase.id.isNotBlank()) {
                    val newPaid = Formatters.round2((linkedPurchase.paidAmount + amount).coerceAtMost(linkedPurchase.grandTotal))
                    val newBal = Formatters.round2((linkedPurchase.grandTotal - newPaid).coerceAtLeast(0.0))
                    val newStatus = when {
                        newBal <= 0.01 -> PaymentStatus.PAID.name
                        newPaid > 0.0 -> PaymentStatus.PARTIAL.name
                        else -> PaymentStatus.UNPAID.name
                    }
                    batch.update(
                        userRoot(uid).collection("purchases").document(linkedPurchase.id),
                        mapOf(
                            "paidAmount" to newPaid,
                            "balanceDue" to newBal,
                            "status" to newStatus,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Expenses ---
    suspend fun saveExpense(expense: Expense): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses"
        return try {
            val uid = requireUserId()
            val title = expense.title.trim().take(120)
            require(title.isNotEmpty()) { "Expense title is required" }
            require(expense.amount > 0.0) { "Amount must be greater than zero" }
            val docRef = userRoot(uid).collection("expenses").document()
            docPath = docRef.path
            val safeMode = if (expense.paymentMode == PaymentMode.CHEQUE.name) PaymentMode.BANK.name else expense.paymentMode
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to title,
                    "category" to expense.category.trim().ifBlank { "General" }.take(60),
                    "amount" to Formatters.round2(expense.amount),
                    "paymentMode" to safeMode,
                    "expenseDateEpochMs" to expense.expenseDateEpochMs,
                    "notes" to expense.notes.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(expenseId: String): Result<Unit> = deleteDoc("expenses", expenseId)

    // --- Journal Entries ---
    suspend fun saveJournalEntry(entry: JournalEntry): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/journal_entries"
        return try {
            val uid = requireUserId()
            require(entry.amount > 0.0) { "Journal amount must be positive" }
            val docRef = userRoot(uid).collection("journal_entries").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "voucherNumber" to entry.voucherNumber.trim().take(40),
                    "debitAccount" to entry.debitAccount.trim().take(80),
                    "creditAccount" to entry.creditAccount.trim().take(80),
                    "amount" to Formatters.round2(entry.amount),
                    "entryDateEpochMs" to entry.entryDateEpochMs,
                    "narration" to entry.narration.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Payment Reminders ---
    suspend fun logReminder(reminder: PaymentReminder): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reminders"
        return try {
            val uid = requireUserId()
            val docRef = userRoot(uid).collection("reminders").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "customerId" to reminder.customerId,
                    "customerName" to reminder.customerName.trim().take(120),
                    "customerPhone" to reminder.customerPhone.trim().take(25),
                    "invoiceId" to reminder.invoiceId,
                    "invoiceNumber" to reminder.invoiceNumber.trim().take(40),
                    "amountDue" to reminder.amountDue.coerceAtLeast(0.0),
                    "channel" to reminder.channel,
                    "message" to reminder.message.trim().take(600),
                    "sentAtEpochMs" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Staff Users & RBAC ---
    suspend fun saveStaffUser(staff: StaffUser): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/staff_users"
        return try {
            val uid = requireUserId()
            val isUpdate = staff.id.isNotBlank()
            val docRef = if (isUpdate) {
                userRoot(uid).collection("staff_users").document(staff.id)
            } else {
                userRoot(uid).collection("staff_users").document()
            }
            docPath = docRef.path
            val name = staff.name.trim().take(120)
            require(name.isNotEmpty()) { "Staff name is required" }
            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "name" to name,
                        "email" to staff.email.trim().take(120),
                        "phone" to staff.phone.trim().take(25),
                        "role" to staff.role,
                        "canView" to staff.canView,
                        "canCreate" to staff.canCreate,
                        "canEdit" to staff.canEdit,
                        "canDelete" to staff.canDelete,
                        "active" to staff.active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to name,
                        "email" to staff.email.trim().take(120),
                        "phone" to staff.phone.trim().take(25),
                        "role" to staff.role,
                        "canView" to staff.canView,
                        "canCreate" to staff.canCreate,
                        "canEdit" to staff.canEdit,
                        "canDelete" to staff.canDelete,
                        "active" to staff.active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStaffUser(staffId: String): Result<Unit> = deleteDoc("staff_users", staffId)

    suspend fun deleteInvoice(invoiceId: String): Result<Unit> = deleteDoc("invoices", invoiceId)
    suspend fun deletePurchase(purchaseId: String): Result<Unit> = deleteDoc("purchases", purchaseId)

    private suspend fun deleteDoc(collection: String, docId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/$collection/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Document ID required" }
            val ref = userRoot(uid).collection(collection).document(docId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
