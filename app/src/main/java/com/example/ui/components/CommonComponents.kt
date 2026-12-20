package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.CurrencyFormatter
import com.example.domain.MonthlyBucket
import com.example.domain.PaymentStatus
import com.example.domain.RepairStatus
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.SemanticToken
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

object DateFormats {
  private val shortDate = SimpleDateFormat("dd MMM yyyy", Locale.US)
  private val dateTime = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.US)
  private val monthYear = SimpleDateFormat("MMM yyyy", Locale.US)

  fun formatShort(millis: Long): String = shortDate.format(Date(millis))
  fun formatDateTime(millis: Long): String = dateTime.format(Date(millis))
  fun formatMonth(millis: Long): String = monthYear.format(Date(millis))
}

@Composable
fun repairStatusToken(status: RepairStatus): SemanticToken {
  val sem = fixFlowSemanticColors()
  return when (status) {
    RepairStatus.RECEIVED -> sem.info
    RepairStatus.DIAGNOSING -> sem.indigo
    RepairStatus.WAITING_FOR_PARTS -> sem.warning
    RepairStatus.IN_PROGRESS -> sem.cyan
    RepairStatus.READY_FOR_PICKUP -> sem.teal
    RepairStatus.DELIVERED -> sem.success
    RepairStatus.CANCELLED -> sem.danger
  }
}

@Composable
fun StatusBadge(status: RepairStatus, modifier: Modifier = Modifier) {
  val strings = LocalAppStrings.current
  val token = repairStatusToken(status)
  Surface(
    modifier = modifier,
    color = token.container,
    shape = RoundedCornerShape(999.dp),
    border = BorderStroke(0.75.dp, token.accent.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Box(
        modifier = Modifier
          .size(6.dp)
          .clip(CircleShape)
          .background(token.accent),
      )
      Text(
        text = status.label(strings),
        color = token.content,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun PaymentStatusBadge(status: PaymentStatus, modifier: Modifier = Modifier) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  val token = when (status) {
    PaymentStatus.UNPAID -> sem.danger
    PaymentStatus.PARTIALLY_PAID -> sem.warning
    PaymentStatus.PAID -> sem.success
  }
  Surface(
    modifier = modifier,
    color = token.container,
    shape = RoundedCornerShape(999.dp),
    border = BorderStroke(0.75.dp, token.accent.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Box(
        modifier = Modifier
          .size(6.dp)
          .clip(CircleShape)
          .background(token.accent),
      )
      Text(
        text = status.label(strings),
        color = token.content,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun DemoBadge(modifier: Modifier = Modifier) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  Surface(
    modifier = modifier,
    color = sem.warning.container,
    shape = RoundedCornerShape(6.dp),
    border = BorderStroke(0.6.dp, sem.warning.accent.copy(alpha = 0.45f)),
  ) {
    Text(
      text = strings.demoBadge,
      color = sem.warning.content,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
    )
  }
}

@Composable
fun KpiMetricCard(
  title: String,
  value: String,
  icon: ImageVector,
  accentColor: Color,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  onClick: (() -> Unit)? = null,
  deltaBadge: String? = null,
) {
  val sem = fixFlowSemanticColors()
  Card(
    modifier = modifier,
    onClick = { onClick?.invoke() },
    enabled = onClick != null,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(
      width = 1.dp,
      color = if (sem.isDark) accentColor.copy(alpha = 0.34f) else sem.cardBorder,
    ),
    shape = MaterialTheme.shapes.medium,
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.verticalGradient(
            listOf(
              accentColor.copy(alpha = if (sem.isDark) 0.08f else 0.04f),
              Color.Transparent,
            ),
          ),
        )
        .padding(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(6.dp))
        Surface(
          color = accentColor.copy(alpha = if (sem.isDark) 0.16f else 0.12f),
          border = BorderStroke(0.75.dp, accentColor.copy(alpha = 0.32f)),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.size(34.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = accentColor,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
      Spacer(Modifier.height(10.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.headlineSmall.tabular(),
        color = MaterialTheme.colorScheme.onSurface,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!deltaBadge.isNullOrBlank() || !subtitle.isNullOrBlank()) {
        Spacer(Modifier.height(6.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (!deltaBadge.isNullOrBlank()) {
            Surface(
              color = accentColor.copy(alpha = 0.16f),
              shape = RoundedCornerShape(999.dp),
            ) {
              Text(
                text = deltaBadge,
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = accentColor,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              )
            }
          }
          if (!subtitle.isNullOrBlank()) {
            Text(
              text = subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
fun SmoothRevenueAreaChart(
  buckets: List<MonthlyBucket>,
  currencyCode: String,
  isArabic: Boolean,
  modifier: Modifier = Modifier,
  chartHeight: Dp = 152.dp,
) {
  val sem = fixFlowSemanticColors()
  val primaryStroke = sem.teal.accent
  val secondaryStroke = sem.info.accent
  val peakBucket = buckets.maxByOrNull { max(it.billedRevenueCents, it.collectedPaymentsCents) }
  val peakValue = peakBucket?.let { max(it.billedRevenueCents, it.collectedPaymentsCents) } ?: 0L

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (peakBucket != null && peakValue > 0L) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          border = BorderStroke(1.dp, primaryStroke.copy(alpha = 0.48f)),
          shape = RoundedCornerShape(10.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(primaryStroke))
            Text(
              text = "${peakBucket.label.take(3)}: ${CurrencyFormatter.format(peakValue, currencyCode, isArabic)}",
              style = MaterialTheme.typography.labelMedium.tabular(),
              color = MaterialTheme.colorScheme.onSurface,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }

    BoxWithConstraints(
      modifier = Modifier
        .fillMaxWidth()
        .height(chartHeight),
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val count = buckets.size
        if (count == 0) return@Canvas
        val maxVal = max(1L, buckets.maxOf { max(it.billedRevenueCents, it.collectedPaymentsCents) })
        val topPad = 14f
        val bottomPad = 10f
        val drawableH = (size.height - topPad - bottomPad).coerceAtLeast(16f)
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

        listOf(0.25f, 0.5f, 0.75f, 1f).forEach { ratio ->
          val y = topPad + drawableH * (1f - ratio)
          drawLine(
            color = sem.chartGrid,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1.5f,
            pathEffect = dashEffect,
          )
        }
        drawLine(
          color = sem.chartGrid,
          start = Offset(0f, size.height - bottomPad),
          end = Offset(size.width, size.height - bottomPad),
          strokeWidth = 2f,
        )

        fun buildPoints(selector: (MonthlyBucket) -> Long): List<Offset> {
          val stepX = if (count > 1) size.width / (count - 1).toFloat() else size.width / 2f
          return buckets.mapIndexed { index, bucket ->
            val x = if (count > 1) index * stepX else size.width / 2f
            val ratio = (selector(bucket).toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
            val y = topPad + drawableH * (1f - ratio)
            Offset(x, y)
          }
        }

        fun smoothPath(points: List<Offset>): Path {
          val path = Path()
          if (points.isEmpty()) return path
          path.moveTo(points.first().x, points.first().y)
          for (i in 0 until points.lastIndex) {
            val p0 = points[i]
            val p1 = points[i + 1]
            val midX = (p0.x + p1.x) / 2f
            path.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
          }
          return path
        }

        val billedPoints = buildPoints { it.billedRevenueCents }
        val collectedPoints = buildPoints { it.collectedPaymentsCents }

        if (billedPoints.size >= 2) {
          val billedPath = smoothPath(billedPoints)
          drawPath(
            path = billedPath,
            color = secondaryStroke.copy(alpha = 0.78f),
            style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
        }

        if (collectedPoints.size >= 2) {
          val linePath = smoothPath(collectedPoints)
          val fillPath = Path().apply {
            addPath(linePath)
            lineTo(collectedPoints.last().x, size.height - bottomPad)
            lineTo(collectedPoints.first().x, size.height - bottomPad)
            close()
          }
          drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
              colors = listOf(
                primaryStroke.copy(alpha = if (sem.isDark) 0.36f else 0.24f),
                primaryStroke.copy(alpha = 0.02f),
              ),
              startY = topPad,
              endY = size.height - bottomPad,
            ),
          )
          drawPath(
            path = linePath,
            color = primaryStroke,
            style = Stroke(width = 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
        }

        collectedPoints.forEachIndexed { index, pt ->
          val value = max(buckets[index].billedRevenueCents, buckets[index].collectedPaymentsCents)
          val isPeak = value == peakValue && peakValue > 0L
          if (isPeak) {
            drawCircle(
              color = primaryStroke.copy(alpha = 0.28f),
              radius = 13f,
              center = pt,
            )
          }
          drawCircle(
            color = primaryStroke,
            radius = if (isPeak) 6.5f else 4.5f,
            center = pt,
          )
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      buckets.forEach { bucket ->
        Text(
          text = bucket.label.take(3),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
fun EnterpriseAlertStrip(
  icon: ImageVector,
  text: String,
  token: SemanticToken,
  modifier: Modifier = Modifier,
  actionLabel: String? = null,
  onClick: (() -> Unit)? = null,
) {
  Surface(
    onClick = { onClick?.invoke() },
    enabled = onClick != null,
    color = token.container,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, token.accent.copy(alpha = 0.34f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        Box(
          modifier = Modifier
            .size(30.dp)
            .background(token.accent.copy(alpha = 0.16f), RoundedCornerShape(8.dp)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(icon, contentDescription = null, tint = token.content, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
          text = text,
          style = MaterialTheme.typography.titleSmall,
          color = token.content,
          fontWeight = FontWeight.SemiBold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (actionLabel != null) {
        Spacer(Modifier.width(8.dp))
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelLarge,
          color = token.content,
          fontWeight = FontWeight.Bold,
        )
      } else if (onClick != null) {
        Spacer(Modifier.width(8.dp))
        Icon(
          Icons.AutoMirrored.Filled.ArrowForward,
          contentDescription = null,
          tint = token.content,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EnterprisePageHeader(
  title: String,
  subtitle: String? = null,
  badgeText: String? = null,
  modifier: Modifier = Modifier,
  actionContent: (@Composable () -> Unit)? = null,
) {
  FlowRow(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        if (!badgeText.isNullOrBlank()) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)),
          ) {
            Text(
              text = badgeText,
              style = MaterialTheme.typography.labelMedium.tabular(),
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            )
          }
        }
      }
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    if (actionContent != null) {
      actionContent()
    }
  }
}

@Composable
fun EnterpriseLedgerRow(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
  bold: Boolean = false,
  valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
      color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
      fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
      modifier = Modifier.weight(1f),
    )
    Spacer(Modifier.width(12.dp))
    Text(
      text = value,
      style = (if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium).tabular(),
      fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
      color = valueColor,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmptyStateCard(
  icon: ImageVector,
  title: String,
  body: String,
  modifier: Modifier = Modifier,
  primaryActionLabel: String? = null,
  onPrimaryAction: (() -> Unit)? = null,
  secondaryActionLabel: String? = null,
  onSecondaryAction: (() -> Unit)? = null,
) {
  val sem = fixFlowSemanticColors()
  Card(
    modifier = modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, sem.cardBorder),
    shape = MaterialTheme.shapes.large,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Box(
        modifier = Modifier
          .size(60.dp)
          .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.size(30.dp),
        )
      }
      Spacer(Modifier.height(14.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(6.dp))
      Text(
        text = body,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (primaryActionLabel != null && onPrimaryAction != null) {
        Spacer(Modifier.height(18.dp))
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onPrimaryAction,
            modifier = Modifier.testTag("empty_primary_action"),
          ) {
            Text(primaryActionLabel)
          }
          if (secondaryActionLabel != null && onSecondaryAction != null) {
            OutlinedButton(
              onClick = onSecondaryAction,
              modifier = Modifier.testTag("empty_secondary_action"),
            ) {
              Text(secondaryActionLabel)
            }
          }
        }
      }
    }
  }
}

@Composable
fun ConfirmDestructiveDialog(
  title: String,
  message: String,
  confirmLabel: String,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Box(
        modifier = Modifier
          .size(44.dp)
          .background(sem.danger.container, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          Icons.Default.WarningAmber,
          contentDescription = null,
          tint = sem.danger.content,
          modifier = Modifier.size(24.dp),
        )
      }
    },
    title = { Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center) },
    text = { Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
    confirmButton = {
      Button(
        onClick = onConfirm,
        colors = ButtonDefaults.buttonColors(containerColor = sem.danger.accent),
        modifier = Modifier.testTag("confirm_delete_button"),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(strings.cancel)
      }
    },
  )
}

@Composable
fun SectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (actionLabel != null && onAction != null) {
      TextButton(onClick = onAction) {
        Text(actionLabel, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
      }
    }
  }
}
