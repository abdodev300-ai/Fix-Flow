package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.assistant.AtlasRepairEstimate
import com.example.assistant.AtlasSearchHit
import com.example.assistant.AtlasSearchHitType
import com.example.assistant.AtlasWebSource
import com.example.ui.theme.Navy950
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Teal400
import com.example.ui.theme.fixFlowSemanticColors

@Composable
internal fun AtlasPhotoScanBannerCard(
  isArabic: Boolean,
  onPickPhoto: () -> Unit,
) {
  Surface(
    onClick = onPickPhoto,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, Teal400.copy(alpha = 0.45f)),
    color = Navy950,
    modifier = Modifier
      .fillMaxWidth()
      .height(104.dp)
      .testTag("atlas_photo_scan_card"),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      Image(
        painter = painterResource(id = R.drawable.img_atlas_photo_scan_1797636689376),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.horizontalGradient(
              listOf(Navy950.copy(alpha = 0.90f), Navy950.copy(alpha = 0.45f)),
            ),
          ),
      )
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Teal400.copy(alpha = 0.22f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            Icons.Default.CameraAlt,
            contentDescription = null,
            tint = Teal400,
            modifier = Modifier.size(22.dp),
          )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(
            text = if (isArabic) "اكتشاف الأعطال بالصورة" else "Visual Fault Detection",
            style = MaterialTheme.typography.titleSmall,
            color = PureWhite,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = if (isArabic) {
              "أرفق صورة البوردة أو الشاشة لتحليل العطل ونسبة الإصلاح"
            } else {
              "Upload a board or screen photo for instant triage & repairability %"
            },
            style = MaterialTheme.typography.labelSmall,
            color = PureWhite.copy(alpha = 0.85f),
            maxLines = 2,
          )
        }
      }
    }
  }
}

@Composable
internal fun AtlasRepairabilityGaugeCard(
  estimate: AtlasRepairEstimate,
  isArabic: Boolean,
) {
  val sem = fixFlowSemanticColors()
  val pct = estimate.repairabilityPct.coerceIn(0, 100)
  val animatedSweep by animateFloatAsState(
    targetValue = (pct / 100f) * 360f,
    animationSpec = tween(durationMillis = 600),
    label = "atlas_repair_gauge_sweep",
  )
  val gaugeColor = when {
    pct >= 75 -> sem.success.content
    pct >= 45 -> sem.warning.content
    else -> MaterialTheme.colorScheme.error
  }
  val difficultyLabel = when (estimate.difficulty.uppercase()) {
    "LOW" -> if (isArabic) "سهلة" else "Low"
    "HIGH" -> if (isArabic) "متقدمة" else "High"
    else -> if (isArabic) "متوسطة" else "Medium"
  }

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, gaugeColor.copy(alpha = 0.45f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("atlas_repairability_gauge"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(modifier = Modifier.size(54.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val strokeW = 6.dp.toPx()
          val arcSize = Size(size.width - strokeW, size.height - strokeW)
          val topLeft = Offset(strokeW / 2f, strokeW / 2f)
          drawArc(
            color = gaugeColor.copy(alpha = 0.18f),
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Round),
          )
          drawArc(
            color = gaugeColor,
            startAngle = -90f,
            sweepAngle = animatedSweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Round),
          )
        }
        Text(
          text = "$pct%",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = gaugeColor,
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = if (isArabic) "نسبة القابلية للإصلاح" else "Repairability Probability",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "${if (isArabic) "الصعوبة" else "Difficulty"}: $difficultyLabel • ${estimate.sourceLabel}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
internal fun AtlasWebSourceChip(
  source: AtlasWebSource,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
    border = BorderStroke(1.dp, Teal400.copy(alpha = 0.5f)),
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .height(34.dp)
      .testTag("atlas_web_source_chip"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        Icons.AutoMirrored.Filled.OpenInNew,
        contentDescription = null,
        tint = Teal400,
        modifier = Modifier.size(13.dp),
      )
      Text(
        text = source.domain.ifBlank { source.title }.take(28),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
internal fun AtlasSearchHitCard(
  hit: AtlasSearchHit,
  onClick: () -> Unit,
) {
  val icon = when (hit.type) {
    AtlasSearchHitType.ORDER -> Icons.Default.Build
    AtlasSearchHitType.CUSTOMER -> Icons.Default.People
    AtlasSearchHitType.INVENTORY -> Icons.Default.Inventory2
    AtlasSearchHitType.INVOICE -> Icons.AutoMirrored.Filled.ReceiptLong
    AtlasSearchHitType.EXPENSE -> Icons.Default.Search
    AtlasSearchHitType.FAULT_CODE -> Icons.Default.Memory
    AtlasSearchHitType.REPAIRABILITY -> Icons.Default.Speed
    AtlasSearchHitType.FAULT_PLAYBOOK -> Icons.Default.Engineering
    AtlasSearchHitType.PART_PRICE -> Icons.Default.AttachMoney
    AtlasSearchHitType.HARDWARE_ID -> Icons.Default.Memory
    AtlasSearchHitType.MARKET_VALUATION -> Icons.Default.AttachMoney
    AtlasSearchHitType.ENTERPRISE_SLA -> Icons.Default.Speed
  }
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .testTag("atlas_search_hit_card"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        icon,
        contentDescription = hit.type.name,
        tint = Teal400,
        modifier = Modifier.size(18.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = hit.title,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = hit.subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
      ) {
        Text(
          text = hit.badge,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
          maxLines = 1,
        )
      }
    }
  }
}
