package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SalesDocType(val label: String, val prefix: String) {
    SALE_INVOICE("Sales Invoice", "INV"),
    QUOTATION("Quotation", "QTN"),
    ESTIMATE("Estimate", "EST"),
    DELIVERY_CHALLAN("Delivery Challan", "DC"),
    SALE_RETURN("Sale Return", "SR"),
    CREDIT_NOTE("Credit Note", "CN");

    companion object {
        fun safeValueOf(raw: String?): SalesDocType =
            entries.firstOrNull { it.name == raw } ?: SALE_INVOICE
    }
}

enum class PurchaseDocType(val label: String, val prefix: String) {
    PURCHASE_BILL("Purchase Bill", "PB"),
    PURCHASE_ORDER("Purchase Order", "PO"),
    PURCHASE_RETURN("Purchase Return", "PR");

    companion object {
        fun safeValueOf(raw: String?): PurchaseDocType =
            entries.firstOrNull { it.name == raw } ?: PURCHASE_BILL
    }
}

enum class PaymentStatus(val label: String) {
    PAID("Paid"),
    PARTIAL("Partially Paid"),
    UNPAID("Unpaid");

    companion object {
        fun safeValueOf(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: UNPAID
    }
}

enum class PaymentMode(val label: String) {
    CASH("Cash"),
    UPI("UPI"),
    BANK("Bank Transfer"),
    CARD("Card"),
    CHEQUE("Cheque");

    companion object {
        fun safeValueOf(raw: String?): PaymentMode =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class PartyType(val label: String) {
    CUSTOMER("Customer"),
    SUPPLIER("Supplier");

    companion object {
        fun safeValueOf(raw: String?): PartyType =
            entries.firstOrNull { it.name == raw } ?: CUSTOMER
    }
}

enum class ReminderChannel(val label: String) {
    WHATSAPP("WhatsApp"),
    EMAIL("Email");

    companion object {
        fun safeValueOf(raw: String?): ReminderChannel =
            entries.firstOrNull { it.name == raw } ?: WHATSAPP
    }
}

enum class StaffRole(val label: String) {
    ADMIN("Admin"),
    MANAGER("Manager"),
    STAFF("Staff");

    companion object {
        fun safeValueOf(raw: String?): StaffRole =
            entries.firstOrNull { it.name == raw } ?: STAFF
    }
}

enum class InvoiceTemplate(val title: String, val subtitle: String) {
    CLASSIC("Classic", "Traditional bordered GST bill"),
    MODERN("Modern", "Red & orange gradient header"),
    GST_PROFESSIONAL("GST Professional", "Detailed HSN & tax summary"),
    THERMAL_RECEIPT("Thermal Receipt", "Compact 80mm POS receipt"),
    RETAIL_INVOICE("Retail Invoice", "Clean shop counter bill")
}

@Keep
@IgnoreExtraProperties
data class BusinessProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val companyName: String = "My Shop Enterprise",
    val businessType: String = "Retail & Wholesale",
    val gstNumber: String = "",
    val panNumber: String = "",
    val address: String = "",
    val state: String = "Maharashtra",
    val mobile: String = "",
    val email: String = "",
    val bankName: String = "",
    val accountNumber: String = "",
    val ifscCode: String = "",
    val upiId: String = "",
    val logoUri: String = "",
    val signatureUri: String = "",
    val upiQrUri: String = "",
    val termsAndConditions: String = "1. Goods once sold will not be taken back.\n2. Subject to local jurisdiction.",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val gstNumber: String = "",
    val address: String = "",
    val state: String = "Maharashtra",
    val creditLimit: Double = 0.0,
    val openingBalance: Double = 0.0,
    val outstandingAmount: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Supplier(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val gstNumber: String = "",
    val address: String = "",
    val state: String = "Maharashtra",
    val openingBalance: Double = 0.0,
    val outstandingDues: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Category(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val categoryName: String = "General",
    val sku: String = "",
    val barcode: String = "",
    val hsnCode: String = "",
    val unit: String = "PCS",
    val gstRate: Double = 18.0,
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val openingStock: Double = 0.0,
    val currentStock: Double = 0.0,
    val lowStockAlert: Double = 10.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isLowStock(): Boolean = currentStock <= lowStockAlert
}

@Keep
@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val docType: String = SalesDocType.SALE_INVOICE.name,
    val invoiceNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerGstin: String = "",
    val customerAddress: String = "",
    val customerState: String = "",
    val invoiceDateEpochMs: Long = System.currentTimeMillis(),
    val dueDateEpochMs: Long = System.currentTimeMillis(),
    val interState: Boolean = false,
    val subtotal: Double = 0.0,
    val totalDiscount: Double = 0.0,
    val cgstTotal: Double = 0.0,
    val sgstTotal: Double = 0.0,
    val igstTotal: Double = 0.0,
    val roundOff: Double = 0.0,
    val grandTotal: Double = 0.0,
    val paidAmount: Double = 0.0,
    val balanceDue: Double = 0.0,
    val status: String = PaymentStatus.UNPAID.name,
    val notes: String = "",
    val publicShareToken: String = "",
    val itemCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun docTypeEnum(): SalesDocType = SalesDocType.safeValueOf(docType)
    fun statusEnum(): PaymentStatus = PaymentStatus.safeValueOf(status)
}

@Keep
@IgnoreExtraProperties
data class InvoiceLineItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val itemName: String = "",
    val description: String = "",
    val hsnCode: String = "",
    val quantity: Double = 1.0,
    val unit: String = "PCS",
    val price: Double = 0.0,
    val discountPercent: Double = 0.0,
    val gstRate: Double = 18.0,
    val taxableAmount: Double = 0.0,
    val gstAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Purchase(
    @DocumentId val id: String = "",
    val userId: String = "",
    val docType: String = PurchaseDocType.PURCHASE_BILL.name,
    val billNumber: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val supplierGstin: String = "",
    val billDateEpochMs: Long = System.currentTimeMillis(),
    val dueDateEpochMs: Long = System.currentTimeMillis(),
    val interState: Boolean = false,
    val subtotal: Double = 0.0,
    val totalDiscount: Double = 0.0,
    val cgstTotal: Double = 0.0,
    val sgstTotal: Double = 0.0,
    val igstTotal: Double = 0.0,
    val grandTotal: Double = 0.0,
    val paidAmount: Double = 0.0,
    val balanceDue: Double = 0.0,
    val status: String = PaymentStatus.UNPAID.name,
    val notes: String = "",
    val itemCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun docTypeEnum(): PurchaseDocType = PurchaseDocType.safeValueOf(docType)
    fun statusEnum(): PaymentStatus = PaymentStatus.safeValueOf(status)
}

@Keep
@IgnoreExtraProperties
data class PurchaseLineItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val itemName: String = "",
    val hsnCode: String = "",
    val quantity: Double = 1.0,
    val unit: String = "PCS",
    val price: Double = 0.0,
    val discountPercent: Double = 0.0,
    val gstRate: Double = 18.0,
    val taxableAmount: Double = 0.0,
    val gstAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val partyType: String = PartyType.CUSTOMER.name,
    val partyId: String = "",
    val partyName: String = "",
    val referenceId: String = "",
    val referenceNumber: String = "",
    val amount: Double = 0.0,
    val mode: String = PaymentMode.UPI.name,
    val paymentDateEpochMs: Long = System.currentTimeMillis(),
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun partyTypeEnum(): PartyType = PartyType.safeValueOf(partyType)
    fun modeEnum(): PaymentMode = PaymentMode.safeValueOf(mode)
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "General",
    val amount: Double = 0.0,
    val paymentMode: String = PaymentMode.CASH.name,
    val expenseDateEpochMs: Long = System.currentTimeMillis(),
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun modeEnum(): PaymentMode = PaymentMode.safeValueOf(paymentMode)
}

@Keep
@IgnoreExtraProperties
data class JournalEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val voucherNumber: String = "",
    val debitAccount: String = "",
    val creditAccount: String = "",
    val amount: Double = 0.0,
    val entryDateEpochMs: Long = System.currentTimeMillis(),
    val narration: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentReminder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val invoiceId: String = "",
    val invoiceNumber: String = "",
    val amountDue: Double = 0.0,
    val channel: String = ReminderChannel.WHATSAPP.name,
    val message: String = "",
    val sentAtEpochMs: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun channelEnum(): ReminderChannel = ReminderChannel.safeValueOf(channel)
}

@Keep
@IgnoreExtraProperties
data class StaffUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = StaffRole.STAFF.name,
    val canView: Boolean = true,
    val canCreate: Boolean = true,
    val canEdit: Boolean = false,
    val canDelete: Boolean = false,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): StaffRole = StaffRole.safeValueOf(role)
}
