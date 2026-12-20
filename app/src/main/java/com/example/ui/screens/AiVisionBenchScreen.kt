package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.ai.VisionBenchAiState
import com.example.ai.VisionBenchDiagnosis
import com.example.i18n.KnowledgeHubI18n
import com.example.i18n.KnowledgeHubStrings
import com.example.i18n.LocalAppStrings
import com.example.knowledge.KnowledgeBaseStats
import com.example.knowledge.KnowledgePricingFormatter
import com.example.knowledge.WorkshopIntelligenceRepository
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiVisionBenchScreen(
  initialTab: Int = 0,
  languageCode: String,
  currencyCode: String,
  stats: KnowledgeBaseStats,
  visionState: VisionBenchAiState,
  intelligenceRepo: WorkshopIntelligenceRepository,
  onBack: () -> Unit,
  onRunVisionAi: (imageUri: Uri?, category: String, brand: String, model: String, symptom: String) -> Unit,
  onClearVisionState: () -> Unit,
  onCreateOrderFromDiagnosis: (VisionBenchDiagnosis, Uri?) -> Unit,
  onShowMessage: (String) -> Unit,
) {
  val appStrings = LocalAppStrings.current
  val kStrings = remember(languageCode) { KnowledgeHubI18n.forLanguage(languageCode) }
  val isArabic = languageCode == "ar"

  var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
  var selectedCategory by remember { mutableStateOf("Smartphone") }
  var brandHint by remember { mutableStateOf("") }
  var modelHint by remember { mutableStateOf("") }
  var symptomHint by remember { mutableStateOf("") }
  var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        title = {
          Column {
            Text(kStrings.studioTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(kStrings.studioSubtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("vision_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = appStrings.close)
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .testTag("ai_vision_bench_screen"),
    ) {
      KnowledgeTelemetryBanner(stats = stats, isArabic = isArabic)

      TabRow(selectedTabIndex = selectedTab) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          text = { Text(kStrings.tabVisionAi, maxLines = 1, overflow = TextOverflow.Ellipsis) },
          modifier = Modifier.testTag("vision_tab_ai"),
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          text = { Text("${kStrings.tabRepairability} (${stats.repairabilityTotal})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
          modifier = Modifier.testTag("vision_tab_repairability"),
        )
        Tab(
          selected = selectedTab == 2,
          onClick = { selectedTab = 2 },
          text = { Text(kStrings.tabFaultsPricing, maxLines = 1, overflow = TextOverflow.Ellipsis) },
          modifier = Modifier.testTag("vision_tab_faults_pricing"),
        )
      }

      when (selectedTab) {
        0 -> VisionAiTriageTab(
          kStrings = kStrings,
          currencyCode = currencyCode,
          stats = stats,
          visionState = visionState,
          isArabic = isArabic,
          selectedCategory = selectedCategory,
          onCategoryChange = { selectedCategory = it },
          brandHint = brandHint,
          onBrandChange = { brandHint = it },
          modelHint = modelHint,
          onModelChange = { modelHint = it },
          symptomHint = symptomHint,
          onSymptomChange = { symptomHint = it },
          selectedPhotoUri = selectedPhotoUri,
          onPhotoSelected = { selectedPhotoUri = it },
          onRunVisionAi = {
            onRunVisionAi(selectedPhotoUri, selectedCategory, brandHint, modelHint, symptomHint)
          },
          onClearVisionState = onClearVisionState,
          onCreateOrderFromDiagnosis = onCreateOrderFromDiagnosis,
          onShowMessage = onShowMessage,
        )
        1 -> RepairabilityExplorerTab(
          intelligenceRepo = intelligenceRepo,
          stats = stats,
          kStrings = kStrings,
          isArabic = isArabic,
          onSendToVisionTriage = { cat, brand, model ->
            selectedCategory = cat
            brandHint = brand
            modelHint = model
            selectedTab = 0
          },
        )
        else -> FaultsAndPartsTab(
          intelligenceRepo = intelligenceRepo,
          stats = stats,
          currencyCode = currencyCode,
          kStrings = kStrings,
          isArabic = isArabic,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KnowledgeTelemetryBanner(stats: KnowledgeBaseStats, isArabic: Boolean) {
  val sem = fixFlowSemanticColors()
  Surface(
    color = MaterialTheme.colorScheme.surface,
    modifier = Modifier.fillMaxWidth().testTag("knowledge_telemetry_banner"),
  ) {
    FlowRow(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Surface(color = sem.teal.container, shape = RoundedCornerShape(8.dp)) {
        Text(
          text = if (isArabic) "مؤشر الإصلاح: ${stats.repairabilityTotal} جهاز" else "Repairability DB: ${stats.repairabilityTotal}",
          style = MaterialTheme.typography.labelSmall.tabular(),
          color = sem.teal.content,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }
      Surface(color = sem.info.container, shape = RoundedCornerShape(8.dp)) {
        Text(
          text = if (isArabic) "دليل الأعطال: ${stats.faultsTotal}" else "Fault Playbooks: ${stats.faultsTotal}",
          style = MaterialTheme.typography.labelSmall.tabular(),
          color = sem.info.content,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }
      Surface(color = sem.success.container, shape = RoundedCornerShape(8.dp)) {
        Text(
          text = if (isArabic) "أسعار القطع: ${stats.partsPricingTotal}" else "Parts Pricing: ${stats.partsPricingTotal}",
          style = MaterialTheme.typography.labelSmall.tabular(),
          color = sem.success.content,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VisionAiTriageTab(
  kStrings: KnowledgeHubStrings,
  currencyCode: String,
  stats: KnowledgeBaseStats,
  visionState: VisionBenchAiState,
  isArabic: Boolean,
  selectedCategory: String,
  onCategoryChange: (String) -> Unit,
  brandHint: String,
  onBrandChange: (String) -> Unit,
  modelHint: String,
  onModelChange: (String) -> Unit,
  symptomHint: String,
  onSymptomChange: (String) -> Unit,
  selectedPhotoUri: Uri?,
  onPhotoSelected: (Uri?) -> Unit,
  onRunVisionAi: () -> Unit,
  onClearVisionState: () -> Unit,
  onCreateOrderFromDiagnosis: (VisionBenchDiagnosis, Uri?) -> Unit,
  onShowMessage: (String) -> Unit,
) {
  val context = LocalContext.current
  val appStrings = LocalAppStrings.current
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

  val galleryLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) onPhotoSelected(uri)
  }

  val cameraLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicture(),
  ) { success ->
    if (success) {
      pendingCameraUri?.let(onPhotoSelected)
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("vision_ai_triage_tab"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
              onClick = {
                val uri = createTempCaptureUri(context)
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("vision_camera_button"),
            ) {
              Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(kStrings.takePhoto, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
              onClick = {
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("vision_gallery_button"),
            ) {
              Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(kStrings.pickPhoto, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }

          if (selectedPhotoUri != null) {
            Box(modifier = Modifier.fillMaxWidth().height(190.dp)) {
              AsyncImage(
                model = selectedPhotoUri,
                contentDescription = appStrings.devicePhotos,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
              )
              IconButton(
                onClick = { onPhotoSelected(null) },
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
              ) {
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)) {
                  Icon(
                    Icons.Default.Close,
                    contentDescription = kStrings.removePhoto,
                    modifier = Modifier.padding(6.dp).size(18.dp),
                  )
                }
              }
            }
          }

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            listOf("Smartphone", "Laptop", "TV", "Mower").forEach { cat ->
              FilterChip(
                selected = selectedCategory == cat,
                onClick = { onCategoryChange(cat) },
                label = { Text(localizedCategoryName(cat, isArabic)) },
                modifier = Modifier.testTag("vision_cat_chip_$cat"),
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = brandHint,
              onValueChange = onBrandChange,
              label = { Text(kStrings.brandHintLabel) },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).testTag("vision_brand_input"),
            )
            OutlinedTextField(
              value = modelHint,
              onValueChange = onModelChange,
              label = { Text(kStrings.modelHintLabel) },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).testTag("vision_model_input"),
            )
          }

          OutlinedTextField(
            value = symptomHint,
            onValueChange = onSymptomChange,
            label = { Text(kStrings.symptomHintLabel) },
            minLines = 2,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("vision_symptom_input"),
          )

          Button(
            onClick = onRunVisionAi,
            enabled = visionState !is VisionBenchAiState.Loading,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("vision_run_ai_button"),
          ) {
            Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(kStrings.analyzeDeviceCta, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    when (visionState) {
      VisionBenchAiState.Idle -> Unit
      VisionBenchAiState.Loading -> {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = MaterialTheme.shapes.medium,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
              Text(kStrings.analyzingVisionStatus, style = MaterialTheme.typography.bodyMedium)
            }
          }
        }
      }
      is VisionBenchAiState.Error -> {
        item {
          val sem = fixFlowSemanticColors()
          Card(
            colors = CardDefaults.cardColors(containerColor = sem.danger.container),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.testTag("vision_ai_error_card"),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = sem.danger.content)
                Text(visionState.message, style = MaterialTheme.typography.bodyMedium, color = sem.danger.content)
              }
              OutlinedButton(
                onClick = onRunVisionAi,
                modifier = Modifier.heightIn(min = 48.dp),
              ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(appStrings.aiRetryButton)
              }
            }
          }
        }
      }
      is VisionBenchAiState.Success -> {
        item {
          VisionResultCard(
            result = visionState,
            currencyCode = currencyCode,
            fxRates = stats.fxRatesFromUsd,
            kStrings = kStrings,
            isArabic = isArabic,
            onShareDraft = { draft ->
              runCatching {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_TEXT, draft)
                }
                context.startActivity(Intent.createChooser(sendIntent, appStrings.aiCopyDraftButton))
              }.onFailure { onShowMessage(it.message ?: appStrings.errorGeneric) }
            },
            onCreateOrder = { onCreateOrderFromDiagnosis(visionState.diagnosis, selectedPhotoUri) },
            onDismiss = onClearVisionState,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VisionResultCard(
  result: VisionBenchAiState.Success,
  currencyCode: String,
  fxRates: Map<String, Double>,
  kStrings: KnowledgeHubStrings,
  isArabic: Boolean,
  onShareDraft: (String) -> Unit,
  onCreateOrder: () -> Unit,
  onDismiss: () -> Unit,
) {
  val appStrings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  val d = result.diagnosis

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, sem.teal.accent.copy(alpha = 0.55f)),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.testTag("vision_ai_result_card"),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = sem.teal.accent)
          Column {
            Text(
              text = listOf(d.detectedBrand, d.detectedModel).filter { it.isNotBlank() }.joinToString(" ")
                .ifBlank { localizedCategoryName(d.detectedCategory, isArabic) },
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "${d.detectedCategory} • ${d.modelUsed}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Default.Close, contentDescription = appStrings.close)
        }
      }

      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (d.estimatedQuoteMaxUsd > 0) {
          Surface(color = sem.success.container, shape = RoundedCornerShape(8.dp)) {
            Text(
              text = "${kStrings.estQuoteTotalLabel}: ${KnowledgePricingFormatter.formatUsdRange(d.estimatedQuoteMinUsd, d.estimatedQuoteMaxUsd, currencyCode, fxRates)}",
              style = MaterialTheme.typography.labelMedium.tabular(),
              color = sem.success.content,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
        }
        Surface(color = sem.info.container, shape = RoundedCornerShape(8.dp)) {
          Text(
            text = "${kStrings.estDurationLabel}: ${d.estimatedRepairMinutes} min • ${d.estimatedComplexity}",
            style = MaterialTheme.typography.labelMedium.tabular(),
            color = sem.info.content,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }

      BulletSection(kStrings.visualFindingsTitle, d.visualFindings)
      BulletSection(kStrings.rootCausesTitle, d.probableRootCauses)
      BulletSection(kStrings.benchChecksTitle, d.recommendedChecks)

      val firstRepairability = result.kbMatch.repairabilityMatches.firstOrNull()
      if (firstRepairability != null || d.repairabilityNote.isNotBlank()) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(kStrings.repairabilityMatchTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            if (firstRepairability != null) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${firstRepairability.normalizedBrand} ${firstRepairability.model}", style = MaterialTheme.typography.bodySmall)
                Text(
                  "${firstRepairability.scoreFormatted()} • ${firstRepairability.localizedDifficulty(isArabic)}",
                  style = MaterialTheme.typography.labelMedium.tabular(),
                  fontWeight = FontWeight.Bold,
                )
              }
              LinearProgressIndicator(
                progress = { (firstRepairability.repairabilityScore / firstRepairability.maxScore).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
              )
            }
            if (d.repairabilityNote.isNotBlank()) {
              Text(d.repairabilityNote, style = MaterialTheme.typography.bodySmall)
            }
          }
        }
      }

      if (result.kbMatch.partMatches.isNotEmpty()) {
        Text(kStrings.partsPricingTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        result.kbMatch.partMatches.take(3).forEach { part ->
          PartPricingCard(
            part = part,
            fxRates = fxRates,
            currencyCode = currencyCode,
            kStrings = kStrings,
            isArabic = isArabic,
          )
        }
      }

      if (d.safetyWarning.isNotBlank()) {
        Surface(color = sem.warning.container, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
          Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = sem.warning.content, modifier = Modifier.size(16.dp))
            Text(d.safetyWarning, style = MaterialTheme.typography.bodySmall, color = sem.warning.content)
          }
        }
      }

      if (d.customerUpdateDraft.isNotBlank()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(appStrings.aiCustomerDraftLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Text(d.customerUpdateDraft, style = MaterialTheme.typography.bodySmall)
        OutlinedButton(
          onClick = { onShareDraft(d.customerUpdateDraft) },
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(appStrings.aiCopyDraftButton)
        }
      }

      Button(
        onClick = onCreateOrder,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("vision_create_order_button"),
      ) {
        Icon(Icons.Default.AddBusiness, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(kStrings.createOrderFromAiCta, fontWeight = FontWeight.Bold)
      }
    }
  }
}

private fun createTempCaptureUri(context: Context): Uri {
  val capturesDir = File(context.cacheDir, "vision_captures").apply { mkdirs() }
  val photoFile = File(capturesDir, "bench_${System.currentTimeMillis()}.jpg")
  return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
}
