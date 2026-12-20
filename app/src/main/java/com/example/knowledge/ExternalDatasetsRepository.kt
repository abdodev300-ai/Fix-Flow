package com.example.knowledge

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.roundToLong

private const val ASSET_HARDWARE_IDS = "knowledge/fixflow_hardware_ids_db.json"
private const val ASSET_REFURB_MARKET = "knowledge/fixflow_refurbished_market_db.json"
private const val ASSET_PROVENANCE = "knowledge/dataset_provenance.json"

data class HardwareIdRecord(
  val bus: String,
  val vid: String,
  val did: String,
  val vendor: String,
  val device: String,
) {
  fun formattedId(): String = "${vid.uppercase()}:${did.uppercase()}"
}

data class RefurbMarketRecord(
  val brand: String,
  val model: String,
  val category: String,
  val year: Int?,
  val minEur: Double,
  val medianEur: Double,
  val maxEur: Double,
  val newEur: Double?,
  val sampleTiers: Int,
)

enum class EconomicVerdict {
  REPAIR_APPROVED,
  ECONOMIC_BORDERLINE,
  REPLACE_RECOMMENDED,
}

data class RepairEconomicsAssessment(
  val matchedModel: RefurbMarketRecord,
  val estimatedRepairCents: Long,
  val marketMedianCents: Long,
  val repairToMarketPct: Int,
  val verdict: EconomicVerdict,
)

data class DownloadedDatasetProvenance(
  val id: String,
  val url: String,
  val license: String,
  val bytes: Long,
  val sha256: String,
)

data class ExternalDatasetsSnapshot(
  val hardwareVendorsCount: Int = 0,
  val hardwareDevicesCount: Int = 0,
  val refurbModelsCount: Int = 0,
  val provenance: List<DownloadedDatasetProvenance> = emptyList(),
)

class ExternalDatasetsRepository(private val context: Context? = null) {
  private val loadMutex = Mutex()

  @Volatile
  private var loaded = false

  @Volatile
  private var vendorsById: Map<String, String> = emptyMap()

  @Volatile
  private var hardwareDevices: List<HardwareIdRecord> = emptyList()

  @Volatile
  private var refurbCatalog: List<RefurbMarketRecord> = emptyList()

  @Volatile
  private var provenanceList: List<DownloadedDatasetProvenance> = emptyList()

  fun seedForTesting(
    vendors: Map<String, String>,
    devices: List<HardwareIdRecord>,
    refurbRecords: List<RefurbMarketRecord>,
    provenance: List<DownloadedDatasetProvenance> = emptyList(),
  ) {
    vendorsById = vendors.mapKeys { it.key.lowercase() }
    hardwareDevices = devices
    refurbCatalog = refurbRecords
    provenanceList = provenance
    loaded = true
  }

  suspend fun ensureLoaded(): ExternalDatasetsSnapshot {
    if (loaded) return snapshot()
    val appCtx = context?.applicationContext ?: return snapshot()
    return loadMutex.withLock {
      if (loaded) return@withLock snapshot()
      withContext(Dispatchers.IO) {
        val (vendors, devices) = parseHardwareIds(readAssetText(appCtx, ASSET_HARDWARE_IDS))
        val refurb = parseRefurbMarket(readAssetText(appCtx, ASSET_REFURB_MARKET))
        val prov = parseProvenance(readAssetText(appCtx, ASSET_PROVENANCE))
        vendorsById = vendors
        hardwareDevices = devices
        refurbCatalog = refurb
        provenanceList = prov
        loaded = true
        snapshot()
      }
    }
  }

  fun snapshot(): ExternalDatasetsSnapshot = ExternalDatasetsSnapshot(
    hardwareVendorsCount = vendorsById.size,
    hardwareDevicesCount = hardwareDevices.size,
    refurbModelsCount = refurbCatalog.size,
    provenance = provenanceList,
  )

  fun searchHardwareIds(query: String, limit: Int = 8): List<HardwareIdRecord> {
    val clean = query.trim().lowercase()
    if (hardwareDevices.isEmpty() && vendorsById.isEmpty()) return emptyList()
    if (clean.isBlank()) return hardwareDevices.take(limit)

    val vidDidMatch = Regex("([0-9a-f]{4})[:\\-_\\s]+([0-9a-f]{4})").find(clean)
    val tokens = clean.split(Regex("[\\s,:;/|_\\-]+")).map { it.trim() }.filter { it.length >= 2 }

    val deviceHits = hardwareDevices.mapNotNull { rec ->
      var score = 0
      if (vidDidMatch != null) {
        val qVid = vidDidMatch.groupValues[1]
        val qDid = vidDidMatch.groupValues[2]
        if (rec.vid == qVid && rec.did == qDid) score += 100
        else if (rec.vid == qVid) score += 20
      }
      val hay = "${rec.bus} ${rec.vid} ${rec.did} ${rec.vendor} ${rec.device}".lowercase()
      tokens.forEach { tok ->
        when {
          rec.vid == tok || rec.did == tok -> score += 25
          rec.vendor.lowercase().contains(tok) -> score += 8
          rec.device.lowercase().contains(tok) -> score += 10
          hay.contains(tok) -> score += 3
        }
      }
      if (score > 0) rec to score else null
    }.sortedByDescending { it.second }.map { it.first }.take(limit.coerceAtLeast(1))

    if (deviceHits.isNotEmpty() || tokens.isEmpty()) return deviceHits

    val vendorHits = vendorsById.entries
      .filter { (vid, name) -> tokens.any { it == vid || name.lowercase().contains(it) } }
      .take(limit)
      .map { (vid, name) ->
        HardwareIdRecord(bus = "VENDOR", vid = vid, did = "0000", vendor = name, device = "Vendor ID Registry Entry")
      }
    return vendorHits
  }

  fun searchRefurbMarket(query: String, limit: Int = 8): List<RefurbMarketRecord> {
    val clean = query.trim().lowercase()
    if (refurbCatalog.isEmpty()) return emptyList()
    if (clean.isBlank()) return refurbCatalog.take(limit)
    val tokens = clean.split(Regex("[\\s,;/|_\\-]+")).map { it.trim() }.filter { it.length >= 2 }
    if (tokens.isEmpty()) return emptyList()
    return refurbCatalog.mapNotNull { rec ->
      val hay = "${rec.brand} ${rec.model} ${rec.category}".lowercase()
      val matches = tokens.count { it in hay }
      if (matches > 0) rec to (matches * 10 + if (rec.model.lowercase() == clean) 25 else 0) else null
    }.sortedByDescending { it.second }.map { it.first }.take(limit.coerceAtLeast(1))
  }

  fun assessRepairEconomics(
    brand: String,
    model: String,
    estimatedRepairCents: Long,
    fxRatesFromUsd: Map<String, Double> = emptyMap(),
    currencyCode: String = "EUR",
  ): RepairEconomicsAssessment? {
    val query = "$brand $model".trim()
    val match = searchRefurbMarket(query, limit = 1).firstOrNull() ?: return null
    val marketEur = match.medianEur
    val marketCentsInTarget = convertEurToTargetCents(marketEur, currencyCode, fxRatesFromUsd)
    if (marketCentsInTarget <= 0L) return null
    val ratioPct = ((estimatedRepairCents.toDouble() / marketCentsInTarget.toDouble()) * 100.0)
      .roundToLong()
      .coerceIn(0L, 999L)
      .toInt()
    val verdict = when {
      ratioPct <= 45 -> EconomicVerdict.REPAIR_APPROVED
      ratioPct <= 70 -> EconomicVerdict.ECONOMIC_BORDERLINE
      else -> EconomicVerdict.REPLACE_RECOMMENDED
    }
    return RepairEconomicsAssessment(
      matchedModel = match,
      estimatedRepairCents = estimatedRepairCents.coerceAtLeast(0L),
      marketMedianCents = marketCentsInTarget,
      repairToMarketPct = ratioPct,
      verdict = verdict,
    )
  }

  private fun convertEurToTargetCents(
    eurAmount: Double,
    currencyCode: String,
    fxRatesFromUsd: Map<String, Double>,
  ): Long {
    val cleanCode = currencyCode.trim().uppercase()
    if (cleanCode == "EUR" || cleanCode.isBlank()) return (eurAmount * 100.0).roundToLong()
    val eurPerUsd = fxRatesFromUsd["EUR"] ?: 0.92
    val targetPerUsd = fxRatesFromUsd[cleanCode] ?: when (cleanCode) {
      "USD" -> 1.0
      "GBP" -> 0.79
      "CHF" -> 0.88
      "SAR" -> 3.75
      "AED" -> 3.67
      "EGP" -> 49.0
      "CAD" -> 1.38
      "AUD" -> 1.52
      "JPY" -> 152.0
      else -> 1.0
    }
    val usd = eurAmount / eurPerUsd.coerceAtLeast(0.01)
    return (usd * targetPerUsd * 100.0).roundToLong()
  }

  private fun readAssetText(ctx: Context, path: String): String =
    runCatching { ctx.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() } }.getOrDefault("")

  companion object {
    fun parseHardwareIds(raw: String): Pair<Map<String, String>, List<HardwareIdRecord>> {
      if (raw.isBlank()) return emptyMap<String, String>() to emptyList()
      return runCatching {
        val root = JSONObject(raw)
        val vendorsArr = root.optJSONArray("vendors")
        val vendors = buildMap {
          if (vendorsArr != null) {
            for (i in 0 until vendorsArr.length()) {
              val o = vendorsArr.optJSONObject(i) ?: continue
              val vid = o.optString("vid").trim().lowercase()
              val name = o.optString("name").trim()
              if (vid.isNotEmpty() && name.isNotEmpty()) put(vid, name)
            }
          }
        }
        val devArr = root.optJSONArray("devices")
        val devices = buildList {
          if (devArr != null) {
            for (i in 0 until devArr.length()) {
              val o = devArr.optJSONObject(i) ?: continue
              val vid = o.optString("vid").trim().lowercase()
              val did = o.optString("did").trim().lowercase()
              if (vid.isEmpty() || did.isEmpty()) continue
              add(
                HardwareIdRecord(
                  bus = o.optString("bus", "USB").trim(),
                  vid = vid,
                  did = did,
                  vendor = o.optString("vendor").trim(),
                  device = o.optString("device").trim(),
                ),
              )
            }
          }
        }
        vendors to devices
      }.getOrDefault(emptyMap<String, String>() to emptyList())
    }

    fun parseRefurbMarket(raw: String): List<RefurbMarketRecord> {
      if (raw.isBlank()) return emptyList()
      return runCatching {
        val root = JSONObject(raw)
        val arr = root.optJSONArray("records") ?: return@runCatching emptyList()
        buildList(arr.length()) {
          for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val med = o.optDouble("median_eur", 0.0)
            if (med <= 0.0) continue
            add(
              RefurbMarketRecord(
                brand = o.optString("brand").trim(),
                model = o.optString("model").trim(),
                category = o.optString("category").trim(),
                year = if (o.isNull("year")) null else o.optInt("year"),
                minEur = o.optDouble("min_eur", med),
                medianEur = med,
                maxEur = o.optDouble("max_eur", med),
                newEur = if (o.isNull("new_eur")) null else o.optDouble("new_eur"),
                sampleTiers = o.optInt("sample_tiers", 1),
              ),
            )
          }
        }
      }.getOrDefault(emptyList())
    }

    fun parseProvenance(raw: String): List<DownloadedDatasetProvenance> {
      if (raw.isBlank()) return emptyList()
      return runCatching {
        val root = JSONObject(raw)
        val arr = root.optJSONArray("datasets") ?: return@runCatching emptyList()
        buildList(arr.length()) {
          for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            add(
              DownloadedDatasetProvenance(
                id = o.optString("id"),
                url = o.optString("url"),
                license = o.optString("license"),
                bytes = o.optLong("bytes", 0L),
                sha256 = o.optString("sha256"),
              ),
            )
          }
        }
      }.getOrDefault(emptyList())
    }
  }
}
