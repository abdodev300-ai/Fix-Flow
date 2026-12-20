package com.example.knowledge

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val ASSET_REPAIRABILITY = "knowledge/fixflow_repairability_db.json"
private const val ASSET_FAULTS = "knowledge/fixflow_faults_taxonomy_db.json"
private const val ASSET_PARTS_PRICING = "knowledge/fixflow_parts_pricing_db.json"

/**
 * Loads and indexes the three proprietary/public FixFlow technical knowledge assets:
 * 1. Official Repairability Index catalog (`fixflow_repairability_db.json`)
 * 2. Comprehensive hardware/software faults & bench diagnostic taxonomy (`fixflow_faults_taxonomy_db.json`)
 * 3. Researched global spare parts & labor reference pricing (`fixflow_parts_pricing_db.json`)
 *
 * Strictly isolated from the Open Repair Alliance (`ORA`, CC BY-SA 4.0) database in `OraKnowledgeRepository`.
 */
class WorkshopIntelligenceRepository(context: Context) {
  private val appContext = context.applicationContext
  private val loadMutex = Mutex()

  @Volatile
  private var loaded = false

  @Volatile
  private var repairabilityCatalog: List<RepairabilityIndexRecord> = emptyList()

  @Volatile
  private var faultsCatalog: List<FaultTaxonomyEntry> = emptyList()

  @Volatile
  private var partsCatalog: List<SparePartPricingRecord> = emptyList()

  @Volatile
  private var statsCache: KnowledgeBaseStats = KnowledgeBaseStats()

  suspend fun ensureLoaded(): KnowledgeBaseStats {
    if (loaded) return statsCache
    return loadMutex.withLock {
      if (loaded) return@withLock statsCache
      withContext(Dispatchers.IO) {
        val repairability = loadRepairabilityAsset()
        val faults = loadFaultsAsset()
        val (parts, researchedAt, sources, fxRates) = loadPartsPricingAsset()

        val catCounts = repairability.groupingBy { it.category }.eachCount()
        val stats = KnowledgeBaseStats(
          repairabilityTotal = repairability.size,
          repairabilityCategories = catCounts,
          faultsTotal = faults.size,
          partsPricingTotal = parts.size,
          partsResearchedAt = researchedAt,
          pricingSources = sources,
          fxRatesFromUsd = fxRates,
        )
        repairabilityCatalog = repairability
        faultsCatalog = faults
        partsCatalog = parts
        statsCache = stats
        loaded = true
        stats
      }
    }
  }

  private fun loadRepairabilityAsset(): List<RepairabilityIndexRecord> {
    val raw = appContext.assets.open(ASSET_REPAIRABILITY).bufferedReader(Charsets.UTF_8).use { it.readText() }
    val arr = JSONArray(raw)
    return buildList(arr.length()) {
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val rawBrand = obj.optString("brand", "").trim()
        val rawModel = if (obj.isNull("model")) "" else obj.optString("model", "").trim()
        val cleanModel = cleanModelLabel(rawModel)
        val rawCat = obj.optString("category", "Smartphone").trim().ifBlank { "Smartphone" }
        val score = obj.optDouble("repairability_score", 0.0).coerceIn(0.0, 10.0)
        val maxScore = obj.optDouble("max_score", 10.0).coerceAtLeast(1.0)
        val diff = obj.optString("difficulty", "medium").trim().lowercase()
        val diffAr = obj.optString("difficulty_ar", "").trim()
        val page = obj.optInt("source_page", 0)
        val img = obj.optString("image_url", "").trim()

        add(
          RepairabilityIndexRecord(
            rawBrand = rawBrand,
            normalizedBrand = normalizeBrand(rawBrand),
            model = cleanModel,
            category = rawCat,
            repairabilityScore = score,
            maxScore = maxScore,
            difficulty = diff,
            difficultyAr = diffAr,
            sourcePage = page,
            imageUrl = img,
          ),
        )
      }
    }
  }

  private fun loadFaultsAsset(): List<FaultTaxonomyEntry> {
    val raw = appContext.assets.open(ASSET_FAULTS).bufferedReader(Charsets.UTF_8).use { it.readText() }
    val root = JSONObject(raw)
    val arr = root.optJSONArray("faults") ?: return emptyList()
    return buildList(arr.length()) {
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        add(
          FaultTaxonomyEntry(
            id = obj.optString("id"),
            category = obj.optString("category"),
            subsystem = obj.optString("subsystem"),
            severity = obj.optString("severity", "MEDIUM"),
            complexity = obj.optString("complexity", "MEDIUM"),
            estimatedMinutes = obj.optInt("estimated_minutes", 45).coerceAtLeast(5),
            titleEn = obj.optString("title_en"),
            titleAr = obj.optString("title_ar"),
            visualCuesEn = obj.readStringList("visual_cues_en"),
            visualCuesAr = obj.readStringList("visual_cues_ar"),
            symptomsEn = obj.readStringList("symptoms_en"),
            symptomsAr = obj.readStringList("symptoms_ar"),
            keywords = obj.readStringList("keywords"),
            probableCausesEn = obj.readStringList("probable_causes_en"),
            probableCausesAr = obj.readStringList("probable_causes_ar"),
            benchTestsEn = obj.readStringList("bench_tests_en"),
            benchTestsAr = obj.readStringList("bench_tests_ar"),
            repairProcedureEn = obj.readStringList("repair_procedure_en"),
            repairProcedureAr = obj.readStringList("repair_procedure_ar"),
            requiredTools = obj.readStringList("required_tools"),
            recommendedPartIds = obj.readStringList("recommended_part_ids"),
            safetyWarningEn = obj.optString("safety_warning_en"),
            safetyWarningAr = obj.optString("safety_warning_ar"),
          ),
        )
      }
    }
  }

  private data class PartsAssetBundle(
    val items: List<SparePartPricingRecord>,
    val researchedAt: String,
    val sources: List<String>,
    val fxRates: Map<String, Double>,
  )

  private fun loadPartsPricingAsset(): PartsAssetBundle {
    val raw = appContext.assets.open(ASSET_PARTS_PRICING).bufferedReader(Charsets.UTF_8).use { it.readText() }
    val root = JSONObject(raw)
    val researchedAt = root.optString("researched_at", "")
    val sources = root.readStringList("sources")

    val fxObj = root.optJSONObject("fx_rates_from_usd")
    val fxMap = buildMap {
      if (fxObj != null) {
        val keys = fxObj.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          val v = fxObj.optDouble(k, 1.0)
          if (v > 0.0) put(k.uppercase(), v)
        }
      }
    }

    val arr = root.optJSONArray("items") ?: JSONArray()
    val items = buildList(arr.length()) {
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        add(
          SparePartPricingRecord(
            id = obj.optString("id"),
            category = obj.optString("category"),
            brandScope = obj.optString("brand_scope"),
            modelKeywords = obj.readStringList("model_keywords"),
            partType = obj.optString("part_type"),
            nameEn = obj.optString("name_en"),
            nameAr = obj.optString("name_ar"),
            aftermarketMinUsd = obj.optInt("aftermarket_part_min_usd", 0).coerceAtLeast(0),
            aftermarketMaxUsd = obj.optInt("aftermarket_part_max_usd", 0).coerceAtLeast(0),
            oemMinUsd = obj.optInt("oem_part_min_usd", 0).coerceAtLeast(0),
            oemMaxUsd = obj.optInt("oem_part_max_usd", 0).coerceAtLeast(0),
            laborMinUsd = obj.optInt("typical_labor_min_usd", 0).coerceAtLeast(0),
            laborMaxUsd = obj.optInt("typical_labor_max_usd", 0).coerceAtLeast(0),
            estimatedMinutes = obj.optInt("estimated_minutes", 45).coerceAtLeast(5),
            skillLevel = obj.optString("skill_level", "MEDIUM"),
            warrantyDaysRecommended = obj.optInt("warranty_days_recommended", 90),
            notesEn = obj.optString("notes_en"),
            notesAr = obj.optString("notes_ar"),
          ),
        )
      }
    }
    return PartsAssetBundle(items, researchedAt, sources, fxMap)
  }

  suspend fun searchRepairability(
    query: String = "",
    categoryFilter: String? = null,
    limit: Int = 120,
  ): List<RepairabilityIndexRecord> {
    ensureLoaded()
    val q = query.trim().lowercase()
    val tokens = tokenize(q)
    return repairabilityCatalog.asSequence()
      .filter { rec ->
        (categoryFilter.isNullOrBlank() || rec.category.equals(categoryFilter, ignoreCase = true)) &&
          (tokens.isEmpty() || tokens.all { t ->
            rec.normalizedBrand.lowercase().contains(t) ||
              rec.rawBrand.lowercase().contains(t) ||
              rec.model.lowercase().contains(t)
          })
      }
      .sortedWith(
        compareByDescending<RepairabilityIndexRecord> {
          if (q.isNotEmpty() && it.model.lowercase() == q) 3
          else if (q.isNotEmpty() && (it.model.lowercase().contains(q) || it.rawBrand.lowercase().contains(q))) 2
          else 0
        }.thenByDescending { it.repairabilityScore },
      )
      .take(limit.coerceAtLeast(1))
      .toList()
  }

  suspend fun searchFaults(
    query: String = "",
    categoryFilter: String? = null,
  ): List<FaultTaxonomyEntry> {
    ensureLoaded()
    val tokens = tokenize(query)
    return faultsCatalog.filter { entry ->
      val catOk = categoryFilter.isNullOrBlank() || entry.category.equals(categoryFilter, ignoreCase = true)
      if (!catOk) return@filter false
      if (tokens.isEmpty()) return@filter true
      val searchable = buildString {
        append(entry.titleEn).append(' ')
        append(entry.titleAr).append(' ')
        append(entry.subsystem).append(' ')
        append(entry.keywords.joinToString(" ")).append(' ')
        append(entry.symptomsEn.joinToString(" ")).append(' ')
        append(entry.symptomsAr.joinToString(" "))
      }.lowercase()
      tokens.any { it in searchable }
    }
  }

  suspend fun searchPartsPricing(
    query: String = "",
    categoryFilter: String? = null,
  ): List<SparePartPricingRecord> {
    ensureLoaded()
    val tokens = tokenize(query)
    return partsCatalog.filter { part ->
      val catOk = categoryFilter.isNullOrBlank() || part.category.equals(categoryFilter, ignoreCase = true)
      if (!catOk) return@filter false
      if (tokens.isEmpty()) return@filter true
      val searchable = buildString {
        append(part.brandScope).append(' ')
        append(part.partType).append(' ')
        append(part.nameEn).append(' ')
        append(part.nameAr).append(' ')
        append(part.modelKeywords.joinToString(" "))
      }.lowercase()
      tokens.any { it in searchable }
    }
  }

  suspend fun findGroundedContext(
    categoryHint: String,
    brandHint: String,
    modelHint: String,
    symptomHint: String,
  ): MultiDbGroundedMatch {
    val stats = ensureLoaded()
    val normalizedCat = mapAppCategoryToKnowledgeCategory(categoryHint)
    val brandTokens = tokenize(brandHint)
    val modelTokens = tokenize(modelHint)
    val symptomTokens = tokenize(symptomHint)

    val repairabilityMatches = repairabilityCatalog
      .mapNotNull { rec ->
        var score = 0
        if (normalizedCat != null && rec.category.equals(normalizedCat, ignoreCase = true)) score += 3
        val hayBrand = rec.normalizedBrand.lowercase()
        val hayModel = rec.model.lowercase()
        brandTokens.forEach { if (it in hayBrand || it in rec.rawBrand.lowercase()) score += 5 }
        modelTokens.forEach {
          if (it in hayModel) score += 8
        }
        if (score >= 5) rec to score else null
      }
      .sortedByDescending { it.second }
      .map { it.first }
      .distinctBy { "${it.normalizedBrand}|${it.model}" }
      .take(4)

    val faultMatches = faultsCatalog
      .mapNotNull { entry ->
        var score = 0
        if (normalizedCat != null && entry.category.equals(normalizedCat, ignoreCase = true)) score += 4
        val hay = buildString {
          append(entry.titleEn).append(' ')
          append(entry.titleAr).append(' ')
          append(entry.subsystem).append(' ')
          append(entry.keywords.joinToString(" ")).append(' ')
          append(entry.symptomsEn.joinToString(" ")).append(' ')
          append(entry.symptomsAr.joinToString(" ")).append(' ')
          append(entry.visualCuesEn.joinToString(" ")).append(' ')
          append(entry.visualCuesAr.joinToString(" "))
        }.lowercase()
        symptomTokens.forEach { if (it in hay) score += 6 }
        modelTokens.forEach { if (it in hay) score += 2 }
        if (score > 0) entry to score else null
      }
      .sortedByDescending { it.second }
      .map { it.first }
      .take(4)

    val linkedPartIds = faultMatches.flatMap { it.recommendedPartIds }.toSet()
    val partMatches = partsCatalog
      .mapNotNull { part ->
        var score = 0
        if (normalizedCat != null && part.category.equals(normalizedCat, ignoreCase = true)) score += 3
        if (part.id in linkedPartIds) score += 8
        val hay = "${part.brandScope} ${part.nameEn} ${part.nameAr} ${part.partType} ${part.modelKeywords.joinToString(" ")}".lowercase()
        brandTokens.forEach { if (it in hay) score += 5 }
        modelTokens.forEach { if (it in hay) score += 6 }
        symptomTokens.forEach { if (it in hay) score += 4 }
        if (score >= 3) part to score else null
      }
      .sortedByDescending { it.second }
      .map { it.first }
      .take(5)

    return MultiDbGroundedMatch(
      repairabilityMatches = repairabilityMatches,
      faultMatches = faultMatches,
      partMatches = partMatches,
      fxRatesFromUsd = stats.fxRatesFromUsd,
    )
  }

  fun partById(id: String): SparePartPricingRecord? = partsCatalog.firstOrNull { it.id == id }

  companion object {
    fun mapAppCategoryToKnowledgeCategory(appCategory: String): String? {
      val clean = appCategory.trim().uppercase()
      return when {
        clean.contains("PHONE") || clean.contains("TABLET") -> "Smartphone"
        clean.contains("LAPTOP") || clean.contains("MAC") || clean.contains("PC") -> "Laptop"
        clean.contains("TV") || clean.contains("TELEVISION") || clean.contains("ELECTRONICS") -> "TV"
        clean.contains("MOWER") || clean.contains("APPLIANCE") -> "Mower"
        else -> null
      }
    }

    fun normalizeBrand(rawBrand: String): String {
      val trimmed = rawBrand.trim()
      if (trimmed.isEmpty() || trimmed in setOf("?", "-", "–", "—")) return "Unlisted"
      val lower = trimmed.lowercase()
      return when {
        "samsung" in lower -> "Samsung"
        "xiaomi" in lower || "redmi" in lower || "poco" in lower -> "Xiaomi"
        "apple" in lower || "iphone" in lower || "macbook" in lower -> "Apple"
        "huawei" in lower -> "Huawei"
        "asus" in lower -> "ASUS"
        "hmd" in lower || "nokia" in lower -> "Nokia / HMD"
        "microsoft" in lower || "surface" in lower -> "Microsoft"
        "philips" in lower -> "Philips"
        "hisense" in lower -> "Hisense"
        "oneplus" in lower -> "OnePlus"
        "oppo" in lower -> "OPPO"
        "google" in lower || "pixel" in lower -> "Google"
        "sony" in lower -> "Sony"
        "lenovo" in lower || "motorola" in lower -> if ("motorola" in lower) "Motorola" else "Lenovo"
        "hp" == lower || "hewlett" in lower -> "HP"
        "dell" in lower -> "Dell"
        "acer" in lower -> "Acer"
        "lg" == lower || lower.startsWith("lg ") -> "LG"
        "worx" in lower -> "Worx"
        "husqvarna" in lower -> "Husqvarna"
        trimmed.all { it.isDigit() || it == '/' || it == '-' } -> "Catalog Code"
        else -> trimmed.lowercase().split(" ").filter { it.isNotBlank() }.joinToString(" ") { part ->
          part.replaceFirstChar { ch -> ch.uppercaseChar() }
        }
      }
    }

    private fun cleanModelLabel(rawModel: String): String {
      val trimmed = rawModel.trim()
      if (trimmed.isEmpty() || trimmed in setOf("?", "-", "–", "—", "null")) {
        return "Reference Model"
      }
      return trimmed
    }

    private fun tokenize(input: String): List<String> =
      input.trim()
        .lowercase()
        .split(Regex("[\\s,;/|_\\-]+"))
        .map { it.trim() }
        .filter { it.length >= 2 }
  }
}

private fun JSONObject.readStringList(key: String): List<String> {
  val arr = optJSONArray(key) ?: return emptyList()
  return buildList(arr.length()) {
    for (i in 0 until arr.length()) {
      val item = arr.optString(i).trim()
      if (item.isNotEmpty()) add(item)
    }
  }
}
