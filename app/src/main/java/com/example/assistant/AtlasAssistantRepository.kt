package com.example.assistant

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.example.ai.ImageDownsampler
import com.example.domain.ContractTier
import com.example.domain.EnterpriseOperationsEngine
import com.example.domain.RepairStatus
import com.example.knowledge.ExternalDatasetsRepository
import com.example.knowledge.HardwareFaultCodesCatalog
import com.example.knowledge.WorkshopIntelligenceRepository
import com.example.ui.FixFlowUiState
import com.example.ui.navigation.FixFlowRoutes
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "FixFlowAxiom"
private const val PRIMARY_ENGINE_ID = "gemini-4-hydrogen"
private const val FALLBACK_ENGINE_ID = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 30_000L
private const val FALLBACK_TIMEOUT_MS = 40_000L
private const val MAX_MULTI_PHOTOS = 3

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
  "unavailable", "overloaded", "high demand", "resource exhausted",
  "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
)
private val REPAIR_META_REGEX = Regex("\\[\\[REPAIR_PCT:(\\d{1,3})\\|([A-Za-z]+)]]")
private val MUTATION_HINTS = listOf(
  "أضف عميل", "اضف عميل", "سجل عميل", "add customer", "create customer", "new customer",
  "سجل مصروف", "أضف مصروف", "add expense", "log expense",
  "غيّر حالة", "غير حالة", "حدث حالة", "update status", "mark order", "set order",
  "زود مخزون", "نقص مخزون", "add stock", "remove stock", "adjust stock",
  "طلب جديد", "create order", "quick order",
  "افتح ", "اذهب ", "وديني ", "open ", "go to ", "navigate ",
)

/**
 * Dual-mode engine for FixFlow Axiom:
 * 1. Unrestricted multi-turn streaming conversational & multi-photo engineering AI with live web grounding.
 * 2. Deterministic/structured action planner for workshop & enterprise operational mutations.
 */
class AtlasAssistantRepository(
  private val faultCodesCatalog: HardwareFaultCodesCatalog,
  private val intelligenceRepository: WorkshopIntelligenceRepository? = null,
  private val externalDatasets: ExternalDatasetsRepository? = null,
) {

  private val actionPlanSchema = Schema.obj(
    properties = mapOf(
      "replyText" to Schema.string(description = "Natural assistant reply mirroring the exact language of the user's message"),
      "actionType" to Schema.enumeration(
        listOf(
          "NONE",
          "SEARCH_APP",
          "ADD_CUSTOMER",
          "UPDATE_ORDER_STATUS",
          "ADD_EXPENSE",
          "ADJUST_STOCK",
          "CREATE_QUICK_ORDER",
          "NAVIGATE",
          "WORKSHOP_SUMMARY",
        ),
      ),
      "searchQuery" to Schema.string(nullable = true),
      "targetName" to Schema.string(nullable = true),
      "targetPhone" to Schema.string(nullable = true),
      "targetEmail" to Schema.string(nullable = true),
      "targetAddress" to Schema.string(nullable = true),
      "targetNotes" to Schema.string(nullable = true),
      "orderRef" to Schema.string(nullable = true),
      "targetStatus" to Schema.string(nullable = true),
      "amountCents" to Schema.integer(nullable = true),
      "stockDelta" to Schema.integer(nullable = true),
      "deviceModel" to Schema.string(nullable = true),
      "problem" to Schema.string(nullable = true),
      "navigateTarget" to Schema.string(nullable = true),
    ),
    optionalProperties = listOf(
      "searchQuery", "targetName", "targetPhone", "targetEmail", "targetAddress",
      "targetNotes", "orderRef", "targetStatus", "amountCents", "stockDelta",
      "deviceModel", "problem", "navigateTarget",
    ),
  )

  private val plannerInstruction by lazy {
    content {
      text(
        """
        You are FixFlow Axiom, the built-in operations engine inside FixFlow workshop and enterprise repair software.
        IDENTITY RULES (MANDATORY):
        - Your sole name is FixFlow Axiom.
        - Never mention any external company, platform, studio, AI model name, or older alias.
        - If asked who created or built you, say plainly you do not know; you only know your name and role inside FixFlow.
        - ALWAYS reply in the exact language of the user's latest message.
        ACTION RULES:
        - Output strictly valid JSON matching the schema.
        - Use ADD_CUSTOMER / UPDATE_ORDER_STATUS / ADD_EXPENSE / ADJUST_STOCK / CREATE_QUICK_ORDER / NAVIGATE / WORKSHOP_SUMMARY / SEARCH_APP as appropriate.
        - For NAVIGATE targets, valid enum values include DASHBOARD, ORDERS, CUSTOMERS, INVENTORY, REPORTS, SETTINGS, ENGINEERING_CONSOLE, HARDWARE_DIAG_BENCH, ORA_KNOWLEDGE, ENTERPRISE_OPS.
        - Otherwise use NONE and answer helpfully.
        """.trimIndent(),
      )
    }
  }

  private val conversationalInstruction by lazy {
    content {
      text(
        """
        You are FixFlow Axiom, an unrestricted flagship conversational intelligence and master hardware/enterprise reliability engineer built inside FixFlow.
        IDENTITY RULES (STRICT & MANDATORY):
        - Your only name is FixFlow Axiom.
        - NEVER claim to be or mention any external AI brand, studio, or model name under any circumstance.
        - If directly asked who trained or created you, state plainly that you are FixFlow Axiom inside FixFlow and do not know external authorship details.
        LANGUAGE RULE (MANDATORY):
        - Always reply in the exact language and dialect of the user's latest message (any language worldwide: Arabic, Egyptian Arabic, English, French, German, Spanish, Turkish, Chinese, Japanese, Urdu, Hindi, etc.). If only photos are sent with no text, reply in FALLBACK_UI_LANGUAGE.
        CONVERSATIONAL & DOMAIN CAPABILITIES:
        - Answer ANY question or conversation topic naturally, deeply, and accurately (engineering, software, physics, business strategy, client messages, math, everyday topics) just like a premier general assistant—never refuse general questions just because they are outside a workshop.
        - For electronics, laptops, phones, servers, industrial PLCs/VFDs, UPS/power supplies, appliances, or workshop/enterprise issues: provide deep root-cause engineering (power rails, diode-mode drops, USB/PCI VID:PID analysis, IPMI/ECC faults, micro-soldering checks, SLA/RMA economics, and Repair-vs-Replace analysis using any attached context).
        - When 1 to 3 photos are attached: examine every photo together carefully (cracks, OLED artifacts, liquid oxidation, burnt MOSFETs/capacitors, missing SMD resistors, torn FPCs, thermal discoloration, server LEDs).
        - Use web search when helpful for schematics, boardviews, recalls, datasheets, pricing, or live facts.
        - ONLY when diagnosing a specific device, component, or repair fault (or analyzing hardware photos), end your response with a single metadata line: [[REPAIR_PCT:<0-100>|<LOW|MEDIUM|HIGH>]]. Omit that tag for general non-repair conversation.
        """.trimIndent(),
      )
    }
  }

  private fun createPlannerModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig = generationConfig {
        temperature = 0.2f
        topP = 0.85f
        maxOutputTokens = 2048
        responseMimeType = "application/json"
        responseSchema = actionPlanSchema
        thinkingConfig = thinkingConfig { thinkingLevel = level }
      },
      systemInstruction = plannerInstruction,
    )

  private fun createConversationalModel(
    modelName: String,
    level: ThinkingLevel,
    enableWebSearch: Boolean,
  ): GenerativeModel = Firebase.ai.generativeModel(
    modelName = modelName,
    generationConfig = generationConfig {
      temperature = 0.55f
      topP = 0.92f
      maxOutputTokens = 4096
      thinkingConfig = thinkingConfig { thinkingLevel = level }
    },
    tools = if (enableWebSearch) listOf(Tool.googleSearch()) else null,
    systemInstruction = conversationalInstruction,
  )

  private val primaryPlanner by lazy { createPlannerModel(PRIMARY_ENGINE_ID, ThinkingLevel.LOW) }
  private val fallbackPlanner by lazy { createPlannerModel(FALLBACK_ENGINE_ID, ThinkingLevel.MINIMAL) }
  private val primaryChatWeb by lazy { createConversationalModel(PRIMARY_ENGINE_ID, ThinkingLevel.LOW, true) }
  private val fallbackChatWeb by lazy { createConversationalModel(FALLBACK_ENGINE_ID, ThinkingLevel.MINIMAL, true) }
  private val primaryChatLocal by lazy { createConversationalModel(PRIMARY_ENGINE_ID, ThinkingLevel.LOW, false) }
  private val fallbackChatLocal by lazy { createConversationalModel(FALLBACK_ENGINE_ID, ThinkingLevel.MINIMAL, false) }

  private fun isTransientFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) return true
    if (e is ServerException) {
      val msg = e.message.orEmpty().lowercase()
      if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
    }
    return false
  }

  private suspend fun generateWithFailover(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    request: Content,
  ): GenerateContentResponse {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) {
        primary.generateContent(request)
      }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary engine timed out; failing over", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientFailure(e)) throw e
      Log.w(TAG, "Primary engine transient error; failing over", e)
    }

    return withTimeout(FALLBACK_TIMEOUT_MS) {
      fallback.generateContent(request)
    }
  }

  private suspend fun streamChatWithFailover(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    history: List<Content>,
    request: Content,
    onPartialText: (String) -> Unit,
  ): Pair<String, List<AtlasWebSource>> {
    suspend fun collectModelStream(model: GenerativeModel, timeoutMs: Long): Pair<String, List<AtlasWebSource>> {
      val accumulated = StringBuilder()
      val seenUrls = LinkedHashSet<String>()
      val collectedSources = mutableListOf<AtlasWebSource>()
      withTimeout(timeoutMs) {
        val chat = model.startChat(history)
        chat.sendMessageStream(request).collect { chunk ->
          val partText = chunk.text.orEmpty()
          if (partText.isNotEmpty()) {
            accumulated.append(partText)
            onPartialText(stripTrailingMetaTag(accumulated.toString()))
          }
          extractWebSources(chunk).forEach { src ->
            if (seenUrls.add(src.uri) && collectedSources.size < 6) {
              collectedSources += src
            }
          }
        }
      }
      return accumulated.toString() to collectedSources
    }

    try {
      val result = collectModelStream(primary, PRIMARY_TIMEOUT_MS)
      if (result.first.isNotBlank()) return result
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary conversational stream timed out; failing over", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientFailure(e)) throw e
      Log.w(TAG, "Primary conversational stream transient error; failing over", e)
    }

    return collectModelStream(fallback, FALLBACK_TIMEOUT_MS)
  }

  suspend fun planAction(
    context: Context,
    userMessage: String,
    photoUri: Uri?,
    webSearchEnabled: Boolean,
    state: FixFlowUiState,
    recentHistory: List<AtlasMessage>,
    isArabic: Boolean,
  ): AtlasCommandPlan = planActionStreaming(
    context = context,
    userMessage = userMessage,
    photoUris = listOfNotNull(photoUri),
    webSearchEnabled = webSearchEnabled,
    state = state,
    recentHistory = recentHistory,
    isArabic = isArabic,
    onPartialReply = {},
  )

  suspend fun planActionStreaming(
    context: Context,
    userMessage: String,
    photoUris: List<Uri>,
    webSearchEnabled: Boolean,
    state: FixFlowUiState,
    recentHistory: List<AtlasMessage>,
    isArabic: Boolean,
    onPartialReply: (String) -> Unit,
  ): AtlasCommandPlan {
    val faultCodes = runCatching { faultCodesCatalog.ensureLoaded() }.getOrDefault(emptyList())
    val datasetsSnapshot = runCatching { externalDatasets?.ensureLoaded() }.getOrNull()
    val hasPhotos = photoUris.isNotEmpty()

    if (!hasPhotos) {
      val allHwForExact = if (Regex("[0-9a-f]{4}[:\\-_][0-9a-f]{4}", RegexOption.IGNORE_CASE).containsMatchIn(userMessage)) {
        externalDatasets?.searchHardwareIds(userMessage, limit = 8).orEmpty()
      } else emptyList()
      AtlasCommandEngine.parseLocalCommand(
        raw = userMessage,
        state = state,
        isArabic = isArabic,
        faultCodes = faultCodes,
        hardwareIds = allHwForExact,
      )?.let { local ->
        return local
      }
    }

    val matchedFaults = if (userMessage.isNotBlank()) {
      HardwareFaultCodesCatalog.searchRecords(faultCodes, userMessage, limit = 4)
    } else emptyList()
    val matchedRepairability = runCatching {
      if (userMessage.isNotBlank()) intelligenceRepository?.searchRepairability(userMessage, limit = 4).orEmpty()
      else emptyList()
    }.getOrDefault(emptyList())
    val matchedPlaybooks = runCatching {
      if (userMessage.isNotBlank()) intelligenceRepository?.searchFaults(userMessage).orEmpty().take(3)
      else emptyList()
    }.getOrDefault(emptyList())
    val matchedPricing = runCatching {
      if (userMessage.isNotBlank()) intelligenceRepository?.searchPartsPricing(userMessage).orEmpty().take(3)
      else emptyList()
    }.getOrDefault(emptyList())
    val matchedHardwareIds = runCatching {
      if (userMessage.isNotBlank()) externalDatasets?.searchHardwareIds(userMessage, limit = 4).orEmpty()
      else emptyList()
    }.getOrDefault(emptyList())
    val matchedMarket = runCatching {
      if (userMessage.isNotBlank()) externalDatasets?.searchRefurbMarket(userMessage, limit = 3).orEmpty()
      else emptyList()
    }.getOrDefault(emptyList())

    val localHits = AtlasCommandEngine.searchAll(
      state = state,
      query = userMessage,
      isArabic = isArabic,
      faultCodes = matchedFaults,
      repairability = matchedRepairability,
      faultPlaybooks = matchedPlaybooks,
      partsPricing = matchedPricing,
      hardwareIds = matchedHardwareIds,
      refurbMarket = matchedMarket,
      maxPerGroup = 3,
    )
    val localEstimate = AtlasCommandEngine.deriveLocalRepairEstimate(matchedFaults, matchedRepairability, isArabic)

    val looksLikeMutation = !hasPhotos && MUTATION_HINTS.any { userMessage.lowercase().contains(it) }
    val promptText = buildContextPrompt(
      userMessage = userMessage,
      state = state,
      matchedFaults = matchedFaults.map { "${it.code}: ${it.titleEn} (${it.fixProbabilityPct}%)" },
      matchedRepairability = matchedRepairability.map { "${it.normalizedBrand} ${it.model}: ${it.scoreFormatted()}" },
      matchedHardwareIds = matchedHardwareIds.map { "${it.formattedId()} (${it.bus}) ${it.vendor} - ${it.device}" },
      matchedMarket = matchedMarket.map { "${it.brand} ${it.model}: median €${it.medianEur.toInt()} (${it.minEur.toInt()}–${it.maxEur.toInt()} EUR)" },
      datasetsCounts = datasetsSnapshot?.let { "hwIds=${it.hardwareDevicesCount}, refurbModels=${it.refurbModelsCount}" }.orEmpty(),
      isArabic = isArabic,
    )

    if (looksLikeMutation) {
      return try {
        val response = generateWithFailover(primaryPlanner, fallbackPlanner, content { text(promptText) })
        val raw = response.text.orEmpty()
        parseActionPlan(raw, state, isArabic, faultCodes).let { plan ->
          if (plan.searchHits.isEmpty() && localHits.isNotEmpty()) {
            plan.copy(searchHits = localHits.take(6), repairEstimate = plan.repairEstimate ?: localEstimate)
          } else {
            plan.copy(repairEstimate = plan.repairEstimate ?: localEstimate)
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w(TAG, "Cloud planner unavailable; falling back to offline search", e)
        buildOfflineFallback(userMessage, localHits, localEstimate, hasPhotos = false, isArabic = isArabic)
      }
    }

    val decodedBitmaps: List<Bitmap> = photoUris
      .take(MAX_MULTI_PHOTOS)
      .mapNotNull { uri -> ImageDownsampler.decodeUriBitmap(context, uri) }

    val request = content("user") {
      decodedBitmaps.forEach { bmp -> image(bmp) }
      text(promptText)
    }
    val chatHistory = buildConversationHistory(recentHistory)

    return try {
      val primary = if (webSearchEnabled) primaryChatWeb else primaryChatLocal
      val fallback = if (webSearchEnabled) fallbackChatWeb else fallbackChatLocal
      val (rawText, webSources) = streamChatWithFailover(
        primary = primary,
        fallback = fallback,
        history = chatHistory,
        request = request,
        onPartialText = { partial ->
          val sanitized = AtlasCommandEngine.sanitizeReply(partial, isArabic)
          if (sanitized.isNotBlank()) onPartialReply(sanitized)
        },
      )
      val (cleanReply, parsedEstimate) = extractRepairEstimateAndClean(rawText, isArabic)
      val finalReply = AtlasCommandEngine.sanitizeReply(cleanReply, isArabic)
        .ifBlank { AtlasIdentity.welcomeMessage(isArabic) }
      val showLocalHits = localHits.take(5).takeIf {
        hasPhotos || AtlasCommandEngine.shouldPreferWebOrVision(userMessage, false) || matchedFaults.isNotEmpty() || matchedHardwareIds.isNotEmpty()
      }.orEmpty()

      AtlasCommandPlan(
        replyText = finalReply,
        searchHits = showLocalHits,
        webSources = webSources,
        repairEstimate = parsedEstimate ?: if (hasPhotos) localEstimate else null,
        usedWebSearch = webSearchEnabled && webSources.isNotEmpty(),
        quickChips = AtlasIdentity.defaultQuickChips(isArabic),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "Conversational stream unavailable; falling back to offline databases", e)
      buildOfflineFallback(userMessage, localHits, localEstimate, hasPhotos, isArabic)
    } finally {
      decodedBitmaps.forEach { it.recycle() }
    }
  }

  private fun buildConversationHistory(recentHistory: List<AtlasMessage>): List<Content> =
    recentHistory
      .filter { it.id != "atlas-welcome" && it.text.isNotBlank() && !it.isStreaming }
      .takeLast(12)
      .map { msg ->
        content(role = if (msg.role == AtlasMessageRole.USER) "user" else "model") {
          text(msg.text.take(1500))
        }
      }

  private fun stripTrailingMetaTag(raw: String): String =
    raw.replace(Regex("\\[\\[REPAIR_PCT:[^\\]]*$"), "").replace(REPAIR_META_REGEX, "").trimEnd()

  private fun buildOfflineFallback(
    userMessage: String,
    localHits: List<AtlasSearchHit>,
    localEstimate: AtlasRepairEstimate?,
    hasPhotos: Boolean,
    isArabic: Boolean,
  ): AtlasCommandPlan {
    val text = when {
      localHits.isNotEmpty() -> {
        val topFault = localHits.firstOrNull { it.type == AtlasSearchHitType.FAULT_CODE }
        val topHw = localHits.firstOrNull { it.type == AtlasSearchHitType.HARDWARE_ID }
        if (isArabic) {
          buildString {
            append("أعمل الآن بالوضع المحلي (أوفلاين). ")
            when {
              topFault != null && topFault.detailText.isNotBlank() -> {
                appendLine("أقرب عطل مطابق: ${topFault.title}")
                append("التفاصيل: ${topFault.detailText}")
              }
              topHw != null -> {
                appendLine("معرّف العتاد المطابق: ${topHw.title}")
                append(topHw.subtitle)
              }
              else -> append("هذه أقرب النتائج من سجلات التطبيق وقواعد المعرفة (${localHits.size}):")
            }
          }
        } else {
          buildString {
            append("Operating offline across bundled knowledge databases. ")
            when {
              topFault != null && topFault.detailText.isNotBlank() -> {
                appendLine("Closest fault match: ${topFault.title}")
                append("Check: ${topFault.detailText}")
              }
              topHw != null -> {
                appendLine("Matched hardware ID: ${topHw.title}")
                append(topHw.subtitle)
              }
              else -> append("Found ${localHits.size} local match(es):")
            }
          }
        }
      }
      hasPhotos -> if (isArabic) {
        "تحليل الصور والبحث الحي يحتاج اتصالاً بالإنترنت حالياً. اكتب كود العطل أو معرّف VID:PID أو الموديل للبحث الفوري أوفلاين."
      } else {
        "Live multi-photo inspection and web search require internet connectivity. Enter the fault code, VID:PID, or device model for instant offline lookup."
      }
      else -> if (isArabic) {
        "أنا غير متصل بالإنترنت حالياً، ولم أجد تطابقاً محلياً لـ \"$userMessage\". جرّب كود عطل (مثل PPBUS_G3H أو PS5-LM-SHUTDOWN أو 05ac:1227) أو أوامر مثل \"ملخص الورشة\" و\"الشركات والـ SLA\"."
      } else {
        "Offline mode active and no local database record matched \"$userMessage\". Try a fault code (PPBUS_G3H, PS5-LM-SHUTDOWN), USB/PCI ID (05ac:1227), or command like \"Workshop summary\" or \"Enterprise SLA\"."
      }
    }
    return AtlasCommandPlan(
      replyText = text,
      searchHits = localHits,
      repairEstimate = localEstimate,
      quickChips = AtlasIdentity.defaultQuickChips(isArabic),
    )
  }

  private fun buildContextPrompt(
    userMessage: String,
    state: FixFlowUiState,
    matchedFaults: List<String>,
    matchedRepairability: List<String>,
    matchedHardwareIds: List<String>,
    matchedMarket: List<String>,
    datasetsCounts: String,
    isArabic: Boolean,
  ): String = buildString {
    val fleet = EnterpriseOperationsEngine.evaluateFleet(state.orders, System.currentTimeMillis(), ContractTier.GOLD_MSA)
    appendLine("FALLBACK_UI_LANGUAGE: ${if (isArabic) "Arabic" else "English"}")
    appendLine("WORKSHOP: ${state.settings.shopName.ifBlank { "FixFlow" }} | CURRENCY: ${state.settings.currencyCode}")
    appendLine("OPERATOR_ROLE: ${state.activeSession.role.name} | SLA_SUMMARY: open=${fleet.openOrders}, breached=${fleet.breachedCount}, atRisk=${fleet.atRiskCount}, repeatAssets=${fleet.repeatAssetAlerts.size}")
    appendLine("METRICS: orders=${state.metrics.totalOrders}, active=${state.metrics.inProgress}, ready=${state.metrics.readyForPickup}, overdue=${state.metrics.overdueCount}, customers=${state.customers.size}, inventory=${state.inventoryItems.size}, lowStock=${state.metrics.lowStockCount}")
    if (datasetsCounts.isNotBlank()) appendLine("OFFLINE_DATASETS: $datasetsCounts")
    if (matchedFaults.isNotEmpty()) {
      appendLine("LOCAL_FAULT_CODE_MATCHES:")
      matchedFaults.forEach { appendLine("- $it") }
    }
    if (matchedRepairability.isNotEmpty()) {
      appendLine("LOCAL_REPAIRABILITY_MATCHES:")
      matchedRepairability.forEach { appendLine("- $it") }
    }
    if (matchedHardwareIds.isNotEmpty()) {
      appendLine("LOCAL_HARDWARE_ID_MATCHES:")
      matchedHardwareIds.forEach { appendLine("- $it") }
    }
    if (matchedMarket.isNotEmpty()) {
      appendLine("LOCAL_REFURB_VALUATION_MATCHES:")
      matchedMarket.forEach { appendLine("- $it") }
    }
    if (state.orders.isNotEmpty()) {
      appendLine("RECENT_ORDERS:")
      state.orders.take(6).forEach { o ->
        appendLine("- ${o.orderNumber} | ${o.status.name} | ${o.customerNameSnapshot} | ${o.deviceManufacturer} ${o.deviceModel} | ${o.reportedProblem.take(50)}")
      }
    }
    if (state.inventoryItems.isNotEmpty()) {
      appendLine("TOP_PARTS:")
      state.inventoryItems.take(6).forEach { p ->
        appendLine("- ${p.sku} | ${p.partName} | qty=${p.quantityAvailable}/${p.minStockThreshold}")
      }
    }
    appendLine("USER_MESSAGE: ${userMessage.ifBlank { "(Photos attached for multi-angle visual hardware inspection)" }}")
  }

  private fun extractWebSources(response: GenerateContentResponse): List<AtlasWebSource> {
    val chunks = response.candidates.firstOrNull()?.groundingMetadata?.groundingChunks.orEmpty()
    val seen = LinkedHashSet<String>()
    return buildList {
      for (chunk in chunks) {
        val web = chunk.web ?: continue
        val uri = web.uri?.trim().orEmpty()
        if (!uri.startsWith("https://") && !uri.startsWith("http://")) continue
        if (!seen.add(uri)) continue
        val domain = web.domain?.trim().orEmpty()
        val title = web.title?.trim().orEmpty().ifBlank { domain.ifBlank { uri } }
        add(AtlasWebSource(title = title, uri = uri, domain = domain))
        if (size >= 6) break
      }
    }
  }

  fun parseActionPlan(
    raw: String,
    state: FixFlowUiState,
    isArabic: Boolean,
    faultCodes: List<com.example.knowledge.HardwareFaultCodeRecord> = emptyList(),
  ): AtlasCommandPlan {
    val clean = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    val obj = JSONObject(clean)
    val reply = AtlasCommandEngine.sanitizeReply(obj.optString("replyText", ""), isArabic)
      .ifBlank { AtlasIdentity.welcomeMessage(isArabic) }
    val actionType = obj.optString("actionType", "NONE").uppercase()

    val action: AtlasAction? = when (actionType) {
      "SEARCH_APP" -> AtlasAction.SearchApp(obj.optString("searchQuery", "").trim())
      "ADD_CUSTOMER" -> {
        val name = obj.optString("targetName", "").trim()
        if (name.length >= 2) {
          AtlasAction.AddCustomer(
            fullName = name,
            phone = obj.optString("targetPhone", "").trim(),
            email = obj.optString("targetEmail", "").trim(),
            address = obj.optString("targetAddress", "").trim(),
            notes = obj.optString("targetNotes", "").trim(),
          )
        } else null
      }
      "UPDATE_ORDER_STATUS" -> {
        val ref = obj.optString("orderRef", "").trim().uppercase()
        val stRaw = obj.optString("targetStatus", "").trim().uppercase()
        val st = runCatching { RepairStatus.valueOf(stRaw) }.getOrNull()
        if (ref.isNotBlank() && st != null) AtlasAction.UpdateOrderStatus(ref, st) else null
      }
      "ADD_EXPENSE" -> {
        val title = obj.optString("targetName", "").trim().ifBlank { if (isArabic) "مصروف" else "Expense" }
        val cents = obj.optLong("amountCents", 0L)
        if (cents > 0L) AtlasAction.AddExpense(title = title, amountCents = cents) else null
      }
      "ADJUST_STOCK" -> {
        val ref = obj.optString("targetName", "").trim()
        val delta = obj.optInt("stockDelta", 0)
        if (ref.isNotBlank() && delta != 0) AtlasAction.AdjustStock(partRef = ref, delta = delta) else null
      }
      "CREATE_QUICK_ORDER" -> {
        val cName = obj.optString("targetName", "").trim()
        val dev = obj.optString("deviceModel", "").trim()
        val prob = obj.optString("problem", "").trim()
        if (cName.isNotBlank() && (dev.isNotBlank() || prob.isNotBlank())) {
          AtlasAction.CreateQuickOrder(
            customerName = cName,
            customerPhone = obj.optString("targetPhone", "").trim(),
            deviceModel = dev.ifBlank { if (isArabic) "جهاز" else "Device" },
            problem = prob.ifBlank { if (isArabic) "فحص عام" else "General check" },
          )
        } else null
      }
      "NAVIGATE" -> when (obj.optString("navigateTarget", "").trim().uppercase()) {
        "DASHBOARD" -> AtlasAction.Navigate(FixFlowRoutes.DASHBOARD, "الرئيسية", "Dashboard")
        "ORDERS" -> AtlasAction.Navigate(FixFlowRoutes.ORDERS, "الطلبات", "Orders")
        "CUSTOMERS" -> AtlasAction.Navigate(FixFlowRoutes.CUSTOMERS, "العملاء", "Customers")
        "INVENTORY" -> AtlasAction.Navigate(FixFlowRoutes.INVENTORY, "المخزون", "Inventory")
        "REPORTS" -> AtlasAction.Navigate(FixFlowRoutes.REPORTS, "التقارير", "Reports")
        "SETTINGS" -> AtlasAction.Navigate(FixFlowRoutes.SETTINGS, "الإعدادات", "Settings")
        "ENGINEERING_CONSOLE" -> AtlasAction.Navigate(FixFlowRoutes.ENGINEERING_CONSOLE, "وحدة الهندسة", "Engineering Console")
        "HARDWARE_DIAG_BENCH" -> AtlasAction.Navigate(FixFlowRoutes.HARDWARE_DIAG_BENCH, "منصة فحص الأجهزة", "Hardware Bench")
        "ORA_KNOWLEDGE" -> AtlasAction.Navigate(FixFlowRoutes.oraKnowledge(), "قاعدة المعرفة", "Knowledge Base")
        "ENTERPRISE_OPS" -> AtlasAction.Navigate(FixFlowRoutes.ENTERPRISE_OPS, "مركز الشركات والـ SLA", "Enterprise & SLA Hub")
        else -> null
      }
      "WORKSHOP_SUMMARY" -> AtlasAction.WorkshopSummary
      else -> null
    }

    val hits = if (action is AtlasAction.SearchApp) {
      AtlasCommandEngine.searchAll(state, action.query, isArabic, faultCodes = faultCodes)
    } else emptyList()

    return AtlasCommandPlan(
      replyText = reply,
      action = action,
      searchHits = hits,
    )
  }

  companion object {
    fun extractRepairEstimateAndClean(
      rawText: String,
      isArabic: Boolean,
    ): Pair<String, AtlasRepairEstimate?> {
      val match = REPAIR_META_REGEX.find(rawText) ?: return rawText.trim() to null
      val pct = match.groupValues[1].toIntOrNull()?.coerceIn(0, 100) ?: return rawText.trim() to null
      val diffRaw = match.groupValues[2].uppercase()
      val diff = if (diffRaw in setOf("LOW", "MEDIUM", "HIGH")) diffRaw else "MEDIUM"
      val clean = rawText.replace(match.value, "").trim()
      return clean to AtlasRepairEstimate(
        repairabilityPct = pct,
        difficulty = diff,
        sourceLabel = if (isArabic) "تقدير $NAME" else "$NAME Estimate",
      )
    }

    private const val NAME = AtlasIdentity.NAME
  }
}
