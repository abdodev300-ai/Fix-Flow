package com.example.domain

import com.example.data.local.ExpenseEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.RefundEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.RepairPartUsageEntity

enum class LedgerAccount(
  val code: String,
  val enName: String,
  val arName: String,
  val isDebitNormal: Boolean,
) {
  CASH_AND_BANK("1010", "Cash & Bank", "النقدية والبنك", true),
  ACCOUNTS_RECEIVABLE("1200", "Accounts Receivable", "ذمم العملاء", true),
  INVENTORY_ASSET("1400", "Spare Parts Inventory", "مخزون قطع الغيار", true),
  TAX_PAYABLE("2100", "Tax / VAT Payable", "ضريبة القيمة المضافة المستحقة", false),
  REPAIR_REVENUE("4000", "Repair Revenue", "إيرادات الصيانة", false),
  REFUNDS_CONTRA("4100", "Refunds & Allowances", "المرتجعات والتسويات", true),
  COST_OF_GOODS_SOLD("5000", "Parts Cost (COGS)", "تكلفة قطع الغيار", true),
  OPERATING_EXPENSES("6000", "Operating Expenses", "المصروفات التشغيلية", true);

  fun label(isArabic: Boolean): String = if (isArabic) arName else enName
}

data class JournalLine(
  val account: LedgerAccount,
  val debitCents: Long,
  val creditCents: Long,
  val memo: String,
) {
  init {
    require(debitCents >= 0L && creditCents >= 0L) { "Journal line amounts cannot be negative" }
    require(!(debitCents > 0L && creditCents > 0L)) { "Journal line cannot contain both debit and credit" }
  }
}

data class JournalEntry(
  val entryId: String,
  val reference: String,
  val timestampMillis: Long,
  val description: String,
  val lines: List<JournalLine>,
) {
  val totalDebitsCents: Long get() = lines.sumOf { it.debitCents }
  val totalCreditsCents: Long get() = lines.sumOf { it.creditCents }
  val isBalanced: Boolean get() = totalDebitsCents == totalCreditsCents
}

data class AccountBalanceRow(
  val account: LedgerAccount,
  val debitTotalCents: Long,
  val creditTotalCents: Long,
) {
  val netBalanceCents: Long
    get() = if (account.isDebitNormal) debitTotalCents - creditTotalCents else creditTotalCents - debitTotalCents
}

data class TrialBalance(
  val rows: List<AccountBalanceRow>,
  val totalDebitsCents: Long,
  val totalCreditsCents: Long,
  val entryCount: Int,
) {
  val discrepancyCents: Long get() = totalDebitsCents - totalCreditsCents
  val isBalanced: Boolean get() = discrepancyCents == 0L
}

object DoubleEntryLedger {

  fun buildJournal(
    orders: List<RepairOrderEntity>,
    partUsages: List<RepairPartUsageEntity>,
    payments: List<PaymentEntity>,
    refunds: List<RefundEntity>,
    expenses: List<ExpenseEntity>,
  ): List<JournalEntry> {
    val entries = ArrayList<JournalEntry>()

    for (order in orders) {
      if (order.status == RepairStatus.CANCELLED) continue
      val total = order.totalAmountCents.coerceAtLeast(0L)
      if (total == 0L) continue
      val tax = order.taxAmountCents.coerceIn(0L, total)
      val netRevenue = total - tax
      val lines = buildList {
        add(JournalLine(LedgerAccount.ACCOUNTS_RECEIVABLE, total, 0L, "Order ${order.orderNumber}"))
        if (netRevenue > 0L) {
          add(JournalLine(LedgerAccount.REPAIR_REVENUE, 0L, netRevenue, "Net service & parts"))
        }
        if (tax > 0L) {
          add(JournalLine(LedgerAccount.TAX_PAYABLE, 0L, tax, "Output VAT/Tax"))
        }
      }
      entries.add(
        JournalEntry(
          entryId = "JE-ORD-${order.id}",
          reference = order.orderNumber,
          timestampMillis = order.dateReceived,
          description = "Repair billing: ${order.orderNumber}",
          lines = lines,
        ),
      )
    }

    val ordersById = orders.associateBy { it.id }
    for (usage in partUsages) {
      val order = ordersById[usage.orderId]
      if (order != null && order.status == RepairStatus.CANCELLED) continue
      val cogs = (usage.unitPurchaseCostCents.coerceAtLeast(0L) * usage.quantity.coerceAtLeast(0))
      if (cogs <= 0L) continue
      entries.add(
        JournalEntry(
          entryId = "JE-COGS-${usage.id}",
          reference = order?.orderNumber ?: usage.orderId,
          timestampMillis = order?.updatedAt ?: 0L,
          description = "Part consumed: ${usage.partNameSnapshot} x${usage.quantity}",
          lines = listOf(
            JournalLine(LedgerAccount.COST_OF_GOODS_SOLD, cogs, 0L, usage.partNameSnapshot),
            JournalLine(LedgerAccount.INVENTORY_ASSET, 0L, cogs, usage.partNameSnapshot),
          ),
        ),
      )
    }

    for (payment in payments) {
      val amount = payment.amountCents
      if (amount <= 0L) continue
      val ref = ordersById[payment.orderId]?.orderNumber ?: payment.orderId
      entries.add(
        JournalEntry(
          entryId = "JE-PAY-${payment.id}",
          reference = ref,
          timestampMillis = payment.paidAt,
          description = "Payment (${payment.method.name})",
          lines = listOf(
            JournalLine(LedgerAccount.CASH_AND_BANK, amount, 0L, payment.method.name),
            JournalLine(LedgerAccount.ACCOUNTS_RECEIVABLE, 0L, amount, ref),
          ),
        ),
      )
    }

    for (refund in refunds) {
      val amount = refund.amountCents
      if (amount <= 0L) continue
      val ref = ordersById[refund.orderId]?.orderNumber ?: refund.orderId
      entries.add(
        JournalEntry(
          entryId = "JE-REF-${refund.id}",
          reference = ref,
          timestampMillis = refund.refundedAt,
          description = "Refund (${refund.method.name}): ${refund.reason.ifBlank { "Customer refund" }}",
          lines = listOf(
            JournalLine(LedgerAccount.REFUNDS_CONTRA, amount, 0L, refund.reason.ifBlank { ref }),
            JournalLine(LedgerAccount.CASH_AND_BANK, 0L, amount, refund.method.name),
          ),
        ),
      )
    }

    for (expense in expenses) {
      val amount = expense.amountCents
      if (amount <= 0L) continue
      entries.add(
        JournalEntry(
          entryId = "JE-EXP-${expense.id}",
          reference = expense.category.ifBlank { "EXP" },
          timestampMillis = expense.date,
          description = "Expense: ${expense.title}",
          lines = listOf(
            JournalLine(LedgerAccount.OPERATING_EXPENSES, amount, 0L, expense.title),
            JournalLine(LedgerAccount.CASH_AND_BANK, 0L, amount, expense.category),
          ),
        ),
      )
    }

    return entries.sortedWith(compareByDescending<JournalEntry> { it.timestampMillis }.thenBy { it.entryId })
  }

  fun computeTrialBalance(journal: List<JournalEntry>): TrialBalance {
    val debits = EnumMapHelper.zeroMap()
    val credits = EnumMapHelper.zeroMap()
    for (entry in journal) {
      for (line in entry.lines) {
        debits[line.account] = (debits[line.account] ?: 0L) + line.debitCents
        credits[line.account] = (credits[line.account] ?: 0L) + line.creditCents
      }
    }
    val rows = LedgerAccount.entries.map { acc ->
      AccountBalanceRow(
        account = acc,
        debitTotalCents = debits[acc] ?: 0L,
        creditTotalCents = credits[acc] ?: 0L,
      )
    }
    return TrialBalance(
      rows = rows,
      totalDebitsCents = rows.sumOf { it.debitTotalCents },
      totalCreditsCents = rows.sumOf { it.creditTotalCents },
      entryCount = journal.size,
    )
  }

  fun exportJournalCsv(journal: List<JournalEntry>, currencyCode: String): String {
    val sb = StringBuilder()
    sb.appendLine("entry_id,reference,timestamp_ms,account_code,account_name,debit_cents,credit_cents,currency,memo")
    for (entry in journal) {
      for (line in entry.lines) {
        sb.append(escapeCsv(entry.entryId)).append(',')
        sb.append(escapeCsv(entry.reference)).append(',')
        sb.append(entry.timestampMillis).append(',')
        sb.append(line.account.code).append(',')
        sb.append(escapeCsv(line.account.enName)).append(',')
        sb.append(line.debitCents).append(',')
        sb.append(line.creditCents).append(',')
        sb.append(escapeCsv(currencyCode)).append(',')
        sb.appendLine(escapeCsv(line.memo))
      }
    }
    return sb.toString()
  }

  private fun escapeCsv(raw: String): String {
    val neutralized = if (raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
      "'$raw"
    } else {
      raw
    }
    return "\"${neutralized.replace("\"", "\"\"")}\""
  }

  private object EnumMapHelper {
    fun zeroMap(): MutableMap<LedgerAccount, Long> =
      LedgerAccount.entries.associateWith { 0L }.toMutableMap()
  }
}
