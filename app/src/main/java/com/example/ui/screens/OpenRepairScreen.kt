package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ora.OraRepairRecord
import com.example.data.ora.OraScope
import com.example.ui.OraKnowledgeViewModel
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OpenRepairScreen(
  viewModel: OraKnowledgeViewModel,
  isArabic: Boolean,
  initialCategory: String = "",
  initialBrand: String = "",
  initialProblem: String = "",
  onBack: () -> Unit,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val sem = fixFlowSemanticColors()
  var selectedTab by rememberSaveable { mutableIntStateOf(0) }
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(initialCategory, initialBrand, initialProblem) {
    if (initialCategory.isNotBlank() || initialBrand.isNotBlank() || initialProblem.isNotBlank()) {
      viewModel.prefillFromOrder(
        workshopCategory = initialCategory,
        brand = initialBrand,
        problem = initialProblem,
        isArabic = isArabic,
      )
    }
  }

  LaunchedEffect(state.statusMessage) {
    val msg = state.statusMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearStatusMessage()
    }
  }

  val zipLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      viewModel.importLocalZip(uri, isArabic)
    }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        title = {
          Column {
            Text(
              text = if (isArabic) "قاعدة معرفة Open Repair" else "Open Repair Knowledge Base",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Open Repair Data v0.3 • CC BY-SA 4.0",
              style = MaterialTheme.typography.labelSmall,
              color = sem.teal.content,
            )
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("ora_back_button")) {
            Icon(
              Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = if (isArabic) "رجوع" else "Back",
            )
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .testTag("ora_knowledge_screen"),
    ) {
      if (selectedTab != 3) {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FilterChip(
                selected = state.scope == OraScope.EEE,
                onClick = { viewModel.selectScope(OraScope.EEE) },
                leadingIcon = { Icon(Icons.Default.Devices, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = {
                  Text(
                    text = if (isArabic) "EEE الأجهزة الإلكترونية (416,282)" else "EEE Electronics (416,282)",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                modifier = Modifier
                  .weight(1f)
                  .testTag("ora_scope_eee_chip"),
              )
              FilterChip(
                selected = state.scope == OraScope.NON_EEE,
                onClick = { viewModel.selectScope(OraScope.NON_EEE) },
                leadingIcon = { Icon(Icons.Default.Handyman, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = {
                  Text(
                    text = if (isArabic) "Non-EEE معزولة (203,591)" else "Non-EEE Isolated (203,591)",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                modifier = Modifier
                  .weight(1f)
                  .testTag("ora_scope_noneee_chip"),
              )
            }

            state.prefilledOrderLabel?.let { label ->
              Surface(
                color = sem.info.container,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = if (isArabic) "سياق أمر الصيانة: $label" else "Order context: $label",
                  style = MaterialTheme.typography.labelMedium,
                  color = sem.info.content,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }

      SecondaryTabRow(selectedTabIndex = selectedTab) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          text = { Text(if (isArabic) "البحث والسجلات" else "Search & Cases", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          modifier = Modifier.testTag("ora_tab_search"),
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          text = { Text(if (isArabic) "التحليلات والمحلي" else "Analytics & DB", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          modifier = Modifier.testTag("ora_tab_analytics"),
        )
        Tab(
          selected = selectedTab == 2,
          onClick = { selectedTab = 2 },
          text = { Text(if (isArabic) "الذكاء والترخيص" else "AI & License", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          modifier = Modifier.testTag("ora_tab_ai"),
        )
        Tab(
          selected = selectedTab == 3,
          onClick = { selectedTab = 3 },
          text = { Text(if (isArabic) "أعطال خفية" else "Pitfalls", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          modifier = Modifier.testTag("ora_tab_pitfalls"),
        )
      }

      when (selectedTab) {
        0 -> OraSearchTab(
          viewModel = viewModel,
          isArabic = isArabic,
        )
        1 -> OpenRepairAnalyticsTab(
          state = state,
          isArabic = isArabic,
          onPickZipClick = {
            zipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
          },
          onConfirmRollback = { viewModel.rollbackLocalOraDb(isArabic) },
        )
        2 -> OpenRepairAiAndLicenseTab(
          state = state,
          isArabic = isArabic,
          onQuestionChange = { viewModel.updateAiQuestion(it) },
          onAskAi = { viewModel.askAiAssistant(isArabic) },
        )
        else -> OpenRepairPitfallsTab(
          isArabic = isArabic,
          initialCategory = initialCategory,
          initialProblem = initialProblem,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OraSearchTab(
  viewModel: OraKnowledgeViewModel,
  isArabic: Boolean,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val sem = fixFlowSemanticColors()
  val filter = state.filter
  val analytics = state.analytics
  val result = state.searchResult

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("ora_search_tab"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = filter.query,
          onValueChange = { viewModel.updateFilter(query = it) },
          label = {
            Text(
              if (isArabic) "ابحث في الأعطال أو الفئات أو الماركات..." else "Search symptoms, categories, brands...",
            )
          },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          trailingIcon = {
            if (filter.query.isNotBlank()) {
              IconButton(onClick = {
                viewModel.updateFilter(query = "")
                viewModel.runSearch()
              }) {
                Icon(Icons.Default.Close, contentDescription = if (isArabic) "مسح" else "Clear")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = { viewModel.runSearch() }),
          modifier = Modifier
            .weight(1f)
            .testTag("ora_search_input"),
        )
        Button(
          onClick = { viewModel.runSearch() },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .height(54.dp)
            .testTag("ora_search_button"),
        ) {
          Text(if (isArabic) "بحث" else "Go")
        }
      }
    }

    item {
      val statuses = listOf("Fixed", "Repairable", "End of life", "Unknown")
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
          FilterChip(
            selected = filter.repairStatus == null,
            onClick = {
              viewModel.updateFilter(repairStatus = "")
              viewModel.runSearch()
            },
            label = { Text(if (isArabic) "كل الحالات" else "All Statuses") },
          )
        }
        items(statuses) { st ->
          FilterChip(
            selected = filter.repairStatus == st,
            onClick = {
              val next = if (filter.repairStatus == st) "" else st
              viewModel.updateFilter(repairStatus = next)
              viewModel.runSearch()
            },
            label = { Text(st) },
          )
        }
      }
    }

    if (analytics != null && analytics.categories.isNotEmpty()) {
      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          item {
            FilterChip(
              selected = filter.productCategory == null,
              onClick = {
                viewModel.updateFilter(productCategory = "")
                viewModel.runSearch()
              },
              label = { Text(if (isArabic) "كل الفئات" else "All Categories") },
            )
          }
          items(analytics.categories.take(24)) { cat ->
            FilterChip(
              selected = filter.productCategory.equals(cat.productCategory, ignoreCase = true),
              onClick = {
                val next = if (filter.productCategory.equals(cat.productCategory, ignoreCase = true)) "" else cat.productCategory
                viewModel.updateFilter(productCategory = next)
                viewModel.runSearch()
              },
              label = {
                Text(if (isArabic && cat.nameAr.isNotBlank()) "${cat.nameAr} (${cat.recordCount})" else "${cat.productCategory} (${cat.recordCount})")
              },
            )
          }
        }
      }
    }

    if (analytics != null && analytics.topBrands.isNotEmpty()) {
      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          item {
            FilterChip(
              selected = filter.brand == null,
              onClick = {
                viewModel.updateFilter(brand = "")
                viewModel.runSearch()
              },
              label = { Text(if (isArabic) "كل العلامات" else "All Brands") },
            )
          }
          items(analytics.topBrands.take(14)) { br ->
            FilterChip(
              selected = filter.brand.equals(br.key, ignoreCase = true),
              onClick = {
                val next = if (filter.brand.equals(br.key, ignoreCase = true)) "" else br.key
                viewModel.updateFilter(brand = next)
                viewModel.runSearch()
              },
              label = { Text("${br.key} (${br.totalCount})") },
            )
          }
        }
      }
    }

    if (state.isLoading) {
      item {
        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
          CircularProgressIndicator()
        }
      }
    } else if (result != null) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.testTag("ora_search_summary_card"),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = if (isArabic) {
                  "السجلات المطابقة: ${result.matchedCount} من ${result.totalDatasetRowsInScope}"
                } else {
                  "Matched: ${result.matchedCount} of ${result.totalDatasetRowsInScope}"
                },
                style = MaterialTheme.typography.titleSmall.tabular(),
                fontWeight = FontWeight.Bold,
              )
              if (filter.productCategory != null || filter.brand != null || filter.repairStatus != null || filter.query.isNotBlank()) {
                TextButton(onClick = { viewModel.clearFilters() }) {
                  Text(if (isArabic) "إعادة ضبط" else "Reset")
                }
              }
            }

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Surface(color = sem.success.container, shape = RoundedCornerShape(8.dp)) {
                Text(
                  text = "Fixed: ${result.fixedRatePct}% (${result.fixedCount})",
                  style = MaterialTheme.typography.labelMedium.tabular(),
                  color = sem.success.content,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
              Surface(color = sem.info.container, shape = RoundedCornerShape(8.dp)) {
                Text(
                  text = "Recoverable: ${result.recoverableRatePct}%",
                  style = MaterialTheme.typography.labelMedium.tabular(),
                  color = sem.info.content,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
              Surface(color = sem.neutral.container, shape = RoundedCornerShape(8.dp)) {
                Text(
                  text = if (result.usingFullLocalSqlite) {
                    if (isArabic) "مصدر: SQLite المحلي الكامل" else "Source: Full Local SQLite"
                  } else {
                    if (isArabic) "مصدر: الملخص الموثق + حالات تمثيلية" else "Source: Verified Rollup + Sample Cases"
                  },
                  style = MaterialTheme.typography.labelSmall,
                  color = sem.neutral.content,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }

            result.matchedCategoryBrandStat?.let { cb ->
              Text(
                text = if (isArabic) {
                  "إحصاء الفئة الكامل (${cb.productCategory} • ${cb.brand}): ${cb.totalCount} سجل، نجاح ${cb.fixedRatePct}%"
                } else {
                  "Full Category+Brand rollup (${cb.productCategory} • ${cb.brand}): ${cb.totalCount} records, ${cb.fixedRatePct}% Fixed"
                },
                style = MaterialTheme.typography.bodySmall,
                color = sem.teal.content,
                fontWeight = FontWeight.Medium,
              )
            }

            if (result.unknownBrandCount > 0 || result.missingProblemCount > 0) {
              Text(
                text = if (isArabic) {
                  "تنبيه جودة في العينة المعروضة: علامة غير معروفة=${result.unknownBrandCount} • وصف عطل مفقود=${result.missingProblemCount}"
                } else {
                  "Sample caveat: unknown brand=${result.unknownBrandCount} • missing problem text=${result.missingProblemCount}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      if (result.records.isEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            Text(
              text = if (isArabic) {
                "لم تطابق العينة التمثيلية السريعَة هذا البحث المحدد. جرّب تخفيف الفلاتر أو استيراد ملف ZIP المحلي الكامل (619,873 سجل) من تبويب التحليلات."
              } else {
                "No representative cases matched this narrow filter. Try broadening filters or importing the full ORA .zip locally in the Analytics tab."
              },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      } else {
        items(result.records, key = { it.id }) { rec ->
          OraRepairRecordCard(record = rec, isArabic = isArabic)
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OraRepairRecordCard(
  record: OraRepairRecord,
  isArabic: Boolean,
) {
  val sem = fixFlowSemanticColors()
  val statusToken = when (record.repairStatus) {
    "Fixed" -> sem.success
    "Repairable" -> sem.info
    "End of life" -> sem.danger
    else -> sem.neutral
  }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${record.productCategory}${if (record.brand.isNotBlank()) " • ${record.brand}" else ""}",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f),
        )
        Surface(color = statusToken.container, shape = RoundedCornerShape(8.dp)) {
          Text(
            text = record.repairStatus,
            style = MaterialTheme.typography.labelSmall,
            color = statusToken.content,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      Text(
        text = record.problem.ifBlank { if (isArabic) "(بدون وصف نصي للعطل في السجل الأصلي)" else "(No problem description in source record)" },
        style = MaterialTheme.typography.bodyMedium,
        color = if (record.problem.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
      )

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = "ID: ${record.id}",
          style = MaterialTheme.typography.labelSmall.tabular(),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "${record.country} • ${record.eventDate}",
          style = MaterialTheme.typography.labelSmall.tabular(),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = record.dataProvider,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (record.repairBarrier.isNotBlank()) {
          Surface(color = sem.warning.container, shape = RoundedCornerShape(6.dp)) {
            Text(
              text = record.repairBarrier,
              style = MaterialTheme.typography.labelSmall,
              color = sem.warning.content,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }
        if (record.yearAnomalyFlag || record.ageAnomalyFlag) {
          Surface(color = sem.danger.container, shape = RoundedCornerShape(6.dp)) {
            Row(
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(Icons.Default.WarningAmber, contentDescription = null, tint = sem.danger.content, modifier = Modifier.size(12.dp))
              Text(
                text = if (isArabic) "قيمة سنة/عمر شاذة موسومة" else "Flagged year/age anomaly",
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
