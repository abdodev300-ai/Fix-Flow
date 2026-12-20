# FixFlow — Buyer Handover & Architecture Guide

> **Document Purpose:** Technical handover, architecture reference, compliance boundaries, Software Bill of Materials (SBOM), security controls, and reproducible build instructions for **FixFlow** (`com.fixflow.workshop.rkmpvq`).  
> **Confidentiality:** Contains zero secrets, API keys, keystores, or customer PII.

---

## 1. Product Summary

**FixFlow** is an offline-first Android operations application for electronics and device repair shops, written in Kotlin and Jetpack Compose (Material 3). It combines minor-unit workshop accounting with 25-language localization, FixFlow Atlas multimodal & web-grounded diagnostics via Firebase AI Logic, and local repair reference datasets.

### Complete Production Capabilities
- **Workshop Pipeline & Kanban Board:** Customer intake, 8 device categories, 7-stage repair lifecycle, List and interactive **Kanban Pipeline Board** views (`WorkshopPipelineBoard`) with one-tap stage advancement, SLA overdue indicators, status history timeline, warranty tracking, and internal photo vault.
- **Global Multi-Currency & Regional Tax Compliance:** Built-in support for `USD`, `CHF`, `EUR`, `GBP`, `CAD`, `AUD`, `SAR`, `AED`, `JPY`, and `EGP`, paired with regional VAT/Sales-Tax presets (`CH 8.1%`, `US 8.25%`, `EU 19%`, `UK 20%`, `GCC 15%`, `0%`) and 25 languages (full LTR + RTL mirroring).
- **Operational SLA & Margin Intelligence:** Real-time turnaround hours, SLA on-time compliance percentage, active bench queue load, gross profit margin analytics (`ReportCalculator.calculateOperationsMetrics`), and an interactive **Quote Margin & Markup Simulator**.
- **AI Vision & Multi-DB Repair Intelligence Studio:** Live camera/gallery photo inspection powered by Firebase AI Logic (primary/fast dual-engine failover via FixFlow Atlas) grounded in three FixFlow knowledge assets plus isolated ORA evidence:
  1. `fixflow_repairability_db.json` (**864** scored devices across Smartphone, TV, Laptop, and Mower)
  2. `fixflow_faults_taxonomy_db.json` (**13** bilingual diagnostic & bench playbooks)
  3. `fixflow_parts_pricing_db.json` (**26** aftermarket/OEM/labor market pricing entries with multi-currency FX conversion)
- **Liability & Damage Shield:** Pre-repair risk classification (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`), intake condition audit, customer acknowledgment capture, side-by-side post-repair handover verification, and embedded terms in A4 PDFs & Digital Repair Passports.
- **Inventory, Accounting, Invoices, Refunds & A4 PDF:** Unique SKU stock ledger, atomic part deductions, negative-stock RBAC guard, cents-precision (`Long`) invoicing, partial/full refunds, native Android A4 `PdfDocument` export/printing, and 11x11 verification-matrix Digital Repair Passports.
- **Enterprise Governance & Cloud Sync:** 6-role RBAC matrix (`RbacPolicy`), `TenantContext` boundaries, credential-redacting `AuditLogger`, atomic JSON backup/restore, formula-safe CSV exports, Jetpack `CredentialManager` Google Sign-In, and optional Firestore synchronization.

---

## 2. System & Package Architecture

```
com.example (namespace) / com.fixflow.workshop.rkmpvq (applicationId)
├── ai/               # ImageDownsampler + OrderAiDiagnosticRepository (Firebase AI Logic + multi-DB vision triage)
├── cloud/            # CloudSyncRepository, GoogleAuthManager (Credential Manager), CloudModels
├── data/
│   ├── backup/       # BackupManager (atomic JSON export/restore, formula-safe CSV exports)
│   ├── demo/         # DemoDataSeeder (strictly flagged isDemo = true)
│   ├── local/        # FixFlowDatabase (Room v2), FixFlowDao, 14 Entities, TypeConverters
│   ├── ora/          # OraKnowledgeRepository (read-only CC BY-SA 4.0 loader, EEE/Non-EEE separation)
│   └── repository/   # FixFlowRepository (transactional writes, RBAC, ledger & audit sync)
├── domain/           # FinancialCalculator, CurrencyFormatter, ReportCalculator, LiabilityShield, RepairPitfallsCatalog
├── i18n/             # Modularized 25-language localization engine (LTR + RTL) + KnowledgeHubI18n
├── knowledge/        # WorkshopIntelligenceRepository & models (864 devices, faults taxonomy, parts FX pricing)
├── passport/         # RepairPassportGenerator & verification dialog
├── pdf/              # PdfDocumentGenerator (A4 PDF export, system print adapter, FileProvider share)
├── security/         # TenantContext, RbacPolicy (6 roles, 24 permissions), AuditLogger
└── ui/
    ├── FixFlowApp.kt         # Adaptive NavigationBar / NavigationRail + type-safe NavHost + RTL/Theme
    ├── FixFlowViewModel.kt   # StateFlow orchestration & coroutine pipelines
    ├── theme/                # Material 3 Light/Dark executive color system & local OFL fonts
    ├── components/           # Shared cards, badges, language picker, DateFormats
    └── screens/              # Dashboard, Orders + WorkshopPipelineBoard, OrderForm, OrderDetail,
                              # Customers, Inventory, Reports + QuoteProfitSimulatorCard,
                              # InvoicePreview, AiVisionBenchScreen, OpenRepairScreen, Settings, SetupWizardDialog
```

---

## 3. Database Schema & Non-Destructive Migration Guarantees

- **Database Engine:** Room `2.7.0` (`fixflow_workshop.db`, `version = 2`, `exportSchema = true`).
- **Schema Snapshots:** `app/schemas/com.example.data.local.FixFlowDatabase/1.json` and `2.json`.
- **Non-Destructive Policy:** `fallbackToDestructiveMigration()` is explicitly **never used**. All migrations and backup restores run transactionally inside `db.withTransaction { ... }`.
- **Knowledge Asset Isolation:** Open Repair Alliance (`CC BY-SA 4.0`) files (`app/src/main/assets/ora/`, `fixflow-repair-kb/`) remain decoupled from `fixflow_workshop.db` and `app/src/main/assets/knowledge/`, preserving `EEE` vs `Non-EEE` isolation.

---

## 4. Verified Software Bill of Materials (SBOM)

Derived from `gradle/libs.versions.toml` and `app/build.gradle.kts`:
- **Android Toolchain:** AGP `9.1.1`, Kotlin & Compose Compiler `2.4.21`, KSP `2.3.14`, Google Services `4.5.0`, Secrets Gradle Plugin `2.0.1` (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`).
- **UI & Media:** Jetpack Compose BOM `2024.09.00` (Material 3, Extended Icons), AndroidX Core `1.18.0`, Activity Compose `1.10.1`, Lifecycle `2.8.7`, Navigation Compose `2.8.9`, Coil `2.7.0`.
- **Persistence & Auth/Cloud:** Room `2.7.0`, Coroutines `1.10.2`, Firebase BOM `35.1.0` (`firebase-ai`, `firebase-firestore`, `firebase-auth`, `firebase-appcheck-*`), Credentials & Play Services Auth `1.5.0`, GoogleID `1.1.1`.
- **Testing:** JUnit `4.13.2`, Robolectric `4.16.1`, Coroutines Test `1.10.2`, Compose UI Test JUnit4.

---

## 5. Commercial Source Export & Release Build Handover

1. **Exporting the Complete Repository:**
   - Use **Export as ZIP** or **Push to GitHub** from the project settings menu to obtain the entire Kotlin/Gradle source tree, knowledge JSON assets, bundled `.ttf` typography (`SIL OFL 1.1`), isolated `fixflow-repair-kb/` Python engine, `firestore.rules`, schema snapshots, and automated test suites.
2. **Release Signing & Environment Configuration:**
   - Supply release signing variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) in your CI/environment configuration (never commit production keystores or `.env` secrets to source control).
   - Provide your buyer's Firebase project `app/google-services.json` and App Check / OAuth SHA fingerprints in Firebase Console.
3. **Reproducible Verification Commands:**
   - **Compile Kotlin & Unit Tests:**
     ```bash
     ./gradlew :app:compileDebugKotlin :app:compileDebugUnitTestKotlin --no-daemon
     ```
   - **Run Full Android Unit & Robolectric Suite:**
     ```bash
     ./gradlew :app:testDebugUnitTest --no-daemon
     ```
   - **Run Isolated Python ORA Verification Suite:**
     ```bash
     PYTHONPATH=fixflow-repair-kb python3 -m unittest discover -s fixflow-repair-kb/tests -v
     ```
   - **Build Debug APK / Release Bundle:**
     ```bash
     ./gradlew :app:assembleDebug --no-daemon
     ./gradlew :app:bundleRelease --no-daemon
     ```
