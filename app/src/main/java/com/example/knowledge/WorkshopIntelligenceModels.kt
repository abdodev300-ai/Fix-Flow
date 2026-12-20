package com.example.knowledge

import java.util.Locale
import kotlin.math.roundToInt

data class RepairabilityIndexRecord(
  val rawBrand: String,
  val normalizedBrand: String,
  val model: String,
  val category: String,
  val repairabilityScore: Double,
  val maxScore: Double,
  val difficulty: String,
  val difficultyAr: String,
  val sourcePage: Int,
  val imageUrl: String,
) {
  fun localizedDifficulty(isArabic: Boolean): String = if (isArabic) {
    difficultyAr.ifBlank {
      when (difficulty.lowercase()) {
        "easy" -> "سهلة"
        "hard" -> "صعبة / حساسة"
        else -> "متوسطة"
      }
    }
  } else {
    when (difficulty.lowercase()) {
      "easy" -> "Easy"
      "hard" -> "Hard / Sensitive"
      else -> "Medium"
    }
  }

  fun scoreFormatted(): String = String.format(Locale.US, "%.1f / %.0f", repairabilityScore, maxScore)
}

data class FaultTaxonomyEntry(
  val id: String,
  val category: String,
  val subsystem: String,
  val severity: String,
  val complexity: String,
  val estimatedMinutes: Int,
  val titleEn: String,
  val titleAr: String,
  val visualCuesEn: List<String>,
  val visualCuesAr: List<String>,
  val symptomsEn: List<String>,
  val symptomsAr: List<String>,
  val keywords: List<String>,
  val probableCausesEn: List<String>,
  val probableCausesAr: List<String>,
  val benchTestsEn: List<String>,
  val benchTestsAr: List<String>,
  val repairProcedureEn: List<String>,
  val repairProcedureAr: List<String>,
  val requiredTools: List<String>,
  val recommendedPartIds: List<String>,
  val safetyWarningEn: String,
  val safetyWarningAr: String,
) {
  fun title(isArabic: Boolean): String = if (isArabic) titleAr.ifBlank { titleEn } else titleEn
  fun visualCues(isArabic: Boolean): List<String> = if (isArabic) visualCuesAr.ifEmpty { visualCuesEn } else visualCuesEn
  fun probableCauses(isArabic: Boolean): List<String> = if (isArabic) probableCausesAr.ifEmpty { probableCausesEn } else probableCausesEn
  fun benchTests(isArabic: Boolean): List<String> = if (isArabic) benchTestsAr.ifEmpty { benchTestsEn } else benchTestsEn
  fun repairProcedure(isArabic: Boolean): List<String> = if (isArabic) repairProcedureAr.ifEmpty { repairProcedureEn } else repairProcedureEn
  fun safetyWarning(isArabic: Boolean): String = if (isArabic) safetyWarningAr.ifBlank { safetyWarningEn } else safetyWarningEn
}

data class SparePartPricingRecord(
  val id: String,
  val category: String,
  val brandScope: String,
  val modelKeywords: List<String>,
  val partType: String,
  val nameEn: String,
  val nameAr: String,
  val aftermarketMinUsd: Int,
  val aftermarketMaxUsd: Int,
  val oemMinUsd: Int,
  val oemMaxUsd: Int,
  val laborMinUsd: Int,
  val laborMaxUsd: Int,
  val estimatedMinutes: Int,
  val skillLevel: String,
  val warrantyDaysRecommended: Int,
  val notesEn: String,
  val notesAr: String,
) {
  fun name(isArabic: Boolean): String = if (isArabic) nameAr.ifBlank { nameEn } else nameEn
  fun notes(isArabic: Boolean): String = if (isArabic) notesAr.ifBlank { notesEn } else notesEn

  val totalMinUsd: Int get() = aftermarketMinUsd + laborMinUsd
  val totalMaxUsd: Int get() = oemMaxUsd + laborMaxUsd
}

data class KnowledgeBaseStats(
  val repairabilityTotal: Int = 0,
  val repairabilityCategories: Map<String, Int> = emptyMap(),
  val faultsTotal: Int = 0,
  val partsPricingTotal: Int = 0,
  val partsResearchedAt: String = "",
  val pricingSources: List<String> = emptyList(),
  val fxRatesFromUsd: Map<String, Double> = emptyMap(),
)

data class MultiDbGroundedMatch(
  val repairabilityMatches: List<RepairabilityIndexRecord> = emptyList(),
  val faultMatches: List<FaultTaxonomyEntry> = emptyList(),
  val partMatches: List<SparePartPricingRecord> = emptyList(),
  val fxRatesFromUsd: Map<String, Double> = emptyMap(),
)

object KnowledgePricingFormatter {
  fun convertUsd(usdAmount: Int, currencyCode: String, fxRates: Map<String, Double>): Long {
    val rate = fxRates[currencyCode.uppercase()] ?: 1.0
    return (usdAmount * rate).roundToInt().toLong()
  }

  fun formatUsdRange(
    minUsd: Int,
    maxUsd: Int,
    targetCurrency: String,
    fxRates: Map<String, Double>,
  ): String {
    val cleanCurrency = targetCurrency.trim().uppercase().ifBlank { "USD" }
    val rate = fxRates[cleanCurrency]
    return if (rate == null || cleanCurrency == "USD") {
      "$$minUsd–$$maxUsd"
    } else {
      val localMin = (minUsd * rate).roundToInt()
      val localMax = (maxUsd * rate).roundToInt()
      "$$minUsd–$$maxUsd (~$localMin–$localMax $cleanCurrency)"
    }
  }
}
