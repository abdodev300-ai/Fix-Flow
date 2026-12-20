package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.CurrencyFormatter
import com.example.domain.DoubleEntryLedger
import com.example.domain.OrderStateMachine
import com.example.security.AuditHashChain
import com.example.security.ChainVerificationResult
import com.example.security.PassportSigner
import com.example.ui.FixFlowUiState
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EngineeringConsoleScreen(
  state: FixFlowUiState,
  isArabic: Boolean,
  onBack: () -> Unit,
  onOpenHardwareBench: () -> Unit,
  onExportLedgerCsv: (csv: String) -> Unit,
) {
  val sem = fixFlowSemanticColors()
  var selectedTab by remember { mutableIntStateOf(0) }
  var signerSelfTestPassed by remember { mutableStateOf<Boolean?>(null) }

  val sealedChain = remember(state.auditLogs) { AuditHashChain.seal(state.auditLogs) }
  val chainResult = remember(sealedChain) { AuditHashChain.verifyChain(sealedChain) }
  val keyInfo = remember { runCatching { PassportSigner.statusFingerprint() }.getOrNull() }

  val journal = remember(state.orders, state.partUsages, state.payments, state.refunds, state.expenses) {
    DoubleEntryLedger.buildJournal(
      orders = state.orders,
      partUsages = state.partUsages,
      payments = state.payments,
      refunds = state.refunds,
      expenses = state.expenses,
    )
  }
  val trialBalance = remember(journal) { DoubleEntryLedger.computeTrialBalance(journal) }
  val currency = state.settings.currencyCode

  val tabs = if (isArabic) {
    listOf("السلامة والأمان", "دفتر القيد", "التشخيص")
  } else {
    listOf("Integrity", "Ledger", "Bench")
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = if (isArabic) "وحدة الهندسة وسلامة النظام" else "System Integrity & Ledger",
            fontWeight = FontWeight.Bold,
          )
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("eng_console_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isArabic) "رجوع" else "Back")
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .testTag("engineering_console_screen"),
    ) {
      PrimaryTabRow(selectedTabIndex = selectedTab) {
        tabs.forEachIndexed { idx, title ->
          Tab(
            selected = selectedTab == idx,
            onClick = { selectedTab = idx },
            text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.testTag("eng_tab_$idx"),
          )
        }
      }

      when (selectedTab) {
        0 -> IntegrityTabContent(
          isArabic = isArabic,
          chainResult = chainResult,
          keyInfo = keyInfo,
          signerSelfTestPassed = signerSelfTestPassed,
          onRunSignerSelfTest = {
            val probe = "fixflow-self-test|${System.currentTimeMillis()}"
            signerSelfTestPassed = runCatching {
              val sig = PassportSigner.sign(probe)
              PassportSigner.verify(probe, sig) && !PassportSigner.verify("$probe|tampered", sig)
            }.getOrDefault(false)
          },
          semOkColor = sem.success.content,
          semErrColor = sem.danger.content,
        )

        1 -> LedgerTabContent(
          isArabic = isArabic,
          currency = currency,
          trialBalance = trialBalance,
          journal = journal,
          onExportCsv = {
            onExportLedgerCsv(DoubleEntryLedger.exportJournalCsv(journal, currency))
          },
        )

        else -> BenchTabContent(
          isArabic = isArabic,
          orderCount = state.orders.size,
          auditCount = state.auditLogs.size,
          onOpenHardwareBench = onOpenHardwareBench,
        )
      }
    }
  }
}

@Composable
private fun IntegrityTabContent(
  isArabic: Boolean,
  chainResult: ChainVerificationResult,
  keyInfo: Pair<String, Boolean>?,
  signerSelfTestPassed: Boolean?,
  onRunSignerSelfTest: () -> Unit,
  semOkColor: androidx.compose.ui.graphics.Color,
  semErrColor: androidx.compose.ui.graphics.Color,
) {
  val edges = remember { OrderStateMachine.transitionEdges() }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("hash_chain_status_card"),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          val ok = chainResult is ChainVerificationResult.Valid
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
              if (ok) Icons.Default.VerifiedUser else Icons.Default.Error,
              contentDescription = null,
              tint = if (ok) semOkColor else semErrColor,
            )
            Text(
              text = if (isArabic) "سلسلة التدقيق SHA-256" else "SHA-256 Audit Hash-Chain",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          when (chainResult) {
            is ChainVerificationResult.Valid -> {
              Text(
                text = if (isArabic) "السلسلة سليمة (${chainResult.checkedCount} سجل)" else "Chain intact (${chainResult.checkedCount} records verified)",
                color = semOkColor,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = "Head: ${chainResult.headHash.take(24)}…",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = "Merkle: ${chainResult.merkleRoot.take(24)}…",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            is ChainVerificationResult.Tampered -> {
              Text(
                text = "Tamper detected at #${chainResult.brokenIndex}: ${chainResult.reason}",
                color = semErrColor,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("passport_signer_card"),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Key, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text(
              text = if (isArabic) "توقيع جواز الصيانة ECDSA P-256" else "ECDSA P-256 Passport Signer",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Text(
            text = keyInfo?.let {
              "${if (it.second) "Android Keystore" else "JVM EC Provider"} • ${it.first}"
            } ?: "Key unavailable",
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          signerSelfTestPassed?.let { passed ->
            Text(
              text = if (passed) {
                if (isArabic) "نجح اختبار التوقيع ورفض البيانات المعدّلة" else "Sign/verify + tamper rejection PASSED"
              } else {
                if (isArabic) "فشل اختبار التوقيع" else "Self-test FAILED"
              },
              color = if (passed) semOkColor else semErrColor,
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.SemiBold,
            )
          }
          OutlinedButton(
            onClick = onRunSignerSelfTest,
            modifier = Modifier.testTag("run_signer_self_test_button"),
          ) {
            Text(if (isArabic) "تشغيل اختبار التوقيع" else "Run Crypto Self-Test")
          }
        }
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = if (isArabic) "مصفوفة حالات الطلب (State Machine)" else "OrderStateMachine Transition Graph",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
          )
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          edges.forEach { (from, targets) ->
            Text(
              text = "${from.name} -> ${targets.joinToString(", ") { it.name }}",
              style = MaterialTheme.typography.labelSmall.tabular(),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LedgerTabContent(
  isArabic: Boolean,
  currency: String,
  trialBalance: com.example.domain.TrialBalance,
  journal: List<com.example.domain.JournalEntry>,
  onExportCsv: () -> Unit,
) {
  val sem = fixFlowSemanticColors()
  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("trial_balance_card"),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
              Text(
                text = if (isArabic) "ميزان المراجعة (مدين = دائن)" else "Trial Balance (Debits = Credits)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
            }
            Surface(
              color = if (trialBalance.isBalanced) sem.success.container else sem.danger.container,
              shape = RoundedCornerShape(999.dp),
            ) {
              Text(
                text = if (trialBalance.isBalanced) "0.00 DIFF" else "IMBALANCED",
                color = if (trialBalance.isBalanced) sem.success.content else sem.danger.content,
                style = MaterialTheme.typography.labelSmall.tabular(),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          trialBalance.rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = "${row.account.code} ${row.account.label(isArabic)}",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1.4f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = CurrencyFormatter.format(row.debitTotalCents, currency, isArabic),
                style = MaterialTheme.typography.labelSmall.tabular(),
                modifier = Modifier.weight(0.8f),
              )
              Text(
                text = CurrencyFormatter.format(row.creditTotalCents, currency, isArabic),
                style = MaterialTheme.typography.labelSmall.tabular(),
                modifier = Modifier.weight(0.8f),
              )
            }
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          Row(modifier = Modifier.fillMaxWidth()) {
            Text(
              text = if (isArabic) "الإجمالي (${trialBalance.entryCount} قيد)" else "Totals (${trialBalance.entryCount} entries)",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.weight(1.4f),
            )
            Text(
              text = CurrencyFormatter.format(trialBalance.totalDebitsCents, currency, isArabic),
              style = MaterialTheme.typography.labelMedium.tabular(),
              fontWeight = FontWeight.Bold,
              modifier = Modifier.weight(0.8f),
            )
            Text(
              text = CurrencyFormatter.format(trialBalance.totalCreditsCents, currency, isArabic),
              style = MaterialTheme.typography.labelMedium.tabular(),
              fontWeight = FontWeight.Bold,
              modifier = Modifier.weight(0.8f),
            )
          }
          Button(
            onClick = onExportCsv,
            modifier = Modifier.fillMaxWidth().testTag("export_ledger_csv_button"),
          ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (isArabic) "تصدير القيود المحاسبية CSV" else "Export Accounting Journal CSV")
          }
        }
      }
    }

    items(journal.take(25), key = { it.entryId }) { entry ->
      Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(entry.reference, style = MaterialTheme.typography.labelMedium.tabular(), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Icon(
              Icons.Default.CheckCircle,
              contentDescription = null,
              tint = if (entry.isBalanced) sem.success.content else sem.danger.content,
              modifier = Modifier.size(15.dp),
            )
          }
          Text(entry.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }
  }
}

@Composable
private fun BenchTabContent(
  isArabic: Boolean,
  orderCount: Int,
  auditCount: Int,
  onOpenHardwareBench: () -> Unit,
) {
  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Build, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text(
              text = if (isArabic) "معمل تشخيص الهاردوير الفعلي" else "On-Device Hardware Diagnostic Bench",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Text(
            text = if (isArabic) {
              "فحص البطارية والتيار والشحن البطيء وحالة NFC والحساسات الحية وشبكة لمس الشاشة."
            } else {
              "Live BatteryManager mV/mA/W telemetry, slow-charge detection, NFC antenna readiness, SensorManager probes, and digitizer dead-zone grid."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Button(
            onClick = onOpenHardwareBench,
            modifier = Modifier.fillMaxWidth().testTag("launch_hardware_bench_button"),
          ) {
            Text(if (isArabic) "فتح معمل التشخيص" else "Open Diagnostic Bench")
          }
        }
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = if (isArabic) "مؤشرات قاعدة البيانات" else "Runtime Storage Snapshot",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "Room v2 • 14 entities • Orders: $orderCount • Audit rows: $auditCount",
            style = MaterialTheme.typography.bodySmall.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}
