package com.example.data.ora

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Unified repository for the isolated Open Repair Alliance Knowledge Layer (CC BY-SA 4.0).
 * Reads verified precomputed stats/cases from assets (`ora_v03_verified_summary.json`)
 * and transparently upgrades to all 619,873 local records when the user imports `OpenRepairData_v0.3_*.zip`
 * into `open_repair_kb.db`. Never touches `fixflow_workshop.db`.
 */
class OraKnowledgeRepository(private val context: Context) {

  private val dbHelper = OraDatabaseHelper(context)

  @Volatile
  private var cachedBundle: ParsedOraBundle? = null

  private data class ParsedOraBundle(
    val attribution: OraDatasetAttribution,
    val eeeAnalytics: OraAnalyticsOverview,
    val nonEeeAnalytics: OraAnalyticsOverview,
    val categoryBrandStats: List<OraCategoryBrandStat>,
    val eeeCases: List<OraRepairRecord>,
    val nonEeeCases: List<OraRepairRecord>,
  )

  private fun ensureBundle(): ParsedOraBundle {
    cachedBundle?.let { return it }
    synchronized(this) {
      cachedBundle?.let { return it }
      val raw = context.assets.open("ora/ora_v03_verified_summary.json").bufferedReader().use { it.readText() }
      val root = JSONObject(raw)
      val attrObj = root.getJSONObject("attribution")
      val attribution = OraDatasetAttribution(
        datasetName = attrObj.optString("dataset_name", "Open Repair Data v0.3"),
        datasetVersion = attrObj.optString("dataset_version", "ORDS v0.3"),
        snapshotTag = attrObj.optString("snapshot_tag", "202607"),
        dataUpdatedLabel = attrObj.optString("data_updated_label", "October 2026 (including data to end of July 2026)"),
        licenseCode = attrObj.optString("license_code", "CC-BY-SA-4.0"),
        licenseName = attrObj.optString("license_name", "Creative Commons Attribution-ShareAlike 4.0 International"),
        licenseUrl = attrObj.optString("license_url", "https://creativecommons.org/licenses/by-sa/4.0/"),
        sourceUrl = attrObj.optString("source_url", "https://openrepair.org/open-data/downloads/"),
        archiveFilename = attrObj.optString("archive_filename", "OpenRepairData_v0.3_aggregate_202607.zip"),
        archiveSha256 = attrObj.optString("archive_sha256", ""),
        attributionText = attrObj.optString("attribution_text", ""),
        announcedEeeCount = attrObj.optInt("announced_eee_count", 416282),
        announcedNonEeeCount = attrObj.optInt("announced_non_eee_count", 203591),
        importedEeeCount = attrObj.optInt("imported_eee_count", 416282),
        importedNonEeeCount = attrObj.optInt("imported_non_eee_count", 203591),
      )

      val catBrandStats = parseCategoryBrandStats(root.getJSONArray("category_brand_stats"))
      val eeeCats = parseCategories(root.getJSONArray("eee_categories"), isEee = true)
      val nonEeeCats = parseCategories(root.getJSONArray("non_eee_categories"), isEee = false)

      val eeeAnalytics = parseAnalytics(
        obj = root.getJSONObject("eee"),
        scope = OraScope.EEE,
        attribution = attribution,
        categories = eeeCats,
        categoryBrandStats = catBrandStats,
      )
      val nonEeeAnalytics = parseAnalytics(
        obj = root.getJSONObject("non_eee"),
        scope = OraScope.NON_EEE,
        attribution = attribution,
        categories = nonEeeCats,
        categoryBrandStats = emptyList(),
      )

      val eeeCases = parseRecords(root.getJSONArray("eee_representative_cases"))
      val nonEeeCases = parseRecords(root.getJSONArray("non_eee_representative_cases"))

      val parsed = ParsedOraBundle(
        attribution = attribution,
        eeeAnalytics = eeeAnalytics,
        nonEeeAnalytics = nonEeeAnalytics,
        categoryBrandStats = catBrandStats,
        eeeCases = eeeCases,
        nonEeeCases = nonEeeCases,
      )
      cachedBundle = parsed
      return parsed
    }
  }

  private fun parseAnalytics(
    obj: JSONObject,
    scope: OraScope,
    attribution: OraDatasetAttribution,
    categories: List<OraCategoryMeta>,
    categoryBrandStats: List<OraCategoryBrandStat>,
  ): OraAnalyticsOverview {
    val ov = obj.getJSONObject("overall")
    val overall = OraOverallMetrics(
      totalCount = ov.optInt("total_count"),
      fixedCount = ov.optInt("fixed_count"),
      repairableCount = ov.optInt("repairable_count"),
      endOfLifeCount = ov.optInt("end_of_life_count"),
      unknownCount = ov.optInt("unknown_count"),
      withProblemCount = ov.optInt("with_problem_count"),
      withBrandCount = ov.optInt("with_brand_count"),
      withAgeCount = ov.optInt("with_age_count"),
      anomalyCount = ov.optInt("anomaly_count"),
      fixedRatePct = ov.optDouble("fixed_rate_pct", 0.0),
      recoverableRatePct = ov.optDouble("recoverable_rate_pct", 0.0),
    )
    val ql = obj.getJSONObject("data_quality_limits")
    val limits = OraDataQualityLimits(
      brandCompletenessPct = ql.optDouble("brand_completeness_pct", 0.0),
      problemTextCompletenessPct = ql.optDouble("problem_text_completeness_pct", 0.0),
      productAgeCompletenessPct = ql.optDouble("product_age_completeness_pct", 0.0),
      flaggedAnomalies = ql.optInt("flagged_year_or_age_anomalies", 0),
    )

    return OraAnalyticsOverview(
      scope = scope,
      attribution = attribution,
      overall = overall,
      qualityLimits = limits,
      categories = categories,
      topCategoryStats = parseDimensionStats(obj.getJSONArray("top_categories")),
      topBrands = parseDimensionStats(obj.getJSONArray("top_brands")),
      topCountries = parseDimensionStats(obj.getJSONArray("top_countries")),
      barriers = parseDimensionStats(obj.getJSONArray("repair_barriers")),
      yearlyTrend = parseDimensionStats(obj.getJSONArray("yearly_trend")),
      providers = parseDimensionStats(obj.getJSONArray("data_providers")),
      categoryBrandStats = categoryBrandStats,
    )
  }

  private fun parseDimensionStats(arr: JSONArray): List<OraDimensionStat> =
    (0 until arr.length()).map { i ->
      val o = arr.getJSONObject(i)
      OraDimensionStat(
        key = o.optString("dim_key"),
        totalCount = o.optInt("total_count"),
        fixedCount = o.optInt("fixed_count"),
        repairableCount = o.optInt("repairable_count"),
        endOfLifeCount = o.optInt("end_of_life_count"),
        unknownCount = o.optInt("unknown_count"),
        fixedRatePct = o.optDouble("fixed_rate_pct", 0.0),
        recoverableRatePct = o.optDouble("recoverable_rate_pct", 0.0),
      )
    }

  private fun parseCategories(arr: JSONArray, isEee: Boolean): List<OraCategoryMeta> =
    (0 until arr.length()).map { i ->
      val o = arr.getJSONObject(i)
      OraCategoryMeta(
        categoryId = o.optInt("product_category_id", 0),
        productCategory = o.optString("product_category"),
        fixflowCategoryCode = if (isEee) o.optString("fixflow_category_code") else "",
        nameAr = o.optString("name_ar"),
        recordCount = o.optInt("record_count"),
      )
    }

  private fun parseCategoryBrandStats(arr: JSONArray): List<OraCategoryBrandStat> =
    (0 until arr.length()).map { i ->
      val o = arr.getJSONObject(i)
      OraCategoryBrandStat(
        productCategory = o.optString("product_category"),
        brand = o.optString("brand"),
        totalCount = o.optInt("total_count"),
        fixedCount = o.optInt("fixed_count"),
        repairableCount = o.optInt("repairable_count"),
        endOfLifeCount = o.optInt("end_of_life_count"),
        fixedRatePct = o.optDouble("fixed_rate_pct", 0.0),
      )
    }

  private fun parseRecords(arr: JSONArray): List<OraRepairRecord> =
    (0 until arr.length()).map { i ->
      val o = arr.getJSONObject(i)
      OraRepairRecord(
        id = o.optString("id"),
        dataProvider = o.optString("data_provider"),
        country = o.optString("country"),
        partnerProductCategory = o.optString("partner_product_category"),
        productCategory = o.optString("product_category"),
        productCategoryId = o.optInt("product_category_id", 0),
        fixflowCategoryCode = o.optString("fixflow_category_code"),
        brand = o.optString("brand"),
        brandIsUnknown = o.optInt("brand_is_unknown", 0) == 1,
        yearOfManufacture = o.optString("year_of_manufacture"),
        yearAnomalyFlag = o.optInt("year_anomaly_flag", 0) == 1,
        productAge = o.optString("product_age"),
        ageAnomalyFlag = o.optInt("age_anomaly_flag", 0) == 1,
        repairStatus = o.optString("repair_status"),
        repairBarrier = o.optString("repair_barrier_if_end_of_life"),
        eventDate = o.optString("event_date"),
        problem = o.optString("problem"),
      )
    }

  suspend fun getAnalytics(scope: OraScope): OraAnalyticsOverview = withContext(Dispatchers.IO) {
    val bundle = ensureBundle()
    if (scope == OraScope.EEE) bundle.eeeAnalytics else bundle.nonEeeAnalytics
  }

  suspend fun getLocalDbStatus(): OraLocalDbStatus = withContext(Dispatchers.IO) {
    dbHelper.getStatus()
  }

  suspend fun importZipFromUri(
    uri: Uri,
    onProgress: (eee: Int, nonEee: Int) -> Unit = { _, _ -> },
  ): Result<OraImportResult> = withContext(Dispatchers.IO) {
    runCatching {
      val stream = context.contentResolver.openInputStream(uri)
        ?: error("Unable to open selected ORA ZIP file.")
      stream.use { dbHelper.importOraZipStream(it, onProgress = onProgress) }
    }
  }

  suspend fun importZipFromStream(
    stream: java.io.InputStream,
    onProgress: (eee: Int, nonEee: Int) -> Unit = { _, _ -> },
  ): Result<OraImportResult> = withContext(Dispatchers.IO) {
    runCatching { dbHelper.importOraZipStream(stream, onProgress = onProgress) }
  }

  suspend fun rollbackClearLocalDb() = withContext(Dispatchers.IO) {
    dbHelper.clearLocalOraData()
  }

  suspend fun search(filter: OraSearchFilter): OraSearchResult = withContext(Dispatchers.IO) {
    val bundle = ensureBundle()

    val localResult = dbHelper.searchLocal(filter)
    if (localResult != null) {
      val cbMatch = findMatchingCatBrandStat(bundle, filter)
      return@withContext localResult.copy(
        matchedCategoryBrandStat = cbMatch,
        attribution = bundle.attribution,
      )
    }

    val sourceCases = if (filter.scope == OraScope.EEE) bundle.eeeCases else bundle.nonEeeCases
    val analytics = if (filter.scope == OraScope.EEE) bundle.eeeAnalytics else bundle.nonEeeAnalytics
    val qTokens = filter.query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }

    val filtered = sourceCases.filter { rec ->
      val catOk = filter.productCategory.isNullOrBlank() || rec.productCategory.equals(filter.productCategory, ignoreCase = true)
      val brandOk = filter.brand.isNullOrBlank() || rec.brand.equals(filter.brand.trim(), ignoreCase = true)
      val countryOk = filter.country.isNullOrBlank() || rec.country.equals(filter.country.trim(), ignoreCase = true)
      val statusOk = filter.repairStatus.isNullOrBlank() || rec.repairStatus.equals(filter.repairStatus, ignoreCase = true)
      val barrierOk = filter.repairBarrier.isNullOrBlank() || rec.repairBarrier.equals(filter.repairBarrier, ignoreCase = true)
      val qOk = if (qTokens.isEmpty()) {
        true
      } else {
        val hay = "${rec.productCategory} ${rec.partnerProductCategory} ${rec.brand} ${rec.country} ${rec.repairStatus} ${rec.repairBarrier} ${rec.problem}".lowercase()
        qTokens.all { hay.contains(it) }
      }
      catOk && brandOk && countryOk && statusOk && barrierOk && qOk
    }

    val cbMatch = findMatchingCatBrandStat(bundle, filter)
    val dimStat = when {
      cbMatch != null && filter.country.isNullOrBlank() && filter.repairStatus.isNullOrBlank() && qTokens.isEmpty() -> null
      !filter.productCategory.isNullOrBlank() && filter.brand.isNullOrBlank() && filter.country.isNullOrBlank() && filter.repairStatus.isNullOrBlank() && qTokens.isEmpty() ->
        analytics.topCategoryStats.firstOrNull { it.key.equals(filter.productCategory, ignoreCase = true) }
      filter.productCategory.isNullOrBlank() && !filter.brand.isNullOrBlank() && filter.country.isNullOrBlank() && filter.repairStatus.isNullOrBlank() && qTokens.isEmpty() ->
        analytics.topBrands.firstOrNull { it.key.equals(filter.brand.trim(), ignoreCase = true) }
      filter.productCategory.isNullOrBlank() && filter.brand.isNullOrBlank() && !filter.country.isNullOrBlank() && filter.repairStatus.isNullOrBlank() && qTokens.isEmpty() ->
        analytics.topCountries.firstOrNull { it.key.equals(filter.country.trim(), ignoreCase = true) }
      filter.productCategory.isNullOrBlank() && filter.brand.isNullOrBlank() && filter.country.isNullOrBlank() && filter.repairStatus.isNullOrBlank() && qTokens.isEmpty() ->
        OraDimensionStat(
          key = "ALL",
          totalCount = analytics.overall.totalCount,
          fixedCount = analytics.overall.fixedCount,
          repairableCount = analytics.overall.repairableCount,
          endOfLifeCount = analytics.overall.endOfLifeCount,
          unknownCount = analytics.overall.unknownCount,
          fixedRatePct = analytics.overall.fixedRatePct,
          recoverableRatePct = analytics.overall.recoverableRatePct,
        )
      else -> null
    }

    val fixedInFiltered = filtered.count { it.repairStatus == "Fixed" }
    val repairableInFiltered = filtered.count { it.repairStatus == "Repairable" }
    val eolInFiltered = filtered.count { it.repairStatus == "End of life" }
    val unkInFiltered = filtered.count { it.repairStatus == "Unknown" }

    val matchedCount = cbMatch?.takeIf { qTokens.isEmpty() && filter.country.isNullOrBlank() && filter.repairStatus.isNullOrBlank() }?.totalCount
      ?: dimStat?.totalCount
      ?: filtered.size
    val fixedCount = cbMatch?.takeIf { qTokens.isEmpty() && filter.country.isNullOrBlank() && filter.repairStatus.isNullOrBlank() }?.fixedCount
      ?: dimStat?.fixedCount
      ?: fixedInFiltered
    val repairableCount = cbMatch?.takeIf { qTokens.isEmpty() && filter.country.isNullOrBlank() && filter.repairStatus.isNullOrBlank() }?.repairableCount
      ?: dimStat?.repairableCount
      ?: repairableInFiltered
    val eolCount = cbMatch?.takeIf { qTokens.isEmpty() && filter.country.isNullOrBlank() && filter.repairStatus.isNullOrBlank() }?.endOfLifeCount
      ?: dimStat?.endOfLifeCount
      ?: eolInFiltered
    val unknownCount = dimStat?.unknownCount ?: unkInFiltered
    val fixedRate = if (matchedCount > 0) kotlin.math.round((fixedCount * 10000.0) / matchedCount) / 100.0 else 0.0
    val recoverableRate = if (matchedCount > 0) kotlin.math.round(((fixedCount + repairableCount) * 10000.0) / matchedCount) / 100.0 else 0.0

    OraSearchResult(
      scope = filter.scope,
      usingFullLocalSqlite = false,
      totalDatasetRowsInScope = analytics.overall.totalCount,
      matchedCount = matchedCount,
      fixedCount = fixedCount,
      repairableCount = repairableCount,
      endOfLifeCount = eolCount,
      unknownCount = unknownCount,
      fixedRatePct = fixedRate,
      recoverableRatePct = recoverableRate,
      unknownBrandCount = filtered.count { it.brandIsUnknown },
      missingProblemCount = filtered.count { it.problem.isBlank() },
      matchedCategoryBrandStat = cbMatch,
      records = filtered.take(filter.limit.coerceIn(1, 100)),
      attribution = bundle.attribution,
    )
  }

  private fun findMatchingCatBrandStat(bundle: ParsedOraBundle, filter: OraSearchFilter): OraCategoryBrandStat? {
    if (filter.scope != OraScope.EEE) return null
    val cat = filter.productCategory?.trim().orEmpty()
    val br = filter.brand?.trim().orEmpty()
    if (cat.isBlank() || br.isBlank()) return null
    return bundle.categoryBrandStats.firstOrNull {
      it.productCategory.equals(cat, ignoreCase = true) && it.brand.equals(br, ignoreCase = true)
    }
  }

  /** Maps a FixFlow workshop device category string into the closest official ORA EEE category if possible. */
  fun suggestOraEeeCategory(workshopCategory: String): String? {
    val norm = workshopCategory.lowercase()
    return when {
      "mobile" in norm || "phone" in norm || "هاتف" in norm -> "Mobile"
      "tablet" in norm || "ipad" in norm || "تابلت" in norm -> "Tablet"
      "laptop" in norm || "notebook" in norm || "لابتوب" in norm -> "Laptop"
      "desktop" in norm || "pc" in norm || "كمبيوتر" in norm -> "Desktop computer"
      "tv" in norm || "screen" in norm || "monitor" in norm || "شاشة" in norm -> "Flat screen"
      "console" in norm || "playstation" in norm || "xbox" in norm || "ألعاب" in norm -> "Games console"
      "printer" in norm || "طابعة" in norm -> "Printer/scanner"
      "coffee" in norm || "قهوة" in norm -> "Coffee maker"
      "vacuum" in norm || "مكنسة" in norm -> "Vacuum"
      else -> null
    }
  }

  suspend fun buildAiEvidenceContext(
    productCategory: String?,
    brand: String?,
    symptomQuery: String,
  ): OraAiEvidenceContext = withContext(Dispatchers.IO) {
    val bundle = ensureBundle()
    var broadened = false
    var result = search(
      OraSearchFilter(
        scope = OraScope.EEE,
        query = symptomQuery,
        productCategory = productCategory,
        brand = brand,
        limit = 8,
      ),
    )
    if (result.records.isEmpty() && !brand.isNullOrBlank()) {
      broadened = true
      result = search(
        OraSearchFilter(
          scope = OraScope.EEE,
          query = symptomQuery,
          productCategory = productCategory,
          brand = null,
          limit = 8,
        ),
      )
    }
    if (result.records.isEmpty() && !productCategory.isNullOrBlank()) {
      result = search(
        OraSearchFilter(
          scope = OraScope.EEE,
          query = "",
          productCategory = productCategory,
          brand = null,
          limit = 8,
        ),
      )
    }

    val barriers = if (result.records.any { it.repairBarrier.isNotBlank() }) {
      result.records
        .filter { it.repairBarrier.isNotBlank() }
        .groupingBy { it.repairBarrier }
        .eachCount()
        .entries
        .sortedByDescending { it.value }
        .map { it.key to it.value }
    } else {
      bundle.eeeAnalytics.barriers.take(5).map { it.key to it.totalCount }
    }

    OraAiEvidenceContext(
      queryLabel = listOfNotNull(
        productCategory?.takeIf { it.isNotBlank() },
        brand?.takeIf { it.isNotBlank() },
        symptomQuery.takeIf { it.isNotBlank() },
      ).joinToString(" • ").ifBlank { "Open Repair Data v0.3 (EEE)" },
      productCategory = productCategory,
      brand = brand,
      symptomQuery = symptomQuery,
      matchedRecordsCount = result.matchedCount,
      fixedRatePct = result.fixedRatePct,
      recoverableRatePct = result.recoverableRatePct,
      topBarriers = barriers,
      categoryBrandStat = result.matchedCategoryBrandStat,
      sampleCases = result.records,
      usingFullLocalSqlite = result.usingFullLocalSqlite,
      broadenedWithoutBrand = broadened,
      attribution = bundle.attribution,
    )
  }
}
