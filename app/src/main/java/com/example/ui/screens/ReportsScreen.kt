package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.CurrencyFormatter
import com.example.domain.DeviceCategory
import com.example.domain.FinancialCalculator
import com.example.domain.RepairStatus
import com.example.domain.ReportCalculator
import com.example.domain.ReportDateRange
import com.example.i18n.LocalAppStrings
import com.example.security.FixFlowPermission
import com.example.security.RbacPolicy
import com.example.ui.FixFlowUiState
import com.example.ui.components.DateFormats
import com.example.ui.components.EnterpriseAlertStrip
import com.example.ui.components.EnterpriseLedgerRow
import com.example.ui.components.EnterprisePageHeader
import com.example.ui.components.KpiMetricCard
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular

@Composable
fun ReportsScreen(
  state: FixFlowUiState,
  isWideLayout: Boolean,
  onAddExpense: (title: String, category: String, amountCents: Long, note: String, onDone: () -> Unit) -> Unit,
  onDeleteExpense: (String) -> Unit,
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  val isArabic = state.settings.languageCode == "ar"
  val currency = state.settings.currencyCode

  var selectedRange by remember { mutableStateOf(ReportDateRange.THIS_MONTH) }
  var showAddExpenseDialog by remember { mutableStateOf(false) }

  val rangeStartMillis = remember(selectedRange) {
    ReportCalculator.rangeStartMillis(selectedRange)
  }

  val ordersInRange = remember(state.orders, rangeStartMillis) {
    state.orders.filter { it.status != RepairStatus.CANCELLED && it.dateReceived >= rangeStartMillis }
  }
  val expensesInRange = remember(state.expenses, rangeStartMillis) {
    state.expenses.filter { it.date >= rangeStartMillis }
  }

  val canViewProfitMargins = remember(state.activeSession) {
    RbacPolicy.hasPermission(state.activeSession, FixFlowPermission.VIEW_PROFIT_MARGINS)
  }

  val summary = remember(
    state.orders,
    state.partUsages,
    state.payments,
    state.refunds,
    state.expenses,
    state.inventoryItems,
    rangeStartMillis,
  ) {
    ReportCalculator.calculateSummary(
      orders = state.orders,
      partUsages = state.partUsages,
      payments = state.payments,
      expenses = state.expenses,
      inventoryItems = state.inventoryItems,
      rangeStartMillis = rangeStartMillis,
      refunds = state.refunds,
    )
  }
  val slaMetrics = remember(state.orders, summary) {
    ReportCalculator.calculateOperationsMetrics(state.orders, summary)
  }

  val billedRevenueCents = summary.billedRevenueCents
  val paymentsReceivedCents = summary.paymentsReceivedCents
  val outstandingBalancesCents = summary.outstandingBalancesCents
  val completedRepairs = summary.completedRepairsCount
  val estimatedGrossProfitCents = summary.estimatedGrossProfitCents
  val totalExpensesCents = summary.totalExpensesCents
  val netOperatingEstimateCents = summary.netOperatingEstimateCents
  val inventoryCostValueCents = summary.inventoryCostValueCents
  val inventoryRetailValueCents = summary.inventoryRetailValueCents

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("reports_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      EnterprisePageHeader(
        title = strings.reportsTitle,
        actionContent = {
          OutlinedButton(
            onClick = { showAddExpenseDialog = true },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("add_expense_button"),
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(strings.addExpense)
          }
        },
      )
    }

    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val options = listOf(
          ReportDateRange.LAST_7_DAYS to strings.dateRange7Days,
          ReportDateRange.LAST_30_DAYS to strings.dateRange30Days,
          ReportDateRange.THIS_MONTH to strings.dateRangeMonth,
          ReportDateRange.ALL_TIME to strings.dateRangeAll,
        )
        items(options) { (range, label) ->
          FilterChip(
            selected = selectedRange == range,
            onClick = { selectedRange = range },
            label = { Text(label) },
          )
        }
      }
    }

    item {
      EnterpriseAlertStrip(
        icon = Icons.Default.Info,
        text = strings.profitDisclaimer,
        token = sem.info,
      )
    }

    if (!canViewProfitMargins) {
      item {
        EnterpriseAlertStrip(
          icon = Icons.Default.Info,
          text = strings.profitMarginsRestricted,
          token = sem.warning,
          modifier = Modifier.testTag("profit_margins_restricted_notice"),
        )
      }
    }

    item {
      val kpis = buildList {
        add(Triple(strings.billedRevenue, CurrencyFormatter.format(billedRevenueCents, currency, isArabic), Icons.Default.Receipt to sem.info.accent))
        add(Triple(strings.paymentsReceived, CurrencyFormatter.format(paymentsReceivedCents, currency, isArabic), Icons.Default.AttachMoney to sem.success.accent))
        add(Triple(strings.outstandingBalances, CurrencyFormatter.format(outstandingBalancesCents, currency, isArabic), Icons.Default.AccountBalanceWallet to sem.warning.accent))
        if (canViewProfitMargins) {
          add(Triple(strings.estimatedGrossProfit, CurrencyFormatter.format(estimatedGrossProfitCents, currency, isArabic), Icons.AutoMirrored.Filled.TrendingUp to sem.teal.accent))
        }
        add(Triple(strings.shopExpenses, CurrencyFormatter.format(totalExpensesCents, currency, isArabic), Icons.Default.Receipt to sem.danger.accent))
        if (canViewProfitMargins) {
          add(Triple(strings.netOperatingEstimate, CurrencyFormatter.format(netOperatingEstimateCents, currency, isArabic), Icons.AutoMirrored.Filled.TrendingUp to if (netOperatingEstimateCents >= 0L) sem.success.accent else sem.danger.accent))
        }
        add(Triple(strings.completedRepairsCount, "$completedRepairs", Icons.Default.DoneAll to sem.success.accent))
        add(Triple(strings.inventoryCostValue, CurrencyFormatter.format(inventoryCostValueCents, currency, isArabic), Icons.Default.Inventory to sem.indigo.accent))
      }
      val cols = if (isWideLayout) 4 else 2
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        kpis.chunked(cols).forEach { row ->
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { (title, value, iconPair) ->
              KpiMetricCard(
                title = title,
                value = value,
                icon = iconPair.first,
                accentColor = iconPair.second,
                modifier = Modifier.weight(1f),
              )
            }
            repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
          }
        }
      }
    }

    item {
      OperationalSlaCard(
        sla = slaMetrics,
        canViewProfitMargins = canViewProfitMargins,
        isArabic = isArabic,
      )
    }

    if (canViewProfitMargins) {
      item {
        QuoteProfitSimulatorCard(
          currencyCode = currency,
          defaultTaxRatePercent = if (state.settings.taxEnabledByDefault) state.settings.defaultTaxRatePercent else 0.0,
          isArabic = isArabic,
        )
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(strings.inventoryTitle, style = MaterialTheme.typography.titleMedium)
          EnterpriseLedgerRow(
            label = strings.inventoryCostValue,
            value = CurrencyFormatter.format(inventoryCostValueCents, currency, isArabic),
          )
          EnterpriseLedgerRow(
            label = strings.inventoryRetailValue,
            value = CurrencyFormatter.format(inventoryRetailValueCents, currency, isArabic),
            bold = true,
            valueColor = sem.teal.content,
          )
        }
      }
    }

    item {
      val monthlyBuckets = remember(state.orders, state.payments, state.refunds) {
        ReportCalculator.calculateMonthlyBuckets(
          orders = state.orders,
          payments = state.payments,
          refunds = state.refunds,
        )
      }
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, sem.cardBorder),
        shape = MaterialTheme.shapes.medium,
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(strings.revenueByMonth, style = MaterialTheme.typography.titleMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Box(Modifier.size(8.dp).clip(CircleShape).background(sem.info.accent))
              Text(strings.billedRevenue, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Box(Modifier.size(8.dp).clip(CircleShape).background(sem.teal.accent))
              Text(strings.paymentsReceived, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
          com.example.ui.components.SmoothRevenueAreaChart(
            buckets = monthlyBuckets,
            currencyCode = currency,
            isArabic = isArabic,
            chartHeight = 148.dp,
          )
        }
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(strings.repairCategoriesBreakdown, style = MaterialTheme.typography.titleMedium)
          val grouped = ordersInRange.groupBy { it.deviceCategory }
          val total = ordersInRange.size.coerceAtLeast(1)
          if (grouped.isEmpty()) {
            Text(strings.noSearchResults, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          } else {
            grouped.forEach { (catKey, list) ->
              val catLabel = DeviceCategory.entries.firstOrNull { it.name == catKey }?.label(isArabic) ?: catKey
              val catRev = list.sumOf { it.totalAmountCents }
              Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text("$catLabel (${list.size})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                  Text(
                    CurrencyFormatter.format(catRev, currency, isArabic),
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    fontWeight = FontWeight.SemiBold,
                  )
                }
                LinearProgressIndicator(
                  progress = { list.size.toFloat() / total.toFloat() },
                  modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                  color = sem.teal.accent,
                  trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
              }
            }
          }
        }
      }
    }

    if (expensesInRange.isNotEmpty()) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.medium,
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(strings.shopExpenses, style = MaterialTheme.typography.titleMedium)
            expensesInRange.forEach { exp ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(exp.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                  Text("${exp.category} • ${DateFormats.formatShort(exp.date)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                  CurrencyFormatter.format(exp.amountCents, currency, isArabic),
                  style = MaterialTheme.typography.bodyMedium.tabular(),
                  color = sem.danger.content,
                  fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = { onDeleteExpense(exp.id) }) {
                  Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = sem.danger.content, modifier = Modifier.size(18.dp))
                }
              }
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
          }
        }
      }
    }
  }

  if (showAddExpenseDialog) {
    var title by remember { mutableStateOf("") }
    var category by remember(isArabic) { mutableStateOf(if (isArabic) "تشغيل" else "Operations") }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
      onDismissRequest = { showAddExpenseDialog = false },
      title = { Text(strings.addExpense) },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = title,
            onValueChange = { title = it; error = null },
            label = { Text(strings.expenseTitle) },
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("expense_title_input"),
          )
          OutlinedTextField(
            value = category,
            onValueChange = { category = it },
            label = { Text(strings.category) },
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it; error = null },
            label = { Text(strings.expenseAmount) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("expense_amount_input"),
          )
          OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text(strings.customerNotes) },
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val cents = FinancialCalculator.parseMajorUnitsToCents(amountText)
            if (title.trim().isEmpty()) {
              error = strings.requiredFieldError
            } else if (cents == null || cents <= 0L) {
              error = strings.invalidNumberError
            } else {
              onAddExpense(title, category, cents, note) { showAddExpenseDialog = false }
            }
          },
          modifier = Modifier.testTag("save_expense_button"),
        ) { Text(strings.save) }
      },
      dismissButton = {
        TextButton(onClick = { showAddExpenseDialog = false }) { Text(strings.cancel) }
      },
    )
  }
}
