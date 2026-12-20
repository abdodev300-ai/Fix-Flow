package com.example

import com.example.data.backup.BackupManager
import com.example.data.local.ExpenseEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.RepairPartUsageEntity
import com.example.domain.CurrencyFormatter
import com.example.domain.FinancialCalculator
import com.example.domain.PaymentMethod
import com.example.domain.PaymentStatus
import com.example.domain.RepairStatus
import com.example.domain.ReportCalculator
import com.example.domain.ReportDateRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class FinancialCalculatorTest {

  @Test
  fun `calculateBreakdown computes subtotal, clamped discount, tax, and total accurately`() {
    val breakdown = FinancialCalculator.calculateBreakdown(
      laborCents = 5000L,
      partsCents = 12000L,
      discountCents = 2000L,
      taxRatePercent = 14.0,
    )
    assertEquals(17000L, breakdown.subtotalCents)
    assertEquals(2000L, breakdown.discountCents)
    assertEquals(15000L, breakdown.taxableAmountCents)
    assertEquals(2100L, breakdown.taxAmountCents)
    assertEquals(17100L, breakdown.totalAmountCents)
  }

  @Test
  fun `calculateBreakdown clamps discount so total never goes negative`() {
    val breakdown = FinancialCalculator.calculateBreakdown(
      laborCents = 3000L,
      partsCents = 0L,
      discountCents = 9999L,
      taxRatePercent = 10.0,
    )
    assertEquals(3000L, breakdown.discountCents)
    assertEquals(0L, breakdown.taxableAmountCents)
    assertEquals(0L, breakdown.totalAmountCents)
  }

  @Test
  fun `payment status is never PAID unless recorded payments cover total`() {
    assertEquals(PaymentStatus.UNPAID, FinancialCalculator.calculatePaymentStatus(10000L, 0L))
    assertEquals(PaymentStatus.PARTIALLY_PAID, FinancialCalculator.calculatePaymentStatus(10000L, 9999L))
    assertEquals(PaymentStatus.PAID, FinancialCalculator.calculatePaymentStatus(10000L, 10000L))
    assertEquals(PaymentStatus.PAID, FinancialCalculator.calculatePaymentStatus(10000L, 12000L))
    assertEquals(PaymentStatus.UNPAID, FinancialCalculator.calculatePaymentStatus(0L, 0L))
  }

  @Test
  fun `parseMajorUnitsToCents rejects negative and invalid values`() {
    assertEquals(12550L, FinancialCalculator.parseMajorUnitsToCents("125.50"))
    assertEquals(0L, FinancialCalculator.parseMajorUnitsToCents(""))
    assertNull(FinancialCalculator.parseMajorUnitsToCents("-10.00"))
    assertNull(FinancialCalculator.parseMajorUnitsToCents("abc"))
  }

  @Test
  fun `CurrencyFormatter formats USD, EUR, GBP, EGP in English and Arabic`() {
    assertEquals("$150.00", CurrencyFormatter.format(15000L, "USD", isArabic = false))
    assertEquals("€150.00", CurrencyFormatter.format(15000L, "EUR", isArabic = false))
    assertEquals("£150.00", CurrencyFormatter.format(15000L, "GBP", isArabic = false))
    assertEquals("EGP 150.00", CurrencyFormatter.format(15000L, "EGP", isArabic = false))
    assertEquals("150.00 ج.م", CurrencyFormatter.format(15000L, "EGP", isArabic = true))
  }

  @Test
  fun `escapeCsv neutralizes spreadsheet formula triggers while escaping quotes`() {
    assertEquals("\"'=CMD|'/C calc'!A0\"", BackupManager.escapeCsv("=CMD|'/C calc'!A0"))
    assertEquals("\"'+SUM(1,2)\"", BackupManager.escapeCsv("+SUM(1,2)"))
    assertEquals("\"'-1+1\"", BackupManager.escapeCsv("-1+1"))
    assertEquals("\"'@SUM(1)\"", BackupManager.escapeCsv("@SUM(1)"))
    assertEquals("\"' =1+1\"", BackupManager.escapeCsv(" =1+1"))
    assertEquals("\"Normal \"\"Quoted\"\" Note\"", BackupManager.escapeCsv("Normal \"Quoted\" Note"))
  }

  @Test
  fun `ReportCalculator isolates monthly buckets by both year and month and computes net profit`() {
    val dec2026 = Calendar.getInstance().apply {
      set(2026, Calendar.DECEMBER, 10, 12, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val dec2025 = Calendar.getInstance().apply {
      set(2025, Calendar.DECEMBER, 10, 12, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val order2026 = RepairOrderEntity(
      id = "o-2026",
      orderNumber = "FF-2026-0001",
      customerId = "c-1",
      customerNameSnapshot = "Ali",
      deviceCategory = "PHONE",
      deviceManufacturer = "Apple",
      deviceModel = "iPhone 15",
      reportedProblem = "Screen",
      totalAmountCents = 30000L,
      amountPaidCents = 20000L,
      remainingBalanceCents = 10000L,
      dateReceived = dec2026,
      status = RepairStatus.DELIVERED,
    )
    val order2025 = order2026.copy(
      id = "o-2025",
      orderNumber = "FF-2025-0001",
      totalAmountCents = 99000L,
      amountPaidCents = 99000L,
      remainingBalanceCents = 0L,
      dateReceived = dec2025,
    )
    val cancelledOrder = order2026.copy(
      id = "o-cancel",
      orderNumber = "FF-2026-0002",
      status = RepairStatus.CANCELLED,
      totalAmountCents = 50000L,
      remainingBalanceCents = 50000L,
    )

    val buckets = ReportCalculator.calculateMonthlyBuckets(
      orders = listOf(order2026, order2025, cancelledOrder),
      payments = listOf(
        PaymentEntity("p1", "o-2026", null, 20000L, PaymentMethod.CASH, "", dec2026),
        PaymentEntity("p2", "o-2025", null, 99000L, PaymentMethod.CASH, "", dec2025),
      ),
      monthCount = 6,
      nowMillis = dec2026,
    )

    val dec2026Bucket = buckets.last()
    assertEquals(2026, dec2026Bucket.year)
    assertEquals(Calendar.DECEMBER, dec2026Bucket.month)
    assertEquals(30000L, dec2026Bucket.billedRevenueCents)
    assertEquals(20000L, dec2026Bucket.collectedPaymentsCents)

    val summary = ReportCalculator.calculateSummary(
      orders = listOf(order2026, cancelledOrder),
      partUsages = listOf(
        RepairPartUsageEntity("u1", "o-2026", "part1", "OLED", "SKU1", 1, 12000L, 18000L, dec2026),
      ),
      payments = listOf(PaymentEntity("p1", "o-2026", null, 20000L, PaymentMethod.CASH, "", dec2026)),
      expenses = listOf(ExpenseEntity("e1", "Rent", "Shop", 5000L, dec2026)),
      inventoryItems = listOf(
        InventoryItemEntity("part1", "OLED", "Screens", "SKU1", 3, 1, 12000L, 18000L),
      ),
      rangeStartMillis = ReportCalculator.rangeStartMillis(ReportDateRange.THIS_MONTH, dec2026),
    )

    assertEquals(30000L, summary.billedRevenueCents)
    assertEquals(20000L, summary.paymentsReceivedCents)
    assertEquals(10000L, summary.outstandingBalancesCents)
    assertEquals(1, summary.completedRepairsCount)
    assertEquals(18000L, summary.estimatedGrossProfitCents) // 30000 - 12000
    assertEquals(5000L, summary.totalExpensesCents)
    assertEquals(13000L, summary.netOperatingEstimateCents) // 18000 - 5000
    assertEquals(36000L, summary.inventoryCostValueCents)
    assertEquals(54000L, summary.inventoryRetailValueCents)
    assertFalse(buckets.any { it.billedRevenueCents == 99000L })
  }
}
