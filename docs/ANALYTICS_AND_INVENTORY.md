# FixFlow Analytics & Inventory

## Financial KPI Engine (`ReportCalculator`)
- Computes billed revenue, collected payments, outstanding balances, estimated gross profit (revenue minus parts cost), shop expenses, net operating estimate, completed repair count, turnaround hours, SLA on-time percentage, and inventory valuation (cost vs. retail).
- Supports range filters: Last 7 Days, Last 30 Days, This Month, and All Time.

## Reporting Views
- **Monthly Revenue vs. Collected Chart:** Custom Compose `Canvas` chart comparing monthly billed revenue against payments collected.
- **Category Breakdown:** Volume and revenue bars across the 8 supported device categories.
- **Quote Margin & Markup Simulator:** Interactive estimator for parts cost, labor, tax, and target margin before issuing a quote.
- **Shop Expenses:** Expense tracking integrated directly into net operating estimates.

## Localization & Precision
- All currency values use signed 64-bit integer minor units (`Long` cents) formatted via `CurrencyFormatter`.
- Supports 10 international currencies (`USD`, `CHF`, `EUR`, `GBP`, `CAD`, `AUD`, `SAR`, `AED`, `JPY`, `EGP`), regional tax presets, and 25 languages (LTR/RTL) with tabular numerals.
