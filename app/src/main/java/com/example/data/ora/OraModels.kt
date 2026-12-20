package com.example.data.ora

enum class OraScope(val labelEn: String, val labelAr: String) {
  EEE("EEE Electronics", "الأجهزة الكهربائية والإلكترونية (EEE)"),
  NON_EEE("Non-EEE Unpowered (Isolated)", "المنتجات غير الكهربائية — معزولة (Non-EEE)"),
}

data class OraDatasetAttribution(
  val datasetName: String = "Open Repair Data v0.3",
  val datasetVersion: String = "ORDS v0.3",
  val snapshotTag: String = "202607",
  val dataUpdatedLabel: String = "October 2026 (including data to end of July 2026)",
  val licenseCode: String = "CC-BY-SA-4.0",
  val licenseName: String = "Creative Commons Attribution-ShareAlike 4.0 International",
  val licenseUrl: String = "https://creativecommons.org/licenses/by-sa/4.0/",
  val sourceUrl: String = "https://openrepair.org/open-data/downloads/",
  val archiveFilename: String = "OpenRepairData_v0.3_aggregate_202607.zip",
  val archiveSha256: String = "48479df5238feecd52507db20faf9561a35818b9bfb70a0d96091c0af8853775",
  val attributionText: String = "Data source: Open Repair Alliance. Dataset: Open Repair Data v0.3. License: CC BY-SA 4.0. Source: https://openrepair.org/open-data/downloads/",
  val announcedEeeCount: Int = 416282,
  val announcedNonEeeCount: Int = 203591,
  val importedEeeCount: Int = 416282,
  val importedNonEeeCount: Int = 203591,
)

data class OraOverallMetrics(
  val totalCount: Int = 0,
  val fixedCount: Int = 0,
  val repairableCount: Int = 0,
  val endOfLifeCount: Int = 0,
  val unknownCount: Int = 0,
  val withProblemCount: Int = 0,
  val withBrandCount: Int = 0,
  val withAgeCount: Int = 0,
  val anomalyCount: Int = 0,
  val fixedRatePct: Double = 0.0,
  val recoverableRatePct: Double = 0.0,
)

data class OraDimensionStat(
  val key: String,
  val totalCount: Int,
  val fixedCount: Int,
  val repairableCount: Int,
  val endOfLifeCount: Int,
  val unknownCount: Int,
  val fixedRatePct: Double,
  val recoverableRatePct: Double,
)

data class OraCategoryMeta(
  val categoryId: Int,
  val productCategory: String,
  val fixflowCategoryCode: String,
  val nameAr: String,
  val recordCount: Int,
)

data class OraCategoryBrandStat(
  val productCategory: String,
  val brand: String,
  val totalCount: Int,
  val fixedCount: Int,
  val repairableCount: Int,
  val endOfLifeCount: Int,
  val fixedRatePct: Double,
)

data class OraRepairRecord(
  val id: String,
  val dataProvider: String,
  val country: String,
  val partnerProductCategory: String,
  val productCategory: String,
  val productCategoryId: Int,
  val fixflowCategoryCode: String,
  val brand: String,
  val brandIsUnknown: Boolean,
  val yearOfManufacture: String,
  val yearAnomalyFlag: Boolean,
  val productAge: String,
  val ageAnomalyFlag: Boolean,
  val repairStatus: String,
  val repairBarrier: String,
  val eventDate: String,
  val problem: String,
)

data class OraDataQualityLimits(
  val brandCompletenessPct: Double = 0.0,
  val problemTextCompletenessPct: Double = 0.0,
  val productAgeCompletenessPct: Double = 0.0,
  val flaggedAnomalies: Int = 0,
)

data class OraAnalyticsOverview(
  val scope: OraScope,
  val attribution: OraDatasetAttribution,
  val overall: OraOverallMetrics,
  val qualityLimits: OraDataQualityLimits,
  val categories: List<OraCategoryMeta>,
  val topCategoryStats: List<OraDimensionStat>,
  val topBrands: List<OraDimensionStat>,
  val topCountries: List<OraDimensionStat>,
  val barriers: List<OraDimensionStat>,
  val yearlyTrend: List<OraDimensionStat>,
  val providers: List<OraDimensionStat>,
  val categoryBrandStats: List<OraCategoryBrandStat>,
)

data class OraSearchFilter(
  val scope: OraScope = OraScope.EEE,
  val query: String = "",
  val productCategory: String? = null,
  val brand: String? = null,
  val country: String? = null,
  val repairStatus: String? = null,
  val repairBarrier: String? = null,
  val limit: Int = 40,
)

data class OraSearchResult(
  val scope: OraScope,
  val usingFullLocalSqlite: Boolean,
  val totalDatasetRowsInScope: Int,
  val matchedCount: Int,
  val fixedCount: Int,
  val repairableCount: Int,
  val endOfLifeCount: Int,
  val unknownCount: Int,
  val fixedRatePct: Double,
  val recoverableRatePct: Double,
  val unknownBrandCount: Int,
  val missingProblemCount: Int,
  val matchedCategoryBrandStat: OraCategoryBrandStat? = null,
  val records: List<OraRepairRecord> = emptyList(),
  val attribution: OraDatasetAttribution = OraDatasetAttribution(),
)

data class OraAiEvidenceContext(
  val queryLabel: String,
  val productCategory: String?,
  val brand: String?,
  val symptomQuery: String,
  val matchedRecordsCount: Int,
  val fixedRatePct: Double,
  val recoverableRatePct: Double,
  val topBarriers: List<Pair<String, Int>>,
  val categoryBrandStat: OraCategoryBrandStat?,
  val sampleCases: List<OraRepairRecord>,
  val usingFullLocalSqlite: Boolean,
  val broadenedWithoutBrand: Boolean,
  val attribution: OraDatasetAttribution,
)

data class OraLocalDbStatus(
  val localDbExists: Boolean = false,
  val localEeeCount: Int = 0,
  val localNonEeeCount: Int = 0,
  val lastImportAt: String = "",
  val localDbBytes: Long = 0L,
)

data class OraImportResult(
  val eeeProcessed: Int,
  val eeeInserted: Int,
  val eeeSkippedDuplicate: Int,
  val nonEeeProcessed: Int,
  val nonEeeInserted: Int,
  val nonEeeSkippedDuplicate: Int,
  val anomaliesFlagged: Int,
  val elapsedMs: Long,
)
