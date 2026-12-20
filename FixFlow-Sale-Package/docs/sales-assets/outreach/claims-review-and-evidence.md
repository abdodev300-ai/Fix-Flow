# FixFlow — Acquisition Claims Review & Technical Evidence Audit

This document audits all marketing and technical claims in the FixFlow acquisition package, pairing each claim with its exact verification artifact and technical evidence in the codebase to ensure 100% transparency for institutional or strategic acquirers.

---

## 1. Architecture & Core Stack
- **Claim:** 100% offline-first Android operations platform built in Kotlin and Jetpack Compose (Material 3).
- **Technical Evidence:** 
  - Gradle config (`app/build.gradle.kts`) using Jetpack Compose BOM `2024.09.00` and Kotlin coroutines.
  - Room Database (`FixFlowDatabase.kt`, version 2) with 14 active entities (`CustomerEntity`, `RepairOrderEntity`, `InventoryItemEntity`, `InvoiceEntity`, etc.).
- **Evidence Status:** Verified via local Room persistence and SQLite schema snapshots (`app/schemas/`).

## 2. Global Localization & Multi-Currency
- **Claim:** 25 languages with automatic RTL/LTR layout mirroring and 10 international currencies with regional tax compliance presets.
- **Technical Evidence:**
  - Modular language packs in `app/src/main/java/com/example/i18n/packs/` (`PackDeIt.kt`, `PackFrEs.kt`, `PackHiUr.kt`, `PackIdMs.kt`, `PackJaKo.kt`, `PackPlUk.kt`, `PackPtNl.kt`, `PackRuZh.kt`, `PackSvRo.kt`, `PackTrEl.kt`, `PackViThFa.kt`) plus core English/Arabic tables in `AppStrings.kt`.
  - `SupportedCurrency` enum in `Enums.kt` (`USD`, `CHF`, `EUR`, `GBP`, `CAD`, `AUD`, `SAR`, `AED`, `JPY`, `EGP`) and `TaxCompliancePreset` (`CH 8.1%`, `US 8.25%`, `EU 19%`, `UK 20%`, `GCC 15%`, `0%`).
- **Evidence Status:** Verified via unit tests (`CommercialSuiteUpgradeTest.kt`).

## 3. AI Vision & Multi-Database Repair Intelligence
- **Claim:** Live camera/gallery photo inspection via Firebase AI Logic grounded in three knowledge databases + ORA evidence.
- **Technical Evidence:**
  - `OrderAiDiagnosticRepository.kt` integrating Firebase AI Logic (structured JSON dual-engine failover powering FixFlow Atlas).
  - Bundled JSON knowledge assets in `app/src/main/assets/knowledge/`:
    1. `fixflow_repairability_db.json` (864 device records)
    2. `fixflow_faults_taxonomy_db.json` (13 bilingual playbooks)
    3. `fixflow_parts_pricing_db.json` (26 global pricing entries with FX rates)
  - Isolated ORA dataset (`app/src/main/assets/ora/ora_v03_verified_summary.json` under CC BY-SA 4.0).
- **Evidence Status:** Verified via `EnterpriseKnowledgeAndVisionTest.kt`.

## 4. Enterprise Governance & Security
- **Claim:** 6-role RBAC security matrix, tenant isolation, audit logging with credential redaction, and atomic JSON backup/restore.
- **Technical Evidence:**
  - `RbacPolicy.kt` (6 roles, 24 granular permissions), `TenantContext.kt`.
  - `AuditLogger.kt` and `AuditLogEntity.kt` with automatic credential masking (`AIza...`, `Bearer ...`, passwords, tokens).
  - `BackupManager.kt` handling atomic versioned JSON exports and formula-safe CSV neutralization.
- **Evidence Status:** Verified via `FixFlowAuditRobolectricTest.kt`.

## 5. Commercial Traction & Customer Base
- **Claim:** Pre-revenue / zero active recurring customers or enterprise deployment contracts.
- **Technical Evidence:** Zero billing gateway integrations (Stripe/PayPal), zero active cloud tenant telemetry or live subscriber lists.
- **Evidence Status:** Disclosed transparently (acquisition covers IP, source code ownership transfer, knowledge assets, and architecture).
