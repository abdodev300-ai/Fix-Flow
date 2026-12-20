# FixFlow Engineering Code Standards

This document defines code conventions for the FixFlow Android codebase (`com.example`), domain layer, data layer, and UI components.

---

## 1. Clean Code & Comments

1. **Explain Intent, Not Syntax:**
   - Do **not** write comments that merely restate the line below (`// Increment counter`, `// Return result`).
   - Comments should explain **why** an invariant, lock, migration, or financial guard exists (e.g., JVM 255-slot constructor signature limits, Room schema hash preservation, or ORA `CC BY-SA 4.0` legal isolation).
2. **No Dead Code or Unused Imports:**
   - Every committed Kotlin file must have zero unused imports, zero unreachable branches, zero `println(...)` debug leftovers, and zero `TODO`/`FIXME` placeholders in production paths.
3. **No Duplicated Domain Logic:**
   - Financial arithmetic belongs solely in `FinancialCalculator` and `ReportCalculator`.
   - Liability shield JSON serialization/parsing belongs solely in `LiabilityShieldCodec`.
   - Security boundary checks belong in `RbacPolicy`, `TenantContext`, and `AuditLogger`.

---

## 2. Workshop-Domain Naming Conventions

1. **Units Must Be Explicit in Identifiers:**
   - Money is always stored and computed as signed 64-bit integer minor units (`Long`) suffixed with `Cents` (e.g., `laborCostCents`, `remainingBalanceCents`). Never use `Float`/`Double` for currency totals.
   - Timestamps are `Long` epoch milliseconds suffixed with `Millis` or explicit domain names (`dateReceived`, `verifiedAtMillis`).
   - Tax percentages are explicit (`taxRatePercent: Double`, bounded `0.0..100.0`).
2. **UI Testability & Accessibility:**
   - Interactive Composables and primary state cards declare `Modifier.testTag("snake_case_name")`.
   - All non-decorative icons/images declare meaningful `contentDescription`.
   - Maintain touch targets >= `48.dp` and full support for **Arabic (RTL)** and **English (LTR)**.

---

## 3. Null Safety, Error Handling & Boundary Guards

1. **No Silent Swallowing of Failures:**
   - Repository write operations return `Result<T>` or explicit sealed result classes (`StockActionResult`) and validate preconditions with `require(...)` before opening database mutations.
   - Input strings (`fullName`, `sku`, `orderPrefix`, JSON backup payloads) are trimmed, normalized, and validated at repository and `BackupManager` boundaries.
2. **CSV & Path Hardening:**
   - CSV exports neutralize formula-injection prefixes (`=`, `+`, `-`, `@`, `\t`, `\r`) via `BackupManager.escapeCsv`.
   - Internal file copies verify `canonicalPath` containment before reading or writing.
3. **Composable Constructor / Resource Limits:**
   - Avoid monolithic data classes exceeding JVM constructor parameter limits; keep bilingual string groups modular (`AppCoreStrings`, `AppWorkflowStrings`, `AppEnterpriseStrings`).

---

## 4. Database, Migrations & ORA CC BY-SA 4.0 Isolation

1. **Zero Destructive Migrations:**
   - `FixFlowDatabase` (`fixflow_workshop.db`, Room `version = 2`) must **never** use `.fallbackToDestructiveMigration()`.
   - Every schema change requires an explicit `Migration(n, n + 1)` verified against exported `app/schemas/` snapshots with multi-record Robolectric migration tests.
   - Backward-compatible extensions (such as the Liability & Damage Shield `"_shield"` payload inside `intakeChecklistJson`) must parse legacy `"{}"` rows cleanly without data loss.
2. **Strict ORA Legal & Storage Isolation:**
   - Open Repair Alliance (`CC BY-SA 4.0`) artifacts (`open_repair_kb.db`, `ora_v03_verified_summary.json`, `fixflow-repair-kb/`) must remain isolated from `fixflow_workshop.db`, customer records, and proprietary FixFlow bench references (`RepairPitfallsCatalog`).
   - **EEE** and **Non-EEE** datasets remain strictly separated in storage, queries, and analytics.

---

## 5. Security & Secrets Hygiene

- Never commit API keys, OAuth client secrets, keystores, passwords, or customer PII to source files, tests, or documentation.
- Enforce `RbacPolicy.requirePermission(...)` inside `FixFlowRepository` before privileged mutations, and sanitize/redact sensitive patterns (`AIza...`, `Bearer ...`, `token`, `password`, `secret`) in `AuditLogger`.
- Never use `signInAnonymously()`; Google Sign-In uses Jetpack `CredentialManager`.
