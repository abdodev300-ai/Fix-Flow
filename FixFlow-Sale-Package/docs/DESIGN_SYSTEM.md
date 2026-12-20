# FixFlow Design System

## 1. Palette & Tokens
- **Palette:** Midnight Navy (`Navy950`–`Navy600`), Ceramic White / Slate (`PureWhite`, `Slate50`–`Slate950`), and Teal (`Teal700`–`Teal50`).
- **Source of Truth:**
  - `app/src/main/java/com/example/ui/theme/Color.kt`
  - `app/src/main/java/com/example/ui/theme/Theme.kt`
  - `app/src/main/java/com/example/ui/theme/Type.kt`
  - `app/src/main/java/com/example/ui/theme/FixFlowDesignTokens.kt`
  - `app/src/main/java/com/example/ui/components/CommonComponents.kt`

## 2. Semantic Tokens (Light & Dark Modes)
`FixFlowTheme(darkTheme, isArabic)` supplies Material 3 `ColorScheme` and `LocalFixFlowSemanticColors`:
- `info` (Blue): Received / informational notices
- `indigo`: Diagnosing
- `warning` (Amber): Waiting for parts / demo indicator / partial payment
- `cyan`: Repair in progress
- `teal`: Ready for pickup / primary accent
- `success` (Emerald): Delivered / fully paid
- `danger` (Rose): Cancelled / unpaid / destructive actions
- `neutral` (Slate / Navy): Secondary labels and metadata

Each `SemanticToken` pairs `container`, `content`, and `accent` for readable contrast in both themes.

## 3. Bilingual Typography & Directionality
- **Arabic (`isArabic = true`):** Bundled `Cairo` (`R.font.cairo`) with `letterSpacing = 0.sp` on headlines/labels to keep glyphs joined, paired with `LayoutDirection.Rtl`.
- **Latin scripts (`isArabic = false`):** `Plus Jakarta Sans` for display headings and `Inter` for body text.
- **Tabular Numerals:** `TextStyle.tabular()` uses `JetBrains Mono` with `fontFeatureSettings = "tnum"` for KPI values, invoice totals, and ledger rows.

## 4. Shapes, Grid & Accessibility
- **Shapes (`FixFlowShapes`):** `extraSmall = 8.dp`, `small = 10.dp`, `medium = 14.dp`, `large = 18.dp`, `extraLarge = 24.dp`.
- **Spacing (`FixFlowDesignTokens`):** `4.dp`, `8.dp`, `12.dp`, `16.dp`, `24.dp`, `32.dp`, `48.dp`.
- **Touch Targets:** Minimum interactive target `48.dp`.
- **Edge-to-Edge:** `enableEdgeToEdge()` in `MainActivity.kt` with `WindowInsets.safeDrawing` in `FixFlowApp.kt`.

## 5. Adaptive Navigation Shell
- **Compact (`width < 600.dp`):** Bottom `NavigationBar` with 6 primary tabs.
- **Wide / Tablet (`width >= 600.dp`):** Side `NavigationRail` with centered `NavHost` capped at `1120.dp`.

## 6. Shared Components
Defined in `CommonComponents.kt` and `FixFlowLogo.kt`: `StatusBadge`, `PaymentStatusBadge`, `KpiMetricCard`, `EnterpriseAlertStrip`, `EnterprisePageHeader`, `EnterpriseLedgerRow`, `SectionHeader`, `EmptyStateCard`, `ConfirmDestructiveDialog`, `DemoBadge`, and `FixFlowLogo`.
