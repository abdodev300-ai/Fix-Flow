package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val DisplayFontFamily = FontFamily(
  Font(R.font.plus_jakarta_sans, FontWeight.Normal),
  Font(R.font.plus_jakarta_sans, FontWeight.Medium),
  Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
  Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val BodyFontFamily = FontFamily(
  Font(R.font.inter, FontWeight.Normal),
  Font(R.font.inter, FontWeight.Medium),
  Font(R.font.inter, FontWeight.SemiBold),
  Font(R.font.inter, FontWeight.Bold),
)

val MonoFontFamily = FontFamily(
  Font(R.font.jetbrains_mono, FontWeight.Normal),
  Font(R.font.jetbrains_mono, FontWeight.Medium),
  Font(R.font.jetbrains_mono, FontWeight.Bold),
)

val ArabicFontFamily = FontFamily(
  Font(R.font.cairo, FontWeight.Normal),
  Font(R.font.cairo, FontWeight.Medium),
  Font(R.font.cairo, FontWeight.SemiBold),
  Font(R.font.cairo, FontWeight.Bold),
)

fun TextStyle.tabular(): TextStyle = copy(
  fontFamily = MonoFontFamily,
  fontFeatureSettings = "tnum",
)

fun buildFixFlowTypography(isArabic: Boolean): Typography {
  val display = if (isArabic) ArabicFontFamily else DisplayFontFamily
  val body = if (isArabic) ArabicFontFamily else BodyFontFamily

  return Typography(
    displaySmall = TextStyle(
      fontFamily = display,
      fontWeight = FontWeight.Bold,
      fontSize = 30.sp,
      lineHeight = 36.sp,
      letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
      fontFamily = display,
      fontWeight = FontWeight.Bold,
      fontSize = 24.sp,
      lineHeight = 30.sp,
      letterSpacing = if (isArabic) 0.sp else (-0.3).sp,
    ),
    headlineSmall = TextStyle(
      fontFamily = display,
      fontWeight = FontWeight.SemiBold,
      fontSize = 20.sp,
      lineHeight = 26.sp,
      letterSpacing = if (isArabic) 0.sp else (-0.15).sp,
    ),
    titleLarge = TextStyle(
      fontFamily = display,
      fontWeight = FontWeight.SemiBold,
      fontSize = 18.sp,
      lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
      fontFamily = body,
      fontWeight = FontWeight.SemiBold,
      fontSize = 15.sp,
      lineHeight = 21.sp,
      letterSpacing = 0.05.sp,
    ),
    titleSmall = TextStyle(
      fontFamily = body,
      fontWeight = FontWeight.SemiBold,
      fontSize = 13.sp,
      lineHeight = 18.sp,
      letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
      fontFamily = body,
      fontWeight = FontWeight.Normal,
      fontSize = 15.sp,
      lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
      fontFamily = body,
      fontWeight = FontWeight.Normal,
      fontSize = 13.sp,
      lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
      fontFamily = body,
      fontWeight = FontWeight.Normal,
      fontSize = 12.sp,
      lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
      fontFamily = body,
      fontWeight = FontWeight.SemiBold,
      fontSize = 13.sp,
      lineHeight = 18.sp,
      letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
      fontFamily = body,
      fontWeight = FontWeight.Medium,
      fontSize = 11.sp,
      lineHeight = 14.sp,
      letterSpacing = if (isArabic) 0.sp else 0.35.sp,
    ),
    labelSmall = TextStyle(
      fontFamily = body,
      fontWeight = FontWeight.Medium,
      fontSize = 10.sp,
      lineHeight = 13.sp,
      letterSpacing = if (isArabic) 0.sp else 0.35.sp,
    ),
  )
}
