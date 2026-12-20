package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.CurrencyFormatter
import com.example.domain.FinancialCalculator
import com.example.domain.OperationalSlaMetrics
import com.example.ui.components.EnterpriseLedgerRow
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular
import java.util.Locale
import kotlin.math.roundToLong

@Composable
internal fun OperationalSlaCard(
  sla: OperationalSlaMetrics,
  canViewProfitMargins: Boolean,
  isArabic: Boolean,
) {
  val sem = fixFlowSemanticColors()
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.testTag("reports_sla_card"),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (isArabic) "مؤشرات كفاءة الورشة والالتزام (SLA)" else "Workshop SLA & Turnaround Telemetry",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          maxLines = 2,
          modifier = Modifier.weight(1f),
        )
        Surface(
          color = if (sla.overdueCount == 0) sem.success.container else sem.danger.container,
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = if (sla.overdueCount == 0) {
              if (isArabic) "منضبط" else "On Schedule"
            } else {
              if (isArabic) "${sla.overdueCount} متأخر" else "${sla.overdueCount} Overdue"
            },
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = if (sla.overdueCount == 0) sem.success.content else sem.danger.content,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }

      EnterpriseLedgerRow(
        label = if (isArabic) "متوسط زمن التسليم" else "Average Turnaround",
        value = sla.averageTurnaroundHours?.let {
          String.format(Locale.US, "%.1f %s", it, if (isArabic) "ساعة" else "hrs")
        } ?: "—",
      )
      EnterpriseLedgerRow(
        label = if (isArabic) "نسبة الالتزام بالموعد" else "On-Time SLA Compliance",
        value = sla.slaOnTimePercent?.let { String.format(Locale.US, "%.0f%%", it) } ?: "—",
        valueColor = if ((sla.slaOnTimePercent ?: 100.0) >= 85.0) sem.success.content else sem.warning.content,
        bold = true,
      )
      EnterpriseLedgerRow(
        label = if (isArabic) "الأجهزة قيد التشغيل حالياً" else "Active Bench Queue",
        value = "${sla.activeBenchCount}",
      )
      if (canViewProfitMargins) {
        EnterpriseLedgerRow(
          label = if (isArabic) "هامش الربح الإجمالي الفعلي" else "Realized Gross Margin",
          value = String.format(Locale.US, "%.1f%%", sla.grossMarginPercent),
          valueColor = if (sla.grossMarginPercent >= 30.0) sem.teal.content else sem.warning.content,
          bold = true,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuoteProfitSimulatorCard(
  currencyCode: String,
  defaultTaxRatePercent: Double,
  isArabic: Boolean,
) {
  val sem = fixFlowSemanticColors()
  var wholesaleCostText by remember { mutableStateOf("80.00") }
  var markupPercentText by remember { mutableStateOf("40") }
  var laborText by remember { mutableStateOf("65.00") }
  var taxText by remember(defaultTaxRatePercent) { mutableStateOf(defaultTaxRatePercent.toString()) }

  val wholesaleCents = FinancialCalculator.parseMajorUnitsToCents(wholesaleCostText) ?: 0L
  val markupPct = (markupPercentText.trim().toDoubleOrNull() ?: 0.0).coerceIn(0.0, 500.0)
  val laborCents = FinancialCalculator.parseMajorUnitsToCents(laborText) ?: 0L
  val taxRate = (taxText.trim().toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)

  val retailPartCents = (wholesaleCents.toDouble() * (1.0 + markupPct / 100.0)).roundToLong()
  val breakdown = FinancialCalculator.calculateBreakdown(
    laborCents = laborCents,
    partsCents = retailPartCents,
    discountCents = 0L,
    taxRatePercent = taxRate,
  )
  val grossProfitCents = (breakdown.taxableAmountCents - wholesaleCents).coerceAtLeast(0L)
  val marginPct = if (breakdown.taxableAmountCents > 0L) {
    (grossProfitCents.toDouble() * 100.0) / breakdown.taxableAmountCents.toDouble()
  } else {
    0.0
  }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, sem.teal.accent.copy(alpha = 0.45f)),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.testTag("reports_margin_simulator_card"),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(
        text = if (isArabic) "حاسبة التسعير وهامش الربح الاحترافية" else "Quote Margin & Markup Simulator",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = wholesaleCostText,
          onValueChange = { wholesaleCostText = it },
          label = { Text(if (isArabic) "تكلفة القطعة (جملة)" else "Part Wholesale") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).testTag("sim_wholesale_input"),
        )
        OutlinedTextField(
          value = laborText,
          onValueChange = { laborText = it },
          label = { Text(if (isArabic) "أجرة الفني" else "Tech Labor") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).testTag("sim_labor_input"),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = markupPercentText,
          onValueChange = { markupPercentText = it },
          label = { Text(if (isArabic) "نسبة الربح %" else "Part Markup %") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).testTag("sim_markup_input"),
        )
        OutlinedTextField(
          value = taxText,
          onValueChange = { taxText = it },
          label = { Text(if (isArabic) "الضريبة %" else "Tax %") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).testTag("sim_tax_input"),
        )
      }

      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(25, 40, 60, 100).forEach { pct ->
          FilterChip(
            selected = kotlin.math.abs(markupPct - pct.toDouble()) < 0.1,
            onClick = { markupPercentText = pct.toString() },
            label = { Text("+$pct%") },
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      EnterpriseLedgerRow(
        label = if (isArabic) "سعر القطعة للعميل" else "Part Retail Price",
        value = CurrencyFormatter.format(retailPartCents, currencyCode, isArabic),
      )
      EnterpriseLedgerRow(
        label = if (isArabic) "صافي ربح الطلب (قبل الضريبة)" else "Net Job Profit (Ex-Tax)",
        value = "${CurrencyFormatter.format(grossProfitCents, currencyCode, isArabic)} (${String.format(Locale.US, "%.1f%%", marginPct)})",
        valueColor = sem.teal.content,
        bold = true,
      )
      EnterpriseLedgerRow(
        label = if (isArabic) "السعر النهائي للعميل (شامل الضريبة)" else "Final Customer Quote",
        value = CurrencyFormatter.format(breakdown.totalAmountCents, currencyCode, isArabic),
        valueColor = MaterialTheme.colorScheme.primary,
        bold = true,
      )
    }
  }
}
