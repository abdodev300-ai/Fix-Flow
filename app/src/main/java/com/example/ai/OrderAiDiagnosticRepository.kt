package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.example.data.local.RepairOrderEntity
import com.example.data.local.RepairPartUsageEntity
import com.example.data.ora.OraAiEvidenceContext
import com.example.data.ora.OraKnowledgeRepository
import com.example.i18n.SupportedLanguage
import com.example.knowledge.MultiDbGroundedMatch
import com.example.knowledge.WorkshopIntelligenceRepository
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "OrderAiDiagnostic"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
  "unavailable",
  "overloaded",
  "high demand",
  "resource exhausted",
  "resource_exhausted",
  "quota",
  "rate limit",
  "too many requests",
  "deadline exceeded",
)

data class OrderAiDiagnosis(
  val probableRootCauses: List<String>,
  val recommendedChecks: List<String>,
  val suggestedPartsKeywords: List<String>,
  val estimatedComplexity: String,
  val customerUpdateDraft: String,
  val safetyWarning: String,
  val modelUsed: String,
)

data class VisionBenchDiagnosis(
  val detectedCategory: String,
  val detectedBrand: String,
  val detectedModel: String,
  val visualFindings: List<String>,
  val probableRootCauses: List<String>,
  val recommendedChecks: List<String>,
  val recommendedParts: List<String>,
  val estimatedComplexity: String,
  val estimatedRepairMinutes: Int,
  val estimatedQuoteMinUsd: Int,
  val estimatedQuoteMaxUsd: Int,
  val repairabilityNote: String,
  val safetyWarning: String,
  val customerUpdateDraft: String,
  val modelUsed: String,
)

sealed interface OrderAiState {
  data object Idle : OrderAiState
  data class Loading(val orderId: String) : OrderAiState
  data class Success(
    val orderId: String,
    val diagnosis: OrderAiDiagnosis,
    val evidence: OraAiEvidenceContext?,
  ) : OrderAiState
  data class Error(
    val orderId: String,
    val message: String,
  ) : OrderAiState
}

sealed interface VisionBenchAiState {
  data object Idle : VisionBenchAiState
  data object Loading : VisionBenchAiState
  data class Success(
    val diagnosis: VisionBenchDiagnosis,
    val kbMatch: MultiDbGroundedMatch,
    val oraEvidence: OraAiEvidenceContext?,
    val analyzedPhotoAttached: Boolean,
  ) : VisionBenchAiState
  data class Error(val message: String) : VisionBenchAiState
}

/**
 * Multimodal diagnostics repository combining optional device photos with FixFlow's
 * three bundled knowledge databases and isolated Open Repair Alliance (ORA EEE) evidence.
 */
class OrderAiDiagnosticRepository {

  private val diagnosticSchema = Schema.obj(
    properties = mapOf(
      "probableRootCauses" to Schema.array(Schema.string()),
      "recommendedChecks" to Schema.array(Schema.string()),
      "suggestedPartsKeywords" to Schema.array(Schema.string()),
      "estimatedComplexity" to Schema.enumeration(listOf("LOW", "MEDIUM", "HIGH")),
      "customerUpdateDraft" to Schema.string(),
      "safetyWarning" to Schema.string(),
    ),
  )

  private val visionBenchSchema = Schema.obj(
    properties = mapOf(
      "detectedCategory" to Schema.enumeration(listOf("Smartphone", "Laptop", "TV", "Mower", "Other")),
      "detectedBrand" to Schema.string(),
      "detectedModel" to Schema.string(),
      "visualFindings" to Schema.array(Schema.string()),
      "probableRootCauses" to Schema.array(Schema.string()),
      "recommendedChecks" to Schema.array(Schema.string()),
      "recommendedParts" to Schema.array(Schema.string()),
      "estimatedComplexity" to Schema.enumeration(listOf("LOW", "MEDIUM", "HIGH")),
      "estimatedRepairMinutes" to Schema.integer(),
      "estimatedQuoteMinUsd" to Schema.integer(),
      "estimatedQuoteMaxUsd" to Schema.integer(),
      "repairabilityNote" to Schema.string(),
      "safetyWarning" to Schema.string(),
      "customerUpdateDraft" to Schema.string(),
    ),
  )

  private val systemInstruction by lazy {
    content {
      text(
        """
        You are FixFlow Master Electronics Diagnostics Engineer specializing in smartphones, laptops, TVs, and microsoldering.
        Produce strictly valid JSON matching the requested schema.
        Rules:
        1. Inspect any attached device photo carefully for cracks, OLED lines, swelling, port scorch/oxidation, condensation, bent frames, or board damage. If no photo is attached, state clearly in visualFindings that triage is based on bench/symptom inputs.
        2. Ground fault ranking, repairability notes, and pricing bounds strictly in the provided FixFlow Knowledge DBs (Repairability Index, Faults Taxonomy, Parts Pricing) and Open Repair Alliance (ORA EEE) evidence when present.
        3. Never fabricate specific board schematics, resistor IDs, or guaranteed recovery outcomes.
        4. Order bench checks safely from non-invasive diagnostics (visual/ammeter/flashlight) to internal isolation.
        5. Write all human-readable fields naturally in TARGET_LANGUAGE.
        """.trimIndent(),
      )
    }
  }

  private fun createModel(
    modelName: String,
    level: ThinkingLevel,
    schema: Schema,
  ): GenerativeModel = Firebase.ai.generativeModel(
    modelName = modelName,
    generationConfig = generationConfig {
      temperature = 0.25f
      topP = 0.85f
      maxOutputTokens = 4096
      responseMimeType = "application/json"
      responseSchema = schema
      thinkingConfig = thinkingConfig {
        thinkingLevel = level
      }
    },
    systemInstruction = systemInstruction,
  )

  private val primaryOrderModel by lazy {
    createModel(PRIMARY_ENGINE_ID, ThinkingLevel.LOW, diagnosticSchema)
  }

  private val fallbackOrderModel by lazy {
    createModel(FALLBACK_ENGINE_ID, ThinkingLevel.MINIMAL, diagnosticSchema)
  }

  private val primaryVisionModel by lazy {
    createModel(PRIMARY_ENGINE_ID, ThinkingLevel.LOW, visionBenchSchema)
  }

  private val fallbackVisionModel by lazy {
    createModel(FALLBACK_ENGINE_ID, ThinkingLevel.MINIMAL, visionBenchSchema)
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun streamContentWithFallback(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    requestContent: Content,
  ): Pair<String, String> {
    try {
      val raw = withTimeout(PRIMARY_TIMEOUT_MS) {
        val sb = StringBuilder()
        primary.generateContentStream(requestContent).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) sb.append(delta)
        }
        sb.toString()
      }
      return raw to PRIMARY_DISPLAY_LABEL
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary diagnostic engine timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary diagnostic engine hit transient error; failing over", e)
    }

    val fallbackRaw = withTimeout(FALLBACK_TIMEOUT_MS) {
      val sb = StringBuilder()
      fallback.generateContentStream(requestContent).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) sb.append(delta)
      }
      sb.toString()
    }
    return fallbackRaw to FALLBACK_DISPLAY_LABEL
  }

  suspend fun diagnoseOrder(
    order: RepairOrderEntity,
    partUsages: List<RepairPartUsageEntity>,
    oraRepository: OraKnowledgeRepository?,
    shopName: String,
    isArabic: Boolean,
    knowledgeRepository: WorkshopIntelligenceRepository? = null,
    languageCode: String = if (isArabic) "ar" else "en",
  ): Result<Pair<OrderAiDiagnosis, OraAiEvidenceContext?>> {
    val evidence = runCatching {
      oraRepository?.let { repo ->
        val mappedCat = repo.suggestOraEeeCategory(order.deviceCategory)
        repo.buildAiEvidenceContext(
          productCategory = mappedCat,
          brand = order.deviceManufacturer.takeIf { it.isNotBlank() },
          symptomQuery = order.reportedProblem,
        )
      }
    }.getOrNull()

    val kbMatch = runCatching {
      knowledgeRepository?.findGroundedContext(
        categoryHint = order.deviceCategory,
        brandHint = order.deviceManufacturer,
        modelHint = order.deviceModel,
        symptomHint = "${order.reportedProblem} ${order.diagnosticNotes}",
      )
    }.getOrNull()

    val firstPhotoBitmap = decodeFirstOrderPhoto(order.photoUrisJson)
    val prompt = buildPrompt(
      order = order,
      partUsages = partUsages,
      evidence = evidence,
      kbMatch = kbMatch,
      shopName = shopName,
      isArabic = isArabic,
      languageCode = languageCode,
    )
    val request = content {
      if (firstPhotoBitmap != null) image(firstPhotoBitmap)
      text(prompt)
    }
    return try {
      val (rawJson, modelName) = streamContentWithFallback(primaryOrderModel, fallbackOrderModel, request)
      parseDiagnosticJson(rawJson, modelName).map { it to evidence }
    } catch (e: CancellationException) {
      throw e
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Order AI diagnostics timed out after fallback", e)
      Result.failure(IllegalStateException("AI request timed out. Please try again."))
    } catch (e: Exception) {
      Log.e(TAG, "Order AI diagnostics failed", e)
      Result.failure(e)
    } finally {
      firstPhotoBitmap?.recycle()
    }
  }

  suspend fun diagnoseDeviceWithVision(
    context: Context,
    imageUri: Uri?,
    categoryHint: String,
    brandHint: String,
    modelHint: String,
    symptomHint: String,
    knowledgeRepository: WorkshopIntelligenceRepository,
    oraRepository: OraKnowledgeRepository?,
    shopName: String,
    languageCode: String,
  ): Result<VisionBenchAiState.Success> {
    val safeBrand = brandHint.trim()
    val safeModel = modelHint.trim()
    val safeSymptom = symptomHint.trim()
    require(imageUri != null || safeSymptom.isNotBlank() || safeModel.isNotBlank()) {
      "Attach a device photo or describe the device fault to start AI diagnostics."
    }

    val kbMatch = knowledgeRepository.findGroundedContext(
      categoryHint = categoryHint,
      brandHint = safeBrand,
      modelHint = safeModel,
      symptomHint = safeSymptom,
    )
    val oraEvidence = runCatching {
      oraRepository?.let { repo ->
        val mappedCat = repo.suggestOraEeeCategory(categoryHint)
        repo.buildAiEvidenceContext(
          productCategory = mappedCat,
          brand = safeBrand.takeIf { it.isNotBlank() },
          symptomQuery = safeSymptom.ifBlank { safeModel },
        )
      }
    }.getOrNull()

    val bitmap = imageUri?.let { ImageDownsampler.decodeUriBitmap(context, it) }
    val prompt = buildVisionPrompt(
      categoryHint = categoryHint,
      brandHint = safeBrand,
      modelHint = safeModel,
      symptomHint = safeSymptom,
      hasImage = bitmap != null,
      kbMatch = kbMatch,
      oraEvidence = oraEvidence,
      shopName = shopName,
      languageCode = languageCode,
    )
    val request = content {
      if (bitmap != null) image(bitmap)
      text(prompt)
    }

    return try {
      val (rawJson, modelName) = streamContentWithFallback(primaryVisionModel, fallbackVisionModel, request)
      parseVisionBenchJson(rawJson, modelName).map { parsed ->
        val refinedMatch = runCatching {
          knowledgeRepository.findGroundedContext(
            categoryHint = parsed.detectedCategory,
            brandHint = parsed.detectedBrand.ifBlank { safeBrand },
            modelHint = parsed.detectedModel.ifBlank { safeModel },
            symptomHint = (listOf(safeSymptom) + parsed.visualFindings + parsed.probableRootCauses)
              .joinToString(" "),
          )
        }.getOrDefault(kbMatch)

        VisionBenchAiState.Success(
          diagnosis = parsed,
          kbMatch = refinedMatch,
          oraEvidence = oraEvidence,
          analyzedPhotoAttached = bitmap != null,
        )
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Vision AI bench timed out after fallback", e)
      Result.failure(IllegalStateException("AI Vision request timed out. Please try again."))
    } catch (e: Exception) {
      Log.e(TAG, "Vision AI bench failed", e)
      Result.failure(e)
    } finally {
      bitmap?.recycle()
    }
  }

  private suspend fun decodeFirstOrderPhoto(photoUrisJson: String): Bitmap? {
    val firstPath = runCatching {
      val arr = JSONArray(photoUrisJson)
      if (arr.length() > 0) arr.optString(0).trim() else ""
    }.getOrDefault("")
    if (firstPath.isBlank()) return null
    return ImageDownsampler.decodeFileBitmap(firstPath)
  }

  fun buildPrompt(
    order: RepairOrderEntity,
    partUsages: List<RepairPartUsageEntity>,
    evidence: OraAiEvidenceContext?,
    shopName: String,
    isArabic: Boolean,
    kbMatch: MultiDbGroundedMatch? = null,
    languageCode: String = if (isArabic) "ar" else "en",
  ): String = buildString {
    val targetLang = SupportedLanguage.fromCode(languageCode)
    appendLine("TARGET_LANGUAGE: ${targetLang.englishName} (${targetLang.nativeName})")
    appendLine("WORKSHOP_NAME: ${shopName.ifBlank { "FixFlow Workshop" }}")
    appendLine("ORDER_NUMBER: ${order.orderNumber}")
    appendLine("ORDER_STATUS: ${order.status.name}")
    appendLine("DEVICE: ${order.deviceCategory} | ${order.deviceManufacturer} ${order.deviceModel}")
    appendLine("REPORTED_PROBLEM: ${order.reportedProblem}")
    if (order.diagnosticNotes.isNotBlank()) {
      appendLine("EXISTING_TECH_NOTES: ${order.diagnosticNotes}")
    }
    if (order.conditionAtIntake.isNotBlank()) {
      appendLine("INTAKE_CONDITION: ${order.conditionAtIntake}")
    }
    if (partUsages.isNotEmpty()) {
      appendLine("PARTS_ALREADY_ASSIGNED: ${partUsages.joinToString(", ") { "${it.partNameSnapshot} x${it.quantity}" }}")
    }
    appendGroundedKnowledge(kbMatch, evidence)
  }

  fun buildVisionPrompt(
    categoryHint: String,
    brandHint: String,
    modelHint: String,
    symptomHint: String,
    hasImage: Boolean,
    kbMatch: MultiDbGroundedMatch,
    oraEvidence: OraAiEvidenceContext?,
    shopName: String,
    languageCode: String,
  ): String = buildString {
    val targetLang = SupportedLanguage.fromCode(languageCode)
    appendLine("TARGET_LANGUAGE: ${targetLang.englishName} (${targetLang.nativeName})")
    appendLine("WORKSHOP_NAME: ${shopName.ifBlank { "FixFlow Workshop" }}")
    appendLine("PHOTO_ATTACHED: $hasImage")
    appendLine("CATEGORY_HINT: ${categoryHint.ifBlank { "Auto-detect" }}")
    if (brandHint.isNotBlank()) appendLine("BRAND_HINT: $brandHint")
    if (modelHint.isNotBlank()) appendLine("MODEL_HINT: $modelHint")
    if (symptomHint.isNotBlank()) appendLine("TECHNICIAN_OR_CUSTOMER_NOTES: $symptomHint")
    appendGroundedKnowledge(kbMatch, oraEvidence)
  }

  private fun StringBuilder.appendGroundedKnowledge(
    kbMatch: MultiDbGroundedMatch?,
    evidence: OraAiEvidenceContext?,
  ) {
    kbMatch?.let { kb ->
      if (kb.repairabilityMatches.isNotEmpty()) {
        appendLine("FIXFLOW_REPAIRABILITY_INDEX:")
        kb.repairabilityMatches.forEach { rec ->
          appendLine("- ${rec.normalizedBrand} ${rec.model} (${rec.category}): ${rec.repairabilityScore}/${rec.maxScore}, difficulty=${rec.difficulty}")
        }
      }
      if (kb.faultMatches.isNotEmpty()) {
        appendLine("FIXFLOW_FAULTS_TAXONOMY:")
        kb.faultMatches.forEach { f ->
          appendLine("- [${f.subsystem}] ${f.titleEn} | bench=${f.benchTestsEn.firstOrNull().orEmpty()} | safety=${f.safetyWarningEn}")
        }
      }
      if (kb.partMatches.isNotEmpty()) {
        appendLine("FIXFLOW_PARTS_PRICING_USD:")
        kb.partMatches.forEach { p ->
          appendLine("- ${p.nameEn}: aftermarket=$${p.aftermarketMinUsd}-$${p.aftermarketMaxUsd}, oem=$${p.oemMinUsd}-$${p.oemMaxUsd}, labor=$${p.laborMinUsd}-$${p.laborMaxUsd}, est=${p.estimatedMinutes}m")
        }
      }
    }
    evidence?.let { ev ->
      appendLine("ORA_EEE_EVIDENCE: matched=${ev.matchedRecordsCount}, fixed_pct=${ev.fixedRatePct}%, recoverable_pct=${ev.recoverableRatePct}%")
      if (ev.topBarriers.isNotEmpty()) {
        appendLine("ORA_TOP_BARRIERS: ${ev.topBarriers.take(4).joinToString("; ") { "${it.first}:${it.second}" }}")
      }
      ev.sampleCases.take(4).forEachIndexed { idx, rec ->
        appendLine("ORA_CASE_${idx + 1}: [${rec.repairStatus}] ${rec.brand} ${rec.productCategory} - ${rec.problem.take(120)}")
      }
    }
  }

  companion object {
    private const val PRIMARY_ENGINE_ID = "gemini-4-hydrogen"
    private const val FALLBACK_ENGINE_ID = "gemini-3.5-flash-lite"
    const val PRIMARY_DISPLAY_LABEL = "FixFlow Axiom"
    const val FALLBACK_DISPLAY_LABEL = "FixFlow Axiom Fast"

    fun parseDiagnosticJson(rawText: String, modelUsed: String = PRIMARY_DISPLAY_LABEL): Result<OrderAiDiagnosis> = runCatching {
      val trimmed = cleanMarkdownFences(rawText)
      require(trimmed.isNotEmpty()) { "Diagnostic service returned an empty response." }
      val obj = JSONObject(trimmed)

      val causes = obj.readStringArray("probableRootCauses")
      val checks = obj.readStringArray("recommendedChecks")
      val parts = obj.readStringArray("suggestedPartsKeywords")
      val complexityRaw = obj.optString("estimatedComplexity", "MEDIUM").trim().uppercase()
      val complexity = if (complexityRaw in setOf("LOW", "MEDIUM", "HIGH")) complexityRaw else "MEDIUM"
      val draft = obj.optString("customerUpdateDraft", "").trim()
      val warning = obj.optString("safetyWarning", "").trim()

      require(causes.isNotEmpty() || checks.isNotEmpty() || draft.isNotBlank()) {
        "Diagnostic response was incomplete."
      }

      OrderAiDiagnosis(
        probableRootCauses = causes,
        recommendedChecks = checks,
        suggestedPartsKeywords = parts,
        estimatedComplexity = complexity,
        customerUpdateDraft = draft,
        safetyWarning = warning,
        modelUsed = modelUsed,
      )
    }

    fun parseVisionBenchJson(rawText: String, modelUsed: String = PRIMARY_DISPLAY_LABEL): Result<VisionBenchDiagnosis> = runCatching {
      val trimmed = cleanMarkdownFences(rawText)
      require(trimmed.isNotEmpty()) { "Visual inspection returned an empty response." }
      val obj = JSONObject(trimmed)

      val category = obj.optString("detectedCategory", "Smartphone").trim().ifBlank { "Smartphone" }
      val brand = obj.optString("detectedBrand", "").trim()
      val model = obj.optString("detectedModel", "").trim()
      val visual = obj.readStringArray("visualFindings")
      val causes = obj.readStringArray("probableRootCauses")
      val checks = obj.readStringArray("recommendedChecks")
      val parts = obj.readStringArray("recommendedParts")
      val complexityRaw = obj.optString("estimatedComplexity", "MEDIUM").trim().uppercase()
      val complexity = if (complexityRaw in setOf("LOW", "MEDIUM", "HIGH")) complexityRaw else "MEDIUM"
      val mins = obj.optInt("estimatedRepairMinutes", 45).coerceIn(5, 1440)
      val quoteMin = obj.optInt("estimatedQuoteMinUsd", 0).coerceAtLeast(0)
      val quoteMax = obj.optInt("estimatedQuoteMaxUsd", quoteMin).coerceAtLeast(quoteMin)
      val repairabilityNote = obj.optString("repairabilityNote", "").trim()
      val safetyWarning = obj.optString("safetyWarning", "").trim()
      val draft = obj.optString("customerUpdateDraft", "").trim()

      require(causes.isNotEmpty() || visual.isNotEmpty() || checks.isNotEmpty()) {
        "AI Vision response was incomplete or missing diagnostic fields."
      }

      VisionBenchDiagnosis(
        detectedCategory = category,
        detectedBrand = brand,
        detectedModel = model,
        visualFindings = visual,
        probableRootCauses = causes,
        recommendedChecks = checks,
        recommendedParts = parts,
        estimatedComplexity = complexity,
        estimatedRepairMinutes = mins,
        estimatedQuoteMinUsd = quoteMin,
        estimatedQuoteMaxUsd = quoteMax,
        repairabilityNote = repairabilityNote,
        safetyWarning = safetyWarning,
        customerUpdateDraft = draft,
        modelUsed = modelUsed,
      )
    }

    private fun cleanMarkdownFences(rawText: String): String = rawText.trim()
      .removePrefix("```json")
      .removePrefix("```")
      .removeSuffix("```")
      .trim()
  }
}

private fun JSONObject.readStringArray(key: String): List<String> {
  val arr: JSONArray = optJSONArray(key) ?: return emptyList()
  return buildList(arr.length()) {
    for (i in 0 until arr.length()) {
      val item = arr.optString(i).trim()
      if (item.isNotEmpty()) add(item)
    }
  }
}
