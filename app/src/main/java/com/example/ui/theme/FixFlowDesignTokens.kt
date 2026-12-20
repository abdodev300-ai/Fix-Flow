package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Standardized FixFlow Design System spacing, sizing, elevation, and breakpoint tokens.
 * Built on an 8.dp grid with 48.dp minimum accessible touch targets and responsive layout rules
 * that preserve both Arabic RTL and English LTR experiences across phones and tablets.
 */
@Immutable
object FixFlowDesignTokens {
  val SpaceXxs: Dp = 4.dp
  val SpaceXs: Dp = 8.dp
  val SpaceSm: Dp = 12.dp
  val SpaceMd: Dp = 16.dp
  val SpaceLg: Dp = 24.dp
  val SpaceXl: Dp = 32.dp
  val SpaceXxl: Dp = 48.dp

  val ScreenHorizontalPadding: Dp = 16.dp
  val ScreenVerticalPadding: Dp = 16.dp
  val CardContentPadding: Dp = 14.dp
  val SectionGap: Dp = 16.dp
  val ItemGap: Dp = 10.dp

  val MinTouchTarget: Dp = 48.dp
  val IconBadgeSize: Dp = 30.dp
  val SmallIconSize: Dp = 16.dp
  val StandardIconSize: Dp = 20.dp
  val EmptyStateIconContainer: Dp = 60.dp

  val CardElevation: Dp = 0.dp
  val BorderHairline: Dp = 0.5.dp
  val BorderStandard: Dp = 1.dp
  val CardAccentBarHeight: Dp = 3.dp

  val CompactMaxWidth: Dp = 600.dp
  val ContentMaxWidth: Dp = 1120.dp
}
