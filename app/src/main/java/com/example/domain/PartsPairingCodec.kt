package com.example.domain

import org.json.JSONObject

enum class PartOriginTier(val enLabel: String, val arLabel: String) {
  OEM_ORIGINAL("OEM Original", "أصلي من المصنع"),
  OEM_PULL("OEM Pull", "أصلي مستعمل"),
  AFTERMARKET_PREMIUM("Aftermarket Grade A", "بديل درجة أولى"),
  UNKNOWN("Unverified", "غير محدد");

  fun label(isArabic: Boolean): String = if (isArabic) arLabel else enLabel
}

data class PartsPairingRecord(
  val componentType: String = "",
  val originalPartSerial: String = "",
  val replacementPartSerial: String = "",
  val originTier: PartOriginTier = PartOriginTier.OEM_ORIGINAL,
  val pairingWarningExpected: Boolean = false,
  val calibrationCompleted: Boolean = false,
  val batteryHealthBeforePercent: Int? = null,
  val batteryHealthAfterPercent: Int? = null,
  val batteryCycleCount: Int? = null,
  val gtin14: String = "",
)

object PartsPairingCodec {

  private const val PAIRING_KEY = "_pairing"
  private const val DEFAULT_GTIN_PREFIX = "0950600013435"

  fun decodeFromIntakeChecklistJson(json: String): PartsPairingRecord {
    if (json.isBlank()) return PartsPairingRecord()
    return runCatching {
      val root = JSONObject(json)
      val o = root.optJSONObject(PAIRING_KEY) ?: return PartsPairingRecord()
      PartsPairingRecord(
        componentType = o.optString("componentType"),
        originalPartSerial = o.optString("oldSerial"),
        replacementPartSerial = o.optString("newSerial"),
        originTier = PartOriginTier.entries.firstOrNull { it.name == o.optString("originTier") } ?: PartOriginTier.OEM_ORIGINAL,
        pairingWarningExpected = o.optBoolean("pairingWarning", false),
        calibrationCompleted = o.optBoolean("calibrated", false),
        batteryHealthBeforePercent = if (o.has("sohBefore") && !o.isNull("sohBefore")) o.optInt("sohBefore").coerceIn(0, 100) else null,
        batteryHealthAfterPercent = if (o.has("sohAfter") && !o.isNull("sohAfter")) o.optInt("sohAfter").coerceIn(0, 100) else null,
        batteryCycleCount = if (o.has("cycles") && !o.isNull("cycles")) o.optInt("cycles").coerceAtLeast(0) else null,
        gtin14 = o.optString("gtin14"),
      )
    }.getOrDefault(PartsPairingRecord())
  }

  fun mergeIntoIntakeChecklistJson(existingJson: String, record: PartsPairingRecord): String {
    val root = runCatching {
      if (existingJson.isBlank()) JSONObject() else JSONObject(existingJson)
    }.getOrElse { JSONObject() }

    val obj = JSONObject()
      .put("componentType", record.componentType.trim().take(60))
      .put("oldSerial", record.originalPartSerial.trim().take(64))
      .put("newSerial", record.replacementPartSerial.trim().take(64))
      .put("originTier", record.originTier.name)
      .put("pairingWarning", record.pairingWarningExpected)
      .put("calibrated", record.calibrationCompleted)
      .put("gtin14", normalizeGtin14(record.gtin14))
    record.batteryHealthBeforePercent?.let { obj.put("sohBefore", it.coerceIn(0, 100)) }
    record.batteryHealthAfterPercent?.let { obj.put("sohAfter", it.coerceIn(0, 100)) }
    record.batteryCycleCount?.let { obj.put("cycles", it.coerceAtLeast(0)) }

    root.put(PAIRING_KEY, obj)
    return root.toString()
  }

  /**
   * Computes the GS1 Mod-10 check digit over the leading 13 digits of a GTIN-14
   * (or arbitrary numeric string of length 7, 11, 12, 13, 17).
   */
  fun computeGs1CheckDigit(digitsWithoutCheck: String): Int {
    val clean = digitsWithoutCheck.filter { it.isDigit() }
    require(clean.isNotEmpty()) { "GTIN digits cannot be empty" }
    var sum = 0
    for (i in clean.indices) {
      val digit = clean[clean.length - 1 - i].digitToInt()
      sum += if (i % 2 == 0) digit * 3 else digit
    }
    return (10 - (sum % 10)) % 10
  }

  fun normalizeGtin14(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    if (digits.length == 14) return digits
    val base13 = (if (digits.isNotEmpty()) digits.padStart(13, '0').takeLast(13) else DEFAULT_GTIN_PREFIX)
    return base13 + computeGs1CheckDigit(base13)
  }

  fun buildGs1DigitalLink(
    domain: String = "passport.fixflow.app",
    gtin14: String,
    serialNumber: String,
  ): String {
    val validGtin = normalizeGtin14(gtin14)
    val cleanSerial = serialNumber.trim().replace(Regex("[^A-Za-z0-9._-]"), "").ifBlank { "UNSPECIFIED" }.take(20)
    return "https://$domain/01/$validGtin/21/$cleanSerial"
  }
}
