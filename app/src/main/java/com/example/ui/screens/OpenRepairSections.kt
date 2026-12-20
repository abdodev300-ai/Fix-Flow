package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BuildCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ora.OraAiResult
import com.example.data.ora.OraDatasetAttribution
import com.example.data.ora.OraDimensionStat
import com.example.data.ora.OraScope
import com.example.domain.DeviceCategory
import com.example.domain.PitfallSeverity
import com.example.domain.RepairPitfallsCatalog
import com.example.ui.OraUiState
import com.example.ui.components.EnterpriseLedgerRow
import com.example.ui.components.SectionHeader
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular
import kotlin.math.max

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OpenRepairAnalyticsTab(
  state: OraUiState,
  isArabic: Boolean,
  onPickZipClick: () -> Unit,
  onConfirmRollback: () -> Unit,
) {
  val sem = fixFlowSemanticColors()
  val analytics = state.analytics
  var showRollbackConfirm by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("ora_analytics_tab"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (analytics == null) {
      item {
        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }
      return@LazyColumn
    }

    item {
      val ov = analytics.overall
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          SectionHeader(
            title = if (isArabic) {
              if (analytics.scope == OraScope.EEE) "ملخص نتائج الأجهزة الإلكترونية (EEE)" else "ملخص المنتجات غير الكهربائية (Non-EEE — معزولة)"
            } else {
              if (analytics.scope == OraScope.EEE) "EEE Electronics Outcome Summary" else "Non-EEE Unpowered Outcome Summary (Isolated)"
            },
            subtitle = if (isArabic) "إجمالي السجلات: ${ov.totalCount}" else "Total records: ${ov.totalCount}",
          )

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutcomePill(
              label = "Fixed",
              value = "${ov.fixedCount} (${ov.fixedRatePct}%)",
              container = sem.success.container,
              content = sem.success.content,
              modifier = Modifier.weight(1f),
            )
            OutcomePill(
              label = "Recoverable",
              value = "${ov.fixedCount + ov.repairableCount} (${ov.recoverableRatePct}%)",
              container = sem.info.container,
              content = sem.info.content,
              modifier = Modifier.weight(1f),
            )
          }

          val totalSafe = max(1, ov.totalCount).toFloat()
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .height(10.dp)
              .clip(RoundedCornerShape(5.dp)),
          ) {
            if (ov.fixedCount > 0) Box(Modifier.weight(ov.fixedCount / totalSafe).fillMaxSize().background(sem.success.accent))
            if (ov.repairableCount > 0) Box(Modifier.weight(ov.repairableCount / totalSafe).fillMaxSize().background(sem.info.accent))
            if (ov.endOfLifeCount > 0) Box(Modifier.weight(ov.endOfLifeCount / totalSafe).fillMaxSize().background(sem.danger.accent))
            if (ov.unknownCount > 0) Box(Modifier.weight(ov.unknownCount / totalSafe).fillMaxSize().background(sem.neutral.accent))
          }

          EnterpriseLedgerRow("Fixed", "${ov.fixedCount}", valueColor = sem.success.content)
          EnterpriseLedgerRow("Repairable", "${ov.repairableCount}", valueColor = sem.info.content)
          EnterpriseLedgerRow("End of life", "${ov.endOfLifeCount}", valueColor = sem.danger.content)
          EnterpriseLedgerRow("Unknown", "${ov.unknownCount}")
        }
      }
    }

    item {
      val ql = analytics.qualityLimits
      Card(
        colors = CardDefaults.cardColors(containerColor = sem.warning.container.copy(alpha = 0.45f)),
        border = BorderStroke(1.dp, sem.warning.accent.copy(alpha = 0.4f)),
        shape = MaterialTheme.shapes.medium,
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = sem.warning.content, modifier = Modifier.size(18.dp))
            Text(
              text = if (isArabic) "حدود جودة البيانات والشفافية" else "Data Quality Limits & Caveats",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = sem.warning.content,
            )
          }
          EnterpriseLedgerRow(
            label = if (isArabic) "اكتمال العلامة التجارية (Brand)" else "Brand completeness",
            value = "${ql.brandCompletenessPct}%",
          )
          EnterpriseLedgerRow(
            label = if (isArabic) "اكتمال وصف العطل (Problem)" else "Problem text completeness",
            value = "${ql.problemTextCompletenessPct}%",
          )
          EnterpriseLedgerRow(
            label = if (isArabic) "اكتمال عمر الجهاز (Age)" else "Product age completeness",
            value = "${ql.productAgeCompletenessPct}%",
          )
          EnterpriseLedgerRow(
            label = if (isArabic) "قيم شاذة موسومة (Year/Age)" else "Flagged year/age anomalies",
            value = "${ql.flaggedAnomalies}",
          )
          Text(
            text = if (isArabic) {
              "تُحفظ جميع السجلات دون حذف مع وسم الشذوذات (مثل سنة < 1900 أو > 2026) وفصل Non-EEE عن الأجهزة الإلكترونية."
            } else {
              "All records are retained without silent deletion; anomalous years/ages are flagged and Non-EEE stays strictly isolated."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    item {
      val st = state.localDbStatus
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          SectionHeader(
            title = if (isArabic) "قاعدة بيانات ORA المحلية الكاملة (619,873 سجل)" else "On-Device Full ORA SQLite (619,873 rows)",
            subtitle = if (isArabic) {
              "قاعدة open_repair_kb.db مستقلة تماماً عن قاعدة بيانات الورشة"
            } else {
              "Isolated open_repair_kb.db — never touches fixflow_workshop.db"
            },
          )

          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
              if (st.localEeeCount > 0) Icons.Default.CloudDone else Icons.Default.Info,
              contentDescription = null,
              tint = if (st.localEeeCount > 0) sem.success.accent else sem.info.accent,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = if (st.localEeeCount > 0 || st.localNonEeeCount > 0) {
                if (isArabic) {
                  "مفعّلة محلياً: EEE=${st.localEeeCount} | Non-EEE=${st.localNonEeeCount} (${st.localDbBytes / 1024} KB)"
                } else {
                  "Active locally: EEE=${st.localEeeCount} | Non-EEE=${st.localNonEeeCount} (${st.localDbBytes / 1024} KB)"
                }
              } else {
                if (isArabic) {
                  "تعمل حالياً على ملخص التحليلات الموثق + الحالات التمثيلية؛ يمكنك استيراد أرشيف OpenRepairData_v0.3_*.zip محلياً للبحث في كل السجلات."
                } else {
                  "Currently using verified precomputed rollups & representative cases; optionally import OpenRepairData_v0.3_*.zip for all 619,873 local records."
                }
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          if (state.isImporting) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(
              text = if (isArabic) {
                "جاري الاستيراد المتدفق: EEE=${state.importProgressEee} • Non-EEE=${state.importProgressNonEee}"
              } else {
                "Streaming import: EEE=${state.importProgressEee} • Non-EEE=${state.importProgressNonEee}"
              },
              style = MaterialTheme.typography.labelMedium.tabular(),
            )
          }

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = onPickZipClick,
              enabled = !state.isImporting,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.testTag("ora_import_zip_button"),
            ) {
              Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(if (isArabic) "استيراد ملف ORA ZIP" else "Import ORA .zip")
            }

            if (st.localEeeCount > 0 || st.localNonEeeCount > 0) {
              OutlinedButton(
                onClick = { showRollbackConfirm = true },
                enabled = !state.isImporting,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = sem.danger.content),
                modifier = Modifier.testTag("ora_rollback_db_button"),
              ) {
                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isArabic) "تراجع ومسح المحلي" else "Rollback Local DB")
              }
            }
          }
        }
      }
    }

    item {
      DimensionStatCard(
        title = if (isArabic) "أعلى التصنيفات" else "Top Categories",
        stats = analytics.topCategoryStats.take(10),
        isArabic = isArabic,
      )
    }
    if (analytics.topBrands.isNotEmpty()) {
      item {
        DimensionStatCard(
          title = if (isArabic) "أعلى العلامات التجارية" else "Top Brands",
          stats = analytics.topBrands.take(10),
          isArabic = isArabic,
        )
      }
    }
    if (analytics.barriers.isNotEmpty()) {
      item {
        DimensionStatCard(
          title = if (isArabic) "عوائق تعذر الإصلاح (End of Life Barriers)" else "End-of-Life Repair Barriers",
          stats = analytics.barriers.take(10),
          isArabic = isArabic,
        )
      }
    }
    item {
      DimensionStatCard(
        title = if (isArabic) "التوزيع حسب الدول" else "Top Countries",
        stats = analytics.topCountries.take(10),
        isArabic = isArabic,
      )
    }
    item {
      DimensionStatCard(
        title = if (isArabic) "الاتجاه السنوي (2012–2026)" else "Yearly Trend (2012–2026)",
        stats = analytics.yearlyTrend.takeLast(8).reversed(),
        isArabic = isArabic,
      )
    }
  }

  if (showRollbackConfirm) {
    AlertDialog(
      onDismissRequest = { showRollbackConfirm = false },
      title = { Text(if (isArabic) "تأكيد التراجع ومسح قاعدة ORA المحلية" else "Confirm Local ORA DB Rollback") },
      text = {
        Text(
          if (isArabic) {
            "سيتم مسح السجلات المستوردة من open_repair_kb.db فقط. لن تتأثر قاعدة بيانات الورشة أو الفواتير أو العملاء بأي شكل."
          } else {
            "This only clears imported records in open_repair_kb.db. Workshop orders, customers, invoices, and inventory remain completely untouched."
          },
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showRollbackConfirm = false
            onConfirmRollback()
          },
          colors = ButtonDefaults.buttonColors(containerColor = sem.danger.accent),
        ) {
          Text(if (isArabic) "مسح الآن" else "Clear Local ORA DB")
        }
      },
      dismissButton = {
        TextButton(onClick = { showRollbackConfirm = false }) {
          Text(if (isArabic) "إلغاء" else "Cancel")
        }
      },
    )
  }
}

@Composable
private fun OutcomePill(
  label: String,
  value: String,
  container: androidx.compose.ui.graphics.Color,
  content: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    color = container,
    shape = RoundedCornerShape(10.dp),
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = content)
      Text(value, style = MaterialTheme.typography.titleSmall.tabular(), fontWeight = FontWeight.Bold, color = content)
    }
  }
}

@Composable
private fun DimensionStatCard(
  title: String,
  stats: List<OraDimensionStat>,
  isArabic: Boolean,
) {
  val sem = fixFlowSemanticColors()
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      val maxTotal = max(1, stats.maxOfOrNull { it.totalCount } ?: 1).toFloat()
      stats.forEachIndexed { idx, s ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = s.key.ifBlank { if (isArabic) "غير محدد" else "Unspecified" },
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium,
              modifier = Modifier.weight(1f),
            )
            Text(
              text = "${s.totalCount} (${s.fixedRatePct}% Fixed)",
              style = MaterialTheme.typography.labelMedium.tabular(),
              color = sem.teal.content,
              fontWeight = FontWeight.SemiBold,
            )
          }
          LinearProgressIndicator(
            progress = { (s.totalCount / maxTotal).coerceIn(0f, 1f) },
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(3.dp)),
            color = sem.teal.accent,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
          )
        }
        if (idx < stats.lastIndex) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
      }
    }
  }
}

@Composable
fun OpenRepairPitfallsTab(
  isArabic: Boolean,
  initialCategory: String = "",
  initialProblem: String = "",
) {
  val sem = fixFlowSemanticColors()
  var query by remember(initialProblem) { mutableStateOf(initialProblem.take(40)) }
  var selectedCategory by remember(initialCategory) {
    mutableStateOf(RepairPitfallsCatalog.mapWorkshopCategory(initialCategory))
  }
  var selectedSeverity by remember { mutableStateOf<PitfallSeverity?>(null) }

  val filtered = remember(query, selectedCategory, selectedSeverity) {
    RepairPitfallsCatalog.search(
      query = query,
      category = selectedCategory,
      severity = selectedSeverity,
    )
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("pitfalls_reference_list"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        color = sem.info.container.copy(alpha = 0.7f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, sem.info.accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().testTag("pitfalls_isolation_banner"),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Icons.Default.Shield, contentDescription = null, tint = sem.info.content, modifier = Modifier.size(20.dp))
          Text(
            text = if (isArabic) {
              "مرجع FixFlow الخاص لأعطال الورش الخفية ونقاط الفحص الأول — مفصول تماماً عن بيانات ORA (CC BY-SA 4.0) وسجلات العملاء."
            } else {
              "Proprietary FixFlow bench pitfalls reference — strictly isolated from Open Repair Alliance (CC BY-SA 4.0) datasets and workshop customer databases."
            },
            style = MaterialTheme.typography.bodySmall,
            color = sem.info.content,
          )
        }
      }
    }

    item {
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = {
          Text(if (isArabic) "ابحث عن عطل ظاهري أو سبب خفي أو فحص..." else "Search deceptive symptom, root cause, or bench check...")
        },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
          if (query.isNotBlank()) {
            IconButton(onClick = { query = "" }) {
              Icon(Icons.Default.Close, contentDescription = if (isArabic) "مسح" else "Clear")
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("pitfalls_search_input"),
      )
    }

    item {
      val categories = listOf(
        DeviceCategory.PHONE,
        DeviceCategory.TABLET,
        DeviceCategory.LAPTOP,
        DeviceCategory.CONSOLE,
        DeviceCategory.APPLIANCE,
        DeviceCategory.ELECTRONICS,
      )
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
          FilterChip(
            selected = selectedCategory == null,
            onClick = { selectedCategory = null },
            label = { Text(if (isArabic) "كل الأجهزة" else "All Devices") },
            modifier = Modifier.testTag("pitfalls_cat_ALL"),
          )
        }
        items(categories) { cat ->
          FilterChip(
            selected = selectedCategory == cat,
            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
            label = { Text(cat.label(isArabic)) },
            modifier = Modifier.testTag("pitfalls_cat_${cat.name}"),
          )
        }
      }
    }

    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
          FilterChip(
            selected = selectedSeverity == null,
            onClick = { selectedSeverity = null },
            label = { Text(if (isArabic) "كل المستويات" else "All Risk Levels") },
          )
        }
        items(PitfallSeverity.entries) { sev ->
          FilterChip(
            selected = selectedSeverity == sev,
            onClick = { selectedSeverity = if (selectedSeverity == sev) null else sev },
            label = { Text(sev.label(isArabic)) },
          )
        }
      }
    }

    if (filtered.isEmpty()) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Text(
            text = if (isArabic) "لا توجد نتائج مطابقة في مرجع الأعطال الخفية." else "No bench pitfalls matched the current filter.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      }
    } else {
      items(filtered, key = { it.id }) { entry ->
        val sevToken = when (entry.severity) {
          PitfallSeverity.HIGH_RISK -> sem.danger
          PitfallSeverity.DIAGNOSTIC_TRAP -> sem.warning
          PitfallSeverity.HANDLING_CAUTION -> sem.info
        }
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth().testTag("pitfall_card_${entry.id}"),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Default.BuildCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                Text(
                  text = entry.title(isArabic),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                )
              }
              Surface(color = sevToken.container, shape = RoundedCornerShape(8.dp)) {
                Text(
                  text = entry.severity.label(isArabic),
                  style = MaterialTheme.typography.labelSmall,
                  color = sevToken.content,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }

            Text(
              text = entry.category.label(isArabic),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
              fontWeight = FontWeight.SemiBold,
            )

            Text(
              text = "${if (isArabic) "العرض الظاهري" else "Apparent Symptom"}: ${entry.apparentSymptom(isArabic)}",
              style = MaterialTheme.typography.bodySmall,
            )
            Text(
              text = "${if (isArabic) "السبب الخفي المحتمل" else "Hidden Root Cause"}: ${entry.hiddenRootCause(isArabic)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Surface(color = sem.success.container.copy(alpha = 0.55f), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
              Text(
                text = "${if (isArabic) "نقطة الفحص الأولى" else "First Bench Check"}: ${entry.firstBenchCheck(isArabic)}",
                style = MaterialTheme.typography.bodySmall,
                color = sem.success.content,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(8.dp),
              )
            }

            Surface(color = sem.danger.container.copy(alpha = 0.6f), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top,
              ) {
                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = sem.danger.content, modifier = Modifier.size(16.dp))
                Text(
                  text = "${if (isArabic) "تنبيه السلامة" else "Safety Warning"}: ${entry.safetyWarning(isArabic)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = sem.danger.content,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun OpenRepairAiAndLicenseTab(
  state: OraUiState,
  isArabic: Boolean,
  onQuestionChange: (String) -> Unit,
  onAskAi: () -> Unit,
) {
  val sem = fixFlowSemanticColors()
  val attribution = state.analytics?.attribution ?: OraDatasetAttribution()

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("ora_ai_license_tab"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = sem.indigo.accent)
            Text(
              text = if (isArabic) "المساعد الذكي المستند إلى أدلة ORA" else "ORA-Grounded Repair Evidence AI",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }

          Surface(
            color = sem.info.container.copy(alpha = 0.6f),
            shape = RoundedCornerShape(10.dp),
          ) {
            Text(
              text = if (isArabic) {
                "تنبيه مهني: يعتمد المساعد على إحصاءات وتجارب Open Repair Alliance التاريخية فقط (EEE) ولا يخترع خطوات أو مخططات إلكترونية غير موثقة."
              } else {
                "Evidence guardrail: Grounds strictly on historical Open Repair Alliance EEE outcomes & barriers. Does not fabricate OEM steps or schematics."
              },
              style = MaterialTheme.typography.bodySmall,
              color = sem.info.content,
              modifier = Modifier.padding(10.dp),
            )
          }

          OutlinedTextField(
            value = state.aiQuestion,
            onValueChange = onQuestionChange,
            label = {
              Text(
                if (isArabic) "اسأل عن احتمالات النجاح أو عوائق الإصلاح التاريخية..." else "Ask about historical outcomes or repair barriers...",
              )
            },
            shape = RoundedCornerShape(12.dp),
            minLines = 2,
            maxLines = 4,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("ora_ai_question_input"),
          )

          Button(
            onClick = onAskAi,
            enabled = !state.isAiLoading,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("ora_ai_ask_button"),
          ) {
            if (state.isAiLoading) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
              Spacer(Modifier.width(8.dp))
            } else {
              Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
            }
            Text(
              if (isArabic) "تحليل الأدلة التاريخية عبر FixFlow Axiom" else "Analyze Historical Evidence with FixFlow Axiom",
            )
          }

          state.aiResult?.let { res ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val (bodyText, evidence, badgeText) = when (res) {
              is OraAiResult.AssistantGrounded -> Triple(
                res.answer,
                res.evidence,
                if (isArabic) "إجابة FixFlow Axiom موثقة بأدلة ORA" else "FixFlow Axiom Grounded in ORA Evidence",
              )
              is OraAiResult.DeterministicFallback -> Triple(
                res.summary,
                res.evidence,
                if (isArabic) "ملخص أدلة ORA الموثق (الوضع المحلي)" else "Verified Local ORA Evidence Summary",
              )
            }

            Surface(
              color = sem.success.container.copy(alpha = 0.55f),
              shape = RoundedCornerShape(8.dp),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = sem.success.content, modifier = Modifier.size(16.dp))
                Text(
                  text = "$badgeText • ${evidence.matchedRecordsCount} ${if (isArabic) "سجل مطابق" else "matched"} (${evidence.fixedRatePct}% Fixed)",
                  style = MaterialTheme.typography.labelMedium,
                  color = sem.success.content,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }

            if (res is OraAiResult.DeterministicFallback && res.note.isNotBlank()) {
              Text(
                text = if (isArabic) "سبب التحول للوضع المحلي: ${res.note}" else "Cloud AI status: ${res.note}",
                style = MaterialTheme.typography.labelSmall,
                color = sem.warning.content,
              )
            }

            Text(
              text = bodyText,
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.testTag("ora_ai_response_text"),
            )
          }
        }
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, sem.teal.accent.copy(alpha = 0.5f)),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.testTag("ora_license_card"),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Verified, contentDescription = null, tint = sem.teal.accent)
            Text(
              text = if (isArabic) "الترخيص والإسناد الرسمي (CC BY-SA 4.0)" else "Official License & Attribution (CC BY-SA 4.0)",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }

          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text("Data source: Open Repair Alliance.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
              Text("Dataset: ${attribution.datasetName} (${attribution.datasetVersion}, ${attribution.dataUpdatedLabel}).", style = MaterialTheme.typography.bodySmall)
              Text("License: CC BY-SA 4.0 (${attribution.licenseName}).", style = MaterialTheme.typography.bodySmall)
              Text("Source: ${attribution.sourceUrl}", style = MaterialTheme.typography.bodySmall)
              Text("License URL: ${attribution.licenseUrl}", style = MaterialTheme.typography.bodySmall)
            }
          }

          Text(
            text = "SHA-256: ${attribution.archiveSha256}",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = if (isArabic) {
              "تخضع بيانات Open Repair Alliance وأي تعديلات أو مشتقات مباشرة منها لترخيص CC BY-SA 4.0 مع الحفاظ على فصلها الكامل عن سجلات العملاء والفواتير الخاصة بالورشة."
            } else {
              "Open Repair Alliance records and ShareAlike derivatives remain strictly under CC BY-SA 4.0 and isolated from private FixFlow workshop/customer databases."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}
