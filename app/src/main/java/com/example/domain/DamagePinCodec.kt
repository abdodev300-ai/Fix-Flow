package com.example.domain

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class DeviceFace(val enLabel: String, val arLabel: String) {
  FRONT("Front / Screen", "الأمام / الشاشة"),
  BACK("Back Glass", "الظهر"),
  FRAME("Frame & Ports", "الإطار والمنافذ"),
  BOARD("Logic Board", "البوردة");

  fun label(isArabic: Boolean): String = if (isArabic) arLabel else enLabel
}

enum class PinSeverity(val enLabel: String, val arLabel: String) {
  HAIRLINE("Hairline", "خدش بسيط"),
  CRACK("Crack", "كسر"),
  DENT("Dent", "انبعاج"),
  LIQUID("Liquid", "سوائل"),
  MISSING_SCREW("Missing Screw", "مسمار ناقص"),
  BURN("Burn / Short", "حرق / قصر");

  fun label(isArabic: Boolean): String = if (isArabic) arLabel else enLabel
}

data class DamagePin(
  val id: String = UUID.randomUUID().toString().take(8),
  val face: DeviceFace,
  val xFraction: Float,
  val yFraction: Float,
  val severity: PinSeverity,
  val note: String = "",
  val createdAtMillis: Long = System.currentTimeMillis(),
)

object DamagePinCodec {

  private const val PINS_KEY = "_pins"

  fun decodeFromIntakeChecklistJson(json: String): List<DamagePin> {
    if (json.isBlank()) return emptyList()
    return runCatching {
      val root = JSONObject(json)
      val arr = root.optJSONArray(PINS_KEY) ?: return emptyList()
      buildList {
        for (i in 0 until arr.length()) {
          val o = arr.optJSONObject(i) ?: continue
          val face = DeviceFace.entries.firstOrNull { it.name == o.optString("face") } ?: DeviceFace.FRONT
          val severity = PinSeverity.entries.firstOrNull { it.name == o.optString("severity") } ?: PinSeverity.HAIRLINE
          val x = o.optDouble("x", 0.5).toFloat().coerceIn(0.02f, 0.98f)
          val y = o.optDouble("y", 0.5).toFloat().coerceIn(0.02f, 0.98f)
          add(
            DamagePin(
              id = o.optString("id").ifBlank { UUID.randomUUID().toString().take(8) },
              face = face,
              xFraction = x,
              yFraction = y,
              severity = severity,
              note = o.optString("note"),
              createdAtMillis = o.optLong("ts", 0L),
            ),
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  fun mergeIntoIntakeChecklistJson(existingJson: String, pins: List<DamagePin>): String {
    val root = runCatching {
      if (existingJson.isBlank()) JSONObject() else JSONObject(existingJson)
    }.getOrElse { JSONObject() }

    val arr = JSONArray()
    for (pin in pins.take(40)) {
      arr.put(
        JSONObject()
          .put("id", pin.id)
          .put("face", pin.face.name)
          .put("x", pin.xFraction.coerceIn(0.02f, 0.98f).toDouble())
          .put("y", pin.yFraction.coerceIn(0.02f, 0.98f).toDouble())
          .put("severity", pin.severity.name)
          .put("note", pin.note.trim().take(120))
          .put("ts", pin.createdAtMillis),
      )
    }
    root.put(PINS_KEY, arr)
    return root.toString()
  }
}
