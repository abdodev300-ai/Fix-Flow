package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.ApprovalTier
import com.example.domain.ContractTier
import com.example.domain.CurrencyFormatter
import com.example.domain.EnterpriseOperationsEngine
import com.example.domain.SlaHealthState
import com.example.knowledge.EconomicVerdict
import com.example.knowledge.ExternalDatasetsRepository
import com.example.knowledge.ExternalDatasetsSnapshot
import com.example.ui.FixFlowUiState
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnterpriseOperationsScreen(
  state: FixFlowUiState,
  datasetsSnapshot: ExternalDatasetsSnapshot,
  externalDatasetsRepository: ExternalDatasetsRepository,
  fxRatesFromUsd: Map<String, Double>,
  isArabic: Boolean,
  onBack: () -> Unit,
  onOpenOrder: (String) -> Unit,
  onExportSlaCsv: (String) -> Unit,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  var selectedTier by remember { mutableStateOf(ContractTier.GOLD_MSA) }
  val nowMillis = remember(state.orders.size) { System.currentTimeMillis() }
  val fleet = remember(state.orders, selectedTier, nowMillis) {
    EnterpriseOperationsEngine.evaluateFleet(state.orders, nowMillis, selectedTier)
  }

  val tabs = if (isArabic) {
    listOf("العقود والـ SLA", "معرّفات العتاد والسوق", "المصادر والتصدير")
  } else {
    listOf("SLA & Fleet RMA", "Hardware IDs & Market", "Provenance & Export")
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = if (isArabic) "مركز عمليات الشركات والأسطول" else "Enterprise & Fleet Operations",
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("enterprise_back_button")) {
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
        .testTag("enterprise_operations_screen"),
    ) {
      PrimaryTabRow(selectedTabIndex = selectedTab) {
        tabs.forEachIndexed { idx, label ->
          Tab(
            selected = selectedTab == idx,
            onClick = { selectedTab = idx },
            text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.testTag("enterprise_tab_$idx"),
          )
        }
      }

      when (selectedTab) {
        0 -> EnterpriseSlaFleetTab(
          state = state,
          fleet = fleet,
          selectedTier = selectedTier,
          isArabic = isArabic,
          onSelectTier = { selectedTier = it },
          onOpenOrder = onOpenOrder,
        )

        1 -> HardwareAndMarketTab(
          externalDatasets = externalDatasetsRepository,
          datasetsSnapshot = datasetsSnapshot,
          currencyCode = state.settings.currencyCode,
          fxRatesFromUsd = fxRatesFromUsd,
          isArabic = isArabic,
        )

        else -> ProvenanceAndExportTab(
          snapshot = datasetsSnapshot,
          fleetSize = fleet.assessments.size,
          isArabic = isArabic,
          onExportCsv = {
            onExportSlaCsv(EnterpriseOperationsEngine.exportEnterpriseTelemetryCsv(fleet, selectedTier))
          },
        )
      }
    }
  }
}

@Composable
private fun EnterpriseSlaFleetTab(
  state: FixFlowUiState,
  fleet: com.example.domain.EnterpriseFleetSummary,
  selectedTier: ContractTier,
  isArabic: Boolean,
  onSelectTier: (ContractTier) -> Unit,
  onOpenOrder: (String) -> Unit,
) {
  val sem = fixFlowSemanticColors()
  val currency = state.settings.currencyCode
  var quoteInput by remember { mutableStateOf("450") }
  val quoteCents = ((quoteInput.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceAtLeast(0L)
  val bomDecision = remember(quoteCents, selectedTier) {
    EnterpriseOperationsEngine.evaluateBomApproval(quoteCents, selectedTier)
  }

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
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Apartment, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text(
              text = if (isArabic) "مستوى اتفاقية الخدمة (MSA Tier)" else "Master Service Agreement (MSA) Tier",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            ContractTier.entries.forEach { tier ->
              FilterChip(
                selected = selectedTier == tier,
                onClick = { onSelectTier(tier) },
                label = { Text(tier.name, style = MaterialTheme.typography.labelMedium) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("tier_chip_${tier.name}"),
              )
            }
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SlaStatColumn(
              label = if (isArabic) "مفتوح" else "Open",
              value = "${fleet.openOrders}",
              color = MaterialTheme.colorScheme.onSurface,
            )
            SlaStatColumn(
              label = if (isArabic) "تجاوز SLA" else "Breached",
              value = "${fleet.breachedCount}",
              color = sem.danger.content,
            )
            SlaStatColumn(
              label = if (isArabic) "وشيك" else "At Risk",
              value = "${fleet.atRiskCount}",
              color = sem.warning.content,
            )
            SlaStatColumn(
              label = if (isArabic) "منضبط" else "On Track",
              value = "${fleet.onTrackCount}",
              color = sem.success.content,
            )
          }
        }
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("bom_approval_card"),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.AttachMoney, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text(
              text = if (isArabic) "بوابة اعتماد تكاليف الإصلاح (BOM Gate)" else "BOM Cost Pre-Approval Policy Gate",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
          }
          OutlinedTextField(
            value = quoteInput,
            onValueChange = { quoteInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
            label = { Text(if (isArabic) "قيمة عرض السعر ($currency)" else "Repair Quote Amount ($currency)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("bom_quote_input"),
          )
          val badgeColors = when (bomDecision.approvalTier) {
            ApprovalTier.AUTO_APPROVED -> sem.success.container to sem.success.content
            ApprovalTier.WORKSHOP_MANAGER_REQUIRED -> sem.warning.container to sem.warning.content
            ApprovalTier.FINANCE_VP_REQUIRED -> sem.danger.container to sem.danger.content
          }
          val approvalText = when (bomDecision.approvalTier) {
            ApprovalTier.AUTO_APPROVED -> if (isArabic) "اعتماد تلقائي فوري حسب العقد" else "AUTO-APPROVED under MSA Cap"
            ApprovalTier.WORKSHOP_MANAGER_REQUIRED -> if (isArabic) "يتطلب موافقة مدير الورشة" else "WORKSHOP MANAGER Approval Required"
            ApprovalTier.FINANCE_VP_REQUIRED -> if (isArabic) "يتطلب موافقة الإدارة المالية VP" else "FINANCE VP Sign-off Required"
          }
          Surface(color = badgeColors.first, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
            Text(
              text = "$approvalText (Cap: ${CurrencyFormatter.format(bomDecision.thresholdCents, currency, isArabic)})",
              color = badgeColors.second,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(10.dp),
            )
          }
        }
      }
    }

    if (fleet.repeatAssetAlerts.isNotEmpty()) {
      item {
        Text(
          text = if (isArabic) "تنبيهات الأصول المتكررة وقرار الـ RMA" else "Fleet Repeat-Asset Alerts & RMA Disposition",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
      }
      items(fleet.repeatAssetAlerts, key = { "rma-${it.serialOrImei}" }) { alert ->
        Card(
          colors = CardDefaults.cardColors(containerColor = sem.warning.container.copy(alpha = 0.45f)),
          border = BorderStroke(1.dp, sem.warning.accent.copy(alpha = 0.5f)),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = sem.warning.content)
            Column(modifier = Modifier.weight(1f)) {
              Text("${alert.deviceLabel} • ${alert.serialOrImei}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
              Text(
                text = if (isArabic) {
                  "تكرر ${alert.orderCount} مرات • التوصية: ${alert.recommendedAction.name}"
                } else {
                  "Logged ${alert.orderCount} times • Recommendation: ${alert.recommendedAction.name}"
                },
                style = MaterialTheme.typography.labelSmall,
              )
            }
          }
        }
      }
    }

    item {
      Text(
        text = if (isArabic) "مؤقتات الـ SLA للطلبات النشطة (${fleet.assessments.size})" else "Live Order SLA Clocks (${fleet.assessments.size})",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
      )
    }

    if (fleet.assessments.isEmpty()) {
      item {
        Text(
          text = if (isArabic) "لا توجد طلبات مفتوحة حالياً." else "No open orders to track right now.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      items(fleet.assessments, key = { it.orderId }) { item ->
        val tone = when (item.state) {
          SlaHealthState.BREACHED -> sem.danger
          SlaHealthState.AT_RISK -> sem.warning
          SlaHealthState.ON_TRACK, SlaHealthState.FULFILLED -> sem.success
        }
        Card(
          onClick = { onOpenOrder(item.orderId) },
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("${item.orderNumber} • ${item.priority.name}", style = MaterialTheme.typography.labelLarge.tabular(), fontWeight = FontWeight.Bold)
              Surface(color = tone.container, shape = RoundedCornerShape(6.dp)) {
                Text(
                  text = "${item.state.name} (${item.elapsedPct}%)",
                  color = tone.content,
                  style = MaterialTheme.typography.labelSmall.tabular(),
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }
            LinearProgressIndicator(
              progress = { (item.elapsedPct / 100f).coerceIn(0f, 1f) },
              modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
              color = tone.accent,
              trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Text(
              text = if (isArabic) {
                "المستهلك: ${item.elapsedMinutes} دقيقة / المستهدف: ${item.targetResolutionMinutes} دقيقة"
              } else {
                "Elapsed: ${item.elapsedMinutes}m / Target: ${item.targetResolutionMinutes}m"
              },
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
private fun SlaStatColumn(
  label: String,
  value: String,
  color: androidx.compose.ui.graphics.Color,
) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(text = value, style = MaterialTheme.typography.titleMedium.tabular(), fontWeight = FontWeight.Bold, color = color)
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun HardwareAndMarketTab(
  externalDatasets: ExternalDatasetsRepository,
  datasetsSnapshot: ExternalDatasetsSnapshot,
  currencyCode: String,
  fxRatesFromUsd: Map<String, Double>,
  isArabic: Boolean,
) {
  val sem = fixFlowSemanticColors()
  var hwQuery by remember { mutableStateOf("05ac:1227") }
  var marketQuery by remember { mutableStateOf("iPhone 15") }
  var repairEstimateInput by remember { mutableStateOf("180") }

  val hwHits = remember(hwQuery, datasetsSnapshot.hardwareDevicesCount) {
    externalDatasets.searchHardwareIds(hwQuery, limit = 15)
  }
  val marketHits = remember(marketQuery, datasetsSnapshot.refurbModelsCount) {
    externalDatasets.searchRefurbMarket(marketQuery, limit = 10)
  }
  val repairCents = ((repairEstimateInput.toDoubleOrNull() ?: 0.0) * 100.0).toLong().coerceAtLeast(0L)
  val economics = remember(marketQuery, repairCents, currencyCode, datasetsSnapshot.refurbModelsCount) {
    externalDatasets.assessRepairEconomics("", marketQuery, repairCents, fxRatesFromUsd, currencyCode)
  }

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
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text(
              text = if (isArabic) {
                "فهرس معرّفات USB و PCI (${datasetsSnapshot.hardwareDevicesCount})"
              } else {
                "USB & PCI Hardware ID Registry (${datasetsSnapshot.hardwareDevicesCount})"
              },
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
          }
          OutlinedTextField(
            value = hwQuery,
            onValueChange = { hwQuery = it },
            label = { Text(if (isArabic) "ابحث بـ VID:PID (مثل 05ac:1227 أو 05c6:9008)" else "Search VID:PID or chip (e.g. 05ac:1227, 05c6:9008)") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("hardware_id_search_input"),
          )
        }
      }
    }

    items(hwHits, key = { "${it.bus}-${it.vid}-${it.did}-${it.device.take(16)}" }) { hw ->
      Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(hw.device, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${hw.vendor} • ${hw.formattedId()}", style = MaterialTheme.typography.labelSmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) {
            Text(hw.bus, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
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
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text(
              text = if (isArabic) {
                "تقييم السوق وجدوى الإصلاح (${datasetsSnapshot.refurbModelsCount} موديل)"
              } else {
                "Refurbished Market & Repair-vs-Replace (${datasetsSnapshot.refurbModelsCount})"
              },
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
          }
          OutlinedTextField(
            value = marketQuery,
            onValueChange = { marketQuery = it },
            label = { Text(if (isArabic) "ابحث باسم الجهاز (مثال: iPhone 15)" else "Device model (e.g. iPhone 15, Galaxy S23)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("market_search_input"),
          )
          OutlinedTextField(
            value = repairEstimateInput,
            onValueChange = { repairEstimateInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
            label = { Text(if (isArabic) "تكلفة الإصلاح التقديرية ($currencyCode)" else "Estimated Repair Cost ($currencyCode)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
          )
          economics?.let { ec ->
            val tone = when (ec.verdict) {
              EconomicVerdict.REPAIR_APPROVED -> sem.success
              EconomicVerdict.ECONOMIC_BORDERLINE -> sem.warning
              EconomicVerdict.REPLACE_RECOMMENDED -> sem.danger
            }
            Surface(color = tone.container, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().testTag("repair_economics_verdict")) {
              Text(
                text = "${ec.matchedModel.brand} ${ec.matchedModel.model} -> ${ec.verdict.name} (${ec.repairToMarketPct}% vs market ${CurrencyFormatter.format(ec.marketMedianCents, currencyCode, isArabic)})",
                color = tone.content,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(10.dp),
              )
            }
          }
        }
      }
    }

    items(marketHits, key = { "mkt-${it.brand}-${it.model}" }) { m ->
      Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("${m.brand} ${m.model}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
              text = "${m.category} • Range €${m.minEur.toInt()}–€${m.maxEur.toInt()}",
              style = MaterialTheme.typography.labelSmall.tabular(),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) {
            Text("€${m.medianEur.toInt()}", style = MaterialTheme.typography.labelMedium.tabular(), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun ProvenanceAndExportTab(
  snapshot: ExternalDatasetsSnapshot,
  fleetSize: Int,
  isArabic: Boolean,
  onExportCsv: () -> Unit,
) {
  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Button(
        onClick = onExportCsv,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("export_enterprise_sla_csv_button"),
      ) {
        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(if (isArabic) "تصدير تقرير SLA والأسطول CSV ($fleetSize)" else "Export Enterprise SLA Telemetry CSV ($fleetSize)")
      }
    }

    item {
      Text(
        text = if (isArabic) "سجل قواعد البيانات العامة المدمجة والتحقق SHA-256" else "Verified Public Datasets Provenance (SHA-256)",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
      )
    }

    items(snapshot.provenance, key = { it.id }) { p ->
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
            Text(p.id, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          }
          Text(p.license, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
          Text(p.url, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text(
            text = "${p.bytes} bytes • SHA-256: ${p.sha256.take(24)}…",
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}
