package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ai.OrderAiDiagnosis
import com.example.ai.OrderAiState
import com.example.data.local.InventoryItemEntity
import com.example.data.ora.OraAiEvidenceContext
import com.example.domain.CurrencyFormatter
import com.example.domain.FinancialCalculator
import com.example.domain.HandoverVerificationStatus
import com.example.domain.IntakeCheckItem
import com.example.domain.LiabilityShieldRecord
import com.example.domain.PaymentMethod
import com.example.domain.PreRepairRiskLevel
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OrderAiDiagnosticsCard(
  aiState: OrderAiState,
  isArabic: Boolean,
  onShareDraft: (String) -> Unit,
  onRetry: () -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()

  when (aiState) {
    is OrderAiState.Loading -> {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("order_ai_loading_card"),
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
          Text(strings.aiDiagnosticsRunning, style = MaterialTheme.typography.bodyMedium)
        }
      }
    }
    is OrderAiState.Error -> {
      Card(
        colors = CardDefaults.cardColors(containerColor = sem.danger.container),
        border = BorderStroke(1.dp, sem.danger.accent.copy(alpha = 0.5f)),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("order_ai_error_banner"),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = sem.danger.content, modifier = Modifier.size(18.dp))
            Text(strings.aiDiagnosticsTitle, style = MaterialTheme.typography.titleSmall, color = sem.danger.content, fontWeight = FontWeight.Bold)
          }
          Text(aiState.message, style = MaterialTheme.typography.bodySmall, color = sem.danger.content)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRetry, shape = RoundedCornerShape(10.dp)) {
              Text(strings.aiRetryButton)
            }
            TextButton(onClick = onDismiss) {
              Text(strings.close)
            }
          }
        }
      }
    }
    is OrderAiState.Success -> {
      val diag: OrderAiDiagnosis = aiState.diagnosis
      val ev: OraAiEvidenceContext? = aiState.evidence
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("order_ai_diagnostics_card"),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Default.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
              Text(strings.aiDiagnosticsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Surface(color = sem.info.container, shape = RoundedCornerShape(999.dp)) {
              Text(
                text = "${diag.estimatedComplexity} • ${diag.modelUsed}",
                style = MaterialTheme.typography.labelSmall,
                color = sem.info.content,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }

          if (ev != null) {
            Text(
              text = if (isArabic) {
                "مرتكز على ${ev.matchedRecordsCount} سجل ORA EEE (${ev.fixedRatePct}% نسبة إصلاح تاريخية)"
              } else {
                "Grounded in ${ev.matchedRecordsCount} ORA EEE records (${ev.fixedRatePct}% historical fixed rate)"
              },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          if (diag.probableRootCauses.isNotEmpty()) {
            Text(strings.aiRootCausesLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            diag.probableRootCauses.forEach { cause ->
              Text("• $cause", style = MaterialTheme.typography.bodySmall)
            }
          }

          if (diag.recommendedChecks.isNotEmpty()) {
            Text(strings.aiChecksLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            diag.recommendedChecks.forEachIndexed { idx, step ->
              Text("${idx + 1}. $step", style = MaterialTheme.typography.bodySmall)
            }
          }

          if (diag.suggestedPartsKeywords.isNotEmpty()) {
            Text(strings.aiSuggestedPartsLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              diag.suggestedPartsKeywords.forEach { kw ->
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
                  Text(kw, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
              }
            }
          }

          if (diag.safetyWarning.isNotBlank()) {
            Surface(color = sem.warning.container, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
              Text(
                text = "${strings.aiSafetyWarningLabel}: ${diag.safetyWarning}",
                style = MaterialTheme.typography.bodySmall,
                color = sem.warning.content,
                modifier = Modifier.padding(10.dp),
              )
            }
          }

          if (diag.customerUpdateDraft.isNotBlank()) {
            Text(strings.aiCustomerDraftLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
              Text(diag.customerUpdateDraft, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { onShareDraft(diag.customerUpdateDraft) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("share_ai_customer_draft_button"),
              ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.aiCopyDraftButton)
              }
              TextButton(onClick = onDismiss) { Text(strings.close) }
            }
          } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              TextButton(onClick = onDismiss) { Text(strings.close) }
            }
          }
        }
      }
    }
    OrderAiState.Idle -> Unit
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddPartToOrderDialog(
  parts: List<InventoryItemEntity>,
  currencyCode: String,
  isArabic: Boolean,
  onDismiss: () -> Unit,
  onAdd: (partId: String, qty: Int) -> Unit,
) {
  val strings = LocalAppStrings.current
  var expanded by remember { mutableStateOf(false) }
  var selectedPart by remember(parts) { mutableStateOf(parts.firstOrNull()) }
  var qtyText by remember { mutableStateOf("1") }
  var qtyError by remember { mutableStateOf(false) }

  Dialog(onDismissRequest = onDismiss) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
      Column(
        modifier = Modifier
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(strings.addSparePart, style = MaterialTheme.typography.titleLarge)
        if (parts.isEmpty()) {
          Text(strings.emptyInventoryTitle, style = MaterialTheme.typography.bodyMedium)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text(strings.close) }
          }
        } else {
          ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
            OutlinedTextField(
              value = selectedPart?.let {
                val stockLabel = if (isArabic) "متاح: ${it.quantityAvailable}" else "${it.quantityAvailable} in stock"
                "${it.partName} ($stockLabel • ${CurrencyFormatter.format(it.sellingPriceCents, currencyCode, isArabic)})"
              } ?: "",
              onValueChange = {},
              readOnly = true,
              label = { Text(strings.partName) },
              trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
              parts.forEach { p ->
                DropdownMenuItem(
                  text = {
                    val qtyPrefix = if (isArabic) "الكمية" else "Qty"
                    Text("${p.partName} • $qtyPrefix: ${p.quantityAvailable} • ${CurrencyFormatter.format(p.sellingPriceCents, currencyCode, isArabic)}")
                  },
                  onClick = {
                    selectedPart = p
                    expanded = false
                  },
                )
              }
            }
          }

          OutlinedTextField(
            value = qtyText,
            onValueChange = { qtyText = it; qtyError = false },
            label = { Text(if (isArabic) "الكمية" else "Qty") },
            isError = qtyError,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("part_qty_input"),
          )

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
            Spacer(Modifier.width(8.dp))
            Button(
              onClick = {
                val qty = qtyText.toIntOrNull()
                val part = selectedPart
                if (qty == null || qty <= 0 || part == null) {
                  qtyError = true
                } else {
                  onAdd(part.id, qty)
                }
              },
              modifier = Modifier.testTag("confirm_add_part_button"),
            ) {
              Text(strings.save)
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecordPaymentDialog(
  remainingCents: Long,
  onDismiss: () -> Unit,
  onConfirm: (amountCents: Long, method: PaymentMethod, ref: String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var amountText by remember(remainingCents) {
    mutableStateOf(
      if (remainingCents > 0L) FinancialCalculator.centsToEditableString(remainingCents) else "0.00",
    )
  }
  var selectedMethod by remember { mutableStateOf(PaymentMethod.CASH) }
  var refNote by remember { mutableStateOf("") }
  var amountError by remember { mutableStateOf(false) }

  Dialog(onDismissRequest = onDismiss) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
      Column(
        modifier = Modifier
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(strings.recordPayment, style = MaterialTheme.typography.titleLarge)

        OutlinedTextField(
          value = amountText,
          onValueChange = { amountText = it; amountError = false },
          label = { Text(strings.paymentAmount) },
          isError = amountError,
          supportingText = if (amountError) { { Text(strings.invalidNumberError) } } else null,
          shape = RoundedCornerShape(12.dp),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("payment_amount_input"),
        )

        Text(strings.paymentMethod, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          PaymentMethod.entries.forEach { method ->
            FilterChip(
              selected = selectedMethod == method,
              onClick = { selectedMethod = method },
              label = { Text(method.label(strings)) },
            )
          }
        }

        OutlinedTextField(
          value = refNote,
          onValueChange = { refNote = it },
          label = { Text(strings.paymentReference) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss) { Text(strings.cancel) }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = {
              val cents = FinancialCalculator.parseMajorUnitsToCents(amountText)
              if (cents == null || cents <= 0L) {
                amountError = true
              } else {
                onConfirm(cents, selectedMethod, refNote)
              }
            },
            modifier = Modifier.testTag("confirm_payment_button"),
          ) {
            Text(strings.save)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IssueRefundDialog(
  maxRefundCents: Long,
  onDismiss: () -> Unit,
  onConfirm: (amountCents: Long, method: PaymentMethod, reason: String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var amountText by remember(maxRefundCents) {
    mutableStateOf(FinancialCalculator.centsToEditableString(maxRefundCents))
  }
  var selectedMethod by remember { mutableStateOf(PaymentMethod.CASH) }
  var reason by remember { mutableStateOf("") }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  Dialog(onDismissRequest = onDismiss) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
      Column(
        modifier = Modifier
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(strings.issueRefund, style = MaterialTheme.typography.titleLarge)

        OutlinedTextField(
          value = amountText,
          onValueChange = { amountText = it; errorMsg = null },
          label = { Text(strings.refundAmount) },
          shape = RoundedCornerShape(12.dp),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("refund_amount_input"),
        )

        Text(strings.paymentMethod, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          PaymentMethod.entries.forEach { method ->
            FilterChip(
              selected = selectedMethod == method,
              onClick = { selectedMethod = method },
              label = { Text(method.label(strings)) },
            )
          }
        }

        OutlinedTextField(
          value = reason,
          onValueChange = { reason = it; errorMsg = null },
          label = { Text(strings.refundReason) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("refund_reason_input"),
        )

        errorMsg?.let { message ->
          Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss) { Text(strings.cancel) }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = {
              val cents = FinancialCalculator.parseMajorUnitsToCents(amountText)
              when {
                cents == null || cents <= 0L || cents > maxRefundCents -> errorMsg = strings.invalidNumberError
                reason.trim().isEmpty() -> errorMsg = strings.requiredFieldError
                else -> onConfirm(cents, selectedMethod, reason)
              }
            },
            modifier = Modifier.testTag("confirm_refund_button"),
          ) {
            Text(strings.confirm)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OrderLiabilityShieldCard(
  shield: LiabilityShieldRecord,
  intakeChecklistMap: Map<String, Boolean>,
  isArabic: Boolean,
  onOpenHandoverDialog: () -> Unit,
  onShareTechnicalSummary: () -> Unit,
) {
  val sem = fixFlowSemanticColors()
  val riskTone = when (shield.riskLevel) {
    PreRepairRiskLevel.LOW -> sem.success
    PreRepairRiskLevel.MEDIUM -> sem.info
    PreRepairRiskLevel.HIGH -> sem.warning
    PreRepairRiskLevel.CRITICAL -> sem.danger
  }
  val handoverTone = when (shield.handoverStatus) {
    HandoverVerificationStatus.PASSED -> sem.success
    HandoverVerificationStatus.ISSUES_NOTED -> sem.warning
    HandoverVerificationStatus.CUSTOMER_WAIVED -> sem.info
    HandoverVerificationStatus.PENDING -> sem.info
  }
  val preOkCount = IntakeCheckItem.entries.count { intakeChecklistMap[it.key] == true }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("order_liability_shield_card"),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(
            Icons.Default.VerifiedUser,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = if (isArabic) "درع المسؤولية وفحص التسليم" else "Liability & Damage Shield",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
        Surface(color = riskTone.container, shape = RoundedCornerShape(8.dp)) {
          Text(
            text = shield.riskLevel.localizedLabel(isArabic),
            style = MaterialTheme.typography.labelSmall,
            color = riskTone.content,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      if (shield.preExistingCosmeticNotes.isNotBlank()) {
        Text(
          text = if (isArabic) {
            "الأضرار الظاهرية المسبقة: ${shield.preExistingCosmeticNotes}"
          } else {
            "Pre-existing condition: ${shield.preExistingCosmeticNotes}"
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Surface(color = handoverTone.container, shape = RoundedCornerShape(8.dp)) {
          Text(
            text = shield.handoverStatus.localizedLabel(isArabic),
            style = MaterialTheme.typography.labelSmall,
            color = handoverTone.content,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
          Text(
            text = if (isArabic) {
              "النسخ الاحتياطي: ${if (shield.dataBackupAcknowledged) "مؤكد" else "غير مؤكد"}"
            } else {
              "Backup Ack: ${if (shield.dataBackupAcknowledged) "Yes" else "No"}"
            },
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
          Text(
            text = if (isArabic) {
              "استلام $preOkCount/${IntakeCheckItem.entries.size} • تسليم ${shield.passedPostCheckCount()}/${IntakeCheckItem.entries.size}"
            } else {
              "Pre $preOkCount/${IntakeCheckItem.entries.size} • Post ${shield.passedPostCheckCount()}/${IntakeCheckItem.entries.size}"
            },
            style = MaterialTheme.typography.labelSmall.tabular(),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      if (shield.handoverNotes.isNotBlank()) {
        Text(
          text = if (isArabic) "ملاحظات التسليم: ${shield.handoverNotes}" else "Handover notes: ${shield.handoverNotes}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onOpenHandoverDialog,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.testTag("open_handover_shield_dialog_button"),
        ) {
          Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (isArabic) "فحص التسليم والدرع" else "Verify Handover")
        }
        OutlinedButton(
          onClick = onShareTechnicalSummary,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.testTag("share_liability_summary_button"),
        ) {
          Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (isArabic) "مشاركة الملخص الفني" else "Share Technical Summary")
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HandoverShieldDialog(
  initialShield: LiabilityShieldRecord,
  intakeChecklistMap: Map<String, Boolean>,
  isArabic: Boolean,
  onDismiss: () -> Unit,
  onSave: (LiabilityShieldRecord) -> Unit,
) {
  val strings = LocalAppStrings.current
  var riskLevel by remember(initialShield) { mutableStateOf(initialShield.riskLevel) }
  var cosmeticNotes by remember(initialShield) { mutableStateOf(initialShield.preExistingCosmeticNotes) }
  var backupAck by remember(initialShield) { mutableStateOf(initialShield.dataBackupAcknowledged) }
  var highRiskAck by remember(initialShield) { mutableStateOf(initialShield.highRiskAcknowledged) }
  var handoverStatus by remember(initialShield) { mutableStateOf(initialShield.handoverStatus) }
  var handoverNotes by remember(initialShield) { mutableStateOf(initialShield.handoverNotes) }
  val postChecks = remember(initialShield) {
    mutableStateMapOf<String, Boolean>().apply {
      IntakeCheckItem.entries.forEach { item ->
        put(item.key, initialShield.postCheckMap[item.key] == true)
      }
    }
  }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = MaterialTheme.shapes.large,
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("handover_shield_dialog"),
    ) {
      Column(
        modifier = Modifier
          .verticalScroll(rememberScrollState())
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = if (isArabic) "توثيق فحص التسليم ودرع المسؤولية" else "Liability & Handover Verification",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )

        Text(
          text = if (isArabic) "مستوى المخاطرة" else "Pre-Repair Risk Level",
          style = MaterialTheme.typography.labelLarge,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          PreRepairRiskLevel.entries.forEach { level ->
            FilterChip(
              selected = riskLevel == level,
              onClick = { riskLevel = level },
              label = { Text(level.localizedLabel(isArabic)) },
            )
          }
        }

        OutlinedTextField(
          value = cosmeticNotes,
          onValueChange = { cosmeticNotes = it },
          label = { Text(if (isArabic) "ملاحظات الحالة الظاهرية" else "Cosmetic Condition Notes") },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { backupAck = !backupAck },
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Checkbox(checked = backupAck, onCheckedChange = { backupAck = it })
          Text(
            text = if (isArabic) "إقرار النسخ الاحتياطي للبيانات" else "Data backup acknowledged",
            style = MaterialTheme.typography.bodySmall,
          )
        }

        if (riskLevel.requiresExplicitRiskAck) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { highRiskAck = !highRiskAck },
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Checkbox(checked = highRiskAck, onCheckedChange = { highRiskAck = it })
            Text(
              text = if (isArabic) "إقرار المخاطر العالية للفك/الصيانة" else "High-risk disclosure acknowledged",
              style = MaterialTheme.typography.bodySmall,
            )
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Text(
          text = if (isArabic) "حالة التحقق عند التسليم" else "Handover Verification Status",
          style = MaterialTheme.typography.labelLarge,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          HandoverVerificationStatus.entries.forEach { status ->
            FilterChip(
              selected = handoverStatus == status,
              onClick = { handoverStatus = status },
              label = { Text(status.localizedLabel(isArabic)) },
              modifier = Modifier.testTag("handover_status_chip_${status.name}"),
            )
          }
        }

        Text(
          text = if (isArabic) "فحص ما بعد الصيانة (مقارنة بالاستلام)" else "Post-Repair Checks (vs Intake)",
          style = MaterialTheme.typography.labelLarge,
        )
        IntakeCheckItem.entries.forEach { item ->
          val postChecked = postChecks[item.key] == true
          val preOk = intakeChecklistMap[item.key] == true
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { postChecks[item.key] = !postChecked },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Checkbox(
                checked = postChecked,
                onCheckedChange = { postChecks[item.key] = it },
                modifier = Modifier.testTag("post_check_checkbox_${item.key}"),
              )
              Text(item.label(isArabic), style = MaterialTheme.typography.bodySmall)
            }
            Text(
              text = if (isArabic) {
                if (preOk) "استلام: سليم" else "استلام: -"
              } else {
                if (preOk) "Pre: OK" else "Pre: -"
              },
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        OutlinedTextField(
          value = handoverNotes,
          onValueChange = { handoverNotes = it },
          label = { Text(if (isArabic) "ملاحظات التسليم النهائي" else "Handover Notes") },
          shape = RoundedCornerShape(12.dp),
          minLines = 2,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("handover_notes_input"),
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss) { Text(strings.cancel) }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = {
              val now = System.currentTimeMillis()
              onSave(
                LiabilityShieldRecord(
                  riskLevel = riskLevel,
                  preExistingCosmeticNotes = cosmeticNotes.trim(),
                  dataBackupAcknowledged = backupAck,
                  highRiskAcknowledged = if (riskLevel.requiresExplicitRiskAck) highRiskAck else false,
                  handoverStatus = handoverStatus,
                  postCheckMap = postChecks.toMap(),
                  handoverNotes = handoverNotes.trim(),
                  verifiedAtMillis = if (handoverStatus != HandoverVerificationStatus.PENDING) now else null,
                ),
              )
            },
            modifier = Modifier.testTag("confirm_handover_shield_button"),
          ) {
            Text(strings.save)
          }
        }
      }
    }
  }
}
