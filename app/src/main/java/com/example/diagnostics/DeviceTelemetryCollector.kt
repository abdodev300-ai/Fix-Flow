package com.example.diagnostics

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorManager
import android.nfc.NfcAdapter
import android.os.BatteryManager
import android.os.Build
import kotlin.math.abs

enum class NfcHardwareState(val enLabel: String, val arLabel: String) {
  ENABLED("Available & Enabled", "متاح ومفعّل"),
  DISABLED("Available (Turned Off)", "متاح (مغلق حاليًا)"),
  ABSENT("Not Present", "غير موجود بالجهاز");

  fun label(isArabic: Boolean): String = if (isArabic) arLabel else enLabel
}

enum class BatteryHealthStatus(val enLabel: String, val arLabel: String) {
  GOOD("Good", "سليمة"),
  OVERHEAT("Overheat", "حرارة مرتفعة"),
  DEAD("Degraded / Dead", "تالفة"),
  OVER_VOLTAGE("Over Voltage", "جهد زائد"),
  COLD("Cold", "باردة"),
  UNKNOWN("Unknown", "غير معروفة");

  fun label(isArabic: Boolean): String = if (isArabic) arLabel else enLabel
}

data class BatterySnapshot(
  val levelPercent: Int,
  val voltageMillivolts: Int,
  val currentMicroAmps: Int,
  val temperatureCelsius: Float,
  val isPluggedIn: Boolean,
  val chargeSource: String,
  val health: BatteryHealthStatus,
  val cycleCount: Int?,
  val technology: String,
) {
  val currentMilliamps: Int get() = currentMicroAmps / 1000
  val powerWatts: Float get() = abs((voltageMillivolts / 1000f) * (currentMicroAmps / 1_000_000f))
  val isSlowChargeFallback: Boolean get() = isPluggedIn && powerWatts in 0.01f..2.5f
}

data class SensorProbe(
  val type: Int,
  val name: String,
  val present: Boolean,
  val vendor: String = "",
  val maxRange: Float = 0f,
)

data class HardwareDiagnosticSnapshot(
  val battery: BatterySnapshot,
  val nfcState: NfcHardwareState,
  val sensors: List<SensorProbe>,
  val deviceModel: String,
  val androidRelease: String,
  val apiLevel: Int,
  val capturedAtMillis: Long = System.currentTimeMillis(),
)

object DeviceTelemetryCollector {

  fun capture(context: Context): HardwareDiagnosticSnapshot {
    val batteryIntent = runCatching {
      context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager

    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val pct = if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else 0
    val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
    val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
    val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
    val healthInt = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
      ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
    val tech = batteryIntent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY).orEmpty().ifBlank { "Li-ion" }
    val currentUa = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
    val cycleCount = if (Build.VERSION.SDK_INT >= 34) {
      batteryIntent?.getIntExtra("android.os.extra.CYCLE_COUNT", -1)?.takeIf { it >= 0 }
    } else {
      null
    }

    val chargeSource = when {
      (plugged and BatteryManager.BATTERY_PLUGGED_AC) != 0 -> "AC"
      (plugged and BatteryManager.BATTERY_PLUGGED_USB) != 0 -> "USB"
      (plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0 -> "Wireless"
      else -> "Battery"
    }

    val health = when (healthInt) {
      BatteryManager.BATTERY_HEALTH_GOOD -> BatteryHealthStatus.GOOD
      BatteryManager.BATTERY_HEALTH_OVERHEAT -> BatteryHealthStatus.OVERHEAT
      BatteryManager.BATTERY_HEALTH_DEAD -> BatteryHealthStatus.DEAD
      BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> BatteryHealthStatus.OVER_VOLTAGE
      BatteryManager.BATTERY_HEALTH_COLD -> BatteryHealthStatus.COLD
      else -> BatteryHealthStatus.UNKNOWN
    }

    val nfcAdapter = runCatching { NfcAdapter.getDefaultAdapter(context) }.getOrNull()
    val nfcState = when {
      nfcAdapter == null -> NfcHardwareState.ABSENT
      nfcAdapter.isEnabled -> NfcHardwareState.ENABLED
      else -> NfcHardwareState.DISABLED
    }

    val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    val targetSensors = listOf(
      Sensor.TYPE_ACCELEROMETER to "Accelerometer",
      Sensor.TYPE_GYROSCOPE to "Gyroscope",
      Sensor.TYPE_MAGNETIC_FIELD to "Magnetometer",
      Sensor.TYPE_PROXIMITY to "Proximity",
      Sensor.TYPE_LIGHT to "Ambient Light",
      Sensor.TYPE_PRESSURE to "Barometer",
    )
    val probes = targetSensors.map { (type, label) ->
      val s = sm?.getDefaultSensor(type)
      SensorProbe(
        type = type,
        name = label,
        present = s != null,
        vendor = s?.vendor.orEmpty(),
        maxRange = s?.maximumRange ?: 0f,
      )
    }

    return HardwareDiagnosticSnapshot(
      battery = BatterySnapshot(
        levelPercent = pct,
        voltageMillivolts = voltageMv,
        currentMicroAmps = currentUa,
        temperatureCelsius = tempTenths / 10f,
        isPluggedIn = plugged != 0,
        chargeSource = chargeSource,
        health = health,
        cycleCount = cycleCount,
        technology = tech,
      ),
      nfcState = nfcState,
      sensors = probes,
      deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
      androidRelease = Build.VERSION.RELEASE.orEmpty(),
      apiLevel = Build.VERSION.SDK_INT,
    )
  }
}
