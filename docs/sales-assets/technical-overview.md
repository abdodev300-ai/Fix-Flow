# FixFlow — Technical & Architectural Overview

## Tech Stack & Toolchain
- **Language:** 100% Kotlin (coroutines and flows for asynchronous orchestration).
- **UI Framework:** Jetpack Compose with Material 3 design system, edge-to-edge layout handling, and dynamic semantic color palettes.
- **Persistence:** Room Database (`2.7.0`) with 14 structured SQLite entities, versioned JSON backup/restore (`BackupManager`), and zero destructive migrations.
- **Navigation:** Navigation Compose with type-safe routing.
- **Cloud & AI:** Firebase BOM (`35.1.0`) supporting Firestore cloud sync, Google Sign-In via Jetpack Credential Manager, and Firebase AI Logic (`Firebase.ai`) powering FixFlow Atlas with live web search citations, photo fault detection, any-language responses, and dual-engine failover.
- **PDF & Export:** Native Android `android.graphics.pdf.PdfDocument` generation for A4 intake receipts, invoices, quotations, and 11x11 cryptographic Digital Repair Passports.

## Architecture Patterns
- **MVVM Architecture:** Clean separation between ViewModels (`FixFlowViewModel`), Repository pattern (`FixFlowRepository`), and Compose UI screens.
- **Double-Entry Financial Math:** All currency values and calculations use signed 64-bit integer minor units (`Long` cents) managed via `FinancialCalculator` to prevent floating-point rounding errors.
- **RBAC & Audit Governance:** Granular permission checks (`RbacPolicy`) across 6 staff roles (`OWNER`, `MANAGER`, `TECHNICIAN`, `CASHIER`, `INVENTORY_CLERK`, `VIEWER`), backed by structured audit logs.

## Isolated Knowledge Bases
- **Open Repair Alliance (ORA) Dataset:** Read-only verified summary (`ora_v03_verified_summary.json`) and isolated Python engine (`fixflow-repair-kb/`) under **CC BY-SA 4.0** license, strictly separated from user workshop data.
- **FixFlow Proprietary Pitfalls Reference:** Bundled local JSON assets in `app/src/main/assets/knowledge/` (`fixflow_repairability_db.json`, `fixflow_faults_taxonomy_db.json`, `fixflow_parts_pricing_db.json`).
