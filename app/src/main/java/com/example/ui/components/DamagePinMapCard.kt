package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.DamagePin
import com.example.domain.DeviceFace
import com.example.domain.PinSeverity
import com.example.ui.theme.Amber400
import com.example.ui.theme.Cyan400
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Rose400
import com.example.ui.theme.Slate400
import com.example.ui.theme.Teal400
import com.example.ui.theme.tabular

@Composable
fun DamagePinMapCard(
  pins: List<DamagePin>,
  isArabic: Boolean,
  onPinsChanged: (List<DamagePin>) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedFace by remember { mutableStateOf(DeviceFace.FRONT) }
  var selectedSeverity by remember { mutableStateOf(PinSeverity.CRACK) }
  val facePins = remember(pins, selectedFace) { pins.filter { it.face == selectedFace } }

  val outlineColor = MaterialTheme.colorScheme.outline
  val surfaceTint = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
  val accentColor = MaterialTheme.colorScheme.primary

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.medium,
    modifier = modifier.fillMaxWidth().testTag("damage_pin_map_card"),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
          modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            Icons.Default.AddLocationAlt,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(18.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (isArabic) "خريطة تلف الجهاز (Pin-Map)" else "Device Damage Pin-Map",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = if (isArabic) {
              "اضغط على الرسم لتحديد مكان الخدش أو الكسر (${pins.size} علامة)"
            } else {
              "Tap silhouette to mark exact physical damage (${pins.size} pins)"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        DeviceFace.entries.forEach { face ->
          val count = pins.count { it.face == face }
          FilterChip(
            selected = selectedFace == face,
            onClick = { selectedFace = face },
            label = { Text(if (count > 0) "${face.label(isArabic)} ($count)" else face.label(isArabic)) },
            modifier = Modifier.testTag("pin_face_${face.name.lowercase()}"),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        PinSeverity.entries.forEach { sev ->
          val color = severityColor(sev)
          FilterChip(
            selected = selectedSeverity == sev,
            onClick = { selectedSeverity = sev },
            leadingIcon = {
              Box(
                modifier = Modifier
                  .size(10.dp)
                  .clip(CircleShape)
                  .background(color),
              )
            },
            label = { Text(sev.label(isArabic), style = MaterialTheme.typography.labelSmall) },
            modifier = Modifier.testTag("pin_sev_${sev.name.lowercase()}"),
          )
        }
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(230.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(surfaceTint)
          .padding(12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(
          modifier = Modifier
            .aspectRatio(if (selectedFace == DeviceFace.FRAME) 1.7f else 0.56f)
            .fillMaxSize()
            .testTag("damage_pin_canvas")
            .pointerInput(selectedFace, selectedSeverity, pins) {
              detectTapGestures { offset ->
                if (size.width <= 0 || size.height <= 0) return@detectTapGestures
                val nx = (offset.x / size.width).coerceIn(0.04f, 0.96f)
                val ny = (offset.y / size.height).coerceIn(0.04f, 0.96f)
                val next = pins + DamagePin(
                  face = selectedFace,
                  xFraction = nx,
                  yFraction = ny,
                  severity = selectedSeverity,
                )
                onPinsChanged(next)
              }
            },
        ) {
          val w = size.width
          val h = size.height
          when (selectedFace) {
            DeviceFace.FRONT -> {
              drawRoundRect(outlineColor, cornerRadius = CornerRadius(w * 0.14f), style = Stroke(width = 3f))
              drawRoundRect(
                outlineColor.copy(alpha = 0.4f),
                topLeft = Offset(w * 0.08f, h * 0.06f),
                size = Size(w * 0.84f, h * 0.88f),
                cornerRadius = CornerRadius(w * 0.08f),
                style = Stroke(width = 1.5f),
              )
              drawCircle(outlineColor.copy(alpha = 0.55f), radius = w * 0.04f, center = Offset(w * 0.5f, h * 0.11f))
            }
            DeviceFace.BACK -> {
              drawRoundRect(outlineColor, cornerRadius = CornerRadius(w * 0.14f), style = Stroke(width = 3f))
              drawRoundRect(
                outlineColor.copy(alpha = 0.5f),
                topLeft = Offset(w * 0.12f, h * 0.08f),
                size = Size(w * 0.34f, h * 0.22f),
                cornerRadius = CornerRadius(w * 0.06f),
                style = Stroke(width = 2f),
              )
              drawCircle(outlineColor.copy(alpha = 0.5f), radius = w * 0.06f, center = Offset(w * 0.22f, h * 0.14f))
              drawCircle(outlineColor.copy(alpha = 0.5f), radius = w * 0.06f, center = Offset(w * 0.35f, h * 0.22f))
              drawCircle(accentColor.copy(alpha = 0.25f), radius = w * 0.11f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = 1.5f))
            }
            DeviceFace.FRAME -> {
              drawRoundRect(outlineColor, topLeft = Offset(0f, h * 0.22f), size = Size(w, h * 0.56f), cornerRadius = CornerRadius(h * 0.14f), style = Stroke(width = 3f))
              drawRoundRect(outlineColor.copy(alpha = 0.5f), topLeft = Offset(w * 0.44f, h * 0.45f), size = Size(w * 0.12f, h * 0.1f), cornerRadius = CornerRadius(6f), style = Stroke(width = 2f))
              drawCircle(outlineColor.copy(alpha = 0.45f), radius = h * 0.03f, center = Offset(w * 0.26f, h * 0.5f))
              drawCircle(outlineColor.copy(alpha = 0.45f), radius = h * 0.03f, center = Offset(w * 0.32f, h * 0.5f))
              drawCircle(outlineColor.copy(alpha = 0.45f), radius = h * 0.03f, center = Offset(w * 0.68f, h * 0.5f))
              drawCircle(outlineColor.copy(alpha = 0.45f), radius = h * 0.03f, center = Offset(w * 0.74f, h * 0.5f))
            }
            DeviceFace.BOARD -> {
              drawRoundRect(outlineColor, cornerRadius = CornerRadius(w * 0.06f), style = Stroke(width = 3f))
              drawRect(outlineColor.copy(alpha = 0.35f), topLeft = Offset(w * 0.12f, h * 0.08f), size = Size(w * 0.36f, h * 0.24f), style = Stroke(width = 2f))
              drawRect(outlineColor.copy(alpha = 0.35f), topLeft = Offset(w * 0.54f, h * 0.14f), size = Size(w * 0.32f, h * 0.28f), style = Stroke(width = 2f))
              drawRect(outlineColor.copy(alpha = 0.35f), topLeft = Offset(w * 0.16f, h * 0.44f), size = Size(w * 0.66f, h * 0.22f), style = Stroke(width = 2f))
              drawRect(outlineColor.copy(alpha = 0.35f), topLeft = Offset(w * 0.2f, h * 0.74f), size = Size(w * 0.28f, h * 0.14f), style = Stroke(width = 2f))
            }
          }

          facePins.forEach { pin ->
            val cx = pin.xFraction * w
            val cy = pin.yFraction * h
            val color = severityColor(pin.severity)
            drawCircle(color.copy(alpha = 0.28f), radius = 18f, center = Offset(cx, cy))
            drawCircle(color, radius = 9f, center = Offset(cx, cy))
            drawCircle(Color.White, radius = 3.5f, center = Offset(cx, cy))
          }
        }
      }

      if (facePins.isNotEmpty()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        facePins.forEachIndexed { idx, pin ->
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier = Modifier
                  .size(12.dp)
                  .clip(CircleShape)
                  .background(severityColor(pin.severity)),
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = "#${idx + 1} ${pin.severity.label(isArabic)}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = "${(pin.xFraction * 100).toInt()}%, ${(pin.yFraction * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              IconButton(
                onClick = { onPinsChanged(pins.filterNot { it.id == pin.id }) },
                modifier = Modifier.testTag("delete_pin_${pin.id}"),
              ) {
                Icon(
                  Icons.Default.Delete,
                  contentDescription = if (isArabic) "حذف العلامة" else "Remove pin",
                  modifier = Modifier.size(18.dp),
                  tint = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
        }
      }
    }
  }
}

private fun severityColor(severity: PinSeverity): Color = when (severity) {
  PinSeverity.HAIRLINE -> Slate400
  PinSeverity.CRACK -> Rose400
  PinSeverity.DENT -> Amber400
  PinSeverity.LIQUID -> Cyan400
  PinSeverity.MISSING_SCREW -> Teal400
  PinSeverity.BURN -> Emerald400
}
