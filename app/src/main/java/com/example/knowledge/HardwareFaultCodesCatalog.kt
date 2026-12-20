package com.example.knowledge

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val ASSET_FAULT_CODES = "knowledge/fixflow_fault_codes_db.json"

data class HardwareFaultCodeRecord(
  val code: String,
  val category: String,
  val brand: String,
  val titleEn: String,
  val titleAr: String,
  val subsystem: String,
  val symptomsEn: List<String>,
  val symptomsAr: List<String>,
  val rootCauseEn: String,
  val rootCauseAr: String,
  val benchChecksEn: List<String>,
  val benchChecksAr: List<String>,
  val repairabilityScore: Double,
  val fixProbabilityPct: Int,
  val difficulty: String,
  val estMinutes: Int,
  val keywords: List<String>,
) {
  fun title(isArabic: Boolean): String = if (isArabic) titleAr.ifBlank { titleEn } else titleEn
  fun symptoms(isArabic: Boolean): List<String> = if (isArabic) symptomsAr.ifEmpty { symptomsEn } else symptomsEn
  fun rootCause(isArabic: Boolean): String = if (isArabic) rootCauseAr.ifBlank { rootCauseEn } else rootCauseEn
  fun benchChecks(isArabic: Boolean): List<String> = if (isArabic) benchChecksAr.ifEmpty { benchChecksEn } else benchChecksEn
}

/**
 * Offline loader and ranked matcher for FixFlow's bundled hardware fault-code & rail catalog.
 */
class HardwareFaultCodesCatalog(private val context: Context? = null) {
  private val loadMutex = Mutex()

  @Volatile
  private var cached: List<HardwareFaultCodeRecord> = emptyList()

  @Volatile
  private var loaded = false

  fun seedForTesting(records: List<HardwareFaultCodeRecord>) {
    cached = records
    loaded = true
  }

  fun currentRecords(): List<HardwareFaultCodeRecord> = cached

  suspend fun ensureLoaded(): List<HardwareFaultCodeRecord> {
    if (loaded) return cached
    val appCtx = context?.applicationContext ?: return cached
    return loadMutex.withLock {
      if (loaded) return@withLock cached
      withContext(Dispatchers.IO) {
        val raw = runCatching {
          appCtx.assets.open(ASSET_FAULT_CODES).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrDefault("")
        val parsed = parseJson(raw)
        cached = parsed
        loaded = true
        parsed
      }
    }
  }

  fun search(query: String, limit: Int = 6): List<HardwareFaultCodeRecord> =
    searchRecords(cached, query, limit)

  companion object {
    fun parseJson(raw: String): List<HardwareFaultCodeRecord> {
      if (raw.isBlank()) return emptyList()
      return runCatching {
        val root = JSONObject(raw)
        val arr = root.optJSONArray("records") ?: return@runCatching emptyList()
        buildList(arr.length()) {
          for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            add(
              HardwareFaultCodeRecord(
                code = obj.optString("code").trim(),
                category = obj.optString("category", "Device").trim(),
                brand = obj.optString("brand").trim(),
                titleEn = obj.optString("title_en").trim(),
                titleAr = obj.optString("title_ar").trim(),
                subsystem = obj.optString("subsystem").trim(),
                symptomsEn = obj.readStringList("symptoms_en"),
                symptomsAr = obj.readStringList("symptoms_ar"),
                rootCauseEn = obj.optString("root_cause_en").trim(),
                rootCauseAr = obj.optString("root_cause_ar").trim(),
                benchChecksEn = obj.readStringList("bench_checks_en"),
                benchChecksAr = obj.readStringList("bench_checks_ar"),
                repairabilityScore = obj.optDouble("repairability_score", 7.0).coerceIn(1.0, 10.0),
                fixProbabilityPct = obj.optInt("fix_probability_pct", 75).coerceIn(0, 100),
                difficulty = obj.optString("difficulty", "MEDIUM").trim().uppercase(),
                estMinutes = obj.optInt("est_minutes", 45).coerceAtLeast(5),
                keywords = obj.readStringList("keywords"),
              ),
            )
          }
        }
      }.getOrDefault(emptyList())
    }

    fun searchRecords(
      records: List<HardwareFaultCodeRecord>,
      query: String,
      limit: Int = 6,
    ): List<HardwareFaultCodeRecord> {
      val clean = query.trim().lowercase()
      if (records.isEmpty()) return emptyList()
      if (clean.isBlank()) return records.take(limit)

      val tokens = clean.split(Regex("[\\s,;/|]+")).map { it.trim() }.filter { it.length >= 2 }
      if (tokens.isEmpty()) return emptyList()

      return records
        .mapNotNull { rec ->
          val codeLower = rec.code.lowercase()
          val haystack = buildString {
            append(codeLower).append(' ')
            append(rec.category).append(' ')
            append(rec.brand).append(' ')
            append(rec.subsystem).append(' ')
            append(rec.titleEn).append(' ')
            append(rec.titleAr).append(' ')
            append(rec.rootCauseEn).append(' ')
            append(rec.rootCauseAr).append(' ')
            append(rec.symptomsEn.joinToString(" ")).append(' ')
            append(rec.symptomsAr.joinToString(" ")).append(' ')
            append(rec.keywords.joinToString(" "))
          }.lowercase()

          var score = 0
          if (codeLower == clean) score += 40
          else if (clean.length >= 3 && codeLower.contains(clean)) score += 20
          else if (clean.length >= 4 && haystack.contains(clean)) score += 10

          tokens.forEach { token ->
            when {
              codeLower.contains(token) -> score += 12
              rec.keywords.any { it.lowercase() == token } -> score += 9
              rec.keywords.any { it.lowercase().contains(token) } -> score += 5
              rec.brand.lowercase().contains(token) -> score += 4
              haystack.contains(token) -> score += 3
            }
          }
          if (score > 0) rec to score else null
        }
        .sortedWith(compareByDescending<Pair<HardwareFaultCodeRecord, Int>> { it.second }.thenByDescending { it.first.fixProbabilityPct })
        .take(limit.coerceAtLeast(1))
        .map { it.first }
    }
  }
}

private fun JSONObject.readStringList(key: String): List<String> {
  val arr = optJSONArray(key) ?: return emptyList()
  return buildList(arr.length()) {
    for (i in 0 until arr.length()) {
      val s = arr.optString(i).trim()
      if (s.isNotEmpty()) add(s)
    }
  }
}
