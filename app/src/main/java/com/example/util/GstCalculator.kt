package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object Formatters {
    private val indianLocale = Locale("en", "IN")
    private val currencyFormat: NumberFormat = NumberFormat.getCurrencyInstance(indianLocale).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = 2
    }
    private val compactCurrencyFormat: NumberFormat = NumberFormat.getCurrencyInstance(indianLocale).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }
    private val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
    private val shortDateFormat = SimpleDateFormat("dd/MM/yy", Locale.ENGLISH)
    private val monthYearFormat = SimpleDateFormat("MMM yyyy", Locale.ENGLISH)

    fun formatInr(amount: Double): String = currencyFormat.format(amount)

    fun formatInrCompact(amount: Double): String {
        return when {
            amount >= 1_00_00_000 -> String.format(indianLocale, "₹%.2fCr", amount / 1_00_00_000.0)
            amount >= 1_00_000 -> String.format(indianLocale, "₹%.2fL", amount / 1_00_000.0)
            else -> compactCurrencyFormat.format(amount)
        }
    }

    fun formatDate(epochMs: Long): String = dateFormat.format(Date(epochMs))
    fun formatShortDate(epochMs: Long): String = shortDateFormat.format(Date(epochMs))
    fun formatMonthYear(epochMs: Long): String = monthYearFormat.format(Date(epochMs))

    fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    fun formatQty(qty: Double): String =
        if (qty % 1.0 == 0.0) qty.toLong().toString() else String.format(Locale.ENGLISH, "%.2f", qty)
}

data class DraftLineItem(
    val localKey: String,
    val productId: String = "",
    val itemName: String = "",
    val description: String = "",
    val hsnCode: String = "",
    val quantity: Double = 1.0,
    val unit: String = "PCS",
    val price: Double = 0.0,
    val discountPercent: Double = 0.0,
    val gstRate: Double = 18.0
) {
    val grossAmount: Double get() = Formatters.round2(quantity * price)
    val discountAmount: Double get() = Formatters.round2(grossAmount * (discountPercent.coerceIn(0.0, 100.0) / 100.0))
    val taxableAmount: Double get() = Formatters.round2((grossAmount - discountAmount).coerceAtLeast(0.0))
    val gstAmount: Double get() = Formatters.round2(taxableAmount * (gstRate.coerceIn(0.0, 40.0) / 100.0))
    val totalAmount: Double get() = Formatters.round2(taxableAmount + gstAmount)
}

data class GstCalculationSummary(
    val subtotal: Double,
    val totalDiscount: Double,
    val taxableTotal: Double,
    val cgstTotal: Double,
    val sgstTotal: Double,
    val igstTotal: Double,
    val roundOff: Double,
    val grandTotal: Double
)

object GstCalculator {
    val indianStates = listOf(
        "Andhra Pradesh", "Assam", "Bihar", "Chhattisgarh", "Delhi", "Goa",
        "Gujarat", "Haryana", "Himachal Pradesh", "Jharkhand", "Karnataka",
        "Kerala", "Madhya Pradesh", "Maharashtra", "Odisha", "Punjab",
        "Rajasthan", "Tamil Nadu", "Telangana", "Uttar Pradesh", "Uttarakhand",
        "West Bengal"
    )

    val gstSlabs = listOf(0.0, 5.0, 12.0, 18.0, 28.0)

    val units = listOf("PCS", "NOS", "KG", "G", "LTR", "ML", "BOX", "PKT", "MTR", "SET", "DOZ")

    fun calculate(items: List<DraftLineItem>, isInterState: Boolean): GstCalculationSummary {
        val subtotal = Formatters.round2(items.sumOf { it.grossAmount })
        val totalDiscount = Formatters.round2(items.sumOf { it.discountAmount })
        val taxableTotal = Formatters.round2(items.sumOf { it.taxableAmount })
        val totalGst = Formatters.round2(items.sumOf { it.gstAmount })

        val cgst = if (isInterState) 0.0 else Formatters.round2(totalGst / 2.0)
        val sgst = if (isInterState) 0.0 else Formatters.round2(totalGst - cgst)
        val igst = if (isInterState) totalGst else 0.0

        val exactTotal = taxableTotal + cgst + sgst + igst
        val roundedTotal = exactTotal.roundToLong().toDouble()
        val roundOff = Formatters.round2(roundedTotal - exactTotal)

        return GstCalculationSummary(
            subtotal = subtotal,
            totalDiscount = totalDiscount,
            taxableTotal = taxableTotal,
            cgstTotal = cgst,
            sgstTotal = sgst,
            igstTotal = igst,
            roundOff = roundOff,
            grandTotal = roundedTotal
        )
    }
}
