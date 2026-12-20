package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.i18n.KnowledgeHubStrings
import com.example.i18n.LocalAppStrings
import com.example.knowledge.FaultTaxonomyEntry
import com.example.knowledge.KnowledgeBaseStats
import com.example.knowledge.KnowledgePricingFormatter
import com.example.knowledge.RepairabilityIndexRecord
import com.example.knowledge.SparePartPricingRecord
import com.example.knowledge.WorkshopIntelligenceRepository
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RepairabilityExplorerTab(
  intelligenceRepo: WorkshopIntelligenceRepository,
  stats: KnowledgeBaseStats,
  kStrings: KnowledgeHubStrings,
  isArabic: Boolean,
  onSendToVisionTriage: (category: String, brand: String, model: String) -> Unit,
) {
  val appStrings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  var query by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf<String?>(null) }
  var records by remember { mutableStateOf<List<RepairabilityIndexRecord>>(emptyList()) }

  LaunchedEffect(query, selectedCategory, stats.repairabilityTotal) {
    records = intelligenceRepo.searchRepairability(
      query = query,
      categoryFilter = selectedCategory,
      limit = 150,
    )
  }

  Column(modifier = Modifier.fillMaxSize().testTag("repairability_explorer_tab")) {
    Column(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text(kStrings.searchRepairabilityHint) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
          if (query.isNotEmpty()) {
            IconButton(onClick = { query = "" }) {
              Icon(Icons.Default.Close, contentDescription = appStrings.cancel)
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("repairability_search_input"),
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        FilterChip(
          selected = selectedCategory == null,
          onClick = { selectedCategory = null },
          label = { Text("${appStrings.allStatuses} (${stats.repairabilityTotal})") },
        )
        listOf("Smartphone", "TV", "Laptop", "Mower").forEach { cat ->
          val count = stats.repairabilityCategories[cat] ?: 0
          FilterChip(
            selected = selectedCategory == cat,
            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
            label = { Text("${localizedCategoryName(cat, isArabic)} ($count)") },
            modifier = Modifier.testTag("repairability_cat_chip_$cat"),
          )
        }
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      itemsIndexed(records, key = { idx, rec -> "$idx-${rec.category}-${rec.sourcePage}-${rec.model}" }) { _, rec ->
        val tone = when (rec.difficulty.lowercase()) {
          "easy" -> sem.success
          "hard" -> sem.danger
          else -> sem.warning
        }
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.medium,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = categoryIcon(rec.category),
                contentDescription = rec.category,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(26.dp),
              )
              if (rec.imageUrl.isNotBlank()) {
                AsyncImage(
                  model = rec.imageUrl,
                  contentDescription = "${rec.normalizedBrand} ${rec.model}",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)),
                )
              }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "${rec.normalizedBrand} • ${rec.model}",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                Surface(color = tone.container, shape = RoundedCornerShape(8.dp)) {
                  Text(
                    text = rec.scoreFormatted(),
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = tone.content,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
              }

              LinearProgressIndicator(
                progress = { (rec.repairabilityScore / rec.maxScore).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(6.dp)
                  .clip(RoundedCornerShape(4.dp)),
                color = tone.accent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "${localizedCategoryName(rec.category, isArabic)} • ${rec.localizedDifficulty(isArabic)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                  onClick = { onSendToVisionTriage(rec.category, rec.normalizedBrand, rec.model) },
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                  modifier = Modifier.heightIn(min = 48.dp),
                ) {
                  Text(
                    text = if (isArabic) "معاينة / تسعير" else "Inspect",
                    style = MaterialTheme.typography.labelMedium,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FaultsAndPartsTab(
  intelligenceRepo: WorkshopIntelligenceRepository,
  stats: KnowledgeBaseStats,
  currencyCode: String,
  kStrings: KnowledgeHubStrings,
  isArabic: Boolean,
) {
  val appStrings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  var query by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf<String?>(null) }
  var showPartsMode by remember { mutableStateOf(false) }
  var faults by remember { mutableStateOf<List<FaultTaxonomyEntry>>(emptyList()) }
  var parts by remember { mutableStateOf<List<SparePartPricingRecord>>(emptyList()) }

  LaunchedEffect(query, selectedCategory, stats.faultsTotal, stats.partsPricingTotal) {
    faults = intelligenceRepo.searchFaults(query, selectedCategory)
    parts = intelligenceRepo.searchPartsPricing(query, selectedCategory)
  }

  Column(modifier = Modifier.fillMaxSize().testTag("faults_and_parts_tab")) {
    Column(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = !showPartsMode,
          onClick = { showPartsMode = false },
          label = { Text("${kStrings.faultPlaybooksFilter} (${faults.size})") },
          modifier = Modifier.testTag("mode_faults_chip"),
        )
        FilterChip(
          selected = showPartsMode,
          onClick = { showPartsMode = true },
          label = { Text("${kStrings.partsPricingFilter} (${parts.size})") },
          modifier = Modifier.testTag("mode_parts_pricing_chip"),
        )
      }

      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text(kStrings.searchFaultsPartsHint) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
          if (query.isNotEmpty()) {
            IconButton(onClick = { query = "" }) {
              Icon(Icons.Default.Close, contentDescription = appStrings.cancel)
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("faults_parts_search_input"),
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        FilterChip(
          selected = selectedCategory == null,
          onClick = { selectedCategory = null },
          label = { Text(appStrings.allStatuses) },
        )
        listOf("Smartphone", "Laptop", "TV", "Mower").forEach { cat ->
          FilterChip(
            selected = selectedCategory == cat,
            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
            label = { Text(localizedCategoryName(cat, isArabic)) },
          )
        }
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (!showPartsMode) {
        items(faults, key = { it.id }) { fault ->
          FaultPlaybookCard(
            fault = fault,
            intelligenceRepo = intelligenceRepo,
            fxRates = stats.fxRatesFromUsd,
            currencyCode = currencyCode,
            isArabic = isArabic,
            kStrings = kStrings,
          )
        }
      } else {
        items(parts, key = { it.id }) { part ->
          PartPricingCard(
            part = part,
            fxRates = stats.fxRatesFromUsd,
            currencyCode = currencyCode,
            kStrings = kStrings,
            isArabic = isArabic,
          )
        }
        item {
          Surface(
            color = sem.info.container,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = kStrings.dbSourcesFooter,
              style = MaterialTheme.typography.labelSmall,
              color = sem.info.content,
              modifier = Modifier.padding(12.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun FaultPlaybookCard(
  fault: FaultTaxonomyEntry,
  intelligenceRepo: WorkshopIntelligenceRepository,
  fxRates: Map<String, Double>,
  currencyCode: String,
  isArabic: Boolean,
  kStrings: KnowledgeHubStrings,
) {
  val sem = fixFlowSemanticColors()
  var expanded by remember { mutableStateOf(false) }
  val sevTone = when (fault.severity.uppercase()) {
    "CRITICAL", "HIGH" -> sem.danger
    "LOW" -> sem.success
    else -> sem.warning
  }

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clickable { expanded = !expanded }
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) {
            Text(
              text = "${localizedCategoryName(fault.category, isArabic)} • ${fault.subsystem}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
          Surface(color = sevTone.container, shape = RoundedCornerShape(6.dp)) {
            Text(
              text = fault.severity,
              style = MaterialTheme.typography.labelSmall,
              color = sevTone.content,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            )
          }
        }
        Icon(
          imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Text(fault.title(isArabic), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      Text(
        text = "${kStrings.estDurationLabel}: ~${fault.estimatedMinutes} min • ${fault.complexity}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      AnimatedVisibility(visible = expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          BulletSection(
            title = if (isArabic) "مؤشرات المعاينة البصرية" else "Visual Cues",
            items = fault.visualCues(isArabic),
          )
          BulletSection(
            title = kStrings.benchChecksTitle,
            items = fault.benchTests(isArabic),
          )
          BulletSection(
            title = kStrings.rootCausesTitle,
            items = fault.probableCauses(isArabic),
          )
          BulletSection(
            title = if (isArabic) "خطوات الإصلاح القياسية" else "Repair Procedure",
            items = fault.repairProcedure(isArabic),
          )
          if (fault.requiredTools.isNotEmpty()) {
            Text(
              text = "${if (isArabic) "الأدوات المطلوبة" else "Tools"}: ${fault.requiredTools.joinToString(", ")}",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.secondary,
            )
          }
          val linkedParts = fault.recommendedPartIds.mapNotNull { intelligenceRepo.partById(it) }
          if (linkedParts.isNotEmpty()) {
            Text(kStrings.partsPricingTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            linkedParts.forEach { part ->
              Text(
                text = "• ${part.name(isArabic)}: ${KnowledgePricingFormatter.formatUsdRange(part.totalMinUsd, part.totalMaxUsd, currencyCode, fxRates)}",
                style = MaterialTheme.typography.bodySmall.tabular(),
              )
            }
          }
          if (fault.safetyWarning(isArabic).isNotBlank()) {
            Surface(color = sem.warning.container, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
              Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = sem.warning.content, modifier = Modifier.size(16.dp))
                Text(fault.safetyWarning(isArabic), style = MaterialTheme.typography.bodySmall, color = sem.warning.content)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun PartPricingCard(
  part: SparePartPricingRecord,
  fxRates: Map<String, Double>,
  currencyCode: String,
  kStrings: KnowledgeHubStrings,
  isArabic: Boolean,
) {
  val sem = fixFlowSemanticColors()
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) {
          Text(
            text = "${part.brandScope} • ${part.partType}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
        Surface(color = sem.teal.container, shape = RoundedCornerShape(6.dp)) {
          Text(
            text = "~${part.estimatedMinutes} min • ${part.warrantyDaysRecommended}d",
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = sem.teal.content,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }

      Text(part.name(isArabic), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      PriceLine(kStrings.aftermarketLabel, KnowledgePricingFormatter.formatUsdRange(part.aftermarketMinUsd, part.aftermarketMaxUsd, currencyCode, fxRates))
      PriceLine(kStrings.oemServiceLabel, KnowledgePricingFormatter.formatUsdRange(part.oemMinUsd, part.oemMaxUsd, currencyCode, fxRates))
      PriceLine(kStrings.laborEstimateLabel, KnowledgePricingFormatter.formatUsdRange(part.laborMinUsd, part.laborMaxUsd, currencyCode, fxRates))
      PriceLine(
        label = kStrings.estQuoteTotalLabel,
        value = KnowledgePricingFormatter.formatUsdRange(part.totalMinUsd, part.totalMaxUsd, currencyCode, fxRates),
        emphasize = true,
      )

      if (part.notes(isArabic).isNotBlank()) {
        Text(
          text = part.notes(isArabic),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun PriceLine(label: String, value: String, emphasize: Boolean = false) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Normal,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall.tabular(),
      fontWeight = if (emphasize) FontWeight.Bold else FontWeight.SemiBold,
      color = if (emphasize) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
internal fun BulletSection(title: String, items: List<String>) {
  if (items.isEmpty()) return
  Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
    Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    items.forEach { line ->
      Text("• $line", style = MaterialTheme.typography.bodySmall)
    }
  }
}

internal fun localizedCategoryName(category: String, isArabic: Boolean): String {
  if (!isArabic) return category
  return when (category.lowercase()) {
    "smartphone" -> "هاتف ذكي"
    "laptop" -> "لابتوب"
    "tv" -> "تلفاز"
    "mower" -> "جزازة روبوتية"
    else -> category
  }
}

internal fun categoryIcon(category: String) = when (category.lowercase()) {
  "smartphone" -> Icons.Default.PhoneAndroid
  "laptop" -> Icons.Default.Laptop
  "tv" -> Icons.Default.Tv
  "mower" -> Icons.Default.Yard
  else -> Icons.Default.Devices
}
