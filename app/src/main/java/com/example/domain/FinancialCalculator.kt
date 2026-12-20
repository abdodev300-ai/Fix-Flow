package com.example.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong

data class FinancialBreakdown(
  val laborCents: Long,
  val partsCents: Long,
  val subtotalCents: Long,
  val discountCents: Long,
  val taxableAmountCents: Long,
  val taxRatePercent: Double,
  val taxAmountCents: Long,
  val totalAmountCents: Long,
)

object FinancialCalculator {

  fun calculateBreakdown(
    laborCents: Long,
    partsCents: Long,
    discountCents: Long,
    taxRatePercent: Double,
  ): FinancialBreakdown {
    val safeLabor = max(0L, laborCents)
    val safeParts = max(0L, partsCents)
    val subtotal = safeLabor + safeParts
    val safeDiscount = discountCents.coerceIn(0L, subtotal)
    val taxable = subtotal - safeDiscount
    val safeRate = taxRatePercent.coerceIn(0.0, 100.0)
    val taxAmount = (taxable.toDouble() * (safeRate / 100.0)).roundToLong()
    val total = taxable + taxAmount
    return FinancialBreakdown(
      laborCents = safeLabor,
      partsCents = safeParts,
      subtotalCents = subtotal,
      discountCents = safeDiscount,
      taxableAmountCents = taxable,
      taxRatePercent = safeRate,
      taxAmountCents = taxAmount,
      totalAmountCents = total,
    )
  }

  fun calculatePaymentStatus(
    totalAmountCents: Long,
    recordedPaymentsCents: Long,
  ): PaymentStatus {
    val safeTotal = max(0L, totalAmountCents)
    val safePaid = max(0L, recordedPaymentsCents)
    return when {
      safePaid <= 0L -> PaymentStatus.UNPAID
      safeTotal > 0L && safePaid >= safeTotal -> PaymentStatus.PAID
      else -> PaymentStatus.PARTIALLY_PAID
    }
  }

  fun calculateRemainingBalance(
    totalAmountCents: Long,
    recordedPaymentsCents: Long,
  ): Long = max(0L, max(0L, totalAmountCents) - max(0L, recordedPaymentsCents))

  fun parseMajorUnitsToCents(input: String): Long? {
    val normalized = input.trim().replace(",", "")
    if (normalized.isEmpty()) return 0L
    val value = normalized.toDoubleOrNull() ?: return null
    if (value.isNaN() || value.isInfinite() || value < 0.0) return null
    return (value * 100.0).roundToLong()
  }

  fun centsToEditableString(cents: Long): String {
    val safe = max(0L, cents)
    val major = safe / 100L
    val minor = safe % 100L
    return String.format(Locale.US, "%d.%02d", major, minor)
  }
}

object CurrencyFormatter {
  private val usSymbols = DecimalFormatSymbols(Locale.US)

  fun format(
    cents: Long,
    currencyCode: String,
    isArabic: Boolean = false,
  ): String {
    val currency = SupportedCurrency.fromCode(currencyCode)
    val isNegative = cents < 0L
    val absCents = kotlin.math.abs(cents)
    val majorValue = absCents / 100.0
    val formatter = DecimalFormat("#,##0.00", usSymbols)
    val numberPart = formatter.format(majorValue)
    val symbol = if (isArabic) currency.arSymbol else currency.enSymbol
    val prefix = if (isNegative) "-" else ""
    val useArabicSuffix = isArabic && (currency == SupportedCurrency.EGP || currency == SupportedCurrency.SAR || currency == SupportedCurrency.AED)
    return if (useArabicSuffix) {
      "$prefix$numberPart ${currency.arSymbol.trim()}"
    } else {
      "$prefix$symbol$numberPart"
    }
  }
}
