package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.Navy700
import com.example.ui.theme.Navy900
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Teal400
import com.example.ui.theme.Teal500

@Composable
fun FixFlowLogo(
  modifier: Modifier = Modifier,
  size: Dp = 40.dp,
  backgroundColor: Color = Navy900,
  primaryColor: Color = PureWhite,
  accentColor: Color = Teal400,
) {
  val shape = RoundedCornerShape(size * 0.28f)
  Box(
    modifier = modifier
      .size(size)
      .clip(shape)
      .background(
        Brush.linearGradient(
          colors = listOf(backgroundColor, Navy700.copy(alpha = 0.85f)),
        ),
      )
      .border(BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)), shape)
      .semantics { contentDescription = "FixFlow Logo" },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(size * 0.64f)) {
      val w = this.size.width
      val h = this.size.height
      val strokeWidth = w * 0.115f

      drawArc(
        color = accentColor.copy(alpha = 0.28f),
        startAngle = 165f,
        sweepAngle = 115f,
        useCenter = false,
        style = Stroke(width = strokeWidth * 0.55f, cap = StrokeCap.Round),
      )

      drawArc(
        color = accentColor,
        startAngle = -52f,
        sweepAngle = 204f,
        useCenter = false,
        style = Stroke(width = strokeWidth * 0.82f, cap = StrokeCap.Round),
      )

      drawLine(
        color = primaryColor,
        start = Offset(w * 0.28f, h * 0.72f),
        end = Offset(w * 0.66f, h * 0.34f),
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round,
      )

      val jawPath = Path().apply {
        moveTo(w * 0.55f, h * 0.22f)
        lineTo(w * 0.68f, h * 0.16f)
        lineTo(w * 0.84f, h * 0.32f)
        lineTo(w * 0.78f, h * 0.45f)
      }
      drawPath(
        path = jawPath,
        color = primaryColor,
        style = Stroke(
          width = strokeWidth * 0.86f,
          cap = StrokeCap.Round,
          join = StrokeJoin.Round,
        ),
      )

      drawCircle(
        color = Teal500,
        radius = w * 0.105f,
        center = Offset(w * 0.26f, h * 0.74f),
      )
      drawCircle(
        color = primaryColor,
        radius = w * 0.045f,
        center = Offset(w * 0.26f, h * 0.74f),
      )
    }
  }
}
