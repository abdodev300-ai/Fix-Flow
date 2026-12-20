package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class SemanticToken(
  val container: Color,
  val content: Color,
  val accent: Color,
)

@Immutable
data class FixFlowSemanticPalette(
  val isDark: Boolean,
  val info: SemanticToken,
  val indigo: SemanticToken,
  val warning: SemanticToken,
  val cyan: SemanticToken,
  val teal: SemanticToken,
  val success: SemanticToken,
  val danger: SemanticToken,
  val neutral: SemanticToken,
  val chartGrid: Color,
  val cardBorder: Color,
  val cardGlowBorder: Color,
  val navBarContainer: Color,
  val heroGradientTop: Color,
  val heroGradientBottom: Color,
)

private val LightSemanticPalette = FixFlowSemanticPalette(
  isDark = false,
  info = SemanticToken(Blue100, Blue700, Blue600),
  indigo = SemanticToken(Indigo100, Indigo700, Indigo600),
  warning = SemanticToken(Amber100, Amber700, Amber600),
  cyan = SemanticToken(Cyan100, Cyan700, Cyan600),
  teal = SemanticToken(Teal100, Teal700, Teal600),
  success = SemanticToken(Emerald100, Emerald700, Emerald600),
  danger = SemanticToken(Rose100, Rose700, Rose600),
  neutral = SemanticToken(Slate100, Slate700, Slate500),
  chartGrid = Slate200,
  cardBorder = Slate200,
  cardGlowBorder = Teal600.copy(alpha = 0.28f),
  navBarContainer = PureWhite,
  heroGradientTop = Navy950,
  heroGradientBottom = Navy800,
)

private val DarkSemanticPalette = FixFlowSemanticPalette(
  isDark = true,
  info = SemanticToken(Blue600.copy(alpha = 0.22f), Blue400, Blue400),
  indigo = SemanticToken(Indigo600.copy(alpha = 0.22f), Indigo400, Indigo400),
  warning = SemanticToken(Amber600.copy(alpha = 0.22f), Amber400, Amber400),
  cyan = SemanticToken(Cyan600.copy(alpha = 0.22f), Cyan400, Cyan400),
  teal = SemanticToken(Teal600.copy(alpha = 0.24f), Teal300, Teal400),
  success = SemanticToken(Emerald600.copy(alpha = 0.22f), Emerald400, Emerald400),
  danger = SemanticToken(Rose600.copy(alpha = 0.22f), Rose400, Rose400),
  neutral = SemanticToken(Navy800, Slate300, Slate400),
  chartGrid = Navy700.copy(alpha = 0.65f),
  cardBorder = Navy700.copy(alpha = 0.78f),
  cardGlowBorder = Teal400.copy(alpha = 0.42f),
  navBarContainer = Color(0xFF071121),
  heroGradientTop = Color(0xFF071222),
  heroGradientBottom = Color(0xFF0F2442),
)

val LocalFixFlowSemanticColors = staticCompositionLocalOf { DarkSemanticPalette }

@Composable
fun fixFlowSemanticColors(): FixFlowSemanticPalette = LocalFixFlowSemanticColors.current

private val FixFlowLightColorScheme = lightColorScheme(
  primary = Navy800,
  onPrimary = PureWhite,
  primaryContainer = Teal50,
  onPrimaryContainer = Teal700,
  secondary = Teal600,
  onSecondary = PureWhite,
  secondaryContainer = Teal100,
  onSecondaryContainer = Navy900,
  tertiary = Blue600,
  onTertiary = PureWhite,
  tertiaryContainer = Blue100,
  onTertiaryContainer = Navy900,
  background = Slate50,
  onBackground = Slate900,
  surface = PureWhite,
  onSurface = Slate900,
  surfaceVariant = Slate100,
  onSurfaceVariant = Slate600,
  surfaceContainerLowest = PureWhite,
  surfaceContainerLow = Slate50,
  surfaceContainer = Slate100,
  surfaceContainerHigh = Slate200,
  outline = Slate300,
  outlineVariant = Slate200,
  error = Rose600,
  onError = PureWhite,
  errorContainer = Rose100,
  onErrorContainer = Rose700,
)

private val FixFlowDarkColorScheme = darkColorScheme(
  primary = Teal400,
  onPrimary = Navy950,
  primaryContainer = Teal500.copy(alpha = 0.16f),
  onPrimaryContainer = Teal300,
  secondary = Teal400,
  onSecondary = Navy950,
  secondaryContainer = Navy800,
  onSecondaryContainer = Teal100,
  tertiary = Cyan400,
  onTertiary = Navy950,
  tertiaryContainer = Navy800,
  onTertiaryContainer = Cyan100,
  background = Navy950,
  onBackground = Slate100,
  surface = Navy900,
  onSurface = Slate100,
  surfaceVariant = Navy850,
  onSurfaceVariant = Slate400,
  surfaceContainerLowest = Navy950,
  surfaceContainerLow = Color(0xFF081222),
  surfaceContainer = Navy850,
  surfaceContainerHigh = Navy800,
  outline = Navy600,
  outlineVariant = Navy700.copy(alpha = 0.85f),
  error = Rose400,
  onError = Navy950,
  errorContainer = Rose600.copy(alpha = 0.22f),
  onErrorContainer = Rose100,
)

val FixFlowShapes = Shapes(
  extraSmall = RoundedCornerShape(8.dp),
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(20.dp),
  extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun FixFlowTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  isArabic: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) FixFlowDarkColorScheme else FixFlowLightColorScheme
  val semanticPalette = if (darkTheme) DarkSemanticPalette else LightSemanticPalette
  CompositionLocalProvider(LocalFixFlowSemanticColors provides semanticPalette) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = buildFixFlowTypography(isArabic),
      shapes = FixFlowShapes,
      content = content,
    )
  }
}
