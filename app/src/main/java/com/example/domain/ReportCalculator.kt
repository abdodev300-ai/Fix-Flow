package com.example.domain

import com.example.data.local.ExpenseEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.RefundEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.RepairPartUsageEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class ReportSummary(
  val billedRevenueCents: Long,
  val paymentsReceivedCents: Long,
  val outstandingBalancesCents: Long,
  val completedRepairsCount: Int,
  val partsPurchaseCostCents: Long,
  val estimatedGrossProfitCents: Long,
  val totalExpensesCents: Long,
  val netOperatingEstimateCents: Long,
  val inventoryCostValueCents: Long,
  val inventoryRetailValueCents: Long,
)

data class MonthlyBucket(
  val label: String,
  val year: Int,
  val month: Int,
  val billedRevenueCents: Long,
  val collectedPaymentsCents: Long,
)

data class OperationalSlaMetrics(
  val averageTurnaroundHours: Double?,
  val slaOnTimePercent: Double?,
  val activeBenchCount: Int,
  val overdueCount: Int,
  val grossMarginPercent: Double,
)

object ReportCalculator {

  fun rangeStartMillis(range: ReportDateRange, nowMillis: Long = System.currentTimeMillis()): Long {
    return when (range) {
      ReportDateRange.LAST_7_DAYS -> nowMillis - 7 * 86_400_000L
      ReportDateRange.LAST_30_DAYS -> nowMillis - 30 * 86_400_000L
      ReportDateRange.THIS_MONTH -> Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }.timeInMillis
      ReportDateRange.ALL_TIME -> 0L
    }
  }

  fun calculateSummary(
    orders: List<RepairOrderEntity>,
    partUsages: List<RepairPartUsageEntity>,
    payments: List<PaymentEntity>,
    expenses: List<ExpenseEntity>,
    inventoryItems: List<InventoryItemEntity>,
    rangeStartMillis: Long,
    refunds: List<RefundEntity> = emptyList(),
  ): ReportSummary {
    val ordersInRange = orders.filter { it.status != RepairStatus.CANCELLED && it.dateReceived >= rangeStartMillis }
    val paymentsInRange = payments.filter { it.paidAt >= rangeStartMillis }
    val refundsInRange = refunds.filter { it.refundedAt >= rangeStartMillis }
    val expensesInRange = expenses.filter { it.date >= rangeStartMillis }

    val billedRevenueCents = ordersInRange.sumOf { it.totalAmountCents }
    val paymentsReceivedCents = paymentsInRange.sumOf { it.amountCents } - refundsInRange.sumOf { it.amountCents }
    val outstandingBalancesCents = orders
      .filter { it.status != RepairStatus.CANCELLED }
      .sumOf { it.remainingBalanceCents }
    val completedRepairsCount = ordersInRange.count { it.status == RepairStatus.DELIVERED }

    val orderIdsInRange = ordersInRange.map { it.id }.toSet()
    val partsPurchaseCostCents = partUsages
      .filter { it.orderId in orderIdsInRange }
      .sumOf { it.unitPurchaseCostCents * it.quantity }
    val estimatedGrossProfitCents = billedRevenueCents - partsPurchaseCostCents
    val totalExpensesCents = expensesInRange.sumOf { it.amountCents }
    val netOperatingEstimateCents = estimatedGrossProfitCents - totalExpensesCents

    val inventoryCostValueCents = inventoryItems.sumOf { it.purchaseCostCents * it.quantityAvailable.coerceAtLeast(0) }
    val inventoryRetailValueCents = inventoryItems.sumOf { it.sellingPriceCents * it.quantityAvailable.coerceAtLeast(0) }

    return ReportSummary(
      billedRevenueCents = billedRevenueCents,
      paymentsReceivedCents = paymentsReceivedCents,
      outstandingBalancesCents = outstandingBalancesCents,
      completedRepairsCount = completedRepairsCount,
      partsPurchaseCostCents = partsPurchaseCostCents,
      estimatedGrossProfitCents = estimatedGrossProfitCents,
      totalExpensesCents = totalExpensesCents,
      netOperatingEstimateCents = netOperatingEstimateCents,
      inventoryCostValueCents = inventoryCostValueCents,
      inventoryRetailValueCents = inventoryRetailValueCents,
    )
  }

  fun calculateMonthlyBuckets(
    orders: List<RepairOrderEntity>,
    payments: List<PaymentEntity>,
    monthCount: Int = 6,
    nowMillis: Long = System.currentTimeMillis(),
    refunds: List<RefundEntity> = emptyList(),
  ): List<MonthlyBucket> {
    val monthFormat = SimpleDateFormat("MMM yy", Locale.US)
    val anchor = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val specs = (0 until monthCount).reversed().map { offset ->
      val c = (anchor.clone() as Calendar).apply { add(Calendar.MONTH, -offset) }
      Triple(monthFormat.format(c.time), c.get(Calendar.YEAR), c.get(Calendar.MONTH))
    }
    val tmp = Calendar.getInstance()
    fun matches(ts: Long, year: Int, month: Int): Boolean {
      tmp.timeInMillis = ts
      return tmp.get(Calendar.YEAR) == year && tmp.get(Calendar.MONTH) == month
    }
    return specs.map { (label, year, month) ->
      val rev = orders
        .filter { it.status != RepairStatus.CANCELLED && matches(it.dateReceived, year, month) }
        .sumOf { it.totalAmountCents }
      val col = payments
        .filter { matches(it.paidAt, year, month) }
        .sumOf { it.amountCents } - refunds
        .filter { matches(it.refundedAt, year, month) }
        .sumOf { it.amountCents }
      MonthlyBucket(
        label = label,
        year = year,
        month = month,
        billedRevenueCents = rev,
        collectedPaymentsCents = col,
      )
    }
  }

  fun calculateOperationsMetrics(
    orders: List<RepairOrderEntity>,
    summary: ReportSummary,
    nowMillis: Long = System.currentTimeMillis(),
  ): OperationalSlaMetrics {
    val delivered = orders.filter { it.status == RepairStatus.DELIVERED }
    val turnaroundsHours = delivered.mapNotNull { order ->
      val end = order.actualDeliveryDate ?: return@mapNotNull null
      if (end >= order.dateReceived) (end - order.dateReceived) / 3_600_000.0 else null
    }
    val avgTurnaround = if (turnaroundsHours.isEmpty()) null else turnaroundsHours.average()

    val slaTracked = delivered.mapNotNull { order ->
      order.expectedCompletionDate?.let { expected -> (order.actualDeliveryDate ?: order.updatedAt) <= expected }
    }
    val onTimePct = if (slaTracked.isEmpty()) {
      null
    } else {
      val onTimeCount = slaTracked.count { it }
      (onTimeCount * 100.0) / slaTracked.size.toDouble()
    }

    val activeBench = orders.count { it.status.isActiveWorkshopJob }
    val overdue = orders.count {
      !it.status.isTerminal &&
        it.status != RepairStatus.READY_FOR_PICKUP &&
        it.expectedCompletionDate != null &&
        it.expectedCompletionDate < nowMillis
    }
    val grossMarginPct = if (summary.billedRevenueCents > 0L) {
      (summary.estimatedGrossProfitCents.toDouble() * 100.0) / summary.billedRevenueCents.toDouble()
    } else {
      0.0
    }

    return OperationalSlaMetrics(
      averageTurnaroundHours = avgTurnaround,
      slaOnTimePercent = onTimePct,
      activeBenchCount = activeBench,
      overdueCount = overdue,
      grossMarginPercent = grossMarginPct,
    )
  }
}
