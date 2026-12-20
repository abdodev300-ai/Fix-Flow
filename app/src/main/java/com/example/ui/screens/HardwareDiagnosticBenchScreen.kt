package com.example.ui.screens

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.diagnostics.DeviceTelemetryCollector
import com.example.diagnostics.NfcHardwareState
import com.example.ui.theme.Teal400
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular
import java.util.Locale

private const val GRID_COLS = 8
private const val GRID_ROWS = 10

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HardwareDiagnosticBenchScreen(
  isArabic: Boolean,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val sem = fixFlowSemanticColors()
  var snapshot by remember { mutableStateOf(DeviceTelemetryCollector.capture(context)) }
  val liveAxes = remember { mutableStateMapOf<Int, String>() }
  var touchedCells by remember { mutableStateOf(setOf<Int>()) }

  DisposableEffect(context) {
    val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    val listener = object : SensorEventListener {
      override fun onSensorChanged(event: SensorEvent) {
        val values = event.values
        val formatted = when {
          values.size >= 3 -> String.format(Locale.US, "%.2f, %.2f, %.2f", values[0], values[1], values[2])
          values.isNotEmpty() -> String.format(Locale.US, "%.2f", values[0])
          else -> "-"
        }
        liveAxes[event.sensor.type] = formatted
      }

      override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }
    val registered = mutableListOf<Sensor>()
    if (sm != null) {
      snapshot.sensors.filter { it.present }.forEach { probe ->
        sm.getDefaultSensor(probe.type)?.let { sensor ->
          if (sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)) {
            registered.add(sensor)
          }
        }
      }
    }
    onDispose {
      sm?.unregisterListener(listener)
      registered.clear()
    }
  }

  val totalCells = GRID_COLS * GRID_ROWS
  val coveragePct = (touchedCells.size * 100) / totalCells

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = if (isArabic) "معمل تشخيص الهاردوير" else "Hardware Diagnostic Bench",
            fontWeight = FontWeight.Bold,
          )
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("diag_bench_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isArabic) "رجوع" else "Back")
          }
        },
        actions = {
          IconButton(
            onClick = { snapshot = DeviceTelemetryCollector.capture(context) },
            modifier = Modifier.testTag("diag_bench_refresh_button"),
          ) {
            Icon(Icons.Default.Refresh, contentDescription = if (isArabic) "تحديث" else "Refresh")
          }
        },
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .testTag("hardware_diagnostic_bench_screen"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.medium,
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = snapshot.deviceModel.ifBlank { "Android Device" },
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Android ${snapshot.androidRelease} (API ${snapshot.apiLevel})",
              style = MaterialTheme.typography.bodySmall.tabular(),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      item {
        val bat = snapshot.battery
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.testTag("diag_battery_card"),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
              Text(
                text = if (isArabic) "البطارية ومنفذ الشحن (بيانات حية)" else "Battery & USB Power Telemetry",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              TelemetryChip(
                label = if (isArabic) "النسبة" else "Level",
                value = "${bat.levelPercent}%",
                modifier = Modifier.weight(1f),
              )
              TelemetryChip(
                label = if (isArabic) "الجهد" else "Voltage",
                value = "${bat.voltageMillivolts} mV",
                modifier = Modifier.weight(1f),
              )
              TelemetryChip(
                label = if (isArabic) "التيار" else "Current",
                value = "${bat.currentMilliamps} mA",
                modifier = Modifier.weight(1f),
              )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              TelemetryChip(
                label = if (isArabic) "القدرة" else "Power",
                value = String.format(Locale.US, "%.2f W", bat.powerWatts),
                modifier = Modifier.weight(1f),
              )
              TelemetryChip(
                label = if (isArabic) "الحرارة" else "Temp",
                value = String.format(Locale.US, "%.1f °C", bat.temperatureCelsius),
                modifier = Modifier.weight(1f),
              )
              TelemetryChip(
                label = if (isArabic) "المصدر" else "Source",
                value = bat.chargeSource,
                modifier = Modifier.weight(1f),
              )
            }
            Text(
              text = "${if (isArabic) "الحالة" else "Health"}: ${bat.health.label(isArabic)} • ${bat.technology}" +
                (bat.cycleCount?.let { " • ${if (isArabic) "الدورات" else "Cycles"}: $it" } ?: ""),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (bat.isSlowChargeFallback) {
              Surface(
                color = sem.warning.container,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(Icons.Default.Warning, contentDescription = null, tint = sem.warning.content, modifier = Modifier.size(18.dp))
                  Text(
                    text = if (isArabic) {
                      "تحذير: قدرة شحن منخفضة (<2.5W) — افحص كابل الشحن أو آيسي الشحن."
                    } else {
                      "Slow-charge fallback detected (<2.5W). Inspect cable, CC pins, or charging IC."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.warning.content,
                  )
                }
              }
            }
          }
        }
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.testTag("diag_nfc_card"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(Icons.Default.Nfc, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (isArabic) "فحص هوائي NFC" else "NFC Antenna Hardware Check",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = snapshot.nfcState.label(isArabic),
                style = MaterialTheme.typography.bodySmall,
                color = when (snapshot.nfcState) {
                  NfcHardwareState.ENABLED -> sem.success.content
                  NfcHardwareState.DISABLED -> sem.warning.content
                  NfcHardwareState.ABSENT -> MaterialTheme.colorScheme.onSurfaceVariant
                },
              )
            }
            if (snapshot.nfcState == NfcHardwareState.ENABLED) {
              Icon(Icons.Default.CheckCircle, contentDescription = null, tint = sem.success.content)
            }
          }
        }
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.testTag("diag_sensors_card"),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.Sensors, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
              Text(
                text = if (isArabic) "الحساسات الفعلية" else "Live Sensor Probes",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            snapshot.sensors.forEach { probe ->
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = probe.name,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                  modifier = Modifier.weight(1f),
                )
                Text(
                  text = if (!probe.present) {
                    if (isArabic) "غير متاح" else "Absent"
                  } else {
                    liveAxes[probe.type] ?: if (isArabic) "جاهز" else "OK"
                  },
                  style = MaterialTheme.typography.labelSmall.tabular(),
                  color = if (probe.present) sem.success.content else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.testTag("diag_digitizer_card"),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.TouchApp, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text(
                  text = if (isArabic) "اختبار مناطق لمس الشاشة" else "Digitizer Dead-Zone Grid",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
              }
              Text(
                text = "$coveragePct%",
                style = MaterialTheme.typography.titleSmall.tabular(),
                fontWeight = FontWeight.Bold,
                color = if (coveragePct == 100) sem.success.content else MaterialTheme.colorScheme.primary,
              )
            }
            LinearProgressIndicator(
              progress = { coveragePct / 100f },
              modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            )
            val outlineColor = MaterialTheme.colorScheme.outlineVariant
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)),
            ) {
              Canvas(
                modifier = Modifier
                  .fillMaxSize()
                  .testTag("digitizer_grid_canvas")
                  .pointerInput(Unit) {
                    fun mark(offset: Offset) {
                      if (size.width <= 0 || size.height <= 0) return
                      val col = ((offset.x / size.width) * GRID_COLS).toInt().coerceIn(0, GRID_COLS - 1)
                      val row = ((offset.y / size.height) * GRID_ROWS).toInt().coerceIn(0, GRID_ROWS - 1)
                      val key = row * GRID_COLS + col
                      if (key !in touchedCells) touchedCells = touchedCells + key
                    }
                    detectTapGestures { mark(it) }
                  }
                  .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                      if (size.width <= 0 || size.height <= 0) return@detectDragGestures
                      val col = ((change.position.x / size.width) * GRID_COLS).toInt().coerceIn(0, GRID_COLS - 1)
                      val row = ((change.position.y / size.height) * GRID_ROWS).toInt().coerceIn(0, GRID_ROWS - 1)
                      val key = row * GRID_COLS + col
                      if (key !in touchedCells) touchedCells = touchedCells + key
                    }
                  },
              ) {
                val cellW = size.width / GRID_COLS
                val cellH = size.height / GRID_ROWS
                for (r in 0 until GRID_ROWS) {
                  for (c in 0 until GRID_COLS) {
                    val idx = r * GRID_COLS + c
                    val tl = Offset(c * cellW, r * cellH)
                    val sz = Size(cellW, cellH)
                    if (idx in touchedCells) {
                      drawRect(Teal400.copy(alpha = 0.6f), topLeft = tl, size = sz)
                    }
                    drawRect(outlineColor, topLeft = tl, size = sz, style = Stroke(width = 1f))
                  }
                }
              }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { touchedCells = emptySet() },
                modifier = Modifier.weight(1f).testTag("digitizer_reset_button"),
              ) {
                Text(if (isArabic) "إعادة ضبط الشبكة" else "Reset Grid")
              }
              Button(
                onClick = { snapshot = DeviceTelemetryCollector.capture(context) },
                modifier = Modifier.weight(1f),
              ) {
                Spacer(Modifier.width(4.dp))
                Text(if (isArabic) "إعادة الفحص" else "Re-Sample")
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TelemetryChip(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
    shape = RoundedCornerShape(10.dp),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(value, style = MaterialTheme.typography.labelLarge.tabular(), fontWeight = FontWeight.Bold, maxLines = 1)
    }
  }
}
